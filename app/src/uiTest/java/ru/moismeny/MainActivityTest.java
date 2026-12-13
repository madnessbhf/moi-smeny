package ru.moismeny;

import android.app.AlertDialog;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.EditText;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.shadows.ShadowAlertDialog;

import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, qualifiers = "ru-rRU-w360dp-h760dp")
public class MainActivityTest {
    private TextView find(View root, String expected) {
        if (root instanceof TextView && ((TextView) root).getText().toString().startsWith(expected))
            return (TextView) root;
        if (root instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) root;
            for (int i = 0; i < group.getChildCount(); i++) {
                TextView match = find(group.getChildAt(i), expected);
                if (match != null) return match;
            }
        }
        return null;
    }

    private TextView label(MainActivity activity, String expected) {
        TextView match = find(activity.getWindow().getDecorView(), expected);
        assertNotNull(expected, match);
        return match;
    }

    @Test public void openAddPersistEditDelete() {
        MainActivity first = Robolectric.buildActivity(MainActivity.class).setup().get();
        label(first, "В этом месяце");
        label(first, "+   Добавить").performClick();
        label(first, "Итого: 8 ч 00 мин");
        label(first, "Сохранить").performClick();
        label(first, "Смен: 1");

        MainActivity second = Robolectric.buildActivity(MainActivity.class).setup().get();
        ((View) label(second, "09:00 – 18:00").getParent()).performClick();
        ((EditText) label(second, "60")).setText("30");
        label(second, "Итого: 8 ч 30 мин");
        label(second, "Сохранить").performClick();
        label(second, "8 ч 30 мин");
        ((View) label(second, "09:00 – 18:00").getParent()).performClick();
        label(second, "Удалить смену").performClick();
        ShadowAlertDialog.getLatestAlertDialog().getButton(AlertDialog.BUTTON_POSITIVE).performClick();
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
        label(second, "В этом месяце");
    }
}
