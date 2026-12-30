package com.titoproductions.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.content.res.ColorStateList;
import android.graphics.Outline;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import android.view.ViewOutlineProvider;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int FUNDO = 0xFF0B0E14, LATERAL = 0xFF121722, CARTAO = 0xFF1A2130,
            DESTAQUE = 0xFF4FC3F7;
    private static final int ESCOLHER_ICONE = 7;
    private String iconePara;
    private ServidorPc servidor;
    private static final String[] ORDENS = {"Minha ordem", "A–Z", "Recentes"};

    private Armazenamento armazenamento;
    Organizacao org;
    private final ExecutorService fundo = Executors.newSingleThreadExecutor();
    private final Map<String, ApplicationInfo> infos = new java.util.concurrent.ConcurrentHashMap<>();
    private final Map<String, Intent> intencoes = new HashMap<>();
    final Map<String, String> nomes = new HashMap<>();
    final Map<String, Drawable> icones = new HashMap<>();
    private List<String> itens = new ArrayList<>();

    private String categoria = null;
    private String busca = "";
    private boolean organizando = false, comEscondidos = false;
    private String movendo = null;

    private LinearLayout abas;
    private TextView aviso;
    private Button botaoOrdem, botaoOrganizar;
    private BaseAdapter adaptador;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        armazenamento = new Armazenamento(this);
        org = armazenamento.carregar();
        montarTela();
        carregarAparelhos();
        if (prefs().getBoolean("sempreLigado", false)) ligarServidor();
        if (armazenamento.falhou()) alerta("Atenção",
                "Não consegui ler sua organização salva. Nada será gravado por cima dela.");
    }

    @Override
    protected void onResume() {
        super.onResume();
        carregarApps();
    }

    @Override
    protected void onDestroy() {
        fundo.shutdown();
        if (servidor != null) servidor.desligar();
        super.onDestroy();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private GradientDrawable forma(int cor, int raio) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(cor);
        g.setCornerRadius(dp(raio));
        return g;
    }

    private Button botao(String texto, Runnable acao) {
        Button b = new Button(this);
        b.setText(texto);
        b.setAllCaps(false);
        b.setTextSize(15);
        b.setTextColor(0xFFE8EEF7);
        b.setStateListAnimator(null);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44FFFFFF), forma(CARTAO, 22), null));
        b.setPadding(dp(18), 0, dp(18), 0);
        b.setOnClickListener(v -> acao.run());
        return b;
    }

    private LinearLayout.LayoutParams margem(int largura, int altura) {
        LinearLayout.LayoutParams l = new LinearLayout.LayoutParams(largura, altura);
        l.setMargins(dp(4), dp(4), dp(4), dp(4));
        return l;
    }

    private void montarTela() {
        final int ENCHE = ViewGroup.LayoutParams.MATCH_PARENT, JUSTO = ViewGroup.LayoutParams.WRAP_CONTENT;
        LinearLayout raiz = new LinearLayout(this);
        raiz.setBackgroundColor(FUNDO);

        LinearLayout lateral = new LinearLayout(this);
        lateral.setOrientation(LinearLayout.VERTICAL);
        lateral.setBackgroundColor(LATERAL);
        lateral.setPadding(dp(10), dp(14), dp(10), dp(10));
        TextView titulo = new TextView(this);
        titulo.setText("Meu Launcher");
        titulo.setTextColor(DESTAQUE);
        titulo.setTextSize(20);
        titulo.setTypeface(Typeface.DEFAULT_BOLD);
        titulo.setPadding(dp(8), 0, 0, dp(10));
        lateral.addView(titulo);
        ScrollView rolagem = new ScrollView(this);
        abas = new LinearLayout(this);
        abas.setOrientation(LinearLayout.VERTICAL);
        rolagem.addView(abas);
        lateral.addView(rolagem, new LinearLayout.LayoutParams(ENCHE, 0, 1));
        lateral.addView(botao("📁 Arquivos", () -> startActivity(new Intent(this, ArquivosActivity.class))),
                margem(ENCHE, dp(46)));
        lateral.addView(botao("💻 Computador", this::telaPc), margem(ENCHE, dp(46)));
        lateral.addView(botao("Opções", this::opcoes), margem(ENCHE, dp(46)));
        raiz.addView(lateral, new LinearLayout.LayoutParams(dp(210), ENCHE));

        LinearLayout direita = new LinearLayout(this);
        direita.setOrientation(LinearLayout.VERTICAL);
        direita.setPadding(dp(14), dp(10), dp(14), 0);
        LinearLayout topo = new LinearLayout(this);
        EditText campo = new EditText(this);
        campo.setHint("Buscar…");
        campo.setSingleLine();
        campo.setTextColor(0xFFFFFFFF);
        campo.setHintTextColor(0xFF8A97AD);
        campo.setBackground(forma(CARTAO, 22));
        campo.setPadding(dp(18), 0, dp(18), 0);
        campo.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { busca = s.toString(); atualizar(); }
        });
        topo.addView(campo, new LinearLayout.LayoutParams(0, dp(46), 1));
        botaoOrdem = botao("", () -> {
            org.ordenacao = (org.ordenacao + 1) % ORDENS.length;
            sairDoModoOrganizar();
            salvarEAtualizar();
        });
        botaoOrganizar = botao("Organizar", () -> {
            if (organizando) sairDoModoOrganizar();
            else {
                organizando = true;
                org.ordenacao = Organizacao.MANUAL;
            }
            salvarEAtualizar();
        });
        topo.addView(botaoOrdem, margem(JUSTO, dp(46)));
        topo.addView(botaoOrganizar, margem(JUSTO, dp(46)));
        direita.addView(topo);

        aviso = new TextView(this);
        aviso.setTextColor(DESTAQUE);
        aviso.setTextSize(16);
        aviso.setPadding(dp(8), dp(6), dp(8), dp(4));
        direita.addView(aviso);

        GridView grade = new GridView(this);
        grade.setNumColumns(GridView.AUTO_FIT);
        grade.setColumnWidth(dp(140));
        grade.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grade.setHorizontalSpacing(dp(12));
        grade.setVerticalSpacing(dp(12));
        grade.setPadding(0, dp(8), 0, dp(12));
        grade.setClipToPadding(false);
        grade.setSelector(new ColorDrawable(0));
        adaptador = new BaseAdapter() {
            public int getCount() { return itens.size(); }
            public Object getItem(int i) { return itens.get(i); }
            public long getItemId(int i) { return i; }
            public View getView(int i, View velho, ViewGroup pai) {
                return cartao(itens.get(i), velho);
            }
        };
        grade.setAdapter(adaptador);
        grade.setOnItemClickListener((pai, v, i, id) -> tocar(itens.get(i)));
        grade.setOnItemLongClickListener((pai, v, i, id) -> { menu(itens.get(i)); return true; });
        direita.addView(grade, new LinearLayout.LayoutParams(ENCHE, 0, 1));
        raiz.addView(direita, new LinearLayout.LayoutParams(0, ENCHE, 1));
        setContentView(raiz);
    }

    private static final class Cartao {
        ImageView icone;
        TextView nome, marca;
        Button mais;
    }

    private View cartao(String pacote, View velho) {
        Cartao c;
        if (velho == null) {
            c = new Cartao();
            FrameLayout quadro = new FrameLayout(this);
            LinearLayout coluna = new LinearLayout(this);
            coluna.setOrientation(LinearLayout.VERTICAL);
            coluna.setGravity(Gravity.CENTER_HORIZONTAL);
            coluna.setPadding(dp(8), dp(20), dp(8), dp(10));
            c.icone = new ImageView(this);
            c.icone.setClipToOutline(true);
            c.icone.setOutlineProvider(new ViewOutlineProvider() {
                public void getOutline(View v, Outline o) {
                    o.setRoundRect(0, 0, v.getWidth(), v.getHeight(), dp(18));
                }
            });
            coluna.addView(c.icone, new LinearLayout.LayoutParams(dp(88), dp(88)));
            c.nome = new TextView(this);
            c.nome.setTextColor(0xFFFFFFFF);
            c.nome.setTextSize(15);
            c.nome.setGravity(Gravity.CENTER);
            c.nome.setLines(2);
            c.nome.setEllipsize(TextUtils.TruncateAt.END);
            coluna.addView(c.nome);
            quadro.addView(coluna);
            c.marca = new TextView(this);
            c.marca.setTextColor(0xFFFFCA28);
            c.marca.setPadding(dp(8), dp(6), 0, 0);
            quadro.addView(c.marca);
            c.mais = new Button(this, null, android.R.attr.borderlessButtonStyle);
            c.mais.setText("⋮");
            c.mais.setTextSize(20);
            c.mais.setFocusable(false); // senao a grade deixa de receber o toque no cartao
            quadro.addView(c.mais, new FrameLayout.LayoutParams(dp(44), dp(44), Gravity.TOP | Gravity.END));
            quadro.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
            quadro.setTag(c);
            velho = quadro;
        } else c = (Cartao) velho.getTag();

        GradientDrawable fundoCartao = forma(CARTAO, 18);
        if (pacote.equals(movendo)) fundoCartao.setStroke(dp(3), DESTAQUE);
        StateListDrawable estados = new StateListDrawable();
        estados.addState(new int[]{android.R.attr.state_hovered}, forma(0xFF2A3650, 18));
        estados.addState(new int[]{}, fundoCartao);
        velho.setBackground(estados);
        velho.setAlpha(org.escondidos.contains(pacote) ? 0.45f : 1f);
        c.icone.setImageDrawable(icones.get(pacote));
        c.nome.setText(nomes.get(pacote));
        String marca = org.favoritos.contains(pacote) ? "★ " : "";
        if (org.novos.contains(pacote)) marca += "NOVO";
        c.marca.setText(marca);
        c.mais.setOnClickListener(v -> menu(pacote));
        return velho;
    }

    /** Le os apps instalados em segundo plano. */
    void carregarApps() {
        fundo.execute(() -> {
            PackageManager pm = getPackageManager();
            Map<String, ApplicationInfo> ai = new HashMap<>();
            Map<String, Intent> ii = new HashMap<>();
            Map<String, String> nn = new HashMap<>();
            Map<String, Drawable> ic = new HashMap<>();
            Set<String> vr = new HashSet<>();
            for (ApplicationInfo a : pm.getInstalledApplications(0)) {
                if (a.packageName.equals(getPackageName())) continue;
                Intent i = intencaoDe(pm, a.packageName);
                if (i == null) continue;
                ai.put(a.packageName, a);
                ii.put(a.packageName, i);
                String nome = a.loadLabel(pm).toString();
                nn.put(a.packageName, nome);
                ic.put(a.packageName, Icones.carregar(this, pm, a, nome));
                if (ehVr(pm, a.packageName)) vr.add(a.packageName);
            }
            List<String> alfabetica = new ArrayList<>(ai.keySet());
            alfabetica.sort(Comparator.comparing(p -> Organizacao.normalizar(nn.get(p))));
            runOnUiThread(() -> {
                infos.clear(); infos.putAll(ai);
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
                vrs.clear(); vrs.addAll(vr);
                if (mudou) armazenamento.salvar(org);
                atualizar();
            });
        });
    }

    private final Set<String> vrs = new HashSet<>();

    private boolean ehVr(PackageManager pm, String p) {
        return pm.resolveActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory("com.oculus.intent.category.VR").setPackage(p), 0) != null;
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
    private Intent intencaoDe(PackageManager pm, String pacote) {
        Intent i = pm.getLaunchIntentForPackage(pacote);
        if (i != null) return i;
        Intent vr = new Intent(Intent.ACTION_MAIN)
                .addCategory("com.oculus.intent.category.VR").setPackage(pacote);
        ResolveInfo r = pm.resolveActivity(vr, 0);
        if (r == null) return null;
        return vr.setClassName(pacote, r.activityInfo.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private boolean sistema(String p) {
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

    private void atualizar() {
        Map<String, String> visiveis = visiveis();
        itens = org.listar(visiveis, categoria, busca, comEscondidos);
        botaoOrdem.setText("Ordem: " + ORDENS[org.ordenacao]);
        botaoOrganizar.setText(organizando ? "Concluir" : "Organizar");
        aviso.setVisibility(organizando || itens.isEmpty() ? View.VISIBLE : View.GONE);
        if (organizando) aviso.setText(movendo == null
                ? "Toque no app que quer mover."
                : "Agora toque no lugar de destino de " + nomes.get(movendo) + ".");
        else if (categoria != null && busca.isEmpty())
            aviso.setText("Categoria vazia. Em Todos, toque no ⋮ de um app e escolha Categoria.");
        else aviso.setText("Nenhum app encontrado.");
        montarAbas();
        adaptador.notifyDataSetChanged();
    }

    private void montarAbas() {
        abas.removeAllViews();
        Map<String, String> v = visiveis();
        abas.addView(aba("Todos", null, org.listar(v, null, "", comEscondidos).size()), margem(-1, dp(48)));
        for (String c : org.categorias)
            abas.addView(aba(c, c, org.listar(v, c, "", comEscondidos).size()), margem(-1, dp(48)));
        abas.addView(botao("+ Categoria", () -> pedirTexto("Nova categoria", "", nome -> {
            org.criarCategoria(nome);
            salvarEAtualizar();
        })), margem(-1, dp(44)));
        if (categoria != null)
            abas.addView(botao("✎ Editar categoria", this::editarCategoria), margem(-1, dp(44)));
    }

    private Button aba(String texto, String valor, int quantos) {
        Button b = botao(texto + "  ·  " + quantos, () -> { categoria = valor; movendo = null; atualizar(); });
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        if (Objects.equals(valor, categoria)) {
            b.setBackground(forma(DESTAQUE, 22));
            b.setTextColor(FUNDO);
        }
        return b;
    }

    private void editarCategoria() {
        String atual = categoria;
        String[] op = {"Renomear", "Mover para a esquerda", "Mover para a direita", "Apagar (os apps continuam)"};
        new AlertDialog.Builder(this).setTitle(atual).setItems(op, (d, i) -> {
            if (i == 0) pedirTexto("Renomear categoria", atual, nome -> {
                if (org.renomearCategoria(atual, nome)) categoria = nome;
                salvarEAtualizar();
            });
            else if (i == 3) confirmar("Apagar " + atual + "?", "Os apps não são apagados.", () -> {
                org.apagarCategoria(atual);
                categoria = null;
                salvarEAtualizar();
            });
            else {
                int de = org.categorias.indexOf(atual), para = de + (i == 1 ? -1 : 1);
                if (para >= 0 && para < org.categorias.size()) Collections.swap(org.categorias, de, para);
                salvarEAtualizar();
            }
        }).show();
    }

    private void sairDoModoOrganizar() {
        organizando = false;
        movendo = null;
    }

    private void tocar(String p) {
        if (!organizando) { abrir(p); return; }
        if (movendo == null) movendo = p;
        else {
            if (org.favoritos.contains(movendo) != org.favoritos.contains(p))
                Toast.makeText(this, "Favoritos ficam no topo: mova entre apps do mesmo tipo.",
                        Toast.LENGTH_LONG).show();
            else org.mover(movendo, p);
            movendo = null;
        }
        salvarEAtualizar();
    }

    private void abrir(String p) {
        Intent i = intencoes.get(p);
        if (i == null) return;
        try {
            startActivity(new Intent(i).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            org.novos.remove(p);
            org.recentes.put(p, System.currentTimeMillis());
            armazenamento.salvar(org);
        } catch (Exception e) {
            alerta("Não abriu", String.valueOf(e.getMessage()));
        }
    }

    private void menu(String p) {
        boolean fav = org.favoritos.contains(p), esc = org.escondidos.contains(p);
        String[] op = {"Abrir", "Fechar aplicativo", fav ? "Tirar dos favoritos" : "Favoritar",
                "Categoria…", "Renomear", esc ? "Mostrar de novo" : "Esconder",
                "Trocar ícone", "Voltar ícone original"};
        new AlertDialog.Builder(this).setTitle(nomes.get(p)).setItems(op, (d, i) -> {
            switch (i) {
                case 0: abrir(p); break;
                case 1: pedirFechar(p); break;
                case 2:
                    if (fav) org.favoritos.remove(p); else org.favoritos.add(p);
                    salvarEAtualizar();
                    break;
                case 3: escolherCategoria(p); break;
                case 4:
                    pedirTexto("Renomear (vazio volta ao original)", nomes.get(p), nome -> {
                        if (nome.isEmpty()) org.nomes.remove(p); else org.nomes.put(p, nome);
                        armazenamento.salvar(org);
                        carregarApps();
                    });
                    break;
                case 6: escolherIcone(p); break;
                case 7:
                    Icones.arquivo(this, p).delete();
                    carregarApps();
                    break;
                default:
                    if (esc) org.escondidos.remove(p); else org.escondidos.add(p);
                    salvarEAtualizar();
            }
        }).show();
    }

    private void escolherIcone(String p) {
        iconePara = p;
        try {
            startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"), ESCOLHER_ICONE);
        } catch (Exception e) {
            alerta("O Quest não abriu o seletor", "Troque o ícone pelo computador, em Computador.");
        }
    }

    @Override
    protected void onActivityResult(int pedido, int resultado, Intent dados) {
        String p = iconePara;
        if (pedido != ESCOLHER_ICONE || resultado != RESULT_OK || dados == null
                || dados.getData() == null || p == null) return;
        fundo.execute(() -> {
            try (InputStream in = getContentResolver().openInputStream(dados.getData())) {
                ByteArrayOutputStream b = new ByteArrayOutputStream();
                byte[] pedaco = new byte[65536];
                int n;
                while ((n = in.read(pedaco)) != -1) {
                    b.write(pedaco, 0, n);
                    if (b.size() > 8 * 1024 * 1024) throw new IOException("Imagem grande demais.");
                }
                Icones.salvar(this, p, b.toByteArray());
                runOnUiThread(this::carregarApps);
            } catch (Exception e) {
                runOnUiThread(() -> alerta("Não troquei o ícone", String.valueOf(e.getMessage())));
            }
        });
    }

    // Alteracoes pedidas pelo computador (chamadas na thread de interface).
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
        salvarEAtualizar();
        if (nome != null) carregarApps();
    }

    private static void marcar(Set<String> s, String p, boolean sim) {
        if (sim) s.add(p); else s.remove(p);
    }

    void moverPeloPc(String p, String destino) {
        org.mover(p, destino);
        org.ordenacao = Organizacao.MANUAL;
        salvarEAtualizar();
    }

    void abrirPeloPc(String p) {
        if (!nomes.containsKey(p)) throw new IllegalArgumentException("App não encontrado.");
        abrir(p);
    }

    /** Chamado fora da thread de interface. */
    String fecharPeloPc(String p) throws Exception {
        if (p == null || !infos.containsKey(p)) throw new IOException("App não encontrado.");
        if (!Protegidos.podeFechar(p, sistema(p), getPackageName()))
            throw new IOException("App do sistema: o launcher não fecha.");
        Adb adb = Adb.get(this);
        if (!adb.garantirConexao()) throw new IOException("Ligue a Conexão do Quest para fechar apps.");
        String r = adb.shell("am force-stop " + p + " 2>&1; sleep 1; echo \"PID=[$(pidof " + p + ")]\"");
        if (!r.contains("PID=[]")) throw new IOException("Não consegui confirmar que fechou: " + r.trim());
        return "O app não está em execução.";
    }

    void criarCategoriaPeloPc(String nome) {
        org.criarCategoria(nome);
        salvarEAtualizar();
    }

    private static List<String> enderecos() {
        List<String> r = new ArrayList<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces()))
                for (InetAddress a : Collections.list(n.getInetAddresses()))
                    if (a instanceof Inet4Address && a.isSiteLocalAddress())
                        r.add("http://" + a.getHostAddress() + ":8080");
        } catch (Exception e) {
            android.util.Log.w("Launcher", "rede", e);
        }
        return r;
    }

    private final Aparelhos aparelhos = new Aparelhos();

    private SharedPreferences prefs() { return getSharedPreferences("pc", MODE_PRIVATE); }

    private void carregarAparelhos() {
        for (Map.Entry<String, ?> e : getSharedPreferences("aparelhos", MODE_PRIVATE).getAll().entrySet())
            aparelhos.restaurar(e.getKey(), String.valueOf(e.getValue()));
    }

    private void salvarAparelhos() {
        SharedPreferences.Editor e = getSharedPreferences("aparelhos", MODE_PRIVATE).edit().clear();
        for (Aparelhos.Aparelho a : aparelhos.todos()) if (a.lembrar) e.putString(a.id, a.nome);
        e.apply();
    }

    private boolean ligarServidor() {
        if (servidor != null) return true;
        try {
            ByteArrayOutputStream pagina = new ByteArrayOutputStream();
            try (InputStream in = getAssets().open("pc.html")) {
                byte[] b = new byte[8192];
                int n;
                while ((n = in.read(b)) != -1) pagina.write(b, 0, n);
            }
            ServidorPc novo = new ServidorPc(aparelhos, pagina.toByteArray(), new PainelPc(this),
                    p -> runOnUiThread(() -> perguntarAparelho(p)));
            novo.ligar(8080);
            novo.anunciar(8081);
            servidor = novo;
            return true;
        } catch (IOException e) {
            alerta("Não consegui ligar a conexão com o PC", String.valueOf(e.getMessage()));
            return false;
        }
    }

    private void perguntarAparelho(Aparelhos.Pedido p) {
        if (isFinishing()) return;
        CheckBox sempre = new CheckBox(this);
        sempre.setText("Sempre permitir este computador");
        sempre.setChecked(true);
        new AlertDialog.Builder(this).setTitle("Permitir este computador?")
                .setMessage(p.nome + " · " + p.ip + "\n\nCódigo: " + p.codigo
                        + "\nConfira se é o mesmo da tela do PC.\n\nEle poderá ver, apagar e instalar arquivos.")
                .setView(sempre).setCancelable(false)
                .setPositiveButton("Permitir", (d, i) -> {
                    aparelhos.responder(p, true, sempre.isChecked());
                    salvarAparelhos();
                    // computador lembrado: a conexao liga junto com o launcher
                    if (sempre.isChecked()) prefs().edit().putBoolean("sempreLigado", true).apply();
                })
                .setNegativeButton("Recusar", (d, i) -> aparelhos.responder(p, false, false)).show();
    }

    private void telaPc() {
        if (!ligarServidor()) return;
        List<String> ip = enderecos();
        String texto = (ip.isEmpty() ? "O Quest não está em nenhuma rede Wi-Fi.\nCom cabo ainda funciona."
                : "No navegador do PC (mesma rede):\n\n" + TextUtils.join("\n", ip))
                + "\n\nOu rode o programa \"Abrir Quest\" no PC, que acha o Quest sozinho."
                + "\nDeixe o launcher aberto. Use só em uma rede sua.";
        AlertDialog.Builder d = new AlertDialog.Builder(this).setTitle("Computador")
                .setMessage(texto).setPositiveButton("OK", null)
                .setNeutralButton("Computadores permitidos", (x, i) -> listarAparelhos())
                .setNegativeButton("Desligar", (x, i) -> {
                    prefs().edit().putBoolean("sempreLigado", false).apply();
                    servidor.desligar();
                    servidor = null;
                });
        d.show();
    }

    private void listarAparelhos() {
        List<Aparelhos.Aparelho> todos = aparelhos.todos();
        if (todos.isEmpty()) { alerta("Computadores permitidos", "Nenhum ainda."); return; }
        String[] nomesPc = new String[todos.size()];
        for (int i = 0; i < nomesPc.length; i++)
            nomesPc[i] = todos.get(i).nome + (todos.get(i).lembrar ? "" : " · só agora");
        new AlertDialog.Builder(this).setTitle("Toque para remover")
                .setItems(nomesPc, (d, i) -> confirmar("Remover " + nomesPc[i] + "?",
                        "Ele vai precisar pedir permissão de novo.", () -> {
                            aparelhos.remover(todos.get(i).id);
                            salvarAparelhos();
                        }))
                .setNegativeButton("Fechar", null).show();
    }

    private void escolherCategoria(String p) {
        List<String> op = new ArrayList<>();
        op.add("Nenhuma");
        op.addAll(org.categorias);
        int atual = Math.max(0, op.indexOf(org.categoriaDe.get(p)));
        new AlertDialog.Builder(this).setTitle("Categoria de " + nomes.get(p))
                .setSingleChoiceItems(op.toArray(new String[0]), atual, (d, i) -> {
                    if (i == 0) org.categoriaDe.remove(p); else org.categoriaDe.put(p, op.get(i));
                    d.dismiss();
                    salvarEAtualizar();
                }).show();
    }

    private void pedirFechar(String p) {
        if (!Protegidos.podeFechar(p, sistema(p), getPackageName())) {
            alerta("Protegido", "Este é um app do sistema. O launcher não fecha ele.");
            return;
        }
        confirmar("Fechar " + nomes.get(p) + "?",
                "O app será forçado a parar. O que não foi salvo se perde.", () -> fechar(p));
    }

    private void fechar(String p) {
        String nome = nomes.get(p);
        Toast.makeText(this, "Fechando…", Toast.LENGTH_SHORT).show();
        fundo.execute(() -> {
            String erro = null;
            try {
                Adb adb = Adb.get(this);
                if (!adb.garantirConexao()) {
                    runOnUiThread(this::avisoSemConexao);
                    return;
                }
                String r = adb.shell("am force-stop " + p + " 2>&1; sleep 1; echo \"PID=[$(pidof " + p + ")]\"");
                if (!r.contains("PID=[]")) erro = "O sistema respondeu:\n" + r.trim();
            } catch (Throwable e) {
                erro = e.toString();
            }
            String falha = erro;
            runOnUiThread(() -> {
                if (falha == null)
                    Toast.makeText(this, nome + " não está em execução.", Toast.LENGTH_LONG).show();
                else alerta("Não consegui confirmar que " + nome + " fechou", falha);
            });
        });
    }

    private void avisoSemConexao() {
        new AlertDialog.Builder(this).setTitle("Conexão não está ativa")
                .setMessage("Para isso, ligue a Depuração sem fio do Quest. "
                        + "Depois de reiniciar o aparelho ela desliga.")
                .setPositiveButton("Configurar", (d, i) -> telaConexao())
                .setNegativeButton("Agora não", null).show();
    }

    private void telaConexao() {
        LinearLayout caixa = new LinearLayout(this);
        caixa.setOrientation(LinearLayout.VERTICAL);
        caixa.setPadding(dp(24), dp(8), dp(24), dp(8));
        TextView t = new TextView(this);
        t.setTextSize(15);
        t.setText("1. Toque em Abrir Configurações e, na tela que aparecer, em Abrir.\n"
                + "2. Vá em About Headset (Sobre) e toque 7 vezes em Build Number.\n"
                + "3. Entre em Developer Options > Wireless debugging e ligue.\n"
                + "4. Toque em Pair device with pairing code.\n"
                + "5. SEM fechar essa janela, volte aqui, digite os 6 números e toque em Parear.\n\n"
                + "Já pareou antes? Ligue a Depuração sem fio e toque em Testar conexão.");
        caixa.addView(t);
        caixa.addView(botao("Abrir Configurações", () -> {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        android.net.Uri.parse("package:com.android.settings"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            } catch (Exception e) {
                alerta("Não abriu", e.toString());
            }
        }));
        EditText codigo = campoNumero("Código de 6 números");
        EditText porta = campoNumero("Porta (só se não achar sozinho)");
        caixa.addView(codigo);
        caixa.addView(porta);
        TextView estado = new TextView(this);
        estado.setTextColor(DESTAQUE);
        estado.setTextSize(15);
        caixa.addView(botao("Parear", () -> {
            String c = codigo.getText().toString().trim(), pt = porta.getText().toString().trim();
            if (!c.matches("\\d{6}")) { estado.setText("Digite os 6 números."); return; }
            if (!pt.isEmpty() && !pt.matches("\\d{1,5}")) { estado.setText("Porta inválida."); return; }
            estado.setText("Pareando… (pode levar até 30 segundos)");
            fundo.execute(() -> {
                String r;
                try {
                    Adb adb = Adb.get(this);
                    int n = pt.isEmpty() ? adb.acharPortaPareamento(15000) : Integer.parseInt(pt);
                    if (n <= 0) r = "Não achei a porta. Digite o número que aparece depois dos dois-pontos no endereço.";
                    else {
                        adb.parear(n, c);
                        r = adb.garantirConexao() ? "Conectado! Já dá para fechar apps."
                                : "Pareou, mas não conectou. Toque em Testar conexão.";
                    }
                } catch (Throwable e) {
                    r = "Erro ao parear: " + e;
                }
                String texto = r;
                runOnUiThread(() -> estado.setText(texto));
            });
        }));
        caixa.addView(botao("Testar conexão", () -> {
            estado.setText("Testando…");
            fundo.execute(() -> {
                String r;
                try {
                    Adb adb = Adb.get(this);
                    r = adb.garantirConexao() ? "Conectado: " + adb.shell("id").trim()
                            : "Sem conexão. A Depuração sem fio está ligada?";
                } catch (Throwable e) {
                    r = "Erro: " + e;
                }
                String texto = r;
                runOnUiThread(() -> estado.setText(texto));
            });
        }));
        caixa.addView(estado);
        ScrollView rolagem = new ScrollView(this);
        rolagem.addView(caixa);
        new AlertDialog.Builder(this).setTitle("Conexão do Quest (fechar apps e instalar)")
                .setView(rolagem).setNegativeButton("Fechar", null).show();
    }

    private EditText campoNumero(String dica) {
        EditText e = new EditText(this);
        e.setHint(dica);
        e.setSingleLine();
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        return e;
    }

    private void opcoes() {
        String[] op = {"Conexão do Quest (fechar apps e instalar)",
                (org.mostrarSistema ? "Esconder" : "Mostrar") + " apps de sistema",
                (comEscondidos ? "Ocultar" : "Ver") + " apps que escondi"};
        new AlertDialog.Builder(this).setTitle("Opções").setItems(op, (d, i) -> {
            if (i == 0) telaConexao();
            else {
                if (i == 1) org.mostrarSistema = !org.mostrarSistema;
                else comEscondidos = !comEscondidos;
                salvarEAtualizar();
            }
        }).show();
    }

    private void salvarEAtualizar() {
        armazenamento.salvar(org);
        atualizar();
    }

    private interface Texto { void usar(String s); }

    private void pedirTexto(String titulo, String inicial, Texto uso) {
        EditText e = new EditText(this);
        e.setSingleLine();
        e.setText(inicial);
        new AlertDialog.Builder(this).setTitle(titulo).setView(e)
                .setPositiveButton("OK", (d, i) -> uso.usar(e.getText().toString().trim()))
                .setNegativeButton("Cancelar", null).show();
    }

    private void confirmar(String titulo, String texto, Runnable sim) {
        new AlertDialog.Builder(this).setTitle(titulo).setMessage(texto)
                .setPositiveButton("Sim", (d, i) -> sim.run())
                .setNegativeButton("Cancelar", null).show();
    }

    private void alerta(String titulo, String texto) {
        if (isFinishing()) return;
        new AlertDialog.Builder(this).setTitle(titulo).setMessage(texto)
                .setPositiveButton("OK", null).show();
    }
}
