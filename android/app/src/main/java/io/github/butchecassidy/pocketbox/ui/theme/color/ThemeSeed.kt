// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.theme.color

import io.github.butchecassidy.pocketbox.domain.model.ColorSource

/** Where the theme's colours come from once the user's choice and the current album art are known. */
sealed interface ThemeSeed {
    /** Material You (the wallpaper colours). */
    data object Dynamic : ThemeSeed

    /** A tonal scheme built from one colour. */
    data class Seed(val argb: Int) : ThemeSeed

    /** Plain greys: used when album-art colours are on but there is no usable cover. */
    data object Neutral : ThemeSeed

    companion object {
        /**
         * Below this CAM16 chroma a colour is effectively grey, and its hue is noise (a black, white,
         * grey or near-empty cover). Building a colourful scheme from that hue gives the odd colours
         * users reported, so such covers use [Neutral] instead.
         */
        const val MIN_ART_CHROMA = 5.0

        /**
         * Album-art colours fall back to [Neutral] when there is no cover, the cover can't be read
         * (empty or corrupt bytes), or it has no real colour. They never fall back to the custom
         * colour, which belongs to the "custom" choice only.
         */
        fun resolve(source: ColorSource, customSeed: Int, artSeed: Int?): ThemeSeed = when (source) {
            ColorSource.DYNAMIC -> Dynamic
            ColorSource.CUSTOM -> Seed(customSeed)
            ColorSource.ALBUM_ART -> artSeed?.takeIf(::isColourful)?.let(::Seed) ?: Neutral
        }

        /** True when [argb] is opaque enough and has enough chroma to carry a hue. */
        fun isColourful(argb: Int): Boolean {
            if ((argb ushr 24) < MIN_ALPHA) return false
            return Hct.fromArgb(argb or OPAQUE).second >= MIN_ART_CHROMA
        }

        private const val MIN_ALPHA = 0x80
        private const val OPAQUE = 0xFF000000.toInt()
    }
}
