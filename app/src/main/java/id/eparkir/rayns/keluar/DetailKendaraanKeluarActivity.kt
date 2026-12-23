package id.eparkir.rayns.keluar

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import id.eparkir.rayns.databinding.ActivityDetailKendaraanKeluarBinding
import id.eparkir.rayns.keluar.config.KeluarFirebaseStore
import id.eparkir.rayns.pembayaran.DetailPembayaranKeluar
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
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
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

class DetailKendaraanKeluarActivity : AppCompatActivity() {

    private enum class HalamanDetail { SATU_DETAIL, DUA_EDIT, TIGA_PREVIEW }

    private data class OpsiTemplateDetail(
        val labelTampilan: String,
        val jenisEnum: TemplateStrukKeluar,
        val custom: CustomTemplateStruk
    )

    private lateinit var binding: ActivityDetailKendaraanKeluarBinding
    private lateinit var store: KeluarFirebaseStore
    private lateinit var templateStore: TemplateStrukStore
    private lateinit var printerConfigStore: PrinterConfigStore
    private lateinit var printerManager: PrinterManager

    private val tarifStore = TarifFirebaseStore()
    private val kalkulatorTarif = KalkulatorTarifController()
    private val formatter = StrukKeluarFormatter()
    private val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale("id", "ID")).apply { isLenient = false }

    private var aturanTarifAktif: AturanTarifParkir? = null
    private var halamanAktif: HalamanDetail = HalamanDetail.SATU_DETAIL
    private var daftarOpsiTemplate: List<OpsiTemplateDetail> = emptyList()
    private var opsiTemplateTerpilih: OpsiTemplateDetail? = null
    private var templateTerpilih: TemplateStrukKeluar = TemplateStrukKeluar.STANDAR_POS
    private var metodePembayaranAktif: MetodePembayaranKeluar = MetodePembayaranKeluar.TUNAI

    private var pendingTeksCetak: String? = null
    private var sedangMengisiForm: Boolean = false
    private var sedangMengisiTarifOtomatis: Boolean = false
    private var tarifDieditManual: Boolean = false

    private var transaksiId: String = ""
    private var platNomor: String = ""
    private var jenisKendaraan: String = ""
    private var waktuMasuk: String = ""
    private var waktuKeluar: String = ""
    private var durasiTeks: String = ""
    private var tarifParkir: Long = 0L
    private var kodeGate: String = ""
    private var namaLokasi: String = ""
    private var alamatLokasi: String = ""

    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val teks = pendingTeksCetak
        pendingTeksCetak = null
        if (grants.values.all { it } && teks != null) {
            kirimKePrinterBluetooth(teks)
        } else if (teks != null) {
            binding.tvStatusDetailKeluar.text = "Status: Izin Bluetooth belum diberikan."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailKendaraanKeluarBinding.inflate(layoutInflater)
        setContentView(binding.root)

        store = KeluarFirebaseStore()
        templateStore = TemplateStrukStore(this)
        printerConfigStore = PrinterConfigStore(this)
        printerManager = PrinterManager(this)
        templateTerpilih = templateStore.ambilTemplateAktif()

        binding.topAppBarDetailKeluar.title = "Detail Kendaraan Keluar"
        binding.topAppBarDetailKeluar.subtitle = "Detail, edit, preview struk & hapus data keluar"
        binding.topAppBarDetailKeluar.setNavigationOnClickListener { tanganiNavigasiKembali() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = tanganiNavigasiKembali()
        })

        transaksiId = intent.getStringExtra("TRANSAKSI_ID").orEmpty().trim()
        platNomor = intent.getStringExtra("PLAT_NOMOR").orEmpty().trim()
        jenisKendaraan = intent.getStringExtra("JENIS_KENDARAAN").orEmpty().trim()
        waktuMasuk = normalisasiWaktuIntent(intent.getStringExtra("WAKTU_MASUK").orEmpty())
        waktuKeluar = normalisasiWaktuIntent(intent.getStringExtra("WAKTU_KELUAR").orEmpty())
        durasiTeks = intent.getStringExtra("DURASI_TEKS").orEmpty().trim()
        tarifParkir = intent.getLongExtra("TARIF_PARKIR", 0L)
        kodeGate = intent.getStringExtra("KODE_GATE").orEmpty().trim()
        namaLokasi = intent.getStringExtra("NAMA_LOKASI").orEmpty().trim()
        alamatLokasi = intent.getStringExtra("ALAMAT_LOKASI").orEmpty().trim()

        setupDropdownMetodePembayaran()
        setupDropdownTemplate()
        pasangAutoFormatTanggalJam(binding.etWaktuMasukKeluarDetail)
        pasangAutoFormatTanggalJam(binding.etWaktuKeluarKeluarDetail)
        setupPerhitunganTarifOtomatis()
        isiFormDariState()
        perbaruiInfoHalamanSatu()
        tampilkanHalaman(HalamanDetail.SATU_DETAIL)
        setupTombolAksi()
        muatAturanTarifAktif()
        muatLokasiJikaKosong()
    }

    override fun onResume() {
        super.onResume()
        refreshDropdownTemplate(pertahankanPilihanSaatIni = true)
    }

    private fun setupDropdownMetodePembayaran() {
        val daftarMetode = MetodePembayaranKeluar.entries
        val adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarMetode.map { it.name })
        binding.actvMetodeBayarDetail.setAdapter(adapter)
        binding.actvMetodeBayarDetail.setText(metodePembayaranAktif.name, false)
        tampilkanPanelPembayaran(metodePembayaranAktif)

        binding.actvMetodeBayarDetail.setOnItemClickListener { _, _, position, _ ->
            val dipilih = daftarMetode.getOrElse(position) { MetodePembayaranKeluar.TUNAI }
            metodePembayaranAktif = dipilih
            tampilkanPanelPembayaran(dipilih)
            hitungKembalianDetail()
        }

        binding.etUangDiterimaDetail.doAfterTextChanged { hitungKembalianDetail() }
    }

    private fun tampilkanPanelPembayaran(metode: MetodePembayaranKeluar) {
        binding.containerBayarTunaiDetail.visibility = if (metode == MetodePembayaranKeluar.TUNAI) View.VISIBLE else View.GONE
        binding.containerBayarQrisDetail.visibility = if (metode == MetodePembayaranKeluar.QRIS) View.VISIBLE else View.GONE
        binding.containerBayarKartuDetail.visibility = if (metode == MetodePembayaranKeluar.UANG_ELEKTRONIK) View.VISIBLE else View.GONE
    }

    private fun hitungKembalianDetail() {
        val tagihan = binding.etTarifKeluarDetail.text?.toString()?.trim()?.toLongOrNull() ?: tarifParkir
        val diterima = binding.etUangDiterimaDetail.text?.toString()?.trim()?.toLongOrNull() ?: 0L
        val kembalian = (diterima - tagihan).coerceAtLeast(0L)
        binding.tvKembalianDetail.text = "Kembalian: ${formatRupiah(kembalian)}"
    }

    private fun susunDetailPembayaran(tagihan: Long): DetailPembayaranKeluar {
        val metode = MetodePembayaranKeluar.entries.firstOrNull {
            it.name.equals(binding.actvMetodeBayarDetail.text?.toString()?.trim(), ignoreCase = true)
        } ?: metodePembayaranAktif
        metodePembayaranAktif = metode

        val diterima = binding.etUangDiterimaDetail.text?.toString()?.trim()?.toLongOrNull() ?: tagihan
        val kembalian = (diterima - tagihan).coerceAtLeast(0L)
        val refQris = binding.etRefQrisDetail.text?.toString()?.trim().orEmpty()
        val noKartu = binding.etNomorKartuDetail.text?.toString()?.trim().orEmpty()
        val saldoAwal = binding.etSaldoAwalDetail.text?.toString()?.trim()?.toLongOrNull() ?: 0L
        val sisaSaldoRaw = binding.etSisaSaldoDetail.text?.toString()?.trim().orEmpty()
        val sisaSaldo = sisaSaldoRaw.toLongOrNull() ?: (saldoAwal - tagihan).coerceAtLeast(0L)

        return DetailPembayaranKeluar(
            metode = metode,
            tagihanParkir = tagihan,
            uangDiterima = diterima,
            kembalian = kembalian,
            nomorReferensiQris = refQris,
            qrisTersedia = refQris.isNotBlank(),
            nomorKartu = noKartu,
            saldoAwal = saldoAwal,
            pembayaranParkirKartu = tagihan,
            saldoTersisa = sisaSaldo,
            saldoTersisaDieditManual = sisaSaldoRaw.isNotEmpty()
        )
    }

    private fun normalisasiWaktuIntent(raw: String): String {
        val bersih = raw.trim()
        if (bersih.isEmpty()) return ""
        val millis = bersih.toLongOrNull()
        return if (millis != null && millis > 1_000_000_000_000L) dateFormat.format(Date(millis)) else bersih
    }

    private fun muatLokasiJikaKosong() {
        if (namaLokasi.isNotBlank() && alamatLokasi.isNotBlank() && kodeGate.isNotBlank()) return
        store.muatLokasiAktif { kode, nama, alamat ->
            runOnUiThread {
                if (kodeGate.isBlank()) kodeGate = kode
                if (namaLokasi.isBlank()) namaLokasi = nama
                if (alamatLokasi.isBlank()) alamatLokasi = alamat
                perbaruiInfoHalamanSatu()
                if (halamanAktif == HalamanDetail.TIGA_PREVIEW) {
                    binding.tvPreviewStrukDetail.text = bangunTeksPreviewStruk()
                }
            }
        }
    }

    private fun muatAturanTarifAktif() {
        tarifStore.muat(
            onSukses = { aturan ->
                runOnUiThread {
                    aturanTarifAktif = aturan
                    if (halamanAktif == HalamanDetail.DUA_EDIT && !tarifDieditManual) {
                        hitungDanTerapkanTarifOtomatis(paksaTimpaManual = false)
                    } else if (tarifParkir == 0L) {
                        hitungDanTerapkanTarifOtomatis(paksaTimpaManual = false)
                        perbaruiInfoHalamanSatu()
                    }
                }
            },
            onGagal = {}
        )
    }

    private fun setupPerhitunganTarifOtomatis() {
        binding.etWaktuMasukKeluarDetail.doAfterTextChanged {
            if (!sedangMengisiForm) {
                tarifDieditManual = false
                hitungDanTerapkanTarifOtomatis(paksaTimpaManual = false)
            }
        }
        binding.etWaktuKeluarKeluarDetail.doAfterTextChanged {
            if (!sedangMengisiForm) {
                tarifDieditManual = false
                hitungDanTerapkanTarifOtomatis(paksaTimpaManual = false)
            }
        }
        binding.rgJenisKeluarDetail.setOnCheckedChangeListener { _, _ ->
            if (!sedangMengisiForm) {
                tarifDieditManual = false
                hitungDanTerapkanTarifOtomatis(paksaTimpaManual = false)
            }
        }
        binding.etTarifKeluarDetail.doAfterTextChanged {
            if (!sedangMengisiForm && !sedangMengisiTarifOtomatis) {
                tarifDieditManual = true
            }
            hitungKembalianDetail()
        }
    }

    private fun hitungTarifDariInput(
        masukStr: String,
        keluarStr: String,
        jenisStr: String,
        fallbackTarif: Long
    ): Pair<Long, String> {
        val mMillis = parseMillis(masukStr)
        val kMillis = parseMillis(keluarStr)
        if (mMillis == null || kMillis == null || kMillis < mMillis) {
            return fallbackTarif to durasiTeks.ifBlank { "-" }
        }

        val selisihMs = (kMillis - mMillis).coerceAtLeast(0L)
        val durasiJam = if (selisihMs <= 0L) 1 else ceil(selisihMs / 3_600_000.0).toInt().coerceAtLeast(1)
        val durasiMenit = if (selisihMs > 0L) ceil(selisihMs / 60_000.0).toLong() else (durasiJam * 60L)
        val aturan = aturanTarifAktif ?: return fallbackTarif to "$durasiJam Jam"

        val tarifOtomatis = kalkulatorTarif.hitungTotalTarif(
            jenisKendaraan = jenisStr,
            durasiMenit = durasiMenit,
            aturan = aturan,
            tiketHilang = false
        )
        return tarifOtomatis to "$durasiJam Jam"
    }

    private fun hitungDanTerapkanTarifOtomatis(paksaTimpaManual: Boolean) {
        if (tarifDieditManual && !paksaTimpaManual) return

        val masukStr = binding.etWaktuMasukKeluarDetail.text?.toString()?.trim().orEmpty()
        val keluarStr = binding.etWaktuKeluarKeluarDetail.text?.toString()?.trim().orEmpty()
        val jenisStr = if (binding.rbMobilKeluarDetail.isChecked) "Mobil" else "Motor"

        val (tarifBaru, durasiBaru) = hitungTarifDariInput(masukStr, keluarStr, jenisStr, tarifParkir)
        durasiTeks = durasiBaru
        tarifParkir = tarifBaru

        sedangMengisiTarifOtomatis = true
        binding.etTarifKeluarDetail.setText(tarifBaru.toString())
        sedangMengisiTarifOtomatis = false

        if (paksaTimpaManual) tarifDieditManual = false
    }

    private fun bangunDaftarOpsiTemplate(): List<OpsiTemplateDetail> {
        val userKey = templateStore.getCurrentUserKey()
        val hasil = mutableListOf<OpsiTemplateDetail>()

        TemplateStrukKeluar.entries.forEach { enumTpl ->
            hasil.add(
                OpsiTemplateDetail(
                    labelTampilan = enumTpl.labelTampilan,
                    jenisEnum = enumTpl,
                    custom = templateStore.ambilCustomTemplate(enumTpl)
                )
            )
        }

        val rawJson = getSharedPreferences("eparkir_template_list_$userKey", MODE_PRIVATE)
            .getString("items_$userKey", "[]")
            .orEmpty()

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
                    OpsiTemplateDetail(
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

    private fun refreshDropdownTemplate(pertahankanPilihanSaatIni: Boolean) {
        val daftarBaru = bangunDaftarOpsiTemplate()
        daftarOpsiTemplate = daftarBaru

        val targetLabel = if (pertahankanPilihanSaatIni) {
            binding.actvTemplateKeluarDetail.text?.toString()?.trim().orEmpty()
                .ifBlank { opsiTemplateTerpilih?.labelTampilan.orEmpty() }
                .ifBlank { templateTerpilih.labelTampilan }
        } else {
            templateTerpilih.labelTampilan
        }

        val terpilih = daftarBaru.firstOrNull {
            it.labelTampilan.equals(targetLabel, ignoreCase = true) ||
                it.jenisEnum.name.equals(targetLabel, ignoreCase = true) ||
                it.jenisEnum.kode.equals(targetLabel, ignoreCase = true)
        } ?: daftarBaru.firstOrNull { it.jenisEnum == templateTerpilih } ?: daftarBaru.first()

        opsiTemplateTerpilih = terpilih
        templateTerpilih = terpilih.jenisEnum

        binding.actvTemplateKeluarDetail.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, daftarBaru.map { it.labelTampilan })
        )
        binding.actvTemplateKeluarDetail.setText(terpilih.labelTampilan, false)
    }

    private fun setupDropdownTemplate() {
        refreshDropdownTemplate(pertahankanPilihanSaatIni = false)
        binding.actvTemplateKeluarDetail.setOnItemClickListener { _, _, position, _ ->
            val dipilih = daftarOpsiTemplate.getOrElse(position) {
                OpsiTemplateDetail(templateTerpilih.labelTampilan, templateTerpilih, templateStore.ambilCustomTemplate(templateTerpilih))
            }
            opsiTemplateTerpilih = dipilih
            templateTerpilih = dipilih.jenisEnum
            templateStore.simpanTemplateAktif(dipilih.jenisEnum)
            if (halamanAktif == HalamanDetail.TIGA_PREVIEW) {
                binding.tvPreviewStrukDetail.text = bangunTeksPreviewStruk()
            }
        }
    }

    private fun ambilOpsiTemplateTerpilih(): OpsiTemplateDetail {
        val raw = binding.actvTemplateKeluarDetail.text?.toString()?.trim().orEmpty()
        if (raw.isNotEmpty()) {
            daftarOpsiTemplate.firstOrNull {
                it.labelTampilan.equals(raw, ignoreCase = true) ||
                    it.jenisEnum.name.equals(raw, ignoreCase = true) ||
                    it.jenisEnum.kode.equals(raw, ignoreCase = true)
            }?.let { return it }
        }
        return opsiTemplateTerpilih ?: OpsiTemplateDetail(
            templateTerpilih.labelTampilan,
            templateTerpilih,
            templateStore.ambilCustomTemplate(templateTerpilih)
        )
    }

    private fun ambilTemplateAktifPilihan(): TemplateStrukKeluar = ambilOpsiTemplateTerpilih().jenisEnum

    private fun pasangAutoFormatTanggalJam(editText: EditText) {
        editText.addTextChangedListener(object : TextWatcher {
            private var sedangMemformat = false
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (sedangMemformat || s == null) return
                val digitsOnly = s.toString().replace("\\D".toRegex(), "").take(14)
                val formatted = formatDigitKeTanggalJam(digitsOnly)
                if (formatted != s.toString()) {
                    sedangMemformat = true
                    editText.setText(formatted)
                    editText.setSelection(formatted.length.coerceAtMost(editText.text.length))
                    sedangMemformat = false
                }
            }
        })
    }

    private fun formatDigitKeTanggalJam(digits: String): String {
        if (digits.isEmpty()) return ""
        val sb = StringBuilder()
        for (i in digits.indices) {
            sb.append(digits[i])
            when (i) {
                1, 3 -> if (i < digits.lastIndex) sb.append('/')
                7 -> if (i < digits.lastIndex) sb.append(' ')
                9, 11 -> if (i < digits.lastIndex) sb.append(':')
            }
        }
        return sb.toString()
    }

    private fun tanganiNavigasiKembali() {
        when (halamanAktif) {
            HalamanDetail.SATU_DETAIL -> finish()
            HalamanDetail.DUA_EDIT, HalamanDetail.TIGA_PREVIEW -> tampilkanHalaman(HalamanDetail.SATU_DETAIL)
        }
    }

    private fun tampilkanHalaman(target: HalamanDetail) {
        halamanAktif = target
        binding.layoutHalamanSatuDetail.visibility = if (target == HalamanDetail.SATU_DETAIL) View.VISIBLE else View.GONE
        binding.layoutHalamanDuaEdit.visibility = if (target == HalamanDetail.DUA_EDIT) View.VISIBLE else View.GONE
        binding.layoutHalamanTigaPreview.visibility = if (target == HalamanDetail.TIGA_PREVIEW) View.VISIBLE else View.GONE
        binding.scrollKontenDetailKeluar.post { binding.scrollKontenDetailKeluar.smoothScrollTo(0, 0) }
    }

    private fun isiFormDariState() {
        sedangMengisiForm = true
        tarifDieditManual = false
        binding.etPlatKeluarDetail.setText(platNomor)
        binding.etWaktuMasukKeluarDetail.setText(waktuMasuk)
        binding.etWaktuKeluarKeluarDetail.setText(waktuKeluar)
        binding.etTarifKeluarDetail.setText(tarifParkir.toString())
        binding.actvMetodeBayarDetail.setText(metodePembayaranAktif.name, false)
        tampilkanPanelPembayaran(metodePembayaranAktif)
        binding.actvTemplateKeluarDetail.setText(opsiTemplateTerpilih?.labelTampilan ?: templateTerpilih.labelTampilan, false)
        if (jenisKendaraan.equals("Mobil", ignoreCase = true)) binding.rbMobilKeluarDetail.isChecked = true
        else binding.rbMotorKeluarDetail.isChecked = true
        sedangMengisiForm = false

        hitungDanTerapkanTarifOtomatis(paksaTimpaManual = true)
        hitungKembalianDetail()
    }

    private fun hitungDurasiTeksJikaAda(masukStr: String, keluarStr: String): String {
        val mMillis = parseMillis(masukStr)
        val kMillis = parseMillis(keluarStr)
        if (mMillis != null && kMillis != null && kMillis >= mMillis) {
            val jam = if (kMillis - mMillis <= 0L) 1 else ceil((kMillis - mMillis) / 3_600_000.0).toInt().coerceAtLeast(1)
            return "$jam Jam"
        }
        return durasiTeks.ifBlank { "-" }
    }

    private fun perbaruiInfoHalamanSatu() {
        val labelLokasi = if (namaLokasi.isNotBlank() || kodeGate.isNotBlank()) {
            "Lokasi: ${namaLokasi.ifBlank { "-" }} (${kodeGate.ifBlank { "-" }})"
        } else "Lokasi: -"
        val durasiLabel = hitungDurasiTeksJikaAda(waktuMasuk, waktuKeluar)

        binding.tvInfoLokasiKeluarDetail.text = labelLokasi
        binding.tvRingkasanDetailKendaraan.text = """
            Plat Nomor     : ${platNomor.ifBlank { "-" }}
            Jenis Kendaraan: ${jenisKendaraan.ifBlank { "-" }}
            Waktu Masuk    : ${waktuMasuk.ifBlank { "-" }}
            Waktu Keluar   : ${waktuKeluar.ifBlank { "-" }}
            Durasi Parkir  : $durasiLabel
            Tarif Parkir   : ${formatRupiah(tarifParkir)}
            Pembayaran     : ${metodePembayaranAktif.name}
        """.trimIndent()
        binding.tvInfoStatusKeluarDetail.text = "Alamat: ${alamatLokasi.ifBlank { "-" }}"
    }

    private fun bangunTeksPreviewStruk(): String {
        val platTerbaru = binding.etPlatKeluarDetail.text?.toString()?.trim()?.uppercase().orEmpty().ifBlank { platNomor }
        val jenisTerbaru = if (binding.rbMobilKeluarDetail.isChecked) "Mobil" else "Motor"
        val masukTerbaru = binding.etWaktuMasukKeluarDetail.text?.toString()?.trim().orEmpty().ifBlank { waktuMasuk }
        val keluarTerbaru = binding.etWaktuKeluarKeluarDetail.text?.toString()?.trim().orEmpty().ifBlank { waktuKeluar }
        val tarifTerbaru = binding.etTarifKeluarDetail.text?.toString()?.trim()?.toLongOrNull() ?: tarifParkir
        val durasiTerbaru = hitungDurasiTeksJikaAda(masukTerbaru, keluarTerbaru)
        val detailBayar = susunDetailPembayaran(tarifTerbaru)

        val opsiDipakai = ambilOpsiTemplateTerpilih()
        templateTerpilih = opsiDipakai.jenisEnum
        val customTemplate = opsiDipakai.custom
        val printerCfg = printerConfigStore.muat()
        val lebarKarakter = if (printerCfg.lebarKertasMm >= 80) 42 else 32

        val dataStruk = DataStrukKeluar(
            namaLokasi = namaLokasi,
            alamatLokasi = alamatLokasi.ifBlank { customTemplate.alamatGedung },
            kodeGate = kodeGate,
            gateKeluar = kodeGate,
            kodeTiket = transaksiId,
            platNomor = platTerbaru,
            jenisKendaraan = jenisTerbaru,
            waktuMasuk = masukTerbaru,
            waktuKeluar = keluarTerbaru,
            durasiTeks = durasiTerbaru,
            biayaParkir = tarifTerbaru,
            catatanPajak = customTemplate.catatanTambahan,
            lebarKarakter = lebarKarakter,
            pembayaran = detailBayar
        )
        return formatter.format(customTemplate, dataStruk)
    }

    private fun cetakStrukDetail(teksStruk: String) {
        val bersih = teksStruk.ifBlank { bangunTeksPreviewStruk() }
        val cfg = printerConfigStore.muat()
        val jalur = cfg.metodeKoneksi.trim().uppercase()
        val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }

        binding.tvStatusDetailKeluar.text = "Status: Mengirim struk ke printer..."

        if (jalur.contains("BT") || jalur.contains("BLUETOOTH")) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val needed = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                    .filter { ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED }
                if (needed.isNotEmpty()) {
                    pendingTeksCetak = bersih
                    bluetoothPermissionLauncher.launch(needed.toTypedArray())
                    return
                }
            }
            kirimKePrinterBluetooth(bersih, target)
        } else {
            printerManager.cetakTeksMentahViaUsb(
                teksStruk = bersih,
                namaPrinterDefault = cfg.namaPrinter.ifBlank { "USB Printer" },
                onSukses = { nama -> runOnUiThread { binding.tvStatusDetailKeluar.text = "Status: Struk $platNomor tercetak ke USB ($nama)." } },
                onGagal = { err -> runOnUiThread { binding.tvStatusDetailKeluar.text = "Status: Gagal cetak USB ($err)." } }
            )
        }
    }

    private fun kirimKePrinterBluetooth(teksStruk: String, target: String? = null) {
        printerManager.cetakTeksMentahViaBluetooth(
            teksStruk = teksStruk,
            namaPerangkatTujuan = target,
            onSukses = { nama -> runOnUiThread { binding.tvStatusDetailKeluar.text = "Status: Struk $platNomor tercetak ke BT ($nama)." } },
            onGagal = { err -> runOnUiThread { binding.tvStatusDetailKeluar.text = "Status: Gagal cetak BT ($err)." } }
        )
    }

    private fun setupTombolAksi() {
        binding.btnEditKendaraanKeluar.setOnClickListener {
            isiFormDariState()
            tampilkanHalaman(HalamanDetail.DUA_EDIT)
            binding.tvStatusDetailKeluar.text = "Status: Mode edit aktif • Tarif otomatis terisi saat jam/jenis diubah."
        }
        binding.btnCetakStrukKeluar.setOnClickListener {
            val labelDipakai = ambilOpsiTemplateTerpilih().labelTampilan
            binding.tvPreviewStrukDetail.text = bangunTeksPreviewStruk()
            tampilkanHalaman(HalamanDetail.TIGA_PREVIEW)
            binding.tvStatusDetailKeluar.text = "Status: Preview struk siap ($labelDipakai). Tekan Cetak Sekarang untuk mencetak."
        }
        binding.btnCetakSekarangPreview.setOnClickListener { cetakStrukDetail(binding.tvPreviewStrukDetail.text.toString()) }
        binding.btnSimpanEditKeluar.setOnClickListener { simpanPerubahanKeluar() }
        binding.btnPreviewStrukEdit.setOnClickListener {
            val labelDipakai = ambilOpsiTemplateTerpilih().labelTampilan
            binding.tvPreviewStrukDetail.text = bangunTeksPreviewStruk()
            tampilkanHalaman(HalamanDetail.TIGA_PREVIEW)
            binding.tvStatusDetailKeluar.text = "Status: Menampilkan preview struk ($labelDipakai)."
        }
        binding.btnKembaliKeHalamanSatu.setOnClickListener {
            perbaruiInfoHalamanSatu()
            tampilkanHalaman(HalamanDetail.SATU_DETAIL)
        }
        binding.btnHapusKendaraanKeluar.setOnClickListener { hapusDataKeluar() }
    }

    private fun simpanPerubahanKeluar() {
        val platBaru = binding.etPlatKeluarDetail.text?.toString()?.trim()?.uppercase().orEmpty()
        if (platBaru.isEmpty()) {
            binding.tvStatusDetailKeluar.text = "Status: Plat nomor wajib diisi."
            return
        }

        val jenisBaru = if (binding.rbMobilKeluarDetail.isChecked) "Mobil" else "Motor"
        val masukBaruStr = binding.etWaktuMasukKeluarDetail.text?.toString()?.trim().orEmpty()
        val keluarBaruStr = binding.etWaktuKeluarKeluarDetail.text?.toString()?.trim().orEmpty()
        val tarifInputManual = binding.etTarifKeluarDetail.text?.toString()?.trim()?.toLongOrNull()
        val tarifBaru = if (tarifDieditManual && tarifInputManual != null) {
            tarifInputManual
        } else {
            hitungTarifDariInput(
                masukStr = masukBaruStr.ifBlank { waktuMasuk },
                keluarStr = keluarBaruStr.ifBlank { waktuKeluar },
                jenisStr = jenisBaru,
                fallbackTarif = tarifInputManual ?: tarifParkir
            ).first
        }
        templateTerpilih = ambilTemplateAktifPilihan()
        val detailBayar = susunDetailPembayaran(tarifBaru)

        platNomor = platBaru
        jenisKendaraan = jenisBaru
        if (masukBaruStr.isNotBlank()) waktuMasuk = masukBaruStr
        if (keluarBaruStr.isNotBlank()) waktuKeluar = keluarBaruStr
        durasiTeks = hitungDurasiTeksJikaAda(waktuMasuk, waktuKeluar)
        tarifParkir = tarifBaru

        perbaruiInfoHalamanSatu()

        if (transaksiId.isNotBlank()) {
            val session = store.getOperatorSession()
            val lokasiKey = (kodeGate.ifBlank { namaLokasi })
                .trim()
                .replace(Regex("[^A-Za-z0-9_-]"), "_")
                .ifBlank { "default" }

            val updateMap = mutableMapOf<String, Any>(
                "lokasiKey" to lokasiKey,
                "kodeGate" to kodeGate,
                "namaLokasi" to namaLokasi,
                "kodeTiket" to transaksiId,
                "platNomor" to platBaru,
                "jenisKendaraan" to jenisBaru,
                "durasiTeks" to durasiTeks,
                "biayaParkir" to tarifBaru,
                "tarif" to tarifBaru,
                "totalBiaya" to tarifBaru,
                "templateStruk" to templateTerpilih.name,
                "metodePembayaran" to detailBayar.metode.name,
                "uangDiterima" to (detailBayar.uangDiterima ?: tarifBaru),
                "kembalian" to detailBayar.kembalian,
                "nomorReferensiQris" to detailBayar.nomorReferensiQris,
                "nomorKartu" to detailBayar.nomorKartu,
                "saldoAwal" to detailBayar.saldoAwal,
                "saldoTersisa" to detailBayar.saldoTersisa,
                "operatorUid" to session.uid,
                "operatorEmail" to session.email.orEmpty()
            )
            if (masukBaruStr.isNotBlank()) {
                updateMap["waktuMasukStr"] = masukBaruStr
                parseMillis(masukBaruStr)?.let {
                    updateMap["waktuMasuk"] = it
                    updateMap["waktuMasukMillis"] = it
                    updateMap["waktuMasukStr"] = dateFormat.format(it)
                }
            }
            if (keluarBaruStr.isNotBlank()) {
                updateMap["waktuKeluarStr"] = keluarBaruStr
                parseMillis(keluarBaruStr)?.let {
                    updateMap["waktuKeluar"] = it
                    updateMap["waktuKeluarMillis"] = it
                    updateMap["waktuKeluarStr"] = dateFormat.format(it)
                }
            }
            store.perbaruiTransaksi(transaksiId, updateMap)
        }

        setResult(Activity.RESULT_OK, Intent().putExtra("PLAT_NOMOR", platBaru))
        tampilkanHalaman(HalamanDetail.SATU_DETAIL)
        binding.tvStatusDetailKeluar.text =
            "Status: Data keluar $platBaru tersimpan (${detailBayar.metode.name} • ${formatRupiah(tarifBaru)})."
    }

    private fun parseMillis(raw: String): Long? {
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

    private fun hapusDataKeluar() {
        if (transaksiId.isBlank() && platNomor.isBlank()) {
            binding.tvStatusDetailKeluar.text = "Status: ID transaksi kosong, tidak bisa menghapus data."
            return
        }

        AlertDialog.Builder(this)
            .setTitle("Hapus Data Keluar")
            .setMessage("Hapus data kendaraan keluar ${platNomor.ifBlank { transaksiId }}?")
            .setNegativeButton("Batal", null)
            .setPositiveButton("Hapus") { _, _ ->
                binding.btnHapusKendaraanKeluar.isEnabled = false
                binding.tvStatusDetailKeluar.text = "Status: Menghapus data keluar dari Firebase & D1..."

                store.hapusTransaksi(transaksiId, platNomor) { sukses, pesan ->
                    runOnUiThread {
                        if (sukses) {
                            Toast.makeText(this, pesan, Toast.LENGTH_SHORT).show()
                            setResult(Activity.RESULT_OK, Intent().putExtra("DIHAPUS", true))
                            finish()
                        } else {
                            binding.btnHapusKendaraanKeluar.isEnabled = true
                            binding.tvStatusDetailKeluar.text = "Status: $pesan"
                        }
                    }
                }
            }
            .show()
    }

    private fun formatRupiah(nominal: Long): String {
        val fmt = NumberFormat.getNumberInstance(Locale("id", "ID"))
        return "Rp ${fmt.format(nominal)}"
    }
}
