package com.titoproductions.launcher;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;

/** Empresta um arquivo, so para leitura, ao app escolhido em "Abrir". */
public final class Provedor extends ContentProvider {
    static Uri uri(File f) {
        return new Uri.Builder().scheme("content").authority("com.titoproductions.launcher.arquivos")
                .path(f.getPath()).build();
    }

    static String tipo(String nome) {
        String ext = nome.substring(nome.lastIndexOf('.') + 1).toLowerCase(java.util.Locale.ROOT);
        String t = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext);
        return t == null ? "application/octet-stream" : t;
    }

    private File arquivo(Uri u) throws FileNotFoundException {
        try {
            File raiz = Environment.getExternalStorageDirectory();
            File f = new File(u.getPath()).getCanonicalFile();
            if (!f.getPath().startsWith(raiz.getCanonicalPath() + "/")) throw new FileNotFoundException();
            return f;
        } catch (IOException e) {
            throw new FileNotFoundException(e.getMessage());
        }
    }

    @Override public boolean onCreate() { return true; }
    @Override public String getType(Uri u) { return tipo(u.getPath()); }

    @Override
    public ParcelFileDescriptor openFile(Uri u, String modo) throws FileNotFoundException {
        if (!"r".equals(modo)) throw new FileNotFoundException("somente leitura");
        return ParcelFileDescriptor.open(arquivo(u), ParcelFileDescriptor.MODE_READ_ONLY);
    }

    @Override
    public Cursor query(Uri u, String[] p, String s, String[] a, String o) {
        try {
            File f = arquivo(u);
            MatrixCursor c = new MatrixCursor(new String[]{OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE});
            c.addRow(new Object[]{f.getName(), f.length()});
            return c;
        } catch (FileNotFoundException e) {
            return null;
        }
    }

    @Override public Uri insert(Uri u, ContentValues v) { return null; }
    @Override public int delete(Uri u, String s, String[] a) { return 0; }
    @Override public int update(Uri u, ContentValues v, String s, String[] a) { return 0; }
}
