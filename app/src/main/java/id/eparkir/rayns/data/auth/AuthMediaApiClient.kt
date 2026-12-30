package id.eparkir.rayns.data.auth

import android.os.Build
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

class AuthMediaApiClient(
    private val baseUrl: String = WorkerApiConfig.BASE_URL,
    private val sessionStore: AuthSessionStore? = null
) {

    private val cleanBaseUrl: String
        get() = WorkerApiConfig.resolveBaseUrl(baseUrl)

    suspend fun register(
        email: String,
        password: String,
        username: String = "",
        fullName: String = "",
        phone: String = "",
        nik: String = "",
        deviceHash: String = ""
    ): AuthResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("email", email.trim().lowercase())
            put("password", password)
            put("username", username.trim().lowercase())
            put("full_name", fullName.trim())
            put("phone", phone.trim())
            put("nik", nik.trim())
            put("device_manufacture", Build.MANUFACTURER.orEmpty())
            put("device_model", Build.MODEL.orEmpty())
            if (deviceHash.isNotBlank()) put("device_hash", deviceHash.trim())
        }
        val (code, raw) = postJson(WorkerApiConfig.AUTH_REGISTER_PATH, payload.toString(), includeSession = false)
        parseAuthResponse(code, raw, saveToStore = false)
    }

    suspend fun login(
        identifier: String,
        password: String,
        deviceHash: String = "",
        deviceLabel: String = "",
        lat: Double? = null,
        lng: Double? = null,
        accuracyM: Float? = null
    ): AuthResult = withContext(Dispatchers.IO) {
        val resolvedLabel = deviceLabel.ifBlank {
            "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}".trim().ifBlank { "Perangkat Android" }
        }
        val payload = JSONObject().apply {
            put("identifier", identifier.trim().lowercase())
            put("password", password)
            put("device_hash", deviceHash.trim())
            put("device_label", resolvedLabel)
            putLocationFields(lat, lng, accuracyM)
        }
        val (code, raw) = postJson(WorkerApiConfig.AUTH_LOGIN_PATH, payload.toString(), includeSession = false)
        parseAuthResponse(code, raw, saveToStore = true)
    }

    suspend fun loginWithGoogle(
        idToken: String,
        deviceHash: String = "",
        deviceLabel: String = "",
        lat: Double? = null,
        lng: Double? = null,
        accuracyM: Float? = null
    ): AuthResult = withContext(Dispatchers.IO) {
        if (idToken.isBlank()) {
            return@withContext AuthResult(ok = false, error = "Google ID token kosong")
        }
        val resolvedLabel = deviceLabel.ifBlank {
            "${Build.MANUFACTURER.orEmpty()} ${Build.MODEL.orEmpty()}".trim().ifBlank { "Perangkat Android" }
        }
        val payload = JSONObject().apply {
            put("id_token", idToken.trim())
            put("device_hash", deviceHash.trim())
            put("device_label", resolvedLabel)
            put("device_manufacture", Build.MANUFACTURER.orEmpty())
            put("device_model", Build.MODEL.orEmpty())
            putLocationFields(lat, lng, accuracyM)
        }
        val (code, raw) = postJson(WorkerApiConfig.AUTH_GOOGLE_PATH, payload.toString(), includeSession = false)
        parseAuthResponse(code, raw, saveToStore = true)
    }

    private fun JSONObject.putLocationFields(lat: Double?, lng: Double?, accuracyM: Float?) {
        if (lat != null && lng != null && lat.isFinite() && lng.isFinite()) {
            put("lat", lat)
            put("lng", lng)
            if (accuracyM != null && accuracyM.isFinite() && accuracyM >= 0f) {
                put("accuracy_m", accuracyM.toDouble())
            }
        }
    }

    suspend fun forgotPassword(identifier: String): AuthResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("identifier", identifier.trim().lowercase())
        }
        val (code, raw) = postJson(WorkerApiConfig.AUTH_FORGOT_PASSWORD_PATH, payload.toString(), includeSession = false)
        parseMessageResponse(code, raw)
    }

    suspend fun resetPassword(
        identifier: String,
        resetToken: String,
        newPassword: String
    ): AuthResult = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("identifier", identifier.trim().lowercase())
            put("reset_token", resetToken.trim())
            put("new_password", newPassword)
        }
        val (code, raw) = postJson(WorkerApiConfig.AUTH_RESET_PASSWORD_PATH, payload.toString(), includeSession = false)
        val res = parseMessageResponse(code, raw)
        if (res.ok) sessionStore?.clear()
        res
    }

    suspend fun logout(): AuthResult = withContext(Dispatchers.IO) {
        val token = activeSessionToken()
        val payload = JSONObject().apply {
            if (token.isNotBlank()) put("token", token)
        }
        val (code, raw) = postJson(WorkerApiConfig.AUTH_LOGOUT_PATH, payload.toString(), includeSession = true)
        sessionStore?.clear()
        parseMessageResponse(code, raw)
    }

    suspend fun getProfile(uid: String = "", email: String = ""): AuthResult = withContext(Dispatchers.IO) {
        val query = buildList {
            if (uid.isNotBlank()) add("uid=${encode(uid.trim())}")
            if (email.isNotBlank()) add("email=${encode(email.trim().lowercase())}")
        }.joinToString("&")
        val path = if (query.isBlank()) WorkerApiConfig.PROFILE_PATH else "${WorkerApiConfig.PROFILE_PATH}?$query"
        val (code, raw) = getJson(path)
        parseAuthResponse(code, raw, saveToStore = false)
    }

    suspend fun getLicenseStatus(): LicenseStatusResult = withContext(Dispatchers.IO) {
        val (code, raw) = getJson(WorkerApiConfig.LICENSE_STATUS_PATH)
        val json = runCatching { JSONObject(raw) }.getOrNull()
        if (json == null) {
            return@withContext LicenseStatusResult(
                ok = false,
                error = "Gagal memuat status lisensi (HTTP $code)"
            )
        }

        val popupObj = json.optJSONObject("popup")
        val paymentObj = json.optJSONObject("payment_info") ?: json.optJSONObject("billing")

        val popup = LicensePopupInfo(
            title = popupObj?.optString("title").orEmpty().ifBlank { "Lisensi E-Parkir Terkunci" },
            message = popupObj?.optString("message").orEmpty().ifBlank {
                json.optString("error").orEmpty().ifBlank {
                    "Silakan selesaikan pembayaran lalu hubungi admin untuk aktivasi ulang."
                }
            }
        )

        val paymentInfo = LicensePaymentInfo(
            bankName = paymentObj?.optString("bank_name").orEmpty(),
            accountNumber = paymentObj?.optString("account_number").orEmpty(),
            accountName = paymentObj?.optString("account_name").orEmpty(),
            whatsappAdmin = paymentObj?.optString("whatsapp_admin").orEmpty(),
            qrisImageUrl = paymentObj?.optString("qris_image_url").orEmpty(),
            supportEmail = paymentObj?.optString("support_email").orEmpty()
        )

        val codeStr = json.optString("code", "")
        val locked = json.optBoolean("locked", false) ||
            json.optBoolean("effective_locked", false) ||
            codeStr.equals("LICENSE_LOCKED", ignoreCase = true) ||
            code == 403

        val ok = (code in 200..299 || code == 403) &&
            (json.optBoolean("ok", false) || locked)

        LicenseStatusResult(
            ok = ok,
            locked = locked,
            planType = json.optString("plan_type", "TRIAL"),
            status = json.optString("license_status", json.optString("status", "ACTIVE")),
            reason = json.optString("effective_reason", json.optString("reason", "")),
            quotaBalance = json.optInt("quota_balance", 0),
            trialEndsAt = json.optLong("trial_ends_at", 0L),
            proExpiresAt = json.optLong("pro_expires_at", 0L),
            popup = popup,
            paymentInfo = paymentInfo,
            error = if (ok) "" else json.optString("error").orEmpty().ifBlank { "HTTP $code" }
        )
    }

    suspend fun updateProfile(
        uid: String,
        email: String,
        fullName: String,
        phone: String,
        username: String,
        nik: String,
        fotoProfilUrl: String = "",
        fotoProfilFileId: String = ""
    ): AuthResult = withContext(Dispatchers.IO) {
        val cleanFotoUrl = fotoProfilUrl.trim()
        val cleanFileId = if (cleanFotoUrl.isBlank()) "" else fotoProfilFileId.trim()
        val payload = JSONObject().apply {
            if (uid.isNotBlank()) put("uid", uid.trim())
            if (email.isNotBlank()) put("email", email.trim().lowercase())
            put("full_name", fullName.trim())
            put("phone", phone.trim())
            put("username", username.trim().lowercase())
            put("nik", nik.trim())
            put("foto_profil_url", cleanFotoUrl)
            put("foto_profil_file_id", cleanFileId)
        }
        val (code, raw) = postJson(WorkerApiConfig.PROFILE_PATH, payload.toString(), includeSession = true)
        val res = parseAuthResponse(code, raw, saveToStore = false)
        if (res.ok) {
            sessionStore?.updateFotoProfil(cleanFotoUrl)
        }
        res
    }

    suspend fun uploadFoto(
        file: File,
        mimeType: String = "image/jpeg",
        scope: String = "masuk",
        lokasiKey: String = "default",
        folder: String = "",
        useUniqueFileName: Boolean = false
    ): UploadFotoResult = withContext(Dispatchers.IO) {
        if (!file.exists() || file.length() <= 0L) {
            return@withContext UploadFotoResult(ok = false, error = "File foto tidak ditemukan atau kosong")
        }
        val boundary = "----EParkirBoundary${UUID.randomUUID()}"
        val url = URL(WorkerApiConfig.endpoint(WorkerApiConfig.UPLOAD_PATH, cleanBaseUrl))
        val conn = (url.openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 20_000
            readTimeout = 30_000
            setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            applyUploadHeaders(this, source = "android_${scope.ifBlank { "media" }}")
        }

        try {
            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(name: String, value: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                    out.writeBytes("$value\r\n")
                }

                writeField("scope", scope)
                writeField("lokasi_key", lokasiKey)
                if (folder.isNotBlank()) writeField("folder", folder)
                writeField("fileName", file.name)
                writeField("useUniqueFileName", useUniqueFileName.toString())

                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"${file.name}\"\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")
                file.inputStream().use { input ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                }
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }

            val code = conn.responseCode
            val raw = readResponseBody(conn)
            val json = runCatching { JSONObject(raw) }.getOrNull()
            val ok = code in 200..299 && (json?.optBoolean("ok", false) == true)
            if (!ok) {
                return@withContext UploadFotoResult(
                    ok = false,
                    error = json?.optString("error").orEmpty().ifBlank { "Upload gagal (HTTP $code)" }
                )
            }
            UploadFotoResult(
                ok = true,
                url = json?.optString("url").orEmpty(),
                fileId = json?.optString("fileId").orEmpty(),
                name = json?.optString("name").orEmpty(),
                folder = json?.optString("folder").orEmpty()
            )
        } catch (e: Exception) {
            UploadFotoResult(ok = false, error = e.message ?: "Kesalahan jaringan saat upload")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun deleteFoto(fileId: String): Boolean = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply { put("fileId", fileId.trim()) }
        val (code, raw) = postJson(WorkerApiConfig.DELETE_PHOTO_PATH, payload.toString(), includeSession = true)
        val json = runCatching { JSONObject(raw) }.getOrNull()
        code in 200..299 && (json?.optBoolean("ok", false) == true)
    }

    private fun activeSessionToken(): String {
        val store = sessionStore ?: return ""
        if (store.isTokenExpired()) return ""
        return store.getToken().trim()
    }

    private fun applyCommonHeaders(conn: HttpURLConnection, includeSession: Boolean) {
        val token = if (includeSession) activeSessionToken() else ""
        WorkerApiAuth.applyHeaders(
            conn = conn,
            includeJsonContentType = false,
            source = "eparkir-android-kotlin",
            bearerToken = token.ifBlank { null },
            sessionToken = token.ifBlank { null }
        )
    }

    private fun applyUploadHeaders(conn: HttpURLConnection, source: String) {
        val token = activeSessionToken()
        WorkerApiAuth.applyUploadHeaders(
            conn = conn,
            source = source,
            bearerToken = token.ifBlank { null },
            sessionToken = token.ifBlank { null }
        )
    }

    private fun getJson(path: String): Pair<Int, String> {
        val conn = (URL(WorkerApiConfig.endpoint(path, cleanBaseUrl)).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 20_000
            applyCommonHeaders(this, includeSession = true)
        }
        return try {
            conn.responseCode to readResponseBody(conn)
        } finally {
            conn.disconnect()
        }
    }

    private fun postJson(path: String, jsonBody: String, includeSession: Boolean): Pair<Int, String> {
        val bytes = jsonBody.toByteArray(Charsets.UTF_8)
        val conn = (URL(WorkerApiConfig.endpoint(path, cleanBaseUrl)).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = 20_000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            applyCommonHeaders(this, includeSession = includeSession)
        }
        return try {
            conn.outputStream.use { it.write(bytes) }
            conn.responseCode to readResponseBody(conn)
        } finally {
            conn.disconnect()
        }
    }

    private fun readResponseBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    private fun parseAuthResponse(code: Int, raw: String, saveToStore: Boolean): AuthResult {
        val json = runCatching { JSONObject(raw) }.getOrNull()
        val ok = code in 200..299 && (json?.optBoolean("ok", false) == true)
        if (!ok) {
            return AuthResult(
                ok = false,
                error = json?.optString("error").orEmpty().ifBlank { "Request gagal (HTTP $code)" }
            )
        }
        val token = json?.optString("token").orEmpty()
        val expiresAt = json?.optLong("expires_at", 0L) ?: 0L
        val u = json?.optJSONObject("user")
        val user = u?.let {
            val lastLat = if (it.has("last_lat") && !it.isNull("last_lat")) it.optDouble("last_lat") else null
            val lastLng = if (it.has("last_lng") && !it.isNull("last_lng")) it.optDouble("last_lng") else null
            val lastAcc = if (it.has("last_accuracy_m") && !it.isNull("last_accuracy_m")) {
                it.optDouble("last_accuracy_m").toFloat()
            } else {
                null
            }
            AuthUser(
                id = it.optLong("id", 0L),
                uid = it.optString("uid", it.optLong("id", 0L).toString()),
                email = it.optString("email", ""),
                username = it.optString("username", ""),
                fullName = it.optString("full_name", ""),
                phone = it.optString("phone", ""),
                nik = it.optString("nik", ""),
                role = it.optString("role", "operator").ifBlank { "operator" },
                fotoProfilUrl = it.optString("foto_profil_url", ""),
                lastLat = lastLat,
                lastLng = lastLng,
                lastAccuracyM = lastAcc
            )
        }
        if (saveToStore && token.isNotBlank() && user != null) {
            sessionStore?.saveSession(token, expiresAt, user)
        }
        return AuthResult(
            ok = true,
            token = token,
            expiresAt = expiresAt,
            user = user,
            message = json?.optString("message").orEmpty()
        )
    }

    private fun parseMessageResponse(code: Int, raw: String): AuthResult {
        val json = runCatching { JSONObject(raw) }.getOrNull()
        val ok = code in 200..299 && (json?.optBoolean("ok", false) == true)
        return AuthResult(
            ok = ok,
            message = json?.optString("message").orEmpty(),
            error = if (ok) "" else json?.optString("error").orEmpty().ifBlank { "Request gagal (HTTP $code)" }
        )
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())
}
