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
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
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
import com.example.ui.components.TelegramJoinPopupDialog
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
  private val handledVeilImportKeys = LinkedHashSet<String>()

  private fun markAndCheckImportKey(key: String): Boolean {
    if (handledVeilImportKeys.contains(key)) return false
    handledVeilImportKeys.add(key)
    while (handledVeilImportKeys.size > 32) {
      val oldest = handledVeilImportKeys.firstOrNull() ?: break
      handledVeilImportKeys.remove(oldest)
    }
    return true
  }

  private fun clearConsumedIntent(target: Intent) {
    target.data = null
    target.action = ""
    target.clipData = null
    target.removeExtra(Intent.EXTRA_STREAM)
    target.removeExtra(EXTRA_STAGED_VEIL_PATH)
    setIntent(Intent())
  }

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

  @Suppress("DEPRECATION")
  private fun extractIncomingStreamUri(intent: Intent): Uri? {
    intent.data?.let { return it }
    val stream: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
      intent.getParcelableExtra(Intent.EXTRA_STREAM)
    }
    if (stream != null) return stream
    return intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
  }

  private fun extractVeilImportIntent(intent: Intent?) {
    if (intent == null) return
    val action = intent.action.orEmpty()
    if (action == ACTION_OPEN_STAGED_VEIL) {
      val path = intent.getStringExtra(EXTRA_STAGED_VEIL_PATH)?.takeIf { it.isNotBlank() }
      clearConsumedIntent(intent)
      if (path == null) return
      if (!markAndCheckImportKey("staged:$path")) return
      val file = File(path)
      if (file.exists() && file.isFile) {
        viewModel.enqueueIncomingVeilFile(file)
      }
      return
    }
    if (action == Intent.ACTION_VIEW || action == Intent.ACTION_SEND) {
      val uri = extractIncomingStreamUri(intent) ?: return
      val uriStr = uri.toString()
      clearConsumedIntent(intent)
      if (!markAndCheckImportKey("uri:$uriStr")) return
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
    val sameResModes = currentDisplay.supportedModes
      .filter { it.physicalWidth == activeMode.physicalWidth && it.physicalHeight == activeMode.physicalHeight }
    val bestMode = sameResModes.firstOrNull { it.refreshRate >= 119f }
      ?: sameResModes.maxByOrNull { it.refreshRate }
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

  override fun onWindowFocusChanged(hasFocus: Boolean) {
    super.onWindowFocusChanged(hasFocus)
    if (hasFocus) {
      enableAdaptiveHighRefreshRate()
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
      val joinedTelegramPopupId by viewModel.joinedTelegramPopupId.collectAsState()
      val telegramMilestoneShownId by viewModel.telegramMilestoneShownId.collectAsState()
      val activeNotes by viewModel.activeNotes.collectAsState()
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
              if (!extras.isViewOnce) {
                Toast.makeText(this@MainActivity, "Note imported & opened", Toast.LENGTH_SHORT).show()
              }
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
                val extras = NoteExtrasCodec.decode(imported.checklistJson)
                val isLockedImport = imported.isHidden || extras.isBiometricLocked
                if (isLockedImport && secretPasswordHash.isEmpty()) {
                  pendingLockedVeilImport = imported
                } else if (extras.isViewOnce && isLockedImport) {
                  NoteBiometricHelper.openNoteWithBiometricGate(
                    context = this@MainActivity,
                    isLocked = true,
                    title = imported.title,
                    onUnlocked = {
                      viewModel.importSharedNote(imported) { noteId ->
                        openImportedNoteDirectly(noteId, imported)
                      }
                    },
                    onError = {
                      extras.images.forEach { com.example.data.NoteImageHelper.deleteImageFile(it) }
                    }
                  )
                } else if (extras.isViewOnce) {
                  viewModel.importSharedNote(imported) { noteId ->
                    openImportedNoteDirectly(noteId, imported)
                  }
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
                onDismiss = {
                  val extras = NoteExtrasCodec.decode(lockedImport.checklistJson)
                  if (extras.isViewOnce) {
                    extras.images.forEach { com.example.data.NoteImageHelper.deleteImageFile(it) }
                  }
                  pendingLockedVeilImport = null
                },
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
                fadeIn(tween(if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing)) +
                  scaleIn(
                    initialScale = 0.93f,
                    animationSpec = if (reduceMotion) snap() else spring(
                      dampingRatio = Spring.DampingRatioNoBouncy,
                      stiffness = Spring.StiffnessMediumLow
                    )
                  )
              },
              exitTransition = {
                fadeOut(tween(if (reduceMotion) 0 else 160, easing = FastOutSlowInEasing)) +
                  scaleOut(
                    targetScale = 0.97f,
                    animationSpec = tween(if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing)
                  )
              },
              popEnterTransition = {
                fadeIn(tween(if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing)) +
                  scaleIn(
                    initialScale = 0.97f,
                    animationSpec = if (reduceMotion) snap() else spring(
                      dampingRatio = Spring.DampingRatioNoBouncy,
                      stiffness = Spring.StiffnessMediumLow
                    )
                  )
              },
              popExitTransition = {
                scaleOut(
                  targetScale = 0.94f,
                  animationSpec = tween(if (reduceMotion) 0 else 180, easing = FastOutSlowInEasing)
                ) +
                  fadeOut(tween(if (reduceMotion) 0 else 160, easing = FastOutSlowInEasing))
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
                  onPinnedLinkClick = { pinned ->
                    viewModel.clearSelection()
                    navController.navigate("pinned_link_detail/${Uri.encode(pinned.resolvedId)}")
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
                route = "pinned_link_detail/{pinnedId}",
                arguments = listOf(navArgument("pinnedId") { type = NavType.StringType })
              ) { backStackEntry ->
                val pinnedId = backStackEntry.arguments?.getString("pinnedId").orEmpty()
                val targetPinned = remoteConfig.pinnedLinks.firstOrNull { it.resolvedId == pinnedId }
                if (targetPinned != null) {
                  LinkDetailScreen(
                    viewModel = viewModel,
                    noteId = 0L,
                    pinnedLink = targetPinned,
                    onBack = {
                      viewModel.clearSelection()
                      navController.popBackStack()
                    }
                  )
                } else {
                  LaunchedEffect(Unit) { navController.popBackStack() }
                }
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

          // In-App Update System Popup (master Gist `app_update`)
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
              onOpenExternalUrl = { url ->
                openSafeExternalUrl(this@MainActivity, url)
              },
              onDismiss = {
                installNotice = null
                viewModel.resetUpdateDownloadState()
                viewModel.dismissOptionalUpdate()
              }
            )
          }

          // Smart Telegram Join Popup (24h Maybe Later snooze + one-time 10+ notes milestone reminder)
          val tgPopup = remoteConfig.telegramPopup
          val resolvedTgId = tgPopup.resolvedId
          val hasJoinedTg = joinedTelegramPopupId == resolvedTgId || dismissedTelegramPopupId == resolvedTgId
          val showInitialTgPopup = tgPopup.isDisplayable &&
            !hasJoinedTg &&
            System.currentTimeMillis() >= telegramPopupRemindAfterMs &&
            !remoteConfig.appSettings.maintenanceMode &&
            !showProGiftModal &&
            !isUpdateDialogVisible
          val showMilestoneTgPopup = tgPopup.isDisplayable &&
            joinedTelegramPopupId == resolvedTgId &&
            activeNotes.size >= tgPopup.milestoneNotesCount &&
            telegramMilestoneShownId != resolvedTgId &&
            !remoteConfig.appSettings.maintenanceMode &&
            !showProGiftModal &&
            !isUpdateDialogVisible

          if (showInitialTgPopup || showMilestoneTgPopup) {
            val isMilestone = showMilestoneTgPopup && !showInitialTgPopup
            TelegramJoinPopupDialog(
              popup = tgPopup,
              isMilestoneReminder = isMilestone,
              onJoinTelegram = {
                if (isMilestone) {
                  viewModel.markTelegramMilestoneShown(resolvedTgId)
                } else {
                  viewModel.markTelegramPopupJoined(resolvedTgId)
                }
                openSafeExternalUrl(this@MainActivity, tgPopup.telegramUrl)
              },
              onMaybeLater = {
                if (isMilestone) {
                  viewModel.markTelegramMilestoneShown(resolvedTgId)
                } else {
                  viewModel.snoozeTelegramPopup(tgPopup.remindHours)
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
