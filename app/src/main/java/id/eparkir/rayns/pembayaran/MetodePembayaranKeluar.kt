package id.eparkir.rayns.pembayaran

enum class MetodePembayaranKeluar(
    val kode: String,
    val label: String
) {
    TUNAI("TUNAI", "Tunai"),
    QRIS("QRIS", "QRIS"),
    UANG_ELEKTRONIK("UANG_ELEKTRONIK", "Uang Elektronik");

    companion object {
        fun fromKode(kode: String?): MetodePembayaranKeluar {
            return entries.firstOrNull { it.kode.equals(kode, ignoreCase = true) } ?: TUNAI
        }
    }
}
