package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CreatorScratchRestoreStore
import com.example.data.ProUnlockManager
import com.example.share.VeilViewOnceManager
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreatorToolsSheet(
  viewModel: VeilViewModel,
  onMessage: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val unlockState by ProUnlockManager.state.collectAsState()
  val bypassFlagSecure by viewModel.creatorBypassFlagSecure.collectAsState()
  val backupConfig by viewModel.driveBackupConfig.collectAsState()

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp)
        .testTag("creator_options_sheet"),
      verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column {
          Text(
            text = "Creator Mode",
            style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text
          )
          Text(
            text = "Diagnostics, simulators & testing overrides",
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = colors.muted
          )
        }
        TextButton(onClick = onDismiss) {
          Text("Done", color = colors.accent, fontWeight = FontWeight.SemiBold)
        }
      }

      FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        CreatorStatusChip("Vault Shield: Active", true)
        CreatorStatusChip(
          if (backupConfig.isAutoBackupReady) "Auto-Backup: Ready" else "Auto-Backup: Off",
          backupConfig.isAutoBackupReady
        )
        CreatorStatusChip(
          if (bypassFlagSecure) "Screen Shield: Bypassed" else "Screen Shield: Protected",
          !bypassFlagSecure
        )
      }

      CreatorSheetToggleRow(
        title = "Bypass Screen Shield (Testing)",
        subtitle = "Allow screenshots on Vault, Received & timed notes",
        checked = bypassFlagSecure,
        onCheckedChange = { enabled ->
          viewModel.setCreatorBypassFlagSecure(enabled)
          onMessage(if (enabled) "Screenshot protection bypassed for testing." else "Screenshot protection restored.")
        },
        tag = "creator_bypass_flag_secure_switch"
      )

      CreatorSheetToggleRow(
        title = "Creator Pro Mode",
        subtitle = "Keep all Pro tools unlocked offline",
        checked = unlockState.isCreatorProMode,
        onCheckedChange = { enabled ->
          ProUnlockManager.setCreatorProMode(context, enabled)
          onMessage(if (enabled) "Creator Pro Mode enabled." else "Creator Pro Mode turned off.")
        },
        tag = "creator_pro_mode_switch"
      )

      CreatorSheetToggleRow(
        title = "Bypass Incoming View Once",
        subtitle = "Open received View Once files without destroying them",
        checked = unlockState.isBypassIncomingViewOnce,
        onCheckedChange = { enabled ->
          ProUnlockManager.setBypassIncomingViewOnce(context, enabled)
          onMessage(if (enabled) "Incoming View Once bypass active." else "Normal View Once protection restored.")
        },
        tag = "creator_bypass_view_once_switch"
      )

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.bg)
          .border(1.dp, colors.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
          .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = "Popup & Update Simulators",
          style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          CreatorMiniButton("Soft Update", Modifier.weight(1f), "creator_preview_soft_update") {
            onDismiss()
            viewModel.previewCreatorUpdateDialog(forceUpdate = false)
          }
          CreatorMiniButton("Force Update", Modifier.weight(1f), "creator_preview_force_update") {
            onDismiss()
            viewModel.previewCreatorUpdateDialog(forceUpdate = true)
          }
          CreatorMiniButton("Telegram", Modifier.weight(1f), "creator_preview_telegram") {
            onDismiss()
            viewModel.previewCreatorTelegramPopup()
          }
        }
      }

      CreatorSheetActionRow(
        title = "Simulate Received Note",
        subtitle = "Insert a locked 24h note with a 1h scratch card into Received",
        actionLabel = "Create",
        onClick = {
          viewModel.simulateReceivedProtectedNote {
            onMessage("Simulated received note added to Received.")
          }
        },
        tag = "creator_simulate_received_btn"
      )

      CreatorSheetActionRow(
        title = "Fast-Forward Active Timers",
        subtitle = "Expire all active note & scratch card timers in 5s",
        actionLabel = "5s",
        onClick = {
          viewModel.fastForwardActiveTimersTo5s { count ->
            onMessage(
              if (count > 0) "$count timed note(s)/scratch(es) set to expire in 5s."
              else "No active timed notes or scratch cards found."
            )
          }
        },
        tag = "creator_fast_forward_timers_btn"
      )

      CreatorSheetActionRow(
        title = "Reset Popup & Hint Counters",
        subtitle = "Reset Telegram launch count, cooldown & tip flags",
        actionLabel = "Reset",
        onClick = {
          viewModel.resetAllPopupAndHintCounters(context) {
            onMessage("Popup and hint counters reset.")
          }
        },
        tag = "creator_reset_counters_btn"
      )

      CreatorSheetActionRow(
        title = "Reset View Once History",
        subtitle = "Allow previously opened View Once test files to reopen",
        actionLabel = "Reset",
        onClick = {
          VeilViewOnceManager.clearAllConsumedHistory(context)
          onMessage("View Once history cleared.")
        },
        tag = "creator_reset_view_once_btn"
      )

      val fadedScratchCount = remember(unlockState) { CreatorScratchRestoreStore.getFadedCount(context) }
      CreatorSheetActionRow(
        title = "Restore Faded Scratches",
        subtitle = if (fadedScratchCount > 0) "$fadedScratchCount vanished scratch card(s) ready" else "Restore vanished scratch cards",
        actionLabel = "Restore",
        onClick = {
          viewModel.restoreCreatorFadedScratches { count ->
            onMessage(if (count > 0) "Restored $count scratch card(s) under foil." else "No faded scratch cards to restore.")
          }
        },
        tag = "creator_restore_scratches_btn"
      )

      Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        CreatorMiniButton("Preview Celebration", Modifier.weight(1f), "creator_preview_celebration_btn") {
          onDismiss()
          viewModel.triggerProCelebrationPreview()
        }
        CreatorMiniButton("Sync GitHub Gist", Modifier.weight(1f), "creator_sync_gist_btn") {
          viewModel.refreshRemoteData(force = true)
          onMessage("Syncing GitHub Gist now…")
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
    }
  }
}

@Composable
private fun CreatorStatusChip(label: String, active: Boolean) {
  val colors = VeilThemeTokens.colors
  val tint = if (active) Color(0xFF10B981) else colors.muted
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(10.dp))
      .background(tint.copy(alpha = if (colors.isDark) 0.16f else 0.11f))
      .border(1.dp, tint.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
      .padding(horizontal = 9.dp, vertical = 4.dp)
  ) {
    Text(text = label, style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold), color = tint)
  }
}

@Composable
private fun CreatorMiniButton(text: String, modifier: Modifier = Modifier, tag: String, onClick: () -> Unit) {
  val colors = VeilThemeTokens.colors
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(colors.accentSoft)
      .border(1.dp, colors.accent.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
      .clickable(role = Role.Button, onClick = onClick)
      .padding(vertical = 10.dp, horizontal = 8.dp)
      .testTag(tag),
    contentAlignment = Alignment.Center
  ) {
    Text(text = text, style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = colors.accent, maxLines = 1)
  }
}

@Composable
private fun CreatorSheetToggleRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(colors.bg)
      .border(1.dp, colors.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(text = title, style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold), color = colors.text)
      Text(text = subtitle, style = VeilTextStyles.meta.copy(fontSize = 11.5.sp), color = colors.muted)
    }
    Switch(checked = checked, onCheckedChange = onCheckedChange, modifier = Modifier.testTag(tag))
  }
}

@Composable
private fun CreatorSheetActionRow(
  title: String,
  subtitle: String,
  actionLabel: String,
  onClick: () -> Unit,
  tag: String
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(colors.bg)
      .border(1.dp, colors.muted.copy(alpha = 0.22f), RoundedCornerShape(14.dp))
      .padding(horizontal = 14.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(text = title, style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold), color = colors.text)
      Text(text = subtitle, style = VeilTextStyles.meta.copy(fontSize = 11.5.sp), color = colors.muted)
    }
    Box(
      modifier = Modifier
        .clip(RoundedCornerShape(10.dp))
        .background(colors.accentSoft)
        .clickable(role = Role.Button, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp)
        .testTag(tag)
    ) {
      Text(text = actionLabel, style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold), color = colors.accent)
    }
  }
}
