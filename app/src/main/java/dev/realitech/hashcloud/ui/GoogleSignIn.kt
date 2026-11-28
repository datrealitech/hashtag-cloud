package dev.realitech.hashcloud.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.security.MessageDigest
import java.security.SecureRandom

/** [nonce] is the raw value; Google received its SHA-256 and embedded that in [idToken]. */
class GoogleProfile(val name: String, val idToken: String, val nonce: String)

/** Runs the "Sign in with Google" sheet. [activity] must be an Activity context. */
suspend fun googleSignIn(activity: Context, webClientId: String): GoogleProfile {
    val nonce = ByteArray(24).also(SecureRandom()::nextBytes).toHex()
    val hashed = MessageDigest.getInstance("SHA-256").digest(nonce.toByteArray()).toHex()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).setNonce(hashed).build())
        .build()
    val credential = CredentialManager.create(activity).getCredential(activity, request).credential
    check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        "Unexpected credential type ${credential.type}"
    }
    val google = GoogleIdTokenCredential.createFrom(credential.data)
    return GoogleProfile(google.displayName ?: google.id.substringBefore('@'), google.idToken, nonce)
}

private fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }
