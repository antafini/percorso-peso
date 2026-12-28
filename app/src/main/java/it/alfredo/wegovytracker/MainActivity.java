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
    // palette "Discesa": valori impostati da applyPalette() (chiaro o scuro)
    static int BG, CARD, CARD2, TEXT, MUTED, ACCENT, ACCENT2, WARN, VIOLET,
            CORAL, WEIGHT, GREEN, RED, LINE, CHEVRON,
            SKY_WEIGHT, SKY_MEALS, SKY_INJ, SKY_WATER, SKY_MORE, SKY_BODY, LINE_MEALS, LINE_WATER;
    static boolean DARK;
    static { applyPalette(false); }

    /** Imposta i colori dell'app nella variante chiara o scura. */
    static void applyPalette(boolean dark) {
        DARK = dark;
        if (!dark) {
            BG = Color.WHITE; CARD = Color.WHITE; CARD2 = Color.rgb(243, 236, 244);
            TEXT = Color.rgb(43, 15, 51); MUTED = Color.rgb(111, 90, 117);
            ACCENT = Color.rgb(122, 35, 137);
            ACCENT2 = Color.rgb(21, 131, 199); WARN = Color.rgb(194, 24, 91);
            VIOLET = Color.rgb(122, 35, 137); CORAL = Color.rgb(232, 67, 46); WEIGHT = Color.rgb(122, 35, 137);
            GREEN = Color.rgb(24, 128, 66); RED = Color.rgb(200, 38, 28);
            LINE = Color.rgb(236, 226, 238); CHEVRON = Color.rgb(176, 158, 182);
            SKY_WEIGHT = Color.rgb(255, 148, 104); SKY_MEALS = Color.rgb(255, 198, 63);
            SKY_INJ = Color.rgb(255, 166, 186); SKY_WATER = Color.rgb(196, 231, 252); SKY_MORE = Color.rgb(214, 190, 240); SKY_BODY = Color.rgb(178, 228, 190);
            LINE_MEALS = CORAL; LINE_WATER = Color.rgb(92, 184, 240);
        } else {
            BG = Color.rgb(23, 11, 28); CARD = Color.rgb(37, 21, 43); CARD2 = Color.rgb(54, 34, 61);
            TEXT = Color.rgb(251, 241, 247); MUTED = Color.rgb(185, 163, 191);
            ACCENT = Color.rgb(255, 148, 104);
            ACCENT2 = Color.rgb(77, 181, 242); WARN = Color.rgb(255, 143, 171);
            VIOLET = Color.rgb(201, 139, 218); CORAL = Color.rgb(255, 106, 77); WEIGHT = Color.rgb(255, 148, 104);
            GREEN = Color.rgb(102, 214, 142); RED = Color.rgb(255, 118, 107);
            LINE = Color.rgb(55, 36, 62); CHEVRON = Color.rgb(125, 104, 132);
            SKY_WEIGHT = Color.rgb(90, 29, 103); SKY_MEALS = Color.rgb(104, 64, 0);
            SKY_INJ = Color.rgb(112, 24, 64); SKY_WATER = Color.rgb(12, 62, 96); SKY_MORE = Color.rgb(62, 44, 112); SKY_BODY = Color.rgb(20, 74, 50);
            LINE_MEALS = Color.rgb(255, 198, 63); LINE_WATER = Color.rgb(31, 122, 178);
        }
    }

    /** Tema scelto in Impostazioni: "auto" (segue il telefono), "light" o "dark". */
    boolean wantsDark() {
        String mode = getSharedPreferences(ReminderReceiver.PREFS, MODE_PRIVATE).getString("theme", "auto");
        if ("dark".equals(mode)) return true;
        if ("light".equals(mode)) return false;
        return (getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
    }

    // Gabarito (res/font): caricato all'avvio da loadFonts(), con i caratteri di sistema come riserva
    static Typeface REG = Typeface.DEFAULT;
    static Typeface BOLD = Typeface.create("sans-serif", Typeface.BOLD);
    static Typeface SEMI = Typeface.create("sans-serif-medium", Typeface.NORMAL);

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
            REQ_PHOTO_CAMERA = 105, REQ_PHOTO_PICK = 106, REQ_AUTOBACKUP = 107, REQ_HEALTH = 108, REQ_BODY = 109;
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
        loadFonts();
        buildUI();
        showTab(currentTab);
        ReminderReceiver.schedule(this);
        WeeklyReceiver.schedule(this);
        new Thread(() -> WeeklyReceiver.runBackupIfDue(getApplicationContext(), false)).start();
        new UpdateChecker(this).check(false);
    }

    static final String ACTION_WHY = "android.intent.action.VIEW_PERMISSION_USAGE";

    void readLaunchIntent(Intent i) {
        if (i == null) return;
        // "Perché Forma chiede questi dati?" dalla schermata dei permessi di Connessione Salute
        if (ACTION_WHY.equals(i.getAction())) currentTab = "salute";
        String tab = i.getStringExtra(WeeklyReceiver.EXTRA_TAB);
        if (tab != null) currentTab = tab;
        if (i.getBooleanExtra(WeeklyReceiver.EXTRA_WEEK, false)) weekReviewPending = true;
    }

    @Override protected void onResume() {
        super.onResume();
        UpdateChecker.resumePendingInstall(this);
        // di ritorno da Samsung Health o dai permessi: dati e pulsanti aggiornati
        if (!"salute".equals(currentTab) && !"corpo".equals(currentTab)) return;
        if (health != null && System.currentTimeMillis() - health.loadedAt > 10000) {
            if (HealthReader.readable(this)) refreshHealth(); else { health = null; showTab(currentTab); }
        } else if (health == null && !healthLoading) showTab(currentTab);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.getStringExtra(WeeklyReceiver.EXTRA_TAB) != null || ACTION_WHY.equals(intent.getAction())) { readLaunchIntent(intent); showTab(currentTab); }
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
        // la pagina: testata a tutta larghezza (il "paesaggio") e sotto il contenuto con i margini
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        heroBox = new LinearLayout(this);
        heroBox.setOrientation(LinearLayout.VERTICAL);
        page.addView(heroBox, new LinearLayout.LayoutParams(-1, -2));
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(side()), dp(14), dp(side()), dp(28));
        page.addView(content, new LinearLayout.LayoutParams(-1, -2));
        scrollView.addView(page, new ViewGroup.LayoutParams(-1, -2));
        scrollView.setOnScrollChangeListener((v, x, y, ox, oy) -> paintStatusBar());
        navBar = new LinearLayout(this);
        navBar.setBackgroundColor(BG);
        if (exp) {
            navBar.setOrientation(LinearLayout.VERTICAL);
            navBar.setPadding(dp(12), dp(28), dp(12), dp(28));
            root.addView(navBar, new LinearLayout.LayoutParams(dp(RAIL), -1));
            root.addView(scrollView, new LinearLayout.LayoutParams(0, -1, 1f));
        } else {
            navBar.setOrientation(LinearLayout.HORIZONTAL);
            navBar.setGravity(Gravity.CENTER_VERTICAL);
            navBar.setPadding(dp(8), dp(6), dp(8), dp(8));
            root.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1f));
            root.addView(divider(), new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
            root.addView(navBar, new LinearLayout.LayoutParams(-1, -2));
        }
        getWindow().setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(BG));
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(DARK ? 0
                : View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        setContentView(root);
    }

    static final int RAIL = 104;
    /** Margine laterale del contenuto, in dp. */
    int side() { return expanded() ? 40 : 24; }
    /** La barra di stato continua il cielo della testata; scorrendo oltre prende il colore della pagina. */
    void paintStatusBar() {
        boolean inSky = scrollView.getScrollY() < heroTextBottom;
        getWindow().setStatusBarColor(inSky ? skyColor : BG);
    }
    View divider() { View v = new View(this); v.setBackgroundColor(LINE); return v; }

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
        String[][] tabs = {{"home", "home", "Home"}, {"peso", "scale", "Peso"}, {"corpo", "person", "Corpo"}, {"iniezioni", "syringe", "Iniezioni"}, {"pasti", "meal", "Pasti"}, {"altro", "more", "Altro"}};
        for (String[] t : tabs) {
            boolean active = t[0].equals(currentTab) || t[0].equals(parentTab(currentTab));
            int col = active ? TEXT : MUTED;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(0, dp(exp ? 10 : 4), 0, dp(exp ? 10 : 2));
            android.widget.FrameLayout pill = new android.widget.FrameLayout(this);
            if (active) pill.setBackground(round(CARD2, 16));
            pill.addView(new IconView(this, t[1], col), new android.widget.FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER));
            item.addView(pill, new LinearLayout.LayoutParams(dp(54), dp(32)));
            TextView lab = new TextView(this);
            lab.setText(t[2]); lab.setTextSize(12); lab.setGravity(Gravity.CENTER); lab.setSingleLine(true);
            lab.setTextColor(col); lab.setTypeface(active ? BOLD : REG);
            lab.setPadding(0, dp(2), 0, 0);
            item.addView(lab);
            final String tab = t[0];
            item.setSelected(active);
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
            case "sintomi": case "salute": case "ia": case "impostazioni": case "backup": return "altro";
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
        heroBox.removeAllViews();
        content.removeAllViews();
        switch (tab) {
            case "peso": screenPeso(); break;
            case "iniezioni": screenIniezioni(); break;
            case "pasti": screenPasti(); break;
            case "corpo": screenCorpo(); break;
            case "altro": screenAltro(); break;
            case "sintomi": screenSintomi(); break;
            case "salute": screenSalute(); break;
            case "acqua": screenAcqua(); break;
            case "ia": screenIA(); break;
            case "backup": screenBackup(); break;
            case "impostazioni": currentTab = "altro"; screenAltro(); break;
            default: screenHome();
        }
        applyFont(heroBox); applyFont(content);
        if (scrollView != null) scrollView.scrollTo(0, 0);
        paintStatusBar();
    }

    // ---------- testata "paesaggio" ----------
    LinearLayout heroBox;
    int skyColor = BG, heroTextBottom;

    /**
     * Testata a tutta larghezza: cielo colorato con riga piccola, numero grande e nota,
     * poi la zona del paesaggio, il cui terreno diventa lo sfondo della pagina.
     */
    void hero(int sky, String small, String number, String unit, String sub, View zone, int zoneDp) {
        skyColor = sky;
        LinearLayout h = new LinearLayout(this); h.setOrientation(LinearLayout.VERTICAL);
        h.setBackgroundColor(sky);
        LinearLayout txt = new LinearLayout(this); txt.setOrientation(LinearLayout.VERTICAL);
        txt.setPadding(dp(side()), dp(expanded() ? 24 : 12), dp(side()), 0);
        String parent = parentTab(currentTab);
        if (parent != null) txt.addView(backLink(parent));
        if (small != null) {
            TextView s = new TextView(this); s.setText(small); s.setTextSize(17); s.setTypeface(SEMI); s.setTextColor(TEXT);
            txt.addView(s);
        }
        txt.addView(heroNumber(number, unit));
        if (sub != null) {
            TextView s = new TextView(this); s.setText(sub); s.setTextSize(16); s.setTextColor(TEXT);
            s.setPadding(0, dp(4), 0, 0);
            txt.addView(s);
        }
        h.addView(txt);
        h.addView(zone, new LinearLayout.LayoutParams(-1, dp(zoneDp)));
        heroTextBottom = Integer.MAX_VALUE;
        txt.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> heroTextBottom = b);
        heroBox.addView(h, new LinearLayout.LayoutParams(-1, -2));
    }
    /** Testata delle pagine senza un numero da mostrare: titolo e una collina. */
    void pageHeader(String title, String sub) {
        hero(SKY_MORE, null, title, "", sub, new LandscapeView(this, BG, VIOLET, TEXT), 84);
    }
    /** Numero grande con unità piccola; si restringe da solo se non ci sta in larghezza. */
    TextView heroNumber(String number, String unit) {
        boolean word = !number.isEmpty() && !Character.isDigit(number.charAt(number.length() - 1));
        TextView t = new TextView(this);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(number);
        if (!unit.isEmpty()) {
            int st = sb.length(); sb.append(" ").append(unit);
            sb.setSpan(new android.text.style.RelativeSizeSpan(0.33f), st, sb.length(), 0);
            sb.setSpan(new FontSpan(SEMI), st, sb.length(), 0);
        }
        t.setText(sb); t.setTypeface(BOLD); t.setTextColor(TEXT); t.setLetterSpacing(-0.03f);
        t.setIncludeFontPadding(false); t.setSingleLine(true);
        float avail = getResources().getDisplayMetrics().widthPixels - dp(2 * side() + (expanded() ? RAIL : 0)) - dp(4);
        float size = word ? 52 : 88;
        t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        while (size > 24 && android.text.Layout.getDesiredWidth(sb, t.getPaint()) > avail) {
            size -= 2; t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, size);
        }
        if (number.startsWith("−")) t.setTranslationX(-size * 0.09f * getResources().getDisplayMetrics().density); // il segno ha un vuoto a sinistra
        t.setContentDescription(number + " " + unit);
        return t;
    }
    /** Carattere applicato a una parte di testo (TypefaceSpan con Typeface esiste solo da Android 9). */
    static final class FontSpan extends android.text.style.MetricAffectingSpan {
        private final Typeface f;
        FontSpan(Typeface f) { this.f = f; }
        @Override public void updateMeasureState(android.text.TextPaint p) { p.setTypeface(f); }
        @Override public void updateDrawState(android.text.TextPaint p) { p.setTypeface(f); }
    }
    View backLink(String parent) {
        LinearLayout r = row();
        IconView ch = new IconView(this, "chevron", TEXT); ch.setRotation(180);
        r.addView(ch, new LinearLayout.LayoutParams(dp(16), dp(16)));
        TextView t = new TextView(this); t.setText("pasti".equals(parent) ? "Pasti" : "Altro");
        t.setTextSize(16); t.setTypeface(SEMI); t.setTextColor(TEXT); t.setPadding(dp(4), 0, dp(16), 0);
        r.addView(t);
        r.setMinimumHeight(dp(44));
        r.setClickable(true); r.setOnClickListener(v -> showTab(parent));
        r.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        return r;
    }
    /** Contenitore del paesaggio con due testi: uno in cielo e uno sul terreno. */
    static final class HeroZone extends android.widget.FrameLayout {
        final LandscapeView land; View inSky, inGround;
        HeroZone(android.content.Context c, LandscapeView land) { super(c); this.land = land; addView(land, new LayoutParams(-1, -1)); }
        @Override protected void onLayout(boolean ch, int l, int t, int r, int b) {
            super.onLayout(ch, l, t, r, b);
            land.setObstacles(rect(inSky), rect(inGround));
        }
        private static android.graphics.Rect rect(View v) {
            return v == null ? new android.graphics.Rect() : new android.graphics.Rect(v.getLeft(), v.getTop(), v.getRight(), v.getBottom());
        }
    }
    /** Due righe di testo (grande e piccola) da appoggiare sul paesaggio. */
    LinearLayout zoneText(String a, float size, String b, int subColor, boolean right) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(right ? Gravity.END : Gravity.START);
        TextView ta = new TextView(this); ta.setText(a); ta.setTextSize(size); ta.setTypeface(BOLD); ta.setTextColor(TEXT);
        TextView tb = new TextView(this); tb.setText(b); tb.setTextSize(15); tb.setTextColor(subColor);
        if (right) { ta.setGravity(Gravity.END); tb.setGravity(Gravity.END); }
        c.addView(ta); c.addView(tb);
        return c;
    }
    static String minus(String s) { return s.replace('-', '−'); }
    static String capital(String s) { return s.isEmpty() ? s : s.substring(0, 1).toUpperCase(Locale.ITALIAN) + s.substring(1); }
    static String longDate(String iso) {
        return Util.localDate(iso.substring(0, 10)).format(java.time.format.DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.ITALIAN));
    }

    /** Dà il carattere dell'app ai testi che non ne hanno uno proprio. */
    static void applyFont(View v) {
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            Typeface f = t.getTypeface();
            if (f == null || f.equals(Typeface.DEFAULT) || f.equals(Typeface.SANS_SERIF)) t.setTypeface(REG);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) applyFont(g.getChildAt(i));
        }
    }
    void loadFonts() {
        if (REG != Typeface.DEFAULT) return;
        Typeface r = font("gabarito_regular"), s = font("gabarito_semibold"), b = font("gabarito_bold");
        if (r != null && s != null && b != null) { REG = r; SEMI = s; BOLD = b; }
    }
    private Typeface font(String name) {
        int id = getResources().getIdentifier(name, "font", getPackageName());
        try { return id == 0 ? null : getResources().getFont(id); } catch (Exception e) { return null; }
    }
    GradientDrawable round(int color, int radiusDp) {
        GradientDrawable g = new GradientDrawable(); g.setColor(color); g.setCornerRadius(dp(radiusDp)); return g;
    }

    // ---------- helper UI (stile "Discesa") ----------
    /** Etichetta sopra a un campo o a un grafico. */
    TextView label(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(15);
        t.setTypeface(SEMI); t.setTextColor(MUTED); t.setPadding(dp(2), dp(14), 0, dp(6)); return t;
    }
    TextView caption(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(15); t.setTypeface(REG);
        t.setTextColor(MUTED); t.setLineSpacing(0, 1.12f);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
    }
    TextView body(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(17); t.setTypeface(REG);
        t.setTextColor(TEXT); t.setLineSpacing(0, 1.15f);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
    }
    TextView heading(String s) {
        TextView t = body(s); t.setTextSize(20); t.setTypeface(BOLD);
        t.setPadding(0, 0, 0, dp(4)); return t;
    }
    static int tint(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
    /** Blocco di contenuto: niente riquadro, lo separano lo spazio e i titoli. */
    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(8); lp.bottomMargin = dp(20);
        c.setLayoutParams(lp);
        return c;
    }
    LinearLayout progressTrack(int pct, int fill, int track) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.HORIZONTAL);
        wrap.setBackground(round(track, 6));
        View f = new View(this);
        f.setBackground(round(fill, 6));
        int p = Math.max(0, Math.min(100, pct));
        wrap.addView(f, new LinearLayout.LayoutParams(0, dp(12), Math.max(p, 0.001f)));
        wrap.addView(new View(this), new LinearLayout.LayoutParams(0, dp(12), Math.max(100 - p, 0.001f)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(12));
        lp.topMargin = dp(7); lp.bottomMargin = dp(4);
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
    /** Icona della riga: simbolo colorato su fondo tenue dello stesso colore. */
    View iconCircle(String emoji, int color) {
        String name = iconFor(emoji);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(42), dp(42));
        lp.rightMargin = dp(14);
        if (IconView.has(name)) {
            android.widget.FrameLayout f = new android.widget.FrameLayout(this);
            f.setBackground(round(tint(color, DARK ? 46 : 28), 14));
            f.addView(new IconView(this, name, color), new android.widget.FrameLayout.LayoutParams(dp(23), dp(23), Gravity.CENTER));
            f.setLayoutParams(lp);
            return f;
        }
        TextView t = new TextView(this);
        t.setText(emoji); t.setTextSize(18); t.setGravity(Gravity.CENTER);
        t.setBackground(round(tint(color, DARK ? 46 : 28), 14));
        t.setLayoutParams(lp);
        return t;
    }
    LinearLayout listHeader(String emoji, int color, String title, String sub, String value) {
        LinearLayout r = row();
        r.addView(iconCircle(emoji, color));
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        TextView tt = new TextView(this); tt.setText(title); tt.setTextSize(17); tt.setTypeface(SEMI);
        tt.setTextColor(TEXT);
        col.addView(tt);
        if (sub != null && !sub.isEmpty()) { TextView st = caption(sub); st.setPadding(0, dp(1), 0, 0); col.addView(st); }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        if (value != null && !value.isEmpty()) {
            TextView v = new TextView(this); v.setText(value); v.setTextSize(16);
            v.setTextColor(MUTED); v.setPadding(dp(8), 0, 0, 0);
            r.addView(v);
        }
        return r;
    }
    Button primaryBtn(String s, View.OnClickListener l) {
        Button b = baseBtn(s, l);
        b.setBackground(round(TEXT, 18)); b.setTextColor(BG); b.setTextSize(18);
        return b;
    }
    /** Pulsante secondario: fondo tenue e testo nel colore indicato. */
    Button coloredBtn(String s, int color, View.OnClickListener l) {
        Button b = baseBtn(s, l);
        b.setBackground(round(tint(color, DARK ? 50 : 34), 16)); b.setTextColor(onTint(color));
        return b;
    }
    /** Colore del testo leggibile sopra al fondo tenue dello stesso colore. */
    static int onTint(int c) {
        return DARK ? c : Color.rgb((int) (Color.red(c) * 0.7), (int) (Color.green(c) * 0.7), (int) (Color.blue(c) * 0.7));
    }
    Button secondaryBtn(String s, View.OnClickListener l) {
        Button b = baseBtn(s, l);
        b.setBackground(round(CARD2, 16)); b.setTextColor(TEXT);
        return b;
    }
    Button baseBtn(String s, View.OnClickListener l) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(16.5f);
        b.setTypeface(SEMI); b.setLetterSpacing(0); b.setStateListAnimator(null); b.setElevation(0);
        b.setMinHeight(dp(52)); b.setMinimumHeight(dp(52)); b.setPadding(dp(12), dp(6), dp(12), dp(6));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(4); lp.bottomMargin = dp(8); b.setLayoutParams(lp);
        return b;
    }
    EditText input(String hint, String value, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setHintTextColor(DARK ? Color.rgb(150, 128, 157) : Color.rgb(128, 108, 134)); e.setTextColor(TEXT);
        e.setText(value == null ? "" : value);
        e.setInputType(inputType); e.setTypeface(REG); e.setTextSize(17); e.setMinHeight(dp(52));
        e.setBackground(round(CARD2, 16)); e.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(6); e.setLayoutParams(lp);
        return e;
    }
    EditText numInput(String hint, String value) {
        return input(hint, value, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }
    Spinner spinner(String[] items, String selected) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<String>(this, android.R.layout.simple_spinner_dropdown_item, items) {
            private View styled(View v) {
                if (v instanceof TextView) { TextView t = (TextView) v; t.setTypeface(REG); t.setTextSize(17); t.setTextColor(TEXT); }
                return v;
            }
            @Override public View getView(int p, View c, ViewGroup g) { return styled(super.getView(p, c, g)); }
            @Override public View getDropDownView(int p, View c, ViewGroup g) { return styled(super.getDropDownView(p, c, g)); }
        };
        sp.setAdapter(ad); sp.setMinimumHeight(dp(52));
        sp.setBackground(round(CARD2, 16)); sp.setPadding(dp(8), 0, dp(8), 0);
        sp.setPopupBackgroundDrawable(round(DARK ? CARD2 : BG, 18));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(6); sp.setLayoutParams(lp);
        for (int i = 0; i < items.length; i++) if (items[i].equals(selected)) sp.setSelection(i);
        return sp;
    }
    LinearLayout row() {
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL);
        r.setGravity(Gravity.CENTER_VERTICAL); return r;
    }
    /** Elenco: righe a tutta larghezza separate da linee sottili. */
    void addGroup(List<? extends View> rows) {
        if (rows.isEmpty()) return;
        LinearLayout group = card();
        for (int i = 0; i < rows.size(); i++) {
            View v = rows.get(i);
            v.setPadding(0, dp(12), 0, dp(12));
            group.addView(v, new LinearLayout.LayoutParams(-1, -2));
            if (i < rows.size() - 1) group.addView(divider(), new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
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
        ll.rightMargin = dp(36); ll.topMargin = dp(8); ll.bottomMargin = dp(16);
        r.addView(left, ll);
        LinearLayout.LayoutParams rl = new LinearLayout.LayoutParams(0, -2, 1f);
        rl.topMargin = dp(8); rl.bottomMargin = dp(16);
        r.addView(right, rl);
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
        sb.setPadding(dp(14), dp(10), dp(14), dp(10)); sb.getProgressDrawable().setTint(ACCENT);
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
     * titolo al centro, azione a destra. Il contenuto scorre se è lungo.
     */
    android.app.Dialog sheet(String sheetTitle, View body, String actionText, Runnable onAction) {
        android.app.Dialog d = new android.app.Dialog(this);
        d.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout root = new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(CARD);
        float r = dp(28); bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(bg);

        View handle = new View(this);
        GradientDrawable hg = new GradientDrawable(); hg.setColor(CHEVRON); hg.setCornerRadius(dp(3));
        handle.setBackground(hg);
        LinearLayout.LayoutParams hlp = new LinearLayout.LayoutParams(dp(40), dp(5));
        hlp.gravity = Gravity.CENTER_HORIZONTAL; hlp.topMargin = dp(8);
        root.addView(handle, hlp);

        LinearLayout bar = row(); bar.setPadding(dp(6), dp(4), dp(6), dp(4));
        TextView cancel = sheetButton("Annulla", false);
        cancel.setOnClickListener(v -> d.dismiss());
        TextView t = new TextView(this); t.setText(sheetTitle); t.setTextSize(19); t.setTypeface(BOLD);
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
        body.setPadding(dp(24), dp(6), dp(24), dp(28));
        applyFont(body);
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
        int sheetBg = CARD;
        LinearLayout group = new LinearLayout(this); group.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable(); g.setColor(sheetBg); g.setCornerRadius(dp(24));
        group.setBackground(g); group.setClipToOutline(true);
        for (int i = 0; i < items.length; i++) {
            final int k = i;
            TextView o = actionRow(items[i], i == destructive ? RED : TEXT, false);
            o.setOnClickListener(v -> { d.dismiss(); actions[k].run(); });
            group.addView(o);
            if (i < items.length - 1) {
                View sep = new View(this); sep.setBackgroundColor(LINE);
                group.addView(sep, new LinearLayout.LayoutParams(-1, Math.max(1, dp(1) / 2)));
            }
        }
        root.addView(group);
        TextView cancel = actionRow("Annulla", ACCENT, true);
        GradientDrawable cg = new GradientDrawable(); cg.setColor(sheetBg); cg.setCornerRadius(dp(24));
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
        t.setTypeface(bold ? SEMI : REG); t.setGravity(Gravity.CENTER);
        t.setMinHeight(dp(56)); t.setClickable(true);
        android.util.TypedValue tv = new android.util.TypedValue();
        if (getTheme().resolveAttribute(android.R.attr.selectableItemBackground, tv, true)) t.setBackgroundResource(tv.resourceId);
        return t;
    }
    TextView sheetButton(String s, boolean bold) {
        TextView b = new TextView(this); b.setText(s); b.setTextSize(17);
        b.setTextColor(ACCENT); b.setTypeface(bold ? BOLD : REG);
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
        String today = Util.today();
        LinearLayout firstStep = null;
        if (weights.isEmpty()) {
            hero(SKY_WEIGHT, capital(longDate(today)), "Iniziamo", "", "Con la prima pesata qui nasce la tua curva.",
                    new LandscapeView(this, BG, WEIGHT, TEXT), 150);
            firstStep = card();
            firstStep.addView(primaryBtn("Registra il peso", v -> weightForm(null)));
        } else {
            Db.Weight last = weights.get(weights.size() - 1);
            View zone = weightZone(weights);
            hero(SKY_WEIGHT, last.date.equals(today) ? capital(longDate(today)) : "Pesata di " + longDate(last.date),
                    Util.fmt1(last.kg), "kg", null, zone, 226);
            heroBox.getChildAt(0).setOnClickListener(v -> showTab("peso"));
        }

        // --- oggi: calorie, proteine, acqua
        int kcal = 0; double protein = 0;
        for (Db.Meal m : db.meals()) if (m.datetime.startsWith(today)) { kcal += m.kcal; protein += m.protein; }
        int water = db.waterOn(today);
        double kcalGoal = prefDouble("kcalGoal", 0), protGoal = prefDouble("proteinGoal", 0), waterGoal = prefDouble("waterGoal", 2000);
        LinearLayout day = card();
        day.addView(barRow("Calorie", kcal + "", kcal, kcalGoal, kcalGoal > 0 ? (int) kcalGoal + "" : "kcal", CORAL, "pasti"));
        day.addView(barRow("Proteine", fmtNum(protein), protein, protGoal, protGoal > 0 ? (int) protGoal + " g" : "g", VIOLET, "pasti"));
        day.addView(barRow("Acqua", litres(water), water, waterGoal, waterGoal > 0 ? litres(waterGoal) + " L" : "L", ACCENT2, "acqua"));
        if (kcalGoal <= 0 || protGoal <= 0) {
            TextView hint = caption("Imposta calorie e proteine al giorno per vedere a che punto sei.");
            hint.setTextColor(ACCENT); hint.setPadding(0, dp(4), 0, dp(10)); hint.setOnClickListener(v -> profileSheet());
            day.addView(hint);
        }
        if (firstStep != null) content.addView(firstStep);

        LinearLayout inj = injectionBlock(db.injections(), true);
        inj.setOnClickListener(v -> showTab("iniezioni"));
        if (expanded()) addTwoCol(day, inj, 1.1f);
        else { content.addView(day); content.addView(inj); }

        List<View> ai = new ArrayList<>();
        ai.add(settingRow("sparkles", VIOLET, "Chiedi un consiglio", "", v -> showTab("ia")));
        content.addView(divider(), new LinearLayout.LayoutParams(-1, Math.max(1, dp(1))));
        addGroup(ai);
    }

    /** La curva del peso come profilo del terreno, con quanto hai perso e l'obiettivo. */
    View weightZone(List<Db.Weight> weights) {
        Db.Weight first = weights.get(0), last = weights.get(weights.size() - 1);
        double target = prefDouble("targetKg", 0);
        Util.Trend tr = weightTrend(weights);
        boolean forecast = tr != null && tr.status == Util.Trend.FORECAST && last.kg > target;
        long span = Util.daysBetween(first.date, last.date);
        LandscapeView land = new LandscapeView(this, BG, WEIGHT, TEXT);
        float todayX = forecast ? 0.62f : 0.86f;
        List<float[]> pts = new ArrayList<>();
        if (span <= 0) {
            pts.add(new float[]{0, (float) last.kg});
        } else {
            // al massimo 30 punti: con mesi di pesate la linea resta leggibile
            int buckets = 30; double[] sumX = new double[buckets], sumK = new double[buckets]; int[] cnt = new int[buckets];
            for (Db.Weight w : weights) {
                if (w == last) continue;
                double f = Util.daysBetween(first.date, w.date) / (double) span;
                int b = (int) Math.min(buckets - 1, f * buckets);
                sumX[b] += f; sumK[b] += w.kg; cnt[b]++;
            }
            for (int b = 0; b < buckets; b++)
                if (cnt[b] > 0 && sumX[b] / cnt[b] < 0.995) pts.add(new float[]{(float) (sumX[b] / cnt[b]) * todayX, (float) (sumK[b] / cnt[b])});
        }
        pts.add(new float[]{todayX, (float) last.kg});
        int todayIndex = pts.size() - 1;
        if (forecast && span > 0) for (int k = 1; k <= 3; k++) {
            float x = todayX + (1.02f - todayX) * k / 3f;
            double kg = last.kg + tr.kgPerWeek * (x - todayX) / todayX * span / 7.0;
            pts.add(new float[]{x, (float) Math.max(target, kg)});
        }
        float[] xs = new float[pts.size()], kg = new float[pts.size()];
        for (int i = 0; i < xs.length; i++) { xs[i] = pts.get(i)[0]; kg[i] = pts.get(i)[1]; }
        land.setCurve(xs, kg, todayIndex);

        HeroZone z = new HeroZone(this, land);
        boolean down = kg[kg.length - 1] <= kg[0];
        if (weights.size() > 1) {
            LinearLayout a = zoneText(minus(Util.fmtSigned1(last.kg - first.kg)) + " kg", 22, "dall’inizio", TEXT, down);
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.TOP | (down ? Gravity.END : Gravity.START));
            lp.leftMargin = lp.rightMargin = dp(side()); lp.topMargin = dp(down ? 2 : 6);
            z.addView(a, lp); z.inSky = a;
        }
        if (target > 0) {
            String when = last.kg <= target ? "raggiunto"
                    : forecast ? monthOf(tr.targetDate) + ", a questo ritmo" : "mancano " + Util.fmt1(last.kg - target) + " kg";
            LinearLayout g = zoneText("Obiettivo " + fmtNum(target) + " kg", 17, when, MUTED, !down);
            android.widget.FrameLayout.LayoutParams lp = new android.widget.FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | (down ? Gravity.START : Gravity.END));
            lp.leftMargin = lp.rightMargin = dp(side()); lp.bottomMargin = dp(8);
            z.addView(g, lp); z.inGround = g;
        }
        z.setContentDescription("Peso da " + Util.fmt1(first.kg) + " a " + Util.fmt1(last.kg) + " kg");
        return z;
    }
    /** "ad aprile", "a gennaio 2028": l'anno solo se non è vicino. */
    static String monthOf(String iso) {
        java.time.LocalDate d = Util.localDate(iso);
        String m = d.format(java.time.format.DateTimeFormatter.ofPattern("MMMM", Locale.ITALIAN));
        boolean far = d.isAfter(java.time.LocalDate.now().plusMonths(11));
        return (m.startsWith("a") ? "ad " : "a ") + m + (far ? " " + d.getYear() : "");
    }

    /** Riga "Calorie 990 di 1800" con la barra; senza obiettivo mostra solo il valore. */
    LinearLayout barRow(String name, String value, double v, double goal, String goalText, int color, String tab) {
        LinearLayout c = new LinearLayout(this); c.setOrientation(LinearLayout.VERTICAL);
        LinearLayout r = new LinearLayout(this); r.setOrientation(LinearLayout.HORIZONTAL);
        TextView n = new TextView(this); n.setText(name); n.setTextSize(17); n.setTypeface(SEMI); n.setTextColor(TEXT);
        r.addView(n, new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(valueOf(value, goal > 0 ? "di " + goalText : goalText));
        c.addView(r);
        if (goal > 0) c.addView(progressTrack((int) Math.min(100, Math.round(v * 100 / goal)), color, CARD2));
        c.setPadding(0, dp(4), 0, dp(8));
        c.setOnClickListener(x -> showTab(tab));
        return c;
    }
    /** "990 di 1800": numero in grassetto e resto in grigio. */
    TextView valueOf(String value, String rest) {
        TextView t = new TextView(this);
        android.text.SpannableStringBuilder sb = new android.text.SpannableStringBuilder(value);
        sb.setSpan(new FontSpan(BOLD), 0, value.length(), 0);
        sb.setSpan(new android.text.style.RelativeSizeSpan(1.3f), 0, value.length(), 0);
        sb.setSpan(new android.text.style.ForegroundColorSpan(TEXT), 0, value.length(), 0);
        sb.append(" ").append(rest);
        t.setText(sb); t.setTextSize(15.5f); t.setTypeface(REG); t.setTextColor(MUTED);
        return t;
    }

    /** Quando tocca la prossima iniezione, dove, e i giorni della settimana di terapia. */
    LinearLayout injectionBlock(List<Db.Injection> injs, boolean withTitle) {
        LinearLayout c = card();
        if (injs.isEmpty()) {
            c.addView(heading("Iniezione"));
            c.addView(caption("Registra la prima: l’app calcola la data della prossima e il sito da usare."));
            return c;
        }
        Db.Injection last = injs.get(injs.size() - 1);
        String from = last.datetime.substring(0, 10), due = Util.addDays(from, 7), today = Util.today();
        long days = Util.daysBetween(today, due);
        if (withTitle) {
            String dow = WEEKDAYS[Util.localDate(due).getDayOfWeek().getValue() - 1].toLowerCase(Locale.ITALIAN);
            c.addView(heading(days < 0 ? "Iniezione in ritardo di " + (-days) + (days == -1 ? " giorno" : " giorni")
                    : days == 0 ? "Oggi è il giorno dell’iniezione" : days == 1 ? "Iniezione domani, " + dow
                    : "Iniezione " + dow + ", tra " + days + " giorni"));
            c.addView(caption(nextSite(last.site) + ". L’ultima era da " + Util.fmtDose(last.dose) + " mg"));
        }
        LinearLayout strip = row();
        for (int i = 0; i <= 7; i++) {
            String d = Util.addDays(from, i);
            boolean now = d.equals(today), done = i == 0, next = i == 7;
            TextView t = new TextView(this);
            t.setText(DOW[Util.localDate(d).getDayOfWeek().getValue() - 1].substring(0, 1).toUpperCase(Locale.ITALIAN));
            t.setGravity(Gravity.CENTER); t.setTextSize(android.util.TypedValue.COMPLEX_UNIT_DIP, 14); t.setTypeface(SEMI);
            GradientDrawable g = round(now ? TEXT : done ? WEIGHT : CARD2, 11);
            if (next && !now) g.setStroke(dp(2), WEIGHT);
            t.setBackground(g);
            t.setTextColor(now || done ? BG : TEXT);
            t.setContentDescription(capital(longDate(d)) + (done ? ", ultima iniezione" : next ? ", prossima iniezione" : "") + (now ? ", oggi" : ""));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(34), 1f);
            if (i < 7) lp.rightMargin = dp(6);
            strip.addView(t, lp);
        }
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(-1, -2); slp.topMargin = dp(10); slp.bottomMargin = dp(withTitle && days <= 0 ? 14 : 4);
        c.addView(strip, slp);
        if (withTitle && days <= 0) c.addView(primaryBtn("Registra iniezione", v -> injectionForm(null)));
        return c;
    }

    /** Riga di piccole statistiche in colonne (etichetta grigia sopra, valore sotto). */
    LinearLayout miniStats(String[][] cols) {
        LinearLayout r = row(); r.setGravity(Gravity.TOP);
        r.setPadding(0, dp(6), 0, dp(8));
        for (String[] col : cols) {
            LinearLayout cc = new LinearLayout(this); cc.setOrientation(LinearLayout.VERTICAL);
            TextView l = new TextView(this); l.setText(col[0]); l.setTextSize(15); l.setTextColor(MUTED);
            TextView v = new TextView(this); v.setText(minus(col[1])); v.setTextSize(20); v.setTypeface(BOLD); v.setTextColor(TEXT);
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

    /** Blocco "Dove stai andando" della schermata Peso. */
    LinearLayout trendCard(List<Db.Weight> weights, double target) {
        LinearLayout c = card();
        c.addView(heading("Dove stai andando"));
        Util.Trend t = weightTrend(weights);
        if (t == null) {
            c.addView(caption("Servono almeno 3 pesate distribuite su una settimana per calcolare la tendenza."));
            return c;
        }
        String f;
        switch (t.status) {
            case Util.Trend.FORECAST:
                long days = Util.daysBetween(Util.today(), t.targetDate);
                f = "Al ritmo attuale raggiungi " + Util.fmt1(target) + " kg intorno al " + Util.fmtDate(t.targetDate)
                        + (days > 0 ? ", tra circa " + Math.round(days / 7.0) + " settimane." : ".");
                break;
            case Util.Trend.REACHED: f = "Obiettivo raggiunto secondo la tendenza: ottimo lavoro!"; break;
            case Util.Trend.NOT_LOSING: f = "In questo periodo il peso non sta scendendo: nessuna previsione per l’obiettivo."; break;
            case Util.Trend.TOO_FAR: f = "Al ritmo attuale servirebbero più di 2 anni per l’obiettivo."; break;
            default: f = "Imposta il peso obiettivo in Altro, Profilo e obiettivi, per vedere quando lo raggiungerai.";
        }
        c.addView(body(f));
        c.addView(caption("È una stima, non una promessa: usa le " + t.points + " pesate delle ultime 4 settimane, quindi risente meno degli sbalzi del singolo giorno."));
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
        List<Db.Weight> weights = db.weights();
        double target = prefDouble("targetKg", 0), height = prefDouble("heightCm", 0);
        Util.Trend tr = weightTrend(weights);
        if (weights.isEmpty()) {
            hero(SKY_WEIGHT, null, "Peso", "", "Ancora nessuna pesata", new LandscapeView(this, BG, WEIGHT, TEXT), 120);
        } else {
            Db.Weight last = weights.get(weights.size() - 1);
            ChartView chart = new ChartView(this); chart.setSide(side());
            chart.setData(weights, target > 0 ? target : null);
            if (tr != null && Math.abs(tr.kgPerWeek) >= 0.05)
                hero(SKY_WEIGHT, "Peso, il tuo ritmo", minus(Util.fmtSigned1(tr.kgPerWeek)), "kg a settimana", null, chart, 280);
            else
                hero(SKY_WEIGHT, tr != null ? "Peso, stabile" : "Peso", Util.fmt1(last.kg), "kg", null, chart, 280);
        }
        content.addView(primaryBtn("Aggiungi peso", v -> weightForm(null)));
        if (!weights.isEmpty()) {
            Db.Weight last = weights.get(weights.size() - 1), first = weights.get(0);
            double min = weights.stream().mapToDouble(w -> w.kg).min().orElse(0);
            LinearLayout stats = card();
            stats.addView(miniStats(new String[][]{{"Adesso", Util.fmt1(last.kg) + " kg"}, {"All’inizio", Util.fmt1(first.kg) + " kg"}, {"Minimo", Util.fmt1(min) + " kg"}}));
            stats.addView(miniStats(new String[][]{{"In 7 giorni", changeSince(weights, 7)}, {"In 30 giorni", changeSince(weights, 30)},
                    {"IMC", height > 0 ? Util.fmt1(last.kg / Math.pow(height / 100.0, 2)) : "—"}}));
            addTwoCol(stats, trendCard(weights, target), 1f);
        }
        List<Db.Weight> rev = new ArrayList<>(weights);
        Collections.reverse(rev);
        List<View> items = new ArrayList<>();
        for (int idx = 0; idx < rev.size(); idx++) {
            Db.Weight w = rev.get(idx);
            Db.Weight prev = idx + 1 < rev.size() ? rev.get(idx + 1) : null;
            LinearLayout r = row();
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
            TextView dateT = body(capital(Util.fmtDateShort(w.date))); dateT.setTypeface(SEMI); dateT.setPadding(0, 0, 0, 0);
            col.addView(dateT);
            if (!nz(w.note).isEmpty()) col.addView(caption(w.note));
            r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView dT = caption(prev == null ? "prima pesata" : minus(Util.fmtSigned1(w.kg - prev.kg)));
            if (prev != null && w.kg < prev.kg) dT.setTextColor(GREEN);
            dT.setPadding(0, 0, dp(14), 0);
            r.addView(dT);
            TextView kgT = body(Util.fmt1(w.kg) + " kg"); kgT.setTextSize(18); kgT.setTypeface(BOLD); kgT.setPadding(0, 0, 0, 0);
            kgT.setMinWidth(dp(82)); kgT.setGravity(Gravity.END);
            r.addView(kgT);
            itemActions(r, () -> weightForm(w), () -> confirmDelete("questo peso", () -> { db.deleteWeight(w.id); showTab("peso"); }));
            items.add(r);
        }
        if (!items.isEmpty()) content.addView(heading("Tutte le pesate"));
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
        List<Db.Injection> injs = db.injections();
        if (injs.isEmpty()) {
            hero(SKY_INJ, null, "Iniezioni", "", "Registra la prima: la prossima sarà dopo 7 giorni.", new LandscapeView(this, BG, WARN, TEXT), 120);
        } else {
            Db.Injection last = injs.get(injs.size() - 1);
            String due = Util.addDays(last.datetime.substring(0, 10), 7);
            long days = Util.daysBetween(Util.today(), due);
            String small = days < 0 ? "Iniezione in ritardo di" : days > 1 ? "Prossima iniezione tra" : "Prossima iniezione";
            hero(SKY_INJ, small, days == 0 ? "Oggi" : days == 1 ? "Domani" : String.valueOf(Math.abs(days)),
                    days == 0 || days == 1 ? "" : days == -1 ? "giorno" : "giorni",
                    capital(longDate(due)) + ", " + nz(nextSite(last.site)).toLowerCase(Locale.ITALIAN), doseSteps(injs), 144);
        }
        if (!injs.isEmpty()) content.addView(injectionBlock(injs, false));
        content.addView(primaryBtn("Registra iniezione", v -> injectionForm(null)));
        content.addView(caption("La dose è quella indicata dal tuo medico: qui la registri soltanto."));
        List<Db.Injection> rev = new ArrayList<>(injs);
        Collections.reverse(rev);
        List<View> injItems = new ArrayList<>();
        for (Db.Injection i : rev) {
            LinearLayout r = row();
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
            TextView site = body(nz(i.site)); site.setTypeface(SEMI); site.setPadding(0, 0, 0, 0);
            col.addView(site);
            TextView st = caption(capital(Util.fmtDateTime(i.datetime))
                    + (nz(i.batch).isEmpty() ? "" : "\nLotto " + i.batch)
                    + (nz(i.expiry).isEmpty() ? "" : (nz(i.batch).isEmpty() ? "\nS" : ", s") + "cadenza " + i.expiry)
                    + (nz(i.note).isEmpty() ? "" : "\n" + i.note));
            st.setPadding(0, 0, 0, 0); col.addView(st);
            r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView dose = body(Util.fmtDose(i.dose) + " mg"); dose.setTextSize(18); dose.setTypeface(BOLD); dose.setPadding(dp(10), 0, 0, 0);
            r.addView(dose);
            itemActions(r, () -> injectionForm(i), () -> confirmDelete("questa iniezione", () -> { db.deleteInjection(i.id); showTab("iniezioni"); }));
            injItems.add(r);
        }
        if (!injItems.isEmpty()) {
            TextView h = heading("Tutte le iniezioni"); h.setPadding(0, dp(20), 0, 0); content.addView(h);
        }
        addGroup(injItems);
    }

    /** Il paesaggio delle iniezioni: un gradino a ogni cambio di dose. */
    View doseSteps(List<Db.Injection> injs) {
        LandscapeView land = new LandscapeView(this, BG, WARN, TEXT);
        land.setLabelTypeface(SEMI);
        double max = 0, min = Double.MAX_VALUE;
        for (Db.Injection i : injs) { max = Math.max(max, i.dose); min = Math.min(min, i.dose); }
        List<float[]> st = new ArrayList<>(); List<String> labs = new ArrayList<>();
        double prev = -1; int n = injs.size();
        for (int i = 0; i < n; i++) {
            double dose = injs.get(i).dose;
            if (dose == prev) continue;
            st.add(new float[]{st.isEmpty() ? 0.05f : Math.min(0.9f, i / (float) n), (float) (max > min ? (dose - min) / (max - min) : 0.5)});
            labs.add(Util.fmtDose(dose) + " mg");
            prev = dose;
        }
        float[] x = new float[st.size()], y = new float[st.size()];
        for (int i = 0; i < x.length; i++) { x[i] = st.get(i)[0]; y[i] = st.get(i)[1]; }
        land.setSteps(y[0], x, y, labs.toArray(new String[0]), -1, null);
        land.setContentDescription("Dosi nel tempo: " + String.join(", ", labs));
        return land;
    }

    void injectionForm(Db.Injection existing) {
        LinearLayout f = formLayout();
        String[] dt = {existing != null ? existing.datetime : Util.nowDateTime()};
        f.addView(label("Data e ora")); f.addView(dateTimeField(dt));
        EditText dose = numInput("Dose in mg (es. 0,5)", existing != null ? String.valueOf(existing.dose).replace('.', ',') : "");
        f.addView(label("Dose in mg, quella prescritta dal medico")); f.addView(dose);
        LinearLayout chips = row();
        java.util.List<Button> chipBtns = new ArrayList<>();
        for (String d : new String[]{"0,25", "0,5", "1", "1,7", "2,4"}) {
            Button chip = secondaryBtn(d, null);
            chip.setTextSize(15);
            chip.setOnClickListener(v -> {
                dose.setText(d);
                for (Button b : chipBtns) {
                    boolean sel = b == chip;
                    b.setBackground(round(sel ? TEXT : CARD2, 16));
                    b.setTextColor(sel ? BG : TEXT);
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
        String today = Util.today();
        List<Db.Meal> all = db.meals();
        List<Db.Meal> todays = new ArrayList<>();
        int kcal = 0; double protein = 0;
        for (Db.Meal m : all) if (m.datetime.startsWith(today)) { todays.add(m); kcal += m.kcal; protein += m.protein; }
        Collections.sort(todays, (a, b) -> a.datetime.compareTo(b.datetime));
        double kcalGoal = prefDouble("kcalGoal", 0), protGoal = prefDouble("proteinGoal", 0);
        String prot = fmtNum(protein) + " g di proteine" + (protGoal > 0 ? " su " + (int) protGoal : "");
        long left = Math.round(kcalGoal - kcal);
        if (kcalGoal <= 0) hero(SKY_MEALS, "Oggi", kcal + "", "kcal", prot, mealSteps(todays, 0), 120);
        else hero(SKY_MEALS, left >= 0 ? "Per oggi restano" : "Oltre l’obiettivo di oggi", Math.abs(left) + "", "kcal",
                kcal + " su " + (int) kcalGoal + ", " + prot, mealSteps(todays, kcalGoal), 136);

        // prima quello che si usa più spesso: aggiungere un pasto e l'acqua
        content.addView(primaryBtn("Aggiungi pasto", v -> mealForm(null)));
        addWaterCard();
        content.addView(heading("Pasti di oggi"));
        List<View> items = new ArrayList<>();
        for (int i = todays.size() - 1; i >= 0; i--) items.add(mealRow(todays.get(i)));
        addGroup(items);
        if (items.isEmpty()) {
            TextView none = caption(all.isEmpty() ? "Nessun pasto registrato: comincia dal prossimo." : "Oggi non hai ancora registrato pasti.");
            none.setPadding(0, dp(2), 0, dp(24)); content.addView(none);
        }
        addFavoritesSection();
        addWeekNutritionCard(kcalGoal, protGoal);
        // giorni precedenti, dal più recente
        Map<String, List<Db.Meal>> byDay = new HashMap<>();
        for (Db.Meal m : all) if (!m.datetime.startsWith(today)) byDay.computeIfAbsent(m.datetime.substring(0, 10), k -> new ArrayList<>()).add(m);
        List<String> days = new ArrayList<>(byDay.keySet());
        Collections.sort(days, Collections.reverseOrder());
        for (String day : days) {
            int dk = 0; double dg = 0;
            List<Db.Meal> meals = byDay.get(day);
            for (Db.Meal m : meals) { dk += m.kcal; dg += m.protein; }
            content.addView(heading(capital(longDate(day))));
            content.addView(caption(dk + " kcal, " + fmtNum(dg) + " g di proteine"));
            Collections.sort(meals, (a, b) -> b.datetime.compareTo(a.datetime));
            List<View> rows = new ArrayList<>();
            for (Db.Meal m : meals) rows.add(mealRow(m));
            addGroup(rows);
        }
    }

    /** Il paesaggio dei pasti: il terreno sale a ogni pasto, la linea puntata è l'obiettivo. */
    View mealSteps(List<Db.Meal> todays, double goal) {
        LandscapeView land = new LandscapeView(this, BG, LINE_MEALS, TEXT); land.setSide(side());
        land.setLabelTypeface(SEMI);
        double total = 0;
        for (Db.Meal m : todays) total += m.kcal;
        double max = Math.max(goal, Math.max(total, 1));
        float[] x = new float[todays.size()], y = new float[todays.size()];
        double sum = 0; float prevX = 0;
        for (int i = 0; i < x.length; i++) {
            java.time.LocalDateTime t = Util.localDateTime(todays.get(i).datetime);
            double h = t == null ? 12 : t.getHour() + t.getMinute() / 60.0;
            sum += todays.get(i).kcal;
            // la giornata va dalle 6 alle 23; pasti vicini tengono un minimo di distanza
            x[i] = (float) Math.max(prevX + 0.03, Math.max(0.06, Math.min(0.94, (h - 6) / 17)));
            prevX = x[i];
            y[i] = (float) (sum / max);
        }
        if (prevX > 0.96f) for (int i = 0; i < x.length; i++) x[i] *= 0.96f / prevX;
        land.setSteps(0, x, y, null, goal > 0 ? (float) (goal / max) : -1, goal > 0 ? String.valueOf((int) goal) : null);
        land.setContentDescription("Calorie della giornata, " + Math.round(total));
        return land;
    }

    /** Riga di un pasto: ora, tipo e descrizione, calorie e proteine. */
    View mealRow(Db.Meal m) {
        LinearLayout r = row();
        TextView time = caption(m.datetime.length() > 11 ? m.datetime.substring(11) : ""); time.setMinWidth(dp(56));
        r.addView(time);
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        TextView n = body(nz(m.type)); n.setTypeface(SEMI); n.setPadding(0, 0, 0, 0);
        col.addView(n);
        String more = (m.carbs > 0 ? fmtNum(m.carbs) + " g carboidrati" : "")
                + (m.fat > 0 ? (m.carbs > 0 ? ", " : "") + fmtNum(m.fat) + " g grassi" : "");
        String feel = (m.satiety > 0 ? "Sazietà " + m.satiety + " su 5" : "")
                + (m.nausea > 0 ? (m.satiety > 0 ? ", nausea " : "Nausea ") + m.nausea + " su 5" : "");
        for (String s : new String[]{nz(m.descr), more, feel, nz(m.note)})
            if (!s.isEmpty()) { TextView t = caption(s); t.setPadding(0, 0, 0, 0); col.addView(t); }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        LinearLayout val = new LinearLayout(this); val.setOrientation(LinearLayout.VERTICAL); val.setGravity(Gravity.END);
        val.setPadding(dp(10), 0, 0, 0);
        TextView k = body(m.kcal + ""); k.setTextSize(18); k.setTypeface(BOLD); k.setPadding(0, 0, 0, 0); k.setGravity(Gravity.END);
        val.addView(k);
        TextView p = caption(fmtNum(m.protein) + " g prot."); p.setTextSize(14); p.setPadding(0, 0, 0, 0); p.setGravity(Gravity.END);
        val.addView(p);
        r.addView(val);
        mealActions(r, m);
        return r;
    }

    /** Acqua di oggi dentro Pasti: totale, barra, aggiunta veloce; «Storico» apre la pagina completa. */
    void addWaterCard() {
        String today = Util.today();
        int total = db.waterOn(today);
        double goal = prefDouble("waterGoal", 2000);
        LinearLayout c = card();
        LinearLayout top = row();
        top.addView(heading("Acqua"), new LinearLayout.LayoutParams(0, -2, 1f));
        top.addView(valueOf(litres(total), goal > 0 ? "di " + litres(goal) + " L" : "L"));
        c.addView(top);
        if (goal > 0) c.addView(progressTrack((int) Math.min(100, total * 100 / goal), ACCENT2, CARD2));
        c.addView(waterButtons("pasti"));
        TextView more = linkRow("Storico e altre quantità", ACCENT, v -> showTab("acqua"));
        c.addView(more);
        content.addView(c);
    }
    LinearLayout waterButtons(String tab) {
        LinearLayout r = row();
        int[] amounts = {200, 250, 500};
        for (int i = 0; i < amounts.length; i++) {
            int ml = amounts[i];
            Button b = coloredBtn("+" + ml + " ml", ACCENT2, v -> { db.addWater(Util.today(), ml); showTab(tab); });
            LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(0, -2, 1f);
            if (i < amounts.length - 1) blp.rightMargin = dp(8);
            r.addView(b, blp);
        }
        LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(-1, -2); rlp.topMargin = dp(8);
        r.setLayoutParams(rlp);
        return r;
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
        Button aiBtn = coloredBtn("Calcola IA", VIOLET, null);
        aiBtn.setOnClickListener(v -> estimateMealWithAi(descr, nutr, calcInfo, aiBtn));
        Button tableBtn = secondaryBtn("Da tabella", v -> pickFood(descr, nutr, calcInfo));
        LinearLayout.LayoutParams lpA = new LinearLayout.LayoutParams(0, -2, 1f); lpA.rightMargin = dp(8);
        calcRow.addView(aiBtn, lpA);
        calcRow.addView(tableBtn, new LinearLayout.LayoutParams(0, -2, 1f));
        Button photoBtn = coloredBtn("Foto del piatto", CORAL, null);
        photoBtn.setOnClickListener(v -> estimateMealFromPhoto(descr, nutr, calcInfo, photoBtn));
        f.addView(photoBtn);
        f.addView(calcRow); f.addView(calcInfo);

        f.addView(label("Calorie (kcal)")); f.addView(kcal);
        f.addView(label("Proteine (g), importanti durante la dieta")); f.addView(protein);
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
        content.addView(heading("Preferiti"));
        List<View> rows = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject o = a.optJSONObject(i);
            if (o == null) continue;
            int idx = i;
            LinearLayout item = card();
            item.addView(listHeader("star", LINE_MEALS, o.optString("descr", o.optString("type")),
                    o.optString("type") + ", " + fmtNum(o.optDouble("protein", 0)) + " g di proteine", o.optInt("kcal") + " kcal"));
            item.setOnClickListener(v -> actionSheet(new String[]{"Aggiungi ora", "Aggiungi e modifica", "Togli dai preferiti"}, new Runnable[]{
                    () -> { db.saveMeal(mealFromFav(o)); toast("Pasto aggiunto."); showTab("pasti"); },
                    () -> mealForm(mealFromFav(o)),
                    () -> { removeFavorite(idx); showTab("pasti"); }}, 2));
            rows.add(item);
        }
        addGroup(rows);
    }

    /** Menu di un pasto: modifica, ripeti ora, preferito, elimina. */
    void mealActions(View item, Db.Meal m) {
        item.setClickable(true);
        View.OnClickListener open = v -> actionSheet(new String[]{"Modifica", "Ripeti adesso", "Aggiungi ai preferiti", "Elimina"}, new Runnable[]{
                () -> mealForm(m),
                () -> {
                    Db.Meal c = new Db.Meal();
                    c.datetime = Util.nowDateTime(); c.type = guessMealType(); c.descr = m.descr;
                    c.kcal = m.kcal; c.protein = m.protein; c.carbs = m.carbs; c.fat = m.fat; c.satiety = m.satiety;
                    db.saveMeal(c); toast("Pasto ripetuto con l'ora di adesso."); showTab("pasti");
                },
                () -> { addFavorite(m); showTab("pasti"); },
                () -> confirmDelete("questo pasto", () -> { db.deleteMeal(m.id); showTab("pasti"); })}, 3);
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
        c.addView(label("Calorie" + (kcalGoal > 0 ? ", obiettivo " + (int) kcalGoal : "")));
        BarsView bk = new BarsView(this, CORAL);
        float[] fk = new float[7]; for (int i = 0; i < 7; i++) fk[i] = (float) k[i];
        bk.setData(fk, labels, (float) kcalGoal); bk.setSolid(true); bk.setShowValues(true, 0);
        c.addView(bk, new LinearLayout.LayoutParams(-1, dp(150)));
        c.addView(label("Proteine in grammi" + (protGoal > 0 ? ", obiettivo " + (int) protGoal : "")));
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
        applyFont(f);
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
            applyFont(list);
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
        TextView c = caption(Math.round(fd.kcal) + " kcal per 100 " + fd.unit + ", " + fd.portionLabel + " = "
                + Math.round(fd.portion) + " " + fd.unit + " (" + Math.round(fd.kcal * fd.portion / 100) + "\u00A0kcal)");
        c.setTextSize(14); c.setPadding(0, dp(1), 0, 0);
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
            prev.setText(Math.round(v[0]) + " kcal, proteine " + Util.fmt1(v[1]) + "\u00A0g, carboidrati "
                    + Util.fmt1(v[2]) + "\u00A0g, grassi " + Util.fmt1(v[3]) + "\u00A0g");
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
        applyFont(f);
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
        pageHeader("Altro", "Diario e impostazioni");

        content.addView(groupLabel("Diario"));
        List<View> diario = new ArrayList<>();
        diario.add(settingRow("pulse", WARN, "Salute", "", v -> showTab("salute")));
        diario.add(settingRow("heart", VIOLET, "Sintomi e benessere", "", v -> showTab("sintomi")));
        diario.add(settingRow("sparkles", VIOLET, "Consigli IA", "", v -> showTab("ia")));
        addGroup(diario);

        content.addView(groupLabel("Impostazioni"));
        List<View> imp = new ArrayList<>();
        String th = prefs.getString("theme", "auto");
        imp.add(settingRow("moon", VIOLET, "Aspetto",
                th.equals("light") ? "Chiaro" : th.equals("dark") ? "Scuro" : "Automatico", v -> themeSheet()));
        String tk = prefs.getString("targetKg", "");
        imp.add(settingRow("person", WEIGHT, "Profilo e obiettivi", tk.isEmpty() ? "" : tk.replace('.', ',') + " kg", v -> profileSheet()));
        imp.add(settingRow("bell", RED, "Promemoria iniezione", reminderSummary(), v -> reminderSheet()));
        imp.add(settingRow("cloud", ACCENT, "Backup", prefs.getString("autoBackupUri", "").isEmpty() ? "Manuale" : "Automatico", v -> showTab("backup")));
        imp.add(settingRow("download", GREEN, "Aggiornamenti", BuildConfig.VERSION_NAME, v -> updatesSheet()));
        addGroup(imp);

        TextView foot = caption("Forma " + BuildConfig.VERSION_NAME + ". I dati restano solo su questo telefono.\n"
                + "Non sostituisce il parere del medico: per dose e terapia segui le sue indicazioni.");
        foot.setTextSize(14); foot.setPadding(0, dp(4), 0, dp(8));
        content.addView(foot);
    }
    TextView groupLabel(String s) {
        TextView t = heading(s); t.setPadding(0, dp(8), 0, 0); return t;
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
    /** Riga d'azione, testo colorato. */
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
        f.addView(label("Altezza in cm, per l’IMC")); f.addView(height);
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
        pageHeader("Backup", "I dati sono solo su questo telefono: tienine una copia");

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
            TextView st = body(abErr.isEmpty() ? "Attivo, ultimo backup " + when : abErr);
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
    // ---------- SALUTE (battito e sonno da Connessione Salute, pressione a mano) ----------
    HealthData health;
    boolean healthLoading, allPressures;

    /** Carica i dati dell'orologio se servono e poi esegue then (subito, se non c'è nulla da leggere). */
    void loadHealth(Runnable then) {
        healthLoading = true;
        HealthReader.load(this, d -> {
            healthLoading = false; health = d;
            if (!isFinishing() && !isDestroyed()) then.run();
        });
    }
    /** Per l'IA: aspetta i dati salute solo se l'utente ha scelto di includerli. */
    void withHealth(Runnable r) {
        if (!prefs.getBoolean("aiHealth", false) || health != null || !HealthReader.anyGranted(this)) r.run();
        else loadHealth(r);
    }
    void refreshHealth() {
        if (healthLoading || !HealthReader.readable(this)) return;
        loadHealth(() -> {
            if (!currentTab.equals("salute") && !currentTab.equals("corpo")) return;
            int y = scrollView.getScrollY();
            showTab(currentTab);
            scrollView.post(() -> scrollView.scrollTo(0, y));
        });
    }

    /** Pressioni scritte a mano, dalla più recente. */
    List<Db.Pressure> allPressureList() {
        List<Db.Pressure> l = new ArrayList<>(db.pressures());
        Collections.sort(l, (a, b) -> b.datetime.compareTo(a.datetime));
        return l;
    }

    void screenSalute() {
        boolean linked = HealthReader.anyGranted(this);
        if (linked) refreshIfOld();
        HealthData h = health != null ? health : new HealthData();
        String today = Util.today();
        List<Db.Pressure> bps = allPressureList();
        HealthData.Beat now = h.beats.get(today);
        if (now != null) hero(SKY_MORE, "Battito medio di oggi", now.avg + "", "bpm", "Da " + now.min + " a " + now.max, beatZone(h), 120);
        else if (!bps.isEmpty()) hero(SKY_MORE, "Ultima pressione", bps.get(0).sys + "/" + bps.get(0).dia, "mmHg",
                capital(Util.fmtDateTime(bps.get(0).datetime)), beatZone(h), 110);
        else pageHeader("Salute", "Battito, sonno e pressione");

        if (!linked) addWatchLink();
        else if (health == null) content.addView(caption("Leggo i dati dell’orologio…"));
        else if (h.isEmpty() && h.errors.isEmpty()) {
            LinearLayout c = card();
            c.addView(heading("Ancora nessun dato"));
            c.addView(caption("Il permesso c’è, ma Connessione Salute è vuota. " + SAMSUNG_STEPS));
            content.addView(c);
        }
        if (!h.errors.isEmpty()) {
            TextView e = caption("Non sono riuscito a leggere: " + String.join(", ", h.errors) + ".");
            e.setTextColor(RED); content.addView(e);
        }

        addBeatCard(h, false);
        if (!h.sleepMin.isEmpty()) {
            LinearLayout c = card();
            c.addView(heading("Sonno"));
            double avg = HealthData.average(h.sleepMin, Util.addDays(today, -6), today);
            if (avg > 0) c.addView(caption("In media " + HealthData.duration(avg) + " a notte negli ultimi 7 giorni."));
            c.addView(label("Ore dormite, nel giorno del risveglio"));
            addHealthBars(c, HealthData.lastDays(h.sleepMin, today, 7, 60), VIOLET, 1);
            content.addView(c);
        }
        addPressureCard(bps);
        LinearLayout ai = card();
        Switch sw = switchRow("Usa questi dati nei Consigli IA", prefs.getBoolean("aiHealth", false));
        sw.setOnCheckedChangeListener((b, on) -> prefs.edit().putBoolean("aiHealth", on).apply());
        ai.addView(sw);
        ai.addView(caption("Se lo attivi, battito, sonno e pressione vengono inviati al servizio IA insieme al resto del riepilogo quando chiedi un consiglio."));
        content.addView(ai);
        if (linked) {
            content.addView(linkRow("Gestisci i permessi", ACCENT, v -> openHealthSettings()));
            content.addView(caption("Manca qualcosa? " + SAMSUNG_STEPS));
        }
        content.addView(caption("Forma legge soltanto, non scrive nulla in Connessione Salute. I dati dell’orologio non vengono copiati nei backup."));
    }

    static final String SAMSUNG_STEPS = "Apri Samsung Health, vai in Impostazioni, Connessione Salute, e permetti di condividere battito e sonno. I primi dati possono arrivare dopo qualche minuto.";

    void addWatchLink() {
        LinearLayout c = card();
        c.addView(heading("Collega l’orologio"));
        if (!HealthReader.supported()) {
            c.addView(caption("Per leggere i dati del Galaxy Watch serve Android 14 o successivo: questo telefono ha Android " + Build.VERSION.RELEASE
                    + ". Intanto puoi scrivere la pressione a mano."));
        } else {
            c.addView(caption("Forma può leggere il battito e il sonno che l’orologio manda a Samsung Health.\n\n1. " + SAMSUNG_STEPS
                    + "\n2. Torna qui, tocca Collega e scegli cosa far leggere a Forma."));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(12);
            c.addView(primaryBtn("Collega", v -> {
                // dopo due rifiuti Android non mostra più la richiesta: si passa dalle impostazioni
                if (prefs.getInt("healthAsked", 0) >= 2) { openHealthSettings(); return; }
                requestPermissions(HealthReader.ALL, REQ_HEALTH);
            }), lp);
        }
        content.addView(c);
    }
    void openHealthSettings() {
        try {
            startActivity(new Intent("android.health.connect.action.MANAGE_HEALTH_PERMISSIONS").putExtra(Intent.EXTRA_PACKAGE_NAME, getPackageName()));
        } catch (Exception e) {
            try { startActivity(new Intent("android.health.connect.action.HEALTH_HOME_SETTINGS")); }
            catch (Exception e2) { toast("Apri Impostazioni, Sicurezza e privacy, Connessione Salute."); }
        }
    }
    @Override public void onRequestPermissionsResult(int req, String[] perms, int[] res) {
        super.onRequestPermissionsResult(req, perms, res);
        if (req != REQ_HEALTH && req != REQ_BODY) return;
        boolean isBody = req == REQ_BODY;
        boolean ok = isBody ? HealthReader.allGranted(this, HealthReader.BODY) : HealthReader.anyGranted(this);
        String asked = isBody ? "bodyAsked" : "healthAsked";
        prefs.edit().putInt(asked, ok ? 0 : prefs.getInt(asked, 0) + 1).apply();
        if (!ok) toast(isBody ? "Mancano dei permessi: puoi riprovare quando vuoi." : "Nessun permesso dato: puoi riprovare quando vuoi.");
        health = null;
        showTab(isBody ? "corpo" : "salute");
    }

    /** Il terreno della testata: battito medio degli ultimi giorni, se c'è. */
    View beatZone(HealthData h) {
        LandscapeView land = new LandscapeView(this, BG, VIOLET, TEXT);
        List<Float> v = new ArrayList<>(); List<Integer> at = new ArrayList<>();
        for (int i = 13; i >= 0; i--) {
            HealthData.Beat b = h.beats.get(Util.addDays(Util.today(), -i));
            if (b != null) { v.add((float) b.avg); at.add(13 - i); }
        }
        if (v.size() < 2) return land;
        int first = at.get(0), span = at.get(at.size() - 1) - first;
        float[] x = new float[v.size()], y = new float[v.size()];
        for (int i = 0; i < x.length; i++) { x[i] = 0.86f * (at.get(i) - first) / span; y[i] = v.get(i); }
        land.setCurve(x, y, x.length - 1);
        return land;
    }
    void addHealthBars(LinearLayout c, float[] v, int color, int decimals) {
        BarsView b = new BarsView(this, color);
        b.setData(v, last7Labels(), 0); b.setSolid(true); b.setShowValues(true, decimals);
        c.addView(b, new LinearLayout.LayoutParams(-1, dp(140)));
    }

    /** Battito degli ultimi 7 giorni; in Salute la media di oggi è già nella testata. */
    void addBeatCard(HealthData h, boolean withToday) {
        if (h.beats.isEmpty() && h.resting.isEmpty()) return;
        String today = Util.today();
        LinearLayout c = card();
        c.addView(heading("Battito"));
        HealthData.Beat now = h.beats.get(today);
        if (withToday && now != null) c.addView(miniStats(new String[][]{{"Oggi", now.avg + " bpm"}, {"Minimo", now.min + " bpm"}, {"Massimo", now.max + " bpm"}}));
        boolean rest = !h.resting.isEmpty(); // il riposo si confronta meglio: gli allenamenti non lo alzano
        Map<String, Double> m = rest ? h.resting : h.beatAverages();
        double week = HealthData.average(m, Util.addDays(today, -6), today), before = HealthData.average(m, Util.addDays(today, -29), Util.addDays(today, -7));
        if (week > 0) c.addView(caption((rest ? "A riposo" : "Media del giorno") + ", ultimi 7 giorni: " + Math.round(week) + " bpm"
                + (before > 0 ? ". Nelle 3 settimane prima: " + Math.round(before) + "." : ".")
                + " Con Wegovy può salire un po’: se resta alto, parlane col medico."));
        c.addView(label(rest ? "A riposo, bpm" : "Media del giorno, bpm"));
        addHealthBars(c, HealthData.lastDays(m, today, 7, 1), WARN, 0);
        content.addView(c);
    }

    void addPressureCard(List<Db.Pressure> l) {
        content.addView(heading("Pressione"));
        if (!l.isEmpty()) {
            String[] avg = new String[2]; int[] days = {7, 30};
            for (int k = 0; k < 2; k++) {
                String from = Util.addDays(Util.today(), -(days[k] - 1)); double s = 0, d = 0; int n = 0;
                for (Db.Pressure p : l) if (p.datetime.compareTo(from) >= 0) { s += p.sys; d += p.dia; n++; }
                avg[k] = n == 0 ? "—" : Math.round(s / n) + "/" + Math.round(d / n);
            }
            content.addView(miniStats(new String[][]{{"Ultima", l.get(0).sys + "/" + l.get(0).dia}, {"Media 7 giorni", avg[0]}, {"Media 30 giorni", avg[1]}}));
        }
        content.addView(primaryBtn("Aggiungi pressione", v -> pressureForm(null)));
        TextView note = caption("Valori indicativi. Se a casa sei spesso sopra 135/85, parlane col medico. Sopra 180/120, o con dolore al petto, fiato corto o confusione, chiedi aiuto subito (112).");
        note.setPadding(0, dp(2), 0, dp(10)); content.addView(note);
        List<View> rows = new ArrayList<>();
        int max = allPressures ? l.size() : Math.min(5, l.size());
        for (Db.Pressure p : l.subList(0, max)) {
            LinearLayout r = row();
            LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
            TextView t = body(capital(Util.fmtDateTime(p.datetime))); t.setTypeface(SEMI); t.setPadding(0, 0, 0, 0);
            col.addView(t);
            String sub = (p.pulse > 0 ? p.pulse + " bpm" : "") + (p.pulse > 0 && !nz(p.note).isEmpty() ? "\n" : "") + nz(p.note);
            if (!sub.isEmpty()) col.addView(caption(sub));
            r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(valueOf(p.sys + "/" + p.dia, ""));
            itemActions(r, () -> pressureForm(p), () -> confirmDelete("questa misura", () -> { db.deletePressure(p.id); showTab("salute"); }));
            rows.add(r);
        }
        addGroup(rows);
        if (l.size() > 5) content.addView(linkRow(allPressures ? "Mostra solo le ultime" : "Mostra tutte (" + l.size() + ")", ACCENT,
                v -> { allPressures = !allPressures; showTab("salute"); }));
    }

    void pressureForm(Db.Pressure existing) {
        LinearLayout f = formLayout();
        String[] dt = {existing != null ? existing.datetime : Util.nowDateTime()};
        f.addView(label("Data e ora")); f.addView(dateTimeField(dt));
        EditText sys = numInput("Es. 125", existing != null ? existing.sys + "" : "");
        f.addView(label("Massima (mmHg)")); f.addView(sys);
        EditText dia = numInput("Es. 80", existing != null ? existing.dia + "" : "");
        f.addView(label("Minima (mmHg)")); f.addView(dia);
        EditText pulse = numInput("Facoltativo", existing != null && existing.pulse > 0 ? existing.pulse + "" : "");
        f.addView(label("Battito (bpm)")); f.addView(pulse);
        EditText note = input("Nota (facoltativa)", existing != null ? existing.note : "", InputType.TYPE_CLASS_TEXT);
        f.addView(label("Nota")); f.addView(note);
        dialogForm("Pressione", f, () -> {
            Db.Pressure p = new Db.Pressure();
            p.id = existing != null ? existing.id : 0; p.datetime = dt[0]; p.note = note.getText().toString().trim();
            p.sys = Util.parseInt(sys.getText().toString(), 0); p.dia = Util.parseInt(dia.getText().toString(), 0);
            String pt = pulse.getText().toString().trim();
            p.pulse = pt.isEmpty() ? 0 : Util.parseInt(pt, -1);
            if (!Db.validPressure(p.sys, p.dia)) { toast("Controlla i valori: la massima va da 60 a 280, la minima da 30 a 180 ed è più bassa della massima."); return; }
            if (p.pulse != 0 && (p.pulse < 25 || p.pulse > 250)) { toast("Controlla il battito: va da 25 a 250."); return; }
            db.savePressure(p); toast("Pressione salvata."); showTab("salute");
        });
    }

    /** Parte del riepilogo per l'IA, solo se l'utente l'ha attivata in Salute. */
    String healthSummary(String from, String today) {
        StringBuilder sb = new StringBuilder("SALUTE (battito e sonno dall'orologio, pressione scritta a mano)\n");
        int start = sb.length();
        List<String> pts = new ArrayList<>(); double s = 0, d = 0;
        for (Db.Pressure p : allPressureList()) if (p.datetime.compareTo(from) >= 0) {
            s += p.sys; d += p.dia; pts.add(Util.fmtDateTime(p.datetime) + " " + p.sys + "/" + p.dia);
        }
        int n = pts.size();
        if (n > 0) sb.append("- Pressione media: ").append(Math.round(s / n)).append("/").append(Math.round(d / n)).append(" mmHg su ").append(n)
                .append(" misure; più recenti: ").append(String.join("; ", pts.subList(0, Math.min(10, n)))).append("\n");
        if (health != null) {
            double b = HealthData.average(health.beatAverages(), from, today), r = HealthData.average(health.resting, from, today),
                    sl = HealthData.average(health.sleepMin, from, today);
            if (b > 0) sb.append("- Battito medio: ").append(Math.round(b)).append(" bpm\n");
            if (r > 0) sb.append("- Battito a riposo: ").append(Math.round(r)).append(" bpm\n");
            if (sl > 0) sb.append("- Sonno medio: ").append(HealthData.duration(sl)).append(" a notte\n");
        }
        return sb.length() == start ? "" : sb.append("\n").toString();
    }

    // ---------- CORPO (peso, massa grassa e muscoli dall'orologio o scritti a mano) ----------
    void refreshIfOld() {
        if (health == null || System.currentTimeMillis() - health.loadedAt > 5 * 60000L) refreshHealth();
    }

    /** Misure del corpo dell'orologio e scritte a mano, dalla più recente, con il peso di quel giorno. */
    List<Db.Body> bodyList() {
        List<Db.Body> l = new ArrayList<>(db.bodies());
        if (health != null) l.addAll(health.bodies);
        List<Db.Weight> ws = db.weights();
        for (Db.Body b : l) if (b.kg <= 0) { // l'ultima pesata del diario entro due settimane
            String day = b.datetime.substring(0, 10);
            for (Db.Weight w : ws) if (w.date.compareTo(day) <= 0 && Util.daysBetween(w.date, day) <= 14) b.kg = w.kg;
        }
        Collections.sort(l, (a, b) -> b.datetime.compareTo(a.datetime));
        return l;
    }

    void screenCorpo() {
        boolean linked = HealthReader.readable(this);
        if (linked) refreshIfOld();
        List<Db.Body> l = bodyList();
        List<Db.Weight> ws = db.weights();
        Db.Body fat = null, muscle = null;
        for (Db.Body b : l) {
            if (fat == null && b.fat > 0) fat = b;
            if (muscle == null && b.muscle > 0) muscle = b;
        }
        if (fat != null) hero(SKY_BODY, "Massa grassa", Util.fmt1(fat.fat), "%",
                capital(Util.fmtDateTime(fat.datetime)) + (fat.fatKg() > 0 ? ", " + Util.fmt1(fat.fatKg()) + " kg" : ""), fatZone(l), 120);
        else hero(SKY_BODY, null, "Corpo", "", "Peso, massa grassa, muscoli e battito", new LandscapeView(this, BG, GREEN, TEXT), 100);

        if (!ws.isEmpty() || fat != null || muscle != null) content.addView(miniStats(new String[][]{
                {"Peso", ws.isEmpty() ? "—" : Util.fmt1(ws.get(ws.size() - 1).kg) + " kg"},
                {"Massa grassa", fat != null && fat.fatKg() > 0 ? Util.fmt1(fat.fatKg()) + " kg" : "—"},
                {"Muscolare", muscle != null ? Util.fmt1(muscle.muscle) + " kg" : "—"}}));
        String change = bodyChange(l);
        if (change != null) content.addView(body(change));
        content.addView(primaryBtn(muscle == null ? "Aggiungi massa muscolare" : "Aggiungi misura", v -> bodyForm(null)));
        if (linked && health == null) content.addView(caption("Leggo i dati dell’orologio…"));
        java.util.Set<String> errors = new java.util.LinkedHashSet<>();
        if (health != null) {
            errors.addAll(health.bodyErrors);
            for (String x : health.errors) if (x.startsWith("battito")) errors.add(x);
        }
        if (!errors.isEmpty()) {
            TextView e = caption("Non sono riuscito a leggere: " + String.join(", ", errors) + ".");
            e.setTextColor(RED); content.addView(e);
        }

        if (!HealthReader.allGranted(this, HealthReader.BODY)) addBodyLink();
        if (health != null) addBeatCard(health, true);

        if (!l.isEmpty()) {
            content.addView(heading("Tutte le misure"));
            List<View> rows = new ArrayList<>();
            for (Db.Body b : l.subList(0, allBodies ? l.size() : Math.min(8, l.size()))) {
                LinearLayout r = row();
                LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
                TextView t = body(capital(Util.fmtDateTime(b.datetime))); t.setTypeface(SEMI); t.setPadding(0, 0, 0, 0);
                col.addView(t);
                List<String> parts = new ArrayList<>();
                if (b.fatKg() > 0) parts.add("massa grassa " + Util.fmt1(b.fatKg()) + " kg");
                if (b.muscle > 0) parts.add("massa muscolare " + Util.fmt1(b.muscle) + " kg");
                String sub = capital(String.join(", ", parts));
                col.addView(caption((sub.isEmpty() ? "" : sub + "\n") + (b.fromWatch ? "Da Samsung Health" : "Scritta a mano")
                        + (nz(b.note).isEmpty() ? "" : "\n" + b.note)));
                r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
                if (b.fat > 0) r.addView(valueOf(Util.fmt1(b.fat) + "%", ""));
                if (!b.fromWatch) itemActions(r, () -> bodyForm(b), () -> confirmDelete("questa misura", () -> { db.deleteBody(b.id); showTab("corpo"); }));
                rows.add(r);
            }
            addGroup(rows);
            if (l.size() > 8) content.addView(linkRow(allBodies ? "Mostra solo le ultime" : "Mostra tutte (" + l.size() + ")", ACCENT,
                    v -> { allBodies = !allBodies; showTab("corpo"); }));
        }
        content.addView(caption("La massa grassa arriva da Samsung Health. La massa muscolare va scritta a mano: Samsung Health te la mostra, ma Connessione Salute non la passa alle altre app.\n\n"
                + "Le misure dell’orologio cambiano con l’acqua che hai bevuto: falle sempre alla stessa ora, meglio al mattino a digiuno, e guarda l’andamento più del singolo valore."));
        if (linked) content.addView(linkRow("Gestisci i permessi", ACCENT, v -> openHealthSettings()));
    }
    boolean allBodies;

    /** Variazione dalla prima misura: ogni valore si confronta con la sua prima volta. */
    String bodyChange(List<Db.Body> l) {
        Db.Body f1 = null, f2 = null, m1 = null, m2 = null;
        for (Db.Body b : l) { // dalla più recente
            if (b.fatKg() > 0) { if (f2 == null) f2 = b; f1 = b; }
            if (b.muscle > 0) { if (m2 == null) m2 = b; m1 = b; }
        }
        List<String> out = new ArrayList<>();
        if (f1 != null && Util.daysBetween(f1.datetime, f2.datetime) > 0)
            out.add("Massa grassa " + minus(Util.fmtSigned1(f2.fatKg() - f1.fatKg())) + "\u00A0kg dal " + monthDay(f1.datetime) + ".");
        if (m1 != null && Util.daysBetween(m1.datetime, m2.datetime) > 0)
            out.add("Massa muscolare " + minus(Util.fmtSigned1(m2.muscle - m1.muscle)) + "\u00A0kg dal " + monthDay(m1.datetime) + ".");
        return out.isEmpty() ? null : String.join("\n", out);
    }
    static String monthDay(String iso) {
        return Util.localDate(iso.substring(0, 10)).format(java.time.format.DateTimeFormatter.ofPattern("d MMMM", Locale.ITALY));
    }

    /** Il terreno della testata: massa grassa nel tempo. */
    View fatZone(List<Db.Body> l) {
        LandscapeView land = new LandscapeView(this, BG, GREEN, TEXT);
        List<Db.Body> f = new ArrayList<>();
        for (Db.Body b : l) if (b.fat > 0 && f.size() < 30) f.add(0, b);
        long span = f.size() < 2 ? 0 : minutes(f.get(0), f.get(f.size() - 1));
        if (span <= 0) return land;
        float[] x = new float[f.size()], y = new float[f.size()];
        for (int i = 0; i < x.length; i++) { x[i] = 0.86f * minutes(f.get(0), f.get(i)) / span; y[i] = (float) f.get(i).fat; }
        land.setCurve(x, y, x.length - 1);
        return land;
    }
    private static long minutes(Db.Body a, Db.Body b) {
        return java.time.temporal.ChronoUnit.MINUTES.between(Util.localDateTime(a.datetime), Util.localDateTime(b.datetime));
    }

    void addBodyLink() {
        LinearLayout c = card();
        c.addView(heading("Collega l’orologio"));
        if (!HealthReader.supported()) {
            c.addView(caption("Per leggere le misure dell’orologio serve Android 14 o successivo. Intanto puoi scriverle a mano."));
        } else {
            c.addView(caption("Forma può leggere la massa grassa e il battito. Il peso resta quello che scrivi tu. In Samsung Health, Impostazioni, Connessione Salute, permetti di condividerli, poi tocca Collega."));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(12);
            c.addView(coloredBtn("Collega", GREEN, v -> {
                if (prefs.getInt("bodyAsked", 0) >= 2) { openHealthSettings(); return; }
                requestPermissions(new String[]{HealthReader.FAT, HealthReader.BEAT, HealthReader.REST}, REQ_BODY);
            }), lp);
        }
        content.addView(c);
    }

    void bodyForm(Db.Body existing) {
        LinearLayout f = formLayout();
        String[] dt = {existing != null ? existing.datetime : Util.nowDateTime()};
        f.addView(label("Data e ora")); f.addView(dateTimeField(dt));
        EditText fat = numInput("Es. 28,5", existing != null && existing.fat > 0 ? fmtNum(existing.fat) : "");
        f.addView(label("Massa grassa (%)")); f.addView(fat);
        EditText mus = numInput("Es. 34,2", existing != null && existing.muscle > 0 ? fmtNum(existing.muscle) : "");
        f.addView(label("Massa muscolare (kg)")); f.addView(mus);
        EditText note = input("Nota (facoltativa)", existing != null ? existing.note : "", InputType.TYPE_CLASS_TEXT);
        f.addView(label("Nota")); f.addView(note);
        f.addView(caption("Basta uno dei due valori. Il peso lo prendo dal diario."));
        dialogForm("Misura", f, () -> {
            String ft = fat.getText().toString().trim(), mt = mus.getText().toString().trim();
            Db.Body b = new Db.Body();
            b.id = existing != null ? existing.id : 0; b.datetime = dt[0]; b.note = note.getText().toString().trim();
            b.fat = ft.isEmpty() ? 0 : Util.parseDouble(ft, -1); b.muscle = mt.isEmpty() ? 0 : Util.parseDouble(mt, -1);
            if (!Db.validBody(b.fat, b.muscle)) { toast("Controlla i valori: massa grassa da 2 a 75%, muscolare da 5 a 120 kg. Ne serve almeno uno."); return; }
            db.saveBody(b); toast("Misura salvata."); showTab("corpo");
        });
    }

    void screenSintomi() {
        pageHeader("Sintomi e benessere", "Una riga al giorno per capire come stai");
        content.addView(primaryBtn("Registra oggi", v -> symptomForm(null)));
        addNauseaByDayCard();
        List<Db.Symptom> rev = new ArrayList<>(db.symptoms());
        Collections.reverse(rev);
        List<View> symItems = new ArrayList<>();
        if (rev.isEmpty()) content.addView(body("Nessuna registrazione. Una riga al giorno aiuta a capire come reagisci alla terapia."));
        for (Db.Symptom s : rev) {
            LinearLayout item = card();
            item.addView(listHeader("🩺", VIOLET, capital(longDate(s.date)),
                    symptomText(s)
                    + (nz(s.note).isEmpty() ? "" : "\n" + s.note), ""));
            itemActions(item, () -> symptomForm(s), () -> confirmDelete("questa registrazione", () -> { db.deleteSymptom(s.id); showTab("sintomi"); }));
            symItems.add(item);
        }
        addGroup(symItems);
    }

    /** Solo i disturbi presenti, poi fame, energia e umore (tutti da 0 a 5). */
    static String symptomText(Db.Symptom s) {
        String[] n = {"nausea", "vomito", "reflusso", "stipsi", "diarrea"};
        int[] v = {s.nausea, s.vomito, s.reflusso, s.stipsi, s.diarrea};
        List<String> bad = new ArrayList<>();
        for (int i = 0; i < n.length; i++) if (v[i] > 0) bad.add(n[i] + " " + v[i]);
        return (bad.isEmpty() ? "Nessun disturbo" : capital(String.join(", ", bad)))
                + "\nFame " + s.fame + ", energia " + s.energia + ", umore " + s.umore;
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
        String today = Util.today();
        int total = db.waterOn(today);
        double goal = prefDouble("waterGoal", 2000);
        LandscapeView sea = new LandscapeView(this, BG, LINE_WATER, TEXT);
        sea.setWater(goal > 0 ? (float) (total / goal) : 0.5f);
        hero(SKY_WATER, "Oggi hai bevuto", litres(total), "L", goal <= 0 ? null : total >= goal ? "Obiettivo di " + litres(goal) + " L raggiunto"
                : "Mancano " + litres(goal - total) + " L a " + litres(goal), sea, 150);
        LinearLayout leftCol = new LinearLayout(this); leftCol.setOrientation(LinearLayout.VERTICAL);
        leftCol.addView(waterButtons("acqua"));
        EditText custom = input("Quantità in ml", "", InputType.TYPE_CLASS_NUMBER);
        leftCol.addView(label("Altra quantità")); leftCol.addView(custom);
        leftCol.addView(secondaryBtn("Aggiungi", v -> {
            int ml = Util.parseInt(custom.getText().toString(), 0);
            if (ml <= 0 || ml > 5000) { toast("Inserisci una quantità valida in ml."); return; }
            db.addWater(today, ml); showTab("acqua");
        }));
        LinearLayout hist = card();
        hist.addView(heading("Ultimi 7 giorni"));
        float[] vals = new float[7]; String[] labs = last7Labels(); int sum = 0, ok = 0;
        for (int i = 6; i >= 0; i--) {
            int ml = db.waterOn(Util.addDays(today, -i));
            vals[6 - i] = ml / 1000f; sum += ml; if (goal > 0 && ml >= goal) ok++;
        }
        BarsView bars = new BarsView(this, ACCENT2);
        bars.setData(vals, labs, (float) goal / 1000f); bars.setShowValues(true, 1);
        hist.addView(bars, new LinearLayout.LayoutParams(-1, dp(160)));
        hist.addView(caption("In media " + litres(sum / 7.0) + " L al giorno" + (goal > 0 ? ", obiettivo raggiunto " + ok + (ok == 1 ? " giorno" : " giorni") + " su 7." : ".")));
        TextView reset = linkRow("Azzera il totale di oggi", RED, v ->
                confirmDelete("il totale acqua di oggi", () -> { db.resetWater(today); showTab("acqua"); }));
        hist.addView(reset);
        addTwoCol(leftCol, hist, 1f);
    }
    /** Millilitri in litri con al massimo due decimali: 1250 → "1,25". */
    static String litres(double ml) {
        return new java.text.DecimalFormat("0.##", java.text.DecimalFormatSymbols.getInstance(Locale.ITALY)).format(ml / 1000.0);
    }

    // ---------- CONSIGLI IA ----------
    void screenIA() {
        pageHeader("Consigli IA", "Consigli su misura dai tuoi dati");

        LinearLayout ask = card();
        ask.addView(heading("Chiedi un consiglio"));
        ask.addView(caption("L'IA legge il riepilogo dei tuoi dati (peso, iniezioni, pasti, acqua, sintomi) e risponde qui. Consigli generali: per dose, farmaco o sintomi importanti senti sempre il medico."));
        LinearLayout toggle = row();
        Button b7 = aiDays == 7 ? primaryBtn("Ultimi 7 giorni", null) : secondaryBtn("Ultimi 7 giorni", null);
        Button b30 = aiDays == 30 ? primaryBtn("Ultimi 30 giorni", null) : secondaryBtn("Ultimi 30 giorni", null);
        b7.setOnClickListener(v -> { aiDays = 7; showTab("ia"); });
        b30.setOnClickListener(v -> { aiDays = 30; showTab("ia"); });
        LinearLayout.LayoutParams lp7 = new LinearLayout.LayoutParams(0, -1, 1f); lp7.rightMargin = dp(8);
        toggle.addView(b7, lp7);
        toggle.addView(b30, new LinearLayout.LayoutParams(0, -1, 1f));
        LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(-1, -2); tlp.topMargin = dp(10);
        ask.addView(toggle, tlp);
        EditText question = input("Es. Come posso aumentare le proteine senza nausea?", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        ask.addView(label("La tua domanda (facoltativa)")); ask.addView(question);
        LinearLayout chips = row();
        String[] sugg = {"Come sto andando?", "Idee per più proteine", "Ho nausea: cosa mangio?"};
        for (int i = 0; i < sugg.length; i++) {
            String q = sugg[i];
            Button c = secondaryBtn(q, v -> question.setText(q));
            c.setTextSize(14); c.setMinHeight(dp(48)); c.setMinimumHeight(dp(48)); c.setPadding(dp(6), dp(4), dp(6), dp(4));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -1, 1f); // alti uguali anche se uno va a capo
            if (i < sugg.length - 1) lp.rightMargin = dp(6);
            chips.addView(c, lp);
        }
        LinearLayout.LayoutParams chlp = new LinearLayout.LayoutParams(-1, -2); chlp.topMargin = dp(4); chlp.bottomMargin = dp(8);
        ask.addView(chips, chlp);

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
            if (aiConfigured()) withHealth(go); else setupGeminiDialog(() -> withHealth(go));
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
            if (show) withHealth(() -> preview.setText(buildSummary(aiDays, "")));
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
                ? "Configurata: " + (AiRetry.isGemini(curEp) ? "Google Gemini" : curEp) + ", " + curModel
                : "Non ancora configurata. Il modo più semplice è Google Gemini, gratis: tocca il pulsante qui sotto."));
        api.addView(coloredBtn("Usa Google Gemini (gratis)", ACCENT, v -> setupGeminiDialog(() -> showTab("ia"))));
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

        if (prefs.getBoolean("aiHealth", false)) sb.append(healthSummary(from, today));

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
