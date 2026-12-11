# Architecture

Single-module Android app, no Gradle, no third-party dependencies. Pure SDK views drawn
in code, so the APK is ~55 KB.

```
MainActivity          five tabs (overview / gestures / acoustics / dual device / tools),
                      programmatic Material 3 UI, no XML layouts except widgets
BluetoothController   owns both SPP sockets, parses frames, emits state changes
  Hw5aProtocol        frame builder + parser for the 5A control channel
  DoubaoA5Protocol    frame builder + parser for the A5 voice channel
  AacMeter            ADTS -> MediaCodec -> RMS -> dBFS
FreeClipService       foreground service (connectedDevice), keeps links alive,
                      builds the ongoing notification and pushes widget updates
FreeClipWidget        AppWidgetProvider, responsive RemoteViews
Ctrl                  process-wide singleton holder for the controller
UiKit                 Material 3 tokens (light/dark) + widget-less UI primitives
```

## Threading

- Each channel has a dedicated reader thread (`spp-5a-reader`, `spp-a5-reader`) that blocks
  on `InputStream.read`.
- Writes go through one single-thread executor per channel, because RFCOMM sockets are not
  safe for concurrent writers.
- `BluetoothController` fans callbacks out to a `CopyOnWriteArrayList` of listeners
  (`MainActivity` for UI, `FreeClipService` for notification + widget).
- Slow work (UI, widget updates) is posted to the main looper; widget pushes are throttled
  to ~4 Hz while streaming.

## Ownership model

The foreground service is the long-lived owner of the controller. `Ctrl.get()` returns the
same instance to both the activity and the service, so there is never a second socket.
The activity only attaches/detaches a listener — it never shuts the controller down.

> This was a real bug during development: while the service was still starting, the
> activity created its own controller, so two SPP sessions existed and the empty one
> overwrote the widget snapshot with `-1` values. Hence the singleton.

## State flow

```
earbuds --(5A/A5 frames)--> BluetoothController.state
                                   |
                     +-------------+-------------+
                     |                           |
              MainActivity.renderState()   FreeClipService.onStateChanged()
                     |                           |
              FreeClipWidget.save(prefs)   notification + FreeClipWidget.refresh()
```

The widget runs in the launcher process, so it cannot read `DeviceState` directly: the
state is snapshotted into `SharedPreferences` and rendered through `RemoteViews`.

## Widget rendering constraints

RemoteViews supports neither custom views nor custom drawing, so the battery gauges are
`LevelListDrawable`s whose fill levels are set through
`RemoteViews.setInt(id, "setImageLevel", level)` — `ImageView.setImageLevel` is a
`@RemotableViewMethod`, which is what makes cross-process level updates possible.

## Build

`build.sh` runs `aapt2 compile/link` (which also generates the `R` class), `javac`, `d8`,
`zipalign`, `apksigner`. No Gradle daemon, no AndroidX, no Kotlin.
