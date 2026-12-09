// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.eggs

import org.junit.Assert.assertEquals
import org.junit.Test

class EggFadeTest {
    @Test
    fun inactiveEggStaysColour() {
        assertEquals(0f, EggFade.blackTarget(active = false, positionMs = 0, durationMs = 200_000, nextIsPinkFloyd = false), 0f)
        assertEquals(0f, EggFade.blackTarget(active = false, positionMs = 195_000, durationMs = 200_000, nextIsPinkFloyd = false), 0f)
    }

    @Test
    fun activeMidTrackIsBlack() {
        assertEquals(1f, EggFade.blackTarget(active = true, positionMs = 60_000, durationMs = 200_000, nextIsPinkFloyd = false), 0f)
    }

    @Test
    fun unknownDurationNeverFadesOutOnEnd() {
        assertEquals(1f, EggFade.blackTarget(active = true, positionMs = 0, durationMs = 0, nextIsPinkFloyd = false), 0f)
    }

    @Test
    fun fadesOutAtTenSecondsRemaining() {
        assertEquals(0f, EggFade.blackTarget(active = true, positionMs = 190_000, durationMs = 200_000, nextIsPinkFloyd = false), 0f)
    }

    @Test
    fun staysBlackOneMillisecondBeforeLead() {
        assertEquals(1f, EggFade.blackTarget(active = true, positionMs = 189_999, durationMs = 200_000, nextIsPinkFloyd = false), 0f)
    }

    @Test
    fun noFadeOutWhenNextTrackIsPinkFloyd() {
        assertEquals(1f, EggFade.blackTarget(active = true, positionMs = 196_000, durationMs = 200_000, nextIsPinkFloyd = true), 0f)
    }

    @Test
    fun positionPastDurationClampsAndFadesOut() {
        assertEquals(0f, EggFade.blackTarget(active = true, positionMs = 205_000, durationMs = 200_000, nextIsPinkFloyd = false), 0f)
    }
}
