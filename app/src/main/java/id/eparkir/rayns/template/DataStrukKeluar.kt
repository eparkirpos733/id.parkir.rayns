package id.eparkir.rayns.template

import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar

data class DataStrukKeluar(
    val namaLokasi: String = "",
    val alamatLokasi: String = "",
    val kodeGate: String = "",
    val gateKeluar: String = "",
    val namaOperator: String = "",
    val shiftKasir: String = "",
    val labelTiket: String = "ID Tiket",
    val kodeTiket: String = "",
    val nomorTiketAsal: String = "",
    val labelPlatNomor: String = "No. Polisi",
    val platNomor: String = "",
    val jenisKendaraan: String = "",
    val waktuMasuk: String = "",
    val waktuKeluar: String = "",
    val durasiTeks: String = "",
    val tarifDasar: Long = 0L,
    val tarifProgresif: Long = 0L,
    val diskon: Long = 0L,
    val biayaParkir: Long = 0L,
    val biayaDenda: Long = 0L,
    val pajakNominal: Long = 0L,
    val catatanPajak: String = "",
    val statusLunas: Boolean = true,
    val alasanKoreksi: String = "",
    val selisihBayar: Long = 0L,
    val nomorKartu: String = "",
    val jenisKartu: String = "",
    val saldoAwal: Long = 0L,
    val saldoTerpakai: Long = 0L,
    val sisaSaldo: Long = 0L,
    val referensiQris: String = "",
    val lebarKarakter: Int = 32,
    val pembayaran: DetailPembayaranKeluar = DetailPembayaranKeluar()
) {
    val biayaParkirAman: Long
        get() = biayaParkir.coerceAtLeast(0L)

    val biayaDendaAman: Long
        get() = biayaDenda.coerceAtLeast(0L)

    val totalTagihan: Long
        get() = (biayaParkirAman + biayaDendaAman + pajakNominal.coerceAtLeast(0L) - diskon.coerceAtLeast(0L))
            .coerceAtLeast(0L)

    val lebarKarakterEfektif: Int
        get() = if (lebarKarakter >= 40) 48 else 32
}
