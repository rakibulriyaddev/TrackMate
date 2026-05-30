import 'package:flutter/foundation.dart';
import 'package:google_sign_in/google_sign_in.dart';

import 'oauth_provider.dart';

const _webClientId = '955760223719-grlj9u8r5snsl66qc30espcqc22dll0c.apps.googleusercontent.com';

class GoogleSignInProvider implements OAuthProvider {
  GoogleSignInProvider()
      : _googleSignIn = kIsWeb
            ? GoogleSignIn(
                clientId: _webClientId,
                scopes: ['email', 'profile'],
              )
            : GoogleSignIn(
                serverClientId: _webClientId,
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
