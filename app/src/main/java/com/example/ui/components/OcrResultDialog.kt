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
import androidx.compose.ui.graphics.Color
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

/**
 * Clean ModalBottomSheet displaying all extracted OCR text for easy reading,
 * editing, copying, or inserting into the note (Dual-Mode OCR "Text View").
 */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun OcrTextViewSheet(
  initialText: String,
  containerColor: Color = VeilThemeTokens.colors.surface,
  contentColor: Color = VeilThemeTokens.colors.text,
  fieldBgColor: Color = VeilThemeTokens.colors.bg,
  onCopy: (String) -> Unit,
  onInsertIntoNote: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val mutedInk = contentColor.copy(alpha = 0.72f)
  val sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
  var editableText by remember(initialText) { mutableStateOf(initialText) }

  androidx.compose.material3.ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 20.dp, end = 20.dp, bottom = 26.dp)
        .testTag("ocr_text_view_sheet"),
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
          VeilIcons.TextScanOutline(tint = colors.accent, size = 20.dp)
          Text(
            text = "Text View",
            style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = contentColor
          )
        }
        TextButton(onClick = onDismiss) {
          Text("Done", style = VeilTextStyles.cardTitle, color = mutedInk)
        }
      }

      BasicTextField(
        value = editableText,
        onValueChange = { editableText = it },
        textStyle = VeilTextStyles.cardBody.copy(
          color = contentColor,
          fontSize = 14.5.sp,
          lineHeight = 22.sp
        ),
        cursorBrush = SolidColor(colors.accent),
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(min = 120.dp, max = 320.dp)
          .clip(RoundedCornerShape(16.dp))
          .background(fieldBgColor)
          .border(1.dp, contentColor.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
          .verticalScroll(rememberScrollState())
          .padding(14.dp)
          .testTag("ocr_text_view_input")
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        androidx.compose.material3.OutlinedButton(
          enabled = editableText.isNotBlank(),
          onClick = { onCopy(editableText.trim()) },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier.weight(1f).testTag("ocr_text_view_copy_button")
        ) {
          Text("Copy Text", color = contentColor, fontWeight = FontWeight.SemiBold)
        }
        androidx.compose.material3.Button(
          enabled = editableText.isNotBlank(),
          onClick = { onInsertIntoNote(editableText.trim()) },
          shape = RoundedCornerShape(14.dp),
          colors = androidx.compose.material3.ButtonDefaults.buttonColors(
            containerColor = colors.accent,
            contentColor = colors.onAccent
          ),
          modifier = Modifier.weight(1f).testTag("ocr_text_view_insert_button")
        ) {
          Text("Insert", fontWeight = FontWeight.SemiBold)
        }
      }
    }
  }
}
