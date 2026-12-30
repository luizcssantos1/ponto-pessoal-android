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
        if (!prefs.contains("locality")) {
            boolean existing = !prefs.getAll().isEmpty();
            prefs.edit().putString("locality", existing ? HolidayCalendar.MARINGA : "Brasil").apply();
        }
        freezeLegacyTargets();
    }

    int target() {
        return prefs.getInt("target", 480);
    }

    // Preserve the effective balance of all existing dates before applying the calendar.
    private void freezeLegacyTargets() {
        if (prefs.getBoolean("holiday_targets_v1", false)) return;
        SharedPreferences.Editor e = prefs.edit();
        int days = prefs.getInt("days", 31);
        for (LocalDate d : dates()) {
            Integer saved = frozenTarget(d);
            int prior = Hours.dayTarget(target(), saved, Hours.isWorkday(days, d.getDayOfWeek().getValue()));
            e.putInt("target_" + d, prior);
        }
        e.putBoolean("holiday_targets_v1", true).commit();
    }

    private Integer frozenTarget(LocalDate d) {
        return prefs.contains("target_" + d) ? prefs.getInt("target_" + d, target()) : null;
    }

    int dayTarget(LocalDate d) {
        return HolidayCalendar.target(target(), frozenTarget(d), plannedWorkday(d));
    }

    boolean nationalHolidays() { return prefs.getBoolean("holidays_national", true); }
    String locality() { return prefs.getString("locality", HolidayCalendar.MARINGA); }
    boolean maringaHolidays() { return HolidayCalendar.MARINGA.equals(locality()) && prefs.getBoolean("holidays_maringa", true); }
    void setLocality(String value) { prefs.edit().putString("locality",value).apply(); }

    Map<java.time.MonthDay,String> annualHolidays() {
        Map<java.time.MonthDay,String> result = new TreeMap<>();
        for (Map.Entry<String,?> item : prefs.getAll().entrySet()) {
            if (!item.getKey().startsWith("annual_holiday_") || !(item.getValue() instanceof String)) continue;
            try { result.put(java.time.MonthDay.parse("--" + item.getKey().substring(15)), (String)item.getValue()); }
            catch (java.time.format.DateTimeParseException ignored) {}
        }
        return result;
    }

    Map<LocalDate,String> holidays(int year) {
        return HolidayCalendar.withAnnual(year,nationalHolidays(),maringaHolidays(),annualHolidays());
    }

    void setAnnualHoliday(java.time.MonthDay day,String name) {
        prefs.edit().putString("annual_holiday_" + day.toString().substring(2),name).apply();
    }
    void removeAnnualHoliday(java.time.MonthDay day) {
        prefs.edit().remove("annual_holiday_" + day.toString().substring(2)).apply();
    }
    int holidayOverride(LocalDate d) { return prefs.getInt("holiday_override_" + d, HolidayCalendar.AUTO); }

    boolean setHolidayOverride(LocalDate d, int mode, boolean requiresLaunch) {
        if (Hours.hasAny(read(d))) return false;
        if (mode < HolidayCalendar.AUTO || mode > HolidayCalendar.WORK) return false;
        SharedPreferences.Editor e = prefs.edit();
        if (mode == HolidayCalendar.AUTO) e.remove("holiday_override_" + d);
        else e.putInt("holiday_override_" + d, mode);
        String key = "leave_launch_" + d;
        if (mode == HolidayCalendar.OFF && requiresLaunch) {
            if (!prefs.contains(key)) e.putBoolean(key, false);
        } else {
            e.remove(key);
        }
        return e.commit();
    }

    boolean leaveRequiresLaunch(LocalDate d) {
        return holidayOverride(d) == HolidayCalendar.OFF && prefs.contains("leave_launch_" + d);
    }

    boolean leaveLaunched(LocalDate d) {
        return leaveRequiresLaunch(d) && prefs.getBoolean("leave_launch_" + d, false);
    }

    boolean setLeaveLaunched(LocalDate d, boolean done) {
        if (!leaveRequiresLaunch(d) || done && d.isAfter(LocalDate.now())) return false;
        return prefs.edit().putBoolean("leave_launch_" + d, done).commit();
    }

    SortedSet<LocalDate> leaveLaunchDates() {
        SortedSet<LocalDate> result = new TreeSet<>();
        for (String key : prefs.getAll().keySet()) {
            if (!key.startsWith("leave_launch_")) continue;
            try {
                LocalDate d = LocalDate.parse(key.substring("leave_launch_".length()));
                if (leaveRequiresLaunch(d)) result.add(d);
            } catch (java.time.format.DateTimeParseException ignored) {}
        }
        return result;
    }

    List<LocalDate> pendingLeaveLaunches() {
        List<LocalDate> pending = new ArrayList<>();
        for (LocalDate d : leaveLaunchDates()) if (!leaveLaunched(d)) pending.add(d);
        return pending;
    }

    String holidayName(LocalDate d) {
        return holidays(d.getYear()).get(d);
    }

    String calendarLabel(LocalDate d) {
        String name=holidayName(d);
        int mode=holidayOverride(d);
        if (mode==HolidayCalendar.WORK) return name==null ? "Dia útil personalizado" : name + " · expediente confirmado";
        if (mode==HolidayCalendar.OFF) {
            String title = name==null ? "Folga personalizada" : name + " · folga confirmada";
            if (leaveRequiresLaunch(d)) return title + (leaveLaunched(d) ? " · lançada" : " · lançamento pendente");
            return title;
        }
        if (name!=null && dayTarget(d)>0) return name + " · meta já registrada";
        if (name!=null) return name + " · feriado";
        return null;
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

    boolean alarmSound() {
        return prefs.getBoolean("alarm_sound", false);
    }

    void setAlarmSound(boolean enabled) {
        prefs.edit().putBoolean("alarm_sound", enabled).apply();
    }

    String themeMode() {
        return ThemeMode.normalize(prefs.getString(ThemeMode.PREF_KEY, ThemeMode.SYSTEM));
    }

    void setThemeMode(String mode) {
        prefs.edit().putString(ThemeMode.PREF_KEY, ThemeMode.normalize(mode)).apply();
    }

    private boolean plannedWorkday(LocalDate d) {
        return HolidayCalendar.workday(d,prefs.getInt("days",31),holidays(d.getYear()),holidayOverride(d));
    }

    boolean workday(LocalDate d) {
        Integer frozen=frozenTarget(d);
        return frozen!=null ? frozen>0 : plannedWorkday(d);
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
        if (any) {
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

    // Only a validated snapshot reaches this method. Replace managed keys in one transaction.
    boolean restoreSnapshot(Map<String,Object> values) {
        SharedPreferences.Editor edit=prefs.edit();
        for(String key:prefs.getAll().keySet()) if(BackupCodec.managed(key))edit.remove(key);
        for(Map.Entry<String,Object> entry:values.entrySet()) {
            Object value=entry.getValue();
            if(value instanceof Integer)edit.putInt(entry.getKey(),(Integer)value);
            else if(value instanceof Boolean)edit.putBoolean(entry.getKey(),(Boolean)value);
            else edit.putString(entry.getKey(),(String)value);
        }
        edit.remove("leave_followup_last_attempt");
        return edit.commit();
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
