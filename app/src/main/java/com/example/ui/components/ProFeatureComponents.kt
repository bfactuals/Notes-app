package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.NoteVersionSnapshot
import com.example.ui.theme.VeilTextStyles
import com.example.ui.theme.VeilThemeTokens

/**
 * Local Version History dialog showing up to 5 timestamped previous versions
 * with expandable Preview and one-tap Restore.
 */
@Composable
fun VersionHistoryDialog(
  versions: List<NoteVersionSnapshot>,
  currentTitle: String = "",
  currentContent: String = "",
  onRestore: (NoteVersionSnapshot) -> Unit,
  onDismiss: () -> Unit
) {
  val colors = VeilThemeTokens.colors
  var previewSnapshot by remember { mutableStateOf<NoteVersionSnapshot?>(null) }

  val activePreview = previewSnapshot
  if (activePreview != null) {
    VersionHistoryPreviewSheet(
      snapshot = activePreview,
      currentTitle = currentTitle,
      currentContent = currentContent,
      onRestore = {
        previewSnapshot = null
        onRestore(activePreview)
      },
      onDismiss = { previewSnapshot = null }
    )
    return
  }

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
        VeilIcons.HistoryOutline(tint = colors.accent, size = 20.dp)
        Text("Version History", style = VeilTextStyles.cardTitle)
      }
    },
    text = {
      if (versions.isEmpty()) {
        Text(
          text = "No previous versions yet. Snapshots are saved automatically whenever you make edits.",
          style = VeilTextStyles.cardBody,
          color = colors.muted
        )
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 360.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
          items(versions.size) { index ->
            val v = versions[index]
            val cardShape = RoundedCornerShape(14.dp)
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .clip(cardShape)
                .background(colors.bg.copy(alpha = 0.78f))
                .border(1.dp, colors.hiddenBorder.copy(alpha = 0.4f), cardShape)
                .clickable { previewSnapshot = v }
                .padding(12.dp)
                .testTag("version_item_$index"),
              verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = formatVersionTimestamp(v.timestamp),
                    style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                    color = colors.accent
                  )
                  if (v.title.isNotBlank()) {
                    Text(
                      text = v.title,
                      style = VeilTextStyles.cardTitle.copy(fontSize = 13.sp),
                      color = colors.text,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis
                    )
                  }
                }
                Row(
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                  verticalAlignment = Alignment.CenterVertically
                ) {
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(colors.surface)
                      .border(1.dp, colors.accentSoft, RoundedCornerShape(10.dp))
                      .tactilePress(scaleDown = 0.92f, hapticOnClick = true) {
                        previewSnapshot = v
                      }
                      .padding(horizontal = 9.dp, vertical = 5.dp)
                      .testTag("preview_version_$index")
                  ) {
                    Text(
                      text = "Preview",
                      style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.Medium),
                      color = colors.text
                    )
                  }
                  Box(
                    modifier = Modifier
                      .clip(RoundedCornerShape(10.dp))
                      .background(colors.accentContainer)
                      .tactilePress(scaleDown = 0.92f, hapticOnClick = true) {
                        onRestore(v)
                      }
                      .padding(horizontal = 10.dp, vertical = 5.dp)
                      .testTag("restore_version_$index")
                  ) {
                    Text(
                      text = "Restore",
                      style = VeilTextStyles.labelChip.copy(fontWeight = FontWeight.SemiBold),
                      color = colors.onAccentContainer
                    )
                  }
                }
              }

              Text(
                text = v.content.ifBlank { "(Empty body)" },
                style = VeilTextStyles.cardBody.copy(fontSize = 13.sp),
                color = colors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Close", style = VeilTextStyles.cardTitle, color = colors.accent)
      }
    }
  )
}

/**
 * Slim horizontally scrollable row of offline Smart Auto-Category filter chips
 * directly below the Search Bar on the Home screen.
 */
@Composable
fun SmartCategoryFilterRow(
  selectedCategory: NoteSmartCategory,
  counts: Map<NoteSmartCategory, Int>,
  onSelectCategory: (NoteSmartCategory) -> Unit,
  allLabels: List<String> = emptyList(),
  selectedLabel: String? = null,
  onSelectLabel: (String?) -> Unit = {},
  modifier: Modifier = Modifier
) {
  val colors = VeilThemeTokens.colors
  val visibleCategories = remember(counts) {
    NoteSmartCategory.entries
      .filter { it == NoteSmartCategory.ALL || (counts[it] ?: 0) > 0 }
      .distinctBy { it.label.trim().lowercase() }
  }
  val visibleLabels = remember(allLabels, visibleCategories) {
    val categoryNames = visibleCategories.map { it.label.trim().lowercase() }.toSet()
    allLabels
      .map { it.trim() }
      .filter { it.isNotEmpty() && it.lowercase() !in categoryNames }
      .distinctBy { it.lowercase() }
  }
  val hasActiveLabel = !selectedLabel.isNullOrBlank()

  LazyRow(
    modifier = modifier
      .fillMaxWidth()
      .testTag("smart_category_filter_row"),
    contentPadding = PaddingValues(horizontal = 16.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically
  ) {
    items(visibleCategories, key = { "cat_${it.name}" }) { category ->
      val active = !hasActiveLabel && selectedCategory == category
      val count = counts[category] ?: 0
      val chipShape = RoundedCornerShape(16.dp)
      Row(
        modifier = Modifier
          .height(32.dp)
          .clip(chipShape)
          .background(if (active) colors.accentContainer else colors.surface.copy(alpha = 0.85f))
          .border(
            width = 1.dp,
            color = if (active) colors.accent.copy(alpha = 0.55f) else colors.hiddenBorder.copy(alpha = 0.35f),
            shape = chipShape
          )
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true) {
            onSelectCategory(category)
          }
          .padding(horizontal = 12.dp)
          .testTag("smart_cat_${category.name.lowercase()}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
      ) {
        Text(
          text = category.label,
          style = VeilTextStyles.labelChip.copy(
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
          ),
          color = if (active) colors.onAccentContainer else colors.text
        )
        if (category != NoteSmartCategory.ALL && count > 0) {
          Text(
            text = count.toString(),
            style = VeilTextStyles.labelChip.copy(fontSize = 10.5.sp),
            color = if (active) colors.onAccentContainer else colors.muted
          )
        }
      }
    }

    items(visibleLabels, key = { "lbl_${it.lowercase()}" }) { label ->
      val active = selectedLabel?.equals(label, ignoreCase = true) == true
      val chipShape = RoundedCornerShape(16.dp)
      Row(
        modifier = Modifier
          .height(32.dp)
          .clip(chipShape)
          .background(if (active) colors.accentContainer else colors.accentContainer.copy(alpha = 0.38f))
          .border(
            width = 1.dp,
            color = if (active) colors.accent.copy(alpha = 0.65f) else colors.accent.copy(alpha = 0.24f),
            shape = chipShape
          )
          .tactilePress(scaleDown = 0.94f, hapticOnClick = true) {
            onSelectLabel(if (active) null else label)
          }
          .padding(horizontal = 11.dp)
          .testTag("smart_label_${label.lowercase().replace(" ", "_")}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
      ) {
        VeilIcons.Tag(
          tint = if (active) colors.onAccentContainer else colors.accent,
          size = 12.dp
        )
        Text(
          text = label,
          style = VeilTextStyles.labelChip.copy(
            fontSize = 12.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium
          ),
          color = if (active) colors.onAccentContainer else colors.text,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}
