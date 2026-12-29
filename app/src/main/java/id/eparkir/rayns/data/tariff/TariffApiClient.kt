package id.eparkir.rayns.data.tariff

import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthSessionStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

sealed class TariffSyncResult {
    data class Success(
        val rules: List<TariffRule>,
        val version: Int
    ) : TariffSyncResult()

    data class Conflict(
        val currentRule: TariffRule?,
        val message: String
    ) : TariffSyncResult()

    data class Error(
        val code: Int,
        val message: String
    ) : TariffSyncResult()
}

class TariffApiClient(
    private val baseUrl: String = WorkerApiConfig.BASE_URL,
    private val sessionStore: AuthSessionStore? = null
) {
    private val cleanBaseUrl: String
        get() = WorkerApiConfig.resolveBaseUrl(baseUrl)

    suspend fun fetchTariffs(scopeKey: String = "GLOBAL"): TariffSyncResult =
        withContext(Dispatchers.IO) {
            val encodedScope = URLEncoder.encode(scopeKey.trim().uppercase().ifBlank { "GLOBAL" }, "UTF-8")
            val endpoint = "${WorkerApiConfig.endpoint("/api/tariffs", cleanBaseUrl)}?scope_key=$encodedScope"
            requestJson(method = "GET", endpoint = endpoint, payload = null)
        }

    suspend fun saveTariff(rule: TariffRule): TariffSyncResult =
        withContext(Dispatchers.IO) {
            val endpoint = WorkerApiConfig.endpoint("/api/tariffs", cleanBaseUrl)
            requestJson(
                method = "POST",
                endpoint = endpoint,
                payload = rule.toJson(includeExpectedVersion = true).toString()
            )
        }

    private fun activeSessionToken(): String {
        val store = sessionStore ?: return ""
        if (store.isTokenExpired()) return ""
        return store.getToken().trim()
    }

    private fun requestJson(
        method: String,
        endpoint: String,
        payload: String?
    ): TariffSyncResult {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS

                val token = activeSessionToken()
                WorkerApiAuth.applyHeaders(
                    conn = this,
                    includeJsonContentType = payload != null,
                    source = "eparkir-android-tariff",
                    bearerToken = token.ifBlank { null },
                    sessionToken = token.ifBlank { null }
                )

                if (payload != null) {
                    doOutput = true
                    OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                        writer.write(payload)
                        writer.flush()
                    }
                }
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val rawBody = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty()

            val json = runCatching { JSONObject(rawBody) }.getOrNull()

            when (code) {
                in 200..299 -> {
                    if (json == null || !json.optBoolean("ok", false)) {
                        return TariffSyncResult.Error(
                            code = code,
                            message = json?.optString("error").orEmpty().ifBlank { "Respons server tidak valid" }
                        )
                    }

                    val rules = mutableListOf<TariffRule>()
                    val itemsArr = json.optJSONArray("items")
                    if (itemsArr != null) {
                        for (i in 0 until itemsArr.length()) {
                            itemsArr.optJSONObject(i)?.let { rules.add(TariffRule.fromJson(it)) }
                        }
                    }

                    val singleItem = json.optJSONObject("item")
                    if (singleItem != null) {
                        rules.add(TariffRule.fromJson(singleItem))
                    }

                    val version = json.optInt(
                        "version",
                        rules.maxOfOrNull { it.version } ?: 1
                    )
                    TariffSyncResult.Success(rules = rules, version = version)
                }

                HttpURLConnection.HTTP_CONFLICT -> {
                    val currentObj = json?.optJSONObject("current")
                    val currentRule = currentObj?.let { TariffRule.fromJson(it) }
                    TariffSyncResult.Conflict(
                        currentRule = currentRule,
                        message = json?.optString("error").orEmpty().ifBlank { "Konflik versi tarif" }
                    )
                }

                else -> {
                    TariffSyncResult.Error(
                        code = code,
                        message = json?.optString("error").orEmpty().ifBlank { "Gagal terhubung ke server ($code)" }
                    )
                }
            }
        } catch (e: Exception) {
            TariffSyncResult.Error(
                code = -1,
                message = e.message?.takeIf { it.isNotBlank() } ?: "Koneksi jaringan gagal"
            )
        } finally {
            conn?.disconnect()
        }
    }

    companion object {
        private const val TIMEOUT_MS = 15_000
    }
}
