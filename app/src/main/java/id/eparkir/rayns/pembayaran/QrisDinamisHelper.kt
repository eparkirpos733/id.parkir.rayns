package id.eparkir.rayns.pembayaran

import android.graphics.Bitmap
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import java.util.Locale

object QrisDinamisHelper {

    fun buatPayloadDinamis(qrisStatisRaw: String, nominalRupiah: Long): String? {
        val clean = qrisStatisRaw.trim()
        if (clean.length < 20 || !clean.startsWith("000201")) return null
        if (nominalRupiah <= 0L) return null

        var payload = clean.replaceFirst("010211", "010212")

        val crcTagIndex = payload.lastIndexOf("6304")
        if (crcTagIndex != -1 && crcTagIndex + 8 == payload.length) {
            payload = payload.substring(0, crcTagIndex)
        }

        payload = hapusTagEmv(payload, "54")

        val nominalStr = nominalRupiah.toString()
        val panjangStr = nominalStr.length.toString().padStart(2, '0')
        val tag54 = "54$panjangStr$nominalStr"

        val idx58 = payload.indexOf("5802ID")
        payload = if (idx58 != -1) {
            payload.substring(0, idx58) + tag54 + payload.substring(idx58)
        } else {
            payload + tag54
        }

        val untukCrc = "${payload}6304"
        val crcHex = hitungCrc16CcittFalse(untukCrc)
        return "$untukCrc$crcHex"
    }

    fun generateQrBitmap(payload: String, sizePx: Int = 512): Bitmap? {
        return try {
            val encoder = BarcodeEncoder()
            encoder.encodeBitmap(payload, BarcodeFormat.QR_CODE, sizePx, sizePx)
        } catch (_: Exception) {
            null
        }
    }

    private fun hapusTagEmv(data: String, targetTag: String): String {
        var i = 0
        val out = StringBuilder()
        while (i + 4 <= data.length) {
            val tag = data.substring(i, i + 2)
            val len = data.substring(i + 2, i + 4).toIntOrNull() ?: break
            val next = i + 4 + len
            if (next > data.length) break
            if (tag != targetTag) {
                out.append(data, i, next)
            }
            i = next
        }
        return if (out.isNotEmpty() && i == data.length) out.toString() else data
    }

    private fun hitungCrc16CcittFalse(input: String): String {
        var crc = 0xFFFF
        val polynomial = 0x1021
        val bytes = input.toByteArray(Charsets.UTF_8)

        for (b in bytes) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            for (bit in 0 until 8) {
                crc = if ((crc and 0x8000) != 0) {
                    ((crc shl 1) xor polynomial) and 0xFFFF
                } else {
                    (crc shl 1) and 0xFFFF
                }
            }
        }
        return String.format(Locale.US, "%04X", crc and 0xFFFF)
    }
}
