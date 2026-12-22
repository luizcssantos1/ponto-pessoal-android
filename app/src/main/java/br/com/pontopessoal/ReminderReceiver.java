package br.com.pontopessoal;

import android.app.*;
import android.content.*;
import android.graphics.drawable.Icon;
import android.os.Build;
import java.time.*;

public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL = "ponto_lembretes";

    static PendingIntent pending(Context c, int i, LocalDate d, boolean pre) {
        return pending(c, i, d, pre, -1);
    }

    static PendingIntent pending(Context c, int i, LocalDate d, boolean pre, int at) {
        Intent in = new Intent(c, ReminderReceiver.class).putExtra("slot", i).putExtra("pre", pre).putExtra("at", at);
        if (d != null) in.putExtra("date", d.toString());
        return PendingIntent.getBroadcast(c, (pre ? 110 : 100) + i, in,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void channel(Context c) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel(CHANNEL, "Lembretes de ponto", NotificationManager.IMPORTANCE_HIGH));
    }

    static void scheduleAll(Context c) {
        for (int i = 0; i < 4; i++) schedule(c, i);
        PontoWidget.updateAll(c);
    }

    /** Horário do lembrete principal do slot, ou null se não houver. */
    static ZonedDateTime nextTime(Store s, int i, ZonedDateTime now) {
        if (i == 2) {
            LocalDate d = now.toLocalDate();
            int[] p = s.read(d);
            int m = Hours.expectedReturn(p, s.lunchDuration());
            if (!Hours.lunchActive(p) || m < 0) return null;
            return d.atTime(m / 60, m % 60).atZone(now.getZone());
        }
        if (i != 0 && i != 3) return null;
        for (int offset = 0; offset <= 7; offset++) {
            LocalDate d = now.toLocalDate().plusDays(offset);
            if (!s.expectedWorkday(d)) continue;
            int[] p = s.read(d);
            if (p[i] >= 0) continue;
            int m = s.schedule(i);
            if (i == 3) {
                int exit = Hours.expectedExit(p, s.dayTarget(d));
                if (exit >= 0) m = exit;
            }
            ZonedDateTime at = d.atTime(m / 60, m % 60).atZone(now.getZone());
            if (at.isAfter(now)) return at;
        }
        return null;
    }

    static void schedule(Context c, int i) {
        Store s = new Store(c);
        AlarmManager a = c.getSystemService(AlarmManager.class);
        a.cancel(pending(c, i, null, false));
        a.cancel(pending(c, i, null, true));
        if (!s.reminders() || i == 1) return;
        ZonedDateTime now = ZonedDateTime.now();
        ZonedDateTime at = nextTime(s, i, now);
        if (at == null) return;
        LocalDate d = at.toLocalDate();
        int atMin = at.getHour() * 60 + at.getMinute();
        if (at.isAfter(now)) setAlarm(a, pending(c, i, d, false, atMin), at.toInstant().toEpochMilli());
        int lead = s.leadMinutes();
        if (lead > 0 && (i == 2 || i == 3)) {
            ZonedDateTime pre = at.minusMinutes(lead);
            if (pre.isAfter(now)) setAlarm(a, pending(c, i, d, true, atMin), pre.toInstant().toEpochMilli());
        }
    }

    static void setAlarm(AlarmManager a, PendingIntent pi, long ms) {
        try {
            if (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms()) a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi);
            else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi);
        } catch (SecurityException e) {
            a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ms, pi);
        }
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        int i = intent.getIntExtra("slot", -1);
        if (i < 0 || i > 3 || i == 1) return;
        boolean pre = intent.getBooleanExtra("pre", false);
        Store s = new Store(c);
        LocalDate d = LocalDate.now();
        int[] p = s.read(d);
        boolean relevant = i == 2 ? Hours.lunchActive(p) : s.expectedWorkday(d);
        if (s.reminders() && relevant && d.toString().equals(intent.getStringExtra("date")) && p[i] < 0) {
            channel(c);
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String title, text;
            if (pre) {
                int atMin = intent.getIntExtra("at", -1);
                String when = atMin >= 0 ? Hours.clock(atMin) : "";
                title = i == 2 ? "Seu intervalo termina em breve" : "Sua saída prevista está chegando";
                text = (i == 2 ? "Retorno previsto às " : "Saída prevista às ") + when + " • Prepare-se.";
            } else {
                title = i == 2 ? "Seu intervalo terminou" : "Hora de bater o ponto";
                text = Hours.LABELS[i] + " • Registre no sistema da empresa.";
            }
            Notification.Builder b = new Notification.Builder(c, CHANNEL).setSmallIcon(R.drawable.ic_clock)
                    .setContentTitle(title).setContentText(text).setContentIntent(tap).setAutoCancel(true);
            Intent official = OfficialShortcut.intent(c, s);
            if (official != null) {
                PendingIntent op = PendingIntent.getActivity(c, 300 + i, official,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                b.addAction(new Notification.Action.Builder(Icon.createWithResource(c, R.drawable.ic_clock),
                        "Abrir ponto oficial", op).build());
            }
            if (Build.VERSION.SDK_INT < 33 || c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                c.getSystemService(NotificationManager.class).notify((pre ? 210 : 200) + i, b.build());
            }
        }
        if (!pre) schedule(c, i);
        PontoWidget.updateAll(c);
    }
}
