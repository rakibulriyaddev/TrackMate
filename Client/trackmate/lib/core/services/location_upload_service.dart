import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:geolocator/geolocator.dart';

import '../../features/home/data/social_api_client.dart';
import '../../features/home/data/social_data_provider.dart';
import 'location_status_service.dart';

class LocationUploadService {
  LocationUploadService(this._client);

  final SocialApiClient _client;
  Timer? _timer;
  bool _wasAvailable = locationAvailableNotifier.value;

  void start() {
    if (_timer != null) return;
    locationAvailableNotifier.addListener(_onAvailabilityChanged);
    _restart();
  }

  void stop() {
    locationAvailableNotifier.removeListener(_onAvailabilityChanged);
    _timer?.cancel();
    _timer = null;
  }

  // Re-anchors the 0/30/60s schedule to *now* instead of leaving it on the
  // old cadence — otherwise a re-enable at Xs still waits for the next tick
  // from the original schedule (up to 29s stale) instead of firing at X.
  void _restart() {
    _timer?.cancel();
    _upload();
    _timer = Timer.periodic(const Duration(seconds: 30), (_) => _upload());
  }

  void _onAvailabilityChanged() {
    final available = locationAvailableNotifier.value;
    if (available && !_wasAvailable) _restart();
    _wasAvailable = available;
  }

  Future<void> _upload() async {
    // Skip the tick entirely while location is off — avoids a guaranteed
    // GPS/network failure every 30s while the device can't produce a fix.
    if (!locationAvailableNotifier.value) return;
    try {
      final pos = await Geolocator.getCurrentPosition(
        locationSettings: const LocationSettings(accuracy: LocationAccuracy.high),
      );
      await _client.updateLocation(
        latitude: pos.latitude,
        longitude: pos.longitude,
        accuracy: pos.accuracy,
      );
    } catch (_) {
      // Silently ignore — next tick will retry.
    }
  }
}

final locationUploadServiceProvider = Provider<LocationUploadService>((ref) {
  final client = ref.read(socialApiClientProvider);
  final service = LocationUploadService(client);
  ref.onDispose(service.stop);
  return service;
});
