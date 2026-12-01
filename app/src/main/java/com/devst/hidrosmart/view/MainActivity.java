package com.devst.hidrosmart.view;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.ViewModelProvider;
import androidx.fragment.app.FragmentTransaction;

import com.devst.hidrosmart.R;
import com.devst.hidrosmart.data.GestionUsuariosDataSource;
import com.devst.hidrosmart.data.HuertoDataSourceProvider;
import com.devst.hidrosmart.modelo.UsuarioApp;
import com.devst.hidrosmart.viewmodel.HuertoViewModel;
import com.google.android.material.tabs.TabLayout;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    public static final String EXTRA_MODO_DEMO = "modo_demo";
    private static final String STATE_FRAGMENT_ACTIVO = "fragment_activo";

    private HuertoViewModel viewModel;
    private TabLayout tabNavegacionAdmin;
    private Button btnAgregarTorre, btnEliminarTorre, btnCerrarSesionTop;
    private ImageButton btnAjustesTop;
    private TextView tvTituloToolbar;

    private static final String TAG_INICIO = "inicio";
    private static final String TAG_CONTROL = "control";
    private static final String TAG_HISTORIAL = "historial";
    private static final String TAG_USUARIOS = "usuarios"; // abre otra pantalla, no es un fragment

    private static final class Destino
    {
        final String tag;
        final int titulo;
        Destino(String tag, int titulo)
        {
            this.tag = tag; this.titulo = titulo;
        }

    }

    private final List<Destino> destinos = new ArrayList<>();
    private final Map<String, Fragment> fragments = new HashMap<>();
    private Fragment fragmentActivo;

    private boolean esModoDemo = false;
    private String rol = Login.ROL_ADMIN;

    private final ExecutorService validador = Executors.newSingleThreadExecutor();
    private final AtomicBoolean validando = new AtomicBoolean(false);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        rol = getIntent().getStringExtra(Login.EXTRA_ROL);
        if (rol == null) rol = Login.ROL_ADMIN;
        esModoDemo = getIntent().getBooleanExtra(EXTRA_MODO_DEMO, false);
        viewModel = new ViewModelProvider(this).get(HuertoViewModel.class);
        viewModel.configurarRol(Login.ROL_USER.equals(rol), esModoDemo);

        inicializarComponentes();
        construirDestinos();
        configurarFragmentos(savedInstanceState);
        configurarNavegacionPorRol();
    }

    private void construirDestinos() {
        boolean operador = Login.ROL_USER.equals(rol);
        destinos.clear();
        destinos.add(new Destino(TAG_INICIO,
                operador || esModoDemo ? R.string.tab_estado : R.string.tab_sensores));
        if (!operador) destinos.add(new Destino(TAG_CONTROL, R.string.tab_control));
        if (!operador && !esModoDemo) destinos.add(new Destino(TAG_USUARIOS, R.string.tab_usuarios));
        destinos.add(new Destino(TAG_HISTORIAL, R.string.tab_historial));
    }

    private boolean esDestinoConFragment(String tag) {
        for (Destino d : destinos) {
            if (d.tag.equals(tag)) return !TAG_USUARIOS.equals(tag);
        }
        return false;
    }

    private Fragment crearFragment(String tag) {
        switch (tag) {
            case TAG_CONTROL: return new ControlFragment();
            case TAG_HISTORIAL: return new HistorialFragment();
            default: return new InicioFragment();
        }
    }

    private void configurarFragmentos(Bundle savedInstanceState) {
        FragmentManager fm = getSupportFragmentManager();
        String tagActivo = savedInstanceState == null
                ? TAG_INICIO
                : savedInstanceState.getString(STATE_FRAGMENT_ACTIVO, TAG_INICIO);
        if (!esDestinoConFragment(tagActivo)) tagActivo = TAG_INICIO;

        FragmentTransaction tx = fm.beginTransaction();
        for (Destino d : destinos) {
            if (TAG_USUARIOS.equals(d.tag)) continue;
            Fragment f = fm.findFragmentByTag(d.tag);
            if (f == null) {
                f = crearFragment(d.tag);
                tx.add(R.id.contenedorFragment, f, d.tag);
            }
            fragments.put(d.tag, f);
            if (d.tag.equals(tagActivo)) tx.show(f); else tx.hide(f);
        }
        tx.commitNow();
        fragmentActivo = fragments.get(tagActivo);
    }

    private void seleccionarTab(String tag) {
        for (int i = 0; i < destinos.size(); i++) {
            if (destinos.get(i).tag.equals(tag)) {
                TabLayout.Tab tab = tabNavegacionAdmin.getTabAt(i);
                if (tab != null && !tab.isSelected()) tab.select();
                return;
            }
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        if (fragmentActivo != null) {
            outState.putString(STATE_FRAGMENT_ACTIVO, fragmentActivo.getTag());
        }
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (viewModel != null) {
            viewModel.reanudarSimulacion(Login.ROL_USER.equals(rol));
        }
        if (esModoDemo) return;

        // La validación consulta Firebase, así que corre fuera del hilo principal.
        if (!validando.compareAndSet(false, true)) return;
        validador.execute(() -> {
            try {
                boolean autorizada;
                try {
                    autorizada = sesionAutorizada();
                } catch (RuntimeException e) {
                    return; // Sin conexión: se revalida en el próximo onResume.
                }
                if (autorizada) return;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    Toast.makeText(this, R.string.sesion_revocada, Toast.LENGTH_LONG).show();
                    cerrarSesion();
                });
            } finally {
                validando.set(false);
            }
        });
    }

    @Override
    protected void onDestroy() {
        validador.shutdown();
        super.onDestroy();
    }

    private boolean sesionAutorizada() {
        if (esModoDemo) return true;
        String nombre = getIntent().getStringExtra(Login.EXTRA_USUARIO_ACTUAL);
        if (nombre == null || nombre.trim().isEmpty()) return false;
        GestionUsuariosDataSource usuarios = HuertoDataSourceProvider.getAutenticacion(getApplicationContext());
        UsuarioApp usuario = usuarios.obtenerUsuario(nombre);
        return usuario != null && usuario.activo && rol.equals(usuario.rol);
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (viewModel != null) {
            viewModel.pausarSimulacion();
        }
    }

    private void inicializarComponentes() {
        tvTituloToolbar = findViewById(R.id.tvTituloToolbar);
        tabNavegacionAdmin = findViewById(R.id.tabNavegacionAdmin);
        btnAgregarTorre = findViewById(R.id.btnAgregarTorre);
        btnEliminarTorre = findViewById(R.id.btnEliminarTorre);
        btnCerrarSesionTop = findViewById(R.id.btnCerrarSesionTop);
        btnAjustesTop = findViewById(R.id.btnAjustesTop);

        btnCerrarSesionTop.setOnClickListener(v -> cerrarSesion());
        btnAjustesTop.setOnClickListener(v ->
                startActivity(new Intent(MainActivity.this, AjustesActivity.class)));

        btnAgregarTorre.setOnClickListener(v -> {
            if (!viewModel.agregarTorre()) {
                Toast.makeText(this, R.string.mensaje_maximo_torres, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, R.string.mensaje_torre_agregada, Toast.LENGTH_SHORT).show();
            }
        });

        btnEliminarTorre.setOnClickListener(v -> {
            if (!viewModel.eliminarTorre()) {
                Toast.makeText(this, R.string.mensaje_minimo_torres, Toast.LENGTH_SHORT).show();
            } else {
                Toast.makeText(this, R.string.mensaje_torre_eliminada, Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void cambiarFragment(Fragment nuevoFragment) {
        if (fragmentActivo == nuevoFragment) return;
        getSupportFragmentManager().beginTransaction()
                .setCustomAnimations(
                        R.anim.fragment_enter,
                        R.anim.fragment_exit,
                        R.anim.fragment_enter,
                        R.anim.fragment_exit)
                .hide(fragmentActivo)
                .show(nuevoFragment)
                .commit();
        fragmentActivo = nuevoFragment;
    }

    private void configurarNavegacionPorRol() {
        boolean operador = Login.ROL_USER.equals(rol);
        tvTituloToolbar.setText(operador ? R.string.titulo_usuario
                : esModoDemo ? R.string.titulo_demo : R.string.titulo_admin);
        if (operador || esModoDemo) {
            btnAgregarTorre.setVisibility(View.GONE);
            btnEliminarTorre.setVisibility(View.GONE);
        }

        tabNavegacionAdmin.removeAllTabs();
        for (Destino d : destinos) {
            tabNavegacionAdmin.addTab(tabNavegacionAdmin.newTab().setText(d.titulo).setTag(d.tag), false);
        }
        seleccionarTab(String.valueOf(fragmentActivo.getTag()));
        tabNavegacionAdmin.setVisibility(View.VISIBLE);

        // El listener se agrega después de la selección inicial para que no dispare cambios.
        tabNavegacionAdmin.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                String tag = String.valueOf(tab.getTag());
                if (TAG_USUARIOS.equals(tag)) {
                    abrirGestionUsuarios();
                    // Usuarios es otra pantalla: la pestaña vuelve a la sección que seguía visible.
                    tabNavegacionAdmin.post(() -> seleccionarTab(String.valueOf(fragmentActivo.getTag())));
                    return;
                }
                Fragment destino = fragments.get(tag);
                if (destino != null) cambiarFragment(destino);
            }

            @Override public void onTabUnselected(TabLayout.Tab tab) {}

            @Override public void onTabReselected(TabLayout.Tab tab) {
                if (TAG_USUARIOS.equals(String.valueOf(tab.getTag()))) abrirGestionUsuarios();
            }
        });
    }

    private void abrirGestionUsuarios() {
        if (!Login.ROL_ADMIN.equals(rol) || esModoDemo) return;
        Intent intent = new Intent(this, GestionUsuariosActivity.class);
        intent.putExtra(Login.EXTRA_ROL, rol);
        intent.putExtra(GestionUsuariosActivity.EXTRA_USUARIO_ADMIN,
                getIntent().getStringExtra(Login.EXTRA_USUARIO_ACTUAL));
        startActivity(intent);
    }

    private void cerrarSesion() {
        com.google.firebase.auth.FirebaseAuth.getInstance().signOut();
        Intent intent = new Intent(MainActivity.this, Login.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
}
