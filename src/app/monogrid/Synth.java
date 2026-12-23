package app.monogrid;

import java.util.Random;

/** Renders every drum and synth sound from maths, so the app ships without sample files. */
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

    // ---- kits ----

    /** Eight mono sounds for a kit, in the order of {@link Kits#SOUNDS}. */
    static float[][] render(int kit) {
        switch (kit) {
            case Kits.TECHNO: return techno();
            case Kits.DUBSTEP: return dubstep();
            case Kits.INDUSTRIAL: return industrial();
            case Kits.SYNTHWAVE: return synthwave();
            default: return trap();
        }
    }

    private static float[][] techno() {
        float[] rumble = buf(0.9);
        sweep(rumble, 55, 55, 1, 0.35, 1);
        add(rumble, env(filter(noise(0.9, 9), 0, 140, 1.2), 0.03, 0.3), 1.2);
        drive(rumble, 2.2);
        filter(rumble, 0, 190, 0.8);
        env(rumble, 0.02, 0.5);
        float[] ride = metal(1.31, 5200, 0.42, 0.25, 1.4);
        add(ride, strike(3150, 1.47, 2.0, 0.2, 0.25, 1.4), 0.12);
        float[] blip = strike(880, 1.5, 3.2, 0.018, 0.055, 0.35);
        return new float[][]{
            kick(230, 49, 0.028, 0.19, 0.7, 2.4, 0.6), finish(rumble, 0.9), clap(1350, 0.085, 0.5),
            hat(1.12, 7600, 0.028, 0.4, 0.15), hat(1.12, 7000, 0.17, 0.4, 0.6), finish(ride, 0.75),
            chord(57, new int[]{0, 3, 7, 10}, 320, 5200, 0.07, 0.16, 0.8), finish(blip, 0.8)};
    }

    private static float[][] dubstep() {
        float[] sub = buf(1.2);
        sweep(sub, 43.65, 43.65, 1, 0.9, 1);
        drive(sub, 2.8);
        env(sub, 0.006, 1.2);
        // Growl: FM voice pushed through two moving formant bands.
        float[] src = strike(87.3, 1.0, 7, 0.9, 5, 0.75);
        saw(src, 87.3 * 1.006, 0.2, 0.6);
        float[] growl = buf(0.75);
        Svf a = new Svf(), c = new Svf();
        for (int i = 0; i < growl.length; i++) {
            double t = i / (double) SR;
            if ((i & 15) == 0) {
                double m = 0.5 - 0.5 * Math.cos(TAU * t * 4.667);
                a.set(300 + 700 * m, 5);
                c.set(900 + 1700 * m, 6);
            }
            growl[i] = (float) (a.run(src[i], 1) * 1.1 + c.run(src[i], 1) * 0.9 + src[i] * 0.12);
        }
        gate(drive(growl, 3.2), 0.6, 0.12);
        float[] zap = buf(0.7);
        sweep(zap, 5200, 90, 0.07, 0.22, 1);
        add(zap, env(filter(noise(0.7, 12), 1, 2500, 0.7), 0.001, 0.12), 0.3);
        float[] sn = snare(196, 1.0, 1500, 0.12, 0.085, 2.2, 0.55);
        add(sn, clap(1700, 0.09, 0.5), 0.35);
        return new float[][]{
            kick(290, 52, 0.022, 0.14, 0.5, 2.6, 0.5), finish(sn, 0.95),
            hat(1.3, 8600, 0.022, 0.5, 0.12), hat(1.2, 7600, 0.20, 0.5, 0.7), finish(sub, 0.9),
            sawBass(41, 0.007, 0.5, 110, 2600, 1, 4.667, 2.4, 2.6, 3, 0.86),
            finish(growl, 0.85), finish(drive(zap, 1.8), 0.8)};
    }

    private static float[][] industrial() {
        float[] bd = kick(320, 46, 0.03, 0.22, 0.7, 7, 0.65);
        add(bd, env(filter(noise(0.3, 31), 1, 900, 0.6), 0.0005, 0.04), 0.35);
        float[] sn = snare(165, 0.8, 900, 0.11, 0.07, 4, 0.5);
        add(sn, strike(431, 2.76, 5, 0.05, 0.09, 0.5), 0.45);
        float[] hiss = env(filter(noise(0.12, 33), 1, 6200, 1.6), 0.0003, 0.02);
        float[] steam = env(filter(noise(0.8, 34), 2, 4200, 1.2), 0.012, 0.16);
        float[] anvil = strike(1130, 1.4142, 3.5, 0.12, 0.28, 1.3);
        add(anvil, strike(2675, 1.93, 2, 0.06, 0.12, 1.3), 0.5);
        float[] pipe = strike(233, 2.83, 4.5, 0.07, 0.2, 0.9);
        add(pipe, env(filter(noise(0.1, 35), 1, 2200, 1), 0.0003, 0.01), 0.6);
        float[] grind = sawBass(33, 0.011, 0.4, 160, 1900, 0.12, 0, 2.2, 6, 0.28, 0.7);
        float[] slam = buf(1.3);
        sweep(slam, 140, 38, 0.06, 0.3, 1);
        add(slam, env(filter(noise(1.3, 36), 0, 1400, 0.7), 0.001, 0.2), 1.1);
        add(slam, strike(97, 3.37, 6, 0.2, 0.35, 1.3), 0.4);
        return new float[][]{
            finish(drive(bd, 2.5), 0.95), finish(crush(drive(sn, 1.8), 3, 24), 0.9),
            finish(drive(hiss, 2), 0.75), finish(steam, 0.7), finish(anvil, 0.75),
            finish(drive(pipe, 2.4), 0.85), finish(crush(grind, 2, 40), 0.85), finish(drive(slam, 3), 0.92)};
    }

    private static float[][] synthwave() {
        // Gated snare: dense bright tail that shuts abruptly.
        float[] sn = snare(185, 0.9, 1100, 0.10, 0.09, 1.8, 0.6);
        float[] tail = filter(noise(0.6, 41), 1, 2300, 0.5);
        add(sn, gate(env(tail, 0.004, 0.35), 0.21, 0.03), 0.55);
        float[] bass = sawBass(33, 0.004, 0.35, 240, 2600, 0.075, 0, 1.5, 1.5, 0.30, 0.6);
        return new float[][]{
            kick(180, 52, 0.024, 0.15, 0.8, 1.7, 0.45), finish(sn, 0.95), clap(1150, 0.12, 0.6),
            hat(1.0, 8000, 0.032, 0.6, 0.16), hat(1.0, 7400, 0.22, 0.6, 0.8), tom(98, 0.24, 0.9),
            bass, chord(57, new int[]{0, 7, 12, 15}, 500, 6500, 0.16, 0.45, 1.6)};
    }

    private static float[][] trap() {
        float[] sub = buf(2.0);
        sweep(sub, 150, 43.65, 0.018, 0.75, 1);
        drive(sub, 4.5);
        float[] rim = strike(1720, 0.53, 1.2, 0.01, 0.018, 0.15);
        add(rim, env(filter(noise(0.05, 51), 1, 3500, 1), 0.0002, 0.004), 0.5);
        float[] bell = strike(698.5, 3.5, 1.9, 0.22, 0.5, 1.6);
        add(bell, strike(1397, 1.0, 0.4, 0.2, 0.3, 1.6), 0.25);
        float[] sn = snare(205, 0.7, 2100, 0.085, 0.05, 1.7, 0.4);
        return new float[][]{
            kick(260, 55, 0.02, 0.10, 0.6, 2.4, 0.35), finish(sub, 0.95), finish(sn, 0.9),
            clap(1500, 0.11, 0.55), hat(1.45, 9000, 0.020, 0.5, 0.1), hat(1.4, 8000, 0.16, 0.5, 0.6),
            finish(rim, 0.8), finish(bell, 0.75)};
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
