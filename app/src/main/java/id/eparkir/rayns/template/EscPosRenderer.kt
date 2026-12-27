package id.eparkir.rayns.template

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.charset.Charset
import java.util.Locale

data class PrintPayloadBatch(
    val copies: List<ByteArray>,
    val delayBetweenCopiesMs: Int,
    val previewText: String
)

object EscPosRenderer {

    private val charset: Charset = Charset.forName("UTF-8")
    private val localeId = Locale("in", "ID")

    fun buildPayload(
        doc: TemplateStrukDocument,
        data: DataStrukKeluar,
        isCashPayment: Boolean = false,
        forcePrivacyMask: Boolean = false
    ): PrintPayloadBatch {
        val text = StrukKeluarFormatter.formatTeks(doc, data, forcePrivacyMask)
        val hw = doc.formatHardware
        val copyCount = hw.jumlahCopy.coerceIn(1, 5)
        val copies = mutableListOf<ByteArray>()

        for (i in 0 until copyCount) {
            val isLastCopy = (i == copyCount - 1)
            val stream = ByteArrayOutputStream()

            // ESC @ (Initialize)
            stream.write(byteArrayOf(0x1B, 0x40))

            // Cash drawer RJ11 pulse (hanya di copy pertama jika tunai & aktif)
            if (i == 0 && hw.cashDrawer.enabled && isCashPayment) {
                stream.write(byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte()))
            }

            // Line spacing (ESC 3 n)
            val spacingDots = (24 + (hw.lineSpacing.coerceIn(0, 4) * 6)).coerceIn(20, 60)
            stream.write(byteArrayOf(0x1B, 0x33, spacingDots.toByte()))

            // Logo bitmap jika tersedia di cache lokal & aktif
            if (doc.media.logoUtama.enabled && doc.media.logoCachePath.isNotBlank()) {
                val logoBytes = loadLogoRasterBytes(
                    path = doc.media.logoCachePath,
                    lebarKertasMm = hw.lebarKertasMm,
                    align = doc.media.logoAlign,
                    dither = doc.media.logoDither.enabled
                )
                if (logoBytes.isNotEmpty()) {
                    stream.write(logoBytes)
                }
            }

            // Teks terformat (set bold sesuai konfigurasi)
            stream.write(alignCommand(PerataanTeksStruk.LEFT))
            stream.write(boldCommand(hw.boldBody))
            stream.write(text.toByteArray(charset))
            stream.write("\n".toByteArray(charset))
            stream.write(boldCommand(false))

            // Feed lines tarikan akhir kertas (ESC d n)
            val feed = hw.feedLines.coerceIn(1, 8)
            stream.write(byteArrayOf(0x1B, 0x64, feed.toByte()))

            // Auto-cut sesuai mode
            if (hw.autoCut.enabled) {
                val shouldCut = when (hw.modeAutoCut) {
                    ModeAutoCut.NONE -> false
                    ModeAutoCut.PER_COPY -> true
                    ModeAutoCut.FINAL_ONLY -> isLastCopy
                }
                if (shouldCut) {
                    // GS V 66 0 (Partial/Full cut)
                    stream.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
                }
            }

            copies.add(stream.toByteArray())
        }

        val metodeLower = data.metodeBayar.lowercase(localeId)
        val effectiveCash = isCashPayment || metodeLower.contains("tunai")
        return PrintPayloadBatch(
            copies = if (effectiveCash && hw.cashDrawer.enabled) copies else copies,
            delayBetweenCopiesMs = hw.jedaAntarCopyMs.coerceIn(0, 5000),
            previewText = text
        )
    }

    private fun alignCommand(align: PerataanTeksStruk): ByteArray {
        val code: Byte = when (align) {
            PerataanTeksStruk.LEFT -> 0x00
            PerataanTeksStruk.CENTER -> 0x01
            PerataanTeksStruk.RIGHT -> 0x02
        }
        return byteArrayOf(0x1B, 0x61, code)
    }

    private fun boldCommand(enabled: Boolean): ByteArray =
        byteArrayOf(0x1B, 0x45, if (enabled) 0x01 else 0x00)

    private fun loadLogoRasterBytes(
        path: String,
        lebarKertasMm: Int,
        align: PerataanTeksStruk,
        dither: Boolean
    ): ByteArray {
        val file = File(path)
        if (!file.exists()) return ByteArray(0)
        val original = BitmapFactory.decodeFile(file.absolutePath) ?: return ByteArray(0)

        val maxDots = if (lebarKertasMm == 80) 576 else 384
        val targetWidth = ((original.width.coerceAtMost(maxDots)) / 8) * 8
        if (targetWidth < 8) return ByteArray(0)
        val ratio = targetWidth.toFloat() / original.width.toFloat()
        val targetHeight = (original.height * ratio).toInt().coerceAtLeast(1)

        val scaled = Bitmap.createScaledBitmap(original, targetWidth, targetHeight, true)
        val mono = toMonochrome(scaled, dither)

        val bytesPerRow = targetWidth / 8
        val xL = (bytesPerRow and 0xFF).toByte()
        val xH = ((bytesPerRow shr 8) and 0xFF).toByte()
        val yL = (targetHeight and 0xFF).toByte()
        val yH = ((targetHeight shr 8) and 0xFF).toByte()

        val out = ByteArrayOutputStream()
        out.write(alignCommand(align))
        out.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00, xL, xH, yL, yH))

        for (y in 0 until targetHeight) {
            for (xByte in 0 until bytesPerRow) {
                var b = 0
                for (bit in 0 until 8) {
                    val px = xByte * 8 + bit
                    if (mono[y * targetWidth + px]) {
                        b = b or (1 shl (7 - bit))
                    }
                }
                out.write(b)
            }
        }
        out.write(alignCommand(PerataanTeksStruk.LEFT))
        return out.toByteArray()
    }

    private fun toMonochrome(bitmap: Bitmap, dither: Boolean): BooleanArray {
        val w = bitmap.width
        val h = bitmap.height
        val lum = FloatArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val c = bitmap.getPixel(x, y)
                val alpha = Color.alpha(c) / 255f
                val gray = (0.299f * Color.red(c) + 0.587f * Color.green(c) + 0.114f * Color.blue(c)) * alpha + (1f - alpha) * 255f
                lum[y * w + x] = gray
            }
        }

        val result = BooleanArray(w * h)
        if (!dither) {
            for (i in lum.indices) result[i] = lum[i] < 140f
            return result
        }

        // Floyd-Steinberg dithering
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val oldVal = lum[idx]
                val isBlack = oldVal < 128f
                result[idx] = isBlack
                val newVal = if (isBlack) 0f else 255f
                val err = oldVal - newVal

                if (x + 1 < w) lum[idx + 1] += err * 7f / 16f
                if (y + 1 < h) {
                    if (x - 1 >= 0) lum[(y + 1) * w + (x - 1)] += err * 3f / 16f
                    lum[(y + 1) * w + x] += err * 5f / 16f
                    if (x + 1 < w) lum[(y + 1) * w + (x + 1)] += err * 1f / 16f
                }
            }
        }
        return result
    }
}
