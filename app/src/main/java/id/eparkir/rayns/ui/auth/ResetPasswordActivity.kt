package id.eparkir.rayns.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.lifecycle.lifecycleScope
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.R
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
            sessionStore = sessionStore
        )

        binding.btnKirimReset.setOnClickListener {
            val identitas = binding.etResetEmail.text?.toString()?.trim().orEmpty()
            binding.tilResetEmail.error = null

            if (identitas.isEmpty()) {
                binding.tilResetEmail.error = getString(R.string.auth_field_required)
                binding.tvResetStatus.text = getString(R.string.reset_input_hint_error)
                return@setOnClickListener
            }

            setLoading(true)
            binding.tvResetStatus.text = getString(R.string.reset_sending)

            lifecycleScope.launch {
                val result = authClient.forgotPassword(identitas)
                if (isFinishing || isDestroyed) return@launch

                setLoading(false)
                if (result.ok) {
                    binding.tvResetStatus.text = result.message.ifBlank {
                        getString(R.string.reset_sent_default, identitas)
                    }
                } else {
                    val pesan = result.error.ifBlank { getString(R.string.reset_default_error) }
                    binding.tilResetEmail.error = pesan
                    binding.tvResetStatus.text = getString(R.string.reset_failed_prefix, pesan)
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
