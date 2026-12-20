package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.example.data.NoteImageHelper
import com.example.ui.components.formatReminderChip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import java.io.File

class NoteEditorMediaController(
  val pickImages: () -> Unit,
  val requestCameraCapture: () -> Unit,
  val requestVoiceInput: () -> Unit,
  val requestVoiceNoteRecording: () -> Unit,
  val applyReminderWithPermission: (Long) -> Unit,
  val requestNotificationPermission: ((Boolean) -> Unit) -> Unit
)

@Composable
fun rememberNoteEditorMediaController(
  context: Context,
  scope: CoroutineScope,
  snackbarHostState: SnackbarHostState,
  isChecklistMode: Boolean,
  isHdImage: Boolean = false,
  onAppendContentText: (String) -> Unit,
  onAddChecklistItem: (String) -> Unit,
  onOpenVoiceRecorder: () -> Unit = {},
  onImagesPickedForPreview: (List<android.net.Uri>) -> Unit = {},
  onImagesAdded: (List<String>) -> Unit,
  onSetReminderTime: (Long) -> Unit,
  onExternalPickerLaunch: () -> Unit = {}
): NoteEditorMediaController {
  var pendingCameraFile by remember { mutableStateOf<File?>(null) }
  var pendingReminderTs by remember { mutableStateOf<Long?>(null) }
  var pendingNotificationCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
  val latestIsHdImage by rememberUpdatedState(isHdImage)
  val latestIsChecklistMode by rememberUpdatedState(isChecklistMode)
  val latestOnAppendContentText by rememberUpdatedState(onAppendContentText)
  val latestOnAddChecklistItem by rememberUpdatedState(onAddChecklistItem)
  val latestOnOpenVoiceRecorder by rememberUpdatedState(onOpenVoiceRecorder)
  val latestOnImagesPickedForPreview by rememberUpdatedState(onImagesPickedForPreview)
  val latestOnImagesAdded by rememberUpdatedState(onImagesAdded)
  val latestOnExternalPickerLaunch by rememberUpdatedState(onExternalPickerLaunch)

  val pickImagesLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
  ) { uris ->
    if (uris.isNotEmpty()) {
      latestOnImagesPickedForPreview(uris)
    }
  }

  val takePictureLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.TakePicture()
  ) { success ->
    val file = pendingCameraFile
    pendingCameraFile = null
    if (success && file != null && file.exists() && file.length() > 0L) {
      val hdSnapshot = latestIsHdImage
      scope.launch {
        val optimizedPath = NoteImageHelper.compressCameraImageFile(file, isHd = hdSnapshot)
        if (!optimizedPath.isNullOrBlank()) {
          latestOnImagesAdded(listOf(optimizedPath))
        }
      }
    } else if (file != null && file.exists()) {
      file.delete()
    }
  }

  fun launchCameraCapture() {
    runCatching {
      val (file, uri) = NoteImageHelper.createCameraImageFile(context)
      pendingCameraFile = file
      latestOnExternalPickerLaunch()
      takePictureLauncher.launch(uri)
    }.onFailure {
      scope.launch {
        snackbarHostState.showSnackbar("Camera is not available on this device.")
      }
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      launchCameraCapture()
    } else {
      scope.launch {
        snackbarHostState.showSnackbar("Camera permission is needed to take a photo.")
      }
    }
  }

  fun requestCameraCapture() {
    val hasPerm = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.CAMERA
    ) == PackageManager.PERMISSION_GRANTED
    if (hasPerm) launchCameraCapture() else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
  }

  val speechLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.StartActivityForResult()
  ) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data
        ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
        ?.firstOrNull()
        ?.trim()
      if (!spoken.isNullOrEmpty()) {
        if (latestIsChecklistMode) {
          latestOnAddChecklistItem(spoken)
        } else {
          latestOnAppendContentText(spoken)
        }
      }
    }
  }

  fun launchVoiceDictation() {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
      putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
      putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your note")
    }
    runCatching {
      latestOnExternalPickerLaunch()
      speechLauncher.launch(intent)
    }.onFailure {
      scope.launch {
        snackbarHostState.showSnackbar("Voice dictation is not available on this device.")
      }
    }
  }

  var pendingAudioActionIsRecord by remember { mutableStateOf(false) }

  val audioPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    if (granted) {
      if (pendingAudioActionIsRecord) latestOnOpenVoiceRecorder() else launchVoiceDictation()
    } else {
      scope.launch {
        snackbarHostState.showSnackbar("Microphone permission is needed for Voice.")
      }
    }
  }

  fun requestVoiceInput() {
    pendingAudioActionIsRecord = false
    val hasPerm = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
    if (hasPerm) launchVoiceDictation() else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
  }

  fun requestVoiceNoteRecording() {
    pendingAudioActionIsRecord = true
    val hasPerm = ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED
    if (hasPerm) latestOnOpenVoiceRecorder() else audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
  }

  val notificationPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    val ts = pendingReminderTs
    pendingReminderTs = null
    if (ts != null) {
      onSetReminderTime(ts)
      scope.launch {
        snackbarHostState.showSnackbar(
          if (granted) "Reminder set for ${formatReminderChip(ts)}."
          else "Reminder saved. Enable notifications in Settings for alerts."
        )
      }
    }
    val cb = pendingNotificationCallback
    pendingNotificationCallback = null
    cb?.invoke(granted)
  }

  fun applyReminderWithPermission(ts: Long) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val hasPerm = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
      if (!hasPerm) {
        pendingReminderTs = ts
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    onSetReminderTime(ts)
    scope.launch {
      snackbarHostState.showSnackbar("Reminder set for ${formatReminderChip(ts)}.")
    }
  }

  fun requestNotificationPermission(onResult: (Boolean) -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val hasPerm = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS
      ) == PackageManager.PERMISSION_GRANTED
      if (!hasPerm) {
        pendingNotificationCallback = onResult
        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        return
      }
    }
    onResult(true)
  }

  return remember {
    NoteEditorMediaController(
      pickImages = {
        latestOnExternalPickerLaunch()
        pickImagesLauncher.launch(
          PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
      },
      requestCameraCapture = ::requestCameraCapture,
      requestVoiceInput = ::requestVoiceInput,
      requestVoiceNoteRecording = ::requestVoiceNoteRecording,
      applyReminderWithPermission = ::applyReminderWithPermission,
      requestNotificationPermission = ::requestNotificationPermission
    )
  }
}
