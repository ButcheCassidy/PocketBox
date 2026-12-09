// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Strict 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import io.github.butchecassidy.pocketbox.ui.theme.color.SchemeFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BlackFadeSchemeTest {
    private val scheme = SchemeFactory.dark(0xFFE07A3F.toInt(), amoled = false)

    @Test
    fun fullFadeMakesBackgroundAndSurfacesBlack() {
        val faded = scheme.fadedToBlack(1f)
        assertEquals(Color.Black, faded.background)
        assertEquals(Color.Black, faded.surface)
        assertEquals(Color.Black, faded.surfaceDim)
        assertEquals(Color.Black, faded.surfaceContainerLowest)
        assertEquals(Color.Black, faded.surfaceContainerHighest)
    }

    @Test
    fun noFadeKeepsTheScheme() {
        val same = scheme.fadedToBlack(0f)
        assertEquals(scheme.surface, same.surface)
        assertEquals(scheme.background, same.background)
        assertEquals(scheme.surfaceContainer, same.surfaceContainer)
    }

    @Test
    fun halfFadeLandsBetweenTheTwoColours() {
        val half = scheme.fadedToBlack(0.5f).surface
        assertEquals(lerp(scheme.surface, Color.Black, 0.5f), half)
        assertTrue(half.red < scheme.surface.red)
        assertTrue(half.red > 0f)
    }

    @Test
    fun textAndAccentRolesAreLeftAlone() {
        val faded = scheme.fadedToBlack(1f)
        assertEquals(scheme.onSurface, faded.onSurface)
        assertEquals(scheme.onSurfaceVariant, faded.onSurfaceVariant)
        assertEquals(scheme.primary, faded.primary)
    }
}
