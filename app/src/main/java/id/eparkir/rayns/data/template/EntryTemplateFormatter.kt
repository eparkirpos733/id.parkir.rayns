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

    fun buildScanPayload(template: EntryTemplate, data: EntryTemplatePrintData): String {
        val baseCode = if (template.showMemberInfo && !data.memberId.isNullOrBlank()) {
            data.memberId
        } else {
            data.ticketNo.ifBlank { "TKT-001" }
        }
        return when (template.qrContentMode) {
            QrContentMode.TICKET_NO -> baseCode
            QrContentMode.PLATE_AND_TIME -> {
                val plate = data.plateNumber.ifBlank { "B 1234 XYZ" }
                val time = data.entryTimeFormatted.ifBlank { "08:00" }
                "$baseCode$SEP_PIPE$plate$SEP_PIPE$time"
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

        val brand = data.brandName.ifBlank { "E-Parkir POS" }
        val address = data.address.ifBlank { "Lokasi Parkir" }
        val ticket = data.ticketNo.ifBlank { "TKT-001" }
        val gate = data.gateName.ifBlank { template.code.ifBlank { "GATE-1" } }
        val operator = data.operatorName.ifBlank { "Operator" }
        val plate = data.plateNumber.ifBlank { "B 1234 XYZ" }
        val vehicle = data.vehicleType.ifBlank { "MOTOR" }
        val entryTime = data.entryTimeFormatted.ifBlank { "08:00" }

        val lblTicket = data.labelTicket.ifBlank { "No. Tiket" }
        val lblGate = data.labelGate.ifBlank { "Gate" }
        val lblOperator = data.labelOperator.ifBlank { "Operator" }
        val lblPlate = data.labelPlate.ifBlank { "Plat" }
        val lblVehicle = data.labelVehicle.ifBlank { "Kendaraan" }
        val lblEntryTime = data.labelEntryTime.ifBlank { "Masuk" }
        val lblMember = data.labelMember.ifBlank { "Member" }
        val lblMemberExp = data.labelMemberExp.ifBlank { "s/d" }

        if (template.compactMode && template.headerAlign == HeaderAlign.LEFT_RIGHT) {
            lines += leftRight(brand, entryTime)
            lines += leftRight("$plate ($vehicle)", ticket)
        } else {
            lines += center(brand)
            if (template.showAddress) lines += center(address)
            lines += center(template.headerTitle)
            if (!template.compactMode) lines += ""

            if (template.showMemberInfo) {
                lines += leftRight(lblMember, data.memberName.orEmpty().ifBlank { data.memberId ?: "MBR-01" })
                if (template.showPlate) lines += leftRight(lblPlate, plate)
                lines += leftRight(lblMemberExp, data.memberExpiredAt.orEmpty().ifBlank { entryTime })
            } else {
                if (template.showTicketNo) lines += leftRight(lblTicket, ticket)
                if (template.showGateOperator) {
                    lines += leftRight(lblGate, gate)
                    lines += leftRight(lblOperator, operator)
                }
                if (template.showPlate) {
                    lines += leftRight(lblPlate, plate)
                    lines += leftRight(lblVehicle, vehicle)
                }
                if (template.showEntryTime) lines += leftRight(lblEntryTime, entryTime)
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
