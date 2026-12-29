package id.eparkir.rayns.data.payment

import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.data.auth.UploadFotoResult
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.storage.FotoType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

sealed class PaymentSyncResult {
    data class Success(val config: PaymentMethodConfig) : PaymentSyncResult()
    data class Conflict(val current: PaymentMethodConfig, val message: String) : PaymentSyncResult()
    data class Error(val message: String, val code: Int = -1) : PaymentSyncResult()
}

class PaymentApiClient(
    private val baseUrl: String = WorkerApiConfig.BASE_URL,
    private val sessionStore: AuthSessionStore
) {
    private val cleanBaseUrl: String
        get() = WorkerApiConfig.resolveBaseUrl(baseUrl)

    private fun activeToken(): String =
        if (sessionStore.isTokenExpired()) "" else sessionStore.getToken().trim()

    private fun openConn(path: String, method: String, jsonBody: Boolean): HttpURLConnection {
        val token = activeToken()
        return (URL(WorkerApiConfig.endpoint(path, cleanBaseUrl)).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
            WorkerApiAuth.applyHeaders(
                conn = this,
                includeJsonContentType = jsonBody,
                source = "eparkir-payments",
                bearerToken = token.ifBlank { null },
                sessionToken = token.ifBlank { null }
            )
        }
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        return stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
    }

    suspend fun fetch(userId: String): PaymentSyncResult = withContext(Dispatchers.IO) {
        val uid = userId.trim()
        if (uid.isBlank()) return@withContext PaymentSyncResult.Error("UID user kosong")
        val encodedUid = URLEncoder.encode(uid, Charsets.UTF_8.name())
        val conn = openConn("${WorkerApiConfig.PAYMENTS_PATH}?uid=$encodedUid", "GET", jsonBody = false)
        try {
            val code = conn.responseCode
            val json = runCatching { JSONObject(readBody(conn)) }.getOrNull()
            if (code !in 200..299 || json?.optBoolean("ok") != true) {
                return@withContext PaymentSyncResult.Error(
                    json?.optString("error").orEmpty().ifBlank { "HTTP $code" },
                    code
                )
            }
            val item = json.optJSONObject("item")
                ?: return@withContext PaymentSyncResult.Error("Item pembayaran kosong", code)
            PaymentSyncResult.Success(PaymentMethodConfig.fromJson(item, uid))
        } catch (e: Exception) {
            PaymentSyncResult.Error(e.message ?: "Gagal memuat pengaturan pembayaran")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun save(config: PaymentMethodConfig): PaymentSyncResult = withContext(Dispatchers.IO) {
        val uid = config.userId.trim()
        if (uid.isBlank()) return@withContext PaymentSyncResult.Error("UID user kosong")
        val payload = config.toJson().apply {
            put("uid", uid)
            put("expected_version", config.version)
        }
        val bytes = payload.toString().toByteArray(Charsets.UTF_8)
        val conn = openConn(WorkerApiConfig.PAYMENTS_PATH, "POST", jsonBody = true).apply {
            doOutput = true
            setFixedLengthStreamingMode(bytes.size)
        }
        try {
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            val json = runCatching { JSONObject(readBody(conn)) }.getOrNull()

            if (code == 409) {
                val curObj = json?.optJSONObject("current")
                val current = curObj?.let { PaymentMethodConfig.fromJson(it, uid) }
                    ?: PaymentMethodConfig.empty(uid)
                return@withContext PaymentSyncResult.Conflict(
                    current = current,
                    message = json?.optString("error").orEmpty().ifBlank { "VERSION_CONFLICT" }
                )
            }
            if (code !in 200..299 || json?.optBoolean("ok") != true) {
                return@withContext PaymentSyncResult.Error(
                    json?.optString("error").orEmpty().ifBlank { "HTTP $code" },
                    code
                )
            }
            val item = json.optJSONObject("item")
                ?: return@withContext PaymentSyncResult.Error("Item pembayaran kosong", code)
            PaymentSyncResult.Success(PaymentMethodConfig.fromJson(item, uid))
        } catch (e: Exception) {
            PaymentSyncResult.Error(e.message ?: "Gagal menyimpan pengaturan pembayaran")
        } finally {
            conn.disconnect()
        }
    }

    suspend fun uploadQrisImage(
        userId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): UploadFotoResult = withContext(Dispatchers.IO) {
        val uid = userId.trim()
        if (uid.isBlank()) return@withContext UploadFotoResult(ok = false, error = "UID user kosong")
        val token = activeToken()
        val res = FotoStorageClient.uploadBytes(
            bytes = bytes,
            type = FotoType.QRIS,
            fileName = fileName,
            mimeType = mimeType,
            useUniqueFileName = true,
            lokasiKey = uid,
            bearerToken = token.ifBlank { null },
            sessionToken = token.ifBlank { null },
            baseUrlOverride = cleanBaseUrl
        )
        UploadFotoResult(
            ok = res.ok,
            url = res.url,
            fileId = res.fileId,
            name = res.fileName,
            error = res.error
        )
    }
}
