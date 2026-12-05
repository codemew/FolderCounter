# Changelog

Each `## X.Y.Z` section becomes the notes of the matching GitHub release. The release workflow
publishes a release whenever `versionName` in `app/build.gradle.kts` changes on `main`.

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
