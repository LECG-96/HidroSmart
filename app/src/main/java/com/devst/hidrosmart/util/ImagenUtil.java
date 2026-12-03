package com.devst.hidrosmart.util;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
public class ImagenUtil
{
    /** Decodifica reducida para no gastar memoria con fotos grandes. */
    public static Bitmap decodificar(String ruta, int max) {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(ruta, o);
        int s = 1;
        while (o.outWidth / (s * 2) >= max && o.outHeight / (s * 2) >= max) s *= 2;
        o.inJustDecodeBounds = false;
        o.inSampleSize = s;
        return BitmapFactory.decodeFile(ruta, o);
    }
}
