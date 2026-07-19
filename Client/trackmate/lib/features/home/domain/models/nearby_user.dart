/// A user near the caller's current location, with straight-line distance.
class NearbyUser {
  const NearbyUser({
    required this.id,
    required this.name,
    this.fullName,
    this.photoUrl,
    required this.distanceMeters,
  });

  final String id;

  /// Username (used for API calls).
  final String name;

  /// Full display name set during registration, if available.
  final String? fullName;

  /// URL of the user's profile photo. Null means show initials avatar.
  final String? photoUrl;

  final double distanceMeters;

  /// Display name: full name if available, otherwise username.
  String get displayName => fullName?.isNotEmpty == true ? fullName! : name;

  /// First character of the username for the initials avatar.
  String get avatarInitial => name.isNotEmpty ? name[0].toUpperCase() : '?';

  /// Same rounding rule as map_tab.dart's route-distance formatter.
  String get distanceLabel => distanceMeters < 1000
      ? '${distanceMeters.round()} m'
      : '${(distanceMeters / 1000).toStringAsFixed(1)} km';
}
