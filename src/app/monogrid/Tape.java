package app.monogrid;

/** Catches sound inside the app: a track or the whole mix while it plays, or a note or clip worked out without playing. */
final class Tape {
    /** Fills up while the engine runs. The audio thread writes, everyone else only reads what is before {@link #length}. */
    final float[] l, r;
    /** Track it listens to, or -1 for everything. */
    final int track;
    volatile int length;
    /** Loudest sample since the screen last looked. The screen lowers it. */
    volatile float level;

    Tape(int track, int frames) { this.track = track; l = new float[frames]; r = new float[frames]; }

    boolean full() { return length == l.length; }

    /** Audio thread: adds a block. */
    void take(float[] a, float[] b, int from, int n) {
        int at = length;
        n = Math.min(n, l.length - at);
        float top = level;
        for (int i = 0; i < n; i++) {
            float x = a[from + i], y = b[from + i];
            l[at + i] = x;
            r[at + i] = y;
            top = Math.max(top, Math.max(Math.abs(x), Math.abs(y)));
        }
        level = top;
        length = at + n;
    }

    /** What was caught so far, without silence around it. Null when there was nothing to hear. */
    Samples.Take take(String name) {
        int n = length;
        if (n < 64) return null;
        float[] a = java.util.Arrays.copyOf(l, n), b = java.util.Arrays.copyOf(r, n);
        boolean same = true;
        for (int i = 0; i < n && same; i++) same = Math.abs(a[i] - b[i]) < 1e-5f;
        Samples.Take t = new Samples.Take(name, a, same ? null : b);
        if (!Samples.loud(t)) return null;
        Samples.trim(t);
        return t;
    }

    /** The song reduced to one track, set to the middle and without the shared rooms, so that only its sound remains. */
    private static Engine alone(Project whole, int track) {
        Project p;
        try { p = Project.load(whole.save()); } catch (org.json.JSONException e) { throw new IllegalStateException(e); }
        Project.Track k = p.tracks[track];
        p.tracks = new Project.Track[]{k};
        p.curves = new Project.Curve[0];
        k.mute = k.solo = false;
        k.off = 0;
        System.arraycopy(Params.START, Params.PATCH_END, k.p, Params.PATCH_END, Params.PAD - Params.PATCH_END);
        return new Engine(p, 1);
    }

    /** One note of a synth track, held for some seconds, until it has rung out. */
    static Samples.Take note(Project whole, int track, int key, double seconds) {
        Engine e = alone(whole, track);
        float[] f = new float[Engine.BLOCK * 8];
        int hold = (int) (seconds * Samples.SR), n = f.length / 2;
        Tape t = new Tape(0, hold + 12 * Samples.SR);
        e.tape = t;
        e.press(0, key, 0.9f, 0);
        float quiet = 0;
        for (int at = 0; !t.full(); at += n) {
            if (at >= hold && at - n < hold) e.lift(0, key);
            t.level = 0;
            e.render(f, n);
            quiet = t.level < 3e-4f ? quiet + n : 0;
            if (at > hold && quiet > Samples.SR / 4) break;
        }
        Samples.Take s = t.take("Note " + Theory.KEYS[key % 12] + (key / 12 - 1));
        if (s == null) return null;
        s.root = key + whole.tuning[key % 12] / 100.0;
        // A sound that is still there when the key goes up can be held on the new instrument too.
        int end = Math.min(hold, s.end), w = Math.min(4800, hold / 4);
        if (loud(s, end - w, end) > 0.12f * loud(s, s.start, s.end)) Samples.findLoop(s, s.start + (end - s.start) / 3, end - 64);
        return s;
    }

    private static float loud(Samples.Take t, int from, int to) {
        double best = 0;
        for (int a = Math.max(0, from); a < to; a += 2400) {
            double s = 0;
            int z = Math.min(to, a + 2400);
            for (int i = a; i < z; i++) s += t.l[i] * t.l[i];
            best = Math.max(best, s / 2400);
        }
        return (float) Math.sqrt(best);
    }

    /** Seconds one round of a clip lasts. */
    static double seconds(Project p, Project.Clip c) { return c.steps / (double) Project.SPEEDS[c.speed] * 15 / p.bpm; }

    /** One round of a clip, as it sounds when it has been going for a while, so that it loops without a seam. */
    static Samples.Take clip(Project whole, int track, int scene) {
        Project.Clip c = whole.tracks[track].clips[scene];
        int frames = (int) Math.round(seconds(whole, c) * Samples.SR);
        if (frames > Samples.MOST * Samples.SR) return null;
        Engine e = alone(whole, track);
        e.launch(0, scene);
        e.start();
        // Before the second round there is nothing to keep. Blocks do not end where the round does, so the piece is cut out afterwards.
        Tape t = new Tape(0, frames * 2);
        e.tape = t;
        float[] f = new float[Engine.BLOCK * 8];
        while (!t.full()) e.render(f, f.length / 2);
        Samples.Take s = new Samples.Take("", java.util.Arrays.copyOfRange(t.l, frames, frames * 2), java.util.Arrays.copyOfRange(t.r, frames, frames * 2));
        if (!Samples.loud(s)) return null;
        s.loop = true;
        s.role = Drums.TONAL;
        return s;
    }
}
