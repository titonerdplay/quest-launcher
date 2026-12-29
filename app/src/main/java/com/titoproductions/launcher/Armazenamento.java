package com.titoproductions.launcher;

import android.content.Context;
import android.util.AtomicFile;
import android.util.Log;

import org.json.*;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.*;

final class Armazenamento {
    private final AtomicFile arquivo;
    /** Se a leitura falhar, nao gravamos por cima do que existe. */
    private boolean bloqueado = false;

    Armazenamento(Context c) {
        arquivo = new AtomicFile(new File(c.getFilesDir(), "organizacao.json"));
    }

    boolean falhou() { return bloqueado; }

    Organizacao carregar() {
        Organizacao o = new Organizacao();
        if (!arquivo.getBaseFile().exists() && !new File(arquivo.getBaseFile() + ".bak").exists()) {
            o.criarCategoria("Jogos");
            o.criarCategoria("Entretenimento");
            return o;
        }
        try {
            JSONObject j = new JSONObject(new String(arquivo.readFully(), StandardCharsets.UTF_8));
            lista(j.optJSONArray("ordem"), o.ordem);
            lista(j.optJSONArray("favoritos"), o.favoritos);
            lista(j.optJSONArray("escondidos"), o.escondidos);
            lista(j.optJSONArray("novos"), o.novos);
            lista(j.optJSONArray("categorias"), o.categorias);
            lista(j.optJSONArray("avaliados"), o.avaliados);
            textos(j.optJSONObject("nomes"), o.nomes);
            textos(j.optJSONObject("categoriaDe"), o.categoriaDe);
            JSONObject r = j.optJSONObject("recentes");
            if (r != null) for (Iterator<String> i = r.keys(); i.hasNext(); ) {
                String k = i.next();
                o.recentes.put(k, r.getLong(k));
            }
            o.ordenacao = j.optInt("ordenacao", Organizacao.MANUAL);
            o.mostrarSistema = j.optBoolean("mostrarSistema", false);
        } catch (IOException | JSONException e) {
            Log.e("Launcher", "Falha ao ler a organizacao", e);
            bloqueado = true;
        }
        return o;
    }

    void salvar(Organizacao o) {
        if (bloqueado) return;
        FileOutputStream saida = null;
        try {
            JSONObject j = new JSONObject();
            j.put("ordem", new JSONArray(o.ordem));
            j.put("favoritos", new JSONArray(o.favoritos));
            j.put("escondidos", new JSONArray(o.escondidos));
            j.put("novos", new JSONArray(o.novos));
            j.put("categorias", new JSONArray(o.categorias));
            j.put("nomes", new JSONObject(o.nomes));
            j.put("categoriaDe", new JSONObject(o.categoriaDe));
            j.put("recentes", new JSONObject(o.recentes));
            j.put("avaliados", new JSONArray(o.avaliados));
            j.put("ordenacao", o.ordenacao);
            j.put("mostrarSistema", o.mostrarSistema);
            saida = arquivo.startWrite();
            saida.write(j.toString().getBytes(StandardCharsets.UTF_8));
            arquivo.finishWrite(saida);
        } catch (IOException | JSONException e) {
            Log.e("Launcher", "Falha ao salvar", e);
            if (saida != null) arquivo.failWrite(saida);
        }
    }

    private static void lista(JSONArray a, Collection<String> destino) throws JSONException {
        if (a != null) for (int i = 0; i < a.length(); i++) destino.add(a.getString(i));
    }

    private static void textos(JSONObject o, Map<String, String> destino) throws JSONException {
        if (o != null) for (Iterator<String> i = o.keys(); i.hasNext(); ) {
            String k = i.next();
            destino.put(k, o.getString(k));
        }
    }
}
