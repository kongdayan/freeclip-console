# Doubao A5 voice protocol

Private RFCOMM SPP channel used for the voice path: continuous audio uplink, VUI control,
device state and diagnostics. Derived from traffic observation plus the companion app's
own adapter/dispatch logic; no vendor binaries are included in this repository.

## 1. Transport

Classic Bluetooth RFCOMM SPP.

- UUID: `00101020-4c42-0065-636e-614465747942`
  (the tail spells `ByteDance` backwards in ASCII).
- Any app holding `BLUETOOTH_CONNECT` can open the channel on a bonded device; the vendor
  app does not have to be running.

## 2. Frame layout (`EXTERNAL` mode, flag `0x20` on FreeClip 2)

```
0xA5 | Length (uint16 BE) | Flag | NID (uint16) | SID | CID | TLV payload... | CRC16/ARC (uint16 BE)
 0        1..2              3          4..5         6     7        8 .. 8+N-1
```

- `Length` = total size - 5.
- `Flag` bit 5 set (`0x20`) means a 2-byte `NID` follows.
- `NID` is a transaction id; outgoing frames may use `0x0000`.
- CRC16/ARC: `poly=0xA001`, `init=0x0000`, big-endian, over bytes `0 .. 7+N`.

A stream parser can resynchronise by scanning for `0xA5` where `8 <= Length + 5 <= 4096`
and the CRC validates.

## 3. TLV encoding

- **Tag** (1 byte): bit 7 clear → leaf, tag = `byte & 0x7F`; bit 7 set → container whose
  children follow inline, tag = `byte & 0x7F`.
- **Length**: 7-bit big-endian varint. `< 128` is one byte; otherwise each byte carries
  7 bits and bit 7 marks "more bytes follow" (e.g. `512` = `0x84 0x00`).

## 4. Command whitelist for third-party accessories

The vendor adapter only lets the following `sid/cid` pairs through on Huawei hardware;
everything else is dropped locally and answered with a synthetic ACK `02 01 01`.

| SID | CID | Direction | Purpose |
|---|---|---|---|
| `0` | `1`, `2` | both | protocol ACK (`TLV2 = 0x01` means OK) |
| `1` | `2` | both | device information |
| `1` | `3` | both | device state / heartbeat / timestamp |
| `1` | `4` | both | UI configuration (first tag in `{5, 21, 32}`) |
| `1` | `6` | both | Bluetooth / volume control (first tag in `{10, 11}`) |
| `1` | `9` | both | user action / binding state |
| `2` | `1` | both | capability negotiation |
| `2` | `2` | RX | audio uplink |
| `2` | `3` | — | audio downlink — **rejected for FreeClip 2** (no `FEATURE_TTS_PLAYER`) |
| `2` | `4` | RX | voice control uplink |
| `2` | `5` | TX | voice control downlink (first tag in `{1, 3, 5, 6, 11, 45, 54..59}`) |
| `4` | `7` | both | diagnostics / analytics (first tag in `{1..4}`) |
| `32` | `3` | both | vendor extension (first tag `132`) |
| `43` | `4`, `42`, `180` | both | Huawei extension service (ANC, continuous conversation, gestures) |

Note `sid=1/cid=32` (security / account authentication) is **not** on the whitelist.

## 5. Capability negotiation — `sid=2 / cid=1`

Observed response for FreeClip 2:

| Tag | Meaning | Value |
|---|---|---|
| `1` | protocol version | `"v0.0.1"` |
| `2` | capabilities | `[aac, translate, conversation, ancs]` — **no `FEATURE_TTS_PLAYER`** |
| `4` | MTU | `512` |
| `5` | frame interval | `64 ms` |
| `6` | channels | `1` (mono) |
| `7` | bytes per frame | `256` |
| `8` | sample rate | `16000 Hz` |
| `9` | compression ratio | `8` |
| `10` | bit depth | `16` |

## 6. Audio uplink — `sid=2 / cid=2`

One SPP packet carries 527 payload bytes:

| Tag | Length | Meaning |
|---|---|---|
| `1` | 4 | big-endian uint32 sequence number (resets per session) |
| `2` | 1 | codec / data type: `1` = AAC |
| `3` | 512 | two complete ADTS AAC-LC frames, 256 bytes each |
| `16` | 1 | frame flag |
| `10` | var | optional VAD array (not sent by FreeClip 2) |

See [audio-uplink.md](audio-uplink.md) for the ADTS parameters.

## 7. Voice control uplink — `sid=2 / cid=4`

Fields of interest: `DoraWakeMode` (`3` = hardware key), `QueryState` (`2` = start),
`side` (`1` left, `2` right), session id, plus a vendor status blob.

## 8. Voice control downlink — `sid=2 / cid=5`

| Action | TLV | Verified |
|---|---|---|
| Stop capture `stopVUI(3, 200)` | `03 02 03 C8` | yes — earbuds answer `cid=4` within ~54 ms and stop streaming |
| `TTS_START (01 01 02)` / `TTS_END (01 01 01)` | tag `1` | frame accepted, device-side effect not yet characterised (see gaps.md) |

Full stop frame for reference:

```
a5 00 09 20 00 00 02 05 03 02 03 c8 23 ab
```

## 9. Why answers are played over A2DP

FreeClip 2 advertises no `FEATURE_TTS_PLAYER`, and `sid=2/cid=3` is refused by the vendor
adapter. Downlink PCM/Opus over SPP only applies to the G2 family. For FreeClip 2 the
answer path is: phone plays TTS through normal Bluetooth media routing (A2DP), optionally
signalling `TTS_START` / `TTS_END` on the A5 channel to keep the earbuds' state machine in
sync.
