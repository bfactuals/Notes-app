package com.example.ui.components

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.NormalizedCropRect
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.hypot

/**
 * Full-screen WhatsApp-style Image Preview + 0-KB Native Free Crop Screen.
 * Strictly uses Column(statusBarsPadding + navigationBarsPadding) + Box(weight(1f)) + ContentScale.Fit
 * so the bottom "1 photo" + "Insert" bar is NEVER clipped on tall 9:16 photos.
 */
@Composable
fun ImagePreviewCropScreen(
  uris: List<Uri>,
  initialHd: Boolean,
  isInserting: Boolean,
  onConfirmInsert: (isHd: Boolean, cropRects: Map<Int, NormalizedCropRect>) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  var isHd by remember(initialHd) { mutableStateOf(initialHd) }
  var activeIndex by remember(uris) { mutableIntStateOf(0) }
  var isCropMode by remember(uris) { mutableStateOf(false) }
  var cropRects by remember(uris) { mutableStateOf<Map<Int, NormalizedCropRect>>(emptyMap()) }
  val safeIndex = activeIndex.coerceIn(0, (uris.size - 1).coerceAtLeast(0))
  val activeUri = uris.getOrNull(safeIndex) ?: return

  var aspectRatio by remember(activeUri) { mutableFloatStateOf(1f) }
  LaunchedEffect(activeUri) {
    aspectRatio = withContext(Dispatchers.IO) {
      runCatching {
        context.contentResolver.openInputStream(activeUri)?.use { inp ->
          val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
          BitmapFactory.decodeStream(inp, null, opts)
          if (opts.outWidth > 0 && opts.outHeight > 0) {
            opts.outWidth.toFloat() / opts.outHeight.toFloat()
          } else 1f
        } ?: 1f
      }.getOrDefault(1f)
    }
  }

  val activeCrop = cropRects[safeIndex] ?: NormalizedCropRect()

  Dialog(
    onDismissRequest = { if (!isInserting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    val view = LocalView.current
    SideEffect {
      (view.parent as? DialogWindowProvider)?.window?.let { win ->
        WindowCompat.setDecorFitsSystemWindows(win, false)
      }
    }
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFF0A0A0F))
        .testTag("image_preview_crop_screen")
    ) {
      // Top Controls Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .displayCutoutPadding()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .tactilePress(scaleDown = 0.90f, hapticOnClick = true, enabled = !isInserting, role = Role.Button) {
              onDismiss()
            }
            .semantics { contentDescription = "Close preview" }
            .testTag("image_preview_close"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = Color.White, size = 20.dp)
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          if (isCropMode && !activeCrop.isFull) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.14f))
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                  cropRects = cropRects - safeIndex
                }
                .padding(horizontal = 12.dp, vertical = 8.dp)
                .testTag("image_preview_crop_reset")
            ) {
              Text(
                text = "Reset",
                style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Medium),
                color = Color.White
              )
            }
          }

          // Crop button
          val cropActive = isCropMode || !activeCrop.isFull
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(16.dp))
              .background(if (isCropMode) colors.accent else if (cropActive) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.12f))
              .border(1.dp, Color.White.copy(alpha = if (cropActive) 0.45f else 0.22f), RoundedCornerShape(16.dp))
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, enabled = !isInserting, role = Role.Button) {
                isCropMode = !isCropMode
              }
              .padding(horizontal = 13.dp, vertical = 8.dp)
              .testTag("image_preview_crop_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            VeilIcons.GridOutline(tint = Color.White, size = 14.dp)
            Text(
              text = if (isCropMode) "Done Crop" else "Crop",
              style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
              color = Color.White
            )
          }

          // HD Toggle Pill
          Row(
            modifier = Modifier
              .clip(RoundedCornerShape(16.dp))
              .background(if (isHd) colors.accent else Color.White.copy(alpha = 0.12f))
              .border(1.dp, if (isHd) colors.accent else Color.White.copy(alpha = 0.24f), RoundedCornerShape(16.dp))
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, enabled = !isInserting, role = Role.Button) {
                isHd = !isHd
              }
              .padding(horizontal = 13.dp, vertical = 8.dp)
              .testTag("image_preview_hd_toggle"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
          ) {
            Text(
              text = "HD",
              style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
              color = if (isHd) colors.onAccent else Color.White
            )
          }
        }
      }

      // Main Preview + Interactive Free Crop Overlay (strictly weight(1f) so bottom bar is never clipped)
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center
      ) {
        CroppableImageStage(
          model = ImageRequest.Builder(context).data(activeUri).crossfade(true).build(),
          imageAspectRatio = aspectRatio,
          cropRect = activeCrop,
          isCropActive = isCropMode,
          onCropChange = { next -> cropRects = cropRects + (safeIndex to next) },
          modifier = Modifier.fillMaxSize()
        )
      }

      // Bottom Thumbnail Strip (for multi-select) + Count & Insert Bar
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(Color(0xFF12121B))
          .navigationBarsPadding()
          .displayCutoutPadding()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        if (uris.size > 1) {
          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            itemsIndexed(uris) { idx, uri ->
              val selected = idx == safeIndex
              AsyncImage(
                model = ImageRequest.Builder(context).data(uri).crossfade(true).build(),
                contentDescription = "Photo ${idx + 1}",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                  .size(50.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) colors.accent else Color.White.copy(alpha = 0.22f),
                    shape = RoundedCornerShape(10.dp)
                  )
                  .tactilePress(scaleDown = 0.94f, hapticOnClick = true) { activeIndex = idx }
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(
              text = if (uris.size == 1) "1 photo" else "${uris.size} photos",
              style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
              color = Color.White
            )
            Text(
              text = if (isHd) "HD quality" else "Standard (~200 KB)",
              style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
              color = Color.White.copy(alpha = 0.65f)
            )
          }

          Row(
            modifier = Modifier
              .heightIn(min = 44.dp)
              .clip(RoundedCornerShape(22.dp))
              .background(colors.accent)
              .tactilePress(scaleDown = 0.95f, hapticOnClick = true, enabled = !isInserting, role = Role.Button) {
                onConfirmInsert(isHd, cropRects)
              }
              .padding(horizontal = 24.dp, vertical = 11.dp)
              .testTag("image_preview_insert_button"),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (isInserting) {
              CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.onAccent)
            }
            Text(
              text = if (isInserting) "Saving…" else "Insert",
              style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
              color = colors.onAccent
            )
          }
        }
      }
    }
  }
}

/**
 * Full-screen native free-crop dialog for an already-attached note image (via ⋮ -> Crop).
 */
@Composable
fun ExistingImageCropDialog(
  imagePath: String,
  isSaving: Boolean,
  onConfirmCrop: (NormalizedCropRect) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  var cropRect by remember(imagePath) { mutableStateOf(NormalizedCropRect(0.06f, 0.06f, 0.94f, 0.94f)) }
  var aspectRatio by remember(imagePath) { mutableFloatStateOf(1f) }

  LaunchedEffect(imagePath) {
    aspectRatio = withContext(Dispatchers.IO) {
      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(imagePath, opts)
      if (opts.outWidth > 0 && opts.outHeight > 0) opts.outWidth.toFloat() / opts.outHeight.toFloat() else 1f
    }
  }

  Dialog(
    onDismissRequest = { if (!isSaving) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    val view = LocalView.current
    SideEffect {
      (view.parent as? DialogWindowProvider)?.window?.let { win ->
        WindowCompat.setDecorFitsSystemWindows(win, false)
      }
    }
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFF0A0A0F))
        .testTag("existing_image_crop_screen")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .displayCutoutPadding()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.12f))
            .tactilePress(scaleDown = 0.90f, hapticOnClick = true, enabled = !isSaving, role = Role.Button) {
              onDismiss()
            },
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = Color.White, size = 20.dp)
        }

        Text(
          text = "Crop Photo",
          style = VeilTextStyles.cardTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
          color = Color.White
        )

        Box(
          modifier = Modifier
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(colors.accent)
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, enabled = !isSaving, role = Role.Button) {
              onConfirmCrop(cropRect)
            }
            .padding(horizontal = 18.dp, vertical = 9.dp)
            .testTag("existing_image_crop_apply"),
          contentAlignment = Alignment.Center
        ) {
          if (isSaving) {
            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.onAccent)
          } else {
            Text(
              text = "Apply",
              style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
              color = colors.onAccent
            )
          }
        }
      }

      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .navigationBarsPadding()
          .displayCutoutPadding()
          .padding(14.dp),
        contentAlignment = Alignment.Center
      ) {
        CroppableImageStage(
          model = ImageRequest.Builder(context).data(File(imagePath)).crossfade(false).build(),
          imageAspectRatio = aspectRatio,
          cropRect = cropRect,
          isCropActive = true,
          onCropChange = { cropRect = it },
          modifier = Modifier.fillMaxSize()
        )
      }
    }
  }
}

private enum class CropDragHandle { NONE, TL, TR, BL, BR, TOP, BOTTOM, LEFT, RIGHT, MOVE }

@Composable
private fun CroppableImageStage(
  model: Any,
  imageAspectRatio: Float,
  cropRect: NormalizedCropRect,
  isCropActive: Boolean,
  onCropChange: (NormalizedCropRect) -> Unit,
  modifier: Modifier = Modifier
) {
  var stageSize by remember { mutableStateOf(IntSize.Zero) }
  val latestCrop by rememberUpdatedState(cropRect)
  val latestOnChange by rememberUpdatedState(onCropChange)

  val imageRect = remember(stageSize, imageAspectRatio) {
    computeFittedRect(stageSize.width.toFloat(), stageSize.height.toFloat(), imageAspectRatio)
  }

  Box(
    modifier = modifier.onSizeChanged { stageSize = it },
    contentAlignment = Alignment.Center
  ) {
    AsyncImage(
      model = model,
      contentDescription = "Photo preview",
      contentScale = ContentScale.Fit,
      modifier = Modifier.fillMaxSize()
    )

    if ((isCropActive || !cropRect.isFull) && imageRect.width > 10f && imageRect.height > 10f) {
      var dragHandle by remember { mutableStateOf(CropDragHandle.NONE) }

      Canvas(
        modifier = Modifier
          .fillMaxSize()
          .then(
            if (isCropActive) {
              Modifier.pointerInput(imageRect) {
                detectDragGestures(
                  onDragStart = { start ->
                    val r = Rect(
                      left = imageRect.left + latestCrop.left * imageRect.width,
                      top = imageRect.top + latestCrop.top * imageRect.height,
                      right = imageRect.left + latestCrop.right * imageRect.width,
                      bottom = imageRect.top + latestCrop.bottom * imageRect.height
                    )
                    val hit = 36.dp.toPx()
                    dragHandle = when {
                      hypot(start.x - r.left, start.y - r.top) <= hit -> CropDragHandle.TL
                      hypot(start.x - r.right, start.y - r.top) <= hit -> CropDragHandle.TR
                      hypot(start.x - r.left, start.y - r.bottom) <= hit -> CropDragHandle.BL
                      hypot(start.x - r.right, start.y - r.bottom) <= hit -> CropDragHandle.BR
                      start.x in r.left..r.right && kotlin.math.abs(start.y - r.top) <= hit * 0.7f -> CropDragHandle.TOP
                      start.x in r.left..r.right && kotlin.math.abs(start.y - r.bottom) <= hit * 0.7f -> CropDragHandle.BOTTOM
                      start.y in r.top..r.bottom && kotlin.math.abs(start.x - r.left) <= hit * 0.7f -> CropDragHandle.LEFT
                      start.y in r.top..r.bottom && kotlin.math.abs(start.x - r.right) <= hit * 0.7f -> CropDragHandle.RIGHT
                      r.contains(start) -> CropDragHandle.MOVE
                      else -> CropDragHandle.NONE
                    }
                  },
                  onDragEnd = { dragHandle = CropDragHandle.NONE },
                  onDragCancel = { dragHandle = CropDragHandle.NONE },
                  onDrag = { change, dragAmount ->
                    if (dragHandle == CropDragHandle.NONE) return@detectDragGestures
                    change.consume()
                    val dx = dragAmount.x / imageRect.width
                    val dy = dragAmount.y / imageRect.height
                    val minSpan = 0.14f
                    val cur = latestCrop
                    val next = when (dragHandle) {
                      CropDragHandle.TL -> cur.copy(
                        left = (cur.left + dx).coerceIn(0f, cur.right - minSpan),
                        top = (cur.top + dy).coerceIn(0f, cur.bottom - minSpan)
                      )
                      CropDragHandle.TR -> cur.copy(
                        right = (cur.right + dx).coerceIn(cur.left + minSpan, 1f),
                        top = (cur.top + dy).coerceIn(0f, cur.bottom - minSpan)
                      )
                      CropDragHandle.BL -> cur.copy(
                        left = (cur.left + dx).coerceIn(0f, cur.right - minSpan),
                        bottom = (cur.bottom + dy).coerceIn(cur.top + minSpan, 1f)
                      )
                      CropDragHandle.BR -> cur.copy(
                        right = (cur.right + dx).coerceIn(cur.left + minSpan, 1f),
                        bottom = (cur.bottom + dy).coerceIn(cur.top + minSpan, 1f)
                      )
                      CropDragHandle.TOP -> cur.copy(top = (cur.top + dy).coerceIn(0f, cur.bottom - minSpan))
                      CropDragHandle.BOTTOM -> cur.copy(bottom = (cur.bottom + dy).coerceIn(cur.top + minSpan, 1f))
                      CropDragHandle.LEFT -> cur.copy(left = (cur.left + dx).coerceIn(0f, cur.right - minSpan))
                      CropDragHandle.RIGHT -> cur.copy(right = (cur.right + dx).coerceIn(cur.left + minSpan, 1f))
                      CropDragHandle.MOVE -> {
                        val w = cur.right - cur.left
                        val h = cur.bottom - cur.top
                        val nl = (cur.left + dx).coerceIn(0f, 1f - w)
                        val nt = (cur.top + dy).coerceIn(0f, 1f - h)
                        NormalizedCropRect(nl, nt, nl + w, nt + h)
                      }
                      CropDragHandle.NONE -> cur
                    }
                    latestOnChange(next)
                  }
                )
              }
            } else Modifier
          )
      ) {
        val left = imageRect.left + cropRect.left * imageRect.width
        val top = imageRect.top + cropRect.top * imageRect.height
        val right = imageRect.left + cropRect.right * imageRect.width
        val bottom = imageRect.top + cropRect.bottom * imageRect.height
        val cw = (right - left).coerceAtLeast(1f)
        val ch = (bottom - top).coerceAtLeast(1f)

        // Dim outside the crop window
        val scrim = Color.Black.copy(alpha = if (isCropActive) 0.58f else 0.72f)
        drawRect(scrim, topLeft = Offset(imageRect.left, imageRect.top), size = Size(imageRect.width, (top - imageRect.top).coerceAtLeast(0f)))
        drawRect(scrim, topLeft = Offset(imageRect.left, bottom), size = Size(imageRect.width, (imageRect.bottom - bottom).coerceAtLeast(0f)))
        drawRect(scrim, topLeft = Offset(imageRect.left, top), size = Size((left - imageRect.left).coerceAtLeast(0f), ch))
        drawRect(scrim, topLeft = Offset(right, top), size = Size((imageRect.right - right).coerceAtLeast(0f), ch))

        // Crop border
        drawRect(
          color = Color.White,
          topLeft = Offset(left, top),
          size = Size(cw, ch),
          style = Stroke(width = 1.5.dp.toPx())
        )

        if (isCropActive) {
          // Rule-of-thirds gridlines
          val gridColor = Color.White.copy(alpha = 0.35f)
          val gw = 0.8.dp.toPx()
          for (i in 1..2) {
            val gx = left + cw * (i / 3f)
            val gy = top + ch * (i / 3f)
            drawLine(gridColor, Offset(gx, top), Offset(gx, bottom), gw)
            drawLine(gridColor, Offset(left, gy), Offset(right, gy), gw)
          }

          // Crisp corner L-handles
          val arm = 18.dp.toPx().coerceAtMost(minOf(cw, ch) * 0.35f)
          val handleStroke = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
          val cornerPath = Path().apply {
            moveTo(left, top + arm); lineTo(left, top); lineTo(left + arm, top)
            moveTo(right - arm, top); lineTo(right, top); lineTo(right, top + arm)
            moveTo(left, bottom - arm); lineTo(left, bottom); lineTo(left + arm, bottom)
            moveTo(right - arm, bottom); lineTo(right, bottom); lineTo(right, bottom - arm)
          }
          drawPath(cornerPath, color = Color.White, style = handleStroke)
        }
      }
    }
  }
}

private fun computeFittedRect(containerW: Float, containerH: Float, aspectRatio: Float): Rect {
  if (containerW <= 0f || containerH <= 0f) return Rect.Zero
  val safeAr = aspectRatio.coerceIn(0.15f, 8f)
  val containerAr = containerW / containerH
  return if (safeAr > containerAr) {
    val h = containerW / safeAr
    val top = (containerH - h) / 2f
    Rect(0f, top, containerW, top + h)
  } else {
    val w = containerH * safeAr
    val left = (containerW - w) / 2f
    Rect(left, 0f, left + w, containerH)
  }
}
