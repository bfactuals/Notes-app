package com.example.ui.components

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.SocialLinksConfig
import com.example.ui.theme.DoodleCoral
import com.example.ui.theme.DoodleMint
import com.example.ui.theme.DoodleOrange
import com.example.ui.theme.DoodlePink
import com.example.ui.theme.DoodlePurple
import com.example.ui.theme.DoodleSkyBlue
import com.example.ui.theme.DoodleYellowHighlighter
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Welcome Gift modal ("Veil Pro, on us") with Crown icon, 7-second shrinking countdown bar
 * (auto-dismisses at 0s if unclaimed), confetti on claim, and in-place switch to claimed state
 * offering "Gift Free Pro to a Friend" share button + "Done".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProGiftModalDialog(
  downloadUrl: String = "${SocialLinksConfig.DEFAULT_GITHUB_REPO}/releases/latest",
  onRedeemPromoCode: (String) -> Boolean = { false },
  onClaim: () -> Unit,
  onDismiss: (wasClaimed: Boolean) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val cardShape = RoundedCornerShape(28.dp)
  val featurePills = listOf("Smart links", "Self-destruct", "Calculator", "Notif pin", "Bio lock", "Prompt blocks")

  var isClaimed by remember { mutableStateOf(false) }
  var celebrationTrigger by remember { mutableIntStateOf(0) }
  var promoCodeInput by remember { mutableStateOf("") }
  var promoError by remember { mutableStateOf<String?>(null) }
  var isPromoFieldFocused by remember { mutableStateOf(false) }
  val countdownProgress = remember { Animatable(1f) }

  LaunchedEffect(isClaimed, isPromoFieldFocused, promoCodeInput.isNotEmpty()) {
    if (!isClaimed && !isPromoFieldFocused && promoCodeInput.isEmpty()) {
      countdownProgress.snapTo(1f)
      countdownProgress.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 7_000, easing = LinearEasing)
      )
      if (!isClaimed && !isPromoFieldFocused && promoCodeInput.isEmpty()) {
        onDismiss(false)
      }
    }
  }

  Dialog(
    onDismissRequest = { onDismiss(isClaimed) },
    properties = DialogProperties(
      dismissOnBackPress = true,
      dismissOnClickOutside = true,
      usePlatformDefaultWidth = false
    )
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null
        ) { onDismiss(isClaimed) }
    ) {
      Box(
        modifier = Modifier
          .align(Alignment.Center)
          .fillMaxWidth()
          .padding(horizontal = 24.dp)
          .widthIn(max = 396.dp)
          .shadow(24.dp, cardShape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
          .clip(cardShape)
          .background(colors.surface)
          .border(
            width = 1.dp,
            color = colors.accent.copy(alpha = if (colors.isDark) 0.42f else 0.28f),
            shape = cardShape
          )
          .pointerInput(Unit) { detectTapGestures { } }
          .padding(horizontal = 24.dp, vertical = 26.dp)
          .testTag("pro_gift_modal_dialog")
      ) {
        if (!isClaimed) {
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Box(
              modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(colors.accent.copy(alpha = 0.16f))
                .border(1.dp, colors.accent.copy(alpha = 0.45f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              VeilIcons.CrownOutline(tint = colors.accent, size = 28.dp)
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = "Veil Pro, on us",
                style = VeilTextStyles.editorTitle.copy(fontSize = 22.sp, lineHeight = 28.sp),
                color = colors.text,
                textAlign = TextAlign.Center
              )

              Text(
                text = "100% off, forever. Unlock all Pro tools free.",
                style = VeilTextStyles.cardBody.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
                color = colors.muted,
                textAlign = TextAlign.Center
              )
            }

            FlowRow(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
              verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              featurePills.forEach { label ->
                Box(
                  modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accentSoft)
                    .border(1.dp, colors.accent.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                  Text(
                    text = label,
                    style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium),
                    color = colors.text
                  )
                }
              }
            }

            // Sleek 7-second linear shrinking countdown bar
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .clip(CircleShape)
                .background(colors.accentSoft)
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth(countdownProgress.value.coerceIn(0f, 1f))
                  .fillMaxHeight()
                  .clip(CircleShape)
                  .background(colors.accent)
              )
            }

            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.accent)
                .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
                  isClaimed = true
                  celebrationTrigger += 1
                  onClaim()
                }
                .testTag("claim_free_pro_button"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "Claim free Pro",
                style = VeilTextStyles.cardTitle.copy(fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onAccent
              )
            }

            // Manual promo code input + Apply
            Column(
              modifier = Modifier.fillMaxWidth(),
              verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                OutlinedTextField(
                  value = promoCodeInput,
                  onValueChange = {
                    promoCodeInput = it.take(48)
                    promoError = null
                  },
                  singleLine = true,
                  placeholder = {
                    Text(
                      text = "Enter Promo Code",
                      style = VeilTextStyles.meta.copy(fontSize = 13.sp),
                      color = colors.muted
                    )
                  },
                  textStyle = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp, color = colors.text),
                  shape = RoundedCornerShape(14.dp),
                  colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.hiddenBorder.copy(alpha = 0.35f),
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text,
                    cursorColor = colors.accent
                  ),
                  modifier = Modifier
                    .weight(1f)
                    .onFocusChanged { isPromoFieldFocused = it.isFocused }
                    .testTag("pro_gift_promo_input")
                )
                Box(
                  modifier = Modifier
                    .height(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(colors.accentSoft)
                    .border(1.dp, colors.accent.copy(alpha = 0.38f), RoundedCornerShape(14.dp))
                    .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
                      if (onRedeemPromoCode(promoCodeInput)) {
                        promoError = null
                        isClaimed = true
                        celebrationTrigger += 1
                        onClaim()
                      } else {
                        promoError = "Invalid promo code"
                      }
                    }
                    .padding(horizontal = 16.dp)
                    .testTag("pro_gift_promo_apply_button"),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = "Apply",
                    style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.accent
                  )
                }
              }
              if (promoError != null) {
                Text(
                  text = promoError!!,
                  style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
                  color = MaterialTheme.colorScheme.error,
                  modifier = Modifier.padding(start = 4.dp)
                )
              }
            }

            TextButton(
              onClick = { onDismiss(false) },
              modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("pro_gift_maybe_later_button")
            ) {
              Text(
                text = "Maybe later",
                style = VeilTextStyles.cardBody.copy(fontWeight = FontWeight.Medium),
                color = colors.muted
              )
            }
          }
        } else {
          val emeraldTint = if (colors.isDark) Color(0xFF34D399) else Color(0xFF047857)
          val emeraldBg = Color(0xFF10B981).copy(alpha = if (colors.isDark) 0.16f else 0.14f)
          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
          ) {
            Box(
              modifier = Modifier
                .size(60.dp)
                .clip(CircleShape)
                .background(emeraldBg)
                .border(1.dp, emeraldTint.copy(alpha = 0.5f), CircleShape),
              contentAlignment = Alignment.Center
            ) {
              VeilIcons.CrownOutline(tint = emeraldTint, size = 28.dp)
            }

            Column(
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Text(
                text = "Veil Pro is yours",
                style = VeilTextStyles.editorTitle.copy(fontSize = 22.sp, lineHeight = 28.sp),
                color = colors.text,
                textAlign = TextAlign.Center
              )

              Text(
                text = "All 7 Pro tools are active, 100% free forever.",
                style = VeilTextStyles.cardBody.copy(fontSize = 14.5.sp, lineHeight = 20.sp),
                color = colors.muted,
                textAlign = TextAlign.Center
              )
            }

            Spacer(modifier = Modifier.height(2.dp))

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(colors.accent)
                .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
                  val shareText = "I've been using Veil Notes — a fast, offline-first, ad-free notes app with Pro features completely free forever. Try it here:\n$downloadUrl"
                  val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Try Veil Notes (Free Pro)")
                    putExtra(Intent.EXTRA_TEXT, shareText)
                  }
                  runCatching {
                    context.startActivity(Intent.createChooser(intent, "Gift Free Pro"))
                  }
                }
                .testTag("modal_gift_friend_button"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
              VeilIcons.ShareOutline(tint = colors.onAccent, size = 18.dp)
              Text(
                text = "Gift Free Pro to a Friend",
                style = VeilTextStyles.cardTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = colors.onAccent
              )
            }

            TextButton(
              onClick = { onDismiss(true) },
              modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .testTag("pro_gift_done_button")
            ) {
              Text(
                text = "Done",
                style = VeilTextStyles.cardBody.copy(fontWeight = FontWeight.SemiBold),
                color = colors.text
              )
            }
          }
        }
      }

      if (celebrationTrigger > 0) {
        ConfettiCelebrationOverlay(triggerKey = celebrationTrigger)
      }
    }
  }
}

private data class ConfettiPiece(
  val startXFrac: Float,
  val startYFrac: Float,
  val vx: Float,
  val vy: Float,
  val widthDp: Float,
  val heightDp: Float,
  val color: Color,
  val rotationSpeed: Float,
  val initialAngle: Float
)

/**
 * Lightweight 2-second Compose Canvas confetti celebration overlay + floating
 * "Pro Features Unlocked! 🎉" toast with subtle haptic feedback.
 */
@Composable
fun ConfettiCelebrationOverlay(
  triggerKey: Int,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current

  var isPlaying by remember { mutableStateOf(false) }
  var showUnlockedToast by remember { mutableStateOf(false) }
  var elapsedSec by remember { mutableFloatStateOf(0f) }

  val particles = remember(triggerKey) {
    if (triggerKey <= 0) {
      emptyList()
    } else {
      val palette = listOf(
        colors.accent,
        DoodlePink,
        DoodleYellowHighlighter,
        DoodleMint,
        DoodleSkyBlue,
        DoodleCoral,
        DoodlePurple,
        DoodleOrange
      )
      val rng = Random(triggerKey * 9973 + 17)
      List(72) { idx ->
        val angleRad = (-Math.PI / 2.0) + rng.nextDouble(-1.05, 1.05)
        val speed = rng.nextDouble(420.0, 1250.0).toFloat()
        ConfettiPiece(
          startXFrac = 0.12f + rng.nextFloat() * 0.76f,
          startYFrac = 0.16f + rng.nextFloat() * 0.22f,
          vx = (cos(angleRad) * speed * 0.55f).toFloat(),
          vy = (sin(angleRad) * speed * 0.75f).toFloat(),
          widthDp = 6f + rng.nextFloat() * 5f,
          heightDp = 9f + rng.nextFloat() * 7f,
          color = palette[idx % palette.size],
          rotationSpeed = rng.nextFloat() * 420f - 210f,
          initialAngle = rng.nextFloat() * 360f
        )
      }
    }
  }

  LaunchedEffect(triggerKey) {
    if (triggerKey <= 0) return@LaunchedEffect
    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    showUnlockedToast = true
    if (!reduceMotion) {
      isPlaying = true
      elapsedSec = 0f
      val startNanos = withFrameNanos { it }
      val durationSec = 2.0f
      while (elapsedSec < durationSec) {
        val nowNanos = withFrameNanos { it }
        elapsedSec = ((nowNanos - startNanos) / 1_000_000_000f).coerceAtLeast(0f)
      }
      isPlaying = false
    } else {
      delay(2000L)
    }
    delay(600L)
    showUnlockedToast = false
  }

  Box(modifier = modifier.fillMaxSize()) {
    if (isPlaying && particles.isNotEmpty()) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        val t = elapsedSec
        val gravity = 1550f
        val fadeAlpha = (1f - ((t - 1.35f) / 0.65f)).coerceIn(0f, 1f)
        particles.forEach { p ->
          val x = (p.startXFrac * size.width) + (p.vx * t)
          val y = (p.startYFrac * size.height) + (p.vy * t) + (0.5f * gravity * t * t)
          if (y < size.height + 60f) {
            val w = p.widthDp.dp.toPx()
            val h = p.heightDp.dp.toPx()
            rotate(degrees = p.initialAngle + p.rotationSpeed * t, pivot = Offset(x, y)) {
              drawRect(
                color = p.color.copy(alpha = fadeAlpha),
                topLeft = Offset(x - w / 2f, y - h / 2f),
                size = Size(w, h)
              )
            }
          }
        }
      }
    }

    AnimatedVisibility(
      visible = showUnlockedToast,
      enter = fadeIn(tween(180)) + slideInVertically { 48 },
      exit = fadeOut(tween(220)) + slideOutVertically { 48 },
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 24.dp, start = 20.dp, end = 20.dp)
    ) {
      val shape = RoundedCornerShape(24.dp)
      Row(
        modifier = Modifier
          .shadow(12.dp, shape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
          .clip(shape)
          .background(colors.surface)
          .border(1.dp, colors.accent.copy(alpha = 0.55f), shape)
          .padding(horizontal = 18.dp, vertical = 11.dp)
          .testTag("pro_unlocked_toast"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Pro Features Unlocked! 🎉",
          style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp),
          color = colors.text
        )
      }
    }
  }
}
