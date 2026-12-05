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
2. Add a `## X.Y.Z` section to `CHANGELOG.md` saying what changed. It becomes the release notes.
3. Run `./gradlew testDebugUnitTest lintDebug assembleRelease`. All three must pass.
4. Commit on the working branch, then **merge into `main`** and push `main`.
5. The **Build & Release** workflow (`.github/workflows/release.yml`) then builds, signs and publishes release `vX.Y.Z`
   on `main` with `FoldCounter-X.Y.Z.apk` attached. Check the run (`gh api repos/codemew/FolderCounter/actions/runs`)
   and report whether the release was published.

Claude cloud sessions can't create releases or push tags directly (the API returns 403), so always
release through the workflow.

## Signing

Releases are signed in CI with the permanent key from the `RELEASE_*` repository secrets. The workflow refuses
debug-signed APKs. Local builds without those variables use the debug key. Never commit keystores or passwords.
