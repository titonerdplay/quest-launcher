package com.titoproductions.launcher;

import java.util.*;

/** A organizacao do usuario. Java puro (sem Android) para poder ser testada. */
final class Organizacao {
    static final int MANUAL = 0, AZ = 1, RECENTES = 2;

    final List<String> ordem = new ArrayList<>();
    final Set<String> favoritos = new HashSet<>();
    final Set<String> escondidos = new HashSet<>();
    final Set<String> novos = new HashSet<>();
    final Map<String, String> nomes = new HashMap<>();
    final List<String> categorias = new ArrayList<>();
    final Map<String, String> categoriaDe = new HashMap<>();
    final Map<String, Long> recentes = new HashMap<>();
    /** Apps que ja passaram pela classificacao automatica: o usuario manda depois disso. */
    final Set<String> avaliados = new HashSet<>();
    int ordenacao = MANUAL;
    boolean mostrarSistema = false;

    /**
     * Acrescenta apps desconhecidos no fim. Nunca remove nem reordena: um app
     * desinstalado guarda o lugar para quando voltar.
     */
    boolean incorporar(List<String> instalados) {
        boolean primeiraVez = ordem.isEmpty();
        Set<String> conhecidos = new HashSet<>(ordem);
        boolean mudou = false;
        for (String p : instalados) {
            if (conhecidos.add(p)) {
                ordem.add(p);
                if (!primeiraVez) novos.add(p);
                mudou = true;
            }
        }
        return mudou;
    }

    /** Coloca o app no lugar do destino (serve para mover para frente ou para tras). */
    void mover(String app, String destino) {
        int de = ordem.indexOf(app), para = ordem.indexOf(destino);
        if (de < 0 || para < 0 || de == para) return;
        ordem.remove(de);
        ordem.add(para, app);
    }

    void criarCategoria(String nome) {
        if (!nome.isEmpty() && !categorias.contains(nome)) categorias.add(nome);
    }

    /** Aplica a sugestao uma unica vez, sem mexer no que o usuario ja escolheu. */
    void sugerir(String app, String categoria) {
        if (avaliados.add(app) && categoria != null && categorias.contains(categoria))
            categoriaDe.putIfAbsent(app, categoria);
    }

    boolean renomearCategoria(String antiga, String nova) {
        int i = categorias.indexOf(antiga);
        if (i < 0 || nova.isEmpty() || categorias.contains(nova)) return false;
        categorias.set(i, nova);
        for (Map.Entry<String, String> e : categoriaDe.entrySet())
            if (e.getValue().equals(antiga)) e.setValue(nova);
        return true;
    }

    void apagarCategoria(String nome) {
        categorias.remove(nome);
        categoriaDe.values().removeIf(nome::equals);
    }

    /**
     * Lista a exibir. Favoritos sempre no topo. categoria == null mostra todos.
     * @param visiveis app -> nome exibido, apenas os instalados que o filtro de sistema permite
     */
    List<String> listar(Map<String, String> visiveis, String categoria, String busca,
                        boolean comEscondidos) {
        String b = normalizar(busca);
        List<String> r = new ArrayList<>();
        for (String p : ordem) {
            String nome = visiveis.get(p);
            if (nome == null) continue;
            if (!comEscondidos && escondidos.contains(p)) continue;
            if (categoria != null && !categoria.equals(categoriaDe.get(p))) continue;
            if (!b.isEmpty() && !normalizar(nome).contains(b)) continue;
            r.add(p);
        }
        Comparator<String> c = Comparator.comparing(p -> favoritos.contains(p) ? 0 : 1);
        if (ordenacao == AZ) c = c.thenComparing(p -> normalizar(visiveis.get(p)));
        if (ordenacao == RECENTES) c = c.thenComparing(p -> -recentes.getOrDefault(p, 0L));
        r.sort(c); // ordenacao estavel: empates mantem a ordem manual
        return r;
    }

    static String normalizar(String s) {
        return java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT).trim();
    }
}
