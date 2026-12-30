package br.com.pontopessoal;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.SystemClock;
import java.util.UUID;

/** Developer preferences, alarm and notifications are separate from Store and real reminders. */
final class DevNotifications {
    private DevNotifications() {}

    private static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences("ponto_dev_v1", Context.MODE_PRIVATE);
    }

    static boolean enabled(Context c) { return prefs(c).getBoolean("enabled", false); }

    static void setEnabled(Context c, boolean enabled) {
        prefs(c).edit().putBoolean("enabled", enabled).apply();
        if (!enabled) cancel(c, "Modo desenvolvedor desativado.");
    }

    private static Intent alarmIntent(Context c) {
        return new Intent(c, DevNotificationReceiver.class).setAction(DevTestPolicy.ACTION);
    }

    private static void cancelAlarm(Context c) {
        PendingIntent pending = PendingIntent.getBroadcast(c, DevTestPolicy.ALARM_REQUEST, alarmIntent(c),
                PendingIntent.FLAG_NO_CREATE | PendingIntent.FLAG_IMMUTABLE);
        if (pending != null) {
            c.getSystemService(AlarmManager.class).cancel(pending);
            pending.cancel();
        }
        prefs(c).edit().remove("token").remove("due").apply();
    }

    static void cancel(Context c, String message) {
        cancelAlarm(c);
        AlarmRingService.stop(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        for (int slot : new int[]{0, 2, 3, DevTestPolicy.LEAVE}) nm.cancel(DevTestPolicy.notificationId(slot));
        prefs(c).edit().putString("status", message).apply();
    }

    private static String postTest(Context c,int slot) {
        return slot == DevTestPolicy.LEAVE ? LeaveReminder.postTest(c) : ReminderReceiver.postNotification(c,slot,true);
    }

    static void sendNow(Context c, int slot) {
        if (!enabled(c) || !DevTestPolicy.validSlot(slot)) return;
        cancelAlarm(c);
        prefs(c).edit().putString("status", DevTestPolicy.label(slot) + ": " + postTest(c, slot)).apply();
    }

    static void schedule(Context c, int slot) {
        if (!enabled(c) || !DevTestPolicy.validSlot(slot)) return;
        cancelAlarm(c);
        AlarmManager alarms = c.getSystemService(AlarmManager.class);
        String token = UUID.randomUUID().toString();
        long due = SystemClock.elapsedRealtime() + DevTestPolicy.DELAY_MS;
        Intent intent = alarmIntent(c).putExtra("slot", slot).putExtra("token", token);
        PendingIntent pending = PendingIntent.getBroadcast(c, DevTestPolicy.ALARM_REQUEST, intent,
                PendingIntent.FLAG_CANCEL_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        // Persist the guard before scheduling so cancelled/stale broadcasts cannot send.
        if (!prefs(c).edit().putString("token", token).putLong("due", due)
                .putString("status", DevTestPolicy.label(slot) + ": teste agendado.").commit()) {
            pending.cancel();
            prefs(c).edit().putString("status", "Não foi possível salvar o agendamento de teste.").apply();
            return;
        }
        boolean exact = Build.VERSION.SDK_INT < 31 || alarms.canScheduleExactAlarms();
        try {
            if (exact) {
                try {
                    alarms.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, pending);
                } catch (SecurityException e) {
                    exact = false;
                    alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, pending);
                }
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, due, pending);
            }
            prefs(c).edit().putString("status", DevTestPolicy.label(slot) + ": agendado para cerca de 30 s (" +
                    (exact ? "alarme exato" : "alarme aproximado; pode atrasar") + ").").apply();
        } catch (RuntimeException e) {
            cancelAlarm(c);
            prefs(c).edit().putString("status", "Falha ao agendar: " + e.getClass().getSimpleName()).apply();
        }
    }

    static void receive(Context c, Intent intent) {
        if (!DevTestPolicy.ACTION.equals(intent.getAction())) return;
        int slot = intent.getIntExtra("slot", -1);
        String token = intent.getStringExtra("token");
        if (!DevTestPolicy.accepts(enabled(c), prefs(c).getString("token", null), token, slot)) return;
        // Consume the pending token before sending; a duplicate or stale broadcast is ignored.
        if (!prefs(c).edit().remove("token").remove("due").commit()) return;
        prefs(c).edit().putString("status", DevTestPolicy.label(slot) + ": " + postTest(c, slot)).apply();
    }

    static String status(Context c) {
        SharedPreferences p = prefs(c);
        String last = p.getString("status", "Nenhum teste executado.");
        if (!p.contains("token")) return last;
        long remaining = p.getLong("due", 0) - SystemClock.elapsedRealtime();
        return last + (remaining > 0 ? "\nRestam cerca de " + ((remaining + 999) / 1000) + " s."
                : "\nAguardando disparo pelo sistema. Pode haver atraso.");
    }
}
