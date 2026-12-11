package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * WhatsApp-style full-screen pre-insert image preview dialog:
 * - Top bar: Close + crisp HD toggle ('Standard' vs 'HD').
 * - Bottom bar: thumbnail selector (if multiple) + 'Insert' button.
 */
@Composable
fun ImageHdPreviewDialog(
  uris: List<Uri>,
  initialHd: Boolean,
  isInserting: Boolean = false,
  onConfirmInsert: (isHd: Boolean) -> Unit,
  onDismiss: () -> Unit
) {
  if (uris.isEmpty()) return
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  var isHd by remember(uris) { mutableStateOf(initialHd) }
  var activeIdx by remember(uris) { mutableIntStateOf(0) }
  val activeUri = uris.getOrElse(activeIdx) { uris.first() }
  Dialog(
    onDismissRequest = { if (!isInserting) onDismiss() },
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    BackHandler(enabled = !isInserting) { onDismiss() }
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(Color(0xFF0A0B12))
        .testTag("image_hd_preview_dialog")
    ) {
      // Top bar: Close + HD toggle
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(start = 12.dp, end = 16.dp, top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        IconButton(
          onClick = { if (!isInserting) onDismiss() },
          modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color(0x881A1C28))
            .semantics { contentDescription = "Cancel image insert" }
            .testTag("image_preview_close_button")
        ) {
          VeilIcons.Close(tint = Color.White, size = 20.dp)
        }

        val hdShape = RoundedCornerShape(16.dp)
        Row(
          modifier = Modifier
            .clip(hdShape)
            .background(if (isHd) colors.accent else Color(0xAA1C1F2E))
            .border(
              width = 1.dp,
              color = if (isHd) colors.accent else Color.White.copy(alpha = 0.25f),
              shape = hdShape
            )
            .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Switch) {
              if (!isInserting) isHd = !isHd
            }
            .padding(horizontal = 13.dp, vertical = 7.dp)
            .testTag("image_preview_hd_toggle"),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
          Text(
            text = "HD",
            style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold),
            color = if (isHd) colors.onAccent else Color.White
          )
          Text(
            text = if (isHd) "High" else "Standard",
            style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
            color = if (isHd) colors.onAccent.copy(alpha = 0.9f) else Color.White.copy(alpha = 0.78f)
          )
        }
      }

      // Centered ContentScale.Fit preview area (never overlaps top or bottom controls)
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
      ) {
        AsyncImage(
          model = ImageRequest.Builder(context)
            .data(activeUri)
            .crossfade(true)
            .build(),
          contentDescription = "Selected image preview",
          contentScale = ContentScale.Fit,
          modifier = Modifier.fillMaxSize()
        )
      }

      // Bottom bar: optional thumbnails + Insert button with generous navigationBarsPadding
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .background(Color(0xE60D0E17))
          .navigationBarsPadding()
          .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        if (uris.size > 1) {
          LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
          ) {
            itemsIndexed(uris) { idx, uri ->
              val selected = idx == activeIdx
              Box(
                modifier = Modifier
                  .size(if (selected) 52.dp else 44.dp)
                  .clip(RoundedCornerShape(10.dp))
                  .border(
                    width = if (selected) 2.dp else 1.dp,
                    color = if (selected) colors.accent else Color.White.copy(alpha = 0.25f),
                    shape = RoundedCornerShape(10.dp)
                  )
                  .clickable { activeIdx = idx }
              ) {
                AsyncImage(
                  model = uri,
                  contentDescription = "Thumbnail ${idx + 1}",
                  contentScale = ContentScale.Crop,
                  modifier = Modifier.fillMaxSize()
                )
              }
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween
        ) {
          Text(
            text = if (uris.size == 1) "1 photo" else "${uris.size} photos",
            style = VeilTextStyles.meta.copy(fontSize = 13.sp, fontWeight = FontWeight.Medium),
            color = Color.White.copy(alpha = 0.85f)
          )
          Button(
            enabled = !isInserting,
            onClick = { onConfirmInsert(isHd) },
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = colors.accent,
              contentColor = colors.onAccent
            ),
            modifier = Modifier
              .height(48.dp)
              .testTag("image_preview_insert_button")
          ) {
            if (isInserting) {
              CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                color = colors.onAccent,
                strokeWidth = 2.dp
              )
            } else {
              Text(
                text = "Insert",
                style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
              )
            }
          }
        }
      }
    }
  }
}

data class MediaMenuActionItem(
  val label: String,
  val isDestructive: Boolean = false,
  val testTag: String,
  val icon: @Composable (Color) -> Unit,
  val onClick: () -> Unit
)

/**
 * Clean ModalBottomSheet for image and drawing '⋮' menus with crisp 1-2 word labels.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteMediaMenuSheet(
  title: String,
  actions: List<MediaMenuActionItem>,
  containerColor: Color = VeilThemeTokens.colors.surface,
  contentColor: Color = VeilThemeTokens.colors.text,
  itemBgColor: Color = VeilThemeTokens.colors.bg,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = containerColor,
    contentColor = contentColor,
    shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(start = 18.dp, end = 18.dp, bottom = 22.dp)
        .testTag("note_media_menu_sheet"),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      Text(
        text = title,
        style = VeilTextStyles.cardTitle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
        color = contentColor,
        modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
      )
      actions.forEach { item ->
        val tint = if (item.isDestructive) colors.doodlePink else contentColor
        val bg = if (item.isDestructive) colors.doodlePink.copy(alpha = 0.12f) else itemBgColor
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .tactilePress(scaleDown = 0.97f, hapticOnClick = true, role = Role.Button) {
              onDismiss()
              item.onClick()
            }
            .padding(horizontal = 14.dp)
            .testTag(item.testTag),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          item.icon(tint)
          Text(
            text = item.label,
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.Medium),
            color = tint
          )
        }
      }
      Spacer(modifier = Modifier.height(2.dp))
    }
  }
}
