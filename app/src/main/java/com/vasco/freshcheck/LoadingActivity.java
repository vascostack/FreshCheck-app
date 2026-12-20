package com.vasco.freshcheck;

import android.animation.Animator;
import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;

import com.vasco.freshcheck.database.InfoBuahDao;
import com.vasco.freshcheck.database.RiwayatDao;
import com.vasco.freshcheck.helper.AuthManager;
import com.vasco.freshcheck.helper.ClassifierHelper;
import com.vasco.freshcheck.helper.ImageUtils;
import com.vasco.freshcheck.model.HasilKlasifikasi;
import com.vasco.freshcheck.model.InfoBuah;
import com.vasco.freshcheck.model.RiwayatScan;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Halaman Loading Screen khusus.
 *
 * Menerima Uri foto dari MainActivity, menjalankan decode + inferensi
 * TensorFlow Lite + penyimpanan riwayat di background thread, lalu
 * berpindah otomatis ke HasilActivity setelah prediksi benar-benar selesai.
 */
public class LoadingActivity extends AppCompatActivity {

    public static final String EXTRA_SUMBER = "sumber";

    // Durasi tampil minimal Loading Screen (5,5 detik, dalam rentang 5-6 detik).
    // Proses TFLite tetap berjalan apa adanya; ini hanya menahan perpindahan
    // ke halaman hasil bila inferensi selesai lebih cepat dari durasi ini.
    private static final long DURASI_MINIMAL_LOADING_MS = 5500L;

    private View layoutLoadingContent;
    private View layoutError;
    private TextView tvPesanError;

    private AnimatorSet animasiTitik;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private long waktuMulaiLoading;

    // true selama proses decode + inferensi + simpan riwayat belum selesai
    private boolean sedangMemproses = true;

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // Proses prediksi dan riwayat membutuhkan sesi login.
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
        setContentView(R.layout.activity_loading);

        layoutLoadingContent = findViewById(R.id.layoutLoadingContent);
        layoutError = findViewById(R.id.layoutError);
        tvPesanError = findViewById(R.id.tvPesanError);

        Button btnKembali = findViewById(R.id.btnKembali);
        btnKembali.setOnClickListener(v -> finish());

        // Selama proses berjalan, Back tidak boleh membatalkan di tengah jalan.
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (sedangMemproses) {
                    Toast.makeText(
                            LoadingActivity.this,
                            "Sedang menganalisis buah, mohon tunggu.",
                            Toast.LENGTH_SHORT
                    ).show();
                    return;
                }

                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });

        mulaiAnimasiTitik();

        Uri uri = getIntent().getData();

        String sumberIntent = getIntent().getStringExtra(EXTRA_SUMBER);
        String sumber = sumberIntent != null ? sumberIntent : "galeri";

        if (uri == null) {
            tampilkanError("Gambar tidak ditemukan.");
            return;
        }

        waktuMulaiLoading = SystemClock.elapsedRealtime();

        prosesGambar(uri, sumber);
    }

    // Menjalankan seluruh proses di background thread agar UI tidak freeze.
    private void prosesGambar(Uri uri, String sumber) {
        executor.execute(() -> {
            ClassifierHelper classifier = null;

            try {
                // 1. Membaca gambar
                Bitmap bitmap = ImageUtils.uriKeBitmap(LoadingActivity.this, uri);

                if (bitmap == null) {
                    throw new IOException("Gambar tidak dapat dibaca.");
                }

                // 2. Memuat model dan menjalankan inferensi
                classifier = new ClassifierHelper(LoadingActivity.this);

                HasilKlasifikasi hasil = classifier.klasifikasi(bitmap);

                if (hasil == null || hasil.getLabelModel() == null) {
                    throw new IOException("Model tidak menghasilkan label klasifikasi.");
                }

                // 3. Mengambil informasi buah dari database
                InfoBuah info = new InfoBuahDao(LoadingActivity.this)
                        .getByLabel(hasil.getLabelModel());

                if (info == null) {
                    throw new IOException("Label model \"" + hasil.getLabelModel()
                            + "\" tidak ditemukan di database.");
                }

                // 4. Menyimpan foto + riwayat, lalu ambil path foto permanennya
                String pathFoto = simpanRiwayat(info, hasil, bitmap, sumber);

                // 5. Tampilkan hasil setelah durasi loading minimal terpenuhi
                final String labelModel = hasil.getLabelModel();
                final float akurasi = hasil.getAkurasi();

                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }

                    long sisaWaktu = DURASI_MINIMAL_LOADING_MS
                            - (SystemClock.elapsedRealtime() - waktuMulaiLoading);

                    if (sisaWaktu > 0) {
                        handler.postDelayed(
                                () -> bukaHasil(labelModel, akurasi, pathFoto),
                                sisaWaktu
                        );
                    } else {
                        bukaHasil(labelModel, akurasi, pathFoto);
                    }
                });

            } catch (Exception e) {
                String detail = e.getMessage();

                final String pesanError =
                        (detail == null || detail.trim().isEmpty())
                                ? e.getClass().getSimpleName()
                                : detail;

                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        tampilkanError("Gagal menganalisis gambar: " + pesanError);
                    }
                });

            } finally {
                if (classifier != null) {
                    classifier.tutup();
                }
            }
        });
    }

    // Membuka halaman hasil setelah durasi loading minimal terpenuhi.
    private void bukaHasil(String labelModel, float akurasi, String pathFoto) {
        if (isFinishing() || isDestroyed()) {
            return;
        }

        sedangMemproses = false;

        Intent intent = new Intent(LoadingActivity.this, HasilActivity.class);
        intent.putExtra(HasilActivity.EXTRA_LABEL_MODEL, labelModel);
        intent.putExtra(HasilActivity.EXTRA_AKURASI, akurasi);
        intent.putExtra(HasilActivity.EXTRA_PATH_FOTO, pathFoto);

        startActivity(intent);
        finish();
    }

    /**
     * Menyimpan foto dan baris riwayat milik pengguna aktif.
     * Mengembalikan path foto permanen untuk ditampilkan di HasilActivity.
     */
    private String simpanRiwayat(
            InfoBuah info,
            HasilKlasifikasi hasil,
            Bitmap bitmap,
            String sumber
    ) throws IOException {

        String idPengguna = AuthManager.getInstance().uid();

        if (idPengguna == null || idPengguna.trim().isEmpty()) {
            throw new IOException("Sesi login tidak ditemukan. Hasil scan tidak disimpan.");
        }

        String path = ImageUtils.simpanFoto(LoadingActivity.this, bitmap);

        String tanggal = new SimpleDateFormat(
                "yyyy-MM-dd HH:mm:ss",
                Locale.US
        ).format(new Date());

        long id = new RiwayatDao(LoadingActivity.this).insert(
                new RiwayatScan(
                        info.getIdInfo(),
                        path,
                        hasil.getAkurasi(),
                        sumber,
                        tanggal
                ),
                idPengguna
        );

        if (id == -1) {
            ImageUtils.hapusFoto(path);
            throw new IOException("Gagal menyimpan hasil scan ke riwayat.");
        }

        return path;
    }

    // Menampilkan keadaan error dan menghentikan animasi loading.
    private void tampilkanError(String pesan) {
        sedangMemproses = false;

        if (animasiTitik != null) {
            animasiTitik.cancel();
        }

        layoutLoadingContent.setVisibility(View.GONE);
        layoutError.setVisibility(View.VISIBLE);
        tvPesanError.setText(pesan);
    }

    // Animasi titik-titik yang bergerak bergantian.
    private void mulaiAnimasiTitik() {
        View[] titik = {
                findViewById(R.id.dot1),
                findViewById(R.id.dot2),
                findViewById(R.id.dot3)
        };

        Animator[] animasi = new Animator[titik.length];

        for (int i = 0; i < titik.length; i++) {
            ObjectAnimator animator = ObjectAnimator.ofFloat(titik[i], View.ALPHA, 0.25f, 1f);
            animator.setDuration(450);
            animator.setStartDelay(i * 150L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setRepeatMode(ValueAnimator.REVERSE);
            animasi[i] = animator;
        }

        animasiTitik = new AnimatorSet();
        animasiTitik.playTogether(animasi);
        animasiTitik.start();
    }

    @Override
    protected void onDestroy() {
        // Batalkan perpindahan tertunda bila Activity ditutup lebih dulu.
        handler.removeCallbacksAndMessages(null);

        executor.shutdownNow();

        if (animasiTitik != null) {
            animasiTitik.cancel();
        }

        super.onDestroy();
    }
}
