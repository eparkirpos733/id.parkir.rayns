package id.eparkir.rayns.tarif.config

import android.content.Context
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class TarifFirebaseStore(
    context: Context
) {

    private val appContext = context.applicationContext
    private val ioExecutor = Executors.newCachedThreadPool()

    companion object {
        private const val FALLBACK_KEY = "global"
    }

    private fun resolveLokasiKey(): String {
        val sessionPrefs = appContext.getSharedPreferences("eparkir_auth_session", Context.MODE_PRIVATE)
        val uid = sessionPrefs.getString("uid", "").orEmpty().trim()
        val email = sessionPrefs.getString("email", "").orEmpty().trim()
        val raw = when {
            uid.isNotBlank() -> uid
            email.isNotBlank() -> email
            else -> FALLBACK_KEY
        }
        return raw
            .replace(".", "_")
            .replace("#", "_")
            .replace("$", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
            .ifBlank { FALLBACK_KEY }
    }

    fun muat(
        onSukses: (AturanTarifParkir) -> Unit,
        onGagal: (String) -> Unit
    ) {
        if (ioExecutor.isShutdown) {
            onGagal("Executor sudah ditutup")
            return
        }
        val lokasiKey = resolveLokasiKey()
        ioExecutor.execute {
            try {
                val encodedKey = URLEncoder.encode(lokasiKey, "UTF-8")
                val url = WorkerApiConfig.endpoint("/tariffs?lokasi_key=$encodedKey")
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "tarif_store")
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                conn.disconnect()

                if (code !in 200..299) {
                    onGagal("HTTP $code")
                    return@execute
                }

                val json = JSONObject(raw)
                val rule = json.optJSONObject("rule")
                if (json.optBoolean("ok", false)) {
                    if (rule != null) {
                        val aturan = AturanTarifParkir(
                            tarifPertamaMotor = rule.optLong("tarif_pertama_motor", 0L),
                            tarifBerikutnyaMotor = rule.optLong("tarif_berikutnya_motor", 0L),
                            tarifPertamaMobil = rule.optLong("tarif_pertama_mobil", 0L),
                            tarifBerikutnyaMobil = rule.optLong("tarif_berikutnya_mobil", 0L),
                            catatanTiketHilang = rule.optString("catatan_tiket_hilang", ""),
                            dendaTiketHilang = rule.optLong("denda_tiket_hilang", 0L)
                        )
                        onSukses(aturan)
                    } else {
                        onSukses(AturanTarifParkir())
                    }
                } else {
                    onGagal(json.optString("error", "Gagal memuat aturan tarif"))
                }
            } catch (e: Exception) {
                onGagal(e.localizedMessage ?: "Gagal memuat aturan tarif")
            }
        }
    }

    fun simpan(
        aturan: AturanTarifParkir,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        if (ioExecutor.isShutdown) {
            onGagal("Executor sudah ditutup")
            return
        }
        val lokasiKey = resolveLokasiKey()
        val nowMillis = System.currentTimeMillis()
        ioExecutor.execute {
            try {
                val body = JSONObject().apply {
                    put("lokasi_key", lokasiKey)
                    put("template_key", lokasiKey)
                    put("tarif_pertama_motor", aturan.tarifPertamaMotor)
                    put("tarif_berikutnya_motor", aturan.tarifBerikutnyaMotor)
                    put("tarif_pertama_mobil", aturan.tarifPertamaMobil)
                    put("tarif_berikutnya_mobil", aturan.tarifBerikutnyaMobil)
                    put("catatan_tiket_hilang", aturan.catatanTiketHilang)
                    put("denda_tiket_hilang", aturan.dendaTiketHilang)
                    put("updated_at", nowMillis)
                }

                val url = WorkerApiConfig.endpoint("/tariffs/upsert")
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = true, source = "tarif_store")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body.toString())
                    writer.flush()
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) conn.inputStream else conn.errorStream
                val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
                conn.disconnect()

                if (code in 200..299) {
                    val json = JSONObject(raw)
                    if (json.optBoolean("ok", true)) {
                        onSukses()
                    } else {
                        onGagal(json.optString("error", "Gagal menyimpan aturan tarif"))
                    }
                } else {
                    onGagal("HTTP $code")
                }
            } catch (e: Exception) {
                onGagal(e.localizedMessage ?: "Gagal menyimpan aturan tarif")
            }
        }
    }

    fun tutupExecutor() {
        if (!ioExecutor.isShutdown) {
            ioExecutor.shutdownNow()
        }
    }
}
