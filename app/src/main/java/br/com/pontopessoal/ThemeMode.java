package br.com.pontopessoal;

/** Modo de aparência do aplicativo (Seguir sistema, Claro Papel ou Escuro Petróleo). */
final class ThemeMode {
    static final String PREF_KEY = "theme_mode";
    static final String SYSTEM = "system";
    static final String LIGHT = "light";
    static final String DARK = "dark";

    static final String[] ALL = {SYSTEM, LIGHT, DARK};

    private ThemeMode() {}

    static String normalize(String raw) {
        if (LIGHT.equals(raw)) return LIGHT;
        if (DARK.equals(raw)) return DARK;
        return SYSTEM;
    }

    static boolean resolveDark(String mode, boolean systemDark) {
        String normalized = normalize(mode);
        if (DARK.equals(normalized)) return true;
        if (LIGHT.equals(normalized)) return false;
        return systemDark;
    }

    static String label(String mode) {
        String normalized = normalize(mode);
        if (LIGHT.equals(normalized)) return "Claro (Papel LCS Cloud)";
        if (DARK.equals(normalized)) return "Escuro (Petróleo)";
        return "Seguir sistema";
    }

    static String shortLabel(String mode) {
        String normalized = normalize(mode);
        if (LIGHT.equals(normalized)) return "Claro (Papel)";
        if (DARK.equals(normalized)) return "Escuro (Petróleo)";
        return "Automático (sistema)";
    }
}
