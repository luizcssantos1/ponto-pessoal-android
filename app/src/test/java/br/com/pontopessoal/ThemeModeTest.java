package br.com.pontopessoal;

import org.junit.Test;
import static org.junit.Assert.*;

public class ThemeModeTest {

    @Test
    public void normalizeDefaultsToSystem() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.normalize(null));
        assertEquals(ThemeMode.SYSTEM, ThemeMode.normalize(""));
        assertEquals(ThemeMode.SYSTEM, ThemeMode.normalize("invalid"));
        assertEquals(ThemeMode.SYSTEM, ThemeMode.normalize("system"));
        assertEquals(ThemeMode.LIGHT, ThemeMode.normalize("light"));
        assertEquals(ThemeMode.DARK, ThemeMode.normalize("dark"));
    }

    @Test
    public void resolveDarkRespectsSelectionAndSystem() {
        assertTrue(ThemeMode.resolveDark(ThemeMode.SYSTEM, true));
        assertFalse(ThemeMode.resolveDark(ThemeMode.SYSTEM, false));
        assertFalse(ThemeMode.resolveDark(ThemeMode.LIGHT, true));
        assertFalse(ThemeMode.resolveDark(ThemeMode.LIGHT, false));
        assertTrue(ThemeMode.resolveDark(ThemeMode.DARK, false));
        assertTrue(ThemeMode.resolveDark(ThemeMode.DARK, true));
    }

    @Test
    public void labelsAndBackupIsolation() {
        assertEquals("Seguir sistema", ThemeMode.label(ThemeMode.SYSTEM));
        assertEquals("Claro (Papel LCS Cloud)", ThemeMode.label(ThemeMode.LIGHT));
        assertEquals("Escuro (Petróleo)", ThemeMode.label(ThemeMode.DARK));
        assertEquals("Automático (sistema)", ThemeMode.shortLabel(ThemeMode.SYSTEM));
        assertEquals("Claro (Papel)", ThemeMode.shortLabel(ThemeMode.LIGHT));
        assertEquals("Escuro (Petróleo)", ThemeMode.shortLabel(ThemeMode.DARK));
        assertFalse(BackupCodec.managed(ThemeMode.PREF_KEY));
    }
}
