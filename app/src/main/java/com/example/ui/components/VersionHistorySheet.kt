package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteVersionSnapshot
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

private enum class DiffLineType { SAME, CHANGED_OR_ADDED, CURRENT_ONLY }

private data class DiffDisplayLine(
  val text: String,
  val type: DiffLineType
)

/**
 * Full scrollable Version Preview Sheet showing complete saved title, full body text,
 * and highlighted line changes vs. the current note before restoring.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VersionHistoryPreviewSheet(
  snapshot: NoteVersionSnapshot,
  currentTitle: String,
  currentContent: String,
  onRestore: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val titleChanged = snapshot.title.trim() != currentTitle.trim()

  val diffLines = remember(snapshot.content, currentContent) {
    buildHighlightedLines(snapshotContent = snapshot.content, currentContent = currentContent)
  }

  val changedBg = Color(0xFF10B981).copy(alpha = if (colors.isDark) 0.20f else 0.14f)
  val changedAccent = if (colors.isDark) Color(0xFF34D399) else Color(0xFF047857)
  val removedBg = colors.doodlePink.copy(alpha = if (colors.isDark) 0.16f else 0.11f)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(start = 20.dp, end = 20.dp, bottom = 22.dp)
        .testTag("version_preview_sheet"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Saved Version Preview",
            style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = colors.text
          )
          Text(
            text = formatVersionTimestamp(snapshot.timestamp),
            style = VeilTextStyles.meta.copy(fontWeight = FontWeight.Medium),
            color = colors.accent
          )
        }
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(changedBg)
            .padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
          Text(
            text = "Changes highlighted",
            style = VeilTextStyles.labelChip.copy(fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold),
            color = changedAccent
          )
        }
      }

      HorizontalDivider(color = colors.accentSoft, thickness = 1.dp)

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 180.dp, max = 420.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(colors.bg)
          .border(1.dp, colors.accentSoft, RoundedCornerShape(16.dp))
          .verticalScroll(rememberScrollState())
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        // Saved Title
        val titleText = snapshot.title.ifBlank { "(Untitled)" }
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .then(
              if (titleChanged) {
                Modifier
                  .clip(RoundedCornerShape(10.dp))
                  .background(changedBg)
                  .padding(horizontal = 10.dp, vertical = 6.dp)
              } else {
                Modifier
              }
            )
        ) {
          if (titleChanged) {
            Text(
              text = "TITLE UPDATED",
              style = VeilTextStyles.labelChip.copy(fontSize = 9.5.sp, fontWeight = FontWeight.Bold),
              color = changedAccent
            )
          }
          Text(
            text = titleText,
            style = VeilTextStyles.editorTitle.copy(fontSize = 19.sp),
            color = colors.text
          )
        }

        HorizontalDivider(color = colors.accentSoft.copy(alpha = 0.7f), thickness = 1.dp)

        if (diffLines.isEmpty()) {
          Text(
            text = "(Empty note body)",
            style = VeilTextStyles.cardBody,
            color = colors.muted
          )
        } else {
          diffLines.forEach { line ->
            when (line.type) {
              DiffLineType.SAME -> {
                Text(
                  text = line.text.ifEmpty { " " },
                  style = VeilTextStyles.cardBody.copy(fontSize = 14.5.sp, lineHeight = 21.sp),
                  color = colors.text,
                  modifier = Modifier.fillMaxWidth()
                )
              }
              DiffLineType.CHANGED_OR_ADDED -> {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(changedBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                  Text(
                    text = line.text.ifEmpty { " " },
                    style = VeilTextStyles.cardBody.copy(
                      fontSize = 14.5.sp,
                      lineHeight = 21.sp,
                      fontWeight = FontWeight.Medium
                    ),
                    color = colors.text
                  )
                }
              }
              DiffLineType.CURRENT_ONLY -> {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(removedBg)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                  Text(
                    text = "Current draft only: ${line.text}",
                    style = VeilTextStyles.meta.copy(fontSize = 12.5.sp),
                    color = colors.doodlePink
                  )
                }
              }
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(2.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .weight(1f)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, colors.accentSoft, RoundedCornerShape(14.dp))
            .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button, onClick = onDismiss)
            .testTag("version_preview_back_button"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Back",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp),
            color = colors.text
          )
        }
        Box(
          modifier = Modifier
            .weight(1.4f)
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.accent)
            .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button, onClick = onRestore)
            .testTag("version_preview_restore_button"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Restore Version",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
            color = colors.onAccent
          )
        }
      }
    }
  }
}

private fun buildHighlightedLines(snapshotContent: String, currentContent: String): List<DiffDisplayLine> {
  if (snapshotContent.isBlank() && currentContent.isBlank()) return emptyList()
  val snapLines = if (snapshotContent.isEmpty()) emptyList() else snapshotContent.split("\n")
  val curSet = currentContent.split("\n").map { it.trim() }.filter { it.isNotEmpty() }.toSet()
  val snapSet = snapLines.map { it.trim() }.filter { it.isNotEmpty() }.toSet()

  val result = mutableListOf<DiffDisplayLine>()
  snapLines.forEach { line ->
    val trimmed = line.trim()
    val type = if (trimmed.isEmpty() || curSet.contains(trimmed)) {
      DiffLineType.SAME
    } else {
      DiffLineType.CHANGED_OR_ADDED
    }
    result.add(DiffDisplayLine(text = line, type = type))
  }
  currentContent.split("\n").forEach { curLine ->
    val trimmed = curLine.trim()
    if (trimmed.isNotEmpty() && !snapSet.contains(trimmed)) {
      result.add(DiffDisplayLine(text = trimmed, type = DiffLineType.CURRENT_ONLY))
    }
  }
  return result
}
