package id.eparkir.rayns.tarif.config

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

class TarifFirebaseStore {

    private val databaseRef = FirebaseDatabase.getInstance().reference.child("tariff_rules")
    private val ioExecutor = Executors.newCachedThreadPool()

    companion object {
        private const val BASE_URL = "https://db.eparkir.my.id"
        private const val GLOBAL_KEY = "global"
    }

    fun muat(
        onSukses: (AturanTarifParkir) -> Unit,
        onGagal: (String) -> Unit
    ) {
        databaseRef.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (snapshot.exists()) {
                    val aturan = AturanTarifParkir(
                        tarifPertamaMotor = snapshot.child("tarifPertamaMotor").getValue(Long::class.java) ?: 0L,
                        tarifBerikutnyaMotor = snapshot.child("tarifBerikutnyaMotor").getValue(Long::class.java) ?: 0L,
                        tarifPertamaMobil = snapshot.child("tarifPertamaMobil").getValue(Long::class.java) ?: 0L,
                        tarifBerikutnyaMobil = snapshot.child("tarifBerikutnyaMobil").getValue(Long::class.java) ?: 0L,
                        catatanTiketHilang = snapshot.child("catatanTiketHilang").getValue(String::class.java).orEmpty(),
                        dendaTiketHilang = snapshot.child("dendaTiketHilang").getValue(Long::class.java) ?: 0L
                    )
                    onSukses(aturan)
                } else {
                    muatDariDbApi(
                        onSukses = onSukses,
                        onGagal = { onSukses(AturanTarifParkir()) }
                    )
                }
            }

            override fun onCancelled(error: DatabaseError) {
                muatDariDbApi(
                    onSukses = onSukses,
                    onGagal = { onGagal(error.message) }
                )
            }
        })
    }

    fun simpan(
        aturan: AturanTarifParkir,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        val nowMillis = System.currentTimeMillis()
        val payload = mapOf(
            "tarifPertamaMotor" to aturan.tarifPertamaMotor,
            "tarifBerikutnyaMotor" to aturan.tarifBerikutnyaMotor,
            "tarifPertamaMobil" to aturan.tarifPertamaMobil,
            "tarifBerikutnyaMobil" to aturan.tarifBerikutnyaMobil,
            "catatanTiketHilang" to aturan.catatanTiketHilang,
            "dendaTiketHilang" to aturan.dendaTiketHilang,
            "diperbaruiPada" to nowMillis
        )

        databaseRef.setValue(payload)
            .addOnSuccessListener {
                kirimKeDbApi(aturan = aturan, updatedAt = nowMillis)
                onSukses()
            }
            .addOnFailureListener { e ->
                kirimKeDbApi(aturan = aturan, updatedAt = nowMillis)
                onGagal(e.localizedMessage ?: "Gagal menyimpan aturan tarif")
            }
    }

    fun tutupExecutor() {
        if (!ioExecutor.isShutdown) {
            ioExecutor.shutdownNow()
        }
    }

    private fun kirimKeDbApi(
        aturan: AturanTarifParkir,
        updatedAt: Long
    ) {
        if (ioExecutor.isShutdown) return
        ioExecutor.execute {
            try {
                val body = JSONObject().apply {
                    put("lokasi_key", GLOBAL_KEY)
                    put("template_key", GLOBAL_KEY)
                    put("tarif_pertama_motor", aturan.tarifPertamaMotor)
                    put("tarif_berikutnya_motor", aturan.tarifBerikutnyaMotor)
                    put("tarif_pertama_mobil", aturan.tarifPertamaMobil)
                    put("tarif_berikutnya_mobil", aturan.tarifBerikutnyaMobil)
                    put("catatan_tiket_hilang", aturan.catatanTiketHilang)
                    put("denda_tiket_hilang", aturan.dendaTiketHilang)
                    put("updated_at", updatedAt)
                }

                val conn = (URL("$BASE_URL/tariffs/upsert").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(body.toString())
                    writer.flush()
                }
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {
                // Abaikan error jaringan agar tidak mengganggu UI
            }
        }
    }

    private fun muatDariDbApi(
        onSukses: (AturanTarifParkir) -> Unit,
        onGagal: () -> Unit
    ) {
        if (ioExecutor.isShutdown) {
            onGagal()
            return
        }
        ioExecutor.execute {
            try {
                val encodedKey = URLEncoder.encode(GLOBAL_KEY, "UTF-8")
                val conn = (URL("$BASE_URL/tariffs?lokasi_key=$encodedKey").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(raw)
                val rule = json.optJSONObject("rule")
                if (json.optBoolean("ok", false) && rule != null) {
                    val aturan = AturanTarifParkir(
                        tarifPertamaMotor = rule.optLong("tarif_pertama_motor", 0L),
                        tarifBerikutnyaMotor = rule.optLong("tarif_berikutnya_motor", 0L),
                        tarifPertamaMobil = rule.optLong("tarif_pertama_mobil", 0L),
                        tarifBerikutnyaMobil = rule.optLong("tarif_berikutnya_mobil", 0L),
                        catatanTiketHilang = rule.optString("catatan_tiket_hilang", ""),
                        dendaTiketHilang = rule.optLong("denda_tiket_hilang", 0L)
                    )
                    onSukses(aturan)
                } else {
                    onGagal()
                }
            } catch (_: Exception) {
                onGagal()
            }
        }
    }
}
