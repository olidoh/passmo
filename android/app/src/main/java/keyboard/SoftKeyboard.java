package keyboard;

import android.content.Intent;
import android.inputmethodservice.InputMethodService;
import android.inputmethodservice.Keyboard;
import android.inputmethodservice.KeyboardView;
import android.os.IBinder;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.InputConnection;
import android.view.inputmethod.InputMethodManager;
import android.widget.Toast;
import modapp.de.pass.MainActivity;
import modapp.de.pass.PasswordSession;
import modapp.de.pass.R;

/**
 * PassMo-Tastatur. Der Dienstname bleibt wie in Version 4.1.1, damit die Tastatur nach dem
 * Update aktiviert bleibt. Die fruehere Wortvorschlagsleiste entfaellt bewusst: Passwoerter
 * gehoeren nicht in eine Rechtschreibpruefung.
 */
public class SoftKeyboard extends InputMethodService implements KeyboardView.OnKeyboardActionListener {

    private static final int CODE_PASSMO = 9000;
    private static final int CODE_LETTERS = 9001;
    private static final int CODE_LETTERS_NUMBERS = 9002;
    private static final int CODE_PASSMO_PAGE = 9003;
    private static final int CODE_PICKER = 9004;

    private PassMoKeyboardView inputView;
    private Keyboard qwertz;
    private Keyboard numbers;
    private Keyboard passMo;
    private boolean capsLock;
    private long lastShiftTime;

    @Override
    public View onCreateInputView() {
        qwertz = new Keyboard(this, R.xml.qwertz);
        numbers = new Keyboard(this, R.xml.numbers);
        passMo = new Keyboard(this, R.xml.passmo);
        inputView = (PassMoKeyboardView) getLayoutInflater().inflate(R.layout.keyboard, null);
        inputView.setOnKeyboardActionListener(this);
        inputView.setKeyboard(qwertz);
        return inputView;
    }

    @Override
    public void onKey(int primaryCode, int[] keyCodes) {
        InputConnection connection = getCurrentInputConnection();
        switch (primaryCode) {
            case Keyboard.KEYCODE_DELETE:
                keyDownUp(KeyEvent.KEYCODE_DEL);
                break;
            case Keyboard.KEYCODE_SHIFT:
                handleShift();
                break;
            case CODE_PASSMO:
                handlePassMoButton();
                break;
            case CODE_LETTERS:
                inputView.setKeyboard(qwertz);
                break;
            case CODE_LETTERS_NUMBERS:
                inputView.setKeyboard(inputView.getKeyboard() == qwertz ? numbers : qwertz);
                break;
            case CODE_PASSMO_PAGE:
                inputView.setKeyboard(passMo);
                break;
            case CODE_PICKER:
                getSystemService(InputMethodManager.class).showInputMethodPicker();
                break;
            case '\n':
                keyDownUp(KeyEvent.KEYCODE_ENTER);
                break;
            default:
                if (connection != null && primaryCode > 0) {
                    connection.commitText(String.valueOf(applyShift(primaryCode)), 1);
                }
                break;
        }
    }

    private char applyShift(int code) {
        if (!inputView.isShifted()) {
            return (char) code;
        }
        if (!capsLock) {
            inputView.setShifted(false);
        }
        return (char) Character.toUpperCase(code);
    }

    private void handleShift() {
        if (inputView.getKeyboard() != qwertz) {
            return;
        }
        long now = System.currentTimeMillis();
        capsLock = !capsLock && now - lastShiftTime < 800;
        lastShiftTime = capsLock ? 0 : now;
        inputView.setShifted(capsLock || !inputView.isShifted());
    }

    private void handlePassMoButton() {
        String password = PasswordSession.modifiedPassword;
        if (password == null || password.isEmpty()) {
            if (PasswordSession.activityVisible) {
                Toast.makeText(this, "kein Passwort", Toast.LENGTH_LONG).show();
            } else {
                startActivity(new Intent(this, MainActivity.class)
                        .setAction(Intent.ACTION_MAIN)
                        .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            }
            return;
        }
        InputConnection connection = getCurrentInputConnection();
        if (connection != null) {
            connection.commitText(password, 1);
        }
    }

    private void keyDownUp(int keyCode) {
        InputConnection connection = getCurrentInputConnection();
        if (connection != null) {
            connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_DOWN, keyCode));
            connection.sendKeyEvent(new KeyEvent(KeyEvent.ACTION_UP, keyCode));
        }
    }

    @Override
    public void onText(CharSequence text) {
        InputConnection connection = getCurrentInputConnection();
        if (connection != null) {
            connection.commitText(text, 1);
        }
    }

    @Override
    public void onPress(int primaryCode) {
    }

    @Override
    public void onRelease(int primaryCode) {
    }

    @Override
    public void swipeLeft() {
    }

    @Override
    public void swipeRight() {
    }

    @Override
    public void swipeDown() {
        requestHideSelf(0);
    }

    @Override
    public void swipeUp() {
    }
}
