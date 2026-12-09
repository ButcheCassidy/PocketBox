// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.C
import androidx.media3.common.DataReader
import androidx.media3.common.Format
import androidx.media3.common.ParserException
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.extractor.DefaultExtractorInput
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.amr.AmrExtractor
import androidx.media3.extractor.flac.FlacExtractor
import androidx.media3.extractor.flv.FlvExtractor
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.ogg.OggExtractor
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.extractor.ts.PsExtractor
import androidx.media3.extractor.text.SubtitleParser
import io.github.butchecassidy.pocketbox.data.Fixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Fuzz findings C, D and F2 (1.2.1): the guard stops stuck or negative-size parsing; normal files are untouched. */
class GuardedExtractorTest {
    private class Output : ExtractorOutput {
        var samples = 0

        override fun track(id: Int, type: Int): TrackOutput = object : TrackOutput {
            override fun format(format: Format) = Unit
            override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int =
                input.read(ByteArray(length), 0, length)
            override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) = data.skipBytes(length)
            override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
                samples++
            }
        }

        override fun endTracks() = Unit
        override fun seekMap(seekMap: SeekMap) = Unit
    }

    @org.junit.Before
    fun quietMedia3Logs() {
        // The JVM stub of android.util.Log returns null stack traces, which Media3's default logger can't print.
        androidx.media3.common.util.Log.setLogger(object : androidx.media3.common.util.Log.Logger {
            override fun d(tag: String, message: String, throwable: Throwable?) = Unit
            override fun i(tag: String, message: String, throwable: Throwable?) = Unit
            override fun w(tag: String, message: String, throwable: Throwable?) = Unit
            override fun e(tag: String, message: String, throwable: Throwable?) = Unit
        })
    }

    @org.junit.After
    fun restoreMedia3Logs() = androidx.media3.common.util.Log.setLogger(androidx.media3.common.util.Log.Logger.DEFAULT)

    private fun input(bytes: ByteArray, from: Long): DefaultExtractorInput {
        var offset = from.toInt()
        val reader = DataReader { buffer, at, length ->
            if (offset >= bytes.size) C.RESULT_END_OF_INPUT
            else minOf(length, bytes.size - offset).also { n -> System.arraycopy(bytes, offset, buffer, at, n); offset += n }
        }
        return DefaultExtractorInput(reader, from, bytes.size.toLong())
    }

    /** Runs [extractor] (wrapped in the guard) over the whole file; returns the number of samples. */
    private fun run(extractor: Extractor, bytes: ByteArray): Int {
        val guarded = GuardedExtractor(extractor)
        assertTrue("${extractor.javaClass.simpleName} recognises the file", guarded.sniff(input(bytes, 0)))
        val output = Output()
        guarded.init(output)
        val position = PositionHolder()
        var input = input(bytes, 0)
        repeat(1_000_000) {
            when (guarded.read(input, position)) {
                Extractor.RESULT_END_OF_INPUT -> return output.samples
                Extractor.RESULT_SEEK -> input = input(bytes, position.position)
            }
        }
        error("extractor didn't finish")
    }

    @Test
    fun `normal files play through the guard with art decoding off`() {
        assertTrue(run(FlacExtractor(FlacExtractor.FLAG_DISABLE_ARTWORK_METADATA), Fixtures.bytes("tone.flac")) > 0)
        assertTrue(run(Mp3Extractor(Mp3Extractor.FLAG_DISABLE_ARTWORK_METADATA), Fixtures.bytes("tone.mp3")) > 0)
        assertTrue(run(Mp4Extractor(SubtitleParser.Factory.UNSUPPORTED, Mp4Extractor.FLAG_DISABLE_ARTWORK_METADATA), Fixtures.bytes("tone.m4a")) > 0)
        assertTrue(run(Mp4Extractor(SubtitleParser.Factory.UNSUPPORTED, Mp4Extractor.FLAG_DISABLE_ARTWORK_METADATA), Fixtures.bytes("tone_alac24.m4a")) > 0)
        assertTrue(run(OggExtractor(), Fixtures.bytes("tone_art.ogg")) > 0)
        assertTrue(run(OggExtractor(), Fixtures.bytes("tone.opus")) > 0)
        // WAV is left out: Media3's WAV parser needs android.util.Pair, which JVM tests only have as a stub.
        assertTrue(run(MatroskaExtractor(SubtitleParser.Factory.UNSUPPORTED), Fixtures.bytes("tone_flac.mka")) > 0)
        assertTrue(run(AiffExtractor(), Fixtures.bytes("tone.aiff")) > 0)
    }

    @Test
    fun `valid raw AAC plays every frame`() {
        assertEquals(40, run(AdtsExtractor(), Fixtures.adts(List(40) { 400 })))
    }

    @Test(timeout = 10_000)
    fun `raw AAC with a frame shorter than its header fails instead of looping`() {
        // Enough good frames first for Media3 to recognise the file, as in the fuzz reproducer.
        val bytes = Fixtures.adts(List(30) { 400 } + 3 + List(5) { 400 })
        assertThrows(ParserException::class.java) { run(AdtsExtractor(), bytes) }
    }

    @Test(timeout = 10_000)
    fun `a parser that keeps reading without moving forward is stopped`() {
        val stuck = object : Extractor {
            override fun sniff(input: ExtractorInput) = true
            override fun init(output: ExtractorOutput) = Unit
            override fun read(input: ExtractorInput, seekPosition: PositionHolder) = Extractor.RESULT_CONTINUE
            override fun seek(position: Long, timeUs: Long) = Unit
            override fun release() = Unit
        }
        assertThrows(ParserException::class.java) { run(stuck, ByteArray(16)) }
    }

    @Test
    fun `only audio parsers are allowed, video and picture parsers are left out`() {
        assertEquals(
            listOf(
                "FlacExtractor", "WavExtractor", "FragmentedMp4Extractor", "Mp4Extractor", "OggExtractor", "MatroskaExtractor",
                "AmrExtractor", "AdtsExtractor", "Ac3Extractor", "Ac4Extractor", "Mp3Extractor",
            ),
            PocketExtractorsFactory.allowed.map { it.simpleName },
        )
        // Media3's own factory needs android.net.Uri, which JVM tests lack, so the filter is fed directly.
        val built = PocketExtractorsFactory().keep(
            arrayOf(FlacExtractor(), AmrExtractor(), PsExtractor(), Mp3Extractor(), FlvExtractor(), AdtsExtractor()),
        )
        assertTrue(built.all { it is GuardedExtractor })
        assertEquals(
            listOf("FlacExtractor", "AmrExtractor", "Mp3Extractor", "AdtsExtractor", "AiffExtractor"),
            built.map { it.underlyingImplementation.javaClass.simpleName },
        )
    }

    @Test(timeout = 10_000)
    fun `a parser that keeps going back to the same place is stopped`() {
        val loopsBack = object : Extractor {
            override fun sniff(input: ExtractorInput) = true
            override fun init(output: ExtractorOutput) = Unit
            override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
                input.skipFully(4)
                seekPosition.position = 8
                return Extractor.RESULT_SEEK
            }
            override fun seek(position: Long, timeUs: Long) = Unit
            override fun release() = Unit
        }
        assertThrows(ParserException::class.java) { run(loopsBack, ByteArray(64)) }
    }

    @Test(timeout = 10_000)
    fun `an MP4 tag box of size 0 fails instead of looping, and normal tags still play`() {
        val m4a = Fixtures.bytes("tone.m4a")
        assertTrue(run(Mp4Extractor(SubtitleParser.Factory.UNSUPPORTED, 0), Fixtures.m4aWithUdtaChild(m4a, 8)) > 0)
        assertThrows(ParserException::class.java) {
            run(Mp4Extractor(SubtitleParser.Factory.UNSUPPORTED, 0), Fixtures.m4aWithUdtaChild(m4a, 0))
        }
    }
}
