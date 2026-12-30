package com.titoproductions.launcher;

import android.app.PendingIntent;
import android.content.*;
import android.content.pm.PackageInstaller;
import android.widget.Toast;

import java.io.*;

/**
 * Instala APK. Com o ADB conectado instala sem perguntar nada; sem ele, usa o
 * instalador do sistema, que pede a confirmacao no Quest. Bloqueia: chamar em segundo plano.
 */
final class Instalador extends BroadcastReceiver {
    static String instalar(Context c, File apk) throws Exception {
        if (!apk.isFile() || !apk.getName().toLowerCase(java.util.Locale.ROOT).endsWith(".apk"))
            throw new IOException("Escolha um arquivo .apk.");
        Adb adb = Adb.get(c);
        if (adb.garantirConexao()) {
            String temp = "/data/local/tmp/meulauncher.apk";
            String r = adb.shell("cp " + Arquivos.aspas(apk.getPath()) + " " + temp
                    + " && pm install -r " + temp + " 2>&1; rm -f " + temp).trim();
            if (r.contains("Success")) return "Instalado: " + apk.getName();
            throw new IOException("O Quest recusou a instalação:\n" + r);
        }
        PackageInstaller pi = c.getPackageManager().getPackageInstaller();
        int id = pi.createSession(new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL));
        try (PackageInstaller.Session s = pi.openSession(id)) {
            try (InputStream in = new FileInputStream(apk);
                 OutputStream o = s.openWrite("base.apk", 0, apk.length())) {
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) != -1) o.write(b, 0, n);
                s.fsync(o);
            }
            s.commit(PendingIntent.getBroadcast(c, id, new Intent(c, Instalador.class),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_MUTABLE).getIntentSender());
        }
        return "Confirme a instalação no Quest.";
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onReceive(Context c, Intent i) {
        int estado = i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE);
        if (estado == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent confirmar = i.getParcelableExtra(Intent.EXTRA_INTENT);
            if (confirmar != null) c.startActivity(confirmar.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        } else {
            String m = estado == PackageInstaller.STATUS_SUCCESS ? "App instalado."
                    : "Não instalou: " + i.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE);
            Toast.makeText(c, m, Toast.LENGTH_LONG).show();
            Nucleo.get(c).status(m);
        }
    }
}
