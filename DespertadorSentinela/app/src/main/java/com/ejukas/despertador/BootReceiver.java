package com.ejukas.despertador;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Reagenda tudo depois de reiniciar o celular ou mudar a hora. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context ctx, Intent intent) {
        AlarmScheduler.rescheduleAll(ctx);
    }
}
