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

    private fun labelTiketEfektif(data: DataStrukKeluar, fallback: String): String {
        return data.labelTiket.trim().ifBlank { fallback }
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
        val judulBersih = custom.judul.trim().uppercase(Locale("id", "ID"))
        if (judul.isNotBlank()) {
            sb.appendLine(judul)
        }
        val lokasiTampil = data.namaLokasi.trim().ifBlank { labelLokasi.trim() }
        if (lokasiTampil.isNotBlank() && lokasiTampil.uppercase(Locale("id", "ID")) != judulBersih) {
            sb.appendLine(formatLokasiBaris(lokasiTampil, lebar, custom.rataLabelLokasi))
        }
        if (alamat.isNotBlank()) {
            sb.appendLine(alamat)
        }
        repeat(spasiSetelahLokasi.coerceAtLeast(1)) {
            sb.appendLine()
        }
        val subJudul = custom.subJudulDokumen.trim().uppercase(Locale("id", "ID"))
        if (subJudul.isNotBlank()) {
            sb.appendLine(ratakanBaris(subJudul, lebar, custom.rataSubJudul))
            sb.appendLine()
        }
    }

    fun format(custom: CustomTemplateStruk, data: DataStrukKeluar): String {
        val template = custom.template
        val lebar = data.lebarKarakter.coerceIn(24, 48)
        val garisPenuh = "=".repeat(lebar)
        val garisTipis = "-".repeat(lebar)
        val garisBintang = "*".repeat(lebar)

        val judulRaw = custom.judul.trim().uppercase(Locale("id", "ID"))
        val judul = if (judulRaw.isNotBlank()) ratakanBaris(judulRaw, lebar, custom.rataJudul) else ""

        val labelLokasi = custom.labelLokasi.trim()
        val namaLokasiEfektif = data.namaLokasi.trim().ifBlank { labelLokasi }
        val alamatRaw = custom.alamatGedung.trim().ifBlank { data.alamatLokasi.trim() }
        val alamat = formatMultilineRataan(alamatRaw, lebar, custom.rataAlamat)

        val gateMasukEfektif = data.kodeGate.ifBlank { custom.kodeGate.ifBlank { template.kodeGateDefault } }
        val gateKeluarEfektif = data.gateKeluar.ifBlank { gateMasukEfektif }
        val labelTiketFinal = data.labelTiket.trim().ifBlank {
            custom.labelTiket.trim().ifBlank { template.labelTiketDefault }
        }

        val catatan = custom.catatanTambahan.ifBlank { data.catatanPajak }
        val footer = custom.footer.trim()
        val dataEfektif = data.copy(
            namaLokasi = namaLokasiEfektif,
            alamatLokasi = alamat,
            kodeGate = gateMasukEfektif,
            gateKeluar = gateKeluarEfektif,
            labelTiket = labelTiketFinal,
            catatanPajak = catatan
        )
        val totalAkhir = dataEfektif.biayaParkir + if (template.tampilkanDenda) dataEfektif.biayaDenda else 0L
        val tampilkanDenda = template.tampilkanDenda || dataEfektif.biayaDenda > 0L

        return when (template) {
            TemplateStrukKeluar.MALL_MODE_1 -> formatMallMode1(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.MALL_MODE_2 -> formatMallMode2(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebar, garisTipis)
            TemplateStrukKeluar.MALL_MODE_3 -> formatMallMode3(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.MALL_MODE_4 -> formatMallMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.RUKO_MODE_1 -> formatRukoMode1(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisTipis)
            TemplateStrukKeluar.RUKO_MODE_2 -> formatRukoMode2(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisTipis)
            TemplateStrukKeluar.RUKO_MODE_3 -> formatRukoMode3(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.RUKO_MODE_4 -> formatRukoMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar, garisPenuh)
            TemplateStrukKeluar.RUKO_MODE_5 -> formatRukoMode5(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.GEDUNG_MODE_1 -> formatGedungMode1(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.GEDUNG_MODE_2 -> formatGedungMode2(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.GEDUNG_MODE_3 -> formatGedungMode3(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
            TemplateStrukKeluar.GEDUNG_MODE_4 -> formatGedungMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebar)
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
    }

    private fun barisLokasiTerformat(
        data: DataStrukKeluar,
        labelLokasi: String,
        rataLabelLokasi: PerataanTeksStruk,
        lebar: Int,
        maxVal: Int
    ): String? {
        if (data.namaLokasi.isNotBlank()) {
            val teks = if (labelLokasi.isNotBlank()) "$labelLokasi : ${data.namaLokasi.take(maxVal)}" else data.namaLokasi.take(maxVal)
            return ratakanBaris(teks, lebar, rataLabelLokasi)
        }
        if (labelLokasi.isNotBlank()) {
            return ratakanBaris(labelLokasi, lebar, rataLabelLokasi)
        }
        return null
    }

    private fun formatMallMode1(
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val kodeAtauPlat = data.kodeTiket.ifBlank { data.platNomor }
        val gateMasuk = data.kodeGate
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate }

        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            appendLine(jenis.take(lebar))
            if (kodeAtauPlat.isNotBlank()) {
                val lbl = labelTiketEfektif(data, "ID Tiket")
                appendLine("$lbl : ${kodeAtauPlat.take((lebar - lbl.length - 3).coerceAtLeast(6))}")
            }
            if (data.waktuMasuk.isNotBlank()) {
                val suffix = if (gateMasuk.isNotBlank()) " - $gateMasuk" else ""
                appendLine("In       : ${data.waktuMasuk}$suffix")
            }
            if (data.waktuKeluar.isNotBlank()) {
                val suffix = if (gateKeluar.isNotBlank()) " - $gateKeluar" else ""
                appendLine("Out      : ${data.waktuKeluar}$suffix")
            }
            if (data.durasiTeks.isNotBlank()) appendLine("Duration : ${data.durasiTeks}")
            appendLine()
            appendLine("Biaya Parkir: ${formatRp(totalAkhir)}")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                appendLine("eMoney Balance: ${formatRp(data.pembayaran.saldoTersisa)}")
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("eMoney CardNo : ${data.pembayaran.nomorKartu}")
            }
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatMallMode2(
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        judul: String,
        labelLokasi: String,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int,
        garisTipis: String
    ): String {
        val labelNota = labelTiketEfektif(data, "Nota")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("${labelNota.take(13).padEnd(13)} : ${data.kodeTiket}")
            if (data.jenisKendaraan.isNotBlank()) appendLine("Tiket Masuk   : ${data.jenisKendaraan.uppercase(Locale("id", "ID"))}")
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
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("NO KARTU   : ${data.pembayaran.nomorKartu}")
                appendLine("Sisa Saldo : ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
        }.trimEnd()
    }

    private fun formatMallMode3(
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        judul: String,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val gateMasuk = data.kodeGate.ifBlank { "-" }
        val gateKeluar = data.gateKeluar.ifBlank { "-" }
        val denda = if (data.biayaDenda > 0L) data.biayaDenda else 0L
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            appendLine("$jenis : ${data.platNomor.ifBlank { data.kodeTiket }}")
            appendLine("IN     : $gateMasuk   OUT : $gateKeluar")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK  : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA   : ${data.durasiTeks}")
            appendLine("Sewa Parkir: Rp. ${rupiahFormat.format(data.biayaParkir)}")
            if (denda > 0L) appendLine("Denda/Pajak: Rp. ${rupiahFormat.format(denda)}")
            appendLine("Total      :\nRp. ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) appendLine(footer)
        }.trimEnd()
    }

    private fun formatMallMode4(
        custom: CustomTemplateStruk,
        data: DataStrukKeluar,
        judul: String,
        alamat: String,
        footer: String,
        totalAkhir: Long,
        lebar: Int
    ): String {
        val gateKeluar = data.gateKeluar.ifBlank { data.kodeGate }
        val labelTicket = labelTiketEfektif(data, "Ticket No")
        val kendaraanGabung = listOf(data.jenisKendaraan, data.platNomor).filter { it.isNotBlank() }.joinToString(" \\ ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("${labelTicket.take(10).padEnd(10)} : ${data.kodeTiket}")
            if (data.durasiTeks.isNotBlank()) appendLine("Duration   : ${data.durasiTeks}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Entry      : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Exit       : ${data.waktuKeluar}")
            if (gateKeluar.isNotBlank()) appendLine("Pos        : $gateKeluar")
            if (kendaraanGabung.isNotBlank()) appendLine("Kendaraan  : $kendaraanGabung")
            appendLine("Parking Fee\nRp. ${rupiahFormat.format(totalAkhir)}")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("Card       : ${data.pembayaran.nomorKartu}")
                appendLine("Saldo      : ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            if (footer.isNotBlank()) {
                appendLine()
                appendLine(footer)
            }
        }.trimEnd()
    }

    private fun formatRukoMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisTipis: String): String {
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val plat = data.platNomor.ifBlank { data.kodeTiket }
        val gateIn = data.kodeGate.ifBlank { "-" }
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            appendLine("$jenis : $plat")
            appendLine("IN     : $gateIn   OUT : $gateOut")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK  : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA   : ${data.durasiTeks}")
            appendLine("Rp : ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine(); appendLine(garisTipis)
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("CARD        : ${data.pembayaran.nomorKartu}")
                appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(data.pembayaran.saldoAwal)}")
                appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
        }.trimEnd()
    }

    private fun formatRukoMode2(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisTipis: String): String {
        val lblTiket = labelTiketEfektif(data, "Tiket").take(7).padEnd(7)
        val nopolJenis = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (data.namaOperator.isNotBlank()) appendLine("Petugas : ${data.namaOperator.take((lebar - 10).coerceAtLeast(10))}")
            if (data.kodeTiket.isNotBlank()) appendLine("$lblTiket : ${data.kodeTiket}")
            if (nopolJenis.isNotBlank()) appendLine("Nopol   : $nopolJenis")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk   : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar  : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi  : ${data.durasiTeks}")
            appendLine("Tarif   : ${rupiahFormat.format(totalAkhir)}")
            appendLine(garisTipis)
            if (footer.isNotBlank()) appendLine(footer)
        }.trimEnd()
    }

    private fun formatRukoMode3(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val jenisPlat = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        val infoIn = listOf(data.kodeGate.ifBlank { "-" }, data.waktuMasuk).filter { it.isNotBlank() }.joinToString(" / ")
        val infoOut = listOf(data.gateKeluar.ifBlank { data.kodeGate.ifBlank { "-" } }, data.waktuKeluar).filter { it.isNotBlank() }.joinToString(" / ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("${labelTiketEfektif(data, "Tiket")}: ${data.kodeTiket}".take(lebar))
            if (jenisPlat.isNotBlank()) appendLine("NOPOL : ${jenisPlat.take((lebar - 8).coerceAtLeast(10))}")
            if (infoIn.isNotBlank()) appendLine("IN    : $infoIn")
            if (infoOut.isNotBlank()) appendLine("OUT   : $infoOut")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA  : ${data.durasiTeks}")
            appendLine("BIAYA : Rp ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatRukoMode4(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisPenuh: String): String {
        val gateOut = data.gateKeluar.ifBlank { data.kodeGate }
        val lblNota = labelTiketEfektif(data, "NOTA").take(7).padEnd(7)
        val kendaraanLine = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            appendLine(garisPenuh)
            if (kendaraanLine.isNotBlank()) appendLine("        / $kendaraanLine")
            if (data.kodeTiket.isNotBlank()) appendLine("$lblNota : ${data.kodeTiket}")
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

    private fun formatRukoMode5(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val kodeAtauPlat = data.kodeTiket.ifBlank { data.platNomor }
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (kodeAtauPlat.isNotBlank()) appendLine("$jenis : $kodeAtauPlat")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk       : ${data.waktuMasuk}${if (data.kodeGate.isNotBlank()) "/${data.kodeGate}" else ""}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar      : ${data.waktuKeluar}${if (data.gateKeluar.isNotBlank()) "/${data.gateKeluar}" else ""}")
            if (data.durasiTeks.isNotBlank()) appendLine("Lama Parkir : ${data.durasiTeks}")
            appendLine("Biaya Parkir: Rp. ${rupiahFormat.format(totalAkhir)}")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("No Kartu    : ${data.pembayaran.nomorKartu}")
                appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(data.pembayaran.saldoAwal)}")
                appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            if (footer.isNotBlank()) appendLine(footer)
        }.trimEnd()
    }

    private fun formatGedungMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val lblTrx = labelTiketEfektif(data, "No. Transaksi").take(13).padEnd(13)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("$lblTrx : ${data.kodeTiket}")
            if (data.jenisKendaraan.isNotBlank()) appendLine("Jenis Kend.   : ${data.jenisKendaraan.uppercase(Locale("id", "ID"))}")
            if (data.platNomor.isNotBlank()) appendLine("No. Polisi    : ${data.platNomor}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Waktu Masuk   : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Waktu Keluar  : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks}")
            appendLine()
            appendLine("Tarif Parkir  : ${formatRp(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatGedungMode2(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String =
        formatGedungMode1(custom, data, judul, alamat, footer, totalAkhir, lebar)

    private fun formatGedungMode3(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String =
        formatGedungMode1(custom, data, judul, alamat, footer, totalAkhir, lebar)

    private fun formatGedungMode4(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String =
        formatGedungMode1(custom, data, judul, alamat, footer, totalAkhir, lebar)

    private fun formatGayaBankKcp(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisPenuh: String, garisTipis: String): String {
        val maxVal = (lebar - 12).coerceAtLeast(10)
        return buildString {
            appendLine(garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            if (data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk  : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar : ${data.waktuKeluar.take(maxVal)}")
            appendLine(garisTipis)
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (footer.isNotBlank()) { appendLine(garisTipis); appendLine(footer) }
            append(garisPenuh)
        }
    }

    private fun formatGayaInstitusi(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisBintang: String, garisTipis: String): String {
        val maxVal = (lebar - 13).coerceAtLeast(10)
        return buildString {
            appendLine(garisBintang)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("ID Tiket : ${data.kodeTiket.take(maxVal)}")
            if (data.platNomor.isNotBlank()) appendLine("No. Pol  : ${data.platNomor.take(maxVal)}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Tiba     : ${data.waktuMasuk.take(maxVal)}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar   : ${data.waktuKeluar.take(maxVal)}")
            appendLine(garisTipis)
            if (tampilkanDenda) appendLine("Denda    : ${formatRp(data.biayaDenda)}")
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (footer.isNotBlank()) { appendLine(garisTipis); appendLine(footer) }
            append(garisBintang)
        }
    }

    private fun formatGayaKomersial(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, catatan: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisPenuh: String, garisTipis: String): String {
        val maxVal = (lebar - 13).coerceAtLeast(10)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            appendLine(garisPenuh)
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket     : ${data.kodeTiket.take(maxVal)}")
            if (data.platNomor.isNotBlank()) appendLine("Plat No.  : ${data.platNomor.take(maxVal)}")
            appendLine(garisTipis)
            if (tampilkanDenda) appendLine("Denda     : ${formatRp(data.biayaDenda)}")
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (catatan.isNotBlank()) appendLine(catatan.take(lebar))
            if (footer.isNotBlank()) { appendLine(garisTipis); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatGayaRingkas(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisTipis: String): String {
        val maxVal = (lebar - 10).coerceAtLeast(10)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            if (data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            appendLine(garisTipis)
            if (tampilkanDenda) appendLine("Denda  : ${formatRp(data.biayaDenda)}")
            appendLine("Total  : ${formatRp(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(garisTipis); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatGayaKoreksi(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int, garisPenuh: String, garisTipis: String): String {
        val maxVal = (lebar - 14).coerceAtLeast(10)
        return buildString {
            appendLine(garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket        : ${data.kodeTiket.take(maxVal)}")
            appendLine(garisTipis)
            appendLine("Biaya Parkir : ${formatRp(data.biayaParkir)}")
            appendLine("Denda/Koreksi: ${formatRp(data.biayaDenda)}")
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (footer.isNotBlank()) { appendLine(garisTipis); appendLine(footer) }
            append(garisPenuh)
        }
    }

    private fun formatGayaStandar(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, tampilkanDenda: Boolean, lebar: Int, garisPenuh: String, garisTipis: String): String {
        val maxVal = (lebar - 10).coerceAtLeast(10)
        return buildString {
            appendLine(garisPenuh)
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("Tiket  : ${data.kodeTiket.take(maxVal)}")
            if (data.platNomor.isNotBlank()) appendLine("Plat   : ${data.platNomor.take(maxVal)}")
            appendLine(garisTipis)
            if (tampilkanDenda) appendLine("Denda  : ${formatRp(data.biayaDenda)}")
            lampirkanPembayaranLengkap(this, data, totalAkhir, maxVal)
            if (footer.isNotBlank()) { appendLine(garisTipis); appendLine(footer) }
            append(garisPenuh)
        }
    }

    private fun lampirkanPembayaranLengkap(sb: StringBuilder, data: DataStrukKeluar, totalAkhir: Long, maxVal: Int) {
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
                if (data.pembayaran.nomorReferensiQris.isNotBlank()) sb.appendLine("Ref. QRIS  : ${data.pembayaran.nomorReferensiQris.take(maxVal)}")
                sb.appendLine("Total      : ${formatRp(totalAkhir)}")
            }
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> {
                sb.appendLine("Bayar      : UANG ELEKTRONIK")
                if (data.pembayaran.nomorKartu.isNotBlank()) sb.appendLine("No. Kartu  : ${data.pembayaran.nomorKartu.take(maxVal)}")
                sb.appendLine("Saldo Awal : ${formatRp(data.pembayaran.saldoAwal)}")
                sb.appendLine("Sisa Saldo : ${formatRp(data.pembayaran.saldoTersisa)}")
            }
        }
    }
}
