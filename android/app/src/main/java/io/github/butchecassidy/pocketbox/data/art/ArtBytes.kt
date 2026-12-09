// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.data.art

/**
 * A cheap check, before any decoder sees them, that cover-art bytes start like an image format
 * Android can decode. Empty, truncated or junk bytes count as "no art", so the app shows the neutral
 * placeholder and theme instead of whatever a decoder makes of them.
 */
object ArtBytes {
    /** The smallest header that still identifies every format below. */
    private const val MIN_SIZE = 12

    fun looksLikeImage(bytes: ByteArray?): Boolean {
        if (bytes == null || bytes.size < MIN_SIZE) return false
        return isJpeg(bytes) || isPng(bytes) || isGif(bytes) || isWebp(bytes) || isBmp(bytes) || isIco(bytes) || isHeifOrAvif(bytes)
    }

    private fun isJpeg(b: ByteArray) = b.u(0) == 0xFF && b.u(1) == 0xD8 && b.u(2) == 0xFF

    private fun isPng(b: ByteArray) = b.startsWith(0x89, 'P'.code, 'N'.code, 'G'.code, 0x0D, 0x0A, 0x1A, 0x0A)

    private fun isGif(b: ByteArray) = b.ascii(0, 4) == "GIF8"

    private fun isWebp(b: ByteArray) = b.ascii(0, 4) == "RIFF" && b.ascii(8, 4) == "WEBP"

    private fun isBmp(b: ByteArray) = b.ascii(0, 2) == "BM"

    /** ICO or CUR: reserved 0, then type 1 or 2. */
    private fun isIco(b: ByteArray) = b.u(0) == 0 && b.u(1) == 0 && (b.u(2) == 1 || b.u(2) == 2) && b.u(3) == 0

    /** ISO-BMFF image: "ftyp" box with a HEIF or AVIF brand. */
    private fun isHeifOrAvif(b: ByteArray) =
        b.ascii(4, 4) == "ftyp" && b.ascii(8, 4) in setOf("heic", "heix", "hevc", "hevx", "heim", "heis", "hevm", "hevs", "mif1", "msf1", "avif", "avis")

    private fun ByteArray.u(index: Int) = this[index].toInt() and 0xFF

    private fun ByteArray.startsWith(vararg values: Int) = values.indices.all { u(it) == values[it] }

    private fun ByteArray.ascii(from: Int, length: Int) = String(this, from, length, Charsets.ISO_8859_1)
}
