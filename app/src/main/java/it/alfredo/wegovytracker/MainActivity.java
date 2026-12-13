package it.alfredo.wegovytracker;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.content.pm.PackageManager;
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
 * Percorso Peso — diario personale locale per dieta e terapia settimanale.
 * Singola Activity, viste programmatiche, nessuna dipendenza esterna.
 */
public class MainActivity extends Activity {
    // palette chiara premium (health app)
    static final int BG = Color.rgb(244, 246, 245);
    static final int CARD = Color.WHITE;
    static final int CARD2 = Color.rgb(237, 241, 239);
    static final int TEXT = Color.rgb(24, 33, 29);
    static final int MUTED = Color.rgb(112, 126, 119);
    static final int ACCENT = Color.rgb(11, 122, 85);
    static final int ACCENT_DARK = Color.rgb(8, 94, 66);
    static final int TEAL = Color.rgb(38, 128, 128);
    static final int ACCENT2 = Color.rgb(62, 116, 178);
    static final int WARN = Color.rgb(194, 106, 42);
    static final int VIOLET = Color.rgb(116, 102, 180);
    static final int CORAL = Color.rgb(205, 92, 104);
    static final int LINE = Color.rgb(232, 238, 235);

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

    static final int REQ_EXPORT = 101, REQ_IMPORT = 102, REQ_CSV = 103, REQ_NOTIF = 104;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        db = new Db(this);
        prefs = getSharedPreferences(ReminderReceiver.PREFS, MODE_PRIVATE);
        if (saved != null) currentTab = saved.getString("tab", "home");
        buildUI();
        showTab(currentTab);
        ReminderReceiver.schedule(this);
        new UpdateChecker(this).check(false);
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
        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        int pad = exp ? 36 : 20;
        content.setPadding(dp(pad), dp(exp ? 30 : 22), dp(pad), dp(36));
        scrollView.addView(content, new ViewGroup.LayoutParams(-1, -2));
        navBar = new LinearLayout(this);
        if (exp) {
            navBar.setOrientation(LinearLayout.VERTICAL);
            navBar.setPadding(dp(14), dp(28), dp(14), dp(28));
            root.addView(navBar, new LinearLayout.LayoutParams(dp(118), -1));
            root.addView(scrollView, new LinearLayout.LayoutParams(0, -1, 1f));
        } else {
            navBar.setOrientation(LinearLayout.HORIZONTAL);
            navBar.setGravity(Gravity.CENTER_VERTICAL);
            GradientDrawable pill = new GradientDrawable();
            pill.setColor(Color.WHITE); pill.setCornerRadius(dp(999));
            pill.setStroke(dp(1), LINE);
            navBar.setBackground(pill);
            navBar.setElevation(dp(10));
            navBar.setPadding(dp(8), dp(7), dp(8), dp(7));
            root.addView(scrollView, new LinearLayout.LayoutParams(-1, 0, 1f));
            LinearLayout.LayoutParams nlp = new LinearLayout.LayoutParams(-1, -2);
            nlp.leftMargin = dp(16); nlp.rightMargin = dp(16);
            nlp.topMargin = dp(4); nlp.bottomMargin = dp(14);
            root.addView(navBar, nlp);
        }
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR);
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

    // ---------- navigazione ----------
    void buildNav() {
        navBar.removeAllViews();
        boolean exp = expanded();
        if (exp) {
            TextView logo = new TextView(this);
            logo.setText("PP"); logo.setTextSize(17); logo.setGravity(Gravity.CENTER);
            logo.setTypeface(Typeface.DEFAULT_BOLD); logo.setTextColor(Color.WHITE);
            GradientDrawable lg = new GradientDrawable();
            lg.setShape(GradientDrawable.OVAL); lg.setColor(ACCENT_DARK);
            logo.setBackground(lg);
            LinearLayout.LayoutParams llp = new LinearLayout.LayoutParams(dp(54), dp(54));
            llp.gravity = Gravity.CENTER_HORIZONTAL; llp.bottomMargin = dp(26);
            navBar.addView(logo, llp);
        }
        String[][] tabs = {{"home", "⌂", "Home"}, {"peso", "⚖", "Peso"}, {"iniezioni", "💉", "Iniezioni"}, {"pasti", "🍽", "Pasti"}, {"altro", "•••", "Altro"}};
        for (String[] t : tabs) {
            boolean active = t[0].equals(currentTab) || (t[0].equals("altro") && isAltroTab(currentTab));
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setMinimumHeight(dp(exp ? 74 : 56));
            item.setPadding(dp(4), dp(7), dp(4), dp(7));
            if (active) {
                GradientDrawable g = new GradientDrawable();
                g.setColor(Color.rgb(220, 240, 231)); g.setCornerRadius(dp(exp ? 24 : 999));
                item.setBackground(g);
            }
            TextView icon = new TextView(this);
            icon.setText(t[1]); icon.setTextSize(exp ? 22 : 19); icon.setGravity(Gravity.CENTER);
            icon.setTextColor(active ? ACCENT_DARK : MUTED);
            TextView lab = new TextView(this);
            lab.setText(t[2]); lab.setTextSize(exp ? 12.5f : 11.5f); lab.setGravity(Gravity.CENTER);
            lab.setTextColor(active ? ACCENT_DARK : MUTED);
            if (active) lab.setTypeface(Typeface.DEFAULT_BOLD);
            item.addView(icon); item.addView(lab);
            final String tab = t[0];
            item.setOnClickListener(v -> showTab(tab));
            LinearLayout.LayoutParams lp = exp
                    ? new LinearLayout.LayoutParams(-1, -2)
                    : new LinearLayout.LayoutParams(0, -2, 1f);
            if (exp) lp.bottomMargin = dp(10); else { lp.leftMargin = dp(2); lp.rightMargin = dp(2); }
            navBar.addView(item, lp);
        }
    }
    boolean isAltroTab(String t) { return t.equals("sintomi") || t.equals("acqua") || t.equals("ia") || t.equals("impostazioni"); }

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
            case "impostazioni": screenImpostazioni(); break;
            default: screenHome();
        }
    }

    // ---------- helper UI ----------
    TextView title(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(expanded() ? 38 : 32);
        t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextColor(TEXT);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
    }
    LinearLayout header(String s, String sub) {
        LinearLayout h = new LinearLayout(this); h.setOrientation(LinearLayout.VERTICAL);
        h.addView(title(s));
        TextView st = new TextView(this); st.setText(sub); st.setTextSize(15);
        st.setTextColor(MUTED); st.setPadding(0, dp(2), 0, dp(22));
        h.addView(st); return h;
    }
    TextView label(String s) {
        TextView t = new TextView(this); t.setText(s.toUpperCase(Locale.ITALIAN)); t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT_BOLD); t.setLetterSpacing(0.08f);
        t.setTextColor(MUTED); t.setPadding(0, dp(12), 0, dp(6)); return t;
    }
    TextView caption(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(14);
        t.setTextColor(MUTED); t.setLineSpacing(0, 1.25f);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
    }
    TextView body(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(16);
        t.setTextColor(TEXT); t.setLineSpacing(0, 1.3f);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
    }
    TextView heading(String s) {
        TextView t = body(s); t.setTextSize(19); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(2), 0, dp(6)); return t;
    }
    TextView big(String s) {
        TextView t = body(s); t.setTextSize(40); t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setPadding(0, dp(2), 0, dp(4)); return t;
    }
    static int tint(int color, int alpha) {
        return Color.argb(alpha, Color.red(color), Color.green(color), Color.blue(color));
    }
    LinearLayout card() {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(CARD); g.setCornerRadius(dp(28));
        g.setStroke(dp(1), LINE);
        c.setBackground(g);
        c.setElevation(dp(1));
        c.setPadding(dp(22), dp(20), dp(22), dp(20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(14);
        c.setLayoutParams(lp);
        return c;
    }
    LinearLayout gradientCard(int c1, int c2) {
        LinearLayout c = new LinearLayout(this);
        c.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable g = new GradientDrawable();
        g.setColor(c1);
        g.setCornerRadius(dp(30));
        c.setBackground(g);
        c.setElevation(dp(2));
        c.setPadding(dp(22), dp(20), dp(22), dp(20));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(16);
        c.setLayoutParams(lp);
        return c;
    }
    TextView whiteLabel(String s) {
        TextView t = new TextView(this); t.setText(s.toUpperCase(Locale.ITALIAN)); t.setTextSize(12);
        t.setTypeface(Typeface.DEFAULT_BOLD); t.setLetterSpacing(0.1f);
        t.setTextColor(Color.argb(210, 255, 255, 255)); return t;
    }
    TextView whiteBody(String s) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(15);
        t.setTextColor(Color.argb(235, 255, 255, 255)); t.setLineSpacing(0, 1.3f);
        t.setPadding(0, dp(2), 0, dp(2)); return t;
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
        wrap.addView(f, new LinearLayout.LayoutParams(0, dp(9), Math.max(p, 0.001f)));
        wrap.addView(new View(this), new LinearLayout.LayoutParams(0, dp(9), Math.max(100 - p, 0.001f)));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(9));
        lp.topMargin = dp(8); lp.bottomMargin = dp(4);
        wrap.setLayoutParams(lp);
        return wrap;
    }
    TextView iconCircle(String emoji, int color) {
        TextView t = new TextView(this);
        t.setText(emoji); t.setTextSize(20); t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL); g.setColor(tint(color, 32));
        t.setBackground(g);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(dp(48), dp(48));
        lp.rightMargin = dp(14);
        t.setLayoutParams(lp);
        return t;
    }
    LinearLayout listHeader(String emoji, int color, String title, String sub, String value) {
        LinearLayout r = row();
        r.addView(iconCircle(emoji, color));
        LinearLayout col = new LinearLayout(this); col.setOrientation(LinearLayout.VERTICAL);
        TextView tt = new TextView(this); tt.setText(title); tt.setTextSize(17);
        tt.setTypeface(Typeface.DEFAULT_BOLD); tt.setTextColor(TEXT);
        col.addView(tt);
        if (sub != null && !sub.isEmpty()) {
            TextView st = caption(sub); st.setTextSize(13.5f); col.addView(st);
        }
        r.addView(col, new LinearLayout.LayoutParams(0, -2, 1f));
        if (value != null && !value.isEmpty()) {
            TextView v = new TextView(this); v.setText(value); v.setTextSize(17);
            v.setTypeface(Typeface.DEFAULT_BOLD); v.setTextColor(color);
            r.addView(v);
        }
        return r;
    }
    LinearLayout statCard(String emoji, int color, String label, String value, String sub, int pct) {
        LinearLayout c = card();
        c.setPadding(dp(16), dp(16), dp(16), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
        lp.bottomMargin = dp(12);
        c.setLayoutParams(lp);
        c.addView(iconCircle(emoji, color));
        TextView lab = label(label); lab.setPadding(0, dp(10), 0, dp(2)); c.addView(lab);
        TextView v = new TextView(this); v.setText(value); v.setTextSize(24);
        v.setTypeface(Typeface.DEFAULT_BOLD); v.setTextColor(TEXT);
        c.addView(v);
        if (sub != null && !sub.isEmpty()) { TextView st = caption(sub); st.setTextSize(13); c.addView(st); }
        if (pct >= 0) c.addView(progressTrack(pct, color, CARD2));
        return c;
    }
    Button primaryBtn(String s, View.OnClickListener l) { return coloredBtn(s, ACCENT, TEAL, l); }
    Button coloredBtn(String s, int c1, int c2, View.OnClickListener l) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(16.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(Color.WHITE);
        GradientDrawable g = new GradientDrawable();
        g.setColor(c1);
        g.setCornerRadius(dp(999));
        b.setBackground(g); b.setElevation(dp(1));
        b.setMinHeight(dp(56)); b.setPadding(dp(18), dp(8), dp(18), dp(8));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6); lp.bottomMargin = dp(8); b.setLayoutParams(lp);
        return b;
    }
    Button secondaryBtn(String s, View.OnClickListener l) {
        Button b = new Button(this); b.setText(s); b.setAllCaps(false); b.setTextSize(15.5f);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setTextColor(TEXT);
        GradientDrawable g = new GradientDrawable();
        g.setColor(Color.WHITE); g.setCornerRadius(dp(999));
        g.setStroke(dp(1), LINE);
        b.setBackground(g); b.setMinHeight(dp(50));
        b.setPadding(dp(16), dp(6), dp(16), dp(6));
        b.setOnClickListener(l);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(5); lp.bottomMargin = dp(6); b.setLayoutParams(lp);
        return b;
    }
    EditText input(String hint, String value, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint); e.setHintTextColor(Color.rgb(150, 163, 156)); e.setTextColor(TEXT);
        e.setText(value == null ? "" : value);
        e.setInputType(inputType); e.setTextSize(17); e.setMinHeight(dp(56));
        GradientDrawable g = new GradientDrawable(); g.setColor(CARD2); g.setCornerRadius(dp(18));
        e.setBackground(g); e.setPadding(dp(16), dp(12), dp(16), dp(12));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10); e.setLayoutParams(lp);
        return e;
    }
    EditText numInput(String hint, String value) {
        return input(hint, value, InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
    }
    Spinner spinner(String[] items, String selected) {
        Spinner sp = new Spinner(this);
        ArrayAdapter<String> ad = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items);
        sp.setAdapter(ad); sp.setMinimumHeight(dp(56));
        GradientDrawable g = new GradientDrawable(); g.setColor(CARD2); g.setCornerRadius(dp(18));
        sp.setBackground(g); sp.setPadding(dp(12), 0, dp(12), 0);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(10); sp.setLayoutParams(lp);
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
        Button b = secondaryBtn("📅 " + Util.fmtDateTime(holder[0]), null);
        b.setOnClickListener(v -> pickDate(holder[0], d -> {
            String time = holder[0].length() > 10 ? holder[0].substring(11) : "09:00";
            pickTime(time, t -> { holder[0] = d + " " + t; b.setText("📅 " + Util.fmtDateTime(holder[0])); });
        }));
        wrap.addView(b); return wrap;
    }
    LinearLayout dateField(String[] holder) {
        LinearLayout wrap = new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL);
        Button b = secondaryBtn("📅 " + Util.fmtDate(holder[0]), null);
        b.setOnClickListener(v -> pickDate(holder[0], d -> { holder[0] = d; b.setText("📅 " + Util.fmtDate(d)); }));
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
        ScrollView sv = new ScrollView(this);
        form.setPadding(dp(22), dp(10), dp(22), dp(10));
        sv.addView(form);
        AlertDialog dlg = new AlertDialog.Builder(this).setTitle(dialogTitle).setView(sv)
                .setPositiveButton("Salva", (d, w) -> onSave.run())
                .setNegativeButton("Annulla", null).create();
        dlg.show();
        if (dlg.getWindow() != null) {
            int w = Math.min(dp(560), getResources().getDisplayMetrics().widthPixels - dp(32));
            dlg.getWindow().setLayout(w, WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }
    LinearLayout formLayout() { LinearLayout f = new LinearLayout(this); f.setOrientation(LinearLayout.VERTICAL); return f; }

    double prefDouble(String key, double def) { return Util.parseDouble(prefs.getString(key, ""), def); }

    // ---------- HOME ----------
    void screenHome() {
        content.addView(header("Ciao, Alfredo", "Ecco il tuo percorso di oggi"));
        List<Db.Weight> weights = db.weights();
        List<Db.Injection> injs = db.injections();
        String today = Util.today();

        LinearLayout hero = gradientCard(ACCENT_DARK, ACCENT_DARK);
        if (weights.isEmpty()) {
            hero.addView(whiteLabel("Il tuo percorso"));
            TextView t = new TextView(this); t.setText("Iniziamo!"); t.setTextSize(34);
            t.setTypeface(Typeface.DEFAULT_BOLD); t.setTextColor(Color.WHITE);
            t.setPadding(0, dp(6), 0, dp(4)); hero.addView(t);
            hero.addView(whiteBody("Registra il primo peso per vedere progressi, grafico e obiettivo."));
        } else {
            Db.Weight last = weights.get(weights.size() - 1);
            Db.Weight first = weights.get(0);
            LinearLayout top = row();
            TextView wl = whiteLabel("Peso attuale");
            top.addView(wl, new LinearLayout.LayoutParams(0, -2, 1f));
            TextView datePill = new TextView(this);
            datePill.setText(Util.fmtDate(last.date)); datePill.setTextSize(12.5f);
            datePill.setTypeface(Typeface.DEFAULT_BOLD); datePill.setTextColor(Color.WHITE);
            datePill.setPadding(dp(12), dp(5), dp(12), dp(5));
            GradientDrawable pg = new GradientDrawable();
            pg.setColor(Color.argb(70, 255, 255, 255)); pg.setCornerRadius(dp(999));
            datePill.setBackground(pg);
            top.addView(datePill);
            hero.addView(top);
            TextView bigW = new TextView(this);
            bigW.setText(Util.fmt1(last.kg) + " kg"); bigW.setTextSize(52);
            bigW.setTypeface(Typeface.DEFAULT_BOLD); bigW.setTextColor(Color.WHITE);
            bigW.setPadding(0, dp(4), 0, dp(2));
            hero.addView(bigW);
            double diff = last.kg - first.kg;
            String sub = (diff < 0 ? "▼ " : diff > 0 ? "▲ " : "") + Util.fmtSigned1(diff) + " kg dall'inizio (" + Util.fmt1(first.kg) + " kg)"
                    + "  •  7 gg: " + changeSince(weights, 7) + "  •  30 gg: " + changeSince(weights, 30);
            double height = prefDouble("heightCm", 0);
            if (height > 0) sub += "  •  IMC " + Util.fmt1(last.kg / Math.pow(height / 100.0, 2));
            hero.addView(whiteBody(sub));
            double target = prefDouble("targetKg", 0);
            if (target > 0) {
                double total = first.kg - target;
                double done = first.kg - last.kg;
                int pct = total > 0 ? (int) Math.max(0, Math.min(100, Math.round(done / total * 100))) : 100;
                hero.addView(progressTrack(pct, Color.WHITE, Color.argb(80, 255, 255, 255)));
                hero.addView(whiteBody("Obiettivo " + Util.fmt1(target) + " kg — " + pct + "% raggiunto, mancano " + Util.fmt1(Math.max(0, last.kg - target)) + " kg"));
            }
        }
        if (expanded() && !weights.isEmpty()) {
            LinearLayout chartCard = card();
            chartCard.addView(label("Andamento peso"));
            ChartView mini = new ChartView(this);
            double tg = prefDouble("targetKg", 0);
            mini.setData(weights, tg > 0 ? tg : null);
            chartCard.addView(mini);
            addTwoCol(hero, chartCard, 1.15f);
        } else {
            content.addView(hero);
        }

        // griglia statistiche: 4 colonne da aperto, 2x2 da chiuso
        String injValue = "—", injSub = "Nessuna iniezione registrata";
        if (!injs.isEmpty()) {
            Db.Injection last = injs.get(injs.size() - 1);
            String due = Util.addDays(last.datetime.substring(0, 10), 7);
            long days = Util.daysBetween(today, due);
            injValue = Util.fmtDate(due);
            injSub = (days > 1 ? "Tra " + days + " giorni" : days == 1 ? "Domani" : days == 0 ? "Oggi!" : "In ritardo di " + (-days) + " giorni")
                    + "\nSito suggerito: " + nextSite(last.site);
        }
        int kcal = 0; double protein = 0;
        for (Db.Meal m : db.meals()) if (m.datetime.startsWith(today)) { kcal += m.kcal; protein += m.protein; }
        int water = db.waterOn(today);
        double kcalGoal = prefDouble("kcalGoal", 0), protGoal = prefDouble("proteinGoal", 0), waterGoal = prefDouble("waterGoal", 2000);

        LinearLayout scInj = statCard("💉", WARN, "Prossima iniezione", injValue, injSub, -1);
        LinearLayout scWater = statCard("💧", ACCENT2, "Acqua oggi", water + " ml",
                "Obiettivo " + (int) waterGoal + " ml",
                (int) Math.min(100, waterGoal > 0 ? water * 100 / waterGoal : 0));
        LinearLayout scKcal = statCard("🔥", CORAL, "Calorie oggi", kcal + " kcal",
                kcalGoal > 0 ? "Obiettivo " + (int) kcalGoal + " kcal" : "Nessun obiettivo impostato",
                kcalGoal > 0 ? (int) Math.min(100, kcal * 100 / kcalGoal) : -1);
        LinearLayout scProt = statCard("🍗", VIOLET, "Proteine oggi", Util.fmt1(protein) + " g",
                protGoal > 0 ? "Obiettivo " + (int) protGoal + " g" : "Nessun obiettivo impostato",
                protGoal > 0 ? (int) Math.min(100, protein * 100 / protGoal) : -1);
        if (expanded()) {
            LinearLayout grid = row(); grid.setGravity(Gravity.TOP);
            LinearLayout[] all = {scInj, scWater, scKcal, scProt};
            for (int i = 0; i < all.length; i++) {
                LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1f);
                lp.bottomMargin = dp(14);
                if (i < all.length - 1) lp.rightMargin = dp(14);
                grid.addView(all[i], lp);
            }
            content.addView(grid);
        } else {
            LinearLayout grid1 = row(); grid1.setGravity(Gravity.TOP);
            ((LinearLayout.LayoutParams) scInj.getLayoutParams()).rightMargin = dp(12);
            grid1.addView(scInj); grid1.addView(scWater);
            content.addView(grid1);
            LinearLayout grid2 = row(); grid2.setGravity(Gravity.TOP);
            ((LinearLayout.LayoutParams) scKcal.getLayoutParams()).rightMargin = dp(12);
            grid2.addView(scKcal); grid2.addView(scProt);
            content.addView(grid2);
        }

        LinearLayout quick = row();
        Button q1 = primaryBtn("+ Peso", v -> weightForm(null));
        Button q2 = coloredBtn("+ Iniezione", WARN, CORAL, v -> injectionForm(null));
        Button q3 = secondaryBtn("+ Pasto", v -> mealForm(null));
        for (Button b : new Button[]{q1, q2, q3}) b.setTextSize(15);
        ((LinearLayout.LayoutParams) q1.getLayoutParams()).rightMargin = dp(8);
        ((LinearLayout.LayoutParams) q2.getLayoutParams()).rightMargin = dp(8);
        quick.addView(q1, new LinearLayout.LayoutParams(0, -2, 1f));
        quick.addView(q2, new LinearLayout.LayoutParams(0, -2, 1f));
        quick.addView(q3, new LinearLayout.LayoutParams(0, -2, 1f));
        ((LinearLayout.LayoutParams) q1.getLayoutParams()).rightMargin = dp(8);
        ((LinearLayout.LayoutParams) q2.getLayoutParams()).rightMargin = dp(8);
        content.addView(quick);

        LinearLayout waterRow = row();
        Button w1 = secondaryBtn("💧 +250 ml acqua", v -> { db.addWater(today, 250); showTab("home"); });
        waterRow.addView(w1, new LinearLayout.LayoutParams(0, -2, 1f));
        content.addView(waterRow);

        LinearLayout ai = gradientCard(Color.rgb(74, 64, 128), Color.rgb(74, 64, 128));
        ai.addView(whiteLabel("Consigli personalizzati"));
        TextView aiT = new TextView(this); aiT.setText("🤖 Chiedi a Muse");
        aiT.setTextSize(22); aiT.setTypeface(Typeface.DEFAULT_BOLD); aiT.setTextColor(Color.WHITE);
        aiT.setPadding(0, dp(4), 0, dp(2)); ai.addView(aiT);
        ai.addView(whiteBody("Prepara il riepilogo dei tuoi progressi e ricevilo in chat con consigli su misura. Tocca per iniziare ›"));
        ai.setOnClickListener(v -> showTab("ia"));
        content.addView(ai);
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
                val.setTypeface(Typeface.DEFAULT_BOLD); val.setTextColor(TEXT); val.setGravity(Gravity.CENTER);
                cc.addView(lab); cc.addView(val);
                stats.addView(cc, new LinearLayout.LayoutParams(0, -2, 1f));
            }
            c.addView(stats);
            TextView var = caption("Variazione totale " + Util.fmtSigned1(last.kg - first.kg) + " kg  •  7 giorni: " + changeSince(weights, 7) + "  •  30 giorni: " + changeSince(weights, 30));
            var.setGravity(Gravity.CENTER); c.addView(var);
        }
        Button addW = primaryBtn("+ Aggiungi peso", v -> weightForm(null));
        if (expanded()) {
            LinearLayout side = new LinearLayout(this); side.setOrientation(LinearLayout.VERTICAL);
            LinearLayout hint = card();
            hint.addView(heading("Registra il peso"));
            hint.addView(caption("Pesati con regolarità, meglio al mattino a digiuno: l'andamento conta più del singolo giorno."));
            side.addView(hint);
            side.addView(addW);
            addTwoCol(c, side, 1.7f);
        } else {
            content.addView(c);
            content.addView(addW);
        }
        List<Db.Weight> rev = new ArrayList<>(weights);
        Collections.reverse(rev);
        List<View> items = new ArrayList<>();
        for (Db.Weight w : rev) {
            LinearLayout item = card();
            item.addView(listHeader("⚖️", ACCENT, Util.fmt1(w.kg) + " kg",
                    Util.fmtDate(w.date) + (nz(w.note).isEmpty() ? "" : "  •  " + w.note), ""));
            LinearLayout r = row();
            r.addView(secondaryBtn("Modifica", v -> weightForm(w)), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(secondaryBtn("Elimina", v -> confirmDelete("questo peso", () -> { db.deleteWeight(w.id); showTab("peso"); })), new LinearLayout.LayoutParams(0, -2, 1f));
            item.addView(r);
            items.add(item);
        }
        addGrid(items, 2);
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
            c.addView(whiteLabel("💉 Prossima iniezione"));
            TextView bt = new TextView(this); bt.setText(Util.fmtDate(due)); bt.setTextSize(38);
            bt.setTypeface(Typeface.DEFAULT_BOLD); bt.setTextColor(Color.WHITE);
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
            LinearLayout r = row();
            r.addView(secondaryBtn("Modifica", v -> injectionForm(i)), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(secondaryBtn("Elimina", v -> confirmDelete("questa iniezione", () -> { db.deleteInjection(i.id); showTab("iniezioni"); })), new LinearLayout.LayoutParams(0, -2, 1f));
            item.addView(r);
            injItems.add(item);
        }
        addGrid(injItems, 2);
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
                    g.setColor(sel ? WARN : Color.WHITE); g.setCornerRadius(dp(999));
                    g.setStroke(dp(1), sel ? WARN : LINE);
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
        c.addView(whiteLabel("🔥 Totali di oggi"));
        TextView bt = new TextView(this); bt.setText(kcal + " kcal"); bt.setTextSize(42);
        bt.setTypeface(Typeface.DEFAULT_BOLD); bt.setTextColor(Color.WHITE);
        bt.setPadding(0, dp(4), 0, dp(2)); c.addView(bt);
        if (kcalGoal > 0) c.addView(progressTrack((int) Math.min(100, kcal * 100 / kcalGoal), Color.WHITE, Color.argb(80, 255, 255, 255)));
        c.addView(whiteBody("Proteine: " + Util.fmt1(protein) + " g" + (protGoal > 0 ? " / " + (int) protGoal + " g" : "")
                + (kcalGoal > 0 ? "   •   Obiettivo: " + (int) kcalGoal + " kcal" : "")));
        content.addView(c);
        content.addView(primaryBtn("+ Aggiungi pasto", v -> mealForm(null)));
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
                String extra = m.datetime.substring(11) + "  •  " + Util.fmt1(m.protein) + " g proteine"
                        + (m.carbs > 0 ? "  •  Carb " + Util.fmt1(m.carbs) + " g" : "")
                        + (m.fat > 0 ? "  •  Grassi " + Util.fmt1(m.fat) + " g" : "")
                        + (m.satiety > 0 ? "  •  Sazietà " + m.satiety + "/5" : "")
                        + (m.nausea > 0 ? "  •  Nausea " + m.nausea + "/5" : "")
                        + (nz(m.note).isEmpty() ? "" : "\n" + m.note);
                item.addView(listHeader(mealIcon, CORAL,
                        nz(m.type) + (nz(m.descr).isEmpty() ? "" : " — " + m.descr),
                        extra, m.kcal + " kcal"));
                LinearLayout r = row();
                r.addView(secondaryBtn("Modifica", v -> mealForm(m)), new LinearLayout.LayoutParams(0, -2, 1f));
                r.addView(secondaryBtn("Elimina", v -> confirmDelete("questo pasto", () -> { db.deleteMeal(m.id); showTab("pasti"); })), new LinearLayout.LayoutParams(0, -2, 1f));
                item.addView(r);
                mealItems.add(item);
            }
            addGrid(mealItems, 2);
        }
        if (days.isEmpty()) content.addView(body("Nessun pasto registrato."));
    }

    void mealForm(Db.Meal existing) {
        LinearLayout f = formLayout();
        String[] dt = {existing != null ? existing.datetime : Util.nowDateTime()};
        f.addView(label("Data e ora")); f.addView(dateTimeField(dt));
        Spinner type = spinner(MEAL_TYPES, existing != null ? existing.type : guessMealType());
        f.addView(label("Tipo")); f.addView(type);
        EditText descr = input("Cosa hai mangiato", existing != null ? existing.descr : "", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        f.addView(label("Descrizione")); f.addView(descr);
        EditText kcal = input("Calorie (kcal)", existing != null && existing.kcal > 0 ? "" + existing.kcal : "", InputType.TYPE_CLASS_NUMBER);
        f.addView(label("Calorie (kcal)")); f.addView(kcal);
        EditText protein = numInput("Proteine in grammi", existing != null && existing.protein > 0 ? String.valueOf(existing.protein).replace('.', ',') : "");
        f.addView(label("Proteine (g) — importanti durante la dieta")); f.addView(protein);
        EditText carbs = numInput("Carboidrati in grammi (facoltativo)", existing != null && existing.carbs > 0 ? String.valueOf(existing.carbs).replace('.', ',') : "");
        f.addView(label("Carboidrati (g)")); f.addView(carbs);
        EditText fat = numInput("Grassi in grammi (facoltativo)", existing != null && existing.fat > 0 ? String.valueOf(existing.fat).replace('.', ',') : "");
        f.addView(label("Grassi (g)")); f.addView(fat);
        int[] satiety = {existing != null ? existing.satiety : 3};
        f.addView(sliderField("Sazietà", satiety[0], 5, satiety));
        int[] nausea = {existing != null ? existing.nausea : 0};
        f.addView(sliderField("Nausea dopo il pasto", nausea[0], 5, nausea));
        EditText note = input("Nota (facoltativa)", existing != null ? existing.note : "", InputType.TYPE_CLASS_TEXT);
        f.addView(label("Nota")); f.addView(note);
        dialogForm(existing != null ? "Modifica pasto" : "Nuovo pasto", f, () -> {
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

    // ---------- ALTRO ----------
    void screenAltro() {
        content.addView(header("Altro", "Benessere, acqua, consigli e impostazioni"));
        List<View> menu = new ArrayList<>();
        menu.add(menuItem("🩺", VIOLET, "Sintomi e benessere", "Nausea, energia, umore e altro", "sintomi"));
        menu.add(menuItem("💧", ACCENT2, "Acqua", "Idratazione e obiettivo giornaliero", "acqua"));
        menu.add(menuItem("🤖", VIOLET, "Consigli IA", "Chiedi a Muse dai tuoi dati", "ia"));
        menu.add(menuItem("⚙️", MUTED, "Impostazioni", "Profilo, backup e aggiornamenti", "impostazioni"));
        addGrid(menu, 2);
        LinearLayout c = card();
        c.addView(heading("Informazioni"));
        c.addView(body("Percorso Peso v" + BuildConfig.VERSION_NAME + " — diario personale, dati solo sul telefono."));
        c.addView(caption("Questa app non sostituisce il parere del medico. Per dose, sintomi importanti o dubbi sulla terapia, rivolgiti al tuo medico."));
        content.addView(c);
    }
    LinearLayout menuItem(String emoji, int color, String title, String sub, String tab) {
        LinearLayout c = card();
        LinearLayout r = listHeader(emoji, color, title, sub, "›");
        c.addView(r);
        c.setOnClickListener(v -> showTab(tab));
        return c;
    }

    // ---------- SINTOMI ----------
    void screenSintomi() {
        content.addView(header("Sintomi e benessere", "Una riga al giorno per capire come stai"));
        content.addView(primaryBtn("+ Registra oggi", v -> symptomForm(null)));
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
            LinearLayout r = row();
            r.addView(secondaryBtn("Modifica", v -> symptomForm(s)), new LinearLayout.LayoutParams(0, -2, 1f));
            r.addView(secondaryBtn("Elimina", v -> confirmDelete("questa registrazione", () -> { db.deleteSymptom(s.id); showTab("sintomi"); })), new LinearLayout.LayoutParams(0, -2, 1f));
            item.addView(r);
            symItems.add(item);
        }
        addGrid(symItems, 2);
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
        content.addView(header("Acqua", "Idratazione di oggi"));
        String today = Util.today();
        int total = db.waterOn(today);
        double goal = prefDouble("waterGoal", 2000);
        LinearLayout c = gradientCard(ACCENT2, TEAL);
        c.addView(whiteLabel("💧 Oggi"));
        TextView bt = new TextView(this); bt.setText(total + " ml"); bt.setTextSize(46);
        bt.setTypeface(Typeface.DEFAULT_BOLD); bt.setTextColor(Color.WHITE);
        bt.setPadding(0, dp(4), 0, dp(2)); c.addView(bt);
        c.addView(progressTrack((int) Math.min(100, goal > 0 ? total * 100 / goal : 0), Color.WHITE, Color.argb(80, 255, 255, 255)));
        c.addView(whiteBody("Obiettivo: " + (int) goal + " ml" + (total >= goal ? " — raggiunto! 🎉" : " (mancano " + (int) (goal - total) + " ml)")));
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
        rightCol.addView(secondaryBtn("Azzera il totale di oggi", v ->
                confirmDelete("il totale acqua di oggi", () -> { db.resetWater(today); showTab("acqua"); })));
        LinearLayout hist = card();
        hist.addView(heading("Ultimi 7 giorni"));
        for (int i = 6; i >= 0; i--) {
            String d = Util.addDays(today, -i);
            hist.addView(listHeader("💧", ACCENT2, Util.fmtDate(d), "", db.waterOn(d) + " ml"));
        }
        rightCol.addView(hist);
        addTwoCol(leftCol, rightCol, 1.15f);
    }

    // ---------- CONSIGLI IA ----------
    void screenIA() {
        content.addView(header("Consigli IA", "Consigli su misura dai tuoi dati"));
        LinearLayout intro = card();
        intro.addView(heading("🤖 Chiedi a Muse")); intro.addView(caption("Consigliato: nessuna chiave API necessaria."));
        intro.addView(caption("L'app prepara un riepilogo dei tuoi dati: lo controlli, lo modifichi se vuoi, poi lo copi o lo condividi nella chat con Muse e ricevi consigli personalizzati. Muse in chat è separato da questa app: l'app non può incorporare direttamente quella conversazione."));
        intro.addView(caption("⚠️ Condividendo il riepilogo invierai dati sulla tua salute al servizio che scegli. Controlla l'anteprima prima di inviare."));
        content.addView(intro);

        LinearLayout toggle = row();
        Button b7 = aiDays == 7 ? primaryBtn("Ultimi 7 giorni", null) : secondaryBtn("Ultimi 7 giorni", null);
        Button b30 = aiDays == 30 ? primaryBtn("Ultimi 30 giorni", null) : secondaryBtn("Ultimi 30 giorni", null);
        b7.setOnClickListener(v -> { aiDays = 7; showTab("ia"); });
        b30.setOnClickListener(v -> { aiDays = 30; showTab("ia"); });
        toggle.addView(b7, new LinearLayout.LayoutParams(0, -2, 1f));
        toggle.addView(b30, new LinearLayout.LayoutParams(0, -2, 1f));
        content.addView(toggle);

        EditText question = input("La tua domanda (es. Come posso aumentare le proteine senza nausea?)", "",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        content.addView(label("Domanda per Muse")); content.addView(question);

        EditText preview = input("Anteprima del messaggio", buildSummary(aiDays, ""),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        preview.setMinLines(10); preview.setGravity(Gravity.TOP);
        content.addView(label("Anteprima modificabile")); content.addView(preview);

        content.addView(secondaryBtn("🔄 Rigenera anteprima con la domanda", v ->
                preview.setText(buildSummary(aiDays, question.getText().toString().trim()))));
        LinearLayout r = row();
        r.addView(primaryBtn("📋 Copia", v -> {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("Percorso Peso", preview.getText().toString()));
            toast("Copiato: incollalo nella chat con Muse.");
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        r.addView(primaryBtn("↗️ Condividi", v -> {
            Intent i = new Intent(Intent.ACTION_SEND);
            i.setType("text/plain");
            i.putExtra(Intent.EXTRA_TEXT, preview.getText().toString());
            startActivity(Intent.createChooser(i, "Invia il riepilogo a…"));
        }), new LinearLayout.LayoutParams(0, -2, 1f));
        content.addView(r);

        // ---- modalità API opzionale ----
        LinearLayout api = card();
        api.addView(heading("IA integrata via API (opzionale)"));
        api.addView(caption("Se hai una chiave di un servizio compatibile OpenAI, l'app può chiedere il consiglio direttamente. La chiave resta solo sul telefono e le chiamate possono avere un costo secondo il tuo piano. Nessuna chiave è inclusa nell'app."));
        EditText endpoint = input("Endpoint (es. https://api.openai.com/v1)", prefs.getString("aiEndpoint", "https://api.openai.com/v1"), InputType.TYPE_TEXT_VARIATION_URI);
        api.addView(label("Endpoint base URL")); api.addView(endpoint);
        EditText model = input("Modello (es. gpt-4o-mini)", prefs.getString("aiModel", ""), InputType.TYPE_CLASS_TEXT);
        api.addView(label("Modello")); api.addView(model);
        EditText key = input("Chiave API", SecureStore.get(prefs, "aiKey"), InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        api.addView(label("Chiave API (salvata solo sul telefono)")); api.addView(key);
        TextView answer = body("");
        api.addView(secondaryBtn("Salva impostazioni IA", v -> {
            String ep = endpoint.getText().toString().trim();
            if (!ep.isEmpty() && !isHttps(ep)) { toast("L'endpoint deve iniziare con https:// (la chiave e i dati viaggerebbero in chiaro)."); return; }
            prefs.edit().putString("aiEndpoint", ep)
                    .putString("aiModel", model.getText().toString().trim()).apply();
            SecureStore.put(prefs, "aiKey", key.getText().toString().trim());
            toast("Impostazioni IA salvate sul telefono (chiave cifrata).");
        }));
        api.addView(primaryBtn("Chiedi consiglio in app", v -> {
            String ep = endpoint.getText().toString().trim();
            String md = model.getText().toString().trim();
            String k = key.getText().toString().trim();
            if (ep.isEmpty() || md.isEmpty() || k.isEmpty()) { toast("Compila endpoint, modello e chiave API."); return; }
            if (!isHttps(ep)) { toast("L'endpoint deve iniziare con https:// (la chiave e i dati viaggerebbero in chiaro)."); return; }
            prefs.edit().putString("aiEndpoint", ep).putString("aiModel", md).apply();
            SecureStore.put(prefs, "aiKey", k);
            answer.setText("Sto chiedendo il consiglio…");
            askAiApi(ep, md, k, preview.getText().toString(), answer);
        }));
        api.addView(answer);
        content.addView(api);
    }

    static boolean isHttps(String url) {
        return url != null && url.trim().toLowerCase(Locale.ROOT).startsWith("https://");
    }

    void askAiApi(String endpoint, String model, String key, String userText, TextView answer) {
        if (!isHttps(endpoint)) { answer.setText("Endpoint non sicuro: usa un indirizzo https://."); return; }
        new Thread(() -> {
            try {
                String base = endpoint.endsWith("/") ? endpoint.substring(0, endpoint.length() - 1) : endpoint;
                HttpURLConnection c = (HttpURLConnection) new URL(base + "/chat/completions").openConnection();
                c.setInstanceFollowRedirects(false); // niente redirect: la chiave non deve finire altrove
                c.setRequestMethod("POST");
                c.setRequestProperty("Content-Type", "application/json");
                c.setRequestProperty("Authorization", "Bearer " + key);
                c.setConnectTimeout(20000); c.setReadTimeout(60000);
                c.setDoOutput(true);
                JSONObject payload = new JSONObject();
                payload.put("model", model);
                JSONArray msgs = new JSONArray();
                msgs.put(new JSONObject().put("role", "system").put("content",
                        "Sei un assistente che dà consigli generali e pratici su alimentazione e abitudini a una persona a dieta che segue una terapia settimanale prescritta dal medico. Rispondi in italiano, in modo concreto e breve. Non fare diagnosi, non consigliare di modificare dose o farmaco, non sostituirti al medico: per sintomi importanti, effetti collaterali o dubbi sulla dose rimanda sempre al medico. Se i dati mostrano qualcosa di preoccupante, consiglia di parlarne con il medico."));
                msgs.put(new JSONObject().put("role", "user").put("content", userText));
                payload.put("messages", msgs);
                try (OutputStream os = c.getOutputStream()) { os.write(payload.toString().getBytes(StandardCharsets.UTF_8)); }
                int code = c.getResponseCode();
                InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
                String body = in != null ? UpdateChecker.readAll(in) : "";
                if (code < 200 || code >= 300) {
                    runOnUiThread(() -> answer.setText("Errore dal servizio IA (codice " + code + "). Controlla chiave, modello ed endpoint, oppure riprova più tardi."));
                    return;
                }
                JSONObject resp = new JSONObject(body);
                String text = resp.getJSONArray("choices").getJSONObject(0).getJSONObject("message").optString("content", "");
                runOnUiThread(() -> answer.setText(text.isEmpty() ? "Il servizio non ha restituito una risposta." : text));
            } catch (Exception e) {
                runOnUiThread(() -> answer.setText("Richiesta non riuscita: verifica connessione, endpoint e chiave, poi riprova."));
            }
        }).start();
    }

    /** Riepilogo strutturato degli ultimi N giorni, pronto da inviare a Muse. */
    String buildSummary(int days, String question) {
        String today = Util.today();
        String from = Util.addDays(today, -(days - 1));
        StringBuilder sb = new StringBuilder();
        sb.append("Ciao Muse, sto seguendo una dieta e una terapia settimanale con Wegovy prescritta dal medico. ");
        sb.append("Ecco il riepilogo degli ultimi ").append(days).append(" giorni (").append(Util.fmtDate(from)).append(" – ").append(Util.fmtDate(today)).append(") dalla mia app Percorso Peso.\n\n");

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
    void screenImpostazioni() {
        content.addView(header("Impostazioni", "Profilo, promemoria, backup e aggiornamenti"));

        LinearLayout c = card();
        c.addView(heading("Profilo e obiettivi"));
        EditText height = numInput("Altezza in cm (es. 175)", prefs.getString("heightCm", ""));
        c.addView(label("Altezza (cm) — per l'IMC")); c.addView(height);
        EditText target = numInput("Peso obiettivo in kg", prefs.getString("targetKg", ""));
        c.addView(label("Peso obiettivo (kg)")); c.addView(target);
        EditText kcalGoal = input("Obiettivo calorie giornaliere", prefs.getString("kcalGoal", ""), InputType.TYPE_CLASS_NUMBER);
        c.addView(label("Obiettivo kcal/giorno")); c.addView(kcalGoal);
        EditText protGoal = input("Obiettivo proteine giornaliere (g)", prefs.getString("proteinGoal", ""), InputType.TYPE_CLASS_NUMBER);
        c.addView(label("Obiettivo proteine (g/giorno)")); c.addView(protGoal);
        EditText waterGoal = input("Obiettivo acqua giornaliera (ml)", prefs.getString("waterGoal", "2000"), InputType.TYPE_CLASS_NUMBER);
        c.addView(label("Obiettivo acqua (ml/giorno)")); c.addView(waterGoal);
        c.addView(primaryBtn("Salva profilo e obiettivi", v -> {
            prefs.edit().putString("heightCm", height.getText().toString().trim())
                    .putString("targetKg", target.getText().toString().trim())
                    .putString("kcalGoal", kcalGoal.getText().toString().trim())
                    .putString("proteinGoal", protGoal.getText().toString().trim())
                    .putString("waterGoal", waterGoal.getText().toString().trim()).apply();
            toast("Impostazioni salvate.");
        }));
        List<View> settingCards = new ArrayList<>();
        settingCards.add(c);

        LinearLayout rem = card();
        rem.addView(heading("Promemoria iniezione"));
        Switch sw = new Switch(this);
        sw.setText("Promemoria settimanale attivo");
        sw.setTextColor(TEXT); sw.setTextSize(17); sw.setMinHeight(dp(52));
        sw.setChecked(prefs.getBoolean("reminderOn", true));
        rem.addView(sw);
        int curWd = prefs.getInt("injWeekday", Calendar.MONDAY);
        String curWdName = WEEKDAYS[0];
        for (int i = 0; i < 7; i++) if (WEEKDAY_CAL[i] == curWd) curWdName = WEEKDAYS[i];
        Spinner weekday = spinner(WEEKDAYS, curWdName);
        rem.addView(label("Giorno dell'iniezione")); rem.addView(weekday);
        String[] time = {String.format(Locale.ROOT, "%02d:%02d", prefs.getInt("injHour", 9), prefs.getInt("injMinute", 0))};
        Button timeBtn = secondaryBtn("🕘 Ora: " + time[0], null);
        timeBtn.setOnClickListener(v -> pickTime(time[0], t -> { time[0] = t; timeBtn.setText("🕘 Ora: " + t); }));
        rem.addView(label("Ora del promemoria")); rem.addView(timeBtn);
        rem.addView(primaryBtn("Salva promemoria", v -> {
            String[] p = time[0].split(":");
            prefs.edit().putBoolean("reminderOn", sw.isChecked())
                    .putInt("injWeekday", WEEKDAY_CAL[weekday.getSelectedItemPosition()])
                    .putInt("injHour", Integer.parseInt(p[0])).putInt("injMinute", Integer.parseInt(p[1])).apply();
            if (sw.isChecked()) { requestNotificationPermission(); ReminderReceiver.schedule(this); }
            else ReminderReceiver.cancel(this);
            toast("Promemoria salvato.");
        }));
        settingCards.add(rem);

        LinearLayout gh = card();
        gh.addView(heading("Aggiornamenti da GitHub"));
        gh.addView(caption("Repository pubblico dove pubblichi le release (tag vX.Y.Z con APK allegato). Lascia vuoto per disattivare il controllo automatico."));
        EditText owner = input("Proprietario GitHub (es. antafini)", prefs.getString("ghOwner", "antafini"), InputType.TYPE_CLASS_TEXT);
        gh.addView(label("Proprietario (owner)")); gh.addView(owner);
        EditText repo = input("Repository (es. percorso-peso)", prefs.getString("ghRepo", "percorso-peso"), InputType.TYPE_CLASS_TEXT);
        gh.addView(label("Repository")); gh.addView(repo);
        gh.addView(primaryBtn("Salva e controlla aggiornamenti", v -> {
            prefs.edit().putString("ghOwner", owner.getText().toString().trim())
                    .putString("ghRepo", repo.getText().toString().trim()).apply();
            new UpdateChecker(this).check(true);
        }));
        gh.addView(secondaryBtn("Controlla aggiornamenti ora", v -> new UpdateChecker(this).check(true)));
        settingCards.add(gh);

        LinearLayout backup = card();
        backup.addView(heading("Backup dei dati"));
        backup.addView(caption("I dati sono solo su questo telefono: esporta un backup JSON ogni tanto e conservalo al sicuro."));
        backup.addView(secondaryBtn("⬇️ Esporta backup JSON", v -> createDoc("percorso-peso-backup.json", "application/json", REQ_EXPORT)));
        backup.addView(secondaryBtn("⬇️ Esporta CSV (peso, iniezioni, pasti)", v -> createDoc("percorso-peso.csv", "text/csv", REQ_CSV)));
        backup.addView(secondaryBtn("⬆️ Importa backup JSON (sostituisce i dati)", v -> new AlertDialog.Builder(this)
                .setTitle("Importare un backup?")
                .setMessage("I dati attuali verranno sostituiti da quelli del file. Prima dell'import l'app salva automaticamente una copia dei dati attuali (ultime 5 copie, dentro l'app).")
                .setPositiveButton("Scegli file", (d, w) -> {
                    Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
                    i.addCategory(Intent.CATEGORY_OPENABLE);
                    i.setType("*/*");
                    startActivityForResult(i, REQ_IMPORT);
                })
                .setNegativeButton("Annulla", null)
                .show()));
        backup.addView(secondaryBtn("↩️ Ripristina i dati prima dell'ultimo import", v -> restoreLastSafetyBackup()));
        settingCards.add(backup);

        LinearLayout about = card();
        about.addView(heading("Informazioni"));
        about.addView(caption("Percorso Peso — versione " + BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")"));
        about.addView(caption("Diario personale locale: nessun account, nessun cloud, nessun tracciamento. La connessione serve solo per il controllo aggiornamenti GitHub e, se la configuri tu, per l'IA via API."));
        about.addView(caption("⚕️ Questa app è un diario personale e non sostituisce il parere del medico. Dose e terapia vanno seguite secondo le indicazioni del tuo medico; per sintomi importanti o dubbi, contattalo."));
        settingCards.add(about);
        addGrid(settingCards, 2);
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
        if (result != RESULT_OK || data == null || data.getData() == null) return;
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
