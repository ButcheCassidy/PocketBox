// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.sort

import io.github.butchecassidy.pocketbox.domain.model.Album
import io.github.butchecassidy.pocketbox.domain.model.AlbumSort

/** Turns a release list from its sort's default direction into the direction the user picked. */
object AlbumOrder {
    fun apply(albums: List<Album>, sort: AlbumSort, descending: Boolean): List<Album> = when {
        descending == sort.descendingByDefault -> albums
        // Oldest first, but releases with no year stay at the end (stable: ties keep their order).
        sort == AlbumSort.YEAR -> albums.sortedWith(compareBy(nullsLast()) { it.year })
        // Artists Z–A, each artist's newest first, releases with no year still at the end of each artist.
        sort == AlbumSort.ARTIST_YEAR -> albums.asReversed().let { reversed ->
            val run = HashMap<String, Int>()
            reversed.forEachIndexed { index, album -> run.getOrPut(album.artistKey) { index } }
            reversed.sortedWith(compareBy<Album>({ run.getValue(it.artistKey) }, { it.year == null }))
        }
        else -> albums.asReversed()
    }
}
