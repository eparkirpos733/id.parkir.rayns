package id.eparkir.rayns.template

import org.json.JSONArray
import org.json.JSONObject

enum class PerataanTeksStruk(val kode: String, val label: String = kode) {
    LEFT("LEFT", "Kiri"),
    CENTER("CENTER", "Tengah"),
    RIGHT("RIGHT", "Kanan");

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

enum class BlokStrukType(
    val kode: String,
    val badge: String,
    val defaultLabel: String,
    val locked: Boolean = false
) {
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
            return SwitchLabelConfig(obj.optBoolean("enabled", fallbackEnabled), lbl, def)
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
            val sw = SwitchLabelConfig.fromJson(obj.optJSONObject("switch"), true, type.defaultLabel)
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
    val logoPath: String = "",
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
    fun effectiveLogoPath(): String = logoPath.ifBlank { logoCachePath }

    fun toJson(): JSONObject = JSONObject()
        .put("bilingualIdEn", bilingualIdEn.toJson())
        .put("logoUtama", logoUtama.toJson())
        .put("logoUrl", logoUrl)
        .put("logoPath", effectiveLogoPath())
        .put("logoCachePath", effectiveLogoPath())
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
            val p = obj.optString("logoPath", obj.optString("logoCachePath", d.logoCachePath))
            return MediaVisualConfig(
                bilingualIdEn = SwitchLabelConfig.fromJson(obj.optJSONObject("bilingualIdEn"), d.bilingualIdEn.enabled, d.bilingualIdEn.defaultLabel),
                logoUtama = SwitchLabelConfig.fromJson(obj.optJSONObject("logoUtama"), d.logoUtama.enabled, d.logoUtama.defaultLabel),
                logoUrl = obj.optString("logoUrl", d.logoUrl),
                logoPath = p,
                logoCachePath = p,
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
    val ukuranFontHeader: Int = 16,
    val tebalHeader: SwitchLabelConfig = SwitchLabelConfig(true, "Tebal Header", "Tebal Header"),
    val fontLokasiSp: Int = 12,
    val boldLokasi: Boolean = true,
    val ukuranFontBody: Int = 12,
    val tebalBody: SwitchLabelConfig = SwitchLabelConfig(false, "Tebal Body", "Tebal Body"),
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
    val boldHeader: Boolean get() = tebalHeader.enabled
    val boldBody: Boolean get() = tebalBody.enabled

    fun toJson(): JSONObject = JSONObject()
        .put("lebarKertasMm", lebarKertasMm)
        .put("autoWrap", autoWrap.toJson())
        .put("ukuranFontHeader", ukuranFontHeader)
        .put("tebalHeader", tebalHeader.toJson())
        .put("fontLokasiSp", fontLokasiSp)
        .put("boldLokasi", boldLokasi)
        .put("ukuranFontBody", ukuranFontBody)
        .put("tebalBody", tebalBody.toJson())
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
            val headerSize = if (obj.has("ukuranFontHeader")) obj.optInt("ukuranFontHeader", d.ukuranFontHeader) else obj.optInt("fontHeaderSp", d.ukuranFontHeader)
            val bodySize = if (obj.has("ukuranFontBody")) obj.optInt("ukuranFontBody", d.ukuranFontBody) else obj.optInt("fontBodySp", d.ukuranFontBody)
            val tebalH = if (obj.has("tebalHeader")) SwitchLabelConfig.fromJson(obj.optJSONObject("tebalHeader"), d.tebalHeader.enabled, d.tebalHeader.defaultLabel)
            else SwitchLabelConfig(obj.optBoolean("boldHeader", d.tebalHeader.enabled), d.tebalHeader.label, d.tebalHeader.defaultLabel)
            val tebalB = if (obj.has("tebalBody")) SwitchLabelConfig.fromJson(obj.optJSONObject("tebalBody"), d.tebalBody.enabled, d.tebalBody.defaultLabel)
            else SwitchLabelConfig(obj.optBoolean("boldBody", d.tebalBody.enabled), d.tebalBody.label, d.tebalBody.defaultLabel)

            return FormatHardwareConfig(
                lebarKertasMm = if (obj.optInt("lebarKertasMm", d.lebarKertasMm) == 80) 80 else 58,
                autoWrap = SwitchLabelConfig.fromJson(obj.optJSONObject("autoWrap"), d.autoWrap.enabled, d.autoWrap.defaultLabel),
                ukuranFontHeader = headerSize,
                tebalHeader = tebalH,
                fontLokasiSp = obj.optInt("fontLokasiSp", d.fontLokasiSp),
                boldLokasi = obj.optBoolean("boldLokasi", d.boldLokasi),
                ukuranFontBody = bodySize,
                tebalBody = tebalB,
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
