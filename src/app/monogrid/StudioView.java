package app.monogrid;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.os.Build;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The whole screen: top bar, one of three places (song, track, mix), transport and navigation, sheets on top. Sends fingers to the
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
    }

    interface Answer { void text(String s); }

    /** Result of {@link #choose}. */
    interface Pick { void picked(int i); }

    /** Pages. Notes, play and sound are the parts of a track, each with the whole page to itself. */
    static final int SONG = 0, NOTES = 1, PLAY = 2, SOUND = 3, MIX = 4, TRACK = 5, PAGES = 6;
    private static final String[] TABS = {"Song", "Track", "Mix"}, TAB_ICONS = {"grid", "piano", "mixer"};
    private static final int[] TAB_PAGE = {SONG, TRACK, MIX};

    final Session s;
    final Host host;
    final Look look = new Look();
    final Ui u = new Ui(look);
    final Random random = new Random();
    final Recorder recorder = new Recorder(this);
    /** Selected track and scene, shared by all pages. */
    int track, scene;
    int tab;
    final Screen[] pages = new Screen[PAGES];
    private final List<Screen> sheets = new ArrayList<>();
    /** Set by a page that wants the whole screen, such as the visuals. Tap handling stays with it; {@link #closeSheet} ends it. */
    Screen full;

    private float dp = 1, width, height, insetL, insetT, insetR, insetB;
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
        dp = getResources().getDisplayMetrics().density;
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
        post(new Runnable() { @Override public void run() { Learn.welcome(StudioView.this); } });
    }

    // ---- shortcuts ----

    Project project() { return s.project; }

    Project.Track track() { check(); return s.project.tracks[track]; }

    /** Clip of the selected track in the selected scene, or null. */
    Project.Clip clip() { return track().clips[scene]; }

    /** Song position being heard, in ticks, or -1. The same for a whole frame. */
    double tick() { return drawing ? tick : s.engine.tickAt(host.heardFrame()); }

    boolean wide() { return width > height; }

    boolean playing() { return s.engine.isPlaying(); }

    /** Selects a track and scene. scene -1 keeps the scene. */
    void select(int t, int sc) {
        track = t;
        if (sc >= 0) scene = sc;
        check();
        invalidate();
    }

    private void check() {
        track = Math.max(0, Math.min(s.project.tracks.length - 1, track));
        scene = Math.max(0, Math.min(Project.SCENES - 1, scene));
    }

    void go(int page) {
        if (page == tab) return;
        pages[tab].hidden();
        grow = null;
        if (tab == TRACK && part(page)) grow = ((TrackScreen) pages[TRACK]).place[page].clone();
        turnAt = SystemClock.uptimeMillis();
        tab = page;
        pages[tab].shown();
        covered();
        invalidate();
    }

    /** Is this page one part of a track, grown to full size? */
    static boolean part(int page) { return page == NOTES || page == PLAY || page == SOUND; }

    /** One step out: from a part to its track, from anywhere else to the song. False at the top. */
    boolean back() {
        if (closeSheet()) return true;
        if (tour != null) { endTour(); return true; }
        if (tab == SONG) return false;
        go(part(tab) ? TRACK : SONG);
        return true;
    }

    /** Tells the host whether the back gesture has something to do here. */
    private void covered() { host.sheetOpen(!sheets.isEmpty() || full != null || tour != null || tab != SONG); }

    /** Where the new page grows from, or null when it only fades in. */
    private float[] grow;
    private long turnAt;

    void colours() {
        int seed = Styles.COLOURS[Project.range(s.project.style, 0, Styles.COLOURS.length - 1)];
        if (Build.VERSION.SDK_INT >= 31 && s.flag("wallpaper", true)) seed = getContext().getColor(android.R.color.system_accent1_500);
        int theme = s.prefs.getInt("theme", 0); // 0 follows the phone, 1 light, 2 dark
        boolean night = (getResources().getConfiguration().uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK)
                == android.content.res.Configuration.UI_MODE_NIGHT_YES;
        boolean dark = theme == 2 || theme == 0 && night;
        if (look.seed != seed || look.dark != dark || look.on == 0) look.set(seed, dark);
        if (Build.VERSION.SDK_INT >= 30 && getWindowInsetsController() != null) {
            int bars = android.view.WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS | android.view.WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
            getWindowInsetsController().setSystemBarsAppearance(dark ? 0 : bars, bars);
        }
    }

    @Override public void changed() { check(); invalidate(); }

    // ---- playing ----

    /** Finger on a key or pad: heard at once, and recorded when recording is on. key: MIDI note or pad number. */
    void press(int t, int key, float vel, float y) {
        s.engine.press(t, key, vel, y);
        host.wake();
        recorder.down(t, key, vel);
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

    void setPlaying(boolean on) {
        if (on && !s.engine.song) { // nothing chosen yet: play the selected scene
            boolean any = false;
            for (int t = 0; t < project().tracks.length; t++) any |= s.engine.sceneOf(t) >= 0 || s.engine.queuedOf(t) >= 0;
            if (!any) s.engine.launchScene(scene);
        }
        host.setPlaying(on);
        invalidate();
    }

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

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) { dp = getResources().getDisplayMetrics().density; width = w / dp; height = h / dp; }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets in) {
        if (Build.VERSION.SDK_INT >= 30) {
            Insets i = in.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            insetL = i.left / dp; insetT = i.top / dp; insetR = i.right / dp; insetB = i.bottom / dp;
        } else {
            insetL = in.getSystemWindowInsetLeft() / dp; insetT = in.getSystemWindowInsetTop() / dp;
            insetR = in.getSystemWindowInsetRight() / dp; insetB = in.getSystemWindowInsetBottom() / dp;
        }
        invalidate();
        return in;
    }

    @Override protected void onConfigurationChanged(android.content.res.Configuration c) { super.onConfigurationChanged(c); colours(); invalidate(); }

    private static final int S_PLAY = 1, S_RECORD = 2, S_TEMPO = 3, S_TAB = 5, S_TITLE = 6, S_UNDO = 7, S_REDO = 8, S_MORE = 9, S_MODE = 10,
            S_CLOSE = 11, S_SCRIM = 12, S_HELP = 13, S_SAID = 14, S_GRIP = 15, S_NOTHING = 16, S_GUIDE = 17, S_TRACK = 18, S_ADD = 19, S_BACK = 20;

    @Override protected void onDraw(Canvas canvas) {
        check();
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
        if (tour != null && full == null && sheets.isEmpty()) { u.owner(tour); tour.draw(u, insetL, insetT, width - insetR, height - insetB); }
        drawSheets(now);
        drawSaid(now);
        canvas.restore();
        drawing = false;
        if (s.engine.ended && !s.engine.isPlaying()) { s.engine.ended = false; host.setPlaying(false); }
        boolean busy = s.engine.isPlaying() || s.engine.hasWork() || s.exportProgress >= 0 || now - sheetAt < 260 || now - turnAt < 260 || sheetDrop > 0 || rolling || now - lastTouch < 1500;
        if (busy) postInvalidateOnAnimation();
        else if (said != null) postInvalidateDelayed(300);
        for (int t = 0; t < s.engine.peakL.length; t++) { s.engine.peakL[t] *= 0.88f; s.engine.peakR[t] *= 0.88f; }
        for (int t = 0; t < s.project.tracks.length; t++) { float[] p = s.engine.padPeaks(t); for (int i = 0; i < p.length; i++) p[i] *= 0.86f; }
    }

    private void drawTall() {
        float l = insetL, r = width - insetR, b = height - insetB, nav = b - 60, bar = nav - 52;
        top(l, insetT, r);
        float t = insetT + 50;
        if (tab == TRACK || part(tab)) { strip(l, t, r); t += 46; }
        page(l, t, r, bar);
        u.owner(shell);
        u.fill.setColor(look.container);
        u.c.drawRect(0, bar, width, height, u.fill);
        transport(l + 12, bar, r - 12);
        float w = (r - l) / TABS.length;
        for (int i = 0; i < TABS.length; i++) tabItem(i, l + w * (i + 0.5f), nav, w);
    }

    private void tabItem(int i, float cx, float t, float w) {
        boolean on = TAB_PAGE[i] == tab || i == 1 && part(tab);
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
        float h = (b - insetT) / TABS.length;
        for (int i = 0; i < TABS.length; i++) tabItem(i, l + 32, insetT + h * i + (h - 52) / 2, 64);
        float mid = Math.max(rail + 200, r - 430);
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
        if (part(tab)) { u.iconButton(S_BACK, 0, l + 26, t + 22, "left", false, true); l += 44; }
        Ui.Scroll q = u.scroll("tracks", l, t, r, t + 46, stripWide, 46, -1);
        Project.Track[] ks = project().tracks;
        float x = l + 12 - q.x, from = x;
        for (int i = 0; i < ks.length; i++) {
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
        if (part(tab)) { u.iconButton(S_BACK, 0, l + 30, t + 20, "left", false, true); t += 42; }
        Project.Track[] ks = project().tracks;
        Ui.Scroll q = u.scroll("track column", l, t, l + 56, b, 56, ks.length * 42 + 50, -1);
        float y = t + 2 - q.y;
        for (int i = 0; i < ks.length; i++, y += 42) chip(i, l + 10, y, l + 50, y + 36, false);
        if (ks.length < Project.MAX_TRACKS) u.iconButton(S_ADD, 0, l + 30, y + 18, "plus", false, true);
        u.endScroll();
    }

    private void chip(int i, float l, float t, float r, float b, boolean named) {
        Project.Track k = project().tracks[i];
        boolean on = i == track, heard = project().audible(i);
        int back = on ? look.trackBox(i) : u.hot(S_TRACK, i, 0) ? look.high : look.container, ink = on ? look.onTrackBox(i) : heard ? look.track(i) : look.faint;
        u.round(l, t, r, b, 10, back);
        u.icon(Icons.track(k), l + (named ? 17 : 20), (t + b) / 2 - 1, 17, ink);
        if (named) u.text(k.name, l + 31, (t + b) / 2 - 1, Ui.SMALL, on ? ink : heard ? look.soft : look.faint, Ui.LEFT, r - l - 37);
        float level = heard ? level(Math.max(s.engine.peakL[i], s.engine.peakR[i])) : 0;
        if (level > 0) u.round(l + 8, b - 5, l + 8 + (r - l - 16) * level, b - 3, 1, look.track(i));
        u.hit(S_TRACK, i, 0, l - 3, t - 4, r + 3, b + 4);
    }

    private void top(float l, float t, float r) {
        u.owner(shell);
        float cy = t + 25, x = r - 24;
        if (said != null && u.now - saidAt <= 4500 && sheets.isEmpty()) { message(l + 8, t + 3, r - 8, t + 47); return; }
        u.iconButton(S_MORE, 0, x, cy, "more", false, true);
        u.iconButton(S_REDO, 0, x - 42, cy, "redo", false, s.canRedo());
        u.iconButton(S_UNDO, 0, x - 84, cy, "undo", false, s.canUndo());
        float room = x - 84 - 24 - l - 16 - 22;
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
        float x = l + 86;
        if (recorder.on) u.round(x - 19, cy - 19, x + 19, cy + 19, 19, look.error);
        u.dot(x, cy, 6.5f, recorder.on ? look.onError : look.error);
        u.hit(S_RECORD, 0, 0, x - 22, t, x + 22, t + 52);
        x += 30;
        boolean song = s.engine.song;
        String where = "1.1";
        if (tick >= 0) where = (int) (tick / Project.BAR) + 1 + "." + ((int) (tick / 96) % 4 + 1);
        else if (song) where = s.engine.startBar + 1 + ".1";
        float room = r - 44 - 66 - x - 14;
        String name = heardName();
        if (u.hot(S_MODE, 0, 0)) u.round(x - 8, cy - 21, x + room + 12, cy + 21, 10, look.highest);
        u.text(name, x, cy - 8, Ui.LABEL, look.on, Ui.LEFT, room - 14);
        u.icon("down", x + Math.min(room - 14, u.width(name, Ui.LABEL)) + 9, cy - 7, 13, look.soft);
        String line = (song ? "Song, bar " : "Scene, bar ") + where;
        u.text(u.width(line, Ui.TINY) > room + 8 ? "Bar " + where : line, x, cy + 11, Ui.TINY, look.faint, Ui.LEFT, room + 8);
        u.hit(S_MODE, 0, 0, x - 8, t, x + room + 12, t + 52);
        u.iconButton(S_GUIDE, 0, r - 18, cy, "help", tour != null, true);
        u.spot("bar", l - 4, t + 2, r, t + 50);
        x = r - 44;
        u.text("" + project().bpm, x - 10, cy - 7, Ui.HEAD, look.on, Ui.RIGHT);
        u.text("tempo", x - 10, cy + 11, Ui.TINY, look.faint, Ui.RIGHT);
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

    // ---- the tour ----

    /** Explains the page that is open, or null. Waits while a sheet is open. */
    Tour tour;

    void startTour() {
        closeSheets();
        tour = new Tour();
        tour.v = this;
        covered();
        invalidate();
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
        float full = top.height(w) + 58 + insetB, h = Math.min(full, height - insetT - (wide() ? 4 : 28));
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
                case S_GUIDE: startTour(); break;
                case S_TRACK: if (a == track) StudioView.this.open(new TrackSheet(a)); else select(a, -1); break;
                case S_ADD: ((SongScreen) pages[SONG]).addTrack(); break;
                case S_BACK: go(TRACK); break;
                case S_TAB: go(TAB_PAGE[a]); break;
                case S_TITLE: StudioView.this.open(new SongsSheet()); break;
                case S_UNDO: s.undo(); break;
                case S_REDO: s.redo(); break;
                case S_MORE: StudioView.this.open(new MoreSheet()); break;
                case S_MODE: chooseHeard(); break;
                case S_CLOSE: case S_SCRIM: closeSheet(); break;
                case S_HELP: StudioView.this.open(new HelpSheet(topSheet().help())); break;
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
        else if (act == MotionEvent.ACTION_CANCEL) for (int k = 0; k < fingers.length; k++) if (fingers[k] != null) up(k, fingers[k], true);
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
