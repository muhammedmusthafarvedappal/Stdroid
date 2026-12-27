package com.musthafa.atarist;

import android.media.AudioFormat;
import android.speech.tts.SynthesisCallback;
import android.speech.tts.SynthesisRequest;
import android.speech.tts.TextToSpeech;
import android.speech.tts.TextToSpeechService;

import java.util.Locale;

/**
 * The Android text to speech engine. Every screen reader and app that speaks through Android
 * comes here, and the words are spoken by the Atari ST's own speech program: the same engine,
 * the same tables, the same rate and pitch sliders as the add-on. Text is cut into pieces the
 * way the add-on cuts it, so a long paragraph sounds the same here as in NVDA.
 */
public class TtsService extends TextToSpeechService {

    private static final int SAMPLE_RATE = 22050;
    private static final int PIECE_CHARS = 90;

    @Override
    protected int onIsLanguageAvailable(String lang, String country, String variant) {
        if (lang == null) return TextToSpeech.LANG_NOT_SUPPORTED;
        String l = lang.toLowerCase(Locale.US);
        if (l.equals("eng") || l.equals("en")) {
            return TextToSpeech.LANG_COUNTRY_AVAILABLE;
        }
        return TextToSpeech.LANG_NOT_SUPPORTED;
    }

    @Override
    protected String[] onGetLanguage() {
        return new String[]{"eng", "USA", ""};
    }

    @Override
    protected int onLoadLanguage(String lang, String country, String variant) {
        return onIsLanguageAvailable(lang, country, variant);
    }

    @Override
    protected void onStop() {
        // each sentence is synthesized in one go, so there is nothing held open to stop
    }

    @Override
    protected void onSynthesizeText(SynthesisRequest request, SynthesisCallback callback) {
        if (request == null || callback == null) return;
        Init.await(this);

        int baseRate = Prefs.engineRate(this);
        int basePitch = Prefs.enginePitch(this);

        // What the calling app asked for, on top of the app's own sliders: 100 is normal for both.
        int askedRate = request.getSpeechRate();
        if (askedRate <= 0) askedRate = 100;
        int askedPitch = request.getPitch();
        if (askedPitch <= 0) askedPitch = 100;
        // A higher engine rate number is slower speech, a higher engine pitch number is a lower
        // voice, so the caller's request divides into them the way the add-on's sliders do.
        int rate = clamp((int) Math.round(baseRate * 100.0 / askedRate), 20, 200);
        int pitch = clamp((int) Math.round(basePitch * 100.0 / askedPitch), 20, 200);

        Engine engine = new Engine(rate, pitch);

        String rest = request.getText();
        if (rest == null) rest = "";

        if (callback.start(SAMPLE_RATE, AudioFormat.ENCODING_PCM_16BIT, 1) != TextToSpeech.SUCCESS) {
            return;
        }
        try {
            while (rest != null && rest.trim().length() > 0) {
                Take.Piece piece = Take.take(rest, PIECE_CHARS);
                rest = piece.rest;
                if (piece.text.length() == 0) continue;
                byte[] pcm = engine.speak(piece.text);
                if (pcm == null || pcm.length == 0) continue;
                int offset = 0;
                int chunk = 8192;
                while (offset < pcm.length) {
                    int n = Math.min(chunk, pcm.length - offset);
                    if (callback.audioAvailable(pcm, offset, n) != TextToSpeech.SUCCESS) {
                        return;
                    }
                    offset += n;
                }
            }
        } catch (Exception e) {
            // a word the engine could not say; the rest of the sentence still gets through
        } finally {
            callback.done();
        }
    }

    private static int clamp(int value, int low, int high) {
        return Math.max(low, Math.min(high, value));
    }
}
