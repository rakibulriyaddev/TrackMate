---
name: update-version
description: Bump TrackMate's version number across both the API and Flutter client, then commit. Use whenever the user asks to bump/update/set the app version, cut a new version number, or says things like "update version" / "bump version to X.Y.Z" for TrackMate.
---

Version lives in two places and must stay in sync:
- `Api/TrackMate.Api/TrackMate.Api.csproj` — `<Version>X.Y.Z</Version>`
- `Client/trackmate/pubspec.yaml` — `version: X.Y.Z+B` (semver plus a separate build number `B`)

## Steps

1. Read the current version from the csproj `<Version>` tag. Show it to the user and ask what the next version should be.
2. Update both files:
   - csproj: set `<Version>` to the new `X.Y.Z`.
   - pubspec.yaml: set the `version:` line to `X.Y.Z+B`. Reuse the same `X.Y.Z` the user gave you. For `B`, increment the existing build number by 1 unless the user specifies one.
3. Re-read both files and confirm the `X.Y.Z` in the csproj `<Version>` matches the `X.Y.Z` in pubspec.yaml's `version:` line before committing — don't commit on a mismatch.
4. Stage only these two files and commit — no need to ask permission first, just do it:
   ```
   git add Api/TrackMate.Api/TrackMate.Api.csproj Client/trackmate/pubspec.yaml
   git commit -m "chore: bump version to X.Y.Z"
   ```

Don't touch any other file, and don't run `flutter build` or `dotnet build` — this skill is just the version edit + commit, not a release build (see the separate `build-release-apk` skill for that).
