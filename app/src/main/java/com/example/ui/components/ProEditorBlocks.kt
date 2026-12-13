package com.example.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CodeBlockData
import com.example.data.NoteImageHelper
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Docked 1-click Self-Destruct timer sheet directly above the editor bottom bar:
 * Off, 1 Hour, 24 Hours, 7 Days — opaque tonal surface matching the active note hue.
 */
@Composable
fun SelfDestructQuickPopup(
  currentExpiresAt: Long,
  onSelectDurationMs: (Long) -> Unit, // 0L = Off, > 0L = duration from now
  modifier: Modifier = Modifier,
  sheetBg: Color = VeilThemeTokens.colors.surface,
  tonalColor: Color = VeilThemeTokens.colors.bg
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(22.dp)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.09f)
  val now = System.currentTimeMillis()
  val remainingHours = if (currentExpiresAt > now) (currentExpiresAt - now) / 3_600_000.0 else 0.0

  val selectedKey = when {
    currentExpiresAt <= 0L -> "off"
    remainingHours <= 1.2 -> "1h"
    remainingHours <= 25.0 -> "24h"
    else -> "7d"
  }

  val options = listOf(
    Triple("off", "Off", 0L),
    Triple("1h", "1 Hour", 3_600_000L),
    Triple("24h", "24 Hours", 86_400_000L),
    Triple("7d", "7 Days", 7L * 86_400_000L)
  )

  Column(
    modifier = modifier
      .fillMaxWidth()
      .shadow(
        elevation = 6.dp,
        shape = shape,
        ambientColor = colors.toolbarShadow,
        spotColor = colors.toolbarShadow
      )
      .clip(shape)
      .background(sheetBg)
      .border(1.dp, borderColor, shape)
      .pointerInput(Unit) { detectTapGestures { } }
      .padding(horizontal = 16.dp, vertical = 14.dp)
      .testTag("self_destruct_popup"),
    verticalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      VeilIcons.HourglassOutline(
        tint = if (currentExpiresAt > 0L) colors.accent else colors.muted,
        size = 16.dp
      )
      Text(
        text = "Self-destruct timer",
        style = VeilTextStyles.cardTitle.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
      Spacer(modifier = Modifier.weight(1f))
      if (currentExpiresAt > now) {
        Text(
          text = "⏱ ${formatCountdownBadge(currentExpiresAt, now)}",
          style = VeilTextStyles.labelChip,
          color = colors.accent
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      options.forEach { (key, label, durationMs) ->
        val active = selectedKey == key
        Box(
          modifier = Modifier
            .weight(1f)
            .height(38.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) colors.accentContainer else tonalColor)
            .then(
              if (active) Modifier.border(1.dp, colors.accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
              else Modifier
            )
            .tactilePress(scaleDown = 0.92f, hapticOnClick = true) {
              onSelectDurationMs(durationMs)
            }
            .testTag("self_destruct_option_$key"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = label,
            style = VeilTextStyles.labelChip.copy(
              fontSize = 12.sp,
              fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (active) colors.onAccentContainer else colors.text,
            maxLines = 1
          )
        }
      }
    }
  }
}

/**
 * Clean subtly shaded rounded Prompt / Code Block with raw text (no Markdown parsing),
 * collapsible preview above 7 lines, and one-tap Copy button.
 */
@Composable
fun CopyableCodeBlockCard(
  block: CodeBlockData,
  isReadOnlyMode: Boolean,
  allowCopy: Boolean = true,
  tonalSurfaceColor: Color = VeilThemeTokens.colors.bg,
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  isColoredNote: Boolean = false,
  onTextChange: (String) -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  var justCopied by remember(block.id) { mutableStateOf(false) }

  var tfValue by remember(block.id) { mutableStateOf(TextFieldValue(block.text)) }
  LaunchedEffect(block.text) {
    if (tfValue.text != block.text) {
      tfValue = TextFieldValue(block.text, TextRange(block.text.length))
    }
  }

  val explicitLineCount = remember(block.text) { block.text.lines().size }
  var visualLineCount by remember(block.id) { mutableIntStateOf(explicitLineCount) }
  val isLongBlock = explicitLineCount > 7 || visualLineCount > 7
  var isExpanded by remember(block.id) { mutableStateOf(explicitLineCount <= 7) }

  val containerBg = if (isColoredNote) {
    tonalSurfaceColor.copy(alpha = 0.88f)
  } else if (colors.isDark) {
    colors.bg.copy(alpha = 0.72f)
  } else {
    colors.bg.copy(alpha = 0.92f)
  }
  val borderTint = if (isColoredNote) contentInk.copy(alpha = 0.16f) else colors.hiddenBorder.copy(alpha = 0.55f)
  val copyActiveBg = if (isColoredNote) contentInk else colors.accent
  val copyActiveInk = if (isColoredNote) {
    if (contentInk.luminance() > 0.45f) Color(0xFF141420) else Color.White
  } else {
    colors.onAccent
  }
  val copyIdleBg = if (isColoredNote) contentInk.copy(alpha = 0.12f) else colors.accentContainer
  val copyIdleInk = if (isColoredNote) contentInk else colors.onAccentContainer
  val shape = RoundedCornerShape(14.dp)

  Column(
    modifier = modifier
      .fillMaxWidth()
      .clip(shape)
      .background(containerBg)
      .border(1.dp, borderTint, shape)
      .animateContentSize()
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("code_block_${block.id}"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        VeilIcons.CodeOutline(tint = mutedInk, size = 14.dp)
        Text(
          text = "PROMPT / CODE",
          style = VeilTextStyles.labelChip.copy(fontSize = 10.sp, letterSpacing = 0.5.sp),
          color = mutedInk
        )
      }

      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        if (isLongBlock) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(contentInk.copy(alpha = 0.08f))
              .clickable { isExpanded = !isExpanded }
              .padding(horizontal = 8.dp, vertical = 4.dp)
              .testTag("code_block_toggle_${block.id}")
          ) {
            Text(
              text = if (isExpanded) "Collapse" else "Expand",
              style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
              color = mutedInk
            )
          }
        }

        if (allowCopy) {
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(if (justCopied) copyActiveBg else copyIdleBg)
              .tactilePress(scaleDown = 0.92f, hapticOnClick = true) {
                NoteImageHelper.copyTextToClipboard(context, "Snippet", block.text)
                justCopied = true
                scope.launch {
                  delay(1800L)
                  justCopied = false
                }
              }
              .padding(horizontal = 9.dp, vertical = 4.dp)
              .testTag("code_block_copy_${block.id}"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            if (justCopied) {
              VeilIcons.CheckOutline(tint = copyActiveInk, size = 12.dp)
              Text(
                text = "Copied!",
                style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                color = copyActiveInk
              )
            } else {
              VeilIcons.CopyOutline(tint = copyIdleInk, size = 12.dp)
              Text(
                text = "Copy",
                style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                color = copyIdleInk
              )
            }
          }
        }

        if (!isReadOnlyMode) {
          Box(
            modifier = Modifier
              .size(24.dp)
              .clip(CircleShape)
              .clickable { onDelete() }
              .semantics { contentDescription = "Remove code block" }
              .testTag("code_block_delete_${block.id}"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.Close(tint = mutedInk, size = 13.dp)
          }
        }
      }
    }

    val monoStyle = VeilThemeTokens.editorBodyStyle.copy(
      fontFamily = FontFamily.Monospace,
      fontSize = (13.5f * VeilThemeTokens.typographyPrefs.scale).sp,
      lineHeight = (20.5f * VeilThemeTokens.typographyPrefs.scale).sp,
      color = contentInk
    )

    if (isReadOnlyMode || (isLongBlock && !isExpanded)) {
      Text(
        text = block.text.ifBlank { "Empty snippet" },
        style = monoStyle,
        color = if (block.text.isBlank()) mutedInk.copy(alpha = 0.55f) else contentInk,
        maxLines = if (isLongBlock && !isExpanded) 7 else Int.MAX_VALUE,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { result -> visualLineCount = result.lineCount },
        modifier = Modifier
          .fillMaxWidth()
          .then(
            if (isLongBlock && !isExpanded) {
              Modifier.clickable { isExpanded = true }
            } else {
              Modifier
            }
          )
      )
      if (isLongBlock && !isExpanded) {
        Text(
          text = "Tap Expand to view or edit all ${maxOf(explicitLineCount, visualLineCount)} lines",
          style = VeilTextStyles.labelChip.copy(fontSize = 11.sp),
          color = if (isColoredNote) contentInk else colors.accent,
          modifier = Modifier
            .clickable { isExpanded = true }
            .padding(top = 2.dp)
        )
      }
    } else {
      BasicTextField(
        value = tfValue,
        onValueChange = { next ->
          tfValue = next
          if (next.text != block.text) {
            onTextChange(next.text)
          }
        },
        textStyle = monoStyle,
        cursorBrush = SolidColor(if (isColoredNote) contentInk else colors.accent),
        visualTransformation = VisualTransformation.None,
        keyboardOptions = KeyboardOptions(autoCorrectEnabled = false),
        onTextLayout = { result -> visualLineCount = result.lineCount },
        decorationBox = { inner ->
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .defaultMinSize(minHeight = 44.dp)
          ) {
            if (tfValue.text.isEmpty()) {
              Text(
                text = "Paste a prompt, command, or code snippet…",
                style = monoStyle,
                color = mutedInk.copy(alpha = 0.55f)
              )
            }
            inner()
          }
        },
        modifier = Modifier
          .fillMaxWidth()
          .testTag("code_block_input_${block.id}")
      )
    }
  }
}
