package id.eparkir.rayns.ui.profile

import android.Manifest
import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.data.auth.AuthMediaApiClient
import id.eparkir.rayns.data.auth.AuthSessionStore
import id.eparkir.rayns.data.auth.AuthUser
import id.eparkir.rayns.databinding.ActivityProfilOperatorBinding
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.storage.FotoType
import id.eparkir.rayns.ui.auth.LoginActivity
import id.eparkir.rayns.ui.common.EparkirToast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

class ProfilOperatorActivity : BaseActivity() {

    companion object {
        private const val PREFS_OPERATOR = "eparkir_operator_prefs"
    }

    private lateinit var binding: ActivityProfilOperatorBinding
    private lateinit var sessionStore: AuthSessionStore
    private lateinit var authClient: AuthMediaApiClient
    private var headerController: PosHeaderController? = null

    private var uidAktif: String = ""
    private var userIdAktif: Long = 0L
    private var usernameLama: String = ""
    private var emailAkun: String = ""
    private var fotoPathAktif: String = ""
    private var fotoUrlAktif: String = ""
    private var fotoFileIdAktif: String = ""
    private var fotoFileIdLama: String = ""
    private var fotoDihapusEksplisit: Boolean = false
    private var isBindingInitialData: Boolean = false
    private var userSudahMengedit: Boolean = false
    private var isUploadingFoto: Boolean = false
    private var isSavingProfil: Boolean = false
    private var pendingCameraUri: Uri? = null
    private var pendingCameraFile: File? = null

    override fun applySystemBarInsetsToContent(): Boolean = false

    private val pilihGambarLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            simpanGambarKeInternalDanUpload(uri)
        } else {
            binding.tvStatusProfil.text = "Status: Pemilihan foto dibatalkan"
            EparkirToast.show(this, "Pemilihan foto dibatalkan")
        }
    }

    private val ambilKameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture()
    ) { sukses: Boolean ->
        val uri = pendingCameraUri
        val fileTmp = pendingCameraFile
        pendingCameraUri = null
        pendingCameraFile = null
        if (sukses && uri != null) {
            simpanGambarKeInternalDanUpload(uri, deleteSourceAfterCopy = fileTmp)
        } else {
            fileTmp?.delete()
            binding.tvStatusProfil.text = "Status: Pengambilan foto kamera dibatalkan"
            EparkirToast.show(this, "Pengambilan foto dibatalkan")
        }
    }

    private val izinKameraLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { diberikan: Boolean ->
        if (diberikan) {
            bukaKameraProfil()
        } else {
            binding.tvStatusProfil.text = "Status: Izin kamera ditolak"
            EparkirToast.show(this, "Izin kamera ditolak")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfilOperatorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        sessionStore = AuthSessionStore(applicationContext)
        authClient = AuthMediaApiClient(
            baseUrl = WorkerApiConfig.BASE_URL,
            sessionStore = sessionStore
        )

        if (!sessionStore.isLoggedIn()) {
            startActivity(Intent(this, LoginActivity::class.java).apply {
                putExtra("FORCE_LOGIN", true)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            })
            finish()
            return
        }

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

        val sesiUser = sessionStore.getUser()
        uidAktif = sesiUser?.uid.orEmpty().trim()
        userIdAktif = sesiUser?.id ?: 0L

        emailAkun = intent.getStringExtra("EMAIL_AKUN")
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?: sesiUser?.email.orEmpty().ifBlank { "operator@eparkir.id" }

        val prefs = getSharedPreferences(PREFS_OPERATOR, MODE_PRIVATE)

        isBindingInitialData = true

        val namaAwal = intent.getStringExtra("NAMA_OPERATOR")
            ?.trim()
            .orEmpty()
            .ifBlank { if (uidAktif.isNotBlank()) prefs.getString("nama_$uidAktif", "").orEmpty().trim() else "" }
            .ifBlank { sesiUser?.fullName.orEmpty().trim() }
        if (namaAwal.isNotBlank()) binding.etProfilNama.setText(namaAwal)

        val nikAwal = intent.getStringExtra("NIK_OPERATOR")
            ?.trim()
            .orEmpty()
            .ifBlank { sesiUser?.nik.orEmpty().trim() }
            .ifBlank { if (uidAktif.isNotBlank()) prefs.getString("nik_$uidAktif", "").orEmpty().trim() else "" }
        if (nikAwal.isNotBlank()) binding.etProfilNik.setText(nikAwal)

        val telpAwal = intent.getStringExtra("NO_TELEPON")
            ?.trim()
            .orEmpty()
            .ifBlank { sesiUser?.phone.orEmpty().trim() }
        if (telpAwal.isNotBlank()) binding.etProfilTelepon.setText(telpAwal)

        val usernameAwal = sesiUser?.username.orEmpty().trim()
        if (usernameAwal.isNotBlank()) {
            binding.etProfilUsername.setText(usernameAwal)
            usernameLama = usernameAwal.lowercase()
        }

        isBindingInitialData = false

        binding.tvProfilEmailInfo.text = emailAkun

        val fotoIntent = intent.getStringExtra("FOTO_PROFIL_PATH").orEmpty().trim()
        val fotoPref = if (uidAktif.isNotBlank()) prefs.getString("foto_profil_$uidAktif", "").orEmpty().trim() else ""
        fotoUrlAktif = intent.getStringExtra("FOTO_PROFIL_URL").orEmpty().trim()
            .ifBlank { sesiUser?.fotoProfilUrl.orEmpty().trim() }
            .ifBlank { if (uidAktif.isNotBlank()) prefs.getString("foto_profil_url_$uidAktif", "").orEmpty().trim() else "" }
        fotoFileIdAktif = sesiUser?.fotoProfilFileId.orEmpty().trim()
            .ifBlank {
                if (uidAktif.isNotBlank()) {
                    prefs.getString("foto_profil_file_id_$uidAktif", "").orEmpty().trim()
                } else {
                    ""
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

        setupEditWatchers()
        setupTombolFoto()
        setupTombolSimpan()
        muatDataOperatorDariD1()
    }

    override fun onPause() {
        EparkirToast.dismiss(this)
        super.onPause()
    }

    override fun onDestroy() {
        EparkirToast.dismiss(this)
        super.onDestroy()
    }

    private fun setupEditWatchers() {
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!isBindingInitialData) userSudahMengedit = true
            }
            override fun afterTextChanged(s: Editable?) = Unit
        }
        binding.etProfilNama.addTextChangedListener(watcher)
        binding.etProfilNik.addTextChangedListener(watcher)
        binding.etProfilTelepon.addTextChangedListener(watcher)
        binding.etProfilUsername.addTextChangedListener(watcher)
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
        binding.progressProfil.visibility = if (sibuk) View.VISIBLE else View.GONE
    }

    private fun simpanPrefsProfil(
        uid: String,
        path: String,
        url: String,
        fileId: String,
        nik: String,
        nama: String,
        email: String
    ) {
        if (uid.isBlank()) return
        val editor = getSharedPreferences(PREFS_OPERATOR, MODE_PRIVATE).edit()
        if (path.isBlank()) editor.remove("foto_profil_$uid") else editor.putString("foto_profil_$uid", path)
        if (url.isBlank()) editor.remove("foto_profil_url_$uid") else editor.putString("foto_profil_url_$uid", url)
        if (fileId.isBlank()) editor.remove("foto_profil_file_id_$uid") else editor.putString("foto_profil_file_id_$uid", fileId)
        if (nik.isBlank()) editor.remove("nik_$uid") else editor.putString("nik_$uid", nik)
        if (nama.isNotBlank()) editor.putString("nama_$uid", nama)
        if (email.isNotBlank()) editor.putString("email_$uid", email)
        editor.apply()
    }

    private fun sinkronkanSessionStore(
        nama: String,
        telepon: String,
        username: String,
        nik: String,
        fotoUrl: String,
        fotoFileId: String
    ) {
        val token = sessionStore.getToken()
        if (token.isBlank()) return
        val current = sessionStore.getUser()
        val updatedUser = AuthUser(
            id = if (userIdAktif > 0L) userIdAktif else (current?.id ?: 0L),
            uid = uidAktif.ifBlank { current?.uid.orEmpty() },
            email = emailAkun,
            username = username,
            fullName = nama,
            phone = telepon,
            nik = nik,
            role = current?.role.orEmpty().ifBlank { "operator" },
            fotoProfilUrl = fotoUrl,
            fotoProfilFileId = fotoFileId,
            lastLat = current?.lastLat,
            lastLng = current?.lastLng,
            lastAccuracyM = current?.lastAccuracyM
        )
        sessionStore.saveSession(token, sessionStore.getExpiresAt(), updatedUser)
    }

    private fun setupTombolFoto() {
        binding.btnPilihFotoProfil.setOnClickListener {
            if (isUploadingFoto || isSavingProfil) return@setOnClickListener
            tampilkanDialogPilihFoto()
        }

        binding.btnHapusFotoProfil.setOnClickListener {
            if (isUploadingFoto || isSavingProfil) return@setOnClickListener
            if (fotoPathAktif.isNotBlank()) {
                val fileLama = File(fotoPathAktif)
                if (fileLama.exists()) fileLama.delete()
            }
            if (fotoFileIdAktif.isNotBlank()) {
                fotoFileIdLama = fotoFileIdAktif
            }
            fotoPathAktif = ""
            fotoUrlAktif = ""
            fotoFileIdAktif = ""
            fotoDihapusEksplisit = true
            userSudahMengedit = true
            tampilkanFotoDefault()
            binding.tvStatusProfil.text = "Status: Foto profil ditandai hapus (klik Simpan untuk memperbarui)"
            EparkirToast.show(this, "Foto ditandai hapus, klik Simpan")
        }
    }

    private fun tampilkanDialogPilihFoto() {
        EparkirToast.dismiss(this)
        val density = resources.displayMetrics.density
        val marginPx = (24f * density).toInt()

        val overlayRoot = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#8C000000"))
        }

        val cardView = layoutInflater.inflate(R.layout.dialog_pilih_foto_profil, overlayRoot, false).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                leftMargin = marginPx
                rightMargin = marginPx
            }
            setBackgroundResource(R.drawable.bg_dialog_eparkir_wave)
            isClickable = true
        }

        overlayRoot.addView(cardView)

        val dialog = Dialog(this, android.R.style.Theme_Translucent_NoTitleBar).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(overlayRoot)
            setCancelable(true)
            setCanceledOnTouchOutside(true)
        }

        overlayRoot.setOnClickListener { dialog.dismiss() }

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }

        cardView.findViewById<View>(R.id.btnOpsiKamera)?.setOnClickListener {
            dialog.dismiss()
            cekIzinDanBukaKamera()
        }
        cardView.findViewById<View>(R.id.btnOpsiGaleri)?.setOnClickListener {
            dialog.dismiss()
            pilihGambarLauncher.launch("image/*")
        }

        dialog.show()
    }

    private fun cekIzinDanBukaKamera() {
        val granted = ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (granted) {
            bukaKameraProfil()
        } else {
            izinKameraLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun bukaKameraProfil() {
        val dirFoto = File(filesDir, "operator_photos").apply { if (!exists()) mkdirs() }
        val fileKamera = File(dirFoto, "camera_tmp_${System.currentTimeMillis()}.jpg")
        val uri = runCatching {
            FileProvider.getUriForFile(this, "${applicationContext.packageName}.fileprovider", fileKamera)
        }.getOrNull()

        if (uri == null) {
            binding.tvStatusProfil.text = "Status: Gagal menyiapkan file kamera"
            EparkirToast.show(this, "Gagal menyiapkan file kamera")
            return
        }
        pendingCameraUri = uri
        pendingCameraFile = fileKamera
        ambilKameraLauncher.launch(uri)
    }

    private fun simpanGambarKeInternalDanUpload(uri: Uri, deleteSourceAfterCopy: File? = null) {
        val uidKey = uidAktif.ifBlank { "default_operator" }
        val tokenAktif = sessionStore.getToken().takeIf { it.isNotBlank() && !sessionStore.isTokenExpired() }
        lifecycleScope.launch {
            isUploadingFoto = true
            userSudahMengedit = true
            fotoDihapusEksplisit = false
            perbaruiStatusTombol()
            binding.tvStatusProfil.text = "Status: Memproses & mengunggah foto profil..."

            val prep = withContext(Dispatchers.IO) {
                runCatching {
                    val dirFoto = File(filesDir, "operator_photos").apply { if (!exists()) mkdirs() }
                    val fileTujuan = File(dirFoto, "profil_$uidKey.jpg")
                    contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(fileTujuan).use { output -> input.copyTo(output) }
                    } ?: return@runCatching null

                    val bitmapTerbaca = decodeScaledBitmap(fileTujuan.absolutePath, 400, 400) ?: run {
                        fileTujuan.delete()
                        return@runCatching null
                    }
                    val bytesUpload = ByteArrayOutputStream().use { out ->
                        bitmapTerbaca.compress(Bitmap.CompressFormat.JPEG, 85, out)
                        out.toByteArray()
                    }
                    FileOutputStream(fileTujuan).use { it.write(bytesUpload) }
                    Triple(fileTujuan.absolutePath, bitmapTerbaca, bytesUpload)
                }.also {
                    deleteSourceAfterCopy?.delete()
                }.getOrNull()
            }

            if (isFinishing || isDestroyed) return@launch
            if (prep == null) {
                isUploadingFoto = false
                perbaruiStatusTombol()
                binding.tvStatusProfil.text = "Status: Format gambar tidak didukung atau gagal dibaca"
                EparkirToast.show(this@ProfilOperatorActivity, "Format gambar tidak didukung")
                return@launch
            }

            val (pathLokal, bitmapTerbaca, bytesUpload) = prep
            fotoPathAktif = pathLokal
            binding.ivFotoProfil.clearColorFilter()
            binding.ivFotoProfil.setImageBitmap(bitmapTerbaca)

            val baseName = "profil_${uidKey.replace(Regex("[^A-Za-z0-9_-]"), "_")}"
            val hasil = withContext(Dispatchers.IO) {
                FotoStorageClient.uploadBytes(
                    bytes = bytesUpload,
                    type = FotoType.PROFIL,
                    fileName = "$baseName.jpg",
                    mimeType = "image/jpeg",
                    baseName = baseName,
                    sessionToken = tokenAktif
                )
            }

            if (isFinishing || isDestroyed) return@launch
            isUploadingFoto = false
            perbaruiStatusTombol()

            if (hasil.ok && hasil.url.isNotBlank()) {
                val fileIdBaru = hasil.fileId.trim()
                if (fotoFileIdAktif.isNotBlank() && fileIdBaru.isNotBlank() && fotoFileIdAktif != fileIdBaru) {
                    fotoFileIdLama = fotoFileIdAktif
                }
                fotoUrlAktif = hasil.url.trim()
                fotoFileIdAktif = fileIdBaru
                binding.tvStatusProfil.text = "Status: Foto profil terunggah. Klik Simpan Perubahan Profil."
                EparkirToast.show(this@ProfilOperatorActivity, "Foto terunggah, klik Simpan")
            } else {
                val errMsg = hasil.error.ifBlank { "error" }
                binding.tvStatusProfil.text = "Status: Upload gagal ($errMsg). Foto lokal tetap tersimpan."
                EparkirToast.show(this@ProfilOperatorActivity, "Upload gagal: $errMsg")
            }
        }
    }

    private fun muatFotoProfilDariUrl(url: String) {
        val bersih = url.trim()
        if (bersih.isBlank()) return
        val uidKey = uidAktif.ifBlank { "default_operator" }
        val fileCache = File(File(filesDir, "operator_photos"), "profil_$uidKey.jpg").apply {
            parentFile?.mkdirs()
        }
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                FotoStorageClient.downloadKeFile(bersih, fileCache)
            }
            if (isFinishing || isDestroyed || fotoDihapusEksplisit) return@launch
            if (ok && fileCache.exists() && fileCache.length() > 0L) {
                fotoPathAktif = fileCache.absolutePath
                tampilkanFotoDariPath(fotoPathAktif)
            } else {
                tampilkanFotoDefault()
            }
        }
    }

    private fun decodeScaledBitmap(path: String, reqWidth: Int, reqHeight: Int): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(path, options)
        if (options.outWidth <= 0 || options.outHeight <= 0) return null

        var inSampleSize = 1
        while (options.outHeight / inSampleSize > reqHeight || options.outWidth / inSampleSize > reqWidth) {
            inSampleSize *= 2
        }
        return BitmapFactory.decodeFile(path, BitmapFactory.Options().apply { this.inSampleSize = inSampleSize })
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
        if (uidAktif.isBlank() && emailAkun.isBlank()) return
        binding.tvStatusProfil.text = "Status: Memuat data profil dari D1..."

        lifecycleScope.launch {
            val res = authClient.getProfile(uid = uidAktif, email = emailAkun)
            if (isFinishing || isDestroyed) return@launch

            val user = res.user
            if (!res.ok || user == null) {
                binding.tvStatusProfil.text = "Status: Data profil siap diedit"
                return@launch
            }

            if (user.uid.isNotBlank()) uidAktif = user.uid
            if (user.id > 0L) userIdAktif = user.id
            if (user.email.isNotBlank()) emailAkun = user.email.trim()
            if (user.username.isNotBlank()) usernameLama = user.username.trim().lowercase()

            isBindingInitialData = true
            if (!userSudahMengedit) {
                if (user.fullName.isNotBlank() && binding.etProfilNama.text.isNullOrBlank()) {
                    binding.etProfilNama.setText(user.fullName)
                }
                if (user.nik.isNotBlank() && binding.etProfilNik.text.isNullOrBlank()) {
                    binding.etProfilNik.setText(user.nik.trim())
                }
                if (user.phone.isNotBlank() && binding.etProfilTelepon.text.isNullOrBlank()) {
                    binding.etProfilTelepon.setText(user.phone)
                }
                if (user.username.isNotBlank() && binding.etProfilUsername.text.isNullOrBlank()) {
                    binding.etProfilUsername.setText(user.username)
                }
            }
            isBindingInitialData = false

            binding.tvProfilEmailInfo.text = emailAkun

            if (!fotoDihapusEksplisit) {
                if (user.fotoProfilFileId.isNotBlank() && fotoFileIdAktif.isBlank()) {
                    fotoFileIdAktif = user.fotoProfilFileId.trim()
                }
                if (user.fotoProfilUrl.isNotBlank() && fotoUrlAktif.isBlank()) {
                    fotoUrlAktif = user.fotoProfilUrl.trim()
                    if (fotoPathAktif.isBlank()) muatFotoProfilDariUrl(fotoUrlAktif)
                }
            }
            binding.tvStatusProfil.text = "Status: Data profil siap diedit"
        }
    }

    private fun setupTombolSimpan() {
        binding.btnSimpanProfil.setOnClickListener {
            if (isUploadingFoto) {
                binding.tvStatusProfil.text = "Status: Tunggu upload foto profil selesai dulu"
                EparkirToast.show(this, "Tunggu upload foto selesai")
                return@setOnClickListener
            }
            if (isSavingProfil) return@setOnClickListener

            val namaBaru = binding.etProfilNama.text?.toString()?.trim().orEmpty()
            val nikBaru = binding.etProfilNik.text?.toString()?.trim().orEmpty()
            val teleponBaru = binding.etProfilTelepon.text?.toString()?.trim().orEmpty()
            val usernameBaru = binding.etProfilUsername.text?.toString()?.trim()?.lowercase().orEmpty()

            binding.tilProfilNama.error = if (namaBaru.isEmpty()) "Wajib diisi" else null
            binding.tilProfilNik.error = if (nikBaru.isNotEmpty() && nikBaru.length < 6) "NIK minimal 6 digit" else null
            binding.tilProfilTelepon.error = if (teleponBaru.isEmpty()) "Wajib diisi" else null
            binding.tilProfilUsername.error = if (usernameBaru.isEmpty()) "Wajib diisi" else null

            if (namaBaru.isEmpty() || teleponBaru.isEmpty() || usernameBaru.isEmpty() || binding.tilProfilNik.error != null) {
                binding.tvStatusProfil.text = "Status: Periksa kembali isian profil"
                EparkirToast.show(this, "Periksa kembali isian profil")
                return@setOnClickListener
            }

            val urlFinal = if (fotoDihapusEksplisit) "" else fotoUrlAktif
            val fileIdFinal = if (fotoDihapusEksplisit) "" else fotoFileIdAktif
            val fileIdLamaUntukDihapus = fotoFileIdLama
            val tokenAktif = sessionStore.getToken().takeIf { it.isNotBlank() && !sessionStore.isTokenExpired() }

            isSavingProfil = true
            perbaruiStatusTombol()
            binding.tvStatusProfil.text = "Status: Menyimpan perubahan profil ke D1..."

            lifecycleScope.launch {
                val res = authClient.updateProfile(
                    uid = uidAktif,
                    email = emailAkun,
                    fullName = namaBaru,
                    phone = teleponBaru,
                    username = usernameBaru,
                    nik = nikBaru,
                    fotoProfilUrl = urlFinal,
                    fotoProfilFileId = fileIdFinal
                )
                if (isFinishing || isDestroyed) return@launch

                isSavingProfil = false
                perbaruiStatusTombol()

                if (!res.ok) {
                    val errMsg = res.error.ifBlank { "error" }
                    binding.tvStatusProfil.text = "Status: Gagal menyimpan ke D1 ($errMsg)"
                    EparkirToast.show(this@ProfilOperatorActivity, "Gagal menyimpan: $errMsg")
                    return@launch
                }

                if (fileIdLamaUntukDihapus.isNotBlank() && fileIdLamaUntukDihapus != fileIdFinal) {
                    launch(Dispatchers.IO) {
                        FotoStorageClient.deleteFile(
                            fileId = fileIdLamaUntukDihapus,
                            sessionToken = tokenAktif
                        )
                    }
                }

                fotoUrlAktif = urlFinal
                fotoFileIdAktif = fileIdFinal
                fotoFileIdLama = ""
                fotoDihapusEksplisit = false
                userSudahMengedit = false
                usernameLama = usernameBaru

                sinkronkanSessionStore(
                    nama = namaBaru,
                    telepon = teleponBaru,
                    username = usernameBaru,
                    nik = nikBaru,
                    fotoUrl = fotoUrlAktif,
                    fotoFileId = fotoFileIdAktif
                )
                if (uidAktif.isNotBlank()) {
                    simpanPrefsProfil(
                        uid = uidAktif,
                        path = fotoPathAktif,
                        url = fotoUrlAktif,
                        fileId = fotoFileIdAktif,
                        nik = nikBaru,
                        nama = namaBaru,
                        email = emailAkun
                    )
                }
                binding.tvStatusProfil.text = "Status: Profil berhasil diperbarui"
                EparkirToast.show(this@ProfilOperatorActivity, "Profil berhasil diperbarui")

                setResult(
                    Activity.RESULT_OK,
                    Intent().apply {
                        putExtra("NAMA_OPERATOR", namaBaru)
                        putExtra("NO_TELEPON", teleponBaru)
                        putExtra("EMAIL_AKUN", emailAkun)
                        putExtra("NIK_OPERATOR", nikBaru)
                        putExtra("FOTO_PROFIL_PATH", fotoPathAktif)
                        putExtra("FOTO_PROFIL_URL", fotoUrlAktif)
                    }
                )
            }
        }
    }
}
