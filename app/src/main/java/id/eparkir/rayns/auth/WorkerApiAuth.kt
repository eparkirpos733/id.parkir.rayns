package id.eparkir.rayns.auth

import java.net.HttpURLConnection

object WorkerApiAuth {
    const val HEADER_APP_KEY = "X-App-Key"
    const val HEADER_UPLOAD_KEY = "X-Upload-Key"
    const val HEADER_AUTH = "Authorization"

    const val APP_API_KEY = "rayns_7K9pQ2mX4vL8nZ3bW6tY1hJ5cR0gE"
    const val UPLOAD_API_KEY = "Rayns_up_4f8b2d6e9a1c3f5b7d9e2a4c6f8b0d2e"

    fun applyHeaders(
        conn: HttpURLConnection,
        includeJsonContentType: Boolean = true,
        source: String? = null,
        bearerToken: String? = null
    ) {
        if (includeJsonContentType) {
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
        }
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty(HEADER_APP_KEY, APP_API_KEY)
        if (!bearerToken.isNullOrBlank()) {
            conn.setRequestProperty(HEADER_AUTH, "Bearer ${bearerToken.trim()}")
        }
        if (!source.isNullOrBlank()) {
            conn.setRequestProperty("X-Source", source)
        }
    }

    fun applyUploadHeaders(
        conn: HttpURLConnection,
        source: String? = null,
        bearerToken: String? = null
    ) {
        conn.setRequestProperty("Accept", "application/json")
        conn.setRequestProperty(HEADER_UPLOAD_KEY, UPLOAD_API_KEY)
        conn.setRequestProperty(HEADER_APP_KEY, APP_API_KEY)
        if (!bearerToken.isNullOrBlank()) {
            conn.setRequestProperty(HEADER_AUTH, "Bearer ${bearerToken.trim()}")
        }
        if (!source.isNullOrBlank()) {
            conn.setRequestProperty("X-Source", source)
        }
    }
}
