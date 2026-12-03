package de.modapp.pass.desktop;

import de.modapp.pass.core.PasswordModifier;
import de.modapp.pass.core.PasswordModifierV3;
import java.awt.Component;
import java.awt.Container;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionListener;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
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
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.UIManager;

/** Windows-Oberflaeche des Passwort Modifizierers. */
public final class PassMoDesktop extends JFrame {

    /** Kommt aus version.properties, die build-windows.ps1 beim Bauen anlegt. */
    private static final String VERSION = readVersion();
    private static final String KEY_TIME_TO_RESET = "timeToReset";
    /**
     * Gewaehlter Rechenweg ("1" oder "3"). Bewusst ein neuer Schluessel: Der alte Schluessel
     * "versionAlg" konnte "2" fuer den entfernten Rechenweg 2.0 enthalten und darf nicht auf 3.0 fuehren.
     */
    private static final String KEY_RECHENWEG = "rechenweg";
    private static final char ECHO = '•';
    private static final String BASE_FONT = "passmo.baseFont";
    private static final int BASE_GAP = 3;
    private static final int BASE_BORDER = 12;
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
    private final JLabel status = new JLabel(" ");
    private final JLabel rechenwegLabel = new JLabel(" ");
    private final JButton startButton = new JButton("Start");
    private boolean calculating;
    private final Properties settings = new Properties();
    private final Path settingsFile = settingsDirectory().resolve("prop.properties");
    private Timer clipboardTimer;
    private Dimension baseSize;
    private JPanel content;
    private final Timer rescale = new Timer(80, e -> applyScale());

    private PassMoDesktop() {
        super("Passwort Modifizierer");
        loadSettings();
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setJMenuBar(buildMenu());
        content = buildContent();
        setContentPane(content);
        updateRechenwegLabel();
        loadIcon();
        pack();
        baseSize = getSize();
        setMinimumSize(baseSize);
        setLocationRelativeTo(null);
        getRootPane().registerKeyboardAction(e -> copy(),
                KeyStroke.getKeyStroke(KeyEvent.VK_C, InputEvent.ALT_DOWN_MASK), JComponent.WHEN_IN_FOCUSED_WINDOW);
        rescale.setRepeats(false);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                rescale.restart();
            }
        });
    }

    /** Vergroessert die Schrift im gleichen Verhaeltnis wie das Fenster, nie kleiner als beim Start. */
    private void applyScale() {
        float factor = Math.max(1f, Math.min(
                getWidth() / (float) baseSize.width, getHeight() / (float) baseSize.height));
        scaleFonts(getContentPane(), factor);
        scaleSpacing(content, factor);
        getContentPane().revalidate();
        getContentPane().repaint();
    }

    /** Abstaende zwischen den Feldern und Rand wachsen mit, damit die Maske das Fenster ausfuellt. */
    private static void scaleSpacing(JPanel panel, float factor) {
        GridBagLayout layout = (GridBagLayout) panel.getLayout();
        for (Component child : panel.getComponents()) {
            GridBagConstraints c = layout.getConstraints(child);
            int gap = Math.round(BASE_GAP * factor);
            c.insets = new Insets(gap, gap, gap, gap);
            layout.setConstraints(child, c);
        }
        int border = Math.round(BASE_BORDER * factor);
        panel.setBorder(BorderFactory.createEmptyBorder(border, border, border, border));
    }

    private static void scaleFonts(Container container, float factor) {
        for (Component child : container.getComponents()) {
            if (child instanceof JComponent) {
                JComponent component = (JComponent) child;
                Font base = (Font) component.getClientProperty(BASE_FONT);
                if (base == null && component.getFont() != null) {
                    base = component.getFont();
                    component.putClientProperty(BASE_FONT, base);
                }
                if (base != null) {
                    component.setFont(base.deriveFont(base.getSize2D() * factor));
                }
            }
            if (child instanceof Container) {
                scaleFonts((Container) child, factor);
            }
        }
    }

    private JPanel buildContent() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createEmptyBorder(BASE_BORDER, BASE_BORDER, BASE_BORDER, BASE_BORDER));
        addField(panel, 0, "Original Passwort", password, showPassword);
        addField(panel, 2, "Modifizierer (keine Sonderzeichen)", modifier, showModifier);
        addField(panel, 4, "Modifiziertes Passwort", result, showResult);
        result.setEditable(false);
        ActionListener run = e -> modify();
        password.addActionListener(run);
        modifier.addActionListener(run);

        panel.add(signCount, constraints(0, 6, 2));
        JPanel buttons = new JPanel();
        startButton.addActionListener(run);
        buttons.add(startButton);
        JButton copyButton = button("Kopieren (Alt+C)", e -> copy());
        copyButton.setToolTipText("Modifiziertes Passwort in die Zwischenablage kopieren");
        buttons.add(copyButton);
        buttons.add(button("Clear", e -> clearAll()));
        buttons.add(button("3er-Blocks", e -> toggleBlocks()));
        buttons.add(button("Alle anzeigen/verbergen", e -> toggleAll()));
        panel.add(buttons, constraints(0, 7, 2));
        panel.add(status, constraints(0, 8, 2));
        panel.add(rechenwegLabel, constraints(0, 9, 2));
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
        c.insets = new Insets(BASE_GAP, BASE_GAP, BASE_GAP, BASE_GAP);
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

        JMenu rechenweg = new JMenu("Rechenweg");
        ButtonGroup rechenwegGroup = new ButtonGroup();
        String[][] choices = {{"1", "Version 1.0 (bisherige Passwoerter)"}, {"3", "Version 3.0 (sicher)"}};
        for (String[] choice : choices) {
            JRadioButtonMenuItem item = new JRadioButtonMenuItem(choice[1], choice[0].equals(rechenwegSetting()));
            item.addActionListener(e -> {
                saveSetting(KEY_RECHENWEG, choice[0]);
                result.setText("");
                signCount.setText(" ");
                updateRechenwegLabel();
            });
            rechenwegGroup.add(item);
            rechenweg.add(item);
        }
        bar.add(rechenweg);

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

    private String rechenwegSetting() {
        return "3".equals(settings.getProperty(KEY_RECHENWEG, "1")) ? "3" : "1";
    }

    private boolean isVersion3() {
        return "3".equals(rechenwegSetting());
    }

    private void updateRechenwegLabel() {
        rechenwegLabel.setText(isVersion3()
                ? "Rechenweg: Version 3.0 (sicher, 16 Zeichen)"
                : "Rechenweg: Version 1.0 (bisherige Passwoerter)");
    }

    private void modify() {
        modify(null);
    }

    /** Berechnet das Ergebnis; Version 3.0 rechnet im Hintergrund, danach laeuft {@code then}. */
    private void modify(Runnable then) {
        if (calculating) {
            return;
        }
        String plain = new String(password.getPassword());
        String mod = new String(modifier.getPassword());
        if (plain.isEmpty()) {
            showModifyError();
            return;
        }
        if (!isVersion3()) {
            showResult(PasswordModifier.modify(plain, mod), plain.length(), then);
            return;
        }
        calculating = true;
        startButton.setEnabled(false);
        status.setText("Berechne ...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return PasswordModifierV3.modify(plain, mod);
            }

            @Override
            protected void done() {
                calculating = false;
                startButton.setEnabled(true);
                status.setText(" ");
                String modified;
                try {
                    modified = get();
                } catch (Exception e) {
                    modified = null;
                }
                // Wurde waehrenddessen geleert, etwas geaendert oder der Rechenweg gewechselt, Ergebnis verwerfen.
                if (!isVersion3() || !plain.equals(new String(password.getPassword()))
                        || !mod.equals(new String(modifier.getPassword()))) {
                    return;
                }
                showResult(modified, modified == null ? 0 : modified.length(), then);
            }
        }.execute();
    }

    private void showResult(String modified, int count, Runnable then) {
        if (modified == null) {
            showModifyError();
            return;
        }
        signCount.setText("Anzahl der Zeichen: " + count);
        result.setText(modified);
        if (then != null) {
            then.run();
        }
    }

    private void showModifyError() {
        JOptionPane.showMessageDialog(this, "Fehler: Kein Passwort, kein Modifizierer oder Sonderzeichen!");
    }

    private void copy() {
        if (result.getPassword().length == 0) {
            if (password.getPassword().length == 0) {
                return;
            }
            modify(this::copyResult);
            return;
        }
        copyResult();
    }

    private void copyResult() {
        String text = new String(result.getPassword());
        if (text.isEmpty()) {
            return;
        }
        Clipboard clipboard = Toolkit.getDefaultToolkit().getSystemClipboard();
        clipboard.setContents(new StringSelection(text), null);
        if (clipboardTimer != null) {
            clipboardTimer.stop();
        }
        status.setText("Kopiert, die Zwischenablage wird nach " + clipboardDelay() / 1000 + " Sekunden geleert.");
        clipboardTimer = new Timer(clipboardDelay(), e -> {
            clearClipboardIfUnchanged(text);
            status.setText(" ");
        });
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
        status.setText(" ");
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

    private static String readVersion() {
        try (InputStream in = PassMoDesktop.class.getResourceAsStream("/version.properties")) {
            if (in != null) {
                Properties props = new Properties();
                props.load(in);
                return props.getProperty("version", "unbekannt");
            }
        } catch (IOException ignored) {
            // Ohne Datei zeigt Info "unbekannt" an.
        }
        return "unbekannt";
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
