package it.alfredo.wegovytracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.File;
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
 * la scarica in background e apre l'installer di Android. Nessun browser.
 * Dietro le quinte i file restano sulle release del repository.
 */
public class UpdateChecker {
    private static final String OWNER = "antafini";
    private static final String REPO = "percorso-peso";
    private static final String[] ALLOWED_HOSTS = {
            "github.com", "api.github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com"
    };
    /** L'utente è andato nelle impostazioni a consentire l'installazione: al ritorno riprendiamo. */
    static boolean pendingInstall = false;

    private final Activity activity;
    public UpdateChecker(Activity a) { activity = a; }

    public void check(boolean manual) {
        SharedPreferences p = activity.getSharedPreferences(ReminderReceiver.PREFS, Activity.MODE_PRIVATE);
        // un aggiornamento già installato non serve più
        if (!pendingInstall) FileShareProvider.apkFile(activity).delete();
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
                .setPositiveButton("Aggiorna", (d, w) -> download(apkUrl))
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

    private void download(String apkUrl) {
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
                .setNegativeButton("Annulla", (d, w) -> cancelled[0] = true)
                .show();

        new Thread(() -> {
            File out = FileShareProvider.apkFile(activity);
            try {
                HttpURLConnection c = openFollowingRedirects(apkUrl);
                long total = c.getContentLengthLong();
                try (InputStream in = c.getInputStream(); OutputStream os = new FileOutputStream(out)) {
                    byte[] buf = new byte[64 * 1024];
                    long done = 0; int n, lastPct = -1;
                    while ((n = in.read(buf)) > 0) {
                        if (cancelled[0]) throw new InterruptedException();
                        os.write(buf, 0, n); done += n;
                        if (total > 0) {
                            int pct = (int) (done * 100 / total);
                            if (pct != lastPct) {
                                lastPct = pct; long d = done;
                                ui(() -> { bar.setProgress(pct); status.setText(String.format(java.util.Locale.ITALY,
                                        "%.1f di %.1f MB", d / 1048576.0, total / 1048576.0)); });
                            }
                        }
                    }
                }
                String problem = verify(out);
                ui(() -> {
                    try { dlg.dismiss(); } catch (Exception ignored) {}
                    if (problem != null) { out.delete(); alert("Aggiornamento non installato", problem); }
                    else install();
                });
            } catch (InterruptedException e) {
                out.delete();
            } catch (Exception e) {
                out.delete();
                ui(() -> {
                    try { dlg.dismiss(); } catch (Exception ignored) {}
                    alert("Download non riuscito", "Controlla la connessione e riprova da Impostazioni → Aggiornamenti.");
                });
            }
        }).start();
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

    /** Apre l'installer di Android; se serve, prima chiede il permesso (una volta sola). */
    void install() {
        File apk = FileShareProvider.apkFile(activity);
        if (!apk.exists() || apk.length() == 0) return;
        if (!activity.getPackageManager().canRequestPackageInstalls()) {
            new AlertDialog.Builder(activity)
                    .setTitle("Un ultimo passaggio")
                    .setMessage("Per installare gli aggiornamenti Android chiede di consentirlo una volta sola.\n\n"
                            + "Nella schermata che si apre attiva «Consenti da questa fonte», poi torna indietro: l'installazione parte da sola.")
                    .setPositiveButton("Apri", (d, w) -> {
                        pendingInstall = true;
                        try {
                            activity.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                    Uri.parse("package:" + activity.getPackageName())));
                        } catch (Exception e) {
                            pendingInstall = false;
                            toast("Impossibile aprire le impostazioni.");
                        }
                    })
                    .setNegativeButton("Annulla", null)
                    .show();
            return;
        }
        Intent i = new Intent(Intent.ACTION_VIEW);
        i.setDataAndType(FileShareProvider.APK_URI, "application/vnd.android.package-archive");
        i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
        try { activity.startActivity(i); }
        catch (Exception e) { toast("Impossibile avviare l'installazione."); }
    }

    /** Da chiamare in onResume: se l'utente ha appena dato il permesso, riprende l'installazione. */
    static void resumePendingInstall(Activity a) {
        if (!pendingInstall) return;
        pendingInstall = false;
        if (a.getPackageManager().canRequestPackageInstalls()) new UpdateChecker(a).install();
        else Toast.makeText(a, "Permesso non concesso: aggiornamento annullato.", Toast.LENGTH_LONG).show();
    }

    private static HttpURLConnection open(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setRequestProperty("User-Agent", "PercorsoPeso-Android");
        c.setConnectTimeout(15000); c.setReadTimeout(30000);
        c.setInstanceFollowRedirects(false);
        return c;
    }

    /** Segue i redirect solo verso host GitHub noti e solo in HTTPS. */
    private static HttpURLConnection openFollowingRedirects(String url) throws Exception {
        for (int hop = 0; hop < 6; hop++) {
            URL u = new URL(url);
            if (!"https".equals(u.getProtocol()) || !Arrays.asList(ALLOWED_HOSTS).contains(u.getHost()))
                throw new SecurityException("host non consentito");
            HttpURLConnection c = open(url);
            int code = c.getResponseCode();
            if (code >= 300 && code < 400) {
                String loc = c.getHeaderField("Location");
                c.disconnect();
                if (loc == null) throw new Exception("redirect senza destinazione");
                url = new URL(u, loc).toString();
                continue;
            }
            if (code != 200) throw new Exception("HTTP " + code);
            return c;
        }
        throw new Exception("troppi redirect");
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
