import 'dart:async';

import 'package:flutter/material.dart';
import 'package:geolocator/geolocator.dart';
import 'package:location/location.dart' as loc;

/// True when the device's location service is on AND the app holds
/// while-in-use/always permission. This is the *runtime* (post-splash)
/// signal — read by the home screen's non-blocking indicator and by
/// MapTab's hard gate (viewing others' location is mandatory there).
///
/// Kept live two ways: [Geolocator.getServiceStatusStream] fires the moment
/// the OS location toggle changes, and a recheck runs on every app resume
/// since permission grants/revokes aren't observable via a stream.
final locationAvailableNotifier = ValueNotifier<bool>(true);

class LocationStatusMonitor {
  StreamSubscription<ServiceStatus>? _sub;
  bool _promptInFlight = false;

  void start() {
    if (_sub != null) return;
    _sub = Geolocator.getServiceStatusStream().listen((status) {
      recheck();
      if (status == ServiceStatus.disabled) _promptEnableServiceNatively();
    });
    recheck();
  }

  // Status only, no side effect — the initial call from start() must not
  // itself trigger a native prompt (that's what caused splash to show two:
  // one here at cold-start recheck, one from its own explicit gate). Prompts
  // are triggered only by the disabled-status stream event and by explicit
  // callers (splash's gate, RootApp's resume handler).
  Future<void> recheck() async {
    final serviceEnabled = await Geolocator.isLocationServiceEnabled();
    final permission = await Geolocator.checkPermission();
    // Hard requirement: whileInUse does not satisfy the gate. The location
    // foreground service must keep uploading while the app is minimized or
    // swiped closed, which only "Allow all the time" permits.
    final permissionGranted = permission == LocationPermission.always;
    locationAvailableNotifier.value = serviceEnabled && permissionGranted;
  }

  /// Surfaces Android's native "Location Accuracy" system dialog (Google
  /// Play services' resolution prompt — the same one the OS shows apps like
  /// Maps), instead of a custom in-app dialog. Called from the service
  /// status stream's disabled event, so it reappears every time the toggle
  /// is actually switched off during the app's lifetime. Guarded against
  /// overlapping calls so a rapid run of stream events can't stack multiple
  /// system dialogs at once.
  Future<void> _promptEnableServiceNatively() async {
    if (_promptInFlight) return;
    _promptInFlight = true;
    try {
      await loc.Location().requestService();
    } finally {
      _promptInFlight = false;
    }
  }

  void dispose() {
    _sub?.cancel();
    _sub = null;
  }
}

final locationStatusMonitor = LocationStatusMonitor();

/// Shared "try to fix it" action for the home banner and the map gate: turns
/// on whichever of permission/service is the actual blocker, then rechecks.
///
/// Permission first, service second — same reasoning as splash's own gate:
/// the permission grant is independent of the GPS toggle on Android, so
/// requesting it can show the native chooser regardless of whether location
/// services happen to be off; checking service first would skip that.
Future<void> attemptEnableLocation([BuildContext? context]) async {
  var permission = await Geolocator.checkPermission();
  if (permission == LocationPermission.denied) {
    permission = await Geolocator.requestPermission();
  }
  // Android treats "all the time" (background) as a separate grant from
  // foreground — it can't be bundled into the first prompt. A second
  // requestPermission() call, made only once foreground is granted, is what
  // surfaces the "Allow all the time" option (needed for the location
  // foreground service to keep uploading while the app is minimized/closed).
  if (permission == LocationPermission.whileInUse) {
    permission = await Geolocator.requestPermission();
  }
  if (permission == LocationPermission.deniedForever ||
      permission == LocationPermission.whileInUse) {
    // Android only shows the inline "Allow all the time" dialog once —
    // repeat calls silently return whileInUse with no UI. Since the gate
    // hard-requires `always`, send the user to Settings instead of stalling
    // forever with no visible prompt. Explain what to tap first — the
    // Settings permission screen itself doesn't say why "While using the
    // app" isn't enough here.
    if (context != null && context.mounted) {
      await _explainAllowAllTheTimeThenOpenSettings(context);
    } else {
      await Geolocator.openAppSettings();
    }
  } else if (permission == LocationPermission.always) {
    // Permission is granted — only now does the GPS toggle matter. Native
    // Play services prompt (same dialog as _promptEnableServiceNatively),
    // not the full Settings app.
    final serviceEnabled = await Geolocator.isLocationServiceEnabled();
    if (!serviceEnabled) {
      await loc.Location().requestService();
    }
  }
  await locationStatusMonitor.recheck();
}

/// One-time explainer before handing off to the OS Settings screen — Android
/// gives no in-context reason there for why "While using the app" isn't
/// enough, so this fills that gap. Blocks on the user tapping through
/// (barrier not dismissible) since Settings is the only way to complete the
/// grant at this point; there's no "Later" to fall back to.
Future<void> _explainAllowAllTheTimeThenOpenSettings(
  BuildContext context,
) async {
  await showDialog<void>(
    context: context,
    barrierDismissible: false,
    builder:
        (ctx) => AlertDialog(
          title: const Text('Allow location all the time'),
          content: const Text(
            'TrackMate shares your location with the group even when the '
            'app is closed. On the next screen, set Location permission to '
            '"Allow all the time".',
          ),
          actions: [
            TextButton(
              onPressed: () => Navigator.of(ctx).pop(),
              child: const Text('Open Settings'),
            ),
          ],
        ),
  );
  await Geolocator.openAppSettings();
}
