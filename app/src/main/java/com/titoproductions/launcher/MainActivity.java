package com.titoproductions.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.*;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends Activity {
    private static final int FUNDO = 0xFF101418, CARTAO = 0xFF1C232B, DESTAQUE = 0xFF4FC3F7;
    private static final String[] ORDENS = {"Minha ordem", "A–Z", "Recentes"};

    private Armazenamento armazenamento;
    private Organizacao org;
    private final ExecutorService fundo = Executors.newSingleThreadExecutor();
    private final Map<String, ApplicationInfo> infos = new HashMap<>();
    private final Map<String, Intent> intencoes = new HashMap<>();
    private final Map<String, String> nomes = new HashMap<>();
    private final Map<String, Drawable> icones = new HashMap<>();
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
        super.onDestroy();
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private Button botao(String texto, Runnable acao) {
        Button b = new Button(this);
        b.setText(texto);
        b.setAllCaps(false);
        b.setOnClickListener(v -> acao.run());
        return b;
    }

    private void montarTela() {
        LinearLayout raiz = new LinearLayout(this);
        raiz.setOrientation(LinearLayout.VERTICAL);
        raiz.setBackgroundColor(FUNDO);
        raiz.setPadding(dp(16), dp(12), dp(16), dp(8));

        LinearLayout topo = new LinearLayout(this);
        EditText campo = new EditText(this);
        campo.setHint("Buscar…");
        campo.setSingleLine();
        campo.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable s) { busca = s.toString(); atualizar(); }
        });
        topo.addView(campo, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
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
        topo.addView(botaoOrdem);
        topo.addView(botaoOrganizar);
        topo.addView(botao("Opções", this::opcoes));
        raiz.addView(topo);

        HorizontalScrollView rolagem = new HorizontalScrollView(this);
        abas = new LinearLayout(this);
        rolagem.addView(abas);
        raiz.addView(rolagem);

        aviso = new TextView(this);
        aviso.setTextColor(DESTAQUE);
        aviso.setTextSize(16);
        aviso.setPadding(dp(8), dp(4), dp(8), dp(4));
        raiz.addView(aviso);

        GridView grade = new GridView(this);
        grade.setNumColumns(GridView.AUTO_FIT);
        grade.setColumnWidth(dp(150));
        grade.setStretchMode(GridView.STRETCH_COLUMN_WIDTH);
        grade.setHorizontalSpacing(dp(10));
        grade.setVerticalSpacing(dp(10));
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
        raiz.addView(grade, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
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

        GradientDrawable forma = new GradientDrawable();
        forma.setColor(CARTAO);
        forma.setCornerRadius(dp(14));
        if (pacote.equals(movendo)) forma.setStroke(dp(3), DESTAQUE);
        velho.setBackground(forma);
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
    private void carregarApps() {
        fundo.execute(() -> {
            PackageManager pm = getPackageManager();
            Map<String, ApplicationInfo> ai = new HashMap<>();
            Map<String, Intent> ii = new HashMap<>();
            Map<String, String> nn = new HashMap<>();
            Map<String, Drawable> ic = new HashMap<>();
            for (ApplicationInfo a : pm.getInstalledApplications(0)) {
                if (a.packageName.equals(getPackageName())) continue;
                Intent i = intencaoDe(pm, a.packageName);
                if (i == null) continue;
                ai.put(a.packageName, a);
                ii.put(a.packageName, i);
                nn.put(a.packageName, a.loadLabel(pm).toString());
                ic.put(a.packageName, a.loadIcon(pm));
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
                if (org.incorporar(alfabetica)) armazenamento.salvar(org);
                atualizar();
            });
        });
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

    private void atualizar() {
        Map<String, String> visiveis = new HashMap<>(nomes);
        if (!org.mostrarSistema) visiveis.keySet().removeIf(p -> sistema(p)
                && !Protegidos.SISTEMA_UTIL.contains(p)
                && !org.favoritos.contains(p) && !org.categoriaDe.containsKey(p));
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
        abas.addView(aba("Todos", null));
        for (String c : org.categorias) abas.addView(aba(c, c));
        abas.addView(botao("+ Categoria", () -> pedirTexto("Nova categoria", "", nome -> {
            org.criarCategoria(nome);
            salvarEAtualizar();
        })));
        if (categoria != null) abas.addView(botao("✎ Editar categoria", this::editarCategoria));
    }

    private Button aba(String texto, String valor) {
        Button b = botao(texto, () -> { categoria = valor; movendo = null; atualizar(); });
        if (Objects.equals(valor, categoria)) b.setTextColor(DESTAQUE);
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
                "Categoria…", "Renomear", esc ? "Mostrar de novo" : "Esconder"};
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
                default:
                    if (esc) org.escondidos.remove(p); else org.escondidos.add(p);
                    salvarEAtualizar();
            }
        }).show();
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
                .setMessage("Para fechar apps, ligue a Depuração sem fio do Quest. "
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
        new AlertDialog.Builder(this).setTitle("Conexão para fechar apps")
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
        String[] op = {"Conexão para fechar apps",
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
