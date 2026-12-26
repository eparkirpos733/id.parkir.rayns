package id.eparkir.rayns

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import id.eparkir.rayns.auth.AuthManager
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.databinding.ActivityProfilOperatorBinding
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.storage.FotoType
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

class ProfilOperatorActivity : BaseActivity() {

    companion object {
        private const val PREFS_OPERATOR = "eparkir_operator_prefs"
        private const val PROFILE_PATH = "/api/profile"
    }

    private lateinit var binding: ActivityProfilOperatorBinding
    private lateinit var authManager: AuthManager
    private var headerController: PosHeaderController? = null

    private var usernameLama: String = ""
    private var nikLama: String = ""
    private var emailAkun: String = ""
    private var fotoPathAktif: String = ""
    private var fotoUrlAktif: String = ""
    private var fotoUrlAwalServer: String = ""
    private var isUploadingFoto: Boolean = false
    private var isSavingProfil: Boolean = false

    override fun applySystemBarInsetsToContent(): Boolean = false

    private val pilihGambarLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            simpanGambarKeInternalDanUpload(uri)
        } else {
            binding.tvStatusProfil.text = "Status: Pemilihan foto dibatalkan"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfilOperatorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authManager = AuthManager(this)

        headerController = PosHeaderController(binding.layoutHeaderPos.root).apply {
            bind(
                title = "Profil Operator",
                subtitle = "Kelola data & foto akun operator",
                badgeText = "AKTIF",
                isBackNavigation = true,
                onNavClick = { finish() }
            )
        }

        setupContentInsets()

        emailAkun = intent.getStringExtra("EMAIL_AKUN")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: authManager.emailAktif()
            ?: "operator@eparkir.id"

        val uidAwal = authManager.uidAktif().trim()
        val prefs = getSharedPreferences(PREFS_OPERATOR, MODE_PRIVATE)

        val namaAwal = intent.getStringExtra("NAMA_OPERATOR")
            ?.trim()
            .orEmpty()
            .ifBlank { if (uidAwal.isNotBlank()) prefs.getString("nama_$uidAwal", "").orEmpty().trim() else "" }
            .ifBlank { authManager.fullNameAktif().trim() }
        if (namaAwal.isNotBlank()) {
            binding.etProfilNama.setText(namaAwal)
        }

        val telpAwal = intent.getStringExtra("NO_TELEPON")
            ?.trim()
            .orEmpty()
            .ifBlank { authManager.phoneAktif().trim() }
        if (telpAwal.isNotBlank()) {
            binding.etProfilTelepon.setText(telpAwal)
        }

        val usernameAwal = authManager.usernameAktif().trim()
        if (usernameAwal.isNotBlank()) {
            binding.etProfilUsername.setText(usernameAwal)
            usernameLama = usernameAwal.lowercase()
        }

        nikLama = intent.getStringExtra("NIK_OPERATOR")
            ?.trim()
            .orEmpty()
            .ifBlank { authManager.nikAktif().trim() }

        binding.tvProfilEmailInfo.text = emailAkun
        binding.tvProfilNikInfo.text = if (nikLama.isNotBlank()) "NIK: $nikLama" else "NIK: -"

        val fotoIntent = intent.getStringExtra("FOTO_PROFIL_PATH").orEmpty().trim()
        fotoUrlAktif = intent.getStringExtra("FOTO_PROFIL_URL").orEmpty().trim()

        val fotoPref = if (uidAwal.isNotBlank()) prefs.getString("foto_profil_$uidAwal", "").orEmpty().trim() else ""
        if (fotoUrlAktif.isBlank() && uidAwal.isNotBlank()) {
            fotoUrlAktif = prefs.getString("foto_profil_url_$uidAwal", "").orEmpty().trim()
        }
        fotoUrlAwalServer = fotoUrlAktif

        if (nikLama.isBlank() && uidAwal.isNotBlank()) {
            nikLama = prefs.getString("nik_$uidAwal", "").orEmpty().trim()
            if (nikLama.isNotBlank()) {
                binding.tvProfilNikInfo.text = "NIK: $nikLama"
            }
        }

        fotoPathAktif = when {
            fotoIntent.isNotBlank() && File(fotoIntent).exists() -> fotoIntent
            fotoPref.isNotBlank() && File(fotoPref).exists() -> fotoPref
            else -> ""
        }

        if (fotoPathAktif.isNotBlank()) {
            tampilkanFotoDariPath(fotoPathAktif)
        } else if (fotoUrlAktif.isNotBlank()) {
            muatFotoProfilDariUrl(fotoUrlAktif)
        } else {
            tampilkanFotoDefault()
        }

        setupTombolFoto()
        setupTombolSimpan()
        muatDataOperatorDariD1()
    }

    private fun setupContentInsets() {
        val scrollView = binding.scrollProfil
        val baseBottom = scrollView.paddingBottom
        val extra = (12 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(scrollView) { v, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(bottom = baseBottom + navBars.bottom + extra)
            insets
        }
        ViewCompat.requestApplyInsets(scrollView)
    }

    private fun perbaruiStatusTombol() {
        val sibuk = isUploadingFoto || isSavingProfil
        binding.btnSimpanProfil.isEnabled = !sibuk
        binding.btnPilihFotoProfil.isEnabled = !sibuk
        binding.btnHapusFotoProfil.isEnabled = !sibuk
    }

    private fun simpanPrefsProfil(
        uid: String,
        path: String,
        url: String = fotoUrlAktif,
        nik: String = nikLama,
        nama: String = binding.etProfilNama.text?.toString()?.trim().orEmpty(),
        email: String = emailAkun
    ) {
        if (uid.isBlank()) return
        val editor = getSharedPreferences(PREFS_OPERATOR, MODE_PRIVATE).edit()
        if (path.isBlank()) editor.remove("foto_profil_$uid") else editor.putString("foto_profil_$uid", path)
        if (url.isBlank()) editor.remove("foto_profil_url_$uid") else editor.putString("foto_profil_url_$uid", url)
        if (nik.isBlank()) editor.remove("nik_$uid") else editor.putString("nik_$uid", nik)
        if (nama.isNotBlank()) editor.putString("nama_$uid", nama)
        if (email.isNotBlank()) editor.putString("email_$uid", email)
        editor.apply()
    }

    private fun setupTombolFoto() {
        binding.btnPilihFotoProfil.setOnClickListener {
            if (isUploadingFoto || isSavingProfil) return@setOnClickListener
            pilihGambarLauncher.launch("image/*")
        }

        binding.btnHapusFotoProfil.setOnClickListener {
            if (isUploadingFoto || isSavingProfil) return@setOnClickListener
            if (fotoPathAktif.isNotBlank()) {
                val fileLama = File(fotoPathAktif)
                if (fileLama.exists()) fileLama.delete()
            }
            val uid = authManager.uidAktif().trim()
            fotoPathAktif = ""
            fotoUrlAktif = ""
            if (uid.isNotBlank()) {
                // Simpan path kosong lokal, tetapi biarkan url awal di prefs sampai Simpan ditekan
                simpanPrefsProfil(uid, "", fotoUrlAwalServer, nikLama)
            }
            tampilkanFotoDefault()
            binding.tvStatusProfil.text = "Status: Foto profil dihapus (klik Simpan untuk memperbarui)"
        }
    }

    private fun simpanGambarKeInternalDanUpload(uri: Uri) {
        try {
            val uid = authManager.uidAktif().trim().ifBlank { "default_operator" }
            val dirFoto = File(filesDir, "operator_photos").apply {
                if (!exists()) mkdirs()
            }
            val fileTujuan = File(dirFoto, "profil_$uid.jpg")

            val inputStream = contentResolver.openInputStream(uri)
            if (inputStream == null) {
                binding.tvStatusProfil.text = "Status: Tidak dapat membaca file gambar yang dipilih"
                return
            }

            inputStream.use { input ->
                FileOutputStream(fileTujuan).use { output ->
                    input.copyTo(output)
                }
            }

            val bitmapTerbaca = decodeScaledBitmap(fileTujuan.absolutePath, 400, 400)
            if (bitmapTerbaca == null) {
                fileTujuan.delete()
                binding.tvStatusProfil.text = "Status: Format gambar tidak didukung atau rusak"
                return
            }

            val bytesUpload = ByteArrayOutputStream().use { out ->
                bitmapTerbaca.compress(Bitmap.CompressFormat.JPEG, 85, out)
                out.toByteArray()
            }
            FileOutputStream(fileTujuan).use { out ->
                out.write(bytesUpload)
            }

            fotoPathAktif = fileTujuan.absolutePath
            val uidAsli = authManager.uidAktif().trim()
            if (uidAsli.isNotBlank()) {
                simpanPrefsProfil(uidAsli, fotoPathAktif, fotoUrlAktif, nikLama)
            }

            binding.ivFotoProfil.clearColorFilter()
            binding.ivFotoProfil.setImageBitmap(bitmapTerbaca)
            isUploadingFoto = true
            perbaruiStatusTombol()
            binding.tvStatusProfil.text = "Status: Mengunggah foto profil..."

            val baseName = "profil_${uid.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
            Thread {
                val hasil = FotoStorageClient.uploadBytes(
                    bytes = bytesUpload,
                    type = FotoType.PROFIL,
                    fileName = "$baseName.jpg",
                    mimeType = "image/jpeg",
                    baseName = baseName
                )
                runOnUiThread {
                    isUploadingFoto = false
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    perbaruiStatusTombol()
                    if (hasil.ok && hasil.url.isNotBlank()) {
                        fotoUrlAktif = hasil.url.trim()
                        if (uidAsli.isNotBlank()) {
                            simpanPrefsProfil(uidAsli, fotoPathAktif, fotoUrlAktif, nikLama)
                        }
                        binding.tvStatusProfil.text = "Status: Foto profil terunggah. Klik Simpan Perubahan Profil."
                    } else {
                        binding.tvStatusProfil.text = "Status: Upload gagal (${hasil.error.ifBlank { "error" }}). Foto lokal tetap tersimpan."
                    }
                }
            }.start()
        } catch (e: Exception) {
            isUploadingFoto = false
            perbaruiStatusTombol()
            binding.tvStatusProfil.text = "Status: Gagal memuat foto (${e.localizedMessage ?: "error"})"
        }
    }

    private fun muatFotoProfilDariUrl(url: String) {
        val bersih = url.trim()
        if (bersih.isBlank()) return
        val uid = authManager.uidAktif().trim().ifBlank { "default_operator" }
        val fileCache = File(File(filesDir, "operator_photos"), "profil_$uid.jpg").apply {
            parentFile?.mkdirs()
        }
        Thread {
            val ok = FotoStorageClient.downloadKeFile(bersih, fileCache)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (ok && fileCache.exists() && fileCache.length() > 0L) {
                    fotoPathAktif = fileCache.absolutePath
                    val uidAsli = authManager.uidAktif().trim()
                    if (uidAsli.isNotBlank()) {
                        simpanPrefsProfil(uidAsli, fotoPathAktif, bersih, nikLama)
                    }
                    tampilkanFotoDariPath(fotoPathAktif)
                } else {
                    tampilkanFotoDefault()
                }
            }
        }.start()
    }

    private fun decodeScaledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(path, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null

        var inSampleSize = 1
        while (options.outHeight / inSampleSize > reqHeight || options.outWidth / inSampleSize > reqWidth) {
            inSampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            this.inSampleSize = inSampleSize
        }
        return BitmapFactory.decodeFile(path, decodeOptions)
    }

    private fun tampilkanFotoDariPath(path: String) {
        if (path.isNotBlank()) {
            val bitmap = decodeScaledBitmap(path, 400, 400)
            if (bitmap != null) {
                binding.ivFotoProfil.clearColorFilter()
                binding.ivFotoProfil.setImageBitmap(bitmap)
                return
            }
        }
        tampilkanFotoDefault()
    }

    private fun tampilkanFotoDefault() {
        binding.ivFotoProfil.setImageResource(android.R.drawable.ic_menu_camera)
        binding.ivFotoProfil.setColorFilter(0xFF38BDF8.toInt())
    }

    private fun muatDataOperatorDariD1() {
        val uid = authManager.uidAktif().trim()
        val emailParam = emailAkun.trim()
        if (uid.isBlank() && emailParam.isBlank()) return

        binding.tvStatusProfil.text = "Status: Memuat data profil dari D1..."
        Thread {
            val hasil = runCatching {
                val query = buildString {
                    append(WorkerApiConfig.endpoint(PROFILE_PATH))
                    val params = mutableListOf<String>()
                    if (uid.isNotBlank()) params.add("uid=${URLEncoder.encode(uid, "UTF-8")}")
                    if (emailParam.isNotBlank()) params.add("email=${URLEncoder.encode(emailParam, "UTF-8")}")
                    if (params.isNotEmpty()) append("?" + params.joinToString("&"))
                }
                val conn = (URL(query).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 12_000
                    readTimeout = 15_000
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android_profile_get")
                    val token = authManager.tokenAktif().trim()
                    if (token.isNotBlank()) {
                        setRequestProperty("X-Session-Token", token)
                    }
                }
                val code = conn.responseCode
                val body = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                conn.disconnect()
                Pair(code, body)
            }

            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                val (code, body) = hasil.getOrElse {
                    binding.tvStatusProfil.text = "Status: Gagal memuat profil D1 (${it.localizedMessage ?: "error"})"
                    return@runOnUiThread
                }
                if (code !in 200..299 || body.isBlank()) {
                    binding.tvStatusProfil.text = "Status: Data profil siap diedit"
                    return@runOnUiThread
                }

                val root = runCatching { JSONObject(body) }.getOrNull()
                val userObj = root?.optJSONObject("user")
                    ?: root?.optJSONObject("data")
                    ?: root?.optJSONObject("profile")
                    ?: root

                if (userObj == null) {
                    binding.tvStatusProfil.text = "Status: Data profil siap diedit"
                    return@runOnUiThread
                }

                val namaDb = userObj.optString("full_name")
                    .ifBlank { userObj.optString("fullName") }
                    .ifBlank { userObj.optString("nama") }
                    .trim()
                val telpDb = userObj.optString("phone")
                    .ifBlank { userObj.optString("no_telepon") }
                    .ifBlank { userObj.optString("noTelepon") }
                    .trim()
                val nikDb = userObj.optString("nik", "").trim()
                val usernameDb = userObj.optString("username", "").trim()
                val emailDb = userObj.optString("email", emailAkun).trim().ifBlank { emailAkun }
                val fotoUrlDb = userObj.optString("foto_profil_url")
                    .ifBlank { userObj.optString("fotoProfilUrl") }
                    .trim()

                emailAkun = emailDb
                if (nikDb.isNotBlank()) nikLama = nikDb
                if (usernameDb.isNotBlank()) usernameLama = usernameDb.lowercase()

                if (namaDb.isNotBlank()) binding.etProfilNama.setText(namaDb)
                if (telpDb.isNotBlank()) binding.etProfilTelepon.setText(telpDb)
                if (usernameDb.isNotBlank()) binding.etProfilUsername.setText(usernameDb)

                if (namaDb.isNotBlank() || telpDb.isNotBlank() || usernameDb.isNotBlank() || nikDb.isNotBlank()) {
                    authManager.simpanProfilLokal(
                        fullName = namaDb.ifBlank { authManager.fullNameAktif() },
                        phone = telpDb.ifBlank { authManager.phoneAktif() },
                        username = usernameDb.ifBlank { authManager.usernameAktif() },
                        nik = nikLama
                    )
                }

                binding.tvProfilEmailInfo.text = emailDb
                binding.tvProfilNikInfo.text = if (nikLama.isNotBlank()) "NIK: $nikLama" else "NIK: -"

                if (fotoUrlDb.isNotBlank()) {
                    fotoUrlAktif = fotoUrlDb
                    fotoUrlAwalServer = fotoUrlDb
                    if (uid.isNotBlank()) {
                        simpanPrefsProfil(uid, fotoPathAktif, fotoUrlAktif, nikLama, nama = namaDb, email = emailDb)
                    }
                    if (fotoPathAktif.isBlank()) {
                        muatFotoProfilDariUrl(fotoUrlAktif)
                    }
                }
                binding.tvStatusProfil.text = "Status: Data profil siap diedit"
            }
        }.start()
    }

    private fun setupTombolSimpan() {
        binding.btnSimpanProfil.setOnClickListener {
            if (isUploadingFoto) {
                binding.tvStatusProfil.text = "Status: Tunggu upload foto profil selesai dulu"
                return@setOnClickListener
            }
            if (isSavingProfil) return@setOnClickListener

            val namaBaru = binding.etProfilNama.text?.toString()?.trim().orEmpty()
            val teleponBaru = binding.etProfilTelepon.text?.toString()?.trim().orEmpty()
            val usernameBaru = binding.etProfilUsername.text?.toString()?.trim()?.lowercase().orEmpty()

            if (namaBaru.isEmpty() || teleponBaru.isEmpty() || usernameBaru.isEmpty()) {
                binding.tvStatusProfil.text = "Status: Nama, No. Telepon, dan Username wajib diisi"
                return@setOnClickListener
            }

            val uid = authManager.uidAktif().trim()
            val nikFinal = nikLama.ifBlank { authManager.nikAktif().trim() }
            if (nikFinal.isNotBlank()) {
                nikLama = nikFinal
            }

            isSavingProfil = true
            perbaruiStatusTombol()
            binding.tvStatusProfil.text = "Status: Menyimpan perubahan profil ke D1..."

            val payload = JSONObject().apply {
                if (uid.isNotBlank()) put("uid", uid)
                put("email", emailAkun)
                put("full_name", namaBaru)
                put("phone", teleponBaru)
                put("username", usernameBaru)
                if (nikFinal.isNotBlank()) put("nik", nikFinal)
                put("foto_profil_url", fotoUrlAktif)
            }

            Thread {
                val hasil = runCatching {
                    val conn = (URL(WorkerApiConfig.endpoint(PROFILE_PATH)).openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 15_000
                        readTimeout = 20_000
                        doOutput = true
                        WorkerApiAuth.applyHeaders(this, includeJsonContentType = true, source = "android_profile_save")
                        val token = authManager.tokenAktif().trim()
                        if (token.isNotBlank()) {
                            setRequestProperty("X-Session-Token", token)
                        }
                    }
                    conn.outputStream.use { out ->
                        out.write(payload.toString().toByteArray(Charsets.UTF_8))
                    }
                    val code = conn.responseCode
                    val body = if (code in 200..299) {
                        conn.inputStream.bufferedReader().use { it.readText() }
                    } else {
                        conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                    }
                    conn.disconnect()
                    val json = runCatching { JSONObject(body) }.getOrNull()
                    val ok = code in 200..299 && (json?.optBoolean("ok", true) ?: true)
                    val errMsg = json?.optString("error", "").orEmpty().ifBlank { "HTTP $code" }
                    Triple(ok, errMsg, body)
                }

                runOnUiThread {
                    isSavingProfil = false
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    perbaruiStatusTombol()

                    val (ok, errMsg, _) = hasil.getOrElse {
                        Triple(false, it.localizedMessage ?: "error", "")
                    }
                    if (!ok) {
                        binding.tvStatusProfil.text = "Status: Gagal menyimpan ke D1 ($errMsg)"
                        return@runOnUiThread
                    }

                    fotoUrlAwalServer = fotoUrlAktif
                    usernameLama = usernameBaru
                    authManager.simpanProfilLokal(
                        fullName = namaBaru,
                        phone = teleponBaru,
                        username = usernameBaru,
                        nik = nikFinal
                    )
                    if (uid.isNotBlank()) {
                        simpanPrefsProfil(
                            uid = uid,
                            path = fotoPathAktif,
                            url = fotoUrlAktif,
                            nik = nikFinal,
                            nama = namaBaru,
                            email = emailAkun
                        )
                    }
                    binding.tvProfilNikInfo.text = if (nikFinal.isNotBlank()) "NIK: $nikFinal" else "NIK: -"
                    binding.tvStatusProfil.text = "Status: Profil berhasil diperbarui"

                    val hasilIntent = Intent().apply {
                        putExtra("NAMA_OPERATOR", namaBaru)
                        putExtra("NO_TELEPON", teleponBaru)
                        putExtra("EMAIL_AKUN", emailAkun)
                        putExtra("NIK_OPERATOR", nikFinal)
                        putExtra("FOTO_PROFIL_PATH", fotoPathAktif)
                        putExtra("FOTO_PROFIL_URL", fotoUrlAktif)
                    }
                    setResult(Activity.RESULT_OK, hasilIntent)
                }
            }.start()
        }
    }
}
