import 'dart:async';

import 'package:flutter/foundation.dart';
import 'package:geolocator/geolocator.dart';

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

  void start() {
    if (_sub != null) return;
    _sub = Geolocator.getServiceStatusStream().listen((_) => recheck());
    recheck();
  }

  Future<void> recheck() async {
    final serviceEnabled = await Geolocator.isLocationServiceEnabled();
    final permission = await Geolocator.checkPermission();
    final permissionGranted = permission == LocationPermission.whileInUse ||
        permission == LocationPermission.always;
    locationAvailableNotifier.value = serviceEnabled && permissionGranted;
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
Future<void> attemptEnableLocation() async {
  var permission = await Geolocator.checkPermission();
  if (permission == LocationPermission.denied) {
    permission = await Geolocator.requestPermission();
  }
  if (permission == LocationPermission.deniedForever) {
    await Geolocator.openAppSettings();
  } else if (permission == LocationPermission.whileInUse ||
      permission == LocationPermission.always) {
    // Permission is granted — only now does the GPS toggle matter.
    final serviceEnabled = await Geolocator.isLocationServiceEnabled();
    if (!serviceEnabled) {
      await Geolocator.openLocationSettings();
    }
  }
  await locationStatusMonitor.recheck();
}
