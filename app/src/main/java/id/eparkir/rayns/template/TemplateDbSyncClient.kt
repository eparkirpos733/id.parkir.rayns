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

    data class RemoteTemplateItemV2(
        val id: String,
        val namaProfil: String,
        val presetKode: String,
        val sektorKode: String,
        val fotoUrl: String,
        val fotoFileId: String,
        val updatedAt: Long,
        val document: TemplateStrukDocument
    )

    data class RemoteTemplateStateV2(
        val activeTemplateId: String,
        val activePresetKode: String,
        val activeDocument: TemplateStrukDocument?,
        val items: List<RemoteTemplateItemV2>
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

    fun buildActivePayloadFromDoc(
        lokasiKey: String,
        doc: TemplateStrukDocument,
        fotoUrl: String = "",
        fotoFileId: String = "",
        hapusFotoGedung: Boolean = false,
        updatedAt: Long = System.currentTimeMillis()
    ): JSONObject = JSONObject().apply {
        val cleanUrl = if (hapusFotoGedung) "" else fotoUrl.trim()
        val docJson = doc.toJsonString().takeIf { it.length <= MAX_BASE64_CHARS * 2 }.orEmpty()
        put("lokasi_key", lokasiKey)
        put("nama_lokasi", doc.identitas.namaLokasi.effectiveLabel().ifBlank { doc.namaProfil })
        put("active_template_id", doc.id)
        put("active_template_kode", doc.presetKode)
        put("template_kode", doc.presetKode)
        put("judul", doc.identitas.judulHeader.effectiveLabel())
        put("label_lokasi", doc.identitas.namaLokasi.effectiveLabel())
        put("sub_judul_dokumen", doc.identitas.subJudulDokumen.effectiveLabel())
        put("foto_gedung_url", cleanUrl)
        put("foto_gedung_file_id", if (hapusFotoGedung) "" else fotoFileId.trim())
        put("hapus_foto_gedung", if (hapusFotoGedung) 1 else 0)
        put("tampilkan_logo", if (doc.media.logoUtama.enabled) 1 else 0)
        put("ukuran_font_header", normalisasiFont(doc.formatHardware.ukuranFontHeader, 16))
        put("ukuran_font_body", normalisasiFont(doc.formatHardware.ukuranFontBody, 12))
        put("tebal_header", if (doc.formatHardware.tebalHeader.enabled) 1 else 0)
        put("tebal_body", if (doc.formatHardware.tebalBody.enabled) 1 else 0)
        put("tampilkan_garis", if (doc.formatHardware.tampilkanGaris.enabled) 1 else 0)
        put("footer", doc.tarifPembayaran.footer.effectiveLabel())
        put("document_v2_json", docJson)
        put("updated_at", updatedAt)
    }

    fun buildItemPayloadFromDoc(
        lokasiKey: String,
        doc: TemplateStrukDocument,
        fotoUrl: String = "",
        fotoFileId: String = "",
        hapusFotoGedung: Boolean = false,
        isDefaultItem: Boolean = false,
        updatedAt: Long = System.currentTimeMillis()
    ): JSONObject = buildActivePayloadFromDoc(
        lokasiKey = lokasiKey,
        doc = doc,
        fotoUrl = fotoUrl,
        fotoFileId = fotoFileId,
        hapusFotoGedung = hapusFotoGedung,
        updatedAt = updatedAt
    ).apply {
        put("id", doc.id)
        put("nama_template", doc.namaProfil)
        put("jenis_kode", doc.presetKode)
        put("is_default_item", if (isDefaultItem) 1 else 0)
    }

    fun parseTemplatesResponseV2(root: JSONObject): RemoteTemplateStateV2? {
        return try {
            val isOk = if (root.has("ok")) root.optBoolean("ok", false) else root.optBoolean("success", false)
            if (!isOk) return null

            val activeObj = root.optJSONObject("active")
            val activeId = activeObj?.optCleanString("active_template_id").orEmpty()
            val activeKode = activeObj?.optCleanString("active_template_kode")
                ?.ifBlank { activeObj.optCleanString("template_kode", TemplateStrukKeluar.STANDAR_POS.kode) }
                ?: TemplateStrukKeluar.STANDAR_POS.kode

            val activeDoc = activeObj?.let { o ->
                val rawDoc = o.optCleanString("document_v2_json")
                if (rawDoc.isNotBlank()) {
                    runCatching { TemplateStrukDocument.fromJsonString(rawDoc) }.getOrNull()
                } else {
                    TemplateStrukDocument.fromPreset(TemplateStrukKeluar.fromKode(activeKode), activeId.ifBlank { "active_v2" })
                }
            }

            val itemsArr = root.optJSONArray("items")
            val items = mutableListOf<RemoteTemplateItemV2>()
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val o = itemsArr.optJSONObject(i) ?: continue
                    val id = o.optCleanString("id")
                    if (id.isEmpty()) continue
                    val jenisKode = o.optCleanString("jenis_kode", TemplateStrukKeluar.STANDAR_POS.kode)
                    val rawDoc = o.optCleanString("document_v2_json")
                    val doc = runCatching {
                        if (rawDoc.isNotBlank()) TemplateStrukDocument.fromJsonString(rawDoc)
                        else TemplateStrukDocument.fromPreset(TemplateStrukKeluar.fromKode(jenisKode), id)
                    }.getOrNull() ?: continue

                    items.add(
                        RemoteTemplateItemV2(
                            id = id,
                            namaProfil = o.optCleanString("nama_template", doc.namaProfil),
                            presetKode = jenisKode,
                            sektorKode = doc.modulSektor.sektorAktif.name,
                            fotoUrl = o.optCleanString("foto_gedung_url"),
                            fotoFileId = o.optCleanString("foto_gedung_file_id"),
                            updatedAt = o.optLong("updated_at", 0L),
                            document = doc
                        )
                    )
                }
            }

            RemoteTemplateStateV2(
                activeTemplateId = activeId,
                activePresetKode = activeKode,
                activeDocument = activeDoc,
                items = items
            )
        } catch (_: Exception) {
            null
        }
    }
}
