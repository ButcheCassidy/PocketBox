// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.ui.eggs

import io.github.butchecassidy.pocketbox.domain.eggs.Egg
import io.github.butchecassidy.pocketbox.domain.model.AudioCodec
import io.github.butchecassidy.pocketbox.domain.model.AudioQuality
import io.github.butchecassidy.pocketbox.domain.model.BitrateMode
import io.github.butchecassidy.pocketbox.domain.model.ReplayGain
import io.github.butchecassidy.pocketbox.domain.model.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EggViewModelTest {
    private fun track(title: String, artist: String, album: String = "", audiobook: Boolean = false) = Track(
        id = 1, uri = "content://track/1", title = title, artist = artist, album = album, albumArtist = artist,
        albumKey = "album", artistKey = "artist", genre = null, composer = null, year = null, trackNumber = 1,
        discNumber = null, fileName = "1.flac", folderPath = "Music/Album",
        quality = AudioQuality(AudioCodec.FLAC, 44_100, 16, null, BitrateMode.VARIABLE, 2, 1, 200_000),
        replayGain = ReplayGain.NONE, art = null, lyricsUri = null, hasEmbeddedLyrics = false, dateAddedMs = 0,
        sortLetter = "S", isAudiobook = audiobook,
    )

    @Test
    fun `pink floyd track is the pink floyd egg`() {
        assertEquals(Egg.PINK_FLOYD, eggFor(track("Time", "Pink Floyd", "The Dark Side of the Moon")))
        assertTrue(isPinkFloyd(track("Time", "Pink Floyd")))
    }

    @Test
    fun `bob marley track is the bob marley egg and not pink floyd`() {
        assertEquals(Egg.BOB_MARLEY, eggFor(track("No Woman, No Cry", "Bob Marley")))
        assertFalse(isPinkFloyd(track("No Woman, No Cry", "Bob Marley")))
    }

    @Test
    fun `no track has no egg`() {
        assertNull(eggFor(null))
        assertFalse(isPinkFloyd(null))
    }

    @Test
    fun `audiobook chapter by pink floyd never triggers the egg`() {
        assertNull(eggFor(track("Chapter 1", "Pink Floyd", audiobook = true)))
        assertFalse(isPinkFloyd(track("Chapter 1", "Pink Floyd", audiobook = true)))
    }

    @Test
    fun `blank artist has no egg`() {
        assertNull(eggFor(track("Time", "")))
        assertFalse(isPinkFloyd(track("Time", "   ")))
    }
}
