package br.com.pontopessoal;
import android.content.*;
public class RescheduleReceiver extends BroadcastReceiver { @Override public void onReceive(Context c,Intent i){ReminderReceiver.scheduleAll(c);} }
