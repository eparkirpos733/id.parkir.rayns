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
import android.view.View
import android.widget.ArrayAdapter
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

class LaporanPeriodeActivity : AppCompatActivity() {

    private data class ItemLaporanKeluar(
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

    private val detailLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            muatTransaksiKeluar()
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
        binding.btnBackLaporan.setOnClickListener { finish() }

        terapkanPeriodeCepat("Harian")
        setupDropdownFilter()
        setupTombolTanggal()
        setupAksi()
        renderRincianKosong()
        muatTransaksiKeluar()
    }

    private fun setupDropdownFilter() {
        val opsiPeriode = listOf("Harian", "Mingguan", "Bulanan", "Semua Waktu")
        binding.actvPeriodeLaporan.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, opsiPeriode))
        binding.actvPeriodeLaporan.setText("Harian", false)
        binding.actvPeriodeLaporan.setOnItemClickListener { _, _, pos, _ ->
            terapkanPeriodeCepat(opsiPeriode.getOrElse(pos) { "Harian" })
            renderLaporan()
        }

        refreshDropdownGate()

        val opsiJenis = listOf("SEMUA", "Motor", "Mobil")
        binding.actvFilterJenis.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, opsiJenis))
        binding.actvFilterJenis.setText("SEMUA", false)
        binding.actvFilterJenis.setOnItemClickListener { _, _, pos, _ ->
            filterJenis = opsiJenis.getOrElse(pos) { "SEMUA" }
            renderLaporan()
        }

        val opsiBayar = listOf("SEMUA", "TUNAI", "QRIS", "UANG_ELEKTRONIK")
        binding.actvFilterBayar.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, opsiBayar))
        binding.actvFilterBayar.setText("SEMUA", false)
        binding.actvFilterBayar.setOnItemClickListener { _, _, pos, _ ->
            filterBayar = opsiBayar.getOrElse(pos) { "SEMUA" }
            renderLaporan()
        }
    }

    private fun refreshDropdownGate() {
        val gates = buildList {
            add("SEMUA")
            semuaItemKeluar
                .map { labelGate(it.kodeGate, it.namaLokasi) }
                .filter { it.isNotBlank() && it != "-" }
                .distinct()
                .sorted()
                .forEach { add(it) }
        }
        val terpilih = if (filterGate in gates) filterGate else "SEMUA"
        filterGate = terpilih
        binding.actvFilterGate.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, gates))
        binding.actvFilterGate.setText(terpilih, false)
        binding.actvFilterGate.setOnItemClickListener { _, _, pos, _ ->
            filterGate = gates.getOrElse(pos) { "SEMUA" }
            renderLaporan()
        }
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

    private fun terapkanPeriodeCepat(periode: String) {
        periodeAktif = periode
        binding.tvBadgePeriodeHeader.text = periode.uppercase(Locale.ROOT)

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        endMillis = cal.timeInMillis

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
        perbaruiLabelTanggal()
    }

    private fun perbaruiLabelTanggal() {
        val dariStr = if (startMillis <= 0L) "Awal" else labelDateFmt.format(Date(startMillis))
        val sampaiStr = labelDateFmt.format(Date(endMillis))
        binding.tvTanggalMulai.text = dariStr
        binding.tvTanggalAkhir.text = sampaiStr
        binding.tvRentangRingkas.text = if (dariStr == sampaiStr) dariStr else "$dariStr - $sampaiStr"
    }

    private fun setupTombolTanggal() {
        binding.cardTanggalMulai.setOnClickListener {
            val cal = Calendar.getInstance().apply { if (startMillis > 0L) timeInMillis = startMillis }
            DatePickerDialog(this, { _, y, m, d ->
                val c = Calendar.getInstance().apply {
                    set(y, m, d, 0, 0, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                startMillis = c.timeInMillis
                periodeAktif = "Custom"
                binding.tvBadgePeriodeHeader.text = "CUSTOM"
                perbaruiLabelTanggal()
                renderLaporan()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }

        binding.cardTanggalAkhir.setOnClickListener {
            val cal = Calendar.getInstance().apply { timeInMillis = endMillis }
            DatePickerDialog(this, { _, y, m, d ->
                val c = Calendar.getInstance().apply {
                    set(y, m, d, 23, 59, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                endMillis = c.timeInMillis
                periodeAktif = "Custom"
                binding.tvBadgePeriodeHeader.text = "CUSTOM"
                perbaruiLabelTanggal()
                renderLaporan()
            }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH)).show()
        }
    }

    private fun setupAksi() {
        binding.btnTerapkanLaporan.setOnClickListener { muatTransaksiKeluar() }
        binding.btnExportCsvLaporan.setOnClickListener { eksporCsv() }
        binding.btnCetakLaporan.setOnClickListener { cetakRekap() }
    }

    private fun renderRincianKosong() {
        renderRincianRows(
            listOf(
                Triple("TUNAI", "0 unit", "Rp 0"),
                Triple("QRIS", "0 unit", "Rp 0"),
                Triple("UANG ELEKTRONIK", "0 unit", "Rp 0"),
                Triple("Motor", "0 unit", ""),
                Triple("Mobil", "0 unit", "")
            )
        )
    }

    private fun renderRincianRows(rows: List<Triple<String, String, String>>) {
        binding.containerRincianLaporan.removeAllViews()
        rows.forEachIndexed { idx, (label, unit, nominal) ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(9), dp(12), dp(9))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#080E1A"))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) topMargin = dp(6)
                }
            }
            row.addView(TextView(this).apply {
                text = label
                setTextColor(Color.parseColor("#CBD5E1"))
                textSize = 12f
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            })
            row.addView(TextView(this).apply {
                text = unit
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
            })
            if (nominal.isNotBlank()) {
                row.addView(TextView(this).apply {
                    text = " • $nominal"
                    setTextColor(Color.parseColor("#38BDF8"))
                    textSize = 12f
                    setTypeface(typeface, Typeface.BOLD)
                })
            }
            binding.containerRincianLaporan.addView(row)
        }
    }

    private fun muatTransaksiKeluar() {
        val endpoint = ambilEndpointD1()
        if (endpoint.isBlank()) {
            semuaItemKeluar = emptyList()
            refreshDropdownGate()
            renderLaporan()
            binding.tvStatusLaporan.text = "Status: Endpoint Cloudflare D1 belum dikonfigurasi."
            return
        }

        binding.tvStatusLaporan.text = "Status: Memuat data transaksi keluar (Cloudflare D1)..."
        Thread {
            val hasil = mutableListOf<ItemLaporanKeluar>()
            var errMsg: String? = null
            try {
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 8000
                    readTimeout = 8000
                    requestMethod = "GET"
                }
                if (conn.responseCode in 200..299) {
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
                                waktuKeluarMillis = if (wKeluar > 0L) wKeluar else wMasuk,
                                biaya = biaya,
                                metodePembayaran = obj.optString("metodePembayaran").ifBlank { "TUNAI" },
                                kodeGate = obj.optString("kodeGate"),
                                namaLokasi = obj.optString("namaLokasi"),
                                fotoKeluarUrl = obj.optString("fotoKeluarUrl")
                            )
                        )
                    }
                } else {
                    errMsg = "HTTP ${conn.responseCode}"
                }
                conn.disconnect()
            } catch (e: Exception) {
                errMsg = e.message ?: "kesalahan jaringan"
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                semuaItemKeluar = hasil.sortedByDescending { it.waktuKeluarMillis }
                refreshDropdownGate()
                renderLaporan()
                binding.tvStatusLaporan.text = if (errMsg == null) {
                    "Status: Memuat ${semuaItemKeluar.size} transaksi keluar (Cloudflare D1)."
                } else {
                    "Status: Gagal memuat data D1 ($errMsg)."
                }
            }
        }.start()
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
                val clean = str.trimEnd('/')
                val urlSiap = if (
                    clean.contains("transaksi", true) ||
                    clean.contains("laporan", true) ||
                    clean.contains("/api/", true)
                ) clean else "$clean/transaksi"
                if (k.contains("d1", true) || k.contains("worker", true)) {
                    return urlSiap
                }
                if (kandidatFallback.isBlank() && k.contains("api", true)) {
                    kandidatFallback = urlSiap
                }
            }
        }
        return kandidatFallback
    }

    private fun parseLongAny(raw: Any?): Long = when (raw) {
        is Long -> raw
        is Int -> raw.toLong()
        is Double -> raw.toLong()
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

    private fun formatTanggalAman(millis: Long): String =
        if (millis > 0L) dateFmt.format(Date(millis)) else "-"

    private fun renderLaporan() {
        val rentangMin = minOf(startMillis, endMillis)
        val rentangMax = maxOf(startMillis, endMillis)

        itemTersaring = semuaItemKeluar.filter { item ->
            val inRange = item.waktuKeluarMillis in rentangMin..rentangMax
            val matchGate = filterGate == "SEMUA" || labelGate(item.kodeGate, item.namaLokasi) == filterGate
            val matchJenis = filterJenis == "SEMUA" || item.jenisKendaraan.equals(filterJenis, true)
            val matchBayar = filterBayar == "SEMUA" || item.metodePembayaran.equals(filterBayar, true)
            inRange && matchGate && matchJenis && matchBayar
        }

        val totalUnit = itemTersaring.size
        val totalPendapatan = itemTersaring.sumOf { it.biaya }

        binding.tvTotalUnitLaporan.text = "$totalUnit Unit"
        binding.tvTotalPendapatanLaporan.text = "Rp ${rupiahFmt.format(totalPendapatan)}"
        binding.tvJudulDaftarLaporan.text = "DAFTAR TRANSAKSI KELUAR ($totalUnit)"

        fun ringkasMetode(key: String, label: String): Triple<String, String, String> {
            val list = itemTersaring.filter { it.metodePembayaran.equals(key, true) }
            return Triple(label, "${list.size} unit", "Rp ${rupiahFmt.format(list.sumOf { it.biaya })}")
        }

        val motorCount = itemTersaring.count { it.jenisKendaraan.equals("Motor", true) }
        val mobilCount = itemTersaring.count { it.jenisKendaraan.equals("Mobil", true) }

        renderRincianRows(
            listOf(
                ringkasMetode("TUNAI", "TUNAI"),
                ringkasMetode("QRIS", "QRIS"),
                ringkasMetode("UANG_ELEKTRONIK", "UANG ELEKTRONIK"),
                Triple("Motor", "$motorCount unit", ""),
                Triple("Mobil", "$mobilCount unit", "")
            )
        )

        binding.containerDaftarTransaksiLaporan.removeAllViews()
        if (itemTersaring.isEmpty()) {
            binding.tvKosongLaporan.visibility = View.VISIBLE
            return
        }
        binding.tvKosongLaporan.visibility = View.GONE

        for (item in itemTersaring) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#080E1A"))
                    setStroke(dp(1), Color.parseColor("#1E293B"))
                }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    detailLauncher.launch(
                        Intent(this@LaporanPeriodeActivity, DetailKendaraanKeluarActivity::class.java).apply {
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
            }

            val kiri = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            kiri.addView(TextView(this).apply {
                text = "${item.platNomor} • ${item.jenisKendaraan}"
                setTextColor(Color.parseColor("#F8FAFC"))
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            })
            kiri.addView(TextView(this).apply {
                val gateInfo = labelGate(item.kodeGate, item.namaLokasi)
                text = "${formatTanggalAman(item.waktuKeluarMillis)} • ${item.metodePembayaran} • $gateInfo"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(0, dp(2), 0, 0)
            })

            val kanan = TextView(this).apply {
                text = "Rp ${rupiahFmt.format(item.biaya)}"
                setTextColor(Color.parseColor("#38BDF8"))
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            }

            row.addView(kiri)
            row.addView(kanan)
            binding.containerDaftarTransaksiLaporan.addView(row)
        }
    }

    private fun escapeCsv(raw: String): String = "\"${raw.replace("\"", "\"\"")}\""

    private fun eksporCsv() {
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
        val periodeLabel = "${if (startMillis <= 0L) "Awal" else labelDateFmt.format(Date(startMillis))} - ${labelDateFmt.format(Date(endMillis))}"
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

    private fun cetakRekap() {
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
        super.onDestroy()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}
