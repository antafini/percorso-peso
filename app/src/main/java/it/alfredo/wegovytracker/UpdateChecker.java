package it.alfredo.wegovytracker;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

/**
 * Controllo aggiornamenti da GitHub Releases (repository pubblico, nessun token).
 * GET https://api.github.com/repos/{owner}/{repo}/releases/latest
 * Tag atteso: vX.Y.Z, con un asset .apk allegato alla release.
 */
public class UpdateChecker {
    private final Activity activity;
    public UpdateChecker(Activity a) { activity = a; }

    public void check(boolean manual) {
        SharedPreferences p = activity.getSharedPreferences(ReminderReceiver.PREFS, Activity.MODE_PRIVATE);
        String owner = p.getString("ghOwner", "antafini").trim();
        String repo = p.getString("ghRepo", "percorso-peso").trim();
        if (owner.isEmpty() || repo.isEmpty()) {
            if (manual) toast("Imposta prima proprietario e repository GitHub nelle Impostazioni.");
            return;
        }
        if (manual) toast("Controllo aggiornamenti…");
        new Thread(() -> {
            try {
                String url = "https://api.github.com/repos/" + owner + "/" + repo + "/releases/latest";
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "PercorsoPeso-Android");
                c.setConnectTimeout(15000); c.setReadTimeout(15000);
                int code = c.getResponseCode();
                if (code == 404) { ui(() -> { if (manual) toast("Nessuna release trovata: controlla proprietario/repository (il repo deve essere pubblico)."); }); return; }
                if (code != 200) { ui(() -> { if (manual) toast("GitHub ha risposto con errore " + code + ". Riprova più tardi."); }); return; }
                String body = readAll(c.getInputStream());
                JSONObject rel = new JSONObject(body);
                String tag = rel.optString("tag_name", "");
                String notes = rel.optString("body", "");
                String apkUrl = null, apkName = "update.apk";
                JSONArray assets = rel.optJSONArray("assets");
                if (assets != null) for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    if (a.optString("name", "").toLowerCase().endsWith(".apk")) {
                        apkUrl = a.optString("browser_download_url"); apkName = a.optString("name"); break;
                    }
                }
                String current = BuildConfig.VERSION_NAME;
                if (Util.compareVersions(tag, current) > 0 && apkUrl != null) {
                    String fUrl = apkUrl, fName = apkName;
                    ui(() -> showUpdateDialog(tag, notes, fUrl, fName));
                } else if (manual) {
                    ui(() -> toast("Sei già all'ultima versione (" + current + ")."));
                }
            } catch (Exception e) {
                ui(() -> { if (manual) toast("Controllo non riuscito: verifica la connessione e riprova."); });
            }
        }).start();
    }

    private void showUpdateDialog(String tag, String notes, String apkUrl, String apkName) {
        String msg = "È disponibile la versione " + tag + " (hai la " + BuildConfig.VERSION_NAME + ").";
        if (notes != null && !notes.trim().isEmpty()) msg += "\n\n" + notes.trim();
        new AlertDialog.Builder(activity)
                .setTitle("Aggiornamento disponibile")
                .setMessage(msg)
                .setPositiveButton("Scarica aggiornamento", (d, w) -> openDownload(apkUrl))
                .setNegativeButton("Più tardi", null)
                .show();
    }

    /**
     * Apre il download dell'APK nel browser: l'installazione la gestisce Android.
     * L'app non chiede il permesso di installare pacchetti (REQUEST_INSTALL_PACKAGES),
     * che è uno dei segnali per cui Play Protect segnala le app come dannose.
     */
    private void openDownload(String apkUrl) {
        if (apkUrl == null || !apkUrl.startsWith("https://github.com/")) {
            toast("Link di download non valido.");
            return;
        }
        try {
            activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(apkUrl)));
            toast("Al termine del download apri il file APK per installare l'aggiornamento.");
        } catch (Exception e) {
            toast("Nessun browser disponibile per scaricare l'aggiornamento.");
        }
    }

    static String readAll(InputStream in) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line; while ((line = r.readLine()) != null) sb.append(line).append('\n');
        }
        return sb.toString();
    }
    private void ui(Runnable r) { activity.runOnUiThread(r); }
    private void toast(String s) { Toast.makeText(activity, s, Toast.LENGTH_LONG).show(); }
}
