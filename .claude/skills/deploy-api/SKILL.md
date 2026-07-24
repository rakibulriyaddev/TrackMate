---
name: deploy-api
description: Build a Release publish of the TrackMate ASP.NET Core API locally, scp it to the Oracle Cloud VM, and restart the systemd service. Use when the user asks to deploy/release/ship the API/backend to production, or push a backend change live.
---

Follow in order. Each step depends on the last succeeding — don't skip ahead on error.

## 1. Build gate
```bash
dotnet build Api\TrackMate.slnx
```
Don't proceed to publish if this fails — a broken build shouldn't reach the point of scp'ing to and restarting a live production service.

## 2. Publish locally
```bash
dotnet publish Api/TrackMate.Api/TrackMate.Api.csproj -c Release -o Api/publish
```
Framework-dependent (default) — do NOT add `--self-contained`, the VM has the matching ASP.NET Core runtime already installed. See [docs/WORKFLOWS.md](../../../docs/WORKFLOWS.md).

## 3. scp to VM
```bash
scp -r Api/publish/* oracle:/home/ubuntu/trackmate-api/
```
`oracle` is the user's configured SSH host alias for the Oracle Cloud VM (`130.210.41.6`). Target dir is the systemd unit's `WorkingDirectory` — same path every time.

## 4. Restart service
```bash
ssh oracle "sudo systemctl restart trackmate-api.service"
```

## 5. Verify
```bash
ssh oracle "sudo systemctl status trackmate-api.service --no-pager"
```
Confirm `active (running)` and no immediate crash-loop. If it failed, check logs before reporting success:
```bash
ssh oracle "sudo journalctl -u trackmate-api.service -n 50 --no-pager"
```

## 6. Verify via public endpoint
```bash
curl -s https://trackmate.ttzs.live/api/app/version
```
Confirm the returned `version` matches the csproj `<Version>` just deployed ([AppController.cs](../../../Api/TrackMate.Api/Controllers/AppController.cs) reads it via `AssemblyInformationalVersionAttribute` reflection). Mismatch means the restart picked up stale binaries or nginx is routing somewhere else — investigate before reporting success.

## 7. Report
Tell the user: publish succeeded, files copied, service restarted + status (active/failed), and remind them if this deploy changes the API in a way clients must pick up (breaking change / new required feature), the backend csproj's MAJOR/MINOR `<Version>` needs bumping first so the app's update prompt fires — see [docs/WORKFLOWS.md](../../../docs/WORKFLOWS.md). Version bump itself is the `update-version` skill's job, not this one — don't do it here, just flag it.
