// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.data.scan.tags

/**
 * Media3 reads MP4 tags (the 'udta' box, and 'ilst' lists of tag items) in loops that move from one box
 * to the next by each box's own size. A box claiming a size of 0, or shorter than its own header, keeps
 * that loop on the same spot forever (found by fuzz testing for 1.2.1). Real files never contain such a
 * box, so a tag box holding one is refused, both when a file is added and before Media3 sees it.
 */
object Mp4TagBoxes {
    private const val HEADER = 8

    /**
     * True when [box] (a whole 'udta' or 'ilst' box: size and type at the start, children from
     * [childrenStart] up to [end]) holds a child box Media3 could loop on. Other box types are never unsafe.
     */
    fun isUnsafe(box: ByteArray, childrenStart: Int, end: Int): Boolean {
        if (box.size < HEADER || end > box.size || childrenStart > end) return false
        return when (type(box, 4)) {
            "udta" -> udta(box, childrenStart, end)
            "ilst" -> list(box, childrenStart, end)
            else -> false
        }
    }

    /** The user-data box: its children, and inside a 'meta' child, the tag list. */
    private fun udta(b: ByteArray, start: Int, end: Int): Boolean {
        var pos = start
        while (end - pos >= HEADER) {
            val size = int(b, pos)
            if (size < HEADER) return true
            val childEnd = if (size > end - pos) end else pos + size
            if (type(b, pos + 4) == "meta" && meta(b, pos, childEnd)) return true
            // 'smta' (Samsung): a full box whose parts Media3 walks the same way.
            if (type(b, pos + 4) == "smta" && parts(b, pos + FULL_HEADER, childEnd, HEADER)) return true
            if (size > end - pos) return false
            pos += size
        }
        return false
    }

    /** A 'meta' box: optional version and flags, then children until its end; the 'ilst' child is checked too. */
    private fun meta(b: ByteArray, start: Int, end: Int): Boolean {
        var pos = start + HEADER
        if (end - pos <= 4) return false // only version and flags: nothing to walk
        // Same rule as Media3: a full box has 4 bytes of version and flags unless a 'hdlr' box follows at once.
        if (pos + HEADER <= end && type(b, pos + 4) != "hdlr") pos += 4
        while (pos < end) {
            if (end - pos < HEADER) return true
            val size = int(b, pos)
            if (size < HEADER) return true
            if (type(b, pos + 4) == "ilst") return list(b, pos + HEADER, if (size > end - pos) end else pos + size)
            pos += size
        }
        return false
    }

    /** A tag list: every item needs a real size, and the parts of a free-form ('----') item do too. */
    private fun list(b: ByteArray, start: Int, end: Int): Boolean {
        var pos = start
        while (end - pos >= HEADER) {
            val size = int(b, pos)
            if (size < HEADER) return true
            val itemEnd = if (size > end - pos) end else pos + size
            // Free-form ('----') parts have 12-byte headers; every other item holds 'data' boxes (and, in
            // Apple's 'mdta' style, other parts), all walked by size.
            val partHeader = if (type(b, pos + 4) == "----") FREE_FORM_HEADER else HEADER
            if (parts(b, pos + HEADER, itemEnd, partHeader)) return true
            if (size > end - pos) return false
            pos += size
        }
        return false
    }

    /** Parts inside an item or an 'smta' box: each needs a size of at least [minSize]. */
    private fun parts(b: ByteArray, start: Int, end: Int, minSize: Int): Boolean {
        var pos = start
        while (pos < end) {
            if (end - pos < minSize) return true
            val size = int(b, pos)
            if (size < minSize) return true
            if (size > end - pos) return false
            pos += size
        }
        return false
    }

    private const val FREE_FORM_HEADER = 12
    private const val FULL_HEADER = 12

    private fun int(b: ByteArray, at: Int): Int =
        ((b[at].toInt() and 0xFF) shl 24) or ((b[at + 1].toInt() and 0xFF) shl 16) or
            ((b[at + 2].toInt() and 0xFF) shl 8) or (b[at + 3].toInt() and 0xFF)

    private fun type(b: ByteArray, at: Int): String =
        if (at + 4 <= b.size) String(b, at, 4, Charsets.ISO_8859_1) else ""
}
