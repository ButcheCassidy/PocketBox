// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.model

/** Reads the saved library tab order. */
object TabOrder {
    /**
     * The orders earlier versions saved as their default (1.0 had no Audiobooks tab). Every settings
     * change saved the whole order, so a saved copy of an old default means the user never reordered:
     * they get the new default. Any other order is the user's own and is kept.
     */
    private val previousDefaults: List<List<LibraryTab>> = listOf(
        listOf(LibraryTab.ALBUMS, LibraryTab.SINGLES, LibraryTab.SONGS, LibraryTab.ARTISTS, LibraryTab.PLAYLISTS, LibraryTab.FOLDERS, LibraryTab.AUDIOBOOKS),
        listOf(LibraryTab.ALBUMS, LibraryTab.SINGLES, LibraryTab.SONGS, LibraryTab.ARTISTS, LibraryTab.PLAYLISTS, LibraryTab.FOLDERS),
    )

    /** Keeps the saved order, drops unknown names and appends tabs added in newer versions. */
    fun parse(raw: String?): List<LibraryTab> {
        val saved = raw.orEmpty().split(',').mapNotNull { name -> LibraryTab.entries.firstOrNull { it.name == name } }.distinct()
        if (saved.isEmpty() || saved in previousDefaults) return LibraryTab.defaultOrder
        return saved + LibraryTab.defaultOrder.filterNot { it in saved }
    }
}
