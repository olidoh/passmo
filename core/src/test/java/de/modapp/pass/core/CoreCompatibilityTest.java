package de.modapp.pass.core;

import de.modapp.pass.core.PasswordModifier.Algorithm;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Prueft den Rechenkern gegen Referenzwerte, die mit dem Original-JAR 2.3.2 erzeugt wurden.
 * Laeuft ohne Testbibliothek, damit er auch ohne Android-Werkzeuge ausfuehrbar ist.
 */
public final class CoreCompatibilityTest {

    private static String decode(String value) {
        return new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8);
    }

    public static void main(String[] args) throws Exception {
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
                Algorithm algorithm = Algorithm.valueOf(parts[0]);
                String password = decode(parts[1]);
                String modifier = decode(parts[2]);
                String expected = "ERROR".equals(parts[3]) ? null : decode(parts[3]);
                String actual = PasswordModifier.modify(password, modifier, algorithm);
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
        System.out.println("Referenzwerte: " + checked + ", Abweichungen: " + failed);
        if (failed > 0) {
            System.exit(1);
        }
    }
}
