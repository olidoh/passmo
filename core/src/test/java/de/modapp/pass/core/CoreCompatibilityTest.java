package de.modapp.pass.core;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Prueft den Rechenkern: Version 1.0 gegen Referenzwerte, die mit dem Original-JAR 2.3.2 erzeugt wurden,
 * Version 3.0 gegen feste Testwerte (v3-vectors.csv, unabhaengig mit Python nachgerechnet).
 * Laeuft ohne Testbibliothek, damit er auch ohne Android-Werkzeuge ausfuehrbar ist.
 */
public final class CoreCompatibilityTest {

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
        checkVersion1();
        checkVersion3();
    }

    private static void checkVersion1() throws Exception {
        int checked = 0;
        int failed = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                CoreCompatibilityTest.class.getResourceAsStream("/original-vectors.csv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split(";", -1);
                String password = decode(parts[0]);
                String modifier = decode(parts[1]);
                String expected = "ERROR".equals(parts[2]) ? null : decode(parts[2]);
                String actual = PasswordModifier.modify(password, modifier);
                checked++;
                if (expected == null ? actual != null : !expected.equals(actual)) {
                    failed++;
                    System.out.println("Abweichung in Zeile: " + line);
                }
            }
        }
        if (checked == 0) {
            throw new IllegalStateException("Keine Referenzwerte gefunden");
        }
        System.out.println("Version 1.0 - Referenzwerte: " + checked + ", Abweichungen: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void checkVersion3() throws Exception {
        int checked = 0;
        int failed = 0;
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                CoreCompatibilityTest.class.getResourceAsStream("/v3-vectors.csv"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split(";", -1);
                String expected = "ERROR".equals(parts[2]) ? null : decode(parts[2]);
                String actual = PasswordModifierV3.modify(decode(parts[0]), decode(parts[1]));
                checked++;
                if (expected == null ? actual != null : !expected.equals(actual)) {
                    failed++;
                    System.out.println("Version 3.0 - Abweichung in Zeile: " + line);
                }
                if (actual != null && !hasAllClasses(actual)) {
                    failed++;
                    System.out.println("Version 3.0 - Zeichenklassen fehlen in Zeile: " + line);
                }
            }
        }
        if (checked == 0) {
            throw new IllegalStateException("Keine Testwerte fuer Version 3.0 gefunden");
        }

        // Eigene PBKDF2-Umsetzung muss bei ASCII exakt dem JDK entsprechen.
        byte[] own = PasswordModifierV3.pbkdf2Sha256("passwd".getBytes(StandardCharsets.UTF_8),
                "salt".getBytes(StandardCharsets.UTF_8), 4096);
        byte[] jdk = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(new PBEKeySpec("passwd".toCharArray(), "salt".getBytes(StandardCharsets.UTF_8), 4096, 256))
                .getEncoded();
        if (!java.util.Arrays.equals(own, jdk)) {
            failed++;
            System.out.println("Version 3.0 - PBKDF2 weicht vom JDK ab");
        }

        // Zusammengesetzte und zerlegte Umlaute (Windows vs. Android-Tastatur) muessen gleich rechnen.
        String composed = PasswordModifierV3.modify("P\u00e4sswort", "m\u00fcller");
        String decomposed = PasswordModifierV3.modify("Pa\u0308sswort", "mu\u0308ller");
        if (composed == null || !composed.equals(decomposed)) {
            failed++;
            System.out.println("Version 3.0 - Unicode-Normalisierung uneinheitlich");
        }

        System.out.println("Version 3.0 - Testwerte: " + checked + ", Fehler: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }

    private static boolean hasAllClasses(String value) {
        boolean lower = false;
        boolean upper = false;
        boolean digit = false;
        boolean special = false;
        for (char c : value.toCharArray()) {
            if (c >= 'a' && c <= 'z') {
                lower = true;
            } else if (c >= 'A' && c <= 'Z') {
                upper = true;
            } else if (c >= '0' && c <= '9') {
                digit = true;
            } else {
                special = true;
            }
        }
        return value.length() == PasswordModifierV3.LENGTH && lower && upper && digit && special;
    }
}
