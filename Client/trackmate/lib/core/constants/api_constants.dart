/// API configuration constants for TrackMate.
class ApiConstants {
  ApiConstants._();

  /// Base URL for the TrackMate API.
  /// Defaults to http://localhost for dev, routed through the local nginx
  /// reverse proxy on :80 (mirrors prod's nginx-in-front-of-Kestrel shape —
  /// see the env-setup-local skill); Kestrel itself listens on :5001 behind it.
  /// Override at build time with --dart-define=API_BASE_URL=https://trackmate.ttzs.live
  /// for release builds. Use http://10.0.2.2 when testing on Android emulator.
  static const String baseUrl = String.fromEnvironment(
    'API_BASE_URL',
    defaultValue: 'http://localhost',
  );

  // ─── Auth ────────────────────────────────────────────────────────────────
  static const String oauthSignInPath = '/api/auth/signin/oauth';
  static const String refreshPath = '/api/auth/refresh';

  // ─── App ─────────────────────────────────────────────────────────────────
  /// Version only, no auth — used only by the deploy-api skill to confirm a
  /// deploy landed. The app itself uses [authenticatePath] on startup.
  static const String appVersionPath = '/api/app/version';
  static const String authenticatePath = '/api/app/authenticate';
  /// Direct APK download, served statically by nginx (not through Play Store).
  /// Filenames are per-version (`app-release-X.Y.Z.apk`) — nginx keeps the
  /// last 3 releases, so the URL must be built from the version the backend
  /// just reported rather than a fixed name.
  static const String apkDownloadBaseUrl =
      'https://trackmate.ttzs.live/downloads';
  static String apkDownloadUrlForVersion(String version) =>
      '$apkDownloadBaseUrl/trackmate-$version.apk';

  // ─── Social ──────────────────────────────────────────────────────────────
  static const String mePath = '/api/social/me';
  static const String conversationsPath = '/api/social/conversations';
  static const String groupsPath = '/api/social/groups';
  static String groupPath(String id) => '/api/social/groups/$id';
  static const String updateLocationPath = '/api/social/location';
  static String groupMembersPath(String id) => '/api/social/groups/$id/members';
  static String groupMemberPath(String id, String userId) =>
      '/api/social/groups/$id/members/$userId';
  static String searchUsersPath(String q) =>
      '/api/social/users/search?q=${Uri.encodeQueryComponent(q)}';
  static const String nearbyUsersPath = '/api/social/users/nearby';
  static const String startDmPath = '/api/social/conversations/dm';
  static String dmLocationPath(String conversationId) =>
      '/api/social/conversations/$conversationId/location';

  // ─── Chat ────────────────────────────────────────────────────────────────
  static String messagesPath(String conversationId) =>
      '/api/chat/$conversationId/messages';
  static String markAsReadPath(String conversationId) =>
      '/api/chat/$conversationId/read';

  // ─── Storage keys ────────────────────────────────────────────────────────
  static const String tokenStorageKey = 'auth_token';
  static const String refreshTokenStorageKey = 'auth_refresh_token';
  static const String displayNameStorageKey = 'auth_display_name';
  static const String userIdStorageKey = 'auth_user_id';
}
