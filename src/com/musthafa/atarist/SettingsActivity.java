package com.musthafa.atarist;

import android.app.Activity;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

/**
 * The engine's own settings, the screen Android opens when someone presses the settings button
 * beside Atari ST Speech in the phone's text to speech list. The two sliders, nothing else.
 */
public class SettingsActivity extends Activity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("Atari ST Speech settings");
        title.setTextSize(24f);
        title.setPadding(0, 0, 0, Ui.dp(this, 12));
        root.addView(title);

        addSlider(root, "Rate", Prefs.RATE);
        addSlider(root, "Pitch", Prefs.PITCH);

        root.addView(Ui.button(this, "Close", new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        }));

        setContentView(scroll);
        Ui.polish(this, scroll);
    }

    private void addSlider(LinearLayout root, final String name, final String key) {
        LinearLayout box = Ui.slider(this, name, Prefs.slider(this, key), new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                Prefs.setSlider(SettingsActivity.this, key, progress);
            }

            public void onStartTrackingTouch(SeekBar bar) { }

            public void onStopTrackingTouch(SeekBar bar) { }
        });
        root.addView(box);
    }
}
