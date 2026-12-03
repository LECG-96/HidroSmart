package com.devst.hidrosmart.view;

import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.content.res.ColorStateList;


import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.devst.hidrosmart.R;
import com.devst.hidrosmart.data.GestionUsuariosDataSource;
import com.devst.hidrosmart.data.HuertoDataSourceProvider;
import com.devst.hidrosmart.modelo.UsuarioApp;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;
import java.util.ArrayList;

/** Panel local para que Admin gestione las cuentas de la app. */
public class GestionUsuariosActivity extends AppCompatActivity {
    public static final String EXTRA_USUARIO_ADMIN = "usuario_admin";

    private GestionUsuariosDataSource usuarios;
    private LinearLayout contenedor;
    private static final int POR_PAGINA = 5;
    private List<UsuarioApp> todos = new ArrayList<>();
    private int pagina = 0;
    private TextView tvPagina;
    private MaterialButton btnAnterior, btnSiguiente;
    private String usuarioActual;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (!Login.ROL_ADMIN.equals(getIntent().getStringExtra(Login.EXTRA_ROL))) {
            finish();
            return;
        }

        setContentView(R.layout.activity_gestion_usuarios);
        usuarios = HuertoDataSourceProvider.getAutenticacion(getApplicationContext());
        usuarioActual = getIntent().getStringExtra(EXTRA_USUARIO_ADMIN);
        contenedor = findViewById(R.id.contenedorUsuarios);
        findViewById(R.id.btnVolverUsuarios).setOnClickListener(v -> finish());
        findViewById(R.id.btnCrearUsuario).setOnClickListener(v -> mostrarFormularioCrear());
        tvPagina = findViewById(R.id.tvPaginaUsuarios);
        btnAnterior = findViewById(R.id.btnPaginaAnterior);
        btnSiguiente = findViewById(R.id.btnPaginaSiguiente);
        btnAnterior.setOnClickListener(v -> { if (pagina > 0) { pagina--; pintarUsuarios(todos); } });
        btnSiguiente.setOnClickListener(v -> { pagina++; pintarUsuarios(todos); });
        mostrarUsuarios();
    }

    @Override
    protected void onDestroy()
    {
        executor.shutdown();
        super.onDestroy();
    }

    /** Ejecuta el trabajo en segundo plano (Firebase) y devuelve el resultado al hilo principal. */
    private void enSegundoPlano(Runnable trabajo, Runnable exito, Consumer<RuntimeException> fallo) {
        executor.execute(() -> {
            RuntimeException error = null;
            try {
                trabajo.run();
            } catch (RuntimeException e) {
                error = e;
            }
            RuntimeException resultado = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (resultado == null) exito.run(); else fallo.accept(resultado);
            });
        });
    }

    private void mostrarUsuarios() {
        if (contenedor == null || usuarios == null) return;
        executor.execute(() -> {
            List<UsuarioApp> lista;
            try {
                lista = usuarios.obtenerUsuarios();
            } catch (RuntimeException e) {
                runOnUiThread(() -> mostrarMensaje(e.getMessage()));
                return;
            }
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                pintarUsuarios(lista);
            });
        });
    }

    private void pintarUsuarios(List<UsuarioApp> lista) {
        todos = lista;
        int paginas = Math.max(1, (int) Math.ceil(lista.size() / (double) POR_PAGINA));
        if (pagina >= paginas) pagina = paginas - 1;
        tvPagina.setText(getString(R.string.usuarios_pagina, pagina + 1, paginas));
        btnAnterior.setEnabled(pagina > 0);
        btnSiguiente.setEnabled(pagina < paginas - 1);

        contenedor.removeAllViews();
        if (lista.isEmpty()) {
            TextView vacio = new TextView(this);
            vacio.setText(R.string.usuarios_sin_cuentas);
            vacio.setTextColor(getColor(R.color.texto_secundario));
            vacio.setPadding(16, 24, 16, 24);
            contenedor.addView(vacio);
            return;
        }
        int desde = pagina * POR_PAGINA;
        int hasta = Math.min(desde + POR_PAGINA, lista.size());
        for (UsuarioApp cuenta : lista.subList(desde, hasta)) {
            contenedor.addView(crearFila(cuenta));
        }
    }

    private View crearFila(UsuarioApp cuenta) {
        boolean esPropia = usuarioActual != null && usuarioActual.equalsIgnoreCase(cuenta.nombre);

        MaterialCardView tarjeta = new MaterialCardView(this);
        tarjeta.setUseCompatPadding(false);
        tarjeta.setStrokeWidth(dp(1));
        tarjeta.setStrokeColor(getColor(R.color.divisor));
        tarjeta.setCardBackgroundColor(getColor(R.color.superficie_tarjeta));
        tarjeta.setRadius(dp(20));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.bottomMargin = dp(10);
        tarjeta.setLayoutParams(params);

        LinearLayout contenido = new LinearLayout(this);
        contenido.setOrientation(LinearLayout.VERTICAL);
        contenido.setPadding(dp(16), dp(14), dp(16), dp(14));

        TextView nombre = new TextView(this);
        nombre.setText(esPropia ? cuenta.nombre + " (" + getString(R.string.usuarios_tu_cuenta) + ")"
                : cuenta.nombre);
        nombre.setTextColor(getColor(R.color.texto_principal));
        nombre.setTextSize(17);
        nombre.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView detalle = new TextView(this);
        detalle.setText(getString(cuenta.activo ? R.string.usuarios_activo : R.string.usuarios_inactivo)
                + " · " + getString(Login.ROL_ADMIN.equals(cuenta.rol)
                ? R.string.usuarios_rol_admin : R.string.usuarios_rol_operador));
        detalle.setTextColor(getColor(cuenta.activo ? R.color.alerta_ok : R.color.texto_terciario));
        detalle.setTextSize(13);
        detalle.setPadding(0, dp(4), 0, 0);

        contenido.addView(nombre);
        contenido.addView(detalle);

        // El admin no puede cambiarse el rol ni desactivarse a sí mismo.
        if (!esPropia) {
            LinearLayout botones = new LinearLayout(this);
            botones.setOrientation(LinearLayout.HORIZONTAL);
            botones.setPadding(0, dp(12), 0, 0);

            MaterialButton btnRol = new MaterialButton(this, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            btnRol.setText(R.string.usuarios_menu_rol);
            btnRol.setOnClickListener(v -> mostrarSelectorRol(cuenta));
            LinearLayout.LayoutParams p1 = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
            p1.setMarginEnd(dp(8));

            MaterialButton btnEstado = new MaterialButton(this);
            btnEstado.setText(cuenta.activo ? R.string.usuarios_btn_desactivar : R.string.usuarios_btn_activar);
            if (cuenta.activo) {
                btnEstado.setBackgroundTintList(ColorStateList.valueOf(getColor(R.color.alerta_error)));
            }
            btnEstado.setOnClickListener(v -> confirmarCambioEstado(cuenta));
            LinearLayout.LayoutParams p2 = new LinearLayout.LayoutParams(0,
                    LinearLayout.LayoutParams.WRAP_CONTENT, 1f);

            botones.addView(btnRol, p1);
            botones.addView(btnEstado, p2);
            contenido.addView(botones);
        }

        tarjeta.addView(contenido);
        return tarjeta;
    }

    private void mostrarFormularioCrear() {
        LinearLayout formulario = new LinearLayout(this);
        formulario.setOrientation(LinearLayout.VERTICAL);
        formulario.setPadding(dp(8), dp(4), dp(8), 0);
        EditText nombre = campo(getString(R.string.usuarios_nombre), InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        TextInputLayout tilClave = campoClave(getString(R.string.usuarios_contrasena));
        TextInputLayout tilConfirmar = campoClave(getString(R.string.usuarios_confirmar_contrasena));
        EditText clave = tilClave.getEditText();
        EditText confirmarClave = tilConfirmar.getEditText();
        Spinner selectorRol = new Spinner(this);
        ArrayAdapter<String> adaptador = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item,
                new String[]{getString(R.string.usuarios_rol_operador), getString(R.string.usuarios_rol_admin)});
        adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        selectorRol.setAdapter(adaptador);
        selectorRol.setContentDescription(getString(R.string.usuarios_rol));
        selectorRol.setPadding(dp(4), dp(8), dp(4), dp(8));
        formulario.addView(nombre);
        formulario.addView(tilClave);
        formulario.addView(tilConfirmar);
        formulario.addView(selectorRol);

        AlertDialog dialogo = new AlertDialog.Builder(this)
                .setTitle(R.string.usuarios_crear)
                .setView(formulario)
                .setNegativeButton(R.string.accion_cancelar, null)
                .setPositiveButton(R.string.usuarios_crear, null)
                .create();
        dialogo.setOnShowListener(ignorado -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String nombreValor = nombre.getText().toString().trim();
            String claveValor = clave.getText().toString();
            if (!nombreValido(nombreValor)) {
                mostrarMensaje(R.string.usuarios_error_nombre);
                return;
            }
            if (claveValor.trim().length() < 8) {
                mostrarMensaje(R.string.usuarios_error_clave);
                return;
            }
            if (!claveValor.equals(confirmarClave.getText().toString())) {
                mostrarMensaje(R.string.usuarios_error_confirmar_clave);
                return;
            }
            String rol = selectorRol.getSelectedItemPosition() == 1
                    ? Login.ROL_ADMIN : Login.ROL_USER;
            v.setEnabled(false);
            enSegundoPlano(() -> usuarios.crearUsuario(nombreValor, claveValor, rol),
                    () -> {
                        mostrarUsuarios();
                        mostrarMensaje(R.string.usuarios_creada);
                        dialogo.dismiss();
                    },
                    e -> {
                        v.setEnabled(true);
                        mostrarMensaje(e.getMessage());
                    });
        }));
        dialogo.show();
    }

    private void mostrarSelectorRol(UsuarioApp cuenta) {
        String[] roles = {getString(R.string.usuarios_rol_operador), getString(R.string.usuarios_rol_admin)};
        int seleccionado = Login.ROL_ADMIN.equals(cuenta.rol) ? 1 : 0;
        new AlertDialog.Builder(this)
                .setTitle(R.string.usuarios_rol)
                .setSingleChoiceItems(roles, seleccionado, (dialog, which) -> {
                    String rol = which == 1 ? Login.ROL_ADMIN : Login.ROL_USER;
                    dialog.dismiss();
                    enSegundoPlano(() -> usuarios.cambiarRol(cuenta.nombre, rol),
                            () -> {
                                mostrarUsuarios();
                                mostrarMensaje(R.string.usuarios_actualizada);
                            },
                            e -> mostrarMensaje(e.getMessage()));
                })
                .setNegativeButton(R.string.accion_cancelar, null)
                .show();
    }

    private void confirmarCambioEstado(UsuarioApp cuenta) {
        boolean activar = !cuenta.activo;
        new AlertDialog.Builder(this)
                .setTitle(activar ? R.string.usuarios_menu_activar : R.string.usuarios_menu_desactivar)
                .setMessage(activar ? getString(R.string.usuarios_confirmar_activar, cuenta.nombre)
                        : getString(R.string.usuarios_confirmar_desactivar, cuenta.nombre))
                .setNegativeButton(R.string.accion_cancelar, null)
                .setPositiveButton(R.string.accion_confirmar, (dialog, which) -> {
                    enSegundoPlano(() -> usuarios.cambiarEstado(cuenta.nombre, activar),
                            () -> {
                                mostrarUsuarios();
                                mostrarMensaje(R.string.usuarios_actualizada);
                            },
                            e -> mostrarMensaje(e.getMessage()));
                })
                .show();
    }
    private EditText campo(String hint, int inputType) {
        EditText campo = new EditText(this);
        campo.setHint(hint);
        campo.setInputType(inputType);
        campo.setSingleLine(true);
        campo.setPadding(dp(12), dp(12), dp(12), dp(12));
        return campo;
    }

    private TextInputLayout campoClave(String hint) {
        TextInputLayout til = new TextInputLayout(this, null,
                com.google.android.material.R.attr.textInputOutlinedStyle);
        til.setHint(hint);
        til.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        TextInputEditText et = new TextInputEditText(til.getContext());
        et.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        et.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        til.addView(et, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(8);
        til.setLayoutParams(lp);
        return til;
    }

    private boolean nombreValido(String nombre) {
        return nombre.length() >= 3 && nombre.length() <= 32
                && nombre.matches("[a-zA-Z0-9._-]+");
    }

    private int dp(float valor) {
        return Math.round(valor * getResources().getDisplayMetrics().density);
    }

    private void mostrarMensaje(int recurso) {
        Toast.makeText(this, recurso, Toast.LENGTH_SHORT).show();
    }

    private void mostrarMensaje(String mensaje) {
        String texto = mensaje == null || mensaje.trim().isEmpty()
                ? getString(R.string.mensaje_error_generico) : mensaje;
        Toast.makeText(this, texto, Toast.LENGTH_SHORT).show();
    }
}
