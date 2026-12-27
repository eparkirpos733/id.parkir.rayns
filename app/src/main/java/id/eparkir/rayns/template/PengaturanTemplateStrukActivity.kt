package id.eparkir.rayns.template

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.SpannableStringBuilder
import android.text.TextWatcher
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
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
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.printer.PrinterManager
import id.eparkir.rayns.storage.FotoStorageClient
import id.eparkir.rayns.storage.FotoType
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class PengaturanTemplateStrukActivity : BaseActivity() {

    private lateinit var store: TemplateStrukStore
    private lateinit var activeDoc: TemplateStrukDocument
    private var sampleSektorAktif: SektorOperasional = SektorOperasional.MALL_HIBURAN

    // View utama (Identitas, Gate, Tiket, Font, Footer)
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

    // Gaya per elemen (opsional di XML)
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

    // Waktu preview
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

    // Hardware & format
    private lateinit var actvLebarKertas: AutoCompleteTextView
    private lateinit var etJumlahCopy: EditText
    private lateinit var etFeedLines: EditText
    private lateinit var etKarakterGaris: EditText
    private lateinit var etSpasiFooter: EditText
    private lateinit var etSpasiBaris: EditText

    // Switch kolom utama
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

    // Kontrol tambahan (opsional)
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

    // Pembayaran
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

    // Label & operator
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

    // Media & garis
    private lateinit var swTampilkanLogo: SwitchMaterial
    private lateinit var swTebalHeader: SwitchMaterial
    private lateinit var swTebalBody: SwitchMaterial
    private lateinit var swTampilkanGaris: SwitchMaterial
    private var swGarisSetelahLokasi: SwitchMaterial? = null
    private var swGarisSetelahDurasi: SwitchMaterial? = null

    // Dropdown
    private lateinit var actvPilihTemplate: AutoCompleteTextView
    private lateinit var actvRataJudul: AutoCompleteTextView
    private lateinit var actvRataSubHeader: AutoCompleteTextView
    private lateinit var actvRataLabelLokasi: AutoCompleteTextView
    private lateinit var actvRataSubJudul: AutoCompleteTextView
    private lateinit var actvRataAlamat: AutoCompleteTextView
    private var actvRataFooter: AutoCompleteTextView? = null
    private lateinit var actvModeTiketTemplate: AutoCompleteTextView

    // Preview & logo
    private lateinit var tvStatusFotoGedung: TextView
    private lateinit var ivPreviewFotoGedung: ImageView
    private lateinit var ivPreviewStrukGedung: ImageView
    private lateinit var tvPreviewTemplate: TextView

    // State media & metadata
    private var alamatGedungEdit: String = ""
    private var fotoUrlEdit: String = ""
    private var fotoFileIdEdit: String = ""
    private var pendingLogoBitmap: Bitmap? = null
    private var previewLogoBitmap: Bitmap? = null
    private var hapusFotoFlag: Boolean = false
    private var prefixTiketAktif: String = "TK-"
    private var modeTiketAktif: String = "ALFANUMERIK"
    private var labelTiketAktif: String = "No. Tiket"
    private var catatanDendaAktif: String = ""

    private var rataJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataSubHeader: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataLokasi: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataSubJudul: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var rataAlamat: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataDisclaimer: PerataanTeksStruk = PerataanTeksStruk.CENTER

    private var sedangMengisiForm = false
    private var sedangTestPrint = false
    private var sedangMenyimpan = false
    private var tabAktifIndex = 0

    private val rupiahFmt = NumberFormat.getNumberInstance(Locale("in", "ID"))
    private val ioExecutor = Executors.newSingleThreadExecutor()

    private val opsiPerataan by lazy { PerataanTeksStruk.entries }
    private val opsiPerataanLabels by lazy { opsiPerataan.map { it.label } }
    private val opsiModeTiket = listOf("ALFANUMERIK", "ANGKA")
    private val opsiLebarKertas = listOf("58", "80")

    private val pilihFotoLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        ioExecutor.execute {
            val bytes = runCatching {
                contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()

            if (bytes == null || bytes.isEmpty()) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Gagal membaca gambar", Toast.LENGTH_SHORT).show()
                    }
                }
                return@execute
            }

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            val sample = if (maxSide > 1280) {
                var s = 1
                while (maxSide / s > 1280) s *= 2
                s
            } else 1
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
            if (bitmap == null) {
                runOnUiThread {
                    if (!isFinishing && !isDestroyed) {
                        Toast.makeText(this, "Gagal memuat logo", Toast.LENGTH_SHORT).show()
                    }
                }
                return@execute
            }

            val cachedFile = runCatching {
                store.cacheLogoFromStream(ByteArrayInputStream(bytes), "logo_${activeDoc.id}")
            }.getOrNull()

            runOnUiThread {
                if (isFinishing || isDestroyed) {
                    if (!bitmap.isRecycled) bitmap.recycle()
                    return@runOnUiThread
                }
                replacePendingBitmap(bitmap)
                hapusFotoFlag = false
                fotoUrlEdit = ""
                fotoFileIdEdit = ""
                val resolvedPath = cachedFile?.absolutePath.orEmpty()
                activeDoc = activeDoc.copy(
                    media = activeDoc.media.copy(
                        logoUtama = activeDoc.media.logoUtama.copy(enabled = true),
                        logoPath = resolvedPath,
                        logoCachePath = resolvedPath
                    )
                )
                swTampilkanLogo.isChecked = true
                perbaruiPreviewFotoGedung()
                refreshPreview()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_pengaturan_template_struk)

        terapkanInsets()
        store = TemplateStrukStore(this)

        PosHeaderController(findViewById(R.id.headerPosRoot)).bind(
            title = "Pengaturan Template",
            subtitle = "Editor v2 • TemplateStrukStore",
            badgeText = "V2",
            isBackNavigation = true,
            onNavClick = { finish() }
        )

        bindViews()
        setupTabEditor()
        bacaIntentDanMuatDokumen()
        isiFormDariDokumen(activeDoc)
        setupDropdowns()
        pasangWatcherPreview()
        perbaruiPreviewFotoGedung()
        refreshPreview()

        findViewById<Button>(R.id.btnPilihFotoGedung).setOnClickListener {
            pilihFotoLauncher.launch("image/*")
        }
        findViewById<Button>(R.id.btnHapusFotoGedung).setOnClickListener {
            replacePendingBitmap(null)
            replacePreviewBitmap(null)
            fotoUrlEdit = ""
            fotoFileIdEdit = ""
            hapusFotoFlag = true
            activeDoc = activeDoc.copy(
                media = activeDoc.media.copy(logoPath = "", logoCachePath = "")
            )
            perbaruiPreviewFotoGedung()
            refreshPreview()
        }
        findViewById<View>(R.id.btnSetWaktuSekarangPreview)?.setOnClickListener {
            isiWaktuPreviewSekarang()
        }
        findViewById<Button>(R.id.btnResetTemplate).setOnClickListener {
            resetKePresetDefault()
        }
        findViewById<Button>(R.id.btnSimpanTemplate).setOnClickListener {
            simpanKeStoreDanD1()
        }
        findViewById<View>(R.id.btnTestPrintPreview)?.setOnClickListener {
            cetakTestPreview()
        }
    }

    override fun onDestroy() {
        replacePendingBitmap(null)
        replacePreviewBitmap(null)
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun replacePendingBitmap(newBitmap: Bitmap?) {
        val old = pendingLogoBitmap
        if (old !== newBitmap && old != null && !old.isRecycled) {
            old.recycle()
        }
        pendingLogoBitmap = newBitmap
    }

    private fun replacePreviewBitmap(newBitmap: Bitmap?) {
        val old = previewLogoBitmap
        if (old !== newBitmap && old != null && !old.isRecycled && old !== pendingLogoBitmap) {
            old.recycle()
        }
        previewLogoBitmap = newBitmap
    }

    private fun bacaIntentDanMuatDokumen() {
        val requestedId = intent.getStringExtra("TEMPLATE_PROFILE_ID")
            ?: intent.getStringExtra("TEMPLATE_ITEM_ID")
        val all = store.getAllProfiles()
        activeDoc = when {
            !requestedId.isNullOrBlank() -> all.firstOrNull { it.id == requestedId } ?: store.getActiveProfile()
            else -> store.getActiveProfile()
        }
        sampleSektorAktif = activeDoc.modulSektor.sektorAktif
        alamatGedungEdit = intent.getStringExtra("ALAMAT_GEDUNG_TEMPLATE").orEmpty()
        fotoUrlEdit = intent.getStringExtra("FOTO_GEDUNG_URL_TEMPLATE").orEmpty()
        fotoFileIdEdit = intent.getStringExtra("FOTO_GEDUNG_FILE_ID_TEMPLATE").orEmpty()
    }

    private fun isiFormDariDokumen(doc: TemplateStrukDocument) {
        sedangMengisiForm = true

        etNamaTemplate.setText(doc.namaProfil)
        etJudulTemplate.setText(doc.identitas.judulHeader.effectiveLabel())
        etSubHeaderTemplate.setText(doc.identitas.subHeader.effectiveLabel())
        etLabelLokasiTemplate.setText(doc.identitas.namaLokasi.effectiveLabel())
        etSubJudulTemplate.setText(doc.identitas.subJudulDokumen.effectiveLabel())
        etAlamatGedungTemplate.setText(alamatGedungEdit)

        etKodeGateTemplate.setText(doc.overrideAturan.gateKode.takeIf { it != "ALL" } ?: "GATE-01")
        etGateKeluarTemplate.setText("GATE-OUT")
        etPlatNomorSampel.setText(store.getGlobalSampleValues()["plat_nomor"] ?: "B 1234 XYZ")
        etLabelTiketTemplate.setText(doc.modulSektor.tiket.effectiveLabel().ifBlank { labelTiketAktif })
        etPrefixTiketTemplate.setText(prefixTiketAktif)

        etFontHeader.setText(doc.formatHardware.ukuranFontHeader.toString())
        etFontBody.setText(doc.formatHardware.ukuranFontBody.toString())
        etFooterTemplate.setText(doc.tarifPembayaran.footer.effectiveLabel())

        rataJudul = doc.identitas.rataJudul
        rataSubHeader = PerataanTeksStruk.CENTER
        rataLokasi = doc.identitas.rataLokasi
        rataSubJudul = doc.identitas.rataSubJudul
        rataAlamat = doc.identitas.rataAlamat
        rataFooter = PerataanTeksStruk.CENTER
        rataDisclaimer = PerataanTeksStruk.CENTER

        actvLebarKertas.setText(if (doc.formatHardware.lebarKertasMm == 80) "80" else "58", false)
        etJumlahCopy.setText(doc.formatHardware.jumlahCopy.coerceIn(1, 5).toString())
        etFeedLines.setText(doc.formatHardware.feedLines.coerceIn(0, 10).toString())
        etKarakterGaris.setText(doc.formatHardware.karakterGaris.ifBlank { "-" })
        etSpasiFooter.setText(doc.formatHardware.spasiAtasFooter.coerceIn(0, 5).toString())
        etSpasiBaris.setText("1")

        swTampilkanJudul.isChecked = doc.identitas.judulHeader.enabled
        swTampilkanSubHeader.isChecked = doc.identitas.subHeader.enabled
        swTampilkanLokasi.isChecked = doc.identitas.namaLokasi.enabled
        swTampilkanAlamat.isChecked = doc.identitas.alamat.enabled
        swTampilkanSubJudul.isChecked = doc.identitas.subJudulDokumen.enabled
        swTampilkanTiket.isChecked = doc.modulSektor.tiket.enabled
        swTampilkanNomorTiketAsal?.isChecked = doc.modulSektor.refTiketAsal.enabled
        swTampilkanGateInOut.isChecked = doc.modulSektor.gateInOut.enabled
        swTampilkanOperator.isChecked = doc.modulSektor.operator.enabled
        swTampilkanShift?.isChecked = doc.modulSektor.shift.enabled
        swTampilkanJenisKendaraan?.isChecked = doc.modulSektor.golonganKendaraan.enabled
        swTampilkanPlatNomor.isChecked = doc.modulSektor.platNomor.enabled
        swTampilkanDurasi.isChecked = doc.modulSektor.durasi.enabled

        swTampilkanRincianTarif?.isChecked = doc.tarifPembayaran.tarifDasar.enabled || doc.tarifPembayaran.tarifProgresif.enabled
        swTampilkanDiskon?.isChecked = doc.tarifPembayaran.diskon.enabled
        swTampilkanPajakNominal?.isChecked = doc.tarifPembayaran.pajakPbjt.enabled
        swTampilkanStatusLunas?.isChecked = doc.tarifPembayaran.statusTransaksi.enabled
        swTampilkanBiayaParkir.isChecked = doc.tarifPembayaran.totalBiaya.enabled
        swTampilkanDenda.isChecked = doc.tarifPembayaran.dendaHanyaJikaLebihDariNol.enabled
        swTampilkanAlasanKoreksi?.isChecked = doc.tarifPembayaran.alasanKoreksi.enabled
        swTampilkanSelisihBayar?.isChecked = doc.tarifPembayaran.selisihBayar.enabled
        swTampilkanInfoKartu.isChecked = doc.tarifPembayaran.uangElektronik.enabled
        swTampilkanDisclaimer?.isChecked = doc.tarifPembayaran.disclaimer.enabled
        etTeksDisclaimer?.setText(doc.tarifPembayaran.disclaimer.effectiveLabel())
        swTampilkanFooter.isChecked = doc.tarifPembayaran.footer.enabled

        swTampilkanMetodeTunai.isChecked = doc.tarifPembayaran.tunai.enabled
        swTampilkanMetodeQris.isChecked = doc.tarifPembayaran.qris.enabled
        swTampilkanMetodeUangElektronik.isChecked = doc.tarifPembayaran.uangElektronik.enabled
        etLabelMetodeTunai.setText(doc.tarifPembayaran.tunai.effectiveLabel())
        etLabelMetodeQris.setText(doc.tarifPembayaran.qris.effectiveLabel())
        etLabelMetodeUangElektronik.setText(doc.tarifPembayaran.uangElektronik.effectiveLabel())

        etNomorKartuDefault.setText(store.getGlobalSampleValues()["nomor_kartu"].orEmpty())
        etSaldoAwalDefault.setText(store.getGlobalSampleValues()["saldo_awal"].orEmpty())

        etNamaOperator.setText(store.getGlobalSampleValues()["operator"] ?: "Kasir 01")
        etLabelMasuk.setText("Masuk")
        etLabelKeluar.setText("Keluar")
        etLabelGateMasuk.setText(doc.modulSektor.gateInOut.effectiveLabel())
        etLabelGateKeluar.setText("Gate Keluar")
        etLabelOperator.setText(doc.modulSektor.operator.effectiveLabel())
        etLabelPlatNomor.setText(doc.modulSektor.platNomor.effectiveLabel())
        etLabelDurasi.setText(doc.modulSektor.durasi.effectiveLabel())
        etLabelBiayaParkir.setText(doc.tarifPembayaran.totalBiaya.effectiveLabel())
        etLabelDenda.setText(doc.tarifPembayaran.dendaHanyaJikaLebihDariNol.effectiveLabel())
        etCatatanDenda.setText(catatanDendaAktif)

        swTampilkanLogo.isChecked = doc.media.logoUtama.enabled
        swTebalHeader.isChecked = doc.formatHardware.tebalHeader.enabled
        swTebalBody.isChecked = doc.formatHardware.tebalBody.enabled
        swTampilkanGaris.isChecked = doc.formatHardware.tampilkanGaris.enabled
        swGarisSetelahLokasi?.isChecked = doc.formatHardware.garisSetelahLokasi.enabled
        swGarisSetelahDurasi?.isChecked = doc.formatHardware.garisSetelahDurasi.enabled
        swTampilkanQr?.isChecked = doc.media.qrCode.enabled
        swTampilkanBarcode?.isChecked = doc.media.barcode1d.enabled

        sinkronVisibilitasKontenMetode()
        isiWaktuPreviewSekarang()
        sedangMengisiForm = false
    }

    private fun ambilDokumenDariForm(): TemplateStrukDocument {
        val lebarMm = actvLebarKertas.text?.toString()?.toIntOrNull()?.let { if (it == 80) 80 else 58 }
            ?: activeDoc.formatHardware.lebarKertasMm
        val copyCount = (etJumlahCopy.text?.toString()?.toIntOrNull() ?: 1).coerceIn(1, 5)
        val feedCount = (etFeedLines.text?.toString()?.toIntOrNull() ?: 3).coerceIn(0, 10)
        val spasiFooter = (etSpasiFooter.text?.toString()?.toIntOrNull() ?: 1).coerceIn(0, 5)
        val charGaris = etKarakterGaris.text?.toString()?.trim()?.ifBlank { "-" } ?: "-"
        val fontHeader = (etFontHeader.text?.toString()?.toIntOrNull() ?: 16).coerceIn(10, 28)
        val fontBody = (etFontBody.text?.toString()?.toIntOrNull() ?: 12).coerceIn(10, 24)

        prefixTiketAktif = etPrefixTiketTemplate.text?.toString()?.trim()?.ifBlank { "TK-" } ?: "TK-"
        labelTiketAktif = etLabelTiketTemplate.text?.toString()?.trim()?.ifBlank { "No. Tiket" } ?: "No. Tiket"
        catatanDendaAktif = etCatatanDenda.text?.toString()?.trim().orEmpty()
        alamatGedungEdit = etAlamatGedungTemplate.text?.toString()?.trim().orEmpty()

        val logoPath = if (hapusFotoFlag) "" else activeDoc.media.effectiveLogoPath()

        val docBaru = activeDoc.copy(
            namaProfil = etNamaTemplate.text?.toString()?.trim()?.ifBlank { activeDoc.namaProfil } ?: activeDoc.namaProfil,
            identitas = activeDoc.identitas.copy(
                judulHeader = SwitchLabelConfig(swTampilkanJudul.isChecked, etJudulTemplate.text.toString().trim(), etJudulTemplate.text.toString().trim()),
                subHeader = SwitchLabelConfig(swTampilkanSubHeader.isChecked, etSubHeaderTemplate.text.toString().trim(), etSubHeaderTemplate.text.toString().trim()),
                namaLokasi = SwitchLabelConfig(swTampilkanLokasi.isChecked, etLabelLokasiTemplate.text.toString().trim(), etLabelLokasiTemplate.text.toString().trim()),
                subJudulDokumen = SwitchLabelConfig(swTampilkanSubJudul.isChecked, etSubJudulTemplate.text.toString().trim(), etSubJudulTemplate.text.toString().trim()),
                alamat = activeDoc.identitas.alamat.copy(enabled = swTampilkanAlamat.isChecked),
                rataJudul = rataJudul,
                rataLokasi = rataLokasi,
                rataSubJudul = rataSubJudul,
                rataAlamat = rataAlamat
            ),
            modulSektor = activeDoc.modulSektor.copy(
                tiket = SwitchLabelConfig(swTampilkanTiket.isChecked, labelTiketAktif, labelTiketAktif),
                refTiketAsal = activeDoc.modulSektor.refTiketAsal.copy(enabled = swTampilkanNomorTiketAsal?.isChecked ?: activeDoc.modulSektor.refTiketAsal.enabled),
                platNomor = SwitchLabelConfig(swTampilkanPlatNomor.isChecked, etLabelPlatNomor.text.toString().trim().ifBlank { "No. Polisi" }, "No. Polisi"),
                golonganKendaraan = activeDoc.modulSektor.golonganKendaraan.copy(enabled = swTampilkanJenisKendaraan?.isChecked ?: activeDoc.modulSektor.golonganKendaraan.enabled),
                gateInOut = SwitchLabelConfig(swTampilkanGateInOut.isChecked, etLabelGateMasuk.text.toString().trim().ifBlank { "Gate" }, "Gate"),
                durasi = SwitchLabelConfig(swTampilkanDurasi.isChecked, etLabelDurasi.text.toString().trim().ifBlank { "Durasi" }, "Durasi"),
                operator = SwitchLabelConfig(swTampilkanOperator.isChecked, etLabelOperator.text.toString().trim().ifBlank { "Petugas" }, "Petugas"),
                shift = activeDoc.modulSektor.shift.copy(enabled = swTampilkanShift?.isChecked ?: activeDoc.modulSektor.shift.enabled)
            ),
            tarifPembayaran = activeDoc.tarifPembayaran.copy(
                tarifDasar = activeDoc.tarifPembayaran.tarifDasar.copy(enabled = swTampilkanRincianTarif?.isChecked ?: activeDoc.tarifPembayaran.tarifDasar.enabled),
                diskon = activeDoc.tarifPembayaran.diskon.copy(enabled = swTampilkanDiskon?.isChecked ?: activeDoc.tarifPembayaran.diskon.enabled),
                pajakPbjt = activeDoc.tarifPembayaran.pajakPbjt.copy(enabled = swTampilkanPajakNominal?.isChecked ?: activeDoc.tarifPembayaran.pajakPbjt.enabled),
                statusTransaksi = activeDoc.tarifPembayaran.statusTransaksi.copy(enabled = swTampilkanStatusLunas?.isChecked ?: activeDoc.tarifPembayaran.statusTransaksi.enabled),
                dendaHanyaJikaLebihDariNol = SwitchLabelConfig(swTampilkanDenda.isChecked, etLabelDenda.text.toString().trim().ifBlank { "Denda" }, "Denda"),
                alasanKoreksi = activeDoc.tarifPembayaran.alasanKoreksi.copy(enabled = swTampilkanAlasanKoreksi?.isChecked ?: activeDoc.tarifPembayaran.alasanKoreksi.enabled),
                selisihBayar = activeDoc.tarifPembayaran.selisihBayar.copy(enabled = swTampilkanSelisihBayar?.isChecked ?: activeDoc.tarifPembayaran.selisihBayar.enabled),
                totalBiaya = SwitchLabelConfig(swTampilkanBiayaParkir.isChecked, etLabelBiayaParkir.text.toString().trim().ifBlank { "Total" }, "Total"),
                tunai = SwitchLabelConfig(swTampilkanMetodeTunai.isChecked, etLabelMetodeTunai.text.toString().trim().ifBlank { "Tunai" }, "Tunai"),
                qris = SwitchLabelConfig(swTampilkanMetodeQris.isChecked, etLabelMetodeQris.text.toString().trim().ifBlank { "QRIS" }, "QRIS"),
                uangElektronik = SwitchLabelConfig(swTampilkanMetodeUangElektronik.isChecked, etLabelMetodeUangElektronik.text.toString().trim().ifBlank { "E-Money" }, "E-Money"),
                disclaimer = SwitchLabelConfig(
                    swTampilkanDisclaimer?.isChecked ?: activeDoc.tarifPembayaran.disclaimer.enabled,
                    etTeksDisclaimer?.text?.toString()?.trim().orEmpty(),
                    etTeksDisclaimer?.text?.toString()?.trim().orEmpty()
                ),
                footer = SwitchLabelConfig(swTampilkanFooter.isChecked, etFooterTemplate.text.toString().trim(), etFooterTemplate.text.toString().trim())
            ),
            media = activeDoc.media.copy(
                logoUtama = activeDoc.media.logoUtama.copy(enabled = swTampilkanLogo.isChecked),
                logoPath = logoPath,
                logoCachePath = logoPath,
                qrCode = activeDoc.media.qrCode.copy(enabled = swTampilkanQr?.isChecked ?: activeDoc.media.qrCode.enabled),
                barcode1d = activeDoc.media.barcode1d.copy(enabled = swTampilkanBarcode?.isChecked ?: activeDoc.media.barcode1d.enabled)
            ),
            formatHardware = activeDoc.formatHardware.copy(
                lebarKertasMm = lebarMm,
                jumlahCopy = copyCount,
                feedLines = feedCount,
                karakterGaris = charGaris,
                spasiAtasFooter = spasiFooter,
                ukuranFontHeader = fontHeader,
                ukuranFontBody = fontBody,
                tebalHeader = activeDoc.formatHardware.tebalHeader.copy(enabled = swTebalHeader.isChecked),
                tebalBody = activeDoc.formatHardware.tebalBody.copy(enabled = swTebalBody.isChecked),
                tampilkanGaris = activeDoc.formatHardware.tampilkanGaris.copy(enabled = swTampilkanGaris.isChecked),
                garisSetelahLokasi = activeDoc.formatHardware.garisSetelahLokasi.copy(enabled = swGarisSetelahLokasi?.isChecked ?: activeDoc.formatHardware.garisSetelahLokasi.enabled),
                garisSetelahDurasi = activeDoc.formatHardware.garisSetelahDurasi.copy(enabled = swGarisSetelahDurasi?.isChecked ?: activeDoc.formatHardware.garisSetelahDurasi.enabled)
            )
        )
        activeDoc = docBaru
        return docBaru
    }

    private fun refreshPreview() {
        val doc = ambilDokumenDariForm()
        val overrides = store.getGlobalSampleValues().toMutableMap().apply {
            val plat = etPlatNomorSampel.text?.toString()?.trim().orEmpty()
            if (plat.isNotBlank()) put("plat_nomor", plat.uppercase(Locale.ROOT))
            val op = etNamaOperator.text?.toString()?.trim().orEmpty()
            if (op.isNotBlank()) put("operator", op)
            val kartu = etNomorKartuDefault.text?.toString()?.trim().orEmpty()
            if (kartu.isNotBlank()) put("nomor_kartu", kartu)
            val saldo = etSaldoAwalDefault.text?.toString()?.trim().orEmpty()
            if (saldo.isNotBlank()) put("saldo_awal", saldo)
        }
        val sampleData = StrukKeluarFormatter.buatSampleData(sampleSektorAktif, overrides).copy(
            alamatOverride = alamatGedungEdit.takeIf { it.isNotBlank() && swTampilkanAlamat.isChecked },
            waktuMasuk = rakitTanggalWaktu(etTglMasuk, etBlnMasuk, etThnMasuk, etJamMasuk, etMenitMasuk, etDetikMasuk, Calendar.getInstance()),
            waktuKeluar = rakitTanggalWaktu(etTglKeluar, etBlnKeluar, etThnKeluar, etJamKeluar, etMenitKeluar, etDetikKeluar, Calendar.getInstance())
        )

        val teks = StrukKeluarFormatter.formatTeks(doc, sampleData)
        val spannable = SpannableStringBuilder(teks)
        val lines = teks.lines()
        val headerLabel = doc.identitas.judulHeader.effectiveLabel().trim()
        var offset = 0
        for (line in lines) {
            val end = (offset + line.length).coerceAtMost(spannable.length)
            if (end > offset && headerLabel.isNotEmpty() && line.trim().equals(headerLabel, ignoreCase = true)) {
                if (doc.formatHardware.tebalHeader.enabled) {
                    spannable.setSpan(StyleSpan(Typeface.BOLD), offset, end, 0)
                }
                val ratio = (doc.formatHardware.ukuranFontHeader.toFloat() / doc.formatHardware.ukuranFontBody.toFloat()).coerceIn(0.9f, 1.8f)
                spannable.setSpan(RelativeSizeSpan(ratio), offset, end, 0)
            }
            offset = end + 1
        }

        tvPreviewTemplate.text = spannable
        tvPreviewTemplate.textSize = doc.formatHardware.ukuranFontBody.toFloat()
        tvPreviewTemplate.gravity = Gravity.START
        tvPreviewTemplate.includeFontPadding = false
        tvPreviewTemplate.setTypeface(Typeface.MONOSPACE, if (doc.formatHardware.tebalBody.enabled) Typeface.BOLD else Typeface.NORMAL)

        val uangTunai = etUangTunaiSampel?.text?.toString()?.trim()?.toLongOrNull()
        tvKembalianTunaiSampel?.text = if (uangTunai != null && uangTunai > 0L) {
            "Kembalian Sampel: Rp ${rupiahFmt.format((uangTunai - sampleData.totalBayar).coerceAtLeast(0L))}"
        } else {
            "Kembalian Sampel: -"
        }
        val saldoAwal = etSaldoAwalDefault.text?.toString()?.trim()?.toLongOrNull() ?: 0L
        val potongan = etNominalTerpotongSampel?.text?.toString()?.trim()?.toLongOrNull() ?: sampleData.totalBayar
        tvSisaSaldoSampel?.text = if (saldoAwal > 0L) {
            "Sisa Saldo Kartu Sampel: Rp ${rupiahFmt.format((saldoAwal - potongan).coerceAtLeast(0L))}"
        } else {
            "Sisa Saldo Kartu Sampel: -"
        }
    }

    private fun resetKePresetDefault() {
        val preset = TemplateStrukKeluar.fromKode(activeDoc.presetKode)
        activeDoc = TemplateStrukDocument.fromPreset(preset, activeDoc.id)
        replacePendingBitmap(null)
        replacePreviewBitmap(null)
        hapusFotoFlag = true
        fotoUrlEdit = ""
        fotoFileIdEdit = ""
        isiFormDariDokumen(activeDoc)
        perbaruiPreviewFotoGedung()
        refreshPreview()
        Toast.makeText(this, "Template direset ke preset default", Toast.LENGTH_SHORT).show()
    }

    private fun simpanKeStoreDanD1() {
        if (sedangMenyimpan || ioExecutor.isShutdown) return
        sedangMenyimpan = true
        val btnSimpan = findViewById<Button>(R.id.btnSimpanTemplate)
        btnSimpan.isEnabled = false

        val docToSave = ambilDokumenDariForm()
        val nowMillis = System.currentTimeMillis()

        val sampleOverrides = store.getGlobalSampleValues().toMutableMap().apply {
            val plat = etPlatNomorSampel.text?.toString()?.trim().orEmpty()
            if (plat.isNotBlank()) put("plat_nomor", plat.uppercase(Locale.ROOT))
            val op = etNamaOperator.text?.toString()?.trim().orEmpty()
            if (op.isNotBlank()) put("operator", op)
            val kartu = etNomorKartuDefault.text?.toString()?.trim().orEmpty()
            if (kartu.isNotBlank()) put("nomor_kartu", kartu)
            val saldo = etSaldoAwalDefault.text?.toString()?.trim().orEmpty()
            if (saldo.isNotBlank()) put("saldo_awal", saldo)
        }
        store.saveGlobalSampleValues(sampleOverrides)

        val finishSave: (TemplateStrukDocument, Boolean) -> Unit = { finalDoc, uploadGagal ->
            val saved = store.saveProfile(finalDoc, setAsActive = true)
            activeDoc = saved

            val payload = JSONObject().apply {
                put("profileId", saved.id)
                put("namaProfil", saved.namaProfil)
                put("presetKode", saved.presetKode)
                put("sektorAktif", saved.modulSektor.sektorAktif.name)
                put("fotoUrl", fotoUrlEdit)
                put("fotoFileId", fotoFileIdEdit)
                put("hapusFoto", hapusFotoFlag)
                put("updatedAt", nowMillis)
                put("documentJson", saved.toJsonString())
            }

            ioExecutor.execute {
                val okD1 = runCatching {
                    val scope = saved.id
                    TemplateDbSyncClient.postActivePayload(scope, payload, scope)
                }.getOrDefault(false)

                runOnUiThread {
                    sedangMenyimpan = false
                    btnSimpan.isEnabled = true
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    val msg = when {
                        okD1 && !uploadGagal -> "Template v2 tersimpan & tersinkron ke D1"
                        okD1 && uploadGagal -> "Template v2 tersimpan di D1 (logo pakai cache lokal)"
                        else -> "Template v2 tersimpan lokal (sync D1 tertunda)"
                    }
                    Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    finish()
                }
            }
        }

        val bmp = pendingLogoBitmap
        if (!hapusFotoFlag && bmp != null) {
            ioExecutor.execute {
                val res = FotoStorageClient.uploadBitmap(
                    bitmap = bmp,
                    type = FotoType.TEMPLATE,
                    namaFileTanpaEkstensi = "logo_${docToSave.id}",
                    maxDimension = 640,
                    quality = 80,
                    useUniqueFileName = true,
                    lokasiKey = docToSave.id
                )
                val uploadGagal = !(res.ok && res.url.isNotBlank())
                val updatedDoc = if (!uploadGagal) {
                    fotoUrlEdit = res.url
                    fotoFileIdEdit = res.fileId
                    docToSave.copy(media = docToSave.media.copy(logoPath = "", logoCachePath = ""))
                } else {
                    docToSave
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) {
                        sedangMenyimpan = false
                        btnSimpan.isEnabled = true
                        return@runOnUiThread
                    }
                    finishSave(updatedDoc, uploadGagal)
                }
            }
        } else {
            finishSave(docToSave, false)
        }
    }

    private fun cetakTestPreview() {
        if (sedangTestPrint || ioExecutor.isShutdown) return
        val doc = ambilDokumenDariForm()
        val sampleData = StrukKeluarFormatter.buatSampleData(sampleSektorAktif, store.getGlobalSampleValues())
        val teks = StrukKeluarFormatter.formatTeks(doc, sampleData)
        val baris = teks.lines().mapIndexed { idx, line ->
            val isBold = idx == 0 && doc.formatHardware.tebalHeader.enabled
            PrinterManager.BarisCetakEscPos(line, isBold)
        }
        if (baris.isEmpty()) return

        val logoPath = doc.media.effectiveLogoPath()
        val logoBitmap = if (doc.media.logoUtama.enabled) {
            pendingLogoBitmap ?: previewLogoBitmap ?: logoPath.takeIf { it.isNotBlank() }?.let { BitmapFactory.decodeFile(it) }
        } else null

        sedangTestPrint = true
        val btn = findViewById<View>(R.id.btnTestPrintPreview)
        btn?.isEnabled = false

        ioExecutor.execute {
            val copies = doc.formatHardware.jumlahCopy.coerceIn(1, 5)
            var hasil = ""
            for (i in 1..copies) {
                hasil = kirimKePrinterThermal(baris, logoBitmap, doc.formatHardware.lebarKertasMm)
                if (!hasil.startsWith("Test print", ignoreCase = true)) break
            }
            runOnUiThread {
                sedangTestPrint = false
                btn?.isEnabled = true
                if (!isFinishing && !isDestroyed) {
                    Toast.makeText(this, hasil, Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun kirimKePrinterThermal(
        baris: List<PrinterManager.BarisCetakEscPos>,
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
            var hasil = "Timeout menunggu respon printer"

            if (isBt) {
                val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
                manager.cetakBarisViaBluetooth(
                    barisList = baris,
                    logoBitmap = logoBitmap,
                    namaPerangkatTujuan = target,
                    lebarKertasMm = lebarMm,
                    onSukses = { nama -> hasil = "Test print BT berhasil: $nama"; latch.countDown() },
                    onGagal = { err -> hasil = "Gagal test print BT: $err"; latch.countDown() }
                )
            } else {
                manager.cetakBarisViaUsb(
                    barisList = baris,
                    logoBitmap = logoBitmap,
                    namaPrinterDefault = cfg.namaPrinter.ifBlank { "USB Printer" },
                    lebarKertasMm = lebarMm,
                    mintaIzinUsbOtomatis = true,
                    onSukses = { nama -> hasil = "Test print USB berhasil: $nama"; latch.countDown() },
                    onGagal = { err -> hasil = "Gagal test print USB: $err"; latch.countDown() }
                )
            }
            latch.await(15, TimeUnit.SECONDS)
            hasil
        } catch (e: Exception) {
            "Gagal test print: ${e.message ?: "error"}"
        } finally {
            manager.tutupExecutor()
        }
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
            refreshPreview()
        }
    }

    private fun terapkanInsets() {
        val bottomBar = findViewById<View>(R.id.barAksiTemplate) ?: return
        val baseLeft = bottomBar.paddingLeft
        val baseRight = bottomBar.paddingRight
        val baseBottom = bottomBar.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(bottomBar) { v, insets ->
            val nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            v.updatePadding(left = baseLeft + nav.left, right = baseRight + nav.right, bottom = baseBottom + nav.bottom)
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

        etTglMasuk = findViewById(R.id.etTglMasuk); etBlnMasuk = findViewById(R.id.etBlnMasuk); etThnMasuk = findViewById(R.id.etThnMasuk)
        etJamMasuk = findViewById(R.id.etJamMasuk); etMenitMasuk = findViewById(R.id.etMenitMasuk); etDetikMasuk = findViewById(R.id.etDetikMasuk)
        etTglKeluar = findViewById(R.id.etTglKeluar); etBlnKeluar = findViewById(R.id.etBlnKeluar); etThnKeluar = findViewById(R.id.etThnKeluar)
        etJamKeluar = findViewById(R.id.etJamKeluar); etMenitKeluar = findViewById(R.id.etMenitKeluar); etDetikKeluar = findViewById(R.id.etDetikKeluar)

        actvLebarKertas = findViewById(R.id.actvLebarKertas)
        etJumlahCopy = findViewById(R.id.etJumlahCopy); etFeedLines = findViewById(R.id.etFeedLines)
        etKarakterGaris = findViewById(R.id.etKarakterGaris); etSpasiFooter = findViewById(R.id.etSpasiFooter); etSpasiBaris = findViewById(R.id.etSpasiBaris)

        swTampilkanJudul = findViewById(R.id.swTampilkanJudul); swTampilkanSubHeader = findViewById(R.id.swTampilkanSubHeader)
        swTampilkanLokasi = findViewById(R.id.swTampilkanLokasi); swTampilkanAlamat = findViewById(R.id.swTampilkanAlamat)
        swTampilkanSubJudul = findViewById(R.id.swTampilkanSubJudul); swTampilkanTiket = findViewById(R.id.swTampilkanTiket)
        swTampilkanGateInOut = findViewById(R.id.swTampilkanGateInOut); swTampilkanOperator = findViewById(R.id.swTampilkanOperator)
        swTampilkanPlatNomor = findViewById(R.id.swTampilkanPlatNomor); swTampilkanDurasi = findViewById(R.id.swTampilkanDurasi)
        swTampilkanBiayaParkir = findViewById(R.id.swTampilkanBiayaParkir); swTampilkanDenda = findViewById(R.id.swTampilkanDenda)
        swTampilkanInfoKartu = findViewById(R.id.swTampilkanInfoKartu); swTampilkanFooter = findViewById(R.id.swTampilkanFooter)

        swModeRingkas = findOptionalSwitch("swModeRingkas"); swTampilkanNomorTiketAsal = findOptionalSwitch("swTampilkanNomorTiketAsal")
        swTampilkanShift = findOptionalSwitch("swTampilkanShift"); etLabelShift = findOptionalEditText("etLabelShift"); etShiftKasirSampel = findOptionalEditText("etShiftKasirSampel")
        swTampilkanJenisKendaraan = findOptionalSwitch("swTampilkanJenisKendaraan"); swTampilkanRincianTarif = findOptionalSwitch("swTampilkanRincianTarif")
        swTampilkanDiskon = findOptionalSwitch("swTampilkanDiskon"); swTampilkanPajakNominal = findOptionalSwitch("swTampilkanPajakNominal")
        swTampilkanCatatanPajak = findOptionalSwitch("swTampilkanCatatanPajak"); swTampilkanStatusLunas = findOptionalSwitch("swTampilkanStatusLunas")
        swDendaHanyaJikaAda = findOptionalSwitch("swDendaHanyaJikaAda"); swTampilkanAlasanKoreksi = findOptionalSwitch("swTampilkanAlasanKoreksi")
        etAlasanKoreksiSampel = findOptionalEditText("etAlasanKoreksiSampel"); swTampilkanSelisihBayar = findOptionalSwitch("swTampilkanSelisihBayar")
        swTampilkanDisclaimer = findOptionalSwitch("swTampilkanDisclaimer"); etTeksDisclaimer = findOptionalEditText("etTeksDisclaimer")
        actvRataDisclaimer = findOptionalAutoComplete("actvRataDisclaimer"); swTampilkanNominalBayar = findOptionalSwitch("swTampilkanNominalBayar")
        swTampilkanKembalian = findOptionalSwitch("swTampilkanKembalian"); swTampilkanSaldoTerpakai = findOptionalSwitch("swTampilkanSaldoTerpakai")
        swTampilkanJenisKartu = findOptionalSwitch("swTampilkanJenisKartu"); swTampilkanReferensiQris = findOptionalSwitch("swTampilkanReferensiQris")
        swAutoCut = findOptionalSwitch("swAutoCut"); swBukaCashDrawer = findOptionalSwitch("swBukaCashDrawer")
        etJedaAntarCopyMs = findOptionalEditText("etJedaAntarCopyMs"); swCetakArsipKasir = findOptionalSwitch("swCetakArsipKasir")
        swTampilkanBarcode = findOptionalSwitch("swTampilkanBarcode"); swTampilkanQr = findOptionalSwitch("swTampilkanQr")

        cardRincianTunai = findOptionalCard("cardRincianTunai"); cardRincianQris = findOptionalCard("cardRincianQris"); cardRincianUangElektronik = findOptionalCard("cardRincianUangElektronik")

        swTampilkanMetodeTunai = findViewById(R.id.swTampilkanMetodeTunai); swTampilkanMetodeQris = findViewById(R.id.swTampilkanMetodeQris); swTampilkanMetodeUangElektronik = findViewById(R.id.swTampilkanMetodeUangElektronik)
        etLabelMetodeTunai = findViewById(R.id.etLabelMetodeTunai); etLabelMetodeQris = findViewById(R.id.etLabelMetodeQris); etLabelMetodeUangElektronik = findViewById(R.id.etLabelMetodeUangElektronik)
        etUangTunaiSampel = findOptionalEditText("etUangTunaiSampel"); tvKembalianTunaiSampel = findOptionalTextView("tvKembalianTunaiSampel")
        etNamaMerchantQris = findOptionalEditText("etNamaMerchantQris", "etMerchantQris", "etQrisMerchant"); etRefQrisSampel = findOptionalEditText("etRefQrisSampel", "etNoReferensiQris", "etReferensiQris")
        etJenisKartuSampel = findOptionalEditText("etJenisKartuSampel"); etNomorKartuDefault = findViewById(R.id.etNomorKartuDefault); etSaldoAwalDefault = findViewById(R.id.etSaldoAwalDefault)
        etNominalTerpotongSampel = findOptionalEditText("etNominalTerpotongSampel"); tvSisaSaldoSampel = findOptionalTextView("tvSisaSaldoSampel")

        etNamaOperator = findViewById(R.id.etNamaOperator); etLabelMasuk = findViewById(R.id.etLabelMasuk); etLabelKeluar = findViewById(R.id.etLabelKeluar)
        etLabelGateMasuk = findViewById(R.id.etLabelGateMasuk); etLabelGateKeluar = findViewById(R.id.etLabelGateKeluar); etLabelOperator = findViewById(R.id.etLabelOperator)
        etLabelPlatNomor = findViewById(R.id.etLabelPlatNomor); etLabelDurasi = findViewById(R.id.etLabelDurasi); etLabelBiayaParkir = findViewById(R.id.etLabelBiayaParkir)
        etLabelDenda = findViewById(R.id.etLabelDenda); etCatatanDenda = findViewById(R.id.etCatatanDenda)

        swTampilkanLogo = findViewById(R.id.swTampilkanLogo); swTebalHeader = findViewById(R.id.swTebalHeader); swTebalBody = findViewById(R.id.swTebalBody)
        swTampilkanGaris = findViewById(R.id.swTampilkanGaris); swGarisSetelahLokasi = findOptionalSwitch("swGarisSetelahLokasi"); swGarisSetelahDurasi = findOptionalSwitch("swGarisSetelahDurasi")

        actvPilihTemplate = findViewById(R.id.actvPilihTemplate); actvRataJudul = findViewById(R.id.actvRataJudul); actvRataSubHeader = findViewById(R.id.actvRataSubHeader)
        actvRataLabelLokasi = findViewById(R.id.actvRataLabelLokasi); actvRataSubJudul = findViewById(R.id.actvRataSubJudul); actvRataAlamat = findViewById(R.id.actvRataAlamat)
        actvRataFooter = findOptionalAutoComplete("actvRataFooter", "actvPerataanFooter"); actvModeTiketTemplate = findViewById(R.id.actvModeTiketTemplate)

        tvStatusFotoGedung = findViewById(R.id.tvStatusFotoGedung); ivPreviewFotoGedung = findViewById(R.id.ivPreviewFotoGedung)
        ivPreviewStrukGedung = findViewById(R.id.ivPreviewStrukGedung); tvPreviewTemplate = findViewById(R.id.tvPreviewTemplate)

        (etJudulTemplate.parent?.parent as? TextInputLayout)?.hint = "Judul bagian atas struk"
    }

    private fun setupDropdowns() {
        val profiles = store.getAllProfiles()
        pasangDropdownAutoComplete(actvPilihTemplate, profiles.map { it.namaProfil }, activeDoc.namaProfil, 240) { idx, _ ->
            val dipilih = profiles.getOrNull(idx) ?: return@pasangDropdownAutoComplete
            activeDoc = dipilih
            sampleSektorAktif = dipilih.modulSektor.sektorAktif
            store.setActiveProfile(dipilih.id)
            isiFormDariDokumen(dipilih)
            perbaruiPreviewFotoGedung()
            refreshPreview()
        }
        pasangDropdownAutoComplete(actvRataJudul, opsiPerataanLabels, rataJudul.label, 160) { p, _ -> rataJudul = opsiPerataan.getOrElse(p) { PerataanTeksStruk.CENTER }; refreshPreview() }
        pasangDropdownAutoComplete(actvRataSubHeader, opsiPerataanLabels, rataSubHeader.label, 160) { p, _ -> rataSubHeader = opsiPerataan.getOrElse(p) { PerataanTeksStruk.CENTER }; refreshPreview() }
        pasangDropdownAutoComplete(actvRataLabelLokasi, opsiPerataanLabels, rataLokasi.label, 160) { p, _ -> rataLokasi = opsiPerataan.getOrElse(p) { PerataanTeksStruk.CENTER }; refreshPreview() }
        pasangDropdownAutoComplete(actvRataSubJudul, opsiPerataanLabels, rataSubJudul.label, 160) { p, _ -> rataSubJudul = opsiPerataan.getOrElse(p) { PerataanTeksStruk.LEFT }; refreshPreview() }
        pasangDropdownAutoComplete(actvRataAlamat, opsiPerataanLabels, rataAlamat.label, 160) { p, _ -> rataAlamat = opsiPerataan.getOrElse(p) { PerataanTeksStruk.CENTER }; refreshPreview() }
        actvRataFooter?.let { pasangDropdownAutoComplete(it, opsiPerataanLabels, rataFooter.label, 160) { p, _ -> rataFooter = opsiPerataan.getOrElse(p) { PerataanTeksStruk.CENTER }; refreshPreview() } }
        actvRataDisclaimer?.let { pasangDropdownAutoComplete(it, opsiPerataanLabels, rataDisclaimer.label, 160) { p, _ -> rataDisclaimer = opsiPerataan.getOrElse(p) { PerataanTeksStruk.CENTER }; refreshPreview() } }
        pasangDropdownAutoComplete(actvModeTiketTemplate, opsiModeTiket, modeTiketAktif, 180) { p, t -> modeTiketAktif = opsiModeTiket.getOrElse(p) { t }; refreshPreview() }
        pasangDropdownAutoComplete(actvLebarKertas, opsiLebarKertas, activeDoc.formatHardware.lebarKertasMm.toString(), 120) { p, t ->
            val lebar = (opsiLebarKertas.getOrElse(p) { t }).toIntOrNull()?.let { if (it == 80) 80 else 58 } ?: 58
            activeDoc = activeDoc.copy(formatHardware = activeDoc.formatHardware.copy(lebarKertasMm = lebar))
            refreshPreview()
        }
    }

    private fun pasangDropdownAutoComplete(view: AutoCompleteTextView, labels: List<String>, initialText: String, minWidthDp: Int, onSelected: (Int, String) -> Unit) {
        view.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, labels))
        view.setText(labels.firstOrNull { it.equals(initialText, true) } ?: initialText, false)
        view.setOnItemClickListener { _, _, pos, _ -> onSelected(pos, labels.getOrElse(pos) { view.text?.toString().orEmpty() }) }
        val openPopup = {
            val w = maxOf(view.width, (minWidthDp * resources.displayMetrics.density).toInt())
            if (w > 0) view.dropDownWidth = w
            view.showDropDown()
        }
        view.setOnClickListener { openPopup() }
        view.setOnFocusChangeListener { _, hasFocus -> if (hasFocus) openPopup() }
    }

    private fun pasangWatcherPreview() {
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { if (!sedangMengisiForm) refreshPreview() }
            override fun afterTextChanged(s: Editable?) = Unit
        }
        listOf(
            etNamaTemplate, etJudulTemplate, etSubHeaderTemplate, etLabelLokasiTemplate, etSubJudulTemplate,
            etKodeGateTemplate, etGateKeluarTemplate, etPlatNomorSampel, etLabelTiketTemplate, etPrefixTiketTemplate,
            etFontHeader, etFontBody, etFooterTemplate, etTglMasuk, etBlnMasuk, etThnMasuk, etJamMasuk, etMenitMasuk, etDetikMasuk,
            etTglKeluar, etBlnKeluar, etThnKeluar, etJamKeluar, etMenitKeluar, etDetikKeluar, etJumlahCopy, etFeedLines,
            etKarakterGaris, etSpasiFooter, etSpasiBaris, etLabelMetodeTunai, etLabelMetodeQris, etLabelMetodeUangElektronik,
            etNomorKartuDefault, etSaldoAwalDefault, etNamaOperator, etLabelMasuk, etLabelKeluar, etLabelGateMasuk,
            etLabelGateKeluar, etLabelOperator, etLabelPlatNomor, etLabelDurasi, etLabelBiayaParkir, etLabelDenda, etCatatanDenda
        ).forEach { it.addTextChangedListener(watcher) }

        etAlamatGedungTemplate.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                alamatGedungEdit = etAlamatGedungTemplate.text.toString()
                if (!sedangMengisiForm) refreshPreview()
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        listOf(
            swTampilkanJudul, swTampilkanSubHeader, swTampilkanLokasi, swTampilkanAlamat, swTampilkanSubJudul,
            swTampilkanTiket, swTampilkanGateInOut, swTampilkanOperator, swTampilkanPlatNomor, swTampilkanDurasi,
            swTampilkanBiayaParkir, swTampilkanDenda, swTampilkanInfoKartu, swTampilkanFooter,
            swTampilkanMetodeTunai, swTampilkanMetodeQris, swTampilkanMetodeUangElektronik,
            swTampilkanLogo, swTebalHeader, swTebalBody, swTampilkanGaris
        ).forEach { sw ->
            sw.setOnCheckedChangeListener { _, _ ->
                if (!sedangMengisiForm) {
                    sinkronVisibilitasKontenMetode()
                    perbaruiPreviewFotoGedung()
                    refreshPreview()
                }
            }
        }
    }

    private fun sinkronVisibilitasKontenMetode() {
        listOfNotNull(etLabelMetodeTunai.parent?.parent as? View, etUangTunaiSampel?.parent?.parent as? View, tvKembalianTunaiSampel)
            .forEach { it.isVisible = swTampilkanMetodeTunai.isChecked }
        listOfNotNull(etLabelMetodeQris.parent?.parent as? View, etNamaMerchantQris?.parent?.parent as? View, etRefQrisSampel?.parent?.parent as? View)
            .forEach { it.isVisible = swTampilkanMetodeQris.isChecked }
        listOfNotNull(etLabelMetodeUangElektronik.parent?.parent as? View, etJenisKartuSampel?.parent?.parent as? View, etNomorKartuDefault.parent?.parent as? View, etSaldoAwalDefault.parent?.parent as? View, etNominalTerpotongSampel?.parent?.parent as? View, tvSisaSaldoSampel)
            .forEach { it.isVisible = swTampilkanMetodeUangElektronik.isChecked }
        cardRincianTunai?.isVisible = true
        cardRincianQris?.isVisible = true
        cardRincianUangElektronik?.isVisible = true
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
        etTglMasuk.setText(tgl); etBlnMasuk.setText(bln); etThnMasuk.setText(thn); etJamMasuk.setText(jam); etMenitMasuk.setText(mnt); etDetikMasuk.setText(dtk)
        etTglKeluar.setText(tgl); etBlnKeluar.setText(bln); etThnKeluar.setText(thn); etJamKeluar.setText(jam); etMenitKeluar.setText(mnt); etDetikKeluar.setText(dtk)
        sedangMengisiForm = prev
        refreshPreview()
    }

    private fun rakitTanggalWaktu(etTgl: EditText, etBln: EditText, etThn: EditText, etJam: EditText, etMenit: EditText, etDetik: EditText, fallback: Calendar): String {
        val tgl = (etTgl.text?.toString()?.trim()?.toIntOrNull() ?: fallback.get(Calendar.DAY_OF_MONTH)).coerceIn(1, 31)
        val bln = (etBln.text?.toString()?.trim()?.toIntOrNull() ?: (fallback.get(Calendar.MONTH) + 1)).coerceIn(1, 12)
        val thn = (etThn.text?.toString()?.trim()?.toIntOrNull() ?: fallback.get(Calendar.YEAR)).coerceIn(1970, 2999)
        val jam = (etJam.text?.toString()?.trim()?.toIntOrNull() ?: fallback.get(Calendar.HOUR_OF_DAY)).coerceIn(0, 23)
        val mnt = (etMenit.text?.toString()?.trim()?.toIntOrNull() ?: fallback.get(Calendar.MINUTE)).coerceIn(0, 59)
        val dtk = (etDetik.text?.toString()?.trim()?.toIntOrNull() ?: fallback.get(Calendar.SECOND)).coerceIn(0, 59)
        return String.format(Locale.ROOT, "%02d/%02d/%04d %02d:%02d:%02d", tgl, bln, thn, jam, mnt, dtk)
    }

    private fun perbaruiPreviewFotoGedung() {
        val showLogo = swTampilkanLogo.isChecked
        val pending = pendingLogoBitmap
        if (pending != null && !pending.isRecycled) {
            tvStatusFotoGedung.text = "Status Logo: Terpasang"
            ivPreviewFotoGedung.setImageBitmap(pending); ivPreviewFotoGedung.isVisible = true
            if (showLogo) {
                ivPreviewStrukGedung.setImageBitmap(pending); ivPreviewStrukGedung.isVisible = true
            } else {
                ivPreviewStrukGedung.setImageDrawable(null); ivPreviewStrukGedung.isVisible = false
            }
            return
        }

        val localPath = activeDoc.media.effectiveLogoPath()
        if (!hapusFotoFlag && localPath.isNotBlank() && !ioExecutor.isShutdown) {
            ioExecutor.execute {
                val decoded = runCatching { BitmapFactory.decodeFile(localPath) }.getOrNull()
                runOnUiThread {
                    if (isFinishing || isDestroyed) {
                        decoded?.takeIf { !it.isRecycled }?.recycle()
                        return@runOnUiThread
                    }
                    if (decoded != null) {
                        replacePreviewBitmap(decoded)
                        tvStatusFotoGedung.text = "Status Logo: Terpasang (Cache)"
                        ivPreviewFotoGedung.setImageBitmap(decoded); ivPreviewFotoGedung.isVisible = true
                        if (swTampilkanLogo.isChecked) {
                            ivPreviewStrukGedung.setImageBitmap(decoded); ivPreviewStrukGedung.isVisible = true
                        } else {
                            ivPreviewStrukGedung.setImageDrawable(null); ivPreviewStrukGedung.isVisible = false
                        }
                    } else {
                        muatLogoDariCloudJikaAda()
                    }
                }
            }
            return
        }

        if (!hapusFotoFlag && fotoUrlEdit.isNotBlank()) {
            muatLogoDariCloudJikaAda()
            return
        }

        replacePreviewBitmap(null)
        tvStatusFotoGedung.text = "Status Logo: Belum dipilih"
        ivPreviewFotoGedung.setImageDrawable(null); ivPreviewFotoGedung.isVisible = false
        ivPreviewStrukGedung.setImageDrawable(null); ivPreviewStrukGedung.isVisible = false
    }

    private fun muatLogoDariCloudJikaAda() {
        if (fotoUrlEdit.isBlank() || ioExecutor.isShutdown) {
            replacePreviewBitmap(null)
            tvStatusFotoGedung.text = "Status Logo: Belum dipilih"
            ivPreviewFotoGedung.setImageDrawable(null); ivPreviewFotoGedung.isVisible = false
            ivPreviewStrukGedung.setImageDrawable(null); ivPreviewStrukGedung.isVisible = false
            return
        }
        tvStatusFotoGedung.text = "Status Logo: Memuat dari cloud..."
        val cacheDir = File(cacheDir, "template_logos").apply { mkdirs() }
        val cacheFile = File(cacheDir, "cache_${activeDoc.id}.png")
        ioExecutor.execute {
            val ok = runCatching { FotoStorageClient.downloadKeFile(fotoUrlEdit, cacheFile) }.getOrDefault(false)
            val dl = if (ok && cacheFile.exists()) runCatching { BitmapFactory.decodeFile(cacheFile.absolutePath) }.getOrNull() else null
            runOnUiThread {
                if (isFinishing || isDestroyed) {
                    dl?.takeIf { !it.isRecycled }?.recycle()
                    return@runOnUiThread
                }
                if (dl != null) {
                    replacePreviewBitmap(dl)
                    tvStatusFotoGedung.text = "Status Logo: Terpasang (Cloud)"
                    ivPreviewFotoGedung.setImageBitmap(dl); ivPreviewFotoGedung.isVisible = true
                    if (swTampilkanLogo.isChecked) {
                        ivPreviewStrukGedung.setImageBitmap(dl); ivPreviewStrukGedung.isVisible = true
                    } else {
                        ivPreviewStrukGedung.setImageDrawable(null); ivPreviewStrukGedung.isVisible = false
                    }
                } else {
                    tvStatusFotoGedung.text = "Status Logo: Gagal memuat dari cloud"
                }
            }
        }
    }

    private fun findOptionalEditText(vararg names: String): EditText? =
        names.firstNotNullOfOrNull { resources.getIdentifier(it, "id", packageName).takeIf { id -> id != 0 }?.let { id -> findViewById<View?>(id) as? EditText } }

    private fun findOptionalSwitch(vararg names: String): SwitchMaterial? =
        names.firstNotNullOfOrNull { resources.getIdentifier(it, "id", packageName).takeIf { id -> id != 0 }?.let { id -> findViewById<View?>(id) as? SwitchMaterial } }

    private fun findOptionalTextView(vararg names: String): TextView? =
        names.firstNotNullOfOrNull { resources.getIdentifier(it, "id", packageName).takeIf { id -> id != 0 }?.let { id -> findViewById<View?>(id) as? TextView } }

    private fun findOptionalCard(vararg names: String): MaterialCardView? =
        names.firstNotNullOfOrNull { resources.getIdentifier(it, "id", packageName).takeIf { id -> id != 0 }?.let { id -> findViewById<View?>(id) as? MaterialCardView } }

    private fun findOptionalAutoComplete(vararg names: String): AutoCompleteTextView? =
        names.firstNotNullOfOrNull { resources.getIdentifier(it, "id", packageName).takeIf { id -> id != 0 }?.let { id -> findViewById<View?>(id) as? AutoCompleteTextView } }
}
