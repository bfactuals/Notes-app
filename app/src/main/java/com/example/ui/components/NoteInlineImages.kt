package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import java.io.File
import kotlin.math.abs

/**
 * Clean zero-clutter inline image card:
 * - Single tap selects the image and reveals top-right '⋮' action button + bottom-right 44dp resize handle.
 * - Double-tap opens FullScreenImageViewer immediately.
 * - Dragging the bottom-right 44dp handle smoothly resizes height (120dp–520dp) without parent scroll stealing drag.
 * - When Crop mode is active (from '⋮' → Crop), smooth vertical drag pans crop alignment.
 */
@Composable
fun InlineNoteImageCard(
  imagePath: String,
  imageIndex: Int,
  heightDp: Float = 190f,
  cropBias: Float,
  isSelected: Boolean,
  isCropPanActive: Boolean,
  isEditable: Boolean,
  onSelectImage: (String?) -> Unit,
  onOpenMenu: () -> Unit = {},
  onToggleCropPan: () -> Unit,
  onCropBiasChange: (Float) -> Unit,
  onResizeHeight: (Float) -> Unit = {},
  onGestureLockChanged: (Boolean) -> Unit,
  onOpenFullScreen: () -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val cardShape = RoundedCornerShape(14.dp)

  var localHeightDp by remember(imagePath) { mutableFloatStateOf(heightDp.coerceIn(120f, 520f)) }
  var isActivelyResizing by remember(imagePath) { mutableStateOf(false) }

  LaunchedEffect(heightDp, isActivelyResizing) {
    if (!isActivelyResizing) {
      localHeightDp = heightDp.coerceIn(120f, 520f)
    }
  }

  val latestCropBias by rememberUpdatedState(cropBias)
  val latestOnCropBiasChange by rememberUpdatedState(onCropBiasChange)
  val latestOnResizeHeight by rememberUpdatedState(onResizeHeight)
  val latestOnGestureLock by rememberUpdatedState(onGestureLockChanged)
  val latestOnOpenFullScreen by rememberUpdatedState(onOpenFullScreen)
  val latestOnSelect by rememberUpdatedState(onSelectImage)
  val latestIsSelected by rememberUpdatedState(isSelected)
  var lastTapUpMs by remember(imagePath) { mutableLongStateOf(0L) }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .height(localHeightDp.coerceIn(120f, 520f).dp)
      .clip(cardShape)
      .background(colors.surface)
      .then(
        if ((isSelected || isActivelyResizing) && isEditable) {
          Modifier.border(2.dp, colors.accent, cardShape)
        } else {
          Modifier.border(1.dp, colors.cardBorder, cardShape)
        }
      )
      .then(
        when {
          !isEditable -> {
            Modifier.pointerInput(imagePath, false) {
              detectTapGestures(onTap = { latestOnOpenFullScreen() })
            }
          }
          !isCropPanActive -> {
            Modifier.pointerInput(imagePath, true, false) {
              detectTapGestures(
                onTap = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  latestOnSelect(if (latestIsSelected) null else imagePath)
                },
                onDoubleTap = { latestOnOpenFullScreen() }
              )
            }
          }
          else -> {
            Modifier.pointerInput(imagePath, true, true) {
              val touchSlop = viewConfiguration.touchSlop
              awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = true, pass = PointerEventPass.Main)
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
          .zIndex(8f)
          .clip(RoundedCornerShape(14.dp))
          .background(Color(0xC80E1018))
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button, onClick = onToggleCropPan)
          .padding(horizontal = 12.dp, vertical = 5.dp)
          .testTag("crop_pan_done_pill")
      ) {
        Text(
          text = "Drag ↕ · Done",
          style = VeilTextStyles.meta.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
          color = Color.White
        )
      }
    }

    // Compact top-right '⋮' button when image is selected (clear of bottom-right resize handle)
    if (isSelected && isEditable) {
      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .padding(8.dp)
          .zIndex(9f)
          .size(28.dp)
          .shadow(3.dp, CircleShape, ambientColor = colors.shadow, spotColor = colors.shadow)
          .clip(CircleShape)
          .background(colors.surface.copy(alpha = 0.94f))
          .border(1.dp, colors.cardBorder, CircleShape)
          .tactilePress(scaleDown = 0.88f, hapticOnClick = true, role = Role.Button, onClick = onOpenMenu)
          .semantics { contentDescription = "Image options" }
          .testTag("selected_image_more_button"),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.MoreVert(tint = colors.text, size = 16.dp)
      }

      // Dedicated 44dp bottom-right resize drag handle (root-coordinate deltas prevent layout feedback jitter)
      var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
      Box(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .zIndex(10f)
          .size(44.dp)
          .onGloballyPositioned { handleCoords = it }
          .pointerInput(imagePath) {
            awaitEachGesture {
              val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
              down.consume()
              val startRoot = handleCoords?.takeIf { it.isAttached }?.localToRoot(down.position)
                ?: down.position
              val startHeightDp = localHeightDp
              isActivelyResizing = true
              latestOnGestureLock(true)
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              try {
                while (true) {
                  val event = awaitPointerEvent(pass = PointerEventPass.Initial)
                  val change = event.changes.firstOrNull { it.id == down.id } ?: break
                  change.consume()
                  if (!change.pressed) break
                  val currRoot = handleCoords?.takeIf { it.isAttached }?.localToRoot(change.position)
                    ?: change.position
                  val deltaHDp = with(density) { (currRoot.y - startRoot.y).toDp().value }
                  localHeightDp = (startHeightDp + deltaHDp).coerceIn(120f, 520f)
                  latestOnResizeHeight(localHeightDp)
                }
              } finally {
                isActivelyResizing = false
                latestOnGestureLock(false)
              }
            }
          }
          .semantics { contentDescription = "Resize image height" }
          .testTag("image_corner_resize_handle"),
        contentAlignment = Alignment.BottomEnd
      ) {
        ResizeCornerGripBadge(
          accentColor = colors.accent,
          bgColor = colors.surface.copy(alpha = 0.94f),
          modifier = Modifier.padding(6.dp)
        )
      }
    }
  }
}
