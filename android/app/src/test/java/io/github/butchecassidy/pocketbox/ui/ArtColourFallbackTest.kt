// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui

import androidx.compose.ui.graphics.toArgb
import io.github.butchecassidy.pocketbox.data.Fixtures
import io.github.butchecassidy.pocketbox.data.art.ArtBytes
import io.github.butchecassidy.pocketbox.domain.model.ColorSource
import io.github.butchecassidy.pocketbox.ui.theme.color.ColorUtils
import io.github.butchecassidy.pocketbox.ui.theme.color.SchemeFactory
import io.github.butchecassidy.pocketbox.ui.theme.color.ThemeSeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Albums with no usable cover get neutral colours, never a hue guessed from empty pixels. */
class ArtColourFallbackTest {
    private val custom = 0xFFE07A3F.toInt()

    @Test
    fun `missing art gives the neutral scheme, not the custom colour`() {
        assertEquals(ThemeSeed.Neutral, ThemeSeed.resolve(ColorSource.ALBUM_ART, custom, artSeed = null))
    }

    @Test
    fun `zero-byte and corrupt art are rejected before decoding`() {
        assertFalse(ArtBytes.looksLikeImage(null))
        assertFalse(ArtBytes.looksLikeImage(ByteArray(0)))
        assertFalse(ArtBytes.looksLikeImage(ByteArray(4096)))
        assertFalse(ArtBytes.looksLikeImage(ByteArray(4096) { (it * 31).toByte() }))
        assertFalse(ArtBytes.looksLikeImage(Fixtures.zipLike))
        val png = Fixtures.bytes("cover.png")
        assertTrue(ArtBytes.looksLikeImage(png))
        assertFalse("a cut PNG header is junk", ArtBytes.looksLikeImage(png.copyOf(6)))
        val jpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte()) + ByteArray(32)
        assertTrue(ArtBytes.looksLikeImage(jpeg))
    }

    @Test
    fun `colourless covers fall back to neutral, colourful ones keep their colour`() {
        val greys = listOf(0xFF000000, 0xFFFFFFFF, 0xFF808080, 0xFF101010, 0xFFF0F0F0, 0x00000000).map { it.toInt() }
        for (seed in greys) {
            assertEquals(Integer.toHexString(seed), ThemeSeed.Neutral, ThemeSeed.resolve(ColorSource.ALBUM_ART, custom, seed))
        }
        assertEquals("a transparent colour has no visible hue", ThemeSeed.Neutral, ThemeSeed.resolve(ColorSource.ALBUM_ART, custom, 0x00FF0000))
        // Real covers keep their colour, muted warm ones included (cream, taupe, sepia).
        for (seed in listOf(0xFFD03030, 0xFFE8DCC8, 0xFF6B5B4F, 0xFF7A5C3E).map { it.toInt() }) {
            assertEquals(Integer.toHexString(seed), ThemeSeed.Seed(seed), ThemeSeed.resolve(ColorSource.ALBUM_ART, custom, seed))
        }
    }

    @Test
    fun `custom and Material You choices are unchanged`() {
        assertEquals(ThemeSeed.Seed(custom), ThemeSeed.resolve(ColorSource.CUSTOM, custom, artSeed = null))
        assertEquals(ThemeSeed.Seed(0xFF808080.toInt()), ThemeSeed.resolve(ColorSource.CUSTOM, 0xFF808080.toInt(), artSeed = null))
        assertEquals(ThemeSeed.Dynamic, ThemeSeed.resolve(ColorSource.DYNAMIC, custom, artSeed = 0xFFD03030.toInt()))
    }

    @Test
    fun `neutral schemes are grey and still pass WCAG AA`() {
        val schemes = mapOf(
            "light" to SchemeFactory.neutralLight(),
            "dark" to SchemeFactory.neutralDark(amoled = false),
            "amoled" to SchemeFactory.neutralDark(amoled = true),
        )
        for ((mode, scheme) in schemes) {
            for (colour in listOf(scheme.primary, scheme.primaryContainer, scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surface, scheme.surfaceContainerHighest)) {
                val argb = colour.toArgb()
                val (r, g, b) = Triple(argb shr 16 and 0xFF, argb shr 8 and 0xFF, argb and 0xFF)
                assertTrue("$mode ${Integer.toHexString(argb)} is grey", r == g && g == b)
            }
            val pairs = listOf(
                scheme.onPrimary to scheme.primary,
                scheme.onPrimaryContainer to scheme.primaryContainer,
                scheme.onSurface to scheme.surface,
                scheme.onSurfaceVariant to scheme.surfaceContainerHighest,
                scheme.onError to scheme.error,
            )
            for ((fg, bg) in pairs) {
                val ratio = ColorUtils.contrast(fg.toArgb(), bg.toArgb())
                assertTrue("$mode contrast $ratio", ratio >= 4.5)
            }
        }
    }
}
