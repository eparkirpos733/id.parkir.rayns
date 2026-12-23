package id.eparkir.rayns.model

enum class JenisKendaraan(
    val label: String,
    val tarifAwal: Long,
    val tarifPerJam: Long
) {
    MOTOR(label = "Motor", tarifAwal = 2000L, tarifPerJam = 1000L),
    MOBIL(label = "Mobil", tarifAwal = 5000L, tarifPerJam = 3000L)
}

enum class StatusTiket {
    MASUK,
    KELUAR
}

data class TiketParkir(
    val id: String = "",
    val platNomor: String = "",
    val jenisKendaraan: String = JenisKendaraan.MOTOR.name,
    val waktuMasuk: Long = 0L,
    val waktuKeluar: Long? = null,
    val totalBiaya: Long = 0L,
    val status: String = StatusTiket.MASUK.name,
    val tercetak: Boolean = false
)
