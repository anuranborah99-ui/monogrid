package app.monogrid;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/** Band-limited wavetables, calculated once from harmonics or drawn shapes. */
final class Wavetables {
    /** Each octave has its own copy with half the harmonics, so high notes never fold back. */
    static final int MIPS = 10, TOP = 512;
    static final int[] BITS = {11, 11, 10, 10, 9, 9, 8, 8, 8, 8};
    private static final double TAU = Math.PI * 2;
    /** Working size for drawn shapes. */
    private static final int DRAW = 4096;

    /** One finished table. mip[m] holds all frames one after the other, each with one guard sample. */
    static final class Table {
        final int frames;
        final float[][] mip = new float[MIPS][];

        Table(int frames) {
            this.frames = frames;
            for (int m = 0; m < MIPS; m++) mip[m] = new float[frames * ((1 << BITS[m]) + 1)];
        }
    }

    /** Recipe of one table. x is the position, 0 to 1. */
    private abstract static class Def {
        final String group, name;
        final int frames;
        Def(String group, String name, int frames) { this.group = group; this.name = name; this.frames = frames; }
        abstract void make(double x, Spec s);
    }

    /** A drawn single cycle. p runs from 0 to 1. */
    private abstract static class Shape { abstract double at(double p); }

    /** Harmonics of one frame: cosine and sine parts. */
    private static final class Spec {
        final double[] c = new double[TOP + 1], s = new double[TOP + 1];
        final double[] re = new double[DRAW], im = new double[DRAW];

        void clear() { for (int h = 0; h <= TOP; h++) c[h] = s[h] = 0; }

        void add(int h, double a) { if (h > 0 && h <= TOP) s[h] += a; }

        void add(int h, double a, double phase) {
            if (h <= 0 || h > TOP) return;
            s[h] += a * Math.cos(TAU * phase);
            c[h] += a * Math.sin(TAU * phase);
        }

        /** Partial between two harmonics, shared by its neighbours. */
        void between(double h, double a) {
            int k = (int) h;
            add(k, a * (1 - h + k));
            add(k + 1, a * (h - k));
        }

        void saw(int every, double a) { for (int h = 1; h * every <= TOP; h++) add(h * every, a / h); }

        void draw(Shape w) {
            for (int i = 0; i < DRAW; i++) { re[i] = w.at(i / (double) DRAW); im[i] = 0; }
            take();
        }

        private void take() {
            fft(re, im, DRAW);
            for (int h = 1; h <= TOP; h++) { c[h] = 2 * re[h] / DRAW; s[h] = -2 * im[h] / DRAW; }
        }

        /** Bends the finished wave: 0 soft clip, 1 fold, 2 hard clip, 3 steps. Loudness is evened out first. */
        void bend(int kind, double k) {
            time(DRAW, TOP);
            double e = 1e-12;
            for (int i = 0; i < DRAW; i++) e += re[i] * re[i];
            double g = 0.5 / Math.sqrt(e / DRAW);
            for (int i = 0; i < DRAW; i++) {
                double v = re[i] * g * k;
                re[i] = kind == 0 ? Math.tanh(v) : kind == 1 ? Math.sin(v * 1.5) : kind == 2 ? Math.max(-1, Math.min(1, v)) : Math.rint(re[i] * g * 2 * k) / k;
                im[i] = 0;
            }
            take();
        }

        /** Multiplies the spectrum by a set of resonances, given as if the note were 110 Hz. */
        void shape(double[] f, double[] a, double width, double floor) {
            for (int h = 1; h <= TOP; h++) {
                double g = peaks(h * 110, f, a, width) + floor;
                c[h] *= g;
                s[h] *= g;
            }
        }

        /** Moves the phases to fixed random places, which makes a smoother, less buzzy wave. */
        void scatter(int seed, double amount) {
            for (int h = 2; h <= TOP; h++) {
                double t = TAU * amount * rnd(seed, h), x = Math.cos(t), y = Math.sin(t), q = c[h];
                c[h] = q * x + s[h] * y;
                s[h] = s[h] * x - q * y;
            }
        }

        /** Wave of n points into re, keeping harmonics up to top. */
        void time(int n, int top) {
            for (int i = 0; i < n; i++) re[i] = im[i] = 0;
            for (int h = 1; h <= Math.min(top, n / 2 - 1); h++) {
                re[h] = c[h] / 2;
                im[h] = s[h] / 2;
                re[n - h] = c[h] / 2;
                im[n - h] = -s[h] / 2;
            }
            // The forward transform of the mirrored spectrum is the wave itself.
            fft(re, im, n);
        }
    }

    // ---- maths helpers ----

    private static final double[] COS = new double[DRAW / 2], SIN = new double[DRAW / 2];
    static { for (int i = 0; i < DRAW / 2; i++) { COS[i] = Math.cos(TAU * i / DRAW); SIN[i] = Math.sin(TAU * i / DRAW); } }

    /** Turns n points into harmonics, in place. n is a power of two, at most DRAW. */
    static void fft(double[] re, double[] im, int n) {
        for (int i = 1, j = 0; i < n; i++) {
            int b = n >> 1;
            for (; (j & b) != 0; b >>= 1) j ^= b;
            j ^= b;
            if (i < j) {
                double t = re[i]; re[i] = re[j]; re[j] = t;
                t = im[i]; im[i] = im[j]; im[j] = t;
            }
        }
        for (int len = 2; len <= n; len <<= 1) {
            int half = len >> 1, step = DRAW / len;
            for (int k = 0; k < half; k++) {
                double wr = COS[k * step], wi = -SIN[k * step];
                for (int i = k; i < n; i += len) {
                    int j = i + half;
                    double xr = re[j] * wr - im[j] * wi, xi = re[j] * wi + im[j] * wr;
                    re[j] = re[i] - xr;
                    im[j] = im[i] - xi;
                    re[i] += xr;
                    im[i] += xi;
                }
            }
        }
    }

    /** Fixed random number 0 to 1. */
    private static double rnd(int a, int b) {
        int h = a * 0x9E3779B1 + b * 0x85EBCA77;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return ((h ^ h >>> 15) >>> 1) / 2147483648.0;
    }

    private static double lerp(double a, double b, double t) { return a + (b - a) * t; }

    private static double ease(double t) { t = Math.max(0, Math.min(1, t)); return t * t * (3 - 2 * t); }

    private static double frac(double p) { return p - Math.floor(p); }

    private static double db(double v) { return Math.pow(10, v / 20); }

    private static double sawAt(double p) { return 1 - 2 * frac(p); }

    /** Random value that drifts smoothly with x through n stations. */
    private static double drift(int seed, int h, double x, int n) {
        double y = x * n;
        int k = (int) y;
        return lerp(rnd(seed + k * 977, h), rnd(seed + (k + 1) * 977, h), ease(y - k));
    }

    private static double peaks(double hz, double[] f, double[] a, double width) {
        double v = 0;
        for (int i = 0; i < f.length; i++) {
            double w = f[i] * width + 40, d = (hz - f[i]) / w;
            v += a[i] / (1 + d * d);
        }
        return v;
    }

    /** Vocal resonances for a, e, i, o, u: five frequencies and five levels in decibels each. */
    private static final double[][] VOWEL = {
        {700, 1150, 2600, 3300, 4200}, {430, 1800, 2600, 3300, 4200}, {290, 2100, 2900, 3500, 4300}, {430, 820, 2600, 3200, 4000}, {330, 640, 2500, 3200, 4000}};
    private static final double[][] VOWEL_DB = {{0, -4, -12, -16, -24}, {0, -9, -10, -15, -24}, {0, -12, -14, -18, -26}, {0, -7, -18, -22, -30}, {0, -11, -24, -28, -34}};

    private static void vowels(double x, double[] f, double[] a, double tilt) {
        double y = x * 4;
        int k = Math.min(3, (int) y);
        double t = ease(y - k);
        for (int i = 0; i < 5; i++) {
            f[i] = VOWEL[k][i] * Math.pow(VOWEL[k + 1][i] / VOWEL[k][i], t);
            a[i] = db(lerp(VOWEL_DB[k][i], VOWEL_DB[k + 1][i], t) + tilt * i);
        }
    }

    private static final List<Def> LIST = new ArrayList<>();

    private static void add(Def d) { LIST.add(d); }

    // ---- the tables. Patches store the index, so only ever append. ----

    static {
        add(new Def("Basic", "Basic shapes", 13) { void make(double x, Spec s) {
            double y = x * 3;
            int k = Math.min(2, (int) y);
            for (int h = 1; h <= TOP; h++) s.add(h, lerp(basic(k, h), basic(k + 1, h), y - k));
        } });
        add(new Def("Basic", "Saw stack", 16) { void make(double x, Spec s) {
            int[] at = {2, 3, 4, 6, 8, 12};
            s.saw(1, 1);
            for (int i = 0; i < at.length; i++) s.saw(at[i], 0.85 * ease(x * 6 - i));
        } });
        add(new Def("Basic", "Pulse sweep", 32) { void make(double x, Spec s) { pulse(s, 0.5 - 0.47 * x, 1); } });
        add(new Def("Basic", "Sine to saw", 24) { void make(double x, Spec s) {
            double top = 0.8 * Math.pow(900, x);
            for (int h = 1; h <= TOP; h++) s.add(h, 1.0 / h / (1 + Math.pow(h / top, 5)));
        } });
        add(new Def("Basic", "Sine to square", 16) { void make(double x, Spec s) {
            double top = 0.8 * Math.pow(900, x);
            for (int h = 1; h <= TOP; h += 2) s.add(h, 1.0 / h / (1 + Math.pow(h / top, 4)));
        } });
        add(new Def("Basic", "Folded sine", 32) { void make(final double x, Spec s) {
            s.draw(new Shape() { double at(double p) { return Math.sin((1 + x * 11) * Math.sin(TAU * p)); } });
        } });
        add(new Def("Basic", "Folded triangle", 32) { void make(final double x, Spec s) {
            s.draw(new Shape() { double at(double p) {
                double t = (1 + x * 7) * (1 - 4 * Math.abs(frac(p + 0.25) - 0.5));
                return 1 - Math.abs(4 * frac(t / 4 + 0.25) - 2);
            } });
        } });
        add(new Def("Analog", "Analog saw", 16) { void make(final double x, Spec s) {
            // A capacitor charging: curved ramp, slow reset, rounder towards the end.
            final double k = 0.4 + 2.6 * x, back = 0.006 + 0.05 * x;
            s.draw(new Shape() { double at(double p) {
                double end = 1 - back;
                if (p > end) return lerp(-1, 1, ease((p - end) / back));
                return 1 - 2 * (1 - Math.exp(-k * p / end)) / (1 - Math.exp(-k));
            } });
        } });
        add(new Def("Analog", "Analog pulse", 32) { void make(final double x, Spec s) {
            final double w = 0.5 - 0.42 * x;
            s.draw(new Shape() { double at(double p) {
                double e = 0.004, up = Math.exp(-0.9 * p), dn = -Math.exp(-0.9 * (p - w));
                if (p < e) return lerp(-0.6, up, ease(p / e));
                return p < w ? up : p < w + e ? lerp(up, dn, ease((p - w) / e)) : dn;
            } });
        } });
        add(new Def("Analog", "Shark tooth", 16) { void make(double x, Spec s) {
            // Triangle leaning over into a saw, then towards a rounded pulse.
            double m = 0.5 + 0.485 * x;
            for (int h = 1; h <= TOP; h++) s.add(h, Math.sin(Math.PI * h * m) / (h * h * Math.PI * m * (1 - m)), h * m / 2 + 0.25);
        } });
        add(new Def("Analog", "Acid square", 16) { void make(final double x, Spec s) {
            final double k = 1 + 3.5 * x;
            s.draw(new Shape() { double at(double p) {
                double q = p < 0.47 ? p / 0.47 : (p - 0.47) / 0.53, v = Math.exp(-k * q) - 0.12 * Math.exp(-60 * q);
                return p < 0.47 ? v : -v;
            } });
        } });
        add(new Def("Analog", "Reese", 40) { void make(double x, Spec s) {
            // Two or three saws sliding past each other: the notches move with the position.
            for (int h = 1; h <= TOP; h++) {
                double a = 1.0 / Math.pow(h, 0.95);
                s.add(h, a);
                s.add(h, a, h * x);
                s.add(h, a * 0.55, 0.31 - h * x * 0.5);
            }
        } });
        add(new Def("Analog", "Rave hoover", 32) { void make(double x, Spec s) {
            pulse(s, 0.5 - 0.38 * x, 0.9);
            for (int h = 1; h <= TOP; h++) { s.add(h, 0.7 / h, h * 0.21 + x); if (h % 2 == 0) s.add(h, 1.1 / h, 0.1); }
        } });
        add(new Def("Analog", "Super saw", 32) { void make(double x, Spec s) {
            for (int h = 1; h <= TOP; h++) for (int v = 0; v < 5; v++) s.add(h, 1.0 / h, h * (v - 2) * 0.13 * x + (v == 2 ? 0 : 0.05 * v * x));
        } });
        add(new Def("Analog", "Warm octaves", 16) { void make(double x, Spec s) {
            for (int h = 1; h <= TOP; h++) {
                double a = Math.pow(h, -1.6 + 0.4 * x);
                s.add(h, a);
                s.add(h * 2, a * 0.9 * x, 0.12);
                s.add(h * 4, a * 0.6 * x * x, 0.31);
            }
        } });
        add(new Def("Digital", "Wave sweep", 32) { void make(double x, Spec s) {
            // The resonant sweep of early digital wavetable synths: one peak climbing over a dull saw.
            double at = 1 * Math.pow(48, x);
            for (int h = 1; h <= TOP; h++) {
                double d = Math.log(h / at) * 3.2;
                s.add(h, 0.35 / Math.pow(h, 1.3) + Math.exp(-d * d) / Math.sqrt(at));
            }
            s.scatter(19, 0.5);
        } });
        add(new Def("Digital", "Eight-bit waves", 32) { void make(double x, Spec s) {
            for (int h = 1; h <= 48; h++) {
                double g = Math.pow(drift(11, h, x, 8), 3) * 2.4 / Math.pow(h, 0.7);
                s.add(h, h == 1 ? 0.7 : g);
            }
            s.bend(3, 40);
        } });
        add(new Def("Digital", "Phase distortion", 32) { void make(final double x, Spec s) {
            final double m = 0.5 - 0.48 * x;
            s.draw(new Shape() { double at(double p) { return -Math.cos(TAU * (p < m ? 0.5 * p / m : 0.5 + 0.5 * (p - m) / (1 - m))); } });
        } });
        add(new Def("Digital", "Resonance", 40) { void make(final double x, Spec s) {
            final double r = 1 + 23 * x * x;
            s.draw(new Shape() { double at(double p) { return (1 - p) * Math.sin(TAU * p * r) + 0.35 * Math.sin(TAU * p); } });
        } });
        add(new Def("Digital", "FM soft", 32) { void make(double x, Spec s) { fm(s, 1, x * 6, 0); } });
        add(new Def("Digital", "FM hollow", 32) { void make(double x, Spec s) { fm(s, 2, x * 6, 0); } });
        add(new Def("Digital", "FM bright", 32) { void make(double x, Spec s) { fm(s, 3, x * 5, 0.4); } });
        add(new Def("Digital", "FM metal", 32) { void make(double x, Spec s) { fm(s, 7, x * 4, 0.8); } });
        add(new Def("Digital", "Sync saw", 56) { void make(final double x, Spec s) {
            final double r = 1 + 7 * x;
            s.draw(new Shape() { double at(double p) { return sawAt(p * r); } });
        } });
        add(new Def("Digital", "Sync sine", 40) { void make(final double x, Spec s) {
            final double r = 1 + 7 * x;
            s.draw(new Shape() { double at(double p) { return Math.sin(TAU * p * r); } });
        } });
        add(new Def("Digital", "Sync square", 40) { void make(final double x, Spec s) {
            final double r = 1 + 5 * x;
            s.draw(new Shape() { double at(double p) { return frac(p * r) < 0.5 ? 1 : -1; } });
        } });
        add(new Def("Digital", "Shredded saw", 24) { void make(double x, Spec s) {
            s.saw(1, 1);
            s.bend(3, 32 * Math.pow(0.05, x));
        } });
        add(new Def("Digital", "Fractal", 16) { void make(final double x, Spec s) {
            s.draw(new Shape() { double at(double p) {
                double v = 0, g = 1;
                for (int k = 0, f = 1; k < 7; k++, f *= 2 + (k & 1), g *= 0.25 + 0.6 * x) v += g * Math.sin(TAU * (f * p + 0.13 * k * x));
                return v;
            } });
        } });
        add(new Def("Vocal", "Vowels a e i o u", 33) { void make(double x, Spec s) {
            double[] f = new double[5], a = new double[5];
            vowels(x, f, a, 0);
            for (int h = 1; h <= TOP; h++) s.add(h, Math.pow(h, -0.75));
            s.shape(f, a, 0.09, 0.012);
            s.scatter(20, 0.35);
        } });
        add(new Def("Vocal", "Choir", 33) { void make(double x, Spec s) {
            double[] f = new double[5], a = new double[5];
            vowels(x, f, a, -2);
            for (int h = 1; h <= TOP; h++) s.add(h, Math.pow(h, -1.0) * (0.7 + 0.6 * rnd(5, h)));
            s.shape(f, a, 0.2, 0.05);
            s.scatter(21, 1);
        } });
        add(new Def("Vocal", "Talking", 33) { void make(double x, Spec s) {
            double[] f = new double[5], a = new double[5];
            vowels(x < 2 / 3.0 ? 1.5 * x : 2 - 1.5 * x, f, a, 3);
            for (int h = 1; h <= TOP; h++) s.add(h, Math.pow(h, -0.5));
            s.shape(f, a, 0.055, 0.01);
            s.bend(0, 2.5);
        } });
        add(new Def("Vocal", "Throat", 32) { void make(double x, Spec s) {
            // Overtone singing: a steady drone with one whistle moving up the harmonics.
            for (int h = 1; h <= TOP; h++) s.add(h, Math.pow(h, -1.25));
            double at = 5 + 11 * x;
            for (int h = 2; h <= 24; h++) { double d = h - at; s.add(h, 0.75 * Math.exp(-d * d * 1.6)); }
            s.scatter(8, 0.4);
        } });
        add(new Def("Keys", "Organ drawbars", 24) { void make(double x, Spec s) {
            // Sub, fifth, root, then the higher bars slide out one by one. Played one octave down inside the table.
            int[] at = {1, 3, 2, 4, 6, 8, 10, 12, 16};
            for (int i = 0; i < at.length; i++) s.add(at[i], i < 3 ? (i == 1 ? 0.7 : 0.9) : 0.85 * ease(x * 6 - (i - 3)), i * 0.17);
        } });
        add(new Def("Keys", "Pipe organ", 16) { void make(double x, Spec s) {
            int[] at = {1, 2, 4, 6, 8, 12, 16, 24, 32};
            for (int i = 0; i < at.length; i++) for (int h = 1; h <= 12; h++) {
                s.add(at[i] * h, Math.pow(h, -1.8) * (i < 2 ? 1 : 0.8 * ease(x * 7 - i + 2)), rnd(i, h));
            }
        } });
        add(new Def("Keys", "Tine piano", 16) { void make(final double x, Spec s) {
            // A tine swinging past a pickup: soft is nearly a sine, hard adds a growling bark and the metal bar.
            final double k = 0.15 + 1.5 * x;
            s.draw(new Shape() { double at(double p) {
                double y = Math.sin(TAU * p) * k + 0.28;
                return y / Math.pow(1 + y * y * 1.8, 1.5) / k + 0.07 * x * Math.sin(TAU * p * 7) + 0.03 * x * Math.sin(TAU * p * 20);
            } });
        } });
        add(new Def("Keys", "Reed piano", 16) { void make(final double x, Spec s) {
            final double k = 0.25 + 0.68 * x;
            s.draw(new Shape() { double at(double p) { return 1 / (1.02 - k * Math.sin(TAU * p)) + 0.25 * x * Math.sin(TAU * p * 2); } });
        } });
        add(new Def("Keys", "Clav", 16) { void make(double x, Spec s) {
            for (int h = 1; h <= TOP; h++) {
                double pick = Math.abs(Math.sin(Math.PI * h * 0.13)) * (0.35 + Math.abs(Math.sin(Math.PI * h * (0.23 + 0.05 * x))));
                s.add(h, pick * Math.pow(h, -1.5 + x) / (1 + Math.pow(h / (18 + 90 * x), 3)), h % 3 * 0.08);
            }
            s.scatter(14, 0.7);
        } });
        add(new Def("Keys", "Grand piano", 16) { void make(double x, Spec s) {
            for (int h = 1; h <= 200; h++) {
                double hammer = Math.abs(Math.sin(Math.PI * h / 7.6)) + 0.12;
                s.add(h, hammer * Math.pow(h, -1.0) * Math.exp(-h * lerp(0.42, 0.045, x)), rnd(3, h) * 0.6);
            }
        } });
        add(new Def("Keys", "Harpsichord", 16) { void make(double x, Spec s) {
            for (int h = 1; h <= 300; h++) {
                s.add(h, Math.abs(Math.sin(Math.PI * h * 0.09)) * Math.pow(h, -0.65) * Math.exp(-h * 0.02 * (1.4 - x)), rnd(16, h));
                s.add(h * 2, 0.8 * x * Math.abs(Math.sin(Math.PI * h * 0.17)) * Math.pow(h, -0.7) * Math.exp(-h * 0.03), 0.2);
            }
        } });
        add(new Def("Metal", "Bell partials", 24) { void make(double x, Spec s) {
            int[] at = {1, 2, 5, 7, 11, 16, 21, 29, 38, 50, 67};
            for (int i = 0; i < at.length; i++) s.add(at[i], Math.pow(0.52 + 0.4 * x, i) * (0.6 + 0.4 * Math.cos(TAU * (x * 2 + i * 0.37))), rnd(77, i));
        } });
        add(new Def("Metal", "Metallic", 32) { void make(double x, Spec s) {
            s.add(1, 0.5);
            for (int i = 1; i < 26; i++) s.between(1 + Math.pow(i, 1.35 + 0.2 * x) * 2.1, Math.pow(i, -0.45) * 0.5);
            s.scatter(31, 1);
        } });
        add(new Def("Metal", "Glass", 16) { void make(double x, Spec s) {
            int[] at = {1, 4, 9, 13, 22, 35, 51};
            for (int i = 0; i < at.length; i++) s.add(at[i], Math.exp(-i * lerp(1.7, 0.25, x)) * (1 - 0.5 * drift(6, i, x, 3)), rnd(4, i));
        } });
        add(new Def("Metal", "Gamelan", 24) { void make(double x, Spec s) {
            double[] at = {1, 2.7, 4.6, 6.2, 8.9, 13.4, 17.8, 26.1};
            for (int i = 0; i < at.length; i++) s.between(at[i] * (i == 0 ? 1 : 1 + 0.4 * x), i == 0 ? 1 : 0.9 * Math.pow(0.6 + 0.3 * x, i));
            s.scatter(9, 1);
        } });
        add(new Def("Chip", "Chip pulses", 13) { void make(double x, Spec s) {
            double[] w = {0.125, 0.25, 0.5, 0.75};
            double y = x * 3;
            int k = Math.min(2, (int) y);
            pulse(s, w[k], 1 - y + k);
            pulse(s, w[k + 1], y - k);
        } });
        add(new Def("Chip", "Four-bit triangle", 8) { void make(final double x, Spec s) {
            // Sixteen levels like a games console, down to four.
            final double n = Math.rint(15 - 12 * x);
            s.draw(new Shape() { double at(double p) { return Math.rint((1 - Math.abs(2 * frac(p + 0.25) - 1)) * n) / n * 2 - 1; } });
        } });
        add(new Def("Chip", "Four-bit waves", 16) { void make(final double x, Spec s) {
            // Thirty-two drawn steps, morphing between random hand-held-console waves.
            s.draw(new Shape() { double at(double p) {
                int i = (int) (p * 32);
                double base = Math.sin(TAU * (i + 0.5) / 32) * (1 - 0.6 * x) + (drift(40, i, x, 5) * 2 - 1) * (0.25 + 0.6 * x);
                return Math.rint(base * 7.5) / 7.5;
            } });
        } });
        add(new Def("Chip", "Bit saw", 16) { void make(final double x, Spec s) {
            final double n = Math.rint(32 * Math.pow(0.09, x));
            s.draw(new Shape() { double at(double p) { return 1 - 2 * Math.floor(p * n) / (n - 1); } });
        } });
        add(new Def("Instrument", "Brass", 16) { void make(double x, Spec s) {
            // Louder is brighter: the peak of the horn stays, the slope above it opens.
            for (int h = 1; h <= TOP; h++) {
                double g = h / (h + 1.6), top = 3 + 34 * x * x + 6 * x;
                s.add(h, g * Math.pow(h, -0.4 - 0.45 * x) * Math.exp(-Math.pow(h / top, 0.9)));
            }
            s.scatter(15, 0.35);
        } });
        add(new Def("Instrument", "Strings", 16) { void make(double x, Spec s) {
            double[] f = {280, 460, 700, 1100, 2700, 3800}, a = {1, 0.8, 0.9, 0.5, 0.75, 0.4};
            for (int h = 1; h <= TOP; h++) s.add(h, Math.pow(h, -1.15 + 0.4 * x));
            s.shape(f, a, 0.12, 0.25);
            s.scatter(17, 0.5 + 0.5 * x);
        } });
        add(new Def("Instrument", "Flute", 16) { void make(double x, Spec s) {
            double[] a = {1, 0.32, 0.2, 0.06, 0.05, 0.02, 0.012, 0.006}, b = {0.75, 1, 0.55, 0.35, 0.2, 0.12, 0.08, 0.05};
            for (int i = 0; i < 8; i++) s.add(i + 1, lerp(a[i], b[i], x), i * 0.13);
        } });
        add(new Def("Instrument", "Clarinet", 16) { void make(double x, Spec s) {
            for (int h = 1; h <= 90; h++) s.add(h, (h % 2 == 1 ? 1 : 0.04 + 0.5 * ease((h - 8) / 12.0) + 0.1 * x) * Math.pow(h, -0.75) * Math.exp(-h * lerp(0.28, 0.05, x)), 0.02 * h);
        } });
        add(new Def("Instrument", "Double reed", 16) { void make(double x, Spec s) {
            double[] f = {520 + 500 * x, 1300 + 400 * x, 3000}, a = {1, 0.9, 0.45};
            for (int h = 1; h <= TOP; h++) s.add(h, Math.pow(h, -0.55));
            s.shape(f, a, 0.18, 0.05);
            s.scatter(18, 0.6);
        } });
        add(new Def("Instrument", "Plucked string", 32) { void make(double x, Spec s) {
            // Where the finger plucks, from the middle of the string to the bridge.
            double at = 0.5 - 0.46 * x;
            for (int h = 1; h <= TOP; h++) s.add(h, Math.sin(Math.PI * h * at) / Math.pow(h, 1.35) / Math.sqrt(at) * Math.exp(-h * 0.012));
        } });
        add(new Def("Heavy", "Growl", 40) { void make(final double x, Spec s) {
            double y = 0.5 - 0.5 * Math.cos(TAU * x);
            fm(s, 1, 1.5 + 4 * x, 0.2);
            for (int h = 1; h <= TOP; h++) s.add(h, 0.35 / h);
            double[] f = {240 + 700 * y, 900 + 1700 * y, 2700 + 900 * x}, a = {1, 1.1, 0.6};
            s.shape(f, a, 0.12, 0.08);
            s.bend(0, 3);
        } });
        add(new Def("Heavy", "Monster", 40) { void make(final double x, Spec s) {
            for (int h = 1; h <= TOP; h++) s.add(h, Math.pow(h, -0.7) * (0.3 + Math.abs(Math.sin(Math.PI * h * (0.07 + 0.21 * x)))), 0.3 * Math.sin(h * 0.7 + x * 6));
            double[] f = {330 * Math.pow(4, x), 1250 * Math.pow(0.55, x), 3400 - 900 * x}, a = {1.3, 1.2, 0.8};
            s.shape(f, a, 0.08, 0.05);
            s.bend(1, 2 + 2 * x);
        } });
        add(new Def("Heavy", "Neuro", 40) { void make(double x, Spec s) {
            for (int h = 1; h <= TOP; h++) {
                double notch = Math.abs(Math.cos(Math.PI * (h * 0.09 * (1 + x) + x * 2))), n2 = Math.abs(Math.cos(Math.PI * (Math.log(h + 1) * 2.2 - x * 3)));
                s.add(h, Math.pow(h, -0.8) * notch * (0.15 + n2), 0.07 * Math.sin(h * 0.31));
            }
            s.bend(0, 4.5);
        } });
        add(new Def("Heavy", "Screech", 40) { void make(final double x, Spec s) {
            final double r = 2 + 9 * x;
            s.draw(new Shape() { double at(double p) {
                return Math.tanh(3 * (Math.sin(TAU * p * r + 2.5 * Math.sin(TAU * p * 2)) * (1 - p) * (0.35 + p) * 2.2 + 0.4 * Math.sin(TAU * p)));
            } });
        } });
        add(new Def("Heavy", "Tear out", 40) { void make(final double x, Spec s) {
            s.draw(new Shape() { double at(double p) {
                double q = p + 0.35 * x * Math.sin(TAU * p) + 0.12 * x * Math.sin(TAU * 5 * p);
                return Math.tanh(2.6 * (sawAt(q) * (1 - x * 0.4) + 0.9 * x * Math.sin(TAU * q * (3 + 6 * x))));
            } });
        } });
        add(new Def("Heavy", "Robot", 32) { void make(double x, Spec s) {
            // Bands switching on and off like a vocoder reading random letters.
            for (int h = 1; h <= TOP; h++) {
                int band = (int) (Math.log(h) / Math.log(2) * 3);
                s.add(h, Math.pow(h, -0.6) * (0.03 + Math.pow(drift(90, band, x, 7), 4) * 2), 0.01 * h);
            }
            s.add(1, 0.5);
            s.bend(0, 2);
        } });
        add(new Def("Harmonic", "Hollow", 24) { void make(double x, Spec s) {
            for (int h = 1; h <= TOP; h += 2) s.add(h, Math.pow(h, -0.9) * (0.08 + Math.pow(Math.cos(Math.PI * (h * 0.045 + x)), 2)));
        } });
        add(new Def("Harmonic", "Comb", 40) { void make(double x, Spec s) {
            double d = 0.5 * Math.pow(0.06, x);
            for (int h = 1; h <= TOP; h++) { s.add(h, 1.0 / h); s.add(h, 0.92 / h, h * d); }
        } });
        add(new Def("Harmonic", "Harmonic steps", 33) { void make(double x, Spec s) {
            // One harmonic at a time over a quiet root: scanning plays the natural series.
            s.add(1, 0.3);
            s.between(1 + 15 * x, 1);
        } });
        add(new Def("Harmonic", "Octaves only", 16) { void make(double x, Spec s) {
            for (int h = 1, i = 0; h <= TOP; h *= 2, i++) s.add(h, i == 0 ? 1 : Math.pow(0.15 + 0.75 * x, i), rnd(2, i));
        } });
        add(new Def("Harmonic", "Fifths", 16) { void make(double x, Spec s) {
            int[] at = {2, 3, 4, 6, 8, 9, 12, 16, 18, 24};
            for (int i = 0; i < at.length; i++) s.add(at[i], i == 0 ? 1 : Math.pow(0.35 + 0.55 * x, i) * 1.2, rnd(12, i));
        } });
        add(new Def("Harmonic", "Random spectra", 40) { void make(double x, Spec s) {
            s.add(1, 0.6);
            for (int h = 2; h <= 160; h++) s.add(h, Math.pow(drift(55, h, x, 9), 5) * 2.5 * Math.pow(h, -0.55), rnd(56, h));
        } });
        add(new Def("Noise", "Noisy tone", 24) { void make(double x, Spec s) {
            for (int h = 1; h <= TOP; h++) s.add(h, lerp(1.0 / h, (0.25 + drift(61, h, x, 5)) * Math.pow(h, -0.25) * 0.4, ease(x)), Math.min(1, x * 6) * rnd(62, h));
        } });
        add(new Def("Noise", "Grit", 32) { void make(double x, Spec s) {
            double at = 6 * Math.pow(50, x);
            s.add(1, 1);
            for (int h = 2; h <= TOP; h++) { double d = Math.log(h / at) * 1.8; s.add(h, 0.35 * Math.exp(-d * d) * rnd(71, h) * 4 / Math.sqrt(at), rnd(72, h)); }
        } });
        add(new Def("Noise", "Dust cloud", 32) { void make(double x, Spec s) {
            for (int h = 1; h <= TOP; h++) s.add(h, Math.pow(h, -0.8) * Math.pow(drift(81, h, x, 6), 2), drift(82, h, x, 6));
        } });
    }

    private static double basic(int k, int h) {
        switch (k) {
            case 0: return h == 1 ? 1 : 0;
            case 1: return h % 2 == 0 ? 0 : (h % 4 == 1 ? 1.0 : -1.0) / (h * h);
            case 2: return 0.64 / h;
            default: return h % 2 == 0 ? 0 : 1.0 / h;
        }
    }

    private static void pulse(Spec s, double w, double a) {
        for (int h = 1; h <= TOP; h++) s.add(h, a * Math.sin(Math.PI * h * w) / h, 0.25);
    }

    private static void fm(Spec s, final int ratio, final double index, final double self) {
        s.draw(new Shape() { double at(double p) {
            double m = Math.sin(TAU * ratio * p + self * Math.sin(TAU * ratio * p));
            return Math.sin(TAU * p + index * m);
        } });
    }

    // ---- building ----

    static final String[] NAMES = new String[LIST.size()], GROUPS = new String[LIST.size()];
    private static final Def[] DEFS = LIST.toArray(new Def[0]);
    private static final Table[] TABLES = new Table[DEFS.length];
    /** The basic shapes are ready at once: every voice can fall back to them. */
    static final Table BASIC;
    private static volatile boolean ready;

    static {
        for (int i = 0; i < DEFS.length; i++) { NAMES[i] = DEFS[i].name; GROUPS[i] = DEFS[i].group; }
        BASIC = TABLES[0] = build(DEFS[0], new Spec());
    }

    private Wavetables() {}

    static int find(String name) {
        for (int i = 0; i < NAMES.length; i++) if (NAMES[i].equals(name)) return i;
        return 0;
    }

    static boolean ready() { return ready; }

    /** Null while it is still being built. */
    static Table get(int i) { return Samples.is(i) ? Samples.wave(i) : ready && i >= 0 && i < TABLES.length ? TABLES[i] : i == 0 ? BASIC : null; }

    static synchronized void prepare() {
        if (ready) return;
        final AtomicInteger next = new AtomicInteger(1);
        Thread[] t = new Thread[Math.max(1, Math.min(4, Runtime.getRuntime().availableProcessors() - 1))];
        for (int i = 0; i < t.length; i++) {
            t[i] = new Thread("wavetables") { @Override public void run() {
                Spec s = new Spec();
                for (int k; (k = next.getAndIncrement()) < DEFS.length;) TABLES[k] = build(DEFS[k], s);
            } };
            t[i].start();
        }
        boolean stopped = false;
        for (Thread x : t) {
            while (x.isAlive()) try { x.join(); } catch (InterruptedException e) { stopped = true; }
        }
        ready = true;
        if (stopped) Thread.currentThread().interrupt();
    }

    /** Samples in one cycle of an imported table, and the most cycles one may have. */
    static final int CYCLE = 2048, MOST = 64;

    /** Name of a built-in or imported table. */
    static String name(int i) {
        if (i >= 0 && i < NAMES.length) return NAMES[i];
        Samples.Info n = Samples.info(i);
        return n == null ? "Missing wave" : n.name;
    }

    /** Table from the cycles of an imported wave. The loudest one gets the usual level and the others keep their distance to it. */
    static Table build(float[] x, int cycles) {
        int n = Math.max(2, cycles);
        double loud = 1e-12, peak = 1e-6;
        for (int f = 0; f < cycles; f++) {
            double e = 0, dc = 0;
            for (int i = 0; i < CYCLE; i++) dc += x[f * CYCLE + i];
            for (int i = 0; i < CYCLE; i++) { double v = x[f * CYCLE + i] - dc / CYCLE; e += v * v; peak = Math.max(peak, Math.abs(v)); }
            loud = Math.max(loud, e);
        }
        double g = Math.min(0.5 / Math.sqrt(loud / CYCLE), 1.6 / peak);
        Table t = new Table(n);
        Spec s = new Spec();
        for (int f = 0; f < n; f++) {
            int from = Math.min(f, cycles - 1) * CYCLE;
            for (int i = 0; i < CYCLE; i++) { s.re[i] = x[from + i]; s.im[i] = 0; }
            fft(s.re, s.im, CYCLE);
            for (int h = 1; h <= TOP; h++) { s.c[h] = 2 * s.re[h] / CYCLE; s.s[h] = -2 * s.im[h] / CYCLE; }
            fill(t, f, s, g);
        }
        return t;
    }

    /** Writes one cycle, in every octave copy. */
    private static void fill(Table t, int f, Spec s, double g) {
        for (int m = 0; m < MIPS; m++) {
            int n = 1 << BITS[m], o = f * (n + 1);
            s.time(n, TOP >> m);
            float[] a = t.mip[m];
            for (int i = 0; i < n; i++) a[o + i] = (float) (s.re[i] * g);
            a[o + n] = a[o];
        }
    }

    private static Table build(Def d, Spec s) {
        Table t = new Table(d.frames);
        for (int f = 0; f < d.frames; f++) fill(t, f, s, level(d, f / (d.frames - 1.0), s));
        return t;
    }

    /** Makes the harmonics of one frame and returns the gain that evens out its loudness. */
    private static double level(Def d, double x, Spec s) {
        s.clear();
        d.make(x, s);
        s.time(2048, TOP);
        double e = 1e-12, peak = 1e-6;
        for (int i = 0; i < 2048; i++) { e += s.re[i] * s.re[i]; peak = Math.max(peak, Math.abs(s.re[i])); }
        return Math.min(0.5 / Math.sqrt(e / 2048), 1.6 / peak);
    }

    static float[] frame(int table, float position) {
        float[] out = new float[256];
        if ((table < 0 || table >= DEFS.length) && Samples.wave(table) == null) table = 0;
        float x = Math.max(0, Math.min(1, position));
        Table t = get(table);
        if (t == null) {
            Spec s = new Spec();
            double g = level(DEFS[table], x, s);
            s.time(1024, 64);
            for (int i = 0; i < 256; i++) out[i] = (float) (s.re[i * 4] * g);
            return out;
        }
        float f = x * (t.frames - 1);
        int k = Math.min(t.frames - 2, (int) f), n = (1 << BITS[3]) + 1;
        f -= k;
        float[] a = t.mip[3];
        for (int i = 0; i < 256; i++) out[i] = a[k * n + i * 4] * (1 - f) + a[(k + 1) * n + i * 4] * f;
        return out;
    }
}
