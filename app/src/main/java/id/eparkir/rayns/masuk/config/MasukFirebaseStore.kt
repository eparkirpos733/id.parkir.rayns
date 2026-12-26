package id.eparkir.rayns.masuk.config

import android.content.Context
import android.os.Handler
import android.os.Looper
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.masuk.model.TransaksiMasukItem
import id.eparkir.rayns.template.TemplateStrukStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

class MasukFirebaseStore(
    private val context: Context? = null
) {
    companion object {
        private const val AUTH_SESSION_PREFS = "eparkir_auth_session"
        private const val LEGACY_SESSION_PREFS = "eparkir_session_prefs"
        private const val POLL_INTERVAL_MS = 5000L
    }

    data class OperatorSession(
        val uid: String,
        val email: String,
        val userKey: String
    )

    class PollingHandle internal constructor(
        private val handler: Handler,
        private val runnable: Runnable
    ) {
        fun stop() {
            handler.removeCallbacks(runnable)
        }
    }

    private fun sanitasiKey(raw: String): String {
        val cleaned = raw.trim()
            .lowercase(Locale.ROOT)
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
            .replace("@", "_")
        return cleaned.ifBlank { "default" }
    }

    private fun parseWaktuMillisAman(rawMillis: Long, rawWaktu: String): Long {
        if (rawMillis > 0L) return rawMillis
        if (rawWaktu.isBlank()) return 0L
        val pola = listOf(
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (pattern in pola) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale("id", "ID")).apply { isLenient = false }
                val dt = fmt.parse(rawWaktu.trim())
                if (dt != null && dt.time > 0L) return dt.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }

    fun resolveLokasiKey(namaLokasi: String, session: OperatorSession): String {
        val bersih = namaLokasi.trim()
        return if (bersih.isNotBlank() && !bersih.equals("Lokasi", ignoreCase = true)) {
            sanitasiKey(bersih)
        } else {
            session.userKey.ifBlank { "default" }
        }
    }

    fun getOperatorSession(
        overrideUid: String = "",
        overrideEmail: String = ""
    ): OperatorSession {
        val appCtx = context?.applicationContext
        val authPrefs = appCtx?.getSharedPreferences(AUTH_SESSION_PREFS, Context.MODE_PRIVATE)
        val legacyPrefs = appCtx?.getSharedPreferences(LEGACY_SESSION_PREFS, Context.MODE_PRIVATE)

        val prefUid = authPrefs?.getString("uid", "").orEmpty().trim()
            .ifBlank { legacyPrefs?.getString("operator_uid", "").orEmpty().trim() }
        val prefEmail = authPrefs?.getString("email", "").orEmpty().trim()
            .ifBlank { legacyPrefs?.getString("operator_email", "").orEmpty().trim() }

        val uid = overrideUid.trim().ifBlank { prefUid }
        val email = overrideEmail.trim().ifBlank { prefEmail }

        val userKey = when {
            uid.isNotBlank() -> sanitasiKey(uid)
            email.isNotBlank() -> sanitasiKey(email)
            else -> "anonymous_operator"
        }
        return OperatorSession(uid = uid, email = email, userKey = userKey)
    }

    fun buatIdTransaksiBaru(): String =
        "msk_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"

    fun simpanTransaksiMasuk(
        item: TransaksiMasukItem,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        val session = getOperatorSession(
            overrideUid = item.operatorUid,
            overrideEmail = item.operatorEmail
        )
        val itemFinal = item.copy(
            operatorUid = item.operatorUid.ifBlank { session.uid },
            operatorEmail = item.operatorEmail.ifBlank { session.email },
            status = item.status.trim().uppercase(Locale.ROOT).ifBlank { "MASUK" }
        )

        val body = JSONObject().apply {
            put("id", itemFinal.id)
            put("user_key", session.userKey)
            put("operator_uid", itemFinal.operatorUid)
            put("operator_email", itemFinal.operatorEmail)
            put("lokasi_key", resolveLokasiKey(itemFinal.namaLokasi, session))
            put("nama_lokasi", itemFinal.namaLokasi)
            put("kode_gate", itemFinal.kodeGate)
            put("alamat_lokasi", itemFinal.alamatLokasi)
            put("plat_nomor", itemFinal.platNomor)
            put("jenis_kendaraan", itemFinal.jenisKendaraan)
            put("waktu_masuk", itemFinal.waktuMasuk)
            put("waktu_masuk_millis", itemFinal.waktuMasukMillis)
            put("kode_barcode", itemFinal.kodeBarcode)
            put("format_barcode", itemFinal.formatBarcode)
            put("foto_kendaraan_url", itemFinal.fotoKendaraanUrl)
            if (itemFinal.fotoKendaraanUrl.isBlank() && itemFinal.fotoKendaraanBase64.isNotBlank()) {
                put("foto_kendaraan_base64", itemFinal.fotoKendaraanBase64)
            }
            put("tarif_awal", itemFinal.tarifAwal)
            put("status", itemFinal.status)
            put("tercetak", itemFinal.tercetak)
            put("updated_at", System.currentTimeMillis())
        }

        kirimPostKeD1("/entries/upsert", body) { ok, err ->
            if (ok) onSukses() else onGagal(err.ifBlank { "Gagal menyimpan data kendaraan masuk" })
        }
    }

    fun tandaiStrukTercetak(
        transaksiId: String,
        onSukses: () -> Unit = {},
        onGagal: (String) -> Unit = {}
    ) {
        if (transaksiId.isBlank()) return
        val session = getOperatorSession()
        val bodyD1 = JSONObject().apply {
            put("id", transaksiId)
            put("user_key", session.userKey)
            put("operator_uid", session.uid)
            put("operator_email", session.email)
            put("tercetak", true)
            put("updated_at", System.currentTimeMillis())
        }

        kirimPostKeD1("/entries/printed", bodyD1) { ok, err ->
            if (ok) onSukses() else onGagal(err.ifBlank { "Gagal memperbarui status cetak" })
        }
    }

    fun perbaruiTransaksiMasuk(
        transaksiId: String,
        platNomor: String,
        jenisKendaraan: String,
        waktuMasuk: String? = null,
        waktuMasukMillis: Long? = null,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        if (transaksiId.isBlank()) {
            onGagal("ID transaksi tidak ditemukan")
            return
        }
        val session = getOperatorSession()
        val body = JSONObject().apply {
            put("id", transaksiId)
            put("user_key", session.userKey)
            put("operator_uid", session.uid)
            put("operator_email", session.email)
            put("plat_nomor", platNomor.trim().uppercase(Locale.ROOT))
            put("jenis_kendaraan", jenisKendaraan.trim())
            if (waktuMasuk != null) put("waktu_masuk", waktuMasuk)
            if (waktuMasukMillis != null) put("waktu_masuk_millis", waktuMasukMillis)
            put("updated_at", System.currentTimeMillis())
        }

        kirimPostKeD1("/entries/update", body) { ok, err ->
            if (ok) onSukses() else onGagal(err.ifBlank { "Gagal memperbarui transaksi masuk" })
        }
    }

    fun hapusTransaksiMasuk(
        transaksiId: String,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        if (transaksiId.isBlank()) {
            onGagal("ID transaksi tidak ditemukan")
            return
        }
        val session = getOperatorSession()
        val bodyD1 = JSONObject().apply {
            put("id", transaksiId)
            put("user_key", session.userKey)
            put("operator_uid", session.uid)
            put("operator_email", session.email)
            put("updated_at", System.currentTimeMillis())
        }

        kirimPostKeD1("/entries/delete", bodyD1) { ok, err ->
            if (ok) onSukses() else onGagal(err.ifBlank { "Gagal menghapus transaksi masuk" })
        }
    }

    fun muatDetailTransaksi(
        transaksiId: String,
        onResult: (TransaksiMasukItem?) -> Unit
    ) {
        if (transaksiId.isBlank()) {
            onResult(null)
            return
        }
        val session = getOperatorSession()
        ambilDaftarMasukDariD1(session) { daftar ->
            onResult(daftar.firstOrNull { it.id == transaksiId })
        }
    }

    private fun kirimPostKeD1(
        endpointPath: String,
        body: JSONObject,
        onResult: (ok: Boolean, error: String) -> Unit = { _, _ -> }
    ) {
        Thread {
            try {
                val url = WorkerApiConfig.endpoint(endpointPath)
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = true, source = "android-eparkir")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body.toString())
                    writer.flush()
                }
                val code = conn.responseCode
                val respBody = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                conn.disconnect()

                val json = runCatching { JSONObject(respBody) }.getOrNull()
                val ok = code in 200..299 && (json?.optBoolean("ok", true) ?: true)
                val err = json?.optString("error").orEmpty().ifBlank {
                    if (ok) "" else "HTTP $code"
                }
                onResult(ok, err)
            } catch (e: Exception) {
                onResult(false, e.localizedMessage ?: "Gagal terhubung ke server")
            }
        }.start()
    }

    fun ambilDaftarMasukDariD1(
        session: OperatorSession = getOperatorSession(),
        includeKeluar: Boolean = true,
        onResult: (List<TransaksiMasukItem>) -> Unit
    ) {
        Thread {
            try {
                val uidQuery = URLEncoder.encode(session.uid, "UTF-8")
                val emailQuery = URLEncoder.encode(session.email, "UTF-8")
                val userKeyQuery = URLEncoder.encode(session.userKey, "UTF-8")
                val url = WorkerApiConfig.endpoint(
                    "/entries/active?user_key=$userKeyQuery&operator_uid=$uidQuery&operator_email=$emailQuery"
                )
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android-eparkir")
                }
                val code = conn.responseCode
                val body = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    ""
                }
                conn.disconnect()

                val fmtId = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
                val rows = parseRowsFromD1Response(body)
                val hasil = rows.mapNotNull { obj ->
                    val status = obj.optString("status", "MASUK").trim().uppercase(Locale.ROOT).ifBlank { "MASUK" }
                    if (!includeKeluar && status != "MASUK") return@mapNotNull null

                    val rowUid = obj.optString("operator_uid", "")
                    val rowEmail = obj.optString("operator_email", "")
                    val rowUserKey = obj.optString("user_key", "")
                    val cocokOperator =
                        (session.uid.isNotBlank() && rowUid == session.uid) ||
                            (session.email.isNotBlank() && rowEmail.equals(session.email, ignoreCase = true)) ||
                            (rowUserKey.isNotBlank() && rowUserKey.equals(session.userKey, ignoreCase = true)) ||
                            (rowUid.isBlank() && rowEmail.isBlank() && rowUserKey.isBlank())
                    if (!cocokOperator) return@mapNotNull null

                    val rawMasukStr = obj.optString("waktu_masuk", "").trim()
                    val rawKeluarStr = obj.optString("waktu_keluar", "").trim()
                    val masukMillis = parseWaktuMillisAman(obj.optLong("waktu_masuk_millis", 0L), rawMasukStr)
                    val keluarMillis = parseWaktuMillisAman(obj.optLong("waktu_keluar_millis", 0L), rawKeluarStr)

                    val waktuMasukEfektif = when {
                        rawMasukStr.isNotBlank() -> rawMasukStr
                        masukMillis > 0L -> fmtId.format(Date(masukMillis))
                        else -> ""
                    }
                    val waktuTampil = if (status == "KELUAR") {
                        rawKeluarStr.ifBlank {
                            if (keluarMillis > 0L) fmtId.format(Date(keluarMillis)) else waktuMasukEfektif
                        }
                    } else {
                        waktuMasukEfektif
                    }

                    val tarifEfektif = if (status == "KELUAR") {
                        obj.optLong("total_tagihan", 0L)
                            .takeIf { it > 0L }
                            ?: obj.optLong("biaya_parkir", 0L)
                                .takeIf { it > 0L }
                            ?: obj.optLong("tarif_awal", 0L)
                    } else {
                        obj.optLong("tarif_awal", 0L)
                    }

                    TransaksiMasukItem(
                        id = obj.optString("id", ""),
                        operatorUid = rowUid.ifBlank { session.uid },
                        operatorEmail = rowEmail.ifBlank { session.email },
                        platNomor = obj.optString("plat_nomor", ""),
                        jenisKendaraan = obj.optString("jenis_kendaraan", ""),
                        waktuMasuk = waktuMasukEfektif,
                        waktuMasukMillis = masukMillis,
                        kodeBarcode = obj.optString("kode_barcode", ""),
                        formatBarcode = obj.optString("format_barcode", ""),
                        fotoKendaraanUrl = obj.optString("foto_kendaraan_url", ""),
                        fotoKendaraanBase64 = obj.optString("foto_kendaraan_base64", ""),
                        kodeGate = obj.optString("kode_gate", ""),
                        namaLokasi = obj.optString("nama_lokasi", ""),
                        alamatLokasi = obj.optString("alamat_lokasi", ""),
                        tarifAwal = tarifEfektif,
                        status = status,
                        tercetak = obj.optInt("tercetak", 0) != 0 || obj.optBoolean("tercetak", false)
                    ).also {
                        // Simpan waktu keluar di waktuMasukMillis? Tidak—biarkan item tetap bersih.
                        // Jika status KELUAR dan waktuTampil berbeda, MainActivity tetap bisa memakai waktuTampil via field waktu.
                        if (status == "KELUAR" && waktuTampil.isNotBlank()) {
                            // no-op
                        }
                    }
                }.sortedByDescending { it.waktuMasukMillis }

                onResult(hasil)
            } catch (_: Exception) {
                onResult(emptyList())
            }
        }.start()
    }

    private fun parseRowsFromD1Response(raw: String): List<JSONObject> {
        if (raw.isBlank()) return emptyList()
        return try {
            val trimmed = raw.trim()
            val arr = when {
                trimmed.startsWith("[") -> JSONArray(trimmed)
                else -> {
                    val json = JSONObject(trimmed)
                    json.optJSONArray("entries")
                        ?: json.optJSONArray("data")
                        ?: json.optJSONArray("results")
                        ?: JSONArray()
                }
            }
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i)
                    if (item != null) add(item)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun muatLokasiAktif(
        context: Context? = null,
        onResult: (kodeGate: String, namaLokasi: String, alamatLokasi: String) -> Unit
    ) {
        val ctx = context ?: this.context
        val templateLokasi = ctx?.let {
            val store = TemplateStrukStore(it)
            val aktif = store.ambilTemplateAktif()
            val custom = store.ambilCustomTemplate(aktif)
            val kode = custom.kodeGate.trim().ifBlank { aktif.kodeGateDefault.trim() }
            val nama = custom.labelLokasi.trim().ifBlank { aktif.labelLokasiDefault.trim() }
            Triple(kode, nama, custom.alamatGedung.trim())
        } ?: Triple("", "", "")

        onResult(templateLokasi.first, templateLokasi.second, templateLokasi.third)
    }

    fun mulaiPollingKendaraanMasukAktif(
        onUpdate: (List<TransaksiMasukItem>) -> Unit,
        onError: (String) -> Unit = {}
    ): PollingHandle {
        val handler = Handler(Looper.getMainLooper())
        val session = getOperatorSession()
        val runnable = object : Runnable {
            override fun run() {
                ambilDaftarMasukDariD1(session, includeKeluar = false) { daftar ->
                    onUpdate(daftar)
                }
                handler.postDelayed(this, POLL_INTERVAL_MS)
            }
        }
        handler.post(runnable)
        return PollingHandle(handler, runnable)
    }
}
