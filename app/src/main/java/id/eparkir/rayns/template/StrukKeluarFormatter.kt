package id.eparkir.rayns.template

import java.text.NumberFormat
import java.util.Locale

data class DataStrukKeluar(
    val nomorNota: String,
    val nomorTiketAsal: String = "",
    val nomorSeriStruk: String = "",
    val platNomor: String,
    val golonganKendaraan: String,
    val idMember: String = "",
    val gateMasuk: String,
    val gateKeluar: String,
    val waktuMasuk: String,
    val waktuKeluar: String,
    val durasi: String,
    val statusMenginap: String = "",
    val operator: String,
    val shift: String,
    val tarifDasar: Long,
    val tarifProgresif: Long,
    val diskon: Long = 0L,
    val pajakNominal: Long = 0L,
    val pajakPersen: Int = 10,
    val denda: Long = 0L,
    val alasanKoreksi: String = "",
    val selisihBayar: Long = 0L,
    val statusTransaksi: String = "LUNAS",
    val totalBayar: Long,
    val metodeBayar: String,
    val nomorKartu: String = "",
    val saldoAwal: Long? = null,
    val saldoTerpakai: Long? = null,
    val sisaSaldo: Long? = null,
    val uangDiterima: Long? = null,
    val kembalian: Long? = null,
    val qrisRef: String = "",
    val namaLokasiOverride: String? = null,
    val alamatOverride: String? = null,
    // Field tambahan lintas sektor nasional
    val retailNoStrukBelanja: String = "",
    val retailMinBelanjaInfo: String = "",
    val retailVoucherPoin: String = "",
    val rsStatusDarurat: String = "",
    val rsRawatInapInfo: String = "",
    val kampusIdCivitas: String = "",
    val kampusStatusCivitas: String = "",
    val wisataZonaLantai: String = "",
    val wisataEventPass: String = "",
    val isNonTunaiOrLunas: Boolean = true
)

object StrukKeluarFormatter {

    private val localeId = Locale("in", "ID")

    fun jumlahKolom(lebarKertasMm: Int): Int = if (lebarKertasMm == 80) 48 else 32

    fun formatRupiah(nominal: Long): String {
        val nf = NumberFormat.getNumberInstance(localeId)
        nf.isGroupingUsed = true
        return "Rp ${nf.format(nominal)}"
    }

    fun maskPlat(plat: String): String {
        val clean = plat.trim()
        if (clean.length <= 3) return clean
        val parts = clean.split(" ").filter { it.isNotBlank() }
        if (parts.size >= 2) {
            val tengah = parts[1].mapIndexed { idx, c -> if (idx == 0) c else '*' }.joinToString("")
            return "${parts[0]} $tengah ${parts.drop(2).joinToString(" ")}".trim()
        }
        return clean.take(2) + "*".repeat(clean.length - 2)
    }

    fun maskKartu(nomor: String): String {
        val digits = nomor.filter { it.isDigit() }
        if (digits.length <= 4) return nomor
        return "**** **** ${digits.takeLast(4)}"
    }

    fun maskTeksUmum(raw: String): String {
        val t = raw.trim()
        if (t.length <= 4) return t
        return t.take(2) + "***" + t.takeLast(2)
    }

    fun buatSampleData(sektor: SektorOperasional): DataStrukKeluar = when (sektor) {
        SektorOperasional.MINIMARKET_RETAIL, SektorOperasional.PASAR_MODERN -> DataStrukKeluar(
            nomorNota = "RTL-20261227-019",
            nomorTiketAsal = "IN-019",
            platNomor = "B 4821 KLM",
            golonganKendaraan = "Roda 2 (Motor)",
            gateMasuk = "GATE-IN-01",
            gateKeluar = "POS-KASIR-02",
            waktuMasuk = "27/12/2026 08:10",
            waktuKeluar = "27/12/2026 09:15",
            durasi = "1 Jam 5 Menit",
            operator = "Kasir 02 (Rina)",
            shift = "Pagi",
            tarifDasar = 2000L,
            tarifProgresif = 0L,
            diskon = 2000L,
            statusTransaksi = "LUNAS",
            totalBayar = 0L,
            metodeBayar = "VALIDASI STRUK",
            retailNoStrukBelanja = "INV-882104",
            retailMinBelanjaInfo = "Min. Rp 50.000 -> Gratis 1 Jam",
            retailVoucherPoin = "STAMP-12 / VCH-HEMAT"
        )
        SektorOperasional.RUMAH_SAKIT -> DataStrukKeluar(
            nomorNota = "RS-20261227-008",
            platNomor = "B 1902 SJA",
            golonganKendaraan = "Roda 4 (Mobil)",
            gateMasuk = "GATE-IGD",
            gateKeluar = "EXIT-UTAMA",
            waktuMasuk = "27/12/2026 05:30",
            waktuKeluar = "27/12/2026 09:10",
            durasi = "3 Jam 40 Menit",
            operator = "Petugas 01",
            shift = "Pagi",
            tarifDasar = 5000L,
            tarifProgresif = 6000L,
            statusTransaksi = "LUNAS",
            totalBayar = 11000L,
            metodeBayar = "QRIS",
            qrisRef = "RRN-9928172",
            rsStatusDarurat = "Area Drop-Off IGD",
            rsRawatInapInfo = "Keluarga Pasien Rawat Inap"
        )
        SektorOperasional.UNIVERSITAS -> DataStrukKeluar(
            nomorNota = "KMP-20261227-104",
            platNomor = "B 6112 TUV",
            golonganKendaraan = "Roda 2 (Motor)",
            gateMasuk = "GERBANG-BARAT",
            gateKeluar = "GERBANG-TIMUR",
            waktuMasuk = "27/12/2026 07:00",
            waktuKeluar = "27/12/2026 09:18",
            durasi = "2 Jam 18 Menit",
            operator = "Satpam 03",
            shift = "Pagi",
            tarifDasar = 2000L,
            tarifProgresif = 0L,
            statusTransaksi = "LUNAS",
            totalBayar = 2000L,
            metodeBayar = "TUNAI",
            uangDiterima = 5000L,
            kembalian = 3000L,
            kampusIdCivitas = "2023081044",
            kampusStatusCivitas = "Mahasiswa Aktif"
        )
        SektorOperasional.WISATA_BUS -> DataStrukKeluar(
            nomorNota = "WST-20261227-033",
            platNomor = "D 7712 AB",
            golonganKendaraan = "Bus Pariwisata",
            gateMasuk = "LOKET-BUS-A",
            gateKeluar = "EXIT-KAWASAN",
            waktuMasuk = "27/12/2026 06:45",
            waktuKeluar = "27/12/2026 09:20",
            durasi = "2 Jam 35 Menit",
            operator = "Loket 01",
            shift = "Pagi",
            tarifDasar = 25000L,
            tarifProgresif = 0L,
            pajakNominal = 2500L,
            statusTransaksi = "LUNAS",
            totalBayar = 25000L,
            metodeBayar = "E-MONEY",
            nomorKartu = "6032981200445821",
            saldoAwal = 100000L,
            saldoTerpakai = 25000L,
            sisaSaldo = 75000L,
            wisataZonaLantai = "Zona Bus Utara",
            wisataEventPass = "Paket Rombongan 45 Seat"
        )
        else -> DataStrukKeluar(
            nomorNota = "ML-20261227-0418",
            nomorTiketAsal = "TK-IN-082491",
            nomorSeriStruk = "SER-00912",
            platNomor = "B 1234 XYZ",
            golonganKendaraan = "Roda 4 (Mobil)",
            idMember = "MBR-7781",
            gateMasuk = "GATE-02",
            gateKeluar = "EXIT-04",
            waktuMasuk = "27/12/2026 06:15",
            waktuKeluar = "27/12/2026 09:20",
            durasi = "3 Jam 5 Menit",
            statusMenginap = "Reguler",
            operator = "Kasir 02",
            shift = "Shift 1",
            tarifDasar = 5000L,
            tarifProgresif = 8000L,
            diskon = 3000L,
            pajakNominal = 1000L,
            denda = 0L,
            statusTransaksi = "LUNAS",
            totalBayar = 10000L,
            metodeBayar = "E-MONEY",
            nomorKartu = "6032981200445821",
            saldoAwal = 150000L,
            saldoTerpakai = 10000L,
            sisaSaldo = 140000L
        )
    }

    fun buatSampleData(
        sektor: SektorOperasional,
        globalOverrides: Map<String, String>
    ): DataStrukKeluar {
        val base = buatSampleData(sektor)
        if (globalOverrides.isEmpty()) return base

        fun parseLongOrNull(key: String): Long? =
            globalOverrides[key]?.filter { it.isDigit() }?.toLongOrNull()

        return base.copy(
            nomorNota = globalOverrides["no_nota"]?.ifBlank { null } ?: base.nomorNota,
            nomorTiketAsal = globalOverrides["ref_tiket_asal"]?.ifBlank { null } ?: base.nomorTiketAsal,
            nomorSeriStruk = globalOverrides["seri_struk"]?.ifBlank { null } ?: base.nomorSeriStruk,
            platNomor = globalOverrides["plat_nomor"]?.ifBlank { null } ?: base.platNomor,
            golonganKendaraan = globalOverrides["golongan_kendaraan"]?.ifBlank { null } ?: base.golonganKendaraan,
            idMember = globalOverrides["member_id"]?.ifBlank { null } ?: base.idMember,
            operator = globalOverrides["operator"]?.ifBlank { null } ?: base.operator,
            shift = globalOverrides["shift"]?.ifBlank { null } ?: base.shift,
            tarifDasar = parseLongOrNull("tarif_dasar") ?: base.tarifDasar,
            tarifProgresif = parseLongOrNull("tarif_progresif") ?: base.tarifProgresif,
            diskon = parseLongOrNull("diskon") ?: base.diskon,
            pajakNominal = parseLongOrNull("pajak_pbjt") ?: base.pajakNominal,
            denda = parseLongOrNull("denda") ?: base.denda,
            totalBayar = parseLongOrNull("total_biaya") ?: base.totalBayar,
            qrisRef = globalOverrides["qris"]?.ifBlank { null } ?: base.qrisRef,
            saldoAwal = parseLongOrNull("saldo_awal") ?: base.saldoAwal,
            saldoTerpakai = parseLongOrNull("saldo_terpakai") ?: base.saldoTerpakai,
            sisaSaldo = parseLongOrNull("sisa_saldo") ?: base.sisaSaldo,
            retailNoStrukBelanja = globalOverrides["retail_no_struk"]?.ifBlank { null } ?: base.retailNoStrukBelanja,
            retailVoucherPoin = globalOverrides["retail_voucher_poin"]?.ifBlank { null } ?: base.retailVoucherPoin,
            rsStatusDarurat = globalOverrides["rs_ambulans_igd"]?.ifBlank { null } ?: base.rsStatusDarurat,
            rsRawatInapInfo = globalOverrides["rs_rawat_inap"]?.ifBlank { null } ?: base.rsRawatInapInfo,
            kampusIdCivitas = globalOverrides["kampus_nim_nip"]?.ifBlank { null } ?: base.kampusIdCivitas,
            kampusStatusCivitas = globalOverrides["kampus_status"]?.ifBlank { null } ?: base.kampusStatusCivitas,
            wisataZonaLantai = globalOverrides["wisata_zona"]?.ifBlank { null } ?: base.wisataZonaLantai,
            wisataEventPass = globalOverrides["wisata_event"]?.ifBlank { null } ?: base.wisataEventPass
        )
    }

    fun formatTeks(
        doc: TemplateStrukDocument,
        data: DataStrukKeluar,
        forcePrivacyMask: Boolean = false
    ): String {
        val cols = jumlahKolom(doc.formatHardware.lebarKertasMm)
        val sepChar = doc.formatHardware.karakterGaris.trim().ifEmpty { "-" }.take(1)
        val showLine = doc.formatHardware.tampilkanGaris.enabled
        val garis = if (showLine && sepChar != " ") sepChar.repeat(cols) else ""
        val bilingual = doc.media.bilingualIdEn.enabled
        val maskValues = forcePrivacyMask || doc.identitas.samarkanIdentitas

        val lines = mutableListOf<String>()

        fun addAligned(text: String, align: PerataanTeksStruk) {
            val rawLines = if (doc.formatHardware.autoWrap.enabled) wrapText(text, cols) else listOf(text)
            for (l in rawLines) {
                lines.add(alignLine(l, cols, align))
            }
        }

        fun addKv(label: String, value: String) {
            val lbl = if (bilingual) bilingualLabel(label) else label
            val cleanVal = value.trim()
            if (cleanVal.isEmpty()) return
            val leftMax = (cols * 0.48).toInt().coerceAtLeast(8)
            val left = lbl.take(leftMax)
            val right = cleanVal
            if (left.length + right.length + 2 <= cols) {
                val space = cols - left.length - right.length
                lines.add(left + " ".repeat(space) + right)
            } else {
                lines.add(left)
                lines.add(alignLine(right, cols, PerataanTeksStruk.RIGHT))
            }
        }

        fun addGarisIf(enabled: Boolean) {
            if (enabled && garis.isNotEmpty()) lines.add(garis)
        }

        val enabledBlocks = doc.urutanBlok.filter { it.switchConfig.enabled }
        val blokTypes = if (enabledBlocks.isEmpty()) TemplateStrukDocument.defaultUrutanBlok() else enabledBlocks

        for (block in blokTypes) {
            when (block.type) {
                BlokStrukType.LOGO -> {
                    if (doc.media.logoUtama.enabled) {
                        addAligned("[${doc.media.logoUtama.effectiveLabel()}]", doc.media.logoAlign)
                    }
                    if (doc.media.logoPemda.enabled) {
                        addAligned("[${doc.media.logoPemda.effectiveLabel()}]", PerataanTeksStruk.CENTER)
                    }
                    if (doc.media.spasiSetelahLogo.enabled) {
                        lines.add("")
                    }
                    addGarisIf(doc.formatHardware.garisSetelahLogo.enabled)
                }

                BlokStrukType.LEGAL -> {
                    if (doc.identitas.badanHukum.enabled) {
                        addAligned(doc.identitas.badanHukum.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                    if (doc.identitas.npwpd.enabled) {
                        addAligned(doc.identitas.npwpd.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                    if (doc.identitas.skPerda.enabled) {
                        addAligned(doc.identitas.skPerda.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                }

                BlokStrukType.TIKET -> {
                    if (doc.identitas.judulHeader.enabled) {
                        addAligned(doc.identitas.judulHeader.effectiveLabel(), doc.identitas.rataJudul)
                    }
                    if (doc.identitas.subHeader.enabled) {
                        addAligned(doc.identitas.subHeader.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                    val lokasiVal = data.namaLokasiOverride?.takeIf { it.isNotBlank() } ?: doc.identitas.namaLokasi.effectiveLabel()
                    if (doc.identitas.namaLokasi.enabled) {
                        addAligned(if (maskValues) maskTeksUmum(lokasiVal) else lokasiVal, doc.identitas.rataLokasi)
                    }
                    if (doc.identitas.subJudulDokumen.enabled) {
                        addAligned(doc.identitas.subJudulDokumen.effectiveLabel(), doc.identitas.rataSubJudul)
                    }
                    val alamatVal = data.alamatOverride?.takeIf { it.isNotBlank() } ?: ""
                    if (doc.identitas.alamat.enabled && alamatVal.isNotBlank()) {
                        addAligned(alamatVal, doc.identitas.rataAlamat)
                    }
                    addGarisIf(doc.formatHardware.garisSetelahLokasi.enabled)

                    if (doc.modulSektor.tiket.enabled) {
                        addKv(doc.modulSektor.tiket.effectiveLabel(), data.nomorNota)
                    }
                    if (doc.modulSektor.refTiketAsal.enabled && data.nomorTiketAsal.isNotBlank()) {
                        addKv(doc.modulSektor.refTiketAsal.effectiveLabel(), data.nomorTiketAsal)
                    }
                    if (doc.modulSektor.seriStruk.enabled && data.nomorSeriStruk.isNotBlank()) {
                        addKv(doc.modulSektor.seriStruk.effectiveLabel(), data.nomorSeriStruk)
                    }
                }

                BlokStrukType.KENDARAAN -> {
                    if (doc.modulSektor.platNomor.enabled) {
                        val platVal = if (maskValues) maskPlat(data.platNomor) else data.platNomor
                        addKv(doc.modulSektor.platNomor.effectiveLabel(), platVal)
                    }
                    if (doc.modulSektor.golonganKendaraan.enabled) {
                        addKv(doc.modulSektor.golonganKendaraan.effectiveLabel(), data.golonganKendaraan)
                    }
                    if (doc.modulSektor.memberId.enabled && data.idMember.isNotBlank()) {
                        val mbr = if (maskValues) maskTeksUmum(data.idMember) else data.idMember
                        addKv(doc.modulSektor.memberId.effectiveLabel(), mbr)
                    }
                }

                BlokStrukType.SEKTOR -> {
                    val m = doc.modulSektor
                    if (m.retailNoStrukBelanja.enabled && data.retailNoStrukBelanja.isNotBlank()) {
                        addKv(m.retailNoStrukBelanja.effectiveLabel(), data.retailNoStrukBelanja)
                    }
                    if (m.retailDiskonMinBelanja.enabled && data.retailMinBelanjaInfo.isNotBlank()) {
                        addKv(m.retailDiskonMinBelanja.effectiveLabel(), data.retailMinBelanjaInfo)
                    }
                    if (m.retailVoucherPoin.enabled && data.retailVoucherPoin.isNotBlank()) {
                        addKv(m.retailVoucherPoin.effectiveLabel(), data.retailVoucherPoin)
                    }
                    if (m.rsAmbulansGratis.enabled && data.rsStatusDarurat.isNotBlank()) {
                        addKv(m.rsAmbulansGratis.effectiveLabel(), data.rsStatusDarurat)
                    }
                    if (m.rsRawatInap.enabled && data.rsRawatInapInfo.isNotBlank()) {
                        addKv(m.rsRawatInap.effectiveLabel(), data.rsRawatInapInfo)
                    }
                    if (m.rsBebasKlakson.enabled) {
                        addAligned(m.rsBebasKlakson.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                    if (m.kampusKtmNip.enabled && data.kampusIdCivitas.isNotBlank()) {
                        val idVal = if (maskValues) maskTeksUmum(data.kampusIdCivitas) else data.kampusIdCivitas
                        addKv(m.kampusKtmNip.effectiveLabel(), idVal)
                    }
                    if (m.kampusKategori.enabled && data.kampusStatusCivitas.isNotBlank()) {
                        addKv(m.kampusKategori.effectiveLabel(), data.kampusStatusCivitas)
                    }
                    if (m.wisataZonaLantai.enabled && data.wisataZonaLantai.isNotBlank()) {
                        addKv(m.wisataZonaLantai.effectiveLabel(), data.wisataZonaLantai)
                    }
                    if (m.wisataEventPass.enabled && data.wisataEventPass.isNotBlank()) {
                        addKv(m.wisataEventPass.effectiveLabel(), data.wisataEventPass)
                    }
                }

                BlokStrukType.GATE -> {
                    if (doc.modulSektor.gateInOut.enabled) {
                        addKv(doc.modulSektor.gateInOut.effectiveLabel(), "${data.gateMasuk} -> ${data.gateKeluar}")
                    }
                }

                BlokStrukType.WAKTU -> {
                    if (doc.modulSektor.waktuMasukKeluar.enabled) {
                        val keluarVal = if (doc.modulSektor.formatJamSajaKeluar.enabled) {
                            data.waktuKeluar.substringAfter(" ", data.waktuKeluar)
                        } else {
                            data.waktuKeluar
                        }
                        addKv(doc.modulSektor.waktuMasukKeluar.effectiveLabel(), "${data.waktuMasuk} - $keluarVal")
                    }
                }

                BlokStrukType.DURASI -> {
                    if (doc.modulSektor.durasi.enabled) {
                        addKv(doc.modulSektor.durasi.effectiveLabel(), data.durasi)
                    }
                    if (doc.modulSektor.menginap.enabled && data.statusMenginap.isNotBlank()) {
                        addKv(doc.modulSektor.menginap.effectiveLabel(), data.statusMenginap)
                    }
                    addGarisIf(doc.formatHardware.garisSetelahDurasi.enabled)
                }

                BlokStrukType.PETUGAS -> {
                    if (doc.modulSektor.operator.enabled) {
                        addKv(doc.modulSektor.operator.effectiveLabel(), data.operator)
                    }
                    if (doc.modulSektor.shift.enabled) {
                        addKv(doc.modulSektor.shift.effectiveLabel(), data.shift)
                    }
                }

                BlokStrukType.TARIF -> {
                    val t = doc.tarifPembayaran
                    if (t.tarifDasar.enabled) {
                        addKv(t.tarifDasar.effectiveLabel(), formatRupiah(data.tarifDasar))
                    }
                    if (t.tarifProgresif.enabled) {
                        addKv(t.tarifProgresif.effectiveLabel(), formatRupiah(data.tarifProgresif))
                    }
                    if (t.diskon.enabled && data.diskon > 0L) {
                        addKv(t.diskon.effectiveLabel(), "-${formatRupiah(data.diskon)}")
                    }
                    if (t.pajakPbjt.enabled && (data.pajakNominal > 0L || t.formatPajak == FormatPajakStruk.PERCENT_ONLY)) {
                        val pajakText = when (t.formatPajak) {
                            FormatPajakStruk.PERCENT_AND_AMOUNT -> "${data.pajakPersen}% (${formatRupiah(data.pajakNominal)})"
                            FormatPajakStruk.AMOUNT_ONLY -> formatRupiah(data.pajakNominal)
                            FormatPajakStruk.PERCENT_ONLY -> "${data.pajakPersen}%"
                        }
                        addKv(t.pajakPbjt.effectiveLabel(), pajakText)
                    }
                    if (t.statusTransaksi.enabled) {
                        addKv(t.statusTransaksi.effectiveLabel(), data.statusTransaksi)
                    }
                }

                BlokStrukType.DENDA -> {
                    val t = doc.tarifPembayaran
                    if (t.dendaHanyaJikaLebihDariNol.enabled && data.denda > 0L) {
                        addKv(t.dendaHanyaJikaLebihDariNol.effectiveLabel(), formatRupiah(data.denda))
                    }
                    if (t.alasanKoreksi.enabled && data.alasanKoreksi.isNotBlank()) {
                        addKv(t.alasanKoreksi.effectiveLabel(), data.alasanKoreksi)
                    }
                    if (t.selisihBayar.enabled && data.selisihBayar != 0L) {
                        addKv(t.selisihBayar.effectiveLabel(), formatRupiah(data.selisihBayar))
                    }
                }

                BlokStrukType.TOTAL -> {
                    val t = doc.tarifPembayaran
                    if (t.posisiBlokBayar == PosisiBlokBayar.BEFORE_TOTAL) {
                        appendPembayaran(doc, data, maskValues, ::addKv)
                    }
                    addGarisIf(doc.formatHardware.garisSebelumTotal.enabled)
                    if (t.totalBiaya.enabled) {
                        addKv(t.totalBiaya.effectiveLabel(), formatRupiah(data.totalBayar))
                    }
                    addGarisIf(doc.formatHardware.garisSetelahTotal.enabled)
                    if (t.posisiBlokBayar == PosisiBlokBayar.AFTER_TOTAL) {
                        appendPembayaran(doc, data, maskValues, ::addKv)
                    }
                }

                BlokStrukType.BAYAR -> {
                    if (doc.tarifPembayaran.posisiBlokBayar == PosisiBlokBayar.BELOW_DISCLAIMER) {
                        // Ditangani setelah disclaimer di blok FOOTER
                    } else if (doc.urutanBlok.none { it.type == BlokStrukType.TOTAL && it.switchConfig.enabled }) {
                        appendPembayaran(doc, data, maskValues, ::addKv)
                    }
                }

                BlokStrukType.FOOTER -> {
                    repeat(doc.formatHardware.spasiAtasFooter.coerceIn(0, 5)) { lines.add("") }
                    val t = doc.tarifPembayaran
                    if (doc.media.qrCode.enabled && doc.media.qrPosisi == "ABOVE_FOOTER") {
                        addAligned("[QR: ${data.nomorNota}]", PerataanTeksStruk.CENTER)
                    }
                    if (t.disclaimer.enabled) {
                        addAligned(t.disclaimer.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                    if (doc.identitas.callCenter.enabled) {
                        addAligned(doc.identitas.callCenter.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                    if (doc.identitas.asuransi.enabled) {
                        addAligned(doc.identitas.asuransi.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                    if (doc.tarifPembayaran.posisiBlokBayar == PosisiBlokBayar.BELOW_DISCLAIMER) {
                        appendPembayaran(doc, data, maskValues, ::addKv)
                    }
                    if (doc.media.qrCode.enabled && doc.media.qrPosisi != "ABOVE_FOOTER") {
                        addAligned("[QR: ${data.nomorNota}]", PerataanTeksStruk.CENTER)
                        if (doc.media.teksBawahQr.enabled) {
                            addAligned(doc.media.teksBawahQr.effectiveLabel(), PerataanTeksStruk.CENTER)
                        }
                    }
                    if (doc.media.barcode1d.enabled) {
                        addAligned("||| ${doc.media.barcode1d.effectiveLabel()}: ${data.nomorNota} |||", PerataanTeksStruk.CENTER)
                    }
                    if (doc.media.capStatus.enabled && (!doc.media.capHanyaNonTunai.enabled || data.isNonTunaiOrLunas)) {
                        addAligned("[ ${doc.media.capStatus.effectiveLabel()} : ${data.statusTransaksi} ]", PerataanTeksStruk.CENTER)
                    }
                    if (t.footer.enabled) {
                        addAligned(t.footer.effectiveLabel(), PerataanTeksStruk.CENTER)
                    }
                    addGarisIf(doc.formatHardware.garisPenutup.enabled)
                }
            }
        }

        return lines.joinToString("\n")
    }

    private fun appendPembayaran(
        doc: TemplateStrukDocument,
        data: DataStrukKeluar,
        maskValues: Boolean,
        addKv: (String, String) -> Unit
    ) {
        val t = doc.tarifPembayaran
        val metodeUpper = data.metodeBayar.uppercase(localeId)
        when {
            metodeUpper.contains("TUNAI") && t.tunai.enabled -> {
                addKv(t.tunai.effectiveLabel(), formatRupiah(data.uangDiterima ?: data.totalBayar))
                if (data.kembalian != null) addKv("Kembali", formatRupiah(data.kembalian))
            }
            metodeUpper.contains("QRIS") && t.qris.enabled -> {
                addKv(t.qris.effectiveLabel(), data.qrisRef.ifBlank { "LUNAS" })
            }
            else -> {
                if (t.uangElektronik.enabled) {
                    addKv(t.uangElektronik.effectiveLabel(), data.metodeBayar)
                }
                if (data.nomorKartu.isNotBlank()) {
                    val kartu = if (t.maskingNomorKartu.enabled || maskValues) maskKartu(data.nomorKartu) else data.nomorKartu
                    addKv("Kartu", kartu)
                }
                if (t.saldoAwal.enabled && data.saldoAwal != null) {
                    addKv(t.saldoAwal.effectiveLabel(), formatRupiah(data.saldoAwal))
                }
                if (t.saldoTerpakai.enabled && data.saldoTerpakai != null) {
                    addKv(t.saldoTerpakai.effectiveLabel(), formatRupiah(data.saldoTerpakai))
                }
                if (t.sisaSaldo.enabled && data.sisaSaldo != null) {
                    addKv(t.sisaSaldo.effectiveLabel(), formatRupiah(data.sisaSaldo))
                }
            }
        }
    }

    private fun bilingualLabel(label: String): String {
        val lower = label.lowercase(localeId)
        return when {
            lower.contains("plat") || lower.contains("polisi") -> "$label / Plate"
            lower.contains("golongan") -> "$label / Class"
            lower.contains("durasi") -> "$label / Dur"
            lower.contains("tarif") -> "$label / Fee"
            lower.contains("total") -> "$label / Total"
            lower.contains("status") -> "$label / Status"
            else -> label
        }
    }

    private fun wrapText(text: String, width: Int): List<String> {
        if (text.length <= width) return listOf(text)
        val result = mutableListOf<String>()
        val words = text.split(" ")
        var current = StringBuilder()
        for (word in words) {
            if (current.isEmpty()) {
                current.append(word.take(width))
            } else if (current.length + 1 + word.length <= width) {
                current.append(" ").append(word)
            } else {
                result.add(current.toString())
                current = StringBuilder(word.take(width))
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    private fun alignLine(line: String, width: Int, align: PerataanTeksStruk): String {
        val trimmed = line.take(width)
        val pad = (width - trimmed.length).coerceAtLeast(0)
        return when (align) {
            PerataanTeksStruk.LEFT -> trimmed
            PerataanTeksStruk.RIGHT -> " ".repeat(pad) + trimmed
            PerataanTeksStruk.CENTER -> {
                val leftPad = pad / 2
                val rightPad = pad - leftPad
                " ".repeat(leftPad) + trimmed + " ".repeat(rightPad)
            }
        }
    }
}
