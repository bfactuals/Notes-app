package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.NoteBodyBlock
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.ui.components.ShareCardAlign
import com.example.ui.components.ShareCardDrawingData
import com.example.ui.components.ShareCardFrameStyle
import com.example.ui.components.ShareCardHandlePosition
import com.example.ui.components.ShareCardHandleSize
import com.example.ui.components.ShareCardImageHelper
import com.example.ui.components.ShareCardRenderSpec
import com.example.ui.components.ShareCardRenderer
import com.example.ui.components.ShareCardTextContrast
import com.example.ui.components.ShareCardTheme
import com.example.ui.components.VeilIcons
import com.example.ui.components.extractRichExcerpt
import com.example.ui.components.tactilePress
import com.example.ui.theme.DoodleCharcoal
import com.example.ui.theme.DoodleWhite
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens
import kotlinx.coroutines.launch

/**
 * Direct 4:5 Instagram Quote Share Card editor & PNG exporter.
 * Supports 8 built-in themes + zero-permission custom gallery background with auto-contrast,
 * 11 curated vector frames, interactive handle placement, and 1:1 1080x1350 export.
 */
@Composable
fun ShareCardScreen(
  note: NoteEntity,
  selectedPassage: String? = null,
  noteBgColor: Color? = null,
  noteInkColor: Color? = null,
  noteMutedColor: Color? = null,
  savedIgHandle: String,
  remoteInstagramUrl: String,
  onSaveIgHandle: (String) -> Unit,
  onDismiss: () -> Unit,
  onMessage: (String) -> Unit = {}
) {
  val colors = VeilThemeTokens.colors
  val context = LocalContext.current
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
  val cardDrawings = remember(extras.bodyBlocks, extras.doodle, extras.overlayStrokes, selectedPassage) {
    if (!selectedPassage.isNullOrBlank()) {
      emptyList()
    } else {
      val blockDrawings = extras.bodyBlocks
        .filterIsInstance<NoteBodyBlock.DrawBlock>()
        .filter { it.strokes.isNotEmpty() }
        .map { block ->
          ShareCardDrawingData(
            strokes = block.strokes,
            aspectRatio = if (block.aspectRatio > 0.05f) {
              block.aspectRatio
            } else {
              320f / block.heightDp.coerceIn(120f, 520f)
            }
          )
        }
      when {
        blockDrawings.isNotEmpty() -> blockDrawings.take(2)
        extras.doodle?.strokes?.isNotEmpty() == true -> listOf(
          ShareCardDrawingData(
            strokes = extras.doodle.strokes,
            aspectRatio = extras.doodle.aspectRatio.takeIf { it > 0.05f }
              ?: if (extras.doodle.isFullPage) 0.56f else 0f
          )
        )
        extras.overlayStrokes.isNotEmpty() -> listOf(
          ShareCardDrawingData(strokes = extras.overlayStrokes, aspectRatio = 0.56f)
        )
        else -> emptyList()
      }
    }
  }

  val isPlainNote = note.color.isBlank() ||
    note.color.equals("plain", ignoreCase = true) ||
    note.color.equals("white", ignoreCase = true)
  val originalBg = noteBgColor ?: if (isPlainNote) colors.bg else colors.noteCardColor(note.color)
  val originalInk = noteInkColor ?: if (originalBg.luminance() > 0.42f) Color(0xFF171726) else Color(0xFFF7F7FC)
  val originalMuted = noteMutedColor ?: originalInk.copy(alpha = if (isPlainNote) 0.68f else 0.74f)

  var selectedTheme by remember { mutableStateOf(ShareCardTheme.ORIGINAL) }
  var selectedFrame by remember { mutableStateOf(ShareCardFrameStyle.CLASSIC_INSET) }
  var selectedAlign by remember { mutableStateOf(ShareCardAlign.LEFT) }
  var showQuoteMarks by remember { mutableStateOf(true) }
  var showVeilBranding by remember { mutableStateOf(true) }
  var handlePosition by remember { mutableStateOf(ShareCardHandlePosition.BOTTOM_RIGHT) }
  var handleSize by remember { mutableStateOf(ShareCardHandleSize.REGULAR) }

  var useCustomImage by remember { mutableStateOf(false) }
  var customBgBitmap by remember { mutableStateOf<Bitmap?>(null) }
  var customBgPath by remember { mutableStateOf<String?>(null) }
  var customBgAvgLum by remember { mutableFloatStateOf(0.5f) }
  var selectedTextContrast by remember { mutableStateOf(ShareCardTextContrast.AUTO) }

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

  val imagePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.PickVisualMedia()
  ) { uri ->
    if (uri != null) {
      scope.launch {
        val loaded = ShareCardImageHelper.loadAndAnalyzeGalleryImage(context, uri)
        if (loaded != null) {
          customBgBitmap = loaded.bitmap
          customBgPath = loaded.cachePath
          customBgAvgLum = loaded.avgLuminance
          selectedTextContrast = ShareCardTextContrast.AUTO
          useCustomImage = true
        } else {
          onMessage("Could not load selected image.")
        }
      }
    }
  }
  val launchImagePicker = {
    imagePickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
  }

  val contrastPalette = remember(useCustomImage, customBgBitmap, customBgAvgLum, selectedTextContrast) {
    if (useCustomImage && customBgBitmap != null) {
      ShareCardImageHelper.resolveImageContrastPalette(customBgAvgLum, selectedTextContrast)
    } else null
  }
  val activeCardBg = if (selectedTheme == ShareCardTheme.ORIGINAL) originalBg else selectedTheme.bg
  val activeCardInk = contrastPalette?.ink
    ?: if (selectedTheme == ShareCardTheme.ORIGINAL) originalInk else selectedTheme.ink
  val activeCardMuted = contrastPalette?.muted
    ?: if (selectedTheme == ShareCardTheme.ORIGINAL) originalMuted else selectedTheme.muted
  val activeCardAccent = contrastPalette?.accent
    ?: if (selectedTheme == ShareCardTheme.ORIGINAL) colors.accent else selectedTheme.accent
  val isDarkCardSurface = contrastPalette?.useLightText ?: (activeCardBg.luminance() < 0.45f)

  val cardDrawingPalette = remember(colors, activeCardAccent, activeCardInk, isDarkCardSurface) {
    colors.drawingPalette().toMutableList().apply {
      if (isNotEmpty()) this[0] = activeCardAccent
      if (size > 4) this[4] = activeCardInk
      if (size > 9) this[9] = if (isDarkCardSurface) DoodleWhite else DoodleCharcoal
    }
  }
  val highlightBg = remember(isDarkCardSurface) {
    if (isDarkCardSurface) Color(0x70FACC15) else Color(0x88FDE047)
  }
  val borderColor = if (colors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

  val hasCardDrawings = cardDrawings.isNotEmpty()
  val initialFontSp = remember(excerpt.text.length, hasCardDrawings) {
    ShareCardRenderer.initialFontSizeSp(excerpt.text.length, hasCardDrawings)
  }
  var fittedFontSp by remember(excerpt.text, selectedAlign, showQuoteMarks, cardTitle, hasCardDrawings, selectedFrame) {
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
                    handlePosition = handlePosition,
                    handleSize = handleSize,
                    customImagePath = if (useCustomImage) customBgPath else null,
                    imageAvgLuminance = customBgAvgLum,
                    textContrast = selectedTextContrast,
                    originalBgArgb = originalBg.toArgb(),
                    originalInkArgb = originalInk.toArgb(),
                    originalMutedArgb = originalMuted.toArgb(),
                    originalAccentArgb = colors.accent.toArgb(),
                    backgroundPattern = extras.backgroundPattern,
                    drawings = cardDrawings,
                    drawingPaletteArgb = cardDrawingPalette.map { it.toArgb() }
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

      BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
        val cardMaxH = (maxHeight * 0.48f).coerceIn(220.dp, 380.dp)
        val cardTargetW = (cardMaxH * 0.8f)
          .coerceAtMost((maxWidth - 40.dp).coerceAtLeast(180.dp))
          .coerceAtMost(360.dp)

        Column(
          modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 6.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
          ShareCardPreviewCard(
            modifier = Modifier.width(cardTargetW).aspectRatio(0.8f),
            cardTitle = cardTitle,
            excerptText = excerpt.text,
            excerptSpans = excerpt.spans,
            cardDrawings = cardDrawings,
            selectedTheme = selectedTheme,
            selectedFrame = selectedFrame,
            selectedAlign = selectedAlign,
            showQuoteMarks = showQuoteMarks,
            showVeilBranding = showVeilBranding,
            displayHandle = ShareCardRenderer.formatHandleInput(igHandleInput),
            handlePosition = handlePosition,
            handleSize = handleSize,
            activeCardBg = activeCardBg,
            activeCardInk = activeCardInk,
            activeCardMuted = activeCardMuted,
            activeCardAccent = activeCardAccent,
            isDarkCardSurface = isDarkCardSurface,
            backgroundPattern = extras.backgroundPattern,
            customBgBitmap = if (useCustomImage) customBgBitmap else null,
            contrastPalette = contrastPalette,
            cardDrawingPalette = cardDrawingPalette,
            highlightBg = highlightBg,
            fittedFontSp = fittedFontSp,
            onShrinkFont = { fittedFontSp = it },
            onCycleHandlePosition = { handlePosition = handlePosition.next() }
          )

          ShareCardThemeRow(
            selectedTheme = selectedTheme,
            useCustomImage = useCustomImage,
            customImageBitmap = customBgBitmap,
            originalBg = originalBg,
            borderColor = borderColor,
            onSelectTheme = { theme ->
              useCustomImage = false
              selectedTheme = theme
            },
            onTapImageSwatch = {
              if (customBgBitmap != null && !useCustomImage) {
                useCustomImage = true
              } else {
                launchImagePicker()
              }
            }
          )

          ShareCardImageContrastBar(
            visible = useCustomImage && customBgBitmap != null,
            selectedContrast = selectedTextContrast,
            borderColor = borderColor,
            onSelectContrast = { selectedTextContrast = it },
            onChangePhoto = launchImagePicker
          )

          ShareCardFrameRow(
            selectedFrame = selectedFrame,
            borderColor = borderColor,
            onSelectFrame = { selectedFrame = it }
          )

          ShareCardAlignAndQuoteRow(
            selectedAlign = selectedAlign,
            showQuoteMarks = showQuoteMarks,
            borderColor = borderColor,
            onSelectAlign = { selectedAlign = it },
            onToggleQuoteMarks = { showQuoteMarks = !showQuoteMarks }
          )

          ShareCardBrandingAndHandleCard(
            showVeilBranding = showVeilBranding,
            igHandleInput = igHandleInput,
            handlePosition = handlePosition,
            handleSize = handleSize,
            borderColor = borderColor,
            onToggleVeilBranding = { showVeilBranding = it },
            onHandleInputChange = { raw ->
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
            onCycleHandlePosition = { handlePosition = handlePosition.next() },
            onToggleHandleSize = { handleSize = handleSize.next() }
          )

          Spacer(modifier = Modifier.height(10.dp))
        }
      }
    }
  }
}
