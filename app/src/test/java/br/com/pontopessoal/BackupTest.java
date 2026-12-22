package br.com.pontopessoal;

import java.util.LinkedHashMap;
import java.util.Map;
import org.junit.Test;
import static org.junit.Assert.*;

public class BackupTest {

    @Test
    public void roundTripCompleto() {
        Map<String, Object> src = new LinkedHashMap<>();
        src.put("p_2026-12-21_0", 510);
        src.put("p_2026-12-21_1", 720);
        src.put("p_2026-12-21_2", 810);
        src.put("p_2026-12-21_3", 1080);
        src.put("target_2026-12-21", 480);
        src.put("ofc_2026-12-21_0", true);
        src.put("atypical_2026-12-25", "Feriado");
        src.put("target", 480);
        src.put("lead_minutes", 10);
        src.put("clt_tolerance", true);
        src.put("official_type", "url");
        src.put("official_target", "https://ponto.empresa.com.br");
        src.put("sample_long", 1234567890123L);
        src.put("sample_float", 1.5f);

        String json = Backup.toJson(src, "2026-12-22T12:00:00-03:00");
        Map<String, Object> restored = Backup.fromJson("\uFEFF" + json);

        assertEquals(src.size(), restored.size());
        assertEquals(510, restored.get("p_2026-12-21_0"));
        assertEquals(true, restored.get("clt_tolerance"));
        assertEquals("Feriado", restored.get("atypical_2026-12-25"));
        assertEquals("https://ponto.empresa.com.br", restored.get("official_target"));
        assertEquals(1234567890123L, restored.get("sample_long"));
        assertEquals(1.5f, (Float) restored.get("sample_float"), 0.0001f);
        assertEquals(2, Backup.dayCount(restored));
    }

    @Test
    public void dayCountNaoDuplicaDataComBatidaEAtipico() {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("p_2026-12-25_0", 540);
        map.put("atypical_2026-12-25", "Feriado");
        assertEquals(1, Backup.dayCount(map));
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaJsonInvalido() {
        Backup.fromJson("{invalido");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaOutroApp() {
        Backup.fromJson("{\"app\":\"outro\",\"version\":1,\"data\":{}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaVersaoNaoSuportada() {
        Backup.fromJson("{\"app\":\"ponto-pessoal\",\"version\":99,\"data\":{}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaBatidaForaDoIntervalo() {
        Backup.fromJson("{\"app\":\"ponto-pessoal\",\"version\":1,\"data\":{\"int\":{\"p_2026-12-21_0\":1500}}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaDiaAtipicoInvalido() {
        Backup.fromJson("{\"app\":\"ponto-pessoal\",\"version\":1,\"data\":{\"string\":{\"atypical_2026-12-25\":\"Invalido\"}}}");
    }

    @Test(expected = IllegalArgumentException.class)
    public void rejeitaChaveDuplicadaEntreSecoes() {
        Backup.fromJson("{\"app\":\"ponto-pessoal\",\"version\":1,\"data\":{\"int\":{\"target\":480},\"string\":{\"target\":\"480\"}}}");
    }
}
