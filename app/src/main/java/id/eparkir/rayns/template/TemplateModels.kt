package id.eparkir.rayns.template

import org.json.JSONArray
import org.json.JSONObject

enum class PerataanTeksStruk(val kode: String) {
    LEFT("LEFT"),
    CENTER("CENTER"),
    RIGHT("RIGHT");

    companion object {
        fun fromKode(raw: String?): PerataanTeksStruk =
            entries.firstOrNull { it.kode.equals(raw, ignoreCase = true) } ?: CENTER
    }
}

enum class ModeKonfigurasiTemplate {
    SEDERHANA,
    LENGKAP
}

enum class SektorOperasional(val kode: String, val label: String) {
    MALL_HIBURAN("MALL_HIBURAN", "Mall & Hiburan"),
    RUKO_KOMERSIAL("RUKO_KOMERSIAL", "Ruko & Komersial"),
    GEDUNG_KANTOR("GEDUNG_KANTOR", "Gedung / Kantor"),
    RUMAH_SAKIT("RUMAH_SAKIT", "Rumah Sakit"),
    UNIVERSITAS("UNIVERSITAS", "Universitas"),
    BANK_KCP("BANK_KCP", "Bank & KCP"),
    MINIMARKET_RETAIL("MINIMARKET_RETAIL", "Minimarket / Retail"),
    WISATA_BUS("WISATA_BUS", "Wisata & Bus"),
    PASAR_MODERN("PASAR_MODERN", "Pasar Modern");

    companion object {
        fun fromKode(raw: String?): SektorOperasional =
            entries.firstOrNull { it.kode.equals(raw, ignoreCase = true) } ?: MALL_HIBURAN
    }
}

enum class ModeAutoCut(val kode: String, val label: String) {
    NONE("NONE", "Tanpa Potong"),
    PER_COPY("PER_COPY", "Potong per Copy"),
    FINAL_ONLY("FINAL_ONLY", "Potong di Akhir Struk");

    companion object {
        fun fromKode(raw: String?): ModeAutoCut =
            entries.firstOrNull { it.kode.equals(raw, ignoreCase = true) } ?: FINAL_ONLY
    }
}

enum class FormatPajakStruk(val kode: String, val label: String) {
    PERCENT_AND_AMOUNT("PERCENT_AND_AMOUNT", "% & Nominal"),
    AMOUNT_ONLY("AMOUNT_ONLY", "Nominal Saja"),
    PERCENT_ONLY("PERCENT_ONLY", "Persentase Saja");

    companion object {
        fun fromKode(raw: String?): FormatPajakStruk =
            entries.firstOrNull { it.kode.equals(raw, ignoreCase = true) } ?: PERCENT_AND_AMOUNT
    }
}

enum class PosisiBlokBayar(val kode: String, val label: String) {
    BEFORE_TOTAL("BEFORE_TOTAL", "Sebelum Total"),
    AFTER_TOTAL("AFTER_TOTAL", "Setelah Total"),
    BELOW_DISCLAIMER("BELOW_DISCLAIMER", "Di Bawah Disclaimer");

    companion object {
        fun fromKode(raw: String?): PosisiBlokBayar =
            entries.firstOrNull { it.kode.equals(raw, ignoreCase = true) } ?: AFTER_TOTAL
    }
}

enum class BlokStrukType(val kode: String, val badge: String, val defaultLabel: String, val locked: Boolean = false) {
    LOGO("LOGO", "Logo", "Logo & Brand Utama"),
    LEGAL("LEGAL", "Legal", "Badan Hukum / NPWPD / Perda"),
    TIKET("TIKET", "Tiket", "No. Nota / Tiket Masuk"),
    KENDARAAN("KENDARAAN", "Kendaraan", "No. Polisi & Golongan"),
    SEKTOR("SEKTOR", "Sektor", "Modul Khusus Sektor"),
    GATE("GATE", "Gate", "Gate In / Gate Out"),
    WAKTU("WAKTU", "Waktu", "Waktu Masuk & Keluar"),
    DURASI("DURASI", "Durasi", "Durasi & Lama Parkir"),
    PETUGAS("PETUGAS", "Petugas", "Kasir / Shift Kerja"),
    TARIF("TARIF", "Tarif", "Tarif Dasar & Progresif"),
    DENDA("DENDA", "Denda", "Denda & Biaya Koreksi"),
    TOTAL("TOTAL", "TOTAL", "TOTAL BIAYA", locked = true),
    BAYAR("BAYAR", "Bayar", "Metode Pembayaran & Saldo"),
    FOOTER("FOOTER", "Footer", "Disclaimer & Footer");

    companion object {
        fun fromKode(raw: String?): BlokStrukType =
            entries.firstOrNull { it.kode.equals(raw, ignoreCase = true) } ?: TIKET
    }
}

data class SwitchLabelConfig(
    val enabled: Boolean,
    val label: String,
    val defaultLabel: String
) {
    fun effectiveLabel(): String = label.trim().ifEmpty { defaultLabel }

    fun resetLabel(): SwitchLabelConfig = copy(label = defaultLabel)

    fun toJson(): JSONObject = JSONObject()
        .put("enabled", enabled)
        .put("label", label)
        .put("defaultLabel", defaultLabel)

    companion object {
        fun fromJson(obj: JSONObject?, fallbackEnabled: Boolean, fallbackLabel: String): SwitchLabelConfig {
            if (obj == null) return SwitchLabelConfig(fallbackEnabled, fallbackLabel, fallbackLabel)
            val def = obj.optString("defaultLabel", fallbackLabel).ifBlank { fallbackLabel }
            val lbl = obj.optString("label", def)
            return SwitchLabelConfig(
                enabled = obj.optBoolean("enabled", fallbackEnabled),
                label = lbl,
                defaultLabel = def
            )
        }
    }
}

data class BlokStrukItem(
    val type: BlokStrukType,
    val switchConfig: SwitchLabelConfig
) {
    fun toJson(): JSONObject = JSONObject()
        .put("type", type.kode)
        .put("switch", switchConfig.toJson())

    companion object {
        fun fromJson(obj: JSONObject): BlokStrukItem {
            val type = BlokStrukType.fromKode(obj.optString("type"))
            val sw = SwitchLabelConfig.fromJson(
                obj = obj.optJSONObject("switch"),
                fallbackEnabled = true,
                fallbackLabel = type.defaultLabel
            )
            return BlokStrukItem(type = type, switchConfig = sw)
        }
    }
}

data class OverrideAturanTemplate(
    val gateKode: String = "ALL",
    val golonganKendaraan: String = "ALL",
    val shiftKode: String = "ALL"
) {
    fun toJson(): JSONObject = JSONObject()
        .put("gateKode", gateKode)
        .put("golonganKendaraan", golonganKendaraan)
        .put("shiftKode", shiftKode)

    companion object {
        fun fromJson(obj: JSONObject?): OverrideAturanTemplate = OverrideAturanTemplate(
            gateKode = obj?.optString("gateKode", "ALL") ?: "ALL",
            golonganKendaraan = obj?.optString("golonganKendaraan", "ALL") ?: "ALL",
            shiftKode = obj?.optString("shiftKode", "ALL") ?: "ALL"
        )
    }
}

data class IdentitasLegalitasConfig(
    val badanHukum: SwitchLabelConfig = SwitchLabelConfig(true, "PT. PARKIR NUSANTARA", "PT. PARKIR NUSANTARA"),
    val npwpd: SwitchLabelConfig = SwitchLabelConfig(false, "NPWPD / PBJT", "NPWPD / PBJT"),
    val skPerda: SwitchLabelConfig = SwitchLabelConfig(false, "SK / Perda Retribusi", "SK / Perda Retribusi"),
    val judulHeader: SwitchLabelConfig = SwitchLabelConfig(true, "STRUK PARKIR KELUAR", "STRUK PARKIR KELUAR"),
    val subHeader: SwitchLabelConfig = SwitchLabelConfig(true, "AREA PARKIR", "AREA PARKIR"),
    val namaLokasi: SwitchLabelConfig = SwitchLabelConfig(true, "Lokasi Parkir", "Lokasi Parkir"),
    val subJudulDokumen: SwitchLabelConfig = SwitchLabelConfig(true, "BUKTI PEMBAYARAN PARKIR", "BUKTI PEMBAYARAN PARKIR"),
    val alamat: SwitchLabelConfig = SwitchLabelConfig(true, "Alamat Lokasi", "Alamat Lokasi"),
    val callCenter: SwitchLabelConfig = SwitchLabelConfig(false, "Call Center / WA", "Call Center / WA"),
    val asuransi: SwitchLabelConfig = SwitchLabelConfig(false, "Info Asuransi", "Info Asuransi"),
    val catatanLegal: SwitchLabelConfig = SwitchLabelConfig(false, "Ket. Tambahan", "Ket. Tambahan"),
    val tagStatusCetak: String = "DEFAULT",
    val samarkanIdentitas: Boolean = false,
    val rataJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val rataLokasi: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val rataSubJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val rataAlamat: PerataanTeksStruk = PerataanTeksStruk.CENTER
) {
    fun toJson(): JSONObject = JSONObject()
        .put("badanHukum", badanHukum.toJson())
        .put("npwpd", npwpd.toJson())
        .put("skPerda", skPerda.toJson())
        .put("judulHeader", judulHeader.toJson())
        .put("subHeader", subHeader.toJson())
        .put("namaLokasi", namaLokasi.toJson())
        .put("subJudulDokumen", subJudulDokumen.toJson())
        .put("alamat", alamat.toJson())
        .put("callCenter", callCenter.toJson())
        .put("asuransi", asuransi.toJson())
        .put("catatanLegal", catatanLegal.toJson())
        .put("tagStatusCetak", tagStatusCetak)
        .put("samarkanIdentitas", samarkanIdentitas)
        .put("rataJudul", rataJudul.kode)
        .put("rataLokasi", rataLokasi.kode)
        .put("rataSubJudul", rataSubJudul.kode)
        .put("rataAlamat", rataAlamat.kode)

    companion object {
        fun fromJson(obj: JSONObject?): IdentitasLegalitasConfig {
            val d = IdentitasLegalitasConfig()
            if (obj == null) return d
            return IdentitasLegalitasConfig(
                badanHukum = SwitchLabelConfig.fromJson(obj.optJSONObject("badanHukum"), d.badanHukum.enabled, d.badanHukum.defaultLabel),
                npwpd = SwitchLabelConfig.fromJson(obj.optJSONObject("npwpd"), d.npwpd.enabled, d.npwpd.defaultLabel),
                skPerda = SwitchLabelConfig.fromJson(obj.optJSONObject("skPerda"), d.skPerda.enabled, d.skPerda.defaultLabel),
                judulHeader = SwitchLabelConfig.fromJson(obj.optJSONObject("judulHeader"), d.judulHeader.enabled, d.judulHeader.defaultLabel),
                subHeader = SwitchLabelConfig.fromJson(obj.optJSONObject("subHeader"), d.subHeader.enabled, d.subHeader.defaultLabel),
                namaLokasi = SwitchLabelConfig.fromJson(obj.optJSONObject("namaLokasi"), d.namaLokasi.enabled, d.namaLokasi.defaultLabel),
                subJudulDokumen = SwitchLabelConfig.fromJson(obj.optJSONObject("subJudulDokumen"), d.subJudulDokumen.enabled, d.subJudulDokumen.defaultLabel),
                alamat = SwitchLabelConfig.fromJson(obj.optJSONObject("alamat"), d.alamat.enabled, d.alamat.defaultLabel),
                callCenter = SwitchLabelConfig.fromJson(obj.optJSONObject("callCenter"), d.callCenter.enabled, d.callCenter.defaultLabel),
                asuransi = SwitchLabelConfig.fromJson(obj.optJSONObject("asuransi"), d.asuransi.enabled, d.asuransi.defaultLabel),
                catatanLegal = SwitchLabelConfig.fromJson(obj.optJSONObject("catatanLegal"), d.catatanLegal.enabled, d.catatanLegal.defaultLabel),
                tagStatusCetak = obj.optString("tagStatusCetak", d.tagStatusCetak),
                samarkanIdentitas = obj.optBoolean("samarkanIdentitas", d.samarkanIdentitas),
                rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                rataLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLokasi")),
                rataSubJudul = PerataanTeksStruk.fromKode(obj.optString("rataSubJudul")),
                rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat"))
            )
        }
    }
}

data class MediaVisualConfig(
    val bilingualIdEn: SwitchLabelConfig = SwitchLabelConfig(false, "ID / EN", "ID / EN"),
    val logoUtama: SwitchLabelConfig = SwitchLabelConfig(true, "LOGO UTAMA", "LOGO UTAMA"),
    val logoUrl: String = "",
    val logoCachePath: String = "",
    val logoWidthMm: Int = 64,
    val logoAlign: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val logoDither: SwitchLabelConfig = SwitchLabelConfig(true, "Dither Thermal", "Dither Thermal"),
    val spasiSetelahLogo: SwitchLabelConfig = SwitchLabelConfig(true, "Spasi Setelah Logo", "Spasi Setelah Logo"),
    val logoPemda: SwitchLabelConfig = SwitchLabelConfig(false, "DISHUB / PEMDA", "DISHUB / PEMDA"),
    val qrCode: SwitchLabelConfig = SwitchLabelConfig(false, "SCAN VALIDASI", "SCAN VALIDASI"),
    val qrPosisi: String = "BELOW_FOOTER",
    val qrUkuranMm: Int = 32,
    val teksBawahQr: SwitchLabelConfig = SwitchLabelConfig(false, "Scan QR untuk validasi", "Scan QR untuk validasi"),
    val barcode1d: SwitchLabelConfig = SwitchLabelConfig(false, "BARCODE TIKET", "BARCODE TIKET"),
    val capStatus: SwitchLabelConfig = SwitchLabelConfig(false, "STATUS PEMBAYARAN", "STATUS PEMBAYARAN"),
    val gayaCap: String = "BOX_DOTTED",
    val capHanyaNonTunai: SwitchLabelConfig = SwitchLabelConfig(true, "Hanya Non-Tunai / Lunas", "Hanya Non-Tunai / Lunas")
) {
    fun toJson(): JSONObject = JSONObject()
        .put("bilingualIdEn", bilingualIdEn.toJson())
        .put("logoUtama", logoUtama.toJson())
        .put("logoUrl", logoUrl)
        .put("logoCachePath", logoCachePath)
        .put("logoWidthMm", logoWidthMm)
        .put("logoAlign", logoAlign.kode)
        .put("logoDither", logoDither.toJson())
        .put("spasiSetelahLogo", spasiSetelahLogo.toJson())
        .put("logoPemda", logoPemda.toJson())
        .put("qrCode", qrCode.toJson())
        .put("qrPosisi", qrPosisi)
        .put("qrUkuranMm", qrUkuranMm)
        .put("teksBawahQr", teksBawahQr.toJson())
        .put("barcode1d", barcode1d.toJson())
        .put("capStatus", capStatus.toJson())
        .put("gayaCap", gayaCap)
        .put("capHanyaNonTunai", capHanyaNonTunai.toJson())

    companion object {
        fun fromJson(obj: JSONObject?): MediaVisualConfig {
            val d = MediaVisualConfig()
            if (obj == null) return d
            return MediaVisualConfig(
                bilingualIdEn = SwitchLabelConfig.fromJson(obj.optJSONObject("bilingualIdEn"), d.bilingualIdEn.enabled, d.bilingualIdEn.defaultLabel),
                logoUtama = SwitchLabelConfig.fromJson(obj.optJSONObject("logoUtama"), d.logoUtama.enabled, d.logoUtama.defaultLabel),
                logoUrl = obj.optString("logoUrl", d.logoUrl),
                logoCachePath = obj.optString("logoCachePath", d.logoCachePath),
                logoWidthMm = obj.optInt("logoWidthMm", d.logoWidthMm),
                logoAlign = PerataanTeksStruk.fromKode(obj.optString("logoAlign")),
                logoDither = SwitchLabelConfig.fromJson(obj.optJSONObject("logoDither"), d.logoDither.enabled, d.logoDither.defaultLabel),
                spasiSetelahLogo = SwitchLabelConfig.fromJson(obj.optJSONObject("spasiSetelahLogo"), d.spasiSetelahLogo.enabled, d.spasiSetelahLogo.defaultLabel),
                logoPemda = SwitchLabelConfig.fromJson(obj.optJSONObject("logoPemda"), d.logoPemda.enabled, d.logoPemda.defaultLabel),
                qrCode = SwitchLabelConfig.fromJson(obj.optJSONObject("qrCode"), d.qrCode.enabled, d.qrCode.defaultLabel),
                qrPosisi = obj.optString("qrPosisi", d.qrPosisi),
                qrUkuranMm = obj.optInt("qrUkuranMm", d.qrUkuranMm),
                teksBawahQr = SwitchLabelConfig.fromJson(obj.optJSONObject("teksBawahQr"), d.teksBawahQr.enabled, d.teksBawahQr.defaultLabel),
                barcode1d = SwitchLabelConfig.fromJson(obj.optJSONObject("barcode1d"), d.barcode1d.enabled, d.barcode1d.defaultLabel),
                capStatus = SwitchLabelConfig.fromJson(obj.optJSONObject("capStatus"), d.capStatus.enabled, d.capStatus.defaultLabel),
                gayaCap = obj.optString("gayaCap", d.gayaCap),
                capHanyaNonTunai = SwitchLabelConfig.fromJson(obj.optJSONObject("capHanyaNonTunai"), d.capHanyaNonTunai.enabled, d.capHanyaNonTunai.defaultLabel)
            )
        }
    }
}

data class FormatHardwareConfig(
    val lebarKertasMm: Int = 58,
    val autoWrap: SwitchLabelConfig = SwitchLabelConfig(true, "Penyesuaian Kolom Otomatis", "Penyesuaian Kolom Otomatis"),
    val fontHeaderSp: Int = 16,
    val boldHeader: Boolean = true,
    val fontLokasiSp: Int = 12,
    val boldLokasi: Boolean = true,
    val fontBodySp: Int = 12,
    val boldBody: Boolean = false,
    val fontTotalSp: Int = 14,
    val boldTotal: Boolean = true,
    val fontFooterSp: Int = 10,
    val boldFooter: Boolean = false,
    val karakterGaris: String = "-",
    val tampilkanGaris: SwitchLabelConfig = SwitchLabelConfig(true, "Garis Pembatas", "Garis Pembatas"),
    val garisSetelahLogo: SwitchLabelConfig = SwitchLabelConfig(false, "Garis Setelah Logo", "Garis Setelah Logo"),
    val garisSetelahLokasi: SwitchLabelConfig = SwitchLabelConfig(true, "Garis Setelah Lokasi", "Garis Setelah Lokasi"),
    val garisSetelahDurasi: SwitchLabelConfig = SwitchLabelConfig(true, "Garis Setelah Durasi", "Garis Setelah Durasi"),
    val garisSebelumTotal: SwitchLabelConfig = SwitchLabelConfig(true, "Garis Sebelum Total", "Garis Sebelum Total"),
    val garisSetelahTotal: SwitchLabelConfig = SwitchLabelConfig(true, "Garis Setelah Total", "Garis Setelah Total"),
    val garisPenutup: SwitchLabelConfig = SwitchLabelConfig(false, "Garis Penutup Struk", "Garis Penutup Struk"),
    val lineSpacing: Int = 1,
    val spasiAtasFooter: Int = 2,
    val feedLines: Int = 3,
    val autoCut: SwitchLabelConfig = SwitchLabelConfig(true, "Auto-Cut Kertas", "Auto-Cut Kertas"),
    val modeAutoCut: ModeAutoCut = ModeAutoCut.FINAL_ONLY,
    val jumlahCopy: Int = 1,
    val jedaAntarCopyMs: Int = 500,
    val cashDrawer: SwitchLabelConfig = SwitchLabelConfig(false, "Buka Laci Kasir", "Buka Laci Kasir"),
    val arsipKasirRingkas: SwitchLabelConfig = SwitchLabelConfig(false, "Salinan Arsip Kasir", "Salinan Arsip Kasir")
) {
    fun toJson(): JSONObject = JSONObject()
        .put("lebarKertasMm", lebarKertasMm)
        .put("autoWrap", autoWrap.toJson())
        .put("fontHeaderSp", fontHeaderSp)
        .put("boldHeader", boldHeader)
        .put("fontLokasiSp", fontLokasiSp)
        .put("boldLokasi", boldLokasi)
        .put("fontBodySp", fontBodySp)
        .put("boldBody", boldBody)
        .put("fontTotalSp", fontTotalSp)
        .put("boldTotal", boldTotal)
        .put("fontFooterSp", fontFooterSp)
        .put("boldFooter", boldFooter)
        .put("karakterGaris", karakterGaris)
        .put("tampilkanGaris", tampilkanGaris.toJson())
        .put("garisSetelahLogo", garisSetelahLogo.toJson())
        .put("garisSetelahLokasi", garisSetelahLokasi.toJson())
        .put("garisSetelahDurasi", garisSetelahDurasi.toJson())
        .put("garisSebelumTotal", garisSebelumTotal.toJson())
        .put("garisSetelahTotal", garisSetelahTotal.toJson())
        .put("garisPenutup", garisPenutup.toJson())
        .put("lineSpacing", lineSpacing)
        .put("spasiAtasFooter", spasiAtasFooter)
        .put("feedLines", feedLines)
        .put("autoCut", autoCut.toJson())
        .put("modeAutoCut", modeAutoCut.kode)
        .put("jumlahCopy", jumlahCopy)
        .put("jedaAntarCopyMs", jedaAntarCopyMs)
        .put("cashDrawer", cashDrawer.toJson())
        .put("arsipKasirRingkas", arsipKasirRingkas.toJson())

    companion object {
        fun fromJson(obj: JSONObject?): FormatHardwareConfig {
            val d = FormatHardwareConfig()
            if (obj == null) return d
            return FormatHardwareConfig(
                lebarKertasMm = if (obj.optInt("lebarKertasMm", d.lebarKertasMm) == 80) 80 else 58,
                autoWrap = SwitchLabelConfig.fromJson(obj.optJSONObject("autoWrap"), d.autoWrap.enabled, d.autoWrap.defaultLabel),
                fontHeaderSp = obj.optInt("fontHeaderSp", d.fontHeaderSp),
                boldHeader = obj.optBoolean("boldHeader", d.boldHeader),
                fontLokasiSp = obj.optInt("fontLokasiSp", d.fontLokasiSp),
                boldLokasi = obj.optBoolean("boldLokasi", d.boldLokasi),
                fontBodySp = obj.optInt("fontBodySp", d.fontBodySp),
                boldBody = obj.optBoolean("boldBody", d.boldBody),
                fontTotalSp = obj.optInt("fontTotalSp", d.fontTotalSp),
                boldTotal = obj.optBoolean("boldTotal", d.boldTotal),
                fontFooterSp = obj.optInt("fontFooterSp", d.fontFooterSp),
                boldFooter = obj.optBoolean("boldFooter", d.boldFooter),
                karakterGaris = obj.optString("karakterGaris", d.karakterGaris),
                tampilkanGaris = SwitchLabelConfig.fromJson(obj.optJSONObject("tampilkanGaris"), d.tampilkanGaris.enabled, d.tampilkanGaris.defaultLabel),
                garisSetelahLogo = SwitchLabelConfig.fromJson(obj.optJSONObject("garisSetelahLogo"), d.garisSetelahLogo.enabled, d.garisSetelahLogo.defaultLabel),
                garisSetelahLokasi = SwitchLabelConfig.fromJson(obj.optJSONObject("garisSetelahLokasi"), d.garisSetelahLokasi.enabled, d.garisSetelahLokasi.defaultLabel),
                garisSetelahDurasi = SwitchLabelConfig.fromJson(obj.optJSONObject("garisSetelahDurasi"), d.garisSetelahDurasi.enabled, d.garisSetelahDurasi.defaultLabel),
                garisSebelumTotal = SwitchLabelConfig.fromJson(obj.optJSONObject("garisSebelumTotal"), d.garisSebelumTotal.enabled, d.garisSebelumTotal.defaultLabel),
                garisSetelahTotal = SwitchLabelConfig.fromJson(obj.optJSONObject("garisSetelahTotal"), d.garisSetelahTotal.enabled, d.garisSetelahTotal.defaultLabel),
                garisPenutup = SwitchLabelConfig.fromJson(obj.optJSONObject("garisPenutup"), d.garisPenutup.enabled, d.garisPenutup.defaultLabel),
                lineSpacing = obj.optInt("lineSpacing", d.lineSpacing),
                spasiAtasFooter = obj.optInt("spasiAtasFooter", d.spasiAtasFooter),
                feedLines = obj.optInt("feedLines", d.feedLines),
                autoCut = SwitchLabelConfig.fromJson(obj.optJSONObject("autoCut"), d.autoCut.enabled, d.autoCut.defaultLabel),
                modeAutoCut = ModeAutoCut.fromKode(obj.optString("modeAutoCut")),
                jumlahCopy = obj.optInt("jumlahCopy", d.jumlahCopy).coerceIn(1, 5),
                jedaAntarCopyMs = obj.optInt("jedaAntarCopyMs", d.jedaAntarCopyMs).coerceIn(0, 5000),
                cashDrawer = SwitchLabelConfig.fromJson(obj.optJSONObject("cashDrawer"), d.cashDrawer.enabled, d.cashDrawer.defaultLabel),
                arsipKasirRingkas = SwitchLabelConfig.fromJson(obj.optJSONObject("arsipKasirRingkas"), d.arsipKasirRingkas.enabled, d.arsipKasirRingkas.defaultLabel)
            )
        }
    }
}

data class ModulSektorConfig(
    val sektorAktif: SektorOperasional = SektorOperasional.MALL_HIBURAN,
    val tiket: SwitchLabelConfig = SwitchLabelConfig(true, "No. Nota / Tiket", "No. Nota / Tiket"),
    val prefixTiket: String = "TKT-",
    val modeTiket: String = "ALFANUMERIK",
    val refTiketAsal: SwitchLabelConfig = SwitchLabelConfig(false, "Ref. Tiket Masuk", "Ref. Tiket Masuk"),
    val seriStruk: SwitchLabelConfig = SwitchLabelConfig(false, "No. Seri Struk", "No. Seri Struk"),
    val platNomor: SwitchLabelConfig = SwitchLabelConfig(true, "No. Polisi", "No. Polisi"),
    val golonganKendaraan: SwitchLabelConfig = SwitchLabelConfig(true, "Golongan", "Golongan"),
    val memberId: SwitchLabelConfig = SwitchLabelConfig(false, "ID Member", "ID Member"),
    val gateInOut: SwitchLabelConfig = SwitchLabelConfig(true, "Gate In / Out", "Gate In / Out"),
    val gateMasukDefault: String = "GATE-01",
    val gateKeluarDefault: String = "GATE-OUT",
    val operator: SwitchLabelConfig = SwitchLabelConfig(true, "Kasir / Petugas", "Kasir / Petugas"),
    val shift: SwitchLabelConfig = SwitchLabelConfig(true, "Shift Kerja", "Shift Kerja"),
    val waktuMasukKeluar: SwitchLabelConfig = SwitchLabelConfig(true, "Masuk / Keluar", "Masuk / Keluar"),
    val formatJamSajaKeluar: SwitchLabelConfig = SwitchLabelConfig(false, "Format Jam Saja", "Format Jam Saja"),
    val formatHariLengkap: SwitchLabelConfig = SwitchLabelConfig(false, "Format Hari Lengkap", "Format Hari Lengkap"),
    val durasi: SwitchLabelConfig = SwitchLabelConfig(true, "Durasi Parkir", "Durasi Parkir"),
    val menginap: SwitchLabelConfig = SwitchLabelConfig(false, "Menginap", "Menginap"),
    // Retail / Minimarket
    val retailNoStrukBelanja: SwitchLabelConfig = SwitchLabelConfig(false, "No. Struk Belanja", "No. Struk Belanja"),
    val retailDiskonMinBelanja: SwitchLabelConfig = SwitchLabelConfig(false, "Potongan Belanja", "Potongan Belanja"),
    val retailVoucherPoin: SwitchLabelConfig = SwitchLabelConfig(false, "Voucher / Poin", "Voucher / Poin"),
    // RS / Klinik
    val rsAmbulansGratis: SwitchLabelConfig = SwitchLabelConfig(false, "Ambulans / IGD", "Ambulans / IGD"),
    val rsRawatInap: SwitchLabelConfig = SwitchLabelConfig(false, "Pasien Rawat Inap", "Pasien Rawat Inap"),
    val rsBebasKlakson: SwitchLabelConfig = SwitchLabelConfig(false, "Area Tenang RS", "Area Tenang RS"),
    // Kampus
    val kampusKtmNip: SwitchLabelConfig = SwitchLabelConfig(false, "NIM / NIP Civitas", "NIM / NIP Civitas"),
    val kampusKategori: SwitchLabelConfig = SwitchLabelConfig(false, "Status Civitas", "Status Civitas"),
    // Wisata & Zona
    val wisataZonaLantai: SwitchLabelConfig = SwitchLabelConfig(false, "Zona / Lantai", "Zona / Lantai"),
    val wisataEventPass: SwitchLabelConfig = SwitchLabelConfig(false, "Tiket Wisata / Event", "Tiket Wisata / Event")
) {
    fun toJson(): JSONObject = JSONObject()
        .put("sektorAktif", sektorAktif.kode)
        .put("tiket", tiket.toJson())
        .put("prefixTiket", prefixTiket)
        .put("modeTiket", modeTiket)
        .put("refTiketAsal", refTiketAsal.toJson())
        .put("seriStruk", seriStruk.toJson())
        .put("platNomor", platNomor.toJson())
        .put("golonganKendaraan", golonganKendaraan.toJson())
        .put("memberId", memberId.toJson())
        .put("gateInOut", gateInOut.toJson())
        .put("gateMasukDefault", gateMasukDefault)
        .put("gateKeluarDefault", gateKeluarDefault)
        .put("operator", operator.toJson())
        .put("shift", shift.toJson())
        .put("waktuMasukKeluar", waktuMasukKeluar.toJson())
        .put("formatJamSajaKeluar", formatJamSajaKeluar.toJson())
        .put("formatHariLengkap", formatHariLengkap.toJson())
        .put("durasi", durasi.toJson())
        .put("menginap", menginap.toJson())
        .put("retailNoStrukBelanja", retailNoStrukBelanja.toJson())
        .put("retailDiskonMinBelanja", retailDiskonMinBelanja.toJson())
        .put("retailVoucherPoin", retailVoucherPoin.toJson())
        .put("rsAmbulansGratis", rsAmbulansGratis.toJson())
        .put("rsRawatInap", rsRawatInap.toJson())
        .put("rsBebasKlakson", rsBebasKlakson.toJson())
        .put("kampusKtmNip", kampusKtmNip.toJson())
        .put("kampusKategori", kampusKategori.toJson())
        .put("wisataZonaLantai", wisataZonaLantai.toJson())
        .put("wisataEventPass", wisataEventPass.toJson())

    companion object {
        fun fromJson(obj: JSONObject?): ModulSektorConfig {
            val d = ModulSektorConfig()
            if (obj == null) return d
            return ModulSektorConfig(
                sektorAktif = SektorOperasional.fromKode(obj.optString("sektorAktif")),
                tiket = SwitchLabelConfig.fromJson(obj.optJSONObject("tiket"), d.tiket.enabled, d.tiket.defaultLabel),
                prefixTiket = obj.optString("prefixTiket", d.prefixTiket),
                modeTiket = obj.optString("modeTiket", d.modeTiket),
                refTiketAsal = SwitchLabelConfig.fromJson(obj.optJSONObject("refTiketAsal"), d.refTiketAsal.enabled, d.refTiketAsal.defaultLabel),
                seriStruk = SwitchLabelConfig.fromJson(obj.optJSONObject("seriStruk"), d.seriStruk.enabled, d.seriStruk.defaultLabel),
                platNomor = SwitchLabelConfig.fromJson(obj.optJSONObject("platNomor"), d.platNomor.enabled, d.platNomor.defaultLabel),
                golonganKendaraan = SwitchLabelConfig.fromJson(obj.optJSONObject("golonganKendaraan"), d.golonganKendaraan.enabled, d.golonganKendaraan.defaultLabel),
                memberId = SwitchLabelConfig.fromJson(obj.optJSONObject("memberId"), d.memberId.enabled, d.memberId.defaultLabel),
                gateInOut = SwitchLabelConfig.fromJson(obj.optJSONObject("gateInOut"), d.gateInOut.enabled, d.gateInOut.defaultLabel),
                gateMasukDefault = obj.optString("gateMasukDefault", d.gateMasukDefault),
                gateKeluarDefault = obj.optString("gateKeluarDefault", d.gateKeluarDefault),
                operator = SwitchLabelConfig.fromJson(obj.optJSONObject("operator"), d.operator.enabled, d.operator.defaultLabel),
                shift = SwitchLabelConfig.fromJson(obj.optJSONObject("shift"), d.shift.enabled, d.shift.defaultLabel),
                waktuMasukKeluar = SwitchLabelConfig.fromJson(obj.optJSONObject("waktuMasukKeluar"), d.waktuMasukKeluar.enabled, d.waktuMasukKeluar.defaultLabel),
                formatJamSajaKeluar = SwitchLabelConfig.fromJson(obj.optJSONObject("formatJamSajaKeluar"), d.formatJamSajaKeluar.enabled, d.formatJamSajaKeluar.defaultLabel),
                formatHariLengkap = SwitchLabelConfig.fromJson(obj.optJSONObject("formatHariLengkap"), d.formatHariLengkap.enabled, d.formatHariLengkap.defaultLabel),
                durasi = SwitchLabelConfig.fromJson(obj.optJSONObject("durasi"), d.durasi.enabled, d.durasi.defaultLabel),
                menginap = SwitchLabelConfig.fromJson(obj.optJSONObject("menginap"), d.menginap.enabled, d.menginap.defaultLabel),
                retailNoStrukBelanja = SwitchLabelConfig.fromJson(obj.optJSONObject("retailNoStrukBelanja"), d.retailNoStrukBelanja.enabled, d.retailNoStrukBelanja.defaultLabel),
                retailDiskonMinBelanja = SwitchLabelConfig.fromJson(obj.optJSONObject("retailDiskonMinBelanja"), d.retailDiskonMinBelanja.enabled, d.retailDiskonMinBelanja.defaultLabel),
                retailVoucherPoin = SwitchLabelConfig.fromJson(obj.optJSONObject("retailVoucherPoin"), d.retailVoucherPoin.enabled, d.retailVoucherPoin.defaultLabel),
                rsAmbulansGratis = SwitchLabelConfig.fromJson(obj.optJSONObject("rsAmbulansGratis"), d.rsAmbulansGratis.enabled, d.rsAmbulansGratis.defaultLabel),
                rsRawatInap = SwitchLabelConfig.fromJson(obj.optJSONObject("rsRawatInap"), d.rsRawatInap.enabled, d.rsRawatInap.defaultLabel),
                rsBebasKlakson = SwitchLabelConfig.fromJson(obj.optJSONObject("rsBebasKlakson"), d.rsBebasKlakson.enabled, d.rsBebasKlakson.defaultLabel),
                kampusKtmNip = SwitchLabelConfig.fromJson(obj.optJSONObject("kampusKtmNip"), d.kampusKtmNip.enabled, d.kampusKtmNip.defaultLabel),
                kampusKategori = SwitchLabelConfig.fromJson(obj.optJSONObject("kampusKategori"), d.kampusKategori.enabled, d.kampusKategori.defaultLabel),
                wisataZonaLantai = SwitchLabelConfig.fromJson(obj.optJSONObject("wisataZonaLantai"), d.wisataZonaLantai.enabled, d.wisataZonaLantai.defaultLabel),
                wisataEventPass = SwitchLabelConfig.fromJson(obj.optJSONObject("wisataEventPass"), d.wisataEventPass.enabled, d.wisataEventPass.defaultLabel)
            )
        }
    }
}

data class TarifPembayaranConfig(
    val biayaParkir: SwitchLabelConfig = SwitchLabelConfig(true, "Biaya Parkir", "Biaya Parkir"),
    val tarifDasar: SwitchLabelConfig = SwitchLabelConfig(true, "Tarif Dasar", "Tarif Dasar"),
    val tarifProgresif: SwitchLabelConfig = SwitchLabelConfig(true, "Progresif", "Progresif"),
    val gracePeriodMenit: Int = 15,
    val diskon: SwitchLabelConfig = SwitchLabelConfig(false, "Diskon / Voucher", "Diskon / Voucher"),
    val pajakPbjt: SwitchLabelConfig = SwitchLabelConfig(false, "PBJT Parkir 10%", "PBJT Parkir 10%"),
    val formatPajak: FormatPajakStruk = FormatPajakStruk.PERCENT_AND_AMOUNT,
    val tarifIncludePajak: SwitchLabelConfig = SwitchLabelConfig(true, "Sudah Termasuk Pajak", "Sudah Termasuk Pajak"),
    val dendaHanyaJikaLebihDariNol: SwitchLabelConfig = SwitchLabelConfig(true, "Denda Tiket Hilang", "Denda Tiket Hilang"),
    val alasanKoreksi: SwitchLabelConfig = SwitchLabelConfig(false, "Alasan Koreksi", "Alasan Koreksi"),
    val selisihBayar: SwitchLabelConfig = SwitchLabelConfig(false, "Selisih Bayar", "Selisih Bayar"),
    val statusTransaksi: SwitchLabelConfig = SwitchLabelConfig(true, "Status", "Status"),
    val totalBiaya: SwitchLabelConfig = SwitchLabelConfig(true, "TOTAL", "TOTAL"),
    val posisiBlokBayar: PosisiBlokBayar = PosisiBlokBayar.AFTER_TOTAL,
    val tunai: SwitchLabelConfig = SwitchLabelConfig(true, "TUNAI", "TUNAI"),
    val qris: SwitchLabelConfig = SwitchLabelConfig(true, "QRIS", "QRIS"),
    val uangElektronik: SwitchLabelConfig = SwitchLabelConfig(true, "UANG ELEKTRONIK", "UANG ELEKTRONIK"),
    val maskingNomorKartu: SwitchLabelConfig = SwitchLabelConfig(true, "Masking Kartu", "Masking Kartu"),
    val saldoAwal: SwitchLabelConfig = SwitchLabelConfig(true, "Saldo Awal", "Saldo Awal"),
    val saldoTerpakai: SwitchLabelConfig = SwitchLabelConfig(true, "Terpakai", "Terpakai"),
    val sisaSaldo: SwitchLabelConfig = SwitchLabelConfig(true, "Sisa Saldo", "Sisa Saldo"),
    val disclaimer: SwitchLabelConfig = SwitchLabelConfig(true, "Simpan struk sebagai bukti keluar", "Simpan struk sebagai bukti keluar"),
    val footer: SwitchLabelConfig = SwitchLabelConfig(true, "Terima kasih atas kunjungan Anda", "Terima kasih atas kunjungan Anda")
) {
    fun toJson(): JSONObject = JSONObject()
        .put("biayaParkir", biayaParkir.toJson())
        .put("tarifDasar", tarifDasar.toJson())
        .put("tarifProgresif", tarifProgresif.toJson())
        .put("gracePeriodMenit", gracePeriodMenit)
        .put("diskon", diskon.toJson())
        .put("pajakPbjt", pajakPbjt.toJson())
        .put("formatPajak", formatPajak.kode)
        .put("tarifIncludePajak", tarifIncludePajak.toJson())
        .put("dendaHanyaJikaLebihDariNol", dendaHanyaJikaLebihDariNol.toJson())
        .put("alasanKoreksi", alasanKoreksi.toJson())
        .put("selisihBayar", selisihBayar.toJson())
        .put("statusTransaksi", statusTransaksi.toJson())
        .put("totalBiaya", totalBiaya.toJson())
        .put("posisiBlokBayar", posisiBlokBayar.kode)
        .put("tunai", tunai.toJson())
        .put("qris", qris.toJson())
        .put("uangElektronik", uangElektronik.toJson())
        .put("maskingNomorKartu", maskingNomorKartu.toJson())
        .put("saldoAwal", saldoAwal.toJson())
        .put("saldoTerpakai", saldoTerpakai.toJson())
        .put("sisaSaldo", sisaSaldo.toJson())
        .put("disclaimer", disclaimer.toJson())
        .put("footer", footer.toJson())

    companion object {
        fun fromJson(obj: JSONObject?): TarifPembayaranConfig {
            val d = TarifPembayaranConfig()
            if (obj == null) return d
            return TarifPembayaranConfig(
                biayaParkir = SwitchLabelConfig.fromJson(obj.optJSONObject("biayaParkir"), d.biayaParkir.enabled, d.biayaParkir.defaultLabel),
                tarifDasar = SwitchLabelConfig.fromJson(obj.optJSONObject("tarifDasar"), d.tarifDasar.enabled, d.tarifDasar.defaultLabel),
                tarifProgresif = SwitchLabelConfig.fromJson(obj.optJSONObject("tarifProgresif"), d.tarifProgresif.enabled, d.tarifProgresif.defaultLabel),
                gracePeriodMenit = obj.optInt("gracePeriodMenit", d.gracePeriodMenit),
                diskon = SwitchLabelConfig.fromJson(obj.optJSONObject("diskon"), d.diskon.enabled, d.diskon.defaultLabel),
                pajakPbjt = SwitchLabelConfig.fromJson(obj.optJSONObject("pajakPbjt"), d.pajakPbjt.enabled, d.pajakPbjt.defaultLabel),
                formatPajak = FormatPajakStruk.fromKode(obj.optString("formatPajak")),
                tarifIncludePajak = SwitchLabelConfig.fromJson(obj.optJSONObject("tarifIncludePajak"), d.tarifIncludePajak.enabled, d.tarifIncludePajak.defaultLabel),
                dendaHanyaJikaLebihDariNol = SwitchLabelConfig.fromJson(obj.optJSONObject("dendaHanyaJikaLebihDariNol"), d.dendaHanyaJikaLebihDariNol.enabled, d.dendaHanyaJikaLebihDariNol.defaultLabel),
                alasanKoreksi = SwitchLabelConfig.fromJson(obj.optJSONObject("alasanKoreksi"), d.alasanKoreksi.enabled, d.alasanKoreksi.defaultLabel),
                selisihBayar = SwitchLabelConfig.fromJson(obj.optJSONObject("selisihBayar"), d.selisihBayar.enabled, d.selisihBayar.defaultLabel),
                statusTransaksi = SwitchLabelConfig.fromJson(obj.optJSONObject("statusTransaksi"), d.statusTransaksi.enabled, d.statusTransaksi.defaultLabel),
                totalBiaya = SwitchLabelConfig.fromJson(obj.optJSONObject("totalBiaya"), d.totalBiaya.enabled, d.totalBiaya.defaultLabel),
                posisiBlokBayar = PosisiBlokBayar.fromKode(obj.optString("posisiBlokBayar")),
                tunai = SwitchLabelConfig.fromJson(obj.optJSONObject("tunai"), d.tunai.enabled, d.tunai.defaultLabel),
                qris = SwitchLabelConfig.fromJson(obj.optJSONObject("qris"), d.qris.enabled, d.qris.defaultLabel),
                uangElektronik = SwitchLabelConfig.fromJson(obj.optJSONObject("uangElektronik"), d.uangElektronik.enabled, d.uangElektronik.defaultLabel),
                maskingNomorKartu = SwitchLabelConfig.fromJson(obj.optJSONObject("maskingNomorKartu"), d.maskingNomorKartu.enabled, d.maskingNomorKartu.defaultLabel),
                saldoAwal = SwitchLabelConfig.fromJson(obj.optJSONObject("saldoAwal"), d.saldoAwal.enabled, d.saldoAwal.defaultLabel),
                saldoTerpakai = SwitchLabelConfig.fromJson(obj.optJSONObject("saldoTerpakai"), d.saldoTerpakai.enabled, d.saldoTerpakai.defaultLabel),
                sisaSaldo = SwitchLabelConfig.fromJson(obj.optJSONObject("sisaSaldo"), d.sisaSaldo.enabled, d.sisaSaldo.defaultLabel),
                disclaimer = SwitchLabelConfig.fromJson(obj.optJSONObject("disclaimer"), d.disclaimer.enabled, d.disclaimer.defaultLabel),
                footer = SwitchLabelConfig.fromJson(obj.optJSONObject("footer"), d.footer.enabled, d.footer.defaultLabel)
            )
        }
    }
}

data class TemplateStrukDocument(
    val id: String,
    val namaProfil: String,
    val presetKode: String = TemplateStrukKeluar.STANDAR_POS.kode,
    val modeKonfigurasi: ModeKonfigurasiTemplate = ModeKonfigurasiTemplate.LENGKAP,
    val overrideAturan: OverrideAturanTemplate = OverrideAturanTemplate(),
    val identitas: IdentitasLegalitasConfig = IdentitasLegalitasConfig(),
    val media: MediaVisualConfig = MediaVisualConfig(),
    val formatHardware: FormatHardwareConfig = FormatHardwareConfig(),
    val urutanBlok: List<BlokStrukItem> = defaultUrutanBlok(),
    val modulSektor: ModulSektorConfig = ModulSektorConfig(),
    val tarifPembayaran: TarifPembayaranConfig = TarifPembayaranConfig(),
    val updatedAtEpochMs: Long = 0L
) {
    fun toJsonString(): String {
        val arr = JSONArray()
        urutanBlok.forEach { arr.put(it.toJson()) }
        return JSONObject()
            .put("id", id)
            .put("namaProfil", namaProfil)
            .put("presetKode", presetKode)
            .put("modeKonfigurasi", modeKonfigurasi.name)
            .put("overrideAturan", overrideAturan.toJson())
            .put("identitas", identitas.toJson())
            .put("media", media.toJson())
            .put("formatHardware", formatHardware.toJson())
            .put("urutanBlok", arr)
            .put("modulSektor", modulSektor.toJson())
            .put("tarifPembayaran", tarifPembayaran.toJson())
            .put("updatedAtEpochMs", updatedAtEpochMs)
            .toString()
    }

    companion object {
        fun defaultUrutanBlok(): List<BlokStrukItem> = BlokStrukType.entries.map { type ->
            BlokStrukItem(
                type = type,
                switchConfig = SwitchLabelConfig(
                    enabled = type != BlokStrukType.SEKTOR && type != BlokStrukType.LEGAL,
                    label = type.defaultLabel,
                    defaultLabel = type.defaultLabel
                )
            )
        }

        fun fromPreset(preset: TemplateStrukKeluar, id: String = preset.kode.lowercase()): TemplateStrukDocument {
            val base = TemplateStrukDocument(
                id = id,
                namaProfil = preset.labelTampilan,
                presetKode = preset.kode,
                identitas = IdentitasLegalitasConfig(
                    judulHeader = SwitchLabelConfig(true, preset.judulDefault, preset.judulDefault),
                    namaLokasi = SwitchLabelConfig(true, preset.labelLokasiDefault, preset.labelLokasiDefault)
                ),
                formatHardware = FormatHardwareConfig(
                    garisSetelahDurasi = SwitchLabelConfig(!preset.ringkas, "Garis Setelah Durasi", "Garis Setelah Durasi")
                ),
                modulSektor = ModulSektorConfig(
                    tiket = SwitchLabelConfig(true, preset.labelTiketDefault, preset.labelTiketDefault),
                    prefixTiket = preset.prefixTiketDefault,
                    modeTiket = preset.modeTiketDefault,
                    gateMasukDefault = preset.kodeGateDefault
                ),
                tarifPembayaran = TarifPembayaranConfig(
                    dendaHanyaJikaLebihDariNol = SwitchLabelConfig(preset.tampilkanDenda, "Denda Tiket Hilang", "Denda Tiket Hilang"),
                    footer = SwitchLabelConfig(true, preset.footerDefault, preset.footerDefault)
                )
            )
            return base
        }

        fun fromJsonString(raw: String?, fallbackPreset: TemplateStrukKeluar = TemplateStrukKeluar.STANDAR_POS): TemplateStrukDocument {
            if (raw.isNullOrBlank()) return fromPreset(fallbackPreset)
            return try {
                val obj = JSONObject(raw)
                val preset = TemplateStrukKeluar.fromKode(obj.optString("presetKode", fallbackPreset.kode))
                val arr = obj.optJSONArray("urutanBlok")
                val blocks = if (arr != null && arr.length() > 0) {
                    buildList {
                        for (i in 0 until arr.length()) {
                            val itemObj = arr.optJSONObject(i) ?: continue
                            add(BlokStrukItem.fromJson(itemObj))
                        }
                    }
                } else {
                    defaultUrutanBlok()
                }
                val modeCfg = if (obj.optString("modeKonfigurasi") == ModeKonfigurasiTemplate.SEDERHANA.name) {
                    ModeKonfigurasiTemplate.SEDERHANA
                } else {
                    ModeKonfigurasiTemplate.LENGKAP
                }
                TemplateStrukDocument(
                    id = obj.optString("id", preset.kode.lowercase()),
                    namaProfil = obj.optString("namaProfil", preset.labelTampilan),
                    presetKode = preset.kode,
                    modeKonfigurasi = modeCfg,
                    overrideAturan = OverrideAturanTemplate.fromJson(obj.optJSONObject("overrideAturan")),
                    identitas = IdentitasLegalitasConfig.fromJson(obj.optJSONObject("identitas")),
                    media = MediaVisualConfig.fromJson(obj.optJSONObject("media")),
                    formatHardware = FormatHardwareConfig.fromJson(obj.optJSONObject("formatHardware")),
                    urutanBlok = blocks,
                    modulSektor = ModulSektorConfig.fromJson(obj.optJSONObject("modulSektor")),
                    tarifPembayaran = TarifPembayaranConfig.fromJson(obj.optJSONObject("tarifPembayaran")),
                    updatedAtEpochMs = obj.optLong("updatedAtEpochMs", 0L)
                )
            } catch (_: Exception) {
                fromPreset(fallbackPreset)
            }
        }
    }
}
