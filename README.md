# HATrack

Tiny, battery-conscious Android location tracker that posts to Home Assistant's
`mobile_app` webhook. Runs in the background once configured.

## What it does

- Posts `update_location` (lat/lng/accuracy/speed/altitude/course/vertical_accuracy/battery).
- Registers and updates sensors: battery level, battery state, charging, network type, Wi-Fi SSID.
- Adapts cadence: fast while moving, slow while still. Fires an immediate fix on
  activity transitions (OS-batched — no polling).
- Queues failed POSTs and replays on next success.
- Falls back to last-known location if the fresh fix fails.
- Optional iBeacon advertiser for room-level HA presence.
- Optional TLS cert pin for self-signed HA installs.
- One-tap Doze-exemption; auto-restarts after reboot or app update.
- QR share for transferring the config to another phone (scan the QR with any
  camera app → opens `hatrack://configure?…` → tap Save).

## Design

- Classic Views, no Compose. `HttpURLConnection`, no OkHttp. Only compile-time dep for the main app is
  `play-services-location`, `work-runtime-ktx`, `zxing:core` (QR generation).
- Release APK ~400 KB.
- No persistent foreground service while tracking; foreground service only runs
  when the optional iBeacon advertiser is on.
- `WorkManager` periodic worker + `ActivityRecognitionClient` transitions.

## HA setup

1. Settings → Devices & Services → **Mobile App** → create a device → copy its
   webhook URL.
2. Paste into HATrack, pick a device id, set intervals, tick Enabled, Save.
3. Grant Location → **Allow all the time**, accept the battery-optimisation
   dialog when prompted.

## Build

```
./gradlew :app:assembleRelease
./gradlew :app:connectedDebugAndroidTest
```

## Project layout

```
app/src/main/java/com/petert/hatrack/
  MainActivity.kt           settings UI, Doze nag, QR/log buttons, deep-link
  BootReceiver.kt           reschedule on boot / package replace
  Scheduler.kt              WorkManager periodic wrapper
  LocationWorker.kt         fetch fix, register+update sensors, flush outbox
  Motion.kt                 activity-transition registration
  MotionReceiver.kt         STILL/MOVING state machine, triggers immediate fix
  Payload.kt                HA mobile_app JSON builder
  Sensors.kt                battery / network / Wi-Fi snapshot
  Http.kt                   POST with optional pinned cert
  Outbox.kt                 persistent failed-POST queue
  AppLog.kt                 ring-buffer in-app log
  QrConfig.kt               hatrack:// URI + QR bitmap
  QrShareActivity.kt        shows the QR
  BeaconService.kt          optional iBeacon advertiser
  Prefs.kt                  SharedPreferences keys
```
