package it.alfredo.wegovytracker;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** Utility pure (testabili su JVM): date, numeri, confronto versioni. */
public final class Util {
    private Util() {}

    public static final SimpleDateFormat DATE = new SimpleDateFormat("yyyy-MM-dd", Locale.ITALY);
    public static final SimpleDateFormat DATETIME = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ITALY);
    public static final SimpleDateFormat DATE_IT = new SimpleDateFormat("EEE d MMM yyyy", Locale.ITALY);
    public static final SimpleDateFormat DATETIME_IT = new SimpleDateFormat("EEE d MMM, HH:mm", Locale.ITALY);

    public static String today() { return DATE.format(new Date()); }
    public static String nowDateTime() { return DATETIME.format(new Date()); }

    public static Date parseDate(String s) {
        try { return DATE.parse(s); } catch (Exception e) { return new Date(); }
    }
    public static Date parseDateTime(String s) {
        try { return DATETIME.parse(s); } catch (Exception e) { return parseDate(s); }
    }
    public static String fmtDate(String iso) { return DATE_IT.format(parseDate(iso)); }
    public static String fmtDateTime(String iso) { return DATETIME_IT.format(parseDateTime(iso)); }

    public static String addDays(String isoDate, int days) {
        Calendar c = Calendar.getInstance();
        c.setTime(parseDate(isoDate));
        c.add(Calendar.DAY_OF_YEAR, days);
        return DATE.format(c.getTime());
    }

    /** Giorni interi da aIso a bIso (b - a), solo parte data. */
    public static long daysBetween(String aIso, String bIso) {
        long a = parseDate(aIso.substring(0, 10)).getTime();
        long b = parseDate(bIso.substring(0, 10)).getTime();
        return Math.round((b - a) / 86400000.0);
    }

    public static double parseDouble(String s, double def) {
        if (s == null) return def;
        try { return Double.parseDouble(s.trim().replace(',', '.')); }
        catch (Exception e) { return def; }
    }
    public static int parseInt(String s, int def) {
        if (s == null) return def;
        try { return Integer.parseInt(s.trim()); }
        catch (Exception e) { return (int) Math.round(parseDouble(s, def)); }
    }

    public static String fmt1(double v) { return String.format(Locale.ITALY, "%.1f", v); }
    public static String fmtSigned1(double v) { return String.format(Locale.ITALY, "%+.1f", v); }
    public static String fmtDose(double v) {
        if (v == Math.floor(v)) return String.format(Locale.ITALY, "%.0f", v);
        return String.format(Locale.ITALY, "%s", String.valueOf(v).replace('.', ','));
    }

    /** Confronta versioni tipo v1.2.3 / 1.2. Ritorna >0 se a>b, <0 se a<b, 0 se uguali. */
    public static int compareVersions(String a, String b) {
        int[] va = versionParts(a), vb = versionParts(b);
        for (int i = 0; i < 3; i++) {
            if (va[i] != vb[i]) return Integer.compare(va[i], vb[i]);
        }
        return 0;
    }
    private static int[] versionParts(String v) {
        int[] out = {0, 0, 0};
        if (v == null) return out;
        String s = v.trim().toLowerCase(Locale.ROOT);
        if (s.startsWith("v")) s = s.substring(1);
        int dash = s.indexOf('-'); if (dash >= 0) s = s.substring(0, dash);
        String[] parts = s.split("\\.");
        for (int i = 0; i < Math.min(3, parts.length); i++) {
            try { out[i] = Integer.parseInt(parts[i].replaceAll("[^0-9]", "")); }
            catch (Exception e) { out[i] = 0; }
        }
        return out;
    }
}
