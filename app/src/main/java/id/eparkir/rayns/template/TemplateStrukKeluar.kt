package id.eparkir.rayns.template

enum class TemplateStrukKeluar(
    val kode: String,
    val labelTampilan: String,
    val judulDefault: String = "",
    val labelLokasiDefault: String = "",
    val footerDefault: String = "",
    val ringkas: Boolean = false,
    val tampilkanDenda: Boolean = false
) {
    STANDAR_POS(
        kode = "STANDAR_POS",
        labelTampilan = "Standar POS",
        judulDefault = "STRUK PARKIR KELUAR",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Terima kasih atas kunjungan Anda"
    ),

    // --- 4 TEMPLATE MALL ---
    MALL_MODE_1(
        kode = "MALL_MODE_1",
        labelTampilan = "Mall 1 (In/Out & Saldo)",
        judulDefault = "METROPOLITAN MALL",
        labelLokasiDefault = "Nama Mall",
        footerDefault = "TERIMA KASIH\nBiaya Parkir sudah termasuk PBJT Parkir"
    ),
    MALL_MODE_2(
        kode = "MALL_MODE_2",
        labelTampilan = "Mall 2 (Nota & Sisa Saldo)",
        judulDefault = "AREA PARKIR MALL",
        labelLokasiDefault = "Nama Mall",
        footerDefault = "Selamat Jalan\nTerima Kasih atas Kunjungan anda"
    ),
    MALL_MODE_3(
        kode = "MALL_MODE_3",
        labelTampilan = "Mall 3 (Sewa, Pajak & Total)",
        judulDefault = "PUSAT PERBELANJAAN MALL",
        labelLokasiDefault = "Nama Mall",
        footerDefault = "BIAYA PARKIR DI ATAS SUDAH TERMASUK PAJAK PARKIR"
    ),
    MALL_MODE_4(
        kode = "MALL_MODE_4",
        labelTampilan = "Mall 4 (Ticket, Pos & Card)",
        judulDefault = "GATE PARKIR MALL",
        labelLokasiDefault = "Nama Mall",
        footerDefault = "Terima kasih atas kunjungan Anda"
    ),

    // --- 5 TEMPLATE RUKO ---
    RUKO_MODE_1(
        kode = "RUKO_MODE_1",
        labelTampilan = "Ruko 1 (In/Out & Saldo)",
        judulDefault = "STRUK PARKIR RUKO",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "TARIF SUDAH TERMASUK PAJAK PARKIR\nTERIMA KASIH"
    ),
    RUKO_MODE_2(
        kode = "RUKO_MODE_2",
        labelTampilan = "Ruko 2 (Tiket, Nopol & Tarif)",
        judulDefault = "STRUK PARKIR RUKO",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "Terimakasih atas kunjungan Anda"
    ),
    RUKO_MODE_3(
        kode = "RUKO_MODE_3",
        labelTampilan = "Ruko 3 (Gate IN/OUT & Biaya)",
        judulDefault = "STRUK BAYAR PARKIR",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "TERIMA KASIH"
    ),
    RUKO_MODE_4(
        kode = "RUKO_MODE_4",
        labelTampilan = "Ruko 4 (Nota, Gerbang & Petugas)",
        judulDefault = "STRUK PARKIR RUKO",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "TERIMA KASIH ATAS KUNJUNGAN ANDA"
    ),
    RUKO_MODE_5(
        kode = "RUKO_MODE_5",
        labelTampilan = "Ruko 5 (Bukti Bayar & Kartu)",
        judulDefault = "BUKTI PEMBAYARAN PARKIR",
        labelLokasiDefault = "Nama Ruko",
        footerDefault = "Terima Kasih atas Kunjungan Anda"
    ),

    // --- 4 TEMPLATE GEDUNG PERKANTORAN ---
    GEDUNG_MODE_1(
        kode = "GEDUNG_MODE_1",
        labelTampilan = "Gedung 1 (Bukti Bayar & Saldo)",
        judulDefault = "BUKTI PEMBAYARAN",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Terima Kasih Atas Kunjungan Anda\nSimpan Struk Sebagai Bukti Sah"
    ),
    GEDUNG_MODE_2(
        kode = "GEDUNG_MODE_2",
        labelTampilan = "Gedung 2 (Resi, Pos & Prepaid Card)",
        judulDefault = "SECURE PARKING",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Sudah Termasuk Pajak Parkir Daerah\nKarcis/Struk ini bukan bukti asuransi\nKehilangan barang tanggung jawab pemilik kendaraan"
    ),
    GEDUNG_MODE_3(
        kode = "GEDUNG_MODE_3",
        labelTampilan = "Gedung 3 (ID Tiket, Gate & Lunas)",
        judulDefault = "BUKTI PEMBAYARAN PARKIR",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Terima kasih atas kunjungan Anda"
    ),
    GEDUNG_MODE_4(
        kode = "GEDUNG_MODE_4",
        labelTampilan = "Gedung 4 (No. Transaksi & Kartu)",
        judulDefault = "BUKTI PARKIR KENDARAAN",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Terima Kasih Atas Kunjungan Anda"
    ),

    // --- TEMPLATE BAWAAN LAINNYA ---
    BANK_KCP(
        kode = "BANK_KCP",
        labelTampilan = "Bank / KCP",
        judulDefault = "BUKTI PARKIR KCP",
        labelLokasiDefault = "Cabang",
        footerDefault = "Harap simpan bukti transaksi ini"
    ),
    UNIVERSITAS(
        kode = "UNIVERSITAS",
        labelTampilan = "Universitas",
        judulDefault = "BUKTI PARKIR KAMPUS",
        labelLokasiDefault = "Kampus",
        footerDefault = "Utamakan keselamatan berkendara"
    ),
    RUMAH_MAKAN(
        kode = "RUMAH_MAKAN",
        labelTampilan = "Rumah Makan",
        judulDefault = "STRUK PARKIR",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Terima kasih • Hati-hati di jalan",
        ringkas = true
    ),
    TOKO_MAINAN(
        kode = "TOKO_MAINAN",
        labelTampilan = "Toko Mainan",
        judulDefault = "STRUK PARKIR",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Terima kasih atas kunjungan Anda",
        ringkas = true
    ),
    MALL_KOMERSIAL(
        kode = "MALL_KOMERSIAL",
        labelTampilan = "Mall",
        judulDefault = "BUKTI PEMBAYARAN PARKIR",
        labelLokasiDefault = "Mall",
        footerDefault = "Biaya sudah termasuk pajak parkir",
        ringkas = true
    ),
    GEDUNG_PERKANTORAN(
        kode = "GEDUNG_PERKANTORAN",
        labelTampilan = "Gedung Perkantoran",
        judulDefault = "STRUK PARKIR GEDUNG",
        labelLokasiDefault = "Nama Gedung",
        footerDefault = "Terima kasih • Selamat jalan"
    ),
    PASAR_RAKYAT(
        kode = "PASAR_RAKYAT",
        labelTampilan = "Pasar",
        judulDefault = "STRUK PARKIR",
        labelLokasiDefault = "Area",
        footerDefault = "Tarif sudah termasuk pajak • Terima kasih"
    ),
    RINGKAS_KASIR(
        kode = "RINGKAS_KASIR",
        labelTampilan = "Ringkas Kasir",
        judulDefault = "STRUK KELUAR",
        labelLokasiDefault = "Pos",
        footerDefault = "Terima kasih",
        ringkas = true
    ),
    RUMAH_SAKIT_KLINIK(
        kode = "RUMAH_SAKIT_KLINIK",
        labelTampilan = "Rumah Sakit / Klinik",
        judulDefault = "BUKTI PARKIR RS / KLINIK",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Semoga lekas sembuh • Hati-hati di jalan"
    ),
    KAMPUS_SEKOLAH(
        kode = "KAMPUS_SEKOLAH",
        labelTampilan = "Kampus / Sekolah",
        judulDefault = "BUKTI PARKIR SEKOLAH",
        labelLokasiDefault = "Sekolah",
        footerDefault = "Tertib berlalu lintas di area sekolah"
    ),
    KOREKSI_DENDA_TIKET(
        kode = "KOREKSI_DENDA_TIKET",
        labelTampilan = "Koreksi / Denda Tiket",
        judulDefault = "STRUK KELUAR & KOREKSI",
        labelLokasiDefault = "Lokasi",
        footerDefault = "Periksa kembali struk sebelum meninggalkan gate",
        tampilkanDenda = true
    );

    companion object {
        fun fromKode(kode: String?): TemplateStrukKeluar {
            return entries.firstOrNull { it.kode.equals(kode, ignoreCase = true) } ?: STANDAR_POS
        }
    }
}
