package br.com.pontopessoal;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;

public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL = "ponto_lembretes";

    static PendingIntent pending(Context c, int i, LocalDate d) {
        Intent in = new Intent(c, ReminderReceiver.class).putExtra("slot", i);
        if (d != null) in.putExtra("date", d.toString());
        return PendingIntent.getBroadcast(c, 100 + i, in, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    static void channel(Context c) {
        NotificationManager n = c.getSystemService(NotificationManager.class);
        n.createNotificationChannel(new NotificationChannel(CHANNEL, "Lembretes de ponto", NotificationManager.IMPORTANCE_HIGH));
        AlarmRingService.ensureChannels(c);
    }

    static void scheduleAll(Context c) {
        for (int i = 0; i < 4; i++) schedule(c, i);
        LeaveReminder.schedule(c);
    }

    static void schedule(Context c, int i) {
        schedule(c, i, LocalDate.now());
    }

    static void schedule(Context c, int i, LocalDate minDate) {
        Store s = new Store(c);
        AlarmManager a = c.getSystemService(AlarmManager.class);
        a.cancel(pending(c, i, null));
        if (!s.reminders() || i == 1) return;
        ZonedDateTime now = ZonedDateTime.now();
        boolean useAlarmClock = ReminderPolicy.shouldRingAlarm(i, s.alarmSound());
        if (i == 2) {
            LocalDate d = now.toLocalDate();
            if (d.isBefore(minDate)) return;
            int[] p = s.read(d);
            int m = Hours.expectedReturn(p, s.lunchDuration());
            if (!Hours.lunchActive(p) || m < 0) return;
            ZonedDateTime at = d.atTime(m / 60, m % 60).atZone(now.getZone());
            if (at.isAfter(now)) setAlarm(c, a, pending(c, i, d), at.toInstant().toEpochMilli(), useAlarmClock);
            return;
        }
        int scheduled = s.schedule(i);
        for (int offset = 0; offset <= 366; offset++) {
            LocalDate d = now.toLocalDate().plusDays(offset);
            if (d.isBefore(minDate) || !s.workday(d)) continue;
            int[] p = s.read(d);
            if (p[i] >= 0) continue;
            int m = i == 3 ? ReminderPolicy.exitMinute(p, s.dayTarget(d), scheduled) : scheduled;
            if (m < 0) continue;
            ZonedDateTime at = d.atTime(m / 60, m % 60).atZone(now.getZone());
            if (!at.isAfter(now)) continue;
            PendingIntent pi = pending(c, i, d);
            setAlarm(c, a, pi, at.toInstant().toEpochMilli(), useAlarmClock);
            return;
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

    static void setAlarm(Context c, AlarmManager a, PendingIntent pi, long ms, boolean alarmClock) {
        if (alarmClock && (Build.VERSION.SDK_INT < 31 || a.canScheduleExactAlarms())) {
            try {
                Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                PendingIntent show = PendingIntent.getActivity(c, 199, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                a.setAlarmClock(new AlarmManager.AlarmClockInfo(ms, show), pi);
                return;
            } catch (SecurityException ignored) {
                // Fallback abaixo.
            }
        }
        setAlarm(a, pi, ms);
    }

    @Override
    public void onReceive(Context c, Intent intent) {
        if (intent == null) return;
        if (AlarmRingService.ACTION_STOP.equals(intent.getAction())) {
            AlarmRingService.stop(c);
            return;
        }
        int i = intent.getIntExtra("slot", -1);
        if (i < 0 || i > 3 || i == 1) return;
        Store s = new Store(c);
        LocalDate d = LocalDate.now();
        int[] p = s.read(d);
        boolean eligible = i == 2 ? Hours.lunchActive(p)
                : i == 3 ? ReminderPolicy.shouldNotifyExit(p, s.dayTarget(d), s.workday(d))
                : s.workday(d);
        boolean notifiedToday = false;
        if (s.reminders() && eligible && d.toString().equals(intent.getStringExtra("date")) && p[i] < 0) {
            postNotification(c, i, false);
            notifiedToday = true;
        }
        schedule(c, i, notifiedToday ? d.plusDays(1) : d);
    }

    static boolean channelEnabled(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        NotificationChannel existing = nm.getNotificationChannel(CHANNEL);
        return existing != null && existing.getImportance() != NotificationManager.IMPORTANCE_NONE;
    }

    static String postNotification(Context c, int slot, boolean test) {
        return postNotification(c, slot, test, true);
    }

    // Shared production and QA delivery path: same channel, icon, importance and tap behavior.
    // Test IDs and messages are separate from actual reminders.
    static String postNotification(Context c, int slot, boolean test, boolean allowAlarm) {
        if (!DevTestPolicy.validSlot(slot) || slot == DevTestPolicy.LEAVE) return "Tipo de lembrete inválido.";
        channel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                != android.content.pm.PackageManager.PERMISSION_GRANTED) return "Bloqueado: permissão de notificação.";
        if (!nm.areNotificationsEnabled()) return "Bloqueado: notificações do aplicativo desativadas.";
        if (!channelEnabled(c)) return "Bloqueado: canal de lembretes desativado.";

        Store s = new Store(c);
        String baseTitle = slot == 2 ? "Seu intervalo terminou" : "Hora de bater o ponto";
        String title = test ? "[TESTE] " + baseTitle : baseTitle;
        String message;
        if (test) {
            message = Hours.LABELS[slot] + " • Simulação, nenhum ponto registrado.";
        } else if (slot == 3) {
            LocalDate today = LocalDate.now();
            message = ReminderPolicy.exitMessage(s.read(today), s.dayTarget(today));
        } else {
            message = Hours.LABELS[slot] + " • Registre no sistema da empresa.";
        }

        boolean useAlarm = allowAlarm && ReminderPolicy.shouldRingAlarm(slot, s.alarmSound());
        if (useAlarm) {
            if (AlarmRingService.start(c, slot, title, message, test)) {
                return "Alarme sonoro iniciado. Toque em \"Parar alarme\" para silenciar.";
            }
            // Fallback se o Android bloquear serviço em segundo plano: notificação no canal com som de alarme.
            Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification fallback = new Notification.Builder(c, AlarmRingService.CHANNEL_FALLBACK)
                    .setSmallIcon(R.drawable.ic_clock)
                    .setContentTitle(title)
                    .setContentText(message)
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setContentIntent(tap)
                    .setAutoCancel(true)
                    .build();
            try {
                nm.notify(test ? DevTestPolicy.notificationId(slot) : 200 + slot, fallback);
                return "Notificação com som de alarme enviada ao Android (alarme contínuo bloqueado em segundo plano; confira alarmes exatos).";
            } catch (SecurityException e) {
                return "Bloqueado: Android recusou a notificação.";
            }
        }

        Intent open = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, CHANNEL)
                .setSmallIcon(R.drawable.ic_clock)
                .setContentTitle(title)
                .setContentText(message)
                .setContentIntent(tap)
                .setAutoCancel(true)
                .build();
        try {
            nm.notify(test ? DevTestPolicy.notificationId(slot) : 200 + slot, n);
            return "Solicitação de notificação enviada ao Android. Confira a entrega na barra de notificações.";
        } catch (SecurityException e) {
            return "Bloqueado: Android recusou a notificação.";
        }
    }
}
