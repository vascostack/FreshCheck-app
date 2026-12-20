package com.vasco.freshcheck;

import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Patterns;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;
import com.vasco.freshcheck.helper.AuthManager;

// Halaman registrasi akun Firebase (Email/Password) + penyimpanan display name.
public class RegisterActivity extends AppCompatActivity {

    private static final int PANJANG_PASSWORD_MINIMAL = 8;

    private TextInputLayout inputNama;
    private TextInputLayout inputEmail;
    private TextInputLayout inputPassword;
    private TextInputLayout inputKonfirmasi;

    private TextInputEditText etNama;
    private TextInputEditText etEmail;
    private TextInputEditText etPassword;
    private TextInputEditText etKonfirmasi;

    private MaterialButton btnDaftar;
    private CircularProgressIndicator progressDaftar;
    private TextView tvError;
    private TextView tvKeLogin;

    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        setContentView(R.layout.activity_register);

        inputNama = findViewById(R.id.inputNama);
        inputEmail = findViewById(R.id.inputEmail);
        inputPassword = findViewById(R.id.inputPassword);
        inputKonfirmasi = findViewById(R.id.inputKonfirmasi);

        etNama = findViewById(R.id.etNama);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etKonfirmasi = findViewById(R.id.etKonfirmasi);

        btnDaftar = findViewById(R.id.btnDaftar);
        progressDaftar = findViewById(R.id.progressDaftar);
        tvError = findViewById(R.id.tvError);
        tvKeLogin = findViewById(R.id.tvKeLogin);

        authManager = AuthManager.getInstance();

        btnDaftar.setOnClickListener(v -> cobaDaftar());

        etKonfirmasi.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                cobaDaftar();
                return true;
            }
            return false;
        });

        // Kembali ke halaman login (halaman sebelumnya jika ada).
        tvKeLogin.setOnClickListener(v -> {
            if (!isFinishing()) {
                finish();
            }
        });

        hapusErrorSaatMengetik(inputNama);
        hapusErrorSaatMengetik(inputEmail);
        hapusErrorSaatMengetik(inputPassword);
        hapusErrorSaatMengetik(inputKonfirmasi);
    }

    private void cobaDaftar() {
        bersihkanError();

        String nama = teksDari(etNama);
        String email = teksDari(etEmail);
        String password = teksDari(etPassword);
        String konfirmasi = teksDari(etKonfirmasi);

        if (nama.isEmpty()) {
            inputNama.setError("Nama lengkap wajib diisi.");
            etNama.requestFocus();
            return;
        }
        if (email.isEmpty()) {
            inputEmail.setError("Email wajib diisi.");
            etEmail.requestFocus();
            return;
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            inputEmail.setError("Format email tidak valid.");
            etEmail.requestFocus();
            return;
        }
        if (password.isEmpty()) {
            inputPassword.setError("Password wajib diisi.");
            etPassword.requestFocus();
            return;
        }
        if (password.length() < PANJANG_PASSWORD_MINIMAL) {
            inputPassword.setError("Password minimal " + PANJANG_PASSWORD_MINIMAL + " karakter.");
            etPassword.requestFocus();
            return;
        }
        if (konfirmasi.isEmpty()) {
            inputKonfirmasi.setError("Konfirmasi password wajib diisi.");
            etKonfirmasi.requestFocus();
            return;
        }
        if (!password.equals(konfirmasi)) {
            inputKonfirmasi.setError("Konfirmasi password tidak sama.");
            etKonfirmasi.requestFocus();
            return;
        }

        setLoading(true);

        authManager.daftar(nama, email, password, new AuthManager.RegisterCallback() {
            @Override
            public void onSukses(FirebaseUser pengguna) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                Toast.makeText(RegisterActivity.this,
                        "Akun berhasil dibuat. Selamat datang!",
                        Toast.LENGTH_SHORT).show();
                bukaMain();
            }

            @Override
            public void onNamaGagal(FirebaseUser pengguna, String pesan) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                tampilkanDialogProfilGagal(pesan);
            }

            @Override
            public void onGagal(String pesan) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                tampilkanError(pesan);
            }
        });
    }

    // Akun sudah terbuat dan pengguna sudah login, tetapi display name gagal disimpan.
    // Jangan daftar ulang; tawarkan percobaan pembaruan profil atau lanjut ke aplikasi.
    private void tampilkanDialogProfilGagal(String pesan) {
        new AlertDialog.Builder(this)
                .setTitle("Nama profil belum tersimpan")
                .setMessage(pesan + "\n\nAkun kamu sudah berhasil dibuat dan sudah login. "
                        + "Kamu bisa mencoba menyimpan nama lagi.")
                .setCancelable(false)
                .setPositiveButton("Coba Lagi", (dialog, which) -> cobaPerbaruiNama())
                .setNegativeButton("Lanjutkan", (dialog, which) -> bukaMain())
                .show();
    }

    private void cobaPerbaruiNama() {
        String nama = teksDari(etNama);

        setLoading(true);

        authManager.perbaruiNama(nama, new AuthManager.AksiCallback() {
            @Override
            public void onSukses() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                Toast.makeText(RegisterActivity.this,
                        "Nama profil berhasil disimpan.",
                        Toast.LENGTH_SHORT).show();
                bukaMain();
            }

            @Override
            public void onGagal(String pesan) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                tampilkanDialogProfilGagal(pesan);
            }
        });
    }

    private void bukaMain() {
        Intent intent = new Intent(RegisterActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        progressDaftar.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnDaftar.setEnabled(!loading);
        btnDaftar.setText(loading ? "Memproses..." : "Daftar");
        etNama.setEnabled(!loading);
        etEmail.setEnabled(!loading);
        etPassword.setEnabled(!loading);
        etKonfirmasi.setEnabled(!loading);
        tvKeLogin.setEnabled(!loading);
    }

    private void tampilkanError(String pesan) {
        tvError.setText(pesan);
        tvError.setVisibility(View.VISIBLE);
    }

    private void bersihkanError() {
        inputNama.setError(null);
        inputEmail.setError(null);
        inputPassword.setError(null);
        inputKonfirmasi.setError(null);
        tvError.setText("");
        tvError.setVisibility(View.GONE);
    }

    private void hapusErrorSaatMengetik(TextInputLayout layout) {
        if (layout.getEditText() == null) {
            return;
        }
        layout.getEditText().addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                // tidak dipakai
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                layout.setError(null);
                tvError.setText("");
                tvError.setVisibility(View.GONE);
            }

            @Override
            public void afterTextChanged(Editable s) {
                // tidak dipakai
            }
        });
    }

    private static String teksDari(TextView view) {
        return view.getText() == null ? "" : view.getText().toString().trim();
    }
}
