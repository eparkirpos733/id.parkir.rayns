package id.eparkir.rayns.ui.printer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.util.UUID

class BluetoothPrinterClient(
    context: Context
) : ThermalPrinterClient {

    private val appContext = context.applicationContext
    override val mode: PrinterConnectionMode = PrinterConnectionMode.BLUETOOTH

    @SuppressLint("MissingPermission")
    fun getPairedDevices(): List<PrinterDeviceItem> {
        if (!hasConnectPermission()) return emptyList()
        val adapter = getAdapter() ?: return emptyList()
        return runCatching {
            adapter.bondedDevices
                ?.map { device ->
                    PrinterDeviceItem(
                        id = device.address,
                        name = device.name?.takeIf { it.isNotBlank() } ?: device.address,
                        addressOrPort = device.address,
                        mode = PrinterConnectionMode.BLUETOOTH,
                        isPaired = true
                    )
                }
                ?.sortedBy { it.name.lowercase() }
                ?: emptyList()
        }.getOrElse { emptyList() }
    }

    @SuppressLint("MissingPermission")
    override suspend fun sendTestPrint(
        config: PrinterConfig,
        payload: ByteArray
    ): PrintResult = withContext(Dispatchers.IO) {
        val mac = config.targetAddress.trim().uppercase()
        if (mac.isEmpty()) {
            return@withContext PrintResult.Failure(
                reason = PrintFailureReason.TARGET_KOSONG
            )
        }
        if (!hasConnectPermission()) {
            return@withContext PrintResult.Failure(
                reason = PrintFailureReason.IZIN_DITOLAK,
                detail = Manifest.permission.BLUETOOTH_CONNECT
            )
        }

        val adapter = getAdapter()
            ?: return@withContext PrintResult.Failure(
                reason = PrintFailureReason.TIDAK_DIDUKUNG
            )

        if (!adapter.isEnabled) {
            return@withContext PrintResult.Failure(
                reason = PrintFailureReason.KONEKSI_GAGAL,
                detail = "BLUETOOTH_OFF"
            )
        }

        val device: BluetoothDevice = try {
            adapter.getRemoteDevice(mac)
        } catch (e: IllegalArgumentException) {
            return@withContext PrintResult.Failure(
                reason = PrintFailureReason.PERANGKAT_TIDAK_DITEMUKAN,
                detail = e.message.orEmpty()
            )
        }

        runCatching { adapter.cancelDiscovery() }

        var socket: BluetoothSocket? = null
        try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            socket.outputStream.use { out ->
                out.write(payload)
                out.flush()
            }
            PrintResult.Success(
                timestampMs = System.currentTimeMillis(),
                resultCode = PrintSuccessCode.TEST_PRINT_OK.code
            )
        } catch (e: IOException) {
            PrintResult.Failure(
                reason = PrintFailureReason.KONEKSI_GAGAL,
                detail = e.message.orEmpty()
            )
        } catch (e: SecurityException) {
            PrintResult.Failure(
                reason = PrintFailureReason.IZIN_DITOLAK,
                detail = e.message.orEmpty()
            )
        } finally {
            runCatching { socket?.close() }
        }
    }

    private fun hasConnectPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun getAdapter(): BluetoothAdapter? {
        val manager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        return manager?.adapter
    }

    companion object {
        private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
