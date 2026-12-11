# Audio uplink: AAC-LC over ADTS

The uplink payload is plain ADTS-framed AAC-LC, so any standard decoder works —
`MediaCodec("audio/mp4a-latm")`, FFmpeg, or a native decoder.

## Parameters (verified across several hundred captured frames)

| Field | Value |
|---|---|
| Syncword | `0xFFF` |
| MPEG version | MPEG-4 (`ID = 0`) |
| CRC | absent (`protection_absent = 1`) → 7-byte ADTS header |
| Profile | AAC-LC (`object_type = 2`) |
| Sample rate | 16000 Hz (`sampling_frequency_index = 8`) |
| Channels | 1 (mono) |
| Frame length | fixed 256 bytes (7-byte header + 249 bytes raw AAC) |
| Samples per frame | 1024 → 64 ms |

One SPP packet carries exactly two frames (TLV `3`, 512 bytes) = 128 ms of audio.
Concatenate the `TLV3` payloads in sequence order and hand them to the decoder; there is
no padding between frames.

## Decoding recipe

```java
MediaCodec codec = MediaCodec.createDecoderByType("audio/mp4a-latm");
MediaFormat fmt = MediaFormat.createAudioFormat("audio/mp4a-latm", 16000, 1);
fmt.setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC);
codec.configure(fmt, null, null, 0);
codec.start();
// feed each 256-byte ADTS frame as one input buffer
```

Output is 16 kHz / 16-bit LE mono PCM.

## Level metering

`AacMeter` in this repo decodes with `MediaCodec` and computes RMS on the PCM frame that
comes back, then converts to dBFS (`20*log10(rms / 32768)`). Values below about −70 dBFS
correspond to the earbuds' own mute gate, which zero-fills silent stretches.

## Things that surprised us

- **Mute gate**: silent segments are exact zeros, not noise floor.
- **Touch transients**: the press that starts a capture emits a click in the first frames,
  roughly 20 dB above a normal speaking level. Any AGC keyed on absolute level will
  therefore compress the speech that follows. Prefer normalising against a late-window
  reference instead of the first frame.
- **Sequence numbers** (TLV `1`) stay strictly monotonic inside a session and restart at
  zero on a new session, so they are usable as a loss detector per capture.
