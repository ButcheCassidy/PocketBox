// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Strict 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain

import io.github.butchecassidy.pocketbox.domain.model.Album
import io.github.butchecassidy.pocketbox.domain.model.AlbumSort
import io.github.butchecassidy.pocketbox.domain.model.LibraryTab
import io.github.butchecassidy.pocketbox.domain.model.ReleaseType
import io.github.butchecassidy.pocketbox.domain.model.SongSort
import io.github.butchecassidy.pocketbox.domain.model.TabOrder
import io.github.butchecassidy.pocketbox.domain.model.UserSettings
import io.github.butchecassidy.pocketbox.domain.sort.AlbumOrder
import org.junit.Assert.assertEquals
import org.junit.Test

class LibraryOrderTest {
    @Test
    fun `new default tab order starts with Songs`() {
        assertEquals(
            listOf(LibraryTab.SONGS, LibraryTab.ALBUMS, LibraryTab.SINGLES, LibraryTab.AUDIOBOOKS, LibraryTab.PLAYLISTS, LibraryTab.FOLDERS, LibraryTab.ARTISTS),
            UserSettings().tabOrder,
        )
        assertEquals(LibraryTab.entries.toSet(), LibraryTab.defaultOrder.toSet())
        assertEquals(LibraryTab.SONGS, UserSettings().visibleTabs.first())
    }

    @Test
    fun `saved old defaults move to the new default, a user's own order is kept`() {
        assertEquals(LibraryTab.defaultOrder, TabOrder.parse(null))
        assertEquals(LibraryTab.defaultOrder, TabOrder.parse("ALBUMS,SINGLES,SONGS,ARTISTS,PLAYLISTS,FOLDERS,AUDIOBOOKS"))
        assertEquals(LibraryTab.defaultOrder, TabOrder.parse("ALBUMS,SINGLES,SONGS,ARTISTS,PLAYLISTS,FOLDERS"))
        val own = "FOLDERS,ALBUMS,SINGLES,SONGS,ARTISTS,PLAYLISTS,AUDIOBOOKS"
        assertEquals(own, TabOrder.parse(own).joinToString(",") { it.name })
        // A custom 1.0 order gains Audiobooks at the end; unknown names are dropped.
        assertEquals(
            listOf(LibraryTab.PLAYLISTS, LibraryTab.SONGS, LibraryTab.ALBUMS, LibraryTab.SINGLES, LibraryTab.FOLDERS, LibraryTab.ARTISTS, LibraryTab.AUDIOBOOKS),
            TabOrder.parse("PLAYLISTS,SONGS,BOGUS,ALBUMS,SINGLES,FOLDERS,ARTISTS"),
        )
    }

    @Test
    fun `each sort has its usual direction and new sorts exist`() {
        assertEquals(false, SongSort.TITLE.descendingByDefault)
        assertEquals(true, SongSort.RECENTLY_ADDED.descendingByDefault)
        assertEquals(true, SongSort.SIZE.descendingByDefault)
        assertEquals(true, AlbumSort.SIZE.descendingByDefault)
        assertEquals(true, AlbumSort.YEAR.descendingByDefault)
    }

    private fun album(key: String, year: Int?) = Album(key, key, "A", "a", year, 1, 1, 0, null, null, ReleaseType.ALBUM, false, 0)

    @Test
    fun `flipping direction reverses, and oldest-first keeps unknown years last`() {
        val newestFirst = listOf(album("c", 2020), album("b", 2010), album("a", 2000), album("x", null))
        assertEquals(newestFirst, AlbumOrder.apply(newestFirst, AlbumSort.YEAR, descending = true))
        assertEquals(listOf("a", "b", "c", "x"), AlbumOrder.apply(newestFirst, AlbumSort.YEAR, descending = false).map { it.key })
        val az = listOf(album("a", 1), album("b", 2))
        assertEquals(listOf("b", "a"), AlbumOrder.apply(az, AlbumSort.TITLE, descending = true).map { it.key })
        assertEquals(az, AlbumOrder.apply(az, AlbumSort.TITLE, descending = false))
    }
}
