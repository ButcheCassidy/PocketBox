// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain

import io.github.butchecassidy.pocketbox.domain.model.Album
import io.github.butchecassidy.pocketbox.domain.model.Artist
import io.github.butchecassidy.pocketbox.domain.model.AudioCodec
import io.github.butchecassidy.pocketbox.domain.model.AudioQuality
import io.github.butchecassidy.pocketbox.domain.model.BitrateMode
import io.github.butchecassidy.pocketbox.domain.model.ReleaseType
import io.github.butchecassidy.pocketbox.domain.model.ReplayGain
import io.github.butchecassidy.pocketbox.domain.model.Track
import io.github.butchecassidy.pocketbox.domain.search.SearchTree
import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTreeTest {
    private fun track(id: Long, artist: String, album: String, number: Int?, disc: Int? = null) = Track(
        id = id, uri = "content://t/$id", title = "Song $id", artist = artist, album = album, albumArtist = artist,
        albumKey = album, artistKey = artist, genre = null, composer = null, year = null, trackNumber = number,
        discNumber = disc, fileName = "$id.flac", folderPath = "Music",
        quality = AudioQuality(AudioCodec.FLAC, 44_100, 16, null, BitrateMode.UNKNOWN, 2, 1, 1_000),
        replayGain = ReplayGain.NONE, art = null, lyricsUri = null, hasEmbeddedLyrics = false, dateAddedMs = 0, sortLetter = "S",
    )

    private fun album(key: String, artist: String) = Album(key, key, artist, artist, null, 1, 1, 0, null, null, ReleaseType.ALBUM, false, 0)
    private fun artist(key: String) = Artist(key, key, 1, 1, null)

    private val albums = listOf("A1" to "X", "A2" to "X", "B1" to "Y").associate { (k, a) -> k to album(k, a) }
    private val artists = listOf("X", "Y").associateWith(::artist)

    @Test
    fun `artists and releases follow the best match, songs follow track order`() {
        val ranked = listOf(track(5, "Y", "B1", 2), track(1, "X", "A2", 3), track(2, "X", "A1", 1), track(3, "X", "A2", 1), track(4, "Y", "B1", 1))
        val tree = SearchTree.build(ranked, albums, artists)
        assertEquals(listOf("Y", "X"), tree.map { it.artist.key })
        assertEquals(listOf("A2", "A1"), tree[1].releases.map { it.album.key })
        assertEquals(listOf(3L, 1L), tree[1].releases[0].songs.map { it.id })
        assertEquals(listOf(4L, 5L), tree[0].releases[0].songs.map { it.id })
        assertEquals(3, tree[1].songCount)
    }

    @Test
    fun `no disc counts as disc 1, unnumbered songs sort last within their disc`() {
        val ranked = listOf(track(1, "X", "A1", 1, disc = 2), track(2, "X", "A1", null), track(3, "X", "A1", 5, disc = 1))
        assertEquals(listOf(3L, 2L, 1L), SearchTree.build(ranked, albums, artists).single().releases.single().songs.map { it.id })
    }

    @Test
    fun `unknown releases or artists are skipped and the artist count is capped`() {
        val ranked = listOf(track(1, "Z", "A1", 1), track(2, "X", "ZZ", 1), track(3, "X", "A1", 1), track(4, "Y", "B1", 1))
        val tree = SearchTree.build(ranked, albums, artists, maxArtists = 1)
        assertEquals(listOf("X"), tree.map { it.artist.key })
        assertEquals(listOf(3L), tree.single().releases.single().songs.map { it.id })
        assertEquals(emptyList<Any>(), SearchTree.build(emptyList(), albums, artists))
    }
}
