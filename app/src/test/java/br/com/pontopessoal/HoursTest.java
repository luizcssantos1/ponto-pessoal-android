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
    @Test public void madrugada(){assertEquals(1740,Hours.expectedExit(new int[]{1200,1260,1320,-1},480));}
    @Test public void projecaoMeiaNoiteEFormatacao(){
        assertEquals(1440,Hours.expectedExit(new int[]{900,960,1020,-1},480));
        assertEquals("00:00 (+1 dia)",Hours.projectedClock(1440));
        assertEquals("01:12 (+1 dia)",Hours.projectedClock(1512));
        assertEquals("18:00",Hours.projectedClock(1080));
        assertEquals("--:--",Hours.projectedClock(Hours.EMPTY));
    }
    @Test public void previsaoNaoPermiteGravarVirada(){
        assertEquals(1512,Hours.expectedExit(new int[]{1032,1032,1032,-1},480));
        assertFalse(Hours.valid(new int[]{1032,1032,1032,1512}));
        assertFalse(Hours.valid(new int[]{1032,1032,1032,72}));
        assertEquals(Hours.EMPTY,Hours.expectedExit(new int[]{510,720,-1,-1},480));
    }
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
    }
}
