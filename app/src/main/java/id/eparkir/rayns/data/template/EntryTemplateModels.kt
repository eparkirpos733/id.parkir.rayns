package id.eparkir.rayns.data.template

import org.json.JSONArray
import org.json.JSONObject

enum class HeaderAlign { LEFT, CENTER, RIGHT, LEFT_RIGHT }
enum class BarcodeFormat { NONE, CODE_128, CODE_39, QR_CODE }
enum class BarcodeSize { SMALL, MEDIUM, LARGE }
enum class QrContentMode { TICKET_NO, PLATE_AND_TIME, URL_CHECKIN }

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
        action: String = EntryTemplateKeys.ACTION_UPSERT,
        expectedVersion: Int? = null
    ): String = JSONObject().apply {
        put(EntryTemplateKeys.K_ACTION, action)
        put(EntryTemplateKeys.K_SCOPE, scopeKey)
        if (id.isNotBlank()) put(EntryTemplateKeys.K_ID, id)
        put(EntryTemplateKeys.K_CODE, code)
        put(EntryTemplateKeys.K_NAME, name)
        put(EntryTemplateKeys.K_SUBTITLE, subtitle)
        put(EntryTemplateKeys.K_HEADER_TITLE, headerTitle)
        put(EntryTemplateKeys.K_HEADER_ALIGN, headerAlign.name)
        put(
            EntryTemplateKeys.K_PAPER_WIDTH,
            if (paperWidthMm == EntryTemplateKeys.PAPER_80) EntryTemplateKeys.PAPER_80 else EntryTemplateKeys.PAPER_58
        )
        put(EntryTemplateKeys.K_COMPACT_MODE, if (compactMode) 1 else 0)
        put(EntryTemplateKeys.K_SHOW_ADDRESS, if (showAddress) 1 else 0)
        put(EntryTemplateKeys.K_SHOW_TICKET_NO, if (showTicketNo) 1 else 0)
        put(EntryTemplateKeys.K_SHOW_GATE_OP, if (showGateOperator) 1 else 0)
        put(EntryTemplateKeys.K_SHOW_PLATE, if (showPlate) 1 else 0)
        put(EntryTemplateKeys.K_SHOW_VEHICLE, if (showVehicleType) 1 else 0)
        put(EntryTemplateKeys.K_SHOW_ENTRY_TIME, if (showEntryTime) 1 else 0)
        put(EntryTemplateKeys.K_SHOW_MEMBER, if (showMemberInfo) 1 else 0)
        put(EntryTemplateKeys.K_BARCODE_FMT, barcodeFormat.name)
        put(EntryTemplateKeys.K_BARCODE_SIZE, barcodeSize.name)
        put(EntryTemplateKeys.K_QR_MODE, qrContentMode.name)
        put(EntryTemplateKeys.K_BARCODE_TALL, if (barcodeTall) 1 else 0)
        put(EntryTemplateKeys.K_FOOTER_LINES, JSONArray(footerLines))
        if (expectedVersion != null && expectedVersion > 0) {
            put(EntryTemplateKeys.K_EXPECTED_VER, expectedVersion)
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
) : Exception(EntryTemplateKeys.ERR_VERSION_CONFLICT)
