package id.eparkir.rayns.data.template

import java.net.URLEncoder

data class EntryTemplatePrintData(
    val brandName: String,
    val address: String,
    val ticketNo: String,
    val gateName: String,
    val operatorName: String,
    val plateNumber: String,
    val vehicleType: String,
    val entryTimeFormatted: String,
    val memberId: String? = null,
    val memberName: String? = null,
    val memberExpiredAt: String? = null,
    val checkInBaseUrl: String = ""
)

object EntryTemplateFormatter {
    private const val BAR_PATTERN = "|| |||| | ||| || ||"
    private const val SEP_PIPE = "|"
    private const val SEP_SLASH = "/"

    fun buildScanPayload(template: EntryTemplate, data: EntryTemplatePrintData): String {
        val baseCode = if (template.showMemberInfo && !data.memberId.isNullOrBlank()) {
            data.memberId
        } else {
            data.ticketNo
        }
        return when (template.qrContentMode) {
            QrContentMode.TICKET_NO -> baseCode
            QrContentMode.PLATE_AND_TIME -> "$baseCode$SEP_PIPE${data.plateNumber}$SEP_PIPE${data.entryTimeFormatted}"
            QrContentMode.URL_CHECKIN -> {
                val enc = URLEncoder.encode(baseCode, EntryTemplateKeys.CHARSET)
                "${data.checkInBaseUrl.trimEnd('/')}$SEP_SLASH$enc"
            }
        }
    }

    fun renderPreviewText(
        template: EntryTemplate,
        data: EntryTemplatePrintData
    ): String {
        val cols = if (template.paperWidthMm == EntryTemplateKeys.PAPER_80) {
            EntryTemplateKeys.COLS_80
        } else {
            EntryTemplateKeys.COLS_58
        }
        val lines = mutableListOf<String>()

        fun center(text: String): String {
            val t = text.take(cols)
            val pad = ((cols - t.length) / 2).coerceAtLeast(0)
            return " ".repeat(pad) + t
        }

        fun leftRight(left: String, right: String): String {
            val r = right.take(cols)
            val maxL = (cols - r.length - 1).coerceAtLeast(0)
            val l = left.take(maxL)
            val spaces = (cols - l.length - r.length).coerceAtLeast(1)
            return l + " ".repeat(spaces) + r
        }

        if (template.compactMode && template.headerAlign == HeaderAlign.LEFT_RIGHT) {
            lines += leftRight(data.brandName, data.entryTimeFormatted)
            lines += leftRight("${data.plateNumber} (${data.vehicleType})", data.ticketNo)
        } else {
            lines += center(data.brandName)
            if (template.showAddress) lines += center(data.address)
            lines += center(template.headerTitle)
            if (!template.compactMode) lines += ""

            if (template.showMemberInfo) {
                data.memberId?.let { lines += leftRight(it, data.memberName.orEmpty()) }
                if (template.showPlate) lines += leftRight(data.plateNumber, data.vehicleType)
                data.memberExpiredAt?.let { lines += leftRight(it, data.entryTimeFormatted) }
            } else {
                if (template.showTicketNo) lines += leftRight(data.ticketNo, template.code)
                if (template.showGateOperator) lines += leftRight(data.gateName, data.operatorName)
                if (template.showPlate) lines += leftRight(data.plateNumber, data.vehicleType)
                if (template.showEntryTime) lines += leftRight(template.code, data.entryTimeFormatted)
            }
        }

        if (template.barcodeFormat != BarcodeFormat.NONE) {
            val payload = buildScanPayload(template, data)
            lines += ""
            if (template.barcodeFormat == BarcodeFormat.QR_CODE) {
                lines += center(template.barcodeSize.name)
                lines += center(payload.take(cols))
            } else {
                val repeatCount = if (template.barcodeTall || template.barcodeSize == BarcodeSize.LARGE) 2 else 1
                repeat(repeatCount) { lines += center(BAR_PATTERN) }
                lines += center(payload.take(cols))
            }
        }

        if (template.footerLines.isNotEmpty()) {
            lines += ""
            template.footerLines.forEach { lines += center(it) }
        }

        return lines.joinToString("\n")
    }
}
