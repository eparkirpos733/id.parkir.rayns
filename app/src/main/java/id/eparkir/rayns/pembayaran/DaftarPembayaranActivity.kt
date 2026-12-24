package id.eparkir.rayns.pembayaran

import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.card.MaterialCardView
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.storage.FotoStorageClient
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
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
    val qrisUrl: String = "",
    val qrisPayloadStatis: String = "",
    val isDefault: Boolean = false
)

class DaftarPembayaranActivity : BaseActivity() {

    private lateinit var qrisStore: QrisConfigStore
    private lateinit var containerDaftar: LinearLayout
    private var lokasiKeyAktif: String = "default"
    private var namaLokasiAsli: String = ""
    private var userKeyAktif: String = "guest"
    private var operatorUidAktif: String = ""
    private var operatorEmailAktif: String = ""
    private val daftarItem = mutableListOf<ItemPembayaranQris>()

    override fun applySystemBarInsetsToContent(): Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_daftar_pembayaran)

        setupInsets()

        qrisStore = QrisConfigStore(this)
        perbaruiIdentitasUser()
        namaLokasiAsli = intent.getStringExtra("EXTRA_LOKASI_KEY")
            ?: intent.getStringExtra("NAMA_LOKASI")
            ?: ""
        lokasiKeyAktif = sanitasiKey(namaLokasiAsli)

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
        sinkronDariDbApi()
    }

    private fun setupInsets() {
        val scroll = findViewById<ScrollView>(R.id.scrollDaftarBayar)
        val baseBottom = scroll.paddingBottom
        val extra = dp(12)
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(bottom = baseBottom + nav.bottom + extra)
            insets
        }
        ViewCompat.requestApplyInsets(scroll)
    }

    override fun onResume() {
        super.onResume()
        perbaruiIdentitasUser()
        muatDaftarLokal()
        renderDaftar()
        sinkronDariDbApi()
    }

    private fun perbaruiIdentitasUser() {
        val prefs = getSharedPreferences("eparkir_auth_session", MODE_PRIVATE)
        operatorUidAktif = prefs.getString("uid", "").orEmpty().trim()
        operatorEmailAktif = prefs.getString("email", "").orEmpty().trim()
        val raw = when {
            operatorUidAktif.isNotBlank() -> operatorUidAktif
            operatorEmailAktif.isNotBlank() -> operatorEmailAktif
            else -> "guest"
        }
        userKeyAktif = sanitasiKey(raw)
    }

    private fun sanitasiKey(raw: String): String {
        val cleaned = raw.trim()
            .replace(".", "_")
            .replace("$", "_")
            .replace("#", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
            .replace("@", "_")
        return cleaned.ifBlank { "default" }
    }

    private fun kunciQrisPerUser(): String = "${userKeyAktif}_$lokasiKeyAktif"
    private fun kunciLokasiScopedUser(): String = "${userKeyAktif}_$lokasiKeyAktif"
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
        val urlDefault = qrisStore.ambilQrisUrl(kunciQris)
        val payloadDefault = qrisStore.ambilPayloadStatis(kunciQris)

        val items = mutableListOf(
            ItemPembayaranQris(
                id = "utama_lokasi",
                namaLabel = "Konfigurasi Utama Lokasi",
                metode = metodeDefault,
                namaMerchantQris = merchantDefault,
                qrisBase64 = qrisDefault,
                qrisUrl = urlDefault,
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
                        qrisUrl = obj.optString("qrisUrl"),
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
                put("qrisUrl", item.qrisUrl)
                put("qrisPayloadStatis", item.qrisPayloadStatis)
                put("isDefault", item.isDefault)
            }
            arr.put(obj)
        }
        prefsList().edit().putString("items_$lokasiKeyAktif", arr.toString()).apply()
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
                val endpoint = WorkerApiConfig.endpoint(
                    "/payments?lokasi_key=$encodedKey&user_key=$encodedUser&operator_uid=$encodedUid&operator_email=$encodedEmail"
                )
                val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 8000
                    readTimeout = 8000
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = false, source = "android-eparkir")
                }
                val code = conn.responseCode
                val raw = if (code in 200..299) {
                    conn.inputStream.bufferedReader().use { it.readText() }
                } else {
                    conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                }
                conn.disconnect()
                if (code !in 200..299 || raw.isBlank()) return@Thread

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
                            qrisUrl = obj.optString("qris_url"),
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
                        val merchantRemote = defaultObj.optString("nama_merchant_qris").ifBlank { qrisStore.ambilNamaMerchant(scopedKey) }
                        val base64Remote = defaultObj.optString("qris_base64").ifBlank { qrisStore.ambilQrisBase64(scopedKey) }
                        val payloadRemote = defaultObj.optString("qris_payload_statis").ifBlank { qrisStore.ambilPayloadStatis(scopedKey) }
                        val urlRemote = defaultObj.optString("qris_url").ifBlank { qrisStore.ambilQrisUrl(scopedKey) }
                        qrisStore.simpanQrisLokasi(
                            lokasiKey = scopedKey,
                            namaMerchant = merchantRemote,
                            qrisBase64 = base64Remote,
                            qrisPayloadStatis = payloadRemote,
                            qrisUrl = urlRemote
                        )
                    }
                    if (remoteTambahan.isNotEmpty()) {
                        simpanTambahanKeLokal(remoteTambahan)
                    }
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
                val conn = (URL(WorkerApiConfig.endpoint(endpointPath)).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 8000
                    readTimeout = 8000
                    doOutput = true
                    WorkerApiAuth.applyHeaders(this, includeJsonContentType = true, source = "android-eparkir")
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

    private fun jadikanUtama(item: ItemPembayaranQris) {
        val scopedKey = kunciQrisPerUser()
        prefsBayar()
            .edit()
            .putString("metode_default_$lokasiKeyAktif", item.metode.kode)
            .apply()

        qrisStore.simpanQrisLokasi(
            lokasiKey = scopedKey,
            namaMerchant = item.namaMerchantQris,
            qrisBase64 = item.qrisBase64,
            qrisPayloadStatis = item.qrisPayloadStatis,
            qrisUrl = item.qrisUrl
        )

        val adaQris = item.qrisBase64.isNotBlank() || item.qrisUrl.isNotBlank() || item.qrisPayloadStatis.isNotBlank()
        kirimPostKeDbApi(
            "/payments/default/upsert",
            JSONObject().apply {
                put("lokasi_key", kunciLokasiScopedUser())
                put("user_key", userKeyAktif)
                put("operator_uid", operatorUidAktif)
                put("operator_email", operatorEmailAktif)
                put("nama_lokasi", namaLokasiAsli)
                put("nama_label", item.namaLabel)
                put("metode_default", item.metode.kode)
                put("nama_merchant_qris", item.namaMerchantQris)
                put("qris_base64", item.qrisBase64)
                put("qris_url", item.qrisUrl)
                put("qris_payload_statis", item.qrisPayloadStatis)
                put("qris_tersedia", if (adaQris) 1 else 0)
                put("updated_at", System.currentTimeMillis())
            }
        )

        muatDaftarLokal()
        renderDaftar()
        Toast.makeText(this, "\"${item.namaLabel}\" dijadikan utama", Toast.LENGTH_SHORT).show()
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
            var ivThumb: ImageView? = null
            if (bitmap != null || item.qrisUrl.startsWith("http", ignoreCase = true)) {
                ivThumb = ImageView(this).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                        marginEnd = dp(12)
                    }
                    if (bitmap != null) setImageBitmap(bitmap)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    setBackgroundColor(Color.parseColor("#0F172A"))
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                }
                row.addView(ivThumb)
            }

            if (bitmap == null && item.qrisUrl.startsWith("http", ignoreCase = true) && ivThumb != null) {
                val targetView = ivThumb
                val url = item.qrisUrl
                val cacheFile = File(cacheDir, "qris_thumb_${item.id.hashCode()}.jpg")
                Thread {
                    val ok = FotoStorageClient.downloadKeFile(url, cacheFile)
                    val bmp = if (ok && cacheFile.exists()) BitmapFactory.decodeFile(cacheFile.absolutePath) else null
                    runOnUiThread {
                        if (!isFinishing && !isDestroyed && bmp != null) {
                            targetView.setImageBitmap(bmp)
                        }
                    }
                }.start()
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
                    bitmap != null || item.qrisUrl.startsWith("http", ignoreCase = true) -> "Ada QRIS"
                    else -> "Tanpa QRIS"
                }
                text = "Merchant: $infoMerchant • $modeQr"
                setTextColor(Color.parseColor("#94A3B8"))
                textSize = 12f
                setPadding(0, dp(3), 0, 0)
            }

            val badge = TextView(this).apply {
                text = if (item.isDefault) "UTAMA" else "PILIH / EDIT"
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
        val opsi = if (item.isDefault) {
            arrayOf("Edit Pembayaran / QRIS", "Reset Konfigurasi Utama")
        } else {
            arrayOf("Jadikan Pembayaran Utama", "Edit Pembayaran / QRIS", "Hapus Pembayaran / QRIS")
        }
        AlertDialog.Builder(this)
            .setTitle(item.namaLabel)
            .setItems(opsi) { _, which ->
                if (item.isDefault) {
                    when (which) {
                        0 -> bukaHalamanEdit(item)
                        1 -> konfirmasiHapusItem(item)
                    }
                } else {
                    when (which) {
                        0 -> jadikanUtama(item)
                        1 -> bukaHalamanEdit(item)
                        2 -> konfirmasiHapusItem(item)
                    }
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
            putExtra("QRIS_URL", item.qrisUrl)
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
            qrisStore.simpanQrisLokasi(kunciQrisPerUser(), "", "", "", "")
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
