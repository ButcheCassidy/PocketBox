// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import io.github.butchecassidy.pocketbox.domain.model.UpsampleRate

/** What the up-sampling switch did to the current song, for the Audio quality panel. */
sealed interface OutputRateStatus {
    /** The switch is off: the song goes to Android at its own rate, untouched by Pocket Box. */
    data object Off : OutputRateStatus

    /** Bit-perfect USB output is on, and it always wins. */
    data object OverriddenByBitPerfect : OutputRateStatus

    /** The song is already at the chosen rate, so nothing was converted. */
    data class NotNeeded(val rateHz: Int) : OutputRateStatus

    /** Pocket Box converted the song from [fromHz] to [toHz] before Android got it. */
    data class Converted(val fromHz: Int, val toHz: Int) : OutputRateStatus

    /** Set, but Android hasn't opened the output yet (nothing playing), or the source rate is unknown. */
    data class Pending(val targetHz: Int) : OutputRateStatus

    companion object {
        /** Reports only what's known: a conversion counts once the opened output runs at the target. */
        fun of(enabled: Boolean, rate: UpsampleRate, bitPerfect: Boolean, sourceRateHz: Int?, appRateHz: Int?): OutputRateStatus {
            if (!enabled) return Off
            if (bitPerfect) return OverriddenByBitPerfect
            val target = rate.hz
            if (sourceRateHz == null || appRateHz == null) return Pending(target)
            if (sourceRateHz == target) return NotNeeded(target)
            return if (appRateHz == target) Converted(sourceRateHz, target) else Pending(target)
        }
    }
}
