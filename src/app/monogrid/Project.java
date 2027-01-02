package app.monogrid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Everything that is saved. Tracks hold a sound and one clip per scene; the song is blocks of clips on a timeline.
 * The audio thread reads this while the screen edits it, so arrays that change size are replaced, never resized.
 */
final class Project {
    /** Ticks in a step. A step is a sixteenth note, a bar is sixteen steps. */
    static final int TICKS = 24, BAR = 16 * TICKS;
    static final int MAX_TRACKS = 12, SCENES = 16, MAX_STEPS = 128, MAX_BARS = 400;
    static final int MIN_BPM = 40, MAX_BPM = 240;

    /** One note or drum hit. Treat as fixed once it is in a clip: copy, change, replace. */
    static final class Note implements Comparable<Note> {
        /** Start and length in ticks from the start of the clip. */
        int at, len = TICKS;
        /** MIDI note, or the pad number 0 to 7 on a drum track. */
        int key;
        /** Loudness, 1 to 100. */
        int vel = 80;
        /** Chance that it plays, in percent. */
        int chance = 100;
        /** Repeats inside its length (or inside one step for drums), 1 to 16, and how their loudness moves: -100 fades out, 100 builds. */
        int roll = 1, ramp;
        /** Plays on turn {@code turn} (from 1) of every {@code of} passes of the clip. */
        int turn = 1, of = 1;
        /** Drums: pitch offset in semitones. Synths: 1 slides from the note before. */
        int bend;
        /** Synths: how the pitch moves away from the key, spread evenly over the note, in {@link #FINE} semitones. Null stays on the key. Never changed, only replaced. */
        byte[] curve;
        static final float FINE = 0.03f;
        static final int CURVE = 240;

        Note() {}

        Note(int at, int len, int key, int vel) { this.at = at; this.len = len; this.key = key; this.vel = vel; }

        /** Placed by hand or voice, not by a grid: swing leaves it alone. */
        boolean free() { return curve != null; }

        Note copy() {
            Note n = new Note(at, len, key, vel);
            n.chance = chance; n.roll = roll; n.ramp = ramp; n.turn = turn; n.of = of; n.bend = bend; n.curve = curve;
            return n;
        }

        @Override public int compareTo(Note o) { return at != o.at ? Integer.compare(at, o.at) : Integer.compare(key, o.key); }
    }

    /** A control that moves with a clip: one value per step, NaN where it stays at the track's own setting. */
    static final class Lane {
        final int param;
        final float[] v = new float[MAX_STEPS];
        /** Glides between values instead of jumping. */
        volatile boolean smooth;

        Lane(int param) { this.param = param; Arrays.fill(v, Float.NaN); }

        Lane copy() { Lane l = new Lane(param); System.arraycopy(v, 0, l.v, 0, v.length); l.smooth = smooth; return l; }
    }

    static final class Clip {
        /** Length in steps, 1 to MAX_STEPS. Tracks may differ. */
        volatile int steps = 16;
        /** Speed: index into SPEEDS. */
        volatile int speed = 2;
        /** Sorted by start. Replace the array to change it. */
        volatile Note[] notes = new Note[0];
        volatile Lane[] lanes = new Lane[0];
        /** When false, changing the scene's chords leaves this clip alone. */
        volatile boolean follow = true;

        Clip() {}

        Clip(int steps) { this.steps = steps; }

        Clip copy() {
            Clip c = new Clip(steps);
            c.speed = speed;
            c.follow = follow;
            Note[] n = notes;
            Note[] m = new Note[n.length];
            for (int i = 0; i < n.length; i++) m[i] = n[i].copy();
            c.notes = m;
            Lane[] a = lanes;
            Lane[] b = new Lane[a.length];
            for (int i = 0; i < a.length; i++) b[i] = a[i].copy();
            c.lanes = b;
            return c;
        }

        void add(Note n) {
            Note[] m = Arrays.copyOf(notes, notes.length + 1);
            m[m.length - 1] = n;
            Arrays.sort(m);
            notes = m;
        }

        void remove(Note n) {
            List<Note> l = new ArrayList<>(Arrays.asList(notes));
            l.remove(n);
            notes = l.toArray(new Note[0]);
        }

        void replace(Note was, Note now) {
            Note[] m = notes.clone();
            for (int i = 0; i < m.length; i++) if (m[i] == was) m[i] = now;
            Arrays.sort(m);
            notes = m;
        }

        void set(List<Note> l) {
            Note[] m = l.toArray(new Note[0]);
            Arrays.sort(m);
            notes = m;
        }

        Lane lane(int param) {
            for (Lane l : lanes) if (l.param == param) return l;
            return null;
        }

        Lane need(int param) {
            Lane l = lane(param);
            if (l != null) return l;
            l = new Lane(param);
            Lane[] a = Arrays.copyOf(lanes, lanes.length + 1);
            a[a.length - 1] = l;
            lanes = a;
            return l;
        }

        void dropLane(int param) {
            List<Lane> l = new ArrayList<>();
            for (Lane x : lanes) if (x.param != param) l.add(x);
            lanes = l.toArray(new Lane[0]);
        }

        /** Makes the clip longer by repeating it, or shorter by hiding the end. */
        void resize(int to) {
            to = Math.max(1, Math.min(MAX_STEPS, to));
            int from = steps;
            if (to > from) {
                List<Note> l = new ArrayList<>();
                for (Note n : notes) {
                    if (n.at >= from * TICKS) continue;
                    for (int k = 0; n.at + k * from * TICKS < to * TICKS; k++) {
                        Note m = n.copy();
                        m.at += k * from * TICKS;
                        l.add(m);
                    }
                }
                set(l);
                for (Lane a : lanes) for (int s = from; s < to; s++) a.v[s] = a.v[s % from];
            }
            steps = to;
        }
    }

    static final float[] SPEEDS = {0.25f, 0.5f, 1, 4 / 3f, 1.5f, 2, 4};
    static { if (SPEEDS[2] != 1) throw new AssertionError(); }
    static final String[] SPEED_NAMES = {"Quarter speed", "Half speed", "Normal", "Triplet", "One and a half", "Double", "Four times"};

    /** One wire of the modulation matrix. */
    static final class Mod {
        static final int NONE = 0, ENV2 = 1, ENV3 = 2, LFO1 = 3, LFO2 = 4, LFO3 = 5, LFO4 = 6, VELOCITY = 7, KEY = 8, RANDOM = 9, SLIDE = 10,
                MACRO1 = 11, MACRO2 = 12, MACRO3 = 13, MACRO4 = 14, ENV1 = 15;
        static final String[] SOURCES = {"None", "Filter envelope", "Extra envelope", "LFO 1", "LFO 2", "LFO 3", "LFO 4", "Velocity", "Key", "Random",
            "Finger slide", "Macro 1", "Macro 2", "Macro 3", "Macro 4", "Amp envelope"};
        /** Target that bends the pitch of the whole voice: amount 1 is 48 semitones. */
        static final int PITCH = 1000;
        int source, target;
        /** -1 to 1, added to the stored value of the target. Whole-number targets move by amount times their range. */
        float amount;

        Mod(int source, int target, float amount) { this.source = source; this.target = target; this.amount = amount; }
    }

    static final int MAX_MODS = 16;

    /** What each track is for. The music maker and the icons use it. */
    static final int DRUMS = 0, BASS = 1, CHORDS = 2, MELODY = 3, ARP = 4, TEXTURE = 5, ROLES = 6;
    static final String[] ROLE_NAMES = {"Drums", "Bass", "Chords", "Melody", "Arp", "Texture"};

    static final class Track {
        volatile int role;
        volatile String name = "";
        /** Name of the loaded sound, and names of its four macros. */
        volatile String patch = "";
        String[] macros = {"Macro 1", "Macro 2", "Macro 3", "Macro 4"};
        /** Every control: see {@link Params}. */
        float[] p = Params.fresh();
        /** Where a sliding finger holds the first macro for now, or NaN. Heard, never saved. */
        volatile float push = Float.NaN;
        volatile Mod[] mods = new Mod[0];
        /** Drawn LFO shapes, DRAW points each, 0 to 1. */
        final float[][] drawn = new float[Params.LFOS][DRAW];
        /** Order in which the effects run. */
        volatile int[] order = {0, 1, 2, 3, 4, 5, 6, 7};
        volatile boolean mute, solo;
        /** Drums: one bit for every pad that is muted. */
        volatile int off;
        /** One clip per scene, or null. */
        final Clip[] clips = new Clip[SCENES];
        /** Timeline, sorted, never overlapping. Replace to change. */
        volatile Block[] song = new Block[0];

        Track(int role) {
            this.role = role;
            name = ROLE_NAMES[role];
            for (float[] d : drawn) for (int i = 0; i < DRAW; i++) d[i] = 1 - i / (DRAW - 1f);
        }

        boolean drums() { return role == DRUMS; }

        /** Block covering a bar, or null. */
        Block at(int bar) {
            for (Block b : song) if (bar >= b.bar && bar < b.bar + b.bars) return b;
            return null;
        }

        /** Puts a clip on the timeline and trims whatever was there. scene -1 clears. */
        void put(int bar, int bars, int scene) {
            List<Block> l = new ArrayList<>();
            int end = bar + bars;
            for (Block b : song) {
                int e = b.bar + b.bars;
                if (e <= bar || b.bar >= end) { l.add(b); continue; }
                if (b.bar < bar) l.add(new Block(b.bar, bar - b.bar, b.scene, b.shift));
                if (e > end) l.add(new Block(end, e - end, b.scene, b.shift + end - b.bar));
            }
            if (scene >= 0) l.add(new Block(bar, bars, scene, 0));
            Block[] a = l.toArray(new Block[0]);
            Arrays.sort(a);
            song = a;
        }
    }

    static final int DRAW = 32;

    /** A clip placed in the song. shift: bars of the clip already gone by when it starts. Fixed once made. */
    static final class Block implements Comparable<Block> {
        final int bar, bars, scene, shift;
        Block(int bar, int bars, int scene, int shift) { this.bar = bar; this.bars = bars; this.scene = scene; this.shift = shift; }
        @Override public int compareTo(Block o) { return Integer.compare(bar, o.bar); }
    }

    /** A chord held for some steps. root is 0 for C to 11 for B; type indexes {@link Theory#CHORDS}. */
    static final class Chord {
        final int root, type, steps;
        Chord(int root, int type, int steps) { this.root = root; this.type = type; this.steps = steps; }
    }

    static final class Scene {
        volatile String name = "";
        /** Chords that loop under the scene. May be empty. */
        volatile Chord[] chords = new Chord[0];

        Chord at(int step) {
            Chord[] c = chords;
            int total = 0;
            for (Chord x : c) total += x.steps;
            if (total == 0) return null;
            step = (step % total + total) % total;
            for (Chord x : c) { if (step < x.steps) return x; step -= x.steps; }
            return null;
        }
    }

    /** A control drawn along the song. track -1 is the master. One value per beat, NaN where nothing is drawn. */
    static final class Curve {
        final int track, param;
        volatile float[] v;
        Curve(int track, int param, float[] v) { this.track = track; this.param = param; this.v = v; }
    }

    /** A name on the timeline, such as Intro or Drop. */
    static final class Mark {
        final int bar; final String name;
        Mark(int bar, String name) { this.bar = bar; this.name = name; }
    }

    volatile String title = "Untitled";
    volatile int style;
    volatile int bpm = 120, key = 9, scale = 1;
    /** Cents away from equal temperament for C to B. */
    final float[] tuning = new float[12];
    volatile Track[] tracks = new Track[0];
    final Scene[] scenes = new Scene[SCENES];
    float[] master = Params.MASTER_START.clone();
    volatile Curve[] curves = new Curve[0];
    volatile Mark[] marks = new Mark[0];

    Project() { for (int i = 0; i < SCENES; i++) scenes[i] = new Scene(); }

    Track addTrack(int role) {
        if (tracks.length >= MAX_TRACKS) return null;
        Track t = new Track(role);
        Track[] a = Arrays.copyOf(tracks, tracks.length + 1);
        a[a.length - 1] = t;
        tracks = a;
        return t;
    }

    boolean audible(int t) {
        Track[] a = tracks;
        if (t >= a.length || a[t].mute) return false;
        for (Track x : a) if (x.solo) return a[t].solo;
        return true;
    }

    /** Scenes in use: one more than the last scene that holds anything. */
    int sceneCount() {
        int n = 0;
        for (int s = 0; s < SCENES; s++) {
            if (scenes[s].chords.length > 0 || !scenes[s].name.isEmpty()) n = s + 1;
            for (Track t : tracks) if (t.clips[s] != null) n = s + 1;
        }
        return n;
    }

    /** Steps until every clip of a scene has come round, rounded up to whole bars. */
    int sceneSteps(int s) {
        int n = 16;
        for (Track t : tracks) {
            Clip c = t.clips[s];
            if (c != null) n = Math.max(n, (int) Math.ceil(c.steps / SPEEDS[c.speed]));
        }
        int chords = 0;
        for (Chord c : scenes[s].chords) chords += c.steps;
        return (Math.max(n, chords) + 15) / 16 * 16;
    }

    int songBars() {
        int n = 0;
        for (Track t : tracks) for (Block b : t.song) n = Math.max(n, b.bar + b.bars);
        return n;
    }

    // ---- saving ----

    private static JSONArray floats(float[] f, int from, int to) throws JSONException {
        JSONArray a = new JSONArray();
        for (int i = from; i < to; i++) a.put(Float.isNaN(f[i]) ? -9 : Math.round(f[i] * 10000) / 10000.0);
        return a;
    }

    private static final int[] NOTE_REST = {0, 0, 0, 0, 100, 1, 0, 1, 1, 0};

    static JSONObject clip(Clip c) throws JSONException {
        JSONArray ns = new JSONArray();
        for (Note n : c.notes) {
            int[] v = {n.at, n.len, n.key, n.vel, n.chance, n.roll, n.ramp, n.turn, n.of, n.bend};
            int last = 4;
            for (int i = 4; i < v.length; i++) if (v[i] != NOTE_REST[i] || n.curve != null) last = i + 1;
            JSONArray a = new JSONArray();
            for (int i = 0; i < last; i++) a.put(v[i]);
            if (n.curve != null) for (byte b : n.curve) a.put(b);
            ns.put(a);
        }
        JSONArray ls = new JSONArray();
        for (Lane l : c.lanes) ls.put(new JSONObject().put("p", l.param).put("s", l.smooth).put("v", floats(l.v, 0, c.steps)));
        return new JSONObject().put("n", c.steps).put("sp", c.speed).put("f", c.follow).put("notes", ns).put("lanes", ls);
    }

    static Clip clip(JSONObject o) throws JSONException {
        Clip c = new Clip(range(o.getInt("n"), 1, MAX_STEPS));
        c.speed = range(o.optInt("sp", 2), 0, SPEEDS.length - 1);
        c.follow = o.optBoolean("f", true);
        JSONArray ns = o.getJSONArray("notes");
        Note[] notes = new Note[Math.min(ns.length(), 4000)];
        for (int i = 0; i < notes.length; i++) {
            JSONArray a = ns.getJSONArray(i);
            Note n = notes[i] = new Note(range(a.getInt(0), 0, MAX_STEPS * TICKS), range(a.getInt(1), 1, MAX_STEPS * TICKS), range(a.getInt(2), 0, 127),
                    range(a.getInt(3), 1, 100));
            n.chance = range(a.optInt(4, 100), 0, 100);
            n.roll = range(a.optInt(5, 1), 1, 16);
            n.ramp = range(a.optInt(6, 0), -100, 100);
            n.of = range(a.optInt(8, 1), 1, 8);
            n.turn = range(a.optInt(7, 1), 1, n.of);
            n.bend = range(a.optInt(9, 0), -24, 24);
            if (a.length() < 12) continue;
            n.curve = new byte[Math.min(Note.CURVE, a.length() - 10)];
            for (int k = 0; k < n.curve.length; k++) n.curve[k] = (byte) range(a.optInt(10 + k), -100, 100);
        }
        Arrays.sort(notes);
        c.notes = notes;
        JSONArray ls = o.optJSONArray("lanes");
        for (int i = 0; ls != null && i < ls.length(); i++) {
            JSONObject j = ls.getJSONObject(i);
            int id = j.getInt("p");
            if (id < 0 || id >= Params.COUNT) continue;
            Lane l = c.need(id);
            l.smooth = j.optBoolean("s");
            JSONArray v = j.getJSONArray("v");
            for (int s = 0; s < Math.min(v.length(), MAX_STEPS); s++) {
                float x = (float) v.getDouble(s);
                l.v[s] = x < -8 ? Float.NaN : Params.clamp(id, x);
            }
        }
        return c;
    }

    /** The sound of a track: synth, macros, wires, drawn shapes and effects. Also the format of saved user sounds. */
    static JSONObject sound(Track t) throws JSONException {
        JSONObject o = new JSONObject().put("patch", t.patch).put("role", t.role).put("p", floats(t.p, 0, Params.PATCH_END));
        if (t.drums()) o.put("pads", floats(t.p, Params.PAD, Params.PAD_END));
        else if (Samples.of(t) > 0) o.put("rec", floats(t.p, Params.REC, Params.REC + Params.REC_SIZE));
        JSONArray ms = new JSONArray();
        for (Mod m : t.mods) ms.put(m.source).put(m.target).put(Math.round(m.amount * 10000) / 10000.0);
        JSONArray ds = new JSONArray(), names = new JSONArray(), order = new JSONArray();
        for (float[] d : t.drawn) ds.put(floats(d, 0, DRAW));
        for (String s : t.macros) names.put(s);
        for (int i : t.order) order.put(i);
        return o.put("mods", ms).put("drawn", ds).put("macros", names).put("order", order);
    }

    static void sound(JSONObject o, Track t) throws JSONException {
        t.patch = Patches.current(shorter(o.optString("patch", ""), 60));
        float[] p = t.p.clone();
        JSONArray a = o.getJSONArray("p");
        for (int i = 0; i < Math.min(a.length(), Params.PATCH_END); i++) p[i] = Params.clamp(i, (float) a.getDouble(i));
        JSONArray pads = o.optJSONArray("pads");
        for (int i = 0; pads != null && i < Math.min(pads.length(), Params.PAD_END - Params.PAD); i++) {
            p[Params.PAD + i] = Params.clamp(Params.PAD + i, (float) pads.getDouble(i));
        }
        JSONArray rec = o.optJSONArray("rec");
        for (int i = 0; i < Params.REC_SIZE; i++) {
            int id = Params.REC + i;
            p[id] = rec == null || i >= rec.length() ? Params.START[id] : Params.clamp(id, (float) rec.getDouble(i));
        }
        t.p = p;
        JSONArray ms = o.optJSONArray("mods");
        List<Mod> mods = new ArrayList<>();
        for (int i = 0; ms != null && i + 2 < ms.length() && mods.size() < MAX_MODS; i += 3) {
            int target = ms.getInt(i + 1);
            if (target != Mod.PITCH && (target < 0 || target >= Params.PATCH_END)) continue;
            mods.add(new Mod(range(ms.getInt(i), 0, Mod.SOURCES.length - 1), target, (float) Math.max(-1, Math.min(1, ms.getDouble(i + 2)))));
        }
        t.mods = mods.toArray(new Mod[0]);
        JSONArray ds = o.optJSONArray("drawn");
        for (int l = 0; ds != null && l < Math.min(ds.length(), Params.LFOS); l++) {
            JSONArray d = ds.getJSONArray(l);
            for (int i = 0; i < Math.min(d.length(), DRAW); i++) t.drawn[l][i] = (float) Math.max(0, Math.min(1, d.getDouble(i)));
        }
        JSONArray names = o.optJSONArray("macros");
        String[] m = t.macros.clone();
        for (int i = 0; names != null && i < Math.min(names.length(), m.length); i++) m[i] = shorter(names.getString(i), 40);
        t.macros = m;
        JSONArray order = o.optJSONArray("order");
        if (order != null && order.length() == Params.FX_COUNT) {
            int[] w = new int[Params.FX_COUNT];
            int seen = 0;
            for (int i = 0; i < w.length; i++) { w[i] = range(order.getInt(i), 0, Params.FX_COUNT - 1); seen |= 1 << w[i]; }
            if (seen == (1 << Params.FX_COUNT) - 1) t.order = w;
        }
    }

    String save() {
        try {
            JSONObject o = new JSONObject().put("v", 4).put("title", title).put("style", style).put("bpm", bpm).put("key", key).put("scale", scale)
                    .put("tuning", floats(tuning, 0, 12)).put("master", floats(master, 0, master.length));
            JSONArray ts = new JSONArray();
            for (Track t : tracks) {
                JSONObject j = new JSONObject().put("role", t.role).put("name", t.name).put("sound", sound(t))
                        .put("mix", floats(t.p, Params.PATCH_END, Params.PAD)).put("m", t.mute).put("s", t.solo);
                if (t.off != 0) j.put("off", t.off);
                JSONObject cs = new JSONObject();
                for (int s = 0; s < SCENES; s++) if (t.clips[s] != null) cs.put("" + s, clip(t.clips[s]));
                JSONArray song = new JSONArray();
                for (Block b : t.song) song.put(b.bar).put(b.bars).put(b.scene).put(b.shift);
                ts.put(j.put("clips", cs).put("song", song));
            }
            JSONArray sc = new JSONArray(), cv = new JSONArray(), mk = new JSONArray();
            for (Scene s : scenes) {
                JSONArray c = new JSONArray();
                for (Chord x : s.chords) c.put(x.root).put(x.type).put(x.steps);
                sc.put(new JSONObject().put("name", s.name).put("chords", c));
            }
            for (Curve c : curves) cv.put(new JSONObject().put("t", c.track).put("p", c.param).put("v", floats(c.v, 0, c.v.length)));
            for (Mark m : marks) mk.put(new JSONObject().put("bar", m.bar).put("name", m.name));
            return o.put("tracks", ts).put("scenes", sc).put("curves", cv).put("marks", mk).toString();
        } catch (JSONException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Reads this format, and beats made by versions 1 and 2. */
    static Project load(String text) throws JSONException {
        JSONObject o = new JSONObject(text);
        if (o.getInt("v") < 4) return Migrate.old(o);
        Project p = new Project();
        p.title = shorter(o.optString("title", "Untitled"), 60);
        p.style = o.optInt("style");
        p.bpm = range(o.getInt("bpm"), MIN_BPM, MAX_BPM);
        p.key = range(o.optInt("key"), 0, 11);
        p.scale = range(o.optInt("scale", 1), 0, Theory.SCALES.length - 1);
        JSONArray a = o.optJSONArray("tuning");
        for (int i = 0; a != null && i < Math.min(12, a.length()); i++) p.tuning[i] = (float) Math.max(-100, Math.min(100, number(a, i, 0)));
        a = o.getJSONArray("master");
        for (int i = 0; i < Math.min(a.length(), p.master.length); i++) {
            p.master[i] = (float) Math.max(0, Math.min(i == Params.M_ECHO_TIME ? Params.DIVISION.length - 1 : 1, number(a, i, Params.MASTER_START[i])));
        }
        JSONArray ts = o.getJSONArray("tracks"), sc = o.getJSONArray("scenes"), cv = o.optJSONArray("curves"), mk = o.optJSONArray("marks");
        for (int i = 0; i < Math.min(ts.length(), MAX_TRACKS); i++) {
            JSONObject j = ts.getJSONObject(i);
            Track t = p.addTrack(range(j.getInt("role"), 0, ROLES - 1));
            t.name = shorter(j.optString("name", t.name), 40);
            t.mute = j.optBoolean("m");
            t.solo = j.optBoolean("s");
            t.off = j.optInt("off") & (1 << Params.PADS) - 1;
            sound(j.getJSONObject("sound"), t);
            a = j.getJSONArray("mix");
            for (int k = 0; k < Math.min(a.length(), Params.PAD - Params.PATCH_END); k++) {
                t.p[Params.PATCH_END + k] = Params.clamp(Params.PATCH_END + k, (float) a.getDouble(k));
            }
            JSONObject cs = j.getJSONObject("clips");
            for (int s = 0; s < SCENES; s++) if (cs.has("" + s)) t.clips[s] = clip(cs.getJSONObject("" + s));
            a = j.getJSONArray("song");
            for (int k = 0; k + 3 < a.length(); k += 4) {
                int bar = range(a.getInt(k), 0, MAX_BARS - 1);
                t.put(bar, range(a.getInt(k + 1), 1, MAX_BARS - bar), range(a.getInt(k + 2), 0, SCENES - 1));
                Block[] b = t.song.clone();
                for (int q = 0; q < b.length; q++) if (b[q].bar == bar) b[q] = new Block(bar, b[q].bars, b[q].scene, Math.max(0, a.getInt(k + 3)));
                t.song = b;
            }
        }
        for (int s = 0; s < Math.min(SCENES, sc.length()); s++) {
            JSONObject j = sc.getJSONObject(s);
            p.scenes[s].name = shorter(j.optString("name", ""), 40);
            a = j.getJSONArray("chords");
            Chord[] c = new Chord[Math.min(128, a.length() / 3)];
            for (int k = 0; k < c.length; k++) {
                c[k] = new Chord(range(a.getInt(k * 3), 0, 11), range(a.getInt(k * 3 + 1), 0, Theory.CHORDS.length - 1), range(a.getInt(k * 3 + 2), 1, 64));
            }
            p.scenes[s].chords = c;
        }
        List<Curve> curves = new ArrayList<>();
        for (int i = 0; cv != null && i < cv.length(); i++) {
            JSONObject j = cv.getJSONObject(i);
            int t = j.getInt("t"), id = j.getInt("p");
            if (t >= p.tracks.length || id < 0 || id >= (t < 0 ? Params.MASTER_COUNT : Params.COUNT)) continue;
            a = j.getJSONArray("v");
            float[] v = new float[Math.min(a.length(), MAX_BARS * 4)];
            for (int k = 0; k < v.length; k++) { float x = (float) number(a, k, -9); v[k] = x < -8 ? Float.NaN : t >= 0 ? Params.clamp(id, x) : Math.max(0, Math.min(id == Params.M_ECHO_TIME ? Params.DIVISION.length - 1 : 1, x)); }
            curves.add(new Curve(t, id, v));
        }
        p.curves = curves.toArray(new Curve[0]);
        Mark[] marks = new Mark[mk == null ? 0 : Math.min(MAX_BARS, mk.length())];
        for (int i = 0; i < marks.length; i++) marks[i] = new Mark(range(mk.getJSONObject(i).getInt("bar"), 0, MAX_BARS - 1), shorter(mk.getJSONObject(i).getString("name"), 40));
        p.marks = marks;
        return p;
    }

    /** A song file may hold anything, so nothing in it may be longer than the pages expect. */
    private static String shorter(String s, int most) { return s.length() > most ? s.substring(0, most) : s; }

    /** A number that is really one. */
    private static double number(JSONArray a, int i, double otherwise) throws JSONException { double x = a.getDouble(i); return Double.isNaN(x) || Double.isInfinite(x) ? otherwise : x; }

    static int range(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
