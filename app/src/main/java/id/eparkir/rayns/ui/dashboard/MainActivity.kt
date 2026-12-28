package id.eparkir.rayns.ui.dashboard

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.util.Base64
import android.widget.ImageView
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthMediaApiClient
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.databinding.ActivityMainBinding
import id.eparkir.rayns.navigation.DrawerPosController
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.ui.auth.LoginActivity
import id.eparkir.rayns.ui.printer.PrinterConfigActivity
import id.eparkir.rayns.ui.profile.ProfilOperatorActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : BaseActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sessionStore: AuthSessionStore
    private lateinit var authClient: AuthMediaApiClient
    private var headerController: PosHeaderController? = null
    private var drawerController: DrawerPosController? = null

    private var namaOperatorAktif = ""
    private var emailOperatorAktif = ""
    private var fotoProfilPathAktif = ""
    private var fotoProfilUrlAktif = ""
    private var downloadUrlInFlight = ""

    override fun applySystemBarInsetsToContent(): Boolean = false

    private val profilOperatorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            terapkanIdentitasOperator(
                nama = data?.getStringExtra("NAMA_OPERATOR").orEmpty().ifBlank { namaOperatorAktif },
                email = data?.getStringExtra("EMAIL_AKUN").orEmpty().ifBlank { emailOperatorAktif },
                fotoPath = data?.getStringExtra("FOTO_PROFIL_PATH").orEmpty(),
                fotoUrl = data?.getStringExtra("FOTO_PROFIL_URL").orEmpty()
            )
            muatProfilDariD1()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        sessionStore = AuthSessionStore(applicationContext)
        authClient = AuthMediaApiClient(
            baseUrl = WorkerApiConfig.BASE_URL,
            sessionStore = sessionStore
        )

        if (!sessionStore.isLoggedIn()) {
            redirectToLogin()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupContentInsets()
        setupHeaderAndDrawer()
        setupFilterPlaceholders()
        muatIdentitasAwal()
        muatProfilDariD1()
    }

    override fun onResume() {
        super.onResume()
        if (!sessionStore.isLoggedIn()) {
            redirectToLogin()
            return
        }
        muatProfilDariD1()
    }

    private fun redirectToLogin() {
        startActivity(Intent(this, LoginActivity::class.java).apply {
            putExtra("FORCE_LOGIN", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        })
        finish()
    }

    private fun setupContentInsets() {
        val scrollView = binding.scrollDashboard
        val baseBottom = scrollView.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(scrollView) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(bottom = baseBottom + navBars.bottom + dp(12))
            insets
        }
        ViewCompat.requestApplyInsets(scrollView)
    }

    private fun setupHeaderAndDrawer() {
        headerController = PosHeaderController(binding.layoutHeaderPos.root).apply {
            bind(
                title = "E-Parkir POS",
                subtitle = "Mode Fokus Auth & Profil",
                badgeText = "READY",
                isBackNavigation = false,
                onNavClick = {
                    muatProfilDariD1()
                    binding.drawerLayout.openDrawer(GravityCompat.START)
                }
            )
        }

        drawerController = DrawerPosController(
            drawerRoot = binding.layoutDrawerPos.root,
            onMenuSelected = { menuKey ->
                when (menuKey) {
                    "nav_dashboard" -> binding.tvStatusTransaksi.text = "Status: Mode fokus Auth & Profil aktif"
                    "nav_profil_operator" -> profilOperatorLauncher.launch(
                        Intent(this, ProfilOperatorActivity::class.java).apply {
                            putExtra("NAMA_OPERATOR", namaOperatorAktif)
                            putExtra("EMAIL_AKUN", emailOperatorAktif)
                            putExtra("FOTO_PROFIL_PATH", fotoProfilPathAktif)
                            putExtra("FOTO_PROFIL_URL", fotoProfilUrlAktif)
                        }
                    )
                    "nav_printer", "nav_pengaturan_printer" -> {
                        val currentUser = sessionStore.getUser()
                        startActivity(
                            Intent(this, PrinterConfigActivity::class.java).apply {
                                putExtra(PrinterConfigActivity.EXTRA_UID, currentUser?.uid.orEmpty())
                                putExtra(
                                    PrinterConfigActivity.EXTRA_EMAIL,
                                    emailOperatorAktif.ifBlank { currentUser?.email.orEmpty() }
                                )
                                putExtra(PrinterConfigActivity.EXTRA_USERNAME, currentUser?.username.orEmpty())
                                putExtra(
                                    PrinterConfigActivity.EXTRA_FULL_NAME,
                                    namaOperatorAktif.ifBlank { currentUser?.fullName.orEmpty() }
                                )
                                putExtra(PrinterConfigActivity.EXTRA_WORKER_BASE_URL, WorkerApiConfig.BASE_URL)
                            }
                        )
                    }
                    "nav_logout" -> {
                        lifecycleScope.launch {
                            runCatching { authClient.logout() }
                            sessionStore.clearSession()
                            redirectToLogin()
                        }
                    }
                    else -> AlertDialog.Builder(this)
                        .setTitle("Modul Ditangguhkan")
                        .setMessage("Fokus saat ini: Login, Register, Reset Password, Profil Operator, dan Printer v2.")
                        .setPositiveButton("Tutup", null)
                        .show()
                }
                binding.drawerLayout.closeDrawer(GravityCompat.START)
            },
            onDrawerOpened = {
                terapkanIdentitasOperator(namaOperatorAktif, emailOperatorAktif, fotoProfilPathAktif, fotoProfilUrlAktif)
                muatProfilDariD1()
            }
        )
        drawerController?.bind(activeMenuKey = "nav_dashboard")
    }

    private fun setupFilterPlaceholders() {
        binding.btnFilterSemua.setOnClickListener {
            binding.tvStatusTransaksi.text = "Status: Modul parkir dinonaktifkan sementara"
        }
        binding.btnFilterMasuk.setOnClickListener {
            binding.tvStatusTransaksi.text = "Status: Modul parkir dinonaktifkan sementara"
        }
        binding.btnFilterKeluar.setOnClickListener {
            binding.tvStatusTransaksi.text = "Status: Modul parkir dinonaktifkan sementara"
        }
        binding.tvStatusTransaksi.text = "Status: Fokus Auth & Profil aktif"
    }

    private fun muatIdentitasAwal() {
        val user = sessionStore.getUser()
        val uid = user?.uid.orEmpty().trim()
        val prefs = getSharedPreferences("eparkir_operator_prefs", MODE_PRIVATE)
        val namaAwal = user?.fullName.orEmpty().trim()
            .ifBlank { if (uid.isNotBlank()) prefs.getString("nama_$uid", "").orEmpty().trim() else "" }
        val emailAwal = user?.email.orEmpty().trim()
        val fotoPref = if (uid.isNotBlank()) prefs.getString("foto_profil_$uid", "").orEmpty().trim() else ""
        val fotoUrlPref = user?.fotoProfilUrl.orEmpty().trim()
            .ifBlank { if (uid.isNotBlank()) prefs.getString("foto_profil_url_$uid", "").orEmpty().trim() else "" }
        val pathValid = if (fotoPref.isNotBlank() && File(fotoPref).exists()) fotoPref else ""
        terapkanIdentitasOperator(namaAwal, emailAwal, pathValid, fotoUrlPref)
    }

    private fun muatProfilDariD1() {
        val user = sessionStore.getUser()
        val uid = user?.uid.orEmpty().trim()
        val email = emailOperatorAktif.ifBlank { user?.email.orEmpty().trim() }
        if (uid.isBlank() && email.isBlank()) return

        lifecycleScope.launch {
            val res = authClient.getProfile(uid = uid, email = email)
            if (isFinishing || isDestroyed || !res.ok || res.user == null) return@launch
            val dbUser = res.user
            terapkanIdentitasOperator(
                nama = dbUser.fullName.ifBlank { namaOperatorAktif },
                email = dbUser.email.ifBlank { emailOperatorAktif },
                fotoPath = fotoProfilPathAktif,
                fotoUrl = dbUser.fotoProfilUrl
            )
        }
    }

    private fun terapkanIdentitasOperator(
        nama: String,
        email: String,
        fotoPath: String,
        fotoUrl: String
    ) {
        namaOperatorAktif = nama.trim().ifBlank { namaOperatorAktif }
        emailOperatorAktif = email.trim().ifBlank { emailOperatorAktif }
        fotoProfilPathAktif = fotoPath.trim()
        fotoProfilUrlAktif = fotoUrl.trim()

        binding.tvAkunInfo.text = when {
            namaOperatorAktif.isNotBlank() && emailOperatorAktif.isNotBlank() -> "$namaOperatorAktif • $emailOperatorAktif"
            namaOperatorAktif.isNotBlank() -> namaOperatorAktif
            emailOperatorAktif.isNotBlank() -> emailOperatorAktif
            else -> "Operator: -"
        }

        val drawerRoot = binding.layoutDrawerPos.root
        drawerController?.setOperatorInfo(nama = namaOperatorAktif, email = emailOperatorAktif)
        drawerRoot.findViewById<TextView>(R.id.tv_drawer_nama)?.text = namaOperatorAktif
        drawerRoot.findViewById<TextView>(R.id.tv_drawer_email)?.text = emailOperatorAktif

        drawerRoot.findViewById<ImageView>(R.id.iv_drawer_avatar)?.let { ivFoto ->
            val bmp = muatBitmapAman(fotoProfilPathAktif.ifBlank { fotoProfilUrlAktif })
            if (bmp != null) {
                ivFoto.setPadding(0, 0, 0, 0)
                ivFoto.clearColorFilter()
                ivFoto.imageTintList = null
                ivFoto.scaleType = ImageView.ScaleType.CENTER_CROP
                ivFoto.setImageBitmap(bmp)
            } else {
                val pad = dp(12)
                ivFoto.setPadding(pad, pad, pad, pad)
                ivFoto.scaleType = ImageView.ScaleType.CENTER_INSIDE
                ivFoto.setImageResource(android.R.drawable.ic_menu_camera)
                ivFoto.setColorFilter(Color.parseColor("#38BDF8"))
            }
        }
    }

    private fun muatBitmapAman(sumber: String): Bitmap? {
        val bersih = sumber.trim()
        if (bersih.isBlank()) return null

        val file = File(bersih)
        if (file.exists() && file.length() > 0L) {
            return BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = 2 })
        }

        if (bersih.startsWith("http://", true) || bersih.startsWith("https://", true)) {
            val uid = sessionStore.getUser()?.uid.orEmpty().trim().ifBlank { "default_operator" }
            val cacheFile = File(File(cacheDir, "operator_avatars"), "avatar_$uid.jpg")
            if (cacheFile.exists() && cacheFile.length() > 0L) {
                return BitmapFactory.decodeFile(cacheFile.absolutePath, BitmapFactory.Options().apply { inSampleSize = 2 })
            }
            if (downloadUrlInFlight != bersih) {
                downloadUrlInFlight = bersih
                lifecycleScope.launch {
                    val ok = withContext(Dispatchers.IO) { FotoStorageClient.downloadKeFile(bersih, cacheFile) }
                    if (downloadUrlInFlight == bersih) downloadUrlInFlight = ""
                    if (!isFinishing && !isDestroyed && ok && cacheFile.exists() && cacheFile.length() > 0L) {
                        terapkanIdentitasOperator(namaOperatorAktif, emailOperatorAktif, cacheFile.absolutePath, bersih)
                    }
                }
            }
            return null
        }

        val rawBase64 = if (bersih.startsWith("data:image", true)) bersih.substringAfter(",", "") else bersih
        if (rawBase64.length > 100) {
            return runCatching {
                val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        }
        return null
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
