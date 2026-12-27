# Atari ST Speech for Android

The speech program of the Atari ST computer, as an Android text to speech engine, made from
Muhammed Musthafa R V Edappal's own NVDA add-on (Atari ST Speech 1.0.0). The engine is the
add-on's engine, ported to Java line by line, so the phone sounds like the add-on.

## What is in here

    AndroidManifest.xml        the app, its screen and the text to speech engine service
    assets/cmudict.bin         the CMU pronouncing dictionary, 117,478 entries, sorted
    src/com/musthafa/atarist/
        Tables.java            every synthesis table, generated from the add-on's own modules
        ReciterTables.java     the letter-rule tables and the letter offsets
        Synth.java             phoneme string to speech parameter frames (all seven stages)
        Audio.java             frames to 22050 Hz 16-bit samples (the YM2149 renderer)
        Reciter.java           letters to phonemes, the add-on's rule walker
        Cmu.java               dictionary lookup by binary search over the asset
        Num2Words.java         numbers as words
        Take.java              cutting a passage into speakable pieces
        Engine.java            the whole chain in one call, the add-on's own API
        TtsService.java        the text to speech engine Android talks to
        MainActivity.java      type something and speak it, the two sliders
        SettingsActivity.java  the same, as the engine's own settings screen
        Prefs.java             the sliders, kept, and the add-on's own mapping to engine numbers
        Speaker.java           plays the samples
        AboutActivity.java     what this app is, and one list of his details
        Ui.java                the look: colours, one button shape, one type and spacing scale
        Init.java              loads the dictionary once, in the background
    res/                       the theme, the engine's settings link, the launcher icon

## The engine is the add-on's engine

The port was checked against the add-on's own Python, not by ear. The Python was run with numpy
blocked, which is how it runs inside NVDA, and the Java engine was run over the same 180 cases:
26 sentences (including numbers, punctuation, capitals, a long passage and 24 random word
sentences), 4 phoneme strings, and 10 combinations of rate, pitch, monotone, syllable pitch and
subframe factor. For every case the phoneme string, the frame buffer and the raw samples are
byte for byte the same: 180 of 180, no differences.

Two Python details had to be carried across on purpose, because a plain translation gets them
wrong: `int(round(x))` in the subframe upsampler rounds halves to even (Java's `Math.rint`), and
`//` on a negative number floors rather than truncates (Java's `Math.floorDiv`).

The add-on ships its dictionary as a Python module of 117,478 entries; the app ships the same
entries as one sorted binary asset, looked up by binary search, so the words the add-on knows are
exactly the words the app knows, and every other word takes the reciter's rule path.

Rate and pitch are the add-on's own sums: engine rate is 79 halving every 35 slider steps, engine
pitch is 77 halving every 50, and the phone's own rate and pitch request is applied on top the way
the add-on's sliders are.

## Building

    ./build.sh

Needs JDK 17, Android build-tools (aapt2, d8, zipalign) and android.jar from a platform. Point it
at them with ANDROID_SDK, BT_DIR and PLATFORM_JAR if they are not in the usual places. The output
is `build/AtariSTSpeech-1.0-unsigned-aligned.apk`, unsigned: sign it with your own key.

    apksigner sign --ks mykey.jks --out AtariSTSpeech.apk build/AtariSTSpeech-1.0-unsigned-aligned.apk

## The About screen

One page: what this app is, how to choose it in Android's text to speech settings, and then the
developer's details as one list - his name, his email, his GitHub page and his Telegram. No other
screens hang off it.

## Using it as the phone's voice

1. Install the app.
2. Settings, Accessibility, Text to speech output, choose Atari ST Speech.
3. The gear beside it opens the rate and the pitch.

## TalkBack

Every control is a real control with its own name, one to a row, 56 dp tall at least. The sliders
are named and speak their own values. No control carries a content description for words it
already shows, the status line is not a live region, and nothing on the screen is said twice.

Telegram: https://t.me/Muhammed_musthafarvedappal
