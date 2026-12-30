package com.titoproductions.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.BitmapFactory;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.format.Formatter;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import java.io.File;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Gerenciador de arquivos do launcher. */
public class ArquivosActivity extends Activity {
    private static final int FUNDO = 0xFF0B0E14, LATERAL = 0xFF121722, CARTAO = 0xFF1A2130,
            DESTAQUE = 0xFF4FC3F7;
    static final String[][] ATALHOS = {{"Início", ""}, {"Downloads", "Download"},
            {"Vídeos do Quest", "Oculus/VideoShots"}, {"Fotos do Quest", "Oculus/Screenshots"},
            {"Imagens", "Pictures"}, {"Filmes", "Movies"}, {"Músicas", "Music"}};

    private final ExecutorService fundo = Executors.newSingleThreadExecutor();
    private final File raiz = Environment.getExternalStorageDirectory();
    private File pasta = raiz;
    private final List<File> itens = new ArrayList<>();
    private final Set<File> marcados = new LinkedHashSet<>();
    private List<File> area = new ArrayList<>();
    private boolean recortar, ocupado;
    private TextView caminho, aviso;
    private LinearLayout acoes;
    private BaseAdapter adaptador;

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable forma(int cor) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(cor);
        g.setCornerRadius(dp(20));
        return g;
    }

    private Button botao(String texto, Runnable acao) {
        Button b = new Button(this);
        b.setText(texto);
        b.setAllCaps(false);
        b.setTextColor(0xFFE8EEF7);
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), forma(CARTAO), null));
        b.setPadding(dp(16), 0, dp(16), 0);
        b.setOnClickListener(v -> acao.run());
        return b;
    }

    private LinearLayout.LayoutParams margem(int l, int a) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(l, a);
        p.setMargins(dp(4), dp(3), dp(4), dp(3));
        return p;
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        LinearLayout raizTela = new LinearLayout(this);
        raizTela.setBackgroundColor(FUNDO);

        LinearLayout lateral = new LinearLayout(this);
        lateral.setOrientation(LinearLayout.VERTICAL);
        lateral.setBackgroundColor(LATERAL);
        lateral.setPadding(dp(8), dp(12), dp(8), dp(8));
        lateral.addView(botao("← Launcher", this::finish), margem(-1, dp(46)));
        for (String[] a : ATALHOS)
            lateral.addView(botao(a[0], () -> ir(new File(raiz, a[1]))), margem(-1, dp(42)));
        ScrollView rl = new ScrollView(this);
        rl.addView(lateral);
        rl.setBackgroundColor(LATERAL);
        raizTela.addView(rl, new LinearLayout.LayoutParams(dp(200), -1));

        LinearLayout direita = new LinearLayout(this);
        direita.setOrientation(LinearLayout.VERTICAL);
        direita.setPadding(dp(14), dp(10), dp(14), dp(6));
        LinearLayout topo = new LinearLayout(this);
        topo.addView(botao("⬆ Voltar", this::subir), margem(-2, dp(44)));
        caminho = new TextView(this);
        caminho.setTextColor(0xFFFFFFFF);
        caminho.setTextSize(17);
        caminho.setTypeface(Typeface.DEFAULT_BOLD);
        caminho.setGravity(Gravity.CENTER_VERTICAL);
        caminho.setPadding(dp(8), 0, 0, 0);
        topo.addView(caminho, new LinearLayout.LayoutParams(0, -1, 1));
        topo.addView(botao("+ Nova pasta", () -> pedirNome("Nova pasta", "",
                n -> operar(() -> Arquivos.novaPasta(pasta, n)))), margem(-2, dp(44)));
        direita.addView(topo);
        aviso = new TextView(this);
        aviso.setTextColor(DESTAQUE);
        aviso.setPadding(dp(8), dp(4), 0, dp(4));
        direita.addView(aviso);

        ListView lista = new ListView(this);
        lista.setDivider(null);
        adaptador = new BaseAdapter() {
            public int getCount() { return itens.size(); }
            public Object getItem(int i) { return itens.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View velho, ViewGroup pai) { return linha(itens.get(i)); }
        };
        lista.setAdapter(adaptador);
        lista.setOnItemClickListener((p, v, i, id) -> abrir(itens.get(i)));
        lista.setOnItemLongClickListener((p, v, i, id) -> { marcar(itens.get(i)); return true; });
        direita.addView(lista, new LinearLayout.LayoutParams(-1, 0, 1));

        HorizontalScrollView ra = new HorizontalScrollView(this);
        acoes = new LinearLayout(this);
        ra.addView(acoes);
        direita.addView(ra);
        raizTela.addView(direita, new LinearLayout.LayoutParams(0, -1, 1));
        setContentView(raizTela);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (!Environment.isExternalStorageManager()) pedirPermissao();
        atualizar();
    }

    @Override
    protected void onDestroy() {
        fundo.shutdown();
        super.onDestroy();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (!marcados.isEmpty()) { marcados.clear(); atualizar(); }
        else if (!pasta.equals(raiz)) subir();
        else finish();
    }

    private void pedirPermissao() {
        new AlertDialog.Builder(this).setTitle("Acesso aos arquivos")
                .setMessage("Para mostrar e mexer nos arquivos, o launcher precisa da sua permissão.")
                .setPositiveButton("Permitir", (d, i) -> {
                    try {
                        startActivity(new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:" + getPackageName())));
                    } catch (Exception semTela) {
                        fundo.execute(() -> {
                            String r = liberarPeloAdb(this)
                                    ? "Pronto." : "Ligue a conexão em Opções > Conexão do Quest e tente de novo.";
                            runOnUiThread(() -> { alerta(r); atualizar(); });
                        });
                    }
                })
                .setNegativeButton("Agora não", null).show();
    }

    static boolean liberarPeloAdb(android.content.Context c) {
        try {
            Adb adb = Adb.get(c);
            if (!adb.garantirConexao()) return false;
            adb.shell("appops set --uid " + c.getPackageName() + " MANAGE_EXTERNAL_STORAGE allow");
            return true;
        } catch (Throwable e) {
            android.util.Log.w("Launcher", "appops", e);
            return false;
        }
    }

    private void ir(File f) {
        if (!f.isDirectory()) { alerta("Essa pasta ainda não existe no seu Quest."); return; }
        pasta = f;
        marcados.clear();
        atualizar();
    }

    private void subir() {
        if (!pasta.equals(raiz)) ir(pasta.getParentFile());
    }

    private void atualizar() {
        itens.clear();
        File[] filhos = pasta.listFiles();
        if (filhos != null) for (File f : filhos) if (!f.getName().startsWith(".")) itens.add(f);
        itens.sort(Comparator.<File, Boolean>comparing(File::isFile)
                .thenComparing(f -> f.getName().toLowerCase(Locale.ROOT)));
        marcados.retainAll(itens);
        String rel = pasta.equals(raiz) ? "Início" : pasta.getPath().substring(raiz.getPath().length() + 1);
        caminho.setText(rel);
        aviso.setText(ocupado ? "Trabalhando…"
                : filhos == null ? "O Quest não deixa abrir essa pasta."
                : (itens.isEmpty() ? "Pasta vazia.  " : "")
                + Formatter.formatFileSize(this, raiz.getUsableSpace()) + " livres");
        montarAcoes();
        adaptador.notifyDataSetChanged();
    }

    private View linha(File f) {
        LinearLayout l = new LinearLayout(this);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(dp(8), dp(6), dp(8), dp(6));
        if (marcados.contains(f)) l.setBackground(forma(0xFF24405C));
        CheckBox caixa = new CheckBox(this);
        caixa.setChecked(marcados.contains(f));
        caixa.setFocusable(false);
        caixa.setOnClickListener(v -> marcar(f));
        l.addView(caixa);
        TextView icone = new TextView(this);
        String n = f.getName().toLowerCase(Locale.ROOT);
        icone.setText(f.isDirectory() ? "📁" : n.endsWith(".apk") ? "📦"
                : n.matches(".*\\.(mp4|mkv|webm|mov)") ? "🎬"
                : n.matches(".*\\.(jpg|jpeg|png|webp|gif)") ? "🖼"
                : n.matches(".*\\.(mp3|ogg|wav|flac|m4a)") ? "🎵" : "📄");
        icone.setTextSize(24);
        icone.setPadding(dp(6), 0, dp(14), 0);
        l.addView(icone);
        TextView nome = new TextView(this);
        nome.setText(f.getName());
        nome.setTextColor(0xFFFFFFFF);
        nome.setTextSize(16);
        l.addView(nome, new LinearLayout.LayoutParams(0, -2, 1));
        TextView tam = new TextView(this);
        tam.setTextColor(0xFF8A97AD);
        if (f.isFile()) tam.setText(Formatter.formatFileSize(this, f.length()));
        l.addView(tam);
        l.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        return l;
    }

    private void marcar(File f) {
        if (!marcados.remove(f)) marcados.add(f);
        atualizar();
    }

    private void abrir(File f) {
        if (!marcados.isEmpty()) { marcar(f); return; }
        if (f.isDirectory()) { ir(f); return; }
        String n = f.getName().toLowerCase(Locale.ROOT);
        if (n.endsWith(".apk")) {
            new AlertDialog.Builder(this).setTitle("Instalar " + f.getName() + "?")
                    .setMessage("Instale só arquivos em que você confia.")
                    .setPositiveButton("Instalar", (d, i) -> operar(() -> {
                        String r = Instalador.instalar(this, f);
                        runOnUiThread(() -> alerta(r));
                        return null;
                    }))
                    .setNegativeButton("Cancelar", null).show();
            return;
        }
        if (n.matches(".*\\.(jpg|jpeg|png|webp)")) {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            BitmapFactory.decodeFile(f.getPath(), o);
            o.inSampleSize = Math.max(1, Math.max(o.outWidth, o.outHeight) / 1600);
            o.inJustDecodeBounds = false;
            ImageView v = new ImageView(this);
            v.setImageBitmap(BitmapFactory.decodeFile(f.getPath(), o));
            v.setAdjustViewBounds(true);
            new AlertDialog.Builder(this).setTitle(f.getName()).setView(v)
                    .setPositiveButton("Fechar", null).show();
            return;
        }
        try {
            startActivity(new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(Provedor.uri(f), Provedor.tipo(f.getName()))
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK));
        } catch (Exception e) {
            alerta("Nenhum app do Quest abre esse tipo de arquivo.");
        }
    }

    private void montarAcoes() {
        acoes.removeAllViews();
        if (!marcados.isEmpty()) {
            acao(marcados.size() + " marcado(s): Copiar", () -> guardar(false));
            acao("Mover", () -> guardar(true));
            if (marcados.size() == 1) acao("Renomear", () -> {
                File f = marcados.iterator().next();
                pedirNome("Renomear", f.getName(), n -> operar(() -> Arquivos.renomear(f, n)));
            });
            acao("Apagar", () -> {
                List<File> alvo = new ArrayList<>(marcados);
                new AlertDialog.Builder(this).setTitle("Apagar " + alvo.size() + " item(ns)?")
                        .setMessage("Não tem lixeira: não dá para recuperar.")
                        .setPositiveButton("Apagar", (d, i) -> operar(() -> {
                            for (File f : alvo) Arquivos.apagar(raiz, f);
                            return null;
                        }))
                        .setNegativeButton("Cancelar", null).show();
            });
            acao("Cancelar", () -> { marcados.clear(); atualizar(); });
        } else if (!area.isEmpty()) {
            acao("Colar " + area.size() + " aqui", () -> {
                List<File> alvo = area;
                boolean mover = recortar;
                File destino = pasta;
                area = new ArrayList<>();
                operar(() -> {
                    for (File f : alvo) Arquivos.transferir(f, destino, mover);
                    return null;
                });
            });
            acao("Cancelar", () -> { area.clear(); atualizar(); });
        }
    }

    private void acao(String texto, Runnable r) {
        acoes.addView(botao(texto, r), margem(-2, dp(46)));
    }

    private void guardar(boolean mover) {
        area = new ArrayList<>(marcados);
        recortar = mover;
        marcados.clear();
        atualizar();
    }

    private interface Operacao { Object fazer() throws Exception; }
    private interface Nome { void usar(String n); }

    private void operar(Operacao o) {
        ocupado = true;
        marcados.clear();
        atualizar();
        fundo.execute(() -> {
            String erro = null;
            try { o.fazer(); } catch (Exception e) { erro = e.getMessage(); }
            String m = erro;
            runOnUiThread(() -> {
                ocupado = false;
                atualizar();
                if (m != null) alerta(m);
            });
        });
    }

    private void pedirNome(String titulo, String inicial, Nome uso) {
        EditText e = new EditText(this);
        e.setSingleLine();
        e.setText(inicial);
        new AlertDialog.Builder(this).setTitle(titulo).setView(e)
                .setPositiveButton("OK", (d, i) -> uso.usar(e.getText().toString()))
                .setNegativeButton("Cancelar", null).show();
    }

    private void alerta(String m) {
        if (!isFinishing()) new AlertDialog.Builder(this).setMessage(m).setPositiveButton("OK", null).show();
    }
}
