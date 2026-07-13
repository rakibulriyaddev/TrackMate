---
name: run-adb
description: Forward the Android USB device's localhost:7000 to the host machine so the Flutter client can reach the ASP.NET backend at https://localhost:7000. Use whenever the user mentions the device/emulator can't reach the backend, connection refused on port 7000, USB device reconnected, phone rebooted, or asks to "run adb" / "set up adb reverse" for TrackMate.
---

Run this exact command:

```
adb reverse tcp:7000 tcp:7000
```

Why: on a physical Android device over USB, `localhost` inside the device resolves to the device itself, not the host. `ApiConstants.baseUrl` in the Flutter client is `https://localhost:7000` (Client/trackmate/lib/core/constants/api_constants.dart), served by Kestrel with a local mkcert dev cert, so without this forward the app can't reach the backend. Must be re-run after every USB reconnect or device reboot — the forward doesn't persist.

Report success (adb prints the port back, e.g. `7000`) or failure (e.g. `error: no devices/emulators found` — device not connected/authorized, or `adb: command not found` — adb not on PATH).

Not applicable to emulators — those use `10.0.2.2` instead of `localhost` and don't need this forward.
