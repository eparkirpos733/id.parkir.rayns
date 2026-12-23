package id.eparkir.rayns.keluar.config

import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

class D1ApiClient(
    private val baseUrl: String = DEFAULT_BASE_URL
) {
    companion object {
        const val DEFAULT_BASE_URL = "https://db.eparkir.my.id"
        const val FALLBACK_BASE_URL = "https://eparkir-db-api.riyansetiawan1991.workers.dev"
    }

    private val executor = Executors.newSingleThreadExecutor()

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
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val body = mapOf(
            "id" to id.trim(),
            "kode_tiket" to kodeTiket.trim(),
            "lokasi_key" to lokasiKey.trim().ifBlank { "default" }
        )
        postJson("/payments/transactions/delete", body, onComplete)
    }

    private fun postJson(
        path: String,
        payload: Map<String, Any?>,
        onComplete: ((Boolean, String) -> Unit)?
    ) {
        executor.execute {
            val urls = listOf(baseUrl, FALLBACK_BASE_URL)
                .map { it.trim().trimEnd('/') }
                .filter { it.isNotEmpty() }
                .distinct()

            val jsonBody = JSONObject().apply {
                payload.forEach { (k, v) ->
                    put(k, v ?: JSONObject.NULL)
                }
            }.toString()

            var lastError = "Gagal menghubungi Worker D1"

            for (targetBase in urls) {
                var conn: HttpURLConnection? = null
                try {
                    val url = URL(targetBase + path)
                    conn = (url.openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 10_000
                        readTimeout = 10_000
                        doOutput = true
                        setRequestProperty("Content-Type", "application/json; charset=utf-8")
                        setRequestProperty("Accept", "application/json")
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
                        onComplete?.invoke(true, respText)
                        return@execute
                    }

                    lastError = "HTTP $code ($targetBase): $respText"
                    if (code !in listOf(502, 503, 504)) {
                        break
                    }
                } catch (e: Exception) {
                    lastError = "$targetBase: ${e.localizedMessage ?: e.message ?: "koneksi gagal"}"
                } finally {
                    conn?.disconnect()
                }
            }

            onComplete?.invoke(false, lastError)
        }
    }
}
