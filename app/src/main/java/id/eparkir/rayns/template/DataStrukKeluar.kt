package id.eparkir.rayns.template

import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar

data class DataStrukKeluar(
    val namaLokasi: String = "",
    val alamatLokasi: String = "",
    val kodeGate: String = "",
    val gateKeluar: String = "",
    val namaOperator: String = "",
    val labelTiket: String = "ID Tiket",
    val kodeTiket: String = "",
    val labelPlatNomor: String = "No. Polisi",
    val platNomor: String = "",
    val jenisKendaraan: String = "",
    val waktuMasuk: String = "",
    val waktuKeluar: String = "",
    val durasiTeks: String = "",
    val biayaParkir: Long = 0L,
    val biayaDenda: Long = 0L,
    val catatanPajak: String = "",
    val lebarKarakter: Int = 32,
    val pembayaran: DetailPembayaranKeluar = DetailPembayaranKeluar()
) {
    val biayaParkirAman: Long
        get() = biayaParkir.coerceAtLeast(0L)

    val biayaDendaAman: Long
        get() = biayaDenda.coerceAtLeast(0L)

    val totalTagihan: Long
        get() = biayaParkirAman + biayaDendaAman

    val lebarKarakterEfektif: Int
        get() = if (lebarKarakter >= 40) 48 else 32
}
