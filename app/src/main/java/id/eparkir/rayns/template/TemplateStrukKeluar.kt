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
    val pajakDefaultAktif: Boolean = false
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
    MALL_MODE_1("MALL_MODE_1", "Mall 1 (In/Out & Saldo)", "METROPOLITAN MALL", "Nama Mall", "TERIMA KASIH\nBiaya Parkir sudah termasuk PBJT Parkir", "GATE-MALL-1", "ID Tiket", "ML1-", sektorDefault = SektorOperasional.MALL_HIBURAN, pajakDefaultAktif = true),
    MALL_MODE_2("MALL_MODE_2", "Mall 2 (Nota & Sisa Saldo)", "AREA PARKIR MALL", "Nama Mall", "Selamat Jalan\nTerima Kasih atas Kunjungan anda", "GATE-MALL-2", "No. Nota", "NT-", sektorDefault = SektorOperasional.MALL_HIBURAN, pajakDefaultAktif = true),
    MALL_MODE_3("MALL_MODE_3", "Mall 3 (Sewa, Pajak & Total)", "PUSAT PERBELANJAAN MALL", "Nama Mall", "BIAYA PARKIR DI ATAS SUDAH TERMASUK PAJAK PARKIR", "GATE-MALL-3", "ID Tiket", "ML3-", sektorDefault = SektorOperasional.MALL_HIBURAN, pajakDefaultAktif = true),
    MALL_MODE_4("MALL_MODE_4", "Mall 4 (Ticket, Pos & Card)", "GATE PARKIR MALL", "Nama Mall", "Terima kasih atas kunjungan Anda", "POS-MALL-4", "Ticket No", "TKT-", sektorDefault = SektorOperasional.MALL_HIBURAN),
    RUKO_MODE_1("RUKO_MODE_1", "Ruko 1 (In/Out & Saldo)", "STRUK PARKIR RUKO", "Nama Ruko", "TARIF SUDAH TERMASUK PAJAK PARKIR\nTERIMA KASIH", "GATE-RUKO-1", "ID Tiket", "RK1-", sektorDefault = SektorOperasional.RUKO_KOMERSIAL, pajakDefaultAktif = true),
    RUKO_MODE_2("RUKO_MODE_2", "Ruko 2 (Tiket, Nopol & Tarif)", "STRUK PARKIR RUKO", "Nama Ruko", "Terimakasih atas kunjungan Anda", "GATE-RUKO-2", "Tiket", "RK2-", sektorDefault = SektorOperasional.RUKO_KOMERSIAL),
    RUKO_MODE_3("RUKO_MODE_3", "Ruko 3 (Gate IN/OUT & Biaya)", "STRUK BAYAR PARKIR", "Nama Ruko", "TERIMA KASIH", "GATE-RUKO-3", "ID Tiket", "RK3-", sektorDefault = SektorOperasional.RUKO_KOMERSIAL),
    RUKO_MODE_4("RUKO_MODE_4", "Ruko 4 (Nota, Gerbang & Petugas)", "STRUK PARKIR RUKO", "Nama Ruko", "TERIMA KASIH ATAS KUNJUNGAN ANDA", "GERBANG-RUKO", "Nota", "NR-", sektorDefault = SektorOperasional.RUKO_KOMERSIAL),
    RUKO_MODE_5("RUKO_MODE_5", "Ruko 5 (Bukti Bayar & Kartu)", "BUKTI PEMBAYARAN PARKIR", "Nama Ruko", "Terima Kasih atas Kunjungan Anda", "GATE-RUKO-5", "ID Tiket", "RK5-", sektorDefault = SektorOperasional.RUKO_KOMERSIAL),
    GEDUNG_MODE_1("GEDUNG_MODE_1", "Gedung 1 (Bukti Bayar & Saldo)", "BUKTI PEMBAYARAN", "Nama Gedung", "Terima Kasih Atas Kunjungan Anda\nSimpan Struk Sebagai Bukti Sah", "GATE-GDG-1", "No. Transaksi", "TRX-", sektorDefault = SektorOperasional.GEDUNG_KANTOR),
    GEDUNG_MODE_2("GEDUNG_MODE_2", "Gedung 2 (Resi, Pos & Prepaid Card)", "SECURE PARKING", "Nama Gedung", "Sudah Termasuk Pajak Parkir Daerah\nKarcis/Struk ini bukan bukti asuransi\nKehilangan barang tanggung jawab pemilik kendaraan", "POS-OUT-01", "No. Resi", "RS-", sektorDefault = SektorOperasional.GEDUNG_KANTOR, pajakDefaultAktif = true),
    GEDUNG_MODE_3("GEDUNG_MODE_3", "Gedung 3 (ID Tiket, Gate & Lunas)", "BUKTI PEMBAYARAN PARKIR", "Nama Gedung", "Terima kasih atas kunjungan Anda", "GATE-GDG-3", "ID Tiket", "GDG-", sektorDefault = SektorOperasional.GEDUNG_KANTOR),
    GEDUNG_MODE_4("GEDUNG_MODE_4", "Gedung 4 (No. Transaksi & Kartu)", "BUKTI PARKIR KENDARAAN", "Nama Gedung", "Terima Kasih Atas Kunjungan Anda", "GATE-GDG-4", "No. Transaksi", "TRX-", sektorDefault = SektorOperasional.GEDUNG_KANTOR),
    BANK_KCP("BANK_KCP", "Bank / KCP", "BUKTI PARKIR KCP", "Cabang", "Harap simpan bukti transaksi ini", "GATE-KCP", "Tiket", "KCP-", sektorDefault = SektorOperasional.BANK_KCP),
    UNIVERSITAS("UNIVERSITAS", "Universitas", "BUKTI PARKIR KAMPUS", "Kampus", "Utamakan keselamatan berkendara", "GATE-KAMPUS", "ID Tiket", "KMP-", sektorDefault = SektorOperasional.UNIVERSITAS),
    RUMAH_MAKAN("RUMAH_MAKAN", "Rumah Makan", "STRUK PARKIR", "Lokasi", "Terima kasih • Hati-hati di jalan", "GATE-RM", "Tiket", "RM-", ringkas = true, sektorDefault = SektorOperasional.MINIMARKET_RETAIL),
    TOKO_MAINAN("TOKO_MAINAN", "Toko Mainan", "STRUK PARKIR", "Lokasi", "Terima kasih atas kunjungan Anda", "GATE-TOKO", "Tiket", "TKM-", ringkas = true, sektorDefault = SektorOperasional.MINIMARKET_RETAIL),
    MALL_KOMERSIAL("MALL_KOMERSIAL", "Mall", "BUKTI PEMBAYARAN PARKIR", "Mall", "Biaya sudah termasuk pajak parkir", "GATE-MALL", "No. Tiket", "ML-", ringkas = true, sektorDefault = SektorOperasional.MALL_HIBURAN, pajakDefaultAktif = true),
    GEDUNG_PERKANTORAN("GEDUNG_PERKANTORAN", "Gedung Perkantoran", "STRUK PARKIR GEDUNG", "Nama Gedung", "Terima kasih • Selamat jalan", "GATE-OFFICE", "ID Tiket", "OFC-", sektorDefault = SektorOperasional.GEDUNG_KANTOR),
    PASAR_RAKYAT("PASAR_RAKYAT", "Pasar", "STRUK PARKIR", "Area", "Tarif sudah termasuk pajak • Terima kasih", "GATE-PASAR", "Tiket", "PSR-", modeTiketDefault = "ANGKA", sektorDefault = SektorOperasional.PASAR_MODERN, pajakDefaultAktif = true),
    RINGKAS_KASIR("RINGKAS_KASIR", "Ringkas Kasir", "STRUK KELUAR", "Pos", "Terima kasih", "POS-01", "Tiket", "KSR-", modeTiketDefault = "ANGKA", ringkas = true, sektorDefault = SektorOperasional.RUKO_KOMERSIAL),
    RUMAH_SAKIT_KLINIK("RUMAH_SAKIT_KLINIK", "Rumah Sakit / Klinik", "BUKTI PARKIR RS / KLINIK", "Lokasi", "Semoga lekas sembuh • Hati-hati di jalan", "GATE-RS", "ID Tiket", "RSK-", sektorDefault = SektorOperasional.RUMAH_SAKIT),
    KAMPUS_SEKOLAH("KAMPUS_SEKOLAH", "Kampus / Sekolah", "BUKTI PARKIR SEKOLAH", "Sekolah", "Tertib berlalu lintas di area sekolah", "GATE-SKL", "ID Tiket", "SKL-", sektorDefault = SektorOperasional.UNIVERSITAS),
    KOREKSI_DENDA_TIKET("KOREKSI_DENDA_TIKET", "Koreksi / Denda Tiket", "STRUK KELUAR & KOREKSI", "Lokasi", "Periksa kembali struk sebelum meninggalkan gate", "GATE-KOREKSI", "Tiket", "KRS-", tampilkanDenda = true, sektorDefault = SektorOperasional.MALL_HIBURAN);

    companion object {
        fun fromKode(kode: String?): TemplateStrukKeluar =
            entries.firstOrNull { it.kode.equals(kode, ignoreCase = true) } ?: STANDAR_POS
    }
}
