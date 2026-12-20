package com.vasco.freshcheck;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.vasco.freshcheck.helper.AuthManager;

import java.util.Locale;

// Halaman profil: menampilkan nama/email Firebase, memperbarui nama, dan logout.
public class ProfileActivity extends AppCompatActivity {

    private TextView tvAvatarProfil;
    private TextView tvEmailProfil;
    private TextView tvError;

    private TextInputLayout inputNama;
    private TextInputEditText etNama;

    private MaterialButton btnSimpanNama;
    private MaterialButton btnLogout;
    private CircularProgressIndicator progressSimpan;

    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        setContentView(R.layout.activity_profile);

        tvAvatarProfil = findViewById(R.id.tvAvatarProfil);
        tvEmailProfil = findViewById(R.id.tvEmailProfil);
        tvError = findViewById(R.id.tvError);

        inputNama = findViewById(R.id.inputNama);
        etNama = findViewById(R.id.etNama);

        btnSimpanNama = findViewById(R.id.btnSimpanNama);
        btnLogout = findViewById(R.id.btnLogout);
        progressSimpan = findViewById(R.id.progressSimpan);

        authManager = AuthManager.getInstance();

        if (!authManager.sudahLogin()) {
            bukaLogin();
            return;
        }

        isiProfil();

        btnSimpanNama.setOnClickListener(v -> simpanNama());
        btnLogout.setOnClickListener(v -> konfirmasiLogout());
    }

    private void isiProfil() {
        String nama = authManager.namaTampilan();
        String email = authManager.email();

        etNama.setText(nama != null ? nama : "");
        tvEmailProfil.setText(email != null ? email : "Email belum tersedia");
        tvAvatarProfil.setText(inisial(nama, email));
    }

    private void simpanNama() {
        inputNama.setError(null);
        tvError.setText("");
        tvError.setVisibility(View.GONE);

        String nama = etNama.getText() == null ? "" : etNama.getText().toString().trim();

        if (nama.isEmpty()) {
            inputNama.setError("Nama lengkap wajib diisi.");
            etNama.requestFocus();
            return;
        }

        setLoading(true);

        authManager.perbaruiNama(nama, new AuthManager.AksiCallback() {
            @Override
            public void onSukses() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                tvAvatarProfil.setText(inisial(nama, authManager.email()));
                Toast.makeText(ProfileActivity.this,
                        "Nama profil berhasil diperbarui.",
                        Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onGagal(String pesan) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                tvError.setText(pesan);
                tvError.setVisibility(View.VISIBLE);
            }
        });
    }

    private void konfirmasiLogout() {
        new AlertDialog.Builder(this)
                .setTitle("Logout")
                .setMessage("Yakin ingin keluar dari akun ini? "
                        + "Riwayat scan tetap tersimpan di perangkat.")
                .setPositiveButton("Logout", (dialog, which) -> {
                    authManager.keluar();
                    bukaLogin();
                })
                .setNegativeButton("Batal", null)
                .show();
    }

    private void bukaLogin() {
        Intent intent = new Intent(ProfileActivity.this, LoginActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        progressSimpan.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnSimpanNama.setEnabled(!loading);
        btnSimpanNama.setText(loading ? "Menyimpan..." : "Simpan Nama");
        etNama.setEnabled(!loading);
        btnLogout.setEnabled(!loading);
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
}
