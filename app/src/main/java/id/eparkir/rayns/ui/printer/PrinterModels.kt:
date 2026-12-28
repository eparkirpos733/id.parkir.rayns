package id.eparkir.rayns.ui.printer

enum class PrinterConnectionMode(val domain: Int, val code: Int) {
    LAN(1, 1),
    BLUETOOTH(1, 2),
    USB(1, 3);

    companion object {
        fun fromCode(code: Int): PrinterConnectionMode =
            entries.firstOrNull { it.code == code } ?: BLUETOOTH
    }
}

enum class PrinterConnectionState(val domain: Int, val code: Int) {
    BELUM_TERHUBUNG(2, 1),
    MEMINDAI(2, 2),
    MENUNGGU_IZIN_USB(2, 3),
    SIAP(2, 4),
    MENCETAK(2, 5),
    ERROR(2, 6);

    companion object {
        fun fromCode(code: Int): PrinterConnectionState =
            entries.firstOrNull { it.code == code } ?: BELUM_TERHUBUNG
    }
}

enum class PrintFailureReason(val domain: Int, val code: Int) {
    TARGET_KOSONG(3, 1),
    IZIN_DITOLAK(3, 2),
    PERANGKAT_TIDAK_DITEMUKAN(3, 3),
    KONEKSI_GAGAL(3, 4),
    TIMEOUT(3, 5),
    GAGAL_TULIS_DATA(3, 6),
    TIDAK_DIDUKUNG(3, 7);

    companion object {
        fun fromCode(code: Int): PrintFailureReason =
            entries.firstOrNull { it.code == code } ?: KONEKSI_GAGAL
    }
}

enum class TestPrintMode(val domain: Int, val code: Int) {
    RINGKAS(4, 1),
    LENGKAP(4, 2);

    companion object {
        fun fromCode(code: Int): TestPrintMode =
            entries.firstOrNull { it.code == code } ?: LENGKAP
    }
}

enum class PrintSuccessCode(val domain: Int, val code: Int) {
    TEST_PRINT_OK(5, 1);

    companion object {
        fun fromCode(code: Int): PrintSuccessCode? =
            entries.firstOrNull { it.code == code }
    }
}

data class PrinterDictionaryEntry(
    val domain: Int,
    val domainName: String,
    val code: Int,
    val itemKey: String,
    val label: String,
    val updatedAt: String = ""
)

data class PrinterDeviceItem(
    val id: String,
    val name: String,
    val addressOrPort: String,
    val mode: PrinterConnectionMode,
    val isPaired: Boolean = false,
    val vendorId: Int? = null,
    val productId: Int? = null
)

sealed interface PrintResult {
    data class Success(
        val timestampMs: Long,
        val resultCode: Int = PrintSuccessCode.TEST_PRINT_OK.code
    ) : PrintResult

    data class Failure(
        val reason: PrintFailureReason,
        val detail: String = "",
        val timestampMs: Long = System.currentTimeMillis()
    ) : PrintResult
}

data class PrinterUiState(
    val config: PrinterConfig,
    val connectionState: PrinterConnectionState = PrinterConnectionState.BELUM_TERHUBUNG,
    val statusCode: Int = PrinterConnectionState.BELUM_TERHUBUNG.code,
    val devices: List<PrinterDeviceItem> = emptyList(),
    val isScanning: Boolean = false,
    val pendingUsbDevice: PrinterDeviceItem? = null,
    val previewReceiptText: String = "",
    val lastErrorDetail: String = ""
)

interface ThermalPrinterClient {
    val mode: PrinterConnectionMode

    suspend fun sendTestPrint(
        config: PrinterConfig,
        payload: ByteArray
    ): PrintResult
}
