package br.com.pontopessoal;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.drawable.Icon;
import android.media.*;
import android.net.Uri;
import android.os.*;

/**
 * Serviço curto (shortService) que toca o som de alarme do aparelho (USAGE_ALARM) e vibra
 * continuamente até o usuário clicar em "Parar alarme", abrir o app ou atingir o limite de 60 s.
 */
public class AlarmRingService extends Service {
    static final String CHANNEL_RING = "ponto_alarmes_ativos";
    static final String CHANNEL_FALLBACK = "ponto_alarmes_som";
    static final String ACTION_START = "br.com.pontopessoal.ALARM_START";
    static final String ACTION_STOP = "br.com.pontopessoal.ALARM_STOP";
    static final String EXTRA_STOP_ALARM = "stop_alarm";
    static final int NOTIFICATION_ID = 290;
    private static final int STOP_REQ = 291;
    private static final int OPEN_REQ = 292;

    private static volatile boolean ringing;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private MediaPlayer player;
    private Vibrator vibrator;
    private AudioManager audioManager;
    private AudioFocusRequest focusRequest;
    private int activeSlot = -1;
    private boolean activeTest;
    private final Runnable autoStop = () -> stopAlarm(true);

    static boolean isRinging() {
        return ringing;
    }

    static void ensureChannels(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        // Canal do alarme ativo: silencioso para não duplicar o áudio tocado pelo MediaPlayer.
        NotificationChannel active = new NotificationChannel(CHANNEL_RING, "Alarme de ponto (ativo)", NotificationManager.IMPORTANCE_HIGH);
        active.setSound(null, null);
        active.enableVibration(false);
        active.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(active);

        // Canal de fallback (quando o Android bloqueia início de serviço em segundo plano).
        NotificationChannel fallback = new NotificationChannel(CHANNEL_FALLBACK, "Alarme de ponto (som)", NotificationManager.IMPORTANCE_HIGH);
        Uri alarmUri = resolveAlarmUri();
        if (alarmUri != null) {
            fallback.setSound(alarmUri, alarmAudioAttributes());
        }
        fallback.enableVibration(true);
        fallback.setVibrationPattern(new long[]{0, 600, 400, 600, 400, 600});
        fallback.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(fallback);
    }

    static boolean start(Context c, int slot, String title, String message, boolean test) {
        ensureChannels(c);
        Intent intent = new Intent(c, AlarmRingService.class)
                .setAction(ACTION_START)
                .putExtra("slot", slot)
                .putExtra("title", title)
                .putExtra("message", message)
                .putExtra("test", test);
        try {
            c.startForegroundService(intent);
            return true;
        } catch (RuntimeException e) {
            return false;
        }
    }

    static void stop(Context c) {
        ringing = false;
        try {
            c.stopService(new Intent(c, AlarmRingService.class));
        } catch (RuntimeException ignored) {}
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) nm.cancel(NOTIFICATION_ID);
    }

    private static AudioAttributes alarmAudioAttributes() {
        return new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
    }

    private static Uri resolveAlarmUri() {
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        return uri;
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent == null || ACTION_STOP.equals(intent.getAction())) {
            stopAlarm(false);
            return START_NOT_STICKY;
        }
        ensureChannels(this);
        activeSlot = intent.getIntExtra("slot", -1);
        activeTest = intent.getBooleanExtra("test", false);
        String title = intent.getStringExtra("title");
        String message = intent.getStringExtra("message");
        if (title == null) title = "Alarme de ponto";
        if (message == null) message = "Hora de registrar o ponto.";

        Notification notification = buildNotification(title, message);
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SHORT_SERVICE);
            } else {
                startForeground(NOTIFICATION_ID, notification);
            }
        } catch (RuntimeException e) {
            stopAlarm(false);
            return START_NOT_STICKY;
        }

        stopPlayback();
        ringing = true;
        startAudio();
        startVibration();
        handler.removeCallbacks(autoStop);
        handler.postDelayed(autoStop, ReminderPolicy.AUTO_STOP_MS);
        return START_NOT_STICKY;
    }

    @Override
    public void onTimeout(int startId) {
        stopAlarm(true);
    }

    private Notification buildNotification(String title, String message) {
        Intent open = new Intent(this, MainActivity.class)
                .putExtra(EXTRA_STOP_ALARM, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent openPi = PendingIntent.getActivity(this, OPEN_REQ, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, ReminderReceiver.class).setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getBroadcast(this, STOP_REQ, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Action stopAction = new Notification.Action.Builder(
                Icon.createWithResource(this, R.drawable.ic_clock), "Parar alarme", stopPi).build();

        return new Notification.Builder(this, CHANNEL_RING)
                .setSmallIcon(R.drawable.ic_clock)
                .setContentTitle(title)
                .setContentText(message)
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setContentIntent(openPi)
                .setDeleteIntent(stopPi)
                .addAction(stopAction)
                .build();
    }

    private void startAudio() {
        Uri uri = resolveAlarmUri();
        if (uri == null) return;
        try {
            audioManager = getSystemService(AudioManager.class);
            if (audioManager != null) {
                focusRequest = new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                        .setAudioAttributes(alarmAudioAttributes())
                        .setOnAudioFocusChangeListener(change -> {})
                        .build();
                audioManager.requestAudioFocus(focusRequest);
            }
            MediaPlayer mp = new MediaPlayer();
            mp.setAudioAttributes(alarmAudioAttributes());
            mp.setDataSource(this, uri);
            mp.setLooping(true);
            mp.prepare();
            mp.start();
            player = mp;
        } catch (Exception ignored) {
            releasePlayer();
        }
    }

    @SuppressWarnings("deprecation")
    private void startVibration() {
        try {
            if (Build.VERSION.SDK_INT >= 31) {
                VibratorManager vm = getSystemService(VibratorManager.class);
                vibrator = vm != null ? vm.getDefaultVibrator() : null;
            } else {
                vibrator = getSystemService(Vibrator.class);
            }
            if (vibrator == null || !vibrator.hasVibrator()) return;
            VibrationEffect effect = VibrationEffect.createWaveform(new long[]{0, 600, 400}, 0);
            if (Build.VERSION.SDK_INT >= 33) {
                VibrationAttributes attrs = new VibrationAttributes.Builder()
                        .setUsage(VibrationAttributes.USAGE_ALARM)
                        .build();
                vibrator.vibrate(effect, attrs);
            } else {
                vibrator.vibrate(effect, alarmAudioAttributes());
            }
        } catch (RuntimeException ignored) {}
    }

    private void releasePlayer() {
        if (player != null) {
            try {
                if (player.isPlaying()) player.stop();
            } catch (IllegalStateException ignored) {}
            try {
                player.release();
            } catch (RuntimeException ignored) {}
            player = null;
        }
        if (audioManager != null && focusRequest != null) {
            try {
                audioManager.abandonAudioFocusRequest(focusRequest);
            } catch (RuntimeException ignored) {}
            focusRequest = null;
        }
    }

    private void stopPlayback() {
        handler.removeCallbacks(autoStop);
        releasePlayer();
        if (vibrator != null) {
            try {
                vibrator.cancel();
            } catch (RuntimeException ignored) {}
            vibrator = null;
        }
        ringing = false;
    }

    private void stopAlarm(boolean postMissedReminder) {
        int slot = activeSlot;
        boolean test = activeTest;
        stopPlayback();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
        if (postMissedReminder && !test && DevTestPolicy.validSlot(slot) && slot != DevTestPolicy.LEAVE) {
            ReminderReceiver.postNotification(this, slot, false, false);
        }
    }

    @Override
    public void onDestroy() {
        stopPlayback();
        super.onDestroy();
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }
}
