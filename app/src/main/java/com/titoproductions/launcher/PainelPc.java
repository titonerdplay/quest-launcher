package com.titoproductions.launcher;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.drawable.Drawable;
import android.os.Environment;

import org.json.*;

import java.io.*;
import java.util.*;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

/** As acoes que o navegador do PC pode pedir. */
final class PainelPc implements ServidorPc.Tratador {
    private final Nucleo n;

    PainelPc(Nucleo n) { this.n = n; }

    /** A organizacao so e tocada na thread principal. */
    private <T> T naTela(java.util.concurrent.Callable<T> c) throws Exception {
        FutureTask<T> t = new FutureTask<>(c);
        n.principal.post(t);
        return t.get(10, TimeUnit.SECONDS);
    }

    private static ServidorPc.Resposta ok(String t) { return ServidorPc.Resposta.texto(200, t); }

    public ServidorPc.Resposta tratar(String metodo, String caminho, Map<String, String> q,
                                      InputStream corpo, long tamanho) throws Exception {
        boolean post = metodo.equals("POST");
        String p = q.get("p");
        if (caminho.equals("/api/versao")) return ok(String.valueOf(n.versao));
        if (caminho.equals("/api/estado")) return ServidorPc.Resposta.json(naTela(this::estado));
        if (caminho.equals("/api/icone") && !post) return icone(p);
        if (caminho.equals("/api/arquivo/baixar") && !post) return arquivos(false, caminho, q, corpo, tamanho);
        if (!post && (caminho.equals("/api/arquivo/listar") || caminho.equals("/api/arquivo/ver")
                || caminho.equals("/api/arquivo/miniatura"))) return arquivos(false, caminho, q, corpo, tamanho);
        if (!post) return ServidorPc.Resposta.texto(404, "Não existe.");
        switch (caminho) {
            case "/api/icone":
            case "/api/icone/remover":
                if (!naTela(() -> n.nomes.containsKey(p))) return ServidorPc.Resposta.texto(404, "App não encontrado.");
                if (caminho.endsWith("remover")) Icones.arquivo(n.app, p).delete();
                else {
                    if (tamanho > 8 * 1024 * 1024) return ServidorPc.Resposta.texto(413, "Imagem grande demais (máx. 8 MB).");
                    ByteArrayOutputStream b = new ByteArrayOutputStream();
                    byte[] pedaco = new byte[65536];
                    int lidos;
                    while ((lidos = corpo.read(pedaco)) != -1) b.write(pedaco, 0, lidos);
                    Icones.salvar(n.app, p, b.toByteArray());
                }
                naTela(() -> { n.versao++; n.carregarApps(); return null; });
                return ok("ok");
            case "/api/app":
                naTela(() -> { n.alterarApp(p, q); return null; });
                return ok("ok");
            case "/api/mover":
                naTela(() -> {
                    n.org.mover(p, q.get("destino"));
                    n.org.ordenacao = Organizacao.MANUAL;
                    n.salvar();
                    return null;
                });
                return ok("ok");
            case "/api/ordem":
                naTela(() -> { n.org.ordenacao = (n.org.ordenacao + 1) % 3; n.salvar(); return null; });
                return ok("ok");
            case "/api/categoria":
                naTela(() -> {
                    String nome = q.getOrDefault("nome", "").trim(), antiga = q.get("antiga");
                    if (antiga == null) n.org.criarCategoria(nome);
                    else if (nome.isEmpty()) n.org.apagarCategoria(antiga);
                    else n.org.renomearCategoria(antiga, nome);
                    n.salvar();
                    return null;
                });
                return ok("ok");
            case "/api/abrir":
                return ok(n.abrirPeloPc(p, () -> naTela(() -> n.intencoes.get(p))));
            case "/api/fechar":
                return ok(n.fechar(p));
            case "/api/apk/enviar": {
                // pasta do proprio app: nao precisa da permissao de arquivos
                File apk = Arquivos.receber(pastaApks(), q.get("nome"), contado(q.get("nome"), corpo, tamanho), tamanho);
                n.status("Recebido: " + apk.getName());
                return ok(apk.getName());
            }
            case "/api/apk/instalar": {
                File apk = Arquivos.dentro(pastaApks(), q.get("nome"));
                n.status("Instalando " + apk.getName() + "…");
                try {
                    String r = instalar(apk);
                    n.status(r);
                    return ok(r);
                } catch (Exception e) {
                    n.status("Não instalou " + apk.getName());
                    throw e;
                }
            }
            default:
                return arquivos(true, caminho, q, corpo, tamanho);
        }
    }

    private File pastaApks() throws IOException {
        File f = n.app.getExternalFilesDir("apks");
        if (f == null) throw new IOException("Armazenamento indisponível.");
        return f;
    }

    private String instalar(File apk) throws Exception {
        if (!Adb.get(n.app).garantirConexao() && !naTela(() -> n.tela != null))
            throw new IOException("O Quest precisa mostrar a confirmação: abra o launcher nele e tente de novo.");
        return Instalador.instalar(n.app, apk);
    }

    /** Mostra o andamento do envio no Quest enquanto o arquivo chega. */
    private InputStream contado(String nome, InputStream in, long tamanho) {
        return new FilterInputStream(in) {
            private long total;
            private int anterior = -1;
            @Override public int read(byte[] b, int o, int l) throws IOException {
                int lidos = super.read(b, o, l);
                if (lidos > 0) total += lidos;
                int pct = tamanho > 0 ? (int) (total * 100 / tamanho) : 100;
                if (pct / 5 != anterior) {
                    anterior = pct / 5;
                    n.status(pct < 100 ? "Recebendo " + nome + ": " + pct + "%" : "Recebido: " + nome);
                }
                return lidos;
            }
        };
    }

    private String estado() throws JSONException {
        Organizacao o = n.org;
        JSONArray apps = new JSONArray();
        for (String p : o.listar(n.visiveis(), null, "", true)) {
            apps.put(new JSONObject().put("p", p).put("nome", n.nomes.get(p))
                    .put("categoria", o.categoriaDe.getOrDefault(p, ""))
                    .put("favorito", o.favoritos.contains(p))
                    .put("novo", o.novos.contains(p))
                    .put("escondido", o.escondidos.contains(p)));
        }
        return new JSONObject().put("apps", apps).put("categorias", new JSONArray(o.categorias))
                .put("ordem", o.ordenacao).put("versao", n.versao)
                .put("arquivos", Environment.isExternalStorageManager()).toString();
    }

    private ServidorPc.Resposta icone(String p) throws Exception {
        Drawable d = naTela(() -> n.icones.get(p));
        if (d == null) return ServidorPc.Resposta.texto(404, "Sem ícone.");
        byte[] png = naTela(() -> {
            Bitmap b = Bitmap.createBitmap(128, 128, Bitmap.Config.ARGB_8888);
            android.graphics.Rect antes = d.copyBounds();
            d.setBounds(0, 0, 128, 128);
            d.draw(new Canvas(b));
            d.setBounds(antes);
            ByteArrayOutputStream s = new ByteArrayOutputStream();
            b.compress(Bitmap.CompressFormat.PNG, 100, s);
            return s.toByteArray();
        });
        return ServidorPc.Resposta.bytes(200, "image/png", png);
    }

    private ServidorPc.Resposta arquivos(boolean post, String caminho, Map<String, String> q,
                                         InputStream corpo, long tamanho) throws Exception {
        if (!Environment.isExternalStorageManager()) {
            if (!ArquivosActivity.liberarPeloAdb(n.app) || !Environment.isExternalStorageManager())
                return ServidorPc.Resposta.texto(403,
                        "Falta permitir o acesso aos arquivos. Ligue o cabo e use Liberar permissões no programa do PC.");
        }
        File raiz = Environment.getExternalStorageDirectory();
        if (post && caminho.equals("/api/arquivo/enviar")) {
            File f = Arquivos.receber(Arquivos.dentro(raiz, q.getOrDefault("dir", "Download")),
                    q.get("nome"), contado(q.get("nome"), corpo, tamanho), tamanho);
            return ServidorPc.Resposta.texto(200, f.getName());
        }
        File f = Arquivos.dentro(raiz, q.get("c"));
        if (post) {
            switch (caminho) {
                case "/api/arquivo/pasta": Arquivos.novaPasta(f, q.get("nome")); break;
                case "/api/arquivo/renomear": Arquivos.renomear(f, q.get("nome")); break;
                case "/api/arquivo/apagar": Arquivos.apagar(raiz, f); break;
                case "/api/arquivo/transferir":
                    Arquivos.transferir(f, Arquivos.dentro(raiz, q.get("para")), "1".equals(q.get("mover")));
                    break;
                case "/api/arquivo/instalar":
                    return ServidorPc.Resposta.texto(200, instalar(f));
                default: return ServidorPc.Resposta.texto(404, "Não existe.");
            }
            return ServidorPc.Resposta.texto(200, "ok");
        }
        if (caminho.equals("/api/arquivo/baixar") && f.isFile()) {
            ServidorPc.Resposta r = new ServidorPc.Resposta(200, "application/octet-stream",
                    new FileInputStream(f), f.length());
            r.baixarComo = f.getName();
            return r;
        }
        if (caminho.equals("/api/arquivo/ver") && f.isFile() && Miniaturas.ehMidia(f.getName()))
            return ServidorPc.Resposta.arquivo(f, Provedor.tipo(f.getName()));
        if (caminho.equals("/api/arquivo/miniatura") && f.isFile()) {
            File m = Miniaturas.obter(n.app, f);
            return m == null ? ServidorPc.Resposta.texto(404, "Sem miniatura.")
                    : ServidorPc.Resposta.arquivo(m, "image/jpeg");
        }
        if (caminho.equals("/api/arquivo/listar") && f.isDirectory()) {
            File[] filhos = f.listFiles();
            if (filhos == null) return ServidorPc.Resposta.texto(403, "O Quest não deixa abrir essa pasta.");
            Arrays.sort(filhos, Comparator.<File, Boolean>comparing(File::isFile)
                    .thenComparing(x -> x.getName().toLowerCase(Locale.ROOT)));
            JSONArray a = new JSONArray();
            for (File x : filhos) if (!x.getName().startsWith("."))
                a.put(new JSONObject().put("nome", x.getName())
                        .put("pasta", x.isDirectory()).put("tamanho", x.length())
                        .put("data", x.lastModified()));
            return ServidorPc.Resposta.json(new JSONObject().put("itens", a)
                    .put("livre", raiz.getUsableSpace()).toString());
        }
        return ServidorPc.Resposta.texto(404, "Não encontrado.");
    }
}
