package app.monogrid;

import java.util.ArrayList;
import java.util.List;

/**
 * Edits the notes of one clip: a step grid for drums, a piano roll for everything else, and below either of them a lane
 * for loudness or any moving control. The grid is one touch area, so painting, moving, panning and pinching never fight.
 */
final class NotesScreen extends Screen {
    private static final int T = Project.TICKS;
    static final int TRACK = 1, SCENE = 2, TOOLS = 3, CHIP = 4, GRID = 5, NAMES = 6, VIEW = 7, LANE = 8, LANE_PICK = 9, MAKE = 10, EMPTY = 11, BEAT = 12,
            LANE_SMOOTH = 13, LANE_CLEAR = 14, LANE_OPEN = 15;
    /** Chips above the grid. */
    static final int C_LENGTH = 0, C_SELECT = 1, C_ERASE = 2, C_SNAP = 3, C_VIEW = 4, C_KEYS = 5, C_FOLLOW = 6, C_HEAR = 7,
            C_NONE = 10, C_EDIT = 11, C_COPY = 12, C_UP = 13, C_DOWN = 14, C_TIDY = 15, C_DELETE = 16;
    static final int[] SNAPS = {0, 12, 24, 16, 48};
    static final String[] SNAP_NAMES = {"Off", "1/32", "1/16", "Triplet", "1/8"};
    /** Lane that shows note loudness instead of a control. */
    static final int LOUDNESS = -1;

    /** Snap in ticks, 0 for none. */
    int snap = T;
    int lane = LOUDNESS;
    /** Null until the user decides: open where there is room. */
    Boolean laneOpen;
    /** The drum row that was touched last. */
    int row;
    /** Settings of the tools, kept while the app runs. */
    final Maker.Feel feel = new Maker.Feel();
    float vary = 0.35f, mangle = 0.4f, human = 0.3f, tighten = 1, density = 0.7f, slides = 0.35f, accents = 0.4f, octaves = 0.25f;
    int acidSteps = 16;

    boolean selecting, erasing, allKeys, follow = true;
    /** Steps across the screen. */
    float seen = 16;
    final List<Project.Note> sel = new ArrayList<>();

    // Where things were drawn last. sx is in steps, sy in dp.
    float gl, gt, gr, gb, stepW = 16, rowH = 22, lt, lb, cols = 16;
    private float drumH = 40, rollH = 22;
    float sx, sy;
    int[] rows = new int[0];
    private final int[] rowOf = new int[128];
    private boolean drums, centre;
    private int place = -1, lastLen;
    private Project.Clip last;
    private long movedAt, drawnAt;
    private float chipsWide;
    private float flingX, flingY;

    private static final int NONE = 0, WAIT = 1, PAN = 2, PINCH = 3, MOVING = 4, SIZING = 5, BOX = 6, ERASING = 7, PAINT = 8, LOUD = 9, IDLE = 10, DRAW = 11, VIEWING = 12;
    private int mode;
    private final float[] fx = new float[12], fy = new float[12];
    private final boolean[] down = new boolean[12];
    private int count;
    private float x0, y0, px, py, fingerX, fingerY;
    private double tick0;
    private int row0;
    private float content0;
    private boolean pinched, adding, changed, snapped;
    private Project.Note target;
    private List<Project.Note> work = new ArrayList<>(), rest = new ArrayList<>(), orig = new ArrayList<>();
    private float pinchX, pinchY;
    private double pinchTick;
    private float pinchRow;
    private int heard = -1;
    private Project.Note lastTap;
    private String bubble;

    /** Opens the lane of a control. */
    void showLane(int param) { lane = param; laneOpen = true; v.invalidate(); }

    @Override void shown() { place = -1; mode = NONE; count = 0; java.util.Arrays.fill(down, false); }

    @Override void hidden() { sel.clear(); mode = NONE; bubble = null; }

    // ---- names used here and in the sheets ----

    static String scene(Project p, int s) { return p.scenes[s].name.isEmpty() ? "Scene " + (s + 1) : p.scenes[s].name; }

    /** Name of a drum sound without its kit: "Snare". */
    static String sound(int id) {
        if (id < 0 || id >= Drums.NAMES.length) return "Sound";
        String n = Drums.NAMES[id];
        if (id / 8 == 15) return "Slice " + (id % 8 + 1);
        if (id < Drums.KITS.length * 8) n = n.substring(Drums.KITS[id / 8].length() + 1);
        return Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    static int soundOf(Project.Track k, int pad) { return Project.range(Math.round(k.p[Params.pad(pad, Params.P_SOUND)]), 0, Drums.NAMES.length - 1); }

    static String key(int midi) { return Theory.KEYS[midi % 12] + (midi / 12 - 1); }

    static String length(int steps) { return steps == 1 ? "1 step" : steps + " steps"; }

    /** Can a clip move this control on this track? */
    static boolean canMove(Project.Track k, int p) {
        if (p < 0 || p >= Params.COUNT || Params.stepped(p)) return false;
        return k.drums() ? p >= Params.FX || p >= Params.MACRO && p < Params.MACRO + Params.MACROS : p < Params.PAD;
    }

    /** Full name of a control, so that two of a kind can be told apart. */
    static String control(Project.Track k, int p) {
        if (p == LOUDNESS) return "Loudness";
        String n = Params.NAME[p], s = n.toLowerCase(java.util.Locale.US);
        if (p < Params.OSCS * Params.OSC_SIZE) return "Oscillator " + (p / Params.OSC_SIZE + 1) + " " + s;
        if (p >= Params.FILTER && p < Params.FILTER + 2 * Params.FILTER_SIZE) return (p < Params.FILTER + Params.FILTER_SIZE ? "Filter " : "Filter 2 ") + s;
        if (p >= Params.ENV && p < Params.ENV + 3 * Params.ENV_SIZE) return new String[]{"Volume", "Filter", "Extra"}[(p - Params.ENV) / Params.ENV_SIZE] + " envelope " + s;
        if (p >= Params.LFO && p < Params.LFO + Params.LFOS * Params.LFO_SIZE) return "LFO " + ((p - Params.LFO) / Params.LFO_SIZE + 1) + " " + s;
        if (p >= Params.MACRO && p < Params.MACRO + Params.MACROS) return k.macros[p - Params.MACRO];
        if (p >= Params.FX && p < Params.PATCH_END) return Params.FX_NAMES[(p - Params.FX) / Params.FX_SIZE] + " " + s;
        if (p == Params.SWEEP) return "Filter sweep";
        if (p >= Params.PAD) return sound(soundOf(k, (p - Params.PAD) / Params.PAD_SIZE)) + " " + s;
        return n;
    }

    String snapName() { for (int i = 0; i < SNAPS.length; i++) if (SNAPS[i] == snap) return SNAP_NAMES[i]; return "Off"; }

    // ---- drawing ----

    @Override void draw(Ui u, float l, float t, float r, float b) {
        final Project.Track k = v.track();
        Project.Clip c = v.clip();
        boolean wide = r - l >= 560;
        drums = k.drums();
        int here = v.track * Project.SCENES + v.scene;
        if (here != place || c != last) {
            if (here != place) { sx = 0; centre = true; }
            place = here;
            last = c;
            sel.clear();
            if (mode != NONE) mode = IDLE;
        }
        header(u, k, c, l, t, r, wide);
        t += 48;
        if (c == null) { bubble = null; empty(u, k, l, t, r, b); return; }
        if (!wide) { chips(u, k, c, l, t, r); t += 40; }
        if (lane != LOUDNESS && !canMove(k, lane)) lane = LOUDNESS;
        boolean open = laneOpen != null ? laneOpen : b - t >= 300;
        float side = wide ? 104 : drums ? 86 : 44, end = b - 8, height = b - t < 260 ? 48 : b - t > 700 ? 88 : 64;
        if (drums && open) end = Math.min(end, t + 44 + Params.PADS * 64 + height + 40); // on big screens the lane stays close to the grid
        gl = l + side;
        gr = r - 8;
        // The lane first, from the bottom up.
        if (open) { lb = end; lt = end - height; end = wide ? lt - 6 : lt - 36; } else { lt = lb = end; end -= 32; }
        geometry(u, c, t, end);
        ruler(u, k, c, t);
        if (drums) grid(u, k, c, l); else roll(u, k, c, l);
        laneBar(u, k, c, l, end, r, side, wide, open);
        if (open) lane(u, k, c);
        if (bubble != null && mode != NONE && mode != PINCH && mode != PAN) bubble(u, l, r);
        drawnAt = u.now;
        if (Math.abs(flingX) + Math.abs(flingY) > 0.001f || mode >= MOVING) v.postInvalidateOnAnimation();
    }

    private void header(Ui u, Project.Track k, Project.Clip c, float l, float t, float r, boolean wide) {
        float cy = t + 24, tools = r - 12 - 86;
        if (c != null) u.button(TOOLS, 0, tools, cy - 17, r - 12, cy + 17, "Tools", "tune", Ui.TONAL, true); else tools = r - 12;
        float room = wide ? 250 : tools - l - 20, first = Math.round(room * 0.56f), x = l + 12;
        if (u.hot(TRACK, 0, 0)) u.round(x - 4, cy - 21, x + first - 4, cy + 21, 12, u.k.high);
        u.round(x, cy - 17, x + 34, cy + 17, 10, u.k.trackBox(v.track));
        u.icon(Icons.track(k), x + 17, cy, 20, u.k.onTrackBox(v.track));
        float w = first - 34 - 8 - 20, name = Math.min(w, u.width(k.name, Ui.LABEL));
        u.text(k.name, x + 42, cy - 8, Ui.LABEL, u.k.on, Ui.LEFT, w);
        u.icon("down", x + 42 + name + 9, cy - 7, 13, u.k.soft);
        u.text(k.patch.isEmpty() ? Project.ROLE_NAMES[k.role] : k.patch, x + 42, cy + 9, Ui.TINY, u.k.faint, Ui.LEFT, w + 12);
        u.hit(TRACK, 0, 0, l, t, x + first - 4, t + 48);
        x += first;
        w = room - first - 20;
        String s = scene(v.project(), v.scene);
        if (u.hot(SCENE, 0, 0)) u.round(x - 6, cy - 21, x + room - first - 4, cy + 21, 12, u.k.high);
        u.text(s, x, cy - 8, Ui.LABEL, u.k.on, Ui.LEFT, w);
        u.icon("down", x + Math.min(w, u.width(s, Ui.LABEL)) + 9, cy - 7, 13, u.k.soft);
        u.text(c == null ? "No part here" : length(c.steps) + (c.speed == 2 ? "" : ", " + Project.SPEED_NAMES[c.speed].toLowerCase(java.util.Locale.US)),
                x, cy + 9, Ui.TINY, u.k.faint, Ui.LEFT, w + 14);
        u.hit(SCENE, 0, 0, x - 6, t, x + room - first - 4, t + 48);
        if (wide && c != null) chips(u, k, c, l + 12 + room - 8, t + 4, tools - 10);
    }

    /** One line of chips: tools for the grid, or what can be done with the selected notes. */
    private void chips(Ui u, Project.Track k, Project.Clip c, float l, float t, float r) {
        Ui.Scroll s = u.scroll(sel.isEmpty() ? "notes chips" : "notes chips selected", l, t, r, t + 40, chipsWide, 40, -1);
        float x = l + 12 - s.x, from = x;
        t += 4;
        if (!sel.isEmpty()) {
            x = u.chip(CHIP, C_NONE, x, t, sel.size() + " selected", "close", true);
            x = u.chip(CHIP, C_DELETE, x, t, "Delete", "trash", false);
            x = u.chip(CHIP, C_EDIT, x, t, "Edit", "edit", false);
            x = u.chip(CHIP, C_COPY, x, t, "Copy", "copy", false);
            x = u.chip(CHIP, C_UP, x, t, "Octave up", "up", false);
            x = u.chip(CHIP, C_DOWN, x, t, "Octave down", "down", false);
            x = u.chip(CHIP, C_TIDY, x, t, "Snap to grid", "grid", false);
        } else {
            if (v.playing() && !v.s.engine.song && v.s.engine.sceneOf(v.track) != v.scene)
                x = u.chip(CHIP, C_HEAR, x, t, v.s.engine.queuedOf(v.track) == v.scene ? "Starts soon" : "Hear this", "play", v.s.engine.queuedOf(v.track) == v.scene);
            x = u.chip(CHIP, C_LENGTH, x, t, "Length", "timeline", false);
            if (!drums) {
                x = u.chip(CHIP, C_SELECT, x, t, "Select", null, selecting);
                x = u.chip(CHIP, C_ERASE, x, t, "Erase", null, erasing);
            }
            x = u.chip(CHIP, C_SNAP, x, t, "Snap " + snapName().toLowerCase(java.util.Locale.US), null, false);
            x = u.chip(CHIP, C_VIEW, x, t, "View " + Math.round(cols > 0 ? Math.min(seen, 128) : 16), "search", false);
            if (!drums) x = u.chip(CHIP, C_KEYS, x, t, "All keys", null, allKeys);
            x = u.chip(CHIP, C_FOLLOW, x, t, "Follow", null, follow);
        }
        chipsWide = x - from + 16;
        u.endScroll();
    }

    private void empty(Ui u, Project.Track k, float l, float t, float r, float b) {
        float cx = (l + r) / 2;
        int n = drums ? 3 : 2;
        boolean side = r - l >= 344;
        float w = 104, wide = side ? n * w + (n - 1) * 8 : 200, tall = 34 + 26 + 40 + (side ? 40 : n * 48 - 8), y = Math.max(t + 4, t + (b - t - tall) * 0.42f);
        u.icon(Icons.track(k), cx, y + 12, 28, u.k.faint);
        u.text("Nothing here yet", cx, y + 46, Ui.HEAD, u.k.on, Ui.CENTRE);
        u.text(drums ? "Get a finished beat, or build your own" : "Get a finished part, or write your own", cx, y + 68, Ui.NOTE, u.k.soft, Ui.CENTRE);
        float x = cx - wide / 2;
        y += 92;
        String[] names = {"Make a part", "Empty clip", "Tap a beat"}, icons = {"magic", null, null};
        for (int i = 0; i < n; i++) {
            u.button(MAKE + i, 0, x, y, side ? x + w : x + wide, y + 40, names[i], side ? null : icons[i], i == 0 ? Ui.TONAL : Ui.OUTLINED, true);
            if (side) x += w + 8; else y += 48;
        }
    }

    private void geometry(Ui u, Project.Clip c, float t, float b) {
        boolean longer;
        if (drums) {
            seen = seen <= 11 ? 8 : seen <= 23 ? 16 : 32;
            cols = Math.max(8, Math.min(seen, c.steps));
        } else cols = Math.max(4, Math.min(seen, Math.max(8, c.steps)));
        longer = c.steps > cols + 0.01f;
        gt = t + 20 + (longer ? 20 : 0);
        gb = b;
        stepW = (gr - gl) / cols;
        long now = u.now;
        float ms = Math.min(40, now - drawnAt);
        if (mode == NONE && (flingX != 0 || flingY != 0)) {
            sx -= flingX * ms / stepW;
            sy -= flingY * ms;
            float q = (float) Math.exp(-ms / 260);
            flingX *= q;
            flingY *= q;
            if (Math.abs(flingX) + Math.abs(flingY) < 0.02f) flingX = flingY = 0;
            movedAt = now;
        }
        if ((mode == MOVING || mode == SIZING || mode == BOX) && changed) { // the page moves along at the edges
            float by = ms * 0.012f;
            if (fingerX > gr - 18) sx += by; else if (fingerX < gl + 12 && sx > 0) sx -= by;
            if (fingerY > gb - 14 && mode != SIZING) sy += by * 14; else if (fingerY < gt + 10 && mode != SIZING) sy -= by * 14;
        }
        // Follow the music, a screen at a time.
        double at = playhead();
        if (follow && at >= 0 && mode == NONE && now - movedAt > 1500 && longer) {
            float s = (float) (at / T);
            if (s < sx - 0.01f || s >= sx + cols) sx = (float) Math.floor(s / cols) * cols;
        }
        if (drums) {
            rowH = Math.min(64, Math.max(20, (gb - gt) / Params.PADS));
            gb = Math.min(gb, gt + rowH * Params.PADS);
        } else { rowH = rollH; rows(c); }
        clamp(c);
    }

    private void clamp(Project.Clip c) {
        sx = Math.max(0, Math.min(Math.max(0, c.steps - cols), sx));
        sy = Math.max(0, Math.min(Math.max(0, (drums ? Params.PADS : rows.length) * rowH - (gb - gt)), sy));
    }

    /** Which keys have a row, from high to low. Folded to the scale, plus every other note that is in use. Fixed while a finger is down. */
    private void rows(Project.Clip c) {
        if (mode != NONE && mode != PAN && mode != PINCH && rows.length > 0) return;
        Project p = v.project();
        int low = 24, high = 96;
        boolean[] used = new boolean[128];
        for (Project.Note n : c.notes) { used[n.key] = true; low = Math.min(low, n.key); high = Math.max(high, n.key); }
        int[] out = new int[128];
        int n = 0;
        for (int m = high; m >= low; m--) if (allKeys || p.scale == 0 || used[m] || Theory.fits(m, p.key, p.scale)) out[n++] = m;
        out = java.util.Arrays.copyOf(out, n);
        if (!centre && java.util.Arrays.equals(out, rows)) return;
        float half = (gb - gt) / 2;
        int middle = rows.length == 0 ? 60 : rows[Math.max(0, Math.min(rows.length - 1, (int) ((sy + half) / rowH)))];
        float off = rows.length == 0 ? 0 : sy + half - indexOf(rows, middle) * rowH;
        if (centre) { // where the notes are
            int lo = 128, hi = -1;
            for (Project.Note x : c.notes) { lo = Math.min(lo, x.key); hi = Math.max(hi, x.key); }
            middle = hi >= 0 ? (lo + hi) / 2 : v.track().role == Project.BASS ? 40 : 64;
            off = rowH / 2;
            if (hi >= 0 && (indexOf(out, lo) - indexOf(out, hi) + 1) * rowH > gb - gt - 4) { // they do not all fit: where most of them are
                int[] all = new int[c.notes.length];
                for (int i = 0; i < all.length; i++) all[i] = c.notes[i].key;
                java.util.Arrays.sort(all);
                middle = all[all.length / 2];
            }
            centre = false;
        }
        rows = out;
        sy = indexOf(rows, middle) * rowH + off - half;
        java.util.Arrays.fill(rowOf, -1);
        for (int i = 0; i < rows.length; i++) rowOf[rows[i]] = i;
    }

    /** Row of a key, or the nearest one below it. */
    private static int indexOf(int[] rows, int key) {
        for (int i = 0; i < rows.length; i++) if (rows[i] <= key) return i;
        return Math.max(0, rows.length - 1);
    }

    /** Place in this clip that is heard now, in ticks, or -1. */
    private double playhead() { return v.playing() && v.s.engine.sceneOf(v.track) == v.scene ? v.s.engine.clipTick(v.track, v.tick()) : -1; }

    private float x(double tick) { return gl + (float) (tick / T - sx) * stepW; }

    private float y(int index) { return gt + index * rowH - sy; }

    /** Overview of a long clip, bar numbers and chords. */
    private void ruler(Ui u, Project.Track k, Project.Clip c, float t) {
        Look q = u.k;
        if (c.steps > cols + 0.01f) {
            float w = gr - gl, top = t + 2, bottom = t + 18;
            u.round(gl, top, gr, bottom, 5, q.container);
            float a = gl + w * sx / c.steps, z = gl + w * Math.min(c.steps, sx + cols) / c.steps;
            u.round(a, top, z, bottom, 5, q.highest);
            int lo = 127, hi = 0;
            for (Project.Note n : c.notes) { lo = Math.min(lo, n.key); hi = Math.max(hi, n.key); }
            u.fill.setColor(q.track(v.track));
            for (Project.Note n : c.notes) {
                if (n.at >= c.steps * T) continue;
                float x = gl + w * n.at / (c.steps * T), h = drums ? bottom - 3 - (7 - n.key) * 1.4f : bottom - 4 - (n.key - lo) * 9f / Math.max(1, hi - lo);
                u.c.drawRect(x, h - 1, Math.max(x + 1.2f, x + w * (drums ? 8 : n.len) / (c.steps * T) - 0.4f), h + 0.6f, u.fill);
            }
            u.outline(a, top, z, bottom, 5, q.soft, 1.2f);
            double at = playhead();
            if (at >= 0) { float x = gl + w * (float) at / (c.steps * T); u.rule(x, top, x, bottom, q.on, 1.5f); }
            u.dragArea(VIEW, 0, 0, gl - 4, t - 2, gr + 4, t + 34);
            t += 20;
        }
        u.clip(gl - 2, t, gr, t + 20);
        float speed = Project.SPEEDS[c.speed];
        Project.Chord[] chords = drums ? new Project.Chord[0] : v.project().scenes[v.scene].chords;
        int total = Theory.total(chords);
        boolean beats = stepW * 4 >= 30;
        List<float[]> taken = new ArrayList<>();
        if (total > 0) {
            int at = 0;
            for (int i = 0; at < c.steps / speed && i < 256; at += chords[i % chords.length].steps, i++) {
                Project.Chord h = chords[i % chords.length];
                float a = x(at * speed * T), z = x(Math.min(c.steps, (at + h.steps) * speed) * T);
                if (z <= gl || a >= gr) continue;
                float tx = Math.max(a, gl) + 3;
                if (z - tx > 18) { u.text(Theory.name(h), tx, t + 10, Ui.TINY, q.dark ? q.track(v.track) : q.onTrackBox(v.track), Ui.LEFT, z - tx); taken.add(new float[]{tx - 4, tx + u.width(Theory.name(h), Ui.TINY) + 5}); }
            }
        }
        for (int s = 0; s < c.steps; s += beats ? 4 : 16) {
            float x = x(s * T);
            if (x < gl - 30 || x > gr) continue;
            String number = s / 16 + 1 + (beats ? "." + (s / 4 % 4 + 1) : "");
            boolean free = true;
            for (float[] f : taken) free &= x + 3 > f[1] || x + 3 + u.width(number, Ui.TINY) < f[0];
            if (free) u.text(number, x + 3, t + 10, Ui.TINY, s % 16 == 0 ? q.soft : q.faint, Ui.LEFT);
        }
        u.unclip();
    }

    // ---- drums ----

    private void grid(Ui u, Project.Track k, Project.Clip c, float l) {
        Look q = u.k;
        float[] peaks = v.s.engine.padPeaks(v.track);
        boolean scrolls = Params.PADS * rowH > gb - gt + 1;
        u.clip(l, gt, gl, gb);
        for (int p = 0; p < Params.PADS; p++) {
            float t = y(p), cy = t + rowH / 2;
            int s = soundOf(k, p);
            boolean off = k.p[Params.pad(p, Params.P_LEVEL)] <= 0.001f;
            if (p == row) u.round(l + 4, t + 1, gl - 4, t + rowH - 1, 8, q.high);
            if (peaks[p] > 0.05f) u.round(l + 4, t + 1, gl - 4, t + rowH - 1, 8, Look.fade(q.track(v.track), Math.min(0.3f, peaks[p] * 0.4f)));
            int ink = off ? q.faint : p == row ? q.on : q.soft;
            u.icon(off ? "mute" : Drums.PICTURES[s], l + 18, cy, 17, ink);
            String name = sound(s);
            int cut = name.lastIndexOf(' ');
            float room = gl - l - 36;
            if (cut > 0 && rowH >= 30 && u.width(name, Ui.TINY) > room) { // two lines where they fit
                u.text(name.substring(0, cut), l + 31, cy - 7, Ui.TINY, ink, Ui.LEFT, room);
                u.text(name.substring(cut + 1), l + 31, cy + 7, Ui.TINY, ink, Ui.LEFT, room);
            } else u.text(name, l + 31, cy, Ui.TINY, ink, Ui.LEFT, room);
        }
        u.unclip();
        u.dragArea(NAMES, 0, 0, l, gt, gl - 1, gb);
        u.clip(gl, gt, gr, gb);
        int from = (int) sx, to = Math.min(c.steps, (int) Math.ceil(sx + cols));
        float gap = stepW > 12 ? 1 : 0.6f, round = Math.min(5, stepW / 4);
        double at = playhead();
        int now = at < 0 ? -1 : (int) (at / T);
        int even = q.container, odd = q.dark ? q.highest : Look.mix(q.highest, q.on, 0.06f);
        for (int s = from; s < to; s++) {
            int color = (s / 4 & 1) == 0 ? odd : even;
            if (s == now) color = Look.mix(color, q.on, 0.12f);
            for (int p = 0; p < Params.PADS; p++) u.round(x(s * T) + gap, y(p) + 1.5f, x((s + 1) * T) - gap, y(p) + rowH - 1.5f, round, color);
        }
        Project.Note[] notes = c.notes;
        int main = q.track(v.track), box = Look.mix(q.trackBox(v.track), main, q.dark ? 0.12f : 0.22f);
        for (int i = 0; i < notes.length; i++) {
            Project.Note n = notes[i];
            if (n.at >= c.steps * T || n.key > 7) continue;
            // As wide as a step, or until the next hit in this row when that comes sooner.
            float len = n.roll > 1 ? Math.max(6, n.len) : T;
            for (int j = i + 1; j < notes.length && notes[j].at < n.at + len; j++) if (notes[j].key == n.key && notes[j].at > n.at) { len = notes[j].at - n.at; break; }
            float a = x(n.at) + gap, z = Math.min(x(n.at + len), x(c.steps * T)) - gap, t = y(n.key) + 1.5f, b = y(n.key) + rowH - 1.5f;
            if (z < gl || a > gr) continue;
            float glow = at >= n.at && at < n.at + 30 ? 1 - (float) (at - n.at) / 30 : 0;
            hit(u, n, a, t, Math.max(a + 2.5f, z), b, round, Look.mix(main, 0xFFFFFFFF, glow * 0.6f), box);
        }
        if (at >= 0) { float x = x(at); u.rule(x, gt, x, gb, Look.fade(q.on, 0.75f), 1.5f); }
        if (c.notes.length == 0 && mode == NONE) note(u, "Tap to place a hit, drag sideways to paint");
        u.unclip();
        u.dragArea(GRID, 0, 0, gl, gt, gr + 8, gb);
    }

    /** One drum hit: filled from the bottom as far as it is loud, cut where it repeats. */
    private void hit(Ui u, Project.Note n, float a, float t, float z, float b, float round, int color, int box) {
        float level = 0.16f + 0.84f * n.vel / 100f;
        u.round(a, t, z, b, round, box);
        int ink = n.chance < 100 ? Look.mix(box, color, 0.25f + 0.6f * n.chance / 100f) : color;
        if (n.roll > 1) { // every repeat with its own loudness
            float w = (z - a) / n.roll;
            for (int i = 0; i < n.roll; i++) {
                float k = n.ramp / 100f, f = i / (n.roll - 1f), q = level * (k > 0 ? 1 - k * (1 - f) : 1 + k * f);
                float cut = w > 3 ? 0.6f : 0.25f;
                u.round(a + i * w + (i > 0 ? cut : 0), b - (b - t) * Math.max(0.1f, q), a + (i + 1) * w - (i < n.roll - 1 ? cut : 0), b, Math.min(2, round), ink);
            }
        } else u.round(a, b - (b - t) * level, z, b, round, ink);
        marks(u, n, a, t, z, b, u.k.onTrack(v.track), n.vel > 80 || n.roll > 1 && n.ramp == 0 ? u.k.onTrack(v.track) : u.k.onTrackBox(v.track));
    }

    /** Small signs for chance, turns and pitch. */
    private void marks(Ui u, Project.Note n, float a, float t, float z, float b, int ink, int top) {
        float w = z - a, cx = (a + z) / 2;
        if (b - t < 14 || w < 8) return;
        if (drums && n.bend != 0 && b - t > 22) {
            float y = b - 7, d = n.bend > 0 ? -2.5f : 2.5f;
            u.rule(cx - 3, y - d / 2, cx, y + d / 2, ink, 1.4f);
            u.rule(cx, y + d / 2, cx + 3, y - d / 2, ink, 1.4f);
        }
        float y = t + 5.5f;
        if (n.of > 1) { // one dot per turn, the playing one filled
            if (w >= n.of * 4) for (int i = 0; i < n.of; i++) u.dot(cx + (i - (n.of - 1) / 2f) * 4, y, i == n.turn - 1 ? 1.6f : 0.7f, top);
            else u.dot(cx, y, 1.6f, top);
        } else if (n.chance < 100) { u.stroke.setColor(top); u.stroke.setStrokeWidth(1.2f); u.c.drawCircle(cx, y, 2.2f, u.stroke); }
    }

    /** Quiet hint in the middle of an empty grid. */
    private void note(Ui u, String s) {
        float cx = (gl + gr) / 2, cy = (gt + gb) / 2, w = Math.min(gr - gl - 8, u.width(s, Ui.NOTE) + 24);
        List<String> lines = u.wrap(s, w - 20, Ui.NOTE);
        float h = lines.size() * 17 + 14;
        u.round(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2, 12, u.k.low);
        for (int i = 0; i < lines.size(); i++) u.text(lines.get(i), cx, cy - h / 2 + 7 + 8.5f + i * 17, Ui.NOTE, u.k.soft, Ui.CENTRE);
    }

    // ---- piano roll ----

    private static boolean black(int midi) { int k = midi % 12; return k == 1 || k == 3 || k == 6 || k == 8 || k == 10; }

    private void roll(Ui u, Project.Track k, Project.Clip c, float l) {
        Look q = u.k;
        Project p = v.project();
        double at = playhead();
        int from = Math.max(0, (int) (sy / rowH)), to = Math.min(rows.length, (int) Math.ceil((sy + gb - gt) / rowH));
        int main = q.track(v.track), box = q.trackBox(v.track);
        // Keys.
        u.clip(l, gt, gl, gb);
        float kl = l + 6, kr = gl - 3;
        for (int i = from; i < to; i++) {
            int m = rows[i];
            boolean root = m % 12 == p.key, on = m == heard, fits = p.scale == 0 || Theory.fits(m, p.key, p.scale), dark = black(m);
            if (!on) for (Project.Note n : c.notes) if (n.key == m && at >= n.at && at < n.at + n.len) on = true;
            int color = on ? main : root ? box : dark ? Look.mix(q.low, 0xFF000000, q.dark ? 0.35f : 0.13f) : q.highest;
            u.round(kl, y(i) + 0.75f, kr, y(i) + rowH - 0.75f, 4, color);
            if (rowH >= 13 && (root || fits && rowH >= 15 || on))
                u.text(root ? key(m) : Theory.KEYS[m % 12], kr - 6, y(i) + rowH / 2, Ui.TINY, on ? q.onTrack(v.track) : root ? q.onTrackBox(v.track) : dark ? q.faint : q.soft, Ui.RIGHT);
        }
        u.unclip();
        u.dragArea(NAMES, 0, 0, l, gt, gl - 1, gb);
        // Rows, with the notes of each chord softly lit.
        u.clip(gl, gt, gr, gb);
        float end = Math.min(gr, x(c.steps * T));
        for (int i = from; i < to; i++) {
            int m = rows[i];
            boolean off = p.scale != 0 && !Theory.fits(m, p.key, p.scale);
            u.fill.setColor(off ? q.surface : m % 12 == p.key ? q.high : q.low);
            u.c.drawRect(gl, y(i) + 0.5f, end, y(i) + rowH - 0.5f, u.fill);
        }
        Project.Chord[] chords = p.scenes[v.scene].chords;
        float speed = Project.SPEEDS[c.speed];
        int lit = Look.fade(main, q.dark ? 0.15f : 0.17f);
        if (Theory.total(chords) > 0) for (int s = 0, i = 0; s < c.steps / speed && i < 256; s += chords[i % chords.length].steps, i++) {
            Project.Chord h = chords[i % chords.length];
            float a = Math.max(gl, x(s * speed * T)), z = Math.min(end, x((s + h.steps) * speed * T));
            if (z <= a) continue;
            u.fill.setColor(lit);
            for (int y = from; y < to; y++) if (Theory.in(h, rows[y])) u.c.drawRect(a, y(y) + 0.5f, z, y(y) + rowH - 0.5f, u.fill);
        }
        for (int s = (int) sx; s <= Math.min(c.steps, sx + cols + 1); s++) {
            boolean bar = s % 16 == 0, beat = s % 4 == 0;
            if (!beat && stepW < 11 || !bar && stepW < 3.5f) continue;
            float x = x(s * T);
            u.rule(x, gt, x, gb, bar ? Look.mix(q.line, q.faint, 0.35f) : beat ? q.line : Look.mix(q.surface, q.line, 0.45f), bar ? 1.2f : 0.7f);
        }
        boolean above = false, below = false;
        for (Project.Note n : c.notes) {
            if (n.at >= c.steps * T || rowOf[n.key] < 0) continue;
            float a = x(n.at) + 0.5f, z = Math.min(end, x(n.at + n.len)) - 0.5f, t = y(rowOf[n.key]) + 1, b = t + rowH - 2;
            if (z < gl || a > gr) continue;
            if (b < gt + 4) above = true;
            if (t > gb - 4) below = true;
            z = Math.max(z, a + 3);
            boolean on = at >= n.at && at < n.at + n.len, chosen = sel.contains(n);
            int color = Look.mix(box, main, 0.4f + 0.6f * n.vel / 100f), ink = n.vel > 45 ? q.onTrack(v.track) : q.onTrackBox(v.track);
            if (on) color = Look.mix(color, 0xFFFFFFFF, 0.45f);
            if (n.chance < 100) color = Look.mix(q.low, color, 0.35f + 0.5f * n.chance / 100f);
            u.round(a, t, z, b, Math.min(4, rowH / 4), color);
            if (n.roll > 1) for (int i = 1; i < n.roll; i++) { float x = a + (z - a) * i / n.roll; u.rule(x, t + 1, x, b - 1, Look.fade(q.surface, 0.8f), z - a > n.roll * 4 ? 1.4f : 0.6f); }
            float text = a + 5;
            if (n.bend == 1 && rowH >= 12) { u.rule(a + 3, b - 4, a + 8, t + 4, ink, 1.5f); text += 7; }
            if (rowH >= 15 && z - text > 18 && n.roll < 5) u.text(Theory.KEYS[n.key % 12], text, (t + b) / 2, Ui.TINY, ink, Ui.LEFT);
            if (n.of > 1 || n.chance < 100) marks(u, n, Math.max(a, z - 18), t, z, b, ink, ink);
            if (chosen) {
                u.outline(a - 1, t - 1, z + 1, b + 1, 5, q.on, 1.8f);
                if (z - a > 12) u.rule(z - 4, t + rowH * 0.3f, z - 4, b - rowH * 0.3f, ink, 1.6f);
            }
        }
        if (mode == BOX) {
            float a = x(tick0), t = gt + content0 - sy;
            u.round(Math.min(a, fingerX), Math.min(t, fingerY), Math.max(a, fingerX), Math.max(t, fingerY), 4, Look.fade(q.primary, 0.16f));
            u.outline(Math.min(a, fingerX), Math.min(t, fingerY), Math.max(a, fingerX), Math.max(t, fingerY), 4, q.primary, 1.2f);
        }
        if (at >= 0) { float x = x(at); u.rule(x, gt, x, gb, Look.fade(q.on, 0.75f), 1.5f); }
        // Notes hidden above or below.
        if (above) more(u, "up", gt + 13);
        if (below) more(u, "down", gb - 13);
        if (c.notes.length == 0 && mode == NONE) note(u, Theory.total(chords) > 0 ? "Tap to add a note. Lit rows fit the chord." : "Tap to add a note");
        u.unclip();
        u.dragArea(GRID, 0, 0, gl, gt, gr + 8, gb);
    }

    private void more(Ui u, String icon, float y) {
        u.dot(gr - 14, y, 9, u.k.highest);
        u.icon(icon, gr - 14, y, 14, u.k.soft);
    }

    // ---- lane ----

    private void laneBar(Ui u, Project.Track k, Project.Clip c, float l, float t, float r, float side, boolean wide, boolean open) {
        Look q = u.k;
        String name = control(k, lane), more = lane == LOUDNESS && drums ? sound(soundOf(k, row)) : null;
        Project.Lane a = lane == LOUDNESS ? null : c.lane(lane);
        if (wide && open) { // beside the lane
            t = lt - 2;
            float w = side - 14 - 18 - 6;
            List<String> n = u.wrap(name, w, Ui.SMALL);
            boolean two = n.size() > 1 && more == null;
            u.text(two ? n.get(0) : name, l + 12, t + 9, Ui.SMALL, q.on, Ui.LEFT, w);
            if (two) u.text(name.substring(n.get(0).length()).trim(), l + 12, t + 24, Ui.SMALL, q.on, Ui.LEFT, w);
            if (more != null) u.text(more, l + 12, t + 24, Ui.TINY, q.faint, Ui.LEFT, w);
            u.icon("down", gl - 14, t + 9, 14, q.soft);
            u.hit(LANE_PICK, 0, 0, l, t - 4, gl, t + 26);
            float y = lb - 9;
            if (a != null) {
                small(u, LANE_SMOOTH, l + 20, y, a.smooth ? "wave" : "stop", a.smooth);
                small(u, LANE_CLEAR, l + 50, y, "trash", false);
            }
            small(u, LANE_OPEN, gl - 16, y, "close", false);
            return;
        }
        float cy = t + 18, x = l + 12, room = r - x - 44 - (a != null && open ? u.width("Smooth", Ui.SMALL) + 112 : 0);
        if (u.hot(LANE_PICK, 0, 0)) u.round(l + 6, cy - 14, x + room, cy + 14, 8, q.high);
        u.text(name, x, cy, Ui.SMALL, q.on, Ui.LEFT, room - 18);
        x += Math.min(room - 18, u.width(name, Ui.SMALL)) + 10;
        u.icon("down", x, cy + 1, 14, q.soft);
        if (more != null && x + 10 + u.width(more, Ui.SMALL) < l + room) u.text(more, x + 14, cy, Ui.NOTE, q.faint, Ui.LEFT);
        u.hit(LANE_PICK, 0, 0, l, cy - 18, l + 12 + room, cy + 18);
        x = r - 24;
        if (u.hot(LANE_OPEN, 0, 0)) u.round(x - 14, cy - 14, x + 14, cy + 14, 14, q.high);
        u.icon(open ? "down" : "up", x, cy, 18, q.soft);
        u.hit(LANE_OPEN, 0, 0, x - 20, cy - 18, r, cy + 18);
        if (a == null || !open) return;
        x -= 34;
        if (u.hot(LANE_CLEAR, 0, 0)) u.round(x - 14, cy - 14, x + 14, cy + 14, 14, q.high);
        u.icon("trash", x, cy, 17, q.soft);
        u.hit(LANE_CLEAR, 0, 0, x - 17, cy - 18, x + 14, cy + 18);
        x -= 26;
        u.round(x - 34, cy - 10, x, cy + 10, 10, a.smooth ? q.primary : q.highest);
        if (!a.smooth) u.outline(x - 34, cy - 10, x, cy + 10, 10, q.faint, 1.3f);
        u.dot(a.smooth ? x - 10 : x - 24, cy, a.smooth ? 7 : 5, a.smooth ? q.onPrimary : q.faint);
        u.text("Smooth", x - 42, cy, Ui.SMALL, q.soft, Ui.RIGHT);
        u.hit(LANE_SMOOTH, 0, 0, x - 44 - u.width("Smooth", Ui.SMALL), cy - 18, x + 6, cy + 18);
    }

    private void small(Ui u, int id, float cx, float cy, String icon, boolean on) {
        if (on || u.hot(id, 0, 0)) u.round(cx - 12, cy - 11, cx + 12, cy + 11, 8, on ? u.k.second : u.k.high);
        u.icon(icon, cx, cy, 15, on ? u.k.onSecond : u.k.soft);
        u.hit(id, 0, 0, cx - 15, cy - 14, cx + 15, cy + 14);
    }

    private float level(float v) { return lb - 4 - v * (lb - lt - 8); }

    private void lane(Ui u, Project.Track k, Project.Clip c) {
        Look q = u.k;
        u.clip(gl, lt, gr, lb);
        float end = Math.min(gr, x(c.steps * T));
        u.round(gl, lt, end, lb, 8, q.low);
        for (int s = (int) sx / 4 * 4; s < Math.min(c.steps, sx + cols); s += 4) if (s > 0) {
            float x = x(s * T);
            u.rule(x, lt + 2, x, lb - 2, s % 16 == 0 ? q.line : Look.mix(q.low, q.line, 0.6f), 0.8f);
        }
        int main = q.track(v.track);
        double at = playhead();
        if (lane == LOUDNESS) {
            float w = Math.max(2, Math.min(8, stepW * 0.4f));
            for (int pass = 0; pass < 2; pass++) for (Project.Note n : c.notes) {
                boolean front = drums ? n.key == row : sel.isEmpty() || sel.contains(n);
                if (front != (pass == 1) || n.at >= c.steps * T) continue;
                float x = x(n.at) + (drums ? stepW / 2 : w / 2 + 0.5f), y = level(n.vel / 100f);
                if (x < gl - 6 || x > gr + 6) continue;
                int color = front ? main : Look.mix(q.low, main, 0.22f);
                u.round(x - w / 2, y, x + w / 2, lb - 3, w / 2, color);
            }
        } else {
            Project.Lane a = c.lane(lane);
            float rest = level(k.p[lane]), zero = level(StudioView.rest(v.track, lane));
            for (float x = gl + 4; x < end; x += 7) u.rule(x, rest, Math.min(end, x + 3), rest, q.faint, 1);
            if (a != null) {
                int from = Math.max(0, (int) sx - 1), to = Math.min(c.steps, (int) (sx + cols) + 2);
                for (int s = from; s < to; s++) {
                    float x = x(s * T), z = x((s + 1) * T), one = a.v[s];
                    if (one != one) continue;
                    float next = a.v[(s + 1) % c.steps], y = level(one), y2 = a.smooth && next == next ? level(next) : y;
                    u.path.rewind();
                    u.path.moveTo(x, y); u.path.lineTo(z, y2); u.path.lineTo(z, zero); u.path.lineTo(x, zero); u.path.close();
                    u.fill.setColor(Look.fade(main, 0.28f));
                    u.c.drawPath(u.path, u.fill);
                    u.rule(x + (a.smooth ? 0 : 1), y, z - (a.smooth ? 0 : 1), y2, main, 2);
                }
            } else if (mode != DRAW) u.text("Draw here to move it over time", (gl + end) / 2, rest < (lt + lb) / 2 ? lb - 14 : lt + 14, Ui.NOTE, q.faint, Ui.CENTRE, end - gl - 8);
        }
        if (at >= 0) { float x = x(at); u.rule(x, lt, x, lb, Look.fade(q.on, 0.5f), 1.2f); }
        u.unclip();
        u.dragArea(LANE, 0, 0, gl, lt - 3, gr + 8, lb + 8);
    }

    /** What the finger does, just above it. */
    private void bubble(Ui u, float l, float r) {
        float w = u.width(bubble, Ui.SMALL) + 20, x = Math.max(l + 4, Math.min(r - 4 - w, fingerX - w / 2)), y = Math.max(gt - 60, fingerY - 62);
        u.round(x, y, x + w, y + 28, 8, u.k.on);
        u.text(bubble, x + 10, y + 14, Ui.SMALL, u.k.surface, Ui.LEFT);
    }

    // ---- finding things ----

    double tickAt(float x) { return (sx + (x - gl) / stepW) * T; }

    int rowAt(float y) { return Math.max(0, Math.min((drums ? Params.PADS : rows.length) - 1, (int) Math.floor((y - gt + sy) / rowH))); }

    /** The note under a finger; slack: dp by which it may miss sideways. */
    Project.Note noteAt(float x, float y, float slack) {
        Project.Clip c = v.clip();
        if (c == null || !drums && rows.length == 0) return null;
        double tick = tickAt(x);
        int key = drums ? rowAt(y) : rows[rowAt(y)];
        if (tick >= c.steps * T || tick < 0) return null;
        Project.Note best = null;
        double miss = slack / stepW * T;
        for (Project.Note n : c.notes) {
            if (n.key != key) continue;
            double len = drums ? T : n.len, off = tick < n.at ? n.at - tick : tick >= n.at + len ? tick - n.at - len + 0.01 : 0;
            if (off == 0 && drums || off < miss || off == 0) { best = n; miss = off; }
        }
        if (best != null || !drums) return best;
        int s = (int) (tick / T); // a late hit still belongs to its step
        for (Project.Note n : c.notes) if (n.key == key && n.at / T == s) return n;
        return null;
    }

    private String where(int at) {
        Project.Clip c = v.clip();
        int s = at / T;
        return c != null && c.steps > 16 ? "bar " + (s / 16 + 1) + ", step " + (s % 16 + 1) : "step " + (s + 1);
    }

    private String say(int key, int at) { return (drums ? sound(soundOf(v.track(), key)) : key(key)) + ", " + where(Math.max(0, at)); }

    // ---- changing ----

    private void snapshot() { if (!snapped) { v.s.snapshot(); snapped = true; } }

    void swap(Project.Note was, Project.Note now) {
        v.clip().replace(was, now);
        int i = sel.indexOf(was);
        if (i >= 0) sel.set(i, now);
    }

    private Project.Note add(int at, int key, int len) {
        Project.Clip c = v.clip();
        Project.Note n = new Project.Note(at, Math.max(1, Math.min(len, c.steps * T - at)), key, 80);
        c.add(n);
        v.s.touched();
        return n;
    }

    /** Puts a clip in the selected place and lets it be heard when its scene is playing. */
    void put(Project.Clip c) {
        Project.Track k = v.track();
        boolean fresh = k.clips[v.scene] == null;
        k.clips[v.scene] = c;
        last = c;
        sel.clear();
        if (fresh) { centre = true; place = -1; }
        if (v.s.engine.song) return;
        boolean here = !v.playing();
        for (int t = 0; t < v.project().tracks.length; t++) here |= t != v.track && v.s.engine.sceneOf(t) == v.scene;
        if (here && v.s.engine.sceneOf(v.track) != v.scene) v.s.engine.launch(v.track, v.scene);
    }

    /** Notes that sit exactly on a moved one give way. */
    private void settle(List<Project.Note> moved) {
        Project.Clip c = v.clip();
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) {
            boolean keep = true;
            for (Project.Note m : moved) if (m != n && m.at == n.at && m.key == n.key && m.of == 1 && n.of == 1 && !moved.contains(n)) keep = false;
            if (keep) l.add(n);
        }
        if (l.size() < c.notes.length) c.set(l);
    }

    // ---- fingers ----

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        Project.Clip c = v.clip();
        if (c == null) return;
        if (id == NAMES) names(phase, x, y);
        else if (id == VIEW) {
            mode = phase == UP ? NONE : VIEWING;
            bubble = null;
            sx = (x - gl) / (gr - gl) * c.steps - cols / 2;
            sx = drums ? Math.round(sx / 4) * 4 : Math.round(sx);
            movedAt = v.u.now;
            flingX = flingY = 0;
            clamp(c);
        } else if (id == LANE) laneDrag(phase, x, y);
        else if (id == GRID && finger < down.length) fingers(phase, x, y, finger);
    }

    private void names(int phase, float x, float y) {
        if (phase == UP) { heard = -1; mode = NONE; return; }
        fingerX = x;
        fingerY = y;
        if (phase == DOWN) { mode = IDLE; bubble = null; heard = -1; }
        int i = rowAt(y), key = drums ? i : rows[i];
        if (drums && phase == MOVE || key == heard) return;
        heard = key;
        if (drums) row = i;
        v.preview(v.track, key, 0.8f);
    }

    private void fingers(int phase, float x, float y, int f) {
        if (phase == DOWN) {
            if (!down[f]) count++;
            down[f] = true;
            fx[f] = x;
            fy[f] = y;
            flingX = flingY = 0;
            if (count == 1) {
                mode = WAIT;
                pinched = changed = snapped = false;
                x0 = px = fingerX = x;
                y0 = py = fingerY = y;
                tick0 = tickAt(x);
                row0 = rowAt(y);
                content0 = y - gt + sy;
                target = noteAt(x, y, drums ? 0 : 10);
                int at = (int) Math.max(0, Math.min(v.clip().steps - 1, tick0 / T)) * T;
                bubble = say(drums ? row0 : target != null ? target.key : rows[row0], target != null ? target.at : at);
            } else if (count == 2 && (mode == WAIT || mode == PAN)) {
                mode = PINCH;
                pinched = true;
                bubble = null;
                pinchStart();
            }
            return;
        }
        if (!down[f]) return;
        if (phase == UP) {
            down[f] = false;
            count--;
            if (count == 0) finish();
            return;
        }
        fx[f] = x;
        fy[f] = y;
        if (mode == PINCH) { if (count == 2) pinch(); return; }
        if (count > 1 && !first(f)) return;
        fingerX = x;
        fingerY = y;
        if (mode == WAIT) {
            float dx = x - x0, dy = y - y0;
            if (dx * dx + dy * dy < 64) return;
            decide(Math.abs(dx) >= Math.abs(dy));
        }
        follow(x, y);
        px = x;
        py = y;
    }

    private boolean first(int f) { for (int i = 0; i < f; i++) if (down[i]) return false; return true; }

    /** What a drag means. Drums: sideways paints or erases, up and down on a hit changes its loudness. Roll: a note moves or grows, empty space scrolls. */
    private void decide(boolean sideways) {
        changed = true;
        if (drums) {
            row = row0;
            if (sideways) {
                mode = PAINT;
                adding = target == null;
                px = x0;
            } else if (target != null) { mode = LOUD; snapshot(); orig.clear(); orig.add(target); }
            else if (Params.PADS * rowH > gb - gt + 1) mode = PAN;
            else { mode = IDLE; bubble = "Drag sideways to paint"; }
            return;
        }
        if (erasing) { mode = ERASING; px = x0; py = y0; return; }
        if (target == null) { mode = selecting ? BOX : PAN; if (mode == BOX) bubble = null; return; }
        if (!sel.contains(target)) { sel.clear(); if (selecting) sel.add(target); }
        work = new ArrayList<>(sel);
        if (work.isEmpty()) work.add(target);
        orig = new ArrayList<>(work);
        rest.clear();
        for (Project.Note n : v.clip().notes) if (!work.contains(n)) rest.add(n);
        float right = x(target.at + target.len), w = right - x(target.at);
        mode = x0 > right - Math.min(14, w * 0.35f) ? SIZING : MOVING;
        heard = target.key;
        snapshot();
    }

    private void follow(float x, float y) {
        Project.Clip c = v.clip();
        int total = c.steps * T, g = snap > 0 ? snap : 1;
        if (mode == PAN) {
            long now = android.os.SystemClock.uptimeMillis();
            float ms = Math.max(4, now - movedAt);
            sx -= (x - px) / stepW;
            sy -= y - py;
            flingX = flingX * 0.6f + (x - px) / ms * 0.4f;
            flingY = flingY * 0.6f + (y - py) / ms * 0.4f;
            movedAt = now;
            clamp(c);
        } else if (mode == PAINT) paint(c, px, x);
        else if (mode == LOUD) {
            Project.Note was = orig.get(0), now = target.copy();
            now.vel = Project.range(Math.round(was.vel + (y0 - y) * 0.8f), 1, 100);
            bubble = "Loudness " + now.vel;
            if (now.vel == target.vel) return;
            swap(target, now);
            target = now;
            v.s.touched();
        } else if (mode == ERASING) {
            float d = Math.max(Math.abs(x - px), Math.abs(y - py));
            int steps = Math.max(1, (int) (d / 3));
            for (int i = 0; i <= steps; i++) {
                Project.Note n = noteAt(px + (x - px) * i / steps, py + (y - py) * i / steps, 0);
                if (n == null) continue;
                snapshot();
                c.remove(n);
                sel.remove(n);
                v.s.touched();
            }
            bubble = "Erase";
        } else if (mode == MOVING || mode == SIZING) {
            double by = tickAt(x) - tick0;
            int d = (int) Math.round(by / g) * g;
            List<Project.Note> made = new ArrayList<>();
            if (mode == MOVING) {
                int dr = (int) Math.floor((y - gt + sy) / rowH) - row0, lo = Integer.MAX_VALUE, hi = 0;
                for (Project.Note n : orig) {
                    lo = Math.min(lo, n.at);
                    hi = Math.max(hi, n.at);
                    dr = Math.max(-rowOf[n.key], Math.min(rows.length - 1 - rowOf[n.key], dr));
                }
                while (hi + d >= total) d -= g;
                while (lo + d < 0) d += g;
                for (Project.Note n : orig) { Project.Note m = n.copy(); m.at += d; m.key = rows[rowOf[n.key] + dr]; m.len = Math.min(m.len, total - m.at); made.add(m); }
            } else {
                Project.Note lead = orig.get(work.indexOf(target));
                d = (int) Math.round((lead.at + lead.len + by) / g) * g - lead.at - lead.len;
                int least = Math.min(lead.len, snap > 0 ? Math.min(snap, T) : 6);
                for (Project.Note n : orig) { Project.Note m = n.copy(); m.len = Math.max(Math.min(n.len, least), Math.min(total - n.at, n.len + d)); made.add(m); }
            }
            int lead = work.indexOf(target);
            Project.Note m = made.get(lead);
            bubble = mode == MOVING ? say(m.key, m.at) : steps(m.len);
            if (m.at == target.at && m.key == target.key && m.len == target.len) return;
            if (m.key != heard) { heard = m.key; v.preview(v.track, m.key, m.vel / 100f); }
            if (mode == SIZING) lastLen = m.len;
            List<Project.Note> all = new ArrayList<>(rest);
            all.addAll(made);
            for (int i = 0; i < work.size(); i++) { int s = sel.indexOf(work.get(i)); if (s >= 0) sel.set(s, made.get(i)); }
            c.set(all);
            work = made;
            target = m;
            v.s.touched();
        }
    }

    static String steps(int ticks) {
        if (ticks % T == 0) return length(ticks / T);
        return String.format(java.util.Locale.US, "%.2f", ticks / (float) T).replaceAll("0+$", "") + " steps";
    }

    /** Fills or clears one drum row between two places. */
    private void paint(Project.Clip c, float from, float to) {
        int g = snap > 0 ? snap : T, total = c.steps * T;
        double a = Math.max(0, Math.min(tickAt(from), tickAt(to))), z = Math.min(total - 0.01, Math.max(tickAt(from), tickAt(to)));
        if (!adding) {
            List<Project.Note> l = new ArrayList<>();
            for (Project.Note n : c.notes) if (n.key != row0 || n.at / T < (int) (a / T) || n.at / T > (int) (z / T)) l.add(n);
            if (l.size() < c.notes.length) { snapshot(); c.set(l); v.s.touched(); }
        } else for (int i = (int) (a / g); i * g <= z; i++) {
            int at = i * g;
            if (g > T && at < Math.floor(Math.min(tick0, a) / T) * T) continue; // never before the first touched step
            boolean free = true;
            for (Project.Note n : c.notes) free &= n.key != row0 || Math.abs(n.at - at) >= Math.min(g, T) / 2;
            if (!free) continue;
            snapshot();
            add(at, row0, Math.min(g, T));
            if (heard != row0) { heard = row0; v.preview(v.track, row0, 0.8f); }
        }
        int s0 = (int) (Math.max(0, Math.min(total - 1, tick0)) / T), s1 = (int) (Math.max(0, Math.min(total - 1, tickAt(to))) / T);
        bubble = (adding ? "Paint " : "Erase ") + sound(soundOf(v.track(), row0)).toLowerCase(java.util.Locale.US) + " " + (Math.min(s0, s1) + 1)
                + (s0 == s1 ? "" : " to " + (Math.max(s0, s1) + 1));
    }

    private void finish() {
        Project.Clip c = v.clip();
        if (mode == BOX) {
            double a = Math.min(tick0, tickAt(fingerX)), z = Math.max(tick0, tickAt(fingerX));
            int up = Math.max(0, (int) (Math.min(content0, fingerY - gt + sy) / rowH)), low = (int) (Math.max(content0, fingerY - gt + sy) / rowH);
            sel.clear();
            for (Project.Note n : c.notes) if (n.at < z && n.at + n.len > a && n.at < c.steps * T && rowOf[n.key] >= up && rowOf[n.key] <= low) sel.add(n);
        } else if (mode == MOVING) settle(work);
        if (mode != PAN || v.u.now - movedAt > 60) flingX = flingY = 0;
        if (mode == PINCH && drums) sx = Math.round(sx);
        mode = NONE;
        heard = -1;
        bubble = null;
        movedAt = android.os.SystemClock.uptimeMillis();
    }

    private void pinchStart() {
        float[] p = pair();
        pinchX = p[2];
        pinchY = p[3];
        pinchTick = tickAt(p[0]);
        pinchRow = (p[1] - gt + sy) / rowH;
    }

    /** Middle and spread of the first two fingers. */
    private float[] pair() {
        int a = -1, b = -1;
        for (int i = 0; i < down.length; i++) if (down[i]) { if (a < 0) a = i; else if (b < 0) b = i; }
        if (b < 0) b = a;
        return new float[]{(fx[a] + fx[b]) / 2, (fy[a] + fy[b]) / 2, Math.max(40, Math.abs(fx[a] - fx[b])), Math.max(40, Math.abs(fy[a] - fy[b]))};
    }

    private void pinch() {
        Project.Clip c = v.clip();
        float[] p = pair();
        float zx = p[2] / pinchX, zy = p[3] / pinchY;
        if (drums) {
            if (zx > 1.5f && seen > 8 || zx < 0.67f && seen < 32) { seen = zx > 1 ? seen / 2 : seen * 2; pinchX = p[2]; }
            cols = Math.max(8, Math.min(seen, c.steps));
        } else {
            seen = Math.max(4, Math.min(Math.max(16, c.steps), cols / zx));
            cols = Math.max(4, Math.min(seen, Math.max(8, c.steps)));
            rollH = rowH = Math.max(12, Math.min(40, rowH * zy));
            pinchX = p[2];
            pinchY = p[3];
        }
        stepW = (gr - gl) / cols;
        sx = (float) (pinchTick / T) - (p[0] - gl) / stepW;
        sy = pinchRow * rowH - (p[1] - gt);
        clamp(c);
        movedAt = android.os.SystemClock.uptimeMillis();
    }

    private void laneDrag(int phase, float x, float y) {
        Project.Clip c = v.clip();
        Project.Track k = v.track();
        if (phase == UP) { mode = NONE; bubble = null; return; }
        fingerX = x;
        fingerY = y;
        if (phase == DOWN) { mode = DRAW; snapped = false; px = x; py = y; }
        float now = Math.max(0, Math.min(1, (lb - 4 - y) / (lb - lt - 8))), was = Math.max(0, Math.min(1, (lb - 4 - py) / (lb - lt - 8)));
        int a = (int) Math.floor(tickAt(px) / T), z = (int) Math.floor(tickAt(x) / T), d = z >= a ? 1 : -1;
        boolean any = false;
        for (int s = a; ; s += d) {
            if (s >= 0 && s < c.steps) {
                float q = s == z ? now : was + (now - was) * (s - a) / (float) (z - a);
                if (lane == LOUDNESS) {
                    for (Project.Note n : c.notes) if (n.at / T == s && mine(n)) { snapshot(); loud(n, q); any = true; }
                } else { snapshot(); c.need(lane).v[s] = Params.clamp(lane, q); any = true; }
            }
            if (s == z) break;
        }
        if (!any && lane == LOUDNESS && phase == DOWN) { // nothing in this step: take the nearest
            double tick = tickAt(x), best = T * 1.6;
            Project.Note near = null;
            for (Project.Note n : c.notes) if (mine(n) && n.at < c.steps * T && Math.abs(n.at + T / 2 - tick) < best) { best = Math.abs(n.at + T / 2 - tick); near = n; }
            if (near != null) { snapshot(); int at = near.at; for (Project.Note n : c.notes) if (n.at == at && mine(n)) loud(n, now); any = true; }
        }
        bubble = lane == LOUDNESS ? any || phase == MOVE ? "Loudness " + Math.max(1, Math.round(now * 100)) : null : control(k, lane) + " " + Params.text(lane, now, k.p);
        px = x;
        py = y;
        if (any) v.s.touched();
    }

    private boolean mine(Project.Note n) { return drums ? n.key == row : sel.isEmpty() || sel.contains(n); }

    private void loud(Project.Note n, float q) {
        Project.Note m = n.copy();
        m.vel = Math.max(1, Math.round(q * 100));
        swap(n, m);
    }

    @Override boolean hold(int id, int a, int b, float x, float y) {
        if (v.clip() == null) return false;
        if (id == NAMES && drums) { mode = NONE; v.open(new NotesPadSheet(rowAt(y))); return true; }
        if (id != GRID || mode != WAIT || pinched) return false;
        if (target == null && !drums) { // from here on the finger draws a box
            if (!erasing) { mode = BOX; changed = pinched = true; bubble = null; sel.clear(); } // pinched: lifting the finger here is no tap
            return false;
        }
        if (tick0 >= v.clip().steps * T) return false;
        List<Project.Note> l = new ArrayList<>();
        if (target == null) {
            v.s.snapshot();
            target = add((int) (tick0 / T) * T, row0, T);
        }
        if (drums) row = row0;
        if (sel.contains(target)) l.addAll(sel); else l.add(target);
        bubble = null;
        mode = IDLE;
        v.open(new NoteSheet(l));
        return true;
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) {
        if (id == LANE && v.clip() != null) {
            if (lane == LOUDNESS) return;
            Project.Lane l = v.clip().lane(lane);
            int s = (int) (tickAt(x) / T);
            if (l == null || s < 0 || s >= v.clip().steps) return;
            l.v[s] = Float.NaN;
            boolean any = false;
            for (int i = 0; i < v.clip().steps; i++) any |= l.v[i] == l.v[i];
            if (!any) v.clip().dropLane(lane);
            v.s.touched();
        } else if (id == GRID && !drums && !pinched) {
            Project.Note n = noteAt(x, y, 0);
            if (n == null || n != lastTap || selecting) { tap(id, a, b, x, y); return; }
            v.s.snapshot();
            v.clip().remove(n);
            sel.remove(n);
            lastTap = null;
            v.s.touched();
        } else tap(id, a, b, x, y);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        final Project p = v.project();
        switch (id) {
            case GRID: if (!pinched && v.clip() != null) touch(x, y); break;
            case TRACK: {
                String[] names = new String[p.tracks.length], more = new String[names.length], icons = new String[names.length];
                for (int i = 0; i < names.length; i++) {
                    names[i] = p.tracks[i].name;
                    more[i] = (p.tracks[i].patch.isEmpty() ? Project.ROLE_NAMES[p.tracks[i].role] : p.tracks[i].patch) + (p.tracks[i].clips[v.scene] == null ? ", nothing in this scene" : "");
                    icons[i] = Icons.track(p.tracks[i]);
                }
                v.choose("Track", names, more, icons, v.track, new StudioView.Pick() { @Override public void picked(int i) { v.select(i, -1); } });
                break;
            }
            case SCENE: {
                int n = Math.min(Project.SCENES, Math.max(v.scene + 1, p.sceneCount() + 1));
                String[] names = new String[n], more = new String[n];
                for (int i = 0; i < n; i++) {
                    names[i] = scene(p, i);
                    Project.Clip c = v.track().clips[i];
                    more[i] = c == null ? "No part for " + v.track().name : length(c.steps) + ", " + c.notes.length + " notes";
                }
                v.choose("Scene", names, more, null, v.scene, new StudioView.Pick() {
                    @Override public void picked(int i) {
                        v.select(v.track, i);
                        if (!v.playing() && !v.s.engine.song && Session.filled(p, i) > 0) v.s.engine.launchScene(i); // play starts what is on the screen
                    }
                });
                break;
            }
            case TOOLS: v.open(new NotesToolsSheet(0)); break;
            case CHIP: chip(a); break;
            case MAKE:
                v.s.snapshot();
                put(Maker.make(v.random, p, v.track, v.scene, p.style, feel));
                v.s.touched();
                v.sayUndo("New part made");
                break;
            case EMPTY:
                v.s.snapshot();
                put(new Project.Clip(Math.max(16, Math.min(64, Theory.total(p.scenes[v.scene].chords)))));
                if (drums) v.clip().steps = 16;
                v.s.touched();
                break;
            case BEAT: v.open(new NotesBeatSheet()); break;
            case LANE_PICK: v.open(new NotesLaneSheet()); break;
            case LANE_OPEN: laneOpen = lb <= lt; break;
            case LANE_SMOOTH: {
                Project.Lane l = v.clip().lane(lane);
                if (l == null) break;
                v.s.snapshot();
                l.smooth = !l.smooth;
                v.s.touched();
                break;
            }
            case LANE_CLEAR:
                v.s.snapshot();
                v.clip().dropLane(lane);
                v.s.touched();
                v.sayUndo("Movement cleared");
                break;
            default:
        }
        v.invalidate();
    }

    /** A tap on the grid. */
    private void touch(float x, float y) {
        Project.Clip c = v.clip();
        double tick = tickAt(x);
        if (tick < 0 || tick >= c.steps * T) return;
        Project.Note n = noteAt(x, y, 0);
        int i = rowAt(y);
        if (drums) {
            row = i;
            v.s.snapshot();
            if (n != null) { c.remove(n); v.s.touched(); return; }
            int g = snap > 0 && snap <= T ? snap : T;
            n = add((int) (tick / g) * g, i, T);
            v.preview(v.track, i, 0.8f);
            return;
        }
        if (erasing) { if (n != null) { v.s.snapshot(); c.remove(n); sel.remove(n); v.s.touched(); } return; }
        if (n != null) {
            if (selecting) { if (!sel.remove(n)) sel.add(n); }
            else { boolean only = sel.size() == 1 && sel.get(0) == n; sel.clear(); if (!only) sel.add(n); }
            lastTap = n;
            v.preview(v.track, n.key, n.vel / 100f);
            return;
        }
        if (!sel.isEmpty()) { sel.clear(); lastTap = null; return; } // first let go of the selection
        if (selecting) return;
        int g = snap > 0 ? snap : 1, len = lastLen > 0 ? lastLen : stepW >= 24 ? T : stepW >= 12 ? 2 * T : 4 * T;
        v.s.snapshot();
        lastTap = add((int) (tick / g) * g, rows[i], len);
        v.preview(v.track, rows[i], 0.8f);
    }

    private void chip(int a) {
        final Project.Clip c = v.clip();
        if (c == null) return;
        switch (a) {
            case C_LENGTH: v.open(new NotesToolsSheet(1)); return;
            case C_SELECT: selecting = !selecting; erasing = false; return;
            case C_ERASE: erasing = !erasing; selecting = false; return;
            case C_SNAP: {
                int now = 0;
                for (int i = 0; i < SNAPS.length; i++) if (SNAPS[i] == snap) now = i;
                v.choose("Snap new and moved notes", new String[]{"Off", "1/32", "1/16", "1/16 triplet", "1/8"},
                        new String[]{"Exactly where the finger is", "Half a step", "One step", "Three in the time of two", "Every second step"}, null, now,
                        new StudioView.Pick() { @Override public void picked(int i) { snap = SNAPS[i]; } });
                return;
            }
            case C_VIEW: {
                float mid = sx;
                seen = seen < 12 ? 16 : seen < 24 ? 32 : 8;
                sx = drums ? (float) Math.floor(mid / seen) * seen : mid;
                movedAt = v.u.now;
                return;
            }
            case C_KEYS: allKeys = !allKeys; return;
            case C_FOLLOW: follow = !follow; movedAt = 0; return;
            case C_HEAR: v.s.engine.launch(v.track, v.scene); return;
            case C_NONE: sel.clear(); return;
            case C_EDIT: v.open(new NoteSheet(new ArrayList<>(sel))); return;
            default:
        }
        if (sel.isEmpty()) return;
        v.s.snapshot();
        if (a == C_DELETE) {
            List<Project.Note> l = new ArrayList<>();
            for (Project.Note n : c.notes) if (!sel.contains(n)) l.add(n);
            c.set(l);
            int n = sel.size();
            sel.clear();
            v.sayUndo(n == 1 ? "Note deleted" : n + " notes deleted");
        } else if (a == C_COPY) copy(c);
        else {
            int by = a == C_UP ? 12 : a == C_DOWN ? -12 : 0;
            for (Project.Note n : sel) if (n.key + by < 0 || n.key + by > 127) return;
            List<Project.Note> made = new ArrayList<>();
            for (Project.Note n : new ArrayList<>(sel)) {
                Project.Note m = n.copy();
                m.key += by;
                if (by == 0) m.at = Math.min(c.steps * T - 1, Math.round(n.at / (float) grid()) * grid()) / grid() * grid();
                swap(n, m);
                made.add(m);
            }
            settle(made);
            if (by != 0) { sy -= by / 12 * indexGap(); v.preview(v.track, made.get(0).key, 0.7f); }
        }
        v.s.touched();
    }

    /** Scrolls to the notes on the next frame. */
    void centre() { centre = true; }

    int grid() { return snap > 0 ? snap : T; }

    /** Height of an octave, so the view follows notes that jump. */
    private float indexGap() {
        if (allKeys) return 12 * rowH;
        int n = 0;
        for (int m : rows) if (m >= 60 && m < 72) n++;
        return n * rowH;
    }

    /** Copies of the selection right behind it, on the next free beat. They become the selection. */
    private void copy(Project.Clip c) {
        int lo = Integer.MAX_VALUE, hi = 0;
        for (Project.Note n : sel) { lo = Math.min(lo, n.at); hi = Math.max(hi, n.at + n.len); }
        int by = Math.max(1, (hi - lo + 95) / 96) * 96;
        if (lo + by >= Project.MAX_STEPS * T) { v.say("There is no room behind these notes"); return; }
        List<Project.Note> made = new ArrayList<>(), all = new ArrayList<>(java.util.Arrays.asList(c.notes));
        int end = 0;
        for (Project.Note n : sel) {
            Project.Note m = n.copy();
            m.at += by;
            if (m.at >= Project.MAX_STEPS * T) continue;
            made.add(m);
            end = Math.max(end, m.at + 1);
        }
        int need = Math.min(Project.MAX_STEPS, (end + 16 * T - 1) / (16 * T) * 16);
        if (end > c.steps * T) { // notes and values hidden behind the old end stay away
            for (int i = all.size() - 1; i >= 0; i--) if (all.get(i).at >= c.steps * T) all.remove(i);
            for (Project.Lane l : c.lanes) for (int s = c.steps; s < need; s++) l.v[s] = Float.NaN;
            c.steps = need;
            v.sayUndo("Copied. The part is now " + need + " steps long");
        }
        all.addAll(made);
        c.set(all);
        settle(made);
        sel.clear();
        sel.addAll(made);
        if (lo + by >= (sx + cols) * T) sx = (lo + by) / (float) T - cols / 2;
    }
}
