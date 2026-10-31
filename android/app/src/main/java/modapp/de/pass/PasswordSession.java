package modapp.de.pass;

/** Verbindung zwischen App und PassMo-Tastatur. Liegt nur im Arbeitsspeicher. */
public final class PasswordSession {

    public static volatile String modifiedPassword;
    public static volatile boolean activityVisible;

    private PasswordSession() {
    }

    public static void clear() {
        modifiedPassword = null;
    }
}
