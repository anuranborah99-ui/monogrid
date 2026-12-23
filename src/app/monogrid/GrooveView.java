package app.monogrid;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Build;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The whole interface. Every frame draws the screen and records what can be touched where,
 * so drawing and touch can never disagree.
 */
final class GrooveView extends View implements Session.Listener {
    interface Host {
        void setPlaying(boolean on);
        void tap(int track, int vel, int note);
        void press(int track, int vel, int note);
        void letGo(int track, int note);
        long heardFrame();
        void share();
        void sheetOpen(boolean open);
    }

    private static final int T = Project.TRACKS;
    static final int TAB_STEPS = 0, TAB_SOUND = 1, TAB_FX = 2, TAB_SONG = 3, TAB_LIVE = 4;
    private static final String[] TABS = {"Beat", "Sound", "Mix", "Song", "Play"}, TAB_ICONS = {"grid", "tune", "mixer", "song", "KEYS"};
    private static final int[] TAB_ORDER = {TAB_STEPS, TAB_SOUND, TAB_LIVE, TAB_FX, TAB_SONG};
    static final int NONE = 0, KITS = 1, PROJECTS = 2, STEP = 3, GENERATE = 4, EXPORT = 5, HELP = 6, VISUAL = 7, LESSON = 8, QUESTS = 9, ENGINE = 10;
    private static final String[] TRACK_PARAMS = {"Level", "Pitch", "Decay", "Pan", "Filter", "Drive", "Echo", "Reverb"};
    private static final String[] MASTER_PARAMS = {"Level", "Swing", "Filter", "Drive", "Duck", "Echo", "Repeat", "Room"};
    private static final String[] TIMES = {"1/16", "1/8", "1/8.", "1/4", "1/4."};
    private static final String[] DREAM = {"Density", "Motion", "Colour", "Space"};

    // What a touch area does.
    static final int H_BLOCK = 0, H_STEP = 1, H_ROW = 2, H_PAGE = 3, H_LEN = 4, H_FOLLOW = 5, H_TAB = 6, H_SLIDER = 7,
            H_PLAY = 8, H_BPM = 9, H_NUDGE = 10, H_MUTE = 11, H_SOLO = 12, H_GEN = 13, H_BANK = 14, H_COPY = 15,
            H_PASTE = 16, H_CLEAR = 17, H_CHAIN = 18, H_CHAIN_ADD = 19, H_MODE = 20, H_EXPORT = 21, H_KITS = 22,
            H_PROJECTS = 23, H_UNDO = 24, H_CLOSE = 25, H_USE_KIT = 26, H_DEMO = 27, H_SLOT = 28, H_DELETE = 29,
            H_STEP_VALUE = 30, H_STEP_OFF = 31, H_EUCLID = 32, H_VARY = 33, H_CLEAR_TRACK = 34, H_RENDER = 35,
            H_SHARE = 36, H_CANCEL = 37, H_AUDITION = 38,
            H_HELP = 39, H_TOUR = 40, H_EXPLAIN = 41, H_CARD_END = 42, H_CARD_NEXT = 43, H_CARD_BACK = 44, H_VISUAL = 45, H_VIS_STYLE = 46,
            H_LIVE = 47, H_TEMPO_TAP = 48, H_LATCH = 49, H_EVOLVE = 50, H_SHIFT = 51, H_HUMANISE = 52, H_NEW_BEAT = 53,
            H_NEW_TUNE = 54, H_QUESTS = 55, H_QUEST = 56, H_LESSON_GO = 57, H_WHY = 58, H_QUEST_EXIT = 59, H_LAYER = 60,
            H_ENGINE = 61, H_USE_ENGINE = 62, H_PRESET = 63, H_CHORD = 64, H_ARP = 65, H_KEY = 66, H_PAD = 67, H_REC = 68,
            H_PLAYMODE = 69, H_SCENE = 70, H_MORPH = 71, H_MIXMODE = 72, H_KITMODE = 73, H_ROOT = 74, H_SCALE = 75, H_COLOURS = 76;

    private static final String[][] LIVE = {{"Repeat", "1/4"}, {"Repeat", "1/8"}, {"Repeat", "1/16"}, {"Repeat", "1/32"},
        {"Reverse", ""}, {"Tape", "stop"}, {"Crush", ""}, {"Echo", "out"}, {"Dive", ""}, {"Rise", ""}, {"No", "kick"}, {"Drum", "fill"},
        {"Half", "speed"}, {"Gate", ""}, {"Wobble", ""}, {"Freeze", ""}};

    static final class Hit {
        float l, t, r, b;
        int kind, a, v;
        boolean has(float x, float y) { return x >= l && x < r && y >= t && y < b; }
        void copy(Hit o) { l = o.l; t = o.t; r = o.r; b = o.b; kind = o.kind; a = o.a; v = o.v; }
    }

    private static final int G_TAP = 0, G_VELOCITY = 1, G_PAINT = 2, G_DONE = 3;

    private final class Finger implements Runnable {
        final Hit hit = new Hit();
        boolean down, moved, wasOn;
        int mode;
        float x, y, start;
        int note, step; // for the note a finger is holding, and where it began
        long since;
        @Override public void run() { if (down) held(this); }
    }

    private final Session s;
    private final Host host;
    private final Look k = new Look();
    private final Hit[] hits = new Hit[256];
    private int hitCount;
    private final Finger[] fingers = new Finger[10];
    private final Rect inset = new Rect();
    private final Rect gestureArea = new Rect();
    private final Random random = new Random();

    // View state. Package-private so tests can look at it.
    int tab, sheet, track, edit, page, stepEdit;
    boolean follow = true;
    private int euclidHits = 4, euclidShift, confirmDelete = -1;
    private Project.Pattern clipboard;
    private int playStep = -1, playPattern = -1, playChain = -1;
    private long lastTapTime;
    private int lastTapHit = -1;
    private final Project[] slotInfo = new Project[Session.SLOTS];

    private final Visuals visuals = new Visuals();
    int visual;
    private float playAt = -1;

    // Play, mix and sound screens.
    int playMode, mixMode, kitMode;
    boolean recording;
    float morph;
    private final float[] volumes = new float[T];

    // Live effects.
    private boolean latch, usedLive;
    private int latched;
    private final long[] beats = new long[6];
    private int beatCount;

    // Evolving: each pattern's original, and the version last made from it.
    boolean evolving;
    private final Project.Pattern[] seeds = new Project.Pattern[Project.PATTERNS], made = new Project.Pattern[Project.PATTERNS];
    private Project evolveProject;
    private int evolvePass, lastStep = -1, lastPattern = -1;

    // Quests. quest: the one being played, or -1.
    int quest = -1;
    boolean questWon;
    private long questWonAt;

    // Help. tour: current stop or -1. explaining: taps describe a control instead of using it.
    int tour = -1;
    boolean explaining, welcome;
    String[] explained;
    private final Hit pointed = new Hit();

    private float u;           // one design unit in pixels
    private int accent;
    private float shown = -1;  // accent colour while it blends to a new kit
    private int fromColor;
    private final float[] level = new float[T];
    private long lastFrame;

    GrooveView(Context c, Session session, Host host) {
        super(c);
        s = session;
        this.host = host;
        s.listener = this;
        welcome = s.firstRun();
        edit = s.engine.pattern;
        accent = seed();
        for (int i = 0; i < hits.length; i++) hits[i] = new Hit();
        for (int i = 0; i < fingers.length; i++) fingers[i] = new Finger();
        setHapticFeedbackEnabled(false);
        setContentDescription("Monogrid drum machine");
    }

    @Override public WindowInsets onApplyWindowInsets(WindowInsets w) {
        if (Build.VERSION.SDK_INT >= 30) {
            Insets i = w.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
            inset.set(i.left, i.top, i.right, i.bottom);
        } else {
            inset.set(w.getSystemWindowInsetLeft(), w.getSystemWindowInsetTop(),
                    w.getSystemWindowInsetRight(), w.getSystemWindowInsetBottom());
        }
        invalidate();
        return super.onApplyWindowInsets(w);
    }

    @Override public void changed() { invalidate(); }

    private void hit(float l, float t, float r, float b, int kind, int a, int v) {
        if (hitCount == hits.length) return;
        Hit h = hits[hitCount++];
        h.l = l; h.t = t; h.r = r; h.b = b; h.kind = kind; h.a = a; h.v = v;
    }

    private boolean pressed(int kind, int a) {
        for (Finger f : fingers) if (f.down && f.hit.kind == kind && f.hit.a == a) return true;
        return false;
    }

    private void button(Canvas c, float l, float t, float r, float b, String label, String icon, int style, boolean enabled, int kind, int a) {
        k.button(c, l, t, r, b, label, icon, style, enabled && pressed(kind, a), enabled);
        if (enabled) hit(l, t, r, b, kind, a, 0);
    }

    // ---- frame ----

    @Override protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        boolean animate = s.engine.isPlaying() || s.exportProgress >= 0;

        int target = seed();
        if (accent != target) {
            if (shown < 0) { shown = 0; fromColor = accent; }
            shown += dt * 4;
            accent = shown >= 1 ? target : Look.mix(fromColor, target, shown);
            animate |= shown < 1;
            if (shown >= 1) shown = -1;
        } else shown = -1;
        k.colours(accent);

        for (int t = 0; t < T; t++) {
            float p = s.engine.peak[t];
            s.engine.peak[t] = 0;
            level[t] = Math.max(p, level[t] - dt * 3.2f);
            if (level[t] > 0.01f) animate = true; else level[t] = 0;
        }
        locate();
        if (quest >= 0) { checkQuest(); animate |= sheet == NONE || questWon; }
        if (sheet == LESSON) animate = true;
        animate |= visuals.update(dt, level) && sheet == VISUAL;

        c.drawColor(k.surface);
        hitCount = 0;
        float x0 = inset.left, y0 = inset.top, x1 = getWidth() - inset.right, y1 = getHeight() - inset.bottom;
        float d = getResources().getDisplayMetrics().density, w = (x1 - x0) / d, h = (y1 - y0) / d;
        boolean wide = w > h * 1.15f;
        float scale = wide ? Math.min(w / 720, h / 345) : Math.min(w / 360, h / 660);
        u = k.u = d * Math.max(0.7f, Math.min(1.7f, scale));
        float m = 12 * u;
        if (sheet == VISUAL) visual(c, x0 + m, y0 + 6 * u, x1 - m, y1 - 8 * u);
        else if (wide) landscape(c, x0 + 6 * u, y0 + 6 * u, x1 - m, y1 - 8 * u);
        else portrait(c, x0 + m, y0 + 4 * u, x1 - m, y1 - 6 * u);

        if (sheet != NONE && sheet != VISUAL) {
            c.drawColor(0xA6000000);
            hitCount = 0;
            hit(0, 0, getWidth(), getHeight(), H_CLOSE, 0, 0);
            sheet(c, x0, y0, x1, y1, wide);
        }
        if (explaining) {
            if (explained != null) k.frame(c, pointed.l, pointed.t, pointed.r, pointed.b, 14, 0xFFFFFFFF, 2.5f);
            boolean low = explained != null && (pointed.t + pointed.b) / 2 > getHeight() / 2f;
            card(c, x0 + m, y0 + m, x1 - m, y1 - m, low, explained == null ? "What does this do?" : explained[0],
                    explained == null ? "Tap any control to find out. Nothing changes while this is open. "
                            + "Tabs still switch, so you can explore every screen." : explained[1], null, null);
        } else if (welcome && sheet == NONE) {
            card(c, x0 + m, y0 + m, x1 - m, y1 - m, false, "Hi, I'm Tick",
                    "I keep time in here. Never made music? I will teach you from zero, one small lesson at a time. "
                            + "If you know your way around, take the tour. You can always find me behind the question mark.",
                    "Tour", "Teach me");
        } else if (tour >= 0 && sheet == NONE) {
            Object[] stop = Help.TOUR[tour];
            boolean area = (Integer) stop[2] < 0;
            Hit at = area ? null : find((Integer) stop[1], (Integer) stop[2], -1);
            for (int i = 0; area && at == null && i < hitCount; i++) if (hits[i].kind == (Integer) stop[1]) at = hits[i];
            if (at != null) {
                pointed.copy(at);
                if (area) for (int i = 0; i < hitCount; i++) if (hits[i].kind == at.kind) {
                    pointed.l = Math.min(pointed.l, hits[i].l); pointed.t = Math.min(pointed.t, hits[i].t);
                    pointed.r = Math.max(pointed.r, hits[i].r); pointed.b = Math.max(pointed.b, hits[i].b);
                }
                k.frame(c, pointed.l - 3 * u, pointed.t - 3 * u, pointed.r + 3 * u, pointed.b + 3 * u, 16, 0xFFFFFFFF, 2.5f);
            }
            boolean low = at != null && (pointed.t + pointed.b) / 2 > getHeight() / 2f;
            card(c, x0 + m, y0 + m, x1 - m, y1 - m, low, (String) stop[3],
                    tour == 0 && pattern().isEmpty() ? Help.EMPTY : (String) stop[4], tour > 0 ? "Back" : null, tour == Help.TOUR.length - 1 ? "Done" : "Next");
        }
        if (animate) postInvalidateOnAnimation(); else lastFrame = 0;
    }

    private int seed() {
        if (s.wallpaper() && Build.VERSION.SDK_INT >= 31) return getContext().getColor(android.R.color.system_accent1_200);
        return Worlds.COLORS[s.project.world];
    }

    /** Help card, placed on the half of the screen away from what it talks about. */
    private void card(Canvas c, float l, float t, float r, float b, boolean top, String title, String body,
                      String back, String next) {
        float w = Math.min(r - l, 400 * u), cx = (l + r) / 2, pad = 16 * u, lh = 18 * u, bh = 42 * u;
        if (sheet == NONE && getHeight() > getWidth()) b -= 122 * u; // keep play and tabs within reach
        l = cx - w / 2;
        r = cx + w / 2;
        float face = 52 * u;
        List<String> lines = k.wrap(body, w - pad * 2 - face, 13.5f);
        float h = pad + 22 * u + Math.max(2, lines.size()) * lh + 12 * u + bh + pad;
        float y = top ? t : b - h;
        k.box(c, l, y, r, y + h, 28, k.highest);
        hit(l, y, r, y + h, H_BLOCK, 0, 0);
        tick(c, l + pad + 18 * u, y + pad + 22 * u, 42 * u);
        k.print(c, title, l + pad + face, y + pad + 7 * u, 16, Look.BOLD, k.on, Look.LEFT);
        for (int i = 0; i < lines.size(); i++) {
            k.print(c, lines.get(i), l + pad + face, y + pad + 22 * u + (i + 0.5f) * lh, 13.5f, Look.REGULAR, k.soft, Look.LEFT);
        }
        float by = y + h - pad - bh, g = 8 * u, bw = (w - pad * 2 - g * 2) / 3;
        if (tour >= 0 && next != null && !welcome) for (int i = 0; i < Help.TOUR.length; i++) { // progress dots
            k.fill.setColor(i == tour ? k.primary : k.outline);
            c.drawCircle(cx + (i - Help.TOUR.length / 2f + 0.5f) * 7 * u, y + h - 7 * u, 1.8f * u, k.fill);
        }
        button(c, l + pad, by, l + pad + bw, by + bh, next == null ? "Close" : "Skip", null, next == null ? Look.FILLED : Look.PLAIN, true, H_CARD_END, 0);
        if (back != null) button(c, l + pad + bw + g, by, l + pad + bw * 2 + g, by + bh, back, null, Look.TONAL, true, H_CARD_BACK, 0);
        if (next != null) button(c, r - pad - bw, by, r - pad, by + bh, next, null, Look.FILLED, true, H_CARD_NEXT, 0);
    }

    private void tick(Canvas c, float cx, float cy, float size) {
        boolean on = playStep >= 0;
        float beat = playAt / 4, frac = on ? beat - (float) Math.floor(beat) : 0;
        k.tick(c, cx, cy, size, on ? frac < 0.25f ? 0.16f * (1 - frac * 4) : -0.04f : 0, on ? playAt * 0.05f : 0, on && playStep % 32 == 30, on);
    }

    /** Replaces the header during a lesson: what to do, how far along, and a way out. */
    private void questBar(Canvas c, float l, float t, float r, float b) {
        Quests.Quest q = Quests.ALL[quest];
        boolean tall = b - t > 70 * u;
        k.box(c, l, t, r, b, 24, questWon ? k.container : k.high);
        float g = 5 * u, pad = 10 * u, size = Math.min(b - t - pad, 48 * u);
        tick(c, l + pad + size / 2, tall ? t + pad + size / 2 : (t + b) / 2, size);
        int[] p = Quests.progress(quest, s.project, s.engine, usedLive, !s.exported.isEmpty());
        float x = l + pad * 2 + size, bw = 56 * u, bh = Math.min(34 * u, b - t - 6 * u);
        float by = tall ? b - bh - 6 * u : (t + b - bh) / 2, bx = r - bw * 3 - g * 2 - 8 * u;
        button(c, bx, by, bx + bw, by + bh, "Why?", null, Look.PLAIN, true, H_WHY, 0);
        button(c, bx + bw + g, by, bx + bw * 2 + g, by + bh, "Undo", null, Look.PLAIN, s.canUndo(), H_UNDO, 0);
        button(c, bx + bw * 2 + g * 2, by, bx + bw * 3 + g * 2, by + bh, "Exit", null, Look.TONAL, true, H_QUEST_EXIT, 0);
        List<String> lines = k.wrap(questWon ? "Well done!" : q.goal, (tall ? r - pad : bx - g) - x, tall ? 14 : 12);
        float lh = (tall ? 18 : 14) * u, y = tall ? t + 17 * u : (t + b) / 2 - (lines.size() - 1) * lh / 2;
        for (int i = 0; i < lines.size() && i < 3; i++) k.print(c, lines.get(i), x, y + i * lh, tall ? 14 : 12, Look.MEDIUM, k.on, Look.LEFT);
        if (!tall) return;
        float w = Math.min(15 * u, (bx - g - x) / p[1]); // one dot per thing to do
        for (int i = 0; i < p[1]; i++) {
            k.fill.setColor(i < p[0] ? k.primary : k.outline);
            c.drawCircle(x + (i + 0.4f) * w, by + bh / 2, 4.2f * u, k.fill);
        }
    }

    /** Points at the control a lesson is about, when it is not a set of steps. */
    private void questPointer(Canvas c) {
        Quests.Quest q = Quests.ALL[quest];
        if (questWon || q.point < 0) return;
        boolean slider = q.tab == TAB_SOUND || q.tab == TAB_FX;
        int glow = Look.mix(accent, 0xFFFFFFFF, blink());
        if (tab != q.tab) {
            Hit h = find(H_TAB, q.tab, -1);
            if (h != null) k.frame(c, h.l, h.t, h.r, h.b, 20, glow, 2.5f);
            return;
        }
        if (q.point == H_STEP) return;
        for (int i = 0; i < hitCount; i++) {
            Hit h = hits[i];
            if (slider ? h.kind == H_SLIDER && h.a == q.point : h.kind == q.point && q.point != H_LIVE) {
                k.frame(c, h.l - 2 * u, h.t - 2 * u, h.r + 2 * u, h.b + 2 * u, 16, glow, 2.5f);
            }
        }
    }

    /** Full-screen visuals. Tap the picture for the next style, or a sound in Shapes to see it alone. */
    private void visual(Canvas c, float l, float t, float r, float b) {
        float g = 8 * u, by = b - 52 * u, side = 56 * u;
        boolean on = s.engine.isPlaying();
        hit(l, t, r, by - g, H_VIS_STYLE, 0, 0);
        Project.Pattern pt = playPattern >= 0 ? s.project.patterns[playPattern] : pattern();
        visuals.draw(c, k, visual, l, t + 34 * u, r, by - g * 2, s.project, pt, playAt, s.engine.scope, s.engine.scopePos);
        k.print(c, Worlds.NAMES[s.project.world], l + 4 * u, t + 14 * u, 16, Look.BOLD, k.on, Look.LEFT);
        k.print(c, visual == 0 ? "Tap a sound to see it alone" : "Tap for the next one", r - 4 * u, t + 14 * u, 12, Look.REGULAR, k.faint, Look.RIGHT);
        if (visual == 0) for (int i = 0; i < T; i++) {
            float y = visuals.rowsT + i * visuals.rowH;
            hit(visuals.rowsL, y, visuals.rowsR, y + visuals.rowH, H_LAYER, i, 0);
        }
        playButton(c, l, by, l + side * 1.5f, b, 1);
        button(c, l + side * 1.5f + g, by, r - side - g, b, Visuals.NAMES[visual], "right", Look.TONAL, true, H_VIS_STYLE, 1);
        button(c, r - side, by, r, b, null, "close", Look.TONAL, true, H_CLOSE, 0);
    }

    private void playButton(Canvas c, float l, float t, float r, float b, int id) {
        boolean on = s.engine.isPlaying(), down = pressed(H_PLAY, id);
        float beat = playAt >= 0 ? 1 - (playAt / 4 - (float) Math.floor(playAt / 4)) : 0;
        k.box(c, l, t, r, b, on ? 16 : 100, on ? Look.mix(k.primary, 0xFFFFFFFF, down ? 0.2f : 0.18f * beat * beat) : down ? k.highest : k.primary);
        float cx = (l + r) / 2, cy = (t + b) / 2, q = Math.min(9 * u, (b - t) * 0.2f);
        k.fill.setColor(k.onPrimary);
        if (on) k.box(c, cx - q, cy - q, cx + q, cy + q, 3, k.onPrimary);
        else {
            k.path.rewind();
            k.path.moveTo(cx - q * 0.75f, cy - q * 1.15f);
            k.path.lineTo(cx + q * 1.25f, cy);
            k.path.lineTo(cx - q * 0.75f, cy + q * 1.15f);
            k.path.close();
            c.drawPath(k.path, k.fill);
        }
        hit(l, t, r, b, H_PLAY, id, 0);
    }

    private void portrait(Canvas c, float l, float t, float r, float b) {
        float g = 8 * u, y = t;
        if (quest >= 0) questBar(c, l, y, r, y + 98 * u);
        else {
            header(c, l, y, r, y + 42 * u);
            status(c, l, y + 42 * u + g, r, y + 98 * u);
        }
        y += 98 * u + g;
        float nav = b - 56 * u, bar = nav - g - 54 * u, end = bar - g;
        if (tab == TAB_STEPS) {
            float free = end - y - 36 * u - 44 * u - g * 3, grid = Math.min(free * 0.5f, 8 * 54 * u);
            k.box(c, l - 4 * u, y, r + 4 * u, y + grid, 20, k.card);
            grid(c, l, y + 4 * u, r, y + grid - 4 * u);
            y += grid + g;
            pages(c, l, y, r, y + 36 * u);
            y += 36 * u + g;
            strip(c, l, y, r, y + 44 * u);
            y += 44 * u + g;
        } else if (tab == TAB_SOUND || tab == TAB_LIVE) {
            picker(c, l, y, r, y + 46 * u);
            y += 46 * u + g;
        }
        panel(c, l, y, r, end);
        exclude(tab == TAB_STEPS ? t + 98 * u : y, end);
        transport(c, l, bar, r, bar + 54 * u);
        nav(c, l, nav, r, b, false);
        if (quest >= 0) questPointer(c);
    }

    private void landscape(Canvas c, float l, float t, float r, float b) {
        float g = 8 * u, rail = l + 62 * u, x = rail + g, top = t + 42 * u;
        nav(c, l, t, rail, b, true);
        if (quest >= 0) questBar(c, x, t, r, top);
        else {
            header(c, x, t, x + 330 * u, top);
            status(c, x + 330 * u + g, t, r, top);
        }
        float y0 = top + g, low = b - 42 * u, y1 = low - g;
        if (tab == TAB_STEPS) {
            k.box(c, x, y0, r, y1, 20, k.card);
            grid(c, x + 6 * u, y0 + 4 * u, r - 6 * u, y1 - 4 * u);
        } else if (tab == TAB_SOUND || tab == TAB_LIVE) {
            tracks(c, x, y0, x + 128 * u, y1);
            panel(c, x + 128 * u + g, y0, r, y1);
        } else panel(c, x, y0, r, y1);
        exclude(y0, y1);
        float mid = x + 250 * u;
        transport(c, x, low, mid, b);
        pages(c, mid + g, low, r, b);
        if (quest >= 0) questPointer(c);
    }

    /** Asks Android not to read drags on the grid as the back gesture. */
    private void exclude(float t, float b) {
        if ((int) t == gestureArea.top && (int) b == gestureArea.bottom && getWidth() == gestureArea.right) return;
        gestureArea.set(0, (int) t, getWidth(), (int) b);
        setSystemGestureExclusionRects(Collections.singletonList(new Rect(gestureArea)));
    }

    // ---- sections ----

    private void header(Canvas c, float l, float t, float r, float b) {
        float g = 6 * u, bw = b - t, x = r;
        String[] icon = {"help", "undo", "folder"};
        int[] kind = {H_HELP, H_UNDO, H_PROJECTS};
        for (int i = 0; i < 3; i++) {
            boolean can = i != 1 || s.canUndo();
            if (pressed(kind[i], 0)) k.box(c, x - bw, t, x, b, 100, k.highest);
            Icons.draw(c, icon[i], x - bw / 2, (t + b) / 2, 22 * u, can ? k.on : k.outline);
            if (can) hit(x - bw, t, x, b, kind[i], 0, 0);
            x -= bw;
        }
        boolean down = pressed(H_KITS, 0);
        String name = Worlds.NAMES[s.project.world];
        float kr = Math.min(l + k.width(name, 16, Look.BOLD) + 62 * u, x - g);
        k.box(c, l, t, kr, b, down ? 12 : 100, down ? k.highest : k.container);
        Icons.draw(c, "KEYS", l + 22 * u, (t + b) / 2, 20 * u, k.primary);
        k.fit(c, name, l + 38 * u, (t + b) / 2, 16, Look.BOLD, k.on, Look.LEFT, kr - l - 58 * u);
        Icons.draw(c, "down", kr - 14 * u, (t + b) / 2, 15 * u, k.soft);
        hit(l, t, kr, b, H_KITS, 0, 0);
    }

    /** Tick, the pattern letter, the step counter and the live sound. Opens the visuals. */
    private void status(Canvas c, float l, float t, float r, float b) {
        float cy = (t + b) / 2, h = b - t;
        k.box(c, l, t, r, b, 20, pressed(H_VISUAL, 0) ? k.highest : k.card);
        hit(l, t, r, b, H_VISUAL, 0, 0);
        float size = Math.min(h - 6 * u, 40 * u);
        tick(c, l + 10 * u + size / 2, cy, size);
        float x = l + 20 * u + size;
        k.print(c, String.valueOf((char) ('A' + edit)), x, cy, 24, Look.BOLD, k.primary, Look.LEFT);
        x += 24 * u;
        String count = (playStep >= 0 ? playStep + 1 : "-") + " / " + (playStep >= 0 ? s.project.patterns[playPattern].length : pattern().length);
        String mode = s.engine.songMode ? "Song" : s.engine.queued >= 0 && s.engine.isPlaying()
                ? "Next: " + (char) ('A' + s.engine.queued) : evolving ? "Evolving" : "Loop";
        k.print(c, count, x, cy - 7.5f * u, 12, Look.MEDIUM, k.on, Look.LEFT);
        k.print(c, mode, x, cy + 8 * u, 11, Look.REGULAR, k.faint, Look.LEFT);
        wave(c, x + 62 * u, r - 16 * u, cy, h * 0.40f);
    }

    /** The sound itself, as a ribbon mirrored around the middle. */
    private void wave(Canvas c, float l, float r, float cy, float amp) {
        if (r - l < 30 * u) return;
        int n = Math.max(8, (int) ((r - l) / (5 * u)));
        int at = s.engine.scopePos;
        for (int i = 0; i < n; i++) {
            float top = 0;
            for (int j = 0; j < 40; j++) top = Math.max(top, Math.abs(s.engine.scope[at - (n - i) * 40 + j + 4096 & 2047]));
            if (!s.engine.isPlaying() && level[track] == 0) top = 0;
            float x = l + (i + 0.5f) * (r - l) / n, h = Math.max(1.4f * u, Math.min(1, top * 1.15f) * amp);
            k.box(c, x - 1.4f * u, cy - h, x + 1.4f * u, cy + h, 2, Look.mix(k.outline, k.primary, 0.25f + 1.2f * top * (0.4f + 0.6f * i / n)));
        }
    }

    private int ink(int t) { return Look.INKS[t]; }

    /** Eight tracks by sixteen steps. Cells are tappable once they are big enough for a finger. */
    private void grid(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        Project.Pattern pt = pattern();
        float label = 42 * u, rowH = (b - t) / T, x0 = l + label;
        boolean direct = (r - x0) / 16 >= 30 * u;
        float right = direct ? r - 74 * u : r - 2 * u;
        float cw = (right - x0) / 16, gap = Math.max(2 * u, cw * 0.1f);
        int from = page * 16;
        int head = playPattern == edit && playStep >= from && playStep < from + 16 ? playStep - from : -1;
        boolean beyond = from >= pt.length;
        if (head >= 0) k.box(c, x0 + head * cw, t, x0 + (head + 1) * cw, b, 6, k.highest);
        for (int i = 0; i < T; i++) {
            float y = t + i * rowH, y2 = y + rowH, cy = (y + y2) / 2;
            boolean audible = p.audible(i), sel = i == track;
            float lit = audible ? Math.min(1, level[i] * 1.6f) : 0;
            int color = audible ? ink(i) : k.outline;
            float is = Math.min(rowH - 2 * u, 36 * u);
            k.box(c, l, cy - is / 2, l + 36 * u, cy + is / 2, 10, sel ? color : Look.mix(k.card, color, 0.05f + 0.4f * lit));
            Icons.sound(c, p, i, l + 18 * u, cy, Math.min(21 * u, is * 0.78f), sel ? k.onPrimary : color);
            hit(l, y, direct ? x0 : right, y2, H_ROW, i, 0);
            float ch = Math.min(rowH - gap, cw * 1.7f);
            for (int n = 0; n < 16; n++) {
                float x = x0 + n * cw;
                cell(c, pt, i, from + n, x + gap / 2, cy - ch / 2, x + cw - gap / 2, cy + ch / 2, audible, n == head, beyond);
                if (direct && !beyond) hit(x, y, x + cw, y2, H_STEP, i, from + n);
            }
            if (direct) {
                float q = Math.min(rowH - 3 * u, 34 * u) / 2;
                toggle(c, right + 22 * u, cy, q, "mute", p.mute[i], H_MUTE, i);
                toggle(c, right + 57 * u, cy, q, "solo", p.solo[i], H_SOLO, i);
            }
        }
    }

    private void toggle(Canvas c, float cx, float cy, float q, String icon, boolean on, int kind, int a) {
        k.box(c, cx - q, cy - q, cx + q, cy + q, on ? 9 : 100, on ? k.primary : pressed(kind, a) ? k.highest : k.high);
        Icons.draw(c, icon, cx, cy, q * 1.15f, on ? k.onPrimary : k.soft);
        hit(cx - q, cy - q, cx + q, cy + q, kind, a, 0);
    }

    private void cell(Canvas c, Project.Pattern pt, int t, int i, float l, float tp, float r, float b,
                      boolean audible, boolean head, boolean beyond) {
        int v = pt.vel[t][i];
        if (v == 0 || beyond) {
            k.box(c, l, tp, r, b, 5, beyond ? k.card : head ? k.outline : i % 4 == 0 ? k.highest : k.high);
            if (wanted(t, i)) k.frame(c, l, tp, r, b, 5, Look.mix(k.card, 0xFFFFFFFF, blink()), 1.5f);
            return;
        }
        int full = audible ? ink(t) : k.outline;
        int color = Look.mix(k.highest, full, 0.35f + 0.65f * v / 100f);
        if (head && audible) color = Look.mix(full, 0xFFFFFFFF, 0.6f);
        int rolls = Math.max(1, pt.roll[t][i]);
        float gap = rolls > 1 ? 1.3f * u : 0, w = (r - l - gap * (rolls - 1)) / rolls;
        boolean maybe = pt.chance[t][i] < 100;
        for (int n = 0; n < rolls; n++) {
            float x = l + n * (w + gap);
            if (maybe) {
                k.box(c, x, tp, x + w, b, 5, Look.mix(k.highest, full, 0.22f));
                k.box(c, x, b - (b - tp) * pt.chance[t][i] / 100f, x + w, b, 5, color);
            } else k.box(c, x, tp, x + w, b, rolls > 1 ? 3 : 5, color);
        }
        int note = pt.note[t][i];
        if (note != 0) { // a line, higher for higher notes
            float ny = (tp + b) / 2 - (b - tp) * 0.36f * Math.max(-12, Math.min(12, note)) / 12f;
            k.box(c, l + 2 * u, ny - 1.2f * u, r - 2 * u, ny + 1.2f * u, 2, k.onPrimary);
        }
    }

    private void pages(Canvas c, float l, float t, float r, float b) {
        Project.Pattern pt = pattern();
        float g = 6 * u, lw = 74 * u, fw = 44 * u, w = (r - l - lw - fw - g * 5) / 4;
        for (int i = 0; i < 4; i++) {
            float x = l + i * (w + g);
            boolean in = i * 16 < pt.length, on = i == page && in;
            button(c, x, t, x + w, b, in ? String.valueOf(i + 1) : null, in ? null : "plus", on ? Look.FILLED : in ? Look.TONAL : Look.OUTLINED, true, H_PAGE, i);
            if (playPattern == edit && playStep >= 0 && playStep / 16 == i) {
                float q = x + 10 * u + (w - 20 * u) * (playStep % 16) / 15f;
                k.box(c, q - 3 * u, b - 6 * u, q + 3 * u, b - 3.5f * u, 2, on ? k.onPrimary : k.primary);
            }
        }
        float x = l + 4 * (w + g);
        button(c, x, t, x + lw, b, pt.length + " steps", null, Look.OUTLINED, true, H_LEN, 0);
        button(c, r - fw, t, r, b, null, "loop", follow ? Look.TONAL : Look.OUTLINED, true, H_FOLLOW, 0);
    }

    /** The selected sound: hear it, mute it, solo it, or let the generator write for it. */
    private void strip(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        float q = (b - t) / 2, cy = (t + b) / 2, gw = 92 * u, wr = r - gw - 6 * u - q * 4 - 14 * u;
        k.box(c, l, t, wr, b, 100, pressed(H_AUDITION, 0) ? k.highest : k.card);
        Icons.sound(c, p, track, l + 24 * u, cy, 24 * u, ink(track));
        k.fit(c, Look.nice(p.sound(track)), l + 44 * u, cy, 15, Look.BOLD, k.on, Look.LEFT, wr - l - 54 * u);
        hit(l, t, wr, b, H_AUDITION, 0, 0);
        toggle(c, wr + 6 * u + q, cy, q - 2 * u, "mute", p.mute[track], H_MUTE, track);
        toggle(c, wr + 10 * u + q * 3, cy, q - 2 * u, "solo", p.solo[track], H_SOLO, track);
        button(c, r - gw, t, r, b, "Create", "magic", Look.TONAL, true, H_GEN, 0);
    }

    /** The eight sounds as one row of pictures. */
    private void picker(Canvas c, float l, float t, float r, float b) {
        float g = 5 * u, w = (r - l - g * 7) / 8;
        for (int i = 0; i < T; i++) {
            float x = l + i * (w + g);
            boolean sel = i == track, on = s.project.audible(i);
            int color = on ? ink(i) : k.outline;
            float lit = on ? Math.min(1, level[i] * 1.5f) : 0;
            k.box(c, x, t, x + w, b, sel ? 14 : 100, sel ? color : Look.mix(k.high, color, 0.45f * lit));
            Icons.sound(c, s.project, i, x + w / 2, (t + b) / 2, Math.min(24 * u, w * 0.6f), sel ? k.onPrimary : color);
            hit(x, t, x + w, b, H_ROW, i, 0);
        }
    }

    /** The eight sounds as a named list, for wide screens. */
    private void tracks(Canvas c, float l, float t, float r, float b) {
        float g = 3 * u, h = (b - t - g * 7) / 8;
        for (int i = 0; i < T; i++) {
            float y = t + i * (h + g);
            boolean sel = i == track, on = s.project.audible(i);
            int color = on ? ink(i) : k.outline;
            k.box(c, l, y, r, y + h, sel ? 10 : 100, sel ? color : Look.mix(k.card, color, on ? 0.4f * Math.min(1, level[i] * 1.5f) : 0));
            Icons.sound(c, s.project, i, l + 20 * u, y + h / 2, Math.min(20 * u, h * 0.8f), sel ? k.onPrimary : color);
            k.fit(c, Look.nice(s.project.sound(i)), l + 38 * u, y + h / 2, 12.5f, Look.MEDIUM, sel ? k.onPrimary : k.on, Look.LEFT, r - l - 46 * u);
            hit(l, y, r, y + h, H_ROW, i, 0);
        }
    }

    private void nav(Canvas c, float l, float t, float r, float b, boolean rail) {
        int n = TABS.length;
        for (int i = 0; i < n; i++) {
            int id = TAB_ORDER[i];
            float x0 = rail ? l : l + (r - l) * i / n, x1 = rail ? r : l + (r - l) * (i + 1) / n;
            float y0 = rail ? t + (b - t) * i / n : t, y1 = rail ? t + (b - t) * (i + 1) / n : b;
            float cx = (x0 + x1) / 2, cy = (y0 + y1) / 2;
            boolean on = id == tab;
            float pw = on ? 29 * u : 20 * u;
            if (on || pressed(H_TAB, id)) k.box(c, cx - pw, cy - 25 * u, cx + pw, cy + 5 * u, 100, on ? k.container : k.high);
            Icons.draw(c, TAB_ICONS[id], cx, cy - 10 * u, 21 * u, on ? k.primary : k.soft);
            k.print(c, TABS[id], cx, cy + 16 * u, 11.5f, on ? Look.BOLD : Look.MEDIUM, on ? k.on : k.soft, Look.CENTRE);
            hit(x0, y0, x1, y1, H_TAB, id, 0);
        }
    }

    private void transport(Canvas c, float l, float t, float r, float b) {
        float g = 8 * u, h = b - t, pw = (r - l) * 0.34f, cy = (t + b) / 2, rec = h;
        playButton(c, l, t, l + pw, b, 0);
        boolean down = pressed(H_REC, 0);
        float x = l + pw + g;
        k.box(c, x, t, x + rec, b, recording ? 14 : 100, recording ? 0xFFFF5A52 : down ? k.highest : k.high);
        k.fill.setColor(recording ? 0xFFFFFFFF : 0xFFFF7A72);
        c.drawCircle(x + rec / 2, cy, h * 0.15f * (recording ? 0.85f + 0.3f * blink() : 1), k.fill);
        hit(x, t, x + rec, b, H_REC, 0, 0);
        x += rec + g;
        k.box(c, x, t, r, b, 100, k.card);
        float nw = Math.min(h, (r - x) * 0.3f);
        button(c, x, t, x + nw, b, null, "minus", Look.PLAIN, true, H_NUDGE, -1);
        button(c, r - nw, t, r, b, null, "plus", Look.PLAIN, true, H_NUDGE, 1);
        float mid = (x + r) / 2;
        String bpm = String.valueOf(s.project.bpm);
        if (h > 48 * u) {
            k.print(c, bpm, mid, cy - 6 * u, 22, Look.BOLD, k.on, Look.CENTRE);
            k.print(c, "bpm", mid, cy + 13 * u, 11, Look.REGULAR, k.faint, Look.CENTRE);
        } else k.print(c, bpm, mid, cy, 18, Look.BOLD, k.on, Look.CENTRE);
        hit(x + nw, t, r - nw, b, H_BPM, 0, 0);
    }

    private void panel(Canvas c, float l, float t, float r, float b) {
        switch (tab) {
            case TAB_STEPS: keys(c, l, t, r, b); break;
            case TAB_SOUND: sound(c, l, t, r, b); break;
            case TAB_FX: mix(c, l, t, r, b); break;
            case TAB_LIVE: play(c, l, t, r, b); break;
            default: song(c, l, t, r, b);
        }
    }

    /** Sixteen big keys for the selected track, one beat per row. */
    private void keys(Canvas c, float l, float t, float r, float b) {
        Project.Pattern pt = pattern();
        float g = 6 * u, w = (r - l - g * 3) / 4, h = Math.min((b - t - g * 3) / 4, 78 * u);
        boolean beyond = page * 16 >= pt.length;
        int full = s.project.audible(track) ? ink(track) : k.outline;
        for (int n = 0; n < 16; n++) {
            int i = page * 16 + n;
            float x = l + (n % 4) * (w + g), y = t + (n / 4) * (h + g), x2 = x + w, y2 = y + h;
            int v = beyond ? 0 : pt.vel[track][i];
            boolean head = playPattern == edit && playStep == i, down = pressed(H_STEP, track) && isDown(H_STEP, track, i);
            int ink;
            if (v > 0) {
                int color = head ? Look.mix(full, 0xFFFFFFFF, 0.6f) : Look.mix(k.highest, full, 0.4f + 0.6f * v / 100f);
                k.box(c, x, y, x2, y2, down ? 10 : 18, color);
                ink = v > 15 || head ? k.onPrimary : k.on;
                float gx = x2 - 9 * u, g0 = y2 - 9 * u, tall = h - 18 * u; // level gauge
                k.box(c, gx, g0 - tall, gx + 3.5f * u, g0, 2, Look.mix(color, k.onPrimary, 0.22f));
                k.box(c, gx, g0 - tall * v / 100f, gx + 3.5f * u, g0, 2, ink);
            } else {
                k.box(c, x, y, x2, y2, down ? 10 : 18, beyond ? k.card : n % 4 == 0 ? k.highest : k.high);
                ink = beyond ? k.outline : n % 4 == 0 ? k.soft : k.faint;
            }
            if (wanted(track, i)) k.frame(c, x, y, x2, y2, 18, Look.mix(k.high, 0xFFFFFFFF, blink()), 2.5f);
            if (head) k.frame(c, x, y, x2, y2, 18, Look.mix(full, 0xFFFFFFFF, 0.6f), 2);
            boolean roomy = h > 34 * u;
            float up = roomy ? y + 14 * u : (y + y2) / 2, low = y2 - 13 * u;
            k.print(c, String.valueOf(i + 1), x + 11 * u, up, 14, Look.BOLD, ink, Look.LEFT);
            if (v > 0) {
                StringBuilder more = new StringBuilder();
                if (pt.roll[track][i] > 1) more.append('\u00d7').append(pt.roll[track][i]);
                if (pt.chance[track][i] < 100) more.append(more.length() > 0 ? " " : "").append(pt.chance[track][i]).append('%');
                k.print(c, more.toString(), x2 - 14 * u, up, 11, Look.MEDIUM, ink, Look.RIGHT);
                String name = s.project.tonal(track) ? noteName(pt.note[track][i]) : pt.note[track][i] == 0 ? ""
                        : (pt.note[track][i] > 0 ? "+" : "") + pt.note[track][i];
                if (roomy) k.print(c, name, x + 11 * u, low, 12, Look.MEDIUM, ink, Look.LEFT);
                if (roomy && pt.len[track][i] > 1 && s.project.engine[track] != Tones.KIT) { // held notes show their length
                    float len = Math.min(16, pt.len[track][i]) / 16f * (w - 58 * u);
                    k.box(c, x + 34 * u, low - 1.5f * u, x + 34 * u + Math.max(6 * u, len), low + 1.5f * u, 2, ink);
                }
            }
            if (!beyond) hit(x, y, x2, y2, H_STEP, track, i);
        }
    }

    private boolean isDown(int kind, int a, int v) {
        for (Finger f : fingers) if (f.down && f.hit.kind == kind && f.hit.a == a && f.hit.v == v) return true;
        return false;
    }

    private String noteName(int offset) {
        int n = s.project.key + offset + 120;
        return Tones.KEYS[n % 12];
    }

    /** Instrument, preset, macros and the track's own mixer strip. */
    private void sound(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        boolean live = p.engine[track] != Tones.KIT, wide = r - l > (b - t) * 1.5f;
        float g = 8 * u, y = t, right = wide && live ? l + (r - l) * 0.44f : r, rowH = Math.min(44 * u, (b - t) * 0.2f);
        float mid = l + (right - l) * 0.5f;
        k.box(c, l, y, mid - g / 2, y + rowH, 100, pressed(H_ENGINE, 0) ? k.highest : k.container);
        Icons.draw(c, Icons.engine(p.engine[track]), l + 22 * u, y + rowH / 2, 22 * u, ink(track));
        k.fit(c, Tones.NAMES[p.engine[track]], l + 40 * u, y + rowH / 2, 14, Look.BOLD, k.on, Look.LEFT, mid - l - 64 * u);
        Icons.draw(c, "down", mid - g / 2 - 14 * u, y + rowH / 2, 14 * u, k.soft);
        hit(l, y, mid - g / 2, y + rowH, H_ENGINE, 0, 0);
        k.box(c, mid + g / 2, y, right, y + rowH, 100, k.high);
        String preset = live ? Tones.PRESETS[p.engine[track]][p.preset[track]] : Look.nice(p.sound(track));
        k.fit(c, preset, (mid + g / 2 + right) / 2, y + rowH / 2, 14, Look.MEDIUM, k.on, Look.CENTRE, (live ? 0.5f : 0.8f) * (right - mid));
        if (live) {
            button(c, mid + g / 2, y, mid + g / 2 + 34 * u, y + rowH, null, "left", Look.PLAIN, true, H_PRESET, -1);
            button(c, right - 34 * u, y, right, y + rowH, null, "right", Look.PLAIN, true, H_PRESET, 1);
        }
        hit(mid + g / 2 + (live ? 34 * u : 0), y, right - (live ? 34 * u : 0), y + rowH, H_AUDITION, 0, 0);
        y += rowH + g;
        if (live) {
            float kh = wide ? Math.min(120 * u, b - y - rowH - g) : Math.min(98 * u, (b - y) * 0.29f), kw = (right - l) / 4;
            k.box(c, l, y, right, y + kh, 22, k.card);
            for (int i = 0; i < 4; i++) {
                float cx = l + (i + 0.5f) * kw, rad = Math.min(kw * 0.36f, (kh - 24 * u) * 0.52f), cy = y + 8 * u + rad;
                boolean hot = pressed(H_SLIDER, 24 + i);
                k.knob(c, cx, cy, rad, p.tone[track][i], ink(track), hot);
                k.print(c, String.valueOf(Math.round(p.tone[track][i] * 100)), cx, cy, 14, Look.BOLD, k.on, Look.CENTRE);
                k.fit(c, Tones.MACROS[p.engine[track]][i], cx, y + kh - 11 * u, 12, Look.MEDIUM, hot ? k.on : k.soft, Look.CENTRE, kw - 4 * u);
                hit(l + i * kw, y, l + (i + 1) * kw, y + kh, H_SLIDER, 24 + i, 0);
            }
            y += kh + g;
            if (Tones.tonal(p.engine[track])) {
                float ch = Math.min(38 * u, rowH);
                button(c, l, y, mid - g / 2, y + ch, "Chord: " + Tones.CHORDS[p.chord[track]], null, p.chord[track] > 0 ? Look.TONAL : Look.OUTLINED, true, H_CHORD, 0);
                button(c, mid + g / 2, y, right, y + ch, "Arp: " + Tones.ARPS[p.arp[track]], null, p.arp[track] > 0 ? Look.TONAL : Look.OUTLINED, true, H_ARP, 0);
                y += ch + g;
            }
        } else if (!wide) {
            float h = Math.min(64 * u, (b - y) * 0.2f);
            outline(c, l, y, r, y + h);
            y += h + g;
        }
        if (wide && live) faders(c, right + g * 1.5f, t, r, b, 0, TRACK_PARAMS, p.track[track]);
        else faders(c, l, y, r, b, 0, TRACK_PARAMS, p.track[track]);
    }

    /** The kit sound's waveform, following its decay. */
    private void outline(Canvas c, float l, float t, float r, float b) {
        k.box(c, l, t, r, b, 22, pressed(H_AUDITION, 1) ? k.high : k.card);
        float[] o = s.outline[track];
        float x0 = l + 16 * u, x1 = r - 16 * u, cy = (t + b) / 2;
        int n = Math.min(o.length, (int) ((x1 - x0) / (4.4f * u)));
        float dec = s.project.track[track][Project.DECAY], sec = s.engine.kit[track].length / (float) Engine.SR;
        for (int i = 0; i < n; i++) {
            float env = dec > 0.98f ? 1 : (float) Math.exp(-sec * i / n / Engine.decaySeconds(dec));
            float h = Math.max(1.3f * u, o[i * o.length / n] * env * (b - t) * 0.4f), x = x0 + (x1 - x0) * (i + 0.5f) / n;
            k.box(c, x - 1.3f * u, cy - h, x + 1.3f * u, cy + h, 2, Look.mix(k.outline, ink(track), 0.55f + 0.45f * Math.min(1, level[track] * 1.6f)));
        }
        hit(l, t, r, b, H_AUDITION, 1, 0);
    }

    private void faders(Canvas c, float l, float t, float r, float b, int group, String[] names, float[] v) {
        float w = (r - l) / 8;
        b = Math.min(b, t + 330 * u);
        k.box(c, l, t, r, b, 22, k.card);
        l += 5 * u;
        w = (r - 5 * u - l) / 8;
        for (int i = 0; i < 8; i++) {
            float x = l + i * w, cx = x + w / 2;
            boolean hot = pressed(H_SLIDER, group * 8 + i);
            boolean centred = group == 0 ? i == Project.PITCH || i == Project.PAN || i == Project.FILTER : group == 1 && i == Project.M_FILTER;
            k.fit(c, value(group, i, v[i]), cx, t + 14 * u, 11.5f, Look.MEDIUM, hot ? k.primary : k.on, Look.CENTRE, w - 2 * u);
            if (group == 2) Icons.sound(c, s.project, i, cx, b - 15 * u, 18 * u, ink(i));
            else k.fit(c, names[i], cx, b - 13 * u, 11, Look.MEDIUM, hot ? k.on : k.soft, Look.CENTRE, w - u);
            int color = group == 0 ? ink(track) : group == 2 ? s.project.audible(i) ? ink(i) : k.outline : k.primary;
            k.fader(c, cx, t + 28 * u, b - 28 * u, Math.min(w * 0.52f, 24 * u), v[i], centred ? 0.5f : 0, color, hot);
            hit(x, t, x + w, b, H_SLIDER, group * 8 + i, 0);
        }
    }

    static String value(int group, int i, float v) {
        int pc = Math.round(v * 100);
        if (group == 0) {
            if (i == Project.PITCH) { int n = Engine.semitones(v); return n > 0 ? "+" + n : String.valueOf(n); }
            if (i == Project.DECAY && v > 0.98f) return "Full";
            if (i == Project.PAN) return pc == 50 ? "C" : pc < 50 ? "L" + (50 - pc) * 2 : "R" + (pc - 50) * 2;
        }
        if (group == 0 ? i == Project.FILTER : group == 1 && i == Project.M_FILTER) {
            int m = Engine.filterMode(v);
            return m < 0 ? "Off" : m == 0 ? "LP" + (50 - pc) * 2 : "HP" + (pc - 50) * 2;
        }
        if (group == 1 && i == Project.M_TIME) return TIMES[Math.min(4, (int) (v * 5))];
        return String.valueOf(pc);
    }

    /** Two or more joined choices. */
    private void segments(Canvas c, float l, float t, float r, float b, String[] names, int on, int kind) {
        float g = 3 * u, w = (r - l - g * (names.length - 1)) / names.length;
        for (int i = 0; i < names.length; i++) {
            float x = l + i * (w + g);
            k.box(c, x, t, x + w, b, i == on ? 100 : 10, i == on ? k.primary : pressed(kind, i) ? k.highest : k.high);
            k.fit(c, names[i], x + w / 2, (t + b) / 2, 13, i == on ? Look.BOLD : Look.MEDIUM, i == on ? k.onPrimary : k.on, Look.CENTRE, w - 10 * u);
            hit(x, t, x + w, b, kind, i, 0);
        }
    }

    /** Four big controls over the whole piece, then the master effects or the track levels. */
    private void mix(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        boolean wide = r - l > (b - t) * 1.5f;
        float g = 8 * u, right = wide ? l + (r - l) * 0.42f : r, half = (l + right) / 2;
        float h = wide ? (b - t - g * 3) / 4 : Math.min(74 * u, (b - t) * 0.17f);
        for (int i = 0; i < 4; i++) {
            float x = wide || i % 2 == 0 ? l : half + g / 2, x2 = wide || i % 2 == 1 ? right : half - g / 2;
            float y = t + (wide ? i : i / 2) * (h + g);
            boolean hot = pressed(H_SLIDER, 28 + i), centred = i == Project.D_DENSITY || i == Project.D_COLOUR;
            k.box(c, x, y, x2, y + h, 20, hot ? k.high : k.card);
            k.print(c, DREAM[i], x + 14 * u, y + 15 * u, 13, Look.BOLD, k.on, Look.LEFT);
            float v = p.dream[i];
            String word = centred && Math.abs(v - 0.5f) < 0.015f ? "Even" : centred ? (v > 0.5f ? "+" : "") + Math.round((v - 0.5f) * 200) : String.valueOf(Math.round(v * 100));
            k.print(c, word, x2 - 14 * u, y + 15 * u, 12, Look.MEDIUM, k.soft, Look.RIGHT);
            float th = Math.min(20 * u, h * 0.32f);
            k.slider(c, x + 14 * u, y + h - th * 0.5f - 11 * u, x2 - 14 * u, th, v, centred ? 0.5f : 0, Look.INKS[new int[]{3, 5, 2, 6}[i]], hot);
            hit(x, y, x2, y + h, H_SLIDER, 28 + i, 0);
        }
        float x = wide ? right + g * 1.5f : l, y = wide ? t : t + (h + g) * 2, sh = Math.min(38 * u, (b - t) * 0.17f);
        segments(c, x, y, r, y + sh, new String[]{"Master effects", "Track levels"}, mixMode, H_MIXMODE);
        y += sh + g;
        if (mixMode == 0) faders(c, x, y, r, b, 1, MASTER_PARAMS, p.master);
        else {
            for (int i = 0; i < T; i++) volumes[i] = p.track[i][Project.VOL];
            faders(c, x, y, r, b, 2, MASTER_PARAMS, volumes);
        }
    }

    // ---- play ----

    private void play(Canvas c, float l, float t, float r, float b) {
        float g = 8 * u, sh = Math.min(38 * u, (b - t) * 0.17f);
        segments(c, l, t, r, t + sh, new String[]{s.project.tonal(track) ? "Keys" : "Pads", "Live effects"}, playMode, H_PLAYMODE);
        t += sh + g;
        if (playMode == 1) live(c, l, t, r, b);
        else if (s.project.tonal(track)) keyboard(c, l, t, r, b);
        else pads(c, l, t, r, b);
    }

    private void pads(Canvas c, float l, float t, float r, float b) {
        boolean wide = r - l > (b - t) * 1.5f;
        int cols = wide ? 4 : 2, rows = 8 / cols;
        float g = 8 * u, w = (r - l - g * (cols - 1)) / cols, h = Math.min((b - t - g * (rows - 1)) / rows, 110 * u);
        for (int i = 0; i < 8; i++) {
            float x = l + (i % cols) * (w + g), y = t + (i / cols) * (h + g), glow = Math.min(1, level[i] * 1.4f);
            boolean down = pressed(H_PAD, i);
            k.box(c, x, y, x + w, y + h, down ? 14 : 26, Look.mix(Look.mix(k.high, ink(i), 0.14f), ink(i), down ? 0.9f : glow * 0.7f));
            int ink = down || glow > 0.6f ? k.onPrimary : ink(i);
            boolean side = w > h * 1.4f;
            float size = Math.min(34 * u, h * 0.5f);
            Icons.sound(c, s.project, i, side ? x + 18 * u + size / 2 : x + w / 2, side ? y + h / 2 : y + h * 0.4f, size, ink);
            if (side) k.fit(c, Look.nice(s.project.sound(i)), x + 28 * u + size, y + h / 2, 15, Look.BOLD, down ? k.onPrimary : k.on, Look.LEFT, w - 38 * u - size);
            else k.fit(c, Look.nice(s.project.sound(i)), x + w / 2, y + h * 0.8f, 12, Look.MEDIUM, down ? k.onPrimary : k.on, Look.CENTRE, w - 8 * u);
            hit(x, y, x + w, y + h, H_PAD, i, 0);
        }
    }

    /** Keys for the scale notes only, so nothing sounds wrong. One row per octave, low at the bottom. */
    private void keyboard(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        float g = 6 * u, ch = Math.min(38 * u, (b - t) * 0.17f), w5 = (r - l - g * 4) / 5;
        boolean live = Tones.tonal(p.engine[track]);
        button(c, l, t, l + w5, t + ch, Tones.KEYS[p.key], "KEYS", Look.OUTLINED, true, H_ROOT, 0);
        button(c, l + w5 + g, t, l + w5 * 2 + g, t + ch, Look.nice(Generator.SCALE_NAMES[p.scale]), null, Look.OUTLINED, true, H_SCALE, 0);
        button(c, l + (w5 + g) * 2, t, l + (w5 + g) * 2 + w5 * 1.5f + g * 0.5f, t + ch, live ? Tones.CHORDS[p.chord[track]] : "Single", null, p.chord[track] > 0 && live ? Look.TONAL : Look.OUTLINED, live, H_CHORD, 0);
        button(c, r - w5 * 1.5f - g * 0.5f, t, r, t + ch, "Arp " + Tones.ARPS[p.arp[track]].toLowerCase(java.util.Locale.US), null, p.arp[track] > 0 && live ? Look.TONAL : Look.OUTLINED, live, H_ARP, 0);
        t += ch + g;
        int[] sc = Generator.SCALES[p.scale];
        int n = sc.length, rows = r - l > (b - t) * 1.6f ? 2 : 3, cols = n;
        if (n == 12) { cols = 6; rows = rows == 2 ? 2 : 4; }
        float w = (r - l - g * (cols - 1)) / cols, h = Math.min((b - t - g * (rows - 1)) / rows, 120 * u);
        for (int i = 0; i < cols * rows; i++) {
            int row = rows - 1 - i / cols, degree = i + (n == 12 ? rows == 4 ? -12 : 0 : rows == 3 ? -n : 0);
            int note = Generator.pitch(sc, degree);
            float x = l + (i % cols) * (w + g), y = t + row * (h + g);
            boolean home = ((note % 12) + 12) % 12 == 0, down = pressed(H_KEY, note), now = heard(note);
            int color = down ? ink(track) : now ? Look.mix(ink(track), 0xFFFFFFFF, 0.4f) : home ? Look.mix(k.high, ink(track), 0.42f) : Look.mix(k.high, ink(track), 0.10f);
            k.box(c, x, y, x + w, y + h, down ? 10 : 18, color);
            k.print(c, noteName(note), x + w / 2, y + h - 17 * u, 14, Look.BOLD, down || now ? k.onPrimary : k.on, Look.CENTRE);
            hit(x, y, x + w, y + h, H_KEY, note, 0);
        }
    }

    /** True while the pattern plays this note on the selected track. */
    private boolean heard(int note) {
        if (playPattern < 0) return false;
        Project.Pattern pt = s.project.patterns[playPattern];
        return pt.vel[track][playStep] > 0 && pt.note[track][playStep] == note && s.project.audible(track);
    }

    /** Effects to play by hand. They act while held, or stay on with Latch. */
    private void live(Canvas c, float l, float t, float r, float b) {
        boolean wide = r - l > (b - t) * 1.5f;
        int cols = wide ? 8 : 4, rows = 16 / cols;
        float g = 6 * u, bar = Math.min(42 * u, (b - t) * 0.18f), w = (r - l - g * (cols - 1)) / cols;
        float h = Math.min((b - t - bar * 2 - g * (rows + 1)) / rows, 92 * u);
        for (int i = 0; i < 16; i++) {
            float x = l + (i % cols) * (w + g), y = t + (i / cols) * (h + g);
            boolean on = (s.engine.live >> i & 1) != 0;
            int color = Look.INKS[new int[]{0, 6, 1, 4}[i / 4]];
            k.box(c, x, y, x + w, y + h, on ? 12 : 22, on ? color : Look.mix(k.high, color, 0.16f));
            boolean two = !LIVE[i][1].isEmpty() && h > 30 * u;
            k.fit(c, two || LIVE[i][1].isEmpty() ? LIVE[i][0] : LIVE[i][0] + " " + LIVE[i][1], x + w / 2, y + h / 2 - (two ? 8 * u : 0), 13, Look.BOLD, on ? k.onPrimary : k.on, Look.CENTRE, w - 6 * u);
            if (two) k.fit(c, LIVE[i][1], x + w / 2, y + h / 2 + 9 * u, 12, Look.REGULAR, on ? k.onPrimary : color, Look.CENTRE, w - 6 * u);
            hit(x, y, x + w, y + h, H_LIVE, i, 0);
        }
        float y = t + (h + g) * rows, w3 = (r - l - g * 2) / 3;
        button(c, l, y, l + w3, y + bar, "Tap tempo", null, Look.OUTLINED, true, H_TEMPO_TAP, 0);
        button(c, l + w3 + g, y, r - w3 - g, y + bar, "Latch", latch ? "check" : null, latch ? Look.TONAL : Look.OUTLINED, true, H_LATCH, 0);
        button(c, r - w3, y, r, y + bar, "Evolve", evolving ? "check" : null, evolving ? Look.TONAL : Look.OUTLINED, true, H_EVOLVE, 0);
        y += bar + g;
        float[][] sc = s.project.scene;
        float sw = 66 * u;
        button(c, l, y, l + sw, y + bar, sc[0] == null ? "Set A" : "A", null, sc[0] == null ? Look.OUTLINED : Look.TONAL, true, H_SCENE, 0);
        button(c, r - sw, y, r, y + bar, sc[1] == null ? "Set B" : "B", null, sc[1] == null ? Look.OUTLINED : Look.TONAL, true, H_SCENE, 1);
        boolean ready = sc[0] != null && sc[1] != null;
        if (ready) {
            k.slider(c, l + sw + 14 * u, y + bar / 2, r - sw - 14 * u, Math.min(22 * u, bar * 0.55f), morph, 0, k.primary, pressed(H_MORPH, 0));
            hit(l + sw, y, r - sw, y + bar, H_MORPH, 0, 0);
        } else k.fit(c, sc[0] == null ? "Store two mixes, then morph" : "Change the sound, then set B", (l + r) / 2, y + bar / 2, 12.5f, Look.REGULAR, k.faint, Look.CENTRE, r - l - sw * 2 - 10 * u);
    }

    private void song(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        boolean wide = r - l > (b - t) * 1.5f;
        float g = 6 * u, big = Math.min(wide ? 40 * u : 56 * u, (b - t) * 0.17f), h = Math.min(44 * u, (b - t) * 0.16f), w8 = (r - l - g * 7) / 8, y = t;
        if (!wide) { k.print(c, "Patterns", l + 4 * u, y + 9 * u, 13, Look.BOLD, k.soft, Look.LEFT); y += 22 * u; }
        for (int i = 0; i < 8; i++) {
            float x = l + i * (w8 + g);
            boolean on = i == edit, used = !p.patterns[i].isEmpty();
            k.box(c, x, y, x + w8, y + big, on ? 14 : 100, on ? k.primary : pressed(H_BANK, i) ? k.highest : used ? k.container : k.card);
            k.print(c, String.valueOf((char) ('A' + i)), x + w8 / 2, y + big / 2, 17, Look.BOLD, on ? k.onPrimary : used ? k.on : k.faint, Look.CENTRE);
            if (i == playPattern) k.frame(c, x - 2 * u, y - 2 * u, x + w8 + 2 * u, y + big + 2 * u, on ? 16 : 100, 0xFFFFFFFF, 2);
            hit(x, y, x + w8, y + big, H_BANK, i, 0);
        }
        y += big + g;
        float w3 = (r - l - g * 2) / 3;
        button(c, l, y, l + w3, y + h, "Copy", null, Look.TONAL, true, H_COPY, 0);
        button(c, l + w3 + g, y, l + w3 * 2 + g, y + h, "Paste", null, Look.TONAL, clipboard != null, H_PASTE, 0);
        button(c, r - w3, y, r, y + h, "Clear", null, Look.OUTLINED, !pattern().isEmpty(), H_CLEAR, 0);
        y += h + g;
        if (!wide) {
            y += 12 * u;
            k.print(c, "Song", l + 4 * u, y + 9 * u, 13, Look.BOLD, k.soft, Look.LEFT);
            k.print(c, "Tap to repeat, hold to remove", r - 4 * u, y + 9 * u, 12, Look.REGULAR, k.faint, Look.RIGHT);
            y += 22 * u;
        }
        int n;
        synchronized (p.chain) { n = p.chain.size(); }
        int cols = wide ? 16 : 8;
        float cw = (r - l - g * (cols - 1)) / cols;
        for (int i = 0; i < Project.MAX_CHAIN; i++) {
            float x = l + (i % cols) * (cw + g), yy = y + (i / cols) * (big + g);
            int[] e = p.chainAt(i);
            if (e != null) {
                boolean now = i == playChain;
                int color = Look.INKS[e[0]];
                k.box(c, x, yy, x + cw, yy + big, 12, now ? color : Look.mix(k.high, color, pressed(H_CHAIN, i) ? 0.6f : 0.3f));
                k.print(c, String.valueOf((char) ('A' + e[0])), x + cw / 2, yy + big / 2 - (e[1] > 1 ? 8 * u : 0), 16, Look.BOLD, now ? k.onPrimary : k.on, Look.CENTRE);
                if (e[1] > 1) k.print(c, "\u00d7" + e[1], x + cw / 2, yy + big / 2 + 10 * u, 12, Look.MEDIUM, now ? k.onPrimary : k.soft, Look.CENTRE);
                hit(x, yy, x + cw, yy + big, H_CHAIN, i, 0);
            } else if (i == n) {
                k.frame(c, x, yy, x + cw, yy + big, 12, k.primary, 1.5f);
                Icons.draw(c, "plus", x + cw / 2, yy + big / 2, 17 * u, k.primary);
                hit(x, yy, x + cw, yy + big, H_CHAIN_ADD, 0, 0);
            } else k.box(c, x, yy, x + cw, yy + big, 12, k.card);
        }
        y += (big + g) * (16 / cols) + (wide ? 0 : 10 * u);
        float half = (l + r) / 2;
        button(c, l, y, half - g / 2, y + h, s.engine.songMode ? "Plays the song" : "Plays one pattern", "loop", s.engine.songMode ? Look.TONAL : Look.OUTLINED, n > 0, H_MODE, 0);
        button(c, half + g / 2, y, r, y + h, "Export", "share", Look.FILLED, true, H_EXPORT, 0);
        y += h + g * 2;
        if (!wide && b - y > 110 * u) { // room to spare: the sounds as creatures
            k.box(c, l, y, r, b, 24, k.card);
            visuals.draw(c, k, 1, l + 12 * u, y + 6 * u, r - 12 * u, b - 6 * u, p, playPattern >= 0 ? p.patterns[playPattern] : pattern(), playAt, s.engine.scope, s.engine.scopePos);
            hit(l, y, r, b, H_VISUAL, 1, 0);
        }
    }

    // ---- sheets ----

    private void sheet(Canvas c, float l, float t, float r, float b, boolean wide) {
        float w = Math.min(r - l - (wide ? 24 * u : 0), (wide && (sheet == KITS || sheet == HELP || sheet == ENGINE) ? 620 : 420) * u), cx = (l + r) / 2;
        float want = (sheet == KITS ? 7 * 62 + 46 : sheet == PROJECTS ? 8 * 54 : sheet == STEP ? 7 * 48 + 54 : sheet == LESSON ? 330
                : sheet == QUESTS ? 12 * 42 + 40 : sheet == GENERATE ? 7 * 50 + 20 : sheet == HELP ? 3 * 60 + 11 * 25 + 60 : sheet == ENGINE ? 7 * 62 : 5 * 54 + 30) + 78;
        float h = Math.min(b - t - 10 * u, want * u);
        l = cx - w / 2;
        r = cx + w / 2;
        float top = wide ? (t + b - h) / 2 : b - h;
        k.box(c, l, top, r, wide ? top + h : getHeight() + 40 * u, 28, k.card);
        hit(l, top, r, wide ? top + h : getHeight(), H_BLOCK, 0, 0);
        if (!wide) k.box(c, cx - 16 * u, top + 8 * u, cx + 16 * u, top + 12 * u, 2, k.outline);
        String title = sheet == KITS ? "Sounds and worlds" : sheet == PROJECTS ? "My beats" : sheet == STEP
                ? Look.nice(s.project.sound(track)) + ", step " + (stepEdit + 1) : sheet == GENERATE ? "Create: " + Look.nice(s.project.sound(track))
                : sheet == HELP ? "Help" : sheet == QUESTS ? "Lessons" : sheet == ENGINE ? "Choose an instrument"
                : sheet == LESSON ? "Lesson " + (quest + 1) + " of " + Quests.ALL.length : "Export";
        float cy = top + 34 * u, m = 18 * u;
        boolean sound = sheet == STEP || sheet == GENERATE;
        if (sound) Icons.sound(c, s.project, track, l + m + 12 * u, cy, 26 * u, ink(track));
        k.fit(c, title, l + m + (sound ? 34 : 0) * u, cy, 20, Look.BOLD, k.on, Look.LEFT, w - 150 * u);
        Icons.draw(c, "close", r - 28 * u, cy, 21 * u, k.on);
        hit(r - 50 * u, top, r, cy + 22 * u, H_CLOSE, 0, 0);
        if (sheet != HELP && sheet != LESSON && sheet != QUESTS) {
            Icons.draw(c, "help", r - 70 * u, cy, 21 * u, k.soft);
            hit(r - 92 * u, top, r - 50 * u, cy + 22 * u, H_EXPLAIN, 0, 0);
        }
        l += m; r -= m; t = cy + 26 * u; b = top + h - 18 * u;
        switch (sheet) {
            case KITS: kits(c, l, t, r, b, wide); break;
            case PROJECTS: slots(c, l, t, r, b); break;
            case STEP: stepSheet(c, l, t, r, b); break;
            case GENERATE: generate(c, l, t, r, b); break;
            case HELP: help(c, l, t, r, b, wide); break;
            case LESSON: lesson(c, l, t, r, b); break;
            case QUESTS: quests(c, l, t, r, b); break;
            case ENGINE: engines(c, l, t, r, b, wide); break;
            default: export(c, l, t, r, b);
        }
    }

    private void tile(Canvas c, float l, float t, float r, float b, String icon, String name, String about, int color, boolean on, int kind, int a) {
        boolean down = pressed(kind, a);
        k.box(c, l, t, r, b, down ? 10 : 18, on ? color : Look.mix(k.high, color, down ? 0.4f : 0.13f));
        float cy = (t + b) / 2, is = Math.min(26 * u, (b - t) * 0.6f);
        Icons.draw(c, icon, l + 12 * u + is / 2, cy, is, on ? k.onPrimary : color);
        float x = l + 20 * u + is, room = r - x - 6 * u;
        boolean two = b - t > 38 * u;
        k.fit(c, name, x, cy - (two ? 8 * u : 0), 14, Look.BOLD, on ? k.onPrimary : k.on, Look.LEFT, room);
        if (two) k.fit(c, about, x, cy + 9 * u, 11.5f, Look.REGULAR, on ? k.onPrimary : k.soft, Look.LEFT, room);
        hit(l, t, r, b, kind, a, 0);
    }

    private static final String[] WORLD_ICONS = {"KICK", "WOBBLE", "GRIND", "KEYS", "808", "ACID", "SLAM", "BREAK", "POLY", "MONO", "BASS", "BELL", "DRONE"};

    /** Whole pieces to start from, or just another drum kit under the beat you have. */
    private void kits(Canvas c, float l, float t, float r, float b, boolean wide) {
        float g = 6 * u, sh = Math.min(38 * u, (b - t) * 0.16f);
        segments(c, l, t, r, t + sh, new String[]{"Start from a world", "Swap the drum kit"}, kitMode, H_KITMODE);
        t += sh + g;
        if (kitMode == 1) {
            float h = Math.min((b - t - g * 4) / 5, 62 * u);
            for (int i = 0; i < Kits.COUNT; i++) tile(c, l, t + i * (h + g), r, t + i * (h + g) + h, WORLD_ICONS[i], Worlds.NAMES[i] + " kit",
                    "Keeps your beat, changes the sounds", Kits.COLORS[i], i == s.project.kit, H_USE_KIT, i);
            return;
        }
        int cols = wide ? 4 : 2, rows = (Worlds.COUNT + cols) / cols;
        float w = (r - l - g * (cols - 1)) / cols, h = (b - t - g * (rows - 1)) / rows;
        for (int i = 0; i <= Worlds.COUNT; i++) {
            float x = l + (i % cols) * (w + g), y = t + (i / cols) * (h + g);
            if (i == Worlds.COUNT) tile(c, x, y, x + w, y + h, "dice", "Surprise me", "Never the same twice", k.primary, true, H_DEMO, i);
            else tile(c, x, y, x + w, y + h, WORLD_ICONS[i], Worlds.NAMES[i], Worlds.ABOUT[i], Worlds.COLORS[i], false, H_DEMO, i);
        }
    }

    private void engines(Canvas c, float l, float t, float r, float b, boolean wide) {
        int cols = wide ? 3 : 2, rows = (Tones.COUNT + cols - 1) / cols;
        float g = 6 * u, w = (r - l - g * (cols - 1)) / cols, h = (b - t - g * (rows - 1)) / rows;
        for (int i = 0; i < Tones.COUNT; i++) {
            float x = l + (i % cols) * (w + g), y = t + (i / cols) * (h + g);
            boolean on = s.project.engine[track] == i;
            tile(c, x, y, x + w, y + h, Icons.engine(i), i == 0 ? "Kit: " + Look.nice(Kits.SOUNDS[s.project.kit][track]) : Tones.NAMES[i], Tones.ABOUT[i],
                    Look.INKS[(i + 7) % 8], on, H_USE_ENGINE, i);
        }
    }

    private void slots(Canvas c, float l, float t, float r, float b) {
        float g = 6 * u, h = (b - t - g * 7) / 8, dw = 46 * u;
        for (int i = 0; i < Session.SLOTS; i++) {
            float y = t + i * (h + g), cy = y + h / 2;
            boolean on = i == s.slot, sure = confirmDelete == i;
            Project p = on ? s.project : slotInfo[i];
            int col = p == null ? k.outline : Worlds.COLORS[p.world];
            float right = p == null ? r : r - (sure ? 88 * u : dw) - g;
            k.box(c, l, y, right, y + h, pressed(H_SLOT, i) ? 10 : 18, on ? col : Look.mix(k.high, col, p == null ? 0 : 0.16f));
            int ink = on ? k.onPrimary : p == null ? k.faint : k.on;
            if (p == null) Icons.draw(c, "plus", l + 24 * u, cy, 18 * u, ink);
            else k.print(c, String.valueOf(i + 1), l + 24 * u, cy, 17, Look.BOLD, on ? ink : col, Look.CENTRE);
            k.print(c, p == null ? "New beat" : Worlds.NAMES[p.world], l + 46 * u, cy, 15, Look.MEDIUM, ink, Look.LEFT);
            if (p != null) k.print(c, p.bpm + " bpm", right - 14 * u, cy, 12, Look.REGULAR, ink, Look.RIGHT);
            hit(l, y, right, y + h, H_SLOT, i, 0);
            if (p != null) button(c, right + g, y, r, y + h, sure ? "Delete?" : null, sure ? null : "trash", sure ? Look.FILLED : Look.PLAIN, true, H_DELETE, i);
        }
    }

    /** A labelled slider with a fixed number of positions. */
    private void bar(Canvas c, float l, float t, float r, float b, String name, String val, float v, float from, int cells, int index) {
        float cy = (t + b) / 2, x0 = l + 72 * u, x1 = r - 58 * u;
        boolean hot = pressed(H_STEP_VALUE, index);
        k.print(c, name, l, cy, 13, Look.MEDIUM, k.soft, Look.LEFT);
        k.fit(c, val, r, cy, 14, Look.BOLD, hot ? k.primary : k.on, Look.RIGHT, 50 * u);
        float th = Math.min(20 * u, (b - t) * 0.5f);
        k.slider(c, x0, cy, x1, th, v, from, sheet == STEP ? ink(track) : k.primary, hot);
        if (cells <= 16) for (int i = 0; i < cells; i++) {
            k.fill.setColor(Look.mix(k.card, k.on, 0.5f));
            c.drawCircle(x0 + (x1 - x0) * i / (cells - 1f), cy, 1.5f * u, k.fill);
        }
        hit(x0 - 10 * u, t, x1 + 10 * u, b, H_STEP_VALUE, index, cells);
    }

    private void stepSheet(Canvas c, float l, float t, float r, float b) {
        Project.Pattern pt = pattern();
        Project p = s.project;
        int i = stepEdit, v = pt.vel[track][i], ch = pt.chance[track][i], ro = Math.max(1, pt.roll[track][i]);
        int no = pt.note[track][i], ti = pt.time[track][i], lk = pt.lock[track][i];
        boolean live = p.engine[track] != Tones.KIT, held = Tones.tonal(p.engine[track]) || p.engine[track] == Tones.BREAK;
        int n = held ? 7 : 6, span = live ? 24 : 12;
        float bh = Math.min(42 * u, (b - t) * 0.13f), h = (b - t - bh - 6 * u) / n;
        bar(c, l, t, r, t + h, "Level", String.valueOf(v), (v - 5) / 95f, 0, 20, 0);
        bar(c, l, t += h, r, t + h, "Roll", "\u00d7" + ro, (ro - 1) / 3f, 0, 4, 1);
        bar(c, l, t += h, r, t + h, p.engine[track] == Tones.BREAK ? "Slice" : "Note", p.tonal(track) ? noteName(no) + (no == 0 ? "" : (no > 0 ? " +" : " ") + no) : no > 0 ? "+" + no : String.valueOf(no),
                (no + span) / (span * 2f), 0.5f, span * 2 + 1, 2);
        bar(c, l, t += h, r, t + h, "Chance", ch + "%", (ch - 10) / 90f, 0, 10, 3);
        bar(c, l, t += h, r, t + h, "Timing", ti == 0 ? "On" : (ti > 0 ? "+" : "") + ti + "%", (ti + 40) / 80f, 0.5f, 21, 7);
        if (held) bar(c, l, t += h, r, t + h, "Length", String.valueOf(pt.len[track][i]), (pt.len[track][i] - 1) / 15f, 0, 16, 8);
        bar(c, l, t += h, r, t + h, "Tone", lk == 0 ? "Off" : String.valueOf(lk - 1), lk / 101f, 0, 35, 9);
        button(c, l, b - bh, r, b, "Remove this step", "trash", Look.TONAL, true, H_STEP_OFF, 0);
    }

    private void generate(Canvas c, float l, float t, float r, float b) {
        float g = 6 * u, h = (b - t - g * 4) / 7, half = (l + r) / 2, w3 = (r - l - g * 2) / 3;
        button(c, l, t, half - g / 2, t + h, "New beat", "magic", Look.FILLED, true, H_NEW_BEAT, 0);
        button(c, half + g / 2, t, r, t + h, "New tune", "magic", Look.FILLED, true, H_NEW_TUNE, 0);
        float y = t + h + g;
        bar(c, l, y, r, y + h, "Scale", Look.nice(Generator.SCALE_NAMES[s.project.scale]), s.project.scale / 5f, 0, 6, 6);
        y += h;
        bar(c, l, y, r, y + h, "Hits", String.valueOf(euclidHits), (euclidHits - 1) / 15f, 0, 16, 4);
        y += h;
        bar(c, l, y, r, y + h, "Shift", String.valueOf(euclidShift), euclidShift / 15f, 0, 16, 5);
        y += h;
        button(c, l, y, l + w3, y + h, "Earlier", "left", Look.TONAL, true, H_SHIFT, -1);
        button(c, l + w3 + g, y, r - w3 - g, y + h, "Humanise", null, Look.TONAL, true, H_HUMANISE, 0);
        button(c, r - w3, y, r, y + h, "Later", "right", Look.TONAL, true, H_SHIFT, 1);
        y += h + g;
        button(c, l, y, half - g / 2, y + h, "Vary this sound", null, Look.TONAL, true, H_VARY, 0);
        button(c, half + g / 2, y, r, y + h, "Clear this sound", null, Look.OUTLINED, true, H_CLEAR_TRACK, 0);
        y += h + g * 2;
        playButton(c, l, y, r, Math.min(b, y + h), 1);
    }

    private void export(Canvas c, float l, float t, float r, float b) {
        float g = 7 * u, note = 26 * u, h = (b - t - note - g * 4) / 5;
        if (s.exportProgress >= 0) {
            float cy = t + h * 1.4f;
            k.print(c, "Rendering " + Math.round(s.exportProgress * 100) + "%", l, cy - 22 * u, 15, Look.MEDIUM, k.on, Look.LEFT);
            k.box(c, l, cy - 5 * u, r, cy + 5 * u, 100, k.highest);
            k.box(c, l, cy - 5 * u, l + Math.max(10 * u, (r - l) * s.exportProgress), cy + 5 * u, 100, k.primary);
            button(c, l, b - h, r, b, "Cancel", null, Look.TONAL, true, H_CANCEL, 0);
            return;
        }
        String name = "Pattern " + (char) ('A' + edit);
        k.print(c, s.exportMessage != null ? s.exportMessage : "Studio quality, saved to your Music folder", l, t + 8 * u, 13, Look.REGULAR,
                s.exportMessage != null ? k.primary : k.soft, Look.LEFT);
        t += note;
        float half = (l + r) / 2;
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? l : half + g / 2, y = t + (i / 2) * (h + g);
            button(c, x, y, i % 2 == 0 ? half - g / 2 : r, y + h, name + " \u00d7" + (1 << i), null, Look.TONAL, true, H_RENDER, 1 << i);
        }
        t += (h + g) * 2;
        int secs = Math.round(s.project.songSteps() * 15f / s.project.bpm);
        button(c, l, t, r, t + h, secs == 0 ? "Whole song" : "Whole song, " + secs / 60 + ":" + (secs % 60 < 10 ? "0" : "") + secs % 60,
                "song", Look.TONAL, secs > 0, H_RENDER, 0);
        t += h + g;
        String of = s.engine.songMode && secs > 0 ? " of the song" : " of " + (char) ('A' + edit);
        button(c, l, t, half - g / 2, t + h, "Stems" + of, null, Look.OUTLINED, true, H_RENDER, Session.STEMS);
        button(c, half + g / 2, t, r, t + h, "MIDI" + of, null, Look.OUTLINED, true, H_RENDER, Session.MIDI);
        t += h + g;
        button(c, l, t, r, t + h, "Share the last export", "share", Look.FILLED, !s.exported.isEmpty(), H_SHARE, 0);
    }

    private void help(Canvas c, float l, float t, float r, float b, boolean wide) {
        float g = 7 * u, right = wide ? l + (r - l) * 0.46f : r, h = Math.min(wide ? 62 * u : 54 * u, (b - t) * (wide ? 0.23f : 0.11f));
        int done = s.questsDone();
        float y = t;
        tile(c, l, y, right, y + h, "KEYS", "Learn music from zero", done == 0 ? "12 short lessons with Tick" : done + " of " + Quests.ALL.length + " lessons done", k.primary, true, H_QUESTS, 0);
        y += h + g;
        tile(c, l, y, right, y + h, "right", "Take the tour", "A quick look at every screen", Look.INKS[5], false, H_TOUR, 0);
        y += h + g;
        tile(c, l, y, right, y + h, "help", "What does this do?", "Tap any control and I explain it", Look.INKS[3], false, H_EXPLAIN, 0);
        y += h + g;
        if (Build.VERSION.SDK_INT >= 31) {
            tile(c, l, y, right, y + h, "BLIP", "Colours", s.wallpaper() ? "From your wallpaper" : "From the world you play", Look.INKS[1], false, H_COLOURS, 0);
            y += h + g;
        }
        float x = wide ? right + g * 2.5f : l, top = wide ? t : y + g, row = (b - top) / Help.GESTURES.length;
        for (int i = 0; i < Help.GESTURES.length; i++) {
            float cy = top + (i + 0.5f) * row;
            k.print(c, Help.GESTURES[i][0], x, cy, 12.5f, Look.MEDIUM, k.on, Look.LEFT);
            k.print(c, Help.GESTURES[i][1], r, cy, 12.5f, Look.REGULAR, k.soft, Look.RIGHT);
        }
    }

    private void quests(Canvas c, float l, float t, float r, float b) {
        int n = Quests.ALL.length, done = s.questsDone();
        float note = 38 * u, g = 4 * u, h = (b - t - note - g * (n - 1)) / n;
        tick(c, l + 16 * u, t + 13 * u, 34 * u);
        k.print(c, done == n ? "You know it all. Go and play!" : Quests.rank(done) + ". One small step at a time.", l + 42 * u, t + 13 * u, 14, Look.MEDIUM, k.on, Look.LEFT);
        t += note;
        for (int i = 0; i < n; i++) {
            float y = t + i * (h + g), cy = y + h / 2;
            boolean next = i == done;
            k.box(c, l, y, r, y + h, pressed(H_QUEST, i) ? 8 : 14, next ? k.primary : i < done ? k.container : k.high);
            int ink = next ? k.onPrimary : i < done ? k.on : k.soft;
            k.print(c, String.valueOf(i + 1), l + 18 * u, cy, 14, Look.BOLD, ink, Look.CENTRE);
            k.print(c, Quests.ALL[i].title, l + 36 * u, cy, 14, Look.MEDIUM, ink, Look.LEFT);
            if (i <= done) Icons.draw(c, i < done ? "check" : "right", r - 18 * u, cy, 18 * u, ink);
            hit(l, y, r, y + h, H_QUEST, i, 0);
        }
    }

    /** Tick explains a lesson before it starts, and what was learned after it. */
    private void lesson(Canvas c, float l, float t, float r, float b) {
        Quests.Quest q = Quests.ALL[quest];
        float bh = 46 * u, size = Math.min(76 * u, (b - t) * 0.28f), g = 8 * u;
        float bounce = (float) Math.abs(Math.sin(System.nanoTime() / (questWon ? 1.4e8 : 4e8)));
        k.tick(c, l + size / 2, t + size / 2 - bounce * (questWon ? 9 : 2) * u, size, 0.08f * (1 - bounce), (float) (System.nanoTime() / 4e9 % (Math.PI * 2)), bounce < 0.02f, questWon);
        k.fit(c, q.title, l + size + 14 * u, t + size * 0.34f, 21, Look.BOLD, k.on, Look.LEFT, r - l - size - 14 * u);
        k.print(c, questWon ? "Done! You are now: " + Quests.rank(s.questsDone()) : "Tick explains", l + size + 14 * u, t + size * 0.34f + 24 * u, 13, Look.REGULAR, k.soft, Look.LEFT);
        List<String> lines = k.wrap(questWon ? q.done : q.lesson, r - l, 14.5f);
        float y = t + size + 14 * u, lh = Math.min(21 * u, (b - bh - g - y) / Math.max(1, lines.size()));
        for (int i = 0; i < lines.size(); i++) k.print(c, lines.get(i), l, y + (i + 0.5f) * lh, 14.5f, Look.REGULAR, k.on, Look.LEFT);
        boolean last = quest == Quests.ALL.length - 1;
        if (questWon) {
            float half = (l + r) / 2;
            button(c, l, b - bh, half - g / 2, b, "Leave", null, Look.TONAL, true, H_QUEST_EXIT, 0);
            button(c, half + g / 2, b - bh, r, b, last ? "Finish" : "Next lesson", null, Look.FILLED, true, H_LESSON_GO, 1);
        } else button(c, l, b - bh, r, b, "Let me try", null, Look.FILLED, true, H_LESSON_GO, 0);
    }

    // ---- quests ----

    void startQuest(int q) {
        endHelp();
        host.setPlaying(false);
        stopEvolving();
        s.engine.songMode = false;
        s.openQuest(q);
        showPattern(0);
        enterQuest(q);
    }

    private void enterQuest(int q) {
        quest = q;
        questWon = false;
        usedLive = false;
        page = 0;
        playMode = 1;
        recording = false;
        tab = Quests.ALL[q].tab;
        track = Quests.ALL[q].track;
        s.exportMessage = null;
        s.exported.clear();
        if (q < 8 && !s.engine.isPlaying()) showPattern(0);
        open(LESSON);
    }

    private void checkQuest() {
        if (questWon) {
            if (sheet == NONE && System.nanoTime() - questWonAt > 900000000L) open(LESSON);
            return;
        }
        if (sheet == LESSON || sheet == QUESTS || sheet == HELP) return;
        for (Finger f : fingers) if (f.down) return;
        int[] p = Quests.progress(quest, s.project, s.engine, usedLive && s.engine.live == 0,
                !s.exported.isEmpty() && s.exportProgress < 0);
        if (p[0] < p[1]) return;
        questWon = true;
        questWonAt = System.nanoTime();
        s.questDone(quest);
        if (quest == Quests.ALL.length - 1) s.keepCopy();
        if (sheet == STEP || sheet == EXPORT) closeSheet();
    }

    private void leaveQuest() {
        quest = -1;
        questWon = false;
        host.setPlaying(false);
        stopEvolving();
        s.engine.songMode = false;
        s.leaveQuests();
        showPattern(0);
        page = 0;
        tab = TAB_STEPS;
        if (sheet != NONE) open(NONE);
    }

    /** A step the current quest is asking for and that is still empty. */
    private boolean wanted(int t, int step) {
        if (quest < 0 || questWon || edit != 0 || t != Quests.ALL[quest].track) return false;
        for (int k : Quests.ALL[quest].steps) if (k == step) return pattern().vel[t][step] == 0;
        return false;
    }

    private float blink() { return 0.55f + 0.45f * (float) Math.sin(System.nanoTime() / 1.6e8); }

    // ---- evolving ----

    private void evolve() {
        if (evolveProject != s.project) {
            java.util.Arrays.fill(seeds, null);
            java.util.Arrays.fill(made, null);
            evolveProject = s.project;
        }
        int i = playPattern;
        Project.Pattern now = s.project.patterns[i];
        if (seeds[i] == null || !now.same(made[i])) { // first time round, or edited by hand since
            seeds[i] = new Project.Pattern();
            seeds[i].copyFrom(now);
            made[i] = new Project.Pattern();
        }
        Generator.evolve(s.project, seeds[i], now, ++evolvePass, random);
        made[i].copyFrom(now);
    }

    /** Puts the originals back, unless a pattern was edited since. */
    void stopEvolving() {
        for (int i = 0; i < seeds.length; i++) {
            if (seeds[i] != null && evolveProject == s.project && s.project.patterns[i].same(made[i])) {
                s.project.patterns[i].copyFrom(seeds[i]);
            }
            seeds[i] = made[i] = null;
        }
        evolving = false;
        evolveProject = null;
        evolvePass = 0;
    }

    void startTour() {
        explaining = welcome = false;
        closeSheet();
        showStop(0);
    }

    private void showStop(int i) {
        tour = i < Help.TOUR.length ? i : -1;
        if (tour >= 0 && (Integer) Help.TOUR[tour][0] >= 0) tab = (Integer) Help.TOUR[tour][0];
        if (tour >= 0) playMode = (Integer) Help.TOUR[tour][1] == H_LIVE ? 1 : 0;
    }

    private void endHelp() {
        if (welcome) s.welcomed();
        explaining = welcome = false;
        explained = null;
        tour = -1;
        host.sheetOpen(sheet != NONE);
    }

    private void explain() {
        explaining = true;
        explained = null;
        tour = -1;
        host.sheetOpen(true);
    }

    /** Works out which step is being heard, and keeps the view on it when following. */
    private void locate() {
        playStep = playPattern = playChain = -1;
        playAt = -1;
        if (!s.engine.isPlaying()) {
            lastStep = -1;
            latched = 0;
            recording = false;
            return;
        }
        long frame = host.heardFrame();
        int pos = s.engine.positionAt(frame);
        if (pos < 0) return;
        playPattern = pos >> 16;
        playChain = s.engine.songMode ? pos >> 8 & 255 : -1;
        playStep = pos & 255;
        playAt = playStep + s.engine.fractionAt(frame);
        boolean looped = playPattern != lastPattern || playStep < lastStep;
        if (looped && lastStep >= 0 && evolving) evolve();
        lastPattern = playPattern;
        lastStep = playStep;
        if (!follow || sheet == STEP) return;
        for (Finger f : fingers) if (f.down) return; // never move the grid under a finger
        if (s.engine.songMode) edit = playPattern;
        if (edit == playPattern) page = playStep / 16;
    }

    private Project.Pattern pattern() { return s.project.patterns[edit]; }

    private void setLive() {
        int m = latched;
        for (Finger f : fingers) if (f.down && f.hit.kind == H_LIVE) m |= 1 << f.hit.a;
        s.engine.live = m;
    }

    /** Sets the tempo from the average gap between taps. */
    private void tapTempo(long time) {
        if (beatCount > 0 && time - beats[(beatCount - 1) % beats.length] > 2000) beatCount = 0;
        beats[beatCount++ % beats.length] = time;
        int n = Math.min(beatCount, beats.length);
        if (n < 3) return;
        long gap = time - beats[(beatCount - n) % beats.length];
        s.project.bpm = Math.max(Project.MIN_BPM, Math.min(Project.MAX_BPM, Math.round(60000f * (n - 1) / Math.max(1, gap))));
        s.touched();
    }

    // ---- sheets ----

    void open(int which) {
        sheet = which;
        confirmDelete = -1;
        if (which == PROJECTS) for (int i = 0; i < Session.SLOTS; i++) slotInfo[i] = s.read(i);
        host.sheetOpen(which != NONE);
        invalidate();
    }

    boolean closeSheet() {
        if (sheet == LESSON && questWon) { leaveQuest(); return true; }
        if (explaining || tour >= 0) { endHelp(); invalidate(); return true; }
        if (sheet == NONE) return false;
        open(NONE);
        return true;
    }

    // ---- touch ----

    /** Area for an action, as laid out in the last frame. */
    Hit find(int kind, int a, int v) {
        for (int i = hitCount - 1; i >= 0; i--) {
            Hit h = hits[i];
            if (h.kind == kind && h.a == a && (v < 0 || h.v == v)) return h;
        }
        return null;
    }

    private Hit under(float x, float y) {
        for (int i = hitCount - 1; i >= 0; i--) if (hits[i].has(x, y)) return hits[i];
        return null;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int act = e.getActionMasked(), idx = e.getActionIndex(), id = e.getPointerId(idx);
        switch (act) {
            case MotionEvent.ACTION_DOWN:
            case MotionEvent.ACTION_POINTER_DOWN: {
                if (id >= fingers.length) break;
                Hit h = under(e.getX(idx), e.getY(idx));
                if (h == null) break;
                if (explaining && h.kind != H_CARD_END) {
                    String[] what = Help.explain(h.kind, h.a, s.project, track);
                    if (h.kind == H_TAB) tab = h.a;
                    if (h.kind == H_PLAYMODE) playMode = h.a;
                    if (what != null) { explained = what; pointed.copy(h); }
                    break;
                }
                Finger f = fingers[id];
                f.hit.copy(h);
                f.down = true;
                f.moved = false;
                f.mode = G_TAP;
                f.x = e.getX(idx);
                f.y = e.getY(idx);
                down(f, e.getEventTime());
                break;
            }
            case MotionEvent.ACTION_MOVE:
                for (int i = 0; i < e.getPointerCount(); i++) {
                    int p = e.getPointerId(i);
                    if (p < fingers.length && fingers[p].down) move(fingers[p], e.getX(i), e.getY(i));
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_POINTER_UP:
                if (id < fingers.length && fingers[id].down) {
                    Finger f = fingers[id];
                    f.down = false;
                    removeCallbacks(f);
                    up(f, e.getX(idx), e.getY(idx));
                }
                break;
            case MotionEvent.ACTION_CANCEL:
                for (Finger f : fingers) {
                    if (f.down && (f.hit.kind == H_KEY || f.hit.kind == H_PAD)) host.letGo(f.step, f.note);
                    f.down = false;
                    removeCallbacks(f);
                }
                break;
            default:
        }
        setLive();
        invalidate();
        return true;
    }

    private void down(Finger f, long time) {
        Hit h = f.hit;
        Project p = s.project;
        switch (h.kind) {
            case H_STEP: {
                s.snapshot();
                track = h.a;
                Project.Pattern pt = pattern();
                f.wasOn = pt.vel[h.a][h.v] > 0;
                if (!f.wasOn) {
                    pt.clearStep(h.a, h.v);
                    pt.vel[h.a][h.v] = 80;
                    pt.len[h.a][h.v] = (byte) Generator.length(p.engine[h.a]);
                    if (!s.engine.isPlaying()) host.tap(h.a, 80, 0);
                }
                postDelayed(f, 420);
                break;
            }
            case H_ROW:
                track = h.a;
                if (!s.engine.isPlaying()) host.tap(track, 85, 0);
                postDelayed(f, 420);
                break;
            case H_AUDITION: host.tap(track, 85, 0); break;
            case H_SLIDER: {
                s.snapshot();
                int key = h.a + (h.a < 8 || h.a >= 24 && h.a < 28 ? track * 100 : 0);
                if (key == lastTapHit && time - lastTapTime < 300) {
                    setSlider(h.a, sliderDefault(h.a));
                    f.mode = G_DONE;
                }
                lastTapHit = key;
                lastTapTime = time;
                f.start = slider(h.a);
                break;
            }
            case H_MORPH: s.snapshot(); f.start = morph; morphTo(f, f.x); break;
            case H_KEY: case H_PAD: {
                f.note = h.kind == H_KEY ? h.a : 0;
                f.step = h.kind == H_PAD ? h.a : track;
                if (h.kind == H_PAD) track = h.a;
                f.since = playing();
                host.press(f.step, 85, f.note);
                break;
            }
            case H_BPM: s.snapshot(); f.start = p.bpm; break;
            case H_LIVE:
                usedLive |= s.engine.isPlaying();
                if (latch) { latched ^= 1 << h.a; f.down = false; }
                break;
            case H_TEMPO_TAP: s.snapshot(); tapTempo(time); break;
            case H_NUDGE: s.snapshot(); nudge(h.a); postDelayed(f, 380); break;
            case H_CHAIN: postDelayed(f, 420); break;
            case H_STEP_VALUE: s.snapshot(); setBar(f, f.x); break;
            case H_PLAY: host.setPlaying(!s.engine.isPlaying()); break; // on touch, so it starts in time
            default:
        }
    }

    private void nudge(int by) {
        s.project.bpm = Math.max(Project.MIN_BPM, Math.min(Project.MAX_BPM, s.project.bpm + by));
        s.touched();
    }

    /** Long press. */
    private void held(Finger f) {
        Hit h = f.hit;
        if (h.kind == H_NUDGE) { nudge(h.a); postDelayed(f, 60); return; }
        if (f.moved || f.mode != G_TAP) return;
        f.mode = G_DONE;
        if (h.kind == H_STEP) {
            track = h.a;
            stepEdit = h.v;
            open(STEP);
        } else if (h.kind == H_ROW) {
            s.snapshot();
            s.project.mute[h.a] = !s.project.mute[h.a];
            s.touched();
        } else if (h.kind == H_CHAIN) {
            s.snapshot();
            synchronized (s.project.chain) { if (h.a < s.project.chain.size()) s.project.chain.remove(h.a); }
            if (s.project.chainAt(0) == null) s.engine.songMode = false;
            s.touched();
        }
        invalidate();
    }

    private void move(Finger f, float x, float y) {
        Hit h = f.hit;
        float dx = x - f.x, dy = y - f.y;
        if (Math.abs(dx) > 10 * u || Math.abs(dy) > 10 * u) f.moved = true;
        Project p = s.project;
        switch (h.kind) {
            case H_STEP: {
                if (f.mode == G_DONE || sheet != NONE) return;
                Project.Pattern pt = pattern();
                if (f.mode == G_TAP) {
                    if (Math.abs(dy) > 14 * u && Math.abs(dy) > Math.abs(dx)) {
                        f.mode = G_VELOCITY;
                        f.start = pt.vel[h.a][h.v];
                        f.y = y;
                        dy = 0;
                    } else if (!h.has(x, h.t + 1) && Math.abs(dx) > Math.abs(dy)) {
                        f.mode = G_PAINT;
                        if (f.wasOn) pt.clearStep(h.a, h.v);
                    } else return;
                    removeCallbacks(f);
                }
                if (f.mode == G_VELOCITY) {
                    pt.vel[h.a][h.v] = (byte) Math.max(5, Math.min(100, f.start - dy / u * 0.9f));
                } else {
                    Hit o = under(x, y);
                    if (o != null && o.kind == H_STEP && o.a == h.a) {
                        boolean on = pt.vel[o.a][o.v] > 0;
                        if (f.wasOn && on) pt.clearStep(o.a, o.v);
                        else if (!f.wasOn && !on) {
                            pt.clearStep(o.a, o.v);
                            pt.vel[o.a][o.v] = 80;
                            pt.len[o.a][o.v] = (byte) Generator.length(p.engine[o.a]);
                        }
                    }
                }
                s.touched();
                break;
            }
            case H_SLIDER: {
                if (f.mode == G_DONE) return;
                // The four big mix sliders lie on their side; everything else goes up and down.
                float v = h.a >= 28 ? f.start + dx / (h.r - h.l - 28 * u) : f.start - dy / Math.max(130 * u, h.b - h.t - 56 * u);
                setSlider(h.a, Math.max(0, Math.min(1, v)));
                s.touched();
                break;
            }
            case H_BPM:
                p.bpm = Math.max(Project.MIN_BPM, Math.min(Project.MAX_BPM, Math.round(f.start - dy / (4 * u) + dx / (4 * u))));
                s.touched();
                break;
            case H_STEP_VALUE: setBar(f, x); break;
            case H_MORPH: morphTo(f, x); break;
            case H_KEY: { // slide along the keys
                Hit o = under(x, y);
                if (o == null || o.kind != H_KEY || o.a == f.note) return;
                letGo(f);
                f.hit.copy(o);
                f.note = o.a;
                f.since = playing();
                host.press(f.step, 85, f.note);
                break;
            }
            default:
        }
    }

    /** All sliders by number: 0 track, 8 master, 16 levels, 24 macros, 28 the four over everything. */
    private float slider(int a) {
        Project p = s.project;
        return a < 8 ? p.track[track][a] : a < 16 ? p.master[a - 8] : a < 24 ? p.track[a - 16][Project.VOL] : a < 28 ? p.tone[track][a - 24] : p.dream[a - 28];
    }

    private float sliderDefault(int a) {
        Project p = s.project;
        int e = p.engine[track];
        if (a < 8 && a != Project.DECAY) return Kits.trackDefault(p.kit, track, a);
        if (a < 8) return e == Tones.KIT ? 1 : Tones.macroDefault(e, p.preset[track], 4);
        return a < 16 ? Kits.masterDefault(p.kit, a - 8) : a < 24 ? Kits.trackDefault(p.kit, a - 16, Project.VOL)
                : a < 28 ? Tones.macroDefault(e, p.preset[track], a - 24) : a == 28 || a == 30 ? 0.5f : 0;
    }

    private void setSlider(int a, float v) {
        Project p = s.project;
        boolean tone = p.engine[track] == Tones.KIT ? a == Project.FILTER : a == 24;
        if (a < 8) p.track[track][a] = v;
        else if (a < 16) p.master[a - 8] = v;
        else if (a < 24) p.track[a - 16][Project.VOL] = v;
        else if (a < 28) p.tone[track][a - 24] = v;
        else p.dream[a - 28] = v;
        if (recording && tone && playPattern >= 0) { // recorded movement becomes one tone setting per step
            Project.Pattern pt = p.patterns[playPattern];
            if (pt.vel[track][playStep] > 0) pt.lock[track][playStep] = (byte) (1 + Math.round(v * 100));
        }
    }

    private void morphTo(Finger f, float x) {
        morph = Math.max(0, Math.min(1, (x - f.hit.l - 14 * u) / (f.hit.r - f.hit.l - 28 * u)));
        s.project.morph(morph);
        s.touched();
    }

    /** Position being heard as pattern * 64 + step, with rounding to the nearest step, or -1 when stopped. */
    private long playing() {
        if (!s.engine.isPlaying()) return -1;
        long frame = host.heardFrame();
        int pos = s.engine.positionAt(frame);
        if (pos < 0) return -1;
        int pattern = pos >> 16, step = (pos & 255) + (s.engine.fractionAt(frame) > 0.55f ? 1 : 0);
        return pattern * 64L + step % s.project.patterns[pattern].length;
    }

    /** Ends a held note and, while recording, writes it into the pattern that is playing. */
    private void letGo(final Finger f) {
        host.letGo(f.step, f.note);
        final long since = f.since, now = playing();
        if (!recording || since < 0) return;
        final int t = f.step, note = f.note, at = (int) (since % 64);
        final Project p = s.project;
        final Project.Pattern pt = p.patterns[(int) (since / 64)];
        int held = now < 0 || now / 64 != since / 64 ? 1 : (int) ((now % 64 - at + pt.length) % pt.length);
        final int len = Math.max(1, Math.min(16, held));
        postDelayed(new Runnable() { // after the step has passed, so the note is not heard twice
            @Override public void run() {
                if (s.project != p) return;
                s.snapshot();
                pt.clearStep(t, at);
                pt.vel[t][at] = 85;
                pt.note[t][at] = (byte) note;
                pt.len[t][at] = (byte) len;
                s.touched();
            }
        }, 140);
    }

    private void setBar(Finger f, float x) {
        Hit h = f.hit;
        float in = (x - h.l - 10 * u) / (h.r - h.l - 20 * u);
        int cell = Math.max(0, Math.min(h.v - 1, Math.round(in * (h.v - 1))));
        Project.Pattern pt = pattern();
        int i = stepEdit;
        switch (h.a) {
            case 0: pt.vel[track][i] = (byte) ((cell + 1) * 5); break;
            case 1: pt.roll[track][i] = (byte) (cell + 1); break;
            case 2: {
                int n = s.project.tonal(track) ? Generator.snap(cell - h.v / 2, s.project.scale) : cell - h.v / 2;
                if (pt.note[track][i] != n) {
                    pt.note[track][i] = (byte) n;
                    if (!s.engine.isPlaying()) host.tap(track, pt.vel[track][i], n);
                }
                break;
            }
            case 6: s.project.scale = cell; break;
            case 7: pt.time[track][i] = (byte) ((cell - 10) * 4); break;
            case 8: pt.len[track][i] = (byte) (cell + 1); break;
            case 9: pt.lock[track][i] = (byte) (cell == 0 ? 0 : 1 + Math.round((cell - 1) * 100f / (h.v - 2))); break;
            case 3: pt.chance[track][i] = (byte) ((cell + 1) * 10); break;
            case 4: euclidHits = cell + 1; pt.euclid(track, euclidHits, euclidShift); break;
            default: euclidShift = cell; pt.euclid(track, euclidHits, euclidShift);
        }
        s.touched();
    }

    private void up(Finger f, float x, float y) {
        Hit h = f.hit;
        Project p = s.project;
        Project.Pattern pt = pattern();
        if (tour >= 0 && h.kind == (Integer) Help.TOUR[tour][1] && ((Integer) Help.TOUR[tour][0] < 0 || tab == (Integer) Help.TOUR[tour][0])
                && h.kind != H_GEN && h.kind != H_KITS && h.kind != H_SLIDER && h.kind != H_ENGINE && !(tour == 3 && f.mode == G_TAP)) {
            final int now = tour; // did what the tour asked, so move on after a moment to see the result
            postDelayed(new Runnable() { public void run() { if (tour == now) { showStop(now + 1); invalidate(); } } }, 900);
        }
        if (h.kind == H_STEP) {
            if (f.mode == G_TAP && f.wasOn) pt.clearStep(h.a, h.v);
            s.touched();
            return;
        }
        if (h.kind == H_KEY || h.kind == H_PAD) { letGo(f); return; }
        if (f.mode == G_DONE || !h.has(x, y)) return; // slid off: no action
        switch (h.kind) {
            case H_PAGE:
                if (h.a * 16 >= pt.length) { s.snapshot(); pt.setLength((h.a + 1) * 16); s.touched(); }
                page = h.a;
                if (s.engine.isPlaying()) follow = false;
                break;
            case H_LEN:
                s.snapshot();
                pt.setLength(pt.length == 64 ? 16 : pt.length + 16);
                page = Math.min(page, pt.length / 16 - 1);
                s.touched();
                break;
            case H_FOLLOW: follow = !follow; break;
            case H_TAB: tab = h.a; break;
            case H_MUTE: s.snapshot(); p.mute[h.a] = !p.mute[h.a]; s.touched(); break;
            case H_SOLO: s.snapshot(); p.solo[h.a] = !p.solo[h.a]; s.touched(); break;
            case H_GEN: open(GENERATE); break;
            case H_BANK: bank(h.a); break;
            case H_COPY: clipboard = new Project.Pattern(); clipboard.copyFrom(pt); break;
            case H_PASTE: s.snapshot(); pt.copyFrom(clipboard); page = 0; s.touched(); break;
            case H_CLEAR: s.snapshot(); pt.clear(); s.touched(); break;
            case H_CHAIN:
                s.snapshot();
                synchronized (p.chain) {
                    int[] e = p.chain.get(h.a);
                    p.chain.set(h.a, new int[]{e[0], e[1] == 8 ? 1 : e[1] * 2});
                }
                s.touched();
                break;
            case H_CHAIN_ADD: s.snapshot(); p.chain.add(new int[]{edit, 1}); s.touched(); break;
            case H_MODE:
                s.engine.chainPos = 0;
                s.engine.songMode = !s.engine.songMode;
                if (s.engine.isPlaying()) s.engine.start(); // restart from the top of the song or pattern
                break;
            case H_EXPORT: open(EXPORT); break;
            case H_KITS: open(KITS); break;
            case H_PROJECTS: open(PROJECTS); break;
            case H_UNDO: s.undo(); page = Math.min(page, pattern().length / 16 - 1); break;
            case H_CLOSE: closeSheet(); break;
            case H_USE_KIT: if (h.a != p.kit) s.setKit(h.a); break;
            case H_DEMO:
                stopEvolving();
                if (h.a == Worlds.COUNT) s.surprise(random); else s.loadDemo(h.a);
                page = 0;
                showPattern(0);
                if (h.a < Worlds.COUNT) closeSheet(); // stays open for another roll of the dice
                break;
            case H_ENGINE: open(ENGINE); break;
            case H_USE_ENGINE: useEngine(h.a, 0); closeSheet(); break;
            case H_PRESET: {
                int n = Tones.PRESETS[p.engine[track]].length;
                useEngine(p.engine[track], (p.preset[track] + h.a + n) % n);
                break;
            }
            case H_CHORD: s.snapshot(); p.chord[track] = (p.chord[track] + 1) % Tones.CHORDS.length; s.touched(); break;
            case H_ARP: s.snapshot(); p.arp[track] = (p.arp[track] + 1) % Tones.ARPS.length; s.touched(); break;
            case H_REC:
                recording = !recording;
                if (recording && !s.engine.isPlaying()) host.setPlaying(true);
                break;
            case H_PLAYMODE: playMode = h.a; break;
            case H_MIXMODE: mixMode = h.a; break;
            case H_KITMODE: kitMode = h.a; break;
            case H_SCENE:
                s.snapshot();
                p.scene[h.a] = p.controls();
                morph = h.a;
                s.touched();
                break;
            case H_ROOT: s.snapshot(); p.key = (p.key + 1) % 12; s.touched(); break;
            case H_SCALE: s.snapshot(); p.scale = (p.scale + 1) % Generator.SCALES.length; s.touched(); break;
            case H_COLOURS: s.setWallpaper(!s.wallpaper()); break;
            case H_SLOT:
                stopEvolving();
                if (h.a != s.slot) {
                    host.setPlaying(false);
                    s.open(h.a);
                    s.engine.songMode = false;
                    page = 0;
                    showPattern(0);
                }
                closeSheet();
                break;
            case H_DELETE:
                if (confirmDelete != h.a) { confirmDelete = h.a; break; }
                s.delete(h.a);
                open(PROJECTS);
                break;
            case H_STEP_OFF: s.snapshot(); pt.clearStep(track, stepEdit); s.touched(); closeSheet(); break;
            case H_VARY: s.snapshot(); pt.vary(track, random); s.touched(); break;
            case H_CLEAR_TRACK:
                s.snapshot();
                for (int i = 0; i < Project.STEPS; i++) pt.clearStep(track, i);
                s.touched();
                break;
            case H_RENDER: s.export(edit, h.a); break;
            case H_SHARE: host.share(); break;
            case H_HELP: open(HELP); break;
            case H_LATCH: latch = !latch; latched = 0; break;
            case H_EVOLVE: if (evolving) stopEvolving(); else evolving = true; break;
            case H_SHIFT: s.snapshot(); pt.nudge(track, h.a); s.touched(); break;
            case H_HUMANISE: s.snapshot(); pt.humanise(track, random); s.touched(); break;
            case H_NEW_BEAT: s.snapshot(); Generator.beat(p, edit, random); s.touched(); break;
            case H_NEW_TUNE: s.snapshot(); Generator.tunes(p, edit, random); s.touched(); break;
            case H_QUESTS: open(QUESTS); break;
            case H_QUEST: startQuest(h.a); break;
            case H_WHY: open(LESSON); break;
            case H_QUEST_EXIT: leaveQuest(); break;
            case H_LESSON_GO:
                if (!questWon) closeSheet();
                else if (quest == Quests.ALL.length - 1) leaveQuest();
                else enterQuest(quest + 1);
                break;
            case H_VISUAL: open(VISUAL); break;
            case H_LAYER: visuals.focus = visuals.focus == h.a ? -1 : h.a; break;
            case H_VIS_STYLE: visual = (visual + 1) % Visuals.NAMES.length; break;
            case H_TOUR: startTour(); break;
            case H_EXPLAIN: if (sheet == HELP) closeSheet(); explain(); break;
            case H_CARD_END: endHelp(); break;
            case H_CARD_NEXT:
                if (welcome) { s.welcomed(); startQuest(0); }
                else { showStop(tour + 1); if (tour < 0) endHelp(); }
                break;
            case H_CARD_BACK:
                if (welcome) { s.welcomed(); startTour(); } else showStop(tour - 1);
                break;
            case H_CANCEL: s.exportCancel = true; break;
            default:
        }
    }

    /** Puts an instrument on the selected track and lets you hear it. */
    private void useEngine(int engine, int preset) {
        s.snapshot();
        Project p = s.project;
        boolean fresh = engine != p.engine[track];
        Tones.preset(p, track, engine, preset);
        if (fresh && Generator.length(engine) > 1) for (Project.Pattern pt : p.patterns) Generator.stretch(p, pt, track, random);
        s.touched();
        if (!s.engine.isPlaying()) host.tap(track, 85, 0);
    }

    private void showPattern(int i) {
        edit = i;
        s.engine.pattern = i;
        s.engine.queued = -1;
        s.engine.chainPos = 0;
    }

    /** Picks a pattern. While one is playing, the new one waits for it to finish. */
    private void bank(int i) {
        edit = i;
        page = 0;
        if (s.engine.isPlaying()) {
            if (s.engine.songMode) follow = false;
            else s.engine.queued = i == s.engine.pattern ? -1 : i;
        } else s.engine.pattern = i;
    }
}
