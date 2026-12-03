package com.ripple.filemanager.ui.expressive

import com.ripple.filemanager.FileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpressiveFilterHelpersTest {

    private fun sampleItem(
        id: Int,
        name: String,
        type: String,
        kind: String = type,
        sizeBytes: Long = 0L,
        lastModified: Long = 0L
    ) = FileItem(
        id = id,
        path = "/storage/emulated/0/$name",
        name = name,
        type = type,
        kind = kind,
        size = "",
        changed = "",
        owner = "local",
        sizeBytes = sizeBytes,
        lastModified = lastModified
    )

    @Test
    fun extractAvailableExtensions_skipsFoldersAndSortsByFrequency() {
        val files = listOf(
            sampleItem(1, "Folder.zip", "folder"),
            sampleItem(2, "a.pdf", "doc"),
            sampleItem(3, "b.pdf", "doc"),
            sampleItem(4, "c.jpg", "image")
        )
        assertEquals(listOf("pdf" to 2, "jpg" to 1), extractAvailableExtensions(files))
    }

    @Test
    fun matchesAdvancedFileFilters_checksCategorySizeLetterDateAndExtension() {
        val now = 1_750_000_000_000L
        val folder = sampleItem(1, "Documents", "folder", sizeBytes = 0L, lastModified = now)
        val largeDoc = sampleItem(2, "Report.pdf", "doc", sizeBytes = 25L * 1024 * 1024, lastModified = now - 2L * 86_400_000L)
        val tinyImg = sampleItem(3, "2026_thumb.png", "image", sizeBytes = 4096L, lastModified = now - 40L * 86_400_000L)

        // Folders excluded when filtering by size or extension
        assertFalse(matchesAdvancedFileFilters(folder, sizeFilter = FileSizeFilter.TINY, nowMs = now))
        assertFalse(matchesAdvancedFileFilters(folder, selectedExtension = "pdf", nowMs = now))
        assertTrue(matchesAdvancedFileFilters(folder, categoryFilter = "folders", letterFilter = FileLetterFilter.A_F, dateFilter = FileDateFilter.TODAY, nowMs = now))

        // Compound filters
        assertTrue(
            matchesAdvancedFileFilters(
                file = largeDoc,
                categoryFilter = "doc",
                sizeFilter = FileSizeFilter.LARGE,
                letterFilter = FileLetterFilter.M_R,
                dateFilter = FileDateFilter.WEEK,
                selectedExtension = "PDF",
                nowMs = now
            )
        )
        assertFalse(matchesAdvancedFileFilters(largeDoc, categoryFilter = "image", nowMs = now))

        // Numeric start + older date
        assertTrue(
            matchesAdvancedFileFilters(
                file = tinyImg,
                sizeFilter = FileSizeFilter.TINY,
                letterFilter = FileLetterFilter.OTHER,
                dateFilter = FileDateFilter.OLDER,
                nowMs = now
            )
        )
    }

    @Test
    fun countActiveFileFilters_countsOnlyNonDefaultCriteria() {
        assertEquals(0, countActiveFileFilters())
        assertEquals(
            3,
            countActiveFileFilters(
                categoryFilter = "image",
                sizeFilter = FileSizeFilter.MEDIUM,
                letterFilter = FileLetterFilter.ALL,
                dateFilter = FileDateFilter.WEEK,
                selectedExtension = null
            )
        )
    }
}
