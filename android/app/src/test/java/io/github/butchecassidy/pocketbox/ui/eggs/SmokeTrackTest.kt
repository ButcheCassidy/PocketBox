// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class SmokeTrackTest {
    @Test
    fun emberRestsAtIdleAtTheStartOfTheCycle() {
        assertEquals(EMBER_IDLE, emberGlow(0L), 1e-6f)
    }

    @Test
    fun emberIsFullyLitThroughTheHold() {
        assertEquals(1f, emberGlow(2_400L), 1e-6f)
        assertEquals(1f, emberGlow(3_000L), 1e-6f)
    }

    @Test
    fun emberIsBackNearIdleAtTheEndOfTheCycle() {
        assertTrue(abs(emberGlow(5_999L) - EMBER_IDLE) <= 0.01f)
    }

    @Test
    fun emberRepeatsEveryCycle() {
        for (t in listOf(0L, 1_234L, 4_321L)) {
            assertEquals(emberGlow(t), emberGlow(t + EMBER_CYCLE_MS), 1e-6f)
        }
    }

    @Test
    fun emberStaysWithinIdleAndFullAcrossOneCycle() {
        var t = 0L
        while (t < EMBER_CYCLE_MS) {
            val glow = emberGlow(t)
            assertTrue("glow $glow at $t ms", glow >= EMBER_IDLE - 1e-6f && glow <= 1f + 1e-6f)
            t += 100L
        }
    }

    @Test
    fun smokeCountFollowsTheProfile() {
        assertEquals(14, smokeParticleCount(PrismProfile(120, 1f, 1f, true)))
        assertEquals(7, smokeParticleCount(PrismProfile(60, 0.5f, 0.5f, true)))
        assertEquals(1, smokeParticleCount(PrismProfile(60, 0f, 0.5f, true)))
        assertEquals(3, smokeParticleCount(PrismProfile(120, 1f, 1f, false)))
    }
}
