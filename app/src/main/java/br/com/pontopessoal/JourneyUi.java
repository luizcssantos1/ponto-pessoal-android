package br.com.pontopessoal;

/** Pure presentation and non-blocking confirmation rules. No persistence. */
final class JourneyUi {
    static final int NONE = 0, EARLY_RETURN = 1, SHORT_DAY = 2;
    private JourneyUi() {}

    static int nextSlot(int[] p) {
        if (!Hours.valid(p)) return -1;
        for (int i = 0; i < p.length; i++) if (p[i] < 0) return i;
        return -1;
    }

    static int percent(long elapsed, long target) {
        if (target <= 0) return -1;
        return (int) Math.max(0, Math.min(100, elapsed * 100 / target));
    }

    static int workProgress(int[] p, int target, boolean today, int now) {
        if (!Hours.valid(p) || target <= 0) return -1;
        int complete = Hours.worked(p);
        if (complete < 0 && !today) return -1;
        return percent(complete >= 0 ? complete : Hours.partial(p, now), target);
    }

    static int lunchProgress(int[] p, int interval, int nowSeconds) {
        if (!Hours.lunchActive(p) || Hours.expectedReturn(p, interval) < 0) return 0;
        return percent((long) nowSeconds - p[1] * 60L, interval * 60L);
    }

    static String punchMessage(int slot, int minutes) {
        return Hours.LABELS[slot] + (slot == 2 ? " registrado às " : " registrada às ") + Hours.clock(minutes);
    }

    static String historyDayCounts(int complete, int pending) {
        return Hours.count(complete, "completo", "completos") + " · "
                + Hours.count(pending, "pendente", "pendentes");
    }

    // Use the proposed punch time, including when manually editing a past date.
    static String warningMessage(int warning, int[] proposed, int interval, int target) {
        if (warning == EARLY_RETURN) {
            int due = proposed[1] + interval;
            int remaining = Math.max(0, due - proposed[2]);
            return "Retorno previsto: " + Hours.projectedClock(due)
                    + "\nTempo restante do intervalo: " + Hours.duration(remaining)
                    + "\n\nDeseja registrar mesmo assim?";
        }
        if (warning == SHORT_DAY) {
            int worked = Hours.worked(proposed);
            if (worked < 0) throw new IllegalArgumentException("Incomplete journey");
            return "Horas trabalhadas: " + Hours.duration(worked)
                    + "\nMeta diária: " + Hours.duration(target)
                    + "\nHoras restantes para a meta: " + Hours.duration(Math.max(0, target - worked))
                    + (worked == 0 ? "\n\nA jornada tem duração zero." : "\n\nA jornada está abaixo de metade da meta diária.")
                    + "\nDeseja registrar mesmo assim?";
        }
        throw new IllegalArgumentException("Unknown warning");
    }

    // Warnings are advisory. Equal timestamps and short days remain valid when confirmed.
    static int warning(int[] before, int[] after, int slot, int interval, int target) {
        if (!Hours.valid(before) || !Hours.valid(after) || slot < 0 || slot >= 4
                || after[slot] < 0 || before[slot] == after[slot]) return NONE;
        if (slot == 2 && after[1] >= 0 && interval > 0
                && after[2] - after[1] <= interval - 15) return EARLY_RETURN;
        int total = Hours.worked(after);
        if (slot == 3 && total >= 0 && (total == 0 || target > 0 && total * 2L < target)) return SHORT_DAY;
        return NONE;
    }
}
