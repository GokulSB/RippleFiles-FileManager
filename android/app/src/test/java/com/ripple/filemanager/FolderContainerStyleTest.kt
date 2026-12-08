package com.ripple.filemanager

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderContainerStyleTest {

    @Test
    fun folderContainerStyle_defaultsAndMigratesToTonalSurface() {
        assertEquals(FolderContainerStyle.TONAL_SURFACE, FolderContainerStyle.entries.first())
        assertEquals(FolderContainerStyle.TONAL_SURFACE, FolderContainerStyle.fromString(null))
        assertEquals(FolderContainerStyle.TONAL_SURFACE, FolderContainerStyle.fromString(""))
        assertEquals(FolderContainerStyle.TONAL_SURFACE, FolderContainerStyle.fromString("BLURRED"))
        assertEquals(FolderContainerStyle.TONAL_SURFACE, FolderContainerStyle.fromString("MINIMAL"))
        assertEquals(FolderContainerStyle.TONAL_SURFACE, FolderContainerStyle.fromString("FULL_GLOW"))
        assertEquals(FolderContainerStyle.TONAL_SURFACE, FolderContainerStyle.fromString("TONAL_SURFACE"))
        assertEquals(FolderContainerStyle.FOLDER_TAB, FolderContainerStyle.fromString("FOLDER_TAB"))
        assertEquals(FolderContainerStyle.FROSTED_GLASS, FolderContainerStyle.fromString("FROSTED_GLASS"))
        assertEquals(FolderContainerStyle.DARK_TINTED, FolderContainerStyle.fromString("DARK_TINTED"))
        assertEquals(FolderContainerStyle.SPLIT_HEADER, FolderContainerStyle.fromString("SPLIT_HEADER"))
        assertEquals(FolderContainerStyle.STORAGE_GAUGE, FolderContainerStyle.fromString("STORAGE_GAUGE"))
        assertEquals(FolderContainerStyle.STACKED_PAPER, FolderContainerStyle.fromString("STACKED_PAPER"))
        assertEquals(FolderContainerStyle.SQUIRCLE_MATRIX, FolderContainerStyle.fromString("SQUIRCLE_MATRIX"))
    }
}
