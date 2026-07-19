import 'dart:math' as math;

import 'package:latlong2/latlong.dart';

/// Straight-line (haversine) distance helpers, shared by anything that shows
/// "how far away" a member/peer is — as opposed to OSRM route distance.
class GeoUtils {
  GeoUtils._();

  static const _earthRadiusMeters = 6371000.0;

  static double haversineMeters(LatLng a, LatLng b) {
    double toRad(double deg) => deg * math.pi / 180;
    final dLat = toRad(b.latitude - a.latitude);
    final dLon = toRad(b.longitude - a.longitude);
    final h = math.sin(dLat / 2) * math.sin(dLat / 2) +
        math.cos(toRad(a.latitude)) *
            math.cos(toRad(b.latitude)) *
            math.sin(dLon / 2) *
            math.sin(dLon / 2);
    return _earthRadiusMeters * 2 * math.atan2(math.sqrt(h), math.sqrt(1 - h));
  }

  static String formatDistance(double meters) =>
      meters < 1000 ? '${meters.round()} m' : '${(meters / 1000).toStringAsFixed(1)} km';
}
