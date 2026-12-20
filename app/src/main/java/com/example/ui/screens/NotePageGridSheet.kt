package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.NoteBodyBlock
import com.example.data.NotePageData
import com.example.ui.components.VeilIcons
import com.example.ui.components.drawNormalizedStrokes
import com.example.ui.components.tactilePress
import com.example.ui.theme.LocalVeilFontFamily
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotePageGridSheet(
  pages: List<NotePageData>,
  currentPageIndex: Int,
  sheetBgColor: Color,
  surfaceBgColor: Color,
  contentInkColor: Color,
  mutedInkColor: Color,
  isColoredNote: Boolean,
  canEdit: Boolean,
  onSelectPage: (Int) -> Unit,
  onAddPage: () -> Unit,
  onReorderPage: (fromIndex: Int, toIndex: Int) -> Unit,
  onDeletePage: (Int) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  val haptic = LocalHapticFeedback.current
  val fontFamily = LocalVeilFontFamily.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val strokePalette = remember(colors) { colors.drawingPalette() }
  val isDarkSheet = sheetBgColor.luminance() < 0.45f
  val accentColor = if (isColoredNote) contentInkColor else colors.accent
  val addBg = if (isColoredNote) contentInkColor.copy(alpha = 0.16f) else colors.accentContainer
  val addFg = if (isColoredNote) contentInkColor else colors.onAccentContainer

  var pendingDeleteIndex by remember { mutableStateOf<Int?>(null) }
  var draggedPageId by remember { mutableStateOf<Long?>(null) }
  var dragDelta by remember { mutableStateOf(Offset.Zero) }
  var dragOriginCenter by remember { mutableStateOf(Offset.Zero) }
  var gridCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
  val slotBounds = remember { mutableStateMapOf<Int, Rect>() }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = sheetBgColor,
    contentColor = contentInkColor,
    dragHandle = {
      BottomSheetDefaults.DragHandle(color = mutedInkColor.copy(alpha = 0.42f))
    }
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = 18.dp)
        .testTag("page_grid_sheet")
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "Pages (${pages.size})",
            fontFamily = fontFamily,
            style = VeilTextStyles.cardTitle.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold, fontFamily = fontFamily),
            color = contentInkColor
          )
          if (canEdit) {
            Text(
              text = "Tap to open · Hold & drag to reorder",
              fontFamily = fontFamily,
              style = VeilTextStyles.labelChip.copy(fontSize = 11.5.sp, fontFamily = fontFamily),
              color = mutedInkColor
            )
          }
        }
        if (canEdit) {
          Box(
            modifier = Modifier
              .minimumInteractiveComponentSize()
              .height(38.dp)
              .clip(RoundedCornerShape(14.dp))
              .background(addBg)
              .tactilePress(scaleDown = 0.94f, hapticOnClick = true, onClick = onAddPage)
              .padding(horizontal = 12.dp)
              .semantics { contentDescription = "Add new page" }
              .testTag("page_grid_add_button"),
            contentAlignment = Alignment.Center
          ) {
            Text(
              text = "+ New Page",
              fontFamily = fontFamily,
              style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold, fontFamily = fontFamily),
              color = addFg
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(14.dp))

      val latestPages by rememberUpdatedState(pages)
      val rows = remember(pages) { pages.withIndex().chunked(2) }
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .heightIn(max = 460.dp)
          .verticalScroll(rememberScrollState())
          .onGloballyPositioned { gridCoords = it },
        verticalArrangement = Arrangement.spacedBy(10.dp)
      ) {
        rows.forEach { rowEntries ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
          ) {
            rowEntries.forEach { (idx, page) ->
              val isCurrent = idx == currentPageIndex
              val isDragged = draggedPageId == page.id
              val latestIndex by rememberUpdatedState(idx)
              val curRect = slotBounds[idx]
              val translation = if (isDragged && curRect != null) {
                (dragOriginCenter + dragDelta) - curRect.center
              } else {
                Offset.Zero
              }

              PageGridCard(
                page = page,
                pageIndex = idx,
                isCurrent = isCurrent,
                isDragged = isDragged,
                canDelete = canEdit && pages.size >= 2,
                surfaceBgColor = surfaceBgColor,
                contentInkColor = contentInkColor,
                mutedInkColor = mutedInkColor,
                accentColor = accentColor,
                isDarkSheet = isDarkSheet,
                strokePalette = strokePalette,
                onSelect = { onSelectPage(idx) },
                onRequestDelete = { pendingDeleteIndex = idx },
                modifier = Modifier
                  .weight(1f)
                  .zIndex(if (isDragged) 10f else 0f)
                  .graphicsLayer {
                    translationX = translation.x
                    translationY = translation.y
                    val scale = if (isDragged) 1.04f else 1f
                    scaleX = scale
                    scaleY = scale
                    alpha = if (isDragged) 0.96f else 1f
                  }
                  .onGloballyPositioned { cardCoords ->
                    val root = gridCoords
                    if (root != null && root.isAttached && cardCoords.isAttached) {
                      slotBounds[latestIndex] = root.localBoundingBoxOf(cardCoords, clipBounds = false)
                    }
                  }
                  .then(
                    if (canEdit) {
                      Modifier.pointerInput(page.id, canEdit) {
                        detectDragGesturesAfterLongPress(
                          onDragStart = {
                            val startRect = slotBounds[latestIndex] ?: return@detectDragGesturesAfterLongPress
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            draggedPageId = page.id
                            dragOriginCenter = startRect.center
                            dragDelta = Offset.Zero
                          },
                          onDrag = { change, dragAmount ->
                            change.consume()
                            dragDelta += dragAmount
                            val currentDragIdx = latestPages.indexOfFirst { it.id == page.id }
                            if (currentDragIdx >= 0) {
                              val probe = dragOriginCenter + dragDelta
                              val targetIdx = slotBounds.entries
                                .firstOrNull { (slotIdx, rect) ->
                                  slotIdx in latestPages.indices &&
                                    slotIdx != currentDragIdx &&
                                    rect.contains(probe)
                                }?.key
                              if (targetIdx != null) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onReorderPage(currentDragIdx, targetIdx)
                              }
                            }
                          },
                          onDragEnd = {
                            draggedPageId = null
                            dragDelta = Offset.Zero
                          },
                          onDragCancel = {
                            draggedPageId = null
                            dragDelta = Offset.Zero
                          }
                        )
                      }
                    } else Modifier
                  )
              )
            }
            if (rowEntries.size == 1) {
              Spacer(modifier = Modifier.weight(1f))
            }
          }
        }
      }
    }
  }

  val deleteIdx = pendingDeleteIndex
  if (deleteIdx != null && deleteIdx in pages.indices) {
    AlertDialog(
      onDismissRequest = { pendingDeleteIndex = null },
      containerColor = sheetBgColor,
      titleContentColor = contentInkColor,
      textContentColor = mutedInkColor,
      title = { Text("Delete Page ${deleteIdx + 1}?") },
      text = {
        Text(
          if (pages.size == 2) {
            "Page ${deleteIdx + 1} and its content will be removed, returning this note to a single page."
          } else {
            "Page ${deleteIdx + 1} and its content will be permanently removed from this note."
          }
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            pendingDeleteIndex = null
            onDeletePage(deleteIdx)
            if (pages.size <= 2) onDismiss()
          }
        ) {
          Text("Delete", color = colors.doodlePink, fontWeight = FontWeight.SemiBold)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDeleteIndex = null }) {
          Text("Cancel", color = contentInkColor)
        }
      }
    )
  }
}

@Composable
private fun PageGridCard(
  page: NotePageData,
  pageIndex: Int,
  isCurrent: Boolean,
  isDragged: Boolean,
  canDelete: Boolean,
  surfaceBgColor: Color,
  contentInkColor: Color,
  mutedInkColor: Color,
  accentColor: Color,
  isDarkSheet: Boolean,
  strokePalette: List<Color>,
  onSelect: () -> Unit,
  onRequestDelete: () -> Unit,
  modifier: Modifier = Modifier
) {
  val shape = RoundedCornerShape(16.dp)
  val borderWidth = if (isCurrent || isDragged) 1.8.dp else 1.dp
  val borderColor = when {
    isCurrent || isDragged -> accentColor
    isDarkSheet -> Color.White.copy(alpha = 0.11f)
    else -> Color.Black.copy(alpha = 0.08f)
  }
  val snippet = remember(page) { page.plainText().trim() }
  val previewStrokes = remember(page) {
    page.bodyBlocks.filterIsInstance<NoteBodyBlock.DrawBlock>()
      .firstOrNull { it.strokes.isNotEmpty() }?.strokes
      ?: page.doodle?.strokes?.takeIf { it.isNotEmpty() }
      ?: page.overlayStrokes
  }
  val mediaSummary = remember(page) {
    buildList {
      val imgCount = (page.images + page.bodyBlocks.filterIsInstance<NoteBodyBlock.ImageBlock>().map { it.imagePath })
        .distinct().size
      if (imgCount > 0) add(if (imgCount == 1) "1 photo" else "$imgCount photos")
      val drawCount = page.allDrawStrokesCount()
      if (drawCount > 0) add("Drawing")
      if (page.voiceNotes.isNotEmpty() || page.bodyBlocks.any { it is NoteBodyBlock.VoiceBlock }) add("Voice")
      if (page.codeBlocks.isNotEmpty() || page.bodyBlocks.any { it is NoteBodyBlock.CodeBlock }) add("Code")
    }.joinToString(" · ")
  }

  Column(
    modifier = modifier
      .height(148.dp)
      .then(if (isDragged) Modifier.shadow(10.dp, shape) else Modifier)
      .clip(shape)
      .background(surfaceBgColor)
      .border(borderWidth, borderColor, shape)
      .clickable(enabled = !isDragged, onClick = onSelect)
      .padding(start = 11.dp, end = 4.dp, top = 6.dp, bottom = 10.dp)
      .testTag("page_grid_card_$pageIndex"),
    verticalArrangement = Arrangement.SpaceBetween
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Text(
          text = "Page ${pageIndex + 1}",
          style = VeilTextStyles.labelChip.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
          color = if (isCurrent) accentColor else contentInkColor
        )
        if (isCurrent) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(6.dp))
              .background(accentColor.copy(alpha = 0.16f))
              .padding(horizontal = 5.dp, vertical = 1.dp)
          ) {
            Text(
              text = "Current",
              style = VeilTextStyles.labelChip.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold),
              color = accentColor
            )
          }
        }
      }
      if (canDelete) {
        Box(
          modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(30.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onRequestDelete)
            .semantics { contentDescription = "Delete page ${pageIndex + 1}" }
            .testTag("page_grid_delete_$pageIndex"),
          contentAlignment = Alignment.Center
        ) {
          VeilIcons.Trash(tint = mutedInkColor.copy(alpha = 0.78f), size = 15.dp)
        }
      }
    }

    Column(
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .padding(end = 7.dp, top = 2.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
      if (previewStrokes.isNotEmpty() && snippet.isEmpty()) {
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isDarkSheet) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f))
        ) {
          drawNormalizedStrokes(
            strokes = previewStrokes,
            palette = strokePalette,
            eraserColor = surfaceBgColor,
            widthScale = 0.45f,
            isDarkCanvas = isDarkSheet
          )
        }
      } else if (snippet.isNotEmpty()) {
        Text(
          text = snippet,
          style = VeilTextStyles.cardBody.copy(fontSize = 12.sp, lineHeight = 16.sp),
          color = contentInkColor.copy(alpha = 0.88f),
          maxLines = 4,
          overflow = TextOverflow.Ellipsis
        )
      } else {
        Text(
          text = mediaSummary.ifBlank { "Empty page" },
          style = VeilTextStyles.cardBody.copy(
            fontSize = 12.sp,
            fontStyle = FontStyle.Italic
          ),
          color = mutedInkColor.copy(alpha = 0.72f),
          maxLines = 2,
          overflow = TextOverflow.Ellipsis
        )
      }
    }

    if (mediaSummary.isNotBlank() && (snippet.isNotEmpty() || previewStrokes.isNotEmpty())) {
      Text(
        text = mediaSummary,
        style = VeilTextStyles.labelChip.copy(fontSize = 10.5.sp),
        color = mutedInkColor,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(end = 7.dp)
      )
    }
  }
}
