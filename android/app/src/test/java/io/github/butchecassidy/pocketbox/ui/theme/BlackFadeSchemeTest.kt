// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import io.github.butchecassidy.pocketbox.ui.theme.color.SchemeFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackFadeSchemeTest {
    private val seed = 0xFFE07A3F.toInt()
    private val scheme = SchemeFactory.dark(seed, amoled = false)
    private val black = SchemeFactory.dark(seed, amoled = true)

    @Test
    fun fullFadeMakesBackgroundAndSurfacesBlack() {
        val faded = scheme.blendTowards(black, 1f)
        assertEquals(Color.Black, faded.background)
        assertEquals(Color.Black, faded.surface)
        assertEquals(Color.Black, faded.surfaceDim)
        assertEquals(Color.Black, faded.surfaceContainerLowest)
    }

    @Test
    fun noFadeKeepsTheScheme() {
        val same = scheme.blendTowards(black, 0f)
        assertEquals(scheme, same)
    }

    @Test
    fun halfFadeLandsBetweenTheTwoColours() {
        val half = scheme.blendTowards(black, 0.5f).surface
        assertEquals(lerp(scheme.surface, Color.Black, 0.5f), half)
        assertTrue(half.red < scheme.surface.red)
        assertTrue(half.red > 0f)
    }

    @Test
    fun darkTextAndAccentRolesAreLeftAlone() {
        val faded = scheme.blendTowards(black, 1f)
        assertEquals(scheme.onSurface, faded.onSurface)
        assertEquals(scheme.onSurfaceVariant, faded.onSurfaceVariant)
        assertEquals(scheme.primary, faded.primary)
    }

    @Test
    fun lightThemeTextTurnsLightOnBlack() {
        val faded = SchemeFactory.light(seed).blendTowards(black, 1f)
        assertEquals(black.onSurface, faded.onSurface)
        assertTrue(faded.onSurface.luminance() > 0.5f)
    }
}
