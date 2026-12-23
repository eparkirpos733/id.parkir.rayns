package id.eparkir.rayns.pembayaran

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ItemPembayaranQris(
    val id: String,
    val namaLabel: String,
    val metode: MetodePembayaranKeluar,
    val namaMerchantQris: String,
    val qrisBase64: String,
    val qrisPayloadStatis: String = "",
    val isDefault: Boolean = false
)

class DaftarPembayaranActivity : AppCompatActivity() {

    private lateinit var qrisStore: QrisConfigStore
    private lateinit var containerDaftar: LinearLayout
    private var lokasiKeyAktif: String = "default"
    private var namaLokasiAsli: String = ""
    private var userKeyAktif: String = "guest"
    private var operatorUidAktif: String = ""
    private var operatorEmailAktif: String = ""
    private val daftarItem = mutableListOf<ItemPembayaranQris>()

    private val database by lazy { FirebaseDatabase.getInstance() }
    private val auth by lazy { FirebaseAuth.getInstance() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_daftar_pembayaran)

        qrisStore = QrisConfigStore(this)
        perbaruiIdentitasUser()
        namaLokasiAsli = intent.getStringExtra("EXTRA_LOKASI_KEY")
            ?: intent.getStringExtra("NAMA_LOKASI")
            ?: ""
        lokasiKeyAktif = sanitasiKeyFirebase(namaLokasiAsli)

        val subtitleHeader = if (namaLokasiAsli.isNotBlank()) {
            "$namaLokasiAsli • Pembayaran & QRIS"
        } else {
            "Metode Pembayaran & QRIS"
        }

        PosHeaderController(findViewById(R.id.headerPosRoot)).bind(
            title = "Pembayaran & QRIS",
            subtitle = subtitleHeader,
            badgeText = "BAYAR",
            isBackNavigation = true,
            onNavClick = { finish() }
        )

        containerDaftar = findViewById(R.id.containerDaftarPembayaran)

        findViewById<Button>(R.id.btnTambahPembayaran).setOnClickListener {
            val intentForm = Intent(this, PengaturanPembayaranActivity::class.java).apply {
                putExtra("EXTRA_LOKASI_KEY", namaLokasiAsli)
                putExtra("NAMA_LOKASI", namaLokasiAsli)
            }
            startActivity(intentForm)
        }

        muatDaftarLokal()
        renderDaftar()
        sinkronDariFirebase()
        sinkronDariDbApi()
    }

    override fun onResume() {
        super.onResume()
        perbaruiIdentitasUser()
        muatDaftarLokal()
        renderDaftar()
        sinkronDariFirebase()
        sinkronDariDbApi()
    }

    private fun perbaruiIdentitasUser() {
        val user = auth.currentUser
        operatorUidAktif = user?.uid.orEmpty().trim()
        operatorEmailAktif = user?.email.orEmpty().trim()
        val raw = when {
            operatorUidAktif.isNotBlank() -> operatorUidAktif
            operatorEmailAktif.isNotBlank() -> operatorEmailAktif
            else -> "guest"
        }
        userKeyAktif = sanitasiKeyFirebase(raw)
    }

    private fun sanitasiKeyFirebase(raw: String): String {
        val cleaned = raw.trim()
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
        return cleaned.ifBlank { "default" }
    }

    private fun kunciQrisPerUser(): String = "${userKeyAktif}_$lokasiKeyAktif"

    private fun kunciLokasiScopedUser(): String = "${userKeyAktif}_$lokasiKeyAktif"

    private fun refItemsFirebase() = database
        .getReference("location_settings")
        .child(userKeyAktif)
        .child(lokasiKeyAktif)
        .child("pembayaran_items")

    private fun prefsList() = getSharedPreferences("eparkir_pembayaran_list_$userKeyAktif", MODE_PRIVATE)

    private fun prefsBayar() = getSharedPreferences("eparkir_pembayaran_pref_$userKeyAktif", MODE_PRIVATE)

    private fun muatDaftarLokal() {
        val kodeDefault = prefsBayar().getString(
            "metode_default_$lokasiKeyAktif",
            MetodePembayaranKeluar.TUNAI.kode
        )
        val metodeDefault = MetodePembayaranKeluar.fromKode(kodeDefault)
        val kunciQris = kunciQrisPerUser()
        val merchantDefault = qrisStore.ambilNamaMerchant(kunciQris)
        val qrisDefault = qrisStore.ambilQrisBase64(kunciQris)
        val payloadDefault = qrisStore.ambilPayloadStatis(kunciQris)

        val items = mutableListOf(
            ItemPembayaranQris(
                id = "utama_lokasi",
                namaLabel = "Konfigurasi Utama Lokasi",
                metode = metodeDefault,
                namaMerchantQris = merchantDefault,
                qrisBase64 = qrisDefault,
                qrisPayloadStatis = payloadDefault,
                isDefault = true
            )
        )

        val rawJson = prefsList().getString("items_$lokasiKeyAktif", "[]").orEmpty()
        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isBlank() || id == "utama_lokasi") continue
                val metode = MetodePembayaranKeluar.fromKode(obj.optString("metodeKode"))
                items.add(
                    ItemPembayaranQris(
                        id = id,
                        namaLabel = obj.optString("namaLabel").ifBlank { metode.label },
                        metode = metode,
                        namaMerchantQris = obj.optString("namaMerchantQris"),
                        qrisBase64 = obj.optString("qrisBase64"),
                        qrisPayloadStatis = obj.optString("qrisPayloadStatis"),
                        isDefault = obj.optBoolean("isDefault", false)
                    )
                )
            }
        } catch (_: Exception) {
        }

        daftarItem.clear()
        daftarItem.addAll(items)
    }

    private fun simpanTambahanKeLokal(tambahanOnly: List<ItemPembayaranQris>) {
        val arr = JSONArray()
        tambahanOnly.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("namaLabel", item.namaLabel)
                put("metodeKode", item.metode.kode)
                put("namaMerchantQris", item.namaMerchantQris)
                put("qrisBase64", item.qrisBase64)
                put("qrisPayloadStatis", item.qrisPayloadStatis)
                put("isDefault", item.isDefault)
            }
            arr.put(obj)
        }
        prefsList().edit().putString("items_$lokasiKeyAktif", arr.toString()).apply()
    }

    private fun sinkronDariFirebase() {
        val targetUserKey = userKeyAktif
        val targetLokasiKey = lokasiKeyAktif
        refItemsFirebase().addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (targetUserKey != userKeyAktif || targetLokasiKey != lokasiKeyAktif) return
                val remoteTambahan = mutableListOf<ItemPembayaranQris>()
                if (snapshot.exists()) {
                    for (child in snapshot.children) {
                        val id = child.key.orEmpty()
                        if (id.isBlank() || id == "utama_lokasi") continue
                        val namaLabel = child.child("namaLabel").getValue(String::class.java).orEmpty()
                        val metodeKode = child.child("metodeKode").getValue(String::class.java)
                        val metode = MetodePembayaranKeluar.fromKode(metodeKode)
                        val merchant = child.child("namaMerchantQris").getValue(String::class.java).orEmpty()
                        val qris = child.child("qrisBase64").getValue(String::class.java).orEmpty()
                        val payloadStatis = child.child("qrisPayloadStatis").getValue(String::class.java).orEmpty()
                        val isDefault = child.child("isDefault").getValue(Boolean::class.java) ?: false

                        remoteTambahan.add(
                            ItemPembayaranQris(
                                id = id,
                                namaLabel = namaLabel.ifBlank { metode.label },
                                metode = metode,
                                namaMerchantQris = merchant,
                                qrisBase64 = qris,
                                qrisPayloadStatis = payloadStatis,
                                isDefault = isDefault
                            )
                        )
                    }
                }
                simpanTambahanKeLokal(remoteTambahan)
                muatDaftarLokal()
                renderDaftar()
            }

            override fun onCancelled(error: DatabaseError) {
            }
        })
    }

    private fun sinkronDariDbApi() {
        val targetUserKey = userKeyAktif
        val targetUid = operatorUidAktif
        val targetEmail = operatorEmailAktif
        val targetLokasi = lokasiKeyAktif
        val targetScopedLokasi = kunciLokasiScopedUser()
        Thread {
            try {
                val encodedKey = URLEncoder.encode(targetScopedLokasi, "UTF-8")
                val encodedUser = URLEncoder.encode(targetUserKey, "UTF-8")
                val encodedUid = URLEncoder.encode(targetUid, "UTF-8")
                val encodedEmail = URLEncoder.encode(targetEmail, "UTF-8")
                val conn = (URL(
                    "https://db.eparkir.my.id/payments?lokasi_key=$encodedKey&user_key=$encodedUser&operator_uid=$encodedUid&operator_email=$encodedEmail"
                ).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                }
                val raw = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()

                val json = JSONObject(raw)
                if (!json.optBoolean("ok", false)) return@Thread

                val defaultObj = json.optJSONObject("default")
                val itemsArr = json.optJSONArray("items") ?: JSONArray()

                val remoteTambahan = mutableListOf<ItemPembayaranQris>()
                for (i in 0 until itemsArr.length()) {
                    val obj = itemsArr.optJSONObject(i) ?: continue
                    val id = obj.optString("id").trim()
                    if (id.isBlank() || id == "utama_lokasi") continue
                    val metode = MetodePembayaranKeluar.fromKode(obj.optString("metode_kode"))
                    remoteTambahan.add(
                        ItemPembayaranQris(
                            id = id,
                            namaLabel = obj.optString("nama_label").ifBlank { metode.label },
                            metode = metode,
                            namaMerchantQris = obj.optString("nama_merchant_qris"),
                            qrisBase64 = obj.optString("qris_base64"),
                            qrisPayloadStatis = obj.optString("qris_payload_statis"),
                            isDefault = obj.optInt("is_default", 0) == 1
                        )
                    )
                }

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (targetUserKey != userKeyAktif || targetLokasi != lokasiKeyAktif) return@runOnUiThread
                    if (defaultObj != null) {
                        val metodeKode = defaultObj.optString("metode_default")
                        if (metodeKode.isNotBlank()) {
                            prefsBayar()
                                .edit()
                                .putString("metode_default_$targetLokasi", MetodePembayaranKeluar.fromKode(metodeKode).kode)
                                .apply()
                        }
                        val scopedKey = "${targetUserKey}_$targetLokasi"
                        qrisStore.simpanQrisLokasi(
                            lokasiKey = scopedKey,
                            namaMerchant = defaultObj.optString("nama_merchant_qris"),
                            qrisBase64 = defaultObj.optString("qris_base64"),
                            qrisPayloadStatis = defaultObj.optString(
                                "qris_payload_statis",
                                qrisStore.ambilPayloadStatis(scopedKey)
                            )
                        )
                    }
                    simpanTambahanKeLokal(remoteTambahan)
                    muatDaftarLokal()
                    renderDaftar()
                }
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun kirimPostKeDbApi(endpointPath: String, payload: JSONObject) {
        Thread {
            try {
                val conn = (URL("https://db.eparkir.my.id$endpointPath").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload.toString())
                    writer.flush()
                }
                conn.responseCode
                conn.disconnect()
            } catch (_: Exception) {
            }
        }.start()
    }

    private fun renderDaftar() {
        containerDaftar.removeAllViews()

        if (daftarItem.isEmpty()) {
            val tvKosong = TextView(this).apply {
                text = "Belum ada konfigurasi pembayaran / QRIS."
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 13f
                setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            containerDaftar.addView(tvKosong)
            return
        }

        daftarItem.forEachIndexed { index, item ->
            val card = MaterialCardView(this).apply {
                radius = dp(12).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(Color.parseColor("#111827"))
                strokeColor = if (item.isDefault) Color.parseColor("#0284C7") else Color.parseColor("#1E293B")
                strokeWidth = dp(1)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = dp(10)
                }
                setOnClickListener { tampilkanOpsiItem(item) }
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }

            val bitmap = qrisStore.decodeBitmap(item.qrisBase64)
            if (bitmap != null) {
                val ivThumb = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                        marginEnd = dp(12)
                    }
                    setImageBitmap(bitmap)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setBackgroundColor(Color.parseColor("#0F172A"))
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                }
                row.addView(ivThumb)
            }

            val colText = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }

            val tvNama = TextView(this).apply {
                text = "${item.namaLabel} • ${item.metode.label}"
                setTextColor(Color.parseColor("#F8FAFC"))
                textSize = 14f
                setTypeface(typeface, Typeface.BOLD)
            }

            val tvMerchant = TextView(this).apply {
                val infoMerchant = item.namaMerchantQris.ifBlank { "-" }
                val modeQr = when {
                    item.qrisPayloadStatis.startsWith("000201") -> "QRIS Dinamis Ready"
                    bitmap != null -> "Ada QRIS"
                    else -> "Tanpa QRIS"
                }
                text = "Merchant: $infoMerchant • $modeQr"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(0, dp(3), 0, 0)
            }

            val badge = TextView(this).apply {
                text = if (item.isDefault) "UTAMA" else "EDIT / HAPUS"
                setTextColor(Color.parseColor("#7DD3FC"))
                textSize = 10f
                setTypeface(typeface, Typeface.BOLD)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                background = GradientDrawable().apply {
                    cornerRadius = dp(99).toFloat()
                    setColor(Color.parseColor("#0C4A6E"))
                }
            }

            colText.addView(tvNama)
            colText.addView(tvMerchant)
            row.addView(colText)
            row.addView(badge)
            card.addView(row)
            containerDaftar.addView(card)
        }
    }

    private fun tampilkanOpsiItem(item: ItemPembayaranQris) {
        val opsi = arrayOf("Edit Pembayaran / QRIS", "Hapus Pembayaran / QRIS")
        AlertDialog.Builder(this)
            .setTitle(item.namaLabel)
            .setItems(opsi) { _, which ->
                when (which) {
                    0 -> bukaHalamanEdit(item)
                    1 -> konfirmasiHapusItem(item)
                }
            }
            .show()
    }

    private fun bukaHalamanEdit(item: ItemPembayaranQris) {
        val intentEdit = Intent(this, PengaturanPembayaranActivity::class.java).apply {
            putExtra("EXTRA_LOKASI_KEY", namaLokasiAsli)
            putExtra("NAMA_LOKASI", namaLokasiAsli)
            putExtra("PEMBAYARAN_ITEM_ID", item.id)
            putExtra("NAMA_LABEL_PEMBAYARAN", item.namaLabel)
            putExtra("METODE_KODE", item.metode.kode)
            putExtra("NAMA_MERCHANT_QRIS", item.namaMerchantQris)
            putExtra("QRIS_BASE64", item.qrisBase64)
            putExtra("QRIS_PAYLOAD_STATIS", item.qrisPayloadStatis)
        }
        startActivity(intentEdit)
    }

    private fun konfirmasiHapusItem(item: ItemPembayaranQris) {
        AlertDialog.Builder(this)
            .setTitle("Hapus Pembayaran / QRIS")
            .setMessage("Yakin ingin menghapus \"${item.namaLabel}\"?")
            .setPositiveButton("Hapus") { _, _ ->
                hapusItem(item)
            }
            .setNegativeButton("Batal", null)
            .show()
    }

    private fun hapusItem(item: ItemPembayaranQris) {
        if (item.id == "utama_lokasi") {
            prefsBayar()
                .edit()
                .putString("metode_default_$lokasiKeyAktif", MetodePembayaranKeluar.TUNAI.kode)
                .apply()
            qrisStore.simpanQrisLokasi(kunciQrisPerUser(), "", "", "")
            database.getReference("location_settings")
                .child(userKeyAktif)
                .child(lokasiKeyAktif)
                .child("pembayaran")
                .removeValue()
            kirimPostKeDbApi(
                "/payments/default/delete",
                JSONObject().apply {
                    put("lokasi_key", kunciLokasiScopedUser())
                    put("user_key", userKeyAktif)
                    put("operator_uid", operatorUidAktif)
                    put("operator_email", operatorEmailAktif)
                }
            )
        } else {
            val sisaTambahan = daftarItem.filter { it.id != "utama_lokasi" && it.id != item.id }
            simpanTambahanKeLokal(sisaTambahan)
            refItemsFirebase().child(item.id).removeValue()
            kirimPostKeDbApi(
                "/payments/items/delete",
                JSONObject().apply {
                    put("lokasi_key", kunciLokasiScopedUser())
                    put("user_key", userKeyAktif)
                    put("operator_uid", operatorUidAktif)
                    put("operator_email", operatorEmailAktif)
                    put("id", item.id)
                }
            )
        }

        muatDaftarLokal()
        renderDaftar()
        Toast.makeText(this, "Konfigurasi dihapus", Toast.LENGTH_SHORT).show()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
