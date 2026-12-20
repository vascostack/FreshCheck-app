package com.vasco.freshcheck;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.vasco.freshcheck.database.RiwayatDao;
import com.vasco.freshcheck.helper.AuthManager;

import java.util.Map;

// Statistik scan milik akun yang sedang login (filter Firebase UID).
public class StatistikActivity extends AppCompatActivity {

    private TextView tvTotalScan;
    private TextView tvPersenSegar;
    private TextView tvBuahTerbanyak;
    private TextView tvPersenDonut;

    private CircularProgressIndicator progressSegar;
    private LinearLayout layoutBarChart;

    private RiwayatDao riwayatDao;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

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
        setContentView(R.layout.activity_statistik);

        tvTotalScan = findViewById(R.id.tvTotalScan);
        tvPersenSegar = findViewById(R.id.tvPersenSegar);
        tvBuahTerbanyak = findViewById(R.id.tvBuahTerbanyak);
        tvPersenDonut = findViewById(R.id.tvPersenDonut);

        progressSegar = findViewById(R.id.progressSegar);
        layoutBarChart = findViewById(R.id.layoutBarChart);

        riwayatDao = new RiwayatDao(this);
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (riwayatDao != null && AuthManager.getInstance().sudahLogin()) {
            muatStatistik();
        }
    }

    private void muatStatistik() {
        String idPengguna = AuthManager.getInstance().uid();

        int total = riwayatDao.totalScan(idPengguna);
        Map<String, Integer> kondisi = riwayatDao.hitungStatistik(idPengguna);

        Integer jumlahSegar = kondisi.get("Segar");
        int segar = jumlahSegar != null ? jumlahSegar : 0;

        int persen = total > 0 ? Math.round((segar * 100f) / total) : 0;

        tvTotalScan.setText(String.valueOf(total));
        tvPersenSegar.setText(persen + "%");
        tvPersenDonut.setText(persen + "%");
        progressSegar.setProgress(persen);

        String buahTerbanyak = riwayatDao.buahTerbanyak(idPengguna);
        tvBuahTerbanyak.setText(buahTerbanyak != null ? buahTerbanyak : "-");

        tampilkanBarChart(riwayatDao.hitungPerBuah(idPengguna), total);
    }

    private void tampilkanBarChart(Map<String, Integer> data, int total) {
        layoutBarChart.removeAllViews();

        if (data.isEmpty()) {
            TextView kosong = new TextView(this);
            kosong.setText("Belum ada data untuk ditampilkan.");
            kosong.setTextColor(ContextCompat.getColor(this, R.color.teks_secondary));
            kosong.setTextSize(13);
            layoutBarChart.addView(kosong);
            return;
        }

        int warnaPrimary = ContextCompat.getColor(this, R.color.primary);
        int warnaTrack = ContextCompat.getColor(this, R.color.surfaceVariant);
        int warnaTeks = ContextCompat.getColor(this, R.color.teks_primary);

        for (Map.Entry<String, Integer> entri : data.entrySet()) {
            String namaBuah = entri.getKey();
            int jumlah = entri.getValue();
            int persen = total > 0 ? Math.round((jumlah * 100f) / total) : 0;

            LinearLayout baris = new LinearLayout(this);
            baris.setOrientation(LinearLayout.VERTICAL);

            LinearLayout.LayoutParams paramsBaris = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            paramsBaris.bottomMargin = dp(14);
            baris.setLayoutParams(paramsBaris);

            TextView label = new TextView(this);
            label.setText(namaBuah + "  •  " + jumlah + " scan (" + persen + "%)");
            label.setTextColor(warnaTeks);
            label.setTextSize(13);
            baris.addView(label);

            ProgressBar bar = new ProgressBar(
                    this, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(persen);
            bar.setProgressTintList(ColorStateList.valueOf(warnaPrimary));
            bar.setProgressBackgroundTintList(ColorStateList.valueOf(warnaTrack));

            LinearLayout.LayoutParams paramsBar = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(8));
            paramsBar.topMargin = dp(6);
            bar.setLayoutParams(paramsBar);

            baris.addView(bar);
            layoutBarChart.addView(baris);
        }
    }

    private int dp(int nilai) {
        return Math.round(nilai * getResources().getDisplayMetrics().density);
    }
}
