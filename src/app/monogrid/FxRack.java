package app.monogrid;

import java.util.Arrays;

/** The eight effects of one track. Big buffers appear the first time a module is switched on. */
final class FxRack {
    private static final int N = 64, SIZE = Params.FX_SIZE;
    private static final double SR = Synth.SR;

    /** One effect. run works on l and r in place, mix included. */
    private abstract static class Module {
        final int at;
        /** 0 bypassed, 1 fully in. Moves over a few milliseconds. */
        float in;
        /** Same, for what goes into delay lines, so an empty line never starts with a jump. */
        float feed = 1, feedStep;
        int type;
        boolean clean = true;
        /** Smoothed controls: value at the start of the block, at the end, and step per sample. */
        final float[] a = new float[SIZE], b = new float[SIZE], d = new float[SIZE];

        Module(int id) { at = Params.fx(id, 0); }

        final void controls(float[] p, boolean snap) {
            for (int k = 1; k < SIZE; k++) {
                float x = p[at + k];
                a[k] = snap ? x : b[k];
                float y = a[k] + (x - a[k]) * 0.3f;
                b[k] = snap || Math.abs(x - y) < 1e-4f ? x : y;
                d[k] = (b[k] - a[k]) / N;
            }
        }

        int typeOf(float[] p) { return 0; }
        abstract void clear();
        /** The type changed while the module was faded out. */
        void retype() { clear(); feed = 0; }
        abstract void run(float[] l, float[] r, float[] p, double bpm, double beat);
        /** Longest pause that can occur inside its tail, in samples. */
        int gap() { return 0; }
    }

    private final Module[] mods = {new Drive(), new Chorus(), new Phaser(), new Equaliser(), new Comp(), new Gate(), new Echo(), new Reverb()};
    private final float[] dl = new float[N], dr = new float[N];
    private boolean asleep = true;
    private int quiet;

    void clear() {
        for (Module m : mods) { m.in = 0; if (!m.clean) { m.clear(); m.clean = true; } }
        asleep = true;
        quiet = 0;
    }

    boolean run(int[] order, float[] p, float[] l, float[] r, double bpm, double beat, boolean input) {
        if (asleep && !input) return false;
        int gap = 4800;
        for (int id : order) {
            Module m = mods[id];
            boolean want = p[m.at] > 0.5f;
            int type = m.typeOf(p);
            if (m.in == 0) {
                if (!want) { if (!m.clean) { m.clear(); m.clean = true; } continue; }
                if (!m.clean) m.retype(); else m.feed = asleep ? 1 : 0;
                m.clean = false;
                m.type = type;
                m.controls(p, true);
                if (asleep) m.in = 1;
            } else m.controls(p, false);
            float g = m.in, dg = want && type == m.type ? 1 / 256f : -1 / 256f;
            boolean moving = g < 1 || dg < 0;
            if (moving) { System.arraycopy(l, 0, dl, 0, N); System.arraycopy(r, 0, dr, 0, N); }
            m.feedStep = dg < 0 ? dg : 1 / 512f;
            m.run(l, r, p, bpm, beat);
            if (moving) {
                for (int i = 0; i < N; i++) {
                    g = Math.max(0, Math.min(1, g + dg));
                    l[i] = dl[i] + (l[i] - dl[i]) * g;
                    r[i] = dr[i] + (r[i] - dr[i]) * g;
                }
                m.in = g;
            }
            m.feed = Math.max(0, Math.min(1, m.feed + N * m.feedStep));
            gap = Math.max(gap, m.gap());
        }
        asleep = false;
        if (input) { quiet = 0; return true; }
        float peak = 0;
        for (int i = 0; i < N; i++) peak = Math.max(peak, Math.max(Math.abs(l[i]), Math.abs(r[i])));
        quiet = peak < 2e-5f ? quiet + N : 0;
        if (quiet <= gap) return true;
        for (int i = 0; i < N; i++) l[i] = r[i] = 0;
        clear();
        return false;
    }

    // ---- helpers ----

    private static float cubic(float[] b, int mask, double at) {
        int k = (int) at;
        float t = (float) (at - k), a = b[k - 1 & mask], c = b[k & mask], e = b[k + 1 & mask], f = b[k + 2 & mask];
        return c + t * (0.5f * (e - a) + t * (a - 2.5f * c + 2 * e - 0.5f * f + t * (0.5f * (f - a) + 1.5f * (c - e))));
    }

    private static float line(float[] b, int mask, double at) {
        int k = (int) at;
        float t = (float) (at - k), c = b[k & mask];
        return c + (b[k + 1 & mask] - c) * t;
    }

    /** Coefficient of a one-pole low-pass. */
    private static float pole(double hz) { return (float) (1 - Math.exp(-2 * Math.PI * hz / SR)); }

    private static double tri(double p) { p -= Math.floor(p); return p < 0.5 ? 4 * p - 1 : 3 - 4 * p; }

    private static double sine(double p) { return Math.sin(2 * Math.PI * p); }

    /** Dry and wet for effects that add something to the sound: both are full in the middle. */
    private static float dry(float mix) { return Math.min(1, 2 - 2 * mix); }

    private static float wet(float mix) { return Math.min(1, 2 * mix); }

    // ---- drive ----

    private static final class Drive extends Module {
        private final float[] up = new float[15 + N], fir = new float[SynthTrack.HALF_LEN + 2 * N], w = new float[N];
        private final float[][] in = new float[2][15], out = new float[2][SynthTrack.HALF_LEN];
        private final float[] tone = new float[2], dc = new float[2], hold = new float[2];
        private double count;

        Drive() { super(Params.X_DRIVE); }
        int typeOf(float[] p) { return Math.round(p[at + 1]); }

        void clear() {
            for (int c = 0; c < 2; c++) { Arrays.fill(in[c], 0); Arrays.fill(out[c], 0); tone[c] = dc[c] = hold[c] = 0; }
            count = 0;
        }

        void run(float[] l, float[] r, float[] p, double bpm, double beat) {
            double c = count;
            side(l, 0);
            double end = count;
            count = c;
            side(r, 1);
            count = end;
        }

        /** Gain that keeps an ordinary note about as loud as it was. */
        private float even(float push) {
            float v = type == 3 ? Math.min(1, 0.36f * push) : (float) SynthTrack.sat(0.3 * push * (type == 1 ? 1.2 : type == 2 ? 0.9 : 1));
            return 0.3f / v;
        }

        private void side(float[] x, int c) {
            float a0 = a[2], a1 = b[2];
            float p0 = (float) SynthTrack.exp2(a0 * 5), p1 = (float) SynthTrack.exp2(a1 * 5);
            System.arraycopy(in[c], 0, up, 0, 15);
            System.arraycopy(x, 0, up, 15, N);
            System.arraycopy(up, N, in[c], 0, 15);
            if (type < 4) {
                float g = p0, dg = (p1 - p0) / (2 * N), o = even(p0), od = (even(p1) - o) / (2 * N);
                float[] f = fir;
                // Work at double rate: what the bending adds above the audible range is filtered out again.
                SynthTrack.twice(up, w2, N);
                System.arraycopy(out[c], 0, f, 0, SynthTrack.HALF_LEN);
                for (int i = 0; i < 2 * N; i++) {
                    float v = w2[i] * g, y;
                    switch (type) {
                        case 0: { float q = v > 3 ? 3 : v < -3 ? -3 : v; y = q * (27 + q * q) / (27 + 9 * q * q); break; }
                        case 1: { y = v * 1.2f; y = y > 1 ? 1 : y < -1 ? -1 : y * (1.05f - 0.05f * y * y); break; }
                        case 2: { float q = v * 1.3f; y = q > 0 ? 1.1f * q / (1 + 0.55f * q + 0.12f * q * q / (1 + q * 0.12f)) : q / (1 - 1.2f * q); break; }
                        default: { float q = v * 0.3f + 0.25f; q -= (float) Math.floor(q); q = q < 0.5f ? 4 * q - 1 : 3 - 4 * q; y = q * (1.45f - 0.45f * q * q); }
                    }
                    f[SynthTrack.HALF_LEN + i] = y * o;
                    g += dg;
                    o += od;
                }
                System.arraycopy(f, 2 * N, out[c], 0, SynthTrack.HALF_LEN);
                SynthTrack.halve(f, w, 0, N);
            } else if (type == 4) {
                float levels = (float) SynthTrack.exp2(11 - 9 * a1);
                for (int i = 0; i < N; i++) w[i] = (float) Math.rint(up[i] * levels) / levels;
            } else {
                double step = SynthTrack.exp2(-6.5 * a1), k = count;
                float h = hold[c];
                for (int i = 0; i < N; i++) {
                    k += step;
                    if (k >= 1) { k -= 1; h = up[i]; }
                    w[i] = h;
                }
                hold[c] = h;
                count = k;
            }
            // Tone tips the balance around 900 Hz. The offset that lopsided shapes leave behind is removed.
            float lp = tone[c], off = dc[c], k = pole(900), kd = pole(8);
            float t = b[3] * 2 - 1, lo = (float) SynthTrack.exp2(-1.5 * t), hi = (float) SynthTrack.exp2(t < 0 ? 3 * t : 1.8 * t);
            float t0 = a[3] * 2 - 1, l0 = (float) SynthTrack.exp2(-1.5 * t0), h0 = (float) SynthTrack.exp2(t0 < 0 ? 3 * t0 : 1.8 * t0);
            float dlo = (lo - l0) / N, dhi = (hi - h0) / N;
            float g = 4 * a[4] * a[4], dg = (4 * b[4] * b[4] - g) / N, m = a[5];
            for (int i = 0; i < N; i++) {
                float v = w[i];
                off += (v - off) * kd;
                v -= off;
                lp += (v - lp) * k;
                v = (lp * l0 + (v - lp) * h0) * g;
                x[i] = up[i] + (v - up[i]) * m;
                l0 += dlo; h0 += dhi; g += dg; m += d[5];
            }
            tone[c] = lp;
            dc[c] = off;
        }
        private final float[] w2 = new float[2 * N];
    }

    // ---- chorus ----

    private static final class Chorus extends Module {
        private float[] x, y;
        private int w;
        private double turn, slow, fast;
        private final double[] len = new double[3], step = new double[3];
        private float lpl, lpr, fl, fr, hp;
        private boolean first = true;

        Chorus() { super(Params.X_CHORUS); }
        int typeOf(float[] p) { return Math.round(p[at + 1]); }
        int gap() { return 4096; }
        void clear() { if (x != null) { Arrays.fill(x, 0); Arrays.fill(y, 0); } lpl = lpr = fl = fr = hp = 0; first = true; }

        void run(float[] l, float[] r, float[] p, double bpm, double beat) {
            if (x == null) { x = new float[4096]; y = new float[4096]; }
            double hz = Params.rate(b[2]), depth = b[3], ms = SR / 1000;
            double t0, t1, t2;
            if (type == 2) {
                // Three taps a third of a turn apart, each moved by a slow and a quick wave.
                slow += hz * 1.25 * N / SR; fast += hz * 12.3 * N / SR;
                slow -= Math.floor(slow); fast -= Math.floor(fast);
                double s = 3.2 * depth, f = 0.45 * depth;
                t0 = 5.5 + s * sine(slow) + f * sine(fast);
                t1 = 5.5 + s * sine(slow + 1 / 3.0) + f * sine(fast + 1 / 3.0);
                t2 = 5.5 + s * sine(slow + 2 / 3.0) + f * sine(fast + 2 / 3.0);
            } else {
                turn += hz * (type == 1 ? 1.7 : type == 3 ? 0.5 : 1) * N / SR;
                turn -= Math.floor(turn);
                if (type == 3) {
                    // Even steps in pitch need an exponential sweep.
                    t0 = 0.3 + 6 * depth * (Math.pow(12, 0.5 + 0.5 * tri(turn)) - 1) / 11;
                    t1 = 0.3 + 6 * depth * (Math.pow(12, 0.5 + 0.5 * tri(turn + 0.25)) - 1) / 11;
                } else if (type == 4) {
                    t0 = 11 + 2 * depth * sine(turn);
                    t1 = 17 - 2.6 * depth * sine(turn * 1 + 0.3);
                } else {
                    double range = 3.7 * depth, mid = Math.max(3.5, range + 0.8);
                    t0 = mid + range * tri(turn);
                    t1 = mid - range * tri(turn);
                }
                t2 = t0;
            }
            goal(0, t0 * ms); goal(1, t1 * ms); goal(2, t2 * ms);
            first = false;
            double d0 = len[0] - step[0] * N, d1 = len[1] - step[1] * N, d2 = len[2] - step[2] * N;
            float fb = a[4] * 0.93f, dfb = d[4] * 0.93f, mix = a[5], k = pole(type == 3 ? 16000 : type == 4 ? 12000 : 9500), kh = pole(220);
            float[] bx = x, by = y;
            float fd = feed;
            int pos = w;
            for (int i = 0; i < N; i++) {
                float a0 = l[i], b0 = r[i], wl, wr;
                bx[pos] = a0 * fd + (float) SynthTrack.sat(fl * fb) + 1e-18f;
                by[pos] = b0 * fd + (float) SynthTrack.sat(fr * fb) + 1e-18f;
                fd = Math.max(0, Math.min(1, fd + feedStep));
                double q = pos + 4096;
                if (type == 2) {
                    float o1 = cubic(bx, 4095, q - d0), o2 = 0.5f * (cubic(bx, 4095, q - d1) + cubic(by, 4095, q - d1)), o3 = cubic(by, 4095, q - d2);
                    wl = 0.8f * o1 + 0.65f * o2 - 0.25f * o3;
                    wr = 0.8f * o3 + 0.65f * o2 - 0.25f * o1;
                    d2 += step[2];
                } else {
                    wl = cubic(bx, 4095, q - d0);
                    wr = cubic(by, 4095, q - d1);
                }
                lpl += (wl - lpl) * k;
                lpr += (wr - lpr) * k;
                fl = lpl;
                fr = lpr;
                if (type == 4) {
                    // Only the difference between the ears changes, so mono stays as it was.
                    float s = 0.5f * (lpl - lpr) + 0.35f * (lpl + lpr);
                    hp += (s - hp) * kh;
                    s = (s - hp) * mix * 1.3f;
                    l[i] = a0 + s;
                    r[i] = b0 - s;
                } else if (type == 3) {
                    float g = 1 - 0.35f * wet(mix);
                    l[i] = (a0 * dry(mix) + lpl * wet(mix)) * g;
                    r[i] = (b0 * dry(mix) + lpr * wet(mix)) * g;
                } else {
                    float g = 1 - 0.14f * wet(mix) * dry(mix);
                    l[i] = (a0 * dry(mix) + lpl * wet(mix)) * g;
                    r[i] = (b0 * dry(mix) + lpr * wet(mix)) * g;
                }
                pos = pos + 1 & 4095;
                d0 += step[0]; d1 += step[1]; fb += dfb; mix += d[5];
            }
            w = pos;
        }

        private void goal(int i, double to) {
            to = Math.max(3, Math.min(4000, to));
            double from = first ? to : len[i];
            step[i] = (to - from) / N;
            len[i] = to;
        }
    }

    // ---- phaser ----

    private static final class Phaser extends Module {
        private final double[] zl = new double[7], zr = new double[7];
        private double turn, gl, gr;

        Phaser() { super(Params.X_PHASER); }
        void clear() { Arrays.fill(zl, 0); Arrays.fill(zr, 0); gl = 0; }

        void run(float[] l, float[] r, float[] p, double bpm, double beat) {
            turn += Params.rate(b[1]) * N / SR;
            turn -= Math.floor(turn);
            double g1 = sweep(turn), g2 = sweep(turn + 0.22);
            if (gl == 0) { gl = g1; gr = g2; }
            side(l, zl, gl, (g1 - gl) / N);
            side(r, zr, gr, (g2 - gr) / N);
            gl = g1;
            gr = g2;
        }

        private double sweep(double t) {
            double hz = Params.hz(b[4]) * SynthTrack.exp2(2.4 * b[2] * sine(t));
            double g = Math.tan(Math.PI * Math.max(30, Math.min(16000, hz)) / SR);
            return g / (1 + g);
        }

        private void side(float[] x, double[] z, double g, double dg) {
            double z0 = z[0], z1 = z[1], z2 = z[2], z3 = z[3], z4 = z[4], z5 = z[5], last = z[6];
            float fb = a[3] * 0.9f, m = a[5];
            for (int i = 0; i < N; i++) {
                double in = x[i], y = in + SynthTrack.sat(last * fb) + 1e-18, w, lp;
                w = (y - z0) * g; lp = w + z0; z0 = lp + w; y = 2 * lp - y;
                w = (y - z1) * g; lp = w + z1; z1 = lp + w; y = 2 * lp - y;
                w = (y - z2) * g; lp = w + z2; z2 = lp + w; y = 2 * lp - y;
                w = (y - z3) * g; lp = w + z3; z3 = lp + w; y = 2 * lp - y;
                w = (y - z4) * g; lp = w + z4; z4 = lp + w; y = 2 * lp - y;
                w = (y - z5) * g; lp = w + z5; z5 = lp + w; y = 2 * lp - y;
                last = y;
                x[i] = (float) (in + (y - in) * m) * (1 + 1.2f * m * (1 - m));
                g += dg; fb += d[3] * 0.9f; m += d[5];
            }
            z[0] = z0; z[1] = z1; z[2] = z2; z[3] = z3; z[4] = z4; z[5] = z5; z[6] = last;
        }
    }

    // ---- equaliser ----

    /** Two-pole section whose output is m0 of the input plus m1 of the band and m2 of the low part. */
    private static final class Section {
        double a1, a2, a3, m0 = 1, m1, m2, l1, l2, r1, r2;

        void set(double hz, double g0, double k, double m0, double m1, double m2) {
            double g = Math.tan(Math.PI * Math.min(hz, 21000) / SR) * g0;
            a1 = 1 / (1 + g * (g + k));
            a2 = g * a1;
            a3 = g * a2;
            this.m0 = m0; this.m1 = m1; this.m2 = m2;
        }

        void clear() { l1 = l2 = r1 = r2 = 0; }

        void run(float[] l, float[] r) {
            double c1 = a1, c2 = a2, c3 = a3, s = l1, t = l2, u = r1, w = r2;
            for (int i = 0; i < N; i++) {
                double x = l[i], q = x - t, v1 = c1 * s + c2 * q, v2 = t + c2 * s + c3 * q;
                s = 2 * v1 - s + 1e-20;
                t = 2 * v2 - t + 1e-20;
                l[i] = (float) (m0 * x + m1 * v1 + m2 * v2);
                x = r[i];
                q = x - w;
                v1 = c1 * u + c2 * q;
                v2 = w + c2 * u + c3 * q;
                u = 2 * v1 - u + 1e-20;
                w = 2 * v2 - w + 1e-20;
                r[i] = (float) (m0 * x + m1 * v1 + m2 * v2);
            }
            l1 = s; l2 = t; r1 = u; r2 = w;
        }
    }

    private static final class Equaliser extends Module {
        private final Section low = new Section(), mid = new Section(), high = new Section(), cut = new Section();
        private final float[] have = {-1, -1, -1, -1, -1, -1};

        Equaliser() { super(Params.X_EQ); }
        void clear() { low.clear(); mid.clear(); high.clear(); cut.clear(); }

        /** Square root of the gain, up to 15 dB either way. */
        private static double gain(float v) { return Math.pow(10, (v * 2 - 1) * 15 / 40); }

        void run(float[] l, float[] r, float[] p, double bpm, double beat) {
            if (b[1] != have[1]) { double A = gain(b[1]), k = 1.3; low.set(110, 1 / Math.sqrt(A), k, 1, k * (A - 1), A * A - 1); }
            if (b[2] != have[2] || b[3] != have[3]) { double A = gain(b[2]), k = 1.1 / A; mid.set(Params.hz(b[3]), 1, k, 1, k * (A * A - 1), 0); }
            if (b[4] != have[4]) { double A = gain(b[4]), k = 1.3; high.set(6500, Math.sqrt(A), k, A * A, k * (1 - A) * A, 1 - A * A); }
            if (b[5] != have[5]) { double k = 1.414, m = Math.min(1, b[5] * 20); cut.set(Params.hz(b[5]), 1, k, 1, -k * m, -m); }
            System.arraycopy(b, 0, have, 0, have.length);
            low.run(l, r);
            mid.run(l, r);
            high.run(l, r);
            if (b[5] > 0 || a[5] > 0) cut.run(l, r);
        }
    }

    // ---- compressor ----

    private static final class Comp extends Module {
        private static final int CHUNK = 16;
        private double level, gain = 1;
        private final double[] z = new double[28], lv = new double[3], gn = {1, 1, 1};

        Comp() { super(Params.X_COMP); }
        int typeOf(float[] p) { return Math.round(p[at + 1]); }
        void clear() { level = 0; gain = 1; Arrays.fill(z, 0); Arrays.fill(lv, 0); Arrays.fill(gn, 1); }

        private static double db(double v) { return 4.342944819 * Math.log(v + 1e-12); }

        private static double lin(double db) { return SynthTrack.exp2(db * 0.16609640474); }

        void run(float[] l, float[] r, float[] p, double bpm, double beat) {
            double slow = SynthTrack.exp2((b[3] - 0.5) * -5), makeup = lin((b[4] * 2 - 1) * 12);
            float amount = b[2];
            if (type == 2) { bands(l, r, amount, slow, makeup); return; }
            boolean punch = type == 1;
            // Smooth follows the average level, punch the peaks, and lets the first milliseconds through.
            double thr = punch ? -8 - 26 * amount : -10 - 30 * amount, ratio = punch ? 0.85 : 0.35 + 0.35 * amount, knee = punch ? 3 : 10;
            double up = punch ? 1 - Math.exp(-CHUNK / (0.018 * slow * SR)) : 1 - Math.exp(-CHUNK / (0.012 * slow * SR));
            double down = punch ? 1 - Math.exp(-CHUNK / (0.09 * slow * SR)) : 1 - Math.exp(-CHUNK / (0.22 * slow * SR));
            double auto = lin(-thr * ratio * (punch ? 0.36 : 0.42) - 2 * amount) * makeup;
            double dec = Math.exp(-1 / (0.02 * SR)), rms = 1 - Math.exp(-1 / (0.008 * SR)), e = level;
            float m = a[5];
            for (int c = 0; c < N; c += CHUNK) {
                for (int i = c; i < c + CHUNK; i++) {
                    double x = l[i], y = r[i];
                    if (punch) { double q = Math.max(x * x, y * y); e = q > e ? q : e * dec; } else e += (0.5 * (x * x + y * y) - e) * rms;
                }
                double over = db(e) - thr, cut;
                if (over <= -knee) cut = 0; else if (over < knee) { double q = over + knee; cut = q * q / (4 * knee) * ratio; } else cut = over * ratio;
                double g = lin(-cut), from = gain;
                gain += (g - gain) * (g < gain ? up : down);
                double step = (gain - from) / CHUNK;
                for (int i = c; i < c + CHUNK; i++) {
                    float k = 1 + (float) (from * auto - 1) * m;
                    l[i] *= k;
                    r[i] *= k;
                    from += step;
                    m += d[5];
                }
            }
            level = e;
        }

        private static final double G1 = Math.tan(Math.PI * 120 / SR), G2 = Math.tan(Math.PI * 2500 / SR), K = 1.4142135623730951;
        private static final double A1 = 1 / (1 + G1 * (G1 + K)), A2 = 1 / (1 + G2 * (G2 + K));
        private final float[] lo = new float[2 * N], md = new float[2 * N], hi = new float[2 * N];

        /** Splits one channel in three so that the sum is flat again. */
        private void split(float[] x, int o, int s) {
            double[] q = z;
            for (int i = 0; i < N; i++) {
                double in = x[i] + 1e-18, v1, v2, low, rest, h;
                v1 = A1 * (q[s] + G1 * (in - q[s + 1])); v2 = q[s + 1] + G1 * v1; q[s] = 2 * v1 - q[s]; q[s + 1] = 2 * v2 - q[s + 1];
                low = v2; h = in - K * v1 - v2;
                v1 = A1 * (q[s + 2] + G1 * (low - q[s + 3])); v2 = q[s + 3] + G1 * v1; q[s + 2] = 2 * v1 - q[s + 2]; q[s + 3] = 2 * v2 - q[s + 3];
                low = v2;
                v1 = A1 * (q[s + 4] + G1 * (h - q[s + 5])); v2 = q[s + 5] + G1 * v1; q[s + 4] = 2 * v1 - q[s + 4]; q[s + 5] = 2 * v2 - q[s + 5];
                rest = h - K * v1 - v2;
                // The low band turns its phase like the upper split does.
                v1 = A2 * (q[s + 6] + G2 * (low - q[s + 7])); v2 = q[s + 7] + G2 * v1; q[s + 6] = 2 * v1 - q[s + 6]; q[s + 7] = 2 * v2 - q[s + 7];
                lo[o + i] = (float) (low - 2 * K * v1);
                v1 = A2 * (q[s + 8] + G2 * (rest - q[s + 9])); v2 = q[s + 9] + G2 * v1; q[s + 8] = 2 * v1 - q[s + 8]; q[s + 9] = 2 * v2 - q[s + 9];
                double m = v2;
                h = rest - K * v1 - v2;
                v1 = A2 * (q[s + 10] + G2 * (m - q[s + 11])); v2 = q[s + 11] + G2 * v1; q[s + 10] = 2 * v1 - q[s + 10]; q[s + 11] = 2 * v2 - q[s + 11];
                md[o + i] = (float) v2;
                v1 = A2 * (q[s + 12] + G2 * (h - q[s + 13])); v2 = q[s + 13] + G2 * v1; q[s + 12] = 2 * v1 - q[s + 12]; q[s + 13] = 2 * v2 - q[s + 13];
                hi[o + i] = (float) (h - K * v1 - v2);
            }
        }

        private static final double[] GOAL = {-19, -22, -27}, TRIM = {1.1, 1, 1.25}, FALL = {0.12, 0.07, 0.04};

        /** Loud parts of each band come down, quiet parts come up. Near silence it lets go, so tails still end. */
        private void bands(float[] l, float[] r, float amount, double slow, double makeup) {
            split(l, 0, 0);
            split(r, N, 14);
            float[] wl = l, wr = r;
            float mix = a[5];
            for (int i = 0; i < N; i++) { float k = 1 - mix; wl[i] *= k; wr[i] *= k; mix += d[5]; }
            for (int b3 = 0; b3 < 3; b3++) {
                float[] x = b3 == 0 ? lo : b3 == 1 ? md : hi;
                double rms = 1 - Math.exp(-1 / ((b3 == 0 ? 0.02 : 0.006) * SR)), e = lv[b3];
                double up = 1 - Math.exp(-CHUNK / (0.006 * slow * SR)), down = 1 - Math.exp(-CHUNK / (FALL[b3] * slow * SR));
                double quick = 1 - Math.exp(-CHUNK / (0.0015 * SR));
                double out = lin(amount * 5 - 1) * makeup * (1 + (TRIM[b3] - 1) * amount);
                mix = a[5];
                for (int c = 0; c < N; c += CHUNK) {
                    for (int i = c; i < c + CHUNK; i++) e += (0.5 * (x[i] * x[i] + x[N + i] * x[N + i]) - e) * rms;
                    double v = db(e), diff = GOAL[b3] - v, g;
                    if (diff < 0) g = diff * 0.75;
                    else { g = Math.min(20, diff * 0.7); if (v < -62) g *= Math.max(0, 1 - (-62 - v) / 24); }
                    g = lin(g * amount);
                    double from = gn[b3];
                    // Coming down from a lift must be quick, or the start of a note would burst out.
                    gn[b3] += (g - from) * (g < from ? from > 1 ? quick : up : down);
                    double step = (gn[b3] - from) / CHUNK;
                    for (int i = c; i < c + CHUNK; i++) {
                        float k = (float) (from * out) * mix;
                        wl[i] += x[i] * k;
                        wr[i] += x[N + i] * k;
                        from += step;
                        mix += d[5];
                    }
                }
                lv[b3] = e;
            }
        }
    }

    // ---- gate ----

    private static final class Gate extends Module {
        /** Sixteen steps each, loudness from 0 to 9. */
        private static final String[] PATTERN = {"9999999999999999", "0909090909090909", "9059905990599059", "9096909690969069", "9009060090090909"};
        private float open;
        private int gap;
        private boolean first = true;

        Gate() { super(Params.X_GATE); }
        int typeOf(float[] p) { return Math.round(p[at + 2]); }
        void clear() { first = true; }

        void run(float[] l, float[] r, float[] p, double bpm, double beat) {
            double step = Params.DIVISION[Math.round(p[at + 1])], x = beat * 4 / step, dx = bpm / 15 / SR / step;
            gap = (int) (3 / dx);
            float len = 0.05f + 0.95f * b[3], m = a[5];
            // Never faster than half a millisecond, so it cannot click.
            float k = (float) (1 - Math.exp(-1 / ((0.0006 + 0.05 * b[4] * b[4]) * SR)));
            for (int i = 0; i < N; i++) {
                double f = Math.floor(x);
                float t = (float) (x - f), g;
                if (type == 5) g = t < len ? t / len * (t / len) : 0;
                else g = t < len ? (PATTERN[type].charAt((int) ((long) f & 15)) - '0') / 9f : 0;
                if (len > 0.995f && type != 5 && g > 0) g = Math.max(g, 0.001f);
                if (first) { open = g; first = false; }
                open += (g - open) * k;
                float q = 1 + (open - 1) * m;
                l[i] *= q;
                r[i] *= q;
                x += dx;
                m += d[5];
            }
        }

        int gap() { return gap; }
    }

    // ---- echo ----

    private static final class Echo extends Module {
        private static final int LEN = 1 << 17, MASK = LEN - 1;
        private float[] x, y;
        private int w, gap;
        private double now, next, fade, wow, flutter;
        private float ll, lr, hl, hr;

        Echo() { super(Params.X_DELAY); }
        void retype() { feed = 0; }
        int typeOf(float[] p) { return Math.round(p[at + 4]); }
        int gap() { return gap; }
        void clear() { if (x != null) { Arrays.fill(x, 0); Arrays.fill(y, 0); } now = fade = 0; ll = lr = hl = hr = 0; }

        void run(float[] l, float[] r, float[] p, double bpm, double beat) {
            if (x == null) { x = new float[LEN]; y = new float[LEN]; }
            double goal = Params.DIVISION[Math.round(p[at + 1])] * 15 / bpm * SR;
            while (goal > LEN - 400) goal /= 2;
            if (now == 0) now = next = goal;
            gap = (int) (goal * 2.2) + 4800;
            boolean tape = type == 1, ping = type == 0;
            double step = 0;
            if (tape) {
                // The motor catches up slowly, which bends the pitch of what is on the tape.
                double to = now + Math.max(-28, Math.min(28, (goal - now) * 0.02));
                if (Math.abs(goal - to) < 0.5) to = goal;
                step = (to - now) / N;
                next = to;
                fade = 0;
            } else if (fade == 0 && Math.abs(goal - now) > 0.01) { next = goal; fade = 1e-9; }
            double w0 = tape ? 9 * sine(wow) + 1.6 * sine(flutter) : 0;
            wow += 0.63 * N / SR; flutter += 6.1 * N / SR;
            wow -= Math.floor(wow); flutter -= Math.floor(flutter);
            double w1 = tape ? 9 * sine(wow) + 1.6 * sine(flutter) : 0, dw = (w1 - w0) / N;
            float t = b[3] * 2 - 1;
            float kl = pole((tape ? 7500 : 17000) * SynthTrack.exp2(t < 0 ? 4.4 * t : t * 0.6)), kh = pole((tape ? 90 : 40) * SynthTrack.exp2(t > 0 ? 5 * t : 0));
            float fb = a[2] * 0.97f, mix = a[5];
            float[] bx = x, by = y;
            float fd = feed;
            int pos = w;
            for (int i = 0; i < N; i++) {
                double q = pos + LEN - now - w0;
                float a0 = l[i], b0 = r[i], ol, or;
                if (tape) { ol = cubic(bx, MASK, q - 12); or = cubic(by, MASK, q + 0.0 - 12); }
                else {
                    ol = line(bx, MASK, q);
                    or = line(by, MASK, q);
                    if (fade > 0) {
                        double z = pos + LEN - next;
                        float f = (float) fade;
                        ol += (line(bx, MASK, z) - ol) * f;
                        or += (line(by, MASK, z) - or) * f;
                        fade += 1 / 2048.0;
                        if (fade >= 1) { fade = 0; now = next; }
                    }
                }
                ll += (ol - ll) * kl;
                lr += (or - lr) * kl;
                hl += (ll - hl) * kh;
                hr += (lr - hr) * kh;
                float fl = ll - hl, fr = lr - hr, il, ir;
                if (ping) { il = 0.5f * (a0 + b0) + fr * fb; ir = fl * (0.35f + 0.65f * fb); }
                else { il = a0 + fl * fb; ir = b0 + fr * fb; }
                il *= fd;
                ir *= fd;
                fd = Math.max(0, Math.min(1, fd + feedStep));
                if (tape) { il = (float) SynthTrack.sat(il * 1.1) * 0.93f; ir = (float) SynthTrack.sat(ir * 1.1) * 0.93f; }
                else { il = (float) SynthTrack.sat(il * 0.4) * 2.5f; ir = (float) SynthTrack.sat(ir * 0.4) * 2.5f; }
                bx[pos] = il + 1e-18f;
                by[pos] = ir + 1e-18f;
                float dr = dry(mix), we = wet(mix);
                l[i] = a0 * dr + (tape || ping ? fl : ol) * we;
                r[i] = b0 * dr + (tape || ping ? fr : or) * we;
                pos = pos + 1 & MASK;
                now += step;
                w0 += dw;
                fb += d[2] * 0.97f;
                mix += d[5];
            }
            w = pos;
            if (tape) now = next;
        }
    }

    // ---- reverb ----

    private static final class Reverb extends Module {
        private static final int LINE = 8192, LM = LINE - 1, ALL = 1024, AM = ALL - 1, DIF = 1024, DM = DIF - 1, PRE = 16384, PM = PRE - 1, SHIFT = 4096, SM = SHIFT - 1;
        /** Line lengths in samples at full size: no two share a rhythm. */
        private static final int[][] LENGTH = {
            {743, 877, 1013, 1171, 1291, 1433, 1597, 1789}, {2293, 2657, 2999, 3389, 3761, 4127, 4483, 4909},
            {1103, 1327, 1559, 1777, 1973, 2213, 2437, 2687}, {2411, 2833, 3181, 3547, 3917, 4271, 4639, 5077}, {691, 811, 953, 1097, 1223, 1361, 1499, 1657}};
        private static final int[] INNER = {167, 211, 263, 307, 353, 401, 449, 509}, SMEAR = {149, 223, 367, 571, 163, 241, 389, 593};
        private float[] lines, inner, smear, pre, shift;
        private final float[] lp = new float[8], hp = new float[8], gain = new float[8], o = new float[8];
        private final double[] len = new double[8], step = new double[8], turn = new double[8];
        private int w;
        private double scale, grain;
        private float gate, preLen, loud, tl, up;
        private int held;
        private boolean first = true;

        Reverb() { super(Params.X_REVERB); for (int i = 0; i < 8; i++) turn[i] = i * 0.37 % 1; }
        int typeOf(float[] p) { return Math.round(p[at + 1]); }
        int gap() { return 16000; }

        void clear() {
            if (lines != null) { Arrays.fill(lines, 0); Arrays.fill(inner, 0); Arrays.fill(smear, 0); Arrays.fill(pre, 0); Arrays.fill(shift, 0); }
            Arrays.fill(lp, 0);
            Arrays.fill(hp, 0);
            gate = tl = up = 0;
            held = 0;
            first = true;
        }

        void run(float[] l, float[] r, float[] p, double bpm, double beat) {
            if (lines == null) {
                lines = new float[8 * LINE]; inner = new float[8 * ALL]; smear = new float[8 * DIF]; pre = new float[2 * PRE]; shift = new float[SHIFT];
            }
            float size = b[2], t = b[3] * 2 - 1;
            boolean gated = type == 4, shimmer = type == 3;
            double seconds;
            switch (type) {
                case 0: seconds = 0.18 + 1.9 * size * size; break;
                case 1: seconds = 0.9 + 11 * size * size * size; break;
                case 2: seconds = 0.45 + 6 * size * size; break;
                case 3: seconds = 2 + 10 * size * size; break;
                default: seconds = 3;
            }
            double s = 0.55 + 0.6 * size;
            scale = first ? s : scale + Math.max(-0.002, Math.min(0.002, (s - scale) * 0.05));
            double hz = type == 2 ? 9500 : type == 1 ? 5800 : type == 3 ? 6500 : 6200;
            float damp = pole(Math.min(19000, hz * SynthTrack.exp2(t < 0 ? 2.8 * t : 1.6 * t))), cut = pole(type == 2 ? 90 : 45 + 200 * Math.max(0, t));
            double speed = type == 2 ? 0.9 : 0.55, sway = type == 0 || gated ? 3 : 9, sum = 0;
            for (int i = 0; i < 8; i++) {
                turn[i] += speed * (0.7 + 0.09 * i) * N / SR;
                turn[i] -= Math.floor(turn[i]);
                double to = LENGTH[type][i] * scale + sway * (1 + sine(turn[i]));
                if (first) len[i] = to;
                step[i] = (to - len[i]) / N;
                gain[i] = (float) SynthTrack.exp2(-9.96578 * (to + INNER[i]) / (seconds * SR));
                sum += gain[i] * gain[i];
            }
            // Long rooms gather energy: even that out most of the way.
            float level = (float) Math.pow(1 - sum / 8, 0.42) * (gated ? 1.5f : type == 0 ? 0.95f : 1.05f);
            float want = (float) Math.min(12000, Params.seconds(b[4]) * SR);
            if (first) { loud = level; preLen = want; first = false; }
            float dl = (level - loud) / N, dp = Math.max(-0.5f, Math.min(0.5f, (want - preLen) / N)), mix = a[5];
            float direct = type == 0 ? 0.35f : type == 2 ? 0.3f : gated ? 0.5f : 0.08f, fold = type == 0 ? 0.6f : 0.7f;
            int keep = (int) ((0.08 + 0.55 * size) * SR);
            float shut = (float) (1 - Math.exp(-1 / (0.012 * SR)));
            float[] ln = lines, in = inner, z = o, sh = shift;
            float fd = feed;
            int pos = w;
            for (int i = 0; i < N; i++) {
                float a0 = l[i], b0 = r[i];
                pre[pos & PM] = a0 * fd;
                pre[PRE + (pos & PM)] = b0 * fd;
                double q = (pos & PM) + PRE - preLen;
                int k0 = (int) q;
                float f0 = (float) (q - k0);
                float x = pre[k0 & PM] + (pre[k0 + 1 & PM] - pre[k0 & PM]) * f0;
                float y = pre[PRE + (k0 & PM)] + (pre[PRE + (k0 + 1 & PM)] - pre[PRE + (k0 & PM)]) * f0;
                if (preLen < 1) { x = a0 * fd; y = b0 * fd; }
                fd = Math.max(0, Math.min(1, fd + feedStep));
                if (gated) {
                    // The room rings until the input has been quiet for a while, then the door slams.
                    if (Math.abs(x) + Math.abs(y) > 0.03f) held = keep; else if (held > 0) held--;
                    gate += ((held > 0 ? 1 : 0) - gate) * (held > 0 ? 0.02f : shut);
                }
                if (shimmer) { x += up; y += up; }
                x = smear(x, 0, pos, fold);
                y = smear(y, 4, pos, fold);
                float mono = 0;
                for (int k = 0; k < 8; k++) {
                    double at = (pos & LM) + LINE - len[k];
                    int j = (int) at;
                    float f = (float) (at - j), c = ln[k * LINE + (j & LM)];
                    c += (ln[k * LINE + (j + 1 & LM)] - c) * f;
                    len[k] += step[k];
                    // A small all-pass inside every line doubles the density with each trip.
                    int n = k * ALL + (pos - INNER[k] & AM);
                    float e = in[n], v = c - 0.5f * e;
                    in[k * ALL + (pos & AM)] = v;
                    c = e + 0.5f * v;
                    lp[k] += (c - lp[k]) * damp;
                    hp[k] += (lp[k] - hp[k]) * cut;
                    z[k] = (lp[k] - hp[k]) * gain[k];
                }
                float outL = z[0] - z[2] + z[4] - z[6] + 0.4f * (z[1] - z[5]), outR = z[1] - z[3] + z[5] - z[7] + 0.4f * (z[2] - z[6]);
                // Everything into everything, with equal strength and no loss.
                float a1 = z[0] + z[1], a2 = z[0] - z[1], a3 = z[2] + z[3], a4 = z[2] - z[3], a5 = z[4] + z[5], a6 = z[4] - z[5], a7 = z[6] + z[7], a8 = z[6] - z[7];
                float c1 = a1 + a3, c2 = a2 + a4, c3 = a1 - a3, c4 = a2 - a4, c5 = a5 + a7, c6 = a6 + a8, c7 = a5 - a7, c8 = a6 - a8;
                float h = 0.35355339f, xi = x * 0.5f + 1e-18f, yi = y * 0.5f + 1e-18f;
                int at = pos & LM;
                ln[at] = (c1 + c5) * h + xi;
                ln[LINE + at] = (c2 + c6) * h + yi;
                ln[2 * LINE + at] = (c3 + c7) * h + xi;
                ln[3 * LINE + at] = (c4 + c8) * h + yi;
                ln[4 * LINE + at] = (c1 - c5) * h - xi;
                ln[5 * LINE + at] = (c2 - c6) * h - yi;
                ln[6 * LINE + at] = (c3 - c7) * h - xi;
                ln[7 * LINE + at] = (c4 - c8) * h - yi;
                if (shimmer) {
                    // Two overlapping grains read the tail at double speed: one octave up, fed back into the room.
                    mono = (outL + outR) * 0.5f * loud;
                    sh[pos & SM] = mono;
                    grain += 1 / 2880.0;
                    if (grain >= 1) grain -= 1;
                    double g2 = grain < 0.5 ? grain + 0.5 : grain - 0.5;
                    double base = (pos & SM) + SHIFT - 2;
                    float v1 = 1 - (float) Math.abs(2 * grain - 1), v2 = 1 - v1;
                    v1 = v1 * v1 * (3 - 2 * v1);
                    v2 = 1 - v1;
                    float s1 = line(sh, SM, base - 2880 * (1 - grain)), s2 = line(sh, SM, base - 2880 * (1 - g2));
                    tl += (s1 * v1 + s2 * v2 - tl) * 0.45f;
                    up = (float) SynthTrack.sat(tl * 0.62f);
                }
                float k = loud * 0.8f;
                outL = outL * k + x * direct;
                outR = outR * k + y * direct;
                if (gated) { outL *= gate; outR *= gate; }
                float dr = dry(mix), we = wet(mix);
                l[i] = a0 * dr + outL * we;
                r[i] = b0 * dr + outR * we;
                pos++;
                loud += dl;
                preLen += dp;
                mix += d[5];
            }
            w = pos & 0xFFFFF;
        }

        /** Four all-pass stages that turn a click into a soft burst. */
        private float smear(float x, int from, int pos, float g) {
            float[] b = smear;
            for (int k = from; k < from + 4; k++) {
                float e = b[k * DIF + (pos - SMEAR[k] & DM)], v = x - g * e;
                b[k * DIF + (pos & DM)] = v;
                x = e + g * v;
            }
            return x;
        }
    }
}
