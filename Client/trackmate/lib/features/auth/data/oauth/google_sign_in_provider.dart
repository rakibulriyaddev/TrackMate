import 'package:google_sign_in/google_sign_in.dart';

import 'oauth_provider.dart';

const _serverClientId = '955760223719-g50fd8n8g0l65iecmpjh5bibn5u93u5o.apps.googleusercontent.com';

class GoogleSignInProvider implements OAuthProvider {
  GoogleSignInProvider()
      : _googleSignIn = GoogleSignIn(
          serverClientId: _serverClientId,
          scopes: ['email', 'profile'],
        );

  final GoogleSignIn _googleSignIn;

  @override
  String get providerName => 'google';

  @override
  Future<String?> getIdToken() async {
    final account = await _googleSignIn.signIn();
    if (account == null) return null;
    final auth = await account.authentication;
    return auth.idToken;
  }

  @override
  Future<void> signOut() => _googleSignIn.signOut();
}
