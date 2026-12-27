package id.eparkir.rayns.template

enum class TemplateStrukKeluar(
    val kode: String,
    val labelTampilan: String,
    val judulDefault: String = "",
    val labelLokasiDefault: String = "",
    val footerDefault: String = "",
    val kodeGateDefault: String = "",
    val labelTiketDefault: String = "ID Tiket",
    val prefixTiketDefault: String = "TKT-",
    val modeTiketDefault: String = "ALFANUMERIK",
    val ringkas: Boolean = false,
    val tampilkanDenda: Boolean = false,
    val sektorDefault: SektorOperasional = SektorOperasional.MALL_HIBURAN,
    val pajakDefaultAktif: Boolean = false,
    val lebarKertasDefaultMm: Int = 58
) {
    STANDAR_POS(
        kode = "STANDAR_POS",
        labelTampilan = "Standar POS",
        judulDefault = "STRUK PARKIR KELUAR",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Terima kasih atas kunjungan Anda",
        kodeGateDefault = "GATE-01",
        labelTiketDefault = "Tiket",
        prefixTiketDefault = "POS-",
        sektorDefault = SektorOperasional.RUKO_KOMERSIAL
    ),
    MALL_MODE_1(
        kode = "MALL_MODE_1",
        labelTampilan = "Mall 1 (In/Out & Saldo)",
        judulDefault = "METROPOLITAN MALL",
        labelLokasiDefault = "Nama Mall",
        footerDefault = "TERIMA KASIH\nBiaya Parkir sudah termasuk PBJT Parkir",
        kodeGateDefault = "GATE-MALL-1",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "ML1-",
        sektorDefault = SektorOperasional.MALL_HIBURAN,
        pajakDefaultAktif = true,
        lebarKertasDefaultMm = 80
    ),
    MALL_MODE_2(
        kode = "MALL_MODE_2",
        labelTampilan = "Mall 2 (Nota & Sisa Saldo)",
        judulDefault = "AREA PARKIR MALL",
        labelLokasiDefault = "Nama Mall",
        footerDefault = "Selamat Jalan\nTerima Kasih atas Kunjungan anda",
        kodeGateDefault = "GATE-MALL-2",
        labelTiketDefault = "No. Nota",
        prefixTiketDefault = "NT-",
        sektorDefault = SektorOperasional.MALL_HIBURAN,
        pajakDefaultAktif = true,
        lebarKertasDefaultMm = 80
    ),
    MALL_MODE_3(
        kode = "MALL_MODE_3",
        labelTampilan = "Mall 3 (Sewa, Pajak & Total)",
        judulDefault = "PUSAT PERBELANJAAN MALL",
        labelLokasiDefault = "Nama Mall",
        footerDefault = "BIAYA PARKIR DI ATAS SUDAH TERMASUK PAJAK PARKIR",
        kodeGateDefault = "GATE-MALL-3",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "ML3-",
        sektorDefault = SektorOperasional.MALL_HIBURAN,
        pajakDefaultAktif = true,
        lebarKertasDefaultMm = 80
    ),
    MALL_MODE_4(
        kode = "MALL_MODE_4",
        labelTampilan = "Mall 4 (Ticket, Pos & Card)",
        judulDefault = "GATE PARKIR MALL",
        labelLokasiDefault = "Nama Mall",
        footerDefault = "Terima kasih atas kunjungan Anda",
        kodeGateDefault = "POS-MALL-4",
        labelTiketDefault = "Ticket No",
        prefixTiketDefault = "TKT-",
        sektorDefault = SektorOperasional.MALL_HIBURAN
    ),
    RUKO_MODE_1(
        kode = "RUKO_MODE_1",
        labelTampilan = "Ruko 1 (In/Out & Saldo)",
        judulDefault = "STRUK PARKIR RUKO",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "TARIF SUDAH TERMASUK PAJAK PARKIR\nTERIMA KASIH",
        kodeGateDefault = "GATE-RUKO-1",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "RK1-",
        sektorDefault = SektorOperasional.RUKO_KOMERSIAL,
        pajakDefaultAktif = true
    ),
    RUKO_MODE_2(
        kode = "RUKO_MODE_2",
        labelTampilan = "Ruko 2 (Tiket, Nopol & Tarif)",
        judulDefault = "STRUK PARKIR RUKO",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "Terimakasih atas kunjungan Anda",
        kodeGateDefault = "GATE-RUKO-2",
        labelTiketDefault = "Tiket",
        prefixTiketDefault = "RK2-",
        sektorDefault = SektorOperasional.RUKO_KOMERSIAL
    ),
    RUKO_MODE_3(
        kode = "RUKO_MODE_3",
        labelTampilan = "Ruko 3 (Gate IN/OUT & Biaya)",
        judulDefault = "STRUK BAYAR PARKIR",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "TERIMA KASIH",
        kodeGateDefault = "GATE-RUKO-3",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "RK3-",
        sektorDefault = SektorOperasional.RUKO_KOMERSIAL
    ),
    RUKO_MODE_4(
        kode = "RUKO_MODE_4",
        labelTampilan = "Ruko 4 (Nota, Gerbang & Petugas)",
        judulDefault = "STRUK PARKIR RUKO",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "TERIMA KASIH ATAS KUNJUNGAN ANDA",
        kodeGateDefault = "GERBANG-RUKO",
        labelTiketDefault = "Nota",
        prefixTiketDefault = "NR-",
        sektorDefault = SektorOperasional.RUKO_KOMERSIAL
    ),
    RUKO_MODE_5(
        kode = "RUKO_MODE_5",
        labelTampilan = "Ruko 5 (Bukti Bayar & Kartu)",
        judulDefault = "BUKTI PEMBAYARAN PARKIR",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "Terima Kasih atas Kunjungan Anda",
        kodeGateDefault = "GATE-RUKO-5",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "RK5-",
        sektorDefault = SektorOperasional.RUKO_KOMERSIAL
    ),
    GEDUNG_MODE_1(
        kode = "GEDUNG_MODE_1",
        labelTampilan = "Gedung 1 (Bukti Bayar & Saldo)",
        judulDefault = "BUKTI PEMBAYARAN",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Terima Kasih Atas Kunjungan Anda\nSimpan Struk Sebagai Bukti Sah",
        kodeGateDefault = "GATE-GDG-1",
        labelTiketDefault = "No. Transaksi",
        prefixTiketDefault = "TRX-",
        sektorDefault = SektorOperasional.GEDUNG_KANTOR
    ),
    GEDUNG_MODE_2(
        kode = "GEDUNG_MODE_2",
        labelTampilan = "Gedung 2 (Resi, Pos & Prepaid Card)",
        judulDefault = "SECURE PARKING",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Sudah Termasuk Pajak Parkir Daerah\nKarcis/Struk ini bukan bukti asuransi\nKehilangan barang tanggung jawab pemilik kendaraan",
        kodeGateDefault = "POS-OUT-01",
        labelTiketDefault = "No. Resi",
        prefixTiketDefault = "RS-",
        sektorDefault = SektorOperasional.GEDUNG_KANTOR,
        pajakDefaultAktif = true,
        lebarKertasDefaultMm = 80
    ),
    GEDUNG_MODE_3(
        kode = "GEDUNG_MODE_3",
        labelTampilan = "Gedung 3 (ID Tiket, Gate & Lunas)",
        judulDefault = "BUKTI PEMBAYARAN PARKIR",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Terima kasih atas kunjungan Anda",
        kodeGateDefault = "GATE-GDG-3",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "GDG-",
        sektorDefault = SektorOperasional.GEDUNG_KANTOR
    ),
    GEDUNG_MODE_4(
        kode = "GEDUNG_MODE_4",
        labelTampilan = "Gedung 4 (No. Transaksi & Kartu)",
        judulDefault = "BUKTI PARKIR KENDARAAN",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Terima Kasih Atas Kunjungan Anda",
        kodeGateDefault = "GATE-GDG-4",
        labelTiketDefault = "No. Transaksi",
        prefixTiketDefault = "TRX-",
        sektorDefault = SektorOperasional.GEDUNG_KANTOR
    ),
    BANK_KCP(
        kode = "BANK_KCP",
        labelTampilan = "Bank / KCP",
        judulDefault = "BUKTI PARKIR KCP",
        labelLokasiDefault = "Cabang",
        footerDefault = "Harap simpan bukti transaksi ini",
        kodeGateDefault = "GATE-KCP",
        labelTiketDefault = "Tiket",
        prefixTiketDefault = "KCP-",
        sektorDefault = SektorOperasional.BANK_KCP
    ),
    UNIVERSITAS(
        kode = "UNIVERSITAS",
        labelTampilan = "Universitas",
        judulDefault = "BUKTI PARKIR KAMPUS",
        labelLokasiDefault = "Kampus",
        footerDefault = "Utamakan keselamatan berkendara",
        kodeGateDefault = "GATE-KAMPUS",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "KMP-",
        sektorDefault = SektorOperasional.UNIVERSITAS
    ),
    RUMAH_MAKAN(
        kode = "RUMAH_MAKAN",
        labelTampilan = "Rumah Makan",
        judulDefault = "STRUK PARKIR",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Terima kasih • Hati-hati di jalan",
        kodeGateDefault = "GATE-RM",
        labelTiketDefault = "Tiket",
        prefixTiketDefault = "RM-",
        ringkas = true,
        sektorDefault = SektorOperasional.MINIMARKET_RETAIL
    ),
    TOKO_MAINAN(
        kode = "TOKO_MAINAN",
        labelTampilan = "Toko Mainan",
        judulDefault = "STRUK PARKIR",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Terima kasih atas kunjungan Anda",
        kodeGateDefault = "GATE-TOKO",
        labelTiketDefault = "Tiket",
        prefixTiketDefault = "TKM-",
        ringkas = true,
        sektorDefault = SektorOperasional.MINIMARKET_RETAIL
    ),
    MALL_KOMERSIAL(
        kode = "MALL_KOMERSIAL",
        labelTampilan = "Mall",
        judulDefault = "BUKTI PEMBAYARAN PARKIR",
        labelLokasiDefault = "Mall",
        footerDefault = "Biaya sudah termasuk pajak parkir",
        kodeGateDefault = "GATE-MALL",
        labelTiketDefault = "No. Tiket",
        prefixTiketDefault = "ML-",
        ringkas = true,
        sektorDefault = SektorOperasional.MALL_HIBURAN,
        pajakDefaultAktif = true
    ),
    GEDUNG_PERKANTORAN(
        kode = "GEDUNG_PERKANTORAN",
        labelTampilan = "Gedung Perkantoran",
        judulDefault = "STRUK PARKIR GEDUNG",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Terima kasih • Selamat jalan",
        kodeGateDefault = "GATE-OFFICE",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "OFC-",
        sektorDefault = SektorOperasional.GEDUNG_KANTOR
    ),
    PASAR_RAKYAT(
        kode = "PASAR_RAKYAT",
        labelTampilan = "Pasar",
        judulDefault = "STRUK PARKIR",
        labelLokasiDefault = "Area",
        footerDefault = "Tarif sudah termasuk pajak • Terima kasih",
        kodeGateDefault = "GATE-PASAR",
        labelTiketDefault = "Tiket",
        prefixTiketDefault = "PSR-",
        modeTiketDefault = "ANGKA",
        sektorDefault = SektorOperasional.PASAR_MODERN,
        pajakDefaultAktif = true
    ),
    RINGKAS_KASIR(
        kode = "RINGKAS_KASIR",
        labelTampilan = "Ringkas Kasir",
        judulDefault = "STRUK KELUAR",
        labelLokasiDefault = "Pos",
        footerDefault = "Terima kasih",
        kodeGateDefault = "POS-01",
        labelTiketDefault = "Tiket",
        prefixTiketDefault = "KSR-",
        modeTiketDefault = "ANGKA",
        ringkas = true,
        sektorDefault = SektorOperasional.RUKO_KOMERSIAL
    ),
    RUMAH_SAKIT_KLINIK(
        kode = "RUMAH_SAKIT_KLINIK",
        labelTampilan = "Rumah Sakit / Klinik",
        judulDefault = "BUKTI PARKIR RS / KLINIK",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Semoga lekas sembuh • Hati-hati di jalan",
        kodeGateDefault = "GATE-RS",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "RSK-",
        sektorDefault = SektorOperasional.RUMAH_SAKIT
    ),
    KAMPUS_SEKOLAH(
        kode = "KAMPUS_SEKOLAH",
        labelTampilan = "Kampus / Sekolah",
        judulDefault = "BUKTI PARKIR SEKOLAH",
        labelLokasiDefault = "Sekolah",
        footerDefault = "Tertib berlalu lintas di area sekolah",
        kodeGateDefault = "GATE-SKL",
        labelTiketDefault = "ID Tiket",
        prefixTiketDefault = "SKL-",
        sektorDefault = SektorOperasional.UNIVERSITAS
    ),
    KOREKSI_DENDA_TIKET(
        kode = "KOREKSI_DENDA_TIKET",
        labelTampilan = "Koreksi / Denda Tiket",
        judulDefault = "STRUK KELUAR & KOREKSI",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Periksa kembali struk sebelum meninggalkan gate",
        kodeGateDefault = "GATE-KOREKSI",
        labelTiketDefault = "Tiket",
        prefixTiketDefault = "KRS-",
        tampilkanDenda = true,
        sektorDefault = SektorOperasional.MALL_HIBURAN
    );

    fun normalizedPrefix(): String = prefixTiketDefault.trim().ifBlank { "TKT-" }

    companion object {
        fun fromKodeOrNull(kode: String?): TemplateStrukKeluar? {
            val clean = kode?.trim().orEmpty()
            if (clean.isEmpty()) return null
            return entries.firstOrNull { it.kode.equals(clean, ignoreCase = true) }
        }

        fun fromKode(kode: String?): TemplateStrukKeluar =
            fromKodeOrNull(kode) ?: STANDAR_POS

        fun entriesBySektor(sektor: SektorOperasional): List<TemplateStrukKeluar> =
            entries.filter { it.sektorDefault == sektor }
    }
}
