package id.eparkir.rayns.pembayaran

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import id.eparkir.rayns.auth.WorkerApiAuth
import id.eparkir.rayns.auth.WorkerApiConfig
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.storage.FotoType
import id.eparkir.rayns.template.TemplateStrukStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class PengaturanPembayaranActivity : BaseActivity() {

    private lateinit var qrisStore: QrisConfigStore
    private lateinit var templateStore: TemplateStrukStore
    private var qrisBase64Sementara: String = ""
    private var qrisUrlSementara: String = ""
    private var sedangUploadQris: Boolean = false
    private var metodeDefaultTerpilih: MetodePembayaranKeluar = MetodePembayaranKeluar.TUNAI
    private var lokasiKeyAktif: String = "default"
    private var namaLokasiAsli: String = ""
    private var userKeyAktif: String = "guest"
    private var operatorUidAktif: String = ""
    private var operatorEmailAktif: String = ""
    private var itemIdEdit: String? = null

    private lateinit var etNamaLabelPembayaran: EditText
    private lateinit var actvMetodeDefault: AutoCompleteTextView
    private lateinit var etNamaMerchantQris: EditText
    private lateinit var etPayloadQrisStatis: EditText
    private lateinit var ivPreviewQris: ImageView
    private lateinit var tvStatusQris: TextView
    private lateinit var btnSimpanPembayaran: Button

    override fun applySystemBarInsetsToContent(): Boolean = false

    private val pickQrisImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            muatGambarQrisDariUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pengaturan_pembayaran)

        setupInsets()

        qrisStore = QrisConfigStore(this)
        templateStore = TemplateStrukStore(this)
        perbaruiIdentitasUser()
        namaLokasiAsli = intent.getStringExtra("EXTRA_LOKASI_KEY")
            ?: intent.getStringExtra("NAMA_LOKASI")
            ?: ""
        lokasiKeyAktif = sanitasiKey(namaLokasiAsli)
        itemIdEdit = intent.getStringExtra("PEMBAYARAN_ITEM_ID")

        val isEditMode = !itemIdEdit.isNullOrBlank()
        PosHeaderController(findViewById(R.id.headerPosRoot)).bind(
            title = if (isEditMode) "Edit Pembayaran & QRIS" else "Tambah Pembayaran & QRIS",
            subtitle = namaLokasiAsli.ifBlank { "Metode Pembayaran & QRIS" },
            badgeText = if (isEditMode) "EDIT" else "BARU",
            isBackNavigation = true,
            onNavClick = { finish() }
        )

        etNamaLabelPembayaran = findViewById(R.id.etNamaLabelPembayaran)
        actvMetodeDefault = findViewById(R.id.actvMetodeDefault)
        etNamaMerchantQris = findViewById(R.id.etNamaMerchantQris)
        etPayloadQrisStatis = findViewById(R.id.etPayloadQrisStatis)
        ivPreviewQris = findViewById(R.id.ivPreviewQris)
        tvStatusQris = findViewById(R.id.tvStatusQris)

        val btnPilihGambarQris = findViewById<Button>(R.id.btnPilihGambarQris)
        val btnHapusQris = findViewById<Button>(R.id.btnHapusQris)
        btnSimpanPembayaran = findViewById(R.id.btnSimpanPembayaran)

        setupDropdownMetodeDefault()
        muatKonfigurasiAwal(isEditMode)

        btnPilihGambarQris.setOnClickListener {
            pickQrisImageLauncher.launch("image/*")
        }

        btnHapusQris.setOnClickListener {
            qrisBase64Sementara = ""
            qrisUrlSementara = ""
            etPayloadQrisStatis.setText("")
            ivPreviewQris.setImageDrawable(null)
            tvStatusQris.text = "Status QRIS: Gambar, URL & payload dihapus (belum disimpan)"
            Toast.makeText(this, "Gambar QRIS dihapus", Toast.LENGTH_SHORT).show()
        }

        btnSimpanPembayaran.setOnClickListener {
            if (sedangUploadQris) {
                Toast.makeText(this, "Tunggu upload QRIS selesai...", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            simpanPengaturan()
        }
    }

    private fun setupInsets() {
        val scroll = findViewById<ScrollView>(R.id.scrollAturBayar)
        val baseBottom = scroll.paddingBottom
        val extra = (12 * resources.displayMetrics.density).toInt()
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(bottom = baseBottom + nav.bottom + extra)
            insets
        }
        ViewCompat.requestApplyInsets(scroll)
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

    private fun setupDropdownMetodeDefault() {
        val daftarLabel = MetodePembayaranKeluar.entries.map { it.label }
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, daftarLabel)
        actvMetodeDefault.setAdapter(adapter)
        actvMetodeDefault.setOnItemClickListener { _, _, position, _ ->
            metodeDefaultTerpilih = MetodePembayaranKeluar.entries[position]
        }
    }

    private fun muatKonfigurasiAwal(isEditMode: Boolean) {
        val kunciQris = kunciQrisPerUser()
        if (isEditMode) {
            etNamaLabelPembayaran.setText(intent.getStringExtra("NAMA_LABEL_PEMBAYARAN").orEmpty())
            val metodeKode = intent.getStringExtra("METODE_KODE")
            metodeDefaultTerpilih = MetodePembayaranKeluar.fromKode(metodeKode)
            actvMetodeDefault.setText(metodeDefaultTerpilih.label, false)

            val merchant = intent.getStringExtra("NAMA_MERCHANT_QRIS").orEmpty()
                .ifBlank { qrisStore.ambilNamaMerchant(kunciQris) }
            val base64 = intent.getStringExtra("QRIS_BASE64").orEmpty()
                .ifBlank { qrisStore.ambilQrisBase64(kunciQris) }
            val url = intent.getStringExtra("QRIS_URL").orEmpty()
                .ifBlank { qrisStore.ambilQrisUrl(kunciQris) }
            val payload = intent.getStringExtra("QRIS_PAYLOAD_STATIS").orEmpty()
                .ifBlank { qrisStore.ambilPayloadStatis(kunciQris) }

            etNamaMerchantQris.setText(merchant)
            etPayloadQrisStatis.setText(payload)
            qrisBase64Sementara = base64
            qrisUrlSementara = url
            perbaruiPreviewQris(merchant, base64, payload, url)
            return
        }

        val kodeDefault = prefsBayar().getString("metode_default_$lokasiKeyAktif", MetodePembayaranKeluar.TUNAI.kode)
        metodeDefaultTerpilih = MetodePembayaranKeluar.fromKode(kodeDefault)
        actvMetodeDefault.setText(metodeDefaultTerpilih.label, false)

        val merchant = qrisStore.ambilNamaMerchant(kunciQris)
        val base64 = qrisStore.ambilQrisBase64(kunciQris)
        val payload = qrisStore.ambilPayloadStatis(kunciQris)
        val url = qrisStore.ambilQrisUrl(kunciQris)

        etNamaLabelPembayaran.setText("")
        etNamaMerchantQris.setText(merchant)
        etPayloadQrisStatis.setText(payload)
        qrisBase64Sementara = base64
        qrisUrlSementara = url
        perbaruiPreviewQris(merchant, base64, payload, url)
    }

    private fun perbaruiPreviewQris(
        merchant: String,
        base64: String,
        payload: String = "",
        url: String = ""
    ) {
        val bitmap = qrisStore.decodeBitmap(base64)
        val infoDinamis = if (payload.startsWith("000201")) " • Siap QRIS Dinamis" else ""
        val infoCloud = if (url.startsWith("http", ignoreCase = true)) " • ImageKit" else ""
        if (bitmap != null) {
            ivPreviewQris.setImageBitmap(bitmap)
            tvStatusQris.text = if (merchant.isNotBlank()) {
                "Status QRIS: Aktif ($merchant)$infoDinamis$infoCloud"
            } else {
                "Status QRIS: Gambar tersimpan$infoDinamis$infoCloud"
            }
        } else if (url.startsWith("http", ignoreCase = true)) {
            tvStatusQris.text = "Status QRIS: Memuat gambar dari ImageKit..."
            val cacheFile = File(cacheDir, "qris_${kunciQrisPerUser()}.jpg")
            Thread {
                val ok = FotoStorageClient.downloadKeFile(url, cacheFile)
                val bmp = if (ok && cacheFile.exists()) BitmapFactory.decodeFile(cacheFile.absolutePath) else null
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (bmp != null) {
                        ivPreviewQris.setImageBitmap(bmp)
                        tvStatusQris.text = if (merchant.isNotBlank()) {
                            "Status QRIS: Aktif ($merchant)$infoDinamis$infoCloud"
                        } else {
                            "Status QRIS: Gambar tersimpan$infoDinamis$infoCloud"
                        }
                    } else {
                        ivPreviewQris.setImageDrawable(null)
                        tvStatusQris.text = "Status QRIS: URL tersimpan$infoDinamis"
                    }
                }
            }.start()
        } else if (payload.startsWith("000201")) {
            val qrBmp = QrisDinamisHelper.generateQrBitmap(payload)
            ivPreviewQris.setImageBitmap(qrBmp)
            tvStatusQris.text = "Status QRIS: Digenerate dari payload$infoDinamis"
        } else {
            ivPreviewQris.setImageDrawable(null)
            tvStatusQris.text = if (merchant.isNotBlank()) {
                "Status QRIS: Merchant $merchant (gambar kosong)$infoDinamis"
            } else {
                "Status QRIS: Belum ada gambar"
            }
        }
    }

    private fun bacaPayloadQrDariBitmap(bitmap: Bitmap) {
        val image = InputImage.fromBitmap(bitmap, 0)
        val scanner = BarcodeScanning.getClient()
        scanner.process(image)
            .addOnSuccessListener { barcodes ->
                if (isFinishing || isDestroyed) return@addOnSuccessListener
                val rawValue = barcodes
                    .firstOrNull { !it.rawValue.isNullOrBlank() && it.format == Barcode.FORMAT_QR_CODE }
                    ?.rawValue
                    ?: barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue

                if (!rawValue.isNullOrBlank()) {
                    etPayloadQrisStatis.setText(rawValue.trim())
                    val isQris = rawValue.trim().startsWith("000201")
                    tvStatusQris.text = if (isQris) {
                        "Status QRIS: Payload terdeteksi (siap nominal otomatis)"
                    } else {
                        "Status QRIS: Kode QR terbaca, pastikan format EMVCo 000201..."
                    }
                }
            }
            .addOnCompleteListener { scanner.close() }
    }

    private fun muatGambarQrisDariUri(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val original = BitmapFactory.decodeStream(stream)
                if (original != null) {
                    val encoded = qrisStore.encodeBitmapToBase64(original)
                    val preview = qrisStore.decodeBitmap(encoded)
                    qrisBase64Sementara = encoded
                    qrisUrlSementara = ""
                    sedangUploadQris = true
                    btnSimpanPembayaran.isEnabled = false
                    ivPreviewQris.setImageBitmap(preview)
                    tvStatusQris.text = "Status QRIS: Memindai payload & mengunggah ke ImageKit..."
                    bacaPayloadQrDariBitmap(original)

                    val namaFile = "qris_${userKeyAktif}_${lokasiKeyAktif}_${UUID.randomUUID().toString().take(6)}"
                    Thread {
                        val hasil = FotoStorageClient.uploadBitmap(
                            bitmap = original,
                            type = FotoType.QRIS,
                            namaFileTanpaEkstensi = namaFile,
                            maxDimension = 1024,
                            quality = 85
                        )
                        runOnUiThread {
                            sedangUploadQris = false
                            btnSimpanPembayaran.isEnabled = true
                            if (isFinishing || isDestroyed) return@runOnUiThread
                            val uploadedUrl = hasil.url.trim()
                            if (hasil.ok && (uploadedUrl.startsWith("http://", ignoreCase = true) || uploadedUrl.startsWith("https://", ignoreCase = true))) {
                                qrisUrlSementara = uploadedUrl
                                tvStatusQris.text = "Status QRIS: Terunggah ke ImageKit. Klik Simpan."
                            } else {
                                tvStatusQris.text = "Status QRIS: Gagal upload ImageKit (${hasil.error.ifBlank { "fallback lokal" }})."
                            }
                        }
                    }.start()
                } else {
                    Toast.makeText(this, "Gagal membaca gambar QRIS", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (_: Exception) {
            sedangUploadQris = false
            btnSimpanPembayaran.isEnabled = true
            Toast.makeText(this, "Gagal memuat gambar QRIS", Toast.LENGTH_SHORT).show()
        }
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

    private fun simpanItemKeLokalDanCloud(
        itemId: String,
        labelFinal: String,
        namaMerchant: String,
        payloadStatis: String,
        nowMillis: Long,
        timpaJikaAda: Boolean
    ) {
        val existing = ambilTambahanLokal().toMutableList()
        val itemBaru = ItemPembayaranQris(
            id = itemId,
            namaLabel = labelFinal,
            metode = metodeDefaultTerpilih,
            namaMerchantQris = namaMerchant,
            qrisBase64 = qrisBase64Sementara,
            qrisUrl = qrisUrlSementara,
            qrisPayloadStatis = payloadStatis,
            isDefault = false
        )
        val idx = existing.indexOfFirst { it.id == itemId }
        if (idx >= 0) {
            if (timpaJikaAda) existing[idx] = itemBaru
        } else {
            existing.add(itemBaru)
        }
        simpanTambahanKeLokal(existing)

        if (metodeDefaultTerpilih == MetodePembayaranKeluar.QRIS && (qrisBase64Sementara.isNotBlank() || qrisUrlSementara.isNotBlank())) {
            qrisStore.simpanQrisLokasi(
                lokasiKey = kunciQrisPerUser(),
                namaMerchant = namaMerchant,
                qrisBase64 = qrisBase64Sementara,
                qrisPayloadStatis = payloadStatis,
                qrisUrl = qrisUrlSementara
            )
        }

        kirimPostKeDbApi(
            "/payments/items/upsert",
            JSONObject().apply {
                put("id", itemId)
                put("lokasi_key", kunciLokasiScopedUser())
                put("user_key", userKeyAktif)
                put("operator_uid", operatorUidAktif)
                put("operator_email", operatorEmailAktif)
                put("nama_lokasi", namaLokasiAsli)
                put("nama_label", labelFinal)
                put("metode_kode", metodeDefaultTerpilih.kode)
                put("nama_merchant_qris", namaMerchant)
                put("qris_base64", qrisBase64Sementara)
                put("qris_url", qrisUrlSementara)
                put("qris_payload_statis", payloadStatis)
                put("is_default", false)
                put("updated_at", nowMillis)
            }
        )
    }

    private fun simpanPengaturan() {
        perbaruiIdentitasUser()
        val labelInput = etNamaLabelPembayaran.text.toString().trim()
        val labelFinal = labelInput.ifBlank { metodeDefaultTerpilih.label }
        val namaMerchant = etNamaMerchantQris.text.toString().trim()
        val payloadStatis = etPayloadQrisStatis.text.toString().trim()
        val nowMillis = System.currentTimeMillis()
        val adaQris = qrisBase64Sementara.isNotBlank() || qrisUrlSementara.isNotBlank() || payloadStatis.isNotBlank()

        val currentId = itemIdEdit
        when {
            currentId == "utama_lokasi" || (currentId == null && labelInput.isBlank()) -> {
                prefsBayar()
                    .edit()
                    .putString("metode_default_$lokasiKeyAktif", metodeDefaultTerpilih.kode)
                    .apply()

                qrisStore.simpanQrisLokasi(
                    lokasiKey = kunciQrisPerUser(),
                    namaMerchant = namaMerchant,
                    qrisBase64 = qrisBase64Sementara,
                    qrisPayloadStatis = payloadStatis,
                    qrisUrl = qrisUrlSementara
                )

                kirimPostKeDbApi(
                    "/payments/default/upsert",
                    JSONObject().apply {
                        put("lokasi_key", kunciLokasiScopedUser())
                        put("user_key", userKeyAktif)
                        put("operator_uid", operatorUidAktif)
                        put("operator_email", operatorEmailAktif)
                        put("nama_lokasi", namaLokasiAsli)
                        put("nama_label", labelFinal)
                        put("metode_default", metodeDefaultTerpilih.kode)
                        put("nama_merchant_qris", namaMerchant)
                        put("qris_base64", qrisBase64Sementara)
                        put("qris_url", qrisUrlSementara)
                        put("qris_payload_statis", payloadStatis)
                        put("qris_tersedia", if (adaQris) 1 else 0)
                        put("updated_at", nowMillis)
                    }
                )
            }
            currentId != null -> {
                simpanItemKeLokalDanCloud(currentId, labelFinal, namaMerchant, payloadStatis, nowMillis, true)
            }
            else -> {
                val newId = "pay_${UUID.randomUUID().toString().take(8)}"
                simpanItemKeLokalDanCloud(newId, labelFinal, namaMerchant, payloadStatis, nowMillis, false)
            }
        }

        templateStore.simpanSinkronisasiPembayaran(
            lokasiKey = lokasiKeyAktif.ifBlank { "default" },
            metodeDefault = metodeDefaultTerpilih,
            namaMerchantQris = namaMerchant,
            labelOverride = mapOf(metodeDefaultTerpilih to labelFinal)
        )

        perbaruiPreviewQris(namaMerchant, qrisBase64Sementara, payloadStatis, qrisUrlSementara)
        Toast.makeText(this, "Pengaturan pembayaran tersimpan", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun ambilTambahanLokal(): List<ItemPembayaranQris> {
        val rawJson = prefsList().getString("items_$lokasiKeyAktif", "[]").orEmpty()
        val hasil = mutableListOf<ItemPembayaranQris>()
        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isBlank() || id == "utama_lokasi") continue
                val metode = MetodePembayaranKeluar.fromKode(obj.optString("metodeKode"))
                hasil.add(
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
        return hasil
    }

    private fun simpanTambahanKeLokal(items: List<ItemPembayaranQris>) {
        val arr = JSONArray()
        items.forEach { item ->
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
}
