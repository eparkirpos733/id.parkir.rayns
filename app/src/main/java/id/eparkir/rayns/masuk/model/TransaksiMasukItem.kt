package id.eparkir.rayns.masuk.model

data class TransaksiMasukItem(
    val id: String = "",
    val operatorUid: String = "",
    val operatorEmail: String = "",
    val platNomor: String = "",
    val jenisKendaraan: String = "",
    val waktuMasuk: String = "",
    val waktuMasukMillis: Long = 0L,
    val kodeBarcode: String = "",
    val formatBarcode: String = "",
    val fotoKendaraanUrl: String = "",
    val fotoKendaraanBase64: String = "",
    val kodeGate: String = "",
    val namaLokasi: String = "",
    val alamatLokasi: String = "",
    val tarifAwal: Long = 0L,
    val status: String = "MASUK",
    val tercetak: Boolean = false
)

data class DetailMasukState(
    val daftarAktif: List<TransaksiMasukItem> = emptyList(),
    val pesanStatus: String = ""
)
