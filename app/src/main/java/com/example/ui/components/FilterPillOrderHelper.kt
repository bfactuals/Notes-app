package com.example.ui.components

sealed class HomeFilterPillItem(val id: String) {
  data class CategoryPill(val category: NoteSmartCategory, val count: Int) :
    HomeFilterPillItem("cat:${category.name}")

  data class LabelPill(val label: String) :
    HomeFilterPillItem("lbl:${label.trim().lowercase()}")
}

fun resolveOrderedFilterPills(
  persistedOrder: List<String>,
  counts: Map<NoteSmartCategory, Int>,
  allLabels: List<String>
): List<HomeFilterPillItem> {
  val visibleCategories = NoteSmartCategory.entries
    .filter { it == NoteSmartCategory.ALL || it == NoteSmartCategory.RECEIVED || (counts[it] ?: 0) > 0 }
    .distinctBy { it.label.trim().lowercase() }
  val categoryLowerNames = visibleCategories.map { it.label.trim().lowercase() }.toSet()
  val visibleLabels = allLabels
    .map { it.trim() }
    .filter { it.isNotEmpty() && it.lowercase() !in categoryLowerNames }
    .distinctBy { it.lowercase() }

  val available = buildList {
    visibleCategories.forEach { cat -> add(HomeFilterPillItem.CategoryPill(cat, counts[cat] ?: 0)) }
    visibleLabels.forEach { lbl -> add(HomeFilterPillItem.LabelPill(lbl)) }
  }
  if (persistedOrder.isEmpty()) return available
  val byId = available.associateBy { it.id }
  val used = mutableSetOf<String>()
  val ordered = mutableListOf<HomeFilterPillItem>()
  persistedOrder.forEach { id ->
    val item = byId[id]
    if (item != null && used.add(id)) {
      ordered.add(item)
    }
  }
  available.forEach { item ->
    if (used.add(item.id)) ordered.add(item)
  }
  return ordered
}

fun mergePersistedPillOrder(
  existingOrder: List<String>,
  visibleNewOrder: List<String>
): List<String> {
  val visibleSet = visibleNewOrder.toSet()
  val result = visibleNewOrder.toMutableList()
  existingOrder.forEach { oldId ->
    if (oldId !in visibleSet && oldId !in result) {
      result.add(oldId)
    }
  }
  return result
}

fun parseInitialPillSelection(
  pillId: String?,
  allLabels: List<String>
): Pair<NoteSmartCategory?, String?> {
  if (pillId.isNullOrBlank()) return NoteSmartCategory.ALL to null
  if (pillId.startsWith("cat:")) {
    val name = pillId.removePrefix("cat:")
    val cat = NoteSmartCategory.entries.firstOrNull { it.name == name } ?: NoteSmartCategory.ALL
    return cat to null
  }
  if (pillId.startsWith("lbl:")) {
    val targetLower = pillId.removePrefix("lbl:").lowercase()
    val matchedLabel = allLabels.firstOrNull { it.trim().lowercase() == targetLower }
    if (matchedLabel != null) return null to matchedLabel
  }
  return NoteSmartCategory.ALL to null
}
