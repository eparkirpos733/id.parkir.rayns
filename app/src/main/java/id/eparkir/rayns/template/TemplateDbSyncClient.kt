package id.eparkir.rayns.template

import android.net.Uri
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object TemplateDbSyncClient {

    private fun endpointUrl(path: String): String {
        return WorkerApiConfig.endpoint(path)
    }

    fun upsertActive(
        lokasiKey: String,
        namaLokasi: String,
        custom: CustomTemplateStruk,
        updatedAt: Long = System.currentTimeMillis(),
        hapusFotoGedung: Boolean = false
    ) {
        Thread {
            try {
                val payload = JSONObject().apply {
                    put("lokasi_key", lokasiKey)
                    put("nama_lokasi", namaLokasi)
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
                    put("foto_gedung_base64", if (hapusFotoGedung) "" else custom.fotoGedungBase64)
                    put("foto_gedung_url", if (hapusFotoGedung) "" else custom.fotoGedungUrl)
                    put("foto_gedung_file_id", if (hapusFotoGedung) "" else custom.fotoGedungFileId)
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
                    put("updated_at", updatedAt)
                }
                postJson(endpointUrl("/templates/active/upsert"), payload)
            } catch (_: Exception) {
            }
        }.start()
    }

    fun deleteActive(lokasiKey: String) {
        Thread {
            try {
                val payload = JSONObject().apply {
                    put("lokasi_key", lokasiKey)
                }
                postJson(endpointUrl("/templates/active/delete"), payload)
            } catch (_: Exception) {
            }
        }.start()
    }

    fun upsertItem(
        lokasiKey: String,
        namaLokasi: String,
        item: ItemTemplateStruk,
        updatedAt: Long = System.currentTimeMillis(),
        hapusFotoGedung: Boolean = false
    ) {
        Thread {
            try {
                val payload = JSONObject().apply {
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
                    put("foto_gedung_base64", if (hapusFotoGedung) "" else item.fotoGedungBase64)
                    put("foto_gedung_url", if (hapusFotoGedung) "" else item.fotoGedungUrl)
                    put("foto_gedung_file_id", if (hapusFotoGedung) "" else item.fotoGedungFileId)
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
                    put("is_default_item", item.isDefaultItem)
                    put("updated_at", updatedAt)
                }
                postJson(endpointUrl("/templates/items/upsert"), payload)
            } catch (_: Exception) {
            }
        }.start()
    }

    fun deleteItem(lokasiKey: String, itemId: String) {
        Thread {
            try {
                val payload = JSONObject().apply {
                    put("lokasi_key", lokasiKey)
                    put("id", itemId)
                }
                postJson(endpointUrl("/templates/items/delete"), payload)
            } catch (_: Exception) {
            }
        }.start()
    }

    fun fetchTemplatesJson(lokasiKey: String): JSONObject? {
        return try {
            val encoded = Uri.encode(lokasiKey)
            val conn = (URL(endpointUrl("/templates?lokasi_key=$encoded")).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
                WorkerApiAuth.applyHeaders(this, includeJsonContentType = false)
            }
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            JSONObject(body)
        } catch (_: Exception) {
            null
        }
    }

    private fun postJson(endpoint: String, payload: JSONObject) {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 8000
            readTimeout = 8000
            doOutput = true
            WorkerApiAuth.applyHeaders(this, includeJsonContentType = true)
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(payload.toString())
            writer.flush()
        }
        conn.responseCode
        conn.disconnect()
    }
}
