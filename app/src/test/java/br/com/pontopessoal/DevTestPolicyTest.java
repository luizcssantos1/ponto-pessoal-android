package br.com.pontopessoal;

import org.junit.Test;
import static org.junit.Assert.*;

public class DevTestPolicyTest {
    @Test public void matchesTheFourReminderTypes() {
        assertEquals(0, DevTestPolicy.slotForIndex(0));
        assertEquals(2, DevTestPolicy.slotForIndex(1));
        assertEquals(3, DevTestPolicy.slotForIndex(2));
        assertEquals(DevTestPolicy.LEAVE, DevTestPolicy.slotForIndex(3));
        assertEquals("Lançamento de folga", DevTestPolicy.label(DevTestPolicy.LEAVE));
        assertFalse(DevTestPolicy.validSlot(1));
    }
    @Test public void isolatesNotificationAndAlarmIds() {
        for (int slot : new int[]{0, 2, 3, DevTestPolicy.LEAVE}) {
            assertNotEquals(100 + slot, DevTestPolicy.ALARM_REQUEST);
            assertNotEquals(200 + slot, DevTestPolicy.notificationId(slot));
            assertEquals(9200 + slot, DevTestPolicy.notificationId(slot));
        }
        assertNotEquals(9402,DevTestPolicy.notificationId(DevTestPolicy.LEAVE));
        assertEquals(30_000L, DevTestPolicy.DELAY_MS);
    }
    @Test public void onlyCurrentEnabledTestCanDispatch() {
        assertTrue(DevTestPolicy.accepts(true, "abc", "abc", 2));
        assertFalse(DevTestPolicy.accepts(false, "abc", "abc", 2));
        assertFalse(DevTestPolicy.accepts(true, "abc", "old", 2));
        assertFalse(DevTestPolicy.accepts(true, null, null, 2));
        assertFalse(DevTestPolicy.accepts(true, "", "", 2));
        assertFalse(DevTestPolicy.accepts(true, "abc", "abc", 1));
        assertTrue(DevTestPolicy.accepts(true,"abc","abc",DevTestPolicy.LEAVE));
        assertFalse(DevTestPolicy.accepts(false,"abc","abc",DevTestPolicy.LEAVE));
    }
    @Test(expected = IllegalArgumentException.class)
    public void rejectsUnknownSelection() { DevTestPolicy.slotForIndex(4); }
}
