package it.alfredo.wegovytracker;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Dati letti da Connessione Salute (orologio, Samsung Health): restano in memoria,
 * non vengono salvati nel database né nei backup. Chiavi delle mappe: giorno ISO.
 */
class HealthData {
    static final int DAYS = 30;

    /** Media, minimo e massimo del battito nel giorno. */
    static final class Beat {
        long avg, min, max;
        Beat(long avg, long min, long max) { this.avg = avg; this.min = min; this.max = max; }
    }
    /** Una notte o un pisolino: millisecondi di inizio e fine, minuti svegli in mezzo. */
    static final class Sleep {
        final long start, end; final int awakeMin;
        Sleep(long start, long end, int awakeMin) { this.start = start; this.end = end; this.awakeMin = awakeMin; }
    }

    long loadedAt;
    /** Nomi dei dati che non si è riusciti a leggere (permesso dato ma lettura fallita). */
    final List<String> errors = new ArrayList<>();
    final Map<String, Beat> beats = new TreeMap<>();
    final Map<String, Double> resting = new TreeMap<>();
    Map<String, Double> sleepMin = new TreeMap<>();

    // schermata Corpo
    final List<String> bodyErrors = new ArrayList<>();
    final List<Db.Body> bodies = new ArrayList<>();
    /** Massa magra per giorno, prima di unirla alle misure. */
    final Map<String, Double> lean = new TreeMap<>();

    /** Unisce a ogni misura del grasso la massa magra dello stesso giorno. */
    void joinBody() {
        for (Db.Body b : bodies) {
            String day = b.datetime.substring(0, 10);
            Double l = lean.remove(day);
            if (l != null) b.lean = l;
        }
        for (Map.Entry<String, Double> e : lean.entrySet()) { // massa magra senza il grasso
            Db.Body b = new Db.Body();
            b.datetime = e.getKey() + " 12:00"; b.lean = e.getValue(); b.fromWatch = true;
            bodies.add(b);
        }
        lean.clear();
    }

    boolean isEmpty() {
        return beats.isEmpty() && resting.isEmpty() && sleepMin.isEmpty();
    }
    Map<String, Double> beatAverages() {
        Map<String, Double> m = new TreeMap<>();
        for (Map.Entry<String, Beat> e : beats.entrySet()) m.put(e.getKey(), (double) e.getValue().avg);
        return m;
    }

    /**
     * Minuti dormiti per giorno del risveglio, senza le fasi da svegli. Se due app
     * scrivono la stessa notte, tra le sessioni sovrapposte conta solo la più lunga.
     */
    static Map<String, Double> sleepByDay(List<Sleep> in, ZoneId zone) {
        List<Sleep> all = new ArrayList<>(in), kept = new ArrayList<>();
        all.sort((a, b) -> Long.compare(b.end - b.start, a.end - a.start));
        for (Sleep s : all) {
            boolean dup = false;
            for (Sleep k : kept) if (s.start < k.end && k.start < s.end) { dup = true; break; }
            if (!dup) kept.add(s);
        }
        Map<String, Double> out = new TreeMap<>();
        for (Sleep s : kept) {
            double min = Math.max(0, (s.end - s.start) / 60000.0 - s.awakeMin);
            out.merge(Instant.ofEpochMilli(s.end).atZone(zone).toLocalDate().toString(), min, Double::sum);
        }
        return out;
    }

    /** Media dei giorni con un dato tra from e to (compresi); -1 se non ce ne sono. */
    static double average(Map<String, Double> days, String from, String to) {
        double sum = 0; int n = 0;
        for (Map.Entry<String, Double> e : days.entrySet())
            if (e.getKey().compareTo(from) >= 0 && e.getKey().compareTo(to) <= 0) { sum += e.getValue(); n++; }
        return n == 0 ? -1 : sum / n;
    }

    /** Ultimi n giorni fino a today, 0 dove manca il dato. */
    static float[] lastDays(Map<String, Double> days, String today, int n, double divideBy) {
        float[] v = new float[n];
        LocalDate t = LocalDate.parse(today);
        for (int i = 0; i < n; i++) {
            Double x = days.get(t.minusDays(n - 1 - i).toString());
            v[i] = x == null ? 0 : (float) (x / divideBy);
        }
        return v;
    }

    /** "7 h 25 min" */
    static String duration(double minutes) {
        long m = Math.round(minutes);
        return m / 60 + " h" + (m % 60 > 0 ? " " + m % 60 + " min" : "");
    }
}
