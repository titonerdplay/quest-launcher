package com.titoproductions.launcher;

import android.content.Context;
import android.os.Build;
import android.sun.security.x509.*;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import java.security.cert.Certificate;
import java.security.cert.CertificateFactory;
import java.security.spec.PKCS8EncodedKeySpec;
import java.util.Date;
import java.util.Random;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbStream;
import io.github.muntashirakon.adb.android.AdbMdns;
import io.github.muntashirakon.adb.android.AndroidUtils;

/**
 * Cliente ADB embutido, sobre a biblioteca libadb-android (Apache-2.0).
 * A geracao de chave e certificado segue o exemplo oficial da biblioteca.
 * Todos os metodos bloqueiam: chamar fora da thread de interface.
 */
final class Adb extends AbsAdbConnectionManager {
    private static Adb instancia;
    private final Context contexto;
    private PrivateKey chave;
    private Certificate certificado;

    static synchronized Adb get(Context c) throws Exception {
        if (instancia == null) instancia = new Adb(c.getApplicationContext());
        return instancia;
    }

    private Adb(Context c) throws Exception {
        contexto = c;
        setApi(Build.VERSION.SDK_INT);
        setTimeout(10, TimeUnit.SECONDS);
        File fChave = new File(c.getFilesDir(), "adb.key");
        File fCert = new File(c.getFilesDir(), "adb.cert");
        if (fChave.exists() && fCert.exists()) {
            chave = KeyFactory.getInstance("RSA")
                    .generatePrivate(new PKCS8EncodedKeySpec(ler(fChave)));
            try (InputStream in = new FileInputStream(fCert)) {
                certificado = CertificateFactory.getInstance("X.509").generateCertificate(in);
            }
            return;
        }
        KeyPairGenerator g = KeyPairGenerator.getInstance("RSA");
        g.initialize(2048, new SecureRandom());
        KeyPair par = g.generateKeyPair();
        chave = par.getPrivate();
        String algoritmo = "SHA512withRSA";
        Date inicio = new Date();
        Date fim = new Date(System.currentTimeMillis() + 3650L * 86400000L);
        CertificateExtensions ext = new CertificateExtensions();
        ext.set("SubjectKeyIdentifier", new SubjectKeyIdentifierExtension(
                new KeyIdentifier(par.getPublic()).getIdentifier()));
        ext.set("PrivateKeyUsage", new PrivateKeyUsageExtension(inicio, fim));
        X500Name nome = new X500Name("CN=Meu Launcher");
        X509CertInfo info = new X509CertInfo();
        info.set("version", new CertificateVersion(2));
        info.set("serialNumber", new CertificateSerialNumber(new Random().nextInt() & Integer.MAX_VALUE));
        info.set("algorithmID", new CertificateAlgorithmId(AlgorithmId.get(algoritmo)));
        info.set("subject", new CertificateSubjectName(nome));
        info.set("key", new CertificateX509Key(par.getPublic()));
        info.set("validity", new CertificateValidity(inicio, fim));
        info.set("issuer", new CertificateIssuerName(nome));
        info.set("extensions", ext);
        X509CertImpl cert = new X509CertImpl(info);
        cert.sign(chave, algoritmo);
        certificado = cert;
        gravar(fChave, chave.getEncoded());
        gravar(fCert, cert.getEncoded());
    }

    @Override protected PrivateKey getPrivateKey() { return chave; }
    @Override protected Certificate getCertificate() { return certificado; }
    @Override protected String getDeviceName() { return "MeuLauncher"; }

    /** Procura a porta que o Quest anuncia enquanto a janela do codigo esta aberta. */
    int acharPortaPareamento(long ms) throws InterruptedException {
        AtomicInteger porta = new AtomicInteger(-1);
        CountDownLatch achou = new CountDownLatch(1);
        AdbMdns mdns = new AdbMdns(contexto, AdbMdns.SERVICE_TYPE_TLS_PAIRING, (host, p) -> {
            if (p > 0) { porta.set(p); achou.countDown(); }
        });
        mdns.start();
        try { achou.await(ms, TimeUnit.MILLISECONDS); } finally { mdns.stop(); }
        return porta.get();
    }

    void parear(int porta, String codigo) throws Exception {
        pair(AndroidUtils.getHostIpAddress(contexto), porta, codigo);
    }

    /** Tenta a depuracao sem fio e depois a porta 5555. */
    synchronized boolean garantirConexao() {
        if (isConnected()) return true;
        try { if (connectTls(contexto, 8000)) return true; }
        catch (Throwable e) { android.util.Log.w("Launcher", "TLS", e); }
        try {
            disconnect();
            if (connect("127.0.0.1", 5555)) return true;
        } catch (Throwable e) { android.util.Log.w("Launcher", "5555", e); }
        return isConnected();
    }

    /** Executa um comando e devolve a saida. */
    String shell(String comando) throws Exception {
        String fim = "__FIM__";
        StringBuilder s = new StringBuilder();
        try (AdbStream fluxo = openStream("shell:" + comando + "; echo " + fim);
             InputStream in = fluxo.openInputStream()) {
            byte[] b = new byte[4096];
            try {
                int n;
                while (s.indexOf(fim) < 0 && (n = in.read(b)) != -1)
                    s.append(new String(b, 0, n, StandardCharsets.UTF_8));
            } catch (IOException e) {
                if (s.indexOf(fim) < 0) throw e;
            }
        }
        int i = s.indexOf(fim);
        if (i < 0) throw new IOException("Resposta incompleta: " + s);
        return s.substring(0, i);
    }

    private static byte[] ler(File f) throws IOException {
        try (DataInputStream in = new DataInputStream(new FileInputStream(f))) {
            byte[] b = new byte[(int) f.length()];
            in.readFully(b);
            return b;
        }
    }

    private static void gravar(File f, byte[] b) throws IOException {
        try (OutputStream o = new FileOutputStream(f)) { o.write(b); }
    }
}
