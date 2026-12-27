package id.eparkir.rayns.template

import org.json.JSONObject

enum class KategoriFieldStruk(val kode: String, val label: String) {
    IDENTITAS("IDENTITAS", "Identitas & Legalitas"),
    MEDIA("MEDIA", "Logo, QR & Media"),
    HARDWARE("HARDWARE", "Format & Hardware"),
    TIKET_KENDARAAN("TIKET_KENDARAAN", "Tiket & Kendaraan"),
    SEKTOR("SEKTOR", "Modul Sektor"),
    TARIF_BAYAR("TARIF_BAYAR", "Tarif, Pajak & Bayar")
}

data class DefinisiFieldGlobal(
    val key: String,
    val kategori: KategoriFieldStruk,
    val blokDefault: BlokStrukType,
    val labelDefaultId: String,
    val labelDefaultEn: String,
    val aktifDefault: Boolean,
    val sensitifMask: Boolean = false,
    val sampleValueDefault: String = ""
)

object TemplateFieldCatalog {

    val allFields: List<DefinisiFieldGlobal> = listOf(
        // Identitas & Legalitas
        DefinisiFieldGlobal("badan_hukum", KategoriFieldStruk.IDENTITAS, BlokStrukType.LEGAL, "PT. PARKIR NUSANTARA", "PARKING OPERATOR", true, false, "PT. Parkir Nusantara"),
        DefinisiFieldGlobal("npwpd", KategoriFieldStruk.IDENTITAS, BlokStrukType.LEGAL, "NPWPD / PBJT", "TAX ID / PBJT", false, true, "P.2.0981234.01.09"),
        DefinisiFieldGlobal("sk_perda", KategoriFieldStruk.IDENTITAS, BlokStrukType.LEGAL, "SK / Perda Retribusi", "PERDA / PERMIT", false, false, "Perda No. 1/2024"),
        DefinisiFieldGlobal("judul_header", KategoriFieldStruk.IDENTITAS, BlokStrukType.TIKET, "STRUK PARKIR KELUAR", "EXIT PARKING RECEIPT", true, false, "STRUK PARKIR KELUAR"),
        DefinisiFieldGlobal("sub_header", KategoriFieldStruk.IDENTITAS, BlokStrukType.TIKET, "AREA PARKIR", "PARKING AREA", true, false, "AREA PARKIR"),
        DefinisiFieldGlobal("nama_lokasi", KategoriFieldStruk.IDENTITAS, BlokStrukType.TIKET, "Lokasi Parkir", "Location", true, false, "Mall Central Barat"),
        DefinisiFieldGlobal("sub_judul_dokumen", KategoriFieldStruk.IDENTITAS, BlokStrukType.TIKET, "BUKTI PEMBAYARAN PARKIR", "PAYMENT RECEIPT", true, false, "BUKTI PEMBAYARAN PARKIR"),
        DefinisiFieldGlobal("alamat", KategoriFieldStruk.IDENTITAS, BlokStrukType.TIKET, "Alamat Lokasi", "Address", true, false, "Jl. Daan Mogot No. 88, Jakarta Barat"),
        DefinisiFieldGlobal("call_center", KategoriFieldStruk.IDENTITAS, BlokStrukType.FOOTER, "Call Center / WA", "Call Center", false, false, "021-5550199"),
        DefinisiFieldGlobal("asuransi", KategoriFieldStruk.IDENTITAS, BlokStrukType.FOOTER, "Info Asuransi", "Insurance Info", false, false, "Karcis bukan bukti asuransi"),

        // Media & Visual
        DefinisiFieldGlobal("logo_utama", KategoriFieldStruk.MEDIA, BlokStrukType.LOGO, "LOGO UTAMA", "MAIN LOGO", true, false, "[LOGO]"),
        DefinisiFieldGlobal("logo_pemda", KategoriFieldStruk.MEDIA, BlokStrukType.LOGO, "DISHUB / PEMDA", "AUTHORITY LOGO", false, false, "[DISHUB]"),
        DefinisiFieldGlobal("qr_code", KategoriFieldStruk.MEDIA, BlokStrukType.FOOTER, "SCAN VALIDASI", "QR VALIDATION", false, false, "QR-20261227-001"),
        DefinisiFieldGlobal("barcode_1d", KategoriFieldStruk.MEDIA, BlokStrukType.FOOTER, "BARCODE TIKET", "TICKET BARCODE", false, false, "8991234567890"),
        DefinisiFieldGlobal("cap_status", KategoriFieldStruk.MEDIA, BlokStrukType.FOOTER, "STATUS PEMBAYARAN", "PAYMENT STAMP", false, false, "LUNAS"),
        DefinisiFieldGlobal("bilingual_id_en", KategoriFieldStruk.MEDIA, BlokStrukType.TIKET, "ID / EN", "ID / EN", false, false, "ON"),

        // Tiket, Kendaraan & Gate
        DefinisiFieldGlobal("no_nota", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.TIKET, "No. Nota / Tiket", "Ticket / Ref No", true, false, "ML-20261227-0418"),
        DefinisiFieldGlobal("ref_tiket_asal", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.TIKET, "Ref. Tiket Masuk", "Entry Ref", false, false, "TK-IN-082491"),
        DefinisiFieldGlobal("seri_struk", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.TIKET, "No. Seri Struk", "Serial No", false, false, "SER-00912"),
        DefinisiFieldGlobal("plat_nomor", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.KENDARAAN, "No. Polisi", "License Plate", true, true, "B 1234 XYZ"),
        DefinisiFieldGlobal("golongan_kendaraan", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.KENDARAAN, "Golongan", "Vehicle Class", true, false, "Roda 4 (Mobil)"),
        DefinisiFieldGlobal("member_id", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.KENDARAAN, "ID Member", "Member ID", false, true, "MBR-7781"),
        DefinisiFieldGlobal("gate_in_out", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.GATE, "Gate In / Out", "Gate In / Out", true, false, "GATE-02 -> EXIT-04"),
        DefinisiFieldGlobal("waktu_masuk_keluar", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.WAKTU, "Masuk / Keluar", "In / Out Time", true, false, "27/12/2026 06:15 - 09:20"),
        DefinisiFieldGlobal("durasi", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.DURASI, "Durasi Parkir", "Duration", true, false, "3 Jam 5 Menit"),
        DefinisiFieldGlobal("operator", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.PETUGAS, "Kasir / Petugas", "Cashier", true, false, "Kasir 02"),
        DefinisiFieldGlobal("shift", KategoriFieldStruk.TIKET_KENDARAAN, BlokStrukType.PETUGAS, "Shift Kerja", "Shift", true, false, "Shift 1"),

        // Modul Sektor Global
        DefinisiFieldGlobal("retail_no_struk", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "No. Struk Belanja", "Receipt No", false, false, "INV-882104"),
        DefinisiFieldGlobal("retail_potongan", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "Potongan Belanja", "Spend Discount", false, false, "Gratis 1 Jam"),
        DefinisiFieldGlobal("retail_voucher_poin", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "Voucher / Poin", "Voucher / Points", false, false, "STAMP-12"),
        DefinisiFieldGlobal("rs_ambulans_igd", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "Ambulans / IGD", "Ambulance / ER", false, false, "Area Drop-Off IGD"),
        DefinisiFieldGlobal("rs_rawat_inap", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "Pasien Rawat Inap", "Inpatient", false, false, "Rawat Inap"),
        DefinisiFieldGlobal("rs_area_tenang", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "Area Tenang RS", "Quiet Zone", false, false, "Dilarang membunyikan klakson"),
        DefinisiFieldGlobal("kampus_nim_nip", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "NIM / NIP Civitas", "Campus ID", false, true, "2023081044"),
        DefinisiFieldGlobal("kampus_status", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "Status Civitas", "Campus Role", false, false, "Mahasiswa Aktif"),
        DefinisiFieldGlobal("wisata_zona", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "Zona / Lantai", "Zone / Floor", false, false, "Zona Bus Utara"),
        DefinisiFieldGlobal("wisata_event", KategoriFieldStruk.SEKTOR, BlokStrukType.SEKTOR, "Tiket Wisata / Event", "Event Pass", false, false, "Rombongan 45 Seat"),

        // Tarif, Pajak & Pembayaran
        DefinisiFieldGlobal("tarif_dasar", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.TARIF, "Tarif Dasar", "Base Fee", true, false, "Rp 5.000"),
        DefinisiFieldGlobal("tarif_progresif", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.TARIF, "Progresif", "Progressive", true, false, "Rp 8.000"),
        DefinisiFieldGlobal("diskon", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.TARIF, "Diskon / Voucher", "Discount", false, false, "Rp 3.000"),
        DefinisiFieldGlobal("pajak_pbjt", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.TARIF, "PBJT Parkir 10%", "PBJT Tax 10%", false, false, "Rp 1.000"),
        DefinisiFieldGlobal("denda", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.DENDA, "Denda Tiket Hilang", "Lost Ticket Fee", true, false, "Rp 0"),
        DefinisiFieldGlobal("total_biaya", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.TOTAL, "TOTAL", "TOTAL", true, false, "Rp 10.000"),
        DefinisiFieldGlobal("tunai", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.BAYAR, "TUNAI", "CASH", true, false, "Rp 10.000"),
        DefinisiFieldGlobal("qris", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.BAYAR, "QRIS", "QRIS", true, false, "RRN-9928172"),
        DefinisiFieldGlobal("uang_elektronik", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.BAYAR, "UANG ELEKTRONIK", "E-MONEY", true, false, "E-MONEY"),
        DefinisiFieldGlobal("saldo_awal", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.BAYAR, "Saldo Awal", "Opening Bal", true, false, "Rp 150.000"),
        DefinisiFieldGlobal("saldo_terpakai", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.BAYAR, "Terpakai", "Used", true, false, "Rp 10.000"),
        DefinisiFieldGlobal("sisa_saldo", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.BAYAR, "Sisa Saldo", "Remaining Bal", true, false, "Rp 140.000"),
        DefinisiFieldGlobal("disclaimer", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.FOOTER, "Simpan struk sebagai bukti keluar", "Keep receipt as exit proof", true, false, "Simpan struk sebagai bukti keluar"),
        DefinisiFieldGlobal("footer", KategoriFieldStruk.TARIF_BAYAR, BlokStrukType.FOOTER, "Terima kasih atas kunjungan Anda", "Thank you for visiting", true, false, "Terima kasih atas kunjungan Anda")
    )

    private val byKeyMap: Map<String, DefinisiFieldGlobal> = allFields.associateBy { it.key }

    fun find(key: String): DefinisiFieldGlobal? = byKeyMap[key]

    fun defaultSampleMap(): MutableMap<String, String> =
        allFields.associate { it.key to it.sampleValueDefault }.toMutableMap()

    fun sampleMapToJson(values: Map<String, String>): String {
        val obj = JSONObject()
        values.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    fun sampleMapFromJson(raw: String?): MutableMap<String, String> {
        val map = defaultSampleMap()
        if (raw.isNullOrBlank()) return map
        return try {
            val obj = JSONObject(raw)
            obj.keys().forEach { key ->
                if (byKeyMap.containsKey(key)) {
                    map[key] = obj.optString(key, map[key].orEmpty())
                }
            }
            map
        } catch (_: Exception) {
            map
        }
    }
}
