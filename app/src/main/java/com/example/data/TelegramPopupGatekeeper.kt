package com.example.data

import android.content.Context

/**
 * Smart non-annoying gatekeeper for the Telegram / Community announcement popup.
 * Tracks join status, note milestones, open count, remote toggle changes, and a 5-day cooldown.
 */
object TelegramPopupGatekeeper {
  private const val PREFS_NAME = "veil_telegram_popup_gate"
  private const val KEY_TELEGRAM_JOINED = "telegram_joined"
  private const val KEY_LAST_PROMPT_NOTE_COUNT = "last_prompt_note_count"
  private const val KEY_LAST_PROMPT_OPEN_COUNT = "last_prompt_open_count"
  private const val KEY_LAST_CONFIG_VERSION_TOKEN = "last_config_version_token"
  private const val KEY_LAST_PROMPT_TIMESTAMP_MS = "last_prompt_timestamp_ms"
  private const val KEY_LAST_SEEN_REMOTE_ENABLED = "last_seen_remote_enabled"
  private const val KEY_CURRENT_OPEN_COUNT = "current_open_count"

  private const val FIVE_DAYS_MS = 5L * 24L * 60L * 60L * 1000L
  private const val MIN_NOTES_BETWEEN_PROMPTS = 10
  private const val REPROMPT_PROBABILITY = 0.35f

  private fun prefs(context: Context) =
    context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

  fun recordAppOpen(context: Context) {
    val p = prefs(context)
    val next = p.getInt(KEY_CURRENT_OPEN_COUNT, 0) + 1
    p.edit().putInt(KEY_CURRENT_OPEN_COUNT, next).apply()
  }

  fun syncRemoteFlagTransition(context: Context, popup: TelegramPopupConfig) {
    val p = prefs(context)
    val wasSeen = p.contains(KEY_LAST_SEEN_REMOTE_ENABLED)
    val prevEnabled = p.getBoolean(KEY_LAST_SEEN_REMOTE_ENABLED, false)
    val prevToken = p.getString(KEY_LAST_CONFIG_VERSION_TOKEN, "").orEmpty()
    val token = popup.resolvedId

    val toggledBackOn = wasSeen && !prevEnabled && popup.enabled
    val newCampaignToken = prevToken.isNotEmpty() && token.isNotEmpty() && prevToken != token

    if (toggledBackOn || newCampaignToken) {
      p.edit()
        .putBoolean(KEY_TELEGRAM_JOINED, false)
        .putBoolean(KEY_LAST_SEEN_REMOTE_ENABLED, popup.enabled)
        .apply()
    } else if (!wasSeen || prevEnabled != popup.enabled) {
      p.edit().putBoolean(KEY_LAST_SEEN_REMOTE_ENABLED, popup.enabled).apply()
    }
  }

  fun evaluateEligibility(
    context: Context,
    popup: TelegramPopupConfig,
    activeNoteCount: Int,
    sessionRandomRoll: Float,
    nowMs: Long = System.currentTimeMillis()
  ): Boolean {
    if (!popup.isDisplayable) return false
    syncRemoteFlagTransition(context, popup)

    val p = prefs(context)
    if (p.getBoolean(KEY_TELEGRAM_JOINED, false)) return false

    val lastPromptTs = p.getLong(KEY_LAST_PROMPT_TIMESTAMP_MS, 0L)
    if (lastPromptTs == 0L) {
      return popup.showOnLaunch
    }

    val lastNoteCount = p.getInt(KEY_LAST_PROMPT_NOTE_COUNT, 0)
    val requiredNotes = popup.milestoneNotesCount.coerceAtLeast(MIN_NOTES_BETWEEN_PROMPTS)
    val notesDelta = activeNoteCount - lastNoteCount
    val daysElapsedMs = nowMs - lastPromptTs

    if (notesDelta < requiredNotes) return false
    if (daysElapsedMs < FIVE_DAYS_MS) return false

    return sessionRandomRoll < REPROMPT_PROBABILITY
  }

  fun markJoined(context: Context, popup: TelegramPopupConfig, activeNoteCount: Int) {
    val p = prefs(context)
    val openCount = p.getInt(KEY_CURRENT_OPEN_COUNT, 1)
    p.edit()
      .putBoolean(KEY_TELEGRAM_JOINED, true)
      .putInt(KEY_LAST_PROMPT_NOTE_COUNT, activeNoteCount)
      .putInt(KEY_LAST_PROMPT_OPEN_COUNT, openCount)
      .putString(KEY_LAST_CONFIG_VERSION_TOKEN, popup.resolvedId)
      .putLong(KEY_LAST_PROMPT_TIMESTAMP_MS, System.currentTimeMillis())
      .putBoolean(KEY_LAST_SEEN_REMOTE_ENABLED, popup.enabled)
      .apply()
  }

  fun markDeferredOrCancelled(context: Context, popup: TelegramPopupConfig, activeNoteCount: Int) {
    val p = prefs(context)
    val openCount = p.getInt(KEY_CURRENT_OPEN_COUNT, 1)
    p.edit()
      .putInt(KEY_LAST_PROMPT_NOTE_COUNT, activeNoteCount)
      .putInt(KEY_LAST_PROMPT_OPEN_COUNT, openCount)
      .putString(KEY_LAST_CONFIG_VERSION_TOKEN, popup.resolvedId)
      .putLong(KEY_LAST_PROMPT_TIMESTAMP_MS, System.currentTimeMillis())
      .putBoolean(KEY_LAST_SEEN_REMOTE_ENABLED, popup.enabled)
      .apply()
  }

  fun resetForTesting(context: Context) {
    prefs(context).edit().clear().apply()
  }
}
