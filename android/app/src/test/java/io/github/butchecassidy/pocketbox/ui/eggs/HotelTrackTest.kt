// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class HotelTrackTest {
    private val width = 300f
    private val amplitude = 6f
    private val wavelength = 40f

    @Test
    fun progressZeroIsAtTheStart() {
        assertEquals(0f, hotelPathPoint(0f, width, amplitude, wavelength).x, 1e-3f)
    }

    @Test
    fun progressOneIsAtTheWidth() {
        assertEquals(width, hotelPathPoint(1f, width, amplitude, wavelength).x, 1e-3f)
    }

    @Test
    fun waveStaysWithinAmplitude() {
        for (i in 0..100) {
            val point = hotelPathPoint(i / 100f, width, amplitude, wavelength)
            assertTrue("y at $i was ${point.y}", abs(point.y) <= amplitude + 1e-3f)
        }
    }
}
