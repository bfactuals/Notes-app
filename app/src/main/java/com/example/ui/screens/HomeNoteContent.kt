package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.ChecklistItemData
import com.example.data.DoodleStrokeData
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.SavedLinkData
import com.example.ui.components.HomeLinkCardContent
import com.example.ui.components.VeilIcons
import com.example.ui.components.drawNormalizedStrokes
import com.example.ui.components.extractDoodleCount
import com.example.ui.components.formatCountdownBadge
import com.example.ui.components.formatReminderChip
import com.example.ui.components.isReminderPast
import com.example.ui.components.resolveSavedLinkForCard
import com.example.ui.components.stripDoodleMarkers
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

private data class HomeCardPreviewCache(
  val isBiometricLocked: Boolean,
  val savedLink: SavedLinkData?,
  val validImages: List<String>,
  val doodleStrokes: List<DoodleStrokeData>,
  val hasDoodle: Boolean,
  val plainBodyPreview: String,
  val orderedChecklist: List<ChecklistItemData>,
  val labelList: List<String>,
  val reminderLabel: String,
  val reminderPast: Boolean,
  val selfDestructBadge: String
)

private fun buildRawCodeBlockPreview(codeText: String): String {
  val trimmed = codeText.trim()
  if (trimmed.isEmpty()) return ""
  val head = if (trimmed.length > 420) trimmed.substring(0, 420) else trimmed
  return head.lineSequence().take(6).joinToString("\n").trimEnd()
}

private fun buildFastPlainPreview(rawContent: String): String {
  if (rawContent.isEmpty()) return ""
  val stripped = stripDoodleMarkers(rawContent)
  if (stripped.isEmpty()) return ""
  val head = if (stripped.length > 420) stripped.substring(0, 420) else stripped
  val lines = head.lineSequence().take(6).map { line ->
    line
      .replace("**", "")
      .replace("__", "")
      .replace("~~", "")
      .replace("==", "")
      .removePrefix("## ")
      .removePrefix("# ")
  }
  return lines.joinToString("\n").trimEnd()
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
  val colors = VeilThemeTokens.colors
  Text(
    text = text.uppercase(),
    style = VeilThemeTokens.sectionLabelStyle,
    color = colors.muted,
    modifier = modifier.padding(top = 4.dp, bottom = 0.dp)
  )
}

@Composable
fun StaggeredFadeRise(
  noteId: Long,
  index: Int,
  reduceMotion: Boolean,
  alreadyAnimatedIds: MutableSet<Long>? = null,
  modifier: Modifier = Modifier,
  content: @Composable () -> Unit
) {
  val shouldAnimate = !reduceMotion && (alreadyAnimatedIds == null || !alreadyAnimatedIds.contains(noteId))
  val alpha = remember(noteId) { Animatable(if (!shouldAnimate) 1f else 0f) }
  val translationY = remember(noteId) { Animatable(if (!shouldAnimate) 0f else 8f) }

  LaunchedEffect(noteId) {
    if (shouldAnimate) {
      alreadyAnimatedIds?.add(noteId)
      delay((index.coerceAtMost(6) * 28L))
      launch { alpha.animateTo(1f, animationSpec = tween(200, easing = VeilEasing)) }
      launch { translationY.animateTo(0f, animationSpec = tween(200, easing = VeilEasing)) }
    }
  }

  Box(
    modifier = modifier.graphicsLayer {
      this.alpha = alpha.value
      this.translationY = translationY.value.dp.toPx()
    }
  ) {
    content()
  }
}

@Composable
fun NoteCardContent(
  note: NoteEntity,
  isHiddenStyle: Boolean,
  isListView: Boolean = false,
  moveTickedToBottom: Boolean,
  showSelfDestructBadge: Boolean,
  smartLinkSaverEnabled: Boolean = true,
  showNotePills: Boolean = true,
  showLockIconOnLockedCards: Boolean = false,
  onOpenLink: ((String) -> Unit)? = null,
  onCopyLink: ((String) -> Unit)? = null
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current

  // Pre-trimmed plain-text preview and decoded metadata cached per (note.id, note.updatedAt)
  // so fast scrolling never runs rich-text or Markdown parsing per frame.
  val preview = remember(note.id, note.updatedAt, moveTickedToBottom, showSelfDestructBadge, smartLinkSaverEnabled) {
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    if (extras.isBiometricLocked) {
      HomeCardPreviewCache(
        isBiometricLocked = true,
        savedLink = null,
        validImages = emptyList(),
        doodleStrokes = emptyList(),
        hasDoodle = false,
        plainBodyPreview = "",
        orderedChecklist = emptyList(),
        labelList = emptyList(),
        reminderLabel = "",
        reminderPast = false,
        selfDestructBadge = ""
      )
    } else {
      val resolvedLink = resolveSavedLinkForCard(note, extras.savedLink, smartLinkSaverEnabled)
      val validImages = extras.images.take(2).filter { File(it).exists() }
      val doodleStrokes = extras.doodle?.strokes.orEmpty()
      val hasDoodle = doodleStrokes.isNotEmpty() || extractDoodleCount(note.content) > 0
      val rawBodyPreview = buildFastPlainPreview(note.content)
      val plainBodyPreview = if (rawBodyPreview.isNotEmpty()) {
        rawBodyPreview
      } else {
        extras.codeBlocks.firstOrNull { it.text.isNotBlank() }?.let { buildRawCodeBlockPreview(it.text) }.orEmpty()
      }
      val orderedChecklist = if (moveTickedToBottom) {
        (extras.checklist.filter { !it.checked } + extras.checklist.filter { it.checked }).take(5)
      } else {
        extras.checklist.take(5)
      }
      val labelList = note.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(3)
      val reminderLabel = formatReminderChip(note.reminderTime)
      val reminderPast = isReminderPast(note.reminderTime)
      val selfDestructBadge = if (showSelfDestructBadge && extras.expiresAt > System.currentTimeMillis()) {
        formatCountdownBadge(extras.expiresAt)
      } else {
        ""
      }
      HomeCardPreviewCache(
        isBiometricLocked = false,
        savedLink = resolvedLink,
        validImages = validImages,
        doodleStrokes = doodleStrokes,
        hasDoodle = hasDoodle,
        plainBodyPreview = plainBodyPreview,
        orderedChecklist = orderedChecklist,
        labelList = labelList,
        reminderLabel = reminderLabel,
        reminderPast = reminderPast,
        selfDestructBadge = selfDestructBadge
      )
    }
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    if (preview.isBiometricLocked) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Text(
          text = note.title.ifBlank { "Untitled" },
          style = VeilThemeTokens.cardTitleStyle,
          color = if (note.title.isNotBlank()) colors.text else colors.muted,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        if (showLockIconOnLockedCards) {
          VeilIcons.LockOutline(
            tint = colors.muted.copy(alpha = 0.72f),
            size = 14.dp
          )
        }
      }
      return@Column
    }
    if (preview.savedLink != null && preview.validImages.isEmpty() && !preview.hasDoodle && preview.orderedChecklist.isEmpty()) {
      HomeLinkCardContent(
        note = note,
        savedLink = preview.savedLink,
        isHiddenStyle = isHiddenStyle,
        isListView = isListView,
        showNotePills = showNotePills,
        reminderLabel = preview.reminderLabel,
        reminderPast = preview.reminderPast,
        onOpenLink = onOpenLink,
        onCopyLink = onCopyLink
      )
      return@Column
    }
    if (preview.validImages.isNotEmpty()) {
      val imgShape = RoundedCornerShape(10.dp)
      if (preview.validImages.size == 1) {
        AsyncImage(
          model = ImageRequest.Builder(context).data(File(preview.validImages[0])).crossfade(true).build(),
          contentDescription = "Note image preview",
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxWidth()
            .height(92.dp)
            .clip(imgShape)
        )
      } else {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          preview.validImages.forEach { path ->
            AsyncImage(
              model = ImageRequest.Builder(context).data(File(path)).crossfade(true).build(),
              contentDescription = "Note image preview",
              contentScale = ContentScale.Crop,
              modifier = Modifier
                .weight(1f)
                .height(78.dp)
                .clip(imgShape)
            )
          }
        }
      }
      if (note.title.isNotEmpty() || preview.plainBodyPreview.isNotEmpty() || preview.hasDoodle || preview.orderedChecklist.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
      }
    }

    if (note.title.isNotEmpty()) {
      Text(
        text = note.title,
        style = VeilThemeTokens.cardTitleStyle,
        color = colors.text,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
      if (preview.plainBodyPreview.isNotEmpty() || preview.hasDoodle || preview.orderedChecklist.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
      }
    }

    if (preview.hasDoodle) {
      DoodleThumbnail(
        strokes = preview.doodleStrokes,
        modifier = Modifier
          .fillMaxWidth()
          .height(78.dp)
          .clip(RoundedCornerShape(10.dp))
          .background(colors.surface.copy(alpha = 0.8f))
      )
      if (preview.plainBodyPreview.isNotEmpty() || preview.orderedChecklist.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
      }
    }

    if (preview.orderedChecklist.isNotEmpty()) {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        preview.orderedChecklist.forEach { item ->
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            VeilIcons.ChecklistCircle(
              checked = item.checked,
              tint = colors.muted,
              accent = colors.accent
            )
            Text(
              text = item.text,
              style = VeilThemeTokens.cardBodyStyle.copy(
                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
              ),
              color = if (item.checked) colors.muted else colors.text,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    } else if (preview.plainBodyPreview.isNotEmpty()) {
      Text(
        text = preview.plainBodyPreview,
        style = VeilThemeTokens.cardBodyStyle,
        color = colors.text,
        maxLines = 6,
        overflow = TextOverflow.Ellipsis
      )
    }

    if (showNotePills && preview.selfDestructBadge.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(if (isHiddenStyle) colors.surface else colors.accentContainer)
          .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Text(
          text = "⏱ ${preview.selfDestructBadge}",
          style = VeilThemeTokens.labelChipStyle,
          color = if (isHiddenStyle) colors.accent else colors.onAccentContainer,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    if (showNotePills && preview.reminderLabel.isNotEmpty()) {
      val chipTint = when {
        preview.reminderPast -> colors.muted
        isHiddenStyle -> colors.accent
        else -> colors.onAccentContainer
      }
      val chipBg = when {
        preview.reminderPast -> colors.bg.copy(alpha = 0.55f)
        isHiddenStyle -> colors.surface
        else -> colors.accentContainer
      }
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(chipBg)
          .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        VeilIcons.Bell(tint = chipTint, size = 12.dp)
        Text(
          text = if (preview.reminderPast) "Past · ${preview.reminderLabel}" else preview.reminderLabel,
          style = VeilThemeTokens.labelChipStyle.copy(
            textDecoration = if (preview.reminderPast) TextDecoration.LineThrough else TextDecoration.None
          ),
          color = chipTint,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    if (showNotePills && preview.labelList.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        preview.labelList.forEach { tag ->
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(if (isHiddenStyle) colors.surface else colors.accentContainer)
              .padding(horizontal = 8.dp, vertical = 2.dp)
          ) {
            Text(
              text = tag,
              style = VeilThemeTokens.labelChipStyle,
              color = if (isHiddenStyle) colors.accent else colors.onAccentContainer,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    }
  }
}

@Composable
fun DoodleThumbnail(
  strokes: List<DoodleStrokeData>,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val palette = remember(colors) { colors.drawingPalette() }

  Canvas(modifier = modifier.padding(6.dp)) {
    val w = size.width
    val h = size.height
    if (strokes.isEmpty()) {
      drawLine(
        color = colors.doodleHighlighter.copy(alpha = 0.45f),
        start = Offset(w * 0.1f, h * 0.65f),
        end = Offset(w * 0.88f, h * 0.42f),
        strokeWidth = 8.dp.toPx(),
        cap = StrokeCap.Round
      )
      val p = Path().apply {
        moveTo(w * 0.14f, h * 0.55f)
        cubicTo(w * 0.32f, h * 0.18f, w * 0.52f, h * 0.82f, w * 0.78f, h * 0.35f)
      }
      drawPath(p, colors.accent, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
    } else {
      drawNormalizedStrokes(
        strokes = strokes,
        palette = palette,
        eraserColor = colors.surface,
        widthScale = 0.45f
      )
    }
  }
}
