package com.titoproductions.launcher;

import java.util.*;

public class Teste {
    static void igual(Object esperado, Object obtido, String nome) {
        if (!esperado.equals(obtido)) throw new AssertionError(nome + ": " + esperado + " != " + obtido);
        System.out.println("ok " + nome);
    }

    public static void main(String[] args) {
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

        String eu = "com.titoproductions.launcher";
        igual(false, Protegidos.podeFechar(eu, false, eu), "nao fecha a si mesmo");
        igual(false, Protegidos.podeFechar("com.oculus.vrshell", true, eu), "nao fecha o shell");
        igual(false, Protegidos.podeFechar("a.b; reboot", false, eu), "recusa injecao");
        igual(true, Protegidos.podeFechar("com.beatgames.beatsaber", false, eu), "fecha jogo");
        igual(true, Protegidos.podeFechar("com.oculus.browser", true, eu), "fecha navegador");
    }
}
