package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.RemoteConfigValidator
import com.example.data.RemoteVersionInfo
import com.example.data.UpdateDownloadState
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun AppUpdateDialog(
  versionInfo: RemoteVersionInfo,
  isMandatory: Boolean,
  downloadState: UpdateDownloadState,
  installNotice: String?,
  onStartDownload: () -> Unit,
  onInstallNow: () -> Unit,
  onOpenExternalUrl: (String) -> Unit = {},
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val isBusy = downloadState is UpdateDownloadState.Downloading || downloadState is UpdateDownloadState.Verifying

  LaunchedEffect(downloadState) {
    if (downloadState is UpdateDownloadState.ReadyToInstall) {
      onInstallNow()
    }
  }

  Dialog(
    onDismissRequest = {
      if (!isMandatory && !isBusy) {
        onDismiss()
      }
    },
    properties = DialogProperties(
      dismissOnBackPress = !isMandatory && !isBusy,
      dismissOnClickOutside = !isMandatory && !isBusy
    )
  ) {
    val shape = RoundedCornerShape(24.dp)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .shadow(16.dp, shape, ambientColor = colors.shadow, spotColor = colors.shadow)
        .clip(shape)
        .background(colors.surface)
        .border(1.dp, colors.accent.copy(alpha = 0.25f), shape)
        .padding(22.dp)
        .testTag("app_update_dialog"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.accentContainer),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.DownloadOutline(tint = colors.onAccentContainer, size = 22.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = versionInfo.title.ifBlank { "Update Available" },
            style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold),
            color = colors.text
          )
          Spacer(modifier = Modifier.height(2.dp))
          val versionLabel = buildString {
            append("v${BuildConfig.VERSION_NAME}")
            if (versionInfo.latestVersion.isNotBlank()) {
              append("  →  v${versionInfo.latestVersion}")
            }
          }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(
              text = versionLabel,
              style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
              color = colors.accent
            )
            if (isMandatory) {
              Box(
                modifier = Modifier
                  .clip(RoundedCornerShape(6.dp))
                  .background(colors.accentContainer)
                  .padding(horizontal = 6.dp, vertical = 2.dp)
              ) {
                Text(
                  text = "REQUIRED",
                  style = VeilTextStyles.labelChip.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                  color = colors.onAccentContainer
                )
              }
            }
          }
        }
      }

      if (versionInfo.updateMessage.isNotBlank()) {
        Text(
          text = versionInfo.updateMessage,
          style = VeilTextStyles.cardBody,
          color = colors.text
        )
      }

      if (versionInfo.whatsNew.isNotEmpty()) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 180.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg.copy(alpha = 0.8f))
            .verticalScroll(rememberScrollState())
            .padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = "WHAT'S NEW",
            style = VeilTextStyles.sectionLabel,
            color = colors.muted
          )
          versionInfo.whatsNew.forEach { bullet ->
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top
            ) {
              Text("•", style = VeilTextStyles.cardBody, color = colors.accent)
              Text(
                text = bullet,
                style = VeilTextStyles.meta.copy(fontSize = 13.sp, lineHeight = 18.sp),
                color = colors.text,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }
      }

      when (downloadState) {
        is UpdateDownloadState.Downloading -> {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (downloadState.progress >= 0f) {
              LinearProgressIndicator(
                progress = { downloadState.progress },
                color = colors.accent,
                trackColor = colors.accentSoft,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(4.dp))
              )
            } else {
              LinearProgressIndicator(
                color = colors.accent,
                trackColor = colors.accentSoft,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(4.dp))
              )
            }
            val progressText = if (downloadState.totalBytes > 0L) {
              val pct = (downloadState.progress * 100f).toInt().coerceIn(0, 100)
              val dlMb = downloadState.downloadedBytes / (1024f * 1024f)
              val totMb = downloadState.totalBytes / (1024f * 1024f)
              String.format("Downloading update… %d%% (%.1f / %.1f MB)", pct, dlMb, totMb)
            } else {
              val dlMb = downloadState.downloadedBytes / (1024f * 1024f)
              String.format("Downloading update… %.1f MB", dlMb)
            }
            Text(
              text = progressText,
              style = VeilTextStyles.meta,
              color = colors.muted
            )
          }
        }
        is UpdateDownloadState.Verifying -> {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            CircularProgressIndicator(
              color = colors.accent,
              strokeWidth = 2.dp,
              modifier = Modifier.size(18.dp)
            )
            Text(
              text = "Verifying SHA-256 integrity…",
              style = VeilTextStyles.meta,
              color = colors.text
            )
          }
        }
        is UpdateDownloadState.ReadyToInstall -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(colors.accentSoft.copy(alpha = 0.65f))
              .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            VeilIcons.ShieldCheckOutline(tint = colors.accent, size = 18.dp)
            Text(
              text = installNotice ?: "Verified and ready to install.",
              style = VeilTextStyles.meta.copy(fontSize = 12.5.sp),
              color = colors.text,
              modifier = Modifier.weight(1f)
            )
          }
        }
        is UpdateDownloadState.Error -> {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = downloadState.message,
              style = VeilTextStyles.meta.copy(fontSize = 12.5.sp),
              color = MaterialTheme.colorScheme.error
            )
            val fallbackUrl = versionInfo.resolvedFallbackUrl()
            if (fallbackUrl.isNotEmpty()) {
              Row(
                modifier = Modifier
                  .clip(RoundedCornerShape(12.dp))
                  .background(colors.accentContainer)
                  .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                    onOpenExternalUrl(fallbackUrl)
                  }
                  .padding(horizontal = 12.dp, vertical = 8.dp)
                  .testTag("update_fallback_browser_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                VeilIcons.ExternalLinkOutline(tint = colors.onAccentContainer, size = 15.dp)
                Text(
                  text = "Download in Browser",
                  style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.onAccentContainer
                )
              }
            }
          }
        }
        UpdateDownloadState.Idle -> Unit
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
        verticalAlignment = Alignment.CenterVertically
      ) {
        if (!isMandatory && !isBusy) {
          TextButton(
            onClick = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onDismiss()
            },
            modifier = Modifier.testTag("update_later_button")
          ) {
            Text(
              text = "Later",
              style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp),
              color = colors.muted
            )
          }
        }

        val primaryLabel = when (downloadState) {
          is UpdateDownloadState.Downloading -> "Downloading…"
          is UpdateDownloadState.Verifying -> "Verifying…"
          is UpdateDownloadState.ReadyToInstall -> "Install Now"
          is UpdateDownloadState.Error -> "Retry Update"
          UpdateDownloadState.Idle -> "Update Now"
        }

        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (isBusy) colors.accent.copy(alpha = 0.5f) else colors.accent)
            .then(
              if (!isBusy) {
                Modifier.tactilePress(
                  scaleDown = 0.95f,
                  hapticOnClick = true,
                  role = Role.Button
                ) {
                  when {
                    BuildConfig.IS_PLAY_STORE -> {
                      val storeTarget = versionInfo.playStoreUrl
                        .takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
                        ?: versionInfo.resolvedFallbackUrl()
                      if (storeTarget.isNotEmpty()) {
                        onOpenExternalUrl(storeTarget)
                      }
                    }
                    downloadState is UpdateDownloadState.ReadyToInstall -> {
                      onInstallNow()
                    }
                    RemoteConfigValidator.isValidHttpsUrl(versionInfo.updateUrl) -> {
                      onStartDownload()
                    }
                    else -> {
                      val fallback = versionInfo.resolvedFallbackUrl()
                      if (fallback.isNotEmpty()) onOpenExternalUrl(fallback)
                    }
                  }
                }
              } else {
                Modifier
              }
            )
            .padding(horizontal = 20.dp, vertical = 11.dp)
            .testTag("update_now_button")
        ) {
          Text(
            text = primaryLabel,
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent
          )
        }
      }
    }
  }
}

@Composable
fun MaintenanceOverlayScreen(
  message: String,
  isRefreshing: Boolean,
  onRefresh: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(colors.bg)
      .statusBarsPadding()
      .navigationBarsPadding()
      .padding(28.dp)
      .testTag("maintenance_overlay"),
    contentAlignment = Alignment.Center
  ) {
    val cardShape = RoundedCornerShape(24.dp)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 420.dp)
        .shadow(6.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
        .clip(cardShape)
        .background(colors.surface)
        .padding(26.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      Box(
        modifier = Modifier
          .size(56.dp)
          .clip(RoundedCornerShape(18.dp))
          .background(colors.accentContainer),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.SettingsGear(tint = colors.onAccentContainer, size = 28.dp)
      }

      Text(
        text = "Scheduled Maintenance",
        style = VeilTextStyles.editorTitle.copy(fontSize = 20.sp),
        color = colors.text,
        textAlign = TextAlign.Center
      )

      Text(
        text = message,
        style = VeilTextStyles.cardBody,
        color = colors.muted,
        textAlign = TextAlign.Center
      )

      Spacer(modifier = Modifier.height(4.dp))

      Box(
        modifier = Modifier
          .clip(RoundedCornerShape(22.dp))
          .background(colors.accent)
          .tactilePress(
            scaleDown = 0.95f,
            hapticOnClick = true,
            role = Role.Button,
            onClick = { if (!isRefreshing) onRefresh() }
          )
          .padding(horizontal = 24.dp, vertical = 12.dp)
          .testTag("maintenance_refresh_button")
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          if (isRefreshing) {
            CircularProgressIndicator(
              color = colors.onAccent,
              strokeWidth = 2.dp,
              modifier = Modifier.size(16.dp)
            )
          } else {
            VeilIcons.RefreshOutline(tint = colors.onAccent, size = 17.dp)
          }
          Text(
            text = if (isRefreshing) "Checking…" else "Check Again",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp),
            color = colors.onAccent
          )
        }
      }
    }
  }
}
