package id.eparkir.rayns.keluar

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ArrayAdapter
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.ValueEventListener
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.journeyapps.barcodescanner.CaptureActivity
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanIntentResult
import com.journeyapps.barcodescanner.ScanOptions
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.databinding.ActivityKeluarParkirBinding
import id.eparkir.rayns.keluar.config.KeluarFirebaseStore
import id.eparkir.rayns.keluar.controller.KeluarParkirController
import id.eparkir.rayns.keluar.model.DetailKeluarState
import id.eparkir.rayns.model.RingkasanKeluar
import id.eparkir.rayns.model.TiketParkir
import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import id.eparkir.rayns.pembayaran.QrisConfigStore
import id.eparkir.rayns.perangkat.config.PrinterConfigStore
import id.eparkir.rayns.printer.PrinterManager
import id.eparkir.rayns.tarif.config.TarifFirebaseStore
import id.eparkir.rayns.tarif.controller.KalkulatorTarifController
import id.eparkir.rayns.tarif.model.AturanTarifParkir
import id.eparkir.rayns.template.CustomTemplateStruk
import id.eparkir.rayns.template.DataStrukKeluar
import id.eparkir.rayns.template.ItemTemplateStruk
import id.eparkir.rayns.template.PerataanTeksStruk
import id.eparkir.rayns.template.StrukKeluarFormatter
import id.eparkir.rayns.template.TemplateStrukKeluar
import id.eparkir.rayns.template.TemplateStrukStore
import org.json.JSONArray
import java.io.File
import java.io.FileOutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

class KeluarParkirActivity : AppCompatActivity() {

    private data class OpsiTemplateDropdown(
        val labelTampilan: String,
        val jenisEnum: TemplateStrukKeluar,
        val custom: CustomTemplateStruk
    )

    private lateinit var binding: ActivityKeluarParkirBinding
    private lateinit var headerController: PosHeaderController
    private lateinit var keluarStore: KeluarFirebaseStore
    private lateinit var keluarParkirManager: KeluarParkirManager
    private lateinit var keluarParkirController: KeluarParkirController
    private lateinit var templateStrukStore: TemplateStrukStore
    private lateinit var qrisConfigStore: QrisConfigStore
    private lateinit var printerConfigStore: PrinterConfigStore
    private lateinit var printerManager: PrinterManager

    private val tarifStore = TarifFirebaseStore()
    private val kalkulatorTarif = KalkulatorTarifController()
    private val strukFormatter = StrukKeluarFormatter()

    private var aturanTarifAktif: AturanTarifParkir? = null
    private var ringkasanAktif: RingkasanKeluar? = null
    private var stateKeluar: DetailKeluarState = DetailKeluarState()
    private var daftarMasukAktif: List<TiketParkir> = emptyList()
    private var transaksiListener: ValueEventListener? = null
    private var transaksiRef: DatabaseReference? = null

    private var daftarOpsiTemplate: List<OpsiTemplateDropdown> = emptyList()
    private var opsiTemplateTerpilih: OpsiTemplateDropdown? = null

    private var kodeGateAktif: String = ""
    private var namaLokasiAktif: String = ""
    private var alamatLokasiAktif: String = ""

    private var sedangDiHalamanDua: Boolean = false
    private var sedangMemperbaruiJamManual: Boolean = false
    private var sedangMemperbaruiPreview: Boolean = false
    private var previewDieditManual: Boolean = false
    private var waktuMasukManualMillis: Long? = null
    private var waktuKeluarManualMillis: Long? = null

    private var pendingTeksCetak: String? = null
    private var pendingPlatCetak: String = ""
    private var uriFotoPlatSementara: Uri? = null
    private var menungguAksiFotoSetelahIzin: Boolean = false

    private val rupiahFmt = NumberFormat.getNumberInstance(Locale("id", "ID"))
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).apply { isLenient = false }

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.values.all { it }
        val teks = pendingTeksCetak
        val plat = pendingPlatCetak
        pendingTeksCetak = null
        pendingPlatCetak = ""

        if (granted && teks != null) kirimKePrinterBluetooth(teks, plat)
        else if (teks != null) binding.tvStatusKeluar.text = "Status: Struk tampil, namun izin Bluetooth belum diberikan."
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val lanjutFoto = menungguAksiFotoSetelahIzin
        menungguAksiFotoSetelahIzin = false
        if (granted && lanjutFoto) bukaKameraFotoPlat()
        else if (lanjutFoto) perbaruiStatusHalamanAktif("Status: Izin kamera ditolak untuk foto plat kendaraan.")
    }

    private val barcodeScannerLauncher = registerForActivityResult(ScanContract()) { result: ScanIntentResult ->
        val konten = result.contents?.trim().orEmpty()
        if (konten.isEmpty()) {
            perbaruiStatusHalamanAktif("Status: Scan barcode dibatalkan.")
            return@registerForActivityResult
        }
        binding.etPlatKeluar.setText(konten)
        perbaruiStatusHalamanAktif("Status: Barcode terbaca ($konten), mencari tiket...")
        keluarParkirManager.cariTiketAktifByBarcode(
            hasilScan = konten,
            onDitemukan = { ringkasan -> runOnUiThread { terapkanTiketDitemukan(sinkronkanTarif(ringkasan)) } },
            onGagal = { pesan ->
                runOnUiThread {
                    ringkasanAktif = null
                    binding.btnKonfirmasiKeluar.isEnabled = false
                    perbaruiStatusHalamanAktif("Status: $pesan")
                }
            }
        )
    }

    private val takePictureLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { sukses ->
        val uri = uriFotoPlatSementara
        if (!sukses || uri == null) {
            perbaruiStatusHalamanAktif("Status: Pengambilan foto plat dibatalkan.")
            return@registerForActivityResult
        }
        prosesFotoPlatKendaraan(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityKeluarParkirBinding.inflate(layoutInflater)
        setContentView(binding.root)

        keluarStore = KeluarFirebaseStore()
        keluarParkirManager = KeluarParkirManager(keluarStore, tarifStore, kalkulatorTarif)
        keluarParkirController = KeluarParkirController()
        templateStrukStore = TemplateStrukStore(this)
        qrisConfigStore = QrisConfigStore(this)
        printerConfigStore = PrinterConfigStore(this)
        printerManager = PrinterManager(this)

        headerController = PosHeaderController(binding.layoutHeaderPos.root).apply {
            bind(
                title = "Gate Keluar (Check-Out)",
                subtitle = "Hitung durasi, tarif & cetak struk",
                badgeText = "CHECK-OUT",
                isBackNavigation = true,
                onNavClick = { if (sedangDiHalamanDua) tampilkanHalamanSatu() else finish() }
            )
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (sedangDiHalamanDua) tampilkanHalamanSatu()
                else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                }
            }
        })

        binding.btnKonfirmasiKeluar.isEnabled = false
        tampilkanHalamanSatu()

        setupDropdownTemplateDanBayar()
        setupInputJamKeluarDanPembayaran()
        setupPreviewStrukEdit()
        setupAksiCariDanKonfirmasi()
        muatAturanTarifAktif()
        muatLokasiAktif()
        mulaiAmatiKendaraanMasuk()
    }

    override fun onResume() {
        super.onResume()
        muatAturanTarifAktif()
        refreshDaftarTemplateDropdown(pertahankanPilihanSaatIni = true)
        ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
    }

    private fun tampilkanHalamanSatu() {
        sedangDiHalamanDua = false
        binding.layoutHalamanSatuKeluar.visibility = View.VISIBLE
        binding.layoutHalamanDuaKeluar.visibility = View.GONE
        binding.scrollKontenKeluar.post { binding.scrollKontenKeluar.smoothScrollTo(0, 0) }
    }

    private fun tampilkanHalamanDua() {
        sedangDiHalamanDua = true
        binding.layoutHalamanSatuKeluar.visibility = View.GONE
        binding.layoutHalamanDuaKeluar.visibility = View.VISIBLE
        binding.scrollKontenKeluar.post { binding.scrollKontenKeluar.smoothScrollTo(0, 0) }
    }

    private fun perbaruiStatusHalamanAktif(teks: String) {
        if (sedangDiHalamanDua) binding.tvStatusKeluar.text = teks else binding.tvStatusHalamanSatu.text = teks
    }

    private fun muatAturanTarifAktif() {
        tarifStore.muat(
            onSukses = { aturan ->
                runOnUiThread {
                    aturanTarifAktif = aturan
                    keluarParkirManager.terapkanAturanTarif(aturan)
                    ringkasanAktif?.let { current ->
                        val updated = sinkronkanTarif(current, aturan)
                        ringkasanAktif = updated
                        stateKeluar = stateKeluar.copy(
                            tarifAwal = updated.tarifAwal,
                            tarifPerJam = updated.tarifPerJam,
                            biayaParkir = updated.totalBiaya,
                            totalBiaya = updated.totalBiaya
                        )
                        tampilkanRingkasan(updated)
                        hitungKembalianTunai()
                        muatUlangPreviewStruk(updated, paksaTimpaManual = false)
                    }
                }
            },
            onGagal = {}
        )
    }

    private fun sinkronkanTarif(ringkasan: RingkasanKeluar, aturan: AturanTarifParkir? = aturanTarifAktif): RingkasanKeluar {
        val rules = aturan ?: return ringkasan
        val adalahMobil = ringkasan.tiket.jenisKendaraan.trim().equals("MOBIL", ignoreCase = true) ||
            ringkasan.tiket.jenisKendaraan.trim().equals("CAR", ignoreCase = true)

        val tarifAwalBaru = if (adalahMobil) rules.tarifPertamaMobil else rules.tarifPertamaMotor
        val tarifPerJamBaru = if (adalahMobil) rules.tarifBerikutnyaMobil else rules.tarifBerikutnyaMotor
        val selisihMs = (ringkasan.waktuKeluar - ringkasan.tiket.waktuMasuk).coerceAtLeast(0L)
        val durasiJamBaru = keluarParkirManager.hitungDurasiJam(ringkasan.tiket.waktuMasuk, ringkasan.waktuKeluar)
        val durasiMenit = if (selisihMs > 0L) ceil(selisihMs / 60_000.0).toLong() else (durasiJamBaru * 60L)
        val totalBiayaBaru = kalkulatorTarif.hitungTotalTarif(
            jenisKendaraan = ringkasan.tiket.jenisKendaraan,
            durasiMenit = durasiMenit,
            aturan = rules,
            tiketHilang = false
        )

        return ringkasan.copy(
            durasiJam = durasiJamBaru,
            tarifAwal = tarifAwalBaru,
            tarifPerJam = tarifPerJamBaru,
            totalBiaya = totalBiayaBaru
        )
    }

    private fun muatLokasiAktif() {
        keluarParkirManager.muatLokasiAktif { kode, nama, alamat ->
            kodeGateAktif = kode
            namaLokasiAktif = nama
            alamatLokasiAktif = alamat
            runOnUiThread {
                headerController.updateSubtitle(namaLokasiAktif.ifBlank { "Hitung durasi, tarif & cetak struk" })
                headerController.updateBadge(kodeGateAktif.trim().ifBlank { "CHECK-OUT" })
                tampilkanInfoQris()
                ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
            }
        }
    }

    private fun mulaiAmatiKendaraanMasuk() {
        if (transaksiListener != null && transaksiRef != null) return
        val (listener, ref) = keluarParkirManager.amatiKendaraanMasukAktif(
            onUpdate = { daftar ->
                runOnUiThread {
                    daftarMasukAktif = daftar
                    if (daftar.isEmpty()) {
                        binding.tvDaftarMasukKeluar.text = "Kendaraan Masuk Aktif: (0) — Belum ada kendaraan masuk."
                    } else {
                        val ringkas = daftar.take(8).joinToString("\n") { item ->
                            val jamMasuk = if (item.waktuMasuk > 0L) dateFormat.format(Date(item.waktuMasuk)) else "-"
                            "• ${item.platNomor} (${item.jenisKendaraan}) • Masuk: $jamMasuk"
                        }
                        binding.tvDaftarMasukKeluar.text =
                            "Kendaraan Masuk Aktif (${daftar.size}):\n$ringkas\n(Manual plat/kode, Scan Barcode tiket, atau Foto Plat kendaraan)"
                    }
                }
            },
            onError = { pesan -> runOnUiThread { binding.tvDaftarMasukKeluar.text = "Kendaraan Masuk Aktif: Gagal memuat ($pesan)" } }
        )
        transaksiListener = listener
        transaksiRef = ref
    }

    private fun bangunDaftarOpsiTemplate(): List<OpsiTemplateDropdown> {
        val userKey = templateStrukStore.getCurrentUserKey()
        val hasil = mutableListOf<OpsiTemplateDropdown>()

        TemplateStrukKeluar.entries.forEach { enumTpl ->
            hasil.add(OpsiTemplateDropdown(enumTpl.labelTampilan, enumTpl, templateStrukStore.ambilCustomTemplate(enumTpl)))
        }

        val rawJson = getSharedPreferences("eparkir_template_list_$userKey", MODE_PRIVATE)
            .getString("items_$userKey", "[]").orEmpty()

        try {
            val arr = JSONArray(rawJson)
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                if (id.isBlank()) continue
                val jenis = TemplateStrukKeluar.fromKode(obj.optString("jenisKode"))
                val namaTpl = obj.optString("namaTemplate").trim().ifBlank { jenis.labelTampilan }
                val item = ItemTemplateStruk(
                    id = id,
                    namaTemplate = namaTpl,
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
                hasil.add(
                    OpsiTemplateDropdown(
                        labelTampilan = item.namaTemplate,
                        jenisEnum = jenis,
                        custom = CustomTemplateStruk(
                            template = jenis,
                            judul = item.judul.ifBlank { jenis.judulDefault },
                            labelLokasi = item.labelLokasi.ifBlank { jenis.labelLokasiDefault },
                            alamatGedung = item.alamatGedung,
                            catatanTambahan = item.catatanTambahan,
                            fotoGedungBase64 = item.fotoGedungBase64,
                            footer = item.footer.ifBlank { jenis.footerDefault },
                            rataJudul = item.rataJudul,
                            rataLabelLokasi = item.rataLabelLokasi,
                            rataAlamat = item.rataAlamat
                        )
                    )
                )
            }
        } catch (_: Exception) {
        }
        return hasil
    }

    private fun refreshDaftarTemplateDropdown(pertahankanPilihanSaatIni: Boolean) {
        val daftarBaru = bangunDaftarOpsiTemplate()
        daftarOpsiTemplate = daftarBaru

        val targetLabel = if (pertahankanPilihanSaatIni) {
            binding.actvTemplateKeluar.text?.toString()?.trim().orEmpty()
                .ifBlank { opsiTemplateTerpilih?.labelTampilan.orEmpty() }
                .ifBlank { templateStrukStore.ambilTemplateAktif().labelTampilan }
        } else templateStrukStore.ambilTemplateAktif().labelTampilan

        val terpilih = daftarBaru.firstOrNull {
            it.labelTampilan.equals(targetLabel, ignoreCase = true) ||
                it.jenisEnum.name.equals(targetLabel, ignoreCase = true) ||
                it.jenisEnum.kode.equals(targetLabel, ignoreCase = true)
        } ?: daftarBaru.firstOrNull { it.jenisEnum == templateStrukStore.ambilTemplateAktif() } ?: daftarBaru.first()

        opsiTemplateTerpilih = terpilih
        binding.actvTemplateKeluar.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarBaru.map { it.labelTampilan }))
        binding.actvTemplateKeluar.setText(terpilih.labelTampilan, false)
    }

    private fun setupDropdownTemplateDanBayar() {
        refreshDaftarTemplateDropdown(pertahankanPilihanSaatIni = false)
        binding.actvTemplateKeluar.setOnItemClickListener { _, _, position, _ ->
            val dipilih = daftarOpsiTemplate.getOrElse(position) {
                val aktif = templateStrukStore.ambilTemplateAktif()
                OpsiTemplateDropdown(aktif.labelTampilan, aktif, templateStrukStore.ambilCustomTemplate(aktif))
            }
            opsiTemplateTerpilih = dipilih
            templateStrukStore.simpanTemplateAktif(dipilih.jenisEnum)
            previewDieditManual = false
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = true) }
        }

        val daftarMetode = MetodePembayaranKeluar.entries
        binding.actvMetodeBayarKeluar.setAdapter(ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarMetode.map { it.name }))
        val metodeAwal = daftarMetode.firstOrNull { it.name.equals("TUNAI", ignoreCase = true) } ?: daftarMetode.first()
        binding.actvMetodeBayarKeluar.setText(metodeAwal.name, false)
        tampilkanPanelMetodeBayar(metodeAwal)

        binding.actvMetodeBayarKeluar.setOnItemClickListener { _, _, position, _ ->
            val metodeDipilih = daftarMetode.getOrElse(position) { metodeAwal }
            stateKeluar = keluarParkirController.perbaruiMetodePembayaran(stateKeluar, metodeDipilih)
            tampilkanPanelMetodeBayar(metodeDipilih)
            hitungKembalianTunai()
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
        }
    }

    private fun ambilOpsiTemplateTerpilih(): OpsiTemplateDropdown {
        val raw = binding.actvTemplateKeluar.text?.toString()?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            daftarOpsiTemplate.firstOrNull {
                it.labelTampilan.equals(raw, ignoreCase = true) ||
                    it.jenisEnum.name.equals(raw, ignoreCase = true) ||
                    it.jenisEnum.kode.equals(raw, ignoreCase = true)
            }?.let { return it }
        }
        val aktif = templateStrukStore.ambilTemplateAktif()
        return opsiTemplateTerpilih ?: OpsiTemplateDropdown(aktif.labelTampilan, aktif, templateStrukStore.ambilCustomTemplate(aktif))
    }

    private fun ambilMetodeTerpilih(): MetodePembayaranKeluar {
        val raw = binding.actvMetodeBayarKeluar.text?.toString()?.trim().orEmpty()
        return MetodePembayaranKeluar.entries.firstOrNull {
            it.name.equals(raw, ignoreCase = true) || it.name.replace("_", " ").equals(raw, ignoreCase = true)
        } ?: stateKeluar.metodePembayaran
    }

    private fun tampilkanPanelMetodeBayar(metode: MetodePembayaranKeluar) {
        val nama = metode.name.uppercase()
        binding.containerPembayaranTunai.visibility = if (nama.contains("TUNAI") || nama.contains("CASH")) View.VISIBLE else View.GONE
        binding.containerPembayaranQris.visibility = if (nama.contains("QRIS")) View.VISIBLE else View.GONE
        binding.containerPembayaranKartu.visibility =
            if (nama.contains("KARTU") || nama.contains("CARD") || nama.contains("EMONEY") ||
                nama.contains("E_MONEY") || nama.contains("UANG_ELEKTRONIK") || nama.contains("ELEKTRONIK")
            ) View.VISIBLE else View.GONE
        if (nama.contains("QRIS")) tampilkanInfoQris()
    }

    private fun tampilkanInfoQris() {
        val kunciLokasi = kodeGateAktif.ifBlank { namaLokasiAktif }
        val merchant = qrisConfigStore.ambilNamaMerchant(kunciLokasi).ifBlank { qrisConfigStore.ambilNamaMerchant("").ifBlank { "QRIS Parkir" } }
        binding.tvMerchantQrisKeluar.text = "Merchant: $merchant"
        val qrisBase64 = qrisConfigStore.ambilQrisBase64(kunciLokasi).ifBlank { qrisConfigStore.ambilQrisBase64("") }
        binding.ivQrisKeluar.setImageBitmap(qrisConfigStore.decodeBitmap(qrisBase64))
    }

    private fun setupInputJamKeluarDanPembayaran() {
        binding.etUangDiterimaKeluar.doAfterTextChanged {
            hitungKembalianTunai()
            ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) }
        }
        binding.etRefQrisKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etNamaKartuKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etNomorKartuKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etSaldoAwalKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etBayarKartuKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etSisaSaldoKeluar.doAfterTextChanged { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = false) } }
        binding.etWaktuMasukManual.doAfterTextChanged { if (!sedangMemperbaruiJamManual) terapkanJamManual(false) }
        binding.etWaktuKeluarManual.doAfterTextChanged { if (!sedangMemperbaruiJamManual) terapkanJamManual(false) }
        binding.btnHitungUlangJamKeluar.setOnClickListener { terapkanJamManual(true) }
    }

    private fun setupPreviewStrukEdit() {
        binding.etPreviewStrukKeluar.doAfterTextChanged { if (!sedangMemperbaruiPreview) previewDieditManual = true }
        binding.btnResetPreviewStruk.setOnClickListener { ringkasanAktif?.let { muatUlangPreviewStruk(it, paksaTimpaManual = true) } }
    }

    private fun susunDetailPembayaranSaatIni(totalTagihan: Long): DetailPembayaranKeluar {
        val metode = ambilMetodeTerpilih()
        val uangDiterima = binding.etUangDiterimaKeluar.text?.toString()?.trim()?.toLongOrNull() ?: totalTagihan
        val kembalian = (uangDiterima - totalTagihan).coerceAtLeast(0L)
        val refQris = binding.etRefQrisKeluar.text?.toString()?.trim().orEmpty()
        val namaKartuInput = binding.etNamaKartuKeluar.text?.toString()?.trim().orEmpty()
        val nomorKartuInput = binding.etNomorKartuKeluar.text?.toString()?.trim().orEmpty()
        val nomorKartuGabungan = when {
            namaKartuInput.isNotBlank() && nomorKartuInput.isNotBlank() -> "$namaKartuInput - $nomorKartuInput"
            nomorKartuInput.isNotBlank() -> nomorKartuInput
            else -> namaKartuInput
        }
        val saldoAwalKartu = binding.etSaldoAwalKeluar.text?.toString()?.trim()?.toLongOrNull() ?: 0L
        val bayarKartu = binding.etBayarKartuKeluar.text?.toString()?.trim()?.toLongOrNull() ?: totalTagihan
        val sisaSaldoRaw = binding.etSisaSaldoKeluar.text?.toString()?.trim().orEmpty()
        val kunciLokasi = kodeGateAktif.ifBlank { namaLokasiAktif }
        val merchantQris = qrisConfigStore.ambilNamaMerchant(kunciLokasi).ifBlank { qrisConfigStore.ambilNamaMerchant("") }

        return stateKeluar.detailPembayaran.copy(
            metode = metode,
            tagihanParkir = totalTagihan,
            uangDiterima = uangDiterima,
            kembalian = kembalian,
            nomorReferensiQris = refQris,
            namaMerchantQris = merchantQris,
            qrisTersedia = merchantQris.isNotBlank() || refQris.isNotBlank(),
            nomorKartu = nomorKartuGabungan,
            saldoAwal = saldoAwalKartu,
            pembayaranParkirKartu = bayarKartu,
            saldoTersisa = sisaSaldoRaw.toLongOrNull() ?: 0L,
            saldoTersisaDieditManual = sisaSaldoRaw.isNotEmpty()
        )
    }

    private fun susunTeksStrukDariState(
        ringkasan: RingkasanKeluar,
        detailBayar: DetailPembayaranKeluar,
        templateAktif: TemplateStrukKeluar,
        customOverride: CustomTemplateStruk? = null
    ): String {
        val customTemplate = customOverride ?: templateStrukStore.ambilCustomTemplate(templateAktif)
        val lebarKarakter = if (printerConfigStore.muat().lebarKertasMm >= 80) 42 else 32
        val idTiket = ringkasan.tiket.id
        val lokasiStr = namaLokasiAktif.ifBlank { keluarStore.ambilNamaLokasi(idTiket) }
        val gateStr = kodeGateAktif.ifBlank { keluarStore.ambilKodeGate(idTiket) }

        val dataStruk = DataStrukKeluar(
            namaLokasi = lokasiStr,
            alamatLokasi = alamatLokasiAktif.ifBlank { customTemplate.alamatGedung },
            kodeGate = gateStr,
            gateKeluar = kodeGateAktif.ifBlank { gateStr },
            kodeTiket = keluarStore.ambilKodeBarcode(idTiket).ifBlank { idTiket },
            platNomor = ringkasan.tiket.platNomor,
            jenisKendaraan = ringkasan.tiket.jenisKendaraan,
            waktuMasuk = if (ringkasan.tiket.waktuMasuk > 0L) dateFormat.format(Date(ringkasan.tiket.waktuMasuk)) else "",
            waktuKeluar = if (ringkasan.waktuKeluar > 0L) dateFormat.format(Date(ringkasan.waktuKeluar)) else "",
            durasiTeks = "${ringkasan.durasiJam} Jam",
            biayaParkir = ringkasan.totalBiaya,
            biayaDenda = stateKeluar.biayaDenda,
            catatanPajak = customTemplate.catatanTambahan,
            lebarKarakter = lebarKarakter,
            pembayaran = detailBayar
        )
        return strukFormatter.format(customTemplate, dataStruk).ifBlank {
            susunStrukFallback(ringkasan, detailBayar, detailBayar.uangDiterima ?: ringkasan.totalBiaya, detailBayar.kembalian)
        }
    }

    private fun muatUlangPreviewStruk(ringkasan: RingkasanKeluar, paksaTimpaManual: Boolean) {
        if (previewDieditManual && !paksaTimpaManual) return
        val opsiTerpilih = ambilOpsiTemplateTerpilih()
        val teksPreview = susunTeksStrukDariState(
            ringkasan = ringkasan,
            detailBayar = susunDetailPembayaranSaatIni(ringkasan.totalBiaya),
            templateAktif = opsiTerpilih.jenisEnum,
            customOverride = opsiTerpilih.custom
        )
        sedangMemperbaruiPreview = true
        binding.etPreviewStrukKeluar.setText(teksPreview)
        sedangMemperbaruiPreview = false
        if (paksaTimpaManual) previewDieditManual = false
    }

    private fun terapkanJamManual(tampilkanPesanError: Boolean) {
        val current = ringkasanAktif ?: return
        val masukStr = binding.etWaktuMasukManual.text?.toString()?.trim().orEmpty()
        val keluarStr = binding.etWaktuKeluarManual.text?.toString()?.trim().orEmpty()

        if (masukStr.isEmpty() || keluarStr.isEmpty()) {
            if (tampilkanPesanError) binding.tvStatusKeluar.text = "Status: Jam masuk dan jam keluar tidak boleh kosong (dd/MM/yyyy HH:mm:ss)."
            return
        }
        val parsedMasuk = parseWaktuKeluarInput(masukStr)
        val parsedKeluar = parseWaktuKeluarInput(keluarStr)
        if (parsedMasuk == null || parsedKeluar == null) {
            if (tampilkanPesanError) binding.tvStatusKeluar.text = "Status: Format jam tidak valid. Gunakan dd/MM/yyyy HH:mm:ss atau dd/MM/yyyy HH:mm"
            return
        }
        if (parsedKeluar < parsedMasuk) {
            if (tampilkanPesanError) binding.tvStatusKeluar.text = "Status: Jam keluar tidak boleh lebih awal dari jam masuk."
            return
        }

        waktuMasukManualMillis = parsedMasuk
        waktuKeluarManualMillis = parsedKeluar
        val ringkasanBaru = sinkronkanTarif(
            keluarParkirManager.buatRingkasanKeluar(current.tiket.copy(waktuMasuk = parsedMasuk), parsedKeluar, aturanTarifAktif),
            aturanTarifAktif
        )
        ringkasanAktif = ringkasanBaru
        stateKeluar = stateKeluar.copy(
            waktuMasuk = ringkasanBaru.tiket.waktuMasuk,
            waktuKeluar = ringkasanBaru.waktuKeluar,
            durasiJam = ringkasanBaru.durasiJam,
            tarifAwal = ringkasanBaru.tarifAwal,
            tarifPerJam = ringkasanBaru.tarifPerJam,
            biayaParkir = ringkasanBaru.totalBiaya,
            totalBiaya = ringkasanBaru.totalBiaya
        )
        tampilkanRingkasan(ringkasanBaru)
        hitungKembalianTunai()
        muatUlangPreviewStruk(ringkasanBaru, paksaTimpaManual = false)
        if (tampilkanPesanError) {
            binding.tvStatusKeluar.text =
                "Status: Jam masuk & keluar diperbarui • Durasi ${ringkasanBaru.durasiJam} Jam • Total Rp ${rupiahFmt.format(ringkasanBaru.totalBiaya)}."
        }
    }

    private fun parseWaktuKeluarInput(raw: String): Long? {
        for (pattern in listOf("dd/MM/yyyy HH:mm:ss", "dd/MM/yyyy HH:mm")) {
            try {
                val fmt = SimpleDateFormat(pattern, Locale("id", "ID")).apply { isLenient = false }
                val dt = fmt.parse(raw)
                if (dt != null && dt.time > 0L) return dt.time
            } catch (_: Exception) {
            }
        }
        return null
    }

    private fun hitungKembalianTunai() {
        val total = ringkasanAktif?.totalBiaya ?: stateKeluar.totalBiaya
        val diterima = binding.etUangDiterimaKeluar.text?.toString()?.trim()?.toLongOrNull() ?: 0L
        val kembalian = (diterima - total).coerceAtLeast(0L)
        binding.tvKembalianKeluar.text = "Kembalian: Rp ${rupiahFmt.format(kembalian)}"
    }

    private fun setupAksiCariDanKonfirmasi() {
        binding.btnKembaliCariTiket.setOnClickListener { tampilkanHalamanSatu() }

        binding.btnCariTiket.setOnClickListener {
            val plat = binding.etPlatKeluar.text?.toString().orEmpty()
            binding.btnCariTiket.isEnabled = false
            binding.btnKonfirmasiKeluar.isEnabled = false
            perbaruiStatusHalamanAktif("Status: Mencari tiket kendaraan masuk...")

            keluarParkirManager.cariTiketAktifByPlat(
                platNomor = plat,
                onDitemukan = { ringkasan ->
                    runOnUiThread {
                        binding.btnCariTiket.isEnabled = true
                        terapkanTiketDitemukan(sinkronkanTarif(ringkasan))
                    }
                },
                onGagal = { pesan ->
                    runOnUiThread {
                        binding.btnCariTiket.isEnabled = true
                        ringkasanAktif = null
                        binding.btnKonfirmasiKeluar.isEnabled = false
                        perbaruiStatusHalamanAktif("Status: $pesan")
                    }
                }
            )
        }

        binding.btnScanBarcodeTiket.setOnClickListener {
            barcodeScannerLauncher.launch(
                ScanOptions().apply {
                    captureActivity = CaptureActivity::class.java
                    setDesiredBarcodeFormats(ScanOptions.ALL_CODE_TYPES)
                    setPrompt("Arahkan kamera secara horizontal ke barcode / QR tiket masuk")
                    setBeepEnabled(true)
                    setOrientationLocked(true)
                    addExtra("SCAN_ORIENTATION", ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
                }
            )
        }

        binding.btnFotoPlatKeluar.setOnClickListener {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
                bukaKameraFotoPlat()
            } else {
                menungguAksiFotoSetelahIzin = true
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }

        binding.btnKonfirmasiKeluar.setOnClickListener {
            val data = ringkasanAktif ?: return@setOnClickListener
            if (ambilMetodeTerpilih() == MetodePembayaranKeluar.TUNAI) {
                val uangDiterima = binding.etUangDiterimaKeluar.text?.toString()?.trim()?.toLongOrNull() ?: 0L
                if (uangDiterima < data.totalBiaya) {
                    binding.tvStatusKeluar.text =
                        "Status: Uang tunai kurang dari tagihan (Rp ${rupiahFmt.format(data.totalBiaya)})."
                    return@setOnClickListener
                }
            }

            binding.btnKonfirmasiKeluar.isEnabled = false
            binding.tvStatusKeluar.text = "Status: Memproses kendaraan keluar..."

            val waktuMasukDipakai = waktuMasukManualMillis ?: data.tiket.waktuMasuk
            val waktuKeluarDipakai = waktuKeluarManualMillis ?: data.waktuKeluar
            val tiketFinal = data.tiket.copy(waktuMasuk = waktuMasukDipakai, waktuKeluar = waktuKeluarDipakai)
            val teksPreviewManual = binding.etPreviewStrukKeluar.text?.toString().orEmpty()
            val pakaiTeksPreview = previewDieditManual && teksPreviewManual.isNotBlank()

            keluarParkirManager.prosesKeluarTiket(
                tiket = tiketFinal,
                waktuKeluarKustom = waktuKeluarDipakai,
                onSukses = { hasilMentah ->
                    runOnUiThread {
                        val waktuKeluarEfektif = if (hasilMentah.waktuKeluar > 0L) hasilMentah.waktuKeluar else waktuKeluarDipakai
                        val hasil = sinkronkanTarif(
                            hasilMentah.copy(
                                tiket = hasilMentah.tiket.copy(waktuMasuk = waktuMasukDipakai, waktuKeluar = waktuKeluarEfektif),
                                waktuKeluar = waktuKeluarEfektif
                            )
                        )
                        ringkasanAktif = null
                        waktuMasukManualMillis = null
                        waktuKeluarManualMillis = null

                        val opsiDipakai = ambilOpsiTemplateTerpilih()
                        val detailBayarBaru = susunDetailPembayaranSaatIni(hasil.totalBiaya)
                        val teksStruk = if (pakaiTeksPreview) teksPreviewManual else susunTeksStrukDariState(
                            hasil, detailBayarBaru, opsiDipakai.jenisEnum, opsiDipakai.custom
                        )

                        val session = keluarStore.getOperatorSession()
                        keluarStore.perbaruiTransaksi(
                            transaksiId = hasil.tiket.id,
                            data = hashMapOf(
                                "operatorUid" to session.uid,
                                "operatorEmail" to session.email.orEmpty(),
                                "waktuMasuk" to waktuMasukDipakai,
                                "waktuMasukMillis" to waktuMasukDipakai,
                                "waktuMasukStr" to dateFormat.format(Date(waktuMasukDipakai)),
                                "durasiJam" to hasil.durasiJam,
                                "biayaParkir" to hasil.totalBiaya,
                                "totalBiaya" to hasil.totalBiaya,
                                "tarif" to hasil.totalBiaya,
                                "metodePembayaran" to detailBayarBaru.metode.name
                            )
                        )

                        stateKeluar = stateKeluar.copy(
                            transaksiId = hasil.tiket.id,
                            operatorUid = session.uid,
                            operatorEmail = session.email.orEmpty(),
                            waktuMasuk = hasil.tiket.waktuMasuk,
                            waktuKeluar = hasil.waktuKeluar,
                            durasiJam = hasil.durasiJam,
                            biayaParkir = hasil.totalBiaya,
                            totalBiaya = hasil.totalBiaya,
                            metodePembayaran = detailBayarBaru.metode,
                            templateStruk = opsiDipakai.jenisEnum,
                            detailPembayaran = detailBayarBaru,
                            strukSiapCetak = teksStruk,
                            sudahLunas = true
                        )

                        tampilkanRingkasan(hasil)
                        sedangMemperbaruiPreview = true
                        binding.etPreviewStrukKeluar.setText(teksStruk)
                        sedangMemperbaruiPreview = false
                        binding.etPlatKeluar.text?.clear()
                        binding.containerBingkaiPlatKeluar.visibility = View.GONE
                        binding.tvStatusKeluar.text =
                            "Status: Kendaraan ${hasil.tiket.platNomor} keluar (Rp ${rupiahFmt.format(hasil.totalBiaya)}). Mengirim ke printer..."

                        kirimStrukKePrinterKonfigurasi(teksStruk, hasil.tiket.platNomor)
                    }
                },
                onGagal = { pesan ->
                    runOnUiThread {
                        binding.btnKonfirmasiKeluar.isEnabled = true
                        binding.tvStatusKeluar.text = "Status: $pesan"
                    }
                }
            )
        }
    }

    private fun bukaKameraFotoPlat() {
        val folderFoto = File(cacheDir, "foto_plat_keluar").apply { mkdirs() }
        val fileFoto = File(folderFoto, "plat_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", fileFoto)
        uriFotoPlatSementara = uri
        takePictureLauncher.launch(uri)
    }

    private fun cropAreaPlatNomor(source: Bitmap): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= 0 || h <= 0) return source
        val cropW = (w * 0.80f).toInt().coerceIn(1, w)
        val cropH = (h * 0.32f).toInt().coerceIn(1, h)
        return Bitmap.createBitmap(source, ((w - cropW) / 2).coerceAtLeast(0), ((h - cropH) / 2).coerceAtLeast(0), cropW, cropH)
    }

    private fun simpanBitmapCropKeUri(sourceUri: Uri, cropped: Bitmap): Uri {
        val folderFoto = File(cacheDir, "foto_plat_keluar").apply { mkdirs() }
        val fileCrop = File(folderFoto, "crop_${System.currentTimeMillis()}.jpg")
        FileOutputStream(fileCrop).use { out -> cropped.compress(Bitmap.CompressFormat.JPEG, 92, out) }
        return FileProvider.getUriForFile(this, "${packageName}.fileprovider", fileCrop)
    }

    private fun prosesFotoPlatKendaraan(uri: Uri) {
        val bmpAsli = runCatching { contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) } }.getOrNull()
        val bmpCrop = bmpAsli?.let { cropAreaPlatNomor(it) }
        val uriDiproses = bmpCrop?.let { runCatching { simpanBitmapCropKeUri(uri, it) }.getOrDefault(uri) } ?: uri

        if (bmpCrop != null) {
            binding.containerBingkaiPlatKeluar.visibility = View.VISIBLE
            binding.ivPreviewFotoPlatKeluar.setImageBitmap(bmpCrop)
        }

        perbaruiStatusHalamanAktif("Status: Membaca plat nomor dari area crop...")
        val inputImage = runCatching { InputImage.fromFilePath(this, uriDiproses) }.getOrNull() ?: run {
            perbaruiStatusHalamanAktif("Status: Gagal memproses gambar plat kendaraan.")
            return
        }

        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS).process(inputImage)
            .addOnSuccessListener { visionText ->
                keluarParkirManager.cariTiketAktifDariTeksFotoPlat(
                    teksTerbaca = visionText.text.orEmpty(),
                    daftarAktif = daftarMasukAktif,
                    onDitemukan = { ringkasan ->
                        runOnUiThread {
                            binding.etPlatKeluar.setText(ringkasan.tiket.platNomor)
                            terapkanTiketDitemukan(sinkronkanTarif(ringkasan))
                        }
                    },
                    onGagal = { pesan ->
                        runOnUiThread {
                            ringkasanAktif = null
                            binding.btnKonfirmasiKeluar.isEnabled = false
                            perbaruiStatusHalamanAktif("Status: $pesan")
                        }
                    }
                )
            }
            .addOnFailureListener { err ->
                runOnUiThread { perbaruiStatusHalamanAktif("Status: Gagal mengenali teks plat (${err.localizedMessage ?: "error"}).") }
            }
    }

    private fun terapkanTiketDitemukan(ringkasan: RingkasanKeluar) {
        ringkasanAktif = ringkasan
        waktuMasukManualMillis = ringkasan.tiket.waktuMasuk
        waktuKeluarManualMillis = ringkasan.waktuKeluar
        previewDieditManual = false

        val opsiDipilih = ambilOpsiTemplateTerpilih()
        val session = keluarStore.getOperatorSession()
        val idTiket = ringkasan.tiket.id

        stateKeluar = DetailKeluarState(
            transaksiId = idTiket,
            operatorUid = session.uid,
            operatorEmail = session.email.orEmpty(),
            kodeTiket = keluarStore.ambilKodeBarcode(idTiket).ifBlank { idTiket },
            platNomor = ringkasan.tiket.platNomor,
            jenisKendaraan = ringkasan.tiket.jenisKendaraan,
            waktuMasuk = ringkasan.tiket.waktuMasuk,
            waktuKeluar = ringkasan.waktuKeluar,
            durasiJam = ringkasan.durasiJam,
            tarifAwal = ringkasan.tarifAwal,
            tarifPerJam = ringkasan.tarifPerJam,
            biayaParkir = ringkasan.totalBiaya,
            totalBiaya = ringkasan.totalBiaya,
            kodeGate = keluarStore.ambilKodeGate(idTiket).ifBlank { kodeGateAktif },
            namaLokasi = keluarStore.ambilNamaLokasi(idTiket).ifBlank { namaLokasiAktif },
            alamatLokasi = alamatLokasiAktif,
            metodePembayaran = ambilMetodeTerpilih(),
            templateStruk = opsiDipilih.jenisEnum
        )

        sedangMemperbaruiJamManual = true
        binding.etWaktuMasukManual.setText(if (ringkasan.tiket.waktuMasuk > 0L) dateFormat.format(Date(ringkasan.tiket.waktuMasuk)) else "")
        binding.etWaktuKeluarManual.setText(if (ringkasan.waktuKeluar > 0L) dateFormat.format(Date(ringkasan.waktuKeluar)) else "")
        sedangMemperbaruiJamManual = false

        binding.btnKonfirmasiKeluar.isEnabled = true
        tampilkanRingkasan(ringkasan)
        hitungKembalianTunai()
        muatUlangPreviewStruk(ringkasan, paksaTimpaManual = true)
        tampilkanHalamanDua()
        binding.tvStatusKeluar.text =
            "Status: Tiket ${ringkasan.tiket.platNomor} ditemukan. Silakan periksa/edit jam masuk & keluar, pembayaran & preview struk."
    }

    private fun kirimStrukKePrinterKonfigurasi(teksStruk: String, platNomor: String) {
        val cfg = printerConfigStore.muat()
        val jalur = cfg.metodeKoneksi.trim().uppercase()
        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }

        if (jalur.contains("BT") || jalur.contains("BLUETOOTH")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val needed = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                    .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
                if (needed.isNotEmpty()) {
                    pendingTeksCetak = teksStruk
                    pendingPlatCetak = platNomor
                    bluetoothPermissionLauncher.launch(needed.toTypedArray())
                    return
                }
            }
            kirimKePrinterBluetooth(teksStruk, platNomor, target)
        } else {
            printerManager.cetakTeksMentahViaUsb(
                teksStruk = teksStruk,
                namaPrinterDefault = cfg.namaPrinter.ifBlank { "USB Printer" },
                onSukses = { namaPrinter -> runOnUiThread { binding.tvStatusKeluar.text = "Status: Struk keluar $platNomor tercetak ke USB ($namaPrinter)" } },
                onGagal = { pesanUsb -> runOnUiThread { binding.tvStatusKeluar.text = "Status: Keluar tersimpan, cetak USB gagal ($pesanUsb)" } }
            )
        }
    }

    private fun kirimKePrinterBluetooth(teksStruk: String, platNomor: String, target: String? = null) {
        printerManager.cetakTeksMentahViaBluetooth(
            teksStruk = teksStruk,
            namaPerangkatTujuan = target,
            onSukses = { namaPrinter -> runOnUiThread { binding.tvStatusKeluar.text = "Status: Struk keluar $platNomor tercetak ke BT ($namaPrinter)" } },
            onGagal = { pesanBt -> runOnUiThread { binding.tvStatusKeluar.text = "Status: Keluar tersimpan, cetak BT gagal ($pesanBt)" } }
        )
    }

    private fun tampilkanRingkasan(ringkasan: RingkasanKeluar) {
        binding.tvRingkasanKeluar.text = """
            Plat Nomor     : ${ringkasan.tiket.platNomor}
            Jenis Kendaraan: ${ringkasan.tiket.jenisKendaraan}
            Waktu Masuk    : ${if (ringkasan.tiket.waktuMasuk > 0L) dateFormat.format(Date(ringkasan.tiket.waktuMasuk)) else "-"}
            Waktu Keluar   : ${if (ringkasan.waktuKeluar > 0L) dateFormat.format(Date(ringkasan.waktuKeluar)) else "-"}
            Durasi Parkir  : ${ringkasan.durasiJam} Jam
            Tarif Awal     : Rp ${rupiahFmt.format(ringkasan.tarifAwal)}
            Tarif / Jam    : Rp ${rupiahFmt.format(ringkasan.tarifPerJam)}
            Total Biaya    : Rp ${rupiahFmt.format(ringkasan.totalBiaya)}
        """.trimIndent()
    }

    private fun susunStrukFallback(
        hasil: RingkasanKeluar,
        detailBayar: DetailPembayaranKeluar,
        uangDiterima: Long,
        kembalian: Long
    ): String {
        val idTiket = hasil.tiket.id
        val lokasiStr = namaLokasiAktif.ifBlank { keluarStore.ambilNamaLokasi(idTiket).ifBlank { "-" } }
        val gateStr = kodeGateAktif.ifBlank { keluarStore.ambilKodeGate(idTiket).ifBlank { "-" } }
        val infoBayar = when (detailBayar.metode.name.uppercase()) {
            "QRIS" -> "Bayar   : QRIS (Ref: ${detailBayar.nomorReferensiQris.ifBlank { "-" }})"
            "UANG_ELEKTRONIK", "E_MONEY", "EMONEY", "KARTU", "CARD" ->
                "Bayar   : ${detailBayar.metode.name}\nKartu   : ${detailBayar.nomorKartu.ifBlank { "-" }}\nSaldo   : Rp ${rupiahFmt.format(detailBayar.saldoAwal)} -> Rp ${rupiahFmt.format(detailBayar.saldoTersisa)}"
            else -> "Bayar   : ${detailBayar.metode.name}\nTunai   : Rp ${rupiahFmt.format(uangDiterima)}\nKembali : Rp ${rupiahFmt.format(kembalian)}"
        }
        return """
            === STRUK PARKIR KELUAR ===
            Lokasi  : $lokasiStr
            Gate    : $gateStr
            Plat    : ${hasil.tiket.platNomor}
            Jenis   : ${hasil.tiket.jenisKendaraan}
            Masuk   : ${if (hasil.tiket.waktuMasuk > 0L) dateFormat.format(Date(hasil.tiket.waktuMasuk)) else "-"}
            Keluar  : ${if (hasil.waktuKeluar > 0L) dateFormat.format(Date(hasil.waktuKeluar)) else "-"}
            Durasi  : ${hasil.durasiJam} Jam
            Total   : Rp ${rupiahFmt.format(hasil.totalBiaya)}
            $infoBayar
            ===========================
        """.trimIndent()
    }

    override fun onDestroy() {
        val listener = transaksiListener
        val ref = transaksiRef
        if (listener != null && ref != null) keluarParkirManager.lepasListenerTransaksi(ref, listener)
        transaksiListener = null
        transaksiRef = null
        super.onDestroy()
    }
}
