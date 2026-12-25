package app.monogrid;

import java.util.Random;

/** Maths shared by everything that makes sound. The drum sounds themselves are in {@link Drums}. */
final class Synth {
    static final int SR = 48000;
    private static final double TAU = Math.PI * 2;

    private Synth() {}

    // ---- building blocks ----

    static float[] buf(double seconds) { return new float[(int) (seconds * SR)]; }

    static double exp(double t, double tau) { return Math.exp(-t / tau); }

    static double hz(double midi) { return 440 * Math.pow(2, (midi - 69) / 12); }

    /** Sine with a falling pitch: the core of kicks, toms and zaps. */
    static void sweep(float[] b, double from, double to, double pitchTau, double ampTau, double gain) {
        double ph = 0;
        for (int i = 0; i < b.length; i++) {
            double t = i / (double) SR;
            ph += (to + (from - to) * exp(t, pitchTau)) / SR;
            double attack = Math.min(1, t / 0.0008);
            b[i] += (float) (Math.sin(TAU * ph) * exp(t, ampTau) * attack * gain);
        }
    }

    static float[] noise(double seconds, long seed) {
        float[] b = buf(seconds);
        Random r = new Random(seed);
        for (int i = 0; i < b.length; i++) b[i] = r.nextFloat() * 2 - 1;
        return b;
    }

    static float[] env(float[] b, double attack, double tau) {
        for (int i = 0; i < b.length; i++) {
            double t = i / (double) SR;
            b[i] *= (float) (Math.min(1, t / Math.max(attack, 1e-5)) * exp(t, tau));
        }
        return b;
    }

    /** State variable filter. mode: 0 low, 1 band, 2 high. */
    static float[] filter(float[] b, int mode, double cutoff, double q) {
        Svf f = new Svf();
        f.set(cutoff, q);
        for (int i = 0; i < b.length; i++) b[i] = f.run(b[i], mode);
        return b;
    }

    static float[] drive(float[] b, double g) {
        double n = 1 / Math.tanh(g);
        for (int i = 0; i < b.length; i++) b[i] = (float) (Math.tanh(b[i] * g) * n);
        return b;
    }

    static float[] add(float[] a, float[] b, double g) {
        int n = Math.min(a.length, b.length);
        for (int i = 0; i < n; i++) a[i] += (float) (b[i] * g);
        return a;
    }

    static float[] delayAdd(float[] a, float[] b, double seconds, double g) {
        int d = (int) (seconds * SR);
        for (int i = 0; i + d < a.length && i < b.length; i++) a[i + d] += (float) (b[i] * g);
        return a;
    }

    /** Sample-and-hold plus bit reduction. */
    static float[] crush(float[] b, int hold, double levels) {
        float h = 0;
        for (int i = 0; i < b.length; i++) {
            if (i % hold == 0) h = (float) (Math.round(b[i] * levels) / levels);
            b[i] = h;
        }
        return b;
    }

    static double blep(double p, double dt) {
        if (p < dt) { p /= dt; return p + p - p * p - 1; }
        if (p > 1 - dt) { p = (p - 1) / dt; return p * p + p + p + 1; }
        return 0;
    }

    static float[] saw(float[] b, double f, double phase, double gain) {
        double p = phase, dt = f / SR;
        for (int i = 0; i < b.length; i++) {
            b[i] += (float) ((2 * p - 1 - blep(p, dt)) * gain);
            p += dt;
            if (p >= 1) p -= 1;
        }
        return b;
    }

    static float[] pulse(float[] b, double f, double width, double gain) {
        double p = 0, dt = f / SR;
        for (int i = 0; i < b.length; i++) {
            double q = p + 1 - width;
            if (q >= 1) q -= 1;
            b[i] += (float) (((p < width ? 1 : -1) + blep(p, dt) - blep(q, dt)) * gain);
            p += dt;
            if (p >= 1) p -= 1;
        }
        return b;
    }

    /** Fade the last few milliseconds, remove DC and set the peak level. */
    static float[] finish(float[] b, double peak) {
        filter(b, 2, 18, 0.7);
        int f = Math.min(b.length, SR / 100);
        for (int i = 0; i < f; i++) b[b.length - 1 - i] *= i / (float) f;
        float m = 1e-6f;
        for (float v : b) m = Math.max(m, Math.abs(v));
        float g = (float) (peak / m);
        for (int i = 0; i < b.length; i++) b[i] *= g;
        return b;
    }

    // ---- drums ----

    static float[] kick(double from, double to, double pt, double at, double click, double drv, double len) {
        float[] b = buf(len);
        sweep(b, from, to, pt, at, 1);
        sweep(b, from * 6, to * 3, 0.004, 0.006, click);
        add(b, env(filter(noise(0.02, 1), 2, 3000, 0.7), 0.0002, 0.003), click * 0.5);
        return finish(drive(b, drv), 0.95);
    }

    static float[] metal(double tune, double hp, double tau, double noiseMix, double len) {
        double[] r = {205.3, 304.4, 369.6, 522.7, 540, 800};
        float[] b = buf(len);
        for (double f : r) pulse(b, f * tune, 0.5, 0.16);
        add(b, noise(len, 7), noiseMix);
        filter(b, 1, hp * 1.25, 1.2);
        filter(b, 2, hp, 0.9);
        return env(b, 0.0004, tau);
    }

    static float[] hat(double tune, double hp, double tau, double mix, double len) {
        return finish(metal(tune, hp, tau, mix, len), 0.8);
    }

    static float[] snare(double f, double body, double noiseHz, double nTau, double bTau, double drv, double len) {
        float[] b = buf(len);
        sweep(b, f * 2.2, f, 0.012, bTau, body);
        sweep(b, f * 3, f * 1.78, 0.010, bTau * 0.6, body * 0.5);
        float[] n = noise(len, 3);
        filter(n, 2, noiseHz, 0.8);
        add(b, env(n, 0.0005, nTau), 0.6);
        return finish(drive(b, drv), 0.92);
    }

    static float[] clap(double hz, double tail, double len) {
        float[] b = buf(len);
        double[] at = {0, 0.011, 0.021, 0.033};
        for (int k = 0; k < 4; k++) {
            float[] n = noise(len, 20 + k);
            filter(n, 1, hz, 1.1);
            filter(n, 2, hz * 0.55, 0.7);
            env(n, 0.0004, k == 3 ? tail : 0.0055);
            delayAdd(b, n, at[k], 1);
        }
        return finish(drive(b, 1.6), 0.9);
    }

    static float[] tom(double f, double tau, double len) {
        float[] b = buf(len);
        sweep(b, f * 2.4, f, 0.045, tau, 1);
        sweep(b, f * 3.6, f * 1.5, 0.03, tau * 0.5, 0.25);
        add(b, env(filter(noise(0.08, 5), 1, 1800, 0.8), 0.0004, 0.012), 0.35);
        return finish(drive(b, 1.7), 0.92);
    }

    /** Inharmonic FM strike for anvils, pipes and bells. */
    static float[] strike(double f, double ratio, double index, double iTau, double tau, double len) {
        float[] b = buf(len);
        double p = 0, m = 0;
        for (int i = 0; i < b.length; i++) {
            double t = i / (double) SR;
            m += f * ratio / SR;
            p += f / SR;
            b[i] = (float) (Math.sin(TAU * p + index * exp(t, iTau) * Math.sin(TAU * m)) * exp(t, tau)
                    * Math.min(1, t / 0.0006));
        }
        return b;
    }

    // ---- tonal ----

    /** Detuned saws through a low-pass whose cutoff decays or wobbles. */
    static float[] sawBass(double midi, double detune, double sub, double lo, double hi, double fTau,
                           double wobbleHz, double q, double drv, double aTau, double len) {
        float[] b = buf(len);
        double f = hz(midi);
        saw(b, f, 0, 0.4);
        saw(b, f * (1 + detune), 0.37, 0.4);
        saw(b, f * (1 - detune), 0.71, 0.4);
        Svf s = new Svf();
        for (int i = 0; i < b.length; i++) {
            double t = i / (double) SR;
            if ((i & 15) == 0) {
                double m = wobbleHz > 0 ? 0.5 + 0.5 * Math.cos(TAU * wobbleHz * t) : exp(t, fTau);
                s.set(lo * Math.pow(hi / lo, m), q);
            }
            b[i] = s.run(b[i], 0);
        }
        drive(b, drv);
        float[] low = buf(len);
        sweep(low, f, f, 1, 1e6, sub);
        add(b, low, 1);
        env(b, 0.003, aTau);
        return finish(b, 0.9);
    }

    static float[] chord(double root, int[] notes, double lo, double hi, double fTau, double aTau, double len) {
        float[] b = buf(len);
        double ph = 0.1;
        for (int n : notes) {
            double f = hz(root + n);
            saw(b, f * 1.004, ph, 0.25);
            saw(b, f * 0.996, ph + 0.4, 0.25);
            ph += 0.13;
        }
        Svf s = new Svf();
        for (int i = 0; i < b.length; i++) {
            if ((i & 15) == 0) s.set(lo * Math.pow(hi / lo, exp(i / (double) SR, fTau)), 1.6);
            b[i] = s.run(b[i], 0);
        }
        return finish(env(drive(b, 1.3), 0.002, aTau), 0.85);
    }

    static float[] gate(float[] b, double hold, double fade) {
        for (int i = 0; i < b.length; i++) {
            double t = i / (double) SR;
            if (t > hold) b[i] *= (float) Math.max(0, 1 - (t - hold) / fade);
        }
        return b;
    }

    /** Topology-preserving state variable filter. */
    static final class Svf {
        private double g, k, a1, a2, a3, s1, s2;

        void set(double hz, double q) {
            g = Math.tan(Math.PI * Math.min(Math.max(hz, 10), SR * 0.46) / SR);
            k = 1 / q;
            a1 = 1 / (1 + g * (g + k));
            a2 = g * a1;
            a3 = g * a2;
        }

        void copyFrom(Svf o) { g = o.g; k = o.k; a1 = o.a1; a2 = o.a2; a3 = o.a3; }

        void reset() { s1 = s2 = 0; }

        float run(double x, int mode) {
            double v3 = x - s2;
            double v1 = a1 * s1 + a2 * v3;
            double v2 = s2 + a2 * s1 + a3 * v3;
            s1 = 2 * v1 - s1 + 1e-20;
            s2 = 2 * v2 - s2 + 1e-20;
            return (float) (mode == 0 ? v2 : mode == 1 ? v1 * k : x - k * v1 - v2);
        }
    }
}
