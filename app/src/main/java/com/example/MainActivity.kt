package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.lifecycle.lifecycleScope
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteReminderScheduler
import com.example.data.isEffectiveLinkCard
import com.example.share.VeilPackageCodec
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.ConfettiCelebrationOverlay
import com.example.ui.components.MaintenanceOverlayScreen
import com.example.ui.components.NoteBiometricHelper
import com.example.ui.components.ProGiftModalDialog
import com.example.ui.components.ThemeRevealContainer
import com.example.ui.components.openSafeExternalUrl
import com.example.ui.PcWorkspaceScreen
import com.example.ui.screens.*
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilTheme
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : FragmentActivity() {
  companion object {
    const val ACTION_OPEN_STAGED_VEIL = "com.example.action.OPEN_STAGED_VEIL"
    const val EXTRA_STAGED_VEIL_PATH = "extra_staged_veil_path"
  }

  private val viewModel: VeilViewModel by viewModels()
  private val pendingNotificationNoteId = MutableStateFlow<Long?>(null)
  private var lastHandledVeilKey: Pair<String, Long>? = null

  override fun onResume() {
    super.onResume()
    viewModel.onAppForegrounded()
  }

  override fun onPause() {
    super.onPause()
    // Leaving the app automatically conceals any unlocked hidden notes (stealth panic behavior)
    viewModel.panicHide()
  }

  override fun onDestroy() {
    if (isFinishing) {
      viewModel.stopPcWorkspace()
    }
    super.onDestroy()
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    extractNotificationNoteId(intent)
    extractVeilImportIntent(intent)
  }

  private fun extractNotificationNoteId(intent: Intent?) {
    val noteId = intent?.getLongExtra(NoteReminderScheduler.EXTRA_NOTE_ID, 0L) ?: 0L
    if (noteId > 0L) {
      pendingNotificationNoteId.value = noteId
      intent?.removeExtra(NoteReminderScheduler.EXTRA_NOTE_ID)
    }
  }

  private fun extractVeilImportIntent(intent: Intent?) {
    if (intent == null) return
    val now = System.currentTimeMillis()
    if (intent.action == ACTION_OPEN_STAGED_VEIL) {
      val path = intent.getStringExtra(EXTRA_STAGED_VEIL_PATH)?.takeIf { it.isNotBlank() } ?: return
      intent.removeExtra(EXTRA_STAGED_VEIL_PATH)
      val file = File(path)
      if (file.exists() && file.isFile) {
        viewModel.enqueueIncomingVeilFile(file)
      }
      return
    }
    if (intent.action == Intent.ACTION_VIEW) {
      val uri = intent.data ?: return
      val uriStr = uri.toString()
      val prev = lastHandledVeilKey
      intent.data = null
      if (prev != null && prev.first == uriStr && (now - prev.second) < 1500L) {
        return
      }
      lastHandledVeilKey = uriStr to now
      lifecycleScope.launch {
        val staged = withContext(Dispatchers.IO) {
          VeilPackageCodec.stageValidatedVeilUriToCache(applicationContext, uri)
        }
        staged.onSuccess { cachedFile ->
          viewModel.enqueueIncomingVeilFile(cachedFile)
        }.onFailure {
          Toast.makeText(
            this@MainActivity,
            VeilPackageCodec.INVALID_VEIL_FILE_MESSAGE,
            Toast.LENGTH_SHORT
          ).show()
        }
      }
    }
  }

  private fun enableAdaptiveHighRefreshRate() {
    val currentDisplay: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
      display ?: @Suppress("DEPRECATION") windowManager.defaultDisplay
    } else {
      @Suppress("DEPRECATION")
      windowManager.defaultDisplay
    }
    val activeMode = currentDisplay?.mode ?: return
    val bestMode = currentDisplay.supportedModes
      .filter { it.physicalWidth == activeMode.physicalWidth && it.physicalHeight == activeMode.physicalHeight }
      .maxByOrNull { it.refreshRate }
      ?: currentDisplay.supportedModes.maxByOrNull { it.refreshRate }
    if (bestMode != null) {
      window.attributes = window.attributes.apply {
        if (bestMode.modeId != activeMode.modeId) {
          preferredDisplayModeId = bestMode.modeId
        }
        preferredRefreshRate = bestMode.refreshRate
      }
    }
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    enableAdaptiveHighRefreshRate()
    extractNotificationNoteId(intent)
    extractVeilImportIntent(intent)

    setContent {
      val themeMode by viewModel.themeMode.collectAsState()
      val accentColor by viewModel.accentColor.collectAsState()
      val isIndigoSolid by viewModel.isIndigoSolid.collectAsState()
      val hapticFeedbackEnabled by viewModel.hapticFeedbackEnabled.collectAsState()
      val fontSize by viewModel.fontSize.collectAsState()
      val fontStyle by viewModel.fontStyle.collectAsState()
      val firstInstallTimeMs by viewModel.firstInstallTimeMs.collectAsState()
      val proGiftResolved by viewModel.proGiftResolved.collectAsState()
      val proCelebrationEvent by viewModel.proCelebrationEvent.collectAsState()
      val openNoteFromNotification by pendingNotificationNoteId.collectAsState()
      val remoteConfig by viewModel.remoteConfig.collectAsState()
      val isRefreshingConfig by viewModel.isRefreshingConfig.collectAsState()
      val availableUpdate by viewModel.availableUpdate.collectAsState()
      val isMandatoryUpdate by viewModel.isMandatoryUpdate.collectAsState()
      val isOptionalUpdateDismissed by viewModel.isOptionalUpdateDismissed.collectAsState()
      val updateDownloadState by viewModel.updateDownloadState.collectAsState()
      val dismissedTelegramPopupId by viewModel.dismissedTelegramPopupId.collectAsState()
      val telegramPopupRemindAfterMs by viewModel.telegramPopupRemindAfterMs.collectAsState()
      val secretPasswordHash by viewModel.secretPasswordHash.collectAsState()

      val isStealthSessionActive by viewModel.isStealthSessionActive.collectAsState()

      val systemDark = isSystemInDarkTheme()
      val isOled = themeMode == "oled"
      val isDark = when (themeMode) {
        "light" -> false
        "dark", "oled" -> true
        else -> systemDark
      }

      // Sync Android status/nav bar appearance and window background with theme so zero flicker occurs
      val view = LocalView.current
      if (!view.isInEditMode) {
        SideEffect {
          val window = (view.context as? Activity)?.window
          if (window != null) {
            val bgColorInt = when {
              isOled -> 0xFF000000.toInt()
              isDark -> 0xFF0F0F1A.toInt()
              else -> 0xFFF7F7FB.toInt()
            }
            window.decorView.setBackgroundColor(bgColorInt)
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !isDark
            controller.isAppearanceLightNavigationBars = !isDark
          }
        }
        DisposableEffect(isStealthSessionActive) {
          val window = (view.context as? Activity)?.window
          if (window != null) {
            if (isStealthSessionActive) {
              window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            } else {
              window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
          }
          onDispose {}
        }
      }

      var revealTrigger by remember { mutableIntStateOf(0) }
      var revealOrigin by remember { mutableStateOf(Offset.Unspecified) }
      var showProGiftModal by remember { mutableStateOf(false) }

      // 20-second Home Launch Welcome Gift Popup — shown ONLY ONCE ever until claimed or dismissed
      LaunchedEffect(proGiftResolved) {
        if (!proGiftResolved) {
          delay(20_000L)
          if (!viewModel.proGiftResolved.value) {
            showProGiftModal = true
          }
        } else {
          showProGiftModal = false
        }
      }

      VeilTheme(
        darkTheme = isDark,
        oledBlack = isOled,
        accentColor = accentColor,
        isIndigoSolid = isIndigoSolid,
        hapticEnabled = hapticFeedbackEnabled,
        fontSize = fontSize,
        fontStyle = fontStyle
      ) {
        val reduceMotion = VeilThemeTokens.reduceMotion
        val animDuration = if (reduceMotion) 0 else 210
        val fadeDuration = if (reduceMotion) 0 else 190

        Box(modifier = Modifier.fillMaxSize().background(VeilThemeTokens.colors.bg)) {
          ThemeRevealContainer(
            revealTrigger = revealTrigger,
            revealOrigin = revealOrigin,
            isDarkTheme = isDark
          ) {
            // NEVER show a Secret Code popup on launch or restart!
            val navController = rememberNavController()

            val incomingVeilFile by viewModel.pendingIncomingVeilFile.collectAsState()
            var pendingLockedVeilImport by remember { mutableStateOf<NoteEntity?>(null) }

            fun openImportedNoteDirectly(noteId: Long, imported: NoteEntity) {
              viewModel.clearSelection()
              val extras = NoteExtrasCodec.decode(imported.checklistJson)
              val dest = if (imported.isEffectiveLinkCard(extras)) {
                "link_detail/$noteId"
              } else {
                "editor/$noteId?mode=text"
              }
              navController.navigate(dest) {
                launchSingleTop = true
              }
              Toast.makeText(this@MainActivity, "Note imported & opened", Toast.LENGTH_SHORT).show()
            }

            LaunchedEffect(incomingVeilFile) {
              val stagedFile = incomingVeilFile ?: return@LaunchedEffect
              viewModel.consumeIncomingVeilFile()
              val result = withContext(Dispatchers.IO) {
                try {
                  runCatching { VeilPackageCodec.decodeAndValidateFile(this@MainActivity, stagedFile) }
                } finally {
                  runCatching { stagedFile.delete() }
                }
              }
              result.onSuccess { imported ->
                val isLockedImport = imported.isHidden || NoteExtrasCodec.decode(imported.checklistJson).isBiometricLocked
                if (isLockedImport && secretPasswordHash.isEmpty()) {
                  pendingLockedVeilImport = imported
                } else {
                  viewModel.importSharedNote(imported) { noteId ->
                    if (isLockedImport) {
                      NoteBiometricHelper.openNoteWithBiometricGate(
                        context = this@MainActivity,
                        isLocked = true,
                        title = imported.title,
                        onUnlocked = { openImportedNoteDirectly(noteId, imported) },
                        onError = {
                          Toast.makeText(
                            this@MainActivity,
                            "Saved private note into Stealth Vault",
                            Toast.LENGTH_SHORT
                          ).show()
                        }
                      )
                    } else {
                      openImportedNoteDirectly(noteId, imported)
                    }
                  }
                }
              }.onFailure { err ->
                Toast.makeText(
                  this@MainActivity,
                  err.message ?: VeilPackageCodec.INVALID_VEIL_FILE_MESSAGE,
                  Toast.LENGTH_SHORT
                ).show()
              }
            }

            pendingLockedVeilImport?.let { lockedImport ->
              SecretPasswordDialog(
                hasExistingPassword = false,
                onVerifyOldPassword = { false },
                onDismiss = { pendingLockedVeilImport = null },
                onSave = { newPin ->
                  viewModel.setSecretPassword(newPin)
                  pendingLockedVeilImport = null
                  viewModel.importSharedNote(lockedImport) { noteId ->
                    openImportedNoteDirectly(noteId, lockedImport)
                  }
                }
              )
            }

            // Deep-link directly to the note when tapping a native Android Reminder or Pinned notification
            LaunchedEffect(openNoteFromNotification) {
              val targetId = openNoteFromNotification
              if (targetId != null && targetId > 0L) {
                pendingNotificationNoteId.value = null
                viewModel.clearSelection()
                val note = viewModel.getNoteById(targetId)
                val isLocked = note != null &&
                  NoteExtrasCodec.decode(note.checklistJson).isBiometricLocked
                NoteBiometricHelper.openNoteWithBiometricGate(
                  context = this@MainActivity,
                  isLocked = isLocked,
                  title = note?.title.orEmpty(),
                  onUnlocked = {
                    val dest = if (note?.isEffectiveLinkCard() == true) {
                      "link_detail/$targetId"
                    } else {
                      "editor/$targetId?mode=text"
                    }
                    navController.navigate(dest) {
                      launchSingleTop = true
                    }
                  },
                  onError = { }
                )
              }
            }

            NavHost(
              navController = navController,
              startDestination = "home",
              modifier = Modifier
                .fillMaxSize()
                .background(VeilThemeTokens.colors.bg),
              enterTransition = {
                fadeIn(tween(fadeDuration, easing = VeilEasing)) +
                  scaleIn(initialScale = 0.97f, animationSpec = tween(animDuration, easing = VeilEasing))
              },
              exitTransition = {
                fadeOut(tween(fadeDuration, easing = VeilEasing)) +
                  scaleOut(targetScale = 0.985f, animationSpec = tween(animDuration, easing = VeilEasing))
              },
              popEnterTransition = {
                fadeIn(tween(animDuration, easing = VeilEasing)) +
                  scaleIn(initialScale = 0.98f, animationSpec = tween(animDuration, easing = VeilEasing))
              },
              popExitTransition = {
                scaleOut(targetScale = 0.965f, animationSpec = tween(animDuration, easing = VeilEasing)) +
                  fadeOut(tween(fadeDuration, easing = VeilEasing))
              }
            ) {
              composable("home") {
                HomeScreen(
                  viewModel = viewModel,
                  isDarkTheme = isDark,
                  onToggleTheme = { origin ->
                    revealOrigin = origin
                    revealTrigger += 1
                    viewModel.setThemeMode(if (isDark) "light" else "dark")
                  },
                  onNoteClick = { noteId ->
                    viewModel.clearSelection()
                    navController.navigate("editor/$noteId?mode=text")
                  },
                  onLinkClick = { noteId ->
                    viewModel.clearSelection()
                    navController.navigate("link_detail/$noteId")
                  },
                  onCreateNoteWithMode = { mode ->
                    viewModel.clearSelection()
                    navController.navigate("editor/0?mode=$mode")
                  },
                  onOpenSettings = {
                    viewModel.clearSelection()
                    navController.navigate("settings")
                  },
                  onOpenAboutSupport = {
                    viewModel.clearSelection()
                    navController.navigate("about_support")
                  },
                  onOpenArchive = {
                    viewModel.clearSelection()
                    navController.navigate("archive")
                  },
                  onOpenTrash = {
                    viewModel.clearSelection()
                    navController.navigate("trash")
                  },
                  onOpenPcWorkspaceStream = {
                    viewModel.clearSelection()
                    navController.navigate("pc_workspace")
                  }
                )
              }

              composable("pc_workspace") {
                PcWorkspaceScreen(
                  viewModel = viewModel,
                  onBack = { navController.popBackStack() }
                )
              }

              composable(
                route = "link_detail/{noteId}",
                arguments = listOf(navArgument("noteId") { type = NavType.LongType })
              ) { backStackEntry ->
                val noteId = backStackEntry.arguments?.getLong("noteId") ?: 0L
                LinkDetailScreen(
                  viewModel = viewModel,
                  noteId = noteId,
                  onBack = {
                    viewModel.clearSelection()
                    navController.popBackStack()
                  }
                )
              }

              composable(
                route = "editor/{noteId}?mode={mode}",
                arguments = listOf(
                  navArgument("noteId") { type = NavType.LongType },
                  navArgument("mode") {
                    type = NavType.StringType
                    defaultValue = "text"
                  }
                )
              ) { backStackEntry ->
                val noteId = backStackEntry.arguments?.getLong("noteId") ?: 0L
                val mode = backStackEntry.arguments?.getString("mode") ?: "text"
                NoteEditorScreen(
                  viewModel = viewModel,
                  noteId = noteId,
                  initialMode = mode,
                  onBack = {
                    viewModel.clearSelection()
                    navController.popBackStack()
                  }
                )
              }

              composable("settings") {
                SettingsScreen(
                  viewModel = viewModel,
                  onBack = { navController.popBackStack() },
                  onOpenGeneral = { navController.navigate("settings_general") },
                  onOpenProFeatures = { navController.navigate("pro_features") }
                )
              }

              composable("settings_general") {
                GeneralSettingsScreen(
                  viewModel = viewModel,
                  onBack = { navController.popBackStack() }
                )
              }

              composable("about_support") {
                AboutSupportScreen(
                  viewModel = viewModel,
                  onBack = { navController.popBackStack() },
                  onOpenHelpFaq = { navController.navigate("help_faq") },
                  onOpenPrivacyPolicy = { navController.navigate("privacy_policy") }
                )
              }

              composable("help_faq") {
                HelpFaqScreen(
                  onBack = { navController.popBackStack() }
                )
              }

              composable("privacy_policy") {
                PrivacyPolicyScreen(
                  viewModel = viewModel,
                  onBack = { navController.popBackStack() }
                )
              }

              composable("pro_features") {
                ProFeaturesScreen(
                  viewModel = viewModel,
                  onBack = { navController.popBackStack() }
                )
              }

              composable("archive") {
                ArchiveTrashScreen(
                  viewModel = viewModel,
                  isTrash = false,
                  onBack = { navController.popBackStack() },
                  onNoteClick = { note ->
                    val dest = if (note.isEffectiveLinkCard()) "link_detail/${note.id}" else "editor/${note.id}?mode=text"
                    navController.navigate(dest)
                  }
                )
              }

              composable("trash") {
                ArchiveTrashScreen(
                  viewModel = viewModel,
                  isTrash = true,
                  onBack = { navController.popBackStack() },
                  onNoteClick = { note ->
                    val dest = if (note.isEffectiveLinkCard()) "link_detail/${note.id}" else "editor/${note.id}?mode=text"
                    navController.navigate(dest)
                  }
                )
              }
            }
          }

          // Sleek 20-Second Welcome Gift Modal (shown ONCE ever)
          if (showProGiftModal && !remoteConfig.appSettings.maintenanceMode) {
            val modalDownloadUrl = remember(remoteConfig.appDownloadUrl, remoteConfig.socialLinks.githubRepo) {
              remoteConfig.resolvedDownloadUrl()
            }
            ProGiftModalDialog(
              downloadUrl = modalDownloadUrl,
              onClaim = {
                viewModel.claimFreeProGift(emitOverlayCelebration = false)
              },
              onDismiss = { wasClaimed ->
                showProGiftModal = false
                if (!wasClaimed) {
                  viewModel.dismissProGift()
                }
              }
            )
          }

          // In-App Update System Popup (version.json)
          val updateTarget = availableUpdate
          var installNotice by remember(updateTarget?.versionCode) { mutableStateOf<String?>(null) }
          val isUpdateDialogVisible = updateTarget != null && (isMandatoryUpdate || !isOptionalUpdateDismissed)
          if (isUpdateDialogVisible && updateTarget != null) {
            AppUpdateDialog(
              versionInfo = updateTarget,
              isMandatory = isMandatoryUpdate,
              downloadState = updateDownloadState,
              installNotice = installNotice,
              onStartDownload = {
                installNotice = null
                viewModel.startApkUpdateDownload()
              },
              onInstallNow = {
                installNotice = viewModel.installDownloadedApk()
              },
              onDismiss = {
                installNotice = null
                viewModel.resetUpdateDownloadState()
                viewModel.dismissOptionalUpdate()
              }
            )
          }

          // Remote-controlled Telegram Community Popup
          val tgPopup = remoteConfig.telegramPopup
          val shouldShowTelegramPopup = tgPopup.isDisplayable &&
            dismissedTelegramPopupId != tgPopup.resolvedId &&
            System.currentTimeMillis() >= telegramPopupRemindAfterMs &&
            !remoteConfig.appSettings.maintenanceMode &&
            !showProGiftModal &&
            !isUpdateDialogVisible
          if (shouldShowTelegramPopup) {
            androidx.compose.material3.AlertDialog(
              onDismissRequest = { viewModel.snoozeTelegramPopup(tgPopup.remindHours) },
              modifier = Modifier.testTag("telegram_popup_dialog"),
              containerColor = VeilThemeTokens.colors.surface,
              titleContentColor = VeilThemeTokens.colors.text,
              textContentColor = VeilThemeTokens.colors.text,
              shape = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
              title = {
                androidx.compose.material3.Text(
                  text = tgPopup.title,
                  style = VeilTextStyles.cardTitle
                )
              },
              text = {
                androidx.compose.foundation.layout.Column(
                  verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(12.dp)
                ) {
                  if (tgPopup.message.isNotBlank()) {
                    androidx.compose.material3.Text(
                      text = tgPopup.message,
                      style = VeilTextStyles.cardBody,
                      color = VeilThemeTokens.colors.muted
                    )
                  }
                  androidx.compose.material3.Button(
                    onClick = {
                      viewModel.dismissTelegramPopup(tgPopup.resolvedId)
                      openSafeExternalUrl(this@MainActivity, tgPopup.telegramUrl)
                    },
                    modifier = Modifier
                      .fillMaxWidth()
                      .testTag("telegram_popup_join"),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(14.dp),
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                      containerColor = VeilThemeTokens.colors.accent,
                      contentColor = VeilThemeTokens.colors.onAccent
                    )
                  ) {
                    androidx.compose.material3.Text(
                      text = "Join Telegram",
                      style = VeilTextStyles.cardTitle,
                      color = VeilThemeTokens.colors.onAccent
                    )
                  }
                }
              },
              confirmButton = {
                androidx.compose.material3.TextButton(
                  onClick = { viewModel.snoozeTelegramPopup(tgPopup.remindHours) },
                  modifier = Modifier.testTag("telegram_popup_remind")
                ) {
                  androidx.compose.material3.Text(
                    text = "Remind Me Later",
                    style = VeilTextStyles.cardBody,
                    color = VeilThemeTokens.colors.text
                  )
                }
              },
              dismissButton = {
                androidx.compose.material3.TextButton(
                  onClick = { viewModel.dismissTelegramPopup(tgPopup.resolvedId) },
                  modifier = Modifier.testTag("telegram_popup_dismiss")
                ) {
                  androidx.compose.material3.Text(
                    text = "No Thanks",
                    style = VeilTextStyles.cardBody,
                    color = VeilThemeTokens.colors.muted
                  )
                }
              }
            )
          }

          // Maintenance Mode Overlay (controlled by config.json appSettings.maintenanceMode)
          if (remoteConfig.appSettings.maintenanceMode) {
            MaintenanceOverlayScreen(
              message = remoteConfig.appSettings.maintenanceMessage,
              isRefreshing = isRefreshingConfig,
              onRefresh = { viewModel.refreshRemoteData(force = true) }
            )
          }

          // Lightweight 2-second Compose Canvas confetti celebration + "Pro Features Unlocked! 🎉" toast
          ConfettiCelebrationOverlay(triggerKey = proCelebrationEvent)
        }
      }
    }
  }
}
