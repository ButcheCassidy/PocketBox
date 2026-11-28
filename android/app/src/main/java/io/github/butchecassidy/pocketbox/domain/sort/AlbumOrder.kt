// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Strict 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.sort

import io.github.butchecassidy.pocketbox.domain.model.Album
import io.github.butchecassidy.pocketbox.domain.model.AlbumSort

/** Turns a release list from its sort's default direction into the direction the user picked. */
object AlbumOrder {
    fun apply(albums: List<Album>, sort: AlbumSort, descending: Boolean): List<Album> = when {
        descending == sort.descendingByDefault -> albums
        // Oldest first, but releases with no year stay at the end (stable: ties keep their order).
        sort == AlbumSort.YEAR -> albums.sortedWith(compareBy(nullsLast()) { it.year })
        else -> albums.asReversed()
    }
}
