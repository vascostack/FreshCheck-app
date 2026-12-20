
package com.vasco.freshcheck;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.vasco.freshcheck.database.RiwayatDao;
import com.vasco.freshcheck.helper.AuthManager;
import com.vasco.freshcheck.helper.ImageUtils;
import com.vasco.freshcheck.model.RiwayatItem;

import android.graphics.Bitmap;

public class DetailRiwayatActivity extends AppCompatActivity {

    private ImageView imgFoto;
    private TextView tvNamaBuah;
    private TextView tvKondisi;
    private TextView tvAkurasi;
    private TextView tvTanggal;
    private TextView tvSumber;
    private TextView tvSaran;
    private Button btnHapus;

    private RiwayatDao riwayatDao;
    private int idScan;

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

        setContentView(R.layout.activity_detail_riwayat);

        imgFoto = findViewById(R.id.imgFotoDetail);
        tvNamaBuah = findViewById(R.id.tvNamaBuah);
        tvKondisi = findViewById(R.id.tvKondisi);
        tvAkurasi = findViewById(R.id.tvAkurasiDetail);
        tvTanggal = findViewById(R.id.tvTanggalDetail);
        tvSumber = findViewById(R.id.tvSumberDetail);
        tvSaran = findViewById(R.id.tvSaran);
        btnHapus = findViewById(R.id.btnHapusRiwayat);

        riwayatDao = new RiwayatDao(this);

        idScan = getIntent().getIntExtra("idScan", -1);

        if (idScan == -1) {
            Toast.makeText(this, "ID riwayat tidak ditemukan",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        muatDetail();

        btnHapus.setOnClickListener(v -> konfirmasiHapus());
    }

    private void muatDetail() {
        RiwayatItem item = riwayatDao.getById(idScan, AuthManager.getInstance().uid());

        if (item == null) {
            Toast.makeText(this, "Riwayat tidak ditemukan",
                    Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        tvNamaBuah.setText(item.getNamaBuah());
        tvKondisi.setText(item.getNamaKondisi());

        int persen = Math.round(item.getAkurasi() * 100);
        tvAkurasi.setText(persen + "%");

        tvTanggal.setText(item.getTanggalScan());
        tvSumber.setText(item.getSumber());
        tvSaran.setText(item.getSaran());

        Bitmap foto = ImageUtils.muatBitmapDariPath(
                item.getPathFoto(), 1000);

        if (foto != null) {
            imgFoto.setImageBitmap(foto);
        } else {
            imgFoto.setImageResource(
                    android.R.drawable.ic_menu_gallery);
        }
    }

    private void konfirmasiHapus() {
        new AlertDialog.Builder(this)
                .setTitle("Hapus Riwayat")
                .setMessage("Yakin ingin menghapus riwayat scan ini?")
                .setPositiveButton("Hapus", (dialog, which) -> {
                    riwayatDao.delete(idScan, AuthManager.getInstance().uid());

                    Toast.makeText(this, "Riwayat berhasil dihapus",
                            Toast.LENGTH_SHORT).show();

                    finish();
                })
                .setNegativeButton("Batal", null)
                .show();
    }
}
