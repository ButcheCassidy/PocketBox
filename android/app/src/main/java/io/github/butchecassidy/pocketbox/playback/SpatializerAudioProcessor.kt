// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import io.github.butchecassidy.pocketbox.domain.audio.SpatializerEngine
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Media3 wrapper around [SpatializerEngine]: stereo only, 8,000 to 384,000 Hz, 16- or 24-bit or float input.
 *
 * Integration choice: [FloatOutputSink] runs this processor directly, after the up-sampler and on the
 * float buffer, rather than registering it in Media3's `DefaultAudioSink` chain. The default float path
 * never runs that chain, so registering it there would have no effect. Input is therefore always float
 * there, but 16- and 24-bit input is accepted too, as the plan requires.
 *
 * Output is 32-bit float at the same rate, channel count and frame count. There is no latency, so
 * [onQueueEndOfStream] has nothing to flush. [setEnabled] applies at the next configure (the next track);
 * [setStrength] applies live. Both are safe to call from any thread.
 */
class SpatializerAudioProcessor : BaseAudioProcessor() {
    @Volatile
    private var enabled = false

    @Volatile
    private var strength = SpatializerEngine.STANDARD_STRENGTH

    @Volatile
    private var engine: SpatializerEngine? = null

    private var floats = FloatArray(0)

    /** Whether the spatializer is switched on. Takes effect at the next configure. */
    val isEnabled: Boolean get() = enabled

    /** Switches the spatializer on or off. Applies from the next configure, so the next track. */
    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
    }

    /** Sets the strength, clamped to 0..1. Non-finite values are ignored. Applies live. */
    fun setStrength(value: Float) {
        if (!value.isFinite()) return
        val clamped = value.coerceIn(0f, 1f)
        strength = clamped
        engine?.setStrength(clamped)
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        engine = null
        val rate = inputAudioFormat.sampleRate
        val supported = inputAudioFormat.encoding in SUPPORTED_ENCODINGS
        if (!enabled || inputAudioFormat.channelCount != STEREO || rate !in MIN_SAMPLE_RATE_HZ..MAX_SAMPLE_RATE_HZ || !supported) {
            return AudioFormat.NOT_SET
        }
        val created = SpatializerEngine(rate)
        engine = created
        // Read the strength after publishing the engine, so a concurrent setStrength is never lost.
        created.setStrength(strength)
        return AudioFormat(rate, STEREO, C.ENCODING_PCM_FLOAT)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val spatializer = engine ?: run {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val encoding = inputAudioFormat.encoding
        val bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            else -> 4
        }
        val frames = inputBuffer.remaining() / (bytesPerSample * STEREO)
        if (frames == 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val samples = frames * STEREO
        if (floats.size < samples) floats = FloatArray(samples)
        // Integer PCM is little-endian; float is read in native order, as FloatOutputSink writes it.
        val source = inputBuffer.duplicate().order(
            if (encoding == C.ENCODING_PCM_FLOAT) ByteOrder.nativeOrder() else ByteOrder.LITTLE_ENDIAN,
        )
        for (i in 0 until samples) {
            floats[i] = when (encoding) {
                C.ENCODING_PCM_16BIT -> source.getShort() / SHORT_SCALE
                C.ENCODING_PCM_24BIT -> int24(source) / INT24_SCALE
                else -> source.getFloat()
            }
        }
        inputBuffer.position(inputBuffer.limit()) // a trailing partial frame is ignored, as other processors do
        spatializer.process(floats, frames)
        val out = replaceOutputBuffer(samples * 4)
        for (i in 0 until samples) out.putFloat(floats[i])
        out.flip()
    }

    override fun onFlush() {
        engine?.reset()
    }

    override fun onReset() {
        engine = null
        floats = FloatArray(0)
    }

    /** Little-endian signed 24-bit integer, read from three bytes, lowest first. */
    private fun int24(source: ByteBuffer): Int {
        val low = source.get().toInt() and 0xFF
        val middle = source.get().toInt() and 0xFF
        val high = source.get().toInt()
        return (high shl 16) or (middle shl 8) or low
    }

    private companion object {
        const val STEREO = 2
        const val MIN_SAMPLE_RATE_HZ = 8_000
        const val MAX_SAMPLE_RATE_HZ = 384_000
        const val SHORT_SCALE = 32_768f
        const val INT24_SCALE = 8_388_608f
        val SUPPORTED_ENCODINGS = setOf(C.ENCODING_PCM_16BIT, C.ENCODING_PCM_24BIT, C.ENCODING_PCM_FLOAT)
    }
}
