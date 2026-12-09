// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.C
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.Util
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Sends every song to Android as 32-bit float (1.2.1).
 *
 * Media3 only writes float for 24- and 32-bit audio, and skips its own processing when it does, so up to
 * 1.2.0 anything that needed processing (up-sampling, speed, pitch) or came in as 16-bit PCM went out as
 * 16-bit. Here, decoded PCM of any bit depth is turned into float first (exactly: float holds every 16- and
 * 24-bit value), then up-sampled in float by [rate] if that's switched on, and only then handed to [sink].
 * Speed and pitch are then applied by Android's own audio output, which works in float.
 *
 * Samples are converted one for one, so timing, seeking and gapless playback are unchanged. With
 * up-sampling on, the converter's few-millisecond delay is flushed at the end of each stream.
 *
 * The Spatializer, when switched on, runs last: after up-sampling, on the float buffer, so it works at the
 * output rate. It has no delay of its own. Bit-perfect USB and audiobook silence skipping don't use this
 * sink, so they never get the Spatializer.
 */
class FloatOutputSink(
    sink: AudioSink,
    private val rate: OutputRateProcessor,
    private val spatializer: SpatializerAudioProcessor = SpatializerAudioProcessor(),
) : ForwardingAudioSink(sink) {
    private var active = false
    private var inputEncoding = C.ENCODING_INVALID
    private var inputFormatKey: List<Int>? = null
    private var converted: ByteBuffer = EMPTY
    private var pending: ByteBuffer? = null
    private var pendingTimeUs = 0L
    private var lastTimeUs = 0L
    private var endQueued = false
    private var spatializerEndQueued = false

    override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
        val format = audioSinkConfig.format
        active = MimeTypes.AUDIO_RAW == format.sampleMimeType && format.pcmEncoding in convertible
        if (!active) {
            inputFormatKey = null
            return super.configure(audioSinkConfig)
        }
        inputEncoding = format.pcmEncoding
        // A new song in the same format keeps the converter running, so gapless albums stay gapless.
        // The Spatializer switch is part of the key, so flipping it takes effect at the next track.
        val key = listOf(format.sampleRate, format.channelCount, rate.targetRateHz ?: 0, if (spatializer.isEnabled) 1 else 0)
        if (key != inputFormatKey) {
            try {
                rate.configure(AudioProcessor.AudioFormat(format.sampleRate, format.channelCount, C.ENCODING_PCM_FLOAT))
                // The Spatializer sits after the up-sampler, so it takes the rate the up-sampler outputs.
                spatializer.configure(
                    AudioProcessor.AudioFormat(
                        if (rate.isActive) rate.outputSampleRate else format.sampleRate,
                        format.channelCount,
                        C.ENCODING_PCM_FLOAT,
                    ),
                )
            } catch (unhandled: AudioProcessor.UnhandledAudioFormatException) {
                throw AudioSink.ConfigurationException(unhandled, format)
            }
            rate.flush(AudioProcessor.StreamMetadata.DEFAULT)
            spatializer.flush(AudioProcessor.StreamMetadata.DEFAULT)
            inputFormatKey = key
            pending = null
            endQueued = false
            spatializerEndQueued = false
        }
        val outputRate = if (rate.isActive) rate.outputSampleRate else format.sampleRate
        val scale = outputRate.toDouble() / format.sampleRate
        val floatFormat = format.buildUpon()
            .setPcmEncoding(C.ENCODING_PCM_FLOAT)
            .setSampleRate(outputRate)
            // Gapless trimming happens after conversion, so it counts frames at the output rate.
            .setEncoderDelay((format.encoderDelay * scale).roundToInt())
            .setEncoderPadding((format.encoderPadding * scale).roundToInt())
            .build()
        super.configure(
            AudioSink.AudioSinkConfig.Builder(floatFormat)
                .setOutputChannelMapping(audioSinkConfig.outputChannelMapping)
                .setTimeline(audioSinkConfig.timeline)
                .setMediaPeriodId(audioSinkConfig.mediaPeriodId)
                .build(),
        )
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (!active) return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        // Already float (most decoders) and no up-sampling: nothing to do, hand it straight over.
        if (inputEncoding == C.ENCODING_PCM_FLOAT && !rate.isActive && !spatializer.isActive && pending == null) {
            return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        }
        // Output from an earlier call that the sink couldn't take yet goes first, as the same buffer.
        if (!deliverPending()) return false
        if (!buffer.hasRemaining()) return true
        val samples = toFloat(buffer)
        lastTimeUs = presentationTimeUs
        val out = spatialize(
            if (rate.isActive) {
                rate.queueInput(samples)
                rate.output
            } else {
                samples
            },
        )
        if (!out.hasRemaining()) return true
        pending = out
        pendingTimeUs = presentationTimeUs
        return deliverPending()
    }

    override fun playToEndOfStream() {
        if (!active) return super.playToEndOfStream()
        // Called again on every render pass until done, so each step can wait for the sink.
        if (!deliverPending()) return
        if (rate.isActive && !rate.isEnded) {
            if (!endQueued) {
                rate.queueEndOfStream()
                endQueued = true
            }
            val tail = spatialize(rate.output)
            if (tail.hasRemaining()) {
                pending = tail
                pendingTimeUs = lastTimeUs
                if (!deliverPending()) return
            }
            if (!rate.isEnded) return
        }
        // The Spatializer has no delay, so its end is simply marked once everything before it has drained.
        if (spatializer.isActive && !spatializer.isEnded && !spatializerEndQueued) {
            spatializer.queueEndOfStream()
            spatializerEndQueued = true
        }
        super.playToEndOfStream()
    }

    override fun isEnded(): Boolean = super.isEnded() && (!active || (
        pending == null &&
            (!rate.isActive || rate.isEnded) &&
            (!spatializer.isActive || spatializer.isEnded)
        ))

    override fun hasPendingData(): Boolean = super.hasPendingData() || (active && pending != null)

    override fun flush() {
        pending = null
        endQueued = false
        spatializerEndQueued = false
        if (active) {
            rate.flush(AudioProcessor.StreamMetadata.DEFAULT)
            spatializer.flush(AudioProcessor.StreamMetadata.DEFAULT)
        }
        super.flush()
    }

    override fun reset() {
        pending = null
        endQueued = false
        spatializerEndQueued = false
        inputFormatKey = null
        rate.reset()
        spatializer.reset()
        super.reset()
    }

    /** Runs [buffer] through the Spatializer when it is active; otherwise returns [buffer] unchanged. */
    private fun spatialize(buffer: ByteBuffer): ByteBuffer {
        if (!spatializer.isActive || !buffer.hasRemaining()) return buffer
        spatializer.queueInput(buffer)
        return spatializer.output
    }

    private fun deliverPending(): Boolean {
        val out = pending ?: return true
        if (!super.handleBuffer(out, pendingTimeUs, 1)) return false
        pending = null
        return true
    }

    /** Converts [input] to float samples (native byte order), consuming all of it. */
    private fun toFloat(input: ByteBuffer): ByteBuffer {
        val bytesPerSample = Util.getByteDepth(inputEncoding)
        val count = input.remaining() / bytesPerSample
        if (converted.capacity() < count * 4) converted = ByteBuffer.allocateDirect(count * 4).order(ByteOrder.nativeOrder())
        val out = converted
        out.clear()
        val source = input.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        for (i in 0 until count) out.putFloat(PcmToFloat.sample(source, inputEncoding))
        input.position(input.limit())
        out.flip()
        return out
    }

    private companion object {
        val EMPTY: ByteBuffer = ByteBuffer.allocateDirect(0).order(ByteOrder.nativeOrder())
        val convertible = setOf(
            C.ENCODING_PCM_8BIT, C.ENCODING_PCM_16BIT, C.ENCODING_PCM_16BIT_BIG_ENDIAN, C.ENCODING_PCM_24BIT,
            C.ENCODING_PCM_24BIT_BIG_ENDIAN, C.ENCODING_PCM_32BIT, C.ENCODING_PCM_32BIT_BIG_ENDIAN, C.ENCODING_PCM_FLOAT,
            C.ENCODING_PCM_FLOAT_BIG_ENDIAN,
        )
    }
}

/** Reads one PCM sample in any linear encoding Media3 uses and returns it as float in −1..1 (exact up to 24 bits). */
internal object PcmToFloat {
    fun sample(source: ByteBuffer, encoding: Int): Float = when (encoding) {
        C.ENCODING_PCM_8BIT -> ((source.get().toInt() and 0xFF) - 128) / 128f
        C.ENCODING_PCM_16BIT -> source.getShort() / 32_768f
        C.ENCODING_PCM_16BIT_BIG_ENDIAN -> java.lang.Short.reverseBytes(source.getShort()) / 32_768f
        C.ENCODING_PCM_24BIT -> int24(source.get(), source.get(), source.get()) / 8_388_608f
        C.ENCODING_PCM_24BIT_BIG_ENDIAN -> { val a = source.get(); val b = source.get(); int24(source.get(), b, a) / 8_388_608f }
        C.ENCODING_PCM_32BIT -> (source.getInt() / 2_147_483_648.0).toFloat()
        C.ENCODING_PCM_32BIT_BIG_ENDIAN -> (Integer.reverseBytes(source.getInt()) / 2_147_483_648.0).toFloat()
        C.ENCODING_PCM_FLOAT -> source.getFloat()
        C.ENCODING_PCM_FLOAT_BIG_ENDIAN -> java.lang.Float.intBitsToFloat(Integer.reverseBytes(source.getInt()))
        else -> throw IllegalArgumentException("Unsupported PCM encoding $encoding")
    }

    /** Little-endian 24-bit signed integer from its three bytes, lowest first. */
    private fun int24(low: Byte, middle: Byte, high: Byte): Int =
        (high.toInt() shl 16) or ((middle.toInt() and 0xFF) shl 8) or (low.toInt() and 0xFF)
}
