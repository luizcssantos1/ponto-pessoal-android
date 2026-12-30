package br.com.pontopessoal;

import org.junit.Test;
import static org.junit.Assert.*;

public class ReminderPolicyTest {

    @Test
    public void usesExpectedExitAfterLunchReturn() {
        // Entrada antecipada (08:00), almoço 12:00-13:00 -> saída prevista 17:00 (1020) em vez de 18:00 (1080)
        assertEquals(1020, ReminderPolicy.exitMinute(new int[]{480, 720, 780, -1}, 480, 1080));
        // Entrada atrasada (09:00), almoço 12:00-14:00 -> saída prevista 19:00 (1140) em vez de 18:00 (1080)
        assertEquals(1140, ReminderPolicy.exitMinute(new int[]{540, 720, 840, -1}, 480, 1080));
    }

    @Test
    public void fallsBackToScheduledExitBeforeLunchReturn() {
        assertEquals(1080, ReminderPolicy.exitMinute(new int[]{-1, -1, -1, -1}, 480, 1080));
        assertEquals(1080, ReminderPolicy.exitMinute(new int[]{510, -1, -1, -1}, 480, 1080));
        assertEquals(1080, ReminderPolicy.exitMinute(new int[]{510, 720, -1, -1}, 480, 1080));
        assertEquals(Hours.EMPTY, ReminderPolicy.exitMinute(new int[]{-1, -1, -1, -1}, 480, -1));
    }

    @Test
    public void skipsExitAlarmWhenExpectedExitCrossesMidnight() {
        // 20:00..21:00 (1h), retorno 22:00 -> saída prevista 05:00 (+1 dia) = 1740
        int[] late = {1200, 1260, 1320, -1};
        assertEquals(Hours.EMPTY, ReminderPolicy.exitMinute(late, 480, 1080));
        assertFalse(ReminderPolicy.shouldNotifyExit(late, 480, true));
    }

    @Test
    public void shouldNotifyExitRespectsWorkdayAndExistingPunch() {
        assertTrue(ReminderPolicy.shouldNotifyExit(new int[]{480, 720, 780, -1}, 480, true));
        assertTrue(ReminderPolicy.shouldNotifyExit(new int[]{-1, -1, -1, -1}, 480, true));
        assertFalse(ReminderPolicy.shouldNotifyExit(new int[]{480, 720, 780, 1020}, 480, true));
        assertFalse(ReminderPolicy.shouldNotifyExit(new int[]{480, 720, 780, -1}, 480, false));
    }

    @Test
    public void exitMessageShowsProjectedClockWhenAvailable() {
        assertEquals("Saída prevista (17:00) • Registre no sistema da empresa.",
                ReminderPolicy.exitMessage(new int[]{480, 720, 780, -1}, 480));
        assertEquals("Saída • Registre no sistema da empresa.",
                ReminderPolicy.exitMessage(new int[]{480, 720, -1, -1}, 480));
        assertEquals("Saída • Registre no sistema da empresa.",
                ReminderPolicy.exitMessage(new int[]{1200, 1260, 1320, -1}, 480));
    }

    @Test
    public void alarmRingsOnlyForEntryLunchReturnAndExitWhenEnabled() {
        assertTrue(ReminderPolicy.shouldRingAlarm(0, true));
        assertFalse(ReminderPolicy.shouldRingAlarm(1, true));
        assertTrue(ReminderPolicy.shouldRingAlarm(2, true));
        assertTrue(ReminderPolicy.shouldRingAlarm(3, true));
        assertFalse(ReminderPolicy.shouldRingAlarm(DevTestPolicy.LEAVE, true));

        assertFalse(ReminderPolicy.shouldRingAlarm(0, false));
        assertFalse(ReminderPolicy.shouldRingAlarm(2, false));
        assertFalse(ReminderPolicy.shouldRingAlarm(3, false));
        assertFalse(BackupCodec.managed("alarm_sound"));
    }
}
