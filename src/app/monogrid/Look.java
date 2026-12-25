package app.monogrid;

import android.graphics.Color;

/** Material 3 colour roles grown from one seed colour, dark or light, and one steady colour per track. */
final class Look {
    boolean dark = true;
    int seed;
    int surface, low, container, high, highest, on, soft, faint, line, primary, onPrimary, primaryBox, onPrimaryBox, second, onSecond, error, onError;

    /** Hues for tracks: calm, evenly bright, easy to tell apart. */
    private static final float[] HUES = {4, 262, 208, 38, 168, 320, 90, 232, 20, 190, 286, 130};

    void set(int seed, boolean dark) {
        this.seed = seed;
        this.dark = dark;
        float[] h = new float[3];
        Color.colorToHSV(seed, h);
        float hue = h[0], s = Math.min(1, h[1] * 1.2f);
        if (dark) {
            surface = tone(hue, 0.10f * s, 0.075f);
            low = tone(hue, 0.10f * s, 0.11f);
            container = tone(hue, 0.10f * s, 0.13f);
            high = tone(hue, 0.11f * s, 0.17f);
            highest = tone(hue, 0.11f * s, 0.215f);
            on = tone(hue, 0.03f * s, 0.91f);
            soft = tone(hue, 0.06f * s, 0.78f);
            faint = tone(hue, 0.07f * s, 0.63f);
            line = tone(hue, 0.10f * s, 0.29f);
            primary = tone(hue, 0.34f * s, 0.90f);
            onPrimary = tone(hue, 0.70f * s, 0.20f);
            primaryBox = tone(hue, 0.52f * s, 0.38f);
            onPrimaryBox = tone(hue, 0.14f * s, 0.95f);
            second = tone(hue, 0.24f * s, 0.29f);
            onSecond = tone(hue, 0.10f * s, 0.91f);
            error = 0xFFF2B8B5;
            onError = 0xFF601410;
        } else {
            surface = tone(hue, 0.015f * s, 0.985f);
            low = tone(hue, 0.025f * s, 0.965f);
            container = tone(hue, 0.035f * s, 0.945f);
            high = tone(hue, 0.045f * s, 0.925f);
            highest = tone(hue, 0.055f * s, 0.90f);
            on = tone(hue, 0.10f * s, 0.12f);
            soft = tone(hue, 0.12f * s, 0.30f);
            faint = tone(hue, 0.10f * s, 0.44f);
            line = tone(hue, 0.06f * s, 0.79f);
            primary = tone(hue, 0.72f * s, 0.55f);
            onPrimary = 0xFFFFFFFF;
            primaryBox = tone(hue, 0.18f * s, 0.97f);
            onPrimaryBox = tone(hue, 0.80f * s, 0.24f);
            second = tone(hue, 0.13f * s, 0.90f);
            onSecond = tone(hue, 0.45f * s, 0.18f);
            error = 0xFFB3261E;
            onError = 0xFFFFFFFF;
        }
    }

    private static int tone(float hue, float s, float v) { return Color.HSVToColor(new float[]{hue, s, v}); }

    /** Main colour of a track: note blocks, faders, meters. */
    int track(int t) { return dark ? tone(HUES[t % 12], 0.42f, 0.90f) : tone(HUES[t % 12], 0.62f, 0.72f); }

    /** Quiet version for backgrounds of clips and chips. */
    int trackBox(int t) { return dark ? tone(HUES[t % 12], 0.46f, 0.32f) : tone(HUES[t % 12], 0.16f, 0.96f); }

    /** Text and pictures on {@link #trackBox}. */
    int onTrackBox(int t) { return dark ? tone(HUES[t % 12], 0.14f, 0.96f) : tone(HUES[t % 12], 0.80f, 0.32f); }

    /** Text on {@link #track}. */
    int onTrack(int t) { return dark ? tone(HUES[t % 12], 0.75f, 0.18f) : 0xFFFFFFFF; }

    static int mix(int a, int b, float f) {
        f = Math.max(0, Math.min(1, f));
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }

    static int fade(int c, float alpha) { return c & 0xFFFFFF | Math.round(255 * Math.max(0, Math.min(1, alpha))) << 24; }
}
