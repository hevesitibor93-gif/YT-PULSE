# YT PULSE

**PULSE** = Precision Unified Loudness & Sound Engine.

An independent Android project exploring a dedicated audio-processing engine for YouTube playback.

## Modules
- `app`: Android application shell.
- `pulse-engine`: standalone Kotlin PCM DSP module.
- `.github/workflows/build.yml`: cloud debug APK build.

## Current status
- [x] Android project structure
- [x] Separate PULSE Engine module
- [x] Initial PCM gain and output-ceiling stage
- [x] GitHub Actions APK workflow
- [ ] YouTube/ReVanced integration
- [ ] Equalizer and bass processing
- [ ] Dynamics and limiter
- [ ] Real-device audio-path testing

The DSP core is a foundation only; it is not connected to YouTube playback yet. Playback integration will be implemented and tested separately.

## Build
Open the **Actions** tab and run **Build YT PULSE APK**, or push a commit to `main`. Download the `YT-PULSE-debug` artifact from a successful workflow run.

Minimum Android version: Android 8.0 (API 26).
