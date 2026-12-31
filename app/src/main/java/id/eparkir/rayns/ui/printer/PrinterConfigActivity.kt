package id.eparkir.rayns.ui.printer

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.hardware.usb.UsbManager
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ListView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import kotlinx.coroutines.launch

class PrinterConfigActivity : BaseActivity() {

    private lateinit var controller: PrinterConfigController
    private lateinit var devicesAdapter: ArrayAdapter<String>
    private var headerController: PosHeaderController? = null
    private var devicesCache: List<PrinterDeviceItem> = emptyList()
    private var isBindingUi = false
    private var isUsbReceiverRegistered = false

    private lateinit var tvOperatorInfo: TextView
    private lateinit var tvStatusInfo: TextView
    private lateinit var rgMode: RadioGroup
    private lateinit var rbModeLan: RadioButton
    private lateinit var rbModeBt: RadioButton
    private lateinit var rbModeUsb: RadioButton
    private lateinit var etPosLabel: EditText
    private lateinit var etTargetAddress: EditText
    private lateinit var etLanPort: EditText
    private lateinit var rgPaperWidth: RadioGroup
    private lateinit var rb58mm: RadioButton
    private lateinit var rb80mm: RadioButton
    private lateinit var cbAutoCut: CheckBox
    private lateinit var rgTestMode: RadioGroup
    private lateinit var rbTestCompact: RadioButton
    private lateinit var rbTestFull: RadioButton
    private lateinit var btnSyncDict: Button
    private lateinit var btnScan: Button
    private lateinit var lvDevices: ListView
    private lateinit var btnTestPrint: Button
    private lateinit var tvPreview: TextView

    private val btPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                controller.scanDevices()
            } else {
                Toast.makeText(
                    this,
                    controller.currentFailureLabel(PrintFailureReason.IZIN_DITOLAK),
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

    private val usbReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                ACTION_USB_PERMISSION -> {
                    val granted = intent.getBooleanExtra(UsbManager.EXTRA_PERMISSION_GRANTED, false)
                    val pending = controller.uiState.value.pendingUsbDevice
                    if (granted && pending != null) {
                        controller.selectDevice(pending.copy(isPaired = true))
                    } else {
                        Toast.makeText(
                            this@PrinterConfigActivity,
                            controller.currentFailureLabel(PrintFailureReason.IZIN_DITOLAK),
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
                UsbManager.ACTION_USB_DEVICE_ATTACHED -> {
                    controller.autoDetectUsbIfNeeded(ACTION_USB_PERMISSION)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_printer_config)

        setupHeader()

        val identity = OperatorIdentity(
            uid = intent.getStringExtra(EXTRA_UID),
            email = intent.getStringExtra(EXTRA_EMAIL),
            username = intent.getStringExtra(EXTRA_USERNAME),
            fullName = intent.getStringExtra(EXTRA_FULL_NAME)
        )
        controller = PrinterConfigController(context = this, identity = identity)

        bindViews()
        wireListeners()
        observeState()

        if (controller.uiState.value.config.mode == PrinterConnectionMode.USB) {
            controller.autoDetectUsbIfNeeded(ACTION_USB_PERMISSION)
        }

        val baseUrl = intent.getStringExtra(EXTRA_WORKER_BASE_URL).orEmpty()
        val token = intent.getStringExtra(EXTRA_SESSION_TOKEN)
        if (baseUrl.isNotBlank()) {
            lifecycleScope.launch {
                controller.syncDictionaryFromWorker(baseUrl = baseUrl, sessionToken = token)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (!isUsbReceiverRegistered) {
            val filter = IntentFilter().apply {
                addAction(ACTION_USB_PERMISSION)
                addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(usbReceiver, filter, RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(usbReceiver, filter)
            }
            isUsbReceiverRegistered = true
        }
        if (controller.uiState.value.config.mode == PrinterConnectionMode.USB) {
            controller.autoDetectUsbIfNeeded(ACTION_USB_PERMISSION)
        }
    }

    override fun onPause() {
        if (isUsbReceiverRegistered) {
            runCatching { unregisterReceiver(usbReceiver) }
            isUsbReceiverRegistered = false
        }
        super.onPause()
    }

    private fun setupHeader() {
        val headerView = findViewById<View?>(R.id.layoutHeaderPrinter) ?: return
        headerController = PosHeaderController(headerView).apply {
            bind(
                title = getString(R.string.printer_header_title),
                subtitle = getString(R.string.printer_header_subtitle),
                badgeText = getString(R.string.printer_badge_ready),
                isBackNavigation = true,
                onNavClick = { finish() }
            )
        }
    }

    private fun bindViews() {
        tvOperatorInfo = findViewById(R.id.tvOperatorInfo)
        tvStatusInfo = findViewById(R.id.tvStatusInfo)
        rgMode = findViewById(R.id.rgMode)
        rbModeLan = findViewById(R.id.rbModeLan)
        rbModeBt = findViewById(R.id.rbModeBt)
        rbModeUsb = findViewById(R.id.rbModeUsb)
        etPosLabel = findViewById(R.id.etPosLabel)
        etTargetAddress = findViewById(R.id.etTargetAddress)
        etLanPort = findViewById(R.id.etLanPort)
        rgPaperWidth = findViewById(R.id.rgPaperWidth)
        rb58mm = findViewById(R.id.rb58mm)
        rb80mm = findViewById(R.id.rb80mm)
        cbAutoCut = findViewById(R.id.cbAutoCut)
        rgTestMode = findViewById(R.id.rgTestMode)
        rbTestCompact = findViewById(R.id.rbTestCompact)
        rbTestFull = findViewById(R.id.rbTestFull)
        btnSyncDict = findViewById(R.id.btnSyncDict)
        btnScan = findViewById(R.id.btnScan)
        lvDevices = findViewById(R.id.lvDevices)
        btnTestPrint = findViewById(R.id.btnTestPrint)
        tvPreview = findViewById(R.id.tvPreview)

        devicesAdapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_list_item_1,
            mutableListOf()
        ) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                val view = super.getView(position, convertView, parent)
                (view as? TextView)?.apply {
                    setTextColor(Color.parseColor("#E2E8F0"))
                    textSize = 13f
                }
                return view
            }
        }
        lvDevices.adapter = devicesAdapter
    }

    private fun wireListeners() {
        rgMode.setOnCheckedChangeListener { _, checkedId ->
            if (isBindingUi) return@setOnCheckedChangeListener
            val mode = when (checkedId) {
                R.id.rbModeLan -> PrinterConnectionMode.LAN
                R.id.rbModeUsb -> PrinterConnectionMode.USB
                else -> PrinterConnectionMode.BLUETOOTH
            }
            controller.selectMode(mode, ACTION_USB_PERMISSION)
        }

        etPosLabel.addTextChangedListener(SimpleWatcher {
            if (!isBindingUi) controller.updatePosLabel(it)
        })

        etTargetAddress.addTextChangedListener(SimpleWatcher {
            if (!isBindingUi) controller.updateTarget(address = it)
        })

        etLanPort.addTextChangedListener(SimpleWatcher {
            if (isBindingUi) return@SimpleWatcher
            val port = it.toIntOrNull()
            if (port != null) {
                controller.updateTarget(address = etTargetAddress.text.toString(), lanPort = port)
            }
        })

        rgPaperWidth.setOnCheckedChangeListener { _, _ ->
            if (isBindingUi) return@setOnCheckedChangeListener
            pushPaperAndTestConfig()
        }
        cbAutoCut.setOnCheckedChangeListener { _, _ ->
            if (isBindingUi) return@setOnCheckedChangeListener
            pushPaperAndTestConfig()
        }
        rgTestMode.setOnCheckedChangeListener { _, _ ->
            if (isBindingUi) return@setOnCheckedChangeListener
            pushPaperAndTestConfig()
        }

        btnSyncDict.setOnClickListener {
            val baseUrl = intent.getStringExtra(EXTRA_WORKER_BASE_URL).orEmpty()
            val token = intent.getStringExtra(EXTRA_SESSION_TOKEN)
            if (baseUrl.isBlank()) return@setOnClickListener
            lifecycleScope.launch {
                val ok = controller.syncDictionaryFromWorker(baseUrl = baseUrl, sessionToken = token)
                val msg = if (ok) {
                    controller.labelFor(5, PrintSuccessCode.TEST_PRINT_OK.code, getString(R.string.printer_sync_ok))
                } else {
                    controller.currentFailureLabel(PrintFailureReason.KONEKSI_GAGAL)
                }
                Toast.makeText(this@PrinterConfigActivity, msg, Toast.LENGTH_SHORT).show()
            }
        }

        btnScan.setOnClickListener {
            if (controller.uiState.value.config.mode == PrinterConnectionMode.BLUETOOTH && !hasBtPermission()) {
                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                return@setOnClickListener
            }
            controller.scanDevices()
        }

        lvDevices.setOnItemClickListener { _, _, position, _ ->
            val item = devicesCache.getOrNull(position) ?: return@setOnItemClickListener
            controller.selectDevice(item, ACTION_USB_PERMISSION)
        }

        btnTestPrint.setOnClickListener {
            if (controller.uiState.value.config.mode == PrinterConnectionMode.BLUETOOTH && !hasBtPermission()) {
                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                return@setOnClickListener
            }
            lifecycleScope.launch {
                when (val result = controller.runTestPrint()) {
                    is PrintResult.Success -> {
                        val msg = controller.labelFor(5, result.resultCode, "${result.resultCode}")
                        Toast.makeText(this@PrinterConfigActivity, msg, Toast.LENGTH_SHORT).show()
                    }
                    is PrintResult.Failure -> {
                        val msg = controller.currentFailureLabel(result.reason)
                        Toast.makeText(this@PrinterConfigActivity, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    private fun observeState() {
        lifecycleScope.launch {
            controller.uiState.collect { state ->
                isBindingUi = true
                tvOperatorInfo.text = state.config.operatorDisplayName

                val stateLabel = controller.labelFor(2, state.connectionState.code, state.connectionState.name)
                val badgeText = when (state.connectionState) {
                    PrinterConnectionState.SIAP -> getString(R.string.printer_badge_ready)
                    PrinterConnectionState.MENCETAK -> getString(R.string.printer_badge_print)
                    PrinterConnectionState.MEMINDAI -> getString(R.string.printer_badge_scan)
                    PrinterConnectionState.MENUNGGU_IZIN_USB -> getString(R.string.printer_badge_usb_perm)
                    PrinterConnectionState.ERROR -> getString(R.string.printer_badge_error)
                    PrinterConnectionState.BELUM_TERHUBUNG -> getString(R.string.printer_badge_offline)
                }
                headerController?.bind(
                    title = getString(R.string.printer_header_title),
                    subtitle = getString(R.string.printer_header_subtitle),
                    badgeText = badgeText,
                    isBackNavigation = true,
                    onNavClick = { finish() }
                )

                tvStatusInfo.text = if (state.lastErrorDetail.isNotBlank()) {
                    getString(R.string.printer_status_detail_format, stateLabel, state.lastErrorDetail)
                } else {
                    stateLabel
                }

                rbModeLan.text = controller.labelFor(1, PrinterConnectionMode.LAN.code, getString(R.string.printer_mode_lan))
                rbModeBt.text = controller.labelFor(1, PrinterConnectionMode.BLUETOOTH.code, getString(R.string.printer_mode_bt))
                rbModeUsb.text = controller.labelFor(1, PrinterConnectionMode.USB.code, getString(R.string.printer_mode_usb))

                rbTestCompact.text = controller.labelFor(4, TestPrintMode.RINGKAS.code, getString(R.string.printer_test_compact))
                rbTestFull.text = controller.labelFor(4, TestPrintMode.LENGKAP.code, getString(R.string.printer_test_full))

                when (state.config.mode) {
                    PrinterConnectionMode.LAN -> rbModeLan.isChecked = true
                    PrinterConnectionMode.BLUETOOTH -> rbModeBt.isChecked = true
                    PrinterConnectionMode.USB -> rbModeUsb.isChecked = true
                }

                if (etPosLabel.text.toString() != state.config.posLabel) {
                    etPosLabel.setText(state.config.posLabel)
                }
                if (etTargetAddress.text.toString() != state.config.targetAddress) {
                    etTargetAddress.setText(state.config.targetAddress)
                }
                val portStr = state.config.lanPort.toString()
                if (etLanPort.text.toString() != portStr) {
                    etLanPort.setText(portStr)
                }

                rb58mm.isChecked = state.config.paperWidthMm == 58
                rb80mm.isChecked = state.config.paperWidthMm != 58
                cbAutoCut.isChecked = state.config.autoCut

                when (state.config.testPrintMode) {
                    TestPrintMode.RINGKAS -> rbTestCompact.isChecked = true
                    TestPrintMode.LENGKAP -> rbTestFull.isChecked = true
                }

                etLanPort.isEnabled = state.config.mode == PrinterConnectionMode.LAN
                btnScan.isEnabled = state.config.mode != PrinterConnectionMode.LAN && !state.isScanning
                btnTestPrint.isEnabled = state.connectionState != PrinterConnectionState.MENCETAK

                devicesCache = state.devices
                devicesAdapter.clear()
                devicesAdapter.addAll(
                    state.devices.map {
                        getString(R.string.printer_device_item_format, it.name, it.addressOrPort)
                    }
                )
                devicesAdapter.notifyDataSetChanged()

                tvPreview.text = state.previewReceiptText
                isBindingUi = false
            }
        }
    }

    private fun pushPaperAndTestConfig() {
        val width = if (rb58mm.isChecked) 58 else 80
        val testMode = if (rbTestCompact.isChecked) TestPrintMode.RINGKAS else TestPrintMode.LENGKAP
        controller.updatePaperAndCut(
            paperWidthMm = width,
            autoCut = cbAutoCut.isChecked,
            testPrintMode = testMode
        )
    }

    private fun hasBtPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
    }

    private class SimpleWatcher(private val onChanged: (String) -> Unit) : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
        override fun afterTextChanged(s: Editable?) {
            onChanged(s?.toString().orEmpty())
        }
    }

    companion object {
        const val EXTRA_UID = "extra_uid"
        const val EXTRA_EMAIL = "extra_email"
        const val EXTRA_USERNAME = "extra_username"
        const val EXTRA_FULL_NAME = "extra_full_name"
        const val EXTRA_WORKER_BASE_URL = "extra_worker_base_url"
        const val EXTRA_SESSION_TOKEN = "extra_session_token"
        private const val ACTION_USB_PERMISSION = "id.eparkir.rayns.USB_PERMISSION"
    }
}
