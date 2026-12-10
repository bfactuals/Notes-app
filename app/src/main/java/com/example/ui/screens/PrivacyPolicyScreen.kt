package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.RemoteConfigValidator
import com.example.data.SocialLinksConfig
import com.example.ui.components.VeilIcons
import com.example.ui.components.openSafeExternalUrl
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.VeilViewModel

@Composable
fun PrivacyPolicyScreen(
  viewModel: VeilViewModel,
  onBack: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val remoteConfig by viewModel.remoteConfig.collectAsState()

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 12.dp else 56.dp

  Scaffold(containerColor = colors.bg) { innerPadding ->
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
            .testTag("privacy_policy_back_button")
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
        }
        Text(
          text = "Privacy Policy",
          style = VeilTextStyles.editorTitle,
          color = colors.text,
          modifier = Modifier.weight(1f)
        )
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(16.dp))
              .background(colors.accentSoft)
              .border(1.dp, colors.accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
              .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            VeilIcons.ShieldCheckOutline(tint = colors.accent, size = 22.dp)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Your Notes Stay 100% On Your Device",
                style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp),
                color = colors.text
              )
              Text(
                text = "Veil Notes operates offline-first with zero user accounts, zero ads, and zero behavioral tracking.",
                style = VeilTextStyles.meta.copy(fontSize = 12.5.sp, lineHeight = 17.sp),
                color = colors.muted
              )
            }
          }
        }

        item {
          PolicySectionCard(
            title = "1. Local-Only Data Storage",
            body = "All notes, checklists, sketches, images, Stealth Vault entries, preferences, and encrypted backup files (.veilbackup) are stored exclusively on your device's internal storage. Veil does not operate cloud servers and never uploads, reads, or syncs your notes."
          )
        }

        item {
          PolicySectionCard(
            title = "2. Zero Accounts, Ads & Analytics",
            body = "Veil requires no registration, email, or login. We integrate zero third-party advertising SDKs, zero analytics trackers, zero crash-telemetry harvesters, and never sell or share any personal information."
          )
        }

        item {
          PolicySectionCard(
            title = "3. Android Permissions Breakdown",
            body = buildString {
              append("• Internet (INTERNET): Used strictly for optional read-only fetches of app configuration (config.json) and release version info (version.json) from GitHub, loading optional creator QR/avatar images, and opening external URLs you tap. Your note content never touches the network.\n\n")
              append("• Notifications (POST_NOTIFICATIONS): Requested only when you schedule a note reminder, Watch Later link alert, or pin a note to the notification shade.\n\n")
              append("• Vibration (VIBRATE): Powers subtle tactile haptic feedback (configurable in Settings).\n\n")
              append("• Biometric (USE_BIOMETRIC): Optional local lock for sensitive notes using Android's system BiometricPrompt. Biometric data stays inside your device hardware.\n\n")
              append("• Camera & Microphone (Optional): Requested at runtime only if you explicitly take a photo or use voice dictation inside a note. Image picking uses Android's zero-permission Photo Picker.\n\n")
              append("• Install Packages (REQUEST_INSTALL_PACKAGES): Used only if you manually choose to install a verified SHA-256 GitHub release APK update.")
            }
          )
        }

        item {
          PolicySectionCard(
            title = "4. Children's Privacy",
            body = "Because Veil collects zero personal data, accounts, or analytics from any user, it does not knowingly collect personal information from children under 13 (or the minimum age in your jurisdiction)."
          )
        }

        item {
          val githubRepo = remoteConfig.socialLinks.githubRepo
            .takeIf { RemoteConfigValidator.isValidHttpsUrl(it) }
            ?: SocialLinksConfig.DEFAULT_GITHUB_REPO
          val supportEmail = remoteConfig.contact.supportEmail
          PolicySectionCard(
            title = "5. Creator & Contact Information",
            body = buildString {
              append("Veil Notes is created and maintained independently by @bfactuals.\n\n")
              append("GitHub: $githubRepo")
              if (supportEmail.isNotEmpty()) {
                append("\nSupport Email: $supportEmail")
              }
            }
          )
        }

        val remotePolicyUrl = remoteConfig.legal.privacyPolicyUrl
        if (RemoteConfigValidator.isValidHttpsUrl(remotePolicyUrl)) {
          item {
            Spacer(modifier = Modifier.height(2.dp))
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.surface)
                .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(16.dp))
                .tactilePress(scaleDown = 0.97f, hapticOnClick = true, role = Role.Button) {
                  openSafeExternalUrl(context, remotePolicyUrl)
                }
                .padding(vertical = 13.dp, horizontal = 16.dp)
                .testTag("open_web_privacy_policy_button"),
              contentAlignment = Alignment.Center
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
              ) {
                Text(
                  text = "View Web Privacy Policy",
                  style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                  color = colors.accent
                )
                VeilIcons.ExternalLinkOutline(tint = colors.accent, size = 15.dp)
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun PolicySectionCard(
  title: String,
  body: String
) {
  val colors = VeilThemeTokens.colors
  val cardShape = RoundedCornerShape(18.dp)
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .shadow(1.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(cardShape)
      .background(colors.surface)
      .padding(horizontal = 16.dp, vertical = 14.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    Text(
      text = title,
      style = VeilTextStyles.cardTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
      color = colors.text
    )
    Text(
      text = body,
      style = VeilTextStyles.cardBody.copy(fontSize = 13.5.sp, lineHeight = 20.sp),
      color = colors.muted
    )
  }
}
