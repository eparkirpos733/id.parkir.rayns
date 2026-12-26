package id.eparkir.rayns.keluar.config

import android.os.Handler
import android.os.Looper
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class D1ApiClient(
    private val baseUrl: String = WorkerApiConfig.BASE_URL
) {
    private val executor = Executors.newSingleThreadExecutor()
    private val mainHandler = Handler(Looper.getMainLooper())

    fun shutdown() {
        if (!executor.isShutdown) {
            executor.shutdownNow()
        }
    }

    // ========================
    // AUTH (ONE-DOOR D1)
    // ========================
    fun register(
        fullName: String,
        phone: String,
        nik: String,
        username: String,
        email: String,
        password: String,
        deviceManufacture: String = "",
        deviceModel: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val body = mapOf<String, Any?>(
            "full_name" to fullName.trim(),
            "phone" to phone.trim(),
            "nik" to nik.trim(),
            "username" to username.trim().lowercase(),
            "email" to email.trim().lowercase(),
            "password" to password,
            "device_manufacture" to deviceManufacture.trim(),
            "device_model" to deviceModel.trim()
        )
        postJson("/auth/register", body, onComplete)
    }

    fun login(
        identifier: String,
        password: String,
        deviceHash: String = "",
        deviceLabel: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val body = mapOf<String, Any?>(
            "identifier" to identifier.trim(),
            "password" to password,
            "device_hash" to deviceHash.trim(),
            "device_label" to deviceLabel.trim()
        )
        postJson("/auth/login", body, onComplete)
    }

    fun resetPassword(
        identifier: String,
        newPassword: String,
        resetToken: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val body = mutableMapOf<String, Any?>(
            "identifier" to identifier.trim(),
            "new_password" to newPassword
        )
        if (resetToken.isNotBlank()) body["reset_token"] = resetToken.trim()
        postJson("/auth/reset-password", body, onComplete)
    }

    fun logout(
        token: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val body = mutableMapOf<String, Any?>()
        if (token.isNotBlank()) body["token"] = token.trim()
        postJson("/auth/logout", body, onComplete)
    }

    // ========================
    // PROFILE
    // ========================
    fun getProfile(
        uid: String = "",
        email: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val query = buildQuery(
            "uid" to uid.trim(),
            "email" to email.trim().lowercase()
        )
        getJson("/api/profile$query", onComplete)
    }

    fun updateProfile(
        payload: Map<String, Any?>,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        postJson("/api/profile", payload, onComplete)
    }

    // ========================
    // ENTRIES, PAYMENTS & TEMPLATES
    // ========================
    fun getTemplates(
        lokasiKey: String = "default",
        userKey: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val query = buildQuery(
            "lokasi_key" to lokasiKey.trim().ifBlank { "default" },
            "user_key" to userKey.trim()
        )
        getJson("/templates$query", onComplete)
    }

    fun getActiveEntries(
        lokasiKey: String = "",
        operatorUid: String = "",
        operatorEmail: String = "",
        limit: Int = 100,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val query = buildQuery(
            "lokasi_key" to lokasiKey.trim(),
            "operator_uid" to operatorUid.trim(),
            "operator_email" to operatorEmail.trim(),
            "limit" to limit.coerceIn(1, 300).toString()
        )
        getJson("/entries/active$query", onComplete)
    }

    fun upsertEntry(
        payload: Map<String, Any?>,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        postJson("/entries/upsert", payload, onComplete)
    }

    fun updateEntry(
        payload: Map<String, Any?>,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        postJson("/entries/update", payload, onComplete)
    }

    fun markEntryPrinted(
        id: String,
        operatorUid: String = "",
        operatorEmail: String = "",
        updatedAt: Long = System.currentTimeMillis(),
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val body = mutableMapOf<String, Any?>(
            "id" to id.trim(),
            "updated_at" to updatedAt
        )
        if (operatorUid.isNotBlank()) body["operator_uid"] = operatorUid.trim()
        if (operatorEmail.isNotBlank()) body["operator_email"] = operatorEmail.trim().lowercase()
        postJson("/entries/printed", body, onComplete)
    }

    fun deleteEntry(
        id: String,
        operatorUid: String = "",
        operatorEmail: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val body = mutableMapOf<String, Any?>("id" to id.trim())
        if (operatorUid.isNotBlank()) body["operator_uid"] = operatorUid.trim()
        if (operatorEmail.isNotBlank()) body["operator_email"] = operatorEmail.trim().lowercase()
        postJson("/entries/delete", body, onComplete)
    }

    fun getPayments(
        lokasiKey: String = "default",
        userKey: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val query = buildQuery(
            "lokasi_key" to lokasiKey.trim().ifBlank { "default" },
            "user_key" to userKey.trim()
        )
        getJson("/payments$query", onComplete)
    }

    fun getPaymentTransactions(
        lokasiKey: String = "default",
        operatorUid: String = "",
        operatorEmail: String = "",
        limit: Int = 50,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val query = buildQuery(
            "lokasi_key" to lokasiKey.trim().ifBlank { "default" },
            "operator_uid" to operatorUid.trim(),
            "operator_email" to operatorEmail.trim(),
            "limit" to limit.coerceIn(1, 200).toString()
        )
        getJson("/payments/transactions$query", onComplete)
    }

    fun upsertTransaksiKeluar(
        payload: Map<String, Any?>,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        postJson("/payments/transactions/upsert", payload, onComplete)
    }

    fun hapusTransaksiKeluar(
        id: String,
        kodeTiket: String = "",
        lokasiKey: String = "default",
        userKey: String = "",
        operatorUid: String = "",
        operatorEmail: String = "",
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val body = mutableMapOf<String, Any?>(
            "id" to id.trim(),
            "kode_tiket" to kodeTiket.trim(),
            "lokasi_key" to lokasiKey.trim().ifBlank { "default" }
        )
        if (userKey.isNotBlank()) body["user_key"] = userKey.trim()
        if (operatorUid.isNotBlank()) body["operator_uid"] = operatorUid.trim()
        if (operatorEmail.isNotBlank()) body["operator_email"] = operatorEmail.trim()
        postJson("/payments/transactions/delete", body, onComplete)
    }

    private fun buildQuery(vararg params: Pair<String, String>): String {
        val parts = params
            .filter { it.second.isNotBlank() }
            .map { (k, v) -> "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}" }
        return if (parts.isEmpty()) "" else "?" + parts.joinToString("&")
    }

    private fun dispatchResult(
        onComplete: ((Boolean, String) -> Unit)?,
        ok: Boolean,
        payload: String
    ) {
        if (onComplete == null) return
        mainHandler.post { onComplete(ok, payload) }
    }

    private fun targetBaseUrl(): String = WorkerApiConfig.resolveBaseUrl(baseUrl)

    private fun getJson(
        pathWithQuery: String,
        onComplete: ((Boolean, String) -> Unit)?
    ) {
        if (executor.isShutdown) {
            dispatchResult(onComplete, false, "Executor sudah ditutup")
            return
        }
        executor.execute {
            val targetBase = targetBaseUrl()
            var conn: HttpURLConnection? = null
            try {
                val cleanPath = if (pathWithQuery.startsWith("/")) pathWithQuery else "/$pathWithQuery"
                val url = URL(targetBase + cleanPath)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    WorkerApiAuth.applyHeaders(
                        this,
                        includeJsonContentType = false,
                        source = "android-eparkir"
                    )
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val respText = stream?.use { s ->
                    BufferedReader(InputStreamReader(s, Charsets.UTF_8)).readText()
                }.orEmpty()

                if (code in 200..299) {
                    dispatchResult(onComplete, true, respText)
                } else {
                    dispatchResult(onComplete, false, "HTTP $code ($targetBase): $respText")
                }
            } catch (e: Exception) {
                dispatchResult(
                    onComplete,
                    false,
                    "$targetBase: ${e.localizedMessage ?: e.message ?: "koneksi gagal"}"
                )
            } finally {
                conn?.disconnect()
            }
        }
    }

    private fun postJson(
        path: String,
        payload: Map<String, Any?>,
        onComplete: ((Boolean, String) -> Unit)?
    ) {
        if (executor.isShutdown) {
            dispatchResult(onComplete, false, "Executor sudah ditutup")
            return
        }
        executor.execute {
            val targetBase = targetBaseUrl()
            val jsonBody = JSONObject().apply {
                payload.forEach { (k, v) -> put(k, v ?: JSONObject.NULL) }
            }.toString()

            var conn: HttpURLConnection? = null
            try {
                val cleanPath = if (path.startsWith("/")) path else "/$path"
                val url = URL(targetBase + cleanPath)
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    doOutput = true
                    WorkerApiAuth.applyHeaders(
                        this,
                        includeJsonContentType = true,
                        source = "android-eparkir"
                    )
                }

                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(jsonBody)
                    writer.flush()
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val respText = stream?.use { s ->
                    BufferedReader(InputStreamReader(s, Charsets.UTF_8)).readText()
                }.orEmpty()

                if (code in 200..299) {
                    dispatchResult(onComplete, true, respText)
                } else {
                    dispatchResult(onComplete, false, "HTTP $code ($targetBase): $respText")
                }
            } catch (e: Exception) {
                dispatchResult(
                    onComplete,
                    false,
                    "$targetBase: ${e.localizedMessage ?: e.message ?: "koneksi gagal"}"
                )
            } finally {
                conn?.disconnect()
            }
        }
    }
}
