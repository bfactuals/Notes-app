package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DoodleStrokeData
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignatureSheet(
  savedSignatureStrokes: List<DoodleStrokeData>,
  onSavePersonalSignature: (List<DoodleStrokeData>) -> Unit,
  onConfirmSign: (List<DoodleStrokeData>) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val borderColor = if (colors.isDark) colors.hiddenBorder.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)

  var drawnStrokes by remember { mutableStateOf<List<DoodleStrokeData>>(emptyList()) }
  var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
  var saveAsPersonal by remember(savedSignatureStrokes) {
    mutableStateOf(savedSignatureStrokes.isEmpty())
  }
  val inkPalette = remember(colors.text) { listOf(colors.text) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(start = 20.dp, end = 20.dp, bottom = 22.dp)
        .testTag("signature_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          VeilIcons.FountainPen(tint = colors.accent, size = 20.dp)
          Text(
            text = "Sign",
            style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = colors.text
          )
        }
        if (drawnStrokes.isNotEmpty()) {
          Text(
            text = "Clear",
            style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
            color = colors.accent,
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .clickable(role = Role.Button) { drawnStrokes = emptyList() }
              .padding(horizontal = 10.dp, vertical = 6.dp)
              .testTag("signature_clear_btn")
          )
        }
      }

      if (savedSignatureStrokes.isNotEmpty()) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .height(54.dp)
              .clip(RoundedCornerShape(10.dp))
              .background(colors.surface)
              .border(1.dp, borderColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
              .padding(6.dp)
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawNormalizedStrokes(
                strokes = savedSignatureStrokes,
                palette = inkPalette,
                eraserColor = Color.Transparent,
                widthScale = 0.85f,
                isDarkCanvas = colors.isDark
              )
            }
          }
          Box(
            modifier = Modifier
              .height(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(colors.accent)
              .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
                onConfirmSign(savedSignatureStrokes)
              }
              .padding(horizontal = 14.dp)
              .testTag("signature_use_saved_btn"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Use Saved",
              style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
              color = colors.onAccent,
              maxLines = 1
            )
          }
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(172.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(colors.bg)
          .border(1.dp, borderColor, RoundedCornerShape(18.dp))
      ) {
        Canvas(
          modifier = Modifier
            .fillMaxSize()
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
                    colorIndex = 0,
                    widthDp = 2.9f,
                    alpha = 1f
                  )
                }
                activePoints = emptyList()
              }
            }
            .testTag("signature_draw_canvas")
        ) {
          val baselineY = size.height * 0.76f
          drawLine(
            color = colors.muted.copy(alpha = 0.22f),
            start = Offset(24.dp.toPx(), baselineY),
            end = Offset(size.width - 24.dp.toPx(), baselineY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
          )
          if (drawnStrokes.isNotEmpty()) {
            drawNormalizedStrokes(
              strokes = drawnStrokes,
              palette = inkPalette,
              eraserColor = Color.Transparent,
              isDarkCanvas = colors.isDark
            )
          }
          if (activePoints.isNotEmpty()) {
            drawNormalizedStrokes(
              strokes = listOf(
                DoodleStrokeData(
                  points = activePoints,
                  colorIndex = 0,
                  widthDp = 2.9f,
                  alpha = 1f
                )
              ),
              palette = inkPalette,
              eraserColor = Color.Transparent,
              isDarkCanvas = colors.isDark
            )
          }
        }

        if (drawnStrokes.isEmpty() && activePoints.isEmpty()) {
          Text(
            text = "Draw your signature here",
            style = VeilTextStyles.meta.copy(fontSize = 13.sp),
            color = colors.muted.copy(alpha = 0.65f),
            modifier = Modifier.align(Alignment.Center)
          )
        }
      }

      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .clickable(role = Role.Switch) { saveAsPersonal = !saveAsPersonal }
          .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = if (savedSignatureStrokes.isEmpty()) "Save my signature" else "Update saved signature",
          style = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp),
          color = colors.text
        )
        Switch(
          checked = saveAsPersonal,
          onCheckedChange = { saveAsPersonal = it },
          colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onAccent,
            checkedTrackColor = colors.accent,
            uncheckedThumbColor = colors.muted,
            uncheckedTrackColor = colors.bg
          ),
          modifier = Modifier.testTag("signature_save_personal_toggle")
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.bg)
            .border(1.dp, borderColor, RoundedCornerShape(16.dp))
            .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
              onDismiss()
            }
            .testTag("signature_cancel_btn"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Cancel",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text
          )
        }

        val canConfirm = drawnStrokes.isNotEmpty()
        Box(
          modifier = Modifier
            .weight(1.35f)
            .height(48.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (canConfirm) colors.accent else colors.bg)
            .border(
              1.dp,
              if (canConfirm) colors.accent else borderColor,
              RoundedCornerShape(16.dp)
            )
            .then(
              if (canConfirm) {
                Modifier.tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                  val clean = drawnStrokes.filter { it.points.isNotEmpty() }
                  if (saveAsPersonal && clean.isNotEmpty()) {
                    onSavePersonalSignature(clean)
                  }
                  if (clean.isNotEmpty()) {
                    onConfirmSign(clean)
                  }
                }
              } else {
                Modifier
              }
            )
            .testTag("signature_confirm_btn"),
          contentAlignment = Alignment.Center
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
          ) {
            VeilIcons.FountainPen(
              tint = if (canConfirm) colors.onAccent else colors.muted,
              size = 16.dp
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
              text = "Sign",
              style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Bold),
              color = if (canConfirm) colors.onAccent else colors.muted
            )
          }
        }
      }
    }
  }
}
