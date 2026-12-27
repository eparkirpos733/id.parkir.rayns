package id.eparkir.rayns.auth

import id.eparkir.rayns.BuildConfig
import java.net.HttpURLConnection

object WorkerApiAuth {
    const val HEADER_APP_KEY = "X-App-Key"
    const val HEADER_UPLOAD_KEY = "X-Upload-Key"
    const val HEADER_AUTH = "Authorization"
    const val HEADER_SESSION_TOKEN = "X-Session-Token"

    val appApiKey: String
        get() = BuildConfig.EPARKIR_APP_API_KEY.trim()

    val uploadApiKey: String
        get() = BuildConfig.EPARKIR_UPLOAD_API_KEY.trim()

    fun applyHeaders(
        conn: HttpURLConnection,
        includeJsonContentType: Boolean = true,
        source: String? = null,
        bearerToken: String? = null,
        sessionToken: String? = null
    ) {
        if (includeJsonContentType) {
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        conn.setRequestProperty("Accept", "application/json")
        if (appApiKey.isNotBlank()) {
            conn.setRequestProperty(HEADER_APP_KEY, appApiKey)
        }
        if (!bearerToken.isNullOrBlank()) {
            conn.setRequestProperty(HEADER_AUTH, "Bearer ${bearerToken.trim()}")
        }
        if (!sessionToken.isNullOrBlank()) {
            conn.setRequestProperty(HEADER_SESSION_TOKEN, sessionToken.trim())
        }
        if (!source.isNullOrBlank()) {
            conn.setRequestProperty("X-Source", source)
        }
    }

    fun applyUploadHeaders(
        conn: HttpURLConnection,
        source: String? = null,
        bearerToken: String? = null,
        sessionToken: String? = null
    ) {
        conn.setRequestProperty("Accept", "application/json")
        if (uploadApiKey.isNotBlank()) {
            conn.setRequestProperty(HEADER_UPLOAD_KEY, uploadApiKey)
        }
        if (appApiKey.isNotBlank()) {
            conn.setRequestProperty(HEADER_APP_KEY, appApiKey)
        }
        if (!bearerToken.isNullOrBlank()) {
            conn.setRequestProperty(HEADER_AUTH, "Bearer ${bearerToken.trim()}")
        }
        if (!sessionToken.isNullOrBlank()) {
            conn.setRequestProperty(HEADER_SESSION_TOKEN, sessionToken.trim())
        }
        if (!source.isNullOrBlank()) {
            conn.setRequestProperty("X-Source", source)
        }
    }
}
