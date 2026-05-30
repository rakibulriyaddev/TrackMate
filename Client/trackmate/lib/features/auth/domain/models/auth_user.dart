/// Represents an authenticated user.
class AuthUser {
  const AuthUser({
    required this.userId,
    required this.displayName,
    required this.token,
    required this.refreshToken,
  });

  final String userId;
  final String displayName;
  final String token;
  final String refreshToken;
}
