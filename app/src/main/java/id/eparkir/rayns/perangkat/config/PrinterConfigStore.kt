package id.eparkir.rayns.perangkat.config

import android.content.Context
import id.eparkir.rayns.perangkat.model.KonfigurasiPrinter

class PrinterConfigStore(context: Context) {

    private val prefs = context.getSharedPreferences("eparkir_printer_prefs", Context.MODE_PRIVATE)

    fun muat(): KonfigurasiPrinter {
        return KonfigurasiPrinter(
            namaPrinter = prefs.getString("nama_printer", "").orEmpty(),
            metodeKoneksi = prefs.getString("metode_koneksi", "").orEmpty(),
            alamatPerangkat = prefs.getString("alamat_perangkat", "").orEmpty(),
            lebarKertasMm = prefs.getInt("lebar_kertas_mm", 0),
            statusKoneksi = prefs.getString("status_koneksi", "").orEmpty()
        )
    }

    fun simpan(config: KonfigurasiPrinter) {
        prefs.edit()
            .putString("nama_printer", config.namaPrinter.trim())
            .putString("metode_koneksi", config.metodeKoneksi.trim())
            .putString("alamat_perangkat", config.alamatPerangkat.trim())
            .putInt("lebar_kertas_mm", config.lebarKertasMm)
            .putString("status_koneksi", config.statusKoneksi.trim())
            .apply()
    }
}
