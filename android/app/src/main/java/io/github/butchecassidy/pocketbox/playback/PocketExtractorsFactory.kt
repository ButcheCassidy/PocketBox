// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import android.net.Uri
import androidx.media3.common.DataReader
import androidx.media3.common.ParserException
import androidx.media3.common.util.ParsableByteArray
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.extractor.Extractor
import androidx.media3.extractor.ExtractorInput
import androidx.media3.extractor.ExtractorOutput
import androidx.media3.extractor.ExtractorsFactory
import androidx.media3.extractor.ForwardingExtractor
import androidx.media3.extractor.ForwardingExtractorInput
import androidx.media3.extractor.ForwardingExtractorOutput
import androidx.media3.extractor.ForwardingTrackOutput
import androidx.media3.extractor.PositionHolder
import androidx.media3.extractor.TrackOutput
import androidx.media3.extractor.amr.AmrExtractor
import androidx.media3.extractor.flac.FlacExtractor
import androidx.media3.extractor.mkv.MatroskaExtractor
import androidx.media3.extractor.mp3.Mp3Extractor
import androidx.media3.extractor.mp4.FragmentedMp4Extractor
import androidx.media3.extractor.mp4.Mp4Extractor
import androidx.media3.extractor.ogg.OggExtractor
import androidx.media3.extractor.ts.Ac3Extractor
import androidx.media3.extractor.ts.Ac4Extractor
import androidx.media3.extractor.ts.AdtsExtractor
import androidx.media3.extractor.wav.WavExtractor
import io.github.butchecassidy.pocketbox.data.scan.tags.Mp4TagBoxes

/**
 * Only audio parsers (FLAC, WAV, MP4/M4A, Ogg, Matroska audio, AMR, raw AAC, AC-3/E-AC-3, AC-4,
 * MP3/MP2), plus [AiffExtractor] and [Id3PrefixedMp4Extractor] (MP4 behind an ID3 tag). Media3 picks a parser by a file's content, not its name, so the
 * video and picture parsers (AVI, FLV, MPEG-TS/PS, JPEG, PNG, HEIF and the rest) are left out: a crafted
 * file can't reach them. Every audio format 1.2.0 could play still plays, even when a file has no or the
 * wrong extension. Order and settings are Media3's own defaults.
 *
 * Album art is never decoded by Media3 (Pocket Box reads art with its own readers), and every parser is
 * wrapped in [GuardedExtractor].
 */
class PocketExtractorsFactory : ExtractorsFactory {
    private val defaults = DefaultExtractorsFactory().setDisableArtworkMetadata(true)

    override fun createExtractors(): Array<Extractor> = keep(defaults.createExtractors())

    override fun createExtractors(uri: Uri, responseHeaders: Map<String, List<String>>): Array<Extractor> =
        keep(defaults.createExtractors(uri, responseHeaders))

    internal fun keep(all: Array<Extractor>): Array<Extractor> {
        val kept = all.filter { extractor -> allowed.any { it.isInstance(extractor) } }.toMutableList()
        // MP4 behind an ID3 tag goes right after the MP4 parser, before MP3 can claim the file by its tag.
        val mp4 = kept.indexOfFirst { it is Mp4Extractor }
        if (mp4 >= 0) {
            defaults.createExtractors().firstOrNull { it is Mp4Extractor }?.let { kept.add(mp4 + 1, Id3PrefixedMp4Extractor(it)) }
        }
        return (kept + AiffExtractor()).map(::GuardedExtractor).toTypedArray()
    }

    internal companion object {
        val allowed = listOf(
            FlacExtractor::class.java, WavExtractor::class.java, FragmentedMp4Extractor::class.java,
            Mp4Extractor::class.java, OggExtractor::class.java, MatroskaExtractor::class.java,
            AmrExtractor::class.java, AdtsExtractor::class.java, Ac3Extractor::class.java, Ac4Extractor::class.java,
            Mp3Extractor::class.java,
        )
    }
}

/**
 * Turns two kinds of parser failure on crafted files into a normal playback error for that one file:
 *
 * - **No progress:** if [read] keeps returning without reaching further into the file and without
 *   producing a sample, the parser is stuck in a loop (seen in Media3's Matroska parser, which keeps
 *   asking to go back to the same place). Going back to read something again is fine, as long as the
 *   parser gets further or produces audio within [MAX_STALLED_READS] calls.
 * - **Negative sizes:** a sample with a negative size or length only comes from a header that claims
 *   to be shorter than itself (seen in Media3's raw-AAC parser); it is refused before it is used.
 * - **MP4 tag boxes Media3 would loop on** (see [Mp4TagBoxes]): checked as the MP4 parsers read them.
 *
 * Errors are thrown as [ParserException], which Media3 reports as "this file can't be played".
 */
class GuardedExtractor(delegate: Extractor) : ForwardingExtractor(delegate) {
    private val checksMp4Tags = delegate is Mp4Extractor || delegate is FragmentedMp4Extractor || delegate is Id3PrefixedMp4Extractor
    private var furthestPosition = -1L
    private var samplesAtLastCheck = 0L
    private var stalledReads = 0
    private var samples = 0L

    override fun init(output: ExtractorOutput) {
        super.init(object : ForwardingExtractorOutput(output) {
            override fun track(id: Int, type: Int): TrackOutput = GuardedTrackOutput(super.track(id, type))
        })
    }

    override fun read(input: ExtractorInput, seekPosition: PositionHolder): Int {
        val result = super.read(if (checksMp4Tags) Mp4TagCheckingInput(input) else input, seekPosition)
        if (result == Extractor.RESULT_END_OF_INPUT || input.position > furthestPosition || samples != samplesAtLastCheck) {
            furthestPosition = maxOf(furthestPosition, input.position)
            samplesAtLastCheck = samples
            stalledReads = 0
        } else if (++stalledReads >= MAX_STALLED_READS) {
            throw ParserException.createForMalformedContainer("Parser made no progress", null)
        }
        return result
    }

    override fun seek(position: Long, timeUs: Long) {
        stalledReads = 0
        furthestPosition = -1L
        super.seek(position, timeUs)
    }

    /**
     * The MP4 parsers read each tag box whole, right after its 8- or 16-byte header, then walk it in
     * memory; the box is checked between the two.
     */
    private class Mp4TagCheckingInput(input: ExtractorInput) : ForwardingExtractorInput(input) {
        override fun readFully(target: ByteArray, offset: Int, length: Int) {
            super.readFully(target, offset, length)
            check(target, offset, length)
        }

        override fun readFully(target: ByteArray, offset: Int, length: Int, allowEndOfInput: Boolean): Boolean =
            super.readFully(target, offset, length, allowEndOfInput).also { complete -> if (complete) check(target, offset, length) }

        private fun check(target: ByteArray, offset: Int, length: Int) {
            if ((offset == 8 || offset == 16) && Mp4TagBoxes.isUnsafe(target, offset, offset + length)) {
                throw ParserException.createForMalformedContainer("MP4 tag box with an impossible size", null)
            }
        }
    }

    // Every overload is checked: ForwardingTrackOutput passes each one straight to the wrapped output.
    private inner class GuardedTrackOutput(output: TrackOutput) : ForwardingTrackOutput(output) {
        override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean): Int {
            checkSize(length)
            return super.sampleData(input, length, allowEndOfInput)
        }

        override fun sampleData(data: ParsableByteArray, length: Int) {
            checkSize(length)
            super.sampleData(data, length)
        }

        override fun sampleData(input: DataReader, length: Int, allowEndOfInput: Boolean, sampleDataPart: Int): Int {
            checkSize(length)
            return super.sampleData(input, length, allowEndOfInput, sampleDataPart)
        }

        override fun sampleData(data: ParsableByteArray, length: Int, sampleDataPart: Int) {
            checkSize(length)
            super.sampleData(data, length, sampleDataPart)
        }

        override fun sampleMetadata(timeUs: Long, flags: Int, size: Int, offset: Int, cryptoData: TrackOutput.CryptoData?) {
            checkSize(size)
            checkSize(offset)
            samples++
            super.sampleMetadata(timeUs, flags, size, offset, cryptoData)
        }
    }

    internal companion object {
        /** Far above anything a working parser needs between two steps forward. */
        const val MAX_STALLED_READS = 50_000

        private fun checkSize(size: Int) {
            if (size < 0) throw ParserException.createForMalformedContainer("Negative sample size", null)
        }
    }
}
