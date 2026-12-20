package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Clean 2-Row x 4-Column "+" Insert Menu:
 * Row 1: Image | Draw | Checklist | Code (long-press -> Secret Scratch Card)
 * Row 2: Voice | Song | Music | Date (1-tap date, 2-tap date+time)
 * Strictly preserves all existing tap, double-tap, and long-press gestures.
 */
@Composable
fun InsertMenuSheet(
  sheetBg: Color,
  tonalColor: Color = VeilThemeTokens.colors.bg,
  contentInk: Color = VeilThemeTokens.colors.text,
  isColoredNote: Boolean = false,
  isSongActive: Boolean = false,
  isMusicPlaying: Boolean = false,
  onAddImage: () -> Unit,
  onTakePhoto: () -> Unit,
  onFullPageDrawing: () -> Unit,
  onInlineDrawBox: () -> Unit,
  onDrawOverNote: () -> Unit,
  onChecklist: () -> Unit,
  onInsertCodeBlock: () -> Unit,
  onInsertScratchCard: () -> Unit,
  onVoiceNote: () -> Unit,
  onDirectVoiceCapture: () -> Unit,
  onOpenSong: () -> Unit,
  onOpenMusic: () -> Unit,
  onInsertDate: () -> Unit,
  onInsertDateTime: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(22.dp)
  val borderColor = if (sheetBg.luminance() < 0.45f) {
    Color.White.copy(alpha = 0.12f)
  } else {
    Color.Black.copy(alpha = 0.09f)
  }
  var isScratchTileActive by remember { mutableStateOf(false) }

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
      .padding(10.dp)
      .testTag("insert_tools_panel"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    // Row 1: Image | Draw | Checklist | Code (Long-press -> Scratch)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
      InsertGridTile(
        label = "Image",
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        active = false,
        tag = "insert_tile_image",
        icon = { tint -> VeilIcons.ImageOutline(tint = tint, size = 21.dp) },
        onTap = onAddImage,
        onDoubleTap = onTakePhoto,
        modifier = Modifier.weight(1f)
      )
      InsertGridTile(
        label = "Draw",
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        active = false,
        tag = "insert_tile_draw",
        icon = { tint -> VeilIcons.Pen(tint = tint, size = 21.dp) },
        onTap = onFullPageDrawing,
        onDoubleTap = onInlineDrawBox,
        onLongPress = onDrawOverNote,
        modifier = Modifier.weight(1f)
      )
      InsertGridTile(
        label = "Checklist",
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        active = false,
        tag = "insert_tile_checklist",
        icon = { tint -> VeilIcons.Checklist(tint = tint, size = 21.dp) },
        onTap = onChecklist,
        modifier = Modifier.weight(1f)
      )
      InsertGridTile(
        label = if (isScratchTileActive) "Scratch" else "Code",
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        active = isScratchTileActive,
        tag = if (isScratchTileActive) "insert_tile_scratch" else "insert_tile_code",
        icon = { tint ->
          if (isScratchTileActive) {
            VeilIcons.SparklesOutline(tint = tint, size = 21.dp)
          } else {
            VeilIcons.CodeOutline(tint = tint, size = 21.dp)
          }
        },
        onTap = {
          if (isScratchTileActive) {
            isScratchTileActive = false
            onInsertScratchCard()
          } else {
            onInsertCodeBlock()
          }
        },
        onLongPress = {
          isScratchTileActive = !isScratchTileActive
        },
        modifier = Modifier.weight(1f)
      )
    }

    // Row 2: Voice | Song | Music | Date
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
      InsertGridTile(
        label = "Voice",
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        active = false,
        tag = "insert_tile_voice",
        icon = { tint -> VeilIcons.Mic(tint = tint, size = 21.dp) },
        onTap = onVoiceNote,
        onDoubleTap = onDirectVoiceCapture,
        modifier = Modifier.weight(1f)
      )
      InsertGridTile(
        label = "Song",
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        active = isSongActive,
        tag = "insert_tile_song",
        icon = { tint -> SongDiscOutlineIcon(tint = tint, size = 21.dp) },
        onTap = onOpenSong,
        modifier = Modifier.weight(1f)
      )
      InsertGridTile(
        label = "Music",
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        active = isMusicPlaying && !isSongActive,
        tag = "insert_tile_music",
        icon = { tint -> MusicNoteOutlineIcon(tint = tint, size = 21.dp) },
        onTap = onOpenMusic,
        modifier = Modifier.weight(1f)
      )
      InsertGridTile(
        label = "Date",
        tonalColor = tonalColor,
        contentInk = contentInk,
        isColoredNote = isColoredNote,
        active = false,
        tag = "insert_tile_date",
        icon = { tint -> CalendarDateOutlineIcon(tint = tint, size = 21.dp) },
        onTap = onInsertDate,
        onDoubleTap = onInsertDateTime,
        modifier = Modifier.weight(1f)
      )
    }
  }
}

@Composable
private fun InsertGridTile(
  label: String,
  tonalColor: Color,
  contentInk: Color = VeilThemeTokens.colors.text,
  isColoredNote: Boolean = false,
  active: Boolean,
  tag: String,
  icon: @Composable (Color) -> Unit,
  onTap: () -> Unit,
  onDoubleTap: (() -> Unit)? = null,
  onLongPress: (() -> Unit)? = null,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val tileBg = when {
    active && isColoredNote -> contentInk
    active -> colors.accentContainer
    else -> tonalColor.copy(alpha = 0.80f)
  }
  val tileInk = when {
    active && isColoredNote -> if (contentInk.luminance() > 0.45f) Color(0xFF181826) else Color.White
    active -> colors.onAccentContainer
    else -> contentInk
  }

  Box(
    modifier = modifier
      .heightIn(min = 68.dp)
      .clip(RoundedCornerShape(15.dp))
      .background(tileBg)
      .pointerInput(onTap, onDoubleTap, onLongPress) {
        detectTapGestures(
          onTap = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onTap()
          },
          onDoubleTap = if (onDoubleTap != null) {
            {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onDoubleTap()
            }
          } else null,
          onLongPress = if (onLongPress != null) {
            {
              haptic.performHapticFeedback(HapticFeedbackType.LongPress)
              onLongPress()
            }
          } else null
        )
      }
      .padding(horizontal = 4.dp, vertical = 10.dp)
      .semantics { contentDescription = label }
      .testTag(tag),
    contentAlignment = Alignment.Center
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
      Box(contentAlignment = Alignment.TopEnd) {
        icon(tileInk)
        if (active) {
          Box(
            modifier = Modifier
              .offset(x = 4.dp, y = (-2).dp)
              .size(6.dp)
              .clip(CircleShape)
              .background(if (isColoredNote) tileInk else colors.accent)
          )
        }
      }
      Text(
        text = label,
        style = VeilTextStyles.labelChip.copy(
          fontSize = 11.5.sp,
          fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
        ),
        color = tileInk,
        maxLines = 1
      )
    }
  }
}

@Composable
fun MusicNoteOutlineIcon(
  tint: Color,
  size: Dp = 20.dp,
  modifier: Modifier = Modifier
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension
    val strokeW = s * 0.085f
    val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val path = Path().apply {
      moveTo(s * 0.38f, s * 0.72f)
      lineTo(s * 0.38f, s * 0.24f)
      lineTo(s * 0.80f, s * 0.16f)
      lineTo(s * 0.80f, s * 0.64f)
    }
    drawPath(path = path, color = tint, style = stroke)
    drawCircle(
      color = tint,
      radius = s * 0.115f,
      center = Offset(s * 0.28f, s * 0.74f),
      style = stroke
    )
    drawCircle(
      color = tint,
      radius = s * 0.115f,
      center = Offset(s * 0.70f, s * 0.66f),
      style = stroke
    )
  }
}

@Composable
fun SongDiscOutlineIcon(
  tint: Color,
  size: Dp = 20.dp,
  modifier: Modifier = Modifier
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension
    val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val center = Offset(s * 0.5f, s * 0.5f)
    drawCircle(color = tint, radius = s * 0.38f, center = center, style = stroke)
    drawCircle(color = tint, radius = s * 0.12f, center = center, style = stroke)
    drawArc(
      color = tint,
      startAngle = 205f,
      sweepAngle = 55f,
      useCenter = false,
      topLeft = Offset(s * 0.25f, s * 0.25f),
      size = Size(s * 0.5f, s * 0.5f),
      style = Stroke(width = s * 0.07f, cap = StrokeCap.Round)
    )
  }
}

@Composable
fun CalendarDateOutlineIcon(
  tint: Color,
  size: Dp = 20.dp,
  modifier: Modifier = Modifier
) {
  Canvas(modifier = modifier.size(size)) {
    val s = this.size.minDimension
    val stroke = Stroke(width = s * 0.085f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawRoundRect(
      color = tint,
      topLeft = Offset(s * 0.15f, s * 0.22f),
      size = Size(s * 0.70f, s * 0.63f),
      cornerRadius = CornerRadius(s * 0.12f, s * 0.12f),
      style = stroke
    )
    drawLine(
      color = tint,
      start = Offset(s * 0.16f, s * 0.42f),
      end = Offset(s * 0.84f, s * 0.42f),
      strokeWidth = s * 0.08f
    )
    drawLine(
      color = tint,
      start = Offset(s * 0.34f, s * 0.13f),
      end = Offset(s * 0.34f, s * 0.27f),
      strokeWidth = s * 0.085f,
      cap = StrokeCap.Round
    )
    drawLine(
      color = tint,
      start = Offset(s * 0.66f, s * 0.13f),
      end = Offset(s * 0.66f, s * 0.27f),
      strokeWidth = s * 0.085f,
      cap = StrokeCap.Round
    )
    drawCircle(color = tint, radius = s * 0.055f, center = Offset(s * 0.50f, s * 0.62f))
  }
}
