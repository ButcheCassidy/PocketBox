// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.C
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ForwardingExtractorInput
import androidx.media3.extractor.ForwardingExtractorOutput
import androidx.media3.extractor.ForwardingSeekMap
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.SeekMap
import androidx.media3.extractor.SeekPoint

/**
 * Plays an MP4/M4A (ALAC or AAC) that a tagger or store prefixed with an ID3v2 tag. Media3's MP4 parser only
 * recognises a file that starts with the MP4 data, and the MP3 parser finds no MP3 audio after the tag, so such a
 * file would not play at all. This parser skips the tag and hands the rest to [delegate] (Media3's own MP4
 * parser) as if it were the whole file: MP4 offsets count from the MP4 data, so every position is shifted by the
 * tag's length on the way in and out.
 */
class Id3PrefixedMp4Extractor(private val delegate: Extractor) : Extractor {
    private var prefix = 0L

    override fun sniff(input: ExtractorInput): Boolean {
        val header = ByteArray(ID3_HEADER)
        var start = 0L
        for (tag in 0 until MAX_TAGS) {
            if (!peekAt(input, start, header)) return false
            val isId3 = header[0] == 'I'.code.toByte() && header[1] == 'D'.code.toByte() && header[2] == '3'.code.toByte()
            if (!isId3) break
            val body = synchsafe(header, 6) ?: return false
            val footer = if (header[5].toInt() and FOOTER_FLAG != 0) ID3_HEADER else 0
            start += ID3_HEADER + body + footer
            if (start > MAX_PREFIX) return false
        }
        if (start == 0L) return false
        val box = ByteArray(BOX_HEADER)
        if (!peekAt(input, start, box)) return false
        if (String(box, 4, 4, Charsets.ISO_8859_1) != "ftyp") return false
        prefix = start
        return true
    }

    /** Peeks [target].size bytes at [position] from the start of the file; false at the end of the file. */
    private fun peekAt(input: ExtractorInput, position: Long, target: ByteArray): Boolean {
        input.resetPeekPosition()
        if (position > 0 && !input.advancePeekPosition(position.toInt(), true)) return false
        return input.peekFully(target, 0, target.size, true)
    }

    override fun init(output: ExtractorOutput) {
        delegate.init(object : ForwardingExtractorOutput(output) {
            override fun seekMap(seekMap: SeekMap) = super.seekMap(ShiftedSeekMap(seekMap, prefix))
        })
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        if (input.position < prefix) input.skipFully((prefix - input.position).toInt())
        val result = delegate.read(ShiftedInput(input, prefix), seekPosition)
        if (result == Extractor.RESULT_SEEK) seekPosition.position += prefix
        return result
    }

    override fun seek(position: Long, timeUs: Long) = delegate.seek((position - prefix).coerceAtLeast(0), timeUs)

    override fun release() = delegate.release()

    /** The input seen from the end of the ID3 tag on. */
    private class ShiftedInput(input: ExtractorInput, private val shift: Long) : ForwardingExtractorInput(input) {
        override fun getPosition(): Long = super.getPosition() - shift
        override fun getPeekPosition(): Long = super.getPeekPosition() - shift
        override fun getLength(): Long = super.getLength().let { if (it == C.LENGTH_UNSET.toLong()) it else it - shift }
        override fun <E : Throwable> setRetryPosition(position: Long, e: E) = super.setRetryPosition(position + shift, e)
    }

    /** Seek points moved back to file positions. */
    private class ShiftedSeekMap(map: SeekMap, private val shift: Long) : ForwardingSeekMap(map) {
        override fun getSeekPoints(timeUs: Long): SeekMap.SeekPoints = shifted(super.getSeekPoints(timeUs))

        private fun shifted(points: SeekMap.SeekPoints) = SeekMap.SeekPoints(move(points.first), move(points.second))

        private fun move(point: SeekPoint) = SeekPoint(point.timeUs, point.position + shift)
    }

    private companion object {
        const val ID3_HEADER = 10
        const val BOX_HEADER = 8
        const val FOOTER_FLAG = 0x10
        const val MAX_TAGS = 4

        /** Larger ID3 prefixes (huge embedded pictures) are not looked past. */
        const val MAX_PREFIX = 16L * 1024 * 1024

        /** A 28-bit synchsafe size; null if a byte has its top bit set (not an ID3 size). */
        fun synchsafe(b: ByteArray, at: Int): Int? {
            var size = 0
            for (i in 0 until 4) {
                val byte = b[at + i].toInt() and 0xFF
                if (byte and 0x80 != 0) return null
                size = (size shl 7) or byte
            }
            return size
        }
    }
}
