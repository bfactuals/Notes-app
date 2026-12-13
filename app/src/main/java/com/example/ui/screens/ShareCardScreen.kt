package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.ui.components.NoteBackgroundPatternOverlay
import com.example.ui.components.ShareCardAlign
import com.example.ui.components.ShareCardFrameStyle
import com.example.ui.components.ShareCardRenderSpec
import com.example.ui.components.ShareCardRenderer
import com.example.ui.components.ShareCardTheme
import com.example.ui.components.VeilIcons
import com.example.ui.components.buildShareCardAnnotatedString
import com.example.ui.components.drawShareCardFrame
import com.example.ui.components.extractRichExcerpt
import com.example.ui.components.tactilePress
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.launch

/**
 * Epos-style direct 4:5 Instagram Quote Share Card screen.
 * Preserves Bold, Italic, Underline, and Highlight spans, auto-fits any word count
 * cleanly inside the fixed 4:5 frame, and exports crisp 1080x1350 PNGs.
 */
@Composable
fun ShareCardScreen(
  note: NoteEntity,
  selectedPassage: String? = null,
  savedIgHandle: String,
  remoteInstagramUrl: String,
  onSaveIgHandle: (String) -> Unit,
  onDismiss: () -> Unit,
  onMessage: (String) -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
  val haptic = LocalHapticFeedback.current
  val scope = rememberCoroutineScope()

  val extras = remember(note.checklistJson) { NoteExtrasCodec.decode(note.checklistJson) }
  val checklistLines = remember(extras.checklist) {
    extras.checklist.filter { it.text.isNotBlank() }.map { (if (it.checked) "☑ " else "☐ ") + it.text.trim() }
  }
  val excerpt = remember(note.content, extras.richSpans, checklistLines, selectedPassage) {
    extractRichExcerpt(
      bodyText = note.content,
      richSpans = extras.richSpans,
      checklistLines = checklistLines,
      selectedPassage = selectedPassage,
      maxWords = 140
    )
  }
  val cardTitle = remember(note.title, selectedPassage) {
    if (!selectedPassage.isNullOrBlank()) "" else note.title.trim()
  }

  val originalBg = colors.noteCardColor(note.color)
  val originalInk = colors.noteOnSurfaceColor(note.color)
  val originalMuted = colors.noteMutedOnSurfaceColor(note.color)

  var selectedTheme by remember { mutableStateOf(ShareCardTheme.ORIGINAL) }
  var selectedFrame by remember { mutableStateOf(ShareCardFrameStyle.CLASSIC_INSET) }
  var selectedAlign by remember { mutableStateOf(ShareCardAlign.LEFT) }
  var showQuoteMarks by remember { mutableStateOf(true) }
  var showVeilBranding by remember { mutableStateOf(true) }
  var hasEditedHandle by remember { mutableStateOf(false) }
  var igHandleInput by remember {
    mutableStateOf(ShareCardRenderer.resolveDefaultInstagramHandle(savedIgHandle, remoteInstagramUrl))
  }
  LaunchedEffect(savedIgHandle) {
    if (!hasEditedHandle && savedIgHandle.isNotBlank()) {
      igHandleInput = ShareCardRenderer.formatHandleInput(savedIgHandle)
    }
  }
  var isRendering by remember { mutableStateOf(false) }

  val activeCardBg = if (selectedTheme == ShareCardTheme.ORIGINAL) originalBg else selectedTheme.bg
  val activeCardInk = if (selectedTheme == ShareCardTheme.ORIGINAL) originalInk else selectedTheme.ink
  val activeCardMuted = if (selectedTheme == ShareCardTheme.ORIGINAL) originalMuted else selectedTheme.muted
  val activeCardAccent = if (selectedTheme == ShareCardTheme.ORIGINAL) colors.accent else selectedTheme.accent
  val highlightBg = remember(activeCardBg) {
    val isDarkCard = (0.299f * activeCardBg.red + 0.587f * activeCardBg.green + 0.114f * activeCardBg.blue) < 0.45f
    if (isDarkCard) Color(0x70FACC15) else Color(0x88FDE047)
  }
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

  val initialFontSp = remember(excerpt.text) {
    when {
      excerpt.text.length <= 80 -> 19.5f
      excerpt.text.length <= 180 -> 16.5f
      excerpt.text.length <= 320 -> 14.2f
      excerpt.text.length <= 480 -> 12.2f
      else -> 10.8f
    }
  }
  var fittedFontSp by remember(excerpt.text, selectedAlign, showQuoteMarks, cardTitle) {
    mutableFloatStateOf(initialFontSp)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .background(colors.bg)
        .statusBarsPadding()
        .navigationBarsPadding()
        .imePadding()
        .testTag("share_card_screen")
    ) {
      // Top Bar
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        IconButton(
          onClick = onDismiss,
          modifier = Modifier
            .size(48.dp)
            .semantics { contentDescription = "Close Share Card" }
            .testTag("share_card_back_button")
        ) {
          VeilIcons.ArrowBack(tint = colors.text, size = 24.dp)
        }
        Text(
          text = "Share Card",
          style = VeilTextStyles.cardTitle.copy(fontSize = 19.sp, fontWeight = FontWeight.SemiBold),
          color = colors.text,
          modifier = Modifier.weight(1f)
        )
        Box(
          modifier = Modifier
            .height(42.dp)
            .clip(RoundedCornerShape(21.dp))
            .background(colors.accent)
            .tactilePress(scaleDown = 0.94f, enabled = !isRendering, hapticOnClick = true) {
              isRendering = true
              val formattedHandle = ShareCardRenderer.formatHandleInput(igHandleInput)
              onSaveIgHandle(formattedHandle)
              scope.launch {
                val ok = ShareCardRenderer.renderAndShareCard(
                  context = context,
                  spec = ShareCardRenderSpec(
                    title = cardTitle,
                    excerptText = excerpt.text,
                    richSpans = excerpt.spans,
                    theme = selectedTheme,
                    frameStyle = selectedFrame,
                    align = selectedAlign,
                    showQuoteMarks = showQuoteMarks,
                    showVeilBranding = showVeilBranding,
                    igHandle = formattedHandle,
                    originalBgArgb = originalBg.toArgb(),
                    originalInkArgb = originalInk.toArgb(),
                    originalMutedArgb = originalMuted.toArgb(),
                    originalAccentArgb = colors.accent.toArgb(),
                    backgroundPattern = extras.backgroundPattern
                  )
                )
                isRendering = false
                if (!ok) onMessage("Could not share card.")
              }
            }
            .padding(horizontal = 20.dp)
            .testTag("share_card_share_button"),
          contentAlignment = Alignment.Center
        ) {
          if (isRendering) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = colors.onAccent, strokeWidth = 2.dp)
          } else {
            Text(
              text = "Share",
              style = VeilTextStyles.labelChip.copy(fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
              color = colors.onAccent
            )
          }
        }
      }

      Column(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
      ) {
        // Direct Fixed 4:5 Instagram Portrait Epos Card Preview
        val cardShape = RoundedCornerShape(18.dp)
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 360.dp)
            .aspectRatio(0.8f) // Fixed 4:5 portrait ratio
            .shadow(10.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
            .clip(cardShape)
            .background(activeCardBg)
            .drawShareCardFrame(selectedFrame, activeCardInk, activeCardAccent)
            .testTag("share_card_live_preview")
        ) {
          if (selectedTheme == ShareCardTheme.ORIGINAL &&
            extras.backgroundPattern.isNotBlank() &&
            extras.backgroundPattern != "none"
          ) {
            NoteBackgroundPatternOverlay(
              pattern = extras.backgroundPattern,
              tint = activeCardInk,
              alphaScale = 1.1f,
              modifier = Modifier.matchParentSize()
            )
          }

          val textAlign = if (selectedAlign == ShareCardAlign.CENTER) TextAlign.Center else TextAlign.Start
          val colAlign = if (selectedAlign == ShareCardAlign.CENTER) Alignment.CenterHorizontally else Alignment.Start
          val isDarkCardSurface = activeCardBg.luminance() < 0.45f
          val richAnnotated = remember(excerpt.text, excerpt.spans, showQuoteMarks, highlightBg, activeCardMuted, isDarkCardSurface) {
            buildShareCardAnnotatedString(excerpt.text, excerpt.spans, showQuoteMarks, highlightBg, activeCardMuted, isDarkCardSurface)
          }
          val displayHandle = ShareCardRenderer.formatHandleInput(igHandleInput)

          Column(
            modifier = Modifier
              .fillMaxSize()
              .padding(horizontal = 30.dp, vertical = 30.dp),
            horizontalAlignment = colAlign,
            verticalArrangement = Arrangement.SpaceBetween
          ) {
            Column(
              modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
              horizontalAlignment = colAlign,
              verticalArrangement = Arrangement.Center
            ) {
              if (showQuoteMarks) {
                Text(
                  text = "“",
                  fontFamily = FontFamily.Serif,
                  fontSize = 40.sp,
                  lineHeight = 32.sp,
                  fontWeight = FontWeight.Bold,
                  color = activeCardAccent.copy(alpha = 0.58f)
                )
              }
              if (cardTitle.isNotEmpty()) {
                Text(
                  text = cardTitle,
                  fontFamily = FontFamily.Serif,
                  fontSize = (fittedFontSp + 2.5f).coerceIn(14f, 20f).sp,
                  lineHeight = ((fittedFontSp + 2.5f).coerceIn(14f, 20f) * 1.28f).sp,
                  fontWeight = FontWeight.Bold,
                  color = activeCardInk,
                  textAlign = textAlign,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                )
              }
              Text(
                text = richAnnotated,
                fontFamily = FontFamily.Serif,
                fontSize = fittedFontSp.sp,
                lineHeight = (fittedFontSp * 1.42f).sp,
                color = activeCardInk,
                textAlign = textAlign,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { result ->
                  if (result.hasVisualOverflow && fittedFontSp > 9.5f) {
                    fittedFontSp = (fittedFontSp - 1f).coerceAtLeast(9.5f)
                  }
                },
                modifier = Modifier.fillMaxWidth()
              )
            }

            if (showVeilBranding || displayHandle.isNotEmpty()) {
              Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(color = activeCardInk.copy(alpha = 0.12f))
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween
                ) {
                  if (showVeilBranding) {
                    Row(
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                      Box(
                        modifier = Modifier
                          .size(6.dp)
                          .clip(CircleShape)
                          .background(activeCardAccent)
                      )
                      Text(
                        text = "Veil Notes",
                        style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Bold),
                        color = activeCardInk
                      )
                    }
                  } else {
                    Spacer(modifier = Modifier.width(1.dp))
                  }
                  if (displayHandle.isNotEmpty()) {
                    Text(
                      text = displayHandle,
                      style = VeilTextStyles.meta.copy(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                      color = activeCardMuted
                    )
                  }
                }
              }
            }
          }
        }

        // Theme Row
        ShareCardOptionRow(label = "THEME", mutedColor = colors.muted) {
          items(ShareCardTheme.entries, key = { it.id }) { theme ->
            val selected = selectedTheme == theme
            val swatch = if (theme == ShareCardTheme.ORIGINAL) originalBg else theme.bg
            Row(
              modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(if (selected) colors.accentContainer else colors.surface)
                .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.accent else borderColor, RoundedCornerShape(19.dp))
                .clickable(role = Role.Button) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  selectedTheme = theme
                }
                .padding(horizontal = 12.dp)
                .testTag("share_card_theme_${theme.id}"),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
              Box(
                modifier = Modifier
                  .size(15.dp)
                  .clip(CircleShape)
                  .background(swatch)
                  .border(1.dp, colors.text.copy(alpha = 0.24f), CircleShape)
              )
              Text(
                text = theme.label,
                style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                color = if (selected) colors.onAccentContainer else colors.text
              )
            }
          }
        }

        // Frame Row (5 lightweight 0 KB vector frames)
        ShareCardOptionRow(label = "FRAME", mutedColor = colors.muted) {
          items(ShareCardFrameStyle.entries, key = { it.id }) { frame ->
            val selected = selectedFrame == frame
            Box(
              modifier = Modifier
                .height(38.dp)
                .clip(RoundedCornerShape(19.dp))
                .background(if (selected) colors.accentContainer else colors.surface)
                .border(if (selected) 1.5.dp else 1.dp, if (selected) colors.accent else borderColor, RoundedCornerShape(19.dp))
                .clickable(role = Role.Button) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  selectedFrame = frame
                }
                .padding(horizontal = 14.dp)
                .testTag("share_card_frame_${frame.id}"),
              contentAlignment = Alignment.Center
            ) {
              Text(
                text = frame.label,
                style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium),
                color = if (selected) colors.onAccentContainer else colors.text
              )
            }
          }
        }

        // Align & Quote Mark
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(16.dp))
              .background(colors.surface)
              .border(1.dp, borderColor, RoundedCornerShape(16.dp))
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(text = "Align", style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp), color = colors.muted)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              ShareCardAlign.entries.forEach { opt ->
                val isSel = selectedAlign == opt
                Box(
                  modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isSel) colors.accent else colors.bg)
                    .clickable(role = Role.Button) {
                      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      selectedAlign = opt
                    }
                    .testTag("share_card_align_${opt.name.lowercase()}"),
                  contentAlignment = Alignment.Center
                ) {
                  Text(opt.label, style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = if (isSel) colors.onAccent else colors.text)
                }
              }
            }
          }

          Column(
            modifier = Modifier
              .weight(1f)
              .clip(RoundedCornerShape(16.dp))
              .background(colors.surface)
              .border(1.dp, borderColor, RoundedCornerShape(16.dp))
              .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            Text(text = "Quote Mark", style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp), color = colors.muted)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (showQuoteMarks) colors.accent else colors.bg)
                .clickable(role = Role.Button) {
                  haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                  showQuoteMarks = !showQuoteMarks
                }
                .testTag("share_card_quote_toggle"),
              contentAlignment = Alignment.Center
            ) {
              Text(if (showQuoteMarks) "“ ” On" else "“ ” Off", style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold), color = if (showQuoteMarks) colors.onAccent else colors.text)
            }
          }
        }

        // Veil Branding + @veilnotes handle
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.surface)
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
          ) {
            Text("Veil Branding", style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = colors.text)
            Switch(
              checked = showVeilBranding,
              onCheckedChange = { showVeilBranding = it },
              colors = SwitchDefaults.colors(checkedThumbColor = colors.onAccent, checkedTrackColor = colors.accent),
              modifier = Modifier.testTag("share_card_branding_switch")
            )
          }
          HorizontalDivider(color = borderColor)
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            Text("Handle", style = VeilTextStyles.cardTitle.copy(fontSize = 14.sp, fontWeight = FontWeight.Medium), color = colors.text)
            Box(
              modifier = Modifier
                .weight(1f)
                .height(42.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.bg)
                .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                .padding(horizontal = 12.dp),
              contentAlignment = Alignment.CenterStart
            ) {
              BasicTextField(
                value = igHandleInput,
                onValueChange = { raw ->
                  val cleaned = raw.replace("\n", "").replace(" ", "")
                  val formatted = when {
                    cleaned.isEmpty() -> ""
                    cleaned == "@" -> "@"
                    cleaned.startsWith("@") -> cleaned.take(36)
                    else -> "@${cleaned.take(35)}"
                  }
                  hasEditedHandle = true
                  igHandleInput = formatted
                  onSaveIgHandle(ShareCardRenderer.formatHandleInput(formatted))
                },
                singleLine = true,
                textStyle = VeilTextStyles.cardBody.copy(fontSize = 14.sp, color = colors.text),
                cursorBrush = SolidColor(colors.accent),
                decorationBox = { inner ->
                  if (igHandleInput.isEmpty()) {
                    Text(ShareCardRenderer.DEFAULT_HANDLE, style = VeilTextStyles.cardBody.copy(fontSize = 14.sp), color = colors.muted.copy(alpha = 0.6f))
                  }
                  inner()
                },
                modifier = Modifier.fillMaxWidth().testTag("share_card_ig_handle_input")
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))
      }
    }
  }
}

@Composable
private fun ShareCardOptionRow(
  label: String,
  mutedColor: Color,
  content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit
) {
  Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Text(text = label, style = VeilTextStyles.sectionLabel, color = mutedColor)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = content)
  }
}
