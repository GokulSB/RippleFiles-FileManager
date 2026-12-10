package com.ripple.filemanager

import com.ripple.filemanager.data.StorageUtils
import com.ripple.filemanager.ui.expressive.StorageInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class StorageCardStyleTest {

    @Test
    fun storageCardStyle_defaultsAndParsesAllVariants() {
        assertEquals(StorageCardStyle.CLASSIC, StorageCardStyle.entries.first())
        assertEquals(StorageCardStyle.CLASSIC, StorageCardStyle.fromString(null))
        assertEquals(StorageCardStyle.CLASSIC, StorageCardStyle.fromString(""))
        assertEquals(StorageCardStyle.CLASSIC, StorageCardStyle.fromString("UNKNOWN"))

        assertEquals(StorageCardStyle.FOLDER_TAB, StorageCardStyle.fromString("FOLDER_TAB"))
        assertEquals(StorageCardStyle.BLOB_BADGE, StorageCardStyle.fromString("BLOB_BADGE"))
        assertEquals(StorageCardStyle.WATERMARK, StorageCardStyle.fromString("WATERMARK"))
        assertEquals(StorageCardStyle.USAGE_METER, StorageCardStyle.fromString("USAGE_METER"))
        assertEquals(StorageCardStyle.STICKER, StorageCardStyle.fromString("STICKER"))

        assertEquals(StorageCardStyle.FOLDER_TAB, StorageCardStyle.fromString("FolderTab"))
        assertEquals(StorageCardStyle.BLOB_BADGE, StorageCardStyle.fromString("BlobBadge"))
        assertEquals(StorageCardStyle.WATERMARK, StorageCardStyle.fromString("Watermark"))
        assertEquals(StorageCardStyle.USAGE_METER, StorageCardStyle.fromString("UsageMeter"))
        assertEquals(StorageCardStyle.STICKER, StorageCardStyle.fromString("Sticker"))
    }

    @Test
    fun bytesToDecimalGb_returns256For256GbDevice() {
        assertEquals(256.0f, StorageUtils.bytesToDecimalGb(256_000_000_000L), 0.001f)
        assertEquals(128.0f, StorageUtils.bytesToDecimalGb(128_000_000_000L), 0.001f)
        assertEquals(0.0f, StorageUtils.bytesToDecimalGb(0L), 0.001f)
        assertEquals(0.0f, StorageUtils.bytesToDecimalGb(-100L), 0.001f)
    }

    @Test
    fun storageInfo_computesFractionAndPercentSafely() {
        val info = StorageInfo(freeGb = 192.0f, usedGb = 64.0f, totalGb = 256.0f, segments = emptyList())
        assertEquals(0.25f, info.usedFraction, 0.0001f)
        assertEquals(25, info.percentUsed)

        val empty = StorageInfo(freeGb = 0f, usedGb = 0f, totalGb = 0f, segments = emptyList())
        assertEquals(0f, empty.usedFraction, 0.0001f)
        assertEquals(0, empty.percentUsed)

        val clamped = StorageInfo(freeGb = 0f, usedGb = 300f, totalGb = 256f, segments = emptyList())
        assertEquals(1f, clamped.usedFraction, 0.0001f)
        assertEquals(100, clamped.percentUsed)
    }
}
