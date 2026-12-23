package id.eparkir.rayns.perangkat.model

data class KonfigurasiPrinter(
    val namaPrinter: String = "",
    val metodeKoneksi: String = "",
    val alamatPerangkat: String = "",
    val lebarKertasMm: Int = 0,
    val statusKoneksi: String = ""
)
