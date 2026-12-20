# FILE_MAP — FreshCheck

Peta file 1 baris per file. Baca ini dulu sebelum `ls -R`.

## Java — `app/src/main/java/com/vasco/freshcheck/`

### Root (Activity / entry point)
- `MainActivity.java` — launcher; tombol kamera/galeri, ambil foto via FileProvider, navigasi ke Hasil/Riwayat/Panduan/Statistik, lock portrait.
- `HasilActivity.java` — terima Uri foto + extra `EXTRA_SUMBER`, jalankan `ClassifierHelper`, tampilkan hasil & saran, simpan ke DB, tombol ke Riwayat.
- `RiwayatActivity.java` — daftar riwayat pakai `RiwayatAdapter` + filter (buah/kondisi/tanggal), buka `DetailRiwayatActivity` dengan extra `idScan`.
- `DetailRiwayatActivity.java` — tampilkan detail 1 scan berdasarkan extra `idScan`, hapus item + file foto.
- `PanduanActivity.java` — STUB (`public class PanduanActivity {}`), belum extends Activity, belum dipakai.
- `StatistikActivity.java` — STUB (`public class StatistikActivity {}`), belum extends Activity, belum dipakai.

### `adapter/`
- `RiwayatAdapter.java` — RecyclerView.Adapter untuk `item_riwayat`; thumbnail 200px, warna segar `#2E7D32` / busuk `#C62828`, callback `OnItemClickListener`.

### `database/`
- `DatabaseHelper.java` — singleton SQLiteOpenHelper `freshcheck.db` v1; buat tabel `buah`, `kondisi`, `info_buah`, `riwayat_scan`; seed data awal; foreign key via `onConfigure`.
- `InfoBuahDao.java` — `getByLabel(label)`, `getDaftarBuah()`, `getDaftarKondisi()` (JOIN buah+kondisi).
- `RiwayatDao.java` — `insert`, `getAll`, `filter(idBuah,idKondisi,dari,sampai)`, `getById`, `delete`, `deleteAll`, `hitungStatistik`; urut `tanggal_scan DESC`.

### `helper/`
- `ClassifierHelper.java` — load `assets/model.tflite` + `labels.txt`, input 128x128, `klasifikasi(Bitmap)` → `HasilKlasifikasi`, `tutup()`.
- `ImageUtils.java` — `uriKeBitmap` (rotate EXIF), `resizeBitmap`, `simpanFoto` ke storage, `hapusFoto`, `muatBitmapDariPath` (sample size, maks 1024).

### `model/`
- `Buah.java` — POJO buah: `idBuah`, `namaBuah`.
- `Kondisi.java` — POJO kondisi: `idKondisi`, `namaKondisi`.
- `InfoBuah.java` — POJO info: `idInfo`, `idBuah`, `idKondisi`, `labelModel`, `saran`, `namaBuah`, `namaKondisi`.
- `RiwayatScan.java` — entitas scan: `idScan`, `idInfo`, `pathFoto`, `akurasi`, `sumber`, `tanggalScan`.
- `RiwayatItem.java` — DTO hasil JOIN untuk list/detail: `idScan`, `pathFoto`, `namaBuah`, `namaKondisi`, `akurasi`, `sumber`, `tanggalScan`, `saran`.
- `HasilKlasifikasi.java` — immutable hasil inferensi: `labelModel`, `akurasi`.

## Layout — `app/src/main/res/layout/`
- `activity_main.xml` — layar utama: tombol kamera/galeri + menu navigasi.
- `activity_hasil.xml` — layar hasil: foto, label, akurasi, saran, tombol simpan/riwayat.
- `activity_riwayat.xml` — layar riwayat: RecyclerView + kontrol filter.
- `activity_detail_riwayat.xml` — layar detail 1 riwayat + tombol hapus.
- `activity_panduan.xml` — layar panduan (layout ada, Activity masih stub).
- `activity_statistik.xml` — layar statistik (layout ada, Activity masih stub).
- `item_riwayat.xml` — item baris riwayat (thumbnail, nama, kondisi, tanggal).

## Konfigurasi & resource penting
- `settings.gradle.kts` — pluginManagement + dependencyResolutionManagement, rootProject `Fresh Check`, `include(":app")`.
- `build.gradle.kts` — top-level; hanya `alias(libs.plugins.android.application) apply false`.
- `app/build.gradle.kts` — namespace/applicationId `com.vasco.freshcheck`, compileSdk 37, minSdk 24, Java 11, `mlModelBinding`, `noCompress tflite`, dependency LiteRT/appcompat/material/exif.
- `gradle/libs.versions.toml` — version catalog (sumber `libs.activity.ktx`, `libs.appcompat`, dll).
- `gradle.properties` — flag Gradle/AndroidX.
- `gradle/wrapper/gradle-wrapper.properties` — versi Gradle (jangan ubah tanpa diminta).
- `app/src/main/AndroidManifest.xml` — MainActivity (launcher), RiwayatActivity, DetailRiwayatActivity, FileProvider `${applicationId}.fileprovider`; `uses-feature` kamera `required=false`; HasilActivity belum terdaftar.
- `app/src/main/assets/labels.txt` — 5 label: freshapples, freshbanana, freshoranges, rottenapples, rottenbanana.
- `app/src/main/assets/model.tflite` — model klasifikasi (binary, jangan dibaca).
- `app/src/main/res/values/colors.xml` — hanya `black`, `white` (warna brand masih hardcoded di Java).
- `app/src/main/res/values/themes.xml` — `Theme.FreshCheck` → `Theme.Material3.DayNight.NoActionBar`.
- `app/src/main/res/values/strings.xml` — string UI.
- `app/src/main/res/xml/file_paths.xml` — path FileProvider untuk foto kamera.
- `app/src/main/res/xml/backup_rules.xml`, `data_extraction_rules.xml` — aturan backup.
