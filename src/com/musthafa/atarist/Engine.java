package com.musthafa.atarist;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Atari ST Speech engine. Faithful port of the NVDA add-on's
 * _retro/stspeech package: same phoneme tables, same frame generation,
 * same YM2149 rendering, English only.
 */
public final class Engine {

    public static final String VERSION = "STSPEECH 2.0 (Android)";
    public static final int SAMPLE_RATE = 22050;

    public static final int DEFAULT_RATE = 0x4F;
    public static final int DEFAULT_PITCH = 0x4D;

    private static final Set<String> VOWELS = new HashSet<String>(Arrays.asList(
            "EY", "AY", "OY", "AW", "OW", "UW", "AR", "AE", "IY", "ER",
            "AO", "UX", "UH", "AH", "AA", "OH", "AX", "IX", "IH", "EH"));

    private int rate;
    private int pitch;
    private int subframeFactor = 1;
    private boolean monotone = false;
    private boolean syllablePitch = false;

    public Engine() {
        this(DEFAULT_RATE, DEFAULT_PITCH);
    }

    public Engine(int rate, int pitch) {
        this.rate = clamp(rate);
        this.pitch = clamp(pitch);
    }

    private static int clamp(int v) {
        return Math.max(20, Math.min(200, v));
    }

    public int getRate() {
        return rate;
    }

    public void setRate(int value) {
        this.rate = clamp(value);
    }

    public int getPitch() {
        return pitch;
    }

    public void setPitch(int value) {
        this.pitch = clamp(value);
    }

    public void setMonotone(boolean value) {
        this.monotone = value;
    }

    public void setSyllablePitch(boolean value) {
        this.syllablePitch = value;
    }

    public void setSubframeFactor(int value) {
        this.subframeFactor = Math.max(1, value);
    }

    // ------------------------------------------------------------------ text

    private static boolean isVowelName(char c1, char c2) {
        return VOWELS.contains(new String(new char[] {c1, c2}));
    }

    private static String addDefaultStress(String phonemes) {
        StringBuilder result = new StringBuilder(phonemes.length() + 4);
        boolean stressed = false;
        int i = 0;

        while (i < phonemes.length()) {
            char c1 = Character.toUpperCase(phonemes.charAt(i));
            char c2 = i + 1 < phonemes.length() ? Character.toUpperCase(phonemes.charAt(i + 1)) : ' ';

            result.append(phonemes.charAt(i));
            i += 1;

            if (!stressed && i < phonemes.length() && isVowelName(c1, c2)) {
                result.append(phonemes.charAt(i));
                i += 1;
                result.append('1');
                stressed = true;
            }
        }

        return result.toString();
    }

    private static String wordToPhonemes(String word) {
        String phonemes = Cmu.lookup(word);
        if (phonemes != null && !phonemes.isEmpty()) {
            return phonemes;
        }
        String recited = Reciter.textToPhonemes(word);
        if (recited != null && !recited.isEmpty()) {
            return addDefaultStress(recited);
        }
        return null;
    }

    private static String textAsPhonemes(String text) {
        StringBuilder result = new StringBuilder();
        int i = 0;
        int n = text.length();
        while (i < n) {
            while (i < n && Character.isWhitespace(text.charAt(i))) {
                i++;
            }
            int start = i;
            while (i < n && !Character.isWhitespace(text.charAt(i))) {
                i++;
            }
            if (i > start) {
                String ph = wordToPhonemes(text.substring(start, i));
                if (ph != null) {
                    result.append(ph);
                }
            }
        }
        return result.toString();
    }

    private static boolean isPunct(char c) {
        return c == '.' || c == ',' || c == '?' || c == '-' || c == '!' || c == ';' || c == ':';
    }

    private static boolean hasDigit(String s) {
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c >= '0' && c <= '9') {
                return true;
            }
        }
        return false;
    }

    /** English text -> phoneme string, or null when nothing pronounceable. */
    public static String textToPhonemes(String text) {
        if (text == null || text.isEmpty()) {
            return null;
        }

        StringBuilder result = new StringBuilder();
        int i = 0;
        int n = text.length();

        while (i < n) {
            char ch = text.charAt(i);

            if (Character.isWhitespace(ch)) {
                i++;
                continue;
            }

            if (isPunct(ch)) {
                if (ch == '!' || ch == '.') {
                    result.append('.');
                } else if (ch == '?') {
                    result.append('?');
                } else if (ch == ';' || ch == ':' || ch == ',') {
                    result.append(',');
                } else {
                    result.append('-');
                }
                i++;
                continue;
            }

            int wordStart = i;
            while (i < n && !Character.isWhitespace(text.charAt(i)) && !isPunct(text.charAt(i))) {
                i++;
            }
            String word = text.substring(wordStart, i);

            if (word.isEmpty()) {
                i++;
                continue;
            }

            if (hasDigit(word)) {
                String expanded = Num2Words.num2words(word);
                if (expanded != null && !expanded.isEmpty()) {
                    String ph = textAsPhonemes(expanded);
                    if (!ph.isEmpty()) {
                        result.append(ph);
                    }
                    continue;
                }
            }

            String ph = wordToPhonemes(word);
            if (ph != null) {
                result.append(ph);
            }
        }

        return result.length() == 0 ? null : result.toString();
    }

    // -------------------------------------------------------------- segments

    static final class Segment {
        final String text;
        final int rate;
        final int pitch;

        Segment(String text, int rate, int pitch) {
            this.text = text;
            this.rate = rate;
            this.pitch = pitch;
        }
    }

    static List<Segment> parseSegments(String text, int defaultRate, int defaultPitch) {
        List<Segment> segments = new ArrayList<Segment>();
        int rate = defaultRate;
        int pitch = defaultPitch;
        int segStart = 0;
        int i = 0;
        int n = text.length();

        while (i < n) {
            char c = text.charAt(i);
            if ((c == '%' || c == '!') && i + 1 < n && Character.isDigit(text.charAt(i + 1))) {
                String segText = text.substring(segStart, i);
                if (!segText.isEmpty()) {
                    segments.add(new Segment(segText, rate, pitch));
                }

                char cmd = c;
                i += 1;
                StringBuilder digits = new StringBuilder();
                while (i < n && Character.isDigit(text.charAt(i)) && digits.length() < 3) {
                    digits.append(text.charAt(i));
                    i++;
                }
                int val = digits.length() == 0 ? 0 : Integer.parseInt(digits.toString());
                val = Math.max(20, Math.min(200, val));
                if (cmd == '%') {
                    rate = val;
                } else {
                    pitch = val;
                }
                segStart = i;
            } else {
                i++;
            }
        }

        String segText = text.substring(segStart);
        if (!segText.isEmpty()) {
            segments.add(new Segment(segText, rate, pitch));
        }

        return segments;
    }

    private byte[] renderSegment(String phonemes, int segRate, int segPitch) {
        byte[] frameData = Synth.synthGenerateFrames(phonemes, segRate, segPitch, monotone, syllablePitch);
        if (frameData == null) {
            return null;
        }
        int numFrames = frameData.length / Tables.FRAME_SIZE;
        return Audio.audioRenderPcm(frameData, numFrames, segRate, segPitch, subframeFactor);
    }

    private byte[] joinSegments(List<Segment> segments, boolean phonemeInput) {
        if (segments.isEmpty()) {
            return null;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (Segment seg : segments) {
            String phonemeStr = phonemeInput ? seg.text : textToPhonemes(seg.text);
            if (phonemeStr == null || phonemeStr.isEmpty()) {
                continue;
            }
            byte[] pcm = renderSegment(phonemeStr, seg.rate, seg.pitch);
            if (pcm != null && pcm.length > 0) {
                out.write(pcm, 0, pcm.length);
            }
        }
        if (out.size() == 0) {
            return null;
        }
        return out.toByteArray();
    }

    /** Synthesize English text to 16-bit signed PCM at 22050 Hz mono. */
    public byte[] speak(String text) {
        if (text == null) {
            return null;
        }
        List<Segment> segments = parseSegments(text, rate, pitch);
        return joinSegments(segments, false);
    }

    /** Synthesize a phoneme string (e.g. "EH2LOW") to PCM. */
    public byte[] speakPhonemes(String phonemes) {
        if (phonemes == null) {
            return null;
        }
        List<Segment> segments = parseSegments(phonemes, rate, pitch);
        return joinSegments(segments, true);
    }

    /** Wrap raw PCM in a 44-byte WAV header. */
    public static byte[] wavBytes(byte[] pcm) {
        if (pcm == null) {
            return null;
        }
        int dataSize = pcm.length;
        byte[] out = new byte[44 + dataSize];
        int byteRate = SAMPLE_RATE * 2;
        putAscii(out, 0, "RIFF");
        putIntLe(out, 4, dataSize + 36);
        putAscii(out, 8, "WAVE");
        putAscii(out, 12, "fmt ");
        putIntLe(out, 16, 16);
        putShortLe(out, 20, 1);
        putShortLe(out, 22, 1);
        putIntLe(out, 24, SAMPLE_RATE);
        putIntLe(out, 28, byteRate);
        putShortLe(out, 32, 2);
        putShortLe(out, 34, 16);
        putAscii(out, 36, "data");
        putIntLe(out, 40, dataSize);
        System.arraycopy(pcm, 0, out, 44, dataSize);
        return out;
    }

    /** Synthesize English text to WAV file bytes. */
    public byte[] wav(String text) {
        return wavBytes(speak(text));
    }

    private static void putAscii(byte[] b, int off, String s) {
        for (int i = 0; i < s.length(); i++) {
            b[off + i] = (byte) s.charAt(i);
        }
    }

    private static void putIntLe(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
        b[off + 2] = (byte) ((v >> 16) & 0xFF);
        b[off + 3] = (byte) ((v >> 24) & 0xFF);
    }

    private static void putShortLe(byte[] b, int off, int v) {
        b[off] = (byte) (v & 0xFF);
        b[off + 1] = (byte) ((v >> 8) & 0xFF);
    }

    /** Load the CMU dictionary from an asset stream; the engine works without it (rules only). */
    public static void loadDictionary(java.io.InputStream in) throws java.io.IOException {
        Cmu.load(in);
    }

    public static boolean hasDictionary() {
        return Cmu.isLoaded();
    }

    public static String version() {
        return VERSION;
    }
}
