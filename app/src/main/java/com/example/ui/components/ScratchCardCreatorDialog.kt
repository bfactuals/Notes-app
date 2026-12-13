package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.DoodleStrokeData
import com.example.data.NoteImageHelper
import com.example.data.ScratchCardData
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScratchCardCreatorDialog(
  initialHd: Boolean,
  sheetBgColor: Color,
  surfaceBgColor: Color,
  contentInk: Color,
  mutedInk: Color,
  onCreate: (ScratchCardData) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val fontFamily = LocalVeilFontFamily.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val drawPalette = remember(colors) { colors.drawingPalette() }

  var selectedType by remember { mutableStateOf("text") } // "text", "image", "draw"
  var timerSeconds by remember { mutableIntStateOf(0) } // 0, 10, 15, 30
  var secretText by remember { mutableStateOf("") }

  var pickedImagePath by remember { mutableStateOf("") }
  var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
  var isImportingImage by remember { mutableStateOf(false) }

  var drawnStrokes by remember { mutableStateOf<List<DoodleStrokeData>>(emptyList()) }
  var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
  var selectedColorIdx by remember { mutableIntStateOf(0) }

  val photoPicker = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      pendingCropUri = uri
    }
  }

  val canCreate = when (selectedType) {
    "image" -> pickedImagePath.isNotBlank() && !isImportingImage
    "draw" -> drawnStrokes.isNotEmpty()
    else -> secretText.isNotBlank()
  }

  if (pendingCropUri != null) {
    val cropUri = pendingCropUri!!
    ImagePreviewCropScreen(
      uris = listOf(cropUri),
      initialHd = initialHd,
      isInserting = isImportingImage,
      onConfirmInsert = { isHd, cropRects ->
        if (isImportingImage) return@ImagePreviewCropScreen
        isImportingImage = true
        scope.launch {
          val savedPath = withContext(Dispatchers.IO) {
            NoteImageHelper.copyUriToInternalStorage(
              context = context,
              sourceUri = cropUri,
              isHd = isHd,
              cropRect = cropRects[0]
            )
          }
          isImportingImage = false
          pendingCropUri = null
          if (!savedPath.isNullOrBlank()) {
            if (pickedImagePath.isNotBlank() && pickedImagePath != savedPath) {
              NoteImageHelper.deleteImageFile(pickedImagePath)
            }
            pickedImagePath = savedPath
          }
        }
      },
      onDismiss = {
        if (!isImportingImage) pendingCropUri = null
      }
    )
  }

  ModalBottomSheet(
    onDismissRequest = {
      if (pickedImagePath.isNotBlank()) NoteImageHelper.deleteImageFile(pickedImagePath)
      onDismiss()
    },
    sheetState = sheetState,
    containerColor = sheetBgColor,
    contentColor = contentInk
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 8.dp)
        .testTag("scratch_creator_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          VeilIcons.SparklesOutline(tint = colors.accent, size = 18.dp)
          Text(
            text = "Secret Scratch Card",
            style = VeilTextStyles.cardTitle.copy(fontSize = 17.5.sp, fontWeight = FontWeight.SemiBold),
            color = contentInk
          )
        }
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(surfaceBgColor)
            .clickable(role = Role.Button) {
              if (pickedImagePath.isNotBlank()) NoteImageHelper.deleteImageFile(pickedImagePath)
              onDismiss()
            }
            .testTag("scratch_creator_close"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = mutedInk, size = 16.dp)
        }
      }

      // 3-way Type Selector: Text | Image | Draw
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        listOf("text" to "Text", "image" to "Image", "draw" to "Draw").forEach { (key, label) ->
          val active = selectedType == key
          Box(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(12.dp))
              .background(if (active) colors.accentSoft else surfaceBgColor)
              .border(
                width = 1.dp,
                color = if (active) colors.accent else contentInk.copy(alpha = 0.10f),
                shape = RoundedCornerShape(12.dp)
              )
              .clickable(role = Role.Button) { selectedType = key }
              .padding(vertical = 10.dp)
              .testTag("scratch_type_$key"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = label,
              style = VeilTextStyles.labelChip.copy(
                fontSize = 13.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
              ),
              color = if (active) colors.accent else contentInk
            )
          }
        }
      }

      // Content area
      when (selectedType) {
        "text" -> {
          BasicTextField(
            value = secretText,
            onValueChange = { secretText = it.take(1500) },
            textStyle = VeilTextStyles.cardBody.copy(
              color = contentInk,
              fontFamily = fontFamily,
              fontSize = 15.5.sp
            ),
            cursorBrush = SolidColor(colors.accent),
            decorationBox = { inner ->
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 108.dp, max = 180.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(surfaceBgColor)
                  .border(1.dp, contentInk.copy(alpha = 0.10f), RoundedCornerShape(14.dp))
                  .padding(14.dp)
              ) {
                if (secretText.isEmpty()) {
                  Text(
                    text = "Write a secret message to hide under foil…",
                    style = VeilTextStyles.cardBody.copy(fontFamily = fontFamily),
                    color = mutedInk.copy(alpha = 0.65f)
                  )
                }
                inner()
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("scratch_creator_text_input")
          )
        }

        "image" -> {
          if (pickedImagePath.isBlank()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(152.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(surfaceBgColor)
                .border(1.dp, contentInk.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                .clickable(role = Role.Button) {
                  photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                .testTag("scratch_creator_pick_image"),
              contentAlignment = Alignment.Center
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                VeilIcons.ImageOutline(tint = colors.accent, size = 28.dp)
                Text(
                  text = "Choose Photo from Gallery",
                  style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
                  color = contentInk
                )
                Text(
                  text = "Hidden beneath scratchable foil",
                  style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
                  color = mutedInk
                )
              }
            }
          } else {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(surfaceBgColor)
                .border(1.dp, contentInk.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            ) {
              AsyncImage(
                model = File(pickedImagePath),
                contentDescription = "Selected scratch photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
              )
              Box(
                modifier = Modifier
                  .align(Alignment.BottomEnd)
                  .padding(10.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .background(Color.Black.copy(alpha = 0.64f))
                  .clickable(role = Role.Button) {
                    photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                  }
                  .padding(horizontal = 12.dp, vertical = 6.dp)
                  .testTag("scratch_creator_change_image")
              ) {
                Text(
                  text = "Change Photo",
                  style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                  color = Color.White
                )
              }
            }
          }
        }

        "draw" -> {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val canvasBg = surfaceBgColor
            val latestColorIdx by rememberUpdatedState(selectedColorIdx)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(186.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(canvasBg)
                .border(1.dp, contentInk.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
            ) {
              Canvas(
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                  .pointerInput(Unit) {
                    awaitEachGesture {
                      val down = awaitFirstDown(requireUnconsumed = false)
                      val w = size.width.toFloat().coerceAtLeast(1f)
                      val h = size.height.toFloat().coerceAtLeast(1f)
                      val pts = mutableListOf(
                        (down.position.x / w).coerceIn(0f, 1f) to (down.position.y / h).coerceIn(0f, 1f)
                      )
                      activePoints = pts.toList()
                      down.consume()
                      while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        pts.add(
                          (change.position.x / w).coerceIn(0f, 1f) to (change.position.y / h).coerceIn(0f, 1f)
                        )
                        activePoints = pts.toList()
                        change.consume()
                      }
                      if (pts.isNotEmpty()) {
                        drawnStrokes = drawnStrokes + DoodleStrokeData(
                          points = pts.toList(),
                          colorIndex = latestColorIdx,
                          widthDp = 3.6f,
                          alpha = 1f
                        )
                      }
                      activePoints = emptyList()
                    }
                  }
                  .testTag("scratch_creator_draw_canvas")
              ) {
                drawNormalizedStrokes(
                  strokes = drawnStrokes,
                  palette = drawPalette,
                  eraserColor = Color.Transparent,
                  useClearEraser = true,
                  isDarkCanvas = colors.isDark
                )
                if (activePoints.isNotEmpty()) {
                  drawNormalizedStrokes(
                    strokes = listOf(
                      DoodleStrokeData(
                        points = activePoints,
                        colorIndex = selectedColorIdx,
                        widthDp = 3.6f,
                        alpha = 1f
                      )
                    ),
                    palette = drawPalette,
                    eraserColor = Color.Transparent,
                    useClearEraser = true,
                    isDarkCanvas = colors.isDark
                  )
                }
              }
              if (drawnStrokes.isEmpty() && activePoints.isEmpty()) {
                Text(
                  text = "Draw a secret sketch here",
                  style = VeilTextStyles.meta.copy(fontSize = 12.5.sp),
                  color = mutedInk.copy(alpha = 0.65f),
                  modifier = Modifier.align(Alignment.Center)
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                drawPalette.take(6).forEachIndexed { idx, swatch ->
                  val active = selectedColorIdx == idx
                  Box(
                    modifier = Modifier
                      .size(26.dp)
                      .clip(CircleShape)
                      .background(swatch)
                      .border(
                        width = if (active) 2.5.dp else 1.dp,
                        color = if (active) colors.accent else contentInk.copy(alpha = 0.25f),
                        shape = CircleShape
                      )
                      .clickable(role = Role.Button) { selectedColorIdx = idx }
                  )
                }
              }
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (drawnStrokes.isNotEmpty()) {
                  Text(
                    text = "Undo",
                    style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = mutedInk,
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(surfaceBgColor)
                      .clickable(role = Role.Button) { drawnStrokes = drawnStrokes.dropLast(1) }
                      .padding(horizontal = 10.dp, vertical = 5.dp)
                  )
                  Text(
                    text = "Clear",
                    style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = mutedInk,
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(surfaceBgColor)
                      .clickable(role = Role.Button) { drawnStrokes = emptyList() }
                      .padding(horizontal = 10.dp, vertical = 5.dp)
                  )
                }
              }
            }
          }
        }
      }

      // Silent Self-Destruct Timer selector
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          Text(
            text = "Vanish after reveal",
            style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
            color = contentInk
          )
          Text(
            text = if (timerSeconds > 0) "Silent vanish · Screenshots blocked" else "Stays revealed",
            style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
            color = mutedInk
          )
        }
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf(0 to "Off", 10 to "10s", 15 to "15s", 30 to "30s").forEach { (sec, label) ->
            val active = timerSeconds == sec
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(if (active) colors.accentSoft else surfaceBgColor)
                .border(
                  width = 1.dp,
                  color = if (active) colors.accent else contentInk.copy(alpha = 0.10f),
                  shape = RoundedCornerShape(10.dp)
                )
                .clickable(role = Role.Button) { timerSeconds = sec }
                .padding(vertical = 8.dp)
                .testTag("scratch_timer_$sec"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = label,
                style = VeilTextStyles.labelChip.copy(
                  fontSize = 12.5.sp,
                  fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = if (active) colors.accent else contentInk
              )
            }
          }
        }
      }

      // Confirm button
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(if (canCreate) colors.accent else surfaceBgColor)
          .tactilePress(
            scaleDown = 0.97f,
            hapticOnClick = true,
            enabled = canCreate,
            role = Role.Button
          ) {
            val card = when (selectedType) {
              "image" -> ScratchCardData(
                id = 0L,
                contentType = "image",
                imagePath = pickedImagePath,
                isRevealed = false,
                timerSeconds = timerSeconds
              )
              "draw" -> ScratchCardData(
                id = 0L,
                contentType = "draw",
                strokes = drawnStrokes,
                isRevealed = false,
                timerSeconds = timerSeconds
              )
              else -> ScratchCardData(
                id = 0L,
                contentType = "text",
                secretText = secretText.trim(),
                isRevealed = false,
                timerSeconds = timerSeconds
              )
            }
            onCreate(card)
          }
          .testTag("scratch_creator_confirm"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = "Hide Under Foil",
          style = VeilTextStyles.labelChip.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
          color = if (canCreate) Color.White else mutedInk
        )
      }

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}
