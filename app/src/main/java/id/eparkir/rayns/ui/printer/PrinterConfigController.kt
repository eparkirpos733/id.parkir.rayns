package id.eparkir.rayns.ui.printer

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class PrinterConfigController(
    context: Context,
    private val identity: OperatorIdentity,
    private val configStore: PrinterConfigStore = PrinterConfigStore(context),
    private val labelStore: PrinterLabelStore = PrinterLabelStore(context),
    private val lanClient: LanPrinterClient = LanPrinterClient(),
    private val bluetoothClient: BluetoothPrinterClient = BluetoothPrinterClient(context),
    private val usbClient: UsbPrinterClient = UsbPrinterClient(context)
) {
    private val initialConfig = configStore.load(identity)

    private val _uiState = MutableStateFlow(
        PrinterUiState(
            config = initialConfig,
            connectionState = if (initialConfig.hasTargetConfigured()) {
                PrinterConnectionState.SIAP
            } else {
                PrinterConnectionState.BELUM_TERHUBUNG
            },
            statusCode = if (initialConfig.hasTargetConfigured()) {
                PrinterConnectionState.SIAP.code
            } else {
                PrinterConnectionState.BELUM_TERHUBUNG.code
            },
            previewReceiptText = EscPosBuilder.buildTestPrint(
                config = initialConfig,
                modeLabel = labelStore.modeLabel(initialConfig.mode),
                testModeLabel = labelStore.testModeLabel(initialConfig.testPrintMode)
            ).previewText
        )
    )
    val uiState: StateFlow<PrinterUiState> = _uiState.asStateFlow()

    fun labelFor(domain: Int, code: Int, fallback: String = ""): String =
        labelStore.label(domain, code) ?: fallback

    fun currentModeLabel(): String = labelStore.modeLabel(_uiState.value.config.mode)
    fun currentStateLabel(): String = labelStore.stateLabel(_uiState.value.connectionState)
    fun currentFailureLabel(reason: PrintFailureReason): String = labelStore.failureLabel(reason)
    fun currentTestModeLabel(): String = labelStore.testModeLabel(_uiState.value.config.testPrintMode)

    suspend fun syncDictionaryFromWorker(
        baseUrl: String,
        sessionToken: String? = null,
        domainFilter: Int? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val cleanBase = baseUrl.trim().trimEnd('/')
        if (cleanBase.isEmpty()) return@withContext false

        val endpoint = buildString {
            append(cleanBase)
            append("/api/printer/dictionary")
            if (domainFilter != null && domainFilter > 0) {
                append("?domain=")
                append(domainFilter)
            }
        }

        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 5000
                readTimeout = 5000
                setRequestProperty("Accept", "application/json")
                if (!sessionToken.isNullOrBlank()) {
                    setRequestProperty("X-Session-Token", sessionToken.trim())
                    setRequestProperty("Authorization", "Bearer ${sessionToken.trim()}")
                }
            }
            if (conn.responseCode !in 200..299) return@withContext false

            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(raw)
            if (!json.optBoolean("ok", false)) return@withContext false

            val items: JSONArray = json.optJSONArray("items") ?: return@withContext false
            labelStore.replaceFromJsonArray(items)
            refreshPreview()
            true
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun selectMode(mode: PrinterConnectionMode, usbPermissionAction: String? = null) {
        updateConfig { current ->
            current.copy(
                mode = mode,
                targetAddress = if (mode == PrinterConnectionMode.USB) current.targetAddress else "",
                deviceName = if (mode == PrinterConnectionMode.USB) current.deviceName else ""
            )
        }
        _uiState.update { state ->
            state.copy(
                devices = emptyList(),
                pendingUsbDevice = null,
                connectionState = PrinterConnectionState.BELUM_TERHUBUNG,
                statusCode = PrinterConnectionState.BELUM_TERHUBUNG.code,
                lastErrorDetail = ""
            )
        }
        if (mode == PrinterConnectionMode.USB) {
            autoDetectUsbIfNeeded(usbPermissionAction)
        }
    }

    fun autoDetectUsbIfNeeded(usbPermissionAction: String? = null) {
        val current = _uiState.value.config
        if (current.mode != PrinterConnectionMode.USB) return

        val usbDevices = usbClient.listDevices()
        if (usbDevices.isEmpty()) {
            val nextState = if (current.hasTargetConfigured()) {
                PrinterConnectionState.SIAP
            } else {
                PrinterConnectionState.BELUM_TERHUBUNG
            }
            _uiState.update {
                it.copy(
                    devices = emptyList(),
                    connectionState = nextState,
                    statusCode = nextState.code
                )
            }
            return
        }

        _uiState.update { it.copy(devices = usbDevices) }

        val matched = usbDevices.firstOrNull { it.addressOrPort == current.targetAddress }
            ?: usbDevices.firstOrNull()
            ?: return

        if (!matched.isPaired && usbPermissionAction != null) {
            if (usbClient.requestPermission(matched, usbPermissionAction)) {
                _uiState.update {
                    it.copy(
                        pendingUsbDevice = matched,
                        connectionState = PrinterConnectionState.MENUNGGU_IZIN_USB,
                        statusCode = PrinterConnectionState.MENUNGGU_IZIN_USB.code
                    )
                }
            }
            return
        }

        selectDevice(matched.copy(isPaired = true))
    }

    fun updateTarget(address: String, deviceName: String = "", lanPort: Int? = null) {
        updateConfig { current ->
            current.copy(
                targetAddress = address.trim(),
                deviceName = if (deviceName.isNotBlank()) deviceName.trim() else current.deviceName,
                lanPort = lanPort ?: current.lanPort
            )
        }
        setReadyOrDisconnected()
    }

    fun updatePaperAndCut(paperWidthMm: Int, autoCut: Boolean, testPrintMode: TestPrintMode) {
        updateConfig { current ->
            current.copy(
                paperWidthMm = if (paperWidthMm == 58 || paperWidthMm == 80) paperWidthMm else 80,
                autoCut = autoCut,
                testPrintMode = testPrintMode
            )
        }
    }

    fun updatePosLabel(posLabel: String) {
        updateConfig { current -> current.copy(posLabel = posLabel.trim()) }
    }

    fun scanDevices() {
        val mode = _uiState.value.config.mode
        _uiState.update {
            it.copy(
                isScanning = true,
                connectionState = PrinterConnectionState.MEMINDAI,
                statusCode = PrinterConnectionState.MEMINDAI.code,
                lastErrorDetail = ""
            )
        }

        val devices = when (mode) {
            PrinterConnectionMode.BLUETOOTH -> bluetoothClient.getPairedDevices()
            PrinterConnectionMode.USB -> usbClient.listDevices()
            PrinterConnectionMode.LAN -> emptyList()
        }

        val nextState = if (_uiState.value.config.hasTargetConfigured()) {
            PrinterConnectionState.SIAP
        } else {
            PrinterConnectionState.BELUM_TERHUBUNG
        }

        _uiState.update {
            it.copy(
                isScanning = false,
                devices = devices,
                connectionState = nextState,
                statusCode = nextState.code
            )
        }
    }

    fun selectDevice(device: PrinterDeviceItem, usbPermissionAction: String? = null): Boolean {
        if (device.mode == PrinterConnectionMode.USB && !device.isPaired && usbPermissionAction != null) {
            val requested = usbClient.requestPermission(device, usbPermissionAction)
            if (requested) {
                _uiState.update {
                    it.copy(
                        pendingUsbDevice = device,
                        connectionState = PrinterConnectionState.MENUNGGU_IZIN_USB,
                        statusCode = PrinterConnectionState.MENUNGGU_IZIN_USB.code
                    )
                }
            }
            return false
        }

        updateConfig { current ->
            current.copy(
                mode = device.mode,
                deviceName = device.name,
                targetAddress = device.addressOrPort
            )
        }
        _uiState.update {
            it.copy(
                pendingUsbDevice = null,
                connectionState = PrinterConnectionState.SIAP,
                statusCode = PrinterConnectionState.SIAP.code,
                lastErrorDetail = ""
            )
        }
        return true
    }

    suspend fun runTestPrint(timestampMs: Long = System.currentTimeMillis()): PrintResult {
        val config = _uiState.value.config
        val payload = EscPosBuilder.buildTestPrint(
            config = config,
            modeLabel = labelStore.modeLabel(config.mode),
            testModeLabel = labelStore.testModeLabel(config.testPrintMode),
            timestampMs = timestampMs
        )

        _uiState.update {
            it.copy(
                previewReceiptText = payload.previewText,
                connectionState = PrinterConnectionState.MENCETAK,
                statusCode = PrinterConnectionState.MENCETAK.code,
                lastErrorDetail = ""
            )
        }

        val client: ThermalPrinterClient = when (config.mode) {
            PrinterConnectionMode.LAN -> lanClient
            PrinterConnectionMode.BLUETOOTH -> bluetoothClient
            PrinterConnectionMode.USB -> usbClient
        }

        val result = client.sendTestPrint(config, payload.bytes)
        when (result) {
            is PrintResult.Success -> {
                val summary = "${result.resultCode}@${result.timestampMs}"
                configStore.recordTestResult(identity, result.timestampMs, summary)
                val updatedConfig = configStore.load(identity)
                _uiState.update {
                    it.copy(
                        config = updatedConfig,
                        connectionState = PrinterConnectionState.SIAP,
                        statusCode = PrinterConnectionState.SIAP.code,
                        lastErrorDetail = ""
                    )
                }
            }
            is PrintResult.Failure -> {
                val summary = "ERR:${result.reason.code}"
                configStore.recordTestResult(identity, result.timestampMs, summary)
                val updatedConfig = configStore.load(identity)
                _uiState.update {
                    it.copy(
                        config = updatedConfig,
                        connectionState = PrinterConnectionState.ERROR,
                        statusCode = PrinterConnectionState.ERROR.code,
                        lastErrorDetail = result.detail
                    )
                }
            }
        }
        return result
    }

    private fun updateConfig(transform: (PrinterConfig) -> PrinterConfig) {
        val next = transform(_uiState.value.config)
        configStore.save(next)
        val payload = EscPosBuilder.buildTestPrint(
            config = next,
            modeLabel = labelStore.modeLabel(next.mode),
            testModeLabel = labelStore.testModeLabel(next.testPrintMode)
        )
        _uiState.update {
            it.copy(
                config = next,
                previewReceiptText = payload.previewText
            )
        }
    }

    private fun refreshPreview() {
        val current = _uiState.value.config
        val payload = EscPosBuilder.buildTestPrint(
            config = current,
            modeLabel = labelStore.modeLabel(current.mode),
            testModeLabel = labelStore.testModeLabel(current.testPrintMode)
        )
        _uiState.update { it.copy(previewReceiptText = payload.previewText) }
    }

    private fun setReadyOrDisconnected() {
        val nextState = if (_uiState.value.config.hasTargetConfigured()) {
            PrinterConnectionState.SIAP
        } else {
            PrinterConnectionState.BELUM_TERHUBUNG
        }
        _uiState.update {
            it.copy(
                connectionState = nextState,
                statusCode = nextState.code
            )
        }
    }
}
