/// API configuration constants for TrackMate.
class ApiConstants {
  ApiConstants._();

  /// Base URL for the TrackMate API.
  /// Use http://10.0.2.2:7000 when testing on Android emulator.
  static const String baseUrl = 'http://localhost:7000';

  // ─── Auth ────────────────────────────────────────────────────────────────
  static const String registerPath = '/api/auth/register/username-password';
  static const String loginPath = '/api/auth/login/username-password';
  static const String refreshPath = '/api/auth/refresh';

  // ─── Social ──────────────────────────────────────────────────────────────
  static const String conversationsPath = '/api/social/conversations';
  static const String groupsPath = '/api/social/groups';
  static String groupPath(String id) => '/api/social/groups/$id';
  static const String updateLocationPath = '/api/social/location';
  static String groupMembersPath(String id) => '/api/social/groups/$id/members';
  static String groupMemberPath(String id, String userId) =>
      '/api/social/groups/$id/members/$userId';
  static String searchUsersPath(String q) =>
      '/api/social/users/search?q=${Uri.encodeQueryComponent(q)}';
  static const String startDmPath = '/api/social/conversations/dm';

  // ─── Chat ────────────────────────────────────────────────────────────────
  static String messagesPath(String conversationId) =>
      '/api/chat/$conversationId/messages';
  static String markAsReadPath(String conversationId) =>
      '/api/chat/$conversationId/read';

  // ─── Storage keys ────────────────────────────────────────────────────────
  static const String tokenStorageKey = 'auth_token';
  static const String refreshTokenStorageKey = 'auth_refresh_token';
  static const String usernameStorageKey = 'auth_username';
  static const String userIdStorageKey = 'auth_user_id';
}
