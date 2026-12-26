package app.monogrid;

import android.graphics.Color;

/** Material 3 colour roles grown from one seed colour, dark or light, and one steady colour per track. */
final class Look {
    boolean dark = true;
    int seed;
    int surface, low, container, high, highest, on, soft, faint, line, primary, onPrimary, primaryBox, onPrimaryBox, second, onSecond, error, onError;

    /** Hues for tracks: vivid, evenly bright, neighbours far apart. */
    private static final float[] HUES = {25, 298, 248, 82, 172, 355, 125, 275, 50, 212, 326, 148};
    /** Colour roles of every track, as Material pairs them: main with text on it, container with text on it. */
    private final int[] main = new int[12], onMain = new int[12], box = new int[12], onBox = new int[12];

    void set(int seed, boolean dark) {
        this.seed = seed;
        this.dark = dark;
        float[] h = new float[3];
        Color.colorToHSV(seed, h);
        float hue = h[0], s = Math.min(1, h[1] * 1.2f);
        if (dark) {
            surface = tone(hue, 0.18f * s, 0.08f);
            low = tone(hue, 0.18f * s, 0.115f);
            container = tone(hue, 0.18f * s, 0.14f);
            high = tone(hue, 0.19f * s, 0.18f);
            highest = tone(hue, 0.19f * s, 0.225f);
            on = tone(hue, 0.03f * s, 0.91f);
            soft = tone(hue, 0.06f * s, 0.78f);
            faint = tone(hue, 0.07f * s, 0.63f);
            line = tone(hue, 0.10f * s, 0.29f);
            primary = tone(hue, 0.44f * s, 0.96f);
            onPrimary = tone(hue, 0.70f * s, 0.20f);
            primaryBox = under(hue, 0.62f * s, 0.46f, onPrimaryBox = tone(hue, 0.14f * s, 0.95f));
            second = tone(hue, 0.42f * s, 0.36f);
            onSecond = tone(hue, 0.10f * s, 0.91f);
            error = 0xFFF2B8B5;
            onError = 0xFF601410;
        } else {
            surface = tone(hue, 0.02f * s, 0.99f);
            low = tone(hue, 0.04f * s, 0.97f);
            container = tone(hue, 0.055f * s, 0.955f);
            high = tone(hue, 0.07f * s, 0.94f);
            highest = tone(hue, 0.085f * s, 0.92f);
            on = tone(hue, 0.10f * s, 0.12f);
            soft = tone(hue, 0.12f * s, 0.30f);
            faint = tone(hue, 0.10f * s, 0.44f);
            line = tone(hue, 0.06f * s, 0.79f);
            primary = under(hue, 0.72f * s, 0.55f, surface);
            onPrimary = 0xFFFFFFFF;
            primaryBox = tone(hue, 0.18f * s, 0.97f);
            onPrimaryBox = tone(hue, 0.80f * s, 0.24f);
            second = tone(hue, 0.22f * s, 0.94f);
            onSecond = tone(hue, 0.45f * s, 0.18f);
            error = 0xFFB3261E;
            onError = 0xFFFFFFFF;
        }
        for (int i = 0; i < 12; i++) {
            float t = HUES[i];
            boolean warm = t > 40 && t < 135; // yellows only look yellow when they are light
            float l = dark ? warm ? 0.82f : 0.75f : 0.62f;
            main[i] = seen(l, dark ? 0.20f : 0.22f, t);
            while (!dark && contrast(main[i], 0xFFFFFFFF) < 4.6) main[i] = seen(l -= 0.01f, 0.22f, t); // as bright as white text on it allows
            onMain[i] = dark ? seen(0.22f, 0.07f, t) : 0xFFFFFFFF;
            box[i] = dark ? seen(0.37f, 0.12f, t) : seen(0.91f, 0.08f, t);
            onBox[i] = dark ? seen(0.93f, 0.05f, t) : seen(0.34f, 0.12f, t);
        }
    }

    /** Material's measure of how well a colour can be read on another: 4.5 for text, 3 for pictures. */
    static double contrast(int a, int b) {
        double x = Color.luminance(a), y = Color.luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** The tone, darkened as far as the light colour beside it needs. */
    private static int under(float hue, float s, float v, int light) {
        int c = tone(hue, s, v);
        while (v > 0 && contrast(c, light) < 4.6) c = tone(hue, s, v -= 0.01f);
        return c;
    }

    private static int tone(float hue, float s, float v) { return Color.HSVToColor(new float[]{hue, s, v}); }

    /** Main colour of a track: note blocks, faders, meters. */
    int track(int t) { return main[t % 12]; }

    /** Quiet version for backgrounds of clips and chips. */
    int trackBox(int t) { return box[t % 12]; }

    /** Text and pictures on {@link #trackBox}. */
    int onTrackBox(int t) { return onBox[t % 12]; }

    /** Text on {@link #track}. */
    int onTrack(int t) { return onMain[t % 12]; }

    /** A touch of the track's colour over a surface, for its row, card or an empty box. */
    int tint(int surface, int t, float amount) { return mix(surface, box[t % 12], amount); }

    /** The colour with this lightness (0 to 1), strength and hue as the eye sees them (OKLCH). Too strong ones become as strong as the screen can show. */
    static int seen(float light, float strength, float hue) {
        double a = Math.cos(Math.toRadians(hue)), b = Math.sin(Math.toRadians(hue)), low = 0, high = strength;
        double[] c = new double[3];
        for (int i = 0; i < 12; i++) {
            double x = i == 0 ? high : (low + high) / 2;
            boolean fits = linear(light, a * x, b * x, c);
            if (fits) low = x; else high = x;
            if (fits && i == 0) break;
        }
        linear(light, a * low, b * low, c);
        int r = 0xFF;
        for (double v : c) {
            v = Math.max(0, Math.min(1, v));
            r = r << 8 | (int) Math.round(255 * (v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - 0.055));
        }
        return r;
    }

    /** OKLab to red, green and blue light. False when the screen cannot show it. */
    private static boolean linear(double light, double a, double b, double[] c) {
        double l = Math.pow(light + 0.3963377774 * a + 0.2158037573 * b, 3), m = Math.pow(light - 0.1055613458 * a - 0.0638541728 * b, 3),
                s = Math.pow(light - 0.0894841775 * a - 1.2914855480 * b, 3);
        c[0] = 4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s;
        c[1] = -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s;
        c[2] = -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s;
        for (double v : c) if (v < -0.0005 || v > 1.0005) return false;
        return true;
    }

    static int mix(int a, int b, float f) {
        f = Math.max(0, Math.min(1, f));
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f), (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }

    static int fade(int c, float alpha) { return c & 0xFFFFFF | Math.round(255 * Math.max(0, Math.min(1, alpha))) << 24; }
}
