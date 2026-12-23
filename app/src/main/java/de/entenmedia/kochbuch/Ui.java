package de.entenmedia.kochbuch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Insets;
import android.os.Build;
import android.text.InputType;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.function.Consumer;

/** Small helpers for building screens in code. */
public final class Ui {
    private Ui() { }

    public static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    /** Shows the view below the status bar and above navigation bar and keyboard. */
    public static void setContent(Activity a, View content) {
        FrameLayout root = new FrameLayout(a);
        root.addView(content);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                Insets i = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.ime()
                        | WindowInsets.Type.displayCutout());
                v.setPadding(i.left, i.top, i.right, i.bottom);
            }
            return insets;
        });
        if (Build.VERSION.SDK_INT >= 30) {
            if (Build.VERSION.SDK_INT < 35) edgeToEdge(a);
            a.getWindow().getDecorView().post(() -> {
                android.view.WindowInsetsController c = a.getWindow().getInsetsController();
                if (c != null) {
                    int light = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                            | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                    c.setSystemBarsAppearance(light, light);
                }
            });
        }
        a.setContentView(root);
    }

    /** From Android 15 on this is the default. */
    @SuppressWarnings("deprecation")
    @android.annotation.TargetApi(30)
    private static void edgeToEdge(Activity a) {
        a.getWindow().setDecorFitsSystemWindows(false);
    }

    public static LinearLayout column(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        return new LinearLayout(c);
    }

    public static LinearLayout.LayoutParams weight() {
        return new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1);
    }

    public static TextView text(Context c, String s, int sp) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextSize(sp);
        return t;
    }

    public static Button button(Context c, String s, Runnable action) {
        Button b = new Button(c);
        b.setText(s);
        b.setAllCaps(false);
        b.setOnClickListener(v -> action.run());
        return b;
    }

    public static EditText field(Context c, String hint, String value, boolean multiline) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                | (multiline ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : 0));
        if (multiline) e.setMinLines(3);
        return e;
    }

    public static void ask(Context c, String title, String value, Consumer<String> ok) {
        EditText input = field(c, "Name", value, false);
        new AlertDialog.Builder(c).setTitle(title).setView(input)
                .setPositiveButton("OK", (d, w) -> {
                    String s = input.getText().toString().trim();
                    if (!s.isEmpty()) ok.accept(s);
                })
                .setNegativeButton("Abbrechen", null).show();
    }

    public static void confirm(Context c, String message, Runnable yes) {
        new AlertDialog.Builder(c).setMessage(message)
                .setPositiveButton("Ja", (d, w) -> yes.run())
                .setNegativeButton("Abbrechen", null).show();
    }

    public static void choose(Context c, String title, CharSequence[] items, Consumer<Integer> picked) {
        new AlertDialog.Builder(c).setTitle(title).setItems(items, (d, i) -> picked.accept(i))
                .setNegativeButton("Abbrechen", null).show();
    }
}
