package id.eparkir.rayns.tarif

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import androidx.appcompat.app.AppCompatActivity
import id.eparkir.rayns.PosHeaderController
import id.eparkir.rayns.databinding.ActivityMasterTarifBinding
import id.eparkir.rayns.tarif.config.TarifFirebaseStore
import id.eparkir.rayns.tarif.controller.KalkulatorTarifController
import id.eparkir.rayns.tarif.model.AturanTarifParkir

class MasterTarifActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMasterTarifBinding
    private lateinit var headerController: PosHeaderController
    private lateinit var tarifStore: TarifFirebaseStore
    private val kalkulator = KalkulatorTarifController()

    private var sedangMemuatData = false

    private val opsiJenisKendaraan = listOf("MOTOR", "MOBIL")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMasterTarifBinding.inflate(layoutInflater)
        setContentView(binding.root)

        tarifStore = TarifFirebaseStore(this)

        headerController = PosHeaderController(binding.layoutHeaderTarif.root).apply {
            bind(
                title = "Master Tarif & Aturan Parkir",
                subtitle = "Konfigurasi Tarif Terpusat",
                badgeText = "TARIF",
                isBackNavigation = true,
                onNavClick = { finish() }
            )
        }

        setupPresetCepat()
        setupSimulasiSpinner()
        setupInputListener()
        setupTombolSimpan()
        perbaruiSimulasi()
        muatTarifDariDb()
    }

    override fun onDestroy() {
        tarifStore.tutupExecutor()
        super.onDestroy()
    }

    private fun setupPresetCepat() {
        binding.btnPresetKomersial.setOnClickListener {
            terapkanPreset(
                AturanTarifParkir(
                    tarifPertamaMotor = 3000L,
                    tarifBerikutnyaMotor = 2000L,
                    tarifPertamaMobil = 6000L,
                    tarifBerikutnyaMobil = 4000L,
                    catatanTiketHilang = "Tiket hilang wajib menunjukkan STNK asli & identitas serta dikenakan denda administrasi.",
                    dendaTiketHilang = 35000L
                ),
                labelPreset = "Preset Komersial (Roda 2: 3rb/2rb, Roda 4: 6rb/4rb)"
            )
        }

        binding.btnPresetFlatArea.setOnClickListener {
            terapkanPreset(
                AturanTarifParkir(
                    tarifPertamaMotor = 2000L,
                    tarifBerikutnyaMotor = 0L,
                    tarifPertamaMobil = 5000L,
                    tarifBerikutnyaMobil = 0L,
                    catatanTiketHilang = "Kehilangan karcis/tiket parkir dikenakan biaya penggantian sesuai ketentuan pengelola.",
                    dendaTiketHilang = 25000L
                ),
                labelPreset = "Preset Flat Area (Roda 2: 2rb flat, Roda 4: 5rb flat)"
            )
        }
    }

    private fun terapkanPreset(aturan: AturanTarifParkir, labelPreset: String) {
        sedangMemuatData = true
        binding.etTarifPertamaMotor.setText(aturan.tarifPertamaMotor.toString())
        binding.etTarifBerikutnyaMotor.setText(aturan.tarifBerikutnyaMotor.toString())
        binding.etTarifPertamaMobil.setText(aturan.tarifPertamaMobil.toString())
        binding.etTarifBerikutnyaMobil.setText(aturan.tarifBerikutnyaMobil.toString())
        binding.etCatatanTiketHilang.setText(aturan.catatanTiketHilang)
        binding.etDendaTiketHilang.setText(aturan.dendaTiketHilang.toString())
        sedangMemuatData = false

        perbaruiSimulasi()
        binding.tvStatusMasterTarif.text = "$labelPreset diterapkan (belum disimpan ke database)."
    }

    private fun setupSimulasiSpinner() {
        binding.spJenisSimulasi.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            opsiJenisKendaraan
        )
        binding.spJenisSimulasi.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?,
                view: View?,
                position: Int,
                id: Long
            ) {
                perbaruiSimulasi()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {
                perbaruiSimulasi()
            }
        }
    }

    private fun setupInputListener() {
        val watcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (!sedangMemuatData) {
                    perbaruiSimulasi()
                }
            }
        }

        binding.etTarifPertamaMotor.addTextChangedListener(watcher)
        binding.etTarifBerikutnyaMotor.addTextChangedListener(watcher)
        binding.etTarifPertamaMobil.addTextChangedListener(watcher)
        binding.etTarifBerikutnyaMobil.addTextChangedListener(watcher)
        binding.etCatatanTiketHilang.addTextChangedListener(watcher)
        binding.etDendaTiketHilang.addTextChangedListener(watcher)
        binding.etDurasiMenitSimulasi.addTextChangedListener(watcher)
    }

    private fun setupTombolSimpan() {
        binding.btnSimpanTarif.setOnClickListener {
            val aturanBaru = ambilAturanDariInput()
            binding.btnSimpanTarif.isEnabled = false
            binding.tvStatusMasterTarif.text = "Menyimpan konfigurasi tarif..."

            tarifStore.simpan(
                aturan = aturanBaru,
                onSukses = {
                    runOnUiThread {
                        binding.btnSimpanTarif.isEnabled = true
                        binding.tvStatusMasterTarif.text = "Tarif tersimpan"
                        perbaruiSimulasi()
                        setResult(
                            Activity.RESULT_OK,
                            Intent().apply {
                                putExtra("TARIF_PERTAMA_MOTOR", aturanBaru.tarifPertamaMotor)
                                putExtra("TARIF_BERIKUTNYA_MOTOR", aturanBaru.tarifBerikutnyaMotor)
                                putExtra("TARIF_PERTAMA_MOBIL", aturanBaru.tarifPertamaMobil)
                                putExtra("TARIF_BERIKUTNYA_MOBIL", aturanBaru.tarifBerikutnyaMobil)
                                putExtra("CATATAN_TIKET_HILANG", aturanBaru.catatanTiketHilang)
                                putExtra("DENDA_TIKET_HILANG", aturanBaru.dendaTiketHilang)
                            }
                        )
                    }
                },
                onGagal = { pesan ->
                    runOnUiThread {
                        binding.btnSimpanTarif.isEnabled = true
                        binding.tvStatusMasterTarif.text = "Gagal menyimpan: $pesan"
                    }
                }
            )
        }
    }

    private fun muatTarifDariDb() {
        binding.tvStatusMasterTarif.text = "Memuat konfigurasi tarif..."
        tarifStore.muat(
            onSukses = { aturan ->
                runOnUiThread {
                    sedangMemuatData = true
                    binding.etTarifPertamaMotor.setText(if (aturan.tarifPertamaMotor > 0L) aturan.tarifPertamaMotor.toString() else "")
                    binding.etTarifBerikutnyaMotor.setText(if (aturan.tarifBerikutnyaMotor > 0L) aturan.tarifBerikutnyaMotor.toString() else "")
                    binding.etTarifPertamaMobil.setText(if (aturan.tarifPertamaMobil > 0L) aturan.tarifPertamaMobil.toString() else "")
                    binding.etTarifBerikutnyaMobil.setText(if (aturan.tarifBerikutnyaMobil > 0L) aturan.tarifBerikutnyaMobil.toString() else "")
                    binding.etCatatanTiketHilang.setText(aturan.catatanTiketHilang)
                    binding.etDendaTiketHilang.setText(if (aturan.dendaTiketHilang > 0L) aturan.dendaTiketHilang.toString() else "")
                    sedangMemuatData = false
                    perbaruiSimulasi()
                    binding.tvStatusMasterTarif.text = "Konfigurasi tarif aktif dimuat."
                }
            },
            onGagal = { pesan ->
                runOnUiThread {
                    binding.tvStatusMasterTarif.text = "Gagal memuat tarif: $pesan"
                }
            }
        )
    }

    private fun ambilAturanDariInput(): AturanTarifParkir {
        return AturanTarifParkir(
            tarifPertamaMotor = binding.etTarifPertamaMotor.text?.toString()?.trim()?.toLongOrNull() ?: 0L,
            tarifBerikutnyaMotor = binding.etTarifBerikutnyaMotor.text?.toString()?.trim()?.toLongOrNull() ?: 0L,
            tarifPertamaMobil = binding.etTarifPertamaMobil.text?.toString()?.trim()?.toLongOrNull() ?: 0L,
            tarifBerikutnyaMobil = binding.etTarifBerikutnyaMobil.text?.toString()?.trim()?.toLongOrNull() ?: 0L,
            catatanTiketHilang = binding.etCatatanTiketHilang.text?.toString()?.trim().orEmpty(),
            dendaTiketHilang = binding.etDendaTiketHilang.text?.toString()?.trim()?.toLongOrNull() ?: 0L
        )
    }

    private fun perbaruiSimulasi() {
        val aturan = ambilAturanDariInput()
        val jenis = opsiJenisKendaraan.getOrElse(binding.spJenisSimulasi.selectedItemPosition) { "MOTOR" }
        val durasiMenit = binding.etDurasiMenitSimulasi.text?.toString()?.trim()?.toLongOrNull() ?: 0L

        binding.tvRingkasanPapanTarif.text =
            "Motor: ${kalkulator.formatRupiah(aturan.tarifPertamaMotor)} / ${kalkulator.formatRupiah(aturan.tarifBerikutnyaMotor)} per jam  •  " +
                "Mobil: ${kalkulator.formatRupiah(aturan.tarifPertamaMobil)} / ${kalkulator.formatRupiah(aturan.tarifBerikutnyaMobil)} per jam"

        binding.tvHasilSimulasiTarif.text = kalkulator.buatRingkasanSimulasi(
            jenisKendaraan = jenis,
            durasiMenit = durasiMenit,
            aturan = aturan
        )
    }
}
