package com.vasco.freshcheck.helper;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;

/**
 * Pengelola autentikasi terpusat berbasis Firebase Authentication.
 *
 * Catatan keamanan:
 * - Password hanya dikirim ke Firebase, tidak pernah disimpan di SQLite,
 *   SharedPreferences, file lokal, maupun Logcat.
 * - Seluruh operasi jaringan memakai callback (Task) dan tidak memblokir main thread.
 */
public final class AuthManager {

    /** Callback untuk login dan operasi lain yang mengembalikan pengguna aktif. */
    public interface AuthCallback {
        void onSukses(@NonNull FirebaseUser pengguna);

        void onGagal(@NonNull String pesan);
    }

    /** Callback khusus registrasi, memisahkan kegagalan pembaruan nama profil. */
    public interface RegisterCallback {
        void onSukses(@NonNull FirebaseUser pengguna);

        /**
         * Akun berhasil dibuat dan pengguna sudah login, tetapi display name gagal disimpan.
         * Jangan membuat akun baru; tawarkan percobaan ulang pembaruan profil.
         */
        void onNamaGagal(@NonNull FirebaseUser pengguna, @NonNull String pesan);

        void onGagal(@NonNull String pesan);
    }

    /** Callback untuk operasi tanpa data pengguna (reset password, logout, update profil). */
    public interface AksiCallback {
        void onSukses();

        void onGagal(@NonNull String pesan);
    }

    private static volatile AuthManager instance;

    private final FirebaseAuth auth;

    private AuthManager() {
        this.auth = FirebaseAuth.getInstance();
    }

    public static AuthManager getInstance() {
        if (instance == null) {
            synchronized (AuthManager.class) {
                if (instance == null) {
                    instance = new AuthManager();
                }
            }
        }
        return instance;
    }

    // ---------------------------------------------------------------------
    // Status pengguna
    // ---------------------------------------------------------------------

    public boolean sudahLogin() {
        return auth.getCurrentUser() != null;
    }

    @Nullable
    public FirebaseUser penggunaAktif() {
        return auth.getCurrentUser();
    }

    /** Firebase UID pengguna aktif, atau null jika belum login. */
    @Nullable
    public String uid() {
        FirebaseUser pengguna = auth.getCurrentUser();
        return pengguna != null ? pengguna.getUid() : null;
    }

    @Nullable
    public String email() {
        FirebaseUser pengguna = auth.getCurrentUser();
        return pengguna != null ? pengguna.getEmail() : null;
    }

    @Nullable
    public String namaTampilan() {
        FirebaseUser pengguna = auth.getCurrentUser();
        if (pengguna == null) {
            return null;
        }
        String nama = pengguna.getDisplayName();
        return nama != null && !nama.trim().isEmpty() ? nama.trim() : null;
    }

    // ---------------------------------------------------------------------
    // Registrasi
    // ---------------------------------------------------------------------

    public void daftar(@Nullable String nama, @Nullable String email,
                       @Nullable String password, @NonNull RegisterCallback callback) {
        final String namaBersih = nama == null ? "" : nama.trim();

        if (namaBersih.isEmpty()) {
            callback.onGagal("Nama lengkap wajib diisi.");
            return;
        }
        if (email == null || email.trim().isEmpty()) {
            callback.onGagal("Email wajib diisi.");
            return;
        }
        if (password == null || password.isEmpty()) {
            callback.onGagal("Password wajib diisi.");
            return;
        }

        final String emailBersih = email.trim();

        try {
            auth.createUserWithEmailAndPassword(emailBersih, password)
                    .addOnSuccessListener(authResult -> {
                        FirebaseUser pengguna = authResult.getUser();
                        if (pengguna == null) {
                            callback.onGagal("Akun berhasil dibuat, tetapi data pengguna tidak ditemukan. Silakan login.");
                            return;
                        }
                        simpanNamaProfil(pengguna, namaBersih, callback);
                    })
                    .addOnFailureListener(e -> callback.onGagal(pesanError(e)));
        } catch (IllegalArgumentException e) {
            // Firebase melempar ini untuk email/password yang bentuknya tidak valid.
            callback.onGagal("Email atau password tidak valid.");
        }
    }

    private void simpanNamaProfil(@NonNull FirebaseUser pengguna, @NonNull String nama,
                                  @NonNull RegisterCallback callback) {
        UserProfileChangeRequest permintaan = new UserProfileChangeRequest.Builder()
                .setDisplayName(nama)
                .build();

        pengguna.updateProfile(permintaan)
                .addOnSuccessListener(v -> callback.onSukses(pengguna))
                .addOnFailureListener(e -> callback.onNamaGagal(
                        pengguna,
                        "Akun berhasil dibuat, tetapi nama profil gagal disimpan. " + pesanError(e)
                ));
    }

    /** Dipakai untuk mencoba ulang penyimpanan nama profil tanpa membuat akun baru. */
    public void perbaruiNama(@Nullable String nama, @NonNull AksiCallback callback) {
        FirebaseUser pengguna = auth.getCurrentUser();
        if (pengguna == null) {
            callback.onGagal("Sesi login tidak ditemukan. Silakan login kembali.");
            return;
        }

        String namaBersih = nama == null ? "" : nama.trim();
        if (namaBersih.isEmpty()) {
            callback.onGagal("Nama lengkap wajib diisi.");
            return;
        }

        UserProfileChangeRequest permintaan = new UserProfileChangeRequest.Builder()
                .setDisplayName(namaBersih)
                .build();

        pengguna.updateProfile(permintaan)
                .addOnSuccessListener(v -> callback.onSukses())
                .addOnFailureListener(e -> callback.onGagal(pesanError(e)));
    }

    // ---------------------------------------------------------------------
    // Login / logout / reset password
    // ---------------------------------------------------------------------

    public void masuk(@Nullable String email, @Nullable String password,
                      @NonNull AuthCallback callback) {
        if (email == null || email.trim().isEmpty()) {
            callback.onGagal("Email wajib diisi.");
            return;
        }
        if (password == null || password.isEmpty()) {
            callback.onGagal("Password wajib diisi.");
            return;
        }

        try {
            auth.signInWithEmailAndPassword(email.trim(), password)
                    .addOnSuccessListener(authResult -> {
                        FirebaseUser pengguna = authResult.getUser();
                        if (pengguna == null) {
                            callback.onGagal("Login gagal. Silakan coba kembali.");
                            return;
                        }
                        callback.onSukses(pengguna);
                    })
                    .addOnFailureListener(e -> callback.onGagal(pesanError(e)));
        } catch (IllegalArgumentException e) {
            callback.onGagal("Email atau password tidak valid.");
        }
    }

    public void keluar() {
        auth.signOut();
    }

    public void kirimResetPassword(@Nullable String email, @NonNull AksiCallback callback) {
        if (email == null || email.trim().isEmpty()) {
            callback.onGagal("Email wajib diisi.");
            return;
        }

        try {
            auth.sendPasswordResetEmail(email.trim())
                    .addOnSuccessListener(v -> callback.onSukses())
                    .addOnFailureListener(e -> callback.onGagal(pesanError(e)));
        } catch (IllegalArgumentException e) {
            callback.onGagal("Format email tidak valid.");
        }
    }

    // ---------------------------------------------------------------------
    // Pemetaan error Firebase -> pesan ramah pengguna
    // ---------------------------------------------------------------------

    /** Mengubah exception Firebase menjadi pesan yang mudah dipahami pengguna. */
    public static String pesanError(@Nullable Exception e) {
        if (e instanceof FirebaseNetworkException) {
            return "Koneksi internet bermasalah. Periksa jaringan lalu coba kembali.";
        }

        if (e instanceof FirebaseAuthException) {
            String kode = ((FirebaseAuthException) e).getErrorCode();

            switch (kode) {
                case "ERROR_INVALID_EMAIL":
                case "ERROR_MISSING_EMAIL":
                    return "Format email tidak valid.";

                case "ERROR_WRONG_PASSWORD":
                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_INVALID_LOGIN_CREDENTIALS":
                    return "Email atau password tidak sesuai.";

                case "ERROR_USER_NOT_FOUND":
                    return "Email belum terdaftar. Silakan daftar terlebih dahulu.";

                case "ERROR_USER_DISABLED":
                    return "Akun ini dinonaktifkan. Hubungi dukungan aplikasi.";

                case "ERROR_TOO_MANY_REQUESTS":
                    return "Terlalu banyak percobaan. Tunggu sebentar lalu coba kembali.";

                case "ERROR_EMAIL_ALREADY_IN_USE":
                    return "Email sudah terdaftar. Silakan login atau gunakan email lain.";

                case "ERROR_WEAK_PASSWORD":
                    return "Password terlalu lemah. Gunakan minimal 8 karakter.";

                case "ERROR_MISSING_PASSWORD":
                    return "Password wajib diisi.";

                case "ERROR_OPERATION_NOT_ALLOWED":
                    return "Metode login Email/Password belum diaktifkan.";

                case "ERROR_REQUIRES_RECENT_LOGIN":
                    return "Sesi terlalu lama. Silakan login kembali untuk melanjutkan.";

                case "ERROR_NETWORK_REQUEST_FAILED":
                    return "Koneksi internet bermasalah. Periksa jaringan lalu coba kembali.";

                default:
                    return "Terjadi kesalahan. Silakan coba kembali.";
            }
        }

        return "Terjadi kesalahan. Silakan coba kembali.";
    }
}
