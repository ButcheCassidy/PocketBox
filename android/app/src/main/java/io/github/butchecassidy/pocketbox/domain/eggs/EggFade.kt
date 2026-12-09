// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.eggs

/** Decides whether the Pink Floyd egg wants the app faded to black or back to its colour. */
object EggFade {
    /** Length of every egg fade, in and out. */
    const val FADE_MS = 3_000L

    /** Fade-out starts this long before the track ends, so it completes just before the last seven seconds. */
    const val FADE_OUT_LEAD_MS = 10_000L

    /**
     * 1f (black) or 0f (colour). The composable animates towards this over [FADE_MS].
     * Unknown duration (0 or less) never fades out on the end; the player's end-of-track event handles it.
     * No fade-out when the next track is also Pink Floyd, so the album plays on in black.
     */
    fun blackTarget(active: Boolean, positionMs: Long, durationMs: Long, nextIsPinkFloyd: Boolean): Float {
        if (!active) return 0f
        if (durationMs <= 0L) return 1f
        val remaining = durationMs - positionMs
        if (!nextIsPinkFloyd && remaining <= FADE_OUT_LEAD_MS) return 0f
        return 1f
    }
}
