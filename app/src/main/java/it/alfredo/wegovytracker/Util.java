package it.alfredo.wegovytracker;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.Locale;

/**
 * Utility pure (testabili su JVM): date, numeri, confronto versioni.
 * Le date usano java.time (DateTimeFormatter è immutabile e thread-safe,
 * a differenza di SimpleDateFormat condiviso tra UI e thread in background).
 */
public final class Util {
    private Util() {}

    public static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.ITALY).withResolverStyle(ResolverStyle.STRICT);
    public static final DateTimeFormatter DATETIME = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm", Locale.ITALY).withResolverStyle(ResolverStyle.STRICT);
    public static final DateTimeFormatter DATE_IT = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ITALY);
    public static final DateTimeFormatter DATETIME_IT = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ITALY);

    public static String today() { return LocalDate.now().format(DATE); }
    public static String nowDateTime() { return LocalDateTime.now().format(DATETIME); }

    /** Data ISO (yyyy-MM-dd, eventuale ora ignorata) oppure null se non valida. */
    public static LocalDate localDate(String s) {
        if (s == null) return null;
        String t = s.trim();
        if (t.length() < 10) return null;
        try { return LocalDate.parse(t.substring(0, 10), DATE); }
        catch (DateTimeParseException e) { return null; }
    }
    /** Data-ora ISO (yyyy-MM-dd HH:mm) oppure null se non valida. */
    public static LocalDateTime localDateTime(String s) {
        if (s == null) return null;
        try { return LocalDateTime.parse(s.trim(), DATETIME); }
        catch (DateTimeParseException e) { return null; }
    }
    public static boolean isValidDate(String s) {
        return s != null && s.trim().length() == 10 && localDate(s) != null;
    }
    public static boolean isValidDateTime(String s) { return localDateTime(s) != null; }

    /** Per la UI (grafico, date picker): se la data non è valida usa oggi, senza bloccare la schermata. */
    public static Date parseDate(String s) {
        LocalDate d = localDate(s);
        if (d == null) d = LocalDate.now();
        return Date.from(d.atStartOfDay(ZoneId.systemDefault()).toInstant());
    }
    public static String fmtDate(String iso) {
        LocalDate d = localDate(iso);
        return d == null ? String.valueOf(iso) : d.format(DATE_IT);
    }
    public static String fmtDateTime(String iso) {
        LocalDateTime dt = localDateTime(iso);
        if (dt != null) return dt.format(DATETIME_IT);
        return fmtDate(iso);
    }

    public static String addDays(String isoDate, int days) {
        LocalDate d = localDate(isoDate);
        if (d == null) d = LocalDate.now();
        return d.plusDays(days).format(DATE);
    }

    /** Giorni interi da aIso a bIso (b - a), solo parte data. Corretto anche col cambio d'ora. */
    public static long daysBetween(String aIso, String bIso) {
        LocalDate a = localDate(aIso), b = localDate(bIso);
        if (a == null || b == null) return 0;
        return ChronoUnit.DAYS.between(a, b);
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
