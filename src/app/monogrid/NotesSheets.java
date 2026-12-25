package app.monogrid;

import android.os.SystemClock;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/** A sheet made of lines with sliders of its own. Sideways moves a slider, up and down scrolls the sheet. */
abstract class NotesForm extends Screen {
    static final int SLIDE = 900, STEP = 901;
    private final float[] value = new float[40], wide = new float[40];
    private float from, tall = 420, fromY;
    private int axis;

    NotesScreen notes() { return (NotesScreen) v.pages[StudioView.NOTES]; }

    /** Draws everything between l and r and returns the y below it. */
    abstract float form(Ui u, float l, float t, float r);

    /** A slider moved. v: 0 to 1. */
    void slid(int i, float x) {}

    /** Should moving this slider be undoable? */
    boolean changes(int i) { return true; }

    @Override float height(float width) { return tall; }

    @Override void shown() { v.u.scroll("sheet " + title()).to(0, 0); }

    @Override void draw(Ui u, float l, float t, float r, float b) { tall = form(u, l + 20, t, r - 20) - t + 12; }

    /** The scroll area this form sits in. */
    Ui.Scroll scroll() { return v.u.scroll("sheet " + title()); }

    /** Name, value, slider and a line that explains it. */
    float slider(Ui u, int i, String name, String text, float x, float rest, String about, float l, float t, float r) {
        value[i] = x;
        wide[i] = r - l;
        u.text(name, l, t + 10, Ui.NOTE, u.k.soft, Ui.LEFT, r - l - u.width(text, Ui.SMALL) - 8);
        u.text(text, r, t + 10, Ui.SMALL, u.k.on, Ui.RIGHT);
        u.track(l, t + 31, r, Math.max(0, Math.min(1, x)), rest, u.k.track(v.track), u.hot(SLIDE, i, 0));
        u.dragArea(SLIDE, i, 0, l - 4, t, r + 4, t + 44);
        t += 44;
        return about == null ? t + 6 : u.paragraph(about, l, t, r - l, Ui.NOTE, u.k.faint) + 14;
    }

    /** Title and explanation with a button at the right. */
    float action(Ui u, int id, int a, String name, String about, String label, String icon, int kind, float l, float t, float r) {
        float w = Math.max(84, u.width(label, Ui.SMALL) + (icon == null ? 28 : 50));
        u.text(name, l, t + 10, Ui.LABEL, u.k.on, Ui.LEFT, r - l - w - 12);
        float y = u.paragraph(about, l, t + 21, r - l - w - 14, Ui.NOTE, u.k.faint);
        float h = Math.max(y - t, 36);
        u.button(id, a, r - w, t + h / 2 - 16, r, t + h / 2 + 16, label, icon, kind, true);
        return t + h + 14;
    }

    /** Title and explanation with a switch at the right. */
    float flip(Ui u, int id, String name, String about, boolean on, float l, float t, float r) {
        u.text(name, l, t + 10, Ui.LABEL, u.k.on, Ui.LEFT, r - l - 60);
        float y = u.paragraph(about, l, t + 21, r - l - 62, Ui.NOTE, u.k.faint);
        u.toggle(id, 0, r, t + Math.max(y - t, 36) / 2, on);
        return Math.max(y, t + 36) + 14;
    }

    static float gap(Ui u, float l, float t, float r) { u.rule(l, t + 2, r, t + 2, u.k.highest, 1); return t + 16; }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (id != SLIDE) return;
        if (phase == DOWN) { axis = 0; from = value[a]; fromY = scroll().y; }
        else if (phase == MOVE) {
            if (axis == 0) {
                if (dx * dx + dy * dy < 36) return;
                axis = Math.abs(dy) > Math.abs(dx) && scroll().maxY > 0 ? 2 : 1;
                if (axis == 1 && changes(a)) v.s.snapshot();
                from -= dx / wide[a];
            }
            if (axis == 2) { scroll().to(0, fromY - dy); return; }
            slid(a, Math.max(0, Math.min(1, from + dx / wide[a])));
        }
    }

    static String percent(float x) { return Math.round(x * 100) + "%"; }
}

/** Everything about one note, or about several at once. */
final class NoteSheet extends NotesForm {
    private static final int T = Project.TICKS;
    private static final int[] LENGTHS = {6, 8, 12, 16, 24, 36, 48, 72, 96, 120, 144, 192, 240, 288, 384, 576, 768, 1152, 1536, 2304, 3072};
    private static final int LOUD = 0, LONG = 1, CHANCE = 2, REPEAT = 3, RAMP = 4, NUDGE = 5, BEND = 6;
    private static final int HEAR = 1, OF = 2, TURN = 3, GLIDE = 4, DELETE = 5;
    private List<Project.Note> notes;
    private final int[] base;
    private int[] vel;

    NoteSheet(List<Project.Note> l) {
        notes = l;
        base = new int[l.size()];
        for (int i = 0; i < base.length; i++) base[i] = Math.round(l.get(i).at / (float) T) * T;
        loudnessNow();
    }

    private void loudnessNow() { vel = new int[notes.size()]; for (int i = 0; i < vel.length; i++) vel[i] = notes.get(i).vel; }

    @Override String title() { return notes.size() == 1 ? v != null && v.track().drums() ? "This hit" : "This note" : notes.size() + " notes"; }

    private boolean gone() {
        Project.Clip c = v.clip();
        if (c == null) return true;
        List<Project.Note> all = java.util.Arrays.asList(c.notes);
        for (Project.Note n : notes) if (!all.contains(n)) return true;
        return false;
    }

    @Override float form(Ui u, float l, float t, float r) {
        if (gone()) { // undone meanwhile
            final Screen me = this;
            v.post(new Runnable() { @Override public void run() { if (v.topSheet() == me) v.closeSheet(); } });
            return t + 420;
        }
        Project.Track k = v.track();
        boolean drums = k.drums();
        Project.Note n = notes.get(0);
        int[] where = {n.at / T / 16 + 1, n.at / T % 16 + 1};
        u.text((drums ? NotesScreen.sound(NotesScreen.soundOf(k, n.key)) : NotesScreen.key(n.key)) + ", bar " + where[0] + ", step " + where[1] + (notes.size() > 1 ? " and more" : ""),
                l, t + 14, Ui.BODY, u.k.soft, Ui.LEFT, r - l - 180);
        u.button(HEAR, 0, r - 84, t - 2, r, t + 30, "Hear it", "play", Ui.TONAL, true);
        u.button(DELETE, 0, r - 172, t - 2, r - 90, t + 30, "Delete", null, Ui.PLAIN, true);
        t += 44;
        t = slider(u, LOUD, "Loudness", "" + n.vel, n.vel / 100f, 0, null, l, t, r);
        int at = 0;
        for (int i = 0; i < LENGTHS.length; i++) if (LENGTHS[i] <= n.len) at = i;
        t = slider(u, LONG, "Length", NotesScreen.steps(n.len), at / (LENGTHS.length - 1f), 0, drums ? "Only matters for repeats: they share this time." : null, l, t, r);
        t = slider(u, CHANCE, "Chance", n.chance + "%", n.chance / 100f, 0, n.chance == 100 ? "Plays every time." : "Left to luck: plays about " + n.chance + " times out of 100.", l, t, r);
        t = slider(u, REPEAT, "Repeats", n.roll == 1 ? "None" : n.roll + " times", (n.roll - 1) / 15f, 0, n.roll > 1 ? null : "Strikes several times within its length, for rolls.", l, t, r);
        if (n.roll > 1) t = slider(u, RAMP, "Roll shape", n.ramp > 0 ? "Builds up " + n.ramp : n.ramp < 0 ? "Fades out " + -n.ramp : "Even", n.ramp / 200f + 0.5f, 0.5f, "Right gets louder, left gets quieter.", l, t, r);
        u.text("Plays every", l, t + 10, Ui.NOTE, u.k.soft, Ui.LEFT);
        u.text(n.of == 1 ? "Every round" : "Round " + n.turn + " of " + n.of, r, t + 10, Ui.SMALL, u.k.on, Ui.RIGHT);
        t += 24;
        u.segments(OF, l, t, r, new String[]{"1", "2", "3", "4", "5", "6", "7", "8"}, n.of - 1);
        t += 42;
        if (n.of > 1) {
            String[] turns = new String[n.of];
            for (int i = 0; i < n.of; i++) turns[i] = n.of < 5 ? "Round " + (i + 1) : "" + (i + 1);
            u.text("On which of them", l, t + 10, Ui.NOTE, u.k.soft, Ui.LEFT);
            t += 24;
            u.segments(TURN, l, t, r, turns, n.turn - 1);
            t += 42;
        }
        t = u.paragraph("Counts how often the clip has gone round, so a short loop can change over time.", l, t, r - l, Ui.NOTE, u.k.faint) + 14;
        int off = off(0);
        t = slider(u, NUDGE, "Timing", off == 0 ? "On the grid" : off < 0 ? -off + " early" : off + " late", off / 24f + 0.5f, 0.5f,
                "A little early pushes, a little late feels lazy. 24 make one step.", l, t, r);
        if (drums) t = slider(u, BEND, "Pitch", n.bend == 0 ? "As it is" : (n.bend > 0 ? "+" : "") + n.bend + " semitones", n.bend / 48f + 0.5f, 0.5f, "Tunes only this hit.", l, t, r);
        else t = flip(u, GLIDE, "Slide", "Glides here from the note before it. Let that note reach this one.", n.bend == 1, l, t + 2, r);
        return t;
    }

    private int off(int i) {
        int total = v.clip().steps * T, d = Theory.mod(notes.get(i).at - base[i], total);
        return d > total / 2 ? d - total : d;
    }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (gone()) return;
        if (phase == DOWN) loudnessNow();
        super.drag(phase, id, a, b, x, y, dx, dy, finger);
    }

    private static final int F_OF = 20, F_TURN = 21, F_GLIDE = 22;

    /** Gives every note a changed copy. */
    private void all(int what, float x) {
        NotesScreen s = notes();
        int total = v.clip().steps * T;
        List<Project.Note> now = new ArrayList<>();
        for (int i = 0; i < notes.size(); i++) {
            Project.Note was = notes.get(i), n = was.copy();
            switch (what) {
                case LOUD: n.vel = Project.range(vel[i] + Math.round(x * 100) - vel[0], 1, 100); break;
                case LONG: n.len = Math.min(LENGTHS[Math.round(x * (LENGTHS.length - 1))], Math.max(6, total - n.at)); break;
                case CHANCE: n.chance = Math.max(5, Math.round(x * 20) * 5); break;
                case REPEAT: n.roll = 1 + Math.round(x * 15); break;
                case RAMP: n.ramp = Math.abs(x - 0.5f) < 0.03f ? 0 : Math.round(x * 200 - 100); break;
                case NUDGE: n.at = Theory.mod(base[i] + Math.round(x * 24) - 12, total); break;
                case BEND: n.bend = Math.round(x * 48) - 24; break;
                case F_OF: n.of = (int) x; n.turn = Math.min(n.turn, n.of); break;
                case F_TURN: n.turn = (int) x; break;
                default: n.bend = (int) x;
            }
            s.swap(was, n);
            now.add(n);
        }
        notes = now;
        v.s.touched();
    }

    @Override void slid(int i, float x) {
        Project.Note was = notes.get(0);
        all(i, x);
        Project.Note n = notes.get(0);
        if (i == BEND && n.bend != was.bend || i == REPEAT && n.roll != was.roll) hear();
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (gone()) return;
        if (id == HEAR) { hear(); return; }
        if (id == SLIDE) return;
        v.s.snapshot();
        if (id == OF) all(F_OF, a + 1);
        else if (id == TURN) all(F_TURN, a + 1);
        else if (id == GLIDE) all(F_GLIDE, 1 - notes.get(0).bend);
        else if (id == DELETE) {
            for (Project.Note n : notes) { v.clip().remove(n); notes().sel.remove(n); }
            v.s.touched();
            v.closeSheet();
            v.sayUndo(notes.size() == 1 ? "Note deleted" : notes.size() + " notes deleted");
        }
    }

    private int run;

    /** Plays the first note with its repeats, and a chord when several start together. */
    private void hear() {
        final int mine = ++run, track = v.track;
        final Project.Note n = notes.get(0);
        double ms = 60000.0 / v.project().bpm / 4 / T / Project.SPEEDS[v.clip().speed] * n.len / n.roll;
        for (final Project.Note m : notes) if (m.at == n.at && m != n) v.preview(track, m.key, m.vel / 100f);
        for (int i = 0; i < n.roll; i++) {
            final float k = n.ramp / 100f, f = n.roll < 2 ? 0 : i / (n.roll - 1f), q = n.vel / 100f * (k > 0 ? 1 - k * (1 - f) : 1 + k * f);
            Runnable go = new Runnable() { @Override public void run() { if (mine == run) v.preview(track, n.key, Math.max(0.02f, q)); } };
            if (i == 0) go.run(); else v.postDelayed(go, Math.round(ms * i));
        }
    }
}

/** One drum sound: which one, how it sounds, and spreading its hits. */
final class NotesPadSheet extends NotesForm {
    private static final int CHANGE = 1, HEAR = 2, MUTE = 3, CLEAR = 4, HITS = 0, OVER = 1, SHIFT = 2;
    private static final int[] SLOTS = {Params.P_LEVEL, Params.P_TUNE, Params.P_DECAY, Params.P_PAN, Params.P_FILTER, Params.P_DRIVE, Params.P_SEND};
    /** Levels of silenced pads, to bring them back. */
    private static final java.util.Map<String, Float> SILENT = new java.util.HashMap<>();
    private final int pad;
    private int hits, over = 16, shift;
    private boolean spread;

    NotesPadSheet(int pad) { this.pad = pad; }

    @Override String title() { return "Drum sound"; }

    @Override void shown() {
        super.shown();
        Project.Clip c = v.clip();
        if (c == null) return;
        over = Math.min(16, c.steps);
        for (Project.Note n : c.notes) if (n.key == pad && n.at < over * Project.TICKS) hits++;
        hits = Math.min(hits, over);
    }

    @Override float form(Ui u, float l, float t, float r) {
        Project.Track k = v.track();
        if (!k.drums()) return t + 300;
        int s = NotesScreen.soundOf(k, pad);
        float level = k.p[Params.pad(pad, Params.P_LEVEL)];
        boolean off = level <= 0.001f;
        float mid = r - 96;
        u.round(l, t, mid, t + 48, 12, u.hot(CHANGE, 0, 0) ? u.k.highest : u.k.high);
        u.icon(Drums.PICTURES[s], l + 24, t + 24, 22, u.k.track(v.track));
        u.text("Sound", l + 46, t + 15, Ui.TINY, u.k.faint, Ui.LEFT);
        u.text(Drums.NAMES[s], l + 46, t + 33, Ui.LABEL, u.k.on, Ui.LEFT, mid - l - 72);
        u.icon("down", mid - 16, t + 24, 16, u.k.soft);
        u.hit(CHANGE, 0, 0, l, t, mid, t + 48);
        u.iconButton(HEAR, 0, r - 66, t + 24, "play", false, true);
        u.iconButton(MUTE, 0, r - 20, t + 24, "mute", off, true);
        t += 60;
        boolean two = r - l >= 300;
        float w = two ? (r - l - 20) / 2 : r - l;
        for (int i = 0; i < SLOTS.length; i++) {
            float x = two && i % 2 == 1 ? l + w + 20 : l;
            v.slider(v.track, Params.pad(pad, SLOTS[i]), x, t, x + w);
            if (!two || i % 2 == 1 || i == SLOTS.length - 1) t += 48;
        }
        Project.Clip c = v.clip();
        if (c == null) return t;
        t = gap(u, l, t, r);
        u.text("Spread evenly", l, t + 10, Ui.LABEL, u.k.on, Ui.LEFT);
        t = u.paragraph("Places hits as far apart as they go. 3 of 8, 5 of 8 and 7 of 16 are classics from all over the world.", l, t + 21, r - l, Ui.NOTE, u.k.faint) + 10;
        // The row as it is now, one round of it.
        boolean[] on = new boolean[over];
        for (Project.Note n : c.notes) if (n.key == pad && n.at / Project.TICKS < over) on[n.at / Project.TICKS] = true;
        float q = (r - l + 2) / over;
        for (int i = 0; i < over; i++) u.round(l + i * q, t, l + (i + 1) * q - 2, t + 14, 4, on[i] ? u.k.track(v.track) : u.k.highest);
        t += 24;
        t = slider(u, HITS, "Hits", "" + hits, hits / (float) over, 0, null, l, t, r);
        t = slider(u, OVER, "In how many steps", "" + over, (over - 2) / 30f, 0, null, l, t, r);
        t = slider(u, SHIFT, "Start later by", NotesScreen.length(shift), over < 2 ? 0 : shift / (over - 1f), 0, null, l, t, r);
        u.button(CLEAR, 0, l, t, l + 124, t + 36, "Clear this row", null, Ui.OUTLINED, true);
        return t + 44;
    }

    @Override void slid(int i, float x) {
        int h = hits, o = over, s = shift;
        if (i == HITS) hits = Math.round(x * over);
        else if (i == OVER) { over = 2 + Math.round(x * 30); hits = Math.min(hits, over); shift = Math.min(shift, over - 1); }
        else shift = Math.round(x * (over - 1));
        if (h == hits && o == over && s == shift || v.clip() == null) return;
        notes().put(Maker.euclid(v.clip(), pad, hits, over, shift));
        v.s.touched();
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        final int level = Params.pad(pad, Params.P_LEVEL);
        if (id == CHANGE) v.open(new NotesSoundSheet(pad));
        else if (id == HEAR) v.preview(v.track, pad, 0.8f);
        else if (id == MUTE) {
            String key = v.s.file + v.track + "/" + pad;
            float now = v.track().p[level];
            v.s.snapshot();
            if (now > 0.001f) { SILENT.put(key, now); v.setParam(v.track, level, 0); }
            else v.setParam(v.track, level, SILENT.containsKey(key) ? SILENT.get(key) : Params.START[level]);
        } else if (id == CLEAR && v.clip() != null) {
            v.s.snapshot();
            List<Project.Note> l = new ArrayList<>();
            for (Project.Note n : v.clip().notes) if (n.key != pad) l.add(n);
            v.clip().set(l);
            hits = 0;
            v.s.touched();
            v.sayUndo("Row cleared");
        }
    }
}

/** Every drum sound there is, kit by kit. A tap plays it and puts it on the pad. */
final class NotesSoundSheet extends Screen {
    private final int pad;
    private boolean saved;
    private final float[] top = new float[Drums.KITS.length + 1];

    NotesSoundSheet(int pad) { this.pad = pad; }

    @Override String title() { return "Choose a sound"; }

    @Override boolean scrolls() { return true; }

    @Override float height(float width) { return 1200; }

    private int columns(float w) { return w > 480 ? 4 : 2; }

    @Override void shown() {
        Ui.Scroll s = v.u.scroll("drum sounds");
        s.maxY = 1e6f;
        s.to(0, Math.min(Drums.KITS.length, NotesScreen.soundOf(v.track(), pad) / 8) * (30 + 4 * 46));
        float x = 0;
        for (int k = 0; k < NotesScreen.soundOf(v.track(), pad) / 8 - 1 && k < Drums.KITS.length; k++) x += v.u.chipWidth(Drums.KITS[k], null) + 8;
        s = v.u.scroll("drum kits");
        s.maxX = 1e6f;
        s.to(x, 0);
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        int n = columns(r - l), now = v.track().drums() ? NotesScreen.soundOf(v.track(), pad) : -1, kits = Drums.KITS.length;
        // Jump to a kit.
        float all = 32;
        for (int k = 0; k <= kits; k++) all += u.chipWidth(k < kits ? Drums.KITS[k] : "More", null) + 8;
        Ui.Scroll h = u.scroll("drum kits", l, t, r, t + 40, all, 40, -1), s = u.scroll("drum sounds");
        float x = l + 16 - h.x;
        for (int k = 0; k <= kits; k++) x = u.chip(2, k, x, t + 2, k < kits ? Drums.KITS[k] : "More", null, s.y >= top[k] - 2 && (k == kits || s.y < top[k + 1] - 2));
        u.endScroll();
        t += 46;
        float tall = 12;
        for (int k = 0; k <= kits; k++) { top[k] = tall - 12; tall += 30 + ((count(k) + n - 1) / n) * 46; }
        u.scroll("drum sounds", l, t, r, b, r - l, tall, -1);
        float w = (r - l - 32 - (n - 1) * 6) / n;
        for (int k = 0; k <= kits; k++) {
            float y = t + top[k] + 6 - s.y;
            if (y > b || y + 30 + 8 * 46 < t) continue;
            u.text(k < kits ? Drums.KITS[k] : "More sounds", l + 16, y + 10, Ui.SMALL, u.k.faint, Ui.LEFT);
            y += 24;
            for (int i = 0; i < count(k); i++) {
                int id = k * 8 + i;
                float a = l + 16 + i % n * (w + 6), q = y + i / n * 46;
                boolean on = id == now;
                u.round(a, q, a + w, q + 42, 10, on ? u.k.second : u.hot(1, id, 0) ? u.k.highest : u.k.container);
                u.icon(Drums.PICTURES[id], a + 20, q + 21, 19, on ? u.k.onSecond : u.k.soft);
                u.text(NotesScreen.sound(id), a + 38, q + 21, Ui.BODY, on ? u.k.onSecond : u.k.on, Ui.LEFT, w - 44);
                u.hit(1, id, 0, a, q, a + w, q + 42);
            }
        }
        u.endScroll();
    }

    private static int count(int kit) { return kit < Drums.KITS.length ? 8 : Drums.NAMES.length - Drums.KITS.length * 8; }

    @Override void tap(int id, final int a, int b, float x, float y) {
        if (id == 2) { v.u.scroll("drum sounds").to(0, top[a]); return; }
        if (!saved) { v.s.snapshot(); saved = true; }
        final int track = v.track;
        v.setParam(track, Params.pad(pad, Params.P_SOUND), a);
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                Drums.need(a);
                v.post(new Runnable() { @Override public void run() { if (v.track == track && NotesScreen.soundOf(v.track(), pad) == a) v.preview(track, pad, 0.8f); } });
            }
        });
    }
}

/** Which control the lane under the notes shows. */
final class NotesLaneSheet extends Screen {
    private static final String[] GROUPS = {"Sound", "Filter", "Effects", "Mixer"}, DRUM_GROUPS = {"Drums", "Effects", "Mixer"};
    private int group = -1;
    private final List<Integer> list = new ArrayList<>();

    @Override String title() { return "What to draw"; }

    @Override boolean scrolls() { return true; }

    @Override float height(float width) { return 520; }

    private NotesScreen notes() { return (NotesScreen) v.pages[StudioView.NOTES]; }

    @Override void shown() { group = Math.max(0, of(notes().lane)); fill(); }

    /** Group of a control on this track. */
    private int of(int p) {
        boolean drums = v.track().drums();
        if (p < 0) return -1;
        if (p >= Params.PAD) return 0;
        if (p >= Params.PATCH_END) return drums ? 2 : 3;
        if (p >= Params.FX) return drums ? 1 : 2;
        return !drums && p >= Params.FILTER && p < Params.ENV ? 1 : 0;
    }

    private void fill() {
        list.clear();
        Project.Track k = v.track();
        for (int m = Params.MACRO; m < Params.MACRO + Params.MACROS; m++) if (of(m) == group) list.add(m); // the easy ones first
        for (int p = 0; p < Params.COUNT; p++) if (of(p) == group && NotesScreen.canMove(k, p) && (p < Params.MACRO || p >= Params.MACRO + Params.MACROS)) list.add(p);
        v.u.scroll("lanes").to(0, 0);
    }

    /** Is the part of the sound this belongs to switched on? */
    private static boolean live(Project.Track k, int p) {
        if (p < Params.OSCS * Params.OSC_SIZE) return k.p[p / Params.OSC_SIZE * Params.OSC_SIZE] > 0.5f;
        if (p >= Params.FILTER && p < Params.FILTER + 2 * Params.FILTER_SIZE) return k.p[Params.FILTER + (p - Params.FILTER) / Params.FILTER_SIZE * Params.FILTER_SIZE] > 0.5f;
        if (p >= Params.FX && p < Params.PATCH_END) return k.p[Params.FX + (p - Params.FX) / Params.FX_SIZE * Params.FX_SIZE] > 0.5f;
        return true;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        Project.Track k = v.track();
        Project.Clip c = v.clip();
        // Pinned: loudness and whatever moves already.
        List<Integer> top = new ArrayList<>();
        top.add(NotesScreen.LOUDNESS);
        if (c != null) for (Project.Lane x : c.lanes) if (NotesScreen.canMove(k, x.param)) top.add(x.param);
        float all = 32;
        for (int p : top) all += u.chipWidth(NotesScreen.control(k, p), p < 0 ? null : "wave") + 8;
        Ui.Scroll h = u.scroll("lane chips", l, t, r, t + 40, all, 40, -1);
        float x = l + 20 - h.x;
        for (int p : top) x = u.chip(1, p, x, t + 2, NotesScreen.control(k, p), p < 0 ? null : "wave", p == notes().lane);
        u.endScroll();
        t += 46;
        u.segments(2, l + 20, t, r - 20, k.drums() ? DRUM_GROUPS : GROUPS, group);
        t += 44;
        Ui.Scroll s = u.scroll("lanes", l, t, r, b, r - l, list.size() * 44 + 12, -1);
        for (int i = 0; i < list.size(); i++) {
            float y = t + i * 44 - s.y;
            if (y < t - 44 || y > b) continue;
            int p = list.get(i);
            boolean on = p == notes().lane, moves = c != null && c.lane(p) != null, live = live(k, p);
            if (on || u.hot(1, p, 0)) u.round(l + 8, y + 1, r - 8, y + 43, 12, on ? u.k.second : u.k.high);
            String end = moves ? "Moving" : live ? Params.text(p, k.p[p], k.p) : "Switched off";
            u.text(end, r - 24, y + 22, Ui.NOTE, moves ? u.k.track(v.track) : u.k.faint, Ui.RIGHT);
            u.text(NotesScreen.control(k, p), l + 24, y + 22, Ui.BODY, on ? u.k.onSecond : live ? u.k.on : u.k.faint, Ui.LEFT, r - l - 60 - u.width(end, Ui.NOTE));
            u.hit(1, p, 0, l, y, r, y + 44);
        }
        u.endScroll();
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == 2) { group = a; fill(); return; }
        v.closeSheet();
        notes().showLane(a);
    }
}

/** Changes the whole clip: ideas, length, timing. */
final class NotesToolsSheet extends NotesForm {
    private static final String[] TABS = {"Ideas", "Length", "Notes"};
    private static final int TAB = 1, NEW = 2, VARY = 3, FILL = 4, ACID = 5, MANGLE = 6, HALVE = 7, DOUBLE = 8, ONE = 9, SPEED = 10, REVERSE = 11, LATER = 12,
            SNAP = 13, TIDY = 14, HUMAN = 15, OCTAVE = 16, FOLLOW = 17, CLEAR = 18;
    private static final int ENERGY = 0, BUSY = 1, ADVENTURE = 2, V_AMOUNT = 3, A_DENSITY = 4, A_SLIDES = 5, A_ACCENTS = 6, A_OCTAVES = 7, A_STEPS = 8, M_AMOUNT = 9,
            STEPS = 10, H_AMOUNT = 11, Q_AMOUNT = 12;
    private static final int[] ACID_STEPS = {8, 12, 16, 24, 32, 48, 64};
    private int tab;
    private final float[] tall = {700, 420, 460};

    NotesToolsSheet(int tab) { this.tab = tab; }

    @Override String title() { return "Tools"; }

    @Override boolean scrolls() { return true; }

    @Override float height(float width) { return 480; }

    @Override Ui.Scroll scroll() { return v.u.scroll("tools " + tab); }

    @Override void shown() { scroll().to(0, 0); }

    @Override boolean changes(int i) { return i == STEPS; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        final Project.Clip c = v.clip();
        if (c == null) {
            final Screen me = this;
            v.post(new Runnable() { @Override public void run() { if (v.topSheet() == me) v.closeSheet(); } });
            return;
        }
        float room = b - t;
        if (r - l > 460 && room < 300) { // little height: tabs and picture side by side
            u.segments(TAB, l + 20, t, l + 20 + (r - l - 40) * 0.5f, TABS, tab);
            picture(u, c, l + 28 + (r - l - 40) * 0.5f, t, r - 20, t + 36);
            t += 46;
        } else {
            u.segments(TAB, l + 20, t, r - 20, TABS, tab);
            t += 44;
            if (room > 260) { picture(u, c, l + 20, t, r - 20, t + 44); t += 54; }
        }
        Ui.Scroll s = u.scroll("tools " + tab, l, t, r, b, r - l, tall[tab], -1);
        tall[tab] = form(u, l + 20, t + 4 - s.y, r - 20) - (t - s.y) + 16;
        u.endScroll();
    }

    /** The clip in small, so changes are seen while the sheet covers the editor. */
    private void picture(Ui u, Project.Clip c, float l, float t, float r, float b) {
        u.round(l, t, r, b, 8, u.k.container);
        boolean drums = v.track().drums();
        int lo = 127, hi = 0, total = c.steps * Project.TICKS;
        for (Project.Note n : c.notes) if (n.at < total) { lo = Math.min(lo, n.key); hi = Math.max(hi, n.key); }
        float w = r - l - 12, step = drums ? (b - t - 8) / 8 : Math.min(5, (b - t - 8) / (hi - lo + 1f)), mid = (t + b) / 2;
        for (int s = 16; s < c.steps; s += 16) u.rule(l + 6 + w * s / c.steps, t + 3, l + 6 + w * s / c.steps, b - 3, u.k.highest, 1);
        u.fill.setColor(u.k.track(v.track));
        for (Project.Note n : c.notes) {
            if (n.at >= total) continue;
            float x = l + 6 + w * n.at / total, y = drums ? t + 4 + n.key * step : mid - (n.key - (hi + lo) / 2f + 0.5f) * step;
            float z = Math.min(r - 6, x + Math.max(1.5f, w * (drums ? Project.TICKS : n.len) / total - 0.8f));
            u.c.drawRect(x, y + 0.3f, z, y + Math.max(1.4f, step - 0.5f), u.fill);
        }
        double at = v.playing() && v.s.engine.sceneOf(v.track) == v.scene ? v.s.engine.clipTick(v.track, v.tick()) : -1;
        if (at >= 0) { float x = l + 6 + w * (float) at / total; u.rule(x, t + 3, x, b - 3, u.k.on, 1.4f); }
    }

    @Override float form(Ui u, float l, float t, float r) {
        NotesScreen n = notes();
        Project.Clip c = v.clip();
        boolean drums = v.track().drums();
        if (tab == 0) {
            t = action(u, NEW, 0, "New idea", "Writes a fresh clip for this track that fits the chords and the style.", "New", "dice", Ui.TONAL, l, t, r);
            t = three(u, l, t - 4, r, new int[]{ENERGY, BUSY, ADVENTURE}, new String[]{"Energy", "Busyness", "Adventure"}, new float[]{n.feel.energy, n.feel.density, n.feel.adventure});
            t = gap(u, l, t, r);
            t = action(u, VARY, 0, "Vary", "Changes a few notes. The idea stays.", "Vary", "magic", Ui.TONAL, l, t, r);
            t = slider(u, V_AMOUNT, "How much", percent(n.vary), n.vary, 0, null, l, t - 4, r);
            t = gap(u, l, t, r);
            t = action(u, FILL, 0, "Fill", drums ? "A little break at the end that leads back to the start." : "A run at the end that leads back to the start.", "Add a fill", null, Ui.TONAL, l, t, r);
            t = gap(u, l, t, r);
            if (!drums) {
                t = action(u, ACID, 0, "Acid line", "Writes a rolling bass line with slides and accents. Best with an acid sound.", "Write", null, Ui.TONAL, l, t, r);
                t = three(u, l, t - 4, r, new int[]{A_DENSITY, A_SLIDES, A_ACCENTS}, new String[]{"Density", "Slides", "Accents"}, new float[]{n.density, n.slides, n.accents});
                int at = 2;
                for (int i = 0; i < ACID_STEPS.length; i++) if (ACID_STEPS[i] == n.acidSteps) at = i;
                float w = (r - l - 16) / 2;
                slider(u, A_OCTAVES, "Octave jumps", percent(n.octaves), n.octaves, 0, null, l, t, l + w);
                t = slider(u, A_STEPS, "Length", NotesScreen.length(n.acidSteps), at / (ACID_STEPS.length - 1f), 0, null, r - w, t, r);
                t = gap(u, l, t, r);
            }
            t = action(u, MANGLE, 0, "Mangle", "Chops, ratchets and drills.", "Mangle", "bolt", Ui.TONAL, l, t, r);
            return slider(u, M_AMOUNT, "How much", percent(n.mangle), n.mangle, 0, null, l, t - 4, r);
        }
        if (tab == 1) {
            u.text("Length", l, t + 10, Ui.LABEL, u.k.on, Ui.LEFT);
            t = u.paragraph("Longer repeats what is there. Odd lengths drift against the other tracks.", l, t + 21, r - l, Ui.NOTE, u.k.faint) + 10;
            u.button(HALVE, 0, l, t, l + 72, t + 36, "Halve", null, Ui.OUTLINED, c.steps > 1);
            u.button(DOUBLE, 0, r - 72, t, r, t + 36, "Double", null, Ui.OUTLINED, c.steps * 2 <= Project.MAX_STEPS);
            float cx = (l + r) / 2;
            u.iconButton(ONE, -1, cx - 58, t + 18, "minus", false, c.steps > 1);
            u.iconButton(ONE, 1, cx + 58, t + 18, "plus", false, c.steps < Project.MAX_STEPS);
            u.text("" + c.steps, cx, t + 12, Ui.HEAD, u.k.on, Ui.CENTRE);
            u.text(c.steps == 1 ? "step" : "steps", cx, t + 28, Ui.TINY, u.k.faint, Ui.CENTRE);
            t = slider(u, STEPS, "Steps", c.steps % 16 == 0 ? c.steps / 16 + (c.steps == 16 ? " bar" : " bars") : NotesScreen.length(c.steps), (c.steps - 1) / 127f, 0, null, l, t + 46, r);
            t = gap(u, l, t, r);
            t = action(u, SPEED, 0, "Speed", "How fast this clip runs against the song.", Project.SPEED_NAMES[c.speed], "down", Ui.OUTLINED, l, t, r);
            t = gap(u, l, t, r);
            u.text("Turn around", l, t + 10, Ui.LABEL, u.k.on, Ui.LEFT);
            t = u.paragraph("Moves everything one step, with the end coming in at the start, or plays it backwards.", l, t + 21, r - l, Ui.NOTE, u.k.faint) + 10;
            float w = (r - l - 16) / 3;
            u.button(LATER, -1, l, t, l + w, t + 36, "Earlier", "left", Ui.OUTLINED, true);
            u.button(LATER, 1, l + w + 8, t, l + 2 * w + 8, t + 36, "Later", "right", Ui.OUTLINED, true);
            u.button(REVERSE, 0, r - w, t, r, t + 36, "Reverse", null, Ui.OUTLINED, true);
            return t + 44;
        }
        u.text("Snap", l, t + 10, Ui.LABEL, u.k.on, Ui.LEFT);
        t = u.paragraph("Where new and moved notes land.", l, t + 21, r - l, Ui.NOTE, u.k.faint) + 8;
        int at = 0;
        for (int i = 0; i < NotesScreen.SNAPS.length; i++) if (NotesScreen.SNAPS[i] == n.snap) at = i;
        u.segments(SNAP, l, t, r, NotesScreen.SNAP_NAMES, at);
        t = gap(u, l, t + 46, r);
        t = action(u, TIDY, 0, "Tighten", "Pulls every note towards the grid.", "Tighten", "grid", Ui.TONAL, l, t, r);
        t = slider(u, Q_AMOUNT, "How much", percent(n.tighten), n.tighten, 0, null, l, t - 4, r);
        t = gap(u, l, t, r);
        t = action(u, HUMAN, 0, "Humanise", "Small differences in timing and loudness, like hands make them.", "Loosen", null, Ui.TONAL, l, t, r);
        t = slider(u, H_AMOUNT, "How much", percent(n.human), n.human, 0, null, l, t - 4, r);
        t = gap(u, l, t, r);
        if (!drums) {
            u.text("Octave", l, t + 18, Ui.LABEL, u.k.on, Ui.LEFT);
            u.button(OCTAVE, -1, r - 172, t, r - 90, t + 36, "Down", "down", Ui.OUTLINED, true);
            u.button(OCTAVE, 1, r - 82, t, r, t + 36, "Up", "up", Ui.OUTLINED, true);
            t = gap(u, l, t + 48, r);
            t = flip(u, FOLLOW, "Follow the chords", "When the chords of the scene change, these notes change with them.", c.follow, l, t, r);
            t = gap(u, l, t, r);
        }
        return action(u, CLEAR, 0, "Clear", "Removes all notes and movements.", "Clear", "trash", Ui.OUTLINED, l, t, r);
    }

    /** Three short sliders next to each other. */
    private float three(Ui u, float l, float t, float r, int[] ids, String[] names, float[] x) {
        float w = (r - l - 32) / 3, y = t;
        for (int i = 0; i < 3; i++) y = slider(u, ids[i], names[i], "" + Math.round(x[i] * 100), x[i], 0, null, l + i * (w + 16), t, l + i * (w + 16) + w);
        return y;
    }

    @Override void slid(int i, float x) {
        NotesScreen n = notes();
        Project.Clip c = v.clip();
        switch (i) {
            case ENERGY: n.feel.energy = x; break;
            case BUSY: n.feel.density = x; break;
            case ADVENTURE: n.feel.adventure = x; break;
            case V_AMOUNT: n.vary = Math.max(0.05f, x); break;
            case A_DENSITY: n.density = x; break;
            case A_SLIDES: n.slides = x; break;
            case A_ACCENTS: n.accents = x; break;
            case A_OCTAVES: n.octaves = x; break;
            case A_STEPS: n.acidSteps = ACID_STEPS[Math.round(x * (ACID_STEPS.length - 1))]; break;
            case M_AMOUNT: n.mangle = Math.max(0.05f, x); break;
            case H_AMOUNT: n.human = x; break;
            case Q_AMOUNT: n.tighten = x; break;
            case STEPS: {
                if (c == null) return;
                if (before == null) before = c.copy();
                int to = 1 + Math.round(x * 127);
                if (to == c.steps) return;
                Project.Clip k = before.copy(); // always from the start of the gesture, so going back and forth loses nothing
                k.resize(to);
                n.put(k);
                v.s.touched();
                break;
            }
            default:
        }
    }

    private Project.Clip before;

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (phase != MOVE) before = null;
        super.drag(phase, id, a, b, x, y, dx, dy, finger);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        final NotesScreen n = notes();
        final Project p = v.project();
        final Project.Clip c = v.clip();
        if (id == TAB) { tab = a; scroll().to(0, 0); return; }
        if (id == SNAP) { n.snap = NotesScreen.SNAPS[a]; return; }
        if (c == null || id == SLIDE) return;
        if (id == SPEED) {
            String[] more = {"Four times as long", "Twice as long", "One step is a sixteenth", "Three where others have two, slower", "Three against two", "Twice as fast", "Four times as fast"};
            v.choose("Speed", Project.SPEED_NAMES, more, null, c.speed, new StudioView.Pick() {
                @Override public void picked(int i) { if (v.clip() == null) return; v.s.snapshot(); v.clip().speed = i; v.s.touched(); }
            });
            return;
        }
        Random q = v.random;
        v.s.snapshot();
        switch (id) {
            case NEW: { Project.Clip k = Maker.make(q, p, v.track, v.scene, p.style, n.feel); n.put(k); v.sayUndo("New clip made"); break; }
            case VARY: n.put(Maker.vary(q, p, v.track, v.scene, n.vary)); v.sayUndo("Clip varied"); break;
            case FILL: n.put(Maker.fill(q, p, v.track, v.scene)); v.sayUndo("Fill added"); break;
            case ACID: n.put(Maker.acid(q, p, v.scene, n.density, n.slides, n.accents, n.octaves, n.acidSteps)); v.sayUndo("Acid line written"); break;
            case MANGLE: n.put(Maker.mangle(q, c, n.mangle)); v.sayUndo("Clip mangled"); break;
            case HALVE: resize(c, c.steps / 2); break;
            case DOUBLE: resize(c, c.steps * 2); break;
            case ONE: resize(c, c.steps + a); break;
            case REVERSE: turn(c, true, 0); v.sayUndo("Clip reversed"); break;
            case LATER: turn(c, false, a); break;
            case TIDY: tighten(c, n.tighten, n.grid()); v.sayUndo("Timing tightened"); break;
            case HUMAN: loosen(c, n.human, q); v.sayUndo("Timing loosened"); break;
            case OCTAVE: octave(c, a); break;
            case FOLLOW: c.follow = !c.follow; break;
            case CLEAR: { Project.Clip k = new Project.Clip(c.steps); k.speed = c.speed; k.follow = c.follow; n.put(k); v.sayUndo("Clip cleared"); break; }
            default:
        }
        v.s.touched();
    }

    private void resize(Project.Clip c, int to) { Project.Clip k = c.copy(); k.resize(to); notes().put(k); }

    /** Backwards, or everything later by some steps, around the end. */
    private void turn(Project.Clip c, boolean back, int by) {
        boolean drums = v.track().drums();
        int total = c.steps * Project.TICKS;
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) {
            if (n.at >= total) { l.add(n); continue; } // hidden behind the end: comes back when the part gets longer
            Project.Note m = n.copy();
            if (back) {
                // A late hit stays late by as much, so the beat keeps its feel.
                int at = n.at / Project.TICKS * Project.TICKS;
                m.at = drums ? total - Project.TICKS - at + (n.at - at) : Math.max(0, total - n.at - n.len);
                m.ramp = -n.ramp;
            } else { m.at = Theory.mod(n.at + by * Project.TICKS, total); m.len = Math.min(m.len, total - m.at); }
            l.add(m);
        }
        Project.Clip k = c.copy();
        k.set(l);
        for (Project.Lane a : k.lanes) {
            float[] v = a.v.clone();
            for (int s = 0; s < c.steps; s++) a.v[s] = v[back ? c.steps - 1 - s : Theory.mod(s - by, c.steps)];
        }
        notes().put(k);
    }

    private static void tighten(Project.Clip c, float amount, int grid) {
        List<Project.Note> l = new ArrayList<>();
        int end = c.steps * Project.TICKS;
        for (Project.Note n : c.notes) {
            Project.Note m = n.copy();
            int to = Math.round(n.at / (float) grid) * grid;
            m.at = Math.min(m.at < end ? end - 1 : Integer.MAX_VALUE, Math.round(n.at + (to - n.at) * amount));
            if (to >= end && n.at < end) m.at = amount > 0.99f ? 0 : m.at; // the last late note leads into the first beat
            l.add(m);
        }
        c.set(l);
    }

    private static void loosen(Project.Clip c, float amount, Random q) {
        List<Project.Note> l = new ArrayList<>();
        int end = c.steps * Project.TICKS;
        for (Project.Note n : c.notes) {
            Project.Note m = n.copy();
            if (n.at < end) m.at = Project.range(n.at + (int) Math.round(q.nextGaussian() * amount * 3.5), 0, end - 1);
            m.vel = Project.range(n.vel + (int) Math.round(q.nextGaussian() * amount * 14), 10, 100);
            l.add(m);
        }
        c.set(l);
    }

    private void octave(Project.Clip c, int by) {
        for (Project.Note n : c.notes) if (n.key + by * 12 < 12 || n.key + by * 12 > 115) { v.say(by > 0 ? "This is as high as it goes" : "This is as low as it goes"); return; }
        List<Project.Note> l = new ArrayList<>();
        for (Project.Note n : c.notes) { Project.Note m = n.copy(); m.key += by * 12; l.add(m); }
        c.set(l);
        notes().centre();
        if (c.notes.length > 0) v.preview(v.track, c.notes[0].key, 0.7f);
    }
}

/** Tap a rhythm with a finger or two; it becomes a drum part. */
final class NotesBeatSheet extends Screen {
    private static final int T = Project.TICKS;
    private static final String[] NAMES = {"Kick", "Snare", "Hat"};
    private final List<long[]> taps = new ArrayList<>(); // time in ms, pad, ticks in the song or -1
    private final int[] pads = new int[3];
    private final long[] hit = new long[3];

    @Override String title() { return "Tap a beat"; }

    @Override float height(float width) { return 286; }

    @Override void shown() {
        int[] want = {Drums.KICK, Drums.SNARE, Drums.HAT};
        for (int i = 0; i < 3; i++) {
            pads[i] = i;
            for (int p = 7; p >= 0; p--) if (Drums.role(NotesScreen.soundOf(v.track(), p)) == want[i]) pads[i] = p;
        }
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        l += 20;
        r -= 20;
        t = u.paragraph(v.playing() ? "Tap along with the music." : "Tap the rhythm you hear in your head. The first tap is beat one.", l, t, r - l, Ui.BODY, u.k.soft) + 12;
        float w = (r - l - 16) / 3;
        long now = SystemClock.uptimeMillis();
        for (int i = 0; i < 3; i++) {
            float x = l + i * (w + 8), glow = Math.max(0, 1 - (now - hit[i]) / 260f);
            u.round(x, t, x + w, t + 88, 16, Look.mix(u.k.high, u.k.track(v.track), glow * 0.7f));
            u.icon(Drums.PICTURES[NotesScreen.soundOf(v.track(), pads[i])], x + w / 2, t + 36, 26, u.k.on);
            u.text(NAMES[i], x + w / 2, t + 68, Ui.SMALL, u.k.soft, Ui.CENTRE);
            u.dragArea(1, i, 0, x, t, x + w, t + 88);
        }
        t += 100;
        Project.Clip c = beat();
        int steps = c == null ? 16 : c.steps;
        float q = (r - l + 2) / steps;
        for (int s = 0; s < steps; s++) u.round(l + s * q, t, l + (s + 1) * q - (steps > 32 ? 1 : 2), t + 32, 4, s / 4 % 2 == 0 ? u.k.highest : u.k.high);
        if (c != null) for (Project.Note n : c.notes) for (int i = 0; i < 3; i++) if (pads[i] == n.key)
            u.round(l + n.at / T * q + 1, t + 3 + i * 9, l + (n.at / T + 1) * q - 3, t + 11 + i * 9, 2, u.k.track(v.track));
        t += 44;
        u.button(2, 0, r - 104, t, r, t + 40, "Use it", "check", Ui.TONAL, c != null);
        u.button(3, 0, r - 212, t, r - 112, t + 40, "Start over", null, Ui.PLAIN, c != null);
    }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (phase != DOWN) return;
        long now = SystemClock.uptimeMillis();
        double at = v.tick();
        if (!taps.isEmpty() && now - taps.get(taps.size() - 1)[0] > 6000) taps.clear(); // a long pause starts again
        taps.add(new long[]{now, a, v.playing() && at >= 0 ? Math.round(at) : -1});
        hit[a] = now;
        v.preview(v.track, pads[a], 0.85f);
    }

    /** The taps as a clip. Without music the taps may be somewhat faster or slower than the song: the tempo that fits them best counts. */
    private Project.Clip beat() {
        if (taps.isEmpty()) return null;
        double perMs = v.project().bpm * 4 * T / 60000.0, best = 1, least = 1e9;
        long first = taps.get(0)[0], tick = taps.get(0)[2];
        if (tick < 0) for (double f = 0.72; f < 1.4; f *= 1.01) {
            double off = Math.abs(Math.log(f)) * 0.25;
            for (long[] k : taps) { double s = (k[0] - first) * perMs * f / T; off += Math.min(0.2, Math.pow(s - Math.round(s), 2)) / taps.size(); }
            if (off < least) { least = off; best = f; }
        }
        long lead = tick < 0 ? 0 : tick % Project.BAR;
        List<Project.Note> l = new ArrayList<>();
        long end = 0;
        for (long[] k : taps) {
            long at = Math.round((lead + (k[0] - first) * perMs * best) / T) * T;
            if (at >= 64 * T) break;
            boolean twice = false;
            for (Project.Note n : l) twice |= n.at == at && n.key == pads[(int) k[1]];
            if (!twice) l.add(new Project.Note((int) at, T, pads[(int) k[1]], at % 96 == 0 ? 90 : 76));
            end = Math.max(end, at);
        }
        Project.Clip c = new Project.Clip(end < 16 * T ? 16 : end < 32 * T ? 32 : 64);
        c.set(l);
        return c;
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == 3) taps.clear();
        Project.Clip c = beat();
        if (id != 2 || c == null) return;
        v.s.snapshot();
        ((NotesScreen) v.pages[StudioView.NOTES]).put(c);
        v.s.touched();
        v.closeSheet();
        v.sayUndo("Your beat is in");
    }
}
