package dev.realitech.hashcloud.ui

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

class GoogleProfile(val name: String, val email: String)

/** Runs the "Sign in with Google" sheet. [activity] must be an Activity context. */
suspend fun googleSignIn(activity: Context, webClientId: String): GoogleProfile {
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(GetSignInWithGoogleOption.Builder(webClientId).build())
        .build()
    val credential = CredentialManager.create(activity).getCredential(activity, request).credential
    check(credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        "Unexpected credential type ${credential.type}"
    }
    val google = GoogleIdTokenCredential.createFrom(credential.data)
    return GoogleProfile(google.displayName ?: google.id.substringBefore('@'), google.id)
}
