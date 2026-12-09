// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PrismTrackTest {
    @Test
    fun spectrumHasAtLeastFiveDistinctColours() {
        val stops = spectrumStops()
        assertTrue("only ${stops.size} stops", stops.size >= 5)
        assertEquals(stops.size, stops.toSet().size)
    }

    @Test
    fun spectrumIsStableAcrossCalls() {
        assertEquals(spectrumStops(), spectrumStops())
    }

    @Test
    fun spectrumColourAtEndsMatchTheFirstAndLastStops() {
        assertEquals(spectrumStops().first(), spectrumColorAt(0f))
        assertEquals(spectrumStops().last(), spectrumColorAt(1f))
    }
}
