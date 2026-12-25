package id.eparkir.rayns.printer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import id.eparkir.rayns.perangkat.config.PrinterConfigStore

class PrinterBottomSheetDialog(
    private val teksStruk: String,
    private val labelKonteks: String = "Printer",
    private val barisTerformat: List<PrinterManager.BarisCetakEscPos>? = null,
    private val onHasilCetak: (String) -> Unit = {}
) : BottomSheetDialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        val ctx = requireContext()
        val cfg = PrinterConfigStore(ctx).muat()
        val manager = PrinterManager(ctx)
        val isBt = cfg.metodeKoneksi.contains("bluetooth", ignoreCase = true) ||
            cfg.metodeKoneksi.equals("BT", ignoreCase = true)

        val tvStatus = TextView(ctx).apply {
            text = "Jalur: ${cfg.metodeKoneksi.ifBlank { "USB" }} | Kertas: ${cfg.lebarKertasMm.takeIf { it > 0 } ?: 58}mm"
            setPadding(0, 12, 0, 20)
        }

        val btnCetak = Button(ctx).apply {
            text = "Cetak Sekarang"
        }

        if (isBt) {
            val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
            tvStatus.text = "${tvStatus.text}\nMenyiapkan koneksi BT..."
            manager.hubungkanBluetoothOtomatis(
                namaPerangkatTujuan = target,
                debounceMs = 500L,
                onSukses = { label ->
                    activity?.runOnUiThread {
                        if (isAdded) {
                            tvStatus.text = "BT siap: $label"
                        }
                    }
                },
                onGagal = { err ->
                    activity?.runOnUiThread {
                        if (isAdded) {
                            tvStatus.text = "BT belum terhubung ($err) - akan coba saat cetak"
                        }
                    }
                }
            )
        }

        btnCetak.setOnClickListener {
            val lebar = cfg.lebarKertasMm.takeIf { it > 0 } ?: 58
            btnCetak.isEnabled = false
            btnCetak.text = "Mencetak..."

            val onSukses: (String) -> Unit = { nama ->
                val jalur = if (isBt) "BT" else "USB"
                activity?.runOnUiThread {
                    onHasilCetak("Tercetak ke $jalur ($nama)")
                    dismissAllowingStateLoss()
                }
            }
            val onGagal: (String) -> Unit = { err ->
                val jalur = if (isBt) "BT" else "USB"
                activity?.runOnUiThread {
                    if (isAdded) {
                        btnCetak.isEnabled = true
                        btnCetak.text = "Cetak Sekarang"
                        tvStatus.text = "Gagal $jalur: $err"
                    }
                    onHasilCetak("Gagal $jalur: $err")
                }
            }

            if (isBt) {
                val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
                if (barisTerformat != null) {
                    manager.cetakBarisViaBluetooth(
                        barisList = barisTerformat,
                        namaPerangkatTujuan = target,
                        lebarKertasMm = lebar,
                        onSukses = onSukses,
                        onGagal = onGagal
                    )
                } else {
                    manager.cetakTeksMentahViaBluetooth(
                        teksStruk = teksStruk,
                        namaPerangkatTujuan = target,
                        lebarKertasMm = lebar,
                        onSukses = onSukses,
                        onGagal = onGagal
                    )
                }
            } else {
                val namaDefault = cfg.namaPrinter.ifBlank { "USB Printer" }
                if (barisTerformat != null) {
                    manager.cetakBarisViaUsb(
                        barisList = barisTerformat,
                        namaPrinterDefault = namaDefault,
                        lebarKertasMm = lebar,
                        onSukses = onSukses,
                        onGagal = onGagal
                    )
                } else {
                    manager.cetakTeksMentahViaUsb(
                        teksStruk = teksStruk,
                        namaPrinterDefault = namaDefault,
                        lebarKertasMm = lebar,
                        onSukses = onSukses,
                        onGagal = onGagal
                    )
                }
            }
        }

        return LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 40, 48, 56)

            addView(TextView(ctx).apply {
                text = "Cetak Struk • $labelKonteks"
                textSize = 16f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            addView(tvStatus)
            addView(btnCetak)
        }
    }
}
