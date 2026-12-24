package id.eparkir.rayns.template

data class ItemTemplateStruk(
    val id: String,
    val namaTemplate: String,
    val jenisTemplate: TemplateStrukKeluar,
    val judul: String,
    val labelLokasi: String,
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
    val tampilkanGaris: Boolean = CustomTemplateStruk.defaultTampilkanGaris(jenisTemplate),
    val footer: String,
    val isDefaultItem: Boolean = false,
    val rataJudul: PerataanTeksStruk = PerataanTeksStruk.LEFT,
    val rataLabelLokasi: PerataanTeksStruk = PerataanTeksStruk.LEFT,
    val rataSubJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val rataAlamat: PerataanTeksStruk = PerataanTeksStruk.LEFT,
    val extra: ExtraTemplateConfig = ExtraTemplateConfig()
)
)
