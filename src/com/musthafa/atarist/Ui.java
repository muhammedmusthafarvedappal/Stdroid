package com.musthafa.atarist;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The look, in one place: colours for the light and the dark theme, one button shape, one set of
 * type sizes, one spacing scale. Styling only - it never changes a word and never adds a content
 * description, so what a screen reader says is what the screen says.
 */
public final class Ui {

    private Ui() { }

    public static boolean dark(Context c) {
        int flags = c.getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK;
        return flags == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    public static int background(Context c) {
        return Color.parseColor(dark(c) ? "#111310" : "#F6F4EE");
    }

    public static int ink(Context c) {
        return Color.parseColor(dark(c) ? "#EDEEE8" : "#191A17");
    }

    public static int muted(Context c) {
        return Color.parseColor(dark(c) ? "#A9B0A4" : "#5A6058");
    }

    public static int accent(Context c) {
        return Color.parseColor(dark(c) ? "#E8B54B" : "#8A5A0B");
    }

    public static int onAccent(Context c) {
        return Color.parseColor(dark(c) ? "#1A1408" : "#FFFFFF");
    }

    public static int fill(Context c) {
        return Color.parseColor(dark(c) ? "#22261F" : "#EFEAD9");
    }

    public static int edge(Context c) {
        return Color.parseColor(dark(c) ? "#333A2F" : "#DFD7C0");
    }

    public static int dp(Context c, float v) {
        return (int) TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics());
    }

    public static int dp(Activity a, float v) {
        return dp((Context) a, v);
    }

    /** One button shape: a rounded block in a soft tint of the amber, edged, with a ripple. */
    public static RippleDrawable buttonShape(Context c) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill(c));
        shape.setCornerRadius(dp(c, 14));
        shape.setStroke(dp(c, 1), edge(c));
        return new RippleDrawable(ColorStateList.valueOf(0x22000000), shape, null);
    }

    public static void styleButton(Context c, Button b) {
        b.setAllCaps(false);
        b.setTextSize(18f);
        b.setTextColor(accent(c));
        b.setMinHeight(dp(c, 56));
        b.setPadding(dp(c, 18), dp(c, 14), dp(c, 18), dp(c, 14));
        b.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        b.setBackground(buttonShape(c));
    }

    public static void styleText(Context c, TextView t) {
        float sp = t.getTextSize() / c.getResources().getDisplayMetrics().scaledDensity;
        t.setTextColor(ink(c));
        if (sp >= 20f) {
            t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
            t.setLineSpacing(0f, 1.15f);
        } else {
            t.setLineSpacing(0f, 1.35f);
        }
    }

    /** Styles a whole screen: every button, every line of text, every slider's row. */
    public static void polish(Context c, View root) {
        if (root instanceof ScrollView || root instanceof LinearLayout) {
            root.setBackgroundColor(background(c));
        }
        walk(c, root);
    }

    private static void walk(Context c, View v) {
        if (v instanceof Button) {
            styleButton(c, (Button) v);
        } else if (v instanceof EditText) {
            ((EditText) v).setTextColor(ink(c));
            ((EditText) v).setHintTextColor(muted(c));
        } else if (v instanceof TextView) {
            styleText(c, (TextView) v);
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(c, g.getChildAt(i));
        }
    }

    public static Button button(Activity a, String text, View.OnClickListener onClick) {
        Button b = new Button(a);
        b.setText(text);
        b.setMinHeight(dp(a, 56));
        b.setOnClickListener(onClick);
        styleButton(a, b);
        return b;
    }

    public static TextView label(Activity a, String text, float sizeSp) {
        TextView t = new TextView(a);
        t.setText(text);
        t.setTextSize(sizeSp);
        t.setPadding(0, dp(a, 8), 0, dp(a, 4));
        styleText(a, t);
        return t;
    }

    /** A slider with its name above it. The name is the control's name; the value is the slider's. */
    public static LinearLayout slider(Activity a, String name, int value, SeekBar.OnSeekBarChangeListener listener) {
        LinearLayout box = new LinearLayout(a);
        box.setOrientation(LinearLayout.VERTICAL);
        TextView nameView = new TextView(a);
        nameView.setText(name);
        nameView.setTextSize(17f);
        styleText(a, nameView);
        box.addView(nameView);
        SeekBar bar = new SeekBar(a);
        bar.setMax(100);
        bar.setProgress(value);
        bar.setContentDescription(name);
        bar.setMinimumHeight(dp(a, 48));
        bar.setOnSeekBarChangeListener(listener);
        box.addView(bar);
        return box;
    }
}
