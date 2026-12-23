package id.eparkir.rayns.template

import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import java.text.NumberFormat
import java.util.Locale

class StrukKeluarFormatter {

    private val rupiahFormat = NumberFormat.getNumberInstance(Locale("in", "ID"))

    private fun formatRp(nilai: Long): String = "Rp ${rupiahFormat.format(nilai)}"

    private fun ratakanBaris(teks: String, lebar: Int, perataan: PerataanTeksStruk): String {
        val bersih = teks.take(lebar)
        val sisaSpasi = (lebar - bersih.length).coerceAtLeast(0)
        return when (perataan) {
            PerataanTeksStruk.LEFT -> bersih
            PerataanTeksStruk.RIGHT -> " ".repeat(sisaSpasi) + bersih
            PerataanTeksStruk.CENTER -> {
                val kiri = sisaSpasi / 2
                val kanan = sisaSpasi - kiri
                " ".repeat(kiri) + bersih + " ".repeat(kanan)
            }
        }
    }

    private fun formatMultilineRataan(
        teks: String,
        lebar: Int,
        perataan: PerataanTeksStruk
    ): String {
        if (teks.isBlank()) return ""
        return teks.lines()
            .filter { it.isNotBlank() }
            .joinToString("\n") { baris ->
                ratakanBaris(baris.trim(), lebar, perataan)
            }
    }

    private fun formatLokasiBaris(
        nama: String,
        lebar: Int,
        perataan: PerataanTeksStruk
    ): String {
        return ratakanBaris(nama.trim(), lebar, perataan)
    }

    fun format(custom: CustomTemplateStruk, data: DataStrukKeluar): String {
        val template = custom.template
        val lebar = data.lebarKarakter.coerceIn(24, 48)
        val garisPenuh = "=".repeat(lebar)
        val garisTipis = "-".repeat(lebar)
        val garisBintang = "*".repeat(lebar)

        val judulRaw = custom.judul.ifBlank { template.judulDefault }.uppercase(Locale("id", "ID"))
        val judul = ratakanBaris(judulRaw, lebar, custom.rataJudul)

        val labelLokasi = custom.labelLokasi.ifBlank { template.labelLokasiDefault }
        val namaLokasiEfektif = data.namaLokasi.ifBlank {
            if (labelLokasi.isNotBlank() && labelLokasi != template.labelLokasiDefault) labelLokasi else ""
        }
        val alamatRaw = custom.alamatGedung.ifBlank { data.alamatLokasi }
        val alamat = formatMultilineRataan(alamatRaw, lebar, custom.rataAlamat)

        val catatan = custom.catatanTambahan.ifBlank { data.catatanPajak }
        val footer = custom.footer.ifBlank { template.footerDefault }
        val dataEfektif = data.copy(
            namaLokasi = namaLokasiEfektif,
            alamatLokasi = alamat,
            catatanPajak = catatan
        )
        val totalAkhir = dataEfektif.biayaParkir + if (template.tampilkanDenda) dataEfektif.biayaDenda else 0L
        val tampilkanDenda = template.tampilkanDenda || dataEfektif.biayaDenda > 0L

        return when (template) {
            // --- 4 MALL ---
            TemplateStrukKeluar.MALL_MODE_1 -> formatMallMode1(
                data = dataEfektif,
                judul = judul,
                labelLokasi = labelLokasi,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )
            TemplateStrukKeluar.MALL_MODE_2 -> formatMallMode2(
                data = dataEfektif,
                judul = judul,
                labelLokasi = labelLokasi,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar,
                garisTipis = garisTipis
            )
            TemplateStrukKeluar.MALL_MODE_3 -> formatMallMode3(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )
            TemplateStrukKeluar.MALL_MODE_4 -> formatMallMode4(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )

            // --- 5 RUKO ---
            TemplateStrukKeluar.RUKO_MODE_1 -> formatRukoMode1(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar,
                garisTipis = garisTipis
            )
            TemplateStrukKeluar.RUKO_MODE_2 -> formatRukoMode2(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar,
                garisTipis = garisTipis
            )
            TemplateStrukKeluar.RUKO_MODE_3 -> formatRukoMode3(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )
            TemplateStrukKeluar.RUKO_MODE_4 -> formatRukoMode4(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar,
                garisPenuh = garisPenuh
            )
            TemplateStrukKeluar.RUKO_MODE_5 -> formatRukoMode5(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )

            // --- 4 GEDUNG PERKANTORAN ---
            TemplateStrukKeluar.GEDUNG_MODE_1 -> formatGedungMode1(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )
            TemplateStrukKeluar.GEDUNG_MODE_2 -> formatGedungMode2(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )
            TemplateStrukKeluar.GEDUNG_MODE_3 -> formatGedungMode3(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )
            TemplateStrukKeluar.GEDUNG_MODE_4 -> formatGedungMode4(
                data = dataEfektif,
                judul = judul,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar
            )

            // --- GAYA LAINNYA ---
            TemplateStrukKeluar.BANK_KCP -> formatGayaBankKcp(
                data = dataEfektif,
                judul = judul,
                labelLokasi = labelLokasi,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar,
                garisPenuh = garisPenuh,
                garisTipis = garisTipis
            )

            TemplateStrukKeluar.UNIVERSITAS,
            TemplateStrukKeluar.KAMPUS_SEKOLAH,
            TemplateStrukKeluar.RUMAH_SAKIT_KLINIK -> formatGayaInstitusi(
                data = dataEfektif,
                judul = judul,
                labelLokasi = labelLokasi,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                tampilkanDenda = tampilkanDenda,
                lebar = lebar,
                garisBintang = garisBintang,
                garisTipis = garisTipis
            )

            TemplateStrukKeluar.MALL_KOMERSIAL,
            TemplateStrukKeluar.GEDUNG_PERKANTORAN -> formatGayaKomersial(
                data = dataEfektif,
                judul = judul,
                labelLokasi = labelLokasi,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                catatan = catatan,
                footer = footer,
                totalAkhir = totalAkhir,
                tampilkanDenda = tampilkanDenda,
                lebar = lebar,
                garisPenuh = garisPenuh,
                garisTipis = garisTipis
            )

            TemplateStrukKeluar.RINGKAS_KASIR,
            TemplateStrukKeluar.RUMAH_MAKAN,
            TemplateStrukKeluar.TOKO_MAINAN,
            TemplateStrukKeluar.PASAR_RAKYAT -> formatGayaRingkas(
                data = dataEfektif,
                judul = judul,
                labelLokasi = labelLokasi,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                tampilkanDenda = tampilkanDenda,
                lebar = lebar,
                garisTipis = garisTipis
            )

            TemplateStrukKeluar.KOREKSI_DENDA_TIKET -> formatGayaKoreksi(
                data = dataEfektif,
                judul = judul,
                labelLokasi = labelLokasi,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                lebar = lebar,
                garisPenuh = garisPenuh,
                garisTipis = garisTipis
            )

            TemplateStrukKeluar.STANDAR_POS -> formatGayaStandar(
                data = dataEfektif,
                judul = judul,
                labelLokasi = labelLokasi,
                rataLabelLokasi = custom.rataLabelLokasi,
                alamat = alamat,
                footer = footer,
                totalAkhir = totalAkhir,
                tampilkanDenda = tampilkanDenda,
                lebar = lebar,
                garisPenuh = garisPenuh,
                garisTipis = garisTipis
            )
        }
    }

    private fun barisLokasiTerformat(
        data: DataStrukKeluar,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        lebar: Int,
        maxVal: Int
    ): String? {
        if (data.namaLokasi.isNotBlank()) {
            val teks = "$labelLokasi : ${data.namaLokasi.take(maxVal)}"
            return ratakanBaris(teks, lebar, rataLabelLokasi)
        }
        if (labelLokasi.isNotBlank()) {
            return ratakanBaris(labelLokasi, lebar, rataLabelLokasi)
        }
        return null
    }

    // ================= MALL (1 - 4) =================
    private fun formatMallMode1(
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val headerMall = judul.ifBlank { ratakanBaris(data.namaLokasi.uppercase(Locale("id", "ID")), lebar, PerataanTeksStruk.LEFT) }
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val kodeAtauPlat = data.kodeTiket.ifBlank { data.platNomor }
        val gateMasuk = data.kodeGate
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate }

        return buildString {
            appendLine(headerMall)
            if (data.namaLokasi.isNotBlank() && data.namaLokasi.uppercase(Locale("id", "ID")) != headerMall.trim()) {
                appendLine(formatLokasiBaris(data.namaLokasi, lebar, rataLabelLokasi))
            } else if (labelLokasi.isNotBlank() && labelLokasi.uppercase(Locale("id", "ID")) != headerMall.trim() && labelLokasi != "Nama Mall") {
                appendLine(formatLokasiBaris(labelLokasi, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            appendLine(jenis.take(lebar))
            if (kodeAtauPlat.isNotBlank()) appendLine(kodeAtauPlat.take(lebar))
            if (data.waktuMasuk.isNotBlank()) {
                val suffix = if (gateMasuk.isNotBlank()) " - $gateMasuk" else ""
                appendLine("In       : ${data.waktuMasuk}$suffix")
            }
            if (data.waktuKeluar.isNotBlank()) {
                val suffix = if (gateKeluar.isNotBlank()) " - $gateKeluar" else ""
                appendLine("Out      : ${data.waktuKeluar}$suffix")
            }
            if (data.durasiTeks.isNotBlank()) {
                appendLine("Duration : ${data.durasiTeks}")
            }
            appendLine()
            appendLine("Biaya Parkir: ${formatRp(totalAkhir)}")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                appendLine("eMoney Balance: ${formatRp(data.pembayaran.saldoTersisa)}")
                if (data.pembayaran.nomorKartu.isNotBlank()) {
                    appendLine("eMoney CardNo : ${data.pembayaran.nomorKartu}")
                }
            }
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatMallMode2(
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int,
        garisTipis: String
    ): String {
        val headerMall = judul.ifBlank { ratakanBaris(data.namaLokasi.uppercase(Locale("id", "ID")), lebar, PerataanTeksStruk.LEFT) }
        return buildString {
            appendLine(headerMall)
            if (data.namaLokasi.isNotBlank() && data.namaLokasi.uppercase(Locale("id", "ID")) != headerMall.trim()) {
                appendLine(formatLokasiBaris(data.namaLokasi, lebar, rataLabelLokasi))
            } else if (labelLokasi.isNotBlank() && labelLokasi.uppercase(Locale("id", "ID")) != headerMall.trim() && labelLokasi != "Nama Mall") {
                appendLine(formatLokasiBaris(labelLokasi, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            if (data.kodeTiket.isNotBlank()) appendLine("Nota          : ${data.kodeTiket}")
            if (data.jenisKendaraan.isNotBlank()) {
                appendLine("Tiket Masuk   : ${data.jenisKendaraan.uppercase(Locale("id", "ID"))}")
            }
            if (data.waktuMasuk.isNotBlank()) appendLine("Tanggal Masuk : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Tanggal Keluar: ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks}")
            appendLine(garisTipis)
            appendLine("Rp. ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                if (data.pembayaran.nomorKartu.isNotBlank()) {
                    appendLine("NO KARTU   : ${data.pembayaran.nomorKartu}")
                }
                appendLine("Sisa Saldo : ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
        }.trimEnd()
    }

    private fun formatMallMode3(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val headerMall = judul.ifBlank { ratakanBaris(data.namaLokasi.uppercase(Locale("id", "ID")), lebar, PerataanTeksStruk.LEFT) }
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val gateMasuk = data.kodeGate.ifBlank { "-" }
        val gateKeluar = data.gateKeluar.ifBlank { "-" }
        val denda = if (data.biayaDenda > 0L) data.biayaDenda else 0L

        return buildString {
            appendLine(headerMall)
            if (data.namaLokasi.isNotBlank() && data.namaLokasi.uppercase(Locale("id", "ID")) != headerMall.trim()) {
                appendLine(formatLokasiBaris(data.namaLokasi, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            appendLine("$jenis : ${data.platNomor.ifBlank { data.kodeTiket }}")
            appendLine("IN     : $gateMasuk   OUT : $gateKeluar")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK  : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA   : ${data.durasiTeks}")
            appendLine("Sewa Parkir: Rp. ${rupiahFormat.format(data.biayaParkir)}")
            if (denda > 0L) {
                appendLine("Denda/Pajak: Rp. ${rupiahFormat.format(denda)}")
            }
            appendLine("Total      :")
            appendLine("Rp. ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) {
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatMallMode4(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val headerMall = judul.ifBlank { ratakanBaris(data.namaLokasi, lebar, PerataanTeksStruk.LEFT) }
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate }
        val kendaraanGabung = listOf(data.jenisKendaraan, data.platNomor)
            .filter { it.isNotBlank() }
            .joinToString(" \\ ")

        return buildString {
            appendLine(headerMall)
            if (data.namaLokasi.isNotBlank() && data.namaLokasi != headerMall.trim()) {
                appendLine(formatLokasiBaris(data.namaLokasi, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            if (data.kodeTiket.isNotBlank()) appendLine("Ticket No  : ${data.kodeTiket}")
            if (data.durasiTeks.isNotBlank()) appendLine("Duration   : ${data.durasiTeks}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Entry      : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Exit       : ${data.waktuKeluar}")
            if (gateKeluar.isNotBlank()) appendLine("Pos        : $gateKeluar")
            if (kendaraanGabung.isNotBlank()) appendLine("Kendaraan  : $kendaraanGabung")
            appendLine("Parking Fee")
            appendLine("Rp. ${rupiahFormat.format(totalAkhir)}")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                if (data.pembayaran.nomorKartu.isNotBlank()) {
                    appendLine("Card       : ${data.pembayaran.nomorKartu}")
                }
                appendLine("Saldo      : ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    // ================= RUKO (1 - 5) =================
    private fun formatRukoMode1(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int,
        garisTipis: String
    ): String {
        val header = judul.ifBlank { ratakanBaris(data.namaLokasi.uppercase(Locale("id", "ID")), lebar, PerataanTeksStruk.LEFT) }
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val plat = data.platNomor.ifBlank { data.kodeTiket }
        val gateIn = data.kodeGate.ifBlank { "-" }
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }

        return buildString {
            appendLine(header)
            if (data.namaLokasi.isNotBlank() && data.namaLokasi.uppercase(Locale("id", "ID")) != header.trim()) {
                appendLine(formatLokasiBaris(data.namaLokasi, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            appendLine("$jenis : $plat")
            appendLine("IN     : $gateIn   OUT : $gateOut")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK  : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA   : ${data.durasiTeks}")
            appendLine("Rp : ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                appendLine(garisTipis)
                if (data.pembayaran.nomorKartu.isNotBlank()) {
                    appendLine("CARD        : ${data.pembayaran.nomorKartu}")
                }
                appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(data.pembayaran.saldoAwal)}")
                appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
                if (data.kodeTiket.isNotBlank()) {
                    appendLine("            : ${data.kodeTiket}")
                }
            }
        }.trimEnd()
    }

    private fun formatRukoMode2(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int,
        garisTipis: String
    ): String {
        val header = judul.ifBlank { ratakanBaris(data.namaLokasi, lebar, PerataanTeksStruk.LEFT) }
        val nopolJenis = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID")))
            .filter { it.isNotBlank() }
            .joinToString(" - ")

        return buildString {
            appendLine(header)
            if (data.namaLokasi.isNotBlank() && data.namaLokasi != header.trim()) {
                appendLine(formatLokasiBaris(data.namaLokasi, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            if (data.namaOperator.isNotBlank()) {
                appendLine("Petugas : ${data.namaOperator.take((lebar - 10).coerceAtLeast(10))}")
            }
            appendLine()
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket   : ${data.kodeTiket}")
            if (nopolJenis.isNotBlank()) appendLine("Nopol   : $nopolJenis")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk   : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar  : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi  : ${data.durasiTeks}")
            appendLine("Tarif   : ${rupiahFormat.format(totalAkhir)}")
            appendLine(garisTipis)
            if (footer.isNotBlank()) appendLine(footer)
        }.trimEnd()
    }

    private fun formatRukoMode3(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val judulAtas = judul.ifBlank { ratakanBaris("STRUK BAYAR PARKIR", lebar, PerataanTeksStruk.LEFT) }
        val namaArea = data.namaLokasi.uppercase(Locale("id", "ID"))
        val jenisPlat = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID")))
            .filter { it.isNotBlank() }
            .joinToString(" - ")
        val gateIn = data.kodeGate.ifBlank { "-" }
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }
        val infoIn = listOf(gateIn, data.waktuMasuk).filter { it.isNotBlank() }.joinToString(" / ")
        val infoOut = listOf(gateOut, data.waktuKeluar).filter { it.isNotBlank() }.joinToString(" / ")

        return buildString {
            appendLine(judulAtas)
            appendLine()
            if (namaArea.isNotBlank() && namaArea != judulAtas.trim()) {
                appendLine(formatLokasiBaris(namaArea, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            if (data.kodeTiket.isNotBlank()) appendLine(data.kodeTiket.take(lebar))
            if (jenisPlat.isNotBlank()) {
                appendLine("NOPOL : ${jenisPlat.take((lebar - 8).coerceAtLeast(10))}")
            }
            if (infoIn.isNotBlank()) appendLine("IN    : $infoIn")
            if (infoOut.isNotBlank()) appendLine("OUT   : $infoOut")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA  : ${data.durasiTeks}")
            appendLine("BIAYA : Rp ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatRukoMode4(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int,
        garisPenuh: String
    ): String {
        val header = judul.ifBlank { ratakanBaris(data.namaLokasi.uppercase(Locale("id", "ID")), lebar, PerataanTeksStruk.LEFT) }
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate }
        val kendaraanLine = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID")))
            .filter { it.isNotBlank() }
            .joinToString(" - ")

        return buildString {
            appendLine(header)
            if (data.namaLokasi.isNotBlank() && data.namaLokasi.uppercase(Locale("id", "ID")) != header.trim()) {
                appendLine(formatLokasiBaris(data.namaLokasi, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine(garisPenuh)
            if (kendaraanLine.isNotBlank()) appendLine("        / $kendaraanLine")
            if (data.kodeTiket.isNotBlank()) appendLine("NOTA    : ${data.kodeTiket}")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK   : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR  : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("DURASI  : ${data.durasiTeks}")
            if (gateOut.isNotBlank()) appendLine("GERBANG : $gateOut")
            if (data.namaOperator.isNotBlank()) appendLine("PETUGAS : ${data.namaOperator}")
            appendLine("TARIF   : ${rupiahFormat.format(totalAkhir)}")
            appendLine(garisPenuh)
            if (footer.isNotBlank()) appendLine(footer)
        }.trimEnd()
    }

    private fun formatRukoMode5(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val judulAtas = judul.ifBlank { ratakanBaris("BUKTI PEMBAYARAN PARKIR", lebar, PerataanTeksStruk.LEFT) }
        val subLokasi = data.namaLokasi.uppercase(Locale("id", "ID"))
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val kodeAtauPlat = data.kodeTiket.ifBlank { data.platNomor }
        val gateIn = data.kodeGate
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate }

        return buildString {
            appendLine(judulAtas)
            if (subLokasi.isNotBlank() && subLokasi != judulAtas.trim()) {
                appendLine(formatLokasiBaris(subLokasi, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            if (kodeAtauPlat.isNotBlank()) {
                appendLine("$jenis : $kodeAtauPlat")
            }
            if (data.waktuMasuk.isNotBlank()) {
                val suffix = if (gateIn.isNotBlank()) "/$gateIn" else ""
                appendLine("Masuk       : ${data.waktuMasuk}$suffix")
            }
            if (data.waktuKeluar.isNotBlank()) {
                val suffix = if (gateOut.isNotBlank()) "/$gateOut" else ""
                appendLine("Keluar      : ${data.waktuKeluar}$suffix")
            }
            if (data.durasiTeks.isNotBlank()) {
                appendLine("Lama Parkir : ${data.durasiTeks}")
            }
            appendLine("Biaya Parkir: Rp. ${rupiahFormat.format(totalAkhir)}")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                if (data.pembayaran.nomorKartu.isNotBlank()) {
                    appendLine("No Kartu    : ${data.pembayaran.nomorKartu}")
                }
                appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(data.pembayaran.saldoAwal)}")
                appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            if (footer.isNotBlank()) {
                appendLine(footer)
            }
        }.trimEnd()
    }

    // ================= GEDUNG PERKANTORAN (1 - 4) =================
    private fun formatGedungMode1(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val namaGedung = data.namaLokasi.uppercase(Locale("id", "ID"))
        val gateMasuk = data.kodeGate.ifBlank { "-" }
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }
        val metodeLabel = when (data.pembayaran.metode) {
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> "FLAZZ / E-MONEY"
            MetodePembayaranKeluar.QRIS -> "QRIS"
            MetodePembayaranKeluar.TUNAI -> "TUNAI"
        }

        return buildString {
            if (judul.isNotBlank()) appendLine(judul)
            if (namaGedung.isNotBlank() && namaGedung != judul.trim()) {
                appendLine(formatLokasiBaris(namaGedung, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            if (data.kodeTiket.isNotBlank()) appendLine("No. Transaksi : ${data.kodeTiket}")
            if (data.pembayaran.nomorKartu.isNotBlank()) {
                appendLine("No. Kartu     : ${data.pembayaran.nomorKartu}")
            }
            if (data.jenisKendaraan.isNotBlank()) {
                appendLine("Jenis Kend.   : ${data.jenisKendaraan.uppercase(Locale("id", "ID"))}")
            }
            if (data.platNomor.isNotBlank()) appendLine("No. Polisi    : ${data.platNomor}")
            appendLine("Pintu Masuk   : $gateMasuk")
            if (data.waktuMasuk.isNotBlank()) appendLine("Waktu Masuk   : ${data.waktuMasuk}")
            appendLine("Pintu Keluar  : $gateKeluar")
            if (data.waktuKeluar.isNotBlank()) appendLine("Waktu Keluar  : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks}")
            appendLine()
            appendLine("Tarif Parkir  : ${formatRp(totalAkhir)}")
            appendLine("Metode Bayar  : $metodeLabel")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine("Sisa Saldo    : ${formatRp(data.pembayaran.saldoTersisa)}")
            }
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatGedungMode2(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val namaGedung = data.namaLokasi.uppercase(Locale("id", "ID"))
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "OUT-01" } }
        val operator = data.namaOperator.ifBlank { "SYSTEM" }
        val metodeLabel = when (data.pembayaran.metode) {
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> "PREPAID CARD"
            MetodePembayaranKeluar.QRIS -> "QRIS"
            MetodePembayaranKeluar.TUNAI -> "TUNAI"
        }

        return buildString {
            if (judul.isNotBlank()) appendLine(judul)
            if (namaGedung.isNotBlank() && namaGedung != judul.trim()) {
                appendLine(formatLokasiBaris(namaGedung, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            if (data.kodeTiket.isNotBlank()) appendLine("No. Resi   : ${data.kodeTiket}")
            if (data.jenisKendaraan.isNotBlank()) {
                appendLine("Jenis      : ${data.jenisKendaraan.uppercase(Locale("id", "ID"))}")
            }
            if (data.platNomor.isNotBlank()) appendLine("No. Plat   : ${data.platNomor}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk      : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar     : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Lama Parkir: ${data.durasiTeks}")
            appendLine("Pos Keluar : $gateKeluar / OPR: $operator")
            appendLine()
            appendLine("Biaya Parkir : ${formatRp(totalAkhir)}")
            appendLine()
            appendLine("Metode     : $metodeLabel")
            if (data.pembayaran.nomorKartu.isNotBlank()) {
                appendLine("No. Kartu  : ${data.pembayaran.nomorKartu}")
            }
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine("Sisa Saldo : ${formatRp(data.pembayaran.saldoTersisa)}")
            }
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatGedungMode3(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val namaGedung = data.namaLokasi.uppercase(Locale("id", "ID"))
        val gateMasuk = data.kodeGate.ifBlank { "-" }
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }
        val metodeLabel = when (data.pembayaran.metode) {
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> "FLAZZ / E-MONEY"
            MetodePembayaranKeluar.QRIS -> "QRIS"
            MetodePembayaranKeluar.TUNAI -> "TUNAI"
        }

        return buildString {
            if (judul.isNotBlank()) appendLine(judul)
            if (namaGedung.isNotBlank() && namaGedung != judul.trim()) {
                appendLine(formatLokasiBaris(namaGedung, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            if (data.kodeTiket.isNotBlank()) appendLine("ID Tiket     : ${data.kodeTiket}")
            if (data.jenisKendaraan.isNotBlank()) {
                appendLine("Kategori     : ${data.jenisKendaraan.uppercase(Locale("id", "ID"))}")
            }
            if (data.platNomor.isNotBlank()) appendLine("Plat Nomor   : ${data.platNomor}")
            appendLine("Gate Masuk   : $gateMasuk")
            if (data.waktuMasuk.isNotBlank()) appendLine("Waktu Masuk  : ${data.waktuMasuk}")
            appendLine("Gate Keluar  : $gateKeluar")
            if (data.waktuKeluar.isNotBlank()) appendLine("Waktu Keluar : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Total Durasi : ${data.durasiTeks}")
            appendLine()
            appendLine("Total Bayar  : ${formatRp(totalAkhir)}")
            appendLine("Pembayaran   : $metodeLabel")
            appendLine("Status       : LUNAS (PAID)")
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatGedungMode4(
        data: DataStrukKeluar,
        judul: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val namaGedung = data.namaLokasi.uppercase(Locale("id", "ID"))
        val gateMasuk = data.kodeGate.ifBlank { "-" }
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }
        val metodeLabel = when (data.pembayaran.metode) {
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> "KARTU UANG ELEKTRONIK"
            MetodePembayaranKeluar.QRIS -> "QRIS"
            MetodePembayaranKeluar.TUNAI -> "TUNAI"
        }

        return buildString {
            if (judul.isNotBlank()) appendLine(judul)
            if (namaGedung.isNotBlank() && namaGedung != judul.trim()) {
                appendLine(formatLokasiBaris(namaGedung, lebar, rataLabelLokasi))
            }
            if (alamat.isNotBlank()) appendLine(alamat)
            appendLine()
            if (data.kodeTiket.isNotBlank()) appendLine("No. Transaksi : ${data.kodeTiket}")
            if (data.pembayaran.nomorKartu.isNotBlank()) {
                appendLine("No. Kartu     : ${data.pembayaran.nomorKartu}")
            }
            if (data.jenisKendaraan.isNotBlank()) {
                appendLine("Kategori      : ${data.jenisKendaraan.uppercase(Locale("id", "ID"))}")
            }
            if (data.platNomor.isNotBlank()) appendLine("No. Polisi    : ${data.platNomor}")
            appendLine("Gate Masuk    : $gateMasuk")
            if (data.waktuMasuk.isNotBlank()) appendLine("Waktu Masuk   : ${data.waktuMasuk}")
            appendLine("Gate Keluar   : $gateKeluar")
            if (data.waktuKeluar.isNotBlank()) appendLine("Waktu Keluar  : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks}")
            appendLine()
            appendLine("Tarif Parkir  : ${formatRp(totalAkhir)}")
            appendLine("Metode        : $metodeLabel")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine("Sisa Saldo    : ${formatRp(data.pembayaran.saldoTersisa)}")
            }
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    // ================= GAYA LAINNYA =================
    private fun formatGayaBankKcp(
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int,
        garisPenuh: String,
        garisTipis: String
    ): String {
        val maxVal = (lebar - 12).coerceAtLeast(10)
        val outGate = data.gateKeluar.ifBlank { data.kodeGate }
        return buildString {
            appendLine(garisPenuh)
            if (judul.isNotBlank()) appendLine(judul)
            appendLine(garisPenuh)
            barisLokasiTerformat(data, labelLokasi, rataLabelLokasi, lebar, maxVal)?.let { appendLine(it) }
            if (alamat.isNotBlank()) appendLine(alamat)
            if (outGate.isNotBlank()) appendLine("Gate   : ${outGate.take(maxVal)}")
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            appendLine(garisTipis)
            if (data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            if (data.jenisKendaraan.isNotBlank()) appendLine("Jenis  : ${data.jenisKendaraan.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk  : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar : ${data.waktuKeluar.take(maxVal)}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi : ${data.durasiTeks.take(maxVal)}")
            appendLine(garisTipis)
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (footer.isNotBlank()) {
                appendLine(garisTipis)
                appendLine(footer)
            }
            append(garisPenuh)
        }
    }

    private fun formatGayaInstitusi(
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        tampilkanDenda: Boolean,
        lebar: Int,
        garisBintang: String,
        garisTipis: String
    ): String {
        val maxVal = (lebar - 13).coerceAtLeast(10)
        val outGate = data.gateKeluar.ifBlank { data.kodeGate }
        return buildString {
            appendLine(garisBintang)
            if (judul.isNotBlank()) appendLine("[ ${judul.trim().take((lebar - 4).coerceAtLeast(8))} ]")
            barisLokasiTerformat(data, labelLokasi, rataLabelLokasi, lebar, maxVal)?.let { appendLine(it) }
            if (alamat.isNotBlank()) {
                appendLine(alamat)
            }
            if (outGate.isNotBlank()) {
                appendLine("Pos Gate : ${outGate.take(maxVal)}")
            }
            appendLine(garisTipis)
            if (data.kodeTiket.isNotBlank()) appendLine("ID Tiket : ${data.kodeTiket.take(maxVal)}")
            if (data.platNomor.isNotBlank()) appendLine("No. Pol  : ${data.platNomor.take(maxVal)}")
            if (data.jenisKendaraan.isNotBlank()) appendLine("Kend.    : ${data.jenisKendaraan.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Tiba     : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar   : ${data.waktuKeluar.take(maxVal)}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi   : ${data.durasiTeks.take(maxVal)}")
            appendLine(garisTipis)
            if (tampilkanDenda) {
                appendLine("Tarif    : ${formatRp(data.biayaParkir)}")
                appendLine("Denda    : ${formatRp(data.biayaDenda)}")
            }
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (data.namaOperator.isNotBlank()) {
                appendLine("Petugas  : ${data.namaOperator.take(maxVal)}")
            }
            if (footer.isNotBlank()) {
                appendLine(garisTipis)
                appendLine(footer)
            }
            append(garisBintang)
        }
    }

    private fun formatGayaKomersial(
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        catatan: String,
        footer: String,
        totalAkhir: Long,
        tampilkanDenda: Boolean,
        lebar: Int,
        garisPenuh: String,
        garisTipis: String
    ): String {
        val maxVal = (lebar - 13).coerceAtLeast(10)
        return buildString {
            if (judul.isNotBlank()) appendLine(judul)
            barisLokasiTerformat(data, labelLokasi, rataLabelLokasi, lebar, maxVal)?.let { appendLine(it) }
            if (alamat.isNotBlank()) {
                appendLine(alamat)
            }
            appendLine(garisPenuh)
            if (data.kodeTiket.isNotBlank()) appendLine("No. Tiket : ${data.kodeTiket.take(maxVal)}")
            if (data.platNomor.isNotBlank()) appendLine("Plat No.  : ${data.platNomor.take(maxVal)}")
            if (data.jenisKendaraan.isNotBlank()) appendLine("Tipe Kend : ${data.jenisKendaraan.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Jam Masuk : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Jam Keluar: ${data.waktuKeluar.take(maxVal)}")
            if (data.durasiTeks.isNotBlank()) appendLine("Lama Park : ${data.durasiTeks.take(maxVal)}")
            appendLine(garisTipis)
            if (tampilkanDenda) {
                appendLine("Biaya     : ${formatRp(data.biayaParkir)}")
                appendLine("Denda     : ${formatRp(data.biayaDenda)}")
            }
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (catatan.isNotBlank()) {
                appendLine(catatan.take(lebar))
            }
            if (footer.isNotBlank()) {
                appendLine(garisTipis)
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatGayaRingkas(
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        tampilkanDenda: Boolean,
        lebar: Int,
        garisTipis: String
    ): String {
        val maxVal = (lebar - 10).coerceAtLeast(10)
        return buildString {
            if (judul.isNotBlank()) appendLine(judul)
            barisLokasiTerformat(data, labelLokasi.ifBlank { "Pos" }, rataLabelLokasi, lebar, maxVal)?.let { appendLine(it) }
            if (alamat.isNotBlank()) appendLine(alamat)
            val identitas = listOf(data.platNomor, data.jenisKendaraan)
                .filter { it.isNotBlank() }
                .joinToString(" | ")
            if (identitas.isNotBlank()) appendLine(identitas.take(lebar))
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk  : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar : ${data.waktuKeluar.take(maxVal)}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi : ${data.durasiTeks.take(maxVal)}")
            appendLine(garisTipis)
            if (tampilkanDenda) {
                appendLine("Parkir : ${formatRp(data.biayaParkir)}")
                appendLine("Denda  : ${formatRp(data.biayaDenda)}")
            }
            appendLine("Total  : ${formatRp(totalAkhir)}")
            when (data.pembayaran.metode) {
                MetodePembayaranKeluar.TUNAI -> {
                    appendLine("Bayar  : TUNAI")
                    data.pembayaran.uangDiterima?.let { diterima ->
                        appendLine("Tunai  : ${formatRp(diterima)}")
                        appendLine("Kembali: ${formatRp(data.pembayaran.kembalian)}")
                    }
                }
                MetodePembayaranKeluar.QRIS -> {
                    appendLine("Bayar  : QRIS")
                    if (data.pembayaran.nomorReferensiQris.isNotBlank()) {
                        appendLine("Ref    : ${data.pembayaran.nomorReferensiQris.take(maxVal)}")
                    }
                }
                MetodePembayaranKeluar.UANG_ELEKTRONIK -> {
                    appendLine("Bayar  : UANG ELEKTRONIK")
                    if (data.pembayaran.nomorKartu.isNotBlank()) {
                        appendLine("Kartu  : ${data.pembayaran.nomorKartu.take(maxVal)}")
                    }
                    appendLine("Saldo  : ${formatRp(data.pembayaran.saldoAwal)} -> ${formatRp(data.pembayaran.saldoTersisa)}")
                }
            }
            if (footer.isNotBlank()) {
                appendLine(garisTipis)
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatGayaKoreksi(
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int,
        garisPenuh: String,
        garisTipis: String
    ): String {
        val maxVal = (lebar - 14).coerceAtLeast(10)
        return buildString {
            appendLine(garisPenuh)
            if (judul.isNotBlank()) appendLine("!! ${judul.trim().take((lebar - 3).coerceAtLeast(8))}")
            appendLine(garisPenuh)
            barisLokasiTerformat(data, labelLokasi, rataLabelLokasi, lebar, maxVal)?.let { appendLine(it) }
            if (alamat.isNotBlank()) appendLine(alamat)
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket        : ${data.kodeTiket.take(maxVal)}")
            if (data.platNomor.isNotBlank()) appendLine("Plat         : ${data.platNomor.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk        : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar       : ${data.waktuKeluar.take(maxVal)}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi       : ${data.durasiTeks.take(maxVal)}")
            appendLine(garisTipis)
            appendLine("Biaya Parkir : ${formatRp(data.biayaParkir)}")
            appendLine("Denda/Koreksi: ${formatRp(data.biayaDenda)}")
            appendLine("Total Bayar  : ${formatRp(totalAkhir)}")
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (footer.isNotBlank()) {
                appendLine(garisTipis)
                appendLine(footer)
            }
            append(garisPenuh)
        }
    }

    private fun formatGayaStandar(
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        tampilkanDenda: Boolean,
        lebar: Int,
        garisPenuh: String,
        garisTipis: String
    ): String {
        val maxVal = (lebar - 10).coerceAtLeast(10)
        return buildString {
            appendLine(garisPenuh)
            if (judul.isNotBlank()) appendLine(judul)
            appendLine(garisPenuh)
            barisLokasiTerformat(data, labelLokasi, rataLabelLokasi, lebar, maxVal)?.let { appendLine(it) }
            if (alamat.isNotBlank()) appendLine(alamat)
            if (data.kodeGate.isNotBlank()) appendLine("Gate   : ${data.kodeGate.take(maxVal)}")
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            appendLine(garisTipis)
            if (data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            if (data.jenisKendaraan.isNotBlank()) appendLine("Jenis  : ${data.jenisKendaraan.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk  : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar : ${data.waktuKeluar.take(maxVal)}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi : ${data.durasiTeks.take(maxVal)}")
            appendLine(garisTipis)
            if (tampilkanDenda) {
                appendLine("Biaya Parkir : ${formatRp(data.biayaParkir)}")
                appendLine("Denda/Koreksi: ${formatRp(data.biayaDenda)}")
            }
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (data.namaOperator.isNotBlank()) {
                appendLine("Petugas: ${data.namaOperator.take(maxVal)}")
            }
            if (footer.isNotBlank()) {
                appendLine(garisTipis)
                appendLine(footer)
            }
            append(garisPenuh)
        }
    }

    private fun lampirkanPembayaranLengkap(
        sb: StringBuilder,
        data: DataStrukKeluar,
        totalAkhir: Long,
        maxVal: Int
    ) {
        when (data.pembayaran.metode) {
            MetodePembayaranKeluar.TUNAI -> {
                sb.appendLine("Bayar      : TUNAI")
                sb.appendLine("Total      : ${formatRp(totalAkhir)}")
                data.pembayaran.uangDiterima?.let { diterima ->
                    sb.appendLine("Tunai      : ${formatRp(diterima)}")
                    sb.appendLine("Kembali    : ${formatRp(data.pembayaran.kembalian)}")
                }
            }
            MetodePembayaranKeluar.QRIS -> {
                sb.appendLine("Bayar      : QRIS")
                if (data.pembayaran.namaMerchantQris.isNotBlank()) {
                    sb.appendLine("Merchant   : ${data.pembayaran.namaMerchantQris.take(maxVal)}")
                }
                if (data.pembayaran.nomorReferensiQris.isNotBlank()) {
                    sb.appendLine("Ref. QRIS  : ${data.pembayaran.nomorReferensiQris.take(maxVal)}")
                }
                sb.appendLine("Total      : ${formatRp(totalAkhir)}")
            }
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> {
                sb.appendLine("Bayar      : UANG ELEKTRONIK")
                if (data.pembayaran.nomorKartu.isNotBlank()) {
                    sb.appendLine("No. Kartu  : ${data.pembayaran.nomorKartu.take(maxVal)}")
                }
                sb.appendLine("Saldo Awal : ${formatRp(data.pembayaran.saldoAwal)}")
                val bayarKartu = if (data.pembayaran.pembayaranParkirKartu > 0L) {
                    data.pembayaran.pembayaranParkirKartu
                } else {
                    totalAkhir
                }
                sb.appendLine("Byr Parkir : ${formatRp(bayarKartu)}")
                sb.appendLine("Sisa Saldo : ${formatRp(data.pembayaran.saldoTersisa)}")
            }
        }
    }
}
