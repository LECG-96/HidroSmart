package com.devst.hidrosmart.modelo;

public class EntradaDiario
{
    public long id;
    public String titulo;
    public String texto;
    public String tipo;          // Riego, Poda, Cosecha
    public int calificacion;     // 1..5
    public String fotoUri;       // paso 3
    public Double latitud;       // paso 2
    public Double longitud;      // paso 2
    public Double lux;           // paso 2
    public String fecha;
}
