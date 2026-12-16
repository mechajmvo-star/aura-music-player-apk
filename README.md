# Aura Music Player v4.1 (APK & GitHub Actions Ready)

This repository contains the **Aura Music Player v4.1** web app (`www/index.html`) along with **Capacitor** configuration and a **GitHub Actions** workflow (`.github/workflows/build-apk.yml`) that automatically compiles a debug `.apk` when you push to GitHub.

## How to Build the `.apk` on GitHub

1. Create a new repository on **GitHub** (e.g., `aura-music-player-apk`).
2. Extract this ZIP and upload all files/folders (`www/`, `capacitor.config.json`, `package.json`, `.github/`, etc.) to the repository root.
3. Push to the `main` branch (or go to the **Actions** tab and click **Build Android APK** -> **Run workflow**).
4. Once the workflow finishes with a green checkmark, open the completed workflow run and download **`aura-music-player-apk`** (`app-debug.apk`) under **Artifacts**.
5. Transfer `app-debug.apk` to your Android phone and install it.

## Included Features
- **Device Music Folder & File Scanner:** Load local `MP3`, `WAV`, `OGG`, `FLAC`, `M4A`, and `AAC` audio files.
- **5-Band DSP Equalizer + Bass/Treble:** Live Web Audio API filtering with presets (`Flat`, `Bass Boost`, `Pop`, `Rock`, `Spatial Club`).
- **Spectrum Visualizer & Smooth Scrubber:** Pointer-driven scrubbing and live frequency bars.
- **Wake Lock & Media Session:** Screen wake lock toggle and lockscreen metadata/controls.
