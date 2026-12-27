package com.musthafa.atarist;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * The screen: a box to type in, Speak and Stop, the two sliders the add-on has, a way to the
 * phone's text to speech settings, About, and Close. One control to a row, every control with its
 * own name, and nothing said twice.
 */
public class MainActivity extends Activity {

    private static final int PIECE_CHARS = 90;

    private EditText input;
    private TextView status;
    private final Speaker speaker = new Speaker();
    private Thread worker;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Init.ensure(this);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Atari ST Speech");
        title.setTextSize(26f);
        title.setPadding(0, 0, 0, Ui.dp(this, 4));
        root.addView(title);

        TextView subtitle = new TextView(this);
        subtitle.setText("The Atari ST computer's own speech program, in your phone.");
        subtitle.setTextSize(16f);
        subtitle.setPadding(0, 0, 0, Ui.dp(this, 12));
        root.addView(subtitle);

        input = new EditText(this);
        input.setHint("Type something to speak");
        input.setMinHeight(Ui.dp(this, 120));
        input.setGravity(android.view.Gravity.TOP | android.view.Gravity.START);
        input.setTextSize(18f);
        root.addView(input);

        root.addView(Ui.button(this, "Speak", new View.OnClickListener() {
            public void onClick(View v) {
                speakTyped();
            }
        }));

        root.addView(Ui.button(this, "Stop", new View.OnClickListener() {
            public void onClick(View v) {
                stopSpeaking();
                status.setText("Stopped.");
            }
        }));

        addSlider(root, "Rate", Prefs.RATE);
        addSlider(root, "Pitch", Prefs.PITCH);

        root.addView(Ui.button(this, "Android text to speech settings", new View.OnClickListener() {
            public void onClick(View v) {
                openSystemTtsSettings();
            }
        }));

        root.addView(Ui.button(this, "About", new View.OnClickListener() {
            public void onClick(View v) {
                startActivity(new Intent(MainActivity.this, AboutActivity.class));
            }
        }));

        root.addView(Ui.button(this, "Close", new View.OnClickListener() {
            public void onClick(View v) {
                stopSpeaking();
                finish();
            }
        }));

        status = new TextView(this);
        status.setTextSize(16f);
        status.setPadding(0, Ui.dp(this, 12), 0, 0);
        root.addView(status);

        setContentView(scroll);
        Ui.polish(this, scroll);
    }

    private void addSlider(LinearLayout root, final String name, final String key) {
        LinearLayout box = Ui.slider(this, name, Prefs.slider(this, key), new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                Prefs.setSlider(MainActivity.this, key, progress);
            }

            public void onStartTrackingTouch(SeekBar bar) { }

            public void onStopTrackingTouch(SeekBar bar) { }
        });
        root.addView(box);
    }

    private void speakTyped() {
        final String typed = input.getText().toString().trim();
        if (typed.length() == 0) {
            status.setText("Type something first, then press Speak.");
            Toast.makeText(this, "Type something first, then press Speak.", Toast.LENGTH_SHORT).show();
            input.requestFocus();
            return;
        }
        stopSpeaking();
        status.setText("Speaking.");
        final int rate = Prefs.engineRate(this);
        final int pitch = Prefs.enginePitch(this);
        worker = new Thread(new Runnable() {
            public void run() {
                Init.await(MainActivity.this);
                Engine engine = new Engine(rate, pitch);
                java.io.ByteArrayOutputStream all = new java.io.ByteArrayOutputStream();
                String rest = typed;
                while (rest != null && rest.trim().length() > 0) {
                    Take.Piece piece = Take.take(rest, PIECE_CHARS);
                    rest = piece.rest;
                    if (piece.text.length() == 0) continue;
                    byte[] pcm = engine.speak(piece.text);
                    if (pcm != null) {
                        try {
                            all.write(pcm);
                        } catch (java.io.IOException ignored) {
                        }
                    }
                    if (Thread.currentThread().isInterrupted()) return;
                }
                byte[] joined = all.toByteArray();
                if (joined.length > 0 && !Thread.currentThread().isInterrupted()) {
                    speaker.play(joined);
                }
            }
        }, "atari-speak");
        worker.start();
    }

    private void stopSpeaking() {
        speaker.stop();
        Thread t = worker;
        worker = null;
        if (t != null) t.interrupt();
    }

    private void openSystemTtsSettings() {
        try {
            startActivity(new Intent("com.android.settings.TTS_SETTINGS"));
        } catch (Exception e) {
            try {
                startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
            } catch (Exception ignored) {
                Toast.makeText(this, "Open Settings, then Accessibility, then Text to speech output.",
                        Toast.LENGTH_LONG).show();
            }
        }
    }

    @Override
    protected void onStop() {
        stopSpeaking();
        super.onStop();
    }
}
