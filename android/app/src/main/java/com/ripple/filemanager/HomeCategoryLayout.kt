package com.ripple.filemanager

import androidx.compose.runtime.Immutable

enum class HomeCategorySize(val label: String, val span: Int) {
    SMALL("Small", 1),
    LARGE("Large", 2);

    companion object {
        fun fromString(value: String?): HomeCategorySize {
            if (value.isNullOrBlank()) return SMALL
            return runCatching { valueOf(value.trim().uppercase()) }.getOrDefault(SMALL)
        }
    }
}

@Immutable
data class HomeCategoryLayoutItem(
    val id: String,
    val size: HomeCategorySize,
    val visible: Boolean = true
)

object HomeCategoryLayoutDefaults {
    val defaultItems: List<HomeCategoryLayoutItem> = listOf(
        HomeCategoryLayoutItem("images", HomeCategorySize.LARGE, true),
        HomeCategoryLayoutItem("videos", HomeCategorySize.LARGE, true),
        HomeCategoryLayoutItem("audio", HomeCategorySize.SMALL, true),
        HomeCategoryLayoutItem("docs", HomeCategorySize.SMALL, true),
        HomeCategoryLayoutItem("apps", HomeCategorySize.SMALL, true),
        HomeCategoryLayoutItem("downloads", HomeCategorySize.SMALL, true),
        HomeCategoryLayoutItem("archives", HomeCategorySize.LARGE, true),
        HomeCategoryLayoutItem("large", HomeCategorySize.LARGE, true)
    )

    val defaultIds: Set<String> = defaultItems.map { it.id }.toSet()

    fun displayTitle(id: String): String = when (id) {
        "images" -> "Images"
        "videos" -> "Videos"
        "audio" -> "Audio"
        "docs" -> "Docs"
        "apps" -> "Apps"
        "downloads" -> "Downloads"
        "archives" -> "Archives"
        "large" -> "Large files"
        else -> id.replaceFirstChar { it.uppercase() }
    }

    fun serialize(items: List<HomeCategoryLayoutItem>): String {
        return normalize(items).joinToString(",") { "${it.id}:${it.size.name}:${it.visible}" }
    }

    fun parse(raw: String?): List<HomeCategoryLayoutItem> {
        if (raw.isNullOrBlank()) return defaultItems
        val parsed = raw.split(",").mapNotNull { entry ->
            val parts = entry.split(":")
            if (parts.isEmpty()) return@mapNotNull null
            val id = parts[0].trim()
            if (id !in defaultIds) return@mapNotNull null
            val defaultSize = defaultItems.firstOrNull { it.id == id }?.size ?: HomeCategorySize.SMALL
            val size = if (parts.size >= 2) HomeCategorySize.fromString(parts[1]) else defaultSize
            val visible = if (parts.size >= 3) parts[2].trim().toBooleanStrictOrNull() ?: true else true
            HomeCategoryLayoutItem(id, size, visible)
        }
        return normalize(parsed)
    }

    fun normalize(items: List<HomeCategoryLayoutItem>): List<HomeCategoryLayoutItem> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<HomeCategoryLayoutItem>()
        for (item in items) {
            if (item.id in defaultIds && seen.add(item.id)) {
                result.add(item)
            }
        }
        for (def in defaultItems) {
            if (seen.add(def.id)) {
                result.add(def)
            }
        }
        return result
    }

    /**
     * Packs visible category cards into rows of up to 4 grid units
     * (Small = 1 unit, Large = 2 units) while preserving user order.
     */
    fun packRows(items: List<HomeCategoryLayoutItem>): List<List<HomeCategoryLayoutItem>> {
        val visible = items.filter { it.visible }
        val rows = mutableListOf<MutableList<HomeCategoryLayoutItem>>()
        var currentRow = mutableListOf<HomeCategoryLayoutItem>()
        var currentSpan = 0
        for (item in visible) {
            val span = item.size.span
            if (currentSpan + span > 4 && currentRow.isNotEmpty()) {
                rows.add(currentRow)
                currentRow = mutableListOf()
                currentSpan = 0
            }
            currentRow.add(item)
            currentSpan += span
            if (currentSpan >= 4) {
                rows.add(currentRow)
                currentRow = mutableListOf()
                currentSpan = 0
            }
        }
        if (currentRow.isNotEmpty()) {
            rows.add(currentRow)
        }
        return rows
    }
}
