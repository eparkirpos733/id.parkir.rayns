package id.eparkir.rayns.keluar.config

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import id.eparkir.rayns.model.SesiOperator
import id.eparkir.rayns.model.StatusTiket
import id.eparkir.rayns.model.TiketParkir
import java.text.SimpleDateFormat
import java.util.Locale

class KeluarFirebaseStore(
    private val database: FirebaseDatabase = FirebaseDatabase.getInstance(),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val d1ApiClient: D1ApiClient = D1ApiClient()
) {
    private val rootTiketRef = database.getReference("tiket_parkir")
    private val rootTransaksiRef = database.getReference("parking_transactions")
    private val rootLokasiRef = database.getReference("active_location")

    private val kodeBarcodeById = mutableMapOf<String, String>()
    private val kodeGateById = mutableMapOf<String, String>()
    private val namaLokasiById = mutableMapOf<String, String>()

    @Volatile
    private var lokasiKeyAktif: String = "default"

    fun getOperatorSession(): SesiOperator {
        val user = auth.currentUser
        val uid = user?.uid.orEmpty().trim()
        val email = user?.email?.trim()?.takeIf { it.isNotEmpty() }
        val isAnonim = user?.isAnonymous ?: true
        return SesiOperator(uid = uid, email = email, isAnonim = isAnonim)
    }

    private fun userKey(session: SesiOperator = getOperatorSession()): String {
        val raw = when {
            session.uid.isNotBlank() -> session.uid
            !session.email.isNullOrBlank() -> session.email.orEmpty()
            else -> "guest"
        }
        return raw.replace(Regex("[.#$\\[\\]/]"), "_")
    }

    private fun sanitizeKey(raw: String): String =
        raw.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").ifBlank { "default" }

    private fun userTransaksiRef(session: SesiOperator = getOperatorSession()): DatabaseReference =
        rootTransaksiRef.child(userKey(session))

    private fun userTiketRef(session: SesiOperator = getOperatorSession()): DatabaseReference =
        rootTiketRef.child(userKey(session))

    private fun userLokasiRef(session: SesiOperator = getOperatorSession()): DatabaseReference =
        rootLokasiRef.child(userKey(session))

    fun ambilKodeBarcode(id: String): String = kodeBarcodeById[id].orEmpty()
    fun ambilKodeGate(id: String): String = kodeGateById[id].orEmpty()
    fun ambilNamaLokasi(id: String): String = namaLokasiById[id].orEmpty()

    fun muatLokasiAktif(onResult: (kodeGate: String, namaLokasi: String, alamatLokasi: String) -> Unit) {
        val session = getOperatorSession()
        userLokasiRef(session).get()
            .addOnSuccessListener { snap ->
                val kode = snap.child("kodeGate").getValue(String::class.java).orEmpty().trim()
                val nama = snap.child("namaLokasi").getValue(String::class.java).orEmpty().trim()
                val alamat = snap.child("alamatLokasi").getValue(String::class.java).orEmpty().trim()

                if (kode.isNotEmpty() || nama.isNotEmpty() || alamat.isNotEmpty()) {
                    lokasiKeyAktif = sanitizeKey(kode.ifBlank { nama })
                    onResult(kode, nama, alamat)
                } else {
                    rootLokasiRef.get()
                        .addOnSuccessListener { fallbackSnap ->
                            val fk = fallbackSnap.child("kodeGate").getValue(String::class.java).orEmpty().trim()
                            val fn = fallbackSnap.child("namaLokasi").getValue(String::class.java).orEmpty().trim()
                            val fa = fallbackSnap.child("alamatLokasi").getValue(String::class.java).orEmpty().trim()
                            lokasiKeyAktif = sanitizeKey(fk.ifBlank { fn })
                            onResult(fk, fn, fa)
                        }
                        .addOnFailureListener { onResult("", "", "") }
                }
            }
            .addOnFailureListener { onResult("", "", "") }
    }

    fun simpanLokasiAktif(
        kodeGate: String,
        namaLokasi: String,
        alamatLokasi: String,
        onComplete: ((Boolean) -> Unit)? = null
    ) {
        val session = getOperatorSession()
        lokasiKeyAktif = sanitizeKey(kodeGate.ifBlank { namaLokasi })
        val payload = LinkedHashMap<String, Any>().apply {
            put("operatorUid", session.uid)
            put("operatorEmail", session.email.orEmpty())
            put("kodeGate", kodeGate.trim())
            put("namaLokasi", namaLokasi.trim())
            put("alamatLokasi", alamatLokasi.trim())
            put("updatedAt", System.currentTimeMillis())
        }
        userLokasiRef(session).updateChildren(payload)
            .addOnSuccessListener { onComplete?.invoke(true) }
            .addOnFailureListener { onComplete?.invoke(false) }
    }

    fun amatiKendaraanMasukAktif(
        onUpdate: (List<TiketParkir>) -> Unit,
        onError: (String) -> Unit
    ): Pair<ValueEventListener, DatabaseReference> {
        val session = getOperatorSession()
        val targetRef = userTransaksiRef(session)
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val hasil = mutableListOf<TiketParkir>()
                for (child in snapshot.children) {
                    val status = child.child("status").getValue(String::class.java).orEmpty()
                    if (status.equals(StatusTiket.MASUK.name, ignoreCase = true)) {
                        snapshotToTiketParkir(child)?.let { hasil.add(it) }
                    }
                }
                onUpdate(hasil.sortedByDescending { it.waktuMasuk })
            }

            override fun onCancelled(error: DatabaseError) = onError(error.message)
        }
        targetRef.addValueEventListener(listener)
        return listener to targetRef
    }

    fun lepasListenerTransaksi(ref: DatabaseReference, listener: ValueEventListener) {
        ref.removeEventListener(listener)
    }

    fun cariTiketMasukByPlat(
        platBersih: String,
        onHasil: (TiketParkir?) -> Unit,
        onError: (String) -> Unit
    ) {
        val query = platBersih.trim().uppercase()
        if (query.isEmpty()) {
            onHasil(null)
            return
        }

        val session = getOperatorSession()
        val transRef = userTransaksiRef(session)
        val tktRef = userTiketRef(session)
        val kompakQuery = query.replace("\\s+".toRegex(), "")

        transRef.get()
            .addOnSuccessListener { transSnap ->
                val dariTransaksi = cocokanTiket(transSnap, query, kompakQuery)
                if (dariTransaksi != null) {
                    onHasil(dariTransaksi)
                    return@addOnSuccessListener
                }
                tktRef.get()
                    .addOnSuccessListener { tiketSnap -> onHasil(cocokanTiket(tiketSnap, query, kompakQuery)) }
                    .addOnFailureListener { err -> onError(err.localizedMessage ?: "Gagal mencari tiket parkir") }
            }
            .addOnFailureListener { err -> onError(err.localizedMessage ?: "Gagal mencari data kendaraan masuk") }
    }

    private fun cocokanTiket(snap: DataSnapshot, query: String, kompakQuery: String): TiketParkir? =
        snap.children.mapNotNull { child ->
            val status = child.child("status").getValue(String::class.java).orEmpty()
            if (!status.equals(StatusTiket.MASUK.name, ignoreCase = true)) return@mapNotNull null
            val tiket = snapshotToTiketParkir(child) ?: return@mapNotNull null

            val platUpper = tiket.platNomor.trim().uppercase()
            val platKompak = platUpper.replace("\\s+".toRegex(), "")
            val barcodeUpper = kodeBarcodeById[tiket.id].orEmpty().trim().uppercase()
            val barcodeKompak = barcodeUpper.replace("\\s+".toRegex(), "")
            val idUpper = tiket.id.trim().uppercase()

            val cocok = platUpper == query ||
                platKompak == kompakQuery ||
                barcodeUpper == query ||
                barcodeKompak == kompakQuery ||
                idUpper == query ||
                (kompakQuery.length >= 4 && (platKompak.contains(kompakQuery) || barcodeKompak.contains(kompakQuery)))
            if (cocok) tiket else null
        }.maxByOrNull { it.waktuMasuk }

    fun simpanTiketKeluar(
        tiketSelesai: TiketParkir,
        tarifAwal: Long = 0L,
        tarifPerJam: Long = 0L,
        onSuccess: () -> Unit,
        onFailure: (String) -> Unit
    ) {
        if (tiketSelesai.id.isBlank()) {
            onFailure("ID transaksi tidak valid")
            return
        }

        val session = getOperatorSession()
        val transRef = userTransaksiRef(session)
        val tktRef = userTiketRef(session)
        val keluarMillis = tiketSelesai.waktuKeluar ?: System.currentTimeMillis()
        val formatWaktu = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).apply { isLenient = false }
        val waktuKeluarStr = if (keluarMillis > 0L) formatWaktu.format(keluarMillis) else ""
        val waktuMasukStr = if (tiketSelesai.waktuMasuk > 0L) formatWaktu.format(tiketSelesai.waktuMasuk) else ""

        val updates = LinkedHashMap<String, Any>().apply {
            put("operatorUid", session.uid)
            put("operatorEmail", session.email.orEmpty())
            put("status", StatusTiket.KELUAR.name)
            put("waktuKeluar", keluarMillis)
            put("waktuKeluarMillis", keluarMillis)
            put("waktuKeluarStr", waktuKeluarStr)
            put("totalBiaya", tiketSelesai.totalBiaya)
            put("biayaParkir", tiketSelesai.totalBiaya)
            put("tarif", tiketSelesai.totalBiaya)
            if (tiketSelesai.waktuMasuk > 0L) {
                put("waktuMasuk", tiketSelesai.waktuMasuk)
                put("waktuMasukMillis", tiketSelesai.waktuMasuk)
                put("waktuMasukStr", waktuMasukStr)
            }
            if (tarifAwal > 0L) put("tarifAwal", tarifAwal)
            if (tarifPerJam > 0L) put("tarifPerJam", tarifPerJam)
        }

        val kodeGate = kodeGateById[tiketSelesai.id].orEmpty()
        val namaLokasi = namaLokasiById[tiketSelesai.id].orEmpty()
        val lokasiKey = sanitizeKey(kodeGate.ifBlank { namaLokasi }.ifBlank { lokasiKeyAktif })

        transRef.child(tiketSelesai.id).updateChildren(updates)
            .addOnSuccessListener {
                tktRef.child(tiketSelesai.id).updateChildren(updates)
                    .addOnSuccessListener {
                        d1ApiClient.upsertTransaksiKeluar(
                            mapOf(
                                "id" to tiketSelesai.id,
                                "user_key" to userKey(session),
                                "lokasi_key" to lokasiKey,
                                "nama_lokasi" to namaLokasi,
                                "operator_uid" to session.uid,
                                "operator_email" to session.email.orEmpty(),
                                "kode_gate" to kodeGate,
                                "gate_keluar" to kodeGate,
                                "kode_tiket" to kodeBarcodeById[tiketSelesai.id].orEmpty().ifBlank { tiketSelesai.id },
                                "plat_nomor" to tiketSelesai.platNomor,
                                "jenis_kendaraan" to tiketSelesai.jenisKendaraan,
                                "waktu_masuk" to waktuMasukStr,
                                "waktu_keluar" to waktuKeluarStr,
                                "biaya_parkir" to tiketSelesai.totalBiaya,
                                "total_tagihan" to tiketSelesai.totalBiaya,
                                "created_at" to keluarMillis,
                                "updated_at" to System.currentTimeMillis()
                            )
                        )
                        onSuccess()
                    }
                    .addOnFailureListener { onFailure(it.localizedMessage ?: "Gagal menyimpan tiket keluar") }
            }
            .addOnFailureListener { err -> onFailure(err.localizedMessage ?: "Gagal memperbarui status keluar") }
    }

    fun perbaruiTransaksi(transaksiId: String, data: Map<String, Any>, onComplete: (() -> Unit)? = null) {
        if (transaksiId.isBlank()) return
        val session = getOperatorSession()
        val payload = LinkedHashMap<String, Any>().apply {
            put("operatorUid", session.uid)
            put("operatorEmail", session.email.orEmpty())
            putAll(data)
        }
        userTransaksiRef(session).child(transaksiId).updateChildren(payload)
            .addOnCompleteListener {
                userTiketRef(session).child(transaksiId).updateChildren(payload)
                    .addOnCompleteListener {
                        sinkronkanUpdateKeD1(transaksiId, session, payload)
                        onComplete?.invoke()
                    }
            }
    }

    private fun sinkronkanUpdateKeD1(transaksiId: String, session: SesiOperator, data: Map<String, Any>) {
        val kodeGate = (data["kodeGate"] as? String).orEmpty().ifBlank { kodeGateById[transaksiId].orEmpty() }
        val namaLokasi = (data["namaLokasi"] as? String).orEmpty().ifBlank { namaLokasiById[transaksiId].orEmpty() }
        val lokasiKey = sanitizeKey(
            (data["lokasiKey"] as? String).orEmpty().ifBlank { kodeGate.ifBlank { namaLokasi }.ifBlank { lokasiKeyAktif } }
        )
        val biayaParkir = (data["biayaParkir"] as? Number)?.toLong()
            ?: (data["totalBiaya"] as? Number)?.toLong()
            ?: (data["tarif"] as? Number)?.toLong()
            ?: 0L
        val biayaDenda = (data["biayaDenda"] as? Number)?.toLong() ?: 0L
        val totalTagihan = (data["totalBiaya"] as? Number)?.toLong() ?: (biayaParkir + biayaDenda)

        val d1Payload = LinkedHashMap<String, Any?>().apply {
            put("id", transaksiId)
            put("user_key", userKey(session))
            put("lokasi_key", lokasiKey)
            put("nama_lokasi", namaLokasi)
            put("operator_uid", session.uid)
            put("operator_email", session.email.orEmpty())
            put("kode_gate", kodeGate)
            put("gate_keluar", kodeGate)
            put("kode_tiket", (data["kodeTiket"] as? String).orEmpty().ifBlank { kodeBarcodeById[transaksiId].orEmpty().ifBlank { transaksiId } })
            put("plat_nomor", (data["platNomor"] as? String).orEmpty())
            put("jenis_kendaraan", (data["jenisKendaraan"] as? String).orEmpty())
            put("waktu_masuk", (data["waktuMasukStr"] as? String).orEmpty())
            put("waktu_keluar", (data["waktuKeluarStr"] as? String).orEmpty())
            put("durasi_teks", (data["durasiTeks"] as? String).orEmpty())
            put("biaya_parkir", biayaParkir)
            put("biaya_denda", biayaDenda)
            put("total_tagihan", totalTagihan)
            put("metode_pembayaran", (data["metodePembayaran"] as? String).orEmpty().ifBlank { "TUNAI" })
            put("uang_diterima", (data["uangDiterima"] as? Number)?.toLong())
            put("kembalian", (data["kembalian"] as? Number)?.toLong() ?: 0L)
            put("nomor_referensi_qris", (data["nomorReferensiQris"] as? String).orEmpty())
            put("nomor_kartu", (data["nomorKartu"] as? String).orEmpty())
            put("saldo_awal", (data["saldoAwal"] as? Number)?.toLong() ?: 0L)
            put("pembayaran_parkir_kartu", biayaParkir)
            put("saldo_tersisa", (data["saldoTersisa"] as? Number)?.toLong() ?: 0L)
            put("updated_at", System.currentTimeMillis())
        }

        d1ApiClient.upsertTransaksiKeluar(d1Payload)
    }

    fun hapusTransaksi(transaksiId: String, platNomor: String = "", onResult: ((Boolean, String) -> Unit)? = null) {
        val idBersih = transaksiId.trim()
        val platBersih = platNomor.trim().uppercase()
        if (idBersih.isEmpty() && platBersih.isEmpty()) {
            onResult?.invoke(false, "ID transaksi dan plat kosong")
            return
        }

        val session = getOperatorSession()
        val transRef = userTransaksiRef(session)
        val tktRef = userTiketRef(session)

        var selesaiTrans = false
        var okTrans = false
        var selesaiTiket = false
        var okTiket = false

        fun cekSelesai() {
            if (!selesaiTrans || !selesaiTiket) return
            val sukses = okTrans || okTiket
            if (sukses) {
                val kodeGate = kodeGateById[idBersih].orEmpty()
                val namaLokasi = namaLokasiById[idBersih].orEmpty()
                val lokasiKey = sanitizeKey(kodeGate.ifBlank { namaLokasi }.ifBlank { lokasiKeyAktif })
                d1ApiClient.hapusTransaksiKeluar(
                    id = idBersih,
                    kodeTiket = kodeBarcodeById[idBersih].orEmpty(),
                    lokasiKey = lokasiKey
                )
            }
            onResult?.invoke(
                sukses,
                if (sukses) "Data keluar berhasil dihapus" else "Data tidak ditemukan atau gagal dihapus di Firebase"
            )
        }

        hapusNodeDanFallback(transRef, idBersih, platBersih) { ok ->
            okTrans = ok
            selesaiTrans = true
            cekSelesai()
        }
        hapusNodeDanFallback(tktRef, idBersih, platBersih) { ok ->
            okTiket = ok
            selesaiTiket = true
            cekSelesai()
        }
    }

    private fun hapusNodeDanFallback(
        ref: DatabaseReference,
        idBersih: String,
        platBersih: String,
        done: (Boolean) -> Unit
    ) {
        if (idBersih.isEmpty()) {
            hapusByFieldFallback(ref, platBersih, cekStatusKeluar = true, onDone = done)
            return
        }

        val target = ref.child(idBersih)
        target.get()
            .addOnSuccessListener { snap ->
                if (snap.exists()) {
                    target.removeValue()
                        .addOnSuccessListener { done(true) }
                        .addOnFailureListener { done(false) }
                } else {
                    hapusByFieldFallback(ref, idBersih, cekStatusKeluar = false) { cocokId ->
                        if (cocokId) done(true)
                        else hapusByFieldFallback(ref, platBersih, cekStatusKeluar = true, onDone = done)
                    }
                }
            }
            .addOnFailureListener { done(false) }
    }

    private fun hapusByFieldFallback(
        ref: DatabaseReference,
        nilai: String,
        cekStatusKeluar: Boolean,
        onDone: (Boolean) -> Unit
    ) {
        if (nilai.isEmpty()) {
            onDone(false)
            return
        }
        ref.get()
            .addOnSuccessListener { snap ->
                val keysCocok = snap.children.filter { child ->
                    val key = child.key.orEmpty()
                    val fieldId = child.child("id").getValue(String::class.java).orEmpty()
                    val plat = child.child("platNomor").getValue(String::class.java).orEmpty().trim().uppercase()
                    val status = child.child("status").getValue(String::class.java).orEmpty()
                    val matchId = key == nilai || fieldId == nilai
                    val matchPlat = cekStatusKeluar &&
                        plat == nilai &&
                        status.equals(StatusTiket.KELUAR.name, ignoreCase = true)
                    matchId || matchPlat
                }.mapNotNull { it.key }

                if (keysCocok.isEmpty()) {
                    onDone(false)
                    return@addOnSuccessListener
                }

                var sisa = keysCocok.size
                var semuaOk = true
                keysCocok.forEach { key ->
                    ref.child(key).removeValue()
                        .addOnFailureListener { semuaOk = false }
                        .addOnCompleteListener {
                            sisa--
                            if (sisa <= 0) onDone(semuaOk)
                        }
                }
            }
            .addOnFailureListener { onDone(false) }
    }

    private fun snapshotToTiketParkir(child: DataSnapshot): TiketParkir? {
        val id = child.child("id").getValue(String::class.java).orEmpty().ifBlank { child.key.orEmpty() }
        val plat = child.child("platNomor").getValue(String::class.java).orEmpty().trim().uppercase()
        if (id.isBlank() && plat.isBlank()) return null

        val jenis = child.child("jenisKendaraan").getValue(String::class.java).orEmpty().ifBlank { "MOTOR" }
        val waktuMillis = parseWaktuMillis(child, "waktuMasukMillis", "waktuMasuk")
        val waktuKeluarMillis = parseWaktuMillis(child, "waktuKeluarMillis", "waktuKeluar")
        val totalBiaya = child.child("totalBiaya").getValue(Long::class.java)
            ?: child.child("tarif").getValue(Long::class.java)
            ?: child.child("tarifAwal").getValue(Long::class.java)
            ?: 0L
        val status = child.child("status").getValue(String::class.java).orEmpty().ifBlank { StatusTiket.MASUK.name }
        val tercetak = child.child("tercetak").getValue(Boolean::class.java) ?: false

        if (id.isNotBlank()) {
            kodeBarcodeById[id] = child.child("kodeBarcode").getValue(String::class.java).orEmpty()
            kodeGateById[id] = child.child("kodeGate").getValue(String::class.java).orEmpty()
            namaLokasiById[id] = child.child("namaLokasi").getValue(String::class.java).orEmpty()
        }

        return TiketParkir(
            id = id,
            platNomor = plat,
            jenisKendaraan = jenis,
            waktuMasuk = if (waktuMillis > 0L) waktuMillis else System.currentTimeMillis(),
            waktuKeluar = waktuKeluarMillis,
            totalBiaya = totalBiaya,
            status = status,
            tercetak = tercetak
        )
    }

    private fun parseWaktuMillis(child: DataSnapshot, vararg keys: String): Long {
        val pola = listOf(
            "dd/MM/yyyy HH:mm:ss",
            "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm:ss"
        )
        for (key in keys) {
            val node = child.child(key)
            if (!node.exists()) continue

            node.getValue(Long::class.java)?.let { if (it > 0L) return it }
            node.getValue(Double::class.java)?.let { if (it > 0.0) return it.toLong() }

            val rawStr = node.getValue(String::class.java).orEmpty().trim()
            if (rawStr.isEmpty()) continue
            rawStr.toLongOrNull()?.let { if (it > 0L) return it }

            for (pattern in pola) {
                try {
                    val fmt = SimpleDateFormat(pattern, Locale("id", "ID")).apply { isLenient = false }
                    val dt = fmt.parse(rawStr)
                    if (dt != null && dt.time > 0L) return dt.time
                } catch (_: Exception) {
                }
            }
        }
        return 0L
    }
}
