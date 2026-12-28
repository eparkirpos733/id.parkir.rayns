package id.eparkir.rayns.ui.auth

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.lifecycle.lifecycleScope
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.GoogleAuthHelper
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthMediaApiClient
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.databinding.ActivityRegisterBinding
import id.eparkir.rayns.location.GeoPoint
import id.eparkir.rayns.location.LocationHelper
import id.eparkir.rayns.ui.dashboard.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

class RegisterActivity : BaseActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private lateinit var authClient: AuthMediaApiClient

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val sessionStore = AuthSessionStore(applicationContext)
        authClient = AuthMediaApiClient(
            baseUrl = WorkerApiConfig.BASE_URL,
            sessionStore = sessionStore
        )

        binding.btnSubmitRegister.setOnClickListener {
            val nama = binding.etRegisterNama.text?.toString()?.trim().orEmpty()
            val noTelepon = binding.etRegisterTelepon.text?.toString()?.trim().orEmpty()
            val nik = binding.etRegisterNik.text?.toString()?.trim().orEmpty()
            val username = binding.etRegisterUsername.text?.toString()?.trim().orEmpty()
            val email = binding.etRegisterEmail.text?.toString()?.trim().orEmpty()
            val password = binding.etRegisterPassword.text?.toString().orEmpty()

            clearErrors()
            var valid = true
            if (nama.isEmpty()) {
                binding.tilRegisterNama.error = getString(R.string.register_name_required)
                valid = false
            }
            if (email.isEmpty() || !email.contains("@")) {
                binding.tilRegisterEmail.error = getString(R.string.register_email_invalid)
                valid = false
            }
            if (password.length < 6) {
                binding.tilRegisterPassword.error = getString(R.string.register_password_min_length)
                valid = false
            }
            if (!valid) {
                binding.tvRegisterStatus.text = getString(R.string.register_check_required_fields)
                return@setOnClickListener
            }

            setLoading(true)
            binding.tvRegisterStatus.text = getString(R.string.register_submitting)

            lifecycleScope.launch {
                val result = authClient.register(
                    email = email,
                    password = password,
                    username = username,
                    fullName = nama,
                    phone = noTelepon,
                    nik = nik,
                    deviceHash = getDeviceHash()
                )
                if (isFinishing || isDestroyed) return@launch

                setLoading(false)
                if (result.ok) {
                    val emailAkun = result.user?.email?.ifBlank { email } ?: email
                    binding.etRegisterPassword.text?.clear()
                    val intent = Intent(this@RegisterActivity, LoginActivity::class.java).apply {
                        putExtra("EMAIL_AKUN", emailAkun)
                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(intent)
                    finish()
                } else {
                    val pesan = result.error.ifBlank { getString(R.string.register_default_error) }
                    binding.tvRegisterStatus.text = getString(R.string.register_failed_prefix, pesan)
                }
            }
        }

        binding.btnRegisterGoogle.setOnClickListener {
            setLoading(true)
            binding.tvRegisterStatus.text = getString(R.string.register_google_picking)

            lifecycleScope.launch {
                when (val googleRes = GoogleAuthHelper.signIn(this@RegisterActivity)) {
                    is GoogleAuthHelper.Result.Error -> {
                        if (isFinishing || isDestroyed) return@launch
                        setLoading(false)
                        binding.tvRegisterStatus.text = googleRes.message
                    }
                    is GoogleAuthHelper.Result.Success -> {
                        binding.tvRegisterStatus.text = getString(R.string.register_google_submitting)
                        val point: GeoPoint? = withContext(Dispatchers.IO) {
                            LocationHelper.getLastKnownPoint(applicationContext)
                        }
                        val apiRes = authClient.loginWithGoogle(
                            idToken = googleRes.idToken,
                            deviceHash = getDeviceHash(),
                            lat = point?.lat,
                            lng = point?.lng,
                            accuracyM = point?.accuracyM
                        )
                        if (isFinishing || isDestroyed) return@launch

                        setLoading(false)
                        if (apiRes.ok && apiRes.user != null) {
                            val emailAkun = apiRes.user.email.ifBlank { googleRes.email }
                            val intent = Intent(this@RegisterActivity, MainActivity::class.java).apply {
                                putExtra("EMAIL_AKUN", emailAkun)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            }
                            startActivity(intent)
                            finish()
                        } else {
                            val pesan = apiRes.error.ifBlank { getString(R.string.register_google_default_error) }
                            binding.tvRegisterStatus.text = getString(R.string.register_google_failed_prefix, pesan)
                        }
                    }
                }
            }
        }

        binding.btnKembaliKeLogin.setOnClickListener {
            startActivity(Intent(this, LoginActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            })
            finish()
        }
    }

    private fun clearErrors() {
        binding.tilRegisterNama.error = null
        binding.tilRegisterTelepon.error = null
        binding.tilRegisterNik.error = null
        binding.tilRegisterUsername.error = null
        binding.tilRegisterEmail.error = null
        binding.tilRegisterPassword.error = null
    }

    private fun setLoading(loading: Boolean) {
        binding.btnSubmitRegister.isEnabled = !loading
        binding.btnRegisterGoogle.isEnabled = !loading
        binding.btnKembaliKeLogin.isEnabled = !loading
        binding.progressRegister.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun getDeviceHash(): String {
        val raw = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        if (raw.isBlank()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
