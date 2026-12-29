package com.titoproductions.launcher;

import java.util.*;

public class Teste {
    static void igual(Object esperado, Object obtido, String nome) {
        if (!esperado.equals(obtido)) throw new AssertionError(nome + ": " + esperado + " != " + obtido);
        System.out.println("ok " + nome);
    }

    static String pedir(String metodo, String caminho, String pin, String corpo) throws Exception {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(
                "http://127.0.0.1:18099" + caminho).openConnection(java.net.Proxy.NO_PROXY);
        c.setRequestMethod(metodo);
        if (pin != null) c.setRequestProperty("X-Pin", pin);
        if (corpo != null) { c.setDoOutput(true); c.getOutputStream().write(corpo.getBytes()); }
        int cod = c.getResponseCode();
        java.io.InputStream in = cod < 400 ? c.getInputStream() : c.getErrorStream();
        return cod + " " + new String(in.readAllBytes());
    }

    public static void main(String[] args) throws Exception {
        Organizacao o = new Organizacao();
        Map<String, String> v = new LinkedHashMap<>();
        v.put("a.a", "Zelda"); v.put("b.b", "Árvore"); v.put("c.c", "Beat");
        o.incorporar(new ArrayList<>(v.keySet()));
        igual(Set.of(), o.novos, "primeira vez nada e novo");
        o.mover("c.c", "a.a");
        igual(List.of("c.c", "a.a", "b.b"), o.listar(v, null, "", false), "ordem manual");
        v.put("d.d", "Novo jogo");
        o.incorporar(new ArrayList<>(v.keySet()));
        igual(List.of("c.c", "a.a", "b.b", "d.d"), o.listar(v, null, "", false), "novo entra no fim");
        igual(Set.of("d.d"), o.novos, "marcado como novo");
        o.incorporar(List.of("d.d"));
        igual(List.of("c.c", "a.a", "b.b", "d.d"), o.ordem, "desinstalar nao perde o lugar");
        o.favoritos.add("b.b");
        igual(List.of("b.b", "c.c", "a.a", "d.d"), o.listar(v, null, "", false), "favorito no topo");
        o.ordenacao = Organizacao.AZ;
        igual(List.of("b.b", "c.c", "d.d", "a.a"), o.listar(v, null, "", false), "A-Z");
        o.ordenacao = Organizacao.RECENTES;
        o.recentes.put("d.d", 5L);
        igual(List.of("b.b", "d.d", "c.c", "a.a"), o.listar(v, null, "", false), "recentes");
        o.ordenacao = Organizacao.MANUAL;
        igual(List.of("b.b"), o.listar(v, null, "arvore", false), "busca sem acento");
        o.criarCategoria("Jogos");
        o.categoriaDe.put("a.a", "Jogos");
        o.renomearCategoria("Jogos", "Games");
        igual(List.of("a.a"), o.listar(v, "Games", "", false), "renomear categoria");
        o.apagarCategoria("Games");
        igual(Map.of(), o.categoriaDe, "apagar categoria");
        o.escondidos.add("c.c");
        igual(List.of("b.b", "a.a", "d.d"), o.listar(v, null, "", false), "escondido");

        Organizacao s = new Organizacao();
        s.criarCategoria("Jogos");
        s.sugerir("x.y", "Jogos");
        igual("Jogos", s.categoriaDe.get("x.y"), "sugestao aplicada");
        s.categoriaDe.remove("x.y");
        s.sugerir("x.y", "Jogos");
        igual(false, s.categoriaDe.containsKey("x.y"), "escolha do usuario respeitada");
        igual("Entretenimento", Classificador.sugerir("com.whatsapp", false, false, false), "whatsapp");
        igual("Jogos", Classificador.sugerir("com.beatgames.beatsaber", false, false, true), "jogo vr");

        java.io.File raiz = java.nio.file.Files.createTempDirectory("r").toFile();
        for (String ruim : new String[]{"..", "a/../../x", "../" + raiz.getName() + "x"}) {
            try { Arquivos.dentro(raiz, ruim); throw new AssertionError("saiu da raiz: " + ruim); }
            catch (java.io.IOException ok) { System.out.println("ok bloqueia " + ruim); }
        }
        byte[] d = {1, 2, 3};
        Arquivos.receber(raiz, "../../a.txt", new java.io.ByteArrayInputStream(d), 3);
        igual("a (1).txt", Arquivos.receber(raiz, "a.txt", new java.io.ByteArrayInputStream(d), 3).getName(), "nao sobrescreve");
        try { Arquivos.receber(raiz, "b.txt", new java.io.ByteArrayInputStream(d), 9); throw new AssertionError("parcial"); }
        catch (java.io.IOException ok) { igual(2, raiz.list().length, "envio incompleto nao fica"); }

        ServidorPc srv = new ServidorPc("123456", "<h1>oi</h1>".getBytes(), (m, c, q, in, n) ->
                ServidorPc.Resposta.texto(200, m + " " + c + " " + q.get("p") + " " + in.readAllBytes().length));
        srv.ligar(18099);
        igual("200 <h1>oi</h1>", pedir("GET", "/", null, null), "pagina");
        igual("403 PIN errado.", pedir("GET", "/api/x", "000000", null), "pin errado");
        igual("200 POST /api/x a b 5", pedir("POST", "/api/x?p=a%20b", "123456", "12345"), "pin certo com corpo");
        for (int i = 0; i < 10; i++) pedir("GET", "/api/x", "1", null);
        igual(true, pedir("GET", "/api/x", "123456", null).startsWith("429"), "bloqueia forca bruta");
        srv.desligar();

        String eu = "com.titoproductions.launcher";
        igual(false, Protegidos.podeFechar(eu, false, eu), "nao fecha a si mesmo");
        igual(false, Protegidos.podeFechar("com.oculus.vrshell", true, eu), "nao fecha o shell");
        igual(false, Protegidos.podeFechar("a.b; reboot", false, eu), "recusa injecao");
        igual(true, Protegidos.podeFechar("com.beatgames.beatsaber", false, eu), "fecha jogo");
        igual(true, Protegidos.podeFechar("com.oculus.browser", true, eu), "fecha navegador");
    }
}
