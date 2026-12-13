package it.alfredo.wegovytracker;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Database locale SQLite: tutti i dati restano sul telefono. */
public class Db extends SQLiteOpenHelper {
    private static final String NAME = "percorso_peso.db";
    private static final int VERSION = 1;

    public Db(Context ctx) { super(ctx, NAME, null, VERSION); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE weights(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT NOT NULL, kg REAL NOT NULL, note TEXT)");
        db.execSQL("CREATE TABLE injections(id INTEGER PRIMARY KEY AUTOINCREMENT, datetime TEXT NOT NULL, dose REAL NOT NULL, site TEXT, batch TEXT, expiry TEXT, note TEXT)");
        db.execSQL("CREATE TABLE meals(id INTEGER PRIMARY KEY AUTOINCREMENT, datetime TEXT NOT NULL, type TEXT, descr TEXT, kcal INTEGER, protein REAL, carbs REAL, fat REAL, satiety INTEGER, nausea INTEGER, note TEXT)");
        db.execSQL("CREATE TABLE symptoms(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT UNIQUE NOT NULL, nausea INTEGER, vomito INTEGER, reflusso INTEGER, stipsi INTEGER, diarrea INTEGER, fame INTEGER, energia INTEGER, umore INTEGER, note TEXT)");
        db.execSQL("CREATE TABLE water(id INTEGER PRIMARY KEY AUTOINCREMENT, date TEXT NOT NULL, ml INTEGER NOT NULL)");
    }
    @Override public void onUpgrade(SQLiteDatabase db, int o, int n) {
        // Schema v1. Quando si aumenta VERSION aggiungere qui le migrazioni
        // (es. if (o < 2) db.execSQL("ALTER TABLE ...")) senza cancellare i dati.
    }

    // ---- modelli semplici ----
    public static class Weight { public long id; public String date, note; public double kg; }
    public static class Injection { public long id; public String datetime, site, batch, expiry, note; public double dose; }
    public static class Meal { public long id; public String datetime, type, descr, note; public int kcal, satiety, nausea; public double protein, carbs, fat; }
    public static class Symptom { public long id; public String date, note; public int nausea, vomito, reflusso, stipsi, diarrea, fame, energia, umore; }

    // ---- peso ----
    public long saveWeight(long id, String date, double kg, String note) {
        ContentValues v = new ContentValues();
        v.put("date", date); v.put("kg", kg); v.put("note", note);
        SQLiteDatabase db = getWritableDatabase();
        if (id > 0) { db.update("weights", v, "id=?", new String[]{"" + id}); return id; }
        return db.insert("weights", null, v);
    }
    public List<Weight> weights() {
        List<Weight> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("weights", null, null, null, null, null, "date ASC, id ASC");
        while (c.moveToNext()) { Weight w = new Weight(); w.id = c.getLong(0); w.date = c.getString(1); w.kg = c.getDouble(2); w.note = c.getString(3); out.add(w); }
        c.close(); return out;
    }
    public void deleteWeight(long id) { getWritableDatabase().delete("weights", "id=?", new String[]{"" + id}); }

    // ---- iniezioni ----
    public long saveInjection(Injection i) {
        ContentValues v = new ContentValues();
        v.put("datetime", i.datetime); v.put("dose", i.dose); v.put("site", i.site);
        v.put("batch", i.batch); v.put("expiry", i.expiry); v.put("note", i.note);
        SQLiteDatabase db = getWritableDatabase();
        if (i.id > 0) { db.update("injections", v, "id=?", new String[]{"" + i.id}); return i.id; }
        return db.insert("injections", null, v);
    }
    public List<Injection> injections() {
        List<Injection> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("injections", null, null, null, null, null, "datetime ASC, id ASC");
        while (c.moveToNext()) { Injection i = new Injection(); i.id = c.getLong(0); i.datetime = c.getString(1); i.dose = c.getDouble(2); i.site = c.getString(3); i.batch = c.getString(4); i.expiry = c.getString(5); i.note = c.getString(6); out.add(i); }
        c.close(); return out;
    }
    public void deleteInjection(long id) { getWritableDatabase().delete("injections", "id=?", new String[]{"" + id}); }

    // ---- pasti ----
    public long saveMeal(Meal m) {
        ContentValues v = new ContentValues();
        v.put("datetime", m.datetime); v.put("type", m.type); v.put("descr", m.descr);
        v.put("kcal", m.kcal); v.put("protein", m.protein); v.put("carbs", m.carbs); v.put("fat", m.fat);
        v.put("satiety", m.satiety); v.put("nausea", m.nausea); v.put("note", m.note);
        SQLiteDatabase db = getWritableDatabase();
        if (m.id > 0) { db.update("meals", v, "id=?", new String[]{"" + m.id}); return m.id; }
        return db.insert("meals", null, v);
    }
    public List<Meal> meals() {
        List<Meal> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("meals", null, null, null, null, null, "datetime ASC, id ASC");
        while (c.moveToNext()) { Meal m = new Meal(); m.id = c.getLong(0); m.datetime = c.getString(1); m.type = c.getString(2); m.descr = c.getString(3); m.kcal = c.getInt(4); m.protein = c.getDouble(5); m.carbs = c.getDouble(6); m.fat = c.getDouble(7); m.satiety = c.getInt(8); m.nausea = c.getInt(9); m.note = c.getString(10); out.add(m); }
        c.close(); return out;
    }
    public void deleteMeal(long id) { getWritableDatabase().delete("meals", "id=?", new String[]{"" + id}); }

    // ---- sintomi ----
    public long saveSymptom(Symptom s) {
        ContentValues v = new ContentValues();
        v.put("date", s.date); v.put("nausea", s.nausea); v.put("vomito", s.vomito); v.put("reflusso", s.reflusso);
        v.put("stipsi", s.stipsi); v.put("diarrea", s.diarrea); v.put("fame", s.fame); v.put("energia", s.energia);
        v.put("umore", s.umore); v.put("note", s.note);
        SQLiteDatabase db = getWritableDatabase();
        if (s.id > 0) {
            // La data è UNIQUE: spostare una riga su un giorno già registrato farebbe
            // fallire l'update (crash). Segnaliamo il conflitto al chiamante.
            Cursor c = db.rawQuery("SELECT COUNT(*) FROM symptoms WHERE date=? AND id<>?", new String[]{s.date, "" + s.id});
            boolean taken = c.moveToFirst() && c.getInt(0) > 0; c.close();
            if (taken) return -1;
            db.update("symptoms", v, "id=?", new String[]{"" + s.id}); return s.id;
        }
        return db.insertWithOnConflict("symptoms", null, v, SQLiteDatabase.CONFLICT_REPLACE);
    }
    public List<Symptom> symptoms() {
        List<Symptom> out = new ArrayList<>();
        Cursor c = getReadableDatabase().query("symptoms", null, null, null, null, null, "date ASC");
        while (c.moveToNext()) { Symptom s = new Symptom(); s.id = c.getLong(0); s.date = c.getString(1); s.nausea = c.getInt(2); s.vomito = c.getInt(3); s.reflusso = c.getInt(4); s.stipsi = c.getInt(5); s.diarrea = c.getInt(6); s.fame = c.getInt(7); s.energia = c.getInt(8); s.umore = c.getInt(9); s.note = c.getString(10); out.add(s); }
        c.close(); return out;
    }
    public void deleteSymptom(long id) { getWritableDatabase().delete("symptoms", "id=?", new String[]{"" + id}); }

    // ---- acqua ----
    public void addWater(String date, int ml) {
        ContentValues v = new ContentValues(); v.put("date", date); v.put("ml", ml);
        getWritableDatabase().insert("water", null, v);
    }
    public int waterOn(String date) {
        Cursor c = getReadableDatabase().rawQuery("SELECT COALESCE(SUM(ml),0) FROM water WHERE date=?", new String[]{date});
        int total = c.moveToFirst() ? c.getInt(0) : 0; c.close(); return total;
    }
    public void resetWater(String date) { getWritableDatabase().delete("water", "date=?", new String[]{date}); }

    // ---- export / import JSON ----
    public String exportJson() throws Exception {
        JSONObject root = new JSONObject();
        root.put("app", "Percorso Peso"); root.put("exportedAt", Util.nowDateTime());
        JSONArray w = new JSONArray();
        for (Weight x : weights()) w.put(new JSONObject().put("date", x.date).put("kg", x.kg).put("note", nz(x.note)));
        root.put("weights", w);
        JSONArray inj = new JSONArray();
        for (Injection x : injections()) inj.put(new JSONObject().put("datetime", x.datetime).put("dose", x.dose).put("site", nz(x.site)).put("batch", nz(x.batch)).put("expiry", nz(x.expiry)).put("note", nz(x.note)));
        root.put("injections", inj);
        JSONArray m = new JSONArray();
        for (Meal x : meals()) m.put(new JSONObject().put("datetime", x.datetime).put("type", nz(x.type)).put("descr", nz(x.descr)).put("kcal", x.kcal).put("protein", x.protein).put("carbs", x.carbs).put("fat", x.fat).put("satiety", x.satiety).put("nausea", x.nausea).put("note", nz(x.note)));
        root.put("meals", m);
        JSONArray s = new JSONArray();
        for (Symptom x : symptoms()) s.put(new JSONObject().put("date", x.date).put("nausea", x.nausea).put("vomito", x.vomito).put("reflusso", x.reflusso).put("stipsi", x.stipsi).put("diarrea", x.diarrea).put("fame", x.fame).put("energia", x.energia).put("umore", x.umore).put("note", nz(x.note)));
        root.put("symptoms", s);
        JSONArray wa = new JSONArray();
        Cursor c = getReadableDatabase().query("water", null, null, null, null, null, "date ASC");
        while (c.moveToNext()) wa.put(new JSONObject().put("date", c.getString(1)).put("ml", c.getInt(2)));
        c.close();
        root.put("water", wa);
        return root.toString(2);
    }

    /**
     * Importa sostituendo i dati esistenti. Ritorna numero totale record importati.
     * Prima di toccare il database controlla tutto il file: date non valide o
     * campi obbligatori mancanti fanno fallire l'import senza modificare nulla.
     */
    public int importJson(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        validateImport(root);
        SQLiteDatabase db = getWritableDatabase();
        int count = 0;
        db.beginTransaction();
        try {
            for (String t : new String[]{"weights", "injections", "meals", "symptoms", "water"}) db.delete(t, null, null);
            JSONArray w = root.optJSONArray("weights");
            if (w != null) for (int i = 0; i < w.length(); i++) { JSONObject o = w.getJSONObject(i); saveWeight(0, o.getString("date"), o.getDouble("kg"), o.optString("note")); count++; }
            JSONArray inj = root.optJSONArray("injections");
            if (inj != null) for (int i = 0; i < inj.length(); i++) { JSONObject o = inj.getJSONObject(i); Injection x = new Injection(); x.datetime = o.getString("datetime"); x.dose = o.getDouble("dose"); x.site = o.optString("site"); x.batch = o.optString("batch"); x.expiry = o.optString("expiry"); x.note = o.optString("note"); saveInjection(x); count++; }
            JSONArray m = root.optJSONArray("meals");
            if (m != null) for (int i = 0; i < m.length(); i++) { JSONObject o = m.getJSONObject(i); Meal x = new Meal(); x.datetime = o.getString("datetime"); x.type = o.optString("type"); x.descr = o.optString("descr"); x.kcal = o.optInt("kcal"); x.protein = o.optDouble("protein", 0); x.carbs = o.optDouble("carbs", 0); x.fat = o.optDouble("fat", 0); x.satiety = o.optInt("satiety"); x.nausea = o.optInt("nausea"); x.note = o.optString("note"); saveMeal(x); count++; }
            JSONArray s = root.optJSONArray("symptoms");
            if (s != null) for (int i = 0; i < s.length(); i++) { JSONObject o = s.getJSONObject(i); Symptom x = new Symptom(); x.date = o.getString("date"); x.nausea = o.optInt("nausea"); x.vomito = o.optInt("vomito"); x.reflusso = o.optInt("reflusso"); x.stipsi = o.optInt("stipsi"); x.diarrea = o.optInt("diarrea"); x.fame = o.optInt("fame"); x.energia = o.optInt("energia"); x.umore = o.optInt("umore"); x.note = o.optString("note"); saveSymptom(x); count++; }
            JSONArray wa = root.optJSONArray("water");
            if (wa != null) for (int i = 0; i < wa.length(); i++) { JSONObject o = wa.getJSONObject(i); addWater(o.getString("date"), o.getInt("ml")); count++; }
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
        return count;
    }

    private static void validateImport(JSONObject root) throws Exception {
        if (root.optJSONArray("weights") == null && root.optJSONArray("injections") == null
                && root.optJSONArray("meals") == null && root.optJSONArray("symptoms") == null
                && root.optJSONArray("water") == null)
            throw new IllegalArgumentException("Il file non sembra un backup di Percorso Peso.");
        checkDates(root.optJSONArray("weights"), "date", false, "peso");
        checkDates(root.optJSONArray("injections"), "datetime", true, "iniezione");
        checkDates(root.optJSONArray("meals"), "datetime", true, "pasto");
        checkDates(root.optJSONArray("symptoms"), "date", false, "sintomi");
        checkDates(root.optJSONArray("water"), "date", false, "acqua");
        JSONArray w = root.optJSONArray("weights");
        if (w != null) for (int i = 0; i < w.length(); i++) {
            double kg = w.getJSONObject(i).getDouble("kg");
            if (Double.isNaN(kg) || kg <= 0) throw new IllegalArgumentException("Peso non valido alla riga " + (i + 1) + ".");
        }
    }
    private static void checkDates(JSONArray a, String field, boolean withTime, String what) throws Exception {
        if (a == null) return;
        for (int i = 0; i < a.length(); i++) {
            String v = a.getJSONObject(i).getString(field);
            boolean ok = withTime ? (Util.isValidDateTime(v) || Util.isValidDate(v)) : Util.isValidDate(v);
            if (!ok) throw new IllegalArgumentException("Data non valida in " + what + " (riga " + (i + 1) + "): " + v);
        }
    }

    public String exportCsv() {
        StringBuilder sb = new StringBuilder();
        sb.append("tipo;data;valore;note\n");
        for (Weight x : weights()) sb.append("peso;").append(x.date).append(";").append(x.kg).append(";").append(csv(x.note)).append("\n");
        for (Injection x : injections()) sb.append("iniezione;").append(x.datetime).append(";").append(x.dose).append(" mg ").append(csv(x.site)).append(";").append(csv(x.note)).append("\n");
        for (Meal x : meals()) sb.append("pasto;").append(x.datetime).append(";").append(x.kcal).append(" kcal ").append(x.protein).append("g proteine;").append(csv(x.type + " " + x.descr)).append("\n");
        return sb.toString();
    }
    private static String nz(String s) { return s == null ? "" : s; }
    private static String csv(String s) { return nz(s).replace(";", ",").replace("\n", " "); }
}
