package id.eparkir.rayns.template

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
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
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.android.material.textfield.TextInputLayout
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class PengaturanTemplateStrukActivity : AppCompatActivity() {

    private data class ProfilKolomTemplate(
        val deskripsiMode: String,
        val tampilkanLabelLokasi: Boolean = true,
        val tampilkanAlamat: Boolean = true,
        val tampilkanSubJudul: Boolean = false,
        val tampilkanGate: Boolean = true,
        val tampilkanPrefixModeTiket: Boolean = true,
        val tampilkanGaris: Boolean = true,
        val tampilkanFotoGedung: Boolean = true,
        val tampilkanFooter: Boolean = true,
        val hintJudul: String = "Judul bagian atas struk",
        val hintGate: String = "Mis. GATE-MOTOR / PINTU-MASUK-MOTOR",
        val hintLabelTiket: String = "Mis. ID Tiket / No. Resi / No. Karcis",
        val hintFooter: String = "Pesan penutup di bagian bawah struk"
    )

    private lateinit var templateStore: TemplateStrukStore

    private lateinit var etNamaTemplate: EditText
    private lateinit var etJudulTemplate: EditText
    private lateinit var etLabelLokasiTemplate: EditText
    private lateinit var etSubJudulTemplate: EditText
    private lateinit var etAlamatGedungTemplate: EditText
    private lateinit var etKodeGateTemplate: EditText
    private lateinit var etLabelTiketTemplate: EditText
    private lateinit var etPrefixTiketTemplate: EditText
    private lateinit var etFontHeader: EditText
    private lateinit var etFontBody: EditText
    private lateinit var etFooterTemplate: EditText

    private lateinit var swTampilkanLogo: SwitchMaterial
    private lateinit var swTebalHeader: SwitchMaterial
    private lateinit var swTebalBody: SwitchMaterial
    private lateinit var swTampilkanGaris: SwitchMaterial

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
    private var fotoGedungUrlEdit: String = ""
    private var fotoGedungFileIdEdit: String = ""
    private var pendingLogoBitmap: Bitmap? = null
    private var hapusFotoGedungFlag: Boolean = false
    private var templateAktif: TemplateStrukKeluar = TemplateStrukKeluar.entries.first()

    private var rataJudul: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var rataLabelLokasi: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var rataSubJudul: PerataanTeksStruk = PerataanTeksStruk.CENTER
    private var rataAlamat: PerataanTeksStruk = PerataanTeksStruk.LEFT
    private var modeTiketAktif: String = TemplateStrukKeluar.entries.first().modeTiketDefault

    private var sedangMengisiForm: Boolean = false
    private var sedangTestPrint: Boolean = false
    private val formatter = StrukKeluarFormatter()
    private val ioExecutor = Executors.newSingleThreadExecutor()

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
                    pendingLogoBitmap = bitmap
                    hapusFotoGedungFlag = false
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
            pendingLogoBitmap = null
            fotoGedungBase64Edit = ""
            fotoGedungUrlEdit = ""
            fotoGedungFileIdEdit = ""
            hapusFotoGedungFlag = true
            perbaruiPreviewFotoGedung()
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
        ioExecutor.shutdownNow()
        super.onDestroy()
    }

    private fun terapkanInsets() {
        val scroll = findViewById<View>(R.id.scrollPengaturanTemplate)
        val baseLeft = scroll.paddingLeft
        val baseRight = scroll.paddingRight
        val baseBottom = scroll.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(scroll) { v, insets ->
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
        etLabelLokasiTemplate = findViewById(R.id.etLabelLokasiTemplate)
        etSubJudulTemplate = findViewById(R.id.etSubJudulTemplate)
        etAlamatGedungTemplate = findViewById(R.id.etAlamatGedungTemplate)
        etKodeGateTemplate = findViewById(R.id.etKodeGateTemplate)
        etLabelTiketTemplate = findViewById(R.id.etLabelTiketTemplate)
        etPrefixTiketTemplate = findViewById(R.id.etPrefixTiketTemplate)
        etFontHeader = findViewById(R.id.etFontHeader)
        etFontBody = findViewById(R.id.etFontBody)
        etFooterTemplate = findViewById(R.id.etFooterTemplate)

        swTampilkanLogo = findViewById(R.id.swTampilkanLogo)
        swTebalHeader = findViewById(R.id.swTebalHeader)
        swTebalBody = findViewById(R.id.swTebalBody)
        swTampilkanGaris = findViewById(R.id.swTampilkanGaris)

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

    private fun cetakTestPreview() {
        if (sedangTestPrint) return
        val teksStruk = tvPreviewTemplate.text?.toString().orEmpty()
        if (teksStruk.isBlank()) {
            Toast.makeText(this, "Preview struk masih kosong", Toast.LENGTH_SHORT).show()
            return
        }
        val custom = ambilCustomDariForm()
        val logoBitmap = if (custom.tampilkanLogo) {
            pendingLogoBitmap
                ?: templateStore.decodeFotoGedungBitmap(fotoGedungBase64Edit)
                ?: templateStore.cacheLogoFile(itemIdEdit ?: templateAktif.kode)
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
            val hasil = kirimKePrinterThermal(teksStruk, logoBitmap)
            runOnUiThread {
                sedangTestPrint = false
                btnTest?.isEnabled = true
                if (isFinishing || isDestroyed) return@runOnUiThread
                Toast.makeText(this, hasil, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun kirimKePrinterThermal(teksStruk: String, logoBitmap: Bitmap?): String {
        return try {
            val cfg = PrinterConfigStore(this).muat()
            val lebarMm = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58
            val manager = PrinterManager(this)
            val isBt = cfg.metodeKoneksi.contains("bluetooth", ignoreCase = true) ||
                cfg.metodeKoneksi.equals("BT", ignoreCase = true)

            val latch = CountDownLatch(1)
            var hasilPesan = "Timeout menunggu respon printer"

            if (isBt) {
                val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
                manager.cetakTeksMentahViaBluetooth(
                    teksStruk = teksStruk,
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
                manager.cetakTeksMentahViaUsb(
                    teksStruk = teksStruk,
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
        }
    }

    private fun profilUntukTemplate(template: TemplateStrukKeluar): ProfilKolomTemplate = when (template) {
        TemplateStrukKeluar.STANDAR_POS -> ProfilKolomTemplate(
            deskripsiMode = "Fokus header, gate POS, tiket, dan ringkasan pembayaran standar.",
            tampilkanAlamat = false,
            tampilkanSubJudul = false,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = false,
            tampilkanGaris = true,
            tampilkanFotoGedung = true
        )
        TemplateStrukKeluar.MALL_MODE_1 -> ProfilKolomTemplate(
            deskripsiMode = "Mall 1: sub-judul dokumen, gate in/out, prefix/mode tiket, dan saldo e-Money.",
            tampilkanAlamat = false,
            tampilkanSubJudul = true,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = true,
            tampilkanGaris = false,
            tampilkanFotoGedung = true,
            hintLabelTiket = "Mis. ID Tiket"
        )
        TemplateStrukKeluar.MALL_MODE_2 -> ProfilKolomTemplate(
            deskripsiMode = "Mall 2: fokus nomor nota, garis tipis, dan sisa saldo kartu.",
            tampilkanAlamat = true,
            tampilkanSubJudul = true,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = true,
            tampilkanGaris = true,
            tampilkanFotoGedung = true,
            hintLabelTiket = "Mis. No. Nota"
        )
        TemplateStrukKeluar.MALL_MODE_3 -> ProfilKolomTemplate(
            deskripsiMode = "Mall 3: rincian sewa, pajak/denda, dan total per gate.",
            tampilkanLabelLokasi = false,
            tampilkanAlamat = true,
            tampilkanSubJudul = true,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = true,
            tampilkanGaris = false,
            tampilkanFotoGedung = false
        )
        TemplateStrukKeluar.MALL_MODE_4 -> ProfilKolomTemplate(
            deskripsiMode = "Mall 4: ticket no, pos keluar, kendaraan, dan info kartu.",
            tampilkanLabelLokasi = false,
            tampilkanAlamat = false,
            tampilkanSubJudul = true,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = true,
            tampilkanGaris = false,
            tampilkanFotoGedung = true,
            hintLabelTiket = "Mis. Ticket No"
        )
        TemplateStrukKeluar.MALL_KOMERSIAL,
        TemplateStrukKeluar.GEDUNG_PERKANTORAN -> ProfilKolomTemplate(
            deskripsiMode = "Komersial/Perkantoran: alamat gedung, garis pemisah, dan logo.",
            tampilkanAlamat = true,
            tampilkanSubJudul = true,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = false,
            tampilkanGaris = true,
            tampilkanFotoGedung = true
        )
        TemplateStrukKeluar.RUKO_MODE_1,
        TemplateStrukKeluar.RUKO_MODE_2,
        TemplateStrukKeluar.RUKO_MODE_3,
        TemplateStrukKeluar.RUKO_MODE_4,
        TemplateStrukKeluar.RUKO_MODE_5 -> ProfilKolomTemplate(
            deskripsiMode = "Ruko: logo atas, identitas lokasi, nopol, gate in/out, prefix tiket, dan tarif.",
            tampilkanLabelLokasi = true,
            tampilkanAlamat = true,
            tampilkanSubJudul = true,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = true,
            tampilkanGaris = true,
            tampilkanFotoGedung = true
        )
        TemplateStrukKeluar.GEDUNG_MODE_1,
        TemplateStrukKeluar.GEDUNG_MODE_2,
        TemplateStrukKeluar.GEDUNG_MODE_3,
        TemplateStrukKeluar.GEDUNG_MODE_4 -> ProfilKolomTemplate(
            deskripsiMode = "Gedung: sub-judul dokumen, alamat gedung, tanpa garis pemisah.",
            tampilkanLabelLokasi = false,
            tampilkanAlamat = true,
            tampilkanSubJudul = true,
            tampilkanGate = template != TemplateStrukKeluar.GEDUNG_MODE_1,
            tampilkanPrefixModeTiket = false,
            tampilkanGaris = false,
            tampilkanFotoGedung = true
        )
        TemplateStrukKeluar.BANK_KCP -> ProfilKolomTemplate(
            deskripsiMode = "Bank KCP: identitas cabang, alamat, dan garis bingkai penuh.",
            tampilkanAlamat = true,
            tampilkanSubJudul = false,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = false,
            tampilkanGaris = true,
            tampilkanFotoGedung = false
        )
        TemplateStrukKeluar.UNIVERSITAS,
        TemplateStrukKeluar.KAMPUS_SEKOLAH,
        TemplateStrukKeluar.RUMAH_SAKIT_KLINIK -> ProfilKolomTemplate(
            deskripsiMode = "Institusi: identitas unit, denda/tarif, tanpa prefix kode tiket.",
            tampilkanAlamat = true,
            tampilkanSubJudul = false,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = false,
            tampilkanGaris = true,
            tampilkanFotoGedung = true,
            hintFooter = "Pesan imbauan area (mis. Hati-hati di jalan)"
        )
        TemplateStrukKeluar.RINGKAS_KASIR,
        TemplateStrukKeluar.RUMAH_MAKAN,
        TemplateStrukKeluar.TOKO_MAINAN,
        TemplateStrukKeluar.PASAR_RAKYAT -> ProfilKolomTemplate(
            deskripsiMode = "Ringkas: hanya kolom inti kasir agar cetak cepat & hemat kertas.",
            tampilkanLabelLokasi = false,
            tampilkanAlamat = false,
            tampilkanSubJudul = false,
            tampilkanGate = false,
            tampilkanPrefixModeTiket = true,
            tampilkanGaris = true,
            tampilkanFotoGedung = false
        )
        TemplateStrukKeluar.KOREKSI_DENDA_TIKET -> ProfilKolomTemplate(
            deskripsiMode = "Koreksi/Denda: khusus rekap biaya parkir, denda/koreksi, dan catatan.",
            tampilkanLabelLokasi = false,
            tampilkanAlamat = false,
            tampilkanSubJudul = true,
            tampilkanGate = true,
            tampilkanPrefixModeTiket = false,
            tampilkanGaris = true,
            tampilkanFotoGedung = false,
            hintFooter = "Catatan verifikasi koreksi / denda"
        )
    }

    private fun terapkanVisibilitasKolom(template: TemplateStrukKeluar) {
        val profil = profilUntukTemplate(template)

        findViewById<TextView>(R.id.tvDeskripsiModeTemplate)?.text = profil.deskripsiMode
        findViewById<View>(R.id.groupFieldLabelLokasi)?.visibility =
            if (profil.tampilkanLabelLokasi) View.VISIBLE else View.GONE
        findViewById<View>(R.id.groupFieldAlamat)?.visibility =
            if (profil.tampilkanAlamat) View.VISIBLE else View.GONE
        findViewById<View>(R.id.groupFieldSubJudul)?.visibility =
            if (profil.tampilkanSubJudul) View.VISIBLE else View.GONE
        findViewById<View>(R.id.groupFieldGate)?.visibility =
            if (profil.tampilkanGate) View.VISIBLE else View.GONE
        findViewById<View>(R.id.groupPrefixModeTiket)?.visibility =
            if (profil.tampilkanPrefixModeTiket) View.VISIBLE else View.GONE
        swTampilkanGaris.visibility =
            if (profil.tampilkanGaris) View.VISIBLE else View.GONE
        findViewById<View>(R.id.groupBlokFotoGedung)?.visibility =
            if (profil.tampilkanFotoGedung) View.VISIBLE else View.GONE
        findViewById<View>(R.id.groupFormFooter)?.visibility =
            if (profil.tampilkanFooter) View.VISIBLE else View.GONE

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
            templateStore.ambilTemplateAktif()
        }

        val itemTersimpan = cariItemTersimpan(itemIdEdit, templateAktif)
        val customAwal = templateStore.ambilCustomTemplate(templateAktif)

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
        modeTiketAktif = modeTiketAwal

        etNamaTemplate.setText(namaAwal)
        etJudulTemplate.setText(judulAwal)
        etLabelLokasiTemplate.setText(labelLokasiAwal)
        etSubJudulTemplate.setText(subJudulAwal)
        etAlamatGedungTemplate.setText(alamatGedungEdit)
        etKodeGateTemplate.setText(kodeGateAwal)
        etLabelTiketTemplate.setText(labelTiketAwal)
        etPrefixTiketTemplate.setText(prefixTiketAwal)
        etFontHeader.setText(templateStore.normalisasiFontSize(fontHeader, 16).toString())
        etFontBody.setText(templateStore.normalisasiFontSize(fontBody, 12).toString())
        etFooterTemplate.setText(footerAwal)

        swTampilkanLogo.isChecked = showLogo
        swTebalHeader.isChecked = boldHeader
        swTebalBody.isChecked = boldBody
        swTampilkanGaris.isChecked = showLine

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
        pasangDropdownAutoComplete(
            view = actvPilihTemplate,
            labels = TemplateStrukKeluar.entries.map { it.labelTampilan },
            initialText = templateAktif.labelTampilan
        ) { position, text ->
            val dipilih = TemplateStrukKeluar.entries.getOrNull(position)
                ?: TemplateStrukKeluar.entries.firstOrNull {
                    it.labelTampilan.equals(text, ignoreCase = true) || it.kode.equals(text, ignoreCase = true)
                }
                ?: templateAktif
            templateAktif = dipilih
            terapkanVisibilitasKolom(dipilih)
            if (!sedangMengisiForm) {
                val custom = templateStore.ambilCustomTemplate(dipilih)
                sedangMengisiForm = true
                etNamaTemplate.setText(dipilih.labelTampilan)
                etJudulTemplate.setText(custom.judul)
                etLabelLokasiTemplate.setText(custom.labelLokasi)
                etSubJudulTemplate.setText(custom.subJudulDokumen)
                alamatGedungEdit = custom.alamatGedung
                etAlamatGedungTemplate.setText(alamatGedungEdit)
                etKodeGateTemplate.setText(custom.kodeGate)
                etLabelTiketTemplate.setText(custom.labelTiket)
                etPrefixTiketTemplate.setText(templateStore.normalisasiPrefixTiket(custom.prefixTiket, dipilih.prefixTiketDefault))
                etFontHeader.setText(custom.ukuranFontHeader.toString())
                etFontBody.setText(custom.ukuranFontBody.toString())
                etFooterTemplate.setText(custom.footer)
                swTampilkanLogo.isChecked = custom.tampilkanLogo
                swTebalHeader.isChecked = custom.tebalHeader
                swTebalBody.isChecked = custom.tebalBody
                swTampilkanGaris.isChecked = custom.tampilkanGaris
                fotoGedungBase64Edit = custom.fotoGedungBase64
                fotoGedungUrlEdit = custom.fotoGedungUrl
                fotoGedungFileIdEdit = custom.fotoGedungFileId
                pendingLogoBitmap = null
                hapusFotoGedungFlag = false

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

        pasangDropdownAutoComplete(actvRataJudul, opsiPerataanLabels, rataJudul.label) { p, t ->
            rataJudul = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.LEFT }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvRataLabelLokasi, opsiPerataanLabels, rataLabelLokasi.label) { p, t ->
            rataLabelLokasi = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.LEFT }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvRataSubJudul, opsiPerataanLabels, rataSubJudul.label) { p, t ->
            rataSubJudul = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.CENTER }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvRataAlamat, opsiPerataanLabels, rataAlamat.label) { p, t ->
            rataAlamat = opsiPerataan.getOrElse(p) { opsiPerataan.firstOrNull { it.label.equals(t, true) } ?: PerataanTeksStruk.LEFT }
            if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
        }
        pasangDropdownAutoComplete(actvModeTiketTemplate, opsiModeTiket, modeTiketAktif) { p, t ->
            modeTiketAktif = templateStore.normalisasiModeTiket(opsiModeTiket.getOrElse(p) { t })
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
            onSelected(position, labels.getOrElse(position) { view.text?.toString().orEmpty() })
        }
        view.setOnClickListener { view.showDropDown() }
        view.setOnFocusChangeListener { _, hasFocus -> if (hasFocus) view.showDropDown() }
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
            etNamaTemplate, etJudulTemplate, etLabelLokasiTemplate, etSubJudulTemplate,
            etKodeGateTemplate, etLabelTiketTemplate, etPrefixTiketTemplate,
            etFontHeader, etFontBody, etFooterTemplate
        ).forEach { it.addTextChangedListener(watcherUmum) }

        etAlamatGedungTemplate.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                alamatGedungEdit = etAlamatGedungTemplate.text.toString()
                if (!sedangMengisiForm) perbaruiPreview(ambilCustomDariForm())
            }
            override fun afterTextChanged(s: Editable?) = Unit
        })

        listOf(swTampilkanLogo, swTebalHeader, swTebalBody, swTampilkanGaris).forEach { sw ->
            sw.setOnCheckedChangeListener { _, _ ->
                if (!sedangMengisiForm) {
                    perbaruiPreviewFotoGedung()
                    perbaruiPreview(ambilCustomDariForm())
                }
            }
        }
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
        pendingLogoBitmap = null
        hapusFotoGedungFlag = true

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

        terapkanVisibilitasKolom(templateAktif)
        perbaruiPreviewFotoGedung()
        perbaruiPreview(ambilCustomDariForm())
        Toast.makeText(this, "Form direset ke default", Toast.LENGTH_SHORT).show()
    }

    private fun ambilCustomDariForm(): CustomTemplateStruk {
        val profil = profilUntukTemplate(templateAktif)
        val tersimpan = templateStore.ambilCustomTemplate(templateAktif)

        val prefixNormal = if (profil.tampilkanPrefixModeTiket) {
            templateStore.normalisasiPrefixTiket(
                etPrefixTiketTemplate.text?.toString(),
                templateAktif.prefixTiketDefault
            )
        } else {
            tersimpan.prefixTiket
        }
        val modeRaw = actvModeTiketTemplate.text?.toString().orEmpty().ifBlank { modeTiketAktif }
        val modeNormal = if (profil.tampilkanPrefixModeTiket) {
            templateStore.normalisasiModeTiket(modeRaw)
        } else {
            tersimpan.modeGenerateTiket
        }
        modeTiketAktif = modeNormal

        val fontHeader = templateStore.normalisasiFontSize(etFontHeader.text.toString().toIntOrNull() ?: 16, 16)
        val fontBody = templateStore.normalisasiFontSize(etFontBody.text.toString().toIntOrNull() ?: 12, 12)

        return CustomTemplateStruk(
            template = templateAktif,
            judul = etJudulTemplate.text.toString().trim(),
            labelLokasi = if (profil.tampilkanLabelLokasi) etLabelLokasiTemplate.text.toString().trim() else tersimpan.labelLokasi,
            subJudulDokumen = if (profil.tampilkanSubJudul) etSubJudulTemplate.text.toString().trim() else tersimpan.subJudulDokumen,
            alamatGedung = if (profil.tampilkanAlamat) alamatGedungEdit.trim() else tersimpan.alamatGedung,
            kodeGate = if (profil.tampilkanGate) {
                etKodeGateTemplate.text.toString().trim().uppercase(Locale.ROOT).ifBlank { templateAktif.kodeGateDefault }
            } else {
                tersimpan.kodeGate
            },
            labelTiket = etLabelTiketTemplate.text.toString().trim().ifBlank { templateAktif.labelTiketDefault },
            prefixTiket = prefixNormal,
            modeGenerateTiket = modeNormal,
            catatanTambahan = "",
            fotoGedungBase64 = if (profil.tampilkanFotoGedung) fotoGedungBase64Edit else tersimpan.fotoGedungBase64,
            fotoGedungUrl = if (profil.tampilkanFotoGedung) fotoGedungUrlEdit else tersimpan.fotoGedungUrl,
            fotoGedungFileId = if (profil.tampilkanFotoGedung) fotoGedungFileIdEdit else tersimpan.fotoGedungFileId,
            tampilkanLogo = if (profil.tampilkanFotoGedung) swTampilkanLogo.isChecked else false,
            ukuranFontHeader = fontHeader,
            ukuranFontBody = fontBody,
            tebalHeader = swTebalHeader.isChecked,
            tebalBody = swTebalBody.isChecked,
            tampilkanGaris = if (profil.tampilkanGaris) swTampilkanGaris.isChecked else tersimpan.tampilkanGaris,
            footer = if (profil.tampilkanFooter) etFooterTemplate.text.toString().trim() else tersimpan.footer,
            rataJudul = rataJudul,
            rataLabelLokasi = rataLabelLokasi,
            rataSubJudul = rataSubJudul,
            rataAlamat = rataAlamat
        )
    }

    private fun perbaruiPreviewFotoGedung() {
        val profil = profilUntukTemplate(templateAktif)
        if (!profil.tampilkanFotoGedung) {
            ivPreviewFotoGedung.setImageDrawable(null)
            ivPreviewFotoGedung.visibility = View.GONE
            ivPreviewStrukGedung.setImageDrawable(null)
            ivPreviewStrukGedung.visibility = View.GONE
            return
        }

        val showLogo = swTampilkanLogo.isChecked
        val localBmp = pendingLogoBitmap ?: templateStore.decodeFotoGedungBitmap(fotoGedungBase64Edit)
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

        val cacheFile = templateStore.cacheLogoFile(itemIdEdit ?: templateAktif.kode)
        if (fotoGedungUrlEdit.isNotBlank() && cacheFile.exists()) {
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

        if (fotoGedungUrlEdit.isNotBlank()) {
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

    private fun perbaruiPreview(custom: CustomTemplateStruk) {
        val nowStr = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).format(Date())
        val contohKode = if (custom.modeGenerateTiket == "ANGKA") "${custom.prefixTiket}000123" else "${custom.prefixTiket}A1B2C3"
        val biayaSampel = 3000L
        val pembayaranSampel = when (custom.template) {
            TemplateStrukKeluar.MALL_MODE_1,
            TemplateStrukKeluar.MALL_MODE_2,
            TemplateStrukKeluar.MALL_MODE_4,
            TemplateStrukKeluar.RUKO_MODE_1,
            TemplateStrukKeluar.RUKO_MODE_5 -> DetailPembayaranKeluar(
                metode = MetodePembayaranKeluar.UANG_ELEKTRONIK,
                nomorKartu = "603298******1234",
                saldoAwal = 50000L,
                saldoTersisa = 50000L - biayaSampel
            )
            else -> DetailPembayaranKeluar()
        }
        val gatePendek = custom.kodeGate.ifBlank { "GATE-OUT" }
            .let { if (it.length > 10) it.take(10).trim() else it }
        val sampel = DataStrukKeluar(
            namaLokasi = custom.labelLokasi,
            alamatLokasi = custom.alamatGedung,
            kodeGate = gatePendek,
            gateKeluar = gatePendek,
            labelTiket = custom.labelTiket,
            kodeTiket = contohKode,
            platNomor = "B 1234 XYZ",
            jenisKendaraan = "MOTOR",
            waktuMasuk = nowStr,
            waktuKeluar = nowStr,
            durasiTeks = "1 Jam",
            biayaParkir = biayaSampel,
            lebarKarakter = 32,
            pembayaran = pembayaranSampel
        )
        tvPreviewTemplate.text = formatter.format(custom, sampel)
        tvPreviewTemplate.textSize = custom.ukuranFontBody.toFloat()
        tvPreviewTemplate.setTypeface(
            Typeface.MONOSPACE,
            if (custom.tebalBody) Typeface.BOLD else Typeface.NORMAL
        )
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
                put("isDefaultItem", item.isDefaultItem)
            })
        }
        prefsList().edit().putString("items_$userScopeKey", arr.toString()).apply()
    }

    private fun simpanPerubahanTemplate() {
        val customAwal = ambilCustomDariForm()
        val namaTemplate = etNamaTemplate.text.toString().trim()
            .ifBlank { customAwal.judul.ifBlank { templateAktif.labelTampilan } }
        val nowMillis = System.currentTimeMillis()
        val isBawaan = itemIdEdit == null || itemIdEdit?.startsWith("bawaan_") == true
        val targetId = if (isBawaan) "override_${templateAktif.kode}" else itemIdEdit!!
        val hapusFlag = hapusFotoGedungFlag

        val simpanLokalDanSync: (CustomTemplateStruk) -> Unit = { finalCustom ->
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
                isDefaultItem = templateStore.ambilTemplateAktif() == templateAktif,
                rataJudul = finalCustom.rataJudul,
                rataLabelLokasi = finalCustom.rataLabelLokasi,
                rataSubJudul = finalCustom.rataSubJudul,
                rataAlamat = finalCustom.rataAlamat
            )

            val daftarCustom = muatCustomItemsLokal().toMutableList()
            val idxExisting = daftarCustom.indexOfFirst { it.id == targetId }
            if (idxExisting >= 0) daftarCustom[idxExisting] = itemBaru else daftarCustom.add(itemBaru)
            simpanCustomItemsLokal(daftarCustom)

            templateStore.simpanCustomTemplate(finalCustom)
            TemplateDbSyncClient.upsertItem(userScopeKey, finalCustom.labelLokasi, itemBaru, nowMillis, hapusFlag)
            if (templateStore.ambilTemplateAktif() == templateAktif) {
                TemplateDbSyncClient.upsertActive(userScopeKey, finalCustom.labelLokasi, finalCustom, nowMillis, hapusFlag)
            }

            Toast.makeText(this, "Template tersimpan", Toast.LENGTH_SHORT).show()
            finish()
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
                val updated = if (res.ok && res.url.isNotBlank()) {
                    customAwal.copy(
                        fotoGedungUrl = res.url,
                        fotoGedungFileId = res.fileId
                    )
                } else {
                    customAwal
                }
                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread
                    simpanLokalDanSync(updated)
                }
            }
        } else {
            simpanLokalDanSync(customAwal)
        }
    }
}
