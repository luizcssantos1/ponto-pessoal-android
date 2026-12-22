package br.com.pontopessoal;

import org.junit.Test;
import static org.junit.Assert.*;

public class HoursTest {
    @Test public void jornada(){assertEquals(480,Hours.worked(new int[]{510,720,810,1080}));}
    @Test public void extra(){assertEquals(30,Hours.worked(new int[]{510,720,810,1110})-480);}
    @Test public void incompleto(){assertEquals(-1,Hours.worked(new int[]{480,720,-1,-1}));}
    @Test public void ordem(){assertFalse(Hours.valid(new int[]{480,460,780,1020}));}
    @Test public void saida(){assertEquals(1080,Hours.expectedExit(new int[]{510,720,810,-1},480));}
    @Test public void parcial(){assertEquals(300,Hours.partial(new int[]{480,720,780,-1},840));}
    @Test public void parcialComLacuna(){assertEquals(60,Hours.partial(new int[]{480,-1,780,-1},840));}
    @Test public void atraso(){assertEquals(1095,Hours.expectedExit(new int[]{525,720,810,-1},480));}
    @Test public void almocoProlongado(){assertEquals(1100,Hours.expectedExit(new int[]{510,720,830,-1},480));}
    @Test public void saidaAntecipada(){assertEquals(-15,Hours.worked(new int[]{510,720,810,1065})-480);}
    @Test public void madrugada(){assertEquals(-1,Hours.expectedExit(new int[]{1200,1260,1320,-1},480));}
    @Test public void almocoFlexivel(){assertEquals(827,Hours.expectedReturn(new int[]{510,737,-1,-1},90));}
    @Test public void semSaidaAlmoco(){assertEquals(-1,Hours.expectedReturn(new int[]{510,-1,-1,-1},90));}
    @Test public void intervaloAtivo(){assertTrue(Hours.lunchActive(new int[]{510,780,-1,-1}));assertFalse(Hours.lunchActive(new int[]{510,780,870,-1}));}
    @Test public void retornoForaDoDia(){assertEquals(-1,Hours.expectedReturn(new int[]{510,1400,-1,-1},90));}
    @Test public void saidaComAlmocoVariavel(){assertEquals(1080,Hours.expectedExit(new int[]{510,737,827,-1},480));}

    @Test
    public void diasUteisEMeta() {
        int segASex = 31; // 0b0011111
        assertTrue(Hours.isWorkday(segASex, 1));
        assertTrue(Hours.isWorkday(segASex, 5));
        assertFalse(Hours.isWorkday(segASex, 6));
        assertFalse(Hours.isWorkday(segASex, 7));
        assertFalse(Hours.isWorkday(segASex, 0));
        assertFalse(Hours.isWorkday(segASex, 8));

        assertEquals(480, Hours.dayTarget(480, null, true));
        assertEquals(420, Hours.dayTarget(480, 420, true));
        assertEquals(0, Hours.dayTarget(480, null, false));
        assertEquals(0, Hours.dayTarget(480, 480, false));
    }

    @Test
    public void diaNaoUtilSemPendenciaEComExtra() {
        int[] vazio = {-1, -1, -1, -1};
        int[] parcial = {540, -1, -1, -1};
        int[] completo = {540, 720, 780, 960}; // 6h = 360 min

        assertFalse(Hours.hasAny(vazio));
        assertTrue(Hours.hasAny(parcial));

        // Domingo (não útil) sem batidas não fica pendente
        assertEquals("Dia não útil", Hours.dayStatus(vazio, false, false, 600));
        assertEquals("Dia não útil", Hours.dayStatus(vazio, true, false, 600));

        // Dia útil passado sem batidas continua pendente; hoje mostra parcial
        assertEquals("Pendente", Hours.dayStatus(vazio, false, true, 600));
        assertEquals("00h 00m", Hours.dayStatus(vazio, true, true, 600));

        // Dia não útil com batida hoje conta parcial; passado incompleto fica pendente
        assertEquals("01h 00m", Hours.dayStatus(parcial, true, false, 600));
        assertEquals("Pendente", Hours.dayStatus(parcial, false, false, 600));

        // Dia não útil completo conta integralmente como saldo positivo (extra)
        int targetDomingo = Hours.dayTarget(480, null, false);
        int workedDomingo = Hours.worked(completo);
        assertEquals(0, targetDomingo);
        assertEquals("06h 00m", Hours.dayStatus(completo, false, false, 1000));
        assertEquals("+06h 00m", Hours.balance(workedDomingo - targetDomingo));

        // Meta zero não exibe saída prevista
        assertEquals(Hours.EMPTY, Hours.expectedExit(new int[]{540, 720, 780, -1}, targetDomingo));
    }

    @Test
    public void singularPluralHistorico() {
        assertEquals("00h 00m trabalhadas • 0 dias completos • 0 pendentes", Hours.monthSummary(0, 0, 0));
        assertEquals("08h 00m trabalhadas • 1 dia completo • 1 pendente", Hours.monthSummary(480, 1, 1));
        assertEquals("16h 30m trabalhadas • 2 dias completos • 3 pendentes", Hours.monthSummary(990, 2, 3));
        assertEquals("08h 00m trabalhadas • 1 dia completo • 0 pendentes • 1 dia atípico", Hours.monthSummary(480, 1, 0, 1));
        assertEquals("08h 00m trabalhadas • 1 dia completo • 0 pendentes • 2 dias atípicos", Hours.monthSummary(480, 1, 0, 2));
    }

    @Test
    public void diasAtipicos() {
        assertTrue(Hours.isAtypical("Feriado"));
        assertTrue(Hours.isAtypical("Folga"));
        assertTrue(Hours.isAtypical("Atestado"));
        assertFalse(Hours.isAtypical(null));
        assertFalse(Hours.isAtypical("Férias"));

        int[] vazio = {-1, -1, -1, -1};
        int[] parcial = {540, -1, -1, -1};
        int[] completo = {540, 720, 780, 960}; // 6h

        // Dia útil marcado como feriado zera meta e não fica pendente
        assertEquals(0, Hours.dayTarget(480, 480, true, "Feriado"));
        assertEquals("Feriado", Hours.dayStatus(vazio, false, true, "Feriado", 600));
        assertEquals("Folga", Hours.dayStatus(vazio, true, true, "Folga", 600));
        assertEquals("01h 00m", Hours.dayStatus(parcial, true, true, "Feriado", 600));
        assertEquals("06h 00m", Hours.dayStatus(completo, false, true, "Feriado", 1000));
        assertEquals(360, Hours.dayBalance(Hours.worked(completo), Hours.dayTarget(480, null, true, "Feriado"), true));
    }

    @Test
    public void toleranciaClt() {
        assertEquals(0, Hours.dayBalance(480, 480, true));
        assertEquals(0, Hours.dayBalance(490, 480, true));
        assertEquals(0, Hours.dayBalance(470, 480, true));
        assertEquals(11, Hours.dayBalance(491, 480, true));
        assertEquals(-11, Hours.dayBalance(469, 480, true));

        assertEquals(10, Hours.dayBalance(490, 480, false));
        assertEquals(-10, Hours.dayBalance(470, 480, false));
        assertEquals(0, Hours.dayBalance(-1, 480, true));
    }

    @Test
    public void widgetProximoHorario() {
        Hours.Next n1 = Hours.nextEvent(new int[]{-1, -1, -1, -1}, true, null, 90, 480, 510);
        assertEquals("Entrada prevista", n1.label);
        assertEquals(510, n1.at);

        Hours.Next n2 = Hours.nextEvent(new int[]{-1, -1, -1, -1}, true, "Feriado", 90, 0, 510);
        assertEquals("Feriado", n2.label);
        assertEquals(Hours.EMPTY, n2.at);

        Hours.Next n3 = Hours.nextEvent(new int[]{-1, -1, -1, -1}, false, null, 90, 0, 510);
        assertEquals("Dia não útil", n3.label);
        assertEquals(Hours.EMPTY, n3.at);

        Hours.Next n4 = Hours.nextEvent(new int[]{510, -1, -1, -1}, true, null, 90, 480, 510);
        assertEquals("Saída estimada", n4.label);
        assertEquals(1080, n4.at);

        Hours.Next n5 = Hours.nextEvent(new int[]{510, 720, -1, -1}, true, null, 90, 480, 510);
        assertEquals("Retorno do almoço", n5.label);
        assertEquals(810, n5.at);

        Hours.Next n6 = Hours.nextEvent(new int[]{510, 720, 810, -1}, true, null, 90, 480, 510);
        assertEquals("Saída prevista", n6.label);
        assertEquals(1080, n6.at);

        Hours.Next n7 = Hours.nextEvent(new int[]{540, 720, 780, -1}, false, null, 90, 0, 510);
        assertEquals("Jornada extra em andamento", n7.label);
        assertEquals(Hours.EMPTY, n7.at);

        Hours.Next n8 = Hours.nextEvent(new int[]{510, 720, 810, 1080}, true, null, 90, 480, 510);
        assertEquals("Jornada concluída", n8.label);
        assertEquals(Hours.EMPTY, n8.at);
    }

    @Test
    public void normalizacaoUrl() {
        assertEquals("https://ponto.empresa.com.br", Hours.normalizeUrl("ponto.empresa.com.br"));
        assertEquals("https://ponto.empresa.com.br/login", Hours.normalizeUrl("  https://ponto.empresa.com.br/login  "));
        assertEquals("http://intranet.local/ponto", Hours.normalizeUrl("http://intranet.local/ponto"));
        assertNull(Hours.normalizeUrl(null));
        assertNull(Hours.normalizeUrl(""));
        assertNull(Hours.normalizeUrl("   "));
        assertNull(Hours.normalizeUrl("ftp://ponto.empresa.com.br"));
        assertNull(Hours.normalizeUrl("localhost"));
        assertNull(Hours.normalizeUrl("ponto empresa.com"));
        assertNull(Hours.normalizeUrl(".empresa.com"));
    }
}
