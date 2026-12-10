package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun OcrResultDialog(
  initialText: String,
  onCopy: (String) -> Unit,
  onInsertIntoNote: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  var editableText by remember(initialText) { mutableStateOf(initialText) }

  AlertDialog(
    onDismissRequest = onDismiss,
    containerColor = colors.surface,
    titleContentColor = colors.text,
    textContentColor = colors.text,
    shape = RoundedCornerShape(24.dp),
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        VeilIcons.TextScanOutline(tint = colors.accent, size = 20.dp)
        Text(
          text = "Extracted Text",
          style = VeilTextStyles.cardTitle.copy(fontWeight = FontWeight.SemiBold)
        )
      }
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
          text = "Detected offline on your device. Edit if needed, then copy or insert into this note.",
          style = VeilTextStyles.meta,
          color = colors.muted
        )
        BasicTextField(
          value = editableText,
          onValueChange = { editableText = it },
          textStyle = VeilTextStyles.cardBody.copy(
            color = colors.text,
            fontSize = 14.sp,
            lineHeight = 20.sp
          ),
          cursorBrush = SolidColor(colors.accent),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp, max = 260.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, colors.accentSoft, RoundedCornerShape(14.dp))
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("ocr_extracted_text_input")
        )
      }
    },
    confirmButton = {
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextButton(
          enabled = editableText.isNotBlank(),
          onClick = { onCopy(editableText.trim()) },
          modifier = Modifier.testTag("ocr_copy_button")
        ) {
          Text("Copy", color = colors.text, fontWeight = FontWeight.Medium)
        }
        TextButton(
          enabled = editableText.isNotBlank(),
          onClick = { onInsertIntoNote(editableText.trim()) },
          modifier = Modifier.testTag("ocr_insert_button")
        ) {
          Text("Insert into Note", color = colors.accent, fontWeight = FontWeight.SemiBold)
        }
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", color = colors.muted)
      }
    }
  )
}
