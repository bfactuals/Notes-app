package com.example.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import com.example.BuildConfig
import com.example.data.LinkPlatform
import com.example.data.TelegramPopupConfig
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * CapCut-inspired Telegram & community announcement card with app icon,
 * version/community badge, concise highlights, and 3 explicit actions:
 * Join Telegram · Maybe Later · Cancel (×).
 */
@Composable
fun TelegramJoinPopupDialog(
  popup: TelegramPopupConfig,
  onJoinTelegram: () -> Unit,
  onMaybeLater: () -> Unit,
  onCancel: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val context = LocalContext.current
  val tgTint = LinkPlatformIcons.accentColor(LinkPlatform.TELEGRAM, colors.isDark, colors.accent)

  val appIconBitmap = remember(context) {
    runCatching {
      context.packageManager.getApplicationIcon(context.packageName)
        .toBitmap(width = 128, height = 128)
        .asImageBitmap()
    }.getOrNull()
  }

  var shown by remember { mutableStateOf(reduceMotion) }
  LaunchedEffect(Unit) { shown = true }
  val animProgress by animateFloatAsState(
    targetValue = if (shown) 1f else 0f,
    animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
    label = "tg_popup_entrance"
  )

  val primaryText = popup.buttonText.ifBlank { "Join Telegram" }
  val laterText = popup.laterButtonText.ifBlank { "Maybe Later" }
  val bodyText = popup.message.trim().ifBlank {
    "Get early builds, changelog previews, and tips straight from Veil Studio."
  }

  Dialog(
    onDismissRequest = onCancel,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    val cardShape = RoundedCornerShape(28.dp)
    Column(
      modifier = Modifier
        .padding(horizontal = 22.dp)
        .widthIn(max = 360.dp)
        .fillMaxWidth()
        .graphicsLayer {
          val p = animProgress.coerceIn(0f, 1f)
          alpha = p
          val s = 0.92f + (0.08f * p)
          scaleX = s
          scaleY = s
          translationY = (1f - p) * 28f
        }
        .shadow(
          elevation = 20.dp,
          shape = cardShape,
          ambientColor = colors.shadow,
          spotColor = colors.shadow
        )
        .clip(cardShape)
        .background(colors.surface)
        .border(1.dp, colors.cardBorder, cardShape)
        .padding(start = 20.dp, end = 16.dp, top = 16.dp, bottom = 14.dp)
        .testTag("telegram_popup_dialog")
    ) {
      // Top row: App icon + Community badge + Cancel (×)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        if (appIconBitmap != null) {
          Image(
            bitmap = appIconBitmap,
            contentDescription = "Veil Notes",
            modifier = Modifier
              .size(46.dp)
              .clip(RoundedCornerShape(14.dp))
          )
        } else {
          Box(
            modifier = Modifier
              .size(46.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(tgTint.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
          ) {
            LinkPlatformIcons.PlatformIcon(platform = LinkPlatform.TELEGRAM, tint = tgTint, size = 22.dp)
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(colors.accentContainer)
              .padding(horizontal = 8.dp, vertical = 2.dp)
          ) {
            Text(
              text = "v${BuildConfig.VERSION_NAME} · Community",
              style = VeilTextStyles.labelChip.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
              color = colors.onAccentContainer
            )
          }
          Text(
            text = popup.title,
            style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = colors.text
          )
        }

        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.88f, hapticOnClick = true, role = Role.Button, onClick = onCancel)
            .semantics { contentDescription = "Cancel" }
            .testTag("telegram_popup_cancel"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = colors.muted, size = 18.dp)
        }
      }

      Spacer(modifier = Modifier.height(12.dp))

      // Concise CapCut-style highlights
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 4.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(colors.bg)
          .border(1.dp, colors.cardBorder, RoundedCornerShape(16.dp))
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = bodyText,
          style = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp),
          color = colors.text
        )
        PopupHighlightRow("New build drops & feature sneak peeks", colors.accent)
        PopupHighlightRow("Direct feedback & zero-spam release alerts", colors.accent)
      }

      Spacer(modifier = Modifier.height(16.dp))

      Button(
        onClick = onJoinTelegram,
        modifier = Modifier
          .fillMaxWidth()
          .padding(end = 4.dp)
          .height(48.dp)
          .testTag("telegram_popup_join"),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = colors.accent,
          contentColor = colors.onAccent
        )
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          LinkPlatformIcons.PlatformIcon(
            platform = LinkPlatform.TELEGRAM,
            tint = colors.onAccent,
            size = 18.dp
          )
          Text(
            text = primaryText,
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent
          )
        }
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .padding(top = 4.dp),
        contentAlignment = Alignment.Center
      ) {
        TextButton(
          onClick = onMaybeLater,
          modifier = Modifier
            .height(48.dp)
            .testTag("telegram_popup_remind")
        ) {
          Text(
            text = laterText,
            style = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp, fontWeight = FontWeight.Medium),
            color = colors.muted
          )
        }
      }
    }
  }
}

@Composable
private fun PopupHighlightRow(text: String, dotColor: androidx.compose.ui.graphics.Color) {
  val colors = VeilThemeTokens.colors
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Box(
      modifier = Modifier
        .size(6.dp)
        .clip(CircleShape)
        .background(dotColor)
    )
    Text(
      text = text,
      style = VeilTextStyles.meta.copy(fontSize = 12.sp),
      color = colors.muted
    )
  }
}
