package id.eparkir.rayns.template

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import java.util.Locale

class TemplateStrukStore(
    context: Context
) {

    private val appContext = context.applicationContext
    private val random = SecureRandom()

    fun getCurrentUserKey(): String {
        val sessionPrefs = appContext.getSharedPreferences("eparkir_auth_session", Context.MODE_PRIVATE)
        val uid = sessionPrefs.getString("uid", "").orEmpty().trim()
        val email = sessionPrefs.getString("email", "").orEmpty().trim()
        val raw = when {
            uid.isNotBlank() -> uid
            email.isNotBlank() -> email
            else -> "guest"
        }
        return raw
            .replace(".", "_")
            .replace("#", "_")
            .replace("$", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
            .ifBlank { "guest" }
    }

    private fun prefs() = appContext.getSharedPreferences(
        "eparkir_template_struk_${getCurrentUserKey()}",
        Context.MODE_PRIVATE
    )

    fun simpanTemplateAktif(template: TemplateStrukKeluar) {
        prefs().edit().putString("active_template_kode", template.kode).apply()
    }

    fun ambilTemplateAktif(): TemplateStrukKeluar {
        val kode = prefs().getString("active_template_kode", TemplateStrukKeluar.STANDAR_POS.kode)
        return TemplateStrukKeluar.fromKode(kode)
    }

    fun normalisasiModeTiket(modeRaw: String?): String {
        return when (modeRaw?.trim()?.uppercase(Locale.ROOT)) {
            "ANGKA", "NUMERIC", "NUMBER", "NUMERIK" -> "ANGKA"
            else -> "ALFANUMERIK"
        }
    }

    fun normalisasiPrefixTiket(prefixRaw: String?, fallback: String = ""): String {
        val raw = prefixRaw?.trim().orEmpty().ifBlank { fallback.trim() }
        if (raw.isBlank()) return ""
        val bersih = raw.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9-]"), "")
        if (bersih.isBlank()) return ""
        return if (bersih.endsWith("-")) bersih else "$bersih-"
    }

    fun normalisasiFontSize(raw: Int, fallback: Int = 12): Int {
        return if (raw in 10..28) raw else fallback.coerceIn(10, 28)
    }

    fun generateKodeTiket(
        prefixRaw: String?,
        modeRaw: String?,
        panjangAcak: Int = 6
    ): String {
        val prefix = normalisasiPrefixTiket(prefixRaw)
        val mode = normalisasiModeTiket(modeRaw)
        val pool = if (mode == "ANGKA") "0123456789" else "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val acak = buildString(panjangAcak) {
            repeat(panjangAcak) {
                append(pool[random.nextInt(pool.length)])
            }
        }
        return if (prefix.isBlank()) acak else "$prefix$acak"
    }

    fun simpanCustomTemplate(custom: CustomTemplateStruk) {
        val kode = custom.template.kode
        prefs().edit()
            .putBoolean("customized_$kode", true)
            .putString("judul_$kode", custom.judul.trim())
            .putString("label_lokasi_$kode", custom.labelLokasi.trim())
            .putString("sub_judul_$kode", custom.subJudulDokumen.trim())
            .putString("alamat_gedung_$kode", custom.alamatGedung.trim())
            .putString("kode_gate_$kode", custom.kodeGate.trim().uppercase(Locale.ROOT))
            .putString("label_tiket_$kode", custom.labelTiket.trim())
            .putString("prefix_tiket_$kode", normalisasiPrefixTiket(custom.prefixTiket))
            .putString("mode_tiket_$kode", normalisasiModeTiket(custom.modeGenerateTiket))
            .putString("catatan_tambahan_$kode", custom.catatanTambahan.trim())
            .putString("foto_gedung_b64_$kode", custom.fotoGedungBase64)
            .putString("foto_gedung_url_$kode", custom.fotoGedungUrl.trim())
            .putString("foto_gedung_file_id_$kode", custom.fotoGedungFileId.trim())
            .putBoolean("tampilkan_logo_$kode", custom.tampilkanLogo)
            .putInt("font_header_$kode", normalisasiFontSize(custom.ukuranFontHeader, 16))
            .putInt("font_body_$kode", normalisasiFontSize(custom.ukuranFontBody, 12))
            .putBoolean("tebal_header_$kode", custom.tebalHeader)
            .putBoolean("tebal_body_$kode", custom.tebalBody)
            .putBoolean("tampilkan_garis_$kode", custom.tampilkanGaris)
            .putString("footer_$kode", custom.footer.trim())
            .putString("rata_judul_$kode", custom.rataJudul.kode)
            .putString("rata_label_lokasi_$kode", custom.rataLabelLokasi.kode)
            .putString("rata_sub_judul_$kode", custom.rataSubJudul.kode)
            .putString("rata_alamat_$kode", custom.rataAlamat.kode)
            .apply()
    }

    fun ambilCustomTemplate(template: TemplateStrukKeluar): CustomTemplateStruk {
        val p = prefs()
        val kode = template.kode
        val customized = p.getBoolean("customized_$kode", false)

        val judul = if (customized) {
            p.getString("judul_$kode", "").orEmpty()
        } else {
            p.getString("judul_$kode", "").orEmpty().ifBlank { template.judulDefault }
        }
        val labelLokasi = if (customized) {
            p.getString("label_lokasi_$kode", "").orEmpty()
        } else {
            p.getString("label_lokasi_$kode", "").orEmpty().ifBlank { template.labelLokasiDefault }
        }
        val subJudulDokumen = p.getString("sub_judul_$kode", "").orEmpty()
        val alamatGedung = p.getString("alamat_gedung_$kode", "").orEmpty()
        val kodeGate = p.getString("kode_gate_$kode", "").orEmpty().ifBlank { template.kodeGateDefault }
        val labelTiket = p.getString("label_tiket_$kode", "").orEmpty().ifBlank { template.labelTiketDefault }
        val prefixTiket = p.getString("prefix_tiket_$kode", "").orEmpty().ifBlank { template.prefixTiketDefault }
        val modeGenerateTiket = normalisasiModeTiket(
            p.getString("mode_tiket_$kode", template.modeTiketDefault)
        )
        val catatanTambahan = p.getString("catatan_tambahan_$kode", "").orEmpty()
        val fotoGedungBase64 = p.getString("foto_gedung_b64_$kode", "").orEmpty()
        val fotoGedungUrl = p.getString("foto_gedung_url_$kode", "").orEmpty()
        val fotoGedungFileId = p.getString("foto_gedung_file_id_$kode", "").orEmpty()
        val tampilkanLogo = p.getBoolean("tampilkan_logo_$kode", true)
        val ukuranFontHeader = normalisasiFontSize(p.getInt("font_header_$kode", 16), 16)
        val ukuranFontBody = normalisasiFontSize(p.getInt("font_body_$kode", 12), 12)
        val tebalHeader = p.getBoolean("tebal_header_$kode", true)
        val tebalBody = p.getBoolean("tebal_body_$kode", false)
        val tampilkanGaris = p.getBoolean(
            "tampilkan_garis_$kode",
            CustomTemplateStruk.defaultTampilkanGaris(template)
        )
        val footer = if (customized) {
            p.getString("footer_$kode", "").orEmpty()
        } else {
            p.getString("footer_$kode", "").orEmpty().ifBlank { template.footerDefault }
        }
        val rataJudul = PerataanTeksStruk.fromKode(p.getString("rata_judul_$kode", null))
        val rataLabelLokasi = PerataanTeksStruk.fromKode(p.getString("rata_label_lokasi_$kode", null))
        val rataSubJudul = PerataanTeksStruk.fromKode(p.getString("rata_sub_judul_$kode", PerataanTeksStruk.CENTER.kode))
        val rataAlamat = PerataanTeksStruk.fromKode(p.getString("rata_alamat_$kode", null))

        return CustomTemplateStruk(
            template = template,
            judul = judul,
            labelLokasi = labelLokasi,
            subJudulDokumen = subJudulDokumen,
            alamatGedung = alamatGedung,
            kodeGate = kodeGate,
            labelTiket = labelTiket,
            prefixTiket = prefixTiket,
            modeGenerateTiket = modeGenerateTiket,
            catatanTambahan = catatanTambahan,
            fotoGedungBase64 = fotoGedungBase64,
            fotoGedungUrl = fotoGedungUrl,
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
            rataAlamat = rataAlamat
        )
    }

    fun resetTemplateKeDefault(template: TemplateStrukKeluar) {
        val kode = template.kode
        prefs().edit()
            .remove("customized_$kode")
            .remove("judul_$kode")
            .remove("label_lokasi_$kode")
            .remove("sub_judul_$kode")
            .remove("alamat_gedung_$kode")
            .remove("kode_gate_$kode")
            .remove("label_tiket_$kode")
            .remove("prefix_tiket_$kode")
            .remove("mode_tiket_$kode")
            .remove("catatan_tambahan_$kode")
            .remove("foto_gedung_b64_$kode")
            .remove("foto_gedung_url_$kode")
            .remove("foto_gedung_file_id_$kode")
            .remove("tampilkan_logo_$kode")
            .remove("font_header_$kode")
            .remove("font_body_$kode")
            .remove("tebal_header_$kode")
            .remove("tebal_body_$kode")
            .remove("tampilkan_garis_$kode")
            .remove("footer_$kode")
            .remove("rata_judul_$kode")
            .remove("rata_label_lokasi_$kode")
            .remove("rata_sub_judul_$kode")
            .remove("rata_alamat_$kode")
            .apply()
    }

    fun cacheLogoFile(key: String): File {
        val safe = key.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(appContext.cacheDir, "template_logos/${getCurrentUserKey()}_$safe.jpg")
    }

    fun encodeFotoGedungToBase64(bitmap: Bitmap): String {
        val maxSide = 640
        val width = bitmap.width.coerceAtLeast(1)
        val height = bitmap.height.coerceAtLeast(1)
        val scale = minOf(1f, maxSide.toFloat() / maxOf(width, height).toFloat())
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        val resized = if (targetW == width && targetH == height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        }

        var quality = 75
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > 180_000 && quality >= 30)

        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun decodeFotoGedungBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val clean = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
