package app.monogrid;

import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Recordings the person made: a note, a clip, a performance, the microphone or a file. Pads and instruments call them by number.
 * An imported wavetable is kept the same way: a recording whose cycles stand one after another. Oscillators call it by its number.
 * Numbers start above every built-in drum and are never used twice, because songs store them. Files are the business of {@link Library}.
 */
final class Samples {
    static final int FIRST = 500, SLOTS = 4000, LAST = FIRST + SLOTS - 1, SR = Synth.SR;
    /** Longest recording in seconds. */
    static final int MOST = 60;
    /** Smaller copies for high notes, each at half the rate of the one before. */
    static final int MIPS = 4;

    /** Finds a recording that is not in memory yet. Returns null when it is gone. Called off the audio thread. */
    interface Source { Take read(int id); }

    /** Set once by the app. Tests and exports without files leave it alone. */
    static volatile Source source;

    /** A recording as it was made, with the person's settings. */
    static final class Take {
        String name = "Recording", uid = "";
        float[] l;
        /** Null for one channel. */
        float[] r;
        /** The piece to play, in frames. */
        int start, end;
        /** Goes round between these two while a key is held. */
        boolean loop;
        int loopFrom, loopTo;
        /** MIDI note it sounds at, with a fraction. */
        double root = 60;
        /** What it does in a beat: a {@link Drums} role. */
        int role = Drums.PERC;
        /** Slices of one recording share a number and silence each other. 0 for the rest. */
        int set;
        /** Cycles of an imported wavetable, {@link Wavetables#CYCLE} samples each. 0 for a real recording. */
        int wave;

        Take() {}

        Take(String name, float[] l, float[] r) { this.name = name; this.l = l; this.r = r; end = loopTo = l.length; }

        Take copy() {
            Take t = new Take(name, l, r);
            t.uid = uid; t.start = start; t.end = end; t.loop = loop; t.loopFrom = loopFrom; t.loopTo = loopTo; t.root = root; t.role = role; t.set = set; t.wave = wave;
            return t;
        }

        /** Brings sound that is louder than a file can hold down to full level. */
        void quieter() {
            float top = 0;
            for (float x : l) top = Math.max(top, Math.abs(x));
            if (r != null) for (float x : r) top = Math.max(top, Math.abs(x));
            if (top <= 1) return;
            for (int i = 0; i < l.length; i++) l[i] /= top;
            if (r != null) for (int i = 0; i < r.length; i++) r[i] /= top;
        }

        /** Same sound, piece, loop and pitch? */
        boolean same(Take o) {
            return start == o.start && end == o.end && loop == o.loop && loopFrom == o.loopFrom && loopTo == o.loopTo && root == o.root && java.util.Arrays.equals(l, o.l) && java.util.Arrays.equals(r, o.r);
        }

        /** Makes every number fit the sound, whatever a file said. */
        void check() {
            int n = l.length;
            wave = Project.range(wave, 0, Math.min(Wavetables.MOST, n / Wavetables.CYCLE));
            start = Project.range(start, 0, Math.max(0, n - 64));
            end = Project.range(end, Math.min(n, start + 64), n);
            loopTo = Project.range(loopTo, start + 32, end);
            loopFrom = Project.range(loopFrom, start, Math.max(start, loopTo - 32));
            if (!(root >= 0 && root <= 127)) root = 60;
            role = Project.range(role, 0, Drums.TONAL);
        }
    }

    /** What is known about a recording without having its sound in memory. */
    static final class Info {
        final String name;
        final int role, set, wave;
        Info(String name, int role, int set, int wave) { this.name = name; this.role = role; this.set = set; this.wave = wave; }
    }

    /** Ready to play over the keys. Never changes once made, so the audio thread may read it. */
    static final class Ready {
        final float[][] l = new float[MIPS][], r;
        final boolean loop;
        final int length, from, to;
        final double root;

        Ready(Take t) {
            root = t.root;
            length = t.end - t.start;
            from = t.loopFrom - t.start;
            to = t.loopTo - t.start;
            loop = t.loop && to - from >= 32;
            float[] a = loop ? round(t.l, t.start) : cut(t.l, t.start, t.end), b = t.r == null ? null : loop ? round(t.r, t.start) : cut(t.r, t.start, t.end);
            r = b == null ? null : new float[MIPS][];
            l[0] = a;
            if (b != null) r[0] = b;
            for (int k = 1; k < MIPS; k++) {
                l[k] = half(l[k - 1]);
                if (b != null) r[k] = half(r[k - 1]);
            }
        }

        /** Samples after the loop's end that repeat its beginning, so that reading across the end needs no special care. */
        private static final int AFTER = 64;

        /** The piece up to the loop's end, which blends into what comes before the loop's beginning, so that going round is not heard. */
        private float[] round(float[] whole, int start) {
            float[] x = java.util.Arrays.copyOf(java.util.Arrays.copyOfRange(whole, start, start + to), to + AFTER);
            for (int i = 0; i < AFTER; i++) x[to + i] = x[from + i % (to - from)];
            if (from > 480) for (int i = 0; i < 48; i++) x[i] *= i / 48f;
            int before = start + from, n = Math.min(Math.min(before, (to - from) / 2), SR / 8);
            for (int i = 0; i < n; i++) {
                float k = (i + 0.5f) / n;
                x[to - n + i] += (whole[before - n + i] - x[to - n + i]) * k * k * (3 - 2 * k);
            }
            return x;
        }
    }

    private static final AtomicReferenceArray<Ready> KEYS = new AtomicReferenceArray<>(SLOTS);
    private static final AtomicReferenceArray<float[]> PADS = new AtomicReferenceArray<>(SLOTS);
    private static final AtomicReferenceArray<Wavetables.Table> WAVES = new AtomicReferenceArray<>(SLOTS);
    private static final AtomicReferenceArray<Info> INFO = new AtomicReferenceArray<>(SLOTS);

    private Samples() {}

    static boolean is(int id) { return id >= FIRST && id <= LAST; }

    /** Recording for the keys, or null while it is not in memory. Safe on the audio thread. */
    static Ready keys(int id) { return is(id) ? KEYS.get(id - FIRST) : null; }

    /** Recording for a pad in one channel, or null while it is not in memory. Safe on the audio thread. */
    static float[] pad(int id) { return is(id) ? PADS.get(id - FIRST) : null; }

    /** An imported wavetable, or null while it is not in memory. Safe on the audio thread. */
    static Wavetables.Table wave(int id) { return is(id) ? WAVES.get(id - FIRST) : null; }

    /** Name and role, or null when there is no such recording. Safe on the audio thread. */
    static Info info(int id) { return is(id) ? INFO.get(id - FIRST) : null; }

    static void info(int id, Info i) { if (is(id)) INFO.set(id - FIRST, i); }

    /** Takes over a new or changed recording. Copies that were in memory are made again. */
    static void put(int id, Take t) {
        t.check();
        info(id, new Info(t.name, t.role, t.set, t.wave));
        if (PADS.get(id - FIRST) != null) PADS.set(id - FIRST, one(t));
        if (KEYS.get(id - FIRST) != null) KEYS.set(id - FIRST, new Ready(t));
        if (WAVES.get(id - FIRST) != null) WAVES.set(id - FIRST, t.wave > 0 ? Wavetables.build(t.l, t.wave) : null);
    }

    private static float[] one(Take t) {
        float[] a = cut(t.l, t.start, t.end);
        if (t.r == null) return a;
        float[] b = cut(t.r, t.start, t.end);
        for (int i = 0; i < a.length; i++) a[i] = (a[i] + b[i]) * 0.5f;
        return a;
    }

    /** Brings a recording into memory for pads or for the keys. Not on the audio thread. */
    static void need(int id, boolean keys) {
        if (!is(id) || (keys ? KEYS.get(id - FIRST) : PADS.get(id - FIRST)) != null) return;
        Source s = source;
        try {
            Take t = s == null ? null : s.read(id);
            if (t == null) return;
            info(id, new Info(t.name, t.role, t.set, t.wave));
            if (keys) KEYS.set(id - FIRST, new Ready(t)); else PADS.set(id - FIRST, one(t));
        } catch (OutOfMemoryError e) {
            // This one stays silent. The rest of the song goes on.
        }
    }

    /** Brings an imported wavetable into memory. Not on the audio thread. */
    static void needWave(int id) {
        if (!is(id) || WAVES.get(id - FIRST) != null) return;
        Source s = source;
        try {
            Take t = s == null ? null : s.read(id);
            if (t == null || t.wave == 0) return;
            info(id, new Info(t.name, t.role, t.set, t.wave));
            WAVES.set(id - FIRST, Wavetables.build(t.l, t.wave));
        } catch (OutOfMemoryError e) {
            // The oscillator plays a plain saw instead.
        }
    }

    /** Number of the wavetable an oscillator plays. */
    static int table(Project.Track t, int osc) { return Math.round(t.p[Params.OSC + osc * Params.OSC_SIZE + Params.O_TABLE]); }

    /** Number of the recording a synth track plays, or 0. */
    static int of(Project.Track t) { return Math.round(t.p[Params.REC + Params.R_SOUND]); }

    static boolean uses(Project p, int id) {
        for (Project.Track t : p.tracks) {
            if (!t.drums()) {
                if (of(t) == id) return true;
                for (int o = 0; o < Params.OSCS; o++) if (table(t, o) == id) return true;
                continue;
            }
            for (int d = 0; d < Params.PADS; d++) if (Math.round(t.p[Params.pad(d, Params.P_SOUND)]) == id) return true;
        }
        return false;
    }

    /** Makes ready everything a song plays: drums, recordings and waves. Not on the audio thread. */
    static void need(Project p) {
        for (Project.Track t : p.tracks) {
            if (t.drums()) for (int d = 0; d < Params.PADS; d++) Drums.need(Math.round(t.p[Params.pad(d, Params.P_SOUND)]));
            else {
                need(of(t), true);
                for (int o = 0; o < Params.OSCS; o++) needWave(table(t, o));
            }
        }
    }

    /** Frees the memory of recordings that a song does not play. */
    static void keep(Project p) {
        for (int i = 0; i < SLOTS; i++) {
            if (KEYS.get(i) == null && PADS.get(i) == null && WAVES.get(i) == null || uses(p, FIRST + i)) continue;
            KEYS.set(i, null);
            PADS.set(i, null);
            WAVES.set(i, null);
        }
    }

    /** Turns a synth track into an instrument that plays a recording over the keys. */
    static void instrument(Project.Track t, int id, String name) {
        float[] p = t.p.clone();
        System.arraycopy(Params.START, 0, p, 0, Params.PATCH_END);
        System.arraycopy(Params.START, Params.REC, p, Params.REC, Params.REC_SIZE);
        p[Params.OSC + Params.O_ON] = 0;
        p[Params.FILTER + Params.F_TYPE] = Params.FT_LOW24;
        p[Params.FILTER + Params.F_CUTOFF] = 1;
        p[Params.FILTER + Params.F_RESONANCE] = 0;
        p[Params.FILTER + Params.F_KEY] = 0;
        p[Params.ENV + Params.E_ATTACK] = 0;
        p[Params.ENV + Params.E_SUSTAIN] = 1;
        p[Params.ENV + Params.E_RELEASE] = 0.3f;
        p[Params.V_DRIFT] = 0;
        p[Params.REC + Params.R_SOUND] = id;
        // Four macros that suit any recording.
        p[Params.MACRO] = 1;
        t.mods = new Project.Mod[]{
            new Project.Mod(Project.Mod.MACRO1, Params.FILTER + Params.F_CUTOFF, 0.75f),
            new Project.Mod(Project.Mod.MACRO2, Params.FILTER + Params.F_RESONANCE, 0.7f),
            new Project.Mod(Project.Mod.MACRO3, Params.fx(Params.X_CHORUS, 5), 0.6f),
            new Project.Mod(Project.Mod.MACRO4, Params.fx(Params.X_REVERB, 5), 0.6f)};
        p[Params.FILTER + Params.F_CUTOFF] = 0.25f;
        p[Params.fx(Params.X_CHORUS, 0)] = p[Params.fx(Params.X_REVERB, 0)] = 1;
        p[Params.fx(Params.X_CHORUS, 5)] = p[Params.fx(Params.X_REVERB, 5)] = 0;
        t.macros = new String[]{"Brightness", "Edge", "Chorus", "Space"};
        t.order = new int[]{0, 1, 2, 3, 4, 5, 6, 7};
        t.p = p;
        t.patch = name;
    }

    // ---- working on sound ----

    /** A piece with a hair of fade at both ends, so that it never clicks. */
    static float[] cut(float[] x, int start, int end) {
        float[] y = java.util.Arrays.copyOfRange(x, start, end);
        int in = Math.min(start == 0 ? 8 : 48, y.length / 2), out = Math.min(192, y.length / 2);
        for (int i = 0; i < in; i++) y[i] *= i / (float) in;
        for (int i = 0; i < out; i++) y[y.length - 1 - i] *= i / (float) out;
        return y;
    }

    private static final int TAPS = 31;
    private static final float[] HALF = new float[TAPS];
    static {
        double sum = 0;
        for (int i = 0; i < TAPS; i++) {
            double x = i - TAPS / 2, w = 0.42 + 0.5 * Math.cos(2 * Math.PI * x / (TAPS + 1)) + 0.08 * Math.cos(4 * Math.PI * x / (TAPS + 1));
            HALF[i] = (float) ((x == 0 ? 0.46 : Math.sin(Math.PI * x * 0.46) / (Math.PI * x)) * w);
            sum += HALF[i];
        }
        for (int i = 0; i < TAPS; i++) HALF[i] /= sum;
    }

    /** Every second sample, with everything too high for that taken out first. */
    private static float[] half(float[] x) {
        float[] y = new float[(x.length + 1) / 2];
        for (int i = 0; i < y.length; i++) {
            float s = 0;
            for (int k = 0; k < TAPS; k++) {
                int j = 2 * i + k - TAPS / 2;
                if (j >= 0 && j < x.length) s += x[j] * HALF[k];
            }
            y[i] = s;
        }
        return y;
    }

    /** Changes the sample rate to ours. */
    static float[] resample(float[] x, double rate) {
        if (Math.abs(rate - SR) < 0.5) return x;
        double step = rate / SR, cut = Math.min(1, SR / rate) * 0.95;
        int n = (int) Math.min(MOST * (long) SR, (long) (x.length / step)), reach = (int) Math.ceil(16 / cut);
        float[] y = new float[n];
        // The filter is worked out once at 512 places between two samples.
        int places = 512, taps = reach * 2;
        float[][] table = new float[places + 1][taps];
        for (int p = 0; p <= places; p++) for (int k = 0; k < taps; k++) {
            double d = k - reach + 1 - p / (double) places, w = Math.cos(Math.PI * d / (2 * reach + 2));
            table[p][k] = (float) ((Math.abs(d) < 1e-9 ? cut : Math.sin(Math.PI * d * cut) / (Math.PI * d)) * w * w);
        }
        for (int i = 0; i < n; i++) {
            double at = i * step;
            int a = (int) at;
            double f = (at - a) * places;
            int p = (int) f;
            float g = (float) (f - p), s = 0;
            float[] t0 = table[p], t1 = table[Math.min(places, p + 1)];
            for (int k = 0; k < taps; k++) {
                int j = a + k - reach + 1;
                if (j >= 0 && j < x.length) s += x[j] * (t0[k] + (t1[k] - t0[k]) * g);
            }
            y[i] = s;
        }
        return y;
    }

    /** Brings the loudest moment close to full level. Returns false when there is nothing to hear. */
    static boolean loud(Take t) {
        float top = 0;
        for (float x : t.l) top = Math.max(top, Math.abs(x));
        if (t.r != null) for (float x : t.r) top = Math.max(top, Math.abs(x));
        if (!(top > 1e-4f) || Float.isInfinite(top)) return false;
        float g = 0.9f / top;
        for (int i = 0; i < t.l.length; i++) t.l[i] *= g;
        if (t.r != null) for (int i = 0; i < t.r.length; i++) t.r[i] *= g;
        return true;
    }

    /** Sets start and end so that silence around the sound is left out. */
    static void trim(Take t) {
        int n = t.l.length, a = 0, b = n;
        while (a < n && level(t, a) < 0.006f) a++;
        while (b > a && level(t, b - 1) < 0.0015f) b--;
        if (b - a < 64) return;
        t.start = Math.max(0, a - 48);
        t.end = Math.min(n, b + 480);
        t.loopFrom = t.start;
        t.loopTo = t.end;
    }

    private static float level(Take t, int i) { float x = Math.abs(t.l[i]); return t.r == null ? x : Math.max(x, Math.abs(t.r[i])); }

    static void reverse(Take t) {
        t.l = turned(t.l);
        if (t.r != null) t.r = turned(t.r);
        int n = t.l.length, s = t.start, f = t.loopFrom;
        t.start = n - t.end;
        t.end = n - s;
        t.loopFrom = n - t.loopTo;
        t.loopTo = n - f;
    }

    private static float[] turned(float[] x) {
        float[] y = new float[x.length];
        for (int i = 0; i < y.length; i++) y[i] = x[x.length - 1 - i];
        return y;
    }

    /** Loop for a held note: looks for the place that resembles the end the most, so that the wave carries on. */
    static void findLoop(Take t, int a, int b) {
        a = Math.max(t.start, a);
        b = Math.min(t.end, b);
        int w = 2048;
        t.loop = true;
        t.loopTo = b;
        t.loopFrom = a;
        if (b - a < 4 * w) return;
        double best = -1e9;
        for (int c = Math.max(a, w); c < a + (b - a) / 2; c++) {
            double xy = 0, xx = 1e-9, yy = 1e-9;
            for (int i = 1; i < w; i += 5) {
                double x = t.l[c - i], y = t.l[b - i];
                xy += x * y;
                xx += x * x;
                yy += y * y;
            }
            double s = xy / Math.sqrt(xx * yy);
            if (s > best + 1e-4) { best = s; t.loopFrom = c; }
        }
    }

    /** Pitch as a MIDI note with a fraction, or NaN when there is none to hear. */
    static double pitch(Take t) {
        int n = t.end - t.start, w = 2048, most = SR / 45;
        double[] found = new double[9];
        int k = 0;
        for (int i = 0; i < 9; i++) {
            int at = t.start + (int) ((n - w - most) * (i + 0.5) / 11);
            if (at < 0 || at + w + most >= t.l.length || n < w + most) continue;
            double f = period(t.l, at, w, most);
            if (f > 0) found[k++] = 69 + 12 * Math.log(SR / f / 440) / Math.log(2);
        }
        if (k < 3) return Double.NaN;
        java.util.Arrays.sort(found, 0, k);
        double mid = found[k / 2];
        int near = 0;
        for (int i = 0; i < k; i++) if (Math.abs(found[i] - mid) < 0.6) near++;
        return near * 2 > k ? mid : Double.NaN;
    }

    /** Length of one swing in samples, by comparing the wave with itself, or 0. */
    private static double period(float[] x, int at, int w, int most) {
        double[] d = new double[most + 1];
        double sum = 0;
        for (int lag = 1; lag <= most; lag++) {
            double s = 0;
            for (int i = 0; i < w; i += 2) { double e = x[at + i] - x[at + i + lag]; s += e * e; }
            sum += s;
            d[lag] = sum <= 1e-9 ? 1 : s * lag / sum;
        }
        for (int lag = 10; lag < most; lag++) {
            if (d[lag] > 0.15) continue;
            while (lag + 1 < most && d[lag + 1] < d[lag]) lag++;
            double a = d[lag - 1], b = d[lag], c = d[lag + 1], q = a - 2 * b + c;
            return lag + (q == 0 ? 0 : (a - c) / (2 * q));
        }
        return 0;
    }
}
