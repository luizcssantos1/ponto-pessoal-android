package br.com.pontopessoal;
import org.junit.Test;
import java.util.*;
import java.time.*;
import static org.junit.Assert.*;

public class BackupCodecTest {
    private Map<String,Object> snapshot() {
        Map<String,Object> m=new HashMap<>();
        m.put("holiday_targets_v1",true);m.put("locality",HolidayCalendar.MARINGA);
        m.put("p_2026-12-22_0",510);m.put("target_2026-12-22",480);
        m.put("holiday_override_2026-12-23",1);m.put("leave_launch_2026-12-23",false);
        m.put("annual_holiday_05-10","Aniversário");m.put("asked_notifications",true);
        return m;
    }
    @Test public void roundTrip() throws Exception {
        Map<String,Object> copy=BackupCodec.decode(BackupCodec.encode(snapshot()));
        assertEquals(1,BackupCodec.recordedDays(copy));
        assertEquals(480,copy.get("target_2026-12-22"));
        assertEquals(false,copy.get("leave_launch_2026-12-23"));
        assertEquals("Aniversário",copy.get("annual_holiday_05-10"));
        assertFalse(copy.containsKey("asked_notifications"));
    }
    @Test(expected=IllegalArgumentException.class) public void invalidPunchRejected() throws Exception {
        Map<String,Object> m=snapshot();m.put("p_2026-12-22_1",400);BackupCodec.encode(m);
    }
    @Test(expected=IllegalArgumentException.class) public void missingFrozenTargetRejected() throws Exception {
        Map<String,Object> m=snapshot();m.remove("target_2026-12-22");BackupCodec.encode(m);
    }
    @Test(expected=IllegalArgumentException.class) public void invalidLeaveRejected() throws Exception {
        Map<String,Object> m=snapshot();m.remove("holiday_override_2026-12-23");BackupCodec.encode(m);
    }
    @Test public void customAnnualAndOverride() {
        Map<MonthDay,String> annual=new HashMap<>();annual.put(MonthDay.of(5,10),"Local");annual.put(MonthDay.of(2,29),"Bissexto");
        Map<LocalDate,String> dates=HolidayCalendar.withAnnual(2027,true,false,annual);
        assertEquals("Local",dates.get(LocalDate.of(2027,5,10)));
        assertFalse(dates.containsValue("Bissexto"));
        assertFalse(HolidayCalendar.workday(LocalDate.of(2027,5,10),31,dates,0));
        assertTrue(HolidayCalendar.workday(LocalDate.of(2027,5,10),31,dates,2));
    }
}
