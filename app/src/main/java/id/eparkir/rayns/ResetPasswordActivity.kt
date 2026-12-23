package id.eparkir.rayns

import android.content.Intent
import android.os.Bundle
import id.eparkir.rayns.auth.ResetPasswordManager
import id.eparkir.rayns.databinding.ActivityResetPasswordBinding

class ResetPasswordActivity : BaseActivity() {

    private lateinit var binding: ActivityResetPasswordBinding
    private lateinit var resetPasswordManager: ResetPasswordManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityResetPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        resetPasswordManager = ResetPasswordManager()

        binding.btnKirimReset.setOnClickListener {
            val identitas = binding.etResetEmail.text?.toString()?.trim().orEmpty()
            setButtonsEnabled(false)
            binding.tvResetStatus.text = "Mengirim tautan reset password..."

            resetPasswordManager.kirimResetPasswordIdentitas(
                identitas = identitas,
                onSukses = { emailTujuan: String ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        setButtonsEnabled(true)
                        binding.tvResetStatus.text =
                            "Tautan reset password dikirim ke $emailTujuan"
                    }
                },
                onGagal = { pesan: String ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        setButtonsEnabled(true)
                        binding.tvResetStatus.text = "Gagal mengirim: $pesan"
                    }
                }
            )
        }

        binding.btnKembaliLoginDariReset.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
    }

    private fun setButtonsEnabled(enabled: Boolean) {
        binding.btnKirimReset.isEnabled = enabled
        binding.btnKembaliLoginDariReset.isEnabled = enabled
    }
}
