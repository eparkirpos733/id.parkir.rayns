package id.eparkir.rayns.template

import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import org.json.JSONObject

data class ConfigMetodePembayaran(
    val aktif: Boolean = true,
    val label: String = "",
    val catatanTambahan: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("aktif", aktif)
        put("label", label)
        put("catatanTambahan", catatanTambahan)
    }

    companion object {
        fun fromJson(obj: JSONObject?, fallbackLabel: String): ConfigMetodePembayaran {
            if (obj == null) return ConfigMetodePembayaran(aktif = true, label = fallbackLabel)
            return ConfigMetodePembayaran(
                aktif = obj.optBoolean("aktif", true),
                label = obj.optString("label", fallbackLabel).ifBlank { fallbackLabel },
                catatanTambahan = obj.optString("catatanTambahan", "")
            )
        }
    }
}

data class GayaBarisHeader(
    val ukuranSp: Int,
    val tebal: Boolean
)

data class ExtraTemplateConfig(
    val tampilkanJudul: Boolean = true,
    val tampilkanLokasi: Boolean = true,
    val tampilkanAlamat: Boolean = true,
    val tampilkanSubJudul: Boolean = true,
    val subHeader: String = "",
    val rataSubHeader: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val tampilkanSubHeader: Boolean = true,
    val tampilkanTiket: Boolean = true,
    val tampilkanNomorTiketAsal: Boolean = false,
    val tampilkanFooter: Boolean = true,
    val rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER,

    // Disclaimer / klausul hukum terpisah dari footer (contoh: GEDUNG_MODE_2)
    val tampilkanDisclaimer: Boolean = false,
    val teksDisclaimer: String = "",
    val rataDisclaimer: PerataanTeksStruk = PerataanTeksStruk.CENTER,

    // Mode ringkas eksplisit (selain preset enum.ringkas)
    val modeRingkas: Boolean = false,

    val fontJudul: Int? = null,
    val tebalJudul: Boolean? = null,
    val fontSubHeader: Int? = null,
    val tebalSubHeader: Boolean? = null,
    val fontLokasi: Int? = null,
    val tebalLokasi: Boolean? = null,
    val fontAlamat: Int? = null,
    val tebalAlamat: Boolean? = null,
    val fontSubJudul: Int? = null,
    val tebalSubJudul: Boolean? = null,

    val tampilkanGate: Boolean = true,
    val tampilkanGateInOut: Boolean = true,
    val labelGateMasuk: String = "Gate In",
    val labelGateKeluar: String = "Gate Out",
    val gateKeluarDefault: String = "",
    val tampilkanOperator: Boolean = false,
    val labelOperator: String = "Kasir",
    val namaOperatorDefault: String = "",
    val tampilkanShift: Boolean = false,
    val labelShift: String = "Shift",

    val labelKendaraan: String = "Kendaraan",
    val tampilkanJenisKendaraan: Boolean = true,
    val tampilkanPlatNomor: Boolean = true,
    val labelPlatNomor: String = "No. Polisi",
    val labelMasuk: String = "Masuk",
    val labelKeluar: String = "Keluar",
    val labelDurasi: String = "Durasi",
    val tampilkanDurasi: Boolean = true,
    val formatJamSajaKeluar: Boolean = false,

    // Rincian tarif, pajak, status & koreksi/denda
    val tampilkanRincianTarif: Boolean = false,
    val tampilkanDiskon: Boolean = false,
    val tampilkanPajakNominal: Boolean = false,
    val tampilkanCatatanPajak: Boolean = true,
    val tampilkanStatusLunas: Boolean = true,
    val tampilkanBiayaParkir: Boolean = true,
    val labelBiayaParkir: String = "Biaya Parkir",
    val tampilkanDenda: Boolean = false,
    val dendaHanyaJikaAda: Boolean = true,
    val labelDenda: String = "Denda",
    val catatanDenda: String = "",
    val tampilkanAlasanKoreksi: Boolean = false,
    val tampilkanSelisihBayar: Boolean = false,

    // Pembayaran & kartu/saldo
    val tampilkanNominalBayar: Boolean = true,
    val tampilkanKembalian: Boolean = true,
    val labelMetodeBayar: String = "Bayar",
    val labelSaldoAwal: String = "Saldo Awal",
    val labelSaldoAkhir: String = "Sisa Saldo",
    val tampilkanSaldoTerpakai: Boolean = false,
    val tampilkanJenisKartu: Boolean = false,
    val tampilkanReferensiQris: Boolean = true,
    val tampilkanInfoKartu: Boolean = true,

    val tampilkanMetodeTunai: Boolean = true,
    val labelMetodeTunai: String = "Tunai",
    val catatanMetodeTunai: String = "",
    val tampilkanMetodeQris: Boolean = true,
    val labelMetodeQris: String = "QRIS",
    val catatanMetodeQris: String = "",
    val tampilkanMetodeUangElektronik: Boolean = true,
    val labelMetodeUangElektronik: String = "Uang Elektronik",
    val catatanMetodeUangElektronik: String = "",
    val labelRefQris: String = "Ref. QRIS",
    val labelNomorKartu: String = "No. Kartu",
    val nomorKartuDefault: String = "",
    val saldoAwalDefault: Long = 0L,

    // Spasi, garis & kontrol hardware thermal
    val spasiSetelahHeader: Int = 1,
    val spasiFooter: Int = 2,
    val spasiBaris: Int = 1,
    val karakterGaris: String = "-",
    val garisSetelahLokasi: Boolean = true,
    val garisSetelahDurasi: Boolean = true,
    val lebarKertasMm: Int = 58,
    val jumlahCopy: Int = 1,
    val feedLines: Int = 3,
    val autoCut: Boolean = false,
    val bukaCashDrawer: Boolean = false,
    val jedaAntarCopyMs: Int = 300,
    val cetakArsipKasir: Boolean = false,
    val tampilkanBarcode: Boolean = false,
    val tampilkanQr: Boolean = false
) {
    fun gayaJudul(base: CustomTemplateStruk) = GayaBarisHeader(
        ukuranSp = (fontJudul ?: base.ukuranFontHeader).coerceIn(10, 28),
        tebal = tebalJudul ?: base.tebalHeader
    )

    fun gayaSubHeader(base: CustomTemplateStruk) = GayaBarisHeader(
        ukuranSp = (fontSubHeader ?: ((base.ukuranFontHeader + base.ukuranFontBody) / 2)).coerceIn(10, 28),
        tebal = tebalSubHeader ?: base.tebalHeader
    )

    fun gayaLokasi(base: CustomTemplateStruk) = GayaBarisHeader(
        ukuranSp = (fontLokasi ?: ((base.ukuranFontHeader + base.ukuranFontBody) / 2)).coerceIn(10, 28),
        tebal = tebalLokasi ?: base.tebalHeader
    )

    fun gayaAlamat(base: CustomTemplateStruk) = GayaBarisHeader(
        ukuranSp = (fontAlamat ?: base.ukuranFontBody).coerceIn(10, 28),
        tebal = tebalAlamat ?: false
    )

    fun gayaSubJudul(base: CustomTemplateStruk) = GayaBarisHeader(
        ukuranSp = (fontSubJudul ?: base.ukuranFontBody).coerceIn(10, 28),
        tebal = tebalSubJudul ?: true
    )

    fun kolomMetode(metode: MetodePembayaranKeluar): ConfigMetodePembayaran = when (metode) {
        MetodePembayaranKeluar.TUNAI -> ConfigMetodePembayaran(
            aktif = tampilkanMetodeTunai,
            label = labelMetodeTunai.ifBlank { "Tunai" },
            catatanTambahan = catatanMetodeTunai
        )
        MetodePembayaranKeluar.QRIS -> ConfigMetodePembayaran(
            aktif = tampilkanMetodeQris,
            label = labelMetodeQris.ifBlank { "QRIS" },
            catatanTambahan = catatanMetodeQris
        )
        MetodePembayaranKeluar.UANG_ELEKTRONIK -> ConfigMetodePembayaran(
            aktif = tampilkanMetodeUangElektronik,
            label = labelMetodeUangElektronik.ifBlank { "Uang Elektronik" },
            catatanTambahan = catatanMetodeUangElektronik
        )
    }

    fun denganKolomMetode(
        metode: MetodePembayaranKeluar,
        config: ConfigMetodePembayaran
    ): ExtraTemplateConfig = when (metode) {
        MetodePembayaranKeluar.TUNAI -> copy(
            tampilkanMetodeTunai = config.aktif,
            labelMetodeTunai = config.label.ifBlank { "Tunai" },
            catatanMetodeTunai = config.catatanTambahan
        )
        MetodePembayaranKeluar.QRIS -> copy(
            tampilkanMetodeQris = config.aktif,
            labelMetodeQris = config.label.ifBlank { "QRIS" },
            catatanMetodeQris = config.catatanTambahan
        )
        MetodePembayaranKeluar.UANG_ELEKTRONIK -> copy(
            tampilkanMetodeUangElektronik = config.aktif,
            labelMetodeUangElektronik = config.label.ifBlank { "Uang Elektronik" },
            catatanMetodeUangElektronik = config.catatanTambahan
        )
    }

    fun toJson(): String = JSONObject().apply {
        fun putNullableInt(key: String, value: Int?) {
            if (value != null) put(key, value) else remove(key)
        }
        fun putNullableBool(key: String, value: Boolean?) {
            if (value != null) put(key, value) else remove(key)
        }

        put("tampilkanJudul", tampilkanJudul)
        put("tampilkanLokasi", tampilkanLokasi)
        put("tampilkanAlamat", tampilkanAlamat)
        put("tampilkanSubJudul", tampilkanSubJudul)
        put("subHeader", subHeader)
        put("rataSubHeader", rataSubHeader.kode)
        put("tampilkanSubHeader", tampilkanSubHeader)
        put("tampilkanTiket", tampilkanTiket)
        put("tampilkanNomorTiketAsal", tampilkanNomorTiketAsal)
        put("tampilkanFooter", tampilkanFooter)
        put("rataFooter", rataFooter.kode)

        put("tampilkanDisclaimer", tampilkanDisclaimer)
        put("teksDisclaimer", teksDisclaimer)
        put("rataDisclaimer", rataDisclaimer.kode)
        put("modeRingkas", modeRingkas)

        putNullableInt("fontJudul", fontJudul)
        putNullableBool("tebalJudul", tebalJudul)
        putNullableInt("fontSubHeader", fontSubHeader)
        putNullableBool("tebalSubHeader", tebalSubHeader)
        putNullableInt("fontLokasi", fontLokasi)
        putNullableBool("tebalLokasi", tebalLokasi)
        putNullableInt("fontAlamat", fontAlamat)
        putNullableBool("tebalAlamat", tebalAlamat)
        putNullableInt("fontSubJudul", fontSubJudul)
        putNullableBool("tebalSubJudul", tebalSubJudul)

        put("tampilkanGate", tampilkanGate)
        put("tampilkanGateInOut", tampilkanGateInOut)
        put("labelGateMasuk", labelGateMasuk)
        put("labelGateKeluar", labelGateKeluar)
        put("gateKeluarDefault", gateKeluarDefault)
        put("tampilkanOperator", tampilkanOperator)
        put("labelOperator", labelOperator)
        put("namaOperatorDefault", namaOperatorDefault)
        put("tampilkanShift", tampilkanShift)
        put("labelShift", labelShift)

        put("labelKendaraan", labelKendaraan)
        put("tampilkanJenisKendaraan", tampilkanJenisKendaraan)
        put("tampilkanPlatNomor", tampilkanPlatNomor)
        put("labelPlatNomor", labelPlatNomor)
        put("labelMasuk", labelMasuk)
        put("labelKeluar", labelKeluar)
        put("labelDurasi", labelDurasi)
        put("tampilkanDurasi", tampilkanDurasi)
        put("formatJamSajaKeluar", formatJamSajaKeluar)

        put("tampilkanRincianTarif", tampilkanRincianTarif)
        put("tampilkanDiskon", tampilkanDiskon)
        put("tampilkanPajakNominal", tampilkanPajakNominal)
        put("tampilkanCatatanPajak", tampilkanCatatanPajak)
        put("tampilkanStatusLunas", tampilkanStatusLunas)
        put("tampilkanBiayaParkir", tampilkanBiayaParkir)
        put("labelBiayaParkir", labelBiayaParkir)
        put("tampilkanDenda", tampilkanDenda)
        put("dendaHanyaJikaAda", dendaHanyaJikaAda)
        put("labelDenda", labelDenda)
        put("catatanDenda", catatanDenda)
        put("tampilkanAlasanKoreksi", tampilkanAlasanKoreksi)
        put("tampilkanSelisihBayar", tampilkanSelisihBayar)

        put("tampilkanNominalBayar", tampilkanNominalBayar)
        put("tampilkanKembalian", tampilkanKembalian)
        put("labelMetodeBayar", labelMetodeBayar)
        put("labelSaldoAwal", labelSaldoAwal)
        put("labelSaldoAkhir", labelSaldoAkhir)
        put("tampilkanSaldoTerpakai", tampilkanSaldoTerpakai)
        put("tampilkanJenisKartu", tampilkanJenisKartu)
        put("tampilkanReferensiQris", tampilkanReferensiQris)
        put("tampilkanInfoKartu", tampilkanInfoKartu)

        put("tampilkanMetodeTunai", tampilkanMetodeTunai)
        put("labelMetodeTunai", labelMetodeTunai)
        put("catatanMetodeTunai", catatanMetodeTunai)
        put("tampilkanMetodeQris", tampilkanMetodeQris)
        put("labelMetodeQris", labelMetodeQris)
        put("catatanMetodeQris", catatanMetodeQris)
        put("tampilkanMetodeUangElektronik", tampilkanMetodeUangElektronik)
        put("labelMetodeUangElektronik", labelMetodeUangElektronik)
        put("catatanMetodeUangElektronik", catatanMetodeUangElektronik)
        put("kolomPembayaran", JSONObject().apply {
            put("TUNAI", kolomMetode(MetodePembayaranKeluar.TUNAI).toJson())
            put("QRIS", kolomMetode(MetodePembayaranKeluar.QRIS).toJson())
            put("UANG_ELEKTRONIK", kolomMetode(MetodePembayaranKeluar.UANG_ELEKTRONIK).toJson())
        })
        put("labelRefQris", labelRefQris)
        put("labelNomorKartu", labelNomorKartu)
        put("nomorKartuDefault", nomorKartuDefault)
        put("saldoAwalDefault", saldoAwalDefault)

        put("spasiSetelahHeader", spasiSetelahHeader)
        put("spasiFooter", spasiFooter)
        put("spasiBaris", spasiBaris)
        put("karakterGaris", karakterGaris)
        put("garisSetelahLokasi", garisSetelahLokasi)
        put("garisSetelahDurasi", garisSetelahDurasi)
        put("lebarKertasMm", lebarKertasMm)
        put("jumlahCopy", jumlahCopy)
        put("feedLines", feedLines)
        put("autoCut", autoCut)
        put("bukaCashDrawer", bukaCashDrawer)
        put("jedaAntarCopyMs", jedaAntarCopyMs)
        put("cetakArsipKasir", cetakArsipKasir)
        put("tampilkanBarcode", tampilkanBarcode)
        put("tampilkanQr", tampilkanQr)
    }.toString()

    companion object {
        private fun optNullableInt(o: JSONObject, key: String): Int? =
            if (o.has(key) && !o.isNull(key)) o.optInt(key).coerceIn(10, 28) else null

        private fun optNullableBool(o: JSONObject, key: String): Boolean? =
            if (o.has(key) && !o.isNull(key)) o.optBoolean(key) else null

        private fun parseKolomMetode(
            kolomObj: JSONObject?,
            o: JSONObject,
            key: String,
            aktifKey: String,
            labelKey: String,
            catatanKey: String,
            defaultLabel: String
        ): ConfigMetodePembayaran {
            val fallbackAktif = o.optBoolean(aktifKey, true)
            val fallbackLabel = o.optString(labelKey, defaultLabel).ifBlank { defaultLabel }
            val fallbackCatatan = o.optString(catatanKey, "")
            val sub = kolomObj?.optJSONObject(key) ?: return ConfigMetodePembayaran(
                aktif = fallbackAktif,
                label = fallbackLabel,
                catatanTambahan = fallbackCatatan
            )
            return ConfigMetodePembayaran(
                aktif = sub.optBoolean("aktif", fallbackAktif),
                label = sub.optString("label", fallbackLabel).ifBlank { fallbackLabel },
                catatanTambahan = sub.optString("catatanTambahan", fallbackCatatan)
            )
        }

        fun fromJson(raw: String?): ExtraTemplateConfig {
            if (raw.isNullOrBlank()) return ExtraTemplateConfig()
            return try {
                val o = JSONObject(raw)
                val garisRaw = o.optString("karakterGaris", "-").trim().take(1)
                val garisAman = if (garisRaw in listOf("-", "=", "*", "#")) garisRaw else "-"
                val gateDefault = o.optBoolean("tampilkanGate", true)
                val kolomObj = o.optJSONObject("kolomPembayaran")

                val tunaiCfg = parseKolomMetode(
                    kolomObj, o, "TUNAI",
                    "tampilkanMetodeTunai", "labelMetodeTunai", "catatanMetodeTunai", "Tunai"
                )
                val qrisCfg = parseKolomMetode(
                    kolomObj, o, "QRIS",
                    "tampilkanMetodeQris", "labelMetodeQris", "catatanMetodeQris", "QRIS"
                )
                val emoneyCfg = parseKolomMetode(
                    kolomObj, o, "UANG_ELEKTRONIK",
                    "tampilkanMetodeUangElektronik", "labelMetodeUangElektronik", "catatanMetodeUangElektronik", "Uang Elektronik"
                )

                ExtraTemplateConfig(
                    tampilkanJudul = o.optBoolean("tampilkanJudul", true),
                    tampilkanLokasi = o.optBoolean("tampilkanLokasi", true),
                    tampilkanAlamat = o.optBoolean("tampilkanAlamat", true),
                    tampilkanSubJudul = o.optBoolean("tampilkanSubJudul", true),
                    subHeader = o.optString("subHeader", ""),
                    rataSubHeader = PerataanTeksStruk.fromKode(
                        o.optString("rataSubHeader", PerataanTeksStruk.CENTER.kode)
                    ),
                    tampilkanSubHeader = o.optBoolean("tampilkanSubHeader", true),
                    tampilkanTiket = o.optBoolean("tampilkanTiket", true),
                    tampilkanNomorTiketAsal = o.optBoolean("tampilkanNomorTiketAsal", false),
                    tampilkanFooter = o.optBoolean("tampilkanFooter", true),
                    rataFooter = PerataanTeksStruk.fromKode(
                        o.optString("rataFooter", PerataanTeksStruk.CENTER.kode)
                    ),
                    tampilkanDisclaimer = o.optBoolean("tampilkanDisclaimer", false),
                    teksDisclaimer = o.optString("teksDisclaimer", ""),
                    rataDisclaimer = PerataanTeksStruk.fromKode(
                        o.optString("rataDisclaimer", PerataanTeksStruk.CENTER.kode)
                    ),
                    modeRingkas = o.optBoolean("modeRingkas", false),
                    fontJudul = optNullableInt(o, "fontJudul"),
                    tebalJudul = optNullableBool(o, "tebalJudul"),
                    fontSubHeader = optNullableInt(o, "fontSubHeader"),
                    tebalSubHeader = optNullableBool(o, "tebalSubHeader"),
                    fontLokasi = optNullableInt(o, "fontLokasi"),
                    tebalLokasi = optNullableBool(o, "tebalLokasi"),
                    fontAlamat = optNullableInt(o, "fontAlamat"),
                    tebalAlamat = optNullableBool(o, "tebalAlamat"),
                    fontSubJudul = optNullableInt(o, "fontSubJudul"),
                    tebalSubJudul = optNullableBool(o, "tebalSubJudul"),
                    tampilkanGate = gateDefault,
                    tampilkanGateInOut = o.optBoolean("tampilkanGateInOut", gateDefault),
                    labelGateMasuk = o.optString("labelGateMasuk", "Gate In"),
                    labelGateKeluar = o.optString("labelGateKeluar", "Gate Out"),
                    gateKeluarDefault = o.optString("gateKeluarDefault", ""),
                    tampilkanOperator = o.optBoolean("tampilkanOperator", false),
                    labelOperator = o.optString("labelOperator", "Kasir"),
                    namaOperatorDefault = o.optString("namaOperatorDefault", ""),
                    tampilkanShift = o.optBoolean("tampilkanShift", false),
                    labelShift = o.optString("labelShift", "Shift"),
                    labelKendaraan = o.optString("labelKendaraan", "Kendaraan"),
                    tampilkanJenisKendaraan = o.optBoolean("tampilkanJenisKendaraan", true),
                    tampilkanPlatNomor = o.optBoolean("tampilkanPlatNomor", true),
                    labelPlatNomor = o.optString("labelPlatNomor", "No. Polisi"),
                    labelMasuk = o.optString("labelMasuk", "Masuk"),
                    labelKeluar = o.optString("labelKeluar", "Keluar"),
                    labelDurasi = o.optString("labelDurasi", "Durasi"),
                    tampilkanDurasi = o.optBoolean("tampilkanDurasi", true),
                    formatJamSajaKeluar = o.optBoolean("formatJamSajaKeluar", false),
                    tampilkanRincianTarif = o.optBoolean("tampilkanRincianTarif", false),
                    tampilkanDiskon = o.optBoolean("tampilkanDiskon", false),
                    tampilkanPajakNominal = o.optBoolean("tampilkanPajakNominal", false),
                    tampilkanCatatanPajak = o.optBoolean("tampilkanCatatanPajak", true),
                    tampilkanStatusLunas = o.optBoolean("tampilkanStatusLunas", true),
                    tampilkanBiayaParkir = o.optBoolean("tampilkanBiayaParkir", true),
                    labelBiayaParkir = o.optString("labelBiayaParkir", "Biaya Parkir"),
                    tampilkanDenda = o.optBoolean("tampilkanDenda", false),
                    dendaHanyaJikaAda = o.optBoolean("dendaHanyaJikaAda", true),
                    labelDenda = o.optString("labelDenda", "Denda"),
                    catatanDenda = o.optString("catatanDenda", ""),
                    tampilkanAlasanKoreksi = o.optBoolean("tampilkanAlasanKoreksi", false),
                    tampilkanSelisihBayar = o.optBoolean("tampilkanSelisihBayar", false),
                    tampilkanNominalBayar = o.optBoolean("tampilkanNominalBayar", true),
                    tampilkanKembalian = o.optBoolean("tampilkanKembalian", true),
                    labelMetodeBayar = o.optString("labelMetodeBayar", "Bayar"),
                    labelSaldoAwal = o.optString("labelSaldoAwal", "Saldo Awal"),
                    labelSaldoAkhir = o.optString("labelSaldoAkhir", "Sisa Saldo"),
                    tampilkanSaldoTerpakai = o.optBoolean("tampilkanSaldoTerpakai", false),
                    tampilkanJenisKartu = o.optBoolean("tampilkanJenisKartu", false),
                    tampilkanReferensiQris = o.optBoolean("tampilkanReferensiQris", true),
                    tampilkanInfoKartu = o.optBoolean("tampilkanInfoKartu", true),
                    tampilkanMetodeTunai = tunaiCfg.aktif,
                    labelMetodeTunai = tunaiCfg.label,
                    catatanMetodeTunai = tunaiCfg.catatanTambahan,
                    tampilkanMetodeQris = qrisCfg.aktif,
                    labelMetodeQris = qrisCfg.label,
                    catatanMetodeQris = qrisCfg.catatanTambahan,
                    tampilkanMetodeUangElektronik = emoneyCfg.aktif,
                    labelMetodeUangElektronik = emoneyCfg.label,
                    catatanMetodeUangElektronik = emoneyCfg.catatanTambahan,
                    labelRefQris = o.optString("labelRefQris", "Ref. QRIS").ifBlank { "Ref. QRIS" },
                    labelNomorKartu = o.optString("labelNomorKartu", "No. Kartu").ifBlank { "No. Kartu" },
                    nomorKartuDefault = o.optString("nomorKartuDefault", ""),
                    saldoAwalDefault = o.optLong("saldoAwalDefault", 0L).coerceAtLeast(0L),
                    spasiSetelahHeader = o.optInt("spasiSetelahHeader", 1).coerceIn(0, 4),
                    spasiFooter = o.optInt("spasiFooter", 2).coerceIn(1, 5),
                    spasiBaris = o.optInt("spasiBaris", 1).coerceIn(1, 3),
                    karakterGaris = garisAman,
                    garisSetelahLokasi = o.optBoolean("garisSetelahLokasi", true),
                    garisSetelahDurasi = o.optBoolean("garisSetelahDurasi", true),
                    lebarKertasMm = if (o.optInt("lebarKertasMm", 58) == 80) 80 else 58,
                    jumlahCopy = o.optInt("jumlahCopy", 1).coerceIn(1, 5),
                    feedLines = o.optInt("feedLines", 3).coerceIn(0, 10),
                    autoCut = o.optBoolean("autoCut", false),
                    bukaCashDrawer = o.optBoolean("bukaCashDrawer", false),
                    jedaAntarCopyMs = o.optInt("jedaAntarCopyMs", 300).coerceIn(0, 5000),
                    cetakArsipKasir = o.optBoolean("cetakArsipKasir", false),
                    tampilkanBarcode = o.optBoolean("tampilkanBarcode", false),
                    tampilkanQr = o.optBoolean("tampilkanQr", false)
                )
            } catch (_: Exception) {
                ExtraTemplateConfig()
            }
        }
    }
}
