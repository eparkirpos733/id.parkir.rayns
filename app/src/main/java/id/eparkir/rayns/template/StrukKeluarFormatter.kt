package id.eparkir.rayns.template

import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import java.text.NumberFormat
import java.util.Locale

class StrukKeluarFormatter {

    private val rupiahFormat = NumberFormat.getNumberInstance(Locale("in", "ID"))

    private fun formatRp(nilai: Long): String = "Rp ${rupiahFormat.format(nilai)}"

    private fun formatJamSaja(waktu: String): String {
        val trimmed = waktu.trim()
        if (trimmed.isBlank()) return ""
        val parts = trimmed.split(Regex("\\s+"))
        return if (parts.size >= 2) parts.last() else trimmed
    }

    private fun samarkanTeksLokasi(teks: String, aktif: Boolean): String {
        if (!aktif || teks.isBlank()) return teks
        return teks.trim().split(Regex("\\s+")).joinToString(" ") { kata ->
            if (kata.length <= 2) kata.first() + "*"
            else kata.first() + "*".repeat((kata.length - 1).coerceAtMost(6))
        }
    }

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
    ): String = ratakanBaris(nama.trim(), lebar, perataan)

    private fun labelTiketEfektif(data: DataStrukKeluar, fallback: String): String =
        data.labelTiket.trim().ifBlank { fallback }

    private fun namaOperatorEfektif(custom: CustomTemplateStruk, data: DataStrukKeluar): String =
        custom.extra.namaOperatorDefault.trim().ifBlank { data.namaOperator.trim() }

    private fun appendLineIfNotBlank(sb: StringBuilder, line: String) {
        if (line.isNotBlank()) sb.appendLine(line)
    }

    private fun appendFeedLines(sb: StringBuilder, feedLines: Int) {
        val count = feedLines.coerceIn(0, 6)
        if (count > 0) {
            repeat(count) { sb.appendLine() }
        }
    }

    private fun appendFooterDenganSpasi(sb: StringBuilder, extra: ExtraTemplateConfig, footer: String) {
        if (!extra.tampilkanFooter || footer.isBlank()) return
        repeat(extra.spasiFooter.coerceIn(1, 5)) { sb.appendLine() }
        sb.appendLine(footer)
    }

    private fun appendBlokHeaderLokasiSubJudul(
        sb: StringBuilder,
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        alamat: String,
        lebar: Int,
        spasiSetelahLokasi: Int = 1
    ) {
        val extra = custom.extra
        val judulBersih = custom.judul.trim().uppercase(Locale("id", "ID"))

        if (extra.tampilkanJudul && judul.isNotBlank()) {
            sb.appendLine(judul)
        }

        val subHeader = extra.subHeader.trim().uppercase(Locale("id", "ID"))
        if (extra.tampilkanSubHeader && subHeader.isNotBlank()) {
            sb.appendLine(ratakanBaris(subHeader, lebar, extra.rataSubHeader))
        }

        val lokasiTampil = data.namaLokasi.trim().ifBlank { labelLokasi.trim() }
        if (extra.tampilkanLokasi && lokasiTampil.isNotBlank() && lokasiTampil.uppercase(Locale("id", "ID")) != judulBersih) {
            sb.appendLine(formatLokasiBaris(lokasiTampil, lebar, custom.rataLabelLokasi))
        }
        if (extra.tampilkanAlamat && alamat.isNotBlank()) {
            sb.appendLine(alamat)
        }
        repeat(spasiSetelahLokasi.coerceAtLeast(1)) {
            sb.appendLine()
        }
        val subJudul = custom.subJudulDokumen.trim().uppercase(Locale("id", "ID"))
        if (extra.tampilkanSubJudul && subJudul.isNotBlank()) {
            sb.appendLine(ratakanBaris(subJudul, lebar, custom.rataSubJudul))
            sb.appendLine()
        }
    }

    fun format(
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        samarkanLokasi: Boolean = false
    ): String {
        val template = custom.template
        val extra = custom.extra
        val lebarEfektif = if (extra.lebarKertasMm == 80 && data.lebarKarakter == 32) 48 else data.lebarKarakter
        val lebar = lebarEfektif.coerceIn(24, 48)
        val showLine = custom.tampilkanGaris

        val charGarisCustom = extra.karakterGaris.trim().firstOrNull()
        val garisPenuh = if (showLine) (charGarisCustom?.toString() ?: "=").repeat(lebar) else ""
        val garisTipis = if (showLine) (charGarisCustom?.toString() ?: "-").repeat(lebar) else ""
        val garisBintang = if (showLine) (charGarisCustom?.toString() ?: "*").repeat(lebar) else ""

        val judulSumber = samarkanTeksLokasi(custom.judul.trim(), samarkanLokasi)
        val judulRaw = judulSumber.uppercase(Locale("id", "ID"))
        val judul = if (judulRaw.isNotBlank()) ratakanBaris(judulRaw, lebar, custom.rataJudul) else ""

        val labelLokasi = samarkanTeksLokasi(custom.labelLokasi.trim(), samarkanLokasi)
        val namaLokasiRaw = data.namaLokasi.trim().ifBlank { labelLokasi }
        val namaLokasiEfektif = samarkanTeksLokasi(namaLokasiRaw, samarkanLokasi)

        val alamatRaw = custom.alamatGedung.trim().ifBlank { data.alamatLokasi.trim() }
        val alamat = formatMultilineRataan(alamatRaw, lebar, custom.rataAlamat)

        val gateMasukEfektif = if (extra.tampilkanGate) data.kodeGate.ifBlank { custom.kodeGate.ifBlank { template.kodeGateDefault } } else ""
        val gateKeluarEfektif = if (extra.tampilkanGate) data.gateKeluar.ifBlank {
            extra.gateKeluarDefault.ifBlank { gateMasukEfektif }
        } else ""
        val labelTiketFinal = data.labelTiket.trim().ifBlank {
            custom.labelTiket.trim().ifBlank { template.labelTiketDefault }
        }
        val operatorFinal = namaOperatorEfektif(custom, data)

        val catatan = custom.catatanTambahan.ifBlank { data.catatanPajak }
        val footer = custom.footer.trim()
        val dataEfektif = data.copy(
            namaLokasi = namaLokasiEfektif,
            alamatLokasi = alamat,
            kodeGate = gateMasukEfektif,
            gateKeluar = gateKeluarEfektif,
            namaOperator = operatorFinal,
            labelTiket = labelTiketFinal,
            catatanPajak = catatan
        )

        val tampilkanDenda = extra.tampilkanDenda || template.tampilkanDenda || dataEfektif.biayaDenda > 0L
        val biayaParkirEfektif = if (extra.tampilkanBiayaParkir) dataEfektif.biayaParkir else 0L
        val dendaEfektif = if (tampilkanDenda) dataEfektif.biayaDenda else 0L
        val totalAkhir = biayaParkirEfektif + dendaEfektif

        val hasil = when (template) {
            TemplateStrukKeluar.MALL_MODE_1 -> formatMallMode1(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.MALL_MODE_2 -> formatMallMode2(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar, garisTipis)
            TemplateStrukKeluar.MALL_MODE_3 -> formatMallMode3(custom, dataEfektif, judul, alamat, footer, totalAkhir, tampilkanDenda, lebar)
            TemplateStrukKeluar.MALL_MODE_4 -> formatMallMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.RUKO_MODE_1 -> formatRukoMode1(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisTipis)
            TemplateStrukKeluar.RUKO_MODE_2 -> formatRukoMode2(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisTipis)
            TemplateStrukKeluar.RUKO_MODE_3 -> formatRukoMode3(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.RUKO_MODE_4 -> formatRukoMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisPenuh)
            TemplateStrukKeluar.RUKO_MODE_5 -> formatRukoMode5(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.GEDUNG_MODE_1,
            TemplateStrukKeluar.GEDUNG_MODE_2,
            TemplateStrukKeluar.GEDUNG_MODE_3,
            TemplateStrukKeluar.GEDUNG_MODE_4 -> formatGedungMode1(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.BANK_KCP -> formatGayaBankKcp(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar, garisPenuh, garisTipis)
            TemplateStrukKeluar.UNIVERSITAS,
            TemplateStrukKeluar.KAMPUS_SEKOLAH,
            TemplateStrukKeluar.RUMAH_SAKIT_KLINIK -> formatGayaInstitusi(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, tampilkanDenda, lebar, garisBintang, garisTipis)
            TemplateStrukKeluar.MALL_KOMERSIAL,
            TemplateStrukKeluar.GEDUNG_PERKANTORAN -> formatGayaKomersial(custom, dataEfektif, judul, labelLokasi, alamat, catatan, footer, totalAkhir, tampilkanDenda, lebar, garisPenuh, garisTipis)
            TemplateStrukKeluar.RINGKAS_KASIR,
            TemplateStrukKeluar.RUMAH_MAKAN,
            TemplateStrukKeluar.TOKO_MAINAN,
            TemplateStrukKeluar.PASAR_RAKYAT -> formatGayaRingkas(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, tampilkanDenda, lebar, garisTipis)
            TemplateStrukKeluar.KOREKSI_DENDA_TIKET -> formatGayaKoreksi(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar, garisPenuh, garisTipis)
            TemplateStrukKeluar.STANDAR_POS -> formatGayaStandar(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, tampilkanDenda, lebar, garisPenuh, garisTipis)
        }

        val denganSpasiBaris = if (extra.spasiBaris > 1) {
            val sep = "\n".repeat(extra.spasiBaris)
            hasil.lines().joinToString(sep)
        } else {
            hasil
        }

        return if (extra.feedLines > 0) {
            buildString {
                append(denganSpasiBaris.trimEnd())
                appendFeedLines(this, extra.feedLines)
            }
        } else {
            denganSpasiBaris
        }
    }

    private fun formatMallMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val extra = custom.extra
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val kodeAtauPlat = data.kodeTiket.ifBlank { data.platNomor }
        val gateMasuk = data.kodeGate.trim()
        val gateKeluar = data.gateKeluar.trim().ifBlank { gateMasuk }
        val maxVal = (lebar - 11).coerceAtLeast(6)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanPlatNomor) appendLine(jenis.take(lebar))
            if (extra.tampilkanTiket && kodeAtauPlat.isNotBlank()) {
                val lbl = labelTiketEfektif(data, "ID Tiket")
                appendLine("$lbl : ${kodeAtauPlat.take((lebar - lbl.length - 3).coerceAtLeast(6))}")
            }
            if (extra.tampilkanGate && extra.tampilkanGateInOut && gateMasuk.isNotBlank()) {
                appendLine("${extra.labelGateMasuk.take(8).padEnd(8)} : ${gateMasuk.take(maxVal)}")
            }
            if (data.waktuMasuk.isNotBlank()) appendLine("In       : ${data.waktuMasuk.take(maxVal)}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && gateKeluar.isNotBlank()) {
                appendLine("${extra.labelGateKeluar.take(8).padEnd(8)} : ${gateKeluar.take(maxVal)}")
            }
            if (data.waktuKeluar.isNotBlank()) appendLine("Out      : ${formatJamSaja(data.waktuKeluar).take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(8).padEnd(8)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("${extra.labelDurasi.take(8).padEnd(8)} : ${data.durasiTeks}")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) { appendLine(); appendLine("${extra.labelBiayaParkir}: ${formatRp(totalAkhir)}") }
            if (extra.tampilkanInfoKartu && data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                appendLine("eMoney Balance: ${formatRp(data.pembayaran.saldoTersisa)}")
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("eMoney CardNo : ${data.pembayaran.nomorKartu}")
            }
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatMallMode2(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisTipis: String): String {
        val extra = custom.extra
        val labelNota = labelTiketEfektif(data, "Nota")
        val maxVal = (lebar - 16).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("${labelNota.take(13).padEnd(13)} : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.jenisKendaraan.isNotBlank()) appendLine("Tiket Masuk   : ${data.jenisKendaraan.uppercase(Locale("id", "ID")).take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Tgl Masuk     : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Tgl Keluar    : ${data.waktuKeluar.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(13).padEnd(13)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks.take(maxVal)}")
            appendLineIfNotBlank(this, garisTipis)
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Rp. ${rupiahFormat.format(totalAkhir)}")
            if (extra.tampilkanInfoKartu && data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("NO KARTU   : ${data.pembayaran.nomorKartu}")
                appendLine("Sisa Saldo : ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatMallMode3(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int): String {
        val extra = custom.extra
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val gateMasuk = data.kodeGate.ifBlank { "-" }
        val gateKeluar = data.gateKeluar.ifBlank { gateMasuk }
        val denda = if (tampilkanDenda) data.biayaDenda else 0L
        val maxVal = (lebar - 11).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanPlatNomor) appendLine("$jenis : ${data.platNomor.ifBlank { data.kodeTiket }}".take(lebar))
            if (extra.tampilkanGate && extra.tampilkanGateInOut) {
                appendLine("Gate In  : ${gateMasuk.take(maxVal)}")
                appendLine("Gate Out : ${gateKeluar.take(maxVal)}")
            }
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK    : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR   : ${formatJamSaja(data.waktuKeluar).take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(8).padEnd(8)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("LAMA     : ${data.durasiTeks.take(maxVal)}")
            if (extra.tampilkanBiayaParkir) appendLine("Sewa     : Rp. ${rupiahFormat.format(data.biayaParkir)}")
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(8).padEnd(8)} : Rp. ${rupiahFormat.format(denda)}")
            if (extra.tampilkanBiayaParkir || tampilkanDenda) appendLine("Total    : Rp. ${rupiahFormat.format(totalAkhir)}")
            if (extra.catatanDenda.isNotBlank()) appendLine(extra.catatanDenda.take(lebar))
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatMallMode4(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val extra = custom.extra
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate }
        val labelTicket = labelTiketEfektif(data, "Ticket No")
        val kendaraanGabung = listOf(data.jenisKendaraan, data.platNomor).filter { it.isNotBlank() }.joinToString(" \\ ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("${labelTicket.take(10).padEnd(10)} : ${data.kodeTiket}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Duration   : ${data.durasiTeks}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Entry      : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Exit       : ${data.waktuKeluar}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && gateKeluar.isNotBlank()) appendLine("Pos        : $gateKeluar")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(10).padEnd(10)} : ${data.namaOperator}")
            if (extra.tampilkanPlatNomor && kendaraanGabung.isNotBlank()) appendLine("Kendaraan  : $kendaraanGabung")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Parking Fee\nRp. ${rupiahFormat.format(totalAkhir)}")
            if (extra.tampilkanInfoKartu && data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("Card       : ${data.pembayaran.nomorKartu}")
                appendLine("Saldo      : ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatRukoMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisTipis: String): String {
        val extra = custom.extra
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val plat = data.platNomor.ifBlank { data.kodeTiket }
        val gateIn = data.kodeGate.ifBlank { "-" }
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }
        val maxVal = (lebar - 10).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanPlatNomor) appendLine("$jenis : $plat")
            if (extra.tampilkanGate && extra.tampilkanGateInOut) appendLine("IN     : $gateIn   OUT : $gateOut")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK  : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR : ${data.waktuKeluar.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(6).padEnd(6)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("LAMA   : ${data.durasiTeks.take(maxVal)}")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Rp : ${rupiahFormat.format(totalAkhir)}")
            if (extra.tampilkanInfoKartu && data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                appendLineIfNotBlank(this, garisTipis)
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("CARD        : ${data.pembayaran.nomorKartu}")
                appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(data.pembayaran.saldoAwal)}")
                appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatRukoMode2(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisTipis: String): String {
        val extra = custom.extra
        val lblTiket = labelTiketEfektif(data, "Tiket").take(7).padEnd(7)
        val nopolJenis = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(7).padEnd(7)} : ${data.namaOperator.take((lebar - 10).coerceAtLeast(10))}")
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("$lblTiket : ${data.kodeTiket}")
            if (extra.tampilkanPlatNomor && nopolJenis.isNotBlank()) appendLine("${extra.labelPlatNomor.take(7).padEnd(7)} : $nopolJenis")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk   : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar  : ${data.waktuKeluar}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi  : ${data.durasiTeks}")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Tarif   : ${rupiahFormat.format(totalAkhir)}")
            appendLineIfNotBlank(this, garisTipis)
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatRukoMode3(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val extra = custom.extra
        val jenisPlat = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        val infoIn = listOf(data.kodeGate.ifBlank { "-" }, data.waktuMasuk).filter { it.isNotBlank() }.joinToString(" / ")
        val infoOut = listOf(data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }, data.waktuKeluar).filter { it.isNotBlank() }.joinToString(" / ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("${labelTiketEfektif(data, "Tiket")}: ${data.kodeTiket}".take(lebar))
            if (extra.tampilkanPlatNomor && jenisPlat.isNotBlank()) appendLine("NOPOL : ${jenisPlat.take((lebar - 8).coerceAtLeast(10))}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && infoIn.isNotBlank()) appendLine("IN    : $infoIn")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && infoOut.isNotBlank()) appendLine("OUT   : $infoOut")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("OPR   : ${data.namaOperator}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("LAMA  : ${data.durasiTeks}")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("BIAYA : Rp ${rupiahFormat.format(totalAkhir)}")
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatRukoMode4(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisPenuh: String): String {
        val extra = custom.extra
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate }
        val lblNota = labelTiketEfektif(data, "NOTA").take(7).padEnd(7)
        val kendaraanLine = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            appendLineIfNotBlank(this, garisPenuh)
            if (extra.tampilkanPlatNomor && kendaraanLine.isNotBlank()) appendLine("        / $kendaraanLine")
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("$lblNota : ${data.kodeTiket}")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK   : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR  : ${data.waktuKeluar}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("DURASI  : ${data.durasiTeks}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && gateOut.isNotBlank()) appendLine("GERBANG : $gateOut")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("PETUGAS : ${data.namaOperator}")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("TARIF   : ${rupiahFormat.format(totalAkhir)}")
            appendLineIfNotBlank(this, garisPenuh)
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatRukoMode5(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val extra = custom.extra
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val kodeAtauPlat = data.kodeTiket.ifBlank { data.platNomor }
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanPlatNomor && kodeAtauPlat.isNotBlank()) appendLine("$jenis : $kodeAtauPlat")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk       : ${data.waktuMasuk}${if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) "/${data.kodeGate}" else ""}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar      : ${data.waktuKeluar}${if (extra.tampilkanGate && extra.tampilkanGateInOut && data.gateKeluar.isNotBlank()) "/${data.gateKeluar}" else ""}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Petugas     : ${data.namaOperator}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Lama Parkir : ${data.durasiTeks}")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Biaya Parkir: Rp. ${rupiahFormat.format(totalAkhir)}")
            if (extra.tampilkanInfoKartu && data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("No Kartu    : ${data.pembayaran.nomorKartu}")
                appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(data.pembayaran.saldoAwal)}")
                appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatGedungMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val extra = custom.extra
        val lblTrx = labelTiketEfektif(data, "No. Transaksi").take(13).padEnd(13)
        val maxVal = (lebar - 16).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("$lblTrx : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.jenisKendaraan.isNotBlank()) appendLine("Jenis Kend.   : ${data.jenisKendaraan.uppercase(Locale("id", "ID")).take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("No. Polisi    : ${data.platNomor.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Waktu Masuk   : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Waktu Keluar  : ${data.waktuKeluar.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(13).padEnd(13)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks.take(maxVal)}")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) { appendLine(); appendLine("Tarif Parkir  : ${formatRp(totalAkhir)}") }
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatGayaBankKcp(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisPenuh: String, garisTipis: String): String {
        val extra = custom.extra
        val maxVal = (lebar - 12).coerceAtLeast(10)
        return buildString {
            appendLineIfNotBlank(this, garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) appendLine("Gate   : ${data.kodeGate.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir  : ${data.namaOperator.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk  : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar : ${data.waktuKeluar.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi : ${data.durasiTeks.take(maxVal)}")
            appendLineIfNotBlank(this, garisTipis)
            lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal)
            appendFooterDenganSpasi(this, extra, footer)
            if (garisPenuh.isNotBlank()) { appendLine(); append(garisPenuh) }
        }
    }

    private fun formatGayaInstitusi(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisBintang: String, garisTipis: String): String {
        val extra = custom.extra
        val maxVal = (lebar - 13).coerceAtLeast(10)
        return buildString {
            appendLineIfNotBlank(this, garisBintang)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("ID Tiket : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("No. Pol  : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) appendLine("Gate     : ${data.kodeGate.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir    : ${data.namaOperator.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Tiba     : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar   : ${data.waktuKeluar.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi   : ${data.durasiTeks.take(maxVal)}")
            appendLineIfNotBlank(this, garisTipis)
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(8).padEnd(8)} : ${formatRp(data.biayaDenda)}")
            lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal)
            if (extra.catatanDenda.isNotBlank()) appendLine(extra.catatanDenda.take(lebar))
            appendFooterDenganSpasi(this, extra, footer)
            if (garisBintang.isNotBlank()) { appendLine(); append(garisBintang) }
        }
    }

    private fun formatGayaKomersial(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, catatan: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisPenuh: String, garisTipis: String): String {
        val extra = custom.extra
        val maxVal = (lebar - 13).coerceAtLeast(10)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            appendLineIfNotBlank(this, garisPenuh)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("Tiket     : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("Plat No.  : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) appendLine("Gate      : ${data.kodeGate.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir     : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi    : ${data.durasiTeks.take(maxVal)}")
            appendLineIfNotBlank(this, garisTipis)
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(9).padEnd(9)} : ${formatRp(data.biayaDenda)}")
            lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal)
            if (catatan.isNotBlank()) appendLine(catatan.take(lebar))
            if (extra.catatanDenda.isNotBlank()) appendLine(extra.catatanDenda.take(lebar))
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatGayaRingkas(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisTipis: String): String {
        val extra = custom.extra
        val maxVal = (lebar - 10).coerceAtLeast(10)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir  : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi : ${data.durasiTeks.take(maxVal)}")
            appendLineIfNotBlank(this, garisTipis)
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(6).padEnd(6)} : ${formatRp(data.biayaDenda)}")
            if (extra.tampilkanBiayaParkir || tampilkanDenda) appendLine("Total  : ${formatRp(totalAkhir)}")
            if (extra.catatanDenda.isNotBlank()) appendLine(extra.catatanDenda.take(lebar))
            appendFooterDenganSpasi(this, extra, footer)
        }.trimEnd()
    }

    private fun formatGayaKoreksi(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisPenuh: String, garisTipis: String): String {
        val extra = custom.extra
        val maxVal = (lebar - 14).coerceAtLeast(10)
        return buildString {
            appendLineIfNotBlank(this, garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("Tiket        : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir        : ${data.namaOperator.take(maxVal)}")
            appendLineIfNotBlank(this, garisTipis)
            if (extra.tampilkanBiayaParkir) appendLine("${extra.labelBiayaParkir.take(12).padEnd(12)} : ${formatRp(data.biayaParkir)}")
            appendLine("${extra.labelDenda.take(13).padEnd(13)}: ${formatRp(data.biayaDenda)}")
            lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal)
            if (extra.catatanDenda.isNotBlank()) appendLine(extra.catatanDenda.take(lebar))
            appendFooterDenganSpasi(this, extra, footer)
            if (garisPenuh.isNotBlank()) { appendLine(); append(garisPenuh) }
        }
    }

    private fun formatGayaStandar(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisPenuh: String, garisTipis: String): String {
        val extra = custom.extra
        val maxVal = (lebar - 10).coerceAtLeast(10)
        val lblTiket = labelTiketEfektif(data, "Tiket").take(6).padEnd(6)
        val lblPlat = extra.labelPlatNomor.trim().ifBlank { "Plat" }.take(6).padEnd(6)
        val lblOpr = extra.labelOperator.trim().ifBlank { "Kasir" }.take(6).padEnd(6)
        val lblDurasi = extra.labelDurasi.trim().ifBlank { "Durasi" }.take(6).padEnd(6)
        return buildString {
            appendLineIfNotBlank(this, garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("$lblTiket : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("$lblPlat : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) {
                appendLine("${extra.labelGateMasuk.take(6).padEnd(6)} : ${data.kodeGate.take(maxVal)}")
                if (data.gateKeluar.isNotBlank() && data.gateKeluar != data.kodeGate) {
                    appendLine("${extra.labelGateKeluar.take(6).padEnd(6)} : ${data.gateKeluar.take(maxVal)}")
                }
            }
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("$lblOpr : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("$lblDurasi : ${data.durasiTeks.take(maxVal)}")
            appendLineIfNotBlank(this, garisTipis)
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(6).padEnd(6)} : ${formatRp(data.biayaDenda)}")
            if (extra.tampilkanBiayaParkir || tampilkanDenda) lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal)
            if (extra.catatanDenda.isNotBlank()) appendLine(extra.catatanDenda.take(lebar))
            appendFooterDenganSpasi(this, extra, footer)
            if (garisPenuh.isNotBlank()) { appendLine(); append(garisPenuh) }
        }
    }

    private fun lampirkanPembayaranLengkap(
        sb: StringBuilder,
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        totalAkhir: Long,
        maxVal: Int
    ) {
        when (data.pembayaran.metode) {
            MetodePembayaranKeluar.TUNAI -> {
                sb.appendLine("Bayar      : TUNAI")
                if (custom.extra.tampilkanBiayaParkir || data.biayaDenda > 0L) {
                    sb.appendLine("Total      : ${formatRp(totalAkhir)}")
                }
                data.pembayaran.uangDiterima?.let { diterima ->
                    sb.appendLine("Tunai      : ${formatRp(diterima)}")
                    sb.appendLine("Kembali    : ${formatRp(data.pembayaran.kembalian)}")
                }
            }
            MetodePembayaranKeluar.QRIS -> {
                sb.appendLine("Bayar      : QRIS")
                if (data.pembayaran.nomorReferensiQris.isNotBlank()) sb.appendLine("Ref. QRIS  : ${data.pembayaran.nomorReferensiQris.take(maxVal)}")
                if (custom.extra.tampilkanBiayaParkir || data.biayaDenda > 0L) {
                    sb.appendLine("Total      : ${formatRp(totalAkhir)}")
                }
            }
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> {
                sb.appendLine("Bayar      : UANG ELEKTRONIK")
                if (custom.extra.tampilkanInfoKartu) {
                    if (data.pembayaran.nomorKartu.isNotBlank()) sb.appendLine("No. Kartu  : ${data.pembayaran.nomorKartu.take(maxVal)}")
                    sb.appendLine("Saldo Awal : ${formatRp(data.pembayaran.saldoAwal)}")
                    sb.appendLine("Sisa Saldo : ${formatRp(data.pembayaran.saldoTersisa)}")
                }
            }
        }
    }
}
