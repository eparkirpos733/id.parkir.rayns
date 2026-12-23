package id.eparkir.rayns.template

import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.database.FirebaseDatabase
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class PengaturanTemplateStrukActivity : AppCompatActivity() {

    private lateinit var templateStore: TemplateStrukStore
    private val formatter = StrukKeluarFormatter()

    private lateinit var etNamaTemplate: EditText
    private lateinit var actvPilihTemplate: AutoCompleteTextView
    private lateinit var etJudulTemplate: EditText
    private lateinit var actvRataJudul: AutoCompleteTextView
    private lateinit var etLabelLokasiTemplate: EditText
    private lateinit var actvRataLabelLokasi: AutoCompleteTextView
    private lateinit var etAlamatGedungTemplate: EditText
    private lateinit var actvRataAlamat: AutoCompleteTextView
    private lateinit var etFooterTemplate: EditText
    private lateinit var tvStatusFotoGedung: TextView
    private lateinit var ivPreviewFotoGedung: ImageView
    private lateinit var ivPreviewStrukGedung: ImageView
    private lateinit var tvPreviewTemplate: TextView

    private var templateAktif: TemplateStrukKeluar = TemplateStrukKeluar.STANDAR_POS
    private var rataJudulAktif: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var rataLabelLokasiAktif: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var rataAlamatAktif: PerataanTeksStruk = PerataanTeksStruk.LEFT

    private var userScopeKey: String = "guest"
    private var itemIdEdit: String? = null
    private var alamatGedungEdit: String = ""
    private var catatanTambahanEdit: String = ""
    private var fotoGedungBase64Edit: String = ""

    private val database by lazy { FirebaseDatabase.getInstance() }

    private val pickFotoGedungLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            muatFotoGedungDariUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pengaturan_template_struk)

        templateStore = TemplateStrukStore(this)
        userScopeKey = templateStore.getCurrentUserKey()
        itemIdEdit = intent.getStringExtra("TEMPLATE_ITEM_ID")

        val isEditMode = !itemIdEdit.isNullOrBlank()
        PosHeaderController(findViewById(R.id.headerPosRoot)).bind(
            title = if (isEditMode) "Edit Template Struk" else "Tambah Template Struk",
            subtitle = "Pengaturan Template Struk",
            badgeText = if (isEditMode) "EDIT" else "BARU",
            isBackNavigation = true,
            onNavClick = { finish() }
        )

        etNamaTemplate = findViewById(R.id.etNamaTemplate)
        actvPilihTemplate = findViewById(R.id.actvPilihTemplate)
        etJudulTemplate = findViewById(R.id.etJudulTemplate)
        actvRataJudul = findViewById(R.id.actvRataJudul)
        etLabelLokasiTemplate = findViewById(R.id.etLabelLokasiTemplate)
        actvRataLabelLokasi = findViewById(R.id.actvRataLabelLokasi)
        etAlamatGedungTemplate = findViewById(R.id.etAlamatGedungTemplate)
        actvRataAlamat = findViewById(R.id.actvRataAlamat)
        etFooterTemplate = findViewById(R.id.etFooterTemplate)
        tvStatusFotoGedung = findViewById(R.id.tvStatusFotoGedung)
        ivPreviewFotoGedung = findViewById(R.id.ivPreviewFotoGedung)
        ivPreviewStrukGedung = findViewById(R.id.ivPreviewStrukGedung)
        tvPreviewTemplate = findViewById(R.id.tvPreviewTemplate)

        val btnPilihFotoGedung = findViewById<Button>(R.id.btnPilihFotoGedung)
        val btnHapusFotoGedung = findViewById<Button>(R.id.btnHapusFotoGedung)
        val btnSimpanTemplate = findViewById<Button>(R.id.btnSimpanTemplate)
        val btnResetTemplate = findViewById<Button>(R.id.btnResetTemplate)

        setupDropdownTemplate()
        setupDropdownPerataan()
        pasangWatcherPreview()
        muatDataAwal(isEditMode)

        btnPilihFotoGedung.setOnClickListener {
            pickFotoGedungLauncher.launch("image/*")
        }

        btnHapusFotoGedung.setOnClickListener {
            fotoGedungBase64Edit = ""
            perbaruiPreviewFotoGedung("")
            perbaruiPreview(ambilCustomDariForm())
            Toast.makeText(this, "Foto gedung dihapus", Toast.LENGTH_SHORT).show()
        }

        btnSimpanTemplate.setOnClickListener {
            simpanPerubahanTemplate()
        }

        btnResetTemplate.setOnClickListener {
            val customDefault = CustomTemplateStruk.dariDefault(templateAktif)
            rataJudulAktif = customDefault.rataJudul
            rataLabelLokasiAktif = customDefault.rataLabelLokasi
            rataAlamatAktif = customDefault.rataAlamat
            alamatGedungEdit = customDefault.alamatGedung
            catatanTambahanEdit = customDefault.catatanTambahan
            fotoGedungBase64Edit = customDefault.fotoGedungBase64

            actvRataJudul.setText(rataJudulAktif.label, false)
            actvRataLabelLokasi.setText(rataLabelLokasiAktif.label, false)
            actvRataAlamat.setText(rataAlamatAktif.label, false)
            etJudulTemplate.setText(customDefault.judul)
            etLabelLokasiTemplate.setText(customDefault.labelLokasi)
            etAlamatGedungTemplate.setText(customDefault.alamatGedung)
            etFooterTemplate.setText(customDefault.footer)

            perbaruiPreviewFotoGedung(fotoGedungBase64Edit)
            perbaruiPreview(customDefault)
            Toast.makeText(this, "Form direset ke pengaturan awal", Toast.LENGTH_SHORT).show()
        }
    }

    private fun refItemsFirebase() = database
        .getReference("template_struk_config")
        .child(userScopeKey)
        .child("items")

    private fun refTemplateAktifFirebase() = database
        .getReference("template_struk_config")
        .child(userScopeKey)
        .child("active")

    private fun prefsList() = getSharedPreferences("eparkir_template_list_$userScopeKey", MODE_PRIVATE)

    private fun setupDropdownPerataan() {
        val daftarLabel = PerataanTeksStruk.entries.map { it.label }

        val adapterJudul = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, daftarLabel)
        actvRataJudul.setAdapter(adapterJudul)
        actvRataJudul.setOnItemClickListener { _, _, position, _ ->
            rataJudulAktif = PerataanTeksStruk.entries[position]
            perbaruiPreview(ambilCustomDariForm())
        }

        val adapterLabel = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, daftarLabel)
        actvRataLabelLokasi.setAdapter(adapterLabel)
        actvRataLabelLokasi.setOnItemClickListener { _, _, position, _ ->
            rataLabelLokasiAktif = PerataanTeksStruk.entries[position]
            perbaruiPreview(ambilCustomDariForm())
        }

        val adapterAlamat = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, daftarLabel)
        actvRataAlamat.setAdapter(adapterAlamat)
        actvRataAlamat.setOnItemClickListener { _, _, position, _ ->
            rataAlamatAktif = PerataanTeksStruk.entries[position]
            perbaruiPreview(ambilCustomDariForm())
        }
    }

    private fun pasangWatcherPreview() {
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                alamatGedungEdit = etAlamatGedungTemplate.text.toString().trim()
                perbaruiPreview(ambilCustomDariForm())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        }
        etJudulTemplate.addTextChangedListener(watcher)
        etLabelLokasiTemplate.addTextChangedListener(watcher)
        etAlamatGedungTemplate.addTextChangedListener(watcher)
        etFooterTemplate.addTextChangedListener(watcher)
    }

    private fun ambilCustomDariForm(): CustomTemplateStruk {
        return CustomTemplateStruk(
            template = templateAktif,
            judul = etJudulTemplate.text.toString().trim(),
            labelLokasi = etLabelLokasiTemplate.text.toString().trim(),
            alamatGedung = etAlamatGedungTemplate.text.toString().trim(),
            catatanTambahan = catatanTambahanEdit,
            fotoGedungBase64 = fotoGedungBase64Edit,
            footer = etFooterTemplate.text.toString().trim(),
            rataJudul = rataJudulAktif,
            rataLabelLokasi = rataLabelLokasiAktif,
            rataAlamat = rataAlamatAktif
        )
    }

    private fun muatFotoGedungDariUri(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val bmp = BitmapFactory.decodeStream(stream)
                if (bmp != null) {
                    fotoGedungBase64Edit = templateStore.encodeFotoGedungToBase64(bmp)
                    perbaruiPreviewFotoGedung(fotoGedungBase64Edit)
                    perbaruiPreview(ambilCustomDariForm())
                    Toast.makeText(this, "Foto gedung dimuat", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Gagal membaca gambar gedung", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Gagal memuat gambar gedung", Toast.LENGTH_SHORT).show()
        }
    }

    private fun perbaruiPreviewFotoGedung(base64: String) {
        val bmp = templateStore.decodeFotoGedungBitmap(base64)
        if (bmp != null) {
            ivPreviewFotoGedung.setImageBitmap(bmp)
            ivPreviewFotoGedung.visibility = View.VISIBLE
            ivPreviewStrukGedung.setImageBitmap(bmp)
            ivPreviewStrukGedung.visibility = View.VISIBLE
            tvStatusFotoGedung.text = "Status Foto Gedung: Tersimpan / siap disimpan"
        } else {
            ivPreviewFotoGedung.setImageDrawable(null)
            ivPreviewFotoGedung.visibility = View.GONE
            ivPreviewStrukGedung.setImageDrawable(null)
            ivPreviewStrukGedung.visibility = View.GONE
            tvStatusFotoGedung.text = "Status Foto Gedung: Belum dipilih"
        }
    }

    private fun setupDropdownTemplate() {
        val daftarLabel = TemplateStrukKeluar.entries.map { it.labelTampilan }
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, daftarLabel)
        actvPilihTemplate.setAdapter(adapter)
        actvPilihTemplate.setOnItemClickListener { _, _, position, _ ->
            templateAktif = TemplateStrukKeluar.entries[position]
            val custom = templateStore.ambilCustomTemplate(templateAktif)
            if (itemIdEdit.isNullOrBlank()) {
                rataJudulAktif = custom.rataJudul
                rataLabelLokasiAktif = custom.rataLabelLokasi
                rataAlamatAktif = custom.rataAlamat
                alamatGedungEdit = custom.alamatGedung
                catatanTambahanEdit = custom.catatanTambahan
                fotoGedungBase64Edit = custom.fotoGedungBase64

                actvRataJudul.setText(rataJudulAktif.label, false)
                actvRataLabelLokasi.setText(rataLabelLokasiAktif.label, false)
                actvRataAlamat.setText(rataAlamatAktif.label, false)
                etJudulTemplate.setText(custom.judul)
                etLabelLokasiTemplate.setText(custom.labelLokasi)
                etAlamatGedungTemplate.setText(custom.alamatGedung)
                etFooterTemplate.setText(custom.footer)
                perbaruiPreviewFotoGedung(fotoGedungBase64Edit)
            }
            perbaruiPreview(ambilCustomDariForm())
        }
    }

    private fun muatDataAwal(isEditMode: Boolean) {
        if (isEditMode) {
            val jenisKode = intent.getStringExtra("JENIS_TEMPLATE_KODE")
            templateAktif = TemplateStrukKeluar.fromKode(jenisKode)
            actvPilihTemplate.setText(templateAktif.labelTampilan, false)
            etNamaTemplate.setText(intent.getStringExtra("NAMA_TEMPLATE").orEmpty())
            etJudulTemplate.setText(intent.getStringExtra("JUDUL_TEMPLATE").orEmpty())
            etLabelLokasiTemplate.setText(intent.getStringExtra("LABEL_LOKASI_TEMPLATE").orEmpty())
            alamatGedungEdit = intent.getStringExtra("ALAMAT_GEDUNG_TEMPLATE").orEmpty()
            catatanTambahanEdit = intent.getStringExtra("CATATAN_TAMBAHAN_TEMPLATE").orEmpty()
            fotoGedungBase64Edit = intent.getStringExtra("FOTO_GEDUNG_B64_TEMPLATE").orEmpty()
            etAlamatGedungTemplate.setText(alamatGedungEdit)
            etFooterTemplate.setText(intent.getStringExtra("FOOTER_TEMPLATE").orEmpty())

            rataJudulAktif = PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_JUDUL_TEMPLATE"))
            rataLabelLokasiAktif = PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_LABEL_LOKASI_TEMPLATE"))
            rataAlamatAktif = PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_ALAMAT_TEMPLATE"))
        } else {
            templateAktif = templateStore.ambilTemplateAktif()
            actvPilihTemplate.setText(templateAktif.labelTampilan, false)
            etNamaTemplate.setText("")
            val custom = templateStore.ambilCustomTemplate(templateAktif)
            rataJudulAktif = custom.rataJudul
            rataLabelLokasiAktif = custom.rataLabelLokasi
            rataAlamatAktif = custom.rataAlamat
            alamatGedungEdit = custom.alamatGedung
            catatanTambahanEdit = custom.catatanTambahan
            fotoGedungBase64Edit = custom.fotoGedungBase64
            etJudulTemplate.setText(custom.judul)
            etLabelLokasiTemplate.setText(custom.labelLokasi)
            etAlamatGedungTemplate.setText(alamatGedungEdit)
            etFooterTemplate.setText(custom.footer)
        }

        actvRataJudul.setText(rataJudulAktif.label, false)
        actvRataLabelLokasi.setText(rataLabelLokasiAktif.label, false)
        actvRataAlamat.setText(rataAlamatAktif.label, false)

        perbaruiPreviewFotoGedung(fotoGedungBase64Edit)
        perbaruiPreview(ambilCustomDariForm())
    }

    private fun simpanPerubahanTemplate() {
        val namaInput = etNamaTemplate.text.toString().trim()
        val namaFinal = namaInput.ifBlank { templateAktif.labelTampilan }
        val judulFinal = etJudulTemplate.text.toString().trim()
        val labelLokasiFinal = etLabelLokasiTemplate.text.toString().trim()
        val alamatGedungFinal = etAlamatGedungTemplate.text.toString().trim()
        val footerFinal = etFooterTemplate.text.toString().trim()
        val nowMillis = System.currentTimeMillis()

        alamatGedungEdit = alamatGedungFinal

        val customBaru = CustomTemplateStruk(
            template = templateAktif,
            judul = judulFinal,
            labelLokasi = labelLokasiFinal,
            alamatGedung = alamatGedungFinal,
            catatanTambahan = catatanTambahanEdit,
            fotoGedungBase64 = fotoGedungBase64Edit,
            footer = footerFinal,
            rataJudul = rataJudulAktif,
            rataLabelLokasi = rataLabelLokasiAktif,
            rataAlamat = rataAlamatAktif
        )

        val currentEditId = itemIdEdit
        if (currentEditId != null && currentEditId.startsWith("bawaan_")) {
            templateStore.simpanCustomTemplate(customBaru)
            templateStore.simpanTemplateAktif(templateAktif)
            refTemplateAktifFirebase().updateChildren(
                mapOf(
                    "activeTemplateKode" to templateAktif.kode,
                    "templateKode" to templateAktif.kode,
                    "judul" to judulFinal,
                    "labelLokasi" to labelLokasiFinal,
                    "alamatGedung" to alamatGedungFinal,
                    "catatanTambahan" to catatanTambahanEdit,
                    "fotoGedungBase64" to fotoGedungBase64Edit,
                    "footer" to footerFinal,
                    "rataJudul" to rataJudulAktif.kode,
                    "rataLabelLokasi" to rataLabelLokasiAktif.kode,
                    "rataAlamat" to rataAlamatAktif.kode,
                    "updatedAt" to nowMillis
                )
            )
            TemplateDbSyncClient.upsertActive(
                lokasiKey = userScopeKey,
                namaLokasi = labelLokasiFinal,
                custom = customBaru,
                updatedAt = nowMillis
            )
        } else {
            val targetId = currentEditId ?: "tpl_${UUID.randomUUID().toString().take(8)}"
            val existingList = ambilCustomItemsLokal().toMutableList()
            val itemBaru = ItemTemplateStruk(
                id = targetId,
                namaTemplate = namaFinal,
                jenisTemplate = templateAktif,
                judul = judulFinal,
                labelLokasi = labelLokasiFinal,
                alamatGedung = alamatGedungFinal,
                catatanTambahan = catatanTambahanEdit,
                fotoGedungBase64 = fotoGedungBase64Edit,
                footer = footerFinal,
                isDefaultItem = false,
                rataJudul = rataJudulAktif,
                rataLabelLokasi = rataLabelLokasiAktif,
                rataAlamat = rataAlamatAktif
            )
            val idx = existingList.indexOfFirst { it.id == targetId }
            if (idx >= 0) {
                existingList[idx] = itemBaru
            } else {
                existingList.add(itemBaru)
            }
            simpanCustomItemsLokal(existingList)

            refItemsFirebase().child(targetId).setValue(
                mapOf(
                    "id" to targetId,
                    "namaTemplate" to namaFinal,
                    "jenisKode" to templateAktif.kode,
                    "judul" to judulFinal,
                    "labelLokasi" to labelLokasiFinal,
                    "alamatGedung" to alamatGedungFinal,
                    "catatanTambahan" to catatanTambahanEdit,
                    "fotoGedungBase64" to fotoGedungBase64Edit,
                    "footer" to footerFinal,
                    "rataJudul" to rataJudulAktif.kode,
                    "rataLabelLokasi" to rataLabelLokasiAktif.kode,
                    "rataAlamat" to rataAlamatAktif.kode,
                    "isDefaultItem" to false,
                    "updatedAt" to nowMillis
                )
            )
            TemplateDbSyncClient.upsertItem(
                lokasiKey = userScopeKey,
                namaLokasi = labelLokasiFinal,
                item = itemBaru,
                updatedAt = nowMillis
            )
        }

        perbaruiPreviewFotoGedung(customBaru.fotoGedungBase64)
        perbaruiPreview(customBaru)
        Toast.makeText(this, "Template struk tersimpan", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun ambilCustomItemsLokal(): List<ItemTemplateStruk> {
        val rawJson = prefsList().getString("items_$userScopeKey", "[]").orEmpty()
        val hasil = mutableListOf<ItemTemplateStruk>()
        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id")
                if (id.isBlank()) continue
                val jenis = TemplateStrukKeluar.fromKode(obj.optString("jenisKode"))
                hasil.add(
                    ItemTemplateStruk(
                        id = id,
                        namaTemplate = obj.optString("namaTemplate").ifBlank { jenis.labelTampilan },
                        jenisTemplate = jenis,
                        judul = obj.optString("judul"),
                        labelLokasi = obj.optString("labelLokasi"),
                        alamatGedung = obj.optString("alamatGedung"),
                        catatanTambahan = obj.optString("catatanTambahan"),
                        fotoGedungBase64 = obj.optString("fotoGedungBase64"),
                        footer = obj.optString("footer"),
                        isDefaultItem = obj.optBoolean("isDefaultItem", false),
                        rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                        rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLabelLokasi")),
                        rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat"))
                    )
                )
            }
        } catch (_: Exception) {
            // Abaikan JSON rusak
        }
        return hasil
    }

    private fun simpanCustomItemsLokal(items: List<ItemTemplateStruk>) {
        val arr = JSONArray()
        items.forEach { item ->
            val obj = JSONObject().apply {
                put("id", item.id)
                put("namaTemplate", item.namaTemplate)
                put("jenisKode", item.jenisTemplate.kode)
                put("judul", item.judul)
                put("labelLokasi", item.labelLokasi)
                put("alamatGedung", item.alamatGedung)
                put("catatanTambahan", item.catatanTambahan)
                put("fotoGedungBase64", item.fotoGedungBase64)
                put("footer", item.footer)
                put("rataJudul", item.rataJudul.kode)
                put("rataLabelLokasi", item.rataLabelLokasi.kode)
                put("rataAlamat", item.rataAlamat.kode)
                put("isDefaultItem", item.isDefaultItem)
            }
            arr.put(obj)
        }
        prefsList().edit().putString("items_$userScopeKey", arr.toString()).apply()
    }

    private fun perbaruiPreview(custom: CustomTemplateStruk) {
        tvPreviewTemplate.text = formatter.format(custom, DataStrukKeluar())
    }
}
