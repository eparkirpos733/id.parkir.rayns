package id.eparkir.rayns.template

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import id.eparkir.rayns.pembayaran.QrisConfigStore
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import java.util.Locale

class TemplateStrukStore(private val context: Context) {

    private val appContext = context.applicationContext
    private val random = SecureRandom()

    companion object {
        private const val FALLBACK_USER_KEY = "pos_operator_default"
        private const val LEGACY_USER_KEY = "guest"
        private const val MAX_BASE64_CHARS = 200_000
        private const val FONT_MIN = 8
        private const val FONT_MAX = 36
    }

    fun getCurrentUserKey(): String {
        val sessionPrefs = appContext.getSharedPreferences("eparkir_auth_session", Context.MODE_PRIVATE)
        val raw = sessionPrefs.getString("uid", null)
            ?: sessionPrefs.getString("email", null)
            ?: appContext.getSharedPreferences("eparkir_session", Context.MODE_PRIVATE)
                .getString("user_key", null)
                ?.takeUnless { it.equals(LEGACY_USER_KEY, ignoreCase = true) }
            ?: FALLBACK_USER_KEY

        val sanitized = raw.trim()
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9._-]"), "_")
            .ifBlank { FALLBACK_USER_KEY }

        if (sanitized == LEGACY_USER_KEY) return FALLBACK_USER_KEY
        migrasiScopeLamaJikaAda(sanitized)
        return sanitized
    }

    private fun migrasiScopeLamaJikaAda(targetKey: String) {
        val legacyStoreName = "eparkir_template_store_$LEGACY_USER_KEY"
        val legacyPrefs = appContext.getSharedPreferences(legacyStoreName, Context.MODE_PRIVATE)
        val targetPrefs = appContext.getSharedPreferences("eparkir_template_store_$targetKey", Context.MODE_PRIVATE)
        if (legacyPrefs.all.isEmpty()) return

        val editor = targetPrefs.edit()
        legacyPrefs.all.forEach { (k, v) ->
            if (!targetPrefs.contains(k)) {
                when (v) {
                    is String -> editor.putString(k, v)
                    is Boolean -> editor.putBoolean(k, v)
                    is Int -> editor.putInt(k, v)
                    is Long -> editor.putLong(k, v)
                    is Float -> editor.putFloat(k, v)
                }
            }
        }
        editor.apply()
        legacyPrefs.edit().clear().apply()
        appContext.deleteSharedPreferences(legacyStoreName)
    }

    private fun prefs(userKey: String = getCurrentUserKey()) =
        appContext.getSharedPreferences("eparkir_template_store_$userKey", Context.MODE_PRIVATE)

    fun ambilTemplateAktif(userKey: String = getCurrentUserKey()): TemplateStrukKeluar {
        val kode = prefs(userKey).getString("template_aktif_kode", null)
        return if (kode.isNullOrBlank()) TemplateStrukKeluar.entries.first()
        else TemplateStrukKeluar.fromKode(kode)
    }

    fun simpanTemplateAktif(template: TemplateStrukKeluar, userKey: String = getCurrentUserKey()) {
        prefs(userKey).edit().putString("template_aktif_kode", template.kode).apply()
    }

    fun ambilIdTemplateAktif(userKey: String = getCurrentUserKey()): String =
        prefs(userKey).getString("template_aktif_id", "").orEmpty()

    fun simpanIdTemplateAktif(id: String, userKey: String = getCurrentUserKey()) {
        prefs(userKey).edit().putString("template_aktif_id", id.trim()).apply()
    }

    private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
        if (!has(key) || isNull(key)) return fallback
        val value = opt(key)?.toString()?.trim().orEmpty()
        if (value.isEmpty() || value.equals("null", ignoreCase = true)) return fallback
        return value
    }

    fun ambilCustomTemplate(
        template: TemplateStrukKeluar,
        userKey: String = getCurrentUserKey()
    ): CustomTemplateStruk {
        val p = prefs(userKey)
        val raw = p.getString("custom_template_${template.kode}", null)
        val base = CustomTemplateStruk.dariDefault(template)

        val fallbackExtraRaw = p.getString("extra_template_${template.kode}", null)
            ?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", ignoreCase = true) }

        if (raw.isNullOrBlank()) {
            return base.copy(extra = ExtraTemplateConfig.fromJson(fallbackExtraRaw))
        }

        return try {
            val o = JSONObject(raw)
            val extraRaw = o.optCleanString("extraJson").ifBlank { fallbackExtraRaw.orEmpty() }
            val extra = ExtraTemplateConfig.fromJson(extraRaw.ifBlank { null })

            val fotoUrl = o.optCleanString("fotoGedungUrl", base.fotoGedungUrl)
            val fotoFileId = o.optCleanString("fotoGedungFileId", base.fotoGedungFileId)
            val fotoBase64 = if (fotoUrl.isNotBlank()) "" else o.optCleanString("fotoGedungBase64", base.fotoGedungBase64)

            base.copy(
                judul = o.optCleanString("judul", base.judul),
                labelLokasi = o.optCleanString("labelLokasi", base.labelLokasi),
                subJudulDokumen = o.optCleanString("subJudulDokumen", base.subJudulDokumen),
                alamatGedung = o.optCleanString("alamatGedung", base.alamatGedung),
                kodeGate = o.optCleanString("kodeGate", base.kodeGate).ifBlank { base.kodeGate },
                labelTiket = o.optCleanString("labelTiket", base.labelTiket).ifBlank { base.labelTiket },
                prefixTiket = normalisasiPrefixTiket(o.optCleanString("prefixTiket", base.prefixTiket), base.prefixTiket),
                modeGenerateTiket = normalisasiModeTiket(o.optCleanString("modeGenerateTiket", base.modeGenerateTiket)),
                catatanTambahan = o.optCleanString("catatanTambahan", base.catatanTambahan),
                fotoGedungBase64 = fotoBase64,
                fotoGedungUrl = fotoUrl,
                fotoGedungFileId = fotoFileId,
                tampilkanLogo = o.optBoolean("tampilkanLogo", base.tampilkanLogo),
                ukuranFontHeader = normalisasiFontSize(o.optInt("ukuranFontHeader", base.ukuranFontHeader), base.ukuranFontHeader),
                ukuranFontBody = normalisasiFontSize(o.optInt("ukuranFontBody", base.ukuranFontBody), base.ukuranFontBody),
                tebalHeader = o.optBoolean("tebalHeader", base.tebalHeader),
                tebalBody = o.optBoolean("tebalBody", base.tebalBody),
                tampilkanGaris = o.optBoolean("tampilkanGaris", base.tampilkanGaris),
                footer = o.optCleanString("footer", base.footer),
                rataJudul = PerataanTeksStruk.fromKode(o.optCleanString("rataJudul", base.rataJudul.kode)),
                rataLabelLokasi = PerataanTeksStruk.fromKode(o.optCleanString("rataLabelLokasi", base.rataLabelLokasi.kode)),
                rataSubJudul = PerataanTeksStruk.fromKode(o.optCleanString("rataSubJudul", base.rataSubJudul.kode)),
                rataAlamat = PerataanTeksStruk.fromKode(o.optCleanString("rataAlamat", base.rataAlamat.kode)),
                extra = extra
            )
        } catch (_: Exception) {
            base.copy(extra = ExtraTemplateConfig.fromJson(fallbackExtraRaw))
        }
    }

    fun simpanCustomTemplate(custom: CustomTemplateStruk, userKey: String = getCurrentUserKey()) {
        val cleanUrl = custom.fotoGedungUrl.trim()
        val cleanBase64 = if (cleanUrl.isNotBlank()) "" else custom.fotoGedungBase64.takeIf { it.length <= MAX_BASE64_CHARS }.orEmpty()

        val obj = JSONObject().apply {
            put("judul", custom.judul)
            put("labelLokasi", custom.labelLokasi)
            put("subJudulDokumen", custom.subJudulDokumen)
            put("alamatGedung", custom.alamatGedung)
            put("kodeGate", custom.kodeGate)
            put("labelTiket", custom.labelTiket)
            put("prefixTiket", custom.prefixTiket)
            put("modeGenerateTiket", custom.modeGenerateTiket)
            put("catatanTambahan", custom.catatanTambahan)
            put("fotoGedungBase64", cleanBase64)
            put("fotoGedungUrl", cleanUrl)
            put("fotoGedungFileId", custom.fotoGedungFileId.trim())
            put("tampilkanLogo", custom.tampilkanLogo)
            put("ukuranFontHeader", normalisasiFontSize(custom.ukuranFontHeader, 16))
            put("ukuranFontBody", normalisasiFontSize(custom.ukuranFontBody, 12))
            put("tebalHeader", custom.tebalHeader)
            put("tebalBody", custom.tebalBody)
            put("tampilkanGaris", custom.tampilkanGaris)
            put("footer", custom.footer)
            put("rataJudul", custom.rataJudul.kode)
            put("rataLabelLokasi", custom.rataLabelLokasi.kode)
            put("rataSubJudul", custom.rataSubJudul.kode)
            put("rataAlamat", custom.rataAlamat.kode)
            put("extraJson", custom.extra.toJson())
        }
        prefs(userKey).edit()
            .putString("custom_template_${custom.template.kode}", obj.toString())
            .putString("extra_template_${custom.template.kode}", custom.extra.toJson())
            .apply()
    }

    fun ambilExtraTemplate(idOrKode: String, userKey: String = getCurrentUserKey()): ExtraTemplateConfig =
        ExtraTemplateConfig.fromJson(prefs(userKey).getString("extra_template_$idOrKode", null))

    fun simpanExtraTemplate(idOrKode: String, extra: ExtraTemplateConfig, userKey: String = getCurrentUserKey()) {
        prefs(userKey).edit().putString("extra_template_$idOrKode", extra.toJson()).apply()
    }

    fun hapusExtraTemplate(idOrKode: String, userKey: String = getCurrentUserKey()) {
        prefs(userKey).edit()
            .remove("extra_template_$idOrKode")
            .remove("extra_template_override_$idOrKode")
            .apply()
    }

    fun resetTemplateKeDefault(template: TemplateStrukKeluar, userKey: String = getCurrentUserKey()) {
        val p = prefs(userKey)
        val editor = p.edit()
            .remove("custom_template_${template.kode}")
            .remove("extra_template_${template.kode}")
            .remove("extra_template_override_${template.kode}")
        val activeId = p.getString("template_aktif_id", "").orEmpty()
        if (activeId.contains(template.kode, ignoreCase = true)) {
            editor.remove("template_aktif_id")
        }
        editor.apply()
    }

    fun normalisasiPrefixTiket(raw: String?, fallback: String): String {
        val cleaned = raw.orEmpty().trim().uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9-]"), "")
        return if (cleaned.isBlank()) fallback.uppercase(Locale.ROOT) else cleaned.take(8)
    }

    fun normalisasiModeTiket(raw: String?): String =
        if (raw?.trim()?.equals("ANGKA", ignoreCase = true) == true) "ANGKA" else "ALFANUMERIK"

    fun normalisasiFontSize(size: Int, fallback: Int = 12): Int =
        if (size <= 0) fallback.coerceIn(FONT_MIN, FONT_MAX) else size.coerceIn(FONT_MIN, FONT_MAX)

    fun encodeFotoGedungToBase64(bitmap: Bitmap, maxDim: Int = 512, quality: Int = 80): String {
        val safeMaxDim = maxDim.coerceAtLeast(64)
        val safeQuality = quality.coerceIn(10, 100)
        val srcWidth = bitmap.width.coerceAtLeast(1)
        val srcHeight = bitmap.height.coerceAtLeast(1)
        val ratio = minOf(safeMaxDim.toFloat() / srcWidth, safeMaxDim.toFloat() / srcHeight, 1f)
        val w = (srcWidth * ratio).toInt().coerceAtLeast(1)
        val h = (srcHeight * ratio).toInt().coerceAtLeast(1)
        val scaled = if (w == srcWidth && h == srcHeight) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, true)
        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, safeQuality, out)
        if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    fun decodeFotoGedungBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val clean = if (base64.startsWith("data:image", true)) base64.substringAfter(",", "") else base64
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            if (bytes.isEmpty()) return null
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            val opts = BitmapFactory.Options().apply { inSampleSize = if (bytes.size > 512_000) 2 else 1 }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: Exception) {
            null
        }
    }

    fun cacheLogoFile(key: String): File {
        val dir = File(appContext.cacheDir, "template_logos").apply { mkdirs() }
        val safeKey = key.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return File(dir, "logo_$safeKey.jpg")
    }

    fun ambilMerchantQrisTersinkron(
        kodeGate: String = "",
        namaLokasi: String = "",
        userKey: String = getCurrentUserKey()
    ): String {
        val scopedKey = if (kodeGate.isNotBlank()) "qris_merchant_${kodeGate.trim()}" else "qris_merchant"
        val saved = prefs(userKey).getString(scopedKey, null)
            ?: prefs(userKey).getString("qris_merchant", "").orEmpty()
        if (saved.isNotBlank()) return saved.trim()

        val resolved = runCatching { QrisConfigStore(appContext).resolveQrisConfig(kodeGate, namaLokasi) }.getOrNull()
        val merchant = resolved?.merchant.orEmpty().trim()
        if (merchant.isNotBlank()) return merchant

        return namaLokasi.trim().ifBlank { kodeGate.trim() }
    }

    fun ambilMetodeDefaultTersinkron(
        lokasiKey: String = "",
        userKey: String = getCurrentUserKey()
    ): MetodePembayaranKeluar {
        val p = prefs(userKey)
        val scopedKey = if (lokasiKey.isNotBlank()) "metode_bayar_default_${lokasiKey.trim()}" else null
        val raw = (scopedKey?.let { p.getString(it, null) })
            ?: p.getString("metode_bayar_default", MetodePembayaranKeluar.TUNAI.name)
        return runCatching { MetodePembayaranKeluar.valueOf(raw.orEmpty()) }
            .getOrDefault(MetodePembayaranKeluar.TUNAI)
    }

    fun ambilLabelPembayaranOverride(
        lokasiKey: String = "default",
        userKey: String = getCurrentUserKey()
    ): Map<MetodePembayaranKeluar, String> {
        val safeLokasi = lokasiKey.trim().ifBlank { "default" }
        val raw = prefs(userKey).getString("label_pembayaran_override_$safeLokasi", null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            buildMap {
                MetodePembayaranKeluar.entries.forEach { metode ->
                    val label = obj.optString(metode.name, "").trim()
                    if (label.isNotBlank()) put(metode, label)
                }
            }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun simpanSinkronisasiPembayaran(
        lokasiKey: String = "default",
        metodeDefault: MetodePembayaranKeluar,
        namaMerchantQris: String = "",
        labelOverride: Map<MetodePembayaranKeluar, String> = emptyMap(),
        userKey: String = getCurrentUserKey()
    ) {
        val safeLokasi = lokasiKey.trim().ifBlank { "default" }
        val editor = prefs(userKey).edit()
            .putString("metode_bayar_default", metodeDefault.name)
            .putString("metode_bayar_default_$safeLokasi", metodeDefault.name)
        if (namaMerchantQris.isNotBlank()) {
            editor.putString("qris_merchant", namaMerchantQris.trim())
            editor.putString("qris_merchant_$safeLokasi", namaMerchantQris.trim())
        }
        if (labelOverride.isNotEmpty()) {
            val obj = JSONObject()
            labelOverride.forEach { (metode, label) ->
                if (label.isNotBlank()) obj.put(metode.name, label.trim())
            }
            editor.putString("label_pembayaran_override_$safeLokasi", obj.toString())
        }
        editor.apply()
    }

    fun generateKodeTiket(prefixRaw: String, modeRaw: String, panjangAcak: Int = 6): String {
        val p = normalisasiPrefixTiket(prefixRaw, "TKT")
        val n = panjangAcak.coerceIn(4, 10)
        val suffix = if (normalisasiModeTiket(modeRaw) == "ANGKA") {
            buildString(n) { repeat(n) { append(random.nextInt(10)) } }
        } else {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            buildString(n) { repeat(n) { append(chars[random.nextInt(chars.length)]) } }
        }
        return "$p$suffix"
    }
}
