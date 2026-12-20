package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.content.Intent
import android.net.Uri
import com.example.data.LinkPlatformFilter
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteImageHelper
import com.example.data.PinnedLinkConfig
import com.example.data.VeilPreferences
import com.example.data.isEffectiveLinkCard
import com.example.data.isReceivedProtectedNote
import com.example.share.VeilPackageCodec
import com.example.share.VeilShareManager
import com.example.ui.NoteShareSheet
import com.example.ui.TransferHubSheet
import com.example.ui.components.ArchiveUndoToast
import com.example.ui.components.DraggableFilterPillsBar
import com.example.ui.components.LinkPlatformFilterRow
import com.example.ui.components.NoteBiometricHelper
import com.example.ui.components.NoteSmartCategory
import com.example.ui.components.SaveLinkSheet
import com.example.ui.components.VeilIcons
import com.example.ui.components.VeilPasswordPromptDialog
import com.example.ui.components.applyAntiOverlayProtection
import com.example.ui.components.openSafeExternalUrl
import com.example.ui.components.parseInitialPillSelection
import com.example.ui.components.resolveOrderedFilterPills
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  viewModel: VeilViewModel,
  isDarkTheme: Boolean,
  onToggleTheme: (Offset) -> Unit,
  onNoteClick: (Long) -> Unit,
  onLinkClick: (Long) -> Unit = onNoteClick,
  onPinnedLinkClick: (PinnedLinkConfig) -> Unit = {},
  onCreateNoteWithMode: (String) -> Unit,
  onOpenSettings: () -> Unit,
  onOpenAboutSupport: () -> Unit,
  onOpenArchive: () -> Unit,
  onOpenTrash: () -> Unit,
  onOpenPcWorkspaceStream: () -> Unit = {},
  enableSharing: Boolean = true
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val context = LocalContext.current
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val scope = rememberCoroutineScope()

  val isLoading by viewModel.isLoading.collectAsState()
  val activeNotes by viewModel.activeNotes.collectAsState()
  val reminderNotes by viewModel.reminderNotes.collectAsState()
  val hiddenNotes by viewModel.hiddenNotes.collectAsState()
  val areHiddenUnlocked by viewModel.areHiddenNotesRevealed.collectAsState()
  val searchQuery by viewModel.searchQuery.collectAsState()
  val isGridView by viewModel.isGridView.collectAsState()
  val selectedIds by viewModel.selectedNoteIds.collectAsState()
  val currentDrawerScreen by viewModel.currentDrawerScreen.collectAsState()
  val selectedLabelFilter by viewModel.selectedLabelFilter.collectAsState()
  val allLabels by viewModel.allLabels.collectAsState()
  val sortOrder by viewModel.sortOrder.collectAsState()
  val customNoteOrder by viewModel.customNoteOrder.collectAsState()
  val prefEnableSharing by viewModel.enableSharing.collectAsState()
  val moveTickedToBottom by viewModel.moveTickedToBottom.collectAsState()
  val proFeatures by viewModel.proFeatures.collectAsState()
  val remoteConfig by viewModel.remoteConfig.collectAsState()
  val dismissedAnnouncementHash by viewModel.dismissedAnnouncementHash.collectAsState()
  val dismissedPromoId by viewModel.dismissedPromoId.collectAsState()
  val dismissedPinnedLinkIds by viewModel.dismissedPinnedLinkIds.collectAsState()
  val totalNotesCreated by viewModel.totalNotesCreated.collectAsState()
  val starNudgeDismissed by viewModel.starNudgeDismissed.collectAsState()
  val giftProMilestoneDismissed by viewModel.giftProMilestoneDismissed.collectAsState()
  val pcWorkspaceState by viewModel.pcWorkspaceState.collectAsState()
  val showNotePills by viewModel.showNotePills.collectAsState()
  val showTopFilterTabs by viewModel.showTopFilterTabs.collectAsState()
  val swipeToArchive by viewModel.swipeToArchive.collectAsState()
  val showTransferIconOnHome by viewModel.showTransferIconOnHome.collectAsState()
  val showLockIconOnLockedCards by viewModel.showLockIconOnLockedCards.collectAsState()
  val secretPasswordHash by viewModel.secretPasswordHash.collectAsState()
  val effectiveEnableSharing = enableSharing && prefEnableSharing
  val pcWorkspaceEnabled = remoteConfig.remoteControls.pcWorkspaceEnabled

  val filterPillOrder by viewModel.filterPillOrder.collectAsState()
  val initialPillOrder = remember { VeilPreferences.readFilterPillOrderSync(context) }
  val initialPillSelection = remember(initialPillOrder) {
    parseInitialPillSelection(initialPillOrder.firstOrNull(), emptyList())
  }
  var contextualNoteId by remember { mutableStateOf<Long?>(null) }
  var showTransferHub by remember { mutableStateOf(false) }
  var showQrScanner by remember { mutableStateOf(false) }
  var showSaveLinkSheet by remember { mutableStateOf(false) }
  var shareSheetNote by remember { mutableStateOf<NoteEntity?>(null) }
  val quickIntentTags by viewModel.quickIntentTags.collectAsState()
  val recentNoteTintColors by viewModel.recentNoteTintColors.collectAsState()

  LaunchedEffect(Unit) { viewModel.clearSelection() }
  LaunchedEffect(selectedIds, sortOrder, searchQuery, currentDrawerScreen) {
    if (selectedIds.isNotEmpty()) {
      contextualNoteId = null
    }
  }
  LaunchedEffect(sortOrder, searchQuery, currentDrawerScreen) {
    contextualNoteId = null
  }
  var selectedCategory by remember { mutableStateOf(initialPillSelection.first ?: NoteSmartCategory.ALL) }
  var selectedLinkPlatform by remember { mutableStateOf(LinkPlatformFilter.ALL) }
  var appliedInitialLabelLanding by remember { mutableStateOf(false) }

  LaunchedEffect(allLabels, initialPillOrder) {
    val firstId = initialPillOrder.firstOrNull()
    if (!appliedInitialLabelLanding && firstId?.startsWith("lbl:") == true && allLabels.isNotEmpty()) {
      val (_, lbl) = parseInitialPillSelection(firstId, allLabels)
      appliedInitialLabelLanding = true
      if (!lbl.isNullOrBlank()) {
        selectedCategory = NoteSmartCategory.ALL
        viewModel.setDrawerScreen("labels", lbl)
      }
    }
  }

  val landingPair = remember(filterPillOrder, allLabels) {
    parseInitialPillSelection(filterPillOrder.firstOrNull(), allLabels)
  }
  val defaultLandingCategory = landingPair.first ?: NoteSmartCategory.ALL
  val defaultLandingLabel = landingPair.second

  val isAtDefaultLanding = if (defaultLandingLabel != null) {
    currentDrawerScreen == "labels" && selectedLabelFilter.equals(defaultLandingLabel, ignoreCase = true)
  } else {
    currentDrawerScreen == "notes" && selectedCategory == defaultLandingCategory
  }

  val hasActiveHomeOverlayOrFilter = contextualNoteId != null ||
    selectedIds.isNotEmpty() ||
    drawerState.isOpen ||
    searchQuery.isNotEmpty() ||
    selectedLinkPlatform != LinkPlatformFilter.ALL ||
    !isAtDefaultLanding

  BackHandler(enabled = hasActiveHomeOverlayOrFilter) {
    when {
      contextualNoteId != null -> contextualNoteId = null
      selectedIds.isNotEmpty() -> viewModel.clearSelection()
      drawerState.isOpen -> scope.launch { drawerState.close() }
      searchQuery.isNotEmpty() -> viewModel.setSearchQuery("")
      selectedLinkPlatform != LinkPlatformFilter.ALL -> selectedLinkPlatform = LinkPlatformFilter.ALL
      !isAtDefaultLanding -> {
        if (defaultLandingLabel != null) {
          selectedCategory = NoteSmartCategory.ALL
          viewModel.setDrawerScreen("labels", defaultLandingLabel)
        } else {
          selectedCategory = defaultLandingCategory
          viewModel.setDrawerScreen("notes", null)
        }
      }
      currentDrawerScreen != "notes" -> viewModel.setDrawerScreen("notes", null)
    }
  }

  LaunchedEffect(selectedCategory, currentDrawerScreen, selectedLabelFilter) {
    contextualNoteId = null
    if (currentDrawerScreen != "links" && selectedLinkPlatform != LinkPlatformFilter.ALL) {
      selectedLinkPlatform = LinkPlatformFilter.ALL
    }
    viewModel.setReceivedTabActive(
      currentDrawerScreen == "notes" &&
        selectedLabelFilter == null &&
        selectedCategory == NoteSmartCategory.RECEIVED
    )
  }
  DisposableEffect(Unit) {
    onDispose { viewModel.setReceivedTabActive(false) }
  }
  LaunchedEffect(showTopFilterTabs) {
    if (!showTopFilterTabs) {
      selectedCategory = NoteSmartCategory.ALL
      if (currentDrawerScreen != "links") {
        selectedLinkPlatform = LinkPlatformFilter.ALL
      }
    }
  }

  val toastController = rememberHomeToastController(scope = scope)

  fun openImportedFromHub(noteId: Long, imported: NoteEntity) {
    val extras = NoteExtrasCodec.decode(imported.checklistJson)
    if (imported.isEffectiveLinkCard(extras)) {
      onLinkClick(noteId)
    } else {
      onNoteClick(noteId)
    }
    if (!extras.isViewOnce) {
      toastController.showToast("Note imported to Received", emptyList(), 2600L)
    }
  }

  fun handleDecodedImport(imported: NoteEntity, @Suppress("UNUSED_PARAMETER") successToast: String) {
    val extras = NoteExtrasCodec.decode(imported.checklistJson)
    val isLockedImport = imported.isHidden || extras.isBiometricLocked
    if (extras.isViewOnce && isLockedImport) {
      NoteBiometricHelper.openNoteWithBiometricGate(
        context = context,
        isLocked = true,
        title = imported.title,
        onUnlocked = {
          viewModel.importSharedNote(imported) { noteId ->
            openImportedFromHub(noteId, imported)
          }
        },
        onError = {
          extras.images.forEach { com.example.data.NoteImageHelper.deleteImageFile(it) }
        }
      )
    } else if (extras.isViewOnce) {
      viewModel.importSharedNote(imported) { noteId ->
        openImportedFromHub(noteId, imported)
      }
    } else {
      viewModel.importSharedNote(imported) { noteId ->
        if (isLockedImport) {
          NoteBiometricHelper.openNoteWithBiometricGate(
            context = context,
            isLocked = true,
            title = imported.title,
            onUnlocked = { openImportedFromHub(noteId, imported) },
            onError = {
              toastController.showToast("Saved locked note to Received", emptyList(), 2800L)
            }
          )
        } else {
          openImportedFromHub(noteId, imported)
        }
      }
    }
  }

  var isFloatingPillVisible by remember { mutableStateOf(true) }
  val scrollHideConnection = remember {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (kotlin.math.abs(available.y) > 4f && contextualNoteId != null) {
          contextualNoteId = null
        }
        if (available.y < -8f) {
          isFloatingPillVisible = false
        } else if (available.y > 8f) {
          isFloatingPillVisible = true
        }
        return Offset.Zero
      }
    }
  }

  var showSelectionReminderDialog by remember { mutableStateOf(false) }
  var showSelectionColorDialog by remember { mutableStateOf(false) }
  var showSelectionLabelDialog by remember { mutableStateOf(false) }
  var pendingBulkReminder by remember { mutableStateOf<Pair<List<NoteEntity>, Long>?>(null) }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { _ ->
    val pending = pendingBulkReminder
    pendingBulkReminder = null
    if (pending != null) {
      viewModel.updateNotesReminder(pending.first, pending.second)
      viewModel.clearSelection()
      toastController.showToast("Reminder set", emptyList(), 2600L)
    }
  }

  var lockedVeilFile by remember { mutableStateOf<File?>(null) }
  var lockedVeilHint by remember { mutableStateOf("") }
  var lockedVeilError by remember { mutableStateOf<String?>(null) }
  var lockedVeilBusy by remember { mutableStateOf(false) }

  val veilFilePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val stageRes = withContext(Dispatchers.IO) {
          VeilPackageCodec.stageValidatedVeilUriToCache(context, uri, "home_picked.veil")
        }
        stageRes.onSuccess { stagedFile ->
          val isPwdLocked = withContext(Dispatchers.IO) {
            VeilPackageCodec.isPasswordLockedVeilFile(stagedFile)
          }
          if (isPwdLocked) {
            val hint = withContext(Dispatchers.IO) {
              VeilPackageCodec.inspectPasswordHint(stagedFile)
            }
            lockedVeilFile = stagedFile
            lockedVeilHint = hint
            lockedVeilError = null
            lockedVeilBusy = false
          } else {
            val decoded = withContext(Dispatchers.IO) {
              try {
                runCatching { VeilPackageCodec.decodeAndValidateFile(context, stagedFile) }
              } finally {
                runCatching { stagedFile.delete() }
              }
            }
            decoded.onSuccess { imported ->
              handleDecodedImport(imported, "Imported .veil note")
            }.onFailure { err ->
              toastController.showToast(err.message ?: VeilPackageCodec.INVALID_VEIL_FILE_MESSAGE, emptyList(), 2800L)
            }
          }
        }.onFailure { err ->
          toastController.showToast(err.message ?: VeilPackageCodec.INVALID_VEIL_FILE_MESSAGE, emptyList(), 2800L)
        }
      }
    }
  }

  val activeLockedFile = lockedVeilFile
  if (activeLockedFile != null) {
    VeilPasswordPromptDialog(
      hint = lockedVeilHint,
      errorText = lockedVeilError,
      isBusy = lockedVeilBusy,
      onConfirm = { enteredPwd ->
        lockedVeilBusy = true
        lockedVeilError = null
        scope.launch {
          val decoded = withContext(Dispatchers.IO) {
            runCatching { VeilPackageCodec.decodePasswordLockedFile(context, activeLockedFile, enteredPwd) }
          }
          decoded.onSuccess { imported ->
            runCatching { activeLockedFile.delete() }
            lockedVeilFile = null
            lockedVeilBusy = false
            handleDecodedImport(imported, "Imported locked .veil note")
          }.onFailure { err ->
            lockedVeilBusy = false
            lockedVeilError = err.message ?: "Wrong password or corrupted file."
          }
        }
      },
      onDismiss = {
        runCatching { activeLockedFile.delete() }
        lockedVeilFile = null
        lockedVeilBusy = false
        lockedVeilError = null
      }
    )
  }

  val galleryQrPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val result = VeilShareManager.decodeQrFromImageUri(context, uri)
        result.onSuccess { imported ->
          showQrScanner = false
          handleDecodedImport(imported, "Scanned QR note")
        }.onFailure { err ->
          toastController.showToast(err.message ?: "No QR code found in image", emptyList(), 2600L)
        }
      }
    }
  }

  val filtered = rememberHomeFilteredNotes(
    activeNotes = activeNotes,
    hiddenNotes = hiddenNotes,
    reminderNotes = reminderNotes,
    currentDrawerScreen = currentDrawerScreen,
    selectedLabelFilter = selectedLabelFilter,
    searchQuery = searchQuery,
    selectedCategory = selectedCategory,
    selectedLinkPlatform = selectedLinkPlatform,
    sortOrder = sortOrder,
    customOrder = customNoteOrder,
    areHiddenRevealed = areHiddenUnlocked,
    selectedIds = selectedIds
  )

  val linksCount = remember(activeNotes) {
    activeNotes.count { it.isEffectiveLinkCard() }
  }

  val orderedFilterPills = remember(filterPillOrder, filtered.smartCategoryCounts, allLabels) {
    resolveOrderedFilterPills(
      persistedOrder = filterPillOrder,
      counts = filtered.smartCategoryCounts,
      allLabels = allLabels
    )
  }

  LaunchedEffect(selectedCategory, filtered.smartCategoryCounts) {
    if (selectedCategory !in listOf(NoteSmartCategory.ALL, NoteSmartCategory.RECEIVED) &&
      (filtered.smartCategoryCounts[selectedCategory] ?: 0) == 0
    ) {
      selectedCategory = NoteSmartCategory.ALL
    }
  }

  val isLinksViewActive = currentDrawerScreen == "links" ||
    (showTopFilterTabs && selectedCategory == NoteSmartCategory.LINKS)
  val isPlainNotesView = currentDrawerScreen == "notes" &&
    selectedCategory == NoteSmartCategory.ALL &&
    selectedLabelFilter == null &&
    searchQuery.isBlank()

  val drawerPinnedLinks = remember(remoteConfig, dismissedPinnedLinkIds) {
    remoteConfig.activePinnedLinksFor(PinnedLinkConfig.PLACEMENT_DRAWER, dismissedPinnedLinkIds)
  }
  val topPinnedLinks = remember(remoteConfig, dismissedPinnedLinkIds, isLinksViewActive, isPlainNotesView) {
    when {
      isLinksViewActive -> remoteConfig.activePinnedLinksFor(PinnedLinkConfig.PLACEMENT_LINKS_TOP, dismissedPinnedLinkIds)
      isPlainNotesView -> remoteConfig.activePinnedLinksFor(PinnedLinkConfig.PLACEMENT_NOTES_TOP, dismissedPinnedLinkIds)
      else -> emptyList()
    }
  }
  val bottomPinnedLinks = remember(remoteConfig, dismissedPinnedLinkIds, isLinksViewActive) {
    if (isLinksViewActive) {
      remoteConfig.activePinnedLinksFor(PinnedLinkConfig.PLACEMENT_LINKS_BOTTOM, dismissedPinnedLinkIds)
    } else {
      emptyList()
    }
  }

  val hasAnythingToShow =
    topPinnedLinks.isNotEmpty() ||
      bottomPinnedLinks.isNotEmpty() ||
      (areHiddenUnlocked && filtered.filteredHiddenNotes.isNotEmpty()) ||
      filtered.pinnedNotes.isNotEmpty() ||
      filtered.otherNotes.isNotEmpty()

  LaunchedEffect(isLoading, hasAnythingToShow, selectedIds.isNotEmpty()) {
    if (isLoading || !hasAnythingToShow || selectedIds.isNotEmpty()) {
      isFloatingPillVisible = true
    }
  }

  HomeSelectionDialogs(
    context = context,
    selectedNotes = filtered.selectedNotes,
    allLabels = allLabels,
    showReminderDialog = showSelectionReminderDialog,
    showColorDialog = showSelectionColorDialog,
    showLabelDialog = showSelectionLabelDialog,
    notificationPermissionLauncher = notificationPermissionLauncher,
    onSetPendingBulkReminder = { pendingBulkReminder = it },
    onDismissReminder = { showSelectionReminderDialog = false },
    onDismissColor = { showSelectionColorDialog = false },
    onDismissLabel = { showSelectionLabelDialog = false },
    onUpdateReminder = { notes, ts -> viewModel.updateNotesReminder(notes, ts) },
    onUpdateStyle = { notes, c, p -> viewModel.updateNotesStyle(notes, color = c, pattern = p) },
    recentNoteTintColors = recentNoteTintColors,
    onRecordRecentNoteTintColor = { argb -> viewModel.recordRecentNoteTintColor(argb) },
    onToggleLabel = { notes, lbl -> viewModel.toggleLabelForNotes(notes, lbl) },
    onClearSelection = { viewModel.clearSelection() },
    onShowToast = { msg -> toastController.showToast(msg, emptyList(), 2600L) }
  )

  if (showTransferHub) {
    TransferHubSheet(
      workspaceState = pcWorkspaceState,
      pcWorkspaceEnabled = pcWorkspaceEnabled,
      qrScannerEnabled = remoteConfig.remoteControls.qrScannerEnabled,
      onToggleWorkspace = { enabled ->
        if (enabled) viewModel.startPcWorkspace() else viewModel.stopPcWorkspace()
      },
      onOpenWorkspaceStream = onOpenPcWorkspaceStream,
      onOpenCameraScanner = { showQrScanner = true },
      onPickQrFromGallery = {
        viewModel.setExternalPickerActive(true)
        galleryQrPickerLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onImportVeilFile = {
        viewModel.setExternalPickerActive(true)
        veilFilePickerLauncher.launch(arrayOf("*/*"))
      },
      onShowToast = { msg -> toastController.showToast(msg, emptyList(), 2400L) },
      onDismiss = { showTransferHub = false }
    )
  }

  var shareCardNote by remember { mutableStateOf<NoteEntity?>(null) }
  val savedIgHandle by viewModel.shareCardIgHandle.collectAsState()

  val savedSigStrokes by viewModel.savedSignatureStrokes.collectAsState()
  shareSheetNote?.let { targetNote ->
    val targetExtras = NoteExtrasCodec.decode(targetNote.checklistJson)
    val canSignHere = !targetExtras.isReceivedNote && !com.example.data.isReceivedProtectedNote(targetNote, targetExtras) && !targetExtras.isViewOnce
    NoteShareSheet(
      note = targetNote,
      appDownloadUrl = remoteConfig.resolvedDownloadUrl(),
      imageCardShareEnabled = remoteConfig.remoteControls.imageCardShareEnabled,
      qrScannerEnabled = remoteConfig.remoteControls.qrScannerEnabled,
      allowSign = canSignHere,
      savedSignatureStrokes = savedSigStrokes,
      onSavePersonalSignature = { strokes -> viewModel.setSavedSignatureStrokes(strokes) },
      onSignNoteBeforeShare = { strokes ->
        val signed = viewModel.applySignatureToNote(targetNote, strokes)
        shareSheetNote = signed
        signed
      },
      onOpenShareCard = { shareCardNote = it },
      onDismiss = { shareSheetNote = null },
      onMessage = { msg -> toastController.showToast(msg, emptyList(), 2600L) }
    )
  }

  shareCardNote?.let { cardTarget ->
    ShareCardScreen(
      note = cardTarget,
      selectedPassage = null,
      noteBgColor = colors.noteCardColor(cardTarget.color),
      noteInkColor = colors.noteOnSurfaceColor(cardTarget.color),
      noteMutedColor = colors.noteMutedOnSurfaceColor(cardTarget.color),
      savedIgHandle = savedIgHandle,
      remoteInstagramUrl = remoteConfig.socialLinks.instagram,
      onSaveIgHandle = { handle -> viewModel.setShareCardIgHandle(handle) },
      onDismiss = { shareCardNote = null },
      onMessage = { msg -> toastController.showToast(msg, emptyList(), 2600L) }
    )
  }

  val drawerTelegramUrl = remoteConfig.remoteControls.telegramUrl.ifBlank {
    remoteConfig.socialLinks.telegram.ifBlank { remoteConfig.telegramPopup.telegramUrl }
  }
  val drawerInstagramUrl = remoteConfig.remoteControls.instagramUrl.ifBlank {
    remoteConfig.socialLinks.instagram.ifBlank {
      drawerPinnedLinks.firstOrNull { it.url.contains("instagram", ignoreCase = true) }?.url.orEmpty()
    }
  }
  val drawerGithubUrl = remoteConfig.remoteControls.githubUrl.ifBlank {
    remoteConfig.socialLinks.githubRepo.ifBlank { com.example.data.SocialLinksConfig.DEFAULT_GITHUB_REPO }
  }

  HomeNavigationDrawer(
    drawerState = drawerState,
    currentDrawerScreen = currentDrawerScreen,
    selectedLabelFilter = selectedLabelFilter,
    allLabels = allLabels,
    linksCount = linksCount,
    isLinksSelected = currentDrawerScreen == "links" || selectedCategory == NoteSmartCategory.LINKS,
    telegramUrl = drawerTelegramUrl,
    instagramUrl = drawerInstagramUrl,
    githubUrl = drawerGithubUrl,
    pcWorkspaceEnabled = pcWorkspaceEnabled,
    onSelectNotes = {
      selectedCategory = NoteSmartCategory.ALL
      selectedLinkPlatform = LinkPlatformFilter.ALL
      viewModel.setDrawerScreen("notes", null)
      scope.launch { drawerState.close() }
    },
    onSelectReminders = {
      selectedCategory = NoteSmartCategory.ALL
      selectedLinkPlatform = LinkPlatformFilter.ALL
      viewModel.setDrawerScreen("reminders", null)
      scope.launch { drawerState.close() }
    },
    onSelectLinks = {
      selectedCategory = NoteSmartCategory.ALL
      selectedLinkPlatform = LinkPlatformFilter.ALL
      viewModel.setDrawerScreen("links", null)
      scope.launch { drawerState.close() }
    },
    onSelectLabel = { label ->
      selectedCategory = NoteSmartCategory.ALL
      selectedLinkPlatform = LinkPlatformFilter.ALL
      viewModel.setDrawerScreen("labels", label)
      scope.launch { drawerState.close() }
    },
    onOpenArchive = {
      scope.launch { drawerState.close() }
      onOpenArchive()
    },
    onOpenTrash = {
      scope.launch { drawerState.close() }
      onOpenTrash()
    },
    onOpenSettings = {
      scope.launch { drawerState.close() }
      onOpenSettings()
    },
    onOpenAboutSupport = {
      scope.launch { drawerState.close() }
      onOpenAboutSupport()
    },
    onOpenPromoUrl = { url ->
      scope.launch { drawerState.close() }
      openSafeExternalUrl(context, url)
    },
    isPcWorkspaceActive = pcWorkspaceEnabled && pcWorkspaceState.isRunning,
    onOpenPcWorkspace = {
      scope.launch { drawerState.close() }
      onOpenPcWorkspaceStream()
    }
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.bg)
        .applyAntiOverlayProtection(areHiddenUnlocked)
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        HomeTopHeader(
          context = context,
          selectedNotes = filtered.selectedNotes,
          selectedIds = selectedIds,
          allVisibleNotes = filtered.allVisibleNotes,
          enableSharing = effectiveEnableSharing,
          searchQuery = searchQuery,
          sortOrder = sortOrder,
          isDarkTheme = isDarkTheme,
          reduceMotion = reduceMotion,
          effectiveTopPadding = 12.dp,
          onClearSelection = { viewModel.clearSelection() },
          onTogglePin = { pinned ->
            val editable = filtered.selectedNotes.filterNot {
              isReceivedProtectedNote(it, NoteExtrasCodec.decode(it.checklistJson))
            }
            if (editable.isNotEmpty()) {
              viewModel.setNotesPinned(editable, pinned)
            }
            viewModel.clearSelection()
          },
          onOpenReminder = { showSelectionReminderDialog = true },
          onOpenColorPicker = { showSelectionColorDialog = true },
          onOpenLabelManager = { showSelectionLabelDialog = true },
          onSelectAll = { ids -> viewModel.selectAllNotes(ids) },
          onArchive = { notes ->
            val archivable = notes.filterNot {
              isReceivedProtectedNote(it, NoteExtrasCodec.decode(it.checklistJson))
            }
            if (archivable.isNotEmpty()) {
              handleSelectionArchive(viewModel, archivable) { msg, archived ->
                toastController.showToast(msg, archived, 5000L)
              }
            } else {
              viewModel.clearSelection()
            }
          },
          onDelete = { notes ->
            handleSelectionDelete(viewModel, notes) { msg ->
              toastController.showToast(msg, emptyList(), 2600L)
            }
          },
          onMakeCopy = { notes ->
            if (notes.none { isReceivedProtectedNote(it, NoteExtrasCodec.decode(it.checklistJson)) }) {
              handleSelectionCopy(viewModel, notes) { msg ->
                toastController.showToast(msg, emptyList(), 2600L)
              }
            } else {
              viewModel.clearSelection()
            }
          },
          onCopyAllText = { notes ->
            if (notes.none { isReceivedProtectedNote(it, NoteExtrasCodec.decode(it.checklistJson)) }) {
              handleSelectionCopyText(context, viewModel, notes) { msg ->
                toastController.showToast(msg, emptyList(), 2600L)
              }
            } else {
              viewModel.clearSelection()
            }
          },
          onShare = { notes ->
            if (notes.any { isReceivedProtectedNote(it, NoteExtrasCodec.decode(it.checklistJson)) }) {
              viewModel.clearSelection()
            } else if (notes.size == 1) {
              viewModel.clearSelection()
              shareSheetNote = notes.first()
            } else {
              handleSelectionShare(context, viewModel, notes)
            }
          },
          onOpenDrawer = { scope.launch { drawerState.open() } },
          onSearchQueryChange = { viewModel.setSearchQuery(it) },
          onSubmitSearch = { viewModel.submitSearch() },
          onSelectSort = { viewModel.setSortOrder(it) },
          onToggleTheme = onToggleTheme,
          isPcWorkspaceActive = pcWorkspaceState.isRunning,
          showTransferIcon = showTransferIconOnHome,
          onOpenTransferHub = { showTransferHub = true },
          onDoubleTapImportVeil = {
            viewModel.setExternalPickerActive(true)
            veilFilePickerLauncher.launch(arrayOf("*/*"))
          },
          onHoldOpenQrScanner = {
            if (remoteConfig.remoteControls.qrScannerEnabled) {
              showQrScanner = true
            } else {
              showTransferHub = true
            }
          }
        )

        val crossfadeMs = if (reduceMotion) 0 else 180
        val filterBarMode = when {
          isLoading -> "none"
          currentDrawerScreen == "links" -> "links"
          showTopFilterTabs -> "pills"
          else -> "none"
        }
        AnimatedContent(
          targetState = filterBarMode,
          transitionSpec = {
            if (crossfadeMs == 0) {
              EnterTransition.None.togetherWith(ExitTransition.None)
            } else {
              (fadeIn(tween(crossfadeMs, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(crossfadeMs, easing = FastOutSlowInEasing)) { it / 20 })
                .togetherWith(
                  fadeOut(tween(crossfadeMs, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(tween(crossfadeMs, easing = FastOutSlowInEasing)) { -it / 20 }
                )
            }
          },
          label = "home_filter_bar_transition"
        ) { mode ->
          when (mode) {
            "pills" -> {
              DraggableFilterPillsBar(
                orderedPills = orderedFilterPills,
                persistedOrder = filterPillOrder,
                selectedCategory = if (currentDrawerScreen == "labels" && selectedLabelFilter != null) {
                  NoteSmartCategory.ALL
                } else {
                  selectedCategory
                },
                selectedLabel = if (currentDrawerScreen == "labels") selectedLabelFilter else null,
                onSelectCategory = { cat ->
                  selectedCategory = cat
                  if (currentDrawerScreen == "labels") {
                    viewModel.setDrawerScreen("notes", null)
                  }
                },
                onSelectLabel = { label ->
                  if (label.isNullOrBlank()) {
                    viewModel.setDrawerScreen("notes", null)
                  } else {
                    selectedCategory = NoteSmartCategory.ALL
                    viewModel.setDrawerScreen("labels", label)
                  }
                },
                onReorderPills = { reordered ->
                  viewModel.setFilterPillOrder(reordered)
                },
                modifier = Modifier.padding(bottom = 8.dp)
              )
            }
            "links" -> {
              LinkPlatformFilterRow(
                selectedPlatform = selectedLinkPlatform,
                onSelectPlatform = { selectedLinkPlatform = it },
                modifier = Modifier.padding(bottom = 8.dp)
              )
            }
            else -> Box(modifier = Modifier.fillMaxWidth())
          }
        }

        if (!isLoading) {
          HomeBanners(
            selectedIdsEmpty = true,
            remoteConfig = remoteConfig,
            activeNotesCount = activeNotes.size,
            totalNotesCreated = totalNotesCreated,
            dismissedAnnouncementHash = dismissedAnnouncementHash,
            dismissedPromoId = dismissedPromoId,
            starNudgeDismissed = starNudgeDismissed,
            giftProMilestoneDismissed = giftProMilestoneDismissed,
            currentDrawerScreen = currentDrawerScreen,
            selectedLabelFilter = selectedLabelFilter,
            reduceMotion = reduceMotion,
            onDismissAnnouncement = { viewModel.dismissAnnouncement(it) },
            onDismissPromoCard = { viewModel.dismissPromoCard(it) },
            onDismissGiftProMilestone = { viewModel.dismissGiftProMilestone() },
            onDismissStarNudge = { viewModel.dismissStarNudge() },
            onClearLabelFilter = { viewModel.clearLabelFilter() }
          )
        }

        val tabStateKey = Pair(currentDrawerScreen, selectedCategory)
        AnimatedContent(
          targetState = tabStateKey,
          transitionSpec = {
            if (crossfadeMs == 0) {
              EnterTransition.None.togetherWith(ExitTransition.None)
            } else {
              (fadeIn(tween(crossfadeMs, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(crossfadeMs, easing = FastOutSlowInEasing)) { it / 24 })
                .togetherWith(
                  fadeOut(tween(crossfadeMs, easing = FastOutSlowInEasing)) +
                    slideOutHorizontally(tween(crossfadeMs, easing = FastOutSlowInEasing)) { -it / 24 }
                )
            }
          },
          modifier = Modifier.weight(1f),
          label = "home_tab_transition"
        ) { (drawerKey, categoryKey) ->
          when {
            isLoading && !hasAnythingToShow -> {
              Box(modifier = Modifier.fillMaxSize())
            }
            !hasAnythingToShow -> {
              Box(
                modifier = Modifier
                  .fillMaxSize()
                  .padding(bottom = 110.dp),
                contentAlignment = Alignment.Center
              ) {
                Column(
                  horizontalAlignment = Alignment.CenterHorizontally,
                  verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                  if (drawerKey == "reminders") {
                    VeilIcons.Bell(tint = colors.muted.copy(alpha = 0.5f), size = 40.dp)
                    Text("No upcoming reminders", style = MaterialTheme.typography.bodyLarge, color = colors.muted)
                  } else if (drawerKey == "links") {
                    VeilIcons.LinkOutline(tint = colors.muted.copy(alpha = 0.5f), size = 40.dp)
                    Text(
                      text = if (selectedLinkPlatform != LinkPlatformFilter.ALL) {
                        "No ${selectedLinkPlatform.label.lowercase()} links yet"
                      } else {
                        "No saved links yet"
                      },
                      style = MaterialTheme.typography.bodyLarge,
                      color = colors.muted
                    )
                  } else {
                    VeilIcons.NoteDoc(tint = colors.muted.copy(alpha = 0.5f), size = 40.dp)
                    Text(
                      text = when {
                        searchQuery.isNotEmpty() -> "No matching notes"
                        categoryKey == NoteSmartCategory.RECEIVED -> "No received notes yet"
                        categoryKey == NoteSmartCategory.LINKS && selectedLinkPlatform != LinkPlatformFilter.ALL ->
                          "No ${selectedLinkPlatform.label.lowercase()} links yet"
                        categoryKey != NoteSmartCategory.ALL ->
                          "No ${categoryKey.label.lowercase()} notes yet"
                        else -> "Your notes appear here"
                      },
                      style = MaterialTheme.typography.bodyLarge,
                      color = colors.muted
                    )
                  }
                }
              }
            }
            else -> {
              HomeNotesGrid(
                isGridView = isGridView,
                sortOrder = sortOrder,
                reduceMotion = reduceMotion,
                moveTickedToBottom = moveTickedToBottom,
                selfDestructEnabled = proFeatures.selfDestructEnabled,
                smartLinkSaverEnabled = proFeatures.smartLinkSaverEnabled,
                swipeToArchive = swipeToArchive,
                showNotePills = showNotePills,
                showLockIconOnLockedCards = showLockIconOnLockedCards,
                selectedIds = selectedIds,
                contextualNoteId = contextualNoteId,
                areHiddenUnlocked = areHiddenUnlocked,
                filteredHiddenNotes = filtered.filteredHiddenNotes,
                pinnedNotes = filtered.pinnedNotes,
                otherNotes = filtered.otherNotes,
                topPinnedLinks = topPinnedLinks,
                bottomPinnedLinks = bottomPinnedLinks,
                onOpenPinnedLinkDetail = { pinned -> onPinnedLinkClick(pinned) },
                onDismissPinnedLink = { linkId -> viewModel.dismissPinnedLink(linkId) },
                onNoteClick = { clickedId ->
                  contextualNoteId = null
                  val clickedNote = (activeNotes + hiddenNotes + reminderNotes).firstOrNull { it.id == clickedId }
                  val clickedExtras = clickedNote?.let { NoteExtrasCodec.decode(it.checklistJson) }
                  val isLocked = clickedExtras?.isBiometricLocked == true
                  val isLinkCard = clickedNote?.isEffectiveLinkCard(clickedExtras) == true
                  NoteBiometricHelper.openNoteWithBiometricGate(
                    context = context,
                    isLocked = isLocked,
                    title = clickedNote?.title.orEmpty(),
                    onUnlocked = {
                      if (isLinkCard) onLinkClick(clickedId) else onNoteClick(clickedId)
                    },
                    onError = { msg -> toastController.showToast(msg, emptyList(), 3000L) }
                  )
                },
                onOpenLink = { url ->
                  runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                  }.onFailure {
                    toastController.showToast("Could not open link", emptyList(), 2200L)
                  }
                },
                onCopyLink = { url ->
                  val isSensitiveContext = areHiddenUnlocked || selectedCategory == NoteSmartCategory.RECEIVED
                  NoteImageHelper.copyTextToClipboard(context, "Veil Link", url, isSensitive = isSensitiveContext)
                  toastController.showToast("Link copied", emptyList(), 2000L)
                },
                onToggleNoteSelection = { viewModel.toggleNoteSelection(it) },
                onSelectNote = {
                  contextualNoteId = null
                  viewModel.selectNote(it)
                },
                onClearSelection = { viewModel.clearSelection() },
                onOpenContextualNote = { id -> contextualNoteId = id },
                onDismissContextualNote = { contextualNoteId = null },
                onTogglePinNote = { note ->
                  if (!isReceivedProtectedNote(note, NoteExtrasCodec.decode(note.checklistJson))) {
                    viewModel.togglePin(note)
                    toastController.showToast(if (note.isPinned) "Unpinned" else "Pinned", emptyList(), 2000L)
                  }
                },
                onChangeNoteColor = { note, colorKey ->
                  if (!isReceivedProtectedNote(note, NoteExtrasCodec.decode(note.checklistJson))) {
                    viewModel.updateNotesStyle(listOf(note), color = colorKey, pattern = null)
                  }
                },
                onArchiveNote = { note ->
                  if (!isReceivedProtectedNote(note, NoteExtrasCodec.decode(note.checklistJson))) {
                    viewModel.archiveNote(note)
                    toastController.showToast("Archived", listOf(note), 5000L)
                  }
                },
                onDeleteNote = { note ->
                  viewModel.trashNote(note)
                  toastController.showToast("Moved to Trash", emptyList(), 2600L)
                },
                onReorderCustomNotes = { ids -> viewModel.updateCustomNoteOrder(ids) },
                modifier = Modifier
                  .fillMaxSize()
                  .nestedScroll(scrollHideConnection)
              )
            }
          }
        }
      }

      val currentToast = toastController.getToastState()
      ArchiveUndoToast(
        visible = currentToast != null,
        toastKey = currentToast?.key ?: 0L,
        message = currentToast?.message.orEmpty(),
        showUndo = currentToast?.showUndo == true,
        onUndo = {
          val toRestore = currentToast?.archivedNotes.orEmpty()
          toRestore.forEach { n -> viewModel.unarchiveNote(n, restorePinned = n.isPinned) }
          toastController.dismissToast()
        },
        modifier = Modifier
          .align(Alignment.BottomCenter)
          .navigationBarsPadding()
          .padding(bottom = 92.dp)
      )

      if (selectedIds.isEmpty()) {
        VeilBottomBar(
          showFloatingPill = isFloatingPillVisible,
          isLinksMode = isLinksViewActive,
          drawingEnabled = remoteConfig.remoteControls.drawingEnabled,
          onChecklistClick = { onCreateNoteWithMode("checklist") },
          onDrawClick = { onCreateNoteWithMode("draw") },
          onVoiceClick = { onCreateNoteWithMode("voice") },
          onCameraClick = { onCreateNoteWithMode("camera") },
          onCreateNote = {
            if (isLinksViewActive) {
              showSaveLinkSheet = true
            } else {
              onCreateNoteWithMode("text")
            }
          },
          modifier = Modifier.align(Alignment.BottomCenter)
        )
      }

      if (showSaveLinkSheet) {
        SaveLinkSheet(
          hasStealthVaultPassword = secretPasswordHash.isNotEmpty(),
          intentTags = quickIntentTags,
          onDismiss = { showSaveLinkSheet = false },
          onSaveLink = { rawUrl, reason, intentTag, saveToVault ->
            showSaveLinkSheet = false
            viewModel.saveQuickLinkNote(
              rawUrl = rawUrl,
              reasonNote = reason,
              intentTag = intentTag,
              saveToVault = saveToVault
            ) { savedOk ->
              if (savedOk) {
                val msg = if (saveToVault) "Saved link to Stealth Vault" else "Link saved"
                toastController.showToast(msg, emptyList(), 2400L)
              } else {
                toastController.showToast("Enter a valid link URL", emptyList(), 2400L)
              }
            }
          }
        )
      }

      AnimatedVisibility(
        visible = showQrScanner,
        enter = fadeIn(tween(if (reduceMotion) 0 else 180)) +
          scaleIn(initialScale = 0.96f, animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f)),
        exit = fadeOut(tween(if (reduceMotion) 0 else 150))
      ) {
        QrScannerScreen(
          onQrScanned = { raw ->
            showQrScanner = false
            VeilShareManager.decodeQrPayload(raw)
              .onSuccess { imported ->
                handleDecodedImport(imported, "Scanned QR note")
              }
              .onFailure { err ->
                toastController.showToast(err.message ?: "Unrecognized QR code", emptyList(), 2600L)
              }
          },
          onPickGalleryImage = { uri ->
            scope.launch {
              VeilShareManager.decodeQrFromImageUri(context, uri)
                .onSuccess { imported ->
                  showQrScanner = false
                  handleDecodedImport(imported, "Scanned QR note")
                }
                .onFailure { err ->
                  toastController.showToast(err.message ?: "No QR code found in image", emptyList(), 2600L)
                }
            }
          },
          onClose = { showQrScanner = false }
        )
      }
    }
  }
}
