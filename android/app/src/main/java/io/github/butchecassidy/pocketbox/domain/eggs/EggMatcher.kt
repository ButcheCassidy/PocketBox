// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.eggs

import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale

/** The local easter eggs. */
enum class Egg { HOTEL_CALIFORNIA, ABBEY_ROAD, GUNS_N_ROSES, PINK_FLOYD, BOB_MARLEY }

/**
 * Decides which egg, if any, a track triggers, entirely on the device.
 *
 * Triggers are stored as SHA-256 digests of normalised keys. This is a deterrent against casual
 * reading of the source, not a secret: anyone who knows the keys can verify them.
 * Audiobooks never match. Null or blank tags never match and never throw.
 */
object EggMatcher {
    private val HOTEL_CALIFORNIA = setOf("ba2f8d0154df68e877936e9724ded9bb0607c5b4e4925201f0de9834b79cda06")
    private val ABBEY_ROAD = setOf("a0444af34368e7f76b0122f1645a2500c07e8b41a3eec85582d00df9fa157a40")
    private val PINK_FLOYD = setOf("8c18a0c305a1ae913d1e23f741db810447dfbad15e05f78a1bbaf747a1a3345b")
    private val GUNS_N_ROSES = setOf(
        "9d5a6fc43687c4393dd913f4950e519e5c33dbfd575386df294d6e5b8587ef8f",
        "32aa91e72fd911a170048acf10d90c2ef1039c65a696e0f184572a3ed15ae18b",
    )
    private val BOB_MARLEY = setOf(
        "a43a98d31dbfce28f218cf6c6eaf437b9f3fb6181f83804ce50b080248fe4320",
        "f26c4c354eebfc27cefa9bb5941a6f9ded9a76dca6118dcb0bd6b66bc6d3b5c7",
    )

    /** Returns the egg for this track's tags, or null. */
    fun match(title: String, artist: String, album: String, isAudiobook: Boolean): Egg? {
        if (isAudiobook) return null
        val t = normalise(title)
        val ar = normalise(artist)
        val al = normalise(album)
        if (t.isNotEmpty() && ar.isNotEmpty() && digest("$t|$ar") in HOTEL_CALIFORNIA) return Egg.HOTEL_CALIFORNIA
        if (al.isNotEmpty() && ar.isNotEmpty() && digest("$al|$ar") in ABBEY_ROAD) return Egg.ABBEY_ROAD
        if (ar.isEmpty()) return null
        if (digest(ar) in PINK_FLOYD) return Egg.PINK_FLOYD
        if (digest(ar) in GUNS_N_ROSES) return Egg.GUNS_N_ROSES
        val firstTwo = ar.split(' ').take(2).joinToString(" ")
        if (digest(firstTwo) in BOB_MARLEY) return Egg.BOB_MARLEY
        return null
    }

    /** NFKD, no combining marks, apostrophes (straight or curly) to spaces so "N'Roses" splits, lowercase, punctuation dropped, spaces collapsed, leading "the " dropped. */
    private fun normalise(input: String?): String {
        if (input.isNullOrBlank()) return ""
        val decomposed = Normalizer.normalize(input.replace('’', ' ').replace('‘', ' ').replace('ʼ', ' ').replace('\'', ' '), Normalizer.Form.NFKD)
        val noMarks = decomposed.replace(COMBINING_MARKS, "")
        val lower = noMarks.lowercase(Locale.ROOT)
        val letters = lower.filter { it.isLetterOrDigit() || it == ' ' }
        return letters.split(' ').filter { it.isNotEmpty() }.joinToString(" ").removePrefix("the ")
    }

    private fun digest(key: String): String =
        MessageDigest.getInstance("SHA-256").digest(key.toByteArray(StandardCharsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    private val COMBINING_MARKS = Regex("\\p{Mn}+")
}
