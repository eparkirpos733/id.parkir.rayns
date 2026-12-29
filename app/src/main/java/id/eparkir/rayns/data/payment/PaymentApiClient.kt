package id.eparkir.rayns.data.payment

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL

sealed class PaymentSyncResult {
    data class Success(val config: PaymentMethodConfig) : PaymentSyncResult()
    data class Conflict(val current: PaymentMethodConfig, val message: String) : PaymentSyncResult()
    data class Error(val message: String, val code: Int = -1) : PaymentSyncResult()
}

data class QrisUploadResult(
    val ok: Boolean,
    val url: String = "",
    val fileId: String = "",
    val error: String = ""
)

class PaymentApiClient(
    private val baseUrl: String,
    private val tokenProvider: () -> String
) {
    private fun normalizedBase(): String = baseUrl.trim().trimEnd('/')

    private fun openConn(path: String, method: String, contentType: String): HttpURLConnection {
        val conn = URL("${normalizedBase()}$path").openConnection() as HttpURLConnection
        conn.requestMethod = method
        conn.connectTimeout = 15_000
        conn.readTimeout = 20_000
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty("Content-Type", contentType)
        val token = tokenProvider().trim()
        if (token.isNotEmpty()) {
            conn.setRequestProperty("Authorization", "Bearer $token")
            conn.setRequestProperty("X-Session-Token", token)
        }
        return conn
    }

    suspend fun fetch(userId: String): PaymentSyncResult = withContext(Dispatchers.IO) {
        runCatching {
            val conn = openConn("/api/payments?uid=${userId.trim()}", "GET", "application/json")
            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (code !in 200..299 || json?.optBoolean("ok") != true) {
                return@withContext PaymentSyncResult.Error(
                    json?.optString("error").orEmpty().ifBlank { "HTTP $code" },
                    code
                )
            }
            val item = json.optJSONObject("item") ?: return@withContext PaymentSyncResult.Error("Item kosong", code)
            PaymentSyncResult.Success(PaymentMethodConfig.fromJson(item, userId))
        }.getOrElse { PaymentSyncResult.Error(it.message ?: "Gagal memuat pengaturan pembayaran") }
    }

    suspend fun save(config: PaymentMethodConfig): PaymentSyncResult = withContext(Dispatchers.IO) {
        runCatching {
            val payload = config.toJson().apply {
                put("uid", config.userId)
                put("expected_version", config.version)
            }
            val conn = openConn("/api/payments", "POST", "application/json; charset=utf-8")
            conn.doOutput = true
            conn.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()

            if (code == 409) {
                val curObj = json?.optJSONObject("current")
                val current = curObj?.let { PaymentMethodConfig.fromJson(it, config.userId) }
                    ?: PaymentMethodConfig.empty(config.userId)
                return@withContext PaymentSyncResult.Conflict(current, "Konflik versi di server")
            }
            if (code !in 200..299 || json?.optBoolean("ok") != true) {
                return@withContext PaymentSyncResult.Error(
                    json?.optString("error").orEmpty().ifBlank { "HTTP $code" },
                    code
                )
            }
            val item = json.optJSONObject("item") ?: return@withContext PaymentSyncResult.Error("Item kosong", code)
            PaymentSyncResult.Success(PaymentMethodConfig.fromJson(item, config.userId))
        }.getOrElse { PaymentSyncResult.Error(it.message ?: "Gagal menyimpan pengaturan pembayaran") }
    }

    suspend fun uploadQrisImage(
        userId: String,
        fileName: String,
        mimeType: String,
        bytes: ByteArray
    ): QrisUploadResult = withContext(Dispatchers.IO) {
        runCatching {
            val boundary = "----EParkirBoundary${System.currentTimeMillis()}"
            val conn = openConn("/api/upload-foto", "POST", "multipart/form-data; boundary=$boundary")
            conn.doOutput = true

            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(name: String, value: String) {
                    out.writeBytes("--$boundary\r\n")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"\r\n\r\n")
                    out.writeBytes("$value\r\n")
                }
                writeField("scope", "qris")
                writeField("folder", "/eparkir/qris/${userId.trim()}")
                writeField("useUniqueFileName", "true")

                out.writeBytes("--$boundary\r\n")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"\r\n")
                out.writeBytes("Content-Type: $mimeType\r\n\r\n")
                out.write(bytes)
                out.writeBytes("\r\n--$boundary--\r\n")
                out.flush()
            }

            val code = conn.responseCode
            val raw = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            val json = runCatching { JSONObject(raw) }.getOrNull()
            if (code !in 200..299 || json?.optBoolean("ok") != true) {
                return@withContext QrisUploadResult(
                    ok = false,
                    error = json?.optString("error").orEmpty().ifBlank { "Upload gagal ($code)" }
                )
            }
            QrisUploadResult(
                ok = true,
                url = json.optString("url", ""),
                fileId = json.optString("fileId", "")
            )
        }.getOrElse { QrisUploadResult(ok = false, error = it.message ?: "Upload gagal") }
    }
}
