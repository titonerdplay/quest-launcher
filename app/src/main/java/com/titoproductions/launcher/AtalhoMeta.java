package com.titoproductions.launcher;

import android.accessibilityservice.AccessibilityService;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;

/**
 * Teste do botao Meta. Nao abre nem fecha nada: so anota quais telas do sistema aparecem
 * em cada clique, para depois definir o duplo clique. Anota apenas enquanto o teste esta
 * gravando e nunca le o texto das telas.
 */
public class AtalhoMeta extends AccessibilityService {
    private static final StringBuilder registro = new StringBuilder();
    private static long inicio;
    private static boolean gravando;
    /** Verdadeiro quando o sistema realmente iniciou o servico. */
    static volatile boolean rodando;

    @Override protected void onServiceConnected() { rodando = true; }
    @Override public boolean onUnbind(android.content.Intent i) { rodando = false; return false; }
    @Override public void onDestroy() { rodando = false; super.onDestroy(); }

    static synchronized void marcar(String titulo) {
        inicio = SystemClock.uptimeMillis();
        gravando = true;
        if (registro.length() < 40000) registro.append("\n== ").append(titulo).append(" ==\n");
    }

    static synchronized void parar() { gravando = false; }
    static synchronized void limpar() { registro.setLength(0); gravando = false; }
    static synchronized String ler() { return registro.toString(); }

    private static synchronized void anotar(AccessibilityEvent e) {
        if (!gravando || registro.length() > 40000) return;
        long ms = SystemClock.uptimeMillis() - inicio;
        if (ms > 30000) { gravando = false; return; }
        registro.append(ms).append("ms ")
                .append(AccessibilityEvent.eventTypeToString(e.getEventType()).replace("TYPE_", ""))
                .append(' ').append(e.getPackageName())
                .append(' ').append(e.getClassName());
        if (e.getEventType() == AccessibilityEvent.TYPE_WINDOWS_CHANGED)
            registro.append(" janela=").append(e.getWindowId())
                    .append(" mudanca=").append(e.getWindowChanges());
        registro.append('\n');
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent e) { anotar(e); }
    @Override public void onInterrupt() { }
}
