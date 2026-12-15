package com.example.auth

import android.app.Activity
import android.content.Intent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInAccount
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Uses the explicit Google account chooser Intent.
 *
 * Credential Manager can legitimately return NoCredentialException on devices where
 * no eligible credential is exposed by the provider. The explicit chooser gives the
 * user a normal account-selection flow instead of failing silently.
 */
class GoogleAccountAuth(private val activity: Activity) {
    private fun signInOptions() = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
        .requestEmail()
        .requestIdToken(activity.getString(com.example.R.string.default_web_client_id))
        .build()

    fun signInIntent(): Intent =
        GoogleSignIn.getClient(activity, signInOptions()).signInIntent

    suspend fun completeSignIn(data: Intent): FirebaseUser {
        val account: GoogleSignInAccount = try {
            GoogleSignIn.getSignedInAccountFromIntent(data).getResult(ApiException::class.java)
        } catch (error: ApiException) {
            throw error
        }
        val idToken = account.idToken
            ?: throw IllegalStateException("Google did not return an ID token. Check the app's OAuth client configuration.")
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        return suspendCancellableCoroutine { continuation ->
            FirebaseAuth.getInstance().signInWithCredential(credential)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user != null && continuation.isActive) continuation.resume(user)
                    else if (continuation.isActive) continuation.resumeWithException(
                        IllegalStateException("Google sign-in returned no account.")
                    )
                }
                .addOnFailureListener { error ->
                    if (continuation.isActive) continuation.resumeWithException(error)
                }
        }
    }

    fun signOut() {
        GoogleSignIn.getClient(activity, signInOptions()).signOut()
        FirebaseAuth.getInstance().signOut()
    }
}
