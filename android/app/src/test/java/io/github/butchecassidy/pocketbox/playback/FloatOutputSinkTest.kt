// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.AudioAttributes
import androidx.media3.common.AuxEffectInfo
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.audio.AudioSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs

/** 1.2.1: everything reaches the sink as 32-bit float, exactly, with up-sampling in float. */
class FloatOutputSinkTest {
    /** Stands in for Android's audio output: records the format and every float sample it takes. */
    private class RecordingSink : AudioSink {
        var format: Format? = null
        val samples = ArrayList<Float>()
        var refuseNext = 0
        val buffers = ArrayList<ByteBuffer>()
        var endOfStream = false

        override fun configure(audioSinkConfig: AudioSink.AudioSinkConfig) {
            format = audioSinkConfig.format
        }

        override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
            buffers += buffer
            if (refuseNext > 0) {
                refuseNext--
                return false
            }
            val view = buffer.duplicate().order(ByteOrder.nativeOrder())
            while (view.remaining() >= 4) samples += view.getFloat()
            buffer.position(buffer.limit())
            return true
        }

        override fun playToEndOfStream() {
            endOfStream = true
        }

        override fun isEnded() = endOfStream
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

    private fun pcm(encoding: Int, rate: Int = 44_100, channels: Int = 2, delay: Int = 0, padding: Int = 0): AudioSink.AudioSinkConfig =
        AudioSink.AudioSinkConfig.Builder(
            Format.Builder().setSampleMimeType(MimeTypes.AUDIO_RAW).setPcmEncoding(encoding).setSampleRate(rate)
                .setChannelCount(channels).setEncoderDelay(delay).setEncoderPadding(padding).build(),
        ).build()

    private fun buffer(vararg bytes: Int): ByteBuffer =
        ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).apply { bytes.forEach { put(it.toByte()) }; flip() }

    @Test
    fun `16-bit samples become float exactly, frame for frame`() {
        val out = RecordingSink()
        val sink = FloatOutputSink(out, OutputRateProcessor())
        sink.configure(pcm(C.ENCODING_PCM_16BIT))
        assertEquals(C.ENCODING_PCM_FLOAT, out.format!!.pcmEncoding)
        assertEquals(44_100, out.format!!.sampleRate)
        // 0x4000 = 0.5, 0x8000 = −1, 0x7FFF = 32767/32768, 0x0001 = 1/32768 (little-endian).
        assertTrue(sink.handleBuffer(buffer(0x00, 0x40, 0x00, 0x80, 0xFF, 0x7F, 0x01, 0x00), 0, 1))
        assertEquals(listOf(0.5f, -1f, 32_767f / 32_768f, 1f / 32_768f), out.samples)
    }

    @Test
    fun `a 24-bit detail below the 16-bit floor survives to the output`() {
        val out = RecordingSink()
        val sink = FloatOutputSink(out, OutputRateProcessor())
        sink.configure(pcm(C.ENCODING_PCM_24BIT, channels = 1))
        // 1 LSB of 24-bit (1/8388608) is 256 times smaller than 16-bit can express; then full scale ±.
        assertTrue(sink.handleBuffer(buffer(0x01, 0x00, 0x00, 0xFF, 0xFF, 0x7F, 0x00, 0x00, 0x80), 0, 1))
        assertEquals(1f / 8_388_608f, out.samples[0])
        assertEquals(8_388_607f / 8_388_608f, out.samples[1])
        assertEquals(-1f, out.samples[2])
    }

    @Test
    fun `big-endian AIFF samples are read the right way round`() {
        val out = RecordingSink()
        val sink = FloatOutputSink(out, OutputRateProcessor())
        sink.configure(pcm(C.ENCODING_PCM_24BIT_BIG_ENDIAN, channels = 1))
        assertTrue(sink.handleBuffer(buffer(0x40, 0x00, 0x00), 0, 1))
        assertEquals(listOf(0.5f), out.samples)
        sink.configure(pcm(C.ENCODING_PCM_16BIT_BIG_ENDIAN, channels = 1))
        assertTrue(sink.handleBuffer(buffer(0xC0, 0x00), 0, 1))
        assertEquals(-0.5f, out.samples.last())
    }

    @Test
    fun `a busy output gets the same converted buffer again, and nothing is lost`() {
        val out = RecordingSink().apply { refuseNext = 1 }
        val sink = FloatOutputSink(out, OutputRateProcessor())
        sink.configure(pcm(C.ENCODING_PCM_16BIT, channels = 1))
        val input = buffer(0x00, 0x40)
        assertFalse(sink.handleBuffer(input, 0, 1))
        assertFalse(sink.hasPendingData() && out.samples.isNotEmpty())
        assertTrue(sink.handleBuffer(input, 0, 1))
        assertSame(out.buffers[0], out.buffers[1])
        assertEquals(listOf(0.5f), out.samples)
    }

    @Test
    fun `up-sampling runs in float, scales gapless trims, and flushes its tail at the end`() {
        val out = RecordingSink()
        val sink = FloatOutputSink(out, OutputRateProcessor(96_000))
        sink.configure(pcm(C.ENCODING_PCM_16BIT, rate = 48_000, channels = 1, delay = 1_000, padding = 500))
        assertEquals(C.ENCODING_PCM_FLOAT, out.format!!.pcmEncoding)
        assertEquals(96_000, out.format!!.sampleRate)
        assertEquals(2_000, out.format!!.encoderDelay)
        assertEquals(1_000, out.format!!.encoderPadding)
        val frames = 4_800
        val input = ByteBuffer.allocateDirect(frames * 2).order(ByteOrder.nativeOrder())
        repeat(frames) { input.putShort(8_192) } // a constant 0.25
        input.flip()
        assertTrue(sink.handleBuffer(input, 0, 1))
        repeat(10) { sink.playToEndOfStream() }
        assertTrue(out.endOfStream)
        assertTrue(sink.isEnded)
        // Twice the frames out, and the steady middle is still 0.25 (float all the way, no 16-bit rounding).
        assertTrue("got ${out.samples.size}", abs(out.samples.size - 2 * frames) <= 2)
        val middle = out.samples[out.samples.size / 2]
        assertTrue("middle $middle", abs(middle - 0.25f) < 1e-4f)
    }

    @Test
    fun `non-PCM input passes straight through`() {
        val out = RecordingSink()
        val sink = FloatOutputSink(out, OutputRateProcessor())
        val ac3 = AudioSink.AudioSinkConfig.Builder(Format.Builder().setSampleMimeType(MimeTypes.AUDIO_AC3).setSampleRate(48_000).setChannelCount(2).build()).build()
        sink.configure(ac3)
        assertEquals(MimeTypes.AUDIO_AC3, out.format!!.sampleMimeType)
    }

    @Test
    fun `float from the decoder goes straight through untouched`() {
        val out = RecordingSink()
        val sink = FloatOutputSink(out, OutputRateProcessor())
        sink.configure(pcm(C.ENCODING_PCM_FLOAT, channels = 1))
        val input = ByteBuffer.allocateDirect(4).order(ByteOrder.nativeOrder()).putFloat(0.123f).apply { flip() }
        assertTrue(sink.handleBuffer(input, 0, 1))
        assertSame(input, out.buffers.single())
        assertEquals(listOf(0.123f), out.samples)
    }
}
