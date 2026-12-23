package id.eparkir.rayns.pembayaran

data class DetailPembayaranKeluar(
    val operatorUid: String = "",
    val operatorEmail: String = "",
    val metode: MetodePembayaranKeluar = MetodePembayaranKeluar.TUNAI,
    val tagihanParkir: Long = 0L,
    val uangDiterima: Long? = null,
    val kembalian: Long = 0L,
    val nomorReferensiQris: String = "",
    val namaMerchantQris: String = "",
    val qrisTersedia: Boolean = false,
    val nomorKartu: String = "",
    val saldoAwal: Long = 0L,
    val pembayaranParkirKartu: Long = 0L,
    val saldoTersisa: Long = 0L,
    val saldoTersisaDieditManual: Boolean = false
)
