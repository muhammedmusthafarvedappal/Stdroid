package com.musthafa.atarist;

import android.content.Context;

/**
 * Loads the pronunciation dictionary once, from the app's own assets. It is read in the
 * background on the first screen and again on the engine's first sentence, so the first word
 * spoken does not wait for it.
 */
final class Init {

    private static boolean started;
    private static boolean ready;

    private Init() {
    }

    static synchronized void ensure(final Context c) {
        if (ready) return;
        if (started) return;
        started = true;
        new Thread(new Runnable() {
            public void run() {
                try {
                    Engine.loadDictionary(c.getAssets().open("cmudict.bin"));
                    synchronized (Init.class) {
                        ready = true;
                    }
                } catch (Exception ignored) {
                    // without the dictionary every word still goes through the letter rules
                }
            }
        }, "atari-dict").start();
    }

    /** Blocks until the dictionary is in, for the engine service's first sentence. */
    static synchronized void await(Context c) {
        if (ready) return;
        try {
            Engine.loadDictionary(c.getAssets().open("cmudict.bin"));
            ready = true;
        } catch (Exception ignored) {
        }
    }
}
