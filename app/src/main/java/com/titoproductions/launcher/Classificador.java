package com.titoproductions.launcher;

/** Sugere Jogos ou Entretenimento. E um palpite: o usuario pode trocar. */
final class Classificador {
    static final String JOGOS = "Jogos", ENTRETENIMENTO = "Entretenimento";
    private static final String[] ENTRETEM = {"whatsapp", "youtube", "netflix", "spotify", "discord",
            "instagram", "facebook", "twitch", "primevideo", "amazon.avod", "disney", "globo",
            "crunchyroll", "plex", "vlc", "skybox", "deovr", "telegram", "tiktok", "bigscreen",
            "com.oculus.browser", "com.oculus.tv"};

    /**
     * @param jogoDeclarado o app se declara como jogo
     * @param midia         o app se declara como video, audio, social ou imagem
     * @param vr            o app declara ser de realidade virtual
     */
    static String sugerir(String pacote, boolean jogoDeclarado, boolean midia, boolean vr) {
        String p = pacote.toLowerCase(java.util.Locale.ROOT);
        for (String s : ENTRETEM) if (p.contains(s)) return ENTRETENIMENTO;
        if (jogoDeclarado) return JOGOS;
        if (midia) return ENTRETENIMENTO;
        return vr ? JOGOS : null;
    }
}
