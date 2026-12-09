// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.playback

import androidx.media3.common.C
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The id of the next queue item, read from its media id without a Player. */
class NextTrackIdTest {

    @Test
    fun noNextItemGivesNull() {
        assertNull(nextTrackIdFor({ "t:42" }, C.INDEX_UNSET))
        assertNull(nextTrackIdFor({ "t:42" }, -1))
    }

    @Test
    fun trackMediaIdGivesTrackId() {
        assertEquals(42L, nextTrackIdFor({ index -> if (index == 3) "t:42" else null }, 3))
    }

    @Test
    fun missingMediaIdGivesNull() {
        assertNull(nextTrackIdFor({ null }, 0))
    }

    @Test
    fun nonTrackMediaIdGivesNull() {
        assertNull(nextTrackIdFor({ "chapter:7" }, 0))
    }
}
