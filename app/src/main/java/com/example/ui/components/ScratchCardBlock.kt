package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.backup.CryptoVaultManager
import com.example.data.ScratchCardData
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import java.io.File

@Composable
fun ScratchCardBlock(
  card: ScratchCardData,
  isReadOnlyMode: Boolean,
  tonalSurfaceColor: Color,
  contentInk: Color,
  mutedInk: Color,
  onUpdateCard: (ScratchCardData) -> Unit,
  onDeleteCard: () -> Unit,
  onExpiredVanish: (ScratchCardData) -> Unit = {},
  onOpenImageLightbox: (ScratchCardData) -> Unit = {},
  onGestureLockChanged: (Boolean) -> Unit,
  modifier: Modifier = Modifier
) {
  val context = LocalContext.current
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val fontFamily = LocalVeilFontFamily.current
  val drawPalette = remember(colors) { colors.drawingPalette() }

  val isTimed = card.timerSeconds > 0
  var isVanishing by remember(card.id) { mutableStateOf(false) }
  val latestOnExpired by rememberUpdatedState(onExpiredVanish)
  val latestCardRef by rememberUpdatedState(card)

  // Silent self-destruct after reveal: zero visible countdown, smooth block-only fade + shrink
  LaunchedEffect(card.id, card.isRevealed, card.timerSeconds) {
    if (card.isRevealed && card.timerSeconds > 0) {
      delay(card.timerSeconds * 1000L)
      isVanishing = true
      delay(460L)
      latestOnExpired(latestCardRef)
    }
  }

  var isEditing by remember(card.id) {
    mutableStateOf(card.contentType == "text" && card.secretText.isBlank() && !isReadOnlyMode)
  }
  var draftText by remember(card.id, card.secretText) { mutableStateOf(card.secretText) }

  // Normalized scratch trails in 0f..1f coordinates (10x5 = 50 grid cells; >= 28 = >= 56% cleared)
  val scratchPaths = remember(card.id, card.isRevealed) { mutableStateListOf<List<Offset>>() }
  val activeTrail = remember(card.id, card.isRevealed) { mutableStateListOf<Offset>() }
  val coveredCells = remember(card.id, card.isRevealed) { HashSet<Int>() }
  var scratchTick by remember(card.id, card.isRevealed) { mutableIntStateOf(0) }

  val shape = RoundedCornerShape(18.dp)
  val borderColor = contentInk.copy(alpha = if (colors.isDark) 0.16f else 0.12f)
  val foilPrimary = if (colors.isDark) Color(0xFF474A5E) else Color(0xFFC8CDD8)
  val foilHighlight = if (colors.isDark) Color(0xFF666B85) else Color(0xFFE7EAF2)
  val foilShadow = if (colors.isDark) Color(0xFF343747) else Color(0xFFB3B9C7)
  val revealSpringScale by animateFloatAsState(
    targetValue = if (card.isRevealed) 1f else 0.985f,
    animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow),
    label = "scratch_reveal_scale"
  )

  AnimatedVisibility(
    visible = !isVanishing,
    exit = fadeOut(tween(450, easing = FastOutSlowInEasing)) +
      shrinkVertically(tween(450, easing = FastOutSlowInEasing)),
    modifier = modifier.fillMaxWidth()
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .graphicsLayer {
          scaleX = revealSpringScale
          scaleY = revealSpringScale
        }
        .clip(shape)
        .background(tonalSurfaceColor.copy(alpha = 0.88f))
        .border(1.dp, borderColor, shape)
        .padding(12.dp)
        .testTag("scratch_card_block_${card.id}"),
      verticalArrangement = Arrangement.spacedBy(10.dp)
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
          VeilIcons.SparklesOutline(tint = contentInk.copy(alpha = 0.82f), size = 14.dp)
          Text(
            text = if (card.isRevealed) "SCRATCH CARD · REVEALED" else "SCRATCH TO REVEAL",
            style = VeilTextStyles.sectionLabel.copy(fontSize = 10.5.sp, letterSpacing = 0.9.sp),
            color = mutedInk
          )
        }

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          if (card.isRevealed && !isTimed && card.hasContent()) {
            Text(
              text = "Re-cover",
              style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
              color = contentInk.copy(alpha = 0.8f),
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(contentInk.copy(alpha = 0.08f))
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                  scratchPaths.clear()
                  activeTrail.clear()
                  coveredCells.clear()
                  onUpdateCard(card.copy(isRevealed = false))
                }
                .padding(horizontal = 8.dp, vertical = 4.dp)
                .testTag("scratch_recover_${card.id}")
            )
          }
          if (!isReadOnlyMode && !isEditing && card.contentType == "text" && !(isTimed && card.isRevealed)) {
            Text(
              text = "Edit",
              style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
              color = mutedInk,
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                  draftText = card.secretText
                  isEditing = true
                }
                .padding(horizontal = 6.dp, vertical = 4.dp)
                .testTag("scratch_edit_${card.id}")
            )
          }
          if (!isReadOnlyMode && !(isTimed && card.isRevealed)) {
            Box(
              modifier = Modifier
                .size(28.dp)
                .clip(RoundedCornerShape(8.dp))
                .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button) {
                  onDeleteCard()
                }
                .testTag("scratch_delete_${card.id}"),
              contentAlignment = Alignment.Center
            ) {
              VeilIcons.Close(tint = mutedInk, size = 15.dp)
            }
          }
        }
      }

      if (isEditing && !isReadOnlyMode && card.contentType == "text") {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          BasicTextField(
            value = draftText,
            onValueChange = { draftText = it },
            textStyle = VeilTextStyles.cardBody.copy(
              color = contentInk,
              fontFamily = fontFamily,
              fontSize = 15.sp
            ),
            cursorBrush = SolidColor(contentInk),
            decorationBox = { inner ->
              Box(
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 64.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(contentInk.copy(alpha = 0.05f))
                  .padding(12.dp)
              ) {
                if (draftText.isEmpty()) {
                  Text(
                    text = "Write a secret message to hide under foil...",
                    style = VeilTextStyles.cardBody.copy(fontFamily = fontFamily),
                    color = mutedInk.copy(alpha = 0.65f)
                  )
                }
                inner()
              }
            },
            modifier = Modifier
              .fillMaxWidth()
              .testTag("scratch_secret_input_${card.id}")
          )

          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
          ) {
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(contentInk.copy(alpha = if (draftText.isNotBlank()) 0.14f else 0.06f))
                .tactilePress(
                  scaleDown = 0.95f,
                  hapticOnClick = true,
                  enabled = draftText.isNotBlank(),
                  role = Role.Button
                ) {
                  scratchPaths.clear()
                  activeTrail.clear()
                  coveredCells.clear()
                  onUpdateCard(card.copy(secretText = draftText.trim(), isRevealed = false))
                  isEditing = false
                }
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("scratch_hide_confirm_${card.id}")
            ) {
              Text(
                text = "Hide Under Foil",
                style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                color = if (draftText.isNotBlank()) contentInk else mutedInk
              )
            }
          }
        }
      } else {
        val foilShape = RoundedCornerShape(14.dp)
        val contentHeightMod = when (card.contentType) {
          "image" -> Modifier.fillMaxWidth().height(212.dp)
          "draw" -> Modifier.fillMaxWidth().height(196.dp)
          else -> Modifier.fillMaxWidth().heightIn(min = 104.dp)
        }
        Box(
          modifier = contentHeightMod
            .clip(foilShape)
            .background(contentInk.copy(alpha = 0.05f))
            .border(1.dp, borderColor, foilShape),
          contentAlignment = Alignment.Center
        ) {
          // Underlying content: Text, Image, or Draw
          when (card.contentType) {
            "image" -> {
              if (card.imagePath.isNotBlank()) {
                val latestOnOpenLightbox by rememberUpdatedState(onOpenImageLightbox)
                AsyncImage(
                  model = CryptoVaultManager.resolveReadableFile(context, card.imagePath),
                  contentDescription = "Hidden scratch image",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier
                    .fillMaxSize()
                    .then(
                      if (card.isRevealed) {
                        Modifier
                          .pointerInput(card.id, card.imagePath, card.isRevealed) {
                            detectTapGestures(
                              onTap = { latestOnOpenLightbox(latestCardRef) },
                              onDoubleTap = { latestOnOpenLightbox(latestCardRef) }
                            )
                          }
                          .testTag("scratch_revealed_image_${card.id}")
                      } else {
                        Modifier
                      }
                    )
                )
              }
            }
            "draw" -> {
              Canvas(
                modifier = Modifier
                  .fillMaxSize()
                  .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
              ) {
                drawNormalizedStrokes(
                  strokes = card.strokes,
                  palette = drawPalette,
                  eraserColor = Color.Transparent,
                  useClearEraser = true,
                  isDarkCanvas = colors.isDark
                )
              }
            }
            else -> {
              Text(
                text = card.secretText.ifBlank { "Hidden note" },
                fontFamily = fontFamily,
                style = VeilTextStyles.cardTitle.copy(
                  fontSize = 16.sp,
                  fontWeight = FontWeight.SemiBold,
                  lineHeight = 23.sp
                ),
                color = contentInk,
                textAlign = TextAlign.Center,
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 18.dp, vertical = 22.dp)
              )
            }
          }

          if (!card.isRevealed) {
            val latestOnUpdate by rememberUpdatedState(onUpdateCard)
            val latestCard by rememberUpdatedState(card)
            val latestLock by rememberUpdatedState(onGestureLockChanged)

            Canvas(
              modifier = Modifier
                .matchParentSize()
                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                .pointerInput(card.id, card.isRevealed) {
                  awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    latestLock(true)
                    try {
                      val w = size.width.toFloat().coerceAtLeast(1f)
                      val h = size.height.toFloat().coerceAtLeast(1f)
                      activeTrail.clear()

                      fun markPoint(pos: Offset) {
                        val nx = (pos.x / w).coerceIn(0f, 1f)
                        val ny = (pos.y / h).coerceIn(0f, 1f)
                        activeTrail.add(Offset(nx, ny))
                        val prevCount = coveredCells.size
                        val gx = (nx * 10f).toInt().coerceIn(0, 9)
                        val gy = (ny * 5f).toInt().coerceIn(0, 4)
                        for (dx in -1..1) {
                          for (dy in -1..1) {
                            val cx = (gx + dx).coerceIn(0, 9)
                            val cy = (gy + dy).coerceIn(0, 4)
                            coveredCells.add(cy * 10 + cx)
                          }
                        }
                        if (coveredCells.size / 6 > prevCount / 6) {
                          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        scratchTick++
                      }

                      markPoint(down.position)
                      down.consume()

                      while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                          if (activeTrail.isNotEmpty()) {
                            scratchPaths.add(activeTrail.toList())
                            activeTrail.clear()
                          }
                          break
                        }
                        markPoint(change.position)
                        change.consume()
                      }

                      // Reveal once >= 55% of foil is scratched (28 of 50 cells = 56%)
                      if (coveredCells.size >= 28 && !latestCard.isRevealed) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        latestOnUpdate(latestCard.copy(isRevealed = true))
                      }
                    } finally {
                      latestLock(false)
                    }
                  }
                }
                .testTag("scratch_foil_canvas_${card.id}")
            ) {
              @Suppress("UNUSED_VARIABLE")
              val tick = scratchTick

              drawRect(
                brush = Brush.linearGradient(
                  colors = listOf(foilShadow, foilPrimary, foilHighlight, foilPrimary, foilShadow),
                  start = Offset(0f, 0f),
                  end = Offset(size.width, size.height)
                )
              )
              val step = 18.dp.toPx()
              var x = -size.height
              while (x < size.width + size.height) {
                drawLine(
                  color = Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.16f),
                  start = Offset(x, 0f),
                  end = Offset(x + size.height, size.height),
                  strokeWidth = 2.dp.toPx()
                )
                x += step
              }

              val brushRadius = 28.dp.toPx()
              val strokeStyle = Stroke(
                width = brushRadius,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
              )

              fun drawClearTrail(pts: List<Offset>) {
                if (pts.isEmpty()) return
                if (pts.size == 1) {
                  drawCircle(
                    color = Color.Transparent,
                    radius = brushRadius * 0.52f,
                    center = Offset(pts[0].x * size.width, pts[0].y * size.height),
                    blendMode = BlendMode.Clear
                  )
                } else {
                  val p = Path().apply {
                    moveTo(pts[0].x * size.width, pts[0].y * size.height)
                    for (i in 1 until pts.size) {
                      lineTo(pts[i].x * size.width, pts[i].y * size.height)
                    }
                  }
                  drawPath(
                    path = p,
                    color = Color.Transparent,
                    style = strokeStyle,
                    blendMode = BlendMode.Clear
                  )
                }
              }

              scratchPaths.forEach { drawClearTrail(it) }
              if (activeTrail.isNotEmpty()) {
                drawClearTrail(activeTrail)
              }
            }

            if (scratchPaths.isEmpty() && activeTrail.isEmpty()) {
              Text(
                text = "Rub here to scratch",
                style = VeilTextStyles.labelChip.copy(
                  fontSize = 12.5.sp,
                  fontWeight = FontWeight.SemiBold
                ),
                color = if (colors.isDark) Color.White.copy(alpha = 0.85f) else Color(0xFF3E4454)
              )
            }
          }
        }
      }
    }
  }
}
