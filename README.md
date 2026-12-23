# E-Parkir POS (`id.eparkir.rayns`)

Sistem *Point of Sale* (POS) dan manajemen operasional parkir berbasis **Android (Kotlin)** yang terhubung dengan **Firebase Realtime Database**, mendukung pencetakan struk *thermal* (**USB OTG Host / ESC-POS** dan **Bluetooth RFCOMM SPP**), serta dikelola dan di-*build* secara otomatis melalui **GitHub Actions**[span_1](start_span)[span_1](end_span).

---

## Fitur Utama

* **Dashboard Operasional POS (`MainActivity.kt`)**
  * Pemantauan *real-time* untuk kendaraan masuk, kendaraan keluar, unit aktif di area (*in-house*), dan pendapatan *shift* berjalan.
  * Mode tampilan terfilter (`SEMUA`, `MASUK`, `KELUAR`) serta navigasi *drawer* untuk akses cepat ke menu transaksi, laporan, master tarif, identitas lokasi, perangkat POS/printer, dan profil operator.
* **Master Tarif & Aturan Parkir (`tarif/`)**
  * Konfigurasi terpisah untuk **Tarif Pertama** dan **Tarif Jam Berikutnya** pada kendaraan **Motor** dan **Mobil**, ditambah **Denda Tiket Hilang**.
  * Kalkulasi tarif bertingkat berbasis durasi menit dengan pembulatan ke atas per jam (`KalkulatorTarifController`) dan simulasi langsung sebelum penyimpanan.
  * Penyimpanan dan sinkronisasi data ke Firebase Realtime Database pada *node* `tariff_rules`.
* **Perangkat POS & Printer Thermal (`perangkat/` & `printer/`)**
  * Manajemen konfigurasi printer aktif, metode koneksi (`Bluetooth`, `USB / Serial`, `Jaringan / LAN`), lebar kertas (`58 mm` / `80 mm`), serta *live preview* struk uji coba.
  * Akses perangkat USB melalui `UsbManager`, penanganan izin USB, dan pengiriman *payload* ESC/POS lewat *bulk transfer* (`PrinterManager.cetakViaUsb`), serta cetak Bluetooth RFCOMM SPP (`00001101-0000-1000-8000-00805F9B34FB`).
* **Identitas Lokasi & Profil Operator**
  * Sinkronisasi informasi lokasi dan *gate* aktif (`active_location`) untuk kebutuhan *header* aplikasi dan *header* struk.
  * Pengelolaan identitas dan foto profil operator per akun (`operators/{uid}`).

---

## Arsitektur & Struktur Direktori

Proyek disusun dengan pemisahan tanggung jawab per fitur (`model`, `config`, `controller`, dan `Activity`) agar mudah dikembangkan dan dipelihara[span_2](start_span)[span_2](end_span):

```text
app/src/main/java/id/eparkir/rayns/
├── MainActivity.kt
├── PosHeaderController.kt
├── tarif/
│   ├── MasterTarifActivity.kt
│   ├── model/
│   │   └── AturanTarifParkir.kt
│   ├── config/
│   │   └── TarifFirebaseStore.kt
│   └── controller/
│       └── KalkulatorTarifController.kt
├── perangkat/
│   ├── PerangkatPosPrinterActivity.kt
│   ├── model/
│   │   └── KonfigurasiPrinter.kt
│   ├── config/
│   │   └── PrinterConfigStore.kt
│   └── controller/
│       └── PerangkatPosController.kt
└── printer/
    └── PrinterManager.kt
