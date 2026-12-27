package id.eparkir.rayns.data.pos

import android.content.Context
import id.eparkir.rayns.KendaraanLogItem
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.masuk.config.MasukFirebaseStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

class PosDashboardRepository(
    private val context: Context,
    private val masukStore: MasukFirebaseStore = MasukFirebaseStore(context = context),
    private val baseUrl: String = WorkerApiConfig.BASE_URL
) {

    data class DashboardSnapshot(
        val daftarMasuk: List<KendaraanLogItem>,
        val daftarKeluar: List<KendaraanLogItem>,
        val kendaraanAktifCount: Int,
        val masukShiftCount: Int,
        val pendapatanShift: Long,
        val sinkronKeluarBerhasil: Boolean
    )

    private val cleanBaseUrl: String
        get() = WorkerApiConfig.resolveBaseUrl(baseUrl)

    private fun cacheKey(uid: String, email: String): String {
        val raw = uid.trim().ifBlank { email.trim().lowercase(Locale.ROOT) }.ifBlank { "default" }
        return raw.replace(Regex("[^A-Za-z0-9_-]"), "_")
    }

    fun loadCachedKeluar(uid: String, email: String): List<KendaraanLogItem> {
        return runCatching {
            val prefs = context.getSharedPreferences(PREFS_KELUAR_CACHE, Context.MODE_PRIVATE)
            val raw = prefs.getString("items_${cacheKey(uid, email)}", "[]").orEmpty()
            val arr = JSONArray(raw)
            val loaded = mutableListOf<KendaraanLogItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val plat = obj.optString("platNomor").trim()
                if (id.isBlank() && plat.isBlank()) continue
                loaded.add(
                    KendaraanLogItem(
                        id = id,
                        platNomor = plat,
                        jenisKendaraan = obj.optString("jenisKendaraan"),
                        waktu = obj.optString("waktu"),
                        waktuMasuk = obj.optString("waktuMasuk"),
                        kodeBarcode = obj.optString("kodeBarcode"),
                        fotoKeluarUrl = obj.optString("fotoKeluarUrl"),
                        gate = obj.optString("gate"),
                        namaLokasi = obj.optString("namaLokasi"),
                        tarif = obj.optLong("tarif", 0L),
                        status = "KELUAR"
                    )
                )
            }
            loaded
        }.getOrDefault(emptyList())
    }

    fun saveCachedKeluar(uid: String, email: String, items: List<KendaraanLogItem>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("platNomor", item.platNomor)
                        put("jenisKendaraan", item.jenisKendaraan)
                        put("waktu", item.waktu)
                        put("waktuMasuk", item.waktuMasuk)
                        put("kodeBarcode", item.kodeBarcode)
                        put("fotoKeluarUrl", item.fotoKeluarUrl)
                        put("gate", item.gate)
                        put("namaLokasi", item.namaLokasi)
                        put("tarif", item.tarif)
                        put("status", "KELUAR")
                    }
                )
            }
            context.getSharedPreferences(PREFS_KELUAR_CACHE, Context.MODE_PRIVATE)
                .edit()
                .putString("items_${cacheKey(uid, email)}", arr.toString())
                .apply()
        }
    }

    suspend fun fetchDashboardSnapshot(
        uid: String,
        email: String,
        token: String,
        cachedKeluarSaatIni: List<KendaraanLogItem>,
        pendingKeluarIds: Set<String>,
        pendingKeluarPlats: Set<String>,
        lindungiPending: Boolean
    ): DashboardSnapshot = withContext(Dispatchers.IO) {
        val session = masukStore.getOperatorSession(overrideUid = uid, overrideEmail = email)
        val daftarMasukD1 = fetchDaftarMasukSuspend(session)

        val listMasuk = daftarMasukD1
            .filter { it.id.isNotBlank() }
            .filter { it.status.uppercase(Locale.ROOT).ifBlank { "MASUK" } != "KELUAR" }
            .filterNot { item ->
                lindungiPending && (
                    item.id in pendingKeluarIds ||
                        item.platNomor.uppercase(Locale.ROOT) in pendingKeluarPlats
                    )
            }
            .map { item ->
                KendaraanLogItem(
                    id = item.id,
                    platNomor = item.platNomor,
                    jenisKendaraan = item.jenisKendaraan,
                    waktu = item.waktuMasuk,
                    waktuMasuk = item.waktuMasuk,
                    kodeBarcode = item.kodeBarcode,
                    formatBarcode = item.formatBarcode,
                    fotoKendaraanUrl = item.fotoKendaraanUrl,
                    fotoKeluarUrl = "",
                    fotoKendaraanBase64 = item.fotoKendaraanBase64,
                    gate = item.kodeGate,
                    namaLokasi = item.namaLokasi,
                    tarif = item.tarifAwal,
                    status = "MASUK"
                )
            }

        val (listKeluarD1, sinkronOk) = fetchDaftarKeluarSuspend(uid = uid, email = email, token = token)
        val finalKeluar = if (sinkronOk) {
            val mapKeluar = linkedMapOf<String, KendaraanLogItem>()
            listKeluarD1.forEach { item ->
                val key = item.id.ifBlank { item.platNomor.uppercase(Locale.ROOT) }
                if (key.isNotBlank()) mapKeluar[key] = item
            }

            if (lindungiPending) {
                cachedKeluarSaatIni
                    .filter { it.id in pendingKeluarIds || it.platNomor.uppercase(Locale.ROOT) in pendingKeluarPlats }
                    .forEach { pendingItem ->
                        val key = pendingItem.id.ifBlank { pendingItem.platNomor.uppercase(Locale.ROOT) }
                        val sudahAda = mapKeluar.values.any { existing ->
                            (pendingItem.id.isNotBlank() && existing.id == pendingItem.id) ||
                                (pendingItem.platNomor.isNotBlank() && existing.platNomor.equals(pendingItem.platNomor, true))
                        }
                        if (key.isNotBlank() && !sudahAda) {
                            mapKeluar[key] = pendingItem
                        }
                    }
            }

            val merged = mapKeluar.values.toList()
            if (merged.isNotEmpty() || (!lindungiPending && cachedKeluarSaatIni.isEmpty())) {
                saveCachedKeluar(uid, email, merged)
                merged
            } else {
                cachedKeluarSaatIni
            }
        } else {
            cachedKeluarSaatIni
        }

        val aktifCount = listMasuk.size
        val shiftCount = listMasuk.size + finalKeluar.size
        val pendapatan = finalKeluar.sumOf { it.tarif }

        DashboardSnapshot(
            daftarMasuk = listMasuk,
            daftarKeluar = finalKeluar,
            kendaraanAktifCount = aktifCount,
            masukShiftCount = shiftCount,
            pendapatanShift = pendapatan,
            sinkronKeluarBerhasil = sinkronOk
        )
    }

    private suspend fun fetchDaftarMasukSuspend(
        session: MasukFirebaseStore.OperatorSession
    ) = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        masukStore.ambilDaftarMasukDariD1(session) { daftar ->
            if (cont.isActive) cont.resume(daftar) {}
        }
    }

    private fun fetchDaftarKeluarSuspend(
        uid: String,
        email: String,
        token: String
    ): Pair<List<KendaraanLogItem>, Boolean> {
        val responseBody = runCatching {
            val params = mutableListOf("limit=200")
            if (uid.isNotBlank()) params.add("operator_uid=${URLEncoder.encode(uid, "UTF-8")}")
            if (email.isNotBlank()) params.add("operator_email=${URLEncoder.encode(email, "UTF-8")}")
            val endpoint = "$cleanBaseUrl/entries/transactions?${params.joinToString("&")}"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 12_000
                WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android_exit_main")
                if (token.isNotBlank()) {
                    setRequestProperty(WorkerApiAuth.HEADER_SESSION_TOKEN, token)
                }
            }
            val code = conn.responseCode
            val text = if (code in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else {
                ""
            }
            conn.disconnect()
            if (code in 200..299) text else null
        }.getOrNull() ?: return emptyList<KendaraanLogItem>() to false

        val root = runCatching { JSONObject(responseBody) }.getOrNull() ?: return emptyList<KendaraanLogItem>() to false
        val arr = root.optJSONArray("transactions") ?: root.optJSONArray("entries")
            ?: return emptyList<KendaraanLogItem>() to false

        val mapKeluar = linkedMapOf<String, KendaraanLogItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val id = obj.optString("id", obj.optString("kode_tiket", "")).trim()
            if (id.isBlank()) continue
            val statusRow = obj.optString("status", "KELUAR").trim().uppercase(Locale.ROOT)
            if (statusRow.isNotEmpty() && statusRow != "KELUAR" && statusRow != "SELESAI") continue

            val totalTagihan = obj.optLong(
                "total_tagihan",
                obj.optLong("biaya_parkir", 0L) + obj.optLong("biaya_denda", 0L)
            )
            val waktuKeluar = obj.optString("waktu_keluar", "").trim()
            val waktuMasuk = obj.optString("waktu_masuk", "").trim()
            val plat = obj.optString("plat_nomor", "").trim()

            mapKeluar[id] = KendaraanLogItem(
                id = id,
                platNomor = plat,
                jenisKendaraan = obj.optString("jenis_kendaraan", "").trim(),
                waktu = waktuKeluar.ifBlank { waktuMasuk },
                waktuMasuk = waktuMasuk,
                kodeBarcode = obj.optString("kode_tiket", "").trim(),
                formatBarcode = "",
                fotoKendaraanUrl = "",
                fotoKeluarUrl = obj.optString("foto_keluar_url", "").trim(),
                fotoKendaraanBase64 = "",
                gate = obj.optString("gate_keluar", obj.optString("kode_gate", "")).trim(),
                namaLokasi = obj.optString("nama_lokasi", "").trim(),
                tarif = totalTagihan,
                status = "KELUAR"
            )
        }
        return mapKeluar.values.toList() to true
    }

    fun shutdown() {
        runCatching {
            masukStore.javaClass.getMethod("shutdown").invoke(masukStore)
        }
    }

    companion object {
        private const val PREFS_KELUAR_CACHE = "eparkir_keluar_cache"
    }
}
