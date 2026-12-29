package app.monogrid;

import android.os.SystemClock;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Hum a tune or speak a beat, see what was understood, and build a song from it. */
final class HumSheet extends Screen {
    static final int SETUP = 0, RECORD = 1, WORK = 2, TUNE = 3, BEAT = 4, SORRY = 5;
    static final int KIND = 1, FOLLOW = 2, BPM = 3, START = 4, STOP = 5, AGAIN = 6, HEAR = 7, HALF = 8, DOUBLE = 9, KEY = 10, UP = 11, STYLE = 12, BUILD = 13, HERE = 14, VOICE = 15, TIME = 16, WHO = 17;
    private static final int SR = Synth.SR, MOST = 30, CHUNK = 960;

    int state = SETUP;
    boolean beat, follow;
    int bpm, style = -1, octave;
    /** The octave it was moved to by itself. */
    private int home;
    /** Notes where they were sung and with their slides, or put on the beat. */
    boolean exact = true;
    /** The tune is shared between two instruments. */
    boolean many = true;
    /** The song that is heard is the one that will be built. */
    private long seed;
    private String sorry = "", why = "";
    private Take take;
    private float[] sound;
    private int soundLength;
    Hum.Tune tune;
    Project.Clip hits;
    private int hitTrack = -1, hitBpm;

    @Override String title() { return state == TUNE ? "Your tune" : state == BEAT ? "Your beat" : "Hum a song"; }

    @Override float height(float width) {
        if (side(width - 40)) return state == TUNE ? 254 : 244;
        switch (state) {
            case TUNE: return 440;
            case BEAT: return 366;
            default: return 356;
        }
    }

    /** Low, wide screens: controls on the left, the main button on the right, so nothing has to be scrolled for. */
    private boolean side(float w) { return v.wide() && w >= 440; }

    @Override void shown() {
        bpm = v.project().bpm;
        Hands h = ((PlayScreen) v.pages[StudioView.PLAY]).hands;
        if (h != null) h.release(); // held notes would sing into the microphone
    }

    @Override void hidden() {
        endTake();
        quiet();
        sound = null;
    }

    private void endTake() { if (take != null) { take.cancelled = true; take.stop = true; take = null; } }

    // ---- recording ----

    /** One recording, on its own thread. It lives in memory only. */
    private final class Take extends Thread {
        final Mic mic;
        /** Tempo to follow, or 0. */
        final int bpm;
        final boolean pitched;
        volatile boolean stop, cancelled, failed;
        final float[] data;
        volatile int length;
        /** Samples before the first beat counts, and the clock time that belongs to sample {@code first}. */
        volatile int first;
        volatile long firstAt;
        /** One entry per chunk of 20 ms: loudness 0 to 1, and pitch in MIDI or NaN. */
        final float[] level, pitch;
        volatile int chunks;
        boolean anything;

        Take(Mic mic, int bpm, boolean pitched) {
            super("hum");
            this.mic = mic;
            this.bpm = bpm;
            this.pitched = pitched;
            data = new float[(MOST + 7) * SR];
            level = new float[data.length / CHUNK + 1];
            pitch = new float[level.length];
        }

        int origin() { return bpm == 0 ? 0 : first + (int) (4L * 60 * SR / bpm); }

        /** Milliseconds since recording began. */
        long time() { return firstAt == 0 ? 0 : SystemClock.uptimeMillis() - firstAt; }

        @Override public void run() {
            boolean open = false;
            try {
                open = mic.open();
                if (!open) { failed = true; return; }
                float[] b = new float[CHUNK];
                int have = 0;
                while (!stop) {
                    int n = mic.read(b, CHUNK - have);
                    if (n <= 0) { failed = length == 0; break; }
                    int at = length;
                    for (int i = 0; i < n && at + i < data.length; i++) { data[at + i] = b[i]; anything |= b[i] != 0; }
                    length = Math.min(data.length, at + n);
                    if (firstAt == 0) { first = length; firstAt = SystemClock.uptimeMillis(); }
                    have += n;
                    if (have >= CHUNK) {
                        have = 0;
                        int k = chunks;
                        if (k < level.length) {
                            level[k] = Hum.level(data, length - CHUNK, length);
                            pitch[k] = pitched && level[k] > 0.12f ? pitch(data, length) : Float.NaN;
                            chunks = k + 1;
                        }
                    }
                    if (length >= origin() + MOST * SR || length >= data.length || !v.seen()) break;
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

    /** Quick pitch of the last moment, only for the line on the screen. NaN when there is none. */
    static float pitch(float[] x, int end) {
        int n = 300, by = 6, from = end - n * by;
        if (from < 0) return Float.NaN;
        float[] y = new float[n];
        for (int i = 0; i < n; i++) { float s = 0; for (int k = 0; k < by; k++) s += x[from + i * by + k]; y[i] = s; }
        double top = 0;
        double[] fit = new double[112];
        for (int lag = 9; lag < fit.length; lag++) {
            double a = 0, p = 1e-9, q = 1e-9;
            for (int i = 0; i + lag < n; i++) { a += y[i] * y[i + lag]; p += y[i] * y[i]; q += y[i + lag] * y[i + lag]; }
            fit[lag] = a / Math.sqrt(p * q);
            top = Math.max(top, fit[lag]);
        }
        if (top < 0.75) return Float.NaN;
        for (int lag = 10; lag + 1 < fit.length; lag++) { // the first good peak is the pitch, later ones are whole octaves below
            if (fit[lag] < top * 0.92 || fit[lag] < fit[lag - 1] || fit[lag] < fit[lag + 1]) continue;
            double a = fit[lag - 1], b = fit[lag], c = fit[lag + 1], d = a - 2 * b + c, fine = d == 0 ? 0 : 0.5 * (a - c) / d;
            return (float) (69 + 12 * Math.log(SR / (double) by / (lag + fine) / 440) / Math.log(2));
        }
        return Float.NaN;
    }

    private void begin() {
        quiet();
        v.setPlaying(false);
        v.recorder.on = false;
        endTake();
        take = new Take(Mic.find(v.getContext()), follow ? bpm : 0, !beat);
        state = RECORD;
        take.setPriority(Thread.MAX_PRIORITY);
        take.start();
        v.invalidate();
    }

    private void sorry(String what, String then) { sorry = what; why = then; state = SORRY; v.invalidate(); }

    private void ended(Take t) {
        if (t != take || t.cancelled) return;
        take = null;
        if (t.failed) { sorry("The microphone is busy", "Another app may be using it. Close that app and try again."); return; }
        if (t.length > 0 && !t.anything) { sorry("Only silence came in", "Check that the microphone is allowed for this app and not switched off for the whole phone."); return; }
        int from = t.origin(), n = t.length - from;
        if (n < SR / 2) { sorry("That was too short", "Hum for a few seconds. Two to eight bars work best."); return; }
        sound = Arrays.copyOfRange(t.data, from, t.length);
        soundLength = n;
        listen(t.bpm);
    }

    /** Works out notes or hits in the background. */
    private void listen(final int bpm) {
        state = WORK;
        v.invalidate();
        final float[] x = sound;
        final int n = soundLength;
        final boolean drums = beat;
        final int track = drums ? drumTrack() : -1;
        final Project.Track kit = track < 0 ? spare() : v.project().tracks[track];
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                Hum.Tune t = null;
                Project.Clip c = null;
                int tempo = bpm;
                try {
                    if (drums) { if (tempo == 0) tempo = Hum.beatBpm(x, n); if (tempo > 0) c = Hum.beat(x, n, tempo, kit); }
                    else t = Hum.listen(x, n, bpm);
                } catch (RuntimeException e) { android.util.Log.e("Monogrid", "hum", e); }
                final Hum.Tune tune = t;
                final Project.Clip clip = c;
                final int found = tempo;
                v.s.main.post(new Runnable() {
                    @Override public void run() {
                        if (state != WORK || sound != x) return; // closed or started again meanwhile
                        if (drums) heardBeat(clip, found, track); else heardTune(tune);
                        v.invalidate();
                    }
                });
            }
        });
    }

    private void heardTune(Hum.Tune t) {
        if (t == null || t.notes.length == 0) { sorry("No tune was heard", "Hum or sing \"doo doo doo\" close to the phone, one clear note after another."); return; }
        tune = t;
        seed = System.nanoTime() & 0xFFFFFFF;
        octave = 0;
        double sum = 0;
        for (Project.Note n : t.notes) sum += n.key;
        double mean = sum / t.notes.length;
        while (mean + octave * 12 < 59) octave++;
        while (mean + octave * 12 > 78) octave--;
        home = octave;
        state = TUNE;
        suggest(t.bpm);
    }

    private void heardBeat(Project.Clip c, int tempo, int track) {
        if (c == null || c.notes.length < 2) { sorry("No beat was heard", "Try \"boom\" for the kick, \"kah\" for the snare and \"ts\" for the hat."); return; }
        hits = c;
        hitBpm = tempo;
        hitTrack = track;
        state = BEAT;
        suggest(tempo);
    }

    /** A style that is at home at this tempo. The open song's own style wins when it is close enough. */
    private void suggest(int tempo) {
        if (style >= 0) return;
        double off = Math.abs(Math.log(v.project().bpm / (double) tempo) / Math.log(2));
        style = off < 0.12 || Math.abs(off - 1) < 0.12 ? Project.range(v.project().style, 0, Styles.NAMES.length - 1)
                : tempo < 70 ? Maker.AMBIENT : tempo < 96 ? Maker.LOFI : tempo < 117 ? Maker.SYNTHWAVE : tempo < 129 ? Maker.DEEP : tempo < 141 ? Maker.TRANCE
                : tempo < 160 ? Maker.TRAP : Maker.DNB;
    }

    // ---- drawing ----

    @Override void draw(Ui u, float l, float t, float r, float b) {
        l += 20;
        r -= 20;
        switch (state) {
            case RECORD: drawTake(u, l, t, r); break;
            case WORK: drawWork(u, l, t, r); break;
            case TUNE: drawTune(u, l, t, r); break;
            case BEAT: drawBeat(u, l, t, r); break;
            case SORRY: drawSorry(u, l, t, r); break;
            default: drawSetup(u, l, t, r);
        }
    }

    private void drawSetup(Ui u, float l, float t, float r) {
        Look k = u.k;
        boolean side = side(r - l);
        float mid = (l + r) / 2, cx = mid, end = r;
        if (side) { r = l + (r - l) * 0.64f; cx = (l + r) / 2; }
        u.segments(KIND, l, t + 2, r, new String[]{"Tune", "Beat"}, beat ? 1 : 0);
        float y = u.paragraph(beat ? "Say a beat: boom for the kick, kah for the snare, ts for the hat." : "Hum, sing or whistle a tune. It becomes notes, and the notes become a song.",
                l, t + 52, r - l, Ui.BODY, k.soft);
        y = t + 104;
        u.text("Follow a tempo", l, y + 12, Ui.BODY, k.on, Ui.LEFT);
        u.text(follow ? "Four silent counts, then start" : "Off: the tempo is found for you", l, y + 31, Ui.NOTE, k.faint, Ui.LEFT, r - l - 60);
        u.toggle(FOLLOW, 0, r, y + 21, follow);
        y += 50;
        if (follow) {
            u.iconButton(BPM, -1, cx - 62, y + 20, "minus", false, true);
            u.text("" + bpm, cx, y + 13, Ui.HEAD, k.on, Ui.CENTRE);
            u.text("beats per minute", cx, y + 31, Ui.TINY, k.faint, Ui.CENTRE);
            u.iconButton(BPM, 1, cx + 62, y + 20, "plus", false, true);
        }
        y = t + (side ? 78 : 246);
        if (side) cx = (r + end) / 2 + 8;
        boolean down = u.hot(START, 0, 0);
        u.dot(cx, y, 32, down ? Look.mix(k.primary, k.onPrimary, 0.12f) : k.primary);
        u.icon("mic", cx, y, 28, k.onPrimary);
        u.hit(START, 0, 0, cx - 44, y - 40, cx + 44, y + 56);
        u.text("Start", cx, y + 46, Ui.SMALL, k.soft, Ui.CENTRE);
        u.text("Your voice is not saved or sent", mid, t + (side ? 220 : 326), Ui.NOTE, k.faint, Ui.CENTRE, end - l);
    }

    private void drawTake(Ui u, float l, float t, float r) {
        Look k = u.k;
        Take q = take;
        if (q == null) return;
        boolean side = side(r - l);
        float end = r;
        if (side) r = l + (r - l) * 0.72f;
        float cx = (l + r) / 2;
        long time = q.time();
        String big = q.firstAt == 0 ? "One moment" : beat ? "Say your beat" : "Hum your tune", small = null;
        long spent = time;
        if (q.bpm > 0 && q.firstAt != 0) {
            double beats = time * q.bpm / 60000.0;
            int now = (int) beats;
            spent = Math.max(0, (long) (time - 4 * 60000.0 / q.bpm));
            if (now < 4) big = now == 3 ? "Ready" : "Counting in";
            for (int i = 0; i < 4; i++) { // the silent metronome
                boolean on = i == now % 4;
                float light = on ? 1 - (float) (beats - now) * 0.6f : 0;
                u.dot(cx + (i - 1.5f) * 34, t + 52, on ? 9 : 6, Look.mix(k.highest, now < 4 ? k.soft : k.primary, light));
                if (now < 4) u.text("" + (i + 1), cx + (i - 1.5f) * 34, t + 72, Ui.TINY, on ? k.on : k.faint, Ui.CENTRE);
            }
        } else small = "Stop when you are done";
        u.text(big, cx, t + 18, Ui.HEAD, k.on, Ui.CENTRE);
        if (small != null) u.text(small, cx, t + 48, Ui.NOTE, k.faint, Ui.CENTRE);

        // The last five seconds: loudness as bars, the pitch as a line through them.
        float top = t + 86, foot = t + 200;
        u.round(l, top, r, foot, 12, k.container);
        int n = q.chunks, seen = 250, step = 5;
        float w = (r - l - 16) / (seen / step), mid = (top + foot) / 2;
        for (int i = 0; i < seen / step; i++) {
            int to = n - n % step - (seen / step - 1 - i) * step;
            float loud = 0;
            for (int c = to - step; c < to; c++) if (c >= 0) loud = Math.max(loud, q.level[c]);
            float h = Math.max(1, loud * loud * (foot - top - 20) / 2), x = l + 8 + i * w;
            u.round(x + 1, mid - h, x + w - 1, mid + h, 2, to <= 0 ? k.highest : beat ? Look.mix(k.highest, k.primary, loud) : k.highest);
        }
        if (!beat) {
            float low = 200, high = 0;
            for (int c = Math.max(0, n - seen); c < n; c++) if (q.pitch[c] == q.pitch[c]) { low = Math.min(low, q.pitch[c]); high = Math.max(high, q.pitch[c]); }
            float centre = (low + high) / 2, half = Math.max(7, (high - low) / 2 + 1), px = 0, py = 0;
            boolean joined = false;
            for (int c = Math.max(0, n - seen); c < n; c++) {
                float m = q.pitch[c];
                if (m != m) { joined = false; continue; }
                float x = r - 8 - (n - c) * (r - l - 16) / seen, y = mid - (m - centre) / half * (foot - top - 24) / 2;
                if (joined && Math.abs(y - py) < 40) u.rule(px, py, x, y, k.primary, 3); else u.dot(x, y, 1.5f, k.primary);
                px = x;
                py = y;
                joined = true;
            }
        }
        int sec = (int) (spent / 1000);
        u.text(String.format(Locale.US, "0:%02d of 0:%02d", Math.min(MOST, sec), MOST), cx, foot + 18, Ui.NOTE, k.soft, Ui.CENTRE);
        if (side) cx = (r + end) / 2 + 8;
        float y = t + (side ? 110 : 270), ring = n == 0 ? 0 : q.level[n - 1];
        u.dot(cx, y, 32 + 10 * ring, Look.fade(k.error, 0.25f));
        u.dot(cx, y, 32, k.error);
        u.icon("stop", cx, y, 26, k.onError);
        u.hit(STOP, 0, 0, cx - 44, y - 44, cx + 44, y + 56);
        u.text("Done", cx, y + 52, Ui.SMALL, k.soft, Ui.CENTRE);
        v.postInvalidateOnAnimation();
    }

    private void drawWork(Ui u, float l, float t, float r) {
        float cx = (l + r) / 2, w = 160, p = u.now % 1400 / 1400f, a = cx - w / 2 + w * Math.max(0, p * 1.4f - 0.4f), z = cx - w / 2 + w * Math.min(1, p * 1.4f);
        u.text(beat ? "Finding the beat" : "Finding the notes", cx, t + 130, Ui.HEAD, u.k.on, Ui.CENTRE);
        u.round(cx - w / 2, t + 160, cx + w / 2, t + 164, 2, u.k.highest);
        u.round(a, t + 160, z, t + 164, 2, u.k.primary);
        v.postInvalidateOnAnimation();
    }

    private void drawSorry(Ui u, float l, float t, float r) {
        float cx = (l + r) / 2, y = t + 116;
        u.dot(cx, t + 54, 28, u.k.high);
        u.icon("mic", cx, t + 54, 26, u.k.soft);
        u.text(sorry, cx, t + 104, Ui.HEAD, u.k.on, Ui.CENTRE);
        for (String s : u.wrap(why, Math.min(300, r - l), Ui.BODY)) { y += 20; u.text(s, cx, y, Ui.BODY, u.k.soft, Ui.CENTRE); }
        float at = t + (side(r - l) ? 184 : 230);
        u.button(AGAIN, 0, cx - 70, at, cx + 70, at + 40, "Try again", null, Ui.TONAL, true);
    }

    static String keyName(int key, int scale) { return Theory.KEYS[key] + " " + Theory.SCALE_NAMES[scale].toLowerCase(Locale.US); }

    /** Notes as blocks, with a play button in the corner. */
    private void notes(Ui u, float l, float t, float r, float b, Project.Note[] notes, int steps, boolean drums) {
        Look k = u.k;
        u.round(l, t, r, b, 12, k.container);
        float x0 = l + 60, w = r - 12 - x0, len = steps * Project.TICKS;
        int low = 127, high = 0, used = 0;
        for (Project.Note n : notes) { low = Math.min(low, n.key); high = Math.max(high, n.key); if (n.key < 8) used |= 1 << n.key; }
        for (int bar = 0; bar < steps / 16; bar++) u.rule(x0 + w * bar * Project.BAR / len, t + 10, x0 + w * bar * Project.BAR / len, b - 10, k.highest, 1);
        double now = place();
        int span = drums ? Integer.bitCount(used) : Math.max(7, high - low + 1);
        float h = Math.min(drums ? 14 : 10, (b - t - 24) / span), y0 = (t + b) / 2 + h * (drums ? span : high - low + 1) / 2;
        for (Project.Note n : notes) {
            int row = drums ? Integer.bitCount(used & (1 << n.key) - 1) : n.key - low;
            float x = x0 + w * n.at / len, z = drums ? x + Math.max(4, w / steps - 1) : x + Math.max(4, w * n.len / len - 1.5f), y = y0 - row * h;
            boolean on = now >= n.at && now < n.at + Math.max(24, n.len);
            u.round(x, y - h + 1, Math.min(z, r - 8), y - 1, 3, on ? k.on : n.curve != null ? Look.mix(k.container, k.primary, 0.55f) : k.primary);
        }
        // The voice itself, as a line through its notes.
        for (Project.Note n : notes) if (n.curve != null) {
            float x = x0 + w * n.at / len, z = Math.min(r - 8, x + w * n.len / len), y = y0 - (n.key - low + 0.5f) * h;
            int m = Math.max(1, Math.min(n.curve.length - 1, Math.round((z - x) / 3)));
            for (int i = 0; i < m; i++) {
                float a = Project.Note.FINE * n.curve[i * (n.curve.length - 1) / m], b2 = Project.Note.FINE * n.curve[(i + 1) * (n.curve.length - 1) / m];
                u.rule(x + (z - x) * i / m, Math.max(t + 5, Math.min(b - 5, y - a * h)), x + (z - x) * (i + 1) / m, Math.max(t + 5, Math.min(b - 5, y - b2 * h)), k.on, 1.5f);
            }
        }
        if (now >= 0) { float x = x0 + w * (float) Math.min(1, now / len); u.rule(x, t + 6, x, b - 6, k.on, 1.5f); }
        float mid = (t + b) / 2;
        if (drums) {
            u.round(l + 10, mid - 19, l + 48, mid + 19, playFrom != 0 ? 10 : 19, k.second);
            u.icon(playFrom != 0 ? "stop" : "play", l + 29, mid, 20, k.onSecond);
            u.hit(HEAR, 0, 0, l, t, l + 56, b);
            return;
        }
        // The notes and the voice, one above the other, to compare them.
        for (int i = 0; i < 2; i++) {
            boolean on = sample != null && voice == (i == 1);
            float y = i == 0 ? mid - 24 : mid + 24;
            u.round(l + 11, y - 18, l + 47, y + 18, on ? 10 : 18, i == 0 ? k.second : k.high);
            u.icon(on ? "stop" : i == 0 ? "play" : "mic", l + 29, y, 18, i == 0 ? k.onSecond : k.soft);
            u.hit(i == 0 ? HEAR : VOICE, 0, 0, l, i == 0 ? t : mid, l + 56, i == 0 ? mid : b);
        }
    }

    private float styles(Ui u, float l, float t, float r) {
        Look k = u.k;
        u.round(l, t, r, t + 54, 12, u.hot(STYLE, 0, 0) ? k.highest : k.high);
        u.icon(Styles.PICTURES[style], l + 26, t + 27, 22, k.soft);
        u.text(Styles.NAMES[style], l + 50, t + 18, Ui.LABEL, k.on, Ui.LEFT, r - l - 90);
        u.text(Styles.ABOUT[style], l + 50, t + 37, Ui.NOTE, k.faint, Ui.LEFT, r - l - 90);
        u.icon("down", r - 20, t + 27, 18, k.soft);
        u.hit(STYLE, 0, 0, l, t, r, t + 54);
        return t + 54;
    }

    private float speed(Ui u, float x, float t, int bpm) {
        x = u.chip(HALF, 0, x, t, "Half", null, false);
        u.text("" + bpm, x + 12, t + 10, Ui.SMALL, u.k.on, Ui.CENTRE);
        u.text("tempo", x + 12, t + 24, Ui.TINY, u.k.faint, Ui.CENTRE);
        return u.chip(DOUBLE, 0, x + 32, t, "Double", null, false);
    }

    private void drawTune(Ui u, float l, float t, float r) {
        Look k = u.k;
        boolean side = side(r - l);
        float end = r, top = t;
        if (side) r = l + (r - l) * 0.56f;
        notes(u, l, t, r, t + 104, shownNotes(), tune.steps, false);
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < tune.chords.length && i < 8; i++) s.append(i == 0 ? "" : "  ").append(Theory.name(tune.chords[i]));
        u.text(tune.sure < 0.35f ? "Not quite sure about this one. Correct it here, or try again" : (exact && tune.match > 0 ? "Follows " + Math.round(tune.match * 100) + "% of your hum. " : "") + "Chords: " + s, l, t + 120, Ui.NOTE, k.soft, Ui.LEFT, r - l);
        // Key, octave and tempo, in case the guess was wrong.
        float y = t + 138, x = l, w = u.width(keyName(tune.key, tune.scale), Ui.SMALL);
        u.text("Wrong tempo?", l, y + 16, Ui.NOTE, k.faint, Ui.LEFT);
        speed(u, r - speedWidth(u), y, tune.bpm);
        y += 42;
        u.outline(x, y, x + w + 38, y + 32, 8, k.line, 1);
        u.text(keyName(tune.key, tune.scale), x + 12, y + 16, Ui.SMALL, k.soft, Ui.LEFT);
        u.icon("down", x + w + 23, y + 16, 14, k.soft);
        u.hit(KEY, 0, 0, x, y - 5, x + w + 38, y + 37);
        u.outline(r - 134, y, r, y + 32, 8, k.line, 1);
        u.icon("minus", r - 117, y + 16, 16, k.soft);
        u.icon("plus", r - 17, y + 16, 16, k.soft);
        u.text(octave == 0 ? "As hummed" : "Octave " + (octave > 0 ? "+" : "") + octave, r - 67, y + 16, Ui.SMALL, k.soft, Ui.CENTRE, 76);
        u.hit(UP, -1, 0, r - 136, y - 5, r - 67, y + 37);
        u.hit(UP, 1, 0, r - 67, y - 5, r + 4, y + 37);
        if (side) { l = r + 20; r = end; y = top - 42; }
        y += 42;
        float half = (r - l - 10) / 2;
        u.segments(TIME, l, y, l + half, new String[]{"As sung", "On beat"}, exact ? 0 : 1);
        u.segments(WHO, r - half, y, r, new String[]{"Solo", "Band"}, many ? 1 : 0);
        y = styles(u, l, y + 46, r) + 12;
        actions(u, l, y, r, "Build a song", side ? "Use as melody" : "Use as melody here");
    }

    private float speedWidth(Ui u) { return u.chipWidth("Half", null) + u.chipWidth("Double", null) + 40; }

    /** The main step on its own line, the others below. */
    private void actions(Ui u, float l, float t, float r, String main, String here) {
        u.button(BUILD, 0, l, t, r, t + 40, main, null, Ui.FILLED, true);
        float w = u.width("Try again", Ui.LABEL) + 28;
        u.button(HERE, 0, l, t + 48, r - w - 8, t + 88, here, null, Ui.TONAL, true);
        u.button(AGAIN, 0, r - w, t + 48, r, t + 88, "Try again", null, Ui.PLAIN, true);
    }

    private void drawBeat(Ui u, float l, float t, float r) {
        boolean side = side(r - l);
        float end = r;
        if (side) r = l + (r - l) * 0.56f;
        notes(u, l, t, r, t + 104, hits.notes, hits.steps, true);
        int bars = hits.steps / 16;
        u.text(bars == 1 ? "One bar" : bars + " bars", l, t + 120, Ui.NOTE, u.k.soft, Ui.LEFT);
        u.text("Wrong tempo?", l, t + 154, Ui.NOTE, u.k.faint, Ui.LEFT);
        speed(u, r - speedWidth(u), t + 138, hitBpm);
        if (side) { l = r + 20; r = end; }
        float y = styles(u, l, side ? t : t + 188, r) + 16;
        actions(u, l, y, r, "Build a song around it", "Use on drums");
    }

    // ---- hearing it back ----

    private long playFrom;
    private boolean[] begun, over;
    private int playTrack = -1;

    private int tempo() { return state == BEAT ? hitBpm : tune.bpm; }

    /** What sounds now, and whether it is the recorded voice. */
    private Engine.Audition sample;
    private boolean voice;
    private Preview preview;

    /** Ticks a minute of the tune shown. */
    private double ticks() { return tempo() * 4.0 * Project.TICKS; }

    /** Where playing is, in ticks, or -1. */
    private double place() {
        if (state == BEAT) return playFrom == 0 ? -1 : (SystemClock.uptimeMillis() - playFrom) * ticks() / 60000;
        Engine.Audition a = sample;
        if (a == null) return -1;
        if (v.s.engine.audition != a) { sample = null; return -1; }
        v.postInvalidateOnAnimation();
        double at = (a.at / (double) SR - (voice ? tune.from : 0)) * ticks() / 60 - (voice ? 0 : tune.pickup);
        return at < 0 && tune.pickup > 0 ? at + tune.steps * Project.TICKS : at;
    }

    /** Plays the tune the way it will be used, while the rest of it is still being worked out. */
    private static final class Preview extends Thread {
        private final Hum.Tune t;
        private final int style;
        private final long seed;
        private final boolean many;
        final Engine.Audition out;
        volatile boolean stop;

        Preview(Hum.Tune t, int style, long seed, boolean many) {
            super("hum preview");
            this.t = t;
            this.style = style;
            this.seed = seed;
            this.many = many;
            int frames = (int) (t.steps * 15.0 / t.bpm * SR) + SR;
            out = new Engine.Audition(new float[frames], new float[frames]);
        }

        @Override public void run() {
            Project p = Hum.build(t, style, seed, many);
            for (int i = 0; i < p.tracks.length && !many; i++) if (p.tracks[i].role == Project.MELODY) { p.tracks[i].solo = true; break; }
            int skip = 0;
            if (t.pickup > 0) { // what was sung before the first bar is heard first here too
                double bar = 240.0 / p.bpm, before = t.pickup * 60.0 / (t.bpm * 4 * Project.TICKS);
                int bars = (int) Math.ceil(before / bar - 0.001);
                Hum.earlier(p, 1, bars);
                skip = (int) ((bars * bar - before) * SR);
            }
            Engine e = new Engine(p, 1);
            e.launchScene(1);
            e.start();
            int n = Engine.BLOCK * 8, end = out.to - SR;
            float[] f = new float[n * 2];
            for (int at = -skip; at < out.to && !stop; at += n) {
                if (at >= end && e.isPlaying()) e.stop();
                e.render(f, n);
                for (int i = Math.max(0, -at); i < n && at + i < out.to; i++) { out.l[at + i] = f[i * 2]; out.r[at + i] = f[i * 2 + 1]; }
                out.have = Math.max(0, Math.min(out.to, at + n));
            }
        }
    }

    /** The tune with the notes that were chosen. */
    private Hum.Tune chosen() { Hum.Tune t = copy(tune); t.notes = shownNotes(); t.up = octave - home; return t; }

    private void hearTune() {
        boolean was = sample != null && !voice;
        quiet();
        if (was) return;
        preview = new Preview(chosen(), style, seed, many);
        preview.start();
        play(preview.out, false);
    }

    private void hearVoice() {
        boolean was = sample != null && voice;
        quiet();
        if (was || sound == null) return;
        float top = 0.01f;
        for (int i = 0; i < soundLength; i++) if (Math.abs(sound[i]) < 8) top = Math.max(top, Math.abs(sound[i]));
        float[] x = new float[soundLength];
        for (int i = 0; i < x.length; i++) x[i] = Math.abs(sound[i]) < 8 ? sound[i] * 0.9f / top : 0;
        Engine.Audition a = new Engine.Audition(x, x);
        a.have = x.length;
        a.at = Math.max(0, Math.min(x.length, (int) ((tune.from - tune.pickup * 60 / ticks() - 0.15) * SR)));
        play(a, true);
    }

    private void play(Engine.Audition a, boolean own) {
        sample = a;
        voice = own;
        v.s.engine.audition = a;
        v.host.wake();
        v.invalidate();
    }

    private Project.Note[] shownNotes() { return state == BEAT ? hits.notes : exact ? tune.notes : tune.tidy; }

    private final Runnable player = new Runnable() {
        @Override public void run() {
            if (playFrom == 0) return;
            if (playTrack >= v.project().tracks.length || !v.seen()) { quiet(); return; }
            Project.Note[] all = shownNotes();
            double now = (SystemClock.uptimeMillis() - playFrom) * tempo() * 4 * Project.TICKS / 60000.0;
            boolean left = false;
            for (int i = 0; i < all.length; i++) if (begun[i] && !over[i] && now >= all[i].at + all[i].len * 0.95) { over[i] = true; v.s.engine.lift(playTrack, all[i].key); }
            for (int i = 0; i < all.length; i++) {
                if (!begun[i] && now >= all[i].at) { begun[i] = true; v.s.engine.press(playTrack, all[i].key, all[i].vel / 100f, 0); v.host.wake(); }
                left |= !over[i];
            }
            if (!left) { playFrom = 0; v.invalidate(); return; }
            v.invalidate();
            v.s.main.postDelayed(this, 8);
        }
    };

    private void hear() {
        if (playFrom != 0) { quiet(); return; }
        playTrack = hitTrack;
        if (playTrack < 0) { v.say("This song has no track to play it on"); return; }
        begun = new boolean[shownNotes().length];
        over = new boolean[begun.length];
        playFrom = SystemClock.uptimeMillis();
        player.run();
    }

    /** Stops the preview. */
    private void quiet() {
        if (preview != null) { preview.stop = true; preview = null; }
        if (sample != null) { sample.stop = true; sample = null; v.invalidate(); }
        if (playFrom == 0) return;
        playFrom = 0;
        v.s.main.removeCallbacks(player);
        Project.Note[] all = shownNotes();
        for (int i = 0; i < all.length && i < begun.length; i++) if (begun[i] && !over[i]) v.s.engine.lift(playTrack, all[i].key);
        v.invalidate();
    }

    private int drumTrack() {
        Project.Track[] t = v.project().tracks;
        if (v.track().drums()) return v.track;
        for (int i = 0; i < t.length; i++) if (t[i].drums()) return i;
        return -1;
    }

    private static Project.Track spare() { Project.Track t = new Project.Track(Project.DRUMS); Drums.load(t, 0); return t; }

    // ---- corrections ----

    /** The same tune counted twice as fast or half as fast. Null when it does not fit. */
    static Hum.Tune count(Hum.Tune t, boolean twice) {
        int bpm = twice ? t.bpm * 2 : Math.round(t.bpm / 2f), steps = twice ? t.steps * 2 : Math.max(16, (t.steps / 2 + 15) / 16 * 16);
        if (bpm < Project.MIN_BPM || bpm > Project.MAX_BPM || steps > Project.MAX_STEPS) return null;
        Hum.Tune n = copy(t);
        n.bpm = bpm;
        n.steps = steps;
        n.notes = count(t.notes, t.steps, steps, twice);
        n.tidy = count(t.tidy, t.steps, steps, twice);
        n.pickup = twice ? t.pickup * 2 : t.pickup / 2;
        n.chords = Hum.harmony(n.tidy, n.steps, n.key, n.scale, n.steps, null);
        return n;
    }

    private static Project.Note[] count(Project.Note[] notes, int was, int steps, boolean twice) {
        List<Project.Note> l = new ArrayList<>();
        int whole = twice ? steps : was / 2;
        for (int from = 0; from < steps; from += whole) for (Project.Note a : notes) { // a tune shorter than a bar comes round again
            Project.Note m = a.copy();
            m.at = (twice ? a.at * 2 : a.at / 2) + from * Project.TICKS;
            m.len = Math.max(a.curve != null ? 3 : 6, twice ? a.len * 2 : a.len / 2);
            if (m.at < steps * Project.TICKS) l.add(m);
        }
        Project.Note[] n = l.toArray(new Project.Note[0]);
        Arrays.sort(n);
        return n;
    }

    private static Hum.Tune copy(Hum.Tune t) {
        Hum.Tune n = new Hum.Tune();
        n.notes = t.notes; n.steps = t.steps; n.bpm = t.bpm; n.key = t.key; n.scale = t.scale; n.chords = t.chords; n.sure = t.sure; n.line = t.line;
        n.tidy = t.tidy; n.pickup = t.pickup; n.from = t.from; n.match = t.match;
        return n;
    }

    /** Keys in the order in which they suit the notes. Each entry: key, scale. */
    static int[][] keys(Hum.Tune t) {
        int[] scales = {4, 1, 3, 7};
        final double[] w = new double[12];
        for (Project.Note n : t.notes) w[n.key % 12] += n.len;
        List<int[]> all = new ArrayList<>();
        List<Double> fit = new ArrayList<>();
        for (int s = 0; s < scales.length; s++) for (int key = 0; key < 12; key++) {
            double x = s > 1 ? -0.5 : 0, sum = 1e-9;
            for (int i = 0; i < 12; i++) { sum += w[i]; x += Theory.fits(i, key, scales[s]) ? 0 : -8 * w[i] / Math.max(1, total(w)); }
            x += (w[key] + 0.5 * w[(key + 7) % 12]) / sum;
            if (key == t.key && scales[s] == t.scale) x += 100;
            int at = 0;
            while (at < fit.size() && fit.get(at) >= x) at++;
            all.add(at, new int[]{key, scales[s]});
            fit.add(at, x);
        }
        if (all.get(0)[0] != t.key || all.get(0)[1] != t.scale) all.add(0, new int[]{t.key, t.scale});
        return all.subList(0, 10).toArray(new int[0][]);
    }

    private static double total(double[] w) { double s = 0; for (double x : w) s += x; return s; }

    private void pickKey() {
        final int[][] all = keys(tune);
        String[] names = new String[all.length], moods = new String[all.length];
        for (int i = 0; i < all.length; i++) { names[i] = keyName(all[i][0], all[i][1]); moods[i] = Theory.SCALE_MOODS[all[i][1]]; }
        v.choose("Key of the tune, best match first", names, moods, null, 0, new StudioView.Pick() {
            @Override public void picked(int i) {
                Hum.Tune t = copy(tune);
                t.key = all[i][0];
                t.scale = all[i][1];
                t.chords = Hum.harmony(t.tidy, t.steps, t.key, t.scale, t.steps, null);
                tune = t;
            }
        });
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case KIND: beat = a == 1; break;
            case FOLLOW: follow = !follow; break;
            case BPM: bpm = Project.range(bpm + a * (bpm % 2 == 0 ? 2 : 1), Project.MIN_BPM, Project.MAX_BPM); break;
            case START: v.host.withMicrophone(new Runnable() { @Override public void run() { if (state == SETUP || state == SORRY) begin(); } }); break;
            case STOP: if (take != null) take.stop = true; break;
            case AGAIN: quiet(); state = SETUP; tune = null; hits = null; sound = null; break;
            case HEAR: if (state == BEAT) hear(); else hearTune(); break;
            case VOICE: hearVoice(); break;
            case TIME: quiet(); exact = a == 0; break;
            case WHO: quiet(); many = a == 1; break;
            case HALF: case DOUBLE: tempo(id == DOUBLE); break;
            case KEY: quiet(); pickKey(); break;
            case UP: quiet(); octave = Project.range(octave + a, -3, 3); break;
            case STYLE: v.choose("Style", Styles.NAMES, Styles.ABOUT, Styles.PICTURES, style, new StudioView.Pick() { @Override public void picked(int i) { quiet(); style = i; } }); break;
            case BUILD: quiet(); build(); break;
            case HERE: quiet(); if (state == BEAT) onDrums(); else asMelody(); break;
            default:
        }
        v.invalidate();
    }

    private void tempo(boolean twice) {
        quiet();
        if (state == TUNE) {
            Hum.Tune t = count(tune, twice);
            if (t == null) v.say(twice ? "It does not get faster than this" : "It does not get slower than this"); else tune = t;
            return;
        }
        int to = twice ? hitBpm * 2 : Math.round(hitBpm / 2f);
        if (to < Project.MIN_BPM || to > Project.MAX_BPM) v.say(twice ? "It does not get faster than this" : "It does not get slower than this");
        else listen(to);
    }

    // ---- making music of it ----

    private boolean building;

    private void build() {
        if (building) return;
        building = true;
        final boolean drums = state == BEAT;
        final Hum.Tune t = drums ? null : chosen();
        final boolean both = many;
        final float[] x = sound;
        final int n = soundLength, tempo = hitBpm, kind = style;
        final long seed = drums ? System.nanoTime() & 0xFFFFFFF : this.seed;
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                Project p = null;
                try { p = drums ? around(x, n, tempo, kind, seed) : Hum.build(t, kind, seed, both); } catch (RuntimeException e) { android.util.Log.e("Monogrid", "build", e); }
                final Project made = p;
                v.s.main.post(new Runnable() {
                    @Override public void run() {
                        building = false;
                        if (made == null) { v.say("That did not work. Try another style"); return; }
                        if (v.topSheet() != HumSheet.this) return; // closed meanwhile: nothing should change behind the person's back
                        open(made);
                    }
                });
            }
        });
    }

    private void open(Project p) {
        v.setPlaying(false);
        v.closeSheets();
        v.s.create(p);
        int scene = 0;
        for (int s = 0; s < Project.SCENES; s++) if (Session.filled(p, s) > Session.filled(p, scene)) scene = s;
        v.select(0, scene);
        v.setSong(true);
        v.go(StudioView.SONG);
        v.setPlaying(true);
        v.say("Your song is ready. The one before is kept in your songs");
    }

    /** A song in a style whose drums play the spoken beat. */
    static Project around(float[] x, int n, int bpm, int style, long seed) {
        Project p = Styles.make(style, seed);
        p.title = "Spoken beat";
        p.bpm = Project.range(bpm, Project.MIN_BPM, Project.MAX_BPM);
        int track = -1;
        for (int i = 0; i < p.tracks.length && track < 0; i++) if (p.tracks[i].drums()) track = i;
        if (track < 0) return p;
        Project.Clip beat = Hum.beat(x, n, bpm, p.tracks[track]);
        if (beat.notes.length == 0) return p;
        int mine = 0;
        for (Project.Note k : beat.notes) mine |= 1 << k.key;
        // The backbone is always the spoken one, never two at once.
        int[] pad = Maker.pads(p.tracks[track]);
        for (int i = 0; i < 3; i++) mine |= 1 << pad[i];
        for (int s = 0; s < Project.SCENES; s++) {
            Project.Clip old = p.tracks[track].clips[s];
            if (old == null || s == 2 && old.notes.length < beat.notes.length) continue; // a quiet scene stays quiet
            Project.Clip c = beat.copy();
            old = old.copy();
            if (old.speed != c.speed) old.notes = new Project.Note[0];
            if (c.steps < old.steps && old.steps % c.steps == 0) c.resize(old.steps); else if (old.steps != c.steps) old.resize(c.steps);
            List<Project.Note> l = new ArrayList<>(Arrays.asList(c.notes));
            for (Project.Note k : old.notes) if (k.at < c.steps * Project.TICKS && (mine >> k.key & 1) == 0) l.add(k);
            c.set(l);
            c.lanes = old.lanes;
            p.tracks[track].clips[s] = c;
        }
        return p;
    }

    /** The beat becomes the drum clip of the selected scene. */
    private void onDrums() {
        Project p = v.project();
        if (hitTrack < 0 && p.tracks.length >= Project.MAX_TRACKS) { v.say("There is no room for a drum track"); return; }
        v.s.snapshot();
        if (hitTrack < 0) { Drums.load(p.addTrack(Project.DRUMS), 0); hitTrack = p.tracks.length - 1; v.s.prepare(p); }
        p.tracks[hitTrack].clips[v.scene] = hits.copy();
        finish(hitTrack, "Your beat is on the drums");
    }

    /** The tune becomes the melody of the selected scene, moved into the song's key, and the other parts follow its chords. */
    private void asMelody() {
        Project p = v.project();
        int track = v.track().role == Project.MELODY ? v.track : -1;
        for (int i = 0; i < p.tracks.length && track < 0; i++) if (p.tracks[i].role == Project.MELODY) track = i;
        if (track < 0 && p.tracks.length >= Project.MAX_TRACKS) { v.say("There is no room for a melody track"); return; }
        v.s.snapshot();
        if (track < 0) { Patches.load(p.addTrack(Project.MELODY), Patches.find("Mini Lead")); track = p.tracks.length - 1; }
        Hum.Tune t = chosen();
        int best = 0;
        double least = 1e9;
        for (int by = -6; by < 6; by++) {
            double cost = Math.abs(by) * 0.01;
            for (Project.Note n : t.notes) if (!Theory.fits(n.key + by, p.key, Theory.parent(p.scale))) cost += n.len / (double) (t.steps * Project.TICKS) * 10;
            cost += Theory.mod(t.key + by - p.key, 12) == 0 ? 0 : 0.2;
            if (cost < least) { least = cost; best = by; }
        }
        double off = Math.log(p.bpm / (double) t.bpm) / Math.log(2); // keep about the speed it was hummed in
        Project.Clip c = Hum.clip(t, off > 0.6 ? 2 : off < -0.6 ? -2 : 1);
        for (Project.Note n : c.notes) n.key = Project.range(n.key + best + 12 * octave, 0, 127);
        Project.Chord[] chords = Hum.harmony(c, p.key, p.scale, null);
        int other = many ? Hum.partner(p, track, new java.util.Random(seed)) : -1;
        p.tracks[track].clips[v.scene] = null;
        if (other >= 0) p.tracks[other].clips[v.scene] = null;
        if (Theory.total(chords) > 0) PlayScreen.refit(p, v.scene, chords);
        p.tracks[track].clips[v.scene] = c;
        if (other >= 0) {
            p.tracks[other].clips[v.scene] = Hum.part(c, 1, true, 8);
            // Bass and chords join in where this scene has none.
            for (int role = Project.BASS; role <= Project.CHORDS; role++) {
                int first = -1;
                boolean plays = false;
                for (int i = 0; i < p.tracks.length; i++) if (p.tracks[i].role == role) { if (first < 0) first = i; plays |= p.tracks[i].clips[v.scene] != null; }
                if (first >= 0 && !plays) p.tracks[first].clips[v.scene] = Maker.make(new java.util.Random(seed + role), p, first, v.scene, p.style, new Maker.Feel(0.6f, 0.5f, 0.2f));
            }
            v.s.prepare(p);
        }
        if (!v.s.engine.song) for (int i = 0; i < p.tracks.length; i++) if (i != track && p.tracks[i].clips[v.scene] != null) v.s.engine.launch(i, v.scene);
        finish(track, other >= 0 ? "Your tune is here, shared by two instruments" : "Your tune is the melody here");
    }

    private void finish(int track, String text) {
        v.closeSheet();
        v.select(track, v.scene);
        if (!v.s.engine.song) v.s.engine.launch(track, v.scene);
        v.s.touched();
        v.sayUndo(text);
    }
}
