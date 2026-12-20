
package com.vasco.freshcheck;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.WindowManager;

import androidx.appcompat.app.AppCompatActivity;

import com.vasco.freshcheck.helper.AuthManager;

public class SplashActivity extends AppCompatActivity {

    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        getWindow().setFlags(
                WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN
        );

        setContentView(R.layout.activity_splash);

        handler.postDelayed(() -> {
            // FirebaseAuth adalah sumber kebenaran status login.
            Class<?> tujuan = AuthManager.getInstance().sudahLogin()
                    ? MainActivity.class
                    : LoginActivity.class;

            startActivity(new Intent(SplashActivity.this, tujuan));

            finish();
        }, 1800);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
