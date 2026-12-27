package com.musthafa.atarist;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;

/**
 * Plays the engine's samples: 22050 Hz, 16-bit signed, mono. The engine already produces exactly
 * that, so nothing is converted here.
 */
public final class Speaker {

    public static final int RATE = 22050;

    private AudioTrack track;
    private Thread thread;

    /** Plays the samples and returns at once; stop() ends it early. */
    public void play(final byte[] pcm) {
        stop();
        if (pcm == null || pcm.length == 0) return;
        thread = new Thread(new Runnable() {
            public void run() {
                int min = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO,
                        AudioFormat.ENCODING_PCM_16BIT);
                int size = Math.max(min, 16384);
                AudioTrack t;
                if (android.os.Build.VERSION.SDK_INT >= 23) {
                    t = new AudioTrack.Builder()
                            .setAudioAttributes(new AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build())
                            .setAudioFormat(new AudioFormat.Builder()
                                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                                    .setSampleRate(RATE)
                                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                                    .build())
                            .setBufferSizeInBytes(size)
                            .setTransferMode(AudioTrack.MODE_STREAM)
                            .build();
                } else {
                    t = new AudioTrack(AudioManager.STREAM_MUSIC, RATE, AudioFormat.CHANNEL_OUT_MONO,
                            AudioFormat.ENCODING_PCM_16BIT, size, AudioTrack.MODE_STREAM);
                }
                synchronized (Speaker.this) {
                    track = t;
                }
                try {
                    t.play();
                    int chunk = 8192;
                    for (int i = 0; i < pcm.length; i += chunk) {
                        int n = Math.min(chunk, pcm.length - i);
                        t.write(pcm, i, n);
                        if (Thread.currentThread().isInterrupted()) break;
                    }
                    t.stop();
                } catch (Exception ignored) {
                    // the track was stopped from under us, or the phone refused it
                } finally {
                    try {
                        t.release();
                    } catch (Exception ignored) {
                    }
                    synchronized (Speaker.this) {
                        if (track == t) track = null;
                    }
                }
            }
        }, "atari-play");
        thread.start();
    }

    public void stop() {
        Thread t = thread;
        thread = null;
        if (t != null) t.interrupt();
        synchronized (this) {
            if (track != null) {
                try {
                    track.pause();
                    track.flush();
                    track.stop();
                } catch (Exception ignored) {
                }
                try {
                    track.release();
                } catch (Exception ignored) {
                }
                track = null;
            }
        }
    }
}
