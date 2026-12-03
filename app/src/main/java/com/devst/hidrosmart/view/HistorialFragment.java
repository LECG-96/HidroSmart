package com.devst.hidrosmart.view;

import android.os.Bundle;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import android.content.ContentResolver;
import android.app.Activity;
import android.content.Context;
import android.text.InputType;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.appcompat.app.AlertDialog;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;


import com.devst.hidrosmart.R;
import com.devst.hidrosmart.modelo.ComentarioUsuario;
import com.devst.hidrosmart.modelo.EventoAlerta;
import com.devst.hidrosmart.modelo.HuertoSnapshot;
import com.devst.hidrosmart.modelo.MedicionMuestra;
import com.devst.hidrosmart.modelo.PerfilCultivo;
import com.devst.hidrosmart.viewmodel.HuertoViewModel;
import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import com.google.android.material.button.MaterialButton;

public class HistorialFragment extends Fragment {

    private HuertoViewModel viewModel;

    private Spinner spnTorreComentario;
    private EditText etComentario;
    private Button btnEnviarComentario;
    private TextView tvEstadoConexion;
    private TextView tvAlertasReales;
    private LinearLayout contenedorAlertasActivas;
    private boolean verTodasAlertas = false;
    private static final int ALERTAS_VISIBLES = 3;
    private LinearLayout contenedorObservaciones;
    private LinearLayout contenedorEventos;
    private static final int EVENTOS_VISIBLES = 5;
    private boolean verTodosEventos = false;
    private TextView tvTituloObservaciones;
    private LinearLayout layoutHistorialEventos;
    private Button btnAtenderAlertas;
    private Spinner spnTorreGrafico, spnVariableGrafico, spnPeriodoGrafico;
    private GraficoMedicionesView graficoMediciones;
    private TextView tvResumenMediciones;
    private Button btnExportarHistorial;
    private LinearLayout layoutGraficoMediciones;

    // Control para no resetear el spinner a cada segundo
    private final List<String> opcionesPrevias = new ArrayList<>();
    private final List<String> opcionesGraficoPrevias = new ArrayList<>();
    private List<HuertoSnapshot> torresDisponibles = new ArrayList<>();
    private boolean conectadoReal = false;
    private boolean datosRealesDisponibles = false;
    private boolean esModoDemo = false;
    private boolean esModoAdmin = false;
    private List<MedicionMuestra> muestrasExportables = new ArrayList<>();
    private List<EventoAlerta> eventosExportables = new ArrayList<>();
    private final ExecutorService exportador = Executors.newSingleThreadExecutor();
    private ActivityResultLauncher<String> crearArchivoCsv;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        crearArchivoCsv = registerForActivityResult(new ActivityResultContracts.CreateDocument("text/csv"),
                this::guardarCsvEnUri);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_historial, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(requireActivity()).get(HuertoViewModel.class);

        spnTorreComentario = view.findViewById(R.id.spnTorreComentario);
        etComentario = view.findViewById(R.id.etComentario);
        btnEnviarComentario = view.findViewById(R.id.btnEnviarComentario);
        tvEstadoConexion = view.findViewById(R.id.tvEstadoConexion);
        tvAlertasReales = view.findViewById(R.id.tvAlertasReales);
        contenedorAlertasActivas = view.findViewById(R.id.contenedorAlertasActivas);
        contenedorObservaciones = view.findViewById(R.id.contenedorObservaciones);
        tvTituloObservaciones = view.findViewById(R.id.tvTituloObservaciones);
        contenedorEventos = view.findViewById(R.id.contenedorEventos);        layoutHistorialEventos = view.findViewById(R.id.layoutHistorialEventos);
        btnAtenderAlertas = view.findViewById(R.id.btnAtenderAlertas);
        spnTorreGrafico = view.findViewById(R.id.spnTorreGrafico);
        spnVariableGrafico = view.findViewById(R.id.spnVariableGrafico);
        spnPeriodoGrafico = view.findViewById(R.id.spnPeriodoGrafico);
        graficoMediciones = view.findViewById(R.id.graficoMediciones);
        tvResumenMediciones = view.findViewById(R.id.tvResumenMediciones);
        btnExportarHistorial = view.findViewById(R.id.btnExportarHistorial);
        layoutGraficoMediciones = view.findViewById(R.id.layoutGraficoMediciones);
        esModoDemo = requireActivity().getIntent()
                .getBooleanExtra(MainActivity.EXTRA_MODO_DEMO, false);
        esModoAdmin = Login.ROL_ADMIN.equals(requireActivity().getIntent().getStringExtra(Login.EXTRA_ROL))
                && !esModoDemo;
        if (esModoAdmin) tvTituloObservaciones.setText(R.string.historial_todas_observaciones);
        btnAtenderAlertas.setOnClickListener(v -> viewModel.marcarAlertasActivasAtendidas());
        btnExportarHistorial.setOnClickListener(v -> crearArchivoCsv.launch("HidroSmart_historial.csv"));
        configurarGrafico();
        viewModel.getConectadoSistemaReal().observe(getViewLifecycleOwner(), conectado -> {
            conectadoReal = Boolean.TRUE.equals(conectado);
            actualizarEstadoConexion();
            actualizarAlertasReales();
        });
        viewModel.getDatosRealesDisponibles().observe(getViewLifecycleOwner(), disponibles -> {
            datosRealesDisponibles = esModoDemo || Boolean.TRUE.equals(disponibles);
            actualizarEstadoConexion();
            actualizarSelectorTorre();
            actualizarAlertasReales();
            actualizarVisibilidadHistorial();
        });
        viewModel.getAlertasActivas().observe(getViewLifecycleOwner(), this::mostrarAlertasActivas);
        viewModel.getHistorialAlertas().observe(getViewLifecycleOwner(), eventos -> {
            eventosExportables = eventos == null ? new ArrayList<>() : new ArrayList<>(eventos);
            mostrarHistorialEventos(eventos);
        });
        viewModel.getMedicionesHistorial().observe(getViewLifecycleOwner(), muestras -> {
            muestrasExportables = muestras == null ? new ArrayList<>() : new ArrayList<>(muestras);
            mostrarMediciones(muestras);
        });
        String usuarioActual = requireActivity().getIntent().getStringExtra(Login.EXTRA_USUARIO_ACTUAL);
        if (usuarioActual == null) usuarioActual = "user";
        final String remitente = usuarioActual;

        viewModel.getComentarios().observe(getViewLifecycleOwner(),
                comentarios ->
                mostrarObservacionesGuardadas(comentarios, remitente));

        viewModel.getListaTorres().observe(getViewLifecycleOwner(), torres -> {
            if (torres == null) return;
            torresDisponibles = torres;
            actualizarSelectorTorre();
            actualizarSelectorGrafico();
        });

        btnEnviarComentario.setOnClickListener(v -> {
            String texto = etComentario.getText().toString().trim();
            if (texto.isEmpty()) {
                Toast.makeText(requireContext(), R.string.mensaje_escribe_observacion, Toast.LENGTH_SHORT).show();
                return;
            }

            if (spnTorreComentario.getSelectedItem() == null) {
                Toast.makeText(requireContext(), R.string.mensaje_selecciona_torre, Toast.LENGTH_SHORT).show();
                return;
            }

            String torreSeleccionada = spnTorreComentario.getSelectedItem().toString();
            btnEnviarComentario.setEnabled(false);
            String exito = getString(R.string.mensaje_observacion_enviada);

            viewModel.registrarComentario(remitente, torreSeleccionada, texto, error -> {
                Activity actividad = getActivity();
                if (actividad == null) return;
                actividad.runOnUiThread(() -> {
                    if (!isAdded()) return;
                    btnEnviarComentario.setEnabled(true);
                    if (error == null) etComentario.setText("");
                    Toast.makeText(actividad, error == null ? exito : error, Toast.LENGTH_SHORT).show();
                });
            });
        });
    }

    private void guardarCsvEnUri(Uri uri) {
        if (uri == null || !isAdded()) return;
        ContentResolver resolver = requireContext().getContentResolver();
        Activity actividad = getActivity();
        List<MedicionMuestra> muestras = new ArrayList<>(muestrasExportables);
        List<EventoAlerta> eventos = new ArrayList<>(eventosExportables);
        boolean esDemo = esModoDemo;
        exportador.execute(() -> {
            boolean guardado = false;
            try (OutputStream salida = resolver.openOutputStream(uri);
                 BufferedWriter writer = salida == null ? null : new BufferedWriter(
                         new OutputStreamWriter(salida, StandardCharsets.UTF_8))) {
                if (writer == null) throw new IOException("No se pudo abrir el archivo");
                writer.write('\uFEFF');
                writer.write("origen;tipo;fecha_hora;torre;cultivo;variable;valor;estado;detalle\n");
                SimpleDateFormat formato = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
                String origen = esDemo ? "DEMO" : "HidroSmart";
                for (MedicionMuestra muestra : muestras) {
                    escribirFila(writer, origen, "MEDICION", formato.format(new Date(muestra.fechaMillis)),
                            String.valueOf(muestra.torre), muestra.cultivo, muestra.variable,
                            String.valueOf(muestra.valor), "", "");
                }
                for (EventoAlerta evento : eventos) {
                    escribirFila(writer, origen, "ALERTA", evento.fechaHora,
                            String.valueOf(evento.torre), evento.cultivo, evento.variable,
                            String.valueOf(evento.valor), evento.tipo + (evento.atendida ? " · ATENDIDA" : " · PENDIENTE"),
                            evento.accion);
                }
                guardado = true;
            } catch (Exception ignored) { }
            final boolean resultado = guardado;
            if (actividad != null) actividad.runOnUiThread(() -> {
                if (!isAdded()) return;
                Toast.makeText(actividad, resultado ? R.string.historial_exportacion_exitosa
                        : R.string.historial_exportacion_error, Toast.LENGTH_LONG).show();
            });
        });
    }

    private void escribirFila(BufferedWriter writer, String... columnas) throws IOException {
        for (int i = 0; i < columnas.length; i++) {
            if (i > 0) writer.write(';');
            String valor = columnas[i] == null ? "" : columnas[i];
            writer.write('"');
            writer.write(valor.replace("\"", "\"\""));
            writer.write('"');
        }
        writer.write('\n');
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        exportador.shutdown();
    }

    private void configurarGrafico() {
        ArrayAdapter<String> variables = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, getResources().getStringArray(R.array.historial_variable_nombres));
        variables.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnVariableGrafico.setAdapter(variables);

        ArrayAdapter<String> periodos = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, getResources().getStringArray(R.array.historial_periodo_nombres));
        periodos.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnPeriodoGrafico.setAdapter(periodos);

        android.widget.AdapterView.OnItemSelectedListener cambios = new android.widget.AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                cargarGraficoSeleccionado();
            }

            @Override
            public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        };
        spnVariableGrafico.setOnItemSelectedListener(cambios);
        spnPeriodoGrafico.setOnItemSelectedListener(cambios);
        spnTorreGrafico.setOnItemSelectedListener(cambios);
    }

    private void actualizarSelectorGrafico() {
        List<String> nuevasOpciones = new ArrayList<>();
        for (HuertoSnapshot huerto : torresDisponibles) {
            nuevasOpciones.add(getString(R.string.formato_torre_cultivo,
                    huerto.idx, nombreCultivoLocalizado(huerto.perfil)));
        }
        if (nuevasOpciones.equals(opcionesGraficoPrevias)) return;
        int posicion = spnTorreGrafico.getSelectedItemPosition();
        opcionesGraficoPrevias.clear();
        opcionesGraficoPrevias.addAll(nuevasOpciones);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, nuevasOpciones);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnTorreGrafico.setAdapter(adapter);
        if (posicion >= 0 && posicion < nuevasOpciones.size()) spnTorreGrafico.setSelection(posicion);
    }

    private void cargarGraficoSeleccionado() {
        if (spnVariableGrafico.getSelectedItemPosition() < 0
                || spnPeriodoGrafico.getSelectedItemPosition() < 0) return;
        int posicionTorre = spnTorreGrafico.getSelectedItemPosition();
        int torre = posicionTorre >= 0 && posicionTorre < torresDisponibles.size()
                ? torresDisponibles.get(posicionTorre).idx : 1;
        String[] claves = getResources().getStringArray(R.array.historial_variable_claves);
        int posicionVariable = spnVariableGrafico.getSelectedItemPosition();
        if (posicionVariable >= claves.length) return;
        long[] periodos = {60L * 60L * 1000L, 6L * 60L * 60L * 1000L, 24L * 60L * 60L * 1000L};
        int posicionPeriodo = Math.min(spnPeriodoGrafico.getSelectedItemPosition(), periodos.length - 1);
        viewModel.cargarMediciones(torre, claves[posicionVariable], periodos[posicionPeriodo]);
    }

    private void mostrarMediciones(List<MedicionMuestra> muestras) {
        if (graficoMediciones == null || tvResumenMediciones == null) return;
        graficoMediciones.setMuestras(muestras);
        if (muestras == null || muestras.isEmpty()) {
            graficoMediciones.setMensajeVacio(getString(R.string.historial_grafico_sin_muestras));
            tvResumenMediciones.setText(R.string.historial_grafico_vacio);
            return;
        }
        String[] unidades = getResources().getStringArray(R.array.historial_variable_unidades);
        int variable = Math.min(spnVariableGrafico.getSelectedItemPosition(), unidades.length - 1);
        MedicionMuestra ultima = muestras.get(muestras.size() - 1);
        tvResumenMediciones.setText(getString(R.string.historial_grafico_resumen,
                ultima.valor, unidades[variable], muestras.size()));
    }

    private String nombreCultivoLocalizado(PerfilCultivo perfil) {
        if (perfil == null) return "Cultivo";
        switch (perfil.clave) {
            case "guia": return getString(R.string.cultivo_guia);
            case "lechuga": return getString(R.string.cultivo_lechuga);
            case "albahaca": return getString(R.string.cultivo_albahaca);
            case "menta": return getString(R.string.cultivo_menta);
            case "cilantro": return getString(R.string.cultivo_cilantro);
            case "acelga": return getString(R.string.cultivo_acelga);
            case "tomate_cherry": return getString(R.string.cultivo_tomate_cherry);
            default: return perfil.nombre;
        }
    }

    private String nombreCultivoLocalizado(String clave) {
        PerfilCultivo perfil = PerfilCultivo.porClave(clave);
        return perfil == null ? clave : nombreCultivoLocalizado(perfil);
    }

    private void actualizarSelectorTorre() {
        List<String> nuevasOpciones = new ArrayList<>();
        boolean datosLocalesDisponibles = esModoDemo || (esModoAdmin && viewModel.esSimulador());
        if (!datosLocalesDisponibles && !datosRealesDisponibles) {
            nuevasOpciones.add(getString(R.string.historial_torre_sin_conexion));
        } else {
            for (HuertoSnapshot huerto : torresDisponibles) {
                nuevasOpciones.add(getString(R.string.formato_torre_cultivo,
                        huerto.idx, nombreCultivoLocalizado(huerto.perfil)));
            }
        }

        if (nuevasOpciones.equals(opcionesPrevias)) return;
        int posicionSeleccionada = spnTorreComentario.getSelectedItemPosition();
        opcionesPrevias.clear();
        opcionesPrevias.addAll(nuevasOpciones);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(requireContext(),
                android.R.layout.simple_spinner_item, nuevasOpciones);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spnTorreComentario.setAdapter(adapter);
        if (posicionSeleccionada >= 0 && posicionSeleccionada < nuevasOpciones.size()) {
            spnTorreComentario.setSelection(posicionSeleccionada);
        }
        spnTorreComentario.setEnabled((esModoDemo || (esModoAdmin && viewModel.esSimulador()) || datosRealesDisponibles)
                && !nuevasOpciones.isEmpty());
    }

    private void actualizarEstadoConexion() {
        if (esModoDemo) {
            tvEstadoConexion.setText(R.string.historial_demo_simulacion);
            return;
        }
        if (esModoAdmin && viewModel.esSimulador() && !conectadoReal) {
            tvEstadoConexion.setText(R.string.historial_admin_simulacion);
            return;
        }
        if (!conectadoReal) {
            tvEstadoConexion.setText(R.string.historial_sin_conexion);
        } else if (!datosRealesDisponibles) {
            tvEstadoConexion.setText(R.string.historial_esperando_datos);
        } else {
            tvEstadoConexion.setText(R.string.historial_conectado);
        }
    }

    private void actualizarAlertasReales() {
        if (tvAlertasReales == null || viewModel == null) return;
        if (!esModoDemo && !(esModoAdmin && viewModel.esSimulador()) && !datosRealesDisponibles) {
            tvAlertasReales.setVisibility(View.VISIBLE);
            if (contenedorAlertasActivas != null) contenedorAlertasActivas.setVisibility(View.GONE);
            tvAlertasReales.setText(conectadoReal
                    ? R.string.historial_alertas_esperando_datos
                    : R.string.historial_alertas_sin_conexion);
            btnAtenderAlertas.setVisibility(View.GONE);
            return;
        }
        mostrarAlertasActivas(viewModel.getAlertasActivas().getValue());
    }

    private void mostrarAlertasActivas(List<EventoAlerta> alertas) {
        if (tvAlertasReales == null || contenedorAlertasActivas == null) return;
        if (!esModoDemo && !(esModoAdmin && viewModel.esSimulador()) && !datosRealesDisponibles) {
            actualizarAlertasReales();
            return;
        }
        contenedorAlertasActivas.removeAllViews();
        if (alertas == null || alertas.isEmpty()) {
            contenedorAlertasActivas.setVisibility(View.GONE);
            tvAlertasReales.setVisibility(View.VISIBLE);
            tvAlertasReales.setText(R.string.historial_alertas_vacias);
            btnAtenderAlertas.setVisibility(View.GONE);
            return;
        }
        tvAlertasReales.setVisibility(View.GONE);
        contenedorAlertasActivas.setVisibility(View.VISIBLE);

        boolean hayPendientes = false;
        for (EventoAlerta alerta : alertas) hayPendientes |= !alerta.atendida;

        int total = alertas.size();
        int limite = verTodasAlertas ? total : Math.min(ALERTAS_VISIBLES, total);
        for (int i = 0; i < limite; i++) {
            contenedorAlertasActivas.addView(crearFilaAlerta(alertas.get(i)));
        }
        if (total > ALERTAS_VISIBLES) {
            MaterialButton verMas = new MaterialButton(requireContext(), null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            verMas.setText(verTodasAlertas ? getString(R.string.alertas_ver_menos)
                    : getString(R.string.alertas_ver_todas, total));
            verMas.setOnClickListener(v -> {
                verTodasAlertas = !verTodasAlertas;
                mostrarAlertasActivas(alertas);
            });
            contenedorAlertasActivas.addView(verMas);
        }

        btnAtenderAlertas.setVisibility(View.VISIBLE);
        btnAtenderAlertas.setEnabled(hayPendientes);
        btnAtenderAlertas.setText(hayPendientes
                ? R.string.historial_atender_alertas
                : R.string.historial_alertas_revisadas);
    }

    private View crearFilaAlerta(EventoAlerta alerta) {
        float d = getResources().getDisplayMetrics().density;
        LinearLayout fila = new LinearLayout(requireContext());
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setPadding(0, Math.round(8 * d), 0, Math.round(8 * d));

        View punto = new View(requireContext());
        GradientDrawable fondo = new GradientDrawable();
        fondo.setShape(GradientDrawable.OVAL);
        fondo.setColor(requireContext().getColor(
                alerta.atendida ? R.color.alerta_ok : R.color.alerta_error));
        punto.setBackground(fondo);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(
                Math.round(10 * d), Math.round(10 * d));
        pp.topMargin = Math.round(5 * d);
        pp.setMarginEnd(Math.round(10 * d));
        fila.addView(punto, pp);

        LinearLayout textos = new LinearLayout(requireContext());
        textos.setOrientation(LinearLayout.VERTICAL);

        TextView titulo = new TextView(requireContext());
        titulo.setText(String.format(Locale.getDefault(), "%s · %s (%.1f)",
                alerta.variable.replace('_', ' ').toUpperCase(Locale.getDefault()),
                alerta.nivel.toUpperCase(Locale.getDefault()), alerta.valor));
        titulo.setTextColor(requireContext().getColor(R.color.texto_principal));
        titulo.setTextSize(14);
        titulo.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView detalle = new TextView(requireContext());
        detalle.setText(getString(R.string.historial_alerta_detalle_formato,
                alerta.torre, nombreCultivoLocalizado(alerta.cultivo),
                getString(alerta.atendida ? R.string.historial_evento_atendida
                        : R.string.historial_evento_pendiente)));
        detalle.setTextColor(requireContext().getColor(R.color.texto_secundario));
        detalle.setTextSize(12);

        TextView accion = new TextView(requireContext());
        accion.setText(alerta.accion);
        accion.setTextColor(requireContext().getColor(R.color.texto_terciario));
        accion.setTextSize(12);
        accion.setMaxLines(2);
        accion.setEllipsize(TextUtils.TruncateAt.END);

        textos.addView(titulo);
        textos.addView(detalle);
        textos.addView(accion);
        fila.addView(textos, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        return fila;
    }
    private void mostrarHistorialEventos(List<EventoAlerta> eventos) {
        if (contenedorEventos == null || layoutHistorialEventos == null) return;
        boolean visible = actualizarVisibilidadHistorial();
        if (!visible) return;

        contenedorEventos.removeAllViews();
        if (eventos == null || eventos.isEmpty()) {
            TextView vacio = new TextView(requireContext());
            vacio.setText(R.string.historial_eventos_vacio);
            vacio.setTextColor(requireContext().getColor(R.color.texto_secundario));
            vacio.setTextSize(13);
            contenedorEventos.addView(vacio);
            return;
        }

        int limite = verTodosEventos ? eventos.size() : Math.min(EVENTOS_VISIBLES, eventos.size());
        for (int i = 0; i < limite; i++) {
            contenedorEventos.addView(crearFilaEvento(eventos.get(i)));
        }
        if (eventos.size() > EVENTOS_VISIBLES) {
            contenedorEventos.addView(botonTexto(
                    verTodosEventos ? R.string.historial_ver_menos : R.string.historial_ver_mas,
                    v -> {
                        verTodosEventos = !verTodosEventos;
                        mostrarHistorialEventos(eventosExportables);
                    }));
        }
    }

    private View crearFilaEvento(EventoAlerta e) {
        Context ctx = requireContext();
        boolean activada = EventoAlerta.ACTIVA.equals(e.tipo);
        boolean resuelta = EventoAlerta.RESUELTA.equals(e.tipo);

        LinearLayout fila = new LinearLayout(ctx);
        fila.setOrientation(LinearLayout.VERTICAL);

        LinearLayout cuerpo = new LinearLayout(ctx);
        cuerpo.setOrientation(LinearLayout.HORIZONTAL);
        cuerpo.setPadding(0, aPx(10), 0, aPx(10));

        // Punto de color: rojo si se activó, verde si se resolvió.
        android.graphics.drawable.GradientDrawable circulo = new android.graphics.drawable.GradientDrawable();
        circulo.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circulo.setColor(ctx.getColor(activada ? R.color.alerta_error : R.color.alerta_ok));
        View punto = new View(ctx);
        punto.setBackground(circulo);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(aPx(10), aPx(10));
        pp.setMargins(0, aPx(5), aPx(12), 0);
        cuerpo.addView(punto, pp);

        LinearLayout textos = new LinearLayout(ctx);
        textos.setOrientation(LinearLayout.VERTICAL);

        TextView titulo = new TextView(ctx);
        titulo.setText(nombreVariable(e.variable) + " · " + nombreNivel(e.nivel)
                + " (" + String.format(Locale.getDefault(), "%.1f", e.valor) + ")");
        titulo.setTextColor(ctx.getColor(R.color.texto_principal));
        titulo.setTextSize(14);
        titulo.setTypeface(null, android.graphics.Typeface.BOLD);

        TextView detalle = new TextView(ctx);
        detalle.setText(getString(R.string.formato_torre_cultivo, e.torre, nombreCultivoLocalizado(e.cultivo))
                + " · " + e.fechaHora);
        detalle.setTextColor(ctx.getColor(R.color.texto_secundario));
        detalle.setTextSize(12);

        boolean pendiente = activada && !e.atendida;
        TextView estado = new TextView(ctx);
        estado.setText(getString(activada ? R.string.historial_evento_activada
                : R.string.historial_evento_resuelta)
                + " · " + getString(resuelta ? R.string.historial_evento_cerrada
                : (e.atendida ? R.string.historial_evento_atendida : R.string.historial_evento_pendiente)));
        estado.setTextColor(ctx.getColor(pendiente ? R.color.alerta_error : R.color.texto_terciario));
        estado.setTextSize(12);

        textos.addView(titulo);
        textos.addView(detalle);
        textos.addView(estado);
        cuerpo.addView(textos);
        fila.addView(cuerpo);

        View divisor = new View(ctx);
        divisor.setBackgroundColor(ctx.getColor(R.color.divisor));
        fila.addView(divisor, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, aPx(1)));
        return fila;
    }

    private String nombreVariable(String clave) {
        String[] claves = getResources().getStringArray(R.array.historial_variable_claves);
        String[] nombres = getResources().getStringArray(R.array.historial_variable_nombres);
        for (int i = 0; i < claves.length && i < nombres.length; i++) {
            if (claves[i].equals(clave)) return nombres[i];
        }
        return clave == null ? "" : clave.replace('_', ' ');
    }

    private String nombreNivel(String nivel) {
        if ("critico".equals(nivel)) return getString(R.string.nivel_alerta_critico);
        if ("bajo".equals(nivel)) return getString(R.string.nivel_alerta_bajo);
        if ("alto".equals(nivel)) return getString(R.string.nivel_alerta_alto);
        return nivel == null ? "" : nivel;
    }
    private boolean actualizarVisibilidadHistorial() {
        boolean visible = esModoDemo || (esModoAdmin && viewModel.esSimulador()) || datosRealesDisponibles;
        if (layoutHistorialEventos != null) {
            layoutHistorialEventos.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
        if (layoutGraficoMediciones != null) {
            layoutGraficoMediciones.setVisibility(visible ? View.VISIBLE : View.GONE);
        }
        return visible;
    }

    private void mostrarObservacionesGuardadas(List<ComentarioUsuario> comentarios, String usuarioActual) {
        contenedorObservaciones.removeAllViews();
        int mostradas = 0;
        if (comentarios != null) {
            for (ComentarioUsuario c : comentarios) {
                boolean esAutor = usuarioActual.equals(c.usuario);
                if (!esModoAdmin && !esAutor) continue;
                contenedorObservaciones.addView(crearItemObservacion(c, esAutor));
                mostradas++;
            }
        }
        if (mostradas == 0) {
            TextView vacio = new TextView(requireContext());
            vacio.setText(esModoAdmin ? R.string.historial_sin_observaciones_admin : R.string.historial_sin_observaciones);            vacio.setTextColor(requireContext().getColor(R.color.texto_secundario));
            vacio.setTextSize(13);
            contenedorObservaciones.addView(vacio);
        }
    }

    private View crearItemObservacion(ComentarioUsuario c, boolean esAutor) {
        Context ctx = requireContext();
        LinearLayout item = new LinearLayout(ctx);
        item.setOrientation(LinearLayout.VERTICAL);
        item.setPadding(0, aPx(8), 0, aPx(8));

        String detalle = getString(R.string.historial_observacion_formato, c.fechaHora, c.torre, c.mensaje);
        if (esModoAdmin && !esAutor) detalle = c.usuario + " · " + detalle;
        if (c.editado) detalle += " " + getString(R.string.obs_editada);

        TextView texto = new TextView(ctx);
        texto.setText(detalle);
        texto.setTextColor(ctx.getColor(R.color.texto_secundario));
        texto.setTextSize(13);
        item.addView(texto);

        // Editar: solo el autor. Eliminar: el autor o un admin.
        if (c.id != null && (esAutor || esModoAdmin)) {
            LinearLayout acciones = new LinearLayout(ctx);
            acciones.setOrientation(LinearLayout.HORIZONTAL);
            if (esAutor) {
                acciones.addView(botonTexto(R.string.obs_editar, v -> mostrarEditarObservacion(c)));
            }
            acciones.addView(botonTexto(R.string.obs_eliminar, v -> confirmarEliminarObservacion(c)));
            item.addView(acciones);
        }

        View divisor = new View(ctx);
        divisor.setBackgroundColor(ctx.getColor(R.color.divisor));
        item.addView(divisor, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, aPx(1)));
        return item;
    }

    private MaterialButton botonTexto(int textoRes, View.OnClickListener accion) {
        MaterialButton boton = new MaterialButton(requireContext(), null, android.R.attr.borderlessButtonStyle);
        boton.setText(textoRes);
        boton.setOnClickListener(accion);
        return boton;
    }

    private void mostrarEditarObservacion(ComentarioUsuario c) {
        Context ctx = requireContext();
        EditText campo = new EditText(ctx);
        campo.setText(c.mensaje);
        campo.setSelection(campo.getText().length());
        campo.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        LinearLayout contenedor = new LinearLayout(ctx);
        contenedor.setPadding(aPx(20), aPx(8), aPx(20), 0);
        contenedor.addView(campo, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        String exito = getString(R.string.obs_actualizada);
        AlertDialog dialogo = new AlertDialog.Builder(ctx)
                .setTitle(R.string.obs_editar_titulo)
                .setView(contenedor)
                .setNegativeButton(R.string.accion_cancelar, null)
                .setPositiveButton(R.string.accion_guardar, null)
                .create();
        dialogo.setOnShowListener(i -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String nuevo = campo.getText().toString().trim();
                    if (nuevo.isEmpty()) {
                        Toast.makeText(ctx, R.string.mensaje_escribe_observacion, Toast.LENGTH_SHORT).show();
                        return;
                    }
                    dialogo.dismiss();
                    viewModel.actualizarComentario(c.id, nuevo, error -> avisar(error == null ? exito : error));
                }));
        dialogo.show();
    }

    private void confirmarEliminarObservacion(ComentarioUsuario c) {
        String exito = getString(R.string.obs_eliminada);
        new AlertDialog.Builder(requireContext())
                .setTitle(R.string.obs_eliminar_titulo)
                .setMessage(R.string.obs_confirmar_eliminar)
                .setNegativeButton(R.string.accion_cancelar, null)
                .setPositiveButton(R.string.accion_confirmar, (d, w) ->
                        viewModel.eliminarComentario(c.id, error -> avisar(error == null ? exito : error)))
                .show();
    }

    /** El callback del ViewModel llega desde un hilo secundario. */
    private void avisar(String mensaje) {
        Activity actividad = getActivity();
        if (actividad == null) return;
        actividad.runOnUiThread(() -> Toast.makeText(actividad, mensaje, Toast.LENGTH_SHORT).show());
    }

    private int aPx(float dp) {
        return Math.round(dp * getResources().getDisplayMetrics().density);
    }
}
