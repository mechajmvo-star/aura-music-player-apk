# Aura Music (Native Android)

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
