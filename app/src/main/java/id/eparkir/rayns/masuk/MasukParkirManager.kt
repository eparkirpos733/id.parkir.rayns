package id.eparkir.rayns.masuk

import android.content.Context
import id.eparkir.rayns.masuk.config.MasukFirebaseStore
import id.eparkir.rayns.masuk.model.TransaksiMasukItem
import id.eparkir.rayns.tarif.model.AturanTarifParkir

class MasukParkirManager(
    context: Context? = null,
    private val store: MasukFirebaseStore = MasukFirebaseStore(context = context)
) {
    private var activePolling: MasukFirebaseStore.PollingHandle? = null

    fun catatTiketMasuk(
        platNomor: String,
        jenisKendaraan: String,
        waktuMasuk: String,
        waktuMasukMillis: Long,
        kodeBarcode: String,
        formatBarcode: String,
        fotoKendaraanUrl: String,
        fotoKendaraanBase64: String = "",
        kodeGate: String,
        namaLokasi: String,
        alamatLokasi: String,
        aturanTarif: AturanTarifParkir,
        onSukses: (TransaksiMasukItem) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val platBersih = platNomor.trim().uppercase()
        if (platBersih.isEmpty()) {
            onGagal("Plat nomor wajib diisi")
            return
        }
        if (jenisKendaraan.isBlank()) {
            onGagal("Jenis kendaraan wajib dipilih")
            return
        }
        if (kodeGate.isBlank() || namaLokasi.isBlank()) {
            onGagal("Lokasi/gate aktif belum tersedia")
            return
        }

        val key = store.buatIdTransaksiBaru()
        val tarifAwal = if (jenisKendaraan.equals("Mobil", ignoreCase = true)) {
            aturanTarif.tarifPertamaMobil
        } else {
            aturanTarif.tarifPertamaMotor
        }

        val itemBaru = TransaksiMasukItem(
            id = key,
            platNomor = platBersih,
            jenisKendaraan = jenisKendaraan,
            waktuMasuk = waktuMasuk,
            waktuMasukMillis = waktuMasukMillis,
            kodeBarcode = kodeBarcode.trim().uppercase(),
            formatBarcode = formatBarcode.trim().uppercase(),
            fotoKendaraanUrl = fotoKendaraanUrl.trim(),
            fotoKendaraanBase64 = fotoKendaraanBase64,
            kodeGate = kodeGate.trim(),
            namaLokasi = namaLokasi.trim(),
            alamatLokasi = alamatLokasi.trim(),
            tarifAwal = tarifAwal,
            status = "MASUK",
            tercetak = false
        )

        store.simpanTransaksiMasuk(
            item = itemBaru,
            onSukses = { onSukses(itemBaru) },
            onGagal = onGagal
        )
    }

    fun tandaiStrukTercetak(
        tiketId: String,
        onSukses: () -> Unit = {},
        onGagal: (pesan: String) -> Unit = {}
    ) {
        store.tandaiStrukTercetak(tiketId, onSukses, onGagal)
    }

    fun mulaiPollingTiketAktif(
        onUpdate: (List<TransaksiMasukItem>) -> Unit,
        onError: (pesan: String) -> Unit = {}
    ) {
        activePolling?.stop()
        activePolling = store.mulaiPollingKendaraanMasukAktif(onUpdate, onError)
    }

    fun hentikanPolling() {
        activePolling?.stop()
        activePolling = null
    }
}
