package id.eparkir.rayns.printer

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import id.eparkir.rayns.perangkat.config.PrinterConfigStore

class PrinterBottomSheetDialog(
    private val teksStruk: String,
    private val labelKonteks: String = "Printer",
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

            if (isBt) {
                val target = cfg.alamatPerangkat.ifBlank { cfg.namaPrinter }.ifBlank { null }
                manager.cetakTeksMentahViaBluetooth(
                    teksStruk = teksStruk,
                    namaPerangkatTujuan = target,
                    lebarKertasMm = lebar,
                    onSukses = { nama ->
                        activity?.runOnUiThread {
                            onHasilCetak("Tercetak ke BT ($nama)")
                            dismissAllowingStateLoss()
                        }
                    },
                    onGagal = { err ->
                        activity?.runOnUiThread {
                            if (isAdded) {
                                btnCetak.isEnabled = true
                                btnCetak.text = "Cetak Sekarang"
                                tvStatus.text = "Gagal BT: $err"
                            }
                            onHasilCetak("Gagal BT: $err")
                        }
                    }
                )
            } else {
                manager.cetakTeksMentahViaUsb(
                    teksStruk = teksStruk,
                    namaPrinterDefault = cfg.namaPrinter.ifBlank { "USB Printer" },
                    lebarKertasMm = lebar,
                    onSukses = { nama ->
                        activity?.runOnUiThread {
                            onHasilCetak("Tercetak ke USB ($nama)")
                            dismissAllowingStateLoss()
                        }
                    },
                    onGagal = { err ->
                        activity?.runOnUiThread {
                            if (isAdded) {
                                btnCetak.isEnabled = true
                                btnCetak.text = "Cetak Sekarang"
                                tvStatus.text = "Gagal USB: $err"
                            }
                            onHasilCetak("Gagal USB: $err")
                        }
                    }
                )
            }
        }

        return android.widget.LinearLayout(ctx).apply {
            orientation = android.widget.LinearLayout.VERTICAL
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
