package com.example.viewmodel

import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

fun VeilViewModel.setThemeMode(mode: String) {
  viewModelScope.launch { preferences.setThemeMode(mode) }
}

fun VeilViewModel.setAccentColor(color: String) {
  viewModelScope.launch { preferences.setAccentColor(color) }
}

fun VeilViewModel.setIndigoSolid(enabled: Boolean) {
  viewModelScope.launch { preferences.setIndigoSolid(enabled) }
}

fun VeilViewModel.setSecretPassword(password: String) {
  viewModelScope.launch { preferences.setSecretPassword(password) }
}

fun VeilViewModel.setGridView(isGrid: Boolean) {
  viewModelScope.launch { preferences.setGridView(isGrid) }
}

fun VeilViewModel.setDefaultNoteColor(color: String) {
  viewModelScope.launch { preferences.setDefaultNoteColor(color) }
}

fun VeilViewModel.setSortOrder(order: String) {
  viewModelScope.launch { preferences.setSortOrder(order) }
}

fun VeilViewModel.updateCustomNoteOrder(orderedIds: List<Long>) {
  viewModelScope.launch {
    repository.updateNotePositions(orderedIds)
    preferences.setSortOrder("custom")
    preferences.setCustomNoteOrder(orderedIds)
  }
}

fun VeilViewModel.setEnableSharing(enabled: Boolean) {
  viewModelScope.launch { preferences.setEnableSharing(enabled) }
}

fun VeilViewModel.setMoveTickedToBottom(enabled: Boolean) {
  viewModelScope.launch { preferences.setMoveTickedToBottom(enabled) }
}

fun VeilViewModel.setHapticFeedbackEnabled(enabled: Boolean) {
  viewModelScope.launch { preferences.setHapticFeedbackEnabled(enabled) }
}

fun VeilViewModel.claimFreeProGift(emitOverlayCelebration: Boolean = true) {
  viewModelScope.launch {
    com.example.data.ProUnlockManager.grantLocalPromoUnlock(getApplication())
    preferences.claimProGift()
    if (emitOverlayCelebration) {
      _proCelebrationEvent.update { it + 1 }
    }
    withContext(Dispatchers.IO) { purgeExpiredTrashNotesNow() }
  }
}

fun VeilViewModel.dismissProGift() {
  viewModelScope.launch {
    preferences.dismissProGift()
  }
}

fun VeilViewModel.setAllProFeatures(enabled: Boolean) {
  viewModelScope.launch {
    val wasClaimedBefore = preferences.proGiftClaimed.first()
    if (enabled) {
      com.example.data.ProUnlockManager.grantLocalPromoUnlock(getApplication())
    }
    preferences.setAllProFeatures(enabled)
    if (enabled && !wasClaimedBefore) {
      _proCelebrationEvent.update { it + 1 }
    }
  }
}

fun VeilViewModel.setProSelfDestruct(enabled: Boolean) {
  viewModelScope.launch { preferences.setProSelfDestruct(enabled) }
}

fun VeilViewModel.setProInlineCalc(enabled: Boolean) {
  viewModelScope.launch { preferences.setProInlineCalc(enabled) }
}

fun VeilViewModel.setProCodeBlocks(enabled: Boolean) {
  viewModelScope.launch { preferences.setProCodeBlocks(enabled) }
}

fun VeilViewModel.setProVersionHistory(enabled: Boolean) {
  viewModelScope.launch { preferences.setProVersionHistory(enabled) }
}

fun VeilViewModel.setProPinNotification(enabled: Boolean) {
  viewModelScope.launch { preferences.setProPinNotification(enabled) }
}

fun VeilViewModel.setProBiometricLock(enabled: Boolean) {
  viewModelScope.launch { preferences.setProBiometricLock(enabled) }
}

fun VeilViewModel.setProSmartLinkSaver(enabled: Boolean) {
  viewModelScope.launch { preferences.setProSmartLinkSaver(enabled) }
}

fun VeilViewModel.setProBackgroundMusic(enabled: Boolean) {
  viewModelScope.launch { preferences.setProBackgroundMusic(enabled) }
}

fun VeilViewModel.setShareCardIgHandle(handle: String) {
  viewModelScope.launch { preferences.setShareCardIgHandle(handle) }
}

fun VeilViewModel.setFontSize(size: String) {
  viewModelScope.launch { preferences.setFontSize(size) }
}

fun VeilViewModel.setFontStyle(style: String) {
  viewModelScope.launch { preferences.setFontStyle(style) }
}

fun VeilViewModel.setShowNotePills(enabled: Boolean) {
  viewModelScope.launch { preferences.setShowNotePills(enabled) }
}

fun VeilViewModel.setShowTopFilterTabs(enabled: Boolean) {
  viewModelScope.launch { preferences.setShowTopFilterTabs(enabled) }
}

fun VeilViewModel.setAllowScreenshotsInVault(enabled: Boolean) {
  viewModelScope.launch { preferences.setAllowScreenshotsInVault(enabled) }
}

fun VeilViewModel.setFilterPillOrder(order: List<String>) {
  com.example.data.VeilPreferences.writeFilterPillOrderSync(getApplication(), order)
  viewModelScope.launch { preferences.setFilterPillOrder(order) }
}

fun VeilViewModel.setSwipeToArchive(enabled: Boolean) {
  viewModelScope.launch { preferences.setSwipeToArchive(enabled) }
}

fun VeilViewModel.setShowTransferIconOnHome(enabled: Boolean) {
  viewModelScope.launch { preferences.setShowTransferIconOnHome(enabled) }
}

fun VeilViewModel.setQuickIntentChipsOnLinkShare(enabled: Boolean) {
  viewModelScope.launch { preferences.setQuickIntentChipsOnLinkShare(enabled) }
}

fun VeilViewModel.setShowLockIconOnLockedCards(enabled: Boolean) {
  viewModelScope.launch { preferences.setShowLockIconOnLockedCards(enabled) }
}

fun VeilViewModel.setSavedSignatureStrokes(strokes: List<com.example.data.DoodleStrokeData>) {
  viewModelScope.launch { preferences.setSavedSignatureStrokes(strokes) }
}

fun VeilViewModel.setReadModePaged(paged: Boolean) {
  com.example.data.VeilPreferences.writeReadModePagedSync(getApplication(), paged)
  viewModelScope.launch { preferences.setReadModePaged(paged) }
}

fun VeilViewModel.setQuickIntentTags(tags: List<String>) {
  viewModelScope.launch { preferences.setQuickIntentTags(tags) }
}

fun VeilViewModel.deleteTagGlobally(tag: String) {
  val clean = tag.trim()
  if (clean.isEmpty()) return
  viewModelScope.launch {
    withContext(Dispatchers.IO) {
      val currentQuick = preferences.quickIntentTags.first()
      preferences.setQuickIntentTags(currentQuick.filterNot { it.equals(clean, ignoreCase = true) })
      preferences.removeSavedLabel(clean)
      val allNotes = repository.getAllNotesSnapshot()
      allNotes.forEach { note ->
        val labelsList = note.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val newLabelsList = labelsList.filterNot { it.equals(clean, ignoreCase = true) }
        val labelsChanged = newLabelsList.size != labelsList.size
        val intentChanged = note.intentTag.trim().equals(clean, ignoreCase = true)
        val extras = com.example.data.NoteExtrasCodec.decode(note.checklistJson)
        val linkIntentChanged = extras.savedLink?.intentTag?.trim()?.equals(clean, ignoreCase = true) == true
        if (labelsChanged || intentChanged || linkIntentChanged) {
          val nextExtrasJson = if (linkIntentChanged && extras.savedLink != null) {
            com.example.data.NoteExtrasCodec.encode(
              extras.copy(savedLink = extras.savedLink.copy(intentTag = ""))
            )
          } else {
            note.checklistJson
          }
          repository.updateNote(
            note.copy(
              labels = newLabelsList.joinToString(", "),
              intentTag = if (intentChanged) "" else note.intentTag,
              checklistJson = nextExtrasJson
            )
          )
        }
      }
    }
    if (selectedLabelFilter.value?.equals(clean, ignoreCase = true) == true) {
      clearLabelFilter()
    }
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.renameTagGlobally(oldTag: String, newTag: String) {
  val oldClean = oldTag.trim()
  val newClean = newTag.trim()
  if (oldClean.isEmpty() || newClean.isEmpty() || oldClean == newClean) return
  viewModelScope.launch {
    withContext(Dispatchers.IO) {
      val currentQuick = preferences.quickIntentTags.first()
      val updatedQuick = currentQuick.map { if (it.equals(oldClean, ignoreCase = true)) newClean else it }
        .distinctBy { it.lowercase() }
      preferences.setQuickIntentTags(updatedQuick)
      preferences.renameSavedLabel(oldClean, newClean)
      val allNotes = repository.getAllNotesSnapshot()
      allNotes.forEach { note ->
        val labelsList = note.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() }
        val hasOldLabel = labelsList.any { it.equals(oldClean, ignoreCase = true) }
        val intentMatches = note.intentTag.trim().equals(oldClean, ignoreCase = true)
        val extras = com.example.data.NoteExtrasCodec.decode(note.checklistJson)
        val linkIntentMatches = extras.savedLink?.intentTag?.trim()?.equals(oldClean, ignoreCase = true) == true
        if (hasOldLabel || intentMatches || linkIntentMatches) {
          val nextLabels = labelsList
            .map { if (it.equals(oldClean, ignoreCase = true)) newClean else it }
            .distinctBy { it.lowercase() }
          val nextExtrasJson = if (linkIntentMatches && extras.savedLink != null) {
            com.example.data.NoteExtrasCodec.encode(
              extras.copy(savedLink = extras.savedLink.copy(intentTag = newClean))
            )
          } else {
            note.checklistJson
          }
          repository.updateNote(
            note.copy(
              labels = nextLabels.joinToString(", "),
              intentTag = if (intentMatches) newClean else note.intentTag,
              checklistJson = nextExtrasJson
            )
          )
        }
      }
    }
    if (selectedLabelFilter.value?.equals(oldClean, ignoreCase = true) == true) {
      setDrawerScreen("labels", newClean)
    }
    scheduleDebouncedDriveBackupIfEnabled()
  }
}

fun VeilViewModel.renameGlobalLabel(oldLabel: String, newLabel: String) {
  renameTagGlobally(oldLabel, newLabel)
}

fun VeilViewModel.deleteGlobalLabel(label: String) {
  deleteTagGlobally(label)
}

fun VeilViewModel.setHdImageEnabled(enabled: Boolean) {
  viewModelScope.launch { preferences.setHdImageEnabled(enabled) }
}

fun VeilViewModel.setCustomAboutLogoPath(path: String) {
  viewModelScope.launch { preferences.setCustomAboutLogoPath(path) }
}
