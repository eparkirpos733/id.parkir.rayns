package id.eparkir.rayns.masuk

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Base64
import android.widget.ArrayAdapter
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import id.eparkir.rayns.MainActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.databinding.ActivityMasukParkirBinding
import id.eparkir.rayns.masuk.config.MasukFirebaseStore
import id.eparkir.rayns.masuk.controller.MasukParkirController
import id.eparkir.rayns.masuk.model.TransaksiMasukItem
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.printer.PrinterBottomSheetDialog
import id.eparkir.rayns.printer.PrinterManager
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.storage.FotoType
import id.eparkir.rayns.tarif.config.TarifFirebaseStore
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import id.eparkir.rayns.template.TemplateStrukStore
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class MasukParkirActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMasukParkirBinding
    private lateinit var headerController: PosHeaderController
    private lateinit var controller: MasukParkirController
    private lateinit var tarifStore: TarifFirebaseStore
    private lateinit var templateStore: TemplateStrukStore
    private lateinit var printerStore: PrinterConfigStore
    private lateinit var printerManager: PrinterManager
    private lateinit var cameraExecutor: ExecutorService
    private val barcodeScanner by lazy { BarcodeScanning.getClient() }

    private var imageCapture: ImageCapture? = null
    private var modeScanBarcodeAktif = false
    private var fotoJpegBytesTersimpan: ByteArray? = null
    private var fotoUrlTersimpan: String = ""
    private var transaksiTerakhir: TransaksiMasukItem? = null

    private var aturanTarifAktif = AturanTarifParkir()
    private var kodeGateAktif: String = ""
    private var namaLokasiAktif: String = ""
    private var alamatLokasiAktif: String = ""

    private var tiketPolling: MasukFirebaseStore.PollingHandle? = null

    private var pendingTeksUntukCetak: String? = null
    private var pendingBarcodeUntukCetak: Bitmap? = null
    private var pendingPlatUntukCetak: String = ""
    private var pendingIdUntukCetak: String = ""

    private val kalenderMasuk: Calendar = Calendar.getInstance()
    private val formatTanggal = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    private val formatJam = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            if (binding.rbWaktuOtomatis.isChecked) {
                kalenderMasuk.timeInMillis = System.currentTimeMillis()
                perbaruiTampilanWaktu()
                perbaruiPreviewStruk()
            }
            clockHandler.postDelayed(this, 1000L)
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            mulaiKameraPreview()
        } else {
            binding.tvStatusMasuk.text = "Status: Izin kamera ditolak."
        }
    }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        val teks = pendingTeksUntukCetak
        val barcodeBmp = pendingBarcodeUntukCetak
        val plat = pendingPlatUntukCetak
        val idTransaksi = pendingIdUntukCetak

        pendingTeksUntukCetak = null
        pendingBarcodeUntukCetak = null
        pendingPlatUntukCetak = ""
        pendingIdUntukCetak = ""

        if (granted && teks != null) {
            jalankanCetakBluetooth(teks, barcodeBmp, plat, idTransaksi)
        } else if (teks != null) {
            binding.tvStatusMasuk.text = "Status: Izin Bluetooth belum diberikan."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMasukParkirBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tarifStore = TarifFirebaseStore(this)
        controller = MasukParkirController(this)
        templateStore = TemplateStrukStore(this)
        printerStore = PrinterConfigStore(this)
        printerManager = PrinterManager(this)
        cameraExecutor = Executors.newSingleThreadExecutor()

        muatLokasiFallbackDariTemplate()
        setupHeader()
        setupPilihanFormatBarcode()
        setupWaktuMasuk()
        setupListenerPreviewStruk()
        setupKameraDanBarcode()
        setupTombolAksi()

        muatLokasiDanTarif()
        mulaiAmatiKendaraanAktif()
        perbaruiPreviewStruk()
    }

    private fun muatLokasiFallbackDariTemplate() {
        val aktif = templateStore.ambilTemplateAktif()
        val custom = templateStore.ambilCustomTemplate(aktif)
        val lokasiCustom = custom.labelLokasi.trim()
        kodeGateAktif = custom.kodeGate.trim().ifBlank { aktif.kodeGateDefault.trim() }
        namaLokasiAktif = if (lokasiCustom.isNotBlank() && !lokasiCustom.equals("Lokasi", ignoreCase = true)) {
            lokasiCustom
        } else {
            ""
        }
        alamatLokasiAktif = custom.alamatGedung.trim()
    }

    private fun setupHeader() {
        val subjudul = namaLokasiAktif.ifBlank { "Catat masuk, foto & cetak" }
        val badge = kodeGateAktif.trim().ifBlank { "CHECK-IN" }
        headerController = PosHeaderController(binding.layoutHeaderPos.root).apply {
            bind(
                title = "Gate Masuk (Check-In)",
                subtitle = subjudul,
                badgeText = badge,
                isBackNavigation = true,
                onNavClick = { finish() }
            )
        }
    }

    private fun perbaruiHeaderLokasi() {
        val subjudul = if (namaLokasiAktif.isNotBlank()) {
            namaLokasiAktif
        } else {
            "Catat masuk, foto & cetak"
        }
        val badge = kodeGateAktif.trim().ifBlank { "CHECK-IN" }
        headerController.updateSubtitle(subjudul)
        headerController.updateBadge(badge)
    }

    private fun setupPilihanFormatBarcode() {
        val daftarFormat = listOf("QR_CODE", "CODE_128", "CODE_39", "EAN_13")
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarFormat)
        binding.actvFormatBarcode.setAdapter(adapter)
        binding.actvFormatBarcode.setText("", false)

        binding.actvFormatBarcode.setOnItemClickListener { _, _, _, _ ->
            perbaruiPreviewBarcode()
            perbaruiPreviewStruk()
        }

        binding.etKodeBarcode.doAfterTextChanged {
            perbaruiPreviewBarcode()
            perbaruiPreviewStruk()
        }

        binding.btnGenerateBarcode.setOnClickListener {
            val plat = binding.etPlatMasuk.text?.toString().orEmpty()
            val aktif = templateStore.ambilTemplateAktif()
            val custom = templateStore.ambilCustomTemplate(aktif)
            val kodeBaru = if (custom.prefixTiket.isNotBlank() || custom.modeGenerateTiket.isNotBlank()) {
                templateStore.generateKodeTiket(
                    prefixRaw = custom.prefixTiket.ifBlank { kodeGateAktif },
                    modeRaw = custom.modeGenerateTiket
                )
            } else {
                val kodeLokasi = namaLokasiAktif
                    .split(" ")
                    .filter { it.isNotBlank() }
                    .joinToString("") { it.first().toString() }
                controller.buatKodeTiketDariInput(
                    platNomor = plat,
                    kodeLokasi = kodeLokasi,
                    kodeGate = kodeGateAktif
                )
            }
            binding.etKodeBarcode.setText(kodeBaru)
            perbaruiPreviewBarcode()
            perbaruiPreviewStruk()
            binding.tvStatusMasuk.text = "Status: Kode barcode dibuat ($kodeBaru)"
        }
    }

    private fun perbaruiPreviewBarcode() {
        val isi = binding.etKodeBarcode.text?.toString().orEmpty()
        val format = binding.actvFormatBarcode.text?.toString().orEmpty()
        val bmp = controller.renderBitmapBarcode(isi, format)
        binding.ivPreviewBarcode.setImageBitmap(bmp)
    }

    private fun setupWaktuMasuk() {
        perbaruiTampilanWaktu()
        clockHandler.post(clockRunnable)

        binding.rgModeWaktuMasuk.setOnCheckedChangeListener { _, checkedId ->
            val manual = checkedId == binding.rbWaktuManual.id
            if (!manual) {
                kalenderMasuk.timeInMillis = System.currentTimeMillis()
                perbaruiTampilanWaktu()
                perbaruiPreviewStruk()
                binding.tvStatusMasuk.text = "Status: Mode waktu otomatis aktif"
            } else {
                binding.tvStatusMasuk.text = "Status: Ketuk kolom tanggal atau jam untuk memilih waktu manual"
            }
        }

        binding.etTanggalMasuk.setOnClickListener {
            if (!binding.rbWaktuManual.isChecked) {
                binding.rbWaktuManual.isChecked = true
            }
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    kalenderMasuk.set(Calendar.YEAR, year)
                    kalenderMasuk.set(Calendar.MONTH, month)
                    kalenderMasuk.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    perbaruiTampilanWaktu()
                    perbaruiPreviewStruk()
                },
                kalenderMasuk.get(Calendar.YEAR),
                kalenderMasuk.get(Calendar.MONTH),
                kalenderMasuk.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        binding.etJamMasuk.setOnClickListener {
            if (!binding.rbWaktuManual.isChecked) {
                binding.rbWaktuManual.isChecked = true
            }
            TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    kalenderMasuk.set(Calendar.HOUR_OF_DAY, hourOfDay)
                    kalenderMasuk.set(Calendar.MINUTE, minute)
                    kalenderMasuk.set(Calendar.SECOND, 0)
                    perbaruiTampilanWaktu()
                    perbaruiPreviewStruk()
                },
                kalenderMasuk.get(Calendar.HOUR_OF_DAY),
                kalenderMasuk.get(Calendar.MINUTE),
                true
            ).show()
        }
    }

    private fun perbaruiTampilanWaktu() {
        binding.etTanggalMasuk.setText(formatTanggal.format(kalenderMasuk.time))
        binding.etJamMasuk.setText(formatJam.format(kalenderMasuk.time))
    }

    private fun setupListenerPreviewStruk() {
        binding.etPlatMasuk.doAfterTextChanged { perbaruiPreviewStruk() }
        binding.rgJenisMasuk.setOnCheckedChangeListener { _, _ -> perbaruiPreviewStruk() }
    }

    private fun susunTeksStrukMasuk(
        plat: String,
        jenis: String,
        waktu: String,
        kodeBar: String,
        formatBar: String
    ): String {
        val rupiah = NumberFormat.getNumberInstance(Locale("id", "ID"))
        return buildString {
            appendLine("=== STRUK TIKET PARKIR MASUK ===")
            if (namaLokasiAktif.isNotBlank()) appendLine("Lokasi  : $namaLokasiAktif")
            if (kodeGateAktif.isNotBlank()) appendLine("Gate    : $kodeGateAktif")
            if (alamatLokasiAktif.isNotBlank()) appendLine("Alamat  : $alamatLokasiAktif")
            appendLine("--------------------------------")
            appendLine("Plat    : ${plat.ifBlank { "-" }}")
            appendLine("Jenis   : ${jenis.ifBlank { "-" }}")
            appendLine("Masuk   : ${waktu.ifBlank { "-" }}")
            if (kodeBar.isNotBlank()) {
                val labelFmt = if (formatBar.isNotBlank()) " ($formatBar)" else ""
                appendLine("Barcode$labelFmt: $kodeBar")
            }
            appendLine("Status  : PARKIR MASUK")
            if (aturanTarifAktif.catatanTiketHilang.isNotBlank()) {
                appendLine("--------------------------------")
                appendLine(aturanTarifAktif.catatanTiketHilang)
            }
            if (aturanTarifAktif.dendaTiketHilang > 0L) {
                appendLine("Denda Tiket Hilang: Rp ${rupiah.format(aturanTarifAktif.dendaTiketHilang)}")
            }
            append("================================")
        }
    }

    private fun perbaruiPreviewStruk() {
        val platInput = binding.etPlatMasuk.text?.toString()?.trim()?.uppercase().orEmpty()
        val jenisInput = ambilJenisTerpilih()
        val waktuInput = "${binding.etTanggalMasuk.text} ${binding.etJamMasuk.text}".trim()
        val kodeInput = binding.etKodeBarcode.text?.toString()?.trim()?.uppercase().orEmpty()
        val formatInput = binding.actvFormatBarcode.text?.toString()?.trim()?.uppercase().orEmpty()

        val teksPreview = if (platInput.isNotBlank() || kodeInput.isNotBlank()) {
            susunTeksStrukMasuk(platInput, jenisInput, waktuInput, kodeInput, formatInput)
        } else {
            val terakhir = transaksiTerakhir
            if (terakhir != null) {
                susunTeksStrukMasuk(
                    plat = terakhir.platNomor,
                    jenis = terakhir.jenisKendaraan,
                    waktu = terakhir.waktuMasuk,
                    kodeBar = terakhir.kodeBarcode,
                    formatBar = terakhir.formatBarcode
                )
            } else {
                susunTeksStrukMasuk("", "", waktuInput, "", "")
            }
        }

        binding.tvPreviewStrukMasuk.text = teksPreview
    }

    private fun setupKameraDanBarcode() {
        binding.btnBukaKameraMasuk.setOnClickListener {
            modeScanBarcodeAktif = false
            cekIzinDanBukaKamera()
        }

        binding.btnScanBarcodeMasuk.setOnClickListener {
            modeScanBarcodeAktif = true
            cekIzinDanBukaKamera()
            binding.tvStatusMasuk.text = "Status: Arahkan kamera ke barcode/QR untuk memindai..."
        }

        binding.btnAmbilFotoMasuk.setOnClickListener {
            ambilFotoDariCameraX()
        }
    }

    private fun cekIzinDanBukaKamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            mulaiKameraPreview()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun mulaiKameraPreview() {
        binding.ivFotoKendaraanMasuk.visibility = android.view.View.GONE
        binding.previewViewKameraMasuk.visibility = android.view.View.VISIBLE
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            if (isFinishing || isDestroyed) return@addListener
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(binding.previewViewKameraMasuk.surfaceProvider)
            }

            imageCapture = ImageCapture.Builder()
                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                .build()

            val imageAnalyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { analysis ->
                    analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                        if (modeScanBarcodeAktif) {
                            prosesFrameBarcode(imageProxy)
                        } else {
                            imageProxy.close()
                        }
                    }
                }

            try {
                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    imageCapture,
                    imageAnalyzer
                )
                if (!modeScanBarcodeAktif) {
                    binding.tvStatusMasuk.text = "Status: Kamera aktif. Tekan 'Ambil Foto'."
                }
            } catch (e: Exception) {
                binding.tvStatusMasuk.text = "Status: Gagal membuka kamera - ${e.localizedMessage}"
            }
        }, ContextCompat.getMainExecutor(this))
    }

    @androidx.annotation.OptIn(androidx.camera.core.ExperimentalGetImage::class)
    private fun prosesFrameBarcode(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image
        if (mediaImage == null) {
            imageProxy.close()
            return
        }
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        barcodeScanner.process(image)
            .addOnSuccessListener { barcodes ->
                val hasil = barcodes.firstOrNull()?.rawValue
                if (!hasil.isNullOrBlank() && modeScanBarcodeAktif) {
                    modeScanBarcodeAktif = false
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.etKodeBarcode.setText(hasil)
                        perbaruiPreviewBarcode()
                        perbaruiPreviewStruk()
                        binding.previewViewKameraMasuk.visibility = android.view.View.GONE
                        binding.tvStatusMasuk.text = "Status: Barcode terbaca ($hasil)"
                    }
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun ambilFotoDariCameraX() {
        val capture = imageCapture
        if (capture == null || binding.previewViewKameraMasuk.visibility != android.view.View.VISIBLE) {
            modeScanBarcodeAktif = false
            cekIzinDanBukaKamera()
            return
        }

        capture.takePicture(
            ContextCompat.getMainExecutor(this),
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap = image.toBitmap()
                    image.close()

                    fotoJpegBytesTersimpan = controller.bitmapKeJpegBytesTerkompresi(bitmap)
                    fotoUrlTersimpan = ""
                    binding.ivFotoKendaraanMasuk.setImageBitmap(bitmap)
                    binding.ivFotoKendaraanMasuk.visibility = android.view.View.VISIBLE
                    binding.previewViewKameraMasuk.visibility = android.view.View.GONE
                    binding.tvStatusMasuk.text = "Status: Foto kendaraan berhasil diambil"
                }

                override fun onError(exception: ImageCaptureException) {
                    binding.tvStatusMasuk.text =
                        "Status: Gagal mengambil foto - ${exception.localizedMessage}"
                }
            }
        )
    }

    private fun setupTombolAksi() {
        binding.btnKirimMasuk.setOnClickListener {
            kirimDataMasuk()
        }

        binding.btnCetakStrukGateMasuk.setOnClickListener {
            cetakStrukDariGateMasuk()
        }

        binding.btnCetakStrukGateMasuk.setOnLongClickListener {
            bukaBottomSheetPrinterGateMasuk()
            true
        }

        binding.btnKembaliDashboard.setOnClickListener {
            val intent = Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            }
            startActivity(intent)
            finish()
        }
    }

    private fun bukaBottomSheetPrinterGateMasuk() {
        val platInput = binding.etPlatMasuk.text?.toString()?.trim()?.uppercase().orEmpty()
        val jenisInput = ambilJenisTerpilih()
        val platCetak = platInput.ifBlank { transaksiTerakhir?.platNomor.orEmpty() }
        val jenisCetak = jenisInput.ifBlank { transaksiTerakhir?.jenisKendaraan.orEmpty() }
        val waktuCetak = "${binding.etTanggalMasuk.text} ${binding.etJamMasuk.text}".trim()
        val kodeBarCetak = binding.etKodeBarcode.text?.toString()?.trim()?.uppercase().orEmpty()
            .ifBlank { transaksiTerakhir?.kodeBarcode.orEmpty() }
        val formatBarCetak = binding.actvFormatBarcode.text?.toString()?.trim()?.uppercase().orEmpty()
            .ifBlank { transaksiTerakhir?.formatBarcode.orEmpty() }
        val teksStruk = susunTeksStrukMasuk(platCetak, jenisCetak, waktuCetak, kodeBarCetak, formatBarCetak)

        PrinterBottomSheetDialog(
            teksStruk = teksStruk,
            labelKonteks = "Gate Masuk",
            onHasilCetak = { pesan ->
                binding.tvStatusMasuk.text = "Status: $pesan"
            }
        ).show(supportFragmentManager, "printer_sheet_masuk")
    }

    private fun ambilJenisTerpilih(): String = when (binding.rgJenisMasuk.checkedRadioButtonId) {
        binding.rbMobilMasuk.id -> "Mobil"
        binding.rbMotorMasuk.id -> "Motor"
        else -> ""
    }

    private fun unggahFotoKeServer(
        platBersih: String,
        jpegBytes: ByteArray,
        onSelesai: (urlFoto: String, errorUpload: String) -> Unit
    ) {
        Thread {
            try {
                val platAman = platBersih.replace("[^A-Za-z0-9]".toRegex(), "").ifBlank { "KEND" }
                val stempel = SimpleDateFormat("yyMMdd_HHmmss", Locale.getDefault()).format(Date())
                val acak = UUID.randomUUID().toString().take(6)
                val namaFile = "masuk_${platAman}_${stempel}_$acak.jpg"

                val hasil = FotoStorageClient.uploadBytes(
                    bytes = jpegBytes,
                    type = FotoType.MASUK,
                    fileName = namaFile,
                    mimeType = "image/jpeg"
                )
                val finalUrl = if (hasil.ok && hasil.url.startsWith("http", ignoreCase = true)) {
                    hasil.url.trim()
                } else {
                    ""
                }
                val pesanError = if (finalUrl.isBlank()) {
                    hasil.error.ifBlank { "Upload gagal" }
                } else {
                    ""
                }
                onSelesai(finalUrl, pesanError)
            } catch (e: Exception) {
                onSelesai("", e.localizedMessage ?: "Gagal upload")
            }
        }.start()
    }

    private fun kirimDataMasuk() {
        val plat = binding.etPlatMasuk.text?.toString().orEmpty()
        val jenis = ambilJenisTerpilih()
        val tanggal = binding.etTanggalMasuk.text?.toString().orEmpty()
        val jam = binding.etJamMasuk.text?.toString().orEmpty()
        val kodeBarcode = binding.etKodeBarcode.text?.toString().orEmpty()
        val formatBarcode = binding.actvFormatBarcode.text?.toString().orEmpty()

        binding.btnKirimMasuk.isEnabled = false
        binding.tvStatusMasuk.text = "Status: Menyimpan data ke Cloudflare D1..."

        val bytesFoto = fotoJpegBytesTersimpan
        val platBersih = plat.trim().uppercase()

        val lanjutSimpanTransaksi = { urlFoto: String, fallbackBase64: String ->
            fotoUrlTersimpan = urlFoto
            controller.simpanKendaraanMasuk(
                platNomor = plat,
                jenisKendaraan = jenis,
                tanggalMasuk = tanggal,
                jamMasuk = jam,
                waktuMasukMillis = kalenderMasuk.timeInMillis,
                kodeBarcode = kodeBarcode,
                formatBarcode = formatBarcode,
                fotoKendaraanUrl = urlFoto,
                fotoKendaraanBase64 = fallbackBase64,
                kodeGate = kodeGateAktif,
                namaLokasi = namaLokasiAktif,
                alamatLokasi = alamatLokasiAktif,
                aturanTarif = aturanTarifAktif,
                onSukses = { item ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.btnKirimMasuk.isEnabled = true
                        transaksiTerakhir = item
                        resetFormUntukKendaraanBerikutnya()
                        perbaruiPreviewStruk()
                        setResult(RESULT_OK)
                        val intent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        startActivity(intent)
                        finish()
                    }
                },
                onGagal = { pesan ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.btnKirimMasuk.isEnabled = true
                        binding.tvStatusMasuk.text = "Status: $pesan"
                    }
                }
            )
        }

        if (bytesFoto != null && bytesFoto.isNotEmpty() && platBersih.isNotEmpty()) {
            binding.tvStatusMasuk.text = "Status: Mengunggah foto kendaraan..."
            unggahFotoKeServer(
                platBersih = platBersih,
                jpegBytes = bytesFoto,
                onSelesai = { urlFoto, errorUpload ->
                    val fallbackB64 = if (urlFoto.isBlank()) {
                        Base64.encodeToString(bytesFoto, Base64.NO_WRAP)
                    } else {
                        ""
                    }
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.tvStatusMasuk.text = if (urlFoto.isNotBlank()) {
                            "Status: Menyimpan data ke Cloudflare D1..."
                        } else {
                            "Status: Upload gagal ($errorUpload), menyimpan fallback..."
                        }
                        lanjutSimpanTransaksi(urlFoto, fallbackB64)
                    }
                }
            )
        } else {
            lanjutSimpanTransaksi("", "")
        }
    }

    private fun resetFormUntukKendaraanBerikutnya() {
        binding.etPlatMasuk.text?.clear()
        binding.rgJenisMasuk.clearCheck()
        binding.etKodeBarcode.text?.clear()
        binding.actvFormatBarcode.setText("", false)
        binding.ivPreviewBarcode.setImageDrawable(null)
        fotoJpegBytesTersimpan = null
        fotoUrlTersimpan = ""
        binding.ivFotoKendaraanMasuk.setImageDrawable(null)
        binding.ivFotoKendaraanMasuk.visibility = android.view.View.VISIBLE
        binding.rbWaktuOtomatis.isChecked = true
        kalenderMasuk.timeInMillis = System.currentTimeMillis()
        perbaruiTampilanWaktu()
    }

    private fun cetakStrukDariGateMasuk() {
        val platInput = binding.etPlatMasuk.text?.toString()?.trim()?.uppercase().orEmpty()
        val jenisInput = ambilJenisTerpilih()

        val platCetak = platInput.ifBlank { transaksiTerakhir?.platNomor.orEmpty() }
        val jenisCetak = jenisInput.ifBlank { transaksiTerakhir?.jenisKendaraan.orEmpty() }

        if (platCetak.isBlank() || jenisCetak.isBlank()) {
            binding.tvStatusMasuk.text =
                "Status: Lengkapi plat nomor & jenis kendaraan atau kirim transaksi terlebih dahulu."
            return
        }

        val waktuCetak = if (platInput.isNotBlank() || binding.etKodeBarcode.text?.isNotBlank() == true) {
            "${binding.etTanggalMasuk.text} ${binding.etJamMasuk.text}".trim()
        } else {
            transaksiTerakhir?.waktuMasuk.orEmpty()
        }

        val kodeBarCetak = binding.etKodeBarcode.text?.toString()?.trim()?.uppercase().orEmpty()
            .ifBlank { transaksiTerakhir?.kodeBarcode.orEmpty() }
        val formatBarCetak = binding.actvFormatBarcode.text?.toString()?.trim()?.uppercase().orEmpty()
            .ifBlank { transaksiTerakhir?.formatBarcode.orEmpty() }

        val teksStruk = susunTeksStrukMasuk(
            plat = platCetak,
            jenis = jenisCetak,
            waktu = waktuCetak,
            kodeBar = kodeBarCetak,
            formatBar = formatBarCetak
        )
        binding.tvPreviewStrukMasuk.text = teksStruk

        val barcodeBitmap = if (kodeBarCetak.isNotBlank()) {
            controller.renderBitmapBarcode(kodeBarCetak, formatBarCetak)
        } else {
            null
        }

        val idTransaksi = if (platInput.isBlank() && jenisInput.isBlank()) {
            transaksiTerakhir?.id.orEmpty()
        } else {
            ""
        }

        binding.tvStatusMasuk.text = "Status: Mengirim struk $platCetak ke printer..."

        val cfg = printerStore.muat()
        val pakaiBt = binding.rbBluetoothMasuk.isChecked ||
            cfg.metodeKoneksi.contains("bluetooth", ignoreCase = true)

        if (pakaiBt) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val needed = listOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                ).filter { perm ->
                    ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED
                }
                if (needed.isNotEmpty()) {
                    pendingTeksUntukCetak = teksStruk
                    pendingBarcodeUntukCetak = barcodeBitmap
                    pendingPlatUntukCetak = platCetak
                    pendingIdUntukCetak = idTransaksi
                    bluetoothPermissionLauncher.launch(needed.toTypedArray())
                    return
                }
            }
            jalankanCetakBluetooth(teksStruk, barcodeBitmap, platCetak, idTransaksi)
        } else {
            val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58
            printerManager.cetakTeksMentahViaUsb(
                teksStruk = teksStruk,
                barcodeBitmap = barcodeBitmap,
                lebarKertasMm = lebarMm,
                onSukses = { namaPrinter ->
                    if (idTransaksi.isNotBlank()) {
                        controller.tandaiStrukTercetak(idTransaksi)
                    }
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.tvStatusMasuk.text =
                            "Status: Struk $platCetak tercetak ke USB ($namaPrinter)"
                    }
                },
                onGagal = { pesan ->
                    runOnUiThread {
                        if (isFinishing || isDestroyed) return@runOnUiThread
                        binding.tvStatusMasuk.text =
                            "Status: Cetak USB gagal - $pesan"
                    }
                }
            )
        }
    }

    private fun jalankanCetakBluetooth(
        teksStruk: String,
        barcodeBitmap: Bitmap?,
        platCetak: String,
        idTransaksi: String
    ) {
        val cfg = printerStore.muat()
        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
        val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58

        printerManager.cetakTeksMentahViaBluetooth(
            teksStruk = teksStruk,
            barcodeBitmap = barcodeBitmap,
            namaPerangkatTujuan = target,
            lebarKertasMm = lebarMm,
            onSukses = { namaPrinter ->
                if (idTransaksi.isNotBlank()) {
                    controller.tandaiStrukTercetak(idTransaksi)
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusMasuk.text =
                        "Status: Struk $platCetak tercetak ke BT ($namaPrinter)"
                }
            },
            onGagal = { pesan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusMasuk.text =
                        "Status: Cetak BT gagal - $pesan"
                }
            }
        )
    }

    private fun muatLokasiDanTarif() {
        controller.muatLokasiAktif(this) { kode, nama, alamat ->
            if (kode.isNotBlank()) kodeGateAktif = kode
            if (nama.isNotBlank()) namaLokasiAktif = nama
            if (alamat.isNotBlank()) alamatLokasiAktif = alamat
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                perbaruiHeaderLokasi()
                perbaruiPreviewStruk()
                if (kodeGateAktif.isBlank() || namaLokasiAktif.isBlank()) {
                    binding.tvStatusMasuk.text =
                        "Status: Lokasi/gate aktif belum diatur."
                }
            }
        }
        tarifStore.muat(
            onSukses = { aturan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    aturanTarifAktif = aturan
                    perbaruiPreviewStruk()
                }
            },
            onGagal = { }
        )
    }

    private fun mulaiAmatiKendaraanAktif() {
        if (tiketPolling != null) return
        tiketPolling = controller.mulaiPollingKendaraanMasukAktif(
            onUpdate = { daftar ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvDaftarMasukAktif.text = if (daftar.isEmpty()) {
                        "Tiket Masuk Aktif: (0)"
                    } else {
                        val baris = daftar.take(10).joinToString("\n") { item ->
                            "- ${item.platNomor} (${item.jenisKendaraan}) • ${item.waktuMasuk}"
                        }
                        "Tiket Masuk Aktif (${daftar.size}):\n$baris"
                    }
                }
            },
            onError = { pesan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusMasuk.text = "Status: Error database - $pesan"
                }
            }
        )
    }

    override fun onDestroy() {
        clockHandler.removeCallbacks(clockRunnable)
        tiketPolling?.stop()
        tiketPolling = null
        printerManager.tutupExecutor()
        tarifStore.tutupExecutor()
        barcodeScanner.close()
        cameraExecutor.shutdown()
        super.onDestroy()
    }
}
