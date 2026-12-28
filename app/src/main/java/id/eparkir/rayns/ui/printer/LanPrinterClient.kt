package id.eparkir.rayns.ui.printer

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException

class LanPrinterClient(
    private val connectTimeoutMs: Int = 4000,
    private val writeTimeoutMs: Int = 4000
) : ThermalPrinterClient {

    override val mode: PrinterConnectionMode = PrinterConnectionMode.LAN

    override suspend fun sendTestPrint(
        config: PrinterConfig,
        payload: ByteArray
    ): PrintResult = withContext(Dispatchers.IO) {
        val host = config.targetAddress.trim()
        val port = config.lanPort
        if (host.isEmpty() || port !in 1..65535) {
            return@withContext PrintResult.Failure(
                reason = PrintFailureReason.TARGET_KOSONG,
                detail = "$host:$port"
            )
        }

        val socket = Socket()
        try {
            socket.soTimeout = writeTimeoutMs
            socket.connect(InetSocketAddress(host, port), connectTimeoutMs)
            socket.getOutputStream().use { out ->
                out.write(payload)
                out.flush()
            }
            PrintResult.Success(
                timestampMs = System.currentTimeMillis(),
                resultCode = PrintSuccessCode.TEST_PRINT_OK.code
            )
        } catch (_: SocketTimeoutException) {
            PrintResult.Failure(
                reason = PrintFailureReason.TIMEOUT,
                detail = "$host:$port"
            )
        } catch (e: Exception) {
            PrintResult.Failure(
                reason = PrintFailureReason.KONEKSI_GAGAL,
                detail = e.message.orEmpty()
            )
        } finally {
            runCatching { socket.close() }
        }
    }
}
