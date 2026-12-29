package app.monogrid;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The step sequencer of the track page: one drum at a time, one bar in large steps, for one bar of the clip or for all of them at once. */
final class StepsPart extends Screen {
    static final int STEP = 1, BAR = 2, QUICK = 3, PAD = 4;
    private static final int T = Project.TICKS, NONE = 0, WAIT = 1, PAINT = 2, LOUD = 3, IDLE = 4;
    private static final String[] QUICKS = {"On every beat", "Between the beats", "On beats two and four", "Every second step", "Every step", "Nothing"},
            QUICK_ABOUT = {"Steps 1, 5, 9 and 13, like a house kick", "Steps 3, 7, 11 and 15, like an open hat", "Steps 5 and 13, like a snare or clap", "Eight steady hits", "Sixteen quick hits", "Clears this drum"};
    private static final int[] QUICK_STEPS = {0x1111, 0x4444, 0x1010, 0x5555, 0xFFFF, 0};

    /** Bar on show, or -1 for all bars together. */
    int bar = -1;
    private Project.Clip last;
    private float gl, gt, cw, ch;
    private int cols = 8, finger = -1, mode, from, seen;
    private float x0, y0;
    private boolean adding, saved;
    private String bubble;
    private List<Project.Note> was = new ArrayList<>(), now = new ArrayList<>();

    private NotesScreen notes() { return (NotesScreen) v.pages[StudioView.NOTES]; }

    private int row() { return Project.range(notes().row, 0, Params.PADS - 1); }

    private static int bars(Project.Clip c) { return (c.steps + 15) / 16; }

    /** Steps in one line. */
    static int columns(float width) { return width >= 660 ? 16 : 8; }

    /** Height with steps of this height. strip: with a line of small pads to choose a drum from. */
    float tall(float width, float step, boolean strip) {
        Project.Clip c = v.clip();
        boolean one = c == null || bars(c) < 2;
        return (strip ? 46 : 40) + (one || strip || width >= 400 ? 0 : 38) + 16 / columns(width) * (step + 16) + 2;
    }

    /** What the clip has at a step of the bar on show: its notes there, from every bar when all are shown. */
    private List<Project.Note> at(Project.Clip c, int key, int step) {
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) {
            int s = n.at / T;
            if (n.key == key && s < c.steps && s % 16 == step && (bar < 0 || s / 16 == bar)) l.add(n);
        }
        return l;
    }

    /** How often this step comes in the bars on show. */
    private int times(Project.Clip c, int step) {
        if (bar >= 0) return bar * 16 + step < c.steps ? 1 : 0;
        return (c.steps - step + 15) / 16;
    }

    private void check(Project.Clip c) {
        if (c != last || bar >= bars(c)) { if (last == null || bar >= bars(c)) bar = -1; last = c; }
        if (bars(c) == 1) bar = -1;
    }

    /** Small picture of a drum's bar, for its pad. */
    void pattern(Ui u, int key, float l, float t, float r, float b, int ink, int rest) {
        Project.Clip c = v.clip();
        if (c == null) return;
        check(c);
        boolean[] on = new boolean[16];
        for (Project.Note n : c.notes) if (n.key == key && n.at < c.steps * T && (bar < 0 || n.at / T / 16 == bar)) on[n.at / T % 16] = true;
        float w = (r - l + 1) / 16;
        for (int i = 0; i < 16; i++) u.round(l + i * w, on[i] ? t : b - 2, l + (i + 1) * w - 1, b, 1, on[i] ? ink : rest);
    }

    @Override void draw(Ui u, float l, float t, float r, float b) { draw(u, l, t, r, b, false); }

    void draw(Ui u, float l, float t, float r, float b, boolean strip) {
        Project.Track k = v.track();
        Project.Clip c = v.clip();
        Look q = u.k;
        if (c == null || !k.drums()) return;
        check(c);
        int row = row(), many = bars(c), sound = Drums.on(k, row);
        float a = l + 12, z = r - 12;
        String name = Drums.label(sound);
        if (strip) {
            float w = (z - a + 4) / Params.PADS;
            for (int i = 0; i < Params.PADS; i++) {
                float x = a + i * w;
                boolean on = i == row;
                u.round(x, t + 2, x + w - 4, t + 42, 10, on ? q.track(v.track) : u.hot(PAD, i, 0) ? q.highest : q.high);
                u.icon(Drums.picture(Drums.on(k, i)), x + w / 2 - 2, t + 18, 20, on ? q.onTrack(v.track) : q.soft);
                pattern(u, i, x + 5, t + 33, x + w - 9, t + 38, on ? q.onTrack(v.track) : q.track(v.track), on ? Look.mix(q.track(v.track), q.onTrack(v.track), 0.3f) : q.highest);
                u.hit(PAD, i, 0, x - 2, t, x + w - 2, t + 44);
            }
            u.spot("pads", a, t, z, t + 44);
            t += 46;
        }
        if (!strip || b - t >= 40 + 2 * 50) {
            float quick = u.chipWidth("Pattern", "roll"), end = z - quick;
            u.chip(QUICK, 0, end, t + 4, "Pattern", "roll", false);
            u.spot("quick", end - 2, t + 2, z + 2, t + 38);
            boolean beside = (strip || r - l >= 400) && many > 1;
            float w = Math.min(u.width(name, Ui.SUBHEAD), beside ? 90 : end - a - 40);
            if (strip) w = -42; // the small pads already say which drum it is
            else {
                u.icon(Drums.picture(sound), a + 12, t + 20, 22, q.track(v.track));
                u.text(name, a + 30, t + 20, Ui.SUBHEAD, q.on, Ui.LEFT, w);
            }
            if (beside) choose(u, c, a + 42 + w, t + 4, Math.min(end - 8, a + 42 + w + 54 + 44 * many));
            t += 40;
            if (many > 1 && !beside) { choose(u, c, a, t, z); t += 38; }
        }
        // The steps, in groups of four.
        cols = columns(r - l);
        int lines = 16 / cols, head = v.playing() ? (int) Math.floor(notes().playhead() / T) : -1;
        gl = a;
        gt = t + 12;
        cw = (z - a + 5 - (cols / 4 - 1) * 5) / cols;
        ch = Math.min(94, (b - gt + 10) / lines);
        u.spot("notes", a - 4, t, z + 4, gt + lines * ch - 12);
        for (int s = 0; s < 16; s++) {
            float x = left(s % cols), y = gt + s / cols * ch, x1 = x + cw - 5, y1 = y + ch - 16;
            int times = times(c, s);
            boolean plays = head >= 0 && head % 16 == s && (bar < 0 || head / 16 == bar);
            if (s % 4 == 0) u.text("" + (s / 4 + 1), x + 3, y - 7, Ui.TINY, q.faint, Ui.LEFT);
            int box = times == 0 ? Look.mix(q.surface, q.high, 0.4f) : plays ? Look.mix(q.highest, q.on, 0.25f) : s % 8 < 4 ? q.highest : q.high;
            List<Project.Note> on = times == 0 ? new ArrayList<Project.Note>() : at(c, row, s);
            if (on.isEmpty()) u.round(x, y, x1, y1, 9, box);
            else {
                Project.Note n = on.get(0);
                for (Project.Note m : on) if (m.vel > n.vel) n = m;
                boolean all = on.size() >= times;
                int ink = q.track(v.track);
                notes().hit(u, n, x, y, x1, y1, 9, plays ? Look.mix(ink, 0xFFFFFFFF, 0.35f) : all ? ink : Look.mix(q.trackBox(v.track), ink, 0.35f), q.trackBox(v.track));
                if (!all) u.outline(x, y, x1, y1, 9, ink, 1.5f); // only some of the bars have it
            }
            if (plays) u.outline(x, y, x1, y1, 9, q.on, 1.5f);
        }
        u.dragArea(STEP, 0, 0, a - 4, gt - 4, z + 4, gt + lines * ch);
        if (bubble != null) {
            float w = u.width(bubble, Ui.SMALL) + 24, cx = Math.max(l + w / 2 + 6, Math.min(r - w / 2 - 6, x0)), y = Math.max(20, y0 - 58);
            u.round(cx - w / 2, y - 15, cx + w / 2, y + 15, 15, q.on);
            u.text(bubble, cx, y, Ui.SMALL, q.surface, Ui.CENTRE);
        }
    }

    /** Which bar to work on. */
    private void choose(Ui u, Project.Clip c, float l, float t, float r) {
        int n = bars(c), head = v.playing() ? (int) Math.floor(notes().playhead() / T / 16) : -1;
        float first = Math.min(78, (r - l) * 0.3f), w = (r - l - first) / n;
        for (int i = -1; i < n; i++) {
            float x = i < 0 ? l : l + first + i * w, z = i < 0 ? l + first - 4 : x + w - (i < n - 1 ? 4 : 0);
            boolean on = i == bar;
            u.round(x, t, z, t + 32, 9, on ? u.k.second : u.hot(BAR, i, 0) ? u.k.highest : u.k.container);
            u.text(i < 0 ? first > 64 ? "All bars" : "All" : "" + (i + 1), (x + z) / 2, t + 16, Ui.SMALL, on ? u.k.onSecond : u.k.soft, Ui.CENTRE, z - x - 4);
            if (i >= 0 && i == head) u.round(x + 6, t + 27, z - 6, t + 29, 1, on ? u.k.onSecond : u.k.primary);
            u.hit(BAR, i, 0, x - 2, t - 3, z + 2, t + 35);
        }
        u.spot("bars", l - 2, t - 2, r + 2, t + 34);
    }

    private float left(int col) { return gl + col * cw + col / 4 * 5; }

    /** Step under a finger, the nearest one when it is outside. */
    private int step(float x, float y) {
        int col = 0, line = Project.range((int) Math.floor((y - gt) / ch), 0, 16 / cols - 1);
        while (col < cols - 1 && x >= left(col + 1) - 2) col++;
        return line * cols + col;
    }

    // ---- changing it ----

    private void save() { if (!saved) { v.s.snapshot(); saved = true; } }

    /** Fills or empties a step in the bars on show. */
    private void set(int step, boolean on) {
        Project.Clip c = v.clip();
        int key = row();
        boolean changed = false;
        List<Project.Note> l = new ArrayList<>();
        boolean[] has = new boolean[bars(c)];
        for (Project.Note n : c.notes) {
            int s = n.at / T;
            boolean here = n.key == key && s % 16 == step && s < c.steps && (bar < 0 || s / 16 == bar);
            if (here) has[s / 16] = true;
            if (here && !on) changed = true; else l.add(n);
        }
        if (on) for (int i = 0; i < has.length; i++) {
            if (has[i] || bar >= 0 && i != bar || i * 16 + step >= c.steps) continue;
            l.add(new Project.Note((i * 16 + step) * T, T, key, 80));
            changed = true;
        }
        if (!changed) return;
        save();
        c.set(l);
        v.s.touched();
    }

    private boolean full(int step) { Project.Clip c = v.clip(); int n = times(c, step); return n > 0 && at(c, row(), step).size() >= n; }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int f) {
        if (id != STEP) return;
        if (phase == DOWN) {
            if (finger >= 0 && mode != NONE) return;
            finger = f;
            mode = WAIT;
            saved = false;
            x0 = x;
            y0 = y;
            from = seen = step(x, y);
            return;
        }
        if (f != finger) return;
        if (phase == UP || v.clip() == null) { mode = NONE; finger = -1; bubble = null; return; }
        if (mode == WAIT) {
            if (dx * dx + dy * dy < 100) return;
            was = at(v.clip(), row(), from);
            now = was;
            mode = Math.abs(dy) > Math.abs(dx) ? was.isEmpty() ? IDLE : LOUD : PAINT;
            adding = !full(from);
            if (mode == PAINT) set(from, adding);
        }
        if (mode == PAINT) {
            int to = step(x, y), way = to >= seen ? 1 : -1;
            // Down to the other line is not a sweep over everything between.
            if (to / cols != seen / cols) seen = to;
            for (int s = seen; ; s += way) { set(s, adding); if (s == to) break; }
            seen = to;
        } else if (mode == LOUD) {
            List<Project.Note> made = new ArrayList<>();
            int by = Math.round((y0 - y) * 0.8f), top = 0;
            for (Project.Note n : was) { Project.Note m = n.copy(); m.vel = Project.range(n.vel + by, 1, 100); top = Math.max(top, m.vel); made.add(m); }
            bubble = "Loudness " + top;
            save();
            for (int i = 0; i < now.size(); i++) notes().swap(now.get(i), made.get(i));
            now = made;
            v.s.touched();
        }
        v.invalidate();
    }

    @Override boolean hold(int id, int a, int b, float x, float y) {
        if (id == PAD) { notes().row = a; v.open(new NotesPadSheet(a)); return true; }
        if (id != STEP || mode != WAIT || v.clip() == null || times(v.clip(), from) == 0) return false;
        saved = false;
        if (at(v.clip(), row(), from).isEmpty()) set(from, true);
        mode = IDLE;
        v.open(new NoteSheet(at(v.clip(), row(), from)));
        return true;
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        final Project.Clip c = v.clip();
        if (c == null) return;
        switch (id) {
            case STEP: {
                int s = step(x, y);
                if (times(c, s) == 0) break;
                saved = false;
                boolean on = !full(s);
                set(s, on);
                if (on && !v.playing()) v.preview(v.track, row(), 0.8f);
                break;
            }
            case BAR: bar = a; break;
            case PAD: notes().row = a; v.preview(v.track, a, 0.8f); break;
            case QUICK:
                v.choose(Drums.label(Drums.on(v.track(), row())) + (bar < 0 ? "" : ", bar " + (bar + 1)), QUICKS, QUICK_ABOUT, null, -1, new StudioView.Pick() {
                    @Override public void picked(int i) {
                        if (v.clip() != c) return;
                        saved = false;
                        for (int s = 0; s < 16; s++) set(s, (QUICK_STEPS[i] >> s & 1) != 0);
                        if (saved) v.sayUndo(QUICK_STEPS[i] == 0 ? "Cleared" : QUICKS[i] + ": " + Drums.label(Drums.on(v.track(), row())).toLowerCase(Locale.US));
                    }
                });
                break;
            default:
        }
        v.invalidate();
    }
}
