/// Represents an authenticated user.
class AuthUser {
  const AuthUser({
    required this.userId,
    required this.username,
    required this.token,
    required this.refreshToken,
  });

  final String userId;
  final String username;
  final String token;
  final String refreshToken;
}
