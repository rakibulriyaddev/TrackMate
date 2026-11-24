---
name: deploy-api-local
description: Build and run the TrackMate ASP.NET Core API locally (restore, build, launch on http://localhost:5001 behind local nginx :80) and verify it's serving. Use when the user asks to run/start/deploy the API locally, or verify local backend is up after a code change.
---

Follow in order. Each step depends on the last succeeding — don't skip ahead on error.

## 1. Env check
Confirm local nginx (`:80` → Kestrel `:5001`) and local MongoDB (`:27017`) are set up. If unsure or this is a fresh machine, run the `env-setup-local` skill first — `run-api.bat` alone starts fine but every DB-touching request fails without Mongo.

## 2. Restore
```bash
dotnet restore Api\TrackMate.slnx
```
Don't proceed on failure.

## 3. Build gate
```bash
dotnet build Api\TrackMate.slnx --no-restore
```
Don't proceed on failure — a broken build shouldn't reach the run step.

## 4. Run
```bash
dotnet run --project Api\TrackMate.Api\TrackMate.Api.csproj --no-build --launch-profile http
```
This blocks the terminal (Kestrel stays up on `:5001`). Run in background if you need the shell back to verify. Equivalent to `run-api.bat`.

## 5. Verify
```bash
curl -s http://localhost/api/app/version
```
(through nginx on `:80`, not `:5001` directly — matches how the native client hits it). Confirm a version comes back, not connection-refused. Connection-refused on `:80` → nginx not running, check `env-setup-local`. Connection-refused on `:5001` → Kestrel didn't start, check build/run output.

## 6. Report
Tell the user: build succeeded, API running on `:5001` behind nginx `:80`, version endpoint responded (state the version). If the user has an Android device attached and needs it to reach this instance, remind them `adb reverse tcp:8080 tcp:80` is needed after reconnect — that's the `run-adb` skill, not this one.
