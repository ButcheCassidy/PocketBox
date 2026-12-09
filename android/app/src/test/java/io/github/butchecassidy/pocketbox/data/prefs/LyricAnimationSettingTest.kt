// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.data.prefs

import io.github.butchecassidy.pocketbox.domain.model.LyricAnimation
import io.github.butchecassidy.pocketbox.domain.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Test

/** The lyric animation setting: unknown stored values fall back to the sweep, and the default is the sweep. */
class LyricAnimationSettingTest {

    @Test
    fun unknownStoredValueFallsBackToSweep() {
        assertEquals(LyricAnimation.SWEEP, parseLyricAnimation("BOGUS"))
        assertEquals(LyricAnimation.SWEEP, parseLyricAnimation(null))
    }

    @Test
    fun storedOffIsRead() {
        assertEquals(LyricAnimation.OFF, parseLyricAnimation("OFF"))
    }

    @Test
    fun defaultIsSweep() {
        assertEquals(LyricAnimation.SWEEP, UserSettings().lyricAnimation)
    }
}
