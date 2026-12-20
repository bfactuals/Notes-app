package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.luminance
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Seamless docked sheet for the "⋮" Three-Dot Menu in Note Editor matching the note's opaque tonal surface.
 * Compact height with top quick-action icon row and a 2-column tonal grid below.
 */
@Composable
fun NoteOverflowMenuPanel(
  sheetBg: Color,
  tonalColor: Color = VeilThemeTokens.colors.bg,
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  isColoredNote: Boolean = false,
  isReadOnlyMode: Boolean,
  isReceivedProtected: Boolean = false,
  hasReminder: Boolean,
  hasLabels: Boolean,
  enableSharing: Boolean,
  showSignOption: Boolean = false,
  isSigned: Boolean = false,
  showVersionHistory: Boolean = false,
  versionCount: Int = 0,
  showPinNotificationOption: Boolean = false,
  isPinnedNotification: Boolean = false,
  showBiometricLockOption: Boolean = false,
  isBiometricLocked: Boolean = false,
  showAddPageOption: Boolean = false,
  onToggleReadMode: () -> Unit,
  onAddPage: () -> Unit = {},
  onSignNote: () -> Unit = {},
  onTogglePinNotification: () -> Unit = {},
  onToggleBiometricLock: () -> Unit = {},
  onVersionHistory: () -> Unit = {},
  onReminder: () -> Unit,
  onLabels: () -> Unit,
  onFindInNote: () -> Unit,
  onMakeCopy: () -> Unit,
  onCopyAllText: () -> Unit,
  onSendShare: () -> Unit,
  onArchive: () -> Unit,
  onDelete: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(22.dp)
  val borderColor = if (sheetBg.luminance() < 0.45f) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.09f)
  val activeTint = if (isColoredNote) contentInk else colors.onAccentContainer
  val activeTileBg = if (isColoredNote) contentInk.copy(alpha = 0.15f) else colors.accentContainer

  Column(
    modifier = modifier
      .fillMaxWidth()
      .shadow(
        elevation = 6.dp,
        shape = shape,
        ambientColor = colors.toolbarShadow,
        spotColor = colors.toolbarShadow
      )
      .clip(shape)
      .background(sheetBg)
      .border(1.dp, borderColor, shape)
      .pointerInput(Unit) { detectTapGestures { } }
      .padding(top = 12.dp, bottom = 10.dp, start = 12.dp, end = 12.dp)
      .testTag("editor_overflow_panel"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      if (!isReceivedProtected) {
        OverflowQuickActionTile(
          label = "Copy",
          tonalColor = tonalColor,
          tint = contentInk,
          icon = { VeilIcons.CopyOutline(tint = contentInk, size = 18.dp) },
          onClick = onCopyAllText,
          tag = "overflow_copy_text",
          modifier = Modifier.weight(1f)
        )
        OverflowQuickActionTile(
          label = "Archive",
          tonalColor = tonalColor,
          tint = contentInk,
          icon = { VeilIcons.Archive(tint = contentInk, size = 18.dp) },
          onClick = onArchive,
          tag = "overflow_archive",
          modifier = Modifier.weight(1f)
        )
      }
      OverflowQuickActionTile(
        label = "Delete",
        tonalColor = tonalColor,
        tint = colors.doodlePink,
        icon = { VeilIcons.Trash(tint = colors.doodlePink, size = 18.dp) },
        onClick = onDelete,
        tag = "overflow_delete",
        modifier = Modifier.weight(1f)
      )
    }

    if (!isReceivedProtected) {
    HorizontalDivider(
      modifier = Modifier.padding(horizontal = 4.dp),
      color = mutedInk.copy(alpha = 0.22f),
      thickness = 1.dp
    )

    val gridItems = buildList {
      if (showSignOption) {
        add(
          CompactOverflowItem(
            label = "Sign",
            active = isSigned,
            tag = "overflow_sign_note",
            onClick = onSignNote,
            icon = { VeilIcons.FountainPen(tint = if (isSigned) activeTint else contentInk, size = 18.dp) }
          )
        )
      }
      add(
        CompactOverflowItem(
          label = if (isReadOnlyMode) "Read mode · On" else "Read mode",
          active = isReadOnlyMode,
          tag = "overflow_read_mode",
          onClick = onToggleReadMode,
          icon = { VeilIcons.ReadBookOutline(tint = if (isReadOnlyMode) activeTint else contentInk, size = 18.dp) }
        )
      )
      if (showAddPageOption) {
        add(
          CompactOverflowItem(
            label = "Add page",
            active = false,
            tag = "overflow_add_page",
            onClick = onAddPage,
            icon = { VeilIcons.AddPageOutline(tint = contentInk, size = 18.dp) }
          )
        )
      }
      if (showPinNotificationOption) {
        add(
          CompactOverflowItem(
            label = if (isPinnedNotification) "Unpin bar" else "Pin to bar",
            active = isPinnedNotification,
            tag = "overflow_pin_notification",
            onClick = onTogglePinNotification,
            icon = { VeilProIcons.PinNotifOutline(tint = if (isPinnedNotification) activeTint else contentInk, size = 18.dp) }
          )
        )
      }
      if (showBiometricLockOption) {
        add(
          CompactOverflowItem(
            label = if (isBiometricLocked) "Unlock note" else "Lock note",
            active = isBiometricLocked,
            tag = "overflow_biometric_lock",
            onClick = onToggleBiometricLock,
            icon = { VeilIcons.LockOutline(tint = if (isBiometricLocked) activeTint else contentInk, size = 18.dp) }
          )
        )
      }
      if (showVersionHistory) {
        add(
          CompactOverflowItem(
            label = if (versionCount > 0) "History ($versionCount)" else "History",
            active = false,
            tag = "overflow_version_history",
            onClick = onVersionHistory,
            icon = { VeilIcons.HistoryOutline(tint = contentInk, size = 18.dp) }
          )
        )
      }
      add(
        CompactOverflowItem(
          label = if (hasReminder) "Reminder · On" else "Reminder",
          active = hasReminder,
          tag = "overflow_reminder",
          onClick = onReminder,
          icon = { VeilIcons.Bell(tint = if (hasReminder) activeTint else contentInk, size = 18.dp) }
        )
      )
      add(
        CompactOverflowItem(
          label = if (hasLabels) "Labels · On" else "Labels",
          active = hasLabels,
          tag = "overflow_labels",
          onClick = onLabels,
          icon = { VeilIcons.Tag(tint = if (hasLabels) activeTint else contentInk, size = 18.dp) }
        )
      )
      add(
        CompactOverflowItem(
          label = "Find in note",
          active = false,
          tag = "overflow_find",
          onClick = onFindInNote,
          icon = { VeilIcons.Search(tint = contentInk, size = 17.dp) }
        )
      )
      add(
        CompactOverflowItem(
          label = "Make a copy",
          active = false,
          tag = "overflow_copy_note",
          onClick = onMakeCopy,
          icon = { VeilIcons.NoteDoc(tint = contentInk, size = 18.dp) }
        )
      )
    }

    gridItems.chunked(2).forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        rowItems.forEach { item ->
          Row(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 48.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (item.active) activeTileBg else tonalColor.copy(alpha = 0.72f))
              .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button, onClick = item.onClick)
              .padding(horizontal = 12.dp, vertical = 10.dp)
              .testTag(item.tag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            item.icon()
            Text(
              text = item.label,
              style = VeilTextStyles.cardBody.copy(
                fontSize = 13.5.sp,
                fontWeight = if (item.active) FontWeight.SemiBold else FontWeight.Medium
              ),
              color = if (item.active) activeTint else contentInk,
              maxLines = 1
            )
          }
        }
        if (rowItems.size == 1) {
          Spacer(modifier = Modifier.weight(1f))
        }
      }
    }
    }
  }
}

private data class CompactOverflowItem(
  val label: String,
  val active: Boolean,
  val tag: String,
  val onClick: () -> Unit,
  val icon: @Composable () -> Unit
)

@Composable
private fun OverflowQuickActionTile(
  label: String,
  tonalColor: Color,
  tint: Color,
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
  tag: String,
  modifier: Modifier = Modifier
) {
  Column(
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(tonalColor)
      .tactilePress(scaleDown = 0.93f, hapticOnClick = true, role = Role.Button, onClick = onClick)
      .padding(vertical = 8.dp, horizontal = 6.dp)
      .testTag(tag),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    icon()
    Text(
      text = label,
      style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
      color = tint,
      maxLines = 1
    )
  }
}

/**
 * Sleek inline Find-in-Note bar shown below the top bar when triggered from the Three-Dot Menu.
 */
@Composable
fun FindInNoteBar(
  query: String,
  matchCount: Int,
  activeIndex: Int,
  surfaceColor: Color = VeilThemeTokens.colors.surface,
  contentInk: Color = VeilThemeTokens.colors.text,
  mutedInk: Color = VeilThemeTokens.colors.muted,
  onQueryChange: (String) -> Unit,
  onPrev: () -> Unit,
  onNext: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(20.dp)
  val borderColor = if (surfaceColor.luminance() < 0.45f) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 6.dp)
      .shadow(4.dp, shape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(shape)
      .background(surfaceColor)
      .border(1.dp, borderColor, shape)
      .padding(horizontal = 14.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    VeilIcons.Search(tint = mutedInk, size = 18.dp)
    BasicTextField(
      value = query,
      onValueChange = onQueryChange,
      singleLine = true,
      textStyle = VeilTextStyles.cardBody.copy(color = contentInk, fontSize = 15.sp),
      cursorBrush = SolidColor(colors.accent),
      decorationBox = { inner ->
        Box(modifier = Modifier.fillMaxWidth()) {
          if (query.isEmpty()) {
            Text("Find in note…", style = VeilTextStyles.cardBody, color = mutedInk)
          }
          inner()
        }
      },
      modifier = Modifier
        .weight(1f)
        .testTag("find_in_note_input")
    )

    if (query.isNotEmpty()) {
      Text(
        text = if (matchCount == 0) "0/0" else "${activeIndex + 1}/$matchCount",
        style = VeilTextStyles.labelChip,
        color = if (matchCount > 0) contentInk else mutedInk
      )
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(CircleShape)
          .clickable(enabled = matchCount > 0, onClick = onPrev),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.ChevronUp(tint = if (matchCount > 0) contentInk else mutedInk.copy(alpha = 0.4f), size = 18.dp)
      }
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(CircleShape)
          .clickable(enabled = matchCount > 0, onClick = onNext),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.ChevronDown(tint = if (matchCount > 0) contentInk else mutedInk.copy(alpha = 0.4f), size = 18.dp)
      }
    }

    Box(
      modifier = Modifier
        .size(32.dp)
        .clip(CircleShape)
        .clickable(onClick = onClose)
        .testTag("close_find_in_note"),
      contentAlignment = Alignment.Center
    ) {
      VeilIcons.Close(tint = mutedInk, size = 16.dp)
    }
  }
}
