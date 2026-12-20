package com.vasco.freshcheck;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.vasco.freshcheck.helper.AuthManager;

import java.io.File;
import java.util.Locale;

// Halaman utama: mengambil foto dari kamera atau galeri, lalu membuka HasilActivity.
// Juga menjadi pintu masuk ke Riwayat, Statistik, dan Panduan.
public class MainActivity extends AppCompatActivity {

    // Uri file sementara tempat aplikasi kamera menyimpan foto
    private Uri uriFotoKamera;

    private TextView tvAvatarAtas;
    private TextView tvInisial;
    private TextView tvNamaPengguna;
    private TextView tvEmailPengguna;

    // Menu bottom navigation (indeks mengikuti urutan item di layout)
    private static final int MENU_HOME = 0;
    private static final int MENU_RIWAYAT = 1;
    private static final int MENU_STATISTIK = 2;
    private static final int MENU_PROFIL = 3;

    private static final int WARNA_MENU_AKTIF = Color.parseColor("#2E7D32");
    private static final int WARNA_MENU_NONAKTIF = Color.parseColor("#89968B");

    private final int[] idIkonMenu = {
            R.id.tvIkonHome,
            R.id.tvIkonRiwayat,
            R.id.tvIkonStatistik,
            R.id.tvIkonProfil
    };

    private final int[] idLabelMenu = {
            R.id.tvLabelHome,
            R.id.tvLabelRiwayat,
            R.id.tvLabelStatistik,
            R.id.tvLabelProfil
    };

    // Menerima hasil dari aplikasi kamera bawaan HP (true jika foto berhasil diambil)
    private final ActivityResultLauncher<Uri> peluncurKamera = registerForActivityResult(
            new ActivityResultContracts.TakePicture(),
            berhasil -> {
                if (Boolean.TRUE.equals(berhasil) && uriFotoKamera != null) {
                    bukaHasil(uriFotoKamera, "kamera");
                }
            });

    // Menerima foto yang dipilih dari galeri lewat Photo Picker (null jika dibatalkan)
    private final ActivityResultLauncher<PickVisualMediaRequest> peluncurGaleri =
            registerForActivityResult(
                    new ActivityResultContracts.PickVisualMedia(),
                    uri -> {
                        if (uri != null) {
                            bukaHasil(uri, "galeri");
                        }
                    });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // FirebaseAuth adalah sumber kebenaran status login.
        if (!AuthManager.getInstance().sudahLogin()) {
            bukaLogin();
            return;
        }

        // Layar dikunci tegak agar proses scan tidak terulang saat HP diputar
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        Button btnKamera = findViewById(R.id.btnKamera);
        Button btnGaleri = findViewById(R.id.btnGaleri);
        Button btnRiwayat = findViewById(R.id.btnRiwayat);
        Button btnStatistik = findViewById(R.id.btnStatistik);
        Button btnPanduan = findViewById(R.id.btnPanduan);

        tvAvatarAtas = findViewById(R.id.tvAvatarAtas);
        tvInisial = findViewById(R.id.tvInisial);
        tvNamaPengguna = findViewById(R.id.tvNamaPengguna);
        tvEmailPengguna = findViewById(R.id.tvEmailPengguna);

        findViewById(R.id.cardProfil).setOnClickListener(v ->
                bukaMenuBawah(MENU_PROFIL, ProfileActivity.class));

        btnKamera.setOnClickListener(v -> bukaKamera());
        btnGaleri.setOnClickListener(v -> bukaGaleri());
        btnRiwayat.setOnClickListener(v -> bukaMenu(RiwayatActivity.class));
        btnStatistik.setOnClickListener(v -> bukaMenu(StatistikActivity.class));
        btnPanduan.setOnClickListener(v -> bukaMenu(PanduanActivity.class));

        pasangBottomNav();

        bersihkanCacheKamera();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (!AuthManager.getInstance().sudahLogin()) {
            bukaLogin();
            return;
        }

        tampilkanProfilPengguna();
        tandaiMenuAktif(MENU_HOME);
    }

    // Menampilkan nama, email, dan inisial dari FirebaseUser aktif.
    private void tampilkanProfilPengguna() {
        AuthManager auth = AuthManager.getInstance();

        String nama = auth.namaTampilan();
        String email = auth.email();

        String labelNama = nama != null ? nama : "Pengguna FreshCheck";

        tvNamaPengguna.setText(labelNama);
        tvEmailPengguna.setText(email != null ? email : "Email belum tersedia");

        String inisial = inisial(labelNama, email);
        tvAvatarAtas.setText(inisial);
        tvInisial.setText(inisial);
    }

    // Memasang listener bottom navigation sekali saja (hindari duplikasi).
    private void pasangBottomNav() {
        findViewById(R.id.navHome).setOnClickListener(v ->
                bukaMenuBawah(MENU_HOME, null));

        findViewById(R.id.navRiwayat).setOnClickListener(v ->
                bukaMenuBawah(MENU_RIWAYAT, RiwayatActivity.class));

        findViewById(R.id.navStatistik).setOnClickListener(v ->
                bukaMenuBawah(MENU_STATISTIK, StatistikActivity.class));

        findViewById(R.id.navProfil).setOnClickListener(v ->
                bukaMenuBawah(MENU_PROFIL, ProfileActivity.class));
    }

    // tujuan == null berarti menu tersebut adalah halaman yang sedang dibuka (Home).
    private void bukaMenuBawah(int menu, Class<?> tujuan) {
        tandaiMenuAktif(menu);

        if (tujuan == null) {
            return;
        }

        startActivity(new Intent(this, tujuan));
    }

    // Menandai item bottom navigation yang aktif lewat warna ikon & label.
    private void tandaiMenuAktif(int menuAktif) {
        for (int i = 0; i < idIkonMenu.length; i++) {
            int warna = i == menuAktif ? WARNA_MENU_AKTIF : WARNA_MENU_NONAKTIF;

            TextView ikon = findViewById(idIkonMenu[i]);
            TextView label = findViewById(idLabelMenu[i]);

            ikon.setTextColor(warna);
            label.setTextColor(warna);
        }
    }

    private void bukaLogin() {
        Intent intent = new Intent(this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private static String inisial(String nama, String email) {
        String sumber = nama != null && !nama.trim().isEmpty() ? nama.trim()
                : (email != null && !email.trim().isEmpty() ? email.trim() : "?");

        String[] bagian = sumber.split("\\s+");

        String hasil;
        if (bagian.length >= 2 && !bagian[1].isEmpty()) {
            hasil = bagian[0].substring(0, 1) + bagian[1].substring(0, 1);
        } else {
            hasil = sumber.substring(0, 1);
        }

        return hasil.toUpperCase(Locale.getDefault());
    }

    // Membuat file sementara, lalu membuka aplikasi kamera bawaan HP.
    // Memakai kamera bawaan, jadi aplikasi ini tidak memerlukan izin CAMERA.
    private void bukaKamera() {
        File folder = new File(getCacheDir(), "kamera");
        if (!folder.exists() && !folder.mkdirs()) {
            Toast.makeText(this, "Gagal menyiapkan penyimpanan foto", Toast.LENGTH_SHORT).show();
            return;
        }
        File file = new File(folder, "foto_" + System.currentTimeMillis() + ".jpg");
        uriFotoKamera = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", file);

        try {
            peluncurKamera.launch(uriFotoKamera);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, "Aplikasi kamera tidak ditemukan", Toast.LENGTH_SHORT).show();
        }
    }

    // Membuka galeri (Photo Picker) khusus untuk memilih gambar
    private void bukaGaleri() {
        peluncurGaleri.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build());
    }

    // Membuka halaman lain (Riwayat, Statistik, Panduan)
    private void bukaMenu(Class<?> tujuan) {
        startActivity(new Intent(this, tujuan));
    }

    // Membuka LoadingActivity sambil membawa foto dan sumbernya.
    // Uri dikirim lewat setData + izin baca agar LoadingActivity boleh membukanya.
    private void bukaHasil(Uri uri, String sumber) {
        Intent intent = new Intent(this, LoadingActivity.class);
        intent.setData(uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.putExtra(LoadingActivity.EXTRA_SUMBER, sumber);
        startActivity(intent);
    }

    // Menghapus sisa foto sementara dari kamera (salinan permanennya ada di riwayat)
    private void bersihkanCacheKamera() {
        File[] isi = new File(getCacheDir(), "kamera").listFiles();
        if (isi != null) {
            for (File f : isi) {
                //noinspection ResultOfMethodCallIgnored
                f.delete();
            }
        }
    }
}