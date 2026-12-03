package com.devst.hidrosmart.view;

import android.os.Bundle;
import android.widget.Toast;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

import androidx.appcompat.app.AppCompatActivity;

import com.devst.hidrosmart.R;
import com.devst.hidrosmart.data.DiarioDbHelper;
import com.devst.hidrosmart.modelo.EntradaDiario;

import org.osmdroid.config.Configuration;
import org.osmdroid.tileprovider.tilesource.TileSourceFactory;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.api.IGeoPoint;
import org.osmdroid.config.IConfigurationProvider;

import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MapaActivity extends AppCompatActivity
{
    public static final String EXTRA_LAT = "lat";
    public static final String EXTRA_LON = "lon";

    private MapView mapa;
    private DiarioDbHelper db;
    private final ExecutorService io = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        IConfigurationProvider cfg = Configuration.getInstance();        cfg.load(getApplicationContext(), getSharedPreferences("osmdroid", MODE_PRIVATE));
        cfg.setUserAgentValue(getPackageName());
        cfg.setOsmdroidBasePath(new File(getCacheDir(), "osmdroid"));
        cfg.setOsmdroidTileCache(new File(getCacheDir(), "osmdroid/tiles"));

        setContentView(R.layout.activity_mapa);
        db = new DiarioDbHelper(this);
        mapa = findViewById(R.id.mapa);
        mapa.setTileSource(TileSourceFactory.MAPNIK);
        mapa.setMultiTouchControls(true);
        mapa.getController().setZoom(16.0);
        findViewById(R.id.btnVolverMapa).setOnClickListener(v -> finish());

        findViewById(R.id.btnMapaExterno).setOnClickListener(v -> {
            IGeoPoint c = mapa.getMapCenter();
            Uri geo = Uri.parse("geo:" + c.getLatitude() + "," + c.getLongitude()
                    + "?q=" + c.getLatitude() + "," + c.getLongitude() + "(Huerto)");
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, geo));
            } catch (ActivityNotFoundException ex) {
                Toast.makeText(this, R.string.error_sin_app, Toast.LENGTH_SHORT).show();
            }
        });

        double lat = getIntent().getDoubleExtra(EXTRA_LAT, Double.NaN);
        double lon = getIntent().getDoubleExtra(EXTRA_LON, Double.NaN);
        GeoPoint foco = Double.isNaN(lat) || Double.isNaN(lon) ? null : new GeoPoint(lat, lon);
        cargarMarcadores(foco);
    }

    private void cargarMarcadores(GeoPoint focoInicial) {
        io.execute(() -> {
            List<EntradaDiario> lista = db.listar();
            runOnUiThread(() -> {
                if (isFinishing()) return;
                GeoPoint foco = focoInicial;
                int total = 0;
                for (EntradaDiario e : lista) {
                    if (e.latitud == null || e.longitud == null) continue;
                    GeoPoint p = new GeoPoint(e.latitud, e.longitud);
                    Marker m = new Marker(mapa);
                    m.setPosition(p);
                    m.setTitle(e.titulo);
                    m.setSnippet(e.tipo + " · " + e.fecha);
                    m.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
                    mapa.getOverlays().add(m);
                    if (foco == null) foco = p;
                    total++;
                }
                if (total == 0) {
                    Toast.makeText(this, R.string.mapa_sin_entradas, Toast.LENGTH_LONG).show();
                }
                if (foco == null) foco = new GeoPoint(-33.4489, -70.6693); // Santiago
                mapa.getController().setCenter(foco);
                mapa.invalidate();
            });
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        mapa.onResume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        mapa.onPause();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        io.shutdown();
        db.close();
        mapa.onDetach();
    }

}
