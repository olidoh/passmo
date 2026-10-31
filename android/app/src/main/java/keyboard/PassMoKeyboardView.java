package keyboard;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.inputmethodservice.Keyboard;
import android.inputmethodservice.KeyboardView;
import android.util.AttributeSet;

/** Zeichnet die Ziffern der obersten Reihe als kleinen Hinweis auf die Tasten. */
public class PassMoKeyboardView extends KeyboardView {

    private static final String TOP_ROW = "qwertzuiop";
    private static final String TOP_ROW_DIGITS = "1234567890";

    private final Paint hintPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    public PassMoKeyboardView(Context context, AttributeSet attrs) {
        super(context, attrs);
        hintPaint.setTextAlign(Paint.Align.CENTER);
        hintPaint.setTextSize(12 * getResources().getDisplayMetrics().scaledDensity);
        hintPaint.setColor(Color.LTGRAY);
    }

    @Override
    public void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        for (Keyboard.Key key : getKeyboard().getKeys()) {
            if (key.label == null || key.label.length() != 1) {
                continue;
            }
            int index = TOP_ROW.indexOf(Character.toLowerCase(key.label.charAt(0)));
            if (index >= 0) {
                canvas.drawText(TOP_ROW_DIGITS.substring(index, index + 1),
                        key.x + key.width - hintPaint.getTextSize() * 0.6f,
                        key.y + hintPaint.getTextSize() * 1.2f, hintPaint);
            }
        }
    }
}
