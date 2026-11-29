package com.example.rampifyv1;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class LoginActivity extends AppCompatActivity {

    private EditText etCorreo, etPassword;
    private Button btnEntrar;
    private TextView tvOlvide, tvRegistrate;
    private AuthRepository authRepository;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etCorreo = findViewById(R.id.etCorreo);
        etPassword = findViewById(R.id.etPassword);
        btnEntrar = findViewById(R.id.btnEntrar);
        tvOlvide = findViewById(R.id.tvOlvide);
        tvRegistrate = findViewById(R.id.tvRegistrate);
        authRepository = new AuthRepository(this);

        btnEntrar.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String correo = etCorreo.getText().toString().trim();
                String pass = etPassword.getText().toString().trim();

                if (correo.isEmpty() || pass.isEmpty()) {
                    Toast.makeText(LoginActivity.this,
                            getString(R.string.fill_details), Toast.LENGTH_SHORT).show();
                    return;
                }
                btnEntrar.setEnabled(false);
                new ApiClient(LoginActivity.this).login(correo, pass, (ok, status, data) ->
                        runOnUiThread(() -> {
                            btnEntrar.setEnabled(true);
                            if (ok) {
                                startActivity(new Intent(LoginActivity.this, MapaActivity.class));
                                finish();
                            } else if (status == 429) {
                                Toast.makeText(LoginActivity.this, R.string.account_locked, Toast.LENGTH_LONG).show();
                            } else if (status == 0) {
                                Toast.makeText(LoginActivity.this, R.string.server_unavailable, Toast.LENGTH_LONG).show();
                            } else if (status == 403) {
                                Toast.makeText(LoginActivity.this,
                                        R.string.account_inactive, Toast.LENGTH_LONG).show();
                            } else if (status == 401) {
                                Toast.makeText(LoginActivity.this,
                                        R.string.invalid_credentials, Toast.LENGTH_SHORT).show();
                            } else {
                                String errorCode = data.optString("code", "UNKNOWN");
                                Toast.makeText(LoginActivity.this,
                                        getString(R.string.login_server_error, status, errorCode),
                                        Toast.LENGTH_LONG).show();
                            }
                        }));
            }
        });

        tvRegistrate.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                Intent intent = new Intent(LoginActivity.this, RegistroActivity.class);
                startActivity(intent);
            }
        });

        tvOlvide.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                startActivity(new Intent(LoginActivity.this, RecuperarPasswordActivity.class));
            }
        });
    }
}