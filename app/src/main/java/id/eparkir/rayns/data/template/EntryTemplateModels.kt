package id.eparkir.rayns.data.template

import org.json.JSONArray
import org.json.JSONObject

enum class HeaderAlign { LEFT, CENTER, RIGHT, LEFT_RIGHT }
enum class BarcodeFormat { NONE, CODE_128, CODE_39, QR_CODE }
enum class BarcodeSize { SMALL, MEDIUM, LARGE }
enum class QrContentMode { TICKET_NO, PLATE_AND_TIME, URL_CHECKIN }

data class EntryTemplate(
    val id: String,
    val scopeKey: String = "GLOBAL",
    val code: String,
    val name: String,
    val subtitle: String = "",
    val headerTitle: String,
    val headerAlign: HeaderAlign = HeaderAlign.CENTER,
    val paperWidthMm: Int = 58,
    val compactMode: Boolean = false,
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
        action: String = "UPSERT",
        expectedVersion: Int? = null
    ): String = JSONObject().apply {
        put("action", action)
        put("scope_key", scopeKey)
        if (id.isNotBlank()) put("id", id)
        put("code", code)
        put("name", name)
        put("subtitle", subtitle)
        put("header_title", headerTitle)
        put("header_align", headerAlign.name)
        put("paper_width_mm", if (paperWidthMm == 80) 80 else 58)
        put("compact_mode", if (compactMode) 1 else 0)
        put("show_address", if (showAddress) 1 else 0)
        put("show_ticket_no", if (showTicketNo) 1 else 0)
        put("show_gate_operator", if (showGateOperator) 1 else 0)
        put("show_plate", if (showPlate) 1 else 0)
        put("show_vehicle_type", if (showVehicleType) 1 else 0)
        put("show_entry_time", if (showEntryTime) 1 else 0)
        put("show_member_info", if (showMemberInfo) 1 else 0)
        put("barcode_format", barcodeFormat.name)
        put("barcode_size", barcodeSize.name)
        put("qr_content_mode", qrContentMode.name)
        put("barcode_tall", if (barcodeTall) 1 else 0)
        put("footer_lines", JSONArray(footerLines))
        if (expectedVersion != null && expectedVersion > 0) {
            put("expected_version", expectedVersion)
        }
    }.toString()
}

data class EntryTemplateListResponse(
    val scopeKey: String,
    val version: Int,
    val activeId: String?,
    val items: List<EntryTemplate>
)

data class EntryTemplateAuditLog(
    val id: Long,
    val scopeKey: String,
    val templateId: String,
    val version: Int,
    val action: String,
    val changedByName: String,
    val payloadJson: String,
    val createdAt: String
)

class TemplateVersionConflictException(
    val current: EntryTemplate?
) : Exception("VERSION_CONFLICT")
