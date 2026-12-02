package com.ejukas.despertador;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;

/** Serviço em primeiro plano que toca a sirene enquanto o alarme está ativo. */
public class AlarmService extends Service {
    public static final String ACTION_START = "com.ejukas.despertador.START";
    public static final String ACTION_SNOOZE = "com.ejukas.despertador.SNOOZE";
    public static final String ACTION_DISMISS = "com.ejukas.despertador.DISMISS";
    private static final String CHANNEL = "alarme_tocando";
    private static final int NOTIF_ID = 4242;
    /** Se ninguém mexer em 10 minutos, entra em soneca sozinho. */
    private static final long AUTO_SNOOZE_MS = 10 * 60_000L;

    /** Id do alarme tocando agora (0 = nenhum). Usado pela tela do alarme. */
    public static volatile int ringingId = 0;

    private SirenPlayer player;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoSnooze = () -> snooze();

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        player = new SirenPlayer(this);
        vibrator = getSystemService(Vibrator.class);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;
        if (ACTION_SNOOZE.equals(action)) {
            snooze();
        } else if (ACTION_DISMISS.equals(action)) {
            dismiss();
        } else if (ACTION_START.equals(action)) {
            int id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, 0);
            startRinging(id);
        } else {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    private void startRinging(int id) {
        Alarm a = AlarmStore.get(this, id);
        String title = "⏰ " + (a != null ? a.timeText() : "Alarme");
        String text = a != null && !a.label.isEmpty() ? a.label : "Hora de acordar (e os vizinhos também)!";

        createChannel();
        Intent full = new Intent(this, AlarmActivity.class)
                .putExtra(AlarmScheduler.EXTRA_ID, id)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_NO_USER_ACTION);
        PendingIntent fullPi = PendingIntent.getActivity(this, 1, full,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle(title)
                .setContentText(text)
                .setCategory(Notification.CATEGORY_ALARM)
                .setOngoing(true)
                .setFullScreenIntent(fullPi, true)
                .setContentIntent(fullPi)
                .addAction(new Notification.Action.Builder(null, "Soneca", servicePi(ACTION_SNOOZE, 2)).build())
                .addAction(new Notification.Action.Builder(null, "Parar", servicePi(ACTION_DISMISS, 3)).build())
                .build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
        } else {
            startForeground(NOTIF_ID, n);
        }

        ringingId = id;
        if (wakeLock == null) {
            PowerManager pm = getSystemService(PowerManager.class);
            wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "despertador:tocando");
            wakeLock.acquire(AUTO_SNOOZE_MS + 60_000L);
        }
        player.start(AlarmStore.getMaxVolume(this));
        if (vibrator != null && vibrator.hasVibrator()) {
            vibrator.vibrate(VibrationEffect.createWaveform(new long[]{0, 800, 400}, 0));
        }
        handler.removeCallbacks(autoSnooze);
        handler.postDelayed(autoSnooze, AUTO_SNOOZE_MS);

        // Se o app já estiver aberto, tenta abrir a tela do alarme direto
        try {
            startActivity(full);
        } catch (Exception ignored) {
        }
    }

    private PendingIntent servicePi(String action, int req) {
        Intent i = new Intent(this, AlarmService.class).setAction(action);
        return PendingIntent.getService(this, req, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private void snooze() {
        int id = ringingId;
        if (id != 0) {
            Alarm a = AlarmStore.get(this, id);
            int min = a != null ? a.snoozeMinutes : 5;
            AlarmScheduler.scheduleSnooze(this, id, min);
        }
        stopRinging();
    }

    private void dismiss() {
        stopRinging();
    }

    private void stopRinging() {
        ringingId = 0;
        handler.removeCallbacks(autoSnooze);
        player.stop();
        if (vibrator != null) vibrator.cancel();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        wakeLock = null;
        AlarmActivity.finishIfOpen();
        stopForeground(STOP_FOREGROUND_REMOVE);
        stopSelf();
    }

    @Override
    public void onDestroy() {
        handler.removeCallbacks(autoSnooze);
        player.stop();
        if (vibrator != null) vibrator.cancel();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }

    private void createChannel() {
        NotificationManager nm = getSystemService(NotificationManager.class);
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Alarme tocando",
                NotificationManager.IMPORTANCE_HIGH);
        ch.setSound(null, null); // o som é tocado pelo próprio app
        ch.enableVibration(false);
        ch.setBypassDnd(true);
        ch.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        nm.createNotificationChannel(ch);
    }

    public static void send(Context ctx, String action) {
        ctx.startService(new Intent(ctx, AlarmService.class).setAction(action));
    }
}
