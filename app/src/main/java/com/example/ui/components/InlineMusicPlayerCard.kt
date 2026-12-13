package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Compact inline Music player card rendered inside NoteEditorBody.
 * Centered vertically on empty audio-only notes, or placed at the top right below Title when text exists.
 */
@Composable
fun InlineMusicPlayerCard(
  musicState: NoteMusicState,
  tonalSurfaceColor: Color,
  contentInk: Color,
  mutedInk: Color,
  onTogglePlay: () -> Unit,
  onOpenSheet: () -> Unit,
  onStopAndClose: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val borderColor = contentInk.copy(alpha = 0.12f)
  val isMySong = musicState.mode == MusicSourceMode.MY_SONG && musicState.songPath.isNotBlank()
  val trackTitle = if (isMySong) {
    musicState.songName.ifBlank { "My Song" }
  } else {
    musicState.activeCalmTrack.label
  }
  val modeSubtitle = if (isMySong) "My Song" else "Calm Sounds"
  val statusText = if (musicState.isPlaying) "Playing" else "Paused"

  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(16.dp))
      .background(tonalSurfaceColor)
      .border(1.dp, borderColor, RoundedCornerShape(16.dp))
      .clickable(role = Role.Button, onClick = onOpenSheet)
      .padding(horizontal = 10.dp, vertical = 8.dp)
      .testTag("inline_music_player_card"),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(10.dp)
  ) {
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(CircleShape)
        .background(colors.accent)
        .clickable(role = Role.Button, onClick = onTogglePlay)
        .semantics { contentDescription = if (musicState.isPlaying) "Pause music" else "Play music" }
        .testTag("inline_music_play_toggle"),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = if (musicState.isPlaying) "❚❚" else "▶",
        color = colors.onAccent,
        fontSize = 14.sp,
        fontWeight = FontWeight.Bold
      )
    }

    Column(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
      Text(
        text = trackTitle,
        style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
        color = contentInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = "$modeSubtitle · $statusText",
        style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
        color = mutedInk,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }

    IconButton(
      onClick = onStopAndClose,
      modifier = Modifier
        .size(42.dp)
        .semantics { contentDescription = "Stop music" }
        .testTag("inline_music_stop_button")
    ) {
      VeilIcons.Close(tint = mutedInk, size = 18.dp)
    }
  }
}
