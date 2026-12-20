package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CodeBlockData
import com.example.ui.components.CopyableCodeBlockCard
import com.example.ui.components.DetectedUrl
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.relocation.BringIntoViewResponder
import androidx.compose.foundation.relocation.bringIntoViewResponder
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun NoteEditorCodeBlocksSection(
  codeBlocks: List<CodeBlockData>,
  isReadOnlyMode: Boolean,
  allowCopy: Boolean = true,
  isSensitiveCopy: Boolean = false,
  tonalSurfaceColor: Color = VeilThemeTokens.colors.bg,
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  isColoredNote: Boolean = false,
  onUpdateCodeBlock: (Long, String) -> Unit,
  onDeleteCodeBlock: (Long) -> Unit,
  modifier: Modifier = Modifier
) {
  var hasFocusedChild by remember { mutableStateOf(false) }
  val responder = remember {
    object : BringIntoViewResponder {
      override fun calculateRectForParent(localRect: Rect): Rect = localRect
      override suspend fun bringChildIntoView(localRect: () -> Rect?) {
        // Ignore spurious layout bringIntoView calls unless a code block is actually focused
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .onFocusChanged { hasFocusedChild = it.hasFocus }
      .then(if (!hasFocusedChild) Modifier.bringIntoViewResponder(responder) else Modifier),
    verticalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    codeBlocks.forEach { block ->
      CopyableCodeBlockCard(
        block = block,
        isReadOnlyMode = isReadOnlyMode,
        allowCopy = allowCopy,
        isSensitiveCopy = isSensitiveCopy,
        tonalSurfaceColor = tonalSurfaceColor,
        contentInk = contentInk,
        mutedInk = mutedInk,
        isColoredNote = isColoredNote,
        onTextChange = { updatedText -> onUpdateCodeBlock(block.id, updatedText) },
        onDelete = { onDeleteCodeBlock(block.id) }
      )
    }
  }
}

@Composable
fun NoteEditorLinksSection(
  detectedUrls: List<DetectedUrl>,
  tonalSurfaceColor: Color,
  allowCopy: Boolean = true,
  onOpenUrl: (String) -> Unit,
  onCopyUrl: (String) -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors

  LazyRow(
    modifier = modifier
      .fillMaxWidth()
      .testTag("detected_links_row"),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    items(detectedUrls.distinctBy { it.launchUrl }) { link ->
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(14.dp))
          .background(tonalSurfaceColor)
          .padding(start = 10.dp, end = if (allowCopy) 4.dp else 10.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
      ) {
        Row(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .tactilePress(scaleDown = 0.95f, hapticOnClick = true) {
              onOpenUrl(link.launchUrl)
            }
            .padding(vertical = 3.dp, horizontal = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          VeilIcons.LinkOutline(tint = colors.accent, size = 14.dp)
          Text(
            text = link.displayText,
            style = VeilTextStyles.labelChip,
            color = colors.text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 190.dp)
          )
        }

        if (allowCopy) {
          Box(
            modifier = Modifier
              .width(1.dp)
              .height(16.dp)
              .background(colors.muted.copy(alpha = 0.25f))
          )

          Box(
            modifier = Modifier
              .size(28.dp)
              .clip(CircleShape)
              .tactilePress(scaleDown = 0.88f, hapticOnClick = true, role = Role.Button) {
                onCopyUrl(link.launchUrl)
              }
              .semantics { contentDescription = "Copy link ${link.displayText}" }
              .testTag("copy_link_button_${link.launchUrl.hashCode()}"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.CopyOutline(tint = colors.accent, size = 14.dp)
          }
        }
      }
    }
  }
}
