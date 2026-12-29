package app.monogrid;

import java.util.Arrays;

/** One synth instrument: three wavetable oscillators, sub, noise, two filters, envelopes, LFOs and the matrix, per voice. */
final class SynthTrack {
    private static final int BLOCK = 64, POOL = 24, MAX_VOICES = 16, OSCS = Params.OSCS, LFOS = Params.LFOS, UNI = 9, EVENTS = 96;
    private static final double SR = Synth.SR, TWO32 = 4294967296.0;
    private static final int VP = Params.PATCH_END_VOICE;

    volatile int cap = UNI;

    // ---- fixed tables ----

    /** Place of each unison voice between -1 and 1, and its side. Neighbours alternate sides so both ears hear high and low. */
    private static final float[][] PLACE = new float[UNI + 1][UNI], SIDE = new float[UNI + 1][UNI];
    static {
        for (int n = 2; n <= UNI; n++) for (int u = 0; u < n; u++) {
            double x = 2.0 * u / (n - 1) - 1;
            int pair = Math.min(u, n - 1 - u);
            boolean edge = pair == 0;
            // Slightly uneven spacing keeps the beating from sounding regular.
            PLACE[n][u] = (float) (x + (edge || x == 0 ? 0 : 0.045 * Math.sin(u * 7.3 + n)));
            SIDE[n][u] = (float) (x * (pair % 2 == 0 ? 1 : -1));
        }
    }

    /** Half-band low-pass for coming back from double rate. */
    private static final float[] HALF = new float[8];
    static final int HALF_LEN = 30;
    static {
        double sum = 0.5;
        double[] c = new double[8];
        for (int k = 0; k < 8; k++) {
            int d = 2 * k + 1;
            c[k] = Math.sin(Math.PI * d / 2) / (Math.PI * d) * bessel(6.2 * Math.sqrt(1 - d * d / 256.0)) / bessel(6.2);
            sum += 2 * c[k];
        }
        for (int k = 0; k < 8; k++) HALF[k] = (float) (c[k] * 0.5 / (sum - 0.5));
    }

    private static double bessel(double x) {
        double s = 1, t = 1;
        for (int k = 1; k < 30; k++) { t *= x / (2 * k) * x / (2 * k); s += t; }
        return s;
    }

    /** x holds HALF_LEN old samples, then 2n new ones. Writes n samples to out. */
    static void halve(float[] x, float[] out, int from, int n) {
        float a = HALF[0], b = HALF[1], c = HALF[2], d = HALF[3], e = HALF[4], f = HALF[5], g = HALF[6], h = HALF[7];
        for (int i = 0, j = 15; i < n; i++, j += 2) {
            out[from + i] = 0.5f * x[j] + a * (x[j - 1] + x[j + 1]) + b * (x[j - 3] + x[j + 3]) + c * (x[j - 5] + x[j + 5]) + d * (x[j - 7] + x[j + 7])
                    + e * (x[j - 9] + x[j + 9]) + f * (x[j - 11] + x[j + 11]) + g * (x[j - 13] + x[j + 13]) + h * (x[j - 15] + x[j + 15]);
        }
    }

    /** The missing samples in between when going up to double rate: x holds HALF_LEN / 2 old samples, then n new ones; out gets 2n. */
    static void twice(float[] x, float[] out, int n) {
        float a = 2 * HALF[0], b = 2 * HALF[1], c = 2 * HALF[2], d = 2 * HALF[3], e = 2 * HALF[4], f = 2 * HALF[5], g = 2 * HALF[6], h = 2 * HALF[7];
        for (int i = 0; i < n; i++) {
            out[2 * i] = a * (x[i + 7] + x[i + 8]) + b * (x[i + 6] + x[i + 9]) + c * (x[i + 5] + x[i + 10]) + d * (x[i + 4] + x[i + 11])
                    + e * (x[i + 3] + x[i + 12]) + f * (x[i + 2] + x[i + 13]) + g * (x[i + 1] + x[i + 14]) + h * (x[i] + x[i + 15]);
            out[2 * i + 1] = x[i + 8];
        }
    }

    /** 2 to the power of x, good to about seven digits. */
    static double exp2(double x) {
        if (x < -40) return 0;
        if (x > 40) x = 40;
        int k = (int) (x + 64) - 64;
        double f = (x - k) * 0.6931471805599453;
        double m = 1 + f * (1 + f * (0.5 + f * (0.16666666666 + f * (0.041666666666 + f * (0.0083333333 + f * (0.00138888889 + f * 0.0002012))))));
        return m * Double.longBitsToDouble((long) (k + 1023) << 52);
    }

    /** Soft clip close to tanh, exactly 1 from 3 upwards. */
    static double sat(double x) {
        if (x > 3) return 1;
        if (x < -3) return -1;
        double q = x * x;
        return x * (27 + q) / (27 + 9 * q);
    }

    // ---- state ----

    private static final class Env {
        static final int IDLE = 0, ATTACK = 1, HOLD = 2, DECAY = 3, RELEASE = 4;
        int stage, left, hold;
        double level, up, down, away, sustain;
        private float a = -1, h = -1, d = -1, r = -1, speed = -1;

        void set(float[] p, int at, float faster) {
            float x = p[at + Params.E_ATTACK];
            if (x != a) { a = x; up = 1 - Math.exp(-1.6094 / (Params.seconds(x) * SR)); }
            x = p[at + Params.E_HOLD];
            if (x != h) { h = x; hold = x <= 0 ? 0 : (int) (Params.seconds(x) * SR); }
            x = p[at + Params.E_DECAY];
            if (x != d || faster != speed) { d = x; speed = faster; down = Math.exp(-4.6 * faster / (Params.seconds(x) * SR)); }
            x = p[at + Params.E_RELEASE];
            if (x != r) { r = x; away = Math.exp(-4.6 / (Math.max(0.003, Params.seconds(x)) * SR)); }
            sustain = p[at + Params.E_SUSTAIN];
        }

        void start() { stage = ATTACK; }

        void stop() { if (stage != IDLE) stage = RELEASE; }

        void run(float[] out, int from, int to) {
            int i = from;
            double v = level;
            while (i < to) {
                switch (stage) {
                    case ATTACK: {
                        double c = up;
                        while (i < to) {
                            v += (1.25 - v) * c;
                            if (v >= 1) { v = 1; stage = hold > 0 ? HOLD : DECAY; left = hold; out[i++] = 1; break; }
                            out[i++] = (float) v;
                        }
                        break;
                    }
                    case HOLD: {
                        int m = Math.min(to - i, left);
                        for (int k = 0; k < m; k++) out[i++] = 1;
                        left -= m;
                        if (left <= 0) stage = DECAY;
                        break;
                    }
                    case DECAY: {
                        double c = down, s = sustain;
                        v -= s;
                        for (; i < to; i++) { v *= c; out[i] = (float) (v + s); }
                        v += s;
                        if (s <= 0 && v < 5e-5) { v = 0; stage = IDLE; }
                        break;
                    }
                    case RELEASE: {
                        double c = away;
                        v += 1e-4;
                        for (; i < to; i++) { v *= c; out[i] = (float) Math.max(0, v - 1e-4); }
                        v -= 1e-4;
                        if (v <= 0) { v = 0; stage = IDLE; }
                        break;
                    }
                    default: { for (; i < to; i++) out[i] = 0; v = 0; }
                }
            }
            level = v;
        }
    }

    private static final class Osc {
        final int[] ph = new int[UNI];
        final float[] f1 = new float[UNI], f2 = new float[UNI];
        /** Gain of each unison voice left and right: now, aim, and step per sample during this piece. */
        final float[] gl = new float[UNI], gr = new float[UNI], tl = new float[UNI], tr = new float[UNI], sl = new float[UNI], sr = new float[UNI];
        final double[] ratio = new double[UNI];
        final int[] inc = new int[UNI], dinc = new int[UNI];
        int uni = 1, warp;
        double hz;
        float q, q0, dq;
        Wavetables.Table tab, was;
        int mip, k, wasMip, wasK;
        float at, t0, dt, wasT;
        boolean live, fades;
        float level = -1, blend, width, pan, detune;
        int count = -1;
    }

    private static final class Filt {
        final double[] zl = new double[8], zr = new double[8];
        float[] ll, lr;
        int w;
        int type;
        double oct, g, g1, g2, d, res, drive, mix, a1, a2, a3;
        boolean fresh = true;
        void reset() { Arrays.fill(zl, 0); Arrays.fill(zr, 0); fresh = true; if (ll != null) { Arrays.fill(ll, 0); Arrays.fill(lr, 0); } }
    }

    private static final class Voice {
        boolean on, gate, first, stereo;
        int id, age;
        double pitch, now, glide;
        /** The way the pitch goes around the key, how far along it is in points, and points per sample. Null stays on the key. */
        byte[] curve;
        float along, pace;
        float vel, y, yNow, accent, random;
        float fade, fadeStep, duck, gain, loud;
        final Env[] env = {new Env(), new Env(), new Env()};
        final Osc[] osc = new Osc[OSCS];
        final Filt[] filt = {new Filt(), new Filt()};
        final float[] src = new float[16], lfo = new float[LFOS], fadeIn = new float[LFOS], place = new float[OSCS];
        final double[] turn = new double[LFOS];
        final int[] cycle = new int[LFOS];
        final int[] seed = new int[LFOS];
        float wander, aim;
        int subPh, noise;
        /** The recording this note plays, or null, and its place in it. */
        Samples.Ready rec;
        double recPos, recStep;
        float recG;
        double subHz;
        float subG, noiseG, noiseEnv, nl, nr, nc;
        final float[] histL = new float[HALF_LEN], histR = new float[HALF_LEN], back = new float[4];
        // What the voice is built from right now. Changes wait for a short dip.
        int route, over, subShape, wait;
        boolean subIn;

        Voice() { for (int i = 0; i < OSCS; i++) osc[i] = new Osc(); }
    }

    private final Voice[] voices = new Voice[POOL];
    /** Semitones the whole track is bent by, from a wheel on another device. */
    float bend;
    private float bendNow;
    private Voice newest, mono;
    private int rng, clock;
    private double lastPitch = 60;
    private boolean played;
    private float sweep;

    // Work space.
    private final float[] vp = new float[VP], bufL = new float[BLOCK * 2], bufR = new float[BLOCK * 2], altL = new float[BLOCK * 2], altR = new float[BLOCK * 2];
    private final float[] wave = new float[BLOCK * 2], wave2 = new float[BLOCK * 2], win = new float[BLOCK * 2], envA = new float[BLOCK], spare = new float[BLOCK];
    private final float[] fir = new float[HALF_LEN + BLOCK * 2];
    private final float[] blended = new float[(1 << Wavetables.BITS[0]) + 1];
    private final int[] raw = new int[BLOCK * 2], bent = new int[BLOCK * 2];
    private final float[][] modOut = new float[OSCS][BLOCK * 2 + 4];
    private final boolean[] modSource = new boolean[OSCS];
    private final float[] fa = new float[3], ff = new float[3];
    private Project.Mod[] mods = new Project.Mod[0];

    // Notes waiting for the next block.
    private final int[] evKind = new int[EVENTS], evAt = new int[EVENTS], evId = new int[EVENTS];
    private final double[] evPitch = new double[EVENTS];
    private final float[] evVel = new float[EVENTS], evY = new float[EVENTS], evSpan = new float[EVENTS];
    private final byte[][] evCurve = new byte[EVENTS][];
    private int events;

    // Keys held in one-voice modes, newest last.
    private final int[] heldId = new int[16];
    private final double[] heldPitch = new double[16];
    private final float[] heldY = new float[16];
    private int held;

    // LFOs that run freely, shared by all voices.
    private final double[] freeTurn = new double[LFOS];
    private final int[] freeCycle = new int[LFOS];
    private final float[] freeValue = new float[LFOS], shown = new float[LFOS];
    private boolean rendered, modded;

    SynthTrack(long seed) {
        rng = (int) (seed ^ seed >>> 32) * 0x9E3779B1 | 1;
        for (int i = 0; i < POOL; i++) voices[i] = new Voice();
        for (int i = 0; i < LFOS; i++) { freeValue[i] = 0.5f; shown[i] = 0.5f; }
        Wavetables.get(0);
    }

    private int next() {
        int x = rng;
        x ^= x << 13;
        x ^= x >>> 17;
        x ^= x << 5;
        return rng = x;
    }

    /** -1 to 1. */
    private float dice() { return next() * 4.656612873e-10f; }

    // ---- notes ----

    private void queue(int kind, int at, double pitch, float vel, int id, float y, byte[] curve, float span) {
        if (events >= EVENTS) { if (kind == 1) return; events--; }
        at = Math.max(0, Math.min(BLOCK - 1, at));
        int i = events++;
        for (; i > 0 && evAt[i - 1] > at; i--) {
            evKind[i] = evKind[i - 1]; evAt[i] = evAt[i - 1]; evId[i] = evId[i - 1]; evPitch[i] = evPitch[i - 1]; evVel[i] = evVel[i - 1]; evY[i] = evY[i - 1];
            evCurve[i] = evCurve[i - 1]; evSpan[i] = evSpan[i - 1];
        }
        evKind[i] = kind; evAt[i] = at; evId[i] = id; evPitch[i] = pitch; evVel[i] = vel; evY[i] = y;
        evCurve[i] = curve; evSpan[i] = span;
    }

    void on(int offset, double pitch, float vel, int id, boolean slide, float y) { on(offset, pitch, vel, id, slide, y, null, 0); }

    /** curve: the way the pitch goes around the key within so many samples, or null. */
    void on(int offset, double pitch, float vel, int id, boolean slide, float y, byte[] curve, float span) {
        if (!(pitch > -200 && pitch < 300)) return;
        queue(slide ? 2 : 1, offset, pitch, Math.max(0, Math.min(1, vel)), id, y, curve != null && curve.length > 1 && span >= 1 ? curve : null, span);
    }

    void off(int offset, int id) { queue(0, offset, 0, 0, id, 0, null, 0); }

    void slide(int id, float y) {
        y = Math.max(0, Math.min(1, y));
        for (Voice v : voices) if (v.on && v.gate && v.id == id) v.y = y;
        for (int i = 0; i < events; i++) if (evId[i] == id && evKind[i] > 0) evY[i] = y;
        for (int i = 0; i < held; i++) if (heldId[i] == id) heldY[i] = y;
    }

    void release() {
        events = held = 0;
        for (Voice v : voices) if (v.on) let(v);
    }

    void kill() {
        events = held = 0;
        for (Voice v : voices) if (v.on) { v.gate = false; fade(v, 96); }
        mono = null;
    }

    private static void let(Voice v) {
        v.gate = false;
        for (Env e : v.env) e.stop();
    }

    private static void fade(Voice v, int samples) { v.fadeStep = Math.max(v.fadeStep, 1f / samples); }

    private void apply(int e, float[] p) {
        int mode = Math.round(p[Params.V_MODE]), id = evId[e];
        if (evKind[e] == 0) {
            int top = held > 0 ? heldId[held - 1] : -1;
            boolean had = false;
            for (int i = held - 1; i >= 0; i--) if (heldId[i] == id) {
                for (int k = i; k < held - 1; k++) { heldId[k] = heldId[k + 1]; heldPitch[k] = heldPitch[k + 1]; heldY[k] = heldY[k + 1]; }
                held--;
                had = true;
                break;
            }
            if (mode > 0 && had && mono != null && mono.on && mono.gate && mono.id == id && id == top && held > 0) {
                // Back to the key that is still down, without a new attack.
                int t = held - 1;
                mono.id = heldId[t];
                mono.y = heldY[t];
                mono.pitch = lastPitch = heldPitch[t];
                mono.curve = null;
                mono.glide = Params.glide(p[Params.V_GLIDE]);
                return;
            }
            for (Voice v : voices) if (v.on && v.gate && v.id == id) let(v);
            return;
        }
        boolean slide = evKind[e] == 2;
        double pitch = evPitch[e], glide = Params.glide(p[Params.V_GLIDE]);
        float vel = evVel[e];
        if (slide) glide = Math.max(glide, 0.06);
        if (mode == 0) {
            held = 0;
            mono = null;
            Voice v = take(Math.max(1, Math.min(MAX_VOICES, Math.round(p[Params.V_VOICES]))));
            begin(v, id, pitch, vel, evY[e], p);
            if (glide > 0.001 && played) { v.now = lastPitch; v.glide = glide; }
        } else {
            boolean legato = mono != null && mono.on && mono.fadeStep == 0 && (mono.gate || slide && mono.age < 12);
            if (held == heldId.length) {
                for (int k = 0; k < held - 1; k++) { heldId[k] = heldId[k + 1]; heldPitch[k] = heldPitch[k + 1]; heldY[k] = heldY[k + 1]; }
                held--;
            }
            heldId[held] = id;
            heldPitch[held] = pitch;
            heldY[held++] = evY[e];
            for (Voice v : voices) if (v.on && v != mono && v.gate) let(v);
            // A recording cannot be struck again on the same voice: it would go on from where it is, or stay silent after its end.
            if (mono != null && mono.on && Samples.keys(Math.round(p[Params.REC + Params.R_SOUND])) != null && !(legato && (slide || mode == 2) && mono.rec != null)) fade(mono, 144);
            if (mono == null || !mono.on || mono.fadeStep > 0) {
                Voice v = take(MAX_VOICES);
                begin(v, id, pitch, vel, evY[e], p);
                if (glide > 0.001 && played && (mode == 1 || slide)) { v.now = lastPitch; v.glide = glide; }
                mono = v;
            } else {
                Voice v = mono;
                v.id = id;
                v.y = evY[e];
                v.pitch = pitch;
                boolean moves = mode == 1 || legato || slide;
                v.glide = moves ? glide : 0;
                if (!(legato && (slide || mode == 2))) {
                    v.vel = vel;
                    accent(v, p);
                    v.random = dice();
                    for (Env x : v.env) x.start();
                    v.noiseEnv = 1;
                    for (int i = 0; i < LFOS; i++) { v.turn[i] = 0; v.cycle[i] = 0; v.fadeIn[i] = 0; v.seed[i] = next(); }
                } else for (Env x : v.env) if (x.stage == Env.RELEASE) x.stage = Env.DECAY;
                v.gate = true;
                newest = v;
            }
        }
        newest.curve = evCurve[e];
        if (newest.curve != null) { // the path holds the slide from the note before
            newest.along = 0;
            newest.pace = (newest.curve.length - 1) / evSpan[e];
            newest.now = pitch;
            newest.glide = 0;
        }
        lastPitch = pitch;
        played = true;
    }

    /** A free voice. When the limit is reached the quietest one is faded out on a spare. */
    private Voice take(int limit) {
        int n = 0;
        Voice quiet = null, free = null, dying = null;
        for (Voice v : voices) {
            if (!v.on) { free = v; continue; }
            if (v.fadeStep > 0) { if (dying == null || v.fade < dying.fade) dying = v; continue; }
            n++;
            if (quiet == null || worth(v) < worth(quiet)) quiet = v;
        }
        if (n >= limit) fade(quiet, 144);
        return free != null ? free : dying != null ? dying : quiet;
    }

    private static float worth(Voice v) { return v.loud * (v.gate ? 4 : 1) + (v.first ? 8 : 0); }

    private void accent(Voice v, float[] p) {
        v.accent = 0;
        if (Math.round(p[Params.FILTER]) == Params.FT_ACID || Math.round(p[Params.FILTER + Params.FILTER_SIZE]) == Params.FT_ACID) {
            // Accents in a row push the filter further each time, as the capacitor in the old box never quite empties.
            if (v.vel > 0.85f) { v.accent = 0.55f + 3 * (v.vel - 0.85f); sweep = Math.min(1, sweep * 0.7f + 0.45f); } else sweep *= 0.45f;
        }
    }

    private void begin(Voice v, int id, double pitch, float vel, float y, float[] p) {
        v.on = v.gate = v.first = true;
        v.id = id;
        v.age = 0;
        v.pitch = v.now = pitch;
        v.glide = 0;
        v.vel = vel;
        v.y = v.yNow = y;
        v.random = dice();
        accent(v, p);
        v.fade = v.duck = 1;
        v.fadeStep = 0;
        v.stereo = false;
        v.wait = 0;
        v.noiseEnv = 1;
        v.nl = v.nr = 0;
        v.noise = next() | 1;
        v.wander = 0;
        v.aim = dice();
        v.subPh = 0;
        v.rec = Samples.keys(Math.round(p[Params.REC + Params.R_SOUND]));
        if (v.rec != null) v.recPos = p[Params.REC + Params.R_START] * (v.rec.loop ? v.rec.from : v.rec.length * 0.98);
        v.recStep = 0;
        v.loud = 1;
        Arrays.fill(v.histL, 0);
        Arrays.fill(v.histR, 0);
        Arrays.fill(v.back, 0);
        Arrays.fill(v.src, 0);
        for (Env e : v.env) { e.level = 0; e.start(); }
        for (Filt f : v.filt) f.reset();
        for (int i = 0; i < LFOS; i++) { v.turn[i] = 0; v.cycle[i] = 0; v.fadeIn[i] = 0; v.seed[i] = next(); }
        for (int o = 0; o < OSCS; o++) {
            Osc x = v.osc[o];
            v.place[o] = dice();
            x.count = -1;
            x.tab = null;
            float spread = p[Params.OSC + o * Params.OSC_SIZE + Params.O_PHASE];
            for (int u = 0; u < UNI; u++) { x.ph[u] = (int) (long) ((next() >>> 1) * 2.0 * spread); x.f1[u] = x.f2[u] = 0; }
        }
        newest = v;
    }

    // ---- LFOs ----

    private static float hash(int a, int b) {
        int h = a * 0x9E3779B1 ^ b * 0x85EBCA77;
        h = (h ^ h >>> 15) * 0x2C1B3C6D;
        h = (h ^ h >>> 12) * 0x297A2D39;
        return ((h ^ h >>> 15) >>> 1) * 4.656612873e-10f;
    }

    private static float shape(int shape, double p, int cycle, int seed, float[] drawn) {
        switch (shape) {
            case 0: return 0.5f + 0.5f * sine((float) p);
            case 1: { double x = p + 0.25; if (x >= 1) x -= 1; return (float) (1 - Math.abs(2 * x - 1)); }
            case 2: return (float) p;
            case 3: return (float) (1 - p);
            case 4: return p < 0.5 ? 1 : 0;
            case 5: return hash(cycle, seed);
            case 6: { float a = hash(cycle, seed), b = hash(cycle + 1, seed), t = (float) p; return a + (b - a) * t * t * (3 - 2 * t); }
            default: { double x = p * (Project.DRAW - 1); int k = Math.min(Project.DRAW - 2, (int) x); return (float) (drawn[k] + (drawn[k + 1] - drawn[k]) * (x - k)); }
        }
    }

    /** Sine of p turns, p from 0 to 1. */
    private static float sine(float p) {
        float x = p < 0.25f ? p : p < 0.75f ? 0.5f - p : p - 1;
        x *= 6.2831853f;
        float q = x * x;
        return x * (1 - q * (0.16666667f - q * (0.0083333310f - q * 0.00019840874f)));
    }

    private void moveFree(Project.Track t, float[] p, double bpm, double beat) {
        Project.Mod[] ms = t.mods;
        Voice v = newest != null && newest.on ? newest : null;
        for (int i = 0; i < LFOS; i++) {
            int at = Params.LFO + i * Params.LFO_SIZE;
            float rate = p[at + Params.L_RATE];
            for (Project.Mod m : ms) if (m.target == at + Params.L_RATE) rate += m.amount * source(m.source, v, t, p);
            rate = Math.max(0, Math.min(1, rate));
            if (p[at + Params.L_SYNC] > 0.5f) {
                double x = beat * 4 / Params.cycleSteps(rate), c = Math.floor(x);
                freeTurn[i] = x - c;
                freeCycle[i] = (int) (long) c;
            } else {
                double x = freeTurn[i] + 0.02 * exp2(rate * 10.965784284662087) * BLOCK / SR, c = Math.floor(x);
                freeTurn[i] = x - c;
                freeCycle[i] += (int) c;
            }
            freeValue[i] = shape(Math.round(p[at + Params.L_SHAPE]), freeTurn[i], freeCycle[i], i, t.drawn[i]);
            if (v == null) shown[i] = freeValue[i];
        }
    }

    float lfo(int i) { return shown[i]; }

    /** Value of a matrix source: the swinging LFO shapes, key and random run from -1 to 1, everything else from 0 to 1. */
    private float source(int s, Voice v, Project.Track t, float[] p) {
        if (s >= Project.Mod.MACRO1 && s <= Project.Mod.MACRO4) return p[Params.MACRO + s - Project.Mod.MACRO1];
        if (v != null) return s >= 0 && s < 16 ? v.src[s] : 0;
        if (s >= Project.Mod.LFO1 && s <= Project.Mod.LFO4) {
            int i = s - Project.Mod.LFO1;
            return Math.round(p[Params.LFO + i * Params.LFO_SIZE]) == Params.DRAWN ? freeValue[i] : 2 * freeValue[i] - 1;
        }
        return 0;
    }

    void effectMods(Project.Track t, float[] p, double bpm, double beat) {
        // Drum tracks never call render, so whichever of the two comes first in a block moves the shared LFOs.
        if (modded) { moveFree(t, p, bpm, beat); rendered = false; }
        modded = true;
        Project.Mod[] ms = t.mods;
        Voice v = newest != null && newest.on ? newest : null;
        boolean any = false;
        for (Project.Mod m : ms) {
            int g = m.target;
            if (g < Params.FX || g >= Params.PATCH_END) continue;
            p[g] += m.amount * source(m.source, v, t, p) * (Params.HIGH[g] - Params.LOW[g]);
            any = true;
        }
        if (any) for (Project.Mod m : ms) {
            int g = m.target;
            if (g >= Params.FX && g < Params.PATCH_END) {
                float x = p[g];
                if (Params.stepped(g)) x = Math.round(x);
                p[g] = Params.clamp(g, x);
            }
        }
    }

    // ---- rendering ----

    boolean render(Project.Track t, float[] p, float[] l, float[] r, double bpm, double beat) {
        if (rendered) { moveFree(t, p, bpm, beat); modded = false; }
        rendered = true;
        for (int i = 0; i < BLOCK; i++) l[i] = r[i] = 0;
        mods = t.mods;
        boolean any = events > 0;
        if (!any) for (Voice v : voices) if (v.on) { any = true; break; }
        if (!any) return false;
        bendNow += (bend - bendNow) * 0.3f;
        if (Math.abs(bend - bendNow) < 0.001f) bendNow = bend;
        int at = 0, e = 0;
        while (at < BLOCK) {
            while (e < events && evAt[e] <= at) apply(e++, p);
            int to = e < events ? evAt[e] : BLOCK;
            for (Voice v : voices) if (v.on) voice(v, t, p, l, r, at, to, bpm);
            at = to;
        }
        events = 0;
        Voice v = newest;
        if (v != null && v.on) for (int i = 0; i < LFOS; i++) shown[i] = v.lfo[i];
        return true;
    }

    private void moveSources(Voice v, Project.Track t, float[] p, int n, double bpm) {
        float[] s = v.src;
        v.yNow += (v.y - v.yNow) * Math.min(1, n * 0.006f);
        s[Project.Mod.ENV1] = (float) v.env[0].level;
        s[Project.Mod.ENV2] = (float) v.env[1].level;
        s[Project.Mod.ENV3] = (float) v.env[2].level;
        s[Project.Mod.VELOCITY] = v.vel;
        s[Project.Mod.KEY] = (float) Math.max(-1, Math.min(1, (v.now - 60) / 48));
        s[Project.Mod.RANDOM] = v.random;
        s[Project.Mod.SLIDE] = v.yNow;
        for (int i = 0; i < 4; i++) s[Project.Mod.MACRO1 + i] = p[Params.MACRO + i];
        for (int i = 0; i < LFOS; i++) {
            int at = Params.LFO + i * Params.LFO_SIZE, mode = Math.round(p[at + Params.L_MODE]), shape = Math.round(p[at + Params.L_SHAPE]);
            float x;
            if (mode == 0) x = freeValue[i];
            else {
                float rate = vp[at + Params.L_RATE];
                double hz = p[at + Params.L_SYNC] > 0.5f ? bpm / 15 / Params.cycleSteps(rate) : 0.02 * exp2(rate * 10.965784284662087);
                double y = v.turn[i];
                x = shape(shape, y, v.cycle[i], v.seed[i], t.drawn[i]);
                y += hz * n / SR;
                if (y >= 1) {
                    if (mode == 2) y = 0.9999999; else { int c = (int) y; y -= c; v.cycle[i] += c; }
                }
                v.turn[i] = y;
            }
            float f = vp[at + Params.L_FADE], rest = shape == Params.DRAWN ? 0 : 0.5f;
            if (f > 0) {
                v.fadeIn[i] = Math.min(1, v.fadeIn[i] + (float) (n / (SR * Params.seconds(f))));
                x = rest + (x - rest) * v.fadeIn[i];
            }
            v.lfo[i] = x;
            s[Project.Mod.LFO1 + i] = shape == Params.DRAWN ? x : 2 * x - 1;
        }
    }

    /** Fills vp with this voice's own control values. Returns the pitch wire total in semitones. */
    private double matrix(Voice v, float[] p) {
        System.arraycopy(p, 0, vp, 0, VP);
        double pitch = 0;
        Project.Mod[] ms = mods;
        for (Project.Mod m : ms) {
            int g = m.target, s = m.source;
            if (s <= 0 || s > 15) continue;
            if (g == Project.Mod.PITCH) pitch += 48.0 * m.amount * v.src[s];
            else if (g >= 0 && g < VP) vp[g] += m.amount * v.src[s] * (Params.HIGH[g] - Params.LOW[g]);
        }
        for (Project.Mod m : ms) if (m.target >= 0 && m.target < VP) vp[m.target] = Params.clamp(m.target, vp[m.target]);
        float faster = 1 + 1.2f * v.accent;
        v.env[0].set(vp, Params.ENV, 1);
        v.env[1].set(vp, Params.ENV + Params.ENV_SIZE, faster);
        v.env[2].set(vp, Params.ENV + 2 * Params.ENV_SIZE, 1);
        return pitch;
    }

    private static boolean low(int type) {
        return type == Params.FT_OFF || type == Params.FT_LADDER24 || type == Params.FT_LADDER12 || type == Params.FT_LOW12 || type == Params.FT_LOW24
                || type == Params.FT_ACID || type == Params.FT_SCREAM;
    }

    /** Compares the wanted build of the voice with the current one, and takes it over when asked. */
    private boolean build(Voice v, boolean take) {
        boolean same = true;
        int over = 0;
        for (int o = 0; o < OSCS; o++) {
            int at = Params.OSC + o * Params.OSC_SIZE, w = Math.round(vp[at + Params.O_WARP]);
            int u = Math.max(1, Math.min(Math.min(cap, UNI), Math.round(vp[at + Params.O_UNISON])));
            Osc x = v.osc[o];
            if (x.warp != w || x.uni != u) same = false;
            if (take) { if (x.warp != w) x.q = Float.NaN; x.warp = w; x.uni = u; }
            if (w != 0 && vp[at + Params.O_ON] > 0.5f) over = 1;
        }
        boolean comb = false, hot = false, in = true;
        for (int f = 0; f < 2; f++) {
            int at = Params.FILTER + f * Params.FILTER_SIZE, k = Math.round(vp[at + Params.F_TYPE]);
            if (v.filt[f].type != k) same = false;
            if (take) { if (v.filt[f].type != k) v.filt[f].type = k; v.filt[f].reset(); }
            if (k == Params.FT_COMB || k == Params.FT_COMB_NEG) comb = true;
            if (!low(k)) in = false;
            // Some slack so that a drive knob resting on the border does not flip back and forth.
            float d = vp[at + Params.F_DRIVE] + (v.over == 2 ? 0.08f : 0);
            if (k == Params.FT_SCREAM ? d > 0.2f : (k == Params.FT_LADDER24 || k == Params.FT_LADDER12 || k == Params.FT_ACID) && d > 0.45f) hot = true;
        }
        if (hot && !comb) over = 2;
        int route = Math.round(vp[Params.F_ROUTE]), sub = Math.round(vp[Params.SUB_SHAPE]);
        if (v.over != over || v.route != route || v.subShape != sub || v.subIn != in) same = false;
        if (take) {
            if (v.over != over) { Arrays.fill(v.histL, 0); Arrays.fill(v.histR, 0); }
            v.over = over;
            v.route = route;
            v.subShape = sub;
            v.subIn = in;
        }
        return same;
    }

    private void voice(Voice v, Project.Track t, float[] p, float[] l, float[] r, int from, int to, double bpm) {
        int n = to - from;
        // Controls aim for the end of the block. A piece that stops earlier goes only part of the way.
        float part = n / (float) (BLOCK - from);
        if (v.first) {
            System.arraycopy(p, 0, vp, 0, VP);
            moveSources(v, t, p, 0, bpm);
            matrix(v, p);
            for (int e = 1; e < 3; e++) v.env[e].run(spare, 0, n);
        } else {
            for (int e = 1; e < 3; e++) v.env[e].run(spare, 0, n);
            System.arraycopy(p, 0, vp, 0, VP);
            for (Project.Mod m : mods) {
                int g = m.target;
                if (g >= Params.LFO && g < Params.V_MODE) vp[g] = Params.clamp(g, vp[g] + m.amount * v.src[m.source & 15]);
            }
        }
        moveSources(v, t, p, n, bpm);
        double bend = matrix(v, p);
        boolean same = build(v, v.first);
        float d0 = v.duck, d1 = Math.max(0, Math.min(1, d0 + (same || v.first ? n : -n) / 64f));
        // Stay silent until the filters have settled after a rebuild.
        if (v.wait > 0) { v.wait -= n; d1 = d0; }
        v.duck = d1;

        // Pitch: glide, transpose, wires and slow analog wandering.
        if (v.now != v.pitch) {
            if (v.glide <= 0.0005) v.now = v.pitch;
            else {
                v.now += (v.pitch - v.now) * (1 - Math.exp(-n * 4 / (v.glide * SR)));
                if (Math.abs(v.now - v.pitch) < 0.003) v.now = v.pitch;
            }
        }
        float drift = vp[Params.V_DRIFT];
        if ((next() & 255) == 0) v.aim = dice();
        v.wander += (v.aim - v.wander) * 0.008f;
        double path = 0;
        if (v.curve != null) {
            v.along = Math.min(v.curve.length - 1, v.along + v.pace * n);
            int k = Math.min(v.curve.length - 2, (int) v.along);
            path = Project.Note.FINE * (v.curve[k] + (v.curve[k + 1] - v.curve[k]) * (v.along - k));
        }
        double note = v.now + path + bend + bendNow + Math.round(vp[Params.V_PITCH]);

        int rate = v.over > 0 ? 2 : 1, m = n * rate;
        double fs = SR * rate;
        prepare(v, note, drift, m, fs, part);
        if (v.rec != null && v.rec.r != null && !v.stereo) widen(v);
        for (int i = 0; i < m; i++) bufL[i] = 0;
        if (v.stereo) for (int i = 0; i < m; i++) bufR[i] = 0;
        oscillators(v, m);
        noise(v, m, fs, part, n);
        if (v.rec != null) recording(v, note, m, fs, part, p);
        boolean sub = sub(v, note, m, fs, part);
        if (sub && v.subIn) mix(v, m, 1);
        int len = m;
        double rateNow = fs;
        if (v.over == 1) { down(v, n); len = n; rateNow = SR; }
        filters(v, note, drift, len, rateNow, part);
        if (v.over == 2) down(v, n);
        if (sub && !v.subIn) mix(v, n, rate);

        // Loudness.
        v.env[0].run(envA, 0, n);
        float vel = vp[Params.V_VELOCITY], lev = vp[Params.V_LEVEL];
        float aim = (1 - vel * (1 - v.vel * (0.35f + 0.65f * v.vel))) * lev * lev * 2.05f * (1 + 0.4f * v.accent);
        if (v.first) v.gain = aim;
        float g = v.gain, dg = (aim - g) * part / n;
        v.gain = g + dg * n;
        float f = v.fade, df = v.fadeStep, d = d0, dd = (d1 - d0) / n;
        float[] a = bufL, b = v.stereo ? bufR : bufL, env = envA;
        if (df == 0 && d0 == 1 && d1 == 1) {
            for (int i = 0; i < n; i++) {
                float k = env[i] * g;
                g += dg;
                l[from + i] += a[i] * k;
                r[from + i] += b[i] * k;
            }
        } else {
            for (int i = 0; i < n; i++) {
                float k = env[i] * g * f * d;
                g += dg;
                d += dd;
                f = Math.max(0, f - df);
                l[from + i] += a[i] * k;
                r[from + i] += b[i] * k;
            }
            v.fade = f;
        }
        v.loud = (float) v.env[0].level * v.gain;
        v.first = false;
        v.age = v.gate ? 0 : v.age + 1;
        if (d1 == 0 && !same && v.wait <= 0) { build(v, true); v.wait = 48; }
        if (v.env[0].stage == Env.IDLE || df > 0 && f <= 0) {
            v.on = v.gate = false;
            if (mono == v) mono = null;
        }
    }

    /** Halves the rate of the voice buffers in place. */
    private void down(Voice v, int n) {
        System.arraycopy(v.histL, 0, fir, 0, HALF_LEN);
        System.arraycopy(bufL, 0, fir, HALF_LEN, 2 * n);
        System.arraycopy(fir, 2 * n, v.histL, 0, HALF_LEN);
        halve(fir, bufL, 0, n);
        if (!v.stereo) return;
        System.arraycopy(v.histR, 0, fir, 0, HALF_LEN);
        System.arraycopy(bufR, 0, fir, HALF_LEN, 2 * n);
        System.arraycopy(fir, 2 * n, v.histR, 0, HALF_LEN);
        halve(fir, bufR, 0, n);
    }

    // ---- oscillators ----

    /** The one number a warp works with, from its amount. */
    private static float strength(int warp, float a) {
        switch (warp) {
            case Params.W_SYNC: case Params.W_SOFT_SYNC: return (float) exp2(3.5 * a);
            case Params.W_FORMANT: return (float) exp2(3 * a);
            case Params.W_BEND: return 12 * a * a;
            case Params.W_PWM: return 1 / (1 - 0.95f * a);
            case Params.W_ASYM: return 0.5f - 0.48f * a;
            case Params.W_FLIP: return 1 - 0.5f * a;
            case Params.W_QUANTIZE: return (float) Math.rint(exp2(9 - 7.4 * a));
            case Params.W_FM: return 1.6f * a * a;
            case Params.W_FEEDBACK: return 0.32f * a * a;
            default: return a;
        }
    }

    /** How much higher the brightest part of the wave ends up. */
    private static double stretch(int warp, float q) {
        switch (warp) {
            case Params.W_SYNC: case Params.W_SOFT_SYNC: case Params.W_FORMANT: case Params.W_PWM: return q;
            case Params.W_BEND: return 1 + 0.4 * q;
            case Params.W_ASYM: return Math.min(6, 0.5 / q);
            case Params.W_MIRROR: return q > 0 ? 2 : 1;
            case Params.W_FM: return 1 + 3 * q;
            case Params.W_FEEDBACK: return 1 + 4 * q;
            default: return 1;
        }
    }

    private void prepare(Voice v, double note, float drift, int m, double fs, float part) {
        for (int o = 0; o < OSCS; o++) modSource[o] = false;
        for (int o = 0; o < OSCS; o++) {
            int w = v.osc[o].warp;
            if (w >= Params.W_FM && w <= Params.W_RING && vp[Params.OSC + o * Params.OSC_SIZE + Params.O_ON] > 0.5f) modSource[(o + 1) % OSCS] = true;
        }
        for (int o = 0; o < OSCS; o++) {
            Osc x = v.osc[o];
            int at = Params.OSC + o * Params.OSC_SIZE, uni = x.uni;
            boolean on = vp[at + Params.O_ON] > 0.5f;
            float level = on ? vp[at + Params.O_LEVEL] : 0;
            modSource[o] &= on;
            if (level == 0 && !v.first) {
                boolean silent = true;
                for (int u = 0; u < UNI; u++) if (x.gl[u] != 0 || x.gr[u] != 0) { silent = false; break; }
                x.live = modSource[o] || !silent;
            } else x.live = level > 0 || modSource[o];
            if (!x.live) {
                if (v.first) for (int u = 0; u < UNI; u++) x.gl[u] = x.gr[u] = 0;
                x.tab = null;
                x.level = 0;
                x.count = -1;
                continue;
            }
            float blend = vp[at + Params.O_BLEND], width = vp[at + Params.O_WIDTH], pan = vp[at + Params.O_PAN] * 2 - 1, detune = vp[at + Params.O_DETUNE];
            if (x.count != uni || level != x.level || blend != x.blend || width != x.width || pan != x.pan || detune != x.detune) {
                x.count = uni;
                x.level = level;
                x.blend = blend;
                x.width = width;
                x.pan = pan;
                x.detune = detune;
                float sum = 0;
                int mid = (uni - 1) / 2, mid2 = uni / 2;
                for (int u = 0; u < uni; u++) { float g = u == mid || u == mid2 ? 1 : blend; sum += g * g; }
                float k = level * level / (float) Math.sqrt(sum);
                double cents = 100 * Math.pow(detune, 1.7);
                for (int u = 0; u < uni; u++) {
                    float g = (u == mid || u == mid2 ? 1 : blend) * k, s = Math.max(-1, Math.min(1, pan + SIDE[uni][u] * width * (1 - Math.abs(pan))));
                    x.tl[u] = g * (float) Math.sqrt(1 - s);
                    x.tr[u] = g * (float) Math.sqrt(1 + s);
                    x.ratio[u] = exp2(PLACE[uni][u] * cents / 1200);
                }
                for (int u = uni; u < UNI; u++) x.tl[u] = x.tr[u] = 0;
            }
            if (!v.stereo && (pan != 0 || uni > 1 && width > 0)) widen(v);
            for (int u = 0; u < uni; u++) {
                if (v.first) { x.gl[u] = x.tl[u]; x.gr[u] = x.tr[u]; }
                x.sl[u] = (x.tl[u] - x.gl[u]) * part / m;
                x.sr[u] = (x.tr[u] - x.gr[u]) * part / m;
            }
            for (int u = uni; u < UNI; u++) x.gl[u] = x.gr[u] = 0;

            double semi = note + 12 * Math.round(vp[at + Params.O_OCTAVE]) + Math.round(vp[at + Params.O_SEMI]) + (vp[at + Params.O_FINE] - 0.5f) * 2
                    + drift * (0.08 * v.place[o] + 0.07 * v.wander * (o == 1 ? -1 : 1));
            double hz = Math.min(20000, 440 * exp2((semi - 69) / 12));
            boolean anew = v.first || x.tab == null;
            double h0 = anew ? hz : x.hz, h1 = h0 + (hz - h0) * part;
            x.hz = h1;
            for (int u = 0; u < uni; u++) {
                double k = x.ratio[u] * TWO32 / fs;
                int i0 = (int) (long) (h0 * k), i1 = (int) (long) (h1 * k);
                x.inc[u] = i0;
                x.dinc[u] = h0 == h1 ? 0 : (i1 - i0) / m;
            }

            float q = strength(x.warp, vp[at + Params.O_AMOUNT]);
            if (x.warp >= Params.W_FM && x.warp <= Params.W_RING && !(vp[Params.OSC + (o + 1) % OSCS * Params.OSC_SIZE + Params.O_ON] > 0.5f)) q = 0;
            if (anew || x.q != x.q || x.warp == Params.W_QUANTIZE) x.q = q;
            x.q0 = x.q;
            x.dq = (q - x.q) * part / m;
            x.q = x.q + x.dq * m;

            int index = Math.round(vp[at + Params.O_TABLE]);
            Wavetables.Table tab = Wavetables.get(index);
            float place = vp[at + Params.O_FRAME];
            if (tab == null) { tab = Wavetables.BASIC; place = 2 / 3f; }
            // Which octave copy. What folds back lands above 18 kHz.
            double top = (fs == SR ? 30000 : 44000) / (Math.max(h0, h1) * stretch(x.warp, Math.max(x.q0, x.q)));
            int mip = 0;
            while (mip < Wavetables.MIPS - 1 && (Wavetables.TOP >> mip) > top) mip++;
            float y = place * (tab.frames - 1), y0 = anew || tab != x.tab ? y : x.at, y1 = y0 + (y - y0) * part;
            int k = Math.min(tab.frames - 2, (int) y1);
            x.fades = !anew && (tab != x.tab || mip != x.mip || k != x.k);
            if (x.fades) {
                x.was = x.tab; x.wasMip = x.mip; x.wasK = x.k; x.wasT = x.at - x.k;
                x.t0 = y1 - k;
                x.dt = 0;
            } else {
                x.t0 = y0 - k;
                x.dt = (y1 - y0) / m;
            }
            x.tab = tab;
            x.mip = mip;
            x.k = k;
            x.at = y1;
        }
    }

    /** From here on the voice needs two channels: the right one takes over the state of the left. */
    private static void widen(Voice v) {
        v.stereo = true;
        System.arraycopy(v.histL, 0, v.histR, 0, HALF_LEN);
        v.nr = v.nl;
        for (Filt f : v.filt) {
            System.arraycopy(f.zl, 0, f.zr, 0, f.zl.length);
            if (f.ll != null) System.arraycopy(f.ll, 0, f.lr, 0, f.ll.length);
        }
    }

    private void oscillators(Voice v, int m) {
        Osc a = v.osc[0], b = v.osc[1], c = v.osc[2];
        boolean ab = a.live && cross(a) && modSource[1], bc = b.live && cross(b) && modSource[2], ca = c.live && cross(c) && modSource[0];
        for (int o = 0; o < OSCS; o++) if (modSource[o]) for (int i = 0; i < m + 4; i++) modOut[o][i] = 0;
        if (ab && bc && ca) {
            // A full circle: render in tiny pieces, the last link hears the piece before.
            float[] f = modOut[0];
            System.arraycopy(v.back, 0, f, 0, 4);
            for (int i = 0; i < m; i += 4) {
                int to = Math.min(m, i + 4);
                osc(v, 2, i, to, m, 0);
                osc(v, 1, i, to, m, 4);
                osc(v, 0, i, to, m, 4);
            }
            System.arraycopy(f, m, v.back, 0, 4);
        } else if (ca && ab) { osc(v, 1, 0, m, m, 4); osc(v, 0, 0, m, m, 4); osc(v, 2, 0, m, m, 4); }
        else if (ca) { osc(v, 0, 0, m, m, 4); osc(v, 2, 0, m, m, 4); osc(v, 1, 0, m, m, 4); }
        else { osc(v, 2, 0, m, m, 4); osc(v, 1, 0, m, m, 4); osc(v, 0, 0, m, m, 4); }
        for (int o = 0; o < OSCS; o++) {
            Osc x = v.osc[o];
            if (x.live) for (int u = 0; u < x.uni; u++) {
                x.gl[u] += x.sl[u] * m;
                x.gr[u] += x.sr[u] * m;
                if (x.level == 0) { if (Math.abs(x.gl[u]) < 1e-6f) x.gl[u] = 0; if (Math.abs(x.gr[u]) < 1e-6f) x.gr[u] = 0; }
            }
        }
    }

    private static boolean cross(Osc x) { return x.warp >= Params.W_FM && x.warp <= Params.W_RING; }

    /** Adds samples i0 to i1 of one oscillator to the voice buffers. lag: where its modulator is read. */
    private void osc(Voice v, int o, int i0, int i1, int m, int lag) {
        Osc x = v.osc[o];
        if (!x.live) return;
        float[] mod = modOut[(o + 1) % OSCS], w = wave;
        float k = (float) (1.414 / Math.sqrt(x.uni));
        // Many voices on a resting position: blend the two frames once instead of for every voice.
        int size = 1 << Wavetables.BITS[x.mip];
        boolean once = x.warp == 0 && !x.fades && x.dt == 0 && x.t0 > 0 && x.t0 < 1 && x.uni * (i1 - i0) * 3 > size;
        if (once) blend(x.tab.mip[x.mip], x.k * (size + 1), size + 1, x.t0, blended);
        for (int u = 0; u < x.uni; u++) {
            int inc = x.inc[u] + x.dinc[u] * i0;
            if (x.warp == 0) {
                int ph = x.ph[u];
                if (once) x.ph[u] = read(blended, 0, 32 - Wavetables.BITS[x.mip], ph, inc, x.dinc[u], w, i0, i1);
                else if (x.fades) {
                    x.ph[u] = read(x.tab, x.mip, x.k, x.t0, 0, ph, inc, x.dinc[u], w, i0, i1);
                    read(x.was, x.wasMip, x.wasK, x.wasT, 0, ph, inc, x.dinc[u], wave2, i0, i1);
                    cross(w, wave2, i0, i1, m);
                } else x.ph[u] = read(x.tab, x.mip, x.k, x.t0 + x.dt * i0, x.dt, ph, inc, x.dinc[u], w, i0, i1);
            } else if (x.warp == Params.W_FEEDBACK) feedback(x, u, inc, w, i0, i1, m);
            else {
                int ph = x.ph[u], d = x.dinc[u], step = inc;
                for (int i = i0; i < i1; i++) { raw[i] = ph; ph += step; step += d; }
                x.ph[u] = ph;
                warp(x.warp, x.q0, x.dq, mod, lag, i0, i1);
                int[] from = x.warp == Params.W_FLIP || x.warp == Params.W_AM || x.warp == Params.W_RING ? raw : bent;
                read(x.tab, x.mip, x.k, x.t0 + x.dt * i0, x.dt, from, w, i0, i1);
                if (x.fades) { read(x.was, x.wasMip, x.wasK, x.wasT, 0, from, wave2, i0, i1); cross(w, wave2, i0, i1, m); }
                if (x.warp == Params.W_MIRROR) {
                    read(x.tab, x.mip, x.k, x.t0 + x.dt * i0, x.dt, raw, wave2, i0, i1);
                    float q = x.q0 + x.dq * i0;
                    for (int i = i0; i < i1; i++) { w[i] = wave2[i] + (w[i] - wave2[i]) * q; q += x.dq; }
                } else window(x, inc, w, mod, lag, i0, i1);
            }
            if (modSource[o]) { float[] y = modOut[o]; for (int i = i0; i < i1; i++) y[i + 4] += w[i] * k; }
            add(w, bufL, x.gl[u] + x.sl[u] * i0, x.sl[u], i0, i1);
            if (v.stereo) add(w, bufR, x.gr[u] + x.sr[u] * i0, x.sr[u], i0, i1);
        }
    }

    private static void add(float[] w, float[] out, float g, float dg, int i0, int i1) {
        if (dg == 0) { if (g != 0) for (int i = i0; i < i1; i++) out[i] += w[i] * g; }
        else for (int i = i0; i < i1; i++) { out[i] += w[i] * g; g += dg; }
    }

    private static void cross(float[] now, float[] was, int i0, int i1, int m) {
        float d = 1f / m;
        for (int i = i0; i < i1; i++) now[i] = was[i] + (now[i] - was[i]) * (i + 1) * d;
    }

    /** Plays a table with steadily moving phase, blending frames k and k + 1. Returns the new phase. */
    private static int read(Wavetables.Table tab, int mip, int k, float t, float dt, int ph, int inc, int dinc, float[] out, int i0, int i1) {
        float[] a = tab.mip[mip];
        int bits = Wavetables.BITS[mip], sh = 32 - bits, n = (1 << bits) + 1, oa = k * n, mask = (1 << sh) - 1;
        float s = 1f / (1 << sh);
        if (dt == 0 && (t == 0 || t == 1)) return read(a, t == 1 ? oa + n : oa, sh, ph, inc, dinc, out, i0, i1);
        for (int i = i0; i < i1; i++) {
            int j = oa + (ph >>> sh);
            float f = (ph & mask) * s, p = a[j], q = a[j + n];
            p += (a[j + 1] - p) * f;
            q += (a[j + n + 1] - q) * f;
            out[i] = p + (q - p) * t;
            t += dt;
            ph += inc;
            inc += dinc;
        }
        return ph;
    }

    /** Plays a single frame that starts at oa. */
    private static int read(float[] a, int oa, int sh, int ph, int inc, int dinc, float[] out, int i0, int i1) {
        int mask = (1 << sh) - 1;
        float s = 1f / (1 << sh);
        for (int i = i0; i < i1; i++) {
            int j = oa + (ph >>> sh);
            float p = a[j];
            out[i] = p + (a[j + 1] - p) * ((ph & mask) * s);
            ph += inc;
            inc += dinc;
        }
        return ph;
    }

    private static void blend(float[] a, int o, int n, float t, float[] out) {
        float q = 1 - t;
        for (int i = 0; i < n; i++) out[i] = a[o + i] * q + a[o + n + i] * t;
    }

    /** The same from a list of phases. */
    private static void read(Wavetables.Table tab, int mip, int k, float t, float dt, int[] phase, float[] out, int i0, int i1) {
        float[] a = tab.mip[mip];
        int bits = Wavetables.BITS[mip], sh = 32 - bits, n = (1 << bits) + 1, oa = k * n, mask = (1 << sh) - 1;
        float s = 1f / (1 << sh);
        for (int i = i0; i < i1; i++) {
            int ph = phase[i], j = oa + (ph >>> sh);
            float f = (ph & mask) * s, p = a[j], q = a[j + n];
            p += (a[j + 1] - p) * f;
            q += (a[j + n + 1] - q) * f;
            out[i] = p + (q - p) * t;
            t += dt;
        }
    }

    private static float at(Wavetables.Table tab, int mip, int k, float t, float phase) {
        float[] a = tab.mip[mip];
        int bits = Wavetables.BITS[mip], n = (1 << bits) + 1;
        float x = phase * (1 << bits);
        int i = Math.max(0, Math.min((1 << bits) - 1, (int) x)), j = k * n + i;
        float f = x - i, p = a[j] + (a[j + 1] - a[j]) * f, q = a[j + n] + (a[j + n + 1] - a[j + n]) * f;
        return p + (q - p) * t;
    }

    private void feedback(Osc x, int u, int inc, float[] out, int i0, int i1, int m) {
        float[] a = x.tab.mip[x.mip], b = x.fades ? x.was.mip[x.wasMip] : a;
        int bits = Wavetables.BITS[x.mip], sh = 32 - bits, n = (1 << bits) + 1, oa = x.k * n, mask = (1 << sh) - 1, ph = x.ph[u], dinc = x.dinc[u];
        int bitsB = x.fades ? Wavetables.BITS[x.wasMip] : 1, shB = 32 - bitsB, nB = (1 << bitsB) + 1, ob = x.wasK * nB;
        float s = 1f / (1 << sh), t = x.t0 + x.dt * i0, f1 = x.f1[u], f2 = x.f2[u], q0 = x.q0 + x.dq * i0;
        for (int i = i0; i < i1; i++) {
            int y = ph + (int) (long) ((f1 + f2) * q0 * 2147483648f), j = oa + (y >>> sh);
            float f = (y & mask) * s, p = a[j], q = a[j + n];
            p += (a[j + 1] - p) * f;
            q += (a[j + n + 1] - q) * f;
            p += (q - p) * t;
            if (x.fades) {
                int jb = ob + (y >>> shB);
                float was = b[jb] + (b[jb + nB] - b[jb]) * x.wasT;
                p = was + (p - was) * (i + 1) / m;
            }
            out[i] = p;
            f2 = f1;
            f1 = p;
            t += x.dt;
            q0 += x.dq;
            ph += inc;
            inc += dinc;
        }
        x.f1[u] = f1;
        x.f2[u] = f2;
        x.ph[u] = ph;
    }

    private static final float UNIT = 1f / 2147483648f, FULL = 4294967296f;

    /** Bends the raw phases. q: the strength at the start, dq its step per sample. */
    private void warp(int kind, float q, float dq, float[] mod, int lag, int i0, int i1) {
        int[] r = raw, b = bent;
        q += dq * i0;
        switch (kind) {
            case Params.W_SYNC: case Params.W_SOFT_SYNC: case Params.W_FORMANT:
                for (int i = i0; i < i1; i++) { b[i] = (int) (long) ((r[i] >>> 1) * 2.0 * q); q += dq; }
                break;
            case Params.W_BEND:
                for (int i = i0; i < i1; i++) {
                    // -1 to 1 around the middle of the cycle.
                    float x = r[i] * UNIT, a = Math.abs(x);
                    x = x / (1 + q * (1 - a));
                    b[i] = (int) (long) (x * 2147483648f);
                    q += dq;
                }
                break;
            case Params.W_PWM:
                for (int i = i0; i < i1; i++) { float x = (r[i] >>> 1) * UNIT * q; b[i] = x >= 1 ? 0 : (int) (long) (x * FULL); q += dq; }
                break;
            case Params.W_ASYM:
                for (int i = i0; i < i1; i++) {
                    float x = (r[i] >>> 1) * UNIT;
                    x = x < q ? 0.5f * x / q : 0.5f + 0.5f * (x - q) / (1 - q);
                    b[i] = (int) (long) (x * FULL);
                    q += dq;
                }
                break;
            case Params.W_MIRROR:
                for (int i = i0; i < i1; i++) {
                    // Forwards in the first half, backwards in the second.
                    int x = r[i];
                    b[i] = x >= 0 ? x << 1 : -(x << 1);
                }
                break;
            case Params.W_QUANTIZE: {
                float s = 1 / q;
                for (int i = i0; i < i1; i++) b[i] = (int) (long) (((int) ((r[i] >>> 1) * UNIT * q) + 0.5f) * s * FULL);
                break;
            }
            case Params.W_FM:
                for (int i = i0; i < i1; i++) { b[i] = r[i] + (int) (long) (mod[i + lag] * q * FULL); q += dq; }
                break;
            default:
        }
    }

    /** What some warps do to the loudness inside a cycle, and the smoothing of the hard edges they cut. */
    private void window(Osc x, int inc, float[] w, float[] mod, int lag, int i0, int i1) {
        float q = x.q0 + x.dq * i0, dq = x.dq;
        int[] r = raw;
        switch (x.warp) {
            case Params.W_SYNC: {
                float end = q - (int) q, d = at(x.tab, x.mip, x.k, x.t0, 0) - at(x.tab, x.mip, x.k, x.t0, end), step = 1 / ((inc >>> 1) * UNIT);
                for (int i = i0; i < i1; i++) w[i] += edge((r[i] >>> 1) * UNIT, step) * d;
                break;
            }
            case Params.W_SOFT_SYNC:
                for (int i = i0; i < i1; i++) {
                    float p = (r[i] >>> 1) * UNIT, a = 1 - p * p;
                    w[i] *= 1 - Math.min(1, (q - 1) * 4) * (1 - a * a);
                    q += dq;
                }
                break;
            case Params.W_FORMANT:
                for (int i = i0; i < i1; i++) {
                    float p = (r[i] >>> 1) * UNIT, a = 4 * p * (1 - p);
                    w[i] *= 1 + Math.min(1, (q - 1) * 4) * (1.4f * a * a - 1);
                    q += dq;
                }
                break;
            case Params.W_FLIP: {
                float cut = at(x.tab, x.mip, x.k, x.t0, q), start = at(x.tab, x.mip, x.k, x.t0, 0), step = 1 / ((inc >>> 1) * UNIT);
                for (int i = i0; i < i1; i++) {
                    float p = (r[i] >>> 1) * UNIT, y = p - q;
                    float e = edge(p, step) * 2 * start - edge(y < 0 ? y + 1 : y, step) * 2 * cut;
                    w[i] = (p < q || q >= 1 ? w[i] : -w[i]) + (q >= 1 ? 0 : e);
                }
                break;
            }
            case Params.W_AM:
                for (int i = i0; i < i1; i++) { w[i] *= 1 + q * (0.5f * mod[i + lag] - 0.5f); q += dq; }
                break;
            case Params.W_RING:
                for (int i = i0; i < i1; i++) { w[i] *= 1 + q * (1.2f * mod[i + lag] - 1); q += dq; }
                break;
            default:
        }
    }

    /** Correction around a jump of size 1 at phase 0. step: samples per cycle. */
    private static float edge(float p, float step) {
        float t = p * step;
        if (t < 1) { t = 1 - t; return -0.5f * t * t; }
        t = (1 - p) * step;
        if (t < 1) { t = 1 - t; return 0.5f * t * t; }
        return 0;
    }

    // ---- sub and noise ----

    private static final int[] SUB_FRAME = {0, 4, 12, 8};

    /** Renders the sub into the wave buffer. */
    private boolean sub(Voice v, double note, int m, double fs, float part) {
        float level = vp[Params.SUB_LEVEL], g = level * level * 1.1f;
        if (v.first) v.subG = g;
        if (g == 0 && v.subG < 1e-6f) { v.subG = 0; v.subHz = 0; return false; }
        double hz = Math.min(20000, 440 * exp2((note + 12 * Math.round(vp[Params.SUB_OCTAVE]) - 69) / 12));
        double h0 = v.subHz == 0 || v.first ? hz : v.subHz, h1 = h0 + (hz - h0) * part;
        v.subHz = h1;
        int i0 = (int) (long) (h0 * TWO32 / fs), i1 = (int) (long) (h1 * TWO32 / fs), mip = 0;
        double top = 30000 / Math.max(h0, h1);
        while (mip < Wavetables.MIPS - 1 && (Wavetables.TOP >> mip) > top) mip++;
        v.subPh = read(Wavetables.BASIC, mip, Math.min(11, SUB_FRAME[v.subShape]), v.subShape == 2 ? 1 : 0, 0, v.subPh, i0, (i1 - i0) / m, wave, 0, m);
        float a = v.subG, d = (g - a) * part / m;
        for (int i = 0; i < m; i++) { wave[i] *= a; a += d; }
        v.subG = a;
        return true;
    }

    /** Adds the sub to both channels, dropping every other sample when it was made at double rate. */
    private void mix(Voice v, int n, int skip) {
        for (int i = 0; i < n; i++) bufL[i] += wave[i * skip];
        if (v.stereo) for (int i = 0; i < n; i++) bufR[i] += wave[i * skip];
    }

    private void noise(Voice v, int m, double fs, float part, int n) {
        float level = vp[Params.NOISE_LEVEL], len = vp[Params.NOISE_DECAY], c = vp[Params.NOISE_COLOUR] * 2 - 1;
        float e0 = v.noiseEnv;
        if (len < 0.995f && level > 0) v.noiseEnv *= (float) Math.exp(-4.6 * n / (Params.seconds(len) * SR));
        float aim = level * level * 0.8f * v.noiseEnv;
        if (v.first) v.noiseG = level * level * 0.8f * e0;
        if (aim < 1e-6f && v.noiseG < 1e-6f) { v.noiseG = 0; return; }
        float g = v.noiseG, dg = (aim - g) * part / m;
        v.noiseG = g + dg * m;
        double hz = c < 0 ? 18000 * exp2(c * 6.9) : 30 * exp2(c * 8);
        float k = (float) (1 - Math.exp(-2 * Math.PI * hz / fs));
        if (v.first) v.nc = k;
        float k0 = v.nc, dk = (k - k0) * part / m;
        v.nc = k0 + dk * m;
        // Dark noise gets a lift, or it would vanish.
        float lift = c < 0 ? 1 - 3.2f * c : 1 + 0.7f * c;
        g *= lift;
        dg *= lift;
        int x = v.noise;
        float a = v.nl, b = v.nr;
        boolean high = c >= 0;
        for (int i = 0; i < m; i++) {
            x = x * 1664525 + 1013904223;
            float w = x * UNIT;
            a += (w - a) * k0;
            bufL[i] += (high ? w - a : a) * g;
            if (v.stereo) {
                x = x * 1664525 + 1013904223;
                w = x * UNIT;
                b += (w - b) * k0;
                bufR[i] += (high ? w - b : b) * g;
            }
            g += dg;
            k0 += dk;
        }
        v.noise = x;
        v.nl = a;
        v.nr = b;
    }

    /** Adds the recording of a voice. Smaller copies serve high notes, so that they stay free of false tones. */
    private void recording(Voice v, double note, int m, double fs, float part, float[] p) {
        Samples.Ready x = v.rec;
        float level = p[Params.REC + Params.R_LEVEL], g = level * level * 0.75f;
        double step = exp2((note + 12 * Math.round(p[Params.REC + Params.R_OCTAVE]) - x.root) / 12) * SR / fs;
        step = Math.min(64, step);
        if (v.recStep == 0) { v.recStep = step; v.recG = g; }
        double s = v.recStep, ds = (step - s) * part / m, pos = v.recPos;
        float a = v.recG, da = (g - a) * part / m;
        int mip = 0;
        double size = 1;
        while (mip < Samples.MIPS - 1 && Math.max(s, step) / size > 1.35) { mip++; size *= 2; }
        float[] left = x.l[mip], right = x.r == null ? null : x.r[mip];
        double scale = 1 / size;
        int last = left.length - 1;
        for (int i = 0; i < m; i++) {
            if (x.loop) while (pos >= x.to) pos -= x.to - x.from;
            else if (pos >= x.length) { v.rec = null; break; }
            double at = pos * scale;
            int k = (int) at, k0 = k > 0 ? k - 1 : 0, k1 = Math.min(k, last), k2 = k + 1, k3 = k + 2;
            float f = (float) (at - k);
            bufL[i] += cubic(left, k0, k1, k2, k3, last, f) * a;
            if (v.stereo) bufR[i] += cubic(right == null ? left : right, k0, k1, k2, k3, last, f) * a;
            pos += s;
            s += ds;
            a += da;
        }
        v.recPos = pos;
        v.recStep = s;
        v.recG = a;
    }

    /** Smooth curve through four samples. Past the end there is silence. */
    private static float cubic(float[] x, int a, int b, int c, int d, int last, float f) {
        float y0 = x[a], y1 = x[b], y2 = c <= last ? x[c] : 0, y3 = d <= last ? x[d] : 0;
        float c1 = (y2 - y0) * 0.5f, c2 = y0 - 2.5f * y1 + 2 * y2 - 0.5f * y3, c3 = (y3 - y0) * 0.5f + 1.5f * (y1 - y2);
        return ((c3 * f + c2) * f + c1) * f + y1;
    }

    // ---- filters ----

    private void filters(Voice v, double note, float drift, int n, double fs, float part) {
        int one = v.filt[0].type, two = v.filt[1].type;
        if (v.route == 1 && one != 0 && two != 0) {
            System.arraycopy(bufL, 0, altL, 0, n);
            if (v.stereo) System.arraycopy(bufR, 0, altR, 0, n);
            filter(v, 0, bufL, bufR, note, drift, n, fs, part);
            filter(v, 1, altL, altR, note, drift, n, fs, part);
            for (int i = 0; i < n; i++) bufL[i] = (bufL[i] + altL[i]) * 0.7f;
            if (v.stereo) for (int i = 0; i < n; i++) bufR[i] = (bufR[i] + altR[i]) * 0.7f;
        } else {
            if (one != 0) filter(v, 0, bufL, bufR, note, drift, n, fs, part);
            if (two != 0) filter(v, 1, bufL, bufR, note, drift, n, fs, part);
        }
    }

    /** Where the vowels lie, from dark to bright, so that opening the filter speaks u, o, a, e, i. */
    private static final float[][] MOUTH = {{310, 640, 2450}, {430, 830, 2600}, {720, 1180, 2650}, {450, 1850, 2650}, {290, 2250, 3000}};
    private static final float[][] MOUTH_GAIN = {{1, 0.45f, 0.12f}, {1, 0.6f, 0.2f}, {1, 0.75f, 0.35f}, {0.9f, 0.6f, 0.45f}, {0.9f, 0.5f, 0.45f}};

    private void filter(Voice v, int which, float[] l, float[] r, double note, float drift, int n, double fs, float part) {
        Filt f = v.filt[which];
        int at = Params.FILTER + which * Params.FILTER_SIZE, type = f.type;
        double amount = (vp[at + Params.F_ENV] - 0.5) * 16;
        if (type == Params.FT_ACID) amount += v.accent * (0.8 + 1.2 * sweep);
        // Cutoff in octaves above 20 Hz.
        double oct = vp[at + Params.F_CUTOFF] * 9.965784284662087 + amount * v.env[1].level + (note - 60) / 12 * vp[at + Params.F_KEY] + drift * 0.12 * v.place[which];
        oct = Math.max(-0.3, Math.min(9.965784284662087, oct));
        double res = vp[at + Params.F_RESONANCE], drive = vp[at + Params.F_DRIVE], mix = vp[at + Params.F_MIX];
        if (type == Params.FT_ACID) res = Math.min(1, res + 0.08 * v.accent);
        boolean first = f.fresh;
        if (first) { f.oct = oct; f.res = res; f.drive = drive; f.mix = mix; }
        double q0 = f.res, q1 = q0 + (res - q0) * part, d0 = f.drive, d1 = d0 + (drive - d0) * part, x0 = f.mix, x1 = x0 + (mix - x0) * part;
        double o1 = f.oct + (oct - f.oct) * part;
        boolean moved = first || Math.abs(o1 - f.oct) > 1e-9;
        f.oct = o1;
        f.res = q1;
        f.drive = d1;
        f.mix = x1;
        f.fresh = false;
        double s = 1.0 / n, dx = (x1 - x0) * s;
        double hz = moved ? Math.min(20 * exp2(o1), fs * 0.46) : 0;
        boolean st = v.stereo;
        switch (type) {
            case Params.FT_COMB: case Params.FT_COMB_NEG: {
                if (f.ll == null) for (Voice w : voices) for (Filt y : w.filt) if (y.ll == null) { y.ll = new float[STRING]; y.lr = new float[STRING]; }
                boolean neg = type == Params.FT_COMB_NEG;
                if (moved) {
                    hz = Math.min(hz, fs * 0.2);
                    double w = 2 * Math.PI * hz / fs, lag = Math.atan2(0.18 * Math.sin(w), 1 - 0.18 * Math.cos(w)) / w;
                    f.g1 = Math.max(2.01, Math.min(STRING - 6, (neg ? 0.5 : 1) * fs / hz - lag));
                }
                if (first) f.g = f.g1;
                double fb0 = 0.996 * (1 - Math.pow(1 - q0, 2.2)), fb1 = q0 == q1 ? fb0 : 0.996 * (1 - Math.pow(1 - q1, 2.2));
                double from = f.g, step = (f.g1 - from) * s;
                comb(l, f.ll, f.w, f.zl, from, step, neg ? -fb0 : fb0, (neg ? fb0 - fb1 : fb1 - fb0) * s, d0, x0, dx, n);
                if (st) comb(r, f.lr, f.w, f.zr, from, step, neg ? -fb0 : fb0, (neg ? fb0 - fb1 : fb1 - fb0) * s, d0, x0, dx, n);
                f.w = f.w + n & STRING - 1;
                f.g = f.g1;
                return;
            }
            case Params.FT_FORMANT: {
                double y = Math.max(0, Math.min(4, (o1 - 1.2) / 8.2 * 4));
                int k = Math.min(3, (int) y);
                float t = (float) (y - k);
                double a1 = f.a1, a2 = f.a2, a3 = f.a3, g1 = f.g, g2 = f.g1, g3 = f.g2;
                for (int i = 0; i < 3; i++) {
                    ff[i] = (float) Math.tan(Math.PI * MOUTH[k][i] * exp2(t * Math.log(MOUTH[k + 1][i] / MOUTH[k][i]) * 1.4426950408889634) / fs);
                    fa[i] = MOUTH_GAIN[k][i] + (MOUTH_GAIN[k + 1][i] - MOUTH_GAIN[k][i]) * t;
                }
                f.g = ff[0]; f.g1 = ff[1]; f.g2 = ff[2];
                f.a1 = fa[0]; f.a2 = fa[1]; f.a3 = fa[2];
                if (first) { a1 = f.a1; a2 = f.a2; a3 = f.a3; g1 = f.g; g2 = f.g1; g3 = f.g2; }
                double damp = 0.42 * exp2(-3.2 * q1);
                mouth(l, f.zl, g1, (f.g - g1) * s, g2, (f.g1 - g2) * s, g3, (f.g2 - g3) * s, a1, a2, a3, damp, d1, x0, dx, n);
                if (st) mouth(r, f.zr, g1, (f.g - g1) * s, g2, (f.g1 - g2) * s, g3, (f.g2 - g3) * s, a1, a2, a3, damp, d1, x0, dx, n);
                return;
            }
            case Params.FT_CRUSH: {
                if (moved) f.g1 = Math.min(1, 20 * exp2(o1) * 2.45 / fs);
                double levels = exp2(14 - 11 * q1);
                crush(l, f.zl, f.g1, levels, d1, x0, dx, n);
                if (st) crush(r, f.zr, f.g1, levels, d1, x0, dx, n);
                return;
            }
            default:
        }
        double g1 = f.g;
        if (moved) g1 = Math.tan(Math.PI * hz * (type == Params.FT_ACID ? ACID_TUNE : 1) / fs);
        if (first) f.g = g1;
        double g0 = f.g, dg = (g1 - g0) * s, dq = (q1 - q0) * s, dd = (d1 - d0) * s;
        f.g = g1;
        if (type <= Params.FT_LADDER12) {
            ladder(l, f.zl, type == Params.FT_LADDER24, g0, dg, q0, dq, d0, dd, x0, dx, n);
            if (st) ladder(r, f.zr, type == Params.FT_LADDER24, g0, dg, q0, dq, d0, dd, x0, dx, n);
        } else if (type == Params.FT_ACID) {
            acid(l, f.zl, g0, dg, q0, dq, d0, dd, x0, dx, n, fs);
            if (st) acid(r, f.zr, g0, dg, q0, dq, d0, dd, x0, dx, n, fs);
        } else if (type == Params.FT_SCREAM) {
            scream(l, f.zl, g0, dg, q0, dq, d0, dd, x0, dx, n);
            if (st) scream(r, f.zr, g0, dg, q0, dq, d0, dd, x0, dx, n);
        } else if (type == Params.FT_PHASER) {
            phaser(l, f.zl, g0, dg, q0, dq, d0, dd, x0, dx, n);
            if (st) phaser(r, f.zr, g0, dg, q0, dq, d0, dd, x0, dx, n);
        } else {
            double k0 = 1.6 * exp2(-6.06 * q0), k1 = q0 == q1 ? k0 : 1.6 * exp2(-6.06 * q1);
            state(l, f.zl, type, g0, dg, k0, (k1 - k0) * s, q1, d0, dd, x0, dx, n);
            if (st) state(r, f.zr, type, g0, dg, k0, (k1 - k0) * s, q1, d0, dd, x0, dx, n);
        }
    }

    /** Drive in front of the clean filters: fades in from nothing. */
    private static double push(double x, double d) {
        if (d <= 0) return x;
        double p = 1 + 14 * d * d;
        return x + (sat(x * p * 0.8) * 1.25 / Math.sqrt(p) - x) * Math.min(1, d * 6);
    }

    /** Four one-pole stages in a loop, solved without delay, with a saturating input like the transistor ladder. */
    private static void ladder(float[] b, double[] z, boolean four, double g, double dg, double q, double dq, double d, double dd, double x, double dx, int n) {
        double s1 = z[0], s2 = z[1], s3 = z[2], s4 = z[3];
        double p0 = 0.5 * (1 + 14 * d * d), dn = d + dd * n, p1 = 0.5 * (1 + 14 * dn * dn), dp = (p1 - p0) / n;
        double o0 = 1 / Math.sqrt(p0 * 0.5), dout = (1 / Math.sqrt(p1 * 0.5) - o0) / n, pre = p0, post = o0, k = q * 4.3, dk = dq * 4.3;
        for (int i = 0; i < n; i++) {
            double in = b[i], G = g / (1 + g), h = 1 - G, G2 = G * G, G4 = G2 * G2;
            double u = in * pre * (1 + 0.55 * k) + 1e-12;
            double y4 = (G4 * u + h * (G2 * G * s1 + G2 * s2 + G * s3 + s4)) / (1 + k * G4);
            u = sat(u - k * y4);
            double w = (u - s1) * G, y = w + s1;
            s1 = y + w;
            w = (y - s2) * G; y = w + s2; s2 = y + w;
            double y2 = y;
            w = (y - s3) * G; y = w + s3; s3 = y + w;
            w = (y - s4) * G; y = w + s4; s4 = y + w;
            double out = (four ? y : y2) * post;
            b[i] = (float) (in + (out - in) * x);
            g += dg; k += dk; pre += dp; post += dout; x += dx;
        }
        z[0] = s1; z[1] = s2; z[2] = s3; z[3] = s4;
    }

    /** Tuning that puts the resonance of the diode ladder at the cutoff, and the loop gain just short of singing by itself. */
    private static final double ACID_TUNE = 0.69;
    private static final double ACID_LOOP = 17.6;

    /** Diode ladder: every stage loads the one before it, and the resonance path loses its lows. */
    private static void acid(float[] b, double[] z, double g, double dg, double q, double dq, double d, double dd, double x, double dx, int n, double fs) {
        double s1 = z[0], s2 = z[1], s3 = z[2], s4 = z[3], hp = z[4];
        double c = 2 * Math.PI * 90 / fs, k = q * ACID_LOOP, dk = dq * ACID_LOOP;
        double p0 = 0.7 * (1 + 18 * d * d), dn = d + dd * n, p1 = 0.7 * (1 + 18 * dn * dn), dp = (p1 - p0) / n;
        double post = 1.65 / Math.sqrt(p0 * 0.7), dout = (1.65 / Math.sqrt(p1 * 0.7) - post) / n, pre = p0;
        for (int i = 0; i < n; i++) {
            double in = b[i], e = 2 * g;
            double r4 = 1 / (1 + e), a4 = e * r4, b4 = s4 * r4;
            double r3 = 1 / (1 + e - g * a4), a3 = g * r3, b3 = (s3 + g * b4) * r3;
            double r2 = 1 / (1 + e - g * a3), a2 = g * r2, b2 = (s2 + g * b3) * r2;
            double r1 = 1 / (1 + e - g * a2), a1 = g * r1, b1 = (s1 + g * b2) * r1;
            double A = a1 * a2 * a3 * a4, B = b4 + a4 * (b3 + a3 * (b2 + a2 * b1));
            double u = in * pre * (1 + 0.16 * k) + 1e-12;
            double y4 = (A * (u + k * hp) + B) / (1 + k * A);
            u = sat(u - k * (y4 - hp));
            double y1 = a1 * u + b1, y2 = a2 * y1 + b2, y3 = a3 * y2 + b3;
            y4 = a4 * y3 + b4;
            hp += (y4 - hp) * c;
            s1 = 2 * y1 - s1; s2 = 2 * y2 - s2; s3 = 2 * y3 - s3; s4 = 2 * y4 - s4;
            b[i] = (float) (in + (y4 * post - in) * x);
            g += dg; k += dk; pre += dp; post += dout; x += dx;
        }
        z[0] = s1; z[1] = s2; z[2] = s3; z[3] = s4; z[4] = hp;
    }

    /** Two poles whose resonance feeds itself until it clips: rude and loud. */
    private static void scream(float[] b, double[] z, double g, double dg, double q, double dq, double d, double dd, double x, double dx, int n) {
        double s1 = z[0], s2 = z[1];
        double p0 = 0.8 * (1 + 24 * d * d), dn = d + dd * n, p1 = 0.8 * (1 + 24 * dn * dn), dp = (p1 - p0) / n, pre = p0;
        double post = 1.05 * Math.pow(p0, -0.38), dout = p0 == p1 ? 0 : (1.05 * Math.pow(p1, -0.38) - post) / n, k = 2.35 * q, dk = 2.35 * dq;
        for (int i = 0; i < n; i++) {
            double in = b[i], u = sat(in * pre) + 1e-12, damp = 2 - k / (1 + 0.9 * s1 * s1);
            double v1 = (s1 + g * (u - s2)) / (1 + g * (g + damp)), v2 = s2 + g * v1;
            s1 = 2 * v1 - s1;
            s2 = 2 * v2 - s2;
            b[i] = (float) (in + (sat(v2 * 1.2) * post - in) * x);
            g += dg; k += dk; pre += dp; post += dout; x += dx;
        }
        z[0] = s1; z[1] = s2;
    }

    /** Clean two-pole filters and their steeper pairs. Loud resonance damps itself a little. */
    private static void state(float[] b, double[] z, int type, double g, double dg, double k, double dk, double q, double d, double dd, double x, double dx, int n) {
        double s1 = z[0], s2 = z[1], s3 = z[2], s4 = z[3], trim = 1 - 0.35 * q, band = Math.pow(k, -0.43);
        boolean steep = type == Params.FT_LOW24 || type == Params.FT_HIGH24, high = type == Params.FT_HIGH12 || type == Params.FT_HIGH24;
        for (int i = 0; i < n; i++) {
            double in = b[i], u = push(in, d) + 1e-12;
            if (steep) {
                double v1 = (s3 + g * (u - s4)) / (1 + g * (g + 1.5)), v2 = s4 + g * v1;
                s3 = 2 * v1 - s3;
                s4 = 2 * v2 - s4;
                u = high ? u - 1.5 * v1 - v2 : v2;
            }
            u *= trim;
            double e = k + 0.02 * s1 * s1, v1 = (s1 + g * (u - s2)) / (1 + g * (g + e)), v2 = s2 + g * v1, y;
            s1 = 2 * v1 - s1;
            s2 = 2 * v2 - s2;
            if (high) y = u - e * v1 - v2;
            else if (type == Params.FT_BAND) y = v1 * k * band * 1.3;
            else if (type == Params.FT_NOTCH) y = (u - e * v1) / trim;
            else y = v2;
            b[i] = (float) (in + (y - in) * x);
            g += dg; k += dk; d += dd; x += dx;
        }
        z[0] = s1; z[1] = s2; z[2] = s3; z[3] = s4;
    }

    /** Six all-pass stages with feedback, mixed with the input. */
    private static void phaser(float[] b, double[] z, double g, double dg, double q, double dq, double d, double dd, double x, double dx, int n) {
        for (int i = 0; i < n; i++) {
            double in = b[i], G = g / (1 + g), u = push(in, d), y = sat((u + z[6] * q * 0.93) * 0.5) * 2 + 1e-12;
            for (int k = 0; k < 6; k++) {
                double w = (y - z[k]) * G, lp = w + z[k];
                z[k] = lp + w;
                y = 2 * lp - y;
            }
            z[6] = y;
            b[i] = (float) (in + (0.6 * (u + y) - in) * x);
            g += dg; q += dq; d += dd; x += dx;
        }
    }

    /** Length of the delay loops: down to 24 Hz. */
    private static final int STRING = 2048;

    /** Tuned delay loop: a string or a pipe. */
    private static void comb(float[] b, float[] line, int w, double[] z, double len, double step, double fb, double dfb, double d, double x, double dx, int n) {
        double lp = z[0], gain = Math.pow(1 - Math.abs(fb), 0.3) * 1.05, hot = 0.5 + 3 * d;
        for (int i = 0; i < n; i++) {
            double in = b[i], at = w - len + 2 * STRING;
            int k = (int) at;
            float t = (float) (at - k), a = line[k - 1 & STRING - 1], c = line[k & STRING - 1], e = line[k + 1 & STRING - 1], f = line[k + 2 & STRING - 1];
            // Four-point curve through the neighbours keeps high notes ringing.
            float m = 0.5f * (e - a), y = c + t * (m + t * (a - 2.5f * c + 2 * e - 0.5f * f + t * (0.5f * (f - a) + 1.5f * (c - e))));
            lp += (y - lp) * 0.82;
            double u = in * gain + lp * fb;
            line[w] = (float) (sat(u * hot) / hot + 1e-15);
            w = w + 1 & STRING - 1;
            b[i] = (float) (in + (u - in) * x);
            len += step; fb += dfb; x += dx;
        }
        z[0] = lp;
    }

    /** Three moving resonances in parallel. */
    private static void mouth(float[] b, double[] z, double g1, double d1, double g2, double d2, double g3, double d3, double a1, double a2, double a3,
                              double k, double d, double x, double dx, int n) {
        double s1 = z[0], s2 = z[1], s3 = z[2], s4 = z[3], s5 = z[4], s6 = z[5], gain = 1.5 * Math.pow(k, 0.55);
        for (int i = 0; i < n; i++) {
            double in = b[i], u = push(in, d) + 1e-12;
            double v = (s1 + g1 * (u - s2)) / (1 + g1 * (g1 + k)), lo = s2 + g1 * v, y = v * a1;
            s1 = 2 * v - s1; s2 = 2 * lo - s2;
            v = (s3 + g2 * (u - s4)) / (1 + g2 * (g2 + k)); y += v * a2;
            s4 = s4 + 2 * g2 * v; s3 = 2 * v - s3;
            v = (s5 + g3 * (u - s6)) / (1 + g3 * (g3 + k)); y += v * a3;
            s6 = s6 + 2 * g3 * v; s5 = 2 * v - s5;
            b[i] = (float) (in + (y * gain + lo * 0.12 - in) * x);
            g1 += d1; g2 += d2; g3 += d3; x += dx;
        }
        z[0] = s1; z[1] = s2; z[2] = s3; z[3] = s4; z[4] = s5; z[5] = s6;
    }

    /** Lower sample rate and fewer bits. */
    private static void crush(float[] b, double[] z, double rate, double levels, double d, double x, double dx, int n) {
        double hold = z[0], ph = z[1];
        for (int i = 0; i < n; i++) {
            double in = b[i];
            ph += rate;
            if (ph >= 1) { ph -= 1; hold = Math.rint(push(in, d) * levels) / levels; }
            b[i] = (float) (in + (hold - in) * x);
            x += dx;
        }
        z[0] = hold; z[1] = ph;
    }
}
