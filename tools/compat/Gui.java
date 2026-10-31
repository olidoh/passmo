import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Attrappe der Original-Oberflaeche. Sie liegt beim Vergleich VOR dem Original-JAR im
 * Classpath, damit dessen unveraenderte Rechenklassen ohne Fenster laufen koennen.
 */
public class Gui extends javax.swing.JFrame {
    static int version = 1;
    JPasswordField fldOPassword = new JPasswordField();
    JPasswordField fldModifizierer = new JPasswordField();
    JPasswordField fldModifiziertesPassword = new JPasswordField();
    JTextField fldCountSign = new JTextField();

    public static int getVersion() {
        return version;
    }

    @Override
    public void pack() {
    }
}
