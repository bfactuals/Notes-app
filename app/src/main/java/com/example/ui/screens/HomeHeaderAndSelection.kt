package com.example.ui.screens

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteImageHelper
import com.example.data.hasNoteScreenshotProtection
import com.example.data.isReceivedProtectedNote
import com.example.ui.components.HomeSelectionTopBar
import com.example.ui.components.LabelManagerDialog
import com.example.ui.components.NoteColorAndPatternPickerContent
import com.example.ui.components.ReminderPickerDialog
import com.example.ui.components.SortOrderMenuButton
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.VeilViewModel
import com.example.viewmodel.archiveNote
import com.example.viewmodel.duplicateNote
import com.example.viewmodel.trashNote

@Composable
fun HomeTopHeader(
  context: Context,
  selectedNotes: List<NoteEntity>,
  selectedIds: Set<Long>,
  allVisibleNotes: List<NoteEntity>,
  enableSharing: Boolean,
  searchQuery: String,
  sortOrder: String,
  isDarkTheme: Boolean,
  reduceMotion: Boolean,
  effectiveTopPadding: Dp,
  onClearSelection: () -> Unit,
  onTogglePin: (Boolean) -> Unit,
  onOpenReminder: () -> Unit,
  onOpenColorPicker: () -> Unit,
  onOpenLabelManager: () -> Unit,
  onSelectAll: (List<Long>) -> Unit,
  onArchive: (List<NoteEntity>) -> Unit,
  onDelete: (List<NoteEntity>) -> Unit,
  onMakeCopy: (List<NoteEntity>) -> Unit,
  onCopyAllText: (List<NoteEntity>) -> Unit,
  onShare: (List<NoteEntity>) -> Unit,
  onOpenDrawer: () -> Unit,
  onSearchQueryChange: (String) -> Unit,
  onSubmitSearch: () -> Unit,
  onSelectSort: (String) -> Unit,
  onToggleTheme: (Offset) -> Unit,
  isPcWorkspaceActive: Boolean = false,
  showTransferIcon: Boolean = true,
  onOpenTransferHub: () -> Unit = {},
  onDoubleTapImportVeil: () -> Unit = {},
  onHoldOpenQrScanner: () -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val inSelectionMode = selectedIds.isNotEmpty()
  var themeToggleOrigin by remember { mutableStateOf(Offset.Unspecified) }

  AnimatedContent(
    targetState = inSelectionMode,
    transitionSpec = {
      fadeIn(tween(if (reduceMotion) 0 else 180)) togetherWith fadeOut(tween(if (reduceMotion) 0 else 180))
    },
    modifier = Modifier
      .fillMaxWidth()
      .statusBarsPadding()
      .padding(start = 16.dp, end = 16.dp, top = effectiveTopPadding, bottom = 10.dp),
    label = "home_top_header_switch"
  ) { selecting ->
    if (selecting) {
      val visibleIds = allVisibleNotes.map { it.id }
      val allSelected = visibleIds.isNotEmpty() && visibleIds.all { selectedIds.contains(it) }
      val allPinned = selectedNotes.isNotEmpty() && selectedNotes.all { it.isPinned }
      val hasReceivedProtectedSelected = selectedNotes.any { note ->
        com.example.data.isReceivedProtectedNote(note, NoteExtrasCodec.decode(note.checklistJson))
      }
      HomeSelectionTopBar(
        selectedCount = selectedIds.size,
        allPinned = allPinned,
        allSelected = allSelected,
        enableSharing = enableSharing && !hasReceivedProtectedSelected,
        isReceivedProtectedOnly = hasReceivedProtectedSelected,
        onClearSelection = onClearSelection,
        onTogglePin = { onTogglePin(!allPinned) },
        onOpenColorPicker = onOpenColorPicker,
        onArchive = { onArchive(selectedNotes) },
        onDelete = { onDelete(selectedNotes) },
        onOpenLabels = onOpenLabelManager,
        onOpenReminder = onOpenReminder,
        onSelectAll = { onSelectAll(visibleIds) },
        onMakeCopy = { onMakeCopy(selectedNotes) },
        onCopyAllText = { onCopyAllText(selectedNotes) },
        onShare = { onShare(selectedNotes) }
      )
    } else {
      val searchShape = RoundedCornerShape(26.dp)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .height(52.dp)
          .shadow(
            elevation = if (colors.isDark) 3.dp else 2.dp,
            shape = searchShape,
            ambientColor = colors.shadow,
            spotColor = colors.shadow
          )
          .clip(searchShape)
          .background(colors.surface)
          .then(
            if (!colors.isDark || colors.isOled) Modifier.border(1.dp, colors.cardBorder, searchShape) else Modifier
          )
          .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
      ) {
        Box(
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.88f, hapticOnClick = true, onClick = onOpenDrawer)
            .semantics { contentDescription = "Open navigation menu" }
            .testTag("home_drawer_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.MenuLines(tint = colors.text, size = 20.dp)
        }

        BasicTextField(
          value = searchQuery,
          onValueChange = onSearchQueryChange,
          singleLine = true,
          textStyle = VeilThemeTokens.cardBodyStyle.copy(color = colors.text),
          cursorBrush = SolidColor(colors.accent),
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
          keyboardActions = KeyboardActions(onSearch = { onSubmitSearch() }),
          decorationBox = { inner ->
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
              contentAlignment = Alignment.CenterStart
            ) {
              if (searchQuery.isEmpty()) {
                Text(
                  text = "Search your notes",
                  style = VeilThemeTokens.cardBodyStyle,
                  color = colors.muted
                )
              }
              inner()
            }
          },
          modifier = Modifier
            .weight(1f)
            .testTag("home_search_input")
        )

        if (searchQuery.isNotEmpty()) {
          Box(
            modifier = Modifier
              .size(36.dp)
              .clip(CircleShape)
              .tactilePress(scaleDown = 0.88f, hapticOnClick = true) { onSearchQueryChange("") }
              .semantics { contentDescription = "Clear search" }
              .testTag("home_search_clear_button"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.Close(tint = colors.muted, size = 16.dp)
          }
        }

        if (showTransferIcon) {
          var isTransferPressed by remember { mutableStateOf(false) }
          val transferScale by animateFloatAsState(
            targetValue = if (isTransferPressed && !reduceMotion) 0.86f else 1f,
            animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
            label = "transfer_icon_press_scale"
          )
          Box(
            modifier = Modifier
              .size(44.dp)
              .graphicsLayer {
                scaleX = transferScale
                scaleY = transferScale
              }
              .clip(CircleShape)
              .pointerInput(Unit) {
                detectTapGestures(
                  onPress = {
                    isTransferPressed = true
                    try {
                      tryAwaitRelease()
                    } finally {
                      isTransferPressed = false
                    }
                  },
                  onTap = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onOpenTransferHub()
                  },
                  onDoubleTap = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDoubleTapImportVeil()
                  },
                  onLongPress = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onHoldOpenQrScanner()
                  }
                )
              }
              .semantics { contentDescription = "Transfer, double-tap to import .veil, hold to scan QR" }
              .testTag("home_transfer_hub_button"),
            contentAlignment = Alignment.Center
          ) {
            VeilIcons.TransferArrows(tint = if (isPcWorkspaceActive) colors.accent else colors.text, size = 19.dp)
            if (isPcWorkspaceActive) {
              Box(
                modifier = Modifier
                  .align(Alignment.TopEnd)
                  .padding(top = 8.dp, end = 8.dp)
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(androidx.compose.ui.graphics.Color(0xFF22C55E))
              )
            }
          }
        }

        SortOrderMenuButton(
          currentSort = sortOrder,
          onSelectSort = onSelectSort
        )

        Box(
          modifier = Modifier
            .size(44.dp)
            .onGloballyPositioned { coords ->
              val pos = coords.positionInRoot()
              themeToggleOrigin = Offset(pos.x + coords.size.width / 2f, pos.y + coords.size.height / 2f)
            }
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.88f, hapticOnClick = true) { onToggleTheme(themeToggleOrigin) }
            .semantics { contentDescription = if (isDarkTheme) "Switch to light theme" else "Switch to dark theme" }
            .testTag("home_theme_toggle_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.SunMoonMorph(isDark = isDarkTheme, tint = colors.text, size = 20.dp)
        }
      }
    }
  }
}

@Composable
fun HomeSelectionDialogs(
  context: Context,
  selectedNotes: List<NoteEntity>,
  allLabels: List<String>,
  showReminderDialog: Boolean,
  showColorDialog: Boolean,
  showLabelDialog: Boolean,
  notificationPermissionLauncher: ManagedActivityResultLauncher<String, Boolean>,
  onSetPendingBulkReminder: (Pair<List<NoteEntity>, Long>?) -> Unit,
  onDismissReminder: () -> Unit,
  onDismissColor: () -> Unit,
  onDismissLabel: () -> Unit,
  onUpdateReminder: (List<NoteEntity>, Long) -> Unit,
  onUpdateStyle: (List<NoteEntity>, String?, String?) -> Unit,
  recentNoteTintColors: List<Int> = emptyList(),
  onRecordRecentNoteTintColor: (Int) -> Unit = {},
  onToggleLabel: (List<NoteEntity>, String) -> Unit,
  onClearSelection: () -> Unit,
  onShowToast: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors

  if (showReminderDialog && selectedNotes.isNotEmpty()) {
    val firstReminder = selectedNotes.firstOrNull()?.reminderTime ?: 0L
    ReminderPickerDialog(
      currentReminderTime = firstReminder,
      onDismiss = onDismissReminder,
      onSetReminder = { ts ->
        onDismissReminder()
        val needsPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
          ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPerm) {
          onSetPendingBulkReminder(selectedNotes to ts)
          notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
          onUpdateReminder(selectedNotes, ts)
          onClearSelection()
          onShowToast("Reminder set")
        }
      },
      onClearReminder = {
        onDismissReminder()
        onUpdateReminder(selectedNotes, 0L)
        onClearSelection()
        onShowToast("Reminder cleared")
      }
    )
  }

  if (showColorDialog && selectedNotes.isNotEmpty()) {
    val currentColor = selectedNotes.firstOrNull()?.color ?: "plain"
    val currentPattern = remember(selectedNotes) {
      selectedNotes.firstOrNull()?.let { NoteExtrasCodec.decode(it.checklistJson).backgroundPattern } ?: "none"
    }
    AlertDialog(
      onDismissRequest = onDismissColor,
      containerColor = colors.surface,
      titleContentColor = colors.text,
      shape = RoundedCornerShape(24.dp),
      title = { Text("Note style", style = VeilTextStyles.cardTitle) },
      text = {
        NoteColorAndPatternPickerContent(
          selectedColor = currentColor,
          selectedPattern = currentPattern,
          recentNoteTintColors = recentNoteTintColors,
          onRecordRecentNoteTintColor = onRecordRecentNoteTintColor,
          onSelectColor = { col -> onUpdateStyle(selectedNotes, col, null) },
          onSelectPattern = { pat -> onUpdateStyle(selectedNotes, null, pat) }
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDismissColor()
            onClearSelection()
          }
        ) {
          Text("Done", color = colors.accent)
        }
      }
    )
  }

  if (showLabelDialog && selectedNotes.isNotEmpty()) {
    val sharedLabels = remember(selectedNotes) {
      selectedNotes
        .flatMap { n -> n.labels.split(",").map { it.trim() }.filter { it.isNotEmpty() } }
        .toSet()
    }
    LabelManagerDialog(
      allLabels = allLabels,
      assignedLabels = sharedLabels,
      onToggleLabel = { lbl -> onToggleLabel(selectedNotes, lbl) },
      onCreateAndAssignLabel = { lbl -> onToggleLabel(selectedNotes, lbl) },
      onDismiss = {
        onDismissLabel()
        onClearSelection()
      }
    )
  }
}

fun handleSelectionArchive(
  viewModel: VeilViewModel,
  notes: List<NoteEntity>,
  onShowToast: (String, List<NoteEntity>) -> Unit
) {
  if (notes.isEmpty()) return
  notes.forEach { viewModel.archiveNote(it) }
  viewModel.clearSelection()
  val msg = if (notes.size == 1) "Archived" else "${notes.size} notes archived"
  onShowToast(msg, notes)
}

fun handleSelectionDelete(
  viewModel: VeilViewModel,
  notes: List<NoteEntity>,
  onShowToast: (String) -> Unit
) {
  if (notes.isEmpty()) return
  notes.forEach { viewModel.trashNote(it) }
  viewModel.clearSelection()
  val msg = if (notes.size == 1) "Moved to Trash" else "${notes.size} notes moved to Trash"
  onShowToast(msg)
}

fun handleSelectionCopy(
  viewModel: VeilViewModel,
  notes: List<NoteEntity>,
  onShowToast: (String) -> Unit
) {
  if (notes.isEmpty()) return
  notes.forEach { viewModel.duplicateNote(it) }
  viewModel.clearSelection()
  val msg = if (notes.size == 1) "Note duplicated" else "${notes.size} notes duplicated"
  onShowToast(msg)
}

fun handleSelectionCopyText(
  context: Context,
  viewModel: VeilViewModel,
  notes: List<NoteEntity>,
  onShowToast: (String) -> Unit
) {
  if (notes.isEmpty()) return
  val text = NoteImageHelper.formatNotesPlainText(notes)
  if (text.isNotBlank()) {
    val hasProtected = notes.any { note ->
      val extras = NoteExtrasCodec.decode(note.checklistJson)
      note.isHidden || extras.isBiometricLocked || isReceivedProtectedNote(note, extras) || hasNoteScreenshotProtection(extras)
    }
    NoteImageHelper.copyTextToClipboard(context, "Veil Notes", text, isSensitive = hasProtected)
    onShowToast("Copied to clipboard")
  } else {
    onShowToast("Selected notes have no text")
  }
  viewModel.clearSelection()
}

fun handleSelectionShare(
  context: Context,
  viewModel: VeilViewModel,
  notes: List<NoteEntity>
) {
  if (notes.isEmpty()) return
  val text = NoteImageHelper.formatNotesPlainText(notes)
  val title = if (notes.size == 1) notes.first().title else "${notes.size} Veil Notes"
  val images = if (notes.size == 1) {
    NoteExtrasCodec.decode(notes.first().checklistJson).images
  } else {
    emptyList()
  }
  NoteImageHelper.shareNote(context, title = title, bodyText = text, imagePaths = images)
  viewModel.clearSelection()
}
