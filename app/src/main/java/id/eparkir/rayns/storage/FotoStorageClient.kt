package id.eparkir.rayns.storage

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

enum class FotoType(val wireValue: String, val imageKitFolder: String) {
    MASUK("masuk", "/eparkir/masuk"),
    KELUAR("keluar", "/eparkir/keluar"),
    QRIS("qris", "/eparkir/qris"),
    PROFIL("profil", "/eparkir/profil"),
    TEMPLATE("template", "/eparkir/templates")
}

object FotoStorageClient {

    data class UploadResult(
        val ok: Boolean,
        val url: String = "",
        val fileName: String = "",
        val fileId: String = "",
        val error: String = ""
    )

    fun kompresBitmap(
        source: Bitmap,
        maxDimension: Int = 1024,
        quality: Int = 80
    ): ByteArray {
        val ratio = minOf(
            maxDimension.toFloat() / source.width.coerceAtLeast(1),
            maxDimension.toFloat() / source.height.coerceAtLeast(1),
            1f
        )
        val targetW = (source.width * ratio).toInt().coerceAtLeast(1)
        val targetH = (source.height * ratio).toInt().coerceAtLeast(1)
        val scaled = if (ratio < 1f) {
            Bitmap.createScaledBitmap(source, targetW, targetH, true)
        } else {
            source
        }

        return try {
            val out = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(30, 95), out)
            out.toByteArray()
        } finally {
            if (scaled !== source && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }

    fun uploadBitmap(
        bitmap: Bitmap,
        type: FotoType,
        namaFileTanpaEkstensi: String = "",
        maxDimension: Int = 1024,
        quality: Int = 80,
        useUniqueFileName: Boolean = false,
        lokasiKey: String = "",
        bearerToken: String? = null,
        sessionToken: String? = null,
        baseUrlOverride: String? = null
    ): UploadResult {
        val bytes = kompresBitmap(bitmap, maxDimension = maxDimension, quality = quality)
        val baseName = namaFileTanpaEkstensi
            .replace(Regex("[^A-Za-z0-9_-]"), "_")
            .trim('_')
            .ifBlank { "${type.wireValue}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" }
        return uploadBytes(
            bytes = bytes,
            type = type,
            fileName = "$baseName.jpg",
            mimeType = "image/jpeg",
            useUniqueFileName = useUniqueFileName,
            lokasiKey = lokasiKey,
            bearerToken = bearerToken,
            sessionToken = sessionToken,
            baseUrlOverride = baseUrlOverride
        )
    }

    fun uploadBase64JikaPerlu(
        base64OrUrl: String,
        type: FotoType,
        namaFileTanpaEkstensi: String = "",
        lokasiKey: String = "",
        bearerToken: String? = null,
        sessionToken: String? = null,
        baseUrlOverride: String? = null
    ): UploadResult {
        val bersih = base64OrUrl.trim()
        if (bersih.isBlank()) return UploadResult(false, error = "Data kosong")
        if (bersih.startsWith("http://", true) || bersih.startsWith("https://", true)) {
            return UploadResult(ok = true, url = bersih)
        }
        val rawBase64 = if (bersih.startsWith("data:image", true)) {
            bersih.substringAfter(",", "")
        } else {
            bersih
        }
        val bytes = runCatching { Base64.decode(rawBase64, Base64.DEFAULT) }.getOrNull()
            ?: return UploadResult(false, error = "Base64 tidak valid")
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            ?: return UploadResult(false, error = "Gagal decode gambar")
        return try {
            uploadBitmap(
                bitmap = bmp,
                type = type,
                namaFileTanpaEkstensi = namaFileTanpaEkstensi,
                lokasiKey = lokasiKey,
                bearerToken = bearerToken,
                sessionToken = sessionToken,
                baseUrlOverride = baseUrlOverride
            )
        } finally {
            if (!bmp.isRecycled) {
                bmp.recycle()
            }
        }
    }

    fun uploadBytes(
        bytes: ByteArray,
        type: FotoType,
        fileName: String,
        mimeType: String = "image/jpeg",
        baseName: String = fileName.substringBeforeLast('.'),
        useUniqueFileName: Boolean = false,
        lokasiKey: String = "",
        bearerToken: String? = null,
        sessionToken: String? = null,
        baseUrlOverride: String? = null
    ): UploadResult {
        val targetUrl = WorkerApiConfig.endpoint(WorkerApiConfig.UPLOAD_PATH, baseUrlOverride).trim()
        if (targetUrl.isBlank()) {
            return UploadResult(false, error = "URL upload belum dikonfigurasi")
        }
        if (bytes.isEmpty()) {
            return UploadResult(false, error = "Data foto kosong")
        }

        val safeFileName = fileName.ifBlank { "$baseName.jpg" }
        val cleanLokasiKey = lokasiKey.trim().replace(Regex("[^A-Za-z0-9._-]"), "_")
        val effectiveFolder = if (type == FotoType.TEMPLATE && cleanLokasiKey.isNotBlank()) {
            "${type.imageKitFolder}/$cleanLokasiKey"
        } else {
            type.imageKitFolder
        }
        val effectiveUnique = if (type == FotoType.TEMPLATE) true else useUniqueFileName

        val boundary = "----EpBoundary${System.currentTimeMillis()}"
        val lineEnd = "\r\n"
        val twoHyphens = "--"

        val preamble = buildString {
            append("$twoHyphens$boundary$lineEnd")
            append("Content-Disposition: form-data; name=\"scope\"$lineEnd$lineEnd")
            append("${type.wireValue}$lineEnd")

            if (cleanLokasiKey.isNotBlank()) {
                append("$twoHyphens$boundary$lineEnd")
                append("Content-Disposition: form-data; name=\"lokasi_key\"$lineEnd$lineEnd")
                append("$cleanLokasiKey$lineEnd")
            }

            append("$twoHyphens$boundary$lineEnd")
            append("Content-Disposition: form-data; name=\"folder\"$lineEnd$lineEnd")
            append("$effectiveFolder$lineEnd")

            append("$twoHyphens$boundary$lineEnd")
            append("Content-Disposition: form-data; name=\"fileName\"$lineEnd$lineEnd")
            append("$safeFileName$lineEnd")

            append("$twoHyphens$boundary$lineEnd")
            append("Content-Disposition: form-data; name=\"useUniqueFileName\"$lineEnd$lineEnd")
            append("${if (effectiveUnique) "true" else "false"}$lineEnd")

            append("$twoHyphens$boundary$lineEnd")
            append("Content-Disposition: form-data; name=\"file\"; filename=\"$safeFileName\"$lineEnd")
            append("Content-Type: $mimeType$lineEnd$lineEnd")
        }.toByteArray(Charsets.UTF_8)

        val epilogue = "$lineEnd$twoHyphens$boundary$twoHyphens$lineEnd".toByteArray(Charsets.UTF_8)
        val totalLength = preamble.size + bytes.size + epilogue.size

        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 25_000
                doOutput = true
                useCaches = false
                setFixedLengthStreamingMode(totalLength)
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
                WorkerApiAuth.applyUploadHeaders(
                    this,
                    source = "android_${type.wireValue}",
                    bearerToken = bearerToken,
                    sessionToken = sessionToken
                )
            }

            DataOutputStream(conn.outputStream).use { out ->
                out.write(preamble)
                out.write(bytes)
                out.write(epilogue)
                out.flush()
            }

            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            }

            val json = runCatching { JSONObject(body) }.getOrNull()
            val ok = code in 200..299 && (json?.optBoolean("ok", false) == true)
            if (ok) {
                val returnedName = json?.optString("name", "")
                    .orEmpty()
                    .ifBlank { json?.optString("file", safeFileName).orEmpty() }
                UploadResult(
                    ok = true,
                    url = json?.optString("url", "").orEmpty(),
                    fileName = returnedName,
                    fileId = json?.optString("fileId", "").orEmpty()
                )
            } else {
                val errMsg = json?.optString("error").orEmpty().ifBlank {
                    val snippet = body.replace(Regex("\\s+"), " ").trim().take(160)
                    if (snippet.isNotBlank()) "HTTP $code: $snippet" else "HTTP $code"
                }
                UploadResult(ok = false, error = errMsg)
            }
        } catch (e: Exception) {
            UploadResult(false, error = e.localizedMessage ?: "Gagal upload")
        } finally {
            conn?.disconnect()
        }
    }

    fun deleteFile(
        fileId: String,
        bearerToken: String? = null,
        sessionToken: String? = null,
        baseUrlOverride: String? = null
    ): Boolean {
        val cleanId = fileId.trim()
        if (cleanId.isBlank()) return false
        val targetUrl = WorkerApiConfig.endpoint("/api/delete-foto", baseUrlOverride).trim()
        if (targetUrl.isBlank()) return false

        var conn: HttpURLConnection? = null
        return try {
            val payload = JSONObject().put("fileId", cleanId).toString().toByteArray(Charsets.UTF_8)
            conn = (URL(targetUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 15_000
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                WorkerApiAuth.applyUploadHeaders(
                    this,
                    source = "android_delete_foto",
                    bearerToken = bearerToken,
                    sessionToken = sessionToken
                )
            }
            conn.outputStream.use { it.write(payload) }
            val code = conn.responseCode
            val body = if (code in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                ""
            }
            val json = runCatching { JSONObject(body) }.getOrNull()
            code in 200..299 && (json?.optBoolean("ok", false) == true)
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }

    fun downloadKeFile(url: String, targetFile: File): Boolean {
        if (!url.startsWith("http://", true) && !url.startsWith("https://", true)) return false
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Accept", "image/*,*/*")
                setRequestProperty("User-Agent", "eparkir-android/2.0")
            }
            if (conn.responseCode !in 200..299) return false
            targetFile.parentFile?.mkdirs()
            conn.inputStream.use { input ->
                targetFile.outputStream().use { output -> input.copyTo(output) }
            }
            targetFile.exists() && targetFile.length() > 0L
        } catch (_: Exception) {
            false
        } finally {
            conn?.disconnect()
        }
    }
}
