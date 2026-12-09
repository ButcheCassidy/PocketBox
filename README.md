# Pocket Box

*Your music, your saddlebag. No strings, no signal.*

[![Donate: support Pocket Box](https://img.shields.io/badge/Donate-Support%20Pocket%20Box-orange?style=for-the-badge)](DONATE.md)

Pocket Box is free, with no ads and no paid version. If it earns a spot in your saddlebag, **[a donation](DONATE.md)** helps keep it going. Never expected, always appreciated.

Pocket Box is an offline music player for Android, built with Material 3 Expressive. It plays the music you already keep on your phone, shows you exactly what quality you're hearing, and stays out of your business.

**Who it's for:** people who keep MP3s or lossless music (FLAC, ALAC, WAV, AIFF and more), and their audiobooks, stored locally on their device.

**Runs on:** Google Pixel 6 and newer (Fold models excluded), on GrapheneOS or stock Android 14+.

<p align="center">
  <img src=".github/screenshots/now-playing.jpg" width="19%" alt="Now Playing: centred art, quality chips, wavy progress bar and controls">
  <img src=".github/screenshots/albums.jpg" width="19%" alt="Albums tab with Recently played, Most played and Recently added shelves">
  <img src=".github/screenshots/songs.jpg" width="19%" alt="Songs tab in A to Z order with letter headers and the letter rail">
  <img src=".github/screenshots/singles-and-eps.jpg" width="19%" alt="Singles and EPs tab with Hi-Res badges">
  <img src=".github/screenshots/equalizer.jpg" width="19%" alt="The 10-band equalizer">
</p>

---

## What it doesn't do

Let's get this out of the way first, because it matters:

- **No streaming.** Pocket Box plays files on your phone. That's the whole job.
- **No internet access at all.** The app doesn't even ask for the network permission, so it couldn't go online if it wanted to. Album art and lyrics come only from your own files.
- **No accounts, no ads, no tracking, no analytics, no crash reports.** Nothing about you or your music ever leaves the phone.
- **No permission prompts.** Pocket Box asks for nothing at runtime. You pick your music folders with Android's own folder picker, and Pocket Box can see those folders and nothing else.

**Bluetooth just works, without a Bluetooth permission.** Sending audio to headphones and speakers is handled by Android itself, and play/pause/skip buttons on your headphones reach the app through the standard media session. Reading the name of the connected device needs no permission either. So Pocket Box never asks for `BLUETOOTH_CONNECT`.

## Features

### Playback
- Gapless playback, with optional crossfade from 0 to 12 seconds
- A real queue: drag to reorder, swipe to remove, play next, add to queue, clear, save as a playlist, and undo the last change
- Shuffle that plays every song once before repeating, and puts the original order back when you turn it off
- Repeat off, repeat all and repeat one
- Playback speed and pitch, and a sleep timer (minutes or end of the song, with an optional fade-out)
- ReplayGain from your tags (track or album mode, with a pre-amp)
- A 10-band equalizer and bass boost, with built-in presets and your own saved ones
- An optional **up-sampling** switch on the Equalizer screen: off by default; when on, Pocket Box converts each song to 48 or 96 kHz itself, with a high-quality filter, before Android gets it. It changes the format, not the music: it can't bring back detail an MP3 or AAC encoder removed.
- Picks up exactly where you left off, even after a restart
- Ducks or pauses for calls, pauses when headphones come out, and can resume when Bluetooth reconnects (off by default)
- Lock screen, notification, Quick Settings and headphone controls; connected devices can browse your library

### Audio quality, shown honestly
- **Source quality** for every file: codec, sample rate, bit depth, bitrate (constant, variable or average), channels, size and length, with a **Lossy**, **Lossless** or **Hi-Res Lossless** badge. 16-bit at 44.1 kHz is marked **CD quality**; lossless up to 48 kHz (16- or 24-bit) is **Lossless**; only lossless above 48 kHz is **Hi-Res Lossless**
- Every song reaches Android as **32-bit float**, which carries 16- and 24-bit audio exactly, including with up-sampling, speed and pitch. The Audio quality panel shows what Android actually receives
- **Output quality**: what's actually reaching your speaker, wired headphones, USB-C DAC or Bluetooth device, with the output sample rate and format where Android shares them
- A **Resampled** indicator when the file's rate differs from the output's, with a short explanation of why that happens
- An optional **bit-perfect mode for USB DACs** on Android 14 and later, with a clear status and a graceful fallback when a DAC or phone can't do it
- It never invents numbers. If Android doesn't tell it something (like the Bluetooth codec), it says so.

### Material 3 Expressive design
- A big play button that **morphs its shape**, a circle when paused and a rounded square when playing
- A **wavy progress bar** that ripples while music plays and flattens when you pause
- Previous, play and next in an **expressive button group** that squishes and nudges as you press
- A **perfectly centred Now Playing screen**: art, title, quality chips, progress bar and controls all share one centre line, on every Pixel from the 6 to the 10 Pro XL
- A softly **blurred copy of the album art** behind everything, tinted so text always stays readable
- **Swipe the art to skip**: it follows your finger, the next cover slides in, and the art shrinks gently while you drag, just like it does when paused
- **Tap the art to flip it** and read the lyrics in the same square
- Expressive switches, sliders, chips, toggles, loading shapes and navigation everywhere else
- Respects Android's "Remove animations" setting

### Your colours, your way
- Light, dark or follow the system, with a pure-black AMOLED option
- Colours from your wallpaper (Material You), from the album art that's playing, or a colour you pick yourself
- Light and dark are generated as true matching colour schemes, not a cheap inversion, and every combination meets WCAG AA contrast
- You choose all this on first launch, with a live preview of Now Playing

### A tidy library
- **Songs**, **Albums**, **Singles & EPs**, **Audiobooks**, **Playlists**, **Folders** and **Artists**, in tabs you can reorder or hide; the app reopens on the tab you left
- Sort songs by title, artist, date added or file size, and albums by artist then year, title, year, date added or size, each ascending or descending; each album lists its songs disc by disc, track by track
- Albums with no cover get a plain grey placeholder, and with album-art colours on, a neutral grey theme
- Singles and EPs get their own shelf, from your tags or worked out from the track count and length, and you can override it
- Songs by title get letter headers and a fast-scroll letter rail
- Artist pages with their albums, singles & EPs and all their songs
- Sorting that ignores case, accents and a leading "The", "A" or "An", and puts "Track 2" before "Track 10"
- Compilations stay together under "Various Artists"
- Playlists you can create, rename, reorder and delete, plus `.m3u`/`.m3u8` import and export
- Favourites, genres, years and composers; hide very short tracks; leave out subfolders
- Quick rescans that only read new or changed files

### Instant search
- Results update with every letter you type
- The best matches come first: titles that start with what you typed, then titles with a word that does, and so on
- Forgives small typos ("Beatels" still finds The Beatles)
- Grouped into a top result, songs, albums, singles & EPs and artists, with filter chips
- **Artist › Album** view: matches filed by artist, then album, then song; open each level right in the results, or jump to the full page
- Your recent searches stay on the phone, and you can clear them

### Listening history that stays on your phone
- Recently played, Most played and Recently added shelves on the Albums tab
- A play counts after 30 seconds or half the song, whichever comes first
- Pause history any time, or wipe it with one tap. It's never backed up or sent anywhere.

### A queue that respects you
- Tapping a song plays that list from that song, the way you'd expect
- If you've queued songs by hand, Pocket Box asks before clearing them
- Every queue replacement comes with an **Undo**

### File integrity check
Every song gets a one-time check the first time it's added to your library. It doesn't matter where the file came from. Pocket Box looks through the file's structure, tags and metadata and reports what doesn't belong in a music file, such as:

- an embedded file, an app, an archive, a script or other program code
- data tucked in after the album-art image, or after the end of the music
- data hidden in space that should be empty
- another program's private data, or an extra stream such as video
- web or script code inside a text tag
- a raw AAC file too damaged to play safely

It doesn't look inside the audio itself or inside the album-art image: only the audio and image decoders read those. [SECURITY.md](SECURITY.md) lists exactly what is covered.

Common harmless extras (store IDs, encoder notes, ReplayGain values, cue sheets, empty padding) don't trigger a warning, so normal ripped and purchased music passes quietly.

When something is found, Pocket Box **holds that song back** and tells you. Under **Settings → Library → Held-back songs** you can see exactly what was found and where, and add the song anyway if you trust it. Pocket Box never opens or runs anything it finds. It only ever plays the audio.

### Audiobooks, kept apart
Audiobooks get their own **Audiobooks** tab in the library. Add a folder of books right from that tab, or mark a folder you already added as an **audiobook folder**, and everything inside moves out of your music and into the tab. Your albums, songs, artists, search and history stay music only.

- Each book shows how far along you are and how much is left
- **Your place is saved automatically** every few seconds, and whenever you pause, skip or close the app
- **Bookmarks**: tap the bookmark button in Now Playing to save the exact spot; jump back to any of them from the book's page
- When you come back, Pocket Box asks **"Pick up where you left off?"** and offers **Continue**, or a jump to one of your latest bookmarks
- Back 30 seconds and forward 30 seconds buttons, and chapters always play in order (no shuffle, no crossfade)
- Playback speed works as usual, for those long trails
- Optional **Skip silence** (Settings › Playback, or the speed sheet while a book plays) shortens long pauses in chapters; music is never changed

#### How to add your audiobooks

<img src=".github/screenshots/audiobook-folder.jpg" width="240" align="right" alt="Settings, Library: the audiobook button sits next to each music folder, before the hide-subfolder and remove buttons">

**Give your books their own folder** on the phone first, for example `Audiobooks`, with one folder per book inside it. Pocket Box turns a whole folder into audiobooks, so keep your music somewhere else.

**The quick way (a new folder):**
1. Open the **Audiobooks** tab in the library.
2. Tap **Add audiobook folder** and pick your audiobooks folder. That's it: your books appear in the tab.

**Already added the folder as music?**
1. Go to **Settings → Library**. Your folders are listed under **Music folders**.
2. Tap the **audiobook button** (the open book, circled in the picture) next to that folder. It lights up, and the folder now says **Audiobook folder**. No rescan needed.
3. Head back to the library: your books are waiting in the **Audiobooks** tab.

Tap the audiobook button again any time to turn the folder back into music.

**Adding more books later** is as easy as copying them into the audiobook folder. Pocket Box finds them the next time it scans (or tap **Rescan now** on the same screen).

Chapters play in track-number order, then by file name, so files named `01`, `02`, `03` … always play in the right order. Books are grouped by their album tag, the same way albums are.

<br clear="right">

### Lyrics and widget
- Lyrics from your own `.lrc` files or embedded tags. Synced lyrics scroll smoothly with the current line highlighted, and you can tap a line to jump there.
- **Word-by-word lyrics**: with "enhanced" `.lrc` files that time each word (`<mm:ss.xx>`), the words light up as they're sung, karaoke style
- **Lyrics a little early or late?** Nudge the timing for that song in quarter-second steps right in the lyrics view; Pocket Box remembers it
- A home-screen widget with the art, the song and the controls, in your chosen colours

## Supported formats

| Format | Files |
|---|---|
| MP3, MP2 | `.mp3`, `.mp2` |
| AAC and ALAC | `.m4a`, `.m4b`, `.mp4`, `.aac` |
| FLAC | `.flac` (also inside Ogg) |
| Ogg Vorbis, Opus | `.ogg`, `.oga`, `.opus` |
| WAV | `.wav` (PCM and float, including RF64) |
| AIFF | `.aif`, `.aiff`, `.aifc` |
| Matroska audio | `.mka` |

Album art comes from the file itself, or from a `cover.jpg`, `folder.jpg` or `front.png` (and similar) in the same folder.

## Permissions

Pocket Box asks for nothing when you run it. These are the only permissions it declares, all granted automatically at install:

| Permission | Why it's there |
|---|---|
| `FOREGROUND_SERVICE` | Keeps music playing with the screen off or the app in the background |
| `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Android 14+ requires every background service to say what it does; Pocket Box's only one plays media |
| `WAKE_LOCK` | Stops the phone's processor from sleeping mid-song while music is playing; released as soon as you pause |
| `MODIFY_AUDIO_SETTINGS` | Needed only by the optional bit-perfect USB DAC mode, to choose the output format for Pocket Box's own audio. It can't record, read files or reach the network. |

Android also adds one internal signature-level permission that only Pocket Box itself can hold (it protects the app's own internal messages). There is **no** internet, storage, media, notification, Bluetooth, location, contacts or sensor permission.

## Supported devices

| Device | Series | Status |
|---|---|---|
| Pixel 6 | Pixel 6 | Supported |
| Pixel 6 Pro | Pixel 6 | Supported |
| Pixel 6a | Pixel 6 | Supported |
| Pixel 7 | Pixel 7 | Supported |
| Pixel 7 Pro | Pixel 7 | Supported |
| Pixel 7a | Pixel 7 | Supported |
| Pixel 8 | Pixel 8 | Supported |
| Pixel 8 Pro | Pixel 8 | Supported |
| Pixel 8a | Pixel 8 | Supported |
| Pixel 9 | Pixel 9 | Supported |
| Pixel 9 Pro | Pixel 9 | Supported |
| Pixel 9 Pro XL | Pixel 9 | Supported |
| Pixel 9a | Pixel 9 | Supported |
| Pixel 10 | Pixel 10 | Supported |
| Pixel 10 Pro | Pixel 10 | Supported |
| Pixel 10 Pro XL | Pixel 10 | Supported |

**Pixel Fold, Pixel 9 Pro Fold, Pixel 10 Pro Fold and all other Fold models are not supported.** Pixel 5 and older are not supported either.

Why Pixel 6 is the minimum: it's the oldest Pixel that runs Android 14, which Pocket Box and its USB DAC bit-perfect mode need, and the oldest one GrapheneOS still supports; and it runs 64-bit apps, so the app carries only 64-bit code and stays small. On the Pixel 8 and newer, GrapheneOS also uses hardware memory tagging, which catches memory bugs before they become security problems.

**Heads up for Pixel 6 and 7 owners:** these phones are at or near the end of their security updates. Google's guaranteed updates end on these dates (from the [GrapheneOS FAQ](https://grapheneos.org/faq#device-lifetime)):

| Device | Guaranteed updates until |
|---|---|
| Pixel 6, Pixel 6 Pro | October 2026 (already ended) |
| Pixel 6a | July 2027 |
| Pixel 7, Pixel 7 Pro | October 2027 |
| Pixel 7a | May 2028 |

After that, GrapheneOS may offer temporary extended support releases, but they can't include full security patches and are meant only as a last resort while you move to a newer phone. Pocket Box keeps working on these phones, but the phone itself stops getting full security fixes. The Pixel 8 and newer get 7 years of updates (Pixel 8 and 8 Pro until October 2030), so they're the better pick for the long ride.

## Saddle up

1. Go to this repository's **Releases** page and download the latest `PocketBox-x.y.z.apk` and its `.sha256` file.
2. Check the download wasn't damaged or swapped. In a terminal, in the download folder:
   - Linux: `sha256sum -c PocketBox-x.y.z.apk.sha256`
   - macOS: `shasum -a 256 -c PocketBox-x.y.z.apk.sha256`
   - Windows (PowerShell): `Get-FileHash PocketBox-x.y.z.apk`, then compare the hash with the one in the `.sha256` file

   Linux and macOS should print `OK`.
3. Copy the APK to your phone and open it there. Don't open it on the computer: an APK is a special kind of ZIP file, so a Mac tries to unpack it and says "decompression failed". That's normal, and the file is fine. On GrapheneOS, Android asks you to allow installs from the app you opened it with; allow it for that one app.
4. Open Pocket Box, pick your music folders, choose a look, and you're done.

Updates install over the old version as long as they're signed with the same key.

**From 1.2.0, releases use a new signing key** (the old one was lost), so 1.2.0 can't install over 1.1.0 or older. Export your playlists, uninstall the old version, then install 1.2.0. Later updates install over 1.2.0 as usual. To check an APK really comes from this project, compare its certificate with:

```
SHA-256: af4e40fee9ca8435a1fc2904f6a4018718ee23452c2f4621f3e62a206ae743f0
```

```bash
apksigner verify --print-certs PocketBox-1.2.0.apk
```

### Checking where a release came from

From 1.2.0, commits and release tags are signed with the owner's SSH signing key, so GitHub marks them **Verified**. The key's fingerprint is:

```
SHA256:Bg+oJGA0Qqy2iTXeckkkS+8n6uAhg1SG23mfyvSBDdo
```

Each release also has a `SHA256SUMS.txt` that covers the APK and the source-code ZIP. Download them into one folder, then:

```bash
sha256sum -c SHA256SUMS.txt --ignore-missing
```

(On macOS use `shasum -a 256 -c SHA256SUMS.txt` instead.) Every file you downloaded should print `OK`.

## Building from source

Everything you need, step by step and written for people who've never built an app, is in [BUILDING.md](BUILDING.md). One command produces a signed APK.

## Privacy and security

Pocket Box can't reach the internet, reads only the folders you give it, treats every music file as untrusted, checks each new file for hidden contents, keeps everything it knows on your phone (and out of backups), and contains no web views or downloadable code. The full threat model, and how to report a vulnerability, are in [SECURITY.md](SECURITY.md).

## Known limitations

- **Bluetooth codec details:** Android doesn't share which Bluetooth codec is in use with ordinary apps, so Pocket Box shows "Bluetooth: codec not exposed by Android" instead of guessing.
- **Resampling:** Android mixes each output at one rate. The phone speaker usually runs at 48 kHz; a USB DAC can often run higher (192 kHz or more, 24-bit) and Bluetooth LDAC up to 96 kHz, 24-bit, depending on the device. A file at a different rate is converted on the way out unless bit-perfect USB mode is active, and Pocket Box shows when that happens.
- **32-bit float output** keeps every bit of a 16- or 24-bit file through Pocket Box's own processing (up-sampling runs in float; speed and pitch are applied by Android's audio output, which also works in float). Two exceptions: **bit-perfect USB** keeps each file's own format, and audiobook **Skip silence** works in 16-bit, because Media3's silence processor does. Switching either on or off briefly restarts the audio output. Float adds no detail to a 16-bit or lossy file; it only avoids extra rounding.
- **Bit-perfect mode** works only with USB DACs (and phones) that accept the file's exact format. While it's on, the equalizer, speed, pitch, ReplayGain and crossfade are switched off, because any of them would change the bits.
- **ReplayGain** only turns songs down, never up, so nothing ever clips. Very quiet tracks aren't boosted.
- **The integrity check** looks for things that shouldn't be in a music file. It can't prove a file is harmless, and it runs only the first time a song is added, not every time it plays.
- **Formats Android reads for Pocket Box** (Matroska audio, raw AAC) show fewer quality details than the formats it reads itself.
- **Nothing online, by design:** no streaming, no downloaded artwork or lyrics, no update checks.

## A word on GrapheneOS facts

Details about GrapheneOS in this README (supported phones, update end dates, security features) were correct when written, but GrapheneOS moves faster than this page, and this README won't always be updated to match the latest GrapheneOS facts and versions. **Do your own research** before you rely on them, straight from the source:

- [GrapheneOS FAQ](https://grapheneos.org/faq): supported devices and how long each one gets updates
- [Releases](https://grapheneos.org/releases): the current versions and what changed
- [Features](https://grapheneos.org/features): what GrapheneOS adds over stock Android
- [Install guide](https://grapheneos.org/install/): how to install it on your Pixel

What this README **will** always keep up to date: how to use Pocket Box itself, including step-by-step instructions for every new feature.

## Support Pocket Box

Pocket Box is made by one person, in spare time, and tested on real phones. It's free and will stay free: no ads, no accounts, no paid version. If it's become part of your day and you'd like to help keep the trail going, a donation pays for new features, fixes and test hardware. **[See how to donate](DONATE.md)** (Monero, Solana or USDC on Solana; only use the addresses on that page).

Not in a position to give? That's completely fine. Starring the repository, reporting a bug with clear steps, or telling a friend helps just as much.

## License

Copyright (c) 2026 ButcheCassidy - The Nomadic Rebel.

Pocket Box is source-available under the [PolyForm Noncommercial License 1.0.0](LICENSE). Use it, build it, change it and share it, yours or modified, for any noncommercial purpose: personal use, study, hobby projects, charities, schools and the community. Selling it, or using it to make money, isn't allowed. Anyone you share it with gets the same terms, and the copyright notice stays with every copy. Third-party components and their licences are listed in [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md).

---

Thanks for riding along with Pocket Box. If you'd like to help it grow, a donation goes a long way, and thank you very much in advance.

Made by **ButcheCassidy - The Nomadic Rebel** · [Donate](DONATE.md)
