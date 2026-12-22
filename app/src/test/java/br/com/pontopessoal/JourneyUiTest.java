package br.com.pontopessoal;
import org.junit.Test;
import static org.junit.Assert.*;

public class JourneyUiTest {
    @Test public void snackbarGenderAndTime() {
        assertEquals("Entrada registrada às 08:30",JourneyUi.punchMessage(0,510));
        assertEquals("Saída para almoço registrada às 12:00",JourneyUi.punchMessage(1,720));
        assertEquals("Retorno do almoço registrado às 13:30",JourneyUi.punchMessage(2,810));
        assertEquals("Saída registrada às 18:00",JourneyUi.punchMessage(3,1080));
    }
    @Test public void historyPluralization() {
        assertEquals("0 completos · 0 pendentes",JourneyUi.historyDayCounts(0,0));
        assertEquals("1 completo · 1 pendente",JourneyUi.historyDayCounts(1,1));
        assertEquals("2 completos · 1 pendente",JourneyUi.historyDayCounts(2,1));
    }
    @Test public void earlyReturnMessageUsesProposedTime() {
        assertEquals("Retorno previsto: 18:42\nTempo restante do intervalo: 01h 29m\n\nDeseja registrar mesmo assim?",
                JourneyUi.warningMessage(JourneyUi.EARLY_RETURN,new int[]{1032,1032,1033,-1},90,480));
        assertTrue(JourneyUi.warningMessage(JourneyUi.EARLY_RETURN,new int[]{1200,1400,1405,-1},90,480).contains("00:50 (+1 dia)"));
    }
    @Test public void shortDayMessageUsesActualWorkedAndTarget() {
        String msg=JourneyUi.warningMessage(JourneyUi.SHORT_DAY,new int[]{510,540,630,700},90,480);
        assertTrue(msg.contains("Horas trabalhadas: 01h 40m"));
        assertTrue(msg.contains("Meta diária: 08h 00m"));
        assertTrue(msg.contains("Horas restantes para a meta: 06h 20m"));
        assertTrue(msg.endsWith("Deseja registrar mesmo assim?"));
        String zero=JourneyUi.warningMessage(JourneyUi.SHORT_DAY,new int[]{510,510,510,510},90,0);
        assertTrue(zero.contains("Horas restantes para a meta: 00h 00m"));
        assertTrue(zero.contains("duração zero"));
    }
    @Test public void timelineFirstMissingSlot() {
        assertEquals(0, JourneyUi.nextSlot(new int[]{-1,-1,-1,-1}));
        assertEquals(2, JourneyUi.nextSlot(new int[]{510,780,-1,-1}));
        assertEquals(-1, JourneyUi.nextSlot(new int[]{510,780,870,1080}));
    }
    @Test public void workProgressUsesRealWorkNotLunch() {
        assertEquals(56, JourneyUi.workProgress(new int[]{510,780,-1,-1},480,true,840));
        assertEquals(100, JourneyUi.workProgress(new int[]{480,780,840,1140},480,true,1140));
        assertEquals(-1, JourneyUi.workProgress(new int[]{510,-1,-1,-1},480,false,800));
        assertEquals(-1, JourneyUi.workProgress(new int[]{510,-1,-1,-1},0,true,800));
    }
    @Test public void lunchProgressClampsBeforeAndAfterDeadline() {
        int[] p={510,780,-1,-1};
        assertEquals(0, JourneyUi.lunchProgress(p,90,779*60));
        assertEquals(50, JourneyUi.lunchProgress(p,90,825*60));
        assertEquals(100, JourneyUi.lunchProgress(p,90,900*60));
        assertEquals(0, JourneyUi.lunchProgress(new int[]{510,780,870,-1},90,900*60));
    }
    @Test public void earlyLunchReturnWarnsAtFifteenMinutes() {
        int[] before={510,780,-1,-1};
        assertEquals(JourneyUi.EARLY_RETURN, JourneyUi.warning(before,new int[]{510,780,855,-1},2,90,480));
        assertEquals(JourneyUi.NONE, JourneyUi.warning(before,new int[]{510,780,856,-1},2,90,480));
    }
    @Test public void shortDayIsAdvisoryIncludingZeroOnNonWorkday() {
        int[] before={510,540,630,-1};
        assertEquals(JourneyUi.SHORT_DAY, JourneyUi.warning(before,new int[]{510,540,630,700},3,90,480));
        assertEquals(JourneyUi.NONE, JourneyUi.warning(before,new int[]{510,540,630,840},3,90,480));
        assertEquals(JourneyUi.SHORT_DAY, JourneyUi.warning(new int[]{510,510,510,-1},new int[]{510,510,510,510},3,90,0));
        assertEquals(JourneyUi.NONE, JourneyUi.warning(before,new int[]{510,540,630,700},3,90,0));
    }
    @Test public void noWarningForDeletionUnchangedOrInvalidOrder() {
        assertEquals(JourneyUi.NONE, JourneyUi.warning(new int[]{510,780,840,900},new int[]{510,780,840,-1},3,90,480));
        assertEquals(JourneyUi.NONE, JourneyUi.warning(new int[]{510,780,840,900},new int[]{510,780,840,900},3,90,480));
        assertEquals(JourneyUi.NONE, JourneyUi.warning(new int[]{510,780,-1,-1},new int[]{510,780,700,-1},2,90,480));
    }
}
