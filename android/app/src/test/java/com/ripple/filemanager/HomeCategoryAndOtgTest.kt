package com.ripple.filemanager

import com.ripple.filemanager.data.StorageUtils
import com.ripple.filemanager.ui.expressive.StorageInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeCategoryAndOtgTest {

    @Test
    fun storageCardMetric_parsesAndDefaults() {
        assertEquals(StorageCardMetric.FREE, StorageCardMetric.fromString(null))
        assertEquals(StorageCardMetric.FREE, StorageCardMetric.fromString("INVALID"))
        assertEquals(StorageCardMetric.USED, StorageCardMetric.fromString("USED"))
        assertEquals(StorageCardMetric.FREE, StorageCardMetric.fromString("FREE"))
    }

    @Test
    fun storageInfo_primaryTextSwitchesBetweenFreeAndUsed() {
        val freeInfo = StorageInfo(
            freeGb = 180.0f,
            usedGb = 76.0f,
            totalGb = 256.0f,
            segments = emptyList(),
            showUsedAsPrimary = false
        )
        assertEquals(180.0f, freeInfo.primaryGb, 0.01f)
        assertEquals("GB free", freeInfo.primaryChipLabel)

        val usedInfo = freeInfo.copy(showUsedAsPrimary = true)
        assertEquals(76.0f, usedInfo.primaryGb, 0.01f)
        assertEquals("GB used", usedInfo.primaryChipLabel)
    }

    @Test
    fun homeCategoryLayout_serializeParseAndNormalizePreservesOrderAndMissingDefaults() {
        val custom = listOf(
            HomeCategoryLayoutItem("audio", HomeCategorySize.LARGE, true),
            HomeCategoryLayoutItem("images", HomeCategorySize.SMALL, false)
        )
        val serialized = HomeCategoryLayoutDefaults.serialize(custom)
        val parsed = HomeCategoryLayoutDefaults.parse(serialized)

        assertEquals(HomeCategoryLayoutDefaults.defaultItems.size, parsed.size)
        assertEquals("audio", parsed[0].id)
        assertEquals(HomeCategorySize.LARGE, parsed[0].size)
        assertTrue(parsed[0].visible)

        assertEquals("images", parsed[1].id)
        assertEquals(HomeCategorySize.SMALL, parsed[1].size)
        assertFalse(parsed[1].visible)
    }

    @Test
    fun homeCategoryLayout_packRowsPacksVisibleCardsIntoFourColumnRows() {
        val defaultRows = HomeCategoryLayoutDefaults.packRows(HomeCategoryLayoutDefaults.defaultItems)
        assertEquals(3, defaultRows.size)
        assertEquals(listOf("images", "videos"), defaultRows[0].map { it.id })
        assertEquals(listOf("audio", "docs", "apps", "downloads"), defaultRows[1].map { it.id })
        assertEquals(listOf("archives", "large"), defaultRows[2].map { it.id })

        val mixed = listOf(
            HomeCategoryLayoutItem("audio", HomeCategorySize.SMALL, true),
            HomeCategoryLayoutItem("images", HomeCategorySize.LARGE, true),
            HomeCategoryLayoutItem("docs", HomeCategorySize.SMALL, true),
            HomeCategoryLayoutItem("videos", HomeCategorySize.LARGE, false),
            HomeCategoryLayoutItem("apps", HomeCategorySize.LARGE, true)
        )
        val mixedRows = HomeCategoryLayoutDefaults.packRows(mixed)
        assertEquals(2, mixedRows.size)
        assertEquals(listOf("audio", "images", "docs"), mixedRows[0].map { it.id })
        assertEquals(listOf("apps"), mixedRows[1].map { it.id })
    }

    @Test
    fun storageUtils_classifiesAndMatchesOtgVolumes() {
        assertTrue(StorageUtils.classifyOtgVolume("SanDisk USB Drive", "/storage/1A2B-3C4D", hasUsbMassStorage = true, alreadyHasSdCard = false))
        assertFalse(StorageUtils.classifyOtgVolume("SD card", "/storage/9016-4EF8", hasUsbMassStorage = false, alreadyHasSdCard = false))
        assertTrue(StorageUtils.classifyOtgVolume(null, "/storage/9988-7766", hasUsbMassStorage = true, alreadyHasSdCard = false))
        assertTrue(StorageUtils.classifyOtgVolume("Portable Drive", "/storage/AABB-CCDD", hasUsbMassStorage = false, alreadyHasSdCard = true))

        val otg = StorageUtils.ExternalStorageVolume(
            id = "otg_/storage/1A2B-3C4D",
            label = "USB Drive",
            path = "/storage/1A2B-3C4D",
            isOtg = true,
            totalGb = 64f,
            freeGb = 32f
        )
        assertNotNull(StorageUtils.findMatchingOtgVolume("/storage/1A2B-3C4D", listOf(otg)))
        assertNotNull(StorageUtils.findMatchingOtgVolume("/storage/1A2B-3C4D/Movies/clip.mp4", listOf(otg)))
        assertNull(StorageUtils.findMatchingOtgVolume("/storage/emulated/0", listOf(otg)))
        assertEquals(
            "otg_/storage/1A2B-3C4D",
            getStorageIdForLocation("/storage/1A2B-3C4D/Docs", sdCardPath = "/storage/9016-4EF8", otgStorages = listOf(otg))
        )
    }
}
