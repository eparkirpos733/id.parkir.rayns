package id.eparkir.rayns.data.template

object EntryTemplateKeys {
    const val SCOPE_GLOBAL = "GLOBAL"
    const val SOURCE = "eparkir-android-entry-templates"
    const val CHARSET = "UTF-8"
    const val CONTENT_TYPE_JSON = "application/json; charset=utf-8"

    const val ACTION_UPSERT = "UPSERT"
    const val ACTION_CREATE = "CREATE"
    const val ACTION_UPDATE = "UPDATE"
    const val ACTION_ACTIVATE = "ACTIVATE"
    const val ACTION_RESET = "RESET"
    const val ACTION_DELETE = "DELETE"

    const val ERR_VERSION_CONFLICT = "VERSION_CONFLICT"
    const val HTTP_CONFLICT = 409

    const val Q_SCOPE = "scope_key"
    const val Q_INCLUDE_HIDDEN = "include_hidden"
    const val Q_LIMIT = "limit"

    const val K_OK = "ok"
    const val K_ERROR = "error"
    const val K_SCOPE = "scope_key"
    const val K_VERSION = "version"
    const val K_ACTIVE_ID = "active_id"
    const val K_ITEMS = "items"
    const val K_ITEM = "item"
    const val K_CURRENT = "current"

    const val K_ID = "id"
    const val K_ACTION = "action"
    const val K_CODE = "code"
    const val K_NAME = "name"
    const val K_SUBTITLE = "subtitle"
    const val K_HEADER_TITLE = "header_title"
    const val K_HEADER_ALIGN = "header_align"
    const val K_PAPER_WIDTH = "paper_width_mm"
    const val K_COMPACT_MODE = "compact_mode"
    const val K_SHOW_ADDRESS = "show_address"
    const val K_SHOW_TICKET_NO = "show_ticket_no"
    const val K_SHOW_GATE_OP = "show_gate_operator"
    const val K_SHOW_PLATE = "show_plate"
    const val K_SHOW_VEHICLE = "show_vehicle_type"
    const val K_SHOW_ENTRY_TIME = "show_entry_time"
    const val K_SHOW_MEMBER = "show_member_info"
    const val K_BARCODE_FMT = "barcode_format"
    const val K_BARCODE_SIZE = "barcode_size"
    const val K_QR_MODE = "qr_content_mode"
    const val K_BARCODE_TALL = "barcode_tall"
    const val K_FOOTER_JSON = "footer_lines_json"
    const val K_FOOTER_LINES = "footer_lines"
    const val K_EXPECTED_VER = "expected_version"
    const val K_IS_SYSTEM = "is_system"
    const val K_IS_ACTIVE = "is_active"
    const val K_IS_HIDDEN = "is_hidden"
    const val K_UPDATED_BY = "updated_by_name"
    const val K_UPDATED_AT = "updated_at"

    const val K_LOG_ID = "id"
    const val K_LOG_TEMPLATE_ID = "template_id"
    const val K_LOG_ACTION = "action"
    const val K_LOG_BY = "changed_by_name"
    const val K_LOG_PAYLOAD = "payload_json"
    const val K_LOG_CREATED = "created_at"

    const val PAPER_58 = 58
    const val PAPER_80 = 80
    const val COLS_58 = 32
    const val COLS_80 = 48
    const val EMPTY_ARRAY = "[]"
    const val EMPTY_OBJECT = "{}"
}
