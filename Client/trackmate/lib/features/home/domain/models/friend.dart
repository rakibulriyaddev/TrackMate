/// Represents a friend in the contact list.
class Friend {
  const Friend({
    required this.id,
    required this.name,
    this.fullName,
    this.photoUrl,
    this.isOnline = false,
  });

  final String id;

  /// Username (used for API calls and search).
  final String name;

  /// Full display name set during registration, if available.
  final String? fullName;

  /// URL of the user's profile photo. Null means show initials avatar.
  final String? photoUrl;

  final bool isOnline;

  /// Display name: full name if available, otherwise username.
  String get displayName => fullName?.isNotEmpty == true ? fullName! : name;

  /// First character of the username for the initials avatar.
  String get avatarInitial =>
      name.isNotEmpty ? name[0].toUpperCase() : '?';
}
