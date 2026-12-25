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
)
