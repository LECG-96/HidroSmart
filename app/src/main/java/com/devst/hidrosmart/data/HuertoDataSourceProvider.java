package com.devst.hidrosmart.data;

import android.content.Context;

/** Punto único para seleccionar la fuente de datos activa de la aplicación. */
public final class HuertoDataSourceProvider {
    private static GestionUsuariosDataSource usuarios;
    private static ComentarioLocalDataSource comentarios;
    private static HistorialLocalDataSource historial;
    private static HistorialMedicionesDataSource mediciones;

    private HuertoDataSourceProvider() {}
    private static final boolean USAR_SIMULADOR = true;
    private static String sufijoColeccion() { return USAR_SIMULADOR ? "_sim" : ""; }

    public static HuertoDataSource get()
    {

        if (USAR_SIMULADOR) return SimuladorRepository.getInstancia();
        throw new IllegalStateException("La fuente real (MQTT) aún no está implementada.");

    }

    /** Cambiar a false cuando exista la fuente real (MQTT). */

    public static boolean esSimulador() { return USAR_SIMULADOR; }



    public static synchronized GestionUsuariosDataSource getAutenticacion(Context context) {
        if (usuarios == null) {
            usuarios = new UsuarioFirestore(context.getApplicationContext());
        }
        return usuarios;
    }

    public static synchronized ComentarioLocalDataSource getComentarios(Context context) {
        if (comentarios == null) {
            comentarios = new ComentarioFirestore();
        }
        return comentarios;
    }

    public static synchronized HistorialLocalDataSource getHistorial(Context context)
    {
        if (historial == null)
        {
            historial = new HistorialFirestore("eventos_alerta" + sufijoColeccion());
        }

        return historial;
    }

    public static synchronized HistorialMedicionesDataSource getHistorialMediciones(Context context)
    {
        if (mediciones == null)
        {
            mediciones = new MedicionesFirestore("mediciones" + sufijoColeccion());
        }

        return mediciones;

    }
}