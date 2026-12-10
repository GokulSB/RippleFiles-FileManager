package com.ripple.filemanager

import com.ripple.filemanager.ui.expressive.computeCategoryUsageFraction
import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryCardStyleTest {

    @Test
    fun categoryCardStyle_defaultsAndParsesAllVariants() {
        assertEquals(CategoryCardStyle.CLASSIC, CategoryCardStyle.entries.first())
        assertEquals(CategoryCardStyle.CLASSIC, CategoryCardStyle.fromString(null))
        assertEquals(CategoryCardStyle.CLASSIC, CategoryCardStyle.fromString(""))
        assertEquals(CategoryCardStyle.CLASSIC, CategoryCardStyle.fromString("UNKNOWN"))

        assertEquals(CategoryCardStyle.FOLDER_TAB, CategoryCardStyle.fromString("FOLDER_TAB"))
        assertEquals(CategoryCardStyle.BLOB_BADGE, CategoryCardStyle.fromString("BLOB_BADGE"))
        assertEquals(CategoryCardStyle.WATERMARK, CategoryCardStyle.fromString("WATERMARK"))
        assertEquals(CategoryCardStyle.USAGE_METER, CategoryCardStyle.fromString("USAGE_METER"))
        assertEquals(CategoryCardStyle.STICKER, CategoryCardStyle.fromString("STICKER"))

        assertEquals(CategoryCardStyle.FOLDER_TAB, CategoryCardStyle.fromString("FolderTab"))
        assertEquals(CategoryCardStyle.BLOB_BADGE, CategoryCardStyle.fromString("BlobBadge"))
        assertEquals(CategoryCardStyle.WATERMARK, CategoryCardStyle.fromString("Watermark"))
        assertEquals(CategoryCardStyle.USAGE_METER, CategoryCardStyle.fromString("UsageMeter"))
        assertEquals(CategoryCardStyle.STICKER, CategoryCardStyle.fromString("Sticker"))
    }

    @Test
    fun computeCategoryUsageFraction_clampsWithinZeroToOne() {
        assertEquals(0f, computeCategoryUsageFraction(100L, 0L), 0.0001f)
        assertEquals(0f, computeCategoryUsageFraction(-5L, 1000L), 0.0001f)
        assertEquals(0.25f, computeCategoryUsageFraction(250L, 1000L), 0.0001f)
        assertEquals(1f, computeCategoryUsageFraction(2000L, 1000L), 0.0001f)
    }
}
