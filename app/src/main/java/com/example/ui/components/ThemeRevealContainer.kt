package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.example.ui.theme.VeilThemeTokens

/**
 * Full-bleed background container that centers the mobile-first Veil layout
 * (max-width 480dp on larger screens) using smooth theme-synchronized color transitions
 * without any screen-blocking overlays or jarring wave animations.
 */
@Composable
fun ThemeRevealContainer(
  revealTrigger: Int,
  revealOrigin: Offset,
  isDarkTheme: Boolean,
  content: @Composable () -> Unit
) {
  val colors = VeilThemeTokens.colors

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(colors.bg),
    contentAlignment = Alignment.TopCenter
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 480.dp)
    ) {
      content()
    }
  }
}
