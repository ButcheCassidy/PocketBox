// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.eggs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EggMatcherTest {
    @Test
    fun hotelCaliforniaMatchesOnTitleAndArtist() {
        assertEquals(Egg.HOTEL_CALIFORNIA, EggMatcher.match("Hotel California", "Eagles", "Hotel California", false))
    }

    @Test
    fun blankAlbumDoesNotBlockHotelCalifornia() {
        assertEquals(Egg.HOTEL_CALIFORNIA, EggMatcher.match("Hotel California", "Eagles", "", false))
    }

    @Test
    fun pinkFloydMatchesWithCaseAndWhitespaceIgnored() {
        assertEquals(Egg.PINK_FLOYD, EggMatcher.match("Some Track", "Pink Floyd", "", false))
        assertEquals(Egg.PINK_FLOYD, EggMatcher.match("x", "PINK FLOYD ", "", false))
    }

    @Test
    fun gunsNRosesMatchesCurlyApostropheAndAnd() {
        assertEquals(Egg.GUNS_N_ROSES, EggMatcher.match("x", "Guns N’ Roses", "", false))
        assertEquals(Egg.GUNS_N_ROSES, EggMatcher.match("x", "Guns and Roses", "", false))
        assertEquals(Egg.GUNS_N_ROSES, EggMatcher.match("x", "Guns N'Roses", "", false))
        assertEquals(Egg.GUNS_N_ROSES, EggMatcher.match("x", "Guns N’Roses", "", false))
    }

    @Test
    fun albumAloneDoesNotMatchAbbeyRoad() {
        assertNull(EggMatcher.match("x", "", "Abbey Road", false))
    }

    @Test
    fun abbeyRoadMatchesAlbumAndArtistWithLeadingTheIgnored() {
        assertEquals(Egg.ABBEY_ROAD, EggMatcher.match("x", "The Beatles", "Abbey Road", false))
    }

    @Test
    fun audiobookNeverMatches() {
        assertNull(EggMatcher.match("Hotel California", "Eagles", "Hotel California", true))
        assertNull(EggMatcher.match("x", "Bob Marley", "", true))
    }

    @Test
    fun blankInputsDoNotMatchOrThrow() {
        assertNull(EggMatcher.match("", "", "", false))
    }

    @Test
    fun bobMarleyMatchesVariantsOfTheArtistName() {
        assertEquals(Egg.BOB_MARLEY, EggMatcher.match("x", "Bob Marley", "", false))
        assertEquals(Egg.BOB_MARLEY, EggMatcher.match("x", "Bob Marley & The Wailers", "", false))
        assertEquals(Egg.BOB_MARLEY, EggMatcher.match("x", "Bob Marley and the Wailers", "", false))
        assertEquals(Egg.BOB_MARLEY, EggMatcher.match("x", "Marley, Bob", "", false))
    }

    @Test
    fun otherMarleysDoNotMatch() {
        assertNull(EggMatcher.match("x", "Ziggy Marley", "", false))
        assertNull(EggMatcher.match("x", "Damian Marley", "", false))
    }
}
