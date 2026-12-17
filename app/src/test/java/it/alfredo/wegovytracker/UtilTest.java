package it.alfredo.wegovytracker;

/** Test JVM senza framework: eseguire con java it.alfredo.wegovytracker.UtilTest */
public class UtilTest {
    public static void main(String[] args) {
        assertTrue(Util.compareVersions("v1.0.1", "1.0.0") > 0, "v1.0.1 > 1.0.0");
        assertTrue(Util.compareVersions("v1.0.0", "1.0.0") == 0, "uguali");
        assertTrue(Util.compareVersions("v1.2", "1.10.0") < 0, "1.2 < 1.10");
        assertTrue(Util.compareVersions("2.0.0", "v1.9.9") > 0, "2 > 1.9.9");
        assertTrue("2026-12-20".equals(Util.addDays("2026-12-13", 7)), "addDays +7");
        assertTrue(Util.daysBetween("2026-12-13", "2026-12-20") == 7, "daysBetween");
        assertTrue(Util.parseDouble("92,5", -1) == 92.5, "virgola decimale");
        assertTrue(Util.daysBetween("2026-03-28", "2026-03-30") == 2, "daysBetween con cambio ora");
        assertTrue(Util.daysBetween("2026-12-13 08:30", "2026-12-14") == 1, "daysBetween con ora");
        assertTrue("2027-01-02".equals(Util.addDays("2026-12-31", 2)), "addDays a cavallo d'anno");
        assertTrue(Util.isValidDate("2026-02-28") && !Util.isValidDate("2026-02-30"), "isValidDate");
        assertTrue(!Util.isValidDate("13/12/2026") && !Util.isValidDate(null), "isValidDate formati errati");
        assertTrue(Util.isValidDateTime("2026-12-13 09:05") && !Util.isValidDateTime("2026-12-13 25:00"), "isValidDateTime");
        assertTrue(Util.fmtDate("2026-12-13").contains("dic"), "fmtDate italiano");
        assertTrue("??".equals(Util.fmtDate("??")), "fmtDate non valida non inventa date");
        // tendenza: -0,1 kg al giorno per 21 giorni = -0,7 kg/settimana
        java.util.List<String> d = new java.util.ArrayList<>();
        java.util.List<Double> k = new java.util.ArrayList<>();
        for (int i = 0; i <= 21; i += 3) { d.add(Util.addDays("2026-11-01", i)); k.add(100 - 0.1 * i); }
        Util.Trend t = Util.trend(d, k, 28, 90.0);
        assertTrue(t != null && Math.abs(t.kgPerWeek + 0.7) < 1e-6, "pendenza -0,7 kg/sett");
        assertTrue(Math.abs(t.trendKg - 97.9) < 1e-6, "peso di tendenza");
        assertTrue(t.status == Util.Trend.FORECAST && "2027-02-09".equals(t.targetDate), "previsione obiettivo " + (t == null ? null : t.targetDate));
        assertTrue(Util.trend(d, k, 28, 98.5).status == Util.Trend.REACHED, "obiettivo raggiunto");
        assertTrue(Util.trend(d, k, 28, null).status == Util.Trend.NO_TARGET, "senza obiettivo");
        assertTrue(Util.trend(d, k, 28, 10.0).status == Util.Trend.TOO_FAR, "obiettivo troppo lontano");
        java.util.List<Double> up = new java.util.ArrayList<>();
        for (int i = 0; i < d.size(); i++) up.add(90 + 0.05 * i);
        assertTrue(Util.trend(d, up, 28, 80.0).status == Util.Trend.NOT_LOSING, "peso in aumento");
        assertTrue(Util.trend(d.subList(0, 2), k.subList(0, 2), 28, 90.0) == null, "dati insufficienti");
        double[] ma = Util.movingAverage(java.util.Arrays.asList("2026-12-01", "2026-12-02", "2026-12-10"),
                java.util.Arrays.asList(100.0, 98.0, 95.0), 7);
        assertTrue(ma[0] == 100 && ma[1] == 99 && ma[2] == 95, "media mobile 7 giorni");
        // Tabella alimenti e lettura della stima IA
        assertTrue(Foods.all().size() > 150, "tabella alimenti caricata");
        assertTrue(Foods.search("caffe", 10).get(0).name.equals("Caffè espresso"), "ricerca senza accenti");
        assertTrue(Foods.search("pollo", 10).get(0).name.startsWith("Petto di pollo"), "ricerca per parola");
        assertTrue(Foods.search("yogurt greco", 10).size() == 2, "ricerca con più parole");
        assertTrue(Foods.search("xyzzy", 10).isEmpty(), "ricerca senza risultati");
        double[] pa = Foods.byName("Pasta di semola (cruda)").forAmount(80);
        assertTrue(Math.round(pa[0]) == 282 && Math.abs(pa[1] - 10) < 1e-9, "pasta 80 g");
        for (Foods.Food f : Foods.all()) assertTrue(f.kcal >= 0 && f.portion > 0 && !f.category.isEmpty(), "dati validi: " + f.name);
        double[] ai = Foods.parseAiNutrition("Ecco la stima:\n```json\n{\"kcal\": 650, \"proteine\": 32.5, \"carboidrati\": \"80\", \"grassi\": 21,\n \"dettaglio\": \"Pasta 80 g: 280 kcal\\nPollo: 170 kcal\"}\n```");
        assertTrue(ai != null && ai[0] == 650 && ai[1] == 32.5 && ai[2] == 80 && ai[3] == 21, "risposta IA letta");
        assertTrue(Foods.parseAiDetail("{\"dettaglio\": \"Pasta 80 g: 280 kcal\\nPollo\"}").equals("Pasta 80 g: 280 kcal\nPollo"), "dettaglio IA");
        double[] en = Foods.parseAiNutrition("{\"calories\": 420, \"protein\": 20, \"carbs\": 50, \"fat\": 12}");
        assertTrue(en != null && en[0] == 420 && en[3] == 12, "risposta IA in inglese");
        assertTrue(Foods.parseAiNutrition("Non so stimare questo pasto.") == null, "risposta IA senza numeri");
        testAiRetry();
        assertTrue(Foods.parseAiString("{\"descrizione\": \"Pizza margherita\", \"kcal\": 800}", "descrizione").equals("Pizza margherita"), "descrizione IA foto");
        assertTrue(Foods.parseAiString("{\"kcal\": 800}", "descrizione").isEmpty(), "descrizione IA assente");
        // nausea per giorno dopo l'iniezione
        Util.ByInjectionDay bi = Util.byInjectionDay(java.util.Arrays.asList("2026-12-01 09:00", "2026-12-08 09:00"),
                java.util.Arrays.asList("2026-11-30", "2026-12-01", "2026-12-02", "2026-12-03", "2026-12-08", "2026-12-09", "2026-12-16"),
                java.util.Arrays.asList(5, 1, 4, 2, 1, 2, 3));
        assertTrue(bi.total == 5 && bi.count[0] == 2 && bi.count[1] == 2 && bi.count[2] == 1, "conteggio per giorno dopo iniezione");
        assertTrue(bi.avg[0] == 1 && bi.avg[1] == 3 && bi.avg[2] == 2 && bi.peakDay() == 1, "media e picco nausea");
        assertTrue(Util.byInjectionDay(java.util.Collections.emptyList(), java.util.Arrays.asList("2026-12-01"), java.util.Arrays.asList(3)).peakDay() == -1, "nessuna iniezione");
        double[] ds = Util.dailySums("2026-12-17", 7, java.util.Arrays.asList("2026-12-17 08:00", "2026-12-17 13:00", "2026-12-11 20:00", "2026-12-10 20:00", "2026-12-18 08:00"),
                java.util.Arrays.asList(300.0, 500.0, 200.0, 999.0, 999.0));
        assertTrue(ds[6] == 800 && ds[0] == 200 && ds[1] == 0, "somme giornaliere 7 giorni");
        System.out.println("UtilTest: tutti i test superati");
    }
    /** Trasporto finto: risponde con i codici in coda e registra i modelli chiamati. */
    static AiRetry.Transport fake(java.util.List<String> calls, Object... codes) {
        java.util.Deque<Object> q = new java.util.ArrayDeque<>(java.util.Arrays.asList(codes));
        return model -> {
            calls.add(model);
            Object c = q.isEmpty() ? (Object) 200 : q.poll();
            if (c instanceof String && ((String) c).equals("timeout")) throw new java.net.SocketTimeoutException("timeout");
            if (c instanceof String) { String[] p = ((String) c).split(":"); return new AiRetry.Response(Integer.parseInt(p[0]), "", p[1]); }
            int code = (Integer) c;
            return new AiRetry.Response(code, code == 200 ? "{\"ok\":1}" : "err", null);
        };
    }

    static void testAiRetry() {
        try {
            java.util.Random rnd = new java.util.Random(1);
            java.util.List<Long> waits = new java.util.ArrayList<>();
            AiRetry.Sleeper sl = waits::add;
            java.util.List<String> chain = AiRetry.modelChain("https://generativelanguage.googleapis.com/v1beta/openai", "gemini-flash-latest");
            assertTrue(chain.equals(java.util.Arrays.asList("gemini-flash-latest", "gemini-flash-lite-latest")), "catena Gemini con riserva");
            assertTrue(AiRetry.modelChain("https://api.openai.com/v1", "gpt-x").size() == 1, "nessuna riserva per altri servizi");
            assertTrue(AiRetry.modelChain("https://generativelanguage.googleapis.com/v1beta/openai", "gemini-flash-lite-latest")
                    .equals(java.util.Arrays.asList("gemini-flash-lite-latest", "gemini-flash-latest")), "predefinito lite, riserva flash");

            // 503 poi successo: un nuovo tentativo sullo stesso modello
            java.util.List<String> calls = new java.util.ArrayList<>();
            AiRetry.Result r = AiRetry.run(chain, fake(calls, 503, 200), sl, rnd);
            assertTrue(r.ok() && r.model.equals("gemini-flash-latest") && calls.size() == 2 && waits.size() == 1, "503 poi ok");
            assertTrue(waits.get(0) >= 500 && waits.get(0) <= 1000, "primo backoff tra 0,5 e 1 s");

            // 503 sempre sul primo modello: 4 tentativi, poi riserva che risponde
            calls.clear(); waits.clear();
            r = AiRetry.run(chain, fake(calls, 503, 503, 503, 503, 200), sl, rnd);
            assertTrue(r.ok() && r.model.equals("gemini-flash-lite-latest"), "fallback al modello lite");
            assertTrue(calls.equals(java.util.Arrays.asList("gemini-flash-latest", "gemini-flash-latest", "gemini-flash-latest", "gemini-flash-latest", "gemini-flash-lite-latest")), "ordine dei tentativi");
            assertTrue(waits.size() == 3 && waits.get(1) >= 1000 && waits.get(1) <= 2000 && waits.get(2) >= 2000 && waits.get(2) <= 4000, "backoff esponenziale");

            // tutto fallisce: si ferma dopo 4+4 tentativi con l'ultimo codice
            calls.clear(); waits.clear();
            r = AiRetry.run(chain, fake(calls, 503, 503, 503, 503, 503, 503, 503, 503, 200), sl, rnd);
            assertTrue(!r.ok() && r.code == 503 && calls.size() == 8, "si ferma a tentativi esauriti");

            // 401 non si ripete e non passa alla riserva
            calls.clear(); waits.clear();
            r = AiRetry.run(chain, fake(calls, 401), sl, rnd);
            assertTrue(r.code == 401 && calls.size() == 1 && waits.isEmpty(), "401 non ripetuto");
            calls.clear();
            r = AiRetry.run(chain, fake(calls, 400), sl, rnd);
            assertTrue(r.code == 400 && calls.size() == 1, "400 non ripetuto");

            // 404: modello inesistente, passa subito alla riserva senza attese
            calls.clear(); waits.clear();
            r = AiRetry.run(chain, fake(calls, 404, 200), sl, rnd);
            assertTrue(r.ok() && r.model.equals("gemini-flash-lite-latest") && waits.isEmpty(), "404 va alla riserva");

            // 429 con Retry-After: 3 secondi rispettati
            calls.clear(); waits.clear();
            r = AiRetry.run(chain, fake(calls, "429:3", 200), sl, rnd);
            assertTrue(r.ok() && waits.get(0) == 3000, "Retry-After rispettato");
            assertTrue(AiRetry.backoffMs(0, "600", rnd) == AiRetry.MAX_RETRY_AFTER_MS, "Retry-After limitato");
            assertTrue(AiRetry.backoffMs(9, null, rnd) <= AiRetry.MAX_BACKOFF_MS, "backoff massimo");

            // timeout di rete: ripetuto come errore temporaneo
            calls.clear(); waits.clear();
            r = AiRetry.run(chain, fake(calls, "timeout", 200), sl, rnd);
            assertTrue(r.ok() && calls.size() == 2, "timeout ripetuto");
            calls.clear();
            r = AiRetry.run(chain, fake(calls, "timeout", "timeout", "timeout", "timeout", "timeout", "timeout", "timeout", "timeout"), sl, rnd);
            assertTrue(!r.ok() && r.code == -1 && calls.size() == 8, "rete assente: errore -1");
        } catch (InterruptedException e) { throw new AssertionError(e); }
    }

    static void assertTrue(boolean cond, String name) {
        if (!cond) throw new AssertionError("Test fallito: " + name);
    }
}
