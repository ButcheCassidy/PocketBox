// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import org.junit.Assert.assertEquals
import org.junit.Test

class ZebraTrackTest {
    @Test
    fun noStripesForEmptyOrNegativeWidth() {
        assertEquals(0, zebraStripeCount(0f, 8f))
        assertEquals(0, zebraStripeCount(-5f, 8f))
    }

    @Test
    fun stripesAreWholePitchesOfThePlayedWidth() {
        assertEquals(3, zebraStripeCount(25f, 8f))
        assertEquals(12, zebraStripeCount(96f, 8f))
    }

    @Test
    fun narrowerThanOnePitchGivesNoStripes() {
        assertEquals(0, zebraStripeCount(7.9f, 8f))
    }

    @Test
    fun invalidPitchGivesNoStripes() {
        assertEquals(0, zebraStripeCount(100f, 0f))
    }
}
