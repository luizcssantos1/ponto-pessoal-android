package br.com.pontopessoal;
import android.app.*;
import android.content.*;
import android.os.Build;
import java.time.*;
public class ReminderReceiver extends BroadcastReceiver {
    static final String CHANNEL="ponto_lembretes";
    static PendingIntent pending(Context c,int i,LocalDate d){Intent in=new Intent(c,ReminderReceiver.class).putExtra("slot",i);if(d!=null)in.putExtra("date",d.toString());return PendingIntent.getBroadcast(c,100+i,in,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);}
    static void channel(Context c){NotificationManager n=c.getSystemService(NotificationManager.class);n.createNotificationChannel(new NotificationChannel(CHANNEL,"Lembretes de ponto",NotificationManager.IMPORTANCE_HIGH));}
    static void scheduleAll(Context c){for(int i=0;i<4;i++)schedule(c,i);}
    static void schedule(Context c,int i){Store s=new Store(c);AlarmManager a=c.getSystemService(AlarmManager.class);a.cancel(pending(c,i,null));if(!s.reminders()||i==1)return;ZonedDateTime now=ZonedDateTime.now();
        if(i==2){LocalDate d=now.toLocalDate();int[] p=s.read(d);int m=Hours.expectedReturn(p,s.lunchDuration());if(!Hours.lunchActive(p)||m<0)return;ZonedDateTime at=d.atTime(m/60,m%60).atZone(now.getZone());if(at.isAfter(now))setAlarm(a,pending(c,i,d),at.toInstant().toEpochMilli());return;}
        int m=s.schedule(i);for(int offset=0;offset<=7;offset++){LocalDate d=now.toLocalDate().plusDays(offset);if(!s.workday(d))continue;ZonedDateTime at=d.atTime(m/60,m%60).atZone(now.getZone());if(!at.isAfter(now)||s.read(d)[i]>=0)continue;PendingIntent pi=pending(c,i,d);long ms=at.toInstant().toEpochMilli();setAlarm(a,pi,ms);return;}}
    static void setAlarm(AlarmManager a,PendingIntent pi,long ms){try{if(Build.VERSION.SDK_INT<31||a.canScheduleExactAlarms())a.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,ms,pi);else a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,ms,pi);}catch(SecurityException e){a.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,ms,pi);}}
    @Override public void onReceive(Context c,Intent intent){int i=intent.getIntExtra("slot",-1);if(i<0||i>3||i==1)return;Store s=new Store(c);LocalDate d=LocalDate.now();if(s.reminders()&&(i==2?Hours.lunchActive(s.read(d)):s.workday(d))&&d.toString().equals(intent.getStringExtra("date"))&&s.read(d)[i]<0){channel(c);Intent open=new Intent(c,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP);PendingIntent tap=PendingIntent.getActivity(c,0,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);Notification n=new Notification.Builder(c,CHANNEL).setSmallIcon(R.drawable.ic_clock).setContentTitle(i==2?"Seu intervalo terminou":"Hora de bater o ponto").setContentText(Hours.LABELS[i]+" • Registre no sistema da empresa.").setContentIntent(tap).setAutoCancel(true).build();if(Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED)c.getSystemService(NotificationManager.class).notify(200+i,n);}schedule(c,i);}
}
