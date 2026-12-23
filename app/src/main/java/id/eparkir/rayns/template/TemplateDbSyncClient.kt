package id.eparkir.rayns.template

import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

object TemplateDbSyncClient {

    private const val BASE_URL = "https://db.eparkir.my.id"

    fun upsertActive(
        lokasiKey: String,
        namaLokasi: String,
        custom: CustomTemplateStruk,
        updatedAt: Long = System.currentTimeMillis()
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
                    put("alamat_gedung", custom.alamatGedung)
                    put("catatan_tambahan", custom.catatanTambahan)
                    put("foto_gedung_base64", custom.fotoGedungBase64)
                    put("footer", custom.footer)
                    put("rata_judul", custom.rataJudul.kode)
                    put("rata_label_lokasi", custom.rataLabelLokasi.kode)
                    put("rata_alamat", custom.rataAlamat.kode)
                    put("updated_at", updatedAt)
                }
                postJson("$BASE_URL/templates/active/upsert", payload)
            } catch (_: Exception) {
                // Abaikan error jaringan agar tidak mengganggu UI kasir/pengaturan
            }
        }.start()
    }

    fun deleteActive(lokasiKey: String) {
        Thread {
            try {
                val payload = JSONObject().apply {
                    put("lokasi_key", lokasiKey)
                }
                postJson("$BASE_URL/templates/active/delete", payload)
            } catch (_: Exception) {
            }
        }.start()
    }

    fun upsertItem(
        lokasiKey: String,
        namaLokasi: String,
        item: ItemTemplateStruk,
        updatedAt: Long = System.currentTimeMillis()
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
                    put("alamat_gedung", item.alamatGedung)
                    put("catatan_tambahan", item.catatanTambahan)
                    put("foto_gedung_base64", item.fotoGedungBase64)
                    put("footer", item.footer)
                    put("rata_judul", item.rataJudul.kode)
                    put("rata_label_lokasi", item.rataLabelLokasi.kode)
                    put("rata_alamat", item.rataAlamat.kode)
                    put("is_default_item", item.isDefaultItem)
                    put("updated_at", updatedAt)
                }
                postJson("$BASE_URL/templates/items/upsert", payload)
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
                postJson("$BASE_URL/templates/items/delete", payload)
            } catch (_: Exception) {
            }
        }.start()
    }

    fun fetchTemplatesJson(lokasiKey: String): JSONObject? {
        return try {
            val conn = (URL("$BASE_URL/templates?lokasi_key=$lokasiKey").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8000
                readTimeout = 8000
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
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(payload.toString())
            writer.flush()
        }
        conn.responseCode
        conn.disconnect()
    }
}
