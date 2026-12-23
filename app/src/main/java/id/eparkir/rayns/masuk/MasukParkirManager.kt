package id.eparkir.rayns.masuk

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import id.eparkir.rayns.masuk.config.MasukFirebaseStore
import id.eparkir.rayns.masuk.model.TransaksiMasukItem
import id.eparkir.rayns.tarif.model.AturanTarifParkir

class MasukParkirManager(
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance(),
    private val store: MasukFirebaseStore = MasukFirebaseStore(database)
) {
    private val transaksiRef = database.getReference("parking_transactions")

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
            onGagal("Lokasi/gate aktif di Firebase belum tersedia")
            return
        }

        val key = store.buatIdTransaksiBaru()
        if (key == null) {
            onGagal("Gagal membuat ID transaksi baru")
            return
        }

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

    fun amatiTiketAktif(
        onUpdate: (List<TransaksiMasukItem>) -> Unit,
        onError: (pesan: String) -> Unit
    ): ValueEventListener {
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val daftar = mutableListOf<TransaksiMasukItem>()
                for (child in snapshot.children) {
                    val status = child.child("status").getValue(String::class.java).orEmpty()
                    if (status.equals("MASUK", ignoreCase = true)) {
                        daftar.add(
                            TransaksiMasukItem(
                                id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty(),
                                platNomor = child.child("platNomor").getValue(String::class.java).orEmpty(),
                                jenisKendaraan = child.child("jenisKendaraan").getValue(String::class.java).orEmpty(),
                                waktuMasuk = child.child("waktuMasuk").getValue(String::class.java).orEmpty(),
                                waktuMasukMillis = child.child("waktuMasukMillis").getValue(Long::class.java) ?: 0L,
                                kodeBarcode = child.child("kodeBarcode").getValue(String::class.java).orEmpty(),
                                formatBarcode = child.child("formatBarcode").getValue(String::class.java).orEmpty(),
                                fotoKendaraanUrl = child.child("fotoKendaraanUrl").getValue(String::class.java).orEmpty(),
                                fotoKendaraanBase64 = child.child("fotoKendaraanBase64").getValue(String::class.java).orEmpty(),
                                kodeGate = child.child("kodeGate").getValue(String::class.java).orEmpty(),
                                namaLokasi = child.child("namaLokasi").getValue(String::class.java).orEmpty(),
                                alamatLokasi = child.child("alamatLokasi").getValue(String::class.java).orEmpty(),
                                tarifAwal = child.child("tarifAwal").getValue(Long::class.java) ?: 0L,
                                status = status,
                                tercetak = child.child("tercetak").getValue(Boolean::class.java) ?: false
                            )
                        )
                    }
                }
                onUpdate(daftar.sortedByDescending { it.waktuMasukMillis })
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }
        transaksiRef.addValueEventListener(listener)
        return listener
    }

    fun lepasListener(listener: ValueEventListener) {
        transaksiRef.removeEventListener(listener)
    }
}
