# MN Music play (Android Music Player + 200% Volume Booster & DSP EQ)

[![Download MN Music play APK](https://img.shields.io/badge/Download-MN--Music--play.apk-brightgreen?style=for-the-badge&logo=android)](https://github.com/numanmohsin3-source/pulse-music-player/releases/download/v1.4.0/MN-Music-play.apk)

An offline Android music player built with **Kotlin**, **Jetpack Compose**, **Media3 ExoPlayer**, **200% Overdrive Volume Booster (`LoudnessEnhancer` + `DynamicsProcessing` Limiter)**, and a **10-band Studio DSP Equalizer**.

## Features
- **🔊 200% Turbo Volume Booster:** Boost speaker and headphone output well above 100% system max volume with hardware `LoudnessEnhancer` + zero-clip peak limiter (`100%` up to `200% MAX`).
- **Full Storage Folder Browser:** Scans device storage via `MediaStore` and groups all audio files by folder (`Download`, `WhatsApp Audio`, `Music`, `Recordings`, etc.) with track count, duration, Play All, and Shuffle.
- **TikTok Punch Mastering Engine (`AudioDspEngine`):**
  - Default **TikTok Punch** sound profile (sub-bass punch, mid clarity, crisp vocal presence, multi-band compression, and zero-clip peak limiter).
  - **10-Band Equalizer** (`31Hz` to `16kHz`, `-12dB` to `+12dB`) + presets (`TikTok Punch`, `Bass Extreme`, `Studio Vocal`, `Club / EDM`, `Warm Chill`, `Flat`, `Custom`).
- **Background Playback & Lock Screen Controls:** Powered by Media3 `MediaSessionService`.
