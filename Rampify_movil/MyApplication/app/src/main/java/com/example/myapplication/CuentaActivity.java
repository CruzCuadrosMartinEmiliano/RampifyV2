package com.example.rampifyv1;

import android.content.DialogInterface;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import android.widget.LinearLayout;
import android.widget.RadioGroup;
import android.content.SharedPreferences;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.os.LocaleListCompat;

public class CuentaActivity extends AppCompatActivity {

    private TextView tvVolver, opCambiarPassword, opCerrarSesion;
    private LinearLayout formPassword;
    private EditText etPasswordActual, etPasswordNueva;
    private Button btnGuardarPassword, btnEliminarCuenta;
    private Button btnCancelarEliminacion;
    private TextView tvEstadoEliminacion;
    private AuthRepository authRepository;
    private RadioGroup rgIdioma;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_cuenta);

        rgIdioma = findViewById(R.id.rgIdioma);
        SharedPreferences preferences = getSharedPreferences("ajustes", MODE_PRIVATE);
        String language = preferences.getString("idioma", "es");
        rgIdioma.check("en".equals(language) ? R.id.rbIdiomaIngles : R.id.rbIdiomaEspanol);
        rgIdioma.setOnCheckedChangeListener((group, checkedId) -> {
            String selectedLanguage = checkedId == R.id.rbIdiomaIngles ? "en" : "es";
            if (!selectedLanguage.equals(preferences.getString("idioma", "es"))) {
                preferences.edit().putString("idioma", selectedLanguage).apply();
                AppCompatDelegate.setApplicationLocales(
                        LocaleListCompat.forLanguageTags(selectedLanguage));
            }
        });

        tvVolver = findViewById(R.id.tvVolver);
        opCambiarPassword = findViewById(R.id.opCambiarPassword);
        opCerrarSesion = findViewById(R.id.opCerrarSesion);
        formPassword = findViewById(R.id.formPassword);
        etPasswordActual = findViewById(R.id.etPasswordActual);
        etPasswordNueva = findViewById(R.id.etPasswordNueva);
        btnGuardarPassword = findViewById(R.id.btnGuardarPassword);
        btnEliminarCuenta = findViewById(R.id.btnEliminarCuenta);
        btnCancelarEliminacion = findViewById(R.id.btnCancelarEliminacion);
        tvEstadoEliminacion = findViewById(R.id.tvEstadoEliminacion);
        authRepository = new AuthRepository(this);
        actualizarEstadoEliminacion();

        tvVolver.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                finish();
            }
        });

        opCambiarPassword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                alternar(formPassword);
            }
        });

        btnGuardarPassword.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String actual = etPasswordActual.getText().toString().trim();
                String nueva = etPasswordNueva.getText().toString().trim();
                if (actual.isEmpty()) {
                    etPasswordActual.setError(getString(R.string.current_password_required));
                    return;
                }
                if (!nueva.matches("^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d).{8,64}$")) {
                    etPasswordNueva.setError(getString(R.string.password_requirements));
                    return;
                }
                btnGuardarPassword.setEnabled(false);
                new ApiClient(CuentaActivity.this).changePassword(actual, nueva,
                        (ok, status, data) -> runOnUiThread(() -> {
                            btnGuardarPassword.setEnabled(true);
                            if (ok) {
                                etPasswordActual.setText("");
                                etPasswordNueva.setText("");
                                formPassword.setVisibility(View.GONE);
                                Toast.makeText(CuentaActivity.this,
                                        R.string.password_updated, Toast.LENGTH_SHORT).show();
                            } else if (status == 403) {
                                etPasswordActual.setError(
                                        getString(R.string.incorrect_current_password));
                            } else if (status == 409) {
                                etPasswordNueva.setError(getString(R.string.password_same_as_current));
                            } else if (status == 401) {
                                Toast.makeText(CuentaActivity.this,
                                        R.string.session_expired, Toast.LENGTH_LONG).show();
                            } else {
                                Toast.makeText(CuentaActivity.this,
                                        status == 0 ? R.string.server_unavailable
                                                : R.string.password_change_failed,
                                        Toast.LENGTH_LONG).show();
                            }
                        }));
            }
        });

        opCerrarSesion.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmar(getString(R.string.logout_title), getString(R.string.logout_message),
                        getString(R.string.logout),
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                authRepository.logout();
                                new ApiClient(CuentaActivity.this).logout();
                                irABienvenida();
                            }
                        });
            }
        });

        btnEliminarCuenta.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                confirmar(getString(R.string.delete_account_title),
                        getString(R.string.delete_account_message),
                        getString(R.string.request),
                        new DialogInterface.OnClickListener() {
                            @Override
                            public void onClick(DialogInterface dialog, int which) {
                                authRepository.requestAccountDeletion();
                                authRepository.logout();
                                new ApiClient(CuentaActivity.this).logout();
                                Toast.makeText(CuentaActivity.this,
                                        getString(R.string.request_sent), Toast.LENGTH_LONG).show();
                                irABienvenida();
                            }
                        });
            }
        });

        btnCancelarEliminacion.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                        authRepository.cancelAccountDeletion();
                        actualizarEstadoEliminacion();
                        Toast.makeText(CuentaActivity.this,
                                getString(R.string.deletion_request_cancelled), Toast.LENGTH_LONG).show();
            }
        });
    }

    private void actualizarEstadoEliminacion() {
        boolean pendiente = authRepository.hasAccountDeletionRequest();
        tvEstadoEliminacion.setVisibility(pendiente ? View.VISIBLE : View.GONE);
        btnCancelarEliminacion.setVisibility(pendiente ? View.VISIBLE : View.GONE);
        btnEliminarCuenta.setVisibility(pendiente ? View.GONE : View.VISIBLE);
    }

    private void alternar(View formulario) {
        formulario.setVisibility(formulario.getVisibility() == View.VISIBLE
                ? View.GONE : View.VISIBLE);
    }

    private void confirmar(String titulo, String mensaje, String textoOk,
                           DialogInterface.OnClickListener accion) {
        new AlertDialog.Builder(this)
                .setTitle(titulo)
                .setMessage(mensaje)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(textoOk, accion)
                .show();
    }

    private void irABienvenida() {
        Intent intent = new Intent(this, BienvenidaActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}