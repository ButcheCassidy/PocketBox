// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.ogg.OggExtractor
import io.github.butchecassidy.pocketbox.data.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec tests F1–F4: the extractors the player uses find exactly one audio track, and no video track,
 * in ALAC, Ogg Opus / Vorbis (with and without embedded cover art) and Matroska audio files.
 */
class AudioOnlyExtractionTest {
    private class Output : ExtractorOutput {
        val formats = HashMap<Int, Format>()
        val types = HashMap<Int, Int>()
        var samples = 0

        override fun track(id: Int, type: Int): TrackOutput {
            types[id] = type
            return object : TrackOutput {
                override fun format(format: Format) {
                    formats[id] = format
                }

                override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
                    val skip = ByteArray(length)
                    return input.read(skip, 0, length)
                }

                override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) = data.skipBytes(length)

                override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
                    samples++
                }
            }
        }

        override fun endTracks() = Unit
        override fun seekMap(seekMap: SeekMap) = Unit
    }

    private val warnings = ArrayList<String>()

    @org.junit.After
    fun restoreMedia3Logs() = androidx.media3.common.util.Log.setLogger(androidx.media3.common.util.Log.Logger.DEFAULT)

    @org.junit.Before
    fun captureMedia3Logs() {
        // The JVM stub of android.util.Log can't print, so collect Media3's messages for failure reports.
        androidx.media3.common.util.Log.setLogger(object : androidx.media3.common.util.Log.Logger {
            override fun d(tag: String, message: String, throwable: Throwable?) = Unit
            override fun i(tag: String, message: String, throwable: Throwable?) = Unit
            override fun w(tag: String, message: String, throwable: Throwable?) { warnings += "$tag: $message $throwable" }
            override fun e(tag: String, message: String, throwable: Throwable?) { warnings += "$tag: $message $throwable" }
        })
    }

    /**
     * Runs whichever of Media3's MP4, Ogg and Matroska extractors (the ones the player's default
     * factory picks for these files) recognises [name] over the whole file. The factory itself needs
     * android.net.Uri, which plain JVM tests don't have.
     */
    private fun extract(name: String): Output {
        val bytes = Fixtures.bytes(name)
        for (extractor in listOf(Mp4Extractor(), OggExtractor(), MatroskaExtractor())) {
            if (!extractor.sniff(input(bytes, 0))) continue
            val output = Output()
            extractor.init(output)
            val position = PositionHolder()
            var input = input(bytes, 0)
            var guard = 0
            while (guard++ < 10_000) {
                when (extractor.read(input, position)) {
                    Extractor.RESULT_END_OF_INPUT -> return output
                    Extractor.RESULT_SEEK -> input = input(bytes, position.position)
                }
            }
            error("$name: extractor didn't finish")
        }
        error("$name: no extractor recognised the file")
    }

    private fun input(bytes: ByteArray, from: Long): DefaultExtractorInput {
        var offset = from.toInt()
        val reader = DataReader { buffer, at, length ->
            if (offset >= bytes.size) C.RESULT_END_OF_INPUT
            else minOf(length, bytes.size - offset).also { n -> System.arraycopy(bytes, offset, buffer, at, n); offset += n }
        }
        return DefaultExtractorInput(reader, from, bytes.size.toLong())
    }

    private fun assertAudioOnly(name: String, mime: String) {
        val output = runCatching { extract(name) }.getOrElse { throw AssertionError("$name: $it; logs $warnings", it) }
        assertEquals("$name tracks ${output.types}", listOf(C.TRACK_TYPE_AUDIO), output.types.values.toList())
        val format = output.formats.values.single()
        assertEquals(name, mime, format.sampleMimeType)
        assertTrue("$name: ${format.sampleMimeType} is audio", MimeTypes.isAudio(format.sampleMimeType))
        assertTrue("$name produced samples", output.samples > 0)
    }

    @Test
    fun `F1 ALAC at 16-bit and 24-bit is one audio track`() {
        assertAudioOnly("tone_alac.m4a", MimeTypes.AUDIO_ALAC)
        assertAudioOnly("tone_alac24.m4a", MimeTypes.AUDIO_ALAC)
    }

    @Test
    fun `F2 Ogg Opus with and without cover art is audio only`() {
        assertAudioOnly("tone.opus", MimeTypes.AUDIO_OPUS)
        assertAudioOnly("tone_art.opus", MimeTypes.AUDIO_OPUS)
    }

    @Test
    fun `F3 Ogg Vorbis with embedded art is audio only`() {
        assertAudioOnly("tone.ogg", MimeTypes.AUDIO_VORBIS)
        assertAudioOnly("tone_art.ogg", MimeTypes.AUDIO_VORBIS)
    }

    @Test
    fun `F4 Matroska audio with Opus and with FLAC is audio only`() {
        assertAudioOnly("tone_flac.mka", MimeTypes.AUDIO_FLAC)
        assertAudioOnly("tone_opus.mka", MimeTypes.AUDIO_OPUS)
    }

    @Test
    fun `only ALAC is reordered, other formats keep Android's order`() {
        val decoders = listOf("c2.vendor" to false, "c2.android" to true)
        assertEquals(listOf("c2.android", "c2.vendor"), DecoderOrder.forMime(MimeTypes.AUDIO_ALAC, decoders) { it.second }.map { it.first })
        for (mime in listOf(MimeTypes.AUDIO_FLAC, MimeTypes.AUDIO_AAC, MimeTypes.AUDIO_MPEG, MimeTypes.AUDIO_OPUS)) {
            assertEquals(mime, decoders, DecoderOrder.forMime(mime, decoders) { it.second })
        }
    }

    @Test
    fun `ALAC prefers software decoders and keeps each group's order`() {
        val decoders = listOf("c2.vendor.alac" to false, "c2.android.alac" to true, "c2.other.alac" to false, "c2.sw2.alac" to true)
        assertEquals(
            listOf("c2.android.alac", "c2.sw2.alac", "c2.vendor.alac", "c2.other.alac"),
            DecoderOrder.softwareFirst(decoders) { it.second }.map { it.first },
        )
        assertEquals(emptyList<Pair<String, Boolean>>(), DecoderOrder.softwareFirst(emptyList<Pair<String, Boolean>>()) { it.second })
    }
}
