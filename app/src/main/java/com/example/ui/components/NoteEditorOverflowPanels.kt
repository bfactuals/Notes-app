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
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Seamless docked 2-column grid sheet for the "+" Insert button matching the note's opaque tonal surface.
 */
@Composable
fun InsertToolsPanel(
  sheetBg: Color,
  tonalColor: Color = VeilThemeTokens.colors.bg,
  showCodeBlockOption: Boolean = false,
  isHdImageEnabled: Boolean = false,
  onToggleHdImage: () -> Unit = {},
  onTakePhoto: () -> Unit,
  onAddImage: () -> Unit,
  onFullPageDrawing: () -> Unit,
  onDrawOverNote: () -> Unit = {},
  onInlineDrawBox: () -> Unit,
  onChecklist: () -> Unit,
  onVoiceNote: () -> Unit,
  onInsertCodeBlock: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(22.dp)
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.09f)

  val insertItems = buildList {
    add(
      CompactOverflowItem(
        label = "Take photo",
        active = false,
        tag = "insert_take_photo",
        onClick = onTakePhoto,
        icon = { VeilIcons.CameraOutline(tint = colors.text, size = 19.dp) }
      )
    )
    add(
      CompactOverflowItem(
        label = "Add image",
        active = false,
        tag = "insert_add_image",
        onClick = onAddImage,
        icon = { VeilIcons.ImageOutline(tint = colors.text, size = 19.dp) }
      )
    )
    add(
      CompactOverflowItem(
        label = "Full drawing",
        active = false,
        tag = "insert_full_drawing",
        onClick = onFullPageDrawing,
        icon = { VeilIcons.Pen(tint = colors.text, size = 19.dp) }
      )
    )
    add(
      CompactOverflowItem(
        label = "Draw on note",
        active = false,
        tag = "insert_draw_over_note",
        onClick = onDrawOverNote,
        icon = { VeilIcons.Highlighter(tint = colors.text, size = 19.dp) }
      )
    )
    add(
      CompactOverflowItem(
        label = "Draw box",
        active = false,
        tag = "insert_inline_draw_box",
        onClick = onInlineDrawBox,
        icon = { VeilIcons.DrawBoxOutline(tint = colors.text, size = 19.dp) }
      )
    )
    add(
      CompactOverflowItem(
        label = "Checklist",
        active = false,
        tag = "insert_checklist",
        onClick = onChecklist,
        icon = { VeilIcons.Checklist(tint = colors.text, size = 19.dp) }
      )
    )
    add(
      CompactOverflowItem(
        label = "Voice note",
        active = false,
        tag = "insert_voice_note",
        onClick = onVoiceNote,
        icon = { VeilIcons.Mic(tint = colors.text, size = 19.dp) }
      )
    )
    if (showCodeBlockOption) {
      add(
        CompactOverflowItem(
          label = "Code block",
          active = false,
          tag = "insert_code_block",
          onClick = onInsertCodeBlock,
          icon = { VeilIcons.CodeOutline(tint = colors.text, size = 19.dp) }
        )
      )
    }
  }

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
      .padding(12.dp)
      .testTag("insert_tools_panel"),
    verticalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 2.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Text(
        text = "INSERT",
        style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, letterSpacing = 0.6.sp),
        color = colors.muted
      )
      val hdShape = RoundedCornerShape(14.dp)
      Row(
        modifier = Modifier
          .heightIn(min = 32.dp)
          .clip(hdShape)
          .background(if (isHdImageEnabled) colors.accentContainer else tonalColor.copy(alpha = 0.78f))
          .border(
            width = 1.dp,
            color = if (isHdImageEnabled) colors.accent.copy(alpha = 0.65f) else borderColor,
            shape = hdShape
          )
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Switch, onClick = onToggleHdImage)
          .padding(horizontal = 10.dp, vertical = 5.dp)
          .testTag("insert_hd_toggle"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Text(
          text = "HD",
          style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
          color = if (isHdImageEnabled) colors.onAccentContainer else colors.text
        )
        Text(
          text = if (isHdImageEnabled) "2160p" else "1440p",
          style = VeilTextStyles.labelChip.copy(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
          color = if (isHdImageEnabled) colors.onAccentContainer else colors.muted
        )
      }
    }

    insertItems.chunked(2).forEach { rowItems ->
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        rowItems.forEach { item ->
          Row(
            modifier = Modifier
              .weight(1f)
              .heightIn(min = 52.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(if (item.active) colors.accentContainer else tonalColor.copy(alpha = 0.78f))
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
              color = if (item.active) colors.onAccentContainer else colors.text,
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

/**
 * Seamless docked sheet for the "⋮" Three-Dot Menu in Note Editor matching the note's opaque tonal surface.
 * Compact height with top quick-action icon row and a 2-column tonal grid below.
 */
@Composable
fun NoteOverflowMenuPanel(
  sheetBg: Color,
  tonalColor: Color = VeilThemeTokens.colors.bg,
  isColoredNote: Boolean = false,
  isReadOnlyMode: Boolean,
  hasReminder: Boolean,
  hasLabels: Boolean,
  enableSharing: Boolean,
  showVersionHistory: Boolean = false,
  versionCount: Int = 0,
  showPinNotificationOption: Boolean = false,
  isPinnedNotification: Boolean = false,
  showBiometricLockOption: Boolean = false,
  isBiometricLocked: Boolean = false,
  onToggleReadMode: () -> Unit,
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
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.09f)
  val activeTint = if (isColoredNote) colors.text else colors.onAccentContainer
  val activeTileBg = if (isColoredNote) colors.text.copy(alpha = 0.12f) else colors.accentContainer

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
      OverflowQuickActionTile(
        label = "Copy",
        tonalColor = tonalColor,
        tint = colors.text,
        icon = { VeilIcons.CopyOutline(tint = colors.text, size = 18.dp) },
        onClick = onCopyAllText,
        tag = "overflow_copy_text",
        modifier = Modifier.weight(1f)
      )
      if (enableSharing) {
        OverflowQuickActionTile(
          label = "Share",
          tonalColor = tonalColor,
          tint = colors.text,
          icon = { VeilIcons.ShareOutline(tint = colors.text, size = 18.dp) },
          onClick = onSendShare,
          tag = "overflow_share",
          modifier = Modifier.weight(1f)
        )
      }
      OverflowQuickActionTile(
        label = "Archive",
        tonalColor = tonalColor,
        tint = colors.text,
        icon = { VeilIcons.Archive(tint = colors.text, size = 18.dp) },
        onClick = onArchive,
        tag = "overflow_archive",
        modifier = Modifier.weight(1f)
      )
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

    HorizontalDivider(
      modifier = Modifier.padding(horizontal = 4.dp),
      color = colors.muted.copy(alpha = 0.18f),
      thickness = 1.dp
    )

    val gridItems = buildList {
      add(
        CompactOverflowItem(
          label = if (isReadOnlyMode) "Read mode · On" else "Read mode",
          active = isReadOnlyMode,
          tag = "overflow_read_mode",
          onClick = onToggleReadMode,
          icon = { VeilIcons.ReadBookOutline(tint = if (isReadOnlyMode) activeTint else colors.text, size = 18.dp) }
        )
      )
      if (showPinNotificationOption) {
        add(
          CompactOverflowItem(
            label = if (isPinnedNotification) "Unpin bar" else "Pin to bar",
            active = isPinnedNotification,
            tag = "overflow_pin_notification",
            onClick = onTogglePinNotification,
            icon = { VeilProIcons.PinNotifOutline(tint = if (isPinnedNotification) activeTint else colors.text, size = 18.dp) }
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
            icon = { VeilIcons.LockOutline(tint = if (isBiometricLocked) activeTint else colors.text, size = 18.dp) }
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
            icon = { VeilIcons.HistoryOutline(tint = colors.text, size = 18.dp) }
          )
        )
      }
      add(
        CompactOverflowItem(
          label = if (hasReminder) "Reminder · On" else "Reminder",
          active = hasReminder,
          tag = "overflow_reminder",
          onClick = onReminder,
          icon = { VeilIcons.Bell(tint = if (hasReminder) activeTint else colors.text, size = 18.dp) }
        )
      )
      add(
        CompactOverflowItem(
          label = if (hasLabels) "Labels · On" else "Labels",
          active = hasLabels,
          tag = "overflow_labels",
          onClick = onLabels,
          icon = { VeilIcons.Tag(tint = if (hasLabels) activeTint else colors.text, size = 18.dp) }
        )
      )
      add(
        CompactOverflowItem(
          label = "Find in note",
          active = false,
          tag = "overflow_find",
          onClick = onFindInNote,
          icon = { VeilIcons.Search(tint = colors.text, size = 17.dp) }
        )
      )
      add(
        CompactOverflowItem(
          label = "Make a copy",
          active = false,
          tag = "overflow_copy_note",
          onClick = onMakeCopy,
          icon = { VeilIcons.NoteDoc(tint = colors.text, size = 18.dp) }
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
              color = if (item.active) activeTint else colors.text,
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

@Composable
private fun PanelActionRow(
  label: String,
  icon: @Composable () -> Unit,
  onClick: () -> Unit,
  tag: String,
  labelColor: Color? = null,
  trailing: (@Composable () -> Unit)? = null
) {
  val colors = VeilThemeTokens.colors
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .tactilePress(scaleDown = 0.97f, hapticOnClick = true, role = Role.Button, onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 11.dp)
      .testTag(tag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(14.dp)
  ) {
    icon()
    Text(
      text = label,
      style = VeilTextStyles.cardBody.copy(fontSize = 15.sp, fontWeight = FontWeight.Medium),
      color = labelColor ?: colors.text,
      modifier = Modifier.weight(1f)
    )
    trailing?.invoke()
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
  onQueryChange: (String) -> Unit,
  onPrev: () -> Unit,
  onNext: () -> Unit,
  onClose: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(20.dp)
  Row(
    modifier = modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 6.dp)
      .shadow(4.dp, shape, ambientColor = colors.shadow, spotColor = colors.shadow)
      .clip(shape)
      .background(colors.surface)
      .padding(horizontal = 14.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp)
  ) {
    VeilIcons.Search(tint = colors.muted, size = 18.dp)
    BasicTextField(
      value = query,
      onValueChange = onQueryChange,
      singleLine = true,
      textStyle = VeilTextStyles.cardBody.copy(color = colors.text, fontSize = 15.sp),
      cursorBrush = SolidColor(colors.accent),
      decorationBox = { inner ->
        Box(modifier = Modifier.fillMaxWidth()) {
          if (query.isEmpty()) {
            Text("Find in note…", style = VeilTextStyles.cardBody, color = colors.muted)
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
        color = if (matchCount > 0) colors.accent else colors.muted
      )
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(CircleShape)
          .clickable(enabled = matchCount > 0, onClick = onPrev),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.ChevronUp(tint = if (matchCount > 0) colors.text else colors.muted.copy(alpha = 0.4f), size = 18.dp)
      }
      Box(
        modifier = Modifier
          .size(32.dp)
          .clip(CircleShape)
          .clickable(enabled = matchCount > 0, onClick = onNext),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.ChevronDown(tint = if (matchCount > 0) colors.text else colors.muted.copy(alpha = 0.4f), size = 18.dp)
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
      VeilIcons.Close(tint = colors.muted, size = 16.dp)
    }
  }
}
