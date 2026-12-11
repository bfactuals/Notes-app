package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.example.BuildConfig
import com.example.data.NoteImageHelper
import com.example.data.RemoteConfigValidator
import com.example.ui.components.VeilIcons
import com.example.ui.components.openSafeExternalUrl
import com.example.ui.components.openSafeSupportEmail
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AboutSupportScreen(
  viewModel: VeilViewModel,
  onBack: () -> Unit,
  onOpenHelpFaq: () -> Unit = {},
  onOpenPrivacyPolicy: () -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()
  val snackbarHostState = remember { SnackbarHostState() }

  val remoteConfig by viewModel.remoteConfig.collectAsState()
  val isRefreshing by viewModel.isRefreshingConfig.collectAsState()
  val availableUpdate by viewModel.availableUpdate.collectAsState()
  val remoteVersionInfo by viewModel.remoteVersionInfo.collectAsState()
  val qrReachableMap by viewModel.qrReachableMap.collectAsState()
  val customAboutLogoPath by viewModel.customAboutLogoPath.collectAsState()

  var showChangelogDialog by remember { mutableStateOf(false) }

  val pickLogoLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val savedPath = withContext(Dispatchers.IO) {
          NoteImageHelper.copyUriToInternalStorage(context, uri, isHd = false)
        }
        if (!savedPath.isNullOrBlank()) {
          viewModel.setCustomAboutLogoPath(savedPath)
          snackbarHostState.showSnackbar("Logo updated")
        }
      }
    }
  }

  val qrUrl = remoteConfig.support.qrImageUrl
  LaunchedEffect(qrUrl, remoteConfig.support.enabled, remoteConfig.support.upiEnabled) {
    if (remoteConfig.support.enabled && remoteConfig.support.upiEnabled && qrUrl.isNotEmpty()) {
      viewModel.checkQrReachability(qrUrl)
    }
  }

  val spinTransition = rememberInfiniteTransition(label = "refresh_spin")
  val spinAngle by spinTransition.animateFloat(
    initialValue = 0f,
    targetValue = 360f,
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 850, easing = LinearEasing),
      repeatMode = RepeatMode.Restart
    ),
    label = "refresh_rotation"
  )

  fun openUrlOrNotify(url: String) {
    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    if (!openSafeExternalUrl(context, url)) {
      scope.launch { snackbarHostState.showSnackbar("Could not open link.") }
    }
  }

  if (showChangelogDialog) {
    val changelogItems = remember(remoteConfig.about.changelog, remoteVersionInfo?.whatsNew) {
      (remoteVersionInfo?.whatsNew.orEmpty() + remoteConfig.about.changelog).distinct()
    }
    AlertDialog(
      onDismissRequest = { showChangelogDialog = false },
      containerColor = colors.surface,
      titleContentColor = colors.text,
      textContentColor = colors.text,
      shape = RoundedCornerShape(24.dp),
      title = {
        Column {
          Text("What's New", style = VeilTextStyles.cardTitle.copy(fontSize = 18.sp))
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = "Installed version v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            style = VeilTextStyles.meta,
            color = colors.muted
          )
        }
      },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          changelogItems.forEach { item ->
            Row(
              horizontalArrangement = Arrangement.spacedBy(8.dp),
              verticalAlignment = Alignment.Top
            ) {
              Text("•", style = VeilTextStyles.cardBody, color = colors.accent)
              Text(
                text = item,
                style = VeilTextStyles.cardBody.copy(fontSize = 14.sp),
                color = colors.text,
                modifier = Modifier.weight(1f)
              )
            }
          }
        }
      },
      confirmButton = {
        TextButton(onClick = { showChangelogDialog = false }) {
          Text("Close", style = VeilTextStyles.cardTitle, color = colors.accent)
        }
      }
    )
  }

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 12.dp else 56.dp

  Scaffold(
    containerColor = colors.bg,
    snackbarHost = { SnackbarHost(snackbarHostState) }
  ) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = innerPadding.calculateBottomPadding())
        .background(colors.bg)
    ) {
      // Top Bar with manual Refresh button
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(start = 12.dp, end = 12.dp, top = effectiveTopPadding, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = "Navigate back" }
            .testTag("about_support_back_button")
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
        }
        Text(
          text = "About & Support",
          style = VeilTextStyles.editorTitle,
          color = colors.text,
          modifier = Modifier.weight(1f)
        )
        IconButton(
          onClick = {
            if (!isRefreshing) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              viewModel.refreshRemoteData(force = true) { updated ->
                scope.launch {
                  snackbarHostState.showSnackbar(
                    if (updated) "Updated from server." else "Offline — showing cached info."
                  )
                }
              }
            }
          },
          modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = "Refresh remote configuration" }
            .testTag("about_support_refresh_button")
        ) {
          VeilIcons.RefreshOutline(
            tint = if (isRefreshing) colors.accent else colors.text,
            size = 21.dp,
            modifier = Modifier.rotate(if (isRefreshing) spinAngle else 0f)
          )
        }
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
      ) {
        // 1. CREATOR & APP CARD
        item {
          AboutSupportCreatorCard(
            remoteConfig = remoteConfig,
            availableUpdate = availableUpdate,
            context = context,
            customLogoPath = customAboutLogoPath,
            onPickCustomLogo = {
              pickLogoLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
              )
            },
            onShowChangelog = { showChangelogDialog = true },
            onReopenUpdate = { viewModel.reopenUpdateDialog() },
            onOpenUrl = { openUrlOrNotify(it) }
          )
        }

        // 3. CONNECT & ACTIONS
        item {
          Text(
            text = "CONNECT & ACTIONS",
            style = VeilTextStyles.sectionLabel,
            color = colors.muted,
            modifier = Modifier.padding(top = 4.dp)
          )
        }

        item {
          AboutSupportConnectCard(
            remoteConfig = remoteConfig,
            context = context,
            haptic = haptic,
            scope = scope,
            snackbarHostState = snackbarHostState,
            onOpenUrl = { openUrlOrNotify(it) }
          )
        }

        // 4. HELP & PRIVACY
        item {
          Text(
            text = "HELP & PRIVACY",
            style = VeilTextStyles.sectionLabel,
            color = colors.muted,
            modifier = Modifier.padding(top = 6.dp)
          )
        }

        item {
          val groupShape = RoundedCornerShape(16.dp)
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .shadow(2.dp, groupShape, ambientColor = colors.shadow, spotColor = colors.shadow)
              .clip(groupShape)
              .background(colors.surface)
          ) {
            AboutActionRow(
              title = "Help & FAQ",
              subtitle = "Stealth Vault, 5-tap trigger, backups & tips",
              icon = { VeilIcons.InfoOutline(tint = colors.accent, size = 21.dp) },
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenHelpFaq()
              },
              tag = "about_help_faq_row"
            )
            HorizontalDivider(color = colors.accentSoft, thickness = 1.dp)
            AboutActionRow(
              title = "Privacy Policy",
              subtitle = "100% offline storage & permissions breakdown",
              icon = { VeilIcons.ShieldCheckOutline(tint = colors.accent, size = 21.dp) },
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onOpenPrivacyPolicy()
              },
              tag = "about_privacy_policy_row"
            )
          }
        }

        // 5. SUPPORT ME SECTION (shown ONLY when support.enabled == true && has valid methods)
        val support = remoteConfig.support
        if (support.enabled && support.hasAnyActionableMethod) {
          item {
            Text(
              text = "SUPPORT THE CREATOR",
              style = VeilTextStyles.sectionLabel,
              color = colors.muted,
              modifier = Modifier.padding(top = 6.dp)
            )
          }

          item {
            AboutSupportCreatorDonationCard(
              remoteConfig = remoteConfig,
              qrReachableMap = qrReachableMap,
              context = context,
              haptic = haptic,
              scope = scope,
              snackbarHostState = snackbarHostState,
              onOpenUrl = { openUrlOrNotify(it) }
            )
          }
        }

        // 5. LEGAL LINKS (only render valid configured URLs)
        val hasPrivacy = remoteConfig.legal.privacyPolicyUrl.isNotEmpty()
        val hasTerms = remoteConfig.legal.termsUrl.isNotEmpty()
        if (hasPrivacy || hasTerms) {
          item {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
              horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally),
              verticalAlignment = Alignment.CenterVertically
            ) {
              if (hasPrivacy) {
                Text(
                  text = "Privacy Policy",
                  style = VeilTextStyles.meta.copy(fontWeight = FontWeight.Medium),
                  color = colors.muted,
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { openUrlOrNotify(remoteConfig.legal.privacyPolicyUrl) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("legal_privacy_policy_link")
                )
              }
              if (hasTerms) {
                Text(
                  text = "Terms of Service",
                  style = VeilTextStyles.meta.copy(fontWeight = FontWeight.Medium),
                  color = colors.muted,
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(role = Role.Button) { openUrlOrNotify(remoteConfig.legal.termsUrl) }
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("legal_terms_link")
                )
              }
            }
          }
        }
      }
    }
  }
}
