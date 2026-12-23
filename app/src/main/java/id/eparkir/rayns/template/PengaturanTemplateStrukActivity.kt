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
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PengaturanTemplateStrukActivity : AppCompatActivity() {

    private lateinit var templateStore: TemplateStrukStore

    private lateinit var etNamaTemplate: EditText
    private lateinit var etJudulTemplate: EditText
    private lateinit var etLabelLokasiTemplate: EditText
    private lateinit var etSubJudulTemplate: EditText
    private lateinit var etAlamatGedungTemplate: EditText
    private lateinit var etKodeGateTemplate: EditText
    private lateinit var etLabelTiketTemplate: EditText
    private lateinit var etPrefixTiketTemplate: EditText
    private lateinit var etFooterTemplate: EditText

    private lateinit var actvPilihTemplate: AutoCompleteTextView
    private lateinit var actvRataJudul: AutoCompleteTextView
    private lateinit var actvRataLabelLokasi: AutoCompleteTextView
    private lateinit var actvRataSubJudul: AutoCompleteTextView
    private lateinit var actvRataAlamat: AutoCompleteTextView
    private lateinit var actvModeTiketTemplate: AutoCompleteTextView

    private lateinit var tvStatusFotoGedung: TextView
    private lateinit var ivPreviewFotoGedung: ImageView
    private lateinit var ivPreviewStrukGedung: ImageView
    private lateinit var tvPreviewTemplate: TextView

    private var userScopeKey: String = "guest"
    private var itemIdEdit: String? = null
    private var alamatGedungEdit: String = ""
    private var fotoGedungBase64Edit: String = ""
    private var templateAktif: TemplateStrukKeluar = TemplateStrukKeluar.entries.first()

    private var rataJudul: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var rataLabelLokasi: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var rataSubJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataAlamat: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var modeTiketAktif: String = TemplateStrukKeluar.entries.first().modeTiketDefault

    private var sedangMengisiForm: Boolean = false
    private val formatter = StrukKeluarFormatter()

    private val opsiPerataan by lazy { PerataanTeksStruk.entries }
    private val opsiPerataanLabels by lazy { opsiPerataan.map { it.label } }
    private val opsiModeTiket by lazy { listOf("ALFANUMERIK", "ANGKA") }

    private val pilihFotoLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val bitmap = BitmapFactory.decodeStream(stream)
                if (bitmap != null) {
                    fotoGedungBase64Edit = templateStore.encodeFotoGedungToBase64(bitmap)
                    perbaruiPreviewFotoGedung()
                } else {
                    Toast.makeText(this, "Gagal membaca gambar", Toast.LENGTH_SHORT).show()
                }
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Gagal memuat foto gedung", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pengaturan_template_struk)

        templateStore = TemplateStrukStore(this)
        userScopeKey = templateStore.getCurrentUserKey()

        PosHeaderController(findViewById(R.id.headerPosRoot)).bind(
            title = "Pengaturan Template",
            subtitle = "Edit / Tambah Template Struk",
            badgeText = "EDITOR",
            isBackNavigation = true,
            onNavClick = { finish() }
        )

        bindViews()
        bacaIntentAwal()
        setupDropdowns()
        pasangWatcherPreview()
        perbaruiPreviewFotoGedung()
        perbaruiPreview(ambilCustomDariForm())

        findViewById<Button>(R.id.btnPilihFotoGedung).setOnClickListener {
            pilihFotoLauncher.launch("image/*")
        }

        findViewById<Button>(R.id.btnHapusFotoGedung).setOnClickListener {
            fotoGedungBase64Edit = ""
            perbaruiPreviewFotoGedung()
        }

        findViewById<Button>(R.id.btnResetTemplate).setOnClickListener {
            resetFormKeDefaultTemplate()
        }

        findViewById<Button>(R.id.btnSimpanTemplate).setOnClickListener {
            simpanPerubahanTemplate()
        }
    }

    private fun bindViews() {
        etNamaTemplate = findViewById(R.id.etNamaTemplate)
        etJudulTemplate = findViewById(R.id.etJudulTemplate)
        etLabelLokasiTemplate = findViewById(R.id.etLabelLokasiTemplate)
        etSubJudulTemplate = findViewById(R.id.etSubJudulTemplate)
        etAlamatGedungTemplate = findViewById(R.id.etAlamatGedungTemplate)
        etKodeGateTemplate = findViewById(R.id.etKodeGateTemplate)
        etLabelTiketTemplate = findViewById(R.id.etLabelTiketTemplate)
        etPrefixTiketTemplate = findViewById(R.id.etPrefixTiketTemplate)
        etFooterTemplate = findViewById(R.id.etFooterTemplate)

        actvPilihTemplate = findViewById(R.id.actvPilihTemplate)
        actvRataJudul = findViewById(R.id.actvRataJudul)
        actvRataLabelLokasi = findViewById(R.id.actvRataLabelLokasi)
        actvRataSubJudul = findViewById(R.id.actvRataSubJudul)
        actvRataAlamat = findViewById(R.id.actvRataAlamat)
        actvModeTiketTemplate = findViewById(R.id.actvModeTiketTemplate)

        tvStatusFotoGedung = findViewById(R.id.tvStatusFotoGedung)
        ivPreviewFotoGedung = findViewById(R.id.ivPreviewFotoGedung)
        ivPreviewStrukGedung = findViewById(R.id.ivPreviewStrukGedung)
        tvPreviewTemplate = findViewById(R.id.tvPreviewTemplate)
    }

    private fun bacaIntentAwal() {
        sedangMengisiForm = true

        itemIdEdit = intent.getStringExtra("TEMPLATE_ITEM_ID")?.trim()?.ifBlank { null }
        val jenisKode = intent.getStringExtra("JENIS_TEMPLATE_KODE")
        templateAktif = if (!jenisKode.isNullOrBlank()) {
            TemplateStrukKeluar.fromKode(jenisKode)
        } else {
            templateStore.ambilTemplateAktif()
        }

        val itemTersimpan = cariItemTersimpan(itemIdEdit, templateAktif)
        val customAwal = templateStore.ambilCustomTemplate(templateAktif)

        val namaAwal = itemTersimpan?.namaTemplate
            ?: intent.getStringExtra("NAMA_TEMPLATE").orEmpty().ifBlank { templateAktif.labelTampilan }
        val judulAwal = itemTersimpan?.judul
            ?: intent.getStringExtra("JUDUL_TEMPLATE")
            ?: customAwal.judul
        val labelLokasiAwal = itemTersimpan?.labelLokasi
            ?: intent.getStringExtra("LABEL_LOKASI_TEMPLATE")
            ?: customAwal.labelLokasi
        val subJudulAwal = itemTersimpan?.subJudulDokumen
            ?: intent.getStringExtra("SUB_JUDUL_TEMPLATE")
            ?: customAwal.subJudulDokumen
        alamatGedungEdit = itemTersimpan?.alamatGedung
            ?: intent.getStringExtra("ALAMAT_GEDUNG_TEMPLATE")
            ?: customAwal.alamatGedung
        fotoGedungBase64Edit = itemTersimpan?.fotoGedungBase64
            ?: intent.getStringExtra("FOTO_GEDUNG_B64_TEMPLATE")
            ?: customAwal.fotoGedungBase64
        val kodeGateAwal = itemTersimpan?.kodeGate
            ?: intent.getStringExtra("KODE_GATE_TEMPLATE")
            ?: customAwal.kodeGate
        val labelTiketAwal = itemTersimpan?.labelTiket
            ?: intent.getStringExtra("LABEL_TIKET_TEMPLATE")
            ?: customAwal.labelTiket
        val prefixTiketAwal = templateStore.normalisasiPrefixTiket(
            itemTersimpan?.prefixTiket
                ?: intent.getStringExtra("PREFIX_TIKET_TEMPLATE")
                ?: customAwal.prefixTiket,
            templateAktif.prefixTiketDefault
        )
        val modeTiketAwal = templateStore.normalisasiModeTiket(
            (itemTersimpan?.modeGenerateTiket
                ?: intent.getStringExtra("MODE_TIKET_TEMPLATE")
                ?: customAwal.modeGenerateTiket)
                .ifBlank { templateAktif.modeTiketDefault }
        )
        val footerAwal = itemTersimpan?.footer
            ?: intent.getStringExtra("FOOTER_TEMPLATE")
            ?: customAwal.footer

        rataJudul = itemTersimpan?.rataJudul
            ?: PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_JUDUL_TEMPLATE") ?: customAwal.rataJudul.kode)
        rataLabelLokasi = itemTersimpan?.rataLabelLokasi
            ?: PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_LABEL_LOKASI_TEMPLATE") ?: customAwal.rataLabelLokasi.kode)
        rataSubJudul = itemTersimpan?.rataSubJudul
            ?: PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_SUB_JUDUL_TEMPLATE") ?: customAwal.rataSubJudul.kode)
        rataAlamat = itemTersimpan?.rataAlamat
            ?: PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_ALAMAT_TEMPLATE") ?: customAwal.rataAlamat.kode)
        modeTiketAktif = modeTiketAwal

        etNamaTemplate.setText(namaAwal)
        etJudulTemplate.setText(judulAwal)
        etLabelLokasiTemplate.setText(labelLokasiAwal)
        etSubJudulTemplate.setText(subJudulAwal)
        etAlamatGedungTemplate.setText(alamatGedungEdit)
        etKodeGateTemplate.setText(kodeGateAwal)
        etLabelTiketTemplate.setText(labelTiketAwal)
        etPrefixTiketTemplate.setText(prefixTiketAwal)
        etFooterTemplate.setText(footerAwal)

        sedangMengisiForm = false
    }

    private fun cariItemTersimpan(idEdit: String?, jenis: TemplateStrukKeluar): ItemTemplateStruk? {
        val daftar = muatCustomItemsLokal()
        if (!idEdit.isNullOrBlank()) {
            daftar.firstOrNull { it.id == idEdit }?.let { return it }
            if (idEdit.startsWith("bawaan_")) {
                daftar.firstOrNull { it.id == "override_${jenis.kode}" }?.let { return it }
            }
        }
        return null
    }

    private fun setupDropdowns() {
        val jenisLabels = TemplateStrukKeluar.entries.map { it.labelTampilan }
        pasangDropdownAutoComplete(
            view = actvPilihTemplate,
            labels = jenisLabels,
            initialText = templateAktif.labelTampilan
        ) { position, text ->
            val dipilih = TemplateStrukKeluar.entries.getOrNull(position)
                ?: TemplateStrukKeluar.entries.firstOrNull {
                    it.labelTampilan.equals(text, ignoreCase = true) || it.kode.equals(text, ignoreCase = true)
                }
                ?: templateAktif
            templateAktif = dipilih

            if (!sedangMengisiForm) {
                val custom = templateStore.ambilCustomTemplate(dipilih)
                sedangMengisiForm = true
                if (etNamaTemplate.text.isNullOrBlank()) etNamaTemplate.setText(dipilih.labelTampilan)
                etJudulTemplate.setText(custom.judul)
                etLabelLokasiTemplate.setText(custom.labelLokasi)
                etSubJudulTemplate.setText(custom.subJudulDokumen)
                alamatGedungEdit = custom.alamatGedung
                etAlamatGedungTemplate.setText(alamatGedungEdit)
                etKodeGateTemplate.setText(custom.kodeGate)
                etLabelTiketTemplate.setText(custom.labelTiket)
                etPrefixTiketTemplate.setText(
                    templateStore.normalisasiPrefixTiket(custom.prefixTiket, dipilih.prefixTiketDefault)
                )
                etFooterTemplate.setText(custom.footer)
                fotoGedungBase64Edit = custom.fotoGedungBase64

                rataJudul = custom.rataJudul
                rataLabelLokasi = custom.rataLabelLokasi
                rataSubJudul = custom.rataSubJudul
                rataAlamat = custom.rataAlamat
                modeTiketAktif = templateStore.normalisasiModeTiket(custom.modeGenerateTiket)

                actvRataJudul.setText(rataJudul.label, false)
                actvRataLabelLokasi.setText(rataLabelLokasi.label, false)
                actvRataSubJudul.setText(rataSubJudul.label, false)
                actvRataAlamat.setText(rataAlamat.label, false)
                actvModeTiketTemplate.setText(modeTiketAktif, false)
                sedangMengisiForm = false

                perbaruiPreviewFotoGedung()
                perbaruiPreview(ambilCustomDariForm())
            }
        }

        pasangDropdownAutoComplete(actvRataJudul, opsiPerataanLabels, rataJudul.label) { position, text ->
            rataJudul = opsiPerataan.getOrElse(position) {
                opsiPerataan.firstOrNull { it.label.equals(text, ignoreCase = true) } ?: PerataanTeksStruk.LEFT
            }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }

        pasangDropdownAutoComplete(actvRataLabelLokasi, opsiPerataanLabels, rataLabelLokasi.label) { position, text ->
            rataLabelLokasi = opsiPerataan.getOrElse(position) {
                opsiPerataan.firstOrNull { it.label.equals(text, ignoreCase = true) } ?: PerataanTeksStruk.LEFT
            }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }

        pasangDropdownAutoComplete(actvRataSubJudul, opsiPerataanLabels, rataSubJudul.label) { position, text ->
            rataSubJudul = opsiPerataan.getOrElse(position) {
                opsiPerataan.firstOrNull { it.label.equals(text, ignoreCase = true) } ?: PerataanTeksStruk.CENTER
            }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }

        pasangDropdownAutoComplete(actvRataAlamat, opsiPerataanLabels, rataAlamat.label) { position, text ->
            rataAlamat = opsiPerataan.getOrElse(position) {
                opsiPerataan.firstOrNull { it.label.equals(text, ignoreCase = true) } ?: PerataanTeksStruk.LEFT
            }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }

        pasangDropdownAutoComplete(actvModeTiketTemplate, opsiModeTiket, modeTiketAktif) { position, text ->
            modeTiketAktif = templateStore.normalisasiModeTiket(opsiModeTiket.getOrElse(position) { text })
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
    }

    private fun pasangDropdownAutoComplete(
        view: AutoCompleteTextView,
        labels: List<String>,
        initialText: String,
        onSelected: (position: Int, text: String) -> Unit
    ) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
        view.setAdapter(adapter)
        val match = labels.firstOrNull { it.equals(initialText, ignoreCase = true) } ?: initialText
        view.setText(match, false)
        view.setOnItemClickListener { _, _, position, _ ->
            val chosen = labels.getOrElse(position) { view.text?.toString().orEmpty() }
            onSelected(position, chosen)
        }
        view.setOnClickListener { view.showDropDown() }
        view.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) view.showDropDown()
        }
    }

    private fun pasangWatcherPreview() {
        val watcherUmum = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        }

        listOf(
            etNamaTemplate,
            etJudulTemplate,
            etLabelLokasiTemplate,
            etSubJudulTemplate,
            etKodeGateTemplate,
            etLabelTiketTemplate,
            etPrefixTiketTemplate,
            etFooterTemplate
        ).forEach { it.addTextChangedListener(watcherUmum) }

        etAlamatGedungTemplate.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                alamatGedungEdit = etAlamatGedungTemplate.text.toString()
                if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })
    }

    private fun resetFormKeDefaultTemplate() {
        templateStore.resetTemplateKeDefault(templateAktif)
        val daftar = muatCustomItemsLokal().filterNot {
            it.jenisTemplate == templateAktif && (it.id == "override_${templateAktif.kode}" || it.id == "bawaan_${templateAktif.kode}")
        }
        simpanCustomItemsLokal(daftar)

        val def = CustomTemplateStruk.dariDefault(templateAktif)
        sedangMengisiForm = true
        etNamaTemplate.setText(templateAktif.labelTampilan)
        etJudulTemplate.setText(def.judul)
        etLabelLokasiTemplate.setText(def.labelLokasi)
        etSubJudulTemplate.setText("")
        alamatGedungEdit = ""
        etAlamatGedungTemplate.setText("")
        etKodeGateTemplate.setText(def.kodeGate)
        etLabelTiketTemplate.setText(def.labelTiket)
        etPrefixTiketTemplate.setText(def.prefixTiket)
        etFooterTemplate.setText(def.footer)
        fotoGedungBase64Edit = ""

        rataJudul = PerataanTeksStruk.LEFT
        rataLabelLokasi = PerataanTeksStruk.LEFT
        rataSubJudul = PerataanTeksStruk.CENTER
        rataAlamat = PerataanTeksStruk.LEFT
        modeTiketAktif = templateStore.normalisasiModeTiket(def.modeGenerateTiket)

        actvPilihTemplate.setText(templateAktif.labelTampilan, false)
        actvRataJudul.setText(rataJudul.label, false)
        actvRataLabelLokasi.setText(rataLabelLokasi.label, false)
        actvRataSubJudul.setText(rataSubJudul.label, false)
        actvRataAlamat.setText(rataAlamat.label, false)
        actvModeTiketTemplate.setText(modeTiketAktif, false)
        sedangMengisiForm = false

        perbaruiPreviewFotoGedung()
        perbaruiPreview(ambilCustomDariForm())
        Toast.makeText(this, "Form direset ke default", Toast.LENGTH_SHORT).show()
    }

    private fun ambilCustomDariForm(): CustomTemplateStruk {
        val prefixNormal = templateStore.normalisasiPrefixTiket(
            etPrefixTiketTemplate.text?.toString(),
            templateAktif.prefixTiketDefault
        )
        val modeRaw = actvModeTiketTemplate.text?.toString().orEmpty().ifBlank { modeTiketAktif }
        val modeNormal = templateStore.normalisasiModeTiket(modeRaw)
        modeTiketAktif = modeNormal

        return CustomTemplateStruk(
            template = templateAktif,
            judul = etJudulTemplate.text.toString().trim(),
            labelLokasi = etLabelLokasiTemplate.text.toString().trim(),
            subJudulDokumen = etSubJudulTemplate.text.toString().trim(),
            alamatGedung = alamatGedungEdit.trim(),
            kodeGate = etKodeGateTemplate.text.toString().trim().uppercase(Locale.ROOT)
                .ifBlank { templateAktif.kodeGateDefault },
            labelTiket = etLabelTiketTemplate.text.toString().trim().ifBlank { templateAktif.labelTiketDefault },
            prefixTiket = prefixNormal,
            modeGenerateTiket = modeNormal,
            catatanTambahan = "",
            fotoGedungBase64 = fotoGedungBase64Edit,
            footer = etFooterTemplate.text.toString().trim(),
            rataJudul = rataJudul,
            rataLabelLokasi = rataLabelLokasi,
            rataSubJudul = rataSubJudul,
            rataAlamat = rataAlamat
        )
    }

    private fun perbaruiPreviewFotoGedung() {
        val bitmap = templateStore.decodeFotoGedungBitmap(fotoGedungBase64Edit)
        if (bitmap != null) {
            tvStatusFotoGedung.text = "Status Foto Gedung: Terpasang"
            ivPreviewFotoGedung.setImageBitmap(bitmap)
            ivPreviewFotoGedung.visibility = View.VISIBLE
            ivPreviewStrukGedung.setImageBitmap(bitmap)
            ivPreviewStrukGedung.visibility = View.VISIBLE
        } else {
            tvStatusFotoGedung.text = "Status Foto Gedung: Belum dipilih"
            ivPreviewFotoGedung.setImageDrawable(null)
            ivPreviewFotoGedung.visibility = View.GONE
            ivPreviewStrukGedung.setImageDrawable(null)
            ivPreviewStrukGedung.visibility = View.GONE
        }
    }

    private fun perbaruiPreview(custom: CustomTemplateStruk) {
        val nowStr = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).format(Date())
        val contohKode = if (custom.modeGenerateTiket == "ANGKA") {
            "${custom.prefixTiket}000123"
        } else {
            "${custom.prefixTiket}A1B2C3"
        }
        val sampel = DataStrukKeluar(
            namaLokasi = custom.labelLokasi,
            alamatLokasi = custom.alamatGedung,
            kodeGate = custom.kodeGate.ifBlank { "GATE-OUT" },
            gateKeluar = custom.kodeGate.ifBlank { "GATE-OUT" },
            labelTiket = custom.labelTiket,
            kodeTiket = contohKode,
            platNomor = "B 1234 XYZ",
            jenisKendaraan = "MOTOR",
            waktuMasuk = nowStr,
            waktuKeluar = nowStr,
            durasiTeks = "1 Jam",
            biayaParkir = 3000L,
            lebarKarakter = 32
        )
        tvPreviewTemplate.text = formatter.format(custom, sampel)
    }

    private fun prefsList() = getSharedPreferences("eparkir_template_list_$userScopeKey", MODE_PRIVATE)

    private fun muatCustomItemsLokal(): MutableList<ItemTemplateStruk> {
        val hasil = mutableListOf<ItemTemplateStruk>()
        val rawJson = prefsList().getString("items_$userScopeKey", "[]").orEmpty()
        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val jenis = TemplateStrukKeluar.fromKode(obj.optString("jenisKode"))
                hasil.add(
                    ItemTemplateStruk(
                        id = id,
                        namaTemplate = obj.optString("namaTemplate").ifBlank { jenis.labelTampilan },
                        jenisTemplate = jenis,
                        judul = obj.optString("judul"),
                        labelLokasi = obj.optString("labelLokasi"),
                        subJudulDokumen = obj.optString("subJudulDokumen"),
                        alamatGedung = obj.optString("alamatGedung"),
                        kodeGate = obj.optString("kodeGate").ifBlank { jenis.kodeGateDefault },
                        labelTiket = obj.optString("labelTiket").ifBlank { jenis.labelTiketDefault },
                        prefixTiket = templateStore.normalisasiPrefixTiket(
                            obj.optString("prefixTiket"),
                            jenis.prefixTiketDefault
                        ),
                        modeGenerateTiket = templateStore.normalisasiModeTiket(
                            obj.optString("modeGenerateTiket").ifBlank { jenis.modeTiketDefault }
                        ),
                        catatanTambahan = obj.optString("catatanTambahan"),
                        fotoGedungBase64 = obj.optString("fotoGedungBase64"),
                        footer = obj.optString("footer"),
                        isDefaultItem = obj.optBoolean("isDefaultItem", false),
                        rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                        rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLabelLokasi")),
                        rataSubJudul = PerataanTeksStruk.fromKode(obj.optString("rataSubJudul", PerataanTeksStruk.CENTER.kode)),
                        rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat"))
                    )
                )
            }
        } catch (_: Exception) {
        }
        return hasil
    }

    private fun simpanCustomItemsLokal(items: List<ItemTemplateStruk>) {
        val arr = JSONArray()
        for (item in items) {
            arr.put(JSONObject().apply {
                put("id", item.id)
                put("namaTemplate", item.namaTemplate)
                put("jenisKode", item.jenisTemplate.kode)
                put("judul", item.judul)
                put("labelLokasi", item.labelLokasi)
                put("subJudulDokumen", item.subJudulDokumen)
                put("alamatGedung", item.alamatGedung)
                put("kodeGate", item.kodeGate)
                put("labelTiket", item.labelTiket)
                put("prefixTiket", item.prefixTiket)
                put("modeGenerateTiket", item.modeGenerateTiket)
                put("catatanTambahan", item.catatanTambahan)
                put("fotoGedungBase64", item.fotoGedungBase64)
                put("footer", item.footer)
                put("rataJudul", item.rataJudul.kode)
                put("rataLabelLokasi", item.rataLabelLokasi.kode)
                put("rataSubJudul", item.rataSubJudul.kode)
                put("rataAlamat", item.rataAlamat.kode)
                put("isDefaultItem", item.isDefaultItem)
            })
        }
        prefsList().edit().putString("items_$userScopeKey", arr.toString()).apply()
    }

    private fun simpanPerubahanTemplate() {
        val custom = ambilCustomDariForm()
        val namaTemplate = etNamaTemplate.text.toString().trim()
            .ifBlank { custom.judul.ifBlank { templateAktif.labelTampilan } }
        val nowMillis = System.currentTimeMillis()

        val isBawaan = itemIdEdit == null || itemIdEdit?.startsWith("bawaan_") == true
        val targetId = if (isBawaan) "override_${templateAktif.kode}" else itemIdEdit!!

        val itemBaru = ItemTemplateStruk(
            id = targetId,
            namaTemplate = namaTemplate,
            jenisTemplate = templateAktif,
            judul = custom.judul,
            labelLokasi = custom.labelLokasi,
            subJudulDokumen = custom.subJudulDokumen,
            alamatGedung = custom.alamatGedung,
            kodeGate = custom.kodeGate,
            labelTiket = custom.labelTiket,
            prefixTiket = custom.prefixTiket,
            modeGenerateTiket = custom.modeGenerateTiket,
            catatanTambahan = custom.catatanTambahan,
            fotoGedungBase64 = custom.fotoGedungBase64,
            footer = custom.footer,
            isDefaultItem = templateStore.ambilTemplateAktif() == templateAktif,
            rataJudul = custom.rataJudul,
            rataLabelLokasi = custom.rataLabelLokasi,
            rataSubJudul = custom.rataSubJudul,
            rataAlamat = custom.rataAlamat
        )

        val daftarCustom = muatCustomItemsLokal().toMutableList()
        val idxExisting = daftarCustom.indexOfFirst { it.id == targetId }
        if (idxExisting >= 0) daftarCustom[idxExisting] = itemBaru else daftarCustom.add(itemBaru)
        simpanCustomItemsLokal(daftarCustom)

        templateStore.simpanCustomTemplate(custom)
        TemplateDbSyncClient.upsertItem(userScopeKey, custom.labelLokasi, itemBaru, nowMillis)

        if (templateStore.ambilTemplateAktif() == templateAktif) {
            TemplateDbSyncClient.upsertActive(userScopeKey, custom.labelLokasi, custom, nowMillis)
        }

        Toast.makeText(this, "Template tersimpan", Toast.LENGTH_SHORT).show()
        finish()
    }
}
