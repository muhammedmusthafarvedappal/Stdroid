package com.musthafa.atarist;

/** Split a long text into speakable pieces at sentence, comma or space boundaries. */
final class Take {

    private Take() {
    }

    static final class Piece {
        final String text;
        final String rest;

        Piece(String text, String rest) {
            this.text = text;
            this.rest = rest;
        }
    }

    static Piece take(String text, int maxChars) {
        text = strip(text);
        if (text.length() <= maxChars) {
            return new Piece(text, "");
        }
        String window = text.substring(0, Math.min(maxChars + 1, text.length()));
        int cut = -1;
        for (int pos = window.length() - 1; pos > 20; pos--) {
            if (".!?;:\n".indexOf(window.charAt(pos - 1)) >= 0) {
                cut = pos;
                break;
            }
        }
        if (cut < 0) {
            for (int pos = window.length() - 1; pos > 20; pos--) {
                if (window.charAt(pos - 1) == ',') {
                    cut = pos;
                    break;
                }
            }
        }
        if (cut < 0) {
            int sp = window.lastIndexOf(' ', 20);
            cut = sp > 0 ? sp : maxChars;
        }
        return new Piece(strip(text.substring(0, cut)), strip(text.substring(cut)));
    }

    static String strip(String s) {
        int a = 0;
        int b = s.length();
        while (a < b && s.charAt(a) <= ' ') {
            a++;
        }
        while (b > a && s.charAt(b - 1) <= ' ') {
            b--;
        }
        return s.substring(a, b);
    }
}
