package com.musthafa.atarist;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

/**
 * CMU pronouncing dictionary lookup. The 117k-entry table ships as a sorted
 * binary asset (word \t phonemes \n) so it stays out of the class files.
 */
final class Cmu {

    private static byte[] blob;
    private static int[] offsets;
    private static int count;
    private static boolean loaded;

    private Cmu() {
    }

    static synchronized boolean isLoaded() {
        return loaded;
    }

    static synchronized void load(InputStream in) throws IOException {
        if (loaded) {
            return;
        }
        byte[] raw = readAll(in);
        if (raw.length < 12 || raw[0] != 'A' || raw[1] != 'T' || raw[2] != 'C' || raw[3] != 'M') {
            throw new IOException("cmudict asset is not in the expected format");
        }
        int n = (raw[8] & 0xFF) | ((raw[9] & 0xFF) << 8) | ((raw[10] & 0xFF) << 16) | ((raw[11] & 0xFF) << 24);
        int headerLen = 12 + (n + 1) * 4;
        if (n < 0 || headerLen > raw.length) {
            throw new IOException("cmudict asset is truncated");
        }
        int[] offs = new int[n + 1];
        int p = 12;
        for (int i = 0; i <= n; i++) {
            offs[i] = (raw[p] & 0xFF) | ((raw[p + 1] & 0xFF) << 8)
                    | ((raw[p + 2] & 0xFF) << 16) | ((raw[p + 3] & 0xFF) << 24);
            p += 4;
        }
        byte[] data = new byte[raw.length - headerLen];
        System.arraycopy(raw, headerLen, data, 0, data.length);

        offsets = offs;
        blob = data;
        count = n;
        loaded = true;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 21);
        byte[] buf = new byte[1 << 16];
        int r;
        while ((r = in.read(buf)) > 0) {
            out.write(buf, 0, r);
        }
        in.close();
        return out.toByteArray();
    }

    private static int wordEnd(int idx) {
        int start = offsets[idx];
        int end = offsets[idx + 1];
        for (int i = start; i < end; i++) {
            if (blob[i] == '\t') {
                return i;
            }
        }
        return end;
    }

    private static int compareWord(int idx, String key) {
        int start = offsets[idx];
        int wend = wordEnd(idx);
        int wlen = wend - start;
        int klen = key.length();
        int n = Math.min(wlen, klen);
        for (int i = 0; i < n; i++) {
            int a = blob[start + i] & 0xFF;
            int b = key.charAt(i);
            if (a != b) {
                return a < b ? -1 : 1;
            }
        }
        if (wlen == klen) {
            return 0;
        }
        return wlen < klen ? -1 : 1;
    }

    /** Returns the phoneme string for a word, or null when the dictionary has no entry. */
    static synchronized String lookup(String word) {
        if (!loaded || word == null || word.isEmpty()) {
            return null;
        }
        String key = word.toUpperCase(Locale.ROOT);
        int lo = 0;
        int hi = count - 1;
        while (lo <= hi) {
            int mid = (lo + hi) >>> 1;
            int cmp = compareWord(mid, key);
            if (cmp == 0) {
                int start = offsets[mid];
                int end = offsets[mid + 1];
                int wend = wordEnd(mid);
                int pstart = wend + 1;
                int pend = end;
                while (pend > pstart && (blob[pend - 1] == '\n' || blob[pend - 1] == '\r')) {
                    pend--;
                }
                if (pend <= pstart) {
                    return null;
                }
                StringBuilder sb = new StringBuilder(pend - pstart);
                for (int i = pstart; i < pend; i++) {
                    sb.append((char) (blob[i] & 0xFF));
                }
                return sb.toString();
            }
            if (cmp < 0) {
                lo = mid + 1;
            } else {
                hi = mid - 1;
            }
        }
        return null;
    }
}
