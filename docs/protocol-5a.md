# Huawei 5A control protocol (FreeClip 2 / ZAAS family)

Everything in this document was derived from observing the companion app's traffic on
paired hardware and cross-checking against the device's own configuration assets.
No vendor binaries are redistributed here.

## 1. Transport

Classic Bluetooth RFCOMM SPP, service UUID `00001101-0000-1000-8000-00805f9b34fb`.
No authentication handshake is required to open the channel on a bonded device.

```
0x5A | Length (uint16 BE) | 0x00 | SID | CID | TLV payload... | CRC16/XMODEM (uint16 BE)
```

- Total frame length = `Length + 5`.
- CRC16/XMODEM: `poly=0x1021`, `init=0x0000`, big-endian, covers bytes `0 .. total-3`.
- Generic status TLV `0x7F` (uint32 BE): `100000` = OK, `100003` = not supported / rejected.

## 2. Service IDs

| SID | Area |
|---|---|
| `1` | Device management (time, version, battery, gestures, factory reset) |
| `7` | Health |
| `9` | OTA |
| `10` | Log / management |
| `12` | Language (prompt voice packs) |
| `43` (`0x2B`) | Smart-audio core business |

## 3. TLVs used across the protocol

| Tag | Meaning |
|---|---|
| `1` | Left earbud slot |
| `2` | Right earbud slot |
| `3` | Value list / count |
| `4` | MAC address (6 bytes) |
| `5` | In-box flags (left, right) |
| `0x7F` | Result code |

## 4. Gestures

| Gesture | Query | Set | Supported values |
|---|---|---|---|
| Double click | `1/32` | `1/31` — left `01 01 <v>`, right `02 01 <v>` | `0` voice assistant, `1` play/pause, `2` next, `7` previous, `255` none |
| Double click in call | `1/32` `04 00` | `1/31` `04 01 <v>` | `0` answer/hang up, `255` none |
| Triple click | `1/38` | `1/37` | `2` next, `7` previous, `5` shuffle-play, `255` none |
| Long press (AI key) | `43/23` | `43/22` | `0` wake assistant, `255` none |
| Long-press mode | `43/23` (tags 9/10) | `43/22` with tags `09`,`0A` | `1` push-to-talk, `0` continuous conversation |
| Slide | `43/31` | `43/30` | `0` volume, `1` previous/next, `255` none |

There is no command that forwards raw touch events to the phone. The only gesture that
reaches a third-party app is the long press configured to "wake assistant" combined with
`AI_AGENT_SWITCH=1` (Doubao), which the earbuds report over the A5 channel as
`sid=2 / cid=4` with `mode=KEY(3), state=START(2)`.

## 5. Feature switches — `43/180 (0xB4)`

Payload shape: `01 01 <key> 02 01 <state>` to write, `01 01 <key> 02 00` to read.

| Key | Feature |
|---|---|
| `2` | Adaptive audio / volume |
| `3` | One-shot wake ("single sentence, no wake word") |
| `7` | Drop detection |
| `11` | Head gesture (nod/shake) — `0` off, `1` answer/decline, `2` interaction control |
| `23` | AI agent switch — `0` system, `1` Doubao, `2` other |
| `24` | Spatial audio |
| `27` | Free conversation |
| `28` | AI sound effects |
| `29` | Wind noise reduction |
| `48` | Game mode bundle (phone MAC, channel lock, low latency, per-game EQ) |

Capability bits are read from `43/179 (0xB3)`, e.g. `0B 01 00` = head gesture supported,
`25 01 00` = Doubao supported, `31 01 00` = Doubao translate supported.

## 6. Wear, battery, identity

| Item | Command | Notes |
|---|---|---|
| Battery | `1/8`, notify `1/39` | `TLV2` = left/right/case percentage, `TLV3` = charging flags, `TLV5` = in-box flags |
| Wear state | `43/37` | responds `01 01 01 02 01 01 03 01 00 04 01 00` (left, right, ?) |
| Wear detection switch | `43/16` set, `43/17` query | auto-pause when removed |
| Device info | `1/7` | firmware, product name, model, MAC, serials, pack name |
| Device time | `1/5` set, `1/6` get | |
| Factory reset | `1/13` | destructive |

## 7. EQ

- Query `43/74 (0x4A)` with `02 00`. Response tags: `1` custom supported, `2` current mode id,
  `3` preset list, `4` active index, `5` band count (10), `6` gains, `7` custom name (UTF-8).
- Switch preset `43/73 (0x49)`: `01 01 <modeId>`.
- Write custom curve `43/73`:
  `01 01 <id> 02 01 <bandCount> 05 01 <flag> 03 <len> <gains...> 04 <len> <name UTF-8>`.

## 8. Multi-device

| Item | Command |
|---|---|
| Toggle dual connection | `43/46` set, `43/47` query |
| Paired device list | `43/49` query, `43/54` notify |
| Set primary device | `43/50` — `01 06 <6B MAC>` |
| Per-device op (connect / disconnect / forget) | `43/51` — `<op> 06 <6B MAC>` |
| Own BT address | `43/53` |

Device list entries carry `TLV4` MAC, `TLV5` connection/business flags, `TLV7` priority,
`TLV8` reconnect allowed, `TLV9` name, `TLV10` `allowAudioAutoSwitch` (audio preemption),
`TLV13/15` `lockChannel`.

## 9. Not yet verified

See [gaps.md](gaps.md): OTA (`SID 9`), logging (`SID 10`), language packs (`SID 12`),
game-mode bundle (`43/108`), high-volume / call-enhance / hi-res audio commands, and the
full `43/180` key space beyond the eight keys listed above.
