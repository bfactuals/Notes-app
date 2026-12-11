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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LabelManagerSheet(
  labels: List<String>,
  onAddLabel: (String) -> Unit,
  onRenameLabel: (String, String) -> Unit,
  onDeleteLabel: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var newLabelText by remember { mutableStateOf("") }
  var editingLabel by remember { mutableStateOf<String?>(null) }
  var editingText by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .imePadding()
        .navigationBarsPadding()
        .padding(horizontal = 20.dp)
        .padding(bottom = 20.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          VeilIcons.Tag(tint = colors.accent, size = 20.dp)
          Text(
            text = "Manage Labels",
            style = VeilThemeTokens.cardTitleStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text
          )
        }
        TextButton(
          onClick = onDismiss,
          modifier = Modifier.testTag("label_manager_done_button")
        ) {
          Text("Done", color = colors.accent, fontWeight = FontWeight.SemiBold)
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        OutlinedTextField(
          value = newLabelText,
          onValueChange = { newLabelText = it.take(28) },
          placeholder = {
            Text(
              text = "Create new label",
              style = VeilThemeTokens.cardBodyStyle,
              color = colors.muted
            )
          },
          singleLine = true,
          textStyle = VeilThemeTokens.cardBodyStyle,
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = colors.accent,
            unfocusedBorderColor = colors.hiddenBorder,
            focusedTextColor = colors.text,
            unfocusedTextColor = colors.text
          ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("label_manager_new_input")
        )
        Button(
          onClick = {
            val clean = newLabelText.trim()
            if (clean.isNotEmpty() && labels.none { it.equals(clean, ignoreCase = true) }) {
              onAddLabel(clean)
            }
            newLabelText = ""
          },
          enabled = newLabelText.isNotBlank(),
          colors = ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent
          ),
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .height(52.dp)
            .testTag("label_manager_add_button")
        ) {
          Text("Add", style = VeilThemeTokens.labelChipStyle.copy(fontWeight = FontWeight.SemiBold))
        }
      }

      if (labels.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg.copy(alpha = 0.65f))
            .padding(vertical = 24.dp, horizontal = 16.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "No labels yet. Add a label to organize your notes.",
            style = VeilThemeTokens.cardBodyStyle,
            color = colors.muted
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 320.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
          itemsIndexed(labels, key = { _, lbl -> lbl.lowercase() }) { index, label ->
            val isEditing = editingLabel == label
            if (isEditing) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(colors.bg.copy(alpha = 0.78f))
                  .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
              ) {
                OutlinedTextField(
                  value = editingText,
                  onValueChange = { editingText = it.take(28) },
                  singleLine = true,
                  textStyle = VeilThemeTokens.cardBodyStyle,
                  colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = colors.accent,
                    unfocusedBorderColor = colors.hiddenBorder,
                    focusedTextColor = colors.text,
                    unfocusedTextColor = colors.text
                  ),
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier
                    .weight(1f)
                    .testTag("label_manager_edit_input_$index")
                )
                TextButton(
                  onClick = {
                    val clean = editingText.trim()
                    if (clean.isNotEmpty() && clean != label) {
                      onRenameLabel(label, clean)
                    }
                    editingLabel = null
                  },
                  modifier = Modifier.testTag("label_manager_save_edit_$index")
                ) {
                  Text("Save", color = colors.accent, fontWeight = FontWeight.SemiBold)
                }
              }
            } else {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(14.dp))
                  .background(colors.bg.copy(alpha = 0.75f))
                  .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
              ) {
                Row(
                  modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(colors.accentContainer)
                    .border(1.dp, colors.accent.copy(alpha = 0.28f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                  VeilIcons.Tag(tint = colors.onAccentContainer, size = 12.dp)
                  Text(
                    text = label,
                    style = VeilThemeTokens.labelChipStyle.copy(fontWeight = FontWeight.Medium),
                    color = colors.onAccentContainer,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                  )
                }
                Spacer(modifier = Modifier.weight(1f))
                IconButton(
                  onClick = {
                    editingLabel = label
                    editingText = label
                  },
                  modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Rename label $label" }
                    .testTag("label_manager_rename_$index")
                ) {
                  VeilIcons.Pen(tint = colors.muted, size = 17.dp)
                }
                IconButton(
                  onClick = {
                    if (editingLabel == label) editingLabel = null
                    onDeleteLabel(label)
                  },
                  modifier = Modifier
                    .size(48.dp)
                    .semantics { contentDescription = "Delete label $label" }
                    .testTag("label_manager_delete_$index")
                ) {
                  VeilIcons.Trash(tint = colors.muted, size = 17.dp)
                }
              }
            }
          }
        }
      }
      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}
