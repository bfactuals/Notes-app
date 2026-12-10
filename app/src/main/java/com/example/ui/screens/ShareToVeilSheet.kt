package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.LinkPlatform
import com.example.data.SmartLinkUtils
import com.example.ui.components.LinkPlatformIcons
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShareToVeilBottomSheetContent(
  cleanUrl: String,
  domain: String,
  platform: LinkPlatform,
  trackingStripped: Boolean,
  initialSubject: String,
  hasStealthVaultPassword: Boolean,
  showQuickIntentChips: Boolean = true,
  intentTags: List<String> = SmartLinkUtils.QUICK_INTENT_TAGS,
  onUpdateIntentTags: (List<String>) -> Unit = {},
  onDismiss: () -> Unit,
  onSave: (reason: String, intentTag: String, reminderPreset: String, saveToVault: Boolean) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val platformAccent = remember(platform, colors.isDark, colors.accent) {
    LinkPlatformIcons.accentColor(platform, colors.isDark, colors.accent)
  }

  var reasonText by remember(initialSubject) {
    mutableStateOf(
      if (initialSubject.isNotBlank() && !initialSubject.contains("http", ignoreCase = true)) {
        initialSubject.take(120)
      } else {
        ""
      }
    )
  }
  var selectedIntentTag by remember { mutableStateOf("") }
  var localIntentTags by remember(intentTags) { mutableStateOf(intentTags) }
  var isEditingIntents by remember { mutableStateOf(false) }
  var editingOriginalTag by remember { mutableStateOf<String?>(null) }
  var showCustomIntentInput by remember { mutableStateOf(false) }
  var customIntentDraft by remember { mutableStateOf("") }
  val customIntentFocusRequester = remember { FocusRequester() }
  var selectedReminderPreset by remember { mutableStateOf("") }
  var saveToVault by remember { mutableStateOf(false) }

  LaunchedEffect(showCustomIntentInput, editingOriginalTag) {
    if (showCustomIntentInput || editingOriginalTag != null) {
      runCatching { customIntentFocusRequester.requestFocus() }
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onDismiss
      ),
    contentAlignment = Alignment.BottomCenter
  ) {
    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 560.dp)
        .shadow(20.dp, sheetShape, ambientColor = colors.toolbarShadow, spotColor = colors.toolbarShadow)
        .clip(sheetShape)
        .background(colors.surface)
        .border(1.dp, colors.hiddenBorder.copy(alpha = 0.25f), sheetShape)
        .pointerInput(Unit) {}
        .navigationBarsPadding()
        .imePadding()
        .padding(horizontal = 20.dp, vertical = 14.dp)
        .testTag("share_to_veil_sheet"),
      verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
      // Handle pill
      Box(
        modifier = Modifier
          .align(Alignment.CenterHorizontally)
          .width(38.dp)
          .height(4.dp)
          .clip(CircleShape)
          .background(colors.muted.copy(alpha = 0.3f))
      )

      // Header with Platform Badge + Close button
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(platformAccent.copy(alpha = 0.14f)),
          contentAlignment = Alignment.Center
        ) {
          LinkPlatformIcons.PlatformIcon(
            platform = platform,
            tint = platformAccent,
            size = 20.dp
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            Text(
              text = "Save to Veil",
              style = VeilTextStyles.cardTitle.copy(fontSize = 16.5.sp, fontWeight = FontWeight.Bold),
              color = colors.text
            )
            Box(
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(platformAccent.copy(alpha = 0.14f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
                .testTag("share_platform_badge")
            ) {
              Text(
                text = platform.label,
                style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
                color = platformAccent
              )
            }
          }
          Spacer(modifier = Modifier.height(2.dp))
          Text(
            text = if (trackingStripped) "$domain · Tracking stripped" else domain.ifBlank { cleanUrl },
            style = VeilTextStyles.meta.copy(fontSize = 12.sp),
            color = colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Box(
          modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .tactilePress(scaleDown = 0.9f, hapticOnClick = true, role = Role.Button) {
              onDismiss()
            }
            .testTag("share_close_button"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Close(tint = colors.muted, size = 18.dp)
        }
      }

      // 1-line "Why I saved this" input
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.bg)
          .border(1.dp, colors.accent.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
          .padding(horizontal = 14.dp, vertical = 12.dp)
      ) {
        if (reasonText.isEmpty()) {
          Text(
            text = "Why I saved this (e.g., color grading tutorial)...",
            style = VeilTextStyles.cardBody,
            color = colors.muted
          )
        }
        BasicTextField(
          value = reasonText,
          onValueChange = { if (it.length <= 160) reasonText = it.replace("\n", " ") },
          singleLine = true,
          textStyle = VeilTextStyles.cardBody.copy(color = colors.text),
          cursorBrush = SolidColor(colors.accent),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("share_reason_input")
        )
      }

      // Quick Intent Tags: Watch, Idea, Buy, Work + '+' custom intent + Edit/Delete controls
      if (showQuickIntentChips) {
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
          ) {
            Text(
              text = if (isEditingIntents) "QUICK INTENT · TAP TO RENAME" else "QUICK INTENT",
              style = VeilTextStyles.sectionLabel.copy(fontSize = 10.5.sp),
              color = colors.muted,
              modifier = Modifier.weight(1f)
            )
            Text(
              text = if (isEditingIntents) "Done" else "Edit",
              style = VeilTextStyles.labelChip.copy(
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold
              ),
              color = colors.accent,
              modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                  isEditingIntents = !isEditingIntents
                  if (!isEditingIntents) {
                    editingOriginalTag = null
                    customIntentDraft = ""
                  }
                }
                .padding(horizontal = 6.dp, vertical = 2.dp)
                .testTag("share_intent_edit_toggle")
            )
          }

          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            localIntentTags.forEach { tag ->
              val selected = selectedIntentTag == tag
              val isBeingRenamed = editingOriginalTag == tag
              ShareChip(
                label = tag,
                selected = selected || isBeingRenamed,
                accent = colors.accent,
                showDelete = isEditingIntents,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  if (isEditingIntents) {
                    editingOriginalTag = tag
                    customIntentDraft = tag
                    showCustomIntentInput = false
                  } else {
                    selectedIntentTag = if (selected) "" else tag
                  }
                },
                onDelete = {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  val updated = localIntentTags.filterNot { it == tag }
                  localIntentTags = updated
                  onUpdateIntentTags(updated)
                  if (selectedIntentTag == tag) selectedIntentTag = ""
                  if (editingOriginalTag == tag) {
                    editingOriginalTag = null
                    customIntentDraft = ""
                  }
                },
                testTag = "share_intent_${tag.lowercase()}"
              )
            }
            val plusShape = RoundedCornerShape(14.dp)
            Box(
              modifier = Modifier
                .height(34.dp)
                .widthIn(min = 38.dp)
                .clip(plusShape)
                .background(if (showCustomIntentInput) colors.accentContainer else colors.bg)
                .border(
                  width = 1.dp,
                  color = if (showCustomIntentInput) colors.accent else colors.hiddenBorder.copy(alpha = 0.4f),
                  shape = plusShape
                )
                .tactilePress(scaleDown = 0.92f, hapticOnClick = true, role = Role.Button) {
                  editingOriginalTag = null
                  customIntentDraft = ""
                  showCustomIntentInput = !showCustomIntentInput
                }
                .semantics { contentDescription = "Add custom intent" }
                .padding(horizontal = 10.dp)
                .testTag("share_intent_add_custom"),
              contentAlignment = Alignment.Center
            ) {
              VeilIcons.Plus(
                tint = if (showCustomIntentInput) colors.onAccentContainer else colors.text,
                size = 15.dp
              )
            }
          }

          AnimatedVisibility(visible = showCustomIntentInput || editingOriginalTag != null) {
            fun commitIntentDraft() {
              val cleaned = customIntentDraft.trim().take(24)
              if (cleaned.isEmpty()) return
              val targetOld = editingOriginalTag
              if (targetOld != null) {
                val updated = localIntentTags
                  .map { if (it == targetOld) cleaned else it }
                  .distinctBy { it.lowercase() }
                localIntentTags = updated
                onUpdateIntentTags(updated)
                if (selectedIntentTag == targetOld) {
                  selectedIntentTag = cleaned
                }
                editingOriginalTag = null
              } else {
                val existingMatch = localIntentTags.firstOrNull { it.equals(cleaned, ignoreCase = true) }
                val targetTag = existingMatch ?: cleaned
                if (existingMatch == null) {
                  val updated = localIntentTags + cleaned
                  localIntentTags = updated
                  onUpdateIntentTags(updated)
                }
                selectedIntentTag = targetTag
                showCustomIntentInput = false
              }
              customIntentDraft = ""
            }

            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.bg)
                .border(1.dp, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                .padding(start = 12.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
              Box(modifier = Modifier.weight(1f)) {
                if (customIntentDraft.isEmpty()) {
                  Text(
                    text = if (editingOriginalTag != null) {
                      "Rename \"$editingOriginalTag\"..."
                    } else {
                      "Custom intent (e.g., Recipe, Design)..."
                    },
                    style = VeilTextStyles.cardBody.copy(fontSize = 13.sp),
                    color = colors.muted
                  )
                }
                BasicTextField(
                  value = customIntentDraft,
                  onValueChange = { if (it.length <= 24) customIntentDraft = it.replace("\n", "") },
                  singleLine = true,
                  textStyle = VeilTextStyles.cardBody.copy(fontSize = 13.sp, color = colors.text),
                  cursorBrush = SolidColor(colors.accent),
                  keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                  keyboardActions = KeyboardActions(onDone = { commitIntentDraft() }),
                  modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(customIntentFocusRequester)
                    .testTag("share_custom_intent_input")
                )
              }
              Box(
                modifier = Modifier
                  .height(30.dp)
                  .clip(RoundedCornerShape(9.dp))
                  .background(if (customIntentDraft.isNotBlank()) colors.accent else colors.surface)
                  .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                    commitIntentDraft()
                  }
                  .padding(horizontal = 11.dp)
                  .testTag("share_custom_intent_confirm"),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = if (editingOriginalTag != null) "Save" else "Add",
                  style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold),
                  color = if (customIntentDraft.isNotBlank()) colors.onAccent else colors.muted
                )
              }
            }
          }
        }
      }

      // 1-Tap Watch Later Reminder: Tonight, Tomorrow, Weekend
      Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        Text(
          text = "WATCH LATER REMINDER",
          style = VeilTextStyles.sectionLabel.copy(fontSize = 10.5.sp),
          color = colors.muted
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          listOf("Tonight" to "tonight", "Tomorrow" to "tomorrow", "Weekend" to "weekend").forEach { (label, key) ->
            val selected = selectedReminderPreset == key
            ShareChip(
              label = label,
              selected = selected,
              accent = colors.accent,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                selectedReminderPreset = if (selected) "" else key
              },
              testTag = "share_reminder_$key"
            )
          }
        }
      }

      // Direct to Stealth Vault toggle
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(14.dp))
          .background(colors.bg)
          .clickable(role = Role.Switch) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            saveToVault = !saveToVault
          }
          .padding(horizontal = 12.dp, vertical = 8.dp)
          .testTag("share_vault_toggle_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (saveToVault) colors.accentContainer else colors.surface),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.LockOutline(
            tint = if (saveToVault) colors.onAccentContainer else colors.muted,
            size = 18.dp
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Direct to Stealth Vault",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp),
            color = colors.text
          )
          Text(
            text = if (hasStealthVaultPassword) {
              "Hidden from Home feed immediately"
            } else {
              "Set your secret code in Settings to reveal"
            },
            style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
            color = colors.muted
          )
        }
        Switch(
          checked = saveToVault,
          onCheckedChange = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            saveToVault = it
          },
          colors = SwitchDefaults.colors(
            checkedThumbColor = colors.onAccent,
            checkedTrackColor = colors.accent,
            uncheckedThumbColor = colors.muted,
            uncheckedTrackColor = colors.surface
          ),
          modifier = Modifier.testTag("share_vault_switch")
        )
      }

      // Save CTA button
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(colors.accent)
          .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
            onSave(reasonText, selectedIntentTag, selectedReminderPreset, saveToVault)
          }
          .testTag("share_save_button"),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = if (saveToVault) "Save to Stealth Vault" else "Save Link",
          style = VeilTextStyles.cardTitle.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
          color = colors.onAccent
        )
      }
    }
  }
}

@Composable
private fun ShareChip(
  label: String,
  selected: Boolean,
  accent: Color,
  showDelete: Boolean = false,
  onClick: () -> Unit,
  onDelete: (() -> Unit)? = null,
  testTag: String
) {
  val colors = VeilThemeTokens.colors
  val chipShape = RoundedCornerShape(14.dp)
  Row(
    modifier = Modifier
      .height(34.dp)
      .clip(chipShape)
      .background(if (selected) colors.accentContainer else colors.bg)
      .border(
        width = 1.dp,
        color = if (selected) accent else colors.hiddenBorder.copy(alpha = 0.35f),
        shape = chipShape
      )
      .tactilePress(scaleDown = 0.94f, hapticOnClick = false, role = Role.Button, onClick = onClick)
      .padding(start = 13.dp, end = if (showDelete && onDelete != null) 7.dp else 13.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(5.dp)
  ) {
    Text(
      text = label,
      style = VeilTextStyles.labelChip.copy(
        fontSize = 12.5.sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
      ),
      color = if (selected) colors.onAccentContainer else colors.text
    )
    if (showDelete && onDelete != null) {
      Box(
        modifier = Modifier
          .size(20.dp)
          .clip(CircleShape)
          .background(colors.surface)
          .tactilePress(scaleDown = 0.88f, hapticOnClick = false, role = Role.Button, onClick = onDelete)
          .semantics { contentDescription = "Delete $label intent" }
          .testTag("${testTag}_delete"),
        contentAlignment = Alignment.Center
      ) {
        VeilIcons.Close(tint = colors.muted, size = 11.dp)
      }
    }
  }
}
