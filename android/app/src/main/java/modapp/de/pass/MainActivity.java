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
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PersistableBundle;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import de.modapp.pass.core.PasswordModifier;
import de.modapp.pass.core.PasswordModifier.Algorithm;

/**
 * Hauptansicht. Klassen- und Paketname bleiben wie in Version 4.1.1, weil Android daraus
 * den Namen der Einstellungsdatei bildet. So bleibt die Wahl Version 1.0/2.0 beim Update erhalten.
 */
public class MainActivity extends AppCompatActivity {

    private static final String PREF_VERSION = "oldNewVersion";
    private static final String PREF_CLEAR_FIELDS = "BOOL_SP_FELDER_LEERE_JA_NEIN";
    private static final String PREF_TIME_TO_RESET = "timeToReset";
    private static final String[] OBSOLETE_PLAINTEXT_PREFS = {
            "textfieldPasswort", "textfieldModifizierer", "textfieldModifiziertesPass"
    };
    private static final long AUTO_CLEAR_MILLIS = 300_000L;
    private static final String CHANNEL_REMINDER = "reminder";
    private static final int HIDDEN = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD;
    private static final int VISIBLE = InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoClear = this::clearFields;
    private final Runnable sessionClear = PasswordSession::clear;
    private final Runnable reminder = this::showReminder;
    private Runnable clipboardReset;
    private SharedPreferences prefs;
    private EditText password;
    private EditText modifier;
    private EditText result;
    private TextView signCount;
    private CheckBox hidePassword;
    private CheckBox hideModifier;
    private CheckBox hideResult;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        setSupportActionBar((Toolbar) findViewById(R.id.toolbar));
        prefs = getPreferences(MODE_PRIVATE);
        removeObsoletePlaintext();

        password = findViewById(R.id.password);
        modifier = findViewById(R.id.modifier);
        result = findViewById(R.id.result);
        signCount = findViewById(R.id.sign_count);
        hidePassword = bindHideBox(R.id.hide_password, password);
        hideModifier = bindHideBox(R.id.hide_modifier, modifier);
        hideResult = bindHideBox(R.id.hide_result, result);

        ((Button) findViewById(R.id.button_start)).setOnClickListener(v -> modify());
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

    private CheckBox bindHideBox(int id, EditText field) {
        CheckBox box = findViewById(id);
        box.setOnCheckedChangeListener((view, hidden) -> {
            field.setInputType(hidden ? HIDDEN : VISIBLE);
            field.setSelection(field.length());
        });
        return box;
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

    private Algorithm algorithm() {
        return prefs.getBoolean(PREF_VERSION, false) ? Algorithm.V2 : Algorithm.V1;
    }

    private void modify() {
        String plain = password.getText().toString();
        String modified = PasswordModifier.modify(plain, modifier.getText().toString(), algorithm());
        if (modified == null) {
            Toast.makeText(this, R.string.fehlerKeinModifiziererSonderzeichen, Toast.LENGTH_LONG).show();
            return;
        }
        signCount.setText(String.valueOf(plain.length()));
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
        boolean hide = !hidePassword.isChecked();
        hidePassword.setChecked(hide);
        hideModifier.setChecked(hide);
        hideResult.setChecked(hide);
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
        menu.findItem(algorithm() == Algorithm.V2 ? R.id.version_new : R.id.version_old).setChecked(true);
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
        } else if (id == R.id.version_old || id == R.id.version_new) {
            prefs.edit().putBoolean(PREF_VERSION, id == R.id.version_new).apply();
            item.setChecked(true);
            result.setText("");
            PasswordSession.clear();
        } else if (id == R.id.show_hide_all) {
            toggleAll();
        } else if (id == R.id.exit) {
            clearFields();
            finish();
        } else {
            return super.onOptionsItemSelected(item);
        }
        return true;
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
    }
}
