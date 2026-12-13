package de.markimark09.villagetax.logic;

import java.util.Collection;
import java.util.Optional;
import java.util.regex.Pattern;

/** Validierung und Namensvergabe für Dörfer (reine Logik). */
public final class NameValidator {

    private static final Pattern ALLOWED = Pattern.compile("[\\p{L}\\p{N} _\\-]+");
    private static final String DEFAULT_PREFIX = "Dorf ";

    private NameValidator() {
    }

    /** Liefert den bereinigten Namen oder leer, wenn er ungültig ist. Kein '&' und kein '§' erlaubt. */
    public static Optional<String> sanitize(String raw, int maxLength) {
        if (raw == null) {
            return Optional.empty();
        }
        String name = raw.trim().replaceAll("\\s+", " ");
        if (name.isEmpty() || name.length() > maxLength || !ALLOWED.matcher(name).matches()) {
            return Optional.empty();
        }
        return Optional.of(name);
    }

    /** Nächste freie Nummer für Standardnamen "Dorf N". */
    public static int nextDefaultNumber(Collection<String> existingNames) {
        int max = 0;
        for (String name : existingNames) {
            if (name != null && name.startsWith(DEFAULT_PREFIX)) {
                try {
                    max = Math.max(max, Integer.parseInt(name.substring(DEFAULT_PREFIX.length()).trim()));
                } catch (NumberFormatException ignored) {
                    // kein Standardname
                }
            }
        }
        return max + 1;
    }
}
