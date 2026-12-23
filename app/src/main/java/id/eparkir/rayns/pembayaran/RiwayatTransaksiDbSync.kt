package id.eparkir.rayns.pembayaran

import android.content.Context
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID

data class RiwayatTransaksiKeluar(
    val id: String,
    val operatorUid: String = "",
    val operatorEmail: String = "",
    val lokasiKey: String,
    val namaLokasi: String,
    val kodeGate: String,
    val gateKeluar: String,
    val namaOperator: String,
    val kodeTiket: String,
    val platNomor: String,
    val jenisKendaraan: String,
    val waktuMasuk: String,
    val waktuKeluar: String,
    val durasiTeks: String,
    val biayaParkir: Long,
    val biayaDenda: Long,
    val totalTagihan: Long,
    val pembayaran: DetailPembayaranKeluar,
    val fotoKeluarUrl: String = "",
    val createdAt: Long
)

object RiwayatTransaksiDbSync {

    private val BASE_URLS = listOf(
        WorkerApiConfig.BASE_URL,
        "https://eparkir-db-api.riyansetiawan1991.workers.dev"
    ).distinct()

    private data class OperatorInfo(
        val uid: String,
        val email: String,
        val userKey: String
    )

    private fun sanitasiKey(raw: String): String {
        val cleaned = raw.trim()
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
        return cleaned.ifBlank { "default" }
    }

    private fun currentOperatorInfo(context: Context? = null): OperatorInfo {
        val prefs = context?.applicationContext?.getSharedPreferences("eparkir_auth_session", Context.MODE_PRIVATE)
        val uid = prefs?.getString("uid", "").orEmpty().trim()
        val email = prefs?.getString("email", "").orEmpty().trim()
        val rawKey = when {
            uid.isNotBlank() -> uid
            email.isNotBlank() -> email
            else -> "anonymous_operator"
        }
        return OperatorInfo(
            uid = uid,
            email = email,
            userKey = sanitasiKey(rawKey)
        )
    }

    fun catatTransaksiKeluar(
        namaLokasi: String,
        pembayaran: DetailPembayaranKeluar,
        kodeGate: String = "",
        gateKeluar: String = "",
        namaOperator: String = "",
        kodeTiket: String = "",
        platNomor: String = "",
        jenisKendaraan: String = "",
        waktuMasuk: String = "",
        waktuKeluar: String = "",
        durasiTeks: String = "",
        biayaParkir: Long = pembayaran.tagihanParkir,
        biayaDenda: Long = 0L,
        fotoKeluarUrl: String = "",
        transaksiId: String = "tx_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
        createdAt: Long = System.currentTimeMillis(),
        context: Context? = null
    ) {
        val opInfo = currentOperatorInfo(context)
        val finalUid = pembayaran.operatorUid.ifBlank { opInfo.uid }
        val finalEmail = pembayaran.operatorEmail.ifBlank { opInfo.email }
        val finalNamaOperator = namaOperator.ifBlank { finalEmail }

        Thread {
            try {
                val lokasiKey = sanitasiKey(namaLokasi)
                val totalFinal = if (pembayaran.tagihanParkir > 0L) {
                    pembayaran.tagihanParkir
                } else {
                    (biayaParkir + biayaDenda).coerceAtLeast(0L)
                }

                val payload = JSONObject().apply {
                    put("id", transaksiId)
                    put("user_key", opInfo.userKey)
                    put("operator_uid", finalUid)
                    put("operator_email", finalEmail)
                    put("lokasi_key", lokasiKey)
                    put("nama_lokasi", namaLokasi)
                    put("kode_gate", kodeGate)
                    put("gate_keluar", gateKeluar.ifBlank { kodeGate })
                    put("nama_operator", finalNamaOperator)
                    put("kode_tiket", kodeTiket)
                    put("plat_nomor", platNomor)
                    put("jenis_kendaraan", jenisKendaraan)
                    put("waktu_masuk", waktuMasuk)
                    put("waktu_keluar", waktuKeluar)
                    put("durasi_teks", durasiTeks)
                    put("biaya_parkir", biayaParkir)
                    put("biaya_denda", biayaDenda)
                    put("total_tagihan", totalFinal)
                    put("metode_pembayaran", pembayaran.metode.kode)
                    if (pembayaran.uangDiterima != null) {
                        put("uang_diterima", pembayaran.uangDiterima)
                    } else {
                        put("uang_diterima", JSONObject.NULL)
                    }
                    put("kembalian", pembayaran.kembalian)
                    put("nomor_referensi_qris", pembayaran.nomorReferensiQris)
                    put("nama_merchant_qris", pembayaran.namaMerchantQris)
                    put("nomor_kartu", pembayaran.nomorKartu)
                    put("saldo_awal", pembayaran.saldoAwal)
                    put("pembayaran_parkir_kartu", pembayaran.pembayaranParkirKartu)
                    put("saldo_tersisa", pembayaran.saldoTersisa)
                    put("foto_keluar_url", fotoKeluarUrl.trim())
                    put("created_at", createdAt)
                }

                for (base in BASE_URLS) {
                    try {
                        val endpoint = WorkerApiConfig.resolveBaseUrl(base) + "/payments/transactions/upsert"
                        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 8000
                            readTimeout = 8000
                            doOutput = true
                            WorkerApiAuth.applyHeaders(this, includeJsonContentType = true, source = "android-eparkir")
                        }
                        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                            writer.write(payload.toString())
                            writer.flush()
                        }
                        val code = conn.responseCode
                        conn.disconnect()
                        if (code in 200..299) break
                    } catch (_: Exception) {
                    }
                }
            } catch (_: Exception) {
            }
        }.start()
    }

    fun ambilRiwayat(
        namaLokasi: String,
        limit: Int = 50,
        context: Context? = null,
        onHasil: (List<RiwayatTransaksiKeluar>) -> Unit
    ) {
        val opInfo = currentOperatorInfo(context)
        Thread {
            try {
                val lokasiKey = URLEncoder.encode(sanitasiKey(namaLokasi), "UTF-8")
                val userKeyEnc = URLEncoder.encode(opInfo.userKey, "UTF-8")
                val uidEnc = URLEncoder.encode(opInfo.uid, "UTF-8")
                val emailEnc = URLEncoder.encode(opInfo.email, "UTF-8")
                val safeLimit = limit.coerceIn(1, 200)
                val query = "/payments/transactions?lokasi_key=$lokasiKey&user_key=$userKeyEnc&operator_uid=$uidEnc&operator_email=$emailEnc&limit=$safeLimit"

                var raw = ""
                for (base in BASE_URLS) {
                    try {
                        val endpoint = WorkerApiConfig.resolveBaseUrl(base) + query
                        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                            requestMethod = "GET"
                            connectTimeout = 8000
                            readTimeout = 8000
                            WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android-eparkir")
                        }
                        val code = conn.responseCode
                        raw = if (code in 200..299) {
                            conn.inputStream.bufferedReader().use { it.readText() }
                        } else {
                            ""
                        }
                        conn.disconnect()
                        if (raw.isNotBlank()) break
                    } catch (_: Exception) {
                    }
                }

                if (raw.isBlank()) {
                    onHasil(emptyList())
                    return@Thread
                }

                val json = JSONObject(raw)
                if (!json.optBoolean("ok", false)) {
                    onHasil(emptyList())
                    return@Thread
                }

                val arr = json.optJSONArray("transactions") ?: JSONArray()
                val daftar = mutableListOf<RiwayatTransaksiKeluar>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val txUid = obj.optString("operator_uid", "")
                    val txEmail = obj.optString("operator_email", "")
                    val txUserKey = obj.optString("user_key", "")

                    val cocokUser = when {
                        opInfo.uid.isNotBlank() && txUid.isNotBlank() -> txUid.equals(opInfo.uid, ignoreCase = true)
                        opInfo.email.isNotBlank() && txEmail.isNotBlank() -> txEmail.equals(opInfo.email, ignoreCase = true)
                        txUserKey.isNotBlank() -> txUserKey.equals(opInfo.userKey, ignoreCase = true)
                        else -> true
                    }
                    if (!cocokUser) continue

                    val uangDiterima = if (obj.isNull("uang_diterima")) null else obj.optLong("uang_diterima", 0L)
                    val totalTagihan = obj.optLong("total_tagihan", 0L)
                    val qrisBase64 = obj.optString("qris_base64", "")
                    val detail = DetailPembayaranKeluar(
                        operatorUid = txUid.ifBlank { opInfo.uid },
                        operatorEmail = txEmail.ifBlank { opInfo.email },
                        metode = MetodePembayaranKeluar.fromKode(obj.optString("metode_pembayaran")),
                        tagihanParkir = totalTagihan,
                        uangDiterima = uangDiterima,
                        kembalian = obj.optLong("kembalian", 0L),
                        nomorReferensiQris = obj.optString("nomor_referensi_qris", ""),
                        namaMerchantQris = obj.optString("nama_merchant_qris", ""),
                        qrisTersedia = qrisBase64.isNotBlank() || obj.optString("nomor_referensi_qris", "").isNotBlank(),
                        nomorKartu = obj.optString("nomor_kartu", ""),
                        saldoAwal = obj.optLong("saldo_awal", 0L),
                        pembayaranParkirKartu = obj.optLong("pembayaran_parkir_kartu", 0L),
                        saldoTersisa = obj.optLong("saldo_tersisa", 0L)
                    )
                    daftar.add(
                        RiwayatTransaksiKeluar(
                            id = obj.optString("id", ""),
                            operatorUid = txUid.ifBlank { opInfo.uid },
                            operatorEmail = txEmail.ifBlank { opInfo.email },
                            lokasiKey = obj.optString("lokasi_key", "default"),
                            namaLokasi = obj.optString("nama_lokasi", ""),
                            kodeGate = obj.optString("kode_gate", ""),
                            gateKeluar = obj.optString("gate_keluar", ""),
                            namaOperator = obj.optString("nama_operator", ""),
                            kodeTiket = obj.optString("kode_tiket", ""),
                            platNomor = obj.optString("plat_nomor", ""),
                            jenisKendaraan = obj.optString("jenis_kendaraan", ""),
                            waktuMasuk = obj.optString("waktu_masuk", ""),
                            waktuKeluar = obj.optString("waktu_keluar", ""),
                            durasiTeks = obj.optString("durasi_teks", ""),
                            biayaParkir = obj.optLong("biaya_parkir", 0L),
                            biayaDenda = obj.optLong("biaya_denda", 0L),
                            totalTagihan = totalTagihan,
                            pembayaran = detail,
                            fotoKeluarUrl = obj.optString("foto_keluar_url", ""),
                            createdAt = obj.optLong("created_at", 0L)
                        )
                    )
                }
                onHasil(daftar)
            } catch (_: Exception) {
                onHasil(emptyList())
            }
        }.start()
    }
}
