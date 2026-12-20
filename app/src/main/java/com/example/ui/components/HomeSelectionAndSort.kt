package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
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
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Clean Sort Menu button placed next to the top search bar.
 */
@Composable
fun SortOrderMenuButton(
  currentSort: String,
  onSelectSort: (String) -> Unit
) {
  val colors = VeilThemeTokens.colors
  var expanded by remember { mutableStateOf(false) }

  val isManual = currentSort == "custom"
  val isCreated = currentSort == "created_desc" || currentSort == "created_asc"
  val isModified = currentSort == "modified_desc" || currentSort == "modified_asc"
  val createdOldest = currentSort == "created_asc"
  val modifiedOldest = currentSort == "modified_asc"

  Box {
    Box(
      modifier = Modifier
        .size(44.dp)
        .clip(CircleShape)
        .tactilePress(scaleDown = 0.88f, hapticOnClick = true) { expanded = true }
        .semantics { contentDescription = "Sort notes" }
        .testTag("home_sort_button"),
      contentAlignment = Alignment.Center
    ) {
      VeilIcons.SortOutline(
        tint = if (!isManual) colors.accent else colors.text,
        size = 21.dp
      )
    }

    DropdownMenu(
      expanded = expanded,
      onDismissRequest = { expanded = false },
      containerColor = colors.surface,
      shape = RoundedCornerShape(18.dp)
    ) {
      Text(
        text = "SORT BY",
        style = VeilThemeTokens.sectionLabelStyle,
        color = colors.muted,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
      )

      // Row 1: Manual
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .defaultMinSize(minWidth = 172.dp, minHeight = 46.dp)
          .clickable {
            expanded = false
            onSelectSort("custom")
          }
          .padding(horizontal = 14.dp, vertical = 10.dp)
          .testTag("sort_option_custom"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Text(
          text = "Manual",
          style = VeilThemeTokens.cardBodyStyle.copy(
            fontWeight = if (isManual) FontWeight.SemiBold else FontWeight.Normal
          ),
          color = if (isManual) colors.accent else colors.text
        )
        if (isManual) {
          VeilIcons.CheckOutline(tint = colors.accent, size = 18.dp)
        }
      }

      // Row 2: Created + compact inline ↑/↓ direction button
      SortDirectionRow(
        label = "Created",
        active = isCreated,
        isOldest = createdOldest,
        rowTag = "sort_option_created",
        toggleTag = "sort_toggle_created",
        onSelectRow = {
          val next = if (isCreated) {
            if (createdOldest) "created_desc" else "created_asc"
          } else {
            "created_desc"
          }
          expanded = false
          onSelectSort(next)
        },
        onToggleDirection = {
          val next = if (isCreated && !createdOldest) "created_asc" else "created_desc"
          onSelectSort(next)
        }
      )

      // Row 3: Modified + compact inline ↑/↓ direction button
      SortDirectionRow(
        label = "Modified",
        active = isModified,
        isOldest = modifiedOldest,
        rowTag = "sort_option_modified",
        toggleTag = "sort_toggle_modified",
        onSelectRow = {
          val next = if (isModified) {
            if (modifiedOldest) "modified_desc" else "modified_asc"
          } else {
            "modified_desc"
          }
          expanded = false
          onSelectSort(next)
        },
        onToggleDirection = {
          val next = if (isModified && !modifiedOldest) "modified_asc" else "modified_desc"
          onSelectSort(next)
        }
      )
    }
  }
}

@Composable
private fun SortDirectionRow(
  label: String,
  active: Boolean,
  isOldest: Boolean,
  rowTag: String,
  toggleTag: String,
  onSelectRow: () -> Unit,
  onToggleDirection: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val btnShape = RoundedCornerShape(10.dp)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .defaultMinSize(minWidth = 172.dp, minHeight = 46.dp)
      .clickable(onClick = onSelectRow)
      .padding(start = 14.dp, end = 10.dp, top = 7.dp, bottom = 7.dp)
      .testTag(rowTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween
  ) {
    Text(
      text = label,
      style = VeilThemeTokens.cardBodyStyle.copy(
        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
      ),
      color = if (active) colors.accent else colors.text
    )
    Box(
      modifier = Modifier
        .size(32.dp)
        .clip(btnShape)
        .background(if (active) colors.accentContainer else colors.bg)
        .border(
          width = 1.dp,
          color = if (active) colors.accent.copy(alpha = 0.45f) else colors.hiddenBorder.copy(alpha = 0.35f),
          shape = btnShape
        )
        .tactilePress(scaleDown = 0.9f, hapticOnClick = true, onClick = onToggleDirection)
        .semantics { contentDescription = if (isOldest) "$label oldest first" else "$label newest first" }
        .testTag(toggleTag),
      contentAlignment = Alignment.Center
    ) {
      Text(
        text = if (isOldest) "↑" else "↓",
        style = VeilThemeTokens.labelChipStyle.copy(
          fontSize = 14.sp,
          fontWeight = FontWeight.Bold
        ),
        color = if (active) colors.onAccentContainer else colors.muted
      )
    }
  }
}

/**
 * Zero-layout-jump 52.dp Contextual Selection Top Bar matching the Search Bar height:
 * [ X  1 ]   [ Pin ] [ Color ] [ Archive ] [ Delete ] [ More ]
 */
@Composable
fun HomeSelectionTopBar(
  selectedCount: Int,
  allPinned: Boolean,
  allSelected: Boolean,
  enableSharing: Boolean,
  isReceivedProtectedOnly: Boolean = false,
  onClearSelection: () -> Unit,
  onTogglePin: () -> Unit,
  onOpenColorPicker: () -> Unit,
  onArchive: () -> Unit,
  onDelete: () -> Unit,
  onOpenLabels: () -> Unit,
  onOpenReminder: () -> Unit,
  onSelectAll: () -> Unit,
  onMakeCopy: () -> Unit,
  onCopyAllText: () -> Unit,
  onShare: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  var menuExpanded by remember { mutableStateOf(false) }
  val barShape = RoundedCornerShape(26.dp)

  val actionIconTint = if (colors.isSolidAccent) colors.onAccentContainer else colors.text
  val deleteIconTint = if (colors.isSolidAccent) colors.onAccentContainer else colors.doodlePink

  Row(
    modifier = modifier
      .fillMaxWidth()
      .height(52.dp)
      .shadow(
        elevation = if (colors.isDark) 4.dp else 2.5.dp,
        shape = barShape,
        ambientColor = colors.shadow,
        spotColor = colors.shadow
      )
      .clip(barShape)
      .background(colors.accentContainer)
      .border(1.dp, colors.accent.copy(alpha = 0.32f), barShape)
      .padding(horizontal = 6.dp)
      .testTag("home_selection_top_bar"),
    verticalAlignment = Alignment.CenterVertically
  ) {
    Box(
      modifier = Modifier
        .size(40.dp)
        .clip(CircleShape)
        .tactilePress(scaleDown = 0.88f, hapticOnClick = true, onClick = onClearSelection)
        .semantics { contentDescription = "Clear selection" }
        .testTag("selection_clear_button"),
      contentAlignment = Alignment.Center
    ) {
      VeilIcons.Close(tint = colors.onAccentContainer, size = 18.dp)
    }

    Text(
      text = "$selectedCount",
      style = VeilThemeTokens.cardTitleStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
      color = colors.onAccentContainer,
      modifier = Modifier.padding(start = 2.dp, end = 4.dp)
    )

    Spacer(modifier = Modifier.weight(1f))

    if (!isReceivedProtectedOnly) {
      SelectionBarIconButton(
        description = if (allPinned) "Unpin selected notes" else "Pin selected notes",
        tag = "selection_pin_button",
        onClick = onTogglePin
      ) {
        VeilIcons.Pin(tint = if (allPinned) colors.onAccentContainer else actionIconTint, size = 19.dp)
      }

      SelectionBarIconButton(
        description = "Change color for selected notes",
        tag = "selection_color_button",
        onClick = onOpenColorPicker
      ) {
        VeilIcons.PaletteOutline(tint = actionIconTint, size = 19.dp)
      }

      SelectionBarIconButton(
        description = "Archive selected notes",
        tag = "selection_archive_button",
        onClick = onArchive
      ) {
        VeilIcons.Archive(tint = actionIconTint, size = 19.dp)
      }
    }

    SelectionBarIconButton(
      description = "Move selected notes to trash",
      tag = "selection_delete_button",
      onClick = onDelete
    ) {
      VeilIcons.Trash(tint = deleteIconTint, size = 19.dp)
    }

    Box {
      SelectionBarIconButton(
        description = "More selection actions",
        tag = "selection_more_button",
        onClick = { menuExpanded = true }
      ) {
        VeilIcons.MoreVert(tint = colors.onAccentContainer, size = 19.dp)
      }

      DropdownMenu(
        expanded = menuExpanded,
        onDismissRequest = { menuExpanded = false },
        containerColor = colors.surface,
        shape = RoundedCornerShape(18.dp)
      ) {
        val menuTextStyle = VeilThemeTokens.cardBodyStyle.copy(fontWeight = FontWeight.Normal)
        if (!isReceivedProtectedOnly) {
          DropdownMenuItem(
            text = { Text("Reminder", style = menuTextStyle, color = colors.text) },
            leadingIcon = { VeilIcons.Bell(tint = colors.text, size = 19.dp) },
            onClick = {
              menuExpanded = false
              onOpenReminder()
            },
            modifier = Modifier.testTag("selection_menu_reminder")
          )
          DropdownMenuItem(
            text = { Text("Labels", style = menuTextStyle, color = colors.text) },
            leadingIcon = { VeilIcons.Tag(tint = colors.text, size = 19.dp) },
            onClick = {
              menuExpanded = false
              onOpenLabels()
            },
            modifier = Modifier.testTag("selection_menu_labels")
          )
          DropdownMenuItem(
            text = { Text("Copy", style = menuTextStyle, color = colors.text) },
            leadingIcon = { VeilIcons.CopyOutline(tint = colors.text, size = 19.dp) },
            onClick = {
              menuExpanded = false
              onMakeCopy()
            },
            modifier = Modifier.testTag("selection_menu_copy_note")
          )
          DropdownMenuItem(
            text = { Text("Copy all text", style = menuTextStyle, color = colors.text) },
            leadingIcon = { VeilIcons.NoteDoc(tint = colors.text, size = 19.dp) },
            onClick = {
              menuExpanded = false
              onCopyAllText()
            },
            modifier = Modifier.testTag("selection_menu_copy_text")
          )
          if (enableSharing) {
            DropdownMenuItem(
              text = { Text("Share", style = menuTextStyle, color = colors.text) },
              leadingIcon = { VeilIcons.ShareOutline(tint = colors.text, size = 19.dp) },
              onClick = {
                menuExpanded = false
                onShare()
              },
              modifier = Modifier.testTag("selection_menu_share")
            )
          }
        }
        DropdownMenuItem(
          text = {
            Text(
              text = if (allSelected) "Deselect all" else "Select all",
              style = menuTextStyle,
              color = colors.text
            )
          },
          leadingIcon = { VeilIcons.SelectAllOutline(tint = colors.text, size = 19.dp) },
          onClick = {
            menuExpanded = false
            onSelectAll()
          },
          modifier = Modifier.testTag("selection_menu_select_all")
        )
      }
    }
  }
}

@Composable
private fun SelectionBarIconButton(
  description: String,
  tag: String,
  onClick: () -> Unit,
  content: @Composable () -> Unit
) {
  Box(
    modifier = Modifier
      .size(38.dp)
      .clip(CircleShape)
      .tactilePress(scaleDown = 0.86f, hapticOnClick = true, onClick = onClick)
      .semantics { contentDescription = description }
      .testTag(tag),
    contentAlignment = Alignment.Center
  ) {
    content()
  }
}

/**
 * 5-second floating "Archived — Undo" toast bar with subtle linear countdown indicator.
 */
@Composable
fun ArchiveUndoToast(
  visible: Boolean,
  toastKey: Long,
  message: String,
  showUndo: Boolean,
  onUndo: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val reduceMotion = VeilThemeTokens.reduceMotion
  val progress = remember(toastKey) { Animatable(1f) }

  LaunchedEffect(visible, toastKey) {
    if (visible && showUndo) {
      progress.snapTo(1f)
      progress.animateTo(
        targetValue = 0f,
        animationSpec = tween(durationMillis = 5000, easing = LinearEasing)
      )
    }
  }

  AnimatedVisibility(
    visible = visible,
    enter = slideInVertically(
      spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMedium)
    ) { it } + fadeIn(tween(if (reduceMotion) 0 else 180)),
    exit = slideOutVertically { it } + fadeOut(tween(if (reduceMotion) 0 else 150)),
    modifier = modifier
  ) {
    val shape = RoundedCornerShape(18.dp)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .shadow(12.dp, shape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
        .clip(shape)
        .background(colors.surface)
        .border(1.dp, colors.hiddenBorder.copy(alpha = 0.5f), shape)
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {}
        )
        .testTag("archive_undo_toast")
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          VeilIcons.Archive(tint = colors.accent, size = 18.dp)
          Text(
            text = message,
            style = VeilTextStyles.cardBody.copy(fontWeight = FontWeight.Medium),
            color = colors.text
          )
        }
        if (showUndo) {
          Text(
            text = "Undo",
            style = VeilTextStyles.cardTitle.copy(color = colors.onAccentContainer),
            modifier = Modifier
              .clip(RoundedCornerShape(12.dp))
              .background(colors.accentContainer)
              .tactilePress(scaleDown = 0.90f, hapticOnClick = true, onClick = onUndo)
              .padding(horizontal = 12.dp, vertical = 6.dp)
              .testTag("archive_undo_button")
          )
        }
      }
      if (showUndo) {
        Box(
          modifier = Modifier
            .fillMaxWidth(progress.value.coerceIn(0f, 1f))
            .height(2.5.dp)
            .background(colors.accent)
        )
      }
    }
  }
}
