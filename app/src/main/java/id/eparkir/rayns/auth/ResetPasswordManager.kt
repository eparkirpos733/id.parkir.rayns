package id.eparkir.rayns.auth

import android.util.Patterns
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class ResetPasswordManager(
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance()
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val resetApiUrl = "https://api.eparkir.my.id"

    fun kirimResetPassword(
        email: String,
        onSukses: (emailTujuan: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val emailBersih = email.trim().lowercase()
        if (emailBersih.isEmpty()) {
            onGagal("Masukkan email akun untuk reset password")
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(emailBersih).matches()) {
            onGagal("Format email tidak valid")
            return
        }

        scope.launch {
            val hasil = withContext(Dispatchers.IO) {
                kirimPostKeResetApi(emailBersih)
            }
            if (hasil.first) {
                onSukses(emailBersih)
            } else {
                onGagal(hasil.second)
            }
        }
    }

    private fun kirimPostKeResetApi(email: String): Pair<Boolean, String> {
        var connection: HttpURLConnection? = null
        return try {
            val payload = JSONObject().put("email", email).toString()
            val url = URL(resetApiUrl)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 15_000
                readTimeout = 15_000
                doOutput = true
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(payload)
                writer.flush()
            }

            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val responText = stream?.let { input ->
                BufferedReader(InputStreamReader(input, Charsets.UTF_8)).use { it.readText() }
            }.orEmpty().trim()

            if (responText.isEmpty()) {
                return Pair(false, "Respons kosong dari server (HTTP $code)")
            }

            val json = JSONObject(responText)
            val sukses = json.optBoolean("success", code in 200..299)
            val pesan = json.optString(
                "message",
                if (sukses) {
                    "Tautan reset password berhasil dikirim"
                } else {
                    "Gagal mengirim email reset password"
                }
            )
            Pair(sukses, pesan)
        } catch (e: Exception) {
            Pair(false, e.localizedMessage ?: "Gagal terhubung ke server reset password")
        } finally {
            connection?.disconnect()
        }
    }

    fun kirimResetPasswordIdentitas(
        identitas: String,
        onSukses: (emailTujuan: String) -> Unit,
        onGagal: (pesan: String) -> Unit
    ) {
        val identitasBersih = identitas.trim()
        if (identitasBersih.isEmpty()) {
            onGagal("Masukkan Email, Username, atau NIK akun terdaftar")
            return
        }

        if (identitasBersih.contains("@")) {
            kirimResetPassword(
                email = identitasBersih,
                onSukses = onSukses,
                onGagal = onGagal
            )
            return
        }

        val dbRef = database.reference
        val usernameKey = identitasBersih.lowercase().replace(".", "_")

        dbRef.child("username_index").child(usernameKey)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val emailDariUsername = snapshot.child("email").getValue(String::class.java)
                    if (!emailDariUsername.isNullOrBlank()) {
                        kirimResetPassword(
                            email = emailDariUsername,
                            onSukses = onSukses,
                            onGagal = onGagal
                        )
                    } else {
                        dbRef.child("nik_index").child(identitasBersih)
                            .addListenerForSingleValueEvent(object : ValueEventListener {
                                override fun onDataChange(nikSnapshot: DataSnapshot) {
                                    val emailDariNik = nikSnapshot.child("email").getValue(String::class.java)
                                    if (!emailDariNik.isNullOrBlank()) {
                                        kirimResetPassword(
                                            email = emailDariNik,
                                            onSukses = onSukses,
                                            onGagal = onGagal
                                        )
                                    } else {
                                        onGagal("Email / Username / NIK tidak ditemukan")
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
}
