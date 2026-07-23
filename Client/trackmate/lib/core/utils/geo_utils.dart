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

  /// "5 min ago" / "2 h ago" / "3 days ago" / "4 mon ago" / "1 year ago".
  static String formatRelativeAgo(DateTime updatedAt) {
    final diff = DateTime.now().difference(updatedAt);
    if (diff.inMinutes < 1) return 'just now';
    if (diff.inMinutes < 60) return '${diff.inMinutes} min ago';
    if (diff.inHours < 24) return '${diff.inHours} h ago';
    if (diff.inDays < 30) {
      return '${diff.inDays} day${diff.inDays == 1 ? '' : 's'} ago';
    }
    if (diff.inDays < 365) {
      final months = (diff.inDays / 30).floor();
      return '$months mon${months == 1 ? '' : 's'} ago';
    }
    final years = (diff.inDays / 365).floor();
    return '$years year${years == 1 ? '' : 's'} ago';
  }

  /// "1.1 km away (now)" while active, "1.1 km away (5 min ago)" once stale.
  static String formatDistanceStatus(
    double meters, {
    required bool isActive,
    required DateTime? updatedAt,
  }) {
    final dist = formatDistance(meters);
    if (updatedAt == null) return '$dist away';
    return isActive ? '$dist away (now)' : '$dist away (${formatRelativeAgo(updatedAt)})';
  }
}
