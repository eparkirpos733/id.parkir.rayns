package id.eparkir.rayns.auth

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

class AuthManager(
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

    fun uidAktif(): String = runCatching { auth.currentUser?.uid.orEmpty() }.getOrDefault("")

    fun emailAktif(): String? = runCatching {
        val user = auth.currentUser
        if (user == null || user.isAnonymous) null else user.email
    }.getOrNull()

    fun sudahLoginOperator(): Boolean = runCatching {
        val user = auth.currentUser
        user != null && !user.isAnonymous
    }.getOrDefault(false)

    fun pastikanLoginAnonim(
        onSukses: (uid: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val currentUser = auth.currentUser
        if (currentUser != null) {
            onSukses(currentUser.uid)
            return
        }

        auth.signInAnonymously()
            .addOnSuccessListener { result ->
                onSukses(result.user?.uid.orEmpty())
            }
            .addOnFailureListener { error ->
                onGagal(error.localizedMessage ?: "Gagal autentikasi anonim Firebase")
            }
    }

    fun loginEmail(
        email: String,
        password: String,
        onSukses: (uid: String, emailPengguna: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val emailBersih = email.trim()
        if (emailBersih.isEmpty() || password.isEmpty()) {
            onGagal("Email dan password wajib diisi")
            return
        }

        auth.signInWithEmailAndPassword(emailBersih, password)
            .addOnSuccessListener { result ->
                val user = result.user
                onSukses(user?.uid.orEmpty(), user?.email ?: emailBersih)
            }
            .addOnFailureListener { error ->
                onGagal(error.localizedMessage ?: "Gagal login")
            }
    }

    fun loginIdentitas(
        identitas: String,
        password: String,
        onSukses: (uid: String, emailPengguna: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val identitasBersih = identitas.trim()
        if (identitasBersih.isEmpty() || password.isEmpty()) {
            onGagal("Username / NIK / Email dan password wajib diisi")
            return
        }

        if (identitasBersih.contains("@")) {
            loginEmail(
                email = identitasBersih,
                password = password,
                onSukses = onSukses,
                onGagal = onGagal
            )
            return
        }

        val dbRef = database.reference
        val usernameKey = sanitizeKey(identitasBersih.lowercase())
        val nikKey = sanitizeKey(identitasBersih)

        dbRef.child("username_index").child(usernameKey)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val emailDariUsername = if (snapshot.exists()) {
                        snapshot.child("email").getValue(String::class.java)
                    } else {
                        null
                    }

                    if (!emailDariUsername.isNullOrBlank()) {
                        loginEmail(
                            email = emailDariUsername,
                            password = password,
                            onSukses = onSukses,
                            onGagal = onGagal
                        )
                    } else {
                        dbRef.child("nik_index").child(nikKey)
                            .addListenerForSingleValueEvent(object : ValueEventListener {
                                override fun onDataChange(nikSnapshot: DataSnapshot) {
                                    val emailDariNik = if (nikSnapshot.exists()) {
                                        nikSnapshot.child("email").getValue(String::class.java)
                                    } else {
                                        null
                                    }

                                    if (!emailDariNik.isNullOrBlank()) {
                                        loginEmail(
                                            email = emailDariNik,
                                            password = password,
                                            onSukses = onSukses,
                                            onGagal = onGagal
                                        )
                                    } else {
                                        onGagal("Username / NIK tidak ditemukan")
                                    }
                                }

                                override fun onCancelled(error: DatabaseError) {
                                    onGagal(error.message)
                                }
                            })
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    onGagal(error.message)
                }
            })
    }

    fun logoutBersih() {
        runCatching { auth.signOut() }
    }

    fun logoutKeAnonim(
        onSukses: (uid: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        runCatching { auth.signOut() }
        auth.signInAnonymously()
            .addOnSuccessListener { result ->
                onSukses(result.user?.uid.orEmpty())
            }
            .addOnFailureListener { error ->
                onGagal(error.localizedMessage ?: "Gagal autentikasi anonim Firebase")
            }
    }
}
