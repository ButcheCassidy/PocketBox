// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.AudioAttributes
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.exoplayer.audio.AudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.random.Random
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SpatializerAudioProcessorTest {
    @Test
    fun monoIsNotSet() {
        for (channels in listOf(1, 6)) {
            val processor = enabled()
            assertSame(AudioFormat.NOT_SET, processor.configure(AudioFormat(44_100, channels, C.ENCODING_PCM_16BIT)))
        }
    }

    @Test
    fun rateOutOfRangeIsNotSet() {
        assertSame(AudioFormat.NOT_SET, enabled().configure(AudioFormat(7_999, 2, C.ENCODING_PCM_16BIT)))
        assertSame(AudioFormat.NOT_SET, enabled().configure(AudioFormat(384_001, 2, C.ENCODING_PCM_16BIT)))
        assertTrue(enabled().configure(AudioFormat(8_000, 2, C.ENCODING_PCM_16BIT)).sampleRate == 8_000)
        assertTrue(enabled().configure(AudioFormat(384_000, 2, C.ENCODING_PCM_16BIT)).sampleRate == 384_000)
    }

    @Test
    fun unsupportedEncodingIsNotSet() {
        assertSame(AudioFormat.NOT_SET, enabled().configure(AudioFormat(44_100, 2, C.ENCODING_PCM_32BIT)))
    }

    @Test
    fun disabledIsNotSet() {
        val processor = SpatializerAudioProcessor()
        assertSame(AudioFormat.NOT_SET, processor.configure(AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT)))
        assertFalse(processor.isActive)
    }

    @Test
    fun stereo16BitConfiguresToFloat() {
        val format = enabled().configure(AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        assertEquals(AudioFormat(44_100, 2, C.ENCODING_PCM_FLOAT), format)
    }

    @Test
    fun strengthZeroIsExact16Bit() {
        val processor = enabled(strength = 0f)
        processor.configure(AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val values = intArrayOf(-32_768, 32_767, 0, 1, -1, 16_384, -16_384, 12_345)
        processor.queueInput(shortsLe(values))
        val expected = values.map { it / 32_768f }
        assertEquals(expected, floats(processor.output).toList())
    }

    @Test
    fun strengthZeroIsExact24Bit() {
        val processor = enabled(strength = 0f)
        processor.configure(AudioFormat(44_100, 2, C.ENCODING_PCM_24BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val values = intArrayOf(-8_388_608, 8_388_607, 0, 1, -1, 4_194_304, -4_194_304, 123_456)
        val input = ByteBuffer.allocateDirect(values.size * 3).order(ByteOrder.LITTLE_ENDIAN)
        for (v in values) {
            input.put((v and 0xFF).toByte())
            input.put(((v shr 8) and 0xFF).toByte())
            input.put(((v shr 16) and 0xFF).toByte())
        }
        input.flip()
        processor.queueInput(input)
        val expected = values.map { it / 8_388_608f }
        assertEquals(expected, floats(processor.output).toList())
    }

    @Test
    fun frameCountPreserved() {
        val processor = enabled()
        processor.configure(AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val input = pcm16(Random(1), 1_000)
        processor.queueInput(input)
        assertEquals(8_000, processor.output.remaining())
    }

    @Test
    fun flushClearsFilterMemory() {
        val a = enabled(strength = 0.4f)
        val b = enabled(strength = 0.4f)
        val format = AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT)
        a.configure(format)
        a.flush(AudioProcessor.StreamMetadata.DEFAULT)
        b.configure(format)
        b.flush(AudioProcessor.StreamMetadata.DEFAULT)

        a.queueInput(pcm16(Random(2), 44_100))
        a.output
        // B processes the same duration of silence.
        b.queueInput(silence16(44_100))
        b.output

        a.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val next = pcm16(Random(3), 4_410)
        val nextBytes = next.duplicate()
        a.queueInput(next)
        b.queueInput(nextBytes)
        assertArrayEquals(bytes(a.output), bytes(b.output))
    }

    @Test
    fun strengthSetBeforeConfigureIsUsed() {
        val processor = SpatializerAudioProcessor()
        processor.setEnabled(true)
        processor.setStrength(0.4f)
        processor.configure(AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        processor.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val input = pcm16(Random(4), 4_410)
        val inputFloats = shortsFrom(input.duplicate()).map { it / 32_768f }
        processor.queueInput(input)
        val out = floats(processor.output)
        assertNotEquals(inputFloats, out.toList())
    }

    @Test
    fun sinkPassesSpatialisedFloatWhenOn() {
        val out = RecordingSink()
        val spatializer = enabled(strength = 0.4f)
        val sink = FloatOutputSink(out, OutputRateProcessor(), spatializer)
        sink.configure(pcmConfig(C.ENCODING_PCM_16BIT))
        val input = pcm16(Random(5), 4_410)
        val reference = shortsFrom(input.duplicate()).map { it / 32_768f }
        assertTrue(sink.handleBuffer(input, 0, 1))
        assertEquals(44_100, out.format!!.sampleRate)
        assertEquals(C.ENCODING_PCM_FLOAT, out.format!!.pcmEncoding)
        assertEquals(reference.size, out.samples.size)
        assertNotEquals(reference, out.samples)
    }

    @Test
    fun sinkPassesInputUnchangedWhenOff() {
        val out = RecordingSink()
        val sink = FloatOutputSink(out, OutputRateProcessor(), SpatializerAudioProcessor())
        sink.configure(pcmConfig(C.ENCODING_PCM_16BIT))
        val input = pcm16(Random(6), 4_410)
        val reference = shortsFrom(input.duplicate()).map { it / 32_768f }
        assertTrue(sink.handleBuffer(input, 0, 1))
        assertEquals(reference, out.samples)
    }

    // Helpers

    private fun enabled(strength: Float? = null): SpatializerAudioProcessor =
        SpatializerAudioProcessor().apply {
            setEnabled(true)
            strength?.let(::setStrength)
        }

    private fun pcm16(random: Random, frames: Int): ByteBuffer {
        val values = IntArray(frames * 2) { random.nextInt(-32_768, 32_768) }
        return shortsLe(values)
    }

    private fun silence16(frames: Int): ByteBuffer = shortsLe(IntArray(frames * 2))

    private fun shortsLe(values: IntArray): ByteBuffer {
        val buffer = ByteBuffer.allocateDirect(values.size * 2).order(ByteOrder.LITTLE_ENDIAN)
        for (v in values) buffer.putShort(v.toShort())
        buffer.flip()
        return buffer
    }

    /** Reads 16-bit little-endian samples from [buffer] as ints, without consuming the caller's view. */
    private fun shortsFrom(buffer: ByteBuffer): IntArray {
        val view = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        return IntArray(view.remaining() / 2) { view.getShort().toInt() }
    }

    private fun floats(buffer: ByteBuffer): FloatArray {
        val view = buffer.duplicate().order(ByteOrder.nativeOrder())
        return FloatArray(view.remaining() / 4) { view.getFloat() }
    }

    private fun bytes(buffer: ByteBuffer): ByteArray {
        val view = buffer.duplicate()
        return ByteArray(view.remaining()).also { view.get(it) }
    }

    private fun pcmConfig(encoding: Int): AudioSink.AudioSinkConfig =
        AudioSink.AudioSinkConfig.Builder(
            Format.Builder().setSampleMimeType(MimeTypes.AUDIO_RAW).setPcmEncoding(encoding)
                .setSampleRate(44_100).setChannelCount(2).build(),
        ).build()

    /** Stands in for Android's audio output: records the format and every float sample it takes. */
    private class RecordingSink : AudioSink {
        var format: Format? = null
        val samples = ArrayList<Float>()

        override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
            format = audioSinkConfig.format
        }

        override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
            val view = buffer.duplicate().order(ByteOrder.nativeOrder())
            while (view.remaining() >= 4) samples += view.getFloat()
            buffer.position(buffer.limit())
            return true
        }

        override fun playToEndOfStream() = Unit
        override fun isEnded() = true
        override fun hasPendingData() = false
        override fun setListener(listener: AudioSink.Listener) = Unit
        override fun supportsFormat(format: Format) = true
        override fun getFormatSupport(format: Format) = AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY
        override fun getCurrentPositionUs(sourceEnded: Boolean) = 0L
        override fun play() = Unit
        override fun handleDiscontinuity() = Unit
        override fun setPlaybackParameters(playbackParameters: PlaybackParameters) = Unit
        override fun getPlaybackParameters() = PlaybackParameters.DEFAULT
        override fun setSkipSilenceEnabled(skipSilenceEnabled: Boolean) = Unit
        override fun getSkipSilenceEnabled() = false
        override fun setAudioAttributes(audioAttributes: AudioAttributes) = Unit
        override fun getAudioAttributes(): AudioAttributes? = null
        override fun setAudioSessionId(audioSessionId: Int) = Unit
        override fun setAuxEffectInfo(auxEffectInfo: AuxEffectInfo) = Unit
        override fun disableTunneling() = Unit
        override fun enableTunnelingV21() = Unit
        override fun getAudioTrackBufferSizeUs() = 0L
        override fun setVolume(volume: Float) = Unit
        override fun pause() = Unit
        override fun flush() = Unit
        override fun reset() = Unit
    }
}
