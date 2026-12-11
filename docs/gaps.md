# Unverified surface

Things this project deliberately does not claim, roughly in order of how much they would
matter for a fully independent implementation.

## A5 (voice channel)

1. **Wake-word frame.** Only hardware-key triggers have been captured. The wake-word path
   (`onDBCmdWakeUp`, nested TLV 57) has never been observed, so "wake the earbuds and use
   your own app" is only proven for the long-press route.
2. **Downlink audio (`sid=2/cid=3`).** Refused for FreeClip 2 because it lacks
   `FEATURE_TTS_PLAYER`; the G2 family reportedly accepts PCM/Opus there. Untested here.
3. **Remaining `sid=2/cid=5` branches.** `ASR`, `KWS_RESULT`, `PLAY`, `OFFLINE_FILE`
   frames are accepted by the adapter but their effect on the earbuds is uncharacterised.
4. **TLV semantics.** Sequence numbers are monotonic per session, but reset behaviour on
   reconnect is not verified; `TLV2` codec values other than AAC were never seen
   (`speech_opus` branch); `TLV16 frame_flag` and `TLV10 vad` are undecoded.
5. **Robustness.** Multi-turn sessions, reconnect mid-session, charging while streaming and
   simultaneous A2DP playback have not been exercised.
6. **Account boundary.** Only already-paired, already-bound earbuds were tested. Fresh
   pairing / other accounts may add authentication (note `sid=1/cid=32` is not whitelisted).
7. **Cold SIDs.** Diagnostics `4/7` (TLV 4 payload structure), vendor extension `32/3`
   (tag `0x84`), and `43/4, 43/42` (ANC control / ANC mode) are undocumented here.

## 5A (control channel)

1. **OTA (`SID 9`).** Package naming, chunking, integrity and resume are untouched.
2. **`SID 10` logging, `SID 7` health, `SID 12` language.** Prompt-voice language is read
   but never written.
3. **Game mode (`43/108`).** The bundled form (phone MAC, channel lock, low-latency flag,
   per-game EQ) is documented in the config assets but not exercised.
4. **Audio feature commands.** High-volume (`43/127`, `-128`, `-121`, `-120`),
   call enhancement (`43/65, 66`), hi-res audio (`43/162, 163`) and volume detection
   (`43/55`) are known to exist but were not verified on hardware.
5. **`43/180` key space.** Only keys `2, 3, 7, 11, 23, 24, 27, 48` were confirmed; `28` and
   `29` are partially verified; the rest of the table is unknown.
6. **Preemption behaviour.** `allowAudioAutoSwitch` / `lockChannel` are read as flags, but
   real two-phone preemption was never measured.
7. **Head gestures.** Capability bit is read; an actual nod/shake trigger was not observed.

## Deliberately out of scope

Factory reset (`1/13`), firmware writes, and anything that could brick the earbuds.
