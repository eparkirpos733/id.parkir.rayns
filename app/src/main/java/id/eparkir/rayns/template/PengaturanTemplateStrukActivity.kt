package id.eparkir.rayns.template

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.google.android.material.card.MaterialCardView
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.tabs.TabLayout
import com.google.android.material.textfield.TextInputLayout
import id.eparkir.rayns.BaseActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.R
import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.printer.PrinterManager
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.storage.FotoType
import org.json.JSONArray
import org.json.JSONObject
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class PengaturanTemplateStrukActivity : BaseActivity() {

    private data class ProfilKolomTemplate(
        val deskripsiMode: String,
        val hintJudul: String = "Judul bagian atas struk",
        val hintGate: String = "Mis. GATE-MOTOR / PINTU-MASUK-MOTOR",
        val hintLabelTiket: String = "Mis. ID Tiket / No. Resi / No. Karcis",
        val hintFooter: String = "Pesan penutup di bagian bawah struk"
    )

    private lateinit var templateStore: TemplateStrukStore

    private lateinit var etNamaTemplate: EditText
    private lateinit var etJudulTemplate: EditText
    private lateinit var etSubHeaderTemplate: EditText
    private lateinit var etLabelLokasiTemplate: EditText
    private lateinit var etSubJudulTemplate: EditText
    private lateinit var etAlamatGedungTemplate: EditText
    private lateinit var etKodeGateTemplate: EditText
    private lateinit var etGateKeluarTemplate: EditText
    private lateinit var etPlatNomorSampel: EditText
    private lateinit var etLabelTiketTemplate: EditText
    private lateinit var etPrefixTiketTemplate: EditText
    private lateinit var etFontHeader: EditText
    private lateinit var etFontBody: EditText
    private lateinit var etFooterTemplate: EditText

    private var etFontJudul: EditText? = null
    private var swTebalJudul: SwitchMaterial? = null
    private var etFontSubHeader: EditText? = null
    private var swTebalSubHeader: SwitchMaterial? = null
    private var etFontLokasi: EditText? = null
    private var swTebalLokasi: SwitchMaterial? = null
    private var etFontAlamat: EditText? = null
    private var swTebalAlamat: SwitchMaterial? = null
    private var etFontSubJudul: EditText? = null
    private var swTebalSubJudul: SwitchMaterial? = null

    private lateinit var etTglMasuk: EditText
    private lateinit var etBlnMasuk: EditText
    private lateinit var etThnMasuk: EditText
    private lateinit var etJamMasuk: EditText
    private lateinit var etMenitMasuk: EditText
    private lateinit var etDetikMasuk: EditText

    private lateinit var etTglKeluar: EditText
    private lateinit var etBlnKeluar: EditText
    private lateinit var etThnKeluar: EditText
    private lateinit var etJamKeluar: EditText
    private lateinit var etMenitKeluar: EditText
    private lateinit var etDetikKeluar: EditText

    private lateinit var actvLebarKertas: AutoCompleteTextView
    private lateinit var etJumlahCopy: EditText
    private lateinit var etFeedLines: EditText
    private lateinit var etKarakterGaris: EditText
    private lateinit var etSpasiFooter: EditText
    private lateinit var etSpasiBaris: EditText

    private lateinit var swTampilkanJudul: SwitchMaterial
    private lateinit var swTampilkanSubHeader: SwitchMaterial
    private lateinit var swTampilkanLokasi: SwitchMaterial
    private lateinit var swTampilkanAlamat: SwitchMaterial
    private lateinit var swTampilkanSubJudul: SwitchMaterial
    private lateinit var swTampilkanTiket: SwitchMaterial
    private lateinit var swTampilkanGateInOut: SwitchMaterial
    private lateinit var swTampilkanOperator: SwitchMaterial
    private lateinit var swTampilkanPlatNomor: SwitchMaterial
    private lateinit var swTampilkanDurasi: SwitchMaterial
    private lateinit var swTampilkanBiayaParkir: SwitchMaterial
    private lateinit var swTampilkanDenda: SwitchMaterial
    private lateinit var swTampilkanInfoKartu: SwitchMaterial
    private lateinit var swTampilkanFooter: SwitchMaterial

    // Kontrol tambahan superset 25 template (opsional bila XML belum punya ID-nya)
    private var swModeRingkas: SwitchMaterial? = null
    private var swTampilkanNomorTiketAsal: SwitchMaterial? = null
    private var swTampilkanShift: SwitchMaterial? = null
    private var etLabelShift: EditText? = null
    private var etShiftKasirSampel: EditText? = null
    private var swTampilkanJenisKendaraan: SwitchMaterial? = null
    private var swTampilkanRincianTarif: SwitchMaterial? = null
    private var swTampilkanDiskon: SwitchMaterial? = null
    private var swTampilkanPajakNominal: SwitchMaterial? = null
    private var swTampilkanCatatanPajak: SwitchMaterial? = null
    private var swTampilkanStatusLunas: SwitchMaterial? = null
    private var swDendaHanyaJikaAda: SwitchMaterial? = null
    private var swTampilkanAlasanKoreksi: SwitchMaterial? = null
    private var etAlasanKoreksiSampel: EditText? = null
    private var swTampilkanSelisihBayar: SwitchMaterial? = null
    private var swTampilkanDisclaimer: SwitchMaterial? = null
    private var etTeksDisclaimer: EditText? = null
    private var actvRataDisclaimer: AutoCompleteTextView? = null
    private var swTampilkanNominalBayar: SwitchMaterial? = null
    private var swTampilkanKembalian: SwitchMaterial? = null
    private var swTampilkanSaldoTerpakai: SwitchMaterial? = null
    private var swTampilkanJenisKartu: SwitchMaterial? = null
    private var swTampilkanReferensiQris: SwitchMaterial? = null
    private var swAutoCut: SwitchMaterial? = null
    private var swBukaCashDrawer: SwitchMaterial? = null
    private var etJedaAntarCopyMs: EditText? = null
    private var swCetakArsipKasir: SwitchMaterial? = null
    private var swTampilkanBarcode: SwitchMaterial? = null
    private var swTampilkanQr: SwitchMaterial? = null

    private var cardRincianTunai: MaterialCardView? = null
    private var cardRincianQris: MaterialCardView? = null
    private var cardRincianUangElektronik: MaterialCardView? = null

    private lateinit var swTampilkanMetodeTunai: SwitchMaterial
    private lateinit var swTampilkanMetodeQris: SwitchMaterial
    private lateinit var swTampilkanMetodeUangElektronik: SwitchMaterial
    private lateinit var etLabelMetodeTunai: EditText
    private lateinit var etLabelMetodeQris: EditText
    private lateinit var etLabelMetodeUangElektronik: EditText
    private var etUangTunaiSampel: EditText? = null
    private var tvKembalianTunaiSampel: TextView? = null
    private var etNamaMerchantQris: EditText? = null
    private var etRefQrisSampel: EditText? = null
    private var etJenisKartuSampel: EditText? = null
    private lateinit var etNomorKartuDefault: EditText
    private lateinit var etSaldoAwalDefault: EditText
    private var etNominalTerpotongSampel: EditText? = null
    private var tvSisaSaldoSampel: TextView? = null

    private lateinit var etNamaOperator: EditText
    private lateinit var etLabelMasuk: EditText
    private lateinit var etLabelKeluar: EditText
    private lateinit var etLabelGateMasuk: EditText
    private lateinit var etLabelGateKeluar: EditText
    private lateinit var etLabelOperator: EditText
    private lateinit var etLabelPlatNomor: EditText
    private lateinit var etLabelDurasi: EditText
    private lateinit var etLabelBiayaParkir: EditText
    private lateinit var etLabelDenda: EditText
    private lateinit var etCatatanDenda: EditText

    private lateinit var swTampilkanLogo: SwitchMaterial
    private lateinit var swTebalHeader: SwitchMaterial
    private lateinit var swTebalBody: SwitchMaterial
    private lateinit var swTampilkanGaris: SwitchMaterial
    private var swGarisSetelahLokasi: SwitchMaterial? = null
    private var swGarisSetelahDurasi: SwitchMaterial? = null

    private lateinit var actvPilihTemplate: AutoCompleteTextView
    private lateinit var actvRataJudul: AutoCompleteTextView
    private lateinit var actvRataSubHeader: AutoCompleteTextView
    private lateinit var actvRataLabelLokasi: AutoCompleteTextView
    private lateinit var actvRataSubJudul: AutoCompleteTextView
    private lateinit var actvRataAlamat: AutoCompleteTextView
    private var actvRataFooter: AutoCompleteTextView? = null
    private lateinit var actvModeTiketTemplate: AutoCompleteTextView

    private lateinit var tvStatusFotoGedung: TextView
    private lateinit var ivPreviewFotoGedung: ImageView
    private lateinit var ivPreviewStrukGedung: ImageView
    private lateinit var tvPreviewTemplate: TextView

    private lateinit var userScopeKey: String
    private var itemIdEdit: String? = null
    private var alamatGedungEdit: String = ""
    private var fotoGedungBase64Edit: String = ""
    private var fotoGedungUrlEdit: String = ""
    private var fotoGedungFileIdEdit: String = ""
    private var pendingLogoBitmap: Bitmap? = null
    private var hapusFotoGedungFlag: Boolean = false
    private var templateAktif: TemplateStrukKeluar = TemplateStrukKeluar.entries.first()
    private var extraAktif: ExtraTemplateConfig = ExtraTemplateConfig()

    private var rataJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataSubHeader: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataLabelLokasi: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataSubJudul: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var rataAlamat: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataDisclaimer: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var modeTiketAktif: String = TemplateStrukKeluar.entries.first().modeTiketDefault

    private var sedangMengisiForm: Boolean = false
    private var sedangTestPrint: Boolean = false
    private var sedangMenyimpan: Boolean = false
    private var tabAktifIndex: Int = 0
    private val formatter = StrukKeluarFormatter()
    private val rupiahFmt = NumberFormat.getNumberInstance(Locale("in", "ID"))
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val opsiPerataan by lazy { PerataanTeksStruk.entries }
    private val opsiPerataanLabels by lazy { opsiPerataan.map { it.label } }
    private val opsiModeTiket by lazy { listOf("ALFANUMERIK", "ANGKA") }
    private val opsiLebarKertas by lazy { listOf("58", "80") }

    private val pilihFotoLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            val sample = if (maxSide > 1280) {
                var s = 1
                while (maxSide / s > 1280) s *= 2
                s
            } else 1
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            if (bitmap != null) {
                pendingLogoBitmap?.takeIf { !it.isRecycled && it !== bitmap }?.recycle()
                pendingLogoBitmap = bitmap
                hapusFotoGedungFlag = false
                fotoGedungUrlEdit = ""
                fotoGedungFileIdEdit = ""
                fotoGedungBase64Edit = templateStore.encodeFotoGedungToBase64(bitmap)
                perbaruiPreviewFotoGedung()
                perbaruiPreview(ambilCustomDariForm())
            } else {
                Toast.makeText(this, "Gagal membaca gambar", Toast.LENGTH_SHORT).show()
            }
        } catch (_: Exception) {
            Toast.makeText(this, "Gagal memuat foto gedung", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pengaturan_template_struk)

        terapkanInsets()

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
        setupTabEditor()
        bacaIntentAwal()
        terapkanVisibilitasKolom(templateAktif)
        setupDropdowns()
        pasangWatcherPreview()
        perbaruiPreviewFotoGedung()
        perbaruiPreview(ambilCustomDariForm())

        findViewById<Button>(R.id.btnPilihFotoGedung).setOnClickListener {
            pilihFotoLauncher.launch("image/*")
        }

        findViewById<Button>(R.id.btnHapusFotoGedung).setOnClickListener {
            pendingLogoBitmap?.takeIf { !it.isRecycled }?.recycle()
            pendingLogoBitmap = null
            fotoGedungBase64Edit = ""
            fotoGedungUrlEdit = ""
            fotoGedungFileIdEdit = ""
            hapusFotoGedungFlag = true
            perbaruiPreviewFotoGedung()
            perbaruiPreview(ambilCustomDariForm())
        }

        findViewById<View>(R.id.btnSetWaktuSekarangPreview)?.setOnClickListener {
            isiWaktuPreviewSekarang()
        }

        findViewById<Button>(R.id.btnResetTemplate).setOnClickListener {
            resetFormKeDefaultTemplate()
        }

        findViewById<Button>(R.id.btnSimpanTemplate).setOnClickListener {
            simpanPerubahanTemplate()
        }

        findViewById<View>(R.id.btnTestPrintPreview)?.setOnClickListener {
            cetakTestPreview()
        }
    }

    override fun onDestroy() {
        pendingLogoBitmap?.takeIf { !it.isRecycled }?.recycle()
        pendingLogoBitmap = null
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun setupTabEditor() {
        val tabLayout = findViewById<TabLayout>(R.id.tabLayoutTemplate) ?: return
        val tabIcons = listOf(
            android.R.drawable.ic_menu_myplaces,
            android.R.drawable.ic_menu_gallery,
            android.R.drawable.ic_menu_manage,
            android.R.drawable.ic_menu_sort_by_size,
            android.R.drawable.ic_menu_view
        )
        val tabLabels = listOf("Identitas", "Logo", "Tampilan", "Kolom", "Preview")

        tabLayout.tabMode = TabLayout.MODE_FIXED
        tabLayout.tabGravity = TabLayout.GRAVITY_FILL
        tabLayout.isInlineLabel = false

        tabIcons.forEachIndexed { index, iconRes ->
            tabLayout.getTabAt(index)?.apply {
                setIcon(iconRes)
                if (index < tabLabels.size) text = tabLabels[index]
            }
        }
        tabLayout.tabIconTint = android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_selected), intArrayOf()),
            intArrayOf(Color.parseColor("#38BDF8"), Color.parseColor("#94A3B8"))
        )

        val density = resources.displayMetrics.density
        val padH = (2 * density).toInt()
        val iconSize = (18 * density).toInt()
        val strip = tabLayout.getChildAt(0) as? ViewGroup
        if (strip != null) {
            for (i in 0 until strip.childCount) {
                val tabView = strip.getChildAt(i) ?: continue
                tabView.minimumWidth = 0
                tabView.setPadding(padH, tabView.paddingTop, padH, tabView.paddingBottom)
                if (tabView is ViewGroup) {
                    for (j in 0 until tabView.childCount) {
                        val child = tabView.getChildAt(j)
                        when (child) {
                            is TextView -> {
                                child.maxLines = 1
                                child.ellipsize = TextUtils.TruncateAt.END
                                child.textSize = 10f
                            }
                            is ImageView -> {
                                child.layoutParams = child.layoutParams.apply {
                                    width = iconSize
                                    height = iconSize
                                }
                            }
                        }
                    }
                }
            }
        }

        tampilkanTabEditor(tabAktifIndex)
        tabLayout.addOnTabSelectedListener(object : TabLayout.OnTabSelectedListener {
            override fun onTabSelected(tab: TabLayout.Tab) = tampilkanTabEditor(tab.position)
            override fun onTabUnselected(tab: TabLayout.Tab) = Unit
            override fun onTabReselected(tab: TabLayout.Tab) = Unit
        })
    }

    private fun tampilkanTabEditor(index: Int) {
        tabAktifIndex = index.coerceIn(0, 4)
        val panels = listOf(
            findViewById<View>(R.id.tabIdentitasGate),
            findViewById<View>(R.id.tabTiketLogo),
            findViewById<View>(R.id.tabTampilanFont),
            findViewById<View>(R.id.tabKolomBayar),
            findViewById<View>(R.id.tabPreviewCetak)
        )
        panels.forEachIndexed { i, v -> v?.isVisible = (i == tabAktifIndex) }
        findViewById<View>(R.id.scrollPengaturanTemplate)?.scrollTo(0, 0)
        if (tabAktifIndex == 4) {
            perbaruiPreviewFotoGedung()
            perbaruiPreview(ambilCustomDariForm())
        }
    }

    private fun findOptionalEditText(vararg names: String): EditText? {
        for (name in names) {
            val id = resources.getIdentifier(name, "id", packageName)
            if (id != 0) {
                val view = findViewById<View?>(id)
                if (view is EditText) return view
            }
        }
        return null
    }

    private fun findOptionalSwitch(vararg names: String): SwitchMaterial? {
        for (name in names) {
            val id = resources.getIdentifier(name, "id", packageName)
            if (id != 0) {
                val view = findViewById<View?>(id)
                if (view is SwitchMaterial) return view
            }
        }
        return null
    }

    private fun findOptionalTextView(vararg names: String): TextView? {
        for (name in names) {
            val id = resources.getIdentifier(name, "id", packageName)
            if (id != 0) {
                val view = findViewById<View?>(id)
                if (view is TextView) return view
            }
        }
        return null
    }

    private fun findOptionalCard(vararg names: String): MaterialCardView? {
        for (name in names) {
            val id = resources.getIdentifier(name, "id", packageName)
            if (id != 0) {
                val view = findViewById<View?>(id)
                if (view is MaterialCardView) return view
            }
        }
        return null
    }

    private fun findOptionalAutoComplete(vararg names: String): AutoCompleteTextView? {
        for (name in names) {
            val id = resources.getIdentifier(name, "id", packageName)
            if (id != 0) {
                val view = findViewById<View?>(id)
                if (view is AutoCompleteTextView) return view
            }
        }
        return null
    }

    private fun terapkanInsets() {
        val bottomBar = findViewById<View>(R.id.barAksiTemplate) ?: return
        val baseLeft = bottomBar.paddingLeft
        val baseRight = bottomBar.paddingRight
        val baseBottom = bottomBar.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomBar) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(
                left = baseLeft + nav.left,
                right = baseRight + nav.right,
                bottom = baseBottom + nav.bottom
            )
            insets
        }
    }

    private fun bindViews() {
        etNamaTemplate = findViewById(R.id.etNamaTemplate)
        etJudulTemplate = findViewById(R.id.etJudulTemplate)
        etSubHeaderTemplate = findViewById(R.id.etSubHeaderTemplate)
        etLabelLokasiTemplate = findViewById(R.id.etLabelLokasiTemplate)
        etSubJudulTemplate = findViewById(R.id.etSubJudulTemplate)
        etAlamatGedungTemplate = findViewById(R.id.etAlamatGedungTemplate)
        etKodeGateTemplate = findViewById(R.id.etKodeGateTemplate)
        etGateKeluarTemplate = findViewById(R.id.etGateKeluarTemplate)
        etPlatNomorSampel = findViewById(R.id.etPlatNomorSampel)
        etLabelTiketTemplate = findViewById(R.id.etLabelTiketTemplate)
        etPrefixTiketTemplate = findViewById(R.id.etPrefixTiketTemplate)
        etFontHeader = findViewById(R.id.etFontHeader)
        etFontBody = findViewById(R.id.etFontBody)
        etFooterTemplate = findViewById(R.id.etFooterTemplate)

        etFontJudul = findOptionalEditText("etFontJudul")
        swTebalJudul = findOptionalSwitch("swTebalJudul")
        etFontSubHeader = findOptionalEditText("etFontSubHeader")
        swTebalSubHeader = findOptionalSwitch("swTebalSubHeader")
        etFontLokasi = findOptionalEditText("etFontLokasi")
        swTebalLokasi = findOptionalSwitch("swTebalLokasi")
        etFontAlamat = findOptionalEditText("etFontAlamat")
        swTebalAlamat = findOptionalSwitch("swTebalAlamat")
        etFontSubJudul = findOptionalEditText("etFontSubJudul")
        swTebalSubJudul = findOptionalSwitch("swTebalSubJudul")

        etTglMasuk = findViewById(R.id.etTglMasuk)
        etBlnMasuk = findViewById(R.id.etBlnMasuk)
        etThnMasuk = findViewById(R.id.etThnMasuk)
        etJamMasuk = findViewById(R.id.etJamMasuk)
        etMenitMasuk = findViewById(R.id.etMenitMasuk)
        etDetikMasuk = findViewById(R.id.etDetikMasuk)

        etTglKeluar = findViewById(R.id.etTglKeluar)
        etBlnKeluar = findViewById(R.id.etBlnKeluar)
        etThnKeluar = findViewById(R.id.etThnKeluar)
        etJamKeluar = findViewById(R.id.etJamKeluar)
        etMenitKeluar = findViewById(R.id.etMenitKeluar)
        etDetikKeluar = findViewById(R.id.etDetikKeluar)

        actvLebarKertas = findViewById(R.id.actvLebarKertas)
        etJumlahCopy = findViewById(R.id.etJumlahCopy)
        etFeedLines = findViewById(R.id.etFeedLines)
        etKarakterGaris = findViewById(R.id.etKarakterGaris)
        etSpasiFooter = findViewById(R.id.etSpasiFooter)
        etSpasiBaris = findViewById(R.id.etSpasiBaris)

        swTampilkanJudul = findViewById(R.id.swTampilkanJudul)
        swTampilkanSubHeader = findViewById(R.id.swTampilkanSubHeader)
        swTampilkanLokasi = findViewById(R.id.swTampilkanLokasi)
        swTampilkanAlamat = findViewById(R.id.swTampilkanAlamat)
        swTampilkanSubJudul = findViewById(R.id.swTampilkanSubJudul)
        swTampilkanTiket = findViewById(R.id.swTampilkanTiket)
        swTampilkanGateInOut = findViewById(R.id.swTampilkanGateInOut)
        swTampilkanOperator = findViewById(R.id.swTampilkanOperator)
        swTampilkanPlatNomor = findViewById(R.id.swTampilkanPlatNomor)
        swTampilkanDurasi = findViewById(R.id.swTampilkanDurasi)
        swTampilkanBiayaParkir = findViewById(R.id.swTampilkanBiayaParkir)
        swTampilkanDenda = findViewById(R.id.swTampilkanDenda)
        swTampilkanInfoKartu = findViewById(R.id.swTampilkanInfoKartu)
        swTampilkanFooter = findViewById(R.id.swTampilkanFooter)

        swModeRingkas = findOptionalSwitch("swModeRingkas")
        swTampilkanNomorTiketAsal = findOptionalSwitch("swTampilkanNomorTiketAsal")
        swTampilkanShift = findOptionalSwitch("swTampilkanShift")
        etLabelShift = findOptionalEditText("etLabelShift")
        etShiftKasirSampel = findOptionalEditText("etShiftKasirSampel")
        swTampilkanJenisKendaraan = findOptionalSwitch("swTampilkanJenisKendaraan")
        swTampilkanRincianTarif = findOptionalSwitch("swTampilkanRincianTarif")
        swTampilkanDiskon = findOptionalSwitch("swTampilkanDiskon")
        swTampilkanPajakNominal = findOptionalSwitch("swTampilkanPajakNominal")
        swTampilkanCatatanPajak = findOptionalSwitch("swTampilkanCatatanPajak")
        swTampilkanStatusLunas = findOptionalSwitch("swTampilkanStatusLunas")
        swDendaHanyaJikaAda = findOptionalSwitch("swDendaHanyaJikaAda")
        swTampilkanAlasanKoreksi = findOptionalSwitch("swTampilkanAlasanKoreksi")
        etAlasanKoreksiSampel = findOptionalEditText("etAlasanKoreksiSampel")
        swTampilkanSelisihBayar = findOptionalSwitch("swTampilkanSelisihBayar")
        swTampilkanDisclaimer = findOptionalSwitch("swTampilkanDisclaimer")
        etTeksDisclaimer = findOptionalEditText("etTeksDisclaimer")
        actvRataDisclaimer = findOptionalAutoComplete("actvRataDisclaimer")
        swTampilkanNominalBayar = findOptionalSwitch("swTampilkanNominalBayar")
        swTampilkanKembalian = findOptionalSwitch("swTampilkanKembalian")
        swTampilkanSaldoTerpakai = findOptionalSwitch("swTampilkanSaldoTerpakai")
        swTampilkanJenisKartu = findOptionalSwitch("swTampilkanJenisKartu")
        swTampilkanReferensiQris = findOptionalSwitch("swTampilkanReferensiQris")
        swAutoCut = findOptionalSwitch("swAutoCut")
        swBukaCashDrawer = findOptionalSwitch("swBukaCashDrawer")
        etJedaAntarCopyMs = findOptionalEditText("etJedaAntarCopyMs")
        swCetakArsipKasir = findOptionalSwitch("swCetakArsipKasir")
        swTampilkanBarcode = findOptionalSwitch("swTampilkanBarcode")
        swTampilkanQr = findOptionalSwitch("swTampilkanQr")

        cardRincianTunai = findOptionalCard("cardRincianTunai")
        cardRincianQris = findOptionalCard("cardRincianQris")
        cardRincianUangElektronik = findOptionalCard("cardRincianUangElektronik")

        swTampilkanMetodeTunai = findViewById(R.id.swTampilkanMetodeTunai)
        swTampilkanMetodeQris = findViewById(R.id.swTampilkanMetodeQris)
        swTampilkanMetodeUangElektronik = findViewById(R.id.swTampilkanMetodeUangElektronik)
        etLabelMetodeTunai = findViewById(R.id.etLabelMetodeTunai)
        etLabelMetodeQris = findViewById(R.id.etLabelMetodeQris)
        etLabelMetodeUangElektronik = findViewById(R.id.etLabelMetodeUangElektronik)
        etUangTunaiSampel = findOptionalEditText("etUangTunaiSampel")
        tvKembalianTunaiSampel = findOptionalTextView("tvKembalianTunaiSampel")
        etNamaMerchantQris = findOptionalEditText("etNamaMerchantQris", "etMerchantQris", "etQrisMerchant")
        etRefQrisSampel = findOptionalEditText("etRefQrisSampel", "etNoReferensiQris", "etReferensiQris")
        etJenisKartuSampel = findOptionalEditText("etJenisKartuSampel")
        etNomorKartuDefault = findViewById(R.id.etNomorKartuDefault)
        etSaldoAwalDefault = findViewById(R.id.etSaldoAwalDefault)
        etNominalTerpotongSampel = findOptionalEditText("etNominalTerpotongSampel")
        tvSisaSaldoSampel = findOptionalTextView("tvSisaSaldoSampel")

        etNamaOperator = findViewById(R.id.etNamaOperator)
        etLabelMasuk = findViewById(R.id.etLabelMasuk)
        etLabelKeluar = findViewById(R.id.etLabelKeluar)
        etLabelGateMasuk = findViewById(R.id.etLabelGateMasuk)
        etLabelGateKeluar = findViewById(R.id.etLabelGateKeluar)
        etLabelOperator = findViewById(R.id.etLabelOperator)
        etLabelPlatNomor = findViewById(R.id.etLabelPlatNomor)
        etLabelDurasi = findViewById(R.id.etLabelDurasi)
        etLabelBiayaParkir = findViewById(R.id.etLabelBiayaParkir)
        etLabelDenda = findViewById(R.id.etLabelDenda)
        etCatatanDenda = findViewById(R.id.etCatatanDenda)

        swTampilkanLogo = findViewById(R.id.swTampilkanLogo)
        swTebalHeader = findViewById(R.id.swTebalHeader)
        swTebalBody = findViewById(R.id.swTebalBody)
        swTampilkanGaris = findViewById(R.id.swTampilkanGaris)
        swGarisSetelahLokasi = findOptionalSwitch("swGarisSetelahLokasi")
        swGarisSetelahDurasi = findOptionalSwitch("swGarisSetelahDurasi")

        actvPilihTemplate = findViewById(R.id.actvPilihTemplate)
        actvRataJudul = findViewById(R.id.actvRataJudul)
        actvRataSubHeader = findViewById(R.id.actvRataSubHeader)
        actvRataLabelLokasi = findViewById(R.id.actvRataLabelLokasi)
        actvRataSubJudul = findViewById(R.id.actvRataSubJudul)
        actvRataAlamat = findViewById(R.id.actvRataAlamat)
        actvRataFooter = findOptionalAutoComplete("actvRataFooter", "actvPerataanFooter")
        actvModeTiketTemplate = findViewById(R.id.actvModeTiketTemplate)

        tvStatusFotoGedung = findViewById(R.id.tvStatusFotoGedung)
        ivPreviewFotoGedung = findViewById(R.id.ivPreviewFotoGedung)
        ivPreviewStrukGedung = findViewById(R.id.ivPreviewStrukGedung)
        tvPreviewTemplate = findViewById(R.id.tvPreviewTemplate)
    }

    private fun sinkronVisibilitasKontenMetode() {
        val tunaiAktif = swTampilkanMetodeTunai.isChecked
        val qrisAktif = swTampilkanMetodeQris.isChecked
        val emoneyAktif = swTampilkanMetodeUangElektronik.isChecked

        cardRincianTunai?.isVisible = true
        cardRincianQris?.isVisible = true
        cardRincianUangElektronik?.isVisible = true

        listOfNotNull(
            etLabelMetodeTunai.parent?.parent as? View,
            etUangTunaiSampel?.parent?.parent as? View,
            tvKembalianTunaiSampel
        ).forEach { it.isVisible = tunaiAktif }

        listOfNotNull(
            etLabelMetodeQris.parent?.parent as? View,
            etNamaMerchantQris?.parent?.parent as? View,
            etRefQrisSampel?.parent?.parent as? View
        ).forEach { it.isVisible = qrisAktif }

        listOfNotNull(
            etLabelMetodeUangElektronik.parent?.parent as? View,
            etJenisKartuSampel?.parent?.parent as? View,
            etNomorKartuDefault.parent?.parent as? View,
            etSaldoAwalDefault.parent?.parent as? View,
            etNominalTerpotongSampel?.parent?.parent as? View,
            tvSisaSaldoSampel
        ).forEach { it.isVisible = emoneyAktif }
    }

    private fun kunciWaktuPreview(idOrKode: String) = "waktu_preview_$idOrKode"

    private fun simpanWaktuPreview(idOrKode: String) {
        if (idOrKode.isBlank()) return
        val data = listOf(
            etTglMasuk.text.toString(), etBlnMasuk.text.toString(), etThnMasuk.text.toString(),
            etJamMasuk.text.toString(), etMenitMasuk.text.toString(), etDetikMasuk.text.toString(),
            etTglKeluar.text.toString(), etBlnKeluar.text.toString(), etThnKeluar.text.toString(),
            etJamKeluar.text.toString(), etMenitKeluar.text.toString(), etDetikKeluar.text.toString()
        ).joinToString("|")
        prefsList().edit().putString(kunciWaktuPreview(idOrKode), data).apply()
    }

    private fun muatWaktuPreview(vararg keys: String): Boolean {
        val raw = keys.firstNotNullOfOrNull { k ->
            if (k.isBlank()) null else prefsList().getString(kunciWaktuPreview(k), null)
        } ?: return false
        val parts = raw.split("|")
        if (parts.size != 12) return false
        etTglMasuk.setText(parts[0]); etBlnMasuk.setText(parts[1]); etThnMasuk.setText(parts[2])
        etJamMasuk.setText(parts[3]); etMenitMasuk.setText(parts[4]); etDetikMasuk.setText(parts[5])
        etTglKeluar.setText(parts[6]); etBlnKeluar.setText(parts[7]); etThnKeluar.setText(parts[8])
        etJamKeluar.setText(parts[9]); etMenitKeluar.setText(parts[10]); etDetikKeluar.setText(parts[11])
        return true
    }

    private fun isiWaktuPreviewSekarang(cal: Calendar = Calendar.getInstance()) {
        val prev = sedangMengisiForm
        sedangMengisiForm = true

        val tgl = String.format(Locale.ROOT, "%02d", cal.get(Calendar.DAY_OF_MONTH))
        val bln = String.format(Locale.ROOT, "%02d", cal.get(Calendar.MONTH) + 1)
        val thn = String.format(Locale.ROOT, "%04d", cal.get(Calendar.YEAR))
        val jam = String.format(Locale.ROOT, "%02d", cal.get(Calendar.HOUR_OF_DAY))
        val mnt = String.format(Locale.ROOT, "%02d", cal.get(Calendar.MINUTE))
        val dtk = String.format(Locale.ROOT, "%02d", cal.get(Calendar.SECOND))

        etTglMasuk.setText(tgl); etBlnMasuk.setText(bln); etThnMasuk.setText(thn)
        etJamMasuk.setText(jam); etMenitMasuk.setText(mnt); etDetikMasuk.setText(dtk)

        etTglKeluar.setText(tgl); etBlnKeluar.setText(bln); etThnKeluar.setText(thn)
        etJamKeluar.setText(jam); etMenitKeluar.setText(mnt); etDetikKeluar.setText(dtk)

        sedangMengisiForm = prev
        perbaruiPreview(ambilCustomDariForm())
    }

    private fun rakitTanggalWaktu(
        etTgl: EditText,
        etBln: EditText,
        etThn: EditText,
        etJam: EditText,
        etMenit: EditText,
        etDetik: EditText,
        fallbackCal: Calendar
    ): String {
        val tgl = (etTgl.text?.toString()?.trim()?.toIntOrNull() ?: fallbackCal.get(Calendar.DAY_OF_MONTH)).coerceIn(1, 31)
        val bln = (etBln.text?.toString()?.trim()?.toIntOrNull() ?: (fallbackCal.get(Calendar.MONTH) + 1)).coerceIn(1, 12)
        val thn = (etThn.text?.toString()?.trim()?.toIntOrNull() ?: fallbackCal.get(Calendar.YEAR)).coerceIn(1970, 2999)
        val jam = (etJam.text?.toString()?.trim()?.toIntOrNull() ?: fallbackCal.get(Calendar.HOUR_OF_DAY)).coerceIn(0, 23)
        val mnt = (etMenit.text?.toString()?.trim()?.toIntOrNull() ?: fallbackCal.get(Calendar.MINUTE)).coerceIn(0, 59)
        val dtk = (etDetik.text?.toString()?.trim()?.toIntOrNull() ?: fallbackCal.get(Calendar.SECOND)).coerceIn(0, 59)
        return String.format(Locale.ROOT, "%02d/%02d/%04d %02d:%02d:%02d", tgl, bln, thn, jam, mnt, dtk)
    }

    private fun isiFormExtra(extra: ExtraTemplateConfig) {
        etSubHeaderTemplate.setText(extra.subHeader)
        rataSubHeader = extra.rataSubHeader
        rataFooter = extra.rataFooter
        rataDisclaimer = extra.rataDisclaimer
        actvRataSubHeader.setText(rataSubHeader.label, false)
        actvRataFooter?.setText(rataFooter.label, false)
        actvRataDisclaimer?.setText(rataDisclaimer.label, false)

        val baseFontHeader = templateStore.normalisasiFontSize(etFontHeader.text?.toString()?.toIntOrNull() ?: 16, 16)
        val baseFontBody = templateStore.normalisasiFontSize(etFontBody.text?.toString()?.toIntOrNull() ?: 12, 12)
        val baseBoldHeader = swTebalHeader.isChecked
        val baseBoldBody = swTebalBody.isChecked

        etFontJudul?.setText((extra.fontJudul ?: baseFontHeader).toString())
        swTebalJudul?.isChecked = extra.tebalJudul ?: baseBoldHeader

        etFontSubHeader?.setText((extra.fontSubHeader ?: ((baseFontHeader + baseFontBody) / 2)).toString())
        swTebalSubHeader?.isChecked = extra.tebalSubHeader ?: baseBoldHeader

        etFontLokasi?.setText((extra.fontLokasi ?: ((baseFontHeader + baseFontBody) / 2)).toString())
        swTebalLokasi?.isChecked = extra.tebalLokasi ?: baseBoldHeader

        etFontAlamat?.setText((extra.fontAlamat ?: baseFontBody).toString())
        swTebalAlamat?.isChecked = extra.tebalAlamat ?: baseBoldBody

        etFontSubJudul?.setText((extra.fontSubJudul ?: baseFontBody).toString())
        swTebalSubJudul?.isChecked = extra.tebalSubJudul ?: true

        actvLebarKertas.setText(if (extra.lebarKertasMm == 80) "80" else "58", false)
        etJumlahCopy.setText(extra.jumlahCopy.coerceIn(1, 5).toString())
        etFeedLines.setText(extra.feedLines.coerceIn(0, 10).toString())
        etKarakterGaris.setText(extra.karakterGaris.ifBlank { "-" })
        swGarisSetelahLokasi?.isChecked = extra.garisSetelahLokasi
        swGarisSetelahDurasi?.isChecked = extra.garisSetelahDurasi
        etSpasiFooter.setText(extra.spasiFooter.coerceIn(1, 5).toString())
        etSpasiBaris.setText(extra.spasiBaris.coerceIn(1, 3).toString())

        swModeRingkas?.isChecked = extra.modeRingkas
        swTampilkanJudul.isChecked = extra.tampilkanJudul
        swTampilkanSubHeader.isChecked = extra.tampilkanSubHeader
        swTampilkanLokasi.isChecked = extra.tampilkanLokasi
        swTampilkanAlamat.isChecked = extra.tampilkanAlamat
        swTampilkanSubJudul.isChecked = extra.tampilkanSubJudul
        swTampilkanTiket.isChecked = extra.tampilkanTiket
        swTampilkanNomorTiketAsal?.isChecked = extra.tampilkanNomorTiketAsal
        swTampilkanGateInOut.isChecked = extra.tampilkanGateInOut
        swTampilkanOperator.isChecked = extra.tampilkanOperator
        swTampilkanShift?.isChecked = extra.tampilkanShift
        etLabelShift?.setText(extra.labelShift)
        swTampilkanJenisKendaraan?.isChecked = extra.tampilkanJenisKendaraan
        swTampilkanPlatNomor.isChecked = extra.tampilkanPlatNomor
        swTampilkanDurasi.isChecked = extra.tampilkanDurasi
        swTampilkanRincianTarif?.isChecked = extra.tampilkanRincianTarif
        swTampilkanDiskon?.isChecked = extra.tampilkanDiskon
        swTampilkanPajakNominal?.isChecked = extra.tampilkanPajakNominal
        swTampilkanCatatanPajak?.isChecked = extra.tampilkanCatatanPajak
        swTampilkanStatusLunas?.isChecked = extra.tampilkanStatusLunas
        swTampilkanBiayaParkir.isChecked = extra.tampilkanBiayaParkir
        swTampilkanDenda.isChecked = extra.tampilkanDenda
        swDendaHanyaJikaAda?.isChecked = extra.dendaHanyaJikaAda
        swTampilkanAlasanKoreksi?.isChecked = extra.tampilkanAlasanKoreksi
        swTampilkanSelisihBayar?.isChecked = extra.tampilkanSelisihBayar
        swTampilkanNominalBayar?.isChecked = extra.tampilkanNominalBayar
        swTampilkanKembalian?.isChecked = extra.tampilkanKembalian
        swTampilkanSaldoTerpakai?.isChecked = extra.tampilkanSaldoTerpakai
        swTampilkanJenisKartu?.isChecked = extra.tampilkanJenisKartu
        swTampilkanReferensiQris?.isChecked = extra.tampilkanReferensiQris
        swTampilkanInfoKartu.isChecked = extra.tampilkanInfoKartu
        swTampilkanDisclaimer?.isChecked = extra.tampilkanDisclaimer
        etTeksDisclaimer?.setText(extra.teksDisclaimer)
        swTampilkanFooter.isChecked = extra.tampilkanFooter

        swAutoCut?.isChecked = extra.autoCut
        swBukaCashDrawer?.isChecked = extra.bukaCashDrawer
        etJedaAntarCopyMs?.setText(extra.jedaAntarCopyMs.toString())
        swCetakArsipKasir?.isChecked = extra.cetakArsipKasir
        swTampilkanBarcode?.isChecked = extra.tampilkanBarcode
        swTampilkanQr?.isChecked = extra.tampilkanQr

        swTampilkanMetodeTunai.isChecked = extra.tampilkanMetodeTunai
        swTampilkanMetodeQris.isChecked = extra.tampilkanMetodeQris
        swTampilkanMetodeUangElektronik.isChecked = extra.tampilkanMetodeUangElektronik
        etLabelMetodeTunai.setText(extra.labelMetodeTunai)
        etLabelMetodeQris.setText(extra.labelMetodeQris)
        etLabelMetodeUangElektronik.setText(extra.labelMetodeUangElektronik)

        etUangTunaiSampel?.setText("")
        etNamaMerchantQris?.setText("")
        etRefQrisSampel?.setText("")
        etJenisKartuSampel?.setText("")
        etNomorKartuDefault.setText(extra.nomorKartuDefault)
        etSaldoAwalDefault.setText(if (extra.saldoAwalDefault > 0L) extra.saldoAwalDefault.toString() else "")
        etNominalTerpotongSampel?.setText("")

        etNamaOperator.setText(extra.namaOperatorDefault)
        etLabelMasuk.setText(extra.labelMasuk)
        etLabelKeluar.setText(extra.labelKeluar)
        etLabelGateMasuk.setText(extra.labelGateMasuk)
        etLabelGateKeluar.setText(extra.labelGateKeluar)
        etLabelOperator.setText(extra.labelOperator)
        etLabelPlatNomor.setText(extra.labelPlatNomor)
        etLabelDurasi.setText(extra.labelDurasi)
        etLabelBiayaParkir.setText(extra.labelBiayaParkir)
        etLabelDenda.setText(extra.labelDenda)
        etCatatanDenda.setText(extra.catatanDenda)

        sinkronVisibilitasKontenMetode()
    }

    private fun muatRataFooterTersimpan(idOrKode: String): PerataanTeksStruk? {
        val raw = prefsList().getString("rata_footer_$idOrKode", null) ?: return null
        return PerataanTeksStruk.fromKode(raw)
    }

    private fun simpanRataFooterTersimpan(idOrKode: String, rata: PerataanTeksStruk) {
        prefsList().edit().putString("rata_footer_$idOrKode", rata.kode).apply()
    }

    private fun rakitSampelDanBaris(custom: CustomTemplateStruk): Pair<DataStrukKeluar, List<PrinterManager.BarisCetakEscPos>> {
        val nowCal = Calendar.getInstance()
        val waktuMasukStr = rakitTanggalWaktu(
            etTglMasuk, etBlnMasuk, etThnMasuk, etJamMasuk, etMenitMasuk, etDetikMasuk, nowCal
        )
        val waktuKeluarStr = rakitTanggalWaktu(
            etTglKeluar, etBlnKeluar, etThnKeluar, etJamKeluar, etMenitKeluar, etDetikKeluar, nowCal
        )

        val (durasiTeks, biayaSampel) = hitungDurasiDanBiayaPreview(waktuMasukStr, waktuKeluarStr, custom.extra)
        val dendaSampel = if (custom.extra.tampilkanDenda) 5000L else 0L
        val tarifDasarSampel = if (custom.extra.tampilkanRincianTarif) 3000L else 0L
        val tarifProgresifSampel = if (custom.extra.tampilkanRincianTarif) (biayaSampel - tarifDasarSampel).coerceAtLeast(0L) else 0L
        val diskonSampel = if (custom.extra.tampilkanDiskon) 0L else 0L
        val pajakSampel = if (custom.extra.tampilkanPajakNominal) (biayaSampel / 10L) else 0L
        val totalSampel = (biayaSampel + dendaSampel + pajakSampel - diskonSampel).coerceAtLeast(0L)

        val uangTunaiInput = etUangTunaiSampel?.text?.toString()?.trim()?.toLongOrNull()
        val uangDiterimaSampel: Long? = if (uangTunaiInput != null && uangTunaiInput > 0L) uangTunaiInput else null
        val kembalianSampel = if (uangDiterimaSampel != null) {
            (uangDiterimaSampel - totalSampel).coerceAtLeast(0L)
        } else {
            0L
        }
        tvKembalianTunaiSampel?.text = if (uangDiterimaSampel != null) {
            "Kembalian Sampel: Rp ${rupiahFmt.format(kembalianSampel)}"
        } else {
            "Kembalian Sampel: -"
        }

        val saldoAwalInput = etSaldoAwalDefault.text?.toString()?.trim()?.toLongOrNull()
        val saldoAwalSampel = (saldoAwalInput ?: custom.extra.saldoAwalDefault).coerceAtLeast(0L)
        val terpotongInput = etNominalTerpotongSampel?.text?.toString()?.trim()?.toLongOrNull() ?: 0L
        val adaPotongan = terpotongInput > 0L
        val saldoTerpakaiSampel = if (adaPotongan) terpotongInput else totalSampel
        val sisaSaldoSampel = if (adaPotongan) {
            (saldoAwalSampel - terpotongInput).coerceAtLeast(0L)
        } else {
            (saldoAwalSampel - totalSampel).coerceAtLeast(0L)
        }
        tvSisaSaldoSampel?.text = if (saldoAwalSampel > 0L || adaPotongan) {
            "Sisa Saldo Kartu Sampel: Rp ${rupiahFmt.format(sisaSaldoSampel)}"
        } else {
            "Sisa Saldo Kartu Sampel: -"
        }

        val metodeDefaultSync = templateStore.ambilMetodeDefaultTersinkron(userKey = userScopeKey)
        val metodeAktif = when {
            metodeDefaultSync == MetodePembayaranKeluar.TUNAI && custom.extra.tampilkanMetodeTunai -> MetodePembayaranKeluar.TUNAI
            metodeDefaultSync == MetodePembayaranKeluar.QRIS && custom.extra.tampilkanMetodeQris -> MetodePembayaranKeluar.QRIS
            metodeDefaultSync == MetodePembayaranKeluar.UANG_ELEKTRONIK && custom.extra.tampilkanMetodeUangElektronik -> MetodePembayaranKeluar.UANG_ELEKTRONIK
            custom.extra.tampilkanMetodeTunai -> MetodePembayaranKeluar.TUNAI
            custom.extra.tampilkanMetodeQris -> MetodePembayaranKeluar.QRIS
            custom.extra.tampilkanMetodeUangElektronik -> MetodePembayaranKeluar.UANG_ELEKTRONIK
            else -> MetodePembayaranKeluar.TUNAI
        }

        val merchantQrisSampel = etNamaMerchantQris?.text?.toString()?.trim().orEmpty()
        val refQrisSampel = etRefQrisSampel?.text?.toString()?.trim().orEmpty()
        val jenisKartu = etJenisKartuSampel?.text?.toString()?.trim().orEmpty()
        val nomorKartuEfektif = buildString {
            if (jenisKartu.isNotBlank()) append("$jenisKartu ")
            if (custom.extra.nomorKartuDefault.isNotBlank()) append(custom.extra.nomorKartuDefault)
        }.trim()

        val pembayaranSampel = when (metodeAktif) {
            MetodePembayaranKeluar.UANG_ELEKTRONIK -> DetailPembayaranKeluar(
                metode = MetodePembayaranKeluar.UANG_ELEKTRONIK,
                nomorKartu = nomorKartuEfektif,
                saldoAwal = saldoAwalSampel,
                saldoTersisa = sisaSaldoSampel,
                saldoTersisaDieditManual = adaPotongan
            )
            MetodePembayaranKeluar.QRIS -> DetailPembayaranKeluar(
                metode = MetodePembayaranKeluar.QRIS,
                nomorReferensiQris = refQrisSampel,
                namaMerchantQris = merchantQrisSampel,
                qrisTersedia = merchantQrisSampel.isNotBlank() || refQrisSampel.isNotBlank()
            )
            MetodePembayaranKeluar.TUNAI -> DetailPembayaranKeluar(
                metode = MetodePembayaranKeluar.TUNAI,
                tagihanParkir = totalSampel,
                uangDiterima = uangDiterimaSampel,
                kembalian = kembalianSampel
            )
        }

        val contohKode = if (custom.modeGenerateTiket == "ANGKA") "${custom.prefixTiket}000123" else "${custom.prefixTiket}A1B2C3"
        val gateMasuk = custom.kodeGate.ifBlank { "GATE-01" }.take(12).trim()
        val gateKeluar = custom.extra.gateKeluarDefault.ifBlank { "GATE-OUT" }.take(12).trim()
        val platSampel = etPlatNomorSampel.text?.toString()?.trim()?.uppercase(Locale.ROOT).orEmpty().ifBlank { "B 1234 XYZ" }
        val lebarChars = if (custom.extra.lebarKertasMm == 80) 48 else 32
        val labelPlat = custom.extra.labelPlatNomor.trim().ifBlank { "No. Polisi" }
        val shiftSampel = etShiftKasirSampel?.text?.toString()?.trim().orEmpty().ifBlank {
            if (custom.extra.tampilkanShift) "Shift 1" else ""
        }
        val alasanKoreksiSampel = etAlasanKoreksiSampel?.text?.toString()?.trim().orEmpty().ifBlank {
            if (custom.extra.tampilkanAlasanKoreksi) "Tiket hilang / koreksi manual" else ""
        }

        val sampel = DataStrukKeluar(
            namaLokasi = custom.labelLokasi,
            alamatLokasi = custom.alamatGedung,
            kodeGate = gateMasuk,
            gateKeluar = gateKeluar,
            namaOperator = custom.extra.namaOperatorDefault.ifBlank {
                if (custom.extra.tampilkanOperator) "Kasir" else ""
            },
            shiftKasir = shiftSampel,
            labelTiket = custom.labelTiket,
            kodeTiket = contohKode,
            nomorTiketAsal = if (custom.extra.tampilkanNomorTiketAsal) "${custom.prefixTiket}OLD-001" else "",
            labelPlatNomor = labelPlat,
            platNomor = if (custom.extra.tampilkanPlatNomor) platSampel else "",
            jenisKendaraan = if (custom.extra.tampilkanJenisKendaraan) "MOTOR" else "",
            waktuMasuk = waktuMasukStr,
            waktuKeluar = waktuKeluarStr,
            durasiTeks = if (custom.extra.tampilkanDurasi) durasiTeks else "",
            tarifDasar = tarifDasarSampel,
            tarifProgresif = tarifProgresifSampel,
            diskon = diskonSampel,
            biayaParkir = biayaSampel,
            biayaDenda = dendaSampel,
            pajakNominal = pajakSampel,
            catatanPajak = if (custom.extra.tampilkanCatatanPajak) "Termasuk pajak daerah" else "",
            statusLunas = true,
            alasanKoreksi = alasanKoreksiSampel,
            selisihBayar = if (custom.extra.tampilkanSelisihBayar) dendaSampel else 0L,
            nomorKartu = custom.extra.nomorKartuDefault,
            jenisKartu = jenisKartu,
            saldoAwal = saldoAwalSampel,
            saldoTerpakai = saldoTerpakaiSampel,
            sisaSaldo = sisaSaldoSampel,
            referensiQris = refQrisSampel,
            lebarKarakter = lebarChars,
            pembayaran = pembayaranSampel
        )

        val barisBold = formatter.formatDenganGaya(custom, sampel, rataFooter = custom.extra.rataFooter)
            .map { PrinterManager.BarisCetakEscPos(it.teks, it.bold) }
        return sampel to barisBold
    }

    private fun cetakTestPreview() {
        if (sedangTestPrint || ioExecutor.isShutdown) return
        val custom = ambilCustomDariForm()
        val (_, barisBold) = rakitSampelDanBaris(custom)
        if (barisBold.isEmpty()) {
            Toast.makeText(this, "Preview struk masih kosong", Toast.LENGTH_SHORT).show()
            return
        }
        val logoBitmap = if (custom.tampilkanLogo) {
            pendingLogoBitmap
                ?: templateStore.decodeFotoGedungBitmap(fotoGedungBase64Edit)
                ?: templateStore.cacheLogoFile(itemIdEdit ?: "override_${templateAktif.kode}")
                    .takeIf { it.exists() }
                    ?.let { BitmapFactory.decodeFile(it.absolutePath) }
        } else {
            null
        }

        sedangTestPrint = true
        val btnTest = findViewById<View>(R.id.btnTestPrintPreview)
        btnTest?.isEnabled = false
        Toast.makeText(this, "Mengirim test print ke printer...", Toast.LENGTH_SHORT).show()

        ioExecutor.execute {
            val copies = custom.extra.jumlahCopy.coerceIn(1, 5)
            val delayMs = custom.extra.jedaAntarCopyMs.coerceIn(0, 3000).toLong()
            var hasil = ""
            for (i in 1..copies) {
                hasil = kirimKePrinterThermal(barisBold, logoBitmap, custom.extra.lebarKertasMm)
                if (!hasil.startsWith("Test print", ignoreCase = true)) break
                if (i < copies && delayMs > 0L) Thread.sleep(delayMs)
            }
            runOnUiThread {
                sedangTestPrint = false
                btnTest?.isEnabled = true
                if (isFinishing || isDestroyed) return@runOnUiThread
                Toast.makeText(this, hasil, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun kirimKePrinterThermal(
        barisBold: List<PrinterManager.BarisCetakEscPos>,
        logoBitmap: Bitmap?,
        lebarTemplateMm: Int
    ): String {
        val manager = PrinterManager(this)
        return try {
            val cfg = PrinterConfigStore(this).muat()
            val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: lebarTemplateMm
            val isBt = cfg.metodeKoneksi.contains("bluetooth", ignoreCase = true) ||
                cfg.metodeKoneksi.equals("BT", ignoreCase = true)

            val latch = CountDownLatch(1)
            var hasilPesan = "Timeout menunggu respon printer"

            if (isBt) {
                val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
                manager.cetakBarisViaBluetooth(
                    barisList = barisBold,
                    logoBitmap = logoBitmap,
                    namaPerangkatTujuan = target,
                    lebarKertasMm = lebarMm,
                    onSukses = { nama ->
                        hasilPesan = "Test print BT berhasil: $nama"
                        latch.countDown()
                    },
                    onGagal = { err ->
                        hasilPesan = "Gagal test print BT: $err"
                        latch.countDown()
                    }
                )
            } else {
                manager.cetakBarisViaUsb(
                    barisList = barisBold,
                    logoBitmap = logoBitmap,
                    namaPrinterDefault = cfg.namaPrinter.ifBlank { "USB Printer" },
                    lebarKertasMm = lebarMm,
                    mintaIzinUsbOtomatis = true,
                    onSukses = { nama ->
                        hasilPesan = "Test print USB berhasil: $nama"
                        latch.countDown()
                    },
                    onGagal = { err ->
                        hasilPesan = "Gagal test print USB: $err"
                        latch.countDown()
                    }
                )
            }

            latch.await(15, TimeUnit.SECONDS)
            hasilPesan
        } catch (e: Exception) {
            "Gagal test print: ${e.message ?: "error"}"
        } finally {
            manager.tutupExecutor()
        }
    }

    private fun profilUntukTemplate(template: TemplateStrukKeluar): ProfilKolomTemplate = when (template) {
        TemplateStrukKeluar.MALL_MODE_1 -> ProfilKolomTemplate(
            deskripsiMode = "Semua kolom terbuka • Mall 1: sub-header, label masuk/keluar, gate in/out, metode pembayaran.",
            hintLabelTiket = "Mis. ID Tiket"
        )
        TemplateStrukKeluar.MALL_MODE_2 -> ProfilKolomTemplate(
            deskripsiMode = "Semua kolom terbuka • Mall 2: nomor nota, label masuk/keluar, metode pembayaran.",
            hintLabelTiket = "Mis. No. Nota"
        )
        TemplateStrukKeluar.MALL_MODE_4 -> ProfilKolomTemplate(
            deskripsiMode = "Semua kolom terbuka • Mall 4: ticket no, pos keluar, kendaraan, dan metode pembayaran.",
            hintLabelTiket = "Mis. Ticket No"
        )
        TemplateStrukKeluar.UNIVERSITAS,
        TemplateStrukKeluar.KAMPUS_SEKOLAH,
        TemplateStrukKeluar.RUMAH_SAKIT_KLINIK -> ProfilKolomTemplate(
            deskripsiMode = "Semua kolom terbuka • Institusi: identitas unit, denda/tarif, dan imbauan.",
            hintFooter = "Pesan imbauan area (mis. Hati-hati di jalan)"
        )
        TemplateStrukKeluar.KOREKSI_DENDA_TIKET -> ProfilKolomTemplate(
            deskripsiMode = "Semua kolom terbuka • Koreksi/Denda: rekap biaya parkir, denda/koreksi, dan catatan.",
            hintFooter = "Catatan verifikasi koreksi / denda"
        )
        else -> ProfilKolomTemplate(
            deskripsiMode = "Semua kolom terbuka • Mode ${template.labelTampilan} aktif (semua switch & label tersedia)."
        )
    }

    private fun terapkanVisibilitasKolom(template: TemplateStrukKeluar) {
        val profil = profilUntukTemplate(template)

        findViewById<TextView>(R.id.tvDeskripsiModeTemplate)?.text = profil.deskripsiMode
        findViewById<View>(R.id.groupFieldLabelLokasi)?.visibility = View.VISIBLE
        findViewById<View>(R.id.groupFieldAlamat)?.visibility = View.VISIBLE
        findViewById<View>(R.id.groupFieldSubJudul)?.visibility = View.VISIBLE
        findViewById<View>(R.id.groupFieldGate)?.visibility = View.VISIBLE
        findViewById<View>(R.id.groupPrefixModeTiket)?.visibility = View.VISIBLE
        swTampilkanGaris.visibility = View.VISIBLE
        findViewById<View>(R.id.groupBlokFotoGedung)?.visibility = View.VISIBLE
        findViewById<View>(R.id.groupFormFooter)?.visibility = View.VISIBLE
        findViewById<View>(R.id.groupFormExtraTemplate)?.visibility = View.VISIBLE

        (etJudulTemplate.parent?.parent as? TextInputLayout)?.hint = profil.hintJudul
        (etKodeGateTemplate.parent?.parent as? TextInputLayout)?.hint = profil.hintGate
        (etLabelTiketTemplate.parent?.parent as? TextInputLayout)?.hint = profil.hintLabelTiket
        (etFooterTemplate.parent?.parent as? TextInputLayout)?.hint = profil.hintFooter
    }

    private fun bacaIntentAwal() {
        sedangMengisiForm = true
        itemIdEdit = intent.getStringExtra("TEMPLATE_ITEM_ID")?.trim()?.ifBlank { null }
        val jenisKode = intent.getStringExtra("JENIS_TEMPLATE_KODE")
        templateAktif = if (!jenisKode.isNullOrBlank()) {
            TemplateStrukKeluar.fromKode(jenisKode)
        } else {
            templateStore.ambilTemplateAktif(userScopeKey)
        }

        val itemTersimpan = cariItemTersimpan(itemIdEdit, templateAktif)
        val customAwal = templateStore.ambilCustomTemplate(templateAktif, userScopeKey)

        val extraIntentJson = intent.getStringExtra("EXTRA_TEMPLATE_JSON").orEmpty()
        extraAktif = when {
            extraIntentJson.isNotBlank() -> ExtraTemplateConfig.fromJson(extraIntentJson)
            itemTersimpan != null -> itemTersimpan.extra
            itemIdEdit != null -> templateStore.ambilExtraTemplate(itemIdEdit!!, userScopeKey)
            else -> customAwal.extra
        }

        val namaAwal = itemTersimpan?.namaTemplate
            ?: intent.getStringExtra("NAMA_TEMPLATE").orEmpty().ifBlank { templateAktif.labelTampilan }
        val judulAwal = itemTersimpan?.judul ?: intent.getStringExtra("JUDUL_TEMPLATE") ?: customAwal.judul
        val labelLokasiAwal = itemTersimpan?.labelLokasi ?: intent.getStringExtra("LABEL_LOKASI_TEMPLATE") ?: customAwal.labelLokasi
        val subJudulAwal = itemTersimpan?.subJudulDokumen ?: intent.getStringExtra("SUB_JUDUL_TEMPLATE") ?: customAwal.subJudulDokumen
        alamatGedungEdit = itemTersimpan?.alamatGedung ?: intent.getStringExtra("ALAMAT_GEDUNG_TEMPLATE") ?: customAwal.alamatGedung
        fotoGedungBase64Edit = itemTersimpan?.fotoGedungBase64 ?: intent.getStringExtra("FOTO_GEDUNG_B64_TEMPLATE") ?: customAwal.fotoGedungBase64
        fotoGedungUrlEdit = itemTersimpan?.fotoGedungUrl ?: intent.getStringExtra("FOTO_GEDUNG_URL_TEMPLATE") ?: customAwal.fotoGedungUrl
        fotoGedungFileIdEdit = itemTersimpan?.fotoGedungFileId ?: intent.getStringExtra("FOTO_GEDUNG_FILE_ID_TEMPLATE") ?: customAwal.fotoGedungFileId

        val fontHeader = itemTersimpan?.ukuranFontHeader
            ?: intent.getIntExtra("FONT_HEADER_TEMPLATE", customAwal.ukuranFontHeader)
        val fontBody = itemTersimpan?.ukuranFontBody
            ?: intent.getIntExtra("FONT_BODY_TEMPLATE", customAwal.ukuranFontBody)
        val showLogo = itemTersimpan?.tampilkanLogo
            ?: intent.getBooleanExtra("TAMPILKAN_LOGO_TEMPLATE", customAwal.tampilkanLogo)
        val boldHeader = itemTersimpan?.tebalHeader
            ?: intent.getBooleanExtra("TEBAL_HEADER_TEMPLATE", customAwal.tebalHeader)
        val boldBody = itemTersimpan?.tebalBody
            ?: intent.getBooleanExtra("TEBAL_BODY_TEMPLATE", customAwal.tebalBody)
        val showLine = itemTersimpan?.tampilkanGaris
            ?: intent.getBooleanExtra("TAMPILKAN_GARIS_TEMPLATE", customAwal.tampilkanGaris)

        val kodeGateAwal = itemTersimpan?.kodeGate ?: intent.getStringExtra("KODE_GATE_TEMPLATE") ?: customAwal.kodeGate
        val gateKeluarAwal = extraAktif.gateKeluarDefault.ifBlank {
            if (kodeGateAwal.equals("GATE-01", ignoreCase = true)) "GATE-02" else "GATE-OUT"
        }
        val labelTiketAwal = itemTersimpan?.labelTiket ?: intent.getStringExtra("LABEL_TIKET_TEMPLATE") ?: customAwal.labelTiket
        val prefixTiketAwal = templateStore.normalisasiPrefixTiket(
            itemTersimpan?.prefixTiket ?: intent.getStringExtra("PREFIX_TIKET_TEMPLATE") ?: customAwal.prefixTiket,
            templateAktif.prefixTiketDefault
        )
        val modeTiketAwal = templateStore.normalisasiModeTiket(
            (itemTersimpan?.modeGenerateTiket ?: intent.getStringExtra("MODE_TIKET_TEMPLATE") ?: customAwal.modeGenerateTiket)
                .ifBlank { templateAktif.modeTiketDefault }
        )
        val footerAwal = itemTersimpan?.footer ?: intent.getStringExtra("FOOTER_TEMPLATE") ?: customAwal.footer

        rataJudul = itemTersimpan?.rataJudul ?: PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_JUDUL_TEMPLATE") ?: customAwal.rataJudul.kode)
        rataLabelLokasi = itemTersimpan?.rataLabelLokasi ?: PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_LABEL_LOKASI_TEMPLATE") ?: customAwal.rataLabelLokasi.kode)
        rataSubJudul = itemTersimpan?.rataSubJudul ?: PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_SUB_JUDUL_TEMPLATE") ?: customAwal.rataSubJudul.kode)
        rataAlamat = itemTersimpan?.rataAlamat ?: PerataanTeksStruk.fromKode(intent.getStringExtra("RATA_ALAMAT_TEMPLATE") ?: customAwal.rataAlamat.kode)
        rataFooter = intent.getStringExtra("RATA_FOOTER_TEMPLATE")?.let { PerataanTeksStruk.fromKode(it) }
            ?: extraAktif.rataFooter.takeIf { it != PerataanTeksStruk.CENTER }
            ?: itemIdEdit?.let { muatRataFooterTersimpan(it) }
            ?: muatRataFooterTersimpan("override_${templateAktif.kode}")
            ?: muatRataFooterTersimpan(templateAktif.kode)
            ?: extraAktif.rataFooter
        rataDisclaimer = extraAktif.rataDisclaimer
        extraAktif = extraAktif.copy(rataFooter = rataFooter)
        modeTiketAktif = modeTiketAwal

        etNamaTemplate.setText(namaAwal)
        etJudulTemplate.setText(judulAwal)
        etLabelLokasiTemplate.setText(labelLokasiAwal)
        etSubJudulTemplate.setText(subJudulAwal)
        etAlamatGedungTemplate.setText(alamatGedungEdit)
        etKodeGateTemplate.setText(kodeGateAwal)
        etGateKeluarTemplate.setText(gateKeluarAwal)
        etPlatNomorSampel.setText("B 1234 XYZ")
        etLabelTiketTemplate.setText(labelTiketAwal)
        etPrefixTiketTemplate.setText(prefixTiketAwal)
        etFontHeader.setText(templateStore.normalisasiFontSize(fontHeader, 16).toString())
        etFontBody.setText(templateStore.normalisasiFontSize(fontBody, 12).toString())
        etFooterTemplate.setText(footerAwal)

        swTampilkanLogo.isChecked = showLogo
        swTebalHeader.isChecked = boldHeader
        swTebalBody.isChecked = boldBody
        swTampilkanGaris.isChecked = showLine

        isiFormExtra(extraAktif)

        val dimuat = muatWaktuPreview(
            itemIdEdit ?: "",
            "override_${templateAktif.kode}",
            templateAktif.kode
        )
        if (!dimuat) {
            isiWaktuPreviewSekarang()
        }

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
        return daftar.firstOrNull { it.id == "override_${jenis.kode}" }
    }

    private fun setupDropdowns() {
        pasangDropdownAutoComplete(
            view = actvPilihTemplate,
            labels = TemplateStrukKeluar.entries.map { it.labelTampilan },
            initialText = templateAktif.labelTampilan,
            minWidthDp = 240
        ) { position, text ->
            val dipilih = TemplateStrukKeluar.entries.getOrNull(position)
                ?: TemplateStrukKeluar.entries.firstOrNull {
                    it.labelTampilan.equals(text, ignoreCase = true) || it.kode.equals(text, ignoreCase = true)
                }
                ?: templateAktif
            templateAktif = dipilih
            terapkanVisibilitasKolom(dipilih)
            if (!sedangMengisiForm) {
                val itemOverride = cariItemTersimpan(null, dipilih)
                val custom = templateStore.ambilCustomTemplate(dipilih, userScopeKey)
                val extraDasar = itemOverride?.extra ?: custom.extra
                val rataFooterDasar = extraDasar.rataFooter.takeIf { it != PerataanTeksStruk.CENTER }
                    ?: muatRataFooterTersimpan("override_${dipilih.kode}")
                    ?: muatRataFooterTersimpan(dipilih.kode)
                    ?: extraDasar.rataFooter
                extraAktif = extraDasar.copy(rataFooter = rataFooterDasar)

                sedangMengisiForm = true
                etNamaTemplate.setText(itemOverride?.namaTemplate ?: dipilih.labelTampilan)
                etJudulTemplate.setText(itemOverride?.judul ?: custom.judul)
                etLabelLokasiTemplate.setText(itemOverride?.labelLokasi ?: custom.labelLokasi)
                etSubJudulTemplate.setText(itemOverride?.subJudulDokumen ?: custom.subJudulDokumen)
                alamatGedungEdit = itemOverride?.alamatGedung ?: custom.alamatGedung
                etAlamatGedungTemplate.setText(alamatGedungEdit)
                val gateIn = itemOverride?.kodeGate ?: custom.kodeGate
                etKodeGateTemplate.setText(gateIn)
                etGateKeluarTemplate.setText(extraAktif.gateKeluarDefault.ifBlank { "GATE-OUT" })
                etLabelTiketTemplate.setText(itemOverride?.labelTiket ?: custom.labelTiket)
                etPrefixTiketTemplate.setText(
                    templateStore.normalisasiPrefixTiket(
                        itemOverride?.prefixTiket ?: custom.prefixTiket,
                        dipilih.prefixTiketDefault
                    )
                )
                etFontHeader.setText((itemOverride?.ukuranFontHeader ?: custom.ukuranFontHeader).toString())
                etFontBody.setText((itemOverride?.ukuranFontBody ?: custom.ukuranFontBody).toString())
                etFooterTemplate.setText(itemOverride?.footer ?: custom.footer)
                swTampilkanLogo.isChecked = itemOverride?.tampilkanLogo ?: custom.tampilkanLogo
                swTebalHeader.isChecked = itemOverride?.tebalHeader ?: custom.tebalHeader
                swTebalBody.isChecked = itemOverride?.tebalBody ?: custom.tebalBody
                swTampilkanGaris.isChecked = itemOverride?.tampilkanGaris ?: custom.tampilkanGaris
                fotoGedungBase64Edit = itemOverride?.fotoGedungBase64 ?: custom.fotoGedungBase64
                fotoGedungUrlEdit = itemOverride?.fotoGedungUrl ?: custom.fotoGedungUrl
                fotoGedungFileIdEdit = itemOverride?.fotoGedungFileId ?: custom.fotoGedungFileId
                pendingLogoBitmap?.takeIf { !it.isRecycled }?.recycle()
                pendingLogoBitmap = null
                hapusFotoGedungFlag = false

                rataJudul = itemOverride?.rataJudul ?: custom.rataJudul
                rataLabelLokasi = itemOverride?.rataLabelLokasi ?: custom.rataLabelLokasi
                rataSubJudul = itemOverride?.rataSubJudul ?: custom.rataSubJudul
                rataAlamat = itemOverride?.rataAlamat ?: custom.rataAlamat
                rataFooter = rataFooterDasar
                rataDisclaimer = extraDasar.rataDisclaimer
                modeTiketAktif = templateStore.normalisasiModeTiket(
                    itemOverride?.modeGenerateTiket ?: custom.modeGenerateTiket
                )
                actvRataJudul.setText(rataJudul.label, false)
                actvRataLabelLokasi.setText(rataLabelLokasi.label, false)
                actvRataSubJudul.setText(rataSubJudul.label, false)
                actvRataAlamat.setText(rataAlamat.label, false)
                actvRataFooter?.setText(rataFooter.label, false)
                actvRataDisclaimer?.setText(rataDisclaimer.label, false)
                actvModeTiketTemplate.setText(modeTiketAktif, false)
                isiFormExtra(extraAktif)
                if (!muatWaktuPreview("override_${dipilih.kode}", dipilih.kode)) {
                    isiWaktuPreviewSekarang()
                }
                sedangMengisiForm = false

                perbaruiPreviewFotoGedung()
                perbaruiPreview(ambilCustomDariForm())
            }
        }

        pasangDropdownAutoComplete(actvRataJudul, opsiPerataanLabels, rataJudul.label, 160) { p, t ->
            rataJudul = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.CENTER }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvRataSubHeader, opsiPerataanLabels, rataSubHeader.label, 160) { p, t ->
            rataSubHeader = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.CENTER }
            extraAktif = extraAktif.copy(rataSubHeader = rataSubHeader)
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvRataLabelLokasi, opsiPerataanLabels, rataLabelLokasi.label, 160) { p, t ->
            rataLabelLokasi = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.CENTER }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvRataSubJudul, opsiPerataanLabels, rataSubJudul.label, 160) { p, t ->
            rataSubJudul = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.LEFT }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvRataAlamat, opsiPerataanLabels, rataAlamat.label, 160) { p, t ->
            rataAlamat = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.CENTER }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        actvRataFooter?.let { viewFooter ->
            pasangDropdownAutoComplete(viewFooter, opsiPerataanLabels, rataFooter.label, 160) { p, t ->
                rataFooter = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.CENTER }
                extraAktif = extraAktif.copy(rataFooter = rataFooter)
                if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
            }
        }
        actvRataDisclaimer?.let { viewDisc ->
            pasangDropdownAutoComplete(viewDisc, opsiPerataanLabels, rataDisclaimer.label, 160) { p, t ->
                rataDisclaimer = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.CENTER }
                extraAktif = extraAktif.copy(rataDisclaimer = rataDisclaimer)
                if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
            }
        }
        pasangDropdownAutoComplete(actvModeTiketTemplate, opsiModeTiket, modeTiketAktif, 180) { p, t ->
            modeTiketAktif = templateStore.normalisasiModeTiket(opsiModeTiket.getOrElse(p) { t })
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvLebarKertas, opsiLebarKertas, extraAktif.lebarKertasMm.toString(), 120) { p, t ->
            val lebarMm = (opsiLebarKertas.getOrElse(p) { t }).toIntOrNull()?.let { if (it == 80) 80 else 58 } ?: 58
            extraAktif = extraAktif.copy(lebarKertasMm = lebarMm)
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
    }

    private fun pasangDropdownAutoComplete(
        view: AutoCompleteTextView,
        labels: List<String>,
        initialText: String,
        minWidthDp: Int = 160,
        onSelected: (position: Int, text: String) -> Unit
    ) {
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
        view.setAdapter(adapter)
        val match = labels.firstOrNull { it.equals(initialText, ignoreCase = true) } ?: initialText
        view.setText(match, false)
        view.setOnItemClickListener { _, _, position, _ ->
            onSelected(position, labels.getOrElse(position) { view.text?.toString().orEmpty() })
        }
        val bukaPopup = {
            val minPx = (minWidthDp * resources.displayMetrics.density).toInt()
            val targetWidth = maxOf(view.width, minPx)
            if (targetWidth > 0) view.dropDownWidth = targetWidth
            view.showDropDown()
        }
        view.setOnClickListener { bukaPopup() }
        view.setOnFocusChangeListener { _, hasFocus -> if (hasFocus) bukaPopup() }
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
            etNamaTemplate, etJudulTemplate, etSubHeaderTemplate, etLabelLokasiTemplate, etSubJudulTemplate,
            etKodeGateTemplate, etGateKeluarTemplate, etPlatNomorSampel,
            etLabelTiketTemplate, etPrefixTiketTemplate,
            etFontHeader, etFontBody, etFooterTemplate,
            etTglMasuk, etBlnMasuk, etThnMasuk, etJamMasuk, etMenitMasuk, etDetikMasuk,
            etTglKeluar, etBlnKeluar, etThnKeluar, etJamKeluar, etMenitKeluar, etDetikKeluar,
            etJumlahCopy, etFeedLines, etKarakterGaris, etSpasiFooter, etSpasiBaris,
            etLabelMetodeTunai, etLabelMetodeQris, etLabelMetodeUangElektronik,
            etNomorKartuDefault, etSaldoAwalDefault,
            etNamaOperator, etLabelMasuk, etLabelKeluar, etLabelGateMasuk, etLabelGateKeluar, etLabelOperator,
            etLabelPlatNomor, etLabelDurasi, etLabelBiayaParkir, etLabelDenda, etCatatanDenda
        ).forEach { it.addTextChangedListener(watcherUmum) }

        listOfNotNull(
            etUangTunaiSampel,
            etNamaMerchantQris,
            etRefQrisSampel,
            etJenisKartuSampel,
            etNominalTerpotongSampel,
            etFontJudul,
            etFontSubHeader,
            etFontLokasi,
            etFontAlamat,
            etFontSubJudul,
            etLabelShift,
            etShiftKasirSampel,
            etAlasanKoreksiSampel,
            etTeksDisclaimer,
            etJedaAntarCopyMs
        ).forEach { it.addTextChangedListener(watcherUmum) }

        etAlamatGedungTemplate.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                alamatGedungEdit = etAlamatGedungTemplate.text.toString()
                if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        listOfNotNull(
            swTampilkanLogo,
            swTebalHeader,
            swTebalBody,
            swTampilkanGaris,
            swGarisSetelahLokasi,
            swGarisSetelahDurasi
        ).forEach { sw ->
            sw.setOnCheckedChangeListener { _, _ ->
                if (!sedangMengisiForm) {
                    perbaruiPreviewFotoGedung()
                    perbaruiPreview(ambilCustomDariForm())
                }
            }
        }

        listOfNotNull(
            swTebalJudul,
            swTebalSubHeader,
            swTebalLokasi,
            swTebalAlamat,
            swTebalSubJudul
        ).forEach { sw ->
            sw.setOnCheckedChangeListener { _, _ ->
                if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
            }
        }

        val switchesTambahan = listOfNotNull(
            swModeRingkas,
            swTampilkanNomorTiketAsal,
            swTampilkanShift,
            swTampilkanJenisKendaraan,
            swTampilkanRincianTarif,
            swTampilkanDiskon,
            swTampilkanPajakNominal,
            swTampilkanCatatanPajak,
            swTampilkanStatusLunas,
            swDendaHanyaJikaAda,
            swTampilkanAlasanKoreksi,
            swTampilkanSelisihBayar,
            swTampilkanNominalBayar,
            swTampilkanKembalian,
            swTampilkanSaldoTerpakai,
            swTampilkanJenisKartu,
            swTampilkanReferensiQris,
            swTampilkanDisclaimer,
            swAutoCut,
            swBukaCashDrawer,
            swCetakArsipKasir,
            swTampilkanBarcode,
            swTampilkanQr
        )
        switchesTambahan.forEach { sw ->
            sw.setOnCheckedChangeListener { _, _ ->
                if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
            }
        }

        listOf(
            swTampilkanJudul,
            swTampilkanSubHeader,
            swTampilkanLokasi,
            swTampilkanAlamat,
            swTampilkanSubJudul,
            swTampilkanTiket,
            swTampilkanGateInOut,
            swTampilkanOperator,
            swTampilkanPlatNomor,
            swTampilkanDurasi,
            swTampilkanBiayaParkir,
            swTampilkanDenda,
            swTampilkanInfoKartu,
            swTampilkanFooter,
            swTampilkanMetodeTunai,
            swTampilkanMetodeQris,
            swTampilkanMetodeUangElektronik
        ).forEach { sw ->
            sw.setOnCheckedChangeListener { _, _ ->
                if (!sedangMengisiForm) {
                    sinkronVisibilitasKontenMetode()
                    perbaruiPreview(ambilCustomDariForm())
                }
            }
        }
    }

    private fun resetFormKeDefaultTemplate() {
        templateStore.resetTemplateKeDefault(templateAktif, userScopeKey)
        itemIdEdit?.let { templateStore.hapusExtraTemplate(it, userScopeKey) }
        templateStore.hapusExtraTemplate("override_${templateAktif.kode}", userScopeKey)
        prefsList().edit()
            .remove(kunciWaktuPreview("override_${templateAktif.kode}"))
            .remove(kunciWaktuPreview(templateAktif.kode))
            .remove("rata_footer_override_${templateAktif.kode}")
            .remove("rata_footer_${templateAktif.kode}")
            .apply()
        val daftar = muatCustomItemsLokal().filterNot {
            it.jenisTemplate == templateAktif && (it.id == "override_${templateAktif.kode}" || it.id == "bawaan_${templateAktif.kode}")
        }
        simpanCustomItemsLokal(daftar)

        val def = CustomTemplateStruk.dariDefault(templateAktif)
        extraAktif = ExtraTemplateConfig(
            tampilkanDenda = templateAktif.tampilkanDenda,
            modeRingkas = templateAktif.ringkas
        )
        sedangMengisiForm = true
        etNamaTemplate.setText(templateAktif.labelTampilan)
        etJudulTemplate.setText(def.judul)
        etLabelLokasiTemplate.setText(def.labelLokasi)
        etSubJudulTemplate.setText("")
        alamatGedungEdit = ""
        etAlamatGedungTemplate.setText("")
        etKodeGateTemplate.setText(def.kodeGate)
        etGateKeluarTemplate.setText("GATE-OUT")
        etPlatNomorSampel.setText("B 1234 XYZ")
        etLabelTiketTemplate.setText(def.labelTiket)
        etPrefixTiketTemplate.setText(def.prefixTiket)
        etFontHeader.setText(def.ukuranFontHeader.toString())
        etFontBody.setText(def.ukuranFontBody.toString())
        etFooterTemplate.setText(def.footer)
        swTampilkanLogo.isChecked = def.tampilkanLogo
        swTebalHeader.isChecked = def.tebalHeader
        swTebalBody.isChecked = def.tebalBody
        swTampilkanGaris.isChecked = def.tampilkanGaris
        fotoGedungBase64Edit = ""
        fotoGedungUrlEdit = ""
        fotoGedungFileIdEdit = ""
        pendingLogoBitmap?.takeIf { !it.isRecycled }?.recycle()
        pendingLogoBitmap = null
        hapusFotoGedungFlag = true

        rataJudul = PerataanTeksStruk.CENTER
        rataLabelLokasi = PerataanTeksStruk.CENTER
        rataSubJudul = PerataanTeksStruk.LEFT
        rataAlamat = PerataanTeksStruk.CENTER
        rataFooter = PerataanTeksStruk.CENTER
        rataDisclaimer = PerataanTeksStruk.CENTER
        modeTiketAktif = templateStore.normalisasiModeTiket(def.modeGenerateTiket)
        actvPilihTemplate.setText(templateAktif.labelTampilan, false)
        actvRataJudul.setText(rataJudul.label, false)
        actvRataLabelLokasi.setText(rataLabelLokasi.label, false)
        actvRataSubJudul.setText(rataSubJudul.label, false)
        actvRataAlamat.setText(rataAlamat.label, false)
        actvRataFooter?.setText(rataFooter.label, false)
        actvRataDisclaimer?.setText(rataDisclaimer.label, false)
        actvModeTiketTemplate.setText(modeTiketAktif, false)
        isiFormExtra(extraAktif)
        sedangMengisiForm = false

        isiWaktuPreviewSekarang()
        terapkanVisibilitasKolom(templateAktif)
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

        val fontHeader = templateStore.normalisasiFontSize(etFontHeader.text.toString().toIntOrNull() ?: 16, 16)
        val fontBody = templateStore.normalisasiFontSize(etFontBody.text.toString().toIntOrNull() ?: 12, 12)
        val boldHeader = swTebalHeader.isChecked
        val boldBody = swTebalBody.isChecked

        val lebarMm = actvLebarKertas.text?.toString()?.toIntOrNull()?.let { if (it == 80) 80 else 58 }
            ?: extraAktif.lebarKertasMm
        val copyCount = (etJumlahCopy.text?.toString()?.toIntOrNull() ?: extraAktif.jumlahCopy).coerceIn(1, 5)
        val feedCount = (etFeedLines.text?.toString()?.toIntOrNull() ?: extraAktif.feedLines).coerceIn(0, 10)
        val charGaris = etKarakterGaris.text?.toString()?.trim()?.ifBlank { "-" } ?: "-"
        val spasiFooter = (etSpasiFooter.text?.toString()?.toIntOrNull() ?: extraAktif.spasiFooter).coerceIn(1, 5)
        val spasiBaris = (etSpasiBaris.text?.toString()?.toIntOrNull() ?: extraAktif.spasiBaris).coerceIn(1, 3)

        val gateKeluarInput = etGateKeluarTemplate.text?.toString()?.trim()?.uppercase(Locale.ROOT).orEmpty()
            .ifBlank { extraAktif.gateKeluarDefault.ifBlank { "GATE-OUT" } }

        val extraBaru = extraAktif.copy(
            modeRingkas = swModeRingkas?.isChecked ?: extraAktif.modeRingkas,
            tampilkanJudul = swTampilkanJudul.isChecked,
            tampilkanSubHeader = swTampilkanSubHeader.isChecked,
            subHeader = etSubHeaderTemplate.text?.toString()?.trim().orEmpty(),
            rataSubHeader = rataSubHeader,
            tampilkanLokasi = swTampilkanLokasi.isChecked,
            tampilkanAlamat = swTampilkanAlamat.isChecked,
            tampilkanSubJudul = swTampilkanSubJudul.isChecked,
            tampilkanTiket = swTampilkanTiket.isChecked,
            tampilkanNomorTiketAsal = swTampilkanNomorTiketAsal?.isChecked ?: extraAktif.tampilkanNomorTiketAsal,
            tampilkanFooter = swTampilkanFooter.isChecked,
            rataFooter = rataFooter,
            tampilkanDisclaimer = swTampilkanDisclaimer?.isChecked ?: extraAktif.tampilkanDisclaimer,
            teksDisclaimer = etTeksDisclaimer?.text?.toString()?.trim() ?: extraAktif.teksDisclaimer,
            rataDisclaimer = rataDisclaimer,
            fontJudul = etFontJudul?.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(10, 28)
                ?: extraAktif.fontJudul ?: fontHeader,
            tebalJudul = swTebalJudul?.isChecked ?: extraAktif.tebalJudul ?: boldHeader,
            fontSubHeader = etFontSubHeader?.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(10, 28)
                ?: extraAktif.fontSubHeader ?: ((fontHeader + fontBody) / 2),
            tebalSubHeader = swTebalSubHeader?.isChecked ?: extraAktif.tebalSubHeader ?: boldHeader,
            fontLokasi = etFontLokasi?.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(10, 28)
                ?: extraAktif.fontLokasi ?: ((fontHeader + fontBody) / 2),
            tebalLokasi = swTebalLokasi?.isChecked ?: extraAktif.tebalLokasi ?: boldHeader,
            fontAlamat = etFontAlamat?.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(10, 28)
                ?: extraAktif.fontAlamat ?: fontBody,
            tebalAlamat = swTebalAlamat?.isChecked ?: extraAktif.tebalAlamat ?: boldBody,
            fontSubJudul = etFontSubJudul?.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(10, 28)
                ?: extraAktif.fontSubJudul ?: fontBody,
            tebalSubJudul = swTebalSubJudul?.isChecked ?: extraAktif.tebalSubJudul ?: true,
            spasiFooter = spasiFooter,
            spasiBaris = spasiBaris,
            lebarKertasMm = lebarMm,
            jumlahCopy = copyCount,
            feedLines = feedCount,
            autoCut = swAutoCut?.isChecked ?: extraAktif.autoCut,
            bukaCashDrawer = swBukaCashDrawer?.isChecked ?: extraAktif.bukaCashDrawer,
            jedaAntarCopyMs = etJedaAntarCopyMs?.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(0, 5000)
                ?: extraAktif.jedaAntarCopyMs,
            cetakArsipKasir = swCetakArsipKasir?.isChecked ?: extraAktif.cetakArsipKasir,
            tampilkanBarcode = swTampilkanBarcode?.isChecked ?: extraAktif.tampilkanBarcode,
            tampilkanQr = swTampilkanQr?.isChecked ?: extraAktif.tampilkanQr,
            karakterGaris = charGaris,
            garisSetelahLokasi = swGarisSetelahLokasi?.isChecked ?: extraAktif.garisSetelahLokasi,
            garisSetelahDurasi = swGarisSetelahDurasi?.isChecked ?: extraAktif.garisSetelahDurasi,
            tampilkanGate = swTampilkanGateInOut.isChecked,
            tampilkanGateInOut = swTampilkanGateInOut.isChecked,
            gateKeluarDefault = gateKeluarInput,
            tampilkanOperator = swTampilkanOperator.isChecked,
            tampilkanShift = swTampilkanShift?.isChecked ?: extraAktif.tampilkanShift,
            labelShift = etLabelShift?.text?.toString()?.trim().orEmpty().ifBlank { extraAktif.labelShift },
            tampilkanJenisKendaraan = swTampilkanJenisKendaraan?.isChecked ?: extraAktif.tampilkanJenisKendaraan,
            tampilkanPlatNomor = swTampilkanPlatNomor.isChecked,
            tampilkanDurasi = swTampilkanDurasi.isChecked,
            tampilkanRincianTarif = swTampilkanRincianTarif?.isChecked ?: extraAktif.tampilkanRincianTarif,
            tampilkanDiskon = swTampilkanDiskon?.isChecked ?: extraAktif.tampilkanDiskon,
            tampilkanPajakNominal = swTampilkanPajakNominal?.isChecked ?: extraAktif.tampilkanPajakNominal,
            tampilkanCatatanPajak = swTampilkanCatatanPajak?.isChecked ?: extraAktif.tampilkanCatatanPajak,
            tampilkanStatusLunas = swTampilkanStatusLunas?.isChecked ?: extraAktif.tampilkanStatusLunas,
            tampilkanBiayaParkir = swTampilkanBiayaParkir.isChecked,
            tampilkanDenda = swTampilkanDenda.isChecked,
            dendaHanyaJikaAda = swDendaHanyaJikaAda?.isChecked ?: extraAktif.dendaHanyaJikaAda,
            tampilkanAlasanKoreksi = swTampilkanAlasanKoreksi?.isChecked ?: extraAktif.tampilkanAlasanKoreksi,
            tampilkanSelisihBayar = swTampilkanSelisihBayar?.isChecked ?: extraAktif.tampilkanSelisihBayar,
            tampilkanNominalBayar = swTampilkanNominalBayar?.isChecked ?: extraAktif.tampilkanNominalBayar,
            tampilkanKembalian = swTampilkanKembalian?.isChecked ?: extraAktif.tampilkanKembalian,
            tampilkanSaldoTerpakai = swTampilkanSaldoTerpakai?.isChecked ?: extraAktif.tampilkanSaldoTerpakai,
            tampilkanJenisKartu = swTampilkanJenisKartu?.isChecked ?: extraAktif.tampilkanJenisKartu,
            tampilkanReferensiQris = swTampilkanReferensiQris?.isChecked ?: extraAktif.tampilkanReferensiQris,
            tampilkanInfoKartu = swTampilkanInfoKartu.isChecked,
            tampilkanMetodeTunai = swTampilkanMetodeTunai.isChecked,
            labelMetodeTunai = etLabelMetodeTunai.text?.toString()?.trim().orEmpty().ifBlank { "Tunai" },
            tampilkanMetodeQris = swTampilkanMetodeQris.isChecked,
            labelMetodeQris = etLabelMetodeQris.text?.toString()?.trim().orEmpty().ifBlank { "QRIS" },
            tampilkanMetodeUangElektronik = swTampilkanMetodeUangElektronik.isChecked,
            labelMetodeUangElektronik = etLabelMetodeUangElektronik.text?.toString()?.trim().orEmpty().ifBlank { "Uang Elektronik" },
            nomorKartuDefault = etNomorKartuDefault.text?.toString()?.trim().orEmpty(),
            saldoAwalDefault = (etSaldoAwalDefault.text?.toString()?.trim()?.toLongOrNull() ?: 0L).coerceAtLeast(0L),
            namaOperatorDefault = etNamaOperator.text?.toString()?.trim().orEmpty(),
            labelMasuk = etLabelMasuk.text?.toString()?.trim().orEmpty().ifBlank { "Masuk" },
            labelKeluar = etLabelKeluar.text?.toString()?.trim().orEmpty().ifBlank { "Keluar" },
            labelGateMasuk = etLabelGateMasuk.text?.toString()?.trim().orEmpty().ifBlank { extraAktif.labelGateMasuk },
            labelGateKeluar = etLabelGateKeluar.text?.toString()?.trim().orEmpty().ifBlank { extraAktif.labelGateKeluar },
            labelOperator = etLabelOperator.text?.toString()?.trim().orEmpty().ifBlank { extraAktif.labelOperator },
            labelPlatNomor = etLabelPlatNomor.text?.toString()?.trim().orEmpty().ifBlank { extraAktif.labelPlatNomor },
            labelDurasi = etLabelDurasi.text?.toString()?.trim().orEmpty().ifBlank { extraAktif.labelDurasi },
            labelBiayaParkir = etLabelBiayaParkir.text?.toString()?.trim().orEmpty().ifBlank { extraAktif.labelBiayaParkir },
            labelDenda = etLabelDenda.text?.toString()?.trim().orEmpty().ifBlank { extraAktif.labelDenda },
            catatanDenda = etCatatanDenda.text?.toString()?.trim().orEmpty()
        )
        extraAktif = extraBaru

        return CustomTemplateStruk(
            template = templateAktif,
            judul = etJudulTemplate.text.toString().trim(),
            labelLokasi = etLabelLokasiTemplate.text.toString().trim(),
            subJudulDokumen = etSubJudulTemplate.text.toString().trim(),
            alamatGedung = alamatGedungEdit.trim(),
            kodeGate = etKodeGateTemplate.text.toString().trim().uppercase(Locale.ROOT).ifBlank { templateAktif.kodeGateDefault },
            labelTiket = etLabelTiketTemplate.text.toString().trim().ifBlank { templateAktif.labelTiketDefault },
            prefixTiket = prefixNormal,
            modeGenerateTiket = modeNormal,
            catatanTambahan = "",
            fotoGedungBase64 = if (hapusFotoGedungFlag) "" else fotoGedungBase64Edit,
            fotoGedungUrl = if (hapusFotoGedungFlag) "" else fotoGedungUrlEdit,
            fotoGedungFileId = if (hapusFotoGedungFlag) "" else fotoGedungFileIdEdit,
            tampilkanLogo = swTampilkanLogo.isChecked,
            ukuranFontHeader = fontHeader,
            ukuranFontBody = fontBody,
            tebalHeader = boldHeader,
            tebalBody = boldBody,
            tampilkanGaris = swTampilkanGaris.isChecked,
            footer = etFooterTemplate.text.toString().trim(),
            rataJudul = rataJudul,
            rataLabelLokasi = rataLabelLokasi,
            rataSubJudul = rataSubJudul,
            rataAlamat = rataAlamat,
            extra = extraBaru
        )
    }

    private fun perbaruiPreviewFotoGedung() {
        val showLogo = swTampilkanLogo.isChecked
        val localBmp = pendingLogoBitmap ?: if (!hapusFotoGedungFlag) {
            templateStore.decodeFotoGedungBitmap(fotoGedungBase64Edit)
        } else {
            null
        }
        if (localBmp != null) {
            tvStatusFotoGedung.text = if (fotoGedungUrlEdit.isNotBlank()) "Status Foto Gedung: Terpasang (Cloud)" else "Status Foto Gedung: Terpasang (Lokal)"
            ivPreviewFotoGedung.setImageBitmap(localBmp)
            ivPreviewFotoGedung.visibility = View.VISIBLE
            if (showLogo) {
                ivPreviewStrukGedung.setImageBitmap(localBmp)
                ivPreviewStrukGedung.visibility = View.VISIBLE
            } else {
                ivPreviewStrukGedung.setImageDrawable(null)
                ivPreviewStrukGedung.visibility = View.GONE
            }
            return
        }

        val cacheFile = templateStore.cacheLogoFile(itemIdEdit ?: "override_${templateAktif.kode}")
        if (!hapusFotoGedungFlag && fotoGedungUrlEdit.isNotBlank() && cacheFile.exists()) {
            val cachedBmp = BitmapFactory.decodeFile(cacheFile.absolutePath)
            if (cachedBmp != null) {
                tvStatusFotoGedung.text = "Status Foto Gedung: Terpasang (Cache)"
                ivPreviewFotoGedung.setImageBitmap(cachedBmp)
                ivPreviewFotoGedung.visibility = View.VISIBLE
                if (showLogo) {
                    ivPreviewStrukGedung.setImageBitmap(cachedBmp)
                    ivPreviewStrukGedung.visibility = View.VISIBLE
                } else {
                    ivPreviewStrukGedung.setImageDrawable(null)
                    ivPreviewStrukGedung.visibility = View.GONE
                }
                return
            }
        }

        if (!hapusFotoGedungFlag && fotoGedungUrlEdit.isNotBlank() && !ioExecutor.isShutdown) {
            tvStatusFotoGedung.text = "Status Foto Gedung: Memuat dari cloud..."
            ivPreviewFotoGedung.visibility = View.VISIBLE
            ioExecutor.execute {
                if (FotoStorageClient.downloadKeFile(fotoGedungUrlEdit, cacheFile)) {
                    val bmp = BitmapFactory.decodeFile(cacheFile.absolutePath)
                    runOnUiThread {
                        if (isFinishing || isDestroyed || bmp == null) return@runOnUiThread
                        tvStatusFotoGedung.text = "Status Foto Gedung: Terpasang (Cloud)"
                        ivPreviewFotoGedung.setImageBitmap(bmp)
                        ivPreviewFotoGedung.visibility = View.VISIBLE
                        if (swTampilkanLogo.isChecked) {
                            ivPreviewStrukGedung.setImageBitmap(bmp)
                            ivPreviewStrukGedung.visibility = View.VISIBLE
                        }
                    }
                }
            }
            return
        }

        tvStatusFotoGedung.text = "Status Foto Gedung: Belum dipilih"
        ivPreviewFotoGedung.setImageDrawable(null)
        ivPreviewFotoGedung.visibility = View.GONE
        ivPreviewStrukGedung.setImageDrawable(null)
        ivPreviewStrukGedung.visibility = View.GONE
    }

    private fun hitungDurasiDanBiayaPreview(
        masukStr: String,
        keluarStr: String,
        extra: ExtraTemplateConfig
    ): Pair<String, Long> {
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID"))
        val masukMs = runCatching { fmt.parse(masukStr)?.time }.getOrNull()
        val keluarMs = runCatching { fmt.parse(keluarStr)?.time }.getOrNull()
        val menit = if (masukMs != null && keluarMs != null) {
            ((keluarMs - masukMs) / 60_000L).coerceAtLeast(0L)
        } else {
            60L
        }
        val jam = menit / 60L
        val sisaMenit = menit % 60L
        val durasiTeks = when {
            jam > 0L && sisaMenit > 0L -> "$jam Jam $sisaMenit Menit"
            jam > 0L -> "$jam Jam"
            else -> "$menit Menit"
        }
        val jamTagih = ((menit + 59L) / 60L).coerceAtLeast(1L)
        val biaya = if (!extra.tampilkanBiayaParkir) {
            0L
        } else {
            3000L + (jamTagih - 1L).coerceAtLeast(0L) * 2000L
        }
        return durasiTeks to biaya
    }

    private fun perbaruiPreview(custom: CustomTemplateStruk) {
        val (sampel, _) = rakitSampelDanBaris(custom)
        val lebarChars = sampel.lebarKarakter
        val teksFormatted = formatter.format(custom, sampel, rataFooter = custom.extra.rataFooter)
        val spannable = SpannableStringBuilder(teksFormatted)
        val lines = teksFormatted.lines()

        val gayaJudul = custom.extra.gayaJudul(custom)
        val gayaSubHeader = custom.extra.gayaSubHeader(custom)
        val gayaLokasi = custom.extra.gayaLokasi(custom)
        val gayaAlamat = custom.extra.gayaAlamat(custom)
        val gayaSubJudul = custom.extra.gayaSubJudul(custom)

        fun cocokkanBaris(line: String, teks: String, rata: PerataanTeksStruk): Boolean {
            val clean = line.trim()
            val target = teks.trim()
            if (clean.isEmpty() || target.isEmpty()) return false
            if (clean.equals(target, ignoreCase = true)) return true
            val formatted = formatter.ratakanBaris(target, lebarChars, rata).trim()
            return clean.equals(formatted, ignoreCase = true)
        }

        var lineStart = 0
        for (line in lines) {
            val lineEnd = (lineStart + line.length).coerceAtMost(spannable.length)
            if (lineEnd > lineStart) {
                val gaya = when {
                    custom.extra.tampilkanJudul && cocokkanBaris(line, custom.judul, custom.rataJudul) -> gayaJudul
                    custom.extra.tampilkanSubHeader && cocokkanBaris(line, custom.extra.subHeader, custom.extra.rataSubHeader) -> gayaSubHeader
                    custom.extra.tampilkanLokasi && cocokkanBaris(line, custom.labelLokasi, custom.rataLabelLokasi) -> gayaLokasi
                    custom.extra.tampilkanAlamat && cocokkanBaris(line, custom.alamatGedung, custom.rataAlamat) -> gayaAlamat
                    custom.extra.tampilkanSubJudul && cocokkanBaris(line, custom.subJudulDokumen, custom.rataSubJudul) -> gayaSubJudul
                    else -> null
                }
                if (gaya != null) {
                    if (gaya.tebal) {
                        spannable.setSpan(StyleSpan(Typeface.BOLD), lineStart, lineEnd, 0)
                    }
                    val rasio = (gaya.ukuranSp.toFloat() / custom.ukuranFontBody.toFloat()).coerceIn(0.85f, 1.8f)
                    if (kotlin.math.abs(rasio - 1f) > 0.02f) {
                        spannable.setSpan(RelativeSizeSpan(rasio), lineStart, lineEnd, 0)
                    }
                }
            }
            lineStart = lineEnd + 1
        }

        tvPreviewTemplate.text = spannable
        tvPreviewTemplate.textSize = custom.ukuranFontBody.toFloat()
        tvPreviewTemplate.gravity = Gravity.START
        tvPreviewTemplate.includeFontPadding = false
        tvPreviewTemplate.letterSpacing = 0f
        tvPreviewTemplate.setLineSpacing(4f * resources.displayMetrics.density, 1.2f)
        tvPreviewTemplate.setTypeface(Typeface.MONOSPACE, Typeface.NORMAL)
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
                val extra = ExtraTemplateConfig.fromJson(
                    obj.optString("extraJson").ifBlank { templateStore.ambilExtraTemplate(id, userScopeKey).toJson() }
                )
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
                        prefixTiket = templateStore.normalisasiPrefixTiket(obj.optString("prefixTiket"), jenis.prefixTiketDefault),
                        modeGenerateTiket = templateStore.normalisasiModeTiket(obj.optString("modeGenerateTiket").ifBlank { jenis.modeTiketDefault }),
                        catatanTambahan = obj.optString("catatanTambahan"),
                        fotoGedungBase64 = obj.optString("fotoGedungBase64"),
                        fotoGedungUrl = obj.optString("fotoGedungUrl"),
                        fotoGedungFileId = obj.optString("fotoGedungFileId"),
                        tampilkanLogo = obj.optBoolean("tampilkanLogo", true),
                        ukuranFontHeader = templateStore.normalisasiFontSize(obj.optInt("ukuranFontHeader", 16), 16),
                        ukuranFontBody = templateStore.normalisasiFontSize(obj.optInt("ukuranFontBody", 12), 12),
                        tebalHeader = obj.optBoolean("tebalHeader", true),
                        tebalBody = obj.optBoolean("tebalBody", false),
                        tampilkanGaris = obj.optBoolean("tampilkanGaris", CustomTemplateStruk.defaultTampilkanGaris(jenis)),
                        footer = obj.optString("footer"),
                        isDefaultItem = obj.optBoolean("isDefaultItem", false),
                        aktifDiDaftar = obj.optBoolean("aktifDiDaftar", true),
                        rataJudul = PerataanTeksStruk.fromKode(obj.optString("rataJudul")),
                        rataLabelLokasi = PerataanTeksStruk.fromKode(obj.optString("rataLabelLokasi")),
                        rataSubJudul = PerataanTeksStruk.fromKode(obj.optString("rataSubJudul", PerataanTeksStruk.LEFT.kode)),
                        rataAlamat = PerataanTeksStruk.fromKode(obj.optString("rataAlamat")),
                        extra = extra
                    )
                )
            }
        } catch (_: Exception) {
        }
        return hasil
    }

    private fun simpanCustomItemsLokal(items: List<ItemTemplateStruk>) {
        val arr = JSONArray()
        val editor = prefsList().edit()
        for (item in items) {
            templateStore.simpanExtraTemplate(item.id, item.extra, userScopeKey)
            editor.putBoolean("extra_present_${item.id}", true)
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
                put("fotoGedungUrl", item.fotoGedungUrl)
                put("fotoGedungFileId", item.fotoGedungFileId)
                put("tampilkanLogo", item.tampilkanLogo)
                put("ukuranFontHeader", item.ukuranFontHeader)
                put("ukuranFontBody", item.ukuranFontBody)
                put("tebalHeader", item.tebalHeader)
                put("tebalBody", item.tebalBody)
                put("tampilkanGaris", item.tampilkanGaris)
                put("footer", item.footer)
                put("rataJudul", item.rataJudul.kode)
                put("rataLabelLokasi", item.rataLabelLokasi.kode)
                put("rataSubJudul", item.rataSubJudul.kode)
                put("rataAlamat", item.rataAlamat.kode)
                put("extraJson", item.extra.toJson())
                put("isDefaultItem", item.isDefaultItem)
                put("aktifDiDaftar", item.aktifDiDaftar)
            })
        }
        editor.putString("items_$userScopeKey", arr.toString()).apply()
    }

    private fun simpanPerubahanTemplate() {
        if (sedangMenyimpan || ioExecutor.isShutdown) return
        sedangMenyimpan = true
        val btnSimpan = findViewById<Button>(R.id.btnSimpanTemplate)
        btnSimpan.isEnabled = false

        val customAwal = ambilCustomDariForm()
        val namaTemplate = etNamaTemplate.text.toString().trim()
            .ifBlank { customAwal.judul.ifBlank { templateAktif.labelTampilan } }
        val nowMillis = System.currentTimeMillis()
        val isBawaan = itemIdEdit == null || itemIdEdit?.startsWith("bawaan_") == true
        val targetId = if (isBawaan) "override_${templateAktif.kode}" else itemIdEdit!!
        val hapusFlag = hapusFotoGedungFlag

        val aktifId = templateStore.ambilIdTemplateAktif(userScopeKey)
        val isAktifSekarang = aktifId.isBlank() ||
            aktifId == targetId ||
            aktifId == "bawaan_${templateAktif.kode}" ||
            aktifId == "override_${templateAktif.kode}"
        val aktifDiDaftarSebelumnya = cariItemTersimpan(targetId, templateAktif)?.aktifDiDaftar ?: true

        val kirimKeD1DanCache: (CustomTemplateStruk, Boolean) -> Unit = { finalCustom, uploadGagal ->
            val itemBaru = ItemTemplateStruk(
                id = targetId,
                namaTemplate = namaTemplate,
                jenisTemplate = templateAktif,
                judul = finalCustom.judul,
                labelLokasi = finalCustom.labelLokasi,
                subJudulDokumen = finalCustom.subJudulDokumen,
                alamatGedung = finalCustom.alamatGedung,
                kodeGate = finalCustom.kodeGate,
                labelTiket = finalCustom.labelTiket,
                prefixTiket = finalCustom.prefixTiket,
                modeGenerateTiket = finalCustom.modeGenerateTiket,
                catatanTambahan = finalCustom.catatanTambahan,
                fotoGedungBase64 = if (hapusFlag) "" else finalCustom.fotoGedungBase64,
                fotoGedungUrl = if (hapusFlag) "" else finalCustom.fotoGedungUrl,
                fotoGedungFileId = if (hapusFlag) "" else finalCustom.fotoGedungFileId,
                tampilkanLogo = finalCustom.tampilkanLogo,
                ukuranFontHeader = finalCustom.ukuranFontHeader,
                ukuranFontBody = finalCustom.ukuranFontBody,
                tebalHeader = finalCustom.tebalHeader,
                tebalBody = finalCustom.tebalBody,
                tampilkanGaris = finalCustom.tampilkanGaris,
                footer = finalCustom.footer,
                isDefaultItem = isAktifSekarang,
                aktifDiDaftar = aktifDiDaftarSebelumnya,
                rataJudul = finalCustom.rataJudul,
                rataLabelLokasi = finalCustom.rataLabelLokasi,
                rataSubJudul = finalCustom.rataSubJudul,
                rataAlamat = finalCustom.rataAlamat,
                extra = finalCustom.extra
            )

            val itemPayload = TemplateDbSyncClient.buildItemPayload(
                lokasiKey = userScopeKey,
                namaLokasi = finalCustom.labelLokasi.ifBlank { namaTemplate },
                item = itemBaru,
                updatedAt = nowMillis,
                hapusFotoGedung = hapusFlag
            )
            val activePayload = if (isAktifSekarang) {
                TemplateDbSyncClient.buildActivePayload(
                    lokasiKey = userScopeKey,
                    namaLokasi = finalCustom.labelLokasi.ifBlank { namaTemplate },
                    custom = finalCustom,
                    updatedAt = nowMillis,
                    hapusFotoGedung = hapusFlag,
                    activeTemplateId = targetId
                )
            } else null

            ioExecutor.execute {
                val itemOk = TemplateDbSyncClient.postItemPayload(userScopeKey, itemPayload, userScopeKey)
                val activeOk = if (activePayload != null) {
                    TemplateDbSyncClient.postActivePayload(userScopeKey, activePayload, userScopeKey)
                } else true

                runOnUiThread {
                    sedangMenyimpan = false
                    btnSimpan.isEnabled = true
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    if (itemOk && activeOk) {
                        val daftarCustom = muatCustomItemsLokal().toMutableList()
                        val idxExisting = daftarCustom.indexOfFirst { it.id == targetId }
                        if (idxExisting >= 0) daftarCustom[idxExisting] = itemBaru else daftarCustom.add(itemBaru)
                        simpanCustomItemsLokal(daftarCustom)

                        simpanRataFooterTersimpan(targetId, rataFooter)
                        simpanRataFooterTersimpan("override_${templateAktif.kode}", rataFooter)
                        simpanRataFooterTersimpan(templateAktif.kode, rataFooter)
                        simpanWaktuPreview(targetId)
                        simpanWaktuPreview("override_${templateAktif.kode}")
                        simpanWaktuPreview(templateAktif.kode)

                        templateStore.simpanCustomTemplate(finalCustom, userScopeKey)
                        templateStore.simpanExtraTemplate(targetId, finalCustom.extra, userScopeKey)
                        prefsList().edit()
                            .putBoolean("extra_present_$targetId", true)
                            .putLong("last_local_sync_ms", nowMillis)
                            .apply()
                        if (isAktifSekarang) {
                            templateStore.simpanTemplateAktif(templateAktif, userScopeKey)
                            templateStore.simpanIdTemplateAktif(targetId, userScopeKey)
                        }

                        pendingLogoBitmap?.takeIf { !it.isRecycled }?.recycle()
                        pendingLogoBitmap = null
                        val pesan = if (uploadGagal) {
                            "Template tersimpan di D1 (logo gagal upload, pakai cache lokal)"
                        } else {
                            "Template tersimpan di D1"
                        }
                        Toast.makeText(this, pesan, Toast.LENGTH_LONG).show()
                        finish()
                    } else {
                        Toast.makeText(
                            this,
                            "Gagal simpan ke D1. Periksa koneksi / API key.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }

        val bmpToUpload = pendingLogoBitmap
        if (!hapusFlag && bmpToUpload != null) {
            Toast.makeText(this, "Mengunggah logo template...", Toast.LENGTH_SHORT).show()
            ioExecutor.execute {
                val res = FotoStorageClient.uploadBitmap(
                    bitmap = bmpToUpload,
                    type = FotoType.TEMPLATE,
                    namaFileTanpaEkstensi = "logo_${templateAktif.kode.lowercase(Locale.ROOT)}_$targetId",
                    maxDimension = 640,
                    quality = 80,
                    useUniqueFileName = true,
                    lokasiKey = userScopeKey
                )
                val uploadGagal = !(res.ok && res.url.isNotBlank())
                val updated = if (!uploadGagal) {
                    fotoGedungUrlEdit = res.url
                    fotoGedungFileIdEdit = res.fileId
                    fotoGedungBase64Edit = ""
                    customAwal.copy(
                        fotoGedungBase64 = "",
                        fotoGedungUrl = res.url,
                        fotoGedungFileId = res.fileId
                    )
                } else {
                    customAwal
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) {
                        sedangMenyimpan = false
                        btnSimpan.isEnabled = true
                        return@runOnUiThread
                    }
                    kirimKeD1DanCache(updated, uploadGagal)
                }
            }
        } else {
            kirimKeD1DanCache(customAwal, false)
        }
    }
}
