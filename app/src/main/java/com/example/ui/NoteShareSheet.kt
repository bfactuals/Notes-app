package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteImageHelper
import com.example.share.QrEncodeResult
import com.example.share.VeilShareManager
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteShareSheet(
  note: NoteEntity,
  appDownloadUrl: String = "",
  imageCardShareEnabled: Boolean = true,
  qrScannerEnabled: Boolean = true,
  onOpenShareCard: ((NoteEntity) -> Unit)? = null,
  onDismiss: () -> Unit,
  onMessage: (String) -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val cardBorder = if (colors.isDark) colors.hiddenBorder.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)

  val isShortPlain = remember(note) { VeilShareManager.isShortPlainNote(note) }
  var shareAsViewOnce by remember(note.id) { mutableStateOf(false) }
  var showQrSection by remember { mutableStateOf(false) }
  var useFullVeilQr by remember(note.id) { mutableStateOf(true) }

  val qrResult = remember(note, showQrSection, useFullVeilQr, appDownloadUrl) {
    if (showQrSection) {
      VeilShareManager.encodeNoteForQr(
        note = note,
        preferFullVeilFormat = useFullVeilQr,
        downloadUrl = appDownloadUrl
      )
    } else null
  }
  val qrBitmap = remember(qrResult) {
    if (qrResult is QrEncodeResult.Ready) {
      VeilShareManager.generateQrBitmap(qrResult.payload, sizePx = 640)
    } else null
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colors.surface,
    contentColor = colors.text,
    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(start = 20.dp, end = 20.dp, bottom = 22.dp)
        .testTag("note_share_sheet"),
      verticalArrangement = Arrangement.spacedBy(11.dp)
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Share Note",
            style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold),
            color = colors.text
          )
          if (note.title.isNotBlank()) {
            Text(
              text = note.title,
              style = VeilTextStyles.meta.copy(fontSize = 12.5.sp),
              color = colors.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }
        }
      }

      // 1. Share Text
      ShareSheetOptionRow(
        title = "Share Text",
        subtitle = "Send formatted text to any app",
        cardBorder = cardBorder,
        testTag = "share_option_text",
        icon = { tint -> VeilIcons.ShareOutline(tint = tint, size = 20.dp) },
        onClick = {
          val extras = NoteExtrasCodec.decode(note.checklistJson)
          val text = NoteImageHelper.formatNotePlainText(note.title, note.content, extras.checklist)
            .ifBlank { note.cleanUrl }
          NoteImageHelper.shareNote(context, title = note.title, bodyText = text, imagePaths = extras.images)
          onDismiss()
        }
      )

      // 2. Share .veil with compact mini View Once pill toggle (works on both unlocked & locked notes)
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(colors.bg)
          .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
          .clickable(role = Role.Button) {
            VeilShareManager.exportNoteAsVeilFileAndShare(context, note, viewOnce = shareAsViewOnce)
              .onFailure { onMessage(it.message ?: "Could not export .veil file") }
            onDismiss()
          }
          .padding(horizontal = 14.dp, vertical = 12.dp)
          .testTag("share_option_veil_file"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        Box(
          modifier = Modifier
            .size(38.dp)
            .clip(RoundedCornerShape(11.dp))
            .background(colors.accentContainer),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.BackupOutline(tint = colors.onAccentContainer, size = 20.dp)
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Share .veil",
            style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
            color = colors.text
          )
          Text(
            text = if (shareAsViewOnce) "Self-destructs after 1 view" else "Full note, drawings & images",
            style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
            color = if (shareAsViewOnce) colors.accent else colors.muted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }
        Box(
          modifier = Modifier
            .height(32.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (shareAsViewOnce) colors.accent else colors.surface)
            .border(
              width = 1.dp,
              color = if (shareAsViewOnce) colors.accent else cardBorder,
              shape = RoundedCornerShape(16.dp)
            )
            .clickable(role = Role.Button) { shareAsViewOnce = !shareAsViewOnce }
            .padding(horizontal = 10.dp)
            .testTag("share_veil_mode_view_once"),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = "View Once",
            style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
            color = if (shareAsViewOnce) colors.onAccent else colors.muted,
            maxLines = 1
          )
        }
      }

      // 3. Share Card (Epos-style live preview or fallback PNG card)
      if (imageCardShareEnabled) {
        ShareSheetOptionRow(
          title = "Share Card",
          subtitle = "Export styled image card",
          cardBorder = cardBorder,
          testTag = "share_option_card",
          icon = { tint -> VeilIcons.ImageOutline(tint = tint, size = 20.dp) },
          onClick = {
            if (onOpenShareCard != null) {
              onDismiss()
              onOpenShareCard(note)
            } else {
              val extras = NoteExtrasCodec.decode(note.checklistJson)
              val cardBg = colors.noteCardColor(note.color)
              val cardText = colors.noteOnSurfaceColor(note.color)
              val cardMuted = colors.noteMutedOnSurfaceColor(note.color)
              scope.launch {
                val ok = NoteImageHelper.shareNoteCardImage(
                  context = context,
                  title = note.title,
                  bodyText = note.content,
                  checklist = extras.checklist,
                  bgColorArgb = cardBg.toArgb(),
                  textColorArgb = cardText.toArgb(),
                  mutedColorArgb = cardMuted.toArgb(),
                  accentColorArgb = colors.accent.toArgb()
                )
                if (!ok) onMessage("Could not render share card.")
                onDismiss()
              }
            }
          }
        )
      }

      // 4. QR Code (optional, Gist-gated)
      if (qrScannerEnabled) {
        ShareSheetOptionRow(
          title = "QR Code",
          subtitle = if (isShortPlain) {
            "Camera-friendly plain QR code"
          } else {
            "Full Veil QR or camera teaser"
          },
          cardBorder = cardBorder,
          testTag = "share_option_qr",
          icon = { tint -> VeilIcons.QrCodeOutline(tint = tint, size = 20.dp) },
          onClick = { showQrSection = !showQrSection }
        )

        AnimatedVisibility(visible = showQrSection) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(18.dp))
              .background(colors.bg)
              .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
              .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            if (!isShortPlain) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(RoundedCornerShape(12.dp))
                  .background(colors.surface)
                  .border(1.dp, cardBorder, RoundedCornerShape(12.dp))
                  .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
              ) {
                listOf(
                  true to "Full Veil QR",
                  false to "Camera Teaser"
                ).forEach { (isFull, label) ->
                  val selected = useFullVeilQr == isFull
                  Box(
                    modifier = Modifier
                      .weight(1f)
                      .height(34.dp)
                      .clip(RoundedCornerShape(9.dp))
                      .background(if (selected) colors.accent else Color.Transparent)
                      .clickable(role = Role.Button) { useFullVeilQr = isFull }
                      .testTag(if (isFull) "share_qr_mode_full" else "share_qr_mode_teaser"),
                    contentAlignment = Alignment.Center
                  ) {
                    Text(
                      text = label,
                      style = VeilTextStyles.labelChip.copy(
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                      ),
                      color = if (selected) colors.onAccent else colors.muted,
                      maxLines = 1
                    )
                  }
                }
              }
            }

            when (qrResult) {
              is QrEncodeResult.Ready -> {
                if (qrBitmap != null) {
                  Box(
                    modifier = Modifier
                      .size(216.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .background(Color.White)
                      .padding(10.dp)
                      .testTag("note_share_qr_image"),
                    contentAlignment = Alignment.Center
                  ) {
                    Image(
                      bitmap = qrBitmap.asImageBitmap(),
                      contentDescription = "Veil note QR code",
                      contentScale = ContentScale.Fit,
                      modifier = Modifier.size(196.dp)
                    )
                  }
                  Text(
                    text = when {
                      qrResult.isPlainCameraText ->
                        "Readable by phone cameras & Veil."
                      qrResult.isTeaserMode ->
                        "Camera scans preview a safe teaser."
                      else ->
                        "Offline Veil QR payload."
                    },
                    style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
                    color = colors.muted,
                    textAlign = TextAlign.Center
                  )
                } else {
                  Text(
                    text = "Could not render QR code. Use Share .veil instead.",
                    style = VeilTextStyles.cardBody.copy(fontSize = 13.sp),
                    color = colors.muted,
                    textAlign = TextAlign.Center
                  )
                }
              }
              is QrEncodeResult.TooLarge -> {
                Text(
                  text = "Exceeds QR capacity (${qrResult.rawCharCount} chars).",
                  style = VeilTextStyles.cardTitle.copy(fontSize = 13.5.sp),
                  color = colors.text,
                  textAlign = TextAlign.Center
                )
                Box(
                  modifier = Modifier
                    .height(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.accent)
                    .tactilePress(scaleDown = 0.94f, hapticOnClick = true, role = Role.Button) {
                      VeilShareManager.exportNoteAsVeilFileAndShare(context, note)
                        .onFailure { onMessage(it.message ?: "Could not export .veil file") }
                      onDismiss()
                    }
                    .padding(horizontal = 16.dp)
                    .testTag("share_qr_fallback_veil"),
                  contentAlignment = Alignment.Center
                ) {
                  Text(
                    text = "Share .veil",
                    style = VeilTextStyles.labelChip.copy(fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold),
                    color = colors.onAccent
                  )
                }
              }
              null -> {}
            }
          }
        }
      }

      Spacer(modifier = Modifier.height(4.dp))
    }
  }
}

@Composable
private fun ShareSheetOptionRow(
  title: String,
  subtitle: String,
  cardBorder: Color,
  testTag: String,
  icon: @Composable (Color) -> Unit,
  onClick: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val shape = RoundedCornerShape(16.dp)
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .background(colors.bg)
      .border(1.dp, cardBorder, shape)
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 12.dp)
      .testTag(testTag),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp)
  ) {
    Box(
      modifier = Modifier
        .size(38.dp)
        .clip(RoundedCornerShape(11.dp))
        .background(colors.accentContainer),
      contentAlignment = Alignment.Center
    ) {
      icon(colors.onAccentContainer)
    }
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        style = VeilTextStyles.cardTitle.copy(fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold),
        color = colors.text
      )
      Text(
        text = subtitle,
        style = VeilTextStyles.meta.copy(fontSize = 11.5.sp),
        color = colors.muted
      )
    }
    VeilIcons.ChevronRight(tint = colors.muted, size = 18.dp)
  }
}
