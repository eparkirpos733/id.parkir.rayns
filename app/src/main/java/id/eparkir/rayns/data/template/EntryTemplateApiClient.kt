package id.eparkir.rayns.data.template

import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class EntryTemplateApiClient(
    private val baseUrl: String = WorkerApiConfig.BASE_URL,
    private val sessionStore: AuthSessionStore
) {
    private fun activeToken(): String? {
        if (sessionStore.isTokenExpired()) return null
        return sessionStore.getToken().trim().ifBlank { null }
    }

    private fun openConn(pathWithQuery: String, method: String): HttpURLConnection {
        val urlStr = WorkerApiConfig.endpoint(pathWithQuery, baseUrl)
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 15_000
            readTimeout = 20_000
        }
        val token = activeToken()
        WorkerApiAuth.applyHeaders(
            conn = conn,
            includeJsonContentType = method == "POST",
            source = "eparkir-android-entry-templates",
            bearerToken = token,
            sessionToken = token
        )
        return conn
    }

    private fun readBody(conn: HttpURLConnection): String {
        val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }

    suspend fun listTemplates(
        scopeKey: String = "GLOBAL",
        includeHidden: Boolean = false
    ): EntryTemplateListResponse = withContext(Dispatchers.IO) {
        val qScope = URLEncoder.encode(scopeKey, "UTF-8")
        val hidden = if (includeHidden) "1" else "0"
        val path = "${WorkerApiConfig.ENTRY_TEMPLATES_PATH}?scope_key=$qScope&include_hidden=$hidden"
        val conn = openConn(path, "GET")
        try {
            val raw = readBody(conn)
            val json = JSONObject(raw.ifBlank { "{}" })
            if (conn.responseCode !in 200..299 || !json.optBoolean("ok", false)) {
                error(json.optString("error", "Gagal memuat template (HTTP ${conn.responseCode})"))
            }
            val arr = json.optJSONArray("items") ?: JSONArray()
            val items = (0 until arr.length()).map { EntryTemplateApiClientParser.parse(arr.getJSONObject(it)) }
            EntryTemplateListResponse(
                scopeKey = json.optString("scope_key", scopeKey),
                version = json.optInt("version", 0),
                activeId = json.optString("active_id").takeIf { it.isNotBlank() },
                items = items
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun getActiveTemplate(scopeKey: String = "GLOBAL"): EntryTemplate? =
        withContext(Dispatchers.IO) {
            val qScope = URLEncoder.encode(scopeKey, "UTF-8")
            val path = "${WorkerApiConfig.ENTRY_TEMPLATES_ACTIVE_PATH}?scope_key=$qScope"
            val conn = openConn(path, "GET")
            try {
                val raw = readBody(conn)
                val json = JSONObject(raw.ifBlank { "{}" })
                if (conn.responseCode !in 200..299 || !json.optBoolean("ok", false)) {
                    error(json.optString("error", "Gagal memuat template aktif"))
                }
                val itemObj = json.optJSONObject("item") ?: return@withContext null
                EntryTemplateApiClientParser.parse(itemObj)
            } finally {
                conn.disconnect()
            }
        }

    suspend fun listAuditLogs(scopeKey: String = "GLOBAL", limit: Int = 25): List<EntryTemplateAuditLog> =
        withContext(Dispatchers.IO) {
            val qScope = URLEncoder.encode(scopeKey, "UTF-8")
            val path = "${WorkerApiConfig.ENTRY_TEMPLATES_AUDIT_PATH}?scope_key=$qScope&limit=$limit"
            val conn = openConn(path, "GET")
            try {
                val raw = readBody(conn)
                val json = JSONObject(raw.ifBlank { "{}" })
                if (conn.responseCode !in 200..299 || !json.optBoolean("ok", false)) {
                    error(json.optString("error", "Gagal memuat audit log template"))
                }
                val arr = json.optJSONArray("items") ?: JSONArray()
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    EntryTemplateAuditLog(
                        id = o.optLong("id", 0L),
                        scopeKey = o.optString("scope_key", scopeKey),
                        templateId = o.optString("template_id", ""),
                        version = o.optInt("version", 1),
                        action = o.optString("action", ""),
                        changedByName = o.optString("changed_by_name", ""),
                        payloadJson = o.optString("payload_json", "{}"),
                        createdAt = o.optString("created_at", "")
                    )
                }
            } finally {
                conn.disconnect()
            }
        }

    suspend fun postTemplateAction(payloadJson: String): EntryTemplate? =
        withContext(Dispatchers.IO) {
            val conn = openConn(WorkerApiConfig.ENTRY_TEMPLATES_PATH, "POST")
            conn.doOutput = true
            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use {
                    it.write(payloadJson)
                    it.flush()
                }
                val raw = readBody(conn)
                val json = JSONObject(raw.ifBlank { "{}" })
                val errMsg = json.optString("error", "")

                if (conn.responseCode == 409 && errMsg == "VERSION_CONFLICT") {
                    val cur = json.optJSONObject("current")?.let { EntryTemplateApiClientParser.parse(it) }
                    throw TemplateVersionConflictException(cur)
                }
                if (conn.responseCode !in 200..299 || !json.optBoolean("ok", false)) {
                    error(errMsg.ifBlank { "Operasi template gagal (HTTP ${conn.responseCode})" })
                }
                json.optJSONObject("item")?.let { EntryTemplateApiClientParser.parse(it) }
            } finally {
                conn.disconnect()
            }
        }
}

object EntryTemplateApiClientParser {
    fun parse(obj: JSONObject): EntryTemplate {
        val footerRaw = obj.optString("footer_lines_json", "[]")
        val footerList = runCatching {
            val arr = JSONArray(footerRaw)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())

        val align = runCatching {
            HeaderAlign.valueOf(obj.optString("header_align", "CENTER").uppercase())
        }.getOrDefault(HeaderAlign.CENTER)

        val format = runCatching {
            BarcodeFormat.valueOf(obj.optString("barcode_format", "CODE_128").uppercase())
        }.getOrDefault(BarcodeFormat.CODE_128)

        val size = runCatching {
            BarcodeSize.valueOf(obj.optString("barcode_size", "MEDIUM").uppercase())
        }.getOrDefault(BarcodeSize.MEDIUM)

        val qrMode = runCatching {
            QrContentMode.valueOf(obj.optString("qr_content_mode", "TICKET_NO").uppercase())
        }.getOrDefault(QrContentMode.TICKET_NO)

        return EntryTemplate(
            id = obj.optString("id"),
            scopeKey = obj.optString("scope_key", "GLOBAL"),
            code = obj.optString("code"),
            name = obj.optString("name"),
            subtitle = obj.optString("subtitle", ""),
            headerTitle = obj.optString("header_title", "TIKET PARKIR MASUK"),
            headerAlign = align,
            paperWidthMm = if (obj.optInt("paper_width_mm", 58) == 80) 80 else 58,
            compactMode = obj.optInt("compact_mode", 0) == 1,
            showAddress = obj.optInt("show_address", 0) == 1,
            showTicketNo = obj.optInt("show_ticket_no", 1) == 1,
            showGateOperator = obj.optInt("show_gate_operator", 0) == 1,
            showPlate = obj.optInt("show_plate", 1) == 1,
            showVehicleType = obj.optInt("show_vehicle_type", 1) == 1,
            showEntryTime = obj.optInt("show_entry_time", 1) == 1,
            showMemberInfo = obj.optInt("show_member_info", 0) == 1,
            barcodeFormat = format,
            barcodeSize = size,
            qrContentMode = qrMode,
            barcodeTall = obj.optInt("barcode_tall", 0) == 1,
            footerLines = footerList,
            isSystem = obj.optInt("is_system", 0) == 1,
            isActive = obj.optInt("is_active", 0) == 1,
            isHidden = obj.optInt("is_hidden", 0) == 1,
            version = obj.optInt("version", 1),
            updatedByName = obj.optString("updated_by_name", ""),
            updatedAt = obj.optString("updated_at", "")
        )
    }
}
