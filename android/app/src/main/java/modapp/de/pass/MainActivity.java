package modapp.de.pass;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.ClipData;
import android.content.ClipDescription;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Rect;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.text.method.PasswordTransformationMethod;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewParent;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import de.modapp.pass.core.PasswordModifier;
import de.modapp.pass.core.PasswordModifierV3;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Hauptansicht. Klassen- und Paketname bleiben wie in Version 4.1.1, weil Android daraus
 * den Namen der Einstellungsdatei bildet. So bleiben die Einstellungen beim Update erhalten.
 */
public class MainActivity extends AppCompatActivity {

    private static final String PREF_CLEAR_FIELDS = "BOOL_SP_FELDER_LEERE_JA_NEIN";
    private static final String PREF_TIME_TO_RESET = "timeToReset";
    /**
     * Gewaehlter Rechenweg (1 oder 3). Bewusst ein neuer Schluessel: Der alte Schluessel
     * "oldNewVersion" stand fuer den entfernten Rechenweg 2.0 und darf nicht auf 3.0 fuehren.
     */
    private static final String PREF_RECHENWEG = "rechenweg";
    private static final String[] OBSOLETE_PLAINTEXT_PREFS = {
            "textfieldPasswort", "textfieldModifizierer", "textfieldModifiziertesPass"
    };
    private static final long AUTO_CLEAR_MILLIS = 300_000L;
    private static final String CHANNEL_REMINDER = "reminder";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private boolean calculating;
    private Button startButton;
    private Toolbar toolbar;
    private final Runnable autoClear = this::clearFields;
    private final Runnable sessionClear = PasswordSession::clear;
    private final Runnable reminder = this::showReminder;
    private Runnable clipboardReset;
    private SharedPreferences prefs;
    private EditText password;
    private EditText modifier;
    private EditText result;
    private TextView signCount;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.setDecorFitsSystemWindows(getWindow(), false);
        setContentView(R.layout.activity_main);
        toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        WindowCompat.getInsetsController(getWindow(), toolbar).setAppearanceLightStatusBars(false);
        applyWindowInsets(toolbar);
        prefs = getPreferences(MODE_PRIVATE);
        removeObsoletePlaintext();

        password = findViewById(R.id.password);
        modifier = findViewById(R.id.modifier);
        result = findViewById(R.id.result);
        signCount = findViewById(R.id.sign_count);

        startButton = findViewById(R.id.button_start);
        startButton.setOnClickListener(v -> modify());
        updateRechenwegSubtitle();
        ((Button) findViewById(R.id.button_copy)).setOnClickListener(v -> copy());
        ((Button) findViewById(R.id.button_clear)).setOnClickListener(v -> clearFields());
        ((Button) findViewById(R.id.button_block)).setOnClickListener(v -> toggleBlocks());
    }

    /** Version 4.1.1 legte die Feldinhalte im Klartext in den Einstellungen ab. */
    private void removeObsoletePlaintext() {
        SharedPreferences.Editor editor = prefs.edit();
        for (String key : OBSOLETE_PLAINTEXT_PREFS) {
            editor.remove(key);
        }
        editor.apply();
    }

    /**
     * Ab Android 15 reicht die App bis unter die Systemleisten; hier wird der Abstand gesetzt.
     * Die Tastatur verkleinert den Scrollbereich, damit sich verdeckte Felder hochscrollen lassen.
     */
    private void applyWindowInsets(Toolbar toolbar) {
        ScrollView scroll = findViewById(R.id.scroll);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root), (view, windowInsets) -> {
            Insets bars = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            Insets ime = windowInsets.getInsets(WindowInsetsCompat.Type.ime());
            toolbar.setPadding(bars.left, bars.top, bars.right, 0);
            view.setPadding(0, 0, 0, Math.max(bars.bottom, ime.bottom));
            scroll.setPadding(bars.left, 0, bars.right, 0);
            return windowInsets;
        });
        // Geht die Tastatur auf, wird der Scrollbereich kleiner: aktives Feld wieder ins Bild holen.
        scroll.addOnLayoutChangeListener((v, left, top, right, bottom,
                oldLeft, oldTop, oldRight, oldBottom) -> {
            if (bottom - top != oldBottom - oldTop) {
                scroll.post(() -> showFocusedField(scroll));
            }
        });
        scroll.getViewTreeObserver().addOnGlobalFocusChangeListener(
                (oldFocus, newFocus) -> scroll.post(() -> showFocusedField(scroll)));
    }

    /** Scrollt so, dass das ganze Eingabefeld samt Rahmen und Beschriftung sichtbar ist. */
    private void showFocusedField(ScrollView scroll) {
        View focus = getCurrentFocus();
        if (focus == null || !isInside(focus, scroll)) {
            return;
        }
        View target = focus;
        for (ViewParent p = focus.getParent(); p instanceof View && p != scroll; p = p.getParent()) {
            if (p instanceof TextInputLayout) {
                target = (View) p;
                break;
            }
        }
        Rect rect = new Rect();
        target.getDrawingRect(rect);
        scroll.offsetDescendantRectToMyCoords(target, rect);
        int margin = Math.round(16 * getResources().getDisplayMetrics().density);
        int visible = scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom();
        int y = scroll.getScrollY();
        if (rect.bottom + margin > y + visible) {
            y = rect.bottom + margin - visible;
        }
        if (rect.top - margin < y) {
            y = rect.top - margin;
        }
        y = Math.max(0, y);
        if (y != scroll.getScrollY()) {
            scroll.smoothScrollTo(0, y);
        }
    }

    private static boolean isInside(View view, View ancestor) {
        for (ViewParent p = view.getParent(); p instanceof View; p = p.getParent()) {
            if (p == ancestor) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected void onResume() {
        super.onResume();
        PasswordSession.activityVisible = true;
        handler.removeCallbacks(reminder);
    }

    @Override
    protected void onPause() {
        super.onPause();
        PasswordSession.activityVisible = false;
        if (!clearFieldsEnabled() && password.length() > 0) {
            handler.postDelayed(reminder, AUTO_CLEAR_MILLIS);
        }
    }

    private boolean clearFieldsEnabled() {
        return prefs.getBoolean(PREF_CLEAR_FIELDS, true);
    }

    private boolean isVersion3() {
        return prefs.getInt(PREF_RECHENWEG, 1) == 3;
    }

    private void updateRechenwegSubtitle() {
        toolbar.setSubtitle(isVersion3() ? R.string.rechenweg_aktiv_v3 : R.string.rechenweg_aktiv_v1);
    }

    private void modify() {
        if (calculating) {
            return;
        }
        String plain = password.getText().toString();
        String mod = modifier.getText().toString();
        if (!isVersion3()) {
            showResult(PasswordModifier.modify(plain, mod), plain.length());
            return;
        }
        // Version 3.0 rechnet bewusst langsam (PBKDF2) und laeuft deshalb im Hintergrund.
        calculating = true;
        startButton.setEnabled(false);
        startButton.setText(R.string.berechne);
        worker.execute(() -> {
            String modified = PasswordModifierV3.modify(plain, mod);
            handler.post(() -> {
                calculating = false;
                startButton.setEnabled(true);
                startButton.setText(R.string.btnModifzieren);
                // Wurde waehrenddessen geleert, etwas geaendert oder der Rechenweg gewechselt, Ergebnis verwerfen.
                if (isFinishing() || !isVersion3() || !plain.equals(password.getText().toString())
                        || !mod.equals(modifier.getText().toString())) {
                    return;
                }
                showResult(modified, modified == null ? 0 : modified.length());
            });
        });
    }

    private void showResult(String modified, int count) {
        if (modified == null) {
            Toast.makeText(this, R.string.fehlerKeinModifiziererSonderzeichen, Toast.LENGTH_LONG).show();
            return;
        }
        signCount.setText(String.valueOf(count));
        result.setText(modified);
        PasswordSession.modifiedPassword = modified;
        handler.removeCallbacks(autoClear);
        handler.removeCallbacks(sessionClear);
        handler.postDelayed(sessionClear, AUTO_CLEAR_MILLIS);
        if (clearFieldsEnabled()) {
            handler.postDelayed(autoClear, AUTO_CLEAR_MILLIS);
        }
    }

    private void copy() {
        // Android entfernt seit jeher Leerzeichen beim Kopieren, Windows nicht.
        String text = result.getText().toString().replace(" ", "");
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("simple_text", text);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PersistableBundle extras = new PersistableBundle();
            extras.putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true);
            clip.getDescription().setExtras(extras);
        }
        clipboard.setPrimaryClip(clip);
        int millis = prefs.getInt(PREF_TIME_TO_RESET, 10000);
        Toast.makeText(this, getString(R.string.copied_for, millis / 1000), Toast.LENGTH_LONG).show();
        if (clipboardReset != null) {
            handler.removeCallbacks(clipboardReset);
        }
        clipboardReset = () -> clearClipboard(clipboard);
        handler.postDelayed(clipboardReset, millis);
    }

    private static void clearClipboard(ClipboardManager clipboard) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            clipboard.clearPrimaryClip();
        } else {
            clipboard.setPrimaryClip(ClipData.newPlainText("", ""));
        }
    }

    private void clearFields() {
        password.setText("");
        modifier.setText("");
        result.setText("");
        signCount.setText("");
        PasswordSession.clear();
    }

    private void toggleBlocks() {
        String toggled = PasswordModifier.toggleBlocks(result.getText().toString());
        if (toggled == null) {
            Toast.makeText(this, R.string.block_too_short, Toast.LENGTH_LONG).show();
        } else {
            result.setText(toggled);
        }
    }

    private void toggleAll() {
        boolean hide = !(password.getTransformationMethod() instanceof PasswordTransformationMethod);
        setHidden(R.id.password_layout, password, hide);
        setHidden(R.id.modifier_layout, modifier, hide);
        setHidden(R.id.result_layout, result, hide);
    }

    private void setHidden(int layoutId, EditText field, boolean hide) {
        field.setTransformationMethod(hide ? PasswordTransformationMethod.getInstance() : null);
        ((TextInputLayout) findViewById(layoutId)).refreshEndIconDrawableState();
    }

    private void showReminder() {
        NotificationManager manager = getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL_REMINDER,
                    getString(R.string.notHinweis), NotificationManager.IMPORTANCE_DEFAULT));
        }
        Intent intent = new Intent(this, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pending = PendingIntent.getActivity(this, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        manager.notify(1, new NotificationCompat.Builder(this, CHANNEL_REMINDER)
                .setContentTitle(getString(R.string.notHinweis))
                .setContentText(getString(R.string.notClearNutzen))
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentIntent(pending)
                .setAutoCancel(true)
                .build());
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu, menu);
        menu.findItem(clearFieldsEnabled() ? R.id.clear_on : R.id.clear_off).setChecked(true);
        int time;
        switch (prefs.getInt(PREF_TIME_TO_RESET, 10000)) {
            case 15000: time = R.id.sec15; break;
            case 20000: time = R.id.sec20; break;
            case 30000: time = R.id.sec30; break;
            default: time = R.id.sec10; break;
        }
        menu.findItem(time).setChecked(true);
        menu.findItem(isVersion3() ? R.id.rechenweg_v3 : R.id.rechenweg_v1).setChecked(true);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.clear_on || id == R.id.clear_off) {
            prefs.edit().putBoolean(PREF_CLEAR_FIELDS, id == R.id.clear_on).apply();
            item.setChecked(true);
            if (id == R.id.clear_off) {
                handler.removeCallbacks(autoClear);
                requestReminderPermission();
            }
        } else if (id == R.id.sec10 || id == R.id.sec15 || id == R.id.sec20 || id == R.id.sec30) {
            int millis = id == R.id.sec10 ? 10000 : id == R.id.sec15 ? 15000 : id == R.id.sec20 ? 20000 : 30000;
            prefs.edit().putInt(PREF_TIME_TO_RESET, millis).apply();
            item.setChecked(true);
        } else if (id == R.id.rechenweg_v1 || id == R.id.rechenweg_v3) {
            prefs.edit().putInt(PREF_RECHENWEG, id == R.id.rechenweg_v3 ? 3 : 1).apply();
            item.setChecked(true);
            result.setText("");
            signCount.setText("");
            PasswordSession.clear();
            updateRechenwegSubtitle();
        } else if (id == R.id.show_hide_all) {
            toggleAll();
        } else if (id == R.id.anleitung) {
            openManual();
        } else if (id == R.id.info) {
            showInfo();
        } else if (id == R.id.exit) {
            clearFields();
            finish();
        } else {
            return super.onOptionsItemSelected(item);
        }
        return true;
    }

    /** Anleitung auf der Projektseite im Browser öffnen. */
    private void openManual() {
        try {
            startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW,
                    android.net.Uri.parse("https://olidoh.github.io/passmo/")));
        } catch (android.content.ActivityNotFoundException ignored) {
        }
    }

    private void showInfo() {
        String name = "?";
        long code = 0;
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            name = info.versionName;
            code = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P ? info.getLongVersionCode() : info.versionCode;
        } catch (PackageManager.NameNotFoundException ignored) {
            // Die eigene App ist immer installiert.
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.app_name)
                .setMessage(getString(R.string.info_text, name, code))
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void requestReminderPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requestPermissions(new String[] {Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(reminder);
        handler.removeCallbacks(autoClear);
        handler.removeCallbacks(sessionClear);
        worker.shutdownNow();
    }
}
