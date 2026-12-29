package app.monogrid;

import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Everything that sounds because of fingers on the Play page: held notes, chords, the arpeggiator, phrases and note repeat.
 * Repeated notes are timed from the engine's clock while the music plays, and from the song's tempo when it does not.
 */
final class Hands {
    static final int NOTES = 0, FLOW = 1, PAD = 2;
    static final String[] ARPS = {"Off", "Up", "Down", "Up and down", "Random", "Chord"};
    static final int[] RATES = {48, 24, 16, 12};
    static final String[] RATE_NAMES = {"1/8", "1/16", "1/16 triplet", "1/32"};
    static final String[] RHYTHMS = {"Slow", "Steady", "Rolling", "Broken", "Rush"};
    private static final int[] FLOW_RATE = {96, 48, 24, 24, 12};
    /** Steps on which the broken rhythm plays. */
    private static final String BROKEN = "x..x..x.x..x.xx.";
    /** Walk through the notes of the chord, one entry per main note of a phrase. */
    private static final int[] WALK = {0, 1, 2, 1, 0, 2, 1, -1};
    static final int RUSH = -1;

    /** One finger, or what it left behind when notes are latched. */
    static final class Touch {
        int finger, kind, track;
        int[] keys = new int[0];
        boolean[] on = new boolean[0];
        int bassTrack = -1, bass = -1;
        /** Drums: pitch in semitones. */
        int bend;
        float vel = 0.8f;
        /** -1 to 1 from the place the finger went down, or 0 to 1 on the phrase pad. */
        float slide;
        float fx, fy;
        /** For the screen: which key, chord pad or variation. */
        int cell = -1, pad = -1, base, rich, row;
        float x0, y0;
        Project.Chord chord;
        boolean kept;
        int last = -1;
    }

    private static final class Ev {
        double at;
        int track, key, index = -1;
        float vel; // 0 ends the note
        Touch who;
    }

    private static final class Gen { boolean on; double at; int count; }

    final StudioView v;
    final List<Touch> touches = new ArrayList<>(), stay = new ArrayList<>();
    int arp, rate = 1, octaves = 1, rhythm = 1, range = 2, octave, strum;
    boolean hold;
    /** Ticks between repeated hits on the pads, {@link #RUSH}, or 0. */
    int repeat;
    /** Phrase notes for drawing: key, when, where up the pad. */
    final int[] trailKey = new int[48];
    final long[] trailAt = new long[48];
    final float[] trailY = new float[48];
    int trail;

    private final int[][] held = new int[Project.MAX_TRACKS][128];
    private final List<Ev> events = new ArrayList<>();
    private final Gen arpGen = new Gen(), flowGen = new Gen(), padGen = new Gen();
    private final Random random = new Random();
    private int[] pool = new int[0];
    private double rushFrom, last, free;
    private long freeAt, waitFrom;
    private boolean running, fromEngine, wasPlaying;
    private Project project;
    private int track = -1;
    private Project.Track bent;

    Hands(StudioView v) { this.v = v; }

    private final Runnable clock = new Runnable() { @Override public void run() { step(); } };

    boolean busy() { return running; }

    /** Nothing may keep sounding when the song, the track or the app went away. Called every frame and every step of the clock. */
    void check() {
        boolean playing = v.playing();
        if (project != v.project() || track != v.track || (running || !touches.isEmpty() || !stay.isEmpty()) && !v.seen()) {
            if (project != null) release();
            project = v.project();
            track = v.track;
        }
        if (wasPlaying && !playing) dropStay();
        wasPlaying = playing;
    }

    // ---- fingers ----

    Touch by(int finger) { for (Touch t : touches) if (t.finger == finger) return t; return null; }

    /** A new finger. Set its keys with {@link #play} or its place with {@link #glide}. */
    Touch down(int finger, int kind) {
        check();
        Touch old = by(finger);
        if (old != null) { touches.remove(old); silence(old); }
        if (touches.isEmpty()) dropStay();
        Touch t = new Touch();
        t.finger = finger;
        t.kind = kind;
        t.track = v.track;
        touches.add(t);
        return t;
    }

    /** Which notes a finger holds. Notes it already held keep sounding. */
    void play(Touch t, int[] keys, int bassTrack, int bass) {
        if (t.kind == NOTES && arp > 0) {
            quiet(t);
            t.keys = keys;
            t.on = new boolean[keys.length];
            pool();
        } else if (t.kind == PAD && repeat != 0) {
            t.keys = keys;
            t.on = new boolean[keys.length];
            begin(padGen);
        } else {
            int[] was = t.keys;
            boolean[] on = t.on;
            drop(t);
            t.keys = keys;
            t.on = new boolean[keys.length];
            int n = 0;
            for (int i = 0; i < keys.length; i++) {
                for (int k = 0; k < was.length; k++) if (was[k] == keys[i] && on[k]) { t.on[i] = true; on[k] = false; }
                if (t.on[i]) continue;
                double wait = t.kind == NOTES ? new int[]{0, 10, 28, 65}[strum] * n++ : 0;
                if (wait == 0) { t.on[i] = true; on(t.track, keys[i], t.vel, t.kind == PAD ? t.bend : up(t)); }
                else { wake(); Ev e = add(now() + wait * perMs(), t.track, keys[i], t.vel); e.who = t; e.index = i; }
            }
            // Old notes end after the new ones began, so gliding sounds join them.
            for (int k = 0; k < was.length; k++) if (on[k]) off(t.track, was[k]);
        }
        if (bass != t.bass || bassTrack != t.bassTrack) {
            int b = t.bass, bt = t.bassTrack;
            t.bass = bass;
            t.bassTrack = bassTrack;
            if (bass >= 0) on(bassTrack, bass, t.vel, 0);
            if (b >= 0) off(bt, b);
        }
        schedule();
    }

    /** The finger's place on the phrase pad, 0 to 1 both ways. */
    void glide(Touch t, float x, float y) {
        t.fx = Math.max(0, Math.min(1, x));
        t.fy = t.slide = Math.max(0, Math.min(1, y));
        express();
        if (!flowGen.on) begin(flowGen);
        schedule();
    }

    void slide(Touch t, float s) {
        s = Math.max(-1, Math.min(1, s));
        if (s == t.slide) return;
        t.slide = s;
        express();
    }

    void up(int finger, boolean cancelled) {
        Touch t = by(finger);
        if (t == null) return;
        touches.remove(t);
        if (hold && t.kind != PAD && !cancelled) { t.kept = true; stay.add(t); }
        else silence(t);
        settle();
    }

    private void settle() {
        pool();
        boolean flow = false, pads = false;
        for (Touch t : touches) { flow |= t.kind == FLOW; pads |= t.kind == PAD; }
        for (Touch t : stay) flow |= t.kind == FLOW;
        if (!flow && flowGen.on) { flowGen.on = false; endNow(); }
        if (!pads) padGen.on = false;
        express();
        schedule();
    }

    void dropStay() {
        if (stay.isEmpty()) return;
        for (Touch t : stay) silence(t);
        stay.clear();
        settle();
    }

    void setHold(boolean on) { hold = on; if (!on) dropStay(); }

    void setArp(int n) {
        if (n == arp) return;
        for (int k = 0; k < 2; k++) for (Touch t : k == 0 ? touches : stay) if (t.kind == NOTES) quiet(t);
        arp = 0;
        pool();
        arp = n;
        for (int k = 0; k < 2; k++) for (Touch t : k == 0 ? touches : stay) if (t.kind == NOTES) play(t, t.keys, t.bassTrack, t.bass);
    }

    /** A new speed for whatever repeats: find the next place on its grid. */
    void retime() {
        if (!running) return;
        double n = now();
        for (Gen g : new Gen[]{arpGen, flowGen, padGen}) if (g.on) g.at = after(g, n);
        schedule();
    }

    void setRepeat(int ticks) {
        if (ticks == repeat) return;
        repeat = ticks;
        padGen.on = false;
        boolean any = false;
        for (Touch t : touches) if (t.kind == PAD) { quiet(t); any = true; }
        if (ticks != 0 && any) begin(padGen);
        schedule();
    }

    /** Ends everything at once. */
    void release() {
        for (Touch t : touches) silence(t);
        for (Touch t : stay) silence(t);
        touches.clear();
        stay.clear();
        pool = new int[0];
        arpGen.on = flowGen.on = padGen.on = false;
        events.clear();
        for (int t = 0; t < held.length; t++) for (int k = 0; k < 128; k++) if (held[t][k] > 0) { held[t][k] = 1; off(t, k); }
        express();
        schedule();
    }

    private void quiet(Touch t) {
        drop(t);
        for (int i = 0; i < t.keys.length; i++) if (t.on[i]) { t.on[i] = false; off(t.track, t.keys[i]); }
    }

    private void silence(Touch t) {
        quiet(t);
        if (t.bass >= 0) off(t.bassTrack, t.bass);
        t.bass = -1;
    }

    /** Forgets strummed notes that have not sounded yet. */
    private void drop(Touch t) { for (int i = events.size() - 1; i >= 0; i--) if (events.get(i).who == t) events.remove(i); }

    // ---- notes ----

    private void on(int t, int key, float vel, float y) {
        if (key < 0 || key > 127) return;
        if (held[t][key]++ > 0) lift(t, key);
        v.press(t, key, Math.max(0.05f, Math.min(1, vel)), y);
    }

    private void off(int t, int key) {
        if (key < 0 || key > 127 || held[t][key] == 0) return;
        if (--held[t][key] == 0) lift(t, key);
    }

    private void lift(int t, int key) {
        if (t >= v.project().tracks.length) return; // the song was replaced meanwhile
        int snap = v.recorder.snap;
        if (snap > 0) v.recorder.snap = snap();
        v.lift(t, key);
        v.recorder.snap = snap;
    }

    /** Finest grid the notes being made need, so recording keeps triplets and thirty-seconds. */
    int snap() {
        int n = v.recorder.snap;
        if (n <= 0) return n;
        if (arpGen.on) n = Math.min(n, RATES[rate]);
        if (flowGen.on) n = Math.min(n, FLOW_RATE[rhythm]);
        if (padGen.on) n = Math.min(n, repeat == RUSH ? 6 : repeat);
        return n;
    }

    boolean sounding(int t, int key) { return t < held.length && key >= 0 && key < 128 && held[t][key] > 0; }

    int count() { int n = 0; for (int[] h : held) for (int k : h) if (k > 0) n++; return n; }

    private static float up(Touch t) { return Math.max(0, t.slide); }

    /** Sliding moves whatever is wired to the finger in the sound, or the sound's first macro. It returns when the finger lifts. */
    private void express() {
        Touch top = null;
        for (int k = 0; k < 2; k++) for (Touch t : k == 0 ? touches : stay) {
            if (t.kind != PAD && (top == null || Math.abs(t.slide) >= Math.abs(top.slide))) top = t;
        }
        if (top != null && top.kind == NOTES && top.slide == 0 && bent == null) return;
        if (top == null) {
            if (bent != null) bent.push = Float.NaN;
            bent = null;
            return;
        }
        if (top.track >= v.project().tracks.length) return;
        Project.Track k = v.project().tracks[top.track];
        if (k.drums()) return;
        boolean wired = false;
        for (Project.Mod m : k.mods) wired |= m.source == Project.Mod.SLIDE;
        if (wired) {
            for (int q = 0; q < 2; q++) for (Touch t : q == 0 ? touches : stay) {
                if (t.kind == FLOW && t.last >= 0) v.s.engine.move(t.track, t.last, up(t));
                for (int i = 0; i < t.keys.length; i++) if (t.on[i]) v.s.engine.move(t.track, t.keys[i], up(t));
            }
            return;
        }
        if (bent != null && bent != k) bent.push = Float.NaN;
        bent = k;
        float from = k.p[Params.MACRO];
        float x = top.kind == FLOW ? top.fy : top.slide > 0 ? from + (1 - from) * top.slide : from * (1 + top.slide);
        if (v.recorder.on && v.playing()) { // the movement belongs to the recording
            v.recorder.keep();
            v.setParam(top.track, Params.MACRO, x);
            k.p[Params.MACRO] = from;
        }
        k.push = x;
    }

    // ---- clock ----

    private double perMs() { return v.s.engine.tempo() * 4 * Project.TICKS / 60000.0; }

    /** Position in ticks: of the music about to leave the engine, or of a free clock. */
    private double now() {
        double x = v.playing() ? v.s.engine.tickAt(v.s.engine.framesRendered()) : -1;
        long t = SystemClock.uptimeMillis();
        if (x >= 0) { fromEngine = true; return last = x; }
        if (fromEngine) { fromEngine = false; free = last; } else free += (t - freeAt) * perMs();
        freeAt = t;
        return last = free;
    }

    private void wake() {
        if (running) return;
        running = true;
        fromEngine = false;
        free = last = 0;
        freeAt = SystemClock.uptimeMillis();
        now();
    }

    private Ev add(double at, int track, int key, float vel) {
        Ev e = new Ev();
        e.at = at; e.track = track; e.key = key; e.vel = vel;
        events.add(e);
        return e;
    }

    private int ticks(Gen g) { return g == arpGen ? RATES[rate] : g == flowGen ? FLOW_RATE[rhythm] : repeat == RUSH ? 24 : repeat; }

    /** First moment at or after a tick where something is due, with the song's swing. */
    private double after(Gen g, double from) {
        if (g == padGen && repeat == RUSH) { // sixteenths, then twice as fast, then twice as fast again
            double e = from - rushFrom;
            if (e <= 0) return rushFrom;
            return rushFrom + (e <= 192 ? Math.ceil(e / 24 - 1e-6) * 24 : e <= 288 ? Math.ceil(e / 12 - 1e-6) * 12 : Math.ceil(e / 6 - 1e-6) * 6);
        }
        int r = Math.max(1, ticks(g));
        double swing = v.project().master[Params.M_SWING] * 0.5 * Project.TICKS;
        for (long i = Math.max(0, (long) Math.floor(from / r) - 2); ; i++) {
            if (g == flowGen && rhythm == 3 && BROKEN.charAt((int) (i % 16)) != 'x') continue;
            double at = i * r;
            if (((i * r) / Project.TICKS & 1) == 1) at += swing;
            if (at >= from - 1e-6) return at;
        }
    }

    /** Starts repeating. A press just behind the beat still counts as on it; otherwise it waits for the next place. */
    private void begin(Gen g) {
        if (g.on) return;
        wake();
        g.on = true;
        g.count = 0;
        double n = now();
        if (g == padGen && repeat == RUSH) rushFrom = Math.max(0, Math.ceil(n / 24 - 0.3) * 24);
        g.at = after(g, Math.max(0, n - 0.3 * ticks(g)));
        if (g.at <= n + 0.3) step();
    }

    private void step() {
        check();
        if (!running) return;
        boolean was = fromEngine;
        double before = last;
        if (v.playing() && v.s.engine.tickAt(v.s.engine.framesRendered()) < 0) { // play was just pressed: the first sound is on its way
            long t = SystemClock.uptimeMillis();
            if (waitFrom == 0) waitFrom = t;
            if (t - waitFrom < 400) { v.s.main.removeCallbacks(clock); v.s.main.postDelayed(clock, 3); return; }
        } else waitFrom = 0;
        double n = now();
        if (fromEngine != was || n < before - 1 || n > before + Project.BAR) jump(n);
        for (int guard = 0; guard < 200; guard++) {
            Ev e = null;
            for (Ev x : events) if (x.at <= n + 0.3 && (e == null || x.at < e.at || x.at == e.at && x.vel == 0)) e = x;
            if (e == null) break;
            events.remove(e);
            if (e.vel == 0) off(e.track, e.key);
            else { e.who.on[e.index] = true; on(e.track, e.key, e.vel, up(e.who)); }
        }
        run(arpGen, n);
        run(flowGen, n);
        run(padGen, n);
        schedule();
    }

    private void run(Gen g, double n) {
        while (g.on && g.at <= n + 0.3) {
            double next = after(g, g.at + 0.5);
            if (next > n) fire(g, g.at, next - g.at); // after a hiccup only the latest one plays
            g.at = next;
        }
    }

    /** The clock moved to another place: end what sounds and find the grid again. */
    private void jump(double n) {
        endNow();
        for (Gen g : new Gen[]{arpGen, flowGen, padGen}) if (g.on) { if (g == padGen) rushFrom = Math.ceil(n / 24) * 24; g.at = after(g, n); }
        for (Ev e : events) e.at = n;
    }

    /** Ends repeated notes now instead of at their planned time. */
    private void endNow() {
        for (int i = events.size() - 1; i >= 0; i--) if (events.get(i).vel == 0) { Ev e = events.remove(i); off(e.track, e.key); }
    }

    private void schedule() {
        v.s.main.removeCallbacks(clock);
        double next = 1e18;
        for (Ev e : events) next = Math.min(next, e.at);
        for (Gen g : new Gen[]{arpGen, flowGen, padGen}) if (g.on) next = Math.min(next, g.at);
        if (next > 1e17) { running = false; return; }
        double ms = (next - now()) / perMs();
        v.s.main.postDelayed(clock, (long) Math.max(1, Math.min(v.playing() ? 25 : 60, Math.floor(ms))));
    }

    // ---- what repeats ----

    private void pool() {
        int n = 0;
        int[] a = new int[128];
        if (arp > 0) for (int k = 0; k < 2; k++) for (Touch t : k == 0 ? touches : stay) {
            if (t.kind != NOTES) continue;
            for (int key : t.keys) { boolean twice = false; for (int i = 0; i < n; i++) twice |= a[i] == key; if (!twice && n < 128) a[n++] = key; }
        }
        a = Arrays.copyOf(a, n);
        Arrays.sort(a);
        pool = a;
        if (n == 0) { if (arpGen.on) { arpGen.on = false; endNow(); } }
        else begin(arpGen);
    }

    private void fire(Gen g, double at, double len) {
        boolean beat = at % 96 < 1;
        if (g == arpGen) {
            Touch t = touches.isEmpty() ? stay.isEmpty() ? null : stay.get(0) : touches.get(touches.size() - 1);
            if (t == null || pool.length == 0) return;
            int n = pool.length * octaves, i = g.count++;
            float vel = t.vel + (beat ? 0.08f : -0.05f);
            if (arp == 5) {
                for (int key : pool) note(t.track, key + 12 * (i % octaves), vel, up(t), at, len * 0.7);
                return;
            }
            int k = arp == 1 ? i % n : arp == 2 ? n - 1 - i % n : 0;
            if (arp == 3 && n > 1) { k = i % (2 * n - 2); if (k >= n) k = 2 * n - 2 - k; }
            if (arp == 4 && n > 1) { do k = random.nextInt(n); while (pool[k % pool.length] + 12 * (k / pool.length) == lastRandom); }
            int key = pool[k % pool.length] + 12 * (k / pool.length);
            lastRandom = key;
            note(t.track, key, vel, up(t), at, len * 0.8);
        } else if (g == flowGen) {
            int voice = 0;
            g.count++;
            for (int k = 0; k < 2; k++) for (Touch t : k == 0 ? touches : stay) if (t.kind == FLOW) phrase(t, voice++, at, len);
        } else for (Touch t : touches) {
            if (t.kind != PAD || t.keys.length == 0) continue;
            double e = at - rushFrom;
            float vel = repeat == RUSH ? t.vel * (0.5f + 0.5f * (float) Math.min(1, e / 384)) : t.vel * (beat ? 1 : 0.88f);
            note(t.track, t.keys[0], vel, t.bend, at, len * 0.5);
        }
    }

    private int lastRandom = -1;

    private void note(int t, int key, float vel, float y, double at, double len) {
        while (key > 127) key -= 12;
        on(t, key, vel, y);
        add(at + len, t, key, 0);
    }

    /** Lowest note of the phrase pad. */
    int low() { return Project.range(60 + 12 * (octave + home(v.track())) - 6 * range, 12, 108 - 12 * range); }

    /** Octaves away from the middle where a track is usually played. */
    static int home(Project.Track t) { return t.role == Project.BASS ? -2 : 0; }

    /** One note of a phrase. Main notes come from the chord, the ones between lead from one to the next. */
    private void phrase(Touch t, int voice, double at, double len) {
        Project p = v.project();
        Project.Chord c = chord(at), c2 = chord(at + len);
        int slot = (int) Math.round(at / FLOW_RATE[rhythm]);
        boolean main = rhythm == 0 || (rhythm == 3 ? at % 96 < 60 : slot % 2 == 0);
        int turn = rhythm == 0 ? slot : slot / 2;
        float want = low() + t.fx * 12 * range;
        int key;
        if (main || t.last < 0) key = tone(c, want, walk(turn, voice));
        else {
            int next = tone(c2, want, walk(turn + 1, voice)), way = next > t.last ? 1 : next < t.last ? -1 : t.last > want ? -1 : 1;
            key = t.last + way;
            for (int i = 0; i < 12 && !Maker.sits(key, c, p.key, p.scale); i++) key += way;
        }
        key = Project.range(key, 0, 127);
        t.last = key;
        note(t.track, key, 0.62f + (at % 96 < 1 ? 0.2f : main ? 0.1f : 0), up(t), at, len * (rhythm == 0 ? 0.95 : 0.8));
        trailKey[trail] = key;
        trailAt[trail] = SystemClock.uptimeMillis();
        trailY[trail] = t.fy;
        trail = (trail + 1) % trailKey.length;
    }

    private static int walk(int i, int voice) { int w = WALK[Theory.mod(i, WALK.length)]; return voice % 2 == 0 ? w : 1 - w; }

    /** Chord note closest to a place, then some chord notes up or down from there. */
    private static int tone(Project.Chord c, float want, int by) {
        int best = Math.round(want);
        for (int d = 0; d < 12; d++) {
            if (Theory.in(c, best - d)) { best -= d; break; }
            if (Theory.in(c, best + d)) { best += d; break; }
        }
        int way = by > 0 ? 1 : -1;
        for (int i = Math.abs(by); i > 0; i--) do best += way; while (!Theory.in(c, best));
        return best;
    }

    // ---- which chord is it ----

    /** Scene that is heard, or the selected one. */
    int scene() {
        if (!v.playing()) return v.scene;
        int sc = v.s.engine.sceneOf(v.track);
        for (int t = 0; sc < 0 && t < v.project().tracks.length; t++) sc = v.s.engine.sceneOf(t);
        return sc < 0 ? v.scene : sc;
    }

    /** Step inside the chords of the scene at a tick. */
    int chordStep(double tick) {
        if (!v.playing()) return running ? (int) (tick / Project.TICKS + 0.01) : 0;
        if (tick < 0) return 0;
        tick += 0.3;
        Project p = v.project();
        int sc = scene(), total = Math.max(1, Theory.total(p.scenes[sc].chords));
        for (int t = 0; t < p.tracks.length; t++) {
            if (v.s.engine.sceneOf(t) != sc || p.tracks[t].clips[sc] == null) continue;
            if (v.s.engine.song) {
                Project.Block b = p.tracks[t].at((int) (tick / Project.BAR));
                if (b != null && b.scene == sc) return (int) ((tick - (b.bar - b.shift) * (double) Project.BAR) / Project.TICKS);
                continue;
            }
            Project.Clip c = p.tracks[t].clips[sc];
            float speed = Project.SPEEDS[c.speed], steps = c.steps / speed;
            double at = v.s.engine.clipTick(t, tick);
            if (at >= 0 && steps % total == 0) return (int) (at / speed / Project.TICKS);
        }
        return (int) (tick / Project.TICKS);
    }

    Project.Chord chord(double tick) { return Theory.at(Maker.chords(v.project(), scene()), chordStep(tick)); }

    /** The chord heard now, for the screen. */
    Project.Chord chord() { return chord(place()); }

    double place() { return v.playing() ? v.tick() : running ? last : 0; }
}

/** The page for playing: keys, chords, phrases, drum pads and effects. */
final class PlayScreen extends Screen {
    static final int KEYS = 0, CHORDS = 1, FLOW = 2, PADS = 3, EFFECTS = 4, LEVELS = 5, MUTES = 6, ERASE = 7;
    static final String[] MODES = {"Keys", "Chords", "Flow", "Pads", "Effects", "Levels", "Mute", "Erase"};
    static final int MODE = 2, KEEP = 5, KEY = 10, LAYOUT = 11, OCTAVE = 12, EVEN = 13, ARP = 14, RATE = 15, SPAN = 16,
            HOLD = 17, CHORD = 20, RICH = 21, STRUM = 22, BASS = 23, VOICING = 24, STRIP = 25, WRITE = 26, USE = 27, CANCEL = 28, PHRASE = 30, RHYTHM = 31,
            RANGE = 32, PAD = 40, REPEAT = 41, LATCH = 42, FULL = 43, SPREAD = 44, LEVEL = 45, SOUND = 46, SILENCE = 47, WIPE = 48, RATES = 38, FINER = 39, FX = 50, XY = 51, FX_LATCH = 52, FX_OFF = 53;

    static final int ROWS = 0, FOURTHS = 1, ALL = 2, PIANO = 3;
    private static final String[] LAYOUTS = {"In key", "In key, fourths", "All notes", "Piano"};
    private static final String[] LAYOUT_ABOUT = {"Only notes that fit, one octave in a row", "Only notes that fit, rows overlap for chords with one hand",
        "All twelve notes, rows a fourth apart", "An ordinary keyboard"};
    static final String[] RICHES = {"Darker", "Open", "Plain", "Seventh", "Ninth", "Brighter"};
    private static final String[] STRUMS = {"Off", "Tight", "Gentle", "Slow"};
    private static final String[] VOICINGS = {"Smooth", "Root lowest", "First inversion", "Second inversion", "Wide"};
    private static final String[] VOICING_ABOUT = {"Each chord stays close to the one before", "The chord's own note at the bottom", "The third at the bottom", "The fifth at the bottom",
        "Spread over two octaves"};
    private static final String[] BRIGHT = {"Home", "Tender", "Dreamy", "Open", "Wants home", "Wistful", "Tense"},
            DARK = {"Home", "Tense", "Bright", "Sad", "Restless", "Hopeful", "Lifting"};
    static final int[] REPEATS = {48, 24, 16, 12, 6, Hands.RUSH};
    private static final String[] REPEAT_NAMES = {"1/8", "1/16", "Triplet", "1/32", "1/64", "Rush"};
    private static final String[][] FX_AXES = {null, null, null, null, null, null, null, {"Place", "Width"}, {"How far", "Resonance"}, {"How far", "Resonance"},
        {"Repeats", "Brightness"}, {"Amount", "Size"}, {"Speed", "Length"}, {"Speed", "Resonance"}, {"Grain", "Roughness"}, {"Speed", "Pitch"}};

    Hands hands;
    /** Drawn as a part of the track page: only the kinds of playing and the keys. */
    boolean little;
    /** Pads and nothing else, next to the steps. */
    boolean bare;
    /** Rows that stay away until they are asked for: speeds to repeat at, and the finer settings of the keys. */
    private boolean rates, more;
    private int seenTrack = -1;
    private Project seenSong;
    int mode = -1, layout, voicing, rich = 2, lastFx = Punch.DOWN;
    boolean even, bass, latchPads, latchFx, full, tuned;
    int latched;

    /** Chords being written into the scene, or null. */
    List<Project.Chord> writing;

    // Keys on the screen, as drawn last.
    private final float[][] cells = new float[160][4];
    private final int[] cellKey = new int[160];
    private int cellCount, blackFrom;
    private final float[][] pads = new float[8][4];
    private final Project.Chord[] chords = new Project.Chord[8];
    private final String[] moods = new String[8];
    private int chordKey = -1, chordScale = -1;
    private int[] lastVoice;
    private float fl, ft, fr, fb;           // phrase pad
    private float xl, xt, xr, xb;           // effect pad
    private final int[] fxFinger = new int[12], rateFinger = new int[12];
    private final float[] fxX = new float[12], fxY = new float[12];
    private final float[] rowWidth = new float[4];

    private void ready() {
        if (hands != null) return;
        hands = new Hands(v);
        mode = pref("mode", KEYS, 4);
        layout = pref("layout", ROWS, 3);
        voicing = pref("voicing", 0, 4);
        rates = pref("rates", 0, 1) == 1;
        more = pref("more", 0, 1) == 1;
        even = pref("even", 0, 1) == 1;
        bass = pref("bass", 0, 1) == 1;
        full = pref("full", 0, 1) == 1;
        tuned = pref("tuned", 0, 1) == 1;
        hands.arp = pref("arp", 0, 5);
        hands.rate = pref("rate", 1, 3);
        hands.octaves = pref("octaves", 1, 4);
        hands.rhythm = pref("rhythm", 1, 4);
        hands.range = Math.max(1, pref("range", 2, 4));
        hands.strum = pref("strum", 0, 3);
        hands.octaves = Math.max(1, hands.octaves);
        Arrays.fill(fxFinger, -1);
        Arrays.fill(rateFinger, -1);
        match();
    }

    private int pref(String name, int start, int top) { return Project.range(v.s.prefs.getInt("play." + name, start), 0, top); }

    private void keep(String name, int x) { v.s.prefs.edit().putInt("play." + name, x).apply(); }

    @Override void shown() { ready(); match(); }

    @Override void hidden() {
        if (hands == null) return;
        letGo();
        latched = 0;
        effects();
        writing = null;
    }

    private void letGo() {
        hands.release();
        if (!latchPads) hands.repeat = 0;
        Arrays.fill(fxFinger, -1);
        Arrays.fill(rateFinger, -1);
        effects();
    }

    /** The page follows the chosen track: pads for drums, keys for the rest. */
    private void match() {
        boolean drums = v.track().drums();
        if (seenTrack != v.track || seenSong != v.project()) { // every kind of track remembers how it was played
            seenTrack = v.track;
            seenSong = v.project();
            int role = v.track().role;
            if (mode != EFFECTS && !drums) change(pref("mode" + role, role == Project.CHORDS || role == Project.TEXTURE ? CHORDS : KEYS, 2));
        }
        if (drums && mode < PADS) change(PADS);
        else if (!drums && drumMode(mode)) change(pref("mode" + v.track().role, KEYS, 2));
    }

    /** Ways to play that only drums have. */
    static boolean drumMode(int m) { return m == PADS || m >= LEVELS; }

    private void change(int m) {
        if (m == mode) return;
        letGo();
        wiping = 0;
        mode = m;
        writing = null;
        keep("mode", m >= LEVELS ? PADS : m);
    }

    /** Chooses a mode, and a track that suits it when the current one does not. */
    void setMode(int m) {
        if (m == mode) return;
        change(m);
        int had = v.track().role;
        if (m < PADS && had != Project.DRUMS) keep("mode" + had, m);
        if (m == EFFECTS || drumMode(m) && had == Project.DRUMS || (m == KEYS || m == FLOW) && had != Project.DRUMS) return;
        if (m == CHORDS && (had == Project.CHORDS || had == Project.ARP || had == Project.TEXTURE)) return; // leads and basses often play one note at a time
        int[] order = drumMode(m) ? new int[]{Project.DRUMS} : m == CHORDS ? new int[]{Project.CHORDS, Project.TEXTURE, Project.ARP, Project.MELODY, Project.BASS}
                : new int[]{Project.MELODY, Project.ARP, Project.CHORDS, Project.TEXTURE, Project.BASS};
        Project p = v.project();
        for (int role : order) for (int t = 0; t < p.tracks.length; t++) if (p.tracks[t].role == role) { if (m < PADS) keep("mode" + role, m); v.select(t, -1); hands.check(); return; }
        if (p.tracks.length >= Project.MAX_TRACKS) { change(drumMode(m) ? KEYS : PADS); v.say("This song has no track for that"); return; }
        v.s.snapshot();
        Project.Track t = p.addTrack(order[0]);
        if (t.drums()) { Drums.load(t, 0); v.s.prepare(p); } else Patches.load(t, Patches.forRole(order[0])[0]);
        v.select(p.tracks.length - 1, -1);
        v.s.touched();
        v.sayUndo(t.drums() ? "Added a drum track" : "Added a track to play");
    }

    // ---- drawing ----

    @Override void draw(Ui u, float l, float t, float r, float b) {
        ready();
        match();
        if (bare && mode != PADS && v.track().drums()) change(PADS);
        hands.check();
        float m = Ui.MARGIN;
        boolean wide = r - l > (b - t) * 1.25f && r - l > 560;
        l += m;
        r -= m;
        if (bare) { // only the pads, to choose a drum
            surface(u, l - 4, t + 4, r + 4, b - 8, r, wide);
            return;
        }
        if (little) {
            l -= 4;
            r += 4;
            modes(u, l, t + 4, r);
            b -= 8;
            surface(u, l, t + 40, r, b, r, wide);
            return;
        }
        boolean kept = !v.recorder.on && mode != EFFECTS && v.recorder.hasLast(v.track);
        float end = r;
        if (wide) {
            float z = Math.min(r, l + (mode == KEYS ? 306 : 340));
            modes(u, l, t + 4, z);
            if (kept) { end -= u.chipWidth("Keep that", "loop"); u.chip(KEEP, 0, end, t + 4, "Keep that", "loop", true); end -= 10; }
            extras(u, z + 12, t + 4, end);
            t += 46;
            b -= 8;
        } else {
            boolean below = mode == PADS && !v.low(); // the keys must not move when the offer to keep something appears
            float z = r;
            if (kept && !below) {
                boolean words = !v.track().drums();
                z -= words ? u.chipWidth("Keep that", "loop") + 10 : 44;
                if (words) u.chip(KEEP, 0, z + 10, t + 5, "Keep that", "loop", true); else u.iconButton(KEEP, 0, r - 18, t + 21, "loop", true, true);
            }
            modes(u, l, t + 4, z);
            t += 44;
            boolean row = !v.low() && (mode == PADS || v.tips());
            b -= row ? 42 : 8;
            if (row) {
                if (kept && below) { end -= u.chipWidth("Keep that", "loop"); u.chip(KEEP, 0, end, b + 6, "Keep that", "loop", true); end -= 10; }
                float x = extras(u, l, b + 6, end);
                if (v.tips()) u.text(hint(kept && below || x > l), x, b + 22, Ui.NOTE, u.k.faint, Ui.LEFT, end - x);
            }
        }
        surface(u, l, t, r, b, r, wide);
    }

    /** What the pads can do besides: repeat while held, and always hit at full level. Returns the x behind them. */
    private float extras(Ui u, float x, float t, float r) {
        if (mode != PADS) return x;
        if (x + u.chipWidth("Repeat", "loop") > r) return x;
        x = u.chip(RATES, 0, x, t, "Repeat", "loop", rates || hands.repeat > 0);
        if (x + u.chipWidth("Full level", null) <= r) x = u.chip(FULL, 0, x, t, "Full level", null, full);
        return x + 4;
    }

    /** The ways to play that suit this track. */
    private void modes(Ui u, float l, float t, float r) {
        int[] all = v.track().drums() ? new int[]{PADS, LEVELS, MUTES, ERASE, EFFECTS} : new int[]{KEYS, CHORDS, FLOW, EFFECTS};
        float w = (r - l + 2) / all.length;
        u.spot("modes", l - 4, t - 4, r + 4, t + 38);
        for (int i = 0; i < all.length; i++) {
            float x = l + i * w, z = x + w - 2;
            boolean on = all[i] == mode;
            u.piece(x, t, z, t + 34, i == 0 || on ? 17 : 6, i == all.length - 1 || on ? 17 : 6, on ? u.k.second : u.hot(MODE, all[i], 0) ? u.k.highest : u.k.container);
            u.text(MODES[all[i]], (x + z) / 2, t + 17, Ui.SMALL, on ? u.k.onSecond : u.k.soft, Ui.CENTRE, w - 6);
            u.hit(MODE, all[i], 0, x, t - 4, z + 2, t + 38);
        }
    }

    private void surface(Ui u, float l, float t, float r, float b, float end, boolean wide) {
        switch (mode) {
            case KEYS: drawKeys(u, l, t, r, b, end, wide); break;
            case CHORDS: drawChords(u, l, t, r, b, end, wide); break;
            case FLOW: drawFlow(u, l, t, r, b, end, wide); break;
            case PADS: case MUTES: case ERASE: drawPads(u, l, t, r, b); break;
            case LEVELS: drawLevels(u, l, t, r, b); break;
            default: drawEffects(u, l, t, r, b, wide);
        }
        if (hands.busy() || !hands.touches.isEmpty()) v.postInvalidateOnAnimation();
    }

    private String hint(boolean brief) {
        switch (mode) {
            case KEYS: return brief || v.playing() ? "Lit keys fit " + Theory.name(hands.chord()) : "Slide a held key up or down to shape its tone";
            case CHORDS: return writing != null ? "Play 2 to 8 chords in order" : brief ? "Slide up for more" : "Slide a held chord up for more, down for darker";
            case FLOW: return brief ? "Every note fits" : "Every note fits the chords, wherever you touch";
            case PADS: return brief ? "Lower is louder" : "Lower on a pad is louder. Hold a speed to repeat";
            case LEVELS: return brief ? "One drum, eight ways" : "One drum on all pads, from quiet to loud or low to high";
            case MUTES: return brief ? "Tap to silence" : "Tap a pad to silence it. Tap again to bring it back";
            case ERASE: return brief ? "Hold to erase" : "Hold a pad while the music plays: its hits are erased";
            default: return latchFx ? "Tap an effect on or off" : "Hold an effect, slide to steer it";
        }
    }

    /** A row of chips that scrolls sideways when it does not fit. */
    private float beginRow(Ui u, int row, float l, float t, float r) {
        return l - u.scroll("play row " + row, l, t - 6, r, t + 38, rowWidth[row], 44, -1).x;
    }

    private void endRow(Ui u, int row, float l, float x) {
        u.endScroll();
        rowWidth[row] = x - 8 - l + u.scroll("play row " + row).x;
    }

    /** Chip that opens a list. */
    private float drop(Ui u, int id, float x, float t, String label, boolean on) {
        float w = u.width(label, Ui.SMALL) + 38;
        boolean down = u.hot(id, 0, 0);
        if (on || down) u.round(x, t, x + w, t + 32, 8, on ? u.k.second : u.k.high);
        if (!on) u.outline(x, t, x + w, t + 32, 8, u.k.line, 1);
        int ink = on ? u.k.onSecond : u.k.soft;
        u.text(label, x + 12, t + 16, Ui.SMALL, ink, Ui.LEFT);
        u.icon("down", x + w - 15, t + 16, 14, ink);
        u.hit(id, 0, 0, x - 2, t - 6, x + w + 2, t + 38);
        return x + w + 8;
    }

    private float stepper(Ui u, int id, float x, float t, String label) {
        float w = u.width("Octave 8", Ui.SMALL) + 72;
        u.outline(x, t, x + w, t + 32, 8, u.k.line, 1);
        for (int a = -1; a < 2; a += 2) {
            float c = a < 0 ? x + 17 : x + w - 17;
            if (u.hot(id, a, 0)) u.round(c - 15, t + 2, c + 15, t + 30, 7, u.k.high);
            u.icon(a < 0 ? "minus" : "plus", c, t + 16, 16, u.k.soft);
            u.hit(id, a, 0, a < 0 ? x - 2 : x + w / 2, t - 6, a < 0 ? x + w / 2 : x + w + 2, t + 38);
        }
        u.text(label, x + w / 2, t + 16, Ui.SMALL, u.k.soft, Ui.CENTRE);
        return x + w + 8;
    }

    /** Connected choices that act the moment they are touched, each as wide as its word needs. */
    private void choices(Ui u, int id, float l, float t, float r, String[] names, int on) {
        float sum = 0;
        for (String s : names) sum += u.width(s, Ui.SMALL);
        float room = (r - l - 2 * (names.length - 1) - sum) / names.length, x = l;
        for (int i = 0; i < names.length; i++) {
            float w = u.width(names[i], Ui.SMALL) + room;
            boolean now = i == on;
            u.piece(x, t, x + w, t + 32, i == 0 || now ? 16 : 6, i == names.length - 1 || now ? 16 : 6, now ? u.k.second : u.hot(id, i, 0) ? u.k.highest : u.k.container);
            u.text(names[i], x + w / 2, t + 16, Ui.SMALL, now ? u.k.onSecond : u.k.soft, Ui.CENTRE, w - 2);
            u.dragArea(id, i, 0, x, t - 4, x + w + 2, t + 36);
            x += w + 2;
        }
    }

    private float arpChips(Ui u, float x, float t) {
        x = drop(u, ARP, x, t, hands.arp == 0 ? "Arpeggio off" : "Arpeggio " + Hands.ARPS[hands.arp].toLowerCase(java.util.Locale.US), hands.arp > 0);
        x = u.chip(HOLD, 0, x, t, "Hold", null, hands.hold);
        if (hands.arp > 0) {
            x = drop(u, RATE, x, t, Hands.RATE_NAMES[hands.rate], false);
            x = drop(u, SPAN, x, t, hands.octaves == 1 ? "1 octave" : hands.octaves + " octaves", false);
        }
        return x;
    }

    // ---- keys ----

    private int shape() { return layout < ALL && v.project().scale == 0 ? ALL : layout; }

    private void cell(float l, float t, float r, float b, int key) {
        if (cellCount >= cells.length || key < 0 || key > 127) return;
        float[] c = cells[cellCount];
        c[0] = l; c[1] = t; c[2] = r; c[3] = b;
        cellKey[cellCount++] = key;
    }

    /** Lowest octave on the keys, as musicians count it: middle C starts octave 4. */
    private int lowest(int shown) { return Project.range(4 + hands.octave + Hands.home(v.track()) - (shown + 1) / 3, 0, 8); }

    private int bottom;

    private void layKeys(float l, float t, float r, float b) {
        Project p = v.project();
        int[] scale = Theory.SCALES[p.scale];
        float w = r - l, h = b - t, g = 3;
        cellCount = 0;
        blackFrom = 1000;
        int s = shape();
        if (s == ROWS) {
            int n = scale.length, k = Math.max(1, (int) (w / (n * 44))), rows = Project.range(Math.round(h / 64), 1, 4);
            // Wide rows hold two octaves. Where there is height for many of them they overlap, so the keys stay within reach.
            int up = rows * k <= 5 ? k : 1;
            while (up * (rows - 1) + k > 5 && rows > 1) rows--;
            bottom = lowest(up * (rows - 1) + k);
            float cw = (w + g) / (n * k), ch = (h + g) / rows;
            for (int y = 0; y < rows; y++) for (int x = 0; x < n * k; x++) {
                float a = l + x * cw, q = b - (y + 1) * ch + g;
                cell(a, q, a + cw - g, q + ch - g, Theory.degreeNote(x + y * n * up, p.key, p.scale, bottom));
            }
        } else if (s != PIANO) {
            boolean all = s == ALL;
            int cols = Project.range((int) (w / (all ? 40 : 44)), all ? 6 : 7, all ? 16 : 14), rows = Project.range(Math.round(h / 50), 2, 7);
            int span = all ? (cols + rows * 5) / 12 : (cols + rows * 3) / scale.length;
            bottom = lowest(span);
            float cw = (w + g) / cols, ch = (h + g) / rows;
            for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
                float a = l + x * cw, q = b - (y + 1) * ch + g;
                cell(a, q, a + cw - g, q + ch - g, all ? 12 * (bottom + 1) + p.key + x + y * 5 : Theory.degreeNote(x + y * 3, p.key, p.scale, bottom));
            }
        } else {
            int boards = h > 230 ? 2 : 1, whites = Project.range((int) (w / 40), 7, 22);
            int[] white = {0, 2, 4, 5, 7, 9, 11};
            bottom = lowest(Math.max(1, boards * whites / 7));
            float cw = (w + g) / whites, bh = (h - (boards - 1) * 8) / boards;
            for (int y = 0; y < boards; y++) for (int x = 0; x < whites; x++) {
                float q = b - (y + 1) * bh - y * 8;
                cell(l + x * cw, q, l + (x + 1) * cw - g, q + bh, 12 * (bottom + 1 + y + x / 7) + white[x % 7]);
            }
            blackFrom = cellCount;
            for (int y = 0; y < boards; y++) for (int x = 0; x < whites - 1; x++) {
                if (x % 7 == 2 || x % 7 == 6) continue;
                float q = b - (y + 1) * bh - y * 8, c = l + (x + 1) * cw - g / 2;
                cell(c - cw * 0.31f, q, c + cw * 0.31f, q + bh * 0.58f, 12 * (bottom + 1 + y + x / 7) + white[x % 7] + 1);
            }
        }
    }

    private void drawKeys(Ui u, float l, float t, float r, float b, float end, boolean wide) {
        Look k = u.k;
        if (!little) {
            float y0 = t, x0 = l;
            if (wide) { t -= 46; x0 = l + 316; } // beside the ways to play
            float x = x0 = beginRow(u, 0, x0, t + 4, end);
            x = drop(u, LAYOUT, x, t + 4, LAYOUTS[shape()], false);
            x = stepper(u, OCTAVE, x, t + 4, "Octave " + bottom);
            boolean set = more || hands.arp > 0 || hands.hold;
            x = u.chip(FINER, 0, x, t + 4, "More", set ? "up" : "down", set);
            if (set) {
                endRow(u, 0, x0, x);
                rowWidth[0] = x - 8 - x0;
                t = wide ? y0 : t + 40;
                x = x0 = beginRow(u, 1, l, t + 4, r);
            }
            if (set) {
                x = drop(u, EVEN, x, t + 4, even ? "Even loudness" : "Loud by touch", false);
                x = arpChips(u, x, t + 4);
            }
            int row = set ? 1 : 0;
            endRow(u, row, x0, x);
            rowWidth[row] = x - 8 - x0;
            t += 46;
        }
        layKeys(l, t, r, b);
        Project p = v.project();
        Project.Chord c = hands.chord();
        int ink = k.track(v.track);
        boolean piano = shape() == PIANO;
        for (int i = 0; i < cellCount; i++) {
            float[] q = cells[i];
            int key = cellKey[i];
            boolean black = i >= blackFrom, fits = Theory.fits(key, p.key, p.scale), home = Theory.mod(key - p.key, 12) == 0, now = near(c, key);
            int back = piano ? black ? k.dark ? k.surface : Look.mix(k.surface, k.on, 0.72f) : k.dark ? Look.mix(k.highest, k.on, 0.10f) : k.high : k.tint(k.surface, v.track, fits ? 0.38f : 0.15f);
            if (now) back = piano ? Look.mix(back, ink, black ? 0.42f : k.dark ? 0.30f : 0.26f) : Look.mix(k.trackBox(v.track), ink, 0.22f);
            int name = piano && black && !k.dark && !now ? k.surface : now ? piano ? k.on : k.onTrackBox(v.track) : fits ? k.soft : k.faint;
            if (hands.sounding(v.track, key)) { back = ink; name = k.onTrack(v.track); }
            u.round(q[0], q[1], q[2], q[3], piano ? 6 : 8, back);
            if (piano && black) u.outline(q[0], q[1], q[2], q[3], 6, k.dark ? k.line : k.surface, 1);
            float cx = (q[0] + q[2]) / 2;
            boolean low = q[3] - q[1] < 40;
            float y = piano ? q[3] - 14 : low ? (q[1] + q[3]) / 2 : (q[1] + q[3]) / 2 - (home ? 3 : 0);
            if (!black) u.text(Theory.KEYS[key % 12], cx, y, home ? Ui.LABEL : Ui.SMALL, name, Ui.CENTRE);
            if (home) u.dot(low || black ? q[2] - 7 : cx, black ? q[3] - 10 : low ? q[1] + 7 : piano ? y - 15 : y + 14, 2.5f, name);
        }
        u.dragArea(KEY, 0, 0, l, t, r, b);
    }

    /** The notes that make the chord: its colours beyond the seventh stay unlit, or nearly every key would shine. */
    private static boolean near(Project.Chord c, int key) {
        int[] type = Theory.CHORDS[c.type];
        for (int i = 0; i < type.length && i < 4; i++) if (Theory.mod(key - c.root - type[i], 12) == 0) return true;
        return false;
    }

    private int cellAt(float x, float y) {
        for (int i = cellCount - 1; i >= 0; i--) { // black keys lie on top
            float[] q = cells[i];
            if (x >= q[0] - 2 && x < q[2] + 2 && y >= q[1] - 2 && y < q[3] + 2) return i;
        }
        return -1;
    }

    private float loud(float y, float t, float b) { return even ? 0.8f : 0.45f + 0.5f * Math.max(0, Math.min(1, (y - t) / Math.max(1, b - t))); }

    private void key(int phase, float x, float y, int finger) {
        if (phase == DOWN) {
            int i = cellAt(x, y);
            if (i < 0) return;
            Hands.Touch t = hands.down(finger, Hands.NOTES);
            t.cell = i;
            t.y0 = y;
            t.vel = loud(y, cells[i][1], cells[i][3]);
            hands.play(t, new int[]{cellKey[i]}, -1, -1);
            return;
        }
        Hands.Touch t = hands.by(finger);
        if (t == null || t.cell >= cellCount) return;
        float[] q = cells[t.cell];
        if (x < q[0] - 5 || x > q[2] + 5) { // on to another key of the same row
            boolean piano = shape() == PIANO;
            int i = cellAt(x, piano ? Math.max(q[1] + 2, Math.min(t.cell >= blackFrom ? Math.max(y, q[1] + 2) : q[3] - 2, y)) : (q[1] + q[3]) / 2);
            if (i >= 0 && cellKey[i] != t.keys[0]) { t.cell = i; hands.play(t, new int[]{cellKey[i]}, -1, -1); }
        }
        float s = (t.y0 - y) / 90;
        hands.slide(t, Math.abs(s) < 0.08f ? 0 : s > 0 ? s - 0.08f : s + 0.08f);
    }

    // ---- chords ----

    private void suit() {
        Project p = v.project();
        if (chordKey == p.key && chordScale == p.scale) return;
        chordKey = p.key;
        chordScale = p.scale;
        boolean dark = Theory.dark(p.scale);
        for (int d = 0; d < 7; d++) {
            chords[d] = Theory.diatonic(d, 3, p.key, p.scale, 16);
            int type = chords[d].type;
            boolean major = type == Theory.MAJOR;
            moods[d] = type != Theory.MAJOR && type != Theory.MINOR ? "Tense" : !dark ? major && d == 1 ? "Floating" : !major && d == 4 ? "Restless" : major && d == 6 ? "Wide" : BRIGHT[d]
                    : d == 1 ? major ? "Shadowy" : "Tender" : d == 3 && major ? "Soulful" : d == 4 && major ? "Pulls home" : DARK[d];
        }
        // The eighth pad borrows a chord from next door.
        int[][] from = dark ? new int[][]{{7, 0}, {5, 0}, {0, 0}} : new int[][]{{5, 1}, {10, 0}, {2, 0}};
        String[] words = dark ? new String[]{"Pulls home", "Surprise", "Sunrise"} : new String[]{"Bittersweet", "Wide", "Surprise"};
        for (int i = 0; i < 3; i++) {
            chords[7] = new Project.Chord(Theory.mod(p.key + from[i][0], 12), from[i][1], 16);
            moods[7] = words[i];
            boolean twice = false;
            for (int d = 0; d < 7; d++) twice |= chords[d].root == chords[7].root && chords[d].type == chords[7].type;
            if (!twice) break;
        }
    }

    /** A pad's chord, darker or richer. */
    Project.Chord variant(int pad, int rich) {
        suit();
        Project p = v.project();
        Project.Chord c = chords[pad];
        boolean minor = c.type == Theory.MINOR, dim = c.type == Theory.DIM;
        int type = c.type;
        switch (rich) {
            case 0: type = minor ? Theory.MIN_ADD9 : dim ? Theory.DIM7 : Theory.MINOR; break;
            case 1: type = Theory.fits(c.root + 5, p.key, Theory.parent(p.scale)) && Theory.fits(c.root + 7, p.key, Theory.parent(p.scale)) || dim ? Theory.SUS4 : Theory.SUS2; break;
            case 3: if (pad < 7) return Theory.diatonic(pad, 4, p.key, p.scale, 16); type = minor ? Theory.MIN7 : Theory.DOM7; break;
            case 4: if (pad < 7) return Theory.diatonic(pad, 5, p.key, p.scale, 16); type = minor ? Theory.MIN9 : Theory.dark(p.scale) ? Theory.DOM7_FLAT9 : Theory.DOM9; break;
            case 5: type = minor ? Theory.MAJOR : dim ? Theory.MINOR : Theory.ADD9; break;
            default:
        }
        return new Project.Chord(c.root, type, 16);
    }

    private int[] voices(Project.Chord c) {
        int centre = 60 + 12 * (hands.octave + Hands.home(v.track()));
        int[] type = Theory.CHORDS[c.type], n;
        if (voicing == 0) n = Theory.voice(c, lastVoice, centre, Project.range(type.length, 4, 5));
        else {
            int root = centre - 6 + Theory.mod(c.root - (centre - 6), 12);
            if (voicing == 4 || voicing > 1 && root >= centre) root -= 12; // turned chords reach higher
            n = new int[type.length];
            for (int i = 0; i < n.length; i++) n[i] = root + type[i];
            for (int k = 0; k < voicing - 1 && voicing < 4; k++) if (k < n.length) n[k] += 12;
            if (voicing == 4) for (int i = 1; i < n.length; i += 2) n[i] += 12;
            Arrays.sort(n);
        }
        for (int i = 0; i < n.length; i++) n[i] = Project.range(n[i], 0, 127);
        return lastVoice = n;
    }

    private int bassTrack() {
        Project.Track[] t = v.project().tracks;
        if (!bass || v.track().role == Project.BASS) return -1;
        for (int i = 0; i < t.length; i++) if (t[i].role == Project.BASS) return i;
        return -1;
    }

    private void sound(Hands.Touch t, Project.Chord c) {
        t.chord = c;
        int b = bassTrack();
        hands.play(t, voices(c), b, b < 0 ? -1 : 33 + Theory.mod(c.root - 33, 12));
    }

    private static boolean family(Project.Chord a, Project.Chord b) { return a.root == b.root && third(a) == third(b); }

    private static int third(Project.Chord c) { for (int i : Theory.CHORDS[c.type]) if (i == 3 || i == 4) return i; return 0; }

    private void drawChords(Ui u, float l, float t, float r, float b, float end, boolean wide) {
        suit();
        Look k = u.k;
        Project.Chord[] list = v.project().scenes[hands.scene()].chords;
        if (!little) {
            float x, x0, sr = wide ? l + (end - l) * 0.46f : r;
            // The scene's chords in order, playable, and the way to write new ones.
            int step = Theory.total(list) == 0 ? 0 : Theory.mod(hands.chordStep(hands.place()), Theory.total(list));
            if (writing == null) {
                float w = u.chipWidth("Write", "edit");
                u.chip(WRITE, 0, sr - w, t + 4, "Write", "edit", false);
                if (list.length == 0) u.text("No chords in this scene yet", l, t + 20, Ui.NOTE, k.faint, Ui.LEFT, sr - w - 8 - l);
                x = x0 = beginRow(u, 2, l, t + 4, sr - w - 8);
                for (int i = 0; i < list.length; i++) {
                    boolean now = v.playing() && step >= 0 && step < list[i].steps;
                    step -= list[i].steps;
                    x = scenes(u, i, x, t + 4, Theory.name(list[i]), now, true);
                }
            } else {
                float w = u.width("Use", Ui.SMALL) + 38;
                u.button(USE, 0, sr - w, t + 4, sr, t + 36, "Use", null, Ui.TONAL, writing.size() > 1);
                u.iconButton(CANCEL, 0, l + 12, t + 20, "close", false, true);
                x = x0 = beginRow(u, 2, l + 34, t + 4, sr - w - 8);
                for (int i = 0; i < writing.size(); i++) x = scenes(u, i, x, t + 4, Theory.name(writing.get(i)), false, false);
                if (writing.size() < 8) { u.outline(x, t + 4, x + 38, t + 36, 8, k.line, 1); u.text("" + (writing.size() + 1), x + 19, t + 20, Ui.SMALL, k.faint, Ui.CENTRE); x += 46; }
            }
            endRow(u, 2, x0, x);
            rowWidth[2] = x - 8 - x0;
            if (!wide) t += 40;
            x = x0 = beginRow(u, 3, wide ? sr + 12 : l, t + 4, wide ? end : r);
            x = drop(u, STRUM, x, t + 4, hands.strum == 0 ? "Strum off" : "Strum " + STRUMS[hands.strum].toLowerCase(java.util.Locale.US), hands.strum > 0);
            x = u.chip(BASS, 0, x, t + 4, "Bass", null, bass);
            x = arpChips(u, x, t + 4);
            x = drop(u, VOICING, x, t + 4, VOICINGS[voicing], voicing > 0);
            x = stepper(u, OCTAVE, x, t + 4, "Octave " + (4 + hands.octave));
            endRow(u, 3, x0, x);
            rowWidth[3] = x - 8 - x0;
            t += 46;
            choices(u, RICH, l, b - 34, r, RICHES, rich);
            b -= 44;
        }
        int cols = !little && (b - t) / 4 >= 50 && !wide ? 2 : (b - t) >= 100 || !wide ? 4 : 8, rows = 8 / cols;
        float g = 6, w = (r - l + g) / cols, h = (b - t + g) / rows;
        Project.Chord heard = v.playing() && list.length > 0 ? Theory.at(list, hands.chordStep(hands.place())) : null;
        for (int i = 0; i < 8; i++) {
            float a = l + i % cols * w, q = t + i / cols * h, z = a + w - g, y = q + h - g;
            pads[i][0] = a; pads[i][1] = q; pads[i][2] = z; pads[i][3] = y;
            Hands.Touch on = null;
            for (int n = 0; n < 2; n++) for (Hands.Touch o : n == 0 ? hands.stay : hands.touches) if (o.pad == i && o.kind == Hands.NOTES) on = o;
            Project.Chord c = on == null ? variant(i, rich) : on.chord;
            boolean now = heard != null && family(heard, chords[i]);
            int back = on != null ? k.track(v.track) : now ? k.trackBox(v.track) : k.tint(k.surface, v.track, i == 7 ? 0.2f : 0.42f), ink = on != null ? k.onTrack(v.track) : now ? k.onTrackBox(v.track) : k.on;
            u.round(a, q, z, y, 12, back);
            if (i == 7 && on == null && !now) u.outline(a, q, z, y, 12, k.line, 1);
            String order = "";
            for (int n = 0; n < list.length && n < 9; n++) if (family(list[n], chords[i])) order += (order.isEmpty() ? "" : " ") + (n + 1);
            boolean small = z - a < 110;
            float cx = a + (small ? 10 : 14), cy = (q + y) / 2;
            boolean flat = y - q < 42;
            u.text(Theory.name(c), cx, flat ? cy : cy - 9, Ui.HEAD, ink, Ui.LEFT, z - cx - 6);
            if (!flat) u.text(on != null && on.rich != 2 ? RICHES[on.rich] : moods[i], cx, cy + 11, small ? Ui.TINY : Ui.NOTE, on != null || now ? ink : k.faint, Ui.LEFT, z - cx - 6);
            if (!order.isEmpty()) u.text(order, z - 9, q + 12, Ui.TINY, on != null || now ? ink : k.track(v.track), Ui.RIGHT);
            u.dragArea(CHORD, i, 0, a, q, z, y);
        }
    }

    private float scenes(Ui u, int i, float x, float t, String name, boolean now, boolean play) {
        float w = Math.max(38, u.width(name, Ui.SMALL) + 20);
        u.round(x, t, x + w, t + 32, 8, now ? u.k.trackBox(v.track) : play && u.hot(STRIP, i, 0) ? u.k.highest : u.k.container);
        u.text(name, x + w / 2, t + 16, Ui.SMALL, now ? u.k.onTrackBox(v.track) : u.k.soft, Ui.CENTRE);
        if (play) u.hit(STRIP, i, 0, x, t - 6, x + w, t + 38);
        return x + w + 4;
    }

    private void chord(int phase, int pad, float x, float y, float dy, int finger) {
        if (phase == DOWN) {
            Hands.Touch t = hands.down(finger, Hands.NOTES);
            t.pad = pad;
            t.base = t.rich = rich;
            t.vel = loud(y, pads[pad][1], pads[pad][3]);
            sound(t, variant(pad, rich));
            return;
        }
        Hands.Touch t = hands.by(finger);
        if (t == null || phase != MOVE) return;
        int to = Project.range(t.base - (int) (dy / 30), 0, RICHES.length - 1);
        if (to != t.rich) { t.rich = to; sound(t, variant(pad, to)); }
    }

    private void setRich(int to) {
        rich = to;
        for (int n = 0; n < 2; n++) for (Hands.Touch t : n == 0 ? hands.touches : hands.stay) if (t.pad >= 0 && t.chord != null) { t.base = t.rich = to; sound(t, variant(t.pad, to)); }
    }

    /** Lengths in steps for some chords, filling whole bars. */
    static int[] lengths(int n, int total) {
        if (total != 32 && total != 128 || total / n < 8) total = 64;
        int[] a = new int[n];
        int unit = total / 8; // eight places, the first chords get the longer turns
        for (int i = 0, left = 8; i < n; i++) {
            int rest = n - i, k = rest == 1 ? left : Math.max(1, left / rest);
            if (rest > 1 && left - k > 0 && k == 3) k = 2;
            a[i] = k * unit;
            left -= k;
        }
        Arrays.sort(a);
        int[] b = new int[n];
        for (int i = 0; i < n; i++) b[i] = a[n - 1 - i];
        if (n == 3) { b[0] = b[1] = total / 4; b[2] = total / 2; }
        return b;
    }

    /** The written chords become the scene's, and every part follows. */
    private void useChords() {
        if (writing == null || writing.size() < 2) return;
        Project p = v.project();
        int sc = hands.scene();
        int[] len = lengths(writing.size(), Theory.total(p.scenes[sc].chords));
        Project.Chord[] now = new Project.Chord[writing.size()];
        for (int i = 0; i < now.length; i++) now[i] = new Project.Chord(writing.get(i).root, writing.get(i).type, len[i]);
        v.s.snapshot();
        refit(p, sc, now);
        writing = null;
        v.s.touched();
        v.sayUndo("New chords, and every track follows");
    }

    static void refit(Project p, int scene, Project.Chord[] now) {
        Project.Chord[] was = Maker.chords(p, scene);
        for (Project.Track t : p.tracks) if (!t.drums() && t.clips[scene] != null) {
            Project.Clip c = t.clips[scene].copy();
            Theory.refit(c, was, now, p.key, p.scale);
            t.clips[scene] = c;
        }
        p.scenes[scene].chords = now;
    }

    // ---- flow ----

    private void drawFlow(Ui u, float l, float t, float r, float b, float end, boolean wide) {
        Look k = u.k;
        if (!little) {
            choices(u, RHYTHM, l, t + 4, wide ? l + (end - l) * 0.5f : r, Hands.RHYTHMS, hands.rhythm);
            if (!wide) t += 40;
            float x0 = beginRow(u, 0, wide ? l + (end - l) * 0.5f + 12 : l, t + 4, wide ? end : r), x = x0;
            x = drop(u, RANGE, x, t + 4, "Range " + hands.range + (hands.range == 1 ? " octave" : " octaves"), false);
            x = stepper(u, OCTAVE, x, t + 4, "Octave " + (hands.low() / 12 - 1));
            x = u.chip(HOLD, 0, x, t + 4, "Hold", null, hands.hold);
            endRow(u, 0, x0, x);
            rowWidth[0] = x - 8 - x0;
            t += 46;
        }
        fl = l; ft = t; fr = r; fb = b;
        int ink = k.track(v.track);
        u.round(l, t, r, b, 16, k.container);
        // Where the notes of the chord lie.
        Project.Chord c = hands.chord();
        int low = hands.low(), span = hands.range * 12;
        float foot = b - 34;
        for (int i = 1; i < span; i++) {
            if (!near(c, low + i)) continue;
            float q = l + (r - l) * i / span;
            boolean root = Theory.mod(low + i - c.root, 12) == 0;
            u.rule(q, t + 38, q, foot - 8, Look.mix(k.container, ink, root ? 0.42f : 0.18f), root ? 2 : 1.5f);
        }
        u.text(Theory.name(c), l + 16, t + 20, Ui.HEAD, k.on, Ui.LEFT);
        // The notes just played drift up and fade.
        for (int i = 0; i < hands.trailKey.length; i++) {
            float age = (u.now - hands.trailAt[i]) / 1600f;
            if (hands.trailAt[i] == 0 || age < 0 || age >= 1) continue;
            float q = l + (r - l) * Math.max(0.02f, Math.min(0.98f, (hands.trailKey[i] - low) / (float) span)), y = foot - 10 - (foot - t - 30) * hands.trailY[i] - age * 46;
            if (y > t + 8) u.dot(q, y, 5 - 2 * age, Look.fade(ink, (1 - age) * 0.9f));
        }
        boolean any = false;
        for (int n = 0; n < 2; n++) for (Hands.Touch o : n == 0 ? hands.stay : hands.touches) {
            if (o.kind != Hands.FLOW) continue;
            any = true;
            float q = l + (r - l) * o.fx, y = foot - 10 - (foot - t - 30) * o.fy;
            u.dot(q, y, 30, Look.fade(ink, 0.18f));
            u.outline(q - 22, y - 22, q + 22, y + 22, 22, ink, 2);
        }
        if (!any) {
            float half = u.width("Left is low, right is high, up is brighter", Ui.NOTE) / 2 + 14;
            u.round((l + r) / 2 - half, (t + foot) / 2 - 26, (l + r) / 2 + half, (t + foot) / 2 + 30, 12, k.container);
            u.text("Hold here", (l + r) / 2, (t + foot) / 2 - 8, Ui.HEAD, k.soft, Ui.CENTRE);
            if (foot - t > 100) u.text("Left is low, right is high, up is brighter", (l + r) / 2, (t + foot) / 2 + 13, Ui.NOTE, k.faint, Ui.CENTRE, r - l - 24);
        }
        // The rhythm over one bar.
        int now = !hands.busy() && !v.playing() ? -1 : (int) (hands.place() / Project.TICKS + 0.01) % 16;
        float w = (r - l - 32) / 16;
        for (int i = 0; i < 16; i++) {
            boolean hit = hands.rhythm == 0 ? i % 4 == 0 : hands.rhythm == 1 ? i % 2 == 0 : hands.rhythm != 3 || "x..x..x.x..x.xx.".charAt(i) == 'x';
            int color = i == now ? hit ? ink : k.soft : hit ? Look.mix(k.container, ink, 0.5f) : k.highest;
            float q = l + 16 + w * (i + 0.5f), y = b - 18;
            if (hands.rhythm == 4) { u.dot(q - w * 0.22f, y, 2.5f, color); u.dot(q + w * 0.22f, y, 2.5f, color); }
            else u.dot(q, y, hit ? i == now ? 5 : 4 : 2, color);
        }
        u.dragArea(PHRASE, 0, 0, l, t, r, b);
    }

    private void phrase(int phase, float x, float y, int finger) {
        Hands.Touch t = phase == DOWN ? hands.down(finger, Hands.FLOW) : hands.by(finger);
        if (t != null) hands.glide(t, (x - fl) / Math.max(1, fr - fl), (fb - 44 - y) / Math.max(1, fb - ft - 64));
    }

    // ---- pads ----

    private void drawPads(Ui u, float l, float t, float r, float b) {
        Look k = u.k;
        if (mode == PADS && !little && (rates || hands.repeat > 0)) {
            float lw = u.chipWidth("Latch", null), end = r;
            u.chip(LATCH, 0, end - lw, t + 4, "Latch", null, latchPads);
            int on = -1;
            for (int i = 0; i < REPEATS.length; i++) if (hands.repeat == REPEATS[i]) on = i;
            choices(u, REPEAT, l, t + 4, end - lw - 8, REPEAT_NAMES, on);
            t += 46;
        }
        int cols = r - l > (b - t) * 1.15f || bare && b - t < 270 ? 4 : 2, rows = 8 / cols;
        float g = 6, w = (r - l + g) / cols, h = (b - t + g) / rows;
        Project.Track track = v.track();
        if (!track.drums()) return;
        float[] peak = v.s.engine.padPeaks(v.track);
        int ink = k.track(v.track);
        for (int i = 0; i < 8; i++) {
            float a = l + i % cols * w, q = b + g - (i / cols + 1) * h, z = a + w - g, y = q + h - g;
            pads[i][0] = a; pads[i][1] = q; pads[i][2] = z; pads[i][3] = y;
            int sound = Drums.on(track, i);
            boolean held = false;
            for (Hands.Touch o : hands.touches) held |= o.kind == Hands.PAD && o.pad == i;
            float light = Math.max(held ? 0.35f : 0, Math.min(1, peak[i] * 1.5f));
            u.round(a, q, z, y, 12, Look.mix(k.high, ink, light));
            int text = light > 0.5f ? k.onTrack(v.track) : k.on, soft = light > 0.5f ? text : k.soft;
            float cx = (a + z) / 2, cy = (q + y) / 2;
            String name = drumName(track, sound);
            boolean off = (track.off >> i & 1) != 0;
            if (off) { // muted: drawn faint, with a sign in the corner
                text = k.faint;
                soft = k.faint;
                if (y - q >= 40) u.icon("mute", z - 14, q + 14, 15, k.error);
            }
            if (mode == ERASE && (wiping >> i & 1) != 0) u.outline(a, q, z, y, 12, k.error, 2);
            if (little) { // the chosen drum, and what it plays in this bar
                boolean on = ((NotesScreen) v.pages[StudioView.NOTES]).row == i;
                if (on) u.outline(a, q, z, y, 12, ink, 2);
                ((TrackScreen) v.pages[StudioView.TRACK]).steps.pattern(u, i, a + 9, y - 13, z - 9, y - 6, light > 0.5f ? text : ink, light > 0.5f ? Look.mix(ink, text, 0.3f) : k.highest);
                cy -= y - q >= 58 ? 6 : 5;
            }
            if (y - q >= 58) {
                int cut = name.lastIndexOf(' ');
                boolean two = cut > 0 && u.width(name, Ui.SMALL) > z - a - 10 && y - q > 76;
                u.icon(Drums.picture(sound), cx, cy - (two ? 18 : 10), 24, soft);
                u.text(two ? name.substring(0, cut) : name, cx, cy + (two ? 9 : 17), Ui.SMALL, text, Ui.CENTRE, z - a - 8);
                if (two) u.text(name.substring(cut + 1), cx, cy + 24, Ui.SMALL, text, Ui.CENTRE, z - a - 8);
            }
            else if (u.width(name, Ui.SMALL) > z - a - 42) u.icon(Drums.picture(sound), cx, cy, 22, soft);
            else { u.icon(Drums.picture(sound), a + 20, cy, 20, soft); u.text(name, a + 36, cy, Ui.SMALL, text, Ui.LEFT, z - a - 42); }
            if (mode == MUTES) u.hit(SILENCE, i, 0, a, q, z, y);
            else u.dragArea(mode == ERASE ? WIPE : PAD, i, 0, a, q, z, y);
        }
    }

    // ---- one drum on eight pads ----

    private static final int[] TUNES = {-12, -7, -5, 0, 3, 5, 7, 12};

    private static float loud(int i) { return (i + 1) / 8f; }

    private int row() { return Project.range(((NotesScreen) v.pages[StudioView.NOTES]).row, 0, Params.PADS - 1); }

    private void drawLevels(Ui u, float l, float t, float r, float b) {
        Look k = u.k;
        Project.Track track = v.track();
        if (!track.drums()) return;
        int sound = Drums.on(track, row()), ink = k.track(v.track);
        // Which drum, and what changes from pad to pad.
        String name = Drums.label(sound);
        float w = Math.min(u.width(name, Ui.SMALL) + 58, (r - l) * 0.42f), x = l + w + 10;
        if (u.hot(SOUND, 0, 0)) u.round(l, t + 2, l + w, t + 34, 9, k.high);
        u.icon(Drums.picture(sound), l + 16, t + 18, 20, ink);
        u.text(name, l + 32, t + 18, Ui.SMALL, k.on, Ui.LEFT, w - 54);
        u.icon("down", l + w - 12, t + 18, 14, k.soft);
        u.hit(SOUND, 0, 0, l, t, l + w, t + 36);
        choices(u, SPREAD, x, t + 2, Math.min(r, x + 220), new String[]{"Loudness", "Pitch"}, tuned ? 1 : 0);
        t += 40;
        int cols = r - l > (b - t) * 1.15f ? 4 : 2, rows = 8 / cols;
        float g = 6, pw = (r - l + g) / cols, h = (b - t + g) / rows;
        for (int i = 0; i < 8; i++) {
            float a = l + i % cols * pw, q = b + g - (i / cols + 1) * h, z = a + pw - g, y = q + h - g;
            boolean held = false;
            for (Hands.Touch o : hands.touches) held |= o.kind == Hands.PAD && o.pad == i;
            u.round(a, q, z, y, 12, held ? ink : k.high);
            int text = held ? k.onTrack(v.track) : k.on;
            float f = tuned ? (TUNES[i] + 12) / 24f : loud(i);
            u.round(a + 9, y - 10, z - 9, y - 6, 2, held ? Look.mix(ink, text, 0.3f) : k.highest);
            u.round(a + 9, y - 10, a + 9 + Math.max(4, (z - a - 18) * f), y - 6, 2, held ? text : ink);
            String s = tuned ? TUNES[i] == 0 ? "As it is" : (TUNES[i] > 0 ? "+" : "") + TUNES[i] : Math.round(loud(i) * 100) + "%";
            u.text(s, (a + z) / 2, (q + y) / 2 - 3, Ui.LABEL, text, Ui.CENTRE, z - a - 8);
            u.dragArea(LEVEL, i, 0, a, q, z, y);
        }
    }

    private void level(int phase, int i, int finger) {
        if (phase != DOWN) return;
        Hands.Touch t = hands.down(finger, Hands.PAD);
        t.pad = i;
        t.vel = tuned ? 0.8f : loud(i);
        t.bend = tuned ? TUNES[i] : 0;
        hands.play(t, new int[]{row()}, -1, -1);
    }

    // ---- erasing while it plays ----

    /** One bit per pad whose hits are being erased, and the finger on each. */
    private int wiping;
    private final int[] wipeFinger = new int[8];
    private double wiped;
    private int wipeTrack;
    private boolean erased;
    private final Runnable wipe = new Runnable() { @Override public void run() { wipe(); } };

    private void erase(int phase, int pad, int finger) {
        if (phase == MOVE) return;
        if (phase == UP) {
            for (int i = 0; i < 8; i++) if ((wiping >> i & 1) != 0 && wipeFinger[i] == finger) wiping &= ~(1 << i);
            return;
        }
        ((NotesScreen) v.pages[StudioView.NOTES]).row = pad;
        if (!v.playing()) { // nothing passes by: offer the whole row
            Project.Clip c = v.clip();
            boolean any = false;
            if (c != null) for (Project.Note n : c.notes) any |= n.key == pad;
            if (!any) { v.say("Nothing to erase on this pad"); return; }
            v.s.snapshot();
            clear(c, pad, 0, c.steps * Project.TICKS);
            v.sayUndo("Erased " + Drums.label(Drums.on(v.track(), pad)).toLowerCase(java.util.Locale.US) + " in the whole clip");
            return;
        }
        int heard = v.s.engine.sceneOf(v.track);
        if (heard >= 0 && heard != v.scene) v.select(v.track, heard); // show what is being erased
        if (wiping == 0) { erased = false; wiped = -1; wipeTrack = v.track; }
        wiping |= 1 << pad;
        wipeFinger[pad] = finger;
        wipe();
    }

    /** Takes out what the music reaches while pads are held. A little ahead, so that it is silent at once. */
    private void wipe() {
        v.s.main.removeCallbacks(wipe);
        if (wiping == 0 || !v.playing() || !v.seen() || wipeTrack != v.track || !v.track().drums()) { wiping = 0; return; }
        int scene = v.s.engine.sceneOf(v.track);
        Project.Clip c = scene < 0 ? null : v.track().clips[scene];
        double now = v.s.engine.tickAt(v.s.engine.framesRendered());
        if (c != null && now >= 0) {
            double to = v.s.engine.clipTick(v.track, now), all = c.steps * Project.TICKS;
            if (to >= 0) {
                to += 14;
                double from = wiped < 0 ? v.s.engine.clipTick(v.track, v.tick()) - 6 : wiped;
                if (from > to) from -= all; // round the end of the clip
                if (to - from > all) from = to - all;
                for (int i = 0; i < 8; i++) if ((wiping >> i & 1) != 0) {
                    if (from < 0) clear(c, i, from + all, all);
                    clear(c, i, Math.max(0, from), to);
                    if (to > all) clear(c, i, 0, to - all);
                }
                wiped = to % all;
            }
        }
        v.s.main.postDelayed(wipe, 12);
        v.invalidate();
    }

    private void clear(Project.Clip c, int key, double from, double to) {
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) if (n.key != key || n.at < from || n.at >= to) l.add(n);
        if (l.size() == c.notes.length) return;
        if (v.playing() && !erased) { v.s.snapshot(); erased = true; } // one step to undo for the whole hold
        c.set(l);
        v.s.touched();
    }

    /** A drum's name without the name of its kit when all eight share it. */
    private static String drumName(Project.Track t, int sound) {
        String n = Drums.name(sound);
        if (Samples.is(sound)) return n;
        int cut = n.indexOf(' ');
        if (cut < 0) return n;
        for (int i = 0; i < Params.PADS; i++) if (!Drums.name(Drums.on(t, i)).startsWith(n.substring(0, cut + 1))) return n;
        return Character.toUpperCase(n.charAt(cut + 1)) + n.substring(cut + 2);
    }

    private void pad(int phase, int pad, float y, int finger) {
        if (phase == DOWN) {
            Hands.Touch t = hands.down(finger, Hands.PAD);
            t.pad = pad;
            t.vel = touch(pad, y);
            hands.play(t, new int[]{pad}, -1, -1);
            ((NotesScreen) v.pages[StudioView.NOTES]).row = pad; // the knobs and the grid follow
        } else {
            Hands.Touch t = hands.by(finger);
            if (t != null) t.vel = touch(pad, y);
        }
    }

    /** Lower on a pad is louder, unless every hit is to be at full level. */
    private float touch(int pad, float y) { return full ? 1 : 0.4f + 0.6f * Math.max(0, Math.min(1, (y - pads[pad][1]) / Math.max(1, pads[pad][3] - pads[pad][1]))); }

    private void rate(int phase, int a, int finger) {
        if (latchPads) { if (phase == DOWN) hands.setRepeat(hands.repeat == REPEATS[a] ? 0 : REPEATS[a]); return; }
        if (finger >= rateFinger.length || phase == MOVE) return;
        rateFinger[finger] = phase == DOWN ? a : -1;
        int now = 0;
        for (int f : rateFinger) if (f >= 0) now = REPEATS[f];
        hands.setRepeat(phase == DOWN ? REPEATS[a] : now);
    }

    // ---- effects ----

    private void effects() {
        int live = latched;
        for (int f : fxFinger) if (f >= 0) live |= 1 << (f == XY ? lastFx : f);
        v.s.engine.punch.live = live;
    }

    private void drawEffects(Ui u, float l, float t, float r, float b, boolean wide) {
        Look k = u.k;
        Punch punch = v.s.engine.punch;
        String[] axes = FX_AXES[lastFx];
        if (!little) {
            float x = u.chip(FX_LATCH, 0, l, t + 4, "Latch", null, latchFx);
            if (latched != 0) x = u.chip(FX_OFF, 0, x, t + 4, "All off", "close", false);
            String read = axes == null ? Punch.NAMES[lastFx] : axes[0] + " " + Math.round(punch.x * 100) + "%, " + axes[1].toLowerCase(java.util.Locale.US) + " " + Math.round(punch.y * 100) + "%";
            u.text(read, r, t + 20, Ui.SMALL, k.soft, Ui.RIGHT, r - x);
            t += 46;
        }
        float g = 6;
        if (little) xt = b + 12; // no room for the pad: the effects themselves can be steered
        else if (wide) { xl = l + (r - l) * 0.62f + g; xt = t; xr = r; xb = b; }
        else { xl = l; xr = r; xb = b; xt = t + (b - t) * 0.56f + g; }
        float gr = wide ? xl - 12 : r, gb = wide ? b : xt - 12, w = (gr - l + g) / 4, h = (gb - t + g) / 4;
        int live = punch.live;
        for (int i = 0; i < Punch.COUNT; i++) {
            float a = l + i % 4 * w, q = t + i / 4 * h, z = a + w - g, y = q + h - g;
            boolean on = (live >> i & 1) != 0;
            u.round(a, q, z, y, 10, on ? k.primaryBox : i == lastFx ? k.highest : k.high);
            int ink = on ? k.onPrimaryBox : k.on;
            String name = Punch.NAMES[i];
            int cut = name.lastIndexOf(' ');
            float cx = (a + z) / 2, cy = (q + y) / 2;
            if (cut > 0 && u.width(name, Ui.TINY) > z - a - 10 && y - q > 28) {
                u.text(name.substring(0, cut), cx, cy - 7, Ui.TINY, ink, Ui.CENTRE);
                u.text(name.substring(cut + 1), cx, cy + 7, Ui.TINY, ink, Ui.CENTRE);
            } else u.text(name, cx, cy, wide ? Ui.SMALL : Ui.TINY, ink, Ui.CENTRE, z - a - 1);
            u.dragArea(FX, i, 0, a, q, z, y);
        }
        if (little) return;
        u.round(xl, xt, xr, xb, 16, k.container);
        for (int i = 1; i < 8; i++) for (int n = 1; n < 4; n++) u.dot(xl + (xr - xl) * i / 8, xt + (xb - xt) * n / 4, 1.2f, k.line);
        boolean on = (live >> lastFx & 1) != 0;
        float px = xl + 14 + (xr - xl - 28) * punch.x, py = xb - 14 - (xb - xt - 28) * punch.y;
        int ink = on ? k.primary : k.faint;
        u.rule(px, xt + 6, px, xb - 6, Look.fade(ink, 0.3f), 1);
        u.rule(xl + 6, py, xr - 6, py, Look.fade(ink, 0.3f), 1);
        u.dot(px, py, on ? 11 : 8, ink);
        u.text(Punch.NAMES[lastFx], xl + 14, xt + 16, Ui.SMALL, k.on, Ui.LEFT);
        if (axes != null) {
            u.text(axes[0], xr - 14, xb - 14, Ui.TINY, k.faint, Ui.RIGHT);
            u.text(axes[1], xr - 14, xt + 16, Ui.TINY, k.faint, Ui.RIGHT);
        }
        u.dragArea(XY, 0, 0, xl, xt, xr, xb);
    }

    private void effect(int phase, int a, float dx, float dy, int finger) {
        if (finger >= fxFinger.length) return;
        Punch p = v.s.engine.punch;
        if (phase == DOWN) {
            if (lastFx != a && latched == 0) p.x = p.y = 0.5f;
            lastFx = a;
            fxX[finger] = p.x;
            fxY[finger] = p.y;
            if (latchFx) latched ^= 1 << a; else fxFinger[finger] = a;
            v.host.wake();
        } else if (phase == MOVE) {
            if (dx * dx + dy * dy < 36) return;
            p.x = Math.max(0, Math.min(1, fxX[finger] + dx / 160));
            p.y = Math.max(0, Math.min(1, fxY[finger] - dy / 160));
        } else fxFinger[finger] = -1;
        effects();
    }

    private void steer(int phase, float x, float y, int finger) {
        if (finger >= fxFinger.length) return;
        Punch p = v.s.engine.punch;
        if (phase == UP) fxFinger[finger] = -1;
        else {
            p.x = Math.max(0, Math.min(1, (x - xl - 14) / Math.max(1, xr - xl - 28)));
            p.y = Math.max(0, Math.min(1, (xb - 14 - y) / Math.max(1, xb - xt - 28)));
            if (phase == DOWN) { fxFinger[finger] = XY; v.host.wake(); }
        }
        effects();
    }

    // ---- touches ----

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        // A finger that was down when the page changed has nothing left to say.
        if (id == RICH) { if (phase == DOWN) setRich(a); }
        else if (id == RHYTHM) { if (phase == DOWN) { hands.rhythm = a; keep("rhythm", a); hands.retime(); } }
        else if (id == REPEAT) rate(phase, a, finger);
        else if (id == WIPE) erase(phase, a, finger);
        else if (id == SPREAD) { if (phase == DOWN) { letGo(); tuned = a == 1; keep("tuned", a); } }
        else if (id == FX) effect(phase, a, dx, dy, finger);
        else if (id == XY) steer(phase, x, y, finger);
        else if (phase == UP) {
            Hands.Touch t = hands.by(finger);
            if (t == null) return;
            if (id == CHORD && writing != null && writing.size() < 8 && t.chord != null) writing.add(t.chord);
            hands.up(finger, v.cancelled);
        } else if (id == KEY) key(phase, x, y, finger);
        else if (id == CHORD) chord(phase, a, x, y, dy, finger);
        else if (id == PHRASE) phrase(phase, x, y, finger);
        else if (id == PAD) pad(phase, a, y, finger);
        else if (id == LEVEL) level(phase, a, finger);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case MODE: setMode(a); break;
            case KEEP: keepThat(); break;
            case LAYOUT: v.choose("Keyboard", LAYOUTS, LAYOUT_ABOUT, null, layout, new StudioView.Pick() {
                @Override public void picked(int i) { letGo(); layout = i; keep("layout", i); if (i < ALL && v.project().scale == 0) v.say("This song uses all notes, so every key is shown"); }
            }); break;
            case OCTAVE: hands.release(); hands.octave = Project.range(hands.octave + a, -3, 3); lastVoice = null; break;
            case EVEN: v.choose("Loudness", new String[]{"By touch", "Even"}, new String[]{"Lower on a key is louder", "Every note equally loud"}, null, even ? 1 : 0, new StudioView.Pick() {
                @Override public void picked(int i) { even = i == 1; keep("even", i); }
            }); break;
            case ARP: v.choose("Arpeggio", Hands.ARPS, new String[]{"Notes sound as you hold them", "From low to high", "From high to low", "There and back", "In any order",
                "All together, repeated"}, null, hands.arp, new StudioView.Pick() {
                @Override public void picked(int i) { hands.setArp(i); keep("arp", i); }
            }); break;
            case RATE: v.choose("Speed", Hands.RATE_NAMES, null, null, hands.rate, new StudioView.Pick() {
                @Override public void picked(int i) { hands.rate = i; keep("rate", i); hands.retime(); }
            }); break;
            case SPAN: v.choose("Arpeggio range", new String[]{"1 octave", "2 octaves", "3 octaves", "4 octaves"}, null, null, hands.octaves - 1, new StudioView.Pick() {
                @Override public void picked(int i) { hands.octaves = i + 1; keep("octaves", i + 1); }
            }); break;
            case HOLD: hands.setHold(!hands.hold); break;
            case STRUM: v.choose("Strum", STRUMS, new String[]{"All notes together", "Almost together", "Like a slow hand on a guitar", "One after another"}, null, hands.strum, new StudioView.Pick() {
                @Override public void picked(int i) { hands.strum = i; keep("strum", i); }
            }); break;
            case BASS:
                bass = !bass;
                if (bass && bassTrack() < 0) { bass = false; v.say("This song has no bass track"); }
                keep("bass", bass ? 1 : 0);
                break;
            case VOICING: v.choose("Order of the notes", VOICINGS, VOICING_ABOUT, null, voicing, new StudioView.Pick() {
                @Override public void picked(int i) { voicing = i; keep("voicing", i); lastVoice = null; }
            }); break;
            case STRIP: hear(a); break;
            case WRITE: writing = new ArrayList<>(); break;
            case USE: useChords(); break;
            case CANCEL: writing = null; break;
            case RANGE: v.choose("Range of the pad", new String[]{"1 octave", "2 octaves", "3 octaves", "4 octaves"}, null, null, hands.range - 1, new StudioView.Pick() {
                @Override public void picked(int i) { hands.range = i + 1; keep("range", i + 1); }
            }); break;
            case RATES:
                rates = !(rates || hands.repeat > 0);
                keep("rates", rates ? 1 : 0);
                if (!rates) { latchPads = false; hands.setRepeat(0); Arrays.fill(rateFinger, -1); }
                break;
            case FINER:
                more = !(more || hands.arp > 0 || hands.hold);
                keep("more", more ? 1 : 0);
                if (!more && hands.hold) hands.setHold(false);
                if (!more) { hands.setArp(0); keep("arp", 0); }
                break;
            case FULL: full = !full; keep("full", full ? 1 : 0); break;
            case SILENCE: silence(v, a); break;
            case SOUND: {
                String[] names = new String[Params.PADS], icons = new String[Params.PADS];
                for (int i = 0; i < names.length; i++) { int s = Drums.on(v.track(), i); names[i] = Drums.label(s); icons[i] = Drums.picture(s); }
                v.choose("Drum on all pads", names, null, icons, row(), new StudioView.Pick() {
                    @Override public void picked(int i) { ((NotesScreen) v.pages[StudioView.NOTES]).row = i; }
                });
                break;
            }
            case LATCH: latchPads = !latchPads; hands.setRepeat(0); Arrays.fill(rateFinger, -1); break;
            case FX_LATCH: latchFx = !latchFx; if (!latchFx) latched = 0; effects(); break;
            case FX_OFF: latched = 0; effects(); break;
            default:
        }
    }

    /** Mutes a pad of the chosen drum track, or brings it back. */
    static void silence(StudioView v, int pad) {
        v.s.snapshot();
        v.track().off ^= 1 << pad;
        v.s.touched();
        v.invalidate();
    }

    private static final int STRIP_FINGER = 99;

    /** Lets a chord of the scene sound for a moment. */
    private void hear(int i) {
        Project.Chord[] list = v.project().scenes[hands.scene()].chords;
        if (i >= list.length) return;
        final Hands.Touch t = hands.down(STRIP_FINGER, Hands.NOTES);
        t.vel = 0.75f;
        sound(t, list[i]);
        v.s.main.postDelayed(new Runnable() { @Override public void run() { if (hands.by(STRIP_FINGER) == t) hands.up(STRIP_FINGER, false); } }, 500);
    }

    /** Makes a clip from what was just played, in this scene or the next one with room. */
    void keepThat() {
        Project p = v.project();
        Project.Track t = v.track();
        int sc = v.scene;
        for (int i = 0; i < Project.SCENES && t.clips[sc] != null; i++) sc = (sc + 1) % Project.SCENES;
        boolean full = t.clips[sc] != null;
        if (full) sc = v.scene;
        hands.dropStay();
        v.s.snapshot();
        int snap = v.recorder.snap;
        v.recorder.snap = drumMode(mode) || mode == EFFECTS || hands.arp == 0 && mode != FLOW ? snap : fine(snap);
        Project.Clip c = v.recorder.keepLast(v.track);
        int bt = mode == CHORDS ? bassTrack() : -1;
        Project.Clip low = bt >= 0 && p.tracks[bt].clips[sc] == null ? v.recorder.keepLast(bt) : null;
        v.recorder.snap = snap;
        if (c == null) return;
        t.clips[sc] = c;
        if (low != null) p.tracks[bt].clips[sc] = low;
        if (p.scenes[sc].chords.length == 0) p.scenes[sc].chords = p.scenes[v.scene].chords;
        int track = v.track;
        v.select(track, sc);
        if (!v.s.engine.song) { v.s.engine.launch(track, sc); if (low != null) v.s.engine.launch(bt, sc); }
        v.s.touched();
        String name = p.scenes[sc].name;
        v.sayUndo("Kept in " + (name.isEmpty() ? "scene " + (sc + 1) : name));
    }

    private int fine(int snap) { return snap <= 0 ? snap : mode == FLOW ? hands.rhythm == 4 ? 12 : snap : Math.min(snap, Hands.RATES[hands.rate]); }
}
