package id.eparkir.rayns.auth

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import java.util.concurrent.Executors

class AuthManager(
    private val context: Context? = null,
    private val baseUrl: String = WorkerApiConfig.BASE_URL
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    private val prefs by lazy {
        context?.applicationContext?.getSharedPreferences("eparkir_session_prefs", Context.MODE_PRIVATE)
    }

    private fun sanitizeKey(raw: String): String {
        return raw.trim()
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
    }

    private fun targetBaseUrl(): String = WorkerApiConfig.resolveBaseUrl(baseUrl)

    fun uidAktif(): String = prefs?.getString("operator_uid", "").orEmpty()

    fun emailAktif(): String? = prefs?.getString("operator_email", null)?.takeIf { it.isNotBlank() }

    fun usernameAktif(): String = prefs?.getString("operator_username", "").orEmpty()

    fun fullNameAktif(): String = prefs?.getString("operator_full_name", "").orEmpty()

    fun phoneAktif(): String = prefs?.getString("operator_phone", "").orEmpty()

    fun nikAktif(): String = prefs?.getString("operator_nik", "").orEmpty()

    fun tokenAktif(): String = prefs?.getString("auth_token", "").orEmpty()

    fun sudahLoginOperator(): Boolean {
        val email = prefs?.getString("operator_email", "").orEmpty()
        val token = prefs?.getString("auth_token", "").orEmpty()
        return email.isNotBlank() && token.isNotBlank()
    }

    fun simpanProfilLokal(
        fullName: String,
        phone: String,
        username: String = usernameAktif(),
        nik: String = nikAktif()
    ) {
        prefs?.edit()?.apply {
            putString("operator_full_name", fullName.trim())
            putString("operator_phone", phone.trim())
            putString("operator_username", username.trim())
            putString("operator_nik", nik.trim())
            commit()
        }
    }

    private fun simpanSesi(
        uid: String,
        email: String,
        username: String,
        token: String,
        fullName: String = "",
        phone: String = "",
        nik: String = ""
    ) {
        prefs?.edit()?.apply {
            putString("operator_uid", uid.trim())
            putString("operator_email", email.trim())
            putString("operator_username", username.trim())
            putString("operator_full_name", fullName.trim())
            putString("operator_phone", phone.trim())
            putString("operator_nik", nik.trim())
            putString("auth_token", token.trim())
            commit()
        }
    }

    private fun ambilDeviceId(): String {
        val appCtx = context?.applicationContext ?: return UUID.randomUUID().toString()
        val secPrefs = appCtx.getSharedPreferences("eparkir_security_prefs", Context.MODE_PRIVATE)
        val saved = secPrefs.getString("device_id", null)
        if (!saved.isNullOrBlank()) return saved

        val androidId = runCatching {
            Settings.Secure.getString(appCtx.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()?.takeIf { it.isNotBlank() }

        val generated = androidId ?: UUID.randomUUID().toString()
        secPrefs.edit().putString("device_id", generated).apply()
        return generated
    }

    private fun buildDeviceLabel(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim().replaceFirstChar { it.uppercase() }
        val model = Build.MODEL.orEmpty().trim()
        return "$manufacturer $model".trim().ifBlank { "Perangkat Android" }
    }

    fun loginEmail(
        email: String,
        password: String,
        onSukses: (uid: String, emailPengguna: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        loginIdentitas(identitas = email, password = password, onSukses = onSukses, onGagal = onGagal)
    }

    fun loginIdentitas(
        identitas: String,
        password: String,
        onSukses: (uid: String, emailPengguna: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val identitasBersih = identitas.trim()
        if (identitasBersih.isEmpty() || password.isEmpty()) {
            onGagal("Username / NIK / Email dan password wajib diisi")
            return
        }

        val deviceId = ambilDeviceId()
        val deviceLabel = buildDeviceLabel()

        executor.execute {
            val payload = JSONObject().apply {
                put("identifier", identitasBersih)
                if (identitasBersih.contains("@")) {
                    put("email", identitasBersih.lowercase())
                }
                put("password", password)
                put("device_hash", deviceId)
                put("device_label", deviceLabel)
            }

            val (ok, rawResponse, httpCode) = postJson("/auth/login", payload)
            if (!ok) {
                val pesan = parseErrorMessage(rawResponse, httpCode, "Username/NIK/Email atau Password salah")
                mainHandler.post { onGagal(pesan) }
                return@execute
            }

            val json = runCatching { JSONObject(rawResponse) }.getOrElse { JSONObject() }
            if (!json.optBoolean("ok", true)) {
                val pesan = parseErrorMessage(rawResponse, httpCode, "Login gagal")
                mainHandler.post { onGagal(pesan) }
                return@execute
            }

            val dataObj = json.optJSONObject("data")
            val userObj = json.optJSONObject("user")
                ?: dataObj?.optJSONObject("user")
                ?: dataObj
                ?: json

            val uid = userObj.optString("uid")
                .ifBlank { userObj.optString("id") }
                .ifBlank { userObj.optString("operator_uid") }
                .ifBlank { sanitizeKey(identitasBersih.lowercase()) }
            val emailAkun = userObj.optString("email")
                .ifBlank { if (identitasBersih.contains("@")) identitasBersih.lowercase() else "" }
            val usernameAkun = userObj.optString("username")
                .ifBlank { emailAkun.substringBefore("@").ifBlank { identitasBersih } }
            val fullNameAkun = userObj.optString("full_name")
                .ifBlank { userObj.optString("fullName") }
                .ifBlank { userObj.optString("nama") }
                .trim()
            val phoneAkun = userObj.optString("phone")
                .ifBlank { userObj.optString("no_telepon") }
                .ifBlank { userObj.optString("noTelepon") }
                .trim()
            val nikAkun = userObj.optString("nik").trim()
            val token = json.optString("token")
                .ifBlank { dataObj?.optString("token").orEmpty() }
                .ifBlank { userObj.optString("token") }

            if (token.isBlank()) {
                mainHandler.post { onGagal("Server tidak mengembalikan token sesi") }
                return@execute
            }

            val emailFinal = emailAkun.ifBlank { identitasBersih }
            simpanSesi(
                uid = uid,
                email = emailFinal,
                username = usernameAkun,
                token = token,
                fullName = fullNameAkun,
                phone = phoneAkun,
                nik = nikAkun
            )

            mainHandler.post { onSukses(uid, emailFinal) }
        }
    }

    fun registerOperator(
        fullName: String,
        phone: String,
        nik: String,
        username: String,
        email: String,
        password: String,
        onSukses: (emailTerdaftar: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val emailBersih = email.trim().lowercase()
        if (emailBersih.isEmpty() || password.length < 6) {
            onGagal("Email wajib diisi dan password minimal 6 karakter")
            return
        }

        executor.execute {
            val payload = JSONObject().apply {
                put("full_name", fullName.trim())
                put("phone", phone.trim())
                put("nik", nik.trim())
                put("username", username.trim().lowercase())
                put("email", emailBersih)
                put("password", password)
                put("device_manufacture", Build.MANUFACTURER.orEmpty().trim())
                put("device_model", Build.MODEL.orEmpty().trim())
            }

            val (ok, rawResponse, httpCode) = postJson("/auth/register", payload)
            val json = runCatching { JSONObject(rawResponse) }.getOrElse { JSONObject() }
            if (!ok || !json.optBoolean("ok", false)) {
                val pesan = parseErrorMessage(rawResponse, httpCode, "Registrasi gagal")
                mainHandler.post { onGagal(pesan) }
                return@execute
            }

            mainHandler.post { onSukses(emailBersih) }
        }
    }

    fun resetPassword(
        identifier: String,
        newPassword: String,
        resetToken: String,
        onSukses: (pesan: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val idBersih = identifier.trim()
        val tokenBersih = resetToken.trim()
        if (idBersih.isEmpty() || newPassword.length < 6) {
            onGagal("Identitas wajib diisi dan password baru minimal 6 karakter")
            return
        }
        if (tokenBersih.isEmpty()) {
            onGagal("Token reset password wajib diisi")
            return
        }

        executor.execute {
            val payload = JSONObject().apply {
                put("identifier", idBersih)
                put("new_password", newPassword)
                put("reset_token", tokenBersih)
            }

            val (ok, rawResponse, httpCode) = postJson("/auth/reset-password", payload)
            val json = runCatching { JSONObject(rawResponse) }.getOrElse { JSONObject() }
            if (!ok || !json.optBoolean("ok", false)) {
                val pesan = parseErrorMessage(rawResponse, httpCode, "Reset password gagal")
                mainHandler.post { onGagal(pesan) }
                return@execute
            }

            val pesan = json.optString("message").ifBlank { "Password berhasil direset" }
            mainHandler.post { onSukses(pesan) }
        }
    }

    fun logoutBersih() {
        val token = tokenAktif()
        prefs?.edit()?.clear()?.commit()
        if (token.isNotBlank()) {
            executor.execute {
                val payload = JSONObject().apply { put("token", token) }
                postJson("/auth/logout", payload, sessionToken = token)
            }
        }
    }

    private fun parseErrorMessage(rawResponse: String, httpCode: Int, fallback: String): String {
        val json = runCatching { JSONObject(rawResponse) }.getOrNull()
        val msg = json?.optString("error").orEmpty().ifBlank { json?.optString("message").orEmpty() }
        return when {
            msg.isNotBlank() -> msg
            httpCode > 0 -> "$fallback (HTTP $httpCode)"
            else -> fallback
        }
    }

    private fun postJson(
        path: String,
        payload: JSONObject,
        sessionToken: String = ""
    ): Triple<Boolean, String, Int> {
        val targetBase = targetBaseUrl()
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        val bodyStr = payload.toString()
        var conn: HttpURLConnection? = null

        return try {
            val url = URL(targetBase + cleanPath)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                WorkerApiAuth.applyHeaders(this, includeJsonContentType = true, source = "android-eparkir")
                if (sessionToken.isNotBlank()) {
                    setRequestProperty("X-Session-Token", sessionToken)
                }
            }

            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyStr)
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()

            Triple(code in 200..299, text, code)
        } catch (e: Exception) {
            Triple(false, "$targetBase: ${e.localizedMessage ?: e.message ?: "Koneksi gagal"}", -1)
        } finally {
            conn?.disconnect()
        }
    }
}
