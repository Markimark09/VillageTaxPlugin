package de.markimark09.villagetax.logic;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/**
 * Testlauf ohne Fremdabhängigkeit (kein JUnit nötig):
 *   javac -d out src/main/java/de/markimark09/villagetax/logic/*.java src/test/java/de/markimark09/villagetax/logic/*.java
 *   java -cp out de.markimark09.villagetax.logic.PureLogicChecks
 * Exit-Code 0 = alles grün.
 */
public final class PureLogicChecks {

    private static int passed;
    private static int failed;

    public static void main(String[] args) throws IOException {
        payoutSlots();
        payoutDue();
        payoutNormalize();
        payoutCountdown();
        names();
        defaultNumbers();
        paging();
        atomicWriter();
        System.out.println(passed + " bestanden, " + failed + " fehlgeschlagen");
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void payoutSlots() {
        PayoutSchedule s = new PayoutSchedule(12000, 6000);
        eq("slot vor Mittag", -1L, s.slotAt(5999));
        eq("slot Mittag", 0L, s.slotAt(6000));
        eq("slot kurz vor Mitternacht", 0L, s.slotAt(17999));
        eq("slot Mitternacht", 1L, s.slotAt(18000));
        eq("slot negative Zeit", -2L, s.slotAt(-6001));
        eq("slot nach Nacht-Überspringen", 2L, s.slotAt(30000));
    }

    private static void payoutDue() {
        PayoutSchedule s = new PayoutSchedule(12000, 6000);
        eq("gleicher Slot", 0L, s.dueSlots(5, 5, 1));
        eq("ein Slot weiter", 1L, s.dueSlots(5, 6, 1));
        eq("Catch-up gedeckelt", 1L, s.dueSlots(5, 50, 1));
        eq("Catch-up 3", 3L, s.dueSlots(5, 50, 3));
        eq("Catch-up nicht über Differenz", 2L, s.dueSlots(5, 7, 3));
        eq("UNSET zahlt nie", 0L, s.dueSlots(PayoutSchedule.UNSET, 100, 1));
        eq("Slot in Vergangenheit", 0L, s.dueSlots(10, 3, 1));
        eq("maxCatchup 0", 0L, s.dueSlots(1, 9, 0));
    }

    private static void payoutNormalize() {
        PayoutSchedule s = new PayoutSchedule(12000, 6000);
        eq("normalize UNSET", 4L, s.normalize(PayoutSchedule.UNSET, 4));
        eq("normalize Zeit zurückgesetzt", 2L, s.normalize(9, 2));
        eq("normalize unverändert", 3L, s.normalize(3, 8));
    }

    private static void payoutCountdown() {
        PayoutSchedule s = new PayoutSchedule(12000, 6000);
        eq("Countdown am Slot-Beginn", 12000L, s.ticksUntilNext(6000));
        eq("Countdown 1 Tick vor Wechsel", 1L, s.ticksUntilNext(17999));
        eq("Countdown mittendrin", 6000L, s.ticksUntilNext(12000));
        boolean threw = false;
        try {
            new PayoutSchedule(0, 0);
        } catch (IllegalArgumentException e) {
            threw = true;
        }
        check("Intervall 0 wird abgelehnt", threw);
    }

    private static void names() {
        eq("gültig", Optional.of("Neu Dorf"), NameValidator.sanitize("  Neu   Dorf ", 16));
        eq("Umlaute", Optional.of("Köln-Süd_2"), NameValidator.sanitize("Köln-Süd_2", 16));
        eq("leer", Optional.<String>empty(), NameValidator.sanitize("   ", 16));
        eq("null", Optional.<String>empty(), NameValidator.sanitize(null, 16));
        eq("zu lang", Optional.<String>empty(), NameValidator.sanitize("12345678901234567", 16));
        eq("genau Limit", Optional.of("1234567890123456"), NameValidator.sanitize("1234567890123456", 16));
        eq("Farbcode &", Optional.<String>empty(), NameValidator.sanitize("&aRot", 16));
        eq("Farbcode §", Optional.<String>empty(), NameValidator.sanitize("§aRot", 16));
        eq("Newline", Optional.of("a b"), NameValidator.sanitize("a\n b", 16));
        eq("Sonderzeichen", Optional.<String>empty(), NameValidator.sanitize("a/b", 16));
    }

    private static void defaultNumbers() {
        eq("leer -> 1", 1, NameValidator.nextDefaultNumber(List.of()));
        eq("Lücke -> max+1", 4, NameValidator.nextDefaultNumber(List.of("Dorf 1", "Dorf 3", "Hauptstadt")));
        eq("kaputte Nummer ignoriert", 2, NameValidator.nextDefaultNumber(List.of("Dorf 1", "Dorf x")));
    }

    private static void paging() {
        eq("0 Einträge = 1 Seite", 1, Paging.pageCount(0, 45));
        eq("45 Einträge", 1, Paging.pageCount(45, 45));
        eq("46 Einträge", 2, Paging.pageCount(46, 45));
        eq("clamp oben", 1, Paging.clampPage(9, 2));
        eq("clamp unten", 0, Paging.clampPage(-3, 2));
    }

    private static void atomicWriter() throws IOException {
        Path dir = Files.createTempDirectory("vt-test");
        Path file = dir.resolve("villages.yml");
        AtomicFileWriter.write(file, "a: 1\n");
        AtomicFileWriter.write(file, "b: 2 äöü\n");
        eq("Inhalt überschrieben", "b: 2 äöü\n", Files.readString(file));
        check("keine Temp-Datei übrig", !Files.exists(dir.resolve("villages.yml.tmp")));
        Files.delete(file);
        Files.delete(dir);
    }

    private static void eq(String name, Object expected, Object actual) {
        check(name + " (erwartet " + expected + ", war " + actual + ")", expected.equals(actual));
    }

    private static void check(String name, boolean ok) {
        if (ok) {
            passed++;
        } else {
            failed++;
            System.out.println("FEHLER: " + name);
        }
    }
}
