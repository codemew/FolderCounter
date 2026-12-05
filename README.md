# Fold Counter

A lightweight Android app that counts how many times you fold and unfold your Samsung Galaxy foldable.
It is built for the **Galaxy Z Fold 8** and works on other Samsung foldables (Galaxy Fold, Z Fold 2–7, Z Flip series).

- **Glass UI**: the app window is translucent. One UI blurs your home screen behind it, and frosted cards sit on top.
- **Home screen widget**: shows total folds and unfolds, today's numbers and the current state. It has three layouts that switch as you resize it, and an adjustable background opacity from 0% to 100%.
- **Detailed stats in the app**:
  - live hinge angle and posture (Folded / Flex mode / Unfolded), and how long the current state has lasted
  - total folds and unfolds, today's counts and the change from yesterday
  - time spent unfolded vs folded today, plus all-time totals
  - unfolds per hour today, and folds and unfolds for each of the last 7 days
  - average unfolds per day, busiest day, longest and average unfolded session, most active hour
  - progress toward the next fold milestone, with an estimate of when you'll reach it
  - a recent-activity timeline ("Folded · after 18m unfolded")
- **Foldable-aware layout**: one column on the cover screen, two columns on the inner screen.
  Folding and unfolding with the app open does not restart it.
- **Small**: the release APK is about 2 MB. It has no internet permission, and all data stays on the device.

## How counting works

Every Samsung foldable has a **hinge angle sensor** (`Sensor.TYPE_HINGE_ANGLE`: 0° closed, 180° flat).
A small foreground service listens to it. The sensor only reports while the hinge moves, so the service
doesn't poll and uses no wake locks.

Counting uses two thresholds with a gap between them (hysteresis), so a hinge wobbling around one angle is never counted twice:

| Hinge angle | State |
|---|---|
| ≤ 25° | **Folded** (a *fold* is counted on entering this state) |
| 25°–55° | No change: keeps the previous state |
| ≥ 55° | **Unfolded** (an *unfold* is counted on entering this state) |
| 55°–150° | Shown as *Flex mode* in the app (still counts as unfolded) |

Each transition saves one row in a local SQLite database and pushes the new numbers to the widget.
The last known state is remembered. If the phone was folded before a reboot and is open afterwards,
that unfold is still counted.

If a device has no hinge sensor, the app falls back to watching the shape of the main display.
Book-style foldables switch between a tall cover screen and a nearly square inner screen.

## Getting reliable counts on One UI

1. Open the app once. Tracking starts, and it restarts automatically after a reboot or an app update.
2. Allow the notification when asked. It's a silent, minimum-priority notification showing today's count.
3. In the app's **Tracking** card, tap **Battery: set to Unrestricted**, then choose
   *App info → Battery → Unrestricted*. Otherwise One UI may put the app to sleep and miss folds.

## Building

Requirements: JDK 17+ and the Android SDK (compileSdk 37.2). Android Studio sets both up automatically.

```bash
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk (about 2 MB)
adb install app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # unit tests for counting and statistics
```

The release build is signed with the debug key so it installs straight away. Set up your own signing config
in `app/build.gradle.kts` before publishing.

- Min SDK 31 (Android 12, the newest version every Samsung foldable received). Target SDK 36.
- Kotlin, Jetpack Compose with Material 3, and plain SQLite. No Room, Glance or WindowManager, to keep the app small.

## Project layout

```
app/src/main/java/com/codemew/foldercounter/
├── data/        FoldRepository (SQLite), Stats (pure statistics functions), Prefs
├── tracking/    FoldTrackingService, FoldStateMachine (hysteresis), FoldDetector (hinge sensor / display),
│                LiveState (live feed to the UI), BootReceiver, TrackingNotification
├── widget/      FoldWidgetProvider, WidgetUpdater (responsive RemoteViews)
└── ui/          MainActivity, DashboardScreen, DashboardViewModel, components/ (glass cards, charts, hinge visual)
```

Compose previews for the cover screen and the inner screen are in `ui/Previews.kt`.
