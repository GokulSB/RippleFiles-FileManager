package com.ripple.filemanager

/**
 * Presentation styles for Home screen category cards.
 */
enum class CategoryCardStyle(val label: String) {
    CLASSIC("Classic"),
    FOLDER_TAB("Folder tab"),
    BLOB_BADGE("Blob badge"),
    WATERMARK("Watermark"),
    USAGE_METER("Usage meter"),
    STICKER("Sticker");

    companion object {
        fun fromString(name: String?): CategoryCardStyle {
            if (name.isNullOrBlank()) return CLASSIC
            return when (name.trim()) {
                "FolderTab" -> FOLDER_TAB
                "BlobBadge" -> BLOB_BADGE
                "Watermark" -> WATERMARK
                "UsageMeter" -> USAGE_METER
                "Sticker" -> STICKER
                else -> runCatching { valueOf(name.trim()) }.getOrDefault(CLASSIC)
            }
        }
    }
}
