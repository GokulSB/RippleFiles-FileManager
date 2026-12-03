package com.ripple.filemanager.ui.expressive

import com.ripple.filemanager.FileItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files

class FolderStatsAndFormattingTest {

    @Test
    fun formatFileSize_formatsUnitsAccurately() {
        assertEquals("0 B", formatFileSize(0L))
        assertEquals("512.0 B", formatFileSize(512L))
        assertEquals("2.0 KB", formatFileSize(2048L))
        assertEquals("1.5 MB", formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatFolderStats_countsFilesAndSubfoldersSeparately() {
        val tempDir = Files.createTempDirectory("ripple_folder_stats_test").toFile()
        try {
            val fileA = java.io.File(tempDir, "notes.txt").apply { writeText("hello") }
            java.io.File(tempDir, ".hidden_file").apply { writeText("secret") }
            val subDir = java.io.File(tempDir, "SubFolder").apply { mkdir() }
            java.io.File(subDir, "nested.bin").apply { writeBytes(ByteArray(100)) }

            val item = FileItem(
                id = 1,
                path = tempDir.absolutePath,
                name = tempDir.name,
                type = "folder",
                kind = "dir",
                size = "folder",
                changed = "",
                owner = "local"
            )

            val stats = formatFolderStats(item)
            assertEquals(1, stats.filesCount)
            assertEquals(1, stats.foldersCount)
            assertEquals(fileA.length() + 100L, stats.sizeBytes)
            assertEquals("1 file, 1 folder", stats.countsLabel)
            assertEquals("105.0 B", stats.sizeLabel)
            assertEquals("1 file, 1 folder · 105.0 B", stats.combinedLabel)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
