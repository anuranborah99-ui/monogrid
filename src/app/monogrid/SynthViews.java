package app.monogrid;

import android.graphics.Path;

/** Pictures of the synth: wavetables, filter curves, envelopes, LFO shapes and effects. Drawing and the maths behind it, no touch. */
final class SynthViews {
    static final int FRAMES = 18, POINTS = 96;
    private static final float[][][] STACKS = new float[Wavetables.NAMES.length][][];
    /** Pictures of imported tables, which stay when the tables themselves leave memory. */
    private static final java.util.concurrent.ConcurrentHashMap<Integer, float[][]> OWN = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Path LINE = new Path();

    private SynthViews() {}

    // ---- wavetables ----

    /** A table as FRAMES waves of POINTS points, or null while the tables are still being built. */
    static float[][] stack(int table) {
        boolean own = Samples.info(table) != null;
        if (own) {
            float[][] s = OWN.get(table);
            if (s != null || Samples.wave(table) == null) return s;
            s = pictures(table);
            OWN.put(table, s);
            return s;
        }
        if (table < 0 || table >= STACKS.length) table = 0;
        if (STACKS[table] != null) return STACKS[table];
        return Wavetables.ready() ? STACKS[table] = pictures(table) : null;
    }

    private static float[][] pictures(int table) {
        float[][] s = new float[FRAMES][POINTS];
        for (int f = 0; f < FRAMES; f++) {
            float[] w = Wavetables.frame(table, f / (FRAMES - 1f));
            for (int i = 0; i < POINTS; i++) s[f][i] = w[Math.min(255, i * 256 / (POINTS - 1))];
        }
        return s;
    }

    /** Forgets a picture whose table was deleted or replaced. */
    static void forget(int table) { OWN.remove(table); }

    private static float cycle(float[] w, double p) {
        p = (p - Math.floor(p)) * w.length;
        int k = (int) p % w.length;
        float f = (float) (p - (int) p);
        return w[k] + (w[(k + 1) % w.length] - w[k]) * f;
    }

    /** What a warp does to one cycle. other: the next oscillator's wave, for the warps that need it. */
    static float[] warped(float[] w, int warp, float a, float[] other) {
        float[] out = new float[w.length * 2];
        double q = Math.pow(2, 3.5 * a), d;
        for (int i = 0; i < out.length; i++) {
            double p = i / (out.length - 1.0) * 0.9999, x = p;
            float g = 1;
            switch (warp) {
                case Params.W_SYNC: x = p * q; break;
                case Params.W_SOFT_SYNC: x = p * q; d = 1 - p * p; g = (float) (1 - Math.min(1, (q - 1) * 4) * (1 - d * d)); break;
                case Params.W_BEND: d = p < 0.5 ? 2 * p : 2 * p - 2; x = d / (1 + 12 * a * a * (1 - Math.abs(d))) / 2; break;
                case Params.W_PWM: x = p / (1 - 0.95 * a); if (x >= 1) x = 0; break;
                case Params.W_ASYM: d = 0.5 - 0.48 * a; x = p < d ? 0.5 * p / d : 0.5 + 0.5 * (p - d) / (1 - d); break;
                case Params.W_MIRROR: x = p < 0.5 ? 2 * p : 2 - 2 * p; break;
                case Params.W_FLIP: g = p < 1 - 0.5 * a ? 1 : -1; break;
                case Params.W_QUANTIZE: d = Math.rint(Math.pow(2, 9 - 7.4 * a)); x = (Math.floor(p * d) + 0.5) / d; break;
                case Params.W_FORMANT: d = Math.pow(2, 3 * a); x = p * d; g = (float) (1 + Math.min(1, (d - 1) * 4) * (1.4 * 16 * p * p * (1 - p) * (1 - p) - 1)); break;
                case Params.W_FM: x = p + cycle(other, p) * 1.6 * a * a; break;
                case Params.W_AM: g = 1 + a * (0.5f * cycle(other, p) - 0.5f); break;
                case Params.W_RING: g = 1 + a * (1.2f * cycle(other, p) - 1); break;
                case Params.W_FEEDBACK: x = p + cycle(w, p) * 0.32 * a * a; break;
                default:
            }
            float y = cycle(w, x) * g;
            if (warp == Params.W_MIRROR) y = cycle(w, p) + (y - cycle(w, p)) * a;
            out[i] = y;
        }
        return out;
    }

    /** The whole table in depth, position 0 in front, with the wave being heard on top. */
    static void table(Ui u, float l, float t, float r, float b, int table, float pos, float[] heard, int color, boolean on) {
        float[][] s = stack(table);
        float w = r - l, h = b - t, dx = w * 0.17f, dy = h * 0.44f, wide = w - dx, amp = h * 0.2f, base = b - amp - 5;
        if (s == null) { u.text("Building the waves", (l + r) / 2, (t + b) / 2, Ui.NOTE, u.k.faint, Ui.CENTRE); return; }
        u.stroke.setStrokeWidth(1);
        for (int f = FRAMES - 1; f >= 0; f--) {
            float z = f / (FRAMES - 1f), near = 1 - Math.min(1, Math.abs(z - pos) * 2.4f);
            wave(s[f], l + z * dx, base - z * dy, wide, amp);
            u.stroke.setColor(Look.fade(on ? color : u.k.faint, 0.16f + 0.3f * near));
            u.c.drawPath(LINE, u.stroke);
        }
        float x = l + pos * dx, y = base - pos * dy;
        wave(heard, x, y, wide, amp);
        u.stroke.setColor(on ? color : u.k.faint);
        u.stroke.setStrokeWidth(2.2f);
        u.c.drawPath(LINE, u.stroke);
        LINE.lineTo(x + wide, y);
        LINE.lineTo(x, y);
        LINE.close();
        u.fill.setColor(Look.fade(on ? color : u.k.faint, 0.2f));
        u.c.drawPath(LINE, u.fill);
    }

    private static void wave(float[] w, float x, float y, float wide, float amp) {
        LINE.rewind();
        for (int i = 0; i < w.length; i++) {
            float q = x + wide * i / (w.length - 1), z = y - Math.max(-1.25f, Math.min(1.25f, w[i])) * amp;
            if (i == 0) LINE.moveTo(q, z); else LINE.lineTo(q, z);
        }
    }

    /** One wave as a thin line. */
    static void small(Ui u, float[] w, float l, float t, float r, float b, int color, float width) {
        if (w == null) return;
        wave(w, l, (t + b) / 2, r - l, (b - t) / 2);
        u.stroke.setColor(color);
        u.stroke.setStrokeWidth(width);
        u.c.drawPath(LINE, u.stroke);
    }

    /** Draws the values as a line with a soft fill below. y is 0 to 1. */
    static void curve(Ui u, float[] y, float l, float t, float r, float b, int color, float width, float fill) {
        LINE.rewind();
        for (int i = 0; i < y.length; i++) {
            float x = l + (r - l) * i / (y.length - 1), q = b - (b - t) * Math.max(-0.02f, Math.min(1, y[i]));
            if (i == 0) LINE.moveTo(x, q); else LINE.lineTo(x, q);
        }
        u.stroke.setColor(color);
        u.stroke.setStrokeWidth(width);
        u.c.drawPath(LINE, u.stroke);
        if (fill <= 0) return;
        LINE.lineTo(r, b);
        LINE.lineTo(l, b);
        LINE.close();
        u.fill.setColor(Look.fade(color, fill));
        u.c.drawPath(LINE, u.fill);
    }

    // ---- filters ----

    /** Lowest and highest loudness in a filter picture, in dB. */
    static final float LOW_DB = -36, HIGH_DB = 24;
    private static final double[][] MOUTH = {{310, 640, 2450}, {430, 830, 2600}, {720, 1180, 2650}, {450, 1850, 2650}, {290, 2250, 3000}};

    /** Complex answer of one filter at a frequency, into re and im of h. */
    private static void filter(int type, double cut, double q, double drive, double mix, double f, double[] h) {
        double fc = Params.hz(cut), x = f / fc, re = 1, im = 0;
        switch (type) {
            case Params.FT_OFF: h[0] = 1; h[1] = 0; return;
            case Params.FT_LADDER24: case Params.FT_LADDER12: case Params.FT_ACID: {
                double k = (type == Params.FT_ACID ? 3.9 : 4.2) * Math.min(1, q), m = 1 / (1 + x * x), a = m, b = -x * m;
                double a2 = a * a - b * b, b2 = 2 * a * b, a4 = a2 * a2 - b2 * b2, b4 = 2 * a2 * b2;
                double d = 1 + k * a4, e = k * b4, n = d * d + e * e, g = 1 + 0.55 * k * (type == Params.FT_ACID ? 0.6 : 1);
                double p = type == Params.FT_LADDER12 ? a2 : a4, s = type == Params.FT_LADDER12 ? b2 : b4;
                re = g * (p * d + s * e) / n;
                im = g * (s * d - p * e) / n;
                break;
            }
            case Params.FT_COMB: case Params.FT_COMB_NEG: {
                boolean neg = type == Params.FT_COMB_NEG;
                double fb = 0.996 * (1 - Math.pow(1 - q, 2.2)) * Math.exp(-x / 14), w = 2 * Math.PI * x * (neg ? 0.5 : 1);
                if (neg) fb = -fb;
                double d = 1 - fb * Math.cos(w), e = fb * Math.sin(w), n = d * d + e * e, g = Math.sqrt(1 - fb * fb * 0.9);
                re = g * d / n;
                im = -g * e / n;
                break;
            }
            case Params.FT_FORMANT: {
                double y = Math.max(0, Math.min(4, (cut * 9.9658 - 1.2) / 2.05)), damp = 0.42 * Math.pow(2, -3.2 * q);
                int k = Math.min(3, (int) y);
                re = 0;
                for (int i = 0; i < 3; i++) {
                    double z = f / (MOUTH[k][i] * Math.pow(MOUTH[k + 1][i] / MOUTH[k][i], y - k)), d = (1 - z * z) / (damp * z);
                    double n = (i == 0 ? 1.3 : i == 1 ? 0.8 : 0.4) / (1 + d * d);
                    re += n;
                    im -= n * d;
                }
                break;
            }
            case Params.FT_PHASER: {
                double w = -12 * Math.atan(x), a = Math.cos(w), b = Math.sin(w), k = 0.93 * q * 0.9, d = 1 - k * a, e = -k * b, n = d * d + e * e;
                re = 0.6 * (1 + (a * d + b * e) / n);
                im = 0.6 * (b * d - a * e) / n;
                break;
            }
            case Params.FT_CRUSH: {
                double w = Math.PI * f / (fc * 2.45);
                re = w < 0.01 ? 1 : Math.sin(w) / w;
                break;
            }
            default: {
                double k = type == Params.FT_SCREAM ? Math.max(0.09, 2 - 2.35 * q) : 1.6 * Math.pow(2, -6.06 * q), trim = type == Params.FT_SCREAM ? 1 : 1 - 0.35 * q;
                boolean steep = type == Params.FT_LOW24 || type == Params.FT_HIGH24, high = type == Params.FT_HIGH12 || type == Params.FT_HIGH24;
                pole(x, k, h);
                re = h[0] * trim;
                im = h[1] * trim;
                double a = re, x2 = x * x;
                if (high) { re *= -x2; im *= -x2; }
                else if (type == Params.FT_BAND) { double g = k * Math.pow(k, -0.43) * 1.3 * x; re = -im * g; im = a * g; }
                else if (type == Params.FT_NOTCH) { re *= (1 - x2) / trim; im *= (1 - x2) / trim; }
                if (steep) {
                    pole(x, 1.5, h);
                    double c = high ? -x2 : 1, p = re;
                    re = (p * h[0] - im * h[1]) * c;
                    im = (p * h[1] + im * h[0]) * c;
                }
            }
        }
        h[0] = 1 + (re - 1) * mix;
        h[1] = im * mix;
    }

    private static void pole(double x, double k, double[] h) {
        double d = 1 - x * x, e = k * x, n = d * d + e * e + 1e-9;
        h[0] = d / n;
        h[1] = -e / n;
    }

    private static float level(double re, double im) {
        double db = 4.3429 * Math.log(re * re + im * im + 1e-12);
        return (float) ((db - LOW_DB) / (HIGH_DB - LOW_DB));
    }

    /** Loudness over pitch, 20 Hz to 20 kHz. which: filter 0 or 1, or 2 for both together as they are routed. cut and res replace the stored values of the chosen filter. */
    static float[] response(float[] p, int which, float cut, float res, int points) {
        float[] y = new float[points];
        double[] a = new double[2], b = new double[2];
        int f2 = Params.FILTER + Params.FILTER_SIZE;
        boolean both = p[Params.FILTER] > 0.5f && p[f2] > 0.5f, side = p[Params.F_ROUTE] > 0.5f && both;
        for (int i = 0; i < points; i++) {
            double f = Params.hz(i / (points - 1.0));
            if (which < 2) { one(p, which, cut, res, f, a); y[i] = level(a[0], a[1]); continue; }
            one(p, 0, p[Params.FILTER + 1], p[Params.FILTER + 2], f, a);
            one(p, 1, p[f2 + 1], p[f2 + 2], f, b);
            if (side) y[i] = level((a[0] + b[0]) * 0.7, (a[1] + b[1]) * 0.7);
            else y[i] = level(a[0] * b[0] - a[1] * b[1], a[0] * b[1] + a[1] * b[0]);
        }
        return y;
    }

    /** Height of a filter's curve at its own cutoff. */
    static float point(float[] p, int which, float cut, float res) {
        double[] h = new double[2];
        one(p, which, cut, res, Params.hz(cut), h);
        return level(h[0], h[1]);
    }

    private static void one(float[] p, int which, float cut, float res, double f, double[] h) {
        int at = Params.FILTER + which * Params.FILTER_SIZE;
        filter(Math.round(p[at]), cut, res, p[at + Params.F_DRIVE], p[at + Params.F_MIX], f, h);
    }

    // ---- envelopes ----

    /** Room for each stage, as part of the width. */
    static final float ATTACK = 0.25f, HOLD = 0.13f, DECAY = 0.25f, STAY = 0.09f, RELEASE = 0.21f;

    /** Corners of the envelope picture: x of peak, end of hold, end of decay, end of sustain, end of release; then y of sustain. */
    static float[] corners(float[] p, int e, float l, float t, float r, float b) {
        int at = Params.ENV + e * Params.ENV_SIZE;
        float w = r - l, x = l + w * ATTACK * p[at], h = x + w * 0.045f + w * HOLD * p[at + 1], d = h + w * 0.02f + w * DECAY * p[at + 2], s = d + w * STAY;
        return new float[]{x, h, d, s, s + w * 0.01f + w * RELEASE * p[at + 4], b - (b - t) * p[at + 3]};
    }

    static void envelope(Ui u, float[] p, int e, float l, float t, float r, float b, int color, float width, float fill) {
        float[] c = corners(p, e, l, t, r, b);
        LINE.rewind();
        LINE.moveTo(l, b);
        for (int i = 1; i <= 16; i++) LINE.lineTo(l + (c[0] - l) * i / 16, b - (b - t) * (float) (1.25 * (1 - Math.exp(-1.6094 * i / 16))));
        LINE.lineTo(c[1], t);
        for (int i = 1; i <= 20; i++) LINE.lineTo(c[1] + (c[2] - c[1]) * i / 20, c[5] + (t - c[5]) * (float) fall(i / 20.0));
        LINE.lineTo(c[3], c[5]);
        for (int i = 1; i <= 20; i++) LINE.lineTo(c[3] + (c[4] - c[3]) * i / 20, b + (c[5] - b) * (float) fall(i / 20.0));
        u.stroke.setColor(color);
        u.stroke.setStrokeWidth(width);
        u.c.drawPath(LINE, u.stroke);
        LINE.close();
        u.fill.setColor(Look.fade(color, fill));
        u.c.drawPath(LINE, u.fill);
    }

    private static double fall(double x) { return (Math.exp(-3.6 * x) - Math.exp(-3.6)) / (1 - Math.exp(-3.6)); }

    // ---- LFOs ----

    private static final float[] STEPS = {0.35f, 0.9f, 0.15f, 0.65f, 1, 0.45f, 0.05f, 0.75f};

    /** Height of an LFO shape at phase x, 0 to 1. The two random shapes show an example. */
    static float shape(int shape, float x, float[] drawn) {
        x = Math.max(0, Math.min(0.99999f, x));
        switch (shape) {
            case 0: return 0.5f + 0.5f * (float) Math.sin(2 * Math.PI * x);
            case 1: { float p = (x + 0.25f) % 1; return 1 - Math.abs(2 * p - 1); }
            case 2: return x;
            case 3: return 1 - x;
            case 4: return x < 0.5f ? 1 : 0;
            case 5: return STEPS[(int) (x * 8)];
            case 6: { float p = x * 7; int k = (int) p; float f = p - k; return STEPS[k] + (STEPS[k + 1] - STEPS[k]) * f * f * (3 - 2 * f); }
            default: { float p = x * (Project.DRAW - 1); int k = Math.min(Project.DRAW - 2, (int) p); return drawn[k] + (drawn[k + 1] - drawn[k]) * (p - k); }
        }
    }

    static float[] shape(int shape, float[] drawn, int points) {
        float[] y = new float[points];
        for (int i = 0; i < points; i++) y[i] = shape(shape, i / (points - 1f), drawn);
        return y;
    }

    // ---- effects ----

    private static final String[] GATE = {"9999999999999999", "0909090909090909", "9059905990599059", "9096909690969069", "9009060090090909"};

    /** A small picture of what an effect does with its present settings. */
    static void effect(Ui u, int fx, float[] p, float l, float t, float r, float b, int color) {
        int at = Params.fx(fx, 0), n = Math.max(24, (int) (r - l) / 3);
        float w = r - l, h = b - t, mid = (t + b) / 2;
        float[] y = new float[n];
        int grid = Look.fade(u.k.faint, 0.25f);
        switch (fx) {
            case Params.X_DRIVE: {
                double pre = 1 + 14 * p[at + 2] * p[at + 2] * 2;
                for (int i = 0; i < n; i++) {
                    double x = Math.sin(4 * Math.PI * i / (n - 1)), v = x * pre, z;
                    switch (Math.round(p[at + 1])) {
                        case 1: z = Math.max(-1, Math.min(1, v)); break;
                        case 2: z = v > 0 ? Math.tanh(v) : 0.7 * Math.tanh(v * 0.6); break;
                        case 3: z = Math.sin(v * 1.4); break;
                        case 4: { double k = Math.pow(2, 5 - 4.2 * p[at + 2]); z = Math.rint(x * k) / k; break; }
                        case 5: { int k = 1 + (int) (p[at + 2] * n / 9); z = Math.sin(4 * Math.PI * (i / k * k) / (n - 1)); break; }
                        default: z = Math.tanh(v);
                    }
                    y[i] = (float) (0.5 + 0.46 * z);
                }
                u.rule(l, mid, r, mid, grid, 1);
                curve(u, y, l, t, r, b, color, 1.8f, 0);
                break;
            }
            case Params.X_CHORUS: {
                int voices = Math.round(p[at + 1]) == 2 ? 3 : 2;
                double turns = 1 + 4 * p[at + 2];
                for (int k = 0; k < voices; k++) {
                    for (int i = 0; i < n; i++) y[i] = (float) (0.5 + (0.08 + 0.38 * p[at + 3]) * Math.sin(2 * Math.PI * (turns * i / (n - 1) + k / (double) voices)));
                    curve(u, y, l, t, r, b, Look.fade(color, 1 - 0.3f * k), 1.8f, 0);
                }
                break;
            }
            case Params.X_PHASER: {
                double[] z = new double[2];
                for (int k = 0; k < 2; k++) {
                    double c = p[at + 4] + (k == 0 ? -0.09 : 0.09) * p[at + 2];
                    for (int i = 0; i < n; i++) { filter(Params.FT_PHASER, c, p[at + 3] * 0.8, 0, 1, Params.hz(i / (n - 1.0)), z); y[i] = level(z[0], z[1]) * 1.25f; }
                    curve(u, y, l, t, r, b, k == 0 ? color : Look.fade(color, 0.35f), 1.8f, k == 0 ? 0.12f : 0);
                }
                break;
            }
            case Params.X_EQ: {
                for (int i = 0; i < n; i++) y[i] = 0.5f + equal(p, at, Params.hz(i / (n - 1.0))) / 38;
                u.rule(l, mid, r, mid, grid, 1);
                curve(u, y, l, t, r, b, color, 1.8f, 0.12f);
                float x = l + w * p[at + 3];
                u.dot(x, b - h * (0.5f + equal(p, at, Params.hz(p[at + 3])) / 38), 3.5f, color);
                break;
            }
            case Params.X_COMP: {
                double thr = -9 - 28 * p[at + 2], ratio = Math.round(p[at + 1]) == 1 ? 0.85 : 0.35 + 0.35 * p[at + 2];
                for (int i = 0; i < n; i++) {
                    double x = -60 + 60.0 * i / (n - 1), z = x;
                    if (x > thr) z -= (x - thr) * ratio;
                    if (Math.round(p[at + 1]) == 2 && x < thr - 8) z += (thr - 8 - x) * 0.5 * p[at + 2];
                    y[i] = (float) ((z + 60) / 60);
                }
                u.rule(l, b, r, t, grid, 1);
                curve(u, y, l, t, r, b, color, 1.8f, 0.12f);
                u.dot(l + w * (float) ((thr + 60) / 60), b - h * (float) ((thr + 60) / 60), 3.5f, color);
                break;
            }
            case Params.X_GATE: {
                int type = Math.round(p[at + 2]);
                float len = 0.05f + 0.95f * p[at + 3], s = w / 16;
                for (int i = 0; i < 16; i++) {
                    float x = l + i * s, v = type == 5 ? 1 : (GATE[type].charAt(i) - '0') / 9f, e = x + Math.max(1.5f, (s - 1.5f) * len);
                    u.round(x, b - 2, x + s - 1.5f, b, 1, grid);
                    if (type == 5) {
                        LINE.rewind();
                        LINE.moveTo(x, b);
                        LINE.quadTo(x + (e - x) * 0.7f, b, e, t);
                        LINE.lineTo(e, b);
                        LINE.close();
                        u.fill.setColor(Look.fade(color, 0.8f));
                        u.c.drawPath(LINE, u.fill);
                    } else if (v > 0) u.round(x, b - h * v, e, b, 2, Look.fade(color, 0.8f));
                }
                break;
            }
            case Params.X_DELAY: {
                float step = Math.max(9, w * Params.DIVISION[Math.round(p[at + 1])] / 32), v = 1;
                boolean ping = Math.round(p[at + 4]) == 0;
                u.rule(l, mid, r, mid, grid, 1);
                float x = l + 3;
                for (int i = 0; x < r - 2 && v > 0.03f; i++) {
                    int c = i == 0 ? u.k.soft : Look.fade(color, 0.35f + 0.65f * v);
                    float q = (h / 2 - 1) * (float) Math.sqrt(v);
                    boolean up = i == 0 || !ping || i % 2 == 1, down = i == 0 || !ping || i % 2 == 0;
                    u.round(x - 2, mid - (up ? q : 0), x + 2, mid + (down ? q : 0), 2, c);
                    v = i == 0 ? 0.35f + 0.6f * p[at + 5] : v * (0.05f + 0.93f * p[at + 2]);
                    x += step;
                }
                break;
            }
            default: {
                boolean gate = Math.round(p[at + 1]) == 4;
                float pre = w * 0.25f * p[at + 4], len = w * (0.12f + 0.8f * p[at + 2]);
                u.round(l, t, l + 3, b, 1.5f, u.k.soft);
                for (float x = l + 6 + pre; x < r; x += 4) {
                    float a = (x - l - 6 - pre) / len, v = gate ? (a < 0.6f ? 0.75f : 0) : (float) Math.exp(-3.2 * a);
                    v *= 0.75f + 0.25f * (float) Math.abs(Math.sin(x * 12.9898));
                    if (v < 0.03f) continue;
                    u.round(x, b - h * v * 0.9f, x + 2, b, 1, Look.fade(color, 0.35f + 0.6f * v));
                }
            }
        }
    }

    /** Equaliser gain in dB at a frequency. */
    private static float equal(float[] p, int at, double f) {
        double lo = f / 110, hi = f / 6500, m = (f / Params.hz(p[at + 3]) - Params.hz(p[at + 3]) / f) / 1.1;
        double db = 30 * (p[at + 1] - 0.5) / (1 + lo * lo) + 30 * (p[at + 2] - 0.5) / (1 + m * m) + 30 * (p[at + 4] - 0.5) * hi * hi / (1 + hi * hi);
        if (p[at + 5] > 0) { double x = Math.pow(f / Params.hz(p[at + 5]), 4); db += 4.3429 * Math.log(x / (1 + x) + 1e-9); }
        return (float) Math.max(-20, Math.min(20, db));
    }

    // ---- drums ----

    /** A drum sound with the part that is faded out by a short length shown pale. */
    static void drum(Ui u, float[] d, float length, float l, float t, float r, float b, int color) {
        float mid = (t + b) / 2, h = (b - t) / 2;
        if (d == null) { u.text("Building the sound", (l + r) / 2, mid, Ui.NOTE, u.k.faint, Ui.CENTRE); return; }
        int n = (int) ((r - l) / 2.5f), per = Math.max(1, d.length / n), skip = Math.max(1, per / 40);
        double x = 1 - length, k = x <= 0.001 ? 0 : 85 * Math.pow(x, 3.2) / Synth.SR;
        for (int i = 0; i < n; i++) {
            float top = 0;
            for (int j = i * per; j < Math.min(d.length, (i + 1) * per); j += skip) top = Math.max(top, Math.abs(d[j]));
            float q = l + i * 2.5f, whole = Math.max(0.6f, top * h), now = (float) (whole * Math.exp(-k * i * per));
            if (k > 0) u.round(q, mid - whole, q + 1.6f, mid + whole, 0.8f, Look.fade(color, 0.22f));
            if (now > 0.4f) u.round(q, mid - now, q + 1.6f, mid + now, 0.8f, color);
        }
    }
}
