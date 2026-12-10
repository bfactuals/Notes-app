package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.NoteEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class HomeToastState(
  val key: Long,
  val message: String,
  val archivedNotes: List<NoteEntity>,
  val showUndo: Boolean
)

class HomeToastController(
  val getToastState: () -> HomeToastState?,
  val showToast: (message: String, archived: List<NoteEntity>, durationMs: Long) -> Unit,
  val dismissToast: () -> Unit
)

@Composable
fun rememberHomeToastController(
  scope: CoroutineScope
): HomeToastController {
  var toastState by remember { mutableStateOf<HomeToastState?>(null) }
  var toastDismissJob by remember { mutableStateOf<Job?>(null) }

  val show: (String, List<NoteEntity>, Long) -> Unit = { message, archived, durationMs ->
    toastDismissJob?.cancel()
    val key = System.currentTimeMillis()
    toastState = HomeToastState(
      key = key,
      message = message,
      archivedNotes = archived,
      showUndo = archived.isNotEmpty()
    )
    toastDismissJob = scope.launch {
      delay(durationMs)
      if (toastState?.key == key) {
        toastState = null
      }
    }
  }

  val dismiss: () -> Unit = {
    toastDismissJob?.cancel()
    toastState = null
  }

  return remember {
    HomeToastController(
      getToastState = { toastState },
      showToast = show,
      dismissToast = dismiss
    )
  }
}
