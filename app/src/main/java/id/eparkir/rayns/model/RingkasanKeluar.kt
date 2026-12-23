package id.eparkir.rayns.model

data class RingkasanKeluar(
    val tiket: TiketParkir = TiketParkir(),
    val durasiJam: Int = 1,
    val tarifAwal: Long = 0L,
    val tarifPerJam: Long = 0L,
    val totalBiaya: Long = 0L,
    val waktuKeluar: Long = 0L
)
