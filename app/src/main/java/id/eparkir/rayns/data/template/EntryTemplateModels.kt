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
    val version: Int = 1,
    val updatedByName: String = "",
    val updatedAt: String = ""
) {
    fun toJsonPayload(
        action: String? = null,
        expectedVersion: Int? = null
    ): String {
        val obj = JSONObject().apply {
            if (!action.isNullOrBlank()) put(EntryTemplateKeys.K_ACTION, action)
            if (id.isNotBlank()) put(EntryTemplateKeys.K_ID, id)
            put(EntryTemplateKeys.K_SCOPE, scopeKey.ifBlank { EntryTemplateKeys.SCOPE_GLOBAL })
            if (code.isNotBlank()) put(EntryTemplateKeys.K_CODE, code)
            put(EntryTemplateKeys.K_NAME, name)
            put(EntryTemplateKeys.K_SUBTITLE, subtitle)
            put(EntryTemplateKeys.K_HEADER_TITLE, headerTitle)
            put(EntryTemplateKeys.K_HEADER_ALIGN, headerAlign.wireValue)
            put(EntryTemplateKeys.K_PAPER_WIDTH, if (paperWidthMm == EntryTemplateKeys.PAPER_80) 80 else 58)
            put(EntryTemplateKeys.K_COMPACT_MODE, if (compactMode) 1 else 0)
            put("show_logo", if (showLogo) 1 else 0)
            put("logo_url", logoUrl)
            put("logo_file_id", logoFileId)
            put(EntryTemplateKeys.K_SHOW_ADDRESS, if (showAddress) 1 else 0)
            put(EntryTemplateKeys.K_SHOW_TICKET_NO, if (showTicketNo) 1 else 0)
            put(EntryTemplateKeys.K_SHOW_GATE_OP, if (showGateOperator) 1 else 0)
            put(EntryTemplateKeys.K_SHOW_PLATE, if (showPlate) 1 else 0)
            put(EntryTemplateKeys.K_SHOW_VEHICLE, if (showVehicleType) 1 else 0)
            put(EntryTemplateKeys.K_SHOW_ENTRY_TIME, if (showEntryTime) 1 else 0)
            put(EntryTemplateKeys.K_SHOW_MEMBER, if (showMemberInfo) 1 else 0)
            put(EntryTemplateKeys.K_BARCODE_FMT, barcodeFormat.wireValue)
            put(EntryTemplateKeys.K_BARCODE_SIZE, barcodeSize.wireValue)
            put(EntryTemplateKeys.K_QR_MODE, qrContentMode.wireValue)
            put(EntryTemplateKeys.K_BARCODE_TALL, if (barcodeTall) 1 else 0)
            put(EntryTemplateKeys.K_FOOTER_LINES, JSONArray(footerLines))
            put(EntryTemplateKeys.K_EXPECTED_VER, expectedVersion ?: version)
        }
        return obj.toString()
    }
}

data class EntryTemplateListResponse(
    val scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL,
    val version: Int = 0,
    val activeId: String? = null,
    val items: List<EntryTemplate> = emptyList()
)

data class EntryTemplateAuditLog(
    val id: Long = 0L,
    val scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL,
    val templateId: String = "",
    val version: Int = 0,
    val action: String = "",
    val changedByName: String = "",
    val payloadJson: String = "",
    val createdAt: String = ""
)

class TemplateVersionConflictException(
    message: String = EntryTemplateKeys.ERR_VERSION_CONFLICT,
    val current: EntryTemplate? = null
) : Exception(message)
