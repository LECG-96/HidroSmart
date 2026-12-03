package com.devst.hidrosmart.view;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ImageView;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.RatingBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.devst.hidrosmart.R;
import com.devst.hidrosmart.data.DiarioDbHelper;
import com.devst.hidrosmart.modelo.EntradaDiario;
import com.devst.hidrosmart.util.ImagenUtil;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DiarioActivity extends AppCompatActivity {

    private DiarioDbHelper db;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private DiarioAdapter adapter;
    private TextView tvVacio;

    // Datos capturados en el formulario abierto
    private Double latActual, lonActual, luxActual;
    private String fotoActual;
    private File fotoPendiente;
    private TextView tvUbicacionActual;
    private View progresoActual;
    private ImageView ivFotoActual;

    private final ActivityResultLauncher<String[]> permisoUbicacion =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), r -> {
                boolean ok = Boolean.TRUE.equals(r.get(Manifest.permission.ACCESS_FINE_LOCATION))
                        || Boolean.TRUE.equals(r.get(Manifest.permission.ACCESS_COARSE_LOCATION));
                if (ok) obtenerUbicacion();
                else avisar(getString(R.string.diario_permiso_denegado));
            });

    // Intent implícito: ACTION_IMAGE_CAPTURE
    private final ActivityResultLauncher<Uri> tomarFoto =
            registerForActivityResult(new ActivityResultContracts.TakePicture(), ok -> {
                if (Boolean.TRUE.equals(ok) && fotoPendiente != null) {
                    fotoActual = fotoPendiente.getAbsolutePath();
                    mostrarFotoActual();
                } else if (fotoPendiente != null) {
                    fotoPendiente.delete();
                }
            });

    // Intent implícito: selector de fotos del sistema
    private final ActivityResultLauncher<PickVisualMediaRequest> elegirFoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) copiarFoto(uri);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_diario);
        db = new DiarioDbHelper(this);

        tvVacio = findViewById(R.id.tvDiarioVacio);
        RecyclerView rv = findViewById(R.id.rvDiario);
        rv.setLayoutManager(new LinearLayoutManager(this));
        adapter = new DiarioAdapter(new DiarioAdapter.Accion() {
            @Override
            public void editar(EntradaDiario e) {
                mostrarFormulario(e);
            }

            @Override
            public void eliminar(EntradaDiario e) {
                confirmarEliminar(e);
            }

            @Override
            public void verMapa(EntradaDiario e) {
                Intent i = new Intent(DiarioActivity.this, MapaActivity.class);
                i.putExtra(MapaActivity.EXTRA_LAT, e.latitud);
                i.putExtra(MapaActivity.EXTRA_LON, e.longitud);
                startActivity(i);
            }

            @Override
            public void compartir(EntradaDiario e) {
                compartirEntrada(e);
            }
        });
        rv.setAdapter(adapter);

        findViewById(R.id.btnNuevaEntrada).setOnClickListener(v -> mostrarFormulario(null));
        findViewById(R.id.btnMapaGeneral).setOnClickListener(v ->
                startActivity(new Intent(this, MapaActivity.class)));
        findViewById(R.id.btnVolverDiario).setOnClickListener(v -> finish());
        cargar();
    }

    private void cargar() {
        io.execute(() -> {
            try {
                List<EntradaDiario> lista = db.listar();
                runOnUiThread(() -> {
                    adapter.setDatos(lista);
                    actualizarResumen(lista);
                    tvVacio.setVisibility(lista.isEmpty() ? View.VISIBLE : View.GONE);
                });
            } catch (Exception ex) {
                runOnUiThread(() -> avisar(getString(R.string.diario_error_leer)));
            }
        });
    }

    private void actualizarResumen(List<EntradaDiario> lista) {
        int fotos = 0, ubicaciones = 0, suma = 0;
        for (EntradaDiario e : lista) {
            if (e.fotoUri != null) fotos++;
            if (e.latitud != null) ubicaciones++;
            suma += e.calificacion;
        }
        ((TextView) findViewById(R.id.tvResTotal)).setText(String.valueOf(lista.size()));
        ((TextView) findViewById(R.id.tvResFotos)).setText(String.valueOf(fotos));
        ((TextView) findViewById(R.id.tvResUbic)).setText(String.valueOf(ubicaciones));
        ((TextView) findViewById(R.id.tvResSalud)).setText(lista.isEmpty() ? "-"
                : String.format(Locale.getDefault(), "%.1f", suma / (double) lista.size()));
    }

    // Intent implícito: ACTION_SEND
    private void compartirEntrada(EntradaDiario e) {
        String texto = getString(R.string.diario_compartir_formato,
                e.titulo, e.tipo, e.fecha, e.calificacion, e.texto);
        Intent i = new Intent(Intent.ACTION_SEND);
        i.setType("text/plain");
        i.putExtra(Intent.EXTRA_SUBJECT, e.titulo);
        i.putExtra(Intent.EXTRA_TEXT, texto);
        try {
            startActivity(Intent.createChooser(i, getString(R.string.diario_compartir)));
        } catch (ActivityNotFoundException ex) {
            avisar(getString(R.string.error_sin_app));
        }
    }

    private void mostrarFormulario(EntradaDiario existente) {
        View v = getLayoutInflater().inflate(R.layout.dialog_diario, null);
        TextInputLayout tilTitulo = v.findViewById(R.id.tilTituloDiario);
        TextInputLayout tilTexto = v.findViewById(R.id.tilTextoDiario);
        TextInputEditText etTitulo = v.findViewById(R.id.etTituloDiario);
        TextInputEditText etTexto = v.findViewById(R.id.etTextoDiario);
        RadioGroup rgTipo = v.findViewById(R.id.rgTipoDiario);
        RatingBar rating = v.findViewById(R.id.ratingSaludDiario);
        TextView tvLuz = v.findViewById(R.id.tvLuzDiario);
        tvUbicacionActual = v.findViewById(R.id.tvUbicacionDiario);
        progresoActual = v.findViewById(R.id.progresoUbicacion);
        ivFotoActual = v.findViewById(R.id.ivFotoDiario);

        latActual = existente != null ? existente.latitud : null;
        lonActual = existente != null ? existente.longitud : null;
        luxActual = existente != null ? existente.lux : null;
        fotoActual = existente != null ? existente.fotoUri : null;
        final String fotoOriginal = fotoActual;

        if (existente != null) {
            etTitulo.setText(existente.titulo);
            etTexto.setText(existente.texto);
            rating.setRating(existente.calificacion);
            for (int i = 0; i < rgTipo.getChildCount(); i++) {
                RadioButton rb = (RadioButton) rgTipo.getChildAt(i);
                if (rb.getText().toString().equals(existente.tipo)) rb.setChecked(true);
            }
            if (luxActual != null) {
                tvLuz.setText(getString(R.string.diario_luz_valor, luxActual.floatValue()));
            }
        }
        if (latActual != null && lonActual != null) {
            tvUbicacionActual.setText(String.format(Locale.US, "%.5f, %.5f", latActual, lonActual));
        }
        mostrarFotoActual();
        v.findViewById(R.id.btnUbicacionDiario).setOnClickListener(b -> capturarUbicacion());
        v.findViewById(R.id.btnTomarFoto).setOnClickListener(b -> abrirCamara());
        v.findViewById(R.id.btnGaleria).setOnClickListener(b -> elegirFoto.launch(
                new PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                        .build()));

        // Sensor de luz: solo al crear (en edición se conserva la lectura guardada)
        SensorManager sm = (SensorManager) getSystemService(SENSOR_SERVICE);
        Sensor luz = sm.getDefaultSensor(Sensor.TYPE_LIGHT);
        SensorEventListener escucha = new SensorEventListener() {
            @Override
            public void onSensorChanged(SensorEvent ev) {
                luxActual = (double) ev.values[0];
                tvLuz.setText(getString(R.string.diario_luz_valor, ev.values[0]));
            }

            @Override
            public void onAccuracyChanged(Sensor s, int a) {
            }
        };
        if (existente == null && luz == null) {
            tvLuz.setText(R.string.diario_luz_no_disponible);
        }

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(existente == null ? R.string.diario_nueva : R.string.diario_editar)
                .setView(v)
                .setPositiveButton(R.string.diario_guardar, null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        final boolean[] guardado = {false};

        dialogo.setOnShowListener(d -> {
            if (existente == null && luz != null) {
                sm.registerListener(escucha, luz, SensorManager.SENSOR_DELAY_NORMAL);
            }
            dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
                String titulo = etTitulo.getText() == null ? "" : etTitulo.getText().toString().trim();
                String texto = etTexto.getText() == null ? "" : etTexto.getText().toString().trim();
                tilTitulo.setError(null);
                tilTexto.setError(null);

                boolean ok = true;
                if (titulo.length() < 3 || titulo.length() > 60) {
                    tilTitulo.setError(getString(R.string.diario_error_titulo));
                    ok = false;
                }
                if (texto.length() < 5 || texto.length() > 500) {
                    tilTexto.setError(getString(R.string.diario_error_texto));
                    ok = false;
                }
                if (rating.getRating() < 1) {
                    avisar(getString(R.string.diario_error_calificacion));
                    ok = false;
                }
                RadioButton sel = v.findViewById(rgTipo.getCheckedRadioButtonId());
                if (sel == null) {
                    avisar(getString(R.string.diario_error_tipo));
                    ok = false;
                }
                if (!ok) return;

                EntradaDiario e = existente != null ? existente : new EntradaDiario();
                e.titulo = titulo;
                e.texto = texto;
                e.tipo = sel.getText().toString();
                e.calificacion = (int) rating.getRating();
                e.latitud = latActual;
                e.longitud = lonActual;
                e.lux = luxActual;
                e.fotoUri = fotoActual;
                if (existente == null) {
                    e.fecha = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())
                            .format(new Date());
                }
                // Si se reemplazó la foto, borra la anterior
                if (fotoOriginal != null && !fotoOriginal.equals(fotoActual)) {
                    new File(fotoOriginal).delete();
                }
                guardado[0] = true;
                guardar(e);
                dialogo.dismiss();
            });
        });
        dialogo.setOnDismissListener(d -> {
            sm.unregisterListener(escucha);
            // Si se cancela, elimina la foto nueva que no se guardó
            if (!guardado[0] && fotoActual != null && !fotoActual.equals(fotoOriginal)) {
                new File(fotoActual).delete();
            }
            tvUbicacionActual = null;
            progresoActual = null;
            ivFotoActual = null;
        });
        dialogo.show();
    }

    // ---------- Fotos ----------
    private File nuevaRutaFoto() {
        File dir = new File(getFilesDir(), "fotos");
        dir.mkdirs();
        return new File(dir, "foto_" + System.currentTimeMillis() + ".jpg");
    }

    private void abrirCamara() {
        fotoPendiente = nuevaRutaFoto();
        Uri uri = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", fotoPendiente);
        try {
            tomarFoto.launch(uri);
        } catch (ActivityNotFoundException ex) {
            avisar(getString(R.string.diario_sin_camara));
        }
    }

    private void copiarFoto(Uri uri) {
        io.execute(() -> {
            try {
                File f = nuevaRutaFoto();
                try (InputStream in = getContentResolver().openInputStream(uri);
                     OutputStream out = new FileOutputStream(f)) {
                    byte[] buf = new byte[8192];
                    int n;
                    while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                }
                runOnUiThread(() -> {
                    fotoActual = f.getAbsolutePath();
                    mostrarFotoActual();
                });
            } catch (Exception ex) {
                runOnUiThread(() -> avisar(getString(R.string.diario_error_foto)));
            }
        });
    }

    private void mostrarFotoActual() {
        final ImageView iv = ivFotoActual;
        final String ruta = fotoActual;
        if (iv == null) return;
        if (ruta == null) {
            iv.setImageResource(android.R.drawable.ic_menu_gallery);
            return;
        }
        io.execute(() -> {
            Bitmap b = ImagenUtil.decodificar(ruta, 600);
            runOnUiThread(() -> {
                if (b != null && ivFotoActual == iv) iv.setImageBitmap(b);
            });
        });
    }

    // ---------- Ubicación ----------
    private void capturarUbicacion() {
        boolean fine = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        boolean coarse = ContextCompat.checkSelfPermission(this,
                Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
        if (fine || coarse) {
            obtenerUbicacion();
        } else {
            permisoUbicacion.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION});
        }
    }

    @SuppressLint("MissingPermission")
    private void obtenerUbicacion() {
        LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
        String proveedor = null;
        for (String p : new String[]{LocationManager.FUSED_PROVIDER,
                LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER}) {
            if (lm.isProviderEnabled(p)) {
                proveedor = p;
                break;
            }
        }
        if (proveedor == null) {
            avisar(getString(R.string.diario_gps_apagado));
            return;
        }
        if (progresoActual != null) progresoActual.setVisibility(View.VISIBLE);
        lm.getCurrentLocation(proveedor, null, ContextCompat.getMainExecutor(this), loc -> {
            if (progresoActual != null) progresoActual.setVisibility(View.GONE);
            if (loc == null) {
                avisar(getString(R.string.diario_ubicacion_error));
                return;
            }
            latActual = loc.getLatitude();
            lonActual = loc.getLongitude();
            if (tvUbicacionActual != null) {
                tvUbicacionActual.setText(String.format(Locale.US, "%.5f, %.5f", latActual, lonActual));
            }
        });
    }

    // ---------- CRUD ----------
    private void guardar(EntradaDiario e) {
        io.execute(() -> {
            try {
                if (e.id == 0) db.insertar(e);
                else db.actualizar(e);
                runOnUiThread(() -> {
                    avisar(getString(R.string.diario_guardada));
                    cargar();
                });
            } catch (Exception ex) {
                runOnUiThread(() -> avisar(getString(R.string.diario_error_guardar)));
            }
        });
    }

    private void confirmarEliminar(EntradaDiario e) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.diario_eliminar_titulo)
                .setMessage(getString(R.string.diario_eliminar_msg, e.titulo))
                .setPositiveButton(R.string.diario_eliminar, (d, w) -> io.execute(() -> {
                    try {
                        db.eliminar(e.id);
                        if (e.fotoUri != null) new File(e.fotoUri).delete();
                        runOnUiThread(() -> {
                            avisar(getString(R.string.diario_eliminada));
                            cargar();
                        });
                    } catch (Exception ex) {
                        runOnUiThread(() -> avisar(getString(R.string.diario_error_guardar)));
                    }
                }))
                .setNegativeButton(android.R.string.cancel, null)
                .show();
    }

    private void avisar(String msg) {
        if (!isFinishing()) Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
        db.close();
    }
}