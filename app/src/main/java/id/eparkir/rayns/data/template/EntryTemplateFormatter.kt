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
    val labelTicket: String = "No. Tiket",
    val labelGate: String = "Gate",
    val labelOperator: String = "Operator",
    val labelPlate: String = "Plat",
    val labelVehicle: String = "Kendaraan",
    val labelEntryTime: String = "Masuk",
    val labelMember: String = "Member",
    val labelMemberExp: String = "s/d",
    val memberId: String? = null,
    val memberName: String? = null,
    val memberExpiredAt: String? = null,
    val checkInBaseUrl: String = ""
)

object EntryTemplateFormatter {
    private const val BAR_PATTERN = "|| |||| | ||| || ||"
    private const val SEP_PIPE = "|"
    private const val SEP_SLASH = "/"
    private const val MAX_TICKET_LENGTH = 12

    private fun normalizeTicketCode(raw: String): String {
        return raw.uppercase()
            .replace(Regex("[^A-Z0-9-]"), "")
            .take(MAX_TICKET_LENGTH)
    }

    fun buildScanPayload(template: EntryTemplate, data: EntryTemplatePrintData): String {
        val baseCode = if (template.showMemberInfo && !data.memberId.isNullOrBlank()) {
            normalizeTicketCode(data.memberId)
        } else {
            normalizeTicketCode(data.ticketNo)
        }
        return when (template.qrContentMode) {
            QrContentMode.TICKET_NO -> baseCode
            QrContentMode.PLATE_AND_TIME -> {
                val plate = data.plateNumber.trim().ifBlank { "B 1234 XYZ" }
                val time = data.entryTimeFormatted.trim().ifBlank { "08:00" }
                if (baseCode.isBlank()) "$plate$SEP_PIPE$time" else "$baseCode$SEP_PIPE$plate$SEP_PIPE$time"
            }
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

        val brand = data.brandName.trim()
        val address = data.address.trim()
        val ticket = normalizeTicketCode(data.ticketNo)
        val gate = data.gateName.trim().ifBlank { template.code.trim() }
        val operator = data.operatorName.trim()
        val plate = data.plateNumber.trim().ifBlank { "B 1234 XYZ" }
        val vehicle = data.vehicleType.trim().ifBlank { "MOTOR" }
        val entryTime = data.entryTimeFormatted.trim().ifBlank { "08:00" }

        val lblTicket = data.labelTicket.trim().ifBlank { "No. Tiket" }
        val lblGate = data.labelGate.trim().ifBlank { "Gate" }
        val lblOperator = data.labelOperator.trim().ifBlank { "Operator" }
        val lblPlate = data.labelPlate.trim().ifBlank { "Plat" }
        val lblVehicle = data.labelVehicle.trim().ifBlank { "Kendaraan" }
        val lblEntryTime = data.labelEntryTime.trim().ifBlank { "Masuk" }
        val lblMember = data.labelMember.trim().ifBlank { "Member" }
        val lblMemberExp = data.labelMemberExp.trim().ifBlank { "s/d" }

        if (template.compactMode && template.headerAlign == HeaderAlign.LEFT_RIGHT) {
            if (brand.isNotBlank()) lines += leftRight(brand, entryTime)
            if (ticket.isNotBlank()) {
                lines += leftRight("$plate ($vehicle)", ticket)
            } else {
                lines += leftRight(plate, vehicle)
            }
        } else {
            if (brand.isNotBlank()) lines += center(brand)
            if (template.showAddress && address.isNotBlank()) lines += center(address)
            if (template.headerTitle.isNotBlank()) lines += center(template.headerTitle)
            if (!template.compactMode && (brand.isNotBlank() || template.headerTitle.isNotBlank())) {
                lines += ""
            }

            if (template.showMemberInfo) {
                lines += leftRight(lblMember, data.memberName.orEmpty().ifBlank { data.memberId ?: "MBR-01" })
                if (template.showPlate) lines += leftRight(lblPlate, plate)
                lines += leftRight(lblMemberExp, data.memberExpiredAt.orEmpty().ifBlank { entryTime })
            } else {
                if (template.showTicketNo && ticket.isNotBlank()) lines += leftRight(lblTicket, ticket)
                if (template.showGateOperator) {
                    if (gate.isNotBlank()) lines += leftRight(lblGate, gate)
                    if (operator.isNotBlank()) lines += leftRight(lblOperator, operator)
                }
                if (template.showPlate) {
                    lines += leftRight(lblPlate, plate)
                    lines += leftRight(lblVehicle, vehicle)
                }
                if (template.showEntryTime) lines += leftRight(lblEntryTime, entryTime)
            }
        }

        if (template.barcodeFormat != BarcodeFormat.NONE && template.barcodeFormat != BarcodeFormat.QR_CODE) {
            val payload = buildScanPayload(template, data)
            if (payload.isNotBlank()) {
                lines += ""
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
