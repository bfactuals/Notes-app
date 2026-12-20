package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.NoteSignatureData
import com.example.ui.theme.DoodleOrange
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SignedNoteSection(
  signature: NoteSignatureData,
  isModified: Boolean,
  isInlineDiffActive: Boolean = true,
  @Suppress("UNUSED_PARAMETER") tonalSurfaceColor: Color,
  contentInk: Color,
  mutedInk: Color,
  onTapBadge: () -> Unit,
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val timestampText = remember(signature.signedAtMs) {
    if (signature.signedAtMs > 0L) {
      SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(signature.signedAtMs))
    } else ""
  }
  val inkPalette = remember(contentInk) { listOf(contentInk) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .padding(vertical = 6.dp)
      .testTag("signed_note_section"),
    verticalArrangement = Arrangement.spacedBy(6.dp)
  ) {
    // Borderless locked signature strokes directly on the note surface
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(74.dp)
        .testTag("locked_signature_canvas")
    ) {
      Canvas(modifier = Modifier.fillMaxSize()) {
        drawNormalizedStrokes(
          strokes = signature.strokes,
          palette = inkPalette,
          eraserColor = Color.Transparent,
          widthScale = 0.92f,
          isDarkCanvas = colors.isDark
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      val modifiedTint = DoodleOrange
      val badgeBg = when {
        isModified && isInlineDiffActive -> modifiedTint.copy(alpha = 0.22f)
        isModified -> modifiedTint.copy(alpha = 0.10f)
        else -> colors.accentContainer.copy(alpha = 0.78f)
      }
      val badgeFg = if (isModified) modifiedTint else colors.onAccentContainer
      Row(
        modifier = Modifier
          .clip(RoundedCornerShape(10.dp))
          .background(badgeBg)
          .then(
            if (isModified && isInlineDiffActive) {
              Modifier.border(1.dp, modifiedTint.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
            } else {
              Modifier
            }
          )
          .tactilePress(scaleDown = 0.95f, hapticOnClick = true, role = Role.Button) {
            onTapBadge()
          }
          .padding(horizontal = 10.dp, vertical = 5.dp)
          .testTag("signed_status_badge"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        VeilIcons.ShieldCheckOutline(tint = badgeFg, size = 14.dp)
        Text(
          text = if (isModified) "Signed · Modified" else "Signed",
          style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
          color = badgeFg,
          maxLines = 1
        )
      }

      if (timestampText.isNotBlank()) {
        Text(
          text = timestampText,
          style = VeilTextStyles.meta.copy(fontSize = 11.sp),
          color = mutedInk,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
fun SignatureDiffDialog(
  signature: NoteSignatureData,
  currentTitle: String,
  currentContent: String,
  canResign: Boolean,
  onResign: () -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val isModified = signature.isModifiedAgainst(currentTitle, currentContent)
  val signedAtLabel = remember(signature.signedAtMs) {
    if (signature.signedAtMs > 0L) {
      SimpleDateFormat("d MMM yyyy, h:mm a", Locale.getDefault()).format(Date(signature.signedAtMs))
    } else "Signed snapshot"
  }
  val borderColor = if (colors.isDark) colors.hiddenBorder.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.09f)
  val inkPalette = remember(colors.text) { listOf(colors.text) }

  Dialog(onDismissRequest = onDismiss) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .clip(RoundedCornerShape(24.dp))
        .background(colors.surface)
        .border(1.dp, borderColor, RoundedCornerShape(24.dp))
        .padding(18.dp)
        .testTag("signature_diff_dialog"),
      verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          VeilIcons.ShieldCheckOutline(
            tint = if (isModified) DoodleOrange else colors.accent,
            size = 18.dp
          )
          Text(
            text = if (isModified) "Signed · Modified" else "Signed",
            style = VeilTextStyles.cardTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
            color = colors.text
          )
        }
        Text(
          text = signedAtLabel,
          style = VeilTextStyles.meta.copy(fontSize = 11.sp),
          color = colors.muted
        )
      }

      Box(
        modifier = Modifier
          .fillMaxWidth()
          .height(64.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(colors.bg)
          .border(1.dp, borderColor, RoundedCornerShape(12.dp))
          .padding(6.dp)
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          drawNormalizedStrokes(
            strokes = signature.strokes,
            palette = inkPalette,
            eraserColor = Color.Transparent,
            widthScale = 0.85f,
            isDarkCanvas = colors.isDark
          )
        }
      }

      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 300.dp)
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        SnapshotTextCard(
          label = "Original",
          title = signature.signedTitle,
          content = signature.signedContent,
          accentColor = colors.accent,
          containerBg = colors.bg,
          borderColor = borderColor
        )

        if (isModified) {
          SnapshotTextCard(
            label = "Modified",
            title = currentTitle,
            content = currentContent,
            accentColor = DoodleOrange,
            containerBg = DoodleOrange.copy(alpha = 0.08f),
            borderColor = DoodleOrange.copy(alpha = 0.35f)
          )
        } else {
          Text(
            text = "No changes since signing.",
            style = VeilTextStyles.meta.copy(fontSize = 12.5.sp),
            color = colors.muted
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(colors.bg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
              onDismiss()
            }
            .testTag("signature_diff_close_btn"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "Close",
            style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text
          )
        }

        if (canResign) {
          Box(
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(colors.accent)
              .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                onDismiss()
                onResign()
              }
              .testTag("signature_diff_resign_btn"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "Re-sign",
              style = VeilTextStyles.labelChip.copy(fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold),
              color = colors.onAccent
            )
          }
        }
      }
    }
  }
}

@Composable
private fun SnapshotTextCard(
  label: String,
  title: String,
  content: String,
  accentColor: Color,
  containerBg: Color,
  borderColor: Color
) {
  val colors = VeilThemeTokens.colors
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(containerBg)
      .border(1.dp, borderColor, RoundedCornerShape(14.dp))
      .padding(12.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp)
  ) {
    Text(
      text = label,
      style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold),
      color = accentColor
    )
    if (title.isNotBlank()) {
      Text(
        text = title,
        style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
    }
    Text(
      text = content.ifBlank { "(Empty note body)" },
      style = VeilTextStyles.cardBody.copy(fontSize = 13.sp, lineHeight = 18.sp),
      color = if (content.isBlank()) colors.muted else colors.text
    )
  }
}
