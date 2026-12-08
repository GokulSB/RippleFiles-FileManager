package com.ripple.filemanager.data.ai

import com.ripple.filemanager.FileItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OnDeviceAiSearchEngineTest {

    private val now = 1_765_100_000_000L

    private fun item(
        id: Int,
        name: String,
        type: String,
        path: String = "/storage/emulated/0/$name",
        sizeBytes: Long = 1024L,
        lastModified: Long = now
    ) = FileItem(
        id = id,
        path = path,
        name = name,
        type = type,
        kind = type,
        size = "",
        changed = "",
        owner = "",
        sizeBytes = sizeBytes,
        lastModified = lastModified
    )

    @Test
    fun parse_extractsMediaSizeExtensionDateAndFolderIntent() {
        val parsed = OnDeviceAiSearchEngine.parse(
            "Find large .mp4 videos over 50 mb from last week in downloads",
            nowMs = now
        )
        assertTrue(AiTargetCategory.VIDEO in parsed.categories)
        assertTrue("mp4" in parsed.extensions)
        assertEquals(50L * 1024L * 1024L, parsed.minBytes)
        assertEquals("download", parsed.pathHints.firstOrNull())
        assertTrue(parsed.minModifiedMs != null)
    }

    @Test
    fun filterAndRank_matchesImagesVideosFoldersExtensionsAndTypos() {
        val folder = item(1, "Documents", "folder", path = "/storage/emulated/0/Documents", sizeBytes = 0L)
        val photo = item(2, "IMG_vacation_01.jpg", "image", path = "/storage/emulated/0/DCIM/IMG_vacation_01.jpg", sizeBytes = 3_000_000L)
        val clip = item(3, "trip_clip.mp4", "video", path = "/storage/emulated/0/Download/trip_clip.mp4", sizeBytes = 80_000_000L)
        val pdf = item(4, "Resume_2026.pdf", "doc", path = "/storage/emulated/0/Documents/Resume_2026.pdf", sizeBytes = 250_000L)
        val apk = item(5, "app_release.apk", "apk", path = "/storage/emulated/0/Download/app_release.apk", sizeBytes = 15_000_000L)
        val pool = listOf(folder, photo, clip, pdf, apk)

        val folderRes = OnDeviceAiSearchEngine.filterAndRank(
            pool,
            OnDeviceAiSearchEngine.parse("show folders", nowMs = now)
        )
        assertEquals(listOf(folder), folderRes)

        val mediaRes = OnDeviceAiSearchEngine.filterAndRank(
            pool,
            OnDeviceAiSearchEngine.parse("images and videos over 2 mb", nowMs = now)
        )
        assertEquals(listOf(clip, photo).toSet(), mediaRes.toSet())

        val extRes = OnDeviceAiSearchEngine.filterAndRank(
            pool,
            OnDeviceAiSearchEngine.parse("find pdf files", nowMs = now)
        )
        assertEquals(listOf(pdf), extRes)

        val apkRes = OnDeviceAiSearchEngine.filterAndRank(
            pool,
            OnDeviceAiSearchEngine.parse("find apk", nowMs = now)
        )
        assertEquals(listOf(apk), apkRes)

        val typoRes = OnDeviceAiSearchEngine.filterAndRank(
            pool,
            OnDeviceAiSearchEngine.parse("vacaton", nowMs = now)
        )
        assertEquals(listOf(photo), typoRes)
    }

    @Test
    fun parseCommand_routesNavigationMoveAndSearchAccurately() {
        val nav1 = OnDeviceAiSearchEngine.parseCommand("go to donwload folder", nowMs = now)
        assertTrue(nav1 is AiCommandIntent.NavigateToFolder)
        assertEquals("donwload", (nav1 as AiCommandIntent.NavigateToFolder).targetName)

        val nav2 = OnDeviceAiSearchEngine.parseCommand("open dcim", nowMs = now)
        assertTrue(nav2 is AiCommandIntent.NavigateToFolder)
        assertEquals("dcim", (nav2 as AiCommandIntent.NavigateToFolder).targetName)

        val navSection = OnDeviceAiSearchEngine.parseCommand("go to trash", nowMs = now)
        assertTrue(navSection is AiCommandIntent.NavigateToSection)
        assertEquals("trash", (navSection as AiCommandIntent.NavigateToSection).sectionKey)

        val moveAll = OnDeviceAiSearchEngine.parseCommand("move files from downloads to backups", nowMs = now)
        assertTrue(moveAll is AiCommandIntent.MoveFiles)
        moveAll as AiCommandIntent.MoveFiles
        assertEquals("downloads", moveAll.sourceName)
        assertEquals("backups", moveAll.destinationName)
        assertEquals(null, moveAll.fileFilterQuery)

        val moveFiltered = OnDeviceAiSearchEngine.parseCommand("move zip files from downloads to archives", nowMs = now)
        assertTrue(moveFiltered is AiCommandIntent.MoveFiles)
        moveFiltered as AiCommandIntent.MoveFiles
        assertEquals("downloads", moveFiltered.sourceName)
        assertEquals("archives", moveFiltered.destinationName)
        assertTrue("zip" in (moveFiltered.fileFilterQuery?.extensions ?: emptySet()))

        val searchZip = OnDeviceAiSearchEngine.parseCommand("zip files", nowMs = now)
        assertTrue(searchZip is AiCommandIntent.SearchFiles)

        val searchLarge = OnDeviceAiSearchEngine.parseCommand("large files", nowMs = now)
        assertTrue(searchLarge is AiCommandIntent.SearchFiles)

        val searchFolder = OnDeviceAiSearchEngine.parseCommand("download folder", nowMs = now)
        assertTrue(searchFolder is AiCommandIntent.SearchFiles)
    }
}
