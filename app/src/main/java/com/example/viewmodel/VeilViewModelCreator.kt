package com.example.viewmodel

import android.content.Context
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteExtrasData
import com.example.data.RemoteVersionInfo
import com.example.data.ScratchCardData
import com.example.data.TelegramPopupConfig
import com.example.data.TelegramPopupGatekeeper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun VeilViewModel.setCreatorBypassFlagSecure(enabled: Boolean) {
  _creatorBypassFlagSecure.value = enabled
}

fun VeilViewModel.previewCreatorUpdateDialog(forceUpdate: Boolean) {
  val remote = _remoteConfig.value.appUpdate.toRemoteVersionInfo() ?: _remoteVersionInfo.value
  _previewUpdateDialog.value = RemoteVersionInfo(
    versionCode = maxOf(BuildConfig.VERSION_CODE + 1, remote?.versionCode ?: (BuildConfig.VERSION_CODE + 1)),
    latestVersion = remote?.latestVersion?.ifBlank { "${BuildConfig.VERSION_NAME}-next" }
      ?: "${BuildConfig.VERSION_NAME}-next",
    title = if (forceUpdate) "Mandatory Update Test" else "Optional Update Test",
    updateMessage = remote?.updateMessage?.ifBlank {
      "Simulated in-app update dialog from Creator Mode."
    } ?: "Simulated in-app update dialog from Creator Mode.",
    whatsNew = remote?.whatsNew?.takeIf { it.isNotEmpty() } ?: listOf(
      "Simulated ${if (forceUpdate) "mandatory" else "dismissible"} update UI",
      "Verify download/browser buttons and theme styling"
    ),
    updateUrl = remote?.updateUrl.orEmpty(),
    playStoreUrl = remote?.playStoreUrl.orEmpty(),
    fallbackBrowserUrl = remote?.fallbackBrowserUrl.orEmpty().ifBlank {
      _remoteConfig.value.resolvedDownloadUrl()
    },
    forceUpdate = forceUpdate
  )
}

fun VeilViewModel.dismissCreatorUpdatePreview() {
  _previewUpdateDialog.value = null
}

fun VeilViewModel.previewCreatorTelegramPopup() {
  val cfg = _remoteConfig.value.telegramPopup
  _previewTelegramPopup.value = TelegramPopupConfig(
    enabled = true,
    showOnLaunch = true,
    popupId = cfg.popupId.ifBlank { "tg_creator_preview" },
    title = cfg.title.ifBlank { "Join Veil Studio on Telegram" },
    message = cfg.message.ifBlank { "Preview of community announcement popup from Creator Mode." },
    buttonText = cfg.buttonText.ifBlank { "Join Telegram" },
    laterButtonText = cfg.laterButtonText.ifBlank { "Maybe Later" },
    telegramUrl = cfg.telegramUrl.ifBlank { "https://t.me/bfactuals" }
  )
}

fun VeilViewModel.dismissCreatorTelegramPreview() {
  _previewTelegramPopup.value = null
}

fun VeilViewModel.simulateReceivedProtectedNote(onCreated: (Long) -> Unit = {}) {
  viewModelScope.launch {
    val newId = withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val nextSort = repository.getMinSortOrder() - 1
      val scratch = ScratchCardData(
        id = now,
        secretText = "Creator test secret under foil — auto-fades after 1h timer.",
        isRevealed = false,
        contentType = "text",
        timerSeconds = 3600,
        preventScreenshot = true
      )
      val extras = NoteExtrasData(
        expiresAt = now + 86_400_000L,
        isBiometricLocked = true,
        preventScreenshot = true,
        isReceivedNote = true,
        receivedAtMs = now,
        scratchCards = listOf(scratch)
      )
      val note = NoteEntity(
        title = "Protected Received Test Note",
        content = "Signed · Modified\n\nSimulated encrypted .veil delivery with 24h self-destruct, Biometric Lock, Screenshot Shield, and a 1h Scratch Card.",
        color = "indigo",
        isPinned = false,
        isArchived = false,
        isTrashed = false,
        isHidden = false,
        checklistJson = NoteExtrasCodec.encode(extras),
        sortOrder = nextSort,
        createdAt = now,
        updatedAt = now
      )
      val insertedId = repository.insertNote(note)
      val existingOrder = preferences.customNoteOrder.first()
      if (existingOrder.isNotEmpty()) {
        preferences.setCustomNoteOrder(listOf(insertedId) + existingOrder)
      }
      insertedId
    }
    scheduleDebouncedDriveBackupIfEnabled()
    onCreated(newId)
  }
}

fun VeilViewModel.fastForwardActiveTimersTo5s(onDone: (Int) -> Unit = {}) {
  viewModelScope.launch {
    val updatedCount = withContext(Dispatchers.IO) {
      val now = System.currentTimeMillis()
      val targetExpiry = now + 5_000L
      val allNotes = repository.getAllNotesSnapshot()
      var count = 0
      allNotes.forEach { note ->
        if (note.isTrashed) return@forEach
        val extras = NoteExtrasCodec.decode(note.checklistJson)
        val hasActiveNoteTimer = extras.expiresAt > now
        val hasTimedScratch = extras.scratchCards.any { it.timerSeconds > 0 && !it.isRevealed }
        if (!hasActiveNoteTimer && !hasTimedScratch) return@forEach

        val nextScratches = extras.scratchCards.map { sc ->
          if (sc.timerSeconds > 0 && !sc.isRevealed) sc.copy(timerSeconds = 5) else sc
        }
        val nextExtras = extras.copy(
          expiresAt = if (hasActiveNoteTimer) targetExpiry else extras.expiresAt,
          scratchCards = nextScratches
        )
        repository.updateNote(
          note.copy(
            checklistJson = NoteExtrasCodec.encode(nextExtras),
            updatedAt = now
          )
        )
        count++
      }
      count
    }
    onDone(updatedCount)
  }
}

fun VeilViewModel.resetAllPopupAndHintCounters(context: Context, onDone: () -> Unit = {}) {
  viewModelScope.launch {
    withContext(Dispatchers.IO) {
      TelegramPopupGatekeeper.resetForTesting(context)
      preferences.resetPopupAndHintCounters()
    }
    onDone()
  }
}
