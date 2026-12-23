package id.eparkir.rayns.pembayaran

import com.google.firebase.auth.FirebaseAuth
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
    val createdAt: Long
)

object RiwayatTransaksiDbSync {

    private const val BASE_URL = "https://db.eparkir.my.id"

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

    private fun currentOperatorInfo(): OperatorInfo {
        val user = FirebaseAuth.getInstance().currentUser
        val uid = user?.uid.orEmpty().trim()
        val email = user?.email.orEmpty().trim()
        val rawKey = when {
            uid.isNotBlank() -> uid
            email.isNotBlank() -> email
            else -> "guest"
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
        transaksiId: String = "tx_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
        createdAt: Long = System.currentTimeMillis()
    ) {
        val opInfo = currentOperatorInfo()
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
                    put("created_at", createdAt)
                }

                val conn = (URL("$BASE_URL/payments/transactions/upsert").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {
            }
        }.start()
    }

    fun ambilRiwayat(
        namaLokasi: String,
        limit: Int = 50,
        onHasil: (List<RiwayatTransaksiKeluar>) -> Unit
    ) {
        val opInfo = currentOperatorInfo()
        Thread {
            try {
                val lokasiKey = URLEncoder.encode(sanitasiKey(namaLokasi), "UTF-8")
                val userKeyEnc = URLEncoder.encode(opInfo.userKey, "UTF-8")
                val uidEnc = URLEncoder.encode(opInfo.uid, "UTF-8")
                val emailEnc = URLEncoder.encode(opInfo.email, "UTF-8")
                val safeLimit = limit.coerceIn(1, 200)
                val conn = (URL(
                    "$BASE_URL/payments/transactions?lokasi_key=$lokasiKey&user_key=$userKeyEnc&operator_uid=$uidEnc&operator_email=$emailEnc&limit=$safeLimit"
                ).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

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
