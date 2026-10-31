package de.modapp.pass.core;

import java.util.Locale;

/**
 * Rechenkern des Passwort Modifizierers, gemeinsam fuer Windows und Android.
 *
 * ACHTUNG: Das Ergebnis dieser Klasse IST das Passwort des Nutzers. Jede Aenderung
 * am Rechenweg sperrt ihn aus seinen Konten aus. Die Klasse bildet das Verhalten
 * von Windows 2.3.2 und Android 4.1.1 bewusst inklusive aller Eigenheiten ab
 * (Reset auf 100 bei der Ziffer 0, das woertliche "null" bei Modifizierer-Wert 0).
 * CoreCompatibilityTest sichert das gegen Referenzwerte der Originalversion ab.
 */
public final class PasswordModifier {

    public enum Algorithm {
        /** Menuepunkt "Alt" auf Android, versionAlg=1 auf Windows. */
        V1(0),
        /** Menuepunkt "Neu" auf Android, versionAlg=2 auf Windows. */
        V2(10);

        final int offset;

        Algorithm(int offset) {
            this.offset = offset;
        }
    }

    private static final int MULTIPLIKATOR = 11;

    /** Wie FehlerCode.MODIFIZIERERWRONG im Original. */
    public static final int MODIFIER_INVALID = -1;

    private PasswordModifier() {
    }

    /**
     * Berechnet das modifizierte Passwort.
     *
     * @return das Ergebnis oder {@code null}, wenn die Eingabe keines ergibt
     *         (ungueltiger Modifizierer oder der Fall, in dem das Original abstuerzt)
     */
    public static String modify(String password, String modifier, Algorithm algorithm) {
        int value = modifierValue(modifier, algorithm);
        if (value == MODIFIER_INVALID) {
            return null;
        }
        StringBuilder result = new StringBuilder(password.length());
        for (int i = 0; i < password.length(); i++) {
            char c = password.charAt(i);
            if (c >= 'a' && c <= 'z') {
                // String.valueOf: Das Original haengt hier ein null an, was "null" ergibt.
                result.append(String.valueOf(changeCase(c, value, algorithm)));
            } else if (c >= 'A' && c <= 'Z') {
                String changed = changeCase((char) (c + ('a' - 'A')), value, algorithm);
                if (changed == null) {
                    return null;
                }
                result.append(changed.toUpperCase(Locale.ROOT));
            } else if (c >= '0' && c <= '9') {
                result.append(Integer.toString((c - '0') * value * MULTIPLIKATOR).charAt(0));
            } else {
                result.append(c);
            }
        }
        return result.toString();
    }

    /**
     * Zahlenwert des Modifizierers: Durchschnitt aus Buchstabenwerten und Ziffern.
     * Eine 0 verwirft alle bisher gezaehlten Werte und setzt die Summe auf 100.
     * Das sieht wie ein Versehen aus, muss aber fuer bestehende Passwoerter so bleiben.
     */
    public static int modifierValue(String modifier, Algorithm algorithm) {
        String lower = modifier.toLowerCase(Locale.GERMAN);
        if (lower.isEmpty()) {
            return MODIFIER_INVALID;
        }
        int sum = 0;
        for (int i = 0; i < lower.length(); i++) {
            char c = lower.charAt(i);
            if (!isWordChar(c)) {
                return MODIFIER_INVALID;
            }
            if (Character.isDigit(c)) {
                int digit = Character.digit(c, 10);
                if (digit == 0) {
                    sum = 100;
                }
                sum += digit;
            } else {
                sum += letterValue(c, algorithm);
            }
        }
        return sum / lower.length();
    }

    /**
     * Fuegt alle drei Zeichen ein Leerzeichen ein oder nimmt die Bloecke wieder heraus.
     *
     * @return der neue Text oder {@code null}, wenn der Text dafuer zu kurz ist
     */
    public static String toggleBlocks(String text) {
        int length = text.length();
        if (length <= 3) {
            return null;
        }
        StringBuilder result = new StringBuilder();
        if (text.charAt(3) != ' ') {
            for (int i = 0; i < length; i++) {
                if (i % 3 == 0 && i > 0) {
                    result.append(' ');
                }
                result.append(text.charAt(i));
            }
        } else {
            for (int i = 0; i < length; i++) {
                if (text.charAt(i) != ' ') {
                    result.append(text.charAt(i));
                }
            }
        }
        return result.toString();
    }

    /**
     * Entspricht \w auf Android (Unicode). Windows liess bisher nur ASCII zu, sodass
     * dort z. B. Umlaute abgewiesen wurden. Fuer ASCII sind beide Regeln identisch.
     */
    private static boolean isWordChar(char c) {
        if (Character.isLetterOrDigit(c)) {
            return true;
        }
        int type = Character.getType(c);
        return type == Character.CONNECTOR_PUNCTUATION
                || type == Character.NON_SPACING_MARK
                || type == Character.ENCLOSING_MARK
                || type == Character.COMBINING_SPACING_MARK
                || type == Character.LETTER_NUMBER;
    }

    private static int letterValue(char c, Algorithm algorithm) {
        if (c >= 'a' && c <= 'z') {
            return c - 'a' + 1 + algorithm.offset;
        }
        return 0;
    }

    private static String changeCase(char c, int value, Algorithm algorithm) {
        return integerToCase(letterValue(c, algorithm) * value * MULTIPLIKATOR, algorithm);
    }

    private static String integerToCase(int number, Algorithm algorithm) {
        int index = newI(number + algorithm.offset);
        if (index < 1 || index > 26) {
            return null;
        }
        return String.valueOf((char) ('a' + index - 1));
    }

    private static int newI(int number) {
        double value = number;
        while (value > 26.0d) {
            value /= 26.0d;
        }
        return (int) Math.round(value);
    }
}
