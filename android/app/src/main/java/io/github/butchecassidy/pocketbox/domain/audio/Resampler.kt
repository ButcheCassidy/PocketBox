// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Band-limited sample-rate converter (polyphase windowed sinc, Kaiser window) for the up-sampling
 * switch. It changes the rate the app hands to Android; it can't add detail the source never
 * had. Pure Kotlin, streaming, interleaved float samples in the range −1..1.
 *
 * The output at frame n is the input reconstructed at time n × in/out. The cut-off sits just below
 * the lower of the two Nyquist frequencies, so up-sampling adds no images and down-sampling no aliases.
 */
class Resampler(val inputRateHz: Int, val outputRateHz: Int, val channels: Int) {
    init {
        require(inputRateHz > 0 && outputRateHz > 0) { "Rates must be positive" }
        require(channels in 1..MAX_CHANNELS) { "Unsupported channel count $channels" }
    }

    private val divisor = gcd(inputRateHz, outputRateHz)

    /** Output steps per input sample (L) and input steps per output sample (M), reduced. */
    private val up = outputRateHz / divisor
    private val down = inputRateHz / divisor

    /** Phases in the coefficient table; very odd rate pairs share the nearest of [MAX_PHASES]. */
    private val phases = min(up, MAX_PHASES)
    private val cutoff = min(1.0, outputRateHz.toDouble() / inputRateHz) * PASSBAND
    private val half = (HALF_TAPS / cutoff).toInt().coerceIn(HALF_TAPS, MAX_HALF_TAPS)
    private val taps = 2 * half
    private val table = buildTable()

    /** Input frames waiting to be used (interleaved), starting [half] − 1 frames before "now". */
    private var buffer = FloatArray(INITIAL_FRAMES * channels)
    private var frames = half - 1 // zero history so the first output lines up with the first input

    /** Position of the next output frame, in 1/[up] input frames from the start of [buffer]. */
    private var position = (half - 1).toLong() * up

    /** Delay the filter adds, in input frames. */
    val latencyFrames: Int get() = half

    /** Upper bound on the output frames [process] can return for [inputFrames] new frames. */
    fun maxOutputFrames(inputFrames: Int): Int =
        (((frames + inputFrames).toLong() * up - position) / down + 2).coerceAtLeast(0).toInt()

    /**
     * Adds [inputFrames] interleaved frames from [input] and writes every output frame that's now
     * fully determined into [output], returning how many frames were written.
     */
    fun process(input: FloatArray, inputFrames: Int, output: FloatArray): Int {
        append(input, inputFrames)
        return drain(output)
    }

    /** At end of stream: pads with silence so the last input samples come out too. */
    fun finish(output: FloatArray): Int {
        append(FloatArray(half * channels), half)
        return drain(output)
    }

    private fun append(input: FloatArray, inputFrames: Int) {
        val needed = (frames + inputFrames) * channels
        if (needed > buffer.size) buffer = buffer.copyOf(maxOf(needed, buffer.size * 2))
        System.arraycopy(input, 0, buffer, frames * channels, inputFrames * channels)
        frames += inputFrames
    }

    private fun drain(output: FloatArray): Int {
        var written = 0
        val capacity = output.size / channels
        while (written < capacity) {
            val base = (position / up).toInt() // the input frame at or just before the output time
            if (base + half >= frames) break // not enough future input yet
            val phase = ((position % up) * phases / up).toInt()
            val row = phase * taps
            val first = base - half + 1
            for (c in 0 until channels) {
                var sum = 0.0
                var index = first * channels + c
                for (j in 0 until taps) {
                    sum += buffer[index] * table[row + j]
                    index += channels
                }
                output[written * channels + c] = sum.toFloat()
            }
            written++
            position += down
        }
        // Drop input frames no future output can reach.
        val keepFrom = ((position / up).toInt() - half + 1).coerceAtLeast(0)
        if (keepFrom > 0) {
            System.arraycopy(buffer, keepFrom * channels, buffer, 0, (frames - keepFrom) * channels)
            frames -= keepFrom
            position -= keepFrom.toLong() * up
        }
        return written
    }

    /** Coefficients per phase, each row normalised to unity gain so levels are unchanged. */
    private fun buildTable(): FloatArray {
        val table = FloatArray(phases * taps)
        for (p in 0 until phases) {
            val fraction = p.toDouble() / phases
            var sum = 0.0
            val row = DoubleArray(taps)
            for (j in 0 until taps) {
                val distance = fraction + (half - 1 - j) // time from this tap to the output, in input frames
                row[j] = cutoff * sinc(cutoff * distance) * kaiser(distance / half)
                sum += row[j]
            }
            for (j in 0 until taps) table[p * taps + j] = (row[j] / sum).toFloat()
        }
        return table
    }

    companion object {
        /** Half the filter length in input frames at full bandwidth (more when down-sampling). */
        const val HALF_TAPS = 32
        /** Long enough for the steepest ratio (384 kHz down to 8 kHz), so down-sampling never aliases. */
        private const val MAX_HALF_TAPS = 1_600
        private const val MAX_PHASES = 4096
        private const val MAX_CHANNELS = 8
        private const val INITIAL_FRAMES = 8192

        /** Pass-band edge as a fraction of the lower Nyquist frequency (20.9 kHz for 44.1 kHz sources). */
        const val PASSBAND = 0.95
        private const val KAISER_BETA = 8.6

        fun gcd(a: Int, b: Int): Int {
            var x = a
            var y = b
            while (y != 0) {
                val t = x % y
                x = y
                y = t
            }
            return x
        }

        private fun sinc(x: Double): Double = if (abs(x) < 1e-12) 1.0 else sin(PI * x) / (PI * x)

        private fun kaiser(x: Double): Double {
            if (abs(x) > 1.0) return 0.0
            return besselI0(KAISER_BETA * sqrt(1.0 - x * x)) / besselI0(KAISER_BETA)
        }

        private fun besselI0(x: Double): Double {
            var sum = 1.0
            var term = 1.0
            val half = x / 2
            var k = 1
            while (term > sum * 1e-12) {
                term *= (half / k) * (half / k)
                sum += term
                k++
            }
            return sum
        }
    }
}
