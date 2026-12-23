package id.eparkir.rayns.masuk.controller

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import id.eparkir.rayns.masuk.config.MasukFirebaseStore
import id.eparkir.rayns.masuk.model.TransaksiMasukItem
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MasukParkirController(
    context: Context? = null,
    private val store: MasukFirebaseStore = MasukFirebaseStore(context = context)
) {

    fun buatKodeTiketDariInput(
        platNomor: String,
        kodeLokasi: String = "",
        kodeGate: String = ""
    ): String {
        val platRingkas = platNomor.trim().uppercase().replace("\\s+".toRegex(), "")
        val stempel = SimpleDateFormat("yyMMddHHmmss", Locale.getDefault()).format(Date())

        val segmenAwal = listOf(
            kodeLokasi.trim().uppercase().replace("\\s+".toRegex(), "").take(6),
            kodeGate.trim().uppercase().replace("\\s+".toRegex(), "").take(4)
        ).filter { it.isNotEmpty() }.joinToString("-")

        val awalan = if (segmenAwal.isNotEmpty()) segmenAwal else "TKT"
        return if (platRingkas.isNotEmpty()) {
            "$awalan-$stempel-$platRingkas"
        } else {
            "$awalan-$stempel"
        }
    }

    fun renderBitmapBarcode(
        isiKode: String,
        namaFormat: String
    ): Bitmap? {
        if (isiKode.isBlank()) return null
        val format = when (namaFormat.trim().uppercase()) {
            "CODE_128" -> BarcodeFormat.CODE_128
            "CODE_39" -> BarcodeFormat.CODE_39
            "EAN_13" -> BarcodeFormat.EAN_13
            "QR_CODE" -> BarcodeFormat.QR_CODE
            else -> return null
        }

        return try {
            val encoder = BarcodeEncoder()
            val width = if (format == BarcodeFormat.QR_CODE) 360 else 640
            val height = if (format == BarcodeFormat.QR_CODE) 360 else 180
            encoder.encodeBitmap(isiKode, format, width, height)
        } catch (_: Exception) {
            null
        }
    }

    fun bitmapKeJpegBytesTerkompresi(
        bitmap: Bitmap,
        maxLebar: Int = 800,
        kualitas: Int = 70
    ): ByteArray {
        val rasio = if (bitmap.width > maxLebar) {
            maxLebar.toFloat() / bitmap.width.toFloat()
        } else {
            1f
        }
        val lebarBaru = (bitmap.width * rasio).toInt().coerceAtLeast(1)
        val tinggiBaru = (bitmap.height * rasio).toInt().coerceAtLeast(1)
        val bitmapKecil = if (rasio < 1f) {
            Bitmap.createScaledBitmap(bitmap, lebarBaru, tinggiBaru, true)
        } else {
            bitmap
        }

        return try {
            val stream = ByteArrayOutputStream()
            bitmapKecil.compress(Bitmap.CompressFormat.JPEG, kualitas, stream)
            stream.toByteArray()
        } finally {
            if (bitmapKecil !== bitmap && !bitmapKecil.isRecycled) {
                bitmapKecil.recycle()
            }
        }
    }

    fun bitmapKeBase64Terkompresi(
        bitmap: Bitmap,
        maxLebar: Int = 640,
        kualitas: Int = 65
    ): String {
        val bytes = bitmapKeJpegBytesTerkompresi(bitmap, maxLebar, kualitas)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun base64KeBitmap(base64Str: String): Bitmap? {
        if (base64Str.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64Str, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun simpanKendaraanMasuk(
        platNomor: String,
        jenisKendaraan: String,
        tanggalMasuk: String,
        jamMasuk: String,
        waktuMasukMillis: Long,
        kodeBarcode: String,
        formatBarcode: String,
        fotoKendaraanUrl: String,
        fotoKendaraanBase64: String = "",
        kodeGate: String,
        namaLokasi: String,
        alamatLokasi: String,
        aturanTarif: AturanTarifParkir,
        onSukses: (TransaksiMasukItem) -> Unit,
        onGagal: (String) -> Unit
    ) {
        val platBersih = platNomor.trim().uppercase()
        if (platBersih.isEmpty()) {
            onGagal("Plat nomor wajib diisi")
            return
        }

        if (jenisKendaraan.isBlank()) {
            onGagal("Pilih jenis kendaraan terlebih dahulu")
            return
        }

        if (kodeGate.isBlank() || namaLokasi.isBlank()) {
            onGagal("Data lokasi/gate aktif belum tersedia")
            return
        }

        val session = store.getOperatorSession()
        val idBaru = store.buatIdTransaksiBaru()

        val tarifAwal = if (jenisKendaraan.equals("Mobil", ignoreCase = true)) {
            aturanTarif.tarifPertamaMobil
        } else {
            aturanTarif.tarifPertamaMotor
        }

        val waktuGabungan = "$tanggalMasuk $jamMasuk".trim()
        val millisFinal = if (waktuMasukMillis > 0L) waktuMasukMillis else System.currentTimeMillis()

        val item = TransaksiMasukItem(
            id = idBaru,
            operatorUid = session.uid,
            operatorEmail = session.email,
            platNomor = platBersih,
            jenisKendaraan = jenisKendaraan.trim(),
            waktuMasuk = waktuGabungan,
            waktuMasukMillis = millisFinal,
            kodeBarcode = kodeBarcode.trim().uppercase(),
            formatBarcode = formatBarcode.trim().uppercase(),
            fotoKendaraanUrl = fotoKendaraanUrl.trim(),
            fotoKendaraanBase64 = fotoKendaraanBase64,
            kodeGate = kodeGate.trim(),
            namaLokasi = namaLokasi.trim(),
            alamatLokasi = alamatLokasi.trim(),
            tarifAwal = tarifAwal,
            status = "MASUK",
            tercetak = false
        )

        store.simpanTransaksiMasuk(
            item = item,
            onSukses = { onSukses(item) },
            onGagal = onGagal
        )
    }

    fun tandaiStrukTercetak(transaksiId: String) {
        store.tandaiStrukTercetak(transaksiId)
    }

    fun perbaruiTransaksiMasuk(
        transaksiId: String,
        platNomor: String,
        jenisKendaraan: String,
        waktuMasuk: String? = null,
        waktuMasukMillis: Long? = null,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        store.perbaruiTransaksiMasuk(
            transaksiId = transaksiId,
            platNomor = platNomor,
            jenisKendaraan = jenisKendaraan,
            waktuMasuk = waktuMasuk,
            waktuMasukMillis = waktuMasukMillis,
            onSukses = onSukses,
            onGagal = onGagal
        )
    }

    fun hapusTransaksiMasuk(
        transaksiId: String,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        store.hapusTransaksiMasuk(transaksiId, onSukses, onGagal)
    }

    fun muatDetailTransaksi(
        transaksiId: String,
        onResult: (TransaksiMasukItem?) -> Unit
    ) {
        store.muatDetailTransaksi(transaksiId, onResult)
    }

    fun muatLokasiAktif(
        context: Context? = null,
        onResult: (kodeGate: String, namaLokasi: String, alamatLokasi: String) -> Unit
    ) {
        store.muatLokasiAktif(context, onResult)
    }

    fun mulaiPollingKendaraanMasukAktif(
        onUpdate: (List<TransaksiMasukItem>) -> Unit,
        onError: (String) -> Unit = {}
    ): MasukFirebaseStore.PollingHandle =
        store.mulaiPollingKendaraanMasukAktif(onUpdate, onError)
}
