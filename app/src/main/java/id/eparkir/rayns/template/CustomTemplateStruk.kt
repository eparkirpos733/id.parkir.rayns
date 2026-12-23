package id.eparkir.rayns.template

enum class PerataanTeksStruk(val kode: String, val label: String) {
    LEFT("LEFT", "Rata Kiri"),
    CENTER("CENTER", "Tengah"),
    RIGHT("RIGHT", "Rata Kanan");

    companion object {
        fun fromKode(kode: String?): PerataanTeksStruk {
            return entries.firstOrNull { it.kode.equals(kode, ignoreCase = true) } ?: LEFT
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
    val footer: String = "",
    val rataJudul: PerataanTeksStruk = PerataanTeksStruk.LEFT,
    val rataLabelLokasi: PerataanTeksStruk = PerataanTeksStruk.LEFT,
    val rataSubJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val rataAlamat: PerataanTeksStruk = PerataanTeksStruk.LEFT
) {
    companion object {
        fun dariDefault(template: TemplateStrukKeluar): CustomTemplateStruk {
            return CustomTemplateStruk(
                template = template,
                judul = template.judulDefault,
                labelLokasi = template.labelLokasiDefault,
                subJudulDokumen = "",
                kodeGate = template.kodeGateDefault,
                labelTiket = template.labelTiketDefault,
                prefixTiket = template.prefixTiketDefault,
                modeGenerateTiket = template.modeTiketDefault,
                footer = template.footerDefault
            )
        }
    }
}
