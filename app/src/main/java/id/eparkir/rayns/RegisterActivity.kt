package id.eparkir.rayns

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import id.eparkir.rayns.auth.RegisterManager
import id.eparkir.rayns.databinding.ActivityRegisterBinding

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var registerManager: RegisterManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        registerManager = RegisterManager(this)

        binding.btnSubmitRegister.setOnClickListener {
            val nama = binding.etRegisterNama.text?.toString().orEmpty()
            val noTelepon = binding.etRegisterTelepon.text?.toString().orEmpty()
            val nik = binding.etRegisterNik.text?.toString().orEmpty()
            val username = binding.etRegisterUsername.text?.toString().orEmpty()
            val email = binding.etRegisterEmail.text?.toString().orEmpty()
            val password = binding.etRegisterPassword.text?.toString().orEmpty()

            setButtonsEnabled(false)
            binding.tvRegisterStatus.text = "Mendaftarkan akun operator..."

            registerManager.daftarOperatorLengkap(
                nama = nama,
                noTelepon = noTelepon,
                nik = nik,
                username = username,
                email = email,
                password = password,
                onSukses = { _: String, emailAkun: String ->
                    if (isFinishing || isDestroyed) return@daftarOperatorLengkap
                    setButtonsEnabled(true)
                    binding.etRegisterPassword.text?.clear()
                    val intent = Intent(this, LoginActivity::class.java).apply {
                        putExtra("EMAIL_AKUN", emailAkun)
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(intent)
                    finish()
                },
                onGagal = { pesan: String ->
                    if (isFinishing || isDestroyed) return@daftarOperatorLengkap
                    setButtonsEnabled(true)
                    binding.tvRegisterStatus.text = "Daftar gagal: $pesan"
                }
            )
        }

        binding.btnKembaliKeLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
            finish()
        }
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnSubmitRegister.isEnabled = enabled
        binding.btnKembaliKeLogin.isEnabled = enabled
    }
}
