package com.example.ui.components

import androidx.compose.runtime.Composable
import kotlinx.coroutines.flow.StateFlow

/**
 * Compatibility facade delegating to NoteMusicEngine and NoteMusicSheet.
 */
object AmbientMusicEngine {
  val state: StateFlow<NoteMusicState> get() = NoteMusicEngine.state
  fun stop() = NoteMusicEngine.stop()
}

@Composable
fun AmbientMusicSheet(onDismiss: () -> Unit, onMessage: (String) -> Unit = {}) {
  NoteMusicSheet(onDismiss = onDismiss, onMessage = onMessage)
}
