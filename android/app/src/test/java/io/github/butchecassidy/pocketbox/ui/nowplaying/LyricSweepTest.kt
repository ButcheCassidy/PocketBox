// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.nowplaying

import io.github.butchecassidy.pocketbox.domain.model.LyricLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LyricSweepTest {
    private val lines = listOf(
        LyricLine(1_000L, "one"),
        LyricLine(4_000L, "two"),
        LyricLine(9_000L, "three"),
    )

    @Test
    fun sweepFractionRampsAcrossTheWord() {
        assertEquals(0f, sweepFraction(1_000L, 2_000L, 1_000L), 0f)
        assertEquals(0.5f, sweepFraction(1_000L, 2_000L, 1_500L), 0f)
        assertEquals(1f, sweepFraction(1_000L, 2_000L, 2_500L), 0f)
    }

    @Test
    fun sweepFractionHandlesZeroLengthWord() {
        assertEquals(0f, sweepFraction(1_000L, 1_000L, 999L), 0f)
        assertEquals(1f, sweepFraction(1_000L, 1_000L, 1_000L), 0f)
    }

    @Test
    fun lineEndIsNextLineStartForMiddleLines() {
        assertEquals(4_000L, lineEndMs(lines, 0, 20_000L))
        assertEquals(9_000L, lineEndMs(lines, 1, 20_000L))
    }

    @Test
    fun lastLineEndsAtDuration() {
        assertEquals(20_000L, lineEndMs(lines, 2, 20_000L))
    }

    @Test
    fun lastLineFallsBackWhenDurationUnknown() {
        assertEquals(9_000L + LAST_LINE_FALLBACK_MS, lineEndMs(lines, 2, 0L))
        assertEquals(5_000L, LAST_LINE_FALLBACK_MS)
    }

    @Test
    fun liftRisesThenReturnsToRest() {
        assertEquals(0f, liftFraction(0f), 0.001f)
        assertTrue(liftFraction(0.5f) > 0.9f)
        assertEquals(0f, liftFraction(1f), 0.05f)
    }

    @Test
    fun liftAndSettleConstantsMatchSpec() {
        assertEquals(2.5f, LIFT_DP, 0f)
        assertEquals(1f, SETTLE_DP, 0f)
    }
}
