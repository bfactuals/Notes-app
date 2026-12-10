package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.ui.components.NoteBiometricHelper
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.*
import kotlinx.coroutines.launch

@Composable
fun ArchiveTrashScreen(
  viewModel: VeilViewModel,
  isTrash: Boolean,
  onBack: () -> Unit,
  onNoteClick: (NoteEntity) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val notes by (if (isTrash) viewModel.trashedNotes else viewModel.archivedNotes).collectAsState()
  val showLockIconOnLockedCards by viewModel.showLockIconOnLockedCards.collectAsState()
  val snackbarHostState = remember { SnackbarHostState() }
  val scope = rememberCoroutineScope()
  var pendingDeleteNote by remember { mutableStateOf<NoteEntity?>(null) }
  var showEmptyTrashConfirm by remember { mutableStateOf(false) }

  if (showEmptyTrashConfirm) {
    AlertDialog(
      onDismissRequest = { showEmptyTrashConfirm = false },
      containerColor = colors.surface,
      titleContentColor = colors.text,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Empty Trash?", style = VeilThemeTokens.cardTitleStyle) },
      text = {
        Text(
          "All notes in Trash will be permanently deleted. This cannot be undone.",
          style = VeilThemeTokens.cardBodyStyle,
          color = colors.muted
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            showEmptyTrashConfirm = false
            viewModel.emptyTrash()
          },
          modifier = Modifier.testTag("confirm_empty_trash_button")
        ) {
          Text("Empty Trash", color = colors.doodlePink)
        }
      },
      dismissButton = {
        TextButton(onClick = { showEmptyTrashConfirm = false }) {
          Text("Cancel", color = colors.muted)
        }
      }
    )
  }

  pendingDeleteNote?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDeleteNote = null },
      containerColor = colors.surface,
      titleContentColor = colors.text,
      shape = RoundedCornerShape(22.dp),
      title = { Text("Delete permanently?", style = VeilThemeTokens.cardTitleStyle) },
      text = {
        Text(
          "This note will be permanently deleted and cannot be recovered.",
          style = VeilThemeTokens.cardBodyStyle,
          color = colors.muted
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            pendingDeleteNote = null
            viewModel.deletePermanently(target)
          },
          modifier = Modifier.testTag("confirm_delete_permanently_button")
        ) {
          Text("Delete", color = colors.doodlePink)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteNote = null }) {
          Text("Cancel", color = colors.muted)
        }
      }
    )
  }

  val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
  val effectiveTopPadding = if (statusBarTop > 44.dp) statusBarTop + 12.dp else 56.dp

  Scaffold(
    containerColor = colors.bg,
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
    snackbarHost = {
      SnackbarHost(
        hostState = snackbarHostState,
        modifier = Modifier.navigationBarsPadding()
      )
    }
  ) { _ ->
  Column(
    modifier = Modifier
      .fillMaxSize()
      .background(colors.bg)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 12.dp, top = effectiveTopPadding, bottom = 12.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      IconButton(
        onClick = onBack,
        modifier = Modifier
          .size(48.dp)
          .semantics { contentDescription = "Navigate back" }
          .testTag("archive_trash_back_button")
      ) {
        VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
      }

      Text(
        text = if (isTrash) "Trash" else "Archive",
        style = VeilThemeTokens.editorTitleStyle,
        color = colors.text,
        modifier = Modifier
          .weight(1f)
          .padding(start = 4.dp)
      )

      if (isTrash && notes.isNotEmpty()) {
        IconButton(
          onClick = { showEmptyTrashConfirm = true },
          modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = "Empty trash" }
            .testTag("empty_trash_button")
        ) {
          VeilIcons.Trash(tint = colors.text, size = 22.dp)
        }
      }
    }

    // Always show 30-day automatic Trash cleanup notice
    if (isTrash) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 4.dp)
          .clip(RoundedCornerShape(14.dp))
          .background(colors.surface.copy(alpha = 0.85f))
          .padding(horizontal = 12.dp, vertical = 10.dp)
          .testTag("trash_auto_empty_notice"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        VeilIcons.InfoOutline(tint = colors.muted, size = 16.dp)
        Text(
          text = "Notes in Trash are permanently deleted after 30 days.",
          style = VeilThemeTokens.metaStyle,
          color = colors.muted
        )
      }
    }

    if (notes.isEmpty()) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.Center
      ) {
        Column(
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          if (isTrash) {
            VeilIcons.Trash(tint = colors.muted.copy(alpha = 0.5f), size = 36.dp)
          } else {
            VeilIcons.Archive(tint = colors.muted.copy(alpha = 0.5f), size = 36.dp)
          }
          Text(
            text = if (isTrash) "Trash is empty" else "No archived notes",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.muted
          )
        }
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        items(notes, key = { it.id }) { note ->
          val extras = remember(note.id, note.updatedAt) { NoteExtrasCodec.decode(note.checklistJson) }
          val isLocked = extras.isBiometricLocked
          val cardShape = RoundedCornerShape(16.dp)
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .shadow(2.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
              .clip(cardShape)
              .background(colors.noteCardColor(note.color))
              .clickable {
                NoteBiometricHelper.openNoteWithBiometricGate(
                  context = context,
                  isLocked = isLocked,
                  title = note.title,
                  onUnlocked = { onNoteClick(note) },
                  onError = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
              }
              .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
          ) {
            Column(modifier = Modifier.weight(1f)) {
              if (isLocked) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  Text(
                    text = note.title.ifBlank { "Untitled" },
                    style = VeilThemeTokens.cardTitleStyle,
                    color = if (note.title.isNotBlank()) colors.text else colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                  )
                  if (showLockIconOnLockedCards) {
                    VeilIcons.LockOutline(tint = colors.muted.copy(alpha = 0.72f), size = 14.dp)
                  }
                }
              } else {
                if (note.title.isNotEmpty()) {
                  Text(
                    text = note.title,
                    style = VeilThemeTokens.cardTitleStyle,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                  Spacer(modifier = Modifier.height(6.dp))
                }
                Text(
                  text = note.content,
                  style = VeilThemeTokens.cardBodyStyle,
                  color = colors.text,
                  maxLines = 3,
                  overflow = TextOverflow.Ellipsis
                )
              }
            }
            Row {
              IconButton(
                onClick = {
                  if (isTrash) viewModel.restoreNote(note) else viewModel.unarchiveNote(note)
                },
                modifier = Modifier
                  .size(44.dp)
                  .semantics { contentDescription = "Restore note" }
                  .testTag("restore_note_button_${note.id}")
              ) {
                VeilIcons.RestoreOutline(tint = colors.accent, size = 20.dp)
              }
              if (isTrash) {
                IconButton(
                  onClick = { pendingDeleteNote = note },
                  modifier = Modifier
                    .size(44.dp)
                    .semantics { contentDescription = "Delete permanently" }
                    .testTag("delete_permanently_button_${note.id}")
                ) {
                  VeilIcons.Trash(tint = colors.muted, size = 20.dp)
                }
              }
            }
          }
        }
      }
    }
  }
  }
}
