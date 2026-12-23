package id.eparkir.rayns.pembayaran

class PembayaranKeluarController {

    fun siapkanUntukTagihan(
        current: DetailPembayaranKeluar,
        tagihanBaru: Long,
        operatorUidFallback: String = "",
        operatorEmailFallback: String = ""
    ): DetailPembayaranKeluar {
        val uid = current.operatorUid.ifBlank { operatorUidFallback.trim() }
        val email = current.operatorEmail.ifBlank { operatorEmailFallback.trim() }
        val safeTagihan = tagihanBaru.coerceAtLeast(0L)
        val kembalianBaru = hitungKembalianTunai(safeTagihan, current.uangDiterima)
        val pembayaranKartuBaru = if (current.pembayaranParkirKartu == 0L && !current.saldoTersisaDieditManual) {
            safeTagihan
        } else {
            current.pembayaranParkirKartu
        }
        val saldoSisaBaru = if (current.saldoTersisaDieditManual) {
            current.saldoTersisa
        } else {
            hitungSaldoTersisaOtomatis(current.saldoAwal, pembayaranKartuBaru)
        }

        return current.copy(
            operatorUid = uid,
            operatorEmail = email,
            tagihanParkir = safeTagihan,
            kembalian = kembalianBaru,
            pembayaranParkirKartu = pembayaranKartuBaru,
            saldoTersisa = saldoSisaBaru
        )
    }

    fun hitungKembalianTunai(tagihan: Long, uangDiterima: Long?): Long {
        val bayar = uangDiterima ?: return 0L
        return (bayar - tagihan).coerceAtLeast(0L)
    }

    fun hitungSaldoTersisaOtomatis(saldoAwal: Long, pembayaranParkir: Long): Long {
        return (saldoAwal - pembayaranParkir).coerceAtLeast(0L)
    }

    fun perbaruiSaldoKartu(
        current: DetailPembayaranKeluar,
        nomorKartuBaru: String? = null,
        saldoAwalBaru: Long? = null,
        pembayaranParkirBaru: Long? = null,
        saldoTersisaManualBaru: Long? = null
    ): DetailPembayaranKeluar {
        val kartu = nomorKartuBaru ?: current.nomorKartu
        val awal = (saldoAwalBaru ?: current.saldoAwal).coerceAtLeast(0L)
        val bayarParkir = (pembayaranParkirBaru ?: current.pembayaranParkirKartu).coerceAtLeast(0L)

        return when {
            saldoTersisaManualBaru != null -> {
                current.copy(
                    nomorKartu = kartu,
                    saldoAwal = awal,
                    pembayaranParkirKartu = bayarParkir,
                    saldoTersisa = saldoTersisaManualBaru.coerceAtLeast(0L),
                    saldoTersisaDieditManual = true
                )
            }
            saldoAwalBaru != null || pembayaranParkirBaru != null -> {
                val sisa = if (current.saldoTersisaDieditManual) {
                    current.saldoTersisa
                } else {
                    hitungSaldoTersisaOtomatis(awal, bayarParkir)
                }
                current.copy(
                    nomorKartu = kartu,
                    saldoAwal = awal,
                    pembayaranParkirKartu = bayarParkir,
                    saldoTersisa = sisa
                )
            }
            else -> current.copy(nomorKartu = kartu)
        }
    }

    fun resetSaldoTersisaKeOtomatis(current: DetailPembayaranKeluar): DetailPembayaranKeluar {
        return current.copy(
            saldoTersisa = hitungSaldoTersisaOtomatis(current.saldoAwal, current.pembayaranParkirKartu),
            saldoTersisaDieditManual = false
        )
    }
}
