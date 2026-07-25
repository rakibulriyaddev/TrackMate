import 'package:flutter_foreground_task/flutter_foreground_task.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';

import 'location_status_service.dart';
import 'location_task_handler.dart';

/// Owns the Android foreground service that keeps pushing the user's
/// location while the app is minimized or fully closed — a background
/// isolate (see [LocationTaskHandler]) runs the actual GPS-fetch/upload tick
/// on a schedule, independent of whether the main Flutter engine is alive.
class LocationUploadService {
  bool _wantsRunning = false;
  bool _wasAvailable = locationAvailableNotifier.value;

  void start() {
    if (_wantsRunning) return;
    _wantsRunning = true;
    locationAvailableNotifier.addListener(_onAvailabilityChanged);
    _syncServiceState();
  }

  void stop() {
    _wantsRunning = false;
    locationAvailableNotifier.removeListener(_onAvailabilityChanged);
    FlutterForegroundTask.stopService();
  }

  void _onAvailabilityChanged() {
    final available = locationAvailableNotifier.value;
    if (available != _wasAvailable) _syncServiceState();
    _wasAvailable = available;
  }

  Future<void> _syncServiceState() async {
    // Mirrors the old timer's gate: don't run the service while location
    // is off — every tick would be a guaranteed GPS failure anyway.
    if (!_wantsRunning || !locationAvailableNotifier.value) {
      if (await FlutterForegroundTask.isRunningService) {
        await FlutterForegroundTask.stopService();
      }
      return;
    }

    if (await FlutterForegroundTask.isRunningService) return;

    FlutterForegroundTask.init(
      androidNotificationOptions: AndroidNotificationOptions(
        channelId: 'location_tracking',
        channelName: 'Location sharing',
        channelDescription: 'Keeps your location updated for friends and groups.',
        onlyAlertOnce: true,
      ),
      iosNotificationOptions: const IOSNotificationOptions(showNotification: false),
      foregroundTaskOptions: ForegroundTaskOptions(
        eventAction: ForegroundTaskEventAction.repeat(30000),
        autoRunOnBoot: false,
      ),
    );
    await FlutterForegroundTask.startService(
      notificationTitle: 'TrackMate',
      notificationText: 'Sharing your location',
      callback: locationTaskHandlerCallback,
    );
  }
}

final locationUploadServiceProvider = Provider<LocationUploadService>((ref) {
  final service = LocationUploadService();
  ref.onDispose(service.stop);
  return service;
});
