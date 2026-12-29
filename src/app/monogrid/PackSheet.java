package app.monogrid;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONException;

/** What is inside the files the person brought: hear any of it, keep what is good, or fill the pads with one tap. */
final class PackSheet extends Screen {
    static final int CHIP = 1, ROW = 2, USE = 3, KIT = 4;
    private static final String[] KINDS = {"Everything", "Synth sounds", "Wavetables", "Kicks", "Snares", "Claps", "Hats", "Open hats", "Percussion", "Other sounds"};
    private static final int LINE = 54;

    private final Pack pack;
    private final List<Integer> chips = new ArrayList<>();
    private final List<Pack.Entry> list = new ArrayList<>();
    private final Set<Pack.Entry> kept = new HashSet<>();
    /** Numbers that entered the library during this visit and were only tried. */
    private final Set<Integer> tried = new HashSet<>();
    private int chip, wanted;
    private boolean changed, busy, closed;
    private Pack.Entry now;
    private Samples.Take take;
    private Project.Track sound;
    private String about = "";
    private int number;

    PackSheet(Pack pack) {
        this.pack = pack;
        for (int i = 0; i < KINDS.length; i++) for (Pack.Entry e : pack.entries) if (i == 0 || fits(e, i)) { chips.add(i); break; }
        if (chips.size() == 2) chips.remove(0); // one kind only
        chip = chips.isEmpty() ? 0 : chips.get(0);
        fill();
    }

    private static boolean fits(Pack.Entry e, int chip) {
        if (chip == 0) return true;
        if (chip < 3) return e.kind == chip - 1;
        return e.kind == Pack.AUDIO && (chip == 9 ? e.role < 0 || e.role == Drums.TONAL : e.role == chip - 3);
    }

    private void fill() {
        list.clear();
        for (Pack.Entry e : pack.entries) if (fits(e, chip)) list.add(e);
    }

    /** Are there enough sound files to fill the pads? */
    private boolean kit() {
        int n = 0;
        for (Pack.Entry e : pack.entries) if (e.kind == Pack.AUDIO) n++;
        return n >= 4;
    }

    @Override String title() { return pack.name; }

    @Override String help() { return "import"; }

    @Override boolean scrolls() { return true; }

    @Override float height(float width) { return Math.max(320, 190 + list.size() * LINE); }

    @Override void shown() { if (now == null && pack.entries.size() == 1) choose(pack.entries.get(0)); }

    @Override void hidden() {
        if (closed) return;
        closed = true;
        RecordSheet.listen(v, null, 0, 0);
        if (changed) v.sayUndo("Sound: " + v.track().patch);
        final StudioView v = this.v;
        final Project p = v.project();
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                for (int id : tried) if (!Samples.uses(p, id)) v.s.library.drop(id);
                pack.close();
                Pack.clean(v.getContext());
            }
        });
    }

    // ---- drawing ----

    @Override void draw(Ui u, float l, float t, float r, float b) {
        Look k = u.k;
        float w = 24 + (kit() ? u.chipWidth("Make a kit", "magic") + 8 : 0);
        for (int c : chips) w += u.chipWidth(KINDS[c], null) + 8;
        Ui.Scroll s;
        if (chips.size() > 1 || kit()) {
            s = u.scroll("pack chips", l, t, r, t + 44, w, 44, -1);
            float x = l + 16 - s.x;
            if (kit()) x = u.chip(KIT, 0, x, t + 4, "Make a kit", "magic", false);
            for (int c : chips) x = u.chip(CHIP, c, x, t + 4, KINDS[c], null, c == chip);
            u.endScroll();
            t += 48;
        }
        float foot = b - 68;
        s = u.scroll("pack", l, t, r, foot, r - l, list.size() * LINE + 8, -1);
        for (int i = Math.max(0, (int) (s.y / LINE)); i < list.size(); i++) {
            float y = t - s.y + i * LINE;
            if (y > foot) break;
            Pack.Entry e = list.get(i);
            boolean on = e == now;
            if (on || u.hot(ROW, i, 0)) u.round(l + 8, y + 1, r - 8, y + LINE - 1, 12, on ? k.second : k.high);
            u.icon(e.kind == Pack.PATCH ? "tune" : e.kind == Pack.WAVE ? "wave" : "pads", l + 34, y + LINE / 2f, 20, on ? k.onSecond : k.soft);
            float end = kept.contains(e) ? r - 56 : r - 20;
            u.text(e.name, l + 60, y + (e.folder.isEmpty() ? LINE / 2f : 18), Ui.BODY, on ? k.onSecond : k.on, Ui.LEFT, end - l - 60);
            if (!e.folder.isEmpty()) u.text(e.folder, l + 60, y + 37, Ui.NOTE, on ? k.onSecond : k.faint, Ui.LEFT, end - l - 60);
            if (kept.contains(e)) u.icon("check", r - 34, y + LINE / 2f, 20, on ? k.onSecond : k.primary);
            u.hit(ROW, i, 0, l, y, r, y + LINE);
        }
        u.endScroll();
        u.round(l + 8, foot + 6, r - 8, b - 4, 16, k.container);
        boolean ready = now != null && !busy && (sound != null || take != null);
        String what = now != null && now.kind == Pack.AUDIO ? "Use it" : kept.contains(now) ? "Kept" : "Keep";
        float bl = r - 20 - Math.max(84, u.width(what, Ui.LABEL) + 40);
        u.button(USE, 0, bl, foot + 15, r - 20, foot + 55, what, null, Ui.FILLED, ready && !(now.kind != Pack.AUDIO && kept.contains(now)));
        String line = busy ? "Opening" : about.isEmpty() ? "Tap anything to hear it" : about;
        u.paragraph(line, l + 24, foot + (u.width(line, Ui.NOTE) > bl - l - 40 ? 14 : 23), bl - l - 40, Ui.NOTE, k.soft);
    }

    // ---- touch ----

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == CHIP) { chip = a; fill(); v.u.scroll("pack").to(0, 0); v.invalidate(); }
        else if (id == ROW && a < list.size()) choose(list.get(a));
        else if (id == KIT) makeKit();
        else if (id == USE) use();
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    /** Opens one file in the background and plays it. */
    private void choose(final Pack.Entry e) {
        if (e == now && !busy && (take != null || sound != null)) { hear(); return; }
        now = e;
        take = null;
        sound = null;
        busy = true;
        final int turn = ++wanted;
        v.invalidate();
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                if (turn != wanted || closed) return;
                Samples.Take t = null;
                Vital.Sound s = null;
                int id = 0;
                try {
                    if (e.kind == Pack.PATCH) {
                        s = pack.patch(e);
                        Vital.keep(s, v.s.library, tried);
                    } else if (e.kind == Pack.WAVE) {
                        t = pack.wave(e);
                        id = Vital.keep(t, v.s.library, tried);
                        Samples.needWave(id);
                    } else t = pack.audio(v.getContext(), e);
                } catch (IOException | RuntimeException | OutOfMemoryError x) {
                    android.util.Log.e("Monogrid", "pack", x);
                    t = null;
                    s = null;
                }
                final Samples.Take done = t;
                final Vital.Sound made = s;
                final int n = id;
                v.s.main.post(new Runnable() { @Override public void run() { if (turn == wanted && !closed) opened(e, done, made, n); } });
            }
        });
    }

    private void opened(Pack.Entry e, Samples.Take t, Vital.Sound s, int id) {
        busy = false;
        take = t;
        sound = s == null ? null : s.track;
        number = id;
        if (t == null && s == null) about = "This file could not be read.";
        else if (e.kind == Pack.AUDIO) about = RecordSheet.time((t.end - t.start) / (double) Samples.SR) + (t.r == null ? ", one channel" : ", stereo");
        else if (e.kind == Pack.WAVE) about = "Now the wave of oscillator " + "ABC".charAt(osc()) + ".";
        else if (s.left.isEmpty()) about = "Now on " + synth().name + ".";
        else about = "Sounds a little different here: " + s.left.get(0) + (s.left.size() > 1 ? " and " + (s.left.size() - 1) + " more" : "") + ".";
        if (s != null || t != null && e.kind == Pack.WAVE) {
            synth();
            if (!changed) v.s.snapshot();
            changed = true;
            if (s != null) try { Project.sound(Project.sound(s.track), v.track()); } catch (JSONException x) { throw new IllegalStateException(x); }
            else {
                int at = Params.OSC + osc() * Params.OSC_SIZE;
                v.setParam(v.track, at + Params.O_TABLE, id);
                v.setParam(v.track, at + Params.O_ON, 1);
            }
            v.s.prepare(v.project());
            v.s.touched();
        }
        hear();
        v.invalidate();
    }

    private int osc() { return ((SoundScreen) v.pages[StudioView.SOUND]).osc; }

    /** The track that tries the sounds: the chosen one, any other synth, or a new one. */
    private Project.Track synth() {
        Project p = v.project();
        if (p.tracks.length > 0 && !v.track().drums()) return v.track();
        for (int i = 0; i < p.tracks.length; i++) if (!p.tracks[i].drums()) { v.select(i, -1); return v.track(); }
        if (!changed) v.s.snapshot();
        changed = true;
        p.addTrack(Project.MELODY);
        v.select(p.tracks.length - 1, -1);
        return v.track();
    }

    private void hear() {
        if (now == null) return;
        if (now.kind == Pack.AUDIO) { if (take != null) RecordSheet.listen(v, take, take.start, take.end); }
        else if (sound != null || take != null) SoundScreen.hear(v);
    }

    private void use() {
        if (now == null || busy) return;
        if (now.kind == Pack.PATCH && sound != null) {
            List<String> have = v.s.mySounds();
            String n = sound.patch;
            for (int i = 2; have.contains(n); i++) n = Library.name(sound.patch.length() > 36 ? sound.patch.substring(0, 36) : sound.patch) + " " + i;
            for (int o = 0; o < Params.OSCS; o++) tried.remove(Samples.table(sound, o));
            tried.remove(Samples.of(sound));
            v.s.keepSound(sound, n);
            kept.add(now);
            about = "Kept as " + n + ", under My sounds.";
        } else if (now.kind == Pack.WAVE && number > 0) {
            tried.remove(number);
            kept.add(now);
            about = "Kept. It waits in the wave list, under Yours.";
        } else if (take != null) {
            final Samples.Take t = take;
            final Pack.Entry e = now;
            busy = true;
            v.s.work.execute(new Runnable() {
                @Override public void run() {
                    int n = 0;
                    try { n = v.s.library.add(t); } catch (IOException x) { android.util.Log.e("Monogrid", "pack", x); }
                    final int id = n;
                    v.s.main.post(new Runnable() {
                        @Override public void run() {
                            busy = false;
                            if (id == 0) v.say("The sound could not be kept. Is the phone full?");
                            else { kept.add(e); if (v.topSheet() == PackSheet.this) v.open(new TrimSheet(id, t, -1)); }
                            v.invalidate();
                        }
                    });
                }
            });
        }
        v.invalidate();
    }

    // ---- a kit ----

    /** Picks one sound for every pad, a different choice each time. */
    private void makeKit() {
        if (busy) return;
        Project p = v.project();
        int drums = -1;
        if (p.tracks.length > 0 && v.track().drums()) drums = v.track;
        for (int i = 0; i < p.tracks.length && drums < 0; i++) if (p.tracks[i].drums()) drums = i;
        if (drums < 0 && p.tracks.length >= Project.MAX_TRACKS) { v.say("A song holds " + Project.MAX_TRACKS + " tracks"); return; }
        final int track = drums;
        final int[] want = {Drums.KICK, Drums.SNARE, Drums.CLAP, Drums.HAT, Drums.OPEN, Drums.PERC, Drums.PERC, Drums.TONAL};
        final Pack.Entry[] pick = new Pack.Entry[want.length];
        List<Pack.Entry> all = new ArrayList<>();
        for (Pack.Entry e : pack.entries) if (e.kind == Pack.AUDIO) all.add(e);
        Collections.shuffle(all, v.random);
        for (int i = 0; i < want.length; i++) for (Pack.Entry e : all) if (e.role == want[i]) { pick[i] = e; all.remove(e); break; }
        for (int i = 0; i < want.length; i++) if (pick[i] == null && !all.isEmpty()) pick[i] = all.remove(0);
        busy = true;
        wanted++;
        now = null;
        v.invalidate();
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                final int[] ids = new int[pick.length];
                final int[] roles = new int[pick.length];
                for (int i = 0; i < pick.length; i++) {
                    if (pick[i] == null) continue;
                    try {
                        Samples.Take t = pack.audio(v.getContext(), pick[i]);
                        if (t.end - t.start > 6 * Samples.SR) t.end = t.start + 6 * Samples.SR;
                        if (pick[i].role < 0) t.role = want[i];
                        ids[i] = v.s.library.add(t);
                        roles[i] = t.role;
                        if (ids[i] > 0) { tried.add(ids[i]); Drums.need(ids[i]); }
                    } catch (IOException | RuntimeException | OutOfMemoryError x) { android.util.Log.e("Monogrid", "kit", x); }
                }
                v.s.main.post(new Runnable() { @Override public void run() { busy = false; if (!closed) place(track, ids); v.invalidate(); } });
            }
        });
    }

    private void place(int t, int[] ids) {
        int n = 0;
        for (int id : ids) if (id > 0) n++;
        if (n == 0) { v.say("None of these files could be read"); return; }
        Project p = v.project();
        if (!changed) v.s.snapshot();
        changed = true;
        if (t < 0 || t >= p.tracks.length || !p.tracks[t].drums()) {
            Drums.load(p.addTrack(Project.DRUMS), 0);
            t = p.tracks.length - 1;
        }
        v.select(t, -1);
        Project.Track k = v.track();
        for (int i = 0; i < ids.length; i++) if (ids[i] > 0) System.arraycopy(new float[]{ids[i], 0.75f, 0.5f, 1, 0.5f, 0.5f, 0, 0}, 0, k.p, Params.pad(i, 0), Params.PAD_SIZE);
        k.patch = pack.name;
        v.s.prepare(p);
        v.s.touched();
        about = "A kit on " + k.name + ". Tap Make a kit again for another one.";
        now = null;
        SoundScreen.hear(v);
        v.invalidate();
    }
}
