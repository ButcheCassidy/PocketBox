// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Stereo spatializer: mid/side tone and width filters with one strength control.
 *
 * Pure Kotlin, no Android or Java audio. Filters are RBJ Audio EQ Cookbook biquads (Q form).
 * Strength 0 is bit-exact: once the strength has settled at 0 the buffer is not touched.
 * Changes ramp over 50 ms and coefficients refresh every 32 frames, so there are no clicks.
 * The tables and gains are in docs/superpowers/specs/Spatializer_Engine_Spec.md.
 *
 * Not thread-safe except for [setStrength], which may be called from any thread. [process]
 * and [reset] must run on the audio thread.
 */
class SpatializerEngine(private val sampleRateHz: Int) {
    private val toneM = Array(TONE_FILTERS) { Biquad() }
    private val toneS = Array(TONE_FILTERS) { Biquad() }
    private val sideS = Array(SIDE_FILTERS) { Biquad() }

    @Volatile
    private var targetStrength = 0f

    private var effectiveStrength = 0f
    private var coefficientStrength = -1f
    private var updateCounter = 0
    private var filtersDirty = false
    private var clampCount = 0L
    private val rampStep: Float

    init {
        require(sampleRateHz in MIN_SAMPLE_RATE_HZ..MAX_SAMPLE_RATE_HZ) {
            "sample rate $sampleRateHz Hz is outside $MIN_SAMPLE_RATE_HZ..$MAX_SAMPLE_RATE_HZ"
        }
        rampStep = (1.0 / (RAMP_SECONDS * sampleRateHz)).toFloat()
    }

    /** Count of samples the +/-1.0 safety clamp has limited. Should stay 0 on real music. */
    val clampedSamples: Long get() = clampCount

    /**
     * Sets the target strength, clamped to 0f..1f. Non-finite values are ignored, leaving the
     * previous target. Safe to call from any thread.
     */
    fun setStrength(value: Float) {
        if (!value.isFinite()) return
        targetStrength = value.coerceIn(0f, 1f)
    }

    /**
     * Processes [frames] interleaved stereo frames in place, starting at index 0 of [buffer].
     * Throws [IllegalArgumentException] if [frames] is negative or does not fit in [buffer].
     */
    fun process(buffer: FloatArray, frames: Int) {
        require(frames >= 0 && frames <= buffer.size / 2) {
            "frames $frames does not fit a stereo buffer of ${buffer.size} samples"
        }
        for (frame in 0 until frames) {
            val i = frame * 2
            val goal = targetStrength
            if (goal != effectiveStrength) effectiveStrength = stepToward(goal)

            if (effectiveStrength == 0f) {
                // Settled off: leave the frame untouched and drop filter memory once.
                if (filtersDirty) {
                    clearFilters()
                    filtersDirty = false
                }
                // Force fresh coefficients on the first active frame after this.
                updateCounter = 0
                continue
            }

            if (updateCounter == 0) updateCoefficients(effectiveStrength)
            updateCounter = (updateCounter + 1) and COEFFICIENT_INTERVAL_MASK
            filtersDirty = true

            var left = buffer[i]
            var right = buffer[i + 1]
            if (!left.isFinite()) left = 0f
            if (!right.isFinite()) right = 0f

            var mid = (left.toDouble() + right.toDouble()) * 0.5
            var side = (left.toDouble() - right.toDouble()) * 0.5
            for (filter in toneM) mid = filter.tick(mid)
            for (filter in toneS) side = filter.tick(side)
            for (filter in sideS) side = filter.tick(side)

            // Trim follows the ramp every frame, so it never steps (a 32-frame step is audible).
            val gain = exp(TRIM_LOG_PER_STRENGTH * effectiveStrength.toDouble())
            buffer[i] = limit((mid + side) * gain).toFloat()
            buffer[i + 1] = limit((mid - side) * gain).toFloat()
        }
    }

    /** Clears filter memory, for example on seek or a new stream. The strength ramp is kept. */
    fun reset() {
        clearFilters()
        filtersDirty = false
    }

    private fun stepToward(goal: Float): Float =
        if (goal > effectiveStrength) {
            min(goal, effectiveStrength + rampStep)
        } else {
            max(goal, effectiveStrength - rampStep)
        }

    private fun limit(sample: Double): Double {
        if (sample > 1.0) {
            clampCount++
            return 1.0
        }
        if (sample < -1.0) {
            clampCount++
            return -1.0
        }
        return sample
    }

    private fun clearFilters() {
        for (filter in toneM) filter.clear()
        for (filter in toneS) filter.clear()
        for (filter in sideS) filter.clear()
    }

    /** Recomputes every filter coefficient for [strength], unless it is unchanged. */
    private fun updateCoefficients(strength: Float) {
        if (strength == coefficientStrength) return
        coefficientStrength = strength
        val s = strength.toDouble()
        val fs = sampleRateHz.toDouble()
        val cap = NYQUIST_FRACTION * fs

        // Tone: gains scale linearly, except the 250 Hz bell (see spec).
        val warmthDb = if (s <= 0.4) s else 0.4 + (s - 0.4) * (0.1 / 0.6)
        val bassDb = 1.0 * s
        val midHighDb = 0.3 * s
        val highDb = 0.5 * s
        setLowShelf(toneM[0], fs, min(100.0, cap), 0.707, bassDb)
        setPeaking(toneM[1], fs, min(250.0, cap), 1.0, warmthDb)
        setPeaking(toneM[2], fs, min(3_200.0, cap), 0.9, midHighDb)
        setHighShelf(toneM[3], fs, min(10_000.0, cap), 0.707, highDb)
        setLowShelf(toneS[0], fs, min(100.0, cap), 0.707, bassDb)
        setPeaking(toneS[1], fs, min(250.0, cap), 1.0, warmthDb)
        setPeaking(toneS[2], fs, min(3_200.0, cap), 0.9, midHighDb)
        setHighShelf(toneS[3], fs, min(10_000.0, cap), 0.707, highDb)

        // Side only: width and speaker feel.
        setHighShelf(sideS[0], fs, min(200.0, cap), 0.6, 4.0 * s)
        setHighShelf(sideS[1], fs, min(4_000.0, cap), 0.6, 2.0 * s)
        setPeaking(sideS[2], fs, min(450.0, cap), 0.7, 1.5 * s)
    }

    companion object {
        /** The default strength. */
        const val STANDARD_STRENGTH = 0.4f

        private const val TONE_FILTERS = 4
        private const val SIDE_FILTERS = 3
        private const val MIN_SAMPLE_RATE_HZ = 8_000
        private const val MAX_SAMPLE_RATE_HZ = 384_000
        private const val RAMP_SECONDS = 0.05
        private const val COEFFICIENT_INTERVAL_MASK = 31
        private const val NYQUIST_FRACTION = 0.45
    }
}

/** RBJ low shelf, Q form. */
private fun setLowShelf(filter: Biquad, fs: Double, freq: Double, q: Double, gainDb: Double) {
    val a = 10.0.pow(gainDb / 40.0)
    val w0 = 2.0 * PI * freq / fs
    val cs = cos(w0)
    val alpha = sin(w0) / (2.0 * q)
    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
    filter.setCoefficients(
        b0 = a * ((a + 1) - (a - 1) * cs + twoSqrtAAlpha),
        b1 = 2.0 * a * ((a - 1) - (a + 1) * cs),
        b2 = a * ((a + 1) - (a - 1) * cs - twoSqrtAAlpha),
        a0 = (a + 1) + (a - 1) * cs + twoSqrtAAlpha,
        a1 = -2.0 * ((a - 1) + (a + 1) * cs),
        a2 = (a + 1) + (a - 1) * cs - twoSqrtAAlpha,
    )
}

/** RBJ high shelf, Q form. */
private fun setHighShelf(filter: Biquad, fs: Double, freq: Double, q: Double, gainDb: Double) {
    val a = 10.0.pow(gainDb / 40.0)
    val w0 = 2.0 * PI * freq / fs
    val cs = cos(w0)
    val alpha = sin(w0) / (2.0 * q)
    val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha
    filter.setCoefficients(
        b0 = a * ((a + 1) + (a - 1) * cs + twoSqrtAAlpha),
        b1 = -2.0 * a * ((a - 1) + (a + 1) * cs),
        b2 = a * ((a + 1) + (a - 1) * cs - twoSqrtAAlpha),
        a0 = (a + 1) - (a - 1) * cs + twoSqrtAAlpha,
        a1 = 2.0 * ((a - 1) - (a + 1) * cs),
        a2 = (a + 1) - (a - 1) * cs - twoSqrtAAlpha,
    )
}

/** RBJ peaking (bell) filter, Q form. */
private fun setPeaking(filter: Biquad, fs: Double, freq: Double, q: Double, gainDb: Double) {
    val a = 10.0.pow(gainDb / 40.0)
    val w0 = 2.0 * PI * freq / fs
    val cs = cos(w0)
    val alpha = sin(w0) / (2.0 * q)
    filter.setCoefficients(
        b0 = 1.0 + alpha * a,
        b1 = -2.0 * cs,
        b2 = 1.0 - alpha * a,
        a0 = 1.0 + alpha / a,
        a1 = -2.0 * cs,
        a2 = 1.0 - alpha / a,
    )
}

private const val FLUSH_THRESHOLD = 1e-30

/** Trim is -6.5 dB at strength 1.0, so the gain is exp(this * strength). */
private val TRIM_LOG_PER_STRENGTH = -6.5 * ln(10.0) / 20.0

/** Transposed direct form II biquad with Double state. Coefficients are normalised by a0. */
private class Biquad {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private var z1 = 0.0
    private var z2 = 0.0

    fun tick(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        // Both states are cleared together: clearing one alone can leave a 1e-30 tail that never decays.
        if (abs(z1) < FLUSH_THRESHOLD && abs(z2) < FLUSH_THRESHOLD) {
            z1 = 0.0
            z2 = 0.0
        }
        return y
    }

    fun clear() {
        z1 = 0.0
        z2 = 0.0
    }

    fun setCoefficients(b0: Double, b1: Double, b2: Double, a0: Double, a1: Double, a2: Double) {
        this.b0 = b0 / a0
        this.b1 = b1 / a0
        this.b2 = b2 / a0
        this.a1 = a1 / a0
        this.a2 = a2 / a0
    }
}
