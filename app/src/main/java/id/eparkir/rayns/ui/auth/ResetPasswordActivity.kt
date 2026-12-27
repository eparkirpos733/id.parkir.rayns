package id.eparkir.rayns.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthMediaApiClient
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.databinding.ActivityResetPasswordBinding
import kotlinx.coroutines.launch

class ResetPasswordActivity : BaseActivity() {

    private lateinit var binding: ActivityResetPasswordBinding
    private lateinit var authClient: AuthMediaApiClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityResetPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val sessionStore = AuthSessionStore(applicationContext)
        authClient = AuthMediaApiClient(
            baseUrl = WorkerApiConfig.BASE_URL,
            appApiKey = WorkerApiAuth.appApiKey,
            uploadApiKey = WorkerApiAuth.uploadApiKey,
            sessionStore = sessionStore
        )

        binding.btnKirimReset.setOnClickListener {
            val identitas = binding.etResetEmail.text?.toString()?.trim().orEmpty()
            binding.tilResetEmail.error = null

            if (identitas.isEmpty()) {
                binding.tilResetEmail.error = "Wajib diisi"
                binding.tvResetStatus.text = "Masukkan email, username, atau NIK terdaftar."
                return@setOnClickListener
            }

            setLoading(true)
            binding.tvResetStatus.text = "Mengirim tautan reset password..."

            lifecycleScope.launch {
                val result = authClient.forgotPassword(identitas)
                if (isFinishing || isDestroyed) return@launch

                setLoading(false)
                if (result.ok) {
                    binding.tvResetStatus.text = result.message.ifBlank {
                        "Tautan reset password dikirim ke $identitas"
                    }
                } else {
                    val pesan = result.error.ifBlank { "Gagal mengirim tautan reset." }
                    binding.tilResetEmail.error = pesan
                    binding.tvResetStatus.text = "Gagal mengirim: $pesan"
                }
            }
        }

        binding.btnKembaliLoginDariReset.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.btnKirimReset.isEnabled = !loading
        binding.btnKembaliLoginDariReset.isEnabled = !loading
        binding.progressReset.visibility = if (loading) View.VISIBLE else View.GONE
    }
}
