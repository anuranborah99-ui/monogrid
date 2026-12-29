package app.monogrid;

import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The song from above. Scenes: a grid of clips that play together, for trying things out. Timeline: the same clips laid out
 * from left to right, for the finished song.
 */
final class SongScreen extends Screen {
    static final String[] ROLE_ABOUT = {"The beat: kick, snare, hats", "Low notes that carry the groove", "Harmony: pads, keys and stabs", "The tune people hum",
        "Quick notes that sparkle and push", "Noise, wind, risers: the air around it"};
    static final String[] ROLE_ICONS = {"SNARE", "BASS", "KEYS", "MONO", "POLY", "DRONE"};
    private static final String[] MOVE_ABOUT = {"Rises and gets busier, so something can follow", "Everything comes in at full strength", "Drums rest, long chords, room to breathe",
        "Only a light beat and one track stay", "The same groove with more sparkle", "The same scene, ending in a fill"};
    private static final String[] MOVE_ICONS = {"up", "bolt", "DRONE", "minus", "star", "SNARE"};
    private static final String[] FORM_ABOUT = {"About 40 bars: quick start, two high points", "About 110 bars: long start and end for mixing", "About 75 bars: verses, rises and choruses",
        "About 105 bars: takes its time for one big moment"};

    static final int SCENES = 0, TIMELINE = 1;
    /** Which view is shown. What is heard is the engine's own switch. */
    int view = SCENES;

    private static final int VIEW = 1, NEXT = 2, ARRANGE = 3, TRACK = 4, SCENE = 5, CHORDS = 6, CELL = 7, ADD = 8, ACT = 9, LANES = 10, RULER = 11, MARK = 12,
            BRUSH = 13, TOOL = 14, DRAW = 15, MORE = 16, FRESH = 17, STOP_TAPE = 18, STEP = 19, APPEND = 20, IDEAS = 45;
    /** Things the chips do. */
    static final int EDIT = 0, IDEA = 1, VARY = 2, FILL = 3, SIMPLER = 4, BUSIER = 5, MANGLE = 6, COPY = 7, CLEAR = 8, STOP = 9, MAKE = 20, MAKE_ALL = 21, EMPTY = 22, RECORD = 23, HUM = 24, CHORD = 25, TAKE = 26,
            B_EDIT = 30, B_AGAIN = 31, B_SPLIT = 32, B_DELETE = 33, B_PLAY = 34, C_CHOOSE = 40, C_ERASE = 41, C_CLEAR = 42, C_DONE = 43;
    private static final int[] MAIN_ACTS = {EDIT, IDEA, STOP}, STILL_ACTS = {EDIT, IDEA}, MORE_ACTS = {VARY, SIMPLER, BUSIER, FILL, MANGLE, HUM}, EMPTY_ACTS = {MAKE, MAKE_ALL, HUM, EMPTY, RECORD},
            TRACK_ACTS = {VARY, SIMPLER, BUSIER, FILL, MANGLE, HUM, CHORD, TAKE}, TRACK_NONE = {MAKE_ALL, CHORD, TAKE}, BLOCK_ACTS = {B_PLAY, B_EDIT, B_AGAIN, B_SPLIT, B_DELETE}, CURVE_ACTS = {C_CHOOSE, C_ERASE, C_CLEAR, C_DONE};

    /** Heights of a track in the two views. They grow with the window. */
    private static final float ROW = 44, LANE = 40;
    private float rowH = ROW, laneH = LANE;

    /** What to say after an idea was used. */
    static String done(int act) {
        return act == IDEA ? "New idea" : act == VARY ? "Varied" : act == FILL ? "Fill added" : act == SIMPLER ? "Made simpler" : act == BUSIER ? "Made busier" : act == MANGLE ? "Mangled"
                : act == MAKE_ALL ? "Scene filled" : "New clip made";
    }

    private String label(int act) {
        switch (act) {
            case HUM: return v.track().drums() ? "Tap a beat" : "Hum it";
            case CHORD: return "Chords";
            case TAKE: return "Record this sound";
            case EDIT: case B_EDIT: return "Open";
            case B_PLAY: return "Play from here";
            case STOP: return "Stop clip";
            case IDEA: return "New idea";
            case VARY: return "Vary";
            case FILL: return "Fill";
            case SIMPLER: return "Simpler";
            case BUSIER: return "Busier";
            case MANGLE: return "Mangle";
            case COPY: return "Copy to scene";
            case CLEAR: return "Clear";
            case MAKE: return "Make a clip";
            case MAKE_ALL: return "Fill the scene";
            case EMPTY: return "Empty clip";
            case RECORD: return "Record";
            case B_AGAIN: return "Duplicate";
            case B_SPLIT: return "Split";
            case B_DELETE: return "Delete";
            case C_CHOOSE: return "Control";
            case C_ERASE: return "Eraser";
            case C_CLEAR: return "Clear line";
            default: return "Done";
        }
    }

    private static String icon(int act) {
        switch (act) {
            case EDIT: case B_EDIT: return "expand";
            case B_PLAY: return "play";
            case STOP: return "stop";
            case IDEA: return "dice";
            case CHORD: return "KEYS";
            case MAKE: case MAKE_ALL: return "magic";
            case EMPTY: return "plus";
            case RECORD: return "record";
            case COPY: case B_AGAIN: return "copy";
            case CLEAR: case B_DELETE: return "trash";
            case C_DONE: return "check";
            default: return null;
        }
    }

    // ---- frame ----

    private boolean side;

    @Override void draw(Ui u, float l, float t, float r, float b) {
        Project p = v.project();
        side = r - l >= 560 && b - t < 430;
        if (p.tracks.length == 0) { nothing(u, l, t, r, b); return; }
        String more = view == SCENES ? "Next scene" : "Arrange for me";
        float m = side ? 12 : 16, bw = u.width(more, Ui.SMALL) + 48, sw = Math.min(side ? 176 : 220, r - l - m * 2 - bw - 8);
        u.segments(VIEW, l + m, t + 5, l + m + sw, new String[]{"Scenes", "Timeline"}, view);
        u.spot(view == SCENES ? "next" : "arrange", r - m - bw, t + 5, r - m, t + 41);
        u.button(view == SCENES ? NEXT : ARRANGE, 0, r - m - bw, t + 5, r - m, t + 41, more, view == SCENES ? "plus" : "magic", Ui.OUTLINED, true);
        if (side && view == TIMELINE) tools(u, l + m + sw + 8, t, r - m - bw - 8);
        if (view == SCENES) scenes(u, l, t + 48, r, b); else timeline(u, l, t + (side ? 48 : 46), r, b);
    }

    /** Whole song empty: two ways to begin. */
    private void nothing(Ui u, float l, float t, float r, float b) {
        empty(u, l, t, r, b, "grid", "An empty song", "Add a track and Monogrid writes a clip for it, or start from a finished groove and change it.",
                "Add a track", "plus", ADD, "Pick a style", "magic", FRESH);
    }

    private void empty(Ui u, float l, float t, float r, float b, String icon, String head, String body, String one, String oneIcon, int oneId, String two, String twoIcon, int twoId) {
        float w = Math.min(300, r - l - 48), cx = (l + r) / 2, lines = u.wrap(body, w, Ui.BODY).size() * 20, h = 34 + 28 + lines + 16 + 40, y = Math.max(t + 8, (t + b - h) / 2);
        u.icon(icon, cx, y + 12, 28, u.k.faint);
        u.text(head, cx, y + 44, Ui.HEAD, u.k.on, Ui.CENTRE);
        y += 62;
        for (String s : u.wrap(body, w, Ui.BODY)) { u.text(s, cx, y + 10, Ui.BODY, u.k.soft, Ui.CENTRE); y += 20; }
        y += 16;
        float a = u.width(one, Ui.LABEL) + 50, z = two == null ? 0 : u.width(two, Ui.LABEL) + 50, x = cx - (a + (two == null ? 0 : z + 8)) / 2;
        u.button(oneId, 0, x, y, x + a, y + 40, one, oneIcon, Ui.TONAL, true);
        if (two != null) u.button(twoId, 0, x + a + 8, y, x + a + 8 + z, y + 40, two, twoIcon, Ui.OUTLINED, true);
    }

    /** One or two short lines, broken at a space when one is too narrow. Returns the number of lines. */
    private static int name(Ui u, String s, float x, float cy, float room, int style, int color, int align) {
        int cut = s.lastIndexOf(' ');
        if (u.width(s, style) <= room || cut < 0) { u.text(s, x, cy, style, color, align, room); return 1; }
        u.text(s.substring(0, cut), x, cy - 6, style, color, align, room);
        u.text(s.substring(cut + 1), x, cy + 6, style, color, align, room);
        return 2;
    }

    /** Track column: level, picture, name. */
    private void head(Ui u, int t, float l, float y, float r, float h) {
        Project.Track k = v.project().tracks[t];
        Look c = u.k;
        boolean on = t == v.track, heard = v.project().audible(t);
        u.piece(l, y + 2, r - 4, y + h - 2, 0, 10, !heard ? c.low : on ? c.trackBox(t) : c.tint(c.surface, t, u.hot(TRACK, t, 0) ? 0.7f : 0.42f));
        float level = StudioView.level(Math.max(v.s.engine.peakL[t], v.s.engine.peakR[t]));
        if (heard && level > 0) u.round(l + 12, y + h - 7, l + 12 + (r - l - 24) * level, y + h - 5, 1, c.track(t));
        u.icon(Icons.track(k), l + 19, y + h / 2, 17, heard ? c.track(t) : c.faint);
        boolean big = r - l > 110;
        String more = k.mute ? "Muted" : k.solo ? "Solo" : big ? k.patch : null;
        float x = l + 34, room = r - 7 - x, cy = y + h / 2;
        int ink = heard ? on ? c.onTrackBox(t) : c.on : c.faint;
        if (more == null || more.isEmpty()) name(u, k.name, x, cy, room, Ui.TINY, ink, Ui.LEFT);
        else {
            u.text(k.name, x, cy - 7, Ui.TINY, ink, Ui.LEFT, room);
            u.text(more, x, cy + 7, Ui.TINY, k.solo ? c.track(t) : heard ? c.soft : c.faint, Ui.LEFT, room);
        }
        u.hit(TRACK, t, 0, l, y, r, y + h);
    }

    // ---- chips and the panel ----

    /** Chips in as many rows as they need. Returns the y below them. */
    private float flow(Ui u, int[] acts, float l, float t, float r, boolean draw) {
        float x = l;
        for (int a : acts) {
            float w = u.chipWidth(label(a), icon(a));
            if (x > l && x + w > r) { x = l; t += 40; }
            if (draw) u.chip(ACT, a, x, t, label(a), icon(a), a == C_ERASE && erase);
            x += w + 8;
        }
        return t + 40;
    }

    /** All chips in one row that scrolls sideways. */
    private void line(Ui u, String name, int[] acts, float l, float t, float r) {
        float w = 32 - 8, bare = 32 - 8;
        for (int a : acts) { w += u.chipWidth(label(a), icon(a)) + 8; bare += u.chipWidth(label(a), null) + 8; }
        boolean plain = w > r - l && bare <= r - l; // without pictures everything fits
        Ui.Scroll s = u.scroll(name, l, t - 6, r, t + 38, plain ? bare : w, 44, -1);
        float x = l + 16 - s.x;
        for (int a : acts) x = u.chip(ACT, a, x, t, label(a), plain ? null : icon(a), a == C_ERASE && erase);
        u.endScroll();
    }

    /** What can be done with the clip on the track page, in one row. */
    void ideas(Ui u, float l, float t, float r) { line(u, "track ideas", v.clip() == null ? TRACK_NONE : TRACK_ACTS, l, t + 4, r); }

    /** Nothing chosen and no brush in hand. */
    void calm() { brush = -2; selBar = -1; curves = false; }

    private void panel(Ui u, float l, float t, float r, float b) {
        u.spot("panel", l, t, r, b);
        if (side) u.round(l, t, r + 20, b + 20, 16, u.k.low); else u.sheet(l, t, r, b, 16, u.k.low);
    }

    /** Heading and chips for one thing. Portrait: chips in rows or, when height is short, one row. Beside the grid: rows that scroll. */
    private void chips(Ui u, String name, int[] acts, String icon, int color, String title, String hint, boolean more, float l, float t, float r, float b) {
        float x = l + (side ? 14 : 16), end = r - (side ? 12 : 16);
        panel(u, l, t, r, b);
        if (!side && b - t < 60) { line(u, name, acts, l, t + 8, r); return; }
        if (icon != null) { u.icon(icon, x + 8, t + 21, 17, color); x += 24; }
        u.text(title, x, t + 21, Ui.SMALL, u.k.on, Ui.LEFT, end - x - (more ? 64 : 0) + (side ? 4 : 0));
        if (more) {
            u.iconButton(MORE, 0, end - 8, t + 21, "more", false, true);
            u.iconButton(IDEAS, 0, end - 46, t + 21, v.ideas() ? "up" : "down", v.ideas(), true);
        }
        x = l + (side ? 14 : 16);
        t += 40;
        if (side) {
            float room = b - t, lines = hint == null ? 0 : u.wrap(hint, end - x, Ui.NOTE).size() * 17 + 8, h = flow(u, acts, x, 0, end, false) + lines + 6;
            Ui.Scroll s = u.scroll(name + " side", l, t, r, b, r - l, h, -1);
            float y = t - s.y;
            if (hint != null) { u.paragraph(hint, x, y, end - x, Ui.NOTE, u.k.faint); y += lines; }
            flow(u, acts, x, y + 2, end, true);
            u.endScroll();
            return;
        }
        if (hint != null) { u.text(hint, x, t + 2, Ui.NOTE, u.k.faint, Ui.LEFT, end - x); t += 18; }
        if (flow(u, acts, x, t, end, false) <= b + 1) flow(u, acts, x, t, end, true); else line(u, name, acts, l, t, r);
    }

    // ---- scenes ----

    private void scenes(Ui u, float l, float t, float r, float b) {
        Project p = v.project();
        Look k = u.k;
        Engine e = v.s.engine;
        if (taping) t = tapeBar(u, l, t, r);
        int rows = p.tracks.length, count = p.sceneCount(), cols = Math.min(Project.SCENES, count + 1);
        float gr = side ? r - 212 : r, nw = gr - l >= 860 ? 172 : gr - l >= 600 ? 140 : r - l < 340 ? 88 : 92, cw = Math.max(62, Math.min(200, (gr - l - nw - 6) / Math.max(4, cols)));
        float top = t + 70, high = rows * ROW + ROW, full = 48 + (v.ideas() ? flow(u, join(MAIN_ACTS, MORE_ACTS), 0, 0, r - l - 32, false) : 40), strip = side ? 0 : b - top - full >= Math.min(high, 5.5f * ROW) ? full : v.low() ? 46 : 88;
        // Tablets: the chosen clip lies open below the scenes.
        boolean desk = !side && !v.low() && TrackScreen.desk(r - l, b - t + 48);
        float lower = desk ? Math.min(b - top - Math.min(high, 5 * ROW), Math.max(200, (b - top) * 0.5f)) : 0;
        desk &= lower >= 170;
        if (desk) strip = lower;
        float gb = b - strip, gridW = gr - l - nw, w = cols * cw + 6;
        rowH = Math.max(ROW, Math.min(78, (gb - top - (side ? 0 : 46)) / (rows + 1)));
        float h = (rows + 1) * rowH + 4;

        // Blocks.
        Ui.Scroll s = u.scroll("song grid", l + nw, top, gr, gb, w, h, -1);
        float x0 = l + nw - s.x, y0 = top - s.y;
        for (int i = 0; i < rows; i++) for (int c = 0; c < cols; c++) {
            float x = x0 + c * cw, y = y0 + i * rowH;
            if (x < gr && x + cw > l + nw && y < gb && y + rowH > top) cell(u, i, c, x + 2, y + 2, x + cw - 2, y + rowH - 2);
        }
        u.endScroll();

        // Scene names and chords.
        u.scroll("song grid", l + nw, t, gr, top, w, h - (gb - top) + (top - t), -1);
        for (int c = 0; c < cols; c++) {
            float x = x0 + c * cw, cx = x + cw / 2;
            if (x > gr || x + cw < l + nw) continue;
            boolean on = c == v.scene, runs = false, waits = false;
            for (int i = 0; i < rows && c < count; i++) { runs |= !e.song && v.playing() && e.sceneOf(i) == c; waits |= !e.song && v.playing() && e.queuedOf(i) == c; }
            if (runs || on || u.hot(SCENE, c, 0)) u.round(x + 2, t, x + cw - 2, t + 44, 10, runs ? k.second : on ? k.high : k.low);
            int ink = runs ? k.onSecond : on ? k.on : k.soft;
            if (c == count) {
                u.icon("plus", cx, t + 15, 16, k.soft);
                u.text("New", cx, t + 33, Ui.TINY, k.faint, Ui.CENTRE);
            } else {
                String n = SongEdit.scene(p, c);
                boolean two = u.width(n, Ui.TINY) > cw - 8 && n.indexOf(' ') > 0;
                name(u, n, cx, t + 14, cw - 8, Ui.TINY, ink, Ui.CENTRE);
                float cy = t + (two ? 35 : 32);
                int mark = waits ? Look.fade(k.primary, pulse()) : runs ? k.primary : k.faint;
                u.icon("play", cx - 7, cy, two ? 9 : 11, mark);
                u.text(SongEdit.letter(c), cx + 6, cy, Ui.TINY, runs ? ink : k.faint, Ui.CENTRE);
                chordLine(u, p.scenes[c].chords, cx, t + 57, cw - 6, on);
                u.hit(CHORDS, c, 0, x, t + 46, x + cw, top);
            }
            u.hit(SCENE, c, 0, x, t, x + cw, t + 46);
        }
        u.endScroll();
        float shown = Math.min(gb, y0 + rows * rowH), side1 = Math.min(gr, x0 + Math.max(1, count) * cw);
        u.spot("scenes", l + nw, t, side1, t + 45);
        u.spot("chords", l + 4, t + 47, side1, top - 2);
        u.spot("tracks", l + 2, top, l + nw - 2, shown);
        float sx = x0 + v.scene * cw, sy = y0 + v.track * rowH;
        if (sx >= l + nw - 2 && sx + cw <= gr + 2 && sy >= top - 2 && sy + rowH <= gb + 2) u.spot("clip", sx, sy, sx + cw, sy + rowH); else u.spot("clip", l + nw, top, side1, shown);
        u.text("Scenes", l + 34, t + 14, Ui.TINY, k.faint, Ui.LEFT);
        if (nw > 80) u.text("Chords", l + 34, t + 57, Ui.TINY, k.faint, Ui.LEFT);

        // Track names.
        u.scroll("song grid", l, top, l + nw, gb, w - gridW + nw, h, -1);
        for (int i = 0; i < rows; i++) if (y0 + i * rowH < gb && y0 + i * rowH + rowH > top) head(u, i, l, y0 + i * rowH, l + nw, rowH);
        float y = y0 + rows * rowH;
        if (u.hot(ADD, 0, 0)) u.piece(l, y + 2, l + nw - 4, y + rowH - 2, 0, 10, k.low);
        boolean more = rows < Project.MAX_TRACKS;
        u.icon("plus", l + 21, y + rowH / 2, 17, more ? k.primary : k.faint);
        u.text("Add track", l + 34, y + rowH / 2, Ui.TINY, more ? k.primary : k.faint, Ui.LEFT, nw - 36);
        u.hit(ADD, 0, 0, l, y, l + nw, y + rowH);
        u.endScroll();
        if (gb - y >= rowH - 2) { // the best thing to do next, always beside the grid
            int n = NextStep.of(v);
            String go = "Next: " + NextStep.name(n);
            if (!v.tips()) n = -1;
            else u.chip(STEP, n, l + nw + 2, y + 6, go, NextStep.icon(n), false);
            float room = gr - l - 32, hy = y + rowH + 8;
            if (n >= 0) for (String q : new String[]{"Rows are tracks, columns are scenes, boxes are clips.", "Tap a box to hear it. Tap it again to open it. Hold it for more."})
                for (String row : u.wrap(q, room, Ui.NOTE)) { if (hy + 18 > gb) break; u.text(row, l + 16, hy + 8, Ui.NOTE, k.faint, Ui.LEFT); hy += 17; }
        }

        if (desk) editor(u, l, gb, r, b, Math.min(cols - 1, v.scene));
        else strip(u, side ? gr + 8 : l, side ? t : gb, r, b, Math.min(cols - 1, v.scene));
    }

    private static int[] join(int[] a, int[] b) {
        int[] c = Arrays.copyOf(a, a.length + b.length);
        System.arraycopy(b, 0, c, a.length, b.length);
        return c;
    }

    /** What can be done with a clip: the main things, and all ideas once they were asked for. */
    private int[] acts(int t, int s) {
        Engine e = v.s.engine;
        int[] a = v.playing() && (e.queuedOf(t) == -2 ? e.sceneOf(t) : e.queuedOf(t)) == s ? MAIN_ACTS : STILL_ACTS;
        return v.ideas() ? join(a, MORE_ACTS) : a;
    }

    /** The chosen clip with its notes, below the scenes. */
    private void editor(Ui u, float l, float t, float r, float b, int s) {
        Project p = v.project();
        int tr = Math.min(v.track, p.tracks.length - 1);
        Project.Track k = p.tracks[tr];
        Project.Clip c = k.clips[s];
        panel(u, l, t, r, b);
        String title = k.name + ", " + (s >= p.sceneCount() ? "new scene" : SongEdit.scene(p, s)) + (c == null ? "" : ", " + SongEdit.length(c));
        float x = l + 40, end = r - 16;
        u.icon(Icons.track(k), l + 24, t + 24, 17, u.k.track(tr));
        if (c != null) {
            u.iconButton(MORE, 0, end - 8, t + 24, "more", false, true);
            u.iconButton(IDEAS, 0, end - 48, t + 24, v.ideas() ? "up" : "down", v.ideas(), true);
            end -= 72;
        }
        float w = Math.min(u.width(title, Ui.SMALL), 240);
        u.text(title, x, t + 24, Ui.SMALL, u.k.on, Ui.LEFT, w);
        line(u, c == null ? "desk empty" : "desk acts", c == null ? EMPTY_ACTS : acts(tr, s), x + w, t + 8, end);
        if (c == null || s != v.scene) {
            u.text("Nothing here yet. A new clip fits the chords of the scene.", (l + r) / 2, (t + 46 + b) / 2, Ui.NOTE, u.k.faint, Ui.CENTRE);
            return;
        }
        NotesScreen n = (NotesScreen) v.pages[StudioView.NOTES];
        u.owner(n);
        n.little = true;
        n.draw(u, l + 4, t + 48, r - 4, b);
        n.little = false;
        u.owner(this);
    }

    private static float pulse() { return 0.62f + 0.38f * (float) Math.sin(SystemClock.uptimeMillis() / 190.0); }

    /** As many chord names as fit under a scene; the rest is counted. */
    private void chordLine(Ui u, Project.Chord[] c, float cx, float cy, float room, boolean on) {
        String s = c.length == 0 ? "None" : "", all = "";
        for (int i = 0; i < c.length; i++) {
            all += (i > 0 ? " " : "") + Theory.name(c[i]);
            String rest = i == c.length - 1 ? "" : " +" + (c.length - 1 - i);
            if (i > 0 && u.width(all + rest, Ui.TINY) > room) break;
            s = all + rest;
        }
        u.text(s, cx, cy, Ui.TINY, on && c.length > 0 ? u.k.soft : u.k.faint, Ui.CENTRE, room);
    }

    private void cell(Ui u, int t, int s, float l, float y, float r, float b) {
        Project p = v.project();
        Engine e = v.s.engine;
        Look k = u.k;
        Project.Clip c = p.tracks[t].clips[s];
        boolean on = t == v.track && s == v.scene, down = u.hot(CELL, t, s);
        u.hit(CELL, t, s, l - 2, y - 2, r + 2, b + 2);
        if (c == null) {
            u.round(l, y, r, b, 8, k.tint(k.surface, t, !p.audible(t) ? 0.1f : down ? 0.5f : 0.2f));
            u.icon("plus", (l + r) / 2, (y + b) / 2, on ? 16 : 12, on ? k.primary : Look.mix(k.surface, k.track(t), 0.45f));
            if (on) u.outline(l, y, r, b, 8, k.primary, 2);
            return;
        }
        boolean chosen = e.sceneOf(t) == s, runs = v.playing() && chosen, waits = v.playing() && !e.song && e.queuedOf(t) == s, heard = p.audible(t);
        int box = k.trackBox(t);
        if (!heard) box = Look.mix(k.surface, box, 0.35f); else if (!runs && !(chosen && !e.song)) box = Look.mix(k.surface, box, k.dark ? 0.72f : 0.75f);
        u.round(l, y, r, b, 8, down ? Look.mix(box, k.on, 0.1f) : box);
        double at = runs ? e.clipTick(t, v.tick()) / (c.steps * (double) Project.TICKS) : -1;
        if (at >= 0) {
            u.clip(l, y, l + (r - l) * (float) at, b);
            u.round(l, y, r, b, 8, Look.fade(k.track(t), k.dark ? 0.3f : 0.26f));
            u.unclip();
        }
        int ink = heard ? k.track(t) : Look.mix(k.surface, k.track(t), 0.45f);
        if (c.notes.length == 0) u.text("Empty", (l + r) / 2, (y + b) / 2, Ui.TINY, k.faint, Ui.CENTRE);
        else SongEdit.notes(u, c, p.tracks[t].drums(), l + 5, y + 6, r - 5, b - 6, ink, 0, c.steps, l, r);
        if (at >= 0) u.rule(l + 4 + (r - l - 8) * (float) at, y + 5, l + 4 + (r - l - 8) * (float) at, b - 5, k.onTrackBox(t), 1.2f);
        if (waits) u.outline(l, y, r, b, 8, Look.fade(k.track(t), pulse()), 2);
        if (runs && e.queuedOf(t) == -1 && !e.song) u.outline(l, y, r, b, 8, Look.fade(k.faint, pulse()), 2);
        if (on) u.outline(l, y, r, b, 8, k.primary, 2);
    }

    private void strip(Ui u, float l, float t, float r, float b, int s) {
        Project p = v.project();
        int tr = Math.min(v.track, p.tracks.length - 1);
        Project.Track k = p.tracks[tr];
        Project.Clip c = k.clips[s];
        String where = s >= p.sceneCount() ? "new scene" : SongEdit.scene(p, s);
        if (c != null) chips(u, "song acts", acts(tr, s), Icons.track(k), u.k.track(tr), k.name + ", " + where + (side ? "" : ", " + SongEdit.length(c)), null, true, l, t, r, b);
        else chips(u, "song empty", EMPTY_ACTS, Icons.track(k), u.k.track(tr), k.name + ", " + where, side ? "Nothing here yet. A new clip fits the chords." : b - t > 125 ? "Nothing here yet. A new clip fits the chords of the scene." : null, false, l, t, r, b);
    }

    // ---- timeline ----

    private final Ui.Scroll at = new Ui.Scroll();
    private float barW = 18, laneL, laneT, laneR, laneB;
    /** The lanes are shown even though the song is empty. */
    private boolean blank;
    /** Brush: a scene whose clips are painted, -1 for the eraser, -2 for none. */
    private int brush = -2;
    /** Selected block: its track and first bar, or -1. */
    private int selT, selBar = -1;
    private boolean curves, erase;
    private int curveT = -1, curveP = Params.M_VOLUME;
    private long touchedAt;

    private Project.Block chosen() {
        Project.Track[] ts = v.project().tracks;
        Project.Block b = selBar < 0 || selT >= ts.length ? null : ts[selT].at(selBar);
        return b != null && b.bar == selBar ? b : null;
    }

    private boolean loops() { return v.s.engine.loopTo > v.s.engine.loopFrom; }

    private void tools(Ui u, float l, float t, float r) {
        Engine e = v.s.engine;
        boolean plays = v.playing() && e.song;
        String[] names = {plays ? side ? "Stop" : "Stop song" : side ? "Play" : "Play song", "Record live", "Curves", loops() ? "Bars " + (e.loopFrom + 1) + " to " + e.loopTo : "Bars", "Loop off", "Export", "Add a scene", "To the start"},
                icons = {plays ? "stop" : "play", "record", "wave", "timeline", "close", "share", "plus", "left"};
        int[] order = loops() ? new int[]{0, 3, 4, 2, 1, 5} : new int[]{0, 3, 2, 1, 5};
        if (!addRow) { order = Arrays.copyOf(order, order.length + 1); System.arraycopy(order, 1, order, 2, order.length - 2); order[1] = 6; }
        if (e.startBar > 0 && !v.playing() && !loops()) { order = Arrays.copyOf(order, order.length + 1); System.arraycopy(order, 1, order, 2, order.length - 2); order[1] = 7; }
        int n = order.length;
        float m = side ? 2 : 16, w = m * 2 - 8;
        for (int i : order) w += u.chipWidth(names[i], icons[i]) + 8;
        u.spot("tools", l + 2, t + 2, r - 2, t + 44);
        Ui.Scroll s = u.scroll("song tools", l, t + 1, r, t + 45, w, 44, -1);
        float x = l + m - s.x;
        for (int i : order) x = u.chip(TOOL, i, x, t + 7, names[i], icons[i], i == 0 ? plays : i == 1 ? taping : i == 2 ? curves : i == 3 && loops());
        u.endScroll();
    }

    private void timeline(Ui u, float l, float t, float r, float b) {
        Project p = v.project();
        Look k = u.k;
        Engine e = v.s.engine;
        int bars = p.songBars();
        if (bars == 0 && !blank) {
            boolean any = false;
            for (int s = 0; s < Project.SCENES; s++) any |= Session.filled(p, s) > 0;
            if (any) empty(u, l, t, r, b, "timeline", "No song yet", "Monogrid can arrange your scenes into a whole song. Or put it together yourself, one scene after another.",
                    "Arrange for me", "magic", ARRANGE, "Build it myself", null, FRESH);
            else empty(u, l, t, r, b, "timeline", "No song yet", "The timeline plays your scenes one after another. Make some clips in Scenes first.", "Go to scenes", "grid", FRESH, null, null, 0);
            return;
        }
        if (curveT >= p.tracks.length) curves = false;
        if (!side) { tools(u, l, t, r); t += 46; }
        addRow = side || tallPanel(b - t) > 130;
        float gr = side ? r - 212 : r, nw = gr - l >= 860 ? 172 : gr - l >= 600 ? 140 : r - l < 340 ? 88 : 92, bare = !side && v.low() ? curves || chosen() != null ? 46 : brush != -2 ? 112 : 0 : -1, gb = side ? b : b - (bare >= 0 ? bare : curves ? 106 : tallPanel(b - t)), ch = curves ? side ? 62 : 84 : 0;
        laneL = l + nw; laneR = gr; laneT = t + 46; laneB = gb - ch;
        laneH = Math.max(LANE, Math.min(74, (laneB - laneT - 6) / p.tracks.length));
        float view = laneR - laneL, content = p.tracks.length * laneH + 6;
        int all = Math.min(Project.MAX_BARS, Math.max(bars + 16, (int) Math.ceil(view / barW)));
        at.maxX = Math.max(0, all * barW - view);
        at.maxY = Math.max(0, content - (laneB - laneT));
        at.to(at.x, at.y);
        move(u.now);
        double tick = v.tick();
        boolean plays = v.playing() && e.song && tick >= 0;
        if (plays && u.now - touchedAt > 2500 && mode == NONE) { // the view follows the music
            float want = (float) (tick / Project.BAR) * barW - view * 0.4f;
            if (Math.abs(want - at.x) > 1) at.to(at.x + (want - at.x) * (Math.abs(want - at.x) > view ? 1 : 0.12f), at.y);
        }

        u.spot("lanes", laneL, laneT, laneR, Math.min(laneB, laneT + p.tracks.length * laneH - at.y));
        u.spot("ruler", laneL, t, laneR, laneT);

        // Lanes.
        u.clip(laneL, laneT, laneR, laneB);
        float floor = Math.min(laneB, laneT + p.tracks.length * laneH - at.y);
        int first = (int) (at.x / barW), last = Math.min(all, first + (int) (view / barW) + 2), step = barW >= 26 ? 1 : 4;
        for (int i = 0; i < p.tracks.length; i++) {
            float y = laneT + i * laneH - at.y;
            if (y > laneB || y + laneH < laneT) continue;
            u.fill.setColor(k.tint(k.surface, i, i == v.track ? 0.4f : 0.16f));
            u.c.drawRect(laneL, y + 1, laneR, y + laneH - 1, u.fill);
        }
        for (int q = first / step * step; q <= last; q += step) u.rule(x(q), laneT, x(q), floor, q % 4 == 0 ? k.highest : k.high, q % 4 == 0 && step == 1 ? 1.4f : 1);
        for (int i = 0; i < p.tracks.length; i++) {
            float y = laneT + i * laneH - at.y;
            if (y > laneB || y + laneH < laneT) continue;
            for (Project.Block q : p.tracks[i].song) {
                boolean moved = (mode == MOVE || mode == RESIZE) && i == selT && q.bar == selBar;
                if (q.bar < last && q.bar + q.bars > first) block(u, i, q, y, moved);
            }
            if ((mode == MOVE || mode == RESIZE) && i == selT && ghost != null) block(u, i, ghost, y, false);
        }
        if (loops()) { u.fill.setColor(Look.fade(k.primary, 0.07f)); u.c.drawRect(x(e.loopFrom), laneT, x(e.loopTo), floor, u.fill); }
        u.unclip();
        u.dragArea(LANES, 0, 0, laneL, laneT, laneR, laneB);

        ruler(u, p, l, t, first, last, bars);
        if (ch > 0) curve(u, l, laneB, gr, gb, first, last);

        // Track names over the left edge.
        u.fill.setColor(k.surface);
        u.c.drawRect(l, t, laneL, laneB, u.fill);
        u.text("Section", l + 34, t + 11, Ui.TINY, k.faint, Ui.LEFT);
        u.text("Bar", l + 34, t + 31, Ui.TINY, k.faint, Ui.LEFT);
        u.clip(l, laneT, laneL, laneB);
        for (int i = 0; i < p.tracks.length; i++) {
            float y = laneT + i * laneH - at.y;
            if (y < laneB && y + laneH > laneT) head(u, i, l, y, laneL, laneH);
        }
        u.unclip();

        // Playhead over everything.
        if (plays || !v.playing()) {
            float x = plays ? laneL + (float) (tick / Project.BAR) * barW - at.x : x(e.startBar);
            if (x >= laneL - 1 && x <= laneR) {
                boolean held = mode == LOOP && seek && begun;
                if (held) x = x(e.startBar);
                u.rule(x, t + 41, x, ch > 0 ? gb - 1 : floor, k.primary, plays ? 2 : 1.4f);
                // A handle with the bar in it, to drag to where the music should start.
                int bar = held || !plays ? e.startBar + 1 : (int) (tick / Project.BAR) + 1;
                float hw = Math.max(20, u.width("" + bar, Ui.TINY) + 12), hx = Math.max(laneL, Math.min(laneR - hw, x - hw / 2));
                u.round(hx, t + 23, hx + hw, t + 41, 6, k.primary);
                u.text("" + bar, hx + hw / 2, t + 32, Ui.TINY, k.onPrimary, Ui.CENTRE);
            }
        }

        float pl = side ? gr + 8 : l, pt = side ? t : gb;
        Project.Block c = chosen();
        if (curves) {
            String now = drawing && drawn == drawn ? v.text(curveT, curveP, drawn) : null;
            chips(u, "song curve", CURVE_ACTS, curveT < 0 ? "mixer" : Icons.track(p.tracks[curveT]), curveT < 0 ? k.primary : k.track(curveT), (curveT < 0 ? "Whole song" : p.tracks[curveT].name) + ", "
                    + v.name(curveT, curveP).toLowerCase(java.util.Locale.US) + (now == null ? "" : ": " + now), erase ? "Draw over the line to erase it" : "Draw the line with a finger", false, pl, pt, r, b);
        } else if (c != null) {
            chips(u, "song block", BLOCK_ACTS, Icons.track(p.tracks[selT]), k.track(selT), SongEdit.scene(p, c.scene) + (c.bars == 1 ? ", bar " + (c.bar + 1) : ", bars " + (c.bar + 1) + " to " + (c.bar + c.bars)),
                    "Hold to move it, drag its right edge to resize", false, pl, pt, r, b);
        } else if (bare != 0) brushes(u, pl, pt, r, b);
    }

    /** Is there a row of buttons that add scenes? Otherwise one of the tools does it. */
    boolean addRow = true;

    private void appendWhich() {
        final Project p = v.project();
        final List<Integer> l = new ArrayList<>();
        for (int s = 0; s < p.sceneCount(); s++) if (Session.filled(p, s) > 0) l.add(s);
        String[] names = new String[l.size()];
        for (int i = 0; i < names.length; i++) names[i] = SongEdit.scene(p, l.get(i));
        v.choose("Add to the end of the song", names, null, null, -1, new StudioView.Pick() {
            @Override public void picked(int i) { append(l.get(i)); }
        });
    }

    /** Room for the row that adds whole scenes, unless height is short. */
    private static float tallPanel(float height) { return height < 400 ? 112 : 154; }

    /** Plays a whole scene after everything that is there. */
    private void append(int s) {
        Project p = v.project();
        int from = p.songBars(), n = 4;
        for (Project.Track k : p.tracks) if (k.clips[s] != null) n = Math.max(n, Math.min(16, SongEdit.bars(k.clips[s])));
        if (from + n > Project.MAX_BARS) { v.say("The timeline is full"); return; }
        v.s.snapshot();
        for (Project.Track k : p.tracks) if (k.clips[s] != null) k.put(from, n, s);
        String name = SongEdit.scene(p, s);
        if (p.marks.length == 0 || !p.marks[p.marks.length - 1].name.equals(name)) SongEdit.mark(p, from, name);
        calm();
        blank = false;
        at.maxX = 1e6f;
        at.to(Math.max(0, (from + n) * barW - (laneR - laneL) + 30), at.y);
        touchedAt = SystemClock.uptimeMillis();
        v.s.touched();
        v.sayUndo(name + " added, bars " + (from + 1) + " to " + (from + n));
    }

    /** One button for each scene. Returns the y below. */
    private float scenesRow(Ui u, float l, float t, float r) {
        Project p = v.project();
        float x = l + (side ? 14 : 16), w = 0;
        String head = side ? "Add" : "Add to the end";
        u.text(head, x, t + 20, Ui.SMALL, u.k.on, Ui.LEFT);
        float from = x + u.width(head, Ui.SMALL) + 6;
        for (int s = 0; s < p.sceneCount(); s++) if (Session.filled(p, s) > 0) w += u.chipWidth(SongEdit.scene(p, s), "plus") + 8;
        Ui.Scroll q = u.scroll("song append", from, t, r, t + 40, w + 16, 40, -1);
        x = from + 4 - q.x;
        for (int s = 0; s < p.sceneCount(); s++) if (Session.filled(p, s) > 0) x = u.chip(APPEND, s, x, t + 4, SongEdit.scene(p, s), "plus", false);
        u.endScroll();
        return t + 42;
    }

    private float x(double bar) { return laneL + (float) (bar * barW) - at.x; }

    private int bar(float x) { return Project.range((int) Math.floor((x - laneL + at.x) / barW), 0, Project.MAX_BARS - 1); }

    private int row(float y) { int i = (int) Math.floor((y - laneT + at.y) / laneH); return i < 0 || i >= v.project().tracks.length ? -1 : i; }

    private void block(Ui u, int t, Project.Block q, float y, boolean faded) {
        Project p = v.project();
        Look k = u.k;
        Project.Clip c = p.tracks[t].clips[q.scene];
        float l = x(q.bar) + 0.75f, r = x(q.bar + q.bars) - 0.75f, top = y + 2, b = y + laneH - 2;
        boolean on = t == selT && (q.bar == selBar || q == ghost) && !faded, heard = p.audible(t);
        int box = heard && c != null ? k.trackBox(t) : Look.mix(k.surface, k.trackBox(t), 0.5f);
        if (faded) box = Look.mix(k.low, box, 0.4f);
        u.round(l, top, r, b, 6, box);
        if (faded) return;
        float from = Math.max(l, laneL), room = Math.min(r, laneR) - from;
        String name = SongEdit.scene(p, q.scene);
        boolean words = u.width(name, Ui.TINY) + 8 <= room, letter = !words && room >= 13 && from == l;
        if (words || letter) u.text(words ? name : SongEdit.letter(q.scene), from + 4, top + 8, Ui.TINY, k.onTrackBox(t), Ui.LEFT);
        if (c != null) {
            double steps = 16 * Project.SPEEDS[c.speed];
            SongEdit.notes(u, c, p.tracks[t].drums(), l + 1, top + 16, r - 1, b - 4, heard ? k.track(t) : Look.mix(box, k.track(t), 0.5f), q.shift * steps, q.bars * steps, laneL, laneR);
        }
        if (on) {
            u.outline(l, top, r, b, 6, k.primary, 2);
            if (r - l > 16) u.round(r - 6.5f, top + 10, r - 4, b - 10, 1.2f, k.primary);
        }
    }

    private void ruler(Ui u, Project p, float l, float t, int first, int last, int bars) {
        Look k = u.k;
        Engine e = v.s.engine;
        u.clip(laneL, t, laneR, laneT);
        if (loops()) u.round(x(e.loopFrom), t + 23, x(e.loopTo), t + 40, 6, k.second);
        int step = 1;
        while (step * barW < 30) step *= step == 1 ? 4 : 2;
        for (int q = first / step * step; q <= last; q += step) {
            boolean in = loops() && q >= e.loopFrom && q < e.loopTo;
            u.text("" + (q + 1), x(q) + 5, t + 31, Ui.TINY, in ? k.onSecond : q < bars ? k.soft : k.faint, Ui.LEFT);
        }
        u.dragArea(RULER, 0, 0, laneL, t, laneR, laneT);
        for (int i = 0; i < p.marks.length; i++) {
            Project.Mark m = p.marks[i];
            int end = i + 1 < p.marks.length ? p.marks[i + 1].bar : Math.max(bars, m.bar + 4);
            float a = x(m.bar) + 0.75f, z = x(end) - 0.75f;
            if (z < laneL || a > laneR) continue;
            u.round(a, t + 1, z, t + 21, 6, u.hot(MARK, i, 0) ? k.highest : k.high);
            float from = Math.max(a, laneL), room = z - from - 8;
            boolean fits = u.width(m.name, Ui.TINY) <= room;
            if (fits || room > 34) u.text(m.name, from + 5, t + 11, Ui.TINY, k.soft, Ui.LEFT, room);
            else if (room > 6 && from == a) u.text(m.name.substring(0, 1), from + 4, t + 11, Ui.TINY, k.soft, Ui.LEFT);
            u.hit(MARK, i, 0, a, t, z, t + 22);
        }
        u.unclip();
    }

    /** What to paint with: the selected track's clips and an eraser. */
    private void brushes(Ui u, float l, float t, float r, float b) {
        Project p = v.project();
        Look k = u.k;
        int tr = Math.min(v.track, p.tracks.length - 1), n = 1;
        Project.Track q = p.tracks[tr];
        panel(u, l, t, r, b);
        if (side || b - t > 130) t = scenesRow(u, l, t + 2, r);
        float x = l + (side ? 14 : 16), end = r - (side ? 12 : 16);
        u.icon(Icons.track(q), x + 8, t + 20, 17, k.track(tr));
        u.text("Or paint " + q.name + " only", x + 24, t + 20, Ui.SMALL, k.on, Ui.LEFT, end - x - 24);
        for (Project.Clip c : q.clips) if (c != null) n++;
        String hint = !v.tips() && n > 1 && brush == -2 ? "" : n == 1 ? "This track has no clips yet. Make one in Scenes." : brush == -1 ? "Drag over bars to clear them" : brush >= 0 ? "Drag over bars to paint. Tap it again to stop." : "Pick a clip, then drag over bars";
        float y = t + 40;
        if (hint.isEmpty()) y -= side ? 0 : 4; else if (side) y = u.paragraph(hint, x, y - 5, end - x, Ui.NOTE, k.faint) + 8; else { u.text(hint, x, y, Ui.NOTE, k.faint, Ui.LEFT, end - x); y += 14; }
        float w = side ? (end - x - 8) / 2 : 66, h = 46, m = side ? 14 : 16;
        Ui.Scroll s = side ? u.scroll("song brush", l, y, r, b, r - l, (n + 1) / 2 * (h + 8) + 4, -1) : u.scroll("song brush", l, y, r, y + h + 4, n * (w + 8) + 24, h, -1);
        int i = 0;
        for (int c = -1; c < Project.SCENES; c++) {
            if (c >= 0 && q.clips[c] == null) continue;
            float a = side ? x + i % 2 * (w + 8) : l + m + i * (w + 8) - s.x, top = side ? y + i / 2 * (h + 8) - s.y : y;
            i++;
            boolean on = brush == c;
            if (c < 0) {
                u.round(a, top, a + w, top + h, 8, on ? k.second : u.hot(BRUSH, c, 0) ? k.highest : k.high);
                u.icon("close", a + w / 2, top + 16, 17, on ? k.onSecond : k.soft);
                u.text("Eraser", a + w / 2, top + 34, Ui.TINY, on ? k.onSecond : k.soft, Ui.CENTRE);
            } else {
                u.round(a, top, a + w, top + h, 8, k.trackBox(tr));
                u.text(SongEdit.scene(p, c), a + 6, top + 11, Ui.TINY, k.onTrackBox(tr), Ui.LEFT, w - 10);
                SongEdit.notes(u, q.clips[c], q.drums(), a + 6, top + 20, a + w - 6, top + h - 5, k.track(tr), 0, q.clips[c].steps, a, a + w);
            }
            if (on) u.outline(a, top, a + w, top + h, 8, k.primary, 2);
            u.hit(BRUSH, c, 0, a - 3, top, a + w + 3, top + h);
        }
        u.endScroll();
    }

    // ---- fingers on the timeline ----

    private static final int NONE = 0, PAN = 1, PAINT = 2, MOVE = 3, RESIZE = 4, PINCH = 5, LOOP = 6, IGNORE = 7;
    private int mode = NONE, anchor, paintT;
    private boolean begun, lifted;
    private float lastX, lastY, startX, startY, flingX, flingY, pinch, pinchX;
    private long moveAt, frameAt;
    private Project.Block ghost;
    private Project.Block[] before;
    private final float[] fx = new float[12], fy = new float[12];
    private final boolean[] down = new boolean[12];

    private int fingers() { int n = 0; for (boolean d : down) if (d) n++; return n; }

    /** Per frame: a flicked timeline rolls on, and one that is dragged against its edge moves along. */
    private void move(long now) {
        float ms = Math.min(40, now - frameAt);
        frameAt = now;
        if (mode == NONE && Math.abs(flingX) + Math.abs(flingY) > 0.02f) {
            at.to(at.x - flingX * ms, at.y - flingY * ms);
            flingX *= (float) Math.exp(-ms / 260);
            flingY *= (float) Math.exp(-ms / 260);
            touchedAt = now;
        }
        boolean pulls = (mode == PAINT || mode == LOOP) && begun || mode == MOVE || mode == RESIZE && begun;
        if (!pulls) return;
        float by = lastX > laneR - 22 ? 1 : lastX < laneL + 16 && at.x > 0 ? -1 : 0;
        if (by == 0) return;
        at.maxX = Math.max(at.maxX, Math.min(Project.MAX_BARS * barW - (laneR - laneL), at.x + 20));
        at.to(at.x + by * ms * 0.25f, at.y);
        if (mode == LOOP) loopTo(lastX); else pull(lastX);
    }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (id == DRAW) { drawCurve(phase, x, y); return; }
        if (id == RULER) { rulerDrag(phase, x, dx); return; }
        if (id != LANES) return;
        touchedAt = SystemClock.uptimeMillis();
        if (phase == DOWN) {
            down[finger] = true;
            fx[finger] = x; fy[finger] = y;
            flingX = flingY = 0;
            if (fingers() == 2) {
                if (mode == PAINT && begun) { v.project().tracks[paintT].song = before; v.s.touched(); }
                ghost = null;
                mode = PINCH;
                pinch = 0;
                return;
            }
            if (fingers() > 2) return;
            lifted = begun = false;
            startX = lastX = x; startY = lastY = y;
            moveAt = touchedAt;
            anchor = bar(x);
            Project.Block c = chosen();
            float edge = c == null ? 0 : x(c.bar + c.bars);
            if (c != null && brush == -2 && !curves && row(y) == selT && x > edge - Math.min(18, c.bars * barW / 2) && x < edge + 12) { mode = RESIZE; ghost = null; }
            else mode = brush > -2 && !curves ? PAINT : PAN;
        } else if (phase == Screen.MOVE) {
            float mx = x - fx[finger], my = y - fy[finger];
            fx[finger] = x; fy[finger] = y;
            if (mode == PINCH) { pinched(); return; }
            lastX = x; lastY = y;
            if (!begun && mode != MOVE) {
                if (dx * dx + dy * dy <= 64) return;
                begun = true;
                if (mode == PAINT) { if (!startPaint()) { mode = IGNORE; return; } }
                else if (mode == PAN) { mx = dx; my = dy; }
            }
            if (mode == PAN) {
                at.to(at.x - mx, at.y - my);
                float ms = Math.max(1, touchedAt - moveAt);
                moveAt = touchedAt;
                flingX = flingX * 0.6f + mx / ms * 0.4f;
                flingY = flingY * 0.6f + my / ms * 0.4f;
            } else if (mode != IGNORE) pull(x);
        } else {
            down[finger] = false;
            if (fingers() > 0) return;
            if ((mode == SongScreen.MOVE || mode == RESIZE) && ghost != null) drop();
            if (mode == PAINT && begun) v.s.touched();
            if (mode != PAN) flingX = flingY = 0;
            mode = NONE;
            ghost = null;
        }
    }

    private void pinched() {
        float ax = 0, bx = 0;
        int n = 0;
        for (int i = 0; i < down.length; i++) if (down[i]) { if (n++ == 0) ax = fx[i]; else bx = fx[i]; }
        float d = Math.max(30, Math.abs(ax - bx)), mid = (ax + bx) / 2;
        if (pinch > 0) {
            double bar = (pinchX - laneL + at.x) / barW;
            barW = Math.max(3, Math.min(110, barW * d / pinch));
            at.maxX = 1e6f;
            at.to((float) (bar * barW) - (mid - laneL), at.y);
        }
        pinch = d;
        pinchX = mid;
    }

    /** A held block comes loose and follows the finger. */
    @Override boolean hold(int id, int a, int b, float x, float y) {
        final Project p = v.project();
        if (id == TRACK) { v.select(a, -1); v.open(new TrackSheet(a)); return true; }
        if (id == SCENE && a < p.sceneCount()) { v.select(v.track, a); v.open(new SceneSheet(a)); return true; }
        if (id == CHORDS) { tap(id, a, b, x, y); return true; }
        if (id == MARK) { tap(id, a, b, x, y); return true; }
        if (id == CELL && p.tracks[a].clips[b] != null) { v.select(a, b); v.open(new ClipSheet(a, b)); return true; }
        if (id == LANES && (mode == PAN || mode == RESIZE) && !begun) {
            int t = row(y);
            Project.Block q = t < 0 ? null : p.tracks[t].at(bar(x));
            if (q == null) return false;
            choose(t, q);
            anchor = bar(x);
            ghost = q;
            mode = MOVE;
            lifted = true;
            v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        }
        return false;
    }

    private void choose(int t, Project.Block q) { selT = t; selBar = q.bar; v.select(t, q.scene); }

    private boolean startPaint() {
        int t = row(startY);
        if (t < 0) return false;
        Project.Track k = v.project().tracks[t];
        if (brush >= 0 && k.clips[brush] == null) { v.say(k.name + " has no clip in " + SongEdit.scene(v.project(), brush)); return false; }
        v.s.snapshot();
        v.select(t, brush >= 0 ? brush : -1);
        paintT = t;
        before = k.song;
        selBar = -1;
        return true;
    }

    /** Paints, moves or resizes up to the bar under the finger. */
    private void pull(float x) {
        int now = bar(x);
        if (mode == PAINT) {
            Project.Track k = v.project().tracks[paintT];
            int a = Math.min(anchor, now), n = Math.abs(now - anchor) + 1;
            k.song = before;
            paint(k, a, n);
            v.invalidate();
            return;
        }
        Project.Block c = chosen();
        if (c == null) return;
        if (mode == MOVE) ghost = new Project.Block(Project.range(c.bar + now - anchor, 0, Project.MAX_BARS - c.bars), c.bars, c.scene, c.shift);
        else if (mode == RESIZE) ghost = new Project.Block(c.bar, Project.range(Math.round((x - laneL + at.x) / barW) - c.bar, 1, Project.MAX_BARS - c.bar), c.scene, c.shift);
    }

    /** Paints bars; next to a block of the same scene the clip simply goes on. */
    private void paint(Project.Track k, int bar, int bars) {
        bars = Math.min(bars, Project.MAX_BARS - bar);
        if (brush < 0) { k.put(bar, bars, -1); return; }
        Project.Block left = bar > 0 ? k.at(bar - 1) : null;
        if (left != null && left.scene == brush) SongEdit.place(k, new Project.Block(left.bar, Math.max(left.bars, bar + bars - left.bar), brush, left.shift));
        else k.put(bar, bars, brush);
    }

    private void drop() {
        Project.Block c = chosen();
        if (c == null || ghost.bar == c.bar && ghost.bars == c.bars) return;
        Project.Track k = v.project().tracks[selT];
        v.s.snapshot();
        k.put(c.bar, c.bars, -1);
        SongEdit.place(k, ghost);
        selBar = ghost.bar;
        v.s.touched();
    }

    /** The ruler was touched at the marker: it follows the finger. */
    private boolean seek;

    /** Puts the marker on the bar under the finger. Music that plays jumps there once the finger lets go. */
    private void from(float x, boolean now) {
        Engine e = v.s.engine;
        int bar = Math.min(bar(x), Math.max(0, v.project().songBars() - 1));
        if (loops() && (bar < e.loopFrom || bar >= e.loopTo)) e.loopFrom = e.loopTo = 0;
        e.startBar = bar;
        if (now && v.playing()) playSong(bar);
    }

    private void rulerDrag(int phase, float x, float dx) {
        Engine e = v.s.engine;
        touchedAt = SystemClock.uptimeMillis();
        if (phase == DOWN) {
            double tick = v.playing() && e.song ? v.tick() : -1;
            anchor = bar(x);
            begun = false;
            mode = LOOP;
            lastX = x;
            seek = Math.abs(x - (tick >= 0 ? laneL + (float) (tick / Project.BAR) * barW - at.x : x(e.startBar))) < 16;
        }
        else if (phase == Screen.MOVE) {
            lastX = x;
            if (!begun && Math.abs(dx) <= 8) return;
            begun = true;
            if (seek) from(x, false); else loopTo(x);
        } else {
            mode = NONE;
            if (begun && seek) from(lastX, true); else if (begun && !v.playing()) e.startBar = e.loopFrom;
        }
    }

    private void loopTo(float x) {
        Engine e = v.s.engine;
        int now = bar(x), a = Math.min(anchor, now), z = Math.max(anchor, now) + 1;
        e.loopFrom = a;
        e.loopTo = z;
        v.invalidate();
    }

    // ---- curves ----

    private boolean drawing;
    private float curveTop, curveEnd, drawn = Float.NaN, lastV;
    private int lastBeat;

    private Project.Curve line() {
        for (Project.Curve c : v.project().curves) if (c.track == curveT && c.param == curveP) return c;
        return null;
    }

    private float rest() { return curveT < 0 ? v.project().master[curveP] : v.project().tracks[curveT].p[curveP]; }

    private void curve(Ui u, float l, float t, float r, float b, int first, int last) {
        Look k = u.k;
        int color = curveT < 0 ? k.primary : k.track(curveT);
        curveTop = t + 10;
        curveEnd = b - 8;
        float h = curveEnd - curveTop;
        u.fill.setColor(k.container);
        u.c.drawRect(laneL, t + 3, r, b, u.fill);
        u.clip(laneL, t, r, b);
        for (int q = first / 4 * 4; q <= last; q += 4) u.rule(x(q), t + 3, x(q), b, k.highest, 1);
        float own = curveEnd - h * rest();
        u.rule(laneL, own, r, own, k.line, 1);
        Project.Curve c = line();
        if (c != null) {
            float[] v = c.v;
            for (int i = first * 4; i < Math.min(v.length, last * 4 + 4); i++) {
                if (v[i] != v[i]) continue;
                boolean more = i + 1 < v.length && v[i + 1] == v[i + 1];
                float a = x(i / 4.0), z = x((i + 1) / 4.0), y = curveEnd - h * v[i];
                u.rule(a, y, z, more ? curveEnd - h * v[i + 1] : y, color, 2);
            }
        }
        u.unclip();
        u.dragArea(DRAW, 0, 0, laneL, t, r, b);
        u.fill.setColor(k.surface);
        u.c.drawRect(l, t, laneL, b, u.fill);
        name(u, this.v.name(curveT, curveP), l + 16, (t + b) / 2 - 7, laneL - l - 24, Ui.TINY, k.on, Ui.LEFT);
        u.text(curveT < 0 ? "Whole song" : this.v.project().tracks[curveT].name, l + 16, (t + b) / 2 + 11, Ui.TINY, k.faint, Ui.LEFT, laneL - l - 22);
    }

    private void drawCurve(int phase, float x, float y) {
        touchedAt = SystemClock.uptimeMillis();
        Project p = v.project();
        if (phase == UP) {
            drawing = false;
            Project.Curve c = line();
            if (c != null) {
                boolean any = false;
                for (float q : c.v) any |= q == q;
                if (!any) dropLine();
            }
            v.s.touched();
            return;
        }
        int beat = Project.range((int) Math.floor((x - laneL + at.x) / barW * 4), 0, Project.MAX_BARS * 4 - 1);
        float value = Math.max(0, Math.min(1, (curveEnd - y) / (curveEnd - curveTop)));
        if (StudioView.rest(curveT, curveP) == 0.5f && Math.abs(value - 0.5f) < 0.035f) value = 0.5f;
        if (phase == DOWN) { v.s.snapshot(); drawing = true; lastBeat = beat; lastV = value; }
        Project.Curve c = line();
        if (c == null) {
            if (erase) return;
            c = new Project.Curve(curveT, curveP, new float[0]);
            p.curves = Arrays.copyOf(p.curves, p.curves.length + 1);
            p.curves[p.curves.length - 1] = c;
        }
        float[] a = c.v;
        int need = Math.max(beat, lastBeat) + 1;
        if (a.length < need) {
            float[] n = Arrays.copyOf(a, Math.min(Project.MAX_BARS * 4, Math.max(need, p.songBars() * 4)));
            Arrays.fill(n, a.length, n.length, Float.NaN);
            a = n;
        } else a = a.clone();
        int from = Math.min(beat, lastBeat), to = Math.max(beat, lastBeat);
        for (int i = from; i <= to; i++) a[i] = erase ? Float.NaN : beat == lastBeat ? value : lastV + (value - lastV) * (i - lastBeat) / (beat - lastBeat);
        c.v = a;
        lastBeat = beat;
        lastV = value;
        drawn = erase ? Float.NaN : value;
        v.s.touched();
    }

    private void dropLine() {
        List<Project.Curve> l = new ArrayList<>();
        for (Project.Curve c : v.project().curves) if (c.track != curveT || c.param != curveP) l.add(c);
        v.project().curves = l.toArray(new Project.Curve[0]);
    }

    private void chooseCurve() {
        final Project p = v.project();
        final int tr = v.track;
        int[] master = {Params.M_VOLUME, Params.M_FILTER, Params.M_DRIVE, Params.M_PUMP, Params.M_WIDTH, Params.M_ECHO_REPEAT},
                own = {Params.VOLUME, Params.SWEEP, Params.PAN, Params.SEND_DELAY, Params.SEND_REVERB, Params.DUCK};
        final List<int[]> l = new ArrayList<>();
        for (Project.Curve c : p.curves) l.add(new int[]{c.track, c.param});
        int had = l.size();
        for (int q : master) once(l, -1, q);
        for (int q : own) once(l, tr, q);
        if (!p.tracks[tr].drums()) {
            for (int m = 0; m < Params.MACROS; m++) once(l, tr, Params.MACRO + m);
            once(l, tr, Params.FILTER + Params.F_CUTOFF);
        }
        String[] names = new String[l.size()], more = new String[l.size()], icons = new String[l.size()];
        int now = -1;
        for (int i = 0; i < names.length; i++) {
            int[] q = l.get(i);
            names[i] = v.name(q[0], q[1]);
            more[i] = (q[0] < 0 ? "Whole song" : p.tracks[q[0]].name) + (i < had ? ", has a line" : "");
            icons[i] = q[0] < 0 ? "mixer" : Icons.track(p.tracks[q[0]]);
            if (curves && q[0] == curveT && q[1] == curveP) now = i;
        }
        v.choose("What should move?", names, more, icons, now, new StudioView.Pick() {
            @Override public void picked(int i) { curveT = l.get(i)[0]; curveP = l.get(i)[1]; curves = true; erase = false; selBar = -1; brush = -2; v.invalidate(); }
        });
    }

    private static void once(List<int[]> l, int track, int param) {
        for (int[] q : l) if (q[0] == track && q[1] == param) return;
        l.add(new int[]{track, param});
    }

    // ---- taps ----

    @Override void doubleTap(int id, int a, int b, float x, float y) { if (id != CELL) tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        final Project p = v.project();
        Engine e = v.s.engine;
        switch (id) {
            case VIEW: view = a; if (!v.playing()) heed(); break;
            case NEXT: next(); break;
            case ARRANGE: arrange(); break;
            case TRACK:
                if (a == v.track && view == SCENES) { v.go(StudioView.TRACK); break; } // again: open it
                v.select(a, -1); selBar = -1; if (brush >= 0 && p.tracks[a].clips[brush] == null) brush = -2; break;
            case SCENE: if (a >= p.sceneCount()) fresh(); else { v.select(v.track, a); launchScene(a); } break;
            case CHORDS: v.select(v.track, a); v.open(new ChordSheet(a)); break;
            case CELL: cellTap(a, b); break;
            case ADD: addTrack(); break;
            case ACT: act(a); break;
            case IDEAS: v.flipIdeas(); break;
            case STEP: NextStep.go(v, a); break;
            case APPEND: append(a); break;
            case MORE: v.open(new ClipSheet(v.track, v.scene)); break;
            case STOP_TAPE: stopTape(); break;
            case FRESH:
                if (p.tracks.length == 0) style();
                else if (Session.filled(p, v.scene) == 0 && empty(p)) view = SCENES;
                else { blank = true; for (int s = Project.SCENES - 1; s >= 0; s--) if (v.track().clips[s] != null) brush = s; }
                break;
            case TOOL:
                if (a == 0) { if (v.playing() && e.song) v.setPlaying(false); else playSong(e.startBar); }
                else if (a == 1) { if (taping) stopTape(); else startTape(); }
                else if (a == 2) { if (curves) curves = false; else chooseCurve(); }
                else if (a == 7) { e.startBar = 0; at.to(0, at.y); }
                else if (a == 3) v.open(loops() ? new BarsSheet(e.loopFrom, e.loopTo) : new BarsSheet(e.startBar, Math.min(Project.MAX_BARS, e.startBar + 4)));
                else if (a == 5) v.open(new ExportSheet());
                else if (a == 6) appendWhich();
                else e.loopFrom = e.loopTo = 0;
                break;
            case RULER: {
                from(x, true);
                break;
            }
            case MARK: mark(p.marks[a]); break;
            case BRUSH: brush = brush == a ? -2 : a; selBar = -1; if (brush >= 0) v.select(v.track, a); break;
            case LANES: lanesTap(x, y); break;
            default:
        }
        v.invalidate();
    }

    private static boolean empty(Project p) { for (int s = 0; s < Project.SCENES; s++) if (Session.filled(p, s) > 0) return false; return true; }

    private void lanesTap(float x, float y) {
        if (lifted) return;
        int t = row(y), bar = bar(x);
        if (t < 0) { selBar = -1; return; }
        Project.Track k = v.project().tracks[t];
        if (brush > -2 && !curves) {
            if (!startPaint()) return;
            Project.Block q = k.at(bar);
            if (brush >= 0) paint(k, bar, SongEdit.bars(k.clips[brush])); else if (q != null) k.put(q.bar, q.bars, -1);
            v.s.touched();
            return;
        }
        Project.Block q = k.at(bar);
        if (!v.playing() && !loops()) from(x, false); // Play starts where the song was touched
        if (q == null || t == selT && q.bar == selBar) { selBar = -1; v.select(t, -1); } else choose(t, q);
    }

    // ---- playing ----

    private void launchScene(int s) {
        Engine e = v.s.engine;
        if (e.song) { v.select(v.track, s); v.setSong(false); } else e.launchScene(s);
        if (!v.playing()) v.setPlaying(true);
    }

    /** Plays one clip, together with whatever runs on the other tracks. */
    private void launch(int t, int s) {
        Engine e = v.s.engine;
        if (e.song) { v.select(t, s); v.setSong(false); } else e.launch(t, s);
        if (!v.playing()) v.setPlaying(true);
    }

    /** Makes sure a clip that was just changed is heard. */
    private void hear(int t, int s) {
        Engine e = v.s.engine;
        if (e.song || !v.playing() || e.sceneOf(t) != s || e.queuedOf(t) != -2) launch(t, s);
    }

    private void playSong(int bar) {
        Engine e = v.s.engine;
        if (v.project().songBars() == 0) { v.say("The timeline is empty"); return; }
        if (v.playing()) v.setPlaying(false); // this moves the marker, so it comes first
        e.startBar = Math.min(bar, v.project().songBars() - 1);
        v.setSong(true);
        v.setPlaying(true);
        touchedAt = 0;
    }

    private void cellTap(int t, int s) {
        Engine e = v.s.engine;
        boolean on = t == v.track && s == v.scene, runs = v.playing() && !e.song && (e.queuedOf(t) == -2 ? e.sceneOf(t) : e.queuedOf(t)) == s;
        if (on) { v.go(StudioView.TRACK); return; } // again: open it
        v.select(t, s);
        if (v.project().tracks[t].clips[s] != null && !runs) launch(t, s);
    }

    // ---- making things ----

    /** Play starts what this page shows: the scenes or the timeline. */
    void heed() {
        boolean song = view == TIMELINE;
        if (v.s.engine.song != song && (!song || v.project().songBars() > 0)) v.setSong(song);
    }

    void addTrack() {
        if (v.project().tracks.length >= Project.MAX_TRACKS) { v.say("A song holds " + Project.MAX_TRACKS + " tracks"); return; }
        v.choose("Add a track", Project.ROLE_NAMES, ROLE_ABOUT, ROLE_ICONS, -1, new StudioView.Pick() {
            @Override public void picked(int i) { addRole(i); }
        });
    }

    /** A new track with a sound and a part for every scene. */
    void addRole(int i) {
        Project p = v.project();
        v.s.snapshot();
        Project.Track k = new Project.Track(i);
        k.name = SongEdit.unique(Project.ROLE_NAMES[i], SongEdit.trackNames(p));
        SongEdit.fit(v.random, p, k);
        int t = p.tracks.length, n = p.sceneCount();
        Project.Track[] a = Arrays.copyOf(p.tracks, t + 1);
        a[t] = k;
        p.tracks = a;
        if (n == 0) { n = 1; v.scene = 0; }
        for (int s = 0; s < n; s++) {
            if (t > 0 && Session.filled(p, s) == 0 && n > 1) continue;
            SongEdit.chords(v.random, p, s);
            k.clips[s] = Maker.make(v.random, p, t, s, p.style, SongEdit.feel(v.random));
        }
        v.s.prepare(p);
        v.track = t;
        v.s.touched();
        if (k.clips[v.scene] != null) hear(t, v.scene);
        v.u.scroll("song grid").y = 1e5f;
        v.sayUndo(k.name + ": " + k.patch);
    }

    private void style() {
        v.choose("Pick a style", Styles.NAMES, Styles.ABOUT, Styles.PICTURES, -1, new StudioView.Pick() {
            @Override public void picked(int i) { v.s.create(Styles.make(i, System.nanoTime() & 0xFFFF)); v.track = 0; }
        });
    }

    /** An empty scene behind the last one, with chords so new parts fit together. */
    private void fresh() {
        Project p = v.project();
        int s = p.sceneCount();
        if (s >= Project.SCENES) return;
        v.s.snapshot();
        name(p, s);
        v.scene = s;
        v.s.touched();
    }

    private void name(Project p, int s) {
        SongEdit.chords(v.random, p, s);
        if (p.scenes[s].name.isEmpty()) p.scenes[s].name = "Scene " + (s + 1);
    }

    /** Asks how the music should go on, writes that scene and plays it. */
    void next() {
        Project p = v.project();
        if (p.sceneCount() >= Project.SCENES) { v.say("A song holds " + Project.SCENES + " scenes"); return; }
        if (Session.filled(p, v.scene) == 0) { v.say("Choose a scene that has clips first"); return; }
        final int from = v.scene;
        v.choose("What comes after " + SongEdit.scene(p, from) + "?", Arranger.MOVES, MOVE_ABOUT, MOVE_ICONS, -1, new StudioView.Pick() {
            @Override public void picked(int i) {
                Project p = v.project();
                v.s.snapshot();
                int s = SongEdit.insert(v, from);
                if (s < 0) return;
                Arranger.scene(v.random, p, from, s, i);
                p.scenes[s].name = SongEdit.unique(Arranger.MOVES[i], SongEdit.sceneNames(p, s));
                v.scene = s;
                v.s.touched();
                launchScene(s);
                v.u.scroll("song grid").x = Math.max(0, (s - 2) * 62);
            }
        });
    }

    void arrange() {
        final Project p = v.project();
        if (empty(p)) { v.say("Make some clips in Scenes first"); return; }
        final boolean had = p.songBars() > 0;
        v.choose("Arrange for me", Arranger.FORMS, FORM_ABOUT, new String[]{"bolt", "loop", "song", "DRONE"}, -1, new StudioView.Pick() {
            @Override public void picked(int i) {
                Project p = v.project();
                Engine e = v.s.engine;
                v.s.snapshot();
                Arranger.song(v.random, p, i);
                e.startBar = e.loopFrom = e.loopTo = 0;
                v.go(StudioView.SONG);
                view = TIMELINE;
                brush = -2;
                selBar = -1;
                at.x = 0;
                float d = v.scale();
                barW = Math.max(9, Math.min(44, laneR > laneL ? (laneR - laneL) / 20 : v.getWidth() / d / 26));
                v.s.touched();
                if (e.song && v.playing()) playSong(0); else v.setSong(true);
                v.sayUndo((had ? "New song: " : "Song ready: ") + p.songBars() + " bars");
            }
        });
    }

    void copyTo() {
        final Project p = v.project();
        final int from = v.scene, t = v.track;
        int count = p.sceneCount();
        final List<Integer> to = new ArrayList<>();
        for (int s = 0; s < Math.min(Project.SCENES, count + 1); s++) if (s != from) to.add(s);
        String[] names = new String[to.size()], more = new String[to.size()];
        for (int i = 0; i < names.length; i++) {
            int s = to.get(i);
            names[i] = s == count ? "New scene" : SongEdit.scene(p, s);
            more[i] = s == count ? "Starts a scene with this clip" : p.tracks[t].clips[s] == null ? "Nothing there yet" : "Replaces the clip there";
        }
        v.choose("Copy to scene", names, more, null, -1, new StudioView.Pick() {
            @Override public void picked(int i) {
                Project p = v.project();
                int s = to.get(i);
                Project.Clip c = p.tracks[t].clips[from].copy();
                v.s.snapshot();
                if (Theory.total(p.scenes[s].chords) == 0) p.scenes[s].chords = p.scenes[from].chords.clone();
                else if (!p.tracks[t].drums()) Theory.refit(c, p.scenes[from].chords, p.scenes[s].chords, p.key, p.scale);
                name(p, s);
                p.tracks[t].clips[s] = c;
                v.scene = s;
                v.s.touched();
                v.sayUndo("Copied to " + SongEdit.scene(p, s));
            }
        });
    }

    void act(int what) {
        final Project p = v.project();
        final int t = v.track, s = v.scene;
        Project.Track k = v.track();
        Project.Clip c = k.clips[s], now = null;
        Project.Block q = chosen();
        switch (what) {
            case EDIT: v.go(StudioView.TRACK); return;
            case STOP: if (v.s.engine.song) v.setPlaying(false); else v.s.engine.launch(t, -1); return;
            case HUM: v.open(k.drums() ? new NotesBeatSheet() : new HumSheet()); return;
            case CHORD: v.open(new ChordSheet(s)); return;
            case TAKE: v.open(new RecordSheet(-1)); return;
            case COPY: if (c != null) copyTo(); return;
            case CLEAR:
                if (c == null) return;
                v.s.snapshot();
                k.clips[s] = null;
                v.s.touched();
                v.sayUndo("Clip deleted");
                return;
            case IDEA: case MAKE:
                v.s.snapshot();
                name(p, s);
                now = Maker.make(v.random, p, t, s, p.style, SongEdit.feel(v.random));
                break;
            case MAKE_ALL:
                v.s.snapshot();
                name(p, s);
                for (int i = 0; i < p.tracks.length; i++) if (p.tracks[i].clips[s] == null) p.tracks[i].clips[s] = Maker.make(v.random, p, i, s, p.style, SongEdit.feel(v.random));
                v.s.touched();
                launchScene(s);
                return;
            case EMPTY: case RECORD:
                v.s.snapshot();
                name(p, s);
                k.clips[s] = new Project.Clip(Project.range(Theory.total(p.scenes[s].chords), 16, 64));
                v.s.touched();
                if (what == EMPTY) { v.go(StudioView.TRACK); return; }
                hear(t, s);
                v.setRecording(true);
                v.go(StudioView.TRACK);
                return;
            case VARY: case FILL: case SIMPLER: case BUSIER: case MANGLE:
                if (c == null) return;
                if (c.notes.length == 0) { v.say("This clip is empty. Try New idea."); return; }
                now = what == VARY ? Maker.vary(v.random, p, t, s, .5f) : what == FILL ? Maker.fill(v.random, p, t, s) : what == SIMPLER ? SongEdit.simpler(c)
                        : what == BUSIER ? SongEdit.busier(v.random, p, t, s) : Maker.mangle(v.random, c, .6f);
                if (now == null) { v.say("Only one note is left"); return; }
                v.s.snapshot();
                break;
            case B_PLAY: if (q != null) playSong(q.bar); return;
            case B_EDIT: if (q != null) { v.select(selT, q.scene); v.go(StudioView.TRACK); } return;
            case B_AGAIN: {
                if (q == null) return;
                int to = q.bar + q.bars;
                for (boolean moved = true; moved; ) { // the next gap that is large enough
                    moved = false;
                    for (Project.Block o : p.tracks[selT].song) if (o.bar < to + q.bars && o.bar + o.bars > to) { to = o.bar + o.bars; moved = true; }
                }
                if (to + q.bars > Project.MAX_BARS) { v.say("The timeline is full"); return; }
                v.s.snapshot();
                SongEdit.place(p.tracks[selT], new Project.Block(to, q.bars, q.scene, q.shift));
                selBar = to;
                if (x(to + q.bars) > laneR) { at.maxX = 1e6f; at.to((to + q.bars) * barW - (laneR - laneL) + 30, at.y); touchedAt = SystemClock.uptimeMillis(); }
                v.s.touched();
                return;
            }
            case B_SPLIT: {
                if (q == null) return;
                if (q.bars < 2) { v.say("One bar cannot be split"); return; }
                double tick = v.playing() && v.s.engine.song ? v.tick() : -1;
                int cut = tick >= 0 ? (int) Math.round(tick / Project.BAR) : v.s.engine.startBar;
                if (cut <= q.bar || cut >= q.bar + q.bars) cut = q.bar + q.bars / 2;
                v.s.snapshot();
                SongEdit.place(p.tracks[selT], new Project.Block(cut, q.bar + q.bars - cut, q.scene, q.shift + cut - q.bar));
                selBar = cut;
                v.s.touched();
                return;
            }
            case B_DELETE:
                if (q == null) return;
                v.s.snapshot();
                p.tracks[selT].put(q.bar, q.bars, -1);
                selBar = -1;
                v.s.touched();
                return;
            case C_CHOOSE: chooseCurve(); return;
            case C_ERASE: erase = !erase; return;
            case C_CLEAR: if (line() == null) return; v.s.snapshot(); dropLine(); v.s.touched(); return;
            case C_DONE: curves = false; return;
            default: return;
        }
        k.clips[s] = now;
        v.s.touched();
        hear(t, s);
    }

    private void mark(final Project.Mark m) {
        v.choose(m.name, new String[]{"Play from here", "Loop this section", "Rename", "Delete name"}, null, new String[]{"play", "loop", "edit", "trash"}, -1, new StudioView.Pick() {
            @Override public void picked(int i) {
                Project p = v.project();
                Engine e = v.s.engine;
                if (i == 0) { if (loops() && (m.bar < e.loopFrom || m.bar >= e.loopTo)) e.loopFrom = e.loopTo = 0; playSong(m.bar); }
                else if (i == 1) {
                    int end = p.songBars();
                    for (Project.Mark o : p.marks) if (o.bar > m.bar) end = Math.min(end, o.bar);
                    if (end <= m.bar) return;
                    e.loopFrom = e.loopTo = 0;
                    e.loopTo = end;
                    e.loopFrom = m.bar;
                    if (!v.playing()) e.startBar = m.bar;
                } else if (i == 2) name(m.bar);
                else { v.s.snapshot(); SongEdit.mark(p, m.bar, null); v.s.touched(); }
            }
        });
    }

    /** Asks for the name of the section that starts at a bar. */
    void name(final int bar) {
        String was = "";
        for (Project.Mark m : v.project().marks) if (m.bar == bar) was = m.name;
        v.host.ask("Name of the section", was, new StudioView.Answer() {
            @Override public void text(String s) { v.s.snapshot(); SongEdit.mark(v.project(), bar, s); v.s.touched(); }
        });
    }

    // ---- recording launches into the timeline ----

    private boolean taping;
    /** The song being written into. */
    private String tapeFile;
    private int tapeFrom, tapeTo, tapeStart, tapeLast;
    private final int[] tapeScene = new int[Project.MAX_TRACKS];
    private final Runnable tapeTick = new Runnable() { @Override public void run() { tape(); } };

    private float tapeBar(Ui u, float l, float t, float r) {
        float m = side ? 12 : 16;
        u.round(l + m, t, r - m, t + 40, 12, u.k.container);
        u.dot(l + m + 16, t + 20, 5, Look.fade(u.k.error, 0.4f + 0.6f * pulse()));
        int bar = tapeLast < 0 ? tapeFrom : tapeFrom + tapeLast - tapeStart + 1;
        u.text("Into the timeline: bar " + (bar + 1), l + m + 30, t + 20, Ui.SMALL, u.k.on, Ui.LEFT, r - l - m * 2 - 104);
        u.button(STOP_TAPE, 0, r - m - 64, t + 4, r - m - 4, t + 36, "Stop", null, Ui.TONAL, true);
        return t + 48;
    }

    private void startTape() {
        Engine e = v.s.engine;
        if (empty(v.project())) { v.say("Make some clips in Scenes first"); return; }
        v.s.snapshot();
        v.setSong(false);
        view = SCENES;
        taping = true;
        tapeFile = v.s.file;
        double now = v.playing() ? e.tickAt(e.framesRendered()) : -1;
        tapeStart = now < 0 ? 0 : (int) (now / Project.BAR) + 1;
        tapeFrom = tapeTo = e.startBar;
        tapeLast = -1;
        if (!v.playing()) v.setPlaying(true);
        v.say("Start scenes and clips: the timeline writes them down");
        v.postDelayed(tapeTick, 40);
    }

    private void tape() {
        if (!taping) return;
        Engine e = v.s.engine;
        if (!tapeFile.equals(v.s.file)) { taping = false; return; } // another song was opened
        if (!v.playing() || e.song) { stopTape(); return; }
        double now = e.tickAt(e.framesRendered()) / Project.BAR;
        int bar = (int) Math.floor(now);
        // Each bar is written when half of it has passed: clips change on the bar line, so by then it is clear what plays.
        if (now - bar >= 0.45 && now - bar < 0.97 && bar >= tapeStart && bar > tapeLast) {
            for (int q = tapeLast < 0 ? bar : tapeLast + 1; q <= bar; q++) {
                int at = tapeFrom + q - tapeStart;
                if (at >= Project.MAX_BARS) { stopTape(); return; }
                for (int t = 0; t < v.project().tracks.length; t++) write(t, at, q == bar ? e.sceneOf(t) : tapeScene[t], q == bar ? now : -1);
                tapeTo = at + 1;
            }
            tapeLast = bar;
            v.invalidate();
        }
        v.postDelayed(tapeTick, 40);
    }

    private void write(int t, int at, int scene, double now) {
        Project.Track k = v.project().tracks[t];
        Project.Clip c = scene < 0 ? null : k.clips[scene];
        Project.Block left = at > tapeFrom ? k.at(at - 1) : null;
        tapeScene[t] = scene;
        if (c == null) { k.put(at, 1, -1); return; }
        int loop = SongEdit.bars(c), shift = 0;
        double tick = now < 0 ? -1 : v.s.engine.clipTick(t, now * Project.BAR);
        if (tick >= 0) shift = Theory.mod((int) Math.round(tick / Project.SPEEDS[c.speed] / Project.BAR - (now - Math.floor(now))), loop);
        boolean on = left != null && left.scene == scene && (tick < 0 || Theory.mod(left.shift + left.bars, loop) == shift || c.steps / Project.SPEEDS[c.speed] % 16 != 0);
        if (on) SongEdit.place(k, new Project.Block(left.bar, left.bars + 1, scene, left.shift)); else SongEdit.place(k, new Project.Block(at, 1, scene, shift));
    }

    private void stopTape() {
        if (!taping) return;
        taping = false;
        v.removeCallbacks(tapeTick);
        int n = tapeTo - tapeFrom;
        if (!tapeFile.equals(v.s.file)) return;
        if (n > 0) v.s.touched();
        if (n == 0) v.say("Stopped before a bar was over");
        else v.say(n == 1 ? "1 bar is in the timeline" : n + " bars are in the timeline", "Show", new Runnable() { @Override public void run() { view = TIMELINE; brush = -2; at.to(tapeFrom * barW, at.y); v.invalidate(); } });
        v.invalidate();
    }
}
