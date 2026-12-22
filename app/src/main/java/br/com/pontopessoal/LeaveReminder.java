package br.com.pontopessoal;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;

/** Real leave follow-up, isolated from punch and developer alarms. */
public final class LeaveReminder extends BroadcastReceiver {
    private static final int ALARM_ID=9400, OPEN_ID=9401, NOTICE_ID=9402;
    private static final String ACTION="br.com.pontopessoal.LEAVE_FOLLOWUP";
    static final String CHANNEL="ponto_folgas";
    private static final String LAST_ATTEMPT="leave_followup_last_attempt";

    private static PendingIntent alarm(Context c) {
        return PendingIntent.getBroadcast(c,ALARM_ID,new Intent(c,LeaveReminder.class).setAction(ACTION),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static LocalDate lastAttempt(Store s) {
        try { return LocalDate.parse(s.prefs.getString(LAST_ATTEMPT,"")); }
        catch (java.time.format.DateTimeParseException e) { return null; }
    }

    static void cancelNotice(Context c) {
        c.getSystemService(NotificationManager.class).cancel(NOTICE_ID);
    }

    static void schedule(Context c) {
        Store s=new Store(c);
        AlarmManager a=c.getSystemService(AlarmManager.class);
        PendingIntent pi=alarm(c);
        a.cancel(pi);
        if (!s.reminders()) { cancelNotice(c); return; }
        List<LocalDate> pending=s.pendingLeaveLaunches();
        if (pending.isEmpty()) { cancelNotice(c); return; }
        ZonedDateTime now=ZonedDateTime.now();
        ZonedDateTime next=LeavePolicy.next(pending,now,s.schedule(0),lastAttempt(s));
        if (next!=null) ReminderReceiver.setAlarm(a,pi,next.toInstant().toEpochMilli());
    }

    @Override public void onReceive(Context c,Intent intent) {
        if (!ACTION.equals(intent.getAction())) return;
        Store s=new Store(c);
        LocalDate today=LocalDate.now();
        List<LocalDate> due=LeavePolicy.due(s.pendingLeaveLaunches(),today);
        if (s.reminders() && !due.isEmpty() && !today.equals(lastAttempt(s))) {
            // Save attempt before notifying to avoid duplicate broadcasts after process restart.
            // If permission is blocked, the task remains visible and retries on the next day.
            if (s.prefs.edit().putString(LAST_ATTEMPT,today.toString()).commit()) post(c,due,false);
        }
        schedule(c);
    }

    static void channel(Context c) {
        c.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(CHANNEL,"Lançamentos de folga",NotificationManager.IMPORTANCE_HIGH));
    }

    static boolean channelEnabled(Context c) {
        NotificationChannel channel=c.getSystemService(NotificationManager.class).getNotificationChannel(CHANNEL);
        return channel!=null && channel.getImportance()!=NotificationManager.IMPORTANCE_NONE;
    }

    static String postTest(Context c) {
        return post(c,Collections.singletonList(LocalDate.now().minusDays(1)),true);
    }

    private static String post(Context c,List<LocalDate> due,boolean test) {
        NotificationManager nm=c.getSystemService(NotificationManager.class);
        channel(c);
        if (Build.VERSION.SDK_INT>=33 && c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) return "Bloqueado: permissão de notificação.";
        if (!nm.areNotificationsEnabled() || !channelEnabled(c)) return "Bloqueado: notificações ou canal de folgas desativado.";
        Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent tap=PendingIntent.getActivity(c,OPEN_ID,open,PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        DateTimeFormatter format=DateTimeFormatter.ofPattern("dd/MM/yyyy",Locale.forLanguageTag("pt-BR"));
        String summary=due.size()==1 ? "Folga de "+due.get(0).format(format)+" pendente." : due.size()+" folgas pendentes de lançamento.";
        StringBuilder details=new StringBuilder(test ? "Simulação: nenhuma folga ou pendência foi alterada." : "Lance no sistema da empresa e confirme no Ponto Pessoal.");
        for (LocalDate d:due) details.append("\n• ").append(d.format(format));
        Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_clock)
                .setContentTitle(test ? "[TESTE] Lançar folga na empresa" : "Lançar folga na empresa").setContentText(test ? "Simulação de lançamento de folga." : summary)
                .setStyle(new Notification.BigTextStyle().bigText(details.toString()))
                .setContentIntent(tap).setAutoCancel(true).build();
        try {
            nm.notify(test ? DevTestPolicy.notificationId(DevTestPolicy.LEAVE) : NOTICE_ID,n);
            return "Solicitação enviada ao Android. Confira a notificação.";
        } catch (SecurityException e) { return "Bloqueado: Android recusou a notificação."; }
    }
}
