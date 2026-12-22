package br.com.pontopessoal;

import android.content.Context;
import android.content.SharedPreferences;
import java.time.LocalDate;
import java.util.*;

final class Store {
    final SharedPreferences prefs;
    static final int[] DEFAULTS = {510, 720, 810, 1080};

    Store(Context c) {
        prefs = c.getSharedPreferences("ponto_v1", Context.MODE_PRIVATE);
    }

    int target() {
        return prefs.getInt("target", 480);
    }

    int dayTarget(LocalDate d) {
        Integer saved = prefs.contains("target_" + d) ? prefs.getInt("target_" + d, target()) : null;
        return Hours.dayTarget(target(), saved, workday(d));
    }

    int schedule(int i) {
        return prefs.getInt("schedule_" + i, DEFAULTS[i]);
    }

    int lunchDuration() {
        return prefs.getInt("lunch_duration", 90);
    }

    boolean reminders() {
        return prefs.getBoolean("reminders", true);
    }

    boolean workday(LocalDate d) {
        return Hours.isWorkday(prefs.getInt("days", 31), d.getDayOfWeek().getValue());
    }

    int[] read(LocalDate d) {
        int[] p = new int[4];
        for (int i = 0; i < 4; i++) p[i] = prefs.getInt("p_" + d + "_" + i, -1);
        return p;
    }

    boolean save(LocalDate d, int[] p) {
        if (!Hours.valid(p)) return false;
        SharedPreferences.Editor e = prefs.edit();
        boolean any = false;
        for (int i = 0; i < 4; i++) {
            if (p[i] >= 0) {
                e.putInt("p_" + d + "_" + i, p[i]);
                any = true;
            } else {
                e.remove("p_" + d + "_" + i);
            }
        }
        if (any && workday(d)) {
            e.putInt("target_" + d, dayTarget(d));
        } else {
            e.remove("target_" + d);
        }
        return e.commit();
    }

    SortedSet<LocalDate> dates() {
        SortedSet<LocalDate> dates = new TreeSet<>(Collections.reverseOrder());
        for (String key : prefs.getAll().keySet()) {
            if (key.startsWith("p_")) {
                try {
                    dates.add(LocalDate.parse(key.substring(2, 12)));
                } catch (Exception ignored) {
                }
            }
        }
        return dates;
    }

    String csv() {
        StringBuilder b = new StringBuilder("\uFEFFData;Entrada;Saida almoco;Retorno;Saida;Trabalhado (min);Meta (min);Saldo (min)\n");
        for (LocalDate d : dates()) {
            int[] p = read(d);
            b.append(d);
            for (int v : p) b.append(';').append(v < 0 ? "" : Hours.clock(v));
            int w = Hours.worked(p);
            int t = dayTarget(d);
            b.append(';').append(w < 0 ? "" : String.valueOf(w))
                    .append(';').append(t)
                    .append(';').append(w < 0 ? "" : String.valueOf(w - t))
                    .append('\n');
        }
        return b.toString();
    }
}
