package com.example.data

import android.content.Context
import android.util.Base64
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "veil_prefs")

class VeilPreferences(private val context: Context) {
  companion object {
    val THEME_MODE = stringPreferencesKey("theme_mode") // "system", "light", "dark"
    val ACCENT_COLOR = stringPreferencesKey("accent_color") // "indigo", "mono", "lime", "emerald", "coral", "pink", "cyan", "amber"
    val IS_INDIGO_SOLID = booleanPreferencesKey("is_indigo_solid")
    val SECRET_PASSWORD_HASH = stringPreferencesKey("secret_password_hash")
    val SECRET_PASSWORD_SALT = stringPreferencesKey("secret_password_salt")
    val IS_GRID_VIEW = booleanPreferencesKey("is_grid_view")
    val DEFAULT_NOTE_COLOR = stringPreferencesKey("default_note_color")
    val HAS_SEEDED_WELCOME = booleanPreferencesKey("has_seeded_welcome")
    val SAVED_LABELS = stringSetPreferencesKey("saved_labels")
    val SORT_ORDER = stringPreferencesKey("sort_order") // custom, created_desc, created_asc, modified_desc, modified_asc
    val CUSTOM_NOTE_ORDER = stringPreferencesKey("custom_note_order") // comma-separated note IDs
    val ENABLE_SHARING = booleanPreferencesKey("enable_sharing")
    val MOVE_TICKED_TO_BOTTOM = booleanPreferencesKey("move_ticked_to_bottom")
    val HAPTIC_FEEDBACK_ENABLED = booleanPreferencesKey("haptic_feedback_enabled")

    // Pro Features toggles & Free Gift experience
    val PRO_SELF_DESTRUCT = booleanPreferencesKey("pro_self_destruct")
    val PRO_INLINE_CALC = booleanPreferencesKey("pro_inline_calc")
    val PRO_CODE_BLOCKS = booleanPreferencesKey("pro_code_blocks")
    val PRO_VERSION_HISTORY = booleanPreferencesKey("pro_version_history")
    val PRO_PIN_NOTIFICATION = booleanPreferencesKey("pro_pin_notification")
    val PRO_BIOMETRIC_LOCK = booleanPreferencesKey("pro_biometric_lock")
    val PRO_SMART_LINK_SAVER = booleanPreferencesKey("pro_smart_link_saver")
    val PRO_BACKGROUND_MUSIC = booleanPreferencesKey("pro_background_music")
    val PRO_TOOLS_INITIALIZED = booleanPreferencesKey("pro_tools_initialized")
    val FIRST_INSTALL_TIME_MS = longPreferencesKey("first_install_time_ms")
    val PRO_GIFT_RESOLVED = booleanPreferencesKey("pro_gift_resolved")
    val PRO_GIFT_CLAIMED = booleanPreferencesKey("pro_gift_claimed")

    // Typography preferences (plain lowercase string constants so R8/ProGuard never alters stored values)
    const val FONT_SIZE_SMALL = "small"
    const val FONT_SIZE_MEDIUM = "medium"
    const val FONT_SIZE_LARGE = "large"
    const val FONT_STYLE_SANS = "sans"
    const val FONT_STYLE_SERIF = "serif"
    const val FONT_STYLE_MONO = "mono"

    val FONT_SIZE = stringPreferencesKey("font_size")
    val FONT_STYLE = stringPreferencesKey("font_style")

    fun normalizeFontSize(raw: String?): String = when (raw?.trim()?.lowercase()) {
      FONT_SIZE_SMALL -> FONT_SIZE_SMALL
      FONT_SIZE_LARGE -> FONT_SIZE_LARGE
      else -> FONT_SIZE_MEDIUM
    }

    fun normalizeFontStyle(raw: String?): String = when (raw?.trim()?.lowercase()) {
      FONT_STYLE_SERIF -> FONT_STYLE_SERIF
      FONT_STYLE_MONO, "monospace" -> FONT_STYLE_MONO
      else -> FONT_STYLE_SANS
    }

    // Remote Config, Update System & GitHub Star Nudge
    val CACHED_REMOTE_CONFIG_JSON = stringPreferencesKey("cached_remote_config_json")
    val LAST_CONFIG_FETCH_MS = longPreferencesKey("last_config_fetch_ms")
    val CACHED_VERSION_JSON = stringPreferencesKey("cached_version_json")
    val LAST_VERSION_FETCH_MS = longPreferencesKey("last_version_fetch_ms")
    val DISMISSED_ANNOUNCEMENT_HASH = stringPreferencesKey("dismissed_announcement_hash")
    val TOTAL_NOTES_CREATED = intPreferencesKey("total_notes_created")
    val STAR_NUDGE_DISMISSED = booleanPreferencesKey("star_nudge_dismissed")
    val GIFT_PRO_MILESTONE_DISMISSED = booleanPreferencesKey("gift_pro_milestone_dismissed")
    val DISMISSED_PROMO_ID = stringPreferencesKey("dismissed_promo_id")

    // General UI & gesture preferences
    val SHOW_NOTE_PILLS = booleanPreferencesKey("show_note_pills")
    val SHOW_TOP_FILTER_TABS = booleanPreferencesKey("show_top_filter_tabs")
    val SWIPE_TO_ARCHIVE = booleanPreferencesKey("swipe_to_archive")
    val SHOW_TRANSFER_ICON_HOME = booleanPreferencesKey("show_transfer_icon_home")
    val QUICK_INTENT_CHIPS_LINK_SHARE = booleanPreferencesKey("quick_intent_chips_link_share")
    val SHOW_LOCK_ICON_ON_LOCKED_CARDS = booleanPreferencesKey("show_lock_icon_on_locked_cards")
    val QUICK_INTENT_TAGS_LIST = stringPreferencesKey("quick_intent_tags_list")
    val HAS_MIGRATED_LEGACY_LINKS = booleanPreferencesKey("has_migrated_legacy_links")
    val CACHED_GIST_CONFIG_JSON = stringPreferencesKey("cached_gist_config_json")
    val DISMISSED_TELEGRAM_POPUP_ID = stringPreferencesKey("dismissed_telegram_popup_id")
    val TELEGRAM_POPUP_REMIND_AFTER_MS = longPreferencesKey("telegram_popup_remind_after_ms")
    val JOINED_TELEGRAM_POPUP_ID = stringPreferencesKey("joined_telegram_popup_id")
    val TELEGRAM_MILESTONE_SHOWN_ID = stringPreferencesKey("telegram_milestone_shown_id")
    val DISMISSED_PINNED_LINK_IDS = stringSetPreferencesKey("dismissed_pinned_link_ids")
    val HD_IMAGE_MODE = booleanPreferencesKey("hd_image_mode")
    val CUSTOM_ABOUT_LOGO_PATH = stringPreferencesKey("custom_about_logo_path")
    val RECENT_WHEEL_COLORS = stringPreferencesKey("recent_wheel_colors")
    val RECENT_NOTE_TINT_COLORS = stringPreferencesKey("recent_note_tint_colors")
    val SHARE_CARD_IG_HANDLE = stringPreferencesKey("share_card_ig_handle")
    val ALLOW_SCREENSHOTS_IN_VAULT = booleanPreferencesKey("allow_screenshots_in_vault")
    val FILTER_PILL_ORDER = stringPreferencesKey("filter_pill_order")
    val SAVED_SIGNATURE_JSON = stringPreferencesKey("saved_signature_json")
    val READ_MODE_PAGED = booleanPreferencesKey("read_mode_paged")

    private const val PREF_LAUNCH_THEME = "veil_launch_theme"
    private const val KEY_LAUNCH_THEME_MODE = "mode"
    private const val KEY_FILTER_PILL_ORDER = "filter_pill_order"
    private const val KEY_READ_MODE_PAGED = "read_mode_paged"

    fun readThemeModeSync(context: Context): String {
      return context.applicationContext
        .getSharedPreferences(PREF_LAUNCH_THEME, Context.MODE_PRIVATE)
        .getString(KEY_LAUNCH_THEME_MODE, "system")
        .orEmpty()
        .ifBlank { "system" }
    }

    fun writeThemeModeSync(context: Context, mode: String) {
      context.applicationContext
        .getSharedPreferences(PREF_LAUNCH_THEME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_LAUNCH_THEME_MODE, mode)
        .apply()
    }

    fun readFilterPillOrderSync(context: Context): List<String> {
      val raw = context.applicationContext
        .getSharedPreferences(PREF_LAUNCH_THEME, Context.MODE_PRIVATE)
        .getString(KEY_FILTER_PILL_ORDER, "")
        .orEmpty()
      if (raw.isBlank()) return emptyList()
      return raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }

    fun writeFilterPillOrderSync(context: Context, order: List<String>) {
      val cleaned = order.map { it.replace("\n", " ").trim() }.filter { it.isNotEmpty() }.distinct()
      context.applicationContext
        .getSharedPreferences(PREF_LAUNCH_THEME, Context.MODE_PRIVATE)
        .edit()
        .putString(KEY_FILTER_PILL_ORDER, cleaned.joinToString("\n"))
        .apply()
    }

    fun readReadModePagedSync(context: Context): Boolean {
      return context.applicationContext
        .getSharedPreferences(PREF_LAUNCH_THEME, Context.MODE_PRIVATE)
        .getBoolean(KEY_READ_MODE_PAGED, false)
    }

    fun writeReadModePagedSync(context: Context, paged: Boolean) {
      context.applicationContext
        .getSharedPreferences(PREF_LAUNCH_THEME, Context.MODE_PRIVATE)
        .edit()
        .putBoolean(KEY_READ_MODE_PAGED, paged)
        .apply()
    }
  }

  val themeMode: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[THEME_MODE] ?: "system"
  }

  val accentColor: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[ACCENT_COLOR] ?: "indigo"
  }

  val isIndigoSolid: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[IS_INDIGO_SOLID] ?: false
  }

  val secretPasswordHash: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[SECRET_PASSWORD_HASH] ?: ""
  }

  val isGridView: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[IS_GRID_VIEW] ?: true
  }

  val defaultNoteColor: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[DEFAULT_NOTE_COLOR] ?: "plain"
  }

  val hasSeededWelcome: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[HAS_SEEDED_WELCOME] ?: false
  }

  val savedLabels: Flow<Set<String>> = context.dataStore.data.map { prefs ->
    prefs[SAVED_LABELS] ?: emptySet()
  }

  val sortOrder: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[SORT_ORDER] ?: "custom"
  }

  val customNoteOrder: Flow<List<Long>> = context.dataStore.data.map { prefs ->
    val raw = prefs[CUSTOM_NOTE_ORDER] ?: ""
    if (raw.isBlank()) emptyList()
    else raw.split(",").mapNotNull { it.trim().toLongOrNull() }
  }

  val enableSharing: Flow<Boolean> = context.dataStore.data.map { true }

  val moveTickedToBottom: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[MOVE_TICKED_TO_BOTTOM] ?: true
  }

  val hapticFeedbackEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[HAPTIC_FEEDBACK_ENABLED] ?: true
  }

  val proFeatures: Flow<ProFeaturesConfig> = context.dataStore.data.map { prefs ->
    val initialized = prefs[PRO_TOOLS_INITIALIZED] ?: false
    val claimed = prefs[PRO_GIFT_CLAIMED] ?: false
    val fallback = claimed && !initialized
    ProFeaturesConfig(
      selfDestructEnabled = prefs[PRO_SELF_DESTRUCT] ?: fallback,
      inlineCalcEnabled = prefs[PRO_INLINE_CALC] ?: fallback,
      codeBlocksEnabled = prefs[PRO_CODE_BLOCKS] ?: fallback,
      versionHistoryEnabled = prefs[PRO_VERSION_HISTORY] ?: fallback,
      pinNotificationEnabled = prefs[PRO_PIN_NOTIFICATION] ?: fallback,
      biometricLockEnabled = prefs[PRO_BIOMETRIC_LOCK] ?: fallback,
      smartLinkSaverEnabled = prefs[PRO_SMART_LINK_SAVER] ?: claimed,
      backgroundMusicEnabled = prefs[PRO_BACKGROUND_MUSIC] ?: fallback
    )
  }

  val firstInstallTimeMs: Flow<Long> = context.dataStore.data.map { prefs ->
    prefs[FIRST_INSTALL_TIME_MS] ?: 0L
  }

  val proGiftResolved: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[PRO_GIFT_RESOLVED] ?: false
  }

  val proGiftClaimed: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[PRO_GIFT_CLAIMED] ?: false
  }

  val fontSize: Flow<String> = context.dataStore.data.map { prefs ->
    normalizeFontSize(prefs[FONT_SIZE])
  }

  val fontStyle: Flow<String> = context.dataStore.data.map { prefs ->
    normalizeFontStyle(prefs[FONT_STYLE])
  }

  val dismissedAnnouncementHash: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[DISMISSED_ANNOUNCEMENT_HASH] ?: ""
  }

  val totalNotesCreated: Flow<Int> = context.dataStore.data.map { prefs ->
    prefs[TOTAL_NOTES_CREATED] ?: 0
  }

  val starNudgeDismissed: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[STAR_NUDGE_DISMISSED] ?: false
  }

  val giftProMilestoneDismissed: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[GIFT_PRO_MILESTONE_DISMISSED] ?: false
  }

  val dismissedPromoId: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[DISMISSED_PROMO_ID] ?: ""
  }

  val showNotePills: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[SHOW_NOTE_PILLS] ?: true
  }

  val showTopFilterTabs: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[SHOW_TOP_FILTER_TABS] ?: true
  }

  val allowScreenshotsInVault: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[ALLOW_SCREENSHOTS_IN_VAULT] ?: false
  }

  val filterPillOrder: Flow<List<String>> = context.dataStore.data.map { prefs ->
    val raw = prefs[FILTER_PILL_ORDER]
    if (raw == null) {
      readFilterPillOrderSync(context)
    } else if (raw.isBlank()) {
      emptyList()
    } else {
      raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
  }

  val swipeToArchive: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[SWIPE_TO_ARCHIVE] ?: false
  }

  val showTransferIconOnHome: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[SHOW_TRANSFER_ICON_HOME] ?: true
  }

  val quickIntentChipsOnLinkShare: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[QUICK_INTENT_CHIPS_LINK_SHARE] ?: true
  }

  val showLockIconOnLockedCards: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[SHOW_LOCK_ICON_ON_LOCKED_CARDS] ?: false
  }

  val quickIntentTags: Flow<List<String>> = context.dataStore.data.map { prefs ->
    val raw = prefs[QUICK_INTENT_TAGS_LIST]
    if (raw == null) {
      SmartLinkUtils.QUICK_INTENT_TAGS
    } else if (raw.isEmpty()) {
      emptyList()
    } else {
      raw.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    }
  }

  val hasMigratedLegacyLinks: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[HAS_MIGRATED_LEGACY_LINKS] ?: false
  }

  val dismissedTelegramPopupId: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[DISMISSED_TELEGRAM_POPUP_ID] ?: ""
  }

  val telegramPopupRemindAfterMs: Flow<Long> = context.dataStore.data.map { prefs ->
    prefs[TELEGRAM_POPUP_REMIND_AFTER_MS] ?: 0L
  }

  val joinedTelegramPopupId: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[JOINED_TELEGRAM_POPUP_ID] ?: ""
  }

  val telegramMilestoneShownId: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[TELEGRAM_MILESTONE_SHOWN_ID] ?: ""
  }

  val dismissedPinnedLinkIds: Flow<Set<String>> = context.dataStore.data.map { prefs ->
    prefs[DISMISSED_PINNED_LINK_IDS] ?: emptySet()
  }

  val hdImageEnabled: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[HD_IMAGE_MODE] ?: false
  }

  val customAboutLogoPath: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[CUSTOM_ABOUT_LOGO_PATH] ?: ""
  }

  val recentWheelColors: Flow<List<Int>> = context.dataStore.data.map { prefs ->
    val raw = prefs[RECENT_WHEEL_COLORS].orEmpty()
    if (raw.isBlank()) {
      emptyList()
    } else {
      raw.split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it != 0 }
        .distinct()
        .take(4)
    }
  }

  val recentNoteTintColors: Flow<List<Int>> = context.dataStore.data.map { prefs ->
    val raw = prefs[RECENT_NOTE_TINT_COLORS].orEmpty()
    if (raw.isBlank()) {
      emptyList()
    } else {
      raw.split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it != 0 }
        .distinct()
        .take(4)
    }
  }

  val shareCardIgHandle: Flow<String> = context.dataStore.data.map { prefs ->
    prefs[SHARE_CARD_IG_HANDLE] ?: ""
  }

  val savedSignatureStrokes: Flow<List<DoodleStrokeData>> = context.dataStore.data.map { prefs ->
    val raw = prefs[SAVED_SIGNATURE_JSON].orEmpty()
    if (raw.isBlank()) {
      emptyList()
    } else {
      runCatching {
        NoteExtrasCodec.decodeStrokesArray(org.json.JSONArray(raw))
      }.getOrDefault(emptyList())
    }
  }

  val isReadModePaged: Flow<Boolean> = context.dataStore.data.map { prefs ->
    prefs[READ_MODE_PAGED] ?: readReadModePagedSync(context)
  }

  suspend fun setThemeMode(mode: String) {
    writeThemeModeSync(context, mode)
    context.dataStore.edit { prefs ->
      prefs[THEME_MODE] = mode
    }
  }

  suspend fun setAccentColor(color: String) {
    context.dataStore.edit { prefs ->
      prefs[ACCENT_COLOR] = color
    }
  }

  suspend fun setIndigoSolid(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[IS_INDIGO_SOLID] = enabled
    }
  }

  suspend fun setSecretPassword(password: String) {
    val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val saltB64 = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
    val hashHex = pbkdf2Hash(password, saltBytes)
    context.dataStore.edit { prefs ->
      prefs[SECRET_PASSWORD_SALT] = saltB64
      prefs[SECRET_PASSWORD_HASH] = hashHex
    }
  }

  suspend fun verifySecretPassword(candidate: String): Boolean {
    if (candidate.isEmpty()) return false
    val prefs = context.dataStore.data.first()
    val storedHash = prefs[SECRET_PASSWORD_HASH] ?: ""
    if (storedHash.isEmpty()) return false
    val storedSalt = prefs[SECRET_PASSWORD_SALT] ?: ""
    return if (storedSalt.isNotEmpty()) {
      val saltBytes = Base64.decode(storedSalt, Base64.NO_WRAP)
      val candidateHash = pbkdf2Hash(candidate, saltBytes)
      MessageDigest.isEqual(candidateHash.toByteArray(), storedHash.toByteArray())
    } else {
      val legacy = legacySha256(candidate)
      MessageDigest.isEqual(legacy.toByteArray(), storedHash.toByteArray())
    }
  }

  suspend fun setGridView(isGrid: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[IS_GRID_VIEW] = isGrid
    }
  }

  suspend fun setDefaultNoteColor(color: String) {
    context.dataStore.edit { prefs ->
      prefs[DEFAULT_NOTE_COLOR] = color
    }
  }

  suspend fun markWelcomeSeeded() {
    context.dataStore.edit { prefs ->
      prefs[HAS_SEEDED_WELCOME] = true
    }
  }

  suspend fun addSavedLabel(label: String) {
    val cleaned = label.trim()
    if (cleaned.isEmpty()) return
    context.dataStore.edit { prefs ->
      val current = prefs[SAVED_LABELS] ?: emptySet()
      prefs[SAVED_LABELS] = current + cleaned
    }
  }

  suspend fun removeSavedLabel(label: String) {
    val cleaned = label.trim()
    if (cleaned.isEmpty()) return
    context.dataStore.edit { prefs ->
      val current = prefs[SAVED_LABELS] ?: emptySet()
      prefs[SAVED_LABELS] = current.filterNot { it.equals(cleaned, ignoreCase = true) }.toSet()
    }
  }

  suspend fun renameSavedLabel(oldLabel: String, newLabel: String) {
    val oldClean = oldLabel.trim()
    val newClean = newLabel.trim()
    if (oldClean.isEmpty() || newClean.isEmpty()) return
    context.dataStore.edit { prefs ->
      val current = prefs[SAVED_LABELS] ?: emptySet()
      val filtered = current.filterNot { it.equals(oldClean, ignoreCase = true) }.toMutableSet()
      if (current.any { it.equals(oldClean, ignoreCase = true) }) {
        filtered.add(newClean)
      }
      prefs[SAVED_LABELS] = filtered
    }
  }

  suspend fun setSortOrder(order: String) {
    context.dataStore.edit { prefs ->
      prefs[SORT_ORDER] = order
    }
  }

  suspend fun setCustomNoteOrder(ids: List<Long>) {
    context.dataStore.edit { prefs ->
      prefs[CUSTOM_NOTE_ORDER] = ids.distinct().joinToString(",")
    }
  }

  suspend fun setEnableSharing(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[ENABLE_SHARING] = enabled
    }
  }

  suspend fun setMoveTickedToBottom(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[MOVE_TICKED_TO_BOTTOM] = enabled
    }
  }

  suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[HAPTIC_FEEDBACK_ENABLED] = enabled
    }
  }

  suspend fun ensureFirstInstallTimeRecorded(): Long {
    var recorded = 0L
    context.dataStore.edit { prefs ->
      val existing = prefs[FIRST_INSTALL_TIME_MS] ?: 0L
      if (existing <= 0L) {
        recorded = System.currentTimeMillis()
        prefs[FIRST_INSTALL_TIME_MS] = recorded
      } else {
        recorded = existing
      }
    }
    return recorded
  }

  suspend fun ensureProToolsInitializedIfNeeded() {
    context.dataStore.edit { prefs ->
      if (prefs[PRO_TOOLS_INITIALIZED] != true) {
        prefs[PRO_SELF_DESTRUCT] = prefs[PRO_SELF_DESTRUCT] ?: true
        prefs[PRO_INLINE_CALC] = prefs[PRO_INLINE_CALC] ?: true
        prefs[PRO_CODE_BLOCKS] = prefs[PRO_CODE_BLOCKS] ?: true
        prefs[PRO_VERSION_HISTORY] = prefs[PRO_VERSION_HISTORY] ?: true
        prefs[PRO_PIN_NOTIFICATION] = prefs[PRO_PIN_NOTIFICATION] ?: true
        prefs[PRO_BIOMETRIC_LOCK] = prefs[PRO_BIOMETRIC_LOCK] ?: true
        prefs[PRO_SMART_LINK_SAVER] = prefs[PRO_SMART_LINK_SAVER] ?: true
        prefs[PRO_BACKGROUND_MUSIC] = prefs[PRO_BACKGROUND_MUSIC] ?: true
        prefs[PRO_TOOLS_INITIALIZED] = true
      }
    }
  }

  suspend fun claimProGift() {
    context.dataStore.edit { prefs ->
      prefs[PRO_SELF_DESTRUCT] = true
      prefs[PRO_INLINE_CALC] = true
      prefs[PRO_CODE_BLOCKS] = true
      prefs[PRO_VERSION_HISTORY] = true
      prefs[PRO_PIN_NOTIFICATION] = true
      prefs[PRO_BIOMETRIC_LOCK] = true
      prefs[PRO_SMART_LINK_SAVER] = true
      prefs[PRO_BACKGROUND_MUSIC] = true
      prefs[PRO_TOOLS_INITIALIZED] = true
      prefs[PRO_GIFT_RESOLVED] = true
      prefs[PRO_GIFT_CLAIMED] = true
    }
  }

  suspend fun dismissProGift() {
    context.dataStore.edit { prefs ->
      prefs[PRO_GIFT_RESOLVED] = true
    }
  }

  suspend fun setAllProFeatures(enabled: Boolean) {
    context.dataStore.edit { prefs ->
      prefs[PRO_SELF_DESTRUCT] = enabled
      prefs[PRO_INLINE_CALC] = enabled
      prefs[PRO_CODE_BLOCKS] = enabled
      prefs[PRO_VERSION_HISTORY] = enabled
      prefs[PRO_PIN_NOTIFICATION] = enabled
      prefs[PRO_BIOMETRIC_LOCK] = enabled
      prefs[PRO_SMART_LINK_SAVER] = enabled
      prefs[PRO_BACKGROUND_MUSIC] = enabled
      prefs[PRO_TOOLS_INITIALIZED] = true
      if (enabled) {
        prefs[PRO_GIFT_RESOLVED] = true
        prefs[PRO_GIFT_CLAIMED] = true
      }
    }
  }

  suspend fun setProSelfDestruct(enabled: Boolean) {
    context.dataStore.edit {
      it[PRO_TOOLS_INITIALIZED] = true
      it[PRO_SELF_DESTRUCT] = enabled
    }
  }

  suspend fun setProInlineCalc(enabled: Boolean) {
    context.dataStore.edit {
      it[PRO_TOOLS_INITIALIZED] = true
      it[PRO_INLINE_CALC] = enabled
    }
  }

  suspend fun setProCodeBlocks(enabled: Boolean) {
    context.dataStore.edit {
      it[PRO_TOOLS_INITIALIZED] = true
      it[PRO_CODE_BLOCKS] = enabled
    }
  }

  suspend fun setProVersionHistory(enabled: Boolean) {
    context.dataStore.edit {
      it[PRO_TOOLS_INITIALIZED] = true
      it[PRO_VERSION_HISTORY] = enabled
    }
  }

  suspend fun setProPinNotification(enabled: Boolean) {
    context.dataStore.edit {
      it[PRO_TOOLS_INITIALIZED] = true
      it[PRO_PIN_NOTIFICATION] = enabled
    }
  }

  suspend fun setProBiometricLock(enabled: Boolean) {
    context.dataStore.edit {
      it[PRO_TOOLS_INITIALIZED] = true
      it[PRO_BIOMETRIC_LOCK] = enabled
    }
  }

  suspend fun setProSmartLinkSaver(enabled: Boolean) {
    context.dataStore.edit {
      it[PRO_TOOLS_INITIALIZED] = true
      it[PRO_SMART_LINK_SAVER] = enabled
    }
  }

  suspend fun setProBackgroundMusic(enabled: Boolean) {
    context.dataStore.edit {
      it[PRO_TOOLS_INITIALIZED] = true
      it[PRO_BACKGROUND_MUSIC] = enabled
    }
  }

  suspend fun setShareCardIgHandle(handle: String) {
    val clean = handle.trim().take(40)
    context.dataStore.edit { it[SHARE_CARD_IG_HANDLE] = clean }
  }

  suspend fun setFontSize(size: String) {
    context.dataStore.edit { it[FONT_SIZE] = normalizeFontSize(size) }
  }

  suspend fun setFontStyle(style: String) {
    context.dataStore.edit { it[FONT_STYLE] = normalizeFontStyle(style) }
  }

  suspend fun getCachedRemoteConfigJson(): String {
    return context.dataStore.data.first()[CACHED_REMOTE_CONFIG_JSON] ?: ""
  }

  suspend fun getLastConfigFetchMs(): Long {
    return context.dataStore.data.first()[LAST_CONFIG_FETCH_MS] ?: 0L
  }

  suspend fun saveCachedRemoteConfig(rawJson: String, fetchedAtMs: Long) {
    context.dataStore.edit { prefs ->
      prefs[CACHED_REMOTE_CONFIG_JSON] = rawJson
      prefs[LAST_CONFIG_FETCH_MS] = fetchedAtMs
    }
  }

  suspend fun getCachedVersionJson(): String {
    return context.dataStore.data.first()[CACHED_VERSION_JSON] ?: ""
  }

  suspend fun getLastVersionFetchMs(): Long {
    return context.dataStore.data.first()[LAST_VERSION_FETCH_MS] ?: 0L
  }

  suspend fun saveCachedVersionInfo(rawJson: String, fetchedAtMs: Long) {
    context.dataStore.edit { prefs ->
      prefs[CACHED_VERSION_JSON] = rawJson
      prefs[LAST_VERSION_FETCH_MS] = fetchedAtMs
    }
  }

  suspend fun dismissAnnouncement(hash: String) {
    context.dataStore.edit { it[DISMISSED_ANNOUNCEMENT_HASH] = hash }
  }

  suspend fun incrementTotalNotesCreated() {
    context.dataStore.edit { prefs ->
      val current = prefs[TOTAL_NOTES_CREATED] ?: 0
      prefs[TOTAL_NOTES_CREATED] = current + 1
    }
  }

  suspend fun dismissStarNudge() {
    context.dataStore.edit { it[STAR_NUDGE_DISMISSED] = true }
  }

  suspend fun dismissGiftProMilestone() {
    context.dataStore.edit { it[GIFT_PRO_MILESTONE_DISMISSED] = true }
  }

  suspend fun dismissPromoCard(id: String) {
    context.dataStore.edit { it[DISMISSED_PROMO_ID] = id }
  }

  suspend fun setShowNotePills(enabled: Boolean) {
    context.dataStore.edit { it[SHOW_NOTE_PILLS] = enabled }
  }

  suspend fun setShowTopFilterTabs(enabled: Boolean) {
    context.dataStore.edit { it[SHOW_TOP_FILTER_TABS] = enabled }
  }

  suspend fun setAllowScreenshotsInVault(enabled: Boolean) {
    context.dataStore.edit { it[ALLOW_SCREENSHOTS_IN_VAULT] = enabled }
  }

  suspend fun setFilterPillOrder(order: List<String>) {
    val cleaned = order.map { it.replace("\n", " ").trim() }.filter { it.isNotEmpty() }.distinct()
    writeFilterPillOrderSync(context, cleaned)
    context.dataStore.edit { it[FILTER_PILL_ORDER] = cleaned.joinToString("\n") }
  }

  suspend fun setSwipeToArchive(enabled: Boolean) {
    context.dataStore.edit { it[SWIPE_TO_ARCHIVE] = enabled }
  }

  suspend fun setShowTransferIconOnHome(enabled: Boolean) {
    context.dataStore.edit { it[SHOW_TRANSFER_ICON_HOME] = enabled }
  }

  suspend fun setQuickIntentChipsOnLinkShare(enabled: Boolean) {
    context.dataStore.edit { it[QUICK_INTENT_CHIPS_LINK_SHARE] = enabled }
  }

  suspend fun setShowLockIconOnLockedCards(enabled: Boolean) {
    context.dataStore.edit { it[SHOW_LOCK_ICON_ON_LOCKED_CARDS] = enabled }
  }

  suspend fun setQuickIntentTags(tags: List<String>) {
    val cleaned = tags.map { it.replace("\n", " ").trim().take(24) }
      .filter { it.isNotEmpty() }
      .distinct()
    context.dataStore.edit { it[QUICK_INTENT_TAGS_LIST] = cleaned.joinToString("\n") }
  }

  suspend fun markLegacyLinksMigrated() {
    context.dataStore.edit { it[HAS_MIGRATED_LEGACY_LINKS] = true }
  }

  suspend fun getCachedGistConfigJson(): String {
    return context.dataStore.data.first()[CACHED_GIST_CONFIG_JSON] ?: ""
  }

  suspend fun saveCachedGistConfig(rawJson: String) {
    context.dataStore.edit { it[CACHED_GIST_CONFIG_JSON] = rawJson }
  }

  suspend fun dismissTelegramPopup(popupId: String) {
    context.dataStore.edit {
      it[DISMISSED_TELEGRAM_POPUP_ID] = popupId
      it[TELEGRAM_POPUP_REMIND_AFTER_MS] = 0L
    }
  }

  suspend fun snoozeTelegramPopup(remindAfterMs: Long) {
    context.dataStore.edit { it[TELEGRAM_POPUP_REMIND_AFTER_MS] = remindAfterMs }
  }

  suspend fun markTelegramPopupJoined(popupId: String) {
    context.dataStore.edit {
      it[JOINED_TELEGRAM_POPUP_ID] = popupId
      it[DISMISSED_TELEGRAM_POPUP_ID] = popupId
      it[TELEGRAM_POPUP_REMIND_AFTER_MS] = 0L
    }
  }

  suspend fun markTelegramMilestoneShown(popupId: String) {
    context.dataStore.edit { it[TELEGRAM_MILESTONE_SHOWN_ID] = popupId }
  }

  suspend fun resetPopupAndHintCounters() {
    context.dataStore.edit {
      it[DISMISSED_TELEGRAM_POPUP_ID] = ""
      it[TELEGRAM_POPUP_REMIND_AFTER_MS] = 0L
      it[JOINED_TELEGRAM_POPUP_ID] = ""
      it[TELEGRAM_MILESTONE_SHOWN_ID] = ""
      it[DISMISSED_ANNOUNCEMENT_HASH] = ""
      it[DISMISSED_PROMO_ID] = ""
      it[STAR_NUDGE_DISMISSED] = false
      it[GIFT_PRO_MILESTONE_DISMISSED] = false
    }
  }

  suspend fun dismissPinnedLink(linkId: String) {
    val clean = linkId.trim()
    if (clean.isEmpty()) return
    context.dataStore.edit { prefs ->
      val current = prefs[DISMISSED_PINNED_LINK_IDS] ?: emptySet()
      prefs[DISMISSED_PINNED_LINK_IDS] = current + clean
    }
  }

  suspend fun setHdImageEnabled(enabled: Boolean) {
    context.dataStore.edit { it[HD_IMAGE_MODE] = enabled }
  }

  suspend fun setCustomAboutLogoPath(path: String) {
    context.dataStore.edit { it[CUSTOM_ABOUT_LOGO_PATH] = path }
  }

  suspend fun recordRecentWheelColor(argb: Int) {
    if (argb == 0) return
    context.dataStore.edit { prefs ->
      val existing = prefs[RECENT_WHEEL_COLORS].orEmpty()
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it != 0 && it != argb }
      val updated = (listOf(argb) + existing).take(4)
      prefs[RECENT_WHEEL_COLORS] = updated.joinToString(",")
    }
  }

  suspend fun recordRecentNoteTintColor(argb: Int) {
    if (argb == 0) return
    context.dataStore.edit { prefs ->
      val existing = prefs[RECENT_NOTE_TINT_COLORS].orEmpty()
        .split(",")
        .mapNotNull { it.trim().toIntOrNull() }
        .filter { it != 0 && it != argb }
      val updated = (listOf(argb) + existing).take(4)
      prefs[RECENT_NOTE_TINT_COLORS] = updated.joinToString(",")
    }
  }

  suspend fun setSavedSignatureStrokes(strokes: List<DoodleStrokeData>) {
    val clean = strokes.filter { it.points.isNotEmpty() }
    val encoded = if (clean.isEmpty()) "" else NoteExtrasCodec.encodeStrokesArray(clean).toString()
    context.dataStore.edit { prefs ->
      prefs[SAVED_SIGNATURE_JSON] = encoded
    }
  }

  suspend fun setReadModePaged(paged: Boolean) {
    writeReadModePagedSync(context, paged)
    context.dataStore.edit { prefs ->
      prefs[READ_MODE_PAGED] = paged
    }
  }

  private fun pbkdf2Hash(password: String, salt: ByteArray): String {
    val spec = PBEKeySpec(password.toCharArray(), salt, 65_536, 256)
    val skf = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
    return skf.generateSecret(spec).encoded.joinToString("") { "%02x".format(it) }
  }

  private fun legacySha256(password: String): String {
    val bytes = MessageDigest.getInstance("SHA-256").digest(password.toByteArray())
    return bytes.joinToString("") { "%02x".format(it) }
  }
}
