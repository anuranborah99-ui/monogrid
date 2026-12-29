package app.monogrid;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.os.Build;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The whole screen: top bar, one of four places (song, track, synth, mix), transport and navigation, sheets on top. Sends fingers to the
 * screens and offers them the shared widgets for track controls.
 */
final class StudioView extends View implements Session.Listener {
    interface Host {
        void setPlaying(boolean on);
        /** Wakes the audio output so a key press is heard. */
        void wake();
        long heardFrame();
        void share();
        void sheetOpen(boolean open);
        /** Asks for a line of text. */
        void ask(String title, String start, Answer a);
        /** Runs the action once the app may use the microphone. */
        void withMicrophone(Runnable then);
        /** Lets the person choose a file: PICK_SOUND and so on. */
        void pick(int what);
        /** Opens a page in the browser. */
        void browse(String page);
        void copy(String text);
        /** Asks to show a notification while the app sounds in the background. */
        void allowNotice();
    }

    static final int PICK_SOUND = 1, PICK_SONG = 2, PICK_FILES = 3;

    interface Answer { void text(String s); }

    /** Result of {@link #choose}. */
    interface Pick { void picked(int i); }

    /** Pages. Notes, play and sound are the parts of a track, each with the whole page to itself. */
    static final int SONG = 0, NOTES = 1, PLAY = 2, SOUND = 3, MIX = 4, TRACK = 5, PAGES = 6;
    private static final String[] TABS = {"Song", "Track", "Synth", "Mix"}, TAB_ICONS = {"grid", "piano", "wave", "mixer"};
    private static final int[] TAB_PAGE = {SONG, TRACK, SOUND, MIX};

    final Session s;
    final Host host;
    final Look look = new Look();
    final Ui u = new Ui(look);
    final Random random = new Random();
    /** Other devices, or null in tests. */
    MidiLink midi;
    /** The app is out of sight. */
    volatile boolean away;
    final Recorder recorder = new Recorder(this);
    /** Selected track and scene, shared by all pages. */
    int track, scene;
    int tab;
    final Screen[] pages = new Screen[PAGES];
    private final List<Screen> sheets = new ArrayList<>();
    /** Set by a page that wants the whole screen, such as the visuals. Tap handling stays with it; {@link #closeSheet} ends it. */
    Screen full;

    private float dp = 1, width, height, insetL, insetT, insetR, insetB;
    private final int[] inset = new int[4];
    private double tick = -1;
    private boolean drawing;
    private String said, saidAction;
    private Runnable saidDo;
    private long saidAt;
    private float sheetY, sheetDrop;
    private long sheetAt;

    StudioView(Context c, Session session, Host h) {
        super(c);
        s = session;
        host = h;
        s.listener = this;
        pages[SONG] = new SongScreen();
        pages[NOTES] = new NotesScreen();
        pages[PLAY] = new PlayScreen();
        pages[SOUND] = new SoundScreen();
        pages[MIX] = new MixScreen();
        pages[TRACK] = new TrackScreen();
        for (Screen p : pages) p.v = this;
        for (int i = 0; i < Project.SCENES; i++) if (Session.filled(s.project, i) > Session.filled(s.project, scene)) scene = i;
        colours();
        setFocusable(true);
        setFocusableInTouchMode(true);
        setDefaultFocusHighlightEnabled(false);
        requestFocus();
        post(new Runnable() { @Override public void run() { Learn.welcome(StudioView.this); Feedback.ask(StudioView.this); } });
    }

    // ---- shortcuts ----

    Project project() { return s.project; }

    Project.Track track() { check(); return s.project.tracks[track]; }

    /** Clip of the selected track in the selected scene, or null. */
    Project.Clip clip() { return track().clips[scene]; }

    /** Song position being heard, in ticks, or -1. The same for a whole frame. */
    double tick() { return drawing ? tick : s.engine.tickAt(host.heardFrame()); }

    boolean wide() { return width > height * 1.1f; }

    /** Upright but short, as in a split screen: the frame shrinks to two rows and pages leave out what has a page of its own. */
    boolean low() { return !wide() && height - insetT - insetB < 470; }

    boolean playing() { return s.engine.isPlaying(); }

    /** Selects a track and scene. scene -1 keeps the scene. */
    void select(int t, int sc) {
        track = t;
        if (sc >= 0) scene = sc;
        check();
        if (s.project.tracks.length > 0 && !track().drums()) synthTrack = track;
        invalidate();
    }

    private void check() {
        track = Math.max(0, Math.min(s.project.tracks.length - 1, track));
        scene = Math.max(0, Math.min(Project.SCENES - 1, scene));
    }

    void go(int page) {
        if (page != SONG && s.project.tracks.length == 0) { say("Add a track first"); return; }
        if (page == tab) return;
        pages[tab].hidden();
        grow = null;
        if (tab == TRACK && part(page)) grow = ((TrackScreen) pages[TRACK]).place[page].clone();
        turnAt = SystemClock.uptimeMillis();
        before = tab;
        tab = page;
        pages[tab].shown();
        covered();
        invalidate();
    }

    /** The page seen before this one, and the last chosen track that is not a drum kit. */
    private int before, synthTrack = -1;

    /** Can this page grow out of the track page? */
    static boolean part(int page) { return page == NOTES || page == PLAY || page == SOUND; }

    /** The synth is a place of its own. A drum kit has no synth: its sounds stay a part of its track. */
    boolean synth() { return tab == SOUND && !(s.project.tracks.length > 0 && track().drums()); }

    /** Is a part of a track open at full size? */
    private boolean inside() { return part(tab) && !synth(); }

    // ---- the views of a track ----

    private static final String[] BEAT_VIEWS = {"Steps", "Pads", "Sound"}, NOTE_VIEWS = {"Notes", "Keys"}, BEAT_ICONS = {"roll", "pads", "tune"}, NOTE_ICONS = {"roll", "piano"};
    private static final int[] VIEW_PAGE = {TRACK, PLAY, SOUND};

    /** Is the page one of a track, which has more than one view? */
    private boolean views() { return tab == TRACK || inside(); }

    /** Steps, pads and sound of a drum track, notes and keys of any other: one thing at a time. 34 high. */
    private void views(float l, float t, float r) {
        boolean drums = track().drums();
        String[] names = drums ? BEAT_VIEWS : NOTE_VIEWS, icons = drums ? BEAT_ICONS : NOTE_ICONS;
        int n = names.length, here = tab == PLAY ? 1 : tab == SOUND ? 2 : 0;
        float w = (r - l + 2) / n;
        u.owner(shell);
        u.spot("views", l - 3, t - 3, r + 3, t + 37);
        float most = 0;
        for (String s : names) most = Math.max(most, u.width(s, Ui.SMALL));
        for (int i = 0; i < n; i++) {
            float x = l + i * w, z = x + w - 2, cx = (x + z) / 2;
            boolean on = i == here;
            u.piece(x, t, z, t + 34, i == 0 || on ? 17 : 6, i == n - 1 || on ? 17 : 6, on ? look.second : u.hot(S_VIEW, VIEW_PAGE[i], 0) ? look.highest : look.container);
            int ink = on ? look.onSecond : look.soft;
            float tw = u.width(names[i], Ui.SMALL);
            if (w >= most + 40) { u.icon(icons[i], cx - tw / 2 - 5, t + 17, 17, ink); u.text(names[i], cx - tw / 2 + 8, t + 17, Ui.SMALL, ink, Ui.LEFT); }
            else if (w >= most + 14) u.text(names[i], cx, t + 17, Ui.SMALL, ink, Ui.CENTRE);
            else u.icon(icons[i], cx, t + 17, 18, ink);
            u.hit(S_VIEW, VIEW_PAGE[i], 0, x, t - 5, z + 2, t + 39);
        }
    }

    /** Is the row with all ideas for a clip open? */
    boolean ideas() { return s.flag("ideas", false); }

    void flipIdeas() { s.setFlag("ideas", !ideas()); invalidate(); }

    // ---- tutorials ----

    private float guideX, guideY;

    /** Are hints shown on the pages? The question mark turns them on and off, together with the tour. */
    boolean tips() { return s.flag("tips", !s.flag("toured", false)); }

    void setTips(boolean on) {
        if (!on && tour != null) endTour();
        s.setFlag("tips", on);
        invalidate();
    }

    private void flipTips() {
        if (tour != null || tips()) {
            setTips(false);
            say("Tutorials are off");
        } else startTour();
    }

    /** The question mark: lit while tutorials are on. */
    private void guide(float cx, float cy) {
        guideX = cx;
        guideY = cy;
        u.iconButton(S_GUIDE, 0, cx, cy, "help", tour != null || tips(), true);
        u.spot("guide", cx - 20, cy - 20, cx + 20, cy + 20);
    }

    /** Which button of the navigation is lit. */
    private boolean here(int i) { return TAB_PAGE[i] == TRACK ? tab == TRACK || inside() : TAB_PAGE[i] == SOUND ? synth() : TAB_PAGE[i] == tab; }

    /** Opens the synth, with the chosen track or the last one that has a synth. */
    void openSynth() {
        Project.Track[] ks = s.project.tracks;
        int to = track < ks.length && !ks[track].drums() ? track : synthTrack >= 0 && synthTrack < ks.length && !ks[synthTrack].drums() ? synthTrack : -1;
        for (int i = 0; i < ks.length && to < 0; i++) if (!ks[i].drums()) to = i;
        if (to < 0) { ((SongScreen) pages[SONG]).addTrack(); say("Choose what the synth should play"); return; }
        if (to != track) select(to, -1);
        go(SOUND);
    }

    /** One step out: from a part to its track, from anywhere else to the song. False at the top. */
    boolean back() {
        if (closeSheet()) return true;
        if (tour != null) { endTour(); return true; }
        if (tab == SONG) return false;
        go(inside() || synth() && before == TRACK ? TRACK : SONG);
        return true;
    }

    /** Tells the host whether the back gesture has something to do here. */
    private void covered() { host.sheetOpen(!sheets.isEmpty() || full != null || tour != null || tab != SONG); }

    /** Where the new page grows from, or null when it only fades in. */
    private float[] grow;
    private long turnAt;

    /** The colour everything grows from: that of the phone's wallpaper, or of the song's style. */
    int seed(boolean wallpaper) {
        if (wallpaper && Build.VERSION.SDK_INT >= 31) return getContext().getColor(android.R.color.system_accent1_500);
        return Styles.COLOURS[Project.range(s.project.style, 0, Styles.COLOURS.length - 1)];
    }

    /** The theme chosen, from 1, or 0 for colours of the wallpaper or the song. It starts with Graphite, unless the wallpaper was set by hand before there were themes. */
    int own() { return Project.range(s.prefs.getInt("colours", s.prefs.contains("wallpaper") ? 0 : 1), 0, Look.THEMES.length); }

    void colours() {
        int seed = seed(Build.VERSION.SDK_INT >= 31 && s.flag("wallpaper", true));
        int theme = s.prefs.getInt("theme", 0); // 0 follows the phone, 1 light, 2 dark
        boolean night = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        boolean dark = theme == 2 || theme == 0 && night;
        int own = own() - 1; // below 0 they grow from the wallpaper or the song
        if (own >= 0) { if (look.theme != own || look.dark != dark) look.theme(own, dark); }
        else if (look.theme >= 0 || look.seed != seed || look.dark != dark || look.on == 0) look.set(seed, dark);
        if (Build.VERSION.SDK_INT >= 30 && getWindowInsetsController() != null) {
            int bars = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindowInsetsController().setSystemBarsAppearance(dark ? 0 : bars, bars);
        }
    }

    @Override public void changed() { check(); invalidate(); }

    @Override public void shared(boolean fine) { if (fine) host.share(); else say("The file could not be written. Is the phone full?"); }

    // ---- playing ----

    /** Finger on a key or pad: heard at once, and recorded when recording is on. key: MIDI note or pad number. */
    void press(int t, int key, float vel, float y) {
        s.engine.press(t, key, vel, y);
        host.wake();
        recorder.down(t, key, vel, project().tracks[t].drums() ? Math.round(y) : 0);
        invalidate();
    }

    /** A note another device played, which sounds already: it is only recorded and shown. Velocity 0 is its end. */
    void heard(int t, int key, float vel) {
        if (t >= project().tracks.length) return;
        if (vel > 0) recorder.down(t, key, vel, 0); else recorder.up(t, key);
        invalidate();
    }

    void lift(int t, int key) { s.engine.lift(t, key); recorder.up(t, key); invalidate(); }

    /** Is a finger holding this key on the selected track? */
    boolean sounding(int key) { Hands h = ((PlayScreen) pages[PLAY]).hands; return h != null && h.sounding(track, key); }

    /** A short preview, for steps and notes being edited. Not recorded. */
    void preview(final int t, final int key, float vel) {
        s.engine.press(t, key, vel, 0);
        host.wake();
        postDelayed(new Runnable() { @Override public void run() { s.engine.lift(t, key); } }, 220);
    }

    /** Tempo to show: that of another device while it leads. */
    private String bpm() {
        double f = midi == null ? 0 : midi.following();
        return "" + (f > 0 ? Math.round(f) : project().bpm);
    }

    private String bpmLabel() { return midi != null && midi.following() > 0 ? "follows" : "tempo"; }

    void setPlaying(boolean on) {
        double at = s.engine.song && playing() ? s.engine.tickAt(host.heardFrame()) : -1;
        if (!on && at >= 0) s.engine.startBar = Project.range((int) (at / Project.BAR), 0, Math.max(0, project().songBars() - 1)); // the song goes on from here
        if (on && s.engine.song && project().songBars() == 0) s.engine.song = false; // the timeline was emptied
        if (on && !s.engine.song) { // nothing chosen yet: play the selected scene
            boolean any = false;
            for (int t = 0; t < project().tracks.length; t++) any |= s.engine.sceneOf(t) >= 0 || s.engine.queuedOf(t) >= 0;
            if (!any) s.engine.launchScene(scene);
        }
        host.setPlaying(on);
        invalidate();
    }

    /** Called when the app goes out of sight. */
    void leave() {
        away = true;
        Hands h = ((PlayScreen) pages[PLAY]).hands;
        if (h != null) h.release();
    }

    /** Is the app in sight, so that it may listen and play on its own? Any thread. */
    boolean seen() { return !away && getWindowVisibility() == VISIBLE; }

    void setRecording(boolean on) {
        recorder.on = on;
        recorder.take();
        if (on && !playing()) setPlaying(true);
        invalidate();
    }

    // ---- messages and sheets ----

    /** Short message at the bottom, with an optional action such as Undo. */
    void say(String text, String action, Runnable then) { said = text; saidAction = action; saidDo = then; saidAt = SystemClock.uptimeMillis(); invalidate(); }

    void say(String text) { say(text, null, null); }

    /** Message after a change that offers to take it back. */
    void sayUndo(String text) { say(text, "Undo", new Runnable() { @Override public void run() { s.undo(); } }); }

    void open(Screen sheet) {
        sheet.v = this;
        said = null;
        sheets.add(sheet);
        sheetAt = SystemClock.uptimeMillis();
        sheetDrop = 0;
        sheet.shown();
        covered();
        invalidate();
    }

    /** Closes the top sheet or a full-screen page. Returns false when nothing was open. */
    boolean closeSheet() {
        if (sheets.isEmpty()) {
            if (full == null) return false;
            full.hidden();
            full = null;
        } else sheets.remove(sheets.size() - 1).hidden();
        covered();
        sheetDrop = 0;
        invalidate();
        return true;
    }

    void closeSheets() { while (!sheets.isEmpty()) closeSheet(); }

    Screen topSheet() { return sheets.isEmpty() ? null : sheets.get(sheets.size() - 1); }

    void fill(Screen page) { page.v = this; full = page; page.shown(); covered(); invalidate(); }

    /** Opens a list to pick one thing from. icons and more (second lines) may be null. The sheet closes after a pick. */
    void choose(String title, String[] items, String[] more, String[] icons, int chosen, Pick then) {
        open(new ChoiceSheet(title, items, more, icons, chosen, then));
    }

    // ---- widgets for track controls: they draw, follow the finger, reset on double tap and explain themselves when held ----

    private float value(int t, int param) { return t < 0 ? s.project.master[param] : s.project.tracks[t].p[param]; }

    /** Value the control has right now, with clip lanes applied while playing. */
    float shown(int t, int param) {
        if (t >= 0 && playing()) {
            Project.Track k = s.project.tracks[t];
            int sc = s.engine.sceneOf(t);
            Project.Clip c = sc < 0 ? null : k.clips[sc];
            Project.Lane l = c == null ? null : c.lane(param);
            double at = l == null ? -1 : s.engine.clipTick(t, tick());
            if (at >= 0) { float x = l.v[(int) (at / Project.TICKS) % c.steps]; if (x == x) return x; }
        }
        return value(t, param);
    }

    static float rest(int t, int param) {
        int kind = t < 0 ? Params.MASTER_KIND[param] : Params.KIND[param];
        return kind == Params.BIPOLAR || kind == Params.CENTS ? 0.5f : 0;
    }

    /** Value as 0 to 1 whatever its kind. */
    static float part(int t, int param, float v) {
        if (t < 0) return param == Params.M_ECHO_TIME ? v / (Params.DIVISION.length - 1) : v;
        return Params.stepped(param) ? (v - Params.LOW[param]) / Math.max(1, Params.HIGH[param] - Params.LOW[param]) : v;
    }

    String name(int t, int param) { return t < 0 ? Params.MASTER_NAME[param] : param >= Params.MACRO && param < Params.MACRO + Params.MACROS
            ? s.project.tracks[t].macros[param - Params.MACRO] : Params.NAME[param]; }

    String text(int t, int param, float v) { return t < 0 ? Params.masterText(param, v) : Params.text(param, v, s.project.tracks[t].p); }

    private Ui.Hit control(int t, int param, float l, float top, float r, float b, boolean upright, float range) {
        Ui.Hit h = u.dragArea(-2, param, t, l, top, r, b);
        h.param = param;
        h.track = t;
        h.upright = upright;
        h.range = range;
        return h;
    }

    /** Dial with its name below, which turns into the value while it is moved. Needs radius * 2 + 20 of height; cy is the middle of the dial. */
    void knob(int t, int param, float cx, float cy, float radius) { knob(t, param, cx, cy, radius, name(t, param), t < 0 ? look.primary : look.track(t)); }

    void knob(int t, int param, float cx, float cy, float radius, String label, int color) {
        float v = shown(t, param), low = 0, up = 0;
        boolean hot = moving(t, param);
        if (t >= 0 && param < Params.PATCH_END) for (Project.Mod m : s.project.tracks[t].mods) {
            if (m.target != param || m.source == 0) continue;
            float a = m.amount;
            if (m.source >= Project.Mod.LFO1 && m.source <= Project.Mod.LFO4) { low -= Math.abs(a); up += Math.abs(a); }
            else if (a < 0) low += a; else up += a;
        }
        float q = part(t, param, v);
        u.dial(cx, cy, radius, q, rest(t, param), q + low, q + up, color, hot);
        float w = Math.max(radius * 2 + 12, 52);
        u.text(hot ? text(t, param, v) : label, cx, cy + radius + 10, Ui.TINY, hot ? look.on : look.soft, Ui.CENTRE, w + 8);
        control(t, param, cx - w / 2, cy - radius - 6, cx + w / 2, cy + radius + 18, true, 180);
    }

    /** Name, value and a sideways slider. 44 high. */
    void slider(int t, int param, float l, float top, float r) { slider(t, param, l, top, r, name(t, param)); }

    void slider(int t, int param, float l, float top, float r, String label) {
        float v = shown(t, param);
        String value = text(t, param, v);
        u.text(label, l, top + 10, Ui.NOTE, look.soft, Ui.LEFT, r - l - u.width(value, Ui.SMALL) - 8);
        u.text(value, r, top + 10, Ui.SMALL, look.on, Ui.RIGHT);
        u.track(l, top + 31, r, part(t, param, v), rest(t, param), t < 0 ? look.primary : look.track(t), moving(t, param));
        control(t, param, l - 4, top, r + 4, top + 44, false, r - l);
    }

    /** Upright fader between top and b. */
    void fader(int t, int param, float cx, float top, float b) {
        u.column(cx, top, b, part(t, param, shown(t, param)), rest(t, param), t < 0 ? look.primary : look.track(t), moving(t, param));
        control(t, param, cx - 22, top - 6, cx + 22, b + 6, true, b - top);
    }

    /** Box that shows a choice or whole number and opens a list when tapped. 48 high: small name above, value below. */
    void field(int t, int param, float l, float top, float r) {
        u.round(l, top, r, top + 48, 12, u.hot(-3, param, t) ? look.highest : look.high);
        u.text(name(t, param), l + 12, top + 15, Ui.TINY, look.faint, Ui.LEFT, r - l - 24);
        u.text(text(t, param, value(t, param)), l + 12, top + 33, Ui.LABEL, look.on, Ui.LEFT, r - l - 40);
        u.icon("down", r - 16, top + 31, 16, look.soft);
        u.hit(-3, param, t, l, top, r, top + 48);
    }

    /** Switch for a TOGGLE control. */
    void toggle(int t, int param, float r, float cy) { u.toggle(-4, param * 100 + t + 1, r, cy, value(t, param) > 0.5f); }

    /** True while a finger moves this control. */
    boolean moving(int t, int param) {
        for (Finger f : fingers) if (f != null && f.hit != null && f.hit.param == param && f.hit.track == t && f.moved) return true;
        return false;
    }

    /** Sets a control. While recording, the movement goes into the clip that plays. Snapshot first. */
    void setParam(int t, int param, float x) {
        if (t < 0) { s.project.master[param] = x; s.touched(); return; }
        x = Params.clamp(param, Params.stepped(param) ? Math.round(x) : x);
        Project.Track k = s.project.tracks[t];
        int sc = s.engine.sceneOf(t);
        if (recorder.on && playing() && sc >= 0 && k.clips[sc] != null && !Params.stepped(param)) {
            double at = s.engine.clipTick(t, tick());
            if (at >= 0) {
                Project.Lane l = k.clips[sc].need(param);
                l.smooth = true;
                l.v[(int) (at / Project.TICKS) % k.clips[sc].steps] = x;
            }
        }
        k.p[param] = x;
        if (param >= Params.PAD && (param - Params.PAD) % Params.PAD_SIZE == Params.P_SOUND) s.prepare(s.project);
        s.touched();
    }

    // ---- drawing ----

    /** Pixels per unit the pages are drawn in. */
    float scale() { return dp; }

    /** Names and factors of the size setting. */
    static final String[] SIZES = {"Small", "Automatic", "Large", "Largest"};
    private static final float[] SIZE = {0.87f, 1, 1.15f, 1.32f};

    /**
     * How much larger than a dp one unit is. Big windows are looked at from further away, so everything grows with the shorter side.
     * The phone's own font size and the size setting come on top, as far as the pages still fit. w, h: the window in dp.
     */
    static float zoom(float w, float h, float font, int size) {
        float side = Math.min(w, h), k = 1 + Math.max(0, Math.min(900, side - 360)) * 0.0006f;
        k *= Math.max(0.85f, Math.min(1.5f, font)) * SIZE[Project.range(size, 0, SIZE.length - 1)];
        float most = h >= w ? w / 312 : Math.min(h / 312, w / 560); // the least room a page needs
        return Math.max(0.86f, Math.min(k, most));
    }

    /** Works out the size of a unit again, after the window or a setting changed. */
    void fit() {
        float d = getResources().getDisplayMetrics().density;
        if (getWidth() == 0 || getHeight() == 0) { dp = d; return; }
        dp = d * zoom(getWidth() / d, getHeight() / d, getResources().getConfiguration().fontScale, s.prefs.getInt("size", 1));
        width = getWidth() / dp; height = getHeight() / dp;
        insetL = inset[0] / dp; insetT = inset[1] / dp; insetR = inset[2] / dp; insetB = inset[3] / dp;
        stripTrack = -1;
        invalidate();
    }

    /** Takes all fingers off, so that no note hangs when the window changes under them. */
    private void letGo() {
        removeCallbacks(holdCheck);
        for (int i = 0; i < fingers.length; i++) if (fingers[i] != null) up(i, fingers[i], true);
        pinching = false;
        roll = null;
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { letGo(); grow = null; fit(); }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets in) {
        if (Build.VERSION.SDK_INT >= 30) {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            inset[0] = i.left; inset[1] = i.top; inset[2] = i.right; inset[3] = i.bottom;
        } else {
            inset[0] = in.getSystemWindowInsetLeft(); inset[1] = in.getSystemWindowInsetTop();
            inset[2] = in.getSystemWindowInsetRight(); inset[3] = in.getSystemWindowInsetBottom();
        }
        fit();
        return in;
    }

    @Override protected void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); colours(); fit(); }

    private static final int S_PLAY = 1, S_RECORD = 2, S_TEMPO = 3, S_TAB = 5, S_TITLE = 6, S_UNDO = 7, S_REDO = 8, S_MORE = 9, S_MODE = 10,
            S_CLOSE = 11, S_SCRIM = 12, S_HELP = 13, S_SAID = 14, S_GRIP = 15, S_NOTHING = 16, S_GUIDE = 17, S_TRACK = 18, S_ADD = 19, S_BACK = 20, S_TAPE = 21, S_VIEW = 22;

    @Override protected void onDraw(Canvas canvas) {
        check();
        if (s.project.tracks.length == 0 && tab != SONG) { closeSheets(); go(SONG); }
        colours();
        long now = SystemClock.uptimeMillis();
        glide(now);
        tick = s.engine.isPlaying() ? s.engine.tickAt(host.heardFrame()) : -1;
        drawing = true;
        canvas.save();
        canvas.scale(dp, dp);
        u.begin(canvas, now);
        canvas.drawColor(look.surface);
        if (full != null) {
            u.owner(full);
            full.draw(u, insetL, insetT, width - insetR, height - insetB);
        } else if (wide()) drawWide(); else drawTall();
        if (tour != null && full == null && sheets.isEmpty()) { u.owner(tour); tour.draw(u, insetL, insetT, width - insetR, height - insetB); overTour(); }
        while (topSheet() != null && topSheet().stale()) closeSheet();
        drawSheets(now);
        drawSaid(now);
        canvas.restore();
        drawing = false;
        if (s.engine.ended && !s.engine.isPlaying()) { s.engine.ended = false; if (s.engine.song) s.engine.startBar = 0; host.setPlaying(false); }
        boolean busy = s.engine.isPlaying() || s.engine.hasWork() || s.exportProgress >= 0 || now - sheetAt < 260 || now - turnAt < 260 || sheetDrop > 0 || rolling || now - lastTouch < 1500;
        if (busy) postInvalidateOnAnimation();
        else if (said != null) postInvalidateDelayed(300);
        for (int t = 0; t < s.engine.peakL.length; t++) { s.engine.peakL[t] *= 0.88f; s.engine.peakR[t] *= 0.88f; }
        for (int t = 0; t < s.project.tracks.length; t++) { float[] p = s.engine.padPeaks(t); for (int i = 0; i < p.length; i++) p[i] *= 0.86f; }
    }

    private void drawTall() {
        float l = insetL, r = width - insetR, b = height - insetB, nav = b - 60, bar = nav - 52, t = insetT + 50;
        boolean one = tab == TRACK || part(tab);
        if (low()) {
            bar = b - 52;
            if (one && !saying()) { float w = !views() ? 0 : track().drums() ? 118 : 80; strip(l, insetT + 2, r - 44 - w); if (w > 0) views(r - 40 - w, insetT + 8, r - 46); u.iconButton(S_MORE, 0, r - 24, insetT + 25, "more", false, true); u.spot("more", r - 44, insetT + 5, r - 4, insetT + 45); } else top(l, insetT, r);
            page(l, t, r, bar);
            u.owner(shell);
            u.fill.setColor(look.container);
            u.c.drawRect(0, bar, width, height, u.fill);
            lowBar(l + 10, bar, r - 8);
            return;
        }
        top(l, insetT, r);
        if (one && views() && r - l >= 520) { // wide enough for both in one row
            float w = track().drums() ? 270 : 180;
            strip(l, t, r - w - 24);
            views(r - w - 12, t + 6, r - 12);
            t += 46;
        } else if (one) {
            strip(l, t, r);
            t += 46;
            if (views()) { views(l + 12, t + 1, r - 12); t += 40; }
        }
        page(l, t, r, bar);
        u.owner(shell);
        u.fill.setColor(look.container);
        u.c.drawRect(0, bar, width, height, u.fill);
        transport(l + 12, bar, r - 12);
        float w = (r - l) / TABS.length;
        for (int i = 0; i < TABS.length; i++) tabItem(i, l + w * (i + 0.5f), nav, w);
    }

    /** Transport and navigation in one row, for short windows. */
    private void lowBar(float l, float t, float r) {
        float cy = t + 26, x = l + 52;
        boolean on = playing();
        u.round(l, cy - 19, l + 48, cy + 19, on ? 12 : 19, look.primary);
        u.icon(on ? "stop" : "play", l + 24, cy, 21, look.onPrimary);
        u.hit(S_PLAY, 0, 0, l - 4, t, l + 50, t + 52);
        if (recorder.on) u.round(x, cy - 18, x + 36, cy + 18, 18, look.error);
        u.dot(x + 18, cy, 6.5f, recorder.on ? look.onError : look.error);
        u.hit(S_RECORD, 0, 0, x - 2, t, x + 38, t + 52);
        guide(r - 16, cy);
        u.text(bpm(), r - 54, cy - 7, Ui.HEAD, look.on, Ui.CENTRE);
        u.text(bpmLabel(), r - 54, cy + 11, Ui.TINY, look.faint, Ui.CENTRE);
        u.hit(S_TEMPO, 0, 0, r - 74, t, r - 36, t + 52);
        u.spot("bar", l - 4, t + 2, r, t + 50);
        x += 38;
        float w = (r - 76 - x) / TABS.length;
        for (int i = 0; i < TABS.length; i++) {
            float cx = x + w * (i + 0.5f);
            boolean here = here(i);
            float half = Math.min(21, w / 2 - 1);
            boolean named = here || w >= 44; // when it is tight only the open place shows its name
            if (here) u.round(cx - half, cy - 21, cx + half, cy + 21, 14, look.second);
            u.icon(TAB_ICONS[i], cx, named ? cy - 6 : cy, 19, here ? look.onSecond : look.soft);
            if (named) u.text(TABS[i], cx, cy + 12, Ui.TINY, here ? look.on : look.soft, Ui.CENTRE);
            u.hit(S_TAB, i, 0, cx - w / 2, t, cx + w / 2, t + 52);
        }
    }

    private boolean saying() { return tape != null || said != null && u.now - saidAt <= 4500 && sheets.isEmpty(); }

    private void tabItem(int i, float cx, float t, float w) {
        boolean on = here(i);
        if (on) u.round(cx - 26, t + 4, cx + 26, t + 32, 14, look.second);
        else if (u.hot(S_TAB, i, 0)) u.round(cx - 26, t + 4, cx + 26, t + 32, 14, look.highest);
        u.icon(TAB_ICONS[i], cx, t + 18, 21, on ? look.onSecond : look.soft);
        u.text(TABS[i], cx, t + 43, Ui.SMALL, on ? look.on : look.soft, Ui.CENTRE);
        u.hit(S_TAB, i, 0, cx - w / 2, t, cx + w / 2, t + 60);
    }

    private void drawWide() {
        float l = insetL, r = width - insetR, b = height - insetB, rail = l + 64;
        u.owner(shell);
        u.fill.setColor(look.container);
        u.c.drawRect(0, 0, rail, height, u.fill);
        float h = Math.min(100, (b - insetT) / TABS.length), y = (insetT + b - h * TABS.length) / 2;
        for (int i = 0; i < TABS.length; i++) tabItem(i, l + 32, y + h * i + (h - 52) / 2, 64);
        float mid = r - Math.max(268, Math.min(350, (r - rail) * 0.5f));
        top(rail, insetT, mid);
        transport(mid + 4, insetT, r - 12);
        if (tab == TRACK || part(tab)) { column(rail, insetT + 52, b); rail += 56; }
        page(rail, insetT + 52, r, b);
    }

    /** The page. A part of a track grows out of its place, everything else fades in. */
    private void page(float l, float t, float r, float b) {
        float q = Math.min(1, (u.now - turnAt) / 200f), e = 1 - (1 - q) * (1 - q) * (1 - q);
        u.owner(pages[tab]);
        int saved;
        if (q >= 1) saved = u.c.save();
        else if (grow == null) saved = u.c.saveLayerAlpha(l, t, r, b, (int) (90 + 165 * e));
        else {
            saved = u.c.save();
            u.c.clipRect(grow[0] + (l - grow[0]) * e, grow[1] + (t - grow[1]) * e, grow[2] + (r - grow[2]) * e, grow[3] + (b - grow[3]) * e);
        }
        pages[tab].draw(u, l, t, r, b);
        u.c.restoreToCount(saved);
    }

    private float stripWide;
    private int stripTrack = -1;

    /** All tracks in a row, the same on every page about one track. */
    private void strip(float l, float t, float r) {
        u.owner(shell);
        u.spot("strip", l + 4, t + 2, r - 4, t + 44);
        if (tab == NOTES) { u.iconButton(S_BACK, 0, l + 26, t + 22, "left", false, true); l += 44; }
        Ui.Scroll q = u.scroll("tracks", l, t, r, t + 46, stripWide, 46, -1);
        Project.Track[] ks = project().tracks;
        float x = l + 12 - q.x, from = x;
        for (int i = 0; i < ks.length; i++) {
            if (synth() && ks[i].drums()) continue;
            float w = Math.min(i == track ? 150 : 110, u.width(ks[i].name, Ui.SMALL) + 44);
            if (i == track && stripTrack != track) { // bring the chosen one into sight
                stripTrack = track;
                stripWide = Math.max(stripWide, x - from + w + 24);
                q.maxX = Math.max(q.maxX, stripWide - (r - l));
                if (x < l + 12) q.to(q.x + x - l - 40, 0); else if (x + w > r - 12) q.to(q.x + x + w - r + 40, 0);
            }
            chip(i, x, t + 6, x + w, t + 40, true);
            x += w + 6;
        }
        if (ks.length < Project.MAX_TRACKS) { u.iconButton(S_ADD, 0, x + 17, t + 23, "plus", false, true); x += 40; }
        stripWide = x - from + 16;
        u.endScroll();
    }

    /** The same row, upright and with pictures only, for wide windows. */
    private void column(float l, float t, float b) {
        u.owner(shell);
        u.spot("strip", l + 4, t, l + 56, b - 4);
        if (tab == NOTES) { u.iconButton(S_BACK, 0, l + 30, t + 20, "left", false, true); t += 42; }
        Project.Track[] ks = project().tracks;
        Ui.Scroll q = u.scroll("track column", l, t, l + 56, b, 56, ks.length * 42 + 50, -1);
        float y = t + 2 - q.y;
        for (int i = 0; i < ks.length; i++) if (!synth() || !ks[i].drums()) { chip(i, l + 10, y, l + 50, y + 36, false); y += 42; }
        if (ks.length < Project.MAX_TRACKS) u.iconButton(S_ADD, 0, l + 30, y + 18, "plus", false, true);
        u.endScroll();
    }

    private void chip(int i, float l, float t, float r, float b, boolean named) {
        Project.Track k = project().tracks[i];
        boolean on = i == track, heard = project().audible(i);
        int back = !heard ? on ? look.highest : look.container : on ? look.track(i) : look.tint(look.surface, i, u.hot(S_TRACK, i, 0) ? 0.85f : 0.55f), ink = !heard ? look.faint : on ? look.onTrack(i) : look.track(i);
        u.round(l, t, r, b, 10, back);
        u.icon(Icons.track(k), l + (named ? 17 : 20), (t + b) / 2 - 1, 17, ink);
        if (named) u.text(k.name, l + 31, (t + b) / 2 - 1, Ui.SMALL, on ? ink : heard ? look.on : look.faint, Ui.LEFT, r - l - 37);
        float level = heard ? level(Math.max(s.engine.peakL[i], s.engine.peakR[i])) : 0;
        if (level > 0) u.round(l + 8, b - 5, l + 8 + (r - l - 16) * level, b - 3, 1, ink);
        u.hit(S_TRACK, i, 0, l - 3, t - 4, r + 3, b + 4);
    }

    private void top(float l, float t, float r) {
        u.owner(shell);
        float cy = t + 25, x = r - 24, gap = r - l < 260 ? 36 : 42;
        if (tape != null) { taping(l + 8, t + 3, r - 8, t + 47); return; }
        if (saying()) { message(l + 8, t + 3, r - 8, t + 47); return; }
        u.iconButton(S_MORE, 0, x, cy, "more", false, true);
        u.spot("more", x - 20, cy - 20, x + 20, cy + 20);
        u.iconButton(S_REDO, 0, x - gap, cy, "redo", false, s.canRedo());
        u.iconButton(S_UNDO, 0, x - gap * 2, cy, "undo", false, s.canUndo());
        float room = x - gap * 2 - 20 - l - 16 - 22;
        if (wide() && views()) { // the views of the track, instead of the name of the song when there is no room for both
            int n = track().drums() ? 3 : 2;
            float w = Math.min(room + 24, n * 84);
            boolean both = room - 252 >= 130; // the same for every track
            views(both ? l + 16 + room + 22 - w : l + 12, t + 8, both ? l + 16 + room + 22 : l + 12 + w);
            if (!both) return;
            room -= w + 16;
        }
        String title = project().title;
        if (u.hot(S_TITLE, 0, 0)) u.round(l + 6, cy - 19, l + 16 + Math.min(room, u.width(title, Ui.HEAD)) + 28, cy + 19, 12, look.high);
        u.text(title, l + 16, cy, Ui.HEAD, look.on, Ui.LEFT, room);
        u.icon("down", l + 16 + Math.min(room, u.width(title, Ui.HEAD)) + 13, cy, 16, look.soft);
        u.hit(S_TITLE, 0, 0, l, t, l + 16 + room + 22, t + 50);
    }

    /** Play, record, what is heard, tempo and the guide in one 52 high row. */
    private void transport(float l, float t, float r) {
        float cy = t + 26;
        boolean on = playing();
        u.round(l, cy - 20, l + 60, cy + 20, on ? 12 : 20, u.hot(S_PLAY, 0, 0) ? Look.mix(look.primary, look.onPrimary, 0.12f) : look.primary);
        u.icon(on ? "stop" : "play", l + 30, cy, 22, look.onPrimary);
        u.hit(S_PLAY, 0, 0, l - 4, t, l + 64, t + 52);
        boolean tight = r - l < 300; // cover screens: every bit of room goes to the name
        float x = l + (tight ? 80 : 86);
        if (recorder.on) u.round(x - 19, cy - 19, x + 19, cy + 19, 19, look.error);
        u.dot(x, cy, 6.5f, recorder.on ? look.onError : look.error);
        u.hit(S_RECORD, 0, 0, x - 22, t, x + 22, t + 52);
        x += tight ? 24 : 30;
        boolean song = s.engine.song;
        String where = "1.1";
        if (tick >= 0) where = (int) (tick / Project.BAR) + 1 + "." + ((int) (tick / 96) % 4 + 1);
        else if (song) where = s.engine.startBar + 1 + ".1";
        float room = r - (tight ? 38 : 44) - (tight ? 40 : 66) - x - (tight ? 4 : 14);
        String name = heardName();
        if (u.hot(S_MODE, 0, 0)) u.round(x - 8, cy - 21, x + room + 12, cy + 21, 10, look.highest);
        u.text(name, x, cy - 8, Ui.LABEL, look.on, Ui.LEFT, room - 14);
        u.icon("down", x + Math.min(room - 14, u.width(name, Ui.LABEL)) + 9, cy - 7, 13, look.soft);
        String line = (song ? "Song, bar " : "Scene, bar ") + where;
        u.text(u.width(line, Ui.TINY) > room ? u.width("Bar " + where, Ui.TINY) > room ? where : "Bar " + where : line, x, cy + 11, Ui.TINY, look.faint, Ui.LEFT, room);
        u.hit(S_MODE, 0, 0, x - 8, t, x + room + 12, t + 52);
        guide(r - 18, cy);
        u.spot("bar", l - 4, t + 2, r, t + 50);
        x = r - (tight ? 34 : 44);
        u.text(bpm(), x - 10, cy - 7, Ui.HEAD, look.on, Ui.RIGHT);
        u.text(bpmLabel(), x - 10, cy + 11, Ui.TINY, look.faint, Ui.RIGHT);
        u.hit(S_TEMPO, 0, 0, x - 56, t, x + 2, t + 52);
    }

    /** Name of what plays, or of what Play would start: a scene or a section of the song. */
    private String heardName() {
        Project p = project();
        if (s.engine.song) {
            int bar = tick >= 0 ? (int) (tick / Project.BAR) : s.engine.startBar;
            String n = "Whole song";
            for (Project.Mark m : p.marks) if (m.bar <= bar) n = m.name;
            return n;
        }
        int one = -1;
        if (playing()) for (int t = 0; t < p.tracks.length; t++) {
            int q = s.engine.sceneOf(t);
            if (q < 0) continue;
            if (one >= 0 && one != q) return "Mixed scenes";
            one = q;
        }
        return SongEdit.scene(p, one >= 0 ? one : scene);
    }

    /** Asks whether the scenes or the timeline should be heard. */
    private void chooseHeard() {
        choose("What do you want to hear?", new String[]{"One scene", "The whole song"}, new String[]{"It goes round until you start another scene", "The timeline, from beginning to end"},
                new String[]{"grid", "timeline"}, s.engine.song ? 1 : 0, new Pick() {
            @Override public void picked(int i) { setSong(i == 1); }
        });
    }

    // ---- recording what plays ----

    /** Runs while sound is being caught, or null. */
    private Tape tape;
    private int tapePad;

    /** Catches a track, or everything for -1, until the button at the top is pressed. */
    void startTape(int track, int pad) {
        if (tape != null) stopTape();
        tapePad = pad;
        tape = new Tape(track, Samples.MOST * Samples.SR);
        s.engine.tape = tape;
        host.wake();
        invalidate();
    }

    boolean taping() { return tape != null; }

    void stopTape() {
        final Tape t = tape;
        if (t == null) return;
        s.engine.tape = tape = null;
        final String name = t.track < 0 || t.track >= project().tracks.length ? "Everything" : project().tracks[t.track].name;
        final int pad = tapePad;
        s.work.execute(new Runnable() {
            @Override public void run() {
                Samples.Take q = null;
                int n = 0;
                try {
                    q = t.take(Library.name(name + " live"));
                    if (q != null) { double at = Samples.pitch(q); if (at == at) q.root = at; n = s.library.add(q); }
                } catch (java.io.IOException | RuntimeException | OutOfMemoryError e) { android.util.Log.e("Monogrid", "tape", e); }
                final Samples.Take done = q;
                final int id = n;
                s.main.post(new Runnable() { @Override public void run() { if (id == 0) say(done == null ? "Nothing was heard" : "The recording could not be kept"); else StudioView.this.open(new TrimSheet(id, done, pad)); } });
            }
        });
        invalidate();
    }

    /** The bar at the top while sound is being caught. */
    private void taping(float l, float t, float r, float b) {
        u.owner(shell);
        float cy = (t + b) / 2;
        int sec = tape.length / Samples.SR;
        u.round(l, t, r, b, 12, look.error);
        float q = level(tape.level);
        tape.level *= 0.86f;
        u.dot(l + 20, cy, 5 + 5 * q, look.onError);
        String name = tape.track < 0 || tape.track >= project().tracks.length ? "everything" : project().tracks[tape.track].name;
        u.text("Recording " + name, l + 38, cy - 8, Ui.LABEL, look.onError, Ui.LEFT, r - l - 130);
        u.text(sec == 0 && tape.level < 0.001f ? "Play something" : String.format(java.util.Locale.US, "%d:%02d of 1:00", sec / 60, sec % 60), l + 38, cy + 10, Ui.TINY, look.onError, Ui.LEFT);
        u.text("Stop", r - 16, cy, Ui.LABEL, look.onError, Ui.RIGHT);
        u.hit(S_TAPE, 0, 0, l, t, r, b);
        postInvalidateOnAnimation();
        if (tape.full()) stopTape();
    }

    // ---- the tour ----

    /** Explains the page that is open, or null. Waits while a sheet is open. */
    Tour tour;

    void startTour() {
        closeSheets();
        s.setFlag("tips", true);
        said = null;
        tour = new Tour();
        tour.v = this;
        covered();
        invalidate();
    }

    /** The question mark stays in reach during the tour, to turn it off. */
    private void overTour() {
        float[] c = u.spots.get("card");
        if (tour == null || c != null && guideX + 20 > c[0] && guideX - 20 < c[2] && guideY + 20 > c[1] && guideY - 20 < c[3]) return;
        u.owner(shell);
        u.iconButton(S_GUIDE, 0, guideX, guideY, "help", true, true);
    }

    void endTour() { tour = null; s.setFlag("toured", true); covered(); invalidate(); }

    /** Loudness as a bar length: -48 dB to 0 dB. */
    static float level(float peak) { return peak < 0.004f ? 0 : (float) Math.min(1, 1 + Math.log10(peak) * 20 / 48); }

    private void drawSheets(long now) {
        if (sheets.isEmpty()) return;
        Screen top = sheets.get(sheets.size() - 1);
        float open = Math.min(1, (now - sheetAt) / 220f), e = 1 - (1 - open) * (1 - open) * (1 - open);
        if (sheets.size() > 1) e = 1;
        u.owner(shell);
        u.fill.setColor(Look.fade(0xFF000000, 0.36f * e));
        u.c.drawRect(0, 0, width, height, u.fill);
        u.hit(S_SCRIM, 0, 0, 0, 0, width, height);
        float w = Math.min(width - insetL - insetR, 600), l = (insetL + width - insetR - w) / 2, r = l + w;
        float full = top.height(w) + 58 + insetB, h = Math.min(full, height - insetT - (height < 480 ? 4 : 28));
        sheetY = height - h * e + sheetDrop;
        u.sheet(l, sheetY, r, height + 40, 28, look.low);
        u.hit(S_NOTHING, 0, 0, l, sheetY, r, height);
        u.round((l + r) / 2 - 16, sheetY + 9, (l + r) / 2 + 16, sheetY + 13, 2, look.faint);
        u.dragArea(S_GRIP, 0, 0, l, sheetY, r, sheetY + 54);
        u.text(top.title(), l + 20, sheetY + 35, Ui.HEAD, look.on, Ui.LEFT, w - 110);
        u.iconButton(S_CLOSE, 0, r - 30, sheetY + 34, "close", false, true);
        if (top.help() != null) u.iconButton(S_HELP, 0, r - 72, sheetY + 34, "help", false, true);
        u.owner(top);
        u.clip(l, sheetY + 58, r, height);
        float t = sheetY + 58, room = h - 58 - insetB, body = top.height(w);
        if (body > room + 1 && !top.scrolls()) {
            Ui.Scroll q = u.scroll("sheet " + top.title(), l, t, r, t + room, w, body, -1);
            top.draw(u, l, t - q.y, r, t - q.y + body);
            u.endScroll();
        } else top.draw(u, l, t, r, t + room);
        u.unclip();
    }

    private void drawSaid(long now) {
        if (said == null) return;
        if (now - saidAt > 4500) { said = null; return; }
        if (full == null && sheets.isEmpty()) return; // shown in the top bar, where it covers nothing
        float l = insetL + 16, r = width - insetR - 16, b = height - insetB - (full != null || wide() || !sheets.isEmpty() ? 16 : 124);
        if (full != null) { r -= 48; b = insetT + 60; } // beside the close button, clear of the bar below
        if (r - l > 420) l = r - 420;
        if (full == null && sheetY > insetT + 58) b = insetT + 52; // above the sheet, where it covers no buttons
        message(l, b - 48, r, b);
    }

    private void message(float l, float t, float r, float b) {
        u.owner(shell);
        float cy = (t + b) / 2, end = r - 16;
        u.round(l, t, r, b, 12, look.on);
        if (saidAction != null) {
            u.text(saidAction, end, cy, Ui.LABEL, look.dark ? look.onPrimary : look.primaryBox, Ui.RIGHT);
            end -= u.width(saidAction, Ui.LABEL) + 16;
            u.hit(S_SAID, 0, 0, end, t, r, b);
        }
        List<String> rows = u.wrap(said, end - l - 16, Ui.NOTE);
        if (u.width(said, Ui.BODY) <= end - l - 16) u.text(said, l + 16, cy, Ui.BODY, look.surface, Ui.LEFT);
        else for (int i = 0; i < Math.min(2, rows.size()); i++) u.text(rows.get(i), l + 16, cy - 8 + i * 16, Ui.NOTE, look.surface, Ui.LEFT, end - l - 16);
    }

    /** Touches on the frame around the pages. */
    private final Screen shell = new Screen() {
        @Override void draw(Ui u, float l, float t, float r, float b) {}

        @Override void tap(int id, int a, int b, float x, float y) {
            switch (id) {
                case S_PLAY: if (!playing() && tab == SONG) ((SongScreen) pages[SONG]).heed(); setPlaying(!playing()); if (!playing()) recorder.on = false; break;
                case S_RECORD: setRecording(!recorder.on); break;
                case S_TEMPO: StudioView.this.open(new TempoSheet()); break;
                case S_GUIDE: flipTips(); break;
                case S_VIEW: go(a); break;
                case S_TRACK: if (a == track) StudioView.this.open(new TrackSheet(a)); else select(a, -1); break;
                case S_ADD: ((SongScreen) pages[SONG]).addTrack(); break;
                case S_BACK: go(TRACK); break;
                case S_TAPE: stopTape(); break;
                case S_TAB: if (TAB_PAGE[a] == SOUND) openSynth(); else go(TAB_PAGE[a]); break;
                case S_TITLE: StudioView.this.open(new SongsSheet()); break;
                case S_UNDO: s.undo(); break;
                case S_REDO: s.redo(); break;
                case S_MORE: StudioView.this.open(new MoreSheet()); break;
                case S_MODE: chooseHeard(); break;
                case S_CLOSE: case S_SCRIM: closeSheet(); break;
                case S_HELP: if (topSheet() != null && topSheet().help() != null) StudioView.this.open(new HelpSheet(topSheet().help())); break;
                case S_SAID: { Runnable d = saidDo; said = null; if (d != null) d.run(); break; }
                default:
            }
        }

        @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
            if (id != S_GRIP) return;
            sheetDrop = Math.max(0, dy);
            if (phase == UP) { if (dy > 90) closeSheet(); sheetDrop = 0; }
        }

        @Override boolean hold(int id, int a, int b, float x, float y) {
            if (id == S_GUIDE) { StudioView.this.open(new HelpTopics()); return true; }
            if (id != S_TRACK) return false;
            select(a, -1);
            StudioView.this.open(new TrackSheet(a));
            return true;
        }
    };

    /** Switches between the clip grid and the song timeline as what is heard. */
    void setSong(boolean on) {
        if (s.engine.song == on) return;
        if (on && project().songBars() == 0) { say("The timeline is empty"); return; }
        boolean was = playing();
        if (was) host.setPlaying(false);
        s.engine.song = on;
        if (!on) s.engine.launchScene(scene);
        if (was) host.setPlaying(true);
        invalidate();
    }

    // ---- fingers ----

    private static final class Finger {
        Ui.Hit hit;
        Ui.Scroll scroll;
        int zoom = -1;
        Screen zoomer;
        float x0, y0, x, y, px, py, start, vx, vy;
        boolean moved, held, grabbed, scrolling;
        long at, last;
    }

    /** The system took the touch away: whatever it held must not stay. */
    boolean cancelled;
    private final Finger[] fingers = new Finger[12];
    private boolean rolling;
    private Ui.Scroll roll;
    private long rollAt, lastTouch, tapAt;
    private int tapId, tapA, tapB;
    private Screen tapScreen;
    private float pinchX, pinchY;
    private boolean pinching;

    private final Runnable holdCheck = new Runnable() {
        @Override public void run() {
            Finger f = null;
            for (Finger x : fingers) if (x != null) { if (f != null) return; f = x; }
            if (f == null || f.moved || f.held || f.hit == null) return;
            if (f.hit.param >= 0) { f.held = true; StudioView.this.open(new ControlSheet(f.hit.track, f.hit.param)); }
            else if (f.hit.screen.hold(f.hit.id, f.hit.a, f.hit.b, f.x, f.y)) f.held = true;
            if (f.held) { u.hotId = -1; invalidate(); }
        }
    };

    @Override public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked(), i = e.getActionIndex(), id = e.getPointerId(i);
        lastTouch = SystemClock.uptimeMillis();
        if (act == MotionEvent.ACTION_DOWN || act == MotionEvent.ACTION_POINTER_DOWN) { if (id < fingers.length) down(id, e.getX(i) / dp, e.getY(i) / dp); }
        else if (act == MotionEvent.ACTION_MOVE) {
            for (int k = 0; k < e.getPointerCount(); k++) {
                int q = e.getPointerId(k);
                if (q < fingers.length && fingers[q] != null) move(q, fingers[q], e.getX(k) / dp, e.getY(k) / dp);
            }
            pinch();
        } else if (act == MotionEvent.ACTION_UP || act == MotionEvent.ACTION_POINTER_UP) { if (id < fingers.length && fingers[id] != null) up(id, fingers[id], false); }
        else if (act == MotionEvent.ACTION_CANCEL) {
            cancelled = true;
            for (int k = 0; k < fingers.length; k++) if (fingers[k] != null) up(k, fingers[k], true);
            cancelled = false;
        }
        invalidate();
        return true;
    }

    // ---- mouse and keyboard, for tablets, desks and folded-out phones on a stand ----

    @Override public boolean onGenericMotionEvent(MotionEvent e) {
        if (e.getActionMasked() != MotionEvent.ACTION_SCROLL) return super.onGenericMotionEvent(e);
        float x = e.getX() / dp, y = e.getY() / dp, up = e.getAxisValue(MotionEvent.AXIS_VSCROLL), side = e.getAxisValue(MotionEvent.AXIS_HSCROLL);
        boolean shift = (e.getMetaState() & KeyEvent.META_SHIFT_ON) != 0, zoom = (e.getMetaState() & KeyEvent.META_CTRL_ON) != 0;
        for (int i = u.hits.size() - 1; i >= 0; i--) {
            Ui.Hit h = u.hits.get(i);
            if (x < h.l || x >= h.r || y < h.t || y >= h.bottom) continue;
            if (h.scroll == null) { if (h.screen == shell && (h.id == S_NOTHING || h.id == S_SCRIM)) return true; continue; }
            if (zoom) { if (h.zoom < 0) continue; h.screen.zoom(h.zoom, up > 0 ? 1.15f : 0.87f, 1, x, y); }
            else {
                boolean flat = shift || h.scroll.maxY <= 0; // a row that only moves sideways follows the plain wheel
                h.scroll.to(h.scroll.x - (flat ? up : 0) * 56 + side * 56, h.scroll.y - (flat ? 0 : up) * 56);
            }
            invalidate();
            return true;
        }
        return true;
    }

    @Override public boolean onKeyDown(int code, KeyEvent e) {
        boolean ctrl = e.isCtrlPressed();
        if (e.getRepeatCount() > 0) return super.onKeyDown(code, e);
        if (code == KeyEvent.KEYCODE_SPACE || code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) { setPlaying(!playing()); if (!playing()) recorder.on = false; }
        else if (code == KeyEvent.KEYCODE_ESCAPE) { if (!back()) return super.onKeyDown(code, e); }
        else if (ctrl && code == KeyEvent.KEYCODE_Z) { if (e.isShiftPressed()) s.redo(); else s.undo(); }
        else if (ctrl && code == KeyEvent.KEYCODE_Y) s.redo();
        else if (!ctrl && code >= KeyEvent.KEYCODE_1 && code <= KeyEvent.KEYCODE_3 && sheets.isEmpty() && full == null) go(TAB_PAGE[code - KeyEvent.KEYCODE_1]);
        else return super.onKeyDown(code, e);
        invalidate();
        return true;
    }

    private void down(int id, float x, float y) {
        Finger f = fingers[id] = new Finger();
        f.x0 = f.x = f.px = x;
        f.y0 = f.y = f.py = y;
        f.at = f.last = SystemClock.uptimeMillis();
        roll = null;
        rolling = false;
        List<Ui.Hit> hits = u.hits;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Ui.Hit h = hits.get(i);
            if (x < h.l || x >= h.r || y < h.t || y >= h.bottom) continue;
            if (h.scroll != null) {
                if (f.scroll == null && (f.hit == null || f.hit.screen == h.screen)) { f.scroll = h.scroll; f.zoom = h.zoom; f.zoomer = h.screen; }
                if (f.hit == null) f.hit = null;
            } else if (f.hit == null && (f.scroll == null || f.zoomer == h.screen)) f.hit = h;
            if (f.hit != null && f.scroll != null) break;
        }
        if (f.hit != null) {
            u.hotId = f.hit.id; u.hotA = f.hit.a; u.hotB = f.hit.b; u.hotScreen = f.hit.screen;
            if (f.hit.param >= 0) f.start = value(f.hit.track, f.hit.param);
            else if (f.hit.drag) { f.grabbed = true; f.hit.screen.drag(Screen.DOWN, f.hit.id, f.hit.a, f.hit.b, x, y, 0, 0, id); }
            removeCallbacks(holdCheck);
            postDelayed(holdCheck, 420);
        }
        pinching = false;
    }

    private void move(int id, Finger f, float x, float y) {
        float dx = x - f.x0, dy = y - f.y0;
        f.x = x;
        f.y = y;
        if (f.held || pinching) { f.px = x; f.py = y; return; }
        if (!f.moved && dx * dx + dy * dy > 64) {
            f.moved = true;
            if (f.hit != null && f.hit.param >= 0) {
                boolean dial = f.hit.range == 180, sideways = Math.abs(dx) > Math.abs(dy);
                boolean along = f.hit.upright ? dial || f.scroll == null || f.scroll.maxX <= 0 || !sideways : f.scroll == null || f.scroll.maxY <= 0 || Math.abs(dx) > Math.abs(dy);
                if (along) { f.grabbed = true; s.snapshot(); f.x0 = x; f.y0 = y; dx = dy = 0; }
            }
            if (!f.grabbed) { f.scrolling = f.scroll != null; u.hotId = -1; }
        }
        if (f.scrolling) {
            f.scroll.to(f.scroll.x - (x - f.px), f.scroll.y - (y - f.py));
            long now = SystemClock.uptimeMillis();
            float ms = Math.max(1, now - f.last);
            f.vx = f.vx * 0.6f + (x - f.px) / ms * 0.4f;
            f.vy = f.vy * 0.6f + (y - f.py) / ms * 0.4f;
            f.last = now;
        } else if (f.grabbed) {
            if (f.hit.param >= 0) turn(f, x - f.px, y - f.py);
            else f.hit.screen.drag(Screen.MOVE, f.hit.id, f.hit.a, f.hit.b, x, y, dx, dy, id);
        }
        f.px = x;
        f.py = y;
    }

    /** Moves a control by a finger step. Far to the side of it, movement is finer. */
    private void turn(Finger f, float dx, float dy) {
        if (!f.moved) return;
        Ui.Hit h = f.hit;
        float by = h.upright ? -dy : dx, off = h.upright ? Math.abs(f.x - f.x0) : Math.abs(f.y - f.y0);
        if (h.range == 180 && h.upright && Math.abs(dx) > Math.abs(dy)) { by = dx; off = 0; } // dials also turn sideways
        float fine = off > 120 ? 0.1f : off > 60 ? 0.3f : 1;
        boolean step = h.track >= 0 && Params.stepped(h.param), echo = h.track < 0 && h.param == Params.M_ECHO_TIME;
        float low = step ? Params.LOW[h.param] : 0, high = step ? Params.HIGH[h.param] : echo ? Params.DIVISION.length - 1 : 1;
        f.start = Math.max(low, Math.min(high, f.start + by / h.range * fine * (high - low)));
        setParam(h.track, h.param, echo ? Math.round(f.start) : f.start);
    }

    private void up(int id, Finger f, boolean cancelled) {
        fingers[id] = null;
        u.hotId = -1;
        if (f.scrolling) {
            if (!cancelled && (Math.abs(f.vx) > 0.2f || Math.abs(f.vy) > 0.2f)) { roll = f.scroll; roll.vx = f.vx; roll.vy = f.vy; rolling = true; rollAt = SystemClock.uptimeMillis(); }
            return;
        }
        if (f.hit == null) return;
        if (f.hit.param >= 0) {
            if (f.held || f.moved || cancelled) return;
            if (again(f.hit)) { // double tap: back to the start value
                s.snapshot();
                setParam(f.hit.track, f.hit.param, f.hit.track < 0 ? Params.MASTER_START[f.hit.param] : Params.START[f.hit.param]);
            }
            return;
        }
        if (f.grabbed) f.hit.screen.drag(Screen.UP, f.hit.id, f.hit.a, f.hit.b, f.x, f.y, f.x - f.x0, f.y - f.y0, id);
        if (f.held || f.moved || cancelled) return;
        if (f.hit.id == -3) { pick(f.hit.b, f.hit.a); return; }
        if (f.hit.id == -4) { flip(f.hit.a % 100 - 1, f.hit.a / 100); return; }
        if (again(f.hit)) f.hit.screen.doubleTap(f.hit.id, f.hit.a, f.hit.b, f.x, f.y);
        else f.hit.screen.tap(f.hit.id, f.hit.a, f.hit.b, f.x, f.y);
    }

    /** True when this tap follows one on the same thing within a moment. */
    private boolean again(Ui.Hit h) {
        long now = SystemClock.uptimeMillis();
        boolean two = now - tapAt < 300 && tapId == h.id && tapA == h.a && tapB == h.b && tapScreen == h.screen;
        tapAt = two ? 0 : now;
        tapId = h.id; tapA = h.a; tapB = h.b; tapScreen = h.screen;
        return two;
    }

    private void flip(int t, int param) { s.snapshot(); setParam(t, param, value(t, param) > 0.5f ? 0 : 1); }

    /** Opens the list for a choice control. */
    private void pick(final int t, final int param) {
        String[] items;
        final int low = t < 0 ? 0 : (int) Params.LOW[param];
        if (t < 0) items = Params.DIVISIONS;
        else if (Params.LIST[param] != null) items = Params.LIST[param];
        else {
            items = new String[(int) Params.HIGH[param] - low + 1];
            for (int i = 0; i < items.length; i++) items[i] = "" + (i + low);
        }
        choose(name(t, param), items, null, null, Math.round(value(t, param)) - low, new Pick() {
            @Override public void picked(int i) { s.snapshot(); setParam(t, param, i + low); }
        });
    }

    private void pinch() {
        Finger a = null, b = null;
        for (Finger f : fingers) if (f != null) { if (a == null) a = f; else if (b == null) b = f; }
        if (b == null || a.zoom < 0 || a.zoom != b.zoom || a.grabbed || b.grabbed) return;
        float w = Math.max(24, Math.abs(a.x - b.x)), h = Math.max(24, Math.abs(a.y - b.y));
        if (pinching) a.zoomer.zoom(a.zoom, w / pinchX, h / pinchY, (a.x + b.x) / 2, (a.y + b.y) / 2);
        pinching = true;
        a.moved = b.moved = true;
        pinchX = w;
        pinchY = h;
    }

    /** Lets a flicked list roll on. */
    private void glide(long now) {
        if (roll == null) { rolling = false; return; }
        float ms = Math.min(40, now - rollAt);
        rollAt = now;
        float x = roll.x, y = roll.y;
        roll.to(x - roll.vx * ms, y - roll.vy * ms);
        float k = (float) Math.exp(-ms / 260);
        roll.vx *= k;
        roll.vy *= k;
        rolling = Math.abs(roll.vx) + Math.abs(roll.vy) > 0.02f && (roll.x != x || roll.y != y || ms == 0);
        if (!rolling) roll = null;
    }
}
