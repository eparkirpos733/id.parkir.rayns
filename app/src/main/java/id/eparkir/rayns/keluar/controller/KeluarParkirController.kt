package id.eparkir.rayns.keluar.controller

import id.eparkir.rayns.keluar.model.DetailKeluarState
import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import id.eparkir.rayns.pembayaran.PembayaranKeluarController
import id.eparkir.rayns.template.CustomTemplateStruk
import id.eparkir.rayns.template.DataStrukKeluar
import id.eparkir.rayns.template.StrukKeluarFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class KeluarParkirController(
    private val pembayaranController: PembayaranKeluarController = PembayaranKeluarController(),
    private val strukFormatter: StrukKeluarFormatter = StrukKeluarFormatter()
) {
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).apply {
        isLenient = false
    }

    fun perbaruiMetodePembayaran(
        state: DetailKeluarState,
        metodeBaru: MetodePembayaranKeluar
    ): DetailKeluarState {
        val totalTagihan = (state.biayaParkir + state.biayaDenda).coerceAtLeast(state.totalBiaya)
        val detailDisiapkan = pembayaranController.siapkanUntukTagihan(
            current = state.detailPembayaran.copy(metode = metodeBaru),
            tagihanBaru = totalTagihan
        )
        return state.copy(
            totalBiaya = totalTagihan,
            metodePembayaran = metodeBaru,
            detailPembayaran = detailDisiapkan
        )
    }

    fun perbaruiDetailPembayaran(
        state: DetailKeluarState,
        detailBaru: DetailPembayaranKeluar
    ): DetailKeluarState {
        val totalTagihan = (state.biayaParkir + state.biayaDenda).coerceAtLeast(state.totalBiaya)
        val detailSinkron = pembayaranController.siapkanUntukTagihan(
            current = detailBaru.copy(metode = state.metodePembayaran),
            tagihanBaru = totalTagihan
        )
        return state.copy(
            totalBiaya = totalTagihan,
            detailPembayaran = detailSinkron
        )
    }

    fun bangunStrukSetelahBayar(
        state: DetailKeluarState,
        customTemplate: CustomTemplateStruk,
        lebarKarakter: Int = 32
    ): DetailKeluarState {
        val waktuKeluarLabel = if (state.waktuKeluar > 0L) dateFormat.format(Date(state.waktuKeluar)) else ""
        val waktuMasukLabel = if (state.waktuMasuk > 0L) dateFormat.format(Date(state.waktuMasuk)) else ""
        val durasiLabel = if (state.durasiJam > 0) "${state.durasiJam} Jam" else ""
        val totalTagihan = (state.biayaParkir + state.biayaDenda).coerceAtLeast(state.totalBiaya)
        val labelTiketEfektif = customTemplate.labelTiket.trim()
            .ifBlank { customTemplate.template.labelTiketDefault }

        val dataStruk = DataStrukKeluar(
            namaLokasi = state.namaLokasi,
            alamatLokasi = state.alamatLokasi.ifBlank { customTemplate.alamatGedung },
            kodeGate = state.kodeGate,
            gateKeluar = state.kodeGate,
            labelTiket = labelTiketEfektif,
            kodeTiket = state.kodeTiket,
            platNomor = state.platNomor,
            jenisKendaraan = state.jenisKendaraan,
            waktuMasuk = waktuMasukLabel,
            waktuKeluar = waktuKeluarLabel,
            durasiTeks = durasiLabel,
            biayaParkir = state.biayaParkir,
            biayaDenda = state.biayaDenda,
            catatanPajak = customTemplate.catatanTambahan,
            lebarKarakter = lebarKarakter,
            pembayaran = state.detailPembayaran.copy(
                metode = state.metodePembayaran,
                tagihanParkir = totalTagihan
            )
        )

        return state.copy(
            totalBiaya = totalTagihan,
            sudahLunas = true,
            strukSiapCetak = strukFormatter.format(customTemplate, dataStruk)
        )
    }
}
