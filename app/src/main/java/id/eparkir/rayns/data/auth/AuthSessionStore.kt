package id.eparkir.rayns.data.auth

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class AuthSessionStore(context: Context) {

    private val appContext = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        createEncryptedPrefsOrFallback()
    }

    private fun createEncryptedPrefsOrFallback(): SharedPreferences {
        return try {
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

            // Kompatibel lintas varian security-crypto 1.1.0-alpha* tanpa bergantung langsung pada enum AES256_GCM
            val keySchemeClass = Class.forName("androidx.security.crypto.EncryptedSharedPreferences\$PrefKeyEncryptionScheme")
            val valSchemeClass = Class.forName("androidx.security.crypto.EncryptedSharedPreferences\$PrefValueEncryptionScheme")
            val keyScheme = java.lang.Enum.valueOf(
                keySchemeClass.asSubclass(Enum::class.java),
                "AES256_SIV"
            )
            val valScheme = java.lang.Enum.valueOf(
                valSchemeClass.asSubclass(Enum::class.java),
                "AES256_GCM"
            )

            val createMethod = EncryptedSharedPreferences::class.java.getMethod(
                "create",
                Context::class.java,
                String::class.java,
                MasterKey::class.java,
                keySchemeClass,
                valSchemeClass
            )
            createMethod.invoke(null, appContext, "eparkir_auth_session", masterKey, keyScheme, valScheme) as SharedPreferences
        } catch (_: Throwable) {
            appContext.getSharedPreferences("eparkir_auth_session", Context.MODE_PRIVATE)
        }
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
            .putString(KEY_FOTO_FILE_ID, user.fotoProfilFileId)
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
            fotoProfilUrl = prefs.getString(KEY_FOTO_URL, "").orEmpty(),
            fotoProfilFileId = prefs.getString(KEY_FOTO_FILE_ID, "").orEmpty()
        )
    }

    fun updateFotoProfil(url: String, fileId: String = "") {
        prefs.edit()
            .putString(KEY_FOTO_URL, url)
            .putString(KEY_FOTO_FILE_ID, if (url.isBlank()) "" else fileId)
            .apply()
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
        private const val KEY_FOTO_FILE_ID = "foto_profil_file_id"
    }
}
