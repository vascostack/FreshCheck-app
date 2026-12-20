# FreshCheck

Aplikasi Android untuk memeriksa kesegaran buah menggunakan model TensorFlow Lite yang berjalan langsung di perangkat. Pengguna mengambil foto buah, lalu aplikasi menampilkan jenis buah, kondisi (segar atau busuk), tingkat keyakinan model, dan saran penanganan. Setiap hasil scan disimpan sebagai riwayat milik akun yang sedang login.

Proyek ini dikembangkan sebagai tugas UAS mata kuliah Pemrograman Mobile.

Android - Java - TensorFlow Lite - Firebase Authentication - SQLite

## Daftar Isi

- [Fitur](#fitur)
- [Teknologi](#teknologi)
- [Arsitektur](#arsitektur)
- [Alur Penggunaan](#alur-penggunaan)
- [Struktur Proyek](#struktur-proyek)
- [Model Klasifikasi](#model-klasifikasi)
- [Basis Data](#basis-data)
- [Persyaratan](#persyaratan)
- [Konfigurasi Firebase](#konfigurasi-firebase)
- [Menjalankan Aplikasi](#menjalankan-aplikasi)
- [Build APK](#build-apk)
- [Catatan dan Batasan](#catatan-dan-batasan)
- [Rencana Pengembangan](#rencana-pengembangan)
- [Dokumentasi Tambahan](#dokumentasi-tambahan)
- [Lisensi](#lisensi)
- [Penulis](#penulis)

## Fitur

### Autentikasi

- Registrasi akun dengan nama, email, dan password melalui Firebase Authentication.
- Login, logout, dan reset password melalui email.
- Perubahan nama tampilan pada halaman profil.
- Sesi login dipertahankan oleh Firebase SDK, sehingga pengguna tidak perlu login ulang setiap membuka aplikasi.

### Pemindaian buah

- Ambil foto langsung dari aplikasi kamera bawaan perangkat.
- Pilih foto dari galeri menggunakan Android Photo Picker.
- Klasifikasi 3 jenis buah (apel, pisang, jeruk) dalam 2 kondisi (segar dan busuk), sehingga total 6 kelas.
- Menampilkan tingkat keyakinan model dan saran penanganan sesuai hasil klasifikasi.
- Inferensi berjalan lokal di perangkat. Foto tidak dikirim ke server.
- Tidak meminta izin kamera maupun izin penyimpanan. Akses kamera menggunakan FileProvider dan akses galeri menggunakan Photo Picker.

### Riwayat dan statistik

- Riwayat scan dipisahkan per akun berdasarkan Firebase UID.
- Halaman detail untuk melihat satu hasil scan.
- Hapus satu riwayat atau hapus seluruh riwayat akun.
- Statistik berisi total scan, persentase buah segar, buah yang paling sering dipindai, dan distribusi per jenis buah.

### Antarmuka

- Material 3 dengan dukungan mode terang dan gelap.
- Halaman panduan penggunaan dan FAQ.
- Navigasi bawah pada halaman utama untuk membuka Beranda, Riwayat, Statistik, dan Profil.

## Teknologi

| Komponen | Keterangan |
| --- | --- |
| Bahasa | Java 11 |
| Antarmuka | XML View System, Material Components 1.10.0 (Material 3) |
| Android SDK | minSdk 24, targetSdk 37, compileSdk 37 |
| Build | Gradle 9.6.0, Android Gradle Plugin 9.5.2, Kotlin DSL dengan version catalog |
| Machine Learning | LiteRT (TensorFlow Lite) 1.4.2 |
| Autentikasi | Firebase Authentication Email/Password, Firebase BOM 35.2.0 |
| Basis data | SQLite melalui SQLiteOpenHelper |
| Pengolahan gambar | AndroidX ExifInterface |
| Komponen AndroidX | AppCompat, Activity, ConstraintLayout, RecyclerView |

## Arsitektur

Aplikasi menggunakan pendekatan Activity-centric dengan pemisahan tanggung jawab sederhana: Activity menangani tampilan dan alur, helper menangani autentikasi dan inferensi, DAO menangani akses SQLite.

```mermaid
flowchart TB
    subgraph Presentation
        A[Activity dan Adapter]
        X[Layout XML]
    end

    subgraph Logic
        H1[AuthManager]
        H2[ClassifierHelper]
        H3[ImageUtils]
    end

    subgraph Data
        D1[InfoBuahDao]
        D2[RiwayatDao]
        D3[DatabaseHelper]
    end

    subgraph Storage
        S1[(SQLite freshcheck.db)]
        S2[(Foto di penyimpanan internal)]
        S3[(model.tflite dan labels.txt)]
        S4[Firebase Authentication]
    end

    A --> H1
    A --> H2
    A --> H3
    A --> D1
    A --> D2
    D1 --> D3
    D2 --> D3
    D3 --> S1
    H1 --> S4
    H2 --> S3
    H3 --> S2
```

Pembagian lapisan:

- **Presentation**: Activity dan RecyclerView adapter. Semua layout berada di `res/layout`.
- **Logic**: `AuthManager` sebagai pembungkus Firebase Authentication, `ClassifierHelper` untuk memuat model dan menjalankan inferensi, `ImageUtils` untuk decode, rotasi EXIF, resize, dan penyimpanan foto.
- **Data**: `DatabaseHelper` sebagai singleton SQLiteOpenHelper, `InfoBuahDao` untuk data referensi buah dan kondisi, `RiwayatDao` untuk riwayat scan.
- **Storage**: SQLite, file foto pada penyimpanan internal, aset model, dan Firebase Authentication.

## Alur Penggunaan

```mermaid
flowchart TD
    Start([Buka aplikasi]) --> Splash[Splash]
    Splash -->|Sudah login| Home[Beranda]
    Splash -->|Belum login| Login[Login]

    Login -->|Berhasil| Home
    Login --> Register[Registrasi]
    Login --> Forgot[Lupa Password]
    Register --> Home
    Forgot --> Login

    Home -->|Kamera| Camera[Aplikasi kamera]
    Home -->|Galeri| Picker[Photo Picker]
    Camera --> Loading[Halaman proses]
    Picker --> Loading

    Loading -->|Berhasil| Result[Hasil scan]
    Loading -->|Gagal| Error[Halaman error]

    Result -->|Scan lagi| Home
    Result -->|Lihat riwayat| History[Riwayat]
    Home --> History
    Home --> Stats[Statistik]
    Home --> Guide[Panduan]
    Home --> Profile[Profil]
    History --> Detail[Detail riwayat]
    Profile -->|Logout| Login
```

Alur pemrosesan foto:

1. Pengguna memilih foto dari kamera atau galeri.
2. `MainActivity` mengirim Uri foto dan sumber foto ke `LoadingActivity`.
3. `ImageUtils` membaca dimensi gambar, melakukan downsampling, dan memperbaiki orientasi berdasarkan data EXIF.
4. Gambar diperkecil menjadi 128 x 128 piksel.
5. `ClassifierHelper` mengisi buffer float dengan nilai piksel 0 sampai 255 dan menjalankan model LiteRT.
6. Model menghasilkan 6 probabilitas. Nilai tertinggi diambil sebagai kelas prediksi.
7. Label hasil dipetakan ke tabel `info_buah` untuk mendapatkan nama buah, kondisi, dan saran.
8. Foto disimpan di penyimpanan internal, lalu baris riwayat disimpan ke SQLite dengan Firebase UID pemiliknya.
9. `HasilActivity` menampilkan foto, hasil klasifikasi, tingkat keyakinan, dan saran.

## Struktur Proyek

```text
FreshCheck/
├── app/
│   ├── google-services.json
│   ├── build.gradle.kts
│   └── src/main/
│       ├── AndroidManifest.xml
│       ├── assets/
│       │   ├── model.tflite
│       │   └── labels.txt
│       ├── java/com/vasco/freshcheck/
│       │   ├── SplashActivity.java
│       │   ├── LoginActivity.java
│       │   ├── RegisterActivity.java
│       │   ├── ForgotPasswordActivity.java
│       │   ├── MainActivity.java
│       │   ├── LoadingActivity.java
│       │   ├── HasilActivity.java
│       │   ├── RiwayatActivity.java
│       │   ├── DetailRiwayatActivity.java
│       │   ├── StatistikActivity.java
│       │   ├── PanduanActivity.java
│       │   ├── ProfileActivity.java
│       │   ├── adapter/
│       │   │   └── RiwayatAdapter.java
│       │   ├── database/
│       │   │   ├── DatabaseHelper.java
│       │   │   ├── InfoBuahDao.java
│       │   │   └── RiwayatDao.java
│       │   ├── helper/
│       │   │   ├── AuthManager.java
│       │   │   ├── ClassifierHelper.java
│       │   │   └── ImageUtils.java
│       │   └── model/
│       │       ├── Buah.java
│       │       ├── Kondisi.java
│       │       ├── InfoBuah.java
│       │       ├── RiwayatScan.java
│       │       ├── RiwayatItem.java
│       │       └── HasilKlasifikasi.java
│       └── res/
│           ├── drawable/
│           ├── layout/
│           ├── mipmap/
│           ├── values/
│           ├── values-night/
│           └── xml/
├── docs/
│   ├── SYSTEM_DESIGN.md
│   ├── FILE_MAP.md
│   ├── alur-aplikasi-freshcheck.png
│   ├── alur-aplikasi-freshcheck.svg
│   ├── erd-freshcheck.puml
│   └── use-case-freshcheck.puml
├── gradle/
│   └── libs.versions.toml
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew
```

## Model Klasifikasi

Model disimpan di `app/src/main/assets/model.tflite` dan dimuat secara manual oleh `ClassifierHelper`.

| Properti | Nilai |
| --- | --- |
| Input | `[1, 128, 128, 3]`, FLOAT32 |
| Rentang piksel input | 0 sampai 255 |
| Layout input | NHWC |
| Output | `[1, 6]`, probabilitas softmax |
| Jumlah kelas | 6 |

Label dibaca dari `app/src/main/assets/labels.txt` dengan urutan sebagai berikut:

| Indeks | Label | Buah | Kondisi |
| --- | --- | --- | --- |
| 0 | `freshapples` | Apel | Segar |
| 1 | `freshbanana` | Pisang | Segar |
| 2 | `freshoranges` | Jeruk | Segar |
| 3 | `rottenapples` | Apel | Busuk |
| 4 | `rottenbanana` | Pisang | Busuk |
| 5 | `rottenoranges` | Jeruk | Busuk |

Urutan label harus sama dengan urutan output model. Jika jumlah label tidak sesuai dengan jumlah output, `ClassifierHelper` akan menolak model dan menampilkan kesalahan.

Model dilatih di luar repositori ini. Repositori hanya menyertakan model yang sudah dikonversi ke format TensorFlow Lite beserta file label.

## Basis Data

Aplikasi menggunakan SQLite dengan nama database `freshcheck.db` versi 2. Database dibuat dan dikelola oleh `DatabaseHelper`.

| Tabel | Fungsi |
| --- | --- |
| `buah` | Data jenis buah: Apel, Pisang, Jeruk |
| `kondisi` | Data kondisi: Segar, Busuk |
| `info_buah` | Relasi buah dan kondisi, label model, serta saran |
| `riwayat_scan` | Riwayat scan milik pengguna |

Kolom utama `riwayat_scan`:

| Kolom | Tipe | Keterangan |
| --- | --- | --- |
| `id_scan` | INTEGER | Primary key, auto increment |
| `id_pengguna` | TEXT | Firebase UID pemilik data, memiliki index |
| `id_info` | INTEGER | Foreign key ke `info_buah` |
| `path_foto` | TEXT | Lokasi file foto |
| `akurasi` | REAL | Tingkat keyakinan model |
| `sumber` | TEXT | `kamera` atau `galeri` |
| `tanggal_scan` | TEXT | Format `yyyy-MM-dd HH:mm:ss` |

Relasi antar tabel:

```mermaid
erDiagram
    BUAH ||--o{ INFO_BUAH : memiliki
    KONDISI ||--o{ INFO_BUAH : memiliki
    INFO_BUAH ||--o{ RIWAYAT_SCAN : tercatat

    BUAH {
        INTEGER id_buah PK
        TEXT nama_buah
    }
    KONDISI {
        INTEGER id_kondisi PK
        TEXT nama_kondisi
    }
    INFO_BUAH {
        INTEGER id_info PK
        INTEGER id_buah FK
        INTEGER id_kondisi FK
        TEXT label_model
        TEXT saran
    }
    RIWAYAT_SCAN {
        INTEGER id_scan PK
        TEXT id_pengguna
        INTEGER id_info FK
        TEXT path_foto
        REAL akurasi
        TEXT sumber
        TEXT tanggal_scan
    }
```

Setiap query riwayat selalu menyertakan `WHERE id_pengguna = ?` sehingga data antar akun tidak tercampur. Firebase hanya digunakan sebagai penyedia identitas. Riwayat tidak diunggah ke Firebase dan tidak disinkronkan antar perangkat.

## Persyaratan

- Android Studio dengan dukungan Android Gradle Plugin 9.5.2.
- JDK 17 atau lebih baru.
- Android SDK 37.
- Perangkat atau emulator dengan Android 7.0 (API 24) atau lebih baru.
- Koneksi internet untuk login dan registrasi.
- Proyek Firebase dengan layanan Authentication Email/Password aktif.

## Konfigurasi Firebase

1. Buat proyek di [Firebase Console](https://console.firebase.google.com).
2. Aktifkan Authentication, lalu aktifkan metode Email/Password.
3. Tambahkan aplikasi Android dengan package name `com.vasco.freshcheck`.
4. Unduh file `google-services.json`.
5. Letakkan file tersebut di folder `app/`.

File `app/google-services.json` sudah disertakan pada repositori ini agar proyek dapat langsung dijalankan. Jika menggunakan proyek Firebase lain, ganti file tersebut dengan milik sendiri. API key pada file ini bukan rahasia server, tetapi sebaiknya tetap dibatasi melalui pengaturan API key di Firebase Console.

## Menjalankan Aplikasi

Clone repositori:

```bash
git clone https://github.com/vascostack/FreshCheck-app.git
cd FreshCheck-app
```

Langkah menjalankan:

1. Buka folder proyek di Android Studio.
2. Tunggu proses Gradle sync selesai.
3. Pastikan `local.properties` berisi lokasi Android SDK. File ini dibuat otomatis oleh Android Studio dan tidak disertakan dalam repositori.
4. Jalankan aplikasi pada perangkat atau emulator.

Alternatif melalui terminal:

```bash
./gradlew assembleDebug
./gradlew installDebug
```

## Build APK

```bash
./gradlew assembleDebug
```

Hasil build debug berada di:

```text
app/build/outputs/apk/debug/app-debug.apk
```

## Catatan dan Batasan

- Riwayat scan bersifat lokal pada perangkat. Login dengan akun yang sama di perangkat lain tidak memulihkan riwayat.
- Kolom pencarian dan chip filter pada halaman riwayat sudah tersedia di antarmuka, tetapi belum terhubung ke query pencarian dan filter.
- Penghapusan riwayat belum diikuti penghapusan file foto di penyimpanan internal.
- Model hanya mendukung apel, pisang, dan jeruk.
- Belum tersedia pengujian otomatis untuk alur utama aplikasi.

## Rencana Pengembangan

- Menghubungkan pencarian dan filter pada halaman riwayat.
- Menambahkan sinkronisasi riwayat ke cloud.
- Membersihkan file foto secara otomatis saat riwayat dihapus.
- Memuat thumbnail secara asinkron dengan cache.
- Menambahkan unit test untuk DAO dan preprocessing gambar.

## Dokumentasi Tambahan

- `docs/SYSTEM_DESIGN.md`: analisis sistem, arsitektur, alur data, dan evaluasi teknis.
- `docs/FILE_MAP.md`: peta file proyek.
- `docs/alur-aplikasi-freshcheck.png`: diagram alur aplikasi.
- `docs/erd-freshcheck.puml`: ERD dalam format PlantUML.
- `docs/use-case-freshcheck.puml`: use case dalam format PlantUML.

## Lisensi

Repositori ini dibuat untuk keperluan akademik pada mata kuliah Pemrograman Mobile. Belum dilisensikan untuk penggunaan komersial. Hubungi pemilik repositori untuk penggunaan di luar keperluan tersebut.

## Penulis

Vasco

GitHub: [@vascostack](https://github.com/vascostack)

<!-- Tambahkan nama lengkap, NIM, dan kelas di bawah ini jika diperlukan.
Nama lengkap:
NIM:
Kelas:
-->
