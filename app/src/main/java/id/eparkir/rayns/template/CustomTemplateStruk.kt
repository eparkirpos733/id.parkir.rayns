package id.eparkir.rayns.template

enum class PerataanTeksStruk(val kode: String, val label: String) {
    LEFT("LEFT", "Rata Kiri"),
    CENTER("CENTER", "Tengah"),
    RIGHT("RIGHT", "Rata Kanan");

    companion object {
        fun fromKode(kode: String?, fallback: PerataanTeksStruk = CENTER): PerataanTeksStruk {
            val clean = kode?.trim().orEmpty()
            if (clean.isBlank()) return fallback
            return entries.firstOrNull { it.kode.equals(clean, ignoreCase = true) } ?: fallback
        }
    }
}

data class CustomTemplateStruk(
    val template: TemplateStrukKeluar,
    val judul: String = "",
    val labelLokasi: String = "",
    val subJudulDokumen: String = "",
    val alamatGedung: String = "",
    val kodeGate: String = "",
    val labelTiket: String = "ID Tiket",
    val prefixTiket: String = "",
    val modeGenerateTiket: String = "ALFANUMERIK",
    val catatanTambahan: String = "",
    val fotoGedungBase64: String = "",
    val fotoGedungUrl: String = "",
    val fotoGedungFileId: String = "",
    val tampilkanLogo: Boolean = true,
    val ukuranFontHeader: Int = 16,
    val ukuranFontBody: Int = 12,
    val tebalHeader: Boolean = true,
    val tebalBody: Boolean = false,
    val tampilkanGaris: Boolean = defaultTampilkanGaris(template),
    val footer: String = "",
    val rataJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val rataLabelLokasi: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val rataSubJudul: PerataanTeksStruk = PerataanTeksStruk.LEFT,
    val rataAlamat: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val extra: ExtraTemplateConfig = ExtraTemplateConfig()
) {
    companion object {
        fun defaultTampilkanGaris(template: TemplateStrukKeluar): Boolean {
            return when (template) {
                TemplateStrukKeluar.MALL_MODE_1,
                TemplateStrukKeluar.MALL_MODE_2,
                TemplateStrukKeluar.MALL_MODE_3,
                TemplateStrukKeluar.MALL_MODE_4,
                TemplateStrukKeluar.RUKO_MODE_1,
                TemplateStrukKeluar.RUKO_MODE_2,
                TemplateStrukKeluar.RUKO_MODE_3,
                TemplateStrukKeluar.RUKO_MODE_4,
                TemplateStrukKeluar.RUKO_MODE_5,
                TemplateStrukKeluar.GEDUNG_MODE_1,
                TemplateStrukKeluar.GEDUNG_MODE_2,
                TemplateStrukKeluar.GEDUNG_MODE_3,
                TemplateStrukKeluar.GEDUNG_MODE_4 -> false
                else -> true
            }
        }

        fun dariDefault(template: TemplateStrukKeluar): CustomTemplateStruk {
            return CustomTemplateStruk(
                template = template,
                judul = template.judulDefault,
                labelLokasi = template.labelLokasiDefault,
                subJudulDokumen = "",
                alamatGedung = "",
                kodeGate = template.kodeGateDefault,
                labelTiket = template.labelTiketDefault,
                prefixTiket = template.prefixTiketDefault,
                modeGenerateTiket = template.modeTiketDefault,
                tampilkanLogo = true,
                ukuranFontHeader = 16,
                ukuranFontBody = 12,
                tebalHeader = true,
                tebalBody = false,
                tampilkanGaris = defaultTampilkanGaris(template),
                footer = template.footerDefault,
                rataJudul = PerataanTeksStruk.CENTER,
                rataLabelLokasi = PerataanTeksStruk.CENTER,
                rataSubJudul = PerataanTeksStruk.LEFT,
                rataAlamat = PerataanTeksStruk.CENTER,
                extra = ExtraTemplateConfig(
                    tampilkanDenda = template.tampilkanDenda,
                    modeRingkas = template.ringkas
                )
            )
        }
    }
}
