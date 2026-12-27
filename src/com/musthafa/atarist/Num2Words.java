package com.musthafa.atarist;

/** Integer string -> English words. Faithful port of the add-on's num2words.py. */
final class Num2Words {

    private static final String[] ONES = {
        "", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine",
        "ten", "eleven", "twelve", "thirteen", "fourteen", "fifteen",
        "sixteen", "seventeen", "eighteen", "nineteen",
    };

    private static final String[] TENS = {
        "", "", "twenty", "thirty", "forty", "fifty",
        "sixty", "seventy", "eighty", "ninety",
    };

    private static final String[] SCALE = {"", "thousand", "million", "billion", "trillion"};

    private Num2Words() {
    }

    private static String chunkToWords(int n) {
        StringBuilder parts = new StringBuilder();
        if (n >= 100) {
            parts.append(ONES[n / 100]).append(' ').append("hundred");
            n %= 100;
            if (n > 0) {
                parts.append(' ');
            }
        }
        if (n >= 20) {
            parts.append(TENS[n / 10]);
            n %= 10;
            if (n > 0) {
                parts.append(' ').append(ONES[n]);
            }
        } else if (n > 0) {
            parts.append(ONES[n]);
        }
        return parts.toString();
    }

    /** Returns English words, or null on invalid input. */
    static String num2words(String digits) {
        if (digits == null || digits.isEmpty()) {
            return null;
        }

        int p = 0;
        boolean negative = false;

        if (digits.charAt(0) == '-') {
            negative = true;
            p = 1;
        }

        if (p >= digits.length()) {
            return null;
        }

        String rest = digits.substring(p);
        for (int i = 0; i < rest.length(); i++) {
            char c = rest.charAt(i);
            if (c < '0' || c > '9') {
                return null;
            }
        }

        int s = 0;
        while (s < rest.length() - 1 && rest.charAt(s) == '0') {
            s++;
        }
        String start = rest.substring(s);
        if (start.isEmpty()) {
            start = "0";
        }

        if (start.equals("0")) {
            return "zero";
        }

        if (start.length() > 15) {
            return null;
        }

        java.util.ArrayList<Integer> groups = new java.util.ArrayList<Integer>();
        int end = start.length();
        while (end > 0) {
            int gstart = Math.max(0, end - 3);
            groups.add(Integer.parseInt(start.substring(gstart, end)));
            end = gstart;
        }

        StringBuilder parts = new StringBuilder();
        if (negative) {
            parts.append("minus");
        }

        for (int i = groups.size() - 1; i >= 0; i--) {
            if (groups.get(i) == 0) {
                continue;
            }
            if (parts.length() > 0) {
                parts.append(' ');
            }
            parts.append(chunkToWords(groups.get(i)));
            if (i > 0 && !SCALE[i].isEmpty()) {
                parts.append(' ').append(SCALE[i]);
            }
        }

        return parts.toString();
    }
}
