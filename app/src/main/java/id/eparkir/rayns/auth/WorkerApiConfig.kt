package id.eparkir.rayns.auth

object WorkerApiConfig {
    const val BASE_URL = "https://db.eparkir.my.id"
    const val UPLOAD_URL = "https://foto.eparkir.my.id/upload.php"

    fun resolveBaseUrl(overrideUrl: String? = null): String {
        val candidate = overrideUrl?.trim().orEmpty()
        return if (candidate.startsWith("http://") || candidate.startsWith("https://")) {
            candidate.trimEnd('/')
        } else {
            BASE_URL.trimEnd('/')
        }
    }

    fun endpoint(path: String): String {
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return BASE_URL.trimEnd('/') + cleanPath
    }
}
