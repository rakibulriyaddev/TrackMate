---
name: run-adb
description: Forward the Android USB device's localhost:8080 to the host machine's port 80 so the native client can reach the local nginx reverse proxy in front of the ASP.NET backend. Use whenever the user mentions the device/emulator can't reach the backend, connection refused, USB device reconnected, phone rebooted, or asks to "run adb" / "set up adb reverse" for TrackMate.
---

Run this exact command:

```
adb reverse tcp:8080 tcp:80
```

Why: on a physical Android device over USB, `localhost` inside the device resolves to the device itself, not the host — and port 80 is privileged on-device, so `adb reverse` can't bind it directly there either. The debug build's `API_BASE_URL` (`Client/android-native/app/build.gradle.kts`) is `http://localhost:8080`, so the device's port 8080 is forwarded to the host's port 80 instead, where local nginx reverse-proxies to Kestrel on `:5001` (mirrors the Oracle VM shape — see the `env-setup-local` skill). Without this forward the app can't reach nginx at all. Must be re-run after every USB reconnect or device reboot — the forward doesn't persist.

Report success (adb prints the port back, e.g. `8080`) or failure (e.g. `error: no devices/emulators found` — device not connected/authorized, or `adb: command not found` — adb not on PATH).

Not applicable to emulators — those use `10.0.2.2` instead of `localhost` (no port needed, nginx is on the default HTTP port 80) and don't need this forward.

If nginx isn't running locally yet, run the `env-setup-local` skill first — this forward alone doesn't help if there's nothing listening on the host's `:80`.
