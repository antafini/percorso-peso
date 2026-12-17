package it.alfredo.wegovytracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.database.Cursor;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelFileDescriptor;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Aggiornamenti gestiti tutti dentro l'app: controlla se c'è una versione nuova,
 * la scarica col gestore download di Android e controlla la firma. Nessun browser.
 * Dietro le quinte i file restano sulle release del repository.
 */
public class UpdateChecker {
    private static final String OWNER = "antafini";
    private static final String REPO = "percorso-peso";
    private static final String APK_MIME = "application/vnd.android.package-archive";

    private final Activity activity;
    public UpdateChecker(Activity a) { activity = a; }

    public void check(boolean manual) {
        SharedPreferences p = activity.getSharedPreferences(ReminderReceiver.PREFS, Activity.MODE_PRIVATE);
        if (!manual && !p.getBoolean("autoUpdateCheck", true)) return;
        if (manual) toast("Controllo aggiornamenti…");
        new Thread(() -> {
            try {
                HttpURLConnection c = open("https://api.github.com/repos/" + OWNER + "/" + REPO + "/releases/latest");
                c.setRequestProperty("Accept", "application/vnd.github+json");
                int code = c.getResponseCode();
                if (code != 200) { ui(() -> { if (manual) toast("Controllo non riuscito (errore " + code + "). Riprova più tardi."); }); return; }
                JSONObject rel = new JSONObject(readAll(c.getInputStream()));
                String tag = rel.optString("tag_name", "");
                String notes = rel.optString("body", "");
                String apkUrl = null; long size = 0;
                JSONArray assets = rel.optJSONArray("assets");
                if (assets != null) for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name", "").toLowerCase().endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url"); size = a.optLong("size", 0); break;
                    }
                }
                String current = BuildConfig.VERSION_NAME;
                if (Util.compareVersions(tag, current) > 0 && apkUrl != null) {
                    String fUrl = apkUrl; long fSize = size;
                    ui(() -> showUpdateDialog(tag, notes, fUrl, fSize));
                } else if (manual) {
                    ui(() -> toast("Hai già l'ultima versione (" + current + ")."));
                }
            } catch (Exception e) {
                ui(() -> { if (manual) toast("Controllo non riuscito: verifica la connessione e riprova."); });
            }
        }).start();
    }

    private void showUpdateDialog(String tag, String notes, String apkUrl, long size) {
        if (activity.isFinishing()) return;
        String ver = tag.startsWith("v") ? tag.substring(1) : tag;
        String msg = "È pronta la versione " + ver + " (hai la " + BuildConfig.VERSION_NAME + ")";
        if (size > 0) msg += String.format(java.util.Locale.ITALY, " · %.1f MB", size / 1048576.0);
        msg += ".";
        String clean = cleanNotes(notes);
        if (!clean.isEmpty()) msg += "\n\nNovità:\n" + clean;
        new AlertDialog.Builder(activity)
                .setTitle("Nuova versione disponibile")
                .setMessage(msg)
                .setPositiveButton("Aggiorna", (d, w) -> download(apkUrl, tag))
                .setNegativeButton("Più tardi", null)
                .show();
    }

    /** Toglie dalle note di rilascio titoli markdown e righe tecniche, tiene i punti elenco. */
    static String cleanNotes(String notes) {
        if (notes == null) return "";
        StringBuilder sb = new StringBuilder();
        for (String line : notes.split("\n")) {
            String l = line.trim();
            if (l.isEmpty() || l.startsWith("#") || l.toLowerCase().contains("github") || l.toLowerCase().contains("apk")) continue;
            l = l.replace("**", "").replace("`", "");
            if (l.startsWith("- ") || l.startsWith("* ")) l = "• " + l.substring(2);
            sb.append(l).append('\n');
            if (sb.length() > 900) { sb.append("…"); break; }
        }
        return sb.toString().trim();
    }

    /**
     * Scarica con il gestore download di Android: l'app non chiede il permesso di installare
     * altre app (è quello che fa scattare Play Protect). Finito il download controlliamo la
     * firma e poi l'utente installa toccando la notifica «download completato».
     */
    private void download(String apkUrl, String tag) {
        String ver = tag.startsWith("v") ? tag.substring(1) : tag;
        DownloadManager dm = (DownloadManager) activity.getSystemService(Context.DOWNLOAD_SERVICE);
        final long id;
        try {
            String name = "Forma-" + ver + ".apk";
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(apkUrl))
                    .setTitle("Forma " + ver)
                    .setDescription("Aggiornamento di Forma")
                    .setMimeType(APK_MIME)
                    .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            if (Build.VERSION.SDK_INT >= 29) r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            else {
                File old = new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), name);
                if (old.exists()) old.delete();
                r.setDestinationInExternalFilesDir(activity, Environment.DIRECTORY_DOWNLOADS, name);
            }
            id = dm.enqueue(r);
        } catch (Exception e) {
            alert("Download non riuscito", "Non sono riuscito ad avviare il download. Riprova più tardi.");
            return;
        }

        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (22 * activity.getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        ProgressBar bar = new ProgressBar(activity, null, android.R.attr.progressBarStyleHorizontal);
        bar.setMax(100);
        TextView status = new TextView(activity);
        status.setText("Download in corso…");
        box.addView(bar); box.addView(status);
        final boolean[] cancelled = {false};
        AlertDialog dlg = new AlertDialog.Builder(activity)
                .setTitle("Aggiornamento")
                .setView(box)
                .setCancelable(false)
                .setNegativeButton("Annulla", (d, w) -> { cancelled[0] = true; dm.remove(id); })
                .show();

        new Thread(() -> {
            try {
                while (true) {
                    if (cancelled[0]) return;
                    Thread.sleep(400);
                    int st; long done, total;
                    try (Cursor c = dm.query(new DownloadManager.Query().setFilterById(id))) {
                        if (c == null || !c.moveToFirst()) { if (cancelled[0]) return; throw new Exception("download sparito"); }
                        st = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS));
                        done = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR));
                        total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES));
                    }
                    if (st == DownloadManager.STATUS_FAILED) throw new Exception("download fallito");
                    if (st == DownloadManager.STATUS_SUCCESSFUL) break;
                    if (total > 0) {
                        int pct = (int) (done * 100 / total);
                        ui(() -> { bar.setProgress(pct); status.setText(String.format(java.util.Locale.ITALY,
                                "%.1f di %.1f MB", done / 1048576.0, total / 1048576.0)); });
                    }
                }
                String problem = verifyDownload(dm, id);
                if (problem != null) dm.remove(id);
                ui(() -> {
                    try { dlg.dismiss(); } catch (Exception ignored) {}
                    if (problem != null) alert("Aggiornamento non installato", problem);
                    else showReady(dm, id);
                });
            } catch (Exception e) {
                if (cancelled[0]) return;
                dm.remove(id);
                ui(() -> {
                    try { dlg.dismiss(); } catch (Exception ignored) {}
                    alert("Download non riuscito", "Controlla la connessione e riprova da Impostazioni → Aggiornamenti.");
                });
            }
        }).start();
    }

    private void showReady(DownloadManager dm, long id) {
        if (activity.isFinishing()) return;
        new AlertDialog.Builder(activity)
                .setTitle("Aggiornamento pronto")
                .setMessage("Scaricato e verificato: è proprio Forma, firmata con la tua chiave.\n\n"
                        + "Per installarlo tocca la notifica «Forma … download completato» "
                        + "(scorri giù dall'alto dello schermo), oppure «Apri download» qui sotto e tocca il file.")
                .setPositiveButton("Apri download", (d, w) -> {
                    try { activity.startActivity(new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); }
                    catch (Exception e) { toast("Apri la notifica del download per installare."); }
                })
                .setNegativeButton("OK", null)
                .show();
    }

    /** Copia il file scaricato in cache e controlla che sia questa app, firmata con la stessa chiave. */
    private String verifyDownload(DownloadManager dm, long id) {
        File tmp = new File(activity.getCacheDir(), "verifica.apk");
        try {
            try (ParcelFileDescriptor pfd = dm.openDownloadedFile(id);
                 InputStream in = new FileInputStream(pfd.getFileDescriptor());
                 OutputStream os = new FileOutputStream(tmp)) {
                byte[] buf = new byte[64 * 1024]; int n;
                while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            }
            return verify(tmp);
        } catch (Exception e) {
            return "Non sono riuscito a verificare il file scaricato. Riprova.";
        } finally {
            tmp.delete();
        }
    }

    /** Controlla che il file sia davvero un aggiornamento di questa app, firmato con la stessa chiave. */
    private String verify(File apk) {
        try {
            PackageManager pm = activity.getPackageManager();
            int flags = Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
            PackageInfo nuovo = pm.getPackageArchiveInfo(apk.getAbsolutePath(), flags);
            PackageInfo mio = pm.getPackageInfo(activity.getPackageName(), flags);
            if (nuovo == null) return "Il file scaricato è danneggiato. Riprova.";
            if (!activity.getPackageName().equals(nuovo.packageName)) return "Il file scaricato non è questa app.";
            if (!Arrays.equals(signatures(nuovo), signatures(mio)))
                return "Il file scaricato non ha la firma di questa app, quindi non è stato installato.";
            return null;
        } catch (Exception e) {
            return "Non sono riuscito a verificare il file scaricato. Riprova.";
        }
    }

    @SuppressWarnings("deprecation")
    private static Signature[] signatures(PackageInfo pi) {
        if (Build.VERSION.SDK_INT >= 28 && pi.signingInfo != null) {
            return pi.signingInfo.hasMultipleSigners() ? pi.signingInfo.getApkContentsSigners()
                    : pi.signingInfo.getSigningCertificateHistory();
        }
        return pi.signatures;
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", "PercorsoPeso-Android");
        c.setConnectTimeout(15000); c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(false);
        return c;
    }

    static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line; while ((line = r.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }
    private void alert(String title, String msg) {
        if (activity.isFinishing()) return;
        new AlertDialog.Builder(activity).setTitle(title).setMessage(msg).setPositiveButton("OK", null).show();
    }
    private void ui(Runnable r) { activity.runOnUiThread(r); }
    private void toast(String s) { Toast.makeText(activity, s, Toast.LENGTH_LONG).show(); }
}
