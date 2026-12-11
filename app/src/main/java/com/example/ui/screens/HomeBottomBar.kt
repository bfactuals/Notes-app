package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilEasing
import com.example.ui.theme.VeilThemeTokens

@Composable
fun VeilBottomBar(
  showFloatingPill: Boolean = true,
  isLinksMode: Boolean = false,
  drawingEnabled: Boolean = true,
  onChecklistClick: () -> Unit,
  onDrawClick: () -> Unit,
  onVoiceClick: () -> Unit,
  onCreateNote: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val haptic = LocalHapticFeedback.current

  val fabInteraction = remember { MutableInteractionSource() }
  val isFabPressed by fabInteraction.collectIsPressedAsState()
  val fabScale by animateFloatAsState(
    targetValue = if (isFabPressed && !reduceMotion) 0.88f else 1f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium
    ),
    label = "fab_spring_scale"
  )

  val pillShape = RoundedCornerShape(28.dp)
  val pillEnter = if (reduceMotion) {
    fadeIn(tween(0))
  } else {
    slideInVertically(
      animationSpec = spring(
        dampingRatio = Spring.DampingRatioLowBouncy,
        stiffness = Spring.StiffnessMedium
      )
    ) { it + 48 } + fadeIn(tween(180, easing = VeilEasing))
  }
  val pillExit = if (reduceMotion) {
    fadeOut(tween(0))
  } else {
    slideOutVertically(
      animationSpec = tween(durationMillis = 190, easing = VeilEasing)
    ) { it + 48 } + fadeOut(tween(160, easing = VeilEasing))
  }

  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
  ) {
    AnimatedVisibility(
      visible = showFloatingPill,
      enter = pillEnter,
      exit = pillExit,
      modifier = Modifier.align(Alignment.BottomStart)
    ) {
      Row(
        modifier = Modifier
          .height(56.dp)
          .shadow(
            elevation = 10.dp,
            shape = pillShape,
            ambientColor = colors.bottomBarShadow,
            spotColor = colors.bottomBarShadow
          )
          .clip(pillShape)
          .background(colors.surface)
          .border(
            width = 1.dp,
            color = colors.hiddenBorder.copy(alpha = if (colors.isDark) 0.4f else 0.25f),
            shape = pillShape
          )
          .padding(horizontal = 6.dp)
          .testTag("home_floating_action_pill"),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
      ) {
        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.88f, hapticOnClick = true, onClick = onChecklistClick)
            .semantics { contentDescription = "New checklist note" }
            .testTag("quick_checklist_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Checklist(tint = colors.text, size = 22.dp)
        }

        if (drawingEnabled) {
          Box(
            modifier = Modifier
              .size(48.dp)
              .clip(CircleShape)
              .tactilePress(scaleDown = 0.88f, hapticOnClick = true, onClick = onDrawClick)
              .semantics { contentDescription = "New drawing note" }
              .testTag("quick_draw_button"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.Pen(tint = colors.text, size = 22.dp)
          }
        }

        Box(
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.88f, hapticOnClick = true, onClick = onVoiceClick)
            .semantics { contentDescription = "New voice note" }
            .testTag("quick_voice_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Mic(tint = colors.text, size = 22.dp)
        }
      }
    }

    Box(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .size(56.dp)
        .graphicsLayer {
          scaleX = fabScale
          scaleY = fabScale
        }
        .shadow(
          elevation = 12.dp,
          shape = CircleShape,
          ambientColor = colors.fabShadow,
          spotColor = colors.fabShadow
        )
        .clip(CircleShape)
        .background(colors.accent)
        .clickable(
          interactionSource = fabInteraction,
          indication = ripple(color = colors.onAccent),
          role = Role.Button,
          onClickLabel = if (isLinksMode) "Save new link" else "Create new note",
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onCreateNote()
          }
        )
        .semantics { contentDescription = if (isLinksMode) "Save new link" else "Create new note" }
        .testTag("fab_create_note"),
      contentAlignment = Alignment.Center
    ) {
      VeilIcons.Plus(tint = colors.onAccent, size = 26.dp)
    }
  }
}
