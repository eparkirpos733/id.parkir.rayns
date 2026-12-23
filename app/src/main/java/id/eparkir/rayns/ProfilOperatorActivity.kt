package id.eparkir.rayns

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import id.eparkir.rayns.auth.AuthManager
import id.eparkir.rayns.databinding.ActivityProfilOperatorBinding
import java.io.File
import java.io.FileOutputStream

class ProfilOperatorActivity : AppCompatActivity() {

    private lateinit var binding: ActivityProfilOperatorBinding
    private lateinit var authManager: AuthManager

    private var usernameLama: String = ""
    private var nikLama: String = ""
    private var emailAkun: String = ""
    private var fotoPathAktif: String = ""

    private val pilihGambarLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            simpanGambarKeInternal(uri)
        } else {
            binding.tvStatusProfil.text = "Status: Pemilihan foto dibatalkan"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityProfilOperatorBinding.inflate(layoutInflater)
        setContentView(binding.root)

        authManager = AuthManager()

        binding.topAppBarProfil.setNavigationOnClickListener {
            finish()
        }

        emailAkun = intent.getStringExtra("EMAIL_AKUN")
            ?: authManager.emailAktif()
            ?: "operator@eparkir.id"

        val namaAwal = intent.getStringExtra("NAMA_OPERATOR").orEmpty()
        if (namaAwal.isNotBlank()) {
            binding.etProfilNama.setText(namaAwal)
        }
        binding.tvProfilEmailInfo.text = emailAkun

        tampilkanFotoDefault()
        setupTombolFoto()
        setupTombolSimpan()
        muatDataOperator()
    }

    private fun setupTombolFoto() {
        binding.btnPilihFotoProfil.setOnClickListener {
            pilihGambarLauncher.launch("image/*")
        }

        binding.btnHapusFotoProfil.setOnClickListener {
            if (fotoPathAktif.isNotBlank()) {
                val fileLama = File(fotoPathAktif)
                if (fileLama.exists()) {
                    fileLama.delete()
                }
            }
            fotoPathAktif = ""
            tampilkanFotoDefault()
            binding.tvStatusProfil.text = "Status: Foto profil dihapus (simpan untuk memperbarui data)"
        }
    }

    private fun simpanGambarKeInternal(uri: Uri) {
        try {
            val uid = authManager.uidAktif().ifBlank { "default_operator" }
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

            FileOutputStream(fileTujuan).use { out ->
                bitmapTerbaca.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }

            fotoPathAktif = fileTujuan.absolutePath
            binding.ivFotoProfil.clearColorFilter()
            binding.ivFotoProfil.setImageBitmap(bitmapTerbaca)
            binding.tvStatusProfil.text = "Status: Foto profil dipilih. Klik Simpan Perubahan Profil."
        } catch (e: Exception) {
            binding.tvStatusProfil.text = "Status: Gagal memuat foto (${e.localizedMessage ?: "error"})"
        }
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

    private fun muatDataOperator() {
        val uid = authManager.uidAktif()
        if (uid.isBlank()) return

        binding.tvStatusProfil.text = "Status: Memuat data profil..."
        FirebaseDatabase.getInstance().reference
            .child("operators")
            .child(uid)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val namaDb = snapshot.child("nama").getValue(String::class.java).orEmpty()
                    val teleponDb = snapshot.child("noTelepon").getValue(String::class.java).orEmpty()
                    val nikDb = snapshot.child("nik").getValue(String::class.java).orEmpty()
                    val usernameDb = snapshot.child("username").getValue(String::class.java).orEmpty()
                    val emailDb = snapshot.child("email").getValue(String::class.java)
                        ?: emailAkun
                    val fotoDb = snapshot.child("fotoProfilPath").getValue(String::class.java).orEmpty()

                    runOnUiThread {
                        emailAkun = emailDb
                        nikLama = nikDb
                        usernameLama = usernameDb.trim().lowercase()

                        if (namaDb.isNotBlank()) {
                            binding.etProfilNama.setText(namaDb)
                        }
                        if (teleponDb.isNotBlank()) {
                            binding.etProfilTelepon.setText(teleponDb)
                        }
                        if (usernameDb.isNotBlank()) {
                            binding.etProfilUsername.setText(usernameDb)
                        }

                        binding.tvProfilEmailInfo.text = emailDb
                        binding.tvProfilNikInfo.text = if (nikDb.isNotBlank()) "NIK: $nikDb" else "NIK: -"

                        val fileLokalDefault = File(File(filesDir, "operator_photos"), "profil_$uid.jpg").absolutePath
                        fotoPathAktif = when {
                            fotoDb.isNotBlank() && File(fotoDb).exists() -> fotoDb
                            File(fileLokalDefault).exists() -> fileLokalDefault
                            else -> ""
                        }
                        tampilkanFotoDariPath(fotoPathAktif)
                        binding.tvStatusProfil.text = "Status: Data profil siap diedit"
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    runOnUiThread {
                        binding.tvStatusProfil.text = "Status: Gagal memuat profil (${error.message})"
                    }
                }
            })
    }

    private fun setupTombolSimpan() {
        binding.btnSimpanProfil.setOnClickListener {
            val namaBaru = binding.etProfilNama.text?.toString()?.trim().orEmpty()
            val teleponBaru = binding.etProfilTelepon.text?.toString()?.trim().orEmpty()
            val usernameBaru = binding.etProfilUsername.text?.toString()?.trim()?.lowercase().orEmpty()

            if (namaBaru.isEmpty() || teleponBaru.isEmpty() || usernameBaru.isEmpty()) {
                binding.tvStatusProfil.text = "Status: Nama, No. Telepon, dan Username wajib diisi"
                return@setOnClickListener
            }

            val uid = authManager.uidAktif()
            if (uid.isBlank()) {
                binding.tvStatusProfil.text = "Status: Sesi operator tidak ditemukan"
                return@setOnClickListener
            }

            binding.btnSimpanProfil.isEnabled = false
            binding.tvStatusProfil.text = "Status: Menyimpan perubahan profil..."

            val dbRef = FirebaseDatabase.getInstance().reference
            val usernameKeyBaru = sanitizeKey(usernameBaru)
            val usernameKeyLama = sanitizeKey(usernameLama)

            val updates = mutableMapOf<String, Any>(
                "operators/$uid/nama" to namaBaru,
                "operators/$uid/noTelepon" to teleponBaru,
                "operators/$uid/username" to usernameBaru,
                "operators/$uid/email" to emailAkun,
                "operators/$uid/fotoProfilPath" to fotoPathAktif,
                "username_index/$usernameKeyBaru" to mapOf(
                    "email" to emailAkun,
                    "uid" to uid
                )
            )

            if (usernameKeyLama.isNotBlank() && usernameKeyLama != usernameKeyBaru) {
                dbRef.child("username_index").child(usernameKeyLama).removeValue()
            }

            dbRef.updateChildren(updates)
                .addOnSuccessListener {
                    runOnUiThread {
                        usernameLama = usernameBaru
                        binding.btnSimpanProfil.isEnabled = true
                        binding.tvStatusProfil.text = "Status: Profil berhasil diperbarui"

                        val hasilIntent = Intent().apply {
                            putExtra("NAMA_OPERATOR", namaBaru)
                            putExtra("EMAIL_AKUN", emailAkun)
                            putExtra("FOTO_PROFIL_PATH", fotoPathAktif)
                        }
                        setResult(Activity.RESULT_OK, hasilIntent)
                    }
                }
                .addOnFailureListener { err ->
                    runOnUiThread {
                        binding.btnSimpanProfil.isEnabled = true
                        binding.tvStatusProfil.text = "Status: Gagal menyimpan (${err.localizedMessage ?: "error"})"
                    }
                }
        }
    }

    private fun sanitizeKey(raw: String): String {
        return raw.trim()
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
    }
}
