package com.ripple.filemanager

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchBarStyleTest {

    @Test
    fun searchBarStyle_defaultsAndParsesAllStyles() {
        assertEquals(SearchBarStyle.CLASSIC, SearchBarStyle.entries.first())
        assertEquals(SearchBarStyle.CLASSIC, SearchBarStyle.fromString(null))
        assertEquals(SearchBarStyle.CLASSIC, SearchBarStyle.fromString(""))
        assertEquals(SearchBarStyle.CLASSIC, SearchBarStyle.fromString("UNKNOWN"))
        assertEquals(SearchBarStyle.SPLIT_AI_ORB, SearchBarStyle.fromString("SPLIT_AI_ORB"))
        assertEquals(SearchBarStyle.SQUIRCLE_SCOPE, SearchBarStyle.fromString("SQUIRCLE_SCOPE"))
        assertEquals(SearchBarStyle.FROSTED_GLOW, SearchBarStyle.fromString("FROSTED_GLOW"))
        assertEquals(SearchBarStyle.DUAL_ACTION_ASK_AI, SearchBarStyle.fromString("DUAL_ACTION_ASK_AI"))
    }
}
