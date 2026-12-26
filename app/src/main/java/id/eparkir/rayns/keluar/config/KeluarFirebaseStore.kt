package id.eparkir.rayns.keluar.config

import android.content.Context
import android.os.Handler
import android.os.Looper
import id.eparkir.rayns.model.SesiOperator
import id.eparkir.rayns.model.StatusTiket
import id.eparkir.rayns.model.TiketParkir
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean

class KeluarFirebaseStore(
    private val d1ApiClient: D1ApiClient = D1ApiClient(),
    private val context: Context? = null
) {
    constructor(
        database: Any?,
        auth: Any?,
        d1ApiClient: D1ApiClient = D1ApiClient(),
        context: Context? = null
    ) : this(d1ApiClient = d1ApiClient, context = context)

    private val kodeBarcodeById = ConcurrentHashMap<String, String>()
    private val kodeGateById = ConcurrentHashMap<String, String>()
    private val namaLokasiById = ConcurrentHashMap<String, String>()
    private val fotoKeluarUrlById = ConcurrentHashMap<String, String>()
    private val cacheTiketAktif = ConcurrentHashMap<String, TiketParkir>()
    private val tokenToFlag = ConcurrentHashMap<Any, Pair<AtomicBoolean, Runnable>>()

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var lokasiKeyAktif: String = "default"

    @Volatile
    private var kodeGateAktif: String = ""

    @Volatile
    private var namaLokasiAktif: String = ""

    @Volatile
    private var alamatLokasiAktif: String = ""

    fun shutdown() {
        tokenToFlag.values.forEach { (flag, runnable) ->
            flag.set(false)
            mainHandler.removeCallbacks(runnable)
        }
        tokenToFlag.clear()
        d1ApiClient.shutdown()
    }

    fun getOperatorSession(): SesiOperator {
        val ctx = context ?: return SesiOperator(uid = "", email = null, isAnonim = true)
        val prefs = ctx.getSharedPreferences("eparkir_session", Context.MODE_PRIVATE)
        val uid = prefs.getString("uid", "").orEmpty().trim()
        val email = prefs.getString("email", "").orEmpty().trim().takeIf { it.isNotBlank() }
        val isAnonim = uid.isBlank() && email == null
        return SesiOperator(uid = uid, email = email, isAnonim = isAnonim)
    }

    private fun sanitasiKey(raw: String): String =
        raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[.#$\\[\\]/@]"), "_")
            .ifBlank { "default" }

    private fun sanitizeKey(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "default" }

    private fun userKey(session: SesiOperator = getOperatorSession()): String {
        val raw = when {
            session.uid.isNotBlank() -> session.uid
            !session.email.isNullOrBlank() -> session.email.orEmpty()
            else -> "anonymous_operator"
        }
        return sanitasiKey(raw)
    }

    fun ambilKodeBarcode(id: String): String = kodeBarcodeById[id.trim()].orEmpty()
    fun ambilKodeGate(id: String): String = kodeGateById[id.trim()].orEmpty()
    fun ambilNamaLokasi(id: String): String = namaLokasiById[id.trim()].orEmpty()
    fun ambilFotoKeluarUrl(id: String): String = fotoKeluarUrlById[id.trim()].orEmpty()

    fun simpanFotoKeluarUrl(id: String, url: String) {
        val idBersih = id.trim()
        val urlBersih = url.trim()
        if (idBersih.isNotBlank() && urlBersih.isNotBlank()) {
            fotoKeluarUrlById[idBersih] = urlBersih
        }
    }

    fun muatLokasiAktif(onResult: (kodeGate: String, namaLokasi: String, alamatLokasi: String) -> Unit) {
        val ctx = context
        if (ctx != null) {
            val prefs = ctx.getSharedPreferences("eparkir_active_location_${userKey()}", Context.MODE_PRIVATE)
            val kode = prefs.getString("kodeGate", "").orEmpty().trim()
            val nama = prefs.getString("namaLokasi", "").orEmpty().trim()
            val alamat = prefs.getString("alamatLokasi", "").orEmpty().trim()
            if (kode.isNotEmpty() || nama.isNotEmpty() || alamat.isNotEmpty()) {
                kodeGateAktif = kode
                namaLokasiAktif = nama
                alamatLokasiAktif = alamat
                lokasiKeyAktif = sanitizeKey(kode.ifBlank { nama })
                onResult(kode, nama, alamat)
                return
            }
        }
        onResult(kodeGateAktif, namaLokasiAktif, alamatLokasiAktif)
    }

    fun simpanLokasiAktif(
        kodeGate: String,
        namaLokasi: String,
        alamatLokasi: String,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val k = kodeGate.trim()
        val n = namaLokasi.trim()
        val a = alamatLokasi.trim()
        kodeGateAktif = k
        namaLokasiAktif = n
        alamatLokasiAktif = a
        lokasiKeyAktif = sanitizeKey(k.ifBlank { n })

        context?.getSharedPreferences("eparkir_active_location_${userKey()}", Context.MODE_PRIVATE)
            ?.edit()
            ?.putString("kodeGate", k)
            ?.putString("namaLokasi", n)
            ?.putString("alamatLokasi", a)
            ?.apply()

        onComplete?.invoke(true)
    }

    fun amatiKendaraanMasukAktif(
        onUpdate: (List<TiketParkir>) -> Unit,
        onError: (String) -> Unit
    ): Pair<Any, Any> {
        val session = getOperatorSession()
        val token = Any()
        val activeFlag = AtomicBoolean(true)

        fun pollOnce() {
            if (!activeFlag.get()) return
            d1ApiClient.getActiveEntries(
                lokasiKey = "",
                operatorUid = session.uid,
                operatorEmail = session.email.orEmpty(),
                limit = 150
            ) { ok, resp ->
                if (!activeFlag.get()) return@getActiveEntries
                if (!ok) {
                    onError(resp)
                    return@getActiveEntries
                }
                val parsed = parseEntriesFromJson(resp)
                cacheTiketAktif.clear()
                parsed.forEach { cacheTiketAktif[it.id] = it }
                onUpdate(parsed.sortedByDescending { it.waktuMasuk })
            }
        }

        pollOnce()

        val runnable = object : Runnable {
            override fun run() {
                if (!activeFlag.get()) return
                pollOnce()
                mainHandler.postDelayed(this, 15_000L)
            }
        }
        mainHandler.postDelayed(runnable, 15_000L)

        tokenToFlag[token] = Pair(activeFlag, runnable)
        return token to token
    }

    fun lepasListenerTransaksi(ref: Any, listener: Any) {
        val entry = tokenToFlag.remove(listener) ?: tokenToFlag.remove(ref) ?: return
        entry.first.set(false)
        mainHandler.removeCallbacks(entry.second)
    }

    fun cariTiketMasukByPlat(
        platBersih: String,
        onHasil: (TiketParkir?) -> Unit,
        onError: (String) -> Unit
    ) {
        val query = platBersih.trim().uppercase(Locale.ROOT)
        if (query.isEmpty()) {
            onHasil(null)
            return
        }
        val kompakQuery = query.replace("\\s+".toRegex(), "")

        val cached = cocokanTiket(cacheTiketAktif.values, query, kompakQuery)
        if (cached != null) {
            onHasil(cached)
            return
        }

        val session = getOperatorSession()
        d1ApiClient.getActiveEntries(
            lokasiKey = "",
            operatorUid = session.uid,
            operatorEmail = session.email.orEmpty(),
            limit = 200
        ) { ok, resp ->
            if (!ok) {
                onError(resp)
                return@getActiveEntries
            }
            val list = parseEntriesFromJson(resp)
            cacheTiketAktif.clear()
            list.forEach { cacheTiketAktif[it.id] = it }
            onHasil(cocokanTiket(list, query, kompakQuery))
        }
    }

    private fun cocokanTiket(items: Collection<TiketParkir>, query: String, kompakQuery: String): TiketParkir? =
        items.filter { tiket ->
            val status = tiket.status.trim()
            status.equals(StatusTiket.MASUK.name, ignoreCase = true) || status.isBlank()
        }.mapNotNull { tiket ->
            val platUpper = tiket.platNomor.trim().uppercase(Locale.ROOT)
            val platKompak = platUpper.replace("\\s+".toRegex(), "")
            val barcodeUpper = kodeBarcodeById[tiket.id].orEmpty().trim().uppercase(Locale.ROOT)
            val barcodeKompak = barcodeUpper.replace("\\s+".toRegex(), "")
            val idUpper = tiket.id.trim().uppercase(Locale.ROOT)

            val cocok = platUpper == query ||
                platKompak == kompakQuery ||
                barcodeUpper == query ||
                barcodeKompak == kompakQuery ||
                idUpper == query ||
                (kompakQuery.length >= 4 && (platKompak.contains(kompakQuery) || barcodeKompak.contains(kompakQuery)))
            if (cocok) tiket else null
        }.maxByOrNull { it.waktuMasuk }

    fun simpanTiketKeluar(
        tiketSelesai: TiketParkir,
        tarifAwal: Long = 0L,
        tarifPerJam: Long = 0L,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        val idBersih = tiketSelesai.id.trim()
        if (idBersih.isBlank()) {
            onFailure("ID transaksi tidak valid")
            return
        }

        val session = getOperatorSession()
        val keluarMillis = (tiketSelesai.waktuKeluar ?: 0L).takeIf { it > 0L } ?: System.currentTimeMillis()
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).apply { isLenient = false }
        val waktuKeluarStr = fmt.format(Date(keluarMillis))
        val waktuMasukStr = if (tiketSelesai.waktuMasuk > 0L) fmt.format(Date(tiketSelesai.waktuMasuk)) else ""

        val gate = kodeGateById[idBersih].orEmpty().ifBlank { kodeGateAktif }
        val lokasi = namaLokasiById[idBersih].orEmpty().ifBlank { namaLokasiAktif }
        val lokasiKey = sanitizeKey(gate.ifBlank { lokasi }.ifBlank { lokasiKeyAktif })
        val kodeTiket = kodeBarcodeById[idBersih].orEmpty().ifBlank { idBersih }
        val fotoEfektif = fotoKeluarUrlById[idBersih].orEmpty().trim()
        val namaOperator = session.email?.substringBefore("@")?.uppercase(Locale.ROOT).orEmpty()

        val payload = linkedMapOf<String, Any?>(
            "id" to idBersih,
            "user_key" to userKey(session),
            "lokasi_key" to lokasiKey,
            "nama_lokasi" to lokasi,
            "operator_uid" to session.uid,
            "operator_email" to session.email.orEmpty(),
            "nama_operator" to namaOperator,
            "kode_gate" to gate,
            "gate_keluar" to gate,
            "kode_tiket" to kodeTiket,
            "plat_nomor" to tiketSelesai.platNomor,
            "jenis_kendaraan" to tiketSelesai.jenisKendaraan,
            "waktu_masuk" to waktuMasukStr,
            "waktu_keluar" to waktuKeluarStr,
            "waktu_keluar_millis" to keluarMillis,
            "tarif_awal" to tarifAwal,
            "tarif_per_jam" to tarifPerJam,
            "biaya_parkir" to tiketSelesai.totalBiaya,
            "biaya_denda" to 0L,
            "total_tagihan" to tiketSelesai.totalBiaya,
            "metode_pembayaran" to "TUNAI",
            "uang_diterima" to tiketSelesai.totalBiaya,
            "kembalian" to 0L,
            "foto_keluar_url" to fotoEfektif,
            "status" to StatusTiket.KELUAR.name,
            "created_at" to keluarMillis
        )

        d1ApiClient.upsertTransaksiKeluar(payload) { ok, err ->
            if (ok) {
                cacheTiketAktif.remove(idBersih)
                onSuccess()
            } else {
                onFailure(err.ifBlank { "Gagal menyimpan transaksi keluar ke D1" })
            }
        }
    }

    fun perbaruiTransaksi(transaksiId: String, data: Map<String, Any>, onComplete: (() -> Unit)? = null) {
        perbaruiTransaksiDenganHasil(transaksiId, data) { _, _ ->
            onComplete?.invoke()
        }
    }

    fun perbaruiTransaksiDenganHasil(
        transaksiId: String,
        data: Map<String, Any>,
        onComplete: ((Boolean, String) -> Unit)? = null
    ) {
        val idBersih = transaksiId.trim()
        if (idBersih.isBlank()) {
            onComplete?.invoke(false, "ID transaksi kosong")
            return
        }
        val session = getOperatorSession()
        (data["fotoKeluarUrl"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            fotoKeluarUrlById[idBersih] = it
        }
        sinkronkanUpdateKeD1(idBersih, session, data, onComplete)
    }

    private fun sinkronkanUpdateKeD1(
        transaksiId: String,
        session: SesiOperator,
        data: Map<String, Any>,
        onDone: ((Boolean, String) -> Unit)? = null
    ) {
        val idBersih = transaksiId.trim()
        val formatWaktu = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).apply { isLenient = false }
        val kodeGate = (data["kodeGate"] as? String).orEmpty().trim()
            .ifBlank { kodeGateById[idBersih].orEmpty().ifBlank { kodeGateAktif } }
        val namaLokasi = (data["namaLokasi"] as? String).orEmpty().trim()
            .ifBlank { namaLokasiById[idBersih].orEmpty().ifBlank { namaLokasiAktif } }
        val lokasiKey = sanitizeKey(
            (data["lokasiKey"] as? String).orEmpty().trim()
                .ifBlank { kodeGate.ifBlank { namaLokasi }.ifBlank { lokasiKeyAktif } }
        )
        val biayaParkir = (data["biayaParkir"] as? Number)?.toLong()
            ?: (data["totalBiaya"] as? Number)?.toLong()
            ?: (data["tarif"] as? Number)?.toLong()
            ?: 0L
        val biayaDenda = (data["biayaDenda"] as? Number)?.toLong() ?: 0L
        val totalTagihan = (data["totalBiaya"] as? Number)?.toLong() ?: (biayaParkir + biayaDenda)

        val masukMillis = (data["waktuMasukMillis"] as? Number)?.toLong()
            ?: (data["waktuMasuk"] as? Number)?.toLong()
        val keluarMillis = (data["waktuKeluarMillis"] as? Number)?.toLong()
            ?: (data["waktuKeluar"] as? Number)?.toLong()
            ?: System.currentTimeMillis()

        val waktuMasukStr = (data["waktuMasukStr"] as? String).orEmpty().trim()
            .ifBlank { masukMillis?.takeIf { it > 0L }?.let { formatWaktu.format(Date(it)) }.orEmpty() }
        val waktuKeluarStr = (data["waktuKeluarStr"] as? String).orEmpty().trim()
            .ifBlank { keluarMillis.takeIf { it > 0L }?.let { formatWaktu.format(Date(it)) }.orEmpty() }

        val uangDiterima = (data["uangDiterima"] as? Number)?.toLong() ?: totalTagihan
        val kembalian = (data["kembalian"] as? Number)?.toLong() ?: (uangDiterima - totalTagihan).coerceAtLeast(0L)
        val fotoKeluarUrl = (data["fotoKeluarUrl"] as? String).orEmpty().trim()
            .ifBlank { fotoKeluarUrlById[idBersih].orEmpty() }
            .also { if (it.isNotBlank() && idBersih.isNotBlank()) fotoKeluarUrlById[idBersih] = it }

        val operatorUid = (data["operatorUid"] as? String).orEmpty().trim().ifBlank { session.uid }
        val operatorEmail = (data["operatorEmail"] as? String).orEmpty().trim().ifBlank { session.email.orEmpty() }
        val namaOperator = (data["namaOperator"] as? String).orEmpty().trim()
            .ifBlank { operatorEmail.substringBefore("@").uppercase(Locale.ROOT) }
        val templateKode = (data["templateKode"] as? String).orEmpty().trim()
        val templateId = (data["templateId"] as? String).orEmpty().trim()

        val d1Payload = LinkedHashMap<String, Any?>().apply {
            put("id", idBersih)
            put("user_key", userKey(session))
            put("lokasi_key", lokasiKey)
            put("nama_lokasi", namaLokasi)
            put("operator_uid", operatorUid)
            put("operator_email", operatorEmail)
            put("nama_operator", namaOperator)
            put("kode_gate", kodeGate)
            put("gate_keluar", kodeGate)
            put(
                "kode_tiket",
                (data["kodeTiket"] as? String).orEmpty().trim()
                    .ifBlank { kodeBarcodeById[idBersih].orEmpty().ifBlank { idBersih } }
            )
            put("plat_nomor", (data["platNomor"] as? String).orEmpty().trim())
            put("jenis_kendaraan", (data["jenisKendaraan"] as? String).orEmpty().trim())
            put("waktu_masuk", waktuMasukStr)
            put("waktu_keluar", waktuKeluarStr)
            put("waktu_keluar_millis", keluarMillis)
            put("durasi_teks", (data["durasiTeks"] as? String).orEmpty().trim())
            put("biaya_parkir", biayaParkir)
            put("biaya_denda", biayaDenda)
            put("total_tagihan", totalTagihan)
            put("metode_pembayaran", (data["metodePembayaran"] as? String).orEmpty().trim().ifBlank { "TUNAI" })
            put("uang_diterima", uangDiterima)
            put("kembalian", kembalian)
            put("nomor_referensi_qris", (data["nomorReferensiQris"] as? String).orEmpty().trim())
            put("nomor_kartu", (data["nomorKartu"] as? String).orEmpty().trim())
            put("saldo_awal", (data["saldoAwal"] as? Number)?.toLong() ?: 0L)
            put("pembayaran_parkir_kartu", biayaParkir)
            put("saldo_tersisa", (data["saldoTersisa"] as? Number)?.toLong() ?: 0L)
            put("foto_keluar_url", fotoKeluarUrl)
            put("template_kode", templateKode)
            put("template_id", templateId)
            put("status", (data["status"] as? String).orEmpty().trim().ifBlank { StatusTiket.KELUAR.name })
            put("updated_at", System.currentTimeMillis())
        }

        d1ApiClient.upsertTransaksiKeluar(d1Payload) { ok, err ->
            onDone?.invoke(ok, err)
        }
    }

    fun hapusTransaksi(transaksiId: String, platNomor: String = "", onResult: ((Boolean, String) -> Unit)? = null) {
        val idBersih = transaksiId.trim()
        val platBersih = platNomor.trim().uppercase(Locale.ROOT)
        if (idBersih.isEmpty() && platBersih.isEmpty()) {
            onResult?.invoke(false, "ID transaksi dan plat kosong")
            return
        }

        val session = getOperatorSession()
        val kodeGate = kodeGateById[idBersih].orEmpty().ifBlank { kodeGateAktif }
        val namaLokasi = namaLokasiById[idBersih].orEmpty().ifBlank { namaLokasiAktif }
        val lokasiKey = sanitizeKey(kodeGate.ifBlank { namaLokasi }.ifBlank { lokasiKeyAktif })
        val kodeTiketFallback = kodeBarcodeById[idBersih].orEmpty().ifBlank { idBersih }

        d1ApiClient.hapusTransaksiKeluar(
            id = idBersih,
            kodeTiket = kodeTiketFallback,
            lokasiKey = lokasiKey,
            userKey = userKey(session),
            operatorUid = session.uid,
            operatorEmail = session.email.orEmpty()
        ) { ok, resp ->
            kodeBarcodeById.remove(idBersih)
            kodeGateById.remove(idBersih)
            namaLokasiById.remove(idBersih)
            fotoKeluarUrlById.remove(idBersih)
            cacheTiketAktif.remove(idBersih)

            if (ok) {
                onResult?.invoke(true, "Data keluar berhasil dihapus dari D1")
            } else {
                onResult?.invoke(false, "Gagal hapus di D1: $resp")
            }
        }
    }

    private fun parseEntriesFromJson(rawJson: String): List<TiketParkir> {
        val hasil = mutableListOf<TiketParkir>()
        try {
            val root = JSONObject(rawJson)
            val arr = root.optJSONArray("entries") ?: root.optJSONArray("transactions") ?: return hasil
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val plat = obj.optString("plat_nomor").trim().uppercase(Locale.ROOT)
                if (id.isBlank() && plat.isBlank()) continue

                val jenis = obj.optString("jenis_kendaraan").trim().ifBlank { "MOTOR" }
                val waktuMillis = obj.optLong("waktu_masuk_millis", 0L).takeIf { it > 0L }
                    ?: parseWaktuMillisAman(obj.optString("waktu_masuk"))
                val tarif = obj.optLong("tarif_awal", obj.optLong("total_tagihan", 0L))
                val status = obj.optString("status").trim().ifBlank { StatusTiket.MASUK.name }
                val tercetak = obj.optInt("tercetak", 0) != 0

                if (id.isNotBlank()) {
                    kodeBarcodeById[id] = obj.optString("kode_barcode", obj.optString("kode_tiket")).trim()
                    kodeGateById[id] = obj.optString("kode_gate", obj.optString("gate_keluar")).trim()
                    namaLokasiById[id] = obj.optString("nama_lokasi").trim()
                    val fotoKeluar = obj.optString("foto_keluar_url").trim()
                    if (fotoKeluar.isNotBlank()) {
                        fotoKeluarUrlById[id] = fotoKeluar
                    }
                }

                hasil.add(
                    TiketParkir(
                        id = id,
                        platNomor = plat,
                        jenisKendaraan = jenis,
                        waktuMasuk = if (waktuMillis > 0L) waktuMillis else System.currentTimeMillis(),
                        waktuKeluar = null,
                        totalBiaya = tarif,
                        status = status,
                        tercetak = tercetak
                    )
                )
            }
        } catch (_: Exception) {
        }
        return hasil
    }

    private fun parseWaktuMillisAman(rawStr: String): Long {
        val s = rawStr.trim()
        if (s.isEmpty()) return 0L
        s.toLongOrNull()?.let { if (it > 0L) return it }
        for (pattern in listOf("dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd'T'HH:mm:ss")) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale("id", "ID")).apply { isLenient = false }
                val dt = fmt.parse(s)
                if (dt != null && dt.time > 0L) return dt.time
            } catch (_: Exception) {
            }
        }
        return 0L
    }
}
