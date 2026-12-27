// © 2026 sstjepa. Sva prava zadržana.

package com.example.cityslagalica.data

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import com.example.cityslagalica.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential

class GoogleSignIn(private val context: Context) {
    private val credentialManager = CredentialManager.create(context)

    /** Prikazuje Google prozor za izbor naloga, pa mu treba Activity. Vraća token za Firebase. */
    suspend fun requestIdToken(activity: Context): String {
        // default_web_client_id pravi google-services dodatak iz google-services.json
        val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = credentialManager.getCredential(activity, request).credential
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    /** Posle odjave sledeća prijava ponovo pita za nalog. */
    suspend fun forgetAccount() {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
    }
}
