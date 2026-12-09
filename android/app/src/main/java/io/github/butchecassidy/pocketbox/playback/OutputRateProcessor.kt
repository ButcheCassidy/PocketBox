// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import io.github.butchecassidy.pocketbox.domain.audio.Resampler
import java.nio.ByteBuffer

/**
 * The up-sampling switch: converts each song to [targetRateHz] inside Pocket Box, with a
 * band-limited filter, before Android gets it. Playback only; no file is ever written. It changes the
 * format, not the music: detail a lossy encoder removed stays removed.
 *
 * Inactive (a plain pass-through) when the setting is off, the song is already at the target rate,
 * or the samples aren't 16-bit or float PCM. A new [targetRateHz] applies from the next time the
 * player opens its audio output (the service reopens it straight away).
 */
class OutputRateProcessor(@Volatile var targetRateHz: Int? = null) : BaseAudioProcessor() {
    private var resampler: Resampler? = null
    private var input = FloatArray(0)
    private var output = FloatArray(0)
    private var dither = 0x2545F491

    /** The rate this processor outputs, once configured and flushed (the input rate when inactive). */
    val outputSampleRate: Int get() = outputAudioFormat.sampleRate

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val target = targetRateHz ?: return AudioFormat.NOT_SET
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT || inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supported || inputAudioFormat.sampleRate == target || inputAudioFormat.channelCount !in 1..MAX_CHANNELS) {
            return AudioFormat.NOT_SET
        }
        return AudioFormat(target, inputAudioFormat.channelCount, inputAudioFormat.encoding)
    }

    override fun onFlush() {
        resampler = if (isActive) Resampler(inputAudioFormat.sampleRate, outputAudioFormat.sampleRate, inputAudioFormat.channelCount) else null
    }

    override fun onReset() {
        resampler = null
        input = FloatArray(0)
        output = FloatArray(0)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val r = resampler ?: run { inputBuffer.position(inputBuffer.limit()); return }
        val channels = inputAudioFormat.channelCount
        val float = inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val bytesPerSample = if (float) 4 else 2
        val frames = inputBuffer.remaining() / (bytesPerSample * channels)
        if (frames == 0) {
            inputBuffer.position(inputBuffer.limit())
            return
        }
        val samples = frames * channels
        if (input.size < samples) input = FloatArray(samples)
        for (i in 0 until samples) {
            input[i] = if (float) inputBuffer.getFloat() else inputBuffer.getShort() / SHORT_SCALE
        }
        inputBuffer.position(inputBuffer.limit()) // ignore a trailing partial frame, as other processors do
        write(r.maxOutputFrames(frames)) { out -> r.process(input, frames, out) }
    }

    override fun onQueueEndOfStream() {
        val r = resampler ?: return
        write(r.maxOutputFrames(r.latencyFrames)) { out -> r.finish(out) }
    }

    private inline fun write(maxFrames: Int, produce: (FloatArray) -> Int) {
        val channels = outputAudioFormat.channelCount
        val needed = maxFrames * channels
        if (output.size < needed) output = FloatArray(needed)
        val frames = produce(output)
        if (frames <= 0) return
        val float = outputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        val buffer = replaceOutputBuffer(frames * channels * if (float) 4 else 2)
        for (i in 0 until frames * channels) {
            val value = output[i]
            if (float) {
                buffer.putFloat(value)
            } else {
                // Triangular dither (±1 LSB) before rounding back to 16 bits, the standard way to requantise.
                val scaled = value * SHORT_SCALE + nextDither()
                buffer.putShort(Math.round(scaled).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            }
        }
        buffer.flip()
    }

    /** Triangular noise in −1..1 from two cheap uniform values. */
    private fun nextDither(): Float = uniform() - uniform()

    private fun uniform(): Float {
        var x = dither
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        dither = x
        return (x ushr 8) / UNIFORM_SCALE
    }

    private companion object {
        const val SHORT_SCALE = 32_768f
        const val UNIFORM_SCALE = 16_777_216f
        const val MAX_CHANNELS = 8
    }
}
