// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.nowplaying

import io.github.butchecassidy.pocketbox.domain.model.LyricLine
import kotlin.math.sin

/** How far a word lifts off the line while it is being sung, in dp. */
const val LIFT_DP = 2.5f

/** How far a word settles below its rest position once it has been sung, in dp. */
const val SETTLE_DP = 1f

/** Last line of a track with unknown duration is treated as lasting this long. */
const val LAST_LINE_FALLBACK_MS = 5_000L

/** Progress of a word's sweep, 0f before [startMs], 1f at or after [endMs]. A zero-length word snaps at [startMs]. */
fun sweepFraction(startMs: Long, endMs: Long, positionMs: Long): Float {
    if (endMs <= startMs) return if (positionMs >= startMs) 1f else 0f
    val raw = (positionMs - startMs).toFloat() / (endMs - startMs).toFloat()
    return raw.coerceIn(0f, 1f)
}

/**
 * When line [index] stops being sung: the next line's start, or [durationMs] for the last line.
 * With unknown duration (0 or less) the last line lasts [LAST_LINE_FALLBACK_MS].
 */
fun lineEndMs(lines: List<LyricLine>, index: Int, durationMs: Long): Long {
    if (index + 1 < lines.size) return lines[index + 1].timeMs
    return if (durationMs > 0L) durationMs else lines[index].timeMs + LAST_LINE_FALLBACK_MS
}

/** Lift bell for a word: rises across its sweep and returns to 0f once the sweep has passed. */
fun liftFraction(sweep: Float): Float {
    val clamped = sweep.coerceIn(0f, 1f)
    return sin(Math.PI.toFloat() * clamped).coerceAtLeast(0f)
}
