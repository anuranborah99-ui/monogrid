package app.monogrid;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Insets;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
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
        long heardFrame();
        void share();
        void sheetOpen(boolean open);
    }

    private static final int T = Project.TRACKS;
    static final int TAB_STEPS = 0, TAB_SOUND = 1, TAB_FX = 2, TAB_SONG = 3, TAB_LIVE = 4;
    private static final String[] TABS = {"STEPS", "SOUND", "FX", "SONG", "LIVE"};
    private static final int[] TAB_ORDER = {TAB_STEPS, TAB_SOUND, TAB_FX, TAB_LIVE, TAB_SONG};
    static final int NONE = 0, KITS = 1, PROJECTS = 2, STEP = 3, GENERATE = 4, EXPORT = 5, HELP = 6, VISUAL = 7, LESSON = 8, QUESTS = 9;
    private static final String[] TRACK_PARAMS = {"VOL", "PITCH", "DECAY", "PAN", "FILT", "DRIVE", "DELAY", "VERB"};
    private static final String[] MASTER_PARAMS = {"VOL", "SWING", "FILT", "DRIVE", "DUCK", "TIME", "FDBK", "ROOM"};
    private static final String[] TIMES = {"1/16", "1/8", "1/8.", "1/4", "1/4."};

    // What a touch area does.
    static final int H_BLOCK = 0, H_STEP = 1, H_ROW = 2, H_PAGE = 3, H_LEN = 4, H_FOLLOW = 5, H_TAB = 6, H_SLIDER = 7,
            H_PLAY = 8, H_BPM = 9, H_NUDGE = 10, H_MUTE = 11, H_SOLO = 12, H_GEN = 13, H_BANK = 14, H_COPY = 15,
            H_PASTE = 16, H_CLEAR = 17, H_CHAIN = 18, H_CHAIN_ADD = 19, H_MODE = 20, H_EXPORT = 21, H_KITS = 22,
            H_PROJECTS = 23, H_UNDO = 24, H_CLOSE = 25, H_USE_KIT = 26, H_DEMO = 27, H_SLOT = 28, H_DELETE = 29,
            H_STEP_VALUE = 30, H_STEP_OFF = 31, H_EUCLID = 32, H_VARY = 33, H_CLEAR_TRACK = 34, H_RENDER = 35,
            H_SHARE = 36, H_CANCEL = 37, H_AUDITION = 38,
            H_HELP = 39, H_TOUR = 40, H_EXPLAIN = 41, H_CARD_END = 42, H_CARD_NEXT = 43, H_CARD_BACK = 44, H_VISUAL = 45, H_VIS_STYLE = 46,
            H_LIVE = 47, H_TEMPO_TAP = 48, H_LATCH = 49, H_EVOLVE = 50, H_SHIFT = 51, H_HUMANISE = 52, H_NEW_BEAT = 53,
            H_NEW_TUNE = 54, H_QUESTS = 55, H_QUEST = 56, H_LESSON_GO = 57, H_WHY = 58, H_QUEST_EXIT = 59, H_LAYER = 60;

    private static final String[][] LIVE = {{"REPEAT", "1/4"}, {"REPEAT", "1/8"}, {"REPEAT", "1/16"}, {"REPEAT", "1/32"},
        {"REVERSE", ""}, {"TAPE", "STOP"}, {"CRUSH", ""}, {"ECHO", "OUT"},
        {"DIVE", ""}, {"RISE", ""}, {"NO", "KICK"}, {"DRUM", "FILL"}};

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
        @Override public void run() { if (down) held(this); }
    }

    private final Session s;
    private final Host host;
    private final Paint fill = new Paint(), line = new Paint(), text = new Paint();
    private final Path path = new Path();
    private final RectF tmp = new RectF();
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

    private final Visuals visuals;
    int visual;
    private float playAt = -1;

    // Live screen.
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
    private int accent, bg;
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
        accent = Kits.COLORS[s.project.kit];
        text.setTypeface(Typeface.createFromAsset(c.getAssets(), "departure.ttf"));
        visuals = new Visuals(text.getTypeface());
        text.setAntiAlias(true);
        fill.setAntiAlias(true);
        line.setAntiAlias(true);
        line.setStyle(Paint.Style.STROKE);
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

    // ---- drawing helpers ----

    private static int mix(int a, int b, float f) {
        f = Math.max(0, Math.min(1, f));
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }

    /** Accent colour at a strength from 0 (background) to 1. The whole screen uses only these shades. */
    private int shade(float f) { return mix(bg, accent, f); }

    private void box(Canvas c, float l, float t, float r, float b, int color) {
        fill.setColor(color);
        float q = Math.min(2.5f * u, Math.min(r - l, b - t) / 4);
        tmp.set(l, t, r, b);
        c.drawRoundRect(tmp, q, q, fill);
    }

    private void frame(Canvas c, float l, float t, float r, float b, int color, float width) {
        line.setColor(color);
        line.setStrokeWidth(width);
        float h = width / 2, q = Math.min(2.5f * u, Math.min(r - l, b - t) / 4);
        tmp.set(l + h, t + h, r - h, b - h);
        c.drawRoundRect(tmp, q, q, line);
    }

    /** The pixel font is drawn on an 11 px grid, so sizes snap to it and stay sharp. */
    private void font(float size) { text.setTextSize(Math.max(11, Math.round(size * u / 11f) * 11)); }

    /** align: 0 left, 1 centre, 2 right. Vertically centred on y. */
    private void print(Canvas c, String str, float x, float y, float size, int color, int align) {
        font(size);
        text.setColor(color);
        float w = text.measureText(str);
        c.drawText(str, Math.round(align == 0 ? x : align == 1 ? x - w / 2 : x - w),
                Math.round(y + text.getTextSize() * 0.32f), text);
    }

    private float width(String str, float size) { font(size); return text.measureText(str); }

    private void hit(float l, float t, float r, float b, int kind, int a, int v) {
        if (hitCount == hits.length) return;
        Hit h = hits[hitCount++];
        h.l = l; h.t = t; h.r = r; h.b = b; h.kind = kind; h.a = a; h.v = v;
    }

    private boolean pressed(int kind, int a) {
        for (Finger f : fingers) if (f.down && f.hit.kind == kind && f.hit.a == a) return true;
        return false;
    }

    private void button(Canvas c, float l, float t, float r, float b, String label, boolean on, boolean enabled,
                        int kind, int a) {
        boolean p = enabled && pressed(kind, a);
        if (on) box(c, l, t, r, b, shade(p ? 0.75f : 1));
        else {
            box(c, l, t, r, b, shade(p ? 0.35f : 0.09f));
            frame(c, l, t, r, b, shade(enabled ? 0.38f : 0.16f), u);
        }
        print(c, label, (l + r) / 2, (t + b) / 2, 11, on ? bg : shade(enabled ? 0.95f : 0.32f), 1);
        if (enabled) hit(l, t, r, b, kind, a, 0);
    }

    // ---- frame ----

    @Override protected void onDraw(Canvas c) {
        long now = System.nanoTime();
        float dt = lastFrame == 0 ? 0.016f : Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        boolean animate = s.engine.isPlaying() || s.exportProgress >= 0;

        int target = Kits.COLORS[s.project.kit];
        if (accent != target) {
            if (shown < 0) { shown = 0; fromColor = accent; }
            shown += dt * 5;
            accent = shown >= 1 ? target : mix(fromColor, target, shown);
            animate |= shown < 1;
            if (shown >= 1) shown = -1;
        } else shown = -1;
        bg = mix(0xFF060607, accent, 0.035f);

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

        c.drawColor(bg);
        hitCount = 0;
        float x0 = inset.left, y0 = inset.top, x1 = getWidth() - inset.right, y1 = getHeight() - inset.bottom;
        float d = getResources().getDisplayMetrics().density, w = (x1 - x0) / d, h = (y1 - y0) / d;
        boolean wide = w > h * 1.15f;
        float k = wide ? Math.min(w / 700, h / 330) : Math.min(w / 360, h / 660);
        u = d * Math.max(0.7f, Math.min(1.7f, k));
        float m = 10 * u;
        if (sheet == VISUAL) visual(c, x0 + m, y0 + 6 * u, x1 - m, y1 - 6 * u);
        else if (wide) landscape(c, x0 + m, y0 + 6 * u, x1 - m, y1 - 6 * u);
        else portrait(c, x0 + m, y0 + 4 * u, x1 - m, y1 - 6 * u);

        if (sheet != NONE && sheet != VISUAL) {
            c.drawColor(0xB0000000);
            hitCount = 0;
            hit(0, 0, getWidth(), getHeight(), H_CLOSE, 0, 0);
            sheet(c, x0 + m, y0 + m, x1 - m, y1 - m, wide);
        }
        if (explaining) {
            if (explained != null) frame(c, pointed.l, pointed.t, pointed.r, pointed.b, 0xFFFFFFFF, 2.5f * u);
            boolean low = explained != null && (pointed.t + pointed.b) / 2 > getHeight() / 2f;
            card(c, x0 + m, y0 + m, x1 - m, y1 - m, low, explained == null ? "WHAT DOES THIS DO?" : explained[0],
                    explained == null ? "Tap any control to find out. Nothing will change while this is open. "
                            + "Tabs still switch, so you can explore every screen." : explained[1], null, null);
        } else if (welcome && sheet == NONE) {
            card(c, x0 + m, y0 + m, x1 - m, y1 - m, false, "HELLO, I AM TICK",
                    "I keep time down here. Never made music? I will teach you from zero, one small quest at a time. "
                            + "If you know your way around, take the tour. You can always find me under ?.",
                    "TOUR", "TEACH ME");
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
                frame(c, pointed.l - 2 * u, pointed.t - 2 * u, pointed.r + 2 * u, pointed.b + 2 * u, 0xFFFFFFFF, 2.5f * u);
            }
            boolean low = at != null && (pointed.t + pointed.b) / 2 > getHeight() / 2f;
            card(c, x0 + m, y0 + m, x1 - m, y1 - m, low, (tour + 1) + "/" + Help.TOUR.length + " " + stop[3],
                    tour == 0 && pattern().isEmpty() ? Help.EMPTY : (String) stop[4], tour > 0 ? "BACK" : null, tour == Help.TOUR.length - 1 ? "DONE" : "NEXT");
        }
        if (animate) postInvalidateOnAnimation(); else lastFrame = 0;
    }

    /** Help card, placed on the half of the screen away from what it talks about. */
    private void card(Canvas c, float l, float t, float r, float b, boolean top, String title, String body,
                      String back, String next) {
        float w = Math.min(r - l, 380 * u), cx = (l + r) / 2, pad = 12 * u, lh = 15 * u, bh = 38 * u;
        if (sheet == NONE && getHeight() > getWidth()) b -= 103 * u; // keep play and tabs within reach
        l = cx - w / 2;
        r = cx + w / 2;
        float face = 34 * u;
        List<String> lines = wrap(body, w - pad * 2 - face);
        float h = pad + 14 * u + 6 * u + Math.max(2, lines.size()) * lh + 8 * u + bh + pad;
        float y = top ? t : b - h;
        int paper = mix(bg, accent, 0.12f);
        box(c, l, y, r, y + h, paper);
        frame(c, l, y, r, y + h, 0xFFFFFFFF, 1.5f * u);
        hit(l, y, r, y + h, H_BLOCK, 0, 0);
        tick(c, l + pad + 13 * u, y + pad + 30 * u, 28 * u);
        print(c, title, l + pad + face, y + pad + 6 * u, 11, 0xFFFFFFFF, 0);
        for (int i = 0; i < lines.size(); i++) {
            print(c, lines.get(i), l + pad + face, y + pad + 14 * u + 6 * u + (i + 0.5f) * lh, 11, shade(0.95f), 0);
        }
        float by = y + h - pad - bh, g = 6 * u, bw = (w - pad * 2 - g * 2) / 3;
        button(c, l + pad, by, l + pad + bw, by + bh, next == null ? "CLOSE" : "SKIP", next == null, true, H_CARD_END, 0);
        if (back != null) button(c, l + pad + bw + g, by, l + pad + bw * 2 + g, by + bh, back, false, true, H_CARD_BACK, 0);
        if (next != null) button(c, r - pad - bw, by, r - pad, by + bh, next, true, true, H_CARD_NEXT, 0);
    }

    private List<String> wrap(String body, float w) {
        List<String> out = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : body.split(" ")) {
            if (row.length() > 0 && width(row + " " + word, 11) > w) { out.add(row.toString()); row.setLength(0); }
            if (row.length() > 0) row.append(' ');
            row.append(word);
        }
        out.add(row.toString());
        return out;
    }

    /** Tick, bouncing on the beat and blinking now and then. */
    private void tick(Canvas c, float cx, float bottom, float size) {
        boolean on = playStep >= 0;
        float frac = on ? playAt / 4 - (float) Math.floor(playAt / 4) : 0;
        float squash = on ? (frac < 0.25f ? 0.3f * (1 - frac * 4) : -0.1f) : 0;
        boolean blink = on && playStep % 32 == 30;
        Sprites.tick(c, fill, cx, bottom, size, squash, on ? playStep / 2 : 0, blink, accent, shade(0.6f), 0xFF050506, 0xFFFFFFFF);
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

    /** Replaces the header during a quest: what to do, how far along, and a way out. */
    private void questBar(Canvas c, float l, float t, float r, float b) {
        Quests.Quest q = Quests.ALL[quest];
        boolean tall = b - t > 60 * u;
        frame(c, l, t, r, b, questWon ? 0xFFFFFFFF : shade(0.8f), 1.5f * u);
        float g = 5 * u, pad = 8 * u, size = Math.min(b - t - pad, 44 * u);
        tick(c, l + pad + size / 2, (tall ? t + pad + size : b - pad / 2), size);
        int[] p = Quests.progress(quest, s.project, s.engine, usedLive, !s.exported.isEmpty());
        float x = l + pad * 2 + size, bw = tall ? 52 * u : 44 * u, bh = tall ? 26 * u : b - t - 8 * u;
        float by = b - bh - (tall ? 6 : 4) * u, bx = r - bw * 3 - g * 2 - 6 * u;
        button(c, bx, by, bx + bw, by + bh, "WHY?", false, true, H_WHY, 0);
        button(c, bx + bw + g, by, bx + bw * 2 + g, by + bh, "UNDO", false, s.canUndo(), H_UNDO, 0);
        button(c, bx + bw * 2 + g * 2, by, bx + bw * 3 + g * 2, by + bh, "EXIT", false, true, H_QUEST_EXIT, 0);
        String goal = questWon ? "Well done!" : q.goal;
        List<String> lines = wrap(goal, (tall ? r - pad : bx - g) - x);
        float lh = 14 * u, y = tall ? t + 13 * u : (t + b) / 2 - (lines.size() - 1) * lh / 2;
        for (int i = 0; i < lines.size() && i < 3; i++) print(c, lines.get(i), x, y + i * lh, 11, shade(1), 0);
        if (!tall) return;
        float w = Math.min(14 * u, (bx - g - x) / p[1]); // one box per thing to do
        for (int i = 0; i < p[1]; i++) {
            float px = x + i * w;
            if (i < p[0]) box(c, px, by + 7 * u, px + w - 3 * u, by + 18 * u, shade(1));
            else frame(c, px, by + 7 * u, px + w - 3 * u, by + 18 * u, shade(0.5f), u);
        }
    }

    /** A step the current quest is asking for and that is still empty. */
    private boolean wanted(int t, int step) {
        if (quest < 0 || questWon || edit != 0 || t != Quests.ALL[quest].track) return false;
        for (int k : Quests.ALL[quest].steps) if (k == step) return pattern().vel[t][step] == 0;
        return false;
    }

    private float blink() { return 0.55f + 0.45f * (float) Math.sin(System.nanoTime() / 1.6e8); }

    /** Points at the control a quest is about, when it is not a set of steps. */
    private void questPointer(Canvas c) {
        Quests.Quest q = Quests.ALL[quest];
        if (questWon || q.point < 0) return;
        boolean slider = q.tab == TAB_SOUND || q.tab == TAB_FX;
        if (tab != q.tab) {
            Hit h = find(H_TAB, q.tab, -1);
            if (h != null) frame(c, h.l, h.t, h.r, h.b, mix(accent, 0xFFFFFFFF, blink()), 2.5f * u);
            return;
        }
        if (q.point == H_STEP) return;
        for (int i = 0; i < hitCount; i++) {
            Hit h = hits[i];
            if (slider ? h.kind == H_SLIDER && h.a == q.point : h.kind == q.point && q.point != H_LIVE) {
                frame(c, h.l - 2 * u, h.t - 2 * u, h.r + 2 * u, h.b + 2 * u, mix(accent, 0xFFFFFFFF, blink()), 2.5f * u);
            }
        }
    }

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

    /** Full-screen visuals. Tap the picture for the next style, or a sound in SHAPES to see it alone. */
    private void visual(Canvas c, float l, float t, float r, float b) {
        float g = 6 * u, by = b - 44 * u, w = (r - l - g * 2) / 3;
        hit(l, t, r, by - g, H_VIS_STYLE, 0, 0);
        Project.Pattern pt = playPattern >= 0 ? s.project.patterns[playPattern] : pattern();
        visuals.draw(c, visual, l, t + 24 * u, r, by - g * 2, u, accent, bg, s.project, pt, playAt,
                playPattern >= 0 ? playPattern : edit, s.engine.scope, s.engine.scopePos);
        print(c, Kits.NAMES[s.project.kit] + " - " + s.project.bpm + " BPM", l, t + 10 * u, 11, shade(0.9f), 0);
        print(c, visual == 0 ? "TAP A SOUND" : "TAP FOR NEXT", r, t + 10 * u, 11, shade(0.4f), 2);
        if (visual == 0) for (int k = 0; k < T; k++) {
            float y = visuals.rowsT + k * visuals.rowH;
            hit(visuals.rowsL, y, visuals.rowsR, y + visuals.rowH, H_LAYER, k, 0);
        }
        button(c, l, by, l + w, b, s.engine.isPlaying() ? "STOP" : "PLAY", s.engine.isPlaying(), true, H_PLAY, 1);
        button(c, l + w + g, by, r - w - g, b, Visuals.NAMES[visual], false, true, H_VIS_STYLE, 1);
        button(c, r - w, by, r, b, "BACK", false, true, H_CLOSE, 0);
    }

    private Project.Pattern pattern() { return s.project.patterns[edit]; }

    private void portrait(Canvas c, float l, float t, float r, float b) {
        float g = 7 * u, y = t;
        if (quest >= 0) questBar(c, l, y, r, y + 80 * u + g);
        else header(c, l, y, r, y + 34 * u);
        y += 34 * u + g;
        float transport = b - 54 * u, tabs = transport - g - 40 * u;
        float fixed = 46 * u + 34 * u + 40 * u + g * 4;
        float free = tabs - y - fixed;
        // On tall screens the grid takes its share, capped so rows never look stretched.
        float grid = Math.min(free * 0.5f, 8 * 56 * u);
        if (quest < 0) status(c, l, y, r, y + 46 * u);
        y += 46 * u + g;
        grid(c, l, y, r, y + grid);
        y += grid + g;
        pages(c, l, y, r, y + 34 * u);
        y += 34 * u + g;
        strip(c, l, y, r, y + 40 * u);
        y += 40 * u + g;
        panel(c, l, y, r, tabs - g);
        exclude(y, tabs - g);
        tabs(c, l, tabs, r, tabs + 40 * u);
        transport(c, l, transport, r, b);
        if (quest >= 0) questPointer(c);
    }

    private void landscape(Canvas c, float l, float t, float r, float b) {
        float g = 7 * u, top = t + 38 * u, bottom = b - 36 * u;
        float cx = l + 230 * u;
        transport(c, l, t, cx, top);
        if (quest >= 0) questBar(c, cx + g, t, r, top);
        else {
            header(c, r - 290 * u, t, r, top);
            status(c, cx + g, t, r - 290 * u - g, top);
        }
        float y0 = top + g, y1 = bottom - g;
        if (tab == TAB_STEPS) {
            grid(c, l, y0, r, y1);
        } else {
            float mid = l + (r - l) * 0.47f;
            grid(c, l, y0, mid, y1);
            strip(c, mid + g, y0, r, y0 + 38 * u);
            panel(c, mid + g, y0 + 38 * u + g, r, y1);
        }
        exclude(y0, y1);
        float half = l + (r - l) * 0.5f;
        tabs(c, l, bottom, half - g / 2, b);
        pages(c, half + g / 2, bottom, r, b);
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
        float g = 6 * u, uw = 48 * u, pw = 62 * u, hw = 34 * u;
        String name = Kits.NAMES[s.project.kit];
        float kr = Math.min(l + width(name, 11) + 32 * u, r - uw - pw - hw - g * 3);
        box(c, l, t, kr, b, shade(pressed(H_KITS, 0) ? 0.75f : 1));
        print(c, name, l + 9 * u, (t + b) / 2, 11, bg, 0);
        path.rewind();
        float ax = kr - 12 * u, ay = (t + b) / 2;
        path.moveTo(ax - 4 * u, ay - 2.5f * u);
        path.lineTo(ax + 4 * u, ay - 2.5f * u);
        path.lineTo(ax, ay + 3 * u);
        path.close();
        fill.setColor(bg);
        c.drawPath(path, fill);
        hit(l, t, kr, b, H_KITS, 0, 0);
        button(c, r - hw, t, r, b, "?", false, true, H_HELP, 0);
        r -= hw + g;
        button(c, r - uw - pw - g, t, r - uw - g, b, "BEAT " + (s.slot + 1), false, true, H_PROJECTS, 0);
        button(c, r - uw, t, r, b, "UNDO", false, s.canUndo(), H_UNDO, 0);
    }

    /** Pattern letter, step counter and the live scope. */
    private void status(Canvas c, float l, float t, float r, float b) {
        float cy = (t + b) / 2;
        frame(c, l, t, r, b, shade(0.22f), u);
        String name = String.valueOf((char) ('A' + edit));
        print(c, name, l + 12 * u, cy, 22, shade(1), 0);
        float x = l + 34 * u;
        String count = playStep >= 0 ? two(playStep + 1) + "/" + s.project.patterns[playPattern].length
                : "--/" + pattern().length;
        float q = (b - t) * 0.2f;
        print(c, count, x, cy - q, 11, shade(0.9f), 0);
        String mode = s.engine.songMode ? "SONG" : s.engine.queued >= 0 && s.engine.isPlaying()
                ? "NEXT " + (char) ('A' + s.engine.queued) : "LOOP";
        print(c, mode, x, cy + q, 11, shade(0.5f), 0);
        tick(c, x + 64 * u, b - 9 * u, 28 * u);
        float sl = x + 86 * u, sr = r - 10 * u;
        hit(l, t, r, b, H_VISUAL, 0, 0);
        if (pressed(H_VISUAL, 0)) frame(c, l, t, r, b, shade(1), 1.5f * u);
        if (sr - sl < 30 * u) return;
        int n = Math.max(16, (int) ((sr - sl) / (2.5f * u)));
        int at = s.engine.scopePos;
        float amp = (b - t) * 0.42f;
        path.rewind();
        boolean live = false;
        for (int i = 0; i <= n; i++) {
            float v = s.engine.scope[(at - (n - i) * 3 + 4096) & 2047];
            if (Math.abs(v) > 0.004f) live = true;
            float px = sl + (sr - sl) * i / n, py = cy - v * amp;
            if (i == 0) path.moveTo(px, py); else path.lineTo(px, py);
        }
        line.setStrokeWidth(1.3f * u);
        if (live && (s.engine.isPlaying() || level[track] > 0)) {
            line.setColor(shade(0.95f));
            c.drawPath(path, line);
        } else {
            line.setColor(shade(0.3f));
            c.drawLine(sl, cy, sr, cy, line);
        }
    }

    private static String two(int n) { return n < 10 ? "0" + n : String.valueOf(n); }

    /** Eight tracks by sixteen steps. Cells are tappable once they are big enough for a finger. */
    private void grid(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        Project.Pattern pt = pattern();
        float label = 40 * u, rowH = (b - t) / T, x0 = l + label;
        boolean direct = tab == TAB_STEPS && (r - x0) / 16 >= 30 * u;
        float right = direct ? r - 64 * u : r;
        float cw = (right - x0) / 16, gap = Math.max(1.5f * u, cw * 0.07f);
        int from = page * 16;
        int head = playPattern == edit && playStep >= from && playStep < from + 16 ? playStep - from : -1;
        boolean beyond = from >= pt.length;
        if (head >= 0) box(c, x0 + head * cw, t, x0 + (head + 1) * cw, b, shade(0.2f));
        for (int k = 0; k < T; k++) {
            float y = t + k * rowH, y2 = y + rowH, cy = (y + y2) / 2;
            boolean audible = p.audible(k), sel = k == track;
            float lit = audible ? Math.min(1, level[k] * 1.6f) : 0;
            if (sel) box(c, l, y + u, l + label - 5 * u, y2 - u, shade(audible ? 1 : 0.45f));
            else if (lit > 0.03f) box(c, l, y + u, l + label - 5 * u, y2 - u, shade(0.4f * lit));
            int ink = sel ? bg : shade(audible ? 0.9f : 0.28f);
            Icons.draw(c, fill, p.kit, k, l + (label - 5 * u) / 2, cy, label - 10 * u, rowH - 5 * u, ink,
                    mix(sel ? shade(audible ? 1 : 0.45f) : bg, ink, 0.4f));
            hit(l, y, direct ? x0 : right, y2, H_ROW, k, 0);
            float ch = Math.min(rowH - gap, cw * 1.7f);
            for (int i = 0; i < 16; i++) {
                float x = x0 + i * cw;
                cell(c, pt, k, from + i, x + gap / 2, cy - ch / 2, x + cw - gap / 2, cy + ch / 2,
                        audible, i == head, beyond, sel, direct);
                if (direct && !beyond) hit(x, y, x + cw, y2, H_STEP, k, from + i);
            }
            if (direct) {
                float bh = Math.min(rowH - 3 * u, 40 * u), by = cy - bh / 2;
                button(c, right + 6 * u, by, right + 33 * u, by + bh, "M", p.mute[k], true, H_MUTE, k);
                button(c, right + 37 * u, by, r, by + bh, "S", p.solo[k], true, H_SOLO, k);
            }
        }
    }

    private void cell(Canvas c, Project.Pattern pt, int t, int i, float l, float tp, float r, float b,
                      boolean audible, boolean head, boolean beyond, boolean sel, boolean direct) {
        int v = pt.vel[t][i];
        float cx = (l + r) / 2, cy = (tp + b) / 2;
        if (v == 0 || beyond) {
            if (direct && !beyond) box(c, l, tp, r, b, shade(i % 4 == 0 ? 0.17f : 0.09f));
            float q = (i % 4 == 0 ? 1.6f : 1) * u;
            fill.setColor(shade(beyond ? 0.12f : head ? 0.8f : sel ? 0.6f : i % 4 == 0 ? 0.42f : 0.28f));
            c.drawRect(cx - q, cy - q, cx + q, cy + q, fill);
            if (wanted(t, i)) frame(c, l, tp, r, b, mix(bg, 0xFFFFFFFF, blink()), 1.5f * u);
            return;
        }
        float f = (0.42f + 0.58f * v / 100f) * (audible ? 1 : 0.35f);
        int color = head && audible ? mix(accent, 0xFFFFFFFF, 0.65f) : shade(f);
        int rolls = Math.max(1, pt.roll[t][i]);
        float gap = rolls > 1 ? Math.max(1, 1.2f * u) : 0, w = (r - l - gap * (rolls - 1)) / rolls;
        boolean maybe = pt.chance[t][i] < 100;
        for (int k = 0; k < rolls; k++) {
            float x = l + k * (w + gap);
            if (maybe) {
                float h = (b - tp) * pt.chance[t][i] / 100f;
                frame(c, x, tp, x + w, b, color, Math.max(1, 1.1f * u));
                fill.setColor(color);
                c.drawRect(x, b - h, x + w, b, fill);
            } else box(c, x, tp, x + w, b, color);
        }
        int note = pt.note[t][i];
        if (note != 0) { // a notch, higher for higher notes
            float ny = cy - (b - tp) * 0.36f * note / 12f;
            fill.setColor(bg);
            c.drawRect(l, ny - u, r, ny + u, fill);
        }
    }

    private void pages(Canvas c, float l, float t, float r, float b) {
        Project.Pattern pt = pattern();
        float g = 5 * u, lw = 58 * u, fw = 62 * u, w = (r - l - lw - fw - g * 5) / 4;
        for (int i = 0; i < 4; i++) {
            float x = l + i * (w + g);
            boolean in = i * 16 < pt.length, on = i == page;
            boolean here = playPattern == edit && playStep / 16 == i && playStep >= 0;
            button(c, x, t, x + w, b, in ? String.valueOf(i + 1) : "+", on && in, true, H_PAGE, i);
            if (here) {
                float q = x + 5 * u + (w - 10 * u) * (playStep % 16) / 15f;
                fill.setColor(on ? bg : shade(1));
                c.drawRect(q - 2 * u, b - 6 * u, q + 2 * u, b - 3.5f * u, fill);
            }
        }
        float x = l + 4 * (w + g);
        button(c, x, t, x + lw, b, "LEN " + pt.length, false, true, H_LEN, 0);
        button(c, x + lw + g, t, r, b, "FOLLOW", follow, true, H_FOLLOW, 0);
    }

    private void strip(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        float g = 5 * u, bw = 36 * u, gw = 44 * u, wr = r - bw * 2 - gw - g * 3, cy = (t + b) / 2;
        frame(c, l, t, wr, b, shade(pressed(H_AUDITION, 0) ? 0.7f : 0.22f), u);
        String name = Kits.SOUNDS[p.kit][track];
        Icons.draw(c, fill, p.kit, track, l + 24 * u, cy, 34 * u, b - t - 10 * u, shade(1), shade(0.4f));
        print(c, name, l + 47 * u, cy, 11, shade(1), 0);
        float x0 = l + 52 * u + 8 * 7.2f * u, x1 = wr - 7 * u;
        float[] o = s.outline[track];
        int n = Math.min(o.length, (int) ((x1 - x0) / (2.4f * u)));
        float dec = p.track[track][Project.DECAY];
        float sec = s.engine.kit[track].length / (float) Engine.SR;
        for (int i = 0; i < n; i++) {
            float env = dec > 0.98f ? 1 : (float) Math.exp(-sec * i / n / Engine.decaySeconds(dec));
            float h = Math.max(0.6f * u, o[i * o.length / n] * env * (b - t) * 0.38f);
            float x = x0 + (x1 - x0) * i / n;
            fill.setColor(shade(0.35f + 0.6f * Math.min(1, level[track] * 1.6f)));
            c.drawRect(x, cy - h, x + 1.3f * u, cy + h, fill);
        }
        hit(l, t, wr, b, H_AUDITION, 0, 0);
        button(c, wr + g, t, wr + g + bw, b, "M", p.mute[track], true, H_MUTE, track);
        button(c, wr + g * 2 + bw, t, wr + g * 2 + bw * 2, b, "S", p.solo[track], true, H_SOLO, track);
        button(c, r - gw, t, r, b, "GEN", false, true, H_GEN, 0);
    }

    private void tabs(Canvas c, float l, float t, float r, float b) {
        float w = (r - l) / TABS.length;
        frame(c, l, t, r, b, shade(0.38f), u);
        for (int i = 0; i < TABS.length; i++) {
            float x = l + i * w;
            int k = TAB_ORDER[i];
            boolean on = k == tab;
            if (on || pressed(H_TAB, k)) box(c, x, t, x + w, b, shade(on ? 1 : 0.3f));
            print(c, TABS[k], x + w / 2, (t + b) / 2, 11, on ? bg : shade(0.8f), 1);
            hit(x, t, x + w, b, H_TAB, k, 0);
        }
    }

    private void transport(Canvas c, float l, float t, float r, float b) {
        float g = 6 * u, pw = (r - l) * 0.4f, nw = Math.min(b - t, 48 * u), cy = (t + b) / 2;
        boolean on = s.engine.isPlaying();
        box(c, l, t, l + pw, b, on ? shade(1) : shade(pressed(H_PLAY, 0) ? 0.4f : 0.16f));
        if (!on) frame(c, l, t, l + pw, b, shade(0.8f), 1.3f * u);
        fill.setColor(on ? bg : shade(1));
        float cx = l + pw / 2, q = Math.min(9 * u, (b - t) * 0.22f);
        if (on) c.drawRect(cx - q, cy - q, cx + q, cy + q, fill);
        else {
            path.rewind();
            path.moveTo(cx - q * 0.8f, cy - q * 1.1f);
            path.lineTo(cx + q * 1.2f, cy);
            path.lineTo(cx - q * 0.8f, cy + q * 1.1f);
            path.close();
            c.drawPath(path, fill);
        }
        hit(l, t, l + pw, b, H_PLAY, 0, 0);
        float x = l + pw + g;
        button(c, x, t, x + nw, b, "-", false, true, H_NUDGE, -1);
        button(c, r - nw, t, r, b, "+", false, true, H_NUDGE, 1);
        float mid = (x + nw + r - nw) / 2;
        String bpm = String.valueOf(s.project.bpm);
        if (b - t > 44 * u) {
            print(c, bpm, mid, cy - 6 * u, 22, shade(1), 1);
            print(c, "BPM", mid, cy + 14 * u, 11, shade(0.5f), 1);
        } else print(c, bpm, mid, cy, 22, shade(1), 1);
        hit(x + nw, t, r - nw, b, H_BPM, 0, 0);
    }

    private void panel(Canvas c, float l, float t, float r, float b) {
        switch (tab) {
            case TAB_STEPS: keys(c, l, t, r, b); break;
            case TAB_SOUND: sliders(c, l, t, r, b, 0, TRACK_PARAMS, s.project.track[track]); break;
            case TAB_FX: sliders(c, l, t, r, b, 1, MASTER_PARAMS, s.project.master); break;
            case TAB_LIVE: live(c, l, t, r, b); break;
            default: song(c, l, t, r, b);
        }
    }

    /** Effects to play by hand. They act while held, or stay on with LATCH. */
    private void live(Canvas c, float l, float t, float r, float b) {
        float g = 5 * u, bottom = Math.min(38 * u, (b - t) * 0.2f), w = (r - l - g * 3) / 4;
        float h = Math.min((b - t - bottom - g * 3) / 3, 100 * u);
        for (int i = 0; i < 12; i++) {
            float x = l + (i % 4) * (w + g), y = t + (i / 4) * (h + g), cx = x + w / 2, cy = y + h / 2;
            boolean on = (s.engine.live >> i & 1) != 0;
            box(c, x, y, x + w, y + h, shade(on ? 1 : i / 4 == 1 ? 0.13f : 0.2f));
            if (!on) frame(c, x, y, x + w, y + h, shade(0.4f), u);
            int ink = on ? bg : shade(1);
            if (LIVE[i][1].isEmpty()) print(c, LIVE[i][0], cx, cy, 11, ink, 1);
            else {
                print(c, LIVE[i][0], cx, cy - 7 * u, 11, i < 4 && !on ? shade(0.6f) : ink, 1);
                print(c, LIVE[i][1], cx, cy + 8 * u, 11, ink, 1);
            }
            hit(x, y, x + w, y + h, H_LIVE, i, 0);
        }
        float y = t + (h + g) * 3, w3 = (r - l - g * 2) / 3;
        button(c, l, y, l + w3, y + bottom, "TAP TEMPO", false, true, H_TEMPO_TAP, 0);
        button(c, l + w3 + g, y, r - w3 - g, y + bottom, "LATCH", latch, true, H_LATCH, 0);
        button(c, r - w3, y, r, y + bottom, "EVOLVE", evolving, true, H_EVOLVE, 0);
    }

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

    /** Sixteen big keys for the selected track, one beat per row. */
    private void keys(Canvas c, float l, float t, float r, float b) {
        Project.Pattern pt = pattern();
        float g = 5 * u, w = (r - l - g * 3) / 4, h = Math.min((b - t - g * 3) / 4, 78 * u);
        boolean beyond = page * 16 >= pt.length;
        for (int k = 0; k < 16; k++) {
            int i = page * 16 + k;
            float x = l + (k % 4) * (w + g), y = t + (k / 4) * (h + g), x2 = x + w, y2 = y + h;
            int v = beyond ? 0 : pt.vel[track][i];
            boolean head = playPattern == edit && playStep == i;
            int ink;
            if (v > 0) {
                box(c, x, y, x2, y2, head ? mix(accent, 0xFFFFFFFF, 0.6f) : shade(0.3f + 0.7f * v / 100f));
                ink = v > 25 || head ? bg : shade(1);
                // Level gauge on the right edge.
                float gx = x2 - 7 * u, g0 = y2 - 5 * u, tall = h - 10 * u;
                fill.setColor(mix(shade(0.3f + 0.7f * v / 100f), bg, 0.3f));
                c.drawRect(gx, g0 - tall, gx + 3 * u, g0, fill);
                fill.setColor(ink);
                c.drawRect(gx, g0 - tall * v / 100f, gx + 3 * u, g0, fill);
            } else {
                box(c, x, y, x2, y2, shade(k % 4 == 0 ? 0.15f : 0.08f));
                ink = shade(beyond ? 0.15f : k % 4 == 0 ? 0.6f : 0.38f);
            }
            if (wanted(track, i)) frame(c, x, y, x2, y2, mix(bg, 0xFFFFFFFF, blink()), 2.5f * u);
            if (head) frame(c, x, y, x2, y2, mix(accent, 0xFFFFFFFF, 0.6f), 2 * u);
            print(c, two(i + 1), x + 7 * u, y + 11 * u, 11, ink, 0);
            if (v > 0) {
                if (pt.roll[track][i] > 1) print(c, "x" + pt.roll[track][i], x2 - 11 * u, y + 11 * u, 11, ink, 2);
                int n = pt.note[track][i];
                if (n != 0) print(c, (n > 0 ? "+" : "") + n, x + 7 * u, y2 - 10 * u, 11, ink, 0);
                if (pt.chance[track][i] < 100) print(c, pt.chance[track][i] + "%", x2 - 11 * u, y2 - 10 * u, 11, ink, 2);
            }
            if (!beyond) hit(x, y, x2, y2, H_STEP, track, i);
        }
    }

    private void sliders(Canvas c, float l, float t, float r, float b, int group, String[] names, float[] v) {
        float w = (r - l) / 8;
        b = Math.min(b, t + 340 * u);
        for (int i = 0; i < 8; i++) {
            float x = l + i * w, cx = x + w / 2, y0 = t + 20 * u, y1 = b - 20 * u;
            boolean hot = pressed(H_SLIDER, group * 8 + i);
            print(c, value(group, i, v[i]), cx, t + 8 * u, 11, shade(hot ? 1 : 0.85f), 1);
            print(c, names[i], cx, b - 8 * u, 11, shade(hot ? 1 : 0.55f), 1);
            boolean centred = group == 0 ? i == Project.PITCH || i == Project.PAN || i == Project.FILTER
                    : i == Project.M_FILTER;
            float seg = 5 * u;
            int n = Math.max(8, (int) ((y1 - y0) / seg)) | 1;
            seg = (y1 - y0) / n;
            float hw = Math.min(w * 0.3f, 16 * u);
            int fillTo = Math.round(v[i] * (n - 1)), mid = n / 2;
            for (int k = 0; k < n; k++) {
                boolean on = centred ? k >= Math.min(mid, fillTo) && k <= Math.max(mid, fillTo)
                        : k <= fillTo && v[i] > 0.004f;
                float y = y1 - (k + 1) * seg;
                fill.setColor(on ? shade(k == fillTo ? 1 : hot ? 0.85f : 0.62f) : shade(0.13f));
                c.drawRect(cx - hw, y + 0.8f * u, cx + hw, y + seg - 0.8f * u, fill);
            }
            hit(x, t, x + w, b, H_SLIDER, group * 8 + i, 0);
        }
    }

    static String value(int group, int i, float v) {
        int pc = Math.round(v * 100);
        if (group == 0) {
            if (i == Project.PITCH) { int n = Engine.semitones(v); return n > 0 ? "+" + n : String.valueOf(n); }
            if (i == Project.DECAY && v > 0.98f) return "FULL";
            if (i == Project.PAN) return pc == 50 ? "C" : pc < 50 ? "L" + (50 - pc) * 2 : "R" + (pc - 50) * 2;
        }
        if (group == 0 ? i == Project.FILTER : i == Project.M_FILTER) {
            int m = Engine.filterMode(v);
            return m < 0 ? "OFF" : m == 0 ? "LP" + (50 - pc) * 2 : "HP" + (pc - 50) * 2;
        }
        if (group == 1 && i == Project.M_TIME) return TIMES[Math.min(4, (int) (v * 5))];
        return String.valueOf(pc);
    }

    private void song(Canvas c, float l, float t, float r, float b) {
        Project p = s.project;
        float g = 5 * u, rows = 5, h = Math.min((b - t - g * rows - 12 * u) / rows, 52 * u);
        float w8 = (r - l - g * 7) / 8, y = t;
        for (int i = 0; i < 8; i++) {
            float x = l + i * (w8 + g);
            button(c, x, y, x + w8, y + h, String.valueOf((char) ('A' + i)), i == edit, true, H_BANK, i);
            boolean on = i == edit;
            if (!p.patterns[i].isEmpty()) {
                fill.setColor(on ? bg : shade(0.8f));
                c.drawRect(x + w8 / 2 - 4 * u, y + h - 5 * u, x + w8 / 2 + 4 * u, y + h - 3.5f * u, fill);
            }
            if (i == playPattern) frame(c, x, y, x + w8, y + h, mix(accent, 0xFFFFFFFF, 0.6f), 2 * u);
        }
        y += h + g;
        float w3 = (r - l - g * 2) / 3;
        button(c, l, y, l + w3, y + h, "COPY", false, true, H_COPY, 0);
        button(c, l + w3 + g, y, l + w3 * 2 + g, y + h, "PASTE", false, clipboard != null, H_PASTE, 0);
        button(c, r - w3, y, r, y + h, "CLEAR", false, !pattern().isEmpty(), H_CLEAR, 0);
        y += h + g;
        int n;
        synchronized (p.chain) { n = p.chain.size(); }
        for (int i = 0; i < Project.MAX_CHAIN; i++) {
            float x = l + (i % 8) * (w8 + g), yy = y + (i / 8) * (h + g);
            int[] e = p.chainAt(i);
            if (e != null) {
                button(c, x, yy, x + w8, yy + h, (char) ('A' + e[0]) + (e[1] > 1 ? "x" + e[1] : ""),
                        i == playChain, true, H_CHAIN, i);
            } else if (i == n) {
                button(c, x, yy, x + w8, yy + h, "+" + (char) ('A' + edit), false, true, H_CHAIN_ADD, 0);
            } else frame(c, x, yy, x + w8, yy + h, shade(0.12f), u);
        }
        y += (h + g) * 2;
        print(c, "SONG: TAP = REPEATS, HOLD = REMOVE", l, y + 4 * u, 11, shade(0.5f), 0);
        y += 12 * u + g * 0.6f;
        float w2 = (r - l - g) / 2;
        button(c, l, y, l + w2, y + h, s.engine.songMode ? "PLAYS SONG" : "PLAYS PATTERN", s.engine.songMode,
                n > 0, H_MODE, 0);
        button(c, l + w2 + g, y, r, y + h, "EXPORT WAV", false, true, H_EXPORT, 0);
    }

    // ---- sheets ----

    private void sheet(Canvas c, float l, float t, float r, float b, boolean wide) {
        float w = Math.min(r - l, 400 * u), cx = (l + r) / 2;
        float want = (sheet == KITS ? 5 * 50 : sheet == PROJECTS ? 8 * 42 : sheet == STEP ? 5 * 44 + 40 : sheet == LESSON ? 330 : sheet == QUESTS ? 12 * 32 + 26
                : sheet == GENERATE ? 7 * 46 + 22 : sheet == HELP ? 3 * 48 + 10 * 19 + 12 : 5 * 46 + 26) + 58;
        float h = Math.min(b - t, want * u);
        l = cx - w / 2;
        r = cx + w / 2;
        float top = wide ? (t + b - h) / 2 : b - h;
        box(c, l, top, r, top + h, bg);
        frame(c, l, top, r, top + h, shade(0.8f), 1.3f * u);
        hit(l, top, r, top + h, H_BLOCK, 0, 0);
        float bar = top + 34 * u;
        box(c, l, top, r, bar, shade(1));
        String code = Kits.SOUNDS[s.project.kit][track];
        String title = sheet == KITS ? "KITS" : sheet == PROJECTS ? "BEATS" : sheet == STEP
                ? code + " STEP " + two(stepEdit + 1) : sheet == GENERATE ? "GENERATE " + code : sheet == HELP ? "HELP" : sheet == QUESTS ? "QUESTS - " + Quests.rank(s.questsDone())
                : sheet == LESSON ? "QUEST " + (quest + 1) + "/" + Quests.ALL.length + (questWon ? " COMPLETE" : "") : "EXPORT WAV";
        boolean sound = sheet == STEP || sheet == GENERATE;
        if (sound) Icons.draw(c, fill, s.project.kit, track, l + 24 * u, (top + bar) / 2, 34 * u, 26 * u, bg, mix(accent, bg, 0.4f));
        print(c, title, l + (sound ? 46 : 12) * u, (top + bar) / 2, 11, bg, 0);
        print(c, "CLOSE", r - 12 * u, (top + bar) / 2, 11, bg, 2);
        hit(r - 70 * u, top, r, bar, H_CLOSE, 0, 0);
        if (sheet != HELP && sheet != LESSON && sheet != QUESTS) {
            print(c, "?", r - 88 * u, (top + bar) / 2, 11, bg, 1);
            hit(r - 106 * u, top, r - 70 * u, bar, H_EXPLAIN, 0, 0);
        }
        float m = 12 * u;
        l += m; r -= m; t = bar + m; b = top + h - m;
        switch (sheet) {
            case KITS: kits(c, l, t, r, b); break;
            case PROJECTS: slots(c, l, t, r, b); break;
            case STEP: stepSheet(c, l, t, r, b); break;
            case GENERATE: generate(c, l, t, r, b); break;
            case HELP: help(c, l, t, r, b); break;
            case LESSON: lesson(c, l, t, r, b); break;
            case QUESTS: quests(c, l, t, r, b); break;
            default: export(c, l, t, r, b);
        }
    }

    private void kits(Canvas c, float l, float t, float r, float b) {
        float g = 6 * u, h = (b - t - g * 4) / 5, dw = 88 * u;
        for (int i = 0; i < Kits.COUNT; i++) {
            float y = t + i * (h + g), cy = y + h / 2;
            boolean on = i == s.project.kit;
            int col = Kits.COLORS[i];
            box(c, l, y, r - dw - g, y + h, on ? col : mix(bg, col, pressed(H_USE_KIT, i) ? 0.4f : 0.12f));
            print(c, Kits.NAMES[i], l + 12 * u, cy, 11, on ? bg : col, 0);
            hit(l, y, r - dw - g, y + h, H_USE_KIT, i, 0);
            box(c, r - dw, y, r, y + h, mix(bg, col, pressed(H_DEMO, i) ? 0.4f : 0.06f));
            frame(c, r - dw, y, r, y + h, mix(bg, col, 0.5f), u);
            print(c, "DEMO BEAT", r - dw / 2, cy, 11, col, 1);
            hit(r - dw, y, r, y + h, H_DEMO, i, 0);
        }
    }

    private void slots(Canvas c, float l, float t, float r, float b) {
        float g = 5 * u, h = (b - t - g * 7) / 8, dw = 66 * u;
        for (int i = 0; i < Session.SLOTS; i++) {
            float y = t + i * (h + g), cy = y + h / 2;
            boolean on = i == s.slot;
            Project p = on ? s.project : slotInfo[i];
            int col = p == null ? shade(0.5f) : Kits.COLORS[p.kit];
            float right = p == null ? r : r - dw - g;
            box(c, l, y, right, y + h, on ? col : mix(bg, col, pressed(H_SLOT, i) ? 0.4f : p == null ? 0.05f : 0.12f));
            int ink = on ? bg : col;
            print(c, String.valueOf(i + 1), l + 12 * u, cy, 11, ink, 0);
            print(c, p == null ? "NEW BEAT" : Kits.NAMES[p.kit], l + 32 * u, cy, 11, ink, 0);
            if (p != null) print(c, p.bpm + " BPM", right - 10 * u, cy, 11, ink, 2);
            hit(l, y, right, y + h, H_SLOT, i, 0);
            if (p != null) button(c, r - dw, y, r, y + h, confirmDelete == i ? "SURE?" : "ERASE",
                    confirmDelete == i, true, H_DELETE, i);
        }
    }

    private void bar(Canvas c, float l, float t, float r, float b, String name, String val, float v, int cells, int index) {
        float cy = (t + b) / 2, x0 = l + 62 * u, x1 = r - 48 * u, w = (x1 - x0) / cells;
        print(c, name, l, cy, 11, shade(0.6f), 0);
        print(c, val, r, cy, 11, shade(1), 2);
        for (int i = 0; i < cells; i++) {
            boolean on = (i + 0.5f) / cells <= v;
            if (index == 2) { // notes count from the middle
                int now = Math.round(v * cells) - 1, mid = cells / 2;
                on = i >= Math.min(now, mid) && i <= Math.max(now, mid);
            }
            if (index == 7) on = i >= Math.min(cells / 2, Math.round(v * cells) - 1) && i <= Math.max(cells / 2, Math.round(v * cells) - 1);
            if (index == 6) on = Math.round(v * cells) - 1 == i;
            boolean off = index == 2 && Generator.tonal(s.project.kit, track) && !Generator.fits(i - 12, s.project.scale);
            fill.setColor(shade(on ? 0.85f : off ? 0.05f : 0.14f));
            c.drawRect(x0 + i * w + 0.8f * u, t + 9 * u, x0 + (i + 1) * w - 0.8f * u, b - 9 * u, fill);
        }
        hit(x0, t, x1, b, H_STEP_VALUE, index, cells);
    }

    private void stepSheet(Canvas c, float l, float t, float r, float b) {
        Project.Pattern pt = pattern();
        int i = stepEdit, v = pt.vel[track][i], ch = pt.chance[track][i], ro = Math.max(1, pt.roll[track][i]);
        int no = pt.note[track][i], ti = pt.time[track][i];
        float h = (b - t) / 6;
        bar(c, l, t, r, t + h, "LEVEL", String.valueOf(v), v / 100f, 20, 0);
        bar(c, l, t + h, r, t + h * 2, "ROLL", "x" + ro, ro / 4f, 4, 1);
        bar(c, l, t + h * 2, r, t + h * 3, "NOTE", no > 0 ? "+" + no : String.valueOf(no), (no + 13) / 25f, 25, 2);
        bar(c, l, t + h * 3, r, t + h * 4, "CHANCE", ch + "%", ch / 100f, 10, 3);
        bar(c, l, t + h * 4, r, t + h * 5, "TIMING", ti == 0 ? "ON" : (ti > 0 ? "+" : "") + ti + "%", (ti + 44) / 84f, 21, 7);
        float g = 6 * u, half = (l + r) / 2;
        button(c, l, t + h * 5 + g, half - g / 2, b, "REMOVE STEP", false, true, H_STEP_OFF, 0);
        button(c, half + g / 2, t + h * 5 + g, r, b, "DONE", true, true, H_CLOSE, 1);
    }

    private void generate(Canvas c, float l, float t, float r, float b) {
        float g = 5 * u, h = (b - t - g * 4) / 7, half = (l + r) / 2, w3 = (r - l - g * 2) / 3;
        bar(c, l, t, r, t + h, "HITS", String.valueOf(euclidHits), euclidHits / 16f, 16, 4);
        bar(c, l, t + h, r, t + h * 2, "SHIFT", String.valueOf(euclidShift), (euclidShift + 1) / 16f, 16, 5);
        float y = t + h * 2;
        button(c, l, y, l + w3, y + h, "< NUDGE", false, true, H_SHIFT, -1);
        button(c, l + w3 + g, y, r - w3 - g, y + h, "HUMANISE", false, true, H_HUMANISE, 0);
        button(c, r - w3, y, r, y + h, "NUDGE >", false, true, H_SHIFT, 1);
        y += h + g;
        button(c, l, y, half - g / 2, y + h, "VARY TRACK", false, true, H_VARY, 0);
        button(c, half + g / 2, y, r, y + h, "CLEAR TRACK", false, true, H_CLEAR_TRACK, 0);
        y += h + g;
        bar(c, l, y, r, y + h, "SCALE", Generator.SCALE_NAMES[s.project.scale], (s.project.scale + 1) / 6f, 6, 6);
        y += h;
        button(c, l, y, half - g / 2, y + h, "NEW BEAT", true, true, H_NEW_BEAT, 0);
        button(c, half + g / 2, y, r, y + h, "NEW TUNE", true, true, H_NEW_TUNE, 0);
        y += h + g;
        button(c, l, y, r, Math.min(b, y + h), s.engine.isPlaying() ? "STOP" : "LISTEN", false, true, H_PLAY, 1);
    }

    private void export(Canvas c, float l, float t, float r, float b) {
        float g = 6 * u, note = 20 * u, h = (b - t - note - g * 4) / 5;
        if (s.exportProgress >= 0) {
            float cy = t + h;
            box(c, l, cy, r, cy + h, shade(0.12f));
            box(c, l, cy, l + Math.max(6 * u, (r - l) * s.exportProgress), cy + h, shade(0.9f));
            print(c, "RENDERING " + Math.round(s.exportProgress * 100) + "%", l, cy - 14 * u, 11, shade(1), 0);
            button(c, l, b - h, r, b, "CANCEL", false, true, H_CANCEL, 0);
            return;
        }
        String name = "PATTERN " + (char) ('A' + edit);
        String msg = s.exportMessage != null ? s.exportMessage : "48 KHZ STEREO, SAVED TO YOUR MUSIC FOLDER";
        print(c, msg, l, t + 7 * u, 11, shade(s.exportMessage != null ? 1 : 0.6f), 0);
        t += note;
        float half = (l + r) / 2;
        for (int i = 0; i < 4; i++) {
            float x = i % 2 == 0 ? l : half + g / 2, y = t + (i / 2) * (h + g);
            button(c, x, y, i % 2 == 0 ? half - g / 2 : r, y + h, name + " x" + (1 << i), false, true, H_RENDER, 1 << i);
        }
        t += (h + g) * 2;
        int secs = Math.round(s.project.songSteps() * 15f / s.project.bpm);
        button(c, l, t, r, t + h, secs == 0 ? "WHOLE SONG" : "WHOLE SONG  " + secs / 60 + ":" + two(secs % 60),
                false, secs > 0, H_RENDER, 0);
        t += h + g;
        String of = s.engine.songMode && secs > 0 ? " OF SONG" : " OF " + (char) ('A' + edit);
        button(c, l, t, half - g / 2, t + h, "STEMS" + of, false, true, H_RENDER, Session.STEMS);
        button(c, half + g / 2, t, r, t + h, "MIDI" + of, false, true, H_RENDER, Session.MIDI);
        t += h + g;
        boolean any = !s.exported.isEmpty();
        button(c, l, t, r, t + h, "SHARE LAST EXPORT", any, any, H_SHARE, 0);
    }

    private void help(Canvas c, float l, float t, float r, float b) {
        float g = 6 * u, h = Math.min(42 * u, (b - t) * 0.14f);
        int done = s.questsDone();
        button(c, l, t, r, t + h, done == 0 ? "QUESTS: LEARN MUSIC FROM ZERO" : "QUESTS: " + done + " OF "
                + Quests.ALL.length + " DONE", true, true, H_QUESTS, 0);
        t += h + g;
        button(c, l, t, r, t + h, "TOUR: SEE WHAT EVERYTHING IS", false, true, H_TOUR, 0);
        t += h + g;
        button(c, l, t, r, t + h, "EXPLAIN: TAP ANYTHING TO LEARN IT", false, true, H_EXPLAIN, 0);
        t += h + g * 1.5f;
        float row = (b - t) / Help.GESTURES.length;
        for (int i = 0; i < Help.GESTURES.length; i++) {
            float y = t + (i + 0.5f) * row;
            print(c, Help.GESTURES[i][0], l, y, 11, shade(1), 0);
            print(c, Help.GESTURES[i][1], r, y, 11, shade(0.65f), 2);
        }
    }

    private void quests(Canvas c, float l, float t, float r, float b) {
        int n = Quests.ALL.length, done = s.questsDone();
        float note = 24 * u, g = 4 * u, h = (b - t - note - g * (n - 1)) / n;
        tick(c, l + 12 * u, t + 17 * u, 24 * u);
        print(c, done == n ? "YOU KNOW IT ALL. PLAY!" : "ONE SMALL STEP AT A TIME.", l + 32 * u, t + 6 * u, 11, shade(0.9f), 0);
        t += note;
        for (int i = 0; i < n; i++) {
            float y = t + i * (h + g);
            boolean next = i == done;
            box(c, l, y, r, y + h, shade(pressed(H_QUEST, i) ? 0.5f : next ? 1 : i < done ? 0.24f : 0.08f));
            int ink = next ? bg : shade(i < done ? 0.95f : 0.55f);
            print(c, two(i + 1) + "  " + Quests.ALL[i].title, l + 10 * u, y + h / 2, 11, ink, 0);
            print(c, i < done ? "DONE" : next ? "START" : "", r - 10 * u, y + h / 2, 11, ink, 2);
            hit(l, y, r, y + h, H_QUEST, i, 0);
        }
    }

    /** Tick explains a quest before it starts, and what was learned after it is won. */
    private void lesson(Canvas c, float l, float t, float r, float b) {
        Quests.Quest q = Quests.ALL[quest];
        float bh = 42 * u, size = Math.min(76 * u, (b - t) * 0.26f), g = 6 * u;
        float bounce = (float) Math.abs(Math.sin(System.nanoTime() / (questWon ? 1.4e8 : 4e8)));
        float cx = l + size / 2;
        Sprites.tick(c, fill, cx, t + size - bounce * (questWon ? 10 : 3) * u, size, 0, 0, bounce < 0.03f, accent, shade(0.6f),
                0xFF050506, 0xFFFFFFFF);
        print(c, q.title, l + size + 14 * u, t + size * 0.36f, 22, shade(1), 0);
        print(c, questWon ? "RANK: " + Quests.rank(s.questsDone()) : "TICK SAYS", l + size + 14 * u, t + size * 0.36f + 24 * u, 11, shade(0.6f), 0);
        List<String> lines = wrap(questWon ? q.done : q.lesson, r - l);
        float y = t + size + 16 * u, lh = Math.min(17 * u, (b - bh - g - y) / Math.max(1, lines.size()));
        for (int i = 0; i < lines.size(); i++) print(c, lines.get(i), l, y + (i + 0.5f) * lh, 11, shade(0.95f), 0);
        boolean last = quest == Quests.ALL.length - 1;
        if (questWon) {
            float half = (l + r) / 2;
            button(c, l, b - bh, half - g / 2, b, "LEAVE", false, true, H_QUEST_EXIT, 0);
            button(c, half + g / 2, b - bh, r, b, last ? "FINISH" : "NEXT QUEST", true, true, H_LESSON_GO, 1);
        } else button(c, l, b - bh, r, b, "LET ME TRY", true, true, H_LESSON_GO, 0);
    }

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
                    String[] what = Help.explain(h.kind, h.a, s.project.kit, track);
                    if (h.kind == H_TAB) tab = h.a;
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
                for (Finger f : fingers) { f.down = false; removeCallbacks(f); }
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
                int g = h.a / 8, i = h.a % 8;
                int key = h.a + (g == 0 ? track * 100 : 0);
                if (key == lastTapHit && time - lastTapTime < 300) {
                    if (g == 0) p.track[track][i] = Kits.trackDefault(p.kit, track, i);
                    else p.master[i] = Kits.masterDefault(p.kit, i);
                    f.mode = G_DONE;
                }
                lastTapHit = key;
                lastTapTime = time;
                f.start = g == 0 ? p.track[track][i] : p.master[i];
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
                        else if (!f.wasOn && !on) { pt.clearStep(o.a, o.v); pt.vel[o.a][o.v] = 80; }
                    }
                }
                s.touched();
                break;
            }
            case H_SLIDER: {
                if (f.mode == G_DONE) return;
                float v = Math.max(0, Math.min(1, f.start - dy / Math.max(120 * u, h.b - h.t - 40 * u)));
                if (h.a / 8 == 0) p.track[track][h.a % 8] = v; else p.master[h.a % 8] = v;
                s.touched();
                break;
            }
            case H_BPM:
                p.bpm = Math.max(Project.MIN_BPM, Math.min(Project.MAX_BPM, Math.round(f.start - dy / (4 * u) + dx / (4 * u))));
                s.touched();
                break;
            case H_STEP_VALUE: setBar(f, x); break;
            default:
        }
    }

    private void setBar(Finger f, float x) {
        Hit h = f.hit;
        int cell = Math.max(0, Math.min(h.v - 1, (int) ((x - h.l) / (h.r - h.l) * h.v)));
        Project.Pattern pt = pattern();
        int i = stepEdit;
        switch (h.a) {
            case 0: pt.vel[track][i] = (byte) ((cell + 1) * 5); break;
            case 1: pt.roll[track][i] = (byte) (cell + 1); break;
            case 2: {
                int n = Generator.tonal(s.project.kit, track) ? Generator.snap(cell - 12, s.project.scale) : cell - 12;
                if (pt.note[track][i] != n) {
                    pt.note[track][i] = (byte) n;
                    if (!s.engine.isPlaying()) host.tap(track, pt.vel[track][i], n);
                }
                break;
            }
            case 6: s.project.scale = cell; break;
            case 7: pt.time[track][i] = (byte) ((cell - 10) * 4); break;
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
                && h.kind != H_GEN && h.kind != H_KITS && h.kind != H_SLIDER && !(tour == 3 && f.mode == G_TAP)) {
            final int now = tour; // did what the tour asked, so move on after a moment to see the result
            postDelayed(new Runnable() { public void run() { if (tour == now) { showStop(now + 1); invalidate(); } } }, 900);
        }
        if (h.kind == H_STEP) {
            if (f.mode == G_TAP && f.wasOn) pt.clearStep(h.a, h.v);
            s.touched();
            return;
        }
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
            case H_DEMO: s.loadDemo(h.a); page = 0; showPattern(0); closeSheet(); break;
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
