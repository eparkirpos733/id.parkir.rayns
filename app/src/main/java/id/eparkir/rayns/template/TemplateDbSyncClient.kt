package id.eparkir.rayns.template

import org.json.JSONObject

object TemplateDbSyncClient {

    data class RemoteTemplateItem(
        val id: String,
        val namaTemplate: String,
        val jenisKode: String,
        val judul: String,
        val labelLokasi: String,
        val subJudulDokumen: String,
        val alamatGedung: String,
        val kodeGate: String,
        val labelTiket: String,
        val prefixTiket: String,
        val modeGenerateTiket: String,
        val catatanTambahan: String,
        val fotoGedungBase64: String,
        val fotoGedungUrl: String,
        val fotoGedungFileId: String,
        val tampilkanLogo: Boolean,
        val ukuranFontHeader: Int,
        val ukuranFontBody: Int,
        val tebalHeader: Boolean,
        val tebalBody: Boolean,
        val tampilkanGaris: Boolean,
        val footer: String,
        val isDefaultItem: Boolean,
        val rataJudul: PerataanTeksStruk,
        val rataLabelLokasi: PerataanTeksStruk,
        val rataSubJudul: PerataanTeksStruk,
        val rataAlamat: PerataanTeksStruk,
        val extra: ExtraTemplateConfig,
        val updatedAt: Long
    )

    data class RemoteTemplateState(
        val activeTemplateId: String,
        val activeTemplateKode: String,
        val activeCustom: CustomTemplateStruk?,
        val items: List<RemoteTemplateItem>
    )

    fun buildActivePayload(
        lokasiKey: String,
        namaLokasi: String,
        custom: CustomTemplateStruk,
        updatedAt: Long = System.currentTimeMillis(),
        hapusFotoGedung: Boolean = false,
        activeTemplateId: String = ""
    ): JSONObject = JSONObject().apply {
        put("lokasi_key", lokasiKey)
        put("nama_lokasi", namaLokasi)
        put("active_template_id", activeTemplateId.trim())
        put("active_template_kode", custom.template.kode)
        put("template_kode", custom.template.kode)
        put("judul", custom.judul)
        put("label_lokasi", custom.labelLokasi)
        put("sub_judul_dokumen", custom.subJudulDokumen)
        put("alamat_gedung", custom.alamatGedung)
        put("kode_gate", custom.kodeGate)
        put("label_tiket", custom.labelTiket)
        put("prefix_tiket", custom.prefixTiket)
        put("mode_generate_tiket", custom.modeGenerateTiket)
        put("catatan_tambahan", custom.catatanTambahan)
        put("foto_gedung_base64", custom.fotoGedungBase64)
        put("foto_gedung_url", custom.fotoGedungUrl)
        put("foto_gedung_file_id", custom.fotoGedungFileId)
        put("hapus_foto_gedung", if (hapusFotoGedung) 1 else 0)
        put("tampilkan_logo", if (custom.tampilkanLogo) 1 else 0)
        put("ukuran_font_header", custom.ukuranFontHeader)
        put("ukuran_font_body", custom.ukuranFontBody)
        put("tebal_header", if (custom.tebalHeader) 1 else 0)
        put("tebal_body", if (custom.tebalBody) 1 else 0)
        put("tampilkan_garis", if (custom.tampilkanGaris) 1 else 0)
        put("footer", custom.footer)
        put("rata_judul", custom.rataJudul.kode)
        put("rata_label_lokasi", custom.rataLabelLokasi.kode)
        put("rata_sub_judul", custom.rataSubJudul.kode)
        put("rata_alamat", custom.rataAlamat.kode)
        put("extra_json", custom.extra.toJson())
        put("updated_at", updatedAt)
    }

    fun buildItemPayload(
        lokasiKey: String,
        namaLokasi: String,
        item: ItemTemplateStruk,
        updatedAt: Long = System.currentTimeMillis(),
        hapusFotoGedung: Boolean = false
    ): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("lokasi_key", lokasiKey)
        put("nama_lokasi", namaLokasi)
        put("nama_template", item.namaTemplate)
        put("jenis_kode", item.jenisTemplate.kode)
        put("judul", item.judul)
        put("label_lokasi", item.labelLokasi)
        put("sub_judul_dokumen", item.subJudulDokumen)
        put("alamat_gedung", item.alamatGedung)
        put("kode_gate", item.kodeGate)
        put("label_tiket", item.labelTiket)
        put("prefix_tiket", item.prefixTiket)
        put("mode_generate_tiket", item.modeGenerateTiket)
        put("catatan_tambahan", item.catatanTambahan)
        put("foto_gedung_base64", item.fotoGedungBase64)
        put("foto_gedung_url", item.fotoGedungUrl)
        put("foto_gedung_file_id", item.fotoGedungFileId)
        put("hapus_foto_gedung", if (hapusFotoGedung) 1 else 0)
        put("tampilkan_logo", if (item.tampilkanLogo) 1 else 0)
        put("ukuran_font_header", item.ukuranFontHeader)
        put("ukuran_font_body", item.ukuranFontBody)
        put("tebal_header", if (item.tebalHeader) 1 else 0)
        put("tebal_body", if (item.tebalBody) 1 else 0)
        put("tampilkan_garis", if (item.tampilkanGaris) 1 else 0)
        put("footer", item.footer)
        put("rata_judul", item.rataJudul.kode)
        put("rata_label_lokasi", item.rataLabelLokasi.kode)
        put("rata_sub_judul", item.rataSubJudul.kode)
        put("rata_alamat", item.rataAlamat.kode)
        put("extra_json", item.extra.toJson())
        put("is_default_item", if (item.isDefaultItem) 1 else 0)
        put("updated_at", updatedAt)
    }

    fun parseTemplatesResponse(jsonRaw: String): RemoteTemplateState? {
        if (jsonRaw.isBlank()) return null
        return try {
            val root = JSONObject(jsonRaw)
            if (!root.optBoolean("ok", false)) return null

            val activeObj = root.optJSONObject("active")
            val activeId = activeObj?.optString("active_template_id", "").orEmpty().trim()
            val activeKode = activeObj?.optString("active_template_kode", "")
                ?.ifBlank { activeObj.optString("template_kode", TemplateStrukKeluar.STANDAR_POS.kode) }
                ?: TemplateStrukKeluar.STANDAR_POS.kode
            val activeEnum = TemplateStrukKeluar.fromKode(activeKode)

            val activeCustom = activeObj?.let { o ->
                CustomTemplateStruk(
                    template = activeEnum,
                    judul = o.optString("judul", activeEnum.judulDefault),
                    labelLokasi = o.optString("label_lokasi", activeEnum.labelLokasiDefault),
                    subJudulDokumen = o.optString("sub_judul_dokumen", ""),
                    alamatGedung = o.optString("alamat_gedung", ""),
                    kodeGate = o.optString("kode_gate", activeEnum.kodeGateDefault),
                    labelTiket = o.optString("label_tiket", activeEnum.labelTiketDefault),
                    prefixTiket = o.optString("prefix_tiket", activeEnum.prefixTiketDefault),
                    modeGenerateTiket = o.optString("mode_generate_tiket", activeEnum.modeTiketDefault),
                    catatanTambahan = o.optString("catatan_tambahan", ""),
                    fotoGedungBase64 = o.optString("foto_gedung_base64", ""),
                    fotoGedungUrl = o.optString("foto_gedung_url", ""),
                    fotoGedungFileId = o.optString("foto_gedung_file_id", ""),
                    tampilkanLogo = o.optInt("tampilkan_logo", 1) != 0,
                    ukuranFontHeader = o.optInt("ukuran_font_header", 16),
                    ukuranFontBody = o.optInt("ukuran_font_body", 12),
                    tebalHeader = o.optInt("tebal_header", 1) != 0,
                    tebalBody = o.optInt("tebal_body", 0) != 0,
                    tampilkanGaris = o.optInt("tampilkan_garis", 1) != 0,
                    footer = o.optString("footer", activeEnum.footerDefault),
                    rataJudul = PerataanTeksStruk.fromKode(o.optString("rata_judul", "LEFT")),
                    rataLabelLokasi = PerataanTeksStruk.fromKode(o.optString("rata_label_lokasi", "LEFT")),
                    rataSubJudul = PerataanTeksStruk.fromKode(o.optString("rata_sub_judul", "CENTER")),
                    rataAlamat = PerataanTeksStruk.fromKode(o.optString("rata_alamat", "LEFT")),
                    extra = ExtraTemplateConfig.fromJson(o.optString("extra_json", "{}"))
                )
            }

            val itemsArr = root.optJSONArray("items")
            val parsedItems = mutableListOf<RemoteTemplateItem>()
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val o = itemsArr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "").trim()
                    if (id.isEmpty()) continue
                    val jenisKode = o.optString("jenis_kode", TemplateStrukKeluar.STANDAR_POS.kode)
                    val jenisEnum = TemplateStrukKeluar.fromKode(jenisKode)
                    parsedItems.add(
                        RemoteTemplateItem(
                            id = id,
                            namaTemplate = o.optString("nama_template", jenisEnum.labelTampilan),
                            jenisKode = jenisKode,
                            judul = o.optString("judul", jenisEnum.judulDefault),
                            labelLokasi = o.optString("label_lokasi", jenisEnum.labelLokasiDefault),
                            subJudulDokumen = o.optString("sub_judul_dokumen", ""),
                            alamatGedung = o.optString("alamat_gedung", ""),
                            kodeGate = o.optString("kode_gate", jenisEnum.kodeGateDefault),
                            labelTiket = o.optString("label_tiket", jenisEnum.labelTiketDefault),
                            prefixTiket = o.optString("prefix_tiket", jenisEnum.prefixTiketDefault),
                            modeGenerateTiket = o.optString("mode_generate_tiket", jenisEnum.modeTiketDefault),
                            catatanTambahan = o.optString("catatan_tambahan", ""),
                            fotoGedungBase64 = o.optString("foto_gedung_base64", ""),
                            fotoGedungUrl = o.optString("foto_gedung_url", ""),
                            fotoGedungFileId = o.optString("foto_gedung_file_id", ""),
                            tampilkanLogo = o.optInt("tampilkan_logo", 1) != 0,
                            ukuranFontHeader = o.optInt("ukuran_font_header", 16),
                            ukuranFontBody = o.optInt("ukuran_font_body", 12),
                            tebalHeader = o.optInt("tebal_header", 1) != 0,
                            tebalBody = o.optInt("tebal_body", 0) != 0,
                            tampilkanGaris = o.optInt("tampilkan_garis", 1) != 0,
                            footer = o.optString("footer", jenisEnum.footerDefault),
                            isDefaultItem = o.optInt("is_default_item", 0) != 0,
                            rataJudul = PerataanTeksStruk.fromKode(o.optString("rata_judul", "LEFT")),
                            rataLabelLokasi = PerataanTeksStruk.fromKode(o.optString("rata_label_lokasi", "LEFT")),
                            rataSubJudul = PerataanTeksStruk.fromKode(o.optString("rata_sub_judul", "CENTER")),
                            rataAlamat = PerataanTeksStruk.fromKode(o.optString("rata_alamat", "LEFT")),
                            extra = ExtraTemplateConfig.fromJson(o.optString("extra_json", "{}")),
                            updatedAt = o.optLong("updated_at", 0L)
                        )
                    )
                }
            }

            RemoteTemplateState(
                activeTemplateId = activeId,
                activeTemplateKode = activeKode,
                activeCustom = activeCustom,
                items = parsedItems
            )
        } catch (_: Exception) {
            null
        }
    }
}
