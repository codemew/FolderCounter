# Changelog

Each `## X.Y.Z` section becomes the notes of the matching GitHub release. The release workflow
publishes a release whenever `versionName` in `app/build.gradle.kts` changes on `main`.

## 1.1.0

Color themes, adjustable glass and an option to turn off the notification.

- **Liquid glass look**: cards, buttons and the status pill now have a bright specular rim, light along the top and
  bottom edges like thick glass, and a soft highlight in the corner. Sliders have a capsule knob that turns into
  clear glass while you drag it.
- **Color themes**: Aurora, Ocean, Sunset, Forest, Blossom, Graphite and Wallpaper (follows your wallpaper's colors,
  the One UI "Color palette"). Switching cross-fades the whole app.
- **Transparency and frost for the app**: choose how much of the home screen shows through the glass, and how
  strongly it is blurred.
- **Widget theme and transparency**: the widget can match the app or use its own theme, with transparency from solid
  to fully clear. Its glass now has theme-colored glows, a top sheen and a highlight on the top edge. A live
  preview in the app shows the result.
- **Notification on/off** (in the Tracking card): when off, the app shows no notification at all and counts with a
  plain background service. Android only keeps that running while the app is closed if its battery use is set to
  Unrestricted, so the app reminds you when it isn't.

## 1.0.0

First release of Fold Counter, a lightweight fold/unfold counter for Samsung Galaxy foldables
(built for the Z Fold 8; also works on earlier Z Fold and Z Flip models).

- Counts every fold and unfold using the phone's hinge angle sensor. It runs as a small, silent background
  service and restarts after a reboot or app update.
- Translucent "glass" design: your home screen shows through, blurred, behind frosted cards.
- Home screen widget with total folds and unfolds, today's numbers and the current state. It has three layouts
  that switch as you resize it, and a background opacity setting from 0% to 100%.
- Stats in the app: live hinge angle, today vs yesterday, time spent unfolded vs folded, unfolds by hour,
  the last 7 days, averages, busiest day, longest session, milestones and recent activity.
- One column on the cover screen, two on the inner screen. Folding or unfolding doesn't restart the app.
- About 2 MB, with no internet permission. All data stays on your phone.
