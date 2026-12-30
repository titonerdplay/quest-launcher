package com.titoproductions.launcher;

import android.app.*;
import android.content.*;
import android.os.IBinder;

/**
 * Mantem a conexao com o PC em segundo plano. Sem wake lock e sem temporizadores:
 * parado, so espera a rede. Tambem inicia junto com o Quest.
 */
public final class ServicoPc extends Service {
    private static final String CANAL = "pc";
    private static boolean rodando = false;

    static void ligarSeQuiser(Context c) {
        if (c.getSharedPreferences("pc", 0).getBoolean("conexaoLigada", true)) iniciar(c);
    }

    static void ligar(Context c) {
        c.getSharedPreferences("pc", 0).edit().putBoolean("conexaoLigada", true).apply();
        iniciar(c);
    }

    static void desligar(Context c) {
        c.getSharedPreferences("pc", 0).edit().putBoolean("conexaoLigada", false).apply();
        c.stopService(new Intent(c, ServicoPc.class));
    }

    private static void iniciar(Context c) {
        try {
            c.startForegroundService(new Intent(c, ServicoPc.class));
        } catch (Exception e) {
            android.util.Log.w("Launcher", "servico", e);
        }
    }

    private static Notification aviso(Context c, String texto) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel(CANAL, "Conexão com o PC",
                NotificationManager.IMPORTANCE_LOW));
        return new Notification.Builder(c, CANAL)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle("Meu Launcher")
                .setContentText(texto.isEmpty() ? "Pronto para conectar com o PC" : texto)
                .setContentIntent(PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE))
                .setOnlyAlertOnce(true)
                .setOngoing(true)
                .build();
    }

    static void avisar(Context c, String texto) {
        if (rodando) c.getSystemService(NotificationManager.class).notify(1, aviso(c, texto));
    }

    @Override
    public int onStartCommand(Intent i, int flags, int id) {
        startForeground(1, aviso(this, ""));
        rodando = true;
        try {
            Nucleo.get(this).ligarServidor();
        } catch (Exception e) {
            android.util.Log.e("Launcher", "conexao", e);
            avisar(this, "Não consegui ligar: " + e.getMessage());
        }
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        rodando = false;
        Nucleo.get(this).desligarServidor();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent i) { return null; }

    public static final class AoIniciar extends BroadcastReceiver {
        @Override
        public void onReceive(Context c, Intent i) {
            if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction())) ligarSeQuiser(c);
        }
    }
}
