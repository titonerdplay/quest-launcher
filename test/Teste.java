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
        if (pin != null) c.setRequestProperty("X-Chave", pin);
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

        java.io.File sub = Arquivos.novaPasta(raiz, "p");
        java.io.File a1 = new java.io.File(raiz, "a.txt");
        igual(true, new java.io.File(raiz, "a (1).txt").exists(), "base");
        Arquivos.transferir(a1, sub, false);
        igual(true, a1.exists() && new java.io.File(sub, "a.txt").exists(), "copiar");
        igual("a (1).txt", Arquivos.transferir(a1, sub, true).getName(), "mover sem sobrescrever");
        try { Arquivos.transferir(sub, sub, true); throw new AssertionError("x"); }
        catch (java.io.IOException ok) { System.out.println("ok pasta nela mesma"); }
        try { Arquivos.renomear(sub, "../fora"); throw new AssertionError("x"); }
        catch (java.io.IOException ok) { System.out.println("ok renomear invalido"); }
        try { Arquivos.apagar(raiz, raiz); throw new AssertionError("x"); }
        catch (java.io.IOException ok) { System.out.println("ok nao apaga a raiz"); }
        Arquivos.apagar(raiz, sub);
        igual(false, sub.exists(), "apagar pasta");
        igual("'a'\\''b'", Arquivos.aspas("a'b"), "aspas do shell");

        Aparelhos ap = new Aparelhos();
        java.util.List<Aparelhos.Pedido> pedidos = new java.util.ArrayList<>();
        ServidorPc srv = new ServidorPc(ap, "<h1>oi</h1>".getBytes(), (m, c, q, in, n) ->
                c.equals("/api/recusa") ? ServidorPc.Resposta.texto(403, "Sem permissão") : ServidorPc.Resposta.texto(200, m + " " + c + " " + q.get("p") + " " + in.readAllBytes().length),
                pedidos::add);
        srv.ligar(18099);
        igual("200 <h1>oi</h1>", pedir("GET", "/", null, null), "pagina");
        igual(true, pedir("GET", "/api/x", "falsa", null).startsWith("403"), "sem autorizacao");
        String chave = pedir("POST", "/api/pedir?nome=PC", null, "").split(" ")[2];
        igual("200 aguardando", pedir("GET", "/api/situacao", chave, null), "aguardando");
        igual(true, pedir("GET", "/api/x", chave, null).startsWith("403"), "antes de permitir");
        igual(true, pedir("POST", "/api/pedir?nome=outro", null, "").startsWith("429"), "um pedido por vez");
        ap.responder(pedidos.get(0), true, true);
        igual("200 POST /api/x a b 5", pedir("POST", "/api/x?p=a%20b", chave, "12345"), "autorizado");
        igual(true, pedir("POST", "/api/recusa", chave, "x".repeat(20_000_000)).startsWith("403 Sem"),
                "recusa de envio grande chega ao navegador");
        ap.remover(ap.todos().get(0).id);
        igual(true, pedir("GET", "/api/x", chave, null).startsWith("403"), "removido perde o acesso");
        pedir("POST", "/api/pedir", null, "");
        ap.responder(pedidos.get(1), false, false);
        igual(true, pedir("POST", "/api/pedir", null, "").startsWith("429"), "recusado nao insiste");
        igual(false, ServidorPc.hostAceito("site-malicioso.com:8080"), "host estranho");
        igual(true, ServidorPc.hostAceito("192.168.0.10:8080"), "host ip");
        igual("[2, 5]", java.util.Arrays.toString(ServidorPc.faixa("bytes=2-5", 10)), "faixa");
        igual("[7, 9]", java.util.Arrays.toString(ServidorPc.faixa("bytes=-3", 10)), "faixa do fim");
        igual("[4, 9]", java.util.Arrays.toString(ServidorPc.faixa("bytes=4-", 10)), "faixa aberta");
        igual(true, ServidorPc.faixa("bytes=20-", 10) == null, "faixa fora");
        java.io.File video = new java.io.File(raiz, "v.mp4");
        java.nio.file.Files.write(video.toPath(), "0123456789".getBytes());
        ServidorPc s2 = new ServidorPc(ap, new byte[0], (m, c, q, in, n) ->
                ServidorPc.Resposta.arquivo(video, "video/mp4"), pedidos::add);
        ap.restaurar(Aparelhos.resumo("k"), "teste");
        s2.ligar(18098);
        java.net.HttpURLConnection h = (java.net.HttpURLConnection) new java.net.URL(
                "http://127.0.0.1:18098/api/v?chave=k").openConnection(java.net.Proxy.NO_PROXY);
        h.setRequestProperty("Range", "bytes=3-6");
        igual(206, h.getResponseCode(), "codigo parcial");
        igual("3456", new String(h.getInputStream().readAllBytes()), "pedaco certo");
        s2.desligar();
        srv.desligar();

        String eu = "com.titoproductions.launcher";
        igual(false, Protegidos.podeFechar(eu, false, eu), "nao fecha a si mesmo");
        igual(false, Protegidos.podeFechar("com.oculus.vrshell", true, eu), "nao fecha o shell");
        igual(false, Protegidos.podeFechar("a.b; reboot", false, eu), "recusa injecao");
        igual(true, Protegidos.podeFechar("com.beatgames.beatsaber", false, eu), "fecha jogo");
        igual(true, Protegidos.podeFechar("com.oculus.browser", true, eu), "fecha navegador");
    }
}
