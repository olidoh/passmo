import de.modapp.pass.core.PasswordModifier;
import de.modapp.pass.core.PasswordModifier.Algorithm;
import java.io.PrintWriter;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.util.Base64;
import java.util.Random;

/**
 * Vergleicht den neuen Rechenkern mit den unveraenderten Klassen aus dem Original-JAR.
 * Aufruf: OriginalComparison <anzahl> <referenzdatei>
 *
 * Verwendet zufaellige Testeingaben. Echte Passwoerter werden hier nie benoetigt.
 */
public class OriginalComparison {
    private static final String ASCII;
    private static final String MOD_CHARS = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789_";

    static {
        StringBuilder sb = new StringBuilder();
        for (char c = 32; c < 127; c++) {
            sb.append(c);
        }
        sb.append("äöüÄÖÜß€§°");
        ASCII = sb.toString();
    }

    private static String randomString(Random r, String alphabet, int max, int min) {
        int n = min + r.nextInt(max - min + 1);
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) {
            sb.append(alphabet.charAt(r.nextInt(alphabet.length())));
        }
        return sb.toString();
    }

    /** Fuehrt den unveraenderten Originalcode aus. null bedeutet Fehler oder Absturz. */
    private static String original(Method change, String pw, String mod) throws Exception {
        Gui gui = new Gui();
        gui.fldModifizierer.setText(mod);
        Object logic = Class.forName("ModificatorLogic").getConstructor(Gui.class).newInstance(gui);
        Object modi = Class.forName("Modifizierer").getConstructor(Gui.class).newInstance(gui);
        int value = (Integer) modi.getClass().getMethod("getModifizierer").invoke(modi);
        if (value == -1) {
            return null;
        }
        java.lang.reflect.Field f = logic.getClass().getDeclaredField("modi");
        f.setAccessible(true);
        f.set(logic, modi);
        try {
            return (String) change.invoke(logic, pw);
        } catch (java.lang.reflect.InvocationTargetException e) {
            return null;
        }
    }

    private static String b64(String s) {
        return Base64.getEncoder().encodeToString(s.getBytes(StandardCharsets.UTF_8));
    }

    public static void main(String[] args) throws Exception {
        long count = Long.parseLong(args[0]);
        Method change = Class.forName("ModificatorLogic").getDeclaredMethod("change", String.class);
        change.setAccessible(true);
        Random r = new Random(20261031L);
        long mismatches = 0, errors = 0, nullLiterals = 0;
        try (PrintWriter vectors = new PrintWriter(Files.newBufferedWriter(Paths.get(args[1]), StandardCharsets.UTF_8))) {
            vectors.println("# algorithmus;passwort(base64);modifizierer(base64);ergebnis(base64 oder ERROR)");
            vectors.println("# Mit tools/compat aus dem Original-JAR 2.3.2 erzeugt. Zufallsdaten, keine echten Passwoerter.");
            for (long i = 0; i < count; i++) {
                int version = r.nextBoolean() ? 1 : 2;
                Gui.version = version;
                Algorithm alg = version == 2 ? Algorithm.V2 : Algorithm.V1;
                String pw = randomString(r, ASCII, 24, 0);
                String mod;
                switch (r.nextInt(5)) {
                    case 0: mod = randomString(r, "_aA", 6, 1); break;      // Wert 0 und kleine Werte
                    case 1: mod = randomString(r, "0123456789", 8, 1); break; // Reset-Fall
                    case 2: mod = randomString(r, ASCII, 8, 0); break;      // ungueltige Zeichen
                    default: mod = randomString(r, MOD_CHARS, 16, 1); break;
                }
                String expected = original(change, pw, mod);
                String actual = PasswordModifier.modify(pw, mod, alg);
                boolean invalidOnlyOnDesktop = expected == null && actual != null
                        && mod.chars().anyMatch(c -> c > 126);
                if (expected == null) {
                    errors++;
                } else if (expected.contains("null")) {
                    nullLiterals++;
                }
                if (!invalidOnlyOnDesktop && !java.util.Objects.equals(expected, actual)) {
                    if (mismatches++ < 20) {
                        System.out.printf("ABWEICHUNG v%d mod=[%s] pw=[%s] original=[%s] neu=[%s]%n", version, mod, pw, expected, actual);
                    }
                }
                if (i < 5000 && !invalidOnlyOnDesktop) {
                    vectors.println((alg == Algorithm.V1 ? "V1" : "V2") + ";" + b64(pw) + ";" + b64(mod) + ";" + (expected == null ? "ERROR" : b64(expected)));
                }
            }
        }
        System.out.printf("Vergleiche: %d, Abweichungen: %d (davon im Original Fehler/Absturz: %d, mit Literal null: %d)%n", count, mismatches, errors, nullLiterals);
        if (mismatches > 0) {
            System.exit(1);
        }
    }
}
