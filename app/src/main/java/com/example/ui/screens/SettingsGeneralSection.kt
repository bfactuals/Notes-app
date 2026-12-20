package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.components.LabelManagerSheet
import com.example.ui.components.VeilIcons
import com.example.ui.theme.VeilThemeTokens
import com.example.viewmodel.VeilViewModel
import com.example.viewmodel.deleteGlobalLabel
import com.example.viewmodel.deleteTagGlobally
import com.example.viewmodel.renameGlobalLabel
import com.example.viewmodel.renameTagGlobally
import com.example.viewmodel.setAllowScreenshotsInVault
import com.example.viewmodel.setHapticFeedbackEnabled
import com.example.viewmodel.setMoveTickedToBottom
import com.example.viewmodel.setQuickIntentChipsOnLinkShare
import com.example.viewmodel.setQuickIntentTags
import com.example.viewmodel.setShowLockIconOnLockedCards
import com.example.viewmodel.setShowNotePills
import com.example.viewmodel.setShowTopFilterTabs
import com.example.viewmodel.setShowTransferIconOnHome
import com.example.viewmodel.setSwipeToArchive

@Composable
fun GeneralSettingsScreen(
  viewModel: VeilViewModel,
  onBack: () -> Unit
) {
  val colors = VeilThemeTokens.colors

  Scaffold(containerColor = colors.bg) { innerPadding ->
    Column(
      modifier = Modifier
        .fillMaxSize()
        .padding(bottom = innerPadding.calculateBottomPadding())
        .background(colors.bg)
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = "Navigate back" }
            .testTag("general_settings_back_button")
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
        }
        Text(
          text = "General",
          style = VeilThemeTokens.editorTitleStyle,
          color = colors.text
        )
      }

      LazyColumn(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        item {
          SettingsGeneralCard(viewModel = viewModel)
        }
      }
    }
  }
}

@Composable
fun SettingsGeneralCard(viewModel: VeilViewModel) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current

  val showNotePills by viewModel.showNotePills.collectAsState()
  val showTopFilterTabs by viewModel.showTopFilterTabs.collectAsState()
  val swipeToArchive by viewModel.swipeToArchive.collectAsState()
  val showTransferIconOnHome by viewModel.showTransferIconOnHome.collectAsState()
  val quickIntentChipsOnLinkShare by viewModel.quickIntentChipsOnLinkShare.collectAsState()
  val quickIntentTags by viewModel.quickIntentTags.collectAsState()
  val showLockIconOnLockedCards by viewModel.showLockIconOnLockedCards.collectAsState()
  val allowScreenshotsInVault by viewModel.allowScreenshotsInVault.collectAsState()
  val moveTickedToBottom by viewModel.moveTickedToBottom.collectAsState()
  val hapticFeedbackEnabled by viewModel.hapticFeedbackEnabled.collectAsState()
  val allLabels by viewModel.allLabels.collectAsState()

  var showManageTagsDialog by remember { mutableStateOf(false) }
  var showManageLabelsSheet by remember { mutableStateOf(false) }

  if (showManageTagsDialog) {
    ManageIntentTagsDialog(
      tags = quickIntentTags,
      onUpdateTags = { updated -> viewModel.setQuickIntentTags(updated) },
      onRenameTag = { oldTag, newTag -> viewModel.renameTagGlobally(oldTag, newTag) },
      onDeleteTag = { deletedTag -> viewModel.deleteTagGlobally(deletedTag) },
      onDismiss = { showManageTagsDialog = false }
    )
  }

  if (showManageLabelsSheet) {
    LabelManagerSheet(
      labels = allLabels,
      onAddLabel = { label -> viewModel.addGlobalLabel(label) },
      onRenameLabel = { oldLabel, newLabel -> viewModel.renameGlobalLabel(oldLabel, newLabel) },
      onDeleteLabel = { label -> viewModel.deleteGlobalLabel(label) },
      onDismiss = { showManageLabelsSheet = false }
    )
  }

  SettingsCardGroup {
    SettingsSwitchRow(
      title = "Show Labels on Cards",
      subtitle = "Display label, reminder, and intent pills on Home cards",
      checked = showNotePills,
      onCheckedChange = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.setShowNotePills(it)
      },
      icon = { VeilIcons.Tag(tint = colors.text, size = 21.dp) },
      tag = "general_show_note_pills_switch"
    )
    GeneralRowDivider()
    SettingsSwitchRow(
      title = "Show Category Bar",
      subtitle = "Show label and category pills below the Home search bar",
      checked = showTopFilterTabs,
      onCheckedChange = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.setShowTopFilterTabs(it)
      },
      icon = { VeilIcons.GridOutline(tint = colors.text, size = 21.dp) },
      tag = "general_show_top_filter_tabs_switch"
    )
    GeneralRowDivider()
    SettingsRow(
      title = "Manage Labels",
      subtitle = allLabels.take(4).joinToString(" · ").ifEmpty { "Create, rename, or remove note labels" },
      icon = { VeilIcons.Tag(tint = colors.text, size = 21.dp) },
      trailing = { VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp) },
      onClick = { showManageLabelsSheet = true },
      tag = "general_manage_labels_row"
    )
    GeneralRowDivider()
    SettingsSwitchRow(
      title = "Swipe Card to Archive",
      subtitle = "Swipe note cards horizontally to archive",
      checked = swipeToArchive,
      onCheckedChange = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.setSwipeToArchive(it)
      },
      icon = { VeilIcons.Archive(tint = colors.text, size = 21.dp) },
      tag = "general_swipe_to_archive_switch"
    )
    GeneralRowDivider()
    SettingsSwitchRow(
      title = "Show Transfer Icon (⇄) on Home",
      subtitle = "Quick shortcut to PC Workspace and QR sharing",
      checked = showTransferIconOnHome,
      onCheckedChange = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.setShowTransferIconOnHome(it)
      },
      icon = { VeilIcons.TransferArrows(tint = colors.text, size = 21.dp) },
      tag = "general_show_transfer_icon_switch"
    )
    GeneralRowDivider()
    SettingsSwitchRow(
      title = "Quick Intent Chips on Link Share",
      subtitle = "Show Watch, Idea, Buy, Work tags when sharing links",
      checked = quickIntentChipsOnLinkShare,
      onCheckedChange = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.setQuickIntentChipsOnLinkShare(it)
      },
      icon = { VeilIcons.LinkOutline(tint = colors.text, size = 21.dp) },
      tag = "general_quick_intent_chips_switch"
    )
    GeneralRowDivider()
    SettingsRow(
      title = "Manage Tags",
      subtitle = quickIntentTags.joinToString(" · ").ifEmpty { "Add or edit quick intent tags" },
      icon = { VeilIcons.Tag(tint = colors.text, size = 21.dp) },
      trailing = { VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp) },
      onClick = { showManageTagsDialog = true },
      tag = "general_manage_tags_row"
    )
    GeneralRowDivider()
    SettingsSwitchRow(
      title = "Show Lock Icon on Locked Cards",
      subtitle = "Show a subtle lock icon on locked note cards",
      checked = showLockIconOnLockedCards,
      onCheckedChange = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.setShowLockIconOnLockedCards(it)
      },
      icon = { VeilIcons.LockOutline(tint = colors.text, size = 21.dp) },
      tag = "general_show_lock_icon_switch"
    )
    GeneralRowDivider()
    SettingsSwitchRow(
      title = "Allow Screenshots in My Vault",
      subtitle = "By default, screenshots are blocked inside My Vault",
      checked = allowScreenshotsInVault,
      onCheckedChange = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.setAllowScreenshotsInVault(it)
      },
      icon = { VeilIcons.ShieldCheckOutline(tint = colors.text, size = 21.dp) },
      tag = "general_allow_screenshots_vault_switch"
    )
    GeneralRowDivider()
    SettingsSwitchRow(
      title = "Move ticked items to bottom",
      subtitle = "Keep unchecked items at the top of checklists",
      checked = moveTickedToBottom,
      onCheckedChange = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        viewModel.setMoveTickedToBottom(it)
      },
      icon = { VeilIcons.Checklist(tint = colors.text, size = 21.dp) },
      tag = "move_ticked_bottom_switch"
    )
    GeneralRowDivider()
    SettingsSwitchRow(
      title = "Haptic feedback",
      subtitle = "Tactile vibration for taps, pin hold, and drag",
      checked = hapticFeedbackEnabled,
      onCheckedChange = { enabled ->
        viewModel.setHapticFeedbackEnabled(enabled)
        if (enabled) {
          haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
      },
      icon = { VeilIcons.InfoOutline(tint = colors.text, size = 21.dp) },
      tag = "haptic_feedback_switch"
    )
  }
}

@Composable
private fun ManageIntentTagsDialog(
  tags: List<String>,
  onUpdateTags: (List<String>) -> Unit,
  onRenameTag: (String, String) -> Unit,
  onDeleteTag: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  var newTagText by remember { mutableStateOf("") }
  var editingIndex by remember { mutableIntStateOf(-1) }
  var editingText by remember { mutableStateOf("") }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surface,
    titleContentColor = colors.text,
    shape = RoundedCornerShape(22.dp),
    title = {
      Text(
        text = "Manage Intent Tags",
        style = VeilThemeTokens.cardTitleStyle.copy(fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
    },
    text = {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Text(
          text = "Customize tags shown when saving shared links.",
          style = VeilThemeTokens.metaStyle,
          color = colors.muted
        )

        if (tags.isEmpty()) {
          Text(
            text = "No tags yet. Add one below.",
            style = VeilThemeTokens.cardBodyStyle,
            color = colors.muted
          )
        } else {
          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            tags.forEachIndexed { index, tag ->
              if (editingIndex == index) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                  OutlinedTextField(
                    value = editingText,
                    onValueChange = { editingText = it.take(24) },
                    singleLine = true,
                    textStyle = VeilThemeTokens.cardBodyStyle,
                    colors = OutlinedTextFieldDefaults.colors(
                      focusedBorderColor = colors.accent,
                      unfocusedBorderColor = colors.hiddenBorder,
                      focusedTextColor = colors.text,
                      unfocusedTextColor = colors.text
                    ),
                    modifier = Modifier
                      .weight(1f)
                      .testTag("manage_tags_edit_input_$index")
                  )
                  TextButton(
                    onClick = {
                      val clean = editingText.trim()
                      if (clean.isNotEmpty() && !clean.equals(tag, ignoreCase = false)) {
                        onRenameTag(tag, clean)
                      }
                      editingIndex = -1
                    },
                    modifier = Modifier.testTag("manage_tags_save_edit_$index")
                  ) {
                    Text("Save", color = colors.accent)
                  }
                }
              } else {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.bg.copy(alpha = 0.72f))
                    .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Text(
                    text = tag,
                    style = VeilThemeTokens.cardBodyStyle,
                    color = colors.text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                  )
                  IconButton(
                    onClick = {
                      editingIndex = index
                      editingText = tag
                    },
                    modifier = Modifier
                      .size(48.dp)
                      .semantics { contentDescription = "Rename tag $tag" }
                      .testTag("manage_tags_rename_$index")
                  ) {
                    VeilIcons.Pen(tint = colors.muted, size = 16.dp)
                  }
                  IconButton(
                    onClick = {
                      onDeleteTag(tag)
                    },
                    modifier = Modifier
                      .size(48.dp)
                      .semantics { contentDescription = "Delete tag $tag" }
                      .testTag("manage_tags_delete_$index")
                  ) {
                    VeilIcons.Close(tint = colors.muted, size = 16.dp)
                  }
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(2.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          OutlinedTextField(
            value = newTagText,
            onValueChange = { newTagText = it.take(24) },
            placeholder = { Text("New tag name", style = VeilThemeTokens.cardBodyStyle, color = colors.muted) },
            singleLine = true,
            textStyle = VeilThemeTokens.cardBodyStyle,
            colors = OutlinedTextFieldDefaults.colors(
              focusedBorderColor = colors.accent,
              unfocusedBorderColor = colors.hiddenBorder,
              focusedTextColor = colors.text,
              unfocusedTextColor = colors.text
            ),
            modifier = Modifier
              .weight(1f)
              .testTag("manage_tags_new_input")
          )
          Button(
            onClick = {
              val clean = newTagText.trim()
              if (clean.isNotEmpty() && tags.none { it.equals(clean, ignoreCase = true) }) {
                onUpdateTags(tags + clean)
              }
              newTagText = ""
            },
            enabled = newTagText.isNotBlank(),
            colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
              .height(48.dp)
              .testTag("manage_tags_add_button")
          ) {
            Text("Add", style = VeilThemeTokens.labelChipStyle.copy(fontWeight = FontWeight.SemiBold))
          }
        }
      }
    },
    confirmButton = {
      TextButton(
        onClick = onDismiss,
        modifier = Modifier.testTag("manage_tags_done_button")
      ) {
        Text("Done", color = colors.accent)
      }
    }
  )
}

@Composable
private fun GeneralRowDivider() {
  val colors = VeilThemeTokens.colors
  HorizontalDivider(
    modifier = Modifier.padding(start = 52.dp, end = 14.dp),
    color = colors.accentSoft,
    thickness = 1.dp
  )
}
