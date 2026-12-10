package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.ui.components.NoteBackgroundPatternOverlay
import com.example.ui.theme.VeilThemeTokens
import kotlin.math.roundToInt

@Composable
fun FloatingDragNoteCardOverlay(
  activeDragNote: NoteEntity,
  activeDragBounds: Rect,
  gridContainerTopLeftInRoot: Offset,
  dragTotalDelta: Offset,
  reduceMotion: Boolean,
  moveTickedToBottom: Boolean,
  selfDestructEnabled: Boolean,
  showNotePills: Boolean = true,
  showLockIconOnLockedCards: Boolean = false
) {
  val colors = VeilThemeTokens.colors
  val density = LocalDensity.current
  val cardShape = RoundedCornerShape(16.dp)
  val cardBg = colors.noteCardColor(activeDragNote.color)
  val extras = NoteExtrasCodec.decode(activeDragNote.checklistJson)

  val dragScale by animateFloatAsState(
    targetValue = if (reduceMotion) 1f else 1.04f,
    animationSpec = spring(
      dampingRatio = Spring.DampingRatioMediumBouncy,
      stiffness = Spring.StiffnessMedium
    ),
    label = "floating_drag_scale"
  )

  val localTopLeft = activeDragBounds.topLeft - gridContainerTopLeftInRoot + dragTotalDelta
  val widthDp = with(density) { activeDragBounds.width.toDp() }
  val heightDp = with(density) { activeDragBounds.height.toDp() }

  Box(
    modifier = Modifier
      .zIndex(20f)
      .offset {
        IntOffset(
          x = localTopLeft.x.roundToInt(),
          y = localTopLeft.y.roundToInt()
        )
      }
      .size(width = widthDp, height = heightDp)
      .graphicsLayer {
        scaleX = dragScale
        scaleY = dragScale
        alpha = 0.96f
      }
      .shadow(
        elevation = 14.dp,
        shape = cardShape,
        ambientColor = colors.toolbarShadow,
        spotColor = colors.toolbarShadow
      )
      .clip(cardShape)
      .background(cardBg)
      .border(1.5.dp, colors.accent.copy(alpha = 0.65f), cardShape)
  ) {
    NoteBackgroundPatternOverlay(
      pattern = extras.backgroundPattern,
      tint = colors.text,
      alphaScale = 0.9f,
      modifier = Modifier.matchParentSize()
    )
    Box(modifier = Modifier.padding(14.dp)) {
      NoteCardContent(
        note = activeDragNote,
        isHiddenStyle = false,
        moveTickedToBottom = moveTickedToBottom,
        showSelfDestructBadge = selfDestructEnabled,
        showNotePills = showNotePills,
        showLockIconOnLockedCards = showLockIconOnLockedCards
      )
    }
  }
}
