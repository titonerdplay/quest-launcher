package com.titoproductions.launcher;

import android.content.*;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * O estado do launcher, vivo mesmo com a janela fechada. A organizacao so e
 * alterada na thread principal.
 */
final class Nucleo {
    private static Nucleo instancia;

    static synchronized Nucleo get(Context c) {
        if (instancia == null) instancia = new Nucleo(c.getApplicationContext());
        return instancia;
    }

    final Context app;
    final Handler principal = new Handler(Looper.getMainLooper());
    private final ExecutorService fundo = Executors.newSingleThreadExecutor();
    final Armazenamento armazenamento;
    final Organizacao org;
    final Map<String, ApplicationInfo> infos = new ConcurrentHashMap<>();
    final Map<String, Intent> intencoes = new HashMap<>();
    final Map<String, String> nomes = new HashMap<>();
    final Map<String, Drawable> icones = new HashMap<>();
    final Aparelhos aparelhos = new Aparelhos();
    /** Janela visivel do launcher, ou null. */
    MainActivity tela;
    /** Muda a cada alteracao: o PC usa para saber quando recarregar. */
    volatile int versao = (int) (System.currentTimeMillis() % 100000);
    /** Aviso de envio em andamento, mostrado sem bloquear a tela. */
    String status = "";
    private ServidorPc servidor;
    private Aparelhos.Pedido pedido;

    private Nucleo(Context c) {
        app = c;
        armazenamento = new Armazenamento(c);
        org = armazenamento.carregar();
        for (Map.Entry<String, ?> e : c.getSharedPreferences("aparelhos", 0).getAll().entrySet())
            aparelhos.restaurar(e.getKey(), String.valueOf(e.getValue()));
        IntentFilter f = new IntentFilter(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addDataScheme("package");
        c.registerReceiver(new BroadcastReceiver() {
            @Override public void onReceive(Context x, Intent i) { carregarApps(); }
        }, f);
        carregarApps();
    }

    void salvar() {
        armazenamento.salvar(org);
        versao++;
        if (tela != null) tela.mudou();
    }

    private int ultimoStatus = 0;

    /** Pode ser chamado de qualquer thread. */
    void status(String texto) {
        int vez = ++ultimoStatus;
        principal.post(() -> {
            status = texto;
            if (tela != null) tela.mostrarEnvio();
            ServicoPc.avisar(app, texto);
        });
        // mensagens finais somem sozinhas
        if (!texto.isEmpty() && !texto.endsWith("%"))
            principal.postDelayed(() -> { if (vez == ultimoStatus) status(""); }, 8000);
    }

    /** Le os apps instalados fora da thread principal. */
    void carregarApps() {
        fundo.execute(() -> {
            PackageManager pm = app.getPackageManager();
            Map<String, ApplicationInfo> ai = new HashMap<>();
            Map<String, Intent> ii = new HashMap<>();
            Map<String, String> nn = new HashMap<>();
            Map<String, Drawable> ic = new HashMap<>();
            Set<String> vr = new HashSet<>();
            for (ApplicationInfo a : pm.getInstalledApplications(0)) {
                if (a.packageName.equals(app.getPackageName())) continue;
                Intent i = intencaoDe(pm, a.packageName);
                if (i == null) continue;
                ai.put(a.packageName, a);
                ii.put(a.packageName, i);
                String nome = a.loadLabel(pm).toString();
                nn.put(a.packageName, nome);
                ic.put(a.packageName, Icones.carregar(app, pm, a, nome));
                if (pm.resolveActivity(new Intent(Intent.ACTION_MAIN)
                        .addCategory("com.oculus.intent.category.VR").setPackage(a.packageName), 0) != null)
                    vr.add(a.packageName);
            }
            List<String> alfabetica = new ArrayList<>(ai.keySet());
            alfabetica.sort(Comparator.comparing(p -> Organizacao.normalizar(nn.get(p))));
            principal.post(() -> {
                Set<String> antes = new HashSet<>(infos.keySet());
                infos.keySet().retainAll(ai.keySet()); infos.putAll(ai);
                intencoes.clear(); intencoes.putAll(ii);
                nomes.clear(); nomes.putAll(nn);
                nomes.putAll(org.nomes);
                nomes.keySet().retainAll(ai.keySet());
                icones.clear(); icones.putAll(ic);
                boolean mudou = org.incorporar(alfabetica);
                for (String p : alfabetica) {
                    if (org.avaliados.contains(p)) continue;
                    org.sugerir(p, sugestao(ai.get(p), vr.contains(p)));
                    mudou = true;
                }
                if (mudou) armazenamento.salvar(org);
                if (mudou || !antes.equals(ai.keySet())) versao++;
                if (tela != null) tela.mudou();
            });
        });
    }

    @SuppressWarnings("deprecation")
    private String sugestao(ApplicationInfo a, boolean vr) {
        boolean jogo = a.category == ApplicationInfo.CATEGORY_GAME
                || (a.flags & ApplicationInfo.FLAG_IS_GAME) != 0;
        boolean midia = a.category == ApplicationInfo.CATEGORY_AUDIO
                || a.category == ApplicationInfo.CATEGORY_VIDEO
                || a.category == ApplicationInfo.CATEGORY_SOCIAL
                || a.category == ApplicationInfo.CATEGORY_IMAGE;
        // apps de sistema nao sao adivinhados pelo sinal de VR
        return Classificador.sugerir(a.packageName, jogo, midia,
                vr && (a.flags & ApplicationInfo.FLAG_SYSTEM) == 0);
    }

    /** Apps de VR antigos nao declaram a categoria LAUNCHER, por isso as alternativas. */
    private static Intent intencaoDe(PackageManager pm, String pacote) {
        Intent i = pm.getLaunchIntentForPackage(pacote);
        if (i != null) return i;
        Intent vr = new Intent(Intent.ACTION_MAIN)
                .addCategory("com.oculus.intent.category.VR").setPackage(pacote);
        ResolveInfo r = pm.resolveActivity(vr, 0);
        if (r == null) return null;
        return vr.setClassName(pacote, r.activityInfo.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    boolean sistema(String p) {
        ApplicationInfo a = infos.get(p);
        return a == null || (a.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
    }

    Map<String, String> visiveis() {
        Map<String, String> v = new HashMap<>(nomes);
        if (!org.mostrarSistema) v.keySet().removeIf(p -> sistema(p)
                && !Protegidos.SISTEMA_UTIL.contains(p)
                && !org.favoritos.contains(p) && !org.categoriaDe.containsKey(p));
        return v;
    }

    void abrir(String p, Context de) {
        Intent i = intencoes.get(p);
        if (i == null) throw new IllegalArgumentException("App não encontrado.");
        de.startActivity(new Intent(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        org.novos.remove(p);
        org.recentes.put(p, System.currentTimeMillis());
        salvar();
    }

    /** Pedido do PC. Chamar fora da thread principal. */
    String abrirPeloPc(String p, java.util.concurrent.Callable<Intent> intencao) throws Exception {
        Intent i = intencao.call();
        if (i == null) throw new IOException("App não encontrado.");
        ComponentName alvo = i.getComponent();
        Adb adb = Adb.get(app);
        // o Android impede um app sem janela de abrir outro; o ADB nao tem essa trava
        if (alvo != null && adb.garantirConexao()) {
            String r = adb.shell("am start -n " + Arquivos.aspas(alvo.flattenToString()) + " 2>&1");
            if (r.contains("Error")) throw new IOException(r.trim());
            return "Abrindo no Quest.";
        }
        boolean[] visivel = new boolean[1];
        java.util.concurrent.FutureTask<Void> t = new java.util.concurrent.FutureTask<>(() -> {
            visivel[0] = tela != null;
            if (visivel[0]) abrir(p, tela);
            return null;
        });
        principal.post(t);
        t.get(10, java.util.concurrent.TimeUnit.SECONDS);
        if (!visivel[0]) throw new IOException("Para abrir apps pelo PC, deixe o launcher visível no Quest "
                + "ou ligue a Conexão do Quest (Opções).");
        return "Abrindo no Quest.";
    }

    /** Chamar fora da thread principal. */
    String fechar(String p) throws Exception {
        if (p == null || !infos.containsKey(p)) throw new IOException("App não encontrado.");
        if (!Protegidos.podeFechar(p, sistema(p), app.getPackageName()))
            throw new IOException("App do sistema: o launcher não fecha.");
        Adb adb = Adb.get(app);
        if (!adb.garantirConexao()) throw new IOException("Ligue a Conexão do Quest para fechar apps.");
        String r = adb.shell("am force-stop " + p + " 2>&1; sleep 1; echo \"PID=[$(pidof " + p + ")]\"");
        if (!r.contains("PID=[]")) throw new IOException("Não consegui confirmar que fechou: " + r.trim());
        return "O app não está em execução.";
    }

    void alterarApp(String p, Map<String, String> q) {
        if (p == null || !nomes.containsKey(p)) throw new IllegalArgumentException("App não encontrado.");
        String nome = q.get("nome"), cat = q.get("categoria");
        if (nome != null) {
            if (nome.trim().isEmpty()) org.nomes.remove(p);
            else {
                org.nomes.put(p, nome.trim());
                nomes.put(p, nome.trim());
            }
        }
        if (cat != null) {
            if (cat.isEmpty()) org.categoriaDe.remove(p);
            else if (org.categorias.contains(cat)) org.categoriaDe.put(p, cat);
        }
        if (q.containsKey("favorito")) marcar(org.favoritos, p, "1".equals(q.get("favorito")));
        if (q.containsKey("escondido")) marcar(org.escondidos, p, "1".equals(q.get("escondido")));
        salvar();
        if (nome != null) carregarApps();
    }

    private static void marcar(Set<String> s, String p, boolean sim) {
        if (sim) s.add(p); else s.remove(p);
    }

    // ---------- conexao com o PC ----------

    synchronized void ligarServidor() throws IOException {
        if (servidor != null) return;
        ByteArrayOutputStream pagina = new ByteArrayOutputStream();
        try (InputStream in = app.getAssets().open("pc.html")) {
            byte[] b = new byte[8192];
            int n;
            while ((n = in.read(b)) != -1) pagina.write(b, 0, n);
        }
        ServidorPc novo = new ServidorPc(aparelhos, pagina.toByteArray(), new PainelPc(this),
                p -> principal.post(() -> {
                    pedido = p;
                    if (tela != null) tela.perguntarAparelho(p);
                    else ServicoPc.avisar(app, "Um computador quer conectar. Toque para abrir.");
                }));
        novo.ligar(8080);
        novo.anunciar(8081);
        servidor = novo;
    }

    synchronized void desligarServidor() {
        if (servidor != null) servidor.desligar();
        servidor = null;
    }

    Aparelhos.Pedido pedidoPendente() {
        return pedido != null && System.currentTimeMillis() - pedido.quando < 60000 ? pedido : null;
    }

    void responder(Aparelhos.Pedido p, boolean permitir, boolean lembrar) {
        pedido = null;
        aparelhos.responder(p, permitir, lembrar);
        salvarAparelhos();
    }

    void remover(String id) {
        aparelhos.remover(id);
        salvarAparelhos();
    }

    private void salvarAparelhos() {
        SharedPreferences.Editor e = app.getSharedPreferences("aparelhos", 0).edit().clear();
        for (Aparelhos.Aparelho a : aparelhos.todos()) if (a.lembrar) e.putString(a.id, a.nome);
        e.apply();
    }
}
