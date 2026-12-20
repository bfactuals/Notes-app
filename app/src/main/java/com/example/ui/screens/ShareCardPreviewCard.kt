package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.example.data.RichSpanData
import com.example.ui.components.NoteBackgroundPatternOverlay
import com.example.ui.components.ShareCardAlign
import com.example.ui.components.ShareCardContrastPalette
import com.example.ui.components.ShareCardDrawingData
import com.example.ui.components.ShareCardFrameStyle
import com.example.ui.components.ShareCardHandlePosition
import com.example.ui.components.ShareCardHandleSize
import com.example.ui.components.ShareCardTheme
import com.example.ui.components.buildShareCardAnnotatedString
import com.example.ui.components.drawFittedThumbnailStrokes
import com.example.ui.components.drawShareCardFrame
import com.example.ui.components.shareCardInsetRatios
import com.example.ui.components.tiltedLayeredBackSheetArgb
import com.example.ui.components.tiltedLayeredBackdropArgb
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@Composable
fun ShareCardPreviewCard(
  modifier: Modifier = Modifier,
  cardTitle: String,
  excerptText: String,
  excerptSpans: List<RichSpanData>,
  cardDrawings: List<ShareCardDrawingData>,
  selectedTheme: ShareCardTheme,
  selectedFrame: ShareCardFrameStyle,
  selectedAlign: ShareCardAlign,
  showQuoteMarks: Boolean,
  showVeilBranding: Boolean,
  displayHandle: String,
  handlePosition: ShareCardHandlePosition,
  handleSize: ShareCardHandleSize,
  activeCardBg: Color,
  activeCardInk: Color,
  activeCardMuted: Color,
  activeCardAccent: Color,
  isDarkCardSurface: Boolean,
  backgroundPattern: String,
  customBgBitmap: Bitmap?,
  contrastPalette: ShareCardContrastPalette?,
  cardDrawingPalette: List<Color>,
  highlightBg: Color,
  fittedFontSp: Float,
  onShrinkFont: (Float) -> Unit,
  onCycleHandlePosition: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val cardShape = RoundedCornerShape(18.dp)
  val isTiltedFrame = selectedFrame == ShareCardFrameStyle.TILTED_LAYERED
  val richAnnotated = remember(excerptText, excerptSpans, showQuoteMarks, highlightBg, activeCardMuted, isDarkCardSurface) {
    buildShareCardAnnotatedString(excerptText, excerptSpans, showQuoteMarks, highlightBg, activeCardMuted, isDarkCardSurface)
  }

  val innerCardContent: @Composable BoxScope.() -> Unit = {
    if (customBgBitmap != null && contrastPalette != null) {
      Image(
        bitmap = customBgBitmap.asImageBitmap(),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.matchParentSize()
      )
      Box(
        modifier = Modifier
          .matchParentSize()
          .background(
            Brush.verticalGradient(
              0.0f to contrastPalette.scrimBase.copy(alpha = contrastPalette.scrimTopAlpha),
              0.55f to contrastPalette.scrimBase.copy(alpha = contrastPalette.scrimMidAlpha),
              1.0f to contrastPalette.scrimBase.copy(alpha = contrastPalette.scrimBottomAlpha)
            )
          )
      )
    } else if (
      selectedTheme == ShareCardTheme.ORIGINAL &&
      backgroundPattern.isNotBlank() &&
      backgroundPattern != "none"
    ) {
      NoteBackgroundPatternOverlay(
        pattern = backgroundPattern,
        tint = activeCardInk,
        alphaScale = 1.1f,
        modifier = Modifier.matchParentSize()
      )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
      val uiScale = (maxWidth.value / 360f).coerceAtLeast(0.45f)
      val insets = shareCardInsetRatios(selectedFrame)
      val padLeft = maxWidth * insets.left
      val padRight = maxWidth * insets.right
      val padTop = maxHeight * insets.top
      val padBottom = maxHeight * insets.bottom

      val textAlign = if (selectedAlign == ShareCardAlign.CENTER) TextAlign.Center else TextAlign.Start
      val colAlign = if (selectedAlign == ShareCardAlign.CENTER) Alignment.CenterHorizontally else Alignment.Start
      val hasTopHandle = displayHandle.isNotEmpty() && handlePosition == ShareCardHandlePosition.TOP_RIGHT
      val hasBottomHandle = displayHandle.isNotEmpty() && handlePosition != ShareCardHandlePosition.TOP_RIGHT
      val hasBottomFooter = showVeilBranding || hasBottomHandle
      val showBodyOrFallback = excerptText.isNotBlank() || cardDrawings.isEmpty()

      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(start = padLeft, end = padRight, top = padTop, bottom = padBottom),
        horizontalAlignment = colAlign,
        verticalArrangement = Arrangement.SpaceBetween
      ) {
        if (hasTopHandle) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .height((22f * uiScale).dp),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Top
          ) {
            ShareCardInteractiveHandleText(
              handle = displayHandle,
              handleSize = handleSize,
              uiScale = uiScale,
              color = activeCardMuted,
              onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCycleHandlePosition()
              }
            )
          }
        }

        Column(
          modifier = Modifier
            .weight(1f)
            .fillMaxWidth(),
          horizontalAlignment = colAlign,
          verticalArrangement = Arrangement.Center
        ) {
          if (showQuoteMarks && showBodyOrFallback) {
            Text(
              text = "“",
              fontFamily = FontFamily.Serif,
              fontSize = (38f * uiScale).sp,
              lineHeight = (30f * uiScale).sp,
              fontWeight = FontWeight.Bold,
              color = activeCardAccent.copy(alpha = 0.58f)
            )
          }
          if (cardTitle.isNotEmpty()) {
            ShareCardTitleText(
              title = cardTitle,
              selectedFrame = selectedFrame,
              fittedFontSp = fittedFontSp,
              uiScale = uiScale,
              color = activeCardInk,
              textAlign = textAlign
            )
          }
          if (showBodyOrFallback && richAnnotated.isNotEmpty()) {
            Text(
              text = richAnnotated,
              fontFamily = FontFamily.Serif,
              fontSize = (fittedFontSp * uiScale).sp,
              lineHeight = (fittedFontSp * 1.40f * uiScale).sp,
              color = activeCardInk,
              textAlign = textAlign,
              overflow = TextOverflow.Ellipsis,
              onTextLayout = { result ->
                if (result.hasVisualOverflow && fittedFontSp > 9.0f) {
                  onShrinkFont((fittedFontSp - 0.8f).coerceAtLeast(9.0f))
                }
              },
              modifier = Modifier.fillMaxWidth()
            )
          }
          if (cardDrawings.isNotEmpty()) {
            val hasTextContent = cardTitle.isNotEmpty() || (showBodyOrFallback && richAnnotated.isNotEmpty())
            if (hasTextContent) Spacer(modifier = Modifier.height((12f * uiScale).dp))
            val zoneHeightDp = ((if (cardDrawings.size > 1) 108f else 102f) * uiScale).dp
            Row(
              modifier = if (hasTextContent) {
                Modifier.fillMaxWidth().height(zoneHeightDp)
              } else {
                Modifier.fillMaxWidth().weight(1f)
              },
              horizontalArrangement = Arrangement.spacedBy((8f * uiScale).dp),
              verticalAlignment = Alignment.CenterVertically
            ) {
              cardDrawings.forEach { drawing ->
                Canvas(
                  modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                ) {
                  drawFittedThumbnailStrokes(
                    strokes = drawing.strokes,
                    palette = cardDrawingPalette,
                    sourceAspectRatio = drawing.aspectRatio,
                    widthScale = 0.50f,
                    isDarkCanvas = isDarkCardSurface
                  )
                }
              }
            }
          }
        }

        if (hasBottomFooter) {
          ShareCardBottomFooter(
            selectedFrame = selectedFrame,
            uiScale = uiScale,
            showVeilBranding = showVeilBranding,
            handle = if (hasBottomHandle) displayHandle else "",
            handlePosition = handlePosition,
            handleSize = handleSize,
            ink = activeCardInk,
            muted = activeCardMuted,
            accent = activeCardAccent,
            onCycleHandlePosition = {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              onCycleHandlePosition()
            }
          )
        }
      }
    }
  }

  if (isTiltedFrame) {
    val matteBackdrop = Color(tiltedLayeredBackdropArgb(activeCardBg.toArgb()))
    val backSheetColor = Color(tiltedLayeredBackSheetArgb(activeCardBg.toArgb(), activeCardAccent.toArgb()))
    Box(
      modifier = modifier
        .shadow(10.dp, RoundedCornerShape(20.dp), ambientColor = colors.shadow, spotColor = colors.shadow)
        .clip(RoundedCornerShape(20.dp))
        .background(matteBackdrop)
        .padding(18.dp)
        .testTag("share_card_live_preview"),
      contentAlignment = Alignment.Center
    ) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { rotationZ = -3.4f }
          .shadow(8.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
          .clip(cardShape)
          .background(backSheetColor)
          .border(1.dp, activeCardAccent.copy(alpha = 0.25f), cardShape)
      )
      Box(
        modifier = Modifier
          .fillMaxSize()
          .graphicsLayer { rotationZ = 0.9f }
          .shadow(12.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
          .clip(cardShape)
          .background(activeCardBg)
          .drawShareCardFrame(selectedFrame, activeCardInk, activeCardAccent, activeCardBg),
        content = innerCardContent
      )
    }
  } else {
    Box(
      modifier = modifier
        .shadow(10.dp, cardShape, ambientColor = colors.shadow, spotColor = colors.shadow)
        .clip(cardShape)
        .background(activeCardBg)
        .drawShareCardFrame(selectedFrame, activeCardInk, activeCardAccent, activeCardBg)
        .testTag("share_card_live_preview"),
      content = innerCardContent
    )
  }
}

@Composable
private fun ShareCardTitleText(
  title: String,
  selectedFrame: ShareCardFrameStyle,
  fittedFontSp: Float,
  uiScale: Float,
  color: Color,
  textAlign: TextAlign
) {
  val displayTitle = if (selectedFrame == ShareCardFrameStyle.TYPOGRAPHY_POSTER) title.uppercase() else title
  val titleBoost = when (selectedFrame) {
    ShareCardFrameStyle.TYPOGRAPHY_POSTER -> 4.2f
    ShareCardFrameStyle.MAGAZINE_PULL_QUOTE -> 3.0f
    else -> 2.5f
  }
  val titleSize = (fittedFontSp + titleBoost).coerceIn(14f, 25f) * uiScale
  Text(
    text = displayTitle,
    fontFamily = if (selectedFrame == ShareCardFrameStyle.TYPOGRAPHY_POSTER) FontFamily.SansSerif else FontFamily.Serif,
    fontStyle = if (selectedFrame == ShareCardFrameStyle.MAGAZINE_PULL_QUOTE) FontStyle.Italic else FontStyle.Normal,
    fontSize = titleSize.sp,
    lineHeight = (titleSize * 1.24f).sp,
    letterSpacing = if (selectedFrame == ShareCardFrameStyle.TYPOGRAPHY_POSTER) 0.05.em else TextUnit.Unspecified,
    fontWeight = FontWeight.Bold,
    color = color,
    textAlign = textAlign,
    maxLines = 2,
    overflow = TextOverflow.Ellipsis,
    modifier = Modifier
      .fillMaxWidth()
      .padding(bottom = (9f * uiScale).dp)
  )
}

@Composable
private fun ShareCardBottomFooter(
  selectedFrame: ShareCardFrameStyle,
  uiScale: Float,
  showVeilBranding: Boolean,
  handle: String,
  handlePosition: ShareCardHandlePosition,
  handleSize: ShareCardHandleSize,
  ink: Color,
  muted: Color,
  accent: Color,
  onCycleHandlePosition: () -> Unit
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy((8f * uiScale).dp)
  ) {
    if (selectedFrame == ShareCardFrameStyle.CLASSIC_INSET) {
      HorizontalDivider(
        thickness = (0.8f * uiScale).dp.coerceAtLeast(0.75.dp),
        color = ink.copy(alpha = 0.14f)
      )
    }

    if (showVeilBranding && handle.isNotEmpty() && handlePosition == ShareCardHandlePosition.BOTTOM_CENTER) {
      Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy((3f * uiScale).dp)
      ) {
        ShareCardBrandBadge(uiScale = uiScale, ink = ink, accent = accent)
        ShareCardInteractiveHandleText(handle, handleSize, uiScale, muted, onCycleHandlePosition)
      }
    } else if (!showVeilBranding && handle.isNotEmpty() && handlePosition == ShareCardHandlePosition.BOTTOM_CENTER) {
      Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        ShareCardInteractiveHandleText(handle, handleSize, uiScale, muted, onCycleHandlePosition)
      }
    } else {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
      ) {
        if (handlePosition == ShareCardHandlePosition.BOTTOM_LEFT && handle.isNotEmpty()) {
          ShareCardInteractiveHandleText(handle, handleSize, uiScale, muted, onCycleHandlePosition)
          if (showVeilBranding) {
            ShareCardBrandBadge(uiScale = uiScale, ink = ink, accent = accent)
          } else {
            Spacer(modifier = Modifier.width(1.dp))
          }
        } else {
          if (showVeilBranding) {
            ShareCardBrandBadge(uiScale = uiScale, ink = ink, accent = accent)
          } else {
            Spacer(modifier = Modifier.width(1.dp))
          }
          if (handle.isNotEmpty()) {
            ShareCardInteractiveHandleText(handle, handleSize, uiScale, muted, onCycleHandlePosition)
          }
        }
      }
    }
  }
}

@Composable
private fun ShareCardBrandBadge(
  uiScale: Float,
  ink: Color,
  accent: Color
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy((6f * uiScale).dp)
  ) {
    Box(
      modifier = Modifier
        .size((6f * uiScale).dp)
        .clip(CircleShape)
        .background(accent)
    )
    Text(
      text = "Veil Notes",
      style = VeilTextStyles.labelChip.copy(
        fontSize = (11.5f * uiScale).sp,
        fontWeight = FontWeight.Bold
      ),
      color = ink
    )
  }
}

@Composable
private fun ShareCardInteractiveHandleText(
  handle: String,
  handleSize: ShareCardHandleSize,
  uiScale: Float,
  color: Color,
  onClick: () -> Unit
) {
  val baseSp = if (handleSize == ShareCardHandleSize.COMPACT) 9.8f else 11.5f
  Box(
    modifier = Modifier
      .clip(RoundedCornerShape(8.dp))
      .clickable(role = Role.Button, onClick = onClick)
      .padding(horizontal = 4.dp, vertical = 2.dp)
      .semantics { contentDescription = "Move handle position" }
      .testTag("share_card_handle_preview_tap")
  ) {
    Text(
      text = handle,
      style = VeilTextStyles.meta.copy(
        fontSize = (baseSp * uiScale).sp,
        fontWeight = FontWeight.Medium
      ),
      color = color,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis
    )
  }
}
