// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import io.github.butchecassidy.pocketbox.domain.model.UpsampleRate
import io.github.butchecassidy.pocketbox.domain.model.UserSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** The up-sampling switch: off means nothing is converted, on means every song is. */
class UpsamplingSwitchTest {
    private val cd = AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT)

    @Test
    fun `switch off means no output rate, whatever rate is picked`() {
        for (rate in UpsampleRate.entries) {
            val setup = AudioSetup.of(UserSettings(upsampling = false, upsampleRate = rate))
            assertNull(setup.outputRateHz)
            assertTrue("full resolution when nothing needs processing", setup.highResOutput)
        }
    }

    @Test
    fun `switch on means the picked rate`() {
        assertEquals(48_000, AudioSetup.of(UserSettings(upsampling = true, upsampleRate = UpsampleRate.HZ_48000)).outputRateHz)
        assertEquals(96_000, AudioSetup.of(UserSettings(upsampling = true, upsampleRate = UpsampleRate.HZ_96000)).outputRateHz)
        // 1.2.1: up-sampling runs in float, so the output stays 32-bit float.
        assertTrue(AudioSetup.of(UserSettings(upsampling = true)).highResOutput)
        assertTrue(AudioSetup.of(UserSettings(upsampling = true)).floatProcessing)
    }

    @Test
    fun `bit-perfect output overrides the switch`() {
        val setup = AudioSetup.of(UserSettings(upsampling = true, upsampleRate = UpsampleRate.HZ_96000, bitPerfect = true))
        assertNull(setup.outputRateHz)
        assertTrue(setup.highResOutput)
        assertFalse("bit-perfect keeps the file's own format", setup.floatProcessing)
    }

    @Test
    fun `speed and pitch keep 32-bit float output (1_2_1)`() {
        for (settings in listOf(UserSettings(playbackSpeed = 1.25f), UserSettings(playbackPitch = 0.9f), UserSettings())) {
            assertTrue(AudioSetup.of(settings).highResOutput)
            assertTrue(AudioSetup.of(settings).floatProcessing)
        }
    }

    @Test
    fun `audiobook silence skipping keeps the processed path so it works on 24-bit files`() {
        assertFalse(AudioSetup.of(UserSettings(skipSilenceInBooks = true)).highResOutput)
        assertFalse(AudioSetup.of(UserSettings(skipSilenceInBooks = true)).floatProcessing)
        assertNull(AudioSetup.of(UserSettings(skipSilenceInBooks = true)).outputRateHz)
    }

    @Test
    fun `processor with the switch off is a pass-through`() {
        val processor = OutputRateProcessor(targetRateHz = null)
        assertEquals(AudioFormat.NOT_SET, processor.configure(cd))
        processor.flush()
        assertFalse(processor.isActive)
    }

    @Test
    fun `processor with the switch on converts 44_1 to 96 kHz`() {
        val processor = OutputRateProcessor(targetRateHz = 96_000)
        assertEquals(AudioFormat(96_000, 2, C.ENCODING_PCM_16BIT), processor.configure(cd))
        processor.flush()
        assertTrue(processor.isActive)
        val frames = 44_100
        val written = run(processor, frames)
        assertEquals(96_000.0, written.toDouble(), 2.0)
    }

    @Test
    fun `turning the switch off and back on takes effect at the next reconfigure`() {
        val processor = OutputRateProcessor(targetRateHz = 48_000)
        processor.configure(cd)
        processor.flush()
        assertTrue(processor.isActive)

        processor.targetRateHz = null
        assertEquals(AudioFormat.NOT_SET, processor.configure(cd))
        processor.flush()
        assertFalse(processor.isActive)

        processor.targetRateHz = 96_000
        processor.configure(cd)
        processor.flush()
        assertTrue(processor.isActive)
    }

    @Test
    fun `a song already at the target rate is not touched`() {
        val processor = OutputRateProcessor(targetRateHz = 48_000)
        assertEquals(AudioFormat.NOT_SET, processor.configure(AudioFormat(48_000, 2, C.ENCODING_PCM_16BIT)))
    }

    @Test
    fun `status says off when the switch is off and converted only once the output runs at the target`() {
        assertEquals(OutputRateStatus.Off, OutputRateStatus.of(false, UpsampleRate.HZ_96000, false, 44_100, 48_000))
        assertEquals(OutputRateStatus.OverriddenByBitPerfect, OutputRateStatus.of(true, UpsampleRate.HZ_96000, true, 44_100, 44_100))
        assertEquals(OutputRateStatus.Converted(44_100, 96_000), OutputRateStatus.of(true, UpsampleRate.HZ_96000, false, 44_100, 96_000))
        assertEquals(OutputRateStatus.NotNeeded(48_000), OutputRateStatus.of(true, UpsampleRate.HZ_48000, false, 48_000, 48_000))
        assertEquals(OutputRateStatus.Pending(96_000), OutputRateStatus.of(true, UpsampleRate.HZ_96000, false, 44_100, null))
        assertEquals(OutputRateStatus.Pending(96_000), OutputRateStatus.of(true, UpsampleRate.HZ_96000, false, 44_100, 44_100))
    }

    /** Feeds one second of a stereo 1 kHz tone through [processor]; returns the frames it wrote. */
    private fun run(processor: OutputRateProcessor, frames: Int): Int {
        val input = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
        for (i in 0 until frames) {
            val v = (sin(2 * PI * 1000 * i / 44_100) * 16_000).roundToInt().toShort()
            input.putShort(v).putShort(v)
        }
        input.flip()
        var bytes = 0
        processor.queueInput(input)
        bytes += processor.output.remaining()
        processor.queueEndOfStream()
        bytes += processor.output.remaining()
        return bytes / 4
    }
}
