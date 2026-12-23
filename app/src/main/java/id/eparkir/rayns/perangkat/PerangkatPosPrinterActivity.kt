package id.eparkir.rayns.perangkat

import android.Manifest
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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.databinding.ActivityPerangkatPosPrinterBinding
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.perangkat.controller.OpsiPerangkatBluetooth
import id.eparkir.rayns.perangkat.controller.PerangkatPosController
import id.eparkir.rayns.perangkat.model.KonfigurasiPrinter

class PerangkatPosPrinterActivity : AppCompatActivity() {

    private val actionUsbPermission = "id.eparkir.rayns.USB_PERMISSION"

    private lateinit var binding: ActivityPerangkatPosPrinterBinding
    private lateinit var headerController: PosHeaderController
    private lateinit var printerStore: PrinterConfigStore
    private val posController = PerangkatPosController()

    private var konfigurasiAktif = KonfigurasiPrinter()
    private var receiverTerdaftar = false
    private var onBluetoothPermissionResult: ((Boolean) -> Unit)? = null

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants[Manifest.permission.BLUETOOTH_CONNECT] == true ||
            posController.punyaIzinBluetooth(this)
        onBluetoothPermissionResult?.invoke(granted)
        onBluetoothPermissionResult = null
    }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    sinkronkanPerangkatUsb(mintaIzinJikaBelum = true, paksaPilihUsb = true)
                }
                UsbManager.ACTION_USB_DEVICE_DETACHED -> {
                    if (konfigurasiAktif.metodeKoneksi == "USB / Serial") {
                        konfigurasiAktif = konfigurasiAktif.copy(statusKoneksi = "USB Terlepas")
                        printerStore.simpan(konfigurasiAktif)
                        perbaruiDashboard()
                        binding.tvStatusPerangkatPos.text = "USB OTG terlepas"
                    }
                }
                actionUsbPermission -> {
                    sinkronkanPerangkatUsb(mintaIzinJikaBelum = false, paksaPilihUsb = false)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPerangkatPosPrinterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        printerStore = PrinterConfigStore(this)
        konfigurasiAktif = printerStore.muat()

        headerController = PosHeaderController(binding.layoutHeaderPos.root).apply {
            bind(
                title = "Perangkat POS & Printer",
                subtitle = "Konfigurasi Printer & Terminal",
                badgeText = if (konfigurasiAktif.lebarKertasMm > 0) "${konfigurasiAktif.lebarKertasMm} MM" else "",
                isBackNavigation = true,
                onNavClick = { finish() }
            )
        }

        setupTombol()
        perbaruiDashboard()
        sinkronkanPerangkatUsb(mintaIzinJikaBelum = true, paksaPilihUsb = false)
    }

    override fun onStart() {
        super.onStart()
        if (!receiverTerdaftar) {
            val filter = IntentFilter().apply {
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
                addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
                addAction(actionUsbPermission)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(usbReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                ContextCompat.registerReceiver(
                    this,
                    usbReceiver,
                    filter,
                    ContextCompat.RECEIVER_NOT_EXPORTED
                )
            }
            receiverTerdaftar = true
        }
    }

    override fun onStop() {
        if (receiverTerdaftar) {
            runCatching { unregisterReceiver(usbReceiver) }
            receiverTerdaftar = false
        }
        super.onStop()
    }

    private fun setupTombol() {
        binding.btnAturPrinter.setOnClickListener {
            tampilkanDialogPengaturanPrinter()
        }

        binding.btnCekKoneksiPrinter.setOnClickListener {
            if (konfigurasiAktif.metodeKoneksi == "Bluetooth") {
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
            val device = posController.cariPerangkatUsb(this)
            if (device != null && !posController.punyaIzinUsb(this, device)) {
                posController.mintaIzinUsb(this, device, actionUsbPermission)
                return@setOnClickListener
            }

            posController.cetakUjiCobaUsb(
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
        konfigurasiAktif = konfigurasiAktif.copy(
            namaPrinter = if (paksaPilihUsb || konfigurasiAktif.namaPrinter.isBlank()) namaUsb else konfigurasiAktif.namaPrinter,
            metodeKoneksi = if (paksaPilihUsb || konfigurasiAktif.metodeKoneksi.isBlank()) "USB / Serial" else konfigurasiAktif.metodeKoneksi,
            alamatPerangkat = if (paksaPilihUsb || konfigurasiAktif.alamatPerangkat.isBlank()) device.deviceName else konfigurasiAktif.alamatPerangkat,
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
                            val idxCocok = daftar.indexOfFirst {
                                it.alamat.equals(etTarget.text?.toString()?.trim(), ignoreCase = true) ||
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
        val lebarKertasLabel = if (konfigurasiAktif.lebarKertasMm > 0) "${konfigurasiAktif.lebarKertasMm} mm" else ""

        if (::headerController.isInitialized) {
            headerController.updateSubtitle("Konfigurasi Printer & Terminal")
            headerController.updateBadge(if (konfigurasiAktif.lebarKertasMm > 0) "${konfigurasiAktif.lebarKertasMm} MM" else "")
        }

        binding.tvRingkasanStatusPrinter.text = konfigurasiAktif.statusKoneksi
        binding.tvRingkasanKertasGate.text = lebarKertasLabel

        binding.tvBadgeProtokolPrinter.text = konfigurasiAktif.metodeKoneksi
        binding.tvBadgeProtokolPrinter.background = GradientDrawable().apply {
            cornerRadius = 99 * density
            setColor(Color.parseColor("#0C4A6E"))
        }

        binding.tvNamaPrinterAktif.text = konfigurasiAktif.namaPrinter
        binding.tvDetailKoneksiPrinter.text = "${konfigurasiAktif.metodeKoneksi} • ${konfigurasiAktif.alamatPerangkat}"

        binding.tvNamaTerminalPos.text = namaPerangkat
        binding.tvLokasiTerminalPos.text = ""

        binding.tvPreviewStrukUji.text = posController.buatTeksUjiCetak(
            printer = konfigurasiAktif
        )
    }
}
