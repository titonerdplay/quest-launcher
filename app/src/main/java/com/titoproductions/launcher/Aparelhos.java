package com.titoproductions.launcher;

import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.*;

/** Computadores autorizados. Guarda so o resumo (hash) da chave de cada um. Java puro. */
final class Aparelhos {
    static final class Aparelho {
        final String id, nome;
        final boolean lembrar;
        Aparelho(String id, String nome, boolean lembrar) { this.id = id; this.nome = nome; this.lembrar = lembrar; }
    }

    static final class Pedido {
        final String chave, nome, ip, codigo;
        final long quando = System.currentTimeMillis();
        private Pedido(String chave, String nome, String ip, String codigo) {
            this.chave = chave; this.nome = nome; this.ip = ip; this.codigo = codigo;
        }
    }

    private final Map<String, Aparelho> lista = new LinkedHashMap<>();
    private final Set<String> recusados = new HashSet<>();
    private final SecureRandom sorte = new SecureRandom();
    private Pedido pendente;

    /** Um pedido por vez; quem foi recusado nao pede de novo ate religar. */
    synchronized Pedido pedir(String nome, String ip) {
        if (recusados.contains(ip)) return null;
        if (pendente != null && System.currentTimeMillis() - pendente.quando < 60000) return null;
        byte[] b = new byte[24];
        sorte.nextBytes(b);
        String n = nome == null ? "" : nome.replaceAll("[^\\p{L}\\p{N} ._-]", "");
        if (n.isEmpty()) n = "Computador";
        if (n.length() > 40) n = n.substring(0, 40);
        pendente = new Pedido(Base64.getUrlEncoder().encodeToString(b), n, ip,
                String.format(Locale.ROOT, "%04d", sorte.nextInt(10000)));
        return pendente;
    }

    synchronized void responder(Pedido p, boolean permitir, boolean lembrar) {
        if (p != pendente) return;
        pendente = null;
        if (permitir) {
            String id = resumo(p.chave);
            lista.put(id, new Aparelho(id, p.nome + " (" + p.ip + ")", lembrar));
        } else recusados.add(p.ip);
    }

    synchronized String situacao(String chave) {
        if (autorizado(chave)) return "ok";
        return pendente != null && pendente.chave.equals(chave) ? "aguardando" : "negado";
    }

    synchronized boolean autorizado(String chave) {
        return chave != null && lista.containsKey(resumo(chave));
    }

    synchronized List<Aparelho> todos() { return new ArrayList<>(lista.values()); }
    synchronized void remover(String id) { lista.remove(id); }
    synchronized void restaurar(String id, String nome) { lista.put(id, new Aparelho(id, nome, true)); }

    static String resumo(String s) {
        try {
            return Base64.getEncoder().encodeToString(
                    MessageDigest.getInstance("SHA-256").digest(s.getBytes("UTF-8")));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
