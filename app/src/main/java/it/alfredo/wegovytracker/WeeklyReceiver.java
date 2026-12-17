package it.alfredo.wegovytracker;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;

import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;

/**
 * Appuntamento della domenica sera (19:00): riepilogo della settimana in notifica
 * e backup automatico nel file scelto dall'utente.
 */
public class WeeklyReceiver extends BroadcastReceiver {
    private static final String CHANNEL = "settimana";
    static final String EXTRA_TAB = "tab", EXTRA_WEEK = "weekReview";
    static final long WEEK_MS = 7L * 24 * 3600 * 1000;

    @Override public void onReceive(Context ctx, Intent intent) {
        PendingResult pr = goAsync();
        new Thread(() -> {
            try {
                SharedPreferences p = ctx.getSharedPreferences(ReminderReceiver.PREFS, Context.MODE_PRIVATE);
                if (p.getBoolean("weeklyOn", true)) notifySummary(ctx);
                runBackupIfDue(ctx, false);
            } finally {
                schedule(ctx);
                pr.finish();
            }
        }).start();
    }

    static void notifySummary(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        String text = summary(new Db(ctx), Util.today());
        if (text == null) return; // settimana senza dati: niente notifica
        nm.createNotificationChannel(new NotificationChannel(CHANNEL, "Riepilogo settimanale", NotificationManager.IMPORTANCE_DEFAULT));
        Intent open = new Intent(ctx, MainActivity.class)
                .putExtra(EXTRA_TAB, "ia").putExtra(EXTRA_WEEK, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(ctx, 2, open, PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(ctx, CHANNEL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle("La tua settimana")
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text + "\nTocca per il consiglio dell'IA sulla settimana."))
                .setContentIntent(pi).setAutoCancel(true).build();
        try { nm.notify(43, n); } catch (SecurityException ignored) { }
    }

    /** Testo breve con i numeri degli ultimi 7 giorni, o null se non c'è niente. */
    static String summary(Db db, String today) {
        String from = Util.addDays(today, -6);
        List<String> parts = new ArrayList<>();
        // peso: ultimo valore prima della settimana (o il primo dentro) contro l'ultimo
        Db.Weight before = null, first = null, last = null;
        for (Db.Weight w : db.weights()) {
            if (w.date.compareTo(from) < 0) before = w;
            else if (w.date.compareTo(today) <= 0) { if (first == null) first = w; last = w; }
        }
        Db.Weight start = before != null ? before : first;
        if (last != null && start != null && start != last)
            parts.add("Peso " + Util.fmtSigned1(last.kg - start.kg) + " kg (" + Util.fmt1(last.kg) + " kg)");
        else if (last != null) parts.add("Peso " + Util.fmt1(last.kg) + " kg");
        // pasti: media sui giorni registrati
        java.util.Map<String, double[]> days = new java.util.HashMap<>();
        for (Db.Meal m : db.meals()) {
            String d = m.datetime.substring(0, 10);
            if (d.compareTo(from) < 0 || d.compareTo(today) > 0) continue;
            double[] a = days.computeIfAbsent(d, k -> new double[2]);
            a[0] += m.kcal; a[1] += m.protein;
        }
        if (!days.isEmpty()) {
            double k = 0, pr = 0;
            for (double[] a : days.values()) { k += a[0]; pr += a[1]; }
            parts.add("media " + Math.round(k / days.size()) + " kcal e " + Math.round(pr / days.size()) + " g di proteine al giorno");
        }
        int inj = 0;
        for (Db.Injection i : db.injections()) {
            String d = i.datetime.substring(0, 10);
            if (d.compareTo(from) >= 0 && d.compareTo(today) <= 0) inj++;
        }
        if (inj > 0) parts.add(inj == 1 ? "iniezione fatta" : inj + " iniezioni");
        if (parts.isEmpty()) return null;
        String s = String.join(", ", parts) + ".";
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }

    // ---------- backup automatico ----------

    /** Scrive il backup nel file scelto se è passata una settimana (o subito se force). Ritorna true se fatto. */
    static boolean runBackupIfDue(Context ctx, boolean force) {
        SharedPreferences p = ctx.getSharedPreferences(ReminderReceiver.PREFS, Context.MODE_PRIVATE);
        String uri = p.getString("autoBackupUri", "");
        if (uri.isEmpty()) return false;
        long lastOk = p.getLong("autoBackupLast", 0);
        if (!force && System.currentTimeMillis() - lastOk < WEEK_MS - 3600_000L) return false;
        try (OutputStream os = ctx.getContentResolver().openOutputStream(Uri.parse(uri), "wt")) {
            if (os == null) throw new java.io.IOException("file non disponibile");
            os.write(new Db(ctx).exportJson().getBytes(StandardCharsets.UTF_8));
            p.edit().putLong("autoBackupLast", System.currentTimeMillis()).putString("autoBackupError", "").apply();
            return true;
        } catch (Exception e) {
            p.edit().putString("autoBackupError", "Ultimo backup non riuscito il " + Util.fmtDate(Util.today())
                    + ": il file non è più raggiungibile. Scegli di nuovo dove salvarlo.").apply();
            return false;
        }
    }

    /** Prossima domenica alle 19:00 (inesatta, a risparmio batteria). */
    static void schedule(Context ctx) {
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, 19); next.set(Calendar.MINUTE, 0);
        next.set(Calendar.SECOND, 0); next.set(Calendar.MILLISECOND, 0);
        while (next.get(Calendar.DAY_OF_WEEK) != Calendar.SUNDAY || next.getTimeInMillis() <= System.currentTimeMillis())
            next.add(Calendar.DAY_OF_YEAR, 1);
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = PendingIntent.getBroadcast(ctx, 43, new Intent(ctx, WeeklyReceiver.class),
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
        am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(), pi);
    }
}
