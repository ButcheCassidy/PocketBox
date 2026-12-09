// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.audio

import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class SpatializerEngineTest {
    private val fs = 48_000

    private enum class Shape { MID, SIDE, LEFT_ONLY }

    @Test
    fun offIsBitExact() {
        val engine = SpatializerEngine(fs)
        val random = Random(1)
        val special = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 0f, -0f)
        val input = FloatArray(2 * 4096) { i ->
            if (i % 7 == 0) special[random.nextInt(special.size)] else random.nextFloat() * 2f - 1f
        }
        val buffer = input.copyOf()
        engine.process(buffer, 4096)
        for (i in input.indices) {
            assertEquals("sample $i", input[i].toRawBits(), buffer[i].toRawBits())
        }
    }

    @Test
    fun settledZeroIsBitExactAfterRamp() {
        val engine = SpatializerEngine(fs)
        val random = Random(2)
        engine.setStrength(0.4f)
        engine.process(noise(random, 2 * fs), 2 * fs)
        engine.setStrength(0f)
        engine.process(noise(random, fs / 10), fs / 10)

        val input = noise(random, 4_800)
        val buffer = input.copyOf()
        engine.process(buffer, 4_800)
        assertBitEqual(input, buffer)
    }

    @Test
    fun identicalChannelsStayIdentical() {
        for (strength in listOf(0.1f, 0.4f, 1.0f)) {
            val engine = SpatializerEngine(fs)
            engine.setStrength(strength)
            val random = Random(3)
            val frames = fs / 2
            val buffer = FloatArray(frames * 2)
            for (frame in 0 until frames) {
                val v = (random.nextFloat() * 2f - 1f) * 0.5f
                buffer[frame * 2] = v
                buffer[frame * 2 + 1] = v
            }
            engine.process(buffer, frames)
            for (frame in 0 until frames) {
                assertEquals("strength $strength frame $frame",
                    buffer[frame * 2].toRawBits(), buffer[frame * 2 + 1].toRawBits())
            }
        }
    }

    @Test
    fun constructorRange() {
        assertRejects { SpatializerEngine(7_999) }
        assertRejects { SpatializerEngine(384_001) }
        SpatializerEngine(8_000)
        SpatializerEngine(384_000)
    }

    @Test
    fun processBounds() {
        val engine = SpatializerEngine(fs)
        assertRejects { engine.process(FloatArray(10), -1) }
        assertRejects { engine.process(FloatArray(10), 6) }
        val untouched = FloatArray(10) { it * 0.1f }
        val buffer = untouched.copyOf()
        engine.process(buffer, 0)
        assertBitEqual(untouched, buffer)
        engine.process(FloatArray(10), 5)
    }

    @Test
    fun responseMatchesTablesAt48k() {
        val frequencies = listOf(50.0, 100.0, 200.0, 250.0, 450.0, 1_000.0, 3_200.0, 4_000.0, 10_000.0, 15_000.0)
        for (strength in listOf(0.4, 1.0)) {
            for (shape in Shape.values()) {
                if (shape == Shape.LEFT_ONLY) continue
                for (freq in frequencies) {
                    val engine = SpatializerEngine(fs)
                    engine.setStrength(strength.toFloat())
                    // 1.5 s: discard the first 0.5 s, measure exactly 1 s (an integer number of cycles).
                    val total = (1.5 * fs).toInt()
                    val output = sine(engine, total, freq, 0.1, shape)
                    val measured = 20.0 * log10(measureAmplitude(output, 24_000, fs, freq) / 0.1)
                    val expected = expectedGainDb(strength, freq, shape == Shape.SIDE)
                    assertTrue(
                        "s=$strength shape=$shape f=$freq measured=$measured expected=$expected",
                        abs(measured - expected) <= 0.1,
                    )
                }
            }
        }
    }

    @Test
    fun noClampOnSteadyFullScaleSine() {
        // An abrupt full-scale onset at 20 kHz side rings past 1.0 for a few samples (cold filters).
        // So the sine fades in over 0.5 s (raised cosine) and then runs at full scale for 0.5 s.
        val fade = fs / 2
        for (strength in listOf(0.4f, 1.0f)) {
            for (i in 0 until 40) {
                val freq = 20.0 * 1_000.0.pow(i / 39.0)
                for (shape in Shape.values()) {
                    val engine = SpatializerEngine(fs)
                    engine.setStrength(strength)
                    val buffer = FloatArray(2 * fs)
                    for (n in 0 until fs) {
                        val env = if (n >= fade) 1.0 else 0.5 - 0.5 * cos(PI * n / fade)
                        val x = env * sin(2.0 * PI * freq * n / fs)
                        val (l, r) = when (shape) {
                            Shape.MID -> x to x
                            Shape.SIDE -> x to -x
                            Shape.LEFT_ONLY -> x to 0.0
                        }
                        buffer[n * 2] = l.toFloat()
                        buffer[n * 2 + 1] = r.toFloat()
                    }
                    engine.process(buffer, fs)
                    assertEquals("s=$strength f=$freq shape=$shape", 0L, engine.clampedSamples)
                }
            }
        }
    }

    @Test
    fun neverEmitsNonFiniteWhileActive() {
        val engine = SpatializerEngine(fs)
        engine.setStrength(0.4f)
        val random = Random(4)
        val bad = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)
        val frames = 2_000 + 10_000
        val buffer = noise(random, frames)
        for (i in 0 until 2_000 * 2) {
            if (random.nextInt(20) == 0) buffer[i] = bad[random.nextInt(bad.size)]
        }
        engine.process(buffer, frames)
        for (i in buffer.indices) {
            assertTrue("sample $i = ${buffer[i]}", buffer[i].isFinite())
        }
    }

    @Test
    fun rampHasNoClicks() {
        val freq = 100.0
        val amp = 0.5
        val rampFrames = (0.05 * fs).toInt()
        val pre = (0.2 * fs).toInt()
        val post = (0.2 * fs).toInt()

        // Strength 0 for the first 0.2 s (untouched), then 1.0 for the next 0.2 s, one continuous sine.
        val ramped = SpatializerEngine(fs)
        val preOut = sine(ramped, pre, freq, amp, Shape.MID)
        ramped.setStrength(1f)
        val postOut = sineStereo(pre, post, freq, amp, Shape.MID)
        ramped.process(postOut, post)
        val rampOutput = preOut + postOut
        var rampMaxStep = 0.0
        // From the last untouched frame, so the step into the ramp is measured too.
        for (n in pre - 1 until pre + rampFrames) {
            rampMaxStep = maxOf(rampMaxStep, abs(rampOutput[n * 2].toDouble() - rampOutput[(n + 1) * 2].toDouble()))
        }

        val steady = SpatializerEngine(fs)
        steady.setStrength(1f)
        val steadyOut = sine(steady, 2 * fs, freq, amp, Shape.MID)
        var steadyMaxStep = 0.0
        for (n in (2 * fs - fs / 5) until (2 * fs - 1)) {
            steadyMaxStep = maxOf(steadyMaxStep, abs(steadyOut[n * 2].toDouble() - steadyOut[(n + 1) * 2].toDouble()))
        }
        assertTrue(
            "ramp step $rampMaxStep vs steady $steadyMaxStep",
            rampMaxStep <= 2.0 * steadyMaxStep,
        )
    }

    @Test
    fun rampSettles() {
        val freq = 1_000.0
        val amp = 0.1
        val warm = fs
        val measureFrom = warm + fs / 2
        val measureLen = fs
        val total = warm + fs / 2 + fs

        val changed = SpatializerEngine(fs)
        changed.setStrength(0.1f)
        val a = sine(changed, warm, freq, amp, Shape.MID)
        changed.setStrength(0.6f)
        val aTail = sineStereo(warm, total - warm, freq, amp, Shape.MID)
        changed.process(aTail, total - warm)
        val aAll = a + aTail

        val fresh = SpatializerEngine(fs)
        fresh.setStrength(0.6f)
        val bAll = sine(fresh, total, freq, amp, Shape.MID)

        val gainA = 20.0 * log10(measureAmplitude(aAll, measureFrom, fs, freq) / amp)
        val gainB = 20.0 * log10(measureAmplitude(bAll, measureFrom, fs, freq) / amp)
        assertTrue("changed=$gainA fresh=$gainB measureLen=$measureLen", abs(gainA - gainB) <= 0.01)
    }

    @Test
    fun chunkingDoesNotChangeOutput() {
        val random = Random(5)
        val warm = noise(random, fs)
        val tailFrames = 20_000
        val tail = noise(random, tailFrames)

        val a = SpatializerEngine(fs)
        val b = SpatializerEngine(fs)
        a.setStrength(0.4f)
        b.setStrength(0.4f)
        a.process(warm.copyOf(), fs)
        b.process(warm.copyOf(), fs)

        val whole = tail.copyOf()
        a.process(whole, tailFrames)

        val chunked = FloatArray(tail.size)
        val sizes = intArrayOf(1, 7, 32, 33, 1_000)
        var done = 0
        var k = 0
        while (done < tailFrames) {
            val size = minOf(sizes[k % sizes.size], tailFrames - done)
            val chunk = tail.copyOfRange(done * 2, (done + size) * 2)
            b.process(chunk, size)
            chunk.copyInto(chunked, done * 2)
            done += size
            k++
        }
        assertBitEqual(whole, chunked)
    }

    @Test
    fun resetMatchesFreshEngine() {
        val a = SpatializerEngine(fs)
        a.setStrength(0.4f)
        a.process(noise(Random(6), fs), fs)
        a.reset()

        val b = SpatializerEngine(fs)
        b.setStrength(0.4f)
        b.process(FloatArray(2 * fs), fs)

        val next = noise(Random(7), 4_800)
        val outA = next.copyOf()
        val outB = next.copyOf()
        a.process(outA, 4_800)
        b.process(outB, 4_800)
        assertBitEqual(outA, outB)
    }

    @Test
    fun denormalsFlushed() {
        val engine = SpatializerEngine(fs)
        engine.setStrength(1f)
        val frames = 1 + 2 * fs
        val buffer = FloatArray(frames * 2)
        buffer[0] = 1f
        engine.process(buffer, frames)
        for (frame in frames - 1_000 until frames) {
            assertEquals("frame $frame", 0f, buffer[frame * 2])
            assertEquals("frame $frame", 0f, buffer[frame * 2 + 1])
        }
    }

    @Test
    fun stableAtRateExtremes() {
        for (rate in listOf(8_000, 384_000)) {
            val engine = SpatializerEngine(rate)
            engine.setStrength(1f)
            val frames = rate / 2
            val buffer = noise(Random(8), frames)
            engine.process(buffer, frames)
            for (i in buffer.indices) {
                assertTrue("rate $rate sample $i = ${buffer[i]}", buffer[i].isFinite() && abs(buffer[i]) <= 1f)
            }
        }
    }

    @Test
    fun setStrengthSanitises() {
        val input = noise(Random(9), fs)

        val reference = SpatializerEngine(fs)
        reference.setStrength(0.4f)
        val expected = input.copyOf()
        reference.process(expected, fs)

        for (bad in listOf(Float.NaN, Float.POSITIVE_INFINITY)) {
            val engine = SpatializerEngine(fs)
            engine.setStrength(0.4f)
            engine.setStrength(bad)
            val out = input.copyOf()
            engine.process(out, fs)
            assertBitEqual(expected, out)
        }

        val clampedHigh = SpatializerEngine(fs)
        clampedHigh.setStrength(2f)
        val full = SpatializerEngine(fs)
        full.setStrength(1f)
        val outHigh = input.copyOf()
        val outFull = input.copyOf()
        clampedHigh.process(outHigh, fs)
        full.process(outFull, fs)
        assertBitEqual(outFull, outHigh)

        val negative = SpatializerEngine(fs)
        negative.setStrength(0.4f)
        negative.process(noise(Random(10), fs), fs)
        negative.setStrength(-1f)
        negative.process(noise(Random(11), fs / 10), fs / 10)
        val settled = noise(Random(12), 4_800)
        val out = settled.copyOf()
        negative.process(out, 4_800)
        assertBitEqual(settled, out)
    }

    @Test
    fun setStrengthFromAnotherThread() {
        val engine = SpatializerEngine(fs)
        engine.setStrength(0.4f)
        val stop = AtomicBoolean(false)
        val failure = AtomicReference<Throwable?>(null)
        val writer = Thread {
            try {
                var k = 0
                while (!stop.get()) {
                    engine.setStrength(if (k % 2 == 0) 0.3f else 0.9f)
                    k++
                }
            } catch (t: Throwable) {
                failure.set(t)
            }
        }
        writer.start()
        val frames = 100_000
        val buffer = noise(Random(13), frames)
        var done = 0
        while (done < frames) {
            val size = minOf(512, frames - done)
            val chunk = buffer.copyOfRange(done * 2, (done + size) * 2)
            engine.process(chunk, size)
            chunk.copyInto(buffer, done * 2)
            done += size
        }
        stop.set(true)
        writer.join()
        assertEquals(null, failure.get())
        for (i in buffer.indices) {
            assertTrue("sample $i = ${buffer[i]}", buffer[i].isFinite())
        }
    }

    // Helpers

    private fun noise(random: Random, frames: Int): FloatArray =
        FloatArray(frames * 2) { (random.nextFloat() * 2f - 1f) * 0.5f }

    private fun assertBitEqual(expected: FloatArray, actual: FloatArray) {
        assertEquals(expected.size, actual.size)
        for (i in expected.indices) {
            assertEquals("sample $i", expected[i].toRawBits(), actual[i].toRawBits())
        }
    }

    private inline fun assertRejects(block: () -> Unit) {
        try {
            block()
        } catch (e: IllegalArgumentException) {
            return
        }
        fail("expected IllegalArgumentException")
    }

    /** Interleaved sine starting at absolute frame 0, processed in one call. Returns the output. */
    private fun sine(engine: SpatializerEngine, frames: Int, freq: Double, amp: Double, shape: Shape): FloatArray {
        val buffer = sineStereo(0, frames, freq, amp, shape)
        engine.process(buffer, frames)
        return buffer
    }

    /** Interleaved sine for absolute frames [startFrame, startFrame + frames). Input only. */
    private fun sineStereo(startFrame: Int, frames: Int, freq: Double, amp: Double, shape: Shape): FloatArray {
        val buffer = FloatArray(frames * 2)
        for (k in 0 until frames) {
            val x = amp * sin(2.0 * PI * freq * (startFrame + k) / fs)
            val (l, r) = when (shape) {
                Shape.MID -> x to x
                Shape.SIDE -> x to -x
                Shape.LEFT_ONLY -> x to 0.0
            }
            buffer[k * 2] = l.toFloat()
            buffer[k * 2 + 1] = r.toFloat()
        }
        return buffer
    }

    /**
     * Amplitude of the left channel over exactly one second (an integer number of cycles for
     * the integer test frequencies), starting at absolute frame [from]. Phase-agnostic.
     */
    private fun measureAmplitude(interleaved: FloatArray, from: Int, rate: Int, freq: Double): Double {
        val n = rate
        var sumSin = 0.0
        var sumCos = 0.0
        for (k in 0 until n) {
            val index = from + k
            val y = interleaved[index * 2].toDouble()
            val phase = 2.0 * PI * freq * index / rate
            sumSin += y * sin(phase)
            sumCos += y * cos(phase)
        }
        return 2.0 / n * hypot(sumSin, sumCos)
    }

    // Analytic expectation, written from the RBJ Audio EQ Cookbook (Q form) and the spec tables.
    // Deliberately independent of SpatializerEngine's internals.

    private class Coefs(val b0: Double, val b1: Double, val b2: Double, val a0: Double, val a1: Double, val a2: Double)

    private fun lowShelf(freq: Double, q: Double, gainDb: Double): Coefs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * freq / fs
        val alpha = sin(w0) / (2 * q)
        val c = cos(w0)
        val t = 2 * sqrt(a) * alpha
        return Coefs(
            a * ((a + 1) - (a - 1) * c + t),
            2 * a * ((a - 1) - (a + 1) * c),
            a * ((a + 1) - (a - 1) * c - t),
            (a + 1) + (a - 1) * c + t,
            -2 * ((a - 1) + (a + 1) * c),
            (a + 1) + (a - 1) * c - t,
        )
    }

    private fun highShelf(freq: Double, q: Double, gainDb: Double): Coefs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * freq / fs
        val alpha = sin(w0) / (2 * q)
        val c = cos(w0)
        val t = 2 * sqrt(a) * alpha
        return Coefs(
            a * ((a + 1) + (a - 1) * c + t),
            -2 * a * ((a - 1) + (a + 1) * c),
            a * ((a + 1) + (a - 1) * c - t),
            (a + 1) - (a - 1) * c + t,
            2 * ((a - 1) - (a + 1) * c),
            (a + 1) - (a - 1) * c - t,
        )
    }

    private fun bell(freq: Double, q: Double, gainDb: Double): Coefs {
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2 * PI * freq / fs
        val alpha = sin(w0) / (2 * q)
        val c = cos(w0)
        return Coefs(1 + alpha * a, -2 * c, 1 - alpha * a, 1 + alpha / a, -2 * c, 1 - alpha / a)
    }

    /** |H(e^jw)| in dB for a biquad given as Coefs (normalised by a0 here). */
    private fun magnitudeDb(c: Coefs, freq: Double): Double {
        val w = 2 * PI * freq / fs
        val b0 = c.b0 / c.a0
        val b1 = c.b1 / c.a0
        val b2 = c.b2 / c.a0
        val a1 = c.a1 / c.a0
        val a2 = c.a2 / c.a0
        val numRe = b0 + b1 * cos(w) + b2 * cos(2 * w)
        val numIm = -(b1 * sin(w) + b2 * sin(2 * w))
        val denRe = 1 + a1 * cos(w) + a2 * cos(2 * w)
        val denIm = -(a1 * sin(w) + a2 * sin(2 * w))
        return 20.0 * log10(hypot(numRe, numIm) / hypot(denRe, denIm))
    }

    /**
     * Expected steady-state gain in dB at [strength] for a mid-only (side = false) or side-only
     * (side = true) input, including all tone and side filters and the trim.
     */
    private fun expectedGainDb(strength: Double, freq: Double, side: Boolean): Double {
        val warmthDb = if (strength <= 0.4) strength else 0.4 + (strength - 0.4) * (0.1 / 0.6)
        val tone = listOf(
            lowShelf(100.0, 0.707, 1.0 * strength),
            bell(250.0, 1.0, warmthDb),
            bell(3_200.0, 0.9, 0.3 * strength),
            highShelf(10_000.0, 0.707, 0.5 * strength),
        )
        var total = tone.sumOf { magnitudeDb(it, freq) }
        if (side) {
            val sideFilters = listOf(
                highShelf(200.0, 0.6, 4.0 * strength),
                highShelf(4_000.0, 0.6, 2.0 * strength),
                bell(450.0, 0.7, 1.5 * strength),
            )
            total += sideFilters.sumOf { magnitudeDb(it, freq) }
        }
        val trimDb = -6.5 * strength
        return total + trimDb
    }
}
