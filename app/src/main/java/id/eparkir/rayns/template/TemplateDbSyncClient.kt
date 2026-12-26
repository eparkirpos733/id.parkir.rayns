package id.eparkir.rayns.template

import android.content.Context
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object TemplateDbSyncClient {

    private const val PATH_TEMPLATES = "/api/templates"
    private const val PATH_TEMPLATE_ITEM = "/api/templates/item"
    private const val PATH_TEMPLATE_ACTIVE = "/api/templates/active"
    private const val MAX_BASE64_CHARS = 200_000
    private const val FONT_MIN = 8
    private const val FONT_MAX = 36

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
    ) {
        fun toCustomTemplateStruk(): CustomTemplateStruk {
            val jenisEnum = TemplateStrukKeluar.fromKode(jenisKode)
            val cleanUrl = fotoGedungUrl.trim()
            val cleanBase64 = if (cleanUrl.isNotBlank()) "" else fotoGedungBase64
            return CustomTemplateStruk(
                template = jenisEnum,
                judul = judul,
                labelLokasi = labelLokasi,
                subJudulDokumen = subJudulDokumen,
                alamatGedung = alamatGedung,
                kodeGate = kodeGate,
                labelTiket = labelTiket,
                prefixTiket = prefixTiket,
                modeGenerateTiket = modeGenerateTiket,
                catatanTambahan = catatanTambahan,
                fotoGedungBase64 = cleanBase64,
                fotoGedungUrl = cleanUrl,
                fotoGedungFileId = fotoGedungFileId,
                tampilkanLogo = tampilkanLogo,
                ukuranFontHeader = ukuranFontHeader,
                ukuranFontBody = ukuranFontBody,
                tebalHeader = tebalHeader,
                tebalBody = tebalBody,
                tampilkanGaris = tampilkanGaris,
                footer = footer,
                rataJudul = rataJudul,
                rataLabelLokasi = rataLabelLokasi,
                rataSubJudul = rataSubJudul,
                rataAlamat = rataAlamat,
                extra = extra
            )
        }
    }

    data class RemoteTemplateState(
        val activeTemplateId: String,
        val activeTemplateKode: String,
        val activeCustom: CustomTemplateStruk?,
        val items: List<RemoteTemplateItem>
    )

    fun currentUserKey(context: Context): String =
        TemplateStrukStore(context).getCurrentUserKey()

    private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)?.toString()?.trim().orEmpty()
        if (value.isEmpty() || value.equals("null", ignoreCase = true)) return fallback
        return value
    }

    private fun normalisasiFont(nilai: Int, fallback: Int): Int =
        if (nilai in FONT_MIN..FONT_MAX) nilai else fallback.coerceIn(FONT_MIN, FONT_MAX)

    private fun normalisasiModeTiket(raw: String, fallback: String): String =
        when (raw.trim().uppercase()) {
            "ANGKA", "NUMERIC", "NUMBER", "NUMERIK" -> "ANGKA"
            "ALFANUMERIK", "ALPHANUMERIC", "MIXED" -> "ALFANUMERIK"
            else -> fallback
        }

    private fun normalisasiExtraJson(raw: String?): String {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) return "{}"
        return try {
            JSONObject(trimmed).toString()
        } catch (_: Exception) {
            "{}"
        }
    }

    private fun encodeQuery(value: String): String =
        URLEncoder.encode(value, "UTF-8")

    private fun resolveUserKey(userKey: String?): String =
        userKey?.trim().orEmpty()

    private fun isResponseOk(code: Int, raw: String): Boolean {
        if (code !in 200..299) return false
        if (raw.isBlank()) return code == 204
        return runCatching {
            val obj = JSONObject(raw)
            when {
                obj.has("ok") -> obj.optBoolean("ok", false)
                obj.has("success") -> obj.optBoolean("success", false)
                else -> true
            }
        }.getOrDefault(false)
    }

    fun fetchTemplatesJson(lokasiKey: String, userKey: String? = null): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            val effectiveUser = resolveUserKey(userKey)
            val urlStr = buildString {
                append(WorkerApiConfig.endpoint(PATH_TEMPLATES))
                append("?lokasi_key=").append(encodeQuery(lokasiKey))
                if (effectiveUser.isNotEmpty()) {
                    append("&user_key=").append(encodeQuery(effectiveUser))
                }
            }
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
                WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android_template_get")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299 || raw.isBlank()) null else JSONObject(raw)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    fun postItemPayload(lokasiKey: String, payload: JSONObject, userKey: String? = null): Boolean {
        val effectiveUser = resolveUserKey(userKey)
        if (effectiveUser.isNotEmpty()) payload.put("user_key", effectiveUser)
        val urlStr = buildString {
            append(WorkerApiConfig.endpoint(PATH_TEMPLATE_ITEM))
            append("?lokasi_key=").append(encodeQuery(lokasiKey))
            if (effectiveUser.isNotEmpty()) {
                append("&user_key=").append(encodeQuery(effectiveUser))
            }
        }
        return postJson(urlStr, payload, source = "android_template_item")
    }

    fun postActivePayload(lokasiKey: String, payload: JSONObject, userKey: String? = null): Boolean {
        val effectiveUser = resolveUserKey(userKey)
        if (effectiveUser.isNotEmpty()) payload.put("user_key", effectiveUser)
        val urlStr = buildString {
            append(WorkerApiConfig.endpoint(PATH_TEMPLATE_ACTIVE))
            append("?lokasi_key=").append(encodeQuery(lokasiKey))
            if (effectiveUser.isNotEmpty()) {
                append("&user_key=").append(encodeQuery(effectiveUser))
            }
        }
        return postJson(urlStr, payload, source = "android_template_active")
    }

    fun deleteActive(lokasiKey: String, userKey: String? = null): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val effectiveUser = resolveUserKey(userKey)
            val urlStr = buildString {
                append(WorkerApiConfig.endpoint(PATH_TEMPLATE_ACTIVE))
                append("?lokasi_key=").append(encodeQuery(lokasiKey))
                if (effectiveUser.isNotEmpty()) {
                    append("&user_key=").append(encodeQuery(effectiveUser))
                }
            }
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 10_000
                readTimeout = 15_000
                WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android_template_active_delete")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            isResponseOk(code, raw)
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun deleteItem(lokasiKey: String, itemId: String, userKey: String? = null): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val effectiveUser = resolveUserKey(userKey)
            val urlStr = buildString {
                append(WorkerApiConfig.endpoint(PATH_TEMPLATE_ITEM))
                append("?lokasi_key=").append(encodeQuery(lokasiKey))
                append("&id=").append(encodeQuery(itemId))
                if (effectiveUser.isNotEmpty()) {
                    append("&user_key=").append(encodeQuery(effectiveUser))
                }
            }
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 10_000
                readTimeout = 15_000
                WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android_template_delete")
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            isResponseOk(code, raw)
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    private fun postJson(urlStr: String, payload: JSONObject, source: String): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val body = payload.toString()
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 15_000
                WorkerApiAuth.applyHeaders(this, includeJsonContentType = true, source = source)
            }
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body)
                writer.flush()
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            isResponseOk(code, raw)
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun buildActivePayload(
        lokasiKey: String,
        namaLokasi: String,
        custom: CustomTemplateStruk,
        updatedAt: Long = System.currentTimeMillis(),
        hapusFotoGedung: Boolean = false,
        activeTemplateId: String = ""
    ): JSONObject = JSONObject().apply {
        val extraJson = normalisasiExtraJson(custom.extra.toJson())
        val fotoUrl = if (hapusFotoGedung) "" else custom.fotoGedungUrl.trim()
        val fotoBase64 = if (hapusFotoGedung || fotoUrl.isNotEmpty()) {
            ""
        } else {
            custom.fotoGedungBase64.takeIf { it.length <= MAX_BASE64_CHARS }.orEmpty()
        }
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
        put("foto_gedung_base64", fotoBase64)
        put("foto_gedung_url", fotoUrl)
        put("foto_gedung_file_id", if (hapusFotoGedung) "" else custom.fotoGedungFileId.trim())
        put("hapus_foto_gedung", if (hapusFotoGedung) 1 else 0)
        put("tampilkan_logo", if (custom.tampilkanLogo) 1 else 0)
        put("ukuran_font_header", normalisasiFont(custom.ukuranFontHeader, 16))
        put("ukuran_font_body", normalisasiFont(custom.ukuranFontBody, 12))
        put("tebal_header", if (custom.tebalHeader) 1 else 0)
        put("tebal_body", if (custom.tebalBody) 1 else 0)
        put("tampilkan_garis", if (custom.tampilkanGaris) 1 else 0)
        put("footer", custom.footer)
        put("rata_judul", custom.rataJudul.kode)
        put("rata_label_lokasi", custom.rataLabelLokasi.kode)
        put("rata_sub_judul", custom.rataSubJudul.kode)
        put("rata_alamat", custom.rataAlamat.kode)
        put("extra_json", extraJson)
        put("updated_at", updatedAt)
    }

    fun buildItemPayload(
        lokasiKey: String,
        namaLokasi: String,
        item: ItemTemplateStruk,
        updatedAt: Long = System.currentTimeMillis(),
        hapusFotoGedung: Boolean = false
    ): JSONObject = JSONObject().apply {
        val extraJson = normalisasiExtraJson(item.extra.toJson())
        val fotoUrl = if (hapusFotoGedung) "" else item.fotoGedungUrl.trim()
        val fotoBase64 = if (hapusFotoGedung || fotoUrl.isNotEmpty()) {
            ""
        } else {
            item.fotoGedungBase64.takeIf { it.length <= MAX_BASE64_CHARS }.orEmpty()
        }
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
        put("foto_gedung_base64", fotoBase64)
        put("foto_gedung_url", fotoUrl)
        put("foto_gedung_file_id", if (hapusFotoGedung) "" else item.fotoGedungFileId.trim())
        put("hapus_foto_gedung", if (hapusFotoGedung) 1 else 0)
        put("tampilkan_logo", if (item.tampilkanLogo) 1 else 0)
        put("ukuran_font_header", normalisasiFont(item.ukuranFontHeader, 16))
        put("ukuran_font_body", normalisasiFont(item.ukuranFontBody, 12))
        put("tebal_header", if (item.tebalHeader) 1 else 0)
        put("tebal_body", if (item.tebalBody) 1 else 0)
        put("tampilkan_garis", if (item.tampilkanGaris) 1 else 0)
        put("footer", item.footer)
        put("rata_judul", item.rataJudul.kode)
        put("rata_label_lokasi", item.rataLabelLokasi.kode)
        put("rata_sub_judul", item.rataSubJudul.kode)
        put("rata_alamat", item.rataAlamat.kode)
        put("extra_json", extraJson)
        put("is_default_item", if (item.isDefaultItem) 1 else 0)
        put("updated_at", updatedAt)
    }

    fun parseTemplatesResponse(jsonRaw: String): RemoteTemplateState? {
        if (jsonRaw.isBlank()) return null
        return try {
            parseTemplatesResponse(JSONObject(jsonRaw))
        } catch (_: Exception) {
            null
        }
    }

    fun parseTemplatesResponse(root: JSONObject): RemoteTemplateState? {
        return try {
            val isOk = if (root.has("ok")) root.optBoolean("ok", false) else root.optBoolean("success", false)
            if (!isOk) return null

            val activeObj = root.optJSONObject("active")
            val activeId = activeObj?.optCleanString("active_template_id").orEmpty()
            val activeKode = activeObj?.optCleanString("active_template_kode")
                ?.ifBlank { activeObj.optCleanString("template_kode", TemplateStrukKeluar.STANDAR_POS.kode) }
                ?: TemplateStrukKeluar.STANDAR_POS.kode
            val activeEnum = TemplateStrukKeluar.fromKode(activeKode)

            val activeCustom = activeObj?.let { o ->
                val extraJson = normalisasiExtraJson(o.optCleanString("extra_json", "{}"))
                val modeTiket = normalisasiModeTiket(
                    o.optCleanString("mode_generate_tiket", activeEnum.modeTiketDefault),
                    activeEnum.modeTiketDefault
                )
                val fotoUrl = o.optCleanString("foto_gedung_url")
                val fotoBase64 = if (fotoUrl.isNotEmpty()) "" else o.optCleanString("foto_gedung_base64")
                CustomTemplateStruk(
                    template = activeEnum,
                    judul = o.optCleanString("judul", activeEnum.judulDefault),
                    labelLokasi = o.optCleanString("label_lokasi", activeEnum.labelLokasiDefault),
                    subJudulDokumen = o.optCleanString("sub_judul_dokumen"),
                    alamatGedung = o.optCleanString("alamat_gedung"),
                    kodeGate = o.optCleanString("kode_gate", activeEnum.kodeGateDefault),
                    labelTiket = o.optCleanString("label_tiket", activeEnum.labelTiketDefault),
                    prefixTiket = o.optCleanString("prefix_tiket", activeEnum.prefixTiketDefault),
                    modeGenerateTiket = modeTiket,
                    catatanTambahan = o.optCleanString("catatan_tambahan"),
                    fotoGedungBase64 = fotoBase64,
                    fotoGedungUrl = fotoUrl,
                    fotoGedungFileId = o.optCleanString("foto_gedung_file_id"),
                    tampilkanLogo = o.optInt("tampilkan_logo", 1) != 0,
                    ukuranFontHeader = normalisasiFont(o.optInt("ukuran_font_header", 16), 16),
                    ukuranFontBody = normalisasiFont(o.optInt("ukuran_font_body", 12), 12),
                    tebalHeader = o.optInt("tebal_header", 1) != 0,
                    tebalBody = o.optInt("tebal_body", 0) != 0,
                    tampilkanGaris = o.optInt("tampilkan_garis", 1) != 0,
                    footer = o.optCleanString("footer", activeEnum.footerDefault),
                    rataJudul = PerataanTeksStruk.fromKode(o.optCleanString("rata_judul", PerataanTeksStruk.CENTER.kode)),
                    rataLabelLokasi = PerataanTeksStruk.fromKode(o.optCleanString("rata_label_lokasi", PerataanTeksStruk.CENTER.kode)),
                    rataSubJudul = PerataanTeksStruk.fromKode(o.optCleanString("rata_sub_judul", PerataanTeksStruk.LEFT.kode)),
                    rataAlamat = PerataanTeksStruk.fromKode(o.optCleanString("rata_alamat", PerataanTeksStruk.CENTER.kode)),
                    extra = ExtraTemplateConfig.fromJson(extraJson)
                )
            }

            val itemsArr = root.optJSONArray("items")
            val parsedItems = mutableListOf<RemoteTemplateItem>()
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val o = itemsArr.optJSONObject(i) ?: continue
                    val id = o.optCleanString("id")
                    if (id.isEmpty()) continue
                    val jenisKode = o.optCleanString("jenis_kode", TemplateStrukKeluar.STANDAR_POS.kode)
                    val jenisEnum = TemplateStrukKeluar.fromKode(jenisKode)
                    val extraJson = normalisasiExtraJson(o.optCleanString("extra_json", "{}"))
                    val modeTiket = normalisasiModeTiket(
                        o.optCleanString("mode_generate_tiket", jenisEnum.modeTiketDefault),
                        jenisEnum.modeTiketDefault
                    )
                    val fotoUrl = o.optCleanString("foto_gedung_url")
                    val fotoBase64 = if (fotoUrl.isNotEmpty()) "" else o.optCleanString("foto_gedung_base64")
                    parsedItems.add(
                        RemoteTemplateItem(
                            id = id,
                            namaTemplate = o.optCleanString("nama_template", jenisEnum.labelTampilan),
                            jenisKode = jenisKode,
                            judul = o.optCleanString("judul", jenisEnum.judulDefault),
                            labelLokasi = o.optCleanString("label_lokasi", jenisEnum.labelLokasiDefault),
                            subJudulDokumen = o.optCleanString("sub_judul_dokumen"),
                            alamatGedung = o.optCleanString("alamat_gedung"),
                            kodeGate = o.optCleanString("kode_gate", jenisEnum.kodeGateDefault),
                            labelTiket = o.optCleanString("label_tiket", jenisEnum.labelTiketDefault),
                            prefixTiket = o.optCleanString("prefix_tiket", jenisEnum.prefixTiketDefault),
                            modeGenerateTiket = modeTiket,
                            catatanTambahan = o.optCleanString("catatan_tambahan"),
                            fotoGedungBase64 = fotoBase64,
                            fotoGedungUrl = fotoUrl,
                            fotoGedungFileId = o.optCleanString("foto_gedung_file_id"),
                            tampilkanLogo = o.optInt("tampilkan_logo", 1) != 0,
                            ukuranFontHeader = normalisasiFont(o.optInt("ukuran_font_header", 16), 16),
                            ukuranFontBody = normalisasiFont(o.optInt("ukuran_font_body", 12), 12),
                            tebalHeader = o.optInt("tebal_header", 1) != 0,
                            tebalBody = o.optInt("tebal_body", 0) != 0,
                            tampilkanGaris = o.optInt("tampilkan_garis", 1) != 0,
                            footer = o.optCleanString("footer", jenisEnum.footerDefault),
                            isDefaultItem = o.optInt("is_default_item", 0) != 0,
                            rataJudul = PerataanTeksStruk.fromKode(o.optCleanString("rata_judul", PerataanTeksStruk.CENTER.kode)),
                            rataLabelLokasi = PerataanTeksStruk.fromKode(o.optCleanString("rata_label_lokasi", PerataanTeksStruk.CENTER.kode)),
                            rataSubJudul = PerataanTeksStruk.fromKode(o.optCleanString("rata_sub_judul", PerataanTeksStruk.LEFT.kode)),
                            rataAlamat = PerataanTeksStruk.fromKode(o.optCleanString("rata_alamat", PerataanTeksStruk.CENTER.kode)),
                            extra = ExtraTemplateConfig.fromJson(extraJson),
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
