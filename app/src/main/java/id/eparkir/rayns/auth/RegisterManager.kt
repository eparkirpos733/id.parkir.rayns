package id.eparkir.rayns.auth

import android.content.Context

class RegisterManager(
    private val context: Context? = null,
    private val baseUrl: String = WorkerApiConfig.BASE_URL
) {
    private val authManager = AuthManager(context = context, baseUrl = baseUrl)

    fun daftarOperatorLengkap(
        nama: String,
        noTelepon: String,
        nik: String,
        username: String,
        email: String,
        password: String,
        onSukses: (uid: String, emailPengguna: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val namaBersih = nama.trim()
        val teleponBersih = noTelepon.trim()
        val nikBersih = nik.trim()
        val usernameBersih = username.trim().lowercase()
        val emailBersih = email.trim().lowercase()

        if (namaBersih.isEmpty() || teleponBersih.isEmpty() || nikBersih.isEmpty() || usernameBersih.isEmpty()) {
            onGagal("Nama, No. Telepon, NIK, dan Username wajib diisi")
            return
        }
        if (emailBersih.isEmpty() || password.length < 6) {
            onGagal("Email wajib diisi dan password minimal 6 karakter")
            return
        }

        authManager.registerOperator(
            fullName = namaBersih,
            phone = teleponBersih,
            nik = nikBersih,
            username = usernameBersih,
            email = emailBersih,
            password = password,
            onSukses = { emailTerdaftar ->
                onSukses("", emailTerdaftar)
            },
            onGagal = onGagal
        )
    }
}
