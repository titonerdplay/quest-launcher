package com.titoproductions.launcher;

import android.content.Context;
import android.graphics.Bitmap;
import android.media.ThumbnailUtils;
import android.util.Size;

import java.io.*;
import java.util.Locale;

/** Miniaturas de fotos e videos, guardadas no cache do app. */
final class Miniaturas {
    static boolean ehImagem(String n) {
        return n.toLowerCase(Locale.ROOT).matches(".*\\.(jpg|jpeg|png|webp|gif)");
    }
    static boolean ehVideo(String n) {
        return n.toLowerCase(Locale.ROOT).matches(".*\\.(mp4|mkv|webm|mov)");
    }
    static boolean ehMidia(String n) { return ehImagem(n) || ehVideo(n); }

    /** Bloqueia; chamar fora da thread principal. Null se nao der para gerar. */
    static File obter(Context c, File f) {
        if (!ehMidia(f.getName())) return null;
        File pasta = new File(c.getCacheDir(), "miniaturas");
        File m = new File(pasta, Aparelhos.resumo(f.getPath() + f.lastModified() + f.length())
                .replaceAll("[^A-Za-z0-9]", "") + ".jpg");
        if (m.exists()) return m;
        File parte = null;
        try {
            Size tamanho = new Size(384, 384);
            Bitmap b = ehVideo(f.getName()) ? ThumbnailUtils.createVideoThumbnail(f, tamanho, null)
                    : ThumbnailUtils.createImageThumbnail(f, tamanho, null);
            pasta.mkdirs();
            parte = File.createTempFile("mini", ".parte", pasta);
            try (OutputStream o = new FileOutputStream(parte)) {
                b.compress(Bitmap.CompressFormat.JPEG, 82, o);
            }
            return parte.renameTo(m) ? m : null;
        } catch (Exception e) {
            android.util.Log.w("Launcher", "miniatura " + f.getName(), e);
            return null;
        } finally {
            if (parte != null) parte.delete();
        }
    }
}
