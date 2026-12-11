package com.example.data

data class ProFeaturesConfig(
  val selfDestructEnabled: Boolean = false,
  val inlineCalcEnabled: Boolean = false,
  val codeBlocksEnabled: Boolean = false,
  val versionHistoryEnabled: Boolean = false,
  val pinNotificationEnabled: Boolean = false,
  val biometricLockEnabled: Boolean = false,
  val smartLinkSaverEnabled: Boolean = false,
  val backgroundMusicEnabled: Boolean = false
) {
  val allEnabled: Boolean
    get() = selfDestructEnabled &&
      inlineCalcEnabled &&
      codeBlocksEnabled &&
      versionHistoryEnabled &&
      pinNotificationEnabled &&
      biometricLockEnabled &&
      smartLinkSaverEnabled &&
      backgroundMusicEnabled
}
