package id.eparkir.rayns.printer

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import id.eparkir.rayns.model.DataStrukParkir
import id.eparkir.rayns.model.JalurPrinter
import id.eparkir.rayns.model.JenisKendaraan
import id.eparkir.rayns.model.TiketParkir
import id.eparkir.rayns.perangkat.model.KonfigurasiPrinter
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

class PrinterManager(private val context: Context) {

    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val printExecutor = Executors.newCachedThreadPool()

    fun tutupExecutor() {
        if (!printExecutor.isShutdown) {
            printExecutor.shutdownNow()
        }
    }

    private fun lebarDotsKertas(lebarKertasMm: Int): Int {
        return if (lebarKertasMm >= 80) 512 else 384
    }

    private fun lebarKarakterKertas(lebarKertasMm: Int): Int {
        return if (lebarKertasMm >= 80) 42 else 32
    }

    fun buatDataStruk(
        tiket: TiketParkir,
        jalurPrinter: JalurPrinter,
        judulStruk: String = "STRUK PARKIR",
        waktuCetak: Long = System.currentTimeMillis()
    ): DataStrukParkir {
        return DataStrukParkir(
            namaLokasi = judulStruk,
            tiket = tiket,
            jalurPrinter = jalurPrinter,
            waktuCetak = waktuCetak
        )
    }

    fun formatStruk(
        dataStruk: DataStrukParkir,
        aturanTarif: AturanTarifParkir? = null,
        lebarKertasMm: Int = 58
    ): String {
        val tiket = dataStruk.tiket
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
        val tglMasuk = sdf.format(Date(tiket.waktuMasuk))
        val tglCetak = sdf.format(Date(if (dataStruk.waktuCetak > 0L) dataStruk.waktuCetak else System.currentTimeMillis()))
        val rupiah = NumberFormat.getNumberInstance(Locale("id", "ID"))
        val jenis = runCatching { JenisKendaraan.valueOf(tiket.jenisKendaraan) }
            .getOrDefault(JenisKendaraan.MOTOR)
        val biayaTampil = if (tiket.totalBiaya > 0L) tiket.totalBiaya else jenis.tarifAwal
        val garis = "-".repeat(lebarKarakterKertas(if (lebarKertasMm > 0) lebarKertasMm else 58))

        return buildString {
            append("\u001B\u0040") // ESC @ initialize
            append("\u001B\u0061\u0001") // Center align
            if (dataStruk.namaLokasi.isNotBlank()) {
                append("${dataStruk.namaLokasi}\n")
            }
            append("TIKET PARKIR (${dataStruk.jalurPrinter.name})\n")
            append("$garis\n")
            append("\u001B\u0061\u0000") // Left align
            append("ID      : ${tiket.id.takeLast(8).uppercase()}\n")
            append("PLAT    : ${tiket.platNomor}\n")
            append("JENIS   : ${jenis.label.uppercase()}\n")
            append("MASUK   : $tglMasuk\n")
            append("CETAK   : $tglCetak\n")
            append("TARIF/J : Rp ${rupiah.format(jenis.tarifPerJam)}\n")
            append("ESTIMASI: Rp ${rupiah.format(biayaTampil)}\n")
            append("$garis\n")
            append("\u001B\u0061\u0001") // Center align

            val catatan = aturanTarif?.catatanTiketHilang?.trim().orEmpty()
            val denda = aturanTarif?.dendaTiketHilang ?: 0L

            if (catatan.isNotEmpty()) {
                append("$catatan\n")
            }
            if (denda > 0L) {
                append("Denda Tiket Hilang: Rp ${rupiah.format(denda)}\n")
            }

            append("\n\n\n")
        }
    }

    fun formatStruk(
        tiket: TiketParkir,
        judulStruk: String = "STRUK PARKIR",
        aturanTarif: AturanTarifParkir? = null,
        lebarKertasMm: Int = 58
    ): String {
        return formatStruk(
            dataStruk = buatDataStruk(
                tiket = tiket,
                jalurPrinter = JalurPrinter.USB,
                judulStruk = judulStruk
            ),
            aturanTarif = aturanTarif,
            lebarKertasMm = lebarKertasMm
        )
    }

    fun susunPayloadTeksDanBarcode(
        teksStruk: String,
        barcodeBitmap: Bitmap? = null,
        maxWidthDots: Int = 384
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40)) // ESC @ initialize
        out.write(byteArrayOf(0x1B, 0x61, 0x00)) // Left align untuk teks struk
        out.write(teksStruk.toByteArray(Charsets.UTF_8))
        out.write("\n".toByteArray(Charsets.UTF_8))

        if (barcodeBitmap != null) {
            val raster = bitmapKeEscPosRaster(barcodeBitmap, maxWidthDots)
            if (raster.isNotEmpty()) {
                out.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center align untuk QR/barcode
                out.write(raster)
                out.write("\n".toByteArray(Charsets.UTF_8))
                out.write(byteArrayOf(0x1B, 0x61, 0x00)) // Kembali left align
            }
        }

        out.write("\n\n\n\n".toByteArray(Charsets.UTF_8))
        return out.toByteArray()
    }

    private fun bitmapKeEscPosRaster(source: Bitmap, maxWidthDots: Int): ByteArray {
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 0 || srcH <= 0) return ByteArray(0)

        val targetW = ((srcW.coerceAtMost(maxWidthDots) + 7) / 8) * 8
        val ratio = targetW.toFloat() / srcW.toFloat()
        val targetH = (srcH * ratio).toInt().coerceAtLeast(1)

        val scaled = Bitmap.createScaledBitmap(source, targetW, targetH, false)
        val widthBytes = targetW / 8
        val xL = (widthBytes and 0xFF).toByte()
        val xH = ((widthBytes shr 8) and 0xFF).toByte()
        val yL = (targetH and 0xFF).toByte()
        val yH = ((targetH shr 8) and 0xFF).toByte()

        val result = ByteArrayOutputStream()
        result.write(byteArrayOf(0x1D, 0x76, 0x30, 0x00, xL, xH, yL, yH))

        for (y in 0 until targetH) {
            for (xByte in 0 until widthBytes) {
                var byteVal = 0
                for (bit in 0 until 8) {
                    val x = xByte * 8 + bit
                    val pixel = scaled.getPixel(x, y)
                    val lum = (0.299 * Color.red(pixel) +
                        0.587 * Color.green(pixel) +
                        0.114 * Color.blue(pixel))
                    if (lum < 140.0) {
                        byteVal = byteVal or (1 shl (7 - bit))
                    }
                }
                result.write(byteVal)
            }
        }
        return result.toByteArray()
    }

    fun cetakStrukSesuaiKonfigurasi(
        konfigurasi: KonfigurasiPrinter,
        tiket: TiketParkir,
        judulStruk: String = "STRUK PARKIR",
        aturanTarif: AturanTarifParkir? = null,
        barcodeBitmap: Bitmap? = null,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val jalur = if (konfigurasi.metodeKoneksi.equals("Bluetooth", ignoreCase = true)) {
            JalurPrinter.BLUETOOTH
        } else {
            JalurPrinter.USB
        }
        val lebarMm = if (konfigurasi.lebarKertasMm > 0) konfigurasi.lebarKertasMm else 58
        val maxDots = lebarDotsKertas(lebarMm)

        val dataStruk = buatDataStruk(
            tiket = tiket,
            jalurPrinter = jalur,
            judulStruk = judulStruk
        )
        val teksStruk = formatStruk(dataStruk, aturanTarif, lebarMm)

        when (jalur) {
            JalurPrinter.BLUETOOTH -> {
                val target = konfigurasi.alamatPerangkat.ifBlank { konfigurasi.namaPrinter }
                val payload = susunPayloadTeksDanBarcode(teksStruk, barcodeBitmap, maxWidthDots = maxDots)
                kirimPayloadBluetooth(payload, target.ifBlank { null }, onSukses, onGagal)
            }
            JalurPrinter.USB -> {
                val payload = susunPayloadTeksDanBarcode(teksStruk, barcodeBitmap, maxWidthDots = maxDots)
                kirimPayloadUsb(
                    payload = payload,
                    namaDefault = konfigurasi.namaPrinter.ifBlank { "USB Printer" },
                    onSukses = onSukses,
                    onGagal = onGagal
                )
            }
        }
    }

    fun cetakTeksMentahViaUsb(
        teksStruk: String,
        barcodeBitmap: Bitmap? = null,
        namaPrinterDefault: String = "USB Printer",
        lebarKertasMm: Int = 58,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val payload = susunPayloadTeksDanBarcode(
            teksStruk = teksStruk,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = lebarDotsKertas(lebarKertasMm)
        )
        kirimPayloadUsb(payload, namaPrinterDefault, onSukses, onGagal)
    }

    @SuppressLint("MissingPermission")
    fun cetakTeksMentahViaBluetooth(
        teksStruk: String,
        barcodeBitmap: Bitmap? = null,
        namaPerangkatTujuan: String? = null,
        lebarKertasMm: Int = 58,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val payload = susunPayloadTeksDanBarcode(
            teksStruk = teksStruk,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = lebarDotsKertas(lebarKertasMm)
        )
        kirimPayloadBluetooth(payload, namaPerangkatTujuan, onSukses, onGagal)
    }

    @SuppressLint("MissingPermission")
    fun cetakViaBluetooth(
        tiket: TiketParkir,
        namaPerangkatTujuan: String? = null,
        judulStruk: String = "STRUK PARKIR",
        aturanTarif: AturanTarifParkir? = null,
        lebarKertasMm: Int = 58,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val dataStruk = buatDataStruk(
            tiket = tiket,
            jalurPrinter = JalurPrinter.BLUETOOTH,
            judulStruk = judulStruk
        )
        val payload = formatStruk(dataStruk, aturanTarif, lebarKertasMm).toByteArray(Charsets.UTF_8)
        kirimPayloadBluetooth(payload, namaPerangkatTujuan, onSukses, onGagal)
    }

    fun cetakViaUsb(
        tiket: TiketParkir,
        judulStruk: String = "STRUK PARKIR",
        aturanTarif: AturanTarifParkir? = null,
        lebarKertasMm: Int = 58,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val dataStruk = buatDataStruk(
            tiket = tiket,
            jalurPrinter = JalurPrinter.USB,
            judulStruk = judulStruk
        )
        val payload = formatStruk(dataStruk, aturanTarif, lebarKertasMm).toByteArray(Charsets.UTF_8)
        kirimPayloadUsb(payload, "USB Printer", onSukses, onGagal)
    }

    @SuppressLint("MissingPermission")
    private fun kirimPayloadBluetooth(
        payload: ByteArray,
        namaPerangkatTujuan: String?,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val btManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = btManager?.adapter
        if (adapter == null) {
            onGagal("Perangkat tidak mendukung Bluetooth")
            return
        }
        if (!adapter.isEnabled) {
            onGagal("Bluetooth belum aktif")
            return
        }

        val bonded = adapter.bondedDevices?.toList().orEmpty()
        if (bonded.isEmpty()) {
            onGagal("Belum ada printer Bluetooth yang di-pair")
            return
        }

        val targetDevice: BluetoothDevice? = if (!namaPerangkatTujuan.isNullOrBlank()) {
            bonded.firstOrNull { it.address.equals(namaPerangkatTujuan, ignoreCase = true) }
                ?: bonded.firstOrNull { it.name?.contains(namaPerangkatTujuan, ignoreCase = true) == true }
        } else {
            bonded.firstOrNull()
        }

        if (targetDevice == null) {
            onGagal("Printer Bluetooth tujuan tidak ditemukan")
            return
        }

        if (printExecutor.isShutdown) return
        printExecutor.execute {
            var socket: BluetoothSocket? = null
            var out: OutputStream? = null
            try {
                val createdSocket = targetDevice.createRfcommSocketToServiceRecord(sppUuid)
                socket = createdSocket
                runCatching { adapter.cancelDiscovery() }
                createdSocket.connect()
                val output = createdSocket.outputStream
                out = output
                output.write(payload)
                output.flush()
                onSukses(targetDevice.name ?: targetDevice.address)
            } catch (e: Exception) {
                onGagal(e.localizedMessage ?: "Gagal mencetak via Bluetooth")
            } finally {
                runCatching { out?.close() }
                runCatching { socket?.close() }
            }
        }
    }

    private fun kirimPayloadUsb(
        payload: ByteArray,
        namaDefault: String,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        if (usbManager == null) {
            onGagal("Layanan USB tidak tersedia")
            return
        }

        val device: UsbDevice? = usbManager.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { idx ->
                val intf = dev.getInterface(idx)
                (0 until intf.endpointCount).any { epIdx ->
                    val ep = intf.getEndpoint(epIdx)
                    ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                        ep.direction == UsbConstants.USB_DIR_OUT
                }
            }
        }

        if (device == null) {
            onGagal("Printer USB tidak terdeteksi")
            return
        }

        if (!usbManager.hasPermission(device)) {
            onGagal("Izin USB belum diberikan untuk ${device.deviceName}")
            return
        }

        if (printExecutor.isShutdown) return
        printExecutor.execute {
            var connection: UsbDeviceConnection? = null
            var claimedInterface: UsbInterface? = null
            try {
                var targetInterface: UsbInterface? = null
                var targetEndpoint: UsbEndpoint? = null

                for (idx in 0 until device.interfaceCount) {
                    val intf = device.getInterface(idx)
                    for (epIdx in 0 until intf.endpointCount) {
                        val ep = intf.getEndpoint(epIdx)
                        if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK &&
                            ep.direction == UsbConstants.USB_DIR_OUT
                        ) {
                            targetInterface = intf
                            targetEndpoint = ep
                            break
                        }
                    }
                    if (targetEndpoint != null) break
                }

                if (targetInterface == null || targetEndpoint == null) {
                    onGagal("Endpoint cetak USB tidak ditemukan")
                    return@execute
                }

                val openedConnection = usbManager.openDevice(device)
                if (openedConnection == null || !openedConnection.claimInterface(targetInterface, true)) {
                    openedConnection?.close()
                    onGagal("Gagal membuka koneksi USB printer")
                    return@execute
                }

                connection = openedConnection
                claimedInterface = targetInterface

                val sent = openedConnection.bulkTransfer(targetEndpoint, payload, payload.size, 5000)
                if (sent < 0) {
                    onGagal("Gagal mengirim data cetak ke USB printer")
                } else {
                    onSukses(device.productName?.takeIf { it.isNotBlank() } ?: device.deviceName.ifBlank { namaDefault })
                }
            } catch (e: Exception) {
                onGagal(e.localizedMessage ?: "Gagal mencetak via USB")
            } finally {
                val activeConnection = connection
                val activeInterface = claimedInterface
                if (activeConnection != null) {
                    if (activeInterface != null) {
                        runCatching { activeConnection.releaseInterface(activeInterface) }
                    }
                    runCatching { activeConnection.close() }
                }
            }
        }
    }
}
