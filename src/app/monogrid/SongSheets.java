package app.monogrid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Changes to scenes, tracks and bars that touch many parts of a project at once. No drawing here. */
final class SongEdit {
    private SongEdit() {}

    static String scene(Project p, int s) { String n = p.scenes[s].name; return n.isEmpty() ? "Scene " + (s + 1) : n; }

    static String letter(int s) { return "" + (char) ('A' + s); }

    /** Bars one pass of a clip takes, rounded up. */
    static int bars(Project.Clip c) { return Math.max(1, (int) Math.ceil(c.steps / Project.SPEEDS[c.speed] / 16 - 1e-3)); }

    static String length(Project.Clip c) {
        float n = c.steps / Project.SPEEDS[c.speed] / 16;
        if (n == 0.5f) return "half a bar";
        if (n == 1) return "1 bar";
        return n == Math.round(n) ? Math.round(n) + " bars" : c.steps + " steps";
    }

    /** A name nobody else has: "Drop", then "Drop 2". */
    static String unique(String name, List<String> taken) {
        if (!taken.contains(name)) return name;
        for (int i = 2; ; i++) if (!taken.contains(name + " " + i)) return name + " " + i;
    }

    static List<String> sceneNames(Project p, int but) {
        List<String> l = new ArrayList<>();
        for (int s = 0; s < Project.SCENES; s++) if (s != but) l.add(p.scenes[s].name);
        return l;
    }

    static List<String> trackNames(Project p) {
        List<String> l = new ArrayList<>();
        for (Project.Track t : p.tracks) l.add(t.name);
        return l;
    }

    // ---- scenes ----

    /** Puts scenes in another order. from[new place] is the old place, or -1 for an empty scene. Whatever is left out is gone. */
    static void scenes(StudioView v, int[] from) {
        Project p = v.project();
        Engine e = v.s.engine;
        int n = Project.SCENES;
        int[] to = new int[n];
        Arrays.fill(to, -1);
        for (int i = 0; i < n; i++) if (from[i] >= 0) to[from[i]] = i;
        Project.Scene[] was = p.scenes.clone();
        for (int i = 0; i < n; i++) p.scenes[i] = from[i] < 0 ? new Project.Scene() : was[from[i]];
        for (int t = 0; t < p.tracks.length; t++) {
            Project.Track k = p.tracks[t];
            int now = e.sceneOf(t), next = e.queuedOf(t);
            Project.Clip[] c = k.clips.clone();
            for (int i = 0; i < n; i++) k.clips[i] = from[i] < 0 ? null : c[from[i]];
            List<Project.Block> l = new ArrayList<>();
            for (Project.Block b : k.song) if (to[b.scene] >= 0) l.add(new Project.Block(b.bar, b.bars, to[b.scene], b.shift));
            k.song = l.toArray(new Project.Block[0]);
            if (next >= 0) { if (to[next] != next) e.launch(t, to[next]); }
            else if (now >= 0 && to[now] != now) e.launch(t, to[now]);
        }
        if (to[v.scene] >= 0) v.scene = to[v.scene];
    }

    /** Makes room for a new scene behind one. Returns its place, or -1 when all are taken. */
    static int insert(StudioView v, int after) {
        int count = v.project().sceneCount();
        if (count >= Project.SCENES) return -1;
        int at = Math.min(count, after + 1), n = Project.SCENES;
        int[] from = new int[n];
        for (int i = 0; i < n; i++) from[i] = i < at ? i : i == at ? -1 : i - 1;
        scenes(v, from);
        return at;
    }

    /** Swaps two scenes. */
    static void swap(StudioView v, int a, int b) {
        int[] from = new int[Project.SCENES];
        for (int i = 0; i < from.length; i++) from[i] = i == a ? b : i == b ? a : i;
        scenes(v, from);
    }

    static void deleteScene(StudioView v, int s) {
        int n = Project.SCENES;
        int[] from = new int[n];
        for (int i = 0; i < n; i++) from[i] = i < s ? i : i + 1 < n ? i + 1 : -1;
        int was = v.scene;
        scenes(v, from);
        v.scene = Math.max(0, was > s || was == s && s >= v.project().sceneCount() ? was - 1 : was);
    }

    /** Gives a scene chords if it has none: those of the scene before it, or fresh ones. */
    static void chords(Random r, Project p, int s) {
        if (Theory.total(p.scenes[s].chords) > 0) return;
        for (Project.Track t : p.tracks) if (!t.drums() && t.clips[s] != null && t.clips[s].notes.length > 0) return;
        for (int i = s - 1; i >= 0; i--) if (Theory.total(p.scenes[i].chords) > 0) { p.scenes[s].chords = p.scenes[i].chords.clone(); return; }
        p.scenes[s].chords = Maker.progression(r, p.style, p.key, p.scale, 0.2f);
    }

    // ---- clips ----

    static Maker.Feel feel(Random r) { return new Maker.Feel(.4f + .4f * r.nextFloat(), .35f + .35f * r.nextFloat(), .15f + .35f * r.nextFloat()); }

    /** Leaves out the least important notes, at least one. Null when only one is left. */
    static Project.Clip simpler(Project.Clip c) {
        if (c.notes.length < 2) return null;
        for (float a = .35f; a < 1.3f; a += .08f) {
            Project.Clip k = Arranger.thin(c.copy(), a);
            if (k.notes.length < c.notes.length) return k;
        }
        Project.Clip k = c.copy();
        k.remove(k.notes[k.notes.length - 1]);
        return k;
    }

    /** Keeps every note and adds some that Maker would play in the gaps. */
    static Project.Clip busier(Random r, Project p, int t, int s) {
        Project.Track k = p.tracks[t];
        Project.Clip c = k.clips[s].copy();
        int T = Project.TICKS, room = Math.max(2, c.notes.length / 3), added = 0;
        for (int go = 0; go < 4 && added < room; go++) {
            Project.Clip more = Maker.make(r, p, t, s, p.style, new Maker.Feel(.95f, .9f, .3f));
            List<Project.Note> l = new ArrayList<>(Arrays.asList(c.notes));
            int last = -999;
            boolean take = false;
            for (int base = 0; base < c.steps * T && more.steps > 0; base += more.steps * T) for (Project.Note n : more.notes) {
                int at = base + n.at;
                if (at >= c.steps * T) continue;
                if (Math.abs(at - last) >= 5) { // a new moment: is it free?
                    last = at;
                    take = added < room && r.nextInt(3) > 0;
                    for (Project.Note o : c.notes) {
                        if (k.drums() ? o.key == n.key && Math.abs(o.at - at) < T - 2 : Math.abs(o.at - at) < T - 2) { take = false; break; }
                    }
                }
                if (!take) continue;
                Project.Note m = n.copy();
                m.at = at;
                m.vel = Project.range(m.vel - 12, 20, 100);
                if (!k.drums()) { // stops before the next note, and the note before stops for it
                    for (int i = 0; i < l.size(); i++) {
                        Project.Note o = l.get(i);
                        if (o.at > at + 4) m.len = Math.min(m.len, o.at - at);
                        else if (o.at < at - 4 && o.at + o.len > at && k.role != Project.CHORDS && k.role != Project.TEXTURE) { Project.Note q = o.copy(); q.len = at - o.at; l.set(i, q); }
                    }
                }
                l.add(m);
                added++;
            }
            c.set(l);
        }
        return added == 0 ? Maker.vary(r, p, t, s, .5f) : Maker.tidy(c, k.drums());
    }

    // ---- tracks ----

    static Project.Track copy(Project.Track t) {
        Project.Track k = new Project.Track(t.role);
        k.name = t.name;
        sound(t, k);
        k.mute = t.mute;
        k.off = t.off;
        for (int s = 0; s < Project.SCENES; s++) if (t.clips[s] != null) k.clips[s] = t.clips[s].copy();
        k.song = t.song;
        return k;
    }

    /** Copies the sound and mixer settings of one track to another. */
    static void sound(Project.Track from, Project.Track to) {
        to.patch = from.patch;
        to.macros = from.macros.clone();
        to.p = from.p.clone();
        Project.Mod[] m = new Project.Mod[from.mods.length];
        for (int i = 0; i < m.length; i++) m[i] = new Project.Mod(from.mods[i].source, from.mods[i].target, from.mods[i].amount);
        to.mods = m;
        for (int i = 0; i < from.drawn.length; i++) System.arraycopy(from.drawn[i], 0, to.drawn[i], 0, Project.DRAW);
        to.order = from.order.clone();
    }

    /** Puts tracks in another order; the same number twice makes a copy, one left out is gone. */
    static void tracks(StudioView v, int[] from) {
        Project p = v.project();
        Engine e = v.s.engine;
        int n = from.length;
        int[] scene = new int[p.tracks.length], to = new int[p.tracks.length];
        for (int i = 0; i < scene.length; i++) { scene[i] = e.queuedOf(i) == -2 ? e.sceneOf(i) : e.queuedOf(i); to[i] = -1; }
        Project.Track[] a = new Project.Track[n];
        for (int i = 0; i < n; i++) {
            Project.Track t = p.tracks[from[i]];
            if (to[from[i]] >= 0) { t = copy(t); t.name = unique(t.name, trackNames(p)); } else to[from[i]] = i;
            a[i] = t;
        }
        List<Project.Curve> c = new ArrayList<>();
        for (Project.Curve k : p.curves) if (k.track < 0) c.add(k); else if (to[k.track] >= 0) c.add(new Project.Curve(to[k.track], k.param, k.v));
        p.curves = c.toArray(new Project.Curve[0]);
        p.tracks = a;
        for (int i = 0; i < Project.MAX_TRACKS; i++) {
            int s = i < n ? scene[from[i]] : -1;
            if (e.sceneOf(i) != s || e.queuedOf(i) != -2) e.launch(i, s);
        }
        if (v.track < to.length && to[v.track] >= 0) v.track = to[v.track];
        else v.track = Math.max(0, Math.min(n - 1, v.track));
    }

    /** Gives a track a sound that suits its role and the style of the song, unlike those already there. */
    static void fit(Random r, Project p, Project.Track t) {
        for (int go = 0; go < 3; go++) for (Project.Track k : Styles.make(p.style, r.nextInt(10000)).tracks) {
            if (k.role != t.role) continue;
            boolean used = false;
            for (Project.Track o : p.tracks) used |= o != t && o.patch.equals(k.patch);
            if (!used) { sound(k, t); return; }
        }
        t.p = Params.fresh();
        t.mods = new Project.Mod[0];
        if (t.drums()) { Drums.load(t, r.nextInt(Drums.KITS.length)); return; }
        // The style has nothing else for this role: any sound from the categories that suit it.
        String want = Patches.CATEGORIES[Patches.forRole(t.role)[0]];
        List<Integer> l = new ArrayList<>();
        for (int i = 0; i < Patches.NAMES.length; i++) if (Patches.CATEGORY[i].equals(want)) l.add(i);
        Patches.load(t, l.isEmpty() ? 0 : l.get(r.nextInt(l.size())));
    }

    // ---- bars of the timeline ----

    /** Places a block as it is, trimming what was there. */
    static void place(Project.Track t, Project.Block b) {
        t.put(b.bar, b.bars, b.scene);
        Project.Block[] a = t.song.clone();
        for (int i = 0; i < a.length; i++) if (a[i].bar == b.bar) a[i] = b;
        t.song = a;
    }

    private static void slice(Project.Block[] song, int from, int to, int by, List<Project.Block> into) {
        for (Project.Block b : song) {
            int l = Math.max(from, b.bar), r = Math.min(to, b.bar + b.bars);
            if (r > l) into.add(new Project.Block(l + by, r - l, b.scene, b.shift + l - b.bar));
        }
    }

    static final int CUT = 0, GAP = 1, REPEAT = 2;

    /** Removes bars, puts silence before them or plays them twice, moving everything behind along. Returns false when the song would get too long. */
    static boolean bars(Project p, int what, int from, int to) {
        int n = to - from, all = Project.MAX_BARS;
        if (what != CUT && Math.max(p.songBars(), to) + n > all) return false;
        // Pieces of the old song in their new order: from, to, how far they move.
        int[][] parts = what == CUT ? new int[][]{{0, from, 0}, {to, all, -n}} : what == GAP ? new int[][]{{0, from, 0}, {from, all, n}}
                : new int[][]{{0, to, 0}, {from, to, n}, {to, all, n}};
        for (Project.Track t : p.tracks) {
            List<Project.Block> l = new ArrayList<>();
            for (int[] q : parts) slice(t.song, q[0], q[1], q[2], l);
            Project.Block[] a = l.toArray(new Project.Block[0]);
            Arrays.sort(a);
            t.song = a;
        }
        List<Project.Mark> marks = new ArrayList<>();
        for (int i = 0; i < parts.length; i++) for (Project.Mark m : p.marks) {
            if (what == REPEAT && i == 1 && m.bar != from) continue;
            if (m.bar >= parts[i][0] && m.bar < parts[i][1]) marks.add(new Project.Mark(m.bar + parts[i][2], m.name));
        }
        p.marks = marks.toArray(new Project.Mark[0]);
        Project.Curve[] c = p.curves.clone();
        for (int i = 0; i < c.length; i++) {
            float[] was = c[i].v, now = new float[Math.min(all * 4, Math.max(0, was.length + (what == CUT ? -Math.min(was.length, to * 4) + Math.min(was.length, from * 4) : n * 4)))];
            Arrays.fill(now, Float.NaN);
            for (int[] q : parts) for (int b = q[0] * 4; b < Math.min(was.length, q[1] * 4); b++) if (b + q[2] * 4 < now.length) now[b + q[2] * 4] = was[b];
            c[i] = new Project.Curve(c[i].track, c[i].param, now);
        }
        p.curves = c;
        return true;
    }

    static void mark(Project p, int bar, String name) {
        List<Project.Mark> l = new ArrayList<>();
        for (Project.Mark m : p.marks) if (m.bar != bar) l.add(m);
        if (name != null) l.add(new Project.Mark(bar, name));
        java.util.Collections.sort(l, new java.util.Comparator<Project.Mark>() {
            @Override public int compare(Project.Mark a, Project.Mark b) { return Integer.compare(a.bar, b.bar); }
        });
        p.marks = l.toArray(new Project.Mark[0]);
    }

    // ---- small pictures of notes ----

    private static float[] lines = new float[1024];

    /**
     * Draws a clip's notes into a box. from and steps say which part of the endlessly repeated clip fills the width, in its own steps;
     * nothing is drawn left of vl or right of vr.
     */
    static void notes(Ui u, Project.Clip c, boolean drums, float l, float t, float r, float b, int color, double from, double steps, float vl, float vr) {
        Project.Note[] ns = c.notes;
        if (ns.length == 0 || steps <= 0) return;
        int low = 127, high = 0;
        for (Project.Note n : ns) { low = Math.min(low, n.key); high = Math.max(high, n.key); }
        if (drums) { low = 0; high = 7; }
        else if (high - low < 8) { int mid = (low + high) / 2; low = mid - 4; high = mid + 4; }
        float px = (float) ((r - l) / steps), h = b - t, w = Math.max(1.4f, Math.min(drums ? 2.6f : 3.2f, h / (high - low + 1) * 0.9f)), span = h - w;
        int n = 0;
        double end = from + steps;
        for (double base = Math.floor(from / c.steps) * c.steps; base < end; base += c.steps) {
            if (l + (base + c.steps - from) * px < vl) continue;
            if (l + (base - from) * px > vr) break;
            for (Project.Note k : ns) {
                double at = base + k.at / (double) Project.TICKS;
                if (k.at >= c.steps * Project.TICKS) break;
                float x = l + (float) (at - from) * px, z = x + Math.max(1.6f, (drums ? 0.62f : k.len / (float) Project.TICKS) * px - 0.6f);
                if (z <= l || x >= r || z < vl || x > vr) continue;
                if (n + 4 > lines.length) lines = Arrays.copyOf(lines, lines.length * 2);
                float y = t + w / 2 + span * (1 - (k.key - low) / (float) (high - low));
                lines[n++] = Math.max(l, x); lines[n++] = y; lines[n++] = Math.min(r, z); lines[n++] = y;
            }
        }
        u.stroke.setStrokeCap(android.graphics.Paint.Cap.BUTT);
        u.stroke.setColor(color);
        u.stroke.setStrokeWidth(w);
        u.c.drawLines(lines, 0, n, u.stroke);
        u.stroke.setStrokeCap(android.graphics.Paint.Cap.ROUND);
    }
}

/** Everything about one track that is not its sound. */
final class TrackSheet extends Screen {
    private final int t;

    TrackSheet(int t) { this.t = t; }

    private Project.Track k() { Project.Track[] ts = v.project().tracks; return t < ts.length ? ts[t] : NONE; }

    private static final Project.Track NONE = new Project.Track(0);

    @Override String title() { return k().name; }

    @Override boolean stale() { return t >= v.project().tracks.length; }

    @Override float height(float width) { return 58 * 3 + 48 * 5 + 16; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        Project.Track k = k();
        t = u.row(1, 0, l, t, r, Icons.track(k), "Plays the " + Project.ROLE_NAMES[k.role].toLowerCase(java.util.Locale.US), "Steers new ideas for this track", "Change", false);
        t = u.row(2, 0, l, t, r, "wave", "Sound", k.patch.isEmpty() ? "Choose or build one" : "Now: " + k.patch, null, false);
        t = u.row(3, 0, l, t, r, "copy", "Duplicate", "The same sound, clips and timeline", null, false);
        u.row(4, 0, l, t, r, "mute", "Mute", null, null, false);
        u.toggle(4, 0, r - 20, t + 24, k.mute);
        t += 48;
        u.row(5, 0, l, t, r, "solo", "Solo", null, null, false);
        u.toggle(5, 0, r - 20, t + 24, k.solo);
        t += 48;
        t = u.row(6, 0, l, t, r, "edit", "Rename", null, null, false);
        float m = (l + r) / 2;
        boolean up = this.t > 0, down = this.t < v.project().tracks.length - 1;
        u.button(7, -1, l + 16, t + 6, m - 4, t + 42, "Move up", "up", Ui.OUTLINED, up);
        u.button(7, 1, m + 4, t + 6, r - 16, t + 42, "Move down", "down", Ui.OUTLINED, down);
        t += 48;
        u.row(8, 0, l, t, r, "trash", "Delete track", null, null, false);
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (stale()) return;
        final Project p = v.project();
        final Project.Track k = k();
        int n = p.tracks.length;
        if (id == 1) role(k);
        else if (id == 2) { v.closeSheets(); v.select(t, -1); v.go(StudioView.SOUND); }
        else if (id == 3) {
            if (n >= Project.MAX_TRACKS) { v.say("A song holds " + Project.MAX_TRACKS + " tracks"); return; }
            int[] from = new int[n + 1];
            for (int i = 0; i <= n; i++) from[i] = i <= t ? i : i - 1;
            v.s.snapshot();
            SongEdit.tracks(v, from);
            v.track = t + 1;
            v.s.touched();
            v.closeSheet();
            v.sayUndo("Track duplicated");
        } else if (id == 4 || id == 5) { v.s.snapshot(); if (id == 4) k.mute = !k.mute; else k.solo = !k.solo; v.s.touched(); }
        else if (id == 6) v.host.ask("Name of the track", k.name, new StudioView.Answer() {
            @Override public void text(String s) { if (stale()) return; v.s.snapshot(); k().name = s; v.s.touched(); }
        });
        else if (id == 7) {
            if (t + a < 0 || t + a >= n) return;
            int[] from = new int[n];
            for (int i = 0; i < n; i++) from[i] = i == t ? t + a : i == t + a ? t : i;
            v.s.snapshot();
            SongEdit.tracks(v, from);
            v.track = t + a;
            v.s.touched();
            v.closeSheet();
        } else if (id == 8) {
            int[] from = new int[n - 1];
            for (int i = 0; i < n - 1; i++) from[i] = i < t ? i : i + 1;
            v.s.snapshot();
            v.closeSheet();
            SongEdit.tracks(v, from);
            v.s.touched();
            v.sayUndo(k.name + " deleted");
        }
    }

    private void role(final Project.Track k) {
        v.choose("What does it play?", Project.ROLE_NAMES, SongScreen.ROLE_ABOUT, SongScreen.ROLE_ICONS, k.role, new StudioView.Pick() {
            @Override public void picked(int i) {
                if (i == k.role) return;
                v.s.snapshot();
                Project p = v.project();
                boolean other = i == Project.DRUMS || k.drums();
                if (k.name.equals(Project.ROLE_NAMES[k.role])) k.name = Project.ROLE_NAMES[i];
                k.role = i;
                if (other) { // notes and drum hits do not translate: new sound, new clips
                    SongEdit.fit(v.random, p, k);
                    v.s.prepare(p);
                    for (int s = 0; s < Project.SCENES; s++) if (k.clips[s] != null) k.clips[s] = Maker.make(v.random, p, t, s, p.style, SongEdit.feel(v.random));
                }
                v.s.touched();
                if (other) v.sayUndo("New sound and new clips");
            }
        });
    }
}

/** One scene: name, chords, copies, order. */
final class SceneSheet extends Screen {
    private final int s;

    SceneSheet(int s) { this.s = s; }

    @Override String title() { return SongEdit.scene(v.project(), s); }

    @Override float height(float width) { return 58 * 3 + 48 * 3 + 16; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        StringBuilder c = new StringBuilder();
        for (Project.Chord x : v.project().scenes[s].chords) c.append(c.length() > 0 ? "  " : "").append(Theory.name(x));
        t = u.row(1, 0, l, t, r, "chords", "Chords", c.length() == 0 ? "None yet" : c.toString(), null, false);
        t = u.row(2, 0, l, t, r, "magic", "Make next scene", "A new version of this one: a build, a drop, a break", null, false);
        t = u.row(3, 0, l, t, r, "copy", "Duplicate", "An exact copy to change by hand", null, false);
        t = u.row(4, 0, l, t, r, "edit", "Rename", null, null, false);
        float m = (l + r) / 2;
        int last = v.project().sceneCount() - 1;
        u.button(5, -1, l + 16, t + 6, m - 4, t + 42, "Move left", "left", Ui.OUTLINED, s > 0 && s <= last);
        u.button(5, 1, m + 4, t + 6, r - 16, t + 42, "Move right", "right", Ui.OUTLINED, s < last);
        t += 48;
        u.row(6, 0, l, t, r, "trash", "Delete scene", null, null, false);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        final Project p = v.project();
        if (id == 1) { v.closeSheet(); v.open(new ChordSheet(s)); }
        else if (id == 2) { v.closeSheet(); v.select(v.track, s); ((SongScreen) v.pages[StudioView.SONG]).next(); }
        else if (id == 3) {
            if (p.sceneCount() >= Project.SCENES) { v.say("A song holds " + Project.SCENES + " scenes"); return; }
            v.s.snapshot();
            int n = SongEdit.insert(v, s);
            for (Project.Track k : p.tracks) k.clips[n] = k.clips[s] == null ? null : k.clips[s].copy();
            p.scenes[n].chords = p.scenes[s].chords.clone();
            p.scenes[n].name = SongEdit.unique(SongEdit.scene(p, s), SongEdit.sceneNames(p, n));
            v.scene = n;
            v.s.touched();
            v.closeSheet();
            v.sayUndo("Scene duplicated");
        } else if (id == 4) v.host.ask("Name of the scene", SongEdit.scene(p, s), new StudioView.Answer() {
            @Override public void text(String n) { v.s.snapshot(); v.project().scenes[s].name = n; v.s.touched(); }
        });
        else if (id == 5) { v.s.snapshot(); SongEdit.swap(v, s, s + a); v.scene = s + a; v.s.touched(); v.closeSheet(); }
        else if (id == 6) {
            String name = title();
            v.s.snapshot();
            v.closeSheet();
            SongEdit.deleteScene(v, s);
            v.s.touched();
            v.sayUndo(name + " deleted");
        }
    }
}

/** One clip: length, speed, whether it follows the chords. */
final class ClipSheet extends Screen {
    private static final int[] STEPS = {16, 32, 64, 128};
    private final int t, s;

    ClipSheet(int t, int s) { this.t = t; this.s = s; }

    private Project.Clip c() { Project.Track[] a = v.project().tracks; return t < a.length ? a[t].clips[s] : null; }

    @Override String title() { return t < v.project().tracks.length ? v.project().tracks[t].name + ", " + SongEdit.scene(v.project(), s) : ""; }

    @Override float height(float width) { return 28 + 48 + 48 + (follows() ? 58 : 0) + 48 + 48 + 58 + 48 + 12; }

    private boolean follows() { return t < v.project().tracks.length && !v.project().tracks[t].drums(); }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        Project.Clip c = c();
        if (c == null) return;
        int n = -1;
        for (int i = 0; i < STEPS.length; i++) if (c.steps == STEPS[i]) n = i;
        u.heading(n < 0 ? "Length: " + c.steps + " steps" : "Length", l + 20, t);
        t += 28;
        u.segments(1, l + 16, t, r - 16, new String[]{"1 bar", "2 bars", "4 bars", "8 bars"}, n);
        t += 48;
        t = u.row(2, 0, l, t, r, "metronome", "Speed", null, Project.SPEED_NAMES[c.speed], false);
        if (follows()) {
            u.row(3, 0, l, t, r, "chords", "Follow the chords", "Notes move along when the scene's chords change", "              ", false);
            u.toggle(3, 0, r - 20, t + 29, c.follow);
            t += 58;
        }
        t = u.row(4, 0, l, t, r, "edit", "Edit notes", null, null, false);
        t = u.row(5, 0, l, t, r, "copy", "Copy to scene", null, null, false);
        t = u.row(6, 0, l, t, r, "timeline", "Add to the timeline", "Puts it at the end of this track in the song", null, false);
        u.row(7, 0, l, t, r, "trash", "Delete clip", null, null, false);
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        final Project.Clip c = c();
        if (c == null) { v.closeSheet(); return; }
        SongScreen page = (SongScreen) v.pages[StudioView.SONG];
        if (id == 1) { v.s.snapshot(); c.resize(STEPS[a]); v.s.touched(); }
        else if (id == 2) v.choose("Speed", Project.SPEED_NAMES, null, null, c.speed, new StudioView.Pick() {
            @Override public void picked(int i) { if (c() == null) return; v.s.snapshot(); c().speed = i; v.s.touched(); }
        });
        else if (id == 3) { v.s.snapshot(); c.follow = !c.follow; v.s.touched(); }
        else if (id == 4) { v.closeSheet(); v.select(t, s); v.go(StudioView.TRACK); }
        else if (id == 5) { v.closeSheet(); v.select(t, s); page.copyTo(); }
        else if (id == 6) {
            Project.Track k = v.project().tracks[t];
            int at = 0, n = SongEdit.bars(c);
            for (Project.Block q : k.song) at = Math.max(at, q.bar + q.bars);
            if (at + n > Project.MAX_BARS) { v.say("The timeline is full"); return; }
            v.s.snapshot();
            k.put(at, n, s);
            v.s.touched();
            v.closeSheet();
            v.sayUndo("Added at bar " + (at + 1));
        } else if (id == 7) { v.closeSheet(); v.select(t, s); page.act(SongScreen.CLEAR); }
    }
}

/** The chords of a scene as cards. Notes move along with every change. */
final class ChordSheet extends Screen {
    private static final int CARD = 1, LENGTH = 2, ADD = 3, REMOVE = 4, COLOUR = 5, PICK = 6, FRESH = 7, DARING = 8;
    private static final int[] STEPS = {8, 16, 32, 64};
    private static final String[] LENGTHS = {"Half bar", "1 bar", "2 bars", "4 bars"};
    private static final String[] DARK = {"Home", "Uneasy", "Hopeful", "Wistful", "Restless", "Warm", "Open"},
            BRIGHT = {"Home", "Gentle", "Tender", "Open", "Leads home", "Wistful", "Uneasy"};
    private final int s;
    private int card, colour = 1;
    private float daring = 0.3f, barL, barW = 1;
    /** The scene as it was when the sheet opened: every change is worked out from here, so notes never wear off. */
    private Project.Chord[] base;
    private Project.Clip[] clips;

    ChordSheet(int s) { this.s = s; }

    private Project.Chord[] chords() { return v.project().scenes[s].chords; }

    @Override String title() { return "Chords of " + SongEdit.scene(v.project(), s); }

    @Override void shown() {
        base = chords();
        Project.Track[] ts = v.project().tracks;
        clips = new Project.Clip[ts.length];
        for (int t = 0; t < ts.length; t++) clips[t] = ts[t].clips[s] == null ? null : ts[t].clips[s].copy();
        if (base.length > 0) { int n = Theory.CHORDS[base[0].type].length; colour = n > 4 ? 2 : n > 3 ? 1 : 0; }
    }

    private static int across(float w) { return w > 500 ? 7 : 4; }

    private int rows(int n, float w) { return (n + across(w) - 1) / across(w); }

    @Override float height(float width) {
        float w = width - 40;
        return rows(Math.min(chords().length + 1, 16), w) * 66 + 4 + (chords().length > 0 ? 46 + 20 + 46 + rows(7, w) * 58 + 14 : 0) + 20 + 52 + 44 + 14;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        Look k = u.k;
        l += 20;
        r -= 20;
        Project p = v.project();
        Project.Chord[] c = chords();
        card = Math.max(0, Math.min(c.length - 1, card));
        int n = across(r - l);
        float w = (r - l - (n - 1) * 8) / n;
        int now = sounding();
        for (int i = 0; i <= c.length && i < 16; i++) {
            float x = l + i % n * (w + 8), y = t + i / n * 66;
            if (i == c.length) {
                u.outline(x, y, x + w, y + 58, 12, k.line, 1);
                u.icon("plus", x + w / 2, y + 20, 18, k.soft);
                u.text("Add", x + w / 2, y + 41, Ui.TINY, k.soft, Ui.CENTRE);
                u.hit(ADD, 0, 0, x, y, x + w, y + 58);
                continue;
            }
            boolean on = i == card;
            int ink = on ? k.onSecond : k.on;
            u.round(x, y, x + w, y + 58, 12, on ? k.second : u.hot(CARD, i, 0) ? k.highest : k.container);
            if (i == now) u.round(x + 10, y + 51, x + w - 10, y + 54, 2, k.primary);
            u.text(Theory.name(c[i]), x + w / 2, y + 20, Ui.HEAD, ink, Ui.CENTRE, w - 8);
            u.text(length(c[i].steps), x + w / 2, y + 40, Ui.TINY, on ? ink : k.faint, Ui.CENTRE, w - 8);
            u.hit(CARD, i, 0, x, y, x + w, y + 58);
        }
        t += rows(Math.min(c.length + 1, 16), r - l) * 66 + 4;
        if (c.length > 0) {
            int len = -1;
            for (int i = 0; i < STEPS.length; i++) if (STEPS[i] == c[card].steps) len = i;
            u.segments(LENGTH, l, t, r - 44, LENGTHS, len);
            u.iconButton(REMOVE, 0, r - 18, t + 18, "trash", false, true);
            t += 46;
            u.text("Swap " + Theory.name(c[card]) + " for one that fits", l, t + 8, Ui.NOTE, k.faint, Ui.LEFT, r - l);
            t += 20;
            u.segments(COLOUR, l, t, r, new String[]{"Safe", "Warmer", "Bolder"}, colour);
            t += 46;
            String[] moods = Theory.dark(p.scale) ? DARK : BRIGHT;
            for (int i = 0; i < 7; i++) {
                Project.Chord q = option(i);
                float x = l + i % n * (w + 8), y = t + i / n * 58;
                boolean on = q.root == c[card].root && q.type == c[card].type;
                u.round(x, y, x + w, y + 50, 12, on ? k.second : u.hot(PICK, i, 0) ? k.highest : k.high);
                int ink = on ? k.onSecond : k.on;
                u.text(Theory.name(q), x + w / 2, y + 17, Ui.LABEL, ink, Ui.CENTRE, w - 6);
                boolean sour = q.type == Theory.DIM || q.type == Theory.HALF_DIM || q.type == Theory.DIM7;
                u.text(sour ? "Tense" : moods[i], x + w / 2, y + 35, Ui.TINY, on ? ink : k.faint, Ui.CENTRE, w - 4);
                u.hit(PICK, i, 0, x, y, x + w, y + 50);
            }
            t += rows(7, r - l) * 58 + 14;
        }
        u.text("How daring", l, t + 6, Ui.NOTE, k.soft, Ui.LEFT);
        u.text(daring < .25f ? "Familiar" : daring < .6f ? "A little unusual" : "Surprising", r, t + 6, Ui.SMALL, k.on, Ui.RIGHT);
        barL = l;
        barW = r - l;
        u.track(l, t + 30, r, daring, 0, k.primary, u.hot(DARING, 0, 0));
        u.dragArea(DARING, 0, 0, l - 4, t + 12, r + 4, t + 48);
        t += 54;
        u.button(FRESH, 0, l, t, r, t + 40, "New chords", "dice", Ui.TONAL, true);
    }

    private static String length(int steps) {
        for (int i = 0; i < STEPS.length; i++) if (STEPS[i] == steps) return LENGTHS[i];
        return steps % 16 == 0 ? steps / 16 + " bars" : steps + " steps";
    }

    private Project.Chord option(int degree) { return Theory.diatonic(degree, 3 + colour, v.project().key, v.project().scale, chords()[card].steps); }

    /** Card that sounds right now, or -1. */
    private int sounding() {
        Project.Chord[] c = chords();
        int total = Theory.total(c), best = -1;
        Engine e = v.s.engine;
        if (total == 0 || !v.playing() || e.song) return -1;
        Project.Track[] ts = v.project().tracks;
        for (int t = 0; t < ts.length; t++) if (e.sceneOf(t) == s && ts[t].clips[s] != null && ts[t].clips[s].steps / Project.SPEEDS[ts[t].clips[s].speed] >= total) best = t;
        double at = best < 0 ? -1 : e.clipTick(best, v.tick());
        if (at < 0) return -1;
        int step = (int) (at / Project.TICKS / Project.SPEEDS[ts[best].clips[s].speed]) % total;
        for (int i = 0; i < c.length; i++) { if (step < c[i].steps) return i; step -= c[i].steps; }
        return -1;
    }

    /** Puts other chords under the scene and moves every clip that follows. */
    private void use(Project.Chord[] now) {
        v.s.snapshot();
        Project p = v.project();
        p.scenes[s].chords = now;
        for (int t = 0; t < p.tracks.length && t < clips.length; t++) {
            if (clips[t] == null || p.tracks[t].drums() || !clips[t].follow || p.tracks[t].clips[s] == null) continue;
            Project.Clip c = clips[t].copy();
            Theory.refit(c, base, now, p.key, p.scale);
            p.tracks[t].clips[s] = c;
        }
        v.s.touched();
    }

    /** Plays a chord on its own, unless this scene is running and is heard anyway. */
    private void hear(Project.Chord c) {
        final Engine e = v.s.engine;
        Project.Track[] ts = v.project().tracks;
        int on = -1;
        for (int t = 0; t < ts.length; t++) {
            if (v.playing() && !e.song && e.sceneOf(t) == s) return;
            if (ts[t].role == Project.CHORDS && (on < 0 || ts[on].role != Project.CHORDS)) on = t;
            else if (on < 0 && !ts[t].drums() && ts[t].role != Project.BASS) on = t;
        }
        if (on < 0) return;
        final int t = on;
        final int[] n = Theory.voice(c, null, 62, 4);
        for (int x : n) e.press(t, x, 0.6f, 0);
        v.host.wake();
        v.postDelayed(new Runnable() { @Override public void run() { for (int x : n) e.lift(t, x); } }, 700);
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        Project p = v.project();
        Project.Chord[] c = chords().clone();
        // Undo with another finger can take a card away while this one is down on it.
        if (id == CARD && a >= c.length || c.length == 0 && (id == LENGTH || id == REMOVE || id == PICK)) return;
        card = Math.max(0, Math.min(c.length - 1, card));
        if (id == CARD) { card = a; int n = Theory.CHORDS[c[a].type].length; colour = n > 4 ? 2 : n > 3 ? 1 : 0; hear(c[a]); }
        else if (id == LENGTH) {
            Project.Chord q = new Project.Chord(c[card].root, c[card].type, STEPS[a]);
            if (Theory.total(c) - c[card].steps + q.steps > Project.MAX_STEPS) { v.say("A scene's chords fill 8 bars at most"); return; }
            c[card] = q;
            use(c);
        } else if (id == ADD) {
            int steps = Math.min(16, Project.MAX_STEPS - Theory.total(c));
            if (steps < 8) { v.say("A scene's chords fill 8 bars at most"); return; }
            c = Arrays.copyOf(c, c.length + 1);
            c[c.length - 1] = Theory.diatonic(c.length == 1 ? 0 : new int[]{5, 3, 0, 4}[c.length % 4], 3 + colour, p.key, p.scale, steps);
            card = c.length - 1;
            use(c);
            hear(c[card]);
        } else if (id == REMOVE) {
            List<Project.Chord> l = new ArrayList<>(Arrays.asList(c));
            l.remove(card);
            use(l.toArray(new Project.Chord[0]));
        } else if (id == COLOUR) colour = a;
        else if (id == PICK) { c[card] = option(a); use(c); hear(c[card]); }
        else if (id == FRESH) {
            use(Maker.progression(v.random, p.style, p.key, p.scale, daring));
            card = 0;
            hear(chords()[0]);
        }
    }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (id != DARING) return;
        daring = Math.max(0, Math.min(1, (x - barL) / barW));
    }
}

/** What can be done with a stretch of the timeline. */
final class BarsSheet extends Screen {
    private final int from, to;

    BarsSheet(int from, int to) { this.from = from; this.to = to; }

    @Override String title() { return from + 1 == to ? "Bar " + to : "Bars " + (from + 1) + " to " + to; }

    private boolean loops() { return v.s.engine.loopTo > v.s.engine.loopFrom; }

    @Override float height(float width) { return 24 + 58 * 5 + 12; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        u.text("Drag along the bar numbers to choose other bars", l + 20, t + 8, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 40);
        t += 24;
        t = u.row(1, SongEdit.REPEAT, l, t, r, "plus", "Add bars", "Plays these bars once more, the rest moves back", null, false);
        t = u.row(1, SongEdit.GAP, l, t, r, "minus", "Insert silence", "As many empty bars in front of them", null, false);
        t = u.row(1, SongEdit.CUT, l, t, r, "trash", "Delete bars", "Takes them out and closes the gap", null, false);
        t = u.row(2, 0, l, t, r, "edit", "Name this section", "Shown above the bar numbers", null, false);
        u.row(3, 0, l, t, r, "loop", loops() ? "Stop looping" : "Loop these bars", loops() ? "Plays the whole song again" : "Goes round and round while you work", null, false);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        final Project p = v.project();
        Engine e = v.s.engine;
        v.closeSheet();
        if (id == 1) {
            v.s.snapshot();
            if (!SongEdit.bars(p, a, from, to)) { v.say("A song holds " + Project.MAX_BARS + " bars"); return; }
            if (a == SongEdit.CUT) { e.loopFrom = e.loopTo = 0; e.startBar = Math.min(from, Math.max(0, p.songBars() - 1)); }
            v.s.touched();
            int n = to - from;
            v.sayUndo((n == 1 ? "1 bar " : n + " bars ") + (a == SongEdit.CUT ? "deleted" : "added"));
        } else if (id == 2) ((SongScreen) v.pages[StudioView.SONG]).name(from);
        else if (loops()) e.loopFrom = e.loopTo = 0;
        else { e.loopFrom = from; e.loopTo = to; }
    }
}
