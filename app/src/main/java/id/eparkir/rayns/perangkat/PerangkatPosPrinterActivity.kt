package id.eparkir.rayns.perangkat

import android.Manifest
import android.bluetooth.BluetoothAdapter
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.databinding.ActivityPerangkatPosPrinterBinding
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.perangkat.controller.OpsiPerangkatBluetooth
import id.eparkir.rayns.perangkat.controller.PerangkatPosController
import id.eparkir.rayns.perangkat.model.KonfigurasiPrinter
import id.eparkir.rayns.printer.PrinterManager

class PerangkatPosPrinterActivity : AppCompatActivity() {

    private val actionUsbPermission = PrinterManager.ACTION_USB_PERMISSION

    private lateinit var binding: ActivityPerangkatPosPrinterBinding
    private lateinit var headerController: PosHeaderController
    private lateinit var printerStore: PrinterConfigStore
    private lateinit var printerManager: PrinterManager
    private val posController = PerangkatPosController()

    private var konfigurasiAktif = KonfigurasiPrinter()
    private var appReceiverTerdaftar = false
    private var usbSystemReceiverTerdaftar = false
    private var pendingUjiCobaSetelahIzin = false
    private var onBluetoothPermissionResult: ((Boolean) -> Unit)? = null

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            posController.punyaIzinBluetooth(this)
        onBluetoothPermissionResult?.invoke(granted)
        onBluetoothPermissionResult = null
    }

    private val usbSystemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    sinkronkanPerangkatUsb(mintaIzinJikaBelum = true, paksaPilihUsb = true)
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    pendingUjiCobaSetelahIzin = false
                    if (konfigurasiAktif.metodeKoneksi == "USB / Serial") {
                        konfigurasiAktif = konfigurasiAktif.copy(statusKoneksi = "USB Terlepas")
                        printerStore.simpan(konfigurasiAktif)
                        perbaruiDashboard()
                        binding.tvStatusPerangkatPos.text = "USB OTG terlepas"
                    }
                }
            }
        }
    }

    private val appReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                actionUsbPermission -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    sinkronkanPerangkatUsb(mintaIzinJikaBelum = false, paksaPilihUsb = false)
                    if (granted && pendingUjiCobaSetelahIzin) {
                        pendingUjiCobaSetelahIzin = false
                        jalankanUjiCobaCetak()
                    } else {
                        pendingUjiCobaSetelahIzin = false
                    }
                }
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, BluetoothAdapter.ERROR)
                    val isModeBt = konfigurasiAktif.metodeKoneksi.contains("bluetooth", ignoreCase = true) ||
                        konfigurasiAktif.metodeKoneksi.equals("BT", ignoreCase = true)

                    if (state == BluetoothAdapter.STATE_OFF || state == BluetoothAdapter.STATE_TURNING_OFF) {
                        printerManager.tutupSocketBluetoothShared()
                    }

                    if (isModeBt) {
                        if (state == BluetoothAdapter.STATE_ON) {
                            val target = konfigurasiAktif.alamatPerangkat.ifBlank { konfigurasiAktif.namaPrinter }.ifBlank { null }
                            printerManager.hubungkanBluetoothOtomatis(
                                namaPerangkatTujuan = target,
                                onSukses = { label ->
                                    runOnUiThread {
                                        konfigurasiAktif = konfigurasiAktif.copy(statusKoneksi = "Terhubung ($label)")
                                        printerStore.simpan(konfigurasiAktif)
                                        perbaruiDashboard()
                                        binding.tvStatusPerangkatPos.text = "Bluetooth auto-connect: $label"
                                    }
                                }
                            )
                        }

                        muatDaftarBluetoothDenganIzin { daftar ->
                            val statusBt = if (daftar.isNotEmpty()) {
                                "Bluetooth siap (${daftar.size} perangkat)"
                            } else {
                                "Bluetooth belum aktif / tidak ada perangkat"
                            }
                            konfigurasiAktif = konfigurasiAktif.copy(statusKoneksi = statusBt)
                            printerStore.simpan(konfigurasiAktif)
                            perbaruiDashboard()
                        }
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPerangkatPosPrinterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupContentInsets()

        printerStore = PrinterConfigStore(this)
        printerManager = PrinterManager(this)
        konfigurasiAktif = printerStore.muat()

        val badgeAwal = if (konfigurasiAktif.lebarKertasMm > 0) "${konfigurasiAktif.lebarKertasMm} MM" else "58 MM"
        headerController = PosHeaderController(binding.layoutHeaderPos.root).apply {
            bind(
                title = "Perangkat POS & Printer",
                subtitle = "Konfigurasi Printer & Terminal",
                badgeText = badgeAwal,
                isBackNavigation = true,
                onNavClick = { finish() }
            )
        }

        setupTombol()
        perbaruiDashboard()
        val isModeBt = konfigurasiAktif.metodeKoneksi.contains("bluetooth", ignoreCase = true) ||
            konfigurasiAktif.metodeKoneksi.equals("BT", ignoreCase = true)
        if (isModeBt) {
            val target = konfigurasiAktif.alamatPerangkat.ifBlank { konfigurasiAktif.namaPrinter }.ifBlank { null }
            printerManager.hubungkanBluetoothOtomatis(namaPerangkatTujuan = target)
        } else {
            sinkronkanPerangkatUsb(mintaIzinJikaBelum = true, paksaPilihUsb = false)
        }
    }

    private fun setupContentInsets() {
        val scrollView = binding.scrollPerangkatPos
        val baseBottom = scrollView.paddingBottom
        val extra = (12 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(scrollView) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(bottom = baseBottom + navBars.bottom + extra)
            insets
        }
        ViewCompat.requestApplyInsets(scrollView)
    }

    override fun onStart() {
        super.onStart()
        if (!usbSystemReceiverTerdaftar) {
            val usbFilter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(usbSystemReceiver, usbFilter, RECEIVER_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(usbSystemReceiver, usbFilter)
            }
            usbSystemReceiverTerdaftar = true
        }

        if (!appReceiverTerdaftar) {
            val appFilter = IntentFilter().apply {
                addAction(actionUsbPermission)
                addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(appReceiver, appFilter, RECEIVER_NOT_EXPORTED)
            } else {
                ContextCompat.registerReceiver(
                    this,
                    appReceiver,
                    appFilter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
            }
            appReceiverTerdaftar = true
        }
    }

    override fun onStop() {
        if (usbSystemReceiverTerdaftar) {
            runCatching { unregisterReceiver(usbSystemReceiver) }
            usbSystemReceiverTerdaftar = false
        }
        if (appReceiverTerdaftar) {
            runCatching { unregisterReceiver(appReceiver) }
            appReceiverTerdaftar = false
        }
        super.onStop()
    }

    private fun setupTombol() {
        binding.btnAturPrinter.setOnClickListener {
            tampilkanDialogPengaturanPrinter()
        }

        binding.btnCekKoneksiPrinter.setOnClickListener {
            val isModeBt = konfigurasiAktif.metodeKoneksi.contains("bluetooth", ignoreCase = true) ||
                konfigurasiAktif.metodeKoneksi.equals("BT", ignoreCase = true)
            if (isModeBt) {
                val target = konfigurasiAktif.alamatPerangkat.ifBlank { konfigurasiAktif.namaPrinter }.ifBlank { null }
                printerManager.hubungkanBluetoothOtomatis(
                    namaPerangkatTujuan = target,
                    debounceMs = 0L,
                    onSukses = { label ->
                        runOnUiThread {
                            konfigurasiAktif = konfigurasiAktif.copy(statusKoneksi = "Terhubung ($label)")
                            printerStore.simpan(konfigurasiAktif)
                            perbaruiDashboard()
                            binding.tvStatusPerangkatPos.text = "Terhubung: $label"
                        }
                    },
                    onGagal = { err ->
                        runOnUiThread {
                            binding.tvStatusPerangkatPos.text = err
                        }
                    }
                )
                muatDaftarBluetoothDenganIzin { daftar ->
                    val statusBt = if (daftar.isNotEmpty()) {
                        "Bluetooth siap (${daftar.size} perangkat)"
                    } else {
                        "Tidak ada perangkat Bluetooth aktif/paired"
                    }
                    konfigurasiAktif = konfigurasiAktif.copy(statusKoneksi = statusBt)
                    printerStore.simpan(konfigurasiAktif)
                    perbaruiDashboard()
                    binding.tvStatusPerangkatPos.text = statusBt
                }
            } else {
                sinkronkanPerangkatUsb(mintaIzinJikaBelum = true, paksaPilihUsb = true)
            }
        }

        binding.btnCetakUjiCoba.setOnClickListener {
            perbaruiDashboard()
            val isModeBt = konfigurasiAktif.metodeKoneksi.contains("bluetooth", ignoreCase = true) ||
                konfigurasiAktif.metodeKoneksi.equals("BT", ignoreCase = true)
            if (isModeBt) {
                muatDaftarBluetoothDenganIzin { daftar ->
                    if (daftar.isEmpty()) {
                        binding.tvStatusPerangkatPos.text = "Bluetooth belum aktif / belum ada perangkat paired"
                        return@muatDaftarBluetoothDenganIzin
                    }
                    jalankanUjiCobaCetak()
                }
                return@setOnClickListener
            }

            val device = posController.cariPerangkatUsb(this)
            if (device != null && !posController.punyaIzinUsb(this, device)) {
                pendingUjiCobaSetelahIzin = true
                posController.mintaIzinUsb(this, device, actionUsbPermission)
                return@setOnClickListener
            }
            jalankanUjiCobaCetak()
        }
    }

    private fun jalankanUjiCobaCetak() {
        posController.cetakUjiCobaSesuaiKonfigurasi(
            context = this,
            printer = konfigurasiAktif,
            onSukses = { namaPrinter ->
                runOnUiThread {
                    konfigurasiAktif = konfigurasiAktif.copy(
                        namaPrinter = if (konfigurasiAktif.namaPrinter.isBlank()) namaPrinter else konfigurasiAktif.namaPrinter,
                        statusKoneksi = "Terhubung ($namaPrinter)"
                    )
                    printerStore.simpan(konfigurasiAktif)
                    perbaruiDashboard()
                    binding.tvStatusPerangkatPos.text = "Cetak uji coba berhasil: $namaPrinter"
                }
            },
            onGagal = { pesan ->
                runOnUiThread {
                    konfigurasiAktif = konfigurasiAktif.copy(statusKoneksi = pesan)
                    printerStore.simpan(konfigurasiAktif)
                    perbaruiDashboard()
                    binding.tvStatusPerangkatPos.text = pesan
                }
            }
        )
    }

    private fun sinkronkanPerangkatUsb(mintaIzinJikaBelum: Boolean, paksaPilihUsb: Boolean) {
        val device = posController.cariPerangkatUsb(this)
        if (device == null) {
            if (konfigurasiAktif.metodeKoneksi == "USB / Serial" || paksaPilihUsb) {
                konfigurasiAktif = konfigurasiAktif.copy(statusKoneksi = "USB OTG tidak terdeteksi")
                printerStore.simpan(konfigurasiAktif)
                perbaruiDashboard()
                binding.tvStatusPerangkatPos.text = "Colokkan kabel USB OTG & printer"
            }
            return
        }

        val namaUsb = posController.namaPerangkatUsb(device)
        val punyaIzin = posController.punyaIzinUsb(this, device)

        if (!punyaIzin && mintaIzinJikaBelum) {
            posController.mintaIzinUsb(this, device, actionUsbPermission)
        }

        val statusUsb = if (punyaIzin) "USB Terhubung ($namaUsb)" else "USB Terdeteksi - Menunggu Izin"
        val isModeBt = konfigurasiAktif.metodeKoneksi.contains("bluetooth", ignoreCase = true)
        val metodeBaru = if (paksaPilihUsb || konfigurasiAktif.metodeKoneksi.isBlank()) {
            "USB / Serial"
        } else {
            konfigurasiAktif.metodeKoneksi
        }
        val targetBaru = when {
            paksaPilihUsb -> device.deviceName
            isModeBt -> konfigurasiAktif.alamatPerangkat
            else -> konfigurasiAktif.alamatPerangkat.ifBlank { device.deviceName }
        }

        konfigurasiAktif = konfigurasiAktif.copy(
            namaPrinter = if (paksaPilihUsb || konfigurasiAktif.namaPrinter.isBlank()) namaUsb else konfigurasiAktif.namaPrinter,
            metodeKoneksi = metodeBaru,
            alamatPerangkat = targetBaru,
            statusKoneksi = statusUsb
        )
        printerStore.simpan(konfigurasiAktif)
        perbaruiDashboard()
        binding.tvStatusPerangkatPos.text = statusUsb
    }

    private fun muatDaftarBluetoothDenganIzin(onSelesai: (List<OpsiPerangkatBluetooth>) -> Unit) {
        if (posController.punyaIzinBluetooth(this)) {
            onSelesai(posController.daftarPerangkatBluetoothAktif(this))
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            onBluetoothPermissionResult = {
                onSelesai(posController.daftarPerangkatBluetoothAktif(this))
            }
            bluetoothPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.BLUETOOTH_CONNECT,
                    Manifest.permission.BLUETOOTH_SCAN
                )
            )
        } else {
            onSelesai(posController.daftarPerangkatBluetoothAktif(this))
        }
    }

    private fun tampilkanDialogPengaturanPrinter() {
        val density = resources.displayMetrics.density
        val pad = (16 * density).toInt()
        val gap = (8 * density).toInt()

        val formLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, (4 * density).toInt())
        }

        val opsiKoneksi = listOf("USB / Serial", "Bluetooth", "Jaringan / LAN")
        val spKoneksi = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@PerangkatPosPrinterActivity,
                android.R.layout.simple_spinner_dropdown_item,
                opsiKoneksi
            )
        }

        val tvLabelPerangkatBt = TextView(this).apply {
            text = "Perangkat Bluetooth Aktif / Ter-pair"
            setTextColor(Color.parseColor("#94A3B8"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            setPadding(0, gap, 0, (4 * density).toInt())
            visibility = View.GONE
        }

        var daftarBtSaatIni: List<OpsiPerangkatBluetooth> = emptyList()
        val spBluetooth = Spinner(this).apply {
            visibility = View.GONE
        }

        val etNamaPrinter = EditText(this).apply {
            hint = "Nama / Model Printer"
            setText(konfigurasiAktif.namaPrinter)
            setTextColor(Color.parseColor("#F8FAFC"))
            setHintTextColor(Color.parseColor("#94A3B8"))
        }

        val etTarget = EditText(this).apply {
            hint = "Alamat MAC / Port / IP Printer"
            setText(konfigurasiAktif.alamatPerangkat)
            setTextColor(Color.parseColor("#F8FAFC"))
            setHintTextColor(Color.parseColor("#94A3B8"))
        }

        val etStatus = EditText(this).apply {
            hint = "Status Koneksi"
            setText(konfigurasiAktif.statusKoneksi)
            setTextColor(Color.parseColor("#F8FAFC"))
            setHintTextColor(Color.parseColor("#94A3B8"))
        }

        val opsiLebar = listOf(58, 80)
        val spLebar = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@PerangkatPosPrinterActivity,
                android.R.layout.simple_spinner_dropdown_item,
                opsiLebar.map { "$it mm" }
            )
            val idxLebar = opsiLebar.indexOf(konfigurasiAktif.lebarKertasMm).takeIf { it >= 0 } ?: 0
            setSelection(idxLebar)
        }

        spBluetooth.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val dipilih = daftarBtSaatIni.getOrNull(position) ?: return
                etNamaPrinter.setText(dipilih.nama)
                etTarget.setText(dipilih.alamat)
                etStatus.setText(if (dipilih.aktifTerhubung) "Bluetooth Aktif" else "Bluetooth Ter-pair")
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        spKoneksi.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val metode = opsiKoneksi[position]
                if (metode == "Bluetooth") {
                    tvLabelPerangkatBt.visibility = View.VISIBLE
                    spBluetooth.visibility = View.VISIBLE
                    muatDaftarBluetoothDenganIzin { daftar ->
                        daftarBtSaatIni = daftar
                        if (daftar.isNotEmpty()) {
                            spBluetooth.adapter = ArrayAdapter(
                                this@PerangkatPosPrinterActivity,
                                android.R.layout.simple_spinner_dropdown_item,
                                daftar.map { it.label }
                            )
                            val targetSekarang = etTarget.text?.toString()?.trim().orEmpty()
                            val idxCocok = daftar.indexOfFirst {
                                (targetSekarang.isNotEmpty() && it.alamat.equals(targetSekarang, ignoreCase = true)) ||
                                    it.nama.equals(etNamaPrinter.text?.toString()?.trim(), ignoreCase = true)
                            }.takeIf { it >= 0 } ?: 0
                            spBluetooth.setSelection(idxCocok)
                            val item = daftar[idxCocok]
                            etNamaPrinter.setText(item.nama)
                            etTarget.setText(item.alamat)
                            etStatus.setText(if (item.aktifTerhubung) "Bluetooth Aktif" else "Bluetooth Ter-pair")
                        } else {
                            spBluetooth.adapter = ArrayAdapter(
                                this@PerangkatPosPrinterActivity,
                                android.R.layout.simple_spinner_dropdown_item,
                                listOf("Tidak ada perangkat Bluetooth aktif/paired")
                            )
                            etStatus.setText("Bluetooth belum aktif / tidak ada perangkat")
                        }
                    }
                } else {
                    tvLabelPerangkatBt.visibility = View.GONE
                    spBluetooth.visibility = View.GONE
                    if (metode == "USB / Serial") {
                        val usbDev = posController.cariPerangkatUsb(this@PerangkatPosPrinterActivity)
                        if (usbDev != null) {
                            val namaUsb = posController.namaPerangkatUsb(usbDev)
                            etNamaPrinter.setText(namaUsb)
                            etTarget.setText(usbDev.deviceName)
                            etStatus.setText(
                                if (posController.punyaIzinUsb(this@PerangkatPosPrinterActivity, usbDev)) {
                                    "USB Terhubung ($namaUsb)"
                                } else {
                                    "USB Terdeteksi - Menunggu Izin"
                                }
                            )
                        } else {
                            etStatus.setText("USB OTG tidak terdeteksi")
                        }
                    }
                }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        val idxKoneksi = opsiKoneksi.indexOf(konfigurasiAktif.metodeKoneksi).takeIf { it >= 0 } ?: 0
        spKoneksi.setSelection(idxKoneksi)

        formLayout.addView(spKoneksi)
        formLayout.addView(tvLabelPerangkatBt)
        formLayout.addView(spBluetooth)
        formLayout.addView(etNamaPrinter)
        formLayout.addView(etTarget)
        formLayout.addView(etStatus)
        formLayout.addView(spLebar)

        val dialog = MaterialAlertDialogBuilder(this)
            .setTitle("Pengaturan Printer Thermal")
            .setView(formLayout)
            .setPositiveButton("Simpan") { _, _ ->
                printerManager.tutupSocketBluetoothShared()
                konfigurasiAktif = KonfigurasiPrinter(
                    namaPrinter = etNamaPrinter.text?.toString()?.trim().orEmpty(),
                    metodeKoneksi = opsiKoneksi[spKoneksi.selectedItemPosition],
                    alamatPerangkat = etTarget.text?.toString()?.trim().orEmpty(),
                    lebarKertasMm = opsiLebar[spLebar.selectedItemPosition],
                    statusKoneksi = etStatus.text?.toString()?.trim().orEmpty()
                )
                printerStore.simpan(konfigurasiAktif)
                perbaruiDashboard()
                binding.tvStatusPerangkatPos.text = konfigurasiAktif.statusKoneksi
                if (konfigurasiAktif.metodeKoneksi.contains("bluetooth", ignoreCase = true)) {
                    val target = konfigurasiAktif.alamatPerangkat.ifBlank { konfigurasiAktif.namaPrinter }.ifBlank { null }
                    printerManager.hubungkanBluetoothOtomatis(namaPerangkatTujuan = target, debounceMs = 0L)
                }
            }
            .setNegativeButton("Batal", null)
            .create()

        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE)?.setTextColor(Color.parseColor("#38BDF8"))
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE)?.setTextColor(Color.parseColor("#94A3B8"))
    }

    private fun perbaruiDashboard() {
        val density = resources.displayMetrics.density
        val namaPerangkat = posController.namaTerminalPos()
        val statusLabel = konfigurasiAktif.statusKoneksi.ifBlank { "Belum diatur" }
        val lebarKertasLabel = if (konfigurasiAktif.lebarKertasMm > 0) "${konfigurasiAktif.lebarKertasMm} mm" else "58 mm"
        val metodeLabel = konfigurasiAktif.metodeKoneksi.ifBlank { "USB" }
        val namaPrinterLabel = konfigurasiAktif.namaPrinter.ifBlank { "Belum dipilih" }
        val targetLabel = konfigurasiAktif.alamatPerangkat.ifBlank { "-" }

        if (::headerController.isInitialized) {
            headerController.updateSubtitle("Konfigurasi Printer & Terminal")
            headerController.updateBadge(
                if (konfigurasiAktif.lebarKertasMm > 0) "${konfigurasiAktif.lebarKertasMm} MM" else "58 MM"
            )
        }

        binding.tvRingkasanStatusPrinter.text = statusLabel
        binding.tvRingkasanKertasGate.text = lebarKertasLabel

        binding.tvBadgeProtokolPrinter.text = metodeLabel
        binding.tvBadgeProtokolPrinter.background = GradientDrawable().apply {
            cornerRadius = 99 * density
            setColor(Color.parseColor("#0C4A6E"))
        }

        binding.tvNamaPrinterAktif.text = namaPrinterLabel
        binding.tvDetailKoneksiPrinter.text = "$metodeLabel • $targetLabel"

        binding.tvNamaTerminalPos.text = namaPerangkat
        binding.tvLokasiTerminalPos.text = "Mode: Android POS Terminal"

        binding.tvPreviewStrukUji.text = posController.buatTeksUjiCetak(
            printer = konfigurasiAktif
        )
    }
}
