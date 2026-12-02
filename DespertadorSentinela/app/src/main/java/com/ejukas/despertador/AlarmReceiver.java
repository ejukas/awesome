package com.ejukas.despertador;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Recebe o disparo do AlarmManager e inicia o serviço que toca a sirene. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        int id = intent.getIntExtra(AlarmScheduler.EXTRA_ID, 0);
        boolean snooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE, false);
        Alarm a = AlarmStore.get(ctx, id);
        if (a == null) return;

        if (!snooze) {
            if (a.days == 0) {
                a.enabled = false; // alarme de uma vez só
                AlarmStore.put(ctx, a);
            } else {
                AlarmScheduler.schedule(ctx, a); // próxima ocorrência
            }
        }

        Intent s = new Intent(ctx, AlarmService.class);
        s.setAction(AlarmService.ACTION_START);
        s.putExtra(AlarmScheduler.EXTRA_ID, id);
        ctx.startForegroundService(s);
    }
}
