import 'package:latlong2/latlong.dart';

// ─────────────────────────────────────────────
//  Location
// ─────────────────────────────────────────────

/// A member's last known location, as returned by the API.
class MemberLocation {
  const MemberLocation({
    required this.latitude,
    required this.longitude,
    this.updatedAt,
  });

  final double latitude;
  final double longitude;
  final DateTime? updatedAt;

  LatLng get latLng => LatLng(latitude, longitude);

  factory MemberLocation.fromJson(Map<String, dynamic> json) {
    return MemberLocation(
      latitude: (json['latitude'] as num).toDouble(),
      longitude: (json['longitude'] as num).toDouble(),
      updatedAt: json['updated_at'] != null
          ? DateTime.tryParse(json['updated_at'] as String)
          : null,
    );
  }

  Map<String, dynamic> toJson() => {
        'latitude': latitude,
        'longitude': longitude,
        if (updatedAt != null) 'updated_at': updatedAt!.toIso8601String(),
      };

  /// Returns true if the location was updated within [threshold].
  bool isRecent({Duration threshold = const Duration(minutes: 5)}) {
    if (updatedAt == null) return false;
    return DateTime.now().difference(updatedAt!) < threshold;
  }
}

// ─────────────────────────────────────────────
//  GroupRole
// ─────────────────────────────────────────────

/// Roles a member can have inside a group.
enum GroupRole { member, admin }

// ─────────────────────────────────────────────
//  GroupMember
// ─────────────────────────────────────────────

/// A single group member with their role and optional last-known location.
class GroupMember {
  const GroupMember({
    required this.userId,
    required this.name,
    required this.role,
    this.photoUrl,
    this.location,
  });

  final String userId;
  final String name;
  final String? photoUrl;
  final GroupRole role;

  /// Last known location — null if the member hasn't shared their location yet.
  final MemberLocation? location;

  bool get hasLocation => location != null;

  /// True if this member's location was pulled within the last minute.
  /// A present-but-stale location does not count as active.
  bool get isActive =>
      location?.isRecent(threshold: const Duration(minutes: 1)) ?? false;

  GroupMember copyWithLocation(MemberLocation? newLocation) {
    return GroupMember(
      userId: userId,
      name: name,
      role: role,
      photoUrl: photoUrl,
      location: newLocation,
    );
  }

  static GroupRole roleFromString(String? value) {
    switch (value?.toLowerCase()) {
      case 'admin':
      case '2':
        return GroupRole.admin;
      default:
        return GroupRole.member;
    }
  }

  factory GroupMember.fromJson(Map<String, dynamic> json) {
    final userId = json['userId'] as String? ?? '';
    return GroupMember(
      userId: userId,
      name: json['name'] as String? ?? userId,
      photoUrl: json['photoUrl'] as String?,
      role: roleFromString(json['role']?.toString()),
      location: json['location'] != null
          ? MemberLocation.fromJson(json['location'] as Map<String, dynamic>)
          : null,
    );
  }

  Map<String, dynamic> toJson() => {
        'userId': userId,
        'name': name,
        if (photoUrl != null) 'photoUrl': photoUrl,
        'role': role.name,
        if (location != null) 'location': location!.toJson(),
      };

  String get roleLabel {
    switch (role) {
      case GroupRole.admin:
        return 'Admin';
      case GroupRole.member:
        return 'Member';
    }
  }

  String get initials {
    final parts = name.trim().split(RegExp(r'[\s_\-]+'));
    if (parts.length >= 2) {
      return '${parts[0][0]}${parts[1][0]}'.toUpperCase();
    }
    return name.isNotEmpty ? name[0].toUpperCase() : '?';
  }
}

// ─────────────────────────────────────────────
//  Group
// ─────────────────────────────────────────────

/// Represents a chat group.
class Group {
  const Group({
    required this.id,
    required this.name,
    this.members = const [],
    this.avatarUrl,
  });

  final String id;
  final String name;
  final List<GroupMember> members;
  final String? avatarUrl;

  List<String> get memberIds => members.map((m) => m.userId).toList();

  List<GroupMember> get membersWithLocation =>
      members.where((m) => m.hasLocation).toList();

  Group applyLocations(Map<String, MemberLocation> locationMap) {
    return Group(
      id: id,
      name: name,
      avatarUrl: avatarUrl,
      members: members.map((m) {
        final loc = locationMap[m.userId];
        return loc != null ? m.copyWithLocation(loc) : m;
      }).toList(),
    );
  }

  factory Group.fromJson(Map<String, dynamic> json) {
    return Group(
      id: json['id'] as String,
      name: json['name'] as String,
      avatarUrl: json['avatar_url'] as String?,
      members: (json['members'] as List<dynamic>? ?? [])
          .map((e) => GroupMember.fromJson(e as Map<String, dynamic>))
          .toList(),
    );
  }

  Map<String, dynamic> toJson() => {
        'id': id,
        'name': name,
        if (avatarUrl != null) 'avatar_url': avatarUrl,
        'members': members.map((m) => m.toJson()).toList(),
      };
}
