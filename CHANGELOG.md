# Changelog

All notable changes to Pocket Box are listed here. Versions follow [Semantic Versioning](https://semver.org/).

## [1.2.0] - 2026-11-28

**New signing key: 1.2.0 can't install over 1.1.0.** The old release key was lost, so 1.2.0 is signed with a new one, and Android only accepts an update signed with the same key as the installed app. Export your playlists first (open each playlist, tap ⋮, then Export as .m3u), uninstall 1.1.0, install 1.2.0, pick your music folders again and import the playlists. Listening history, favourites and settings start fresh. Every release from now on uses the new key, so later updates install over 1.2.0 normally.

### Added
- Up-sampling switch on the Equalizer screen (off by default). When on, Pocket Box converts each song to 48 or 96 kHz with a high-quality filter before Android gets it. Audio quality shows the song's rate, the output rate, and whether a conversion happened. Bit-perfect USB mode overrides it. It changes the format, not the music.
- Artist › Album search: search results filed by artist, then album, then song, opened step by step without leaving search.
- Sort by date added or file size, ascending or descending, for songs and albums.
- Skip silence for audiobooks (Settings › Playback, or the speed sheet while a book plays). Music is never changed.
- "CD quality" label for lossless 16-bit, 44.1 kHz files.
- The build now fails if the app ever asks for network access.

### Changed
- New default tab order: Songs, Albums, Singles & EPs, Audiobooks, Playlists, Folders, Artists. If you reordered your tabs before, your order is kept.
- 24-bit and higher files now reach Android at full resolution instead of being cut to 16-bit, whenever speed and pitch are at 1× and up-sampling and Skip silence are off.
- Sort menus name each direction in plain words (A to Z, newest first, largest first), and the chosen sort is announced by TalkBack.
- During a crossfade, the outgoing song keeps its speed and pitch.
- Cover art inside Ogg, Matroska or MP4 files is never treated as video: Pocket Box only ever creates audio players.

### Fixed
- The Hi-Res badge showed on almost everything. It now follows sample rate: lossless up to 48 kHz (16- or 24-bit) is Lossless, only above 48 kHz is Hi-Res Lossless. Songs and albums already in your library are re-filed on update.
- ALAC files could play silently on some phones (reported on a Pixel 9). ALAC now uses Android's software decoder first, and falls back to another decoder if one fails.
- Albums with no cover showed odd colours. The placeholder is now plain grey, and with album-art colours on, a missing, empty, damaged or colourless cover gives a neutral grey theme.

## [1.1.0] - 2026-11-11

Installs over 1.0.0 and keeps your library, playlists, history and settings.

### Added
- Audiobooks: an Audiobooks tab with an "Add audiobook folder" button, or turn any folder into an audiobook folder in Settings › Library; books stay apart from your music. Progress is saved automatically, bookmarks save an exact spot, and on return the app offers to continue or jump to a bookmark. Back/forward 30 seconds; chapters play in order, never shuffled, repeated or crossfaded. Untagged books are named after their folder.
- Word-by-word synced lyrics for "enhanced" `.lrc` files, and a per-song lyrics timing adjustment.
- Support for the Pixel 6, 6 Pro, 6a, 7, 7 Pro and 7a.

### Fixed
- Seeking while paused now moves the time, progress bar and lyrics straight away instead of when playback resumes.
- Synced lyrics scroll back to the top before the first line, and each new song starts its lyrics fresh.
- The playlist list's song count, length and cover now match what the playlist shows.
- The ReplayGain labels in track info can now be translated.

## [1.0.0] - 2026-11-11

The first stable release. It installs over 1.0.0-beta.1 and keeps your library, playlists and settings.

### Fixed since 1.0.0-beta.1
- The app no longer keeps the player connected while it's off screen, so a paused player can shut down and stop using battery and memory.
- The sleep timer keeps time while the phone sleeps, and "end of song" follows you when you skip.
- Removing a folder during a scan, or a song disappearing while it plays, can no longer crash the app.
- Damaged AIFF files and files the integrity check can't follow are handled safely (the latter are held back for you to decide, instead of being skipped silently).
- Drag-to-reorder in playlists, actions from the song and album menus, the queue's swipe-to-remove, "Run setup again", rotation with Now Playing open, and the held-back songs notice all behave correctly.
- Counts read naturally ("1 song", not "1 songs"), and the drag handle is easier to grab.
- A WorkManager developer receiver that Pocket Box doesn't need was removed, and unused code and resources were cleaned out.

### Added
- Offline playback of MP3, AAC, ALAC, FLAC, Ogg Vorbis, Opus, WAV, AIFF and Matroska audio from folders you pick, with gapless playback, crossfade, a full queue with undo, play-once shuffle, repeat one/all, speed and pitch, a sleep timer, ReplayGain, a 10-band equalizer and bass boost.
- Source and output audio quality display, Hi-Res badge, Resampled indicator and bit-perfect USB DAC mode.
- Material 3 Expressive design: shape-morphing play button, wavy progress bar, expressive button group, a centred Now Playing screen with blurred art, swipe-to-skip and tap-to-flip lyrics.
- Light, dark and AMOLED themes from Material You, album art or a colour you pick.
- Library tabs for albums, singles & EPs, songs, artists, playlists and folders; instant typo-tolerant search; listening history that stays on the phone.
- A one-time integrity check for every new song that holds back files containing anything besides music, tags, album art and lyrics.
- Synced and plain lyrics from `.lrc` files or tags, and a home-screen widget.
