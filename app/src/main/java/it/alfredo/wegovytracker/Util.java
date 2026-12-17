package it.alfredo.wegovytracker;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import java.util.List;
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
    public static final DateTimeFormatter DATE_SHORT = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ITALY);
    /** Data breve per spazi stretti (es. "ven 18 dic"). */
    public static String fmtDateShort(String iso) {
        LocalDate d = localDate(iso);
        return d == null ? String.valueOf(iso) : d.format(DATE_SHORT);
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

    // ---------- tendenza e previsione ----------

    /** Risultato dell'analisi della tendenza del peso. */
    public static final class Trend {
        public static final int NO_TARGET = 0, FORECAST = 1, NOT_LOSING = 2, TOO_FAR = 3, REACHED = 4;
        /** Variazione stimata in kg a settimana (negativa = in calo). */
        public double kgPerWeek;
        /** Peso "di tendenza" all'ultima pesata (meno sensibile agli sbalzi del singolo giorno). */
        public double trendKg;
        /** Data stimata (yyyy-MM-dd) in cui si raggiunge l'obiettivo, se status == FORECAST. */
        public String targetDate;
        public int status;
        public int points;
        public int spanDays;
    }

    /**
     * Regressione lineare sulle pesate degli ultimi windowDays giorni (rispetto all'ultima pesata).
     * Servono almeno 3 pesate distribuite su almeno 7 giorni, altrimenti ritorna null.
     * Le liste devono essere ordinate per data crescente.
     */
    public static Trend trend(java.util.List<String> dates, java.util.List<Double> kgs, int windowDays, Double targetKg) {
        if (dates == null || kgs == null || dates.size() != kgs.size() || dates.isEmpty()) return null;
        String lastDate = dates.get(dates.size() - 1);
        java.util.List<double[]> pts = new java.util.ArrayList<>();
        for (int i = 0; i < dates.size(); i++) {
            if (localDate(dates.get(i)) == null) continue;
            long x = daysBetween(lastDate, dates.get(i)); // <= 0
            if (x > -windowDays) pts.add(new double[]{x, kgs.get(i)});
        }
        if (pts.size() < 3) return null;
        double minX = 0;
        for (double[] p : pts) minX = Math.min(minX, p[0]);
        if (-minX < 7) return null;
        double n = pts.size(), sx = 0, sy = 0, sxx = 0, sxy = 0;
        for (double[] p : pts) { sx += p[0]; sy += p[1]; sxx += p[0] * p[0]; sxy += p[0] * p[1]; }
        double den = n * sxx - sx * sx;
        if (den == 0) return null;
        double b = (n * sxy - sx * sy) / den;     // kg al giorno
        double a = (sy - b * sx) / n;              // peso di tendenza all'ultima data (x = 0)
        Trend t = new Trend();
        t.kgPerWeek = b * 7; t.trendKg = a; t.points = pts.size(); t.spanDays = (int) -minX;
        if (targetKg == null || targetKg <= 0) { t.status = Trend.NO_TARGET; return t; }
        if (a <= targetKg) { t.status = Trend.REACHED; return t; }
        if (b >= -0.01 / 7) { t.status = Trend.NOT_LOSING; return t; } // meno di 10 g a settimana
        double days = (a - targetKg) / -b;
        if (days > 730) { t.status = Trend.TOO_FAR; return t; }
        t.status = Trend.FORECAST;
        t.targetDate = addDays(lastDate, (int) Math.ceil(days - 1e-6));
        return t;
    }

    /** Media mobile: per ogni pesata, media delle pesate nei windowDays giorni fino a quella data inclusa. */
    public static double[] movingAverage(java.util.List<String> dates, java.util.List<Double> kgs, int windowDays) {
        double[] out = new double[dates.size()];
        for (int i = 0; i < dates.size(); i++) {
            double sum = 0; int n = 0;
            for (int j = i; j >= 0; j--) {
                if (daysBetween(dates.get(j), dates.get(i)) >= windowDays) break;
                sum += kgs.get(j); n++;
            }
            out[i] = n > 0 ? sum / n : kgs.get(i);
        }
        return out;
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

    /** Media di un valore (es. nausea 0-5) per giorno dopo l'iniezione: indice 0 = giorno dell'iniezione ... 6 = sesto giorno dopo. */
    public static final class ByInjectionDay {
        public final double[] avg = new double[7];
        public final int[] count = new int[7];
        public int total;
        /** Giorno con la media più alta (-1 se nessun dato). */
        public int peakDay() {
            int best = -1;
            for (int i = 0; i < 7; i++) if (count[i] > 0 && (best < 0 || avg[i] > avg[best])) best = i;
            return best;
        }
    }

    /**
     * Raggruppa i valori per giorni trascorsi dall'ultima iniezione precedente (o dello stesso giorno).
     * Le registrazioni senza iniezione precedente o a 7+ giorni di distanza vengono ignorate.
     */
    public static ByInjectionDay byInjectionDay(List<String> injectionDates, List<String> dates, List<Integer> values) {
        ByInjectionDay out = new ByInjectionDay();
        java.util.TreeSet<LocalDate> inj = new java.util.TreeSet<>();
        for (String d : injectionDates) { LocalDate ld = localDate(d.length() >= 10 ? d.substring(0, 10) : d); if (ld != null) inj.add(ld); }
        double[] sum = new double[7];
        for (int i = 0; i < dates.size(); i++) {
            LocalDate d = localDate(dates.get(i));
            if (d == null) continue;
            LocalDate last = inj.floor(d);
            if (last == null) continue;
            long k = java.time.temporal.ChronoUnit.DAYS.between(last, d);
            if (k < 0 || k > 6) continue;
            sum[(int) k] += values.get(i); out.count[(int) k]++; out.total++;
        }
        for (int k = 0; k < 7; k++) out.avg[k] = out.count[k] > 0 ? sum[k] / out.count[k] : 0;
        return out;
    }

    /** Somme giornaliere degli ultimi n giorni fino a "today" incluso (indice n-1 = oggi). */
    public static double[] dailySums(String today, int n, List<String> dateTimes, List<Double> values) {
        double[] out = new double[n];
        LocalDate t = localDate(today);
        if (t == null) return out;
        for (int i = 0; i < dateTimes.size(); i++) {
            String dt = dateTimes.get(i);
            LocalDate d = localDate(dt.length() >= 10 ? dt.substring(0, 10) : dt);
            if (d == null) continue;
            long back = java.time.temporal.ChronoUnit.DAYS.between(d, t);
            if (back >= 0 && back < n) out[(int) (n - 1 - back)] += values.get(i);
        }
        return out;
    }
}
