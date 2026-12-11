package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LinkPlatform
import com.example.data.TelegramPopupConfig
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun TelegramJoinPopupDialog(
  popup: TelegramPopupConfig,
  isMilestoneReminder: Boolean,
  onJoinTelegram: () -> Unit,
  onMaybeLater: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val tgTint = LinkPlatformIcons.accentColor(LinkPlatform.TELEGRAM, colors.isDark, colors.accent)
  val titleText = if (isMilestoneReminder) popup.milestoneTitle else popup.title
  val bodyText = if (isMilestoneReminder) popup.milestoneMessage else popup.message
  val primaryText = if (isMilestoneReminder) "Open Telegram" else popup.buttonText.ifBlank { "Join Telegram" }
  val secondaryText = if (isMilestoneReminder) "Dismiss" else "Maybe Later"

  AlertDialog(
    onDismissRequest = onMaybeLater,
    modifier = Modifier.testTag(if (isMilestoneReminder) "telegram_milestone_dialog" else "telegram_popup_dialog"),
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.text,
    shape = RoundedCornerShape(24.dp),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(tgTint.copy(alpha = if (colors.isDark) 0.22f else 0.14f)),
          contentAlignment = Alignment.Center
        ) {
          LinkPlatformIcons.PlatformIcon(
            platform = LinkPlatform.TELEGRAM,
            tint = tgTint,
            size = 21.dp
          )
        }
        Text(
          text = titleText,
          style = VeilTextStyles.cardTitle.copy(fontSize = 17.5.sp, fontWeight = FontWeight.Bold),
          color = colors.text,
          modifier = Modifier.weight(1f)
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (bodyText.isNotBlank()) {
          Text(
            text = bodyText,
            style = VeilTextStyles.cardBody,
            color = colors.muted
          )
        }
        Button(
          onClick = onJoinTelegram,
          modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .testTag("telegram_popup_join"),
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent
          )
        ) {
          Text(
            text = primaryText,
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent
          )
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onMaybeLater,
        modifier = Modifier.testTag("telegram_popup_remind")
      ) {
        Text(
          text = secondaryText,
          style = VeilTextStyles.cardBody.copy(fontWeight = FontWeight.Medium),
          color = colors.muted
        )
      }
    }
  )
}
