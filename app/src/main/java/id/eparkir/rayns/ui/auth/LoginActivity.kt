package id.eparkir.rayns.ui.auth

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.GoogleAuthHelper
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthMediaApiClient
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.databinding.ActivityLoginBinding
import id.eparkir.rayns.location.GeoPoint
import id.eparkir.rayns.location.LocationHelper
import id.eparkir.rayns.ui.dashboard.MainActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.security.MessageDigest

class LoginActivity : BaseActivity() {

    private lateinit var binding: ActivityLoginBinding
    private lateinit var sessionStore: AuthSessionStore
    private lateinit var authClient: AuthMediaApiClient

    private val permissionPrefs by lazy {
        getSharedPreferences("eparkir_permissions_prefs", MODE_PRIVATE)
    }

    private val loginPermissionsLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        permissionPrefs.edit().putBoolean("asked_on_login", true).apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sessionStore = AuthSessionStore(applicationContext)
        authClient = AuthMediaApiClient(
            baseUrl = WorkerApiConfig.BASE_URL,
            sessionStore = sessionStore
        )

        val paksaLogin = intent.getBooleanExtra("FORCE_LOGIN", false)
        val sesiAktif = sessionStore.getUser()
        val tokenAktif = sessionStore.getToken()

        if (!paksaLogin && sesiAktif != null && tokenAktif.isNotBlank() && !sessionStore.isTokenExpired()) {
            bukaMainActivity(sesiAktif.email)
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        mintaIzinSaatLoginJikaPerlu()

        val emailKiriman = intent.getStringExtra("EMAIL_AKUN")?.takeIf { it.isNotBlank() }
        val emailAwal = emailKiriman ?: sesiAktif?.email?.takeIf { it.isNotBlank() }

        emailAwal?.let { email: String ->
            binding.etLoginIdentitas.setText(email)
            binding.tvLoginStatus.text = if (emailKiriman != null) {
                getString(R.string.login_account_registered, email)
            } else {
                getString(R.string.login_last_session, email)
            }
        }

        binding.btnSubmitLogin.setOnClickListener {
            val identitas = binding.etLoginIdentitas.text?.toString()?.trim().orEmpty()
            val password = binding.etLoginPassword.text?.toString().orEmpty()

            binding.tilLoginIdentitas.error = null
            binding.tilLoginPassword.error = null

            if (identitas.isEmpty() || password.isEmpty()) {
                val requiredMsg = getString(R.string.auth_field_required)
                if (identitas.isEmpty()) binding.tilLoginIdentitas.error = requiredMsg
                if (password.isEmpty()) binding.tilLoginPassword.error = requiredMsg
                binding.tvLoginStatus.text = getString(R.string.login_missing_credentials)
                return@setOnClickListener
            }

            setLoading(true)
            binding.tvLoginStatus.text = getString(R.string.login_verifying_credentials)

            lifecycleScope.launch {
                val point: GeoPoint? = withContext(Dispatchers.IO) {
                    LocationHelper.getLastKnownPoint(applicationContext)
                }
                val result = authClient.login(
                    identifier = identitas,
                    password = password,
                    deviceHash = getDeviceHash(),
                    lat = point?.lat,
                    lng = point?.lng,
                    accuracyM = point?.accuracyM
                )
                if (isFinishing || isDestroyed) return@launch

                setLoading(false)
                if (result.ok && result.user != null) {
                    val emailAkun = result.user.email.ifBlank { identitas }
                    binding.etLoginPassword.text?.clear()
                    binding.tvLoginStatus.text = getString(R.string.login_success, emailAkun)
                    bukaMainActivity(emailAkun)
                } else {
                    val pesanError = result.error.ifBlank { getString(R.string.login_default_error) }
                    binding.tilLoginPassword.error = pesanError
                    binding.tvLoginStatus.text = getString(R.string.login_failed_prefix, pesanError)
                }
            }
        }

        binding.btnLoginGoogle.setOnClickListener {
            setLoading(true)
            binding.tvLoginStatus.text = getString(R.string.login_google_picking)

            lifecycleScope.launch {
                when (val googleRes = GoogleAuthHelper.signIn(this@LoginActivity)) {
                    is GoogleAuthHelper.Result.Error -> {
                        if (isFinishing || isDestroyed) return@launch
                        setLoading(false)
                        binding.tvLoginStatus.text = googleRes.message
                    }
                    is GoogleAuthHelper.Result.Success -> {
                        binding.tvLoginStatus.text = getString(R.string.login_google_verifying)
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
                            binding.tvLoginStatus.text = getString(R.string.login_google_success, emailAkun)
                            bukaMainActivity(emailAkun)
                        } else {
                            val pesanError = apiRes.error.ifBlank { getString(R.string.login_google_default_error) }
                            binding.tvLoginStatus.text = getString(R.string.login_google_failed_prefix, pesanError)
                        }
                    }
                }
            }
        }

        binding.btnBukaDaftar.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }

        binding.btnBukaLupaPassword.setOnClickListener {
            startActivity(Intent(this, ResetPasswordActivity::class.java))
        }
    }

    private fun mintaIzinSaatLoginJikaPerlu() {
        val permissions = buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        val belumDiizinkan = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (belumDiizinkan.isNotEmpty() && !permissionPrefs.getBoolean("asked_on_login", false)) {
            loginPermissionsLauncher.launch(belumDiizinkan.toTypedArray())
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (!::binding.isInitialized) return
        intent.getStringExtra("EMAIL_AKUN")?.takeIf { it.isNotBlank() }?.let { emailBaru ->
            binding.etLoginIdentitas.setText(emailBaru)
            binding.tvLoginStatus.text = getString(R.string.login_account_registered, emailBaru)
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

    private fun setLoading(loading: Boolean) {
        binding.btnSubmitLogin.isEnabled = !loading
        binding.btnLoginGoogle.isEnabled = !loading
        binding.btnBukaDaftar.isEnabled = !loading
        binding.btnBukaLupaPassword.isEnabled = !loading
        binding.progressLogin.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun getDeviceHash(): String {
        val raw = Settings.Secure.getString(contentResolver, Settings.Secure.ANDROID_ID).orEmpty()
        if (raw.isBlank()) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
