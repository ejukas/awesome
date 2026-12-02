package com.ejukas.despertador;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/** Agenda / cancela os alarmes no sistema. */
public class AlarmScheduler {
    public static final String EXTRA_ID = "alarm_id";
    public static final String EXTRA_SNOOZE = "is_snooze";
    private static final int SNOOZE_OFFSET = 100000;

    private static PendingIntent firePending(Context ctx, int id, boolean snooze) {
        Intent i = new Intent(ctx, AlarmReceiver.class);
        i.putExtra(EXTRA_ID, id);
        i.putExtra(EXTRA_SNOOZE, snooze);
        int req = snooze ? id + SNOOZE_OFFSET : id;
        return PendingIntent.getBroadcast(ctx, req, i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void setAt(Context ctx, long when, PendingIntent pi) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        PendingIntent show = PendingIntent.getActivity(ctx, 0,
                new Intent(ctx, MainActivity.class), PendingIntent.FLAG_IMMUTABLE);
        try {
            am.setAlarmClock(new AlarmManager.AlarmClockInfo(when, show), pi);
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }

    public static void schedule(Context ctx, Alarm a) {
        cancel(ctx, a.id);
        if (!a.enabled) return;
        setAt(ctx, a.nextTrigger(System.currentTimeMillis()), firePending(ctx, a.id, false));
    }

    public static void cancel(Context ctx, int id) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        am.cancel(firePending(ctx, id, false));
        am.cancel(firePending(ctx, id, true));
    }

    public static void scheduleSnooze(Context ctx, int id, int minutes) {
        long when = System.currentTimeMillis() + minutes * 60_000L;
        setAt(ctx, when, firePending(ctx, id, true));
    }

    public static void rescheduleAll(Context ctx) {
        for (Alarm a : AlarmStore.load(ctx)) schedule(ctx, a);
    }
}
