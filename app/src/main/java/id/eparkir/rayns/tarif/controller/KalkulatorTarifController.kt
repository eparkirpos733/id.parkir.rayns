package id.eparkir.rayns.tarif.controller

import id.eparkir.rayns.tarif.model.AturanTarifParkir
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.ceil

class KalkulatorTarifController {

    private val rupiahFormatter = NumberFormat.getNumberInstance(Locale("id", "ID"))

    fun hitungTotalTarif(
        jenisKendaraan: String,
        durasiMenit: Long,
        aturan: AturanTarifParkir,
        tiketHilang: Boolean = false
    ): Long {
        val adalahMobil = jenisKendaraan.trim().equals("MOBIL", ignoreCase = true) ||
            jenisKendaraan.trim().equals("CAR", ignoreCase = true)

        val tarifPertama = if (adalahMobil) aturan.tarifPertamaMobil else aturan.tarifPertamaMotor
        val tarifBerikutnya = if (adalahMobil) aturan.tarifBerikutnyaMobil else aturan.tarifBerikutnyaMotor
        val denda = if (tiketHilang) aturan.dendaTiketHilang else 0L

        if (durasiMenit <= 0L) {
            return denda
        }

        val totalJamDibulatkan = ceil(durasiMenit / 60.0).toLong().coerceAtLeast(1L)
        val jamBerikutnya = (totalJamDibulatkan - 1L).coerceAtLeast(0L)

        return tarifPertama + (jamBerikutnya * tarifBerikutnya) + denda
    }

    fun buatRingkasanSimulasi(
        jenisKendaraan: String,
        durasiMenit: Long,
        aturan: AturanTarifParkir,
        tiketHilang: Boolean = false
    ): String {
        val adalahMobil = jenisKendaraan.trim().equals("MOBIL", ignoreCase = true) ||
            jenisKendaraan.trim().equals("CAR", ignoreCase = true)
        val labelKendaraan = if (adalahMobil) "MOBIL (RODA 4)" else "MOTOR (RODA 2)"

        val tarifPertama = if (adalahMobil) aturan.tarifPertamaMobil else aturan.tarifPertamaMotor
        val tarifBerikutnya = if (adalahMobil) aturan.tarifBerikutnyaMobil else aturan.tarifBerikutnyaMotor
        val totalJam = if (durasiMenit > 0L) ceil(durasiMenit / 60.0).toLong().coerceAtLeast(1L) else 0L
        val jamBerikutnya = (totalJam - 1L).coerceAtLeast(0L)
        val biayaBerikutnya = jamBerikutnya * tarifBerikutnya
        val denda = if (tiketHilang) aturan.dendaTiketHilang else 0L
        val total = hitungTotalTarif(jenisKendaraan, durasiMenit, aturan, tiketHilang)

        return buildString {
            appendLine("==========================================")
            appendLine("SIMULASI KALKULATOR TARIF ENTERPRISE")
            appendLine("==========================================")
            appendLine("Kendaraan      : $labelKendaraan")
            appendLine("Durasi Aktual  : ${durasiMenit.coerceAtLeast(0L)} menit ($totalJam jam tagih)")
            appendLine("Tarif Jam 1    : ${formatRupiah(tarifPertama)}")
            appendLine("Jam Berikutnya : $jamBerikutnya x ${formatRupiah(tarifBerikutnya)} = ${formatRupiah(biayaBerikutnya)}")
            if (tiketHilang) {
                appendLine("Denda Hilang   : ${formatRupiah(denda)}")
            }
            appendLine("------------------------------------------")
            append("TOTAL TAGIHAN  : ${formatRupiah(total)}")
        }
    }

    fun formatRupiah(nominal: Long): String {
        return "Rp ${rupiahFormatter.format(nominal)}"
    }
}
