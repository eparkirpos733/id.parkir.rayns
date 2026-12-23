package id.eparkir.rayns.masuk

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.eparkir.rayns.databinding.ActivityDetailKendaraanMasukBinding
import id.eparkir.rayns.masuk.controller.MasukParkirController
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.printer.PrinterBottomSheetDialog
import id.eparkir.rayns.printer.PrinterManager
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.tarif.config.TarifFirebaseStore
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import java.io.File
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class DetailKendaraanMasukActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDetailKendaraanMasukBinding
    private lateinit var controller: MasukParkirController
    private lateinit var printerStore: PrinterConfigStore
    private lateinit var printerManager: PrinterManager
    private lateinit var tarifStore: TarifFirebaseStore
    private var aturanTarifAktif = AturanTarifParkir()

    private var transaksiId: String = ""
    private var platNomor: String = ""
    private var jenisKendaraan: String = ""
    private var waktuMasuk: String = ""
    private var waktuMasukMillis: Long = 0L
    private var kodeBarcode: String = ""
    private var formatBarcode: String = ""
    private var fotoKendaraanUrl: String = ""
    private var fotoKendaraanBase64: String = ""
    private var kodeGate: String = ""
    private var namaLokasi: String = ""
    private var alamatLokasi: String = ""

    private val kalenderMasuk: Calendar = Calendar.getInstance()
    private val formatTanggal = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    private val formatJam = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
    private val formatGabungan = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())

    private var pendingTeksCetak: String? = null
    private var pendingBarcodeBmp: Bitmap? = null
    private var pendingPlatCetak: String = ""

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED
        val teks = pendingTeksCetak
        val bmp = pendingBarcodeBmp
        val plat = pendingPlatCetak

        pendingTeksCetak = null
        pendingBarcodeBmp = null
        pendingPlatCetak = ""

        if (granted && teks != null) {
            jalankanCetakBluetooth(teks, bmp, plat)
        } else if (teks != null) {
            binding.tvStatusDetailMasuk.text = "Status: Izin Bluetooth belum diberikan."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailKendaraanMasukBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tarifStore = TarifFirebaseStore(this)
        controller = MasukParkirController(this)
        printerStore = PrinterConfigStore(this)
        printerManager = PrinterManager(this)

        binding.topAppBarDetailMasuk.setNavigationOnClickListener {
            finish()
        }

        transaksiId = intent.getStringExtra("TRANSAKSI_ID").orEmpty()
        platNomor = intent.getStringExtra("PLAT_NOMOR").orEmpty()
        jenisKendaraan = intent.getStringExtra("JENIS_KENDARAAN").orEmpty()
        waktuMasuk = intent.getStringExtra("WAKTU_MASUK").orEmpty()
        kodeBarcode = intent.getStringExtra("KODE_BARCODE").orEmpty()
        formatBarcode = intent.getStringExtra("FORMAT_BARCODE").orEmpty()
        fotoKendaraanUrl = intent.getStringExtra("FOTO_KENDARAAN_URL").orEmpty()
        fotoKendaraanBase64 = intent.getStringExtra("FOTO_KENDARAAN_BASE64").orEmpty()
        kodeGate = intent.getStringExtra("KODE_GATE").orEmpty()
        namaLokasi = intent.getStringExtra("NAMA_LOKASI").orEmpty()
        alamatLokasi = intent.getStringExtra("ALAMAT_LOKASI").orEmpty()

        binding.etPlatDetail.setText(platNomor)
        when {
            jenisKendaraan.equals("Mobil", ignoreCase = true) -> binding.rbMobilDetail.isChecked = true
            jenisKendaraan.equals("Motor", ignoreCase = true) -> binding.rbMotorDetail.isChecked = true
            else -> binding.rgJenisDetail.clearCheck()
        }

        sinkronkanKalenderDariString(waktuMasuk, 0L)
        perbaruiFieldWaktuEdit()
        perbaruiInfoTampilan()
        tampilkanFotoKendaraan(fotoKendaraanUrl, fotoKendaraanBase64)
        setupPickerWaktuEdit()
        muatDetailDariServer()
        muatAturanTarif()
        setupTombolAksi()
    }

    private fun sinkronkanKalenderDariString(waktuStr: String, millisDb: Long) {
        if (millisDb > 0L) {
            kalenderMasuk.timeInMillis = millisDb
            waktuMasukMillis = millisDb
            if (waktuStr.isBlank()) {
                waktuMasuk = formatGabungan.format(kalenderMasuk.time)
            }
            return
        }

        if (waktuStr.isNotBlank()) {
            val polaCoba = listOf(
                SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()),
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            )
            for (fmt in polaCoba) {
                try {
                    val parsed = fmt.parse(waktuStr.trim())
                    if (parsed != null) {
                        kalenderMasuk.time = parsed
                        waktuMasukMillis = kalenderMasuk.timeInMillis
                        return
                    }
                } catch (_: Exception) {
                }
            }
        }
        waktuMasukMillis = kalenderMasuk.timeInMillis
    }

    private fun perbaruiFieldWaktuEdit() {
        binding.etTanggalMasukDetail.setText(formatTanggal.format(kalenderMasuk.time))
        binding.etJamMasukDetail.setText(formatJam.format(kalenderMasuk.time))
    }

    private fun setupPickerWaktuEdit() {
        binding.etTanggalMasukDetail.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    kalenderMasuk.set(Calendar.YEAR, year)
                    kalenderMasuk.set(Calendar.MONTH, month)
                    kalenderMasuk.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    waktuMasukMillis = kalenderMasuk.timeInMillis
                    perbaruiFieldWaktuEdit()
                },
                kalenderMasuk.get(Calendar.YEAR),
                kalenderMasuk.get(Calendar.MONTH),
                kalenderMasuk.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        binding.etJamMasukDetail.setOnClickListener {
            TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    kalenderMasuk.set(Calendar.HOUR_OF_DAY, hourOfDay)
                    kalenderMasuk.set(Calendar.MINUTE, minute)
                    kalenderMasuk.set(Calendar.SECOND, 0)
                    waktuMasukMillis = kalenderMasuk.timeInMillis
                    perbaruiFieldWaktuEdit()
                },
                kalenderMasuk.get(Calendar.HOUR_OF_DAY),
                kalenderMasuk.get(Calendar.MINUTE),
                true
            ).show()
        }
    }

    private fun fileCacheFotoMasuk(): File {
        val key = transaksiId.ifBlank { fotoKendaraanUrl.hashCode().toString() }
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
        return File(cacheDir, "foto_masuk_$key.jpg")
    }

    private fun muatBitmapDariUrl(urlFoto: String): Bitmap? {
        if (urlFoto.isBlank()) return null
        val cacheFile = fileCacheFotoMasuk()
        return try {
            val ok = FotoStorageClient.downloadKeFile(urlFoto, cacheFile)
            if (ok && cacheFile.exists()) {
                BitmapFactory.decodeFile(cacheFile.absolutePath)
            } else if (cacheFile.exists()) {
                BitmapFactory.decodeFile(cacheFile.absolutePath)
            } else {
                null
            }
        } catch (_: Exception) {
            if (cacheFile.exists()) BitmapFactory.decodeFile(cacheFile.absolutePath) else null
        }
    }

    private fun tampilkanFotoKendaraan(urlFoto: String, fotoBase64: String) {
        val urlBersih = urlFoto.trim()
        if (urlBersih.startsWith("http://", ignoreCase = true) || urlBersih.startsWith("https://", ignoreCase = true)) {
            Thread {
                val bmpDariUrl = muatBitmapDariUrl(urlBersih)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (bmpDariUrl != null) {
                        binding.ivFotoKendaraanDetail.setImageBitmap(bmpDariUrl)
                    } else if (fotoBase64.isNotBlank()) {
                        controller.base64KeBitmap(fotoBase64)?.let {
                            binding.ivFotoKendaraanDetail.setImageBitmap(it)
                        }
                    } else {
                        binding.tvStatusDetailMasuk.text = "Status: Foto URL tidak dapat dimuat."
                    }
                }
            }.start()
            return
        }

        val bmpBase64 = controller.base64KeBitmap(fotoBase64)
        if (bmpBase64 != null) {
            binding.ivFotoKendaraanDetail.setImageBitmap(bmpBase64)
        } else {
            binding.tvStatusDetailMasuk.text = "Status: Foto kendaraan belum tersedia."
        }
    }

    private fun muatDetailDariServer() {
        if (transaksiId.isBlank()) return
        controller.muatDetailTransaksi(transaksiId) { item ->
            if (item == null || isFinishing || isDestroyed) return@muatDetailTransaksi

            if (item.platNomor.isNotBlank()) platNomor = item.platNomor
            if (item.jenisKendaraan.isNotBlank()) jenisKendaraan = item.jenisKendaraan
            if (item.waktuMasuk.isNotBlank()) waktuMasuk = item.waktuMasuk
            if (item.kodeBarcode.isNotBlank()) kodeBarcode = item.kodeBarcode
            if (item.formatBarcode.isNotBlank()) formatBarcode = item.formatBarcode
            if (item.fotoKendaraanUrl.isNotBlank()) fotoKendaraanUrl = item.fotoKendaraanUrl
            if (item.fotoKendaraanBase64.isNotBlank()) fotoKendaraanBase64 = item.fotoKendaraanBase64
            if (item.kodeGate.isNotBlank()) kodeGate = item.kodeGate
            if (item.namaLokasi.isNotBlank()) namaLokasi = item.namaLokasi
            if (item.alamatLokasi.isNotBlank()) alamatLokasi = item.alamatLokasi

            sinkronkanKalenderDariString(waktuMasuk, item.waktuMasukMillis)

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (platNomor.isNotBlank()) {
                    binding.etPlatDetail.setText(platNomor)
                }
                when {
                    jenisKendaraan.equals("Mobil", ignoreCase = true) -> binding.rbMobilDetail.isChecked = true
                    jenisKendaraan.equals("Motor", ignoreCase = true) -> binding.rbMotorDetail.isChecked = true
                }
                perbaruiFieldWaktuEdit()
                perbaruiInfoTampilan()
                tampilkanFotoKendaraan(fotoKendaraanUrl, fotoKendaraanBase64)
            }
        }
    }

    private fun muatAturanTarif() {
        tarifStore.muat(
            onSukses = { aturan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    aturanTarifAktif = aturan
                }
            },
            onGagal = { }
        )
    }

    private fun perbaruiInfoTampilan() {
        val labelLokasi = if (namaLokasi.isNotBlank() || kodeGate.isNotBlank()) {
            "Lokasi: ${namaLokasi.ifBlank { "-" }} (${kodeGate.ifBlank { "-" }})"
        } else {
            "Lokasi: Belum diatur"
        }
        binding.tvInfoLokasiDetail.text = labelLokasi
        binding.tvInfoWaktuMasuk.text = "Waktu Masuk: ${waktuMasuk.ifBlank { "-" }}"
        val labelFormat = if (formatBarcode.isNotBlank()) " ($formatBarcode)" else ""
        binding.tvInfoBarcodeDetail.text = "Barcode$labelFormat: ${kodeBarcode.ifBlank { "-" }}"
        binding.tvInfoStatusMasuk.text = "Alamat: ${alamatLokasi.ifBlank { "-" }} • Status: MASUK"

        if (kodeBarcode.isNotBlank()) {
            val barcodeBmp = controller.renderBitmapBarcode(kodeBarcode, formatBarcode)
            if (barcodeBmp != null) {
                binding.ivPreviewBarcodeDetail.setImageBitmap(barcodeBmp)
                binding.ivPreviewBarcodeDetail.visibility = android.view.View.VISIBLE
            } else {
                binding.ivPreviewBarcodeDetail.visibility = android.view.View.GONE
            }
        } else {
            binding.ivPreviewBarcodeDetail.visibility = android.view.View.GONE
        }
    }

    private fun setupTombolAksi() {
        binding.btnSimpanEditMasuk.setOnClickListener {
            simpanPerubahanMasuk()
        }

        binding.btnCetakStrukMasuk.setOnClickListener {
            cetakStrukKendaraanMasuk()
        }

        binding.btnCetakStrukMasuk.setOnLongClickListener {
            bukaBottomSheetPrinterDetailMasuk()
            true
        }

        binding.btnHapusKendaraanMasuk.setOnClickListener {
            konfirmasiHapusMasuk()
        }
    }

    private fun bukaBottomSheetPrinterDetailMasuk() {
        val platTerbaru = binding.etPlatDetail.text?.toString()?.trim()?.uppercase().orEmpty().ifBlank { platNomor }
        val jenisTerbaru = when (binding.rgJenisDetail.checkedRadioButtonId) {
            binding.rbMobilDetail.id -> "Mobil"
            binding.rbMotorDetail.id -> "Motor"
            else -> jenisKendaraan
        }
        val tglEdit = binding.etTanggalMasukDetail.text?.toString()?.trim().orEmpty()
        val jamEdit = binding.etJamMasukDetail.text?.toString()?.trim().orEmpty()
        val waktuCetak = if (tglEdit.isNotBlank() && jamEdit.isNotBlank()) "$tglEdit $jamEdit" else waktuMasuk
        val teksStruk = susunTeksStrukMasuk(platTerbaru, jenisTerbaru, waktuCetak, kodeBarcode, formatBarcode)

        PrinterBottomSheetDialog(
            teksStruk = teksStruk,
            labelKonteks = "Detail Masuk",
            onHasilCetak = { pesan ->
                if (pesan.contains("sukses", ignoreCase = true) && transaksiId.isNotBlank()) {
                    controller.tandaiStrukTercetak(transaksiId)
                }
                binding.tvStatusDetailMasuk.text = "Status: $pesan"
            }
        ).show(supportFragmentManager, "printer_sheet_detail_masuk")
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
            if (namaLokasi.isNotBlank()) appendLine("Lokasi  : $namaLokasi")
            if (kodeGate.isNotBlank()) appendLine("Gate    : $kodeGate")
            if (alamatLokasi.isNotBlank()) appendLine("Alamat  : $alamatLokasi")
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

    private fun cetakStrukKendaraanMasuk() {
        val platTerbaru = binding.etPlatDetail.text?.toString()?.trim()?.uppercase().orEmpty().ifBlank { platNomor }
        val jenisTerbaru = when (binding.rgJenisDetail.checkedRadioButtonId) {
            binding.rbMobilDetail.id -> "Mobil"
            binding.rbMotorDetail.id -> "Motor"
            else -> jenisKendaraan
        }

        if (platTerbaru.isBlank() || jenisTerbaru.isBlank()) {
            binding.tvStatusDetailMasuk.text = "Status: Plat nomor & jenis kendaraan wajib ada sebelum mencetak."
            return
        }

        val tglEdit = binding.etTanggalMasukDetail.text?.toString()?.trim().orEmpty()
        val jamEdit = binding.etJamMasukDetail.text?.toString()?.trim().orEmpty()
        val waktuCetak = if (tglEdit.isNotBlank() && jamEdit.isNotBlank()) {
            "$tglEdit $jamEdit"
        } else {
            waktuMasuk
        }

        val teksStruk = susunTeksStrukMasuk(
            plat = platTerbaru,
            jenis = jenisTerbaru,
            waktu = waktuCetak,
            kodeBar = kodeBarcode,
            formatBar = formatBarcode
        )

        val barcodeBmp = if (kodeBarcode.isNotBlank()) {
            controller.renderBitmapBarcode(kodeBarcode, formatBarcode)
        } else {
            null
        }

        binding.tvStatusDetailMasuk.text = "Status: Mengirim struk $platTerbaru ke printer..."

        val cfg = printerStore.muat()
        val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58

        if (cfg.metodeKoneksi.contains("bluetooth", ignoreCase = true)) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val needed = listOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                ).filter { perm ->
                    ContextCompat.checkSelfPermission(this, perm) != PackageManager.PERMISSION_GRANTED
                }
                if (needed.isNotEmpty()) {
                    pendingTeksCetak = teksStruk
                    pendingBarcodeBmp = barcodeBmp
                    pendingPlatCetak = platTerbaru
                    bluetoothPermissionLauncher.launch(needed.toTypedArray())
                    return
                }
            }
            jalankanCetakBluetooth(teksStruk, barcodeBmp, platTerbaru)
            return
        }

        printerManager.cetakTeksMentahViaUsb(
            teksStruk = teksStruk,
            barcodeBitmap = barcodeBmp,
            lebarKertasMm = lebarMm,
            onSukses = { namaPrinter ->
                if (transaksiId.isNotBlank()) controller.tandaiStrukTercetak(transaksiId)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusDetailMasuk.text = "Status: Struk $platTerbaru tercetak ke USB ($namaPrinter)"
                }
            },
            onGagal = { pesanUsb ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusDetailMasuk.text = "Status: Cetak USB gagal - $pesanUsb"
                }
            }
        )
    }

    private fun jalankanCetakBluetooth(
        teksStruk: String,
        barcodeBmp: Bitmap?,
        platCetak: String
    ) {
        val cfg = printerStore.muat()
        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
        val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58

        printerManager.cetakTeksMentahViaBluetooth(
            teksStruk = teksStruk,
            barcodeBitmap = barcodeBmp,
            namaPerangkatTujuan = target,
            lebarKertasMm = lebarMm,
            onSukses = { namaPrinter ->
                if (transaksiId.isNotBlank()) controller.tandaiStrukTercetak(transaksiId)
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusDetailMasuk.text = "Status: Struk $platCetak tercetak ke BT ($namaPrinter)"
                }
            },
            onGagal = { pesan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusDetailMasuk.text = "Status: Cetak BT gagal - $pesan"
                }
            }
        )
    }

    private fun simpanPerubahanMasuk() {
        val platBaru = binding.etPlatDetail.text?.toString()?.trim()?.uppercase().orEmpty()
        if (platBaru.isEmpty()) {
            tampilkanPopupDetail(
                badge = "VALIDASI",
                judul = "Plat Nomor Kosong",
                pesan = "Masukkan plat nomor kendaraan sebelum menyimpan perubahan.",
                accentHex = "#F59E0B"
            )
            return
        }

        val jenisBaru = when (binding.rgJenisDetail.checkedRadioButtonId) {
            binding.rbMobilDetail.id -> "Mobil"
            binding.rbMotorDetail.id -> "Motor"
            else -> ""
        }
        if (jenisBaru.isEmpty()) {
            tampilkanPopupDetail(
                badge = "VALIDASI",
                judul = "Jenis Kendaraan Kosong",
                pesan = "Pilih jenis kendaraan sebelum menyimpan perubahan.",
                accentHex = "#F59E0B"
            )
            return
        }

        val tglBaru = binding.etTanggalMasukDetail.text?.toString()?.trim().orEmpty()
        val jamBaru = binding.etJamMasukDetail.text?.toString()?.trim().orEmpty()
        val waktuGabungBaru = if (tglBaru.isNotBlank() && jamBaru.isNotBlank()) {
            "$tglBaru $jamBaru"
        } else {
            waktuMasuk
        }

        val kalenderSementara = Calendar.getInstance().apply { timeInMillis = kalenderMasuk.timeInMillis }
        if (waktuGabungBaru.isNotBlank()) {
            for (fmt in listOf(
                SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault()),
                SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
            )) {
                try {
                    val parsed = fmt.parse(waktuGabungBaru.trim())
                    if (parsed != null) {
                        kalenderSementara.time = parsed
                        break
                    }
                } catch (_: Exception) {
                }
            }
        }
        val millisBaru = kalenderSementara.timeInMillis

        if (transaksiId.isBlank()) {
            platNomor = platBaru
            jenisKendaraan = jenisBaru
            waktuMasuk = waktuGabungBaru
            waktuMasukMillis = millisBaru
            kalenderMasuk.timeInMillis = millisBaru
            perbaruiInfoTampilan()
            binding.tvStatusDetailMasuk.text = "Status: Data kendaraan masuk $platBaru diperbarui"
            tampilkanPopupDetail(
                badge = "PERUBAHAN TERSIMPAN",
                judul = "Berhasil Diedit",
                pesan = "Plat Nomor: $platBaru\nJenis Kendaraan: $jenisBaru\nWaktu Masuk: $waktuMasuk\nGate: $kodeGate",
                accentHex = "#0284C7"
            )
            return
        }

        controller.perbaruiTransaksiMasuk(
            transaksiId = transaksiId,
            platNomor = platBaru,
            jenisKendaraan = jenisBaru,
            waktuMasuk = waktuGabungBaru,
            waktuMasukMillis = millisBaru,
            onSukses = {
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    platNomor = platBaru
                    jenisKendaraan = jenisBaru
                    waktuMasuk = waktuGabungBaru
                    waktuMasukMillis = millisBaru
                    kalenderMasuk.timeInMillis = millisBaru
                    perbaruiInfoTampilan()
                    setResult(
                        Activity.RESULT_OK,
                        Intent()
                            .putExtra("PLAT_NOMOR", platBaru)
                            .putExtra("WAKTU_MASUK", waktuMasuk)
                    )
                    binding.tvStatusDetailMasuk.text = "Status: Data kendaraan masuk $platBaru diperbarui"
                    tampilkanPopupDetail(
                        badge = "PERUBAHAN TERSIMPAN",
                        judul = "Berhasil Diedit",
                        pesan = "Plat Nomor: $platBaru\nJenis Kendaraan: $jenisBaru\nWaktu Masuk: $waktuMasuk\nGate: $kodeGate",
                        accentHex = "#0284C7"
                    )
                }
            },
            onGagal = { pesan ->
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    binding.tvStatusDetailMasuk.text = "Status: Gagal edit - $pesan"
                }
            }
        )
    }

    private fun konfirmasiHapusMasuk() {
        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (22 * density).toInt()
            setPadding(pad, pad, pad, (12 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 20 * density
                setColor(Color.parseColor("#111827"))
                setStroke((1 * density).toInt(), Color.parseColor("#3B1D24"))
            }
        }

        val tvBadge = TextView(this).apply {
            text = "KONFIRMASI HAPUS"
            setTextColor(Color.WHITE)
            textSize = 10f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            val px = (10 * density).toInt()
            val py = (4 * density).toInt()
            setPadding(px, py, px, py)
            background = GradientDrawable().apply {
                cornerRadius = 99 * density
                setColor(Color.parseColor("#DC2626"))
            }
        }

        val tvJudul = TextView(this).apply {
            text = "Hapus Kendaraan Masuk?"
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 17f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, (12 * density).toInt(), 0, 0)
        }

        val tvPesan = TextView(this).apply {
            text = "Data masuk kendaraan \"$platNomor\" ($jenisKendaraan) akan dihapus."
            setTextColor(Color.parseColor("#FCA5A5"))
            textSize = 13f
            setPadding(0, (8 * density).toInt(), 0, 0)
        }

        container.addView(tvBadge)
        container.addView(tvJudul)
        container.addView(tvPesan)

        val dialog = MaterialAlertDialogBuilder(this)
            .setView(container)
            .setPositiveButton("Ya, Hapus") { _, _ ->
                controller.hapusTransaksiMasuk(
                    transaksiId = transaksiId,
                    onSukses = {
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            setResult(Activity.RESULT_OK, Intent().putExtra("DIHAPUS", true))
                            finish()
                        }
                    },
                    onGagal = { pesan ->
                        runOnUiThread {
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            binding.tvStatusDetailMasuk.text = "Status: Gagal menghapus - $pesan"
                        }
                    }
                )
            }
            .setNegativeButton("Batal", null)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.parseColor("#F87171"))
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.parseColor("#94A3B8"))
    }

    private fun tampilkanPopupDetail(
        badge: String,
        judul: String,
        pesan: String,
        accentHex: String
    ) {
        if (isFinishing || isDestroyed) return
        val density = resources.displayMetrics.density
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (22 * density).toInt()
            setPadding(pad, pad, pad, (12 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 20 * density
                setColor(Color.parseColor("#111827"))
                setStroke((1 * density).toInt(), Color.parseColor("#1E293B"))
            }
        }

        val tvBadge = TextView(this).apply {
            text = badge
            setTextColor(Color.WHITE)
            textSize = 10f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding((10 * density).toInt(), (4 * density).toInt(), (10 * density).toInt(), (4 * density).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 99 * density
                setColor(Color.parseColor(accentHex))
            }
        }

        val tvJudul = TextView(this).apply {
            text = judul
            setTextColor(Color.parseColor("#F8FAFC"))
            textSize = 17f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setPadding(0, (12 * density).toInt(), 0, 0)
        }

        val tvPesan = TextView(this).apply {
            text = pesan
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13f
            setPadding(0, (8 * density).toInt(), 0, 0)
        }

        container.addView(tvBadge)
        container.addView(tvJudul)
        container.addView(tvPesan)

        val dialog = MaterialAlertDialogBuilder(this)
            .setView(container)
            .setPositiveButton("Tutup", null)
            .create()

        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.parseColor("#38BDF8"))
    }

    override fun onDestroy() {
        printerManager.tutupExecutor()
        tarifStore.tutupExecutor()
        super.onDestroy()
    }
}
