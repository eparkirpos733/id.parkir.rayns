package id.eparkir.rayns.masuk.config

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import id.eparkir.rayns.masuk.model.TransaksiMasukItem
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

class MasukFirebaseStore(
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val rootTransaksiRef = database.getReference("parking_transactions")
    private val lokasiRef = database.getReference("active_location")

    companion object {
        private const val DB_API_BASE_URL = "https://db.eparkir.my.id"
    }

    data class OperatorSession(
        val uid: String,
        val email: String,
        val userKey: String
    )

    private fun sanitasiKey(raw: String): String {
        val cleaned = raw.trim()
            .lowercase()
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
            .replace("@", "_")
        return cleaned.ifBlank { "guest" }
    }

    fun getOperatorSession(
        overrideUid: String = "",
        overrideEmail: String = ""
    ): OperatorSession {
        val currentUser = auth.currentUser
        val uid = overrideUid.trim().ifBlank { currentUser?.uid.orEmpty().trim() }
        val email = overrideEmail.trim().ifBlank { currentUser?.email.orEmpty().trim() }
        val userKey = when {
            uid.isNotBlank() -> sanitasiKey(uid)
            email.isNotBlank() -> sanitasiKey(email)
            else -> "anonymous_operator"
        }
        return OperatorSession(uid = uid, email = email, userKey = userKey)
    }

    fun transaksiRefForUser(session: OperatorSession = getOperatorSession()) =
        rootTransaksiRef.child(session.userKey)

    fun buatIdTransaksiBaru(session: OperatorSession = getOperatorSession()): String? =
        transaksiRefForUser(session).push().key

    fun simpanTransaksiMasuk(
        item: TransaksiMasukItem,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        val session = getOperatorSession(
            overrideUid = item.operatorUid,
            overrideEmail = item.operatorEmail
        )
        val itemFinal = item.copy(
            operatorUid = item.operatorUid.ifBlank { session.uid },
            operatorEmail = item.operatorEmail.ifBlank { session.email }
        )

        val payload = mapOf(
            "id" to itemFinal.id,
            "operatorUid" to itemFinal.operatorUid,
            "operatorEmail" to itemFinal.operatorEmail,
            "userKey" to session.userKey,
            "platNomor" to itemFinal.platNomor,
            "jenisKendaraan" to itemFinal.jenisKendaraan,
            "waktuMasuk" to itemFinal.waktuMasuk,
            "waktuMasukMillis" to itemFinal.waktuMasukMillis,
            "kodeBarcode" to itemFinal.kodeBarcode,
            "formatBarcode" to itemFinal.formatBarcode,
            "fotoKendaraanUrl" to itemFinal.fotoKendaraanUrl,
            "fotoKendaraanBase64" to itemFinal.fotoKendaraanBase64,
            "kodeGate" to itemFinal.kodeGate,
            "namaLokasi" to itemFinal.namaLokasi,
            "alamatLokasi" to itemFinal.alamatLokasi,
            "tarifAwal" to itemFinal.tarifAwal,
            "status" to itemFinal.status,
            "tercetak" to itemFinal.tercetak
        )

        transaksiRefForUser(session).child(itemFinal.id).setValue(payload)
            .addOnSuccessListener {
                sinkronkanUpsertKeD1(itemFinal, session)
                onSukses()
            }
            .addOnFailureListener { error ->
                sinkronkanUpsertKeD1(itemFinal, session)
                onGagal(error.localizedMessage ?: "Gagal menyimpan data kendaraan masuk")
            }
    }

    fun tandaiStrukTercetak(
        transaksiId: String,
        onSukses: () -> Unit = {},
        onGagal: (String) -> Unit = {}
    ) {
        if (transaksiId.isBlank()) return
        val session = getOperatorSession()
        val bodyD1 = JSONObject().apply {
            put("id", transaksiId)
            put("user_key", session.userKey)
            put("operator_uid", session.uid)
            put("operator_email", session.email)
            put("tercetak", true)
            put("updated_at", System.currentTimeMillis())
        }

        transaksiRefForUser(session).child(transaksiId).child("tercetak").setValue(true)
            .addOnSuccessListener {
                kirimPostKeD1("/entries/printed", bodyD1)
                onSukses()
            }
            .addOnFailureListener { error ->
                kirimPostKeD1("/entries/printed", bodyD1)
                onGagal(error.localizedMessage ?: "Gagal memperbarui status cetak")
            }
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
        if (transaksiId.isBlank()) {
            onGagal("ID transaksi tidak ditemukan")
            return
        }
        val session = getOperatorSession()
        val updateMap = mutableMapOf<String, Any>(
            "platNomor" to platNomor,
            "jenisKendaraan" to jenisKendaraan,
            "operatorUid" to session.uid,
            "operatorEmail" to session.email,
            "userKey" to session.userKey
        )
        if (waktuMasuk != null) updateMap["waktuMasuk"] = waktuMasuk
        if (waktuMasukMillis != null) updateMap["waktuMasukMillis"] = waktuMasukMillis

        transaksiRefForUser(session).child(transaksiId).updateChildren(updateMap)
            .addOnSuccessListener {
                sinkronkanItemTerbaruKeD1(transaksiId, session)
                onSukses()
            }
            .addOnFailureListener { error ->
                sinkronkanItemTerbaruKeD1(transaksiId, session)
                onGagal(error.localizedMessage ?: "Gagal memperbarui transaksi masuk")
            }
    }

    fun hapusTransaksiMasuk(
        transaksiId: String,
        onSukses: () -> Unit,
        onGagal: (String) -> Unit
    ) {
        if (transaksiId.isBlank()) {
            onGagal("ID transaksi tidak ditemukan")
            return
        }
        val session = getOperatorSession()
        val bodyD1 = JSONObject().apply {
            put("id", transaksiId)
            put("user_key", session.userKey)
            put("operator_uid", session.uid)
            put("operator_email", session.email)
            put("updated_at", System.currentTimeMillis())
        }

        transaksiRefForUser(session).child(transaksiId).removeValue()
            .addOnSuccessListener {
                kirimPostKeD1("/entries/delete", bodyD1)
                onSukses()
            }
            .addOnFailureListener { error ->
                kirimPostKeD1("/entries/delete", bodyD1)
                onGagal(error.localizedMessage ?: "Gagal menghapus transaksi masuk")
            }
    }

    fun muatDetailTransaksi(
        transaksiId: String,
        onResult: (TransaksiMasukItem?) -> Unit
    ) {
        if (transaksiId.isBlank()) {
            onResult(null)
            return
        }
        val session = getOperatorSession()
        transaksiRefForUser(session).child(transaksiId).get()
            .addOnSuccessListener { child ->
                if (!child.exists()) {
                    onResult(null)
                    return@addOnSuccessListener
                }
                onResult(mapSnapshotToItem(child, session))
            }
            .addOnFailureListener {
                onResult(null)
            }
    }

    private fun mapSnapshotToItem(
        child: DataSnapshot,
        session: OperatorSession
    ): TransaksiMasukItem {
        val status = child.child("status").getValue(String::class.java).orEmpty().ifBlank { "MASUK" }
        return TransaksiMasukItem(
            id = child.child("id").getValue(String::class.java) ?: child.key.orEmpty(),
            operatorUid = child.child("operatorUid").getValue(String::class.java).orEmpty().ifBlank { session.uid },
            operatorEmail = child.child("operatorEmail").getValue(String::class.java).orEmpty().ifBlank { session.email },
            platNomor = child.child("platNomor").getValue(String::class.java).orEmpty(),
            jenisKendaraan = child.child("jenisKendaraan").getValue(String::class.java).orEmpty(),
            waktuMasuk = child.child("waktuMasuk").getValue(String::class.java).orEmpty(),
            waktuMasukMillis = child.child("waktuMasukMillis").getValue(Long::class.java) ?: 0L,
            kodeBarcode = child.child("kodeBarcode").getValue(String::class.java).orEmpty(),
            formatBarcode = child.child("formatBarcode").getValue(String::class.java).orEmpty(),
            fotoKendaraanUrl = child.child("fotoKendaraanUrl").getValue(String::class.java).orEmpty(),
            fotoKendaraanBase64 = child.child("fotoKendaraanBase64").getValue(String::class.java).orEmpty(),
            kodeGate = child.child("kodeGate").getValue(String::class.java).orEmpty(),
            namaLokasi = child.child("namaLokasi").getValue(String::class.java).orEmpty(),
            alamatLokasi = child.child("alamatLokasi").getValue(String::class.java).orEmpty(),
            tarifAwal = child.child("tarifAwal").getValue(Long::class.java) ?: 0L,
            status = status,
            tercetak = child.child("tercetak").getValue(Boolean::class.java) ?: false
        )
    }

    private fun sinkronkanItemTerbaruKeD1(transaksiId: String, session: OperatorSession) {
        transaksiRefForUser(session).child(transaksiId).get().addOnSuccessListener { child ->
            if (!child.exists()) return@addOnSuccessListener
            val item = mapSnapshotToItem(child, session)
            sinkronkanUpsertKeD1(item, session)
        }
    }

    private fun sinkronkanUpsertKeD1(item: TransaksiMasukItem, session: OperatorSession) {
        val body = JSONObject().apply {
            put("id", item.id)
            put("user_key", session.userKey)
            put("operator_uid", item.operatorUid.ifBlank { session.uid })
            put("operator_email", item.operatorEmail.ifBlank { session.email })
            put("lokasi_key", sanitasiKey(item.namaLokasi))
            put("nama_lokasi", item.namaLokasi)
            put("kode_gate", item.kodeGate)
            put("alamat_lokasi", item.alamatLokasi)
            put("plat_nomor", item.platNomor)
            put("jenis_kendaraan", item.jenisKendaraan)
            put("waktu_masuk", item.waktuMasuk)
            put("waktu_masuk_millis", item.waktuMasukMillis)
            put("kode_barcode", item.kodeBarcode)
            put("format_barcode", item.formatBarcode)
            put("foto_kendaraan_url", item.fotoKendaraanUrl)
            put("tarif_awal", item.tarifAwal)
            put("status", item.status)
            put("tercetak", item.tercetak)
            put("updated_at", System.currentTimeMillis())
        }
        kirimPostKeD1("/entries/upsert", body)
    }

    private fun kirimPostKeD1(endpointPath: String, body: JSONObject) {
        Thread {
            try {
                val conn = (URL("$DB_API_BASE_URL$endpointPath").openConnection() as HttpURLConnection).apply {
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
                // Abaikan error jaringan agar tidak mengganggu alur utama
            }
        }.start()
    }

    fun muatLokasiAktif(
        onResult: (kodeGate: String, namaLokasi: String, alamatLokasi: String) -> Unit
    ) {
        lokasiRef.get()
            .addOnSuccessListener { snap ->
                val kode = snap.child("kodeGate").getValue(String::class.java).orEmpty().trim()
                val nama = snap.child("namaLokasi").getValue(String::class.java).orEmpty().trim()
                val alamat = snap.child("alamatLokasi").getValue(String::class.java)
                    ?.trim()
                    ?.takeIf { it.isNotEmpty() }
                    ?: snap.child("alamat").getValue(String::class.java).orEmpty().trim()
                onResult(kode, nama, alamat)
            }
            .addOnFailureListener {
                onResult("", "", "")
            }
    }

    fun amatiKendaraanMasukAktif(
        onUpdate: (List<TransaksiMasukItem>) -> Unit,
        onError: (String) -> Unit
    ): Pair<ValueEventListener, com.google.firebase.database.DatabaseReference> {
        val session = getOperatorSession()
        val userTransaksiRef = transaksiRefForUser(session)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val daftar = mutableListOf<TransaksiMasukItem>()
                for (child in snapshot.children) {
                    val item = mapSnapshotToItem(child, session)
                    if (item.status.equals("MASUK", ignoreCase = true)) {
                        daftar.add(item)
                    }
                }
                onUpdate(daftar.sortedByDescending { it.waktuMasukMillis })
            }

            override fun onCancelled(error: DatabaseError) {
                onError(error.message)
            }
        }
        userTransaksiRef.addValueEventListener(listener)
        return listener to userTransaksiRef
    }

    fun lepasListener(
        ref: com.google.firebase.database.DatabaseReference,
        listener: ValueEventListener
    ) {
        ref.removeEventListener(listener)
    }
}
