package id.eparkir.rayns.keluar.model

import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import id.eparkir.rayns.template.TemplateStrukKeluar

data class DetailKeluarState(
    val transaksiId: String = "",
    val operatorUid: String = "",
    val operatorEmail: String = "",
    val kodeTiket: String = "",
    val platNomor: String = "",
    val jenisKendaraan: String = "",
    val waktuMasuk: Long = 0L,
    val waktuKeluar: Long = 0L,
    val durasiJam: Int = 0,
    val tarifAwal: Long = 0L,
    val tarifPerJam: Long = 0L,
    val biayaParkir: Long = 0L,
    val biayaDenda: Long = 0L,
    val totalBiaya: Long = 0L,
    val kodeGate: String = "",
    val namaLokasi: String = "",
    val alamatLokasi: String = "",
    val metodePembayaran: MetodePembayaranKeluar = MetodePembayaranKeluar.TUNAI,
    val detailPembayaran: DetailPembayaranKeluar = DetailPembayaranKeluar(),
    val templateStruk: TemplateStrukKeluar = TemplateStrukKeluar.STANDAR_POS,
    val strukSiapCetak: String = "",
    val sudahLunas: Boolean = false
)
