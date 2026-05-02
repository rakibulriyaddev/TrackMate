import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:geolocator/geolocator.dart';

import '../../features/home/data/social_api_client.dart';
import '../../features/home/data/social_data_provider.dart';

class LocationUploadService {
  LocationUploadService(this._client);

  final SocialApiClient _client;
  Timer? _timer;

  void start() {
    if (_timer != null) return;
    _timer = Timer.periodic(const Duration(seconds: 30), (_) => _upload());
  }

  void stop() {
    _timer?.cancel();
    _timer = null;
  }

  Future<void> _upload() async {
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
