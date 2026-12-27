package id.eparkir.rayns

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.card.MaterialCardView
import id.eparkir.rayns.auth.AuthManager
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.databinding.ActivityMainBinding
import id.eparkir.rayns.keluar.DetailKendaraanKeluarActivity
import id.eparkir.rayns.keluar.KeluarParkirActivity
import id.eparkir.rayns.laporan.LaporanPeriodeActivity
import id.eparkir.rayns.masuk.DetailKendaraanMasukActivity
import id.eparkir.rayns.masuk.MasukParkirActivity
import id.eparkir.rayns.masuk.config.MasukFirebaseStore
import id.eparkir.rayns.navigation.DrawerPosController
import id.eparkir.rayns.network.NetworkStatusHelper
import id.eparkir.rayns.notification.PosNotificationHelper
import id.eparkir.rayns.pembayaran.DaftarPembayaranActivity
import id.eparkir.rayns.perangkat.PerangkatPosPrinterActivity
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.tarif.MasterTarifActivity
import id.eparkir.rayns.template.DaftarTemplateStrukActivity
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.NumberFormat
import java.util.Locale

data class KendaraanLogItem(
    val id: String = "",
    val platNomor: String = "",
    val jenisKendaraan: String = "",
    val waktu: String = "",
    val waktuMasuk: String = "",
    val kodeBarcode: String = "",
    val formatBarcode: String = "",
    val fotoKendaraanUrl: String = "",
    val fotoKeluarUrl: String = "",
    val fotoKendaraanBase64: String = "",
    val gate: String = "",
    val namaLokasi: String = "",
    val tarif: Long = 0L,
    val status: String = "MASUK"
)

class MainActivity : BaseActivity() {

    private enum class ModeTampilan { SEMUA, MASUK, KELUAR }

    private val actionUsbPermission = "id.eparkir.rayns.USB_PERMISSION"

    private lateinit var binding: ActivityMainBinding
    private var authManager: AuthManager? = null
    private lateinit var masukStore: MasukFirebaseStore
    private var headerController: PosHeaderController? = null
    private var drawerController: DrawerPosController? = null

    private var dendaTiketHilang = 0L

    private val daftarMasuk = mutableListOf<KendaraanLogItem>()
    private val daftarKeluar = mutableListOf<KendaraanLogItem>()

    private var modeTampilanAktif = ModeTampilan.SEMUA
    private var kendaraanAktifCount = 0
    private var masukShiftCount = 0
    private var pendapatanShift = 0L

    private var namaOperatorAktif = ""
    private var emailOperatorAktif = ""
    private var fotoProfilPathAktif = ""
    private var fotoProfilUrlAktif = ""
    private var profilFotoDownloadUrlInFlight = ""
    private var profilD1FetchInFlight = false
    private var transaksiFetchInFlight = false
    private var izinSudahDiproses = false
    private var skipD1OverwriteUntilMs = 0L
    private var pendingKeluarIds = setOf<String>()
    private var pendingKeluarPlats = setOf<String>()

    private val rupiahFormatter = NumberFormat.getNumberInstance(Locale("id", "ID"))
    private val mainHandler = Handler(Looper.getMainLooper())
    private var previousExceptionHandler: Thread.UncaughtExceptionHandler? = null

    override fun applySystemBarInsetsToContent(): Boolean = false

    private val pollRunnable = object : Runnable {
        override fun run() {
            if (!isFinishing && !isDestroyed) {
                muatDataKendaraanDariD1(forceRefresh = false)
                mainHandler.postDelayed(this, 15_000L)
            }
        }
    }

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) runCatching { PosNotificationHelper.ensureChannel(this) }
        mintaIzinKameraAtauUsbBerikutnya()
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> mintaIzinUsbJikaTerpasang() }

    private val detailKeluarLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        val dihapus = data.getBooleanExtra("DIHAPUS", false)
        val idEdit = data.getStringExtra("TRANSAKSI_ID").orEmpty().trim()
        val platEdit = data.getStringExtra("PLAT_NOMOR").orEmpty().trim()

        if (dihapus) {
            daftarKeluar.removeAll {
                (idEdit.isNotBlank() && it.id == idEdit) ||
                    (platEdit.isNotBlank() && it.platNomor.equals(platEdit, ignoreCase = true))
            }
            pendingKeluarIds = pendingKeluarIds - idEdit
            pendingKeluarPlats = pendingKeluarPlats - platEdit.uppercase(Locale.ROOT)
            simpanCacheKeluarLokal()
            masukShiftCount = daftarMasuk.size + daftarKeluar.size
            pendapatanShift = daftarKeluar.sumOf { it.tarif }
            perbaruiTampilanMetrik()
            renderDaftarKeluar()
            return@registerForActivityResult
        }

        if (idEdit.isNotBlank() || platEdit.isNotBlank()) {
            skipD1OverwriteUntilMs = System.currentTimeMillis() + 15_000L
            if (idEdit.isNotBlank()) pendingKeluarIds = pendingKeluarIds + idEdit
            if (platEdit.isNotBlank()) pendingKeluarPlats = pendingKeluarPlats + platEdit.uppercase(Locale.ROOT)

            val tarifBaru = data.getLongExtra("TARIF_PARKIR", -1L)
            val waktuKeluarBaru = data.getStringExtra("WAKTU_KELUAR").orEmpty().trim()
            val waktuMasukBaru = data.getStringExtra("WAKTU_MASUK").orEmpty().trim()
            val jenisBaru = data.getStringExtra("JENIS_KENDARAAN").orEmpty().trim()

            val idx = daftarKeluar.indexOfFirst {
                (idEdit.isNotBlank() && it.id == idEdit) ||
                    (platEdit.isNotBlank() && it.platNomor.equals(platEdit, ignoreCase = true))
            }
            if (idx >= 0) {
                val lama = daftarKeluar[idx]
                daftarKeluar[idx] = lama.copy(
                    platNomor = platEdit.ifBlank { lama.platNomor },
                    jenisKendaraan = jenisBaru.ifBlank { lama.jenisKendaraan },
                    waktu = waktuKeluarBaru.ifBlank { lama.waktu },
                    waktuMasuk = waktuMasukBaru.ifBlank { lama.waktuMasuk },
                    tarif = if (tarifBaru >= 0L) tarifBaru else lama.tarif
                )
                simpanCacheKeluarLokal()
                pendapatanShift = daftarKeluar.sumOf { it.tarif }
                perbaruiTampilanMetrik()
                renderDaftarKeluar()
            }
        }
    }

    private val profilOperatorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            val uid = authManager?.uidAktif().orEmpty().trim()
            val namaBaru = data?.getStringExtra("NAMA_OPERATOR").orEmpty().trim()
            val emailBaru = data?.getStringExtra("EMAIL_AKUN").orEmpty().trim()
            val fotoBaru = data?.getStringExtra("FOTO_PROFIL_PATH").orEmpty().trim()
            val fotoUrlBaru = data?.getStringExtra("FOTO_PROFIL_URL").orEmpty().trim()

            if (uid.isNotBlank()) {
                val editor = getSharedPreferences("eparkir_operator_prefs", MODE_PRIVATE).edit()
                if (namaBaru.isNotBlank()) editor.putString("nama_$uid", namaBaru)
                if (emailBaru.isNotBlank()) editor.putString("email_$uid", emailBaru)
                if (fotoBaru.isNotBlank()) editor.putString("foto_profil_$uid", fotoBaru)
                if (fotoUrlBaru.isNotBlank()) editor.putString("foto_profil_url_$uid", fotoUrlBaru)
                editor.apply()
            }

            terapkanIdentitasOperator(
                nama = namaBaru.ifBlank { namaOperatorAktif },
                email = emailBaru.ifBlank { emailOperatorAktif },
                fotoPath = fotoBaru.ifBlank { fotoProfilPathAktif },
                fotoUrl = fotoUrlBaru.ifBlank { fotoProfilUrlAktif }
            )
            muatInfoProfilOperator(fetchD1 = true)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        pasangPenangkapCrashLokal()
        super.onCreate(savedInstanceState)

        try {
            val manager = AuthManager(this)
            authManager = manager
            masukStore = MasukFirebaseStore(context = this)

            if (!manager.sudahLoginOperator()) {
                startActivity(Intent(this, LoginActivity::class.java).apply {
                    putExtra("FORCE_LOGIN", true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                })
                finish()
                return
            }

            binding = ActivityMainBinding.inflate(layoutInflater)
            setContentView(binding.root)

            tampilkanLogTerakhirJikaAda()
            binding.tvStatusTransaksi.text = "Status: Memulai dashboard..."

            setupContentInsets()
            setupDrawer()
            setupFilterButtons()
            setupOperatorHeader()
            muatCacheKeluarLokal()
            terapkanModeTampilan(ModeTampilan.SEMUA)
            perbaruiTampilanMetrik()
            renderDaftarMasuk()
            renderDaftarKeluar()
            muatInfoProfilOperator(fetchD1 = true)
            terapkanHasilKeluarDariIntent(intent)
            muatDataKendaraanDariD1(forceRefresh = true)

            if (!runCatching { NetworkStatusHelper.isNetworkAvailable(this) }.getOrDefault(true)) {
                binding.tvStatusTransaksi.text = "Status: Mode offline / cek koneksi jaringan"
            }

            if (!izinSudahDiproses) {
                izinSudahDiproses = true
                mainHandler.postDelayed({
                    if (!isFinishing && !isDestroyed) mintaIzinSaatAplikasiDibuka()
                }, 400L)
            }
        } catch (e: Throwable) {
            catatDanTampilkanError("onCreate", e)
        }
    }

    private fun cacheKeyOperator(): String {
        val uid = authManager?.uidAktif().orEmpty().trim()
        val email = authManager?.emailAktif().orEmpty().trim().lowercase(Locale.ROOT)
        return (uid.ifBlank { email }.ifBlank { "default" }).replace(Regex("[^A-Za-z0-9_-]"), "_")
    }

    private fun simpanCacheKeluarLokal() {
        runCatching {
            val arr = JSONArray()
            daftarKeluar.forEach { item ->
                arr.put(JSONObject().apply {
                    put("id", item.id)
                    put("platNomor", item.platNomor)
                    put("jenisKendaraan", item.jenisKendaraan)
                    put("waktu", item.waktu)
                    put("waktuMasuk", item.waktuMasuk)
                    put("kodeBarcode", item.kodeBarcode)
                    put("fotoKeluarUrl", item.fotoKeluarUrl)
                    put("gate", item.gate)
                    put("namaLokasi", item.namaLokasi)
                    put("tarif", item.tarif)
                    put("status", item.status)
                })
            }
            getSharedPreferences("eparkir_keluar_cache", MODE_PRIVATE)
                .edit()
                .putString("items_${cacheKeyOperator()}", arr.toString())
                .apply()
        }
    }

    private fun muatCacheKeluarLokal() {
        runCatching {
            val raw = getSharedPreferences("eparkir_keluar_cache", MODE_PRIVATE)
                .getString("items_${cacheKeyOperator()}", "[]").orEmpty()
            val arr = JSONArray(raw)
            if (arr.length() == 0) return
            val loaded = mutableListOf<KendaraanLogItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val plat = obj.optString("platNomor").trim()
                if (id.isBlank() && plat.isBlank()) continue
                loaded.add(
                    KendaraanLogItem(
                        id = id,
                        platNomor = plat,
                        jenisKendaraan = obj.optString("jenisKendaraan"),
                        waktu = obj.optString("waktu"),
                        waktuMasuk = obj.optString("waktuMasuk"),
                        kodeBarcode = obj.optString("kodeBarcode"),
                        fotoKeluarUrl = obj.optString("fotoKeluarUrl"),
                        gate = obj.optString("gate"),
                        namaLokasi = obj.optString("namaLokasi"),
                        tarif = obj.optLong("tarif", 0L),
                        status = "KELUAR"
                    )
                )
            }
            if (loaded.isNotEmpty() && daftarKeluar.isEmpty()) {
                daftarKeluar.addAll(loaded)
                pendapatanShift = daftarKeluar.sumOf { it.tarif }
                masukShiftCount = daftarMasuk.size + daftarKeluar.size
            }
        }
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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        terapkanHasilKeluarDariIntent(intent)
        muatInfoProfilOperator(fetchD1 = true)
        muatDataKendaraanDariD1(forceRefresh = true)
    }

    private fun terapkanHasilKeluarDariIntent(src: Intent?) {
        val idKeluar = src?.getStringExtra("KELUAR_BERHASIL_ID").orEmpty().trim()
        val platKeluar = src?.getStringExtra("KELUAR_BERHASIL_PLAT").orEmpty().trim()
        if (idKeluar.isBlank() && platKeluar.isBlank()) return

        skipD1OverwriteUntilMs = System.currentTimeMillis() + 15_000L
        if (idKeluar.isNotBlank()) pendingKeluarIds = pendingKeluarIds + idKeluar
        if (platKeluar.isNotBlank()) pendingKeluarPlats = pendingKeluarPlats + platKeluar.uppercase(Locale.ROOT)

        val cocok = daftarMasuk.firstOrNull {
            (idKeluar.isNotBlank() && it.id == idKeluar) ||
                (platKeluar.isNotBlank() && it.platNomor.equals(platKeluar, ignoreCase = true))
        }
        daftarMasuk.removeAll {
            (idKeluar.isNotBlank() && it.id == idKeluar) ||
                (platKeluar.isNotBlank() && it.platNomor.equals(platKeluar, ignoreCase = true))
        }

        val tarif = src?.getLongExtra("KELUAR_BERHASIL_TARIF", 0L) ?: 0L
        val itemKeluar = KendaraanLogItem(
            id = idKeluar.ifBlank { cocok?.id.orEmpty() },
            platNomor = platKeluar.ifBlank { cocok?.platNomor.orEmpty() },
            jenisKendaraan = src?.getStringExtra("KELUAR_BERHASIL_JENIS").orEmpty().ifBlank { cocok?.jenisKendaraan.orEmpty() },
            waktu = src?.getStringExtra("KELUAR_BERHASIL_KELUAR").orEmpty(),
            waktuMasuk = src?.getStringExtra("KELUAR_BERHASIL_MASUK").orEmpty().ifBlank { cocok?.waktuMasuk.orEmpty() },
            gate = src?.getStringExtra("KELUAR_BERHASIL_GATE").orEmpty().ifBlank { cocok?.gate.orEmpty() },
            namaLokasi = src?.getStringExtra("KELUAR_BERHASIL_LOKASI").orEmpty().ifBlank { cocok?.namaLokasi.orEmpty() },
            fotoKeluarUrl = src?.getStringExtra("KELUAR_BERHASIL_FOTO_URL").orEmpty(),
            tarif = tarif,
            status = "KELUAR"
        )
        if (itemKeluar.id.isNotBlank() || itemKeluar.platNomor.isNotBlank()) {
            daftarKeluar.removeAll {
                (it.id == itemKeluar.id && it.id.isNotBlank()) ||
                    (it.platNomor.equals(itemKeluar.platNomor, ignoreCase = true) && it.platNomor.isNotBlank())
            }
            daftarKeluar.add(0, itemKeluar)
            simpanCacheKeluarLokal()
        }

        kendaraanAktifCount = daftarMasuk.size
        masukShiftCount = daftarMasuk.size + daftarKeluar.size
        pendapatanShift = daftarKeluar.sumOf { it.tarif }
        perbaruiTampilanMetrik()
        renderDaftarMasuk()
        renderDaftarKeluar()
    }

    override fun onResume() {
        super.onResume()
        try {
            val manager = authManager ?: AuthManager(this).also { authManager = it }
            if (!::masukStore.isInitialized) masukStore = MasukFirebaseStore(context = this)
            if (!manager.sudahLoginOperator()) {
                startActivity(Intent(this, LoginActivity::class.java).apply {
                    putExtra("FORCE_LOGIN", true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                })
                finish()
                return
            }
            muatCacheKeluarLokal()
            perbaruiTampilanMetrik()
            renderDaftarKeluar()
            muatInfoProfilOperator(fetchD1 = true)
            muatDataKendaraanDariD1(forceRefresh = false)
            mainHandler.removeCallbacks(pollRunnable)
            mainHandler.postDelayed(pollRunnable, 15_000L)
        } catch (e: Throwable) {
            catatDanTampilkanError("onResume", e)
        }
    }

    override fun onPause() {
        mainHandler.removeCallbacks(pollRunnable)
        super.onPause()
    }

    private fun pasangPenangkapCrashLokal() {
        if (!BuildConfig.DEBUG || previousExceptionHandler != null) return
        previousExceptionHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val topFrame = throwable.stackTrace.firstOrNull()?.toString().orEmpty()
                File(cacheDir, "last_crash.txt").writeText("${throwable.javaClass.simpleName}: ${throwable.message.orEmpty()} | $topFrame")
            }
            previousExceptionHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun tampilkanLogTerakhirJikaAda() {
        if (!BuildConfig.DEBUG) return
        runCatching {
            val fileCrash = File(cacheDir, "last_crash.txt")
            if (fileCrash.exists()) {
                val isi = fileCrash.readText().trim()
                if (isi.isNotBlank()) {
                    Toast.makeText(this, "Crash terakhir: $isi", Toast.LENGTH_LONG).show()
                    fileCrash.delete()
                }
            }
        }
    }

    private fun catatDanTampilkanError(lokasi: String, e: Throwable) {
        val topFrame = e.stackTrace.firstOrNull()?.toString().orEmpty()
        val pesan = if (BuildConfig.DEBUG) {
            "$lokasi -> ${e.javaClass.simpleName}: ${e.message.orEmpty()} ($topFrame)"
        } else {
            "Terjadi kendala memuat dashboard. Silakan coba lagi."
        }
        if (BuildConfig.DEBUG) {
            runCatching { File(cacheDir, "last_crash.txt").writeText(pesan) }
        }
        if (::binding.isInitialized) binding.tvStatusTransaksi.text = "Error: $pesan"
        Toast.makeText(this, pesan, Toast.LENGTH_LONG).show()
    }

    private fun mintaIzinSaatAplikasiDibuka() {
        runCatching { PosNotificationHelper.ensureChannel(this) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val notifGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!notifGranted) {
                runCatching { notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }
                    .onFailure { mintaIzinKameraAtauUsbBerikutnya() }
                return
            }
        }
        mintaIzinKameraAtauUsbBerikutnya()
    }

    private fun mintaIzinKameraAtauUsbBerikutnya() {
        if (isFinishing || isDestroyed) return
        val cameraGranted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!cameraGranted) {
            runCatching { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) }
                .onFailure { mintaIzinUsbJikaTerpasang() }
            return
        }
        mintaIzinUsbJikaTerpasang()
    }

    private fun mintaIzinUsbJikaTerpasang() {
        if (isFinishing || isDestroyed) return
        runCatching {
            val usbManager = getSystemService(USB_SERVICE) as? UsbManager ?: return
            val device: UsbDevice? = usbManager.deviceList.values.firstOrNull { dev ->
                (0 until dev.interfaceCount).any { idx ->
                    val intf = dev.getInterface(idx)
                    (0 until intf.endpointCount).any { epIdx ->
                        val ep = intf.getEndpoint(epIdx)
                        ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK && ep.direction == UsbConstants.USB_DIR_OUT
                    }
                }
            } ?: usbManager.deviceList.values.firstOrNull()

            if (device != null && !usbManager.hasPermission(device)) {
                val intent = Intent(actionUsbPermission).apply { setPackage(packageName) }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT else PendingIntent.FLAG_UPDATE_CURRENT
                usbManager.requestPermission(device, PendingIntent.getBroadcast(this, 0, intent, flags))
            }
        }
    }

    private fun setupFilterButtons() {
        binding.btnFilterSemua.setOnClickListener { terapkanModeTampilan(ModeTampilan.SEMUA) }
        binding.btnFilterMasuk.setOnClickListener { terapkanModeTampilan(ModeTampilan.MASUK) }
        binding.btnFilterKeluar.setOnClickListener { terapkanModeTampilan(ModeTampilan.KELUAR) }
    }

    private fun terapkanModeTampilan(mode: ModeTampilan) {
        modeTampilanAktif = mode
        when (mode) {
            ModeTampilan.SEMUA -> {
                binding.layerKendaraanMasuk.visibility = View.VISIBLE
                binding.layerKendaraanKeluar.visibility = View.VISIBLE
                binding.layerKendaraanMasuk.strokeColor = Color.parseColor("#1E293B")
                binding.layerKendaraanKeluar.strokeColor = Color.parseColor("#1E293B")
            }
            ModeTampilan.MASUK -> {
                binding.layerKendaraanMasuk.visibility = View.VISIBLE
                binding.layerKendaraanKeluar.visibility = View.GONE
                binding.layerKendaraanMasuk.strokeColor = Color.parseColor("#0284C7")
            }
            ModeTampilan.KELUAR -> {
                binding.layerKendaraanMasuk.visibility = View.GONE
                binding.layerKendaraanKeluar.visibility = View.VISIBLE
                binding.layerKendaraanKeluar.strokeColor = Color.parseColor("#0284C7")
            }
        }
        perbaruiGayaTombolFilter()
    }

    private fun perbaruiGayaTombolFilter() {
        val aktifBg = Color.parseColor("#0284C7")
        val nonAktifBg = Color.parseColor("#111827")
        val aktifText = Color.parseColor("#FFFFFF")
        val nonAktifText = Color.parseColor("#CBD5E1")
        val aktifStroke = Color.parseColor("#0284C7")
        val nonAktifStroke = Color.parseColor("#334155")

        listOf(
            binding.btnFilterSemua to ModeTampilan.SEMUA,
            binding.btnFilterMasuk to ModeTampilan.MASUK,
            binding.btnFilterKeluar to ModeTampilan.KELUAR
        ).forEach { (btn, mode) ->
            val aktif = modeTampilanAktif == mode
            btn.setBackgroundColor(if (aktif) aktifBg else nonAktifBg)
            btn.setTextColor(if (aktif) aktifText else nonAktifText)
            btn.strokeColor = ColorStateList.valueOf(if (aktif) aktifStroke else nonAktifStroke)
        }
    }

    private fun setupDrawer() {
        runCatching {
            headerController = PosHeaderController(binding.layoutHeaderPos.root).apply {
                bind(
                    title = "E-Parkir POS",
                    subtitle = "Shift Operasional Aktif",
                    badgeText = "LIVE",
                    isBackNavigation = false,
                    onNavClick = {
                        muatInfoProfilOperator(fetchD1 = true)
                        binding.drawerLayout.openDrawer(GravityCompat.START)
                    }
                )
            }
        }

        runCatching {
            drawerController = DrawerPosController(
                drawerRoot = binding.layoutDrawerPos.root,
                onMenuSelected = { menuKey ->
                    when (menuKey) {
                        "nav_dashboard" -> {
                            terapkanModeTampilan(ModeTampilan.SEMUA)
                            binding.tvStatusTransaksi.text = "Status: Dashboard POS aktif"
                        }
                        "nav_gate_masuk" -> startActivity(Intent(this, MasukParkirActivity::class.java))
                        "nav_gate_keluar" -> startActivity(Intent(this, KeluarParkirActivity::class.java))
                        "nav_kendaraan_area" -> tampilkanInfoDialog("Kendaraan di Area (In-House)", "Kendaraan aktif di area saat ini: $kendaraanAktifCount unit.")
                        "nav_member_langganan" -> tampilkanInfoDialog("Member & Langganan", "Modul pengecekan status member / langganan bulanan siap dihubungkan ke database.")
                        "nav_tiket_hilang" -> tampilkanInfoDialog("Tiket Hilang & Denda", "Biaya administrasi / denda tiket hilang saat ini: ${formatRupiah(dendaTiketHilang)}.")
                        "nav_koreksi_transaksi" -> tampilkanInfoDialog("Koreksi / Pembatalan Tiket", "Gunakan fitur ini untuk mencatat koreksi atau pembatalan transaksi secara terdata.")
                        "nav_riwayat_transaksi" -> tampilkanInfoDialog(
                            "Riwayat Transaksi",
                            "Masuk shift ini: $masukShiftCount kendaraan\nKeluar shift ini: ${daftarKeluar.size} kendaraan\nPendapatan shift: ${formatRupiah(pendapatanShift)}"
                        )
                        "nav_rekap_shift" -> tampilkanInfoDialog(
                            "Rekap Shift & Tutup Kasir",
                            "Kendaraan Masuk Aktif: $kendaraanAktifCount\nKendaraan Keluar: ${daftarKeluar.size}\nPendapatan Shift: ${formatRupiah(pendapatanShift)}"
                        )
                        "nav_laporan_periode" -> startActivity(Intent(this, LaporanPeriodeActivity::class.java))
                        "nav_master_tarif" -> startActivity(Intent(this, MasterTarifActivity::class.java))
                        "nav_template_struk", "nav_identitas_lokasi" -> startActivity(Intent(this, DaftarTemplateStrukActivity::class.java))
                        "nav_pengaturan_pembayaran" -> startActivity(Intent(this, DaftarPembayaranActivity::class.java))
                        "nav_perangkat_printer" -> startActivity(Intent(this, PerangkatPosPrinterActivity::class.java))
                        "nav_profil_operator" -> profilOperatorLauncher.launch(
                            Intent(this, ProfilOperatorActivity::class.java).apply {
                                putExtra("NAMA_OPERATOR", namaOperatorAktif)
                                putExtra("EMAIL_AKUN", emailOperatorAktif)
                                putExtra("FOTO_PROFIL_PATH", fotoProfilPathAktif)
                                putExtra("FOTO_PROFIL_URL", fotoProfilUrlAktif)
                            }
                        )
                        "nav_logout" -> {
                            runCatching { authManager?.logoutBersih() }
                            startActivity(Intent(this, LoginActivity::class.java).apply {
                                putExtra("FORCE_LOGIN", true)
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                            })
                            finish()
                        }
                    }
                    binding.drawerLayout.closeDrawer(GravityCompat.START)
                },
                onDrawerOpened = {
                    terapkanIdentitasOperator(
                        nama = namaOperatorAktif,
                        email = emailOperatorAktif,
                        fotoPath = fotoProfilPathAktif,
                        fotoUrl = fotoProfilUrlAktif
                    )
                    muatInfoProfilOperator(fetchD1 = true)
                }
            )
            drawerController?.bind(activeMenuKey = "nav_dashboard")
        }
    }

    private fun muatDataKendaraanDariD1(forceRefresh: Boolean = false) {
        val manager = authManager
        val uid = manager?.uidAktif().orEmpty().trim()
        val email = manager?.emailAktif().orEmpty().trim()
        val token = manager?.tokenAktif().orEmpty().trim()
        val session = masukStore.getOperatorSession(overrideUid = uid, overrideEmail = email)

        masukStore.ambilDaftarMasukDariD1(session) { daftarD1 ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread

                val sekarang = System.currentTimeMillis()
                val lindungiPending = sekarang < skipD1OverwriteUntilMs

                val listMasukBaru = daftarD1
                    .filter { it.id.isNotBlank() }
                    .filter { it.status.uppercase(Locale.ROOT).ifBlank { "MASUK" } != "KELUAR" }
                    .filterNot { item ->
                        lindungiPending && (
                            item.id in pendingKeluarIds ||
                                item.platNomor.uppercase(Locale.ROOT) in pendingKeluarPlats
                            )
                    }
                    .map { item ->
                        KendaraanLogItem(
                            id = item.id,
                            platNomor = item.platNomor,
                            jenisKendaraan = item.jenisKendaraan,
                            waktu = item.waktuMasuk,
                            waktuMasuk = item.waktuMasuk,
                            kodeBarcode = item.kodeBarcode,
                            formatBarcode = item.formatBarcode,
                            fotoKendaraanUrl = item.fotoKendaraanUrl,
                            fotoKeluarUrl = "",
                            fotoKendaraanBase64 = item.fotoKendaraanBase64,
                            gate = item.kodeGate,
                            namaLokasi = item.namaLokasi,
                            tarif = item.tarifAwal,
                            status = "MASUK"
                        )
                    }

                daftarMasuk.clear()
                daftarMasuk.addAll(listMasukBaru)
                kendaraanAktifCount = daftarMasuk.size
                masukShiftCount = daftarMasuk.size + daftarKeluar.size

                perbaruiTampilanMetrik()
                renderDaftarMasuk()
                muatDaftarKeluarDariD1(uid = uid, email = email, token = token, forceRefresh = forceRefresh)
            }
        }
    }

    private fun muatDaftarKeluarDariD1(
        uid: String,
        email: String,
        token: String,
        forceRefresh: Boolean
    ) {
        if (transaksiFetchInFlight && !forceRefresh) return
        transaksiFetchInFlight = true

        Thread {
            val responseBody = runCatching {
                val params = mutableListOf<String>("limit=200")
                if (uid.isNotBlank()) params.add("operator_uid=${URLEncoder.encode(uid, "UTF-8")}")
                if (email.isNotBlank()) params.add("operator_email=${URLEncoder.encode(email, "UTF-8")}")
                val endpoint = WorkerApiConfig.endpoint("/entries/transactions") + "?" + params.joinToString("&")
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android_exit_main")
                    if (token.isNotBlank()) {
                        setRequestProperty("X-Session-Token", token)
                    }
                }
                val code = conn.responseCode
                val text = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else ""
                conn.disconnect()
                if (code in 200..299) text else ""
            }.getOrDefault("")

            runOnUiThread {
                transaksiFetchInFlight = false
                if (isFinishing || isDestroyed) return@runOnUiThread

                val sekarang = System.currentTimeMillis()
                val lindungiPending = sekarang < skipD1OverwriteUntilMs
                var sinkronBerhasil = false

                if (responseBody.isNotBlank()) {
                    val root = runCatching { JSONObject(responseBody) }.getOrNull()
                    val arr = root?.optJSONArray("transactions") ?: root?.optJSONArray("entries")
                    if (arr != null) {
                        sinkronBerhasil = true
                        val mapKeluar = linkedMapOf<String, KendaraanLogItem>()

                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("id", obj.optString("kode_tiket", "")).trim()
                            if (id.isBlank()) continue
                            val statusRow = obj.optString("status", "KELUAR").trim().uppercase(Locale.ROOT)
                            if (statusRow.isNotEmpty() && statusRow != "KELUAR" && statusRow != "SELESAI") continue

                            val totalTagihan = obj.optLong(
                                "total_tagihan",
                                obj.optLong("biaya_parkir", 0L) + obj.optLong("biaya_denda", 0L)
                            )
                            val waktuKeluar = obj.optString("waktu_keluar", "").trim()
                            val waktuMasuk = obj.optString("waktu_masuk", "").trim()
                            val plat = obj.optString("plat_nomor", "").trim()

                            val item = KendaraanLogItem(
                                id = id,
                                platNomor = plat,
                                jenisKendaraan = obj.optString("jenis_kendaraan", "").trim(),
                                waktu = waktuKeluar.ifBlank { waktuMasuk },
                                waktuMasuk = waktuMasuk,
                                kodeBarcode = obj.optString("kode_tiket", "").trim(),
                                formatBarcode = "",
                                fotoKendaraanUrl = "",
                                fotoKeluarUrl = obj.optString("foto_keluar_url", "").trim(),
                                fotoKendaraanBase64 = "",
                                gate = obj.optString("gate_keluar", obj.optString("kode_gate", "")).trim(),
                                namaLokasi = obj.optString("nama_lokasi", "").trim(),
                                tarif = totalTagihan,
                                status = "KELUAR"
                            )
                            mapKeluar[id] = item
                        }

                        if (lindungiPending) {
                            daftarKeluar
                                .filter { it.id in pendingKeluarIds || it.platNomor.uppercase(Locale.ROOT) in pendingKeluarPlats }
                                .forEach { pendingItem ->
                                    val key = pendingItem.id.ifBlank { pendingItem.platNomor.uppercase(Locale.ROOT) }
                                    if (key.isNotBlank() && mapKeluar.keys.none { k -> k == pendingItem.id || mapKeluar[k]?.platNomor.equals(pendingItem.platNomor, true) }) {
                                        mapKeluar[key] = pendingItem
                                    }
                                }
                        } else {
                            pendingKeluarIds = emptySet()
                            pendingKeluarPlats = emptySet()
                        }

                        val listKeluarBaru = mapKeluar.values.toList()
                        if (listKeluarBaru.isNotEmpty() || (!lindungiPending && daftarKeluar.isEmpty())) {
                            daftarKeluar.clear()
                            daftarKeluar.addAll(listKeluarBaru)
                            pendapatanShift = daftarKeluar.sumOf { it.tarif }
                            simpanCacheKeluarLokal()
                        } else if (listKeluarBaru.isEmpty() && daftarKeluar.isNotEmpty() && !lindungiPending) {
                            // Pertahankan cache lokal bila D1 mengembalikan kosong tak terduga;
                            // hapus hanya via aksi Hapus eksplisit di DetailKendaraanKeluarActivity.
                            pendapatanShift = daftarKeluar.sumOf { it.tarif }
                        }
                    }
                }

                masukShiftCount = daftarMasuk.size + daftarKeluar.size
                perbaruiTampilanMetrik()
                renderDaftarKeluar()
                binding.tvStatusTransaksi.text = if (sinkronBerhasil) {
                    "Status: Tersinkron (D1) • Masuk: ${daftarMasuk.size} | Keluar: ${daftarKeluar.size}"
                } else {
                    "Status: Gagal sinkron keluar (D1) • Masuk: ${daftarMasuk.size} | Keluar: ${daftarKeluar.size}"
                }
            }
        }.start()
    }

    private fun renderDaftarMasuk() {
        binding.containerDaftarMasuk.removeAllViews()
        if (daftarMasuk.isEmpty()) {
            binding.containerDaftarMasuk.addView(TextView(this).apply {
                text = "Belum ada kendaraan parkir masuk."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                setPadding(dp(12), dp(10), dp(12), dp(10))
            })
            return
        }

        daftarMasuk.forEachIndexed { index, item ->
            val rowCard = MaterialCardView(this).apply {
                radius = dp(12).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor("#0F172A"))
                strokeColor = Color.parseColor("#1E293B")
                strokeWidth = dp(1)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    if (index > 0) topMargin = dp(8)
                }
                setOnClickListener {
                    startActivity(Intent(this@MainActivity, DetailKendaraanMasukActivity::class.java).apply {
                        putExtra("TRANSAKSI_ID", item.id)
                        putExtra("PLAT_NOMOR", item.platNomor)
                        putExtra("JENIS_KENDARAAN", item.jenisKendaraan)
                        putExtra("WAKTU_MASUK", item.waktuMasuk.ifBlank { item.waktu })
                        putExtra("KODE_BARCODE", item.kodeBarcode)
                        putExtra("FORMAT_BARCODE", item.formatBarcode)
                        putExtra("FOTO_KENDARAAN_URL", item.fotoKendaraanUrl)
                        putExtra("FOTO_KENDARAAN_BASE64", item.fotoKendaraanBase64)
                        putExtra("KODE_GATE", item.gate)
                        putExtra("NAMA_LOKASI", item.namaLokasi)
                    })
                }
            }

            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(this@MainActivity).apply {
                    text = "${item.platNomor} • ${item.jenisKendaraan}"
                    setTextColor(Color.parseColor("#F8FAFC"))
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                })
                addView(TextView(this@MainActivity).apply {
                    text = item.waktu
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    setPadding(0, dp(2), 0, 0)
                })
            }

            rowLayout.addView(infoCol)
            rowLayout.addView(TextView(this).apply {
                text = "MASUK"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 10f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = dp(99).toFloat()
                    setColor(Color.parseColor("#0C4A6E"))
                }
            })
            rowCard.addView(rowLayout)
            binding.containerDaftarMasuk.addView(rowCard)
        }
    }

    private fun renderDaftarKeluar() {
        binding.containerDaftarKeluar.removeAllViews()
        if (daftarKeluar.isEmpty()) {
            binding.containerDaftarKeluar.addView(TextView(this).apply {
                text = "Belum ada kendaraan keluar."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                setPadding(dp(12), dp(10), dp(12), dp(10))
            })
            return
        }

        daftarKeluar.forEachIndexed { index, item ->
            val rowCard = MaterialCardView(this).apply {
                radius = dp(12).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor("#0F172A"))
                strokeColor = Color.parseColor("#1E293B")
                strokeWidth = dp(1)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    if (index > 0) topMargin = dp(8)
                }
                setOnClickListener {
                    if (isFinishing || isDestroyed || item.id.isBlank()) return@setOnClickListener
                    runCatching {
                        detailKeluarLauncher.launch(Intent(this@MainActivity, DetailKendaraanKeluarActivity::class.java).apply {
                            putExtra("TRANSAKSI_ID", item.id)
                            putExtra("PLAT_NOMOR", item.platNomor)
                            putExtra("JENIS_KENDARAAN", item.jenisKendaraan)
                            putExtra("WAKTU_MASUK", item.waktuMasuk)
                            putExtra("WAKTU_KELUAR", item.waktu)
                            putExtra("KODE_GATE", item.gate)
                            putExtra("NAMA_LOKASI", item.namaLokasi)
                            putExtra("TARIF_PARKIR", item.tarif)
                            putExtra("FOTO_KELUAR_URL", item.fotoKeluarUrl)
                        })
                    }
                }
            }

            val rowLayout = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(this@MainActivity).apply {
                    text = "${item.platNomor} • ${item.jenisKendaraan}"
                    setTextColor(Color.parseColor("#F8FAFC"))
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                })
                addView(TextView(this@MainActivity).apply {
                    text = item.waktu
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    setPadding(0, dp(2), 0, 0)
                })
            }

            rowLayout.addView(infoCol)
            rowLayout.addView(TextView(this).apply {
                text = formatRupiah(item.tarif)
                setTextColor(Color.parseColor("#38BDF8"))
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
            })
            rowCard.addView(rowLayout)
            binding.containerDaftarKeluar.addView(rowCard)
        }
    }

    private fun setupOperatorHeader() {
        val manager = authManager
        val emailAkun = intent.getStringExtra("EMAIL_AKUN")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: manager?.emailAktif().orEmpty()
        val uid = manager?.uidAktif().orEmpty().trim()
        val prefs = getSharedPreferences("eparkir_operator_prefs", MODE_PRIVATE)

        val namaAwal = intent.getStringExtra("NAMA_OPERATOR").orEmpty().trim()
            .ifBlank { if (uid.isNotBlank()) prefs.getString("nama_$uid", "").orEmpty().trim() else "" }
            .ifBlank { manager?.fullNameAktif().orEmpty().trim() }
        val fotoPref = if (uid.isNotBlank()) prefs.getString("foto_profil_$uid", "").orEmpty() else ""
        val fotoUrlPref = intent.getStringExtra("FOTO_PROFIL_URL").orEmpty().trim()
            .ifBlank { if (uid.isNotBlank()) prefs.getString("foto_profil_url_$uid", "").orEmpty() else "" }
        val fotoLokalDefault = if (uid.isNotBlank()) {
            File(File(filesDir, "operator_photos"), "profil_$uid.jpg")
                .takeIf { it.exists() && it.length() > 0L }?.absolutePath.orEmpty()
        } else ""
        val fotoAwal = when {
            fotoPref.isNotBlank() && File(fotoPref).exists() -> fotoPref
            fotoLokalDefault.isNotBlank() -> fotoLokalDefault
            else -> ""
        }
        terapkanIdentitasOperator(namaAwal, emailAkun, fotoAwal, fotoUrlPref)
    }

    private fun muatBitmapProfilAman(sumber: String): Bitmap? {
        val bersih = sumber.trim()
        if (bersih.isBlank()) return null

        val file = File(bersih)
        if (file.exists() && file.length() > 0L) {
            val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.let { return it }
        }

        if (bersih.startsWith("http://", true) || bersih.startsWith("https://", true)) {
            val uid = authManager?.uidAktif().orEmpty().trim().ifBlank { "default_operator" }
            val cacheFile = File(File(cacheDir, "operator_avatars"), "avatar_$uid.jpg")
            if (cacheFile.exists() && cacheFile.length() > 0L) {
                val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                BitmapFactory.decodeFile(cacheFile.absolutePath, opts)?.let { return it }
            }
            if (profilFotoDownloadUrlInFlight != bersih) {
                profilFotoDownloadUrlInFlight = bersih
                Thread {
                    val ok = FotoStorageClient.downloadKeFile(bersih, cacheFile)
                    runOnUiThread {
                        if (profilFotoDownloadUrlInFlight == bersih) profilFotoDownloadUrlInFlight = ""
                        if (!isFinishing && !isDestroyed && ok && cacheFile.exists() && cacheFile.length() > 0L) {
                            terapkanIdentitasOperator(namaOperatorAktif, emailOperatorAktif, fotoProfilPathAktif, bersih)
                        }
                    }
                }.start()
            }
            return null
        }

        val rawBase64 = if (bersih.startsWith("data:image", ignoreCase = true)) {
            bersih.substringAfter(",", "")
        } else {
            bersih
        }
        if (rawBase64.length > 100) {
            runCatching {
                val bytes = Base64.decode(rawBase64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.let { return it }
            }
        }
        return null
    }

    private fun terapkanIdentitasOperator(
        nama: String,
        email: String,
        fotoPath: String = fotoProfilPathAktif,
        fotoUrl: String = fotoProfilUrlAktif
    ) {
        val namaBersih = nama.trim().ifBlank { namaOperatorAktif }
        val emailBersih = email.trim().ifBlank { emailOperatorAktif }
        namaOperatorAktif = namaBersih
        emailOperatorAktif = emailBersih

        val pathEfektif = fotoPath.trim().ifBlank { fotoProfilPathAktif.trim() }
        if (pathEfektif.isNotBlank()) fotoProfilPathAktif = pathEfektif
        val urlEfektif = fotoUrl.trim().ifBlank { fotoProfilUrlAktif.trim() }
        if (urlEfektif.isNotBlank()) fotoProfilUrlAktif = urlEfektif

        binding.tvAkunInfo.text = when {
            namaBersih.isNotBlank() && emailBersih.isNotBlank() -> "$namaBersih • $emailBersih"
            namaBersih.isNotBlank() -> namaBersih
            emailBersih.isNotBlank() -> emailBersih
            else -> "Operator: -"
        }

        val drawerRoot = binding.layoutDrawerPos.root
        if (drawerController != null) {
            runCatching { drawerController?.setOperatorInfo(nama = namaBersih, email = emailBersih) }
        } else {
            drawerRoot.findViewById<TextView>(R.id.tv_drawer_nama)?.text = namaBersih
            drawerRoot.findViewById<TextView>(R.id.tv_drawer_email)?.text = emailBersih
        }

        drawerRoot.findViewById<ImageView>(R.id.iv_drawer_avatar)?.let { ivFoto ->
            val sumberAvatar = when {
                fotoProfilPathAktif.isNotBlank() && File(fotoProfilPathAktif).exists() -> fotoProfilPathAktif
                fotoProfilUrlAktif.isNotBlank() -> fotoProfilUrlAktif
                else -> fotoProfilPathAktif
            }
            val bmp = muatBitmapProfilAman(sumberAvatar)
            if (bmp != null) {
                ivFoto.setPadding(0, 0, 0, 0)
                ivFoto.clearColorFilter()
                ivFoto.imageTintList = null
                ivFoto.scaleType = ImageView.ScaleType.CENTER_CROP
                ivFoto.setImageBitmap(bmp)
                return@let
            }
            if (ivFoto.drawable == null) {
                val pad = dp(12)
                ivFoto.setPadding(pad, pad, pad, pad)
                ivFoto.scaleType = ImageView.ScaleType.CENTER_INSIDE
                ivFoto.setImageResource(android.R.drawable.ic_menu_camera)
                ivFoto.setColorFilter(Color.parseColor("#38BDF8"))
            }
        }
    }

    private fun muatInfoProfilOperator(fetchD1: Boolean = false) {
        val manager = authManager ?: return
        val uid = manager.uidAktif().trim()
        val emailAuth = manager.emailAktif().orEmpty().trim()

        val prefs = getSharedPreferences("eparkir_operator_prefs", MODE_PRIVATE)
        val namaPref = if (uid.isNotBlank()) prefs.getString("nama_$uid", "").orEmpty().trim() else ""
        val emailPref = (if (uid.isNotBlank()) prefs.getString("email_$uid", "").orEmpty().trim() else "")
            .ifBlank { emailAuth }
        val fotoPref = if (uid.isNotBlank()) prefs.getString("foto_profil_$uid", "").orEmpty().trim() else ""
        val fotoUrlPref = if (uid.isNotBlank()) prefs.getString("foto_profil_url_$uid", "").orEmpty().trim() else ""
        val fileLokalDefault = if (uid.isNotBlank()) {
            File(File(filesDir, "operator_photos"), "profil_$uid.jpg").absolutePath
        } else ""

        val fotoLokalAwal = when {
            fotoProfilPathAktif.isNotBlank() && File(fotoProfilPathAktif).exists() -> fotoProfilPathAktif
            fotoPref.isNotBlank() && File(fotoPref).exists() -> fotoPref
            fileLokalDefault.isNotBlank() && File(fileLokalDefault).exists() -> fileLokalDefault
            else -> ""
        }
        val namaAwal = namaPref
            .ifBlank { manager.fullNameAktif().orEmpty().trim() }
            .ifBlank { namaOperatorAktif }

        terapkanIdentitasOperator(
            nama = namaAwal,
            email = emailPref,
            fotoPath = fotoLokalAwal,
            fotoUrl = fotoUrlPref.ifBlank { fotoProfilUrlAktif }
        )

        if (!fetchD1 || profilD1FetchInFlight) return
        if (uid.isBlank() && emailPref.isBlank()) return

        profilD1FetchInFlight = true
        Thread {
            val responseBody = runCatching {
                val query = buildString {
                    append(WorkerApiConfig.endpoint("/api/profile"))
                    val params = mutableListOf<String>()
                    if (uid.isNotBlank()) params.add("uid=${URLEncoder.encode(uid, "UTF-8")}")
                    else if (emailPref.isNotBlank()) params.add("email=${URLEncoder.encode(emailPref, "UTF-8")}")
                    if (params.isNotEmpty()) append("?" + params.joinToString("&"))
                }
                val conn = (URL(query).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 12_000
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android_profile_main")
                    val token = manager.tokenAktif().orEmpty().trim()
                    if (token.isNotBlank()) {
                        setRequestProperty("X-Session-Token", token)
                    }
                }
                val code = conn.responseCode
                val text = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else ""
                conn.disconnect()
                if (code in 200..299) text else ""
            }.getOrDefault("")

            runOnUiThread {
                profilD1FetchInFlight = false
                if (isFinishing || isDestroyed || responseBody.isBlank()) return@runOnUiThread

                val root = runCatching { JSONObject(responseBody) }.getOrNull() ?: return@runOnUiThread
                val userObj = root.optJSONObject("user")
                    ?: root.optJSONObject("data")
                    ?: root.optJSONObject("profile")
                    ?: root

                val namaDb = userObj.optString("full_name")
                    .ifBlank { userObj.optString("fullName") }
                    .ifBlank { userObj.optString("nama") }
                    .trim()
                val telpDb = userObj.optString("phone")
                    .ifBlank { userObj.optString("no_telepon") }
                    .ifBlank { userObj.optString("noTelepon") }
                    .trim()
                val nikDb = userObj.optString("nik", "").trim()
                val usernameDb = userObj.optString("username", "").trim()
                val emailDb = userObj.optString("email", emailPref).trim().ifBlank { emailPref }
                val fotoUrlDb = userObj.optString("foto_profil_url")
                    .ifBlank { userObj.optString("fotoProfilUrl") }
                    .trim()

                if (namaDb.isNotBlank() || telpDb.isNotBlank() || usernameDb.isNotBlank() || nikDb.isNotBlank()) {
                    manager.simpanProfilLokal(
                        fullName = namaDb.ifBlank { manager.fullNameAktif().orEmpty() },
                        phone = telpDb.ifBlank { manager.phoneAktif().orEmpty() },
                        username = usernameDb.ifBlank { manager.usernameAktif().orEmpty() },
                        nik = nikDb.ifBlank { manager.nikAktif().orEmpty() }
                    )
                }

                if (uid.isNotBlank()) {
                    val editor = getSharedPreferences("eparkir_operator_prefs", MODE_PRIVATE).edit()
                    if (namaDb.isNotBlank()) editor.putString("nama_$uid", namaDb)
                    if (emailDb.isNotBlank()) editor.putString("email_$uid", emailDb)
                    if (nikDb.isNotBlank()) editor.putString("nik_$uid", nikDb)
                    if (fotoUrlDb.isNotBlank()) editor.putString("foto_profil_url_$uid", fotoUrlDb)
                    editor.apply()
                }

                val urlBerubah = fotoUrlDb.isNotBlank() && fotoUrlDb != fotoProfilUrlAktif
                if (urlBerubah) {
                    val avatarUid = uid.ifBlank { "default_operator" }
                    val cacheFile = File(File(cacheDir, "operator_avatars"), "avatar_$avatarUid.jpg")
                    if (cacheFile.exists()) cacheFile.delete()
                }

                terapkanIdentitasOperator(
                    nama = namaDb.ifBlank { namaOperatorAktif },
                    email = emailDb,
                    fotoPath = fotoProfilPathAktif,
                    fotoUrl = fotoUrlDb.ifBlank { fotoProfilUrlAktif }
                )
            }
        }.start()
    }

    private fun perbaruiTampilanMetrik() {
        binding.tvKendaraanAktif.text = "Kendaraan Parkir Masuk ($kendaraanAktifCount)"
        binding.tvCountMasukBadge.text = kendaraanAktifCount.toString()
        binding.tvMasukShift.text = "$masukShiftCount Unit"
        binding.tvJudulKeluar.text = "Kendaraan Keluar (${daftarKeluar.size})"
        binding.tvCountKeluarBadge.text = daftarKeluar.size.toString()
        binding.tvPendapatanShift.text = formatRupiah(pendapatanShift)
    }

    private fun tampilkanInfoDialog(judul: String, pesan: String) {
        if (isFinishing || isDestroyed) return
        AlertDialog.Builder(this).setTitle(judul).setMessage(pesan).setPositiveButton("Tutup", null).show()
    }

    private fun formatRupiah(nominal: Long): String = "Rp ${rupiahFormatter.format(nominal)}"
    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        mainHandler.removeCallbacks(pollRunnable)
        mainHandler.removeCallbacksAndMessages(null)
        runCatching {
            masukStore.javaClass.getMethod("shutdown").invoke(masukStore)
        }
        super.onDestroy()
    }
}
