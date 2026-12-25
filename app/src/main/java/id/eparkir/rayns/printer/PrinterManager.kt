package id.eparkir.rayns.printer

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbDeviceConnection
import android.hardware.usb.UsbEndpoint
import android.hardware.usb.UsbInterface
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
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
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

data class DataStrukKeluarParkir(
    val idTransaksi: String,
    val platNomor: String,
    val jenisKendaraan: String,
    val waktuMasukMillis: Long,
    val waktuKeluarMillis: Long,
    val totalBiaya: Long,
    val dibayar: Long = 0L,
    val kembalian: Long = 0L,
    val metodePembayaran: String = "TUNAI",
    val kodeGate: String = "",
    val namaLokasi: String = "E-PARKIR POS",
    val catatan: String = ""
)

class PrinterManager(private val context: Context) {

    data class BarisCetakEscPos(
        val teks: String,
        val bold: Boolean = false
    )

    private val appContext: Context = context.applicationContext
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private var printExecutor: ExecutorService = Executors.newCachedThreadPool()

    companion object {
        const val ACTION_USB_PERMISSION = "id.eparkir.rayns.USB_PERMISSION"
        private const val USB_CHUNK_SIZE = 4096

        private val socketLock = Any()
        @Volatile
        private var sharedSocket: BluetoothSocket? = null
        @Volatile
        private var sharedAddress: String? = null
        @Volatile
        private var lastConnectAttemptMs: Long = 0L
    }

    @Synchronized
    private fun submitPrintTask(task: () -> Unit) {
        if (printExecutor.isShutdown || printExecutor.isTerminated) {
            printExecutor = Executors.newCachedThreadPool()
        }
        printExecutor.execute(task)
    }

    @Synchronized
    fun tutupExecutor() {
        if (!printExecutor.isShutdown) {
            printExecutor.shutdownNow()
        }
    }

    fun tutupSocketBluetoothShared() {
        synchronized(socketLock) {
            runCatching { sharedSocket?.outputStream?.close() }
            runCatching { sharedSocket?.close() }
            sharedSocket = null
            sharedAddress = null
        }
    }

    fun cariPerangkatUsb(): UsbDevice? {
        val usbManager = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return null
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

    fun punyaIzinUsb(device: UsbDevice): Boolean {
        val usbManager = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return false
        return usbManager.hasPermission(device)
    }

    fun mintaIzinUsb(device: UsbDevice, actionIzin: String = ACTION_USB_PERMISSION) {
        val usbManager = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return
        val intent = Intent(actionIzin).apply {
            setPackage(appContext.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val requestCode = device.deviceId.takeIf { it > 0 } ?: 0
        val pendingIntent = PendingIntent.getBroadcast(appContext, requestCode, intent, flags)
        usbManager.requestPermission(device, pendingIntent)
    }

    private fun punyaIzinBluetoothConnect(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    private fun lebarDotsKertas(lebarKertasMm: Int): Int = if (lebarKertasMm >= 80) 576 else 384

    private fun lebarKarakterKertas(lebarKertasMm: Int): Int = if (lebarKertasMm >= 80) 48 else 32

    private fun formatDurasi(masukMillis: Long, keluarMillis: Long): String {
        if (masukMillis <= 0L || keluarMillis <= masukMillis) return "0j 0m"
        val totalMenit = (keluarMillis - masukMillis) / 60_000L
        val jam = totalMenit / 60L
        val menit = totalMenit % 60L
        return "${jam}j ${menit}m"
    }

    private fun bersihkanTeksThermal(raw: String): String {
        return raw
            .replace("\u001B\u0040", "")
            .replace(Regex("\u001B\u0061."), "")
            .replace("→", "->")
            .replace("•", "*")
            .replace("—", "-")
            .replace("–", "-")
            .replace("°", " deg")
            .replace("×", "x")
            .replace("\r\n", "\n")
            .replace('\r', '\n')
            .map { ch ->
                if (ch == '\n' || ch == '\t' || ch.code in 0x20..0x7E) ch else '?'
            }
            .joinToString("")
    }

    fun formatStrukMasuk(
        tiket: TiketParkir,
        namaLokasi: String = "E-PARKIR POS",
        kodeGate: String = "",
        aturanTarif: AturanTarifParkir? = null,
        lebarKertasMm: Int = 58
    ): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
        val tglMasuk = sdf.format(Date(if (tiket.waktuMasuk > 0L) tiket.waktuMasuk else System.currentTimeMillis()))
        val rupiah = NumberFormat.getNumberInstance(Locale("id", "ID"))
        val jenis = runCatching { JenisKendaraan.valueOf(tiket.jenisKendaraan.uppercase(Locale.ROOT)) }
            .getOrDefault(JenisKendaraan.MOTOR)
        val lebarEfektif = if (lebarKertasMm > 0) lebarKertasMm else 58
        val garis = "-".repeat(lebarKarakterKertas(lebarEfektif))

        return buildString {
            append("\u001B\u0040")
            append("\u001B\u0061\u0001")
            if (namaLokasi.isNotBlank()) append("${namaLokasi.trim()}\n")
            append("STRUK TIKET MASUK\n")
            if (kodeGate.isNotBlank()) append("GATE: ${kodeGate.trim()}\n")
            append("$garis\n")
            append("\u001B\u0061\u0000")
            append("TIKET   : ${tiket.id.takeLast(10).uppercase()}\n")
            append("PLAT    : ${tiket.platNomor.ifBlank { "-" }}\n")
            append("JENIS   : ${jenis.label.uppercase(Locale.ROOT)}\n")
            append("MASUK   : $tglMasuk\n")
            append("TARIF/J : Rp ${rupiah.format(jenis.tarifPerJam)}\n")
            append("$garis\n")
            append("\u001B\u0061\u0001")
            append("Simpan struk ini saat keluar\n")
            val catatan = aturanTarif?.catatanTiketHilang?.trim().orEmpty()
            val denda = aturanTarif?.dendaTiketHilang ?: 0L
            if (catatan.isNotEmpty()) append("$catatan\n")
            if (denda > 0L) append("Denda Tiket Hilang: Rp ${rupiah.format(denda)}\n")
            append("\n\n\n")
        }
    }

    fun formatStrukKeluar(
        data: DataStrukKeluarParkir,
        lebarKertasMm: Int = 58
    ): String {
        val sdf = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
        val rupiah = NumberFormat.getNumberInstance(Locale("id", "ID"))
        val tglMasuk = if (data.waktuMasukMillis > 0L) sdf.format(Date(data.waktuMasukMillis)) else "-"
        val tglKeluar = sdf.format(Date(if (data.waktuKeluarMillis > 0L) data.waktuKeluarMillis else System.currentTimeMillis()))
        val durasi = formatDurasi(data.waktuMasukMillis, data.waktuKeluarMillis)
        val lebarEfektif = if (lebarKertasMm > 0) lebarKertasMm else 58
        val garis = "-".repeat(lebarKarakterKertas(lebarEfektif))

        val dibayarEfektif = if (data.dibayar > 0L) data.dibayar else data.totalBiaya
        val kembalianEfektif = if (data.kembalian > 0L) data.kembalian else (dibayarEfektif - data.totalBiaya).coerceAtLeast(0L)

        return buildString {
            append("\u001B\u0040")
            append("\u001B\u0061\u0001")
            if (data.namaLokasi.isNotBlank()) append("${data.namaLokasi.trim()}\n")
            append("STRUK PARKIR KELUAR\n")
            if (data.kodeGate.isNotBlank()) append("GATE: ${data.kodeGate.trim()}\n")
            append("$garis\n")
            append("\u001B\u0061\u0000")
            append("ID      : ${data.idTransaksi.takeLast(10).uppercase()}\n")
            append("PLAT    : ${data.platNomor.ifBlank { "-" }}\n")
            append("JENIS   : ${data.jenisKendaraan.ifBlank { "Motor" }.uppercase(Locale.ROOT)}\n")
            append("MASUK   : $tglMasuk\n")
            append("KELUAR  : $tglKeluar\n")
            append("DURASI  : $durasi\n")
            append("BAYAR   : ${data.metodePembayaran.ifBlank { "TUNAI" }}\n")
            append("$garis\n")
            append("TOTAL   : Rp ${rupiah.format(data.totalBiaya)}\n")
            append("TUNAI/IN: Rp ${rupiah.format(dibayarEfektif)}\n")
            append("KEMBALI : Rp ${rupiah.format(kembalianEfektif)}\n")
            append("$garis\n")
            append("\u001B\u0061\u0001")
            if (data.catatan.isNotBlank()) append("${data.catatan.trim()}\n")
            append("Terima kasih atas kunjungan Anda\n")
            append("\n\n\n")
        }
    }

    fun cetakStrukMasuk(
        konfigurasi: KonfigurasiPrinter,
        tiket: TiketParkir,
        namaLokasi: String = "E-PARKIR POS",
        kodeGate: String = "",
        aturanTarif: AturanTarifParkir? = null,
        barcodeBitmap: Bitmap? = null,
        mintaIzinUsbOtomatis: Boolean = true,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val lebarMm = if (konfigurasi.lebarKertasMm > 0) konfigurasi.lebarKertasMm else 58
        val teks = formatStrukMasuk(tiket, namaLokasi, kodeGate, aturanTarif, lebarMm)
        val payload = susunPayloadStruk(
            teksStruk = teks,
            logoBitmap = null,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = lebarDotsKertas(lebarMm)
        )
        kirimSesuaiKonfigurasi(konfigurasi, payload, mintaIzinUsbOtomatis, onSukses, onGagal)
    }

    fun cetakStrukKeluar(
        konfigurasi: KonfigurasiPrinter,
        data: DataStrukKeluarParkir,
        barcodeBitmap: Bitmap? = null,
        mintaIzinUsbOtomatis: Boolean = true,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val lebarMm = if (konfigurasi.lebarKertasMm > 0) konfigurasi.lebarKertasMm else 58
        val teks = formatStrukKeluar(data, lebarMm)
        val payload = susunPayloadStruk(
            teksStruk = teks,
            logoBitmap = null,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = lebarDotsKertas(lebarMm)
        )
        kirimSesuaiKonfigurasi(konfigurasi, payload, mintaIzinUsbOtomatis, onSukses, onGagal)
    }

    fun cetakBarisTerformat(
        konfigurasi: KonfigurasiPrinter,
        barisList: List<BarisCetakEscPos>,
        barcodeBitmap: Bitmap? = null,
        logoBitmap: Bitmap? = null,
        mintaIzinUsbOtomatis: Boolean = true,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val lebarMm = if (konfigurasi.lebarKertasMm > 0) konfigurasi.lebarKertasMm else 58
        val payload = susunPayloadStrukTerformat(
            barisList = barisList,
            logoBitmap = logoBitmap,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = lebarDotsKertas(lebarMm)
        )
        kirimSesuaiKonfigurasi(konfigurasi, payload, mintaIzinUsbOtomatis, onSukses, onGagal)
    }

    private fun kirimSesuaiKonfigurasi(
        konfigurasi: KonfigurasiPrinter,
        payload: ByteArray,
        mintaIzinUsbOtomatis: Boolean,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        if (konfigurasi.metodeKoneksi.contains("bluetooth", ignoreCase = true) ||
            konfigurasi.metodeKoneksi.equals("BT", ignoreCase = true)
        ) {
            val target = konfigurasi.alamatPerangkat.ifBlank { konfigurasi.namaPrinter }.ifBlank { null }
            kirimPayloadBluetooth(payload, target, onSukses, onGagal)
        } else {
            kirimPayloadUsb(
                payload = payload,
                namaDefault = konfigurasi.namaPrinter.ifBlank { "USB Printer" },
                mintaIzinOtomatis = mintaIzinUsbOtomatis,
                onSukses = onSukses,
                onGagal = onGagal
            )
        }
    }

    fun buatDataStruk(
        tiket: TiketParkir,
        jalurPrinter: JalurPrinter,
        judulStruk: String = "STRUK PARKIR",
        waktuCetak: Long = System.currentTimeMillis()
    ): DataStrukParkir = DataStrukParkir(
        namaLokasi = judulStruk,
        tiket = tiket,
        jalurPrinter = jalurPrinter,
        waktuCetak = waktuCetak
    )

    fun formatStruk(
        dataStruk: DataStrukParkir,
        aturanTarif: AturanTarifParkir? = null,
        lebarKertasMm: Int = 58
    ): String = formatStrukMasuk(
        tiket = dataStruk.tiket,
        namaLokasi = dataStruk.namaLokasi,
        aturanTarif = aturanTarif,
        lebarKertasMm = lebarKertasMm
    )

    fun susunPayloadStruk(
        teksStruk: String,
        logoBitmap: Bitmap? = null,
        barcodeBitmap: Bitmap? = null,
        maxWidthDots: Int = 384
    ): ByteArray {
        val baris = bersihkanTeksThermal(teksStruk).lines().map { BarisCetakEscPos(it, bold = false) }
        return susunPayloadStrukTerformat(
            barisList = baris,
            logoBitmap = logoBitmap,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = maxWidthDots
        )
    }

    fun susunPayloadStrukTerformat(
        barisList: List<BarisCetakEscPos>,
        logoBitmap: Bitmap? = null,
        barcodeBitmap: Bitmap? = null,
        maxWidthDots: Int = 384
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(byteArrayOf(0x1B, 0x40))

        if (logoBitmap != null) {
            val rasterLogo = bitmapKeEscPosRaster(logoBitmap, maxWidthDots)
            if (rasterLogo.isNotEmpty()) {
                out.write(byteArrayOf(0x1B, 0x61, 0x01))
                out.write(rasterLogo)
                out.write("\n".toByteArray(Charsets.US_ASCII))
            }
        }

        out.write(byteArrayOf(0x1B, 0x61, 0x00))
        var boldAktif = false
        for (baris in barisList) {
            if (baris.bold != boldAktif) {
                out.write(byteArrayOf(0x1B, 0x45, if (baris.bold) 0x01 else 0x00))
                boldAktif = baris.bold
            }
            val bersih = bersihkanTeksThermal(baris.teks)
            out.write(bersih.toByteArray(Charsets.US_ASCII))
            out.write("\n".toByteArray(Charsets.US_ASCII))
        }
        if (boldAktif) {
            out.write(byteArrayOf(0x1B, 0x45, 0x00))
        }

        if (barcodeBitmap != null) {
            val rasterBarcode = bitmapKeEscPosRaster(barcodeBitmap, maxWidthDots)
            if (rasterBarcode.isNotEmpty()) {
                out.write(byteArrayOf(0x1B, 0x61, 0x01))
                out.write(rasterBarcode)
                out.write("\n".toByteArray(Charsets.US_ASCII))
                out.write(byteArrayOf(0x1B, 0x61, 0x00))
            }
        }

        out.write("\n\n\n\n".toByteArray(Charsets.US_ASCII))
        return out.toByteArray()
    }

    fun susunPayloadTeksDanBarcode(
        teksStruk: String,
        barcodeBitmap: Bitmap? = null,
        maxWidthDots: Int = 384
    ): ByteArray = susunPayloadStruk(
        teksStruk = teksStruk,
        logoBitmap = null,
        barcodeBitmap = barcodeBitmap,
        maxWidthDots = maxWidthDots
    )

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
        try {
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
        } finally {
            if (scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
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
        mintaIzinUsbOtomatis: Boolean = true,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        cetakStrukMasuk(
            konfigurasi = konfigurasi,
            tiket = tiket,
            namaLokasi = judulStruk,
            aturanTarif = aturanTarif,
            barcodeBitmap = barcodeBitmap,
            mintaIzinUsbOtomatis = mintaIzinUsbOtomatis,
            onSukses = onSukses,
            onGagal = onGagal
        )
    }

    fun cetakBarisViaUsb(
        barisList: List<BarisCetakEscPos>,
        barcodeBitmap: Bitmap? = null,
        logoBitmap: Bitmap? = null,
        namaPrinterDefault: String = "USB Printer",
        lebarKertasMm: Int = 58,
        mintaIzinUsbOtomatis: Boolean = true,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val payload = susunPayloadStrukTerformat(
            barisList = barisList,
            logoBitmap = logoBitmap,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = lebarDotsKertas(lebarKertasMm)
        )
        kirimPayloadUsb(payload, namaPrinterDefault, mintaIzinUsbOtomatis, onSukses, onGagal)
    }

    @SuppressLint("MissingPermission")
    fun cetakBarisViaBluetooth(
        barisList: List<BarisCetakEscPos>,
        barcodeBitmap: Bitmap? = null,
        logoBitmap: Bitmap? = null,
        namaPerangkatTujuan: String? = null,
        lebarKertasMm: Int = 58,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val payload = susunPayloadStrukTerformat(
            barisList = barisList,
            logoBitmap = logoBitmap,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = lebarDotsKertas(lebarKertasMm)
        )
        kirimPayloadBluetooth(payload, namaPerangkatTujuan, onSukses, onGagal)
    }

    fun cetakTeksMentahViaUsb(
        teksStruk: String,
        barcodeBitmap: Bitmap? = null,
        logoBitmap: Bitmap? = null,
        namaPrinterDefault: String = "USB Printer",
        lebarKertasMm: Int = 58,
        mintaIzinUsbOtomatis: Boolean = true,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val payload = susunPayloadStruk(
            teksStruk = teksStruk,
            logoBitmap = logoBitmap,
            barcodeBitmap = barcodeBitmap,
            maxWidthDots = lebarDotsKertas(lebarKertasMm)
        )
        kirimPayloadUsb(payload, namaPrinterDefault, mintaIzinUsbOtomatis, onSukses, onGagal)
    }

    @SuppressLint("MissingPermission")
    fun cetakTeksMentahViaBluetooth(
        teksStruk: String,
        barcodeBitmap: Bitmap? = null,
        logoBitmap: Bitmap? = null,
        namaPerangkatTujuan: String? = null,
        lebarKertasMm: Int = 58,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val payload = susunPayloadStruk(
            teksStruk = teksStruk,
            logoBitmap = logoBitmap,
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
        val teks = formatStrukMasuk(tiket, judulStruk, aturanTarif = aturanTarif, lebarKertasMm = lebarKertasMm)
        val payload = susunPayloadStruk(teksStruk = teks, maxWidthDots = lebarDotsKertas(lebarKertasMm))
        kirimPayloadBluetooth(payload, namaPerangkatTujuan, onSukses, onGagal)
    }

    fun cetakViaUsb(
        tiket: TiketParkir,
        judulStruk: String = "STRUK PARKIR",
        aturanTarif: AturanTarifParkir? = null,
        lebarKertasMm: Int = 58,
        mintaIzinUsbOtomatis: Boolean = true,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val teks = formatStrukMasuk(tiket, judulStruk, aturanTarif = aturanTarif, lebarKertasMm = lebarKertasMm)
        val payload = susunPayloadStruk(teksStruk = teks, maxWidthDots = lebarDotsKertas(lebarKertasMm))
        kirimPayloadUsb(payload, "USB Printer", mintaIzinUsbOtomatis, onSukses, onGagal)
    }

    @SuppressLint("MissingPermission")
    fun hubungkanBluetoothOtomatis(
        namaPerangkatTujuan: String?,
        debounceMs: Long = 1500L,
        onSukses: (label: String) -> Unit = {},
        onGagal: (pesan: String) -> Unit = {}
    ) {
        if (!punyaIzinBluetoothConnect()) {
            onGagal("Izin BLUETOOTH_CONNECT belum diberikan")
            return
        }
        val now = System.currentTimeMillis()
        synchronized(socketLock) {
            if (now - lastConnectAttemptMs < debounceMs) return
            lastConnectAttemptMs = now
        }

        val adapter = (appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
        if (adapter == null || !adapter.isEnabled) {
            onGagal("Bluetooth belum aktif")
            return
        }

        val targetDevice = cariDeviceBluetooth(adapter, namaPerangkatTujuan) ?: run {
            onGagal("Printer Bluetooth belum ditemukan")
            return
        }

        submitPrintTask {
            try {
                val socket = dapatkanAtauBukaSocket(adapter, targetDevice, paksaBukaUlang = false)
                onSukses("${targetDevice.name ?: "BT"} (${socket.remoteDevice.address})")
            } catch (e: Exception) {
                tutupSocketBluetoothShared()
                onGagal(e.localizedMessage ?: "Gagal auto-connect Bluetooth")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun cariDeviceBluetooth(
        adapter: BluetoothAdapter,
        namaPerangkatTujuan: String?
    ): BluetoothDevice? {
        val bonded = runCatching { adapter.bondedDevices?.toList() }.getOrNull().orEmpty()
        val target = namaPerangkatTujuan?.trim().orEmpty()
        val macRegex = Regex("^([0-9A-Fa-f]{2}:){5}[0-9A-Fa-f]{2}$")

        return when {
            target.isNotBlank() && macRegex.matches(target) ->
                bonded.firstOrNull { it.address.equals(target, ignoreCase = true) }
                    ?: runCatching { adapter.getRemoteDevice(target.uppercase(Locale.ROOT)) }.getOrNull()
            target.isNotBlank() ->
                bonded.firstOrNull { it.name?.equals(target, ignoreCase = true) == true }
                    ?: bonded.firstOrNull { it.name?.contains(target, ignoreCase = true) == true }
            else -> bonded.firstOrNull()
        }
    }

    @SuppressLint("MissingPermission")
    private fun bukaSocketRfcomm(adapter: BluetoothAdapter, device: BluetoothDevice): BluetoothSocket {
        runCatching { adapter.cancelDiscovery() }
        val primary = device.createRfcommSocketToServiceRecord(sppUuid)
        return try {
            primary.connect()
            primary
        } catch (_: Exception) {
            runCatching { primary.close() }
            runCatching { Thread.sleep(200L) }
            val fallback = device.javaClass
                .getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                .invoke(device, 1) as BluetoothSocket
            fallback.connect()
            fallback
        }
    }

    @SuppressLint("MissingPermission")
    private fun dapatkanAtauBukaSocket(
        adapter: BluetoothAdapter,
        device: BluetoothDevice,
        paksaBukaUlang: Boolean
    ): BluetoothSocket {
        synchronized(socketLock) {
            val current = sharedSocket
            if (!paksaBukaUlang &&
                current != null &&
                current.isConnected &&
                sharedAddress.equals(device.address, ignoreCase = true)
            ) {
                return current
            }
            tutupSocketBluetoothShared()
            val opened = bukaSocketRfcomm(adapter, device)
            sharedSocket = opened
            sharedAddress = device.address
            return opened
        }
    }

    @SuppressLint("MissingPermission")
    private fun kirimPayloadBluetooth(
        payload: ByteArray,
        namaPerangkatTujuan: String?,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        if (!punyaIzinBluetoothConnect()) {
            onGagal("Izin BLUETOOTH_CONNECT belum diberikan")
            return
        }

        val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = btManager?.adapter
        if (adapter == null) {
            onGagal("Perangkat tidak mendukung Bluetooth")
            return
        }
        if (!adapter.isEnabled) {
            onGagal("Bluetooth belum aktif")
            return
        }

        val bonded = runCatching { adapter.bondedDevices?.toList() }.getOrNull().orEmpty()
        if (bonded.isEmpty()) {
            onGagal("Belum ada printer Bluetooth yang di-pair")
            return
        }

        val targetDevice = cariDeviceBluetooth(adapter, namaPerangkatTujuan)
        if (targetDevice == null) {
            val target = namaPerangkatTujuan?.trim().orEmpty()
            val daftarNama = bonded.joinToString(", ") { dev -> "${dev.name ?: "BT"} [${dev.address}]" }
            onGagal("Printer '$target' tidak ditemukan. Ter-pair: $daftarNama")
            return
        }

        submitPrintTask {
            val labelPerangkat = targetDevice.name?.takeIf { it.isNotBlank() } ?: targetDevice.address
            try {
                val socket = dapatkanAtauBukaSocket(adapter, targetDevice, paksaBukaUlang = false)
                val out: OutputStream = socket.outputStream
                out.write(payload)
                out.flush()
                onSukses("$labelPerangkat (${targetDevice.address})")
            } catch (e: Exception) {
                try {
                    val freshSocket = dapatkanAtauBukaSocket(adapter, targetDevice, paksaBukaUlang = true)
                    val out: OutputStream = freshSocket.outputStream
                    out.write(payload)
                    out.flush()
                    onSukses("$labelPerangkat (${targetDevice.address})")
                } catch (e2: Exception) {
                    tutupSocketBluetoothShared()
                    onGagal("$labelPerangkat: ${e2.localizedMessage ?: e.localizedMessage ?: "Gagal mencetak via Bluetooth"}")
                }
            }
        }
    }

    private fun kirimPayloadUsb(
        payload: ByteArray,
        namaDefault: String,
        mintaIzinOtomatis: Boolean,
        onSukses: (namaPrinter: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val usbManager = appContext.getSystemService(Context.USB_SERVICE) as? UsbManager
        if (usbManager == null) {
            onGagal("Layanan USB tidak tersedia")
            return
        }

        val device: UsbDevice? = cariPerangkatUsb()
        if (device == null) {
            onGagal("Printer USB tidak terdeteksi")
            return
        }

        if (!usbManager.hasPermission(device)) {
            if (mintaIzinOtomatis) {
                mintaIzinUsb(device)
                onGagal("Meminta izin USB untuk ${device.deviceName}, tap OK lalu cetak ulang")
            } else {
                onGagal("Izin USB belum diberikan untuk ${device.deviceName}")
            }
            return
        }

        submitPrintTask {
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
                    return@submitPrintTask
                }

                val openedConnection = usbManager.openDevice(device)
                if (openedConnection == null || !openedConnection.claimInterface(targetInterface, true)) {
                    openedConnection?.close()
                    onGagal("Gagal membuka koneksi USB printer")
                    return@submitPrintTask
                }

                connection = openedConnection
                claimedInterface = targetInterface

                var offset = 0
                while (offset < payload.size) {
                    val len = (payload.size - offset).coerceAtMost(USB_CHUNK_SIZE)
                    val chunk = if (offset == 0 && len == payload.size) {
                        payload
                    } else {
                        payload.copyOfRange(offset, offset + len)
                    }
                    val sent = openedConnection.bulkTransfer(targetEndpoint, chunk, chunk.size, 5000)
                    if (sent <= 0) {
                        onGagal("Gagal mengirim data cetak ke USB printer")
                        return@submitPrintTask
                    }
                    offset += sent
                }

                onSukses(device.productName?.takeIf { it.isNotBlank() } ?: device.deviceName.ifBlank { namaDefault })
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
