package br.com.pontopessoal;

import java.time.*;
import java.util.*;

/** Dates refer to the actual leave, not the date of the company's entry. */
final class LeavePolicy {
    private LeavePolicy() {}
    static LocalDate dueDate(LocalDate leave) { return leave.plusDays(1); }

    static List<LocalDate> due(Collection<LocalDate> pending, LocalDate today) {
        List<LocalDate> result=new ArrayList<>();
        for (LocalDate d:pending) if (!dueDate(d).isAfter(today)) result.add(d);
        Collections.sort(result);
        return result;
    }

    // At most one aggregate reminder per local calendar day, even after reboot.
    // No weekday/holiday skipping: the user asked for the very next day.
    static ZonedDateTime next(Collection<LocalDate> pending, ZonedDateTime now, int entryMinutes, LocalDate lastAttempt) {
        if (pending.isEmpty()) return null;
        LocalDate earliest=dueDate(Collections.min(pending));
        LocalDate day=earliest.isBefore(now.toLocalDate()) ? now.toLocalDate() : earliest;
        if (day.equals(lastAttempt)) day=day.plusDays(1);
        LocalTime time=LocalTime.of(entryMinutes/60,entryMinutes%60);
        ZonedDateTime at=day.atTime(time).atZone(now.getZone());
        return at.isAfter(now) ? at : now.plusSeconds(1);
    }
}
