package id.eparkir.rayns.ui.printer

import android.graphics.Bitmap
import android.graphics.Color
import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class PrintColorMode(val wireValue: String) {
    AUTO("AUTO"),
    BLACK("BLACK"),
    SECONDARY_COLOR("SECONDARY_COLOR");

    companion object {
        fun fromWire(raw: String?): PrintColorMode =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: AUTO
    }
}

data class EscPosPayload(
    val bytes: ByteArray,
    val previewText: String
)

object EscPosBuilder {

    private val ESC_INIT = byteArrayOf(0x1B, 0x40)
    private val ALIGN_LEFT = byteArrayOf(0x1B, 0x61, 0x00)
    private val ALIGN_CENTER = byteArrayOf(0x1B, 0x61, 0x01)
    private val BOLD_ON = byteArrayOf(0x1B, 0x45, 0x01)
    private val BOLD_OFF = byteArrayOf(0x1B, 0x45, 0x00)
    private val COLOR_BLACK = byteArrayOf(0x1B, 0x72, 0x00)
    private val COLOR_SECONDARY = byteArrayOf(0x1B, 0x72, 0x01)
    private val FEED_3 = byteArrayOf(0x1B, 0x64, 0x03)
    private val FEED_TEAR = byteArrayOf(0x1B, 0x64, 0x06)
    private val PARTIAL_CUT = byteArrayOf(0x1D, 0x56, 0x42, 0x00)
    private val LINE_BREAK = byteArrayOf(0x0A)

    private val PRINTER_CHARSET: Charset = runCatching { Charset.forName("CP437") }
        .getOrElse { Charsets.US_ASCII }

    fun columnsForWidth(paperWidthMm: Int): Int =
        if (paperWidthMm == 58) 32 else 48

    fun maxRasterWidthPx(paperWidthMm: Int): Int =
        if (paperWidthMm == 58) 384 else 576

    fun buildTestPrint(
        config: PrinterConfig,
        modeLabel: String = config.mode.name,
        testModeLabel: String = config.testPrintMode.name,
        timestampMs: Long = System.currentTimeMillis(),
        colorMode: PrintColorMode = PrintColorMode.AUTO
    ): EscPosPayload {
        val cols = columnsForWidth(config.paperWidthMm)
        val divider = "-".repeat(cols)
        val timeFormatted = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
            .format(Date(timestampMs))

        val targetSummary = when (config.mode) {
            PrinterConnectionMode.LAN ->
                if (config.targetAddress.isNotBlank()) "${config.targetAddress}:${config.lanPort}" else "-"
            PrinterConnectionMode.BLUETOOTH,
            PrinterConnectionMode.USB ->
                config.targetAddress.ifBlank { config.deviceName.ifBlank { "-" } }
        }

        val lines = buildList {
            add(center("E-PARKIR POS", cols))
            if (config.posLabel.isNotBlank()) {
                add(center(sanitizeAscii(config.posLabel), cols))
            }
            add(divider)
            add(row("OPR", sanitizeAscii(config.operatorDisplayName), cols))
            add(row("MODE", sanitizeAscii(modeLabel), cols))
            add(row("TEST", sanitizeAscii(testModeLabel), cols))
            add(row("COLOR", colorMode.wireValue, cols))
            add(row("WIDTH", "${config.paperWidthMm}mm (${cols}c)", cols))
            add(row("TARGET", sanitizeAscii(targetSummary), cols))

            if (config.testPrintMode == TestPrintMode.LENGKAP) {
                add(divider)
                add(row("DEVICE", sanitizeAscii(config.deviceName.ifBlank { "-" }), cols))
                add(row("CUT", if (config.autoCut) "AUTO" else "OFF", cols))
                add(row("TIME", timeFormatted, cols))
                add(divider)
                add(center("0123456789ABCDEF", cols))
            }
        }

        val previewText = lines.joinToString("\n")
        val out = ByteArrayOutputStream()

        out.write(ESC_INIT)
        out.write(LINE_BREAK)
        applyColorCommand(out, colorMode, isHeaderOrLogo = true)
        out.write(ALIGN_CENTER)
        out.write(BOLD_ON)
        out.write(encode(lines.first().trim()))
        out.write(LINE_BREAK)
        out.write(BOLD_OFF)

        applyColorCommand(out, colorMode, isHeaderOrLogo = false)
        out.write(ALIGN_LEFT)
        for (i in 1 until lines.size) {
            out.write(encode(sanitizeLinePreserveColumns(lines[i])))
            out.write(LINE_BREAK)
        }

        out.write(COLOR_BLACK)
        out.write(FEED_TEAR)
        if (config.autoCut) {
            out.write(PARTIAL_CUT)
        }

        return EscPosPayload(
            bytes = out.toByteArray(),
            previewText = previewText
        )
    }

    fun buildTemplatePrint(
        paperWidthMm: Int,
        autoCut: Boolean,
        previewText: String,
        logoBitmap: Bitmap? = null,
        qrBitmap: Bitmap? = null,
        qrCaption: String = "",
        colorMode: PrintColorMode = PrintColorMode.AUTO
    ): EscPosPayload {
        val cols = columnsForWidth(paperWidthMm)
        val out = ByteArrayOutputStream()
        val maxPx = maxRasterWidthPx(paperWidthMm)

        out.write(ESC_INIT)
        out.write(LINE_BREAK)
        out.write(COLOR_BLACK)

        if (logoBitmap != null && !logoBitmap.isRecycled) {
            val maxLogoPx = (maxPx * 0.65f).toInt().coerceAtLeast(96)
            val rasterLogo = bitmapToGsVRaster(logoBitmap, maxLogoPx, threshold = 175)
            if (rasterLogo.isNotEmpty()) {
                applyColorCommand(out, colorMode, isHeaderOrLogo = true)
                out.write(ALIGN_CENTER)
                out.write(rasterLogo)
                out.write(LINE_BREAK)
                out.write(COLOR_BLACK)
            }
        }

        if (previewText.isNotBlank()) {
            val rawLines = previewText.lines()
                .dropLastWhile { it.isBlank() }
            var seenBody = false
            rawLines.forEachIndexed { idx, line ->
                val clean = sanitizeLinePreserveColumns(line)
                val trimmed = clean.trim()
                if (trimmed.isEmpty()) {
                    // Cegah baris kosong berlebih sebelum QR/footer
                    val nextNonBlank = rawLines.drop(idx + 1).firstOrNull { it.isNotBlank() }?.trim().orEmpty()
                    if (nextNonBlank.isNotEmpty() && !nextNonBlank.startsWith("catatan", ignoreCase = true)) {
                        out.write(ALIGN_LEFT)
                        out.write(LINE_BREAK)
                    }
                    seenBody = true
                    return@forEachIndexed
                }

                val isTwoColumnRow = Regex("^.+\\s{2,}.+$").matches(clean)
                val isHeaderBlock = !seenBody && !isTwoColumnRow && idx < 4

                if (isHeaderBlock) {
                    applyColorCommand(out, colorMode, isHeaderOrLogo = true)
                    out.write(ALIGN_CENTER)
                    if (idx == 0) out.write(BOLD_ON)
                    out.write(encode(trimmed.take(cols)))
                    if (idx == 0) out.write(BOLD_OFF)
                    out.write(LINE_BREAK)
                    out.write(COLOR_BLACK)
                } else {
                    seenBody = true
                    out.write(COLOR_BLACK)
                    out.write(ALIGN_LEFT)
                    out.write(encode(clean.take(cols)))
                    out.write(LINE_BREAK)
                }
            }
        }

        if (qrBitmap != null && !qrBitmap.isRecycled) {
            val maxQrPx = (maxPx * 0.55f).toInt().coerceAtLeast(128)
            val rasterQr = bitmapToGsVRaster(qrBitmap, maxQrPx, threshold = 140)
            if (rasterQr.isNotEmpty()) {
                out.write(COLOR_BLACK)
                out.write(ALIGN_CENTER)
                out.write(rasterQr)
                out.write(LINE_BREAK)
            }
        }

        out.write(COLOR_BLACK)
        out.write(ALIGN_LEFT)
        out.write(FEED_TEAR)
        if (autoCut) {
            out.write(FEED_3)
            out.write(PARTIAL_CUT)
        }

        return EscPosPayload(
            bytes = out.toByteArray(),
            previewText = previewText
        )
    }

    fun bitmapToGsVRaster(
        source: Bitmap,
        maxWidthPx: Int = 384,
        threshold: Int = 160
    ): ByteArray {
        if (source.isRecycled || source.width <= 0 || source.height <= 0) return ByteArray(0)

        val targetW = minOf(source.width, maxWidthPx).coerceAtLeast(8)
        val scale = targetW.toFloat() / source.width.toFloat()
        val targetH = max(8, (source.height * scale).toInt())

        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, true)
        val widthBytes = (targetW + 7) / 8
        val raster = ByteArray(widthBytes * targetH)
        val pixels = IntArray(targetW * targetH)
        scaled.getPixels(pixels, 0, targetW, 0, 0, targetW, targetH)

        for (y in 0 until targetH) {
            val rowOffset = y * targetW
            val outOffset = y * widthBytes
            for (x in 0 until targetW) {
                val color = pixels[rowOffset + x]
                val alpha = Color.alpha(color)
                if (alpha < 64) continue
                val lum = 0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)
                if (lum < threshold) {
                    val byteIdx = outOffset + (x / 8)
                    val bitMask = 0x80 ushr (x % 8)
                    raster[byteIdx] = (raster[byteIdx].toInt() or bitMask).toByte()
                }
            }
        }

        if (scaled !== source) {
            scaled.recycle()
        }

        val xL = (widthBytes and 0xFF).toByte()
        val xH = ((widthBytes ushr 8) and 0xFF).toByte()
        val yL = (targetH and 0xFF).toByte()
        val yH = ((targetH ushr 8) and 0xFF).toByte()

        val out = ByteArrayOutputStream(8 + raster.size)
        out.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00, xL, xH, yL, yH))
        out.write(raster)
        return out.toByteArray()
    }

    private fun applyColorCommand(
        out: ByteArrayOutputStream,
        colorMode: PrintColorMode,
        isHeaderOrLogo: Boolean
    ) {
        when (colorMode) {
            PrintColorMode.BLACK -> out.write(COLOR_BLACK)
            PrintColorMode.SECONDARY_COLOR -> out.write(if (isHeaderOrLogo) COLOR_SECONDARY else COLOR_BLACK)
            PrintColorMode.AUTO -> out.write(COLOR_BLACK)
        }
    }

    private fun center(text: String, cols: Int): String {
        val clean = text.take(cols)
        if (clean.length >= cols) return clean
        val pad = (cols - clean.length) / 2
        return " ".repeat(pad) + clean
    }

    private fun row(key: String, value: String, cols: Int): String {
        val left = "$key: "
        val avail = (cols - left.length).coerceAtLeast(1)
        return left + value.take(avail)
    }

    private fun sanitizeLinePreserveColumns(raw: String): String =
        raw.replace(Regex("[^\\x20-\\x7E]"), " ")

    private fun sanitizeAscii(raw: String): String =
        raw.trim()
            .replace(Regex("[^\\x20-\\x7E]"), " ")
            .replace(Regex("\\s+"), " ")

    private fun encode(line: String): ByteArray =
        line.toByteArray(PRINTER_CHARSET)
}
