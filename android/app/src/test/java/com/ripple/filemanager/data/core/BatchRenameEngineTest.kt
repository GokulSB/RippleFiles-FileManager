package com.ripple.filemanager.data.core

import org.junit.Assert.assertEquals
import org.junit.Test

class BatchRenameEngineTest {

    @Test
    fun patternRename_suffixWithPaddingAndExtension() {
        val result = BatchRenameEngine.previewPatternRename(
            originalNames = listOf("a.jpg", "b.jpg", "c.jpg"),
            baseName = "Vacation",
            extension = "jpg",
            padding = 3,
            startNumber = 1,
            isPrefix = false,
            numberingStyle = "0001"
        )
        assertEquals(
            listOf("Vacation_001.jpg", "Vacation_002.jpg", "Vacation_003.jpg"),
            result
        )
    }

    @Test
    fun patternRename_prefixParenthesizedNoExtension() {
        val result = BatchRenameEngine.previewPatternRename(
            originalNames = listOf("one", "two"),
            baseName = "Note",
            extension = "",
            padding = 0,
            startNumber = 5,
            isPrefix = true,
            numberingStyle = "(1)"
        )
        assertEquals(listOf("(5) Note", "(6) Note"), result)
    }

    @Test
    fun findReplace_literalAndPreserveExtension() {
        val result = BatchRenameEngine.previewFindReplace(
            originalNames = listOf("IMG_2025_01.JPG", "img_2025_02.png"),
            findText = "IMG_",
            replaceText = "Photo_",
            useRegex = false,
            ignoreCase = true,
            preserveExtension = true
        )
        assertEquals(listOf("Photo_2025_01.JPG", "Photo_2025_02.png"), result)
    }

    @Test
    fun findReplace_regexAndInvalidRegexFallback() {
        val valid = BatchRenameEngine.previewFindReplace(
            originalNames = listOf("track-01-mix.mp3", "track-02-mix.mp3"),
            findText = """^track-(\d+)-mix""",
            replaceText = "Song_$1",
            useRegex = true,
            ignoreCase = false,
            preserveExtension = true
        )
        assertEquals(listOf("Song_01.mp3", "Song_02.mp3"), valid)

        // Malformed regex should safely return originals unchanged
        val names = listOf("doc.txt")
        val invalid = BatchRenameEngine.previewFindReplace(
            originalNames = names,
            findText = "[unclosed",
            replaceText = "x",
            useRegex = true,
            ignoreCase = false,
            preserveExtension = true
        )
        assertEquals(names, invalid)
    }

    @Test
    fun prefixSuffix_preservesExtensionCleanly() {
        val result = BatchRenameEngine.previewPrefixSuffix(
            originalNames = listOf("report.pdf", "README"),
            prefix = "2026_",
            suffix = "_final",
            preserveExtension = true
        )
        assertEquals(listOf("2026_report_final.pdf", "2026_README_final"), result)
    }
}
