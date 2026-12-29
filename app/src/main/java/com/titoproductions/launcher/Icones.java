package com.titoproductions.launcher;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import java.io.*;

/** Ordem: icone escolhido pelo usuario, icone do app, letra colorida. */
final class Icones {
    private static final int LADO = 256;
    private static final int[] CORES = {0xFF5C6BC0, 0xFF26A69A, 0xFFEF5350, 0xFFAB47BC,
            0xFFFFA726, 0xFF29B6F6, 0xFF66BB6A, 0xFF8D6E63};

    static File arquivo(Context c, String pacote) {
        return new File(new File(c.getFilesDir(), "icones"), pacote + ".png");
    }

    static Drawable carregar(Context c, PackageManager pm, ApplicationInfo a, String nome) {
        File f = arquivo(c, a.packageName);
        Bitmap b = f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null;
        if (b != null) return new BitmapDrawable(c.getResources(), b);
        if (a.icon != 0) return a.loadIcon(pm);
        return new BitmapDrawable(c.getResources(), letra(a.packageName, nome));
    }

    private static Bitmap letra(String pacote, String nome) {
        Bitmap b = Bitmap.createBitmap(LADO, LADO, Bitmap.Config.ARGB_8888);
        Canvas t = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(CORES[Math.floorMod(pacote.hashCode(), CORES.length)]);
        t.drawRoundRect(0, 0, LADO, LADO, 48, 48, p);
        p.setColor(Color.WHITE);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(130);
        p.setFakeBoldText(true);
        String l = nome.isEmpty() ? "?" : new String(Character.toChars(nome.codePointAt(0))).toUpperCase();
        t.drawText(l, LADO / 2f, LADO / 2f - (p.ascent() + p.descent()) / 2, p);
        return b;
    }

    /** Converte qualquer imagem recebida num PNG quadrado. */
    static void salvar(Context c, String pacote, byte[] dados) throws IOException {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(dados, 0, dados.length, o);
        if (o.outWidth <= 0) throw new IOException("Isso não é uma imagem.");
        o.inSampleSize = 1;
        while (Math.max(o.outWidth, o.outHeight) / o.inSampleSize > 1024) o.inSampleSize *= 2;
        o.inJustDecodeBounds = false;
        Bitmap origem = BitmapFactory.decodeByteArray(dados, 0, dados.length, o);
        if (origem == null) throw new IOException("Não consegui ler a imagem.");
        int lado = Math.min(origem.getWidth(), origem.getHeight());
        Bitmap corte = Bitmap.createBitmap(origem, (origem.getWidth() - lado) / 2,
                (origem.getHeight() - lado) / 2, lado, lado);
        Bitmap fim = Bitmap.createScaledBitmap(corte, LADO, LADO, true);
        File f = arquivo(c, pacote);
        f.getParentFile().mkdirs();
        try (OutputStream s = new FileOutputStream(f)) {
            fim.compress(Bitmap.CompressFormat.PNG, 100, s);
        }
    }
}
