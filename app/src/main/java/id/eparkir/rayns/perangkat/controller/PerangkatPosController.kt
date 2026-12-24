package id.eparkir.rayns.perangkat.controller

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import id.eparkir.rayns.model.JenisKendaraan
import id.eparkir.rayns.model.TiketParkir
import id.eparkir.rayns.perangkat.model.KonfigurasiPrinter
import id.eparkir.rayns.printer.PrinterManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class OpsiPerangkatBluetooth(
    val label: String,
    val nama: String,
    val alamat: String,
    val aktifTerhubung: Boolean
)

class PerangkatPosController {

    fun namaTerminalPos(): String {
        return "${Build.MANUFACTURER} ${Build.MODEL}".trim()
    }

    fun cariPerangkatUsb(context: Context): UsbDevice? {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return null
        return usbManager.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { idx ->
                val intf = dev.getInterface(idx)
                (0 until intf.endpointCount).any { epIdx ->
                    val ep = intf.getEndpoint(epIdx)
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                        ep.direction == UsbConstants.USB_DIR_OUT
                }
            }
        } ?: usbManager.deviceList.values.firstOrNull()
    }

    fun namaPerangkatUsb(device: UsbDevice): String {
        return device.productName?.takeIf { it.isNotBlank() }
            ?: device.deviceName.ifBlank { "USB Printer (${device.vendorId}:${device.productId})" }
    }

    fun punyaIzinUsb(context: Context, device: UsbDevice): Boolean {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return false
        return usbManager.hasPermission(device)
    }

    fun mintaIzinUsb(context: Context, device: UsbDevice, actionIzin: String) {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return
        val intent = Intent(actionIzin).apply {
            setPackage(context.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val requestCode = device.deviceId.takeIf { it > 0 } ?: 0
        val pendingIntent = PendingIntent.getBroadcast(context, requestCode, intent, flags)
        usbManager.requestPermission(device, pendingIntent)
    }

    fun punyaIzinBluetooth(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT
        ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    fun daftarPerangkatBluetoothAktif(context: Context): List<OpsiPerangkatBluetooth> {
        if (!punyaIzinBluetooth(context)) return emptyList()
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager ?: return emptyList()
        val adapter: BluetoothAdapter? = btManager.adapter
        if (adapter == null || !adapter.isEnabled) return emptyList()

        val connectedAddresses = mutableSetOf<String>()
        runCatching {
            val connectedDevices = btManager.getConnectedDevices(BluetoothProfile.GATT)
            connectedDevices.forEach { dev -> connectedAddresses.add(dev.address) }
        }
        runCatching {
            val a2dpDevices = btManager.getConnectedDevices(BluetoothProfile.A2DP)
            a2dpDevices.forEach { dev -> connectedAddresses.add(dev.address) }
        }
        runCatching {
            val headsetDevices = btManager.getConnectedDevices(BluetoothProfile.HEADSET)
            headsetDevices.forEach { dev -> connectedAddresses.add(dev.address) }
        }

        val bondedList: List<BluetoothDevice> = adapter.bondedDevices?.toList().orEmpty()
        return bondedList.map { device ->
            val nama = device.name?.takeIf { it.isNotBlank() } ?: "Perangkat Bluetooth"
            val alamat = device.address.orEmpty()
            val isConnected = connectedAddresses.contains(alamat)
            val penandaAktif = if (isConnected) "[AKTIF]" else "[PAIRED]"
            OpsiPerangkatBluetooth(
                label = "$penandaAktif $nama ($alamat)",
                nama = nama,
                alamat = alamat,
                aktifTerhubung = isConnected
            )
        }.sortedByDescending { it.aktifTerhubung }
    }

    fun cetakUjiCobaUsb(
        context: Context,
        printer: KonfigurasiPrinter,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val now = System.currentTimeMillis()
        val jenisEnum = when {
            printer.lebarKertasMm >= 80 -> JenisKendaraan.MOBIL
            else -> JenisKendaraan.MOTOR
        }
        val tiketUji = TiketParkir(
            id = "UJI-${now.toString().takeLast(6)}",
            platNomor = "TEST-PRINT",
            jenisKendaraan = jenisEnum.name,
            waktuMasuk = now,
            totalBiaya = jenisEnum.tarifAwal
        )
        PrinterManager(context).cetakViaUsb(
            tiket = tiketUji,
            judulStruk = "UJI CETAK PRINTER",
            onSukses = onSukses,
            onGagal = onGagal
        )
    }

    fun cetakUjiCobaSesuaiKonfigurasi(
        context: Context,
        printer: KonfigurasiPrinter,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val lebarMm = printer.lebarKertasMm.takeIf { it > 0 } ?: 58
        if (printer.metodeKoneksi.contains("bluetooth", ignoreCase = true)) {
            val target = printer.alamatPerangkat.ifBlank { printer.namaPrinter }.ifBlank { null }
            PrinterManager(context).cetakTeksMentahViaBluetooth(
                teksStruk = buatTeksUjiCetak(printer),
                namaPerangkatTujuan = target,
                lebarKertasMm = lebarMm,
                onSukses = onSukses,
                onGagal = onGagal
            )
        } else {
            cetakUjiCobaUsb(context, printer, onSukses, onGagal)
        }
    }

    fun buatTeksUjiCetak(printer: KonfigurasiPrinter): String {
        val waktu = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).format(Date())
        val lebarKertasLabel = if (printer.lebarKertasMm > 0) "${printer.lebarKertasMm} mm" else "58 mm"
        val panjangGaris = if (printer.lebarKertasMm >= 80) 42 else 32
        val pemisah = "-".repeat(panjangGaris)

        return buildString {
            appendLine("UJI CETAK PRINTER THERMAL")
            appendLine(pemisah)
            appendLine("Waktu   : $waktu")
            appendLine("Terminal: ${namaTerminalPos()}")
            appendLine("Printer : ${printer.namaPrinter.ifBlank { "Belum dipilih" }}")
            appendLine("Koneksi : ${printer.metodeKoneksi.ifBlank { "USB / Serial" }}")
            appendLine("Target  : ${printer.alamatPerangkat.ifBlank { "-" }}")
            appendLine("Kertas  : $lebarKertasLabel")
            appendLine("Status  : ${printer.statusKoneksi.ifBlank { "Belum diatur" }}")
            appendLine(pemisah)
        }.trimEnd()
    }
}
