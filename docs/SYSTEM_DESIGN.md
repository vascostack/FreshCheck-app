# FreshCheck — System Analysis & Architecture Audit

> Dokumen ini dihasilkan dari pembacaan langsung source code, XML, SQL, dan konfigurasi Gradle/Firebase.
> Tidak ada kode aplikasi yang diubah pada tahap ini.
>
> **Legenda status**
> - **IMPLEMENTED** — ada di kode dan terhubung ke UI/alur.
> - **PARTIALLY IMPLEMENTED** — ada sebagian, belum terhubung penuh, atau hanya salah satu lapisan.
> - **NOT IMPLEMENTED** — tidak ditemukan implementasinya.
> - **RECOMMENDED** — rekomendasi, bukan kondisi saat ini.

---

## 0. Ringkasan Eksekutif

| Aspek | Kondisi aktual |
|---|---|
| Platform | Android native, Java 11, XML View System (bukan Compose/Kotlin) |
| minSdk / targetSdk / compileSdk | 24 / 37 / 37 |
| Jumlah Activity | 12 |
| Jumlah layout | 13 |
| Jumlah file Java | 25 |
| Database | SQLite `freshcheck.db`, versi 2, 4 tabel |
| Model ML | `assets/model.tflite`, input `[1,128,128,3]` FLOAT32, output `[1,6]` |
| Label | 6: `freshapples`, `freshbanana`, `freshoranges`, `rottenapples`, `rottenbanana`, `rottenoranges` |
| Autentikasi | Firebase Authentication Email/Password |
| Penyimpanan riwayat | SQLite lokal, difilter `id_pengguna` = Firebase UID |
| Sinkronisasi cloud riwayat | **Tidak ada** (hanya lokal) |
| Pola arsitektur | Activity-centric layered + DAO + Singleton; **bukan** MVVM/MVP/Repository formal |
| Pengujian | Hanya template `ExampleUnitTest` dan `ExampleInstrumentedTest` |

**Temuan paling penting**

1. **Filter & pencarian di halaman Riwayat belum berfungsi.** UI (`inputCari`, `chipSemua`, `chipSegar`, `chipBusuk`) dan query `RiwayatDao.filter(...)` sudah ada, tetapi `RiwayatActivity` tidak memasang listener apa pun. Status: **PARTIALLY IMPLEMENTED**.
2. **Menghapus riwayat tidak menghapus file foto.** `RiwayatDao.delete()` dan `deleteAll()` hanya menghapus baris SQLite; file di `files/foto/` menjadi orphan. Status: **BUG / storage leak**.
3. **Thumbnail RecyclerView didecode di main thread.** `RiwayatAdapter.onBindViewHolder()` memanggil `ImageUtils.muatBitmapDariPath(...)` secara sinkron, tanpa cache. Berpotensi jank saat scroll.
4. **`allowBackup="true"` hanya mengecualikan database dan folder foto.** Sesi/token Firebase di SharedPreferences tidak dikecualikan. Berpotensi ikut cloud backup/device transfer.
5. **Tidak ada sinkronisasi Firebase → SQLite.** Firebase hanya menyediakan identitas (UID). Riwayat tidak pernah dikirim ke Firestore/Realtime Database.
6. **`MainActivity.bersihkanCacheKamera()` dipanggil di `onCreate()`.** Jika Activity dibuat ulang saat aplikasi kamera terbuka, file foto sementara bisa terhapus sebelum hasil kamera diproses.

---

## 1. System Overview

FreshCheck adalah aplikasi Android untuk memeriksa kesegaran buah (apel, pisang, jeruk) menggunakan model TensorFlow Lite/LiteRT lokal. Pengguna memilih foto dari kamera atau galeri, aplikasi menjalankan inferensi di perangkat, memetakan label model ke data buah/kondisi/saran di SQLite, menyimpan riwayat, lalu menampilkan hasil.

Komponen eksternal:

- **Firebase Authentication** — registrasi, login, logout, reset password, identitas pengguna (UID).
- **Aplikasi kamera bawaan Android** — diakses lewat `ActivityResultContracts.TakePicture` + `FileProvider`; aplikasi tidak meminta izin `CAMERA`.
- **Android Photo Picker** — `ActivityResultContracts.PickVisualMedia`; tidak meminta izin penyimpanan.
- **TensorFlow Lite / LiteRT** — inference lokal dari `assets/model.tflite`.
- **SQLite** — data referensi buah/kondisi/saran dan riwayat scan lokal.

Yang **tidak** ada:

- Firestore / Realtime Database / Cloud Functions.
- Backend API sendiri.
- Room, Hilt/Dagger, ViewModel, LiveData/Flow, Retrofit, WorkManager.
- Sinkronisasi multi-device.
- Fitur hapus akun, verifikasi email, atau reset password di dalam aplikasi (reset dilakukan lewat link email Firebase).

---

## 2. System Architecture Diagram

```mermaid
flowchart TB
    subgraph U["Presentation Layer"]
        A1[SplashActivity]
        A2[LoginActivity]
        A3[RegisterActivity]
        A4[ForgotPasswordActivity]
        A5[MainActivity]
        A6[LoadingActivity]
        A7[HasilActivity]
        A8[RiwayatActivity]
        A9[DetailRiwayatActivity]
        A10[StatistikActivity]
        A11[ProfileActivity]
        A12[PanduanActivity]
        AD[RiwayatAdapter]
        XML[XML Layouts]
    end

    subgraph L["Logic / Helper Layer"]
        H1[AuthManager]
        H2[ClassifierHelper]
        H3[ImageUtils]
    end

    subgraph D["Data Access Layer"]
        D1[InfoBuahDao]
        D2[RiwayatDao]
        D3[DatabaseHelper]
    end

    subgraph S["Storage / External"]
        S1[(SQLite freshcheck.db)]
        S2[(files/foto/)]
        S3[(assets model.tflite + labels.txt)]
        S4[Firebase Authentication]
        S5[Kamera / Photo Picker]
    end

    U --> L
    U --> D
    L --> S3
    L --> S4
    L --> S2
    D --> D3
    D3 --> S1
    A5 --> S5
    A6 --> S5
    H2 --> S3
    H3 --> S2
    H1 --> S4
```

**Arah dependensi:** Activity → Helper/DAO → Storage. Tidak ada interface/abstraksi data layer, tidak ada dependency injection. Semua wiring dilakukan manual di dalam Activity.

---

## 3. Component Architecture

### 3.1 Activity

| File | Tanggung jawab | Status |
|---|---|---|
| `SplashActivity.java` | Tampil 1.800 ms, arahkan ke `MainActivity` jika `AuthManager.sudahLogin()`, selain itu `LoginActivity` | IMPLEMENTED |
| `LoginActivity.java` | Form email/password, validasi, panggil `AuthManager.masuk()`, redirect jika sudah login | IMPLEMENTED |
| `RegisterActivity.java` | Form nama/email/password/konfirmasi, validasi, `AuthManager.daftar()`, dialog jika display name gagal | IMPLEMENTED |
| `ForgotPasswordActivity.java` | Kirim email reset password Firebase | IMPLEMENTED |
| `MainActivity.java` | Home, profil ringkas, kamera, galeri, bottom nav, navigasi ke Riwayat/Statistik/Panduan/Profile | IMPLEMENTED |
| `LoadingActivity.java` | Decode gambar, inference TFLite, lookup DB, simpan foto + riwayat, delay minimal 5,5 detik, buka hasil | IMPLEMENTED |
| `HasilActivity.java` | Menampilkan hasil dari extra (`label_model`, `akurasi`, `path_foto`) | IMPLEMENTED |
| `RiwayatActivity.java` | Daftar riwayat user, hapus semua, buka detail | IMPLEMENTED (filter UI belum terhubung) |
| `DetailRiwayatActivity.java` | Detail satu scan + hapus satu | IMPLEMENTED |
| `StatistikActivity.java` | Total scan, persen segar, buah terbanyak, bar chart per buah | IMPLEMENTED |
| `ProfileActivity.java` | Lihat/ubah display name, logout | IMPLEMENTED |
| `PanduanActivity.java` | Halaman panduan statis + FAQ | IMPLEMENTED |

### 3.2 Helper

| File | Tanggung jawab |
|---|---|
| `helper/AuthManager.java` | Singleton facade Firebase Auth: `daftar`, `masuk`, `keluar`, `kirimResetPassword`, `perbaruiNama`, `sudahLogin`, `uid`, `email`, `namaTampilan`, pemetaan error |
| `helper/ClassifierHelper.java` | Muat `model.tflite` + `labels.txt`, resize 128×128, isi buffer float 0–255, jalankan `Interpreter`, ambil argmax |
| `helper/ImageUtils.java` | Uri → Bitmap (bounds + sample size + EXIF rotate), resize, simpan JPEG 90%, hapus foto, muat bitmap dari path |

### 3.3 Database

| File | Tanggung jawab |
|---|---|
| `database/DatabaseHelper.java` | Singleton `SQLiteOpenHelper`, `onCreate`, `onUpgrade`, seed data, FK on |
| `database/InfoBuahDao.java` | `getByLabel`, `getDaftarBuah`, `getDaftarKondisi` |
| `database/RiwayatDao.java` | `insert`, `getAll`, `filter`, `getById`, `delete`, `deleteAll`, `hitungStatistik`, `totalScan`, `buahTerbanyak`, `hitungPerBuah` |

### 3.4 Model

`Buah`, `Kondisi`, `InfoBuah`, `RiwayatScan`, `RiwayatItem`, `HasilKlasifikasi`.

### 3.5 Adapter

`adapter/RiwayatAdapter.java` — RecyclerView adapter untuk `item_riwayat.xml`, memetakan `RiwayatItem`, memberi warna hijau/merah, memuat thumbnail, meneruskan klik.

---

## 4. User Journey

```mermaid
flowchart TD
    Start([Buka aplikasi]) --> Splash[Splash 1,8 detik]
    Splash -->|sudah login| Home[MainActivity]
    Splash -->|belum login| Login[LoginActivity]

    Login -->|sukses| Home
    Login -->|tap daftar| Register[RegisterActivity]
    Login -->|lupa password| Forgot[ForgotPasswordActivity]
    Register -->|sukses| Home
    Forgot -->|selesai| Login

    Home -->|kamera| Camera[Aplikasi kamera]
    Home -->|galeri| Picker[Photo Picker]
    Camera -->|Uri| Loading[LoadingActivity]
    Picker -->|Uri| Loading

    Loading -->|sukses| Result[HasilActivity]
    Loading -->|gagal| Error[Layar error + Kembali]

    Result -->|Scan Lagi| Home
    Result -->|Lihat Riwayat| History[RiwayatActivity]

    Home -->|menu / bottom nav| History
    Home -->|menu / bottom nav| Stats[StatistikActivity]
    Home -->|menu| Guide[PanduanActivity]
    Home -->|kartu profil / bottom nav| Profile[ProfileActivity]

    History -->|klik item| Detail[DetailRiwayatActivity]
    Detail -->|hapus| History
    Profile -->|logout| Login
```

### 4.1 Detail langkah

1. **Splash** — `setContentView(activity_splash)`, `Handler.postDelayed(1800ms)`, cek `AuthManager.sudahLogin()`, `finish()`.
2. **Login** — validasi email dengan `Patterns.EMAIL_ADDRESS`, password tidak kosong, tombol dinonaktifkan saat proses, error ditampilkan di `tvError`.
3. **Register** — nama wajib, email valid, password minimal 8 karakter, konfirmasi sama. Jika `updateProfile` gagal, akun tetap dibuat dan pengguna ditawari "Coba Lagi" atau "Lanjutkan".
4. **Home** — menampilkan nama/email/inisial dari Firebase, tombol kamera/galeri, kartu menu, bottom nav.
5. **Kamera** — membuat file di `cacheDir/kamera/`, `FileProvider.getUriForFile`, `TakePicture.launch(uri)`. Tidak ada izin `CAMERA`.
6. **Galeri** — `PickVisualMedia` dengan `ImageOnly`.
7. **Loading** — menerima Uri lewat `Intent.setData()` + `FLAG_GRANT_READ_URI_PERMISSION`, menjalankan pipeline di `ExecutorService`, menahan hasil minimal 5,5 detik, lalu `startActivity(HasilActivity)` dan `finish()`.
8. **Hasil** — hanya menampilkan; tidak menjalankan model dan tidak menyimpan riwayat.
9. **Riwayat** — `onResume()` memuat ulang daftar; klik item mengirim `idScan` (int).
10. **Detail** — memuat ulang dari DB dengan `getById(idScan, uid)`, hapus satu baris.
11. **Statistik** — `onResume()` menghitung total, persen segar, buah terbanyak, dan bar chart.
12. **Profil** — ubah display name, logout dengan konfirmasi.
13. **Panduan** — konten statis, tanpa tombol kembali khusus (mengandalkan system back).

### 4.2 Data yang dikirim antar-Activity

| Dari → Ke | Mekanisme | Isi |
|---|---|---|
| `MainActivity` → `LoadingActivity` | `setData(uri)` + `FLAG_GRANT_READ_URI_PERMISSION` + `putExtra` | Uri foto, `sumber` ("kamera"/"galeri") |
| `LoadingActivity` → `HasilActivity` | `putExtra` | `label_model` (String), `akurasi` (float), `path_foto` (String) |
| `RiwayatActivity` → `DetailRiwayatActivity` | `putExtra` | `idScan` (int) |
| `HasilActivity` → `RiwayatActivity` | `startActivity` tanpa extra | — |
| `ProfileActivity` → `LoginActivity` | `FLAG_ACTIVITY_NEW_TASK \| FLAG_ACTIVITY_CLEAR_TASK` | — |

### 4.3 State pengguna

- **Session login** dipertahankan oleh Firebase SDK (persistence default `LOCAL`). Aplikasi tidak menyimpan token sendiri.
- **State Activity** tidak disimpan: tidak ada `onSaveInstanceState`, tidak ada ViewModel. Jika proses mati saat Loading, hasil scan bisa hilang.
- `uriFotoKamera` adalah field biasa; hilang saat Activity dibuat ulang.

---

## 5. Authentication Flow

### 5.1 Registrasi

```mermaid
sequenceDiagram
    participant U as Pengguna
    participant R as RegisterActivity
    participant A as AuthManager
    participant F as Firebase Auth

    U->>R: isi nama, email, password, konfirmasi
    R->>R: validasi lokal (email, min 8, konfirmasi)
    R->>A: daftar(nama, email, password)
    A->>F: createUserWithEmailAndPassword()
    F-->>A: FirebaseUser
    A->>F: updateProfile(displayName)
    F-->>A: sukses / gagal
    A-->>R: onSukses / onNamaGagal / onGagal
    R->>R: buka MainActivity (CLEAR_TASK)
```

- Validasi UI: nama tidak kosong, email tidak kosong + regex, password ≥ 8, konfirmasi sama.
- `AuthManager.daftar()` hanya memvalidasi nama/email/password tidak kosong; panjang password tidak dicek di lapisan ini (hanya di Activity).
- Jika `updateProfile` gagal, akun sudah terbuat dan pengguna sudah login; dialog menawarkan retry atau lanjut.

### 5.2 Login

- `AuthManager.masuk()` memanggil `signInWithEmailAndPassword`.
- `LoginActivity.onStart()` mengecek `sudahLogin()` dan langsung redirect ke Main jika sesi masih aktif.
- Error Firebase dipetakan ke pesan Indonesia oleh `AuthManager.pesanError()`.

### 5.3 Session

- `sudahLogin()` = `FirebaseAuth.getCurrentUser() != null`.
- `uid()` = `getCurrentUser().getUid()`.
- Tidak ada `AuthStateListener`, tidak ada timeout sesi kustom, tidak ada pengecekan ulang token.
- Setiap Activity yang butuh login melakukan guard sendiri (Main, Loading, Hasil, Riwayat, Detail, Statistik, Profile). **Panduan tidak memiliki guard**, tetapi hanya bisa dibuka dari Main.

### 5.4 Logout

- `ProfileActivity` menampilkan `AlertDialog`, lalu `AuthManager.keluar()` → `FirebaseAuth.signOut()`, lalu `LoginActivity` dengan `CLEAR_TASK`.
- Riwayat dan foto **tidak dihapus** saat logout. Data tetap di perangkat dan hanya bisa diakses oleh UID pemiliknya melalui DAO.

### 5.5 Reset password

- `ForgotPasswordActivity` → `sendPasswordResetEmail`.
- Pesan sukses dibuat generik ("Jika email ... terdaftar") untuk mengurangi email enumeration.
- Password baru dibuat di halaman web Firebase, bukan di aplikasi.

### 5.6 Penanganan error & offline

| Kondisi | Perilaku |
|---|---|
| Email format salah | Error di `TextInputLayout`, tidak memanggil Firebase |
| Password salah / kredensial invalid | "Email atau password tidak sesuai." |
| Email belum terdaftar | "Email belum terdaftar..." |
| Email sudah dipakai | "Email sudah terdaftar..." |
| Password lemah | "Password terlalu lemah..." |
| Terlalu banyak percobaan | "Terlalu banyak percobaan..." |
| Tidak ada internet | `FirebaseNetworkException` / `ERROR_NETWORK_REQUEST_FAILED` → "Koneksi internet bermasalah..." |
| Sesi hilang saat buka Activity | Toast + redirect ke Login dengan `CLEAR_TASK` |

Tidak ada pengecekan konektivitas proaktif (`ConnectivityManager`), tidak ada retry otomatis, tidak ada antrean offline.

### 5.7 Hubungan Firebase dengan UI

`AuthManager` adalah satu-satunya pintu ke Firebase Auth. Activity tidak memanggil `FirebaseAuth` langsung. Hasil autentikasi dikembalikan lewat callback (`AuthCallback`, `RegisterCallback`, `AksiCallback`), bukan LiveData/Flow.

---

## 6. Firebase ↔ SQLite Data Flow

**Tidak ada integrasi data langsung.** Firebase Auth hanya memberikan identitas berupa UID. Riwayat scan disimpan sepenuhnya di SQLite lokal.

```mermaid
flowchart LR
    F[Firebase Authentication] -->|UID + displayName + email| A[AuthManager]
    A -->|uid()| L[LoadingActivity]
    L -->|insert RiwayatScan + UID| R[RiwayatDao]
    R -->|INSERT id_pengguna| DB[(SQLite freshcheck.db)]
    U[Activity Riwayat/Statistik/Detail] -->|uid()| A
    U -->|query dengan UID| R
    R -->|SELECT ... WHERE id_pengguna = ?| DB
```

- **Tidak ada** tabel user di SQLite.
- **Tidak ada** upload riwayat ke Firebase.
- **Tidak ada** sinkronisasi dua arah.
- **Tidak ada** backup cloud riwayat (database dan foto dikecualikan dari backup).
- Konsekuensi: reinstal aplikasi / ganti perangkat = riwayat hilang, meskipun login dengan akun yang sama.

**Risiko data tercampur:** rendah pada jalur UI normal, karena semua method `RiwayatDao` mewajibkan UID dan menambahkan `WHERE r.id_pengguna = ?`. Baris lama dengan `id_pengguna NULL` sengaja tidak pernah dikembalikan. Namun tidak ada enkripsi/RLS lokal; pada perangkat root, database bisa dibaca langsung.

---

## 7. Database Architecture

- **Nama database:** `freshcheck.db`
- **Versi:** 2
- **Helper:** `DatabaseHelper` (singleton, `SQLiteOpenHelper`)
- **Foreign key:** diaktifkan di `onConfigure()` lewat `setForeignKeyConstraintsEnabled(true)`
- **Lokasi:** internal app storage (default `getDatabasePath`)
- **Tidak ada** Room, migrasi otomatis, enkripsi, atau `onDowngrade`

### 7.1 Tabel

#### `buah`

| Kolom | Tipe | Constraint |
|---|---|---|
| `id_buah` | INTEGER | PRIMARY KEY |
| `nama_buah` | TEXT | NOT NULL |

Seed: `1 Apel`, `2 Pisang`, `3 Jeruk`.

#### `kondisi`

| Kolom | Tipe | Constraint |
|---|---|---|
| `id_kondisi` | INTEGER | PRIMARY KEY |
| `nama_kondisi` | TEXT | NOT NULL |

Seed: `1 Segar`, `2 Busuk`.

#### `info_buah`

| Kolom | Tipe | Constraint |
|---|---|---|
| `id_info` | INTEGER | PRIMARY KEY |
| `id_buah` | INTEGER | NOT NULL, FK → `buah(id_buah)` |
| `id_kondisi` | INTEGER | NOT NULL, FK → `kondisi(id_kondisi)` |
| `label_model` | TEXT | NOT NULL, UNIQUE |
| `saran` | TEXT | — |

Seed 6 baris, satu per label model:

| id_info | buah | kondisi | label_model |
|---|---|---|---|
| 1 | Apel | Segar | `freshapples` |
| 2 | Pisang | Segar | `freshbanana` |
| 3 | Jeruk | Segar | `freshoranges` |
| 4 | Apel | Busuk | `rottenapples` |
| 5 | Pisang | Busuk | `rottenbanana` |
| 6 | Jeruk | Busuk | `rottenoranges` |

#### `riwayat_scan`

| Kolom | Tipe | Constraint |
|---|---|---|
| `id_scan` | INTEGER | PRIMARY KEY AUTOINCREMENT |
| `id_pengguna` | TEXT | nullable (baris legacy), indexed |
| `id_info` | INTEGER | NOT NULL, FK → `info_buah(id_info)` |
| `path_foto` | TEXT | — |
| `akurasi` | REAL | — |
| `sumber` | TEXT | "kamera" / "galeri" |
| `tanggal_scan` | TEXT | format `yyyy-MM-dd HH:mm:ss` |

Index: `idx_riwayat_pengguna ON riwayat_scan(id_pengguna)`.

### 7.2 Relasi

```mermaid
erDiagram
    BUAH ||--o{ INFO_BUAH : "id_buah"
    KONDISI ||--o{ INFO_BUAH : "id_kondisi"
    INFO_BUAH ||--o{ RIWAYAT_SCAN : "id_info"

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
        TEXT label_model UK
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

**Relasi ke pengguna:** `riwayat_scan.id_pengguna` adalah **logical foreign key** ke Firebase UID. Tidak ada tabel `user` dan tidak ada FK database, karena Firebase adalah sumber identitas eksternal. Status: **IMPLEMENTED sebagai filter aplikasi, NOT IMPLEMENTED sebagai constraint database**.

### 7.3 Query dan DAO

`RiwayatDao`:

- `insert(scan, uid)` → `INSERT` dengan `ContentValues`; mengembalikan `-1` jika UID kosong.
- `getAll(uid)` → delegasi ke `filter(uid, 0, 0, null, null)`.
- `filter(uid, idBuah, idKondisi, dari, sampai)` → `SELECT` join 3 tabel, selalu `WHERE r.id_pengguna = ?`, filter opsional buah/kondisi/tanggal, `ORDER BY r.tanggal_scan DESC, r.id_scan DESC`.
- `getById(idScan, uid)` → `SELECT ... WHERE r.id_scan = ? AND r.id_pengguna = ?`.
- `delete(idScan, uid)` → `DELETE ... WHERE id_scan = ? AND id_pengguna = ?`.
- `deleteAll(uid)` → `DELETE ... WHERE id_pengguna = ?`.
- `hitungStatistik(uid)` → `GROUP BY k.nama_kondisi`.
- `totalScan(uid)` → `COUNT(*)`.
- `buahTerbanyak(uid)` → `GROUP BY b.id_buah ORDER BY jumlah DESC LIMIT 1`.
- `hitungPerBuah(uid)` → `GROUP BY b.id_buah`.

`InfoBuahDao`:

- `getByLabel(label)` → join `info_buah` + `buah` + `kondisi` dengan `WHERE i.label_model = ?`.
- `getDaftarBuah()` → semua buah urut nama.
- `getDaftarKondisi()` → semua kondisi urut id.

### 7.4 Penyimpanan & pengambilan

- Foto disimpan sebagai JPEG kualitas 90 di `filesDir/foto/foto_<timestamp>.jpg` oleh `ImageUtils.simpanFoto()`.
- `LoadingActivity` menyimpan foto **sebelum** insert DB. Jika insert gagal, foto dihapus kembali.
- Path absolut disimpan di `riwayat_scan.path_foto`.
- Foto dibaca dengan `BitmapFactory` + `inSampleSize` (thumbnail 200 px, detail 1000 px, hasil 1024 px).
- **Tidak ada** pembersihan file saat baris riwayat dihapus.

---

## 8. Data Flow Diagram

### 8.1 DFD Level 0 (Context Diagram)

```mermaid
flowchart LR
    P[Pengguna] -->|Kredensial, foto, aksi| S((FreshCheck))
    S -->|Hasil klasifikasi, riwayat, statistik| P
    S <-->|Registrasi, login, logout, reset| F[Firebase Authentication]
    S <-->|Ambil foto / pilih gambar| O[Sistem Android]
    S -->|Baca/tulis| D[(SQLite)]
    S -->|Simpan/baca| G[(Foto internal)]
    S -->|Muat| M[(Model & label)]
```

### 8.2 DFD Level 1

```mermaid
flowchart TB
    P[Pengguna]

    P1((1. Autentikasi))
    P2((2. Scan & Analisis))
    P3((3. Riwayat))
    P4((4. Statistik))
    P5((5. Profil))

    D1[(D1 Firebase User)]
    D2[(D2 info_buah)]
    D3[(D3 riwayat_scan)]
    D4[(D4 Foto)]
    D5[(D5 model.tflite & labels.txt)]

    P -->|kredensial| P1
    P1 <-->|verify/create| D1
    P1 -->|status login| P

    P -->|foto| P2
    P2 -->|baca model| D5
    P2 -->|lookup label| D2
    P2 -->|simpan baris| D3
    P2 -->|simpan file| D4
    P2 -->|hasil| P

    P -->|buka| P3
    P3 -->|SELECT by UID| D3
    P3 -->|tampilkan| P

    P -->|buka| P4
    P4 -->|agregasi by UID| D3
    P4 -->|tampilkan| P

    P -->|buka| P5
    P5 <-->|update nama / logout| D1
```

### 8.3 DFD Level 2 — Proses Scan

```mermaid
flowchart LR
    P[Pengguna] -->|1 pilih foto| C[2.1 Ambil Uri]
    C -->|Uri| D[2.2 Decode + EXIF]
    D -->|Bitmap max 1024| E[2.3 Resize 128x128]
    E -->|float RGB 0-255| F[2.4 Inference TFLite]
    F -->|6 probabilitas| G[2.5 Argmax + label]
    G -->|label_model| H[2.6 Lookup info_buah]
    H -->|id_info, saran| I[2.7 Simpan foto + riwayat]
    I -->|path_foto| J[2.8 Tampilkan hasil]
    J -->|UI| P
    I -->|INSERT| DB[(riwayat_scan)]
    I -->|JPEG| FS[(files/foto)]
    F -->|baca| MD[(model.tflite)]
```

---

## 9. Image Processing Architecture

### 9.1 Alur lengkap

1. **Sumber gambar**
   - Kamera: `TakePicture` menulis ke `cacheDir/kamera/foto_<timestamp>.jpg` lewat `FileProvider`.
   - Galeri: `PickVisualMedia` mengembalikan content Uri.
2. **Pengiriman ke Loading** — `MainActivity.bukaHasil(uri, sumber)`.
3. **Decode** — `ImageUtils.uriKeBitmap()`:
   - `inJustDecodeBounds` untuk membaca dimensi.
   - `inSampleSize` dihitung agar sisi terpanjang ≤ 1024.
   - Decode ulang dengan sample size.
   - Baca EXIF orientation, putar 90/180/270 jika perlu.
4. **Resize model** — `Bitmap.createScaledBitmap(bitmap, 128, 128, true)`.
5. **Preprocessing** — `getPixels`, lalu untuk setiap piksel:
   - `R = (p >> 16) & 0xFF`
   - `G = (p >> 8) & 0xFF`
   - `B = p & 0xFF`
   - Ditulis sebagai `float` **0–255**, urutan NHWC.
6. **Inference** — `interpreter.run(input, keluaran)`.
7. **Output** — `float[1][6]`, diambil indeks dengan nilai tertinggi.
8. **Label** — `labels.get(terbaik)`; urutan label harus sama dengan urutan output model.
9. **Lookup DB** — `InfoBuahDao.getByLabel(label)` → nama buah, kondisi, saran.
10. **Confidence** — nilai softmax `keluaran[0][terbaik]` (0–1), ditampilkan sebagai persen.
11. **Pengiriman hasil** — extra ke `HasilActivity`.
12. **Penyimpanan** — foto JPEG + baris `riwayat_scan` dengan UID.

### 9.2 Kesesuaian preprocessing

| Aspek | Nilai di kode | Catatan |
|---|---|---|
| Ukuran input | `interpreter.getInputTensor(0).shape()[1]` = 128 | Diambil dinamis dari model |
| Layout | NHWC (H×W×3) | Sesuai buffer per piksel |
| Tipe | FLOAT32 | `ByteBuffer.allocateDirect(4 * 128 * 128 * 3)` |
| Rentang nilai | 0–255 | Komentar kode menyatakan normalisasi ada di dalam model |
| Normalisasi | Tidak dilakukan di Java | Konsisten dengan asumsi model |
| Output | `[1,6]` FLOAT32 | Softmax (audit model sebelumnya) |
| Argmax | Manual loop | Mengambil probabilitas tertinggi |

**Catatan:** kode Java **tidak** melakukan normalisasi 0–1. Ini benar hanya jika model memang dilatih dengan input 0–255. Audit model sebelumnya menyimpulkan hal ini konsisten. Namun tanpa training script, kesesuaian penuh tidak dapat dibuktikan ulang dari repo ini. Status: **IMPLEMENTED, perlu verifikasi training pipeline**.

### 9.3 Komunikasi Java ↔ TFLite ↔ SQLite

- `ClassifierHelper` hanya bergantung pada `Interpreter` dan `ImageUtils`; tidak tahu SQLite.
- `LoadingActivity` adalah orkestrator: memanggil `ClassifierHelper`, lalu `InfoBuahDao`, lalu `RiwayatDao`.
- Tidak ada layer domain terpisah; orkestrasi berada di Activity.

---

## 10. TensorFlow Lite Inference Flow

```mermaid
sequenceDiagram
    participant M as MainActivity
    participant L as LoadingActivity
    participant IU as ImageUtils
    participant CH as ClassifierHelper
    participant T as TFLite Interpreter
    participant ID as InfoBuahDao
    participant RD as RiwayatDao

    M->>L: Intent(uri, sumber)
    L->>IU: uriKeBitmap(uri)
    IU-->>L: Bitmap (EXIF corrected, max 1024)
    L->>CH: new ClassifierHelper(context)
    CH->>CH: muat labels.txt + model.tflite
    L->>CH: klasifikasi(bitmap)
    CH->>IU: resizeBitmap(128)
    CH->>T: run(float[1,128,128,3])
    T-->>CH: float[1,6]
    CH-->>L: HasilKlasifikasi(label, akurasi)
    L->>ID: getByLabel(label)
    ID-->>L: InfoBuah
    L->>IU: simpanFoto(bitmap)
    IU-->>L: path
    L->>RD: insert(RiwayatScan, uid)
    RD-->>L: id
    L->>L: tunggu sisa durasi 5,5 detik
    L->>L: startActivity(HasilActivity)
```

**Detail penting**

- Model dimuat **setiap scan** (`new ClassifierHelper`), tidak di-cache di Application.
- `Interpreter` ditutup di `finally` (`classifier.tutup()`), termasuk saat error.
- `klasifikasi()` dan `tutup()` memakai `synchronized`.
- Jika jumlah label ≠ jumlah output model, constructor melempar `IOException`.
- Jika label hasil tidak ada di `info_buah`, Loading menampilkan error dan tidak menyimpan riwayat.
- Delay 5,5 detik hanya menahan navigasi; tidak memperlambat inferensi.

---

## 11. Application Navigation Flow

```mermaid
flowchart TD
    S[Splash] -->|login| M[Main]
    S -->|belum| L[Login]
    L --> R[Register]
    L --> F[Forgot Password]
    R --> M
    F --> L
    M --> K[Kamera]
    M --> G[Galeri]
    K --> LD[Loading]
    G --> LD
    LD --> H[Hasil]
    LD --> E[Error]
    H --> M
    H --> RW[Riwayat]
    M --> RW
    M --> ST[Statistik]
    M --> PD[Panduan]
    M --> PR[Profile]
    RW --> DT[Detail Riwayat]
    DT --> RW
    PR --> L
```

**Catatan navigasi**

- `LoginActivity`, `RegisterActivity`, `MainActivity`, `ProfileActivity` memakai `FLAG_ACTIVITY_NEW_TASK | FLAG_ACTIVITY_CLEAR_TASK` saat berpindah ke halaman auth/home, sehingga back stack dibersihkan.
- `HasilActivity` tidak `finish()` saat membuka Riwayat, sehingga Back dari Riwayat kembali ke Hasil.
- `LoadingActivity` `finish()` setelah membuka Hasil, sehingga Back dari Hasil kembali ke Main.
- `btnScanLagi` di Hasil hanya `finish()`.
- Bottom navigation di Main bukan komponen navigasi persisten; setiap item membuka Activity baru. Penanda aktif hanya berlaku di Main dan di-reset ke Home pada `onResume()`.

---

## 12. Security Architecture

### 12.1 Yang sudah diterapkan

| Aspek | Implementasi | Status |
|---|---|---|
| Password | Hanya dikirim ke Firebase; tidak disimpan lokal/log | IMPLEMENTED |
| Session | Firebase SDK persistence default | IMPLEMENTED |
| Isolasi riwayat | Semua query `RiwayatDao` wajib UID + `WHERE id_pengguna = ?` | IMPLEMENTED |
| Legacy data | Baris `id_pengguna NULL` tidak pernah ditampilkan | IMPLEMENTED |
| Activity export | Semua `exported="false"` kecuali Splash (launcher) | IMPLEMENTED |
| FileProvider | Hanya `cache/kamera/`, `exported=false`, `grantUriPermissions=true` | IMPLEMENTED |
| Izin kamera | Tidak meminta `CAMERA`; memakai aplikasi kamera eksternal | IMPLEMENTED |
| Izin galeri | Photo Picker, tanpa izin storage | IMPLEMENTED |
| Input auth | Regex email, password min 8, konfirmasi | IMPLEMENTED |
| Reset password | Pesan generik untuk mengurangi enumeration | IMPLEMENTED |
| Backup | DB + foto dikecualikan dari cloud backup/device transfer | IMPLEMENTED (parsial) |
| Jaringan | Firebase memakai TLS; cleartext default nonaktif untuk targetSdk modern | IMPLEMENTED |
| INTERNET permission | Dideklarasikan oleh `firebase-auth` AAR dan digabung manifest | IMPLEMENTED (implisit) |

### 12.2 Celah / keterbatasan

| Aspek | Kondisi | Status |
|---|---|---|
| Enkripsi SQLite | Tidak ada (plaintext) | NOT IMPLEMENTED |
| Enkripsi foto | Tidak ada; file internal private, tetapi bisa dibaca di perangkat root | NOT IMPLEMENTED |
| Backup SharedPreferences | Tidak dikecualikan; token/sesi Firebase berpotensi ikut backup | PARTIALLY IMPLEMENTED |
| Verifikasi email | Tidak ada | NOT IMPLEMENTED |
| Hapus akun | Tidak ada | NOT IMPLEMENTED |
| Re-authentication | Tidak ada untuk operasi sensitif | NOT IMPLEMENTED |
| Rate limiting client | Tidak ada; hanya mengandalkan Firebase | NOT IMPLEMENTED |
| Validasi panjang input | Tidak ada batas maksimum nama/email | NOT IMPLEMENTED |
| Auth guard terpusat | Guard diduplikasi per Activity; Panduan tanpa guard | PARTIALLY IMPLEMENTED |
| Logout cleanup | Riwayat/foto tetap di perangkat | BY DESIGN, perlu kebijakan privasi |
| API key | Ada di `google-services.json` (normal); perlu pembatasan di Firebase Console | RECOMMENDED |
| Certificate pinning | Tidak ada | RECOMMENDED |
| Root/tamper detection | Tidak ada | RECOMMENDED |
| Crash/analytics | Tidak ada | RECOMMENDED |

**Kesimpulan keamanan:** fondasi autentikasi dan isolasi data per-UID sudah benar untuk aplikasi lokal. Risiko utama bukan pada Firebase, tetapi pada **data at-rest** (SQLite/foto plaintext), **backup sesi**, dan **tidak adanya verifikasi email/hapus akun**.

---

## 13. Performance Analysis

| Aspek | Implementasi | Penilaian |
|---|---|---|
| Inference thread | `ExecutorService` single thread di `LoadingActivity` | Baik |
| Decode gambar | Background thread yang sama | Baik |
| UI freeze | Tidak ada pekerjaan berat di main thread saat scan | Baik |
| Insert DB | Background thread | Baik |
| Query Riwayat/Statistik/Detail | Main thread | Risiko jank jika data besar |
| Thumbnail RecyclerView | Decode sinkron di `onBindViewHolder`, tanpa cache | **Risiko jank** |
| Adapter refresh | `notifyDataSetChanged()` | Kurang efisien |
| Bitmap model | Decode max 1024, resize 128, recycle hasil resize | Baik |
| Bitmap hasil | Dimuat 1024 dari file | Wajar |
| Bitmap thumbnail | Dimuat 200 dari file, tanpa cache | Boros I/O |
| Interpreter lifecycle | Dibuat per scan, ditutup di `finally` | Aman, tetapi ada overhead |
| Model cache | Tidak ada | Bisa dioptimalkan |
| Memory leak | Tidak ditemukan leak besar; singleton memakai application context | Baik |
| Process death saat scan | Tidak ada state restoration; hasil bisa hilang | Perlu perbaikan |
| Handler callback | Dihapus di `onDestroy` | Baik |
| Executor | `shutdownNow()` di `onDestroy` | Baik, tetapi inferensi native tidak selalu bisa diinterupsi |
| SQLite index | Hanya `id_pengguna` | Cukup untuk data kecil |
| Query efisiensi | Join 3 tabel, filter UID, order tanggal | Wajar |
| Firebase failure | Ditangani dengan pesan; tanpa retry | Cukup |
| Offline | Login gagal dengan pesan; SQLite tetap jalan | Cukup |

**Catatan lifecycle**

- Orientasi dikunci portrait di Main, Login, Register, Forgot, Profile, Loading, Hasil, Statistik.
- **Tidak** dikunci di Riwayat, Detail, Panduan, Splash.
- `RiwayatActivity` dan `StatistikActivity` memuat ulang di `onResume`, sehingga data segar setelah kembali dari Detail.
- `LoadingActivity` memblokir Back selama proses; setelah error/selesai Back normal.
- `MainActivity.bersihkanCacheKamera()` di `onCreate` berpotensi menghapus file kamera sebelum hasil diterima jika Activity dibuat ulang saat kamera terbuka.

---

## 14. Identified Issues

### Kritis / Fungsional

| # | Temuan | File | Dampak | Status |
|---|---|---|---|---|
| 1 | Filter dan pencarian Riwayat tidak terhubung | `activity_riwayat.xml`, `RiwayatActivity.java`, `RiwayatDao.filter()` | UI ada tetapi tidak berfungsi | PARTIALLY |
| 2 | Hapus riwayat tidak menghapus file foto | `RiwayatDao.java`, `DetailRiwayatActivity.java`, `RiwayatActivity.java` | File orphan, storage membengkak | BUG |
| 3 | Cache kamera dibersihkan di `onCreate` | `MainActivity.java` | Foto bisa terhapus sebelum diproses jika Activity recreate | BUG (edge case) |
| 4 | `uriFotoKamera` tidak disimpan saat recreate | `MainActivity.java` | Hasil kamera hilang diam-diam setelah process death | BUG (edge case) |
| 5 | Sesi Firebase berpotensi ikut backup | `backup_rules.xml`, `data_extraction_rules.xml` | Token/sesi dapat berpindah perangkat | PARTIALLY |

### Performa

| # | Temuan | File | Dampak |
|---|---|---|---|
| 7 | Thumbnail didecode di main thread | `RiwayatAdapter.java` | Scroll tersendat |
| 8 | Tidak ada cache thumbnail | `RiwayatAdapter.java` | I/O berulang |
| 9 | `notifyDataSetChanged()` | `RiwayatAdapter.java` | Rebind seluruh item |
| 10 | Query DB di main thread | `RiwayatActivity`, `StatistikActivity`, `DetailRiwayatActivity` | Jank pada data besar |
| 11 | Model dimuat ulang tiap scan | `LoadingActivity.java` | Overhead loading |
| 12 | Bitmap hasil tidak di-recycle eksplisit | `LoadingActivity.java` | Tekanan memori sementara |

### UI / Konsistensi

| # | Temuan | File |
|---|---|---|
| 13 | Teks UI hardcoded, bukan `strings.xml` | hampir semua layout |
| 14 | Warna hardcoded di Java/layout | `MainActivity`, `HasilActivity`, `RiwayatAdapter`, `activity_main.xml` |
| 15 | Tema DayNight tetapi tanpa `values-night` | `themes.xml` |
| 16 | Orientasi tidak konsisten | Riwayat, Detail, Panduan |
| 17 | Edge-to-edge tidak konsisten | hanya Main dan Hasil memakai `enableEdgeToEdge` |
| 18 | `layoutKosong` tidak dipakai | `activity_riwayat.xml` |
| 19 | Komentar layout statistik menyebut "placeholder" padahal sudah dinamis | `activity_statistik.xml` |
| 20 | `mlModelBinding = true` tidak dipakai | `app/build.gradle.kts` |
| 21 | `exifinterface` dideklarasikan dua kali (1.4.2 dan 1.3.7) | `app/build.gradle.kts` |

### Arsitektur

| # | Temuan |
|---|---|
| 23 | Tidak ada ViewModel/Repository; orkestrasi di Activity |
| 24 | Auth guard duplikat di banyak Activity |
| 25 | Tidak ada abstraksi data source (semua langsung DAO) |
| 26 | Tidak ada dependency injection |
| 27 | Tidak ada unit/integration test nyata |

---

## 15. Architecture Improvement Recommendations

Prioritas berdasarkan dampak.

### P1 — Perbaikan fungsional & data

1. **Hubungkan filter Riwayat**
   - Beri ID pada `TextInputEditText` pencarian.
   - Pasang `doOnTextChanged`/`TextWatcher` untuk memanggil `RiwayatDao.filter()`.
   - Pasang listener pada `chipSemua`, `chipSegar`, `chipBusuk`.
   - Gunakan `ChipGroup` dengan `singleSelection=true`.
2. **Hapus file foto saat hapus riwayat**
   - Ambil `path_foto` sebelum delete.
   - Panggil `ImageUtils.hapusFoto(path)` setelah delete sukses.
   - Untuk `deleteAll`, query semua path milik UID lalu hapus file.
   - Tambahkan pembersihan orphan saat startup (opsional).
3. **Perbaiki lifecycle kamera**
   - Pindahkan `bersihkanCacheKamera()` ke `onResume` setelah hasil diproses, atau jadwalkan pembersihan file lama (> 1 jam).
   - Simpan `uriFotoKamera` di `onSaveInstanceState`.
4. **Amankan backup**
   - Set `android:allowBackup="false"`, atau
   - Tambahkan `<exclude domain="sharedpref" path="." />` pada kedua file aturan backup.

### P2 — Performa

5. **Thumbnail asinkron + cache**
   - Gunakan Glide/Coil, atau `LruCache` + `Executor` + placeholder.
   - Hindari decode di `onBindViewHolder`.
6. **Pindahkan query DB ke background**
   - Gunakan `ExecutorService`/`AsyncTask` alternatif, atau `LiveData` + `Executor` jika nanti memakai ViewModel.
7. **Cache Interpreter**
   - Simpan `ClassifierHelper` di level Application/ViewModel, tutup saat proses aplikasi berakhir.
8. **Gunakan `DiffUtil`** untuk adapter.

### P3 — Arsitektur

9. **Tambahkan ViewModel + Repository**
   - `ScanRepository`, `HistoryRepository`, `AuthRepository`.
   - ViewModel menyimpan state loading/error/result.
   - Activity hanya mengamati state.
10. **Pusatkan auth guard**
    - `BaseActivity` atau `AuthGuard` utility.
11. **Tambahkan interface DAO**
    - Memudahkan testing dan penggantian sumber data.
12. **Tambahkan DI ringan** (manual factory atau Hilt jika disetujui).

### P4 — Keamanan & privasi

13. **Verifikasi email** setelah registrasi.
14. **Fitur hapus akun** (Firebase `delete()` + hapus data lokal UID tersebut).
15. **Enkripsi at-rest** (SQLCipher untuk DB, EncryptedFile untuk foto) bila diperlukan.
16. **Batasi API key** di Firebase Console (package name + SHA-1).
17. **Kebijakan retensi** foto/riwayat.
18. **Jangan tampilkan detail error internal** ke pengguna di production.

### P5 — Kualitas & dokumentasi

19. **Pindahkan teks ke `strings.xml`** dan warna ke `colors.xml`.
20. **Tambahkan `values-night`** atau kunci aplikasi ke light mode.
21. **Samakan orientasi dan edge-to-edge** di semua Activity.
22. **Hapus dependensi/konfigurasi redundan** (`exifinterface` ganda, `mlModelBinding` jika tidak dipakai).
23. **Tambahkan test**:
    - Unit test `hitungSampleSize`, mapping label, parsing tanggal.
    - Instrumentation test DAO dengan in-memory DB.
    - UI test alur login → scan → riwayat.
24. **Tambahkan crash reporting** (mis. Crashlytics) bila diizinkan.

---

## 16. Appendix — Evidence Index

File yang dibaca untuk audit ini:

**Java (25)**
`SplashActivity`, `LoginActivity`, `RegisterActivity`, `ForgotPasswordActivity`, `MainActivity`, `LoadingActivity`, `HasilActivity`, `RiwayatActivity`, `DetailRiwayatActivity`, `StatistikActivity`, `ProfileActivity`, `PanduanActivity`, `adapter/RiwayatAdapter`, `database/DatabaseHelper`, `database/InfoBuahDao`, `database/RiwayatDao`, `helper/AuthManager`, `helper/ClassifierHelper`, `helper/ImageUtils`, `model/Buah`, `model/Kondisi`, `model/InfoBuah`, `model/RiwayatScan`, `model/RiwayatItem`, `model/HasilKlasifikasi`.

**XML**
`AndroidManifest.xml`, `activity_splash`, `activity_login`, `activity_register`, `activity_forgot_password`, `activity_main`, `activity_loading`, `activity_hasil`, `activity_riwayat`, `activity_detail_riwayat`, `activity_statistik`, `activity_profile`, `activity_panduan`, `item_riwayat`, `values/colors`, `values/strings`, `values/themes`, `values/styles`, `xml/file_paths`, `xml/backup_rules`, `xml/data_extraction_rules`.

**Konfigurasi**
`app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`, `gradle/libs.versions.toml`, `app/google-services.json` (field project/package/API key), `app/src/main/assets/labels.txt`.

**Catatan verifikasi**
- `INTERNET` dan `ACCESS_NETWORK_STATE` tidak ditulis di manifest aplikasi, tetapi dideklarasikan oleh `firebase-auth` AAR dan digabung saat manifest merger.
- Model TFLite tidak dibaca ulang secara biner pada audit ini; detail input/output mengacu pada audit model sebelumnya dan validasi kode `ClassifierHelper`.
- Tidak ada pengujian runtime karena `adb`/emulator tidak tersedia.

---

*Dokumen ini bersifat read-only terhadap kode aplikasi. Tidak ada file source, layout, database, model, atau konfigurasi yang diubah.*
