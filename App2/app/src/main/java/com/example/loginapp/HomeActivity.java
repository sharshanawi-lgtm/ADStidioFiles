package com.example.loginapp;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class HomeActivity extends AppCompatActivity {
    public static final String EXTRA_SESSION_TOKEN = "com.example.loginapp.SESSION_TOKEN";
    private static final String API_BASE = "https://android-login-backend.vercel.app";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private String sessionToken;
    private Button logoutButton;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_home);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.homeRoot), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });
        sessionToken = getIntent().getStringExtra(EXTRA_SESSION_TOKEN);
        getIntent().removeExtra(EXTRA_SESSION_TOKEN);
        logoutButton = findViewById(R.id.logoutButton);
        TextView welcome = findViewById(R.id.welcomeText);
        TextView nameText = findViewById(R.id.userNameText);
        TextView emailText = findViewById(R.id.emailText);
        welcome.setText("Verifying your session...");
        nameText.setText("—");
        emailText.setText("—");
        logoutButton.setEnabled(false);
        if (sessionToken == null || !sessionToken.matches("[A-Za-z0-9_-]{43}")) {
            backToLogin();
            return;
        }

        executor.execute(() -> {
            HttpURLConnection conn = null;
            JSONObject user = null;
            try {
                conn = connect("/api/me", "GET");
                if (conn.getResponseCode() == 200) {
                    String body = readBody(conn.getInputStream());
                    JSONObject response = new JSONObject(body);
                    if (response.optBoolean("success", false)) user = response.optJSONObject("user");
                }
            } catch (Exception ignored) {
                // A failed verification never grants access to the home screen.
            } finally {
                if (conn != null) conn.disconnect();
            }
            JSONObject verifiedUser = user;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (verifiedUser == null) {
                    backToLogin();
                    return;
                }
                String name = verifiedUser.optString("name", "User");
                String email = verifiedUser.optString("email", "");
                welcome.setText("Welcome back, " + name + "!");
                nameText.setText(name);
                emailText.setText(email);
                logoutButton.setEnabled(true);
            });
        });

        logoutButton.setOnClickListener(v -> logout());
    }

    private HttpURLConnection connect(String path, String method) throws Exception {
        URL url = new URL(API_BASE + path);
        if (!"https".equalsIgnoreCase(url.getProtocol())) throw new Exception("HTTPS required");
        HttpURLConnection conn = (HttpURLConnection) url.openConnection();
        conn.setInstanceFollowRedirects(false);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(15000);
        conn.setRequestMethod(method);
        conn.setRequestProperty("Authorization", "Bearer " + sessionToken);
        conn.setRequestProperty("Accept", "application/json");
        return conn;
    }

    private static String readBody(InputStream stream) throws Exception {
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

    private void logout() {
        logoutButton.setEnabled(false);
        executor.execute(() -> {
            HttpURLConnection conn = null;
            boolean revoked = false;
            try {
                conn = connect("/api/logout", "POST");
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                try (java.io.OutputStream os = conn.getOutputStream()) {
                    os.write("{}".getBytes(StandardCharsets.UTF_8));
                }
                revoked = conn.getResponseCode() == 200;
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
            final boolean finished = revoked;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (!finished) {
                    Toast.makeText(this, "Could not revoke the remote session. It expires automatically within one hour.", Toast.LENGTH_LONG).show();
                }
                backToLogin();
            });
        });
    }

    private void backToLogin() {
        sessionToken = null;
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override protected void onDestroy() {
        executor.shutdownNow();
        super.onDestroy();
    }
}
