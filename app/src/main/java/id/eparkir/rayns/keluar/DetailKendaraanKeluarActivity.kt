package id.eparkir.rayns.keluar

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Base64
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import id.eparkir.rayns.databinding.ActivityDetailKendaraanKeluarBinding
import id.eparkir.rayns.keluar.config.KeluarFirebaseStore
import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import id.eparkir.rayns.pembayaran.QrisConfigStore
import id.eparkir.rayns.pembayaran.QrisDinamisHelper
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.printer.PrinterBottomSheetDialog
import id.eparkir.rayns.printer.PrinterManager
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.tarif.config.TarifFirebaseStore
import id.eparkir.rayns.tarif.controller.KalkulatorTarifController
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import id.eparkir.rayns.template.CustomTemplateStruk
import id.eparkir.rayns.template.DataStrukKeluar
import id.eparkir.rayns.template.ExtraTemplateConfig
import id.eparkir.rayns.template.ItemTemplateStruk
import id.eparkir.rayns.template.PerataanTeksStruk
import id.eparkir.rayns.template.StrukKeluarFormatter
import id.eparkir.rayns.template.TemplateStrukKeluar
import id.eparkir.rayns.template.TemplateStrukStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.ceil

class DetailKendaraanKeluarActivity : AppCompatActivity() {

    private enum class HalamanDetail { SATU_DETAIL, DUA_EDIT, TIGA_PREVIEW }

    private data class OpsiTemplateDetail(
        val id: String,
        val labelTampilan: String,
        val jenisEnum: TemplateStrukKeluar,
        val custom: CustomTemplateStruk,
        val rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER
    )

    private data class QrisFallbackData(
        val merchant: String = "",
        val base64: String = "",
        val url: String = "",
        val payloadStatis: String = ""
    )

    private lateinit var binding: ActivityDetailKendaraanKeluarBinding
    private lateinit var store: KeluarFirebaseStore
    private lateinit var templateStore: TemplateStrukStore
    private lateinit var qrisConfigStore: QrisConfigStore
    private lateinit var printerConfigStore: PrinterConfigStore
    private lateinit var printerManager: PrinterManager
    private lateinit var tarifStore: TarifFirebaseStore

    private val kalkulatorTarif = KalkulatorTarifController()
    private val formatter = StrukKeluarFormatter()

    private fun buatDateFormat(): SimpleDateFormat =
        SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).apply { isLenient = false }

    private var aturanTarifAktif: AturanTarifParkir? = null
    private var halamanAktif: HalamanDetail = HalamanDetail.SATU_DETAIL
    private var daftarOpsiTemplate: List<OpsiTemplateDetail> = emptyList()
    private var opsiTemplateTerpilih: OpsiTemplateDetail? = null
    private var templateTerpilih: TemplateStrukKeluar = TemplateStrukKeluar.STANDAR_POS
    private var metodePembayaranAktif: MetodePembayaranKeluar = MetodePembayaranKeluar.TUNAI

    private var terakhirAutoConnectBtMs: Long = 0L
    private var pendingBarisCetak: List<PrinterManager.BarisCetakEscPos>? = null
    private var pendingTeksCetak: String? = null
    private var sedangMengisiForm: Boolean = false
    private var sedangMengisiTarifOtomatis: Boolean = false
    private var sedangMenghitungSisaSaldo: Boolean = false
    private var bayarKartuDieditManual: Boolean = false
    private var sisaSaldoDieditManual: Boolean = false
    private var tarifDieditManual: Boolean = false

    private val fotoKeluarDownloadInFlight = ConcurrentHashMap<String, AtomicBoolean>()
    private val qrisDownloadInFlight = ConcurrentHashMap<String, AtomicBoolean>()

    private var transaksiId: String = ""
    private var platNomor: String = ""
    private var jenisKendaraan: String = ""
    private var waktuMasuk: String = ""
    private var waktuKeluar: String = ""
    private var durasiTeks: String = ""
    private var tarifParkir: Long = 0L
    private var fotoKeluarUrl: String = ""
    private var kodeGate: String = ""
    private var namaLokasi: String = ""
    private var alamatLokasi: String = ""

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val connectGranted = grants[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        val baris = pendingBarisCetak
        val teks = pendingTeksCetak
        pendingBarisCetak = null
        pendingTeksCetak = null
        if (connectGranted && baris != null) {
            val cfg = printerConfigStore.muat()
            val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
            val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58
            kirimBarisKePrinterBluetooth(baris, target, lebarMm)
        } else if (connectGranted && teks != null) {
            val cfg = printerConfigStore.muat()
            val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
            val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58
            kirimKePrinterBluetooth(teks, target, lebarMm)
        } else if (baris != null || teks != null) {
            binding.tvStatusDetailKeluar.text = "Status: Izin Bluetooth belum diberikan."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailKendaraanKeluarBinding.inflate(layoutInflater)
        setContentView(binding.root)

        store = KeluarFirebaseStore(context = this)
        tarifStore = TarifFirebaseStore(this)
        templateStore = TemplateStrukStore(this)
        qrisConfigStore = QrisConfigStore(this)
        printerConfigStore = PrinterConfigStore(this)
        printerManager = PrinterManager(this)
        templateTerpilih = templateStore.ambilTemplateAktif()

        binding.topAppBarDetailKeluar.title = "Detail Kendaraan Keluar"
        binding.topAppBarDetailKeluar.subtitle = "Detail, edit, preview struk & hapus data keluar"
        binding.topAppBarDetailKeluar.setNavigationOnClickListener { tanganiNavigasiKembali() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = tanganiNavigasiKembali()
        })

        transaksiId = intent.getStringExtra("TRANSAKSI_ID").orEmpty().trim()
        platNomor = intent.getStringExtra("PLAT_NOMOR").orEmpty().trim()
        jenisKendaraan = intent.getStringExtra("JENIS_KENDARAAN").orEmpty().trim()
        waktuMasuk = normalisasiWaktuIntent(intent.getStringExtra("WAKTU_MASUK").orEmpty())
        waktuKeluar = normalisasiWaktuIntent(intent.getStringExtra("WAKTU_KELUAR").orEmpty())
        durasiTeks = intent.getStringExtra("DURASI_TEKS").orEmpty().trim()
        tarifParkir = intent.getLongExtra("TARIF_PARKIR", 0L).coerceAtLeast(0L)
        fotoKeluarUrl = intent.getStringExtra("FOTO_KELUAR_URL").orEmpty().trim()
            .ifBlank { store.ambilFotoKeluarUrl(transaksiId) }
        if (fotoKeluarUrl.isNotBlank() && transaksiId.isNotBlank()) {
            store.simpanFotoKeluarUrl(transaksiId, fotoKeluarUrl)
        }
        kodeGate = intent.getStringExtra("KODE_GATE").orEmpty().trim().ifBlank { store.ambilKodeGate(transaksiId) }
        namaLokasi = intent.getStringExtra("NAMA_LOKASI").orEmpty().trim().ifBlank { store.ambilNamaLokasi(transaksiId) }
        alamatLokasi = intent.getStringExtra("ALAMAT_LOKASI").orEmpty().trim()

        setupDropdownMetodePembayaran()
        setupDropdownTemplate()
        pasangAutoFormatTanggalJam(binding.etWaktuMasukKeluarDetail)
        pasangAutoFormatTanggalJam(binding.etWaktuKeluarKeluarDetail)
        setupPerhitunganTarifOtomatis()
        setupAutoHitungSisaSaldoDetail()
        isiFormDariState()
        perbaruiInfoHalamanSatu()
        tampilkanHalaman(HalamanDetail.SATU_DETAIL)
        setupTombolAksi()
        muatAturanTarifAktif()
        muatLokasiJikaKosong()
        if (fotoKeluarUrl.isNotBlank()) {
            muatFotoKeluarDariUrl(fotoKeluarUrl) { bmp ->
                val ivFoto = binding.root.findViewById<ImageView>(
                    resources.getIdentifier("ivFotoKeluarDetail", "id", packageName)
                )
                if (bmp != null && ivFoto != null) {
                    ivFoto.visibility = View.VISIBLE
                    ivFoto.setImageBitmap(bmp)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        templateStore = TemplateStrukStore(this)
        refreshDropdownTemplate(pertahankanPilihanSaatIni = true)
        if (metodePembayaranAktif == MetodePembayaranKeluar.QRIS) muatGambarQrisDetail()
        if (halamanAktif == HalamanDetail.TIGA_PREVIEW) {
            binding.tvPreviewStrukDetail.text = bangunStrukTerformat().first
        }
        siapkanKoneksiBluetoothOtomatis()
    }

    private fun siapkanKoneksiBluetoothOtomatis() {
        val cfg = printerConfigStore.muat()
        val jalur = cfg.metodeKoneksi.trim().uppercase(Locale.ROOT)
        if (!jalur.contains("BT") && !jalur.contains("BLUETOOTH")) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val connectOk = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
            if (!connectOk) return
        }

        val sekarang = System.currentTimeMillis()
        if (sekarang - terakhirAutoConnectBtMs < 4_000L) return
        terakhirAutoConnectBtMs = sekarang

        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
        printerManager.hubungkanBluetoothOtomatis(namaPerangkatTujuan = target)
    }

    private fun parseAngkaEditText(editText: EditText, fallback: Long = 0L): Long {
        val digits = editText.text?.toString()?.replace(Regex("[^0-9]"), "").orEmpty()
        return if (digits.isEmpty()) fallback else digits.toLongOrNull() ?: fallback
    }

    private fun scanSharedPrefsQrisFallback(): QrisFallbackData {
        val prefsDir = File(applicationInfo.dataDir, "shared_prefs")
        if (!prefsDir.exists() || !prefsDir.isDirectory) return QrisFallbackData()

        var merchant = ""
        var base64 = ""
        var url = ""
        var payloadStatis = ""

        val files = prefsDir.listFiles { f -> f.isFile && f.name.endsWith(".xml") }.orEmpty()
        for (file in files) {
            val prefsName = file.name.removeSuffix(".xml")
            val prefs = try {
                getSharedPreferences(prefsName, Context.MODE_PRIVATE)
            } catch (_: Exception) {
                continue
            }
            for ((k, v) in prefs.all) {
                val str = (v as? String)?.trim().orEmpty()
                if (str.isBlank()) continue
                val kl = k.lowercase(Locale.ROOT)
                when {
                    merchant.isBlank() && (kl.contains("merchant_qris") || kl.contains("namamerchant") || kl.startsWith("merchant_")) ->
                        merchant = str
                    base64.isBlank() && (kl.contains("qrisbase64") || kl.startsWith("image_")) ->
                        base64 = str
                    url.isBlank() && (kl.contains("qrisurl") || kl.startsWith("url_")) && str.startsWith("http", true) ->
                        url = str
                    payloadStatis.isBlank() && (kl.contains("payload") || kl.startsWith("000201")) ->
                        payloadStatis = str
                    str.startsWith("{") && (kl.contains("qris") || kl.contains("bayar") || kl.contains("pembayaran")) -> {
                        try {
                            val obj = JSONObject(str)
                            if (merchant.isBlank()) merchant = obj.optString("namaMerchantQris").ifBlank { obj.optString("merchant") }.trim()
                            if (base64.isBlank()) base64 = obj.optString("qrisBase64").ifBlank { obj.optString("imageBase64") }.trim()
                            if (url.isBlank()) url = obj.optString("qrisUrl").ifBlank { obj.optString("url") }.trim()
                            if (payloadStatis.isBlank()) payloadStatis = obj.optString("qrisPayloadStatis").ifBlank { obj.optString("payload") }.trim()
                        } catch (_: Exception) {
                        }
                    }
                    str.startsWith("[") && (kl.contains("qris") || kl.contains("bayar") || kl.contains("pembayaran")) -> {
                        try {
                            val arr = JSONArray(str)
                            for (i in 0 until arr.length()) {
                                val obj = arr.optJSONObject(i) ?: continue
                                if (merchant.isBlank()) merchant = obj.optString("namaMerchantQris").trim()
                                if (base64.isBlank()) base64 = obj.optString("qrisBase64").trim()
                                if (url.isBlank()) url = obj.optString("qrisUrl").trim()
                                if (payloadStatis.isBlank()) payloadStatis = obj.optString("qrisPayloadStatis").trim()
                                if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
                            }
                        } catch (_: Exception) {
                        }
                    }
                }
            }
        }

        return QrisFallbackData(merchant, base64, url, payloadStatis)
    }

    private fun decodeBitmapAman(rawBase64: String): Bitmap? {
        if (rawBase64.isBlank()) return null
        return try {
            val clean = if (rawBase64.startsWith("data:image", true)) {
                rawBase64.substringAfter(",", "")
            } else {
                rawBase64
            }
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun cariFileCacheQrisLokal(): Bitmap? {
        val dirs = listOf(cacheDir, filesDir)
        for (dir in dirs) {
            val candidates = dir.listFiles { f ->
                f.isFile && f.name.contains("qris", true) &&
                    (f.name.endsWith(".jpg", true) || f.name.endsWith(".jpeg", true) || f.name.endsWith(".png", true))
            }.orEmpty().sortedByDescending { it.lastModified() }
            for (file in candidates) {
                val bmp = BitmapFactory.decodeFile(file.absolutePath)
                if (bmp != null) return bmp
            }
        }
        return null
    }

    private fun buatBitmapPlaceholderQris(pesan: String): Bitmap {
        val w = 360
        val h = 360
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRect(8f, 8f, w - 8f, h - 8f, borderPaint)

        val textPaint = Paint().apply {
            color = Color.parseColor("#334155")
            textSize = 22f
            textAlign = Paint.Align.CENTER
            isAntiAlias = true
        }
        canvas.drawText("QRIS Belum Tersimpan", w / 2f, 155f, textPaint)
        textPaint.textSize = 16f
        textPaint.color = Color.parseColor("#64748B")
        canvas.drawText(pesan.take(36), w / 2f, 195f, textPaint)
        return bmp
    }

    private fun muatGambarQrisDetail() {
        val tagihan = parseAngkaEditText(binding.etTarifKeluarDetail, tarifParkir)
        val ivQris = binding.root.findViewById<ImageView>(
            resources.getIdentifier("ivQrisDetail", "id", packageName)
        ) ?: return

        val gateSnapshot = kodeGate
        val lokasiSnapshot = namaLokasi

        Thread {
            val resolved = qrisConfigStore.resolveQrisConfig(gateSnapshot, lokasiSnapshot)
            val fallback = if (
                resolved.base64.isBlank() && resolved.url.isBlank() && resolved.payloadStatis.isBlank()
            ) {
                scanSharedPrefsQrisFallback()
            } else {
                QrisFallbackData()
            }

            val merchant = resolved.merchant.ifBlank { fallback.merchant }.ifBlank { "QRIS Parkir" }
            val base64 = resolved.base64.ifBlank { fallback.base64 }
            val url = resolved.url.ifBlank { fallback.url }
            val payloadStatis = resolved.payloadStatis.ifBlank { fallback.payloadStatis }

            val bmpFromBase64 = qrisConfigStore.decodeBitmap(base64) ?: decodeBitmapAman(base64)
            val bmpFromPayload = if (bmpFromBase64 == null && payloadStatis.startsWith("000201")) {
                val payload = QrisDinamisHelper.buatPayloadDinamis(payloadStatis, tagihan) ?: payloadStatis
                QrisDinamisHelper.generateQrBitmap(payload)
            } else null

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                binding.root.findViewById<TextView>(
                    resources.getIdentifier("tvMerchantQrisDetail", "id", packageName)
                )?.text = "Merchant: $merchant"
                binding.root.findViewById<TextView>(
                    resources.getIdentifier("tvNominalQrisDetail", "id", packageName)
                )?.text = "Nominal Otomatis: ${formatRupiah(tagihan)}"

                when {
                    bmpFromBase64 != null -> ivQris.setImageBitmap(bmpFromBase64)
                    bmpFromPayload != null -> ivQris.setImageBitmap(bmpFromPayload)
                    url.startsWith("http", ignoreCase = true) -> {
                        val cacheKey = (gateSnapshot.ifBlank { lokasiSnapshot }.ifBlank { "default" })
                            .replace(Regex("[^A-Za-z0-9_-]"), "_")
                        val lock = qrisDownloadInFlight.computeIfAbsent(cacheKey) { AtomicBoolean(false) }
                        if (!lock.compareAndSet(false, true)) return@runOnUiThread
                        val cacheFile = File(cacheDir, "qris_detail_$cacheKey.jpg")
                        Thread {
                            try {
                                val ok = FotoStorageClient.downloadKeFile(url, cacheFile)
                                val downloaded = if (ok && cacheFile.exists()) {
                                    BitmapFactory.decodeFile(cacheFile.absolutePath)
                                } else {
                                    cariFileCacheQrisLokal()
                                }
                                runOnUiThread {
                                    if (isFinishing || isDestroyed) return@runOnUiThread
                                    ivQris.setImageBitmap(downloaded ?: buatBitmapPlaceholderQris("Gagal muat URL QRIS"))
                                }
                            } finally {
                                lock.set(false)
                            }
                        }.start()
                    }
                    else -> {
                        val cached = cariFileCacheQrisLokal()
                        ivQris.setImageBitmap(cached ?: buatBitmapPlaceholderQris("Atur di Pengaturan QRIS"))
                    }
                }
            }
        }.start()
    }

    private fun fileCacheFotoKeluar(url: String = fotoKeluarUrl): File {
        val key = transaksiId.ifBlank { url.hashCode().toString() }
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(cacheDir, "foto_keluar_$key.jpg")
    }

    private fun muatFotoKeluarDariUrl(url: String, onLoaded: (Bitmap?) -> Unit) {
        val bersih = url.trim()
        if (bersih.isBlank()) {
            onLoaded(null)
            return
        }
        val cacheFile = fileCacheFotoKeluar(bersih)
        if (cacheFile.exists() && cacheFile.length() > 0L) {
            BitmapFactory.decodeFile(cacheFile.absolutePath)?.let {
                onLoaded(it)
                return
            }
        }
        val lockKey = "${transaksiId}_${bersih.hashCode()}"
        val lock = fotoKeluarDownloadInFlight.computeIfAbsent(lockKey) { AtomicBoolean(false) }
        if (!lock.compareAndSet(false, true)) return
        Thread {
            try {
                var bmp: Bitmap? = null
                if (FotoStorageClient.downloadKeFile(bersih, cacheFile)) {
                    bmp = BitmapFactory.decodeFile(cacheFile.absolutePath)
                } else if (cacheFile.exists()) {
                    bmp = BitmapFactory.decodeFile(cacheFile.absolutePath)
                }
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) onLoaded(bmp)
                }
            } finally {
                lock.set(false)
            }
        }.start()
    }

    private fun setupDropdownMetodePembayaran() {
        val daftarMetode = MetodePembayaranKeluar.entries
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarMetode.map { it.name })
        binding.actvMetodeBayarDetail.setAdapter(adapter)
        binding.actvMetodeBayarDetail.setText(metodePembayaranAktif.name, false)
        tampilkanPanelPembayaran(metodePembayaranAktif)

        binding.actvMetodeBayarDetail.setOnItemClickListener { _, _, position, _ ->
            val dipilih = daftarMetode.getOrElse(position) { MetodePembayaranKeluar.TUNAI }
            metodePembayaranAktif = dipilih
            tampilkanPanelPembayaran(dipilih)
            hitungKembalianDetail()
            hitungSisaSaldoDetailOtomatis()
        }

        binding.etUangDiterimaDetail.doAfterTextChanged { hitungKembalianDetail() }
    }

    private fun tampilkanPanelPembayaran(metode: MetodePembayaranKeluar) {
        binding.containerBayarTunaiDetail.visibility = if (metode == MetodePembayaranKeluar.TUNAI) View.VISIBLE else View.GONE
        binding.containerBayarQrisDetail.visibility = if (metode == MetodePembayaranKeluar.QRIS) View.VISIBLE else View.GONE
        binding.containerBayarKartuDetail.visibility = if (metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) View.VISIBLE else View.GONE
        if (metode == MetodePembayaranKeluar.QRIS) muatGambarQrisDetail()
        if (metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) hitungSisaSaldoDetailOtomatis()
    }

    private fun setupAutoHitungSisaSaldoDetail() {
        val etBayarKartu = binding.root.findViewById<EditText>(
            resources.getIdentifier("etBayarKartuDetail", "id", packageName)
        )
        binding.etSaldoAwalDetail.doAfterTextChanged {
            if (!sedangMenghitungSisaSaldo) {
                sisaSaldoDieditManual = false
                hitungSisaSaldoDetailOtomatis()
            }
        }
        etBayarKartu?.doAfterTextChanged { raw ->
            if (!sedangMenghitungSisaSaldo) {
                bayarKartuDieditManual = !raw.isNullOrBlank()
                sisaSaldoDieditManual = false
                hitungSisaSaldoDetailOtomatis()
            }
        }
        binding.etSisaSaldoDetail.doAfterTextChanged { raw ->
            if (!sedangMenghitungSisaSaldo) {
                sisaSaldoDieditManual = !raw.isNullOrBlank()
            }
        }
    }

    private fun hitungSisaSaldoDetailOtomatis() {
        if (sedangMenghitungSisaSaldo) return
        if (metodePembayaranAktif != MetodePembayaranKeluar.UANG_ELEKTRONIK) return

        val tagihan = parseAngkaEditText(binding.etTarifKeluarDetail, tarifParkir)
        val saldoAwalRaw = binding.etSaldoAwalDetail.text?.toString()
            ?.replace(Regex("[^0-9]"), "").orEmpty()
        val etBayarKartu = binding.root.findViewById<EditText>(
            resources.getIdentifier("etBayarKartuDetail", "id", packageName)
        )
        val bayarKartuRaw = etBayarKartu?.text?.toString()
            ?.replace(Regex("[^0-9]"), "").orEmpty()

        sedangMenghitungSisaSaldo = true
        try {
            if (saldoAwalRaw.isEmpty()) {
                if (!bayarKartuDieditManual) etBayarKartu?.setText("")
                if (!sisaSaldoDieditManual) binding.etSisaSaldoDetail.setText("")
                return
            }

            val saldoAwal = saldoAwalRaw.toLongOrNull() ?: 0L
            val nominalTerpotong = if (bayarKartuDieditManual && bayarKartuRaw.isNotEmpty()) {
                bayarKartuRaw.toLongOrNull() ?: tagihan
            } else {
                etBayarKartu?.setText(tagihan.toString())
                tagihan
            }

            if (!sisaSaldoDieditManual) {
                val sisaSaldo = (saldoAwal - nominalTerpotong).coerceAtLeast(0L)
                binding.etSisaSaldoDetail.setText(sisaSaldo.toString())
            }
        } finally {
            sedangMenghitungSisaSaldo = false
        }
    }

    private fun hitungKembalianDetail() {
        val tagihan = parseAngkaEditText(binding.etTarifKeluarDetail, tarifParkir)
        val diterima = parseAngkaEditText(binding.etUangDiterimaDetail, 0L)
        val kembalian = (diterima - tagihan).coerceAtLeast(0L)
        binding.tvKembalianDetail.text = "Kembalian: ${formatRupiah(kembalian)}"
    }

    private fun susunDetailPembayaran(tagihan: Long): DetailPembayaranKeluar {
        val metode = MetodePembayaranKeluar.entries.firstOrNull {
            it.name.equals(binding.actvMetodeBayarDetail.text?.toString()?.trim(), ignoreCase = true)
        } ?: metodePembayaranAktif
        metodePembayaranAktif = metode

        val diterima = parseAngkaEditText(binding.etUangDiterimaDetail, tagihan)
        val kembalian = (diterima - tagihan).coerceAtLeast(0L)
        val refQris = binding.etRefQrisDetail.text?.toString()?.trim().orEmpty()
        val namaKartu = binding.root.findViewById<EditText>(
            resources.getIdentifier("etNamaKartuDetail", "id", packageName)
        )?.text?.toString()?.trim().orEmpty()
        val noKartuInput = binding.etNomorKartuDetail.text?.toString()?.trim().orEmpty()
        val noKartu = when {
            namaKartu.isNotBlank() && noKartuInput.isNotBlank() -> "$namaKartu - $noKartuInput"
            noKartuInput.isNotBlank() -> noKartuInput
            else -> namaKartu
        }
        val saldoAwal = parseAngkaEditText(binding.etSaldoAwalDetail, 0L)
        val bayarKartu = binding.root.findViewById<EditText>(
            resources.getIdentifier("etBayarKartuDetail", "id", packageName)
        )?.let { parseAngkaEditText(it, tagihan) } ?: tagihan
        val sisaSaldoRaw = binding.etSisaSaldoDetail.text?.toString()?.replace(Regex("[^0-9]"), "").orEmpty()
        val sisaSaldo = sisaSaldoRaw.toLongOrNull()
            ?: if (saldoAwal > 0L) (saldoAwal - bayarKartu).coerceAtLeast(0L) else 0L
        val qris = qrisConfigStore.resolveQrisConfig(kodeGate, namaLokasi)
        val merchantEfektif = qris.merchant.ifBlank { "QRIS Parkir" }

        return DetailPembayaranKeluar(
            metode = metode,
            tagihanParkir = tagihan,
            uangDiterima = diterima,
            kembalian = kembalian,
            nomorReferensiQris = refQris,
            namaMerchantQris = merchantEfektif,
            qrisTersedia = merchantEfektif.isNotBlank() || refQris.isNotBlank(),
            nomorKartu = noKartu,
            saldoAwal = saldoAwal,
            pembayaranParkirKartu = bayarKartu,
            saldoTersisa = sisaSaldo,
            saldoTersisaDieditManual = sisaSaldoRaw.isNotEmpty()
        )
    }

    private fun normalisasiWaktuIntent(raw: String): String {
        val bersih = raw.trim()
        if (bersih.isEmpty()) return ""
        val millis = bersih.toLongOrNull()
        if (millis != null && millis > 1_000_000_000_000L) return buatDateFormat().format(Date(millis))
        parseMillis(bersih)?.let { return buatDateFormat().format(Date(it)) }
        return bersih
    }

    private fun muatLokasiJikaKosong() {
        if (namaLokasi.isNotBlank() && alamatLokasi.isNotBlank() && kodeGate.isNotBlank()) return
        store.muatLokasiAktif { kode, nama, alamat ->
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (kodeGate.isBlank()) kodeGate = kode
                if (namaLokasi.isBlank()) namaLokasi = nama
                if (alamatLokasi.isBlank()) alamatLokasi = alamat
                perbaruiInfoHalamanSatu()
                if (metodePembayaranAktif == MetodePembayaranKeluar.QRIS) muatGambarQrisDetail()
                if (halamanAktif == HalamanDetail.TIGA_PREVIEW) {
                    binding.tvPreviewStrukDetail.text = bangunStrukTerformat().first
                }
            }
        }
    }

    private fun muatAturanTarifAktif() {
        tarifStore.muat(
            onSukses = { aturan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    aturanTarifAktif = aturan
                    if (!tarifDieditManual) {
                        hitungDanTerapkanTarifOtomatis(paksaTimpaManual = false)
                        if (halamanAktif == HalamanDetail.SATU_DETAIL) {
                            perbaruiInfoHalamanSatu()
                        }
                    }
                }
            },
            onGagal = {}
        )
    }

    private fun setupPerhitunganTarifOtomatis() {
        binding.etWaktuMasukKeluarDetail.doAfterTextChanged { raw ->
            if (!sedangMengisiForm) {
                val teks = raw?.toString()?.trim().orEmpty()
                if (teks.length in 16..19 && parseMillis(teks) != null) {
                    tarifDieditManual = false
                    hitungDanTerapkanTarifOtomatis(paksaTimpaManual = true)
                }
            }
        }
        binding.etWaktuKeluarKeluarDetail.doAfterTextChanged { raw ->
            if (!sedangMengisiForm) {
                val teks = raw?.toString()?.trim().orEmpty()
                if (teks.length in 16..19 && parseMillis(teks) != null) {
                    tarifDieditManual = false
                    hitungDanTerapkanTarifOtomatis(paksaTimpaManual = true)
                }
            }
        }
        binding.rgJenisKeluarDetail.setOnCheckedChangeListener { _, _ ->
            if (!sedangMengisiForm) {
                tarifDieditManual = false
                hitungDanTerapkanTarifOtomatis(paksaTimpaManual = true)
            }
        }
        binding.etTarifKeluarDetail.doAfterTextChanged {
            if (!sedangMengisiForm && !sedangMengisiTarifOtomatis) {
                tarifDieditManual = true
            }
            bayarKartuDieditManual = false
            sisaSaldoDieditManual = false
            hitungKembalianDetail()
            hitungSisaSaldoDetailOtomatis()
            if (metodePembayaranAktif == MetodePembayaranKeluar.QRIS) muatGambarQrisDetail()
        }
    }

    private fun hitungTarifDariInput(
        masukStr: String,
        keluarStr: String,
        jenisStr: String,
        fallbackTarif: Long
    ): Pair<Long, String> {
        val mMillis = parseMillis(masukStr)
        val kMillis = parseMillis(keluarStr)
        if (mMillis == null || kMillis == null) {
            return fallbackTarif to durasiTeks.ifBlank { "-" }
        }
        if (kMillis < mMillis) {
            return fallbackTarif to "Invalid"
        }

        val selisihMs = (kMillis - mMillis).coerceAtLeast(0L)
        val durasiJam = if (selisihMs <= 0L) 1 else ceil(selisihMs / 3_600_000.0).toInt().coerceAtLeast(1)
        val durasiMenit = if (selisihMs > 0L) ceil(selisihMs / 60_000.0).toLong() else (durasiJam * 60L)

        val aturan = aturanTarifAktif
        if (aturan == null) {
            val isMobil = jenisStr.equals("Mobil", ignoreCase = true)
            val tarifDefault = if (isMobil) 5000L * durasiJam else 2000L * durasiJam
            return tarifDefault to "$durasiJam Jam"
        }

        val tarifOtomatis = kalkulatorTarif.hitungTotalTarif(
            jenisKendaraan = jenisStr,
            durasiMenit = durasiMenit,
            aturan = aturan,
            tiketHilang = false
        )
        return tarifOtomatis to "$durasiJam Jam"
    }

    private fun hitungDanTerapkanTarifOtomatis(paksaTimpaManual: Boolean) {
        if (tarifDieditManual && !paksaTimpaManual) return

        val masukStr = binding.etWaktuMasukKeluarDetail.text?.toString()?.trim().orEmpty()
        val keluarStr = binding.etWaktuKeluarKeluarDetail.text?.toString()?.trim().orEmpty()
        val jenisStr = if (binding.rbMobilKeluarDetail.isChecked) "Mobil" else "Motor"

        val (tarifBaru, durasiBaru) = hitungTarifDariInput(masukStr, keluarStr, jenisStr, tarifParkir)
        durasiTeks = durasiBaru
        if (durasiBaru != "Invalid") {
            tarifParkir = tarifBaru
        }

        sedangMengisiTarifOtomatis = true
        binding.etTarifKeluarDetail.setText(tarifParkir.toString())
        sedangMengisiTarifOtomatis = false

        bayarKartuDieditManual = false
        sisaSaldoDieditManual = false
        hitungSisaSaldoDetailOtomatis()
        if (metodePembayaranAktif == MetodePembayaranKeluar.QRIS) muatGambarQrisDetail()

        if (durasiBaru == "Invalid") {
            binding.tvStatusDetailKeluar.text = "Status: Waktu keluar lebih awal dari waktu masuk."
        }
        if (paksaTimpaManual) tarifDieditManual = false
    }

    private fun normalisasiModeTiket(raw: String, fallback: String): String {
        val upper = raw.trim().uppercase(Locale.ROOT)
        return when {
            upper.contains("ANGKA") || upper == "NUMERIC" || upper == "NUMBER" -> "ANGKA"
            upper.contains("ALFA") || upper == "ALPHANUMERIC" -> "ALFANUMERIK"
            else -> fallback.uppercase(Locale.ROOT)
        }
    }

    private fun formatKodeTiketDenganTemplate(
        rawKode: String,
        custom: CustomTemplateStruk
    ): String {
        val bersih = rawKode.trim()
        if (bersih.isEmpty()) return ""
        val prefix = custom.prefixTiket.trim().ifBlank { custom.template.prefixTiketDefault }
        val mode = normalisasiModeTiket(custom.modeGenerateTiket, custom.template.modeTiketDefault)

        return when (mode) {
            "ANGKA" -> {
                val digits = bersih.filter { it.isDigit() }.ifEmpty {
                    abs(bersih.hashCode()).toString().take(6).padStart(6, '0')
                }
                if (prefix.isNotEmpty()) "$prefix$digits" else digits
            }
            else -> {
                val sudahBerprefix = prefix.isNotEmpty() && bersih.startsWith(prefix, ignoreCase = true)
                if (sudahBerprefix) bersih else "$prefix$bersih"
            }
        }
    }

    private fun bangunDaftarOpsiTemplate(): List<OpsiTemplateDetail> {
        val userKey = templateStore.getCurrentUserKey()
        val templatePrefs = getSharedPreferences("eparkir_template_list_$userKey", MODE_PRIVATE)
        val rawJson = templatePrefs.getString("items_$userKey", "[]").orEmpty()

        val hasil = mutableListOf<OpsiTemplateDetail>()
        val idSudahMasuk = mutableSetOf<String>()

        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank() || !idSudahMasuk.add(id)) continue

                val kodeJenis = obj.optString("jenisKode").ifBlank {
                    obj.optString("jenisTemplate", TemplateStrukKeluar.STANDAR_POS.kode)
                }
                val jenis = TemplateStrukKeluar.fromKode(kodeJenis)

                val extraRaw = obj.optString("extraJson").ifBlank {
                    templateStore.ambilExtraTemplate(id, userKey).toJson()
                }
                val extra = ExtraTemplateConfig.fromJson(extraRaw)

                val rataFooterItem = templatePrefs.getString("rata_footer_$id", null)
                    ?.let { PerataanTeksStruk.fromKode(it) }
                    ?: templatePrefs.getString("rata_footer_${jenis.kode}", null)
                        ?.let { PerataanTeksStruk.fromKode(it) }
                    ?: PerataanTeksStruk.CENTER

                val kodeGateItem = obj.optString("kodeGate").trim().ifBlank { jenis.kodeGateDefault }
                val labelTiketItem = obj.optString("labelTiket").trim().ifBlank { jenis.labelTiketDefault }
                val prefixTiketItem = obj.optString("prefixTiket").trim().ifBlank { jenis.prefixTiketDefault }
                val modeTiketItem = normalisasiModeTiket(
                    obj.optString("modeGenerateTiket"),
                    jenis.modeTiketDefault
                )

                val item = ItemTemplateStruk(
                    id = id,
                    namaTemplate = obj.optString("namaTemplate").trim().ifBlank { jenis.labelTampilan },
                    jenisTemplate = jenis,
                    judul = obj.optString("judul").ifBlank { obj.optString("judulStruk") },
                    labelLokasi = obj.optString("labelLokasi"),
                    alamatGedung = obj.optString("alamatGedung"),
                    kodeGate = kodeGateItem,
                    labelTiket = labelTiketItem,
                    prefixTiket = prefixTiketItem,
                    modeGenerateTiket = modeTiketItem,
                    catatanTambahan = obj.optString("catatanTambahan"),
                    fotoGedungBase64 = obj.optString("fotoGedungBase64"),
                    footer = obj.optString("footer").ifBlank { obj.optString("footerStruk") },
                    isDefaultItem = obj.optBoolean("isDefaultItem", false),
                    rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                    rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLabelLokasi")),
                    rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat")),
                    extra = extra
                )
                hasil.add(
                    OpsiTemplateDetail(
                        id = id,
                        labelTampilan = item.namaTemplate,
                        jenisEnum = jenis,
                        custom = item.toCustomTemplateStruk(),
                        rataFooter = rataFooterItem
                    )
                )
            }
        } catch (_: Exception) {
        }

        if (hasil.isEmpty()) {
            TemplateStrukKeluar.entries.forEach { enumTpl ->
                val rataFooter = templatePrefs.getString("rata_footer_${enumTpl.kode}", null)
                    ?.let { PerataanTeksStruk.fromKode(it) }
                    ?: PerataanTeksStruk.CENTER
                hasil.add(
                    OpsiTemplateDetail(
                        id = "bawaan_${enumTpl.kode}",
                        labelTampilan = enumTpl.labelTampilan,
                        jenisEnum = enumTpl,
                        custom = templateStore.ambilCustomTemplate(enumTpl),
                        rataFooter = rataFooter
                    )
                )
            }
        }
        return hasil
    }

    private fun refreshDropdownTemplate(pertahankanPilihanSaatIni: Boolean) {
        val daftarBaru = bangunDaftarOpsiTemplate()
        daftarOpsiTemplate = daftarBaru

        val aktifStore = templateStore.ambilTemplateAktif()
        val targetLabel = if (pertahankanPilihanSaatIni) {
            opsiTemplateTerpilih?.labelTampilan.orEmpty()
                .ifBlank { binding.actvTemplateKeluarDetail.text?.toString()?.trim().orEmpty() }
                .ifBlank { aktifStore.labelTampilan }
        } else {
            aktifStore.labelTampilan
        }

        val terpilih = daftarBaru.firstOrNull {
            it.labelTampilan.equals(targetLabel, ignoreCase = true) ||
                it.jenisEnum.name.equals(targetLabel, ignoreCase = true) ||
                it.jenisEnum.kode.equals(targetLabel, ignoreCase = true)
        } ?: daftarBaru.firstOrNull { it.jenisEnum == aktifStore } ?: daftarBaru.first()

        opsiTemplateTerpilih = terpilih
        templateTerpilih = terpilih.jenisEnum

        binding.actvTemplateKeluarDetail.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarBaru.map { it.labelTampilan })
        )
        binding.actvTemplateKeluarDetail.setText(terpilih.labelTampilan, false)
    }

    private fun setupDropdownTemplate() {
        refreshDropdownTemplate(pertahankanPilihanSaatIni = false)
        binding.actvTemplateKeluarDetail.setOnItemClickListener { _, _, position, _ ->
            val dipilih = daftarOpsiTemplate.getOrElse(position) {
                val aktif = templateStore.ambilTemplateAktif()
                OpsiTemplateDetail("bawaan_${aktif.kode}", aktif.labelTampilan, aktif, templateStore.ambilCustomTemplate(aktif))
            }
            opsiTemplateTerpilih = dipilih
            templateTerpilih = dipilih.jenisEnum
            templateStore.simpanTemplateAktif(dipilih.jenisEnum)
            if (halamanAktif == HalamanDetail.TIGA_PREVIEW) {
                binding.tvPreviewStrukDetail.text = bangunStrukTerformat().first
            }
        }
    }

    private fun ambilOpsiTemplateTerpilih(): OpsiTemplateDetail {
        val raw = binding.actvTemplateKeluarDetail.text?.toString()?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            daftarOpsiTemplate.firstOrNull {
                it.labelTampilan.equals(raw, ignoreCase = true) ||
                    it.jenisEnum.name.equals(raw, ignoreCase = true) ||
                    it.jenisEnum.kode.equals(raw, ignoreCase = true)
            }?.let { return it }
        }
        return opsiTemplateTerpilih ?: OpsiTemplateDetail(
            "bawaan_${templateTerpilih.kode}",
            templateTerpilih.labelTampilan,
            templateTerpilih,
            templateStore.ambilCustomTemplate(templateTerpilih)
        )
    }

    private fun ambilTemplateAktifPilihan(): TemplateStrukKeluar = ambilOpsiTemplateTerpilih().jenisEnum

    private fun pasangAutoFormatTanggalJam(editText: EditText) {
        editText.addTextChangedListener(object : TextWatcher {
            private var sedangMemformat = false
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (sedangMemformat || s == null) return
                val digitsOnly = s.toString().replace("\\D".toRegex(), "").take(14)
                val formatted = formatDigitKeTanggalJam(digitsOnly)
                if (formatted != s.toString()) {
                    sedangMemformat = true
                    editText.setText(formatted)
                    editText.setSelection(formatted.length.coerceAtMost(editText.text.length))
                    sedangMemformat = false
                }
            }
        })
    }

    private fun formatDigitKeTanggalJam(digits: String): String {
        if (digits.isEmpty()) return ""
        val sb = StringBuilder()
        for (i in digits.indices) {
            sb.append(digits[i])
            when (i) {
                1, 3 -> if (i < digits.lastIndex) sb.append('/')
                7 -> if (i < digits.lastIndex) sb.append(' ')
                9, 11 -> if (i < digits.lastIndex) sb.append(':')
            }
        }
        return sb.toString()
    }

    private fun tanganiNavigasiKembali() {
        when (halamanAktif) {
            HalamanDetail.SATU_DETAIL -> finish()
            HalamanDetail.DUA_EDIT, HalamanDetail.TIGA_PREVIEW -> tampilkanHalaman(HalamanDetail.SATU_DETAIL)
        }
    }

    private fun tampilkanHalaman(target: HalamanDetail) {
        halamanAktif = target
        binding.layoutHalamanSatuDetail.visibility = if (target == HalamanDetail.SATU_DETAIL) View.VISIBLE else View.GONE
        binding.layoutHalamanDuaEdit.visibility = if (target == HalamanDetail.DUA_EDIT) View.VISIBLE else View.GONE
        binding.layoutHalamanTigaPreview.visibility = if (target == HalamanDetail.TIGA_PREVIEW) View.VISIBLE else View.GONE
        binding.scrollKontenDetailKeluar.post { binding.scrollKontenDetailKeluar.smoothScrollTo(0, 0) }
    }

    private fun isiFormDariState() {
        sedangMengisiForm = true
        tarifDieditManual = false
        bayarKartuDieditManual = false
        sisaSaldoDieditManual = false
        binding.etPlatKeluarDetail.setText(platNomor)
        binding.etWaktuMasukKeluarDetail.setText(waktuMasuk)
        binding.etWaktuKeluarKeluarDetail.setText(waktuKeluar)
        binding.etTarifKeluarDetail.setText(tarifParkir.toString())
        binding.actvMetodeBayarDetail.setText(metodePembayaranAktif.name, false)
        tampilkanPanelPembayaran(metodePembayaranAktif)
        binding.actvTemplateKeluarDetail.setText(opsiTemplateTerpilih?.labelTampilan ?: templateTerpilih.labelTampilan, false)
        if (jenisKendaraan.equals("Mobil", ignoreCase = true)) binding.rbMobilKeluarDetail.isChecked = true
        else binding.rbMotorKeluarDetail.isChecked = true
        sedangMengisiForm = false

        hitungDanTerapkanTarifOtomatis(paksaTimpaManual = true)
        hitungKembalianDetail()
        hitungSisaSaldoDetailOtomatis()
    }

    private fun hitungDurasiTeksJikaAda(masukStr: String, keluarStr: String): String {
        val mMillis = parseMillis(masukStr)
        val kMillis = parseMillis(keluarStr)
        if (mMillis != null && kMillis != null && kMillis >= mMillis) {
            val jam = if (kMillis - mMillis <= 0L) 1 else ceil((kMillis - mMillis) / 3_600_000.0).toInt().coerceAtLeast(1)
            return "$jam Jam"
        }
        return durasiTeks.ifBlank { "-" }
    }

    private fun perbaruiInfoHalamanSatu() {
        val labelLokasi = if (namaLokasi.isNotBlank() || kodeGate.isNotBlank()) {
            "Lokasi: ${namaLokasi.ifBlank { "-" }} (${kodeGate.ifBlank { "-" }})"
        } else "Lokasi: -"
        val durasiLabel = hitungDurasiTeksJikaAda(waktuMasuk, waktuKeluar)

        binding.tvInfoLokasiKeluarDetail.text = labelLokasi
        binding.tvRingkasanDetailKendaraan.text = """
            Plat Nomor     : ${platNomor.ifBlank { "-" }}
            Jenis Kendaraan: ${jenisKendaraan.ifBlank { "-" }}
            Waktu Masuk    : ${waktuMasuk.ifBlank { "-" }}
            Waktu Keluar   : ${waktuKeluar.ifBlank { "-" }}
            Durasi Parkir  : $durasiLabel
            Tarif Parkir   : ${formatRupiah(tarifParkir)}
            Pembayaran     : ${metodePembayaranAktif.name}
        """.trimIndent()
        binding.tvInfoStatusKeluarDetail.text = "Alamat: ${alamatLokasi.ifBlank { "-" }}"
    }

    private fun bangunStrukTerformat(): Pair<String, List<PrinterManager.BarisCetakEscPos>> {
        val platTerbaru = binding.etPlatKeluarDetail.text?.toString()?.trim()?.uppercase(Locale.ROOT).orEmpty().ifBlank { platNomor }
        val jenisTerbaru = if (binding.rbMobilKeluarDetail.isChecked) "Mobil" else "Motor"
        val masukTerbaru = binding.etWaktuMasukKeluarDetail.text?.toString()?.trim().orEmpty().ifBlank { waktuMasuk }
        val keluarTerbaru = binding.etWaktuKeluarKeluarDetail.text?.toString()?.trim().orEmpty().ifBlank { waktuKeluar }
        val tarifTerbaru = parseAngkaEditText(binding.etTarifKeluarDetail, tarifParkir)
        val durasiTerbaru = hitungDurasiTeksJikaAda(masukTerbaru, keluarTerbaru)
        val detailBayar = susunDetailPembayaran(tarifTerbaru)

        val opsiDipakai = ambilOpsiTemplateTerpilih()
        templateTerpilih = opsiDipakai.jenisEnum
        val customTemplate = opsiDipakai.custom
        val printerCfg = printerConfigStore.muat()
        val lebarKarakter = when (customTemplate.extra.lebarKertasMm) {
            58 -> 32
            80 -> 48
            else -> if (printerCfg.lebarKertasMm.takeIf { it > 0 } ?: 58 >= 80) 48 else 32
        }

        val lokasiEfektif = customTemplate.labelLokasi.trim().ifBlank { namaLokasi.trim() }
        val alamatEfektif = customTemplate.alamatGedung.trim().ifBlank { alamatLokasi.trim() }
        val gateKeluarEfektif = customTemplate.extra.gateKeluarDefault.trim()
            .ifBlank { customTemplate.kodeGate.trim().ifBlank { kodeGate.trim().ifBlank { templateTerpilih.kodeGateDefault } } }
        val gateMasukEfektif = customTemplate.kodeGate.trim().ifBlank { gateKeluarEfektif }

        val labelTiketEfektif = customTemplate.labelTiket.trim().ifBlank { templateTerpilih.labelTiketDefault }
        val kodeMentah = store.ambilKodeBarcode(transaksiId).ifBlank { transaksiId }
        val kodeTiketTerformat = formatKodeTiketDenganTemplate(kodeMentah, customTemplate)

        val dataStruk = DataStrukKeluar(
            namaLokasi = lokasiEfektif,
            alamatLokasi = alamatEfektif,
            kodeGate = gateMasukEfektif,
            gateKeluar = gateKeluarEfektif,
            namaOperator = customTemplate.extra.namaOperatorDefault.trim(),
            labelTiket = labelTiketEfektif,
            kodeTiket = kodeTiketTerformat,
            labelPlatNomor = customTemplate.extra.labelPlatNomor.ifBlank { "No. Polisi" },
            platNomor = platTerbaru,
            jenisKendaraan = jenisTerbaru,
            waktuMasuk = masukTerbaru,
            waktuKeluar = keluarTerbaru,
            durasiTeks = durasiTerbaru,
            biayaParkir = tarifTerbaru,
            biayaDenda = 0L,
            catatanPajak = customTemplate.catatanTambahan,
            lebarKarakter = lebarKarakter,
            pembayaran = detailBayar
        )
        val barisFormatted = formatter.formatDenganGaya(
            customTemplate,
            dataStruk,
            rataFooter = opsiDipakai.rataFooter
        )
        val teks = barisFormatted.joinToString("\n") { it.teks }
        val barisEscPos = barisFormatted.map { PrinterManager.BarisCetakEscPos(it.teks, it.bold) }
        return teks to barisEscPos
    }

    private fun cetakStrukDetail(teksStruk: String) {
        val (teksBuilt, barisBuilt) = bangunStrukTerformat()
        val bersih = teksStruk.ifBlank { teksBuilt }
        val baris = if (teksStruk.isBlank() || teksStruk == teksBuilt) {
            barisBuilt
        } else {
            bersih.lines().map { PrinterManager.BarisCetakEscPos(it, bold = false) }
        }

        val cfg = printerConfigStore.muat()
        val jalur = cfg.metodeKoneksi.trim().uppercase(Locale.ROOT)
        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
        val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58

        binding.tvStatusDetailKeluar.text = "Status: Mengirim struk ke printer..."

        if (jalur.contains("BT") || jalur.contains("BLUETOOTH")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val needed = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                    .filter { ContextCompat.checkSelfPermission(this, it) != android.content.pm.PackageManager.PERMISSION_GRANTED }
                if (needed.isNotEmpty()) {
                    pendingBarisCetak = baris
                    pendingTeksCetak = bersih
                    bluetoothPermissionLauncher.launch(needed.toTypedArray())
                    return
                }
            }
            kirimBarisKePrinterBluetooth(baris, target, lebarMm)
        } else {
            printerManager.cetakBarisViaUsb(
                barisList = baris,
                namaPrinterDefault = cfg.namaPrinter.ifBlank { "USB Printer" },
                lebarKertasMm = lebarMm,
                onSukses = { nama -> runOnUiThread { binding.tvStatusDetailKeluar.text = "Status: Struk $platNomor tercetak ke USB ($nama)." } },
                onGagal = { err -> runOnUiThread { binding.tvStatusDetailKeluar.text = "Status: Gagal cetak USB ($err)." } }
            )
        }
    }

    private fun kirimBarisKePrinterBluetooth(
        barisList: List<PrinterManager.BarisCetakEscPos>,
        target: String? = null,
        lebarMm: Int = 58
    ) {
        printerManager.cetakBarisViaBluetooth(
            barisList = barisList,
            namaPerangkatTujuan = target,
            lebarKertasMm = lebarMm,
            onSukses = { nama -> runOnUiThread { binding.tvStatusDetailKeluar.text = "Status: Struk $platNomor tercetak ke BT ($nama)." } },
            onGagal = { err ->
                runOnUiThread {
                    binding.tvStatusDetailKeluar.text = "Status: Gagal cetak BT ($err)."
                    if (err.contains("belum dipilih", true) || err.contains("tidak ditemukan", true)) {
                        bukaBottomSheetPrinterDetailKeluar()
                    }
                }
            }
        )
    }

    private fun kirimKePrinterBluetooth(teksStruk: String, target: String? = null, lebarMm: Int = 58) {
        val baris = teksStruk.lines().map { PrinterManager.BarisCetakEscPos(it, bold = false) }
        kirimBarisKePrinterBluetooth(baris, target, lebarMm)
    }

    private fun bukaBottomSheetPrinterDetailKeluar() {
        val (teksBuilt, barisBuilt) = bangunStrukTerformat()
        val teks = binding.tvPreviewStrukDetail.text?.toString().orEmpty().ifBlank { teksBuilt }
        PrinterBottomSheetDialog(
            teksStruk = teks,
            labelKonteks = "Detail Keluar",
            barisTerformat = barisBuilt,
            onHasilCetak = { pesan -> binding.tvStatusDetailKeluar.text = "Status: $pesan" }
        ).show(supportFragmentManager, "printer_sheet_detail_keluar")
    }

    private fun setupTombolAksi() {
        binding.btnEditKendaraanKeluar.setOnClickListener {
            isiFormDariState()
            tampilkanHalaman(HalamanDetail.DUA_EDIT)
            binding.tvStatusDetailKeluar.text = "Status: Mode edit aktif • Tarif otomatis terisi saat jam/jenis diubah."
        }
        binding.btnCetakStrukKeluar.setOnClickListener {
            val labelDipakai = ambilOpsiTemplateTerpilih().labelTampilan
            binding.tvPreviewStrukDetail.text = bangunStrukTerformat().first
            tampilkanHalaman(HalamanDetail.TIGA_PREVIEW)
            binding.tvStatusDetailKeluar.text = "Status: Preview struk siap ($labelDipakai). Tekan Cetak Sekarang untuk mencetak."
        }
        binding.btnCetakSekarangPreview.setOnClickListener { cetakStrukDetail(binding.tvPreviewStrukDetail.text.toString()) }
        binding.btnCetakSekarangPreview.setOnLongClickListener {
            bukaBottomSheetPrinterDetailKeluar()
            true
        }
        binding.btnSimpanEditKeluar.setOnClickListener { simpanPerubahanKeluar() }
        binding.btnPreviewStrukEdit.setOnClickListener {
            val labelDipakai = ambilOpsiTemplateTerpilih().labelTampilan
            binding.tvPreviewStrukDetail.text = bangunStrukTerformat().first
            tampilkanHalaman(HalamanDetail.TIGA_PREVIEW)
            binding.tvStatusDetailKeluar.text = "Status: Menampilkan preview struk ($labelDipakai)."
        }
        binding.btnKembaliKeHalamanSatu.setOnClickListener {
            perbaruiInfoHalamanSatu()
            tampilkanHalaman(HalamanDetail.SATU_DETAIL)
        }
        binding.btnHapusKendaraanKeluar.setOnClickListener { hapusDataKeluar() }
    }

    private fun simpanPerubahanKeluar() {
        val platBaru = binding.etPlatKeluarDetail.text?.toString()?.trim()?.uppercase(Locale.ROOT).orEmpty()
        if (platBaru.isEmpty()) {
            binding.tvStatusDetailKeluar.text = "Status: Plat nomor wajib diisi."
            return
        }

        val jenisBaru = if (binding.rbMobilKeluarDetail.isChecked) "Mobil" else "Motor"
        val masukBaruStr = binding.etWaktuMasukKeluarDetail.text?.toString()?.trim().orEmpty()
        val keluarBaruStr = binding.etWaktuKeluarKeluarDetail.text?.toString()?.trim().orEmpty()

        val masukMillis = masukBaruStr.takeIf { it.isNotBlank() }?.let(::parseMillis)
        val keluarMillis = keluarBaruStr.takeIf { it.isNotBlank() }?.let(::parseMillis)
        if (masukMillis != null && keluarMillis != null && keluarMillis < masukMillis) {
            binding.tvStatusDetailKeluar.text = "Status: Waktu keluar tidak boleh lebih awal dari waktu masuk."
            Toast.makeText(this, "Waktu keluar lebih awal dari waktu masuk.", Toast.LENGTH_SHORT).show()
            return
        }

        val tarifInputManual = parseAngkaEditText(binding.etTarifKeluarDetail, tarifParkir)
        val tarifBaru = if (tarifDieditManual) {
            tarifInputManual
        } else {
            hitungTarifDariInput(
                masukStr = masukBaruStr.ifBlank { waktuMasuk },
                keluarStr = keluarBaruStr.ifBlank { waktuKeluar },
                jenisStr = jenisBaru,
                fallbackTarif = tarifInputManual
            ).first
        }
        val opsiDipakai = ambilOpsiTemplateTerpilih()
        templateTerpilih = opsiDipakai.jenisEnum
        val detailBayar = susunDetailPembayaran(tarifBaru)

        platNomor = platBaru
        jenisKendaraan = jenisBaru
        val fmt = buatDateFormat()
        if (masukBaruStr.isNotBlank()) waktuMasuk = masukMillis?.let { fmt.format(Date(it)) } ?: masukBaruStr
        if (keluarBaruStr.isNotBlank()) waktuKeluar = keluarMillis?.let { fmt.format(Date(it)) } ?: keluarBaruStr
        durasiTeks = hitungDurasiTeksJikaAda(waktuMasuk, waktuKeluar)
        tarifParkir = tarifBaru

        perbaruiInfoHalamanSatu()

        if (transaksiId.isNotBlank()) {
            val session = store.getOperatorSession()
            val lokasiKey = (kodeGate.ifBlank { namaLokasi })
                .trim()
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .ifBlank { "default" }
            val kodeTiketEfektif = store.ambilKodeBarcode(transaksiId).ifBlank { transaksiId }

            val updateMap = mutableMapOf<String, Any>(
                "lokasiKey" to lokasiKey,
                "kodeGate" to kodeGate,
                "namaLokasi" to namaLokasi,
                "kodeTiket" to kodeTiketEfektif,
                "platNomor" to platBaru,
                "jenisKendaraan" to jenisBaru,
                "durasiTeks" to durasiTeks,
                "biayaParkir" to tarifBaru,
                "tarif" to tarifBaru,
                "totalBiaya" to tarifBaru,
                "status" to "KELUAR",
                "templateStruk" to templateTerpilih.name,
                "templateKode" to templateTerpilih.kode,
                "templateId" to opsiDipakai.id,
                "metodePembayaran" to detailBayar.metode.name,
                "uangDiterima" to (detailBayar.uangDiterima ?: tarifBaru),
                "kembalian" to detailBayar.kembalian,
                "nomorReferensiQris" to detailBayar.nomorReferensiQris,
                "nomorKartu" to detailBayar.nomorKartu,
                "saldoAwal" to detailBayar.saldoAwal,
                "saldoTersisa" to detailBayar.saldoTersisa,
                "operatorUid" to session.uid,
                "operatorEmail" to session.email.orEmpty(),
                "namaOperator" to session.email?.substringBefore("@")?.uppercase(Locale.ROOT).orEmpty()
            )
            if (fotoKeluarUrl.isNotBlank()) {
                updateMap["fotoKeluarUrl"] = fotoKeluarUrl
                store.simpanFotoKeluarUrl(transaksiId, fotoKeluarUrl)
            }
            if (masukBaruStr.isNotBlank()) {
                updateMap["waktuMasukStr"] = waktuMasuk
                masukMillis?.let {
                    updateMap["waktuMasuk"] = it
                    updateMap["waktuMasukMillis"] = it
                }
            }
            if (keluarBaruStr.isNotBlank()) {
                updateMap["waktuKeluarStr"] = waktuKeluar
                keluarMillis?.let {
                    updateMap["waktuKeluar"] = it
                    updateMap["waktuKeluarMillis"] = it
                }
            }
            store.perbaruiTransaksiDenganHasil(transaksiId, updateMap) { ok, err ->
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        binding.tvStatusDetailKeluar.text = if (ok) {
                            "Status: Tersinkron ke D1 ($platBaru • ${formatRupiah(tarifBaru)})."
                        } else {
                            "Status: Gagal sinkron D1 (${err.ifBlank { "error" }})."
                        }
                    }
                }
            }
        }

        setResult(
            Activity.RESULT_OK,
            Intent()
                .putExtra("TRANSAKSI_ID", transaksiId)
                .putExtra("PLAT_NOMOR", platBaru)
                .putExtra("JENIS_KENDARAAN", jenisBaru)
                .putExtra("WAKTU_MASUK", waktuMasuk)
                .putExtra("WAKTU_KELUAR", waktuKeluar)
                .putExtra("TARIF_PARKIR", tarifBaru)
        )
        tampilkanHalaman(HalamanDetail.SATU_DETAIL)
        binding.tvStatusDetailKeluar.text =
            "Status: Data keluar $platBaru tersimpan (${detailBayar.metode.name} • ${formatRupiah(tarifBaru)})."
    }

    private fun parseMillis(raw: String): Long? {
        val bersih = raw.trim()
        if (bersih.isEmpty()) return null
        for (pattern in listOf("dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm", "yyyy-MM-dd HH:mm:ss", "yyyy-MM-dd HH:mm")) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale("id", "ID")).apply { isLenient = false }
                val dt = fmt.parse(bersih)
                if (dt != null && dt.time > 0L) return dt.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun hapusDataKeluar() {
        if (transaksiId.isBlank() && platNomor.isBlank()) {
            binding.tvStatusDetailKeluar.text = "Status: ID transaksi kosong, tidak bisa menghapus data."
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Hapus Data Keluar")
            .setMessage("Hapus data kendaraan keluar ${platNomor.ifBlank { transaksiId }}?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                binding.btnHapusKendaraanKeluar.isEnabled = false
                binding.tvStatusDetailKeluar.text = "Status: Menghapus data keluar dari D1..."

                store.hapusTransaksi(transaksiId, platNomor) { sukses, pesan ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        if (sukses) {
                            Toast.makeText(this, pesan, Toast.LENGTH_SHORT).show()
                            setResult(
                                Activity.RESULT_OK,
                                Intent()
                                    .putExtra("DIHAPUS", true)
                                    .putExtra("TRANSAKSI_ID", transaksiId)
                                    .putExtra("PLAT_NOMOR", platNomor)
                            )
                            finish()
                        } else {
                            binding.btnHapusKendaraanKeluar.isEnabled = true
                            binding.tvStatusDetailKeluar.text = "Status: $pesan"
                        }
                    }
                }
            }
            .show()
    }

    private fun formatRupiah(nominal: Long): String {
        val fmt = NumberFormat.getNumberInstance(Locale("id", "ID"))
        return "Rp ${fmt.format(nominal)}"
    }

    override fun onDestroy() {
        printerManager.tutupExecutor()
        tarifStore.tutupExecutor()
        store.shutdown()
        super.onDestroy()
    }
}
