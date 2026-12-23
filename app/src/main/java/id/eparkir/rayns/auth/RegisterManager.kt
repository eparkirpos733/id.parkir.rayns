package id.eparkir.rayns.auth

import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class RegisterManager(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {

    private fun sanitizeKey(raw: String): String {
        return raw.trim()
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
    }

    fun daftarAkunEmail(
        email: String,
        password: String,
        onSukses: (uid: String, emailPengguna: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val emailBersih = email.trim()
        if (emailBersih.isEmpty() || password.length < 6) {
            onGagal("Email wajib diisi dan password minimal 6 karakter")
            return
        }

        auth.createUserWithEmailAndPassword(emailBersih, password)
            .addOnSuccessListener { result ->
                val user = result.user
                onSukses(user?.uid.orEmpty(), user?.email ?: emailBersih)
            }
            .addOnFailureListener { error ->
                onGagal(error.localizedMessage ?: "Gagal mendaftarkan akun baru")
            }
    }

    fun daftarOperatorLengkap(
        nama: String,
        noTelepon: String,
        nik: String,
        username: String,
        email: String,
        password: String,
        onSukses: (uid: String, emailPengguna: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val namaBersih = nama.trim()
        val teleponBersih = noTelepon.trim()
        val nikBersih = nik.trim()
        val usernameBersih = username.trim().lowercase()
        val emailBersih = email.trim()

        if (namaBersih.isEmpty() || teleponBersih.isEmpty() || nikBersih.isEmpty() || usernameBersih.isEmpty()) {
            onGagal("Nama, No. Telepon, NIK, dan Username wajib diisi")
            return
        }
        if (emailBersih.isEmpty() || password.length < 6) {
            onGagal("Email wajib diisi dan password minimal 6 karakter")
            return
        }

        val usernameKey = sanitizeKey(usernameBersih)
        val nikKey = sanitizeKey(nikBersih)
        if (usernameKey.isEmpty() || nikKey.isEmpty()) {
            onGagal("Format NIK atau Username tidak valid")
            return
        }

        val dbRef = database.reference

        // Cek dulu apakah username atau NIK sudah dipakai
        dbRef.child("username_index").child(usernameKey).get()
            .addOnSuccessListener cekUsername@{ usernameSnap ->
                if (usernameSnap.exists()) {
                    onGagal("Username sudah digunakan operator lain")
                    return@cekUsername
                }

                dbRef.child("nik_index").child(nikKey).get()
                    .addOnSuccessListener cekNik@{ nikSnap ->
                        if (nikSnap.exists()) {
                            onGagal("NIK sudah terdaftar")
                            return@cekNik
                        }

                        auth.createUserWithEmailAndPassword(emailBersih, password)
                            .addOnSuccessListener buatAkun@{ result ->
                                val uid = result.user?.uid.orEmpty()
                                val emailAkun = result.user?.email ?: emailBersih
                                val operatorId = uid.ifEmpty { sanitizeKey(emailAkun) }

                                val profilOperator = mapOf(
                                    "uid" to uid,
                                    "nama" to namaBersih,
                                    "noTelepon" to teleponBersih,
                                    "nik" to nikBersih,
                                    "username" to usernameBersih,
                                    "email" to emailAkun
                                )

                                val indexPayload = mapOf(
                                    "email" to emailAkun,
                                    "uid" to uid
                                )

                                val t1 = dbRef.child("operators").child(operatorId).setValue(profilOperator)
                                val t2 = dbRef.child("username_index").child(usernameKey).setValue(indexPayload)
                                val t3 = dbRef.child("nik_index").child(nikKey).setValue(indexPayload)

                                Tasks.whenAll(t1, t2, t3)
                                    .addOnSuccessListener {
                                        onSukses(uid, emailAkun)
                                    }
                                    .addOnFailureListener { dbError ->
                                        onGagal(dbError.localizedMessage ?: "Akun dibuat, namun gagal menyimpan data profil ke database")
                                    }
                            }
                            .addOnFailureListener { authError ->
                                onGagal(authError.localizedMessage ?: "Gagal mendaftarkan akun operator")
                            }
                    }
                    .addOnFailureListener { err ->
                        onGagal(err.localizedMessage ?: "Gagal memeriksa ketersediaan NIK")
                    }
            }
            .addOnFailureListener { err ->
                onGagal(err.localizedMessage ?: "Gagal memeriksa ketersediaan Username")
            }
    }
}
