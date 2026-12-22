package br.com.pontopessoal;
import org.junit.Test;
import static org.junit.Assert.*;

public class JourneyUiTest {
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
