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
        return Hours.dayTarget(target(), saved, workday(d), atypical(d));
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

    /** Minutos de pré-aviso antes do retorno do almoço e da saída (0 = desativado). */
    int leadMinutes() {
        int v = prefs.getInt("lead_minutes", 0);
        return v >= 0 && v <= 60 ? v : 0;
    }

    boolean cltTolerance() {
        return prefs.getBoolean("clt_tolerance", false);
    }

    boolean workday(LocalDate d) {
        return Hours.isWorkday(prefs.getInt("days", 31), d.getDayOfWeek().getValue());
    }

    /** Tipo de dia atípico (Feriado, Folga, Atestado) ou null. */
    String atypical(LocalDate d) {
        String v = prefs.getString("atypical_" + d, null);
        return Hours.isAtypical(v) ? v : null;
    }

    void setAtypical(LocalDate d, String type) {
        SharedPreferences.Editor e = prefs.edit();
        if (Hours.isAtypical(type)) e.putString("atypical_" + d, type);
        else e.remove("atypical_" + d);
        e.apply();
    }

    /** Dia em que se espera jornada: dia útil e não marcado como atípico. */
    boolean expectedWorkday(LocalDate d) {
        return workday(d) && atypical(d) == null;
    }

    int dayBalance(LocalDate d) {
        return Hours.dayBalance(Hours.worked(read(d)), dayTarget(d), cltTolerance());
    }

    boolean official(LocalDate d, int slot) {
        return prefs.getBoolean("ofc_" + d + "_" + slot, false);
    }

    void setOfficial(LocalDate d, int slot, boolean on) {
        SharedPreferences.Editor e = prefs.edit();
        if (on) e.putBoolean("ofc_" + d + "_" + slot, true);
        else e.remove("ofc_" + d + "_" + slot);
        e.apply();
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
                e.remove("ofc_" + d + "_" + i);
            }
        }
        if (!any || !workday(d)) {
            e.remove("target_" + d);
        } else if (atypical(d) == null) {
            e.putInt("target_" + d, dayTarget(d));
        }
        return e.commit();
    }

    SortedSet<LocalDate> dates() {
        SortedSet<LocalDate> dates = new TreeSet<>(Collections.reverseOrder());
        for (String key : prefs.getAll().keySet()) {
            try {
                if (key.startsWith("p_")) dates.add(LocalDate.parse(key.substring(2, 12)));
                else if (key.startsWith("atypical_")) dates.add(LocalDate.parse(key.substring(9, 19)));
            } catch (Exception ignored) {
            }
        }
        return dates;
    }

    String csv() {
        StringBuilder b = new StringBuilder("\uFEFFData;Entrada;Saida almoco;Retorno;Saida;Trabalhado (min);Meta (min);Saldo (min);Tipo do dia\n");
        for (LocalDate d : dates()) {
            int[] p = read(d);
            b.append(d);
            for (int v : p) b.append(';').append(v < 0 ? "" : Hours.clock(v));
            int w = Hours.worked(p);
            int t = dayTarget(d);
            String type = atypical(d);
            if (type == null) type = workday(d) ? "Dia útil" : "Dia não útil";
            b.append(';').append(w < 0 ? "" : String.valueOf(w))
                    .append(';').append(t)
                    .append(';').append(w < 0 ? "" : String.valueOf(dayBalance(d)))
                    .append(';').append(type)
                    .append('\n');
        }
        return b.toString();
    }

    boolean restore(Map<String, Object> data) {
        SharedPreferences.Editor e = prefs.edit().clear();
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            Object v = entry.getValue();
            if (v instanceof Integer) e.putInt(entry.getKey(), (Integer) v);
            else if (v instanceof Boolean) e.putBoolean(entry.getKey(), (Boolean) v);
            else if (v instanceof String) e.putString(entry.getKey(), (String) v);
            else if (v instanceof Long) e.putLong(entry.getKey(), (Long) v);
            else if (v instanceof Float) e.putFloat(entry.getKey(), (Float) v);
        }
        return e.commit();
    }
}
