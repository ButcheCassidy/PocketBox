// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.data

import io.github.butchecassidy.pocketbox.data.scan.tags.ArrayByteSource
import io.github.butchecassidy.pocketbox.data.scan.tags.AudioFileReader
import io.github.butchecassidy.pocketbox.data.scan.tags.RawTags
import io.github.butchecassidy.pocketbox.data.scan.tags.ReadOptions
import io.github.butchecassidy.pocketbox.domain.model.AudioCodec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import io.github.butchecassidy.pocketbox.data.scan.tags.MalformedAudioException
import org.junit.Test

/** Reads real (tiny) files of every supported container with Pocket Box's own tag readers. */
class TagReaderFixtureTest {
    private fun read(name: String, options: ReadOptions = ReadOptions.SCAN) =
        requireNotNull(AudioFileReader.read(ArrayByteSource(Fixtures.bytes(name)), options)) { "$name was not recognised" }

    @Test
    fun `every container gives codec, rate, channels, duration and tags`() {
        val expected = mapOf(
            "tone.mp3" to (AudioCodec.MP3 to 22_050),
            "tone.flac" to (AudioCodec.FLAC to 22_050),
            "tone.ogg" to (AudioCodec.VORBIS to 22_050),
            "tone.opus" to (AudioCodec.OPUS to 48_000),
            "tone.m4a" to (AudioCodec.AAC to 22_050),
            "tone.wav" to (AudioCodec.WAV_PCM to 8_000),
            "tone.aiff" to (AudioCodec.AIFF to 8_000),
        )
        for ((name, codecAndRate) in expected) {
            val parsed = read(name)
            assertEquals(name, codecAndRate.first, parsed.stream.codec)
            assertEquals(name, codecAndRate.second, parsed.stream.sampleRateHz)
            assertEquals(name, 1, parsed.stream.channels)
            val duration = parsed.stream.durationMs
            assertNotNull(name, duration)
            assertTrue("$name lasts $duration ms", duration!! in 200L..700L)
            assertEquals(name, "Fixture", parsed.tags.first(RawTags.TITLE))
            assertEquals(name, "Tester", parsed.tags.first(RawTags.ARTIST))
        }
    }

    @Test
    fun `embedded covers are found and read only when asked`() {
        val cover = Fixtures.bytes("cover.png")
        for (name in listOf("tone.mp3", "tone.flac", "tone.m4a")) {
            val scan = read(name)
            assertTrue(name, scan.tags.hasPicture)
            assertNull(name, scan.tags.picture)
            assertArrayEquals(name, cover, read(name, ReadOptions.PICTURE).tags.picture?.data)
        }
    }

    @Test
    fun `truncated and random files never crash`() {
        for (name in Fixtures.audioFiles) {
            val bytes = Fixtures.bytes(name)
            for (cut in listOf(4, 12, 64, bytes.size / 2)) {
                runCatching { AudioFileReader.read(ArrayByteSource(bytes.copyOf(cut))) }
                    .onFailure { assertTrue("$name cut at $cut threw ${it.javaClass.simpleName}", it is java.io.IOException) }
            }
        }
        assertNull(AudioFileReader.read(ArrayByteSource(ByteArray(4096) { (it * 31).toByte() })))
    }

    @Test
    fun `an Ogg Vorbis header claiming a sample rate of 0 reads without a duration (fuzz finding I)`() {
        val bytes = Fixtures.bytes("tone.ogg")
        val ident = (0 until bytes.size - 7).first { i -> bytes[i].toInt() == 1 && String(bytes, i + 1, 6, Charsets.ISO_8859_1) == "vorbis" }
        for (k in 0 until 4) bytes[ident + 12 + k] = 0
        val parsed = requireNotNull(AudioFileReader.read(ArrayByteSource(bytes)))
        assertNull(parsed.stream.durationMs)
    }

    @Test(timeout = 10_000)
    fun `an MP4 box with a 64-bit size near the maximum is rejected cleanly (fuzz finding 6_4)`() {
        val huge = Fixtures.be32(1) + "moov".toByteArray() + Fixtures.be32(0x7FFFFFFF) + Fixtures.be32(-16)
        val bytes = Fixtures.bytes("tone.m4a")
        // Keep the file's own 'ftyp' box, then a 'moov' box whose 64-bit size would overflow "at + size".
        val ftypEnd = (0 until 4).fold(0) { acc, k -> (acc shl 8) or (bytes[k].toInt() and 0xFF) }
        val crafted = bytes.copyOfRange(0, ftypEnd) + huge + ByteArray(64)
        runCatching { AudioFileReader.read(ArrayByteSource(crafted)) }.exceptionOrNull()?.let {
            assertTrue("only a malformed-file error is allowed, got $it", it is MalformedAudioException)
        }
    }
}
