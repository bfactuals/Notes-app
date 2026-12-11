package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RemoteConfigValidator
import com.example.data.SocialLinksConfig
import com.example.ui.components.ProGiftModalDialog
import com.example.ui.components.VeilIcons
import com.example.ui.components.VeilProIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*

@Composable
fun ProFeaturesScreen(
  viewModel: VeilViewModel,
  onBack: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val proFeatures by viewModel.proFeatures.collectAsState()
  val proGiftClaimed by viewModel.proGiftClaimed.collectAsState()
  val remoteConfig by viewModel.remoteConfig.collectAsState()

  var showClaimModal by remember { mutableStateOf(false) }

  val downloadUrl = remember(remoteConfig.appDownloadUrl, remoteConfig.socialLinks.githubRepo) {
    remoteConfig.resolvedDownloadUrl()
  }

  if (showClaimModal) {
    ProGiftModalDialog(
      downloadUrl = downloadUrl,
      onClaim = {
        viewModel.claimFreeProGift(emitOverlayCelebration = false)
      },
      onDismiss = { _ ->
        showClaimModal = false
      }
    )
  }

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 12.dp else 56.dp

  Scaffold(
    containerColor = colors.bg
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = innerPadding.calculateBottomPadding())
        .background(colors.bg)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 16.dp, top = effectiveTopPadding, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = "Navigate back" }
            .testTag("pro_features_back_button")
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
        }
        Text(
          text = "Pro Features",
          style = VeilThemeTokens.editorTitleStyle.copy(fontSize = 23.sp),
          color = colors.text,
          modifier = Modifier.weight(1f)
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(colors.accentContainer)
            .border(
              1.dp,
              colors.accent.copy(alpha = 0.45f),
              RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 10.dp, vertical = 5.dp)
            .testTag("pro_status_badge")
        ) {
          Text(
            text = if (proGiftClaimed) "PRO ACTIVE" else "100% OFF",
            style = VeilThemeTokens.labelChipStyle.copy(
              fontSize = 10.5.sp,
              fontWeight = FontWeight.Bold,
              letterSpacing = 0.6.sp
            ),
            color = colors.onAccentContainer
          )
        }
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {

        item {
          Text(
            text = "MODULAR TOOLS",
            style = VeilThemeTokens.sectionLabelStyle,
            color = colors.muted,
            modifier = Modifier.padding(top = 2.dp, start = 4.dp)
          )
        }

        // Grouped container listing all 6 modular Pro tools with soft rounded-square icon containers
        item {
          val groupShape = RoundedCornerShape(20.dp)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .shadow(2.dp, groupShape, ambientColor = colors.shadow, spotColor = colors.shadow)
              .clip(groupShape)
              .background(colors.surface)
          ) {
            fun handleToolToggle(requested: Boolean, apply: (Boolean) -> Unit) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              if (!proGiftClaimed && requested) {
                showClaimModal = true
              } else {
                apply(requested)
              }
            }

            ProFeatureToggleRow(
              title = "Self-Destructing Notes",
              subtitle = "Auto-delete after 1h, 24h, or 7d",
              checked = proFeatures.selfDestructEnabled,
              onCheckedChange = { handleToolToggle(it) { v -> viewModel.setProSelfDestruct(v) } },
              icon = { tint -> VeilIcons.HourglassOutline(tint = tint, size = 20.dp) },
              tag = "pro_self_destruct_switch"
            )
            ProToolDivider()
            ProFeatureToggleRow(
              title = "Smart Inline Calculator",
              subtitle = "Solve math after = + Space/Enter",
              checked = proFeatures.inlineCalcEnabled,
              onCheckedChange = { handleToolToggle(it) { v -> viewModel.setProInlineCalc(v) } },
              icon = { tint -> VeilIcons.CalculatorOutline(tint = tint, size = 20.dp) },
              tag = "pro_inline_calc_switch"
            )
            ProToolDivider()
            ProFeatureToggleRow(
              title = "Prompt / Code Blocks",
              subtitle = "Raw snippet cards with 1-tap Copy",
              checked = proFeatures.codeBlocksEnabled,
              onCheckedChange = { handleToolToggle(it) { v -> viewModel.setProCodeBlocks(v) } },
              icon = { tint -> VeilIcons.CodeOutline(tint = tint, size = 20.dp) },
              tag = "pro_code_blocks_switch"
            )
            ProToolDivider()
            ProFeatureToggleRow(
              title = "Local Version History",
              subtitle = "Restore from last 5 note edits",
              checked = proFeatures.versionHistoryEnabled,
              onCheckedChange = { handleToolToggle(it) { v -> viewModel.setProVersionHistory(v) } },
              icon = { tint -> VeilIcons.HistoryOutline(tint = tint, size = 20.dp) },
              tag = "pro_version_history_switch"
            )
            ProToolDivider()
            ProFeatureToggleRow(
              title = "Pin to Notification Bar",
              subtitle = "Keep notes in Android status bar",
              checked = proFeatures.pinNotificationEnabled,
              onCheckedChange = { handleToolToggle(it) { v -> viewModel.setProPinNotification(v) } },
              icon = { tint -> VeilProIcons.PinNotifOutline(tint = tint, size = 20.dp) },
              tag = "pro_pin_notification_switch"
            )
            ProToolDivider()
            ProFeatureToggleRow(
              title = "Biometric Note Lock",
              subtitle = "Lock notes with device fingerprint",
              checked = proFeatures.biometricLockEnabled,
              onCheckedChange = { handleToolToggle(it) { v -> viewModel.setProBiometricLock(v) } },
              icon = { tint -> VeilIcons.LockOutline(tint = tint, size = 20.dp) },
              tag = "pro_biometric_lock_switch"
            )
            ProToolDivider()
            ProFeatureToggleRow(
              title = "Smart Link Saver",
              subtitle = "Share-to-Veil cards & tracking cleaner",
              checked = proFeatures.smartLinkSaverEnabled,
              onCheckedChange = { handleToolToggle(it) { v -> viewModel.setProSmartLinkSaver(v) } },
              icon = { tint -> VeilIcons.LinkOutline(tint = tint, size = 20.dp) },
              tag = "pro_smart_link_saver_switch"
            )
            ProToolDivider()
            ProFeatureToggleRow(
              title = "Music",
              subtitle = "Play calm sounds or your own song",
              checked = proFeatures.backgroundMusicEnabled,
              onCheckedChange = { handleToolToggle(it) { v -> viewModel.setProBackgroundMusic(v) } },
              icon = { tint -> com.example.ui.components.MusicNoteOutlineIcon(tint = tint, size = 20.dp) },
              tag = "pro_background_music_switch"
            )
          }
        }
      }
    }
  }
}

