package id.eparkir.rayns.data.auth

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class AuthSessionStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs by lazy {
        val spec = KeyGenParameterSpec.Builder(
            MasterKey.DEFAULT_MASTER_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()

        val masterKey = MasterKey.Builder(appContext)
            .setKeyGenParameterSpec(spec)
            .build()

        EncryptedSharedPreferences.create(
            appContext,
            "eparkir_auth_session",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_GCM,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    fun saveSession(token: String, expiresAt: Long, user: AuthUser) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_EXPIRES_AT, expiresAt)
            .putLong(KEY_USER_ID, user.id)
            .putString(KEY_UID, user.uid)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_USERNAME, user.username)
            .putString(KEY_FULL_NAME, user.fullName)
            .putString(KEY_PHONE, user.phone)
            .putString(KEY_NIK, user.nik)
            .putString(KEY_ROLE, user.role)
            .putString(KEY_FOTO_URL, user.fotoProfilUrl)
            .apply()
    }

    fun getToken(): String = prefs.getString(KEY_TOKEN, "").orEmpty()

    fun getExpiresAt(): Long = prefs.getLong(KEY_EXPIRES_AT, 0L)

    fun isTokenExpired(): Boolean {
        val exp = getExpiresAt()
        return exp > 0L && System.currentTimeMillis() >= exp
    }

    fun isLoggedIn(): Boolean {
        val token = getToken()
        val user = getUser()
        return token.isNotBlank() && user != null && !isTokenExpired()
    }

    fun getUser(): AuthUser? {
        val uid = prefs.getString(KEY_UID, "").orEmpty()
        val email = prefs.getString(KEY_EMAIL, "").orEmpty()
        if (uid.isBlank() && email.isBlank()) return null
        return AuthUser(
            id = prefs.getLong(KEY_USER_ID, 0L),
            uid = uid,
            email = email,
            username = prefs.getString(KEY_USERNAME, "").orEmpty(),
            fullName = prefs.getString(KEY_FULL_NAME, "").orEmpty(),
            phone = prefs.getString(KEY_PHONE, "").orEmpty(),
            nik = prefs.getString(KEY_NIK, "").orEmpty(),
            role = prefs.getString(KEY_ROLE, "operator").orEmpty().ifBlank { "operator" },
            fotoProfilUrl = prefs.getString(KEY_FOTO_URL, "").orEmpty()
        )
    }

    fun updateFotoProfil(url: String) {
        prefs.edit().putString(KEY_FOTO_URL, url).apply()
    }

    fun clear() {
        prefs.edit().clear().apply()
    }

    fun clearSession() {
        clear()
    }

    companion object {
        private const val KEY_TOKEN = "token"
        private const val KEY_EXPIRES_AT = "expires_at"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_UID = "uid"
        private const val KEY_EMAIL = "email"
        private const val KEY_USERNAME = "username"
        private const val KEY_FULL_NAME = "full_name"
        private const val KEY_PHONE = "phone"
        private const val KEY_NIK = "nik"
        private const val KEY_ROLE = "role"
        private const val KEY_FOTO_URL = "foto_profil_url"
    }
}
