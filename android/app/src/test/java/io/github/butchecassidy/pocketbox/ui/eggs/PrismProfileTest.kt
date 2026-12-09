// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** The prism's power and motion profiles: normal, Low Power, and reduce motion (a static frame). */
class PrismProfileTest {

    @Test
    fun normalPowerRunsAt120FpsFullSize() {
        assertEquals(PrismProfile(120, 1f, 1f, true), prismProfileFor(powerSave = false, reduceMotion = false))
    }

    @Test
    fun lowPowerRunsAt60FpsHalfSize() {
        assertEquals(PrismProfile(60, 0.5f, 0.5f, true), prismProfileFor(powerSave = true, reduceMotion = false))
    }

    @Test
    fun reduceMotionDrawsAStaticFrameOnNormalPower() {
        assertFalse(prismProfileFor(powerSave = false, reduceMotion = true).animate)
    }

    @Test
    fun reduceMotionDrawsAStaticFrameOnLowPower() {
        assertFalse(prismProfileFor(powerSave = true, reduceMotion = true).animate)
    }
}
