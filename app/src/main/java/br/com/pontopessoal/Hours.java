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
        int exit = p[2] + Math.max(0, target - (p[1] - p[0]));
        return exit < 1440 ? exit : EMPTY;
    }

    public static boolean isWorkday(int daysMask, int dayOfWeekValue) {
        if (dayOfWeekValue < 1 || dayOfWeekValue > 7) return false;
        return (daysMask & (1 << (dayOfWeekValue - 1))) != 0;
    }

    public static int dayTarget(int defaultTarget, Integer savedTarget, boolean workday) {
        if (!workday) return 0;
        return savedTarget != null ? savedTarget : defaultTarget;
    }

    public static int dayTarget(int defaultTarget, Integer savedTarget, boolean workday, String atypical) {
        return dayTarget(defaultTarget, savedTarget, workday && atypical == null);
    }

    /** Tipos de dia atípico que zeram a meta do dia. */
    public static final String[] ATYPICAL = {"Feriado", "Folga", "Atestado"};

    public static boolean isAtypical(String value) {
        if (value == null) return false;
        for (String a : ATYPICAL) if (a.equals(value)) return true;
        return false;
    }

    public static String dayStatus(int[] p, boolean isToday, boolean workday, int now) {
        return dayStatus(p, isToday, workday, null, now);
    }

    public static String dayStatus(int[] p, boolean isToday, boolean workday, String atypical, int now) {
        int n = worked(p);
        if (n >= 0) return duration(n);
        boolean any = hasAny(p);
        boolean expected = workday && atypical == null;
        if (isToday && (expected || any)) return duration(partial(p, now));
        if (!any) {
            if (atypical != null) return atypical;
            if (!workday) return "Dia não útil";
        }
        return "Pendente";
    }

    /** Tolerância diária da CLT (art. 58, § 1º): até 10 minutos não são computados. */
    public static final int CLT_TOLERANCE = 10;

    public static int dayBalance(int worked, int target, boolean cltTolerance) {
        if (worked < 0) return 0;
        int diff = worked - target;
        if (cltTolerance && Math.abs(diff) <= CLT_TOLERANCE) return 0;
        return diff;
    }

    public static String count(int n, String singular, String plural) {
        return n + " " + (n == 1 ? singular : plural);
    }

    public static String monthSummary(int totalMinutes, int completeDays, int pendingDays) {
        return monthSummary(totalMinutes, completeDays, pendingDays, 0);
    }

    public static String monthSummary(int totalMinutes, int completeDays, int pendingDays, int atypicalDays) {
        String s = duration(totalMinutes) + " trabalhadas • "
                + count(completeDays, "dia completo", "dias completos") + " • "
                + count(pendingDays, "pendente", "pendentes");
        if (atypicalDays > 0) s += " • " + count(atypicalDays, "dia atípico", "dias atípicos");
        return s;
    }

    /** Próximo horário previsto, usado pelo widget. {@code at} é EMPTY quando não há horário. */
    public static final class Next {
        public final String label;
        public final int at;

        Next(String label, int at) {
            this.label = label;
            this.at = at;
        }
    }

    public static Next nextEvent(int[] p, boolean workday, String atypical, int lunch, int target,
                                 int scheduledEntry) {
        if (!valid(p)) return new Next("Registro incompleto", EMPTY);
        if (complete(p)) return new Next("Jornada concluída", EMPTY);
        if (!hasAny(p)) {
            if (atypical != null) return new Next(atypical, EMPTY);
            if (!workday) return new Next("Dia não útil", EMPTY);
            return new Next("Entrada prevista", scheduledEntry);
        }
        if (lunchActive(p)) return new Next("Retorno do almoço", expectedReturn(p, lunch));
        if (p[0] >= 0 && p[1] >= 0 && p[2] >= 0 && p[3] < 0) {
            if (target <= 0) return new Next("Jornada extra em andamento", EMPTY);
            return new Next("Saída prevista", expectedExit(p, target));
        }
        if (p[0] >= 0 && p[1] < 0 && p[2] < 0 && p[3] < 0) {
            if (target <= 0) return new Next("Jornada extra em andamento", EMPTY);
            int est = p[0] + target + Math.max(0, lunch);
            return new Next("Saída estimada", est < 1440 ? est : EMPTY);
        }
        return new Next("Registro incompleto", EMPTY);
    }

    /** Normaliza o endereço do sistema oficial. Retorna null se inválido. */
    public static String normalizeUrl(String input) {
        if (input == null) return null;
        String s = input.trim();
        if (s.isEmpty() || s.contains(" ")) return null;
        String lower = s.toLowerCase(Locale.ROOT);
        if (!lower.startsWith("http://") && !lower.startsWith("https://")) {
            if (lower.contains("://")) return null;
            s = "https://" + s;
            lower = "https://" + lower;
        }
        int start = lower.indexOf("://") + 3;
        int end = start;
        while (end < s.length() && "/?#".indexOf(s.charAt(end)) < 0) end++;
        String host = s.substring(start, end);
        if (host.isEmpty() || !host.contains(".") || host.startsWith(".") || host.endsWith(".")) return null;
        return s;
    }

    public static String clock(int n) {
        return n < 0 ? "--:--" : String.format(Locale.ROOT, "%02d:%02d", n / 60, n % 60);
    }

    public static String duration(int n) {
        long v = Math.abs((long) n);
        return String.format(Locale.ROOT, "%s%02dh %02dm", n < 0 ? "−" : "", v / 60, v % 60);
    }

    public static String balance(int n) {
        return (n > 0 ? "+" : "") + duration(n);
    }
}
