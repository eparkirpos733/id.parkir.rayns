package id.eparkir.rayns.ui.printer

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UsbPrinterClient(
    context: Context
) : ThermalPrinterClient {

    private val appContext = context.applicationContext
    private val usbManager = appContext.getSystemService(Context.USB_SERVICE) as UsbManager

    override val mode: PrinterConnectionMode = PrinterConnectionMode.USB

    fun listDevices(): List<PrinterDeviceItem> =
        usbManager.deviceList.values
            .map { dev ->
                PrinterDeviceItem(
                    id = dev.deviceName,
                    name = dev.productName?.takeIf { it.isNotBlank() } ?: dev.deviceName,
                    addressOrPort = dev.deviceName,
                    mode = PrinterConnectionMode.USB,
                    isPaired = usbManager.hasPermission(dev),
                    vendorId = dev.vendorId,
                    productId = dev.productId
                )
            }
            .sortedBy { it.name.lowercase() }

    fun requestPermission(device: PrinterDeviceItem, action: String): Boolean {
        val target = findDevice(device) ?: return false
        val intent = Intent(action).setPackage(appContext.packageName)
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(appContext, 0, intent, flags)
        usbManager.requestPermission(target, pendingIntent)
        return true
    }

    override suspend fun sendTestPrint(
        config: PrinterConfig,
        payload: ByteArray
    ): PrintResult = withContext(Dispatchers.IO) {
        val targetDevice = findDeviceByConfig(config)
            ?: return@withContext PrintResult.Failure(
                reason = PrintFailureReason.PERANGKAT_TIDAK_DITEMUKAN,
                detail = config.targetAddress.ifBlank { config.deviceName }
            )

        if (!usbManager.hasPermission(targetDevice)) {
            return@withContext PrintResult.Failure(
                reason = PrintFailureReason.IZIN_DITOLAK,
                detail = targetDevice.deviceName
            )
        }

        val resolved = findBulkOutEndpoint(targetDevice)
            ?: return@withContext PrintResult.Failure(
                reason = PrintFailureReason.TIDAK_DIDUKUNG,
                detail = targetDevice.deviceName
            )

        val (usbInterface, endpoint) = resolved
        val connection = usbManager.openDevice(targetDevice)
            ?: return@withContext PrintResult.Failure(
                reason = PrintFailureReason.KONEKSI_GAGAL,
                detail = targetDevice.deviceName
            )

        try {
            if (!connection.claimInterface(usbInterface, true)) {
                return@withContext PrintResult.Failure(
                    reason = PrintFailureReason.KONEKSI_GAGAL,
                    detail = "CLAIM_INTERFACE_FAILED"
                )
            }

            var offset = 0
            while (offset < payload.size) {
                val chunkLen = minOf(payload.size - offset, endpoint.maxPacketSize.coerceAtLeast(64))
                val written = connection.bulkTransfer(
                    endpoint,
                    payload,
                    offset,
                    chunkLen,
                    4000
                )
                if (written < 0) {
                    return@withContext PrintResult.Failure(
                        reason = PrintFailureReason.GAGAL_TULIS_DATA,
                        detail = "written=$written"
                    )
                }
                offset += written
            }

            PrintResult.Success(
                timestampMs = System.currentTimeMillis(),
                resultCode = PrintSuccessCode.TEST_PRINT_OK.code
            )
        } finally {
            runCatching { connection.releaseInterface(usbInterface) }
            runCatching { connection.close() }
        }
    }

    private fun findDevice(item: PrinterDeviceItem): UsbDevice? =
        usbManager.deviceList.values.firstOrNull { dev ->
            dev.deviceName == item.addressOrPort ||
                (item.vendorId != null && item.productId != null &&
                    dev.vendorId == item.vendorId && dev.productId == item.productId)
        }

    private fun findDeviceByConfig(config: PrinterConfig): UsbDevice? {
        val target = config.targetAddress.trim()
        val devName = config.deviceName.trim()
        return usbManager.deviceList.values.firstOrNull { dev ->
            (target.isNotEmpty() && (dev.deviceName == target || dev.deviceName.endsWith(target))) ||
                (devName.isNotEmpty() && dev.productName?.equals(devName, ignoreCase = true) == true)
        } ?: usbManager.deviceList.values.firstOrNull { it.interfaceCount > 0 && findBulkOutEndpoint(it) != null }
    }

    private fun findBulkOutEndpoint(device: UsbDevice): Pair<UsbInterface, UsbEndpoint>? {
        for (i in 0 until device.interfaceCount) {
            val intf = device.getInterface(i)
            for (e in 0 until intf.endpointCount) {
                val ep = intf.getEndpoint(e)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                    ep.direction == UsbConstants.USB_DIR_OUT
                ) {
                    return intf to ep
                }
            }
        }
        return null
    }
}
