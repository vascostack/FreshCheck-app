package com.vasco.freshcheck;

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
import com.vasco.freshcheck.helper.AuthManager;

// Halaman kirim link reset password Firebase. Password tidak pernah dibuat/diubah lokal.
public class ForgotPasswordActivity extends AppCompatActivity {

    private TextInputLayout inputEmail;
    private TextInputEditText etEmail;
    private MaterialButton btnKirim;
    private CircularProgressIndicator progressKirim;
    private TextView tvError;
    private TextView tvKembali;

    private AuthManager authManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
        setContentView(R.layout.activity_forgot_password);

        inputEmail = findViewById(R.id.inputEmail);
        etEmail = findViewById(R.id.etEmail);
        btnKirim = findViewById(R.id.btnKirim);
        progressKirim = findViewById(R.id.progressKirim);
        tvError = findViewById(R.id.tvError);
        tvKembali = findViewById(R.id.tvKembali);

        authManager = AuthManager.getInstance();

        btnKirim.setOnClickListener(v -> cobaKirim());

        etEmail.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                cobaKirim();
                return true;
            }
            return false;
        });

        tvKembali.setOnClickListener(v -> finish());

        if (inputEmail.getEditText() != null) {
            inputEmail.getEditText().addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int start, int count, int after) {
                    // tidak dipakai
                }

                @Override
                public void onTextChanged(CharSequence s, int start, int before, int count) {
                    inputEmail.setError(null);
                    tvError.setText("");
                    tvError.setVisibility(View.GONE);
                }

                @Override
                public void afterTextChanged(Editable s) {
                    // tidak dipakai
                }
            });
        }
    }

    private void cobaKirim() {
        inputEmail.setError(null);
        tvError.setText("");
        tvError.setVisibility(View.GONE);

        String email = etEmail.getText() == null ? "" : etEmail.getText().toString().trim();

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

        setLoading(true);

        authManager.kirimResetPassword(email, new AuthManager.AksiCallback() {
            @Override
            public void onSukses() {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setLoading(false);
                new AlertDialog.Builder(ForgotPasswordActivity.this)
                        .setTitle("Link reset password dikirim")
                        .setMessage("Jika email " + email + " terdaftar, link reset password "
                                + "sudah dikirim. Periksa kotak masuk atau folder spam.")
                        .setPositiveButton("Kembali ke Login", (dialog, which) -> finish())
                        .setCancelable(false)
                        .show();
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

    private void setLoading(boolean loading) {
        progressKirim.setVisibility(loading ? View.VISIBLE : View.GONE);
        btnKirim.setEnabled(!loading);
        btnKirim.setText(loading ? "Mengirim..." : "Kirim Link Reset");
        etEmail.setEnabled(!loading);
        tvKembali.setEnabled(!loading);
    }
}
