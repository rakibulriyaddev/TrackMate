package com.trackmate.app.ui.auth

import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Wraps the legacy `GoogleSignInClient` — mirrors the Dart client's
 * `GoogleSignInProvider` (`google_sign_in` package), which under the hood is
 * the same legacy Google Sign-In SDK on Android. Server client id is the
 * `client_type: 3` OAuth client from `google-services.json`, matching the
 * Dart app's hardcoded `_serverClientId` exactly.
 */
@Singleton
class GoogleSignInHelper @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    val providerName: String = "google"

    private val client: GoogleSignInClient by lazy {
        val options = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(SERVER_CLIENT_ID)
            .requestEmail()
            .requestProfile()
            .build()
        GoogleSignIn.getClient(context, options)
    }

    /** Launch this via `rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult())`. */
    fun signInIntent(): Intent = client.signInIntent

    /** Call from the activity-result callback with the returned [Intent]; throws on failure/cancel. */
    fun extractIdToken(data: Intent?): String? {
        val account: GoogleSignInAccount = try {
            GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)
        } catch (_: ApiException) {
            return null
        }
        return account.idToken
    }

    suspend fun signOut() {
        suspendCancellableCoroutine<Unit> { cont ->
            client.signOut().addOnCompleteListener { cont.resumeWith(Result.success(Unit)) }
        }
    }

    companion object {
        private const val SERVER_CLIENT_ID =
            "955760223719-0puf3cdo0kcnei94c1h85novvr863fll.apps.googleusercontent.com"
    }
}
