package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.VeilPreferences
import com.example.ui.components.CreatorOptionsSheet
import com.example.ui.components.PromoCodeUnlockDialog
import com.example.ui.components.SecretDoorDialog
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilAccentOption
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
  viewModel: VeilViewModel,
  onBack: () -> Unit,
  onOpenGeneral: () -> Unit = {},
  onOpenProFeatures: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val snackbarHostState = remember { SnackbarHostState() }

  val themeMode by viewModel.themeMode.collectAsState()
  val accentColor by viewModel.accentColor.collectAsState()
  val isIndigoSolid by viewModel.isIndigoSolid.collectAsState()
  val isGridView by viewModel.isGridView.collectAsState()
  val defaultColor by viewModel.defaultNoteColor.collectAsState()
  val secretPasswordHash by viewModel.secretPasswordHash.collectAsState()
  val proGiftClaimed by viewModel.proGiftClaimed.collectAsState()
  val remoteConfig by viewModel.remoteConfig.collectAsState()
  val fontSize by viewModel.fontSize.collectAsState()
  val fontStyle by viewModel.fontStyle.collectAsState()
  val hasExistingPassword = secretPasswordHash.isNotEmpty()
  val scope = rememberCoroutineScope()

  var showSecretDoorDialog by remember { mutableStateOf(false) }
  var showPromoUnlockDialog by remember { mutableStateOf(false) }
  var showCreatorOptionsSheet by remember { mutableStateOf(false) }
  var showAppearanceSheet by remember { mutableStateOf(false) }
  var showTypographySheet by remember { mutableStateOf(false) }

  // Unified 5-tap detector on Version row -> SecretDoorDialog (Vault PIN + Creator PIN)
  var versionTapCount by remember { mutableIntStateOf(0) }
  var lastVersionTapMs by remember { mutableLongStateOf(0L) }

  if (showPromoUnlockDialog) {
    PromoCodeUnlockDialog(
      onVerifyCode = { entered ->
        val unlocked = viewModel.redeemPromoCode(entered)
        if (unlocked) {
          scope.launch { snackbarHostState.showSnackbar("Pro Unlocked · Early Supporter") }
          onOpenProFeatures()
        }
        unlocked
      },
      onSyncRemote = { viewModel.refreshRemoteData(force = true) },
      onDismiss = { showPromoUnlockDialog = false }
    )
  }

  if (showSecretDoorDialog) {
    SecretDoorDialog(
      hasVaultPassword = hasExistingPassword,
      onVerifyVaultPassword = { candidate -> viewModel.verifyCurrentPassword(candidate) },
      onSaveVaultPassword = { newPwd ->
        viewModel.setSecretPassword(newPwd)
        showSecretDoorDialog = false
        scope.launch {
          snackbarHostState.showSnackbar(
            if (hasExistingPassword) "Vault PIN updated." else "Vault PIN saved."
          )
        }
      },
      onVaultUnlocked = {
        showSecretDoorDialog = false
        viewModel.unlockHiddenVaultDirectly()
        onBack()
      },
      onCreatorUnlocked = {
        showSecretDoorDialog = false
        showCreatorOptionsSheet = true
      },
      onDismiss = { showSecretDoorDialog = false }
    )
  }

  if (showCreatorOptionsSheet) {
    CreatorOptionsSheet(
      onPreviewCelebration = { viewModel.triggerProCelebrationPreview() },
      onSyncGistNow = { viewModel.refreshRemoteData(force = true) },
      onRestoreFadedScratches = {
        viewModel.restoreCreatorFadedScratches { count ->
          scope.launch {
            snackbarHostState.showSnackbar(
              if (count > 0) "Restored $count scratch card(s) under foil."
              else "No faded scratch cards to restore."
            )
          }
        }
      },
      onMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
      onDismiss = { showCreatorOptionsSheet = false }
    )
  }

  if (showAppearanceSheet) {
    SettingsAppearanceSheet(
      themeMode = themeMode,
      accentColor = accentColor,
      isIndigoSolid = isIndigoSolid,
      defaultColor = defaultColor,
      isGridView = isGridView,
      onSetThemeMode = { viewModel.setThemeMode(it) },
      onSetAccentColor = { viewModel.setAccentColor(it) },
      onSetIndigoSolid = { viewModel.setIndigoSolid(it) },
      onSetDefaultColor = { viewModel.setDefaultNoteColor(it) },
      onSetGridView = { viewModel.setGridView(it) },
      onDismiss = { showAppearanceSheet = false }
    )
  }

  if (showTypographySheet) {
    SettingsTypographySheet(
      fontSize = fontSize,
      fontStyle = fontStyle,
      onSetFontSize = { viewModel.setFontSize(it) },
      onSetFontStyle = { viewModel.setFontStyle(it) },
      onDismiss = { showTypographySheet = false }
    )
  }

  val themeLabel = when (themeMode) {
    "light" -> "Light"
    "dark" -> "Dark"
    "oled" -> "OLED Black"
    else -> "System"
  }
  val accentOption = VeilAccentOption.fromKey(accentColor)
  val accentLabel = if (accentOption == VeilAccentOption.INDIGO && isIndigoSolid) {
    "Indigo Solid"
  } else {
    accentOption.label
  }
  val layoutLabel = if (isGridView) "2-Column Grid" else "List View"
  val appearanceSummary = "$themeLabel · $accentLabel · $layoutLabel"

  val fontSizeLabel = when (VeilPreferences.normalizeFontSize(fontSize)) {
    VeilPreferences.FONT_SIZE_SMALL -> "Small"
    VeilPreferences.FONT_SIZE_LARGE -> "Large"
    else -> "Medium"
  }
  val fontStyleLabel = when (VeilPreferences.normalizeFontStyle(fontStyle)) {
    VeilPreferences.FONT_STYLE_SERIF -> "Serif"
    VeilPreferences.FONT_STYLE_MONO -> "Mono"
    else -> "Sans"
  }
  val typographySummary = "$fontSizeLabel • $fontStyleLabel"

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
            .testTag("settings_back_button")
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
        }
        Text(
          text = "Settings",
          style = VeilThemeTokens.editorTitleStyle,
          color = colors.text
        )
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          SettingsProFeaturesCard(
            proGiftClaimed = proGiftClaimed,
            onClick = {
              if (!proGiftClaimed) {
                showPromoUnlockDialog = true
              } else {
                onOpenProFeatures()
              }
            }
          )
        }

        item {
          Text(
            text = "DISPLAY",
            style = VeilThemeTokens.sectionLabelStyle,
            color = colors.muted,
            modifier = Modifier.padding(top = 6.dp, start = 4.dp)
          )
        }

        item {
          SettingsCardGroup {
            SettingsRow(
              title = "Appearance",
              subtitle = appearanceSummary,
              icon = { VeilIcons.PaletteOutline(tint = colors.text, size = 22.dp) },
              trailing = { VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp) },
              onClick = { showAppearanceSheet = true },
              tag = "appearance_setting_item"
            )
            HorizontalDivider(
              modifier = Modifier.padding(start = 52.dp, end = 14.dp),
              color = colors.accentSoft,
              thickness = 1.dp
            )
            SettingsRow(
              title = "Typography",
              subtitle = typographySummary,
              icon = { VeilIcons.TypeOutline(tint = colors.text, size = 21.dp) },
              trailing = { VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp) },
              onClick = { showTypographySheet = true },
              tag = "typography_setting_item"
            )
            HorizontalDivider(
              modifier = Modifier.padding(start = 52.dp, end = 14.dp),
              color = colors.accentSoft,
              thickness = 1.dp
            )
            SettingsRow(
              title = "General",
              subtitle = "Note pills, filter tabs, swipe & home shortcuts",
              icon = { VeilIcons.SettingsGear(tint = colors.text, size = 21.dp) },
              trailing = { VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp) },
              onClick = onOpenGeneral,
              tag = "general_setting_item"
            )
          }
        }

        if (remoteConfig.remoteControls.driveBackupEnabled) {
          item {
            Text(
              text = "ENCRYPTED BACKUP & RESTORE",
              style = VeilThemeTokens.sectionLabelStyle,
              color = colors.muted,
              modifier = Modifier.padding(top = 6.dp, start = 4.dp)
            )
          }

          item {
            SettingsBackupSection(
              viewModel = viewModel,
              hasExistingPassword = hasExistingPassword,
              snackbarHostState = snackbarHostState
            )
          }
        }

        // Version row: 5 rapid taps -> Unified Secret Door (Vault PIN & Creator PIN)
        item {
          Spacer(modifier = Modifier.height(2.dp))
          val brandAppName = remoteConfig.appBranding.appName.ifBlank { "Veil Notes" }
          SettingsCardGroup {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null
                ) {
                  val now = System.currentTimeMillis()
                  if (now - lastVersionTapMs > 1200L) {
                    versionTapCount = 1
                  } else {
                    versionTapCount += 1
                  }
                  lastVersionTapMs = now
                  if (versionTapCount >= 5) {
                    versionTapCount = 0
                    showSecretDoorDialog = true
                  }
                }
                .padding(horizontal = 14.dp, vertical = 14.dp)
                .testTag("about_version_item"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
              VeilIcons.InfoOutline(tint = colors.text, size = 22.dp)
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Version v${BuildConfig.VERSION_NAME}",
                  style = VeilThemeTokens.cardTitleStyle.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Medium),
                  color = colors.text
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                  "$brandAppName · Offline-first",
                  style = VeilThemeTokens.metaStyle.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.Normal),
                  color = colors.muted
                )
              }
            }
          }
        }
      }
    }
  }
}
