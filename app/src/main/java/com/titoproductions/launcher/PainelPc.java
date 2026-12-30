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
    private final MainActivity tela;

    PainelPc(MainActivity tela) { this.tela = tela; }

    /** A organizacao so e tocada na thread de interface. */
    private <T> T naTela(java.util.concurrent.Callable<T> c) throws Exception {
        FutureTask<T> t = new FutureTask<>(c);
        tela.runOnUiThread(t);
        return t.get(10, TimeUnit.SECONDS);
    }

    public ServidorPc.Resposta tratar(String metodo, String caminho, Map<String, String> q,
                                      InputStream corpo, long tamanho) throws Exception {
        boolean post = metodo.equals("POST");
        String p = q.get("p");
        if (caminho.equals("/api/estado")) return ServidorPc.Resposta.json(naTela(this::estado));
        if (caminho.equals("/api/icone") && !post) return icone(p);
        if (caminho.equals("/api/icone") && post) {
            if (!naTela(() -> tela.nomes.containsKey(p))) return ServidorPc.Resposta.texto(404, "App não encontrado.");
            if (tamanho > 8 * 1024 * 1024) return ServidorPc.Resposta.texto(413, "Imagem grande demais (máx. 8 MB).");
            ByteArrayOutputStream b = new ByteArrayOutputStream();
            byte[] pedaco = new byte[65536];
            int n;
            while ((n = corpo.read(pedaco)) != -1) b.write(pedaco, 0, n);
            Icones.salvar(tela, p, b.toByteArray());
            return recarregar();
        }
        if (caminho.equals("/api/icone/remover") && post) {
            if (!naTela(() -> tela.nomes.containsKey(p))) return ServidorPc.Resposta.texto(404, "App não encontrado.");
            Icones.arquivo(tela, p).delete();
            return recarregar();
        }
        if (caminho.equals("/api/app") && post) {
            naTela(() -> { tela.alterarApp(p, q); return null; });
            return ServidorPc.Resposta.texto(200, "ok");
        }
        if (caminho.equals("/api/mover") && post) {
            naTela(() -> { tela.moverPeloPc(p, q.get("destino")); return null; });
            return ServidorPc.Resposta.texto(200, "ok");
        }
        if (caminho.equals("/api/abrir") && post) {
            naTela(() -> { tela.abrirPeloPc(p); return null; });
            return ServidorPc.Resposta.texto(200, "Pedido de abrir enviado ao Quest.");
        }
        if (caminho.equals("/api/fechar") && post)
            return ServidorPc.Resposta.texto(200, tela.fecharPeloPc(p));
        if (caminho.equals("/api/categoria") && post) {
            naTela(() -> { tela.criarCategoriaPeloPc(q.getOrDefault("nome", "").trim()); return null; });
            return ServidorPc.Resposta.texto(200, "ok");
        }
        if (caminho.startsWith("/api/arquivo")) return arquivos(post, caminho, q, corpo, tamanho);
        return ServidorPc.Resposta.texto(404, "Não existe.");
    }

    private ServidorPc.Resposta recarregar() throws Exception {
        naTela(() -> { tela.carregarApps(); return null; });
        return ServidorPc.Resposta.texto(200, "ok");
    }

    private String estado() throws JSONException {
        Organizacao o = tela.org;
        JSONArray apps = new JSONArray();
        for (String p : o.listar(tela.visiveis(), null, "", true)) {
            apps.put(new JSONObject().put("p", p).put("nome", tela.nomes.get(p))
                    .put("categoria", o.categoriaDe.getOrDefault(p, ""))
                    .put("favorito", o.favoritos.contains(p))
                    .put("escondido", o.escondidos.contains(p)));
        }
        return new JSONObject().put("apps", apps).put("categorias", new JSONArray(o.categorias))
                .put("arquivos", Environment.isExternalStorageManager()).toString();
    }

    private ServidorPc.Resposta icone(String p) throws Exception {
        Drawable d = naTela(() -> tela.icones.get(p));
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
            if (!ArquivosActivity.liberarPeloAdb(tela) || !Environment.isExternalStorageManager())
                return ServidorPc.Resposta.texto(403,
                        "Falta permitir o acesso: no Quest, toque em Arquivos e em Permitir.");
        }
        File raiz = Environment.getExternalStorageDirectory();
        if (post && caminho.equals("/api/arquivo/enviar")) {
            File f = Arquivos.receber(Arquivos.dentro(raiz, q.getOrDefault("dir", "Download")),
                    q.get("nome"), corpo, tamanho);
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
                    return ServidorPc.Resposta.texto(200, Instalador.instalar(tela, f));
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
        if (caminho.equals("/api/arquivo/listar") && f.isDirectory()) {
            File[] filhos = f.listFiles();
            if (filhos == null) return ServidorPc.Resposta.texto(403, "O Quest não deixa abrir essa pasta.");
            Arrays.sort(filhos, Comparator.<File, Boolean>comparing(File::isFile)
                    .thenComparing(x -> x.getName().toLowerCase(Locale.ROOT)));
            JSONArray a = new JSONArray();
            for (File x : filhos) if (!x.getName().startsWith("."))
                a.put(new JSONObject().put("nome", x.getName())
                        .put("pasta", x.isDirectory()).put("tamanho", x.length()));
            return ServidorPc.Resposta.json(new JSONObject().put("itens", a)
                    .put("livre", raiz.getUsableSpace()).toString());
        }
        return ServidorPc.Resposta.texto(404, "Não encontrado.");
    }
}
