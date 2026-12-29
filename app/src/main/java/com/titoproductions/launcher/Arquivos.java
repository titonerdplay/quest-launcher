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
            int ponto = limpo.lastIndexOf('.');
            String base = ponto > 0 ? limpo.substring(0, ponto) : limpo;
            String ext = ponto > 0 ? limpo.substring(ponto) : "";
            File destino = new File(pasta, limpo);
            for (int i = 1; destino.exists(); i++) destino = new File(pasta, base + " (" + i + ")" + ext);
            if (!parte.renameTo(destino)) throw new IOException("Não consegui salvar o arquivo.");
            return destino;
        } finally {
            parte.delete();
        }
    }
}
