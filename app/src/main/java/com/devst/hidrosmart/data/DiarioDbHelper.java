package com.devst.hidrosmart.data;
import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import com.devst.hidrosmart.modelo.EntradaDiario;

import java.util.ArrayList;
import java.util.List;
public class DiarioDbHelper extends SQLiteOpenHelper
{
    private static final String DB = "diario.db";
    private static final int VERSION = 1;
    private static final String TABLA = "entradas";

    public DiarioDbHelper(Context c) {
        super(c, DB, null, VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLA + " ("
                + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                + "titulo TEXT NOT NULL,"
                + "texto TEXT NOT NULL,"
                + "tipo TEXT NOT NULL,"
                + "calificacion INTEGER NOT NULL,"
                + "foto_uri TEXT,"
                + "latitud REAL,"
                + "longitud REAL,"
                + "lux REAL,"
                + "fecha TEXT NOT NULL)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int viejo, int nuevo) {
        db.execSQL("DROP TABLE IF EXISTS " + TABLA);
        onCreate(db);
    }

    private ContentValues valores(EntradaDiario e) {
        ContentValues v = new ContentValues();
        v.put("titulo", e.titulo);
        v.put("texto", e.texto);
        v.put("tipo", e.tipo);
        v.put("calificacion", e.calificacion);
        v.put("foto_uri", e.fotoUri);
        v.put("latitud", e.latitud);
        v.put("longitud", e.longitud);
        v.put("lux", e.lux);
        v.put("fecha", e.fecha);
        return v;
    }

    public long insertar(EntradaDiario e) {
        return getWritableDatabase().insertOrThrow(TABLA, null, valores(e));
    }

    public int actualizar(EntradaDiario e) {
        return getWritableDatabase().update(TABLA, valores(e), "id=?",
                new String[]{String.valueOf(e.id)});
    }

    public int eliminar(long id) {
        return getWritableDatabase().delete(TABLA, "id=?", new String[]{String.valueOf(id)});
    }

    public List<EntradaDiario> listar() {
        List<EntradaDiario> lista = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLA, null, null, null,
                null, null, "id DESC")) {
            while (c.moveToNext()) {
                EntradaDiario e = new EntradaDiario();
                e.id = c.getLong(c.getColumnIndexOrThrow("id"));
                e.titulo = c.getString(c.getColumnIndexOrThrow("titulo"));
                e.texto = c.getString(c.getColumnIndexOrThrow("texto"));
                e.tipo = c.getString(c.getColumnIndexOrThrow("tipo"));
                e.calificacion = c.getInt(c.getColumnIndexOrThrow("calificacion"));
                e.fotoUri = c.getString(c.getColumnIndexOrThrow("foto_uri"));
                e.fecha = c.getString(c.getColumnIndexOrThrow("fecha"));
                int iLat = c.getColumnIndexOrThrow("latitud");
                int iLon = c.getColumnIndexOrThrow("longitud");
                int iLux = c.getColumnIndexOrThrow("lux");
                e.latitud = c.isNull(iLat) ? null : c.getDouble(iLat);
                e.longitud = c.isNull(iLon) ? null : c.getDouble(iLon);
                e.lux = c.isNull(iLux) ? null : c.getDouble(iLux);
                lista.add(e);
            }
        }
        return lista;
    }

}
