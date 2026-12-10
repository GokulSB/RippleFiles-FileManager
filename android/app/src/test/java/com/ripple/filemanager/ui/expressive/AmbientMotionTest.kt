package com.ripple.filemanager.ui.expressive

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AmbientMotionTest {

    @Test
    fun ambientMotionSession_picksStableStylePerSeedAndSupportsRestrictedPool() {
        val styleA1 = AmbientMotionSession.pickStyle("header_trash")
        val styleA2 = AmbientMotionSession.pickStyle("header_trash")
        assertEquals(styleA1, styleA2)

        val limitedPool = listOf(AmbientMotionStyle.CIRCLE_SPIN, AmbientMotionStyle.SQUARE_BOUNCE)
        val picked = AmbientMotionSession.pickStyle("onboarding_test", limitedPool)
        assertTrue(picked in limitedPool)
    }
}
