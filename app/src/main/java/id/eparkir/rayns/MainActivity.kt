package id.eparkir.rayns

import android.Manifest
import android.app.PendingIntent
import android.content.Intent
import android.content.res.ColorStateList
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
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.GravityCompat
import com.google.android.material.card.MaterialCardView
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import id.eparkir.rayns.auth.AuthManager
import id.eparkir.rayns.databinding.ActivityMainBinding
import id.eparkir.rayns.keluar.DetailKendaraanKeluarActivity
import id.eparkir.rayns.keluar.KeluarParkirActivity
import id.eparkir.rayns.masuk.DetailKendaraanMasukActivity
import id.eparkir.rayns.masuk.MasukParkirActivity
import id.eparkir.rayns.navigation.DrawerPosController
import id.eparkir.rayns.network.NetworkStatusHelper
import id.eparkir.rayns.notification.PosNotificationHelper
import id.eparkir.rayns.pembayaran.DaftarPembayaranActivity
import id.eparkir.rayns.perangkat.PerangkatPosPrinterActivity
import id.eparkir.rayns.tarif.MasterTarifActivity
import id.eparkir.rayns.template.DaftarTemplateStrukActivity
import java.io.File
import java.text.NumberFormat
import java.util.Locale

data class KendaraanLogItem(
    val id: String = "",
    val platNomor: String = "",
    val jenisKendaraan: String = "",
    val waktu: String = "",
    val kodeBarcode: String = "",
    val formatBarcode: String = "",
    val fotoKendaraanBase64: String = "",
    val gate: String = "",
    val tarif: Long = 0L,
    val status: String = "MASUK"
)

class MainActivity : AppCompatActivity() {

    private enum class ModeTampilan { SEMUA, MASUK, KELUAR }

    private val actionUsbPermission = "id.eparkir.rayns.USB_PERMISSION"

    private lateinit var binding: ActivityMainBinding
    private var authManager: AuthManager? = null
    private var headerController: PosHeaderController? = null
    private var drawerController: DrawerPosController? = null

    private var transaksiRef: DatabaseReference? = null
    private var transaksiListener: ValueEventListener? = null
    private var profilRef: DatabaseReference? = null
    private var profilListener: ValueEventListener? = null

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
    private var izinSudahDiproses = false

    private val rupiahFormatter = NumberFormat.getNumberInstance(Locale("id", "ID"))
    private val mainHandler = Handler(Looper.getMainLooper())
    private var previousExceptionHandler: Thread.UncaughtExceptionHandler? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) runCatching { PosNotificationHelper.ensureChannel(this) }
        mintaIzinKameraAtauUsbBerikutnya()
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> mintaIzinUsbJikaTerpasang() }

    private val profilOperatorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val data = result.data
            terapkanIdentitasOperator(
                data?.getStringExtra("NAMA_OPERATOR")?.takeIf { it.isNotBlank() } ?: namaOperatorAktif,
                data?.getStringExtra("EMAIL_AKUN")?.takeIf { it.isNotBlank() } ?: emailOperatorAktif,
                data?.getStringExtra("FOTO_PROFIL_PATH") ?: fotoProfilPathAktif
            )
            muatInfoProfilOperator()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        pasangPenangkapCrashLokal()
        super.onCreate(savedInstanceState)

        try {
            authManager = runCatching { AuthManager() }.getOrNull()
            if (authManager?.sudahLoginOperator() == false) {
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

            setupDrawer()
            setupFilterButtons()
            setupOperatorHeader()
            terapkanModeTampilan(ModeTampilan.SEMUA)
            perbaruiTampilanMetrik()
            renderDaftarMasuk()
            renderDaftarKeluar()
            muatInfoProfilOperator()
            muatDataKendaraanDariFirebase()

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

    override fun onResume() {
        super.onResume()
        try {
            if (authManager?.sudahLoginOperator() == false) {
                startActivity(Intent(this, LoginActivity::class.java).apply {
                    putExtra("FORCE_LOGIN", true)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                })
                finish()
                return
            }
            muatInfoProfilOperator()
        } catch (e: Throwable) {
            catatDanTampilkanError("onResume", e)
        }
    }

    private fun pasangPenangkapCrashLokal() {
        if (previousExceptionHandler != null) return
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
        val pesan = "$lokasi -> ${e.javaClass.simpleName}: ${e.message.orEmpty()} ($topFrame)"
        runCatching { File(cacheDir, "last_crash.txt").writeText(pesan) }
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
                    onNavClick = { binding.drawerLayout.openDrawer(GravityCompat.START) }
                )
            }
        }

        runCatching {
            drawerController = DrawerPosController(binding.layoutDrawerPos.root) { menuKey ->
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
                    "nav_laporan_periode" -> tampilkanInfoDialog("Laporan Harian / Periode", "Pendapatan tercatat sesi ini: ${formatRupiah(pendapatanShift)}.")
                    "nav_master_tarif" -> startActivity(Intent(this, MasterTarifActivity::class.java))
                    "nav_template_struk", "nav_identitas_lokasi" -> startActivity(Intent(this, DaftarTemplateStrukActivity::class.java))
                    "nav_pengaturan_pembayaran" -> startActivity(Intent(this, DaftarPembayaranActivity::class.java))
                    "nav_perangkat_printer" -> startActivity(Intent(this, PerangkatPosPrinterActivity::class.java))
                    "nav_profil_operator" -> profilOperatorLauncher.launch(
                        Intent(this, ProfilOperatorActivity::class.java).apply {
                            putExtra("NAMA_OPERATOR", namaOperatorAktif)
                            putExtra("EMAIL_AKUN", emailOperatorAktif)
                            putExtra("FOTO_PROFIL_PATH", fotoProfilPathAktif)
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
            }
            drawerController?.bind(activeMenuKey = "nav_dashboard")
        }
    }

    private fun bacaStringAman(snapshot: DataSnapshot, key: String): String {
        val raw = snapshot.child(key).value ?: return ""
        return when (raw) {
            is String -> raw
            is Long, is Int, is Double, is Float, is Boolean -> raw.toString()
            else -> ""
        }
    }

    private fun muatDataKendaraanDariFirebase() {
        if (transaksiListener != null) return
        val uid = authManager?.uidAktif().orEmpty().trim()
        val email = authManager?.emailAktif().orEmpty().trim()
        val rawKey = when {
            uid.isNotBlank() -> uid
            email.isNotBlank() -> email
            else -> "guest"
        }.replace(Regex("[.#$\\[\\]/]"), "_")

        val ref = runCatching {
            FirebaseDatabase.getInstance().reference
                .child("parking_transactions")
                .child(rawKey)
        }.getOrNull() ?: return

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val listMasukBaru = mutableListOf<KendaraanLogItem>()
                    val listKeluarBaru = mutableListOf<KendaraanLogItem>()
                    var totalPendapatan = 0L

                    for (child in snapshot.children) {
                        val id = child.key.orEmpty()
                        val plat = bacaStringAman(child, "platNomor")
                        val jenis = bacaStringAman(child, "jenisKendaraan")
                        val waktu = bacaStringAman(child, "waktuMasuk").takeIf { it.isNotBlank() }
                            ?: bacaStringAman(child, "waktu")
                        val tarif = ambilNominalLong(child, "totalBiaya", "biayaParkir", "tarif", "tarifAwal")
                        val status = bacaStringAman(child, "status").uppercase()

                        val item = KendaraanLogItem(
                            id = id,
                            platNomor = plat,
                            jenisKendaraan = jenis,
                            waktu = waktu,
                            kodeBarcode = bacaStringAman(child, "kodeBarcode"),
                            formatBarcode = bacaStringAman(child, "formatBarcode"),
                            fotoKendaraanBase64 = bacaStringAman(child, "fotoKendaraanBase64"),
                            gate = bacaStringAman(child, "kodeGate"),
                            tarif = tarif,
                            status = status
                        )

                        if (status == "KELUAR") {
                            listKeluarBaru.add(item)
                            totalPendapatan += tarif
                        } else {
                            listMasukBaru.add(item)
                        }
                    }

                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        daftarMasuk.clear()
                        daftarMasuk.addAll(listMasukBaru)
                        daftarKeluar.clear()
                        daftarKeluar.addAll(listKeluarBaru)

                        kendaraanAktifCount = daftarMasuk.size
                        masukShiftCount = daftarMasuk.size + daftarKeluar.size
                        pendapatanShift = totalPendapatan

                        perbaruiTampilanMetrik()
                        renderDaftarMasuk()
                        renderDaftarKeluar()
                        binding.tvStatusTransaksi.text = "Status: Tersinkron • Masuk: ${daftarMasuk.size} | Keluar: ${daftarKeluar.size}"
                    }
                } catch (e: Throwable) {
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) catatDanTampilkanError("onDataChange(parking_transactions)", e)
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) binding.tvStatusTransaksi.text = "Status: Offline (${error.message})"
                }
            }
        }
        transaksiRef = ref
        transaksiListener = listener
        ref.addValueEventListener(listener)
    }

    private fun ambilNominalLong(snapshot: DataSnapshot, vararg keys: String): Long {
        for (key in keys) {
            when (val raw = snapshot.child(key).value ?: continue) {
                is Long -> return raw
                is Int -> return raw.toLong()
                is Double -> return raw.toLong()
                is String -> raw.trim().toLongOrNull()?.let { return it }
            }
        }
        return 0L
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
                        putExtra("WAKTU_MASUK", item.waktu)
                        putExtra("KODE_BARCODE", item.kodeBarcode)
                        putExtra("FORMAT_BARCODE", item.formatBarcode)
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
                    startActivity(Intent(this@MainActivity, DetailKendaraanKeluarActivity::class.java).apply {
                        putExtra("TRANSAKSI_ID", item.id)
                        putExtra("PLAT_NOMOR", item.platNomor)
                        putExtra("JENIS_KENDARAAN", item.jenisKendaraan)
                        putExtra("WAKTU_KELUAR", item.waktu)
                        putExtra("TARIF_PARKIR", item.tarif)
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
        val emailAkun = intent.getStringExtra("EMAIL_AKUN") ?: authManager?.emailAktif().orEmpty()
        val namaAwal = intent.getStringExtra("NAMA_OPERATOR").orEmpty()
        val uid = authManager?.uidAktif().orEmpty()
        val fotoLokalDefault = if (uid.isNotBlank()) {
            File(File(filesDir, "operator_photos"), "profil_$uid.jpg").takeIf { it.exists() }?.absolutePath.orEmpty()
        } else ""
        terapkanIdentitasOperator(namaAwal, emailAkun, fotoLokalDefault)
    }

    private fun terapkanIdentitasOperator(nama: String, email: String, fotoPath: String = fotoProfilPathAktif) {
        namaOperatorAktif = nama
        emailOperatorAktif = email
        fotoProfilPathAktif = fotoPath

        binding.tvAkunInfo.text = if (nama.isNotBlank() && email.isNotBlank()) "$nama • $email"
        else nama.ifBlank { email.ifBlank { "Operator: -" } }

        val drawerRoot = binding.layoutDrawerPos.root
        if (drawerController != null) {
            runCatching { drawerController?.setOperatorInfo(nama = nama, email = email) }
        } else {
            drawerRoot.findViewById<TextView>(R.id.tv_drawer_nama)?.text = nama
            drawerRoot.findViewById<TextView>(R.id.tv_drawer_email)?.text = email
        }

        drawerRoot.findViewById<ImageView>(R.id.iv_drawer_avatar)?.let { ivFoto ->
            if (fotoPath.isNotBlank() && File(fotoPath).exists()) {
                BitmapFactory.decodeFile(fotoPath)?.let { bmp ->
                    ivFoto.clearColorFilter()
                    ivFoto.setImageBitmap(bmp)
                    return@let
                }
            }
            ivFoto.setImageResource(android.R.drawable.ic_menu_camera)
            ivFoto.setColorFilter(0xFF38BDF8.toInt())
        }
    }

    private fun muatInfoProfilOperator() {
        val uid = authManager?.uidAktif().orEmpty()
        if (uid.isBlank()) return

        profilListener?.let { oldListener -> profilRef?.removeEventListener(oldListener) }
        val ref = runCatching { FirebaseDatabase.getInstance().reference.child("operators").child(uid) }.getOrNull() ?: return

        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                try {
                    val namaDb = bacaStringAman(snapshot, "nama")
                    val emailDb = bacaStringAman(snapshot, "email").ifBlank { authManager?.emailAktif().orEmpty() }
                    val fotoDb = bacaStringAman(snapshot, "fotoProfilPath")
                    val fileLokalDefault = File(File(filesDir, "operator_photos"), "profil_$uid.jpg").absolutePath
                    val fotoFinal = when {
                        fotoDb.isNotBlank() && File(fotoDb).exists() -> fotoDb
                        File(fileLokalDefault).exists() -> fileLokalDefault
                        else -> ""
                    }
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) terapkanIdentitasOperator(namaDb.ifBlank { namaOperatorAktif }, emailDb, fotoFinal)
                    }
                } catch (e: Throwable) {
                    runOnUiThread { if (!isFinishing && !isDestroyed) catatDanTampilkanError("onDataChange(operators)", e) }
                }
            }
            override fun onCancelled(error: DatabaseError) = Unit
        }
        profilRef = ref
        profilListener = listener
        ref.addListenerForSingleValueEvent(listener)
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
        mainHandler.removeCallbacksAndMessages(null)
        transaksiListener?.let { transaksiRef?.removeEventListener(it) }
        transaksiListener = null
        transaksiRef = null
        profilListener?.let { profilRef?.removeEventListener(it) }
        profilListener = null
        profilRef = null
        super.onDestroy()
    }
}
