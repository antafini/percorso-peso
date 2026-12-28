package it.alfredo.wegovytracker;

import android.annotation.TargetApi;
import android.content.Context;
import android.content.pm.PackageManager;
import android.health.connect.AggregateRecordsGroupedByPeriodResponse;
import android.health.connect.AggregateRecordsRequest;
import android.health.connect.HealthConnectException;
import android.health.connect.HealthConnectManager;
import android.health.connect.LocalTimeRangeFilter;
import android.health.connect.ReadRecordsRequestUsingFilters;
import android.health.connect.ReadRecordsResponse;
import android.health.connect.TimeInstantRangeFilter;
import android.health.connect.datatypes.AggregationType;
import android.health.connect.datatypes.BodyFatRecord;
import android.health.connect.datatypes.HeartRateRecord;
import android.health.connect.datatypes.LeanBodyMassRecord;
import android.health.connect.datatypes.Record;
import android.health.connect.datatypes.RestingHeartRateRecord;
import android.health.connect.datatypes.SleepSessionRecord;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.OutcomeReceiver;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Legge (soltanto) da Connessione Salute, che da Android 14 fa parte del sistema.
 * Va usata solo se supported(): su Android precedenti le classi non esistono.
 */
class HealthReader {
    static final String P = "android.permission.health.";
    static final String BEAT = P + "READ_HEART_RATE", REST = P + "READ_RESTING_HEART_RATE",
            SLEEP = P + "READ_SLEEP";
    static final String FAT = P + "READ_BODY_FAT", LEAN = P + "READ_LEAN_BODY_MASS";
    static final String[] ALL = {BEAT, REST, SLEEP}, BODY = {FAT, LEAN};
    /** Le misure del corpo sono poche: si legge un anno, così si vede l'andamento della dieta. */
    private static final int BODY_DAYS = 365;

    static boolean supported() { return Build.VERSION.SDK_INT >= 34; }
    static boolean granted(Context c, String perm) {
        return supported() && c.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED;
    }
    static boolean anyGranted(Context c) { return anyGranted(c, ALL); }
    static boolean anyGranted(Context c, String[] perms) {
        for (String p : perms) if (granted(c, p)) return true;
        return false;
    }
    static boolean allGranted(Context c, String[] perms) {
        for (String p : perms) if (!granted(c, p)) return false;
        return true;
    }
    static boolean readable(Context c) { return anyGranted(c, ALL) || anyGranted(c, BODY); }

    /** Legge gli ultimi 30 giorni (un anno per il corpo) di quello che è permesso; done arriva sempre, una volta, sul thread principale. */
    static void load(Context c, Consumer<HealthData> done) {
        if (!readable(c)) { done.accept(new HealthData()); return; }
        new Job(c, done).start();
    }

    @TargetApi(34)
    private static final class Job {
        private final Context c;
        private final Consumer<HealthData> done;
        private final HealthData data = new HealthData();
        private final Handler main = new Handler(Looper.getMainLooper());
        private final List<HealthData.Sleep> sleeps = new ArrayList<>();
        private final LocalDateTime from = LocalDate.now().minusDays(HealthData.DAYS - 1).atStartOfDay();
        private final LocalDateTime to = LocalDateTime.now();
        private HealthConnectManager hc;
        private int pending = 1; // 1 = avvio in corso
        private boolean finished;

        Job(Context c, Consumer<HealthData> done) { this.c = c; this.done = done; }

        void start() {
            hc = c.getSystemService(HealthConnectManager.class);
            if (hc == null) { data.errors.add("Connessione Salute"); data.bodyErrors.addAll(data.errors); finish(); return; }
            main.postDelayed(() -> { if (!finished) { data.errors.add("alcuni dati (tempo scaduto)"); data.bodyErrors.addAll(data.errors); finish(); } }, 10000);
            if (granted(c, BEAT)) run("battito", () -> byDay("battito", b -> b.addAggregationType(HeartRateRecord.BPM_AVG)
                    .addAggregationType(HeartRateRecord.BPM_MIN).addAggregationType(HeartRateRecord.BPM_MAX), (day, r) -> {
                Long a = r.get(HeartRateRecord.BPM_AVG), lo = r.get(HeartRateRecord.BPM_MIN), hi = r.get(HeartRateRecord.BPM_MAX);
                if (a != null && a > 0) data.beats.put(day, new HealthData.Beat(a, lo == null ? a : lo, hi == null ? a : hi));
            }));
            if (granted(c, REST)) run("battito a riposo", () -> byDay("battito a riposo", b -> b.addAggregationType(RestingHeartRateRecord.BPM_AVG),
                    (day, r) -> put(data.resting, day, r.get(RestingHeartRateRecord.BPM_AVG))));
            if (granted(c, SLEEP)) run("sonno", () -> read("sonno", SleepSessionRecord.class, HealthData.DAYS, s -> {
                long awake = 0;
                for (SleepSessionRecord.Stage st : s.getStages()) {
                    int t = st.getType();
                    if (t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE || t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_IN_BED
                            || t == SleepSessionRecord.StageType.STAGE_TYPE_AWAKE_OUT_OF_BED)
                        awake += ChronoUnit.SECONDS.between(st.getStartTime(), st.getEndTime());
                }
                sleeps.add(new HealthData.Sleep(s.getStartTime().toEpochMilli(), s.getEndTime().toEpochMilli(), (int) (awake / 60)));
            }));
            if (granted(c, LEAN)) run("massa magra", () -> read("massa magra", LeanBodyMassRecord.class, BODY_DAYS, m -> {
                double kg = m.getMass().getInGrams() / 1000;
                if (kg > 0) data.lean.put(day(m.getTime()), kg);
            }));
            if (granted(c, FAT)) run("massa grassa", () -> read("massa grassa", BodyFatRecord.class, BODY_DAYS, f -> {
                if (f.getPercentage().getValue() <= 0) return;
                Db.Body b = new Db.Body();
                b.datetime = f.getTime().atZone(ZoneId.systemDefault()).toLocalDateTime().format(Util.DATETIME);
                b.fat = f.getPercentage().getValue(); b.fromWatch = true;
                data.bodies.add(b);
            }));
            step();
        }

        private String day(Instant t) { return t.atZone(ZoneId.systemDefault()).toLocalDate().toString(); }
        private void put(java.util.Map<String, Double> m, String day, Long v) { if (v != null && v > 0) m.put(day, v.doubleValue()); }

        private void run(String what, Runnable r) {
            pending++;
            try { r.run(); } catch (RuntimeException e) { fail(what); }
        }
        private void fail(String what) {
            List<String> l = what.startsWith("massa") ? data.bodyErrors : data.errors;
            if (!l.contains(what)) l.add(what);
            step();
        }
        private void step() { if (--pending == 0) finish(); }
        private void finish() {
            if (finished) return;
            finished = true;
            data.sleepMin = HealthData.sleepByDay(sleeps, ZoneId.systemDefault());
            data.joinBody();
            data.loadedAt = System.currentTimeMillis();
            done.accept(data);
        }

        private interface DayRow { void got(String day, AggregateRecordsGroupedByPeriodResponse<Long> r); }

        private void byDay(String what, Consumer<AggregateRecordsRequest.Builder<Long>> types, DayRow row) {
            AggregateRecordsRequest.Builder<Long> b = new AggregateRecordsRequest.Builder<>(
                    new LocalTimeRangeFilter.Builder().setStartTime(from).setEndTime(to).build());
            types.accept(b);
            hc.aggregateGroupByPeriod(b.build(), Period.ofDays(1), c.getMainExecutor(),
                    new OutcomeReceiver<List<AggregateRecordsGroupedByPeriodResponse<Long>>, HealthConnectException>() {
                        @Override public void onResult(List<AggregateRecordsGroupedByPeriodResponse<Long>> l) {
                            if (finished) return;
                            for (AggregateRecordsGroupedByPeriodResponse<Long> r : l) row.got(r.getStartTime().toLocalDate().toString(), r);
                            step();
                        }
                        @Override public void onError(HealthConnectException e) { if (!finished) fail(what); }
                    });
        }

        private <T extends Record> void read(String what, Class<T> type, int days, Consumer<T> each) { page(what, type, days, each, -1); }

        private <T extends Record> void page(String what, Class<T> type, int days, Consumer<T> each, long token) {
            ReadRecordsRequestUsingFilters.Builder<T> b = new ReadRecordsRequestUsingFilters.Builder<>(type)
                    .setTimeRangeFilter(new TimeInstantRangeFilter.Builder()
                            .setStartTime(LocalDate.now().minusDays(days - 1).atStartOfDay(ZoneId.systemDefault()).toInstant()).setEndTime(Instant.now()).build())
                    .setPageSize(1000);
            if (token >= 0) b.setPageToken(token); else b.setAscending(true);
            hc.readRecords(b.build(), c.getMainExecutor(), new OutcomeReceiver<ReadRecordsResponse<T>, HealthConnectException>() {
                @Override public void onResult(ReadRecordsResponse<T> r) {
                    if (finished) return;
                    for (T x : r.getRecords()) each.accept(x);
                    if (r.getNextPageToken() < 0) { step(); return; }
                    try { page(what, type, days, each, r.getNextPageToken()); } catch (RuntimeException e) { fail(what); }
                }
                @Override public void onError(HealthConnectException e) { if (!finished) fail(what); }
            });
        }
    }
}
