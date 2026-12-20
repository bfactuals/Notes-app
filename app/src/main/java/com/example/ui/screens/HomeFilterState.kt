package com.example.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.example.data.LinkPlatform
import com.example.data.LinkPlatformFilter
import com.example.data.NoteEntity
import com.example.data.NoteExtrasCodec
import com.example.data.NoteExtrasData
import com.example.data.SmartLinkUtils
import com.example.ui.components.NoteSmartCategory
import com.example.ui.components.matchesSmartCategory

data class HomeFilteredNotes(
  val pinnedNotes: List<NoteEntity>,
  val otherNotes: List<NoteEntity>,
  val filteredHiddenNotes: List<NoteEntity>,
  val allVisibleNotes: List<NoteEntity>,
  val selectedNotes: List<NoteEntity>,
  val smartCategoryCounts: Map<NoteSmartCategory, Int>
)

private fun matchesPlatformFilter(
  note: NoteEntity,
  extras: NoteExtrasData,
  filter: LinkPlatformFilter
): Boolean {
  if (filter == LinkPlatformFilter.ALL) return true
  val platformId = note.sourcePlatform.takeIf { it.isNotBlank() }
    ?: extras.savedLink?.platformId?.takeIf { it.isNotBlank() }
    ?: note.cleanUrl.takeIf { it.isNotBlank() }?.let { SmartLinkUtils.detectPlatform(it).id }
    ?: SmartLinkUtils.extractFirstUrl(note.content)?.let { SmartLinkUtils.detectPlatform(it).id }
    ?: SmartLinkUtils.extractFirstUrl(note.title)?.let { SmartLinkUtils.detectPlatform(it).id }
    ?: LinkPlatform.WEB.id
  val bucket = LinkPlatform.fromId(platformId).filterBucket
  return bucket == filter.id
}

@Composable
fun rememberHomeFilteredNotes(
  activeNotes: List<NoteEntity>,
  hiddenNotes: List<NoteEntity>,
  reminderNotes: List<NoteEntity>,
  currentDrawerScreen: String,
  selectedLabelFilter: String?,
  searchQuery: String,
  selectedCategory: NoteSmartCategory,
  selectedLinkPlatform: LinkPlatformFilter,
  sortOrder: String,
  customOrder: List<Long>,
  areHiddenRevealed: Boolean,
  selectedIds: Set<Long>
): HomeFilteredNotes {
  val baseNotes = remember(activeNotes, reminderNotes, currentDrawerScreen, selectedLabelFilter) {
    when {
      currentDrawerScreen == "reminders" -> reminderNotes
      currentDrawerScreen == "links" -> activeNotes.filter {
        val ex = NoteExtrasCodec.decode(it.checklistJson)
        !ex.isReceivedNote && matchesSmartCategory(it, ex, NoteSmartCategory.LINKS)
      }
      selectedLabelFilter != null -> activeNotes.filter { note ->
        val ex = NoteExtrasCodec.decode(note.checklistJson)
        !ex.isReceivedNote &&
          note.labels.split(",").map { it.trim() }.any { it.equals(selectedLabelFilter, ignoreCase = true) }
      }
      currentDrawerScreen == "labels" -> activeNotes.filter { note ->
        val ex = NoteExtrasCodec.decode(note.checklistJson)
        !ex.isReceivedNote && note.labels.isNotBlank()
      }
      else -> activeNotes
    }
  }

  val smartCategoryCounts = remember(baseNotes, hiddenNotes, areHiddenRevealed) {
    val pool = if (areHiddenRevealed) baseNotes + hiddenNotes else baseNotes
    val decoded = pool.map { it to NoteExtrasCodec.decode(it.checklistJson) }
    NoteSmartCategory.entries.associateWith { cat ->
      decoded.count { (n, ex) -> matchesSmartCategory(n, ex, cat) }
    }
  }

  val effectiveCategory = if (currentDrawerScreen == "links") NoteSmartCategory.LINKS else selectedCategory

  val filteredHiddenNotes = remember(hiddenNotes, areHiddenRevealed, effectiveCategory, selectedLinkPlatform) {
    if (!areHiddenRevealed) {
      emptyList()
    } else {
      hiddenNotes.filter { n ->
        val ex = NoteExtrasCodec.decode(n.checklistJson)
        matchesSmartCategory(n, ex, effectiveCategory) &&
          (effectiveCategory != NoteSmartCategory.LINKS || matchesPlatformFilter(n, ex, selectedLinkPlatform))
      }
    }
  }

  val filteredActive = remember(baseNotes, searchQuery, areHiddenRevealed, effectiveCategory, selectedLinkPlatform) {
    val searchFiltered = if (searchQuery.isNotEmpty() && !areHiddenRevealed) {
      baseNotes.filter { note ->
        val extras = NoteExtrasCodec.decode(note.checklistJson)
        val isRecProtected = com.example.data.isReceivedProtectedNote(note, extras)
        if (extras.isBiometricLocked || isRecProtected) {
          note.title.contains(searchQuery, ignoreCase = true)
        } else {
          val headerMatch = note.title.contains(searchQuery, ignoreCase = true) ||
            note.labels.contains(searchQuery, ignoreCase = true)
          val checklistMatch = extras.checklist.any { it.text.contains(searchQuery, ignoreCase = true) }
          val codeMatch = extras.codeBlocks.any { it.text.contains(searchQuery, ignoreCase = true) }
          val pagesMatch = extras.pages.any { pg ->
            pg.plainText().contains(searchQuery, ignoreCase = true) ||
              pg.codeBlocks.any { it.text.contains(searchQuery, ignoreCase = true) }
          }
          val roomLinkMatch = note.isLinkCard && (
            note.reasonNote.contains(searchQuery, ignoreCase = true) ||
              note.cleanUrl.contains(searchQuery, ignoreCase = true) ||
              note.intentTag.contains(searchQuery, ignoreCase = true) ||
              note.sourcePlatform.contains(searchQuery, ignoreCase = true)
            )
          val linkMatch = roomLinkMatch || (extras.savedLink?.let { sl ->
            sl.reason.contains(searchQuery, ignoreCase = true) ||
              sl.domain.contains(searchQuery, ignoreCase = true) ||
              sl.cleanUrl.contains(searchQuery, ignoreCase = true) ||
              sl.intentTag.contains(searchQuery, ignoreCase = true)
          } ?: false)
          headerMatch ||
            note.content.contains(searchQuery, ignoreCase = true) ||
            checklistMatch ||
            codeMatch ||
            pagesMatch ||
            linkMatch
        }
      }
    } else {
      baseNotes
    }
    searchFiltered.filter { n ->
      val ex = NoteExtrasCodec.decode(n.checklistJson)
      matchesSmartCategory(n, ex, effectiveCategory) &&
        (effectiveCategory != NoteSmartCategory.LINKS || matchesPlatformFilter(n, ex, selectedLinkPlatform))
    }
  }

  fun sortNotesList(notes: List<NoteEntity>): List<NoteEntity> {
    return when (sortOrder) {
      "created_desc" -> notes.sortedWith(
        compareByDescending<NoteEntity> { it.createdAt }.thenBy { it.id }
      )
      "created_asc" -> notes.sortedWith(
        compareBy<NoteEntity> { it.createdAt }.thenBy { it.id }
      )
      "modified_desc" -> notes.sortedWith(
        compareByDescending<NoteEntity> { it.updatedAt }.thenBy { it.id }
      )
      "modified_asc" -> notes.sortedWith(
        compareBy<NoteEntity> { it.updatedAt }.thenBy { it.id }
      )
      else -> {
        val hasRoomSortOrder = notes.any { it.sortOrder != 0 }
        when {
          hasRoomSortOrder -> notes.sortedWith(
            compareBy<NoteEntity> { it.sortOrder }
              .thenByDescending { it.updatedAt }
              .thenBy { it.id }
          )
          customOrder.isNotEmpty() -> {
            val orderMap = customOrder.withIndex().associate { (i, id) -> id to i }
            notes.sortedWith(
              compareBy<NoteEntity> { orderMap[it.id] ?: Int.MAX_VALUE }
                .thenByDescending { it.updatedAt }
                .thenBy { it.id }
            )
          }
          else -> notes.sortedWith(
            compareByDescending<NoteEntity> { it.updatedAt }.thenBy { it.id }
          )
        }
      }
    }
  }

  val pinnedNotes = remember(filteredActive, sortOrder, customOrder) {
    sortNotesList(filteredActive.filter { it.isPinned })
  }
  val otherNotes = remember(filteredActive, sortOrder, customOrder) {
    sortNotesList(filteredActive.filter { !it.isPinned })
  }

  val allVisibleNotes = remember(pinnedNotes, otherNotes, areHiddenRevealed, filteredHiddenNotes) {
    if (areHiddenRevealed) filteredHiddenNotes + pinnedNotes + otherNotes
    else pinnedNotes + otherNotes
  }
  val selectedNotes = remember(selectedIds, allVisibleNotes) {
    allVisibleNotes.filter { selectedIds.contains(it.id) }
  }

  return remember(
    pinnedNotes,
    otherNotes,
    filteredHiddenNotes,
    allVisibleNotes,
    selectedNotes,
    smartCategoryCounts
  ) {
    HomeFilteredNotes(
      pinnedNotes = pinnedNotes,
      otherNotes = otherNotes,
      filteredHiddenNotes = filteredHiddenNotes,
      allVisibleNotes = allVisibleNotes,
      selectedNotes = selectedNotes,
      smartCategoryCounts = smartCategoryCounts
    )
  }
}
