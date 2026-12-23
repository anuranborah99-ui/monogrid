package app.monogrid;

import java.util.Random;

/**
 * Sequencer, voices and effects. Plain Java with no Android calls and no allocation in render(),
 * so the same code plays live, exports files and runs in tests.
 */
final class Engine {
    static final int SR = Synth.SR;
    private static final int BLOCK = 64, T = Project.TRACKS;
    private static final int[] DELAY_NUM = {1, 2, 3, 4, 6}; // delay time in 16th notes

    volatile Project project;
    volatile float[][] kit;
    volatile boolean songMode;
    /** Pattern to play, or the one queued to start at the next pattern end. */
    volatile int pattern, queued = -1;
    volatile int chainPos;
    volatile boolean loopSong = true, songEnded;
    /** Peak level per track, written here and decayed by the screen. */
    final float[] peak = new float[T];
    /** Recent output for the scope. */
    final float[] scope = new float[2048];
    volatile int scopePos;

    // Live effects, held or latched on the LIVE screen. Bits for {@link #live}.
    static final int L_REPEAT4 = 1, L_REPEAT8 = 2, L_REPEAT16 = 4, L_REPEAT32 = 8, L_REVERSE = 16, L_STOP = 32,
            L_CRUSH = 64, L_ECHO = 128, L_DIVE = 256, L_RISE = 512, L_NO_KICK = 1024, L_FILL = 2048;
    volatile int live;
    /** Renders just this track, with its share of the effects, for stem export. -1 for the full mix. */
    int stem = -1;
    private boolean first;
    private int fillCount;
    private final float[] tapeL = new float[1 << 18], tapeR = new float[1 << 18];
    private int tapePos, grabMode, grabAt, grabCount;
    private double grabRead;
    private float grabMix, dry = 1, sweep, crushL, crushR;
    private final Synth.Svf sweepL = new Synth.Svf(), sweepR = new Synth.Svf();
    private boolean sweepHigh;

    // Position history, so the screen can show the step being heard rather than the one being rendered.
    private static final int HIST = 256;
    private final long[] histFrame = new long[HIST];
    private final int[] histPos = new int[HIST];
    private volatile int histCount;
    private volatile long frames;

    private volatile boolean playing;
    private volatile int startRequest, stopRequest;
    private int startSeen, stopSeen;
    private int step, chainRepeat;
    private double toNextStep;

    // UI taps waiting to be heard: track | velocity << 8 | (note + 64) << 16
    private final int[] taps = new int[32];
    private volatile int tapWrite;
    private int tapRead;

    // Hits waiting for their moment inside a step (swing and rolls).
    private static final int MAX_PEND = 128;
    private final int[] pTrack = new int[MAX_PEND], pVel = new int[MAX_PEND], pNote = new int[MAX_PEND];
    private final double[] pWait = new double[MAX_PEND];
    private int pend;

    private final Voice[][] voices = new Voice[T][2];
    private final int[] active = new int[T];
    private final Synth.Svf[] tone = new Synth.Svf[T];
    private final int[] toneMode = new int[T];
    private final float[] gl = new float[T], gr = new float[T], gd = new float[T], gv = new float[T];
    private final float[] mono = new float[BLOCK], busL = new float[BLOCK], busR = new float[BLOCK];
    private final float[] dly = new float[BLOCK], rev = new float[BLOCK], duckGain = new float[BLOCK];
    private final Synth.Svf masterL = new Synth.Svf(), masterR = new Synth.Svf();
    private int masterMode;
    private double filterPos = 0.5;
    private float duckEnv, duckSmooth, limiter = 1, masterGain;
    private final Reverb reverb = new Reverb();
    private final Random random;

    private final float[] echoL = new float[SR * 2], echoR = new float[SR * 2];
    private int echoPos;
    private double echoTime = -1;
    private float echoLpL, echoLpR;

    private static final class Voice {
        float[] data;
        double pos, inc;
        float env, envMul, gain, fade, fadeStep;
        boolean on;
    }

    Engine(Project p, float[][] sounds, long seed) {
        project = p;
        kit = sounds;
        random = new Random(seed);
        for (int t = 0; t < T; t++) {
            tone[t] = new Synth.Svf();
            voices[t][0] = new Voice();
            voices[t][1] = new Voice();
        }
    }

    // ---- control, called from the UI thread ----

    void start() { songEnded = false; startRequest++; playing = true; }

    void stop() { playing = false; stopRequest++; }

    boolean isPlaying() { return playing; }

    void tap(int track, int vel, int note) {
        taps[tapWrite & 31] = track | vel << 8 | (note + 64) << 16;
        tapWrite++;
    }

    boolean hasWork() { return playing || tapRead != tapWrite; }

    long framesRendered() { return frames; }

    /** Position heard at an output frame: pattern << 16 | chain entry << 8 | step, or -1. */
    int positionAt(long frame) {
        int n = histCount;
        for (int i = n - 1; i >= 0 && i > n - HIST + 8; i--) {
            if (histFrame[i & (HIST - 1)] <= frame) return histPos[i & (HIST - 1)];
        }
        return -1;
    }

    /** How far through the step in {@link #positionAt} the given frame is, 0 to 1. */
    float fractionAt(long frame) {
        int n = histCount;
        for (int i = n - 1; i >= 0 && i > n - HIST + 8; i--) {
            long at = histFrame[i & (HIST - 1)];
            if (at <= frame) return (float) Math.min(1, (frame - at) * project.bpm / (SR * 15.0));
        }
        return 0;
    }

    // ---- audio ----

    /** Fills interleaved stereo, returning the peak level. */
    float render(float[] out, int frameCount) {
        if (startSeen != startRequest) {
            startSeen = startRequest;
            step = 0;
            chainRepeat = 0;
            toNextStep = 0;
            pend = 0;
            first = true;
            queued = -1;
            histCount = 0;
            Project p = project;
            if (songMode) {
                if (p.chainAt(chainPos) == null) chainPos = 0;
                int[] c = p.chainAt(chainPos);
                if (c != null) pattern = c[0];
            }
        }
        if (stopSeen != stopRequest) { stopSeen = stopRequest; pend = 0; }
        while (tapRead != tapWrite) {
            int v = taps[tapRead++ & 31];
            hit(v & 255, v >> 8 & 255, (v >> 16) - 64);
        }
        float top = 0;
        int done = 0;
        while (done < frameCount) {
            if (playing && toNextStep < 1) tick();
            for (int i = 0; i < pend; ) {
                if (pWait[i] < 1) {
                    hit(pTrack[i], pVel[i], pNote[i]);
                    pend--;
                    pTrack[i] = pTrack[pend]; pVel[i] = pVel[pend]; pNote[i] = pNote[pend]; pWait[i] = pWait[pend];
                } else {
                    i++;
                }
            }
            int n = Math.min(BLOCK, frameCount - done);
            if (playing) n = Math.min(n, (int) toNextStep);
            for (int i = 0; i < pend; i++) n = Math.min(n, (int) pWait[i]);
            n = Math.max(1, n);
            top = Math.max(top, block(out, done, n));
            toNextStep -= n;
            for (int i = 0; i < pend; i++) pWait[i] -= n;
            done += n;
            frames += n;
        }
        return top;
    }

    private void tick() {
        Project p = project;
        Project.Pattern pt = p.patterns[pattern];
        if (step >= pt.length) {
            step = 0;
            if (!nextPattern(p)) { playing = false; songEnded = true; return; }
            pt = p.patterns[pattern];
        }
        double len = SR * 15.0 / p.bpm;
        double swing = (step & 1) == 1 ? p.master[Project.M_SWING] * 0.5 * len : 0;
        int h = histCount & (HIST - 1);
        histFrame[h] = frames + (long) swing;
        histPos[h] = pattern << 16 | chainPos << 8 | step;
        histCount++;
        int live = this.live, next = step + 1 >= pt.length ? 0 : step + 1;
        double nextSwing = (next & 1) == 1 ? p.master[Project.M_SWING] * 0.5 * len : 0;
        for (int t = 0; t < T; t++) {
            if (!p.audible(t) || t == 0 && (live & L_NO_KICK) != 0) continue;
            // Early hits are booked one step ahead. The very first step has no step before it, so it plays now.
            if (pt.time[t][step] >= 0) book(pt, t, step, swing + len * pt.time[t][step] / 100, len - swing);
            else if (first) book(pt, t, step, 0, len);
            if (pt.time[t][next] < 0) book(pt, t, next, len + nextSwing + len * pt.time[t][next] / 100, len - nextSwing);
        }
        if ((live & L_FILL) != 0 && pend < MAX_PEND) {
            fillCount = Math.min(fillCount + 1, 16);
            add(Generator.FILL[p.kit], 35 + fillCount * 4, 0, swing);
        } else fillCount = 0;
        first = false;
        step++;
        toNextStep += len;
    }

    private void book(Project.Pattern pt, int t, int s, double at, double room) {
        int v = pt.vel[t][s], ch = pt.chance[t][s];
        if (v == 0 || ch < 100 && random.nextInt(100) >= ch) return;
        int rolls = Math.max(1, pt.roll[t][s]);
        for (int r = 0; r < rolls; r++) {
            add(t, rolls == 1 ? v : (int) (v * (0.72 + 0.28 * r / (rolls - 1))), pt.note[t][s], at + room * r / rolls);
        }
    }

    private void add(int t, int vel, int note, double wait) {
        if (pend == MAX_PEND) return;
        pTrack[pend] = t;
        pVel[pend] = vel;
        pNote[pend] = note;
        pWait[pend++] = Math.max(0, wait);
    }

    private boolean nextPattern(Project p) {
        if (!songMode) {
            if (queued >= 0) { pattern = queued; queued = -1; }
            return true;
        }
        int[] c = p.chainAt(chainPos);
        if (c != null && ++chainRepeat < c[1]) { pattern = c[0]; return true; }
        chainRepeat = 0;
        int next = chainPos + 1;
        if (p.chainAt(next) == null) {
            if (!loopSong) return false;
            next = 0;
        }
        c = p.chainAt(next);
        chainPos = next;
        if (c != null) pattern = c[0];
        return true;
    }

    private void hit(int t, int vel, int note) {
        Project p = project;
        int ch = Kits.CLOSED_HAT[p.kit];
        if (t == ch) for (Voice v : voices[ch + 1]) release(v);
        release(voices[t][active[t]]);
        active[t] ^= 1;
        Voice v = voices[t][active[t]];
        float[] tr = p.track[t];
        v.data = kit[t];
        v.pos = 0;
        v.inc = Math.pow(2, (semitones(tr[Project.PITCH]) + note) / 12.0);
        v.env = 1;
        float d = tr[Project.DECAY];
        v.envMul = d > 0.98f ? 1 : (float) Math.exp(-1 / (decaySeconds(d) * SR));
        v.gain = (float) Math.pow(vel / 100.0, 1.5);
        v.fade = 1;
        v.fadeStep = 0;
        v.on = true;
        if (t == 0) duckEnv = 1;
    }

    private static void release(Voice v) { if (v.on) v.fadeStep = -1f / (SR * 0.004f); }

    static int semitones(float v) { return Math.round((v - 0.5f) * 24); }

    static double decaySeconds(float d) { return 0.012 * Math.pow(80, d); }

    /** Cutoff for a filter control where the middle is off, left is low-pass and right is high-pass. */
    static double cutoff(double v) {
        return v < 0.5 ? 90 * Math.pow(200, v / 0.5) : 25 * Math.pow(280, (v - 0.5) / 0.5);
    }

    static int filterMode(double v) { return v < 0.485 ? 0 : v > 0.515 ? 2 : -1; }

    static double echoSteps(float v) { return DELAY_NUM[Math.min(4, (int) (v * 5))]; }

    private float block(float[] out, int offset, int n) {
        Project p = project;
        float[] m = p.master;
        for (int i = 0; i < n; i++) {
            busL[i] = busR[i] = dly[i] = rev[i] = 0;
            duckEnv *= 0.99984f;
            duckSmooth += (duckEnv - duckSmooth) * 0.012f;
            duckGain[i] = 1 - m[Project.M_DUCK] * 0.92f * duckSmooth;
        }
        for (int t = 0; t < T; t++) track(p, t, n);
        // Echo out: everything feeds the echo while the direct sound drops away.
        boolean echoOut = (live & L_ECHO) != 0;
        if (echoOut || dry < 0.999f) {
            for (int i = 0; i < n; i++) {
                dry += ((echoOut ? 0 : 1) - dry) * 0.002f;
                dly[i] += (busL[i] + busR[i]) * 0.4f * (1 - dry);
                busL[i] *= dry;
                busR[i] *= dry;
            }
        }

        // Echo: ping-pong, with a read head that glides like tape when time or tempo changes.
        double want = Math.min(echoSteps(m[Project.M_TIME]) * SR * 15.0 / p.bpm, echoL.length - 4);
        if (echoTime < 0) echoTime = want;
        float fb = m[Project.M_FEEDBACK] * 0.88f;
        int size = echoL.length;
        for (int i = 0; i < n; i++) {
            echoTime += (want - echoTime) * 0.00012;
            double rp = echoPos - echoTime;
            if (rp < 0) rp += size;
            int a = (int) rp;
            float f = (float) (rp - a);
            int b = a + 1 == size ? 0 : a + 1;
            float l = echoL[a] + (echoL[b] - echoL[a]) * f, r = echoR[a] + (echoR[b] - echoR[a]) * f;
            echoLpL += (l - echoLpL) * 0.42f;
            echoLpR += (r - echoLpR) * 0.42f;
            echoL[echoPos] = dly[i] + echoLpR * fb + 1e-18f;
            echoR[echoPos] = echoLpL * (fb * 0.5f + 0.5f) + 1e-18f;
            if (++echoPos == size) echoPos = 0;
            float g = duckGain[i];
            busL[i] += l * g;
            busR[i] += r * g;
            rev[i] += (l + r) * 0.08f;
        }
        reverb.run(rev, busL, busR, duckGain, n, m[Project.M_SIZE]);

        // Master: drive, DJ filter, volume, limiter.
        filterPos += (m[Project.M_FILTER] - filterPos) * (1 - Math.pow(0.9985, n));
        int mode = filterMode(filterPos);
        if (mode >= 0) {
            if (mode != masterMode) { masterL.reset(); masterR.reset(); }
            masterL.set(cutoff(filterPos), 1.3);
            masterR.copyFrom(masterL);
        }
        masterMode = mode;
        float dr = m[Project.M_DRIVE], pre = 1 + dr * 5, post = (float) (1 / Math.pow(pre, 0.62));
        float target = m[Project.M_VOL] * m[Project.M_VOL] * 1.25f;
        float top = 0;
        for (int i = 0; i < n; i++) {
            float l = busL[i], r = busR[i];
            if (dr > 0.005f) {
                l += ((float) Math.tanh(l * pre) * post * 1.15f - l) * Math.min(1, dr * 4);
                r += ((float) Math.tanh(r * pre) * post * 1.15f - r) * Math.min(1, dr * 4);
            }
            if (mode >= 0) { l = masterL.run(l, mode); r = masterR.run(r, mode); }
            busL[i] = l;
            busR[i] = r;
        }
        perform(n, p);
        for (int i = 0; i < n; i++) {
            float l = busL[i], r = busR[i];
            masterGain += (target - masterGain) * 0.002f;
            l *= masterGain;
            r *= masterGain;
            float pk = Math.max(Math.abs(l), Math.abs(r));
            float need = pk > 0.9f ? 0.9f / pk : 1;
            limiter = need < limiter ? limiter + (need - limiter) * 0.35f : limiter + (1 - limiter) * 0.0002f;
            l = clip(l * limiter);
            r = clip(r * limiter);
            out[(offset + i) * 2] = l;
            out[(offset + i) * 2 + 1] = r;
            top = Math.max(top, Math.abs(l));
            if ((frames + i) % 12 == 0) {
                int s = scopePos;
                scope[s] = (l + r) * 0.5f;
                scopePos = s + 1 & 2047;
            }
        }
        return top;
    }

    /** Beat repeats, reverse, tape stop, crush and filter sweeps on the finished mix. */
    private void perform(int n, Project p) {
        int live = this.live, mask = tapeL.length - 1;
        int mode = live & (L_REPEAT4 | L_REPEAT8 | L_REPEAT16 | L_REPEAT32 | L_REVERSE | L_STOP);
        mode = Integer.highestOneBit(mode);
        if (mode != grabMode && mode != 0) { grabAt = tapePos; grabCount = 0; grabRead = 0; grabMode = mode; }
        double step = SR * 15.0 / p.bpm;
        int loop = (int) Math.min(mask / 2, grabMode == L_REPEAT4 || grabMode == L_REVERSE ? step * 4
                : grabMode == L_REPEAT8 ? step * 2 : grabMode == L_REPEAT16 ? step : step / 2);
        boolean sweeping = (live & (L_DIVE | L_RISE)) != 0;
        if (sweeping && sweep < 0.001f) { sweepHigh = (live & L_RISE) != 0; sweepL.reset(); sweepR.reset(); }
        sweep += ((sweeping ? 1 : 0) - sweep) * (1 - (float) Math.pow(sweeping ? 0.99997 : 0.9995, n));
        boolean filter = sweep > 0.001f;
        if (!sweeping && !filter) sweep = 0;
        if (filter) {
            sweepL.set(sweepHigh ? 30 * Math.pow(110, sweep) : 18000 * Math.pow(0.009, sweep), 1.8);
            sweepR.copyFrom(sweepL);
        }
        for (int i = 0; i < n; i++) {
            float l = busL[i], r = busR[i];
            tapeL[tapePos] = l;
            tapeR[tapePos] = r;
            tapePos = tapePos + 1 & mask;
            grabMix += ((mode != 0 ? 1 : 0) - grabMix) * 0.01f;
            if (grabMix > 0.0005f) {
                float gain = 1;
                double at;
                if (grabMode == L_STOP) {
                    double rate = Math.max(0, 1 - grabCount / (SR * 0.8));
                    grabRead += rate;
                    at = grabAt + grabRead;
                    gain = (float) Math.min(1, rate * 5);
                } else {
                    int k = grabCount % loop;
                    at = grabMode == L_REVERSE ? grabAt - 2 - k + tapeL.length : grabAt - loop + k + tapeL.length;
                    gain = Math.min(1, Math.min(k, loop - k) / 96f); // soften the seams
                }
                grabCount++;
                int a = (int) at;
                float f = (float) (at - a);
                float gl = tapeL[a & mask] + (tapeL[a + 1 & mask] - tapeL[a & mask]) * f;
                float gr = tapeR[a & mask] + (tapeR[a + 1 & mask] - tapeR[a & mask]) * f;
                l += (gl * gain - l) * grabMix;
                r += (gr * gain - r) * grabMix;
            } else if (mode == 0) grabMode = 0;
            if ((live & L_CRUSH) != 0) {
                if ((frames + i) % 7 == 0) { crushL = Math.round(l * 14) / 14f; crushR = Math.round(r * 14) / 14f; }
                l = crushL;
                r = crushR;
            }
            if (filter) {
                l = sweepL.run(l, sweepHigh ? 2 : 0);
                r = sweepR.run(r, sweepHigh ? 2 : 0);
            }
            busL[i] = l;
            busR[i] = r;
        }
    }

    /** Transparent up to 0.8, then rounds off so nothing passes 0.98. */
    private static float clip(float x) {
        float a = Math.abs(x);
        if (a <= 0.8f) return x;
        float y = 0.8f + 0.18f * (float) Math.tanh((a - 0.8f) / 0.18f);
        return x < 0 ? -y : y;
    }

    private void track(Project p, int t, int n) {
        float[] tr = p.track[t];
        boolean any = false;
        for (int i = 0; i < n; i++) mono[i] = 0;
        for (Voice v : voices[t]) {
            if (!v.on) continue;
            any = true;
            float[] d = v.data;
            for (int i = 0; i < n; i++) {
                int a = (int) v.pos;
                if (a + 1 >= d.length) { v.on = false; break; }
                float f = (float) (v.pos - a);
                mono[i] += (d[a] + (d[a + 1] - d[a]) * f) * v.env * v.gain * v.fade;
                v.pos += v.inc;
                v.env *= v.envMul;
                v.fade += v.fadeStep;
                if (v.fade <= 0) { v.on = false; break; }
            }
            if (v.env < 1e-4f) v.on = false;
        }
        int mode = filterMode(tr[Project.FILTER]);
        if (mode != toneMode[t]) { tone[t].reset(); toneMode[t] = mode; }
        boolean on = p.audible(t) && (stem < 0 || stem == t);
        float vol = on ? tr[Project.VOL] * tr[Project.VOL] : 0;
        double pan = tr[Project.PAN] * Math.PI / 2;
        float l = (float) (Math.cos(pan) * 1.414 * vol), r = (float) (Math.sin(pan) * 1.414 * vol);
        float sd = tr[Project.DELAY] * vol, sv = tr[Project.REVERB] * vol;
        if (!any && mode < 0) {
            gl[t] = l; gr[t] = r; gd[t] = sd; gv[t] = sv;
            return;
        }
        if (mode >= 0) {
            tone[t].set(cutoff(tr[Project.FILTER]), 1.4);
            for (int i = 0; i < n; i++) mono[i] = tone[t].run(mono[i], mode);
        }
        float dr = tr[Project.DRIVE];
        if (dr > 0.005f) {
            float pre = 1 + dr * dr * 24, post = (float) (1 / Math.pow(pre, 0.55));
            for (int i = 0; i < n; i++) mono[i] = (float) Math.tanh(mono[i] * pre) * post * 1.1f;
        }
        float k = 1f / n, top = 0;
        float dl = (l - gl[t]) * k, dR = (r - gr[t]) * k, dd = (sd - gd[t]) * k, dv = (sv - gv[t]) * k;
        for (int i = 0; i < n; i++) {
            float x = mono[i];
            gl[t] += dl; gr[t] += dR; gd[t] += dd; gv[t] += dv;
            float g = t == 0 ? 1 : duckGain[i];
            busL[i] += x * gl[t] * g;
            busR[i] += x * gr[t] * g;
            dly[i] += x * gd[t];
            rev[i] += x * gv[t];
            top = Math.max(top, Math.abs(x));
        }
        if (top * vol > peak[t]) peak[t] = top * vol;
    }

    /** Freeverb-style room: eight damped combs into four all-passes per side. */
    private static final class Reverb {
        private static final int[] COMB = {1215, 1293, 1390, 1476, 1548, 1623, 1695, 1760};
        private static final int[] PASS = {605, 480, 371, 245};
        private final float[][][] comb = new float[2][8][], pass = new float[2][4][];
        private final int[][] ci = new int[2][8], pi = new int[2][4];
        private final float[][] lp = new float[2][8];
        private final float[] pre = new float[1024];
        private int pp;
        private float hp;

        Reverb() {
            for (int c = 0; c < 2; c++) {
                for (int i = 0; i < 8; i++) comb[c][i] = new float[COMB[i] + c * 25];
                for (int i = 0; i < 4; i++) pass[c][i] = new float[PASS[i] + c * 25];
            }
        }

        void run(float[] in, float[] l, float[] r, float[] gain, int n, float size) {
            float fb = 0.70f + 0.275f * size;
            float wet = 0.075f * (1.35f - 0.75f * size);
            for (int i = 0; i < n; i++) {
                float x = pre[pp];
                pre[pp] = in[i];
                pp = pp + 1 & 1023;
                hp += (x - hp) * 0.025f; // keep lows out of the room
                x = x - hp + 1e-18f;
                for (int c = 0; c < 2; c++) {
                    float s = 0;
                    for (int j = 0; j < 8; j++) {
                        float[] b = comb[c][j];
                        int k = ci[c][j];
                        float y = b[k];
                        s += y;
                        lp[c][j] = y * 0.72f + lp[c][j] * 0.28f;
                        b[k] = x + lp[c][j] * fb;
                        ci[c][j] = k + 1 == b.length ? 0 : k + 1;
                    }
                    for (int j = 0; j < 4; j++) {
                        float[] b = pass[c][j];
                        int k = pi[c][j];
                        float y = b[k];
                        b[k] = s + y * 0.5f;
                        s = y - s;
                        pi[c][j] = k + 1 == b.length ? 0 : k + 1;
                    }
                    float o = s * wet * 4 * gain[i];
                    if (c == 0) l[i] += o; else r[i] += o;
                }
            }
        }
    }
}
