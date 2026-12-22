package br.com.pontopessoal;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public final class DevNotificationReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        DevNotifications.receive(context, intent);
    }
}
