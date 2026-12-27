package id.eparkir.rayns.auth

import java.net.HttpURLConnection

object WorkerApiAuth {
    const val HEADER_AUTH = "Authorization"
    const val HEADER_SESSION_TOKEN = "X-Session-Token"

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
