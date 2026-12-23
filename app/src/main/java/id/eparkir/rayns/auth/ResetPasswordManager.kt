package id.eparkir.rayns.auth

import android.util.Patterns
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class ResetPasswordManager(
    private val baseUrl: String = WorkerApiConfig.BASE_URL
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    fun kirimResetPassword(
        email: String,
        onSukses: (emailTujuan: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val emailBersih = email.trim().lowercase()
        if (emailBersih.isEmpty()) {
            onGagal("Masukkan email akun untuk reset password")
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(emailBersih).matches()) {
            onGagal("Format email tidak valid")
            return
        }

        kirimResetPasswordIdentitas(
            identitas = emailBersih,
            onSukses = onSukses,
            onGagal = onGagal
        )
    }

    fun kirimResetPasswordIdentitas(
        identitas: String,
        onSukses: (emailTujuan: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val identitasBersih = identitas.trim()
        if (identitasBersih.isEmpty()) {
            onGagal("Masukkan Email, Username, atau NIK akun terdaftar")
            return
        }

        scope.launch {
            val hasil = withContext(Dispatchers.IO) {
                kirimPostKeResetApi(identitasBersih)
            }
            if (hasil.first) {
                onSukses(hasil.second.first)
            } else {
                onGagal(hasil.second.second)
            }
        }
    }

    private fun kirimPostKeResetApi(identitas: String): Pair<Boolean, Pair<String, String>> {
        var connection: HttpURLConnection? = null
        val targetEndpoint = WorkerApiConfig.resolveBaseUrl(baseUrl) + "/auth/reset-password"
        return try {
            val payload = JSONObject()
                .put("mode", "request_link")
                .put("identifier", identitas.lowercase())
                .toString()

            val url = URL(targetEndpoint)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                WorkerApiAuth.applyHeaders(
                    this,
                    includeJsonContentType = true,
                    source = "android-eparkir"
                )
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responText = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty().trim()

            if (responText.isEmpty()) {
                return Pair(false, Pair(identitas, "Respons kosong dari server (HTTP $code)"))
            }

            val json = JSONObject(responText)
            val sukses = json.optBoolean("ok", json.optBoolean("success", code in 200..299))
            val emailTujuan = json.optString("email", identitas).ifBlank { identitas }
            val pesan = json.optString(
                "message",
                json.optString(
                    "error",
                    if (sukses) {
                        "Tautan reset password berhasil dikirim"
                    } else {
                        "Gagal mengirim email reset password"
                    }
                )
            )
            Pair(sukses, Pair(emailTujuan, pesan))
        } catch (e: Exception) {
            Pair(
                false,
                Pair(identitas, e.localizedMessage ?: "Gagal terhubung ke server reset password")
            )
        } finally {
            connection?.disconnect()
        }
    }
}
