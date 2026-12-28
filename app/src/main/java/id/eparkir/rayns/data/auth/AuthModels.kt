package id.eparkir.rayns.data.auth

data class AuthUser(
    val id: Long = 0L,
    val uid: String = "",
    val email: String = "",
    val username: String = "",
    val fullName: String = "",
    val phone: String = "",
    val nik: String = "",
    val role: String = "operator",
    val fotoProfilUrl: String = "",
    val fotoProfilFileId: String = "",
    val lastLat: Double? = null,
    val lastLng: Double? = null,
    val lastAccuracyM: Float? = null
)

data class AuthResult(
    val ok: Boolean,
    val token: String = "",
    val expiresAt: Long = 0L,
    val user: AuthUser? = null,
    val message: String = "",
    val error: String = ""
)

data class UploadFotoResult(
    val ok: Boolean,
    val url: String = "",
    val fileId: String = "",
    val name: String = "",
    val folder: String = "",
    val error: String = ""
)
