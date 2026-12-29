package com.titoproductions.launcher;

import java.util.Set;
import java.util.regex.Pattern;

/** Regras de quem pode ser fechado. Java puro, testado. */
final class Protegidos {
    /** Apps de sistema que aparecem por padrao e podem ser fechados. */
    static final Set<String> SISTEMA_UTIL = Set.of("com.oculus.browser", "com.oculus.tv");
    private static final Pattern PACOTE = Pattern.compile("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+");

    static boolean podeFechar(String pacote, boolean sistema, String proprio) {
        if (!PACOTE.matcher(pacote).matches()) return false; // impede injecao no shell
        if (pacote.equals(proprio)) return false;
        if (pacote.startsWith("com.android.") || pacote.startsWith("com.oculus.os.")
                || pacote.equals("com.oculus.vrshell") || pacote.equals("com.oculus.systemux")) return false;
        return !sistema || SISTEMA_UTIL.contains(pacote);
    }
}
