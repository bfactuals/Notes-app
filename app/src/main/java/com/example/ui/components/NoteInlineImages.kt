package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import java.io.File
import kotlin.math.abs

/**
 * Keep-style compact inline image card for interleaved note blocks:
 * - Clean compact thumbnail (140..220dp, rounded 14dp, ContentScale.Crop) with zero permanent clutter.
 * - Normal state: 1-Tap & Double-Tap immediately open FullScreenImageViewer.
 * - Long-Press: selects card with accent border and floating bar (Crop Pan + Delete).
 * - Crop Pan mode: smooth vertical drag adjusts vertical alignment bias; Double-Tap still opens full screen.
 */
@Composable
fun InlineNoteImageCard(
  imagePath: String,
  imageIndex: Int,
  cropBias: Float,
  isSelected: Boolean,
  isCropPanActive: Boolean,
  isEditable: Boolean,
  onSelectImage: (String?) -> Unit,
  onToggleCropPan: () -> Unit,
  onCropBiasChange: (Float) -> Unit,
  onGestureLockChanged: (Boolean) -> Unit,
  onOpenFullScreen: () -> Unit,
  onDeleteImage: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val cardShape = RoundedCornerShape(14.dp)

  val latestCropBias by rememberUpdatedState(cropBias)
  val latestOnCropBiasChange by rememberUpdatedState(onCropBiasChange)
  val latestOnGestureLock by rememberUpdatedState(onGestureLockChanged)
  val latestOnOpenFullScreen by rememberUpdatedState(onOpenFullScreen)
  val latestOnSelect by rememberUpdatedState(onSelectImage)
  var lastTapUpMs by remember(imagePath) { mutableLongStateOf(0L) }

  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 140.dp, max = 220.dp)
        .height(190.dp)
        .clip(cardShape)
        .background(colors.surface)
        .then(
          if (isSelected && isEditable) {
            Modifier.border(2.5.dp, colors.accent, cardShape)
          } else {
            Modifier.border(1.dp, colors.cardBorder, cardShape)
          }
        )
        .then(
          when {
            !isEditable || !isSelected -> {
              // Normal state: 1-Tap (and rapid double-tap) opens FullScreenImageViewer immediately;
              // Long-Press selects the image for Crop Pan + Delete.
              Modifier.pointerInput(imagePath, isEditable) {
                detectTapGestures(
                  onTap = { latestOnOpenFullScreen() },
                  onLongPress = {
                    if (isEditable) {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      latestOnSelect(imagePath)
                    }
                  }
                )
              }
            }
            !isCropPanActive -> {
              // Selected state (not panning): Double-Tap opens FullScreenImageViewer; single tap deselects.
              Modifier.pointerInput(imagePath, true, false) {
                detectTapGestures(
                  onTap = { latestOnSelect(null) },
                  onDoubleTap = { latestOnOpenFullScreen() }
                )
              }
            }
            else -> {
              // Crop Pan active: vertical drag pans vertical Alignment bias smoothly;
              // Double-Tap still opens FullScreenImageViewer.
              Modifier.pointerInput(imagePath, true, true) {
                val touchSlop = viewConfiguration.touchSlop
                awaitEachGesture {
                  val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                  var isPanning = false
                  var totalDy = 0f
                  var totalDx = 0f
                  var movedBeyondTap = false
                  var biasLocal = latestCropBias
                  try {
                    while (true) {
                      val event = awaitPointerEvent(
                        pass = if (isPanning) PointerEventPass.Initial else PointerEventPass.Main
                      )
                      val change = event.changes.firstOrNull { it.id == down.id } ?: break
                      if (!change.pressed) {
                        if (isPanning) {
                          change.consume()
                        } else if (!movedBeyondTap && !change.isConsumed) {
                          change.consume()
                          val nowMs = System.currentTimeMillis()
                          if (nowMs - lastTapUpMs in 1L..340L) {
                            lastTapUpMs = 0L
                            latestOnOpenFullScreen()
                          } else {
                            lastTapUpMs = nowMs
                          }
                        }
                        break
                      }
                      val delta = change.positionChange()
                      totalDx += abs(delta.x)
                      totalDy += abs(delta.y)
                      if (totalDx > touchSlop || totalDy > touchSlop) {
                        movedBeyondTap = true
                      }
                      if (!isPanning && totalDy > touchSlop && totalDy >= totalDx) {
                        isPanning = true
                        latestOnGestureLock(true)
                      }
                      if (isPanning) {
                        change.consume()
                        val sensitivityPx = size.height.coerceAtLeast(160).toFloat() * 1.25f
                        biasLocal = (biasLocal - (delta.y / sensitivityPx)).coerceIn(-1f, 1f)
                        latestOnCropBiasChange(biasLocal)
                      }
                    }
                  } finally {
                    if (isPanning) {
                      latestOnGestureLock(false)
                    }
                  }
                }
              }
            }
          }
        )
        .testTag("note_image_$imageIndex")
    ) {
      AsyncImage(
        model = ImageRequest.Builder(context)
          .data(File(imagePath))
          .crossfade(true)
          .build(),
        contentDescription = "Attached note image",
        contentScale = ContentScale.Crop,
        alignment = BiasAlignment(0f, cropBias.coerceIn(-1f, 1f)),
        modifier = Modifier.fillMaxSize()
      )

      if (isSelected && isCropPanActive && isEditable) {
        Box(
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xB80E1018))
            .padding(horizontal = 10.dp, vertical = 4.dp)
        ) {
          Text(
            text = "Drag ↕ to crop pan · Double-tap full screen",
            style = VeilTextStyles.meta.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium),
            color = Color.White
          )
        }
      }
    }

    AnimatedVisibility(
      visible = isSelected && isEditable,
      enter = fadeIn() + expandVertically(),
      exit = fadeOut() + shrinkVertically()
    ) {
      val pillShape = RoundedCornerShape(22.dp)
      Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
      ) {
        Row(
          modifier = Modifier
            .shadow(
              elevation = 8.dp,
              shape = pillShape,
              ambientColor = colors.shadow,
              spotColor = colors.shadow
            )
            .clip(pillShape)
            .background(colors.surface)
            .border(1.dp, colors.accent.copy(alpha = 0.30f), pillShape)
            .padding(horizontal = 6.dp, vertical = 5.dp)
            .testTag("selected_image_action_bar"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          val cropBg = if (isCropPanActive) colors.accent else colors.accentContainer
          val cropTint = if (isCropPanActive) colors.onAccent else colors.onAccentContainer
          ImageFloatingPillButton(
            label = if (isCropPanActive) "Crop Pan ✓" else "Crop Pan",
            tint = cropTint,
            bgColor = cropBg,
            testTag = "selected_image_crop_pan",
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onToggleCropPan()
            },
            icon = { VeilIcons.ImageOutline(tint = cropTint, size = 14.dp) }
          )
          ImageFloatingPillButton(
            label = "Delete",
            tint = colors.doodlePink,
            bgColor = colors.doodlePink.copy(alpha = 0.13f),
            testTag = "selected_image_delete",
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onDeleteImage()
            },
            icon = { VeilIcons.Trash(tint = colors.doodlePink, size = 14.dp) }
          )
        }
      }
    }
  }
}

@Composable
private fun ImageFloatingPillButton(
  label: String,
  tint: Color,
  bgColor: Color,
  testTag: String,
  onClick: () -> Unit,
  icon: @Composable () -> Unit
) {
  val chipShape = RoundedCornerShape(16.dp)
  Row(
    modifier = Modifier
      .height(34.dp)
      .clip(chipShape)
      .background(bgColor)
      .tactilePress(scaleDown = 0.94f, hapticOnClick = false, role = Role.Button, onClick = onClick)
      .padding(horizontal = 12.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    icon()
    Text(
      text = label,
      style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
      color = tint,
      maxLines = 1
    )
  }
}
