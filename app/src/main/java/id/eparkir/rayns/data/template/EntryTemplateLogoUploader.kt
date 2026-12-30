package id.eparkir.rayns.data.template

import android.content.Context
import android.net.Uri
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.DataOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class UploadedTemplateLogo(
    val url: String,
    val fileId: String
)

class EntryTemplateLogoUploader(
    private val context: Context,
    private val sessionStore: AuthSessionStore
) {
    suspend fun upload(uri: Uri, scopeKey: String): Result<UploadedTemplateLogo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val mime = resolver.getType(uri) ?: "image/png"
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Gagal membaca file gambar")
                require(bytes.isNotEmpty()) { "File gambar kosong" }

                val ext = when {
                    mime.contains("jpeg") || mime.contains("jpg") -> "jpg"
                    mime.contains("webp") -> "webp"
                    else -> "png"
                }
                val fileName = "tpl_logo_${System.currentTimeMillis()}.$ext"
                val boundary = "----EParkirBoundary${System.currentTimeMillis()}"
                val lineEnd = "\r\n"
                val twoHyphens = "--"

                val endpoint = "${WorkerApiConfig.BASE_URL.trimEnd('/')}/api/upload-foto"
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doInput = true
                    doOutput = true
                    useCaches = false
                    connectTimeout = 20000
                    readTimeout = 30000
                    setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                    val token = sessionStore.getToken().orEmpty()
                    if (token.isNotBlank()) {
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("X-Session-Token", token)
                    }
                }

                DataOutputStream(conn.outputStream).use { out ->
                    fun writeTextPart(name: String, value: String) {
                        out.writeBytes("$twoHyphens$boundary$lineEnd")
                        out.writeBytes("Content-Disposition: form-data; name=\"$name\"$lineEnd$lineEnd")
                        out.writeBytes("$value$lineEnd")
                    }

                    writeTextPart("scope", "template")
                    writeTextPart("lokasi_key", scopeKey.ifBlank { "GLOBAL" })
                    writeTextPart("useUniqueFileName", "true")

                    out.writeBytes("$twoHyphens$boundary$lineEnd")
                    out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"$fileName\"$lineEnd")
                    out.writeBytes("Content-Type: $mime$lineEnd$lineEnd")
                    out.write(bytes)
                    out.writeBytes(lineEnd)
                    out.writeBytes("$twoHyphens$boundary$twoHyphens$lineEnd")
                    out.flush()
                }

                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                conn.disconnect()

                val json = runCatching { JSONObject(raw) }.getOrNull()
                if (code !in 200..299 || json?.optBoolean("ok") != true) {
                    val errMsg = json?.optString("error").orEmpty().ifBlank {
                        "Upload logo gagal (HTTP $code)"
                    }
                    error(errMsg)
                }

                UploadedTemplateLogo(
                    url = json.optString("url").trim(),
                    fileId = json.optString("fileId").trim()
                )
            }
        }
}
