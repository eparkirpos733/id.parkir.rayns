package id.eparkir.rayns.data.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import id.eparkir.rayns.BuildConfig

object GoogleAuthHelper {

    sealed interface Result {
        data class Success(
            val idToken: String,
            val email: String,
            val displayName: String,
            val photoUrl: String
        ) : Result

        data class Error(val message: String) : Result
    }

    suspend fun signIn(context: Context): Result {
        val webClientId = BuildConfig.EPARKIR_GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isBlank()) {
            return Result.Error("EPARKIR_GOOGLE_WEB_CLIENT_ID belum dikonfigurasi")
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(false)
            .setServerClientId(webClientId)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val credentialManager = CredentialManager.create(context)

        return try {
            val response = credentialManager.getCredential(
                context = context,
                request = request
            )
            val googleTokenCredential = GoogleIdTokenCredential.createFrom(response.credential.data)
            Result.Success(
                idToken = googleTokenCredential.idToken,
                email = googleTokenCredential.id,
                displayName = googleTokenCredential.displayName.orEmpty(),
                photoUrl = googleTokenCredential.profilePictureUri?.toString().orEmpty()
            )
        } catch (e: GetCredentialException) {
            Result.Error(e.message ?: "Login Google dibatalkan atau gagal")
        } catch (e: GoogleIdTokenParsingException) {
            Result.Error(e.message ?: "Gagal membaca token akun Google")
        } catch (e: Exception) {
            Result.Error(e.message ?: "Kesalahan Google Sign-In")
        }
    }
}
