package id.eparkir.rayns.pembayaran

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import org.json.JSONArray
import java.io.ByteArrayOutputStream

data class ResolvedQrisConfig(
    val merchant: String = "QRIS Parkir",
    val base64: String = "",
    val url: String = "",
    val payloadStatis: String = ""
)

class QrisConfigStore(
    context: Context
) {

    private val appContext = context.applicationContext

    private fun aktifUserSuffix(): String {
        val sessionPrefs = appContext.getSharedPreferences("eparkir_auth_session", Context.MODE_PRIVATE)
        val uid = sessionPrefs.getString("uid", "").orEmpty().trim()
        val email = sessionPrefs.getString("email", "").orEmpty().trim()
        val raw = when {
            uid.isNotBlank() -> uid
            email.isNotBlank() -> email
            else -> "guest"
        }
        return sanitasiKey(raw).ifBlank { "guest" }
    }

    private fun sanitasiKey(raw: String): String =
        raw.trim()
            .replace(".", "_")
            .replace("#", "_")
            .replace("$", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
            .replace("@", "_")

    private fun prefs() =
        appContext.getSharedPreferences("eparkir_qris_config_${aktifUserSuffix()}", Context.MODE_PRIVATE)

    fun simpanQrisLokasi(
        lokasiKey: String,
        namaMerchant: String,
        qrisBase64: String,
        qrisPayloadStatis: String = "",
        qrisUrl: String = ""
    ) {
        val safeKey = lokasiKey.ifBlank { "" }
        prefs().edit()
            .putString("merchant_$safeKey", namaMerchant.trim())
            .putString("image_$safeKey", qrisBase64)
            .putString("payload_$safeKey", qrisPayloadStatis.trim())
            .putString("url_$safeKey", qrisUrl.trim())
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

    fun ambilQrisUrl(lokasiKey: String): String {
        val safeKey = lokasiKey.ifBlank { "" }
        return prefs().getString("url_$safeKey", "").orEmpty()
    }

    fun resolveQrisConfig(kodeGate: String, namaLokasi: String): ResolvedQrisConfig {
        val sessionPrefs = appContext.getSharedPreferences("eparkir_auth_session", Context.MODE_PRIVATE)
        val uidKey = sanitasiKey(sessionPrefs.getString("uid", "").orEmpty())
        val emailKey = sanitasiKey(sessionPrefs.getString("email", "").orEmpty())

        val userKeys = listOf(
            uidKey,
            emailKey,
            "guest"
        ).filter { it.isNotBlank() }.distinct()

        val lokasiKeys = listOf(
            kodeGate.trim(),
            namaLokasi.trim(),
            sanitasiKey(kodeGate),
            sanitasiKey(namaLokasi),
            "default",
            ""
        ).distinct()

        val kandidatKeys = buildList {
            for (u in userKeys) {
                for (l in lokasiKeys) {
                    if (l.isNotBlank()) add("${u}_$l")
                }
            }
            addAll(lokasiKeys)
        }.distinct()

        var merchant = ""
        var base64 = ""
        var url = ""
        var payloadStatis = ""

        for (k in kandidatKeys) {
            if (merchant.isBlank()) merchant = ambilNamaMerchant(k).trim()
            if (base64.isBlank()) base64 = ambilQrisBase64(k).trim()
            if (url.isBlank()) url = ambilQrisUrl(k).trim()
            if (payloadStatis.isBlank()) payloadStatis = ambilPayloadStatis(k).trim()
            if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
        }

        if (base64.isBlank() && url.isBlank() && payloadStatis.isBlank()) {
            for (u in userKeys) {
                val cfgPrefs = appContext.getSharedPreferences("eparkir_qris_config_$u", Context.MODE_PRIVATE)
                for ((key, value) in cfgPrefs.all) {
                    val str = value as? String ?: continue
                    if (str.isBlank()) continue
                    when {
                        key.startsWith("image_") && base64.isBlank() -> base64 = str.trim()
                        key.startsWith("url_") && url.isBlank() -> url = str.trim()
                        key.startsWith("payload_") && payloadStatis.isBlank() -> payloadStatis = str.trim()
                        key.startsWith("merchant_") && merchant.isBlank() -> merchant = str.trim()
                    }
                }
                if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
            }
        }

        if (base64.isBlank() && url.isBlank() && payloadStatis.isBlank()) {
            for (u in userKeys) {
                val listPrefs = appContext.getSharedPreferences("eparkir_pembayaran_list_$u", Context.MODE_PRIVATE)
                for ((_, value) in listPrefs.all) {
                    val rawJson = value as? String ?: continue
                    if (!rawJson.trim().startsWith("[")) continue
                    try {
                        val arr = JSONArray(rawJson)
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val itemBase64 = obj.optString("qrisBase64").trim()
                            val itemUrl = obj.optString("qrisUrl").trim()
                            val itemPayload = obj.optString("qrisPayloadStatis").trim()
                            val itemMerchant = obj.optString("namaMerchantQris").trim()
                            if (merchant.isBlank() && itemMerchant.isNotBlank()) merchant = itemMerchant
                            if (base64.isBlank() && itemBase64.isNotBlank()) base64 = itemBase64
                            if (url.isBlank() && itemUrl.isNotBlank()) url = itemUrl
                            if (payloadStatis.isBlank() && itemPayload.isNotBlank()) payloadStatis = itemPayload
                            if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
                        }
                    } catch (_: Exception) {
                    }
                    if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
                }
                if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
            }
        }

        return ResolvedQrisConfig(
            merchant = merchant.ifBlank { "QRIS Parkir" },
            base64 = base64,
            url = url,
            payloadStatis = payloadStatis
        )
    }

    fun decodeBitmap(base64Str: String): Bitmap? {
        if (base64Str.isBlank()) return null
        return try {
            val raw = if (base64Str.startsWith("data:image", ignoreCase = true)) {
                base64Str.substringAfter(",", "")
            } else {
                base64Str
            }
            val bytes = Base64.decode(raw, Base64.DEFAULT)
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
        val scaled = if (targetW == bitmap.width && targetH == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        }
        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, output)
        if (scaled !== bitmap && !scaled.isRecycled) {
            scaled.recycle()
        }
        return Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }
}
