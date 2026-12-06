# YT PULSE

**PULSE** = Precision Unified Loudness & Sound Engine.

An Android project and custom ReVanced patch layer for YouTube playback.

## Modules

- `app`: Android project shell.
- `pulse-engine`: standalone normalized-float PCM DSP core.
- `YT-PULSE-PATCHES`: custom ReVanced / Reseam patches layered on Anddea RVX.

## Current status

- [x] Android project structure and cloud build
- [x] Float PCM gain and output ceiling
- [x] 10-band peaking equalizer core
- [x] Low-shelf bass processing
- [x] Linked-channel compressor
- [x] Unit tests for DSP behavior
- [ ] Connect the software PCM processor directly to YouTube's audio sink
- [ ] Verify playback behavior and audio-effect compatibility on real devices
- [ ] Expand the YT PULSE Control Center with playback, Mix and Guest Mode controls

The DSP core is implemented and tested independently. The patched YouTube app is being connected through its active AudioTrack session; the first integration uses Android's session-bound Equalizer, BassBoost and LoudnessEnhancer effects. The standalone PCM processor is not yet called by YouTube's player, so it must not be treated as active in the patched app.

## Build

GitHub Actions runs the DSP unit tests and builds the Android project. The patched YouTube APK is built in the separate `YT-PULSE-PATCHES` repository.

Minimum Android version for the standalone shell: Android 8.0 (API 26).
