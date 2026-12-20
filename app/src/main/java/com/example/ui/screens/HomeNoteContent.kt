package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.backup.CryptoVaultManager
import com.example.data.DoodleStrokeData
import com.example.data.NoteEntity
import com.example.ui.components.HomeCardPreviewData
import com.example.ui.components.HomeLinkCardContent
import com.example.ui.components.NotePreviewCache
import com.example.ui.components.VeilIcons
import com.example.ui.components.drawFittedThumbnailStrokes
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@androidx.compose.runtime.Immutable
data class HomeCardThemeColors(
  val cardBg: Color,
  val cardBorder: Color,
  val isDefaultPlainCard: Boolean,
  val cardInk: Color,
  val cardMuted: Color,
  val tonalPillBg: Color,
  val tonalPillInk: Color
)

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

@OptIn(ExperimentalLayoutApi::class)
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
  precomputedPreview: HomeCardPreviewData? = null,
  precomputedTheme: HomeCardThemeColors? = null,
  onOpenLink: ((String) -> Unit)? = null,
  onCopyLink: ((String) -> Unit)? = null
) {
  val colors = VeilThemeTokens.colors
  val activeFontFamily = LocalVeilFontFamily.current
  val context = LocalContext.current
  val isColoredCard = !isHiddenStyle && (
    precomputedTheme?.let { !it.isDefaultPlainCard }
      ?: note.color.lowercase().let { it.isNotEmpty() && it != "plain" && it != "white" }
    )
  val cardInk = if (isHiddenStyle) colors.text else (precomputedTheme?.cardInk ?: colors.noteOnSurfaceColor(note.color))
  val cardMuted = if (isHiddenStyle) colors.muted else (precomputedTheme?.cardMuted ?: colors.noteMutedOnSurfaceColor(note.color))
  val cardTonalPillBg = when {
    isHiddenStyle -> colors.accentContainer
    precomputedTheme != null -> precomputedTheme.tonalPillBg
    isColoredCard -> colors.noteTonalColor(note.color)
    else -> colors.accentContainer
  }
  val cardTonalPillInk = when {
    isHiddenStyle -> colors.onAccentContainer
    precomputedTheme != null -> precomputedTheme.tonalPillInk
    isColoredCard -> cardInk
    else -> colors.onAccentContainer
  }

  // Pre-trimmed plain-text preview and decoded metadata cached per content/label/meta change
  // so fast scrolling never runs rich-text or Markdown parsing per frame while label edits update immediately.
  val preview = precomputedPreview ?: remember(
    note.id,
    note.updatedAt,
    note.labels,
    note.checklistJson,
    note.reminderTime,
    note.intentTag,
    moveTickedToBottom,
    showSelfDestructBadge,
    smartLinkSaverEnabled
  ) {
    NotePreviewCache.getOrBuildPreview(
      note = note,
      moveTickedToBottom = moveTickedToBottom,
      showSelfDestructBadge = showSelfDestructBadge,
      smartLinkSaverEnabled = smartLinkSaverEnabled
    )
  }

  Column(modifier = Modifier.fillMaxWidth()) {
    if (preview.isBiometricLocked || preview.isReceivedProtected) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        val typeScale = VeilThemeTokens.typographyPrefs.scale
        Text(
          text = note.title.ifBlank { if (preview.isReceivedProtected) "Protected note" else "Untitled" },
          fontFamily = activeFontFamily,
          style = VeilThemeTokens.cardTitleStyle.copy(
            fontFamily = activeFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = (16.5f * typeScale).sp,
            lineHeight = (22f * typeScale).sp
          ),
          color = if (note.title.isNotBlank()) cardInk else cardMuted,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
          modifier = Modifier.weight(1f)
        )
        if (preview.isReceivedProtected) {
          VeilIcons.ShieldCheckOutline(
            tint = if (isColoredCard) cardInk else colors.accent,
            size = 15.dp
          )
        } else if (showLockIconOnLockedCards) {
          VeilIcons.LockOutline(
            tint = cardMuted.copy(alpha = 0.78f),
            size = 14.dp
          )
        }
      }
      if (showNotePills && preview.selfDestructBadge.isNotEmpty()) {
        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (isHiddenStyle) colors.surface else cardTonalPillBg)
            .padding(horizontal = 8.dp, vertical = 3.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
          Text(
            text = "⏱ ${preview.selfDestructBadge}",
            style = VeilThemeTokens.labelChipStyle,
            color = if (isHiddenStyle) colors.accent else cardTonalPillInk,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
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
          model = ImageRequest.Builder(context)
            .data(CryptoVaultManager.resolveReadableFile(context, preview.validImages[0]))
            .size(360, 240)
            .allowHardware(true)
            .crossfade(120)
            .build(),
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
              model = ImageRequest.Builder(context)
                .data(CryptoVaultManager.resolveReadableFile(context, path))
                .size(260, 200)
                .allowHardware(true)
                .crossfade(120)
                .build(),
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

    val typeScale = VeilThemeTokens.typographyPrefs.scale
    if (note.title.isNotEmpty()) {
      Text(
        text = note.title,
        fontFamily = activeFontFamily,
        style = VeilThemeTokens.cardTitleStyle.copy(
          fontFamily = activeFontFamily,
          fontWeight = FontWeight.Bold,
          fontSize = (16.5f * typeScale).sp,
          lineHeight = (22f * typeScale).sp
        ),
        color = cardInk,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
      )
      if (preview.plainBodyPreview.isNotEmpty() || preview.hasDoodle || preview.orderedChecklist.isNotEmpty()) {
        Spacer(modifier = Modifier.height(5.dp))
      }
    }

    if (preview.hasDoodle) {
      val thumbHeight = if (preview.isTallDoodle) 144.dp else 88.dp
      DoodleThumbnail(
        strokes = preview.doodleStrokes,
        sourceAspectRatio = preview.doodleAspectRatio,
        cacheKey = "${note.id}_${note.updatedAt}",
        isTall = preview.isTallDoodle,
        modifier = Modifier
          .fillMaxWidth()
          .height(thumbHeight)
          .clip(RoundedCornerShape(10.dp))
          .background(if (isColoredCard) cardTonalPillBg else colors.surface.copy(alpha = 0.72f))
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
              tint = cardMuted,
              accent = if (isColoredCard) cardInk else colors.accent
            )
            Text(
              text = item.text,
              fontFamily = activeFontFamily,
              style = VeilThemeTokens.cardBodyStyle.copy(
                fontFamily = activeFontFamily,
                textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
              ),
              color = if (item.checked) cardMuted else cardInk,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }
    } else if (preview.plainBodyPreview.isNotEmpty()) {
      Text(
        text = preview.plainBodyPreview,
        fontFamily = activeFontFamily,
        style = VeilThemeTokens.cardBodyStyle.copy(
          fontFamily = activeFontFamily,
          fontWeight = FontWeight.Normal,
          fontSize = (13.5f * typeScale).sp,
          lineHeight = (19.5f * typeScale).sp
        ),
        color = cardInk.copy(alpha = 0.70f),
        maxLines = 6,
        overflow = TextOverflow.Ellipsis
      )
    }

    if (showNotePills && preview.selfDestructBadge.isNotEmpty()) {
      Spacer(modifier = Modifier.height(8.dp))
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(if (isHiddenStyle) colors.surface else cardTonalPillBg)
          .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        Text(
          text = "⏱ ${preview.selfDestructBadge}",
          style = VeilThemeTokens.labelChipStyle,
          color = if (isHiddenStyle) colors.accent else cardTonalPillInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    if (showNotePills && preview.reminderLabel.isNotEmpty()) {
      val chipTint = when {
        preview.reminderPast -> cardMuted
        isHiddenStyle -> colors.accent
        else -> cardTonalPillInk
      }
      val chipBg = when {
        preview.reminderPast -> (if (isColoredCard) cardTonalPillBg else colors.bg).copy(alpha = 0.55f)
        isHiddenStyle -> colors.surface
        else -> cardTonalPillBg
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
      val pillShape = RoundedCornerShape(50)
      val pillBorderColor = if (isColoredCard) cardInk.copy(alpha = 0.16f) else colors.accent.copy(alpha = 0.24f)
      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
        modifier = Modifier.fillMaxWidth()
      ) {
        preview.labelList.forEach { tag ->
          Box(
            modifier = Modifier
              .clip(pillShape)
              .background(if (isHiddenStyle) colors.surface else cardTonalPillBg)
              .border(0.75.dp, pillBorderColor, pillShape)
              .padding(horizontal = 8.dp, vertical = 3.dp)
          ) {
            Text(
              text = tag,
              style = VeilThemeTokens.labelChipStyle,
              color = if (isHiddenStyle) colors.accent else cardTonalPillInk,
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
  sourceAspectRatio: Float = 0f,
  cacheKey: String = "",
  isTall: Boolean = false,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val palette = remember(colors) { colors.drawingPalette() }
  val density = LocalDensity.current.density

  val cachedBitmap = remember(cacheKey, strokes.size, strokes.hashCode(), palette, sourceAspectRatio, isTall) {
    if (strokes.isEmpty() || cacheKey.isEmpty()) {
      null
    } else {
      NotePreviewCache.getOrRenderDoodleThumbnail(
        cacheKey = cacheKey,
        strokes = strokes,
        palette = palette,
        sourceAspectRatio = sourceAspectRatio,
        widthPx = 320,
        heightPx = if (isTall) 280 else 180,
        density = density
      )
    }
  }

  Box(modifier = modifier) {
    if (cachedBitmap != null) {
      Image(
        bitmap = cachedBitmap,
        contentDescription = "Drawing preview",
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .padding(6.dp)
      )
    } else {
      Canvas(
        modifier = Modifier
          .matchParentSize()
          .padding(6.dp)
          .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
      ) {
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
          drawFittedThumbnailStrokes(
            strokes = strokes,
            palette = palette,
            sourceAspectRatio = sourceAspectRatio,
            widthScale = 0.48f
          )
        }
      }
    }
  }
}
