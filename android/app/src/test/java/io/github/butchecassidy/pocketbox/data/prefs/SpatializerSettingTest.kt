// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.data.prefs

import io.github.butchecassidy.pocketbox.domain.audio.SpatializerEngine
import io.github.butchecassidy.pocketbox.domain.model.UserSettings
import io.github.butchecassidy.pocketbox.domain.model.sanitizeSpatializerStrength
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SpatializerSettingTest {
    @Test
    fun missingOrNonFiniteStrengthIsStandard() {
        assertEquals(0.4f, sanitizeSpatializerStrength(null), 0f)
        assertEquals(0.4f, sanitizeSpatializerStrength(Float.NaN), 0f)
        assertEquals(0.4f, sanitizeSpatializerStrength(Float.POSITIVE_INFINITY), 0f)
    }

    @Test
    fun strengthIsClampedToRange() {
        assertEquals(1f, sanitizeSpatializerStrength(5f), 0f)
        assertEquals(0f, sanitizeSpatializerStrength(-1f), 0f)
        assertEquals(0.7f, sanitizeSpatializerStrength(0.7f), 0f)
    }

    @Test
    fun defaultsAreOffAndStandard() {
        val settings = UserSettings()
        assertFalse(settings.spatializerEnabled)
        assertEquals(0.4f, settings.spatializerStrength, 0f)
        assertEquals(SpatializerEngine.STANDARD_STRENGTH, settings.spatializerStrength, 0f)
    }
}
