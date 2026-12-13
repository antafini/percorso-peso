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
        System.out.println("UtilTest: tutti i test superati");
    }
    static void assertTrue(boolean cond, String name) {
        if (!cond) throw new AssertionError("Test fallito: " + name);
    }
}
