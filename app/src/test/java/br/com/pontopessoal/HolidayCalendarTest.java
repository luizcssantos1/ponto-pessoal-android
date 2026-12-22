package br.com.pontopessoal;

import org.junit.Test;
import java.time.LocalDate;
import static org.junit.Assert.*;

public class HolidayCalendarTest {
    @Test public void movableDatesFor2026And2027() {
        assertEquals(LocalDate.of(2026,4,5),HolidayCalendar.easter(2026));
        assertEquals(LocalDate.of(2027,3,28),HolidayCalendar.easter(2027));
        assertTrue(HolidayCalendar.holidays(2026,true,true).containsKey(LocalDate.of(2026,6,4)));
        assertTrue(HolidayCalendar.holidays(2027,true,true).containsKey(LocalDate.of(2027,3,26)));
        assertTrue(HolidayCalendar.holidays(2027,true,true).containsKey(LocalDate.of(2027,5,27)));
    }
    @Test public void nationalAndLocalCalendars() {
        assertEquals(13,HolidayCalendar.holidays(2027,true,true).size());
        assertEquals(10,HolidayCalendar.holidays(2027,true,false).size());
        assertTrue(HolidayCalendar.holidays(2027,false,true).containsKey(LocalDate.of(2027,8,15)));
        assertFalse(HolidayCalendar.holidays(2027,true,false).containsKey(LocalDate.of(2027,5,10)));
        assertTrue(HolidayCalendar.holidays(2026,true,true).containsKey(LocalDate.of(2026,5,10)));
        assertFalse(HolidayCalendar.holidays(2026,true,true).containsKey(LocalDate.of(2026,5,11)));
    }
    @Test public void optionalDaysDoNotCancelWork() {
        LocalDate carnival=LocalDate.of(2027,2,9);
        assertTrue(HolidayCalendar.optional(2027,true).containsKey(carnival));
        assertTrue(HolidayCalendar.workday(carnival,31,true,true,HolidayCalendar.AUTO));
        assertTrue(HolidayCalendar.workday(LocalDate.of(2028,12,19),31,true,true,HolidayCalendar.AUTO));
    }
    @Test public void holidayOverrideTakesPrecedence() {
        LocalDate holiday=LocalDate.of(2027,5,10);
        assertFalse(HolidayCalendar.workday(holiday,31,true,true,HolidayCalendar.AUTO));
        assertTrue(HolidayCalendar.workday(holiday,31,true,true,HolidayCalendar.WORK));
        assertFalse(HolidayCalendar.workday(holiday.plusDays(1),31,true,true,HolidayCalendar.OFF));
        assertTrue(HolidayCalendar.workday(holiday,31,true,false,HolidayCalendar.AUTO));
    }
    @Test public void frozenTargetIsNotRecalculated() {
        assertEquals(480,HolidayCalendar.target(420,480,false));
        assertEquals(0,HolidayCalendar.target(480,0,true));
        assertEquals(0,HolidayCalendar.target(480,null,false));
        assertEquals(480,HolidayCalendar.target(480,null,true));
    }
}
