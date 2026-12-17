package it.alfredo.wegovytracker;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tentativi ripetuti e modello di riserva per le chiamate IA.
 * - Ripete solo gli errori temporanei (429, 500, 502, 503, 504, 529, errori di rete),
 *   con attesa esponenziale + jitter e rispetto di Retry-After.
 * - Esauriti i tentativi passa al modello successivo della lista.
 * - 404 (modello inesistente) passa subito al modello successivo; 400/401/403 si fermano.
 * Solo Java puro (trasporto e attesa iniettabili): testata da UtilTest.
 */
final class AiRetry {
    private AiRetry() {}

    static final String GEMINI_HOST = "generativelanguage.googleapis.com";
    /** Modello Gemini consigliato: veloce, nel piano gratuito, provato a dicembre 2026 (~1-10 s). */
    static final String GEMINI_DEFAULT = "gemini-flash-lite-latest";
    /** Riserva se il modello "lite" non risponde: più lento e spesso sovraccarico. */
    static final String GEMINI_SECONDARY = "gemini-flash-latest";
    static final int ATTEMPTS_PER_MODEL = 4;
    static final long MAX_BACKOFF_MS = 8000, MAX_RETRY_AFTER_MS = 20000;

    static final class Response {
        final int code; final String body; final String retryAfter;
        Response(int code, String body, String retryAfter) { this.code = code; this.body = body; this.retryAfter = retryAfter; }
    }
    interface Transport { Response send(String model) throws IOException; }
    interface Sleeper { void sleep(long ms) throws InterruptedException; }

    static final class Result {
        /** Codice HTTP finale (-1 = errore di rete). */
        int code = -1;
        String body = "", model = "";
        /** Cronologia senza dati sensibili: modello, codice, decisione. */
        final List<String> log = new ArrayList<>();
        boolean ok() { return code >= 200 && code < 300; }
    }

    static boolean retryable(int code) {
        return code == -1 || code == 429 || code == 500 || code == 502 || code == 503 || code == 504 || code == 529;
    }

    static boolean isGemini(String endpoint) { return endpoint != null && endpoint.contains(GEMINI_HOST); }

    /** Modelli da provare in ordine: per Gemini aggiunge un modello di riserva diverso da quello scelto. */
    static List<String> modelChain(String endpoint, String model) {
        List<String> out = new ArrayList<>();
        out.add(model);
        if (isGemini(endpoint)) out.add(GEMINI_DEFAULT.equals(model) ? GEMINI_SECONDARY : GEMINI_DEFAULT);
        return out;
    }

    /** Attesa prima del tentativo successivo (attempt parte da 0). */
    static long backoffMs(int attempt, String retryAfter, Random rnd) {
        if (retryAfter != null) {
            try {
                long s = Long.parseLong(retryAfter.trim());
                if (s >= 0) return Math.min(s * 1000, MAX_RETRY_AFTER_MS);
            } catch (NumberFormatException ignored) { /* formato data: uso il backoff normale */ }
        }
        long base = Math.min(1000L << Math.min(attempt, 10), MAX_BACKOFF_MS);
        return base / 2 + (long) (rnd.nextDouble() * base / 2); // jitter: tra 50% e 100%
    }

    static Result run(List<String> models, Transport t, Sleeper sleeper, Random rnd) throws InterruptedException {
        Result r = new Result();
        for (int m = 0; m < models.size(); m++) {
            String model = models.get(m);
            for (int attempt = 0; attempt < ATTEMPTS_PER_MODEL; attempt++) {
                Response resp;
                try { resp = t.send(model); }
                catch (IOException e) { resp = new Response(-1, "", null); }
                r.code = resp.code; r.body = resp.body == null ? "" : resp.body; r.model = model;
                if (r.ok()) { r.log.add(model + ": " + resp.code + " ok"); return r; }
                if (resp.code == 404) { r.log.add(model + ": 404, provo il modello successivo"); break; }
                if (!retryable(resp.code)) { r.log.add(model + ": " + resp.code + ", errore non temporaneo: stop"); return r; }
                if (attempt < ATTEMPTS_PER_MODEL - 1) {
                    long wait = backoffMs(attempt, resp.retryAfter, rnd);
                    r.log.add(model + ": " + resp.code + ", riprovo tra " + wait + " ms");
                    sleeper.sleep(wait);
                } else {
                    r.log.add(model + ": " + resp.code + ", tentativi esauriti" + (m < models.size() - 1 ? ", passo al modello di riserva" : ""));
                }
            }
        }
        return r;
    }
}
