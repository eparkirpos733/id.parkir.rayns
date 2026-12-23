package id.eparkir.rayns.model

enum class JalurPrinter {
    USB,
    BLUETOOTH
}

data class DataStrukParkir(
    val namaLokasi: String = "",
    val tiket: TiketParkir = TiketParkir(),
    val jalurPrinter: JalurPrinter = JalurPrinter.USB,
    val waktuCetak: Long = 0L
)

