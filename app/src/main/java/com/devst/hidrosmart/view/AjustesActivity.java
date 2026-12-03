package com.devst.hidrosmart.view;

import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Button;
import android.widget.RadioGroup;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;

import com.devst.hidrosmart.HidroSmartApp;
import com.devst.hidrosmart.R;

public class AjustesActivity extends AppCompatActivity {
    private static final String TEMA_SISTEMA = "sistema";
    private static final String TEMA_CLARO = "claro";
    private static final String TEMA_OSCURO = "oscuro";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_ajustes);

        // Intent explícito
        findViewById(R.id.btnDiario).setOnClickListener(v ->
                startActivity(new Intent(this, DiarioActivity.class)));

        // Intents implícitos
        findViewById(R.id.btnSoporteLlamar).setOnClickListener(v ->
                abrir(new Intent(Intent.ACTION_DIAL,
                        Uri.parse("tel:" + getString(R.string.soporte_telefono)))));

        findViewById(R.id.btnSoporteCorreo).setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_SENDTO,
                    Uri.parse("mailto:" + getString(R.string.soporte_correo)));
            i.putExtra(Intent.EXTRA_SUBJECT, getString(R.string.soporte_asunto));
            abrir(i);
        });

        findViewById(R.id.btnGuiaWeb).setOnClickListener(v ->
                abrir(new Intent(Intent.ACTION_VIEW, Uri.parse(getString(R.string.guia_url)))));

        Button btnVolver = findViewById(R.id.btnVolverAjustes);
        RadioGroup grupoTema = findViewById(R.id.grupoTema);
        btnVolver.setOnClickListener(v -> finish());

        SharedPreferences preferencias = getSharedPreferences(HidroSmartApp.PREFERENCIAS, MODE_PRIVATE);
        String temaActual = preferencias.getString(HidroSmartApp.CLAVE_TEMA, TEMA_SISTEMA);
        grupoTema.check(idParaTema(temaActual));

        grupoTema.setOnCheckedChangeListener((group, checkedId) -> {
            String tema = temaParaId(checkedId);
            preferencias.edit().putString(HidroSmartApp.CLAVE_TEMA, tema).apply();
            AppCompatDelegate.setDefaultNightMode(HidroSmartApp.modoNoche(tema));
        });
    }

    private void abrir(Intent i) {
        try {
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            Toast.makeText(this, R.string.error_sin_app, Toast.LENGTH_SHORT).show();
        }
    }

    private int idParaTema(String tema) {
        if (TEMA_CLARO.equals(tema)) return R.id.radioTemaClaro;
        if (TEMA_OSCURO.equals(tema)) return R.id.radioTemaOscuro;
        return R.id.radioTemaSistema;
    }

    private String temaParaId(int id) {
        if (id == R.id.radioTemaClaro) return TEMA_CLARO;
        if (id == R.id.radioTemaOscuro) return TEMA_OSCURO;
        return TEMA_SISTEMA;
    }
}