package app.monogrid;

import java.io.IOException;
import java.util.List;
import java.util.Locale;

/** Every way to make a recording, and the recordings that are there already. */
final class RecordSheet extends Screen {
    static final int FROM = 1, NOTE = 2, CLIP = 3, LIVE = 4, MIC = 5, FILE = 6, KEY = 7, HOLD = 8, OWN = 9, STOP = 10;
    static final int[] SECONDS = {1, 2, 4, 8};
    private static final int EVERYTHING = -1, LEAST = Samples.SR / 20;

    /** Pad the recording is meant for, or -1. */
    private final int pad;
    /** Track to record, or -1 for all of them. */
    int from;
    int key = 60, hold = 1;
    private boolean working;
    private Take take;
    private float full = 520;

    RecordSheet(int pad) { this.pad = pad; }

    @Override String title() { return take != null ? "Recording" : "Record a sound"; }

    @Override String help() { return "record"; }

    @Override boolean scrolls() { return true; }

    @Override float height(float width) { return take != null ? 250 : full; }

    @Override void shown() {
        from = v.track;
        if (pad >= 0) for (int i = v.project().tracks.length - 1; i >= 0; i--) if (!v.project().tracks[i].drums()) from = i; // a pad wants something new
        key = v.project().tracks[from].role == Project.BASS ? 36 : 60;
    }

    /** Closing the sheet ends a recording and keeps it. */
    @Override void hidden() { if (take != null) take.stop = true; listen(v, null, 0, 0); }

    /** Plays a recording on its own, or stops it. */
    static void listen(StudioView v, Samples.Take t, int from, int to) {
        Engine.Audition a = v.s.engine.audition;
        if (t == null) { if (a != null) a.stop = true; return; }
        v.s.engine.audition = new Engine.Audition(t, from, to);
        v.host.wake();
        v.invalidate();
    }

    private Project.Track track() { return from < 0 || from >= v.project().tracks.length ? null : v.project().tracks[from]; }

    static String time(double seconds) { return seconds < 10 ? String.format(Locale.US, "%.1f s", seconds) : Math.round(seconds) + " s"; }

    // ---- drawing ----

    @Override void draw(Ui u, float l, float t, float r, float b) {
        if (take != null) { drawTake(u, l + 20, t, r - 20); return; }
        Project p = v.project();
        Look k = u.k;
        Ui.Scroll s = u.scroll("record sheet", l, t, r, b, r - l, full, -1);
        float top = t - s.y, y = top;
        if (working) {
            u.text("Working out the sound", (l + r) / 2, t + 60, Ui.HEAD, k.on, Ui.CENTRE);
            u.text("Faster than playing it, so this takes a moment only", (l + r) / 2, t + 88, Ui.NOTE, k.faint, Ui.CENTRE, r - l - 32);
            u.endScroll();
            return;
        }
        u.text("From this app", l + 20, y + 12, Ui.SMALL, k.faint, Ui.LEFT);
        y += 24;
        float w = 32 + u.chipWidth("Everything", "mixer") + 8;
        for (Project.Track x : p.tracks) w += u.chipWidth(x.name, Icons.track(x)) + 8;
        Ui.Scroll c = u.scroll("record from", l, y, r, y + 40, w, 40, -1);
        float x = l + 16 - c.x;
        for (int i = 0; i < p.tracks.length; i++) x = u.chip(FROM, i, x, y + 3, p.tracks[i].name, Icons.track(p.tracks[i]), i == from);
        u.chip(FROM, EVERYTHING, x, y + 3, "Everything", "mixer", from < 0);
        u.endScroll();
        y += 46;
        Project.Track q = track();
        if (q != null && !q.drums()) {
            y = u.row(NOTE, 0, l, y, r, "piano", "One note", "Becomes an instrument or a pad", "Record", false);
            u.text("Which", l + 56, y + 18, Ui.NOTE, k.faint, Ui.LEFT);
            u.iconButton(KEY, -1, l + 118, y + 18, "minus", false, true);
            u.text(NotesScreen.key(key), l + 152, y + 18, Ui.LABEL, k.on, Ui.CENTRE);
            u.iconButton(KEY, 1, l + 186, y + 18, "plus", false, true);
            y += 42;
            u.text("Held for", l + 56, y + 18, Ui.NOTE, k.faint, Ui.LEFT);
            x = l + 112;
            String[] n = new String[SECONDS.length];
            for (int i = 0; i < n.length; i++) n[i] = SECONDS[i] + " s";
            u.segments(HOLD, x, y, Math.min(r - 16, x + 220), n, hold);
            y += 48;
        }
        if (q != null) {
            Project.Clip clip = q.clips[v.scene];
            boolean fits = clip != null && Tape.seconds(p, clip) <= Samples.MOST;
            y = u.row(clip != null ? CLIP : -2, 0, l, y, r, "loop", "This clip, once round", clip == null ? "There is no clip in " + NotesScreen.scene(p, v.scene) + " yet"
                    : fits ? NotesScreen.scene(p, v.scene) + ", " + time(Tape.seconds(p, clip)) + ", loops without a gap" : "Too long: a minute is the most", fits ? "Record" : null, false);
        }
        y = u.row(LIVE, 0, l, y, r, "wave", "What plays now", from < 0 ? "All tracks, until you press stop" : q.name + ", until you press stop", "Record", false);
        u.text("From outside", l + 20, y + 22, Ui.SMALL, k.faint, Ui.LEFT);
        y += 36;
        y = u.row(MIC, 0, l, y, r, "mic", "Microphone", "Stays on this phone", "Record", false);
        y = u.row(FILE, 0, l, y, r, "folder", "Sound file", "WAV, MP3, M4A, FLAC or OGG", "Choose", false);
        List<Library.Item> own = v.s.library.sounds();
        u.text(own.isEmpty() ? "Your recordings appear here" : "Your recordings", l + 20, y + 22, Ui.SMALL, k.faint, Ui.LEFT);
        y += 36;
        for (Library.Item i : own) {
            if (y > t - 60 && y < b) u.row(OWN, i.id, l, y, r, "wave", i.name, time(i.seconds) + (Samples.uses(p, i.id) ? ", used in this song" : ""), null, false);
            y += 58;
        }
        u.endScroll();
        y = y - top + 12;
        if (Math.abs(y - full) > 0.5f) { full = y; v.postInvalidateOnAnimation(); }
    }

    private void drawTake(Ui u, float l, float t, float r) {
        Look k = u.k;
        float cx = (l + r) / 2, cy = t + 150, x = Math.min(1, take.level * 1.4f);
        int sec = take.length / Samples.SR;
        u.text(take.length == 0 ? "One moment" : "Listening", cx, t + 20, Ui.HEAD, k.on, Ui.CENTRE);
        u.text(String.format(Locale.US, "%d:%02d of 1:00", sec / 60, sec % 60), cx, t + 46, Ui.NOTE, k.faint, Ui.CENTRE);
        float w = Math.min(280, r - l);
        u.round(cx - w / 2, t + 70, cx + w / 2, t + 78, 4, k.highest);
        u.round(cx - w / 2, t + 70, cx - w / 2 + w * x, t + 78, 4, x > 0.97f ? k.error : k.primary);
        u.dot(cx, cy, 32, k.error);
        u.icon("stop", cx, cy, 26, k.onError);
        u.hit(STOP, 0, 0, cx - 44, cy - 44, cx + 44, cy + 56);
        u.text("Done", cx, cy + 50, Ui.SMALL, k.soft, Ui.CENTRE);
        v.postInvalidateOnAnimation();
    }

    // ---- touch ----

    @Override void tap(int id, final int a, int b, float x, float y) {
        if (working) return;
        final int t = from, s = v.scene;
        switch (id) {
            case FROM: from = a; if (track() != null) key = track().role == Project.BASS ? 36 : 60; break;
            case KEY: key = Project.range(key + a, 12, 108); break;
            case HOLD: hold = a; break;
            case NOTE: case CLIP: {
                if (track() == null || id == CLIP && (track().clips[s] == null || Tape.seconds(v.project(), track().clips[s]) > Samples.MOST)) return;
                final Project p = v.s.copy();
                final boolean note = id == NOTE;
                final String name = track().patch.isEmpty() ? track().name : track().patch;
                final String scene = NotesScreen.scene(p, s);
                working = true;
                make(new Maker() {
                    @Override public Samples.Take make() {
                        Wavetables.prepare();
                        Samples.need(p);
                        Samples.Take q = note ? Tape.note(p, t, key, SECONDS[hold]) : Tape.clip(p, t, s);
                        if (q != null) q.name = Library.name(note ? name + " " + NotesScreen.key(key) : p.tracks[t].name + ", " + scene);
                        return q;
                    }
                }, "There was nothing to hear");
                break;
            }
            case LIVE:
                v.closeSheets();
                v.startTape(from, pad);
                return;
            case MIC:
                v.host.withMicrophone(new Runnable() { @Override public void run() { listen(); } });
                break;
            case STOP: if (take != null) take.stop = true; break;
            case FILE:
                v.host.pick(StudioView.PICK_SOUND);
                break;
            case OWN:
                working = true;
                make(new Maker() { @Override public Samples.Take make() { return v.s.library.read(a); } }, a, "This recording could not be read");
                break;
            default:
        }
        v.invalidate();
    }

    /** Opens a recording that is already kept. */
    static void edit(final StudioView v, final int id) {
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                final Samples.Take t = v.s.library.read(id);
                v.s.main.post(new Runnable() { @Override public void run() { if (t == null) v.say("This recording could not be read"); else v.open(new TrimSheet(id, t, -1)); } });
            }
        });
    }

    /** Takes over a sound file. */
    void file(Maker m) { working = true; make(m, "This sound file could not be read"); v.invalidate(); }

    interface Maker { Samples.Take make() throws IOException; }

    private void make(Maker m, String sorry) { make(m, 0, sorry); }

    /** Makes a recording in the background, keeps it when it is new, and opens it. */
    private void make(final Maker m, final int id, final String sorry) {
        final RecordSheet me = this;
        final int pad = this.pad;
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                Samples.Take t = null;
                int n = id;
                String why = sorry;
                try {
                    t = m.make();
                    if (t != null && n == 0) n = v.s.library.add(t);
                    if (n == 0 && t != null) why = "There is no room for more recordings";
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    android.util.Log.e("Monogrid", "record", e);
                    t = null;
                    if (n != 0 || !(e instanceof IOException) || !why.startsWith("This")) why = "The recording could not be kept. Is the phone full?";
                }
                final Samples.Take done = n == 0 ? null : t;
                final int number = n;
                final String text = why;
                v.s.main.post(new Runnable() {
                    @Override public void run() {
                        working = false;
                        if (done == null) v.say(text);
                        else if (v.topSheet() == me) { v.closeSheet(); v.open(new TrimSheet(number, done, pad)); }
                        else if (id == 0) v.say("Kept in your recordings");
                        v.invalidate();
                    }
                });
            }
        });
    }

    // ---- microphone ----

    private void listen() {
        if (v.topSheet() != this) return;
        v.setPlaying(false);
        v.recorder.on = false;
        Hands h = ((PlayScreen) v.pages[StudioView.PLAY]).hands;
        if (h != null) h.release();
        take = new Take(Mic.find(v.getContext()));
        take.setPriority(Thread.MAX_PRIORITY);
        take.start();
        v.invalidate();
    }

    /** One recording from outside, on its own thread. */
    private final class Take extends Thread {
        final Mic mic;
        final float[] data = new float[Samples.MOST * Samples.SR];
        volatile int length;
        volatile float level;
        volatile boolean stop, failed;

        Take(Mic mic) { super("mic"); this.mic = mic; }

        @Override public void run() {
            boolean open = false;
            try {
                open = mic.open();
                failed = !open;
                float[] b = new float[960];
                while (open && !stop && length < data.length && v.seen()) {
                    int n = Math.min(mic.read(b, Math.min(b.length, data.length - length)), data.length - length);
                    if (n <= 0) { failed = length == 0; break; }
                    float top = 0;
                    for (int i = 0; i < n; i++) top = Math.max(top, Math.abs(b[i]));
                    System.arraycopy(b, 0, data, length, n);
                    length += n;
                    level = Math.max(top, level * 0.85f);
                }
            } catch (RuntimeException e) {
                failed = length == 0;
            } finally {
                if (open) mic.close();
                final Take me = this;
                v.s.main.post(new Runnable() { @Override public void run() { ended(me); } });
            }
        }
    }

    private void ended(final Take t) {
        if (t != take) return;
        take = null;
        if (t.failed) { v.say("The microphone is busy. Another app may be using it."); return; }
        if (t.length < LEAST) { v.say("That was too short"); return; }
        working = true;
        make(new Maker() {
            @Override public Samples.Take make() {
                Samples.Take q = new Samples.Take("Microphone", java.util.Arrays.copyOf(t.data, t.length), null);
                if (!Samples.loud(q)) return null;
                Samples.trim(q);
                double at = Samples.pitch(q);
                if (at == at) q.root = at;
                return q;
            }
        }, "Only silence came in. Is the microphone switched off for the whole phone?");
    }
}

/** One recording: which piece of it plays, its pitch, and where it goes. */
final class TrimSheet extends Screen {
    static final int PLAY = 1, NAME = 2, WAVE = 3, ROOT = 4, LOOP = 5, SILENCE = 6, REVERSE = 7, DELETE = 8, ROLE = 9, PAD = 10, KEYS = 11, FIND = 12, SHARE = 13, CHOP = 14;
    private static final String[] ROLES = {"Kick", "Snare", "Clap", "Hat", "Open hat", "Percussion", "Note or tone"};

    final int id;
    final Samples.Take take;
    private final int pad;
    private boolean changed, turned, gone;
    private int grip, base, points;
    private float width = 1, left, waveTop;
    private float[] picture;

    TrimSheet(int id, Samples.Take t, int pad) { this.id = id; take = t; this.pad = pad; }

    @Override String title() { return "Your recording"; }

    @Override String help() { return "record"; }

    @Override float height(float width) { return 400; }

    @Override void hidden() {
        RecordSheet.listen(v, null, 0, 0);
        keep();
    }

    /** Stores what was changed. */
    private void keep() {
        if (!changed || gone) return;
        final boolean sound = turned;
        final Samples.Take t = take.copy();
        changed = turned = false;
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                try { v.s.library.change(id, t, sound); } catch (IOException | RuntimeException | OutOfMemoryError e) { android.util.Log.e("Monogrid", "recording", e); }
                v.postInvalidate();
            }
        });
    }

    // ---- drawing ----

    @Override void draw(Ui u, float l, float t, float r, float b) {
        l += 20;
        r -= 20;
        Look k = u.k;
        Engine.Audition now = v.s.engine.audition;
        // Name.
        u.round(l, t, r, t + 44, 12, u.hot(NAME, 0, 0) ? k.highest : k.high);
        u.text(take.name, l + 14, t + 22, Ui.LABEL, k.on, Ui.LEFT, r - l - 54);
        u.icon("edit", r - 20, t + 22, 18, k.soft);
        u.hit(NAME, 0, 0, l, t, r, t + 44);
        t += 52;
        // The wave with its two handles.
        float h = 108, mid = t + h / 2;
        u.round(l, t, r, t + h, 12, k.surface);
        waveTop = t;
        left = l + 8;
        width = r - 8 - left;
        draw(u, t + 8, t + h - 8);
        float a = at(take.start), z = at(take.end);
        int shade = Look.fade(k.surface, 0.72f);
        u.round(l, t, a, t + h, 0, shade);
        u.round(z, t, r, t + h, 0, shade);
        if (take.loop) {
            float p = at(take.loopFrom), q = at(take.loopTo);
            u.round(p, t + h - 14, q, t + h - 4, 5, Look.fade(k.primary, 0.35f));
            u.round(p, t + h - 18, p + 3, t + h, 1, k.primary);
            u.round(q - 3, t + h - 18, q, t + h, 1, k.primary);
        }
        for (float x : new float[]{a, z}) { u.rule(x, t, x, t + h, k.on, 1.5f); u.round(x - 5, mid - 13, x + 5, mid + 13, 5, k.on); }
        if (now != null) { float x = at(now.at); u.rule(x, t + 4, x, t + h - 4, k.primary, 2); v.postInvalidateOnAnimation(); }
        u.dragArea(WAVE, 0, 0, l - 8, t, r + 8, t + h);
        t += h + 8;
        u.button(PLAY, 0, l, t, l + 96, t + 40, now != null ? "Stop" : "Listen", now != null ? "stop" : "play", Ui.TONAL, true);
        u.text(RecordSheet.time((take.end - take.start) / (double) Samples.SR), r, t + 12, Ui.LABEL, k.on, Ui.RIGHT);
        u.text("Drag the two handles", r, t + 30, Ui.TINY, k.faint, Ui.RIGHT, r - l - 110);
        t += 48;
        u.text("Sounds at", l, t + 14, Ui.BODY, k.on, Ui.LEFT);
        int cents = (int) Math.round((take.root - Math.rint(take.root)) * 100);
        u.text(cents == 0 ? "Its own key" : (cents > 0 ? "+" : "") + cents + " cents", l, t + 32, Ui.TINY, k.faint, Ui.LEFT, r - l - 190);
        u.chip(FIND, 0, r - 118 - u.chipWidth("Find", null), t + 6, "Find", null, false);
        u.iconButton(ROOT, -1, r - 96, t + 22, "minus", false, true);
        u.text(NotesScreen.key(key()), r - 58, t + 22, Ui.LABEL, k.on, Ui.CENTRE);
        u.iconButton(ROOT, 1, r - 20, t + 22, "plus", false, true);
        t += 46;
        u.text("Keep sounding while held", l, t + 14, Ui.BODY, k.on, Ui.LEFT, r - l - 56);
        u.text("The marked stretch goes round on the keys", l, t + 32, Ui.TINY, k.faint, Ui.LEFT, r - l - 56);
        u.toggle(LOOP, 0, r, t + 22, take.loop);
        t += 46;
        String[] acts = {"Chop onto pads", "Cut silence", "Backwards", "Acts as " + ROLES[take.role].toLowerCase(Locale.US), "Share", "Delete"};
        String[] icons = {"pads", null, null, null, "share", "trash"};
        int[] ids = {CHOP, SILENCE, REVERSE, ROLE, SHARE, DELETE};
        float w = 8;
        for (int i = 0; i < acts.length; i++) w += u.chipWidth(acts[i], icons[i]) + 8;
        Ui.Scroll s = u.scroll("trim acts", l - 20, t, r + 20, t + 40, w + 32, 40, -1);
        float x = l - s.x;
        for (int i = 0; i < acts.length; i++) x = u.chip(ids[i], 0, x, t + 3, acts[i], icons[i], false);
        u.endScroll();
        t += 46;
        float c = (l + r) / 2;
        u.button(KEYS, 0, l, t, c - 4, t + 40, "Play on keys", "piano", pad >= 0 ? Ui.TONAL : Ui.FILLED, true);
        u.button(PAD, 0, c + 4, t, r, t + 40, pad >= 0 ? "Put on pad " + (pad + 1) : "Put on a pad", "pads", pad >= 0 ? Ui.FILLED : Ui.TONAL, true);
    }

    private int key() { return (int) Math.rint(take.root); }

    private float at(int frame) { return left + width * frame / take.l.length; }

    /** Loudness along the recording, worked out once per width. */
    private void draw(Ui u, float t, float b) {
        int n = Math.max(1, (int) (width / 2.5f));
        if (picture == null || n != points) {
            points = n;
            picture = new float[n];
            for (int i = 0; i < n; i++) {
                int from = (int) ((long) take.l.length * i / n), to = (int) ((long) take.l.length * (i + 1) / n), skip = Math.max(1, (to - from) / 200);
                for (int j = from; j < to; j += skip) picture[i] = Math.max(picture[i], Math.abs(take.l[j]));
            }
        }
        float mid = (t + b) / 2, h = (b - t) / 2;
        int color = u.k.track(v.track);
        for (int i = 0; i < n; i++) { float q = Math.max(0.6f, picture[i] * h); u.round(left + i * 2.5f, mid - q, left + i * 2.5f + 1.6f, mid + q, 0.8f, color); }
    }

    // ---- touch ----

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (id != WAVE || finger > 0) return;
        if (phase == DOWN) {
            int[] at = {take.start, take.end, take.loopFrom, take.loopTo};
            boolean low = take.loop && y > waveTop + 76; // the loop has its own handles along the bottom
            grip = low ? Math.abs(x - at(at[2])) < Math.abs(x - at(at[3])) ? 2 : 3 : Math.abs(x - at(at[0])) < Math.abs(x - at(at[1])) ? 0 : 1;
            base = at[grip];
        } else if (Math.abs(dx) > 1) {
            int to = base + (int) (dx / width * take.l.length), n = take.l.length;
            if (grip == 0) take.start = Project.range(to, 0, take.end - 480);
            else if (grip == 1) take.end = Project.range(to, Math.min(n, take.start + 480), n);
            else if (grip == 2) take.loopFrom = Project.range(to, take.start, take.loopTo - 480);
            else take.loopTo = Project.range(to, Math.min(take.end, take.loopFrom + 480), take.end);
            take.loopFrom = Project.range(take.loopFrom, take.start, Math.max(take.start, take.end - 480));
            take.loopTo = Project.range(take.loopTo, take.loopFrom + 32, take.end);
            changed = true;
        }
        if (phase == UP && changed) RecordSheet.listen(v, take, take.start, take.end);
        v.invalidate();
    }

    private void edited() { changed = true; picture = null; v.invalidate(); }

    @Override void tap(int tap, int a, int b, float x, float y) {
        switch (tap) {
            case PLAY: if (v.s.engine.audition != null) RecordSheet.listen(v, null, 0, 0); else RecordSheet.listen(v, take, take.start, take.end); break;
            case NAME: v.host.ask("Name of the recording", take.name, new StudioView.Answer() { @Override public void text(String s) { take.name = Library.name(s); edited(); } }); break;
            case ROOT: take.root = Project.range(key() + a, 0, 127); edited(); break;
            case FIND: {
                double p = Samples.pitch(take);
                if (p == p) { take.root = p; edited(); v.say("It sounds at " + NotesScreen.key(key())); } else v.say("No clear pitch to hear in this one");
                break;
            }
            case LOOP:
                if (take.loop) take.loop = false;
                else {
                    int n = take.end - take.start;
                    Samples.findLoop(take, take.start + n / 3, take.end - n / 10);
                    take.check();
                }
                edited();
                break;
            case CHOP: RecordSheet.listen(v, null, 0, 0); v.open(new ChopSheet(take)); break;
            case SILENCE: Samples.trim(take); take.check(); edited(); break;
            case REVERSE: RecordSheet.listen(v, null, 0, 0); Samples.reverse(take); turned = true; edited(); RecordSheet.listen(v, take, take.start, take.end); break;
            case ROLE:
                v.choose("What it does in a beat", ROLES, null, null, take.role, new StudioView.Pick() { @Override public void picked(int i) { take.role = i; edited(); } });
                break;
            case SHARE: keep(); v.s.share(id); break;
            case DELETE: {
                gone = true;
                final Library lib = v.s.library;
                lib.remove(id);
                v.closeSheet();
                v.say(Samples.uses(v.project(), id) ? "Deleted. This song used it" : "Deleted " + take.name, "Undo", new Runnable() { @Override public void run() { lib.restore(id); v.s.prepare(v.project()); v.invalidate(); } });
                break;
            }
            case PAD: toPad(); break;
            case KEYS: toKeys(); break;
            default:
        }
    }

    private void toPad() {
        final Project p = v.project();
        int t = -1;
        for (int i = p.tracks.length - 1; i >= 0; i--) if (p.tracks[i].drums()) t = i;
        if (v.track().drums()) t = v.track;
        if (t < 0) { v.say("Add a drum track first: its pads can hold this"); return; }
        final int track = t;
        if (pad >= 0 && v.track().drums()) { place(track, pad); return; }
        String[] names = new String[Params.PADS], more = new String[Params.PADS], icons = new String[Params.PADS];
        for (int i = 0; i < names.length; i++) { int s = Drums.on(p.tracks[t], i); names[i] = "Pad " + (i + 1); more[i] = "Now: " + Drums.label(s); icons[i] = Drums.picture(s); }
        v.choose("Which pad of " + p.tracks[t].name + "?", names, more, icons, -1, new StudioView.Pick() { @Override public void picked(int i) { place(track, i); } });
    }

    private void place(final int track, final int pad) {
        keep();
        v.s.snapshot();
        float[] p = v.project().tracks[track].p;
        float[] fresh = {id, 0.75f, 0.5f, 1, 0.5f, 0.5f, 0, 0};
        System.arraycopy(fresh, 0, p, Params.pad(pad, 0), fresh.length);
        v.s.prepare(v.project());
        v.s.touched();
        v.closeSheets();
        v.select(track, -1);
        v.go(StudioView.TRACK);
        ((NotesScreen) v.pages[StudioView.NOTES]).row = pad;
        v.sayUndo("On pad " + (pad + 1) + " of " + v.project().tracks[track].name);
        then(new Runnable() { @Override public void run() { v.preview(track, pad, 0.9f); } });
    }

    /** Runs something once the recording is in memory. */
    private void then(final Runnable r) { v.s.work.execute(new Runnable() { @Override public void run() { v.s.main.post(r); } }); }

    private void toKeys() {
        final Project p = v.project();
        final boolean here = !v.track().drums(), room = p.tracks.length < Project.MAX_TRACKS;
        if (!here && !room) { v.say("Choose a synth track first, or remove a track"); return; }
        if (!here) { keys(true); return; }
        if (!room) { keys(false); return; }
        v.choose("Play it where?", new String[]{"On a new track", "On " + v.track().name}, new String[]{"Everything else stays as it is", "Its sound is replaced, its notes stay"},
                new String[]{"plus", Icons.track(v.track())}, -1, new StudioView.Pick() { @Override public void picked(int i) { keys(i == 0); } });
    }

    private void keys(boolean fresh) {
        keep();
        v.s.snapshot();
        final Project p = v.project();
        Project.Track t = fresh ? p.addTrack(Project.MELODY) : v.track();
        if (fresh) { t.name = take.name.length() > 16 ? take.name.substring(0, 16).trim() : take.name; v.select(p.tracks.length - 1, -1); }
        Samples.instrument(t, id, take.name);
        v.s.prepare(p);
        v.s.touched();
        v.closeSheets();
        v.go(StudioView.TRACK);
        v.sayUndo((fresh ? "New track: " : "On the keys: ") + take.name);
        final int track = v.track;
        then(new Runnable() { @Override public void run() { v.preview(track, key(), 0.9f); } });
    }
}
