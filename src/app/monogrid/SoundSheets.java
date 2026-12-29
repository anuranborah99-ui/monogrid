package app.monogrid;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONException;
import org.json.JSONObject;

/** Every sound for a synth track, or every kit for a drum track. A tap loads and plays it; the visit is one step to undo. */
final class SoundSheet extends Screen {
    static final int CHIP = 1, ROW = 2, STAR = 3, BIN = 4, FILES = 5;
    static final int FIT = 0, LOVED = 1, MINE = 2, FIRST = 3;

    private static final class Row {
        String head, name, about;
        /** Place in the factory list, or -1 for a saved sound. */
        int i = -1;
        float y;
    }

    private final List<Row> rows = new ArrayList<>();
    private List<String> mine = new ArrayList<>();
    private Set<String> loved;
    private boolean drums, changed;
    private float full;
    private int seen = -1;
    int chip;

    @Override String title() { return drums ? "Drum kits" : "Sounds"; }

    @Override boolean scrolls() { return true; }

    @Override float height(float width) { return 3000; }

    @Override void shown() {
        drums = v.track().drums();
        loved = new HashSet<>(v.s.prefs.getStringSet("loved sounds", new HashSet<String>()));
        mine = own(v, drums);
        fill();
        reveal();
    }

    @Override void hidden() { if (changed) v.sayUndo((drums ? "Kit: " : "Sound: ") + v.track().patch); }

    /** Saved sounds that suit this kind of track. */
    static List<String> own(StudioView v, boolean drums) {
        List<String> l = new ArrayList<>();
        for (String s : v.s.mySounds()) {
            try {
                File f = new File(v.s.context.getFilesDir(), "sounds/" + android.net.Uri.encode(s) + ".json");
                if (new JSONObject(new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8)).optInt("role") == Project.DRUMS == drums) l.add(s);
            } catch (IOException | JSONException e) { android.util.Log.e("Monogrid", s, e); }
        }
        return l;
    }

    private String[] chips() {
        if (drums) return new String[]{"All kits", "Favourites", "My kits"};
        String[] c = new String[FIRST + Patches.CATEGORIES.length];
        c[0] = "For " + Project.ROLE_NAMES[v.track().role].toLowerCase(java.util.Locale.US);
        c[1] = "Favourites";
        c[2] = "My sounds";
        System.arraycopy(Patches.CATEGORIES, 0, c, FIRST, Patches.CATEGORIES.length);
        return c;
    }

    private String key(Row r) { return (drums ? "kit:" : r.i < 0 ? "own:" : "") + r.name; }

    private void add(String name, String about, int i) {
        Row r = new Row();
        r.name = name;
        r.about = about;
        r.i = i;
        if (chip != LOVED || loved.contains(key(r))) rows.add(r);
    }

    private void head(String s) { Row r = new Row(); r.head = s; rows.add(r); }

    private void category(String c) { for (int i = 0; i < Patches.NAMES.length; i++) if (Patches.CATEGORY[i].equals(c)) add(Patches.NAMES[i], Patches.ABOUT[i], i); }

    private void fill() {
        rows.clear();
        if (chip == MINE || chip == LOVED) for (String s : mine) add(s, drums ? "Your own kit" : "Your own sound", -1);
        if (chip != MINE) {
            if (drums) for (int i = 0; i < Drums.KITS.length; i++) add(Drums.KITS[i], Drums.KIT_ABOUT[i], i);
            else if (chip >= FIRST) category(Patches.CATEGORIES[chip - FIRST]);
            else if (chip == LOVED) for (String c : Patches.CATEGORIES) category(c);
            else for (int c : Patches.forRole(v.track().role)) { head(Patches.CATEGORIES[c]); category(Patches.CATEGORIES[c]); }
        }
        full = 0;
        for (Row r : rows) { r.y = full; full += r.head != null ? 36 : 58; }
        full += 16;
    }

    /** Scrolls to the sound in use. */
    private void reveal() {
        Ui.Scroll s = v.u.scroll("sounds");
        s.maxY = 1e6f;
        s.to(0, 0);
        for (Row r : rows) if (r.name != null && r.name.equals(v.track().patch)) s.to(0, r.y - 120);
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        String[] c = chips();
        float w = 24;
        w += u.chipWidth("Import", "folder") + 8;
        for (String s : c) w += u.chipWidth(s, null) + 8;
        Ui.Scroll s = u.scroll("sound chips", l, t, r, t + 44, w, 44, -1);
        float x = l + 16 - s.x;
        for (int i = 0; i < c.length; i++) {
            if (i == 1) x = u.chip(FILES, 0, x, t + 4, "Import", "folder", false);
            x = u.chip(CHIP, i, x, t + 4, c[i], null, i == chip);
        }
        u.endScroll();
        t += 48;
        if (rows.isEmpty()) {
            u.paragraph(chip == MINE ? "Nothing saved yet. Save a sound with the disk button on the Synth page and it waits here, for every song."
                    : "No favourites yet. Tap the star beside a sound to keep it here.", l + 20, t + 16, r - l - 40, Ui.BODY, u.k.soft);
            return;
        }
        s = u.scroll("sounds", l, t, r, b, r - l, full, -1);
        String now = v.track().patch;
        for (int i = 0; i < rows.size(); i++) {
            Row q = rows.get(i);
            float y = t + q.y - s.y;
            if (y < t - 60 || y > b) continue;
            if (q.head != null) { u.text(q.head, l + 20, y + 21, Ui.SMALL, u.k.faint, Ui.LEFT); continue; }
            boolean on = q.name.equals(now), star = loved.contains(key(q)), own = q.i < 0;
            if (on) u.round(l + 8, y + 1, r - 8, y + 57, 12, u.k.second);
            else if (u.hot(ROW, i, 0)) u.round(l + 8, y + 1, r - 8, y + 57, 12, u.k.high);
            float end = own ? r - 100 : r - 60;
            u.text(q.name, l + 20, y + 20, Ui.BODY, on ? u.k.onSecond : u.k.on, Ui.LEFT, end - l - 24);
            u.text(q.about, l + 20, y + 39, Ui.NOTE, on ? u.k.onSecond : u.k.faint, Ui.LEFT, end - l - 24);
            u.hit(ROW, i, 0, l, y, end, y + 58);
            u.icon(star ? "starred" : "star", r - 32, y + 29, 20, star ? u.k.primary : on ? u.k.onSecond : u.k.faint);
            u.hit(STAR, i, 0, r - 56, y, r, y + 58);
            if (own) { u.icon("trash", r - 74, y + 29, 19, on ? u.k.onSecond : u.k.faint); u.hit(BIN, i, 0, r - 98, y, r - 56, y + 58); }
        }
        u.endScroll();
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == CHIP) { chip = a; fill(); if (a == FIT) reveal(); else v.u.scroll("sounds").to(0, 0); v.invalidate(); return; }
        if (id == FILES) { v.host.pick(StudioView.PICK_FILES); return; }
        if (a >= rows.size()) return;
        final Row q = rows.get(a);
        if (q.name == null) return;
        if (id == STAR) {
            if (!loved.remove(key(q))) loved.add(key(q));
            v.s.prefs.edit().putStringSet("loved sounds", new HashSet<>(loved)).apply();
            v.invalidate();
        } else if (id == BIN) {
            final Project.Track keep = new Project.Track(v.track().role);
            if (!v.s.loadSound(keep, q.name)) return;
            v.s.deleteSound(q.name);
            mine.remove(q.name);
            fill();
            v.say("Deleted " + q.name, "Undo", new Runnable() {
                @Override public void run() { v.s.keepSound(keep, q.name); mine = own(v, drums); fill(); v.invalidate(); }
            });
        } else if (id == ROW) {
            if (!changed) v.s.snapshot();
            changed = true;
            seen = a;
            Project.Track k = v.track();
            if (q.i < 0) { v.s.loadSound(k, q.name); k.patch = q.name; }
            else if (drums) { Drums.load(k, q.i); v.s.prepare(v.project()); }
            else Patches.load(k, q.i);
            v.s.touched();
            // A new kit is rendered in the background first.
            if (drums) v.s.work.execute(new Runnable() { @Override public void run() { v.post(new Runnable() { @Override public void run() { SoundScreen.hear(v); } }); } });
            else SoundScreen.hear(v);
        }
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { if (id == ROW && a == seen) SoundScreen.hear(v); else tap(id, a, b, x, y); }
}

/** Every wavetable as a small picture, in groups. */
final class WaveSheet extends Screen {
    static final int CHIP = 1, WAVE = 2, FILES = 3, BIN = 4;
    private final int osc;
    private boolean changed;
    private final List<String> groups = new ArrayList<>();
    private final List<List<Integer>> tables = new ArrayList<>();

    WaveSheet(int osc) {
        this.osc = osc;
    }

    /** The imported tables come first. */
    private void fill() {
        groups.clear();
        tables.clear();
        List<Integer> own = new ArrayList<>();
        for (Library.Item i : v.s.library.waves()) own.add(i.id);
        if (!own.isEmpty()) { groups.add("Yours"); tables.add(own); }
        for (int i = 0; i < Wavetables.NAMES.length; i++) {
            int g = groups.indexOf(Wavetables.GROUPS[i]);
            if (g < 0) { g = groups.size(); groups.add(Wavetables.GROUPS[i]); tables.add(new ArrayList<Integer>()); }
            tables.get(g).add(i);
        }
    }

    private int param() { return Params.OSC + osc * Params.OSC_SIZE + Params.O_TABLE; }

    @Override String title() { return "Wave for oscillator " + "ABC".charAt(osc); }

    @Override boolean scrolls() { return true; }

    @Override float height(float width) { return 3000; }

    private static int columns(float w) { return Math.max(3, (int) ((w - 32) / 112)); }

    private float top(int group, float w) {
        float y = 0;
        for (int g = 0; g < group; g++) y += 32 + (tables.get(g).size() + columns(w) - 1) / columns(w) * 76;
        return y;
    }

    @Override void shown() {
        fill();
        pictures();
        Ui.Scroll s = v.u.scroll("waves");
        s.maxY = 1e6f;
        int now = Math.round(v.track().p[param()]);
        for (int g = 0; g < groups.size(); g++) if (tables.get(g).contains(now)) s.to(0, top(g, 360) + tables.get(g).indexOf(now) / 3 * 76 - 60);
    }

    /** Imported tables are not in memory unless a sound uses them: read each once for its picture. */
    private void pictures() {
        final List<Library.Item> own = v.s.library.waves();
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                for (final Library.Item i : own) {
                    if (v.topSheet() != WaveSheet.this) return;
                    Samples.needWave(i.id);
                    SynthViews.stack(i.id);
                    v.postInvalidate();
                }
                Samples.keep(v.project());
            }
        });
    }

    @Override void hidden() { if (changed) v.sayUndo("Wave: " + Wavetables.name(Math.round(v.track().p[param()]))); }

    private float width;

    @Override void draw(Ui u, float l, float t, float r, float b) {
        width = r - l;
        float w = 24;
        final int using = Math.round(v.track().p[param()]);
        w += u.chipWidth("Import", "folder") + 8 + (Samples.is(using) ? u.chipWidth("Delete this wave", "trash") + 8 : 0);
        for (String g : groups) w += u.chipWidth(g, null) + 8;
        Ui.Scroll s = u.scroll("wave chips", l, t, r, t + 44, w, 44, -1);
        float x = l + 16 - s.x, at = v.u.scroll("waves").y + 4;
        x = u.chip(FILES, 0, x, t + 4, "Import", "folder", false);
        if (Samples.is(using)) x = u.chip(BIN, using, x, t + 4, "Delete this wave", "trash", false);
        for (int g = 0; g < groups.size(); g++) x = u.chip(CHIP, g, x, t + 4, groups.get(g), null, at >= top(g, width) && (g == groups.size() - 1 || at < top(g + 1, width)));
        u.endScroll();
        t += 48;
        int n = columns(width), now = Math.round(v.track().p[param()]), color = u.k.track(v.track);
        float cell = (width - 32 - (n - 1) * 8) / n;
        s = u.scroll("waves", l, t, r, b, width, top(groups.size(), width) + 16, -1);
        if (!Wavetables.ready()) v.postInvalidateDelayed(300);
        for (int g = 0; g < groups.size(); g++) {
            float y = t - s.y + top(g, width);
            if (y > t - 30 && y < b) u.text(groups.get(g), l + 20, y + 16, Ui.SMALL, u.k.faint, Ui.LEFT);
            y += 30;
            for (int i = 0; i < tables.get(g).size(); i++) {
                float q = l + 16 + i % n * (cell + 8), z = y + i / n * 76;
                int k = tables.get(g).get(i);
                if (z < t - 70 || z > b) continue;
                boolean on = k == now;
                u.round(q, z, q + cell, z + 68, 12, on ? u.k.second : u.hot(WAVE, k, 0) ? u.k.highest : u.k.high);
                float[][] a = SynthViews.stack(k);
                if (a != null) for (int f = 2; f >= 0; f--) {
                    float e = f * 5;
                    SynthViews.small(u, a[f * (SynthViews.FRAMES - 1) / 2], q + 12 + e, z + 19 - e, q + cell - 22 + e, z + 41 - e, Look.fade(color, f == 0 ? 1 : f == 1 ? 0.5f : 0.3f), f == 0 ? 1.8f : 1.2f);
                }
                u.text(Wavetables.name(k), q + cell / 2, z + 56, Ui.TINY, on ? u.k.onSecond : u.k.soft, Ui.CENTRE, cell - 10);
                u.hit(WAVE, k, 0, q, z, q + cell, z + 72);
            }
        }
        u.endScroll();
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == CHIP) { v.u.scroll("waves").to(0, top(a, width)); v.invalidate(); return; }
        if (id == FILES) { ((SoundScreen) v.pages[StudioView.SOUND]).osc = osc; v.host.pick(StudioView.PICK_FILES); return; }
        if (!changed) v.s.snapshot();
        changed = true;
        if (id == BIN) {
            v.setParam(v.track, param(), 0);
            v.s.library.remove(a);
            final int gone = a;
            fill();
            changed = false;
            v.say("Deleted. Sounds that use it play a plain wave", "Undo", new Runnable() { @Override public void run() { v.s.library.restore(gone); v.s.undo(); fill(); v.invalidate(); } });
            v.invalidate();
            return;
        }
        v.setParam(v.track, param(), a);
        if (!Samples.is(a)) { SoundScreen.hear(v); return; }
        final int id2 = a;
        v.s.work.execute(new Runnable() { @Override public void run() { Samples.needWave(id2); v.post(new Runnable() { @Override public void run() { SoundScreen.hear(v); v.invalidate(); } }); } });
    }
}

/** What a wire can move: the most useful things first, then everything by section. */
final class TargetSheet extends Screen {
    static final int TARGET = 1, GROUP = 2;
    private static final String[] GROUPS = {"Oscillator A", "Oscillator B", "Oscillator C", "Sub and noise", "Filter 1", "Filter 2", "Amp envelope", "Filter envelope",
        "Extra envelope", "LFO 1", "LFO 2", "LFO 3", "LFO 4", "Voice"};
    private final StudioView.Pick then;
    private final int chosen;
    private int open = -1;

    TargetSheet(int chosen, StudioView.Pick then) { this.chosen = chosen; this.then = then; }

    @Override String title() { return "What should it move?"; }

    /** Can a wire move this control? */
    static boolean allowed(int p) {
        if (p < 0 || p >= Params.PATCH_END || p >= Params.MACRO && p < Params.FX || Params.KIND[p] == Params.TOGGLE || Params.KIND[p] == Params.CHOICE) return false;
        return p >= Params.OSC + Params.OSCS * Params.OSC_SIZE || p % Params.OSC_SIZE != Params.O_TABLE;
    }

    /** Section of a control, matching the names in {@link #group}. */
    static int section(int p) {
        if (p < Params.SUB_LEVEL) return p / Params.OSC_SIZE;
        if (p < Params.FILTER) return 3;
        if (p < Params.F_ROUTE) return 4 + (p - Params.FILTER) / Params.FILTER_SIZE;
        if (p < Params.ENV) return 4;
        if (p < Params.LFO) return 6 + (p - Params.ENV) / Params.ENV_SIZE;
        if (p < Params.V_MODE) return 9 + (p - Params.LFO) / Params.LFO_SIZE;
        if (p < Params.FX) return 13;
        return 14 + (p - Params.FX) / Params.FX_SIZE;
    }

    static String group(int s) { return s < GROUPS.length ? GROUPS[s] : Params.FX_NAMES[s - GROUPS.length]; }

    /** Name of a target that is clear on its own. */
    static String name(int p) {
        if (p == Project.Mod.PITCH) return "Pitch";
        int s = section(p);
        String n = Params.NAME[p];
        if (s < 3) return n + " " + "ABC".charAt(s);
        if (s == 3 || s == 13) return n;
        if (s < 6) {
            int k = (p - Params.FILTER) % Params.FILTER_SIZE;
            return (k == Params.F_CUTOFF || k == Params.F_RESONANCE ? n : "Filter " + n.toLowerCase(java.util.Locale.US)) + (s == 5 ? " 2" : "");
        }
        if (s < 9) return new String[]{"Amp ", "Filter ", "Extra "}[s - 6] + n.toLowerCase(java.util.Locale.US);
        return group(s) + " " + n.toLowerCase(java.util.Locale.US);
    }

    private int[] best() {
        int o = Params.OSC, z = Params.OSC_SIZE, f = Params.FILTER;
        if (v.track().drums()) return new int[]{Params.fx(Params.X_DRIVE, 2), Params.fx(Params.X_REVERB, 5), Params.fx(Params.X_DELAY, 5), Params.fx(Params.X_PHASER, 4), Params.fx(Params.X_EQ, 5),
            Params.fx(Params.X_EQ, 4), Params.fx(Params.X_DELAY, 2), Params.fx(Params.X_CHORUS, 5)};
        return new int[]{f + Params.F_CUTOFF, o + Params.O_FRAME, o + Params.O_AMOUNT, Project.Mod.PITCH, o + Params.O_LEVEL, o + z + Params.O_LEVEL, o + z + Params.O_FRAME,
            f + Params.F_RESONANCE, o + Params.O_PAN, o + Params.O_DETUNE, Params.NOISE_LEVEL, f + Params.FILTER_SIZE + Params.F_CUTOFF, Params.fx(Params.X_DELAY, 5), Params.fx(Params.X_REVERB, 5)};
    }

    private int first() { return v.track().drums() ? GROUPS.length : 0; }

    @Override float height(float width) { return flow(null, best(), 20, 36, width - 20, true) + 40 + (GROUPS.length + Params.FX_COUNT - first()) * 48 + (open < 0 ? 0 : flow(null, all(open), 20, 0, width - 20, false) + 12); }

    private int[] all(int section) {
        int n = 0;
        int[] a = new int[24];
        for (int p = 0; p < Params.PATCH_END; p++) if (allowed(p) && section(p) == section) a[n++] = p;
        return java.util.Arrays.copyOf(a, n);
    }

    /** Chips that wrap. Draws only when u is given. Returns the y below. */
    private float flow(Ui u, int[] list, float l, float t, float r, boolean full) {
        float x = l;
        for (int p : list) {
            String s = full ? name(p) : Params.NAME[p];
            float w = v.u.chipWidth(s, null);
            if (x + w > r && x > l) { x = l; t += 40; }
            if (u != null) u.chip(TARGET, p, x, t, s, null, p == chosen);
            x += w + 8;
        }
        return t + 40;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        t = flow(u, best(), l + 20, t + 8, r - 20, true) + 12;
        u.text("Everything", l + 20, t + 10, Ui.SMALL, u.k.faint, Ui.LEFT);
        t += 24;
        for (int s = first(); s < GROUPS.length + Params.FX_COUNT; s++) {
            if (u.hot(GROUP, s, 0)) u.round(l + 8, t, r - 8, t + 48, 12, u.k.high);
            u.text(group(s), l + 20, t + 24, Ui.BODY, u.k.on, Ui.LEFT);
            u.icon(s == open ? "up" : "down", r - 30, t + 24, 18, u.k.soft);
            u.hit(GROUP, s, 0, l, t, r, t + 48);
            t += 48;
            if (s == open) t = flow(u, all(s), l + 20, t, r - 20, false) + 12;
        }
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == GROUP) { open = open == a ? -1 : a; v.invalidate(); }
        else { v.closeSheet(); then.picked(a); }
    }
}

/** Sound of one drum pad: every drum there is, by kit, narrowed down by kind, and the person's recordings. */
final class PadSheet extends Screen {
    static final int CHIP = 1, ROW = 2, RECORD = 3, FILES = 4;
    private static final int OWN = 8, HEAD = 34, LINE = 48;
    private static final String[] KINDS = {"All", "Kicks", "Snares", "Claps", "Hats", "Open hats", "Percussion", "Notes and tones", "Yours"};
    private final int pad;
    private int kind, seen = -1;
    private boolean changed;
    private int[] list;

    PadSheet(int pad) { this.pad = pad; }

    @Override String title() { return "Sound for pad " + (pad + 1); }

    @Override boolean scrolls() { return true; }

    @Override float height(float width) { return 3000; }

    private int param() { return Params.pad(pad, Params.P_SOUND); }

    /** Sounds, with -1 - kit where a heading goes. */
    private void fill() {
        List<Library.Item> own = v.s.library.sounds();
        int[] a = new int[Drums.NAMES.length + 40 + own.size()];
        int n = 0, was = -1;
        if (kind == OWN || !own.isEmpty()) a[n++] = MINE;
        for (Library.Item i : own) if (kind == 0 || kind == OWN || i.role == kind - 1) a[n++] = i.id;
        for (int i = 0; i < Drums.NAMES.length; i++) {
            if (kind > 0 && Drums.role(i) != kind - 1) continue;
            int kit = Math.min(Drums.KITS.length, i / 8);
            if (kit != was) a[n++] = -1 - kit;
            was = kit;
            a[n++] = i;
        }
        list = java.util.Arrays.copyOf(a, n);
    }

    /** Stands for the heading of the recordings. */
    private static final int MINE = -100;

    private static int high(int k) { return k < 0 ? HEAD : LINE; }

    private float y(int place) { float y = 0; for (int i = 0; i < place; i++) y += high(list[i]); return y; }

    @Override void shown() { fill(); reveal(); }

    private void reveal() {
        Ui.Scroll s = v.u.scroll("drum sounds");
        s.maxY = 1e6f;
        s.to(0, 0);
        int now = Math.round(v.track().p[param()]);
        for (int i = 0; i < list.length; i++) if (list[i] == now) s.to(0, y(i) - 130);
    }

    @Override void hidden() { if (changed) v.sayUndo("Pad " + (pad + 1) + ": " + Drums.name(Math.round(v.track().p[param()]))); }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        float w = 40 + u.chipWidth("Record", "mic") + u.chipWidth("Import", "folder");
        for (String s : KINDS) w += u.chipWidth(s, null) + 8;
        Ui.Scroll s = u.scroll("drum chips", l, t, r, t + 44, w, 44, -1);
        float x = l + 16 - s.x;
        x = u.chip(RECORD, 0, x, t + 4, "Record", "mic", false);
        x = u.chip(FILES, 0, x, t + 4, "Import", "folder", false);
        for (int n = 0; n < KINDS.length; n++) { // the recordings come right after everything
            int i = n == 0 ? 0 : n == 1 ? OWN : n - 1;
            x = u.chip(CHIP, i, x, t + 4, KINDS[i], null, i == kind);
        }
        u.endScroll();
        t += 48;
        if (kind == OWN && list.length == 1) {
            u.paragraph("Nothing recorded yet. Record a note of a synth, a clip, your voice or anything around you, and it waits here for every pad.", l + 20, t + 12, r - l - 40, Ui.BODY, u.k.soft);
            return;
        }
        s = u.scroll("drum sounds", l, t, r, b, r - l, y(list.length) + 12, -1);
        int now = Math.round(v.track().p[param()]);
        float y = t - s.y;
        for (int k : list) {
            float h = high(k);
            if (y > t - 60 && y < b) {
                if (k == MINE) u.text("Your recordings", l + 20, y + 21, Ui.SMALL, u.k.faint, Ui.LEFT);
                else if (k < 0) u.text(-1 - k < Drums.KITS.length ? Drums.KITS[-1 - k] : "More", l + 20, y + 21, Ui.SMALL, u.k.faint, Ui.LEFT);
                else {
                    boolean on = k == now;
                    if (on || u.hot(ROW, k, 0)) u.round(l + 8, y + 1, r - 8, y + 47, 12, on ? u.k.second : u.k.high);
                    u.icon(Drums.picture(k), l + 34, y + 24, 22, on ? u.k.onSecond : u.k.soft);
                    u.text(Drums.label(k), l + 60, y + 24, Ui.BODY, on ? u.k.onSecond : u.k.on, Ui.LEFT, r - l - 80);
                    u.hit(ROW, k, 0, l, y, r, y + 48);
                }
            }
            y += h;
        }
        u.endScroll();
    }

    @Override void tap(int id, final int a, int b, float x, float y) {
        if (id == CHIP) { kind = a; fill(); reveal(); v.invalidate(); return; }
        if (id == FILES) { v.host.pick(StudioView.PICK_FILES); return; }
        if (id == RECORD) { v.open(new RecordSheet(pad)); return; }
        if (!changed) v.s.snapshot();
        changed = true;
        seen = a;
        v.setParam(v.track, param(), a);
        final int t = v.track;
        v.s.work.execute(new Runnable() { @Override public void run() {
            Drums.need(a);
            v.post(new Runnable() { @Override public void run() { v.preview(t, pad, 0.85f); } });
        } });
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { if (id == ROW && a == seen) v.preview(v.track, pad, 0.85f); else tap(id, a, b, x, y); }
}
