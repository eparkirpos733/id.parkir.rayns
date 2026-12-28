package id.eparkir.rayns.ui.printer

import java.io.ByteArrayOutputStream
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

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
    private val FEED_3 = byteArrayOf(0x1B, 0x64, 0x03)
    private val PARTIAL_CUT = byteArrayOf(0x1D, 0x56, 0x42, 0x00)
    private val LINE_BREAK = byteArrayOf(0x0A)

    private val PRINTER_CHARSET: Charset = runCatching { Charset.forName("CP437") }
        .getOrElse { Charsets.US_ASCII }

    fun columnsForWidth(paperWidthMm: Int): Int =
        if (paperWidthMm == 58) 32 else 48

    fun buildTestPrint(
        config: PrinterConfig,
        modeLabel: String = config.mode.name,
        testModeLabel: String = config.testPrintMode.name,
        timestampMs: Long = System.currentTimeMillis()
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
        out.write(ALIGN_CENTER)
        out.write(BOLD_ON)
        out.write(encode(lines.first()))
        out.write(LINE_BREAK)
        out.write(BOLD_OFF)

        out.write(ALIGN_LEFT)
        for (i in 1 until lines.size) {
            out.write(encode(lines[i]))
            out.write(LINE_BREAK)
        }

        out.write(FEED_3)
        if (config.autoCut) {
            out.write(PARTIAL_CUT)
        }

        return EscPosPayload(
            bytes = out.toByteArray(),
            previewText = previewText
        )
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

    private fun sanitizeAscii(raw: String): String =
        raw.trim()
            .replace(Regex("[^\\x20-\\x7E]"), " ")
            .replace(Regex("\\s+"), " ")

    private fun encode(line: String): ByteArray =
        line.toByteArray(PRINTER_CHARSET)
}
