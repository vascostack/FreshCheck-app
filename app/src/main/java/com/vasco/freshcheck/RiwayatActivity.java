
package com.vasco.freshcheck;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.vasco.freshcheck.adapter.RiwayatAdapter;
import com.vasco.freshcheck.database.RiwayatDao;
import com.vasco.freshcheck.helper.AuthManager;
import com.vasco.freshcheck.model.RiwayatItem;

import java.util.List;

public class RiwayatActivity extends AppCompatActivity {

    private RecyclerView rvRiwayat;
    private TextView tvJumlahRiwayat;
    private TextView tvKosong;
    private Button btnHapusSemua;

    private RiwayatAdapter adapter;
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

        setContentView(R.layout.activity_riwayat);

        rvRiwayat = findViewById(R.id.rvRiwayat);
        tvJumlahRiwayat = findViewById(R.id.tvJumlahRiwayat);
        tvKosong = findViewById(R.id.tvKosong);
        btnHapusSemua = findViewById(R.id.btnHapusSemua);

        riwayatDao = new RiwayatDao(this);

        rvRiwayat.setLayoutManager(new LinearLayoutManager(this));

        adapter = new RiwayatAdapter(item -> {
            Intent intent = new Intent(
                    RiwayatActivity.this,
                    DetailRiwayatActivity.class
            );

            intent.putExtra("idScan", item.getIdScan());
            startActivity(intent);
        });

        rvRiwayat.setAdapter(adapter);

        btnHapusSemua.setOnClickListener(v -> konfirmasiHapusSemua());

        muatRiwayat();
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (riwayatDao != null) {
            muatRiwayat();
        }
    }

    private void muatRiwayat() {
        List<RiwayatItem> daftar = riwayatDao.getAll(AuthManager.getInstance().uid());

        adapter.setData(daftar);

        int jumlah = daftar.size();

        tvJumlahRiwayat.setText("Total " + jumlah + " riwayat scan");

        if (jumlah == 0) {
            tvKosong.setVisibility(View.VISIBLE);
            rvRiwayat.setVisibility(View.GONE);
            btnHapusSemua.setEnabled(false);
        } else {
            tvKosong.setVisibility(View.GONE);
            rvRiwayat.setVisibility(View.VISIBLE);
            btnHapusSemua.setEnabled(true);
        }
    }

    private void konfirmasiHapusSemua() {
        new AlertDialog.Builder(this)
                .setTitle("Hapus Semua Riwayat?")
                .setMessage("Apakah kamu yakin ingin menghapus seluruh riwayat scan akun ini?")
                .setPositiveButton("Hapus", (dialog, which) -> {
                    int jumlah = riwayatDao.deleteAll(AuthManager.getInstance().uid());

                    Toast.makeText(
                            this,
                            jumlah + " riwayat berhasil dihapus",
                            Toast.LENGTH_SHORT
                    ).show();

                    muatRiwayat();
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
