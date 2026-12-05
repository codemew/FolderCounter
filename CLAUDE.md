# Fold Counter: notes for Claude

Android app (Kotlin, Jetpack Compose, plain SQLite) that counts folds and unfolds on Samsung foldables.
The README describes the architecture.

## Commands

```bash
./gradlew testDebugUnitTest lintDebug assembleRelease
# APK: app/build/outputs/apk/release/app-release.apk
```

The SDK path goes in `local.properties` (`sdk.dir=...`). That file is gitignored.

## Release workflow (required)

Every time a new feature is added:

1. Bump `versionCode` (+1) and `versionName` (semver) in `app/build.gradle.kts`.
2. Run `./gradlew testDebugUnitTest lintDebug assembleRelease`. All three must pass.
3. Commit on the working branch, then **merge into `main`** and push `main`.
4. **Create a GitHub release on `main`**:
   - tag `vX.Y.Z` (matching `versionName`), target `main`
   - release notes listing what changed
   - the release APK attached as `FoldCounter-X.Y.Z.apk`

## Signing

Release builds are currently signed with the build machine's debug key. Each cloud session has a different
debug key, so an APK from a later session won't install as an update over an earlier one until a stable
release keystore is configured.
