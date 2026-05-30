/// Abstract contract every OAuth provider must satisfy.
/// The Flutter side signs in natively and hands the server an id_token.
abstract class OAuthProvider {
  /// Human-readable provider name matching the backend, e.g. "google".
  String get providerName;

  /// Initiates the native sign-in flow and returns the provider id_token.
  /// Returns null if the user cancels.
  Future<String?> getIdToken();

  /// Signs out from the native provider SDK.
  Future<void> signOut();
}
