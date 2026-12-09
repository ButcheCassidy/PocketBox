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
import androidx.media3.extractor.mp4.Mp4Extractor
import io.github.butchecassidy.pocketbox.data.Fixtures
import io.github.butchecassidy.pocketbox.data.scan.integrity.IntegrityInspector
import io.github.butchecassidy.pocketbox.data.scan.tags.ArrayByteSource
import io.github.butchecassidy.pocketbox.data.scan.tags.AudioFileReader
import io.github.butchecassidy.pocketbox.domain.model.AudioCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** ALAC (and other MP4) files that a store or tagger prefixed with an ID3v2 tag are added and play. */
class Id3PrefixedMp4Test {
    private val plain = Fixtures.bytes("tone_alac.m4a")
    private val tag = id3Tag("Prefixed")
    private val prefixed = tag + plain

    @Test
    fun `scanner adds it with no integrity findings`() {
        assertEquals(emptyList<Any>(), IntegrityInspector.inspect(ArrayByteSource(prefixed)))
    }

    @Test
    fun `tag reader reads the ALAC stream after the tag`() {
        val parsed = AudioFileReader.read(ArrayByteSource(prefixed))
        assertNotNull("not recognised", parsed)
        val reference = AudioFileReader.read(ArrayByteSource(plain))!!
        assertEquals(AudioCodec.ALAC, parsed!!.stream.codec)
        assertEquals(reference.stream.durationMs, parsed.stream.durationMs)
        assertEquals(reference.stream.sampleRateHz, parsed.stream.sampleRateHz)
    }

    @Test
    fun `Media3's own MP4 parser refuses it, ours plays every sample`() {
        assertFalse(Mp4Extractor().sniff(input(prefixed, 0)))
        val ours = extract(Id3PrefixedMp4Extractor(Mp4Extractor()), prefixed)
        val reference = extract(Mp4Extractor(), plain)
        assertEquals(MimeTypes.AUDIO_ALAC, ours.format?.sampleMimeType)
        assertTrue(ours.samples > 0)
        assertEquals(reference.samples, ours.samples)
        assertEquals(reference.bytes, ours.bytes)
    }

    @Test
    fun `seek points are file positions`() {
        val ours = extract(Id3PrefixedMp4Extractor(Mp4Extractor()), prefixed)
        val reference = extract(Mp4Extractor(), plain)
        val shifted = ours.seekMap!!.getSeekPoints(500_000).first
        val original = reference.seekMap!!.getSeekPoints(500_000).first
        assertEquals(original.timeUs, shifted.timeUs)
        assertEquals(original.position + tag.size, shifted.position)
    }

    @Test
    fun `plain MP4, plain MP3 and a tag with no MP4 after it are left to the other parsers`() {
        assertFalse(Id3PrefixedMp4Extractor(Mp4Extractor()).sniff(input(plain, 0)))
        assertFalse(Id3PrefixedMp4Extractor(Mp4Extractor()).sniff(input(Fixtures.bytes("tone.mp3"), 0)))
        assertFalse(Id3PrefixedMp4Extractor(Mp4Extractor()).sniff(input(tag + ByteArray(64), 0)))
    }

    private class Output : ExtractorOutput {
        var format: Format? = null
        var samples = 0
        var bytes = 0L
        var seekMap: SeekMap? = null

        override fun track(id: Int, type: Int): TrackOutput = object : TrackOutput {
            override fun format(format: Format) {
                this@Output.format = format
            }

            override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
                val read = input.read(ByteArray(length), 0, length)
                if (read > 0) bytes += read
                return read
            }

            override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
                data.skipBytes(length)
                bytes += length
            }

            override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
                samples++
            }
        }

        override fun endTracks() = Unit

        override fun seekMap(seekMap: SeekMap) {
            this.seekMap = seekMap
        }
    }

    private fun extract(extractor: Extractor, bytes: ByteArray): Output {
        assertTrue("sniff", extractor.sniff(input(bytes, 0)))
        val output = Output()
        extractor.init(output)
        val position = PositionHolder()
        var input = input(bytes, 0)
        repeat(10_000) {
            when (extractor.read(input, position)) {
                Extractor.RESULT_END_OF_INPUT -> return output
                Extractor.RESULT_SEEK -> input = input(bytes, position.position)
            }
        }
        error("extractor didn't finish")
    }

    private fun input(bytes: ByteArray, from: Long): DefaultExtractorInput {
        var offset = from.toInt()
        val reader = DataReader { buffer, at, length ->
            if (offset >= bytes.size) C.RESULT_END_OF_INPUT
            else minOf(length, bytes.size - offset).also { n -> System.arraycopy(bytes, offset, buffer, at, n); offset += n }
        }
        return DefaultExtractorInput(reader, from, bytes.size.toLong())
    }

    /** An ID3v2.3 tag with one title frame and some padding, as stores write them. */
    private fun id3Tag(title: String): ByteArray {
        val text = byteArrayOf(0) + title.toByteArray(Charsets.ISO_8859_1)
        val frame = "TIT2".toByteArray() + int32(text.size) + byteArrayOf(0, 0) + text
        val body = frame + ByteArray(256)
        val size = body.size
        val synchsafe = byteArrayOf((size shr 21 and 0x7F).toByte(), (size shr 14 and 0x7F).toByte(), (size shr 7 and 0x7F).toByte(), (size and 0x7F).toByte())
        return "ID3".toByteArray() + byteArrayOf(3, 0, 0) + synchsafe + body
    }

    private fun int32(value: Int) = byteArrayOf((value shr 24).toByte(), (value shr 16).toByte(), (value shr 8).toByte(), value.toByte())
}
