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

    private fun formatMultilineRataan(teks: String, lebar: Int, perataan: PerataanTeksStruk): String {
        if (teks.isBlank()) return ""
        return teks.lines()
            .filter { it.isNotBlank() }
            .joinToString("\n") { baris -> ratakanBaris(baris.trim(), lebar, perataan) }
    }

    private fun labelTiketEfektif(data: DataStrukKeluar, fallback: String): String =
        data.labelTiket.trim().ifBlank { fallback }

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
        if (judul.isNotBlank()) sb.appendLine(judul)
        val lokasiTampil = data.namaLokasi.trim().ifBlank { labelLokasi.trim() }
        if (lokasiTampil.isNotBlank() && lokasiTampil.uppercase(Locale("id", "ID")) != judulBersih) {
            sb.appendLine(ratakanBaris(lokasiTampil, lebar, custom.rataLabelLokasi))
        }
        if (alamat.isNotBlank()) sb.appendLine(alamat)
        repeat(spasiSetelahLokasi.coerceAtLeast(1)) { sb.appendLine() }
        val subJudul = custom.subJudulDokumen.trim().uppercase(Locale("id", "ID"))
        if (subJudul.isNotBlank()) {
            sb.appendLine(ratakanBaris(subJudul, lebar, custom.rataSubJudul))
            sb.appendLine()
        }
    }

    fun format(custom: CustomTemplateStruk, data: DataStrukKeluar): String {
        val template = custom.template
        val lebarEfektif = when (custom.ukuranKarakter) {
            UkuranKarakterStruk.KECIL -> (data.lebarKarakter + 4).coerceIn(28, 48)
            UkuranKarakterStruk.NORMAL -> data.lebarKarakter.coerceIn(24, 48)
            UkuranKarakterStruk.BESAR -> (data.lebarKarakter - 4).coerceIn(22, 40)
        }
        val garisPenuh = "=".repeat(lebarEfektif)
        val garisTipis = "-".repeat(lebarEfektif)
        val garisBintang = "*".repeat(lebarEfektif)

        val judulRaw = custom.judul.trim().uppercase(Locale("id", "ID"))
        val judul = if (judulRaw.isNotBlank()) ratakanBaris(judulRaw, lebarEfektif, custom.rataJudul) else ""
        val labelLokasi = custom.labelLokasi.trim()
        val namaLokasiEfektif = data.namaLokasi.trim().ifBlank { labelLokasi }
        val alamatRaw = custom.alamatGedung.trim().ifBlank { data.alamatLokasi.trim() }
        val alamat = formatMultilineRataan(alamatRaw, lebarEfektif, custom.rataAlamat)

        val gateMasukEfektif = data.kodeGate.ifBlank { custom.kodeGate.ifBlank { template.kodeGateDefault } }
        val gateKeluarEfektif = data.gateKeluar.ifBlank { gateMasukEfektif }
        val labelTiketFinal = data.labelTiket.trim().ifBlank { custom.labelTiket.trim().ifBlank { template.labelTiketDefault } }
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
            TemplateStrukKeluar.MALL_MODE_1 -> formatMallMode1(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.MALL_MODE_2 -> formatMallMode2(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.MALL_MODE_3 -> formatMallMode3(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.MALL_MODE_4 -> formatMallMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.RUKO_MODE_1 -> formatRukoMode1(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.RUKO_MODE_2 -> formatRukoMode2(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.RUKO_MODE_3 -> formatRukoMode3(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.RUKO_MODE_4 -> formatRukoMode4(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.RUKO_MODE_5 -> formatRukoMode5(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.GEDUNG_MODE_1,
            TemplateStrukKeluar.GEDUNG_MODE_2,
            TemplateStrukKeluar.GEDUNG_MODE_3,
            TemplateStrukKeluar.GEDUNG_MODE_4 -> formatGedungTanpaGaris(custom, dataEfektif, judul, alamat, footer, totalAkhir, lebarEfektif)
            TemplateStrukKeluar.BANK_KCP -> formatGayaBankKcp(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebarEfektif, garisPenuh, garisTipis)
            TemplateStrukKeluar.UNIVERSITAS,
            TemplateStrukKeluar.KAMPUS_SEKOLAH,
            TemplateStrukKeluar.RUMAH_SAKIT_KLINIK -> formatGayaInstitusi(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, tampilkanDenda, lebarEfektif, garisBintang, garisTipis)
            TemplateStrukKeluar.MALL_KOMERSIAL,
            TemplateStrukKeluar.GEDUNG_PERKANTORAN -> formatGayaKomersial(custom, dataEfektif, judul, labelLokasi, alamat, catatan, footer, totalAkhir, tampilkanDenda, lebarEfektif, garisPenuh, garisTipis)
            TemplateStrukKeluar.RINGKAS_KASIR,
            TemplateStrukKeluar.RUMAH_MAKAN,
            TemplateStrukKeluar.TOKO_MAINAN,
            TemplateStrukKeluar.PASAR_RAKYAT -> formatGayaRingkas(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, tampilkanDenda, lebarEfektif, garisTipis)
            TemplateStrukKeluar.KOREKSI_DENDA_TIKET -> formatGayaKoreksi(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, lebarEfektif, garisPenuh, garisTipis)
            TemplateStrukKeluar.STANDAR_POS -> formatGayaStandar(custom, dataEfektif, judul, labelLokasi, alamat, footer, totalAkhir, tampilkanDenda, lebarEfektif, garisPenuh, garisTipis)
        }
    }

    private fun formatMallMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val kodeAtauPlat = data.kodeTiket.ifBlank { data.platNomor }
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            appendLine(jenis.take(lebar))
            if (kodeAtauPlat.isNotBlank()) appendLine("${labelTiketEfektif(data, "ID Tiket")} : $kodeAtauPlat")
            if (data.waktuMasuk.isNotBlank()) appendLine("In       : ${data.waktuMasuk}${if (data.kodeGate.isNotBlank()) " - ${data.kodeGate}" else ""}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Out      : ${data.waktuKeluar}${if (data.gateKeluar.isNotBlank()) " - ${data.gateKeluar}" else ""}")
            if (data.durasiTeks.isNotBlank()) appendLine("Duration : ${data.durasiTeks}")
            appendLine()
            appendLine("Biaya Parkir: ${formatRp(totalAkhir)}")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                appendLine("eMoney Balance: ${formatRp(data.pembayaran.saldoTersisa)}")
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("eMoney CardNo : ${data.pembayaran.nomorKartu}")
            }
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatMallMode2(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, labelLokasi: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val labelNota = labelTiketEfektif(data, "Nota").take(13).padEnd(13)
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, labelLokasi, alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("$labelNota : ${data.kodeTiket}")
            if (data.jenisKendaraan.isNotBlank()) appendLine("Tiket Masuk   : ${data.jenisKendaraan.uppercase(Locale("id", "ID"))}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Tanggal Masuk : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Tanggal Keluar: ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi        : ${data.durasiTeks}")
            appendLine()
            appendLine("Rp. ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("NO KARTU   : ${data.pembayaran.nomorKartu}")
                appendLine("Sisa Saldo : ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
        }.trimEnd()
    }

    private fun formatMallMode3(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val denda = if (data.biayaDenda > 0L) data.biayaDenda else 0L
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            appendLine("$jenis : ${data.platNomor.ifBlank { data.kodeTiket }}")
            appendLine("IN     : ${data.kodeGate.ifBlank { "-" }}   OUT : ${data.gateKeluar.ifBlank { "-" }}")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK  : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA   : ${data.durasiTeks}")
            appendLine("Sewa Parkir: Rp. ${rupiahFormat.format(data.biayaParkir)}")
            if (denda > 0L) appendLine("Denda/Pajak: Rp. ${rupiahFormat.format(denda)}")
            appendLine("Total      :\nRp. ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatMallMode4(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val labelTicket = labelTiketEfektif(data, "Ticket No").take(10).padEnd(10)
        val kendaraanGabung = listOf(data.jenisKendaraan, data.platNomor).filter { it.isNotBlank() }.joinToString(" \\ ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("$labelTicket : ${data.kodeTiket}")
            if (data.durasiTeks.isNotBlank()) appendLine("Duration   : ${data.durasiTeks}")
            if (data.waktuMasuk.isNotBlank()) appendLine("Entry      : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Exit       : ${data.waktuKeluar}")
            if (data.gateKeluar.isNotBlank()) appendLine("Pos        : ${data.gateKeluar}")
            if (kendaraanGabung.isNotBlank()) appendLine("Kendaraan  : $kendaraanGabung")
            appendLine("Parking Fee\nRp. ${rupiahFormat.format(totalAkhir)}")
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("Card       : ${data.pembayaran.nomorKartu}")
                appendLine("Saldo      : ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatRukoMode1(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val jenis = data.jenisKendaraan.uppercase(Locale("id", "ID")).ifBlank { "KENDARAAN" }
        val plat = data.platNomor.ifBlank { data.kodeTiket }
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            appendLine("$jenis : $plat")
            appendLine("IN     : ${data.kodeGate.ifBlank { "-" }}   OUT : ${data.gateKeluar.ifBlank { "-" }}")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK  : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA   : ${data.durasiTeks}")
            appendLine("Rp : ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
            if (data.pembayaran.metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) {
                appendLine()
                if (data.pembayaran.nomorKartu.isNotBlank()) appendLine("CARD        : ${data.pembayaran.nomorKartu}")
                appendLine("Saldo Awal  : Rp. ${rupiahFormat.format(data.pembayaran.saldoAwal)}")
                appendLine("Saldo Akhir : Rp. ${rupiahFormat.format(data.pembayaran.saldoTersisa)}")
            }
        }.trimEnd()
    }

    private fun formatRukoMode2(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val lblTiket = labelTiketEfektif(data, "Tiket").take(7).padEnd(7)
        val nopolJenis = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (data.namaOperator.isNotBlank()) appendLine("Petugas : ${data.namaOperator}")
            if (data.kodeTiket.isNotBlank()) appendLine("$lblTiket : ${data.kodeTiket}")
            if (nopolJenis.isNotBlank()) appendLine("Nopol   : $nopolJenis")
            if (data.waktuMasuk.isNotBlank()) appendLine("Masuk   : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("Keluar  : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("Durasi  : ${data.durasiTeks}")
            appendLine("Tarif   : ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatRukoMode3(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val jenisPlat = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (data.kodeTiket.isNotBlank()) appendLine("${labelTiketEfektif(data, "Tiket")}: ${data.kodeTiket}")
            if (jenisPlat.isNotBlank()) appendLine("NOPOL : $jenisPlat")
            if (data.waktuMasuk.isNotBlank()) appendLine("IN    : ${data.kodeGate.ifBlank { "-" }} / ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("OUT   : ${data.gateKeluar.ifBlank { "-" }} / ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("LAMA  : ${data.durasiTeks}")
            appendLine("BIAYA : Rp ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatRukoMode4(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
        val lblNota = labelTiketEfektif(data, "NOTA").take(7).padEnd(7)
        val kendaraanLine = listOf(data.platNomor, data.jenisKendaraan.uppercase(Locale("id", "ID"))).filter { it.isNotBlank() }.joinToString(" - ")
        return buildString {
            appendBlokHeaderLokasiSubJudul(this, custom, data, judul, "", alamat, lebar)
            if (kendaraanLine.isNotBlank()) appendLine("        / $kendaraanLine")
            if (data.kodeTiket.isNotBlank()) appendLine("$lblNota : ${data.kodeTiket}")
            if (data.waktuMasuk.isNotBlank()) appendLine("MASUK   : ${data.waktuMasuk}")
            if (data.waktuKeluar.isNotBlank()) appendLine("KELUAR  : ${data.waktuKeluar}")
            if (data.durasiTeks.isNotBlank()) appendLine("DURASI  : ${data.durasiTeks}")
            if (data.gateKeluar.isNotBlank()) appendLine("GERBANG : ${data.gateKeluar}")
            if (data.namaOperator.isNotBlank()) appendLine("PETUGAS : ${data.namaOperator}")
            appendLine("TARIF   : ${rupiahFormat.format(totalAkhir)}")
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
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
            if (footer.isNotBlank()) { appendLine(); appendLine(footer) }
        }.trimEnd()
    }

    private fun formatGedungTanpaGaris(custom: CustomTemplateStruk, data: DataStrukKeluar, judul: String, alamat: String, footer: String, totalAkhir: Long, lebar: Int): String {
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
