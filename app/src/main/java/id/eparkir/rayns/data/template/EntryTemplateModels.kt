package id.eparkir.rayns.data.template

import org.json.JSONArray
import org.json.JSONObject

enum class HeaderAlign(val wireValue: String) {
    LEFT("LEFT"),
    CENTER("CENTER"),
    RIGHT("RIGHT"),
    LEFT_RIGHT("LEFT_RIGHT");

    companion object {
        fun fromWire(raw: String?): HeaderAlign =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: CENTER
    }
}

enum class BarcodeFormat(val wireValue: String) {
    NONE("NONE"),
    CODE_128("CODE_128"),
    CODE_39("CODE_39"),
    QR_CODE("QR_CODE");

    companion object {
        fun fromWire(raw: String?): BarcodeFormat =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: CODE_128
    }
}

enum class BarcodeSize(val wireValue: String) {
    SMALL("SMALL"),
    MEDIUM("MEDIUM"),
    LARGE("LARGE");

    companion object {
        fun fromWire(raw: String?): BarcodeSize =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class QrContentMode(val wireValue: String) {
    TICKET_NO("TICKET_NO"),
    PLATE_AND_TIME("PLATE_AND_TIME"),
    URL_CHECKIN("URL_CHECKIN");

    companion object {
        fun fromWire(raw: String?): QrContentMode =
            entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: TICKET_NO
    }
}

object EntryTemplateKeys {
    const val SCOPE_GLOBAL = "GLOBAL"
    const val PAPER_58 = 58
    const val PAPER_80 = 80
}

data class EntryTemplate(
    val id: String,
    val scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL,
    val code: String,
    val name: String,
    val subtitle: String = "",
    val headerTitle: String,
    val headerAlign: HeaderAlign = HeaderAlign.CENTER,
    val paperWidthMm: Int = EntryTemplateKeys.PAPER_58,
    val compactMode: Boolean = false,
    val showLogo: Boolean = false,
    val logoUrl: String = "",
    val logoFileId: String = "",
    val showAddress: Boolean = false,
    val showTicketNo: Boolean = true,
    val showGateOperator: Boolean = false,
    val showPlate: Boolean = true,
    val showVehicleType: Boolean = true,
    val showEntryTime: Boolean = true,
    val showMemberInfo: Boolean = false,
    val barcodeFormat: BarcodeFormat = BarcodeFormat.CODE_128,
    val barcodeSize: BarcodeSize = BarcodeSize.MEDIUM,
    val qrContentMode: QrContentMode = QrContentMode.TICKET_NO,
    val barcodeTall: Boolean = false,
    val footerLines: List<String> = emptyList(),
    val isSystem: Boolean = false,
    val isActive: Boolean = false,
    val isHidden: Boolean = false,
    val version: Int = 1
) {
    fun toJsonPayload(): String {
        val obj = JSONObject().apply {
            if (id.isNotBlank()) put("id", id)
            put("scope_key", scopeKey.ifBlank { EntryTemplateKeys.SCOPE_GLOBAL })
            if (code.isNotBlank()) put("code", code)
            put("name", name)
            put("subtitle", subtitle)
            put("header_title", headerTitle)
            put("header_align", headerAlign.wireValue)
            put("paper_width_mm", if (paperWidthMm == EntryTemplateKeys.PAPER_80) 80 else 58)
            put("compact_mode", if (compactMode) 1 else 0)
            put("show_logo", if (showLogo) 1 else 0)
            put("logo_url", logoUrl)
            put("logo_file_id", logoFileId)
            put("show_address", if (showAddress) 1 else 0)
            put("show_ticket_no", if (showTicketNo) 1 else 0)
            put("show_gate_operator", if (showGateOperator) 1 else 0)
            put("show_plate", if (showPlate) 1 else 0)
            put("show_vehicle_type", if (showVehicleType) 1 else 0)
            put("show_entry_time", if (showEntryTime) 1 else 0)
            put("show_member_info", if (showMemberInfo) 1 else 0)
            put("barcode_format", barcodeFormat.wireValue)
            put("barcode_size", barcodeSize.wireValue)
            put("qr_content_mode", qrContentMode.wireValue)
            put("barcode_tall", if (barcodeTall) 1 else 0)
            put("footer_lines", JSONArray(footerLines))
            put("expected_version", version)
        }
        return obj.toString()
    }
}
