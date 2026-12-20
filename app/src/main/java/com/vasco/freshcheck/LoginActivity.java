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

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.auth.FirebaseUser;
import com.vasco.freshcheck.helper.AuthManager;

// Halaman login menggunakan Firebase Authentication (Email/Password).
// Password tidak pernah disimpan di perangkat.
public class LoginActivity extends AppCompatActivity {

    private TextInputLayout inputEmail;
    private TextInputLayout inputPassword;

    private TextInputEditText etEmail;
    private TextInputEditText etPassword;

    private MaterialButton btnLogin;
    private CircularProgressIndicator progressLogin;
    private TextView tvError;
    private TextView tvKeRegister;
    private TextView tvLupaPassword;

    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        setContentView(R.layout.activity_login);

        inputEmail = findViewById(R.id.inputEmail);
        inputPassword = findViewById(R.id.inputPassword);

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);

        btnLogin = findViewById(R.id.btnLogin);
        progressLogin = findViewById(R.id.progressLogin);
        tvError = findViewById(R.id.tvError);
        tvKeRegister = findViewById(R.id.tvKeRegister);
        tvLupaPassword = findViewById(R.id.tvLupaPassword);

        authManager = AuthManager.getInstance();

        btnLogin.setOnClickListener(v -> cobaLogin());

        etPassword.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                cobaLogin();
                return true;
            }
            return false;
        });

        tvKeRegister.setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, RegisterActivity.class)));

        tvLupaPassword.setOnClickListener(v ->
                startActivity(new Intent(LoginActivity.this, ForgotPasswordActivity.class)));

        hapusErrorSaatMengetik(inputEmail);
        hapusErrorSaatMengetik(inputPassword);
    }

    @Override
    protected void onStart() {
        super.onStart();
        // Jika sesi Firebase masih aktif, tidak perlu menampilkan halaman login.
        if (authManager.sudahLogin()) {
            bukaMain();
        }
    }

    private void cobaLogin() {
        inputEmail.setError(null);
        inputPassword.setError(null);
        sembunyikanError();

        String email = teksDari(etEmail);
        String password = teksDari(etPassword);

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

        setLoading(true);

        authManager.masuk(email, password, new AuthManager.AuthCallback() {
            @Override
            public void onSukses(FirebaseUser pengguna) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                Toast.makeText(LoginActivity.this, "Login berhasil.",
                        Toast.LENGTH_SHORT).show();
                bukaMain();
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

    private void bukaMain() {
        Intent intent = new Intent(LoginActivity.this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    private void setLoading(boolean loading) {
        progressLogin.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnLogin.setEnabled(!loading);
        btnLogin.setText(loading ? "Memproses..." : "Masuk");
        etEmail.setEnabled(!loading);
        etPassword.setEnabled(!loading);
        tvKeRegister.setEnabled(!loading);
        tvLupaPassword.setEnabled(!loading);
    }

    private void tampilkanError(String pesan) {
        tvError.setText(pesan);
        tvError.setVisibility(View.VISIBLE);
    }

    private void sembunyikanError() {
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
                sembunyikanError();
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
