package de.modapp.pass.core;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Rechenweg "Version 3.0" des Passwort Modifizierers, gemeinsam fuer Windows und Android.
 *
 * <p>ACHTUNG: Wie bei Version 1.0 IST das Ergebnis dieser Klasse das Passwort des Nutzers.
 * Nichts an dieser Klasse darf nach der Veroeffentlichung geaendert werden: keine Konstante,
 * kein Zeichensatz, keine Reihenfolge. CoreCompatibilityTest prueft das gegen feste Testwerte
 * (v3-vectors.csv). Es ist bewusst der letzte Rechenweg; eine weitere Version ist nicht vorgesehen.
 *
 * <p>Die Bezeichnung "Version 2.0" ist vergeben: So hiess ein frueherer, inzwischen entfernter
 * Rechenweg (Windows 2.3.2 / Android 4.1.1). Damit es keine Verwechslung gibt, heisst dieser 3.0.
 *
 * <p>Ablauf:
 * <ol>
 *   <li>Passwort und Modifizierer werden Unicode-normalisiert (NFC), der Modifizierer zusaetzlich
 *       getrimmt und kleingeschrieben. So liefern Windows und Android fuer gleiche Eingaben dasselbe.</li>
 *   <li>PBKDF2-HMAC-SHA256 mit {@value #ITERATIONS} Iterationen; Schluessel ist das Passwort,
 *       Salz ist {@code "passmo-v3:" + Modifizierer} (jeweils UTF-8). PBKDF2 ist hier selbst
 *       ueber {@link Mac} umgesetzt, weil die Bibliotheken auf Android und Windows Nicht-ASCII-Zeichen
 *       im Passwort unterschiedlich behandeln koennen.</li>
 *   <li>Aus dem Ergebnis werden mit einem HMAC-Zufallsstrom ohne Modulo-Verzerrung
 *       {@value #LENGTH} Zeichen gezogen: je mindestens ein Klein-, Grossbuchstabe, eine Ziffer
 *       und ein Sonderzeichen, der Rest aus allen Zeichen, danach gemischt.</li>
 * </ol>
 */
public final class PasswordModifierV3 {

    /** Laenge des Ergebnisses. Nie aendern. */
    public static final int LENGTH = 16;
    /** PBKDF2-Iterationen. Nie aendern. */
    static final int ITERATIONS = 310_000;

    private static final String SALT_PREFIX = "passmo-v3:";
    private static final String LOWER = "abcdefghijklmnopqrstuvwxyz";
    private static final String UPPER = "ABCDEFGHIJKLMNOPQRSTUVWXYZ";
    private static final String DIGITS = "0123456789";
    /** Sonderzeichen, die praktisch ueberall erlaubt sind (keine Anfuehrungszeichen, kein Backslash, kein Leerzeichen). */
    private static final String SPECIAL = "!#$%&*+-=?@_";
    private static final String ALL = LOWER + UPPER + DIGITS + SPECIAL;
    private static final String HMAC = "HmacSHA256";

    private PasswordModifierV3() {
    }

    /**
     * Berechnet das modifizierte Passwort nach Version 3.0.
     *
     * <p>Rechnet bewusst langsam (je nach Geraet etwa 0,1 bis 1 Sekunde) und sollte deshalb
     * nicht im UI-Thread laufen.
     *
     * @return das Ergebnis oder {@code null} bei leerem Passwort oder ungueltigem Modifizierer
     */
    public static String modify(String password, String modifier) {
        if (password == null || password.isEmpty()) {
            return null;
        }
        String normalizedModifier = normalizeModifier(modifier);
        if (normalizedModifier == null) {
            return null;
        }
        byte[] key = Normalizer.normalize(password, Normalizer.Form.NFC).getBytes(StandardCharsets.UTF_8);
        byte[] salt = (SALT_PREFIX + normalizedModifier).getBytes(StandardCharsets.UTF_8);
        byte[] seed = null;
        try {
            seed = pbkdf2Sha256(key, salt, ITERATIONS);
            return buildPassword(new ByteStream(seed));
        } catch (GeneralSecurityException e) {
            // HmacSHA256 ist auf jeder Java- und Android-Version vorhanden.
            throw new IllegalStateException(e);
        } finally {
            Arrays.fill(key, (byte) 0);
            if (seed != null) {
                Arrays.fill(seed, (byte) 0);
            }
        }
    }

    /**
     * Gleiche Regel wie bei Version 1.0: nicht leer, nur Buchstaben und Ziffern (kein Sonderzeichen).
     * Leerzeichen am Rand werden ignoriert, Gross-/Kleinschreibung spielt keine Rolle.
     */
    static String normalizeModifier(String modifier) {
        if (modifier == null) {
            return null;
        }
        String value = Normalizer.normalize(modifier.trim(), Normalizer.Form.NFC).toLowerCase(Locale.ROOT);
        if (value.isEmpty() || PasswordModifier.modifierValue(value) == PasswordModifier.MODIFIER_INVALID) {
            return null;
        }
        return value;
    }

    private static String buildPassword(ByteStream random) throws GeneralSecurityException {
        char[] chars = new char[LENGTH];
        chars[0] = pick(LOWER, random);
        chars[1] = pick(UPPER, random);
        chars[2] = pick(DIGITS, random);
        chars[3] = pick(SPECIAL, random);
        for (int i = 4; i < LENGTH; i++) {
            chars[i] = pick(ALL, random);
        }
        // Fisher-Yates, damit die Pflichtzeichen nicht immer vorne stehen.
        for (int i = LENGTH - 1; i > 0; i--) {
            int j = random.nextInt(i + 1);
            char tmp = chars[i];
            chars[i] = chars[j];
            chars[j] = tmp;
        }
        String result = new String(chars);
        Arrays.fill(chars, '\0');
        return result;
    }

    private static char pick(String alphabet, ByteStream random) throws GeneralSecurityException {
        return alphabet.charAt(random.nextInt(alphabet.length()));
    }

    /** PBKDF2-HMAC-SHA256 nach RFC 8018 mit 32 Byte Ausgabe (ein Block). */
    static byte[] pbkdf2Sha256(byte[] password, byte[] salt, int iterations) throws GeneralSecurityException {
        Mac mac = Mac.getInstance(HMAC);
        // Leeres Passwort waere als Schluessel unzulaessig; modify() schliesst das vorher aus.
        mac.init(new SecretKeySpec(password, HMAC));
        mac.update(salt);
        mac.update(ByteBuffer.allocate(4).putInt(1).array());
        byte[] u = mac.doFinal();
        byte[] t = u.clone();
        for (int i = 1; i < iterations; i++) {
            u = mac.doFinal(u);
            for (int k = 0; k < t.length; k++) {
                t[k] ^= u[k];
            }
        }
        return t;
    }

    /** Deterministischer Zufallsstrom: HMAC-SHA256(seed, Blocknummer), Byte fuer Byte. */
    private static final class ByteStream {
        private final Mac mac;
        private byte[] block = new byte[0];
        private int pos;
        private int counter;

        ByteStream(byte[] seed) throws GeneralSecurityException {
            mac = Mac.getInstance(HMAC);
            mac.init(new SecretKeySpec(seed, HMAC));
        }

        private int nextByte() {
            if (pos >= block.length) {
                block = mac.doFinal(ByteBuffer.allocate(4).putInt(counter++).array());
                pos = 0;
            }
            return block[pos++] & 0xff;
        }

        /** Gleichverteilte Zahl in [0, bound) ohne Modulo-Verzerrung (bound <= 256). */
        int nextInt(int bound) {
            int limit = 256 - (256 % bound);
            int b;
            do {
                b = nextByte();
            } while (b >= limit);
            return b % bound;
        }
    }
}
