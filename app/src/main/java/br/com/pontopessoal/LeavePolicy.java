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

    enum State { SCHEDULED, DUE_TODAY, OVERDUE, DONE }

    static State state(LocalDate leave, boolean launched, LocalDate today) {
        if (launched) return State.DONE;
        LocalDate due = dueDate(leave);
        return due.isAfter(today) ? State.SCHEDULED : due.isBefore(today) ? State.OVERDUE : State.DUE_TODAY;
    }

    static String stateLabel(State state) {
        switch (state) {
            case SCHEDULED: return "Agendada";
            case DUE_TODAY: return "Lançar hoje";
            case OVERDUE: return "Em atraso";
            case DONE: return "Lançada";
            default: throw new IllegalArgumentException("Unknown leave state");
        }
    }

    static final class Summary {
        final int scheduled, due, done;
        Summary(int scheduled, int due, int done) {
            this.scheduled = scheduled;
            this.due = due;
            this.done = done;
        }

        String label() {
            return Hours.count(scheduled, "agendada", "agendadas") + " · "
                    + due + " a lançar · " + Hours.count(done, "lançada", "lançadas");
        }
    }

    static Summary summary(Collection<LocalDate> all, Collection<LocalDate> pending, LocalDate today) {
        int scheduled = 0, due = 0, done = 0;
        Set<LocalDate> pendingDates = new HashSet<>(pending);
        for (LocalDate d : new HashSet<>(all)) {
            switch (state(d, !pendingDates.contains(d), today)) {
                case SCHEDULED: scheduled++; break;
                case DONE: done++; break;
                default: due++; break;
            }
        }
        return new Summary(scheduled, due, done);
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
