# Changelog

Each `## X.Y.Z` section becomes the notes of the matching GitHub release. The release workflow
publishes a release whenever `versionName` in `app/build.gradle.kts` changes on `main`.

## 1.3.0

A calendar of your folds, where you can correct or delete any day.

- **Calendar**: each day of the month shows its count, brighter for busier days, with a ring around the busiest day.
  Use the arrows to look at earlier months.
- **Set a day's numbers**: tap a day, then Edit, to replace what was recorded with your own numbers, for example
  10 folds and 10 unfolds instead of 750. Totals, averages, charts, the widget and the notification follow. If you
  set today's numbers, new folds are added to them. You can also fill in days from before you had the app.
- **Delete a day** moved into the calendar: tap the day, then Delete.
- Time folded and unfolded on a day you edit stays as it was recorded. The day's folds leave Recent activity,
  because your numbers replace them.

## 1.2.0

Fixes days with far too many folds, and lets you delete a single day.

- **False folds are no longer counted**: one wrong reading from the hinge sensor, however short, used to count as a
  fold plus an unfold, so a flickering sensor could add hundreds in a day. Now the phone has to stay folded or
  unfolded for a full second to count. Opening or closing it for less than a second is no longer counted either.
  Impossible angles are ignored, and a wrong first reading after a restart no longer adds a fold.
- **Delete a day** (in the Tracking card): pick any day with records and delete just that day. Totals, averages,
  charts, the widget and the notification update right away, and the deleted day doesn't lower your daily average or
  count as time folded or unfolded. Before deleting, the app tells you if many of that day's changes were undone
  within a second, which points to false readings.
- Resetting all data now updates the notification immediately.

Counts saved by earlier versions are not changed. To remove a day that is far too high, use Delete a day.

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
