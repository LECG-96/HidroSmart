package com.devst.hidrosmart.view;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RatingBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.devst.hidrosmart.R;
import com.devst.hidrosmart.modelo.EntradaDiario;
import com.devst.hidrosmart.util.ImagenUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class DiarioAdapter extends RecyclerView.Adapter<DiarioAdapter.VH> {

    public interface Accion {
        void editar(EntradaDiario e);
        void eliminar(EntradaDiario e);
        void verMapa(EntradaDiario e);
        void compartir(EntradaDiario e);
    }

    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private final List<EntradaDiario> datos = new ArrayList<>();
    private final Accion accion;

    public DiarioAdapter(Accion accion) {
        this.accion = accion;
    }

    public void setDatos(List<EntradaDiario> nuevos) {
        datos.clear();
        datos.addAll(nuevos);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public VH onCreateViewHolder(@NonNull ViewGroup p, int tipo) {
        return new VH(LayoutInflater.from(p.getContext()).inflate(R.layout.item_diario, p, false));
    }

    @Override
    public void onBindViewHolder(@NonNull VH h, int pos) {
        EntradaDiario e = datos.get(pos);
        h.tvTitulo.setText(e.titulo);
        String meta = e.tipo + " · " + e.fecha;
        if (e.lux != null) meta += " · " + String.format(Locale.getDefault(), "%.0f lx", e.lux);
        h.tvMeta.setText(meta);
        h.tvTexto.setText(e.texto);
        h.rating.setRating(e.calificacion);
        h.btnMapa.setVisibility(e.latitud != null && e.longitud != null ? View.VISIBLE : View.GONE);
        h.btnMapa.setOnClickListener(v -> accion.verMapa(e));
        h.btnCompartir.setOnClickListener(v -> accion.compartir(e));
        h.btnEditar.setOnClickListener(v -> accion.editar(e));
        h.btnEliminar.setOnClickListener(v -> accion.eliminar(e));

        final String ruta = e.fotoUri;
        h.ivFoto.setTag(ruta);
        if (ruta == null) {
            h.ivFoto.setVisibility(View.GONE);
        } else {
            h.ivFoto.setVisibility(View.VISIBLE);
            h.ivFoto.setImageDrawable(null);
            POOL.execute(() -> {
                Bitmap b = ImagenUtil.decodificar(ruta, 480);
                MAIN.post(() -> {
                    if (b != null && ruta.equals(h.ivFoto.getTag())) h.ivFoto.setImageBitmap(b);
                });
            });
        }
    }

    @Override
    public int getItemCount() {
        return datos.size();
    }

    static class VH extends RecyclerView.ViewHolder {
        final TextView tvTitulo, tvMeta, tvTexto;
        final RatingBar rating;
        final ImageView ivFoto;
        final View btnMapa, btnCompartir, btnEditar, btnEliminar;

        VH(View v) {
            super(v);
            tvTitulo = v.findViewById(R.id.tvTituloEntrada);
            tvMeta = v.findViewById(R.id.tvMetaEntrada);
            tvTexto = v.findViewById(R.id.tvTextoEntrada);
            rating = v.findViewById(R.id.ratingEntrada);
            ivFoto = v.findViewById(R.id.ivFotoEntrada);
            btnMapa = v.findViewById(R.id.btnMapaEntrada);
            btnCompartir = v.findViewById(R.id.btnCompartirEntrada);
            btnEditar = v.findViewById(R.id.btnEditarEntrada);
            btnEliminar = v.findViewById(R.id.btnEliminarEntrada);
        }
    }
}