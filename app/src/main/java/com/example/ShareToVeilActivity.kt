package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.backup.DriveBackupWorker
import com.example.data.BackupPreferences
import com.example.data.LinkPlatform
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteExtrasData
import com.example.data.NoteReminderScheduler
import com.example.data.NoteRepository
import com.example.data.SavedLinkData
import com.example.data.SmartLinkUtils
import com.example.data.VeilDatabase
import com.example.data.VeilPreferences
import com.example.share.VeilPackageCodec
import com.example.ui.screens.ShareToVeilBottomSheetContent
import com.example.ui.theme.VeilTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ShareToVeilActivity : ComponentActivity() {

  private data class PendingShareSave(
    val reason: String,
    val intentTag: String,
    val reminderPreset: String,
    val saveToVault: Boolean
  )

  private var sharedRawTextState = mutableStateOf("")
  private var sharedSubjectState = mutableStateOf("")

  override fun onCreate(savedInstanceState: Bundle?) {
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)

    val streamUri = extractStreamUri(intent)
    if (streamUri != null) {
      intent?.data = null
      intent?.action = ""
      intent?.clipData = null
      intent?.removeExtra(Intent.EXTRA_STREAM)
      handleIncomingSharedStream(streamUri)
      return
    }

    if (!extractIntentPayload(intent)) {
      val hasNonTextType = intent?.type?.let { !it.startsWith("text/", ignoreCase = true) } == true
      val msg = if (hasNonTextType) VeilPackageCodec.INVALID_VEIL_FILE_MESSAGE else "Nothing to save"
      Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
      finish()
      return
    }

    val prefs = VeilPreferences(applicationContext)
    val repo = NoteRepository(VeilDatabase.getDatabase(applicationContext).noteDao())

    setContent {
      val themeMode by prefs.themeMode.collectAsState(initial = "system")
      val accentColor by prefs.accentColor.collectAsState(initial = "indigo")
      val isIndigoSolid by prefs.isIndigoSolid.collectAsState(initial = false)
      val hapticEnabled by prefs.hapticFeedbackEnabled.collectAsState(initial = true)
      val fontSize by prefs.fontSize.collectAsState(initial = "medium")
      val fontStyle by prefs.fontStyle.collectAsState(initial = "sans")
      val secretPasswordHash by prefs.secretPasswordHash.collectAsState(initial = "")
      val defaultColor by prefs.defaultNoteColor.collectAsState(initial = "plain")
      val showQuickIntentChips by prefs.quickIntentChipsOnLinkShare.collectAsState(initial = true)
      val quickIntentTags by prefs.quickIntentTags.collectAsState(initial = SmartLinkUtils.QUICK_INTENT_TAGS)

      val systemDark = isSystemInDarkTheme()
      val isOled = themeMode == "oled"
      val isDark = when (themeMode) {
        "dark", "oled" -> true
        "light" -> false
        else -> systemDark
      }

      val rawText = sharedRawTextState.value
      val rawSubject = sharedSubjectState.value

      val parsedPair = remember(rawText) {
        SmartLinkUtils.buildSavedLink(rawText)
      }
      val baseSavedLink = parsedPair?.first
      val trackingStripped = parsedPair?.second == true
      val cleanUrl = baseSavedLink?.cleanUrl.orEmpty()
      val domain = baseSavedLink?.domain ?: "Quick Note"
      val platform = if (baseSavedLink != null) {
        LinkPlatform.fromId(baseSavedLink.platformId)
      } else {
        LinkPlatform.WEB
      }

      val scope = rememberCoroutineScope()
      var pendingSave by remember { mutableStateOf<PendingShareSave?>(null) }

      fun commitSave(payload: PendingShareSave) {
        scope.launch {
          val now = System.currentTimeMillis()
          val reminderAtMs = SmartLinkUtils.computeWatchLaterMillis(payload.reminderPreset, now)
          val reasonTrimmed = payload.reason.trim()
          val tagTrimmed = payload.intentTag.trim()
          val finalSavedLink = if (cleanUrl.isNotBlank()) {
            SavedLinkData(
              cleanUrl = cleanUrl,
              domain = domain,
              platformId = platform.id,
              reason = reasonTrimmed,
              intentTag = tagTrimmed
            )
          } else null

          val isLink = cleanUrl.isNotBlank()
          val noteTitle = when {
            reasonTrimmed.isNotBlank() -> reasonTrimmed
            isLink -> domain
            else -> rawSubject.trim().ifBlank { "Shared note" }
          }
          val noteBody = if (isLink) "" else rawText.trim()
          val extrasJson = NoteExtrasCodec.encode(
            NoteExtrasData(savedLink = finalSavedLink)
          )

          val insertedId = withContext(Dispatchers.IO) {
            val nextSort = repo.getMinSortOrder() - 1
            val entity = NoteEntity(
              title = noteTitle,
              content = noteBody,
              color = defaultColor,
              isPinned = false,
              isHidden = payload.saveToVault,
              labels = tagTrimmed,
              checklistJson = extrasJson,
              reminderTime = reminderAtMs,
              sortOrder = nextSort,
              createdAt = now,
              updatedAt = now,
              isLinkCard = isLink,
              sourcePlatform = if (isLink) platform.id else "",
              cleanUrl = if (isLink) cleanUrl else "",
              intentTag = if (isLink) tagTrimmed else "",
              reasonNote = if (isLink) reasonTrimmed else ""
            )
            val newId = repo.insertNote(entity)
            prefs.incrementTotalNotesCreated()
            if (tagTrimmed.isNotEmpty()) {
              prefs.addSavedLabel(tagTrimmed)
            }
            val existingOrder = prefs.customNoteOrder.first()
            if (existingOrder.isNotEmpty()) {
              prefs.setCustomNoteOrder(listOf(newId) + existingOrder)
            }
            val backupCfg = BackupPreferences(applicationContext).getConfigSnapshot()
            if (backupCfg.isAutoBackupReady) {
              DriveBackupWorker.scheduleDebouncedBackup(applicationContext)
            }
            newId
          }

          if (reminderAtMs > now && insertedId > 0L) {
            NoteReminderScheduler.scheduleReminder(
              context = applicationContext,
              noteId = insertedId,
              title = noteTitle,
              preview = if (cleanUrl.isNotBlank()) domain else noteBody,
              triggerAtMillis = reminderAtMs,
              openUrl = cleanUrl
            )
          }

          val toastMsg = if (payload.saveToVault) {
            "Saved to Stealth Vault"
          } else if (reminderAtMs > now) {
            "Saved with reminder"
          } else {
            "Saved to Veil"
          }
          Toast.makeText(this@ShareToVeilActivity, toastMsg, Toast.LENGTH_SHORT).show()
          finish()
        }
      }

      val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
      ) { _ ->
        val pending = pendingSave
        pendingSave = null
        if (pending != null) {
          commitSave(pending)
        }
      }

      VeilTheme(
        darkTheme = isDark,
        oledBlack = isOled,
        accentColor = accentColor,
        isIndigoSolid = isIndigoSolid,
        hapticEnabled = hapticEnabled,
        fontSize = fontSize,
        fontStyle = fontStyle
      ) {
        ShareToVeilBottomSheetContent(
          cleanUrl = cleanUrl,
          domain = domain,
          platform = platform,
          trackingStripped = trackingStripped,
          initialSubject = rawSubject,
          hasStealthVaultPassword = secretPasswordHash.isNotEmpty(),
          showQuickIntentChips = showQuickIntentChips,
          intentTags = quickIntentTags,
          onUpdateIntentTags = { updated ->
            scope.launch { prefs.setQuickIntentTags(updated) }
          },
          onDismiss = { finish() },
          onSave = { reason, intentTag, reminderPreset, saveToVault ->
            val payload = PendingShareSave(
              reason = reason,
              intentTag = intentTag,
              reminderPreset = reminderPreset,
              saveToVault = saveToVault
            )
            val needsNotifPermission = reminderPreset.isNotBlank() &&
              Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
              ContextCompat.checkSelfPermission(
                this@ShareToVeilActivity,
                Manifest.permission.POST_NOTIFICATIONS
              ) != PackageManager.PERMISSION_GRANTED

            if (needsNotifPermission) {
              pendingSave = payload
              notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
              commitSave(payload)
            }
          }
        )
      }
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    val streamUri = extractStreamUri(intent)
    if (streamUri != null) {
      handleIncomingSharedStream(streamUri)
    } else {
      extractIntentPayload(intent)
    }
  }

  @Suppress("DEPRECATION")
  private fun extractStreamUri(incoming: Intent?): Uri? {
    if (incoming?.action != Intent.ACTION_SEND) return null
    val extraStream: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      incoming.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
    } else {
      incoming.getParcelableExtra(Intent.EXTRA_STREAM)
    }
    if (extraStream != null) return extraStream
    val clipUri = incoming.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    if (clipUri != null) return clipUri
    return incoming.data
  }

  private fun handleIncomingSharedStream(uri: Uri) {
    lifecycleScope.launch {
      val staged = withContext(Dispatchers.IO) {
        VeilPackageCodec.stageValidatedVeilUriToCache(applicationContext, uri)
      }
      staged.onSuccess { cachedFile ->
        val launch = Intent(this@ShareToVeilActivity, MainActivity::class.java).apply {
          action = MainActivity.ACTION_OPEN_STAGED_VEIL
          putExtra(MainActivity.EXTRA_STAGED_VEIL_PATH, cachedFile.absolutePath)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(launch)
        finish()
      }.onFailure {
        Toast.makeText(
          this@ShareToVeilActivity,
          VeilPackageCodec.INVALID_VEIL_FILE_MESSAGE,
          Toast.LENGTH_SHORT
        ).show()
        finish()
      }
    }
  }

  private fun extractIntentPayload(incoming: Intent?): Boolean {
    if (incoming?.action != Intent.ACTION_SEND) return false
    val text = incoming.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
    val subject = incoming.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim()
    if (text.isEmpty() && subject.isEmpty()) return false
    sharedRawTextState.value = text.ifBlank { subject }
    sharedSubjectState.value = subject
    return true
  }
}
