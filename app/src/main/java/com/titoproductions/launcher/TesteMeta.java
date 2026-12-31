package com.titoproductions.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.ContentResolver;
import android.content.Intent;
import android.net.Uri;
import android.os.Environment;
import android.provider.Settings;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Tela do teste do botao Meta. */
final class TesteMeta {
    private final Activity tela;
    private final TextView estado;

    private TesteMeta(Activity tela) {
        this.tela = tela;
        estado = new TextView(tela);
    }

    static void abrir(Activity tela) { new TesteMeta(tela).montar(); }

    private void montar() {
        LinearLayout caixa = new LinearLayout(tela);
        caixa.setOrientation(LinearLayout.VERTICAL);
        int m = Math.round(20 * tela.getResources().getDisplayMetrics().density);
        caixa.setPadding(m, m, m, m);
        TextView texto = new TextView(tela);
        texto.setText("Este teste não abre nada: só anota o que o Quest avisa quando você usa o botão Meta.\n\n"
                + "1. Ligue o teste.\n"
                + "2. Toque em \"Vou clicar 1 vez\", clique uma vez no Meta, espere 3 segundos, feche o menu.\n"
                + "3. Toque em \"Vou clicar 2 vezes\", clique duas vezes rápido, espere 3 segundos.\n"
                + "4. Toque em \"Salvar resultado\".\n");
        caixa.addView(texto);
        botao(caixa, "Ligar o teste", () -> ligar(true));
        botao(caixa, "Vou clicar 1 vez", () -> marcar("1 CLIQUE"));
        botao(caixa, "Vou clicar 2 vezes", () -> marcar("2 CLIQUES"));
        botao(caixa, "Salvar resultado", this::salvar);
        botao(caixa, "Desligar o teste", () -> ligar(false));
        botao(caixa, "Ligar na mão (Acessibilidade do Android)", () -> abrirAjuste(
                new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).setPackage("com.android.settings")));
        botao(caixa, "Informações do app", () -> abrirAjuste(
                new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                        Uri.parse("package:" + tela.getPackageName())).setPackage("com.android.settings")));
        caixa.addView(estado);
        ScrollView rolagem = new ScrollView(tela);
        rolagem.addView(caixa);
        estado.setText(situacao());
        new AlertDialog.Builder(tela).setTitle("Botão Meta (teste)").setView(rolagem)
                .setNegativeButton("Fechar", (d, i) -> AtalhoMeta.parar()).show();
    }

    private void botao(LinearLayout caixa, String nome, Runnable acao) {
        Button b = new Button(tela);
        b.setText(nome);
        b.setAllCaps(false);
        b.setOnClickListener(v -> acao.run());
        caixa.addView(b);
    }

    private String servico() {
        return new ComponentName(tela, AtalhoMeta.class).flattenToString();
    }

    private boolean nosso(String item) {
        return new ComponentName(tela, AtalhoMeta.class).equals(ComponentName.unflattenFromString(item));
    }

    /** Se o nosso servico esta na lista do sistema, em nome completo ou abreviado. */
    private boolean naLista() {
        String atual = Settings.Secure.getString(tela.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (atual != null) for (String s : atual.split(":")) if (nosso(s)) return true;
        return false;
    }

    private String situacao() {
        if (AtalhoMeta.rodando) return "Teste ligado e funcionando.";
        if (!naLista()) return "Teste desligado.";
        return "Pedi para ligar, mas o Quest não iniciou o teste.";
    }

    private void abrirAjuste(Intent i) {
        try {
            tela.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            estado.setText("Na tela que abriu, procure \"Meu Launcher\" e ative. Se aparecer "
                    + "\"configuração restrita\", toque em Informações do app, no menu ⋮, "
                    + "\"Permitir configurações restritas\".");
        } catch (Exception e) {
            estado.setText("O Quest não deixou abrir essa tela: " + e.getMessage());
        }
    }

    /** O sistema leva um instante para iniciar o servico: confere depois. */
    private void conferir(boolean ligar) {
        estado.setText(ligar ? "Ligando…" : "Desligando…");
        estado.postDelayed(() -> {
            if (!ligar || AtalhoMeta.rodando) estado.setText(situacao());
            else tentarPeloAdb();
        }, 2500);
    }

    /** Segunda tentativa: grava o ajuste como o ADB faz, sem apagar os outros servicos. */
    private void tentarPeloAdb() {
        estado.setText("Tentando de outro jeito…");
        String atual = Settings.Secure.getString(tela.getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        StringBuilder lista = new StringBuilder();
        if (atual != null) for (String x : atual.split(":"))
            if (x.matches("[A-Za-z0-9_./$]+") && !nosso(x)) lista.append(x).append(':');
        lista.append(servico());
        new Thread(() -> {
            String nota = "";
            try {
                Adb adb = Adb.get(tela);
                if (adb.garantirConexao())
                    adb.shell("settings put secure enabled_accessibility_services '" + lista
                            + "' 2>&1; settings put secure accessibility_enabled 1 2>&1");
                else nota = " (Conexão do Quest desligada)";
            } catch (Throwable e) {
                nota = " (" + e.getMessage() + ")";
            }
            String fim = nota;
            tela.runOnUiThread(() -> estado.postDelayed(() -> estado.setText(AtalhoMeta.rodando
                    ? situacao()
                    : situacao() + fim + "\nToque em \"Ligar na mão\"."), 2500));
        }).start();
    }

    private void marcar(String titulo) {
        if (!AtalhoMeta.rodando) { estado.setText(situacao() + " Toque em \"Ligar o teste\"."); return; }
        AtalhoMeta.marcar(titulo);
        estado.setText("Gravando " + titulo.toLowerCase() + ". Pode usar o botão Meta.");
    }

    /** Liga ou desliga so o nosso servico, sem mexer nos outros. */
    private void gravarAjuste(boolean ligar) {
        ContentResolver cr = tela.getContentResolver();
        String atual = Settings.Secure.getString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        StringBuilder novo = new StringBuilder();
        if (atual != null) for (String s : atual.split(":"))
            if (!s.isEmpty() && !nosso(s)) novo.append(s).append(':');
        if (ligar) novo.append(servico());
        Settings.Secure.putString(cr, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES, novo.toString());
        if (ligar) Settings.Secure.putInt(cr, Settings.Secure.ACCESSIBILITY_ENABLED, 1);
    }

    private void ligar(boolean ligar) {
        if (!ligar) AtalhoMeta.limpar();
        try {
            gravarAjuste(ligar);
            conferir(ligar);
        } catch (SecurityException semPermissao) {
            estado.setText("Pedindo a permissão pela Conexão do Quest…");
            new Thread(() -> {
                String erro = null;
                try {
                    Adb adb = Adb.get(tela);
                    if (adb.garantirConexao())
                        adb.shell("pm grant " + tela.getPackageName()
                                + " android.permission.WRITE_SECURE_SETTINGS 2>&1");
                } catch (Throwable e) {
                    erro = e.toString();
                }
                String falha = erro;
                tela.runOnUiThread(() -> {
                    try {
                        gravarAjuste(ligar);
                        conferir(ligar);
                    } catch (SecurityException e) {
                        estado.setText("Falta permissão. Ligue o cabo no PC e use \"Liberar permissões\" "
                                + "no programa, ou ative a Conexão do Quest em Opções."
                                + (falha == null ? "" : "\n" + falha));
                    }
                });
            }).start();
        }
    }

    private void salvar() {
        AtalhoMeta.parar();
        String r = AtalhoMeta.ler();
        if (r.isEmpty()) { estado.setText("Nada foi anotado. Ligue o teste e repita os passos 2 e 3."); return; }
        File destino = new File(Environment.getExternalStoragePublicDirectory(
                Environment.DIRECTORY_DOWNLOADS), "teste-botao-meta.txt");
        try (OutputStream o = new FileOutputStream(destino)) {
            o.write(r.getBytes(StandardCharsets.UTF_8));
            estado.setText("Salvo em Downloads: teste-botao-meta.txt\n\n" + r);
        } catch (Exception e) {
            estado.setText("Não consegui salvar (" + e.getMessage() + "). Tire um print disto:\n\n" + r);
        }
    }
}
