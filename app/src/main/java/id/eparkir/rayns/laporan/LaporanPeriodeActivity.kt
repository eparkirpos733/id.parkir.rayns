package id.eparkir.rayns.laporan

import android.Manifest
import android.app.DatePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.NestedScrollView
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.tabs.TabLayoutMediator
import id.eparkir.rayns.databinding.ActivityLaporanPeriodeBinding
import id.eparkir.rayns.keluar.DetailKendaraanKeluarActivity
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.printer.PrinterManager
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class LaporanPeriodeActivity : AppCompatActivity() {

    data class ItemLaporanKeluar(
        val id: String,
        val platNomor: String,
        val jenisKendaraan: String,
        val waktuMasukMillis: Long,
        val waktuKeluarMillis: Long,
        val biaya: Long,
        val metodePembayaran: String,
        val kodeGate: String,
        val namaLokasi: String,
        val fotoKeluarUrl: String
    )

    private lateinit var binding: ActivityLaporanPeriodeBinding
    private lateinit var printerConfigStore: PrinterConfigStore
    private lateinit var printerManager: PrinterManager
    private val networkExecutor: ExecutorService = Executors.newSingleThreadExecutor()

    private val rupiahFmt = NumberFormat.getNumberInstance(Locale("id", "ID"))
    private val dateFmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
    private val labelDateFmt = SimpleDateFormat("dd/MM/yyyy", Locale("id", "ID"))

    private var periodeAktif: String = "Harian"
    private var startMillis: Long = 0L
    private var endMillis: Long = 0L
    private var filterGate: String = "SEMUA"
    private var filterJenis: String = "SEMUA"
    private var filterBayar: String = "SEMUA"

    private var semuaItemKeluar: List<ItemLaporanKeluar> = emptyList()
    private var itemTersaring: List<ItemLaporanKeluar> = emptyList()
    private var pendingPrintText: String? = null

    private var filterFragmentRef: FilterTabFragment? = null
    private var rekapFragmentRef: RekapTabFragment? = null

    private val detailLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            muatTransaksiKeluar(pindahKeRekap = false)
        }
    }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val connectGranted = grants[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        val teks = pendingPrintText
        pendingPrintText = null
        if (connectGranted && teks != null) {
            val cfg = printerConfigStore.muat()
            val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
            kirimKePrinterBluetooth(teks, target)
        } else if (teks != null) {
            binding.tvStatusLaporan.text = "Status: Izin Bluetooth belum diberikan."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLaporanPeriodeBinding.inflate(layoutInflater)
        setContentView(binding.root)

        printerConfigStore = PrinterConfigStore(this)
        printerManager = PrinterManager(this)

        ViewCompat.setOnApplyWindowInsetsListener(binding.headerLaporanRoot) { v, insets ->
            val topInset = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            v.updatePadding(top = topInset)
            insets
        }
        ViewCompat.setOnApplyWindowInsetsListener(binding.cardStatusLaporan) { v, insets ->
            val navInset = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            val lp = v.layoutParams as ViewGroup.MarginLayoutParams
            lp.bottomMargin = dp(6) + navInset
            v.layoutParams = lp
            insets
        }

        binding.btnBackLaporan.setOnClickListener { finish() }
        terapkanPeriodeCepat("Harian")
        setupViewPager()
        muatTransaksiKeluar(pindahKeRekap = false)
    }

    private fun setupViewPager() {
        binding.viewPagerLaporan.offscreenPageLimit = 1
        binding.viewPagerLaporan.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 2
            override fun createFragment(position: Int): Fragment = when (position) {
                0 -> FilterTabFragment()
                else -> RekapTabFragment()
            }
        }
        TabLayoutMediator(binding.tabLayoutLaporan, binding.viewPagerLaporan) { tab, pos ->
            tab.text = if (pos == 0) "Filter" else "Rekap"
        }.attach()
    }

    fun onFilterFragmentReady(fragment: FilterTabFragment) {
        filterFragmentRef = fragment
        sinkronkanFilterKeFragment()
    }

    fun onFilterFragmentDetached(fragment: FilterTabFragment) {
        if (filterFragmentRef === fragment) filterFragmentRef = null
    }

    fun onRekapFragmentReady(fragment: RekapTabFragment) {
        rekapFragmentRef = fragment
        renderLaporan()
    }

    fun onRekapFragmentDetached(fragment: RekapTabFragment) {
        if (rekapFragmentRef === fragment) rekapFragmentRef = null
    }

    private fun sinkronkanFilterKeFragment() {
        val gates = daftarGateTersedia()
        if (filterGate !in gates) filterGate = "SEMUA"
        filterFragmentRef?.sinkronkanFilter(
            periode = periodeAktif,
            dari = labelDari(),
            sampai = labelSampai(),
            ringkas = labelRingkas(),
            gates = gates,
            gateTerpilih = filterGate,
            jenisTerpilih = filterJenis,
            bayarTerpilih = filterBayar
        )
    }

    fun pilihPeriodeCepat(periode: String) {
        terapkanPeriodeCepat(periode)
        filterFragmentRef?.perbaruiTanggal(labelDari(), labelSampai(), labelRingkas())
        renderLaporan()
    }

    fun pilihTanggalMulai(year: Int, month: Int, day: Int) {
        val c = Calendar.getInstance().apply {
            set(year, month, day, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        startMillis = c.timeInMillis
        periodeAktif = "Custom"
        binding.tvBadgePeriodeHeader.text = "CUSTOM"
        filterFragmentRef?.perbaruiTanggal(labelDari(), labelSampai(), labelRingkas())
        renderLaporan()
    }

    fun pilihTanggalAkhir(year: Int, month: Int, day: Int) {
        val c = Calendar.getInstance().apply {
            set(year, month, day, 23, 59, 59)
            set(Calendar.MILLISECOND, 999)
        }
        endMillis = c.timeInMillis
        periodeAktif = "Custom"
        binding.tvBadgePeriodeHeader.text = "CUSTOM"
        filterFragmentRef?.perbaruiTanggal(labelDari(), labelSampai(), labelRingkas())
        renderLaporan()
    }

    fun setFilterGate(gate: String) {
        filterGate = gate
        renderLaporan()
    }

    fun setFilterJenis(jenis: String) {
        filterJenis = jenis
        renderLaporan()
    }

    fun setFilterBayar(bayar: String) {
        filterBayar = bayar
        renderLaporan()
    }

    fun getStartMillis(): Long = startMillis
    fun getEndMillis(): Long = endMillis

    private fun terapkanPeriodeCepat(periode: String) {
        periodeAktif = periode
        binding.tvBadgePeriodeHeader.text = periode.uppercase(Locale.ROOT)

        val endCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        endMillis = endCal.timeInMillis

        val startCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        when (periode) {
            "Mingguan" -> startCal.add(Calendar.DAY_OF_YEAR, -6)
            "Bulanan" -> startCal.set(Calendar.DAY_OF_MONTH, 1)
            "Semua Waktu" -> startCal.timeInMillis = 0L
        }
        startMillis = startCal.timeInMillis
    }

    private fun labelDari(): String = if (startMillis <= 0L) "Awal" else labelDateFmt.format(Date(startMillis))
    private fun labelSampai(): String = labelDateFmt.format(Date(endMillis))
    private fun labelRingkas(): String {
        val dari = labelDari()
        val sampai = labelSampai()
        return if (dari == sampai) dari else "$dari - $sampai"
    }

    private fun daftarGateTersedia(): List<String> = buildList {
        add("SEMUA")
        semuaItemKeluar
            .map { labelGate(it.kodeGate, it.namaLokasi) }
            .filter { it.isNotBlank() && it != "-" }
            .distinct()
            .sorted()
            .forEach { add(it) }
    }

    private fun labelGate(kodeGate: String, namaLokasi: String): String {
        val k = kodeGate.trim()
        val n = namaLokasi.trim()
        return when {
            k.isNotBlank() && n.isNotBlank() -> "$n ($k)"
            k.isNotBlank() -> k
            n.isNotBlank() -> n
            else -> "-"
        }
    }

    fun muatTransaksiKeluar(pindahKeRekap: Boolean = false) {
        val endpoint = ambilEndpointD1()
        if (endpoint.isBlank()) {
            semuaItemKeluar = emptyList()
            renderLaporan()
            binding.tvStatusLaporan.text = "Status: Endpoint Cloudflare D1 belum dikonfigurasi."
            if (pindahKeRekap) binding.viewPagerLaporan.currentItem = 1
            return
        }

        binding.tvStatusLaporan.text = "Status: Memuat data transaksi keluar (Cloudflare D1)..."
        networkExecutor.execute {
            val hasil = mutableListOf<ItemLaporanKeluar>()
            var errMsg: String? = null
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                if (code in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val root = JSONObject(body)
                    val arr = root.optJSONArray("data")
                        ?: root.optJSONArray("items")
                        ?: JSONArray()
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val status = obj.optString("status").uppercase(Locale.ROOT)
                        val wKeluar = parseMillisAny(obj.opt("waktuKeluar"))
                            .takeIf { it > 0L } ?: parseMillisAny(obj.opt("waktu_keluar"))
                        if (!status.contains("KELUAR") && !status.contains("SELESAI") && wKeluar <= 0L) continue

                        val wMasuk = parseMillisAny(obj.opt("waktuMasuk"))
                            .takeIf { it > 0L } ?: parseMillisAny(obj.opt("waktu_masuk"))
                        val biaya = parseLongAny(obj.opt("totalBiaya"))
                            .takeIf { it > 0L } ?: parseLongAny(obj.opt("biayaParkir"))
                            .takeIf { it > 0L } ?: parseLongAny(obj.opt("tarif"))

                        hasil.add(
                            ItemLaporanKeluar(
                                id = obj.optString("kodeTiket").ifBlank { obj.optString("id") },
                                platNomor = obj.optString("platNomor").ifBlank { "-" },
                                jenisKendaraan = obj.optString("jenisKendaraan").ifBlank { "Motor" },
                                waktuMasukMillis = wMasuk,
                                waktuKeluarMillis = wKeluar,
                                biaya = biaya,
                                metodePembayaran = obj.optString("metodePembayaran").ifBlank { "TUNAI" },
                                kodeGate = obj.optString("kodeGate"),
                                namaLokasi = obj.optString("namaLokasi"),
                                fotoKeluarUrl = obj.optString("fotoKeluarUrl")
                            )
                        )
                    }
                } else {
                    errMsg = "HTTP $code"
                }
            } catch (e: Exception) {
                errMsg = e.message ?: "kesalahan jaringan"
            } finally {
                conn?.disconnect()
            }

            runOnUiThread {
                if (isFinishing || isDestroyed || networkExecutor.isShutdown) return@runOnUiThread
                semuaItemKeluar = hasil.sortedByDescending { it.waktuKeluarMillis }
                renderLaporan()
                binding.tvStatusLaporan.text = if (errMsg == null) {
                    "Status: Memuat ${semuaItemKeluar.size} transaksi keluar (Cloudflare D1)."
                } else {
                    "Status: Gagal memuat data D1 ($errMsg)."
                }
                if (pindahKeRekap) binding.viewPagerLaporan.currentItem = 1
            }
        }
    }

    private fun ambilEndpointD1(): String {
        val prefsDir = File(applicationInfo.dataDir, "shared_prefs")
        if (!prefsDir.exists()) return ""
        val files = prefsDir.listFiles { f -> f.isFile && f.name.endsWith(".xml") }.orEmpty()
        var kandidatFallback = ""
        for (file in files) {
            val prefs = try {
                getSharedPreferences(file.name.removeSuffix(".xml"), MODE_PRIVATE)
            } catch (_: Exception) {
                continue
            }
            for ((k, v) in prefs.all) {
                val str = (v as? String)?.trim().orEmpty()
                if (!str.startsWith("https://")) continue
                if (k.contains("upload", true) || k.contains("avatar", true) || k.contains("foto", true)) continue
                val clean = str.trimEnd('/')
                val urlSiap = if (
                    clean.contains("transaksi", true) ||
                    clean.contains("laporan", true) ||
                    clean.contains("/api/", true)
                ) clean else "$clean/transaksi"
                if (k.contains("d1", true) || k.contains("worker", true)) {
                    return urlSiap
                }
                if (kandidatFallback.isBlank() && k.contains("transaksi", true)) {
                    kandidatFallback = urlSiap
                }
            }
        }
        return kandidatFallback
    }

    private fun parseLongAny(raw: Any?): Long = when (raw) {
        is Long -> raw.coerceAtLeast(0L)
        is Int -> raw.toLong().coerceAtLeast(0L)
        is Double -> raw.toLong().coerceAtLeast(0L)
        is String -> raw.replace(Regex("[^0-9]"), "").toLongOrNull() ?: 0L
        else -> 0L
    }

    private fun parseMillisAny(raw: Any?): Long {
        when (raw) {
            is Long -> return normalizeMillis(raw)
            is Int -> return normalizeMillis(raw.toLong())
            is Double -> return normalizeMillis(raw.toLong())
            is String -> {
                val s = raw.trim()
                if (s.isEmpty()) return 0L
                s.toLongOrNull()?.let { return normalizeMillis(it) }
                for (pattern in listOf("dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")) {
                    try {
                        val dt = SimpleDateFormat(pattern, Locale("id", "ID")).apply { isLenient = false }.parse(s)
                        if (dt != null && dt.time > 0L) return dt.time
                    } catch (_: Exception) {
                    }
                }
            }
        }
        return 0L
    }

    private fun normalizeMillis(value: Long): Long = when {
        value >= 1_000_000_000_000L -> value
        value in 1_000_000_000L..999_999_999_999L -> value * 1000L
        else -> 0L
    }

    fun formatTanggalAman(millis: Long): String =
        if (millis > 0L) dateFmt.format(Date(millis)) else "-"

    private fun renderLaporan() {
        val rentangMin = minOf(startMillis, endMillis)
        val rentangMax = maxOf(startMillis, endMillis)

        itemTersaring = semuaItemKeluar.filter { item ->
            val inRange = item.waktuKeluarMillis > 0L && item.waktuKeluarMillis in rentangMin..rentangMax
            val matchGate = filterGate == "SEMUA" || labelGate(item.kodeGate, item.namaLokasi) == filterGate
            val matchJenis = filterJenis == "SEMUA" || item.jenisKendaraan.equals(filterJenis, true)
            val matchBayar = filterBayar == "SEMUA" || item.metodePembayaran.equals(filterBayar, true)
            inRange && matchGate && matchJenis && matchBayar
        }

        sinkronkanFilterKeFragment()

        val totalUnit = itemTersaring.size
        val totalPendapatan = itemTersaring.sumOf { it.biaya }

        fun ringkasMetode(key: String, label: String): Triple<String, String, String> {
            val list = itemTersaring.filter { it.metodePembayaran.equals(key, true) }
            return Triple(label, "${list.size} unit", "Rp ${rupiahFmt.format(list.sumOf { it.biaya })}")
        }

        val motorCount = itemTersaring.count { it.jenisKendaraan.equals("Motor", true) }
        val mobilCount = itemTersaring.count { it.jenisKendaraan.equals("Mobil", true) }

        val rows = listOf(
            ringkasMetode("TUNAI", "TUNAI"),
            ringkasMetode("QRIS", "QRIS"),
            ringkasMetode("UANG_ELEKTRONIK", "UANG ELEKTRONIK"),
            Triple("Motor", "$motorCount unit", ""),
            Triple("Mobil", "$mobilCount unit", "")
        )

        rekapFragmentRef?.renderRekap(
            totalUnitText = "$totalUnit Unit",
            totalPendapatanText = "Rp ${rupiahFmt.format(totalPendapatan)}",
            rincianRows = rows,
            items = itemTersaring
        )
    }

    fun bukaDetailTransaksi(item: ItemLaporanKeluar) {
        detailLauncher.launch(
            Intent(this, DetailKendaraanKeluarActivity::class.java).apply {
                putExtra("TRANSAKSI_ID", item.id)
                putExtra("PLAT_NOMOR", item.platNomor)
                putExtra("JENIS_KENDARAAN", item.jenisKendaraan)
                putExtra("WAKTU_MASUK", item.waktuMasukMillis.toString())
                putExtra("WAKTU_KELUAR", item.waktuKeluarMillis.toString())
                putExtra("TARIF_PARKIR", item.biaya)
                putExtra("METODE_PEMBAYARAN", item.metodePembayaran)
                putExtra("KODE_GATE", item.kodeGate)
                putExtra("NAMA_LOKASI", item.namaLokasi)
                putExtra("FOTO_KELUAR_URL", item.fotoKeluarUrl)
            }
        )
    }

    private fun escapeCsv(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""

    fun eksporCsv() {
        if (itemTersaring.isEmpty()) {
            Toast.makeText(this, "Tidak ada data untuk di-export.", Toast.LENGTH_SHORT).show()
            return
        }
        val dir = File(cacheDir, "laporan").apply { mkdirs() }
        val file = File(dir, "laporan_eparkir_${System.currentTimeMillis()}.csv")
        val sb = StringBuilder()
        sb.append("\uFEFF")
        sb.appendLine("ID,Plat Nomor,Jenis,Lokasi/Gate,Waktu Masuk,Waktu Keluar,Metode,Tarif")
        for (item in itemTersaring) {
            val gate = labelGate(item.kodeGate, item.namaLokasi)
            sb.appendLine(
                listOf(
                    escapeCsv(item.id),
                    escapeCsv(item.platNomor),
                    escapeCsv(item.jenisKendaraan),
                    escapeCsv(gate),
                    escapeCsv(formatTanggalAman(item.waktuMasukMillis)),
                    escapeCsv(formatTanggalAman(item.waktuKeluarMillis)),
                    escapeCsv(item.metodePembayaran),
                    item.biaya.toString()
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
        startActivity(
            Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
                "Bagikan Laporan CSV"
            )
        )
    }

    private fun bangunTeksRekap(): String {
        val totalUnit = itemTersaring.size
        val totalPendapatan = itemTersaring.sumOf { it.biaya }
        val periodeLabel = "${labelDari()} - ${labelSampai()}"
        val rincianLines = listOf("TUNAI", "QRIS", "UANG_ELEKTRONIK").joinToString("\n") { m ->
            val list = itemTersaring.filter { it.metodePembayaran.equals(m, true) }
            "${m.padEnd(16)}: ${list.size} unit • Rp ${rupiahFmt.format(list.sumOf { it.biaya })}"
        }
        val motorCount = itemTersaring.count { it.jenisKendaraan.equals("Motor", true) }
        val mobilCount = itemTersaring.count { it.jenisKendaraan.equals("Mobil", true) }

        return """
            === REKAP LAPORAN E-PARKIR ===
            Periode : $periodeLabel ($periodeAktif)
            Gate    : $filterGate
            Jenis   : $filterJenis
            Bayar   : $filterBayar
            Total   : $totalUnit Unit
            Omzet   : Rp ${rupiahFmt.format(totalPendapatan)}
            ------------------------------
            $rincianLines
            Motor           : $motorCount unit
            Mobil           : $mobilCount unit
            ==============================
        """.trimIndent()
    }

    fun cetakRekap() {
        val teks = bangunTeksRekap()
        val cfg = printerConfigStore.muat()
        val jalur = cfg.metodeKoneksi.trim().uppercase(Locale.ROOT)
        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }

        if (jalur.contains("BT") || jalur.contains("BLUETOOTH")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val needed = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                    .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
                if (needed.isNotEmpty()) {
                    pendingPrintText = teks
                    bluetoothPermissionLauncher.launch(needed.toTypedArray())
                    return
                }
            }
            kirimKePrinterBluetooth(teks, target)
        } else {
            printerManager.cetakTeksMentahViaUsb(
                teksStruk = teks,
                namaPrinterDefault = cfg.namaPrinter.ifBlank { "USB Printer" },
                onSukses = { nama -> runOnUiThread { binding.tvStatusLaporan.text = "Status: Rekap tercetak ke USB ($nama)." } },
                onGagal = { err -> runOnUiThread { binding.tvStatusLaporan.text = "Status: Gagal cetak USB ($err)." } }
            )
        }
    }

    private fun kirimKePrinterBluetooth(teks: String, target: String? = null) {
        printerManager.cetakTeksMentahViaBluetooth(
            teksStruk = teks,
            namaPerangkatTujuan = target,
            onSukses = { nama -> runOnUiThread { binding.tvStatusLaporan.text = "Status: Rekap tercetak ke BT ($nama)." } },
            onGagal = { err -> runOnUiThread { binding.tvStatusLaporan.text = "Status: Gagal cetak BT ($err)." } }
        )
    }

    override fun onDestroy() {
        printerManager.tutupExecutor()
        networkExecutor.shutdownNow()
        super.onDestroy()
    }

    fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    // ---------------- TAB 1: FILTER ----------------
    class FilterTabFragment : Fragment() {
        private var tvRingkas: TextView? = null
        private var tvMulai: TextView? = null
        private var tvSampai: TextView? = null
        private var actvPeriode: AutoCompleteTextView? = null
        private var actvGate: AutoCompleteTextView? = null
        private var actvJenis: AutoCompleteTextView? = null
        private var actvBayar: AutoCompleteTextView? = null

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
            val act = requireActivity() as LaporanPeriodeActivity
            val scroll = NestedScrollView(act).apply {
                isFillViewport = true
                setPadding(act.dp(16), act.dp(14), act.dp(16), act.dp(24))
            }
            val card = MaterialCardView(act).apply {
                setCardBackgroundColor(Color.parseColor("#0F172A"))
                radius = act.dp(18).toFloat()
                cardElevation = 0f
                strokeColor = Color.parseColor("#1E293B")
                strokeWidth = act.dp(1)
            }
            val box = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(act.dp(16), act.dp(16), act.dp(16), act.dp(16))
            }

            val topRow = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(TextView(act).apply {
                text = "FILTER LAPORAN"
                setTextColor(Color.parseColor("#38BDF8"))
                textSize = 11f
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            tvRingkas = TextView(act).apply {
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
            }
            topRow.addView(tvRingkas)
            box.addView(topRow)

            val opsiPeriode = listOf("Harian", "Mingguan", "Bulanan", "Semua Waktu")
            actvPeriode = buatDropdown(act, "Periode Cepat", opsiPeriode) { act.pilihPeriodeCepat(it) }.also { box.addView(it.first) }.second

            val rowTgl = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = act.dp(10)
                }
            }
            val (cardMulai, tvM) = buatKartuTanggal(act, "DARI TANGGAL", true)
            val (cardSampai, tvS) = buatKartuTanggal(act, "SAMPAI TANGGAL", false)
            tvMulai = tvM
            tvSampai = tvS
            rowTgl.addView(cardMulai.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = act.dp(6) })
            rowTgl.addView(cardSampai.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = act.dp(6) })
            box.addView(rowTgl)

            actvGate = buatDropdown(act, "Lokasi / Gate", listOf("SEMUA")) { act.setFilterGate(it) }.also { box.addView(it.first) }.second

            val rowSub = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = act.dp(10)
                }
            }
            val (layoutJenis, dropJenis) = buatDropdown(act, "Jenis", listOf("SEMUA", "Motor", "Mobil")) { act.setFilterJenis(it) }
            val (layoutBayar, dropBayar) = buatDropdown(act, "Pembayaran", listOf("SEMUA", "TUNAI", "QRIS", "UANG_ELEKTRONIK")) { act.setFilterBayar(it) }
            actvJenis = dropJenis
            actvBayar = dropBayar
            rowSub.addView(layoutJenis.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = act.dp(6) }
            })
            rowSub.addView(layoutBayar.apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = act.dp(6) }
            })
            box.addView(rowSub)

            box.addView(MaterialButton(act).apply {
                text = "Muat / Perbarui Laporan"
                isAllCaps = false
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
                setBackgroundColor(Color.parseColor("#0284C7"))
                cornerRadius = act.dp(12)
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, act.dp(48)).apply {
                    topMargin = act.dp(14)
                }
                setOnClickListener { act.muatTransaksiKeluar(pindahKeRekap = true) }
            })

            card.addView(box)
            scroll.addView(card)
            act.onFilterFragmentReady(this)
            return scroll
        }

        override fun onDestroyView() {
            (activity as? LaporanPeriodeActivity)?.onFilterFragmentDetached(this)
            tvRingkas = null
            tvMulai = null
            tvSampai = null
            actvPeriode = null
            actvGate = null
            actvJenis = null
            actvBayar = null
            super.onDestroyView()
        }

        private fun buatKartuTanggal(act: LaporanPeriodeActivity, label: String, isStart: Boolean): Pair<MaterialCardView, TextView> {
            val card = MaterialCardView(act).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                setCardBackgroundColor(Color.parseColor("#080E1A"))
                radius = act.dp(12).toFloat()
                cardElevation = 0f
                strokeColor = Color.parseColor("#334155")
                strokeWidth = act.dp(1)
                isClickable = true
                isFocusable = true
            }
            val col = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(act.dp(12), act.dp(10), act.dp(12), act.dp(10))
            }
            col.addView(TextView(act).apply {
                text = label
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 10f
                setTypeface(typeface, Typeface.BOLD)
            })
            val tv = TextView(act).apply {
                setTextColor(Color.parseColor("#F8FAFC"))
                textSize = 13f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, act.dp(2), 0, 0)
            }
            col.addView(tv)
            card.addView(col)
            card.setOnClickListener {
                val baseMillis = if (isStart) act.getStartMillis() else act.getEndMillis()
                val cal = Calendar.getInstance().apply { if (baseMillis > 0L) timeInMillis = baseMillis }
                DatePickerDialog(act, { _, y, m, d ->
                    if (isStart) act.pilihTanggalMulai(y, m, d) else act.pilihTanggalAkhir(y, m, d)
                }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
            }
            return card to tv
        }

        private fun buatDropdown(
            act: LaporanPeriodeActivity,
            hint: String,
            opsi: List<String>,
            onPilih: (String) -> Unit
        ): Pair<LinearLayout, AutoCompleteTextView> {
            val wrap = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = act.dp(10)
                }
            }
            wrap.addView(TextView(act).apply {
                text = hint
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 11f
            })
            val tv = AutoCompleteTextView(act).apply {
                setTextColor(Color.parseColor("#F8FAFC"))
                textSize = 14f
                setPadding(act.dp(12), act.dp(12), act.dp(12), act.dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = act.dp(12).toFloat()
                    setColor(Color.parseColor("#080E1A"))
                    setStroke(act.dp(1), Color.parseColor("#0284C7"))
                }
                setAdapter(ArrayAdapter(act, android.R.layout.simple_list_item_1, opsi))
                setText(opsi.firstOrNull().orEmpty(), false)
                setOnClickListener { showDropDown() }
                setOnItemClickListener { _, _, pos, _ -> onPilih(opsi.getOrElse(pos) { opsi.first() }) }
            }
            wrap.addView(tv)
            return wrap to tv
        }

        fun perbaruiTanggal(dari: String, sampai: String, ringkas: String) {
            tvMulai?.text = dari
            tvSampai?.text = sampai
            tvRingkas?.text = ringkas
        }

        fun sinkronkanFilter(
            periode: String,
            dari: String,
            sampai: String,
            ringkas: String,
            gates: List<String>,
            gateTerpilih: String,
            jenisTerpilih: String,
            bayarTerpilih: String
        ) {
            val act = activity as? LaporanPeriodeActivity ?: return
            perbaruiTanggal(dari, sampai, ringkas)
            actvPeriode?.setText(periode, false)
            actvGate?.apply {
                setAdapter(ArrayAdapter(act, android.R.layout.simple_list_item_1, gates))
                setText(gateTerpilih, false)
                setOnItemClickListener { _, _, pos, _ -> act.setFilterGate(gates.getOrElse(pos) { "SEMUA" }) }
            }
            actvJenis?.setText(jenisTerpilih, false)
            actvBayar?.setText(bayarTerpilih, false)
        }
    }

    // ---------------- TAB 2: REKAP ----------------
    class RekapTabFragment : Fragment() {
        private var tvUnit: TextView? = null
        private var tvOmzet: TextView? = null
        private var containerRincian: LinearLayout? = null
        private var tvJudulDaftar: TextView? = null
        private var containerDaftar: LinearLayout? = null
        private var tvKosong: TextView? = null

        override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
            val act = requireActivity() as LaporanPeriodeActivity
            val scroll = NestedScrollView(act).apply {
                isFillViewport = true
                setPadding(act.dp(16), act.dp(14), act.dp(16), act.dp(24))
            }
            val root = LinearLayout(act).apply { orientation = LinearLayout.VERTICAL }

            val kpiRow = LinearLayout(act).apply { orientation = LinearLayout.HORIZONTAL }
            val (cardU, uView) = buatKpi(act, "TOTAL UNIT", "0 Unit", "#38BDF8", 1f)
            val (cardO, oView) = buatKpi(act, "TOTAL PENDAPATAN", "Rp 0", "#4ADE80", 1.35f)
            tvUnit = uView
            tvOmzet = oView
            kpiRow.addView(cardU.apply { (layoutParams as LinearLayout.LayoutParams).marginEnd = act.dp(6) })
            kpiRow.addView(cardO.apply { (layoutParams as LinearLayout.LayoutParams).marginStart = act.dp(6) })
            root.addView(kpiRow)

            val cardRincian = MaterialCardView(act).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = act.dp(12)
                }
                setCardBackgroundColor(Color.parseColor("#0F172A"))
                radius = act.dp(18).toFloat()
                cardElevation = 0f
                strokeColor = Color.parseColor("#1E293B")
                strokeWidth = act.dp(1)
            }
            val boxR = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(act.dp(16), act.dp(16), act.dp(16), act.dp(16))
            }
            boxR.addView(TextView(act).apply {
                text = "RINCIAN METODE & KENDARAAN"
                setTextColor(Color.parseColor("#38BDF8"))
                textSize = 11f
                setTypeface(typeface, Typeface.BOLD)
            })
            containerRincian = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = act.dp(10)
                }
            }
            boxR.addView(containerRincian)

            val aksiRow = LinearLayout(act).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = act.dp(14)
                }
            }
            aksiRow.addView(MaterialButton(act).apply {
                text = "Export CSV"
                isAllCaps = false
                setTextColor(Color.parseColor("#38BDF8"))
                setBackgroundColor(Color.parseColor("#080E1A"))
                cornerRadius = act.dp(12)
                layoutParams = LinearLayout.LayoutParams(0, act.dp(46), 1f).apply { marginEnd = act.dp(6) }
                setOnClickListener { act.eksporCsv() }
            })
            aksiRow.addView(MaterialButton(act).apply {
                text = "Cetak Rekap"
                isAllCaps = false
                setTextColor(Color.WHITE)
                setTypeface(typeface, Typeface.BOLD)
                setBackgroundColor(Color.parseColor("#16A34A"))
                cornerRadius = act.dp(12)
                layoutParams = LinearLayout.LayoutParams(0, act.dp(46), 1f).apply { marginStart = act.dp(6) }
                setOnClickListener { act.cetakRekap() }
            })
            boxR.addView(aksiRow)
            cardRincian.addView(boxR)
            root.addView(cardRincian)

            val cardDaftar = MaterialCardView(act).apply {
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = act.dp(12)
                }
                setCardBackgroundColor(Color.parseColor("#0F172A"))
                radius = act.dp(18).toFloat()
                cardElevation = 0f
                strokeColor = Color.parseColor("#1E293B")
                strokeWidth = act.dp(1)
            }
            val boxD = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(act.dp(16), act.dp(16), act.dp(16), act.dp(16))
            }
            tvJudulDaftar = TextView(act).apply {
                text = "DAFTAR TRANSAKSI KELUAR (0)"
                setTextColor(Color.parseColor("#38BDF8"))
                textSize = 11f
                setTypeface(typeface, Typeface.BOLD)
            }
            boxD.addView(tvJudulDaftar)
            containerDaftar = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = act.dp(10)
                }
            }
            boxD.addView(containerDaftar)
            tvKosong = TextView(act).apply {
                text = "Belum ada transaksi keluar pada periode ini."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                gravity = Gravity.CENTER
                setPadding(0, act.dp(16), 0, act.dp(16))
                visibility = View.GONE
            }
            boxD.addView(tvKosong)
            cardDaftar.addView(boxD)
            root.addView(cardDaftar)

            scroll.addView(root)
            act.onRekapFragmentReady(this)
            return scroll
        }

        override fun onDestroyView() {
            (activity as? LaporanPeriodeActivity)?.onRekapFragmentDetached(this)
            tvUnit = null
            tvOmzet = null
            containerRincian = null
            tvJudulDaftar = null
            containerDaftar = null
            tvKosong = null
            super.onDestroyView()
        }

        private fun buatKpi(act: LaporanPeriodeActivity, label: String, nilai: String, warnaHex: String, weight: Float): Pair<MaterialCardView, TextView> {
            val card = MaterialCardView(act).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, weight)
                setCardBackgroundColor(Color.parseColor("#0F172A"))
                radius = act.dp(16).toFloat()
                cardElevation = 0f
                strokeColor = Color.parseColor("#1E293B")
                strokeWidth = act.dp(1)
            }
            val col = LinearLayout(act).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(act.dp(14), act.dp(14), act.dp(14), act.dp(14))
            }
            col.addView(TextView(act).apply {
                text = label
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 10f
                setTypeface(typeface, Typeface.BOLD)
            })
            val tv = TextView(act).apply {
                text = nilai
                setTextColor(Color.parseColor(warnaHex))
                textSize = 21f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(0, act.dp(4), 0, 0)
            }
            col.addView(tv)
            card.addView(col)
            return card to tv
        }

        fun renderRekap(
            totalUnitText: String,
            totalPendapatanText: String,
            rincianRows: List<Triple<String, String, String>>,
            items: List<ItemLaporanKeluar>
        ) {
            val act = activity as? LaporanPeriodeActivity ?: return
            tvUnit?.text = totalUnitText
            tvOmzet?.text = totalPendapatanText
            tvJudulDaftar?.text = "DAFTAR TRANSAKSI KELUAR (${items.size})"

            containerRincian?.removeAllViews()
            rincianRows.forEachIndexed { idx, (label, unit, nominal) ->
                val row = LinearLayout(act).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(act.dp(12), act.dp(9), act.dp(12), act.dp(9))
                    background = GradientDrawable().apply {
                        cornerRadius = act.dp(10).toFloat()
                        setColor(Color.parseColor("#080E1A"))
                    }
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        if (idx > 0) topMargin = act.dp(6)
                    }
                }
                row.addView(TextView(act).apply {
                    text = label
                    setTextColor(Color.parseColor("#CBD5E1"))
                    textSize = 12f
                    setTypeface(typeface, Typeface.BOLD)
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(TextView(act).apply {
                    text = unit
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                })
                if (nominal.isNotBlank()) {
                    row.addView(TextView(act).apply {
                        text = " • $nominal"
                        setTextColor(Color.parseColor("#38BDF8"))
                        textSize = 12f
                        setTypeface(typeface, Typeface.BOLD)
                    })
                }
                containerRincian?.addView(row)
            }

            containerDaftar?.removeAllViews()
            if (items.isEmpty()) {
                tvKosong?.visibility = View.VISIBLE
                return
            }
            tvKosong?.visibility = View.GONE

            val rupiahFmt = NumberFormat.getNumberInstance(Locale("id", "ID"))
            for (item in items) {
                val row = LinearLayout(act).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = GradientDrawable().apply {
                        cornerRadius = act.dp(12).toFloat()
                        setColor(Color.parseColor("#080E1A"))
                        setStroke(act.dp(1), Color.parseColor("#1E293B"))
                    }
                    setPadding(act.dp(14), act.dp(12), act.dp(14), act.dp(12))
                    layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = act.dp(8)
                    }
                    setOnClickListener { act.bukaDetailTransaksi(item) }
                }
                val kiri = LinearLayout(act).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                kiri.addView(TextView(act).apply {
                    text = "${item.platNomor} • ${item.jenisKendaraan}"
                    setTextColor(Color.parseColor("#F8FAFC"))
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                })
                kiri.addView(TextView(act).apply {
                    val gateInfo = listOf(item.namaLokasi.trim(), item.kodeGate.trim()).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "-" }
                    text = "${act.formatTanggalAman(item.waktuKeluarMillis)} • ${item.metodePembayaran} • $gateInfo"
                    setTextColor(Color.parseColor("#94A3B8"))
                    textSize = 12f
                    setPadding(0, act.dp(2), 0, 0)
                })
                val kanan = TextView(act).apply {
                    text = "Rp ${rupiahFmt.format(item.biaya)}"
                    setTextColor(Color.parseColor("#38BDF8"))
                    textSize = 14f
                    setTypeface(typeface, Typeface.BOLD)
                }
                row.addView(kiri)
                row.addView(kanan)
                containerDaftar?.addView(row)
            }
        }
    }
}
