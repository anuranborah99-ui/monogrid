package app.monogrid;

import android.os.SystemClock;
import java.util.List;

/** Pick one from a list. */
final class ChoiceSheet extends Screen {
    private final String title;
    private final String[] items, more, icons;
    private final int chosen;
    private final StudioView.Pick then;

    ChoiceSheet(String title, String[] items, String[] more, String[] icons, int chosen, StudioView.Pick then) {
        this.title = title; this.items = items; this.more = more; this.icons = icons; this.chosen = chosen; this.then = then;
    }

    @Override String title() { return title; }

    @Override boolean scrolls() { return true; }

    private float row() { return more == null ? 48 : 58; }

    @Override float height(float width) { return items.length * row() + 12; }

    @Override void shown() { v.u.scroll("choice").to(0, 0); v.u.scroll("choice").maxY = 1e6f; v.u.scroll("choice").to(0, Math.max(0, chosen - 3) * row()); }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        Ui.Scroll s = u.scroll("choice", l, t, r, b, r - l, height(r - l), -1);
        float y = t - s.y;
        for (int i = 0; i < items.length; i++) {
            if (y > t - 60 && y < b) u.row(1, i, l, y, r, icons == null ? null : icons[i], items[i], more == null ? null : more[i], null, i == chosen);
            y += row();
        }
        u.endScroll();
    }

    @Override void tap(int id, int a, int b, float x, float y) { v.closeSheet(); then.picked(a); }
}

/** One control on its own: what it does, a long slider, automation and modulation. */
final class ControlSheet extends Screen {
    private final int track, param;

    private static final int KNOB = 6;

    /** Is there a device with knobs? */
    private boolean knobs() { return v.midi != null && v.midi.connected(); }

    private int number() { return track < 0 ? MidiLink.MASTER + param : param; }

    @Override void hidden() { if (v.midi != null) v.midi.learn(null); }

    ControlSheet(int track, int param) { this.track = track; this.param = param; }

    @Override String title() { return v.name(track, param); }

    @Override boolean stale() { return track >= v.project().tracks.length; }

    private boolean modulated() { return track >= 0 && param < Params.PATCH_END && (param < Params.MACRO || param >= Params.FX) && !Params.stepped(param); }

    private int wires() { int n = 0; if (modulated()) for (Project.Mod m : v.project().tracks[track].mods) if (m.target == param) n++; return n; }

    @Override float height(float width) {
        return 24 + v.u.wrap(Help.control(track, param), width - 40, Ui.BODY).size() * 20 + 60 + 56 + (split(width) ? 40 : 0) + (modulated() ? 40 + wires() * 52 : 0);
    }

    private String knob() { int n = v.midi.knob(number()); return v.midi.learning() ? "Move a knob now" : n >= 0 ? "Knob " + n : "Use a knob"; }

    private boolean automatic() { return track >= 0 && !Params.stepped(param) && v.project().tracks[track].clips[v.scene] != null; }

    private String automate() { return v.project().tracks[track].clips[v.scene].lane(param) != null ? "Automated here" : "Automate"; }

    /** Do the chips need two rows? */
    private boolean split(float width) {
        return knobs() && automatic() && v.u.chipWidth("Reset", "undo") + v.u.chipWidth(knob(), "link") + v.u.chipWidth(automate(), "wave") + 16 > width - 40;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        boolean split = split(r - l);
        l += 20;
        r -= 20;
        t = u.paragraph(Help.control(track, param), l, t, r - l, Ui.BODY, u.k.soft) + 12;
        v.slider(track, param, l, t, r);
        t += 56;
        float x = u.chip(1, 0, l, t, "Reset", "undo", false);
        if (knobs()) {
            x = u.chip(KNOB, 0, x, t, knob(), "link", v.midi.learning() || v.midi.knob(number()) >= 0);
        }
        if (split) { x = l; t += 40; }
        if (automatic()) u.chip(2, 0, x, t, automate(), "wave", v.project().tracks[track].clips[v.scene].lane(param) != null);
        t += 48;
        if (!modulated()) return;
        u.text("Moved by", l, t + 8, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        u.button(3, 0, r - 84, t - 8, r, t + 24, "Add", "plus", Ui.TONAL, v.project().tracks[track].mods.length < Project.MAX_MODS);
        t += 34;
        Project.Mod[] mods = v.project().tracks[track].mods;
        for (int i = 0; i < mods.length; i++) {
            if (mods[i].target != param) continue;
            int amount = Math.round(mods[i].amount * 100);
            u.text(Project.Mod.SOURCES[mods[i].source], l, t + 10, Ui.NOTE, u.k.soft, Ui.LEFT);
            u.text((amount > 0 ? "+" : "") + amount, r - 44, t + 10, Ui.SMALL, u.k.on, Ui.RIGHT);
            u.track(l, t + 31, r - 44, mods[i].amount / 2 + 0.5f, 0.5f, u.k.primary, u.hot(5, i, 0));
            u.dragArea(5, i, 0, l, t, r - 40, t + 46);
            u.iconButton(4, i, r - 16, t + 24, "close", false, true);
            t += 52;
        }
    }

    private float from;

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        Project.Mod[] mods = v.project().tracks[track].mods;
        if (a >= mods.length) return;
        if (phase == DOWN) { v.s.snapshot(); from = mods[a].amount; }
        else if (phase == MOVE) {
            float z = Math.max(-1, Math.min(1, from + dx / 150));
            mods[a].amount = Math.abs(z) < 0.02f ? 0 : z;
            v.s.touched();
        }
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        final Project.Track k = track < 0 ? null : v.project().tracks[track];
        if (id == KNOB) {
            if (v.midi.learning()) v.midi.learn(null);
            else if (v.midi.knob(number()) >= 0) { v.midi.assign(-1, number()); v.say("The knob is free again"); }
            else v.midi.learn(new StudioView.Pick() {
                @Override public void picked(int i) { v.midi.assign(i, number()); v.say("Knob " + i + " now moves " + title()); }
            });
        } else if (id == 1) {
            v.s.snapshot();
            v.setParam(track, param, track < 0 ? Params.MASTER_START[param] : Params.START[param]);
        } else if (id == 2) {
            v.s.snapshot();
            Project.Clip c = k.clips[v.scene];
            if (c.lane(param) != null) { c.dropLane(param); v.sayUndo("Automation removed"); }
            else {
                Project.Lane l = c.need(param);
                l.smooth = true;
                for (int i = 0; i < c.steps; i++) l.v[i] = k.p[param];
                v.closeSheet();
                v.select(track, -1);
                v.go(StudioView.NOTES);
                ((NotesScreen) v.pages[StudioView.NOTES]).showLane(param);
            }
            v.s.touched();
        } else if (id == 3) {
            final String[] names = new String[Project.Mod.SOURCES.length - 1];
            System.arraycopy(Project.Mod.SOURCES, 1, names, 0, names.length);
            for (int m = 0; m < 4; m++) names[Project.Mod.MACRO1 - 1 + m] = "Macro: " + k.macros[m];
            v.choose("Moved by", names, null, null, -1, new StudioView.Pick() {
                @Override public void picked(int i) {
                    v.s.snapshot();
                    Project.Mod[] m = java.util.Arrays.copyOf(k.mods, k.mods.length + 1);
                    m[m.length - 1] = new Project.Mod(i + 1, param, 0.25f);
                    k.mods = m;
                    v.s.touched();
                }
            });
        } else if (id == 4) {
            v.s.snapshot();
            Project.Mod[] m = new Project.Mod[k.mods.length - 1];
            for (int i = 0, n = 0; i < k.mods.length; i++) if (i != a) m[n++] = k.mods[i];
            k.mods = m;
            v.s.touched();
        }
    }
}

/** Tempo, swing, key and scale. */
final class TempoSheet extends Screen {
    private long[] taps = new long[0];

    @Override String title() { return "Tempo and key"; }

    @Override String help() { return "tempo"; }

    @Override float height(float width) { return 378; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        l += 20;
        r -= 20;
        float cx = (l + r) / 2;
        u.text("" + v.project().bpm, cx, t + 22, Ui.NUMBER, u.k.on, Ui.CENTRE);
        u.text("beats per minute", cx, t + 42, Ui.NOTE, u.k.faint, Ui.CENTRE);
        u.dragArea(1, 0, 0, cx - 70, t, cx + 70, t + 56);
        u.iconButton(2, -1, cx - 94, t + 28, "minus", false, true);
        u.iconButton(2, 1, cx + 94, t + 28, "plus", false, true);
        t += 64;
        u.button(3, 0, l, t, r, t + 40, "Tap the beat here", null, Ui.TONAL, true);
        t += 56;
        v.slider(-1, Params.M_SWING, l, t, r);
        t += 56;
        u.text("Key", l, t + 8, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        t += 22;
        float w = (r - l - 5 * 6) / 6;
        for (int i = 0; i < 12; i++) {
            float x = l + (i % 6) * (w + 6), y = t + i / 6 * 38;
            boolean on = i == v.project().key;
            u.round(x, y, x + w, y + 32, on ? 16 : 8, on ? u.k.second : u.k.high);
            u.text(Theory.KEYS[i], x + w / 2, y + 16, Ui.SMALL, on ? u.k.onSecond : u.k.soft, Ui.CENTRE);
            u.hit(4, i, 0, x, y - 3, x + w, y + 35);
        }
        t += 82;
        u.button(5, 0, l, t, r, t + 40, Theory.SCALE_NAMES[v.project().scale] + ": " + Theory.SCALE_MOODS[v.project().scale].toLowerCase(java.util.Locale.US), "down", Ui.OUTLINED, true);
        t += 48;
        u.text("Metronome", l, t + 24, Ui.BODY, u.k.on, Ui.LEFT);
        u.toggle(6, 0, r, t + 24, v.s.engine.click);
    }

    private int from;

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (phase == DOWN) { v.s.snapshot(); from = v.project().bpm; }
        else bpm(from + Math.round((dx - dy) / 4));
    }

    private void bpm(int n) { v.project().bpm = Project.range(n, Project.MIN_BPM, Project.MAX_BPM); v.s.touched(); }

    @Override void tap(int id, int a, int b, float x, float y) {
        final Project p = v.project();
        if (id == 6) v.s.engine.click = !v.s.engine.click;
        else if (id == 2) { v.s.snapshot(); bpm(p.bpm + a); }
        else if (id == 3) {
            long now = SystemClock.uptimeMillis();
            if (taps.length > 0 && now - taps[taps.length - 1] > 2000) taps = new long[0];
            taps = java.util.Arrays.copyOf(taps, taps.length + 1);
            taps[taps.length - 1] = now;
            if (taps.length > 2) { v.s.snapshot(); bpm((int) Math.round(60000.0 * (taps.length - 1) / (now - taps[0]))); }
        } else if (id == 4) { v.s.snapshot(); shift(p, a, p.scale); v.s.touched(); }
        else if (id == 5) v.choose("Scale", Theory.SCALE_NAMES, Theory.SCALE_MOODS, null, p.scale, new StudioView.Pick() {
            @Override public void picked(int i) { v.s.snapshot(); shift(p, p.key, i); v.s.touched(); }
        });
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    /** Moves the whole song to another key or scale. */
    static void shift(Project p, int key, int scale) {
        int by = ((key - p.key) % 12 + 18) % 12 - 6;
        boolean mood = scale != p.scale;
        int[] was = Theory.SCALES[Theory.parent(p.scale)], now = Theory.SCALES[Theory.parent(scale)];
        for (Project.Track t : p.tracks) {
            if (t.drums()) continue;
            for (Project.Clip c : t.clips) {
                if (c == null) continue;
                List<Project.Note> l = new java.util.ArrayList<>();
                for (Project.Note n : c.notes) {
                    Project.Note m = n.copy();
                    m.key = move(m.key, p.key, by, mood ? was : null, now);
                    l.add(m);
                }
                c.set(l);
            }
        }
        for (Project.Scene s : p.scenes) {
            Project.Chord[] c = s.chords.clone();
            for (int i = 0; i < c.length; i++) {
                Project.Chord n = null;
                int size = Math.max(3, Math.min(5, Theory.CHORDS[c[i].type].length));
                for (int d = 0; d < 7 && n == null; d++) { // chords of the old scale become the same step of the new one
                    Project.Chord k = Theory.diatonic(d, size, p.key, p.scale, c[i].steps);
                    if (k.root == c[i].root && k.type == c[i].type) n = Theory.diatonic(d, size, key, scale, c[i].steps);
                }
                c[i] = n != null ? n : new Project.Chord(Theory.mod(c[i].root + by, 12), c[i].type, c[i].steps);
            }
            s.chords = c;
        }
        p.key = key;
        p.scale = scale;
    }

    private static int move(int note, int key, int by, int[] was, int[] now) {
        if (was != null && was.length == now.length) {
            int in = Theory.mod(note - key, 12);
            for (int i = 0; i < was.length; i++) if (was[i] == in) { note += now[i] - was[i]; break; }
        }
        return Project.range(note + by, 0, 127);
    }
}
