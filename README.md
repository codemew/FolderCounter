# Fold Counter

A lightweight Android app that counts how many times you fold and unfold your Samsung Galaxy foldable.
It is built for the **Galaxy Z Fold 8** and works on other Samsung foldables (Galaxy Fold, Z Fold 2–7, Z Flip series).

- **Liquid glass UI**: the app window is translucent. One UI blurs your home screen behind it, and glass cards
  with specular rims and edge light sit on top.
- **Color themes**: Aurora, Ocean, Sunset, Forest, Blossom, Graphite, or Wallpaper (Material You colors from your wallpaper).
  Transparency and frost (blur strength) are adjustable.
- **Home screen widget**: shows total folds and unfolds, today's numbers and the current state. It has three layouts
  that switch as you resize it. It can match the app's theme or use its own, with transparency from solid to fully clear.
- **Detailed stats in the app**:
  - live hinge angle and posture (Folded / Flex mode / Unfolded), and how long the current state has lasted
  - total folds and unfolds, today's counts and the change from yesterday
  - time spent unfolded vs folded today, plus all-time totals
  - unfolds per hour today, and folds and unfolds for each of the last 7 days
  - average unfolds per day, busiest day, longest and average unfolded session, most active hour
  - progress toward the next fold milestone, with an estimate of when you'll reach it
  - a recent-activity timeline ("Folded · after 18m unfolded")
- **Calendar**: every day's count at a glance, with the busiest day of the month marked. Tap a day to see its folds and
  unfolds, set them to your own numbers, or delete the day.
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

A change also has to **last one second** before it counts. Hinge sensors can briefly report a wrong position
(magnets in cases, mounts or chargers are a likely cause), and each such blip would otherwise count as a fold plus an unfold.
A counted change is saved with the time it began. Opening or closing the phone for less than a second isn't counted.

Each transition saves one row in a local SQLite database and pushes the new numbers to the widget.
The last known state is remembered. If the phone was folded before a reboot and is open afterwards,
that unfold is still counted.

If a device has no hinge sensor, the app falls back to watching the shape of the main display.
Book-style foldables switch between a tall cover screen and a nearly square inner screen.

### If a day shows far too many folds

Tap the day in the **Calendar**. If many of its changes were undone within a second, the dialog says so:
those were false readings, which versions before 1.2.0 counted. Choose **Edit** to enter the right numbers, or
**Delete** to remove the day.
If it still happens on 1.2.0 or later, try without a magnetic case, mount or charger: a false reading that lasts
longer than a second looks the same as a real fold to the app.

## Getting reliable counts on One UI

1. Open the app once. Tracking starts, and it restarts automatically after a reboot or an app update.
2. Allow the notification when asked. It's a silent, minimum-priority notification showing today's count.
3. In the app's **Tracking** card, tap **Battery: set to Unrestricted**, then choose
   *App info → Battery → Unrestricted*. Otherwise One UI may put the app to sleep and miss folds.

### Turning the notification off

Android requires a visible notification for a foreground service, the kind of background work it keeps alive.
If you switch **Notification** off in the Tracking card, the app posts no notification at all and counts with a
plain background service instead. Android stops such services about a minute after you leave an app, unless the
app's battery use is **Unrestricted**. So with the notification off, step 3 above is required. The app shows the
battery row until it's set.

## Building

Requirements: JDK 17+ and the Android SDK (compileSdk 37.2). Android Studio sets both up automatically.

```bash
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk (about 2 MB)
adb install app/build/outputs/apk/release/app-release.apk
./gradlew testDebugUnitTest        # unit tests for counting and statistics
```

Local builds are signed with your machine's debug key, which is fine for testing. Official releases are
built and signed by GitHub Actions (see below).

- Min SDK 31 (Android 12, the newest version every Samsung foldable received). Target SDK 36.
- Kotlin, Jetpack Compose with Material 3, and plain SQLite. No Room, Glance or WindowManager, to keep the app small.

## Releases

Releases are automatic. `.github/workflows/release.yml` ("Build & Release") runs the unit tests, lint and
release build on every push to any branch. On `main`, when `versionName` in `app/build.gradle.kts` has no release
yet, it also:

1. signs the APK with the permanent release key, and refuses to publish anything signed with a debug key
2. creates the release `vX.Y.Z` on `main` with `FoldCounter-X.Y.Z.apk` attached, using the matching `## X.Y.Z` section of
   [`CHANGELOG.md`](CHANGELOG.md) as the release notes

To ship a new version, bump `versionCode` and `versionName`, add a changelog section, and merge into `main`.
Pushes that keep the same version publish nothing.

### Release signing (one-time setup)

Every release has to be signed with the **same** key, or Android refuses to install it as an update.
The key is stored as four repository secrets: `RELEASE_KEYSTORE_BASE64`, `RELEASE_KEYSTORE_PASSWORD`,
`RELEASE_KEY_ALIAS` and `RELEASE_KEY_PASSWORD`.

The easiest way is to run this from a clone of the repo. It needs a JDK, plus the [GitHub CLI](https://cli.github.com) logged in with `gh auth login`:

```bash
scripts/setup-release-signing.sh
```

It creates `foldcounter-release.jks` with a random password, uploads the four secrets and checks they arrived.
Without the GitHub CLI, run `scripts/setup-release-signing.sh --no-upload` and paste the values it shows into
*GitHub → Settings → Secrets and variables → Actions → New repository secret*
(the *Secrets* tab, not *Variables*). Spaces or line breaks picked up while pasting are ignored.

Then start the first release from *Actions → Build & Release → Run workflow*.

> **Back up the keystore and its password** (a password manager works well), then delete them from your disk.
> If the key is lost, installed copies can't be updated: users would have to uninstall and lose their fold history.

## Project layout

```
app/src/main/java/com/codemew/foldercounter/
├── appearance/  ColorTheme (theme colors as resources), GlassLevels (transparency and blur math)
├── data/        FoldRepository (SQLite), Stats (pure statistics functions), Prefs
├── tracking/    FoldTrackingService, FoldStateMachine (which changes count), FoldDetector (hinge sensor / display),
│                LiveState (live feed to the UI), BootReceiver, TrackingNotification
├── widget/      FoldWidgetProvider, WidgetUpdater (responsive RemoteViews)
└── ui/          MainActivity, DashboardScreen, CalendarCard, DayDialog, AppearanceCard, DashboardViewModel,
                 components/ (liquid glass, controls and theme picker, charts, hinge visual)
.github/workflows/release.yml   automatic signed releases from main
scripts/setup-release-signing.sh   one-time creation of the release key and its GitHub secrets
```

Compose previews for the cover screen, the inner screen and a second theme are in `ui/Previews.kt`.
Theme colors live in `res/values/colors.xml`; to add a theme, add four colors there and an entry to `ColorTheme`.
