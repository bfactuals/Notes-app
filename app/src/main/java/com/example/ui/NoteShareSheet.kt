package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteImageHelper
import com.example.share.NotePdfShareHelper
import com.example.share.QrEncodeResult
import com.example.share.VeilShareManager
import com.example.ui.components.VeilIcons
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.toArgb
import kotlinx.coroutines.launch
import kotlin.math.abs

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoteShareSheet(
  note: NoteEntity,
  appDownloadUrl: String = "",
  imageCardShareEnabled: Boolean = true,
  qrScannerEnabled: Boolean = true,
  allowSign: Boolean = false,
  savedSignatureStrokes: List<com.example.data.DoodleStrokeData> = emptyList(),
  onSavePersonalSignature: (List<com.example.data.DoodleStrokeData>) -> Unit = {},
  onSignNoteBeforeShare: ((List<com.example.data.DoodleStrokeData>) -> NoteEntity)? = null,
  onOpenShareCard: ((NoteEntity) -> Unit)? = null,
  onDismiss: () -> Unit,
  onMessage: (String) -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val cardBorder = if (colors.isDark) colors.hiddenBorder.copy(alpha = 0.28f) else Color.Black.copy(alpha = 0.08f)

  @Suppress("UNUSED_PARAMETER") val unusedAllowSign = allowSign
  @Suppress("UNUSED_PARAMETER") val unusedSavedSig = savedSignatureStrokes
  @Suppress("UNUSED_PARAMETER") val unusedSaveSig = onSavePersonalSignature
  @Suppress("UNUSED_PARAMETER") val unusedSignNote = onSignNoteBeforeShare
  val currentNote = note
  var isExportingPdf by remember(currentNote.id) { mutableStateOf(false) }
  val isShortPlain = remember(currentNote) { VeilShareManager.isShortPlainNote(currentNote) }
  var shareAsViewOnce by remember(currentNote.id) { mutableStateOf(false) }
  var shareNoScreenshot by remember(currentNote.id) { mutableStateOf(false) }
  var shareWithPasswordLock by remember(currentNote.id) { mutableStateOf(false) }
  var veilPassword by remember(currentNote.id) { mutableStateOf("") }
  var veilPasswordHint by remember(currentNote.id) { mutableStateOf("") }
  var showQrSection by remember { mutableStateOf(false) }
  var useFullVeilQr by remember(currentNote.id) { mutableStateOf(true) }
  val effectiveNoScreenshot = shareNoScreenshot || shareAsViewOnce

  val qrResult = remember(currentNote, showQrSection, useFullVeilQr, appDownloadUrl) {
    if (showQrSection) {
      VeilShareManager.encodeNoteForQr(
        note = currentNote,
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

      // 0. Share as PDF (A4 multi-page PdfDocument export)
      ShareSheetOptionRow(
        title = "Share as PDF",
        subtitle = if (isExportingPdf) "Preparing A4 PDF…" else "Export note as PDF",
        cardBorder = cardBorder,
        testTag = "share_option_pdf",
        icon = { tint -> VeilIcons.NoteDoc(tint = tint, size = 20.dp) },
        onClick = {
          if (isExportingPdf) return@ShareSheetOptionRow
          isExportingPdf = true
          scope.launch {
            val ok = NotePdfShareHelper.exportAndSharePdf(
              context = context,
              note = currentNote,
              accentColorArgb = colors.accent.toArgb()
            )
            isExportingPdf = false
            if (!ok) {
              onMessage("Could not export PDF.")
            } else {
              onDismiss()
            }
          }
        }
      )

      // 1. Share Text
      ShareSheetOptionRow(
        title = "Share Text",
        subtitle = "Send formatted text to any app",
        cardBorder = cardBorder,
        testTag = "share_option_text",
        icon = { tint -> VeilIcons.ShareOutline(tint = tint, size = 20.dp) },
        onClick = {
          val extras = NoteExtrasCodec.decode(currentNote.checklistJson)
          val text = NoteImageHelper.formatNotePlainText(
            currentNote.title,
            extras.allPlainText(currentNote.content),
            extras.checklist
          ).ifBlank { currentNote.cleanUrl }
          NoteImageHelper.shareNote(
            context,
            title = currentNote.title,
            bodyText = text,
            imagePaths = extras.allImages()
          )
          onDismiss()
        }
      )

      // 2. Share .veil with a single right-hand horizontally swipeable protection pill
      var activeVeilPillIndex by remember(currentNote.id) { mutableIntStateOf(0) }
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .clip(RoundedCornerShape(16.dp))
          .background(colors.bg)
          .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button) {
              if (shareWithPasswordLock && veilPassword.isBlank()) {
                onMessage("Enter a password for your locked .veil file")
                return@clickable
              }
              VeilShareManager.exportNoteAsVeilFileAndShare(
                context = context,
                note = currentNote,
                viewOnce = shareAsViewOnce,
                preventScreenshot = effectiveNoScreenshot,
                password = if (shareWithPasswordLock) veilPassword else "",
                passwordHint = if (shareWithPasswordLock) veilPasswordHint else ""
              ).onFailure { onMessage(it.message ?: "Could not export .veil file") }
              onDismiss()
            }
            .padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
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
            val modeTags = buildList {
              if (shareWithPasswordLock) add("Locked")
              if (shareAsViewOnce) add("View once")
              if (effectiveNoScreenshot) add("No screenshot")
            }
            Text(
              text = if (modeTags.isNotEmpty()) {
                modeTags.joinToString(" · ")
              } else {
                "Full note, drawings & images"
              },
              style = VeilTextStyles.meta.copy(fontSize = 11.2.sp),
              color = if (modeTags.isNotEmpty()) colors.accent else colors.muted,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis
            )
          }

          ShareVeilSwipeableModePill(
            activeIndex = activeVeilPillIndex,
            isLocked = shareWithPasswordLock,
            isViewOnce = shareAsViewOnce,
            isNoScreenshot = effectiveNoScreenshot,
            cardBorder = cardBorder,
            onSwitchIndex = { nextIdx -> activeVeilPillIndex = nextIdx },
            onToggleIndex = { idx ->
              when (idx) {
                0 -> shareWithPasswordLock = !shareWithPasswordLock
                1 -> {
                  val next = !shareAsViewOnce
                  shareAsViewOnce = next
                  if (next) shareNoScreenshot = true
                }
                else -> {
                  if (shareAsViewOnce) {
                    onMessage("View Once keeps No Screenshot enabled")
                  } else {
                    shareNoScreenshot = !shareNoScreenshot
                  }
                }
              }
            }
          )
        }

        AnimatedVisibility(visible = shareWithPasswordLock) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            OutlinedTextField(
              value = veilPassword,
              onValueChange = { if (it.length <= 64) veilPassword = it },
              singleLine = true,
              visualTransformation = PasswordVisualTransformation(),
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
              placeholder = { Text("Password for this .veil") },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("share_veil_password_input")
            )
            OutlinedTextField(
              value = veilPasswordHint,
              onValueChange = { if (it.length <= 80) veilPasswordHint = it },
              singleLine = true,
              placeholder = { Text("Hint (optional)") },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("share_veil_hint_input")
            )
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (veilPassword.isNotBlank()) colors.accent else colors.surface)
                .border(1.dp, if (veilPassword.isNotBlank()) colors.accent else cardBorder, RoundedCornerShape(12.dp))
                .tactilePress(scaleDown = 0.96f, hapticOnClick = true, role = Role.Button) {
                  if (veilPassword.isBlank()) {
                    onMessage("Enter a password first")
                    return@tactilePress
                  }
                  VeilShareManager.exportNoteAsVeilFileAndShare(
                    context = context,
                    note = currentNote,
                    viewOnce = shareAsViewOnce,
                    preventScreenshot = effectiveNoScreenshot,
                    password = veilPassword,
                    passwordHint = veilPasswordHint
                  ).onFailure { onMessage(it.message ?: "Could not export .veil file") }
                  onDismiss()
                }
                .testTag("share_veil_send_locked_btn"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = "Send Locked .veil",
                style = VeilTextStyles.labelChip.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
                color = if (veilPassword.isNotBlank()) colors.onAccent else colors.muted
              )
            }
          }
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
              onOpenShareCard(currentNote)
            } else {
              val extras = NoteExtrasCodec.decode(currentNote.checklistJson)
              val cardBg = colors.noteCardColor(currentNote.color)
              val cardText = colors.noteOnSurfaceColor(currentNote.color)
              val cardMuted = colors.noteMutedOnSurfaceColor(currentNote.color)
              scope.launch {
                val ok = NoteImageHelper.shareNoteCardImage(
                  context = context,
                  title = currentNote.title,
                  bodyText = currentNote.content,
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
                      VeilShareManager.exportNoteAsVeilFileAndShare(context, currentNote)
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

@Composable
private fun ShareVeilSwipeableModePill(
  activeIndex: Int,
  isLocked: Boolean,
  isViewOnce: Boolean,
  isNoScreenshot: Boolean,
  cardBorder: Color,
  onSwitchIndex: (Int) -> Unit,
  onToggleIndex: (Int) -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  val swipeThresholdPx = with(density) { 18.dp.toPx() }
  var slideDirection by remember { mutableIntStateOf(1) }

  val modeStates = listOf(isLocked, isViewOnce, isNoScreenshot)
  val modeLabels = listOf("Lock", "View Once", "No Screenshot")
  val modeTags = listOf(
    "share_veil_mode_lock",
    "share_veil_mode_view_once",
    "share_veil_mode_no_screenshot"
  )
  val currentIdx = activeIndex.coerceIn(0, 2)
  val pillShape = RoundedCornerShape(15.dp)

  Column(
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(4.dp),
    modifier = Modifier
      .pointerInput(currentIdx, isLocked, isViewOnce, isNoScreenshot) {
        val touchSlop = viewConfiguration.touchSlop
        awaitEachGesture {
          val down = awaitFirstDown(requireUnconsumed = false)
          val downId = down.id
          var totalDx = 0f
          var totalDy = 0f
          var switched = false
          var dragged = false

          while (true) {
            val event = awaitPointerEvent(PointerEventPass.Main)
            val change = event.changes.firstOrNull { it.id == downId } ?: break
            if (!change.pressed || change.changedToUpIgnoreConsumed()) {
              change.consume()
              break
            }
            val dx = change.position.x - change.previousPosition.x
            val dy = change.position.y - change.previousPosition.y
            totalDx += dx
            totalDy += dy
            if (!switched && abs(totalDx) > touchSlop && abs(totalDx) > abs(totalDy)) {
              dragged = true
              change.consume()
              if (abs(totalDx) >= swipeThresholdPx) {
                switched = true
                if (totalDx < 0f) {
                  slideDirection = 1
                  onSwitchIndex((currentIdx + 1) % 3)
                } else {
                  slideDirection = -1
                  onSwitchIndex((currentIdx + 2) % 3)
                }
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
            } else if (dragged) {
              change.consume()
            }
          }

          if (!dragged && !switched && abs(totalDx) <= touchSlop && abs(totalDy) <= touchSlop) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onToggleIndex(currentIdx)
          }
        }
      }
      .semantics(mergeDescendants = true) {
        role = Role.Button
        contentDescription = "${modeLabels[currentIdx]} toggle, swipe to switch protection option"
      }
      .testTag("share_veil_swipe_pill")
  ) {
    AnimatedContent(
      targetState = currentIdx,
      transitionSpec = {
        val dir = slideDirection
        (slideInHorizontally { w -> if (dir > 0) w else -w } + fadeIn())
          .togetherWith(slideOutHorizontally { w -> if (dir > 0) -w else w } + fadeOut())
      },
      label = "share_veil_pill_slide"
    ) { idx ->
      val selected = modeStates[idx]
      Box(
        modifier = Modifier
          .height(30.dp)
          .clip(pillShape)
          .background(if (selected) colors.accent else colors.surface)
          .border(
            width = 1.dp,
            color = if (selected) colors.accent else cardBorder,
            shape = pillShape
          )
          .padding(horizontal = 10.dp)
          .testTag(modeTags[idx]),
        contentAlignment = Alignment.Center
      ) {
        Text(
          text = modeLabels[idx],
          style = VeilTextStyles.labelChip.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold),
          color = if (selected) colors.onAccent else colors.muted,
          maxLines = 1
        )
      }
    }

    Row(
      horizontalArrangement = Arrangement.spacedBy(4.dp),
      verticalAlignment = Alignment.CenterVertically
    ) {
      for (i in 0 until 3) {
        val isOn = modeStates[i]
        val isCurrent = i == currentIdx
        val dotColor = when {
          isOn -> colors.accent
          isCurrent -> colors.text.copy(alpha = 0.55f)
          else -> colors.muted.copy(alpha = 0.30f)
        }
        Box(
          modifier = Modifier
            .width(if (isCurrent) 10.dp else 4.dp)
            .height(4.dp)
            .clip(CircleShape)
            .background(dotColor)
        )
      }
    }
  }
}
