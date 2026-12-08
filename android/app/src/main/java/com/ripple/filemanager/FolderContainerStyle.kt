package com.ripple.filemanager

enum class FolderContainerStyle(val label: String) {
    TONAL_SURFACE("Tonal Surface"),
    FOLDER_TAB("Folder Tab"),
    FROSTED_GLASS("Frosted Glass"),
    DARK_TINTED("Dark-Tinted"),
    SPLIT_HEADER("Split Header"),
    STORAGE_GAUGE("Storage Gauge"),
    STACKED_PAPER("Stacked Paper"),
    SQUIRCLE_MATRIX("Squircle Matrix");

    companion object {
        fun fromString(name: String?): FolderContainerStyle {
            if (name.isNullOrBlank()) return TONAL_SURFACE
            return when (name) {
                "TONAL_SURFACE", "BLURRED", "MINIMAL", "FULL_GLOW" -> TONAL_SURFACE
                "FOLDER_TAB" -> FOLDER_TAB
                "FROSTED_GLASS" -> FROSTED_GLASS
                "DARK_TINTED" -> DARK_TINTED
                "SPLIT_HEADER" -> SPLIT_HEADER
                "STORAGE_GAUGE" -> STORAGE_GAUGE
                "STACKED_PAPER" -> STACKED_PAPER
                "SQUIRCLE_MATRIX" -> SQUIRCLE_MATRIX
                else -> runCatching { valueOf(name) }.getOrDefault(TONAL_SURFACE)
            }
        }
    }
}
