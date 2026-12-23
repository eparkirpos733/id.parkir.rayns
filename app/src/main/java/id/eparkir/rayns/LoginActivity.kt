package id.eparkir.rayns

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import id.eparkir.rayns.auth.AuthManager
import id.eparkir.rayns.databinding.ActivityLoginBinding

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var authManager: AuthManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        authManager = AuthManager()

        val paksaLogin = intent.getBooleanExtra("FORCE_LOGIN", false)
        val firebaseUser = FirebaseAuth.getInstance().currentUser
        val emailSesi = authManager.emailAktif()?.takeIf { it.isNotBlank() }

        // Auto-masuk ke dashboard jika sesi Firebase masih aktif dan tidak dipaksa login ulang
        if (!paksaLogin && firebaseUser != null) {
            val emailAktif = firebaseUser.email?.takeIf { it.isNotBlank() }
                ?: emailSesi
                ?: ""
            bukaMainActivity(emailAktif)
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val emailKiriman = intent.getStringExtra("EMAIL_AKUN")?.takeIf { it.isNotBlank() }
        val emailAwal = emailKiriman ?: emailSesi

        emailAwal?.let { email: String ->
            binding.etLoginIdentitas.setText(email)
            binding.tvLoginStatus.text = if (emailKiriman != null) {
                "Akun terdaftar: $email. Silakan masuk."
            } else {
                "Sesi terakhir: $email"
            }
        }

        binding.btnSubmitLogin.setOnClickListener {
            val identitas = binding.etLoginIdentitas.text?.toString()?.trim().orEmpty()
            val password = binding.etLoginPassword.text?.toString().orEmpty()

            binding.tilLoginIdentitas.error = null
            binding.tilLoginPassword.error = null

            if (identitas.isEmpty() || password.isEmpty()) {
                if (identitas.isEmpty()) binding.tilLoginIdentitas.error = "Wajib diisi"
                if (password.isEmpty()) binding.tilLoginPassword.error = "Wajib diisi"
                binding.tvLoginStatus.text = "Lengkapi Username / NIK / Email dan Password terlebih dahulu."
                return@setOnClickListener
            }

            setButtonsEnabled(false)
            binding.tvLoginStatus.text = "Memverifikasi kredensial operator..."

            authManager.loginIdentitas(
                identitas = identitas,
                password = password,
                onSukses = { _: String, emailAkun: String ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.etLoginPassword.text?.clear()
                        binding.tvLoginStatus.text = "Login berhasil: $emailAkun"
                        Toast.makeText(this, "Selamat datang, $emailAkun", Toast.LENGTH_SHORT).show()
                        bukaMainActivity(emailAkun)
                    }
                },
                onGagal = { pesan: String ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        setButtonsEnabled(true)
                        val pesanError = pesan.ifBlank { "Username/NIK/Email atau Password salah." }
                        binding.tilLoginPassword.error = pesanError
                        binding.tvLoginStatus.text = "Login gagal: $pesanError"
                    }
                }
            )
        }

        binding.btnBukaDaftar.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        binding.btnBukaLupaPassword.setOnClickListener {
            startActivity(Intent(this, ResetPasswordActivity::class.java))
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!::binding.isInitialized) return
        intent.getStringExtra("EMAIL_AKUN")?.takeIf { it.isNotBlank() }?.let { emailBaru ->
            binding.etLoginIdentitas.setText(emailBaru)
            binding.tvLoginStatus.text = "Akun terdaftar: $emailBaru. Silakan masuk."
        }
    }

    private fun bukaMainActivity(emailAkun: String) {
        val intent = Intent(this, MainActivity::class.java).apply {
            putExtra("EMAIL_AKUN", emailAkun)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        startActivity(intent)
        finish()
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnSubmitLogin.isEnabled = enabled
        binding.btnBukaDaftar.isEnabled = enabled
        binding.btnBukaLupaPassword.isEnabled = enabled
    }
}
