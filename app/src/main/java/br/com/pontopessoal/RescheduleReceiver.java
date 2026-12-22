package br.com.pontopessoal;
import android.content.*;
public class RescheduleReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent i) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(i.getAction()) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(i.getAction())) {
            if (DevNotifications.enabled(c)) DevNotifications.cancel(c, "Teste anterior cancelado após reinício ou atualização.");
        }
        ReminderReceiver.scheduleAll(c);
    }
}
