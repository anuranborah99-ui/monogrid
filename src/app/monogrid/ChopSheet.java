package app.monogrid;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** Cuts a recording into slices and puts them on the pads of a drum track, with a clip that plays them in order. */
final class ChopSheet extends Screen {
    static final int HOW = 1, PARTS = 2, WAVE = 3, CLIP = 4, NEW = 5, HERE = 6;
    private static final int LEAST = Samples.SR / 25;

    private final Samples.Take take;
    private float[] mono, picture;
    private double[][] strikes;
    /** First frame of every slice, inside the recording. */
    int[] cuts = {0};
    private int parts = 8, how, held = -1, base, lit = -1;
    private boolean clip = true, working, ready;
    private float left, width = 1;
    private int points;

    ChopSheet(Samples.Take t) { take = t.copy(); }

    @Override String title() { return "Chop onto pads"; }

    @Override String help() { return "chop"; }

    @Override float height(float width) { return 372; }

    @Override void hidden() { RecordSheet.listen(v, null, 0, 0); }

    @Override void shown() {
        if (mono != null || working) return;
        working = true;
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                final float[] m = Arrays.copyOfRange(take.l, take.start, take.end);
                if (take.r != null) for (int i = 0; i < m.length; i++) m[i] = (m[i] + take.r[take.start + i]) * 0.5f;
                double[][] found;
                try { found = Hum.strikes(m); } catch (RuntimeException e) { found = new double[0][]; }
                final double[][] s = found;
                v.s.main.post(new Runnable() { @Override public void run() { mono = m; strikes = s; working = false; ready = true; cut(); v.invalidate(); } });
            }
        });
    }

    /** Places the cuts: at the clearest hits, or evenly. */
    private void cut() {
        lit = -1;
        int n = take.end - take.start;
        parts = Project.range(parts, 2, Math.max(2, Math.min(Params.PADS, n / LEAST)));
        List<Integer> at = new ArrayList<>();
        at.add(take.start);
        if (how == 0) {
            double[][] s = strikes.clone();
            Arrays.sort(s, new Comparator<double[]>() { @Override public int compare(double[] a, double[] b) { return Double.compare(b[1], a[1]); } });
            for (double[] x : s) {
                int f = take.start + (int) Math.max(0, (x[0] - 0.006) * Samples.SR);
                boolean near = f > take.end - LEAST;
                for (int c : at) near |= Math.abs(c - f) < LEAST;
                if (!near && at.size() < parts) at.add(f);
            }
        } else for (int i = 1; i < parts; i++) at.add(take.start + (int) ((long) n * i / parts));
        cuts = new int[at.size()];
        for (int i = 0; i < cuts.length; i++) cuts[i] = at.get(i);
        Arrays.sort(cuts);
    }

    private int end(int i) { return i + 1 < cuts.length ? cuts[i + 1] : take.end; }

    private float x(int frame) { return left + width * (frame - take.start) / Math.max(1, take.end - take.start); }

    private int drumTrack() {
        if (v.track().drums()) return v.track;
        for (int i = 0; i < v.project().tracks.length; i++) if (v.project().tracks[i].drums()) return i;
        return -1;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        l += 20;
        r -= 20;
        Look k = u.k;
        u.segments(HOW, l, t + 2, r - 130, new String[]{"By its hits", "Equal parts"}, how);
        u.iconButton(PARTS, -1, r - 100, t + 20, "minus", false, parts > 2);
        u.text("" + parts, r - 60, t + 20, Ui.LABEL, k.on, Ui.CENTRE);
        u.iconButton(PARTS, 1, r - 20, t + 20, "plus", false, parts < Params.PADS);
        t += 50;
        float h = 132;
        u.round(l, t, r, t + h, 12, k.surface);
        left = l + 8;
        width = r - 8 - left;
        if (!ready) u.text("Listening for hits", (l + r) / 2, t + h / 2, Ui.NOTE, k.faint, Ui.CENTRE);
        else {
            Engine.Audition now = v.s.engine.audition;
            for (int i = 0; i < cuts.length; i++) {
                float a = x(cuts[i]), z = x(end(i));
                if (i == lit && now != null || i % 2 == 1) u.round(a, t + 24, z, t + h, 0, i == lit && now != null ? Look.fade(k.primary, 0.25f) : Look.fade(k.high, 0.6f));
            }
            wave(u, t + 30, t + h - 6);
            for (int i = 0; i < cuts.length; i++) {
                float a = x(cuts[i]), z = x(end(i));
                if (i > 0) { u.rule(a, t + 4, a, t + h - 2, k.on, 1.5f); u.round(a - 5, t + h - 26, a + 5, t + h - 6, 5, k.on); }
                if (z - a > 12) u.text("" + (i + 1), (a + z) / 2, t + 14, Ui.SMALL, i == lit ? k.primary : k.soft, Ui.CENTRE);
            }
            if (now != null) { float p = x(now.at); u.rule(p, t + 24, p, t + h - 2, k.primary, 2); v.postInvalidateOnAnimation(); }
        }
        u.dragArea(WAVE, 0, 0, l - 8, t, r + 8, t + h);
        t += h + 8;
        u.text(how == 0 && ready && cuts.length < parts ? "Only " + cuts.length + (cuts.length == 1 ? " clear hit" : " clear hits") + " found. Try Equal parts for more" : "Tap a slice to hear it. Drag a line to move a cut", l, t + 8, Ui.NOTE, k.faint, Ui.LEFT, r - l);
        t += 28;
        u.text("Write a clip too", l, t + 12, Ui.BODY, k.on, Ui.LEFT, r - l - 56);
        u.text("Plays the slices in order, in time with the song", l, t + 30, Ui.TINY, k.faint, Ui.LEFT, r - l - 56);
        u.toggle(CLIP, 0, r, t + 20, clip);
        t += 52;
        int d = drumTrack();
        boolean room = v.project().tracks.length < Project.MAX_TRACKS, go = ready && !working;
        float c = d >= 0 ? (l + r) / 2 : r + 4;
        u.button(NEW, 0, l, t, c - 4, t + 42, working && ready ? "Working" : "New drum track", "plus", Ui.FILLED, go && room);
        if (d >= 0) u.button(HERE, 0, c + 4, t, r, t + 42, "On " + v.project().tracks[d].name, "pads", Ui.TONAL, go);
    }

    private void wave(Ui u, float t, float b) {
        int n = Math.max(1, (int) (width / 2.5f));
        if (picture == null || points != n) {
            points = n;
            picture = new float[n];
            for (int i = 0; i < n; i++) {
                int from = (int) ((long) mono.length * i / n), to = (int) ((long) mono.length * (i + 1) / n), skip = Math.max(1, (to - from) / 200);
                for (int j = from; j < to; j += skip) picture[i] = Math.max(picture[i], Math.abs(mono[j]));
            }
        }
        float mid = (t + b) / 2, h = (b - t) / 2;
        int color = u.k.track(v.track);
        for (int i = 0; i < n; i++) { float q = Math.max(0.6f, Math.min(1, picture[i]) * h); u.round(left + i * 2.5f, mid - q, left + i * 2.5f + 1.6f, mid + q, 0.8f, color); }
    }

    private int slice(float x) {
        int i = 0;
        while (i + 1 < cuts.length && x >= x(cuts[i + 1])) i++;
        return i;
    }

    private void hear(int i) { lit = i; RecordSheet.listen(v, take, cuts[i], end(i)); }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (id != WAVE || finger > 0 || !ready || working) return;
        if (phase == DOWN) {
            held = -1;
            float near = 18;
            for (int i = 1; i < cuts.length; i++) if (Math.abs(x - x(cuts[i])) < near) { near = Math.abs(x - x(cuts[i])); held = i; }
            if (held > 0) base = cuts[held];
        } else if (phase == MOVE && held > 0 && Math.abs(dx) > 1) {
            cuts[held] = Project.range(base + (int) (dx / width * (take.end - take.start)), cuts[held - 1] + 480, Math.max(cuts[held - 1] + 480, end(held) - 480));
        } else if (phase == UP && held > 0 && cuts[held] != base) hear(held);
        v.invalidate();
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (!ready || working) return;
        switch (id) {
            case HOW: how = a; cut(); break;
            case PARTS: parts = Project.range(parts + a, 2, Params.PADS); cut(); break;
            case WAVE: hear(slice(x)); break;
            case CLIP: clip = !clip; break;
            case NEW: make(-1); break;
            case HERE: make(drumTrack()); break;
            default:
        }
        v.invalidate();
    }

    /** A clip that plays the slices where they were in the recording, stretched to whole bars of the song. */
    static Project.Clip line(int[] cuts, int from, int to, int bpm) {
        double steps = (to - from) / (double) Samples.SR * bpm / 15;
        int n = 16;
        while (n < 64 && steps > n * 1.42) n *= 2;
        Project.Clip c = new Project.Clip(n);
        List<Project.Note> l = new ArrayList<>();
        int last = -1;
        for (int i = 0; i < cuts.length; i++) {
            int s = Math.max(last + 1, (int) Math.round((cuts[i] - from) / (double) (to - from) * n));
            if (s >= n) break;
            l.add(new Project.Note(s * Project.TICKS, Project.TICKS, i, 90));
            last = s;
        }
        c.set(l);
        return c;
    }

    private void make(final int track) {
        working = true;
        RecordSheet.listen(v, null, 0, 0);
        final int[] cut = cuts.clone(), ids = new int[cut.length];
        final Project song = v.project();
        final ChopSheet me = this;
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                String sorry = null;
                int set = UUID.randomUUID().hashCode() | 1;
                try {
                    for (int i = 0; i < cut.length && sorry == null; i++) {
                        int from = cut[i], to = end(i);
                        Samples.Take s = new Samples.Take(Library.name(take.name.length() > 34 ? take.name.substring(0, 34) : take.name) + " " + (i + 1),
                                Arrays.copyOfRange(take.l, from, to), take.r == null ? null : Arrays.copyOfRange(take.r, from, to));
                        s.set = set;
                        ids[i] = v.s.library.add(s);
                        if (ids[i] == 0) sorry = "There is no room for more recordings";
                    }
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    android.util.Log.e("Monogrid", "chop", e);
                    sorry = "The slices could not be kept. Is the phone full?";
                }
                if (sorry != null) for (int id : ids) if (id != 0) v.s.library.drop(id);
                final String why = sorry;
                v.s.main.post(new Runnable() { @Override public void run() { working = false; if (why != null) v.say(why); else if (v.project() == song && v.topSheet() == me) place(track, cut, ids); else v.say("The slices are in your recordings"); v.invalidate(); } });
            }
        });
    }

    private void place(int t, int[] cut, int[] ids) {
        Project p = v.project();
        boolean fresh = t < 0;
        if (fresh && p.tracks.length >= Project.MAX_TRACKS || !fresh && (t >= p.tracks.length || !p.tracks[t].drums())) { v.say("The slices are in your recordings"); return; }
        v.s.snapshot();
        if (fresh) {
            Project.Track k = p.addTrack(Project.DRUMS);
            Drums.load(k, 0);
            k.name = take.name.length() > 16 ? take.name.substring(0, 16).trim() : take.name;
            k.patch = "Slices";
            t = p.tracks.length - 1;
        }
        final Project.Track k = p.tracks[t];
        for (int i = 0; i < ids.length; i++) System.arraycopy(new float[]{ids[i], 0.75f, 0.5f, 1, 0.5f, 0.5f, 0, 0}, 0, k.p, Params.pad(i, 0), Params.PAD_SIZE);
        k.off = 0;
        int scene = v.scene;
        boolean kept = false;
        if (clip) {
            for (int i = 0; i < Project.SCENES && k.clips[scene] != null; i++) scene = (scene + 1) % Project.SCENES;
            if (k.clips[scene] == null) { k.clips[scene] = line(cut, take.start, take.end, p.bpm); kept = true; } else scene = v.scene;
        } else if (fresh) k.clips[scene] = new Project.Clip(16);
        v.s.prepare(p);
        v.s.touched();
        v.closeSheets();
        v.select(t, scene);
        v.go(StudioView.TRACK);
        ((NotesScreen) v.pages[StudioView.NOTES]).row = 0;
        if (kept && v.playing() && !v.s.engine.song) v.s.engine.launch(t, scene);
        v.sayUndo(ids.length + " slices on the pads of " + k.name);
    }
}
