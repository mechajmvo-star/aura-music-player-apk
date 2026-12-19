🎵 Aura Music

Your Music. Your Aura.

Aura Music is a modern Android music player featuring a beautiful dark glass interface and smooth music playback experience.

✨ Features

- 🎧 Automatically scan local music files
- 🎵 Online music streaming
- 🎚️ Built-in Equalizer
- 🔊 Background music playback
- 🔔 Media notifications and controls
- ❤️ Favourite songs
- 🌌 Premium dark glass UI

📱 Download

"Download Aura Music v1.0.0" (https://github.com/mechajmvo-star/aura-music-player-apk/releases/tag/v1.0.0)

Installation

1. Download the APK.
2. Allow installation from unknown sources if prompted.
3. Install Aura Music.
4. Open and enjoy your music!

Developer

Aura Music — Android Music Player

Version: 1.0.0# Aura Music (Native Android)

Native Kotlin + Jetpack Compose rewrite of **Aura Music Player v7.3**, preserving the obsidian neon glass design, ambient audio engine, online streaming, and equalizer controls.

## Features
- **Desk & Spotlight:** Lavender gradient now-playing spotlight card, spinning vinyl disc, Favorite Songs quick list, and filterable track library (`All`, `Online`, `Favorites`, `Device`).
- **Local Audio Scanning:** Zero-permission Storage Access Framework folder (`Scan Folder`) and multi-file (`Files`) import with `MediaMetadataRetriever` metadata and embedded album art extraction.
- **Built-in Ambient Synth Engine:** Real-time `AudioTrack` synthesizer powering the 3 default ambient tracks (`Midnight Drift`, `Kathmandu Mist`, `Neon Starlight`) with live tone shaping.
- **Background Playback (Media3):** `AuraPlaybackService` (`MediaSessionService` + `ExoPlayer`) with lockscreen controls, audio focus handling, and hardware `Equalizer` / `BassBoost` effects.
- **Audius Online Search & Downloads:** Stream trending or searched tracks via the Audius Free API and save MP3 downloads through Android `DownloadManager`.
- **Visualizer & 5-Band Equalizer:** Beat-reactive halo ring, 26-bar spectrum waveform, interactive seek bar, wake lock toggle, 4 cycleable Aura accent themes, EQ presets, 5-band sliders (`60Hz`–`14kHz`), plus Bass and Treble boost.

## Build
Open in Android Studio or build a debug APK with:
```bash
./gradlew assembleDebug
```
## 📸 App Screenshots

### Home Screen
![Aura Music Home](screenshots/aura-home.jpg)

### Music Player
![Aura Music Player](screenshots/aura-player.jpg)
