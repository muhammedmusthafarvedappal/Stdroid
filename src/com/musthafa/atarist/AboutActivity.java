package com.musthafa.atarist;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * About: what this app is, and one list of the developer's details. Nothing else hangs off it -
 * no credits screen, no policy screen, no agreement screen, just this page.
 */
public class AboutActivity extends Activity {

    private static final String NAME = "Muhammed Musthafa R V Edappal";
    private static final String EMAIL = "muhammedmuthu888@gmail.com";
    private static final String GITHUB = "https://github.com/muhammedmusthafarvedappal";
    private static final String TELEGRAM = "https://t.me/Muhammed_musthafarvedappal";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(Ui.dp(this, 20), Ui.dp(this, 24), Ui.dp(this, 20), Ui.dp(this, 32));
        scroll.addView(root);

        TextView title = new TextView(this);
        title.setText("About");
        title.setTextSize(24f);
        title.setPadding(0, 0, 0, Ui.dp(this, 4));
        root.addView(title);

        TextView version = new TextView(this);
        version.setText("Atari ST Speech, version " + versionName());
        version.setTextSize(16f);
        version.setPadding(0, 0, 0, Ui.dp(this, 14));
        root.addView(version);

        addParagraph(root, "Atari ST Speech brings the speech program of the Atari ST computer to "
                + "Android as a text to speech engine, with the same rate and pitch controls as "
                + "Muhammed Musthafa R V Edappal's NVDA add-on of the same name.");
        addParagraph(root, "To use it, open Settings, Accessibility, Text to speech output and choose "
                + "Atari ST Speech. Every app that speaks through Android will speak with it, and the "
                + "gear beside it opens the rate and the pitch. The app's own screen lets you type "
                + "something and hear it.");
        addParagraph(root, "It speaks English, numbers are spoken as words by the engine itself, it "
                + "keeps its own settings on the phone, and it asks for no permissions at all.");

        TextView developer = new TextView(this);
        developer.setText("Developer");
        developer.setTextSize(20f);
        developer.setPadding(0, Ui.dp(this, 16), 0, Ui.dp(this, 4));
        if (android.os.Build.VERSION.SDK_INT >= 28) developer.setAccessibilityHeading(true);
        root.addView(developer);

        TextView name = new TextView(this);
        name.setText(NAME);
        name.setTextSize(17f);
        name.setPadding(0, 0, 0, Ui.dp(this, 10));
        root.addView(name);

        root.addView(Ui.button(this, "Send an email: " + EMAIL, new View.OnClickListener() {
            public void onClick(View v) {
                sendEmail();
            }
        }));
        root.addView(Ui.button(this, "My GitHub page: " + GITHUB, new View.OnClickListener() {
            public void onClick(View v) {
                open(GITHUB);
            }
        }));
        root.addView(Ui.button(this, "Contact on Telegram: " + TELEGRAM, new View.OnClickListener() {
            public void onClick(View v) {
                open(TELEGRAM);
            }
        }));
        root.addView(Ui.button(this, "Close", new View.OnClickListener() {
            public void onClick(View v) {
                finish();
            }
        }));

        setContentView(scroll);
        Ui.polish(this, scroll);
    }

    private void addParagraph(LinearLayout root, String text) {
        TextView body = new TextView(this);
        body.setText(text);
        body.setTextSize(17f);
        body.setLineSpacing(0f, 1.35f);
        body.setPadding(0, 0, 0, Ui.dp(this, 10));
        root.addView(body);
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "1.0";
        }
    }

    private void sendEmail() {
        try {
            Intent i = new Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + EMAIL));
            i.putExtra(Intent.EXTRA_SUBJECT, "Atari ST Speech");
            startActivity(i);
        } catch (Exception e) {
            Toast.makeText(this, EMAIL, Toast.LENGTH_LONG).show();
        }
    }

    private void open(String url) {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            Toast.makeText(this, url, Toast.LENGTH_LONG).show();
        }
    }
}
