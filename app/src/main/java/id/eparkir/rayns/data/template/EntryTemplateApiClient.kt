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
            source = EntryTemplateKeys.SOURCE,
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
        scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL,
        includeHidden: Boolean = false
    ): EntryTemplateListResponse = withContext(Dispatchers.IO) {
        val qScope = URLEncoder.encode(scopeKey, EntryTemplateKeys.CHARSET)
        val hidden = if (includeHidden) "1" else "0"
        val path = "${WorkerApiConfig.ENTRY_TEMPLATES_PATH}?${EntryTemplateKeys.Q_SCOPE}=$qScope&${EntryTemplateKeys.Q_INCLUDE_HIDDEN}=$hidden"
        val conn = openConn(path, "GET")
        try {
            val json = JSONObject(readBody(conn).ifBlank { EntryTemplateKeys.EMPTY_OBJECT })
            if (conn.responseCode !in 200..299 || !json.optBoolean(EntryTemplateKeys.K_OK, false)) {
                error(json.optString(EntryTemplateKeys.K_ERROR, conn.responseCode.toString()))
            }
            val arr = json.optJSONArray(EntryTemplateKeys.K_ITEMS) ?: JSONArray()
            val items = (0 until arr.length()).map { EntryTemplateApiClientParser.parse(arr.getJSONObject(it)) }
            EntryTemplateListResponse(
                scopeKey = json.optString(EntryTemplateKeys.K_SCOPE, scopeKey),
                version = json.optInt(EntryTemplateKeys.K_VERSION, 0),
                activeId = json.optString(EntryTemplateKeys.K_ACTIVE_ID).takeIf { it.isNotBlank() },
                items = items
            )
        } finally {
            conn.disconnect()
        }
    }

    suspend fun getActiveTemplate(scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL): EntryTemplate? =
        withContext(Dispatchers.IO) {
            val qScope = URLEncoder.encode(scopeKey, EntryTemplateKeys.CHARSET)
            val path = "${WorkerApiConfig.ENTRY_TEMPLATES_ACTIVE_PATH}?${EntryTemplateKeys.Q_SCOPE}=$qScope"
            val conn = openConn(path, "GET")
            try {
                val json = JSONObject(readBody(conn).ifBlank { EntryTemplateKeys.EMPTY_OBJECT })
                if (conn.responseCode !in 200..299 || !json.optBoolean(EntryTemplateKeys.K_OK, false)) {
                    error(json.optString(EntryTemplateKeys.K_ERROR, conn.responseCode.toString()))
                }
                json.optJSONObject(EntryTemplateKeys.K_ITEM)?.let { EntryTemplateApiClientParser.parse(it) }
            } finally {
                conn.disconnect()
            }
        }

    suspend fun listAuditLogs(
        scopeKey: String = EntryTemplateKeys.SCOPE_GLOBAL,
        limit: Int = 25
    ): List<EntryTemplateAuditLog> = withContext(Dispatchers.IO) {
        val qScope = URLEncoder.encode(scopeKey, EntryTemplateKeys.CHARSET)
        val path = "${WorkerApiConfig.ENTRY_TEMPLATES_AUDIT_PATH}?${EntryTemplateKeys.Q_SCOPE}=$qScope&${EntryTemplateKeys.Q_LIMIT}=$limit"
        val conn = openConn(path, "GET")
        try {
            val json = JSONObject(readBody(conn).ifBlank { EntryTemplateKeys.EMPTY_OBJECT })
            if (conn.responseCode !in 200..299 || !json.optBoolean(EntryTemplateKeys.K_OK, false)) {
                error(json.optString(EntryTemplateKeys.K_ERROR, conn.responseCode.toString()))
            }
            val arr = json.optJSONArray(EntryTemplateKeys.K_ITEMS) ?: JSONArray()
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                EntryTemplateAuditLog(
                    id = o.optLong(EntryTemplateKeys.K_LOG_ID, 0L),
                    scopeKey = o.optString(EntryTemplateKeys.K_SCOPE, scopeKey),
                    templateId = o.optString(EntryTemplateKeys.K_LOG_TEMPLATE_ID),
                    version = o.optInt(EntryTemplateKeys.K_VERSION, 1),
                    action = o.optString(EntryTemplateKeys.K_LOG_ACTION),
                    changedByName = o.optString(EntryTemplateKeys.K_LOG_BY),
                    payloadJson = o.optString(EntryTemplateKeys.K_LOG_PAYLOAD, EntryTemplateKeys.EMPTY_OBJECT),
                    createdAt = o.optString(EntryTemplateKeys.K_LOG_CREATED)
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
                val json = JSONObject(readBody(conn).ifBlank { EntryTemplateKeys.EMPTY_OBJECT })
                val errMsg = json.optString(EntryTemplateKeys.K_ERROR)

                if (conn.responseCode == EntryTemplateKeys.HTTP_CONFLICT && errMsg == EntryTemplateKeys.ERR_VERSION_CONFLICT) {
                    val cur = json.optJSONObject(EntryTemplateKeys.K_CURRENT)?.let { EntryTemplateApiClientParser.parse(it) }
                    throw TemplateVersionConflictException(
                        message = errMsg.ifBlank { EntryTemplateKeys.ERR_VERSION_CONFLICT },
                        current = cur
                    )
                }
                if (conn.responseCode !in 200..299 || !json.optBoolean(EntryTemplateKeys.K_OK, false)) {
                    error(errMsg.ifBlank { conn.responseCode.toString() })
                }
                json.optJSONObject(EntryTemplateKeys.K_ITEM)?.let { EntryTemplateApiClientParser.parse(it) }
            } finally {
                conn.disconnect()
            }
        }
}

object EntryTemplateApiClientParser {
    fun parse(obj: JSONObject): EntryTemplate {
        val footerRaw = obj.optString(EntryTemplateKeys.K_FOOTER_JSON, EntryTemplateKeys.EMPTY_ARRAY)
        val footerList = runCatching {
            val arr = JSONArray(footerRaw)
            (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())

        val align = runCatching {
            HeaderAlign.valueOf(obj.optString(EntryTemplateKeys.K_HEADER_ALIGN, HeaderAlign.CENTER.name).uppercase())
        }.getOrDefault(HeaderAlign.CENTER)

        val format = runCatching {
            BarcodeFormat.valueOf(obj.optString(EntryTemplateKeys.K_BARCODE_FMT, BarcodeFormat.CODE_128.name).uppercase())
        }.getOrDefault(BarcodeFormat.CODE_128)

        val size = runCatching {
            BarcodeSize.valueOf(obj.optString(EntryTemplateKeys.K_BARCODE_SIZE, BarcodeSize.MEDIUM.name).uppercase())
        }.getOrDefault(BarcodeSize.MEDIUM)

        val qrMode = runCatching {
            QrContentMode.valueOf(obj.optString(EntryTemplateKeys.K_QR_MODE, QrContentMode.TICKET_NO.name).uppercase())
        }.getOrDefault(QrContentMode.TICKET_NO)

        val paper = obj.optInt(EntryTemplateKeys.K_PAPER_WIDTH, EntryTemplateKeys.PAPER_58)

        return EntryTemplate(
            id = obj.optString(EntryTemplateKeys.K_ID),
            scopeKey = obj.optString(EntryTemplateKeys.K_SCOPE, EntryTemplateKeys.SCOPE_GLOBAL),
            code = obj.optString(EntryTemplateKeys.K_CODE),
            name = obj.optString(EntryTemplateKeys.K_NAME),
            subtitle = obj.optString(EntryTemplateKeys.K_SUBTITLE),
            headerTitle = obj.optString(EntryTemplateKeys.K_HEADER_TITLE),
            headerAlign = align,
            paperWidthMm = if (paper == EntryTemplateKeys.PAPER_80) EntryTemplateKeys.PAPER_80 else EntryTemplateKeys.PAPER_58,
            compactMode = obj.optInt(EntryTemplateKeys.K_COMPACT_MODE, 0) == 1,
            showLogo = obj.optInt("show_logo", 0) == 1,
            logoUrl = obj.optString("logo_url"),
            logoFileId = obj.optString("logo_file_id"),
            showAddress = obj.optInt(EntryTemplateKeys.K_SHOW_ADDRESS, 0) == 1,
            showTicketNo = obj.optInt(EntryTemplateKeys.K_SHOW_TICKET_NO, 1) == 1,
            showGateOperator = obj.optInt(EntryTemplateKeys.K_SHOW_GATE_OP, 0) == 1,
            showPlate = obj.optInt(EntryTemplateKeys.K_SHOW_PLATE, 1) == 1,
            showVehicleType = obj.optInt(EntryTemplateKeys.K_SHOW_VEHICLE, 1) == 1,
            showEntryTime = obj.optInt(EntryTemplateKeys.K_SHOW_ENTRY_TIME, 1) == 1,
            showMemberInfo = obj.optInt(EntryTemplateKeys.K_SHOW_MEMBER, 0) == 1,
            barcodeFormat = format,
            barcodeSize = size,
            qrContentMode = qrMode,
            barcodeTall = obj.optInt(EntryTemplateKeys.K_BARCODE_TALL, 0) == 1,
            footerLines = footerList,
            isSystem = obj.optInt(EntryTemplateKeys.K_IS_SYSTEM, 0) == 1,
            isActive = obj.optInt(EntryTemplateKeys.K_IS_ACTIVE, 0) == 1,
            isHidden = obj.optInt(EntryTemplateKeys.K_IS_HIDDEN, 0) == 1,
            version = obj.optInt(EntryTemplateKeys.K_VERSION, 1),
            updatedByName = obj.optString(EntryTemplateKeys.K_UPDATED_BY),
            updatedAt = obj.optString(EntryTemplateKeys.K_UPDATED_AT)
        )
    }
}
