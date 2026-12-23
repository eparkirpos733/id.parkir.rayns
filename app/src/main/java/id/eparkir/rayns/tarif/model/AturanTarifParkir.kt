package id.eparkir.rayns.tarif.model

data class AturanTarifParkir(
    val tarifPertamaMotor: Long = 0L,
    val tarifBerikutnyaMotor: Long = 0L,
    val tarifPertamaMobil: Long = 0L,
    val tarifBerikutnyaMobil: Long = 0L,
    val catatanTiketHilang: String = "",
    val dendaTiketHilang: Long = 0L
)
