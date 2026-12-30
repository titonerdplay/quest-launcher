package com.titoproductions.launcher;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.concurrent.*;

/** Servidor HTTP minimo para a rede local. Java puro para poder ser testado no computador. */
final class ServidorPc {
    static final class Resposta {
        final int codigo;
        final String tipo;
        final InputStream corpo;
        final long tamanho;
        String baixarComo;
        /** Quando presente, o navegador pode pedir pedacos (necessario para avancar videos). */
        File arquivo;

        static Resposta arquivo(File f, String tipo) throws IOException {
            Resposta r = new Resposta(200, tipo, new FileInputStream(f), f.length());
            r.arquivo = f;
            return r;
        }

        Resposta(int codigo, String tipo, InputStream corpo, long tamanho) {
            this.codigo = codigo; this.tipo = tipo; this.corpo = corpo; this.tamanho = tamanho;
        }
        static Resposta bytes(int codigo, String tipo, byte[] b) {
            return new Resposta(codigo, tipo, new ByteArrayInputStream(b), b.length);
        }
        static Resposta texto(int codigo, String t) {
            return bytes(codigo, "text/plain; charset=utf-8", t.getBytes(StandardCharsets.UTF_8));
        }
        static Resposta json(String j) {
            return bytes(200, "application/json; charset=utf-8", j.getBytes(StandardCharsets.UTF_8));
        }
    }

    interface Tratador {
        Resposta tratar(String metodo, String caminho, Map<String, String> q,
                        InputStream corpo, long tamanho) throws Exception;
    }

    interface Aviso { void novoPedido(Aparelhos.Pedido p); }

    private final Aparelhos aparelhos;
    private final byte[] pagina;
    private final Tratador tratador;
    private final Aviso aviso;
    private ServerSocket servidor;
    private DatagramSocket anuncio;
    private ExecutorService fios;

    ServidorPc(Aparelhos aparelhos, byte[] pagina, Tratador tratador, Aviso aviso) {
        this.aparelhos = aparelhos; this.pagina = pagina; this.tratador = tratador; this.aviso = aviso;
    }

    /** Responde ao programa do PC que procura o Quest na rede. */
    void anunciar(int porta) {
        try {
            DatagramSocket d = new DatagramSocket(porta);
            anuncio = d;
            new Thread(() -> {
                byte[] b = new byte[64];
                while (!d.isClosed()) {
                    try {
                        DatagramPacket p = new DatagramPacket(b, b.length);
                        d.receive(p);
                        if (new String(p.getData(), 0, p.getLength(), StandardCharsets.US_ASCII)
                                .equals("MEULAUNCHER?")) {
                            byte[] r = "MEULAUNCHER!".getBytes(StandardCharsets.US_ASCII);
                            d.send(new DatagramPacket(r, r.length, p.getSocketAddress()));
                        }
                    } catch (IOException e) {
                        break;
                    }
                }
            }).start();
        } catch (SocketException semAnuncio) {
            // a busca automatica fica indisponivel; o endereco digitado continua funcionando
        }
    }

    void ligar(int porta) throws IOException {
        servidor = new ServerSocket();
        servidor.setReuseAddress(true);
        servidor.bind(new InetSocketAddress(porta));
        fios = Executors.newFixedThreadPool(16);
        ServerSocket s = servidor;
        ExecutorService f = fios;
        new Thread(() -> {
            while (!s.isClosed()) {
                try {
                    Socket c = s.accept();
                    f.execute(() -> atender(c));
                } catch (IOException | RejectedExecutionException e) {
                    break;
                }
            }
        }).start();
    }

    void desligar() {
        try { if (servidor != null) servidor.close(); } catch (IOException ignorado) {}
        if (fios != null) fios.shutdownNow();
        if (anuncio != null) anuncio.close();
    }

    /** So aceita ser chamado por numero de IP ou localhost (barra o "DNS rebinding"). */
    static boolean hostAceito(String host) {
        return host != null && host.matches("(localhost|\\d{1,3}(\\.\\d{1,3}){3})(:\\d{1,5})?");
    }

    private void atender(Socket c) {
        try (Socket s = c) {
            s.setSoTimeout(30000);
            InputStream in = new BufferedInputStream(s.getInputStream());
            String primeira = linha(in);
            if (primeira == null) return;
            String[] partes = primeira.split(" ");
            if (partes.length < 2) return;
            long tamanho = 0;
            String chave = null, host = null, faixa = null, h;
            int n = 0;
            while ((h = linha(in)) != null && !h.isEmpty()) {
                if (++n > 100) return;
                int i = h.indexOf(':');
                if (i < 0) continue;
                String k = h.substring(0, i).trim().toLowerCase(Locale.ROOT), v = h.substring(i + 1).trim();
                if (k.equals("content-length")) tamanho = Math.max(0, Long.parseLong(v));
                if (k.equals("x-chave")) chave = v;
                if (k.equals("range")) faixa = v;
                if (k.equals("host")) host = v;
            }
            String alvo = partes[1];
            int i = alvo.indexOf('?');
            String caminho = i < 0 ? alvo : alvo.substring(0, i);
            Map<String, String> q = new HashMap<>();
            if (i >= 0) for (String par : alvo.substring(i + 1).split("&")) {
                int e = par.indexOf('=');
                if (e > 0) q.put(URLDecoder.decode(par.substring(0, e), "UTF-8"),
                        URLDecoder.decode(par.substring(e + 1), "UTF-8"));
            }
            if (chave == null) chave = q.get("chave");
            Resposta r;
            Limitado lido = null;
            if (!hostAceito(host)) {
                r = Resposta.texto(403, "Endereço não aceito.");
            } else if (caminho.equals("/")) {
                r = Resposta.bytes(200, "text/html; charset=utf-8", pagina);
            } else if (caminho.equals("/api/pedir") && partes[0].equals("POST")) {
                Aparelhos.Pedido p = aparelhos.pedir(q.get("nome"), s.getInetAddress().getHostAddress());
                if (p == null) r = Resposta.texto(429, "O Quest não está aceitando um novo pedido agora.");
                else {
                    aviso.novoPedido(p);
                    r = Resposta.texto(200, p.codigo + " " + p.chave);
                }
            } else if (caminho.equals("/api/situacao")) {
                r = Resposta.texto(200, aparelhos.situacao(chave));
            } else if (!aparelhos.autorizado(chave)) {
                r = Resposta.texto(403, "Este computador não está autorizado.");
            } else {
                try {
                    r = tratador.tratar(partes[0], caminho, q, lido = new Limitado(in, tamanho), tamanho);
                } catch (Exception e) {
                    r = Resposta.texto(500, "Erro: " + e.getMessage());
                }
            }
            // um erro antes de ler o envio travava o navegador em 0%: descarta o corpo primeiro
            if (r.codigo >= 400 && tamanho > 0) {
                InputStream resto = new Limitado(in, tamanho - (lido == null ? 0 : lido.total));
                byte[] lixo = new byte[65536];
                while (resto.read(lixo) != -1) { }
            }
            responder(s.getOutputStream(), r, faixa);
        } catch (Exception ignorado) {
            // conexao interrompida pelo navegador
        }
    }

    /** Devolve {inicio, fim} de um cabecalho Range simples, ou null para mandar o arquivo inteiro. */
    static long[] faixa(String cabecalho, long total) {
        if (cabecalho == null) return null;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("bytes=(\\d{0,18})-(\\d{0,18})")
                .matcher(cabecalho);
        if (!m.matches() || (m.group(1).isEmpty() && m.group(2).isEmpty())) return null;
        long ini, fim = total - 1;
        if (m.group(1).isEmpty()) ini = Math.max(0, total - Long.parseLong(m.group(2)));
        else {
            ini = Long.parseLong(m.group(1));
            if (!m.group(2).isEmpty()) fim = Math.min(fim, Long.parseLong(m.group(2)));
        }
        return ini <= fim ? new long[]{ini, fim} : null;
    }

    private static void responder(OutputStream out, Resposta r, String cabecalho) throws IOException {
        long[] parte = r.arquivo == null ? null : faixa(cabecalho, r.tamanho);
        long enviar = parte == null ? r.tamanho : parte[1] - parte[0] + 1;
        StringBuilder c = new StringBuilder("HTTP/1.1 " + (parte == null ? r.codigo : 206) + " X\r\n")
                .append("Content-Type: ").append(r.tipo).append("\r\n")
                .append("Content-Length: ").append(enviar).append("\r\n")
                .append("Cache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\n")
                .append("Connection: close\r\n");
        if (r.arquivo != null) c.append("Accept-Ranges: bytes\r\n");
        if (parte != null) c.append("Content-Range: bytes ").append(parte[0]).append('-').append(parte[1])
                .append('/').append(r.tamanho).append("\r\n");
        if (r.baixarComo != null) c.append("Content-Disposition: attachment; filename*=UTF-8''")
                .append(URLEncoder.encode(r.baixarComo, "UTF-8").replace("+", "%20")).append("\r\n");
        try (InputStream corpo = r.corpo) {
            out.write(c.append("\r\n").toString().getBytes(StandardCharsets.US_ASCII));
            for (long pular = parte == null ? 0 : parte[0]; pular > 0; ) {
                long n = corpo.skip(pular);
                if (n <= 0) throw new IOException("não consegui avançar no arquivo");
                pular -= n;
            }
            byte[] b = new byte[65536];
            int n;
            while (enviar > 0 && (n = corpo.read(b, 0, (int) Math.min(b.length, enviar))) != -1) {
                out.write(b, 0, n);
                enviar -= n;
            }
        }
        out.flush();
    }

    private static String linha(InputStream in) throws IOException {
        ByteArrayOutputStream b = new ByteArrayOutputStream();
        int c;
        while ((c = in.read()) != -1 && c != '\n') {
            if (b.size() > 8192) throw new IOException("linha longa demais");
            if (c != '\r') b.write(c);
        }
        return c == -1 && b.size() == 0 ? null : new String(b.toByteArray(), StandardCharsets.UTF_8);
    }

    /** Le no maximo o tamanho anunciado do corpo. */
    private static final class Limitado extends FilterInputStream {
        private long resta;
        long total = 0;
        Limitado(InputStream in, long n) { super(in); resta = n; }
        @Override public int read() throws IOException {
            if (resta <= 0) return -1;
            int c = super.read();
            if (c >= 0) { resta--; total++; }
            return c;
        }
        @Override public int read(byte[] b, int o, int l) throws IOException {
            if (resta <= 0) return -1;
            int n = super.read(b, o, (int) Math.min(l, resta));
            if (n > 0) { resta -= n; total += n; }
            return n;
        }
    }
}
