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

public class RegisterActivity extends AppCompatActivity {
    private static final String REGISTER_URL = "https://android-login-backend.vercel.app/api/register";
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private EditText nameInput, emailInput, passwordInput, confirmInput;
    private Button registerButton;
    private TextView errorText;
    private ProgressBar progress;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_register);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.registerRoot), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left,bars.top,bars.right,bars.bottom);
            return insets;
        });
        nameInput=findViewById(R.id.registerNameInput);
        emailInput=findViewById(R.id.registerEmailInput);
        passwordInput=findViewById(R.id.registerPasswordInput);
        confirmInput=findViewById(R.id.registerConfirmInput);
        registerButton=findViewById(R.id.registerButton);
        errorText=findViewById(R.id.registerErrorText);
        progress=findViewById(R.id.registerProgress);
        registerButton.setOnClickListener(v -> register());
        findViewById(R.id.backToLoginText).setOnClickListener(v -> finish());
    }

    private static String readBody(InputStream stream) throws Exception {
        if (stream == null) return "{}";
        try (InputStream source=stream;ByteArrayOutputStream out=new ByteArrayOutputStream()) {
            byte[] data=new byte[4096];
            int n;
            while((n=source.read(data))!=-1) {
                if(out.size()+n>16*1024) throw new Exception("Unexpected response size");
                out.write(data,0,n);
            }
            return out.toString(StandardCharsets.UTF_8.name());
        }
    }

    private void register() {
        String name=nameInput.getText().toString().trim();
        String email=emailInput.getText().toString().trim();
        String password=passwordInput.getText().toString();
        String confirmation=confirmInput.getText().toString();
        if(name.length()<2 || name.length()>100) {
            nameInput.setError("Name must be 2-100 characters");
            return;
        }
        if(!Patterns.EMAIL_ADDRESS.matcher(email).matches() || email.length()>254) {
            emailInput.setError("Enter a valid email address");
            return;
        }
        if(password.length()<12 || password.length()>72) {
            passwordInput.setError("Use 12-72 characters");
            return;
        }
        if(!password.equals(confirmation)) {
            confirmInput.setError("Passwords do not match");
            return;
        }
        registerButton.setEnabled(false);
        errorText.setVisibility(View.GONE);
        progress.setVisibility(View.VISIBLE);
        executor.execute(() -> {
            HttpURLConnection connection=null;
            boolean success=false;
            String message="Could not create account. Check your connection.";
            try {
                URL url=new URL(REGISTER_URL);
                if(!"https".equalsIgnoreCase(url.getProtocol())) throw new Exception("HTTPS required");
                connection=(HttpURLConnection)url.openConnection();
                connection.setInstanceFollowRedirects(false);
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(15000);
                connection.setRequestProperty("Content-Type","application/json; charset=utf-8");
                connection.setRequestProperty("Accept","application/json");
                connection.setDoOutput(true);
                JSONObject request=new JSONObject();
                request.put("name",name);
                request.put("email",email);
                request.put("password",password);
                try(OutputStream out=connection.getOutputStream()) {
                    out.write(request.toString().getBytes(StandardCharsets.UTF_8));
                }
                int status=connection.getResponseCode();
                JSONObject response=new JSONObject(readBody(status>=200 && status<300
                        ? connection.getInputStream() : connection.getErrorStream()));
                success=status==201 && response.optBoolean("success",false);
                message=response.optString("message",message);
            } catch(Exception ignored) {
                message="Could not connect securely. Please try again.";
            } finally {
                if(connection!=null) connection.disconnect();
            }
            final boolean created=success;
            final String finalMessage=message;
            runOnUiThread(() -> {
                if(isFinishing() || isDestroyed())return;
                registerButton.setEnabled(true);
                progress.setVisibility(View.GONE);
                passwordInput.setText("");
                confirmInput.setText("");
                if(created) {
                    android.widget.Toast.makeText(this,finalMessage,android.widget.Toast.LENGTH_LONG).show();
                    Intent intent=new Intent(this,MainActivity.class);
                    intent.putExtra("REGISTERED_EMAIL",email);
                    intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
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
