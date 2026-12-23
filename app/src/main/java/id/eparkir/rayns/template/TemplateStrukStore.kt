package id.eparkir.rayns.template

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.google.firebase.auth.FirebaseAuth
import java.io.ByteArrayOutputStream

class TemplateStrukStore(
    context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val appContext = context.applicationContext

    fun getCurrentUserKey(): String {
        val user = auth.currentUser
        val uid = user?.uid.orEmpty().trim()
        val email = user?.email.orEmpty().trim()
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

    fun simpanCustomTemplate(custom: CustomTemplateStruk) {
        val kode = custom.template.kode
        prefs().edit()
            .putString("judul_$kode", custom.judul.trim())
            .putString("label_lokasi_$kode", custom.labelLokasi.trim())
            .putString("alamat_gedung_$kode", custom.alamatGedung.trim())
            .putString("catatan_tambahan_$kode", custom.catatanTambahan.trim())
            .putString("foto_gedung_b64_$kode", custom.fotoGedungBase64)
            .putString("footer_$kode", custom.footer.trim())
            .putString("rata_judul_$kode", custom.rataJudul.kode)
            .putString("rata_label_lokasi_$kode", custom.rataLabelLokasi.kode)
            .putString("rata_alamat_$kode", custom.rataAlamat.kode)
            .apply()
    }

    fun ambilCustomTemplate(template: TemplateStrukKeluar): CustomTemplateStruk {
        val p = prefs()
        val kode = template.kode
        val judul = p.getString("judul_$kode", "").orEmpty().ifBlank { template.judulDefault }
        val labelLokasi = p.getString("label_lokasi_$kode", "").orEmpty().ifBlank { template.labelLokasiDefault }
        val alamatGedung = p.getString("alamat_gedung_$kode", "").orEmpty()
        val catatanTambahan = p.getString("catatan_tambahan_$kode", "").orEmpty()
        val fotoGedungBase64 = p.getString("foto_gedung_b64_$kode", "").orEmpty()
        val footer = p.getString("footer_$kode", "").orEmpty().ifBlank { template.footerDefault }
        val rataJudul = PerataanTeksStruk.fromKode(p.getString("rata_judul_$kode", null))
        val rataLabelLokasi = PerataanTeksStruk.fromKode(p.getString("rata_label_lokasi_$kode", null))
        val rataAlamat = PerataanTeksStruk.fromKode(p.getString("rata_alamat_$kode", null))
        return CustomTemplateStruk(
            template = template,
            judul = judul,
            labelLokasi = labelLokasi,
            alamatGedung = alamatGedung,
            catatanTambahan = catatanTambahan,
            fotoGedungBase64 = fotoGedungBase64,
            footer = footer,
            rataJudul = rataJudul,
            rataLabelLokasi = rataLabelLokasi,
            rataAlamat = rataAlamat
        )
    }

    fun resetTemplateKeDefault(template: TemplateStrukKeluar) {
        val kode = template.kode
        prefs().edit()
            .remove("judul_$kode")
            .remove("label_lokasi_$kode")
            .remove("alamat_gedung_$kode")
            .remove("catatan_tambahan_$kode")
            .remove("foto_gedung_b64_$kode")
            .remove("footer_$kode")
            .remove("rata_judul_$kode")
            .remove("rata_label_lokasi_$kode")
            .remove("rata_alamat_$kode")
            .apply()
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
