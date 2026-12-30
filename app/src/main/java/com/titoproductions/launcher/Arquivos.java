package com.titoproductions.launcher;

import java.io.*;

/** Regras de acesso a arquivos pelo PC. Java puro, testado. */
final class Arquivos {
    /** Resolve um caminho relativo sem permitir sair da raiz. */
    static File dentro(File raiz, String relativo) throws IOException {
        File r = raiz.getCanonicalFile();
        File f = new File(r, relativo == null ? "" : relativo).getCanonicalFile();
        if (!f.equals(r) && !f.getPath().startsWith(r.getPath() + File.separator))
            throw new IOException("Caminho não permitido.");
        return f;
    }

    static File novaPasta(File pasta, String nome) throws IOException {
        File f = new File(pasta, nomeValido(nome));
        if (f.exists() || !f.mkdir()) throw new IOException("Não consegui criar (já existe?).");
        return f;
    }

    static File renomear(File f, String nome) throws IOException {
        File destino = new File(f.getParentFile(), nomeValido(nome));
        if (destino.exists() || !f.renameTo(destino)) throw new IOException("Não consegui renomear (já existe?).");
        return destino;
    }

    static void apagar(File raiz, File f) throws IOException {
        if (f.getCanonicalFile().equals(raiz.getCanonicalFile()))
            throw new IOException("Não dá para apagar a pasta principal.");
        // atalhos (links) sao removidos sem entrar neles
        File[] filhos = java.nio.file.Files.isSymbolicLink(f.toPath()) ? null : f.listFiles();
        if (filhos != null) for (File x : filhos) apagar(raiz, x);
        if (!f.delete() && f.exists()) throw new IOException("Não consegui apagar " + f.getName());
    }

    /** Copia ou move para dentro de uma pasta, sem sobrescrever nada. */
    static File transferir(File origem, File pasta, boolean mover) throws IOException {
        String de = origem.getCanonicalPath(), para = pasta.getCanonicalPath();
        if (para.equals(de) || para.startsWith(de + File.separator))
            throw new IOException("Não dá para colocar uma pasta dentro dela mesma.");
        if (!pasta.isDirectory()) throw new IOException("O destino não é uma pasta.");
        if (mover && para.equals(origem.getCanonicalFile().getParent())) return origem;
        File destino = livre(pasta, origem.getName());
        if (mover && origem.renameTo(destino)) return destino;
        copiar(origem, destino);
        if (mover) apagar(origem.getParentFile(), origem);
        return destino;
    }

    private static void copiar(File origem, File destino) throws IOException {
        if (origem.isDirectory()) {
            File[] filhos = origem.listFiles();
            if (filhos == null || !destino.mkdir()) throw new IOException("Não consegui copiar a pasta.");
            for (File x : filhos) copiar(x, new File(destino, x.getName()));
        } else java.nio.file.Files.copy(origem.toPath(), destino.toPath());
    }

    static File livre(File pasta, String nome) {
        int ponto = nome.lastIndexOf('.');
        String base = ponto > 0 ? nome.substring(0, ponto) : nome;
        String ext = ponto > 0 ? nome.substring(ponto) : "";
        File destino = new File(pasta, nome);
        for (int i = 1; destino.exists(); i++) destino = new File(pasta, base + " (" + i + ")" + ext);
        return destino;
    }

    static String nomeValido(String nome) throws IOException {
        String n = nome == null ? "" : nome.trim();
        if (n.isEmpty() || n.startsWith(".") || n.contains("/") || n.contains("\\"))
            throw new IOException("Nome inválido.");
        return n;
    }

    /** Texto entre aspas simples, seguro para o shell. */
    static String aspas(String s) {
        return "'" + s.replace("'", "'\\''") + "'";
    }

    /** Grava o envio sem nunca sobrescrever um arquivo existente nem deixar arquivo pela metade. */
    static File receber(File pasta, String nome, InputStream in, long tamanho) throws IOException {
        String limpo = new File(nome == null ? "" : nome.replace('\\', '/')).getName().trim();
        if (limpo.isEmpty() || limpo.startsWith(".")) throw new IOException("Nome de arquivo inválido.");
        if (!pasta.isDirectory() && !pasta.mkdirs()) throw new IOException("Não consegui criar a pasta.");
        File parte = File.createTempFile("envio", ".parte", pasta);
        try {
            long total = 0;
            try (OutputStream o = new FileOutputStream(parte)) {
                byte[] b = new byte[65536];
                int n;
                while ((n = in.read(b)) != -1) { o.write(b, 0, n); total += n; }
            }
            if (total != tamanho) throw new IOException("Envio incompleto.");
            File destino = livre(pasta, limpo);
            if (!parte.renameTo(destino)) throw new IOException("Não consegui salvar o arquivo.");
            return destino;
        } finally {
            parte.delete();
        }
    }
}
