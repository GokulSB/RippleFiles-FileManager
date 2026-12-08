package com.ripple.filemanager.ui.expressive

import com.ripple.filemanager.IconShapeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderIconShapeTest {

    @Test
    fun folderIconShape_startsWithMatchIconDefault() {
        val values = FolderIconShape.values()
        assertEquals(FolderIconShape.MATCH_ICON, values.first())
        assertTrue(values.contains(FolderIconShape.COOKIE))
        assertTrue(values.contains(FolderIconShape.SPHERE))
        assertTrue(values.contains(FolderIconShape.RANDOM))
    }

    @Test
    fun iconShapeType_fromStringAndFixedShapes() {
        assertEquals(IconShapeType.CIRCLE, IconShapeType.fromString("CIRCLE"))
        assertEquals(IconShapeType.IOS, IconShapeType.fromString("SQUIRCLE"))
        assertEquals(IconShapeType.COOKIE, IconShapeType.fromString("UNKNOWN"))
        assertTrue(IconShapeType.fixedShapes.containsAll(
            listOf(
                IconShapeType.COOKIE,
                IconShapeType.CIRCLE,
                IconShapeType.SQUARE,
                IconShapeType.ROUNDED_SQUARE,
                IconShapeType.IOS,
                IconShapeType.ONE_UI
            )
        ))
    }
}
