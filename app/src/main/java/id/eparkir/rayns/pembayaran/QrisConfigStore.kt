package id.eparkir.rayns.pembayaran

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.google.firebase.auth.FirebaseAuth
import java.io.ByteArrayOutputStream

class QrisConfigStore(
    context: Context,
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {

    private val appContext = context.applicationContext

    private fun aktifUserSuffix(): String {
        val user = auth.currentUser
        val raw = when {
            !user?.uid.isNullOrBlank() -> user!!.uid.trim()
            !user?.email.isNullOrBlank() -> user!!.email!!.trim()
            else -> "guest"
        }
        return raw
            .replace(".", "_")
            .replace("#", "_")
            .replace("$", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
    }

    private fun prefs() =
        appContext.getSharedPreferences("eparkir_qris_config_${aktifUserSuffix()}", Context.MODE_PRIVATE)

    fun simpanQrisLokasi(
        lokasiKey: String,
        namaMerchant: String,
        qrisBase64: String,
        qrisPayloadStatis: String = ""
    ) {
        val safeKey = lokasiKey.ifBlank { "" }
        prefs().edit()
            .putString("merchant_$safeKey", namaMerchant.trim())
            .putString("image_$safeKey", qrisBase64)
            .putString("payload_$safeKey", qrisPayloadStatis.trim())
            .apply()
    }

    fun ambilNamaMerchant(lokasiKey: String): String {
        val safeKey = lokasiKey.ifBlank { "" }
        return prefs().getString("merchant_$safeKey", "").orEmpty()
    }

    fun ambilQrisBase64(lokasiKey: String): String {
        val safeKey = lokasiKey.ifBlank { "" }
        return prefs().getString("image_$safeKey", "").orEmpty()
    }

    fun ambilPayloadStatis(lokasiKey: String): String {
        val safeKey = lokasiKey.ifBlank { "" }
        return prefs().getString("payload_$safeKey", "").orEmpty()
    }

    fun decodeBitmap(base64Str: String): Bitmap? {
        if (base64Str.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64Str, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeBitmapToBase64(bitmap: Bitmap, maxWidth: Int = 800, quality: Int = 80): String {
        val ratio = if (bitmap.width > maxWidth) {
            maxWidth.toFloat() / bitmap.width.toFloat()
        } else {
            1f
        }
        val targetW = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }
}
