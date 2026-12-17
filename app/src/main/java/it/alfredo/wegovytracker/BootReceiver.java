package it.alfredo.wegovytracker;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Riprogramma promemoria e riepilogo settimanale dopo il riavvio del telefono. */
public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context ctx, Intent intent) {
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) { ReminderReceiver.schedule(ctx); WeeklyReceiver.schedule(ctx); }
    }
}
