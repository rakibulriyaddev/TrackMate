---
name: update-version
description: Bump TrackMate's version number across both the API and native Android client, then commit. Use whenever the user asks to bump/update/set the app version, cut a new version number, or says things like "update version" / "bump version to X.Y.Z" for TrackMate.
---

Version lives in two places and must stay in sync:
- `Api/TrackMate.Api/TrackMate.Api.csproj` — `<Version>X.Y.Z</Version>`
- `Client/android-native/app/build.gradle.kts` — `defaultConfig { versionName = "X.Y.Z"; versionCode = N }` (semver plus a separate integer build number `N`, must strictly increase on every Play Console upload)

## Steps

1. Read the current version from the csproj `<Version>` tag. Show it to the user and ask what the next version should be.
2. Update both files:
   - csproj: set `<Version>` to the new `X.Y.Z`.
   - build.gradle.kts: set `versionName` to `"X.Y.Z"`. For `versionCode`, increment the existing integer by 1 unless the user specifies one.
3. Re-read both files and confirm the `X.Y.Z` in the csproj `<Version>` matches `versionName` in build.gradle.kts before committing — don't commit on a mismatch.
4. Stage only these two files and commit — no need to ask permission first, just do it:
   ```
   git add Api/TrackMate.Api/TrackMate.Api.csproj Client/android-native/app/build.gradle.kts
   git commit -m "chore: bump version to X.Y.Z"
   ```

Don't touch any other file, and don't run `gradlew build` or `dotnet build` — this skill is just the version edit + commit, not a release build (see the separate `build-release-apk` skill for that).
