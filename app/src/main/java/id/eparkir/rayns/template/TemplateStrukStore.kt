package id.eparkir.rayns.template

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import id.eparkir.rayns.pembayaran.MetodePembayaranKeluar
import id.eparkir.rayns.pembayaran.QrisConfigStore
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.security.SecureRandom
import java.util.Locale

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

data class ExtraTemplateConfig(
    // Visibilitas Blok Utama (Switch On/Off untuk semua template)
    val tampilkanJudul: Boolean = true,
    val tampilkanLokasi: Boolean = true,
    val tampilkanAlamat: Boolean = true,
    val tampilkanSubJudul: Boolean = true,
    val subHeader: String = "",
    val rataSubHeader: PerataanTeksStruk = PerataanTeksStruk.CENTER,
    val tampilkanSubHeader: Boolean = true,
    val tampilkanTiket: Boolean = true,
    val tampilkanFooter: Boolean = true,
    val rataFooter: PerataanTeksStruk = PerataanTeksStruk.CENTER,

    // Gate & Petugas
    val tampilkanGate: Boolean = true,
    val tampilkanGateInOut: Boolean = true,
    val labelGateMasuk: String = "Gate In",
    val labelGateKeluar: String = "Gate Out",
    val gateKeluarDefault: String = "",
    val tampilkanOperator: Boolean = false,
    val labelOperator: String = "Kasir",
    val namaOperatorDefault: String = "",

    // Kendaraan & Waktu
    val labelKendaraan: String = "Kendaraan",
    val tampilkanPlatNomor: Boolean = true,
    val labelPlatNomor: String = "No. Polisi",
    val labelMasuk: String = "Masuk",
    val labelKeluar: String = "Keluar",
    val labelDurasi: String = "Durasi",
    val tampilkanDurasi: Boolean = true,
    val formatJamSajaKeluar: Boolean = false,

    // Tarif & Pembayaran
    val tampilkanBiayaParkir: Boolean = true,
    val labelBiayaParkir: String = "Biaya Parkir",
    val tampilkanDenda: Boolean = false,
    val labelDenda: String = "Denda",
    val catatanDenda: String = "",
    val labelMetodeBayar: String = "Bayar",
    val labelSaldoAwal: String = "Saldo Awal",
    val labelSaldoAkhir: String = "Sisa Saldo",
    val tampilkanInfoKartu: Boolean = true,

    // Switch & Kolom Metode Pembayaran (Tunai, QRIS, Uang Elektronik)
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

    // Tata Letak & Cetak
    val spasiSetelahHeader: Int = 1,
    val spasiFooter: Int = 2,
    val spasiBaris: Int = 1,
    val karakterGaris: String = "-",
    val lebarKertasMm: Int = 58,
    val jumlahCopy: Int = 1,
    val feedLines: Int = 3,
    val tampilkanBarcode: Boolean = false,
    val tampilkanQr: Boolean = false
) {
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
        put("tampilkanJudul", tampilkanJudul)
        put("tampilkanLokasi", tampilkanLokasi)
        put("tampilkanAlamat", tampilkanAlamat)
        put("tampilkanSubJudul", tampilkanSubJudul)
        put("subHeader", subHeader)
        put("rataSubHeader", rataSubHeader.kode)
        put("tampilkanSubHeader", tampilkanSubHeader)
        put("tampilkanTiket", tampilkanTiket)
        put("tampilkanFooter", tampilkanFooter)
        put("rataFooter", rataFooter.kode)
        put("tampilkanGate", tampilkanGate)
        put("tampilkanGateInOut", tampilkanGateInOut)
        put("labelGateMasuk", labelGateMasuk)
        put("labelGateKeluar", labelGateKeluar)
        put("gateKeluarDefault", gateKeluarDefault)
        put("tampilkanOperator", tampilkanOperator)
        put("labelOperator", labelOperator)
        put("namaOperatorDefault", namaOperatorDefault)
        put("labelKendaraan", labelKendaraan)
        put("tampilkanPlatNomor", tampilkanPlatNomor)
        put("labelPlatNomor", labelPlatNomor)
        put("labelMasuk", labelMasuk)
        put("labelKeluar", labelKeluar)
        put("labelDurasi", labelDurasi)
        put("tampilkanDurasi", tampilkanDurasi)
        put("formatJamSajaKeluar", formatJamSajaKeluar)
        put("tampilkanBiayaParkir", tampilkanBiayaParkir)
        put("labelBiayaParkir", labelBiayaParkir)
        put("tampilkanDenda", tampilkanDenda)
        put("labelDenda", labelDenda)
        put("catatanDenda", catatanDenda)
        put("labelMetodeBayar", labelMetodeBayar)
        put("labelSaldoAwal", labelSaldoAwal)
        put("labelSaldoAkhir", labelSaldoAkhir)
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
        put("lebarKertasMm", lebarKertasMm)
        put("jumlahCopy", jumlahCopy)
        put("feedLines", feedLines)
        put("tampilkanBarcode", tampilkanBarcode)
        put("tampilkanQr", tampilkanQr)
    }.toString()

    companion object {
        fun fromJson(raw: String?): ExtraTemplateConfig {
            if (raw.isNullOrBlank()) return ExtraTemplateConfig()
            return try {
                val o = JSONObject(raw)
                val garisRaw = o.optString("karakterGaris", "-").trim().take(1)
                val garisAman = if (garisRaw in listOf("-", "=", "*", "#")) garisRaw else "-"
                val gateDefault = o.optBoolean("tampilkanGate", true)
                val kolomObj = o.optJSONObject("kolomPembayaran")

                val tunaiCfg = ConfigMetodePembayaran.fromJson(
                    kolomObj?.optJSONObject("TUNAI"),
                    o.optString("labelMetodeTunai", "Tunai").ifBlank { "Tunai" }
                ).copy(
                    aktif = kolomObj?.optJSONObject("TUNAI")?.optBoolean("aktif", o.optBoolean("tampilkanMetodeTunai", true))
                        ?: o.optBoolean("tampilkanMetodeTunai", true),
                    catatanTambahan = kolomObj?.optJSONObject("TUNAI")?.optString("catatanTambahan", o.optString("catatanMetodeTunai", ""))
                        ?: o.optString("catatanMetodeTunai", "")
                )

                val qrisCfg = ConfigMetodePembayaran.fromJson(
                    kolomObj?.optJSONObject("QRIS"),
                    o.optString("labelMetodeQris", "QRIS").ifBlank { "QRIS" }
                ).copy(
                    aktif = kolomObj?.optJSONObject("QRIS")?.optBoolean("aktif", o.optBoolean("tampilkanMetodeQris", true))
                        ?: o.optBoolean("tampilkanMetodeQris", true),
                    catatanTambahan = kolomObj?.optJSONObject("QRIS")?.optString("catatanTambahan", o.optString("catatanMetodeQris", ""))
                        ?: o.optString("catatanMetodeQris", "")
                )

                val emoneyCfg = ConfigMetodePembayaran.fromJson(
                    kolomObj?.optJSONObject("UANG_ELEKTRONIK"),
                    o.optString("labelMetodeUangElektronik", "Uang Elektronik").ifBlank { "Uang Elektronik" }
                ).copy(
                    aktif = kolomObj?.optJSONObject("UANG_ELEKTRONIK")?.optBoolean("aktif", o.optBoolean("tampilkanMetodeUangElektronik", true))
                        ?: o.optBoolean("tampilkanMetodeUangElektronik", true),
                    catatanTambahan = kolomObj?.optJSONObject("UANG_ELEKTRONIK")?.optString("catatanTambahan", o.optString("catatanMetodeUangElektronik", ""))
                        ?: o.optString("catatanMetodeUangElektronik", "")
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
                    tampilkanFooter = o.optBoolean("tampilkanFooter", true),
                    rataFooter = PerataanTeksStruk.fromKode(
                        o.optString("rataFooter", PerataanTeksStruk.CENTER.kode)
                    ),
                    tampilkanGate = gateDefault,
                    tampilkanGateInOut = o.optBoolean("tampilkanGateInOut", gateDefault),
                    labelGateMasuk = o.optString("labelGateMasuk", "Gate In"),
                    labelGateKeluar = o.optString("labelGateKeluar", "Gate Out"),
                    gateKeluarDefault = o.optString("gateKeluarDefault", ""),
                    tampilkanOperator = o.optBoolean("tampilkanOperator", false),
                    labelOperator = o.optString("labelOperator", "Kasir"),
                    namaOperatorDefault = o.optString("namaOperatorDefault", ""),
                    labelKendaraan = o.optString("labelKendaraan", "Kendaraan"),
                    tampilkanPlatNomor = o.optBoolean("tampilkanPlatNomor", true),
                    labelPlatNomor = o.optString("labelPlatNomor", "No. Polisi"),
                    labelMasuk = o.optString("labelMasuk", "Masuk"),
                    labelKeluar = o.optString("labelKeluar", "Keluar"),
                    labelDurasi = o.optString("labelDurasi", "Durasi"),
                    tampilkanDurasi = o.optBoolean("tampilkanDurasi", true),
                    formatJamSajaKeluar = o.optBoolean("formatJamSajaKeluar", false),
                    tampilkanBiayaParkir = o.optBoolean("tampilkanBiayaParkir", true),
                    labelBiayaParkir = o.optString("labelBiayaParkir", "Biaya Parkir"),
                    tampilkanDenda = o.optBoolean("tampilkanDenda", false),
                    labelDenda = o.optString("labelDenda", "Denda"),
                    catatanDenda = o.optString("catatanDenda", ""),
                    labelMetodeBayar = o.optString("labelMetodeBayar", "Bayar"),
                    labelSaldoAwal = o.optString("labelSaldoAwal", "Saldo Awal"),
                    labelSaldoAkhir = o.optString("labelSaldoAkhir", "Sisa Saldo"),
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
                    lebarKertasMm = if (o.optInt("lebarKertasMm", 58) == 80) 80 else 58,
                    jumlahCopy = o.optInt("jumlahCopy", 1).coerceIn(1, 5),
                    feedLines = o.optInt("feedLines", 3).coerceIn(0, 10),
                    tampilkanBarcode = o.optBoolean("tampilkanBarcode", false),
                    tampilkanQr = o.optBoolean("tampilkanQr", false)
                )
            } catch (_: Exception) {
                ExtraTemplateConfig()
            }
        }
    }
}

class TemplateStrukStore(
    context: Context
) {
    private val appContext = context.applicationContext
    private val random = SecureRandom()

    fun getCurrentUserKey(): String {
        val sessionPrefs = appContext.getSharedPreferences("eparkir_auth_session", Context.MODE_PRIVATE)
        val uid = sessionPrefs.getString("uid", "").orEmpty().trim()
        val email = sessionPrefs.getString("email", "").orEmpty().trim()
        val raw = when {
            uid.isNotBlank() -> uid
            email.isNotBlank() -> email
            else -> "guest"
        }
        return raw
            .replace(".", "_")
            .replace("#", "_")
            .replace("$", "_")
            .replace("[", "_")
            .replace("]", "_")
            .replace("/", "_")
            .replace("@", "_")
            .ifBlank { "guest" }
    }

    private fun prefs() = appContext.getSharedPreferences(
        "eparkir_template_struk_${getCurrentUserKey()}",
        Context.MODE_PRIVATE
    )

    fun simpanSinkronisasiPembayaran(
        lokasiKey: String,
        metodeDefault: MetodePembayaranKeluar,
        namaMerchantQris: String,
        labelOverride: Map<MetodePembayaranKeluar, String> = emptyMap()
    ) {
        val safeLokasi = lokasiKey.trim().ifBlank { "default" }
        val editor = prefs().edit()
            .putString("payment_default_$safeLokasi", metodeDefault.kode)
        if (namaMerchantQris.isNotBlank()) {
            editor.putString("payment_merchant_qris_$safeLokasi", namaMerchantQris.trim())
        }
        labelOverride.forEach { (metode, label) ->
            if (label.isNotBlank()) {
                editor.putString("payment_label_${metode.kode}_$safeLokasi", label.trim())
            }
        }
        editor.apply()

        val activeTemplate = ambilTemplateAktif()
        val custom = ambilCustomTemplate(activeTemplate)
        val extraUpdated = custom.extra.copy(
            labelMetodeQris = labelOverride[MetodePembayaranKeluar.QRIS]
                ?.ifBlank { custom.extra.labelMetodeQris }
                ?: custom.extra.labelMetodeQris,
            catatanMetodeQris = if (namaMerchantQris.isNotBlank() && custom.extra.catatanMetodeQris.isBlank()) {
                "Merchant: ${namaMerchantQris.trim()}"
            } else {
                custom.extra.catatanMetodeQris
            }
        )
        simpanExtraTemplate(activeTemplate.kode, extraUpdated)
    }

    fun ambilMetodeDefaultTersinkron(lokasiKey: String): MetodePembayaranKeluar {
        val safeLokasi = lokasiKey.trim().ifBlank { "default" }
        val raw = prefs().getString("payment_default_$safeLokasi", MetodePembayaranKeluar.TUNAI.kode)
        return MetodePembayaranKeluar.fromKode(raw)
    }

    fun ambilMerchantQrisTersinkron(kodeGate: String, namaLokasi: String): String {
        val qrisStore = QrisConfigStore(appContext)
        val resolved = qrisStore.resolveQrisConfig(kodeGate, namaLokasi)
        if (resolved.merchant.isNotBlank() && resolved.merchant != "QRIS Parkir") {
            return resolved.merchant
        }
        val safeLokasi = namaLokasi.trim().ifBlank { "default" }
        return prefs().getString("payment_merchant_qris_$safeLokasi", resolved.merchant).orEmpty()
    }

    fun simpanTemplateAktif(template: TemplateStrukKeluar) {
        prefs().edit().putString("active_template_kode", template.kode).apply()
    }

    fun ambilTemplateAktif(): TemplateStrukKeluar {
        val kode = prefs().getString("active_template_kode", TemplateStrukKeluar.STANDAR_POS.kode)
        return TemplateStrukKeluar.fromKode(kode)
    }

    fun simpanIdTemplateAktif(id: String) {
        prefs().edit().putString("active_template_id", id.trim()).apply()
    }

    fun ambilIdTemplateAktif(): String =
        prefs().getString("active_template_id", "").orEmpty()

    fun simpanExtraTemplate(key: String, extra: ExtraTemplateConfig) {
        val safe = key.trim().ifBlank { ambilTemplateAktif().kode }
        prefs().edit().putString("extra_$safe", extra.toJson()).apply()
    }

    fun ambilExtraTemplate(key: String): ExtraTemplateConfig {
        val safe = key.trim().ifBlank { ambilTemplateAktif().kode }
        return ExtraTemplateConfig.fromJson(prefs().getString("extra_$safe", null))
    }

    fun hapusExtraTemplate(key: String) {
        val safe = key.trim()
        if (safe.isBlank()) return
        prefs().edit().remove("extra_$safe").apply()
    }

    fun normalisasiModeTiket(modeRaw: String?): String {
        return when (modeRaw?.trim()?.uppercase(Locale.ROOT)) {
            "ANGKA", "NUMERIC", "NUMBER", "NUMERIK" -> "ANGKA"
            else -> "ALFANUMERIK"
        }
    }

    fun normalisasiPrefixTiket(prefixRaw: String?, fallback: String = ""): String {
        val raw = prefixRaw?.trim().orEmpty().ifBlank { fallback.trim() }
        if (raw.isBlank()) return ""
        val bersih = raw.uppercase(Locale.ROOT).replace(Regex("[^A-Z0-9-]"), "")
        if (bersih.isBlank()) return ""
        return if (bersih.endsWith("-")) bersih else "$bersih-"
    }

    fun normalisasiFontSize(raw: Int, fallback: Int = 12): Int {
        return if (raw in 10..28) raw else fallback.coerceIn(10, 28)
    }

    fun generateKodeTiket(
        prefixRaw: String?,
        modeRaw: String?,
        panjangAcak: Int = 6
    ): String {
        val prefix = normalisasiPrefixTiket(prefixRaw)
        val mode = normalisasiModeTiket(modeRaw)
        val pool = if (mode == "ANGKA") "0123456789" else "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val acak = buildString(panjangAcak) {
            repeat(panjangAcak) {
                append(pool[random.nextInt(pool.length)])
            }
        }
        return if (prefix.isBlank()) acak else "$prefix$acak"
    }

    fun simpanCustomTemplate(custom: CustomTemplateStruk) {
        val kode = custom.template.kode
        prefs().edit()
            .putBoolean("customized_$kode", true)
            .putString("judul_$kode", custom.judul.trim())
            .putString("label_lokasi_$kode", custom.labelLokasi.trim())
            .putString("sub_judul_$kode", custom.subJudulDokumen.trim())
            .putString("alamat_gedung_$kode", custom.alamatGedung.trim())
            .putString("kode_gate_$kode", custom.kodeGate.trim().uppercase(Locale.ROOT))
            .putString("label_tiket_$kode", custom.labelTiket.trim())
            .putString("prefix_tiket_$kode", normalisasiPrefixTiket(custom.prefixTiket))
            .putString("mode_tiket_$kode", normalisasiModeTiket(custom.modeGenerateTiket))
            .putString("catatan_tambahan_$kode", custom.catatanTambahan.trim())
            .putString("foto_gedung_b64_$kode", custom.fotoGedungBase64)
            .putString("foto_gedung_url_$kode", custom.fotoGedungUrl.trim())
            .putString("foto_gedung_file_id_$kode", custom.fotoGedungFileId.trim())
            .putBoolean("tampilkan_logo_$kode", custom.tampilkanLogo)
            .putInt("font_header_$kode", normalisasiFontSize(custom.ukuranFontHeader, 16))
            .putInt("font_body_$kode", normalisasiFontSize(custom.ukuranFontBody, 12))
            .putBoolean("tebal_header_$kode", custom.tebalHeader)
            .putBoolean("tebal_body_$kode", custom.tebalBody)
            .putBoolean("tampilkan_garis_$kode", custom.tampilkanGaris)
            .putString("footer_$kode", custom.footer.trim())
            .putString("rata_judul_$kode", custom.rataJudul.kode)
            .putString("rata_label_lokasi_$kode", custom.rataLabelLokasi.kode)
            .putString("rata_sub_judul_$kode", custom.rataSubJudul.kode)
            .putString("rata_alamat_$kode", custom.rataAlamat.kode)
            .putString("extra_$kode", custom.extra.toJson())
            .apply()
    }

    fun ambilCustomTemplate(template: TemplateStrukKeluar): CustomTemplateStruk {
        val p = prefs()
        val kode = template.kode
        val customized = p.getBoolean("customized_$kode", false)

        val judul = if (customized) {
            p.getString("judul_$kode", "").orEmpty()
        } else {
            p.getString("judul_$kode", "").orEmpty().ifBlank { template.judulDefault }
        }
        val labelLokasi = if (customized) {
            p.getString("label_lokasi_$kode", "").orEmpty()
        } else {
            p.getString("label_lokasi_$kode", "").orEmpty().ifBlank { template.labelLokasiDefault }
        }
        val subJudulDokumen = p.getString("sub_judul_$kode", "").orEmpty()
        val alamatGedung = p.getString("alamat_gedung_$kode", "").orEmpty()
        val kodeGate = p.getString("kode_gate_$kode", "").orEmpty().ifBlank { template.kodeGateDefault }
        val labelTiket = p.getString("label_tiket_$kode", "").orEmpty().ifBlank { template.labelTiketDefault }
        val prefixTiket = p.getString("prefix_tiket_$kode", "").orEmpty().ifBlank { template.prefixTiketDefault }
        val modeGenerateTiket = normalisasiModeTiket(
            p.getString("mode_tiket_$kode", template.modeTiketDefault)
        )
        val catatanTambahan = p.getString("catatan_tambahan_$kode", "").orEmpty()
        val fotoGedungBase64 = p.getString("foto_gedung_b64_$kode", "").orEmpty()
        val fotoGedungUrl = p.getString("foto_gedung_url_$kode", "").orEmpty()
        val fotoGedungFileId = p.getString("foto_gedung_file_id_$kode", "").orEmpty()
        val tampilkanLogo = p.getBoolean("tampilkan_logo_$kode", true)
        val ukuranFontHeader = normalisasiFontSize(p.getInt("font_header_$kode", 16), 16)
        val ukuranFontBody = normalisasiFontSize(p.getInt("font_body_$kode", 12), 12)
        val tebalHeader = p.getBoolean("tebal_header_$kode", true)
        val tebalBody = p.getBoolean("tebal_body_$kode", false)
        val tampilkanGaris = p.getBoolean(
            "tampilkan_garis_$kode",
            CustomTemplateStruk.defaultTampilkanGaris(template)
        )
        val footer = if (customized) {
            p.getString("footer_$kode", "").orEmpty()
        } else {
            p.getString("footer_$kode", "").orEmpty().ifBlank { template.footerDefault }
        }
        val rataJudul = PerataanTeksStruk.fromKode(p.getString("rata_judul_$kode", null))
        val rataLabelLokasi = PerataanTeksStruk.fromKode(p.getString("rata_label_lokasi_$kode", null))
        val rataSubJudul = PerataanTeksStruk.fromKode(p.getString("rata_sub_judul_$kode", PerataanTeksStruk.CENTER.kode))
        val rataAlamat = PerataanTeksStruk.fromKode(p.getString("rata_alamat_$kode", null))
        val extra = ExtraTemplateConfig.fromJson(p.getString("extra_$kode", null))

        return CustomTemplateStruk(
            template = template,
            judul = judul,
            labelLokasi = labelLokasi,
            subJudulDokumen = subJudulDokumen,
            alamatGedung = alamatGedung,
            kodeGate = kodeGate,
            labelTiket = labelTiket,
            prefixTiket = prefixTiket,
            modeGenerateTiket = modeGenerateTiket,
            catatanTambahan = catatanTambahan,
            fotoGedungBase64 = fotoGedungBase64,
            fotoGedungUrl = fotoGedungUrl,
            fotoGedungFileId = fotoGedungFileId,
            tampilkanLogo = tampilkanLogo,
            ukuranFontHeader = ukuranFontHeader,
            ukuranFontBody = ukuranFontBody,
            tebalHeader = tebalHeader,
            tebalBody = tebalBody,
            tampilkanGaris = tampilkanGaris,
            footer = footer,
            rataJudul = rataJudul,
            rataLabelLokasi = rataLabelLokasi,
            rataSubJudul = rataSubJudul,
            rataAlamat = rataAlamat,
            extra = extra
        )
    }

    fun resetTemplateKeDefault(template: TemplateStrukKeluar) {
        val kode = template.kode
        prefs().edit()
            .remove("customized_$kode")
            .remove("judul_$kode")
            .remove("label_lokasi_$kode")
            .remove("sub_judul_$kode")
            .remove("alamat_gedung_$kode")
            .remove("kode_gate_$kode")
            .remove("label_tiket_$kode")
            .remove("prefix_tiket_$kode")
            .remove("mode_tiket_$kode")
            .remove("catatan_tambahan_$kode")
            .remove("foto_gedung_b64_$kode")
            .remove("foto_gedung_url_$kode")
            .remove("foto_gedung_file_id_$kode")
            .remove("tampilkan_logo_$kode")
            .remove("font_header_$kode")
            .remove("font_body_$kode")
            .remove("tebal_header_$kode")
            .remove("tebal_body_$kode")
            .remove("tampilkan_garis_$kode")
            .remove("footer_$kode")
            .remove("rata_judul_$kode")
            .remove("rata_label_lokasi_$kode")
            .remove("rata_sub_judul_$kode")
            .remove("rata_alamat_$kode")
            .remove("extra_$kode")
            .apply()
    }

    fun cacheLogoFile(key: String): File {
        val safe = key.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(appContext.cacheDir, "template_logos/${getCurrentUserKey()}_$safe.jpg")
    }

    fun encodeFotoGedungToBase64(bitmap: Bitmap): String {
        val maxSide = 640
        val width = bitmap.width.coerceAtLeast(1)
        val height = bitmap.height.coerceAtLeast(1)
        val scale = minOf(1f, maxSide.toFloat() / maxOf(width, height).toFloat())
        val targetW = (width * scale).toInt().coerceAtLeast(1)
        val targetH = (height * scale).toInt().coerceAtLeast(1)
        val resized = if (targetW == width && targetH == height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        }

        var quality = 75
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, quality, out)
            bytes = out.toByteArray()
            quality -= 10
        } while (bytes.size > 180_000 && quality >= 30)

        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    fun decodeFotoGedungBitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val clean = base64.substringAfter("base64,", base64)
            val bytes = Base64.decode(clean, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }
}
