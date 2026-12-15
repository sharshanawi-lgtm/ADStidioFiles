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
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {
    private static final String LOGIN_URL = "https://android-login-backend.vercel.app/api/login";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private EditText emailInput, passwordInput;
    private Button loginButton;
    private ProgressBar progress;
    private TextView errorText;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (view, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        emailInput = findViewById(R.id.emailInput);
        passwordInput = findViewById(R.id.passwordInput);
        loginButton = findViewById(R.id.loginButton);
        progress = findViewById(R.id.progress);
        errorText = findViewById(R.id.errorText);
        progress.setVisibility(View.GONE);
        errorText.setVisibility(View.GONE);
        loginButton.setOnClickListener(v -> login());
        findViewById(R.id.createAccountText).setOnClickListener(v ->
                startActivity(new Intent(this, RegisterActivity.class)));
        String registeredEmail = getIntent().getStringExtra("REGISTERED_EMAIL");
        if (registeredEmail != null) emailInput.setText(registeredEmail);
    }

    private static String readBody(InputStream stream) throws Exception {
        if (stream == null) return "{}";
        try (InputStream source = stream; ByteArrayOutputStream bytes = new ByteArrayOutputStream()) {
            byte[] buf = new byte[4096];
            int n;
            while ((n = source.read(buf)) != -1) {
                if (bytes.size() + n > 16 * 1024) throw new Exception("Unexpected response size");
                bytes.write(buf, 0, n);
            }
            return bytes.toString(StandardCharsets.UTF_8.name());
        }
    }

    private void login() {
        String email = emailInput.getText().toString().trim();
        String password = passwordInput.getText().toString();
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
            HttpURLConnection connection = null;
            String message = "Unable to connect securely. Try again.";
            String sessionToken = null;
            try {
                URL url = new URL(LOGIN_URL);
                if (!"https".equalsIgnoreCase(url.getProtocol())) throw new Exception("HTTPS required");
                connection = (HttpURLConnection) url.openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setRequestMethod("POST");
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Accept", "application/json");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setDoOutput(true);

                JSONObject request = new JSONObject();
                request.put("email", email);
                request.put("password", password);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(request.toString().getBytes(StandardCharsets.UTF_8));
                }
                int status = connection.getResponseCode();
                String body = readBody(status >= 200 && status < 300
                        ? connection.getInputStream() : connection.getErrorStream());
                JSONObject result = new JSONObject(body);
                if (status == 200 && result.optBoolean("success", false)) {
                    String token = result.optString("token", "");
                    if (!token.matches("[A-Za-z0-9_-]{43}")) {
                        throw new Exception("Invalid session token");
                    }
                    sessionToken = token;
                } else {
                    message = result.optString("message", "Login failed");
                }
            } catch (Exception ignored) {
                message = "Unable to connect securely. Check your internet and try again.";
            } finally {
                if (connection != null) connection.disconnect();
            }
            final String finalToken = sessionToken;
            final String finalMessage = message;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                progress.setVisibility(View.GONE);
                loginButton.setEnabled(true);
                passwordInput.setText("");
                if (finalToken != null) {
                    Intent intent = new Intent(this, HomeActivity.class);
                    intent.putExtra(HomeActivity.EXTRA_SESSION_TOKEN, finalToken);
                    startActivity(intent);
                    finish();
                } else {
                    errorText.setText(finalMessage);
                    errorText.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
