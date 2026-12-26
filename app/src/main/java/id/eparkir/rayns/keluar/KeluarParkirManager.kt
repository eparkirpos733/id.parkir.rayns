package id.eparkir.rayns.keluar

import android.content.Context
import id.eparkir.rayns.keluar.config.KeluarFirebaseStore
import id.eparkir.rayns.model.JenisKendaraan
import id.eparkir.rayns.model.RingkasanKeluar
import id.eparkir.rayns.model.StatusTiket
import id.eparkir.rayns.model.TiketParkir
import id.eparkir.rayns.tarif.config.TarifFirebaseStore
import id.eparkir.rayns.tarif.controller.KalkulatorTarifController
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import kotlin.math.ceil

class KeluarParkirManager(
    context: Context,
    private val store: KeluarFirebaseStore = KeluarFirebaseStore(context = context),
    private val tarifStore: TarifFirebaseStore = TarifFirebaseStore(context),
    private val kalkulatorTarif: KalkulatorTarifController = KalkulatorTarifController()
) {
    constructor(
        context: Context,
        store: KeluarFirebaseStore,
        kalkulatorTarif: KalkulatorTarifController = KalkulatorTarifController()
    ) : this(
        context = context,
        store = store,
        tarifStore = TarifFirebaseStore(context),
        kalkulatorTarif = kalkulatorTarif
    )

    @Volatile
    private var aturanTarifCache: AturanTarifParkir? = null

    fun muatAturanTarif(
        paksaRefresh: Boolean = false,
        onLoaded: ((AturanTarifParkir?) -> Unit)? = null
    ) {
        val cached = aturanTarifCache
        if (!paksaRefresh && cached != null) {
            onLoaded?.invoke(cached)
            return
        }
        tarifStore.muat(
            onSukses = { aturan ->
                aturanTarifCache = aturan
                onLoaded?.invoke(aturan)
            },
            onGagal = { onLoaded?.invoke(aturanTarifCache) }
        )
    }

    fun terapkanAturanTarif(aturan: AturanTarifParkir?) {
        aturanTarifCache = aturan
    }

    fun muatLokasiAktif(onResult: (kodeGate: String, namaLokasi: String, alamatLokasi: String) -> Unit) =
        store.muatLokasiAktif(onResult)

    fun amatiKendaraanMasukAktif(
        onUpdate: (List<TiketParkir>) -> Unit,
        onError: (String) -> Unit
    ): Pair<Any, Any> =
        store.amatiKendaraanMasukAktif(onUpdate, onError)

    fun lepasListenerTransaksi(ref: Any, listener: Any) =
        store.lepasListenerTransaksi(ref, listener)

    fun hitungDurasiJam(waktuMasuk: Long, waktuKeluar: Long): Int {
        val masukEfektif = if (waktuMasuk > 0L) waktuMasuk else waktuKeluar
        val selisihMs = (waktuKeluar - masukEfektif).coerceAtLeast(0L)
        return ceil(selisihMs / 3_600_000.0).toInt().coerceAtLeast(1)
    }

    private fun aturanEfektif(jenis: JenisKendaraan, aturan: AturanTarifParkir?): Pair<Long, Long> {
        val rules = aturan ?: aturanTarifCache ?: AturanTarifParkir()
        val tarifPertama = if (jenis == JenisKendaraan.MOBIL) rules.tarifPertamaMobil else rules.tarifPertamaMotor
        val tarifBerikutnya = if (jenis == JenisKendaraan.MOBIL) rules.tarifBerikutnyaMobil else rules.tarifBerikutnyaMotor
        return tarifPertama to tarifBerikutnya
    }

    fun hitungTotalBiaya(
        tiket: TiketParkir,
        waktuKeluar: Long = System.currentTimeMillis(),
        aturan: AturanTarifParkir? = aturanTarifCache
    ): Long {
        val jenis = parseJenisKendaraan(tiket.jenisKendaraan)
        val rules = aturan ?: aturanTarifCache ?: AturanTarifParkir()
        val masukEfektif = if (tiket.waktuMasuk > 0L) tiket.waktuMasuk else waktuKeluar
        val selisihMs = (waktuKeluar - masukEfektif).coerceAtLeast(0L)
        val durasiMenit = if (selisihMs > 0L) ceil(selisihMs / 60_000.0).toLong() else 60L

        return kalkulatorTarif.hitungTotalTarif(
            jenisKendaraan = jenis.name,
            durasiMenit = durasiMenit,
            aturan = rules,
            tiketHilang = false
        )
    }

    fun buatRingkasanKeluar(
        tiket: TiketParkir,
        waktuKeluar: Long = System.currentTimeMillis(),
        aturan: AturanTarifParkir? = aturanTarifCache
    ): RingkasanKeluar {
        val jenis = parseJenisKendaraan(tiket.jenisKendaraan)
        val (tarifAwal, tarifPerJam) = aturanEfektif(jenis, aturan)
        val durasiJam = hitungDurasiJam(tiket.waktuMasuk, waktuKeluar)
        val totalBiaya = hitungTotalBiaya(tiket, waktuKeluar, aturan)

        return RingkasanKeluar(
            tiket = tiket,
            durasiJam = durasiJam,
            tarifAwal = tarifAwal,
            tarifPerJam = tarifPerJam,
            totalBiaya = totalBiaya,
            waktuKeluar = waktuKeluar
        )
    }

    fun cariTiketAktifByPlat(
        platNomor: String,
        onDitemukan: (RingkasanKeluar) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val platBersih = platNomor.trim().uppercase()
        if (platBersih.isEmpty()) {
            onGagal("Masukkan plat nomor atau kode tiket terlebih dahulu.")
            return
        }

        muatAturanTarif {
            store.cariTiketMasukByPlat(
                platBersih = platBersih,
                onHasil = { kandidat ->
                    if (kandidat == null) onGagal("Tiket aktif dengan plat/kode \"$platBersih\" tidak ditemukan.")
                    else onDitemukan(buatRingkasanKeluar(kandidat))
                },
                onError = { pesan -> onGagal(pesan.ifBlank { "Gagal mencari data kendaraan masuk." }) }
            )
        }
    }

    fun cariTiketAktifByBarcode(
        hasilScan: String,
        onDitemukan: (RingkasanKeluar) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val kodeBersih = hasilScan.trim().uppercase()
        if (kodeBersih.isEmpty()) {
            onGagal("Hasil scan barcode/QR kosong.")
            return
        }

        val tokenKandidat = buildList {
            add(kodeBersih)
            kodeBersih.split("\\s+|\\|".toRegex()).forEach { bagian ->
                val bersih = bagian.trim()
                if (bersih.length >= 4) add(bersih)
            }
            if (kodeBersih.contains("-")) {
                val tail = kodeBersih.substringAfterLast("-").trim()
                if (tail.length >= 5) add(tail)
            }
        }.distinct()

        muatAturanTarif {
            fun cobaCariUrutan(index: Int) {
                if (index >= tokenKandidat.size) {
                    onGagal("Tiket aktif untuk barcode \"$kodeBersih\" tidak ditemukan.")
                    return
                }
                store.cariTiketMasukByPlat(
                    platBersih = tokenKandidat[index],
                    onHasil = { kandidat ->
                        if (kandidat != null) onDitemukan(buatRingkasanKeluar(kandidat))
                        else cobaCariUrutan(index + 1)
                    },
                    onError = { pesan -> onGagal(pesan.ifBlank { "Gagal mencari tiket dari barcode." }) }
                )
            }
            cobaCariUrutan(0)
        }
    }

    fun cariTiketAktifDariTeksFotoPlat(
        teksTerbaca: String,
        daftarAktif: List<TiketParkir>,
        onDitemukan: (RingkasanKeluar) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val teksUpper = teksTerbaca.uppercase()
        val kompakTeks = teksUpper.replace("[^A-Z0-9]".toRegex(), "")
        if (kompakTeks.isEmpty()) {
            onGagal("Plat nomor tidak terbaca dari foto. Silakan coba lagi atau ketik manual.")
            return
        }

        val exactMatch = daftarAktif.firstOrNull { tiket ->
            val platKompak = tiket.platNomor.uppercase().replace("[^A-Z0-9]".toRegex(), "")
            platKompak.isNotEmpty() && kompakTeks == platKompak
        }

        val cocok = exactMatch ?: daftarAktif.firstOrNull { tiket ->
            val platKompak = tiket.platNomor.uppercase().replace("[^A-Z0-9]".toRegex(), "")
            platKompak.length >= 4 && kompakTeks.contains(platKompak)
        }

        if (cocok != null) {
            muatAturanTarif { onDitemukan(buatRingkasanKeluar(cocok)) }
            return
        }

        val polaPlat = Regex("[A-Z]{1,2}\\s*\\d{1,4}\\s*[A-Z]{0,3}").find(teksUpper)?.value?.trim().orEmpty()
        if (polaPlat.isNotEmpty()) {
            cariTiketAktifByPlat(
                platNomor = polaPlat,
                onDitemukan = onDitemukan,
                onGagal = { onGagal("Plat terdeteksi ($polaPlat), tetapi tidak ada di tiket masuk aktif.") }
            )
        } else {
            onGagal("Plat nomor tidak cocok dengan kendaraan masuk aktif.")
        }
    }

    fun prosesKeluarTiket(
        tiket: TiketParkir,
        waktuKeluarKustom: Long? = null,
        onSukses: (RingkasanKeluar) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        if (tiket.id.isBlank()) {
            onGagal("ID transaksi kendaraan tidak ditemukan.")
            return
        }

        muatAturanTarif {
            val waktuKeluar = waktuKeluarKustom
                ?: tiket.waktuKeluar?.takeIf { it > 0L }
                ?: System.currentTimeMillis()
            val ringkasan = buatRingkasanKeluar(tiket, waktuKeluar)
            val tiketSelesai = tiket.copy(
                waktuKeluar = waktuKeluar,
                totalBiaya = ringkasan.totalBiaya,
                status = StatusTiket.KELUAR.name
            )

            store.simpanTiketKeluar(
                tiketSelesai = tiketSelesai,
                tarifAwal = ringkasan.tarifAwal,
                tarifPerJam = ringkasan.tarifPerJam,
                onSuccess = {
                    tutupEntriAktifJikaAda(tiketSelesai.id)
                    onSukses(ringkasan.copy(tiket = tiketSelesai))
                },
                onFailure = { pesan -> onGagal(pesan.ifBlank { "Gagal memproses kendaraan keluar." }) }
            )
        }
    }

    private fun tutupEntriAktifJikaAda(transaksiId: String) {
        if (transaksiId.isBlank()) return
        val kandidatMethod = listOf(
            "hapusTiketMasukAktif",
            "tutupTiketMasukAktif",
            "hapusEntryAktif",
            "deleteEntryAktif"
        )
        for (namaMethod in kandidatMethod) {
            val dipanggil = runCatching {
                val method = store.javaClass.methods.firstOrNull {
                    it.name == namaMethod && it.parameterCount == 1 && it.parameterTypes[0] == String::class.java
                }
                if (method != null) {
                    method.invoke(store, transaksiId)
                    true
                } else {
                    false
                }
            }.getOrDefault(false)
            if (dipanggil) break
        }
    }

    private fun parseJenisKendaraan(raw: String): JenisKendaraan {
        val normal = raw.trim().uppercase()
        return runCatching { JenisKendaraan.valueOf(normal) }
            .getOrElse { if (normal.contains("MOBIL")) JenisKendaraan.MOBIL else JenisKendaraan.MOTOR }
    }
}
