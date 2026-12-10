package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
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
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.data.LinkPlatformFilter
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.isEffectiveLinkCard
import com.example.ui.components.ArchiveUndoToast
import com.example.ui.components.HomeShimmerSkeletonGrid
import com.example.ui.components.LinkPlatformFilterRow
import com.example.ui.components.NoteBiometricHelper
import com.example.ui.components.NoteSmartCategory
import com.example.ui.components.SaveLinkSheet
import com.example.ui.components.SmartCategoryFilterRow
import com.example.ui.components.VeilIcons
import com.example.ui.components.openSafeExternalUrl
import com.example.share.VeilShareManager
import com.example.ui.NoteShareSheet
import com.example.ui.TransferHubSheet
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
  viewModel: VeilViewModel,
  isDarkTheme: Boolean,
  onToggleTheme: (Offset) -> Unit,
  onNoteClick: (Long) -> Unit,
  onLinkClick: (Long) -> Unit = onNoteClick,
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

  var contextualNoteId by remember { mutableStateOf<Long?>(null) }
  var showTransferHub by remember { mutableStateOf(false) }
  var showSaveLinkSheet by remember { mutableStateOf(false) }
  var shareSheetNote by remember { mutableStateOf<NoteEntity?>(null) }
  var pendingLockedImportNote by remember { mutableStateOf<Pair<NoteEntity, String>?>(null) }
  val quickIntentTags by viewModel.quickIntentTags.collectAsState()

  LaunchedEffect(Unit) { viewModel.clearSelection() }
  LaunchedEffect(selectedIds, sortOrder, searchQuery, currentDrawerScreen) {
    if (selectedIds.isNotEmpty()) {
      contextualNoteId = null
    }
  }
  LaunchedEffect(sortOrder, searchQuery, currentDrawerScreen) {
    contextualNoteId = null
  }
  BackHandler(enabled = contextualNoteId != null) { contextualNoteId = null }
  BackHandler(enabled = selectedIds.isNotEmpty() && contextualNoteId == null) { viewModel.clearSelection() }

  var selectedCategory by remember { mutableStateOf(NoteSmartCategory.ALL) }
  var selectedLinkPlatform by remember { mutableStateOf(LinkPlatformFilter.ALL) }

  LaunchedEffect(selectedCategory, currentDrawerScreen) {
    contextualNoteId = null
    if (currentDrawerScreen != "links" && selectedLinkPlatform != LinkPlatformFilter.ALL) {
      selectedLinkPlatform = LinkPlatformFilter.ALL
    }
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
    toastController.showToast("Note imported & opened", emptyList(), 2600L)
  }

  fun handleDecodedImport(imported: NoteEntity, @Suppress("UNUSED_PARAMETER") successToast: String) {
    val isLockedImport = imported.isHidden || NoteExtrasCodec.decode(imported.checklistJson).isBiometricLocked
    if (isLockedImport && secretPasswordHash.isEmpty()) {
      pendingLockedImportNote = imported to "Note imported & opened"
    } else {
      viewModel.importSharedNote(imported) { noteId ->
        if (isLockedImport) {
          NoteBiometricHelper.openNoteWithBiometricGate(
            context = context,
            isLocked = true,
            title = imported.title,
            onUnlocked = { openImportedFromHub(noteId, imported) },
            onError = { toastController.showToast("Saved private note into Stealth Vault", emptyList(), 2800L) }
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

  val veilFilePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val result = withContext(Dispatchers.IO) {
          VeilShareManager.importNoteFromVeilUri(context, uri)
        }
        result.onSuccess { imported ->
          handleDecodedImport(imported, "Imported .veil note")
        }.onFailure { err ->
          toastController.showToast(err.message ?: "Invalid or unsafe .veil file", emptyList(), 2800L)
        }
      }
    }
  }

  val galleryQrPickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val scanResult = withContext(Dispatchers.Default) {
          VeilShareManager.decodeQrFromImageUri(context, uri)
        }
        scanResult.onSuccess { raw ->
          VeilShareManager.decodeQrPayload(raw).onSuccess { imported ->
            handleDecodedImport(imported, "Imported note from QR image")
          }.onFailure { err ->
            toastController.showToast(err.message ?: "Could not decode QR note", emptyList(), 2800L)
          }
        }.onFailure { err ->
          toastController.showToast(err.message ?: "No QR code found in selected image", emptyList(), 2800L)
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

  val hasMatchingCategories = remember(filtered.smartCategoryCounts) {
    filtered.smartCategoryCounts.any { (cat, count) -> cat != NoteSmartCategory.ALL && count > 0 }
  }
  LaunchedEffect(selectedCategory, filtered.smartCategoryCounts) {
    if (selectedCategory != NoteSmartCategory.ALL && (filtered.smartCategoryCounts[selectedCategory] ?: 0) == 0) {
      selectedCategory = NoteSmartCategory.ALL
    }
  }

  val hasAnythingToShow =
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
    onToggleLabel = { notes, lbl -> viewModel.toggleLabelForNotes(notes, lbl) },
    onClearSelection = { viewModel.clearSelection() },
    onShowToast = { msg -> toastController.showToast(msg, emptyList(), 2600L) }
  )

  pendingLockedImportNote?.let { (lockedNote, lockedToast) ->
    SecretPasswordDialog(
      hasExistingPassword = false,
      onVerifyOldPassword = { false },
      onDismiss = { pendingLockedImportNote = null },
      onSave = { newPin ->
        viewModel.setSecretPassword(newPin)
        pendingLockedImportNote = null
        viewModel.importSharedNote(lockedNote) { noteId ->
          openImportedFromHub(noteId, lockedNote)
        }
      }
    )
  }

  if (showTransferHub) {
    TransferHubSheet(
      workspaceState = pcWorkspaceState,
      onToggleWorkspace = { enabled ->
        if (enabled) viewModel.startPcWorkspace() else viewModel.stopPcWorkspace()
      },
      onOpenWorkspaceStream = onOpenPcWorkspaceStream,
      onScanQrNote = {
        VeilShareManager.scanQrCode(
          context = context,
          onSuccess = { raw ->
            VeilShareManager.decodeQrPayload(raw).onSuccess { imported ->
              handleDecodedImport(imported, "Imported note from QR")
            }.onFailure { err ->
              toastController.showToast(err.message ?: "Could not decode QR note", emptyList(), 2800L)
            }
          },
          onError = { err ->
            toastController.showToast(err, emptyList(), 2800L)
          }
        )
      },
      onPickQrFromGallery = {
        galleryQrPickerLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      onImportVeilFile = {
        veilFilePickerLauncher.launch(arrayOf("*/*"))
      },
      onShowToast = { msg -> toastController.showToast(msg, emptyList(), 2400L) },
      onDismiss = { showTransferHub = false }
    )
  }

  shareSheetNote?.let { targetNote ->
    NoteShareSheet(
      note = targetNote,
      appDownloadUrl = remoteConfig.resolvedDownloadUrl(),
      onDismiss = { shareSheetNote = null },
      onMessage = { msg -> toastController.showToast(msg, emptyList(), 2600L) }
    )
  }

  HomeNavigationDrawer(
    drawerState = drawerState,
    currentDrawerScreen = currentDrawerScreen,
    selectedLabelFilter = selectedLabelFilter,
    allLabels = allLabels,
    linksCount = linksCount,
    isLinksSelected = currentDrawerScreen == "links" || selectedCategory == NoteSmartCategory.LINKS,
    promoCard = remoteConfig.promoCard,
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
    isPcWorkspaceActive = pcWorkspaceState.isRunning,
    onOpenPcWorkspace = {
      scope.launch { drawerState.close() }
      showTransferHub = true
    }
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.bg)
    ) {
      Column(modifier = Modifier.fillMaxSize()) {
        val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 12.dp else 56.dp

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
          effectiveTopPadding = effectiveTopPadding,
          onClearSelection = { viewModel.clearSelection() },
          onTogglePin = { pinned ->
            viewModel.setNotesPinned(filtered.selectedNotes, pinned)
            viewModel.clearSelection()
          },
          onOpenReminder = { showSelectionReminderDialog = true },
          onOpenColorPicker = { showSelectionColorDialog = true },
          onOpenLabelManager = { showSelectionLabelDialog = true },
          onSelectAll = { ids -> viewModel.selectAllNotes(ids) },
          onArchive = { notes ->
            handleSelectionArchive(viewModel, notes) { msg, archived ->
              toastController.showToast(msg, archived, 5000L)
            }
          },
          onDelete = { notes ->
            handleSelectionDelete(viewModel, notes) { msg ->
              toastController.showToast(msg, emptyList(), 2600L)
            }
          },
          onMakeCopy = { notes ->
            handleSelectionCopy(viewModel, notes) { msg ->
              toastController.showToast(msg, emptyList(), 2600L)
            }
          },
          onCopyAllText = { notes ->
            handleSelectionCopyText(context, viewModel, notes) { msg ->
              toastController.showToast(msg, emptyList(), 2600L)
            }
          },
          onShare = { notes ->
            if (notes.size == 1) {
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
          onOpenTransferHub = { showTransferHub = true }
        )

        AnimatedVisibility(
          visible = showTopFilterTabs && currentDrawerScreen != "links" && !isLoading && hasMatchingCategories,
          enter = fadeIn(tween(if (reduceMotion) 0 else 200, easing = VeilEasing)) +
            expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)) +
            slideInVertically(tween(if (reduceMotion) 0 else 200, easing = VeilEasing)) { -it / 4 },
          exit = fadeOut(tween(if (reduceMotion) 0 else 150)) +
            shrinkVertically(tween(if (reduceMotion) 0 else 160)) +
            slideOutVertically(tween(if (reduceMotion) 0 else 150)) { -it / 4 }
        ) {
          SmartCategoryFilterRow(
            selectedCategory = selectedCategory,
            counts = filtered.smartCategoryCounts,
            onSelectCategory = { selectedCategory = it },
            modifier = Modifier.padding(bottom = 8.dp)
          )
        }

        // Show platform filter chips ONLY when opened from Navigation Drawer (single-row pills on Home)
        AnimatedVisibility(
          visible = !isLoading && currentDrawerScreen == "links",
          enter = fadeIn(tween(if (reduceMotion) 0 else 180, easing = VeilEasing)) +
            expandVertically(spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)),
          exit = fadeOut(tween(if (reduceMotion) 0 else 140)) +
            shrinkVertically(tween(if (reduceMotion) 0 else 150))
        ) {
          LinkPlatformFilterRow(
            selectedPlatform = selectedLinkPlatform,
            onSelectPlatform = { selectedLinkPlatform = it },
            modifier = Modifier.padding(bottom = 8.dp)
          )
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

        val tabStateKey = Triple(isLoading, currentDrawerScreen, selectedCategory)
        AnimatedContent(
          targetState = tabStateKey,
          transitionSpec = {
            val dur = if (reduceMotion) 0 else 200
            (fadeIn(tween(dur, easing = VeilEasing)) +
              scaleIn(initialScale = 0.985f, animationSpec = tween(dur, easing = VeilEasing)))
              .togetherWith(fadeOut(tween(if (reduceMotion) 0 else 140, easing = VeilEasing)))
          },
          modifier = Modifier.weight(1f),
          label = "home_tab_transition"
        ) { (loadingState, drawerKey, categoryKey) ->
          when {
            loadingState -> {
              HomeShimmerSkeletonGrid(
                isGridView = isGridView,
                reduceMotion = reduceMotion,
                modifier = Modifier.fillMaxSize()
              )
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
                  val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                  cm?.setPrimaryClip(ClipData.newPlainText("Veil Link", url))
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
                  viewModel.togglePin(note)
                  toastController.showToast(if (note.isPinned) "Unpinned" else "Pinned", emptyList(), 2000L)
                },
                onChangeNoteColor = { note, colorKey ->
                  viewModel.updateNotesStyle(listOf(note), color = colorKey, pattern = null)
                },
                onArchiveNote = { note ->
                  viewModel.archiveNote(note)
                  toastController.showToast("Archived", listOf(note), 5000L)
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

      val isLinksViewActive = currentDrawerScreen == "links" ||
        (showTopFilterTabs && selectedCategory == NoteSmartCategory.LINKS)
      if (selectedIds.isEmpty()) {
        VeilBottomBar(
          showFloatingPill = isFloatingPillVisible,
          isLinksMode = isLinksViewActive,
          onChecklistClick = { onCreateNoteWithMode("checklist") },
          onDrawClick = { onCreateNoteWithMode("draw") },
          onVoiceClick = { onCreateNoteWithMode("voice") },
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
    }
  }
}
