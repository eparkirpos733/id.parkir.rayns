package id.eparkir.rayns.data.template

import android.content.Context
import android.net.Uri
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject

data class UploadedTemplateLogo(
    val url: String,
    val fileId: String
)

class EntryTemplateLogoUploader(
    private val context: Context,
    private val sessionStore: AuthSessionStore,
    private val client: OkHttpClient = OkHttpClient()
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

                val body = MultipartBody.Builder()
                    .setType(MultipartBody.FORM)
                    .addFormDataPart("scope", "template")
                    .addFormDataPart("lokasi_key", scopeKey.ifBlank { "GLOBAL" })
                    .addFormDataPart("useUniqueFileName", "true")
                    .addFormDataPart(
                        "file",
                        fileName,
                        bytes.toRequestBody(mime.toMediaTypeOrNull())
                    )
                    .build()

                val reqBuilder = Request.Builder()
                    .url("${WorkerApiConfig.BASE_URL.trimEnd('/')}/api/upload-foto")
                    .post(body)

                val token = sessionStore.getToken().orEmpty()
                if (token.isNotBlank()) {
                    reqBuilder.header("Authorization", "Bearer $token")
                    reqBuilder.header("X-Session-Token", token)
                }

                client.newCall(reqBuilder.build()).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    val json = runCatching { JSONObject(raw) }.getOrNull()
                    if (!resp.isSuccessful || json?.optBoolean("ok") != true) {
                        val errMsg = json?.optString("error").orEmpty().ifBlank {
                            "Upload logo gagal (HTTP ${resp.code})"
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
}
