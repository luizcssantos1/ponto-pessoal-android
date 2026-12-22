package br.com.pontopessoal;
import org.junit.Test;
import java.time.*;
import java.util.*;
import static org.junit.Assert.*;

public class LeavePolicyTest {
    private final ZoneId zone=ZoneId.of("America/Sao_Paulo");
    private ZonedDateTime at(int y,int m,int d,int h,int min) { return ZonedDateTime.of(y,m,d,h,min,0,0,zone); }
    @Test public void nextDayIncludesSaturdayAndHolidays() {
        LocalDate friday=LocalDate.of(2027,5,7);
        assertEquals(LocalDate.of(2027,5,8),LeavePolicy.dueDate(friday));
        assertEquals(at(2027,5,8,8,30),LeavePolicy.next(Collections.singleton(friday),at(2027,5,7,18,0),510,null));
    }
    @Test public void overdueTasksStayDueAndAggregate() {
        LocalDate a=LocalDate.of(2027,5,7), b=a.plusDays(1), c=a.plusDays(2);
        assertEquals(Arrays.asList(a,b),LeavePolicy.due(Arrays.asList(c,b,a),c));
        ZonedDateTime now=at(2027,5,9,12,0);
        assertEquals(now.plusSeconds(1),LeavePolicy.next(Arrays.asList(a,b),now,510,null));
    }
    @Test public void onlyOneAttemptPerDay() {
        LocalDate a=LocalDate.of(2027,5,7);
        ZonedDateTime now=at(2027,5,8,9,0);
        assertEquals(at(2027,5,9,8,30),LeavePolicy.next(Collections.singleton(a),now,510,now.toLocalDate()));
    }
    @Test public void noAlarmWithoutPendingAndFutureLeaveNotDue() {
        ZonedDateTime now=at(2027,5,8,9,0);
        assertNull(LeavePolicy.next(Collections.emptyList(),now,510,null));
        assertTrue(LeavePolicy.due(Collections.singleton(now.toLocalDate()),now.toLocalDate()).isEmpty());
    }
    @Test public void separatesFutureDueOverdueAndCompleted() {
        LocalDate today=LocalDate.of(2027,5,8);
        assertEquals(LeavePolicy.State.SCHEDULED,LeavePolicy.state(today,false,today));
        assertEquals(LeavePolicy.State.DUE_TODAY,LeavePolicy.state(today.minusDays(1),false,today));
        assertEquals(LeavePolicy.State.OVERDUE,LeavePolicy.state(today.minusDays(2),false,today));
        assertEquals(LeavePolicy.State.DONE,LeavePolicy.state(today.minusDays(3),true,today));
    }
    @Test public void summaryCountsDueNotFutureAndUsesCorrectPlural() {
        LocalDate today=LocalDate.of(2027,5,8);
        List<LocalDate> pending=Arrays.asList(today,today.minusDays(1),today.minusDays(2));
        List<LocalDate> all=new ArrayList<>(pending);
        all.add(today.minusDays(3));
        LeavePolicy.Summary summary=LeavePolicy.summary(all,pending,today);
        assertEquals(1,summary.scheduled);
        assertEquals(2,summary.due);
        assertEquals(1,summary.done);
        assertEquals("1 agendada · 2 a lançar · 1 lançada",summary.label());
        assertEquals("0 agendadas · 0 a lançar · 0 lançadas",LeavePolicy.summary(Collections.emptyList(),Collections.emptyList(),today).label());
    }
    @Test public void yearBoundary() {
        assertEquals(LocalDate.of(2028,1,1),LeavePolicy.dueDate(LocalDate.of(2027,12,31)));
    }
}
