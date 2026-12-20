package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.backup.CryptoVaultManager
import com.example.data.ImagePanData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Clean zero-clutter inline image card:
 * - Single tap selects the image and reveals top-right '⋮' action button + bottom-right 44dp resize handle.
 * - Double-tap opens FullScreenImageLightbox immediately.
 * - Dragging the bottom-right 44dp handle smoothly resizes height (120dp–520dp).
 * - When Pan mode is active (from '⋮' → Pan), drag up/down/left/right and pinch-zoom inside the fixed frame, then tap Done.
 */
@Composable
fun InlineNoteImageCard(
  imagePath: String,
  imageIndex: Int,
  heightDp: Float = 190f,
  cropBias: Float,
  panData: ImagePanData = ImagePanData(),
  isSelected: Boolean,
  isCropPanActive: Boolean,
  isEditable: Boolean,
  onSelectImage: (String?) -> Unit,
  onOpenMenu: () -> Unit = {},
  onToggleCropPan: () -> Unit,
  onCropBiasChange: (Float) -> Unit,
  onPanChange: (ImagePanData) -> Unit = {},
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
  var isActivelyPanning by remember(imagePath) { mutableStateOf(false) }
  var localCropBias by remember(imagePath) { mutableFloatStateOf(cropBias.coerceIn(-1f, 1f)) }
  var localPan by remember(imagePath) { mutableStateOf(panData) }
  var cardSize by remember(imagePath) { mutableStateOf(IntSize.Zero) }

  LaunchedEffect(heightDp, isActivelyResizing) {
    if (!isActivelyResizing) {
      localHeightDp = heightDp.coerceIn(120f, 520f)
    }
  }
  LaunchedEffect(cropBias, isActivelyPanning) {
    if (!isActivelyPanning) {
      localCropBias = cropBias.coerceIn(-1f, 1f)
    }
  }
  LaunchedEffect(panData, isActivelyPanning) {
    if (!isActivelyPanning) {
      localPan = panData
    }
  }

  val latestOnCropBiasChange by rememberUpdatedState(onCropBiasChange)
  val latestOnPanChange by rememberUpdatedState(onPanChange)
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
      .onSizeChanged { cardSize = it }
      .clip(cardShape)
      .background(colors.surface)
      .then(
        when {
          isCropPanActive && isEditable -> Modifier.border(2.5.dp, colors.accent, cardShape)
          (isSelected || isActivelyResizing) && isEditable -> Modifier.border(2.dp, colors.accent, cardShape)
          else -> Modifier.border(1.dp, colors.cardBorder, cardShape)
        }
      )
      .then(
        when {
          !isEditable -> {
            Modifier.pointerInput(imagePath, false) {
              detectTapGestures(
                onTap = { latestOnOpenFullScreen() },
                onDoubleTap = { latestOnOpenFullScreen() }
              )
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
                var totalMotion = 0f
                var movedBeyondTap = false
                var zoomLocal = localPan.panScale.coerceIn(1f, 4f)
                var pxLocal = localPan.panOffsetX
                var pyLocal = localPan.panOffsetY
                var bxLocal = localPan.biasX
                var byLocal = localCropBias
                try {
                  do {
                    val event = awaitPointerEvent(
                      pass = if (isPanning) PointerEventPass.Initial else PointerEventPass.Main
                    )
                    val canceled = event.changes.any { it.isConsumed }
                    if (!canceled) {
                      val zoomChange = event.calculateZoom()
                      val panChange = event.calculatePan()
                      val pointerCount = event.changes.count { it.pressed }
                      totalMotion += hypot(panChange.x, panChange.y) + abs(zoomChange - 1f) * 200f
                      if (totalMotion > touchSlop || pointerCount > 1) {
                        movedBeyondTap = true
                        if (!isPanning) {
                          isPanning = true
                          isActivelyPanning = true
                          latestOnGestureLock(true)
                        }
                      }
                      if (isPanning) {
                        event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                        val w = cardSize.width.coerceAtLeast(160).toFloat()
                        val h = cardSize.height.coerceAtLeast(120).toFloat()
                        val nextScale = (zoomLocal * zoomChange).coerceIn(1f, 4f)
                        if (nextScale > 1.01f) {
                          val centroid = event.calculateCentroid(useCurrent = true)
                          val relCx = if (centroid != Offset.Unspecified) (centroid.x - w * 0.5f) / w else 0f
                          val relCy = if (centroid != Offset.Unspecified) (centroid.y - h * 0.5f) / h else 0f
                          val scaleRatio = if (zoomLocal > 0f) nextScale / zoomLocal else 1f
                          val maxX = (nextScale - 1f) * 0.5f
                          val maxY = (nextScale - 1f) * 0.5f
                          pxLocal = (scaleRatio * pxLocal + (1f - scaleRatio) * relCx + (panChange.x / w)).coerceIn(-maxX, maxX)
                          pyLocal = (scaleRatio * pyLocal + (1f - scaleRatio) * relCy + (panChange.y / h)).coerceIn(-maxY, maxY)
                          zoomLocal = nextScale
                        } else {
                          zoomLocal = 1f
                          pxLocal = 0f
                          pyLocal = 0f
                          bxLocal = (bxLocal - (panChange.x / (w * 1.25f))).coerceIn(-1f, 1f)
                          byLocal = (byLocal - (panChange.y / (h * 1.25f))).coerceIn(-1f, 1f)
                          localCropBias = byLocal
                          latestOnCropBiasChange(byLocal)
                        }
                        val nextPan = ImagePanData(
                          panOffsetX = pxLocal,
                          panOffsetY = pyLocal,
                          panScale = zoomLocal,
                          biasX = bxLocal
                        )
                        localPan = nextPan
                        latestOnPanChange(nextPan)
                      }
                    }
                  } while (!canceled && event.changes.any { it.pressed })

                  if (!isPanning && !movedBeyondTap && !down.isConsumed) {
                    val nowMs = System.currentTimeMillis()
                    if (nowMs - lastTapUpMs in 1L..340L) {
                      lastTapUpMs = 0L
                      latestOnOpenFullScreen()
                    } else {
                      lastTapUpMs = nowMs
                    }
                  }
                } finally {
                  if (isPanning) {
                    isActivelyPanning = false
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
        .data(CryptoVaultManager.resolveReadableFile(context, imagePath))
        .crossfade(true)
        .build(),
      contentDescription = "Attached note image",
      contentScale = ContentScale.Crop,
      alignment = BiasAlignment(
        horizontalBias = localPan.biasX.coerceIn(-1f, 1f),
        verticalBias = localCropBias.coerceIn(-1f, 1f)
      ),
      modifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
          val s = localPan.panScale.coerceIn(1f, 4f)
          scaleX = s
          scaleY = s
          translationX = localPan.panOffsetX * cardSize.width.toFloat()
          translationY = localPan.panOffsetY * cardSize.height.toFloat()
        }
    )

    if (isSelected && isCropPanActive && isEditable) {
      Box(
        modifier = Modifier
          .align(Alignment.TopCenter)
          .padding(top = 8.dp)
          .zIndex(8f)
          .clip(RoundedCornerShape(14.dp))
          .background(Color(0xD80E1018))
          .border(1.dp, colors.accent.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button, onClick = onToggleCropPan)
          .padding(horizontal = 14.dp, vertical = 6.dp)
          .testTag("crop_pan_done_pill")
      ) {
        Text(
          text = "Done",
          style = VeilTextStyles.meta.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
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
