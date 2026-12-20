package com.example.ui.components

import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.backup.CryptoVaultManager
import kotlin.math.abs

/**
 * Pure Full-Screen Lightbox triggered by double-tapping an inline note photo.
 * Shows the entire uncropped image over a #000000 backdrop with pinch-to-zoom,
 * pan, double-tap zoom toggle, single-tap & swipe-down dismiss, and only a
 * subtle top-right close button (zero note toolbars or bottom bars).
 */
@Composable
fun FullScreenImageLightbox(
  imagePaths: List<String>,
  initialIndex: Int,
  protectScreenshots: Boolean = false,
  onDismiss: () -> Unit
) {
  if (imagePaths.isEmpty()) {
    LaunchedEffect(Unit) { onDismiss() }
    return
  }

  val context = LocalContext.current
  val density = LocalDensity.current
  val safeIndex = initialIndex.coerceIn(0, (imagePaths.size - 1).coerceAtLeast(0))
  val currentPath = imagePaths.getOrNull(safeIndex) ?: return

  var scale by remember(currentPath) { mutableFloatStateOf(1f) }
  var offset by remember(currentPath) { mutableStateOf(Offset.Zero) }
  var containerSize by remember { mutableStateOf(IntSize.Zero) }
  var dismissDragY by remember(currentPath) { mutableFloatStateOf(0f) }
  var isDraggingDismiss by remember(currentPath) { mutableStateOf(false) }
  val animatedDismissY by animateFloatAsState(
    targetValue = dismissDragY,
    label = "lightbox_dismiss_y"
  )
  val dismissThresholdPx = with(density) { 116.dp.toPx() }
  val latestOnDismiss by rememberUpdatedState(onDismiss)

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    val view = LocalView.current
    SideEffect {
      (view.parent as? DialogWindowProvider)?.window?.let { win ->
        WindowCompat.setDecorFitsSystemWindows(win, false)
        if (protectScreenshots) {
          win.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
          win.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
      }
    }
    BackHandler { onDismiss() }

    val effectiveDismissY = if (isDraggingDismiss) dismissDragY else animatedDismissY
    val backdropAlpha = (1f - (effectiveDismissY.coerceAtLeast(0f) / (dismissThresholdPx * 3.2f))).coerceIn(0.35f, 1f)

    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(Color.Black.copy(alpha = backdropAlpha))
        .testTag("full_screen_image_lightbox")
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .onSizeChanged { containerSize = it }
          .pointerInput(currentPath) {
            detectTapGestures(
              onTap = { latestOnDismiss() },
              onDoubleTap = {
                if (scale > 1.05f) {
                  scale = 1f
                  offset = Offset.Zero
                } else {
                  scale = 2.4f
                }
              }
            )
          }
          .pointerInput(currentPath) {
            val touchSlop = viewConfiguration.touchSlop
            awaitEachGesture {
              awaitFirstDown(requireUnconsumed = false)
              var gestureActive = false
              var totalMove = 0f
              try {
                do {
                  val event = awaitPointerEvent()
                  val zoomChange = event.calculateZoom()
                  val panChange = event.calculatePan()
                  val pointerCount = event.changes.count { it.pressed }
                  totalMove += abs(panChange.x) + abs(panChange.y) + abs(zoomChange - 1f) * 200f
                  if (pointerCount > 1 || totalMove > touchSlop) {
                    gestureActive = true
                  }
                  if (gestureActive) {
                    if (pointerCount > 1 || scale > 1.02f || zoomChange != 1f) {
                      isDraggingDismiss = false
                      dismissDragY = 0f
                      val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                      scale = nextScale
                      if (nextScale > 1.02f) {
                        val maxX = containerSize.width * (nextScale - 1f) * 0.5f
                        val maxY = containerSize.height * (nextScale - 1f) * 0.5f
                        offset = Offset(
                          x = (offset.x + panChange.x).coerceIn(-maxX, maxX),
                          y = (offset.y + panChange.y).coerceIn(-maxY, maxY)
                        )
                      } else {
                        scale = 1f
                        offset = Offset.Zero
                      }
                      event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                    } else if (abs(panChange.y) >= abs(panChange.x) * 0.8f) {
                      isDraggingDismiss = true
                      dismissDragY = (dismissDragY + panChange.y).coerceAtLeast(0f)
                      event.changes.forEach { if (it.positionChange() != Offset.Zero) it.consume() }
                    }
                  }
                } while (event.changes.any { it.pressed })

                if (isDraggingDismiss && dismissDragY > dismissThresholdPx && scale <= 1.02f) {
                  latestOnDismiss()
                } else {
                  dismissDragY = 0f
                }
              } finally {
                isDraggingDismiss = false
              }
            }
          },
        contentAlignment = Alignment.Center
      ) {
        AsyncImage(
          model = ImageRequest.Builder(context)
            .data(CryptoVaultManager.resolveReadableFile(context, currentPath))
            .crossfade(true)
            .build(),
          contentDescription = "Full screen photo",
          contentScale = ContentScale.Fit,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
              scaleX = scale
              scaleY = scale
              translationX = offset.x
              translationY = offset.y + effectiveDismissY
            }
        )
      }

      Box(
        modifier = Modifier
          .align(Alignment.TopEnd)
          .statusBarsPadding()
          .displayCutoutPadding()
          .padding(top = 12.dp, end = 14.dp)
          .size(48.dp)
          .clip(CircleShape)
          .background(Color(0x88141418))
          .tactilePress(scaleDown = 0.90f, hapticOnClick = true, role = Role.Button, onClick = onDismiss)
          .semantics { contentDescription = "Close photo" }
          .testTag("lightbox_close_button"),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.Close(tint = Color.White, size = 20.dp)
      }
    }
  }
}
