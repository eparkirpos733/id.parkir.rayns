package id.eparkir.rayns.auth

object WorkerApiConfig {
    const val BASE_URL = "https://db.eparkir.my.id"
    const val UPLOAD_PATH = "/api/upload-foto"
    const val DELETE_PHOTO_PATH = "/api/delete-foto"
    const val PROFILE_PATH = "/api/profile"
    const val UPLOAD_URL = "$BASE_URL$UPLOAD_PATH"

    const val AUTH_REGISTER_PATH = "/auth/register"
    const val AUTH_LOGIN_PATH = "/auth/login"
    const val AUTH_GOOGLE_PATH = "/auth/google"
    const val AUTH_FORGOT_PASSWORD_PATH = "/auth/forgot-password"
    const val AUTH_RESET_PASSWORD_PATH = "/auth/reset-password"
    const val AUTH_LOGOUT_PATH = "/auth/logout"

    const val TARIFFS_PATH = "/api/tariffs"
    const val TARIFFS_AUDIT_PATH = "/api/tariffs/audit"
    const val PAYMENTS_PATH = "/api/payments"
    const val PAYMENTS_AUDIT_PATH = "/api/payments/audit"

    const val ENTRY_TEMPLATES_PATH = "/api/entry-templates"
    const val ENTRY_TEMPLATES_ACTIVE_PATH = "/api/entry-templates/active"
    const val ENTRY_TEMPLATES_AUDIT_PATH = "/api/entry-templates/audit"

    const val LICENSE_STATUS_PATH = "/api/license/status"
    const val LICENSE_CONSUME_PATH = "/api/license/consume"

    fun resolveBaseUrl(overrideBaseUrl: String? = null): String {
        val candidate = overrideBaseUrl?.trim().orEmpty()
        return if (candidate.startsWith("http://") || candidate.startsWith("https://")) {
            candidate.trimEnd('/')
        } else {
            BASE_URL.trimEnd('/')
        }
    }

    fun endpoint(path: String, overrideBaseUrl: String? = null): String {
        val base = resolveBaseUrl(overrideBaseUrl)
        val cleanPath = if (path.startsWith("/")) path else "/$path"
        return base + cleanPath
    }
}
