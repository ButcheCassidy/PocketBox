// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain

import io.github.butchecassidy.pocketbox.domain.audio.Resampler
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class ResamplerTest {
    private fun tone(rate: Int, hz: Double, frames: Int, channels: Int = 1, amplitude: Double = 0.5) =
        FloatArray(frames * channels) { i -> (amplitude * sin(2 * PI * hz * (i / channels) / rate)).toFloat() }

    private fun convert(r: Resampler, input: FloatArray, chunk: Int = Int.MAX_VALUE): FloatArray {
        val frames = input.size / r.channels
        val out = ArrayList<Float>()
        var done = 0
        while (done < frames) {
            val n = minOf(chunk, frames - done)
            val part = input.copyOfRange(done * r.channels, (done + n) * r.channels)
            val buffer = FloatArray(r.maxOutputFrames(n) * r.channels)
            val written = r.process(part, n, buffer)
            for (i in 0 until written * r.channels) out += buffer[i]
            done += n
        }
        val tail = FloatArray(r.maxOutputFrames(r.latencyFrames) * r.channels)
        val written = r.finish(tail)
        for (i in 0 until written * r.channels) out += tail[i]
        return out.toFloatArray()
    }

    /** Error against the ideal tone at the output rate, in dB below the signal (middle of the file only). */
    private fun errorDb(output: FloatArray, rate: Int, hz: Double, amplitude: Double = 0.5): Double {
        var error = 0.0
        var signal = 0.0
        for (i in output.size / 4 until output.size * 3 / 4) {
            val ideal = amplitude * sin(2 * PI * hz * i / rate)
            error += (output[i] - ideal) * (output[i] - ideal)
            signal += ideal * ideal
        }
        return 10 * log10(error / signal)
    }

    @Test
    fun `44_1 to 96 kHz keeps a tone accurate and the length right`() {
        val r = Resampler(44_100, 96_000, 1)
        val out = convert(r, tone(44_100, 1_000.0, 44_100))
        assertEquals(96_000.0, out.size.toDouble(), 3.0)
        val db = errorDb(out, 96_000, 1_000.0)
        assertTrue("error $db dB", db < -80)
    }

    @Test
    fun `44_1 to 48 kHz keeps a high tone accurate`() {
        val out = convert(Resampler(44_100, 48_000, 1), tone(44_100, 15_000.0, 22_050))
        val db = errorDb(out, 48_000, 15_000.0)
        assertTrue("error $db dB", db < -70)
    }

    @Test
    fun `down-sampling removes content above the new Nyquist instead of aliasing it`() {
        // 30 kHz at 96 kHz can't exist at 48 kHz: it must be filtered out, not folded down to 18 kHz.
        val out = convert(Resampler(96_000, 48_000, 1), tone(96_000, 30_000.0, 48_000))
        val middle = out.copyOfRange(out.size / 4, out.size * 3 / 4)
        val rms = sqrt(middle.sumOf { (it * it).toDouble() } / middle.size)
        assertTrue("leftover rms $rms", 20 * log10(rms / (0.5 / sqrt(2.0))) < -60)
    }

    @Test
    fun `chunked streaming gives the same samples as one block`() {
        val input = tone(44_100, 440.0, 10_000, channels = 2)
        val whole = convert(Resampler(44_100, 96_000, 2), input)
        val chunked = convert(Resampler(44_100, 96_000, 2), input, chunk = 333)
        assertArrayEquals(whole, chunked, 1e-6f)
    }

    @Test
    fun `stereo channels stay separate and silence stays silent`() {
        val frames = 4_410
        val input = FloatArray(frames * 2) { i -> if (i % 2 == 0) (0.5 * sin(2 * PI * 1_000 * (i / 2) / 44_100)).toFloat() else 0f }
        val out = convert(Resampler(44_100, 48_000, 2), input)
        val right = FloatArray(out.size / 2) { out[it * 2 + 1] }
        assertTrue(right.all { abs(it) < 1e-6f })
    }

    @Test
    fun `DC level is unchanged`() {
        val out = convert(Resampler(44_100, 96_000, 1), FloatArray(8_000) { 0.25f })
        for (i in out.size / 4 until out.size * 3 / 4) assertEquals(0.25f, out[i], 1e-4f)
    }
}
