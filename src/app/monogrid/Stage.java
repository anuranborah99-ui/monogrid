package app.monogrid;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.os.SystemClock;

/** Full-screen pictures of the music that plays. Everything drawn comes from the notes and the sound itself. */
final class Stage extends Screen {
    static final String[] NAMES = {"Clock", "Ripple", "Spectrum", "Orbit", "Highway"};
    static final int ALL = 1, CHIP = 2, CLOSE = 3, PLAY = 4, ROW = 5;
    private static final int P = Params.PADS, BINS = 512, BARS = 40;

    int style;
    /** Drum shown on its own on the clock, or -1. */
    int focus = -1;
    private long shownAt, lastFrame;
    private boolean controls;
    private float show;

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG), dots = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final int[][] grid = new int[P][16];
    private final float[] flash = new float[P], before = new float[P];
    private Look k;
    private Canvas c;

    // Ripple: which ring each dot belongs to, worked out once per size.
    private static final int RINGS = 72, SHADES = 7;
    private float[] dotX = new float[0], dotY = new float[0];
    private int[] dotRing = new int[0];
    private final float[] ring = new float[RINGS];
    private float[][] batch = new float[SHADES][0];
    private final int[] batchN = new int[SHADES];
    private float rippleW, rippleH, cell, loudest = 0.12f;
    private int dotCount;

    private final float[] re = new float[BINS], im = new float[BINS], bar = new float[BARS], top = new float[BARS];
    private static final float[] SIN = new float[BINS], WIN = new float[BINS];
    static { for (int i = 0; i < BINS; i++) { SIN[i] = (float) Math.sin(2 * Math.PI * i / BINS); WIN[i] = 0.5f - 0.5f * (float) Math.cos(2 * Math.PI * i / BINS); } }

    Stage() {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
        dots.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override void shown() {
        style = Project.range(v.s.prefs.getInt("stage", 0), 0, NAMES.length - 1);
        wake();
    }

    private void wake() { controls = true; shownAt = SystemClock.uptimeMillis(); v.invalidate(); }

    void pick(int s) {
        style = Theory.mod(s, NAMES.length);
        v.s.prefs.edit().putInt("stage", style).apply();
        v.invalidate();
    }

    @Override void draw(Ui u, float l, float t, float r, float b) {
        k = u.k;
        c = u.c;
        float dt = Math.min(0.05f, (u.now - lastFrame) / 1000f);
        lastFrame = u.now;
        if (controls && u.now - shownAt > 5000 && v.playing()) controls = false;
        show += ((controls ? 1 : 0) - show) * Math.min(1, dt * 12);
        if (Math.abs(show - (controls ? 1 : 0)) < 0.02f) show = controls ? 1 : 0;
        u.dragArea(ALL, 0, 0, l, t, r, b);
        boolean wide = r - l > b - t;
        float pad = 20, foot = b - 64, head = t + (wide ? 12 : 60);
        switch (style) {
            case 0: clock(u, l + pad, head, r - pad, foot, wide, dt); break;
            case 1: ripple(l, t, r, b); break;
            case 2: spectrum(l + pad, head + 10, r - pad, foot - 10, dt); break;
            case 3: orbit(l + pad, head, r - pad, foot, dt); break;
            default: highway(u, l + pad, t + 12, r - pad, foot);
        }
        if (show > 0.01f) controls(u, l, t, r, b);
        if (show > 0 && show < 1 || controls && v.playing()) v.postInvalidateOnAnimation();
    }

    private void controls(Ui u, float l, float t, float r, float b) {
        float y = b - 48 + (1 - show) * 70, w = 48, x;
        for (String s : NAMES) w += u.chipWidth(s, null) + 6;
        // The bar covers a little of the picture, so it needs its own ground.
        float full = Math.min(r - l - 16, w + 16), a = (l + r - full) / 2;
        u.round(a, y - 8, a + full, y + 40, 16, k.container);
        if (!controls) return;
        u.icon(v.playing() ? "stop" : "play", a + 28, y + 16, 22, k.on);
        u.hit(PLAY, 0, 0, a, y - 8, a + 50, y + 40);
        Ui.Scroll s = u.scroll("stage", a + 50, y - 6, a + full - 6, y + 38, w - 54, 44, -1);
        x = a + 50 - s.x;
        for (int i = 0; i < NAMES.length; i++) x = u.chip(CHIP, i, x, y, NAMES[i], null, i == style) - 2;
        u.endScroll();
        u.round(r - 52, t + 8, r - 12, t + 48, 20, k.container);
        u.icon("close", r - 32, t + 28, 22, k.on);
        u.hit(CLOSE, 0, 0, r - 56, t + 4, r - 8, t + 52);
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        switch (id) {
            case ALL: if (controls) controls = false; else wake(); break;
            case CHIP: pick(a); wake(); break;
            case CLOSE: v.closeSheet(); break;
            case PLAY: v.setPlaying(!v.playing()); wake(); break;
            case ROW: focus = focus == a ? -1 : a; break;
            default:
        }
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { if (id != ALL) tap(id, a, b, x, y); }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (phase == UP && id == ALL && Math.abs(dx) > 60 && Math.abs(dx) > Math.abs(dy) * 1.5f) pick(style + (dx < 0 ? 1 : -1));
    }

    // ---- what plays ----

    private int drumTrack() {
        Project.Track[] t = v.project().tracks;
        if (v.track().drums()) return v.track;
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < t.length; i++) if (t[i].drums() && (pass == 1 || clip(i) != null)) return i;
        return -1;
    }

    /** Clip a track plays, or the one in the selected scene while nothing plays. */
    private Project.Clip clip(int t) {
        int sc = v.playing() ? v.s.engine.sceneOf(t) : v.scene;
        return sc < 0 ? null : v.project().tracks[t].clips[sc];
    }

    private double at(int t) { return v.playing() ? v.s.engine.clipTick(t, v.tick()) : -1; }

    private static int lift(int color, float f) { return Look.mix(color, 0xFFFFFFFF, f); }

    private int glow(int color, float f) { return k.dark ? lift(color, f) : Look.mix(color, k.on, f * 0.5f); }

    // ---- clock ----

    /** One bar as a clock. Each drum joins its hits into a shape, so the groove can be seen; the same steps lie beside it as a grid. */
    private void clock(Ui u, float l, float t, float r, float b, boolean wide, float dt) {
        int track = drumTrack();
        if (track < 0) { u.text("This song has no drums", (l + r) / 2, (t + b) / 2, Ui.BODY, k.faint, Ui.CENTRE); return; }
        Project.Track d = v.project().tracks[track];
        Project.Clip clip = clip(track);
        double tick = at(track);
        int bars = clip == null ? 1 : Math.max(1, (clip.steps + 15) / 16), page = tick < 0 ? 0 : (int) (tick / Project.BAR);
        float pos = tick < 0 ? -1 : (float) (tick / Project.TICKS) - page * 16;
        int used = 0;
        for (int i = 0; i < P; i++) for (int s = 0; s < 16; s++) grid[i][s] = 0;
        if (clip != null) for (Project.Note n : clip.notes) {
            int s = n.at / Project.TICKS - page * 16;
            if (n.key < P && s >= 0 && s < 16 && n.at < clip.steps * Project.TICKS) { grid[n.key][s] = Math.max(grid[n.key][s], n.vel); used |= 1 << n.key; }
        }
        if (focus >= 0 && (used >> focus & 1) == 0) focus = -1;
        float[] peak = v.s.engine.padPeaks(track);
        for (int i = 0; i < P; i++) {
            if (peak[i] > before[i] + 0.03f) flash[i] = 1;
            before[i] = peak[i];
            flash[i] = Math.max(0, flash[i] - dt * 3.2f);
        }
        float w = r - l, h = b - t, gridW = wide ? Math.min(w * 0.42f, 420) : Math.min(w, 520), room = wide ? h : h * 0.68f;
        float rowH = Math.min(26, (wide ? h : h * 0.30f) / P), gl = wide ? r - gridW : (l + r - gridW) / 2, gt = wide ? (t + b - rowH * P) / 2 : b - rowH * P;
        float cx = wide ? l + (w - gridW) / 2 : (l + r) / 2, cy = t + room / 2, rad = Math.min(wide ? (w - gridW) / 2 - 12 : w / 2, room / 2) - 20;

        line.setStrokeWidth(1);
        line.setColor(k.line);
        c.drawCircle(cx, cy, rad, line);
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 8;
            float sx = (float) Math.sin(a), sy = -(float) Math.cos(a);
            boolean beat = i % 4 == 0, now = pos >= 0 && (int) pos == i;
            fill.setColor(beat ? k.soft : k.line);
            c.drawCircle(cx + sx * rad, cy + sy * rad, beat ? 2 : 1.5f, fill);
            u.text(STEP[i], cx + sx * (rad + 14), cy + sy * (rad + 14), beat ? Ui.SMALL : Ui.TINY, now ? k.on : beat ? k.soft : k.faint, Ui.CENTRE);
        }
        for (int pass = 0; pass < 2; pass++) for (int i = P - 1; i >= 0; i--) { // quiet shapes first, so a chosen one lies on top
            boolean dim = focus >= 0 && focus != i;
            if (dim == (pass == 0)) shape(grid[i], cx, cy, rad, k.track(i), dim ? 0.14f : 0.7f + 0.3f * flash[i], dim ? 0 : flash[i]);
        }
        for (int s = 0; s < 16; s++) { // hits, nested where drums share a step
            double a = Math.PI * s / 8;
            float x = cx + (float) Math.sin(a) * rad, y = cy - (float) Math.cos(a) * rad, since = pos < 0 ? 16 : ((pos - s) % 16 + 16) % 16, near = Math.max(0, 1 - since / 1.8f);
            int n = 0;
            for (int i = 0; i < P; i++) if (grid[i][s] > 0 && (focus < 0 || focus == i)) n++;
            for (int i = 0; i < P; i++) {
                if (grid[i][s] == 0 || focus >= 0 && focus != i) continue;
                float size = (2.4f + 1.9f * Math.min(n--, 4)) * (1 + 0.4f * near);
                int ink = k.track(i);
                if (near > 0) { fill.setColor(Look.fade(ink, 0.22f * near)); c.drawCircle(x, y, size * 2.2f, fill); }
                fill.setColor(glow(ink, near * 0.6f));
                c.drawCircle(x, y, size, fill);
            }
        }
        if (pos >= 0) {
            double a = Math.PI * pos / 8;
            line.setColor(k.on);
            line.setStrokeWidth(1.5f);
            c.drawLine(cx, cy, cx + (float) Math.sin(a) * rad * 0.94f, cy - (float) Math.cos(a) * rad * 0.94f, line);
        }
        fill.setColor(k.on);
        c.drawCircle(cx, cy, 2.5f, fill);

        float head = 28, cw = (gridW - head) / 16;
        for (int i = 0; i < P; i++) {
            float y = gt + i * rowH;
            boolean dim = (used >> i & 1) == 0 || focus >= 0 && focus != i;
            int ink = dim ? Look.mix(k.surface, k.track(i), 0.35f) : k.track(i);
            u.icon(Drums.PICTURES[Project.range((int) d.p[Params.pad(i, Params.P_SOUND)], 0, Drums.PICTURES.length - 1)], gl + 10, y + rowH / 2, Math.min(18, rowH - 3), ink);
            for (int s = 0; s < 16; s++) {
                float x = gl + head + s * cw;
                boolean hit = grid[i][s] > 0, now = pos >= 0 && (int) pos == s;
                u.round(x + 1, y + 1.5f, x + cw - 1, y + rowH - 1.5f, 3, hit ? now && !dim ? glow(ink, 0.6f) : ink : now ? k.line : s % 4 == 0 ? k.highest : k.container);
            }
            u.hit(ROW, i, 0, gl, y, gl + gridW, y + rowH);
        }
        if (bars > 1) for (int i = 0; i < bars && i < 8; i++) { // which bar of the clip this is
            fill.setColor(i == page ? k.on : k.line);
            c.drawCircle(cx + (i - (Math.min(bars, 8) - 1) / 2f) * 10, cy + rad * 0.2f + 8, 2.2f, fill);
        }
    }

    private static final String[] STEP = {"1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12", "13", "14", "15", "16"};

    /** Two hits make a line, three or more a shape with a soft inside. */
    private void shape(int[] hits, float cx, float cy, float rad, int ink, float power, float light) {
        path.rewind();
        int n = 0;
        for (int i = 0; i < 16; i++) {
            if (hits[i] == 0) continue;
            double a = Math.PI * i / 8;
            float x = cx + (float) Math.sin(a) * rad, y = cy - (float) Math.cos(a) * rad;
            if (n++ == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        if (n < 2) return;
        if (n > 2) {
            path.close();
            fill.setColor(Look.fade(ink, (0.05f + 0.12f * light) * power));
            c.drawPath(path, fill);
        }
        if (light > 0.05f) {
            line.setStrokeWidth(7);
            line.setColor(Look.fade(ink, 0.22f * light));
            c.drawPath(path, line);
        }
        line.setStrokeWidth(1.8f + light);
        line.setColor(Look.fade(glow(ink, light * 0.4f), power));
        c.drawPath(path, line);
    }

    // ---- ripple ----

    /** A field of dots. The sound starts in the middle and runs outwards, so rings show the last half second. */
    private void ripple(float l, float t, float r, float b) {
        float w = r - l, h = b - t;
        if (w != rippleW || h != rippleH) {
            rippleW = w;
            rippleH = h;
            cell = Math.max(11, (float) Math.sqrt(w * h / 2600));
            int cols = (int) (w / cell), rows = (int) (h / cell);
            dotCount = cols * rows;
            dotX = new float[dotCount];
            dotY = new float[dotCount];
            dotRing = new int[dotCount];
            batch = new float[SHADES][dotCount * 2];
            float far = (float) Math.sqrt(w * w + h * h) / 2;
            for (int y = 0, i = 0; y < rows; y++) for (int x = 0; x < cols; x++, i++) {
                float px = (x + 0.5f - cols / 2f) * cell, py = (y + 0.5f - rows / 2f) * cell;
                dotX[i] = px;
                dotY[i] = py;
                dotRing[i] = Math.min(RINGS - 1, (int) (Math.sqrt(px * px + py * py) / far * RINGS));
            }
        }
        float[] wave = v.s.engine.scope;
        int pos = v.s.engine.scopePos, each = 20;
        boolean on = v.playing() || v.s.engine.outL > 0.002f;
        float most = 0;
        for (int i = 0; i < RINGS; i++) {
            float x = 0;
            for (int n = 0; n < each; n++) x = Math.max(x, Math.abs(wave[pos - 1 - i * each - n & 2047]));
            ring[i] = on ? x : 0;
            most = Math.max(most, ring[i]);
        }
        loudest = Math.max(0.12f, Math.max(most, loudest * 0.995f)); // quiet songs move the field as well
        for (int i = 0; i < RINGS; i++) ring[i] = (float) Math.pow(ring[i] / loudest, 0.8) * (1 - 0.45f * i / RINGS);
        for (int i = 0; i < SHADES; i++) batchN[i] = 0;
        float cx = (l + r) / 2, cy = (t + b) / 2;
        for (int i = 0; i < dotCount; i++) {
            int s = Math.min(SHADES - 1, (int) (ring[dotRing[i]] * SHADES)), n = batchN[s];
            batch[s][n] = cx + dotX[i];
            batch[s][n + 1] = cy + dotY[i];
            batchN[s] = n + 2;
        }
        for (int s = 0; s < SHADES; s++) {
            float f = s / (SHADES - 1f);
            dots.setStrokeWidth(cell * (0.16f + 0.62f * f));
            dots.setColor(Look.mix(k.highest, k.primary, f));
            c.drawPoints(batch[s], 0, batchN[s], dots);
        }
    }

    // ---- spectrum ----

    private void spectrum(float l, float t, float r, float b, float dt) {
        float[] wave = v.s.engine.scope;
        int pos = v.s.engine.scopePos;
        for (int i = 0; i < BINS; i++) { re[i] = wave[pos - BINS + i & 2047] * WIN[i]; im[i] = 0; }
        fft();
        boolean on = v.playing() || v.s.engine.outL > 0.002f;
        float gap = 3, w = (r - l + gap) / BARS, edge = 6; // 35 Hz, by bins of 6 Hz
        double grow = Math.pow(BINS / 2.0 / edge, 1.0 / BARS), from = edge;
        for (int i = 0; i < BARS; i++, from *= grow) {
            int a = (int) from, z = Math.max(a + 1, (int) (from * grow));
            float x = 0;
            for (int n = a; n < z && n < BINS / 2; n++) x = Math.max(x, re[n] * re[n] + im[n] * im[n]);
            float db = x < 1e-9f ? -90 : (float) (10 * Math.log10(x)) - 36, want = on ? Math.max(0, Math.min(1, (db + 48) / 48 + 0.12f * i / BARS)) : 0;
            bar[i] = want > bar[i] ? bar[i] + (want - bar[i]) * 0.6f : Math.max(want, bar[i] - dt * 1.4f);
            top[i] = Math.max(bar[i], top[i] - dt * 0.28f);
            float q = l + i * w, h = (b - t) * bar[i];
            fill.setColor(k.container);
            c.drawRoundRect(q, t, q + w - gap, b, 3, 3, fill);
            fill.setColor(Look.mix(Look.mix(k.surface, k.primary, 0.45f), k.primary, bar[i]));
            if (h > 2) c.drawRoundRect(q, b - h, q + w - gap, b, 3, 3, fill);
            float y = b - (b - t) * top[i];
            fill.setColor(k.on);
            if (top[i] > 0.02f) c.drawRoundRect(q, y - 1.5f, q + w - gap, y + 0.5f, 1, 1, fill);
        }
    }

    private void fft() {
        for (int i = 1, j = 0; i < BINS; i++) {
            int bit = BINS >> 1;
            for (; (j & bit) != 0; bit >>= 1) j ^= bit;
            j ^= bit;
            if (i < j) { float x = re[i]; re[i] = re[j]; re[j] = x; }
        }
        for (int size = 2; size <= BINS; size <<= 1) {
            int half = size / 2, step = BINS / size;
            for (int i = 0; i < BINS; i += size) for (int n = 0; n < half; n++) {
                float co = SIN[(n * step + BINS / 4) % BINS], si = -SIN[n * step];
                int p = i + n, q = p + half;
                float a = re[q] * co - im[q] * si, d = re[q] * si + im[q] * co;
                re[q] = re[p] - a; im[q] = im[p] - d; re[p] += a; im[p] += d;
            }
        }
    }

    // ---- orbit ----

    /** Every track is a ring as long as its own clip. Notes sit where they fall, higher ones further out, and swell as they sound. */
    private void orbit(float l, float t, float r, float b, float dt) {
        Project p = v.project();
        int n = 0;
        for (int i = 0; i < p.tracks.length; i++) if (clip(i) != null) n++;
        float cx = (l + r) / 2, cy = (t + b) / 2, max = Math.min(r - l, b - t) / 2 - 6, inner = max * 0.16f, gap = (max - inner) / Math.max(1, n);
        int row = 0;
        for (int i = 0; i < p.tracks.length; i++) {
            Project.Clip q = clip(i);
            if (q == null) continue;
            float rad = max - gap * (row++ + 0.5f), len = q.steps * Project.TICKS;
            int ink = p.audible(i) ? k.track(i) : k.faint;
            double tick = at(i);
            line.setStrokeWidth(1);
            line.setColor(Look.mix(k.surface, ink, 0.28f));
            c.drawCircle(cx, cy, rad, line);
            int low = 127, high = 0;
            for (Project.Note m : q.notes) { low = Math.min(low, m.key); high = Math.max(high, m.key); }
            for (Project.Note m : q.notes) {
                if (m.at >= len) break;
                double a = 2 * Math.PI * m.at / len;
                float out = rad + (high > low ? ((m.key - low) / (float) (high - low) - 0.5f) * gap * 0.62f : 0);
                float x = cx + (float) Math.sin(a) * out, y = cy - (float) Math.cos(a) * out;
                double since = tick < 0 ? 1e9 : ((tick - m.at) % len + len) % len;
                float pop = since < 60 ? 1 - (float) since / 60 : 0, size = Math.min(gap * 0.2f, 1.6f + 2.2f * m.vel / 100f);
                boolean sounds = since < m.len;
                if (pop > 0) { fill.setColor(Look.fade(ink, 0.3f * pop)); c.drawCircle(x, y, size + 9 * pop, fill); }
                fill.setColor(sounds || pop > 0 ? glow(ink, 0.55f) : Look.mix(k.surface, ink, 0.8f));
                c.drawCircle(x, y, size * (1 + 0.5f * pop), fill);
            }
            if (tick >= 0) {
                double a = 2 * Math.PI * tick / len;
                float s = (float) Math.sin(a), d = -(float) Math.cos(a);
                line.setColor(ink);
                line.setStrokeWidth(2);
                c.drawLine(cx + s * (rad - gap * 0.36f), cy + d * (rad - gap * 0.36f), cx + s * (rad + gap * 0.36f), cy + d * (rad + gap * 0.36f), line);
            }
        }
        float level = StudioView.level(Math.max(v.s.engine.outL, v.s.engine.outR));
        fill.setColor(k.highest);
        c.drawCircle(cx, cy, inner * 0.8f, fill);
        fill.setColor(k.primary);
        c.drawCircle(cx, cy, inner * 0.8f * level, fill);
    }

    // ---- highway ----

    /** Notes roll towards the line and sound as they cross it. Drums run in lanes on the left, everything else lies by pitch. */
    private void highway(Ui u, float l, float t, float r, float b) {
        Project p = v.project();
        int drums = drumTrack(), low = 127, high = 0;
        for (int i = 0; i < p.tracks.length; i++) {
            Project.Clip q = clip(i);
            if (q == null || p.tracks[i].drums()) continue;
            for (Project.Note m : q.notes) { low = Math.min(low, m.key); high = Math.max(high, m.key); }
        }
        if (high < low) { low = 48; high = 72; }
        low -= 1;
        high += 2;
        float lanes = drums < 0 ? 0 : Math.min((r - l) * 0.3f, 180), lw = lanes / P, nl = l + lanes + (lanes > 0 ? 14 : 0), nw = (r - nl) / (high - low), now = b - 34;
        float ahead = 32 * Project.TICKS, scale = (now - t) / ahead;
        double tick = v.playing() ? v.tick() : 0;
        for (int i = 0; i <= P && lanes > 0; i++) u.rule(l + i * lw, t, l + i * lw, now, k.container, 1);
        for (int key = low; key <= high; key++) if (Theory.mod(key - p.key, 12) == 0) u.rule(nl + (key - low + 0.5f) * nw, t, nl + (key - low + 0.5f) * nw, now, k.highest, 1);
        for (double beat = Math.ceil(tick / 96) * 96; beat < tick + ahead; beat += 96) {
            float y = now - (float) (beat - tick) * scale;
            u.rule(l, y, r, y, (long) (beat / 96) % 4 == 0 ? k.line : k.container, 1);
        }
        c.save();
        c.clipRect(l - 4, t, r + 4, b);
        for (int i = 0; i < p.tracks.length; i++) {
            Project.Clip q = clip(i);
            boolean drum = p.tracks[i].drums();
            if (q == null || drum && i != drums || !p.audible(i)) continue;
            float speed = Project.SPEEDS[q.speed];
            double len = q.steps * Project.TICKS, at = Math.max(0, at(i));
            for (Project.Note m : q.notes) {
                if (m.at >= len) break;
                double rest = m.at - at;
                float long1 = drum ? 0 : m.len / speed;
                while (rest / speed > -long1 - 50 && rest - len > -(m.len + 50)) rest -= len;
                for (; rest / speed < ahead; rest += len) {
                    double from = rest / speed;
                    if (from < -long1 - 50) continue;
                    float y = now - (float) from * scale;
                    int ink = k.track(drum ? m.key % 12 : i);
                    boolean sounds = v.playing() && from <= 0 && from > -Math.max(24, long1);
                    float ink2 = 0.45f + 0.55f * m.vel / 100f;
                    if (drum) {
                        if (from < 0) { float f = 1 + (float) from / 50; u.outline(l + m.key * lw + 1, now - 6 - 8 * (1 - f), l + (m.key + 1) * lw - 1, now + 6 + 8 * (1 - f), 6, Look.fade(ink, Math.max(0, f)), 2); }
                        else u.round(l + m.key * lw + 2, y - 3, l + (m.key + 1) * lw - 2, y + 3, 3, Look.mix(k.surface, ink, ink2));
                    } else {
                        float x = nl + (m.key - low) * nw, w = Math.max(4, nw), z = now - (float) (from + long1) * scale;
                        if (from >= -long1) u.round(x, z + 1, x + w, Math.min(now, y - 1), 3, sounds ? glow(ink, 0.4f) : Look.mix(k.surface, ink, ink2));
                        if (sounds) u.round(x - 3, now - 1, x + w + 3, now + 4, 3, glow(ink, 0.5f));
                    }
                }
            }
        }
        c.restore();
        u.rule(l, now, r, now, k.soft, 1.5f);
    }
}
