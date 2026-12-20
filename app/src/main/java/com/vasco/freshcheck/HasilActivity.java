package com.vasco.freshcheck;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.vasco.freshcheck.database.InfoBuahDao;
import com.vasco.freshcheck.helper.AuthManager;
import com.vasco.freshcheck.helper.ImageUtils;
import com.vasco.freshcheck.model.HasilKlasifikasi;
import com.vasco.freshcheck.model.InfoBuah;

/**
 * Halaman hasil prediksi.
 *
 * Activity ini hanya menampilkan hasil yang sudah disiapkan oleh
 * LoadingActivity (label, akurasi, dan path foto). Desain halaman
 * tidak berubah.
 */
public class HasilActivity extends AppCompatActivity {

    public static final String EXTRA_LABEL_MODEL = "label_model";
    public static final String EXTRA_AKURASI = "akurasi";
    public static final String EXTRA_PATH_FOTO = "path_foto";

    private static final float BATAS_YAKIN = 0.60f;

    private static final int WARNA_SEGAR = Color.parseColor("#2E7D32");
    private static final int WARNA_BUSUK = Color.parseColor("#C62828");

    private ImageView imgFoto;
    private ProgressBar progress;
    private ProgressBar progressAkurasi;

    private TextView tvBuah;
    private TextView tvKondisi;
    private TextView tvAkurasi;
    private TextView tvSaran;
    private TextView tvPeringatan;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Halaman hasil hanya untuk pengguna yang sudah login.
        if (!AuthManager.getInstance().sudahLogin()) {
            Toast.makeText(this, "Sesi login tidak ditemukan. Silakan login kembali.",
                    Toast.LENGTH_SHORT).show();

            Intent intent = new Intent(this, LoginActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            startActivity(intent);
            finish();
            return;
        }

        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);

        WindowCompat.enableEdgeToEdge(getWindow());

        setContentView(R.layout.activity_hasil);

        View root = findViewById(R.id.main);

        ViewCompat.setOnApplyWindowInsetsListener(root, (v, insets) -> {
            Insets systemBars = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
            );

            v.setPadding(
                    systemBars.left,
                    systemBars.top,
                    systemBars.right,
                    systemBars.bottom
            );

            return insets;
        });

        // Menghubungkan komponen XML
        imgFoto = findViewById(R.id.imgFoto);

        progress = findViewById(R.id.progress);
        progressAkurasi = findViewById(R.id.progressAkurasi);

        tvBuah = findViewById(R.id.tvBuah);
        tvKondisi = findViewById(R.id.tvKondisi);
        tvAkurasi = findViewById(R.id.tvAkurasi);
        tvSaran = findViewById(R.id.tvSaran);
        tvPeringatan = findViewById(R.id.tvPeringatan);

        Button btnScanLagi = findViewById(R.id.btnScanLagi);
        Button btnLihatRiwayat = findViewById(R.id.btnLihatRiwayat);

        // Tombol scan kembali
        btnScanLagi.setOnClickListener(v -> finish());

        // Tombol melihat riwayat
        btnLihatRiwayat.setOnClickListener(v -> {
            startActivity(new Intent(
                    HasilActivity.this,
                    RiwayatActivity.class
            ));
        });

        tampilkanHasilSiap();
    }

    // Mengambil hasil yang sudah diproses LoadingActivity lalu menampilkannya.
    private void tampilkanHasilSiap() {
        String label = getIntent().getStringExtra(EXTRA_LABEL_MODEL);
        String pathFoto = getIntent().getStringExtra(EXTRA_PATH_FOTO);
        float akurasi = getIntent().getFloatExtra(EXTRA_AKURASI, 0f);

        if (label == null || label.trim().isEmpty()
                || pathFoto == null || pathFoto.trim().isEmpty()) {
            tampilkanError("Data hasil prediksi tidak lengkap.");
            return;
        }

        InfoBuah info = new InfoBuahDao(this).getByLabel(label);

        if (info == null) {
            tampilkanError("Label model \"" + label + "\" tidak ditemukan di database.");
            return;
        }

        Bitmap bitmap = ImageUtils.muatBitmapDariPath(pathFoto, 1024);

        if (bitmap == null) {
            tampilkanError("Foto hasil tidak dapat dibuka.");
            return;
        }

        tampilkanHasil(info, new HasilKlasifikasi(label, akurasi), bitmap);
    }

    // Menampilkan hasil klasifikasi
    private void tampilkanHasil(
            InfoBuah info,
            HasilKlasifikasi hasil,
            Bitmap bitmap
    ) {

        progress.setVisibility(View.GONE);

        // Menampilkan gambar
        imgFoto.setImageBitmap(bitmap);

        // Nama buah berdasarkan database
        tvBuah.setText(info.getNamaBuah());

        // Kondisi buah berdasarkan database
        String kondisi = info.getNamaKondisi();

        tvKondisi.setText(kondisi);

        // Warna kondisi
        if ("Busuk".equalsIgnoreCase(kondisi)) {

            tvKondisi.setTextColor(WARNA_BUSUK);

        } else {

            tvKondisi.setTextColor(WARNA_SEGAR);

        }

        // Mengubah nilai akurasi menjadi persen
        int persen = Math.round(
                hasil.getAkurasi() * 100
        );

        persen = Math.max(0, Math.min(100, persen));

        // Menampilkan persentase
        tvAkurasi.setText(persen + "%");

        // Mengatur lingkaran akurasi
        progressAkurasi.setMax(100);
        progressAkurasi.setProgress(persen);

        // Menampilkan saran dari database
        tvSaran.setText(info.getSaran());

        // Peringatan jika confidence rendah
        if (hasil.getAkurasi() < BATAS_YAKIN) {

            tvPeringatan.setVisibility(View.VISIBLE);

        } else {

            tvPeringatan.setVisibility(View.GONE);

        }
    }

    // Menampilkan pesan error
    private void tampilkanError(String pesan) {

        progress.setVisibility(View.GONE);

        progressAkurasi.setProgress(0);

        imgFoto.setImageDrawable(null);

        tvBuah.setText("Terjadi kesalahan");

        tvKondisi.setText("");

        tvAkurasi.setText("-");

        tvSaran.setText(pesan);

        tvPeringatan.setVisibility(View.GONE);
    }
}
