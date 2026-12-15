
package com.example.loginapp;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import org.json.JSONObject;

import java.io.InputStream;
import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    private static final String API_URL =
            "https://android-login-backend.vercel.app/api/login";

    private final ExecutorService executor =
            Executors.newSingleThreadExecutor();

    private EditText emailInput, passwordInput;
    private Button loginButton;
    private ProgressBar progress;
    private TextView errorText;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(
                findViewById(R.id.main), (v, insets) -> {
                    Insets bars = insets.getInsets(
                            WindowInsetsCompat.Type.systemBars()
                    );
                    v.setPadding(bars.left, bars.top,
                            bars.right, bars.bottom);
                    return insets;
                }
        );

        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        loginButton = findViewById(R.id.loginButton);
        progress = findViewById(R.id.progress);
        errorText = findViewById(R.id.errorText);

        progress.setVisibility(View.GONE);
        errorText.setVisibility(View.GONE);

        loginButton.setOnClickListener(v -> login());
    }

    private void login() {
        String email = emailInput.getText()
                .toString().trim();
        String password = passwordInput.getText()
                .toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailInput.setError("Enter a valid email");
            return;
        }

        if (password.isEmpty()) {
            passwordInput.setError("Enter password");
            return;
        }

        loginButton.setEnabled(false);
        progress.setVisibility(View.VISIBLE);
        errorText.setVisibility(View.GONE);

        executor.execute(() -> {
            HttpURLConnection conn = null;

            try {
                URL url = new URL(API_URL);
                conn = (HttpURLConnection) url.openConnection();

                conn.setRequestMethod("POST");
                conn.setRequestProperty(
                        "Content-Type", "application/json"
                );
                conn.setRequestProperty(
                        "Accept", "application/json"
                );
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(15000);
                conn.setDoOutput(true);

                JSONObject body = new JSONObject();
                body.put("email", email);
                body.put("password", password);

                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body.toString().getBytes(
                            StandardCharsets.UTF_8));
                }

                int status = conn.getResponseCode();

                InputStream stream =
                        status >= 200 && status < 300
                                ? conn.getInputStream()
                                : conn.getErrorStream();

                ByteArrayOutputStream buffer =
                        new ByteArrayOutputStream();
                byte[] data = new byte[4096];
                int n;

                if (stream != null) {
                    try (InputStream is = stream) {
                        while ((n = is.read(data)) != -1) {
                            buffer.write(data, 0, n);
                        }
                    }
                }

                JSONObject response = new JSONObject(
                        new String(buffer.toByteArray(),
                                StandardCharsets.UTF_8)
                );

                boolean success =
                        status >= 200 && status < 300
                                && response.optBoolean("success", false);

                String message = response.optString(
                        "message", "Login failed"
                );

                JSONObject user = response.optJSONObject("user");
                String userName = user != null
                        ? user.optString("name", "User")
                        : "User";
                String userEmail = user != null
                        ? user.optString("email", email)
                        : email;

                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    loginButton.setEnabled(true);

                    if (success) {
                        // Navigate only after the backend validates credentials.
                        Intent intent = new Intent(
                                MainActivity.this,
                                HomeActivity.class
                        );
                        intent.putExtra("USER_NAME", userName);
                        intent.putExtra("USER_EMAIL", userEmail);
                        startActivity(intent);
                        finish();
                    } else {
                        errorText.setText(message);
                        errorText.setVisibility(View.VISIBLE);
                    }
                });

            } catch (Exception e) {
                runOnUiThread(() -> {
                    progress.setVisibility(View.GONE);
                    loginButton.setEnabled(true);
                    errorText.setText(
                            "Connection failed. Check API URL and internet."
                    );
                    errorText.setVisibility(View.VISIBLE);
                });
            } finally {
                if (conn != null) conn.disconnect();
            }
        });
    }

    @Override
    protected void onDestroy() {
        executor.shutdown();
        super.onDestroy();
    }
}
