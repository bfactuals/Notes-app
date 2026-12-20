package com.example.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.backup.CryptoVaultManager
import com.example.data.AppIntegrityGuard
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteReminderScheduler
import com.example.data.NoteRepository
import com.example.data.ProFeaturesConfig
import com.example.data.StickyNoteNotificationHelper
import com.example.data.RemoteConfig
import com.example.data.RemoteConfigRepository
import com.example.data.RemoteVersionInfo
import com.example.data.UpdateDownloadState
import android.net.Uri
import com.example.data.NoteExtrasData
import com.example.data.NoteImageHelper
import com.example.data.BackupPreferences
import com.example.data.DriveBackupConfigState
import com.example.data.ProUnlockManager
import com.example.data.SmartLinkUtils
import com.example.data.TelegramPopupConfig
import com.example.data.VeilDatabase
import com.example.data.VeilPreferences
import com.example.share.VeilPackageCodec
import com.example.workspace.PcWorkspaceServer
import com.example.workspace.PcWorkspaceState
import com.example.workspace.WorkspaceStreamMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.withLock

class VeilViewModel(application: Application) : AndroidViewModel(application) {
  companion object {
    private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L
    private const val SELF_DESTRUCT_CHECK_INTERVAL_MS = 5_000L
  }

  private val integrityTrustedOnLaunch: Boolean

  init {
    CryptoVaultManager.initAppContext(application)
    ProUnlockManager.init(application)
    integrityTrustedOnLaunch = AppIntegrityGuard.verifyAppIntegrity(application).isTrusted
    NoteReminderScheduler.ensureNotificationChannel(application)
    StickyNoteNotificationHelper.ensureChannel(application)
  }

  private val db = VeilDatabase.getDatabase(application)
  internal val repository: NoteRepository = NoteRepository(db.noteDao())
  internal val preferences: VeilPreferences = VeilPreferences(application)
  internal val backupPreferences: BackupPreferences = BackupPreferences(application)
  internal val remoteConfigRepository: RemoteConfigRepository = RemoteConfigRepository(preferences)
  internal var updateDownloadJob: Job? = null
  private val importMutex = kotlinx.coroutines.sync.Mutex()
  private val pcWorkspaceServer: PcWorkspaceServer by lazy {
    PcWorkspaceServer(
      appContext = getApplication(),
      unlockedNotesProvider = { activeNotes.value },
      onSaveMessageToNote = { msg -> persistWorkspaceMessageAsNote(msg) }
    )
  }
  val pcWorkspaceState: StateFlow<PcWorkspaceState> get() = pcWorkspaceServer.state

  private val _hasRoomLoaded = MutableStateFlow(false)
  private val _hasSeededChecked = MutableStateFlow(false)
  private val _isAppIntegrityTrusted = MutableStateFlow(integrityTrustedOnLaunch)
  val isAppIntegrityTrusted: StateFlow<Boolean> = _isAppIntegrityTrusted

  internal val _remoteConfig = MutableStateFlow(RemoteConfig())
  val remoteConfig: StateFlow<RemoteConfig> = _remoteConfig

  internal val _proCelebrationEvent = MutableStateFlow(0)
  val proCelebrationEvent: StateFlow<Int> = _proCelebrationEvent

  internal val _isRefreshingConfig = MutableStateFlow(false)
  val isRefreshingConfig: StateFlow<Boolean> = _isRefreshingConfig

  internal val _remoteVersionInfo = MutableStateFlow<RemoteVersionInfo?>(null)
  val remoteVersionInfo: StateFlow<RemoteVersionInfo?> = _remoteVersionInfo

  internal val _availableUpdate = MutableStateFlow<RemoteVersionInfo?>(null)
  val availableUpdate: StateFlow<RemoteVersionInfo?> = _availableUpdate

  internal val _isMandatoryUpdate = MutableStateFlow(false)
  val isMandatoryUpdate: StateFlow<Boolean> = _isMandatoryUpdate

  internal val _isOptionalUpdateDismissed = MutableStateFlow(false)
  val isOptionalUpdateDismissed: StateFlow<Boolean> = _isOptionalUpdateDismissed

  internal val _updateDownloadState = MutableStateFlow<UpdateDownloadState>(UpdateDownloadState.Idle)
  val updateDownloadState: StateFlow<UpdateDownloadState> = _updateDownloadState

  internal val _qrReachableMap = MutableStateFlow<Map<String, Boolean>>(emptyMap())
  val qrReachableMap: StateFlow<Map<String, Boolean>> = _qrReachableMap

  val isLoading: StateFlow<Boolean> = combine(
    _hasRoomLoaded,
    _hasSeededChecked
  ) { roomLoaded, seedChecked ->
    !roomLoaded || !seedChecked
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val activeNotes: StateFlow<List<NoteEntity>> = repository.activeNotes
    .onEach { _hasRoomLoaded.value = true }
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val hiddenNotes: StateFlow<List<NoteEntity>> = repository.hiddenNotes
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val archivedNotes: StateFlow<List<NoteEntity>> = repository.archivedNotes
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val trashedNotes: StateFlow<List<NoteEntity>> = repository.trashedNotes
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val reminderNotes: StateFlow<List<NoteEntity>> = repository.reminderNotes
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val themeMode: StateFlow<String> = preferences.themeMode
    .stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      VeilPreferences.readThemeModeSync(application)
    )

  val accentColor: StateFlow<String> = preferences.accentColor
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "indigo")

  val isIndigoSolid: StateFlow<Boolean> = preferences.isIndigoSolid
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val driveBackupConfig: StateFlow<DriveBackupConfigState> = backupPreferences.configState
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DriveBackupConfigState())

  val secretPasswordHash: StateFlow<String> = preferences.secretPasswordHash
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val isGridView: StateFlow<Boolean> = preferences.isGridView
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val defaultNoteColor: StateFlow<String> = preferences.defaultNoteColor
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "plain")

  val sortOrder: StateFlow<String> = preferences.sortOrder
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "custom")

  val customNoteOrder: StateFlow<List<Long>> = preferences.customNoteOrder
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val enableSharing: StateFlow<Boolean> = preferences.enableSharing
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val moveTickedToBottom: StateFlow<Boolean> = preferences.moveTickedToBottom
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val hapticFeedbackEnabled: StateFlow<Boolean> = preferences.hapticFeedbackEnabled
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val savedSignatureStrokes: StateFlow<List<com.example.data.DoodleStrokeData>> =
    preferences.savedSignatureStrokes
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val isReadModePaged: StateFlow<Boolean> = preferences.isReadModePaged
    .stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      VeilPreferences.readReadModePagedSync(application)
    )

  val customAboutLogoPath: StateFlow<String> = preferences.customAboutLogoPath
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val proFeatures: StateFlow<ProFeaturesConfig> = combine(
    preferences.proFeatures,
    _remoteConfig,
    ProUnlockManager.state
  ) { localPro, cfg, unlock ->
    if (unlock.isAnyProUnlocked || cfg.remoteControls.proFreeForAll) {
      localPro
    } else {
      ProFeaturesConfig()
    }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ProFeaturesConfig())

  val firstInstallTimeMs: StateFlow<Long> = preferences.firstInstallTimeMs
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

  val proGiftResolved: StateFlow<Boolean> = MutableStateFlow(true)

  val proGiftClaimed: StateFlow<Boolean> = combine(
    ProUnlockManager.state,
    _remoteConfig
  ) { unlock, cfg ->
    unlock.isAnyProUnlocked || cfg.remoteControls.proFreeForAll
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  fun redeemPromoCode(rawCode: String): Boolean {
    val ok = ProUnlockManager.verifyAndUnlockPromoCode(
      context = getApplication(),
      rawCode = rawCode,
      controls = _remoteConfig.value.remoteControls
    )
    if (ok) {
      viewModelScope.launch {
        preferences.ensureProToolsInitializedIfNeeded()
        _proCelebrationEvent.update { it + 1 }
      }
    }
    return ok
  }

  fun unlockAllProFromCreator() {
    ProUnlockManager.setCreatorProMode(getApplication(), true)
    viewModelScope.launch {
      preferences.ensureProToolsInitializedIfNeeded()
    }
  }

  fun triggerProCelebrationPreview() {
    _proCelebrationEvent.update { it + 1 }
  }

  fun restoreCreatorFadedScratches(onResult: (Int) -> Unit) {
    viewModelScope.launch(Dispatchers.IO) {
      val restored = com.example.data.CreatorScratchRestoreStore.restoreAllFadedScratches(
        getApplication<Application>(),
        repository
      )
      withContext(Dispatchers.Main) {
        onResult(restored)
      }
    }
  }

  val fontSize: StateFlow<String> = preferences.fontSize
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VeilPreferences.FONT_SIZE_MEDIUM)

  val fontStyle: StateFlow<String> = preferences.fontStyle
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), VeilPreferences.FONT_STYLE_SANS)

  val dismissedAnnouncementHash: StateFlow<String> = preferences.dismissedAnnouncementHash
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val totalNotesCreated: StateFlow<Int> = preferences.totalNotesCreated
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)

  val starNudgeDismissed: StateFlow<Boolean> = preferences.starNudgeDismissed
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val giftProMilestoneDismissed: StateFlow<Boolean> = preferences.giftProMilestoneDismissed
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val dismissedPromoId: StateFlow<String> = preferences.dismissedPromoId
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val dismissedTelegramPopupId: StateFlow<String> = preferences.dismissedTelegramPopupId
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val telegramPopupRemindAfterMs: StateFlow<Long> = preferences.telegramPopupRemindAfterMs
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0L)

  val joinedTelegramPopupId: StateFlow<String> = preferences.joinedTelegramPopupId
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val telegramMilestoneShownId: StateFlow<String> = preferences.telegramMilestoneShownId
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val dismissedPinnedLinkIds: StateFlow<Set<String>> = preferences.dismissedPinnedLinkIds
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

  val shareCardIgHandle: StateFlow<String> = preferences.shareCardIgHandle
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

  val showNotePills: StateFlow<Boolean> = preferences.showNotePills
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val showTopFilterTabs: StateFlow<Boolean> = preferences.showTopFilterTabs
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val allowScreenshotsInVault: StateFlow<Boolean> = preferences.allowScreenshotsInVault
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val filterPillOrder: StateFlow<List<String>> = preferences.filterPillOrder
    .stateIn(
      viewModelScope,
      SharingStarted.WhileSubscribed(5000),
      VeilPreferences.readFilterPillOrderSync(application)
    )

  val swipeToArchive: StateFlow<Boolean> = preferences.swipeToArchive
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val showTransferIconOnHome: StateFlow<Boolean> = preferences.showTransferIconOnHome
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val quickIntentChipsOnLinkShare: StateFlow<Boolean> = preferences.quickIntentChipsOnLinkShare
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

  val showLockIconOnLockedCards: StateFlow<Boolean> = preferences.showLockIconOnLockedCards
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val quickIntentTags: StateFlow<List<String>> = preferences.quickIntentTags
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), SmartLinkUtils.QUICK_INTENT_TAGS)

  val hdImageEnabled: StateFlow<Boolean> = preferences.hdImageEnabled
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  val recentWheelColors: StateFlow<List<Int>> = preferences.recentWheelColors
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val recentNoteTintColors: StateFlow<List<Int>> = preferences.recentNoteTintColors
    .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  val allLabels: StateFlow<List<String>> = combine(
    repository.activeNotes,
    repository.archivedNotes,
    preferences.savedLabels
  ) { active, archived, saved ->
    val fromNotes = (active + archived)
      .flatMap { it.labels.split(",") }
      .map { it.trim() }
      .filter { it.isNotEmpty() }
    (saved + fromNotes).distinct().sortedBy { it.lowercase() }
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

  private val _searchQuery = MutableStateFlow("")
  val searchQuery: StateFlow<String> = _searchQuery

  private val _areHiddenNotesRevealed = MutableStateFlow(false)
  val areHiddenNotesRevealed: StateFlow<Boolean> = _areHiddenNotesRevealed

  private val _isStealthEditorOpen = MutableStateFlow(false)
  private val _isReceivedTabActive = MutableStateFlow(false)
  private val _editorFlagSecureOverride = MutableStateFlow<Boolean?>(null)
  private val _protectedAutoLockTick = MutableStateFlow(0)
  val protectedAutoLockTick: StateFlow<Int> = _protectedAutoLockTick.asStateFlow()

  @Volatile var isExternalPickerActive: Boolean = false
    private set

  internal val _creatorBypassFlagSecure = MutableStateFlow(false)
  val creatorBypassFlagSecure: StateFlow<Boolean> = _creatorBypassFlagSecure.asStateFlow()

  internal val _previewUpdateDialog = MutableStateFlow<RemoteVersionInfo?>(null)
  val previewUpdateDialog: StateFlow<RemoteVersionInfo?> = _previewUpdateDialog.asStateFlow()

  internal val _previewTelegramPopup = MutableStateFlow<TelegramPopupConfig?>(null)
  val previewTelegramPopup: StateFlow<TelegramPopupConfig?> = _previewTelegramPopup.asStateFlow()

  private val baseStealthSessionActive = combine(
    _areHiddenNotesRevealed,
    _isReceivedTabActive,
    _editorFlagSecureOverride,
    _isStealthEditorOpen,
    allowScreenshotsInVault
  ) { vaultRevealed, receivedTab, editorOverride, legacyEditorSecured, allowVaultSs ->
    editorOverride ?: (receivedTab || (vaultRevealed && !allowVaultSs) || legacyEditorSecured)
  }

  val isStealthSessionActive: StateFlow<Boolean> = combine(
    baseStealthSessionActive,
    _creatorBypassFlagSecure
  ) { base, creatorBypass ->
    if (creatorBypass) false else base
  }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

  private val _currentDrawerScreen = MutableStateFlow("notes")
  val currentDrawerScreen: StateFlow<String> = _currentDrawerScreen

  private val _selectedLabelFilter = MutableStateFlow<String?>(null)
  val selectedLabelFilter: StateFlow<String?> = _selectedLabelFilter

  private val _selectedNoteIds = MutableStateFlow<Set<Long>>(emptySet())
  val selectedNoteIds: StateFlow<Set<Long>> = _selectedNoteIds

  private val _pendingIncomingVeilFile = MutableStateFlow<File?>(null)
  val pendingIncomingVeilFile: StateFlow<File?> = _pendingIncomingVeilFile.asStateFlow()

  init {
    viewModelScope.launch {
      preferences.ensureFirstInstallTimeRecorded()
      val cached = remoteConfigRepository.loadCachedConfig()
      _remoteConfig.value = cached
      evaluateVersionUpdate(cached.appUpdate.toRemoteVersionInfo(), reopenIfOptional = false)
      if (integrityTrustedOnLaunch) {
        refreshRemoteData(force = true)
      }
    }
    viewModelScope.launch {
      VeilWelcomeSeeder.seedWelcomeNoteIfFirstLaunch(repository, preferences)
      _hasSeededChecked.value = true
    }
    viewModelScope.launch {
      combine(ProUnlockManager.state, _remoteConfig) { unlock, cfg ->
        unlock.isAnyProUnlocked || cfg.remoteControls.proFreeForAll
      }.collect { unlocked ->
        if (unlocked) {
          preferences.ensureProToolsInitializedIfNeeded()
        }
      }
    }
    viewModelScope.launch(Dispatchers.IO) {
      if (preferences.proGiftClaimed.first()) {
        ProUnlockManager.grantLocalPromoUnlock(getApplication())
      }
    }
    runStartupMaintenance()
    startPeriodicSelfDestructWatcher()
  }

  fun enqueueIncomingVeilFile(file: File) {
    _pendingIncomingVeilFile.value = file
  }

  fun consumeIncomingVeilFile() {
    _pendingIncomingVeilFile.value = null
  }

  private fun runStartupMaintenance() {
    viewModelScope.launch(Dispatchers.IO) {
      migrateLegacyUrlOnlyNotesIfNeeded()
      purgeExpiredSelfDestructNotesNow()
      purgeExpiredTrashNotesNow()
    }
  }

  private suspend fun migrateLegacyUrlOnlyNotesIfNeeded() {
    if (preferences.hasMigratedLegacyLinks.first()) return
    val allNotes = repository.getAllNotesSnapshot()
    allNotes.forEach { note ->
      val extras = NoteExtrasCodec.decode(note.checklistJson)
      val legacyLink = SmartLinkUtils.detectLegacyUrlOnlyLink(note, extras)
      if (legacyLink != null) {
        val nextExtrasJson = NoteExtrasCodec.encode(extras.copy(savedLink = legacyLink))
        val nextTitle = legacyLink.reason.ifBlank { legacyLink.domain }
        repository.updateNote(
          note.copy(
            title = nextTitle,
            content = "",
            checklistJson = nextExtrasJson,
            isLinkCard = true,
            sourcePlatform = legacyLink.platformId,
            cleanUrl = legacyLink.cleanUrl,
            intentTag = note.intentTag.ifBlank { legacyLink.intentTag },
            reasonNote = note.reasonNote.ifBlank { legacyLink.reason }
          )
        )
      }
    }
    preferences.markLegacyLinksMigrated()
  }

  private fun startPeriodicSelfDestructWatcher() {
    viewModelScope.launch(Dispatchers.IO) {
      while (isActive) {
        delay(SELF_DESTRUCT_CHECK_INTERVAL_MS)
        purgeExpiredSelfDestructNotesNow()
      }
    }
  }

  fun onAppForegrounded() {
    viewModelScope.launch(Dispatchers.IO) {
      purgeExpiredSelfDestructNotesNow()
      purgeExpiredTrashNotesNow()
    }
    refreshRemoteData(force = false)
  }

  private suspend fun purgeExpiredSelfDestructNotesNow() {
    val now = System.currentTimeMillis()
    val allNotes = repository.getAllNotesSnapshot()
    allNotes.forEach { note ->
      val extras = NoteExtrasCodec.decode(note.checklistJson)
      if (extras.expiresAt > 0L && extras.expiresAt <= now) {
        NoteReminderScheduler.cancelReminder(getApplication(), note.id)
        repository.deleteNoteById(note.id)
      }
    }
  }

  internal suspend fun purgeExpiredTrashNotesNow() {
    val now = System.currentTimeMillis()
    val cutoff = now - THIRTY_DAYS_MS
    val allNotes = repository.getAllNotesSnapshot()
    allNotes.forEach { note ->
      if (note.isTrashed) {
        val extras = NoteExtrasCodec.decode(note.checklistJson)
        val trashedSince = if (extras.deletedAt > 0L) extras.deletedAt else note.updatedAt
        if (trashedSince in 1L..cutoff) {
          NoteReminderScheduler.cancelReminder(getApplication(), note.id)
          repository.deleteNoteById(note.id)
        }
      }
    }
  }

  internal fun triggerThemeSwitchShimmer() {
    // Theme colors animate smoothly via VeilThemeTokens without flashing skeleton loaders.
  }

  fun setSearchQuery(query: String) {
    _searchQuery.value = query
    if (query.isEmpty()) {
      _areHiddenNotesRevealed.value = false
    }
  }

  fun submitSearch() {
    val candidate = _searchQuery.value.trim()
    if (candidate.isEmpty()) {
      _areHiddenNotesRevealed.value = false
      return
    }
    viewModelScope.launch {
      val matched = preferences.verifySecretPassword(candidate)
      if (matched) {
        _areHiddenNotesRevealed.value = true
      }
    }
  }

  suspend fun verifyCurrentPassword(candidate: String): Boolean {
    return preferences.verifySecretPassword(candidate)
  }

  fun unlockHiddenVaultDirectly() {
    _areHiddenNotesRevealed.value = true
  }

  fun panicHide() {
    _areHiddenNotesRevealed.value = false
    _isStealthEditorOpen.value = false
    _editorFlagSecureOverride.value = null
    _searchQuery.value = ""
    CryptoVaultManager.wipeTempDecryptedVaultMedia(getApplication())
  }

  fun setExternalPickerActive(active: Boolean) {
    isExternalPickerActive = active
  }

  fun triggerProtectedAutoLock() {
    panicHide()
    _protectedAutoLockTick.update { it + 1 }
  }

  fun setStealthEditorOpen(open: Boolean) {
    _isStealthEditorOpen.value = open
  }

  fun setReceivedTabActive(active: Boolean) {
    _isReceivedTabActive.value = active
  }

  fun setEditorFlagSecureOverride(secured: Boolean?) {
    _editorFlagSecureOverride.value = secured
  }

  fun setDrawerScreen(screen: String, labelFilter: String? = null) {
    _currentDrawerScreen.value = screen
    _selectedLabelFilter.value = labelFilter
    _selectedNoteIds.value = emptySet()
  }

  fun clearLabelFilter() {
    _selectedLabelFilter.value = null
    if (_currentDrawerScreen.value == "labels") {
      _currentDrawerScreen.value = "notes"
    }
  }

  fun addGlobalLabel(label: String) {
    viewModelScope.launch {
      preferences.addSavedLabel(label)
    }
  }

  fun toggleNoteSelection(id: Long) {
    _selectedNoteIds.update { selected ->
      if (selected.contains(id)) selected - id else selected + id
    }
  }

  fun selectNote(id: Long) {
    _selectedNoteIds.update { selected -> selected + id }
  }

  fun selectAllNotes(ids: Collection<Long>) {
    if (ids.isEmpty()) return
    _selectedNoteIds.update { selected ->
      if (ids.all { selected.contains(it) }) emptySet() else ids.toSet()
    }
  }

  fun clearSelection() {
    _selectedNoteIds.value = emptySet()
  }

  fun startPcWorkspace() {
    if (!_remoteConfig.value.remoteControls.pcWorkspaceEnabled) return
    viewModelScope.launch(Dispatchers.IO) {
      pcWorkspaceServer.start()
    }
  }

  fun stopPcWorkspace() {
    viewModelScope.launch(Dispatchers.IO) {
      pcWorkspaceServer.stopAndWipe()
    }
  }

  fun sendPcWorkspaceText(text: String) {
    pcWorkspaceServer.sendMobileText(text)
  }

  fun sendPcWorkspaceImage(uri: Uri, onComplete: (Result<Unit>) -> Unit) {
    viewModelScope.launch {
      val result = withContext(Dispatchers.IO) {
        pcWorkspaceServer.sendMobileImageFromUri(uri)
      }
      onComplete(result)
    }
  }

  fun deletePcWorkspaceMessage(messageId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      pcWorkspaceServer.deleteMessage(messageId)
    }
  }

  fun savePcWorkspaceMessageAsNote(messageId: String) {
    viewModelScope.launch(Dispatchers.IO) {
      pcWorkspaceServer.saveMessageToNote(messageId)
    }
  }

  private fun persistWorkspaceMessageAsNote(msg: WorkspaceStreamMessage) {
    viewModelScope.launch(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val nextSort = repository.getMinSortOrder() - 1
      val defaultColor = preferences.defaultNoteColor.first()
      val savedImagePaths = mutableListOf<String>()
      val tmpPath = msg.imageFilePath
      if (tmpPath != null) {
        val srcFile = File(tmpPath)
        if (srcFile.exists()) {
          val destDir = File(getApplication<Application>().filesDir, "note_images").apply { mkdirs() }
          val ext = srcFile.extension.ifBlank { "jpg" }
          val destFile = File(destDir, "ws_${now}_${msg.id.take(6)}.$ext")
          runCatching {
            srcFile.copyTo(destFile, overwrite = true)
            savedImagePaths.add(destFile.absolutePath)
          }
        }
      }
      val extrasJson = if (savedImagePaths.isNotEmpty()) {
        NoteExtrasCodec.encode(NoteExtrasData(images = savedImagePaths))
      } else {
        ""
      }
      val noteTitle = if (savedImagePaths.isNotEmpty()) {
        "Workspace Image"
      } else {
        msg.text.lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(48).orEmpty()
      }
      val entity = NoteEntity(
        title = noteTitle,
        content = msg.text,
        color = defaultColor,
        isPinned = false,
        isHidden = false,
        checklistJson = extrasJson,
        sortOrder = nextSort,
        createdAt = now,
        updatedAt = now
      )
      val newId = repository.insertNote(entity)
      preferences.incrementTotalNotesCreated()
      val existingOrder = preferences.customNoteOrder.first()
      if (existingOrder.isNotEmpty()) {
        preferences.setCustomNoteOrder(listOf(newId) + existingOrder)
      }
      scheduleDebouncedDriveBackupIfEnabled()
    }
  }

  fun importSharedNote(imported: NoteEntity, onDone: (Long) -> Unit = {}) {
    viewModelScope.launch {
      val resolvedId = importMutex.withLock {
        withContext(Dispatchers.IO) {
          val targetFingerprint = VeilPackageCodec.computeNoteFingerprint(imported)
          val existingMatch = repository.getAllNotesSnapshot()
            .firstOrNull { candidate ->
              !candidate.isTrashed && VeilPackageCodec.computeNoteFingerprint(candidate) == targetFingerprint
            }
          if (existingMatch != null) {
            return@withContext existingMatch.id
          }

          val now = System.currentTimeMillis()
          val nextSort = repository.getMinSortOrder() - 1
          val extras = NoteExtrasCodec.decode(imported.checklistJson)
          val stampedExtras = extras.copy(
            isReceivedNote = true,
            receivedAtMs = now
          )
          val cleanNote = imported.copy(
            id = 0L,
            isArchived = false,
            isTrashed = false,
            isHidden = false, // All imported/QR notes route exclusively to Received
            checklistJson = NoteExtrasCodec.encode(stampedExtras),
            sortOrder = nextSort,
            createdAt = now,
            updatedAt = now
          )
          val id = repository.insertNote(cleanNote)
          if (!extras.isViewOnce) {
            preferences.incrementTotalNotesCreated()
            cleanNote.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }.forEach {
              preferences.addSavedLabel(it)
            }
            val existingOrder = preferences.customNoteOrder.first()
            if (existingOrder.isNotEmpty()) {
              preferences.setCustomNoteOrder(listOf(id) + existingOrder)
            }
          }
          id
        }
      }
      val isViewOnce = NoteExtrasCodec.decode(imported.checklistJson).isViewOnce
      if (!isViewOnce) {
        scheduleDebouncedDriveBackupIfEnabled()
      }
      onDone(resolvedId)
    }
  }

  fun consumeAndPermanentlyDeleteViewOnceNote(
    context: android.content.Context,
    note: NoteEntity?,
    noteId: Long,
    sharePacketId: String,
    imagePaths: List<String>
  ) {
    viewModelScope.launch(kotlinx.coroutines.NonCancellable + Dispatchers.IO) {
      if (sharePacketId.isNotBlank()) {
        com.example.share.VeilViewOnceManager.markPacketConsumed(context.applicationContext, sharePacketId)
      }
      val target = note ?: if (noteId > 0L) repository.getNoteById(noteId) else null
      val decodedExtras = target?.let { NoteExtrasCodec.decode(it.checklistJson) }
      val allImgPaths = buildSet {
        addAll(imagePaths)
        decodedExtras?.images?.let { addAll(it) }
      }
      allImgPaths.forEach { path -> NoteImageHelper.deleteImageFile(path) }
      decodedExtras?.voiceNotes?.forEach { vn -> runCatching { java.io.File(vn.filePath).delete() } }
      val targetId = target?.id ?: noteId
      if (targetId > 0L) {
        repository.deleteNoteById(targetId)
      }
    }
  }

  fun recordRecentWheelColor(argb: Int) {
    if (argb == 0) return
    viewModelScope.launch {
      preferences.recordRecentWheelColor(argb)
    }
  }

  fun recordRecentNoteTintColor(argb: Int) {
    if (argb == 0) return
    viewModelScope.launch {
      preferences.recordRecentNoteTintColor(argb)
    }
  }

  fun applySignatureToNote(
    note: NoteEntity,
    strokes: List<com.example.data.DoodleStrokeData>
  ): NoteEntity {
    val cleanStrokes = strokes.filter { it.points.isNotEmpty() }
    if (cleanStrokes.isEmpty()) return note
    val extras = NoteExtrasCodec.decode(note.checklistJson)
    if (extras.isReceivedNote) return note
    val now = System.currentTimeMillis()
    val sig = com.example.data.NoteSignatureData(
      strokes = cleanStrokes,
      signedAtMs = now,
      signedTitle = note.title,
      signedContent = note.content
    )
    val updated = note.copy(
      checklistJson = NoteExtrasCodec.encode(extras.copy(signature = sig)),
      updatedAt = now
    )
    if (updated.id > 0L) {
      viewModelScope.launch(Dispatchers.IO) {
        repository.updateNote(updated)
        scheduleDebouncedDriveBackupIfEnabled()
      }
    }
    return updated
  }

  override fun onCleared() {
    pcWorkspaceServer.stopAndWipe()
    com.example.ui.components.NoteVoicePlayer.stop()
    com.example.ui.components.AmbientMusicEngine.stop()
    super.onCleared()
  }
}
