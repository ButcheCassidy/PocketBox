// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.data.scan.integrity

import io.github.butchecassidy.pocketbox.data.scan.tags.BinaryReader
import io.github.butchecassidy.pocketbox.data.scan.tags.Id3Reader
import io.github.butchecassidy.pocketbox.data.scan.tags.MalformedAudioException
import io.github.butchecassidy.pocketbox.data.scan.tags.Mp4TagBoxes
import io.github.butchecassidy.pocketbox.data.scan.tags.startsWithAscii

/** Structure checks for FLAC, Ogg, MP4/M4A, WAV, AIFF and raw AAC. Pictures and text are checked separately. */
internal object ContainerChecks {

    // ---- FLAC ----

    fun flac(reader: BinaryReader, at: Long, report: Report) {
        var pos = at + 4
        var blocks = 0
        while (true) {
            val header = reader.peek(pos, 4)
            if (header.size < 4) throw MalformedAudioException("FLAC metadata is cut off")
            val last = header[0].toInt() and 0x80 != 0
            val type = header[0].toInt() and 0x7F
            val length = ((header[1].toLong() and 0xFF) shl 16) or ((header[2].toLong() and 0xFF) shl 8) or (header[3].toLong() and 0xFF)
            val start = pos + 4
            val end = start + length
            if (end > reader.size) throw MalformedAudioException("FLAC block runs past the end of the file")
            when (type) {
                // Stream info, seek table, Vorbis comments, cue sheet and pictures are all normal. All but
                // the stream info are also checked for code (1.2.1); for pictures, everything but the image.
                0 -> Unit
                3, 4, 5 -> report.scanForCode(reader, start, end, "FLAC metadata block type $type")
                6 -> flacPictureFields(reader, start, end, report)
                1 -> report.checkPadding(reader, start, end, "FLAC padding")
                2 -> {
                    val id = String(reader.peek(start, 4), Charsets.ISO_8859_1)
                    report.add(IntegrityIssue.APPLICATION_DATA, "FLAC application block '$id' (${Report.sizeLabel(length)})")
                    report.scanForCode(reader, start, end, "a FLAC application block")
                }
                127 -> throw MalformedAudioException("invalid FLAC block type")
                else -> {
                    report.add(IntegrityIssue.UNKNOWN_BLOCK, "FLAC block type $type (${Report.sizeLabel(length)})")
                    report.scanForCode(reader, start, end, "FLAC block type $type")
                }
            }
            pos = end
            if (last || ++blocks >= MAX_FLAC_BLOCKS) break
        }
        val audioEnd = Footers.strip(reader, reader.size, report)
        val first = reader.peek(pos, FLAC_HEAD_WINDOW)
        val firstFrame = (0 until first.size).firstOrNull { flacHeaderLength(first, it) != null }
            ?: throw MalformedAudioException("no FLAC audio frames found")
        if (firstFrame > 0) {
            report.add(IntegrityIssue.DATA_BEFORE_AUDIO, "${Report.sizeLabel(firstFrame.toLong())} after the FLAC metadata")
            report.scanForCode(first.copyOfRange(0, firstFrame), "data before the audio")
        }
        if (!flacEndsCleanly(reader, pos + firstFrame, audioEnd)) {
            report.add(IntegrityIssue.DATA_AFTER_AUDIO, "after the last FLAC frame")
            report.scanForCode(reader, maxOf(pos, audioEnd - FLAC_TAIL_WINDOW), audioEnd, "the end of the file")
        }
    }

    /** A FLAC picture block: its text fields and anything after the image are checked; the image itself is checked as art. */
    private fun flacPictureFields(reader: BinaryReader, start: Long, end: Long, report: Report) {
        var at = start + 4
        val mimeLength = u32(reader.peek(at, 4).takeIf { it.size == 4 } ?: return, 0, littleEndian = false)
        at += 4 + mimeLength
        if (at + 4 > end) return report.scanForCode(reader, start, end, "a FLAC picture block")
        val descriptionLength = u32(reader.peek(at, 4), 0, littleEndian = false)
        at += 4 + descriptionLength + 16
        if (at + 4 > end) return report.scanForCode(reader, start, end, "a FLAC picture block")
        val dataLength = u32(reader.peek(at, 4), 0, littleEndian = false)
        val dataStart = at + 4
        report.scanForCode(reader, start, dataStart, "a FLAC picture block's text")
        if (dataStart + dataLength < end) report.scanForCode(reader, dataStart + dataLength, end, "a FLAC picture block, after the image")
    }

    /**
     * Every FLAC frame ends with a CRC-16 of the whole frame. The audio ends cleanly when one of the
     * last frame headers has a CRC that matches the last two bytes of the file's audio.
     */
    private fun flacEndsCleanly(reader: BinaryReader, framesStart: Long, end: Long): Boolean {
        val windowStart = maxOf(framesStart, end - FLAC_TAIL_WINDOW)
        val bytes = reader.peek(windowStart, (end - windowStart).toInt())
        if (bytes.size < 2) return false
        val stored = ((bytes[bytes.size - 2].toInt() and 0xFF) shl 8) or (bytes[bytes.size - 1].toInt() and 0xFF)
        var tried = 0
        for (i in bytes.size - 2 downTo 0) {
            if (flacHeaderLength(bytes, i) == null) continue
            if (Crc.flac16(bytes, i, bytes.size - 2) == stored) return true
            if (++tried >= MAX_FLAC_CANDIDATES) break
        }
        return false
    }

    /** Length of a valid FLAC frame header at [at] (checked with its CRC-8), or null. */
    private fun flacHeaderLength(b: ByteArray, at: Int): Int? {
        if (at + 6 > b.size || b[at].toInt() and 0xFF != 0xFF || b[at + 1].toInt() and 0xFE != 0xF8) return null
        val blockCode = (b[at + 2].toInt() and 0xFF) shr 4
        val rateCode = b[at + 2].toInt() and 0x0F
        val b3 = b[at + 3].toInt() and 0xFF
        if (blockCode == 0 || rateCode == 15 || (b3 shr 4) > 10 || (b3 shr 1) and 7 == 3 || b3 and 1 != 0) return null
        var p = at + 4
        val lead = b[p].toInt() and 0xFF
        val numberLength = when {
            lead < 0x80 -> 1
            lead and 0xE0 == 0xC0 -> 2
            lead and 0xF0 == 0xE0 -> 3
            lead and 0xF8 == 0xF0 -> 4
            lead and 0xFC == 0xF8 -> 5
            lead and 0xFE == 0xFC -> 6
            lead == 0xFE -> 7
            else -> return null
        }
        if (p + numberLength > b.size) return null
        for (k in 1 until numberLength) if (b[p + k].toInt() and 0xC0 != 0x80) return null
        p += numberLength
        p += when (blockCode) { 6 -> 1; 7 -> 2; else -> 0 }
        p += when (rateCode) { 12 -> 1; 13, 14 -> 2; else -> 0 }
        if (p >= b.size || Crc.flac8(b, at, p) != b[p].toInt() and 0xFF) return null
        return p + 1 - at
    }

    // ---- Ogg ----

    private val oggAudioCodecs = listOf("\u0001vorbis", "OpusHead", "\u007FFLAC", "Speex   ")

    fun ogg(reader: BinaryReader, report: Report) {
        // The first pages announce every stream in the file; only audio (plus the Skeleton index) is expected.
        var pos = 0L
        var audioStreams = 0
        val serials = HashSet<Int>()
        for (i in 0 until MAX_OGG_STREAMS) {
            val page = oggPage(reader, pos) ?: throw MalformedAudioException("Ogg page is damaged")
            if (!page.beginsStream) break
            serials += page.serial
            val body = reader.peek(page.bodyStart, 8)
            when {
                oggAudioCodecs.any { body.startsWithAscii(it) } -> audioStreams++
                body.startsWithAscii("fishead") -> Unit
                body.startsWithAscii("\u0080theora") -> report.add(IntegrityIssue.EXTRA_STREAM, "Theora video stream")
                else -> report.add(IntegrityIssue.EXTRA_STREAM, "an unrecognised Ogg stream")
            }
            pos = page.end
        }
        if (audioStreams > 1) report.add(IntegrityIssue.EXTRA_STREAM, "$audioStreams audio streams in one file")
        val end = Footers.strip(reader, reader.size, report)
        if (!oggEndsCleanly(reader, end)) {
            report.add(IntegrityIssue.DATA_AFTER_AUDIO, "after the last Ogg page")
            report.scanForCode(reader, maxOf(0, end - OGG_TAIL_WINDOW), end, "the end of the file")
        } else {
            strayOggPages(reader, end, serials, report)
        }
    }

    /**
     * A valid-looking page tacked on at the end, belonging to no stream the file announced, is checked for
     * code (1.2.1). A stream that starts later in the file (a chained file) is accepted as a new stream.
     */
    private fun strayOggPages(reader: BinaryReader, end: Long, serials: MutableSet<Int>, report: Report) {
        val windowStart = maxOf(0, end - OGG_TAIL_WINDOW)
        val bytes = reader.peek(windowStart, (end - windowStart).toInt())
        var i = 0
        while (i <= bytes.size - 4) {
            if (!bytes.startsWithAscii("OggS", i)) {
                i++
                continue
            }
            val page = oggPage(reader, windowStart + i)
            if (page == null) {
                i++
                continue
            }
            // A later stream (a chained file) is accepted only if it's audio; anything else is checked.
            if (page.beginsStream && oggAudioCodecs.any { reader.peek(page.bodyStart, 8).startsWithAscii(it) }) serials += page.serial
            if (page.serial !in serials) report.scanForCode(reader, page.bodyStart, page.end, "an Ogg page of an unannounced stream")
            i = maxOf(i + 1, (page.end - windowStart).toInt())
        }
    }

    private class OggPage(val beginsStream: Boolean, val bodyStart: Long, val end: Long, val serial: Int)

    private fun oggPage(reader: BinaryReader, at: Long): OggPage? {
        val header = reader.peek(at, 27)
        if (header.size < 27 || !header.startsWithAscii("OggS") || header[4].toInt() != 0) return null
        val segments = header[26].toInt() and 0xFF
        val lacing = reader.peek(at + 27, segments)
        if (lacing.size < segments) return null
        val bodyStart = at + 27 + segments
        val serial = u32(header, 14, littleEndian = true).toInt()
        return OggPage(header[5].toInt() and 0x02 != 0, bodyStart, bodyStart + lacing.sumOf { it.toInt() and 0xFF }, serial)
    }

    /** Ogg pages carry their own length, so the pages near the end must chain exactly to the end. */
    private fun oggEndsCleanly(reader: BinaryReader, end: Long): Boolean {
        val windowStart = maxOf(0, end - OGG_TAIL_WINDOW)
        val bytes = reader.peek(windowStart, (end - windowStart).toInt())
        val reaches = IntArray(bytes.size + 1)
        for (i in bytes.size - 4 downTo 0) {
            if (!bytes.startsWithAscii("OggS", i)) continue
            val page = oggPage(reader, windowStart + i) ?: continue
            val next = (page.end - windowStart).toInt()
            reaches[i] = when {
                page.end == end -> 1
                next in 0 until bytes.size && reaches[next] > 0 -> reaches[next] + 1
                else -> 0
            }
            if (reaches[i] >= 2 || (windowStart == 0L && i == 0 && reaches[i] > 0)) return true
        }
        return false
    }

    // ---- MP4 / M4A ----

    private val normalTopLevelBoxes = setOf("ftyp", "moov", "mdat", "wide", "pdin", "sidx", "moof", "mfra", "styp", "meta", "udta", "prft")
    private val normalTrackTypes = setOf("soun", "text", "sbtl", "subt", "hint", "meta", "tmcd", "chap")

    fun mp4(reader: BinaryReader, report: Report) {
        var pos = 0L
        var boxes = 0
        while (pos < reader.size && boxes++ < MAX_BOXES) {
            if (reader.size - pos < 8) {
                if (!report.isAllZero(reader, pos, reader.size)) report.add(IntegrityIssue.DATA_AFTER_AUDIO, "after the last MP4 box")
                return
            }
            val box = mp4Box(reader, pos, reader.size)
            if (box == null) {
                report.add(IntegrityIssue.UNKNOWN_BLOCK, "${Report.sizeLabel(reader.size - pos)} that isn't part of the MP4 structure")
                report.scanForCode(reader, pos, reader.size, "data outside the MP4 structure")
                return
            }
            when (box.type) {
                "moov" -> {
                    mp4Tracks(reader, box.bodyStart, box.end, report)
                    mp4MovieExtras(reader, box.bodyStart, box.end, report)
                }
                // Normal boxes holding descriptions or tags are checked for code too (1.2.1); the media
                // data, fragments and indexes are not (audio and tables, never code).
                "udta", "meta" -> mp4Metadata(reader, box, report, 0)
                "ftyp", "wide", "pdin", "prft" -> report.scanForCode(reader, box.bodyStart, box.end, "an MP4 '${box.type}' box")
                in normalTopLevelBoxes -> Unit
                "free", "skip" -> report.scanForCode(reader, box.bodyStart, box.end, "an MP4 '${box.type}' box")
                "uuid" -> {
                    if (box.end - box.bodyStart > Report.LARGE_BLOCK) report.add(IntegrityIssue.UNKNOWN_BLOCK, "MP4 'uuid' box (${Report.sizeLabel(box.end - box.bodyStart)})")
                    report.scanForCode(reader, box.bodyStart, box.end, "an MP4 'uuid' box")
                }
                else -> {
                    report.add(IntegrityIssue.UNKNOWN_BLOCK, "MP4 box '${box.type}' (${Report.sizeLabel(box.end - box.bodyStart)})")
                    report.scanForCode(reader, box.bodyStart, box.end, "MP4 box '${box.type}'")
                }
            }
            pos = box.end
        }
    }

    private class Box(val type: String, val start: Long, val bodyStart: Long, val end: Long)

    /** Reads a box header at [at]; null if it isn't a sensible box inside [limit]. */
    private fun mp4Box(reader: BinaryReader, at: Long, limit: Long): Box? {
        val header = reader.peek(at, 16)
        if (header.size < 8) return null
        val size32 = ((header[0].toLong() and 0xFF) shl 24) or ((header[1].toLong() and 0xFF) shl 16) or
            ((header[2].toLong() and 0xFF) shl 8) or (header[3].toLong() and 0xFF)
        val type = String(header, 4, 4, Charsets.ISO_8859_1)
        if (!type.all { it in ' '..'~' || it == '©' }) return null
        val (size, headerLength) = when (size32) {
            0L -> (limit - at) to 8
            1L -> {
                if (header.size < 16) return null
                (0 until 8).fold(0L) { acc, k -> (acc shl 8) or (header[8 + k].toLong() and 0xFF) } to 16
            }
            else -> size32 to 8
        }
        if (size < headerLength || at + size > limit) {
            // A cut-off final media box means an incomplete download, not something hidden.
            if (type == "mdat") throw MalformedAudioException("the audio data is cut off")
            return null
        }
        return Box(type, at, at + headerLength, at + size)
    }

    /** Looks at each track's handler: audio, chapters and text are normal; video or anything else is reported. */
    private fun mp4Tracks(reader: BinaryReader, start: Long, end: Long, report: Report) {
        forEachChild(reader, start, end) { trak ->
            if (trak.type != "trak") return@forEachChild
            forEachChild(reader, trak.bodyStart, trak.end) { mdia ->
                if (mdia.type != "mdia") return@forEachChild
                forEachChild(reader, mdia.bodyStart, mdia.end) { hdlr ->
                    if (hdlr.type != "hdlr") return@forEachChild
                    val handler = String(reader.peek(hdlr.bodyStart + 8, 4), Charsets.ISO_8859_1)
                    when {
                        handler in normalTrackTypes -> Unit
                        handler == "vide" -> report.add(IntegrityIssue.EXTRA_STREAM, "MP4 video track (could be chapter pictures)")
                        else -> report.add(IntegrityIssue.EXTRA_STREAM, "MP4 '$handler' track")
                    }
                }
            }
        }
    }

    /** The movie box's children other than tracks (movie header, tags): checked for code. */
    private fun mp4MovieExtras(reader: BinaryReader, start: Long, end: Long, report: Report) {
        forEachChild(reader, start, end) { child ->
            when (child.type) {
                "trak" -> Unit
                "udta", "meta" -> mp4Metadata(reader, child, report, 0)
                else -> report.scanForCode(reader, child.bodyStart, child.end, "MP4 box '${child.type}'")
            }
        }
    }

    /**
     * Tag boxes (udta, meta, ilst and their items) are walked so every value is checked for code, except
     * cover art ('covr'), which the art check covers.
     */
    private fun mp4Metadata(reader: BinaryReader, box: Box, report: Report, depth: Int) {
        // Huge tag boxes (very large cover art) skip this one check; the player's own check still applies.
        if ((box.type == "udta" || box.type == "ilst") && box.end - box.start <= BinaryReader.MAX_SINGLE_READ) {
            val bytes = reader.peek(box.start, (box.end - box.start).toInt())
            // A tag box the player's MP4 parser would loop on (fuzz finding, 1.2.1).
            if (Mp4TagBoxes.isUnsafe(bytes, (box.bodyStart - box.start).toInt(), bytes.size)) {
                return report.add(IntegrityIssue.DAMAGED, "an MP4 tag box with an impossible size")
            }
        }
        if (depth > MAX_META_DEPTH) return report.scanForCode(reader, box.bodyStart, box.end, "MP4 box '${box.type}'")
        // 'meta' is usually a full box (4 bytes of version and flags before its children), but not always.
        val childrenStart = if (box.type == "meta" && reader.peek(box.bodyStart, 4).all { it.toInt() == 0 }) box.bodyStart + 4 else box.bodyStart
        val container = box.type in mp4TagContainers || depth > 0 && box.type != "data"
        if (!container) return report.scanForCode(reader, box.bodyStart, box.end, "MP4 box '${box.type}'")
        var pos = childrenStart
        var count = 0
        while (pos + 8 <= box.end && count++ < MAX_BOXES) {
            val child = mp4Box(reader, pos, box.end) ?: return report.scanForCode(reader, pos, box.end, "MP4 box '${box.type}'")
            when {
                child.type == "covr" -> Unit
                child.type in mp4TagContainers -> mp4Metadata(reader, child, report, depth + 1)
                box.type == "ilst" -> mp4Metadata(reader, child, report, depth + 1)
                else -> report.scanForCode(reader, child.bodyStart, child.end, "MP4 box '${child.type}'")
            }
            pos = child.end
        }
    }

    private val mp4TagContainers = setOf("udta", "meta", "ilst")

    private inline fun forEachChild(reader: BinaryReader, start: Long, end: Long, block: (Box) -> Unit) {
        var pos = start
        var count = 0
        while (pos + 8 <= end && count++ < MAX_BOXES) {
            val box = mp4Box(reader, pos, end) ?: return
            block(box)
            pos = box.end
        }
    }

    // ---- WAV (RIFF / RF64) and AIFF ----

    private val normalWaveChunks = setOf(
        "fmt ", "data", "fact", "LIST", "bext", "cue ", "smpl", "inst", "acid", "iXML", "axml", "ds64", "PEAK", "cart",
        "levl", "_PMX", "DISP", "MD5 ", "umid", "plst", "minf", "elm1", "regn", "ResU", "SyLp",
    )
    private val normalAiffChunks = setOf("COMM", "SSND", "FVER", "MARK", "INST", "COMT", "NAME", "AUTH", "(c) ", "ANNO", "CHAN", "AESD")
    private val id3Chunks = setOf("id3 ", "ID3 ")
    private val paddingChunks = setOf("JUNK", "junk", "PAD ", "FLLR")

    fun riff(reader: BinaryReader, report: Report, wave: Boolean) {
        val header = reader.peek(0, 12)
        val rf64 = header.startsWithAscii("RF64")
        var formEnd = 8 + u32(header, 4, littleEndian = wave)
        var dataSize64 = -1L
        var sawAudio = false
        var pos = 12L
        var chunks = 0
        while (pos + 8 <= minOf(formEnd, reader.size) && chunks++ < MAX_CHUNKS) {
            val chunkHeader = reader.peek(pos, 8)
            val id = String(chunkHeader, 0, 4, Charsets.ISO_8859_1)
            var size = u32(chunkHeader, 4, littleEndian = wave)
            if (rf64 && id == "ds64") {
                val ds64 = reader.peek(pos + 8, 16)
                if (ds64.size == 16) {
                    formEnd = 8 + u64le(ds64, 0)
                    dataSize64 = u64le(ds64, 8)
                }
            }
            if (rf64 && id == "data" && size == 0xFFFFFFFFL && dataSize64 >= 0) size = dataSize64
            val start = pos + 8
            val end = start + size
            if (end > reader.size) {
                if (id == "data" || id == "SSND") throw MalformedAudioException("the audio data is cut off")
                throw MalformedAudioException("chunk '$id' runs past the end of the file")
            }
            when {
                id in id3Chunks -> IntegrityInspector.id3(reader, start, report)
                id in paddingChunks -> report.scanForCode(reader, start, end, "a '$id' padding chunk")
                id == "APPL" -> {
                    report.add(IntegrityIssue.APPLICATION_DATA, "AIFF application chunk (${Report.sizeLabel(size)})")
                    report.scanForCode(reader, start, end, "an AIFF application chunk")
                }
                // The audio itself is never scanned; every other normal chunk (text, markers, broadcast and
                // iXML metadata) is checked for code too (1.2.1).
                (id == "data" || id == "SSND") && !sawAudio -> sawAudio = true
                (wave && id in normalWaveChunks) || (!wave && id in normalAiffChunks) -> {
                    if (size > Report.MAX_SCAN_BYTES) report.add(IntegrityIssue.OVERSIZED, "chunk '$id' (${Report.sizeLabel(size)})")
                    report.scanForCode(reader, start, end, "chunk '$id'")
                }
                else -> {
                    if (size > Report.LARGE_BLOCK) report.add(IntegrityIssue.UNKNOWN_BLOCK, "chunk '$id' (${Report.sizeLabel(size)})")
                    report.scanForCode(reader, start, end, "chunk '$id'")
                }
            }
            pos = end + (size and 1)
        }
        // Some taggers add an ID3 tag after the audio; anything else after the declared end is reported.
        var trailing = minOf(maxOf(pos, formEnd), reader.size)
        trailing += IntegrityInspector.id3(reader, trailing, report)
        val end = Footers.strip(reader, reader.size, report)
        if (trailing < end && !report.isAllZero(reader, trailing, end)) {
            report.add(IntegrityIssue.DATA_AFTER_AUDIO, "${Report.sizeLabel(end - trailing)} after the end of the ${if (wave) "WAV" else "AIFF"} data")
            report.scanForCode(reader, trailing, end, "data after the audio")
        }
    }

    private fun u32(b: ByteArray, at: Int, littleEndian: Boolean): Long = (0..3).fold(0L) { acc, k ->
        if (littleEndian) acc or ((b[at + k].toLong() and 0xFF) shl (8 * k)) else (acc shl 8) or (b[at + k].toLong() and 0xFF)
    }

    private fun u64le(b: ByteArray, at: Int): Long = (0..7).fold(0L) { acc, k -> acc or ((b[at + k].toLong() and 0xFF) shl (8 * k)) }

    // ---- Raw AAC (ADTS) ----

    /** True when [b] starts with an ADTS frame header: the 12-bit sync word and layer 0. */
    fun isAdtsHeader(b: ByteArray): Boolean =
        b.size >= 2 && b[0].toInt() and 0xFF == 0xFF && b[1].toInt() and 0xF6 == 0xF0

    /**
     * Walks every raw AAC frame the way Media3's parser does: frame to frame by the length in each
     * header, past ID3 tags, and on to the next sync word when a frame is lost. A frame claiming to be
     * shorter than its own header makes that parser misbehave (fuzz finding C, 1.2.1), so the file is
     * held back as damaged. Unexplained bytes after the last frame are checked for code.
     */
    fun adts(reader: BinaryReader, start: Long, report: Report) {
        val end = Footers.strip(reader, reader.size, report)
        val bytes = ByteWindow(reader, end)
        var pos = start
        var framesEnd = start
        var rateIndex = -1
        // Like Media3: until a frame is found (at the start, or after a sample-rate change) a candidate
        // with an impossible length is just skipped; once in step, one is accepted blindly, and that is the hang.
        var inStep = false
        while (pos + ADTS_HEADER <= end) {
            val b1 = bytes[pos + 1]
            when {
                bytes[pos] == 0xFF && b1 and 0xF6 == 0xF0 -> {
                    val rate = (bytes[pos + 2] shr 2) and 0x0F
                    if (rateIndex == -1) rateIndex = rate
                    // Media3 ignores a sync word whose sample rate differs from the first frame's.
                    if (rate != rateIndex) {
                        inStep = false
                        pos++
                        continue
                    }
                    val length = ((bytes[pos + 3] and 0x03) shl 11) or (bytes[pos + 4] shl 3) or (bytes[pos + 5] shr 5)
                    val header = if (b1 and 0x01 != 0) ADTS_HEADER else ADTS_HEADER + 2
                    if (length < header) {
                        if (!inStep) {
                            pos++
                            continue
                        }
                        report.add(IntegrityIssue.DAMAGED, "a raw AAC frame shorter than its own header")
                        return
                    }
                    inStep = true
                    pos += length
                    framesEnd = pos
                }
                bytes[pos] == 'I'.code && b1 == 'D'.code && bytes[pos + 2] == '3'.code -> {
                    val tag = Id3Reader.tagLength(reader, pos)
                    if (tag > 0) {
                        IntegrityInspector.id3(reader, pos, report)
                        pos += tag
                        framesEnd = pos
                    } else {
                        pos++
                    }
                }
                else -> pos++
            }
        }
        if (framesEnd < end) report.scanForCode(reader, framesEnd, end, "data after the audio")
    }

    /** Reads [reader] byte by byte through a buffer; -1 past [end]. */
    private class ByteWindow(private val reader: BinaryReader, private val end: Long) {
        private var start = 0L
        private var data = ByteArray(0)

        operator fun get(at: Long): Int {
            if (at >= end) return -1
            if (at < start || at >= start + data.size) {
                start = at
                data = reader.peek(at, minOf(WINDOW.toLong(), end - at).toInt())
                if (data.isEmpty()) return -1
            }
            return data[(at - start).toInt()].toInt() and 0xFF
        }

        private companion object {
            const val WINDOW = 256 * 1024
        }
    }

    private const val ADTS_HEADER = 7
    private const val MAX_FLAC_BLOCKS = 1024
    private const val FLAC_HEAD_WINDOW = 64 * 1024
    private const val FLAC_TAIL_WINDOW = 256L * 1024
    private const val MAX_FLAC_CANDIDATES = 16
    private const val MAX_OGG_STREAMS = 16
    private const val OGG_TAIL_WINDOW = 128L * 1024
    private const val MAX_BOXES = 4096
    private const val MAX_META_DEPTH = 8
    private const val MAX_CHUNKS = 4096
}

/** The two CRCs FLAC frames use (polynomials 0x07 and 0x8005, no reflection). */
internal object Crc {
    private val table8 = IntArray(256) { i ->
        var c = i
        repeat(8) { c = if (c and 0x80 != 0) (c shl 1) xor 0x07 else c shl 1 }
        c and 0xFF
    }
    private val table16 = IntArray(256) { i ->
        var c = i shl 8
        repeat(8) { c = if (c and 0x8000 != 0) (c shl 1) xor 0x8005 else c shl 1 }
        c and 0xFFFF
    }

    fun flac8(b: ByteArray, from: Int, until: Int): Int {
        var crc = 0
        for (i in from until until) crc = table8[crc xor (b[i].toInt() and 0xFF)]
        return crc
    }

    fun flac16(b: ByteArray, from: Int, until: Int): Int {
        var crc = 0
        for (i in from until until) crc = ((crc shl 8) xor table16[(crc shr 8) xor (b[i].toInt() and 0xFF)]) and 0xFFFF
        return crc
    }
}
