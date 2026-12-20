package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.Display
import android.view.WindowManager
import android.widget.Toast
import androidx.fragment.app.FragmentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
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
import com.example.data.TelegramPopupGatekeeper
import com.example.data.isEffectiveLinkCard
import com.example.share.VeilPackageCodec
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.ConfettiCelebrationOverlay
import com.example.ui.components.MaintenanceOverlayScreen
import com.example.ui.components.NoteBiometricHelper
import com.example.ui.components.ProGiftModalDialog
import com.example.ui.components.TelegramJoinPopupDialog
import com.example.ui.components.ThemeRevealContainer
import com.example.ui.components.VeilImportShimmerOverlay
import com.example.ui.components.VeilPasswordPromptDialog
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
  private val pendingDeepLinkPromoCode = MutableStateFlow<String?>(null)
  private val isPreparingVeilImport = MutableStateFlow(false)
  private val isAppBackgroundShieldVisible = MutableStateFlow(false)
  private val handledVeilImportKeys = LinkedHashSet<String>()

  private data class LockedVeilPromptState(
    val stagedFile: File,
    val hint: String = "",
    val errorText: String? = null,
    val isBusy: Boolean = false
  )

  private fun resolveThemeIsDark(themeMode: String): Boolean {
    val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
      Configuration.UI_MODE_NIGHT_YES
    return when (themeMode) {
      "light" -> false
      "dark", "oled" -> true
      else -> systemDark
    }
  }

  private fun resolveThemeBgColorInt(themeMode: String, isDark: Boolean): Int {
    return when {
      themeMode == "oled" -> 0xFF000000.toInt()
      isDark -> 0xFF0F0F1A.toInt()
      else -> 0xFFF7F7FB.toInt()
    }
  }

  private fun applyWindowThemeImmediately(themeMode: String) {
    val isDark = resolveThemeIsDark(themeMode)
    val bgColorInt = resolveThemeBgColorInt(themeMode, isDark)
    val barStyle = if (isDark) {
      SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
    } else {
      SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
    }
    enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
    window.setBackgroundDrawable(ColorDrawable(bgColorInt))
    window.decorView.setBackgroundColor(bgColorInt)
    val controller = WindowCompat.getInsetsController(window, window.decorView)
    controller.isAppearanceLightStatusBars = !isDark
    controller.isAppearanceLightNavigationBars = !isDark
  }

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
    isAppBackgroundShieldVisible.value = false
    viewModel.setExternalPickerActive(false)
    viewModel.onAppForegrounded()
  }

  override fun onPause() {
    super.onPause()
    if (viewModel.isStealthSessionActive.value && !viewModel.isExternalPickerActive) {
      isAppBackgroundShieldVisible.value = true
    }
  }

  override fun onStop() {
    super.onStop()
    if (!isChangingConfigurations && !viewModel.isExternalPickerActive) {
      viewModel.triggerProtectedAutoLock()
    }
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
        isPreparingVeilImport.value = true
        viewModel.enqueueIncomingVeilFile(file)
      }
      return
    }
    if (action == Intent.ACTION_VIEW) {
      val dataUri = intent.data
      if (dataUri != null &&
        dataUri.scheme.equals("veilnotes", ignoreCase = true) &&
        dataUri.host.equals("unlock", ignoreCase = true)
      ) {
        val code = dataUri.getQueryParameter("code")?.trim()?.take(64).orEmpty()
        clearConsumedIntent(intent)
        if (code.isNotEmpty()) {
          pendingDeepLinkPromoCode.value = code
        }
        return
      }
    }
    if (action == Intent.ACTION_VIEW || action == Intent.ACTION_SEND) {
      val uri = extractIncomingStreamUri(intent) ?: return
      val uriStr = uri.toString()
      clearConsumedIntent(intent)
      if (!markAndCheckImportKey("uri:$uriStr")) return
      isPreparingVeilImport.value = true
      lifecycleScope.launch {
        val staged = withContext(Dispatchers.IO) {
          VeilPackageCodec.stageValidatedVeilUriToCache(applicationContext, uri)
        }
        staged.onSuccess { cachedFile ->
          viewModel.enqueueIncomingVeilFile(cachedFile)
        }.onFailure {
          isPreparingVeilImport.value = false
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
    val initialThemeHint = com.example.data.VeilPreferences.readThemeModeSync(this)
    applyWindowThemeImmediately(initialThemeHint)
    enableAdaptiveHighRefreshRate()
    if (savedInstanceState == null) {
      TelegramPopupGatekeeper.recordAppOpen(this)
    }
    extractNotificationNoteId(intent)
    extractVeilImportIntent(intent)

    setContent {
      val themeMode by viewModel.themeMode.collectAsState()
      LaunchedEffect(themeMode) {
        com.example.data.VeilPreferences.writeThemeModeSync(this@MainActivity, themeMode)
      }
      val isLoading by viewModel.isLoading.collectAsState()
      val accentColor by viewModel.accentColor.collectAsState()
      val isIndigoSolid by viewModel.isIndigoSolid.collectAsState()
      val hapticFeedbackEnabled by viewModel.hapticFeedbackEnabled.collectAsState()
      val fontSize by viewModel.fontSize.collectAsState()
      val fontStyle by viewModel.fontStyle.collectAsState()
      val proCelebrationEvent by viewModel.proCelebrationEvent.collectAsState()
      val openNoteFromNotification by pendingNotificationNoteId.collectAsState()
      val incomingPromoCode by pendingDeepLinkPromoCode.collectAsState()
      val preparingVeilImport by isPreparingVeilImport.collectAsState()
      val showBackgroundShield by isAppBackgroundShieldVisible.collectAsState()
      val remoteConfig by viewModel.remoteConfig.collectAsState()
      val isRefreshingConfig by viewModel.isRefreshingConfig.collectAsState()
      val availableUpdate by viewModel.availableUpdate.collectAsState()
      val previewUpdateDialog by viewModel.previewUpdateDialog.collectAsState()
      val previewTelegramPopup by viewModel.previewTelegramPopup.collectAsState()
      val isMandatoryUpdate by viewModel.isMandatoryUpdate.collectAsState()
      val isOptionalUpdateDismissed by viewModel.isOptionalUpdateDismissed.collectAsState()
      val updateDownloadState by viewModel.updateDownloadState.collectAsState()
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
            window.setBackgroundDrawable(ColorDrawable(bgColorInt))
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

      LaunchedEffect(incomingPromoCode) {
        val code = incomingPromoCode ?: return@LaunchedEffect
        pendingDeepLinkPromoCode.value = null
        if (viewModel.redeemPromoCode(code)) {
          Toast.makeText(this@MainActivity, "Pro Unlocked", Toast.LENGTH_LONG).show()
        } else {
          viewModel.refreshRemoteData(force = true)
          delay(1500L)
          if (viewModel.redeemPromoCode(code)) {
            Toast.makeText(this@MainActivity, "Pro Unlocked", Toast.LENGTH_LONG).show()
          } else {
            Toast.makeText(this@MainActivity, "Promo code is invalid or inactive", Toast.LENGTH_SHORT).show()
          }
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

        Box(modifier = Modifier.fillMaxSize().background(VeilThemeTokens.colors.bg)) {
          ThemeRevealContainer(
            revealTrigger = revealTrigger,
            revealOrigin = revealOrigin,
            isDarkTheme = isDark
          ) {
            // NEVER show a Secret Code popup on launch or restart!
            val navController = rememberNavController()

            val incomingVeilFile by viewModel.pendingIncomingVeilFile.collectAsState()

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
              isPreparingVeilImport.value = false
              if (!extras.isViewOnce) {
                Toast.makeText(this@MainActivity, "Note imported to Received", Toast.LENGTH_SHORT).show()
              }
            }

            val importScope = rememberCoroutineScope()
            var lockedVeilPrompt by remember { mutableStateOf<LockedVeilPromptState?>(null) }

            fun routeDecodedIncomingImport(imported: NoteEntity) {
              val extras = NoteExtrasCodec.decode(imported.checklistJson)
              val isLockedImport = imported.isHidden || extras.isBiometricLocked
              if (extras.isViewOnce && isLockedImport) {
                isPreparingVeilImport.value = false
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
                    isPreparingVeilImport.value = false
                    NoteBiometricHelper.openNoteWithBiometricGate(
                      context = this@MainActivity,
                      isLocked = true,
                      title = imported.title,
                      onUnlocked = { openImportedNoteDirectly(noteId, imported) },
                      onError = {
                        Toast.makeText(
                          this@MainActivity,
                          "Saved locked note to Received",
                          Toast.LENGTH_SHORT
                        ).show()
                      }
                    )
                  } else {
                    openImportedNoteDirectly(noteId, imported)
                  }
                }
              }
            }

            LaunchedEffect(incomingVeilFile) {
              val stagedFile = incomingVeilFile ?: return@LaunchedEffect
              viewModel.consumeIncomingVeilFile()
              val isPasswordLocked = withContext(Dispatchers.IO) {
                VeilPackageCodec.isPasswordLockedVeilFile(stagedFile)
              }
              if (isPasswordLocked) {
                val hint = withContext(Dispatchers.IO) {
                  VeilPackageCodec.inspectPasswordHint(stagedFile)
                }
                isPreparingVeilImport.value = false
                lockedVeilPrompt = LockedVeilPromptState(stagedFile = stagedFile, hint = hint)
                return@LaunchedEffect
              }
              val result = withContext(Dispatchers.IO) {
                try {
                  runCatching { VeilPackageCodec.decodeAndValidateFile(this@MainActivity, stagedFile) }
                } finally {
                  runCatching { stagedFile.delete() }
                }
              }
              result.onSuccess { imported ->
                routeDecodedIncomingImport(imported)
              }.onFailure { err ->
                isPreparingVeilImport.value = false
                Toast.makeText(
                  this@MainActivity,
                  err.message ?: VeilPackageCodec.INVALID_VEIL_FILE_MESSAGE,
                  Toast.LENGTH_SHORT
                ).show()
              }
            }

            val activeVeilPrompt = lockedVeilPrompt
            if (activeVeilPrompt != null) {
              VeilPasswordPromptDialog(
                hint = activeVeilPrompt.hint,
                errorText = activeVeilPrompt.errorText,
                isBusy = activeVeilPrompt.isBusy,
                onConfirm = { enteredPwd ->
                  lockedVeilPrompt = activeVeilPrompt.copy(isBusy = true, errorText = null)
                  importScope.launch {
                    val decodedRes = withContext(Dispatchers.IO) {
                      runCatching {
                        VeilPackageCodec.decodePasswordLockedFile(
                          context = this@MainActivity,
                          file = activeVeilPrompt.stagedFile,
                          password = enteredPwd
                        )
                      }
                    }
                    decodedRes.onSuccess { imported ->
                      runCatching { activeVeilPrompt.stagedFile.delete() }
                      lockedVeilPrompt = null
                      routeDecodedIncomingImport(imported)
                    }.onFailure { err ->
                      lockedVeilPrompt = activeVeilPrompt.copy(
                        isBusy = false,
                        errorText = err.message ?: "Wrong password or corrupted file."
                      )
                    }
                  }
                },
                onDismiss = {
                  runCatching { activeVeilPrompt.stagedFile.delete() }
                  lockedVeilPrompt = null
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

            val navFadeDuration = if (reduceMotion) 0 else 180
            NavHost(
              navController = navController,
              startDestination = "home",
              modifier = Modifier
                .fillMaxSize()
                .background(VeilThemeTokens.colors.bg),
              enterTransition = {
                if (navFadeDuration == 0) EnterTransition.None
                else fadeIn(tween(navFadeDuration, easing = FastOutSlowInEasing)) +
                  slideInHorizontally(tween(navFadeDuration, easing = FastOutSlowInEasing)) { it / 20 }
              },
              exitTransition = {
                if (navFadeDuration == 0) ExitTransition.None
                else fadeOut(tween(navFadeDuration, easing = FastOutSlowInEasing)) +
                  slideOutHorizontally(tween(navFadeDuration, easing = FastOutSlowInEasing)) { -it / 20 }
              },
              popEnterTransition = {
                if (navFadeDuration == 0) EnterTransition.None
                else fadeIn(tween(navFadeDuration, easing = FastOutSlowInEasing)) +
                  slideInHorizontally(tween(navFadeDuration, easing = FastOutSlowInEasing)) { -it / 20 }
              },
              popExitTransition = {
                if (navFadeDuration == 0) ExitTransition.None
                else fadeOut(tween(navFadeDuration, easing = FastOutSlowInEasing)) +
                  slideOutHorizontally(tween(navFadeDuration, easing = FastOutSlowInEasing)) { it / 20 }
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

          // In-App Update System Popup (master Gist `app_update` or Creator Simulator preview)
          val updateTarget = previewUpdateDialog ?: availableUpdate
          val effectiveMandatory = previewUpdateDialog?.forceUpdate ?: isMandatoryUpdate
          var installNotice by remember(updateTarget?.versionCode, previewUpdateDialog) { mutableStateOf<String?>(null) }
          val isUpdateDialogVisible = previewUpdateDialog != null ||
            (availableUpdate != null && (isMandatoryUpdate || !isOptionalUpdateDismissed))
          if (isUpdateDialogVisible && updateTarget != null) {
            AppUpdateDialog(
              versionInfo = updateTarget,
              isMandatory = effectiveMandatory,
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
                if (previewUpdateDialog != null) {
                  viewModel.dismissCreatorUpdatePreview()
                } else {
                  viewModel.resetUpdateDownloadState()
                  viewModel.dismissOptionalUpdate()
                }
              }
            )
          }

          // Smart Non-Annoying Telegram / Community Popup (2000ms delay after Home renders)
          val tgPopup = remoteConfig.telegramPopup
          val sessionRandomRoll = remember { kotlin.random.Random.nextFloat() }
          var showSmartTgPopup by remember { mutableStateOf(false) }

          LaunchedEffect(
            isLoading,
            isUpdateDialogVisible,
            remoteConfig.appSettings.maintenanceMode,
            tgPopup,
            activeNotes.size
          ) {
            if (isLoading || isUpdateDialogVisible || remoteConfig.appSettings.maintenanceMode || !tgPopup.isDisplayable) {
              showSmartTgPopup = false
              return@LaunchedEffect
            }
            val eligible = TelegramPopupGatekeeper.evaluateEligibility(
              context = this@MainActivity,
              popup = tgPopup,
              activeNoteCount = activeNotes.size,
              sessionRandomRoll = sessionRandomRoll
            )
            if (!eligible) {
              showSmartTgPopup = false
              return@LaunchedEffect
            }
            delay(2000L)
            showSmartTgPopup = TelegramPopupGatekeeper.evaluateEligibility(
              context = this@MainActivity,
              popup = tgPopup,
              activeNoteCount = activeNotes.size,
              sessionRandomRoll = sessionRandomRoll
            )
          }

          val activePreviewTg = previewTelegramPopup
          if (activePreviewTg != null) {
            TelegramJoinPopupDialog(
              popup = activePreviewTg,
              onJoinTelegram = {
                viewModel.dismissCreatorTelegramPreview()
                openSafeExternalUrl(this@MainActivity, activePreviewTg.telegramUrl)
              },
              onMaybeLater = { viewModel.dismissCreatorTelegramPreview() },
              onCancel = { viewModel.dismissCreatorTelegramPreview() }
            )
          } else if (showSmartTgPopup) {
            TelegramJoinPopupDialog(
              popup = tgPopup,
              onJoinTelegram = {
                TelegramPopupGatekeeper.markJoined(this@MainActivity, tgPopup, activeNotes.size)
                showSmartTgPopup = false
                openSafeExternalUrl(this@MainActivity, tgPopup.telegramUrl)
              },
              onMaybeLater = {
                TelegramPopupGatekeeper.markDeferredOrCancelled(this@MainActivity, tgPopup, activeNotes.size)
                showSmartTgPopup = false
              },
              onCancel = {
                TelegramPopupGatekeeper.markDeferredOrCancelled(this@MainActivity, tgPopup, activeNotes.size)
                showSmartTgPopup = false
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

          // Sleek Note Surface Shimmer Skeleton while parsing & decrypting `.veil` imports on Dispatchers.IO
          AnimatedVisibility(
            visible = preparingVeilImport,
            enter = EnterTransition.None,
            exit = fadeOut(tween(if (reduceMotion) 0 else 200, easing = FastOutSlowInEasing))
          ) {
            VeilImportShimmerOverlay(reduceMotion = reduceMotion)
          }

          // Opaque privacy shield on ON_PAUSE so Recent Apps snapshots never leak stealth/protected notes
          if (showBackgroundShield) {
            Box(
              modifier = Modifier
                .fillMaxSize()
                .background(VeilThemeTokens.colors.bg)
            )
          }
        }
      }
    }
  }
}
