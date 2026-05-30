import 'package:google_sign_in/google_sign_in.dart';

import 'oauth_provider.dart';

class GoogleSignInProvider implements OAuthProvider {
  GoogleSignInProvider()
      : _googleSignIn = GoogleSignIn(
          // serverClientId is required to obtain an idToken on Android.
          // Set this to your Web OAuth 2.0 Client ID from Google Cloud Console.
          serverClientId: const String.fromEnvironment(
            'GOOGLE_SERVER_CLIENT_ID',
            defaultValue: '955760223719-grlj9u8r5snsl66qc30espcqc22dll0c.apps.googleusercontent.com',
          ),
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
