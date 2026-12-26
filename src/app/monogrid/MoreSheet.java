package app.monogrid;

import android.os.Build;
import java.util.List;

/** The menu: export, connections, lessons, help, visuals, settings, feedback. */
final class MoreSheet extends Screen {
    private static final String[] NAMES = {"Export", "Connections", "Lessons", "Help", "Visuals", "Settings", "Feedback", "About"};
    private static final String[] ABOUT = {"Save as sound, notes or song, and share", "MIDI, clock, other apps and files", "How songs are made, step by step",
        "What every page and control does", "Watch the music full screen", "Look, recording, timing and tuning", "Review, report a problem, get help", "Version and thanks"};
    private static final String[] ICONS = {"share", "link", "school", "help", "image", "settings", "chat", "song"};

    MoreSheet() {}

    @Override String title() { return "More"; }

    @Override float height(float width) { return width > 560 ? (NAMES.length + 1) / 2 * 58 + 12 : NAMES.length * 58 + 12; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        boolean two = r - l > 560;
        float w = two ? (r - l - 8) / 2 : r - l - 8;
        int half = (NAMES.length + 1) / 2;
        for (int i = 0; i < NAMES.length; i++) {
            float x = l + 4 + (two ? i / half * w : 0), y = t + (two ? i % half : i) * 58;
            u.row(1, i, x, y, x + w, ICONS[i], NAMES[i], ABOUT[i], null, false);
        }
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        v.closeSheet();
        if (a == 0) v.open(new ExportSheet());
        else if (a == 1) v.open(new ConnectSheet());
        else if (a == 2) v.open(new LessonsSheet());
        else if (a == 3) v.open(new HelpTopics());
        else if (a == 4) v.fill(new Stage());
        else if (a == 5) v.open(new SettingsSheet());
        else if (a == 6) v.open(new FeedbackSheet());
        else v.open(new AboutSheet());
    }
}

/** Saves the song or a scene as sound or notes. */
final class ExportSheet extends Screen {
    private static final int H_WHAT = 1, H_TIMES = 2, H_AS = 3, H_GO = 4, H_CANCEL = 5, H_SHARE = 6, H_AGAIN = 7;
    private static final int[] TIMES = {1, 2, 4, 8};
    private static final String[] AS = {"Finished mix", "Finished mix, small file", "One file per track", "MIDI notes", "The song itself"};
    private static final String[] AS_MORE = {"WAV, 24 bit, 48 kHz", "M4A, for messages and playlists", "WAV files for a studio program", "For other instruments and programs",
        "Everything, to go on in Monogrid on another phone"};
    private boolean scene;
    private int times = 2, as;
    /** Shows progress and result instead of the choices. */
    private boolean started;

    @Override String title() { return "Export"; }

    @Override String help() { return "export"; }

    @Override void shown() {
        started = v.s.exportProgress >= 0;
        scene = v.project().songBars() == 0;
    }

    @Override float height(float width) { return started ? 176 : (as == Session.SONG ? 0 : 48) + (scene && as != Session.SONG ? 40 : 0) + AS.length * 58 + 96; }

    private String sceneName() { String n = v.project().scenes[v.scene].name; return n.isEmpty() ? "" + (v.scene + 1) : n; }

    private String length() {
        Project p = v.project();
        double steps = scene ? p.sceneSteps(v.scene) * (double) (as == Session.MIDI ? 1 : TIMES[times]) : p.songBars() * 16.0;
        int sec = (int) Math.round(steps * 15 / p.bpm);
        return sec / 60 + ":" + (sec % 60 < 10 ? "0" : "") + sec % 60;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        l += 20;
        r -= 20;
        if (started) { result(u, l, t, r); return; }
        if (as != Session.SONG) { u.segments(H_WHAT, l, t + 2, r, new String[]{"Whole song", "Scene: " + sceneName()}, scene ? 1 : 0); t += 48; }
        if (scene && as != Session.SONG) {
            float x = l;
            for (int i = 0; i < TIMES.length; i++) x = u.chip(H_TIMES, i, x, t, i == 0 ? "Once" : TIMES[i] + " times", null, i == times && as != Session.MIDI || i == 0 && as == Session.MIDI);
            t += 40;
        }
        t += 6;
        for (int i = 0; i < AS.length; i++, t += 58) {
            boolean on = i == as;
            if (u.hot(H_AS, i, 0)) u.round(l - 12, t + 1, r + 12, t + 57, 16, u.k.high);
            u.outline(l + 2, t + 19, l + 22, t + 39, 10, on ? u.k.primary : u.k.faint, 2);
            if (on) u.dot(l + 12, t + 29, 5, u.k.primary);
            u.text(AS[i], l + 40, t + 20, Ui.BODY, u.k.on, Ui.LEFT);
            u.text(AS_MORE[i], l + 40, t + 39, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 40);
            u.hit(H_AS, i, 0, l - 12, t, r + 12, t + 58);
        }
        t += 10;
        if (as != Session.SONG) u.text("Length " + length(), l, t + 20, Ui.NOTE, u.k.soft, Ui.LEFT);
        u.button(H_GO, 0, r - 140, t, r, t + 40, "Export", "share", Ui.FILLED, true);
        u.text(as == Session.SONG ? "Saved in Download, folder Monogrid" : "Saved in Music, folder Monogrid", l, t + 60, Ui.NOTE, u.k.faint, Ui.LEFT, r - l);
    }

    private void result(Ui u, float l, float t, float r) {
        float p = v.s.exportProgress;
        if (p >= 0) {
            u.text(v.s.exportCancel ? "Stopping" : AS[as], l, t + 14, Ui.BODY, u.k.on, Ui.LEFT);
            u.text(Math.round(p * 100) + "%", r, t + 14, Ui.LABEL, u.k.soft, Ui.RIGHT);
            u.round(l, t + 36, r, t + 42, 3, u.k.highest);
            u.round(l, t + 36, l + (r - l) * Math.max(0.02f, Math.min(1, p)), t + 42, 3, u.k.primary);
            u.text("You can keep playing while this runs.", l, t + 66, Ui.NOTE, u.k.faint, Ui.LEFT);
            u.button(H_CANCEL, 0, r - 110, t + 92, r, t + 132, "Cancel", null, Ui.OUTLINED, !v.s.exportCancel);
            return;
        }
        int n = v.s.exported.size();
        u.text(v.s.exportMessage == null ? "" : v.s.exportMessage, l, t + 14, Ui.HEAD, u.k.on, Ui.LEFT, r - l);
        u.text(n == 0 ? "No file was written." : n == 1 ? "1 file is ready." : n + " files are ready.", l, t + 40, Ui.BODY, u.k.soft, Ui.LEFT);
        u.button(H_AGAIN, 0, l, t + 92, l + 130, t + 132, "Export again", null, Ui.OUTLINED, true);
        if (n > 0) u.button(H_SHARE, 0, r - 130, t + 92, r, t + 132, "Share", "share", Ui.FILLED, true);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case H_WHAT:
                if (a == 0 && v.project().songBars() == 0) v.say("The timeline is empty");
                else scene = a == 1;
                break;
            case H_TIMES: times = as == Session.MIDI ? times : a; break;
            case H_AS: as = a; break;
            case H_GO:
                started = true;
                v.s.export(as, scene ? v.scene : -1, scene ? TIMES[times] : 1);
                break;
            case H_CANCEL: v.s.exportCancel = true; break;
            case H_SHARE: v.host.share(); break;
            case H_AGAIN: started = false; break;
            default:
        }
        v.invalidate();
    }
}

/** Every set of colours as a small picture of the app. A tap wears it at once. */
final class ColourSheet extends Screen {
    static final String[] NAMES = {"Wallpaper", "Song", Look.THEMES[0], Look.THEMES[1], Look.THEMES[2], Look.THEMES[3], Look.THEMES[4], Look.THEMES[5]};
    private static final String[] ABOUT = {"Matches your phone", "Changes with the style of the song", Look.THEMES_ABOUT[0], Look.THEMES_ABOUT[1], Look.THEMES_ABOUT[2], Look.THEMES_ABOUT[3],
        Look.THEMES_ABOUT[4], Look.THEMES_ABOUT[5]};
    private static final float TALL = 132;
    private final Look[] looks = new Look[NAMES.length];

    @Override String title() { return "Colours"; }

    @Override String help() { return "settings"; }

    /** The choice in use. Phones before Android 12 have no wallpaper colours and use those of the song. */
    static int now(StudioView v) {
        int own = v.s.prefs.getInt("colours", 0);
        return own > 0 ? Math.min(own, Look.THEMES.length) + 1 : Build.VERSION.SDK_INT >= 31 && v.s.flag("wallpaper", true) ? 0 : 1;
    }

    private static int columns(float width) { return width > 760 ? 4 : width > 520 ? 3 : 2; }

    @Override float height(float width) { int n = columns(width); return (NAMES.length + n - 1) / n * (TALL + 8) + 16; }

    /** The colours of one choice, worked out once for dark and light. */
    private Look look(int i) {
        if (looks[i] == null) looks[i] = new Look();
        Look k = looks[i];
        boolean dark = v.look.dark;
        if (i >= 2) { if (k.theme != i - 2 || k.dark != dark) k.theme(i - 2, dark); }
        else { int seed = v.seed(i == 0); if (k.on == 0 || k.seed != seed || k.dark != dark) k.set(seed, dark); }
        return k;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        int n = columns(r - l), now = now(v);
        float w = (r - l - 32 - (n - 1) * 8) / n;
        for (int i = 0; i < NAMES.length; i++) {
            float x = l + 16 + i % n * (w + 8), y = t + i / n * (TALL + 8);
            boolean off = i == 0 && Build.VERSION.SDK_INT < 31;
            Look k = look(i);
            u.round(x, y, x + w, y + TALL, 12, k.surface);
            u.outline(x, y, x + w, y + TALL, 12, i == now ? u.k.primary : u.k.line, i == now ? 3 : 1);
            for (int q = 0; q < 3; q++) { // three rows of a song
                float top = y + 10 + q * 17, cw = (w - 24 - 9) / 4;
                for (int c = 0; c < 4; c++) u.round(x + 12 + c * (cw + 3), top, x + 12 + c * (cw + 3) + cw, top + 14, 4, c == 0 ? k.track(q) : (q + c) % 4 == 3 ? k.tint(k.surface, q, 0.25f) : k.trackBox(q));
            }
            u.round(x + 12, y + 64, x + 40, y + 78, 7, k.primary);
            u.round(x + 44, y + 64, x + 72, y + 78, 7, k.second);
            u.round(x + 76, y + 64, x + w - 12, y + 78, 7, k.high);
            u.text(NAMES[i], x + 12, y + 92, Ui.LABEL, off ? k.faint : k.on, Ui.LEFT, w - 44);
            List<String> rows = u.wrap(off ? "Needs Android 12" : ABOUT[i], w - 24, Ui.TINY);
            for (int q = 0; q < Math.min(2, rows.size()); q++) u.text(rows.get(q), x + 12, y + 107 + q * 13, Ui.TINY, k.soft, Ui.LEFT, w - 24);
            if (i == now) u.icon("check", x + w - 20, y + 92, 16, k.primary);
            if (!off) u.hit(1, i, 0, x, y, x + w, y + TALL);
        }
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        v.s.prefs.edit().putInt("colours", Math.max(0, a - 1)).apply();
        if (a < 2) v.s.setFlag("wallpaper", a == 0);
        v.colours();
        v.invalidate();
    }
}

/** How the app looks, records and keeps time, and the tuning of the open song. */
final class SettingsSheet extends Screen {
    private static final int H_THEME = 1, H_WALL = 2, H_CLICK = 3, H_SNAP = 4, H_LAUNCH = 5, H_TUNING = 6, H_SIZE = 7;
    private static final int[] SNAPS = {0, 12, 16, 24, 32, 48};
    private static final String[] SNAP_NAMES = {"Off", "1/32", "1/16 triplet", "1/16", "1/8 triplet", "1/8"};
    private static final String[] SNAP_ABOUT = {"Keeps your timing exactly as played", "Fine, for quick rolls", "Three notes in the time of two, quick", "One step of the grid, the usual choice",
        "Three notes in the time of two, for shuffles", "Coarse, for simple tunes"};
    private static final int[] LAUNCH = {1, 4, 16, 32, 64};
    private static final String[] LAUNCH_NAMES = {"At once", "Next beat", "Next bar", "Every 2 bars", "Every 4 bars"};
    private static final String[] LAUNCH_ABOUT = {"On the next step", "Quick, for cutting between clips", "Everything stays together, the usual choice", "For slower changes",
        "Changes land where phrases begin"};

    private static final String[] TUNINGS = {"Equal", "Just", "Pythagorean", "Meantone", "Neutral", "Slightly sour"};
    private static final String[] TUNING_ABOUT = {"Twelve equal steps, as on almost every instrument today", "Pure, still chords near the home note, rough far away",
        "Pure fifths and bright thirds, the sound of the Middle Ages", "Sweet, calm thirds, as on old organs and harpsichords", "Thirds between major and minor, neither happy nor sad",
        "Every note a little off, like a worn tape or an old toy"};
    /** Cents away from equal, counted up from the home note. */
    private static final float[][] CENTS = {{0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0}, {0, 11.7f, 3.9f, 15.6f, -13.7f, -2, -9.8f, 2, 13.7f, -15.6f, -3.9f, -11.7f},
        {0, -9.8f, 3.9f, -5.9f, 7.8f, -2, 11.7f, 2, -7.8f, 5.9f, -3.9f, 9.8f}, {0, 17.1f, -6.8f, 10.3f, -13.7f, 3.4f, -20.5f, -3.4f, 13.7f, -10.3f, 6.8f, -17.1f},
        {0, 0, 0, 50, -50, 0, 0, 0, 50, -50, 50, -50}, {0, 14, -11, 17, -16, 9, -19, 6, 13, -14, 18, -8}};

    /** Puts back what was chosen in an earlier session. Call once when the app starts. */
    static void restore(StudioView v) {
        v.recorder.snap = v.s.prefs.getInt("snap", v.recorder.snap);
        v.s.engine.launchSteps = v.s.prefs.getInt("launch", v.s.engine.launchSteps);
    }

    @Override String title() { return "Settings"; }

    @Override String help() { return "settings"; }

    @Override float height(float width) { return 74 + 98 + 58 + 34 + 3 * 58 + 34 + 58 + 12; }

    private static int at(int[] of, int x) { for (int i = 0; i < of.length; i++) if (of[i] == x) return i; return -1; }

    /** Which preset the song uses, or -1 for its own. */
    static int tuning(Project p) {
        for (int k = 0; k < CENTS.length; k++) {
            boolean same = true;
            for (int i = 0; i < 12; i++) same &= Math.abs(p.tuning[(p.key + i) % 12] - CENTS[k][i]) < 0.05f;
            if (same) return k;
        }
        return -1;
    }

    static void tune(Project p, int preset) { for (int i = 0; i < 12; i++) p.tuning[(p.key + i) % 12] = CENTS[preset][i]; }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        float x = l + 20;
        u.text("Theme", x, t + 10, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        u.segments(H_THEME, x, t + 26, r - 20, new String[]{"Like the phone", "Light", "Dark"}, v.s.prefs.getInt("theme", 0));
        t += 74;
        u.text("Size of everything", x, t + 10, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        u.segments(H_SIZE, x, t + 26, r - 20, StudioView.SIZES, v.s.prefs.getInt("size", 1));
        u.text(v.getWidth() / v.scale() < 330 ? "This window has room for no more" : "Automatic fits the screen and the phone's font size", x, t + 76, Ui.NOTE, u.k.faint, Ui.LEFT, r - 20 - x);
        t += 98;
        pick(u, H_WALL, l, t, r, "Colours", "Eight ways to dress the app", ColourSheet.NAMES[ColourSheet.now(v)]);
        t += 58;
        u.text("Recording and playing", x, t + 20, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        t += 34;
        line(u, H_CLICK, l, t, r, "Metronome", "Ticks along while the song plays");
        u.toggle(H_CLICK, 0, r - 20, t + 29, v.s.engine.click);
        t += 58;
        int s = at(SNAPS, v.recorder.snap), q = at(LAUNCH, v.s.engine.launchSteps);
        pick(u, H_SNAP, l, t, r, "Recording snap", "Moves played notes onto the grid", s < 0 ? "Other" : SNAP_NAMES[s]);
        t += 58;
        pick(u, H_LAUNCH, l, t, r, "Clips start", "How long a tapped clip waits", q < 0 ? "Other" : LAUNCH_NAMES[q]);
        t += 58;
        u.text("This song", x, t + 20, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        t += 34;
        int k = tuning(v.project());
        pick(u, H_TUNING, l, t, r, "Tuning", "Built on the key, " + Theory.KEYS[v.project().key], k < 0 ? "Its own" : TUNINGS[k]);
    }

    private void line(Ui u, int id, float l, float t, float r, String title, String more) {
        if (u.hot(id, 0, 0)) u.round(l + 8, t + 1, r - 8, t + 57, 16, u.k.high);
        u.text(title, l + 20, t + 20, Ui.BODY, u.k.on, Ui.LEFT);
        u.text(more, l + 20, t + 39, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 100);
        u.hit(id, 0, 0, l, t, r, t + 58);
    }

    private void pick(Ui u, int id, float l, float t, float r, String title, String more, String value) {
        line(u, id, l, t, r, title, more);
        u.text(value, r - 42, t + 29, Ui.SMALL, u.k.primary, Ui.RIGHT);
        u.icon("right", r - 28, t + 29, 16, u.k.soft);
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        if (id == H_SIZE) { v.s.prefs.edit().putInt("size", a).apply(); v.fit(); }
        else if (id == H_THEME) { v.s.prefs.edit().putInt("theme", a).apply(); v.colours(); }
        else if (id == H_WALL) v.open(new ColourSheet());
        else if (id == H_CLICK) v.s.engine.click = !v.s.engine.click;
        else if (id == H_SNAP) v.choose("Recording snap", SNAP_NAMES, SNAP_ABOUT, null, at(SNAPS, v.recorder.snap), new StudioView.Pick() {
            @Override public void picked(int i) { v.recorder.snap = SNAPS[i]; v.s.prefs.edit().putInt("snap", SNAPS[i]).apply(); }
        });
        else if (id == H_LAUNCH) v.choose("Clips start", LAUNCH_NAMES, LAUNCH_ABOUT, null, at(LAUNCH, v.s.engine.launchSteps), new StudioView.Pick() {
            @Override public void picked(int i) { v.s.engine.launchSteps = LAUNCH[i]; v.s.prefs.edit().putInt("launch", LAUNCH[i]).apply(); }
        });
        else if (id == H_TUNING) v.open(new TuningSheet());
        v.invalidate();
    }

    /** Stays open while tunings are compared. */
    static final class TuningSheet extends Screen {
        @Override String title() { return "Tuning"; }

        @Override float height(float width) { return TUNINGS.length * row(width) + 44; }

        /** Taller where an explanation needs two lines. */
        private float row(float width) {
            for (String s : TUNING_ABOUT) if (v.u.width(s, Ui.NOTE) > width - 40) return 74;
            return 58;
        }

        @Override void draw(Ui u, float l, float t, float r, float b) {
            int now = tuning(v.project());
            float h = row(r - l);
            for (int i = 0; i < TUNINGS.length; i++, t += h) {
                boolean on = i == now;
                if (on || u.hot(1, i, 0)) u.round(l + 8, t + 1, r - 8, t + h - 1, 16, on ? u.k.second : u.k.high);
                u.text(TUNINGS[i], l + 20, t + 20, Ui.LABEL, on ? u.k.onSecond : u.k.on, Ui.LEFT);
                java.util.List<String> w = u.wrap(TUNING_ABOUT[i], r - l - 40, Ui.NOTE);
                for (int k = 0; k < Math.min(2, w.size()); k++) u.text(w.get(k), l + 20, t + 39 + k * 16, Ui.NOTE, on ? u.k.onSecond : u.k.faint, Ui.LEFT);
                u.hit(1, i, 0, l, t, r, t + h);
            }
            u.text("Play the song and tap to compare.", l + 20, t + 18, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 40);
        }

        @Override void doubleTap(int id, int a, int b, float x, float y) { tap(id, a, b, x, y); }

        @Override void tap(int id, int a, int b, float x, float y) { v.s.snapshot(); tune(v.project(), a); v.s.touched(); }
    }
}

/** Version and thanks. */
final class AboutSheet extends Screen {
    private static final String[] TEXT = {
        "A groovebox, synthesiser and small studio. Every sound is calculated on this phone while you listen. Recordings are only those you make or bring yourself. There are no ads and no account, and the app has no access to the internet: what you make stays on this phone until you share it.",
        "With thanks to",
        "Many ideas came from firmwares the FM-1 community makes: Felucca, SLOOP, Skiff, JIANT FM, FMini-1, OberVave, X0X, LOAF BREAKER, CoralFlower, h1, AMB-1, FRASIL, Mutable Dreams and Guru-600.",
        "The clapping hand picture comes from Lucide, ISC licence.",
        "Names",
        "All product names belong to their owners. This app is not affiliated with any of them. Sounds in the manner of an instrument are made from scratch and contain none of its recordings."};

    @Override String title() { return "About"; }

    private static boolean head(int i) { return i == 1 || i == 4; }

    @Override float height(float width) {
        float h = 72;
        for (int i = 0; i < TEXT.length; i++) h += head(i) ? 26 : v.u.wrap(TEXT[i], width - 40, Ui.BODY).size() * 20 + 12;
        return h;
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        u.text("Monogrid", l + 20, t + 12, Ui.TITLE, u.k.on, Ui.LEFT);
        u.text("Version " + Feedback.version(v.getContext()), l + 20, t + 36, Ui.NOTE, u.k.faint, Ui.LEFT);
        t += 60;
        for (int i = 0; i < TEXT.length; i++) {
            if (head(i)) { u.text(TEXT[i], l + 20, t + 12, Ui.SUBHEAD, u.k.on, Ui.LEFT); t += 26; }
            else t = u.paragraph(TEXT[i], l + 20, t, r - l - 40, Ui.BODY, u.k.soft) + 12;
        }
    }
}
