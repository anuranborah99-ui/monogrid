package app.monogrid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/** Turns one scene into another, and scenes into a whole song. */
final class Arranger {
    static final int BUILD = 0, DROP = 1, BREAK = 2, STRIP = 3, LIFT = 4, FILL = 5;
    static final String[] MOVES = {"Build", "Drop", "Break", "Strip back", "Lift", "Fill"};
    static final int SHORT = 0, CLUB = 1, SONG = 2, SLOW = 3;
    static final String[] FORMS = {"Short", "Club", "Song", "Slow burn"};
    private static final int T = Project.TICKS;

    private Arranger() {}

    // ---- scenes ----

    /** Writes scene {@code to} as a new version of scene {@code from}. The first one is left as it is unless both are the same. */
    static void scene(Random r, Project p, int from, int to, int move) {
        Project.Track[] ts = p.tracks;
        Project.Clip[] made = new Project.Clip[ts.length];
        int style = Project.range(p.style, 0, Maker.STYLES - 1), busy = 0;
        boolean half = r.nextInt(3) == 0;
        int keep = -1; // the one harmonic track that survives stripping
        for (int i = 0; i < ts.length; i++) {
            if (ts[i].clips[from] == null) continue;
            busy++;
            if (!ts[i].drums() && ts[i].role != Project.BASS && (keep < 0 || ts[i].role == Project.CHORDS)) keep = i;
        }
        Project.Chord[] was = p.scenes[from].chords;
        for (int i = 0; i < ts.length; i++) {
            Project.Track t = ts[i];
            Project.Clip c = t.clips[from] == null ? null : t.clips[from].copy();
            boolean first = true;
            for (int k = 0; k < i; k++) if (ts[k].role == t.role) first = false;
            if (c == null && (move == DROP || move == LIFT && busy < 4 && first)) c = borrow(r, p, i, from, style);
            if (c == null) continue;
            switch (move) {
                case BUILD: c = t.drums() ? first ? roll(r, p, i, c, style) : thin(c, .6f) : build(t, c); break;
                case DROP: c = drop(r, p, i, from, c); break;
                case BREAK:
                    if (t.drums()) c = half && first ? halfTime(p, i, c) : null;
                    else if (t.role == Project.BASS) c = half || busy < 3 ? hold(c, was, true) : null;
                    else if (t.role == Project.CHORDS) c = hold(c, was, false);
                    else if (t.role == Project.ARP) c = thin(c, .5f);
                    else if (t.role == Project.MELODY) c = thin(c, .3f);
                    break;
                case STRIP:
                    if (t.drums()) c = first ? pulse(p, i, c) : null;
                    else if (t.role == Project.BASS) c = first ? thin(c, .25f) : null;
                    else c = i == keep ? thin(c, .45f) : null;
                    break;
                case LIFT: c = lift(r, p, i, from, c); break;
                default: c = Maker.fill(r, p, i, from);
            }
            made[i] = c;
        }
        // Never answer with silence.
        boolean any = false;
        for (Project.Clip c : made) any |= c != null && c.notes.length > 0;
        for (int i = 0; i < ts.length && !any; i++) if (ts[i].clips[from] != null) { made[i] = thin(ts[i].clips[from].copy(), .4f); any = true; }
        for (int i = 0; i < ts.length; i++) ts[i].clips[to] = made[i];
        p.scenes[to].chords = was.clone();
        p.scenes[to].name = MOVES[Project.range(move, 0, MOVES.length - 1)];
    }

    /** A part that rests in this scene but plays in another one comes over and moves to these chords. */
    private static Project.Clip borrow(Random r, Project p, int track, int scene, int style) {
        Project.Track t = p.tracks[track];
        for (int s = Project.SCENES - 1; s >= 0; s--) {
            if (s == scene || t.clips[s] == null || t.clips[s].notes.length == 0) continue;
            Project.Clip c = t.clips[s].copy();
            if (!t.drums()) Theory.refit(c, p.scenes[s].chords, p.scenes[scene].chords, p.key, p.scale);
            return c;
        }
        return Maker.make(r, p, track, scene, style, new Maker.Feel(.8f, .55f, .3f));
    }

    /** Whether a note starts on a step that carries the line. */
    private static float weight(Project.Note n) {
        int s = Math.round(n.at / (float) T) % 16;
        return s == 0 ? 1 : s % 8 == 0 ? .9f : s % 4 == 0 ? .75f : s % 2 == 0 ? .5f : .25f;
    }

    /** Leaves out the lightest notes. amount 0 keeps everything, 1 only the first beats. */
    static Project.Clip thin(Project.Clip c, float amount) {
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) if (weight(n) + (n.vel - 70) / 150f >= amount || l.isEmpty()) l.add(n);
        c.set(l);
        return c;
    }

    /** Snare roll that doubles its speed bar by bar, over a kick that steps out for the last bar. */
    private static Project.Clip roll(Random r, Project p, int track, Project.Clip c, int style) {
        c.resize(Math.max(c.steps < 32 ? 32 : 64, Math.min(64, c.steps)));
        int[] pad = Maker.pads(p.tracks[track]);
        int steps = c.steps, snare = r.nextInt(3) == 0 ? pad[2] : pad[1], last = steps - 16;
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) {
            int s = n.at / T;
            if (n.key == snare || n.key == pad[1] && s >= steps / 2) continue;
            if (n.key == pad[0] && s >= last) continue;
            if (n.key != pad[0] && s >= steps - 4) continue;
            Project.Note m = n.copy();
            if (n.key != pad[0]) m.vel = Project.range(Math.round(n.vel * (.6f + .5f * s / steps)), 1, 100);
            l.add(m);
        }
        boolean bends = r.nextInt(2) == 0;
        for (int s = 0; s < steps; s++) {
            float x = s / (float) steps;
            int every = x < .5f ? 4 : x < .75f ? 2 : 1;
            if (s % every != 0) continue;
            Project.Note n = new Project.Note(s * T, T, snare, Math.round(34 + 62 * x));
            if (x >= .875f) { n.roll = s >= steps - 4 ? 3 : 2; n.ramp = 40; }
            if (bends && x >= .5f) n.bend = Math.round((x - .5f) * 14);
            if (s >= steps - 2 && style != Maker.TRANCE) continue; // a short hole before what comes next
            l.add(n);
        }
        c.set(l);
        open(c, p.tracks[track], Params.SWEEP, .5f, .68f);
        return c;
    }

    /** Filters open while the notes get busier; the bass leaves half-way. */
    private static Project.Clip build(Project.Track t, Project.Clip c) {
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) {
            float x = n.at / (float) (c.steps * T);
            if (t.role == Project.BASS && x >= .75f) continue;
            Project.Note m = n.copy();
            m.vel = Project.range(Math.round(n.vel * (.72f + .36f * x)), 1, 100);
            if (t.role == Project.BASS && m.at + m.len > c.steps * T * 3 / 4) m.len = Math.max(1, c.steps * T * 3 / 4 - m.at);
            l.add(m);
            // Second half: every short note gets an echo in the gap behind it.
            if (x >= .5f && t.role != Project.BASS && t.role != Project.TEXTURE && n.len <= 3 * T) {
                boolean free = n.at + 2 * T < c.steps * T;
                for (Project.Note o : c.notes) free &= o.at <= n.at + 8 || o.at >= n.at + 2 * T - 4;
                if (free) {
                    m.len = Math.min(m.len, T);
                    Project.Note e = m.copy();
                    e.at += T;
                    e.vel = Math.max(1, m.vel - 14);
                    e.bend = 0;
                    l.add(e);
                }
            }
        }
        if (l.isEmpty()) return null;
        c.set(l);
        if (t.role == Project.BASS) open(c, t, Params.SWEEP, .5f, .7f);
        else {
            float base = t.p[Params.FILTER + Params.F_CUTOFF];
            open(c, t, Params.FILTER + Params.F_CUTOFF, Math.max(.1f, base - .22f), Math.min(.98f, base + .16f));
        }
        return c;
    }

    /** A lane that moves in one curve from one value to another over the clip. */
    static void open(Project.Clip c, Project.Track t, int param, float from, float to) {
        Project.Lane l = c.need(param);
        l.smooth = true;
        for (int s = 0; s < c.steps; s++) {
            float x = c.steps < 2 ? 1 : s / (c.steps - 1f);
            l.v[s] = Params.clamp(param, from + (to - from) * x * (.4f + .6f * x));
        }
    }

    private static Project.Clip drop(Random r, Project p, int track, int scene, Project.Clip c) {
        Project.Track t = p.tracks[track];
        c.dropLane(Params.SWEEP);
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) { Project.Note m = n.copy(); m.vel = Project.range(Math.round(n.vel * 1.12f + 3), 1, 100); l.add(m); }
        if (t.drums()) {
            int[] pad = Maker.pads(t);
            int style = Project.range(p.style, 0, Maker.STYLES - 1);
            if (!t.patch.equals("Break slices")) {
                for (int s = 0; s < c.steps; s++) {
                    int key = -1, vel = 0;
                    if (s % 4 == 2 && Maker.fourFloor(style)) { key = pad[4]; vel = 82; }
                    else if (s % 2 == 0 && !Maker.fourFloor(style)) { key = pad[3]; vel = s % 4 == 0 ? 76 : 64; }
                    if (key < 0) continue;
                    boolean clear = true;
                    for (Project.Note n : l) if (Math.abs(n.at - s * T) < 9 && (n.key == key || n.key == pad[4])) clear = false;
                    if (clear) l.add(new Project.Note(s * T, T / 2, key, vel));
                }
                if (pad[5] >= 0 && pad[4] >= 0) l.add(new Project.Note(0, T, pad[4], 96)); // a splash on the one
            }
        } else if (t.role == Project.MELODY) {
            // The tune doubles at the octave on its long notes.
            for (Project.Note n : c.notes) if (n.len >= 3 * T && n.key < 76) { Project.Note m = n.copy(); m.key += 12; m.vel = Math.max(1, n.vel - 22); m.bend = 0; l.add(m); }
        } else if (t.role == Project.CHORDS) {
            for (Project.Note n : c.notes) {
                boolean top = true;
                for (Project.Note o : c.notes) if (Math.abs(o.at - n.at) < 8 && o.key > n.key) top = false;
                if (top && n.key < 74 && r.nextInt(3) > 0) { Project.Note m = n.copy(); m.key += 12; m.vel = Math.max(1, n.vel - 16); l.add(m); }
            }
        }
        c.set(l);
        return Maker.tidy(c, t.drums());
    }

    private static Project.Clip lift(Random r, Project p, int track, int scene, Project.Clip c) {
        Project.Track t = p.tracks[track];
        if (t.drums() || t.role == Project.MELODY) {
            if (t.clips[scene] != null) c = Maker.vary(r, p, track, scene, .35f);
        }
        if (t.role == Project.ARP) for (Project.Note n : c.notes) if (n.key < 80 && n.at % (8 * T) >= 4 * T) n.key += 12;
        List<Project.Note> l = new ArrayList<>(Arrays.asList(c.notes));
        if (t.drums() && !t.patch.equals("Break slices")) {
            int[] pad = Maker.pads(t);
            for (int s = 0; s < c.steps; s++) {
                boolean clear = true;
                for (Project.Note n : l) if (Math.abs(n.at - s * T) < 9 && (n.key == pad[3] || n.key == pad[4])) clear = false;
                if (clear) l.add(new Project.Note(s * T, T / 2, pad[3], s % 2 == 0 ? 58 : 36));
            }
        }
        for (Project.Note n : l) n.vel = Project.range(Math.round(n.vel * 1.06f + 1), 1, 100);
        c.set(l);
        if (t.role == Project.CHORDS || t.role == Project.ARP) {
            float base = t.p[Params.FILTER + Params.F_CUTOFF];
            open(c, t, Params.FILTER + Params.F_CUTOFF, Math.max(.1f, base - .06f), Math.min(.95f, base + .1f));
        }
        return Maker.tidy(c, t.drums());
    }

    /** Kick on one, snare on three, quiet hats: half the speed, twice the space. */
    private static Project.Clip halfTime(Project p, int track, Project.Clip c) {
        int[] pad = Maker.pads(p.tracks[track]);
        Project.Clip h = new Project.Clip(Math.max(16, c.steps / 16 * 16));
        h.speed = c.speed;
        List<Project.Note> l = new ArrayList<>();
        for (int s = 0; s < h.steps; s += 2) {
            if (s % 16 == 0) l.add(new Project.Note(s * T, T / 2, pad[0], 78));
            if (s % 32 == 22) l.add(new Project.Note(s * T, T / 2, pad[0], 60));
            if (s % 16 == 8) l.add(new Project.Note(s * T, T / 2, pad[1], 76));
            if (s % 4 == 2) l.add(new Project.Note(s * T, T / 2, pad[3], s % 16 == 14 ? 52 : 40));
        }
        h.set(l);
        return h;
    }

    /** Only the kick and the lightest hats. */
    private static Project.Clip pulse(Project p, int track, Project.Clip c) {
        int[] pad = Maker.pads(p.tracks[track]);
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) if (n.key == pad[0] || n.key == pad[3] && n.at / T % 2 == 0) l.add(n);
        if (l.isEmpty()) return thin(c, .5f);
        c.set(l);
        return c;
    }

    /** One long note or chord per harmony, taken from the notes that are there. */
    private static Project.Clip hold(Project.Clip c, Project.Chord[] chords, boolean bass) {
        int total = Theory.total(chords);
        float speed = Project.SPEEDS[c.speed];
        if (c.notes.length == 0) return c;
        List<Project.Note> l = new ArrayList<>();
        int span = total == 0 ? 16 : 0;
        for (int s = 0; s < c.steps;) {
            int end;
            if (span > 0) end = Math.min(c.steps, s + span);
            else {
                Project.Chord now = Theory.at(chords, (int) (s / speed));
                end = s + 1;
                while (end < c.steps && Theory.at(chords, (int) (end / speed)) == now && end - s < 64) end++;
            }
            // The first sound of the stretch stands for all of it.
            int start = -1, count = 0;
            for (Project.Note n : c.notes) {
                if (n.at < s * T - 2 || n.at >= end * T) continue;
                if (start < 0) start = n.at;
                if (n.at > start + 8 || bass && count > 0 || count >= 5) continue;
                Project.Note m = new Project.Note(s * T, (end - s) * T - 4, n.key, Math.max(40, n.vel - 14));
                l.add(m);
                count++;
            }
            s = end;
        }
        c.set(l);
        return c;
    }

    // ---- songs ----

    private static final int INTRO = 0, GROOVE = 1, RISE = 2, PEAK = 3, REST = 4, OUTRO = 5;

    /** Section kinds and their lengths in bars. */
    private static final int[][][] PLAN = {
        {{INTRO, 4}, {GROOVE, 8}, {RISE, 4}, {PEAK, 8}, {REST, 4}, {PEAK, 8}, {OUTRO, 4}},
        {{INTRO, 16}, {GROOVE, 16}, {RISE, 8}, {PEAK, 16}, {REST, 8}, {RISE, 8}, {PEAK, 16}, {OUTRO, 16}},
        {{INTRO, 4}, {GROOVE, 8}, {RISE, 4}, {PEAK, 8}, {GROOVE, 8}, {RISE, 4}, {PEAK, 8}, {REST, 8}, {PEAK, 16}, {OUTRO, 4}},
        {{INTRO, 16}, {GROOVE, 24}, {RISE, 16}, {REST, 8}, {PEAK, 24}, {OUTRO, 16}}};
    private static final String[] LOUD = {"Intro", "Groove", "Build", "Drop", "Break", "Outro"}, SUNG = {"Intro", "Verse", "Rise", "Chorus", "Bridge", "Ending"},
            CALM = {"Opening", "First light", "Rise", "Full", "Rest", "Ending"};

    /** How full a scene is: more parts, more hits, louder. */
    static float energy(Project p, int scene) {
        float e = 0;
        for (Project.Track t : p.tracks) {
            Project.Clip c = t.clips[scene];
            if (c == null || c.notes.length == 0) continue;
            float sum = 0;
            for (Project.Note n : c.notes) sum += n.vel / 100f * n.chance / 100f / n.of;
            e += (t.drums() ? 1.5f : 1) + Math.min(2, sum / c.steps * (t.drums() ? 1 : .6f));
        }
        return e;
    }

    private static boolean plays(Project.Track t, int scene) { return scene >= 0 && t.clips[scene] != null && t.clips[scene].notes.length > 0; }

    /** Writes the timeline, its marks and its curves from the scenes in use. */
    static void song(Random r, Project p, int form) {
        Project.Track[] ts = p.tracks;
        form = Project.range(form, 0, PLAN.length - 1);
        List<Integer> used = new ArrayList<>();
        for (int s = 0; s < Project.SCENES; s++) for (Project.Track t : ts) if (plays(t, s)) { used.add(s); break; }
        for (Project.Track t : ts) t.song = new Project.Block[0];
        p.curves = new Project.Curve[0];
        p.marks = new Project.Mark[0];
        if (used.isEmpty()) return;
        // Order scenes from empty to full and give each kind of section the one that suits it.
        final float[] e = new float[Project.SCENES];
        for (int s : used) e[s] = energy(p, s);
        java.util.Collections.sort(used, new java.util.Comparator<Integer>() {
            @Override public int compare(Integer a, Integer b) { return Float.compare(e[a], e[b]); }
        });
        int n = used.size(), low = used.get(0), peak = used.get(n - 1), rise = used.get(Math.max(0, n - 2)), groove = used.get(Math.min(n - 1, n > 3 ? n - 3 : n / 2));
        if (n > 2) {
            // The groove is the emptiest scene that already has drums and bass; the rise is the fullest of the rest.
            groove = -1;
            for (int s : used) {
                boolean d = false, b = false;
                for (Project.Track t : ts) if (plays(t, s)) { d |= t.drums(); b |= t.role == Project.BASS; }
                if (groove < 0 && d && b && s != peak) groove = s;
            }
            if (groove < 0) groove = used.get(n / 2);
            low = rise = -1;
            for (int s : used) if (s != groove && s != peak) { if (low < 0) low = s; rise = s; }
            // The first scene opens the song unless it is clearly busier than another.
            if (groove != 0 && peak != 0 && e[0] > 0 && e[0] < e[low] * 1.3f) { low = 0; if (rise == 0) for (int s : used) if (s != groove && s != peak && s != 0) rise = s; }
        }
        for (int s : used) {
            String name = p.scenes[s].name;
            if (name.equals("Build") || name.equals("Lift") || name.equals("Rise")) rise = s;
            if (name.equals("Groove") || name.equals("Verse")) groove = s;
        }
        int rest = low;
        for (int s : used) if (p.scenes[s].name.startsWith("Break")) rest = s;
        // Big projects have more than one full scene: the last peak uses the second.
        int other = n > 5 ? used.get(n - 2) : peak;
        List<int[]> plan = new ArrayList<>();
        for (int[] s : PLAN[form]) plan.add(s.clone());
        if (form == CLUB && r.nextInt(3) == 0) plan.add(plan.size() - 1, new int[]{GROOVE, 8});
        if (form == SONG && r.nextInt(3) == 0) plan.get(0)[1] = 8;
        if (form == SHORT && r.nextInt(2) == 0) plan.add(4, new int[]{GROOVE, 4});
        int bars = 0;
        for (int[] s : plan) bars += s[1];
        int[][] scene = new int[ts.length][bars], since = new int[ts.length][bars];
        for (int[] a : scene) Arrays.fill(a, -1);
        List<Project.Mark> marks = new ArrayList<>();
        int style = Project.range(p.style, 0, Maker.STYLES - 1);
        boolean calm = style == Maker.AMBIENT || style == Maker.CINEMATIC, sung = form == SONG;
        String[] names = calm ? CALM : sung ? SUNG : LOUD;
        int[] seen = new int[6];
        int[] order = entering(r, ts, style);
        List<Project.Curve> curves = new ArrayList<>();
        float[] filter = blank(bars), volume = blank(bars);
        float[][] gain = new float[ts.length][], sweep = new float[ts.length][], throwing = new float[ts.length][];
        for (int i = 0, bar = 0; i < plan.size(); i++) {
            int kind = plan.get(i)[0], length = plan.get(i)[1], round = seen[kind]++, end = bar + length;
            int from = kind == INTRO || kind == OUTRO ? low : kind == GROOVE ? groove : kind == RISE ? rise : kind == REST ? rest : round > 0 ? other : peak;
            if (kind == REST && rest == low && rise != peak) from = rise; // the break sings the chords of the rise without its drums
            marks.add(new Project.Mark(bar, names[kind] + (round > 0 && (kind == PEAK || kind == GROOVE) ? " " + (round + 1) : "")));
            // The long intro and outro borrow the groove's drums so there is something to hold on to.
            int cells = (length + 3) / 4;
            List<Integer> here = new ArrayList<>();
            for (int o : order) if (plays(ts[o], from)) here.add(o);
            if (kind == INTRO || kind == OUTRO) for (int o : order) if (ts[o].drums() && !here.contains(o) && plays(ts[o], groove) && !calm && length > 8) here.add(o);
            int parts = here.size();
            for (int c = 0; c < cells; c++) {
                boolean[] on = new boolean[ts.length];
                for (int k = 0; k < parts; k++) {
                    int t = here.get(k), role = ts[t].role;
                    boolean lead = role == Project.MELODY, extra = role == Project.ARP || role == Project.TEXTURE;
                    switch (kind) {
                        case INTRO: on[t] = k <= c * Math.max(1, (parts + cells - 2) / Math.max(1, cells - 1)) || cells == 1 && k < Math.max(2, parts - 1); break;
                        case OUTRO: on[t] = k < parts - c * Math.max(1, (parts - 1) / Math.max(1, cells)) || k == 0; break;
                        case GROOVE:
                            on[t] = round == 0 ? !(lead && c == 0) && !(extra && c == 0 && cells > 2) && !(role == Project.CHORDS && c == 0 && cells > 2)
                                    : !(extra && c == 0) && !(role == Project.CHORDS && c == 1 && cells == 2);
                            if (cells > 3 && c % 4 == 3 && role == Project.BASS && r.nextInt(3) == 0) on[t] = false;
                            break;
                        case RISE: on[t] = !(role == Project.BASS && c == cells - 1 && cells > 1) && !(lead && c == 0 && cells > 1 && round == 0); break;
                        case PEAK:
                            on[t] = true;
                            if (cells >= 4 && c % 4 == 2 && (round % 2 == 0 ? lead : role == Project.CHORDS)) on[t] = false;
                            if (c == 0 && cells >= 3 && role == Project.ARP) on[t] = false;
                            if (cells >= 4 && c % 4 == 1 && role == Project.TEXTURE) on[t] = false;
                            break;
                        default: on[t] = !ts[t].drums() && !(role == Project.BASS && c == 0) && !(lead && c == 0 && cells > 1);
                    }
                }
                boolean any = false;
                for (boolean b : on) any |= b;
                for (int k = 0; k < parts && !any; k++) if (kind != REST || !ts[here.get(k)].drums() || k == parts - 1) { on[here.get(k)] = true; any = true; }
                for (int t = 0; t < ts.length; t++) {
                    if (!on[t]) continue;
                    for (int b = bar + c * 4; b < Math.min(end, bar + c * 4 + 4); b++) {
                        scene[t][b] = plays(ts[t], from) ? from : groove;
                        since[t][b] = b - bar;
                    }
                }
            }
            for (int t = 0; t < ts.length; t++) {
                if (!ts[t].drums()) continue;
                // Every eight bars the drums answer with the end of another scene's beat.
                for (int b = bar + 3; b < end; b += 4) {
                    boolean eight = (b - bar) % 8 == 7 || b == end - 1;
                    if (scene[t][b] < 0 || !eight && kind != PEAK) continue;
                    int with = scene[t][b] == rise ? peak : rise;
                    if (!plays(ts[t], with)) with = scene[t][b] == groove ? peak : groove;
                    if (with == scene[t][b] || !plays(ts[t], with)) continue;
                    int loop = Math.max(1, (ts[t].clips[with].steps + 15) / 16);
                    scene[t][b] = with;
                    since[t][b] = loop - 1;
                }
                // And go quiet for a moment before something big.
                boolean big = i + 1 < plan.size() && plan.get(i + 1)[0] == PEAK;
                if (big && scene[t][end - 1] >= 0) {
                    if (gain[t] == null) gain[t] = blank(bars);
                    int hole = kind == RISE ? 1 + r.nextInt(2) : 2;
                    for (int b = end * 4 - hole; b < end * 4; b++) gain[t][b] = 0;
                }
                if ((kind == GROOVE || kind == OUTRO) && length >= 8 && scene[t][end - 1] >= 0 && r.nextInt(2) == 0) {
                    if (sweep[t] == null) sweep[t] = blank(bars);
                    for (int b = end * 4 - 4; b < end * 4; b++) sweep[t][b] = .56f + .05f * (b - end * 4 + 4); // thins out for a bar
                }
            }
            if (kind == RISE) for (int b = 0; b < length * 4; b++) { float x = b / (length * 4f - 1); filter[bar * 4 + b] = .5f + .16f * x * x; }
            for (int t = 0; t < ts.length; t++) {
                int role = ts[t].role;
                if ((role == Project.CHORDS || role == Project.ARP) && (kind == INTRO && length >= 4 || kind == REST) && scene[t][end - 1] >= 0) {
                    if (sweep[t] == null) sweep[t] = blank(bars);
                    for (int b = 0; b < length * 4; b++) { float x = b / (length * 4f - 1); sweep[t][bar * 4 + b] = .26f + .24f * (float) Math.sqrt(x); }
                }
                // The last word of the tune flies off into the echo.
                if (role == Project.MELODY && scene[t][end - 1] >= 0 && (kind == PEAK || kind == GROOVE || kind == REST)) {
                    if (throwing[t] == null) throwing[t] = blank(bars);
                    for (int b = end * 4 - 2; b < end * 4; b++) throwing[t][b] = Math.min(1, ts[t].p[Params.SEND_DELAY] + .35f);
                }
            }
            if (kind == PEAK && length >= 16 && r.nextInt(2) == 0) for (int b = 0; b < 4; b++) filter[(bar + length / 2) * 4 - 4 + b] = .5f - .05f * (b + 1);
            bar = end;
        }
        float top = p.master[Params.M_VOLUME];
        int fade = calm ? 8 : sung || form == SLOW ? 4 : 0;
        for (int b = 0; b < fade * 4; b++) volume[bars * 4 - fade * 4 + b] = top * (1 - (b + 1) / (fade * 4f));
        if (calm) for (int b = 0; b < 16; b++) volume[b] = top * (.15f + .85f * b / 15f);
        for (int t = 0; t < ts.length; t++) {
            List<Project.Block> l = new ArrayList<>();
            for (int b = 0; b < bars;) {
                int s = scene[t][b], start = b;
                b++;
                while (b < bars && scene[t][b] == s && (s < 0 || since[t][b] == since[t][b - 1] + 1)) b++;
                if (s >= 0) l.add(new Project.Block(start, b - start, s, since[t][start]));
            }
            ts[t].song = l.toArray(new Project.Block[0]);
            keep(curves, t, Params.VOLUME, gain[t]);
            keep(curves, t, Params.SWEEP, sweep[t]);
            keep(curves, t, Params.SEND_DELAY, throwing[t]);
        }
        keep(curves, -1, Params.M_FILTER, filter);
        keep(curves, -1, Params.M_VOLUME, volume);
        p.curves = curves.toArray(new Project.Curve[0]);
        p.marks = marks.toArray(new Project.Mark[0]);
    }

    private static float[] blank(int bars) { float[] f = new float[bars * 4]; Arrays.fill(f, Float.NaN); return f; }

    private static void keep(List<Project.Curve> l, int track, int param, float[] v) {
        if (v == null) return;
        for (float x : v) if (!Float.isNaN(x)) { l.add(new Project.Curve(track, param, v)); return; }
    }

    /** Order in which parts come in: club music starts with drums, the rest with something to listen to. */
    private static int[] entering(Random r, Project.Track[] ts, int style) {
        boolean beat = Maker.fourFloor(style) && style != Maker.TRANCE && style != Maker.SYNTHWAVE || style == Maker.ELECTRO || style == Maker.INDUSTRIAL || style == Maker.GARAGE;
        int[] rank = beat ? new int[]{0, 2, 3, 5, 4, 1} : new int[]{4, 5, 1, 3, 2, 0};
        if (r.nextInt(4) == 0) { int x = rank[Project.CHORDS]; rank[Project.CHORDS] = rank[Project.ARP]; rank[Project.ARP] = x; }
        int[] out = new int[ts.length];
        for (int k = 0, n = 0; k < Project.ROLES; k++) for (int t = 0; t < ts.length; t++) if (rank[ts[t].role] == k) out[n++] = t;
        return out;
    }
}
