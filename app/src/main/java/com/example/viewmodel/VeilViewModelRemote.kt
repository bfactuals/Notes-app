package com.example.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.AppUpdateDownloader
import com.example.data.RemoteConfigValidator
import com.example.data.RemoteVersionInfo
import com.example.data.UpdateDownloadState
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

fun VeilViewModel.refreshRemoteData(force: Boolean = false, onFinished: ((Boolean) -> Unit)? = null) {
  viewModelScope.launch {
    if (force) {
      _isRefreshingConfig.value = true
    }
    var fetchedFresh = false
    try {
      val (cfg, cfgUpdated) = remoteConfigRepository.fetchConfig(force)
      _remoteConfig.value = cfg
      fetchedFresh = cfgUpdated

      val qrUrl = cfg.support.qrImageUrl
      if (cfg.support.enabled && cfg.support.upiEnabled && qrUrl.isNotEmpty()) {
        if (force || !_qrReachableMap.value.containsKey(qrUrl)) {
          val reachable = remoteConfigRepository.isImageUrlReachable(qrUrl)
          _qrReachableMap.update { it + (qrUrl to reachable) }
        }
      }

      val verInfo = remoteConfigRepository.fetchVersionInfo(force)
      _remoteVersionInfo.value = verInfo
      evaluateVersionUpdate(verInfo, reopenIfOptional = force)
    } finally {
      if (force) {
        _isRefreshingConfig.value = false
      }
      onFinished?.invoke(fetchedFresh)
    }
  }
}

internal fun VeilViewModel.evaluateVersionUpdate(info: RemoteVersionInfo?, reopenIfOptional: Boolean) {
  if (info == null || !RemoteConfigValidator.isValidHttpsUrl(info.updateUrl)) {
    _availableUpdate.value = null
    _isMandatoryUpdate.value = false
    return
  }
  val installedCode = BuildConfig.VERSION_CODE
  val installedName = BuildConfig.VERSION_NAME
  val newerByCode = info.versionCode > installedCode
  val newerByName = info.latestVersion.isNotBlank() &&
    RemoteConfigValidator.compareVersions(info.latestVersion, installedName) > 0
  val hasUpdate = newerByCode || newerByName

  if (!hasUpdate) {
    _availableUpdate.value = null
    _isMandatoryUpdate.value = false
    return
  }

  val belowMin = info.minVersion.isNotBlank() &&
    RemoteConfigValidator.compareVersions(installedName, info.minVersion) < 0
  val mandatory = info.forceUpdate || belowMin

  _availableUpdate.value = info
  _isMandatoryUpdate.value = mandatory
  if (mandatory || reopenIfOptional) {
    _isOptionalUpdateDismissed.value = false
  }
}

fun VeilViewModel.checkQrReachability(url: String) {
  if (url.isBlank() || _qrReachableMap.value.containsKey(url)) return
  viewModelScope.launch {
    val reachable = remoteConfigRepository.isImageUrlReachable(url)
    _qrReachableMap.update { it + (url to reachable) }
  }
}

fun VeilViewModel.dismissAnnouncement(hash: String) {
  if (hash.isBlank()) return
  viewModelScope.launch { preferences.dismissAnnouncement(hash) }
}

fun VeilViewModel.dismissStarNudge() {
  viewModelScope.launch { preferences.dismissStarNudge() }
}

fun VeilViewModel.dismissGiftProMilestone() {
  viewModelScope.launch { preferences.dismissGiftProMilestone() }
}

fun VeilViewModel.dismissPromoCard(id: String) {
  if (id.isBlank()) return
  viewModelScope.launch { preferences.dismissPromoCard(id) }
}

fun VeilViewModel.dismissTelegramPopup(popupId: String) {
  if (popupId.isBlank()) return
  viewModelScope.launch { preferences.dismissTelegramPopup(popupId) }
}

fun VeilViewModel.snoozeTelegramPopup(remindHours: Int) {
  val delayMs = remindHours.coerceIn(1, 720).toLong() * 3_600_000L
  val nextShowAt = System.currentTimeMillis() + delayMs
  viewModelScope.launch { preferences.snoozeTelegramPopup(nextShowAt) }
}

fun VeilViewModel.dismissOptionalUpdate() {
  if (!_isMandatoryUpdate.value) {
    _isOptionalUpdateDismissed.value = true
  }
}

fun VeilViewModel.reopenUpdateDialog() {
  if (_availableUpdate.value != null) {
    _isOptionalUpdateDismissed.value = false
  }
}

fun VeilViewModel.startApkUpdateDownload() {
  val update = _availableUpdate.value ?: return
  if (_updateDownloadState.value is UpdateDownloadState.Downloading ||
    _updateDownloadState.value is UpdateDownloadState.Verifying
  ) {
    return
  }
  updateDownloadJob?.cancel()
  updateDownloadJob = viewModelScope.launch {
    AppUpdateDownloader.downloadAndVerifyApk(
      context = getApplication(),
      updateUrl = update.updateUrl,
      expectedSha256 = update.sha256,
      onStateChange = { state ->
        _updateDownloadState.value = state
      }
    )
  }
}

fun VeilViewModel.installDownloadedApk(): String? {
  val ready = _updateDownloadState.value as? UpdateDownloadState.ReadyToInstall
    ?: return "Update package is not ready yet."
  return AppUpdateDownloader.launchPackageInstaller(getApplication(), ready.apkFile)
}

fun VeilViewModel.resetUpdateDownloadState() {
  updateDownloadJob?.cancel()
  updateDownloadJob = null
  _updateDownloadState.value = UpdateDownloadState.Idle
}
