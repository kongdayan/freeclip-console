# FreeClip Console

[![Release](https://github.com/kongdayan/freeclip-console/actions/workflows/release.yml/badge.svg)](https://github.com/kongdayan/freeclip-console/actions/workflows/release.yml)
[![CI](https://github.com/kongdayan/freeclip-console/actions/workflows/ci.yml/badge.svg)](https://github.com/kongdayan/freeclip-console/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

**[⬇ Download the latest APK](https://github.com/kongdayan/freeclip-console/releases/latest)**

An independent Android console for **HUAWEI FreeClip 2** open-ear earbuds, plus the
reverse-engineered protocol notes it was built from.

It talks to the earbuds over two private Bluetooth SPP channels at the same time:

* **5A** — the Huawei control channel: gestures, wear detection, EQ, dual-device
  management, battery, identity.
* **A5** — the Doubao voice channel: capability negotiation, continuous AAC uplink,
  VUI start/stop control.

No vendor app required, no root, no third-party libraries. Pure Android SDK, ~85 KB APK.

> **Disclaimer.** Unofficial and not affiliated with Huawei, HONOR or ByteDance. It was
> written for interoperability with hardware the author owns, by observing traffic and
> reading publicly available configuration. Trademarks belong to their respective owners.
> Flashing or writing device settings is at your own risk.

---

## What it does

**Overview** — device name / model / firmware, three battery rings (left, right, case),
charging and wear state, one-tap connect.

**Gestures** — double click, double click in call, triple click, long press, long-press
mode (push-to-talk vs continuous), slide action, wear detection, drop detection, one-shot
wake, head gestures, AI agent selection (system / Doubao / other).

**Acoustics** — EQ presets and a 10-band custom curve pushed to the earbuds, spatial audio,
adaptive audio, wind noise reduction.

**Dual device** — paired device list with per-device priority, audio preemption flag,
channel lock, connect / disconnect / forget.

**Tools** — find-my-earbuds (near-field ringing), live A5 monitor with dBFS meter,
manual `stopVUI` / `TTS_START` / `TTS_END`, protocol log.

**Background + widget** — an optional foreground service keeps both links alive; the
home-screen widget shows illustrated battery gauges (liquid-fill earbuds and case) at three
responsive sizes, and the ongoing notification mirrors live streaming level.

**Keep-alive helper** — the Tools tab checks whether the app is exempt from battery
optimisation and offers two shortcuts: the system "don't optimise" dialog, and the OEM
startup manager (Honor / Huawei auto-launch list). No root required.

| Light | Dark |
|---|---|
| ![light](art/screenshot_light.png) | ![dark](art/screenshot_dark.png) |

| Widget on device | 2×2 | 4×2 | 4×3 |
|---|---|---|---|
| ![widget](art/widget_on_device_real.png) | ![2x2](art/widget_size_2x2.png) | ![4x2](art/widget_size_4x2.png) | ![4x3](art/widget_size_4x3.png) |

## Build

No Gradle. You need an Android SDK with `build-tools` 35 and `platforms/android-35`, plus
JDK 17+.

```bash
export ANDROID_HOME=$HOME/android-sdk      # or wherever your SDK lives
./build.sh                                  # -> build/freeclip-console.apk
```

The first run generates a local debug keystore (`debug.p12`, git-ignored). Pipeline:
`aapt2 compile/link` (also generates the `R` class) → `javac` → `d8` → `zipalign` →
`apksigner`.

## Install

```bash
adb install -r build/freeclip-console.apk
adb shell pm grant app.freeclip.console android.permission.BLUETOOTH_CONNECT
adb shell pm grant app.freeclip.console android.permission.POST_NOTIFICATIONS
```

Pair the earbuds with the phone first. The app finds any bonded device whose name contains
`FreeClip` and opens both channels to it.

- `minSdk` 31, `targetSdk` 35.
- Background monitoring uses a `connectedDevice` foreground service. On aggressive OEM
  power managers (Honor, Huawei, Xiaomi…) the app gets frozen a few seconds after it leaves
  the foreground unless it is exempt from battery optimisation — the **Tools → 后台保活**
  card does this without root. From a shell you can also do it directly:

  ```bash
  cmd deviceidle whitelist +app.freeclip.console
  cmd appops set app.freeclip.console RUN_ANY_IN_BACKGROUND allow
  am set-standby-bucket app.freeclip.console active
  ```

  Symptom when it is missing, in `logcat`: `SWAP_SCENE: ... FREEZE app: app.freeclip.console`.
- The widget is resizable: 2×2 (battery only), 4×2 (standard), 4×3+ (large, with wear state).

## CI / releases

| Workflow | Trigger | Output |
|---|---|---|
| `.github/workflows/ci.yml` | push to `main`, PR, manual | builds the APK, uploads it as a run artifact |
| `.github/workflows/release.yml` | tag `v*`, manual | stamps the tag into `versionName`, uploads the APK + `.sha256`, publishes a GitHub release |

Release signing uses the `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`,
`RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD` repository secrets. Without them the build
still succeeds but falls back to a throwaway debug key, which cannot upgrade an existing
install — fine for a smoke test, not for publishing.

Cutting a release:

```bash
git tag v1.0.0 && git push origin v1.0.0
```

The `versionName` comes from the tag and `versionCode` from `git rev-list --count HEAD`,
so neither has to be bumped by hand.

## Protocol documentation

| Doc | Contents |
|---|---|
| [docs/protocol-5a.md](docs/protocol-5a.md) | Huawei 5A: framing, CRC, service IDs, gestures, feature switches, EQ, multi-device |
| [docs/protocol-a5.md](docs/protocol-a5.md) | Doubao A5: framing, TLVs, command whitelist, capability negotiation, VUI control |
| [docs/audio-uplink.md](docs/audio-uplink.md) | AAC-LC/ADTS uplink parameters and decoding recipe |
| [docs/architecture.md](docs/architecture.md) | Code structure, threading, ownership model, widget constraints |
| [docs/gaps.md](docs/gaps.md) | What is *not* verified yet — good starting points for contributions |

Short version of the interesting parts:

* `5A` frames: `5A | len | 00 | sid | cid | TLV | CRC16-XMODEM`, and the earbuds answer
  without any authentication on a bonded device.
* `A5` frames: `A5 | len | flag | nid | sid | cid | TLV | CRC16-ARC`, UUID ends with
  `ByteDance` spelled backwards.
* Audio uplink is plain ADTS AAC-LC 16 kHz mono, two 256-byte frames per SPP packet.
* FreeClip 2 lacks `FEATURE_TTS_PLAYER`, so answers must be played over A2DP rather than
  pushed down the SPP channel.

## Layout of the repository

```
AndroidManifest.xml
build.sh                     aapt2 + javac + d8 + apksigner
src/app/freeclip/console/    2.5k lines of Java, no dependencies
res/                         adaptive icon, widget layouts/drawables, theme
docs/                        protocol specs and notes
art/                         icon source + screenshots
```

## 中文说明

> 已配置 GitHub Actions：推送 `v*` tag 自动打包并发布 Release（自动写入 versionName/versionCode，
> 附带 sha256），推 `main` 走 CI 只出 artifact。签名密钥放在仓库 Secrets 里，缺失时回退到临时 debug 签名。


这是一个独立实现的 FreeClip 2 控制台，同时复用两条私有蓝牙 SPP 通道：华为 `5A`（手势、
佩戴、EQ、双设备、电量）与豆包 `A5`（能力协商、AAC 音频上行、VUI 起停控制）。不依赖任何
官方 App，无需 root，纯 Android SDK 实现，APK 约 85 KB。

支持：五页控制台、10 段自定义 EQ、桌面组件（2×2 / 4×2 / 4×3 自适应，耳塞液面式电量）、
可选前台服务常驻监控（通知栏实时电平）、深色模式。

构建：`export ANDROID_HOME=... && ./build.sh`。协议细节见 `docs/`，尚未验证的部分列在
`docs/gaps.md`。本项目与华为、荣耀、字节跳动无关，仅供互操作研究与自用设备。

## License

[MIT](LICENSE)
