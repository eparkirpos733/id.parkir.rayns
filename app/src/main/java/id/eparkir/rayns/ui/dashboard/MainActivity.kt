package id.eparkir.rayns.ui.dashboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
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
import id.eparkir.rayns.data.auth.LicenseStatusResult
import id.eparkir.rayns.databinding.ActivityMainBinding
import id.eparkir.rayns.navigation.DrawerPosController
import id.eparkir.rayns.navigation.PosRouteRegistry
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.ui.auth.LoginActivity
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
    private var licenseLockDialog: AlertDialog? = null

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
            cekStatusLisensi()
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
        cekStatusLisensi()
    }

    override fun onResume() {
        super.onResume()
        if (!sessionStore.isLoggedIn()) {
            redirectToLogin()
            return
        }
        muatProfilDariD1()
        cekStatusLisensi()
    }

    override fun onDestroy() {
        licenseLockDialog?.dismiss()
        licenseLockDialog = null
        super.onDestroy()
    }

    private fun cekStatusLisensi() {
        lifecycleScope.launch {
            val status = runCatching { authClient.getLicenseStatus() }.getOrNull() ?: return@launch
            if (isFinishing || isDestroyed || !status.ok) return@launch
            if (status.locked) {
                tampilkanDialogLisensiTerkunci(status)
            } else {
                licenseLockDialog?.dismiss()
                licenseLockDialog = null
            }
        }
    }

    private fun shapeBg(
        fillColor: Int,
        radiusDp: Float,
        strokeColor: Int? = null,
        strokeWidthDp: Int = 0
    ): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fillColor)
            cornerRadius = radiusDp * resources.displayMetrics.density
            if (strokeColor != null && strokeWidthDp > 0) {
                setStroke((strokeWidthDp * resources.displayMetrics.density).toInt(), strokeColor)
            }
        }

    private fun tampilkanDialogLisensiTerkunci(status: LicenseStatusResult) {
        if (licenseLockDialog?.isShowing == true) return

        val info = status.paymentInfo
        val dialogView = layoutInflater.inflate(R.layout.dialog_license_locked, null)

        val rootLayout = dialogView.findViewById<View>(R.id.layout_license_root)
        val tvBadge = dialogView.findViewById<TextView>(R.id.tv_license_badge)
        val tvTitle = dialogView.findViewById<TextView>(R.id.tv_license_title)
        val tvMessage = dialogView.findViewById<TextView>(R.id.tv_license_message)
        val metaLayout = dialogView.findViewById<View>(R.id.layout_license_meta)
        val tvMeta = dialogView.findViewById<TextView>(R.id.tv_license_meta)
        val cardQris = dialogView.findViewById<View>(R.id.card_license_qris)
        val ivQris = dialogView.findViewById<ImageView>(R.id.iv_license_qris)
        val btnCopy = dialogView.findViewById<Button>(R.id.btn_license_copy)
        val btnLogout = dialogView.findViewById<Button>(R.id.btn_license_logout)
        val btnWa = dialogView.findViewById<Button>(R.id.btn_license_wa)

        rootLayout.background = shapeBg(
            fillColor = Color.parseColor("#061830"),
            radiusDp = 18f,
            strokeColor = Color.parseColor("#0EA5E9"),
            strokeWidthDp = 2
        )
        tvBadge.background = shapeBg(
            fillColor = Color.parseColor("#33F43F5E"),
            radiusDp = 999f
        )
        metaLayout.background = shapeBg(
            fillColor = Color.parseColor("#0B2344"),
            radiusDp = 12f,
            strokeColor = Color.parseColor("#1E3A5F"),
            strokeWidthDp = 1
        )
        cardQris.background = shapeBg(
            fillColor = Color.WHITE,
            radiusDp = 12f
        )
        btnWa.background = shapeBg(
            fillColor = Color.parseColor("#22D3EE"),
            radiusDp = 10f
        )

        tvBadge.text = status.reason.ifBlank { "LICENSE_LOCKED" }
        tvTitle.text = status.popup.title
        tvMessage.text = status.popup.message

        val metaLines = buildList {
            if (status.reason.isNotBlank()) add("Alasan: ${status.reason}")
            val bankLine = listOf(info.bankName, info.accountNumber, info.accountName)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            if (bankLine.isNotBlank()) add("Rekening: $bankLine")
            if (info.whatsappAdmin.isNotBlank()) add("WA Admin: ${info.whatsappAdmin}")
            if (info.supportEmail.isNotBlank()) add("Email: ${info.supportEmail}")
        }
        tvMeta.text = if (metaLines.isNotEmpty()) {
            metaLines.joinToString("\n")
        } else {
            "Hubungi admin untuk info pembayaran."
        }

        val qrisUrl = info.qrisImageUrl.trim()
        if (qrisUrl.startsWith("http://", true) || qrisUrl.startsWith("https://", true)) {
            val cacheFile = File(File(cacheDir, "billing_qris"), "qris_license.jpg")
            val cachedBmp = if (cacheFile.exists() && cacheFile.length() > 0L) {
                BitmapFactory.decodeFile(cacheFile.absolutePath)
            } else {
                null
            }
            if (cachedBmp != null) {
                ivQris.setImageBitmap(cachedBmp)
                cardQris.visibility = View.VISIBLE
            }
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) {
                    FotoStorageClient.downloadKeFile(qrisUrl, cacheFile)
                }
                if (!isFinishing && !isDestroyed && ok && cacheFile.exists() && cacheFile.length() > 0L) {
                    val bmp = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(cacheFile.absolutePath) }
                    if (bmp != null) {
                        ivQris.setImageBitmap(bmp)
                        cardQris.visibility = View.VISIBLE
                    }
                }
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        btnCopy.visibility = if (info.accountNumber.isNotBlank()) View.VISIBLE else View.GONE
        btnCopy.setOnClickListener {
            val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
            cm?.setPrimaryClip(ClipData.newPlainText("rekening", info.accountNumber))
            Toast.makeText(this, "Nomor rekening disalin", Toast.LENGTH_SHORT).show()
        }

        val waDigits = info.whatsappAdmin.replace(Regex("[^0-9]"), "")
        if (waDigits.isNotBlank()) {
            val waNormalized = if (waDigits.startsWith("0")) "62${waDigits.drop(1)}" else waDigits
            val currentUser = sessionStore.getUser()
            val operatorLabel = namaOperatorAktif.ifBlank { currentUser?.fullName.orEmpty() }
            val emailLabel = emailOperatorAktif.ifBlank { currentUser?.email.orEmpty() }
            val prefillText = Uri.encode(
                "Halo Admin E-Parkir, lisensi akun ${emailLabel.ifBlank { operatorLabel }} (${status.reason.ifBlank { "LOCKED" }}) terkunci. Mohon info aktivasi."
            )
            btnWa.text = "WA Admin"
            btnWa.setOnClickListener {
                runCatching {
                    val uri = Uri.parse("https://wa.me/$waNormalized?text=$prefillText")
                    startActivity(Intent(Intent.ACTION_VIEW, uri))
                }
            }
        } else {
            btnWa.text = "Cek Ulang"
            btnWa.setOnClickListener { cekStatusLisensi() }
        }

        btnLogout.setOnClickListener {
            dialog.dismiss()
            licenseLockDialog = null
            lifecycleScope.launch {
                runCatching { authClient.logout() }
                sessionStore.clearSession()
                redirectToLogin()
            }
        }

        licenseLockDialog = dialog.apply { show() }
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
                title = getString(R.string.header_pos_title),
                subtitle = getString(R.string.header_pos_subtitle_auth_focus),
                badgeText = getString(R.string.header_badge_ready),
                isBackNavigation = false,
                onNavClick = {
                    muatProfilDariD1()
                    cekStatusLisensi()
                    binding.drawerLayout.openDrawer(GravityCompat.START)
                }
            )
        }

        drawerController = DrawerPosController(
            drawerRoot = binding.layoutDrawerPos.root,
            onMenuSelected = { menuKey ->
                when (menuKey) {
                    "nav_dashboard" -> binding.tvStatusTransaksi.text = getString(R.string.main_status_auth_focus_active)
                    "nav_logout" -> {
                        lifecycleScope.launch {
                            runCatching { authClient.logout() }
                            sessionStore.clearSession()
                            redirectToLogin()
                        }
                    }
                    else -> {
                        val currentUser = sessionStore.getUser()
                        val routeIntent = PosRouteRegistry.intentFor(
                            context = this,
                            menuKey = menuKey,
                            operator = PosRouteRegistry.OperatorContext(
                                uid = currentUser?.uid.orEmpty(),
                                email = emailOperatorAktif.ifBlank { currentUser?.email.orEmpty() },
                                username = currentUser?.username.orEmpty(),
                                fullName = namaOperatorAktif.ifBlank { currentUser?.fullName.orEmpty() },
                                fotoPath = fotoProfilPathAktif,
                                fotoUrl = fotoProfilUrlAktif
                            )
                        )
                        if (routeIntent != null) {
                            if (menuKey == "nav_profil_operator") {
                                profilOperatorLauncher.launch(routeIntent)
                            } else {
                                startActivity(routeIntent)
                            }
                        } else {
                            AlertDialog.Builder(this)
                                .setTitle(getString(R.string.main_dialog_suspended_title))
                                .setMessage(getString(R.string.main_dialog_suspended_message))
                                .setPositiveButton(getString(R.string.main_dialog_close), null)
                                .show()
                        }
                    }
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
        val disabledMsg = getString(R.string.main_status_parking_disabled)
        binding.btnFilterSemua.setOnClickListener {
            binding.tvStatusTransaksi.text = disabledMsg
        }
        binding.btnFilterMasuk.setOnClickListener {
            binding.tvStatusTransaksi.text = disabledMsg
        }
        binding.btnFilterKeluar.setOnClickListener {
            binding.tvStatusTransaksi.text = disabledMsg
        }
        binding.tvStatusTransaksi.text = getString(R.string.main_status_auth_focus_short)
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
            namaOperatorAktif.isNotBlank() && emailOperatorAktif.isNotBlank() ->
                getString(R.string.main_operator_name_email, namaOperatorAktif, emailOperatorAktif)
            namaOperatorAktif.isNotBlank() -> namaOperatorAktif
            emailOperatorAktif.isNotBlank() -> emailOperatorAktif
            else -> getString(R.string.main_operator_empty)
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
