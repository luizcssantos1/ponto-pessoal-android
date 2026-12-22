package br.com.pontopessoal;

import java.util.Locale;

public final class Hours {
    public static final int EMPTY = -1;
    public static final String[] LABELS = {"Entrada", "Saída para almoço", "Retorno do almoço", "Saída"};

    private Hours() {}

    public static boolean valid(int[] p) {
        if (p == null || p.length != 4) return false;
        int prev = -1;
        for (int v : p) {
            if (v == EMPTY) continue;
            if (v < 0 || v >= 1440 || v < prev) return false;
            prev = v;
        }
        return true;
    }

    public static boolean hasAny(int[] p) {
        if (!valid(p)) return false;
        for (int v : p) if (v != EMPTY) return true;
        return false;
    }

    public static boolean complete(int[] p) {
        if (!valid(p)) return false;
        for (int v : p) if (v == EMPTY) return false;
        return true;
    }

    public static int worked(int[] p) {
        if (!complete(p)) return EMPTY;
        return p[1] - p[0] + p[3] - p[2];
    }

    public static int partial(int[] p, int now) {
        if (!valid(p)) return 0;
        int sum = 0;
        for (int i = 0; i < 4; i += 2) {
            if (p[i] != EMPTY) {
                if (p[i + 1] != EMPTY) {
                    sum += Math.max(0, p[i + 1] - p[i]);
                } else {
                    boolean later = false;
                    for (int j = i + 2; j < 4; j++) if (p[j] != EMPTY) later = true;
                    if (!later) sum += Math.max(0, now - p[i]);
                }
            }
        }
        return sum;
    }

    public static int expectedReturn(int[] p, int interval) {
        if (!valid(p) || p[1] < 0 || interval <= 0 || interval >= 1440) return EMPTY;
        int end = p[1] + interval;
        return end < 1440 ? end : EMPTY;
    }

    public static boolean lunchActive(int[] p) {
        return valid(p) && p[1] >= 0 && p[2] < 0 && p[3] < 0;
    }

    public static int expectedExit(int[] p, int target) {
        if (!valid(p) || target <= 0 || p[0] < 0 || p[1] < 0 || p[2] < 0) return EMPTY;
        // Projection only: minutes since the start of the selected date may exceed 1440.
        // Actual punch validation and storage remain restricted to the same day.
        return p[2] + Math.max(0, target - (p[1] - p[0]));
    }

    public static boolean isWorkday(int daysMask, int dayOfWeekValue) {
        if (dayOfWeekValue < 1 || dayOfWeekValue > 7) return false;
        return (daysMask & (1 << (dayOfWeekValue - 1))) != 0;
    }

    public static int dayTarget(int defaultTarget, Integer savedTarget, boolean workday) {
        if (!workday) return 0;
        return savedTarget != null ? savedTarget : defaultTarget;
    }

    public static String dayStatus(int[] p, boolean isToday, boolean workday, int now) {
        int n = worked(p);
        if (n >= 0) return duration(n);
        if (isToday && (workday || hasAny(p))) return duration(partial(p, now));
        if (!workday && !hasAny(p)) return "Dia não útil";
        return "Pendente";
    }

    public static String count(int n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    public static String monthSummary(int totalMinutes, int completeDays, int pendingDays) {
        return duration(totalMinutes) + " trabalhadas • "
                + count(completeDays, "dia completo", "dias completos") + " • "
                + count(pendingDays, "pendente", "pendentes");
    }

    public static String clock(int n) {
        return n < 0 ? "--:--" : String.format(Locale.ROOT, "%02d:%02d", n / 60, n % 60);
    }

    public static String projectedClock(int minutes) {
        if (minutes < 0) return clock(EMPTY);
        int days = minutes / 1440;
        return clock(minutes % 1440) + (days == 0 ? "" : " (+" + count(days, "dia", "dias") + ")");
    }

    public static String duration(int n) {
        long v = Math.abs((long) n);
        return String.format(Locale.ROOT, "%s%02dh %02dm", n < 0 ? "−" : "", v / 60, v % 60);
    }

    public static String balance(int n) {
        return (n > 0 ? "+" : "") + duration(n);
    }
}
