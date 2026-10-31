package de.modapp.pass.desktop;

import de.modapp.pass.core.PasswordModifier;
import de.modapp.pass.core.PasswordModifier.Algorithm;
import java.awt.Desktop;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionListener;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Properties;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;

/** Windows-Oberflaeche des Passwort Modifizierers. */
public final class PassMoDesktop extends JFrame {

    private static final String VERSION = "3.0.0";
    private static final String KEY_TIME_TO_RESET = "timeToReset";
    private static final String KEY_VERSION_ALG = "versionAlg";
    private static final char ECHO = '•';
    private static final String DONATE_URL = "https://www.paypal.com/cgi-bin/webscr?cmd=_donations"
            + "&business=mail%40oliver%2ddohrenbusch%2ede&lc=US&item_name=Marc%2dOliver%20Dohrenbusch"
            + "&amount=0%2e50&currency_code=EUR&no_note=0&bn=PP%2dDonationsBF%3abtn_donateCC_LG%2egif%3aNonHostedGuest";

    private final JPasswordField password = new JPasswordField(24);
    private final JPasswordField modifier = new JPasswordField(24);
    private final JPasswordField result = new JPasswordField(24);
    private final JCheckBox showPassword = new JCheckBox("anzeigen");
    private final JCheckBox showModifier = new JCheckBox("anzeigen");
    private final JCheckBox showResult = new JCheckBox("anzeigen");
    private final JLabel signCount = new JLabel(" ");
    private final JLabel algorithmLabel = new JLabel();
    private final Properties settings = new Properties();
    private final Path settingsFile = settingsDirectory().resolve("prop.properties");
    private Timer clipboardTimer;

    private PassMoDesktop() {
        super("Passwort Modifizierer");
        loadSettings();
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setJMenuBar(buildMenu());
        setContentPane(buildContent());
        updateAlgorithmLabel();
        loadIcon();
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(null);
    }

    private JPanel buildContent() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        addField(panel, 0, "Original Passwort", password, showPassword);
        addField(panel, 2, "Modifizierer (keine Sonderzeichen)", modifier, showModifier);
        addField(panel, 4, "Modifiziertes Passwort", result, showResult);
        result.setEditable(false);
        ActionListener run = e -> modify();
        password.addActionListener(run);
        modifier.addActionListener(run);

        panel.add(signCount, constraints(0, 6, 2));
        JPanel buttons = new JPanel();
        buttons.add(button("Start", run));
        buttons.add(button("Kopieren", e -> copy()));
        buttons.add(button("Clear", e -> clearAll()));
        buttons.add(button("3er-Blocks", e -> toggleBlocks()));
        buttons.add(button("Alle anzeigen/verbergen", e -> toggleAll()));
        panel.add(buttons, constraints(0, 7, 2));
        panel.add(algorithmLabel, constraints(0, 8, 2));
        return panel;
    }

    private void addField(JPanel panel, int row, String label, JPasswordField field, JCheckBox show) {
        panel.add(new JLabel(label), constraints(0, row, 2));
        field.setEchoChar(ECHO);
        GridBagConstraints c = constraints(0, row + 1, 1);
        c.weightx = 1;
        panel.add(field, c);
        panel.add(show, constraints(1, row + 1, 1));
        show.addItemListener(e -> field.setEchoChar(show.isSelected() ? (char) 0 : ECHO));
    }

    private static GridBagConstraints constraints(int x, int y, int width) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = x;
        c.gridy = y;
        c.gridwidth = width;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(3, 3, 3, 3);
        return c;
    }

    private static JButton button(String text, ActionListener listener) {
        JButton button = new JButton(text);
        button.addActionListener(listener);
        return button;
    }

    private JMenuBar buildMenu() {
        JMenuBar bar = new JMenuBar();

        JMenu time = new JMenu("Zwischenablage");
        ButtonGroup timeGroup = new ButtonGroup();
        String selected = settings.getProperty(KEY_TIME_TO_RESET, "10000");
        for (int seconds : new int[] {10, 15, 20, 30}) {
            String millis = Integer.toString(seconds * 1000);
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(seconds + " Sekunden", millis.equals(selected));
            item.addActionListener(e -> saveSetting(KEY_TIME_TO_RESET, millis));
            timeGroup.add(item);
            time.add(item);
        }
        bar.add(time);

        JMenu version = new JMenu("Version");
        ButtonGroup versionGroup = new ButtonGroup();
        for (int alg = 1; alg <= 2; alg++) {
            String value = Integer.toString(alg);
            boolean isSelected = value.equals(settings.getProperty(KEY_VERSION_ALG, "1"));
            JRadioButtonMenuItem item = new JRadioButtonMenuItem("Version " + alg + ".0", isSelected);
            item.addActionListener(e -> {
                saveSetting(KEY_VERSION_ALG, value);
                result.setText("");
                updateAlgorithmLabel();
            });
            versionGroup.add(item);
            version.add(item);
        }
        bar.add(version);

        JMenu help = new JMenu("Hilfe");
        JMenuItem info = new JMenuItem("Info");
        info.addActionListener(e -> JOptionPane.showMessageDialog(this,
                "Version " + VERSION + "\nCopyright by Marc-Oliver Dohrenbusch\nInfos und Hilfe: http://www.passmo.de",
                "Info", JOptionPane.INFORMATION_MESSAGE));
        help.add(info);
        JMenuItem donate = new JMenuItem("Spenden");
        donate.addActionListener(e -> openDonate());
        help.add(donate);
        bar.add(help);
        return bar;
    }

    private Algorithm algorithm() {
        return "2".equals(settings.getProperty(KEY_VERSION_ALG, "1")) ? Algorithm.V2 : Algorithm.V1;
    }

    private void updateAlgorithmLabel() {
        algorithmLabel.setText("Rechenweg: Version " + (algorithm() == Algorithm.V2 ? "2.0" : "1.0"));
    }

    private void modify() {
        String plain = new String(password.getPassword());
        String modified = plain.isEmpty() ? null
                : PasswordModifier.modify(plain, new String(modifier.getPassword()), algorithm());
        if (modified == null) {
            JOptionPane.showMessageDialog(this, "Fehler: Kein Passwort, kein Modifizierer oder Sonderzeichen!");
            return;
        }
        signCount.setText("Anzahl der Zeichen: " + plain.length());
        result.setText(modified);
    }

    private void copy() {
        String text = new String(result.getPassword());
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        clipboard.setContents(new StringSelection(text), null);
        if (clipboardTimer != null) {
            clipboardTimer.stop();
        }
        clipboardTimer = new Timer(clipboardDelay(), e -> clearClipboardIfUnchanged(text));
        clipboardTimer.setRepeats(false);
        clipboardTimer.start();
    }

    private int clipboardDelay() {
        try {
            return Integer.parseInt(settings.getProperty(KEY_TIME_TO_RESET, "10000"));
        } catch (NumberFormatException e) {
            return 10000;
        }
    }

    /** Laesst Inhalte stehen, die der Nutzer inzwischen selbst kopiert hat. */
    private static void clearClipboardIfUnchanged(String text) {
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        try {
            if (text.equals(clipboard.getData(DataFlavor.stringFlavor))) {
                clipboard.setContents(new StringSelection(""), null);
            }
        } catch (Exception e) {
            clipboard.setContents(new StringSelection(""), null);
        }
    }

    private void clearAll() {
        String current = new String(result.getPassword());
        password.setText("");
        modifier.setText("");
        result.setText("");
        signCount.setText(" ");
        clearClipboardIfUnchanged(current);
    }

    private void toggleBlocks() {
        String toggled = PasswordModifier.toggleBlocks(new String(result.getPassword()));
        if (toggled == null) {
            JOptionPane.showMessageDialog(this, "Kein mindestens 3-stelliges modifiziertes Passwort zur Blockdarstellung");
        } else {
            result.setText(toggled);
        }
    }

    private void toggleAll() {
        boolean show = !showPassword.isSelected();
        showPassword.setSelected(show);
        showModifier.setSelected(show);
        showResult.setSelected(show);
    }

    private void openDonate() {
        try {
            Desktop.getDesktop().browse(URI.create(DONATE_URL));
        } catch (IOException | UnsupportedOperationException e) {
            JOptionPane.showMessageDialog(this, "Der Browser konnte nicht geoeffnet werden.");
        }
    }

    private static Path settingsDirectory() {
        String appData = System.getenv("APPDATA");
        return (appData != null ? Paths.get(appData) : Paths.get(System.getProperty("user.home"))).resolve("PassMo");
    }

    private void loadSettings() {
        // Bis 2.3.2 lag die Datei im Arbeitsverzeichnis; beim ersten Start wird sie uebernommen.
        Path source = Files.exists(settingsFile) ? settingsFile : Paths.get("prop.properties");
        if (!Files.exists(source)) {
            return;
        }
        try (InputStream in = Files.newInputStream(source)) {
            settings.load(in);
        } catch (IOException e) {
            JOptionPane.showMessageDialog(null, "Einstellungen konnten nicht gelesen werden: " + e.getMessage());
        }
    }

    private void saveSetting(String key, String value) {
        settings.setProperty(key, value);
        try {
            Files.createDirectories(settingsFile.getParent());
            try (OutputStream out = Files.newOutputStream(settingsFile)) {
                settings.store(out, null);
            }
        } catch (IOException e) {
            JOptionPane.showMessageDialog(this, "Einstellungen konnten nicht gespeichert werden: " + e.getMessage());
        }
    }

    private void loadIcon() {
        try (InputStream in = PassMoDesktop.class.getResourceAsStream("/passmo.png")) {
            if (in != null) {
                setIconImage(ImageIO.read(in));
            }
        } catch (IOException ignored) {
            // Ohne Fenstersymbol bleibt die App voll nutzbar.
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (Exception ignored) {
                // Faellt auf das Java-Standardaussehen zurueck.
            }
            new PassMoDesktop().setVisible(true);
        });
    }
}
