package com.ripple.filemanager

enum class FolderContainerStyle(val label: String) {
    BLURRED("Blurred"),
    FROSTED_GLASS("Frosted"),
    FOLDER_TAB("Folder Tab"),
    FULL_GLOW("Full Glow"),
    MINIMAL("Minimal");

    companion object {
        fun fromString(name: String?): FolderContainerStyle {
            if (name.isNullOrBlank()) return BLURRED
            return try {
                valueOf(name)
            } catch (_: Exception) {
                BLURRED
            }
        }
    }
}
