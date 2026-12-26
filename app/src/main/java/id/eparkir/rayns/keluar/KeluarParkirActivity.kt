package id.eparkir.rayns.keluar

import android.Manifest
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.core.widget.doAfterTextChanged
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanIntentResult
import com.journeyapps.barcodescanner.ScanOptions
import id.eparkir.rayns.MainActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.databinding.ActivityKeluarParkirBinding
import id.eparkir.rayns.keluar.config.D1ApiClient
import id.eparkir.rayns.keluar.config.KeluarFirebaseStore
import id.eparkir.rayns.keluar.controller.KeluarParkirController
import id.eparkir.rayns.keluar.model.DetailKeluarState
import id.eparkir.rayns.model.RingkasanKeluar
import id.eparkir.rayns.model.TiketParkir
import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import id.eparkir.rayns.pembayaran.QrisConfigStore
import id.eparkir.rayns.pembayaran.QrisDinamisHelper
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.printer.PrinterBottomSheetDialog
import id.eparkir.rayns.printer.PrinterManager
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.storage.FotoType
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
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.abs
import kotlin.math.ceil

class KeluarParkirActivity : AppCompatActivity() {

    private data class OpsiTemplateDropdown(
        val id: String,
        val labelTampilan: String,
        val jenisEnum: TemplateStrukKeluar,
        val custom: CustomTemplateStruk,
        val rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER
    )

    private data class QrisResolved(
        val merchant: String = "",
        val base64: String = "",
        val url: String = "",
        val payloadStatis: String = ""
    )

    private lateinit var binding: ActivityKeluarParkirBinding
    private lateinit var headerController: PosHeaderController
    private lateinit var keluarStore: KeluarFirebaseStore
    private lateinit var d1ApiClient: D1ApiClient
    private lateinit var keluarParkirManager: KeluarParkirManager
    private lateinit var keluarParkirController: KeluarParkirController
    private lateinit var templateStrukStore: TemplateStrukStore
    private lateinit var qrisConfigStore: QrisConfigStore
    private lateinit var printerConfigStore: PrinterConfigStore
    private lateinit var printerManager: PrinterManager
    private lateinit var tarifStore: TarifFirebaseStore

    private val kalkulatorTarif = KalkulatorTarifController()
    private val strukFormatter = StrukKeluarFormatter()

    private var aturanTarifAktif: AturanTarifParkir? = null
    private var ringkasanAktif: RingkasanKeluar? = null
    private var stateKeluar: DetailKeluarState = DetailKeluarState()
    private var daftarMasukAktif: List<TiketParkir> = emptyList()
    private var transaksiListener: Any? = null
    private var transaksiRef: Any? = null

    private var daftarOpsiTemplate: List<OpsiTemplateDropdown> = emptyList()
    private var opsiTemplateTerpilih: OpsiTemplateDropdown? = null

    private var kodeGateAktif: String = ""
    private var namaLokasiAktif: String = ""
    private var alamatLokasiAktif: String = ""

    private var sedangDiHalamanDua: Boolean = false
    private var sedangDiPreviewCetak: Boolean = false
    private var sedangMemperbaruiJamManual: Boolean = false
    private var sedangMemperbaruiPreview: Boolean = false
    private var sedangMenghitungSaldoKartu: Boolean = false
    private var bayarKartuDieditManual: Boolean = false
    private var sisaSaldoKartuDieditManual: Boolean = false
    private var previewDieditManual: Boolean = false
    private var waktuMasukManualMillis: Long? = null
    private var waktuKeluarManualMillis: Long? = null

    private var strukTerakhirBaris: List<PrinterManager.BarisCetakEscPos> = emptyList()
    private var strukTerakhirTeks: String = ""
    private var platTerakhirTerkirim: String = ""
    private var sudahTerkirimKeDashboard: Boolean = false

    private var terakhirAutoConnectBtMs: Long = 0L
    private var terakhirSyncTemplateD1Ms: Long = 0L
    private var pendingBarisCetak: List<PrinterManager.BarisCetakEscPos>? = null
    private var pendingTeksCetak: String? = null
    private var pendingPlatCetak: String = ""
    private var uriFotoPlatSementara: Uri? = null
    private var bitmapFotoPlatKeluarTerakhir: Bitmap? = null
    private var bitmapLogoPreviewTerakhir: Bitmap? = null
    private var sedangMengunggahFoto: Boolean = false
    private var menungguAksiFotoSetelahIzin: Boolean = false

    private val qrisDownloadInFlight = ConcurrentHashMap<String, AtomicBoolean>()
    private val logoDownloadInFlight = ConcurrentHashMap<String, AtomicBoolean>()

    private val rupiahFmt = NumberFormat.getNumberInstance(Locale("id", "ID"))
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).apply { isLenient = false }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val connectGranted = grants[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        val baris = pendingBarisCetak
        val teks = pendingTeksCetak
        val plat = pendingPlatCetak
        pendingBarisCetak = null
        pendingTeksCetak = null
        pendingPlatCetak = ""

        if (connectGranted && baris != null) {
            val cfg = printerConfigStore.muat()
            val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
            val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58
            kirimBarisKePrinterBluetooth(baris, plat, target, lebarMm)
        } else if (connectGranted && teks != null) {
            val cfg = printerConfigStore.muat()
            val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
            val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58
            kirimKePrinterBluetooth(teks, plat, target, lebarMm)
        } else if (baris != null || teks != null) {
            binding.tvStatusKeluar.text = "Status: Struk tampil, namun izin Bluetooth belum diberikan."
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val lanjutFoto = menungguAksiFotoSetelahIzin
        menungguAksiFotoSetelahIzin = false
        if (granted && lanjutFoto) bukaKameraFotoPlat()
        else if (lanjutFoto) perbaruiStatusHalamanAktif("Status: Izin kamera ditolak untuk foto plat kendaraan.")
    }

    private val barcodeScannerLauncher = registerForActivityResult(ScanContract()) { result: ScanIntentResult ->
        val konten = result.contents?.trim().orEmpty()
        if (konten.isEmpty()) {
            perbaruiStatusHalamanAktif("Status: Scan barcode dibatalkan.")
            return@registerForActivityResult
        }
        binding.etPlatKeluar.setText(konten)
        perbaruiStatusHalamanAktif("Status: Barcode terbaca ($konten), mencari tiket...")
        keluarParkirManager.cariTiketAktifByBarcode(
            hasilScan = konten,
            onDitemukan = { ringkasan ->
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) terapkanTiketDitemukan(sinkronkanTarif(ringkasan))
                }
            },
            onGagal = { pesan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    ringkasanAktif = null
                    binding.btnKirimDashboardKeluar.isEnabled = false
                    perbaruiStatusHalamanAktif("Status: $pesan")
                }
            }
        )
    }

    private val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { sukses ->
        val uri = uriFotoPlatSementara
        if (!sukses || uri == null) {
            perbaruiStatusHalamanAktif("Status: Pengambilan foto plat dibatalkan.")
            return@registerForActivityResult
        }
        prosesFotoPlatKendaraan(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        binding = ActivityKeluarParkirBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val headerTopBase = binding.layoutHeaderPos.root.paddingTop
        val headerLeftBase = binding.layoutHeaderPos.root.paddingLeft
        val headerRightBase = binding.layoutHeaderPos.root.paddingRight
        ViewCompat.setOnApplyWindowInsetsListener(binding.layoutHeaderPos.root) { view, insets ->
            val statusBars = insets.getInsets(WindowInsetsCompat.Type.statusBars())
            val horizontalBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(
                left = headerLeftBase + horizontalBars.left,
                top = headerTopBase + statusBars.top,
                right = headerRightBase + horizontalBars.right
            )
            insets
        }

        val scrollBottomBase = binding.scrollKontenKeluar.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(binding.scrollKontenKeluar) { view, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            view.updatePadding(bottom = scrollBottomBase + maxOf(systemBars.bottom, ime.bottom))
            insets
        }

        tarifStore = TarifFirebaseStore(this)
        keluarStore = KeluarFirebaseStore(context = this)
        d1ApiClient = D1ApiClient()
        keluarParkirManager = KeluarParkirManager(
            context = this,
            store = keluarStore,
            tarifStore = tarifStore,
            kalkulatorTarif = kalkulatorTarif
        )
        keluarParkirController = KeluarParkirController()
        templateStrukStore = TemplateStrukStore(this)
        qrisConfigStore = QrisConfigStore(this)
        printerConfigStore = PrinterConfigStore(this)
        printerManager = PrinterManager(this)

        headerController = PosHeaderController(binding.layoutHeaderPos.root).apply {
            bind(
                title = "Gate Keluar (Check-Out)",
                subtitle = "Hitung durasi, tarif & cetak struk",
                badgeText = "CHECK-OUT",
                isBackNavigation = true,
                onNavClick = { tanganiNavigasiKembali() }
            )
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (sedangDiHalamanDua && sedangDiPreviewCetak) {
                    tampilkanLangkahHitungBayar()
                } else if (sedangDiHalamanDua) {
                    tampilkanHalamanSatu()
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        binding.btnKirimDashboardKeluar.isEnabled = false
        tampilkanHalamanSatu()

        setupNavigasiLangkahHalamanDua()
        setupDropdownTemplateDanBayar()
        setupInputJamKeluarDanPembayaran()
        setupPreviewStrukEdit()
        setupAksiCariDanKonfirmasi()
        muatAturanTarifAktif()
        muatLokasiAktif()
        mulaiAmatiKendaraanMasuk()
    }

    override fun onResume() {
        super.onResume()
        muatAturanTarifAktif()
        refreshDaftarTemplateDropdown(pertahankanPilihanSaatIni = false)
        ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = true) }
        sinkronkanTemplateDariD1(paksa = true)
        siapkanKoneksiBluetoothOtomatis()
    }

    private fun tanganiNavigasiKembali() {
        when {
            sedangDiHalamanDua && sedangDiPreviewCetak -> tampilkanLangkahHitungBayar()
            sedangDiHalamanDua -> tampilkanHalamanSatu()
            else -> finish()
        }
    }

    private fun setupNavigasiLangkahHalamanDua() {
        binding.tabHitungBayar.setOnClickListener { tampilkanLangkahHitungBayar() }
        binding.tabPreviewCetak.setOnClickListener {
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
            tampilkanLangkahPreviewCetak()
        }
        binding.btnLanjutPreviewStruk.setOnClickListener {
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
            tampilkanLangkahPreviewCetak()
        }
        binding.btnKembaliKeBayar.setOnClickListener { tampilkanLangkahHitungBayar() }
    }

    private fun tampilkanLangkahHitungBayar() {
        sedangDiPreviewCetak = false
        binding.layoutStepHitungBayar.visibility = View.VISIBLE
        binding.layoutStepPreviewCetak.visibility = View.GONE
        binding.tvIndikatorLangkahKeluar.text = "HALAMAN 1 DARI 2 • PEMBAYARAN"
        binding.tvTabHitungBayar.setTextColor(0xFF38BDF8.toInt())
        binding.indikatorTabHitungBayar.setBackgroundColor(0xFF0284C7.toInt())
        binding.tvTabPreviewCetak.setTextColor(0xFF94A3B8.toInt())
        binding.indikatorTabPreviewCetak.setBackgroundColor(Color.TRANSPARENT)
        binding.scrollKontenKeluar.post { binding.scrollKontenKeluar.smoothScrollTo(0, 0) }
    }

    private fun tampilkanLangkahPreviewCetak() {
        sedangDiPreviewCetak = true
        binding.layoutStepHitungBayar.visibility = View.GONE
        binding.layoutStepPreviewCetak.visibility = View.VISIBLE
        binding.tvIndikatorLangkahKeluar.text = "HALAMAN 2 DARI 2 • PREVIEW & CETAK STRUK"
        binding.tvTabHitungBayar.setTextColor(0xFF94A3B8.toInt())
        binding.indikatorTabHitungBayar.setBackgroundColor(Color.TRANSPARENT)
        binding.tvTabPreviewCetak.setTextColor(0xFF38BDF8.toInt())
        binding.indikatorTabPreviewCetak.setBackgroundColor(0xFF0284C7.toInt())
        perbaruiInfoLebarKertasTemplate(ambilOpsiTemplateTerpilih())
        binding.scrollKontenKeluar.post { binding.scrollKontenKeluar.smoothScrollTo(0, 0) }
    }

    private fun perbaruiInfoLebarKertasTemplate(opsi: OpsiTemplateDropdown) {
        val lebarMm = when (opsi.custom.extra.lebarKertasMm) {
            58 -> 58
            80 -> 80
            else -> printerConfigStore.muat().lebarKertasMm.takeIf { it > 0 } ?: 58
        }
        binding.tvLebarKertasTemplate.text = "Lebar Kertas: ${lebarMm}mm Thermal"
    }

    private fun sinkronkanTemplateDariD1(paksa: Boolean) {
        val sekarang = System.currentTimeMillis()
        if (!paksa && sekarang - terakhirSyncTemplateD1Ms < 3_000L) return
        terakhirSyncTemplateD1Ms = sekarang

        val userKey = templateStrukStore.getCurrentUserKey()
        val lokasiKey = kodeGateAktif.trim()
            .ifBlank { namaLokasiAktif.trim() }
            .ifBlank { userKey }

        d1ApiClient.getTemplates(
            lokasiKey = lokasiKey,
            userKey = userKey
        ) { ok, payload ->
            if (!ok || isFinishing || isDestroyed) return@getTemplates

            val parsed: Boolean = runCatching {
                val root = JSONObject(payload)
                if (!root.optBoolean("ok", false)) return@runCatching false

                val templatePrefs = getSharedPreferences("eparkir_template_list_$userKey", MODE_PRIVATE)
                val editor = templatePrefs.edit()

                val itemsArr = root.optJSONArray("items") ?: JSONArray()
                val normalizedItems = JSONArray()
                for (i in 0 until itemsArr.length()) {
                    val src = itemsArr.optJSONObject(i) ?: continue
                    val id = src.optString("id").trim()
                    if (id.isBlank()) continue

                    val jenisKode = src.optString("jenis_kode").ifBlank {
                        src.optString("jenisKode", TemplateStrukKeluar.MALL_MODE_1.kode)
                    }
                    val jenis = TemplateStrukKeluar.fromKode(jenisKode)
                    val extraJson = src.optString("extra_json").ifBlank { src.optString("extraJson", "{}") }
                    val extra = ExtraTemplateConfig.fromJson(extraJson)

                    val obj = JSONObject().apply {
                        put("id", id)
                        put("namaTemplate", src.optString("nama_template").ifBlank { src.optString("namaTemplate", jenis.labelTampilan) })
                        put("jenisKode", jenis.kode)
                        put("judul", src.optString("judul"))
                        put("labelLokasi", src.optString("label_lokasi").ifBlank { src.optString("labelLokasi") })
                        put("subJudulDokumen", src.optString("sub_judul_dokumen").ifBlank { src.optString("subJudulDokumen") })
                        put("alamatGedung", src.optString("alamat_gedung").ifBlank { src.optString("alamatGedung") })
                        put("kodeGate", src.optString("kode_gate").ifBlank { src.optString("kodeGate", jenis.kodeGateDefault) })
                        put("labelTiket", src.optString("label_tiket").ifBlank { src.optString("labelTiket", jenis.labelTiketDefault) })
                        put("prefixTiket", src.optString("prefix_tiket").ifBlank { src.optString("prefixTiket", jenis.prefixTiketDefault) })
                        put("modeGenerateTiket", src.optString("mode_generate_tiket").ifBlank { src.optString("modeGenerateTiket", jenis.modeTiketDefault) })
                        put("catatanTambahan", src.optString("catatan_tambahan").ifBlank { src.optString("catatanTambahan") })
                        put("fotoGedungBase64", src.optString("foto_gedung_base64").ifBlank { src.optString("fotoGedungBase64") })
                        put("fotoGedungUrl", src.optString("foto_gedung_url").ifBlank { src.optString("fotoGedungUrl") })
                        put("fotoGedungFileId", src.optString("foto_gedung_file_id").ifBlank { src.optString("fotoGedungFileId") })
                        put("tampilkanLogo", src.optInt("tampilkan_logo", if (src.optBoolean("tampilkanLogo", true)) 1 else 0) != 0)
                        put("ukuranFontHeader", src.optInt("ukuran_font_header", src.optInt("ukuranFontHeader", 16)))
                        put("ukuranFontBody", src.optInt("ukuran_font_body", src.optInt("ukuranFontBody", 12)))
                        put("tebalHeader", src.optInt("tebal_header", if (src.optBoolean("tebalHeader", true)) 1 else 0) != 0)
                        put("tebalBody", src.optInt("tebal_body", if (src.optBoolean("tebalBody", false)) 1 else 0) != 0)
                        put("tampilkanGaris", src.optInt("tampilkan_garis", if (src.optBoolean("tampilkanGaris", true)) 1 else 0) != 0)
                        put("footer", src.optString("footer"))
                        put("isDefaultItem", src.optInt("is_default_item", if (src.optBoolean("isDefaultItem", false)) 1 else 0) != 0)
                        put("rataJudul", src.optString("rata_judul").ifBlank { src.optString("rataJudul", "LEFT") })
                        put("rataLabelLokasi", src.optString("rata_label_lokasi").ifBlank { src.optString("rataLabelLokasi", "LEFT") })
                        put("rataSubJudul", src.optString("rata_sub_judul").ifBlank { src.optString("rataSubJudul", "CENTER") })
                        put("rataAlamat", src.optString("rata_alamat").ifBlank { src.optString("rataAlamat", "LEFT") })
                        put("extraJson", extraJson)
                    }
                    normalizedItems.put(obj)
                    editor.putString("rata_footer_$id", extra.rataFooter.kode)
                    editor.putString("rata_footer_${jenis.kode}", extra.rataFooter.kode)
                    templateStrukStore.simpanExtraTemplate(id, extra, userKey)
                }
                if (normalizedItems.length() > 0) {
                    editor.putString("items_$userKey", normalizedItems.toString())
                }

                val activeObj = root.optJSONObject("active")
                var activeId = ""
                var activeEnum: TemplateStrukKeluar? = null
                if (activeObj != null) {
                    activeId = activeObj.optString("active_template_id").trim()
                    val activeKode = activeObj.optString("active_template_kode")
                        .ifBlank { activeObj.optString("template_kode") }
                    if (activeKode.isNotBlank()) {
                        activeEnum = TemplateStrukKeluar.fromKode(activeKode)
                        val activeExtraJson = activeObj.optString("extra_json", "{}")
                        val activeExtra = ExtraTemplateConfig.fromJson(activeExtraJson)
                        val customAktif = CustomTemplateStruk(
                            template = activeEnum,
                            judul = activeObj.optString("judul"),
                            labelLokasi = activeObj.optString("label_lokasi"),
                            subJudulDokumen = activeObj.optString("sub_judul_dokumen"),
                            alamatGedung = activeObj.optString("alamat_gedung"),
                            kodeGate = activeObj.optString("kode_gate").ifBlank { activeEnum.kodeGateDefault },
                            labelTiket = activeObj.optString("label_tiket").ifBlank { activeEnum.labelTiketDefault },
                            prefixTiket = activeObj.optString("prefix_tiket").ifBlank { activeEnum.prefixTiketDefault },
                            modeGenerateTiket = activeObj.optString("mode_generate_tiket").ifBlank { activeEnum.modeTiketDefault },
                            catatanTambahan = activeObj.optString("catatan_tambahan"),
                            fotoGedungBase64 = activeObj.optString("foto_gedung_base64"),
                            fotoGedungUrl = activeObj.optString("foto_gedung_url"),
                            fotoGedungFileId = activeObj.optString("foto_gedung_file_id"),
                            tampilkanLogo = activeObj.optInt("tampilkan_logo", 1) != 0,
                            ukuranFontHeader = activeObj.optInt("ukuran_font_header", 16),
                            ukuranFontBody = activeObj.optInt("ukuran_font_body", 12),
                            tebalHeader = activeObj.optInt("tebal_header", 1) != 0,
                            tebalBody = activeObj.optInt("tebal_body", 0) != 0,
                            tampilkanGaris = activeObj.optInt("tampilkan_garis", 1) != 0,
                            footer = activeObj.optString("footer"),
                            rataJudul = PerataanTeksStruk.fromKode(activeObj.optString("rata_judul")),
                            rataLabelLokasi = PerataanTeksStruk.fromKode(activeObj.optString("rata_label_lokasi")),
                            rataSubJudul = PerataanTeksStruk.fromKode(activeObj.optString("rata_sub_judul", "CENTER")),
                            rataAlamat = PerataanTeksStruk.fromKode(activeObj.optString("rata_alamat")),
                            extra = activeExtra
                        )
                        templateStrukStore.simpanCustomTemplate(customAktif, userKey)
                        templateStrukStore.simpanExtraTemplate(activeEnum.kode, activeExtra, userKey)
                        editor.putString("rata_footer_${activeEnum.kode}", activeExtra.rataFooter.kode)
                    }
                }
                editor.apply()

                if (activeId.isNotBlank()) {
                    templateStrukStore.simpanIdTemplateAktif(activeId, userKey)
                }
                activeEnum?.let { templateStrukStore.simpanTemplateAktif(it, userKey) }
                true
            }.getOrDefault(false)

            if (parsed) {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    refreshDaftarTemplateDropdown(pertahankanPilihanSaatIni = true)
                    ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = true) }
                }
            }
        }
    }

    private fun siapkanKoneksiBluetoothOtomatis() {
        val cfg = printerConfigStore.muat()
        val jalur = cfg.metodeKoneksi.trim().uppercase(Locale.ROOT)
        if (!jalur.contains("BT") && !jalur.contains("BLUETOOTH")) return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val connectOk = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!connectOk) return
        }

        val sekarang = System.currentTimeMillis()
        if (sekarang - terakhirAutoConnectBtMs < 4_000L) return
        terakhirAutoConnectBtMs = sekarang

        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
        printerManager.hubungkanBluetoothOtomatis(namaPerangkatTujuan = target)
    }

    private fun tampilkanHalamanSatu() {
        sedangDiHalamanDua = false
        sedangDiPreviewCetak = false
        binding.layoutHalamanSatuKeluar.visibility = View.VISIBLE
        binding.layoutHalamanDuaKeluar.visibility = View.GONE
        binding.scrollKontenKeluar.post { binding.scrollKontenKeluar.smoothScrollTo(0, 0) }
    }

    private fun tampilkanHalamanDua() {
        sedangDiHalamanDua = true
        binding.layoutHalamanSatuKeluar.visibility = View.GONE
        binding.layoutHalamanDuaKeluar.visibility = View.VISIBLE
        tampilkanLangkahHitungBayar()
    }

    private fun perbaruiStatusHalamanAktif(teks: String) {
        if (sedangDiHalamanDua) binding.tvStatusKeluar.text = teks else binding.tvStatusHalamanSatu.text = teks
    }

    private fun muatAturanTarifAktif() {
        tarifStore.muat(
            onSukses = { aturan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    aturanTarifAktif = aturan
                    keluarParkirManager.terapkanAturanTarif(aturan)
                    ringkasanAktif?.let { current ->
                        val updated = sinkronkanTarif(current, aturan)
                        ringkasanAktif = updated
                        stateKeluar = stateKeluar.copy(
                            tarifAwal = updated.tarifAwal,
                            tarifPerJam = updated.tarifPerJam,
                            biayaParkir = updated.totalBiaya,
                            totalBiaya = (updated.totalBiaya + stateKeluar.biayaDenda).coerceAtLeast(0L)
                        )
                        tampilkanRingkasan(updated)
                        hitungKembalianTunai()
                        hitungSaldoKartuOtomatis()
                        muatUlangPreviewStruk(updated, paksaTimpaManual = false)
                    }
                }
            },
            onGagal = {}
        )
    }

    private fun sinkronkanTarif(ringkasan: RingkasanKeluar, aturan: AturanTarifParkir? = aturanTarifAktif): RingkasanKeluar {
        val rules = aturan ?: return ringkasan
        val adalahMobil = ringkasan.tiket.jenisKendaraan.trim().equals("MOBIL", ignoreCase = true) ||
            ringkasan.tiket.jenisKendaraan.trim().equals("CAR", ignoreCase = true)

        val tarifAwalBaru = if (adalahMobil) rules.tarifPertamaMobil else rules.tarifPertamaMotor
        val tarifPerJamBaru = if (adalahMobil) rules.tarifBerikutnyaMobil else rules.tarifBerikutnyaMotor
        val selisihMs = (ringkasan.waktuKeluar - ringkasan.tiket.waktuMasuk).coerceAtLeast(0L)
        val durasiJamBaru = keluarParkirManager.hitungDurasiJam(ringkasan.tiket.waktuMasuk, ringkasan.waktuKeluar)
        val durasiMenit = if (selisihMs > 0L) ceil(selisihMs / 60_000.0).toLong() else (durasiJamBaru * 60L)
        val totalBiayaBaru = kalkulatorTarif.hitungTotalTarif(
            jenisKendaraan = ringkasan.tiket.jenisKendaraan,
            durasiMenit = durasiMenit,
            aturan = rules,
            tiketHilang = false
        )

        return ringkasan.copy(
            durasiJam = durasiJamBaru,
            tarifAwal = tarifAwalBaru,
            tarifPerJam = tarifPerJamBaru,
            totalBiaya = totalBiayaBaru
        )
    }

    private fun muatLokasiAktif() {
        keluarParkirManager.muatLokasiAktif { kode, nama, alamat ->
            kodeGateAktif = kode
            namaLokasiAktif = nama
            alamatLokasiAktif = alamat
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                headerController.updateSubtitle(namaLokasiAktif.ifBlank { "Hitung durasi, tarif & cetak struk" })
                headerController.updateBadge(kodeGateAktif.trim().ifBlank { "CHECK-OUT" })
                tampilkanInfoQris()
                sinkronkanTemplateDariD1(paksa = true)
                ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
            }
        }
    }

    private fun mulaiAmatiKendaraanMasuk() {
        if (transaksiListener != null && transaksiRef != null) return
        val (listener, ref) = keluarParkirManager.amatiKendaraanMasukAktif(
            onUpdate = { daftar ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    daftarMasukAktif = daftar
                    if (daftar.isEmpty()) {
                        binding.tvDaftarMasukKeluar.text = "Kendaraan Masuk Aktif: (0) — Belum ada kendaraan masuk."
                    } else {
                        val ringkas = daftar.take(8).joinToString("\n") { item ->
                            val jamMasuk = if (item.waktuMasuk > 0L) dateFormat.format(Date(item.waktuMasuk)) else "-"
                            "• ${item.platNomor} (${item.jenisKendaraan}) • Masuk: $jamMasuk"
                        }
                        binding.tvDaftarMasukKeluar.text =
                            "Kendaraan Masuk Aktif (${daftar.size}):\n$ringkas\n(Manual plat/kode, Scan Barcode tiket, atau Foto Plat kendaraan)"
                    }
                }
            },
            onError = { pesan ->
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        binding.tvDaftarMasukKeluar.text = "Kendaraan Masuk Aktif: Gagal memuat ($pesan)"
                    }
                }
            }
        )
        transaksiListener = listener
        transaksiRef = ref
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

    private fun bangunDaftarOpsiTemplate(): List<OpsiTemplateDropdown> {
        val userKey = templateStrukStore.getCurrentUserKey()
        val templatePrefs = getSharedPreferences("eparkir_template_list_$userKey", MODE_PRIVATE)
        val rawJson = templatePrefs.getString("items_$userKey", "[]").orEmpty()

        val hasil = mutableListOf<OpsiTemplateDropdown>()
        val idSudahMasuk = mutableSetOf<String>()
        val jenisSudahMasuk = mutableSetOf<TemplateStrukKeluar>()

        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank() || !idSudahMasuk.add(id)) continue

                val kodeJenis = obj.optString("jenisKode").ifBlank {
                    obj.optString("jenisTemplate", TemplateStrukKeluar.MALL_MODE_1.kode)
                }
                val jenis = TemplateStrukKeluar.fromKode(kodeJenis)
                jenisSudahMasuk.add(jenis)

                val extraRaw = obj.optString("extraJson").ifBlank {
                    templateStrukStore.ambilExtraTemplate(id, userKey).toJson()
                }
                val extra = ExtraTemplateConfig.fromJson(extraRaw)

                val rataFooterItem = templatePrefs.getString("rata_footer_$id", null)
                    ?.let { PerataanTeksStruk.fromKode(it) }
                    ?: templatePrefs.getString("rata_footer_${jenis.kode}", null)
                        ?.let { PerataanTeksStruk.fromKode(it) }
                    ?: extra.rataFooter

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
                    subJudulDokumen = obj.optString("subJudulDokumen"),
                    alamatGedung = obj.optString("alamatGedung"),
                    kodeGate = kodeGateItem,
                    labelTiket = labelTiketItem,
                    prefixTiket = prefixTiketItem,
                    modeGenerateTiket = modeTiketItem,
                    catatanTambahan = obj.optString("catatanTambahan"),
                    fotoGedungBase64 = obj.optString("fotoGedungBase64"),
                    fotoGedungUrl = obj.optString("fotoGedungUrl"),
                    fotoGedungFileId = obj.optString("fotoGedungFileId"),
                    tampilkanLogo = obj.optBoolean("tampilkanLogo", true),
                    ukuranFontHeader = obj.optInt("ukuranFontHeader", 16),
                    ukuranFontBody = obj.optInt("ukuranFontBody", 12),
                    tebalHeader = obj.optBoolean("tebalHeader", true),
                    tebalBody = obj.optBoolean("tebalBody", false),
                    tampilkanGaris = obj.optBoolean("tampilkanGaris", CustomTemplateStruk.defaultTampilkanGaris(jenis)),
                    footer = obj.optString("footer").ifBlank { obj.optString("footerStruk") },
                    isDefaultItem = obj.optBoolean("isDefaultItem", false),
                    rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                    rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLabelLokasi")),
                    rataSubJudul = PerataanTeksStruk.fromKode(obj.optString("rataSubJudul", PerataanTeksStruk.LEFT.kode)),
                    rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat")),
                    extra = extra
                )

                hasil.add(
                    OpsiTemplateDropdown(
                        id = item.id,
                        labelTampilan = item.namaTemplate,
                        jenisEnum = jenis,
                        custom = item.toCustomTemplateStruk(),
                        rataFooter = rataFooterItem
                    )
                )
            }
        } catch (_: Exception) {
        }

        TemplateStrukKeluar.entries.forEach { enumTpl ->
            val idBawaan = "bawaan_${enumTpl.kode}"
            val idOverride = "override_${enumTpl.kode}"
            if (idBawaan !in idSudahMasuk && idOverride !in idSudahMasuk && enumTpl !in jenisSudahMasuk) {
                val custom = templateStrukStore.ambilCustomTemplate(enumTpl)
                val rataFooter = templatePrefs.getString("rata_footer_${enumTpl.kode}", null)
                    ?.let { PerataanTeksStruk.fromKode(it) }
                    ?: custom.extra.rataFooter
                hasil.add(
                    OpsiTemplateDropdown(
                        id = idBawaan,
                        labelTampilan = enumTpl.labelTampilan,
                        jenisEnum = enumTpl,
                        custom = custom,
                        rataFooter = rataFooter
                    )
                )
            }
        }
        return hasil
    }

    private fun refreshDaftarTemplateDropdown(pertahankanPilihanSaatIni: Boolean) {
        val daftarBaru = bangunDaftarOpsiTemplate()
        daftarOpsiTemplate = daftarBaru

        val aktifId = templateStrukStore.ambilIdTemplateAktif()
        val aktifEnum = templateStrukStore.ambilTemplateAktif()
        val targetLabel = if (pertahankanPilihanSaatIni) {
            binding.actvTemplateKeluar.text?.toString()?.trim().orEmpty()
                .ifBlank { opsiTemplateTerpilih?.labelTampilan.orEmpty() }
        } else ""

        val terpilih = daftarBaru.firstOrNull {
            pertahankanPilihanSaatIni && opsiTemplateTerpilih != null && it.id == opsiTemplateTerpilih?.id
        }
            ?: daftarBaru.firstOrNull { it.id == aktifId && aktifId.isNotBlank() }
            ?: daftarBaru.firstOrNull {
                targetLabel.isNotBlank() && (
                    it.labelTampilan.equals(targetLabel, ignoreCase = true) ||
                        it.jenisEnum.name.equals(targetLabel, ignoreCase = true) ||
                        it.jenisEnum.kode.equals(targetLabel, ignoreCase = true)
                    )
            }
            ?: daftarBaru.firstOrNull { it.id == "override_${aktifEnum.kode}" }
            ?: daftarBaru.firstOrNull { it.jenisEnum == aktifEnum }
            ?: daftarBaru.first()

        opsiTemplateTerpilih = terpilih
        binding.actvTemplateKeluar.threshold = 0
        binding.actvTemplateKeluar.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarBaru.map { it.labelTampilan })
        )
        binding.actvTemplateKeluar.setText(terpilih.labelTampilan, false)
        perbaruiPreviewLogoStruk(terpilih)
    }

    private fun setupDropdownTemplateDanBayar() {
        refreshDaftarTemplateDropdown(pertahankanPilihanSaatIni = false)
        binding.actvTemplateKeluar.setOnClickListener {
            binding.actvTemplateKeluar.showDropDown()
        }
        binding.actvTemplateKeluar.setOnItemClickListener { _, _, position, _ ->
            val dipilih = daftarOpsiTemplate.getOrElse(position) {
                val aktif = templateStrukStore.ambilTemplateAktif()
                OpsiTemplateDropdown(
                    id = "bawaan_${aktif.kode}",
                    labelTampilan = aktif.labelTampilan,
                    jenisEnum = aktif,
                    custom = templateStrukStore.ambilCustomTemplate(aktif)
                )
            }
            opsiTemplateTerpilih = dipilih
            templateStrukStore.simpanTemplateAktif(dipilih.jenisEnum)
            templateStrukStore.simpanIdTemplateAktif(dipilih.id)
            previewDieditManual = false
            perbaruiPreviewLogoStruk(dipilih)
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = true) }
        }

        val daftarMetode = MetodePembayaranKeluar.entries
        binding.actvMetodeBayarKeluar.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarMetode.map { it.name }))
        val metodeAwal = daftarMetode.firstOrNull { it.name.equals("TUNAI", ignoreCase = true) } ?: daftarMetode.first()
        binding.actvMetodeBayarKeluar.setText(metodeAwal.name, false)
        tampilkanPanelMetodeBayar(metodeAwal)

        binding.actvMetodeBayarKeluar.setOnItemClickListener { _, _, position, _ ->
            val metodeDipilih = daftarMetode.getOrElse(position) { metodeAwal }
            stateKeluar = keluarParkirController.perbaruiMetodePembayaran(stateKeluar, metodeDipilih)
            tampilkanPanelMetodeBayar(metodeDipilih)
            hitungKembalianTunai()
            hitungSaldoKartuOtomatis()
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
        }
    }

    private fun ambilOpsiTemplateTerpilih(): OpsiTemplateDropdown {
        val raw = binding.actvTemplateKeluar.text?.toString()?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            daftarOpsiTemplate.firstOrNull {
                it.labelTampilan.equals(raw, ignoreCase = true) ||
                    it.jenisEnum.name.equals(raw, ignoreCase = true) ||
                    it.jenisEnum.kode.equals(raw, ignoreCase = true)
            }?.let { return it }
        }
        val aktif = templateStrukStore.ambilTemplateAktif()
        return opsiTemplateTerpilih ?: OpsiTemplateDropdown(
            id = "bawaan_${aktif.kode}",
            labelTampilan = aktif.labelTampilan,
            jenisEnum = aktif,
            custom = templateStrukStore.ambilCustomTemplate(aktif)
        )
    }

    private fun perbaruiPreviewLogoStruk(opsi: OpsiTemplateDropdown) {
        perbaruiInfoLebarKertasTemplate(opsi)
        val custom = opsi.custom
        if (!custom.tampilkanLogo) {
            binding.ivPreviewLogoStrukKeluar.setImageDrawable(null)
            binding.containerLogoPreviewStrukKeluar.visibility = View.GONE
            return
        }

        val bmpBase64 = templateStrukStore.decodeFotoGedungBitmap(custom.fotoGedungBase64)
        if (bmpBase64 != null) {
            bitmapLogoPreviewTerakhir = bmpBase64
            binding.ivPreviewLogoStrukKeluar.setImageBitmap(bmpBase64)
            binding.containerLogoPreviewStrukKeluar.visibility = View.VISIBLE
            return
        }

        val cacheKeys = listOf(opsi.id, "override_${opsi.jenisEnum.kode}", opsi.jenisEnum.kode).distinct()
        val cachedBmp = cacheKeys
            .map { templateStrukStore.cacheLogoFile(it) }
            .firstOrNull { it.exists() }
            ?.let { BitmapFactory.decodeFile(it.absolutePath) }
        if (cachedBmp != null) {
            bitmapLogoPreviewTerakhir = cachedBmp
            binding.ivPreviewLogoStrukKeluar.setImageBitmap(cachedBmp)
            binding.containerLogoPreviewStrukKeluar.visibility = View.VISIBLE
            return
        }

        val url = custom.fotoGedungUrl.trim()
        if (url.startsWith("http", ignoreCase = true)) {
            val lock = logoDownloadInFlight.computeIfAbsent(opsi.id) { AtomicBoolean(false) }
            if (!lock.compareAndSet(false, true)) return
            val targetCache = templateStrukStore.cacheLogoFile(opsi.id)
            Thread {
                try {
                    val ok = FotoStorageClient.downloadKeFile(url, targetCache)
                    val bmp = if (ok && targetCache.exists()) BitmapFactory.decodeFile(targetCache.absolutePath) else null
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        val aktif = ambilOpsiTemplateTerpilih()
                        if (aktif.id == opsi.id && bmp != null && aktif.custom.tampilkanLogo) {
                            bitmapLogoPreviewTerakhir = bmp
                            binding.ivPreviewLogoStrukKeluar.setImageBitmap(bmp)
                            binding.containerLogoPreviewStrukKeluar.visibility = View.VISIBLE
                        }
                    }
                } finally {
                    lock.set(false)
                }
            }.start()
        } else {
            binding.ivPreviewLogoStrukKeluar.setImageDrawable(null)
            binding.containerLogoPreviewStrukKeluar.visibility = View.GONE
        }
    }

    private fun ambilMetodeTerpilih(): MetodePembayaranKeluar {
        val raw = binding.actvMetodeBayarKeluar.text?.toString()?.trim().orEmpty()
        return MetodePembayaranKeluar.entries.firstOrNull {
            it.name.equals(raw, ignoreCase = true) || it.name.replace("_", " ").equals(raw, ignoreCase = true)
        } ?: stateKeluar.metodePembayaran
    }

    private fun adalahMetodeKartu(metode: MetodePembayaranKeluar): Boolean {
        val nama = metode.name.uppercase(Locale.ROOT)
        return nama.contains("KARTU") || nama.contains("CARD") || nama.contains("EMONEY") ||
            nama.contains("E_MONEY") || nama.contains("UANG_ELEKTRONIK") || nama.contains("ELEKTRONIK")
    }

    private fun tampilkanPanelMetodeBayar(metode: MetodePembayaranKeluar) {
        val nama = metode.name.uppercase(Locale.ROOT)
        binding.containerPembayaranTunai.visibility = if (nama.contains("TUNAI") || nama.contains("CASH")) View.VISIBLE else View.GONE
        binding.containerPembayaranQris.visibility = if (nama.contains("QRIS")) View.VISIBLE else View.GONE
        binding.containerPembayaranKartu.visibility = if (adalahMetodeKartu(metode)) View.VISIBLE else View.GONE
        if (nama.contains("QRIS")) tampilkanInfoQris()
        if (adalahMetodeKartu(metode)) hitungSaldoKartuOtomatis()
    }

    private fun sanitasiKeyQris(raw: String): String =
        raw.trim()
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
            .replace("@", "_")

    private fun selesaikanDataQrisAktif(): QrisResolved {
        val session = keluarStore.getOperatorSession()
        val uidKey = sanitasiKeyQris(session.uid)
        val emailKey = sanitasiKeyQris(session.email.orEmpty())
        val userKeys = listOf(uidKey, emailKey, "anonymous_operator", "guest")
            .filter { it.isNotBlank() }
            .distinct()

        val lokasiKeys = listOf(
            kodeGateAktif.trim(),
            namaLokasiAktif.trim(),
            sanitasiKeyQris(kodeGateAktif),
            sanitasiKeyQris(namaLokasiAktif),
            "default",
            ""
        ).distinct()

        val kandidatKeys = buildList {
            for (u in userKeys) {
                for (l in lokasiKeys) {
                    if (l.isNotBlank()) add("${u}_$l")
                }
            }
            addAll(lokasiKeys)
        }.distinct()

        var merchant = ""
        var base64 = ""
        var url = ""
        var payloadStatis = ""

        for (k in kandidatKeys) {
            if (merchant.isBlank()) merchant = qrisConfigStore.ambilNamaMerchant(k).trim()
            if (base64.isBlank()) base64 = qrisConfigStore.ambilQrisBase64(k).trim()
            if (url.isBlank()) url = qrisConfigStore.ambilQrisUrl(k).trim()
            if (payloadStatis.isBlank()) payloadStatis = qrisConfigStore.ambilPayloadStatis(k).trim()
            if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
        }

        if (base64.isBlank() && url.isBlank() && payloadStatis.isBlank()) {
            for (u in userKeys) {
                val cfgPrefs = getSharedPreferences("eparkir_qris_config_$u", MODE_PRIVATE)
                for ((key, value) in cfgPrefs.all) {
                    val str = (value as? String)?.trim().orEmpty()
                    if (str.isBlank()) continue
                    when {
                        key.startsWith("image_") && base64.isBlank() -> base64 = str
                        key.startsWith("url_") && url.isBlank() -> url = str
                        key.startsWith("payload_") && payloadStatis.isBlank() -> payloadStatis = str
                        key.startsWith("merchant_") && merchant.isBlank() -> merchant = str
                    }
                }
                if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
            }
        }

        if (base64.isBlank() && url.isBlank() && payloadStatis.isBlank()) {
            for (u in userKeys) {
                val listPrefs = getSharedPreferences("eparkir_pembayaran_list_$u", MODE_PRIVATE)
                for ((_, value) in listPrefs.all) {
                    val rawJson = (value as? String)?.trim().orEmpty()
                    if (!rawJson.startsWith("[")) continue
                    try {
                        val arr = JSONArray(rawJson)
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val itemBase64 = obj.optString("qrisBase64").trim()
                            val itemUrl = obj.optString("qrisUrl").trim()
                            val itemPayload = obj.optString("qrisPayloadStatis").trim()
                            val itemMerchant = obj.optString("namaMerchantQris").trim()
                            if (merchant.isBlank() && itemMerchant.isNotBlank()) merchant = itemMerchant
                            if (base64.isBlank() && itemBase64.isNotBlank()) base64 = itemBase64
                            if (url.isBlank() && itemUrl.isNotBlank()) url = itemUrl
                            if (payloadStatis.isBlank() && itemPayload.isNotBlank()) payloadStatis = itemPayload
                            if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
                        }
                    } catch (_: Exception) {
                    }
                    if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
                }
                if (base64.isNotBlank() || url.isNotBlank() || payloadStatis.isNotBlank()) break
            }
        }

        return QrisResolved(
            merchant = merchant.ifBlank { "QRIS Parkir" },
            base64 = base64,
            url = url,
            payloadStatis = payloadStatis
        )
    }

    private fun tampilkanInfoQris() {
        val qris = selesaikanDataQrisAktif()
        val nominal = ringkasanAktif?.totalBiaya ?: stateKeluar.totalBiaya

        binding.tvMerchantQrisKeluar.text = "Merchant: ${qris.merchant}"
        binding.tvNominalQrisKeluar.text = "Nominal Otomatis: Rp ${rupiahFmt.format(nominal)}"

        val bmp = qrisConfigStore.decodeBitmap(qris.base64)
        if (bmp != null) {
            binding.ivQrisKeluar.setImageBitmap(bmp)
            return
        }

        if (qris.url.startsWith("http", ignoreCase = true)) {
            val cacheKey = sanitasiKeyQris(kodeGateAktif.ifBlank { namaLokasiAktif }.ifBlank { "default" })
            val lock = qrisDownloadInFlight.computeIfAbsent(cacheKey) { AtomicBoolean(false) }
            if (!lock.compareAndSet(false, true)) return
            val cacheFile = File(cacheDir, "qris_keluar_$cacheKey.jpg")
            Thread {
                try {
                    val ok = FotoStorageClient.downloadKeFile(qris.url, cacheFile)
                    val downloaded = if (ok && cacheFile.exists()) BitmapFactory.decodeFile(cacheFile.absolutePath) else null
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        if (downloaded != null) {
                            binding.ivQrisKeluar.setImageBitmap(downloaded)
                        } else if (qris.payloadStatis.startsWith("000201")) {
                            val payload = QrisDinamisHelper.buatPayloadDinamis(qris.payloadStatis, nominal) ?: qris.payloadStatis
                            binding.ivQrisKeluar.setImageBitmap(QrisDinamisHelper.generateQrBitmap(payload))
                        } else {
                            binding.ivQrisKeluar.setImageDrawable(null)
                        }
                    }
                } finally {
                    lock.set(false)
                }
            }.start()
            return
        }

        if (qris.payloadStatis.startsWith("000201")) {
            val payload = QrisDinamisHelper.buatPayloadDinamis(qris.payloadStatis, nominal) ?: qris.payloadStatis
            binding.ivQrisKeluar.setImageBitmap(QrisDinamisHelper.generateQrBitmap(payload))
        } else {
            binding.ivQrisKeluar.setImageDrawable(null)
        }
    }

    private fun hitungSaldoKartuOtomatis() {
        if (sedangMenghitungSaldoKartu) return
        if (!adalahMetodeKartu(ambilMetodeTerpilih())) return

        val totalTagihan = ringkasanAktif?.totalBiaya ?: stateKeluar.totalBiaya
        val saldoAwalRaw = binding.etSaldoAwalKeluar.text?.toString()?.replace(Regex("[^0-9]"), "").orEmpty()
        val bayarKartuRaw = binding.etBayarKartuKeluar.text?.toString()?.replace(Regex("[^0-9]"), "").orEmpty()

        sedangMenghitungSaldoKartu = true
        try {
            if (saldoAwalRaw.isEmpty()) {
                if (!bayarKartuDieditManual) binding.etBayarKartuKeluar.setText("")
                if (!sisaSaldoKartuDieditManual) binding.etSisaSaldoKeluar.setText("")
                return
            }

            val saldoAwal = saldoAwalRaw.toLongOrNull() ?: 0L
            val nominalTerpotong = if (bayarKartuDieditManual && bayarKartuRaw.isNotEmpty()) {
                bayarKartuRaw.toLongOrNull() ?: totalTagihan
            } else {
                binding.etBayarKartuKeluar.setText(totalTagihan.toString())
                totalTagihan
            }

            if (!sisaSaldoKartuDieditManual) {
                val sisaSaldo = (saldoAwal - nominalTerpotong).coerceAtLeast(0L)
                binding.etSisaSaldoKeluar.setText(sisaSaldo.toString())
            }

            if (saldoAwal < nominalTerpotong) {
                binding.tvStatusKeluar.text =
                    "Status: Saldo kartu (Rp ${rupiahFmt.format(saldoAwal)}) kurang dari tagihan (Rp ${rupiahFmt.format(nominalTerpotong)})."
            }
        } finally {
            sedangMenghitungSaldoKartu = false
        }
    }

    private fun setupInputJamKeluarDanPembayaran() {
        binding.etUangDiterimaKeluar.doAfterTextChanged {
            hitungKembalianTunai()
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
        }
        binding.etRefQrisKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etNamaKartuKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etNomorKartuKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etSaldoAwalKeluar.doAfterTextChanged {
            if (!sedangMenghitungSaldoKartu) {
                sisaSaldoKartuDieditManual = false
                hitungSaldoKartuOtomatis()
                ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
            }
        }
        binding.etBayarKartuKeluar.doAfterTextChanged { raw ->
            if (!sedangMenghitungSaldoKartu) {
                bayarKartuDieditManual = !raw.isNullOrBlank()
                sisaSaldoKartuDieditManual = false
                hitungSaldoKartuOtomatis()
                ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
            }
        }
        binding.etSisaSaldoKeluar.doAfterTextChanged { raw ->
            if (!sedangMenghitungSaldoKartu) {
                sisaSaldoKartuDieditManual = !raw.isNullOrBlank()
                ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
            }
        }
        binding.etWaktuMasukManual.doAfterTextChanged { if (!sedangMemperbaruiJamManual) terapkanJamManual(false) }
        binding.etWaktuKeluarManual.doAfterTextChanged { if (!sedangMemperbaruiJamManual) terapkanJamManual(false) }
        binding.btnHitungUlangJamKeluar.setOnClickListener { terapkanJamManual(true) }
    }

    private fun setupPreviewStrukEdit() {
        binding.etPreviewStrukKeluar.apply {
            keyListener = null
            isFocusable = false
            isFocusableInTouchMode = false
            isClickable = false
            isLongClickable = false
            isCursorVisible = false
        }
        previewDieditManual = false
        binding.btnResetPreviewStruk.setOnClickListener {
            previewDieditManual = false
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = true) }
        }
        binding.btnResetPreviewStruk.setOnLongClickListener {
            bukaBottomSheetPrinterKeluar()
            true
        }
    }

    private fun bukaBottomSheetPrinterKeluar() {
        val opsi = ambilOpsiTemplateTerpilih()
        val (teksBuilt, barisBuilt) = if (sudahTerkirimKeDashboard && strukTerakhirTeks.isNotBlank()) {
            strukTerakhirTeks to strukTerakhirBaris
        } else {
            ringkasanAktif?.let {
                susunStrukTerformatDariState(
                    it,
                    susunDetailPembayaranSaatIni(it.totalBiaya),
                    opsi.jenisEnum,
                    opsi.custom,
                    opsi.rataFooter
                )
            } ?: run {
                val fallback = stateKeluar.strukSiapCetak.ifBlank {
                    binding.etPreviewStrukKeluar.text?.toString().orEmpty()
                }
                fallback to fallback.lines().map { PrinterManager.BarisCetakEscPos(it, bold = false) }
            }
        }
        val teks = teksBuilt.ifBlank {
            stateKeluar.strukSiapCetak.ifBlank {
                binding.etPreviewStrukKeluar.text?.toString().orEmpty()
            }
        }
        PrinterBottomSheetDialog(
            teksStruk = teks,
            labelKonteks = "Gate Keluar",
            barisTerformat = barisBuilt,
            onHasilCetak = { pesan -> binding.tvStatusKeluar.text = "Status: $pesan" }
        ).show(supportFragmentManager, "printer_sheet_keluar")
    }

    private fun susunDetailPembayaranSaatIni(totalTagihan: Long): DetailPembayaranKeluar {
        val metode = ambilMetodeTerpilih()
        val uangDiterima = binding.etUangDiterimaKeluar.text?.toString()?.trim()?.toLongOrNull() ?: totalTagihan
        val kembalian = (uangDiterima - totalTagihan).coerceAtLeast(0L)
        val refQris = binding.etRefQrisKeluar.text?.toString()?.trim().orEmpty()
        val namaKartuInput = binding.etNamaKartuKeluar.text?.toString()?.trim().orEmpty()
        val nomorKartuInput = binding.etNomorKartuKeluar.text?.toString()?.trim().orEmpty()
        val nomorKartuGabungan = when {
            namaKartuInput.isNotBlank() && nomorKartuInput.isNotBlank() -> "$namaKartuInput - $nomorKartuInput"
            nomorKartuInput.isNotBlank() -> nomorKartuInput
            else -> namaKartuInput
        }
        val saldoAwalKartu = binding.etSaldoAwalKeluar.text?.toString()?.replace(Regex("[^0-9]"), "")?.toLongOrNull() ?: 0L
        val bayarKartu = binding.etBayarKartuKeluar.text?.toString()?.replace(Regex("[^0-9]"), "")?.toLongOrNull() ?: totalTagihan
        val sisaSaldoRaw = binding.etSisaSaldoKeluar.text?.toString()?.replace(Regex("[^0-9]"), "").orEmpty()
        val sisaSaldoFinal = sisaSaldoRaw.toLongOrNull()
            ?: if (saldoAwalKartu > 0L) (saldoAwalKartu - bayarKartu).coerceAtLeast(0L) else 0L
        val merchantQris = selesaikanDataQrisAktif().merchant

        return stateKeluar.detailPembayaran.copy(
            metode = metode,
            tagihanParkir = totalTagihan,
            uangDiterima = uangDiterima,
            kembalian = kembalian,
            nomorReferensiQris = refQris,
            namaMerchantQris = merchantQris,
            qrisTersedia = merchantQris.isNotBlank() || refQris.isNotBlank(),
            nomorKartu = nomorKartuGabungan,
            saldoAwal = saldoAwalKartu,
            pembayaranParkirKartu = bayarKartu,
            saldoTersisa = sisaSaldoFinal,
            saldoTersisaDieditManual = sisaSaldoRaw.isNotEmpty()
        )
    }

    private fun susunStrukTerformatDariState(
        ringkasan: RingkasanKeluar,
        detailBayar: DetailPembayaranKeluar,
        templateAktif: TemplateStrukKeluar,
        customOverride: CustomTemplateStruk? = null,
        rataFooterOverride: PerataanTeksStruk? = null
    ): Pair<String, List<PrinterManager.BarisCetakEscPos>> {
        val opsi = ambilOpsiTemplateTerpilih()
        val customTemplate = customOverride ?: opsi.custom
        val rataFooterEfektif = rataFooterOverride ?: opsi.rataFooter

        val lebarKarakter = when (customTemplate.extra.lebarKertasMm) {
            58 -> 32
            80 -> 48
            else -> {
                val lebarMm = printerConfigStore.muat().lebarKertasMm.takeIf { it > 0 } ?: 58
                if (lebarMm >= 80) 48 else 32
            }
        }

        val idTiket = ringkasan.tiket.id
        val lokasiStr = customTemplate.labelLokasi.trim()
            .ifBlank { namaLokasiAktif.trim().ifBlank { keluarStore.ambilNamaLokasi(idTiket).trim() } }
        val alamatStr = customTemplate.alamatGedung.trim()
            .ifBlank { alamatLokasiAktif.trim() }
        val gateStr = customTemplate.extra.gateKeluarDefault.trim()
            .ifBlank {
                customTemplate.kodeGate.trim()
                    .ifBlank { kodeGateAktif.trim().ifBlank { keluarStore.ambilKodeGate(idTiket).trim() } }
            }
        val kodeMentah = keluarStore.ambilKodeBarcode(idTiket).ifBlank { idTiket }
        val kodeTiketTerformat = formatKodeTiketDenganTemplate(kodeMentah, customTemplate)
        val labelTiketEfektif = customTemplate.labelTiket.trim().ifBlank { templateAktif.labelTiketDefault }

        val dataStruk = DataStrukKeluar(
            namaLokasi = lokasiStr,
            alamatLokasi = alamatStr,
            kodeGate = customTemplate.kodeGate.trim().ifBlank { gateStr },
            gateKeluar = gateStr,
            namaOperator = customTemplate.extra.namaOperatorDefault.trim(),
            labelTiket = labelTiketEfektif,
            kodeTiket = kodeTiketTerformat,
            labelPlatNomor = customTemplate.extra.labelPlatNomor.ifBlank { "No. Polisi" },
            platNomor = ringkasan.tiket.platNomor,
            jenisKendaraan = ringkasan.tiket.jenisKendaraan,
            waktuMasuk = if (ringkasan.tiket.waktuMasuk > 0L) dateFormat.format(Date(ringkasan.tiket.waktuMasuk)) else "",
            waktuKeluar = if (ringkasan.waktuKeluar > 0L) dateFormat.format(Date(ringkasan.waktuKeluar)) else "",
            durasiTeks = "${ringkasan.durasiJam} Jam",
            biayaParkir = ringkasan.totalBiaya,
            biayaDenda = stateKeluar.biayaDenda,
            catatanPajak = customTemplate.catatanTambahan,
            lebarKarakter = lebarKarakter,
            pembayaran = detailBayar
        )
        val barisFormatted = strukFormatter.formatDenganGaya(
            customTemplate,
            dataStruk,
            rataFooter = rataFooterEfektif
        )
        val teks = barisFormatted.joinToString("\n") { it.teks }.ifBlank {
            susunStrukFallback(ringkasan, detailBayar, detailBayar.uangDiterima ?: ringkasan.totalBiaya, detailBayar.kembalian)
        }
        val barisEscPos = barisFormatted.map { PrinterManager.BarisCetakEscPos(it.teks, it.bold) }
            .ifEmpty { teks.lines().map { PrinterManager.BarisCetakEscPos(it, bold = false) } }
        return teks to barisEscPos
    }

    private fun susunTeksStrukDariState(
        ringkasan: RingkasanKeluar,
        detailBayar: DetailPembayaranKeluar,
        templateAktif: TemplateStrukKeluar,
        customOverride: CustomTemplateStruk? = null,
        rataFooterOverride: PerataanTeksStruk? = null
    ): String = susunStrukTerformatDariState(
        ringkasan,
        detailBayar,
        templateAktif,
        customOverride,
        rataFooterOverride
    ).first

    private fun muatUlangPreviewStruk(ringkasan: RingkasanKeluar, paksaTimpaManual: Boolean) {
        val opsiTerpilih = ambilOpsiTemplateTerpilih()
        perbaruiPreviewLogoStruk(opsiTerpilih)
        previewDieditManual = false
        val teksPreview = susunTeksStrukDariState(
            ringkasan = ringkasan,
            detailBayar = susunDetailPembayaranSaatIni(ringkasan.totalBiaya),
            templateAktif = opsiTerpilih.jenisEnum,
            customOverride = opsiTerpilih.custom,
            rataFooterOverride = opsiTerpilih.rataFooter
        )
        sedangMemperbaruiPreview = true
        binding.etPreviewStrukKeluar.setText(teksPreview)
        sedangMemperbaruiPreview = false
    }

    private fun terapkanJamManual(tampilkanPesanError: Boolean) {
        val current = ringkasanAktif ?: return
        val masukStr = binding.etWaktuMasukManual.text?.toString()?.trim().orEmpty()
        val keluarStr = binding.etWaktuKeluarManual.text?.toString()?.trim().orEmpty()

        if (masukStr.isEmpty() || keluarStr.isEmpty()) {
            if (tampilkanPesanError) binding.tvStatusKeluar.text = "Status: Jam masuk dan jam keluar tidak boleh kosong (dd/MM/yyyy HH:mm:ss)."
            return
        }
        val parsedMasuk = parseWaktuKeluarInput(masukStr)
        val parsedKeluar = parseWaktuKeluarInput(keluarStr)
        if (parsedMasuk == null || parsedKeluar == null) {
            if (tampilkanPesanError) binding.tvStatusKeluar.text = "Status: Format jam tidak valid. Gunakan dd/MM/yyyy HH:mm:ss atau dd/MM/yyyy HH:mm"
            return
        }
        if (parsedKeluar < parsedMasuk) {
            if (tampilkanPesanError) binding.tvStatusKeluar.text = "Status: Jam keluar tidak boleh lebih awal dari jam masuk."
            return
        }

        waktuMasukManualMillis = parsedMasuk
        waktuKeluarManualMillis = parsedKeluar
        val ringkasanBaru = sinkronkanTarif(
            keluarParkirManager.buatRingkasanKeluar(current.tiket.copy(waktuMasuk = parsedMasuk), parsedKeluar, aturanTarifAktif),
            aturanTarifAktif
        )
        ringkasanAktif = ringkasanBaru
        stateKeluar = stateKeluar.copy(
            waktuMasuk = ringkasanBaru.tiket.waktuMasuk,
            waktuKeluar = ringkasanBaru.waktuKeluar,
            durasiJam = ringkasanBaru.durasiJam,
            tarifAwal = ringkasanBaru.tarifAwal,
            tarifPerJam = ringkasanBaru.tarifPerJam,
            biayaParkir = ringkasanBaru.totalBiaya,
            totalBiaya = (ringkasanBaru.totalBiaya + stateKeluar.biayaDenda).coerceAtLeast(0L)
        )
        bayarKartuDieditManual = false
        sisaSaldoKartuDieditManual = false
        tampilkanRingkasan(ringkasanBaru)
        hitungKembalianTunai()
        hitungSaldoKartuOtomatis()
        tampilkanInfoQris()
        muatUlangPreviewStruk(ringkasanBaru, paksaTimpaManual = false)
        if (tampilkanPesanError) {
            binding.tvStatusKeluar.text =
                "Status: Jam masuk & keluar diperbarui • Durasi ${ringkasanBaru.durasiJam} Jam • Total Rp ${rupiahFmt.format(ringkasanBaru.totalBiaya)}."
        }
    }

    private fun parseWaktuKeluarInput(raw: String): Long? {
        for (pattern in listOf("dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm")) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale("id", "ID")).apply { isLenient = false }
                val dt = fmt.parse(raw)
                if (dt != null && dt.time > 0L) return dt.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun hitungKembalianTunai() {
        val total = ringkasanAktif?.totalBiaya ?: stateKeluar.totalBiaya
        val diterima = binding.etUangDiterimaKeluar.text?.toString()?.trim()?.toLongOrNull() ?: 0L
        val kembalian = (diterima - total).coerceAtLeast(0L)
        binding.tvKembalianKeluar.text = "Kembalian: Rp ${rupiahFmt.format(kembalian)}"
    }

    private fun unggahFotoKeluarJikaAda(
        platNomor: String,
        transaksiId: String,
        onSelesai: (fotoKeluarUrl: String) -> Unit
    ) {
        val bmp = bitmapFotoPlatKeluarTerakhir
        if (bmp == null || bmp.isRecycled) {
            onSelesai("")
            return
        }
        val snapshot = bmp.copy(bmp.config ?: Bitmap.Config.ARGB_8888, false) ?: bmp
        val platAman = platNomor.replace(Regex("[^A-Za-z0-9]"), "").ifBlank { "KEND" }
        val idAman = transaksiId.replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { System.currentTimeMillis().toString() }
        val namaFile = "keluar_${platAman}_$idAman"

        sedangMengunggahFoto = true
        Thread {
            val hasil = FotoStorageClient.uploadBitmap(
                bitmap = snapshot,
                type = FotoType.KELUAR,
                namaFileTanpaEkstensi = namaFile
            )
            if (snapshot !== bmp && !snapshot.isRecycled) {
                snapshot.recycle()
            }
            val url = if (hasil.ok) hasil.url else ""
            if (url.isNotBlank()) {
                keluarStore.simpanFotoKeluarUrl(transaksiId, url)
            }
            runOnUiThread {
                sedangMengunggahFoto = false
                if (!isFinishing && !isDestroyed) onSelesai(url)
            }
        }.start()
    }

    private fun simpanSnapshotStrukTerakhir(
        transaksiId: String,
        platNomor: String,
        teksStruk: String,
        barisStruk: List<PrinterManager.BarisCetakEscPos>
    ) {
        val arr = JSONArray()
        barisStruk.forEach { b ->
            arr.put(JSONObject().apply {
                put("teks", b.teks)
                put("bold", b.bold)
            })
        }
        getSharedPreferences("eparkir_last_keluar_receipt", MODE_PRIVATE).edit()
            .putString("transaksi_id", transaksiId)
            .putString("plat_nomor", platNomor)
            .putString("teks_struk", teksStruk)
            .putString("baris_json", arr.toString())
            .putLong("waktu_ms", System.currentTimeMillis())
            .apply()
    }

    private fun setupAksiCariDanKonfirmasi() {
        binding.btnKembaliCariTiket.setOnClickListener { tampilkanHalamanSatu() }

        binding.btnCariTiket.setOnClickListener {
            val plat = binding.etPlatKeluar.text?.toString().orEmpty()
            binding.btnCariTiket.isEnabled = false
            binding.btnKirimDashboardKeluar.isEnabled = false
            perbaruiStatusHalamanAktif("Status: Mencari tiket kendaraan masuk...")

            keluarParkirManager.cariTiketAktifByPlat(
                platNomor = plat,
                onDitemukan = { ringkasan ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.btnCariTiket.isEnabled = true
                        terapkanTiketDitemukan(sinkronkanTarif(ringkasan))
                    }
                },
                onGagal = { pesan ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.btnCariTiket.isEnabled = true
                        ringkasanAktif = null
                        binding.btnKirimDashboardKeluar.isEnabled = false
                        perbaruiStatusHalamanAktif("Status: $pesan")
                    }
                }
            )
        }

        binding.btnScanBarcodeTiket.setOnClickListener {
            barcodeScannerLauncher.launch(
                ScanOptions().apply {
                    captureActivity = CaptureActivity::class.java
                    setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
                    setPrompt("Arahkan kamera secara horizontal ke barcode / QR tiket masuk")
                    setBeepEnabled(true)
                    setOrientationLocked(true)
                    addExtra("SCAN_ORIENTATION", ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
                }
            )
        }

        binding.btnFotoPlatKeluar.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                bukaKameraFotoPlat()
            } else {
                menungguAksiFotoSetelahIzin = true
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        binding.btnKirimDashboardKeluar.setOnClickListener {
            val data = ringkasanAktif ?: return@setOnClickListener
            val metodeDipilih = ambilMetodeTerpilih()
            if (metodeDipilih == MetodePembayaranKeluar.TUNAI) {
                val uangDiterima = binding.etUangDiterimaKeluar.text?.toString()?.trim()?.toLongOrNull() ?: 0L
                if (uangDiterima < data.totalBiaya) {
                    tampilkanLangkahHitungBayar()
                    binding.tvStatusKeluar.text =
                        "Status: Uang tunai kurang dari tagihan (Rp ${rupiahFmt.format(data.totalBiaya)})."
                    return@setOnClickListener
                }
            } else if (adalahMetodeKartu(metodeDipilih)) {
                hitungSaldoKartuOtomatis()
                val saldoAwal = binding.etSaldoAwalKeluar.text?.toString()?.replace(Regex("[^0-9]"), "")?.toLongOrNull() ?: 0L
                val bayarKartu = binding.etBayarKartuKeluar.text?.toString()?.replace(Regex("[^0-9]"), "")?.toLongOrNull() ?: data.totalBiaya
                if (saldoAwal < bayarKartu) {
                    tampilkanLangkahHitungBayar()
                    binding.tvStatusKeluar.text =
                        "Status: Saldo kartu kurang (Rp ${rupiahFmt.format(saldoAwal)} < Rp ${rupiahFmt.format(bayarKartu)})."
                    return@setOnClickListener
                }
            }

            binding.btnKirimDashboardKeluar.isEnabled = false
            binding.tvStatusKeluar.text = "Status: Mengirim data keluar ke dashboard..."

            val waktuMasukDipakai = waktuMasukManualMillis ?: data.tiket.waktuMasuk
            val waktuKeluarDipakai = waktuKeluarManualMillis ?: data.waktuKeluar
            val tiketFinal = data.tiket.copy(waktuMasuk = waktuMasukDipakai, waktuKeluar = waktuKeluarDipakai)

            keluarParkirManager.prosesKeluarTiket(
                tiket = tiketFinal,
                waktuKeluarKustom = waktuKeluarDipakai,
                onSukses = { hasilMentah ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        val waktuKeluarEfektif = if (hasilMentah.waktuKeluar > 0L) hasilMentah.waktuKeluar else waktuKeluarDipakai
                        val hasil = sinkronkanTarif(
                            hasilMentah.copy(
                                tiket = hasilMentah.tiket.copy(waktuMasuk = waktuMasukDipakai, waktuKeluar = waktuKeluarEfektif),
                                waktuKeluar = waktuKeluarEfektif
                            )
                        )
                        ringkasanAktif = null
                        waktuMasukManualMillis = null
                        waktuKeluarManualMillis = null

                        val opsiDipakai = ambilOpsiTemplateTerpilih()
                        val detailBayarBaru = susunDetailPembayaranSaatIni(hasil.totalBiaya)
                        val (teksBuilt, barisBuilt) = susunStrukTerformatDariState(
                            hasil, detailBayarBaru, opsiDipakai.jenisEnum, opsiDipakai.custom, opsiDipakai.rataFooter
                        )
                        val teksStruk = teksBuilt
                        val barisStruk = barisBuilt

                        val session = keluarStore.getOperatorSession()
                        val namaOperator = session.email?.substringBefore("@")?.uppercase(Locale.ROOT).orEmpty()
                        val gateEfektif = kodeGateAktif.ifBlank { keluarStore.ambilKodeGate(hasil.tiket.id) }
                        val lokasiEfektif = namaLokasiAktif.ifBlank { keluarStore.ambilNamaLokasi(hasil.tiket.id) }
                        val lokasiKey = (gateEfektif.ifBlank { lokasiEfektif })
                            .trim()
                            .replace(Regex("[^A-Za-z0-9_-]"), "_")
                            .ifBlank { templateStrukStore.getCurrentUserKey() }
                        val kodeTiketRaw = keluarStore.ambilKodeBarcode(hasil.tiket.id).ifBlank { hasil.tiket.id }

                        binding.tvStatusKeluar.text = "Status: Mengunggah foto keluar (jika ada)..."
                        unggahFotoKeluarJikaAda(
                            platNomor = hasil.tiket.platNomor,
                            transaksiId = hasil.tiket.id
                        ) { fotoKeluarUrl ->
                            val waktuKirimMs = System.currentTimeMillis()
                            val dataUpdate = hashMapOf<String, Any>(
                                "status" to "KELUAR",
                                "lokasiKey" to lokasiKey,
                                "kodeGate" to gateEfektif,
                                "namaLokasi" to lokasiEfektif,
                                "kodeTiket" to kodeTiketRaw,
                                "platNomor" to hasil.tiket.platNomor,
                                "jenisKendaraan" to hasil.tiket.jenisKendaraan,
                                "operatorUid" to session.uid,
                                "operatorEmail" to session.email.orEmpty(),
                                "namaOperator" to namaOperator,
                                "waktuMasuk" to waktuMasukDipakai,
                                "waktuMasukMillis" to waktuMasukDipakai,
                                "waktuMasukStr" to dateFormat.format(Date(waktuMasukDipakai)),
                                "waktuKeluar" to waktuKeluarEfektif,
                                "waktuKeluarMillis" to waktuKeluarEfektif,
                                "waktuKeluarStr" to dateFormat.format(Date(waktuKeluarEfektif)),
                                "durasiJam" to hasil.durasiJam,
                                "biayaParkir" to hasil.totalBiaya,
                                "totalBiaya" to hasil.totalBiaya,
                                "tarif" to hasil.totalBiaya,
                                "tarifAwal" to hasil.totalBiaya,
                                "templateKode" to opsiDipakai.jenisEnum.kode,
                                "templateId" to opsiDipakai.id,
                                "metodePembayaran" to detailBayarBaru.metode.name,
                                "uangDiterima" to (detailBayarBaru.uangDiterima ?: hasil.totalBiaya),
                                "kembalian" to detailBayarBaru.kembalian,
                                "nomorReferensiQris" to detailBayarBaru.nomorReferensiQris,
                                "nomorKartu" to detailBayarBaru.nomorKartu,
                                "saldoAwal" to detailBayarBaru.saldoAwal,
                                "saldoTersisa" to detailBayarBaru.saldoTersisa,
                                "updatedAtMs" to waktuKirimMs
                            )
                            if (fotoKeluarUrl.isNotBlank()) {
                                dataUpdate["fotoKeluarUrl"] = fotoKeluarUrl
                            }

                            keluarStore.perbaruiTransaksiDenganHasil(
                                transaksiId = hasil.tiket.id,
                                data = dataUpdate
                            ) { ok, err ->
                                runOnUiThread {
                                    if (isFinishing || isDestroyed) return@runOnUiThread
                                    if (!ok) {
                                        binding.btnKirimDashboardKeluar.isEnabled = true
                                        binding.tvStatusKeluar.text =
                                            "Status: Gagal sinkron D1 (${err.ifBlank { "error" }}). Coba kirim ulang."
                                        return@runOnUiThread
                                    }

                                    strukTerakhirBaris = barisStruk
                                    strukTerakhirTeks = teksStruk
                                    platTerakhirTerkirim = hasil.tiket.platNomor
                                    sudahTerkirimKeDashboard = true
                                    simpanSnapshotStrukTerakhir(
                                        transaksiId = hasil.tiket.id,
                                        platNomor = hasil.tiket.platNomor,
                                        teksStruk = teksStruk,
                                        barisStruk = barisStruk
                                    )

                                    binding.etPlatKeluar.text?.clear()
                                    binding.containerBingkaiPlatKeluar.visibility = View.GONE
                                    bersihkanBitmapFotoPlatKeluar()

                                    val intentDasbor = Intent(this@KeluarParkirActivity, MainActivity::class.java).apply {
                                        addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                        putExtra("KELUAR_BERHASIL_ID", hasil.tiket.id)
                                        putExtra("KELUAR_BERHASIL_PLAT", hasil.tiket.platNomor)
                                        putExtra("KELUAR_BERHASIL_JENIS", hasil.tiket.jenisKendaraan)
                                        putExtra("KELUAR_BERHASIL_MASUK", dateFormat.format(Date(waktuMasukDipakai)))
                                        putExtra("KELUAR_BERHASIL_KELUAR", dateFormat.format(Date(waktuKeluarEfektif)))
                                        putExtra("KELUAR_BERHASIL_GATE", gateEfektif)
                                        putExtra("KELUAR_BERHASIL_LOKASI", lokasiEfektif)
                                        putExtra("KELUAR_BERHASIL_TARIF", hasil.totalBiaya)
                                        putExtra("KELUAR_BERHASIL_FOTO_URL", fotoKeluarUrl)
                                        putExtra("KELUAR_BERHASIL_TIMESTAMP_MS", waktuKirimMs)
                                    }
                                    setResult(RESULT_OK, intentDasbor)
                                    startActivity(intentDasbor)
                                    finish()
                                }
                            }
                        }
                    }
                },
                onGagal = { pesan ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.btnKirimDashboardKeluar.isEnabled = true
                        binding.tvStatusKeluar.text = "Status: $pesan"
                    }
                }
            )
        }

        binding.btnCetakPrinterKeluar.setOnClickListener {
            val opsi = ambilOpsiTemplateTerpilih()
            val (teksBuilt, barisBuilt, plat) = if (sudahTerkirimKeDashboard && strukTerakhirTeks.isNotBlank()) {
                Triple(strukTerakhirTeks, strukTerakhirBaris, platTerakhirTerkirim)
            } else {
                val data = ringkasanAktif
                if (data != null) {
                    val detailBayar = susunDetailPembayaranSaatIni(data.totalBiaya)
                    val pair = susunStrukTerformatDariState(
                        data, detailBayar, opsi.jenisEnum, opsi.custom, opsi.rataFooter
                    )
                    Triple(pair.first, pair.second, data.tiket.platNomor)
                } else {
                    val fallback = stateKeluar.strukSiapCetak.ifBlank {
                        binding.etPreviewStrukKeluar.text?.toString().orEmpty()
                    }
                    val barisFallback = fallback.lines().map { PrinterManager.BarisCetakEscPos(it, bold = false) }
                    Triple(fallback, barisFallback, stateKeluar.platNomor)
                }
            }

            if (teksBuilt.isBlank()) {
                binding.tvStatusKeluar.text = "Status: Tidak ada struk untuk dicetak."
                return@setOnClickListener
            }

            binding.tvStatusKeluar.text = "Status: Mengirim struk ${plat.ifBlank { "-" }} ke printer..."
            kirimBarisKePrinterKonfigurasi(barisBuilt, teksBuilt, plat)
        }
    }

    private fun bersihkanBitmapFotoPlatKeluar() {
        binding.ivPreviewFotoPlatKeluar.setImageDrawable(null)
        val lama = bitmapFotoPlatKeluarTerakhir
        bitmapFotoPlatKeluarTerakhir = null
        if (lama != null && !lama.isRecycled && !sedangMengunggahFoto) {
            lama.recycle()
        }
    }

    private fun bukaKameraFotoPlat() {
        val folderFoto = File(cacheDir, "foto_plat_keluar").apply { mkdirs() }
        val fileFoto = File(folderFoto, "plat_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", fileFoto)
        uriFotoPlatSementara = uri
        takePictureLauncher.launch(uri)
    }

    private fun cropAreaPlatNomor(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return source
        val cropW = (w * 0.80f).toInt().coerceIn(1, w)
        val cropH = (h * 0.32f).toInt().coerceIn(1, h)
        return Bitmap.createBitmap(source, ((w - cropW) / 2).coerceAtLeast(0), ((h - cropH) / 2).coerceAtLeast(0), cropW, cropH)
    }

    private fun simpanBitmapCropKeUri(sourceUri: Uri, cropped: Bitmap): Uri {
        val folderFoto = File(cacheDir, "foto_plat_keluar").apply { mkdirs() }
        val fileCrop = File(folderFoto, "crop_${System.currentTimeMillis()}.jpg")
        FileOutputStream(fileCrop).use { out -> cropped.compress(Bitmap.CompressFormat.JPEG, 92, out) }
        return FileProvider.getUriForFile(this, "${packageName}.fileprovider", fileCrop)
    }

    private fun prosesFotoPlatKendaraan(uri: Uri) {
        val bmpAsli = runCatching { contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
        val bmpCrop = bmpAsli?.let { cropAreaPlatNomor(it) }
        val uriDiproses = bmpCrop?.let { runCatching { simpanBitmapCropKeUri(uri, it) }.getOrDefault(uri) } ?: uri

        if (bmpCrop != null) {
            if (bmpAsli !== bmpCrop && !bmpAsli.isRecycled) {
                bmpAsli.recycle()
            }
            bersihkanBitmapFotoPlatKeluar()
            bitmapFotoPlatKeluarTerakhir = bmpCrop
            binding.containerBingkaiPlatKeluar.visibility = View.VISIBLE
            binding.ivPreviewFotoPlatKeluar.setImageBitmap(bmpCrop)
        } else if (bmpAsli != null) {
            bersihkanBitmapFotoPlatKeluar()
            bitmapFotoPlatKeluarTerakhir = bmpAsli
            binding.containerBingkaiPlatKeluar.visibility = View.VISIBLE
            binding.ivPreviewFotoPlatKeluar.setImageBitmap(bmpAsli)
        }

        perbaruiStatusHalamanAktif("Status: Membaca plat nomor dari area crop...")
        val inputImage = runCatching { InputImage.fromFilePath(this, uriDiproses) }.getOrNull() ?: run {
            perbaruiStatusHalamanAktif("Status: Gagal memproses gambar plat kendaraan.")
            return
        }

        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(inputImage)
            .addOnSuccessListener { visionText ->
                keluarParkirManager.cariTiketAktifDariTeksFotoPlat(
                    teksTerbaca = visionText.text.orEmpty(),
                    daftarAktif = daftarMasukAktif,
                    onDitemukan = { ringkasan ->
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            binding.etPlatKeluar.setText(ringkasan.tiket.platNomor)
                            terapkanTiketDitemukan(sinkronkanTarif(ringkasan))
                        }
                    },
                    onGagal = { pesan ->
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            ringkasanAktif = null
                            binding.btnKirimDashboardKeluar.isEnabled = false
                            perbaruiStatusHalamanAktif("Status: $pesan")
                        }
                    }
                )
            }
            .addOnFailureListener { err ->
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        perbaruiStatusHalamanAktif("Status: Gagal mengenali teks plat (${err.localizedMessage ?: "error"}).")
                    }
                }
            }
    }

    private fun terapkanTiketDitemukan(ringkasan: RingkasanKeluar) {
        ringkasanAktif = ringkasan
        waktuMasukManualMillis = ringkasan.tiket.waktuMasuk
        waktuKeluarManualMillis = ringkasan.waktuKeluar
        previewDieditManual = false
        bayarKartuDieditManual = false
        sisaSaldoKartuDieditManual = false
        sudahTerkirimKeDashboard = false
        strukTerakhirBaris = emptyList()
        strukTerakhirTeks = ""
        platTerakhirTerkirim = ""

        val opsiDipilih = ambilOpsiTemplateTerpilih()
        val session = keluarStore.getOperatorSession()
        val idTiket = ringkasan.tiket.id
        val kodeMentah = keluarStore.ambilKodeBarcode(idTiket).ifBlank { idTiket }

        stateKeluar = DetailKeluarState(
            transaksiId = idTiket,
            operatorUid = session.uid,
            operatorEmail = session.email.orEmpty(),
            kodeTiket = formatKodeTiketDenganTemplate(kodeMentah, opsiDipilih.custom),
            platNomor = ringkasan.tiket.platNomor,
            jenisKendaraan = ringkasan.tiket.jenisKendaraan,
            waktuMasuk = ringkasan.tiket.waktuMasuk,
            waktuKeluar = ringkasan.waktuKeluar,
            durasiJam = ringkasan.durasiJam,
            tarifAwal = ringkasan.tarifAwal,
            tarifPerJam = ringkasan.tarifPerJam,
            biayaParkir = ringkasan.totalBiaya,
            totalBiaya = ringkasan.totalBiaya,
            kodeGate = keluarStore.ambilKodeGate(idTiket).ifBlank { kodeGateAktif },
            namaLokasi = keluarStore.ambilNamaLokasi(idTiket).ifBlank { namaLokasiAktif },
            alamatLokasi = alamatLokasiAktif,
            metodePembayaran = ambilMetodeTerpilih(),
            templateStruk = opsiDipilih.jenisEnum
        )

        sedangMemperbaruiJamManual = true
        binding.etWaktuMasukManual.setText(if (ringkasan.tiket.waktuMasuk > 0L) dateFormat.format(Date(ringkasan.tiket.waktuMasuk)) else "")
        binding.etWaktuKeluarManual.setText(if (ringkasan.waktuKeluar > 0L) dateFormat.format(Date(ringkasan.waktuKeluar)) else "")
        sedangMemperbaruiJamManual = false

        binding.btnKirimDashboardKeluar.isEnabled = true
        binding.btnCetakPrinterKeluar.isEnabled = true
        tampilkanRingkasan(ringkasan)
        hitungKembalianTunai()
        hitungSaldoKartuOtomatis()
        tampilkanInfoQris()
        muatUlangPreviewStruk(ringkasan, paksaTimpaManual = true)
        tampilkanHalamanDua()
        binding.tvStatusKeluar.text =
            "Status: Tiket ${ringkasan.tiket.platNomor} ditemukan. Silakan periksa jam masuk & keluar, pembayaran & preview struk."
    }

    private fun kirimBarisKePrinterKonfigurasi(
        barisList: List<PrinterManager.BarisCetakEscPos>,
        teksStruk: String,
        platNomor: String
    ) {
        val cfg = printerConfigStore.muat()
        val jalur = cfg.metodeKoneksi.trim().uppercase(Locale.ROOT)
        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
        val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58

        if (jalur.contains("BT") || jalur.contains("BLUETOOTH")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val needed = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                    .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
                if (needed.isNotEmpty()) {
                    pendingBarisCetak = barisList
                    pendingTeksCetak = teksStruk
                    pendingPlatCetak = platNomor
                    bluetoothPermissionLauncher.launch(needed.toTypedArray())
                    return
                }
            }
            kirimBarisKePrinterBluetooth(barisList, platNomor, target, lebarMm)
        } else {
            printerManager.cetakBarisViaUsb(
                barisList = barisList,
                namaPrinterDefault = cfg.namaPrinter.ifBlank { "USB Printer" },
                lebarKertasMm = lebarMm,
                onSukses = { namaPrinter ->
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) {
                            binding.tvStatusKeluar.text = "Status: Struk keluar $platNomor tercetak ke USB ($namaPrinter)"
                        }
                    }
                },
                onGagal = { pesanUsb ->
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed) {
                            binding.tvStatusKeluar.text = "Status: Cetak USB gagal ($pesanUsb)"
                        }
                    }
                }
            )
        }
    }

    private fun kirimBarisKePrinterBluetooth(
        barisList: List<PrinterManager.BarisCetakEscPos>,
        platNomor: String,
        target: String? = null,
        lebarMm: Int = 58
    ) {
        printerManager.cetakBarisViaBluetooth(
            barisList = barisList,
            namaPerangkatTujuan = target,
            lebarKertasMm = lebarMm,
            onSukses = { namaPrinter ->
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        binding.tvStatusKeluar.text = "Status: Struk keluar $platNomor tercetak ke BT ($namaPrinter)"
                    }
                }
            },
            onGagal = { pesanBt ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusKeluar.text = "Status: Cetak BT gagal ($pesanBt)"
                    if (pesanBt.contains("belum dipilih", true) || pesanBt.contains("tidak ditemukan", true)) {
                        bukaBottomSheetPrinterKeluar()
                    }
                }
            }
        )
    }

    private fun kirimKePrinterBluetooth(
        teksStruk: String,
        platNomor: String,
        target: String? = null,
        lebarMm: Int = 58
    ) {
        val baris = teksStruk.lines().map { PrinterManager.BarisCetakEscPos(it, bold = false) }
        kirimBarisKePrinterBluetooth(baris, platNomor, target, lebarMm)
    }

    private fun tampilkanRingkasan(ringkasan: RingkasanKeluar) {
        binding.tvBadgeDurasiKeluar.text = "Durasi: ${ringkasan.durasiJam} Jam"
        binding.tvRingkasanKeluar.text = """
            Plat Nomor     : ${ringkasan.tiket.platNomor}
            Jenis Kendaraan: ${ringkasan.tiket.jenisKendaraan}
            Waktu Masuk    : ${if (ringkasan.tiket.waktuMasuk > 0L) dateFormat.format(Date(ringkasan.tiket.waktuMasuk)) else "-"}
            Waktu Keluar   : ${if (ringkasan.waktuKeluar > 0L) dateFormat.format(Date(ringkasan.waktuKeluar)) else "-"}
            Durasi Parkir  : ${ringkasan.durasiJam} Jam
            Tarif Awal     : Rp ${rupiahFmt.format(ringkasan.tarifAwal)}
            Tarif / Jam    : Rp ${rupiahFmt.format(ringkasan.tarifPerJam)}
            Total Biaya    : Rp ${rupiahFmt.format(ringkasan.totalBiaya)}
        """.trimIndent()
    }

    private fun susunStrukFallback(
        hasil: RingkasanKeluar,
        detailBayar: DetailPembayaranKeluar,
        uangDiterima: Long,
        kembalian: Long
    ): String {
        val idTiket = hasil.tiket.id
        val lokasiStr = namaLokasiAktif.ifBlank { keluarStore.ambilNamaLokasi(idTiket).ifBlank { "-" } }
        val gateStr = kodeGateAktif.ifBlank { keluarStore.ambilKodeGate(idTiket).ifBlank { "-" } }
        val infoBayar = when (detailBayar.metode.name.uppercase(Locale.ROOT)) {
            "QRIS" -> "Bayar   : QRIS (Ref: ${detailBayar.nomorReferensiQris.ifBlank { "-" }})"
            "UANG_ELEKTRONIK", "E_MONEY", "EMONEY", "KARTU", "CARD" ->
                "Bayar   : ${detailBayar.metode.name}\nKartu   : ${detailBayar.nomorKartu.ifBlank { "-" }}\nSaldo   : Rp ${rupiahFmt.format(detailBayar.saldoAwal)} -> Rp ${rupiahFmt.format(detailBayar.saldoTersisa)}"
            else -> "Bayar   : ${detailBayar.metode.name}\nTunai   : Rp ${rupiahFmt.format(uangDiterima)}\nKembali : Rp ${rupiahFmt.format(kembalian)}"
        }
        return """
            === STRUK PARKIR KELUAR ===
            Lokasi  : $lokasiStr
            Gate    : $gateStr
            Plat    : ${hasil.tiket.platNomor}
            Jenis   : ${hasil.tiket.jenisKendaraan}
            Masuk   : ${if (hasil.tiket.waktuMasuk > 0L) dateFormat.format(Date(hasil.tiket.waktuMasuk)) else "-"}
            Keluar  : ${if (hasil.waktuKeluar > 0L) dateFormat.format(Date(hasil.waktuKeluar)) else "-"}
            Durasi  : ${hasil.durasiJam} Jam
            Total   : Rp ${rupiahFmt.format(hasil.totalBiaya)}
            $infoBayar
            ===========================
        """.trimIndent()
    }

    override fun onDestroy() {
        val listener = transaksiListener
        val ref = transaksiRef
        if (listener != null && ref != null) keluarParkirManager.lepasListenerTransaksi(ref, listener)
        transaksiListener = null
        transaksiRef = null
        bersihkanBitmapFotoPlatKeluar()
        bitmapLogoPreviewTerakhir = null
        d1ApiClient.shutdown()
        printerManager.tutupExecutor()
        tarifStore.tutupExecutor()
        keluarStore.shutdown()
        super.onDestroy()
    }
}
