// Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel. Licensed under PolyForm Noncommercial 1.0.0. See LICENSE.
package io.github.butchecassidy.pocketbox.domain.model

import io.github.butchecassidy.pocketbox.domain.audio.SpatializerEngine

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Where the theme's seed colour comes from. */
enum class ColorSource { DYNAMIC, ALBUM_ART, CUSTOM }

/** Album-art outline, chosen from the official Material shapes in Settings → Appearance. */
enum class ArtShape { ROUNDED_SQUARE, CIRCLE, COOKIE, CLOVER, SUNNY, ARCH, SLANTED, PILL }

/** The background behind Now Playing. */
enum class NowPlayingStyle { BLURRED_ART, GRADIENT, PLAIN }

/** Whether lyrics fill and lift as they are sung (SWEEP) or show plain text (OFF). Applies to every lyrics view. */
enum class LyricAnimation { SWEEP, OFF }

enum class LibraryTab(val label: String) {
    ALBUMS("Albums"),
    SINGLES("Singles & EPs"),
    SONGS("Songs"),
    ARTISTS("Artists"),
    PLAYLISTS("Playlists"),
    FOLDERS("Folders"),
    AUDIOBOOKS("Audiobooks"),
    ;

    companion object {
        /** The order on a fresh install (and for anyone who never reordered): Songs first. */
        val defaultOrder: List<LibraryTab> = listOf(SONGS, ALBUMS, SINGLES, AUDIOBOOKS, PLAYLISTS, FOLDERS, ARTISTS)
    }
}

/** Album sort keys. [descendingByDefault] is the direction picked when the user chooses this key. */
enum class AlbumSort(val label: String, val descendingByDefault: Boolean) {
    ARTIST_YEAR("Artist, then year", false),
    TITLE("Title", false),
    YEAR("Year", true),
    RECENTLY_ADDED("Date added", true),
    SIZE("Size", true),
}

/** Song sort keys. [descendingByDefault] is the direction picked when the user chooses this key. */
enum class SongSort(val label: String, val descendingByDefault: Boolean) {
    TITLE("Title", false),
    ARTIST("Artist", false),
    RECENTLY_ADDED("Date added", true),
    SIZE("Size", true),
}

/**
 * The rate the up-sampling switch converts songs to before Android gets them. It changes the format
 * only; it can't restore detail a lossy encoder removed.
 */
enum class UpsampleRate(val hz: Int) {
    HZ_48000(48_000),
    HZ_96000(96_000),
}

enum class ReplayGainMode { OFF, TRACK, ALBUM }

enum class RepeatMode { OFF, ALL, ONE }

/** Everything the user can change, with safe defaults for a first launch. */
data class UserSettings(
    // Appearance
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val amoledBlack: Boolean = false,
    val colorSource: ColorSource = ColorSource.DYNAMIC,
    val customSeedColor: Int = DEFAULT_SEED_COLOR,
    val artShape: ArtShape = ArtShape.ROUNDED_SQUARE,
    val nowPlayingStyle: NowPlayingStyle = NowPlayingStyle.BLURRED_ART,
    val lyricAnimation: LyricAnimation = LyricAnimation.SWEEP,
    val gridColumns: Int = 0,
    val albumsAsGrid: Boolean = true,
    val tabOrder: List<LibraryTab> = LibraryTab.defaultOrder,
    val hiddenTabs: Set<LibraryTab> = emptySet(),
    val showRecentlyPlayed: Boolean = true,
    val showMostPlayed: Boolean = true,
    val showRecentlyAdded: Boolean = true,
    val hapticsEnabled: Boolean = true,
    // Library
    val albumSort: AlbumSort = AlbumSort.ARTIST_YEAR,
    val albumSortDescending: Boolean = AlbumSort.ARTIST_YEAR.descendingByDefault,
    val songSort: SongSort = SongSort.TITLE,
    val songSortDescending: Boolean = SongSort.TITLE.descendingByDefault,
    val minTrackSeconds: Int = 0,
    // Playback
    val crossfadeSeconds: Int = 0,
    val confirmQueueReplace: Boolean = true,
    val replayGainMode: ReplayGainMode = ReplayGainMode.OFF,
    val replayGainPreampDb: Float = 0f,
    val pauseOnDisconnect: Boolean = true,
    val resumeOnBluetooth: Boolean = false,
    val playbackSpeed: Float = 1f,
    val playbackPitch: Float = 1f,
    val bitPerfect: Boolean = false,
    /** The up-sampling switch (Equalizer screen). Off means no conversion at all. */
    val upsampling: Boolean = false,
    val upsampleRate: UpsampleRate = UpsampleRate.HZ_48000,
    /** Skip silent stretches in audiobook chapters (never in music). */
    val skipSilenceInBooks: Boolean = false,
    // Audio effects
    val eqEnabled: Boolean = false,
    val eqBandsDb: List<Float> = List(EQ_BANDS) { 0f },
    val eqPresetName: String = "Flat",
    val bassBoost: Float = 0f,
    /** The Spatializer (float output path only; see AudioSettings). Takes effect from the next track. */
    val spatializerEnabled: Boolean = false,
    /** The Spatializer strength, 0..1. */
    val spatializerStrength: Float = SpatializerEngine.STANDARD_STRENGTH,
    // Privacy
    val historyPaused: Boolean = false,
    // First run
    val onboardingDone: Boolean = false,
) {
    /** The rate up-sampling converts to: null when the switch is off, or bit-perfect output overrides it. */
    val effectiveOutputRateHz: Int? get() = if (upsampling && !bitPerfect) upsampleRate.hz else null

    /** Visible tabs in the user's order; never empty, so the library always has something to show. */
    val visibleTabs: List<LibraryTab> get() = tabOrder.filterNot { it in hiddenTabs }.ifEmpty { listOf(LibraryTab.SONGS) }

    companion object {
        const val EQ_BANDS = 10
        const val DEFAULT_SEED_COLOR = 0xFFE07A3F.toInt()
        const val MAX_CROSSFADE_SECONDS = 12
    }
}

/**
 * A saved Spatializer strength made safe to use: missing or non-finite values give the Standard
 * strength, and anything else is clamped to 0..1.
 */
fun sanitizeSpatializerStrength(raw: Float?): Float =
    if (raw == null || !raw.isFinite()) SpatializerEngine.STANDARD_STRENGTH else raw.coerceIn(0f, 1f)

/** A list's saved scroll position, so the app reopens exactly where the user left it. */
data class ScrollPosition(val index: Int, val offset: Int)

/** Local-only state for the once-in-a-while donation reminder (see DonationReminderPolicy). */
data class DonationState(
    val firstLaunchEpochDay: Long?,
    val playDays: Set<Long>,
    val status: DonationStatus,
    val lastShownEpochDay: Long?,
    val remindersEnabled: Boolean,
)

enum class DonationStatus { NEVER_SHOWN, MAYBE_LATER, FINISHED }
