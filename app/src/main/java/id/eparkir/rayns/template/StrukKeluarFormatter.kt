package id.eparkir.rayns.template

import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BarisStrukTerformat(
    val teks: String,
    val bold: Boolean = false
)

class StrukKeluarFormatter {

    private val rupiahFormat = NumberFormat.getNumberInstance(Locale("in", "ID"))
    private val fullDateTimeFmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))

    private fun formatRp(nilai: Long): String = "Rp ${rupiahFormat.format(nilai)}"

    private fun lebarEfektif(custom: CustomTemplateStruk, data: DataStrukKeluar): Int {
        val base = if (custom.extra.lebarKertasMm == 80 && data.lebarKarakter == 32) 48 else data.lebarKarakter
        return base.coerceIn(24, 48)
    }

    private fun normalisasiTanggalWaktuLengkap(waktu: String): String {
        val trimmed = waktu.trim()
        if (trimmed.isBlank()) return fullDateTimeFmt.format(Date())
        if (Regex("""\d{2}/\d{2}/\d{4}\s+\d{2}:\d{2}:\d{2}""").containsMatchIn(trimmed)) return trimmed
        val patterns = listOf(
            "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "dd-MM-yyyy HH:mm:ss",
            "dd-MM-yyyy HH:mm"
        )
        for (p in patterns) {
            try {
                val parsed = SimpleDateFormat(p, Locale("id", "ID")).parse(trimmed)
                if (parsed != null) return fullDateTimeFmt.format(parsed)
            } catch (_: Exception) {
            }
        }
        return if (Regex("""\d{2}:\d{2}(:\d{2})?""").matches(trimmed)) {
            val today = SimpleDateFormat("dd/MM/yyyy", Locale("id", "ID")).format(Date())
            val jamDetik = if (trimmed.length == 5) "$trimmed:00" else trimmed
            "$today $jamDetik"
        } else {
            trimmed
        }
    }

    private fun samarkanTeksLokasi(teks: String, aktif: Boolean): String {
        if (!aktif || teks.isBlank()) return teks
        return teks.trim().split(Regex("\\s+")).joinToString(" ") { kata ->
            if (kata.length <= 2) kata.first() + "*"
            else kata.first() + "*".repeat((kata.length - 1).coerceAtMost(6))
        }
    }

    fun ratakanBaris(teks: String, lebar: Int, perataan: PerataanTeksStruk): String {
        val bersih = teks.trim()
        if (bersih.isEmpty()) return ""
        val dipotong = if (bersih.length > lebar) bersih.take(lebar) else bersih
        val sisaSpasi = (lebar - dipotong.length).coerceAtLeast(0)
        return when (perataan) {
            PerataanTeksStruk.LEFT -> dipotong
            PerataanTeksStruk.RIGHT -> " ".repeat(sisaSpasi) + dipotong
            PerataanTeksStruk.CENTER -> {
                val kiri = sisaSpasi / 2
                val kanan = sisaSpasi - kiri
                " ".repeat(kiri) + dipotong + " ".repeat(kanan)
            }
        }
    }

    private fun pecahBaris(teks: String, lebar: Int): List<String> {
        val bersih = teks.trim()
        if (bersih.isEmpty() || lebar <= 4) return listOf(bersih)
        val kataList = bersih.split(Regex("\\s+"))
        val hasil = mutableListOf<String>()
        val sb = StringBuilder()
        for (kata in kataList) {
            if (kata.length > lebar) {
                if (sb.isNotEmpty()) { hasil.add(sb.toString()); sb.clear() }
                var idx = 0
                while (idx < kata.length) {
                    val end = (idx + lebar).coerceAtMost(kata.length)
                    hasil.add(kata.substring(idx, end))
                    idx = end
                }
                continue
            }
            val butuhSpasi = if (sb.isEmpty()) 0 else 1
            if (sb.length + butuhSpasi + kata.length <= lebar) {
                if (butuhSpasi > 0) sb.append(' ')
                sb.append(kata)
            } else {
                hasil.add(sb.toString())
                sb.clear()
                sb.append(kata)
            }
        }
        if (sb.isNotEmpty()) hasil.add(sb.toString())
        return hasil
    }

    private fun appendWrapped(sb: StringBuilder, teks: String, lebar: Int) {
        pecahBaris(teks, lebar).forEach { sb.appendLine(it) }
    }

    private fun formatMultilineRataan(teks: String, lebar: Int, perataan: PerataanTeksStruk): String {
        if (teks.isBlank()) return ""
        return teks.lines()
            .filter { it.isNotBlank() }
            .flatMap { baris -> pecahBaris(baris.trim(), lebar) }
            .joinToString("\n") { baris -> ratakanBaris(baris, lebar, perataan) }
    }

    private fun formatLokasiBaris(nama: String, lebar: Int, perataan: PerataanTeksStruk): String =
        ratakanBaris(nama.trim(), lebar, perataan)

    private fun labelTiketEfektif(data: DataStrukKeluar, fallback: String): String =
        data.labelTiket.trim().ifBlank { fallback }

    private fun namaOperatorEfektif(custom: CustomTemplateStruk, data: DataStrukKeluar): String =
        custom.extra.namaOperatorDefault.trim().ifBlank { data.namaOperator.trim() }

    private fun appendLineIfNotBlank(sb: StringBuilder, line: String) {
        if (line.isNotBlank()) sb.appendLine(line)
    }

    private fun garisEfektif(custom: CustomTemplateStruk, lebar: Int, fallbackChar: String = "-"): String {
        if (!custom.tampilkanGaris) return ""
        val ch = custom.extra.karakterGaris.trim().firstOrNull()?.toString() ?: fallbackChar
        return ch.repeat(lebar)
    }

    private fun appendGarisLokasi(sb: StringBuilder, custom: CustomTemplateStruk, lebar: Int) {
        if (!custom.tampilkanGaris || !custom.extra.garisSetelahLokasi) return
        val garis = garisEfektif(custom, lebar, "-")
        if (garis.isNotBlank()) sb.appendLine(garis)
    }

    private fun appendGarisDurasi(sb: StringBuilder, custom: CustomTemplateStruk, lebar: Int) {
        if (!custom.tampilkanGaris || !custom.extra.garisSetelahDurasi) return
        val garis = garisEfektif(custom, lebar, "-")
        if (garis.isNotBlank()) sb.appendLine(garis)
    }

    private fun appendFeedLines(sb: StringBuilder, feedLines: Int) {
        val count = feedLines.coerceIn(0, 6)
        if (count > 0) repeat(count) { sb.appendLine() }
    }

    private fun appendDisclaimerJikaAktif(sb: StringBuilder, extra: ExtraTemplateConfig, lebar: Int) {
        if (!extra.tampilkanDisclaimer || extra.teksDisclaimer.isBlank()) return
        sb.appendLine()
        extra.teksDisclaimer.lines().forEach { baris ->
            if (baris.isNotBlank()) {
                pecahBaris(baris.trim(), lebar).forEach { chunk ->
                    sb.appendLine(ratakanBaris(chunk, lebar, extra.rataDisclaimer))
                }
            }
        }
    }

    private fun appendFooterDenganSpasi(
        sb: StringBuilder,
        extra: ExtraTemplateConfig,
        footer: String,
        lebar: Int,
        rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER
    ) {
        appendDisclaimerJikaAktif(sb, extra, lebar)
        if (!extra.tampilkanFooter || footer.isBlank()) return
        repeat(extra.spasiFooter.coerceIn(1, 5)) { sb.appendLine() }
        footer.lines().forEach { baris ->
            if (baris.isNotBlank()) {
                pecahBaris(baris.trim(), lebar).forEach { chunk ->
                    sb.appendLine(ratakanBaris(chunk, lebar, rataFooter))
                }
            }
        }
    }

    private fun appendWaktuMasukKeluar(
        sb: StringBuilder,
        extra: ExtraTemplateConfig,
        data: DataStrukKeluar,
        labelWidth: Int,
        maxVal: Int
    ) {
        val lblMasuk = extra.labelMasuk.trim().ifBlank { "Masuk" }.take(labelWidth).padEnd(labelWidth)
        val lblKeluar = extra.labelKeluar.trim().ifBlank { "Keluar" }.take(labelWidth).padEnd(labelWidth)
        val masukStr = normalisasiTanggalWaktuLengkap(data.waktuMasuk)
        val keluarRaw = normalisasiTanggalWaktuLengkap(data.waktuKeluar)
        val keluarStr = if (extra.formatJamSajaKeluar) {
            keluarRaw.substringAfter(' ', keluarRaw)
        } else {
            keluarRaw
        }
        sb.appendLine("$lblMasuk : ${masukStr.take(maxVal)}")
        sb.appendLine("$lblKeluar : ${keluarStr.take(maxVal)}")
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
        if (extra.tampilkanJudul && judul.isNotBlank()) sb.appendLine(judul)
        val subHeader = extra.subHeader.trim().uppercase(Locale("id", "ID"))
        if (extra.tampilkanSubHeader && subHeader.isNotBlank()) {
            sb.appendLine(ratakanBaris(subHeader, lebar, extra.rataSubHeader))
        }
        val lokasiTampil = labelLokasi.trim().ifBlank { data.namaLokasi.trim() }
        if (extra.tampilkanLokasi && lokasiTampil.isNotBlank()) {
            sb.appendLine(formatLokasiBaris(lokasiTampil, lebar, custom.rataLabelLokasi))
        }
        if (extra.tampilkanAlamat && alamat.isNotBlank()) sb.appendLine(alamat)
        repeat(spasiSetelahLokasi.coerceAtLeast(1)) { sb.appendLine() }
        appendGarisLokasi(sb, custom, lebar)
        val subJudul = custom.subJudulDokumen.trim().uppercase(Locale("id", "ID"))
        if (extra.tampilkanSubJudul && subJudul.isNotBlank()) {
            sb.appendLine(ratakanBaris(subJudul, lebar, custom.rataSubJudul))
            sb.appendLine()
        }
    }

    private fun appendDetailPembayaranModeKhusus(
        sb: StringBuilder,
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        totalAkhir: Long,
        garisTipis: String = "",
        modeGaya: String = "STANDARD"
    ) {
        val extra = custom.extra
        val kolom = extra.kolomMetode(data.pembayaran.metode)
        if (!kolom.aktif) return

        when (data.pembayaran.metode) {
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> {
                if (!extra.tampilkanInfoKartu) return
                val kartu = data.pembayaran.nomorKartu.ifBlank { data.nomorKartu }
                val saldoAwal = if (data.pembayaran.saldoAwal > 0L) data.pembayaran.saldoAwal else data.saldoAwal
                val adaDataKartu = kartu.isNotBlank() ||
                    saldoAwal > 0L ||
                    data.pembayaran.saldoTersisaDieditManual ||
                    data.saldoTerpakai > 0L
                if (!adaDataKartu) return

                val sisa = if (data.pembayaran.saldoTersisaDieditManual) {
                    data.pembayaran.saldoTersisa
                } else {
                    (saldoAwal - totalAkhir).coerceAtLeast(0L)
                }
                when (modeGaya) {
                    "MALL_1" -> {
                        sb.appendLine()
                        sb.appendLine("Metode      : ${kolom.label}")
                        if (extra.tampilkanJenisKartu && data.jenisKartu.isNotBlank()) sb.appendLine("Jenis Kartu : ${data.jenisKartu}")
                        if (kartu.isNotBlank()) sb.appendLine("No. Kartu   : $kartu")
                        if (saldoAwal > 0L) sb.appendLine("Saldo Awal  : ${formatRp(saldoAwal)}")
                        if (extra.tampilkanSaldoTerpakai && data.saldoTerpakai > 0L) sb.appendLine("Terpakai    : ${formatRp(data.saldoTerpakai)}")
                        if (saldoAwal > 0L || data.pembayaran.saldoTersisaDieditManual) sb.appendLine("Sisa Saldo  : ${formatRp(sisa)}")
                    }
                    "MALL_2" -> {
                        sb.appendLine()
                        sb.appendLine("Metode     : ${kolom.label}")
                        if (kartu.isNotBlank()) sb.appendLine("NO KARTU   : $kartu")
                        if (saldoAwal > 0L) sb.appendLine("Saldo Awal : ${rupiahFormat.format(saldoAwal)}")
                        if (saldoAwal > 0L || data.pembayaran.saldoTersisaDieditManual) sb.appendLine("Sisa Saldo : ${rupiahFormat.format(sisa)}")
                    }
                    "MALL_4" -> {
                        sb.appendLine("Method     : ${kolom.label}")
                        if (kartu.isNotBlank()) sb.appendLine("Card       : $kartu")
                        if (saldoAwal > 0L) sb.appendLine("Init Bal   : ${rupiahFormat.format(saldoAwal)}")
                        if (saldoAwal > 0L || data.pembayaran.saldoTersisaDieditManual) sb.appendLine("Saldo      : ${rupiahFormat.format(sisa)}")
                    }
                    "RUKO_1" -> {
                        sb.appendLine()
                        appendLineIfNotBlank(sb, garisTipis)
                        sb.appendLine("METODE      : ${kolom.label}")
                        if (kartu.isNotBlank()) sb.appendLine("CARD        : $kartu")
                        if (saldoAwal > 0L) sb.appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(saldoAwal)}")
                        if (saldoAwal > 0L || data.pembayaran.saldoTersisaDieditManual) sb.appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(sisa)}")
                    }
                    "RUKO_5" -> {
                        sb.appendLine("Metode      : ${kolom.label}")
                        if (kartu.isNotBlank()) sb.appendLine("No Kartu    : $kartu")
                        if (saldoAwal > 0L) sb.appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(saldoAwal)}")
                        if (saldoAwal > 0L || data.pembayaran.saldoTersisaDieditManual) sb.appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(sisa)}")
                    }
                    else -> {
                        sb.appendLine("Metode      : ${kolom.label}")
                        if (kartu.isNotBlank()) sb.appendLine("No. Kartu   : $kartu")
                        if (saldoAwal > 0L) sb.appendLine("Saldo Awal  : ${formatRp(saldoAwal)}")
                        if (saldoAwal > 0L || data.pembayaran.saldoTersisaDieditManual) sb.appendLine("Sisa Saldo  : ${formatRp(sisa)}")
                    }
                }
            }
            MetodePembayaranKeluar.QRIS -> {
                val refQris = data.pembayaran.nomorReferensiQris.ifBlank { data.referensiQris }
                val adaDataQris = data.pembayaran.namaMerchantQris.isNotBlank() || refQris.isNotBlank()
                if (!adaDataQris) return
                sb.appendLine("Metode     : ${kolom.label}")
                if (data.pembayaran.namaMerchantQris.isNotBlank()) sb.appendLine("Merchant   : ${data.pembayaran.namaMerchantQris}")
                if (extra.tampilkanReferensiQris && refQris.isNotBlank()) {
                    sb.appendLine("${extra.labelRefQris.take(10).padEnd(10)} : $refQris")
                }
            }
            MetodePembayaranKeluar.TUNAI -> {
                val diterima = data.pembayaran.uangDiterima
                if (extra.tampilkanNominalBayar && diterima != null && diterima > 0L) {
                    sb.appendLine("${kolom.label.take(10).padEnd(10)} : ${formatRp(diterima)}")
                    if (extra.tampilkanKembalian) {
                        sb.appendLine("Kembali    : ${formatRp(data.pembayaran.kembalian)}")
                    }
                }
            }
        }
        if (kolom.catatanTambahan.isNotBlank()) sb.appendLine(kolom.catatanTambahan)
    }

    fun format(
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        samarkanLokasi: Boolean = false,
        rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER
    ): String {
        val template = custom.template
        val extra = custom.extra
        val lebar = lebarEfektif(custom, data)
        val showLine = custom.tampilkanGaris

        val charGarisCustom = extra.karakterGaris.trim().firstOrNull()
        val garisPenuh = if (showLine) (charGarisCustom?.toString() ?: "=").repeat(lebar) else ""
        val garisTipis = if (showLine) (charGarisCustom?.toString() ?: "-").repeat(lebar) else ""
        val garisBintang = if (showLine) (charGarisCustom?.toString() ?: "*").repeat(lebar) else ""

        val judulSumber = samarkanTeksLokasi(custom.judul.trim(), samarkanLokasi)
        val judulRaw = judulSumber.uppercase(Locale("id", "ID"))
        val judul = if (judulRaw.isNotBlank()) ratakanBaris(judulRaw, lebar, custom.rataJudul) else ""

        val labelLokasi = samarkanTeksLokasi(custom.labelLokasi.trim(), samarkanLokasi)
        val namaLokasiRaw = labelLokasi.ifBlank { data.namaLokasi.trim() }
        val namaLokasiEfektif = samarkanTeksLokasi(namaLokasiRaw, samarkanLokasi)

        val alamatSumber = samarkanTeksLokasi(
            custom.alamatGedung.trim().ifBlank { data.alamatLokasi.trim() },
            samarkanLokasi
        )
        val alamat = formatMultilineRataan(alamatSumber, lebar, custom.rataAlamat)

        val gateMasukEfektif = if (extra.tampilkanGate) {
            custom.kodeGate.trim().ifBlank { data.kodeGate.trim().ifBlank { template.kodeGateDefault } }
        } else ""
        val gateKeluarEfektif = if (extra.tampilkanGate) {
            extra.gateKeluarDefault.trim().ifBlank {
                custom.kodeGate.trim().ifBlank { data.gateKeluar.trim().ifBlank { gateMasukEfektif } }
            }
        } else ""
        val labelTiketFinal = data.labelTiket.trim().ifBlank { custom.labelTiket.trim().ifBlank { template.labelTiketDefault } }
        val labelPlatFinal = data.labelPlatNomor.trim().ifBlank { extra.labelPlatNomor.trim().ifBlank { "No. Polisi" } }
        val operatorFinal = namaOperatorEfektif(custom, data)
        val catatan = custom.catatanTambahan.ifBlank {
            if (extra.tampilkanCatatanPajak) data.catatanPajak else ""
        }
        val footer = custom.footer.trim()

        val dataEfektif = data.copy(
            namaLokasi = namaLokasiEfektif,
            alamatLokasi = alamat,
            kodeGate = gateMasukEfektif,
            gateKeluar = gateKeluarEfektif,
            namaOperator = operatorFinal,
            labelTiket = labelTiketFinal,
            labelPlatNomor = labelPlatFinal,
            catatanPajak = catatan
        )

        val tampilkanDenda = if (extra.dendaHanyaJikaAda) {
            dataEfektif.biayaDenda > 0L
        } else {
            extra.tampilkanDenda || dataEfektif.biayaDenda > 0L
        }
        val biayaParkirEfektif = if (extra.tampilkanBiayaParkir) dataEfektif.biayaParkir else 0L
        val dendaEfektif = if (tampilkanDenda) dataEfektif.biayaDenda else 0L
        val diskonEfektif = if (extra.tampilkanDiskon) dataEfektif.diskon.coerceAtLeast(0L) else 0L
        val pajakEfektif = if (extra.tampilkanPajakNominal) dataEfektif.pajakNominal.coerceAtLeast(0L) else 0L
        val totalAkhir = (biayaParkirEfektif + dendaEfektif + pajakEfektif - diskonEfektif).coerceAtLeast(0L)

        val hasil = when {
            extra.modeRingkas -> formatGayaRingkas(
                custom, dataEfektif, judul, labelLokasi, alamat, footer,
                totalAkhir, dendaEfektif, tampilkanDenda, lebar, garisTipis, rataFooter
            )
            template == TemplateStrukKeluar.MALL_MODE_1 -> formatMallMode1(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar, rataFooter)
            template == TemplateStrukKeluar.MALL_MODE_2 -> formatMallMode2(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar, garisTipis, rataFooter)
            template == TemplateStrukKeluar.MALL_MODE_3 -> formatMallMode3(custom, dataEfektif, judul, alamat, footer, biayaParkirEfektif, dendaEfektif, totalAkhir, tampilkanDenda, lebar, rataFooter)
            template == TemplateStrukKeluar.MALL_MODE_4 -> formatMallMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, rataFooter)
            template == TemplateStrukKeluar.RUKO_MODE_1 -> formatRukoMode1(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisTipis, rataFooter)
            template == TemplateStrukKeluar.RUKO_MODE_2 -> formatRukoMode2(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisTipis, rataFooter)
            template == TemplateStrukKeluar.RUKO_MODE_3 -> formatRukoMode3(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, rataFooter)
            template == TemplateStrukKeluar.RUKO_MODE_4 -> formatRukoMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisPenuh, rataFooter)
            template == TemplateStrukKeluar.RUKO_MODE_5 -> formatRukoMode5(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, rataFooter)
            template in listOf(
                TemplateStrukKeluar.GEDUNG_MODE_1,
                TemplateStrukKeluar.GEDUNG_MODE_2,
                TemplateStrukKeluar.GEDUNG_MODE_3,
                TemplateStrukKeluar.GEDUNG_MODE_4
            ) -> formatGedungMode1(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, rataFooter)
            template == TemplateStrukKeluar.BANK_KCP -> formatGayaBankKcp(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar, garisPenuh, garisTipis, rataFooter)
            template in listOf(
                TemplateStrukKeluar.UNIVERSITAS,
                TemplateStrukKeluar.KAMPUS_SEKOLAH,
                TemplateStrukKeluar.RUMAH_SAKIT_KLINIK
            ) -> formatGayaInstitusi(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, dendaEfektif, tampilkanDenda, lebar, garisBintang, garisTipis, rataFooter)
            template in listOf(
                TemplateStrukKeluar.MALL_KOMERSIAL,
                TemplateStrukKeluar.GEDUNG_PERKANTORAN
            ) -> formatGayaKomersial(custom, dataEfektif, judul, labelLokasi, alamat, catatan, footer, totalAkhir, dendaEfektif, tampilkanDenda, lebar, garisPenuh, garisTipis, rataFooter)
            template in listOf(
                TemplateStrukKeluar.RINGKAS_KASIR,
                TemplateStrukKeluar.RUMAH_MAKAN,
                TemplateStrukKeluar.TOKO_MAINAN,
                TemplateStrukKeluar.PASAR_RAKYAT
            ) -> formatGayaRingkas(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, dendaEfektif, tampilkanDenda, lebar, garisTipis, rataFooter)
            template == TemplateStrukKeluar.KOREKSI_DENDA_TIKET -> formatGayaKoreksi(custom, dataEfektif, judul, labelLokasi, alamat, footer, biayaParkirEfektif, dendaEfektif, totalAkhir, lebar, garisPenuh, garisTipis, rataFooter)
            else -> formatGayaStandar(custom, dataEfektif, judul, labelLokasi, alamat, footer, biayaParkirEfektif, dendaEfektif, totalAkhir, tampilkanDenda, lebar, garisPenuh, garisTipis, rataFooter)
        }

        val denganRincianTambahan = buildString {
            append(hasil.trimEnd())
            if (extra.tampilkanNomorTiketAsal && dataEfektif.nomorTiketAsal.isNotBlank()) {
                appendLine()
                append("Ref. Tiket : ${dataEfektif.nomorTiketAsal}")
            }
            if (extra.tampilkanShift && dataEfektif.shiftKasir.isNotBlank()) {
                appendLine()
                append("${extra.labelShift.take(10).padEnd(10)} : ${dataEfektif.shiftKasir}")
            }
            if (extra.tampilkanRincianTarif) {
                appendLine()
                append("Tarif Dasar: ${formatRp(dataEfektif.tarifDasar)}")
                appendLine()
                append("Progresif  : ${formatRp(dataEfektif.tarifProgresif)}")
            }
            if (diskonEfektif > 0L) {
                appendLine()
                append("Diskon     : -${formatRp(diskonEfektif)}")
            }
            if (pajakEfektif > 0L) {
                appendLine()
                append("Pajak      : ${formatRp(pajakEfektif)}")
            }
            if (extra.tampilkanAlasanKoreksi && dataEfektif.alasanKoreksi.isNotBlank()) {
                appendLine()
                append("Koreksi    : ${dataEfektif.alasanKoreksi}")
            }
            if (extra.tampilkanSelisihBayar && dataEfektif.selisihBayar != 0L) {
                appendLine()
                append("Selisih    : ${formatRp(dataEfektif.selisihBayar)}")
            }
            if (extra.tampilkanStatusLunas) {
                appendLine()
                append("Status     : ${if (dataEfektif.statusLunas) "LUNAS" else "PENDING"}")
            }
        }

        val denganSpasiBaris = if (extra.spasiBaris > 1) {
            val extraBlank = "\n".repeat(extra.spasiBaris - 1)
            denganRincianTambahan.lines().joinToString("\n") { line -> if (line.isNotBlank()) "$line$extraBlank" else line }
        } else {
            denganRincianTambahan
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

    fun formatDenganGaya(
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        samarkanLokasi: Boolean = false,
        rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER
    ): List<BarisStrukTerformat> {
        val teks = format(custom, data, samarkanLokasi, rataFooter)
        val lebar = lebarEfektif(custom, data)
        val gayaJudul = custom.extra.gayaJudul(custom)
        val gayaSubHeader = custom.extra.gayaSubHeader(custom)
        val gayaLokasi = custom.extra.gayaLokasi(custom)
        val gayaAlamat = custom.extra.gayaAlamat(custom)
        val gayaSubJudul = custom.extra.gayaSubJudul(custom)

        fun kumpulkanTarget(aktif: Boolean, teksSumber: String, rata: PerataanTeksStruk): Set<String> {
            if (!aktif || teksSumber.isBlank()) return emptySet()
            return teksSumber.lines()
                .filter { it.isNotBlank() }
                .flatMap { pecahBaris(it.trim(), lebar) }
                .flatMap { chunk ->
                    listOf(
                        ratakanBaris(chunk.uppercase(Locale("id", "ID")), lebar, rata).trim(),
                        ratakanBaris(chunk, lebar, rata).trim(),
                        chunk.trim().uppercase(Locale("id", "ID"))
                    )
                }
                .filter { it.isNotEmpty() }
                .toSet()
        }

        val targetBold = buildSet {
            if (gayaJudul.tebal) addAll(kumpulkanTarget(custom.extra.tampilkanJudul, custom.judul, custom.rataJudul))
            if (gayaSubHeader.tebal) addAll(kumpulkanTarget(custom.extra.tampilkanSubHeader, custom.extra.subHeader, custom.extra.rataSubHeader))
            if (gayaLokasi.tebal) addAll(kumpulkanTarget(custom.extra.tampilkanLokasi, custom.labelLokasi, custom.rataLabelLokasi))
            if (gayaAlamat.tebal) addAll(kumpulkanTarget(custom.extra.tampilkanAlamat, custom.alamatGedung, custom.rataAlamat))
            if (gayaSubJudul.tebal) addAll(kumpulkanTarget(custom.extra.tampilkanSubJudul, custom.subJudulDokumen, custom.rataSubJudul))
        }

        return teks.lines().map { line ->
            val clean = line.trim()
            val isBold = clean.isNotEmpty() && (clean in targetBold || clean.uppercase(Locale("id", "ID")) in targetBold)
            BarisStrukTerformat(teks = line, bold = isBold)
        }
    }

    private fun formatMallMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val kodeTiket = data.kodeTiket.trim()
        val gateMasuk = data.kodeGate.trim()
        val gateKeluar = data.gateKeluar.trim().ifBlank { gateMasuk }
        val labelWidth = 10
        val maxVal = (lebar - (labelWidth + 3)).coerceAtLeast(6)
        val lblPlat = data.labelPlatNomor.trim().ifBlank { extra.labelPlatNomor.trim() }.ifBlank { "No. Polisi" }
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("${lblPlat.take(labelWidth).padEnd(labelWidth)} : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanTiket && kodeTiket.isNotBlank()) {
                val lbl = labelTiketEfektif(data, "ID Tiket")
                appendLine("$lbl : ${kodeTiket.take((lebar - lbl.length - 3).coerceAtLeast(6))}")
            }
            if (extra.tampilkanGate && extra.tampilkanGateInOut && gateMasuk.isNotBlank()) {
                appendLine("${extra.labelGateMasuk.take(labelWidth).padEnd(labelWidth)} : ${gateMasuk.take(maxVal)}")
                appendLine("${extra.labelGateKeluar.take(labelWidth).padEnd(labelWidth)} : ${gateKeluar.take(maxVal)}")
            }
            appendWaktuMasukKeluar(this, extra, data, labelWidth, maxVal)
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(labelWidth).padEnd(labelWidth)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("${extra.labelDurasi.take(labelWidth).padEnd(labelWidth)} : ${data.durasiTeks}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) { appendLine(); appendLine("${extra.labelBiayaParkir}: ${formatRp(totalAkhir)}") }
            appendDetailPembayaranModeKhusus(this, custom, data, totalAkhir, modeGaya = "MALL_1")
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatMallMode2(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisTipis: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val labelNota = labelTiketEfektif(data, "Nota")
        val maxVal = (lebar - 16).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("${labelNota.take(13).padEnd(13)} : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("${data.labelPlatNomor.take(13).padEnd(13)} : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanJenisKendaraan && data.jenisKendaraan.isNotBlank()) appendLine("Tiket Masuk   : ${data.jenisKendaraan.uppercase(Locale("id", "ID")).take(maxVal)}")
            appendWaktuMasukKeluar(this, extra, data, 13, maxVal)
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(13).padEnd(13)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks.take(maxVal)}")
            appendGarisDurasi(this, custom, lebar)
            appendLineIfNotBlank(this, garisTipis)
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Rp. ${rupiahFormat.format(totalAkhir)}")
            appendDetailPembayaranModeKhusus(this, custom, data, totalAkhir, modeGaya = "MALL_2")
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatMallMode3(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, biayaParkir: Long, denda: Long, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val gateMasuk = data.kodeGate.ifBlank { "-" }
        val gateKeluar = data.gateKeluar.ifBlank { gateMasuk }
        val maxVal = (lebar - 11).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanPlatNomor) appendLine("$jenis : ${data.platNomor.ifBlank { data.kodeTiket }}".take(lebar))
            if (extra.tampilkanGate && extra.tampilkanGateInOut) {
                appendLine("${extra.labelGateMasuk.take(8).padEnd(8)} : ${gateMasuk.take(maxVal)}")
                appendLine("${extra.labelGateKeluar.take(8).padEnd(8)} : ${gateKeluar.take(maxVal)}")
            }
            appendWaktuMasukKeluar(this, extra, data, 8, maxVal)
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(8).padEnd(8)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("LAMA     : ${data.durasiTeks.take(maxVal)}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanBiayaParkir) appendLine("Sewa     : Rp. ${rupiahFormat.format(biayaParkir)}")
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(8).padEnd(8)} : Rp. ${rupiahFormat.format(denda)}")
            if (extra.tampilkanBiayaParkir || tampilkanDenda) appendLine("Total    : Rp. ${rupiahFormat.format(totalAkhir)}")
            if (extra.catatanDenda.isNotBlank()) appendWrapped(this, extra.catatanDenda, lebar)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatMallMode4(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate }
        val labelTicket = labelTiketEfektif(data, "Ticket No")
        val kendaraanGabung = listOf(data.jenisKendaraan.takeIf { extra.tampilkanJenisKendaraan }.orEmpty(), data.platNomor.takeIf { extra.tampilkanPlatNomor }.orEmpty())
            .filter { it.isNotBlank() }.joinToString(" \\ ")
        val maxVal = (lebar - 13).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("${labelTicket.take(10).padEnd(10)} : ${data.kodeTiket}")
            appendWaktuMasukKeluar(this, extra, data, 10, maxVal)
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Duration   : ${data.durasiTeks}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanGate && extra.tampilkanGateInOut && gateKeluar.isNotBlank()) appendLine("Pos        : $gateKeluar")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(10).padEnd(10)} : ${data.namaOperator}")
            if (kendaraanGabung.isNotBlank()) appendLine("Kendaraan  : $kendaraanGabung")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Parking Fee\nRp. ${rupiahFormat.format(totalAkhir)}")
            appendDetailPembayaranModeKhusus(this, custom, data, totalAkhir, modeGaya = "MALL_4")
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatRukoMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisTipis: String, rataFooter: PerataanTeksStruk): String {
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
            appendWaktuMasukKeluar(this, extra, data, 6, maxVal)
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(6).padEnd(6)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("LAMA   : ${data.durasiTeks.take(maxVal)}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Rp : ${rupiahFormat.format(totalAkhir)}")
            appendDetailPembayaranModeKhusus(this, custom, data, totalAkhir, garisTipis = garisTipis, modeGaya = "RUKO_1")
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatRukoMode2(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisTipis: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val lblTiket = labelTiketEfektif(data, "Tiket").take(7).padEnd(7)
        val nopolJenis = listOf(data.platNomor.takeIf { extra.tampilkanPlatNomor }.orEmpty(), data.jenisKendaraan.takeIf { extra.tampilkanJenisKendaraan }.orEmpty().uppercase(Locale("id", "ID")))
            .filter { it.isNotBlank() }.joinToString(" - ")
        val maxVal = (lebar - 11).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(7).padEnd(7)} : ${data.namaOperator.take((lebar - 10).coerceAtLeast(10))}")
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("$lblTiket : ${data.kodeTiket}")
            if (nopolJenis.isNotBlank()) appendLine("${data.labelPlatNomor.take(7).padEnd(7)} : $nopolJenis")
            appendWaktuMasukKeluar(this, extra, data, 7, maxVal)
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi  : ${data.durasiTeks}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Tarif   : ${rupiahFormat.format(totalAkhir)}")
            appendLineIfNotBlank(this, garisTipis)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatRukoMode3(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val jenisPlat = listOf(data.platNomor.takeIf { extra.tampilkanPlatNomor }.orEmpty(), data.jenisKendaraan.takeIf { extra.tampilkanJenisKendaraan }.orEmpty().uppercase(Locale("id", "ID")))
            .filter { it.isNotBlank() }.joinToString(" - ")
        val infoIn = listOf(data.kodeGate.ifBlank { "-" }, normalisasiTanggalWaktuLengkap(data.waktuMasuk)).joinToString(" / ")
        val infoOut = listOf(data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }, normalisasiTanggalWaktuLengkap(data.waktuKeluar)).joinToString(" / ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("${labelTiketEfektif(data, "Tiket")}: ${data.kodeTiket}".take(lebar))
            if (jenisPlat.isNotBlank()) appendLine("NOPOL : ${jenisPlat.take((lebar - 8).coerceAtLeast(10))}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut) {
                appendLine("${extra.labelGateMasuk.take(6).padEnd(6)} : $infoIn".take(lebar))
                appendLine("${extra.labelGateKeluar.take(6).padEnd(6)} : $infoOut".take(lebar))
            }
            appendWaktuMasukKeluar(this, extra, data, 6, (lebar - 9).coerceAtLeast(8))
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("OPR   : ${data.namaOperator}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("LAMA  : ${data.durasiTeks}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("BIAYA : Rp ${rupiahFormat.format(totalAkhir)}")
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatRukoMode4(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisPenuh: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate }
        val lblNota = labelTiketEfektif(data, "NOTA").take(7).padEnd(7)
        val kendaraanLine = listOf(data.platNomor.takeIf { extra.tampilkanPlatNomor }.orEmpty(), data.jenisKendaraan.takeIf { extra.tampilkanJenisKendaraan }.orEmpty().uppercase(Locale("id", "ID")))
            .filter { it.isNotBlank() }.joinToString(" - ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            appendLineIfNotBlank(this, garisPenuh)
            if (kendaraanLine.isNotBlank()) appendLine("        / $kendaraanLine")
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("$lblNota : ${data.kodeTiket}")
            appendWaktuMasukKeluar(this, extra, data, 7, (lebar - 10).coerceAtLeast(8))
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("DURASI  : ${data.durasiTeks}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanGate && extra.tampilkanGateInOut && gateOut.isNotBlank()) appendLine("GERBANG : $gateOut")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("PETUGAS : ${data.namaOperator}")
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("TARIF   : ${rupiahFormat.format(totalAkhir)}")
            appendLineIfNotBlank(this, garisPenuh)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatRukoMode5(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val kodeAtauPlat = data.kodeTiket.ifBlank { data.platNomor }
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanPlatNomor && kodeAtauPlat.isNotBlank()) appendLine("$jenis : $kodeAtauPlat")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("No. Pol     : ${data.platNomor}")
            appendWaktuMasukKeluar(this, extra, data, 11, (lebar - 14).coerceAtLeast(8))
            if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) {
                appendLine("${extra.labelGateMasuk.take(11).padEnd(11)} : ${data.kodeGate}")
                if (data.gateKeluar.isNotBlank()) appendLine("${extra.labelGateKeluar.take(11).padEnd(11)} : ${data.gateKeluar}")
            }
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Petugas     : ${data.namaOperator}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Lama Parkir : ${data.durasiTeks}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) appendLine("Biaya Parkir: Rp. ${rupiahFormat.format(totalAkhir)}")
            appendDetailPembayaranModeKhusus(this, custom, data, totalAkhir, modeGaya = "RUKO_5")
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatGedungMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val lblTrx = labelTiketEfektif(data, "No. Transaksi").take(13).padEnd(13)
        val maxVal = (lebar - 16).coerceAtLeast(8)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("$lblTrx : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanJenisKendaraan && data.jenisKendaraan.isNotBlank()) appendLine("Jenis Kend.   : ${data.jenisKendaraan.uppercase(Locale("id", "ID")).take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("No. Polisi    : ${data.platNomor.take(maxVal)}")
            appendWaktuMasukKeluar(this, extra, data, 13, maxVal)
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("${extra.labelOperator.take(13).padEnd(13)} : ${data.namaOperator.take(maxVal)}")
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks.take(maxVal)}")
            appendGarisDurasi(this, custom, lebar)
            if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) { appendLine(); appendLine("Tarif Parkir  : ${formatRp(totalAkhir)}") }
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatGayaBankKcp(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisPenuh: String, garisTipis: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val maxVal = (lebar - 12).coerceAtLeast(10)
        return buildString {
            appendLineIfNotBlank(this, garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) {
                appendLine("Gate   : ${data.kodeGate.take(maxVal)}")
                if (data.gateKeluar.isNotBlank()) appendLine("Out    : ${data.gateKeluar.take(maxVal)}")
            }
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir  : ${data.namaOperator.take(maxVal)}")
            appendWaktuMasukKeluar(this, extra, data, 6, maxVal)
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi : ${data.durasiTeks.take(maxVal)}")
            appendGarisDurasi(this, custom, lebar)
            appendLineIfNotBlank(this, garisTipis)
            lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal, lebar)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
            if (garisPenuh.isNotBlank()) { appendLine(); append(garisPenuh) }
        }.trimEnd()
    }

    private fun formatGayaInstitusi(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, denda: Long, tampilkanDenda: Boolean, lebar: Int, garisBintang: String, garisTipis: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val maxVal = (lebar - 13).coerceAtLeast(10)
        return buildString {
            appendLineIfNotBlank(this, garisBintang)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("ID Tiket : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("No. Pol  : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) {
                appendLine("Gate     : ${data.kodeGate.take(maxVal)}")
                if (data.gateKeluar.isNotBlank()) appendLine("Out      : ${data.gateKeluar.take(maxVal)}")
            }
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir    : ${data.namaOperator.take(maxVal)}")
            appendWaktuMasukKeluar(this, extra, data, 8, maxVal)
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi   : ${data.durasiTeks.take(maxVal)}")
            appendGarisDurasi(this, custom, lebar)
            appendLineIfNotBlank(this, garisTipis)
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(8).padEnd(8)} : ${formatRp(denda)}")
            lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal, lebar)
            if (extra.catatanDenda.isNotBlank()) appendWrapped(this, extra.catatanDenda, lebar)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
            if (garisBintang.isNotBlank()) { appendLine(); append(garisBintang) }
        }.trimEnd()
    }

    private fun formatGayaKomersial(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, catatan: String, footer: String, totalAkhir: Long, denda: Long, tampilkanDenda: Boolean, lebar: Int, garisPenuh: String, garisTipis: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val maxVal = (lebar - 13).coerceAtLeast(10)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            appendLineIfNotBlank(this, garisPenuh)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("Tiket     : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("Plat No.  : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanGate && extra.tampilkanGateInOut && data.kodeGate.isNotBlank()) {
                appendLine("Gate      : ${data.kodeGate.take(maxVal)}")
                if (data.gateKeluar.isNotBlank()) appendLine("Out       : ${data.gateKeluar.take(maxVal)}")
            }
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir     : ${data.namaOperator.take(maxVal)}")
            appendWaktuMasukKeluar(this, extra, data, 9, maxVal)
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi    : ${data.durasiTeks.take(maxVal)}")
            appendGarisDurasi(this, custom, lebar)
            appendLineIfNotBlank(this, garisTipis)
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(9).padEnd(9)} : ${formatRp(denda)}")
            lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal, lebar)
            if (catatan.isNotBlank()) appendWrapped(this, catatan, lebar)
            if (extra.catatanDenda.isNotBlank()) appendWrapped(this, extra.catatanDenda, lebar)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatGayaRingkas(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, denda: Long, tampilkanDenda: Boolean, lebar: Int, garisTipis: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val maxVal = (lebar - 10).coerceAtLeast(10)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir  : ${data.namaOperator.take(maxVal)}")
            appendWaktuMasukKeluar(this, extra, data, 6, maxVal)
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine("Durasi : ${data.durasiTeks.take(maxVal)}")
            appendGarisDurasi(this, custom, lebar)
            appendLineIfNotBlank(this, garisTipis)
            if (tampilkanDenda) appendLine("${extra.labelDenda.take(6).padEnd(6)} : ${formatRp(denda)}")
            if (extra.tampilkanBiayaParkir || tampilkanDenda) appendLine("Total  : ${formatRp(totalAkhir)}")
            if (extra.catatanDenda.isNotBlank()) appendWrapped(this, extra.catatanDenda, lebar)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
        }.trimEnd()
    }

    private fun formatGayaKoreksi(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, biayaParkir: Long, denda: Long, totalAkhir: Long, lebar: Int, garisPenuh: String, garisTipis: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val maxVal = (lebar - 16).coerceAtLeast(10)
        return buildString {
            appendLineIfNotBlank(this, garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine("Tiket        : ${data.kodeTiket.take(maxVal)}")
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine("Kasir        : ${data.namaOperator.take(maxVal)}")
            appendWaktuMasukKeluar(this, extra, data, 12, maxVal)
            appendLineIfNotBlank(this, garisTipis)
            if (extra.tampilkanBiayaParkir) appendLine("${extra.labelBiayaParkir.take(12).padEnd(12)} : ${formatRp(biayaParkir)}")
            appendLine("${extra.labelDenda.take(12).padEnd(12)} : ${formatRp(denda)}")
            lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal, lebar)
            if (extra.catatanDenda.isNotBlank()) appendWrapped(this, extra.catatanDenda, lebar)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
            if (garisPenuh.isNotBlank()) { appendLine(); append(garisPenuh) }
        }.trimEnd()
    }

    private fun formatGayaStandar(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, biayaParkir: Long, denda: Long, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisPenuh: String, garisTipis: String, rataFooter: PerataanTeksStruk): String {
        val extra = custom.extra
        val lblW = 12
        val maxVal = (lebar - lblW - 3).coerceAtLeast(8)
        fun baris(label: String, nilai: String): String = "${label.trim().take(lblW).padEnd(lblW)} : ${nilai.trim().take(maxVal)}"
        val lblTiket = labelTiketEfektif(data, "Tiket")
        val lblPlat = data.labelPlatNomor.trim().ifBlank { extra.labelPlatNomor.trim() }.ifBlank { "No. Polisi" }
        val lblOpr = extra.labelOperator.trim().ifBlank { "Kasir" }
        val lblDurasi = extra.labelDurasi.trim().ifBlank { "Durasi" }
        return buildString {
            appendLineIfNotBlank(this, garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (extra.tampilkanTiket && data.kodeTiket.isNotBlank()) appendLine(baris(lblTiket, data.kodeTiket))
            if (extra.tampilkanPlatNomor && data.platNomor.isNotBlank()) appendLine(baris(lblPlat, data.platNomor))
            if (extra.tampilkanGate && extra.tampilkanGateInOut) {
                if (data.kodeGate.isNotBlank()) appendLine(baris(extra.labelGateMasuk.ifBlank { "Gate In" }, data.kodeGate))
                if (data.gateKeluar.isNotBlank()) appendLine(baris(extra.labelGateKeluar.ifBlank { "Gate Out" }, data.gateKeluar))
            }
            appendWaktuMasukKeluar(this, extra, data, lblW, maxVal)
            if (extra.tampilkanOperator && data.namaOperator.isNotBlank()) appendLine(baris(lblOpr, data.namaOperator))
            if (extra.tampilkanDurasi && data.durasiTeks.isNotBlank()) appendLine(baris(lblDurasi, data.durasiTeks))
            appendGarisDurasi(this, custom, lebar)
            appendLineIfNotBlank(this, garisTipis)
            if (extra.tampilkanBiayaParkir && tampilkanDenda) appendLine(baris(extra.labelBiayaParkir.ifBlank { "Biaya" }, formatRp(biayaParkir)))
            if (tampilkanDenda) appendLine(baris(extra.labelDenda.ifBlank { "Denda" }, formatRp(denda)))
            if (extra.tampilkanBiayaParkir || tampilkanDenda) lampirkanPembayaranLengkap(this, custom, data, totalAkhir, maxVal, lebar)
            if (extra.catatanDenda.isNotBlank()) appendWrapped(this, extra.catatanDenda, lebar)
            appendFooterDenganSpasi(this, extra, footer, lebar, rataFooter)
            if (garisPenuh.isNotBlank()) { appendLine(); append(garisPenuh) }
        }.trimEnd()
    }

    private fun lampirkanPembayaranLengkap(
        sb: StringBuilder,
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        totalAkhir: Long,
        maxVal: Int,
        lebar: Int
    ) {
        val extra = custom.extra
        val kolom = extra.kolomMetode(data.pembayaran.metode)
        if (!kolom.aktif) return

        val lblBayar = extra.labelMetodeBayar.trim().ifBlank { "Bayar" }
        val lblMetode = kolom.label.uppercase(Locale("id", "ID"))
        when (data.pembayaran.metode) {
            MetodePembayaranKeluar.TUNAI -> {
                val diterima = data.pembayaran.uangDiterima
                if (extra.tampilkanNominalBayar && diterima != null && diterima > 0L) {
                    sb.appendLine("$lblBayar      : $lblMetode")
                    if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) sb.appendLine("Total      : ${formatRp(totalAkhir)}")
                    sb.appendLine("${kolom.label.take(10).padEnd(10)} : ${formatRp(diterima)}")
                    if (extra.tampilkanKembalian) {
                        sb.appendLine("Kembali    : ${formatRp(data.pembayaran.kembalian)}")
                    }
                }
            }
            MetodePembayaranKeluar.QRIS -> {
                val refQris = data.pembayaran.nomorReferensiQris.ifBlank { data.referensiQris }
                val adaDataQris = data.pembayaran.namaMerchantQris.isNotBlank() || refQris.isNotBlank()
                if (adaDataQris) {
                    sb.appendLine("$lblBayar      : $lblMetode")
                    if (data.pembayaran.namaMerchantQris.isNotBlank()) sb.appendLine("Merchant   : ${data.pembayaran.namaMerchantQris.take(maxVal)}")
                    if (extra.tampilkanReferensiQris && refQris.isNotBlank()) {
                        sb.appendLine("${extra.labelRefQris.take(10).padEnd(10)} : ${refQris.take(maxVal)}")
                    }
                    if (extra.tampilkanBiayaParkir || extra.tampilkanDenda) sb.appendLine("Total      : ${formatRp(totalAkhir)}")
                }
            }
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> {
                if (extra.tampilkanInfoKartu) {
                    val kartu = data.pembayaran.nomorKartu.ifBlank { data.nomorKartu }
                    val saldoAwal = if (data.pembayaran.saldoAwal > 0L) data.pembayaran.saldoAwal else data.saldoAwal
                    val adaDataKartu = kartu.isNotBlank() ||
                        saldoAwal > 0L ||
                        data.pembayaran.saldoTersisaDieditManual ||
                        data.saldoTerpakai > 0L
                    if (adaDataKartu) {
                        sb.appendLine("$lblBayar      : $lblMetode")
                        if (extra.tampilkanJenisKartu && data.jenisKartu.isNotBlank()) {
                            sb.appendLine("Jenis      : ${data.jenisKartu.take(maxVal)}")
                        }
                        if (kartu.isNotBlank()) sb.appendLine("${extra.labelNomorKartu.take(10).padEnd(10)} : ${kartu.take(maxVal)}")
                        if (saldoAwal > 0L) sb.appendLine("${extra.labelSaldoAwal.take(10).padEnd(10)} : ${formatRp(saldoAwal)}")
                        if (extra.tampilkanSaldoTerpakai && data.saldoTerpakai > 0L) {
                            sb.appendLine("Terpakai   : ${formatRp(data.saldoTerpakai)}")
                        }
                        if (saldoAwal > 0L || data.pembayaran.saldoTersisaDieditManual) {
                            val sisa = if (data.pembayaran.saldoTersisaDieditManual) data.pembayaran.saldoTersisa else (saldoAwal - totalAkhir).coerceAtLeast(0L)
                            sb.appendLine("${extra.labelSaldoAkhir.take(10).padEnd(10)} : ${formatRp(sisa)}")
                        }
                    }
                }
            }
        }
        if (kolom.catatanTambahan.isNotBlank()) appendWrapped(sb, kolom.catatanTambahan, lebar)
    }
}
