// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.search

import io.github.butchecassidy.pocketbox.domain.model.Album
import io.github.butchecassidy.pocketbox.domain.model.Artist
import io.github.butchecassidy.pocketbox.domain.model.Track
import io.github.butchecassidy.pocketbox.domain.sort.SortKeys

/** One artist in hierarchical search, with the matching releases under it. */
data class ArtistBranch(val artist: Artist, val releases: List<ReleaseBranch>) {
    val songCount: Int get() = releases.sumOf { it.songs.size }
}

/** One release in hierarchical search, with its matching songs in track order. */
data class ReleaseBranch(val album: Album, val songs: List<Track>)

/**
 * Hierarchical search: the same matches as the grouped results, filed Artist › Album › Song so a
 * search can be narrowed step by step without leaving the search screen.
 */
object SearchTree {
    /**
     * [songs] are the matches, best first. Artists and releases appear in the order of their best
     * match; songs inside a release follow disc and track order. Songs whose release or artist isn't
     * in the maps are left out, and at most [maxArtists] artists are returned.
     */
    fun build(songs: List<Track>, albums: Map<String, Album>, artists: Map<String, Artist>, maxArtists: Int = MAX_ARTISTS): List<ArtistBranch> {
        val byArtist = LinkedHashMap<String, LinkedHashMap<String, MutableList<Track>>>()
        for (track in songs) {
            if (track.albumKey !in albums || track.artistKey !in artists) continue
            val releases = byArtist[track.artistKey]
                ?: if (byArtist.size >= maxArtists) continue else LinkedHashMap<String, MutableList<Track>>().also { byArtist[track.artistKey] = it }
            releases.getOrPut(track.albumKey) { ArrayList() } += track
        }
        return byArtist.map { (artistKey, releases) ->
            ArtistBranch(
                artist = artists.getValue(artistKey),
                releases = releases.map { (albumKey, tracks) -> ReleaseBranch(albums.getValue(albumKey), tracks.sortedWith(trackOrder)) },
            )
        }
    }

    /** The album page's order: disc, track number (unnumbered last), then file name sorted naturally. */
    private val trackOrder = compareBy<Track>({ it.discNumber ?: 1 }, { it.trackNumber == null }, { it.trackNumber ?: 0 })
        .thenBy(SortKeys.comparator) { it.fileName }

    const val MAX_ARTISTS = 30
}
