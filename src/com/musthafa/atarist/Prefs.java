package com.musthafa.atarist;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * The two sliders, kept between runs, and the add-on's own sums that turn a slider into the
 * number the engine takes: rate 79 and pitch 77 at the middle, halving every 35 and every 50
 * steps, exactly as the NVDA driver does it.
 */
public final class Prefs {

    private static final String FILE = "atari_settings";

    public static final String RATE = "rate";
    public static final String PITCH = "pitch";

    private Prefs() {
    }

    private static SharedPreferences get(Context c) {
        return c.getSharedPreferences(FILE, Context.MODE_PRIVATE);
    }

    /** A slider, 0 to 100. 50 is the voice exactly as the add-on ships it. */
    public static int slider(Context c, String name) {
        int v = get(c).getInt(name, 50);
        if (v < 0) v = 0;
        if (v > 100) v = 100;
        return v;
    }

    public static void setSlider(Context c, String name, int value) {
        if (value < 0) value = 0;
        if (value > 100) value = 100;
        get(c).edit().putInt(name, value).commit();
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }

    /** The engine's rate number for the rate slider as it stands. */
    public static int engineRate(Context c) {
        int rate = slider(c, RATE);
        return clamp((int) (79 / Math.pow(2.0, (rate - 50) / 35.0)), 20, 200);
    }

    /** The engine's pitch number for the pitch slider as it stands. */
    public static int enginePitch(Context c) {
        int pitch = slider(c, PITCH);
        return clamp((int) (77 / Math.pow(2.0, (pitch - 50) / 50.0)), 20, 200);
    }
}
