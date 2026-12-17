package it.alfredo.wegovytracker;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
import android.content.ClipData;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Forma — diario personale locale per dieta e terapia settimanale.
 * Singola Activity, viste programmatiche, nessuna dipendenza esterna.
 */
public class MainActivity extends Activity {
    // palette colori di sistema iOS: valori impostati da applyPalette() (chiaro o scuro)
    static int BG, CARD, CARD2, TEXT, MUTED, ACCENT, ACCENT_DARK, TEAL, ACCENT2, WARN, VIOLET,
            CORAL, WEIGHT, GREEN, RED, LINE, CHEVRON, TAB_INACTIVE, BAR;
    static boolean DARK;
    static { applyPalette(false); }

    /** Imposta i colori di sistema iOS nella variante chiara o scura. */
    static void applyPalette(boolean dark) {
        DARK = dark;
        if (!dark) {
            BG = Color.rgb(242, 242, 247); CARD = Color.WHITE; CARD2 = Color.rgb(238, 238, 240);
            TEXT = Color.rgb(28, 28, 30); MUTED = Color.rgb(138, 138, 142);
            ACCENT = Color.rgb(0, 122, 255); ACCENT_DARK = Color.rgb(0, 98, 204);
            TEAL = Color.rgb(48, 176, 199); ACCENT2 = Color.rgb(50, 173, 230); WARN = Color.rgb(255, 149, 0);
            VIOLET = Color.rgb(88, 86, 214); CORAL = Color.rgb(255, 45, 85); WEIGHT = Color.rgb(175, 82, 222);
            GREEN = Color.rgb(52, 199, 89); RED = Color.rgb(255, 59, 48);
            LINE = Color.rgb(198, 198, 200); CHEVRON = Color.rgb(196, 196, 199);
            TAB_INACTIVE = Color.rgb(153, 153, 158); BAR = Color.rgb(249, 249, 249);
        } else {
            BG = Color.BLACK; CARD = Color.rgb(28, 28, 30); CARD2 = Color.rgb(44, 44, 46);
            TEXT = Color.WHITE; MUTED = Color.rgb(152, 152, 159);
            ACCENT = Color.rgb(10, 132, 255); ACCENT_DARK = Color.rgb(64, 156, 255);
            TEAL = Color.rgb(64, 200, 224); ACCENT2 = Color.rgb(100, 210, 255); WARN = Color.rgb(255, 159, 10);
            VIOLET = Color.rgb(94, 92, 230); CORAL = Color.rgb(255, 55, 95); WEIGHT = Color.rgb(191, 90, 242);
            GREEN = Color.rgb(48, 209, 88); RED = Color.rgb(255, 69, 58);
            LINE = Color.rgb(56, 56, 58); CHEVRON = Color.rgb(90, 90, 94);
            TAB_INACTIVE = Color.rgb(125, 125, 130); BAR = Color.rgb(22, 22, 23);
        }
    }

    /** Tema scelto in Impostazioni: "auto" (segue il telefono), "light" o "dark". */
    boolean wantsDark() {
        String mode = getSharedPreferences(ReminderReceiver.PREFS, MODE_PRIVATE).getString("theme", "auto");
        if ("dark".equals(mode)) return true;
        if ("light".equals(mode)) return false;
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    static final Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    static final Typeface SEMI = Typeface.create("sans-serif-medium", Typeface.NORMAL);

    static final String[] SITES = {"Addome sinistra", "Addome destra", "Coscia sinistra", "Coscia destra", "Braccio sinistro", "Braccio destro"};
    static final String[] MEAL_TYPES = {"Colazione", "Pranzo", "Cena", "Spuntino"};
    static final String[] WEEKDAYS = {"Lunedì", "Martedì", "Mercoledì", "Giovedì", "Venerdì", "Sabato", "Domenica"};
    static final int[] WEEKDAY_CAL = {Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY, Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY};

    Db db;
    SharedPreferences prefs;
    LinearLayout content;
    LinearLayout navBar;
    ScrollView scrollView;
    boolean lastExpanded;
    String currentTab = "home";
    int aiDays = 7;

    static final int REQ_EXPORT = 101, REQ_IMPORT = 102, REQ_CSV = 103, REQ_NOTIF = 104,
            REQ_PHOTO_CAMERA = 105, REQ_PHOTO_PICK = 106, REQ_AUTOBACKUP = 107;
    /** Callback del modulo pasto in attesa della foto (fotocamera o galleria). */
    PhotoCallback pendingPhoto;
    interface PhotoCallback { void got(String jpegBase64); }
    /** Aperta dalla notifica della domenica: chiedi subito il punto sulla settimana. */
    boolean weekReviewPending;

    @Override protected void onCreate(Bundle saved) {
        boolean dark = wantsDark();
        applyPalette(dark);
        // tema di sistema coerente: dialog, selettori data/ora e menu seguono chiaro/scuro
        if (dark) {
            int th = getResources().getIdentifier("AppThemeDark", "style", getPackageName());
            setTheme(th != 0 ? th : android.R.style.Theme_Material_NoActionBar);
        }
        super.onCreate(saved);
        db = new Db(this);
        prefs = getSharedPreferences(ReminderReceiver.PREFS, MODE_PRIVATE);
        // v1.3.2: il vecchio modello Gemini predefinito è spesso sovraccarico, passo a quello veloce
        if (AiRetry.isGemini(prefs.getString("aiEndpoint", "")) && "gemini-flash-latest".equals(prefs.getString("aiModel", "")))
            prefs.edit().putString("aiModel", GEMINI_MODEL).apply();
        if (saved != null) currentTab = saved.getString("tab", "home");
        else readLaunchIntent(getIntent());
        buildUI();
        showTab(currentTab);
        ReminderReceiver.schedule(this);
        WeeklyReceiver.schedule(this);
        new Thread(() -> WeeklyReceiver.runBackupIfDue(getApplicationContext(), false)).start();
        new UpdateChecker(this).check(false);
    }

    void readLaunchIntent(Intent i) {
        if (i == null) return;
        String tab = i.getStringExtra(WeeklyReceiver.EXTRA_TAB);
        if (tab != null) currentTab = tab;
        if (i.getBooleanExtra(WeeklyReceiver.EXTRA_WEEK, false)) weekReviewPending = true;
    }

    @Override protected void onResume() {
        super.onResume();
        UpdateChecker.resumePendingInstall(this);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.getStringExtra(WeeklyReceiver.EXTRA_TAB) != null) { readLaunchIntent(intent); showTab(currentTab); }
    }

    /** true sullo schermo interno aperto del Fold (o split screen largo). */
    boolean expanded() {
        return getResources().getConfiguration().screenWidthDp >= 600;
    }

    /** Costruisce la struttura: rail laterale da aperto, pillola flottante da chiuso. */
    void buildUI() {
        lastExpanded = expanded();
        boolean exp = lastExpanded;
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(exp ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        scrollView = new ScrollView(this);
        scrollView.setFillViewport(true);
        scrollView.setVerticalScrollBarEnabled(false);
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = exp ? 32 : 16;
        content.setPadding(dp(pad), dp(exp ? 28 : 18), dp(pad), dp(28));
        scrollView.addView(content, new ViewGroup.LayoutParams(-1, -2));
        navBar = new LinearLayout(this);
        if (exp) {
            navBar.setOrientation(LinearLayout.VERTICAL);
            navBar.setPadding(dp(12), dp(28), dp(12), dp(28));
            navBar.setBackgroundColor(BAR);
            root.addView(navBar, new LinearLayout.LayoutParams(dp(104), -1));
            View vline = new View(this); vline.setBackgroundColor(LINE);
            root.addView(vline, new LinearLayout.LayoutParams(Math.max(1, dp(1) / 2), -1));
            root.addView(scrollView, new LinearLayout.LayoutParams(0, -1, 1f));
        } else {
            navBar.setOrientation(LinearLayout.HORIZONTAL);
            navBar.setGravity(Gravity.CENTER_VERTICAL);
            navBar.setBackgroundColor(BAR);
            navBar.setPadding(dp(4), dp(2), dp(4), dp(6));
            root.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1f));
            View hline = new View(this); hline.setBackgroundColor(LINE);
            root.addView(hline, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)));
            root.addView(navBar, new LinearLayout.LayoutParams(-1, -2));
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        getWindow().setNavigationBarColor(BAR);
        getWindow().getDecorView().setSystemUiVisibility(DARK ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(root);
    }

    @Override public void onConfigurationChanged(Configuration cfg) {
        super.onConfigurationChanged(cfg);
        // Apri/chiudi Fold: ricostruisci solo se cambia la categoria di layout,
        // preservando sezione corrente e posizione di scroll.
        if (expanded() != lastExpanded) {
            int y = scrollView != null ? scrollView.getScrollY() : 0;
            buildUI();
            showTab(currentTab);
            scrollView.post(() -> scrollView.scrollTo(0, y));
        }
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putString("tab", currentTab);
    }

    int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    // ---------- navigazione (tab bar stile iOS) ----------
    void buildNav() {
        navBar.removeAllViews();
        boolean exp = expanded();
        if (exp) {
            TextView logo = new TextView(this);
            logo.setText("PP"); logo.setTextSize(16); logo.setGravity(Gravity.CENTER);
            logo.setTypeface(BOLD); logo.setTextColor(Color.WHITE);
            GradientDrawable lg = new GradientDrawable();
            lg.setCornerRadius(dp(12)); lg.setColor(WEIGHT);
            logo.setBackground(lg);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(48), dp(48));
            llp.gravity = Gravity.CENTER_HORIZONTAL; llp.bottomMargin = dp(24);
            navBar.addView(logo, llp);
        }
        String[][] tabs = {{"home", "home", "Home"}, {"peso", "scale", "Peso"}, {"iniezioni", "syringe", "Iniezioni"}, {"pasti", "meal", "Pasti"}, {"altro", "more", "Altro"}};
        for (String[] t : tabs) {
            boolean active = t[0].equals(currentTab) || t[0].equals(parentTab(currentTab));
            int col = active ? ACCENT : TAB_INACTIVE;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(2), dp(exp ? 10 : 7), dp(2), dp(exp ? 10 : 4));
            if (exp && active) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(tint(ACCENT, 26)); g.setCornerRadius(dp(12));
                item.setBackground(g);
            }
            IconView icon = new IconView(this, t[1], col);
            item.addView(icon, new LinearLayout.LayoutParams(dp(exp ? 28 : 26), dp(exp ? 28 : 26)));
            TextView lab = new TextView(this);
            lab.setText(t[2]); lab.setTextSize(exp ? 12 : 10.5f); lab.setGravity(Gravity.CENTER);
            lab.setTextColor(col); lab.setTypeface(SEMI);
            lab.setPadding(0, dp(2), 0, 0);
            item.addView(lab);
            final String tab = t[0];
            item.setOnClickListener(v -> showTab(tab));
            LinearLayout.LayoutParams lp = exp
                    ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1f);
            if (exp) lp.bottomMargin = dp(6);
            navBar.addView(item, lp);
        }
    }
    /** Schermata da cui si arriva a quella interna (per la barra in basso e il tasto Indietro). */
    static String parentTab(String t) {
        switch (t) {
            case "acqua": return "pasti";
            case "sintomi": case "ia": case "impostazioni": case "backup": return "altro";
            default: return null;
        }
    }

    @SuppressWarnings("deprecation")
    @Override public void onBackPressed() {
        String parent = parentTab(currentTab);
        if (parent != null) showTab(parent);
        else if (!"home".equals(currentTab)) showTab("home");
        else super.onBackPressed();
    }

    void showTab(String tab) {
        currentTab = tab;
        buildNav();
        content.removeAllViews();
        switch (tab) {
            case "peso": screenPeso(); break;
            case "iniezioni": screenIniezioni(); break;
            case "pasti": screenPasti(); break;
            case "altro": screenAltro(); break;
            case "sintomi": screenSintomi(); break;
            case "acqua": screenAcqua(); break;
            case "ia": screenIA(); break;
            case "backup": screenBackup(); break;
            case "impostazioni": currentTab = "altro"; screenAltro(); break;
            default: screenHome();
        }
        if (scrollView != null) scrollView.scrollTo(0, 0);
    }

    // ---------- helper UI (stile iOS) ----------
    TextView title(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(expanded() ? 36 : 34);
        t.setTypeface(BOLD); t.setTextColor(TEXT); t.setLetterSpacing(-0.01f);
        t.setPadding(dp(4), dp(2), 0, 0); return t;
    }
    LinearLayout header(String s, String sub) {
        LinearLayout h = new LinearLayout(this); h.setOrientation(LinearLayout.VERTICAL);
        h.addView(title(s));
        TextView st = new TextView(this); st.setText(sub); st.setTextSize(15);
        st.setTextColor(MUTED); st.setPadding(dp(4), dp(2), 0, dp(18));
        h.addView(st); return h;
    }
    /** Intestazione di sezione iOS: piccola, grigia, maiuscola. */
    TextView label(String s) {
        TextView t = new TextView(this); t.setText(s.toUpperCase(Locale.ITALIAN)); t.setTextSize(12.5f);
        t.setLetterSpacing(0.03f);
        t.setTextColor(MUTED); t.setPadding(dp(2), dp(12), 0, dp(6)); return t;
    }
    TextView caption(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(14);
        t.setTextColor(MUTED); t.setLineSpacing(0, 1.2f);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
    }
    TextView body(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(16);
        t.setTextColor(TEXT); t.setLineSpacing(0, 1.25f);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
    }
    TextView heading(String s) {
        TextView t = body(s); t.setTextSize(19); t.setTypeface(BOLD);
        t.setPadding(0, dp(2), 0, dp(6)); return t;
    }
    TextView big(String s) {
        TextView t = body(s); t.setTextSize(34); t.setTypeface(BOLD);
        t.setPadding(0, dp(2), 0, dp(4)); return t;
    }
    static int tint(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(14));
        c.setBackground(g);
        c.setPadding(dp(16), dp(14), dp(16), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(14);
        c.setLayoutParams(lp);
        return c;
    }
    /** Colore della card "in evidenza" corrente: usato da whiteLabel/whiteBody e dalle barre. */
    int heroTint = ACCENT;
    /** Card in evidenza stile app Salute: bianca, con titolo nel colore della sezione. */
    LinearLayout gradientCard(int c1, int c2) {
        heroTint = c1;
        LinearLayout c = card();
        c.setPadding(dp(16), dp(14), dp(16), dp(16));
        return c;
    }
    TextView whiteLabel(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(15);
        t.setTypeface(SEMI); t.setTextColor(heroTint); return t;
    }
    TextView whiteBody(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(15);
        t.setTextColor(MUTED); t.setLineSpacing(0, 1.25f);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
    }
    /** Numero grande nella card in evidenza. */
    TextView heroNumber(String s, float size) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size);
        t.setTypeface(BOLD); t.setTextColor(TEXT); t.setLetterSpacing(-0.01f);
        t.setPadding(0, dp(4), 0, dp(2)); return t;
    }
    LinearLayout progressTrack(int pct, int fill, int track) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(track); bg.setCornerRadius(dp(999));
        wrap.setBackground(bg);
        View f = new View(this);
        GradientDrawable fg = new GradientDrawable();
        fg.setColor(fill); fg.setCornerRadius(dp(999));
        f.setBackground(fg);
        int p = Math.max(0, Math.min(100, pct));
        wrap.addView(f, new LinearLayout.LayoutParams(0, dp(6), Math.max(p, 0.001f)));
        wrap.addView(new View(this), new LinearLayout.LayoutParams(0, dp(6), Math.max(100 - p, 0.001f)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(6));
        lp.topMargin = dp(10); lp.bottomMargin = dp(6);
        wrap.setLayoutParams(lp);
        return wrap;
    }
    static String iconFor(String emoji) {
        switch (emoji) {
            case "💉": return "syringe";
            case "⚖️": case "⚖": return "scale";
            case "💧": return "drop";
            case "🔥": return "flame";
            case "🍗": return "bolt";
            case "🩺": return "heart";
            case "🤖": return "sparkles";
            case "⚙️": return "gear";
            case "☕": case "🥗": case "🍽️": case "🍎": return "meal";
            case "📅": return "calendar";
            case "📈": return "trend";
            case "🎯": return "target";
            default: return emoji;
        }
    }
    /** Riquadro icona stile Impostazioni iOS: quadrato arrotondato colorato con simbolo bianco. */
    View iconCircle(String emoji, int color) {
        String name = iconFor(emoji);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(32), dp(32));
        lp.rightMargin = dp(14);
        GradientDrawable g = new GradientDrawable();
        g.setColor(color); g.setCornerRadius(dp(8));
        if (IconView.has(name)) {
            android.widget.FrameLayout f = new android.widget.FrameLayout(this);
            f.setBackground(g);
            android.widget.FrameLayout.LayoutParams ilp = new android.widget.FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER);
            f.addView(new IconView(this, name, Color.WHITE), ilp);
            f.setLayoutParams(lp);
            return f;
        }
        TextView t = new TextView(this);
        t.setText(emoji); t.setTextSize(17); t.setGravity(Gravity.CENTER);
        g.setColor(tint(color, 40)); t.setBackground(g);
        t.setLayoutParams(lp);
        return t;
    }
    LinearLayout listHeader(String emoji, int color, String title, String sub, String value) {
        LinearLayout r = row();
        r.addView(iconCircle(emoji, color));
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        TextView tt = new TextView(this); tt.setText(title); tt.setTextSize(16.5f);
        tt.setTextColor(TEXT);
        col.addView(tt);
        if (sub != null && !sub.isEmpty()) {
            TextView st = caption(sub); st.setTextSize(13.5f); col.addView(st);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        if ("›".equals(value)) {
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(16), dp(16));
            clp.leftMargin = dp(8);
            r.addView(new IconView(this, "chevron", CHEVRON), clp);
        } else if (value != null && !value.isEmpty()) {
            TextView v = new TextView(this); v.setText(value); v.setTextSize(16.5f);
            v.setTextColor(MUTED); v.setPadding(dp(8), 0, 0, 0);
            r.addView(v);
        }
        return r;
    }
    /** Riquadro riepilogo stile app Salute: simbolo e titolo colorati, valore grande. */
    LinearLayout statCard(String emoji, int color, String label, String value, String sub, int pct) {
        LinearLayout c = card();
        c.setPadding(dp(14), dp(12), dp(14), dp(14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        LinearLayout top = row();
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(18), dp(18));
        ilp.rightMargin = dp(6);
        top.addView(new IconView(this, iconFor(emoji), color), ilp);
        TextView lab = new TextView(this); lab.setText(label); lab.setTextSize(13.5f);
        lab.setTypeface(SEMI); lab.setTextColor(color); lab.setSingleLine(true);
        lab.setEllipsize(android.text.TextUtils.TruncateAt.END);
        top.addView(lab, new LinearLayout.LayoutParams(0, -2, 1f));
        c.addView(top);
        TextView v = new TextView(this); v.setText(value); v.setTextSize(22);
        v.setTypeface(BOLD); v.setTextColor(TEXT); v.setPadding(0, dp(8), 0, 0);
        c.addView(v);
        if (sub != null && !sub.isEmpty()) { TextView st = caption(sub); st.setTextSize(13); c.addView(st); }
        if (pct >= 0) c.addView(progressTrack(pct, color, CARD2));
        return c;
    }
    Button primaryBtn(String s, View.OnClickListener l) {
        Button b = baseBtn(s, l);
        GradientDrawable g = new GradientDrawable();
        g.setColor(ACCENT); g.setCornerRadius(dp(12));
        b.setBackground(g); b.setTextColor(Color.WHITE);
        return b;
    }
    /** Pulsante "tinted" iOS: fondo tenue e testo nel colore indicato. */
    Button coloredBtn(String s, int c1, int c2, View.OnClickListener l) {
        Button b = baseBtn(s, l);
        GradientDrawable g = new GradientDrawable();
        g.setColor(tint(c1, 34)); g.setCornerRadius(dp(12));
        b.setBackground(g); b.setTextColor(darker(c1));
        return b;
    }
    Button secondaryBtn(String s, View.OnClickListener l) {
        Button b = baseBtn(s, l);
        b.setTypeface(Typeface.DEFAULT);
        GradientDrawable g = new GradientDrawable();
        g.setColor(tint(ACCENT, 24)); g.setCornerRadius(dp(12));
        b.setBackground(g); b.setTextColor(ACCENT);
        return b;
    }
    Button baseBtn(String s, View.OnClickListener l) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(16.5f);
        b.setTypeface(SEMI); b.setStateListAnimator(null); b.setElevation(0);
        b.setMinHeight(dp(50)); b.setMinimumHeight(dp(50)); b.setPadding(dp(14), dp(6), dp(14), dp(6));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(4); lp.bottomMargin = dp(8); b.setLayoutParams(lp);
        return b;
    }
    /** Versione leggermente più scura del colore, per testo leggibile su fondo tenue. */
    static int darker(int c) {
        return Color.rgb((int) (Color.red(c) * 0.86), (int) (Color.green(c) * 0.86), (int) (Color.blue(c) * 0.86));
    }
    EditText input(String hint, String value, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setHintTextColor(DARK ? Color.rgb(110, 110, 116) : Color.rgb(170, 170, 176)); e.setTextColor(TEXT);
        e.setText(value == null ? "" : value);
        e.setInputType(inputType); e.setTextSize(17); e.setMinHeight(dp(48));
        GradientDrawable g = new GradientDrawable(); g.setColor(CARD2); g.setCornerRadius(dp(10));
        e.setBackground(g); e.setPadding(dp(14), dp(10), dp(14), dp(10));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8); e.setLayoutParams(lp);
        return e;
    }
    EditText numInput(String hint, String value) {
        return input(hint, value, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }
    Spinner spinner(String[] items, String selected) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        sp.setAdapter(ad); sp.setMinimumHeight(dp(48));
        GradientDrawable g = new GradientDrawable(); g.setColor(CARD2); g.setCornerRadius(dp(10));
        sp.setBackground(g); sp.setPadding(dp(10), 0, dp(10), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(8); sp.setLayoutParams(lp);
        for (int i = 0; i < items.length; i++) if (items[i].equals(selected)) sp.setSelection(i);
        return sp;
    }
    LinearLayout row() {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL); return r;
    }
    /** Dispone le card in griglia: cols colonne da aperto, 1 da chiuso. */
    void addGrid(List<? extends View> cards, int cols) {
        if (!expanded() || cols <= 1) {
            for (View v : cards) content.addView(v);
            return;
        }
        for (int i = 0; i < cards.size(); i += cols) {
            LinearLayout r = row();
            r.setGravity(Gravity.TOP);
            for (int j = 0; j < cols; j++) {
                if (i + j < cards.size()) {
                    View v = cards.get(i + j);
                    LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                    lp.bottomMargin = dp(14);
                    if (j < cols - 1) lp.rightMargin = dp(14);
                    r.addView(v, lp);
                } else {
                    r.addView(new View(this), new LinearLayout.LayoutParams(0, 1, 1f));
                }
            }
            content.addView(r);
        }
    }
    /** Lista raggruppata iOS: tutte le righe in un'unica card, separate da linee sottili. */
    void addGroup(List<? extends View> rows) {
        if (rows.isEmpty()) return;
        LinearLayout group = card();
        group.setPadding(0, 0, 0, 0);
        for (int i = 0; i < rows.size(); i++) {
            View v = rows.get(i);
            v.setBackground(null);
            v.setElevation(0);
            v.setPadding(dp(16), dp(11), dp(16), dp(11));
            group.addView(v, new LinearLayout.LayoutParams(-1, -2));
            if (i < rows.size() - 1) {
                View sep = new View(this);
                sep.setBackgroundColor(LINE);
                LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2));
                slp.leftMargin = dp(62);
                group.addView(sep, slp);
            }
        }
        content.addView(group);
    }
    /** Riga toccabile: tocco (o pressione lunga) apre il menu Modifica / Elimina. */
    void itemActions(View item, Runnable edit, Runnable delete) {
        item.setClickable(true);
        View.OnClickListener open = v -> actionSheet(new String[]{"Modifica", "Elimina"}, new Runnable[]{edit, delete}, 1);
        item.setOnClickListener(open);
        item.setOnLongClickListener(v -> { open.onClick(v); return true; });
    }
    /** Riga a due colonne da aperto, impilata da chiuso. */
    void addTwoCol(View left, View right, float leftWeight) {
        if (!expanded()) { content.addView(left); content.addView(right); return; }
        LinearLayout r = row(); r.setGravity(Gravity.TOP);
        LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(0, -2, leftWeight);
        ll.rightMargin = dp(16);
        r.addView(left, ll);
        r.addView(right, new LinearLayout.LayoutParams(0, -2, 1f));
        content.addView(r);
    }
    void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_LONG).show(); }
    String nz(String s) { return s == null ? "" : s; }

    void pickDate(String currentIso, java.util.function.Consumer<String> cb) {
        Calendar c = Calendar.getInstance();
        c.setTime(Util.parseDate(currentIso.substring(0, 10)));
        new DatePickerDialog(this, (v, y, m, d) -> cb.accept(String.format(Locale.ROOT, "%04d-%02d-%02d", y, m + 1, d)),
                c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show();
    }
    void pickTime(String currentHm, java.util.function.Consumer<String> cb) {
        int h = 9, m = 0;
        try { String[] p = currentHm.split(":"); h = Integer.parseInt(p[0]); m = Integer.parseInt(p[1]); } catch (Exception ignored) { }
        new TimePickerDialog(this, (v, hh, mm) -> cb.accept(String.format(Locale.ROOT, "%02d:%02d", hh, mm)), h, m, true).show();
    }
    /** Campo data+ora con pulsanti di scelta. Ritorna il layout; il valore sta in holder[0]. */
    LinearLayout dateTimeField(String[] holder) {
        LinearLayout wrap = new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL);
        Button b = secondaryBtn(Util.fmtDateTime(holder[0]), null);
        b.setOnClickListener(v -> pickDate(holder[0], d -> {
            String time = holder[0].length() > 10 ? holder[0].substring(11) : "09:00";
            pickTime(time, t -> { holder[0] = d + " " + t; b.setText(Util.fmtDateTime(holder[0])); });
        }));
        wrap.addView(b); return wrap;
    }
    LinearLayout dateField(String[] holder) {
        LinearLayout wrap = new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL);
        Button b = secondaryBtn(Util.fmtDate(holder[0]), null);
        b.setOnClickListener(v -> pickDate(holder[0], d -> { holder[0] = d; b.setText(Util.fmtDate(d)); }));
        wrap.addView(b); return wrap;
    }
    /** Slider 0..max con etichetta valore. */
    LinearLayout sliderField(String name, int value, int max, int[] holder) {
        LinearLayout wrap = new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL);
        TextView lab = label(name + ": " + value + "/" + max);
        SeekBar sb = new SeekBar(this); sb.setMax(max); sb.setProgress(value);
        sb.getProgressDrawable().setTint(ACCENT);
        if (sb.getThumb() != null) sb.getThumb().setTint(ACCENT);
        holder[0] = value;
        sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { holder[0] = p; lab.setText(name + ": " + p + "/" + max); }
            public void onStartTrackingTouch(SeekBar s) { }
            public void onStopTrackingTouch(SeekBar s) { }
        });
        wrap.addView(lab); wrap.addView(sb); return wrap;
    }
    void confirmDelete(String what, Runnable onYes) {
        new AlertDialog.Builder(this).setTitle("Eliminare?")
                .setMessage("Vuoi eliminare " + what + "? L'operazione non è reversibile.")
                .setPositiveButton("Elimina", (d, w) -> onYes.run())
                .setNegativeButton("Annulla", null).show();
    }
    void dialogForm(String dialogTitle, LinearLayout form, Runnable onSave) {
        sheet(dialogTitle, form, "Salva", onSave);
    }
    /**
     * Pannello che sale dal basso, stile iPhone: maniglia, «Annulla» a sinistra,
     * titolo al centro, azione in blu a destra. Il contenuto scorre se è lungo.
     */
    android.app.Dialog sheet(String sheetTitle, View body, String actionText, Runnable onAction) {
        android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(CARD);
        float r = dp(16); bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(bg);

        View handle = new View(this);
        GradientDrawable hg = new GradientDrawable(); hg.setColor(LINE); hg.setCornerRadius(dp(3));
        handle.setBackground(hg);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(36), dp(5));
        hlp.gravity = Gravity.CENTER_HORIZONTAL; hlp.topMargin = dp(8);
        root.addView(handle, hlp);

        LinearLayout bar = row(); bar.setPadding(dp(6), dp(4), dp(6), dp(4));
        TextView cancel = sheetButton("Annulla", false);
        cancel.setOnClickListener(v -> d.dismiss());
        TextView t = new TextView(this); t.setText(sheetTitle); t.setTextSize(17); t.setTypeface(SEMI);
        t.setTextColor(TEXT); t.setGravity(Gravity.CENTER); t.setSingleLine(true);
        t.setEllipsize(android.text.TextUtils.TruncateAt.END);
        bar.addView(cancel);
        bar.addView(t, new LinearLayout.LayoutParams(0, -2, 1f));
        if (actionText != null) {
            TextView act = sheetButton(actionText, true);
            act.setOnClickListener(v -> { d.dismiss(); if (onAction != null) onAction.run(); });
            bar.addView(act);
        } else {
            // spazio uguale ad «Annulla» per tenere il titolo centrato
            TextView ghost = sheetButton("Annulla", false); ghost.setVisibility(View.INVISIBLE); bar.addView(ghost);
        }
        root.addView(bar);
        View sep = new View(this); sep.setBackgroundColor(LINE);
        root.addView(sep, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)));

        int maxH = (int) (getResources().getDisplayMetrics().heightPixels * 0.86);
        ScrollView sv = new ScrollView(this) {
            @Override protected void onMeasure(int w, int h) {
                super.onMeasure(w, View.MeasureSpec.makeMeasureSpec(maxH - dp(70), View.MeasureSpec.AT_MOST));
            }
        };
        sv.setVerticalScrollBarEnabled(false);
        sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
        body.setPadding(dp(20), dp(6), dp(20), dp(28));
        sv.addView(body);
        root.addView(sv);

        d.setContentView(root);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(Math.min(dp(600), getResources().getDisplayMetrics().widthPixels), WindowManager.LayoutParams.WRAP_CONTENT);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);
            w.setDimAmount(DARK ? 0.55f : 0.35f);
            w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            if (Build.VERSION.SDK_INT >= 27) w.setNavigationBarColor(CARD);
        }
        d.show();
        return d;
    }
    /** Menu di azioni dal basso, stile iPhone: opzioni in un gruppo, «Annulla» separato. destructive = indice in rosso (-1 nessuno). */
    void actionSheet(String[] items, Runnable[] actions, int destructive) {
        android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(10), 0, dp(10), dp(10));
        int sheetBg = DARK ? Color.rgb(44, 44, 46) : Color.WHITE;
        LinearLayout group = new LinearLayout(this); group.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(); g.setColor(sheetBg); g.setCornerRadius(dp(14));
        group.setBackground(g); group.setClipToOutline(true);
        for (int i = 0; i < items.length; i++) {
            final int k = i;
            TextView o = actionRow(items[i], i == destructive ? RED : ACCENT, false);
            o.setOnClickListener(v -> { d.dismiss(); actions[k].run(); });
            group.addView(o);
            if (i < items.length - 1) {
                View sep = new View(this); sep.setBackgroundColor(LINE);
                group.addView(sep, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)));
            }
        }
        root.addView(group);
        TextView cancel = actionRow("Annulla", ACCENT, true);
        GradientDrawable cg = new GradientDrawable(); cg.setColor(sheetBg); cg.setCornerRadius(dp(14));
        LinearLayout cw = new LinearLayout(this); cw.setBackground(cg); cw.setClipToOutline(true);
        cw.addView(cancel, new LinearLayout.LayoutParams(-1, -2));
        cancel.setOnClickListener(v -> d.dismiss());
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(-1, -2); clp.topMargin = dp(8);
        root.addView(cw, clp);
        d.setContentView(root);
        android.view.Window w = d.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            w.setGravity(Gravity.BOTTOM);
            w.setLayout(Math.min(dp(480), getResources().getDisplayMetrics().widthPixels), WindowManager.LayoutParams.WRAP_CONTENT);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);
            w.setDimAmount(DARK ? 0.55f : 0.35f);
        }
        d.show();
    }
    TextView actionRow(String s, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(19); t.setTextColor(color);
        t.setTypeface(bold ? SEMI : Typeface.DEFAULT); t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(56)); t.setClickable(true);
        android.util.TypedValue tv = new android.util.TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) t.setBackgroundResource(tv.resourceId);
        return t;
    }
    TextView sheetButton(String s, boolean bold) {
        TextView b = new TextView(this); b.setText(s); b.setTextSize(17);
        b.setTextColor(ACCENT); b.setTypeface(bold ? BOLD : Typeface.DEFAULT);
        b.setPadding(dp(12), dp(12), dp(12), dp(12)); b.setMinWidth(dp(84));
        b.setGravity(bold ? Gravity.END | Gravity.CENTER_VERTICAL : Gravity.START | Gravity.CENTER_VERTICAL);
        b.setClickable(true);
        android.util.TypedValue tv = new android.util.TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, tv, true)) b.setBackgroundResource(tv.resourceId);
        return b;
    }
    LinearLayout formLayout() { LinearLayout f = new LinearLayout(this); f.setOrientation(LinearLayout.VERTICAL); return f; }

    double prefDouble(String key, double def) { return Util.parseDouble(prefs.getString(key, ""), def); }

    // ---------- HOME ----------
    void screenHome() {
        List<Db.Weight> weights = db.weights();
        List<Db.Injection> injs = db.injections();
        String today = Util.today();

        // --- intestazione: data e saluto
        LinearLayout head = new LinearLayout(this); head.setOrientation(LinearLayout.VERTICAL);
        TextView dateL = new TextView(this);
        dateL.setText(java.time.LocalDate.now().format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN)).toUpperCase(Locale.ITALIAN));
        dateL.setTextSize(13); dateL.setTypeface(SEMI); dateL.setTextColor(MUTED); dateL.setLetterSpacing(0.04f);
        dateL.setPadding(dp(4), 0, 0, 0);
        head.addView(dateL);
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        head.addView(title((h < 13 ? "Buongiorno" : h < 18 ? "Buon pomeriggio" : "Buonasera") + ", Alfredo"));
        head.setPadding(0, 0, 0, dp(16));
        content.addView(head);

        // --- card peso con mini grafico
        LinearLayout hero = card();
        hero.setPadding(dp(18), dp(16), dp(18), dp(16));
        if (weights.isEmpty()) {
            hero.addView(sectionTitle("scale", WEIGHT, "Peso"));
            hero.addView(heroNumber("Iniziamo!", 30));
            hero.addView(caption("Registra il primo peso per vedere progressi, grafico e previsione."));
            hero.addView(primaryBtn("+ Registra il peso", v -> weightForm(null)));
        } else {
            Db.Weight last = weights.get(weights.size() - 1), first = weights.get(0);
            hero.addView(sectionTitle("scale", WEIGHT, last.date.equals(today) ? "Peso · oggi" : "Peso · " + Util.fmtDateShort(last.date)));
            LinearLayout top = row(); top.setGravity(Gravity.BOTTOM);
            LinearLayout left = new LinearLayout(this); left.setOrientation(LinearLayout.VERTICAL);
            TextView bigW = new TextView(this);
            bigW.setText(Util.fmt1(last.kg)); bigW.setTextSize(46); bigW.setTypeface(BOLD); bigW.setTextColor(TEXT);
            LinearLayout num = row(); num.setGravity(Gravity.BOTTOM);
            num.addView(bigW);
            TextView unit = new TextView(this); unit.setText(" kg"); unit.setTextSize(20); unit.setTypeface(SEMI);
            unit.setTextColor(MUTED); unit.setPadding(0, 0, 0, dp(8));
            num.addView(unit);
            left.addView(num);
            String ch7 = changeSince(weights, 7);
            left.addView(pill(ch7.equals("—") ? "Dall'inizio " + Util.fmtSigned1(last.kg - first.kg) + " kg" : ch7 + " in 7 giorni",
                    (ch7.startsWith("-") || (ch7.equals("—") && last.kg < first.kg)) ? GREEN : MUTED));
            top.addView(left, new LinearLayout.LayoutParams(0, -2, 1f));
            List<Db.Weight> recent = new ArrayList<>();
            String from30 = Util.addDays(last.date, -30);
            for (Db.Weight w : weights) if (w.date.compareTo(from30) >= 0) recent.add(w);
            if (recent.size() >= 2) {
                SparkView sp = new SparkView(this, WEIGHT);
                float[] vals = new float[recent.size()];
                for (int i = 0; i < vals.length; i++) vals[i] = (float) recent.get(i).kg;
                sp.setValues(vals);
                top.addView(sp, new LinearLayout.LayoutParams(dp(140), dp(70)));
            }
            hero.addView(top);
            double target = prefDouble("targetKg", 0);
            double height = prefDouble("heightCm", 0);
            List<String[]> mini = new ArrayList<>();
            mini.add(new String[]{"Dall'inizio", Util.fmtSigned1(last.kg - first.kg) + " kg"});
            mini.add(new String[]{"30 giorni", changeSince(weights, 30)});
            if (height > 0) mini.add(new String[]{"IMC", Util.fmt1(last.kg / Math.pow(height / 100.0, 2))});
            hero.addView(miniStats(mini));
            if (target > 0) {
                double total = first.kg - target, done = first.kg - last.kg;
                int pct = total > 0 ? (int) Math.max(0, Math.min(100, Math.round(done / total * 100))) : 100;
                LinearLayout gl = row(); gl.setPadding(0, dp(12), 0, dp(4));
                TextView gt = caption("Obiettivo " + Util.fmt1(target) + " kg"); gt.setTextSize(13);
                gl.addView(gt, new LinearLayout.LayoutParams(0, -2, 1f));
                TextView gp = caption(pct + "% · mancano " + Util.fmt1(Math.max(0, last.kg - target)) + " kg"); gp.setTextSize(13);
                gl.addView(gp);
                hero.addView(gl);
                hero.addView(progressTrack(pct, WEIGHT, CARD2));
            }
            Util.Trend tr = weightTrend(weights);
            if (tr != null) {
                TextView tt = caption("Tendenza " + fmtKgWeek(tr.kgPerWeek)
                        + (tr.status == Util.Trend.FORECAST ? " · obiettivo previsto " + Util.fmtDate(tr.targetDate) : ""));
                tt.setTextSize(13.5f); tt.setPadding(0, dp(6), 0, 0);
                hero.addView(tt);
            }
            hero.setOnClickListener(v -> showTab("peso"));
        }

        // --- anelli di oggi
        int kcal = 0; double protein = 0;
        for (Db.Meal m : db.meals()) if (m.datetime.startsWith(today)) { kcal += m.kcal; protein += m.protein; }
        int water = db.waterOn(today);
        double kcalGoal = prefDouble("kcalGoal", 0), protGoal = prefDouble("proteinGoal", 0), waterGoal = prefDouble("waterGoal", 2000);
        LinearLayout rings = card();
        rings.setPadding(dp(18), dp(16), dp(18), dp(16));
        rings.addView(sectionTitle("target", CORAL, "Oggi"));
        LinearLayout rr = row();
        RingView rv = new RingView(this);
        rv.setData(new float[]{kcalGoal > 0 ? (float) (kcal / kcalGoal) : 0, protGoal > 0 ? (float) (protein / protGoal) : 0,
                waterGoal > 0 ? (float) (water / waterGoal) : 0}, new int[]{CORAL, VIOLET, ACCENT2});
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(dp(118), dp(118));
        rlp.rightMargin = dp(18);
        rr.addView(rv, rlp);
        LinearLayout legend = new LinearLayout(this); legend.setOrientation(LinearLayout.VERTICAL);
        legend.addView(ringLegend(CORAL, "Calorie", kcal + "", kcalGoal > 0 ? "/" + (int) kcalGoal + " kcal" : " kcal", v -> showTab("pasti")));
        legend.addView(ringLegend(VIOLET, "Proteine", fmtNum(protein), protGoal > 0 ? "/" + (int) protGoal + " g" : " g", v -> showTab("pasti")));
        legend.addView(ringLegend(ACCENT2, "Acqua", fmtNum(water / 1000.0), "/" + fmtNum(waterGoal / 1000.0) + " L", v -> showTab("acqua")));
        rr.addView(legend, new LinearLayout.LayoutParams(0, -2, 1f));
        rings.addView(rr);
        if (kcalGoal <= 0 || protGoal <= 0) {
            TextView hint = caption("Imposta gli obiettivi di calorie e proteine nelle Impostazioni per riempire gli anelli.");
            hint.setTextSize(13); hint.setPadding(0, dp(10), 0, 0);
            rings.addView(hint);
        }

        if (expanded()) addTwoCol(hero, rings, 1.1f);
        else { content.addView(hero); content.addView(rings); }

        // --- prossima iniezione
        LinearLayout inj = card();
        inj.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout ir = row();
        if (injs.isEmpty()) {
            LinearLayout txt = new LinearLayout(this); txt.setOrientation(LinearLayout.VERTICAL);
            txt.addView(sectionTitle("syringe", WARN, "Iniezione"));
            txt.addView(caption("Registra la prima iniezione: l'app calcola la prossima data e il sito da usare."));
            ir.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
        } else {
            Db.Injection last = injs.get(injs.size() - 1);
            String due = Util.addDays(last.datetime.substring(0, 10), 7);
            long days = Util.daysBetween(today, due);
            LinearLayout badge = new LinearLayout(this); badge.setOrientation(LinearLayout.VERTICAL);
            badge.setGravity(Gravity.CENTER);
            GradientDrawable bg = new GradientDrawable(); bg.setColor(tint(days <= 0 ? CORAL : WARN, 34)); bg.setCornerRadius(dp(16));
            badge.setBackground(bg);
            TextView bn = new TextView(this); bn.setText(days <= 0 ? "!" : String.valueOf(days)); bn.setTextSize(28);
            bn.setTypeface(BOLD); bn.setTextColor(darker(days <= 0 ? CORAL : WARN)); bn.setGravity(Gravity.CENTER);
            TextView bl = new TextView(this); bl.setText(days <= 0 ? "oggi" : days == 1 ? "giorno" : "giorni"); bl.setTextSize(12);
            bl.setTextColor(darker(days <= 0 ? CORAL : WARN)); bl.setGravity(Gravity.CENTER);
            badge.addView(bn); badge.addView(bl);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(dp(68), dp(68));
            blp.rightMargin = dp(14);
            ir.addView(badge, blp);
            LinearLayout txt = new LinearLayout(this); txt.setOrientation(LinearLayout.VERTICAL);
            TextView it = body(days < 0 ? "Iniezione in ritardo di " + (-days) + (days == -1 ? " giorno" : " giorni")
                    : days == 0 ? "Oggi è il giorno dell'iniezione" : "Prossima iniezione");
            it.setTypeface(SEMI); it.setPadding(0, 0, 0, 0);
            txt.addView(it);
            txt.addView(caption(Util.fmtDateShort(due) + " · sito: " + nextSite(last.site)));
            txt.addView(caption("Ultima dose " + Util.fmtDose(last.dose) + " mg"));
            ir.addView(txt, new LinearLayout.LayoutParams(0, -2, 1f));
            if (days <= 0) {
                Button reg = coloredBtn("Registra", CORAL, CORAL, v -> injectionForm(null));
                reg.setTextSize(14); reg.setMinHeight(dp(40)); reg.setMinimumHeight(dp(40));
                ir.addView(reg, new LinearLayout.LayoutParams(-2, -2));
            } else {
                ir.addView(new IconView(this, "chevron", CHEVRON), new LinearLayout.LayoutParams(dp(14), dp(14)));
            }
            inj.setOnClickListener(v -> showTab("iniezioni"));
        }
        inj.addView(ir);

        // --- consiglio IA
        LinearLayout ai = card();
        ai.setPadding(dp(18), dp(16), dp(18), dp(16));
        LinearLayout ar = row();
        View aic = iconCircle("🤖", VIOLET);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(44), dp(44)); alp.rightMargin = dp(14);
        ar.addView(aic, alp);
        LinearLayout at = new LinearLayout(this); at.setOrientation(LinearLayout.VERTICAL);
        TextView atT = body("Chiedi un consiglio"); atT.setTypeface(SEMI); atT.setPadding(0, 0, 0, 0);
        at.addView(atT);
        at.addView(caption(aiConfigured() ? "L'IA legge i tuoi progressi e ti risponde qui" : "Attiva l'IA gratis con Google Gemini"));
        ar.addView(at, new LinearLayout.LayoutParams(0, -2, 1f));
        ar.addView(new IconView(this, "chevron", CHEVRON), new LinearLayout.LayoutParams(dp(14), dp(14)));
        ai.addView(ar);
        ai.setOnClickListener(v -> showTab("ia"));

        if (expanded()) addTwoCol(inj, ai, 1f);
        else { content.addView(inj); content.addView(ai); }
    }

    /** Titolo di sezione di una card: icona piccola colorata + testo colorato. */
    LinearLayout sectionTitle(String icon, int color, String text) {
        LinearLayout r = row();
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(18), dp(18)); ilp.rightMargin = dp(6);
        r.addView(new IconView(this, icon, color), ilp);
        TextView t = new TextView(this); t.setText(text); t.setTextSize(15); t.setTypeface(SEMI); t.setTextColor(color);
        r.addView(t);
        r.setPadding(0, 0, 0, dp(6));
        return r;
    }

    TextView pill(String text, int color) {
        TextView t = new TextView(this); t.setText(text); t.setTextSize(13); t.setTypeface(SEMI);
        t.setTextColor(color == MUTED ? MUTED : darker(color));
        t.setPadding(dp(10), dp(4), dp(10), dp(4));
        GradientDrawable g = new GradientDrawable(); g.setColor(tint(color == MUTED ? MUTED : color, 30)); g.setCornerRadius(dp(999));
        t.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2); lp.topMargin = dp(4);
        t.setLayoutParams(lp);
        return t;
    }

    LinearLayout ringLegend(int color, String name, String value, String goal, View.OnClickListener l) {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.VERTICAL);
        r.setPadding(0, dp(3), 0, dp(3));
        TextView n = new TextView(this); n.setText(name); n.setTextSize(13); n.setTypeface(SEMI); n.setTextColor(color);
        r.addView(n);
        TextView v = new TextView(this);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(value);
        sb.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, value.length(), 0);
        int st = sb.length(); sb.append(goal);
        sb.setSpan(new android.text.style.ForegroundColorSpan(MUTED), st, sb.length(), 0);
        sb.setSpan(new android.text.style.RelativeSizeSpan(0.8f), st, sb.length(), 0);
        v.setText(sb); v.setTextSize(19); v.setTextColor(TEXT);
        r.addView(v);
        r.setOnClickListener(l);
        return r;
    }


    /** Riga di piccole statistiche in colonne (etichetta grigia sopra, valore sotto). */
    LinearLayout miniStats(List<String[]> cols) {
        LinearLayout r = row(); r.setGravity(Gravity.TOP);
        r.setPadding(0, dp(6), 0, dp(2));
        for (String[] col : cols) {
            LinearLayout cc = new LinearLayout(this); cc.setOrientation(LinearLayout.VERTICAL);
            TextView l = new TextView(this); l.setText(col[0]); l.setTextSize(12.5f); l.setTextColor(MUTED);
            TextView v = new TextView(this); v.setText(col[1]); v.setTextSize(16); v.setTypeface(SEMI); v.setTextColor(TEXT);
            v.setPadding(0, dp(2), 0, 0);
            cc.addView(l); cc.addView(v);
            r.addView(cc, new LinearLayout.LayoutParams(0, -2, 1f));
        }
        return r;
    }

    /** Tendenza sulle pesate delle ultime 4 settimane, verso l'obiettivo impostato. */
    Util.Trend weightTrend(List<Db.Weight> weights) {
        List<String> d = new ArrayList<>(); List<Double> k = new ArrayList<>();
        for (Db.Weight w : weights) { d.add(w.date); k.add(w.kg); }
        double target = prefDouble("targetKg", 0);
        return Util.trend(d, k, 28, target > 0 ? target : null);
    }

    static String fmtKgWeek(double v) {
        if (Math.abs(v) < 0.05) return "stabile";
        return Util.fmtSigned1(v) + " kg/settimana";
    }

    /** Card "Tendenza e previsione" della schermata Peso. */
    LinearLayout trendCard(List<Db.Weight> weights, double target) {
        LinearLayout c = gradientCard(WEIGHT, WEIGHT);
        LinearLayout top = row();
        LinearLayout.LayoutParams ilp = new LinearLayout.LayoutParams(dp(18), dp(18));
        ilp.rightMargin = dp(6);
        top.addView(new IconView(this, "trend", WEIGHT), ilp);
        top.addView(whiteLabel("Tendenza e previsione"));
        c.addView(top);
        Util.Trend t = weightTrend(weights);
        if (t == null) {
            c.addView(whiteBody("Servono almeno 3 pesate distribuite su una settimana per calcolare la tendenza."));
            return c;
        }
        c.addView(heroNumber(fmtKgWeek(t.kgPerWeek), 28));
        c.addView(whiteBody("Peso di tendenza " + Util.fmt1(t.trendKg) + " kg: calcolato su " + t.points + " pesate delle ultime 4 settimane, quindi risente meno degli sbalzi del singolo giorno."));
        String f;
        switch (t.status) {
            case Util.Trend.FORECAST:
                long days = Util.daysBetween(Util.today(), t.targetDate);
                f = "Al ritmo attuale raggiungi " + Util.fmt1(target) + " kg intorno al " + Util.fmtDate(t.targetDate)
                        + (days > 0 ? " (tra circa " + Math.round(days / 7.0) + " settimane)." : ".");
                break;
            case Util.Trend.REACHED: f = "Obiettivo raggiunto secondo la tendenza: ottimo lavoro!"; break;
            case Util.Trend.NOT_LOSING: f = "In questo periodo il peso non sta scendendo: nessuna previsione per l'obiettivo."; break;
            case Util.Trend.TOO_FAR: f = "Al ritmo attuale servirebbero più di 2 anni per l'obiettivo."; break;
            default: f = "Imposta il peso obiettivo nelle Impostazioni per vedere quando lo raggiungerai.";
        }
        TextView ft = body(f); ft.setPadding(0, dp(8), 0, dp(4));
        c.addView(ft);
        c.addView(caption("È una stima basata sulle ultime 4 settimane, non una promessa: il ritmo cambia nel tempo."));
        return c;
    }

    String changeSince(List<Db.Weight> weights, int days) {
        if (weights.isEmpty()) return "—";
        Db.Weight last = weights.get(weights.size() - 1);
        String from = Util.addDays(last.date, -days);
        Db.Weight ref = null;
        for (Db.Weight w : weights) if (w.date.compareTo(from) <= 0) ref = w;
        if (ref == null) ref = weights.get(0);
        if (ref == last) return "—";
        return Util.fmtSigned1(last.kg - ref.kg) + " kg";
    }

    String nextSite(String lastSite) {
        for (int i = 0; i < SITES.length; i++) {
            if (SITES[i].equals(lastSite)) return SITES[(i + 1) % SITES.length];
        }
        return SITES[0];
    }

    // ---------- PESO ----------
    void screenPeso() {
        content.addView(header("Peso", "Il tuo andamento nel tempo"));
        List<Db.Weight> weights = db.weights();
        LinearLayout c = card();
        ChartView chart = new ChartView(this);
        double target = prefDouble("targetKg", 0);
        chart.setData(weights, target > 0 ? target : null);
        c.addView(chart);
        if (!weights.isEmpty()) {
            Db.Weight last = weights.get(weights.size() - 1), first = weights.get(0);
            double min = weights.stream().mapToDouble(w -> w.kg).min().orElse(0);
            LinearLayout stats = row();
            String[][] cols = {{"Attuale", Util.fmt1(last.kg) + " kg"}, {"Inizio", Util.fmt1(first.kg) + " kg"}, {"Minimo", Util.fmt1(min) + " kg"}};
            for (String[] col : cols) {
                LinearLayout cc = new LinearLayout(this); cc.setOrientation(LinearLayout.VERTICAL);
                cc.setGravity(Gravity.CENTER);
                TextView lab = label(col[0]); lab.setGravity(Gravity.CENTER); lab.setPadding(0, dp(8), 0, dp(2));
                TextView val = new TextView(this); val.setText(col[1]); val.setTextSize(19);
                val.setTypeface(BOLD); val.setTextColor(TEXT); val.setGravity(Gravity.CENTER);
                cc.addView(lab); cc.addView(val);
                stats.addView(cc, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            c.addView(stats);
        }
        Button addW = primaryBtn("Aggiungi peso", v -> weightForm(null));
        View trendCard = trendCard(weights, target);
        if (expanded()) {
            LinearLayout side = new LinearLayout(this); side.setOrientation(LinearLayout.VERTICAL);
            LinearLayout hint = card();
            hint.addView(heading("Registra il peso"));
            hint.addView(caption("Pesati con regolarità, meglio al mattino a digiuno: l'andamento conta più del singolo giorno."));
            side.addView(trendCard);
            side.addView(hint);
            side.addView(addW);
            addTwoCol(c, side, 1.7f);
        } else {
            content.addView(c);
            content.addView(trendCard);
            content.addView(addW);
        }
        List<Db.Weight> rev = new ArrayList<>(weights);
        Collections.reverse(rev);
        List<View> items = new ArrayList<>();
        for (int idx = 0; idx < rev.size(); idx++) {
            Db.Weight w = rev.get(idx);
            Db.Weight prev = idx + 1 < rev.size() ? rev.get(idx + 1) : null;
            LinearLayout item = card();
            LinearLayout r = row();
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
            TextView kgT = new TextView(this); kgT.setText(Util.fmt1(w.kg) + " kg"); kgT.setTextSize(17);
            kgT.setTypeface(SEMI); kgT.setTextColor(TEXT);
            col.addView(kgT);
            String delta = prev == null ? "Prima pesata" : Util.fmtSigned1(w.kg - prev.kg) + " kg";
            TextView dT = caption(delta + (nz(w.note).isEmpty() ? "" : "  •  " + w.note)); dT.setTextSize(13.5f);
            if (prev != null && w.kg < prev.kg) dT.setTextColor(darker(GREEN));
            col.addView(dT);
            r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView dateT = new TextView(this); dateT.setText(Util.fmtDateShort(w.date)); dateT.setTextSize(15); dateT.setTextColor(MUTED);
            r.addView(dateT);
            item.addView(r);
            itemActions(item, () -> weightForm(w), () -> confirmDelete("questo peso", () -> { db.deleteWeight(w.id); showTab("peso"); }));
            items.add(item);
        }
        addGroup(items);
    }

    void weightForm(Db.Weight existing) {
        LinearLayout f = formLayout();
        String[] date = {existing != null ? existing.date : Util.today()};
        f.addView(label("Data")); f.addView(dateField(date));
        EditText kg = numInput("Peso in kg (es. 92,5)", existing != null ? String.valueOf(existing.kg).replace('.', ',') : "");
        f.addView(label("Peso (kg)")); f.addView(kg);
        EditText note = input("Nota (facoltativa)", existing != null ? existing.note : "", InputType.TYPE_CLASS_TEXT);
        f.addView(label("Nota")); f.addView(note);
        dialogForm(existing != null ? "Modifica peso" : "Nuovo peso", f, () -> {
            double v = Util.parseDouble(kg.getText().toString(), -1);
            if (v <= 0 || v > 500) { toast("Inserisci un peso valido in kg."); return; }
            db.saveWeight(existing != null ? existing.id : 0, date[0], v, note.getText().toString().trim());
            toast("Peso salvato."); showTab(currentTab.equals("home") ? "home" : "peso");
        });
    }

    // ---------- INIEZIONI ----------
    void screenIniezioni() {
        content.addView(header("Iniezioni", "Terapia settimanale e rotazione dei siti"));
        List<Db.Injection> injs = db.injections();
        LinearLayout c = gradientCard(WARN, CORAL);
        if (injs.isEmpty()) {
            c.addView(whiteLabel("Prossima iniezione"));
            c.addView(whiteBody("Nessuna iniezione registrata. Registra la prima: la prossima scadenza sarà calcolata a +7 giorni."));
        } else {
            Db.Injection last = injs.get(injs.size() - 1);
            String due = Util.addDays(last.datetime.substring(0, 10), 7);
            long days = Util.daysBetween(Util.today(), due);
            c.addView(whiteLabel("Prossima iniezione"));
            TextView bt = new TextView(this); bt.setText(Util.fmtDate(due)); bt.setTextSize(34);
            bt.setTypeface(BOLD); bt.setTextColor(TEXT);
            bt.setPadding(0, dp(4), 0, dp(2)); c.addView(bt);
            c.addView(whiteBody((days > 1 ? "Tra " + days + " giorni" : days == 1 ? "Domani" : days == 0 ? "Oggi!" : "In ritardo di " + (-days) + " giorni")
                    + "  •  Sito suggerito: " + nextSite(last.site)));
            c.addView(whiteBody("Ultima: " + Util.fmtDose(last.dose) + " mg, " + nz(last.site) + " (" + Util.fmtDateTime(last.datetime) + "). La dose è quella indicata dal tuo medico: qui la registri soltanto."));
        }
        content.addView(c);
        content.addView(primaryBtn("+ Registra iniezione", v -> injectionForm(null)));
        List<Db.Injection> rev = new ArrayList<>(injs);
        Collections.reverse(rev);
        List<View> injItems = new ArrayList<>();
        for (Db.Injection i : rev) {
            LinearLayout item = card();
            item.addView(listHeader("💉", WARN, Util.fmtDose(i.dose) + " mg — " + nz(i.site),
                    Util.fmtDateTime(i.datetime)
                    + (nz(i.batch).isEmpty() ? "" : "  •  Lotto " + i.batch)
                    + (nz(i.expiry).isEmpty() ? "" : "  •  Scad. " + i.expiry)
                    + (nz(i.note).isEmpty() ? "" : "\n" + i.note), ""));
            itemActions(item, () -> injectionForm(i), () -> confirmDelete("questa iniezione", () -> { db.deleteInjection(i.id); showTab("iniezioni"); }));
            injItems.add(item);
        }
        addGroup(injItems);
    }

    void injectionForm(Db.Injection existing) {
        LinearLayout f = formLayout();
        String[] dt = {existing != null ? existing.datetime : Util.nowDateTime()};
        f.addView(label("Data e ora")); f.addView(dateTimeField(dt));
        EditText dose = numInput("Dose in mg (es. 0,5)", existing != null ? String.valueOf(existing.dose).replace('.', ',') : "");
        f.addView(label("Dose (mg) — quella prescritta dal medico")); f.addView(dose);
        LinearLayout chips = row();
        java.util.List<Button> chipBtns = new ArrayList<>();
        for (String d : new String[]{"0,25", "0,5", "1", "1,7", "2,4"}) {
            Button chip = secondaryBtn(d, null);
            chip.setTextSize(15);
            chip.setOnClickListener(v -> {
                dose.setText(d);
                for (Button b : chipBtns) {
                    boolean sel = b == chip;
                    GradientDrawable g = new GradientDrawable();
                    g.setColor(sel ? WARN : CARD2); g.setCornerRadius(dp(10));
                    b.setBackground(g);
                    b.setTextColor(sel ? Color.WHITE : TEXT);
                }
            });
            chipBtns.add(chip);
            LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, -2, 1f);
            clp.rightMargin = dp(6);
            chips.addView(chip, clp);
        }
        f.addView(chips);
        String suggested = null;
        if (existing == null && !db.injections().isEmpty()) {
            List<Db.Injection> all = db.injections();
            suggested = nextSite(all.get(all.size() - 1).site);
        }
        Spinner site = spinner(SITES, existing != null ? existing.site : suggested);
        f.addView(label("Sito di iniezione" + (suggested != null ? " (suggerito: " + suggested + ")" : ""))); f.addView(site);
        EditText batch = input("Lotto (facoltativo)", existing != null ? existing.batch : "", InputType.TYPE_CLASS_TEXT);
        f.addView(label("Lotto")); f.addView(batch);
        EditText expiry = input("Scadenza penna (facoltativa)", existing != null ? existing.expiry : "", InputType.TYPE_CLASS_TEXT);
        f.addView(label("Scadenza")); f.addView(expiry);
        EditText note = input("Nota (facoltativa)", existing != null ? existing.note : "", InputType.TYPE_CLASS_TEXT);
        f.addView(label("Nota")); f.addView(note);
        dialogForm(existing != null ? "Modifica iniezione" : "Nuova iniezione", f, () -> {
            double d = Util.parseDouble(dose.getText().toString(), -1);
            if (d <= 0 || d > 20) { toast("Inserisci una dose valida in mg."); return; }
            Db.Injection i = existing != null ? existing : new Db.Injection();
            i.datetime = dt[0]; i.dose = d; i.site = (String) site.getSelectedItem();
            i.batch = batch.getText().toString().trim(); i.expiry = expiry.getText().toString().trim();
            i.note = note.getText().toString().trim();
            db.saveInjection(i);
            requestNotificationPermission();
            ReminderReceiver.schedule(this);
            toast("Iniezione salvata. Prossima: " + Util.fmtDate(Util.addDays(dt[0].substring(0, 10), 7)));
            showTab(currentTab.equals("home") ? "home" : "iniezioni");
        });
    }

    void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIF);
        }
    }

    // ---------- PASTI ----------
    void screenPasti() {
        content.addView(header("Pasti", "Calorie e proteine di ogni giorno"));
        String today = Util.today();
        int kcal = 0; double protein = 0;
        for (Db.Meal m : db.meals()) if (m.datetime.startsWith(today)) { kcal += m.kcal; protein += m.protein; }
        LinearLayout c = gradientCard(CORAL, WARN);
        double kcalGoal = prefDouble("kcalGoal", 0), protGoal = prefDouble("proteinGoal", 0);
        c.addView(whiteLabel("Totali di oggi"));
        TextView bt = new TextView(this); bt.setText(kcal + " kcal"); bt.setTextSize(34);
        bt.setTypeface(BOLD); bt.setTextColor(TEXT);
        bt.setPadding(0, dp(4), 0, dp(2)); c.addView(bt);
        if (kcalGoal > 0) c.addView(progressTrack((int) Math.min(100, kcal * 100 / kcalGoal), heroTint, CARD2));
        c.addView(whiteBody("Proteine: " + Util.fmt1(protein) + " g" + (protGoal > 0 ? " / " + (int) protGoal + " g" : "")
                + (kcalGoal > 0 ? "   •   Obiettivo: " + (int) kcalGoal + " kcal" : "")));
        content.addView(c);
        content.addView(primaryBtn("+ Aggiungi pasto", v -> mealForm(null)));
        addWaterCard();
        addFavoritesSection();
        addWeekNutritionCard(kcalGoal, protGoal);
        // raggruppa per giorno, più recente prima
        Map<String, List<Db.Meal>> byDay = new HashMap<>();
        for (Db.Meal m : db.meals()) byDay.computeIfAbsent(m.datetime.substring(0, 10), k -> new ArrayList<>()).add(m);
        List<String> days = new ArrayList<>(byDay.keySet());
        Collections.sort(days, Collections.reverseOrder());
        for (String day : days) {
            int dk = 0; double dp = 0;
            for (Db.Meal m : byDay.get(day)) { dk += m.kcal; dp += m.protein; }
            TextView dayH = heading(Util.fmtDate(day) + "  •  " + dk + " kcal  •  " + Util.fmt1(dp) + " g proteine");
            dayH.setTextSize(16); dayH.setPadding(dp(4), dp(10), 0, dp(8));
            content.addView(dayH);
            List<Db.Meal> meals = byDay.get(day);
            Collections.reverse(meals);
            List<View> mealItems = new ArrayList<>();
            for (Db.Meal m : meals) {
                LinearLayout item = card();
                String mealIcon = "Colazione".equals(m.type) ? "☕" : "Pranzo".equals(m.type) ? "🥗" : "Cena".equals(m.type) ? "🍽️" : "🍎";
                String extra = m.datetime.substring(11) + " · P " + fmtNum(m.protein) + " g"
                        + (m.carbs > 0 ? " · C " + fmtNum(m.carbs) + " g" : "")
                        + (m.fat > 0 ? " · G " + fmtNum(m.fat) + " g" : "")
                        + (m.satiety > 0 ? "\nSazietà " + m.satiety + "/5" : "")
                        + (m.nausea > 0 ? (m.satiety > 0 ? " · " : "\n") + "nausea " + m.nausea + "/5" : "")
                        + (nz(m.note).isEmpty() ? "" : "\n" + m.note);
                item.addView(listHeader(mealIcon, CORAL,
                        nz(m.type) + (nz(m.descr).isEmpty() ? "" : " — " + m.descr),
                        extra, m.kcal + " kcal"));
                mealActions(item, m);
                mealItems.add(item);
            }
            addGroup(mealItems);
        }
        if (days.isEmpty()) content.addView(body("Nessun pasto registrato."));
    }

    /** Acqua di oggi dentro Pasti: totale, barra, aggiunta veloce; «Dettagli» apre storico e altre quantità. */
    void addWaterCard() {
        String today = Util.today();
        int total = db.waterOn(today);
        double goal = prefDouble("waterGoal", 2000);
        LinearLayout c = card();
        LinearLayout top = row();
        top.addView(sectionTitle("drop", ACCENT2, "Acqua · oggi"), new LinearLayout.LayoutParams(0, -2, 1f));
        TextView more = new TextView(this); more.setText("Dettagli"); more.setTextSize(15); more.setTextColor(ACCENT);
        more.setPadding(dp(8), dp(4), 0, dp(4)); more.setOnClickListener(v -> showTab("acqua"));
        top.addView(more);
        c.addView(top);
        LinearLayout num = row(); num.setGravity(Gravity.BOTTOM);
        TextView big = new TextView(this); big.setText(fmtNum(total / 1000.0)); big.setTextSize(30); big.setTypeface(BOLD); big.setTextColor(TEXT);
        TextView of = new TextView(this); of.setText(" / " + fmtNum(goal / 1000.0) + " L" + (goal > 0 && total >= goal ? "  ✓" : ""));
        of.setTextSize(17); of.setTextColor(MUTED); of.setPadding(0, 0, 0, dp(4));
        num.addView(big); num.addView(of);
        c.addView(num);
        c.addView(progressTrack((int) Math.min(100, goal > 0 ? total * 100 / goal : 0), ACCENT2, CARD2));
        LinearLayout r = row();
        int[] amounts = {200, 250, 500};
        for (int i = 0; i < amounts.length; i++) {
            int ml = amounts[i];
            Button b = secondaryBtn("+" + ml + " ml", v -> { db.addWater(today, ml); showTab("pasti"); });
            b.setTextColor(ACCENT2);
            GradientDrawable g = new GradientDrawable(); g.setColor(tint(ACCENT2, 30)); g.setCornerRadius(dp(12));
            b.setBackground(g);
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i < amounts.length - 1) blp.rightMargin = dp(8);
            r.addView(b, blp);
        }
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2); rlp.topMargin = dp(4);
        c.addView(r, rlp);
        content.addView(c);
    }

    void mealForm(Db.Meal existing) {
        LinearLayout f = formLayout();
        String[] dt = {existing != null ? existing.datetime : Util.nowDateTime()};
        f.addView(label("Data e ora")); f.addView(dateTimeField(dt));
        Spinner type = spinner(MEAL_TYPES, existing != null ? existing.type : guessMealType());
        f.addView(label("Tipo")); f.addView(type);
        EditText descr = input("Es. pasta al pomodoro 80 g, una mela", existing != null ? existing.descr : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        EditText kcal = input("Calorie (kcal)", existing != null && existing.kcal > 0 ? "" + existing.kcal : "", InputType.TYPE_CLASS_NUMBER);
        EditText protein = numInput("Proteine in grammi", existing != null && existing.protein > 0 ? String.valueOf(existing.protein).replace('.', ',') : "");
        EditText carbs = numInput("Carboidrati in grammi (facoltativo)", existing != null && existing.carbs > 0 ? String.valueOf(existing.carbs).replace('.', ',') : "");
        EditText fat = numInput("Grassi in grammi (facoltativo)", existing != null && existing.fat > 0 ? String.valueOf(existing.fat).replace('.', ',') : "");
        EditText[] nutr = {kcal, protein, carbs, fat};
        f.addView(label("Descrizione")); f.addView(descr);

        TextView calcInfo = caption("");
        calcInfo.setVisibility(View.GONE);
        LinearLayout calcRow = row();
        Button aiBtn = coloredBtn("Calcola IA", VIOLET, VIOLET, null);
        aiBtn.setOnClickListener(v -> estimateMealWithAi(descr, nutr, calcInfo, aiBtn));
        Button tableBtn = secondaryBtn("Da tabella", v -> pickFood(descr, nutr, calcInfo));
        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(0, -2, 1f); lpA.rightMargin = dp(8);
        calcRow.addView(aiBtn, lpA);
        calcRow.addView(tableBtn, new LinearLayout.LayoutParams(0, -2, 1f));
        Button photoBtn = coloredBtn("Foto del piatto", CORAL, CORAL, null);
        photoBtn.setOnClickListener(v -> estimateMealFromPhoto(descr, nutr, calcInfo, photoBtn));
        f.addView(photoBtn);
        f.addView(calcRow); f.addView(calcInfo);

        f.addView(label("Calorie (kcal)")); f.addView(kcal);
        f.addView(label("Proteine (g) — importanti durante la dieta")); f.addView(protein);
        f.addView(label("Carboidrati (g)")); f.addView(carbs);
        f.addView(label("Grassi (g)")); f.addView(fat);
        int[] satiety = {existing != null ? existing.satiety : 3};
        f.addView(sliderField("Sazietà", satiety[0], 5, satiety));
        int[] nausea = {existing != null ? existing.nausea : 0};
        f.addView(sliderField("Nausea dopo il pasto", nausea[0], 5, nausea));
        EditText note = input("Nota (facoltativa)", existing != null ? existing.note : "", InputType.TYPE_CLASS_TEXT);
        f.addView(label("Nota")); f.addView(note);
        dialogForm(existing != null && existing.id > 0 ? "Modifica pasto" : "Nuovo pasto", f, () -> {
            Db.Meal m = existing != null ? existing : new Db.Meal();
            m.datetime = dt[0]; m.type = (String) type.getSelectedItem();
            m.descr = descr.getText().toString().trim();
            m.kcal = Util.parseInt(kcal.getText().toString(), 0);
            m.protein = Util.parseDouble(protein.getText().toString(), 0);
            m.carbs = Util.parseDouble(carbs.getText().toString(), 0);
            m.fat = Util.parseDouble(fat.getText().toString(), 0);
            m.satiety = satiety[0]; m.nausea = nausea[0];
            m.note = note.getText().toString().trim();
            db.saveMeal(m);
            toast("Pasto salvato."); showTab(currentTab.equals("home") ? "home" : "pasti");
        });
    }

    String guessMealType() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h < 11) return "Colazione";
        if (h < 15) return "Pranzo";
        if (h < 18) return "Spuntino";
        return "Cena";
    }

    static String fmtNum(double v) {
        return Math.abs(v - Math.round(v)) < 0.05 ? String.valueOf(Math.round(v)) : Util.fmt1(v);
    }

    /** Scrive kcal e macro nei campi: sostituisce i valori, oppure li somma se add è vero. */
    void setNutrition(EditText[] nutr, double[] v, boolean add) {
        for (int i = 0; i < 4; i++) {
            double cur = add ? Util.parseDouble(nutr[i].getText().toString(), 0) : 0;
            double val = cur + v[i];
            nutr[i].setText(i == 0 ? String.valueOf(Math.round(val)) : (val > 0 ? fmtNum(val) : ""));
        }
    }

    // ---------- FOTO DEL PIATTO ----------

    void estimateMealFromPhoto(EditText descr, EditText[] nutr, TextView info, Button btn) {
        if (!aiConfigured()) { setupGeminiDialog(() -> estimateMealFromPhoto(descr, nutr, info, btn)); return; }
        pendingPhoto = b64 -> {
            btn.setEnabled(false); btn.setText("Analizzo la foto…");
            info.setVisibility(View.VISIBLE); info.setText("Sto riconoscendo il pasto nella foto… (qualche secondo)");
            String notes = descr.getText().toString().trim();
            aiChat(prefs.getString("aiEndpoint", ""), prefs.getString("aiModel", ""), SecureStore.get(prefs, "aiKey"),
                    Foods.AI_PHOTO_PROMPT, notes.isEmpty() ? "Stima il pasto nella foto." : "Stima il pasto nella foto. Note dell'utente: " + notes,
                    b64, (text, err) -> {
                        btn.setEnabled(true); btn.setText("Foto del piatto");
                        if (err != null) { info.setText(err); return; }
                        double[] v = Foods.parseAiNutrition(text);
                        String det = Foods.parseAiDetail(text);
                        if (v == null || v[0] <= 0) {
                            info.setText(det.isEmpty() ? "Non riesco a riconoscere un pasto nella foto. Riprova con una foto più chiara, dall'alto." : det);
                            return;
                        }
                        setNutrition(nutr, v, false);
                        String name = Foods.parseAiString(text, "descrizione");
                        if (notes.isEmpty() && !name.isEmpty()) descr.setText(name);
                        info.setText("Stima dalla foto: " + Math.round(v[0]) + " kcal" + (det.isEmpty() ? "" : "\n" + det)
                                + "\nValori indicativi: controllali prima di salvare.");
                    });
        };
        new AlertDialog.Builder(this).setTitle("Foto del piatto")
                .setItems(new String[]{"Scatta una foto", "Scegli dalla galleria"}, (d, which) -> {
                    if (which == 0) {
                        Intent i = new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE);
                        i.putExtra(android.provider.MediaStore.EXTRA_OUTPUT, FileShareProvider.PHOTO_URI);
                        i.setClipData(ClipData.newRawUri("foto", FileShareProvider.PHOTO_URI));
                        i.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION);
                        FileShareProvider.photoFile(this).delete();
                        try { startActivityForResult(i, REQ_PHOTO_CAMERA); }
                        catch (Exception e) { toast("Nessuna app fotocamera disponibile: scegli una foto dalla galleria."); }
                    } else {
                        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
                        i.setType("image/*");
                        i.addCategory(Intent.CATEGORY_OPENABLE);
                        startActivityForResult(Intent.createChooser(i, "Scegli la foto del pasto"), REQ_PHOTO_PICK);
                    }
                })
                .setNegativeButton("Annulla", null).show();
    }

    /** Legge la foto, la raddrizza (EXIF), la riduce a 1024 px e la codifica in JPEG base64. */
    String loadPhotoBase64(Uri uri) throws Exception {
        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) { BitmapFactory.decodeStream(in, null, o); }
        if (o.outWidth <= 0) throw new java.io.IOException("immagine non leggibile");
        int sample = 1;
        while (Math.max(o.outWidth, o.outHeight) / (sample * 2) >= 1024) sample *= 2;
        BitmapFactory.Options o2 = new BitmapFactory.Options();
        o2.inSampleSize = sample;
        Bitmap bmp;
        try (InputStream in = getContentResolver().openInputStream(uri)) { bmp = BitmapFactory.decodeStream(in, null, o2); }
        if (bmp == null) throw new java.io.IOException("immagine non leggibile");
        int rot = 0;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            int or = new android.media.ExifInterface(in).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1);
            rot = or == 6 ? 90 : or == 3 ? 180 : or == 8 ? 270 : 0;
        } catch (Exception ignored) { }
        float scale = Math.min(1f, 1024f / Math.max(bmp.getWidth(), bmp.getHeight()));
        android.graphics.Matrix mx = new android.graphics.Matrix();
        mx.postScale(scale, scale);
        mx.postRotate(rot);
        Bitmap out = Bitmap.createBitmap(bmp, 0, 0, bmp.getWidth(), bmp.getHeight(), mx, true);
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        out.compress(Bitmap.CompressFormat.JPEG, 82, bos);
        return android.util.Base64.encodeToString(bos.toByteArray(), android.util.Base64.NO_WRAP);
    }

    void deliverPhoto(Uri uri) {
        PhotoCallback cb = pendingPhoto;
        pendingPhoto = null;
        if (cb == null) { toast("Riapri il pasto e riprova con la foto."); return; }
        new Thread(() -> {
            try {
                String b64 = loadPhotoBase64(uri);
                runOnUiThread(() -> cb.got(b64));
            } catch (Exception e) {
                runOnUiThread(() -> toast("Non riesco a leggere la foto. Riprova."));
            }
        }).start();
    }

    // ---------- PREFERITI ----------

    JSONArray favMeals() {
        try { return new JSONArray(prefs.getString("favMeals", "[]")); } catch (Exception e) { return new JSONArray(); }
    }

    Db.Meal mealFromFav(JSONObject o) {
        Db.Meal m = new Db.Meal();
        m.datetime = Util.nowDateTime();
        m.type = o.optString("type", guessMealType()); m.descr = o.optString("descr");
        m.kcal = o.optInt("kcal"); m.protein = o.optDouble("protein", 0);
        m.carbs = o.optDouble("carbs", 0); m.fat = o.optDouble("fat", 0); m.satiety = 3;
        return m;
    }

    void addFavorite(Db.Meal m) {
        try {
            JSONArray a = favMeals(), out = new JSONArray();
            out.put(new JSONObject().put("type", nz(m.type)).put("descr", nz(m.descr)).put("kcal", m.kcal)
                    .put("protein", m.protein).put("carbs", m.carbs).put("fat", m.fat));
            for (int i = 0; i < a.length() && out.length() < 12; i++)
                if (!a.getJSONObject(i).optString("descr").equals(nz(m.descr))) out.put(a.getJSONObject(i));
            prefs.edit().putString("favMeals", out.toString()).apply();
            toast("Aggiunto ai preferiti: lo trovi in cima alla pagina Pasti.");
        } catch (Exception e) { toast("Non sono riuscito a salvare il preferito."); }
    }

    void removeFavorite(int index) {
        JSONArray a = favMeals(), out = new JSONArray();
        for (int i = 0; i < a.length(); i++) if (i != index) out.put(a.opt(i));
        prefs.edit().putString("favMeals", out.toString()).apply();
    }

    void addFavoritesSection() {
        JSONArray a = favMeals();
        if (a.length() == 0) return;
        content.addView(label("Preferiti — tocca per aggiungerlo ora"));
        List<View> rows = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            int idx = i;
            LinearLayout item = card();
            item.addView(listHeader("⭐", WARN, o.optString("descr", o.optString("type")),
                    o.optString("type") + " · P " + fmtNum(o.optDouble("protein", 0)) + " g", o.optInt("kcal") + " kcal"));
            item.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(o.optString("descr"))
                    .setItems(new String[]{"Aggiungi ora", "Aggiungi e modifica", "Togli dai preferiti"}, (d, w) -> {
                        if (w == 0) { db.saveMeal(mealFromFav(o)); toast("Pasto aggiunto."); showTab("pasti"); }
                        else if (w == 1) mealForm(mealFromFav(o));
                        else { removeFavorite(idx); showTab("pasti"); }
                    }).setNegativeButton("Annulla", null).show());
            rows.add(item);
        }
        addGroup(rows);
    }

    /** Menu di un pasto: modifica, ripeti ora, preferito, elimina. */
    void mealActions(View item, Db.Meal m) {
        item.setClickable(true);
        View.OnClickListener open = v -> new AlertDialog.Builder(this)
                .setItems(new String[]{"Modifica", "Ripeti adesso", "Aggiungi ai preferiti", "Elimina"}, (d, which) -> {
                    if (which == 0) mealForm(m);
                    else if (which == 1) {
                        Db.Meal c = new Db.Meal();
                        c.datetime = Util.nowDateTime(); c.type = guessMealType(); c.descr = m.descr;
                        c.kcal = m.kcal; c.protein = m.protein; c.carbs = m.carbs; c.fat = m.fat; c.satiety = m.satiety;
                        db.saveMeal(c); toast("Pasto ripetuto con l'ora di adesso."); showTab("pasti");
                    } else if (which == 2) { addFavorite(m); showTab("pasti"); }
                    else confirmDelete("questo pasto", () -> { db.deleteMeal(m.id); showTab("pasti"); });
                })
                .setNegativeButton("Annulla", null).show();
        item.setOnClickListener(open);
        item.setOnLongClickListener(v -> { open.onClick(v); return true; });
    }

    // ---------- GRAFICI ----------

    static final String[] DOW = {"lun", "mar", "mer", "gio", "ven", "sab", "dom"};
    String[] last7Labels() {
        String[] l = new String[7];
        String today = Util.today();
        for (int i = 0; i < 7; i++) {
            java.time.LocalDate d = Util.localDate(Util.addDays(today, i - 6));
            l[i] = i == 6 ? "oggi" : DOW[d.getDayOfWeek().getValue() - 1];
        }
        return l;
    }

    void addWeekNutritionCard(double kcalGoal, double protGoal) {
        List<String> dts = new ArrayList<>(); List<Double> kc = new ArrayList<>(), pr = new ArrayList<>();
        for (Db.Meal m : db.meals()) { dts.add(m.datetime); kc.add((double) m.kcal); pr.add(m.protein); }
        String today = Util.today();
        double[] k = Util.dailySums(today, 7, dts, kc), p = Util.dailySums(today, 7, dts, pr);
        int days = 0; double sk = 0, sp = 0;
        for (int i = 0; i < 7; i++) if (k[i] > 0 || p[i] > 0) { days++; sk += k[i]; sp += p[i]; }
        if (days == 0) return;
        LinearLayout c = card();
        c.addView(heading("Ultimi 7 giorni"));
        c.addView(caption((days == 1 ? "Nell'unico giorno registrato: " : "Media nei " + days + " giorni registrati: ")
                + Math.round(sk / days) + " kcal e " + Math.round(sp / days) + " g di proteine al giorno."
                + (protGoal > 0 ? " Obiettivo proteine: " + (int) protGoal + " g." : "")));
        String[] labels = last7Labels();
        c.addView(label("Calorie" + (kcalGoal > 0 ? " — linea: obiettivo " + (int) kcalGoal : "")));
        BarsView bk = new BarsView(this, CORAL);
        float[] fk = new float[7]; for (int i = 0; i < 7; i++) fk[i] = (float) k[i];
        bk.setData(fk, labels, (float) kcalGoal); bk.setSolid(true); bk.setShowValues(true, 0);
        c.addView(bk, new LinearLayout.LayoutParams(-1, dp(150)));
        c.addView(label("Proteine (g)" + (protGoal > 0 ? " — linea: obiettivo " + (int) protGoal : "")));
        BarsView bp = new BarsView(this, VIOLET);
        float[] fp = new float[7]; for (int i = 0; i < 7; i++) fp[i] = (float) p[i];
        bp.setData(fp, labels, (float) protGoal); bp.setShowValues(true, 0);
        c.addView(bp, new LinearLayout.LayoutParams(-1, dp(150)));
        content.addView(c);
    }

    void addNauseaByDayCard() {
        List<String> inj = new ArrayList<>();
        for (Db.Injection i : db.injections()) inj.add(i.datetime);
        List<String> dates = new ArrayList<>(); List<Integer> vals = new ArrayList<>();
        for (Db.Symptom s : db.symptoms()) { dates.add(s.date); vals.add(s.nausea); }
        Util.ByInjectionDay b = Util.byInjectionDay(inj, dates, vals);
        LinearLayout c = card();
        c.addView(heading("Nausea nei giorni dopo l'iniezione"));
        if (b.total < 5) {
            c.addView(caption("Quando avrai almeno 5 giorni di sintomi registrati dopo un'iniezione, qui vedrai in quali giorni la nausea è più forte. Utile da mostrare al medico."));
            content.addView(c);
            return;
        }
        float[] v = new float[7];
        String[] l = {"inie.", "+1", "+2", "+3", "+4", "+5", "+6"};
        for (int i = 0; i < 7; i++) v[i] = (float) b.avg[i];
        BarsView bv = new BarsView(this, VIOLET);
        bv.setData(v, l, 0); bv.setSolid(true); bv.setShowValues(true, 1);
        c.addView(bv, new LinearLayout.LayoutParams(-1, dp(150)));
        int peak = b.peakDay();
        c.addView(caption("Media della nausea (0–5) per giorno dopo l'iniezione, su " + b.total + " giorni registrati."
                + (peak >= 0 && b.avg[peak] > 0 ? " Il giorno più difficile di solito è " + (peak == 0 ? "quello dell'iniezione" : peak == 1 ? "il giorno dopo" : peak + " giorni dopo") + "." : "")));
        content.addView(c);
    }

    void estimateMealWithAi(EditText descr, EditText[] nutr, TextView info, Button btn) {
        String d = descr.getText().toString().trim();
        if (d.isEmpty()) { toast("Scrivi prima cosa hai mangiato, con le quantità se le sai."); return; }
        if (!aiConfigured()) { setupGeminiDialog(() -> estimateMealWithAi(descr, nutr, info, btn)); return; }
        btn.setEnabled(false); btn.setText("Calcolo…");
        info.setVisibility(View.VISIBLE); info.setText("Sto stimando le calorie… (se il servizio è occupato riprovo da solo, può volerci qualche secondo)");
        aiChat(prefs.getString("aiEndpoint", ""), prefs.getString("aiModel", ""), SecureStore.get(prefs, "aiKey"),
                Foods.AI_SYSTEM_PROMPT, "Pasto: " + d, (text, err) -> {
                    btn.setEnabled(true); btn.setText("Calcola IA");
                    if (err != null) { info.setText(err); return; }
                    double[] v = Foods.parseAiNutrition(text);
                    if (v == null) { info.setText("Non sono riuscito a leggere la stima. Riprova o descrivi meglio il pasto."); return; }
                    setNutrition(nutr, v, false);
                    String det = Foods.parseAiDetail(text);
                    info.setText("Stima IA: " + Math.round(v[0]) + " kcal" + (det.isEmpty() ? "" : "\n" + det)
                            + "\nValori indicativi: controllali prima di salvare.");
                });
    }

    static final String GEMINI_ENDPOINT = "https://generativelanguage.googleapis.com/v1beta/openai";
    static final String GEMINI_MODEL = AiRetry.GEMINI_DEFAULT;

    /** Configurazione guidata di Google Gemini (piano gratuito): basta incollare la chiave. */
    void setupGeminiDialog(Runnable after) {
        LinearLayout f = formLayout();
        f.setPadding(dp(22), dp(10), dp(22), dp(4));
        f.addView(body("Per calcolare le calorie dentro l'app serve una chiave IA. Google Gemini la dà gratis, senza carta di credito:"));
        f.addView(caption("1. Tocca \"Ottieni la chiave\" e accedi con il tuo account Google.\n"
                + "2. Tocca \"Create API key\" e copia la chiave.\n"
                + "3. Torna qui, incollala sotto e tocca Salva."));
        f.addView(secondaryBtn("Ottieni la chiave", v -> {
            try { startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey"))); }
            catch (Exception e) { toast("Apri aistudio.google.com/apikey dal browser."); }
        }));
        EditText key = input("Incolla qui la chiave", "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        f.addView(label("Chiave API")); f.addView(key);
        f.addView(caption("La chiave resta solo sul telefono, cifrata. Il piano gratuito ha un limite di richieste al giorno; con il piano gratuito Google può usare i testi inviati per migliorare i suoi servizi."));
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Calcolo calorie con IA").setView(f)
                .setPositiveButton("Salva", null).setNegativeButton("Annulla", null).create();
        dlg.setOnShowListener(x -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String k = key.getText().toString().trim();
            if (k.length() < 20) { toast("Incolla la chiave copiata dal sito di Google (è lunga, inizia di solito con AIza)."); return; }
            prefs.edit().putString("aiEndpoint", GEMINI_ENDPOINT).putString("aiModel", GEMINI_MODEL).apply();
            SecureStore.put(prefs, "aiKey", k);
            dlg.dismiss();
            toast("IA configurata.");
            if (after != null) after.run();
        }));
        dlg.show();
    }

    /** Scelta di un alimento dalla tabella: cerca, indica la quantità, somma ai valori del pasto. */
    void pickFood(EditText descr, EditText[] nutr, TextView info) {
        LinearLayout box = formLayout();
        box.setPadding(dp(22), dp(10), dp(22), dp(4));
        EditText search = input("Cerca (es. pasta, yogurt, mela)", "", InputType.TYPE_CLASS_TEXT);
        LinearLayout list = formLayout();
        ScrollView sv = new ScrollView(this);
        sv.addView(list);
        box.addView(search);
        box.addView(sv, new LinearLayout.LayoutParams(-1, dp(360)));
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle("Aggiungi alimento").setView(box)
                .setNegativeButton("Fine", null).create();
        Runnable[] render = new Runnable[1];
        render[0] = () -> {
            list.removeAllViews();
            String q = search.getText().toString();
            List<Foods.Food> res = Foods.search(q, 60);
            List<Foods.Food> recent = new ArrayList<>();
            if (q.trim().isEmpty()) for (String n : prefs.getString("recentFoods", "").split("\\|")) {
                Foods.Food rf = Foods.byName(n); if (rf != null) recent.add(rf);
            }
            if (res.isEmpty()) list.addView(caption("Nessun alimento trovato. Prova un'altra parola, oppure usa il calcolo con IA."));
            String cat = null;
            if (!recent.isEmpty()) {
                list.addView(label("Recenti"));
                for (Foods.Food fd : recent) list.addView(foodRow(fd, () -> askAmount(fd, dlg, descr, nutr, info, search)));
            }
            for (Foods.Food fd : res) {
                if (q.trim().isEmpty() && !fd.category.equals(cat)) { cat = fd.category; list.addView(label(cat)); }
                list.addView(foodRow(fd, () -> askAmount(fd, dlg, descr, nutr, info, search)));
            }
            sv.scrollTo(0, 0);
        };
        search.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(android.text.Editable e) { render[0].run(); }
        });
        render[0].run();
        dlg.show();
        if (dlg.getWindow() != null) {
            int w = Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - dp(32));
            dlg.getWindow().setLayout(w, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    View foodRow(Foods.Food fd, Runnable onTap) {
        LinearLayout r = formLayout();
        r.setPadding(dp(4), dp(10), dp(4), dp(10));
        TextView n = body(fd.name); n.setPadding(0, 0, 0, 0);
        r.addView(n);
        TextView c = caption(Math.round(fd.kcal) + " kcal per 100 " + fd.unit + "  ·  " + fd.portionLabel + " = "
                + Math.round(fd.portion) + " " + fd.unit + " (" + Math.round(fd.kcal * fd.portion / 100) + " kcal)");
        c.setTextSize(13); c.setPadding(0, dp(1), 0, 0);
        r.addView(c);
        r.setOnClickListener(v -> onTap.run());
        r.setBackgroundResource(android.R.drawable.list_selector_background);
        return r;
    }

    void askAmount(Foods.Food fd, AlertDialog picker, EditText descr, EditText[] nutr, TextView info, EditText search) {
        LinearLayout f = formLayout();
        f.setPadding(dp(22), dp(10), dp(22), dp(4));
        f.addView(label("Quantità (" + fd.unit + ")"));
        EditText amount = numInput("Quantità in " + fd.unit, fmtNum(fd.portion));
        amount.setSelection(amount.length());
        f.addView(amount);
        TextView prev = caption("");
        Runnable upd = () -> {
            double[] v = fd.forAmount(Util.parseDouble(amount.getText().toString(), 0));
            prev.setText(Math.round(v[0]) + " kcal  ·  proteine " + Util.fmt1(v[1]) + " g  ·  carboidrati "
                    + Util.fmt1(v[2]) + " g  ·  grassi " + Util.fmt1(v[3]) + " g");
        };
        LinearLayout quick = row();
        double[] mult = {0.5, 1, 2};
        String[] names = {"½ porzione", "1 porzione", "2 porzioni"};
        for (int i = 0; i < 3; i++) {
            double m = mult[i];
            Button b = secondaryBtn(names[i], v -> { amount.setText(fmtNum(fd.portion * m)); amount.setSelection(amount.length()); });
            b.setTextSize(14); b.setMinHeight(dp(40)); b.setMinimumHeight(dp(40)); b.setPadding(dp(6), 0, dp(6), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i < 2) lp.rightMargin = dp(6);
            quick.addView(b, lp);
        }
        f.addView(quick);
        f.addView(caption(fd.portionLabel + " = " + Math.round(fd.portion) + " " + fd.unit));
        f.addView(prev);
        amount.addTextChangedListener(new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence c, int a, int b, int d) {}
            public void onTextChanged(CharSequence c, int a, int b, int d) {}
            public void afterTextChanged(android.text.Editable e) { upd.run(); }
        });
        upd.run();
        new AlertDialog.Builder(this).setTitle(fd.name).setView(f)
                .setPositiveButton("Aggiungi", (d, w) -> {
                    double q = Util.parseDouble(amount.getText().toString(), 0);
                    if (q <= 0) { toast("Indica una quantità maggiore di zero."); return; }
                    setNutrition(nutr, fd.forAmount(q), true);
                    String item = fd.name.replaceAll("\\s*\\(.*?\\)", "") + " " + fmtNum(q) + " " + fd.unit;
                    String cur = descr.getText().toString().trim();
                    descr.setText(cur.isEmpty() ? item : cur + ", " + item);
                    info.setVisibility(View.VISIBLE);
                    info.setText("Aggiunto: " + item + " (" + Math.round(fd.forAmount(q)[0]) + " kcal). Totale: "
                            + nutr[0].getText() + " kcal.");
                    rememberFood(fd.name);
                    search.setText("");
                    toast("Aggiunto: " + item + ". Puoi aggiungerne altri o toccare Fine.");
                })
                .setNegativeButton("Indietro", null).show();
    }

    void rememberFood(String name) {
        List<String> r = new ArrayList<>();
        r.add(name);
        for (String n : prefs.getString("recentFoods", "").split("\\|"))
            if (!n.isEmpty() && !n.equals(name) && r.size() < 6) r.add(n);
        prefs.edit().putString("recentFoods", String.join("|", r)).apply();
    }

    // ---------- ALTRO ----------
    void screenAltro() {
        content.addView(header("Altro", "Diario e impostazioni"));

        content.addView(groupLabel("Diario"));
        List<View> diario = new ArrayList<>();
        diario.add(settingRow("heart", VIOLET, "Sintomi e benessere", "", v -> showTab("sintomi")));
        diario.add(settingRow("sparkles", VIOLET, "Consigli IA", "", v -> showTab("ia")));
        addGroup(diario);

        content.addView(groupLabel("Impostazioni"));
        List<View> imp = new ArrayList<>();
        String th = prefs.getString("theme", "auto");
        imp.add(settingRow("moon", Color.rgb(88, 86, 214), "Aspetto",
                th.equals("light") ? "Chiaro" : th.equals("dark") ? "Scuro" : "Automatico", v -> themeSheet()));
        String tk = prefs.getString("targetKg", "");
        imp.add(settingRow("person", WEIGHT, "Profilo e obiettivi", tk.isEmpty() ? "" : tk.replace('.', ',') + " kg", v -> profileSheet()));
        imp.add(settingRow("bell", RED, "Promemoria iniezione", reminderSummary(), v -> reminderSheet()));
        imp.add(settingRow("cloud", ACCENT, "Backup", prefs.getString("autoBackupUri", "").isEmpty() ? "Manuale" : "Automatico", v -> showTab("backup")));
        imp.add(settingRow("download", GREEN, "Aggiornamenti", BuildConfig.VERSION_NAME, v -> updatesSheet()));
        addGroup(imp);

        TextView foot = caption("Forma " + BuildConfig.VERSION_NAME + " · i dati restano solo su questo telefono.\n"
                + "Non sostituisce il parere del medico: per dose e terapia segui le sue indicazioni.");
        foot.setGravity(Gravity.CENTER); foot.setTextSize(13);
        foot.setPadding(dp(16), dp(18), dp(16), dp(8));
        content.addView(foot);
    }
    TextView groupLabel(String s) {
        TextView t = label(s); t.setPadding(dp(18), dp(10), 0, dp(6)); return t;
    }
    /** Riga stile Impostazioni iPhone: icona colorata, titolo, valore in grigio, freccia. */
    LinearLayout settingRow(String icon, int color, String title, String value, View.OnClickListener l) {
        LinearLayout r = listHeader(icon, color, title, null, value);
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(dp(16), dp(16));
        clp.leftMargin = dp(8);
        r.addView(new IconView(this, "chevron", CHEVRON), clp);
        r.setMinimumHeight(dp(52));
        r.setClickable(true);
        r.setOnClickListener(l);
        return r;
    }
    /** Riga d'azione centrata o allineata, testo colorato (blu o rosso), per liste raggruppate. */
    TextView linkRow(String s, int color, View.OnClickListener l) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(16.5f); t.setTextColor(color);
        t.setMinHeight(dp(48)); t.setGravity(Gravity.CENTER_VERTICAL);
        t.setClickable(true); t.setOnClickListener(l);
        return t;
    }
    String reminderSummary() {
        if (!prefs.getBoolean("reminderOn", true)) return "Spento";
        int wd = prefs.getInt("injWeekday", Calendar.MONDAY);
        String n = WEEKDAYS[0];
        for (int i = 0; i < 7; i++) if (WEEKDAY_CAL[i] == wd) n = WEEKDAYS[i];
        return n.substring(0, 3) + " " + String.format(Locale.ROOT, "%02d:%02d", prefs.getInt("injHour", 9), prefs.getInt("injMinute", 0));
    }
    Switch switchRow(String text, boolean on) {
        Switch sw = new Switch(this);
        sw.setText(text); sw.setTextColor(TEXT); sw.setTextSize(16.5f); sw.setMinHeight(dp(52));
        sw.setChecked(on);
        return sw;
    }

    void themeSheet() {
        String cur = prefs.getString("theme", "auto");
        String[] keys = {"auto", "light", "dark"};
        String[] names = {"Automatico (come il telefono)", "Chiaro", "Scuro"};
        Runnable[] acts = new Runnable[3];
        for (int i = 0; i < 3; i++) {
            final String k = keys[i];
            if (k.equals(cur)) names[i] = names[i] + "  ✓";
            acts[i] = () -> { if (!k.equals(prefs.getString("theme", "auto"))) { prefs.edit().putString("theme", k).apply(); recreate(); } };
        }
        actionSheet(names, acts, -1);
    }

    void profileSheet() {
        LinearLayout f = formLayout();
        EditText height = numInput("Es. 175", prefs.getString("heightCm", ""));
        f.addView(label("Altezza (cm) — per l'IMC")); f.addView(height);
        EditText target = numInput("Es. 85", prefs.getString("targetKg", ""));
        f.addView(label("Peso obiettivo (kg)")); f.addView(target);
        EditText kcalGoal = input("Es. 1800", prefs.getString("kcalGoal", ""), InputType.TYPE_CLASS_NUMBER);
        f.addView(label("Calorie al giorno (kcal)")); f.addView(kcalGoal);
        EditText protGoal = input("Es. 110", prefs.getString("proteinGoal", ""), InputType.TYPE_CLASS_NUMBER);
        f.addView(label("Proteine al giorno (g)")); f.addView(protGoal);
        EditText waterGoal = input("Es. 2000", prefs.getString("waterGoal", "2000"), InputType.TYPE_CLASS_NUMBER);
        f.addView(label("Acqua al giorno (ml)")); f.addView(waterGoal);
        sheet("Profilo e obiettivi", f, "Salva", () -> {
            prefs.edit().putString("heightCm", height.getText().toString().trim())
                    .putString("targetKg", target.getText().toString().trim())
                    .putString("kcalGoal", kcalGoal.getText().toString().trim())
                    .putString("proteinGoal", protGoal.getText().toString().trim())
                    .putString("waterGoal", waterGoal.getText().toString().trim()).apply();
            toast("Obiettivi salvati.");
            showTab("altro");
        });
    }

    void reminderSheet() {
        LinearLayout f = formLayout();
        Switch sw = switchRow("Promemoria settimanale", prefs.getBoolean("reminderOn", true));
        f.addView(sw);
        int curWd = prefs.getInt("injWeekday", Calendar.MONDAY);
        String curWdName = WEEKDAYS[0];
        for (int i = 0; i < 7; i++) if (WEEKDAY_CAL[i] == curWd) curWdName = WEEKDAYS[i];
        Spinner weekday = spinner(WEEKDAYS, curWdName);
        f.addView(label("Giorno dell'iniezione")); f.addView(weekday);
        String[] time = {String.format(Locale.ROOT, "%02d:%02d", prefs.getInt("injHour", 9), prefs.getInt("injMinute", 0))};
        Button timeBtn = secondaryBtn(time[0], null);
        timeBtn.setOnClickListener(v -> pickTime(time[0], t -> { time[0] = t; timeBtn.setText(t); }));
        f.addView(label("Ora del promemoria")); f.addView(timeBtn);
        Switch wk = switchRow("Riepilogo della domenica (ore 19)", prefs.getBoolean("weeklyOn", true));
        LinearLayout.LayoutParams wlp = new LinearLayout.LayoutParams(-1, -2); wlp.topMargin = dp(10);
        f.addView(wk, wlp);
        TextView wc = caption("Peso, calorie e proteine della settimana; toccando la notifica l'IA fa il punto e ti dà un consiglio.");
        wc.setTextSize(13); f.addView(wc);
        sheet("Promemoria", f, "Salva", () -> {
            String[] p = time[0].split(":");
            prefs.edit().putBoolean("reminderOn", sw.isChecked())
                    .putInt("injWeekday", WEEKDAY_CAL[weekday.getSelectedItemPosition()])
                    .putInt("injHour", Integer.parseInt(p[0])).putInt("injMinute", Integer.parseInt(p[1]))
                    .putBoolean("weeklyOn", wk.isChecked()).apply();
            if (sw.isChecked()) ReminderReceiver.schedule(this); else ReminderReceiver.cancel(this);
            if (sw.isChecked() || wk.isChecked()) requestNotificationPermission();
            toast("Promemoria salvato.");
            showTab("altro");
        });
    }

    void updatesSheet() {
        LinearLayout f = formLayout();
        f.addView(body("Hai la versione " + BuildConfig.VERSION_NAME + "."));
        TextView c = caption("Quando esce una versione nuova te lo dice l'app: tocchi «Aggiorna», lei la scarica e controlla che sia autentica.");
        c.setPadding(0, dp(2), 0, dp(8)); f.addView(c);
        Switch auto = switchRow("Controlla da solo all'apertura", prefs.getBoolean("autoUpdateCheck", true));
        auto.setOnCheckedChangeListener((b, on) -> prefs.edit().putBoolean("autoUpdateCheck", on).apply());
        f.addView(auto);
        android.app.Dialog[] d = new android.app.Dialog[1];
        f.addView(primaryBtn("Controlla adesso", v -> { if (d[0] != null) d[0].dismiss(); new UpdateChecker(this).check(true); }));
        d[0] = sheet("Aggiornamenti", f, null, null);
    }

    // ---------- BACKUP ----------
    void screenBackup() {
        content.addView(header("Backup", "I dati sono solo su questo telefono: tienine una copia"));

        content.addView(groupLabel("Automatico, ogni domenica"));
        List<View> auto = new ArrayList<>();
        String abUri = prefs.getString("autoBackupUri", ""), abErr = prefs.getString("autoBackupError", "");
        long abLast = prefs.getLong("autoBackupLast", 0);
        if (abUri.isEmpty()) {
            TextView t = caption("L'app aggiorna da sola un file di backup dove vuoi tu. Consigliato: Google Drive, così i dati si salvano anche se perdi il telefono.");
            auto.add(t);
            auto.add(linkRow("Attiva backup automatico", ACCENT, v -> chooseAutoBackupFile()));
        } else {
            String when = abLast > 0 ? new java.text.SimpleDateFormat("EEE d MMM, HH:mm", Locale.ITALIAN).format(new java.util.Date(abLast)) : "mai";
            TextView st = body(abErr.isEmpty() ? "Attivo · ultimo backup " + when : abErr);
            st.setTextColor(abErr.isEmpty() ? GREEN : RED);
            auto.add(st);
            auto.add(linkRow("Fai il backup ora", ACCENT, v -> new Thread(() -> {
                boolean ok = WeeklyReceiver.runBackupIfDue(getApplicationContext(), true);
                runOnUiThread(() -> { toast(ok ? "Backup salvato." : "Backup non riuscito: scegli di nuovo il file."); showTab("backup"); });
            }).start()));
            auto.add(linkRow("Cambia file", ACCENT, v -> chooseAutoBackupFile()));
            auto.add(linkRow("Disattiva", RED, v -> {
                prefs.edit().remove("autoBackupUri").remove("autoBackupLast").remove("autoBackupError").apply();
                showTab("backup");
            }));
        }
        addGroup(auto);

        content.addView(groupLabel("Manuale"));
        List<View> man = new ArrayList<>();
        man.add(linkRow("Esporta backup (JSON)", ACCENT, v -> createDoc("forma-backup.json", "application/json", REQ_EXPORT)));
        man.add(linkRow("Esporta per Excel (CSV)", ACCENT, v -> createDoc("forma.csv", "text/csv", REQ_CSV)));
        addGroup(man);

        content.addView(groupLabel("Ripristino"));
        List<View> rip = new ArrayList<>();
        rip.add(linkRow("Importa un backup…", ACCENT, v -> new AlertDialog.Builder(this)
                .setTitle("Importare un backup?")
                .setMessage("I dati attuali verranno sostituiti da quelli del file. Prima l'app salva da sola una copia dei dati attuali, così puoi tornare indietro.")
                .setPositiveButton("Scegli file", (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, REQ_IMPORT);
                })
                .setNegativeButton("Annulla", null)
                .show()));
        rip.add(linkRow("Annulla l'ultimo import", RED, v -> restoreLastSafetyBackup()));
        addGroup(rip);
    }

    // ---------- SINTOMI ----------
    void screenSintomi() {
        content.addView(header("Sintomi e benessere", "Una riga al giorno per capire come stai"));
        content.addView(primaryBtn("+ Registra oggi", v -> symptomForm(null)));
        addNauseaByDayCard();
        List<Db.Symptom> rev = new ArrayList<>(db.symptoms());
        Collections.reverse(rev);
        List<View> symItems = new ArrayList<>();
        if (rev.isEmpty()) content.addView(body("Nessuna registrazione. Una riga al giorno aiuta a capire come reagisci alla terapia."));
        for (Db.Symptom s : rev) {
            LinearLayout item = card();
            item.addView(listHeader("🩺", VIOLET, Util.fmtDate(s.date),
                    "Nausea " + s.nausea + "/5  •  Vomito " + s.vomito + "/5  •  Reflusso " + s.reflusso + "/5  •  Stipsi " + s.stipsi + "/5  •  Diarrea " + s.diarrea + "/5\n"
                    + "Fame " + s.fame + "/5  •  Energia " + s.energia + "/5  •  Umore " + s.umore + "/5"
                    + (nz(s.note).isEmpty() ? "" : "\n" + s.note), ""));
            itemActions(item, () -> symptomForm(s), () -> confirmDelete("questa registrazione", () -> { db.deleteSymptom(s.id); showTab("sintomi"); }));
            symItems.add(item);
        }
        addGroup(symItems);
    }

    void symptomForm(Db.Symptom existing) {
        LinearLayout f = formLayout();
        String[] date = {existing != null ? existing.date : Util.today()};
        f.addView(label("Data")); f.addView(dateField(date));
        String[] names = {"Nausea", "Vomito", "Reflusso", "Stipsi", "Diarrea", "Fame / appetito", "Energia", "Umore"};
        int[] vals = existing != null
                ? new int[]{existing.nausea, existing.vomito, existing.reflusso, existing.stipsi, existing.diarrea, existing.fame, existing.energia, existing.umore}
                : new int[]{0, 0, 0, 0, 0, 3, 3, 3};
        int[][] holders = new int[8][1];
        for (int i = 0; i < 8; i++) f.addView(sliderField(names[i], vals[i], 5, holders[i]));
        EditText note = input("Nota (facoltativa)", existing != null ? existing.note : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        f.addView(label("Nota")); f.addView(note);
        dialogForm(existing != null ? "Modifica sintomi" : "Sintomi del giorno", f, () -> {
            Db.Symptom s = existing != null ? existing : new Db.Symptom();
            s.date = date[0];
            s.nausea = holders[0][0]; s.vomito = holders[1][0]; s.reflusso = holders[2][0]; s.stipsi = holders[3][0];
            s.diarrea = holders[4][0]; s.fame = holders[5][0]; s.energia = holders[6][0]; s.umore = holders[7][0];
            s.note = note.getText().toString().trim();
            if (db.saveSymptom(s) < 0) {
                toast("Esiste già una registrazione dei sintomi per quella data: modifica quella.");
                showTab("sintomi");
                return;
            }
            toast("Salvato."); showTab("sintomi");
        });
    }

    // ---------- ACQUA ----------
    void screenAcqua() {
        content.addView(header("Acqua", "Oggi e ultimi 7 giorni"));
        String today = Util.today();
        int total = db.waterOn(today);
        double goal = prefDouble("waterGoal", 2000);
        LinearLayout c = gradientCard(ACCENT2, TEAL);
        c.addView(whiteLabel("Oggi"));
        TextView bt = new TextView(this); bt.setText(total + " ml"); bt.setTextSize(34);
        bt.setTypeface(BOLD); bt.setTextColor(TEXT);
        bt.setPadding(0, dp(4), 0, dp(2)); c.addView(bt);
        c.addView(progressTrack((int) Math.min(100, goal > 0 ? total * 100 / goal : 0), heroTint, CARD2));
        c.addView(whiteBody("Obiettivo: " + (int) goal + " ml" + (total >= goal ? " — raggiunto!" : " (mancano " + (int) (goal - total) + " ml)")));
        LinearLayout leftCol = new LinearLayout(this); leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.addView(c);
        LinearLayout r = row();
        for (int ml : new int[]{200, 250, 500}) {
            Button b = coloredBtn("+" + ml + " ml", ACCENT2, TEAL, v -> { db.addWater(today, ml); showTab("acqua"); });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, -2, 1f);
            blp.rightMargin = dp(8);
            r.addView(b, blp);
        }
        leftCol.addView(r);
        LinearLayout rightCol = new LinearLayout(this); rightCol.setOrientation(LinearLayout.VERTICAL);
        EditText custom = input("Quantità personalizzata (ml)", "", InputType.TYPE_CLASS_NUMBER);
        rightCol.addView(label("Altra quantità")); rightCol.addView(custom);
        rightCol.addView(secondaryBtn("Aggiungi quantità personalizzata", v -> {
            int ml = Util.parseInt(custom.getText().toString(), 0);
            if (ml <= 0 || ml > 5000) { toast("Inserisci una quantità valida in ml."); return; }
            db.addWater(today, ml); showTab("acqua");
        }));
        rightCol.addView(coloredBtn("Azzera il totale di oggi", RED, RED, v ->
                confirmDelete("il totale acqua di oggi", () -> { db.resetWater(today); showTab("acqua"); })));
        LinearLayout hist = card();
        hist.addView(heading("Ultimi 7 giorni"));
        float[] vals = new float[7]; String[] labs = new String[7]; int sum = 0, ok = 0;
        for (int i = 6; i >= 0; i--) {
            String d = Util.addDays(today, -i);
            int ml = db.waterOn(d);
            vals[6 - i] = ml; sum += ml; if (goal > 0 && ml >= goal) ok++;
            labs[6 - i] = i == 0 ? "oggi" : Util.fmtDateShort(d).substring(0, 3);
        }
        BarsView bars = new BarsView(this, ACCENT2);
        bars.setData(vals, labs, (float) goal);
        hist.addView(bars, new LinearLayout.LayoutParams(-1, dp(150)));
        hist.addView(caption("Media " + (sum / 7) + " ml al giorno  •  obiettivo raggiunto " + ok + " giorni su 7"));
        rightCol.addView(hist);
        addTwoCol(leftCol, rightCol, 1.15f);
    }

    // ---------- CONSIGLI IA ----------
    void screenIA() {
        content.addView(header("Consigli IA", "Consigli su misura dai tuoi dati"));

        LinearLayout ask = card();
        ask.addView(heading("Chiedi un consiglio"));
        ask.addView(caption("L'IA legge il riepilogo dei tuoi dati (peso, iniezioni, pasti, acqua, sintomi) e risponde qui. Consigli generali: per dose, farmaco o sintomi importanti senti sempre il medico."));
        LinearLayout toggle = row();
        Button b7 = aiDays == 7 ? primaryBtn("Ultimi 7 giorni", null) : secondaryBtn("Ultimi 7 giorni", null);
        Button b30 = aiDays == 30 ? primaryBtn("Ultimi 30 giorni", null) : secondaryBtn("Ultimi 30 giorni", null);
        b7.setOnClickListener(v -> { aiDays = 7; showTab("ia"); });
        b30.setOnClickListener(v -> { aiDays = 30; showTab("ia"); });
        LinearLayout.LayoutParams lp7 = new LinearLayout.LayoutParams(0, -2, 1f); lp7.rightMargin = dp(8);
        toggle.addView(b7, lp7);
        toggle.addView(b30, new LinearLayout.LayoutParams(0, -2, 1f));
        ask.addView(toggle);
        EditText question = input("Es. Come posso aumentare le proteine senza nausea?", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        ask.addView(label("La tua domanda (facoltativa)")); ask.addView(question);
        LinearLayout chips = row();
        String[] sugg = {"Come sto andando?", "Idee per più proteine", "Ho nausea: cosa mangio?"};
        for (int i = 0; i < sugg.length; i++) {
            String q = sugg[i];
            Button c = secondaryBtn(q, v -> question.setText(q));
            c.setTextSize(13); c.setMinHeight(dp(38)); c.setMinimumHeight(dp(38)); c.setPadding(dp(6), 0, dp(6), 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i < sugg.length - 1) lp.rightMargin = dp(6);
            chips.addView(c, lp);
        }
        ask.addView(chips);

        EditText preview = input("Dati inviati", buildSummary(aiDays, ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        preview.setMinLines(8); preview.setGravity(Gravity.TOP);
        TextView pvLabel = label("Dati inviati all'IA (modificabili)");
        pvLabel.setVisibility(View.GONE); preview.setVisibility(View.GONE);
        TextView answer = body("");
        answer.setTextIsSelectable(true);
        LinearLayout answerCard = card();
        answerCard.addView(heading("Risposta"));
        answerCard.addView(answer);
        answerCard.setVisibility(View.GONE);

        Button askBtn = primaryBtn("Chiedi consiglio", null);
        askBtn.setOnClickListener(v -> {
            Runnable go = () -> {
                String data = preview.getVisibility() == View.VISIBLE ? preview.getText().toString()
                        : buildSummary(aiDays, question.getText().toString().trim());
                if (preview.getVisibility() == View.VISIBLE && !question.getText().toString().trim().isEmpty())
                    data += "\n\nDomanda: " + question.getText().toString().trim();
                answerCard.setVisibility(View.VISIBLE);
                answer.setText("Sto pensando… (può volerci qualche secondo)");
                askBtn.setEnabled(false);
                aiChat(prefs.getString("aiEndpoint", ""), prefs.getString("aiModel", ""), SecureStore.get(prefs, "aiKey"),
                        ADVICE_SYSTEM_PROMPT, data, (text, err) -> {
                            askBtn.setEnabled(true);
                            answer.setText(err != null ? err : plainMarkdown(text));
                        });
            };
            if (aiConfigured()) go.run(); else setupGeminiDialog(go);
        });
        ask.addView(askBtn);
        if (weekReviewPending) {
            weekReviewPending = false;
            aiDays = 7;
            question.setText("Fai il punto sulla mia settimana: cosa è andato bene e su cosa concentrarmi la prossima settimana?");
            if (aiConfigured()) askBtn.post(askBtn::performClick);
        }
        TextView toggleData = caption("Mostra i dati che vengono inviati");
        toggleData.setTextColor(ACCENT);
        toggleData.setPadding(0, dp(4), 0, dp(4));
        toggleData.setOnClickListener(v -> {
            boolean show = preview.getVisibility() != View.VISIBLE;
            if (show) preview.setText(buildSummary(aiDays, ""));
            preview.setVisibility(show ? View.VISIBLE : View.GONE);
            pvLabel.setVisibility(show ? View.VISIBLE : View.GONE);
            toggleData.setText(show ? "Nascondi i dati inviati" : "Mostra i dati che vengono inviati");
        });
        ask.addView(toggleData);
        ask.addView(pvLabel); ask.addView(preview);
        content.addView(ask);
        content.addView(answerCard);

        // ---- impostazioni IA ----
        LinearLayout api = card();
        api.addView(heading("Impostazioni IA"));
        String curEp = prefs.getString("aiEndpoint", ""), curModel = prefs.getString("aiModel", "");
        api.addView(caption(aiConfigured()
                ? "Configurata: " + (AiRetry.isGemini(curEp) ? "Google Gemini" : curEp) + " · " + curModel
                : "Non ancora configurata. Il modo più semplice è Google Gemini, gratis: tocca il pulsante qui sotto."));
        api.addView(coloredBtn("Usa Google Gemini (gratis)", TEAL, TEAL, v -> setupGeminiDialog(() -> showTab("ia"))));
        api.addView(caption("La chiave resta solo sul telefono, cifrata. Con il piano gratuito Google può usare i testi inviati per migliorare i suoi servizi."));
        LinearLayout adv = formLayout();
        adv.setVisibility(View.GONE);
        TextView advToggle = caption("Impostazioni avanzate (altro servizio compatibile OpenAI)");
        advToggle.setTextColor(ACCENT); advToggle.setPadding(0, dp(8), 0, dp(4));
        advToggle.setOnClickListener(v -> adv.setVisibility(adv.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE));
        api.addView(advToggle);
        EditText endpoint = input("Endpoint (es. https://api.openai.com/v1)", curEp.isEmpty() ? GEMINI_ENDPOINT : curEp, InputType.TYPE_TEXT_VARIATION_URI);
        adv.addView(label("Endpoint base URL")); adv.addView(endpoint);
        EditText model = input("Modello", curModel.isEmpty() ? GEMINI_MODEL : curModel, InputType.TYPE_CLASS_TEXT);
        adv.addView(label("Modello")); adv.addView(model);
        EditText key = input("Chiave API", SecureStore.get(prefs, "aiKey"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        adv.addView(label("Chiave API")); adv.addView(key);
        adv.addView(secondaryBtn("Salva impostazioni IA", v -> {
            String ep = endpoint.getText().toString().trim();
            if (!ep.isEmpty() && !isHttps(ep)) { toast("L'endpoint deve iniziare con https:// (la chiave e i dati viaggerebbero in chiaro)."); return; }
            prefs.edit().putString("aiEndpoint", ep)
                    .putString("aiModel", model.getText().toString().trim()).apply();
            SecureStore.put(prefs, "aiKey", key.getText().toString().trim());
            toast("Impostazioni IA salvate sul telefono (chiave cifrata).");
            showTab("ia");
        }));
        api.addView(adv);
        content.addView(api);
    }

    /** Toglie il markdown più comune dalle risposte IA (grassetti, titoli, elenchi) per un testo pulito. */
    static String plainMarkdown(String t) {
        if (t == null) return "";
        return t.replaceAll("(?m)^#{1,6}\\s*", "")
                .replaceAll("\\*\\*(.+?)\\*\\*", "$1")
                .replaceAll("__(.+?)__", "$1")
                .replaceAll("(?m)^\\s*[*-]\\s+", "• ")
                .replaceAll("\n{3,}", "\n\n").trim();
    }

    static boolean isHttps(String url) {
        return url != null && url.trim().toLowerCase(Locale.ROOT).startsWith("https://");
    }

    static final String ADVICE_SYSTEM_PROMPT =
            "Sei un assistente che dà consigli generali e pratici su alimentazione e abitudini a una persona a dieta che segue una terapia settimanale prescritta dal medico. Rispondi in italiano, in modo concreto e breve. Non fare diagnosi, non consigliare di modificare dose o farmaco, non sostituirti al medico: per sintomi importanti, effetti collaterali o dubbi sulla dose rimanda sempre al medico. Se i dati mostrano qualcosa di preoccupante, consiglia di parlarne con il medico.";

    interface AiResult { void done(String text, String error); }

    /**
     * Chiamata chat compatibile OpenAI in background; il risultato arriva sul thread UI.
     * Errori temporanei (429/5xx/rete) vengono ripetuti con attesa crescente; per Gemini,
     * esauriti i tentativi, si passa al modello di riserva (vedi AiRetry).
     */
    void aiChat(String endpoint, String model, String key, String system, String userText, AiResult cb) {
        aiChat(endpoint, model, key, system, userText, null, cb);
    }

    void aiChat(String endpoint, String model, String key, String system, String userText, String imageB64, AiResult cb) {
        if (!isHttps(endpoint)) { cb.done(null, "Endpoint non sicuro: usa un indirizzo https://."); return; }
        String base = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
        new Thread(() -> {
            try {
                AiRetry.Result r = AiRetry.run(AiRetry.modelChain(base, model),
                        m -> aiRequest(base, m, key, system, userText, imageB64), Thread::sleep, new java.util.Random());
                // solo modello, codici e decisioni: mai chiave o testo del pasto
                android.util.Log.i("PercorsoPesoAI", String.join(" | ", r.log));
                if (!r.ok()) {
                    String msg;
                    if (r.code == -1) msg = "Richiesta non riuscita: controlla la connessione e riprova.";
                    else if (r.code == 429) msg = "Limite di richieste raggiunto (codice 429). Con il piano gratuito c'è un limite al minuto e al giorno: riprova tra qualche minuto.";
                    else if (r.code == 503 || r.code == 500 || r.code == 502 || r.code == 504 || r.code == 529) msg = "Il servizio IA è sovraccarico in questo momento (codice " + r.code + "). Ho riprovato più volte: riprova tra qualche minuto.";
                    else if (r.code == 401 || r.code == 403) msg = "Chiave API non valida o non autorizzata (codice " + r.code + "). Controlla la chiave in Altro → Consigli IA.";
                    else if (r.code == 404) msg = "Modello non trovato (codice 404). Controlla il nome del modello in Altro → Consigli IA.";
                    else msg = "Errore dal servizio IA (codice " + r.code + "). Controlla chiave, modello ed endpoint, oppure riprova più tardi.";
                    runOnUiThread(() -> cb.done(null, msg));
                    return;
                }
                JSONObject resp = new JSONObject(r.body);
                String text = resp.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "");
                runOnUiThread(() -> cb.done(text, text.isEmpty() ? "Il servizio non ha restituito una risposta." : null));
            } catch (Exception e) {
                runOnUiThread(() -> cb.done(null, "Richiesta non riuscita: verifica connessione, endpoint e chiave, poi riprova."));
            }
        }).start();
    }

    /** Una singola richiesta HTTP (senza tentativi ripetuti). */
    static AiRetry.Response aiRequest(String base, String model, String key, String system, String userText, String imageB64) throws java.io.IOException {
        HttpURLConnection c = (HttpURLConnection) new URL(base + "/chat/completions").openConnection();
        try {
            c.setInstanceFollowRedirects(false); // niente redirect: la chiave non deve finire altrove
            c.setRequestMethod("POST");
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Authorization", "Bearer " + key);
            c.setConnectTimeout(15000); c.setReadTimeout(imageB64 != null ? 60000 : 45000);
            c.setDoOutput(true);
            String payload;
            try {
                JSONArray msgs = new JSONArray();
                msgs.put(new JSONObject().put("role", "system").put("content", system));
                if (imageB64 == null) msgs.put(new JSONObject().put("role", "user").put("content", userText));
                else msgs.put(new JSONObject().put("role", "user").put("content", new JSONArray()
                        .put(new JSONObject().put("type", "text").put("text", userText))
                        .put(new JSONObject().put("type", "image_url").put("image_url",
                                new JSONObject().put("url", "data:image/jpeg;base64," + imageB64)))));
                JSONObject pl = new JSONObject().put("model", model).put("messages", msgs);
                // Gemini: ragionamento breve = risposta in pochi secondi invece di decine
                if (AiRetry.isGemini(base)) pl.put("reasoning_effort", "low");
                payload = pl.toString();
            } catch (org.json.JSONException e) { throw new java.io.IOException(e); }
            try (OutputStream os = c.getOutputStream()) { os.write(payload.getBytes(StandardCharsets.UTF_8)); }
            int code = c.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            String body;
            try { body = in != null ? UpdateChecker.readAll(in) : ""; }
            catch (java.io.IOException e) { throw e; }
            catch (Exception e) { throw new java.io.IOException(e); }
            return new AiRetry.Response(code, body, c.getHeaderField("Retry-After"));
        } finally {
            c.disconnect();
        }
    }


    boolean aiConfigured() {
        return !prefs.getString("aiEndpoint", "").trim().isEmpty() && !prefs.getString("aiModel", "").trim().isEmpty()
                && !SecureStore.get(prefs, "aiKey").isEmpty();
    }


    /** Riepilogo strutturato degli ultimi N giorni, inviato all'IA insieme alla domanda. */
    String buildSummary(int days, String question) {
        String today = Util.today();
        String from = Util.addDays(today, -(days - 1));
        StringBuilder sb = new StringBuilder();
        sb.append("Sto seguendo una dieta e una terapia settimanale con Wegovy prescritta dal medico. ");
        sb.append("Ecco il riepilogo degli ultimi ").append(days).append(" giorni (").append(Util.fmtDate(from)).append(" – ").append(Util.fmtDate(today)).append(") dalla mia app Forma (diario peso e dieta).\n\n");

        List<Db.Weight> weights = db.weights();
        if (!weights.isEmpty()) {
            Db.Weight first = weights.get(0), last = weights.get(weights.size() - 1);
            sb.append("PESO\n");
            sb.append("- Attuale: ").append(Util.fmt1(last.kg)).append(" kg (").append(Util.fmtDate(last.date)).append(")\n");
            sb.append("- Inizio percorso: ").append(Util.fmt1(first.kg)).append(" kg (").append(Util.fmtDate(first.date)).append("), variazione totale ").append(Util.fmtSigned1(last.kg - first.kg)).append(" kg\n");
            sb.append("- Ultimi 7 giorni: ").append(changeSince(weights, 7)).append("; ultimi 30 giorni: ").append(changeSince(weights, 30)).append("\n");
            double height = prefDouble("heightCm", 0);
            if (height > 0) sb.append("- Altezza: ").append((int) height).append(" cm, IMC ").append(Util.fmt1(last.kg / Math.pow(height / 100.0, 2))).append("\n");
            double target = prefDouble("targetKg", 0);
            if (target > 0) sb.append("- Obiettivo: ").append(Util.fmt1(target)).append(" kg\n");
            Util.Trend tr = weightTrend(weights);
            if (tr != null) {
                sb.append("- Tendenza ultime 4 settimane: ").append(fmtKgWeek(tr.kgPerWeek)).append(" (peso di tendenza ").append(Util.fmt1(tr.trendKg)).append(" kg)");
                if (tr.status == Util.Trend.FORECAST) sb.append(", obiettivo stimato intorno al ").append(Util.fmtDate(tr.targetDate));
                sb.append("\n");
            }
            sb.append("- Pesate nel periodo: ");
            List<String> pts = new ArrayList<>();
            for (Db.Weight w : weights) if (w.date.compareTo(from) >= 0) pts.add(Util.fmtDate(w.date) + " " + Util.fmt1(w.kg) + " kg");
            sb.append(pts.isEmpty() ? "nessuna" : String.join("; ", pts)).append("\n\n");
        } else sb.append("PESO\n- Nessuna pesata registrata.\n\n");

        List<Db.Injection> injs = db.injections();
        sb.append("INIEZIONI\n");
        if (!injs.isEmpty()) {
            Db.Injection last = injs.get(injs.size() - 1);
            sb.append("- Ultima: ").append(Util.fmtDose(last.dose)).append(" mg il ").append(Util.fmtDateTime(last.datetime)).append(", sito ").append(nz(last.site)).append("\n");
            sb.append("- Prossima prevista: ").append(Util.fmtDate(Util.addDays(last.datetime.substring(0, 10), 7))).append("\n");
            List<String> pts = new ArrayList<>();
            for (Db.Injection i : injs) if (i.datetime.substring(0, 10).compareTo(from) >= 0)
                pts.add(Util.fmtDate(i.datetime.substring(0, 10)) + " " + Util.fmtDose(i.dose) + " mg (" + nz(i.site) + ")");
            sb.append("- Nel periodo: ").append(pts.isEmpty() ? "nessuna" : String.join("; ", pts)).append("\n\n");
        } else sb.append("- Nessuna iniezione registrata.\n\n");

        Map<String, int[]> mealDays = new HashMap<>(); // giorno -> [kcal, conteggio]
        Map<String, Double> protDays = new HashMap<>();
        int mealCount = 0;
        for (Db.Meal m : db.meals()) {
            String d = m.datetime.substring(0, 10);
            if (d.compareTo(from) < 0) continue;
            mealCount++;
            int[] a = mealDays.computeIfAbsent(d, k -> new int[2]);
            a[0] += m.kcal; a[1]++;
            protDays.merge(d, m.protein, Double::sum);
        }
        sb.append("PASTI\n");
        if (!mealDays.isEmpty()) {
            double avgKcal = mealDays.values().stream().mapToInt(a -> a[0]).average().orElse(0);
            double avgProt = protDays.values().stream().mapToDouble(Double::doubleValue).average().orElse(0);
            sb.append("- Giorni con pasti registrati: ").append(mealDays.size()).append(" su ").append(days)
              .append(" (").append(mealCount).append(" pasti)\n");
            sb.append("- Media giornaliera (giorni registrati): ").append(Math.round(avgKcal)).append(" kcal, ")
              .append(Util.fmt1(avgProt)).append(" g proteine\n");
            double kcalGoal = prefDouble("kcalGoal", 0), protGoal = prefDouble("proteinGoal", 0);
            if (kcalGoal > 0 || protGoal > 0) sb.append("- Obiettivi giornalieri: ")
                    .append(kcalGoal > 0 ? (int) kcalGoal + " kcal" : "—").append(", ")
                    .append(protGoal > 0 ? (int) protGoal + " g proteine" : "—").append("\n");
        } else sb.append("- Nessun pasto registrato nel periodo.\n");
        sb.append("\n");

        int waterDays = 0; long waterSum = 0;
        for (int i = 0; i < days; i++) {
            int w = db.waterOn(Util.addDays(from, i));
            if (w > 0) { waterDays++; waterSum += w; }
        }
        sb.append("ACQUA\n");
        if (waterDays > 0) sb.append("- Media: ").append(waterSum / waterDays).append(" ml/giorno (").append(waterDays).append(" giorni registrati), obiettivo ")
                .append((int) prefDouble("waterGoal", 2000)).append(" ml\n\n");
        else sb.append("- Nessuna registrazione nel periodo.\n\n");

        List<Db.Symptom> syms = new ArrayList<>();
        for (Db.Symptom s : db.symptoms()) if (s.date.compareTo(from) >= 0) syms.add(s);
        sb.append("SINTOMI E BENESSERE (scala 0-5)\n");
        if (!syms.isEmpty()) {
            sb.append("- Giorni registrati: ").append(syms.size()).append("\n");
            sb.append("- Medie: nausea ").append(avgSym(syms, 0)).append(", vomito ").append(avgSym(syms, 1))
              .append(", reflusso ").append(avgSym(syms, 2)).append(", stipsi ").append(avgSym(syms, 3))
              .append(", diarrea ").append(avgSym(syms, 4)).append(", fame ").append(avgSym(syms, 5))
              .append(", energia ").append(avgSym(syms, 6)).append(", umore ").append(avgSym(syms, 7)).append("\n");
            for (Db.Symptom s : syms) if (!nz(s.note).isEmpty())
                sb.append("- Nota ").append(Util.fmtDate(s.date)).append(": ").append(s.note).append("\n");
        } else sb.append("- Nessuna registrazione nel periodo.\n");
        sb.append("\n");

        if (question != null && !question.isEmpty()) sb.append("LA MIA DOMANDA\n").append(question).append("\n\n");
        sb.append("Dammi consigli concreti e brevi su alimentazione e abitudini in base a questi dati. ");
        sb.append("Non consigliarmi modifiche di dose o farmaco: per quello seguo il medico.");
        return sb.toString();
    }

    String avgSym(List<Db.Symptom> syms, int idx) {
        double sum = 0;
        for (Db.Symptom s : syms) {
            int[] v = {s.nausea, s.vomito, s.reflusso, s.stipsi, s.diarrea, s.fame, s.energia, s.umore};
            sum += v[idx];
        }
        return Util.fmt1(sum / syms.size());
    }

    // ---------- IMPOSTAZIONI ----------
    void chooseAutoBackupFile() {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("application/json");
        i.putExtra(Intent.EXTRA_TITLE, "percorso-peso-backup-automatico.json");
        i.addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION | Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        startActivityForResult(i, REQ_AUTOBACKUP);
    }

    void createDoc(String name, String mime, int req) {
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType(mime);
        i.putExtra(Intent.EXTRA_TITLE, name);
        startActivityForResult(i, req);
    }

    @Override protected void onActivityResult(int req, int result, Intent data) {
        super.onActivityResult(req, result, data);
        if (req == REQ_PHOTO_CAMERA) {
            if (result == RESULT_OK && FileShareProvider.photoFile(this).length() > 0) deliverPhoto(FileShareProvider.PHOTO_URI);
            else pendingPhoto = null;
            return;
        }
        if (req == REQ_PHOTO_PICK) {
            if (result == RESULT_OK && data != null && data.getData() != null) deliverPhoto(data.getData());
            else pendingPhoto = null;
            return;
        }
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (req == REQ_AUTOBACKUP) {
            Uri u = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
            } catch (Exception ignored) { /* alcuni servizi non la offrono: si prova comunque */ }
            prefs.edit().putString("autoBackupUri", u.toString()).apply();
            new Thread(() -> {
                boolean ok = WeeklyReceiver.runBackupIfDue(getApplicationContext(), true);
                runOnUiThread(() -> {
                    toast(ok ? "Backup automatico attivo: primo backup fatto." : "Non riesco a scrivere in quel file: scegli un'altra posizione.");
                    if (currentTab.equals("backup")) showTab("backup");
                });
            }).start();
            return;
        }
        Uri uri = data.getData();
        new Thread(() -> {
            try {
                if (req == REQ_EXPORT || req == REQ_CSV) {
                    String text = req == REQ_EXPORT ? db.exportJson() : db.exportCsv();
                    try (OutputStream os = getContentResolver().openOutputStream(uri)) {
                        os.write(text.getBytes(StandardCharsets.UTF_8));
                    }
                    runOnUiThread(() -> toast("Backup esportato."));
                } else if (req == REQ_IMPORT) {
                    String json;
                    try (InputStream in = getContentResolver().openInputStream(uri);
                         BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                        StringBuilder sb = new StringBuilder(); String line;
                        while ((line = r.readLine()) != null) sb.append(line).append('\n');
                        json = sb.toString();
                    }
                    saveSafetyBackup();
                    int n = db.importJson(json);
                    runOnUiThread(() -> { toast("Importati " + n + " record."); showTab("home"); });
                }
            } catch (IllegalArgumentException e) {
                runOnUiThread(() -> toast("Import annullato, dati non modificati. " + e.getMessage()));
            } catch (Exception e) {
                runOnUiThread(() -> toast("Operazione non riuscita: file non valido o non accessibile. I dati non sono stati modificati."));
            }
        }).start();
    }

    /** Copia di sicurezza dei dati attuali prima di un import (si tengono le ultime 5). */
    void saveSafetyBackup() throws Exception {
        java.io.File dir = new java.io.File(getFilesDir(), "safety-backups");
        if (!dir.exists() && !dir.mkdirs()) throw new java.io.IOException("cartella backup non creata");
        String name = "prima-import-" + System.currentTimeMillis() + ".json";
        try (OutputStream os = new java.io.FileOutputStream(new java.io.File(dir, name))) {
            os.write(db.exportJson().getBytes(StandardCharsets.UTF_8));
        }
        java.io.File[] files = dir.listFiles((d, n) -> n.startsWith("prima-import-") && n.endsWith(".json"));
        if (files != null && files.length > 5) {
            java.util.Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
            for (int i = 0; i < files.length - 5; i++) files[i].delete();
        }
    }

    void restoreLastSafetyBackup() {
        java.io.File dir = new java.io.File(getFilesDir(), "safety-backups");
        java.io.File[] files = dir.listFiles((d, n) -> n.startsWith("prima-import-") && n.endsWith(".json"));
        if (files == null || files.length == 0) { toast("Nessuna copia di sicurezza disponibile."); return; }
        java.util.Arrays.sort(files, (a, b) -> a.getName().compareTo(b.getName()));
        java.io.File last = files[files.length - 1];
        new AlertDialog.Builder(this)
                .setTitle("Ripristinare i dati?")
                .setMessage("Torni ai dati com'erano prima dell'ultimo import. I dati attuali verranno sostituiti.")
                .setPositiveButton("Ripristina", (d, w) -> new Thread(() -> {
                    try (InputStream in = new java.io.FileInputStream(last)) {
                        int n = db.importJson(UpdateChecker.readAll(in));
                        last.delete();
                        runOnUiThread(() -> { toast("Ripristinati " + n + " record."); showTab("home"); });
                    } catch (Exception e) {
                        runOnUiThread(() -> toast("Ripristino non riuscito."));
                    }
                }).start())
                .setNegativeButton("Annulla", null)
                .show();
    }
}
