---
name: env-setup-local
description: Install and configure nginx on the local Windows machine as a reverse proxy in front of Kestrel, mirroring the Oracle Cloud VM's shape (nginx :80 -> Kestrel :5001) so the native Android client hits the same nginx-fronted URL locally as it does in prod (which stays on trackmate.ttzs.live). Use when the user asks to set up / repair / verify their local dev environment, mentions "env-setup-local", or the local API stops responding on http://localhost after a machine reboot or nginx crash.
---

Goal: local machine's request path matches prod's shape exactly —

```
Prod:  Native client -> https://trackmate.ttzs.live -> nginx (VM, TLS) -> 127.0.0.1:5001 (Kestrel)
Local: Native client -> http://localhost            -> nginx (Windows) -> 127.0.0.1:5001 (Kestrel)
```

Only difference: no TLS locally (plain HTTP on :80, matching the cleartext exception already in `android/app/src/debug/res/xml/network_security_config.xml`). Follow steps in order — each depends on the last.

## 1. Check port 80 is free

```bat
netstat -ano -p tcp | findstr ":80 "
```

If something's already bound to `:80` (IIS / "World Wide Web Publishing Service", Skype, another nginx instance, etc.), resolve that first — either stop it or this whole setup is pointless. Common culprit on Windows: IIS. Stop it if present:

```bat
net stop w3svc
```

Don't kill an unfamiliar process on `:80` blind — check what it is (`tasklist /FI "PID eq <pid>"`) before stopping it; it may be something the user relies on.

## 2. Install nginx (native Windows binary)

Skip this step if `C:\nginx\nginx.exe` already exists — go to step 3 to verify/update config instead of reinstalling.

1. Download the latest **stable** Windows zip from nginx.org (`http://nginx.org/en/download.html` -> "stable version" -> `nginx-<version>-Windows.zip`).
2. Extract to `C:\nginx` so the binary is at `C:\nginx\nginx.exe` (the zip already contains a version-named top folder — extract its contents directly into `C:\nginx`, don't nest it deeper).

## 3. Configure nginx.conf

Edit `C:\nginx\conf\nginx.conf`. Replace the default `server { listen 80; ... location / { root html; ... } }` block (inside the existing `http { ... }` block) with:

```nginx
server {
    listen 80;
    server_name localhost;

    # Voice messages are up to ~1.2 MB; nginx's default limit is 1 MB
    client_max_body_size 2m;

    location / {
        proxy_pass http://127.0.0.1:5001;
        proxy_http_version 1.1;

        # Required for SignalR (WebSocket) hub connections
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "upgrade";
        proxy_read_timeout 100s;

        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_cache off;
    }
}
```

This mirrors the Oracle VM's `/etc/nginx/sites-available/trackmate-api` shape (same `proxy_pass` target port pattern, just `127.0.0.1:5001` instead of the VM's internal routing, and no `ssl`/certbot directives since local has no domain to issue a cert for).

## 4. Start nginx

From `C:\nginx`:

```bat
start nginx
```

Windows Firewall may prompt to allow `nginx.exe` on first run — allow it (Private networks is enough; Public isn't needed for a loopback proxy).

Useful commands (run from `C:\nginx`, or nginx won't find its config/PID file):
```bat
nginx -s reload   :: after editing nginx.conf
nginx -s stop     :: full stop
nginx -t          :: test config syntax before reload
```

## 5. Check local MongoDB is running

`Api/TrackMate.Api/appsettings.Development.json` points the backend at `mongodb://localhost:27017` (database `TrackMate`) — a local MongoDB install, not Atlas (prod uses Atlas, see [docs/WORKFLOWS.md](../../../docs/WORKFLOWS.md#backend-release-process-oracle-cloud-vm)). Check it's reachable before starting the backend:

```bat
netstat -ano -p tcp | findstr ":27017 "
```

If nothing's listening, install MongoDB Community Server for Windows (mongodb.com/try/download/community) and start the `MongoDB` service (installer sets this up by default), or run `mongod` manually. Without this, `run-api.bat` will start but every request touching the database will fail with an unexplained connection error.

## 6. Start the backend

```bat
run-api.bat
```

Kestrel now listens on `:5001` ([launchSettings.json](../../../Api/TrackMate.Api/Properties/launchSettings.json)) — nginx proxies `:80` to it. Kestrel itself isn't meant to be hit directly anymore in this setup; nginx is the entry point, same as prod.

## 7. Verify end-to-end

```bat
curl http://localhost/api/app/version
```

Expect a version JSON response proxied through nginx to Kestrel, shaped like `{"version":"X.Y.Z"}` where `X.Y.Z` matches the current `<Version>` in `Api/TrackMate.Api/TrackMate.Api.csproj` — don't treat any specific version number as the expected value, only the shape; the csproj version changes over time. A `502 Bad Gateway` means nginx is up but Kestrel isn't (check step 6); connection refused means nginx itself isn't running (check step 4).

## 8. Point the client at it

- **Physical Android device over USB**: run the `run-adb` skill (`adb reverse tcp:8080 tcp:80`) after every USB reconnect/reboot — the debug build's `API_BASE_URL` is `http://localhost:8080` ([app/build.gradle.kts](../../../Client/android-native/app/build.gradle.kts)), not `:80` directly, since port 80 is privileged on-device.
- **Android emulator**: `http://localhost:8080` doesn't resolve to the host from inside an emulator. Edit the debug `buildConfigField("String", "API_BASE_URL", ...)` in `app/build.gradle.kts` to `http://10.0.2.2` (no port) and rebuild — there's no `--dart-define`-style runtime override in this Gradle setup, it's a source edit.

## 9. Report

Confirm: port 80 was free (or freed), nginx installed/already-present, config written, nginx running, MongoDB reachable on :27017, Kestrel running on :5001, and the `curl` verification in step 7 succeeded. If any step required stopping an existing service (e.g. IIS), call that out explicitly since it changes the user's machine state beyond this repo.
