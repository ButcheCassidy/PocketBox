// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.data

import io.github.butchecassidy.pocketbox.data.Fixtures.apic
import io.github.butchecassidy.pocketbox.data.Fixtures.id3v23
import io.github.butchecassidy.pocketbox.data.Fixtures.le32
import io.github.butchecassidy.pocketbox.data.Fixtures.text
import io.github.butchecassidy.pocketbox.data.Fixtures.zipLike
import io.github.butchecassidy.pocketbox.data.scan.integrity.IntegrityFinding
import io.github.butchecassidy.pocketbox.data.scan.integrity.IntegrityInspector
import io.github.butchecassidy.pocketbox.data.scan.integrity.IntegrityIssue
import io.github.butchecassidy.pocketbox.data.scan.tags.ArrayByteSource
import io.github.butchecassidy.pocketbox.data.scan.tags.Mp4TagBoxes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IntegrityInspectorTest {
    private fun issues(bytes: ByteArray): Set<IntegrityIssue> = IntegrityInspector.inspect(ArrayByteSource(bytes)).map { it.issue }.toSet()

    private fun assertFound(bytes: ByteArray, vararg expected: IntegrityIssue) {
        val found = issues(bytes)
        expected.forEach { assertTrue("expected $it, found $found", it in found) }
    }

    @Test
    fun `normal files pass with no findings`() {
        for (name in Fixtures.audioFiles) {
            assertEquals(name, emptyList<IntegrityFinding>(), IntegrityInspector.inspect(ArrayByteSource(Fixtures.bytes(name))))
        }
    }

    @Test
    fun `an archive appended after the music is found in every format`() {
        for (name in Fixtures.audioFiles) {
            assertFound(Fixtures.bytes(name) + zipLike, IntegrityIssue.PROGRAM_CODE)
        }
        assertFound(Fixtures.bytes("tone.mp3") + zipLike, IntegrityIssue.DATA_AFTER_AUDIO)
        assertFound(Fixtures.bytes("tone.flac") + zipLike, IntegrityIssue.DATA_AFTER_AUDIO)
        assertFound(Fixtures.bytes("tone.ogg") + zipLike, IntegrityIssue.DATA_AFTER_AUDIO)
        assertFound(Fixtures.bytes("tone.wav") + zipLike, IntegrityIssue.DATA_AFTER_AUDIO)
    }

    @Test
    fun `trailing zero bytes and an ID3v1 tag are normal`() {
        val id3v1 = "TAG".toByteArray() + ByteArray(125)
        assertEquals(emptySet<IntegrityIssue>(), issues(Fixtures.bytes("tone.mp3") + ByteArray(300) + id3v1))
        assertEquals(emptySet<IntegrityIssue>(), issues(Fixtures.bytes("tone.flac") + id3v1))
    }

    @Test
    fun `an embedded file object in the tag is found`() {
        val geob = byteArrayOf(0) + "application/octet-stream".toByteArray() + byteArrayOf(0) + "x.bin".toByteArray() + byteArrayOf(0, 0) + zipLike
        assertFound(id3v23("GEOB" to geob) + Fixtures.bytes("tone.mp3"), IntegrityIssue.EMBEDDED_FILE, IntegrityIssue.PROGRAM_CODE)
    }

    @Test
    fun `album art must be a picture with nothing hidden after it`() {
        val cover = Fixtures.bytes("cover.png")
        assertEquals(emptySet<IntegrityIssue>(), issues(id3v23("APIC" to apic(cover)) + Fixtures.bytes("tone.mp3")))
        assertFound(id3v23("APIC" to apic(cover + zipLike)) + Fixtures.bytes("tone.mp3"), IntegrityIssue.DATA_AFTER_PICTURE, IntegrityIssue.PROGRAM_CODE)
        val elf = byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()) + ByteArray(64)
        assertFound(id3v23("APIC" to apic(elf)) + Fixtures.bytes("tone.mp3"), IntegrityIssue.NOT_A_PICTURE, IntegrityIssue.PROGRAM_CODE)
    }

    @Test
    fun `script code in a text tag is found`() {
        assertFound(id3v23("TIT2" to text("Song<script>alert(1)</script>")) + Fixtures.bytes("tone.mp3"), IntegrityIssue.SCRIPT_IN_TAGS)
    }

    @Test
    fun `filled-in tag padding is found`() {
        val tag = id3v23("TIT2" to text("Song"))
        val padded = tag.copyOf(tag.size + 64).also { it[it.size - 10] = 1 }
        val size = padded.size - 10
        padded[6] = (size shr 21 and 0x7F).toByte(); padded[7] = (size shr 14 and 0x7F).toByte()
        padded[8] = (size shr 7 and 0x7F).toByte(); padded[9] = (size and 0x7F).toByte()
        assertFound(padded + Fixtures.bytes("tone.mp3"), IntegrityIssue.HIDDEN_IN_PADDING)
    }

    @Test
    fun `a FLAC application block is another program's data`() {
        val flac = Fixtures.bytes("tone.flac")
        // Insert after STREAMINFO (4-byte marker + 4-byte header + 34 bytes); STREAMINFO is never the last block here.
        val block = byteArrayOf(2, 0, 0, 8) + "TEST".toByteArray() + byteArrayOf(1, 2, 3, 4)
        val tampered = flac.copyOfRange(0, 42) + block + flac.copyOfRange(42, flac.size)
        assertFound(tampered, IntegrityIssue.APPLICATION_DATA)
    }

    @Test
    fun `a large unknown WAV chunk inside the file is found`() {
        val wav = Fixtures.bytes("tone.wav")
        val chunk = "zzzz".toByteArray() + le32(70_000) + ByteArray(70_000)
        val tampered = wav + chunk
        val riffSize = tampered.size - 8
        le32(riffSize).copyInto(tampered, 4)
        assertFound(tampered, IntegrityIssue.UNKNOWN_BLOCK)
    }

    @Test
    fun `MP4 data outside the box structure is found`() {
        val junk = byteArrayOf(0, 0, 0x10, 0) + byteArrayOf(1, 2, 3, 4) + ByteArray(64) { 9 }
        assertFound(Fixtures.bytes("tone.m4a") + junk, IntegrityIssue.UNKNOWN_BLOCK)
    }

    @Test
    fun `findings survive the round trip through the database text`() {
        val findings = listOf(IntegrityFinding(IntegrityIssue.EMBEDDED_FILE, "ID3 GEOB frame"), IntegrityFinding(IntegrityIssue.PROGRAM_CODE, "a ZIP archive in x"))
        assertEquals(findings, IntegrityFinding.decodeAll(IntegrityFinding.encodeAll(findings)))
    }

    @Test
    fun `clean raw AAC passes, with or without an ID3 tag in front`() {
        val aac = Fixtures.adts(List(50) { 300 })
        assertEquals(emptyList<IntegrityFinding>(), IntegrityInspector.inspect(ArrayByteSource(aac)))
        val tagged = Fixtures.id3v23("TIT2" to Fixtures.text("Song")) + aac
        assertEquals(emptyList<IntegrityFinding>(), IntegrityInspector.inspect(ArrayByteSource(tagged)))
    }

    @Test
    fun `raw AAC with a frame shorter than its header is held back as damaged (fuzz finding C)`() {
        assertFound(Fixtures.adts(List(30) { 300 } + 3 + List(5) { 300 }), IntegrityIssue.DAMAGED)
        assertFound(Fixtures.adts(List(30) { 300 } + 0), IntegrityIssue.DAMAGED)
    }

    @Test
    fun `raw AAC with an archive after the last frame is found`() {
        assertFound(Fixtures.adts(List(50) { 300 }) + zipLike, IntegrityIssue.PROGRAM_CODE)
    }

    // ---- Fuzz finding H (1.2.1): code hidden in tag and metadata regions that used to pass unscanned ----

    private val elf = byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte()) + ByteArray(32)
    private val script = "#!/bin/sh\necho hidden\n".toByteArray()

    @Test
    fun `code in an ID3 comment or text frame is found`() {
        val comment = byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + zipLike
        assertFound(Fixtures.id3v23("COMM" to comment) + Fixtures.bytes("tone.mp3"), IntegrityIssue.PROGRAM_CODE)
        assertFound(Fixtures.id3v23("TXXX" to (byteArrayOf(0) + elf)) + Fixtures.bytes("tone.mp3"), IntegrityIssue.PROGRAM_CODE)
    }

    @Test
    fun `a shell script in an APE text item is found`() {
        val key = "Comment".toByteArray() + byteArrayOf(0)
        val item = Fixtures.le32(script.size) + Fixtures.le32(0) + key + script
        val footer = "APETAGEX".toByteArray() + Fixtures.le32(2000) + Fixtures.le32(item.size + 32) + Fixtures.le32(1) + Fixtures.le32(0) + ByteArray(8)
        assertFound(Fixtures.bytes("tone.mp3") + item + footer, IntegrityIssue.PROGRAM_CODE)
    }

    @Test
    fun `code in a FLAC seek table block is found`() {
        val flac = Fixtures.bytes("tone.flac")
        val body = elf.copyOf(36)
        val block = byteArrayOf(3, 0, 0, body.size.toByte()) + body
        // Right after STREAMINFO (4-byte marker, 4-byte header, 34 bytes), which isn't the last block here.
        assertFound(flac.copyOfRange(0, 42) + block + flac.copyOfRange(42, flac.size), IntegrityIssue.PROGRAM_CODE)
    }

    @Test
    fun `an Ogg page of an unannounced stream tacked on at the end is checked`() {
        val header = "OggS".toByteArray() + byteArrayOf(0, 0) + ByteArray(8) + Fixtures.le32(0x5EC7E7) + Fixtures.le32(0) + ByteArray(4) +
            byteArrayOf(1, zipLike.size.toByte())
        assertFound(Fixtures.bytes("tone.ogg") + header + zipLike, IntegrityIssue.PROGRAM_CODE)
    }

    @Test
    fun `a shell script in a normal WAV chunk is found`() {
        val wav = Fixtures.bytes("tone.wav")
        val chunk = "LIST".toByteArray() + Fixtures.le32(script.size) + script + if (script.size % 2 == 1) byteArrayOf(0) else byteArrayOf()
        val riffSize = (0 until 4).fold(0) { acc, k -> acc or ((wav[4 + k].toInt() and 0xFF) shl (8 * k)) }
        val crafted = wav.copyOfRange(0, 4) + Fixtures.le32(riffSize + chunk.size) + wav.copyOfRange(8, 12) + chunk + wav.copyOfRange(12, wav.size)
        assertFound(crafted, IntegrityIssue.PROGRAM_CODE)
    }

    @Test
    fun `code in an MP4 user-data box is found`() {
        val udta = Fixtures.be32(8 + zipLike.size) + "udta".toByteArray() + zipLike
        assertFound(Fixtures.bytes("tone.m4a") + udta, IntegrityIssue.PROGRAM_CODE)
    }

    @Test
    fun `an MP4 tag box the player would loop on is held back as damaged`() {
        val m4a = Fixtures.bytes("tone.m4a")
        assertEquals(emptyList<IntegrityFinding>(), IntegrityInspector.inspect(ArrayByteSource(Fixtures.m4aWithUdtaChild(m4a, 8))))
        assertFound(Fixtures.m4aWithUdtaChild(m4a, 0), IntegrityIssue.DAMAGED)
    }

    @Test
    fun `the MP4 tag-box rule accepts real tags and refuses impossible sizes`() {
        fun box(type: String, vararg children: ByteArray): ByteArray {
            val body = children.fold(ByteArray(0)) { acc, c -> acc + c }
            return Fixtures.be32(8 + body.size) + type.toByteArray() + body
        }
        val item = box("\u00A9nam", box("data", ByteArray(12)))
        val good = box("udta", box("meta", ByteArray(4), box("hdlr", ByteArray(25)), box("ilst", item)))
        assertEquals(false, Mp4TagBoxes.isUnsafe(good, 8, good.size))
        val zeroInMeta = box("udta", box("meta", ByteArray(4), Fixtures.be32(0) + "zzzz".toByteArray()))
        assertEquals(true, Mp4TagBoxes.isUnsafe(zeroInMeta, 8, zeroInMeta.size))
        val emptyMeta = box("udta", box("meta", ByteArray(4)))
        assertEquals(false, Mp4TagBoxes.isUnsafe(emptyMeta, 8, emptyMeta.size))
        val mdtaItem = box("ilst", Fixtures.be32(24) + Fixtures.be32(1) + Fixtures.be32(0) + "free".toByteArray() + ByteArray(8))
        assertEquals(true, Mp4TagBoxes.isUnsafe(mdtaItem, 8, mdtaItem.size))
        val smta = box("udta", box("smta", ByteArray(4), Fixtures.be32(0) + "free".toByteArray()))
        assertEquals(true, Mp4TagBoxes.isUnsafe(smta, 8, smta.size))
        val badFreeForm = box("udta", box("meta", ByteArray(4), box("ilst", box("----", Fixtures.be32(0) + "mean".toByteArray() + ByteArray(4)))))
        assertEquals(true, Mp4TagBoxes.isUnsafe(badFreeForm, 8, badFreeForm.size))
    }

    @Test
    fun `a short raw AAC frame before the stream is in step is skipped, as the player does`() {
        // Frames at a second sample rate (two files joined) are skipped by the player until it is back in step.
        val joined = Fixtures.adts(List(30) { 300 }) + Fixtures.adts(listOf(3)) + Fixtures.adts(List(30) { 300 })
        assertFound(joined, IntegrityIssue.DAMAGED)
        assertEquals(emptyList<IntegrityFinding>(), IntegrityInspector.inspect(ArrayByteSource(Fixtures.adts(listOf(3) + List(30) { 300 }))))
    }

    @Test
    fun `a quoted script tag in an ID3 comment is text, not a program`() {
        val comment = byteArrayOf(0) + "eng".toByteArray() + byteArrayOf(0) + "Index\n0 <script> rocks".toByteArray()
        val found = issues(Fixtures.id3v23("COMM" to comment) + Fixtures.bytes("tone.mp3"))
        assertTrue("found $found", IntegrityIssue.PROGRAM_CODE !in found)
    }
}
