package app.monogrid;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

/** Full-screen visuals. All of them are drawn from the actual pattern and sound, in the kit's colour. */
final class Visuals {
    static final String[] NAMES = {"SHAPES", "DUNGEON", "ORBIT", "HIGHWAY", "RIPPLE", "SCOPE"};
    private static final int T = Project.TRACKS;

    /** One colour per sound, so overlapping shapes stay readable. The only place the app leaves its single colour. */
    private static final int[] INKS = {0xFF5AA2FF, 0xFFB98CFF, 0xFF3FE0C8, 0xFFFFC24D, 0xFFFF7AB8, 0xFFA8F060, 0xFFFF8A4D, 0xFFE8ECF5};

    /** Sound shown alone in SHAPES, or -1 for all of them. */
    int focus = -1;
    /** Where SHAPES drew its grid, so rows can be tapped. */
    float rowsL, rowsT, rowsR, rowH;

    private final Paint label = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] before = new float[T], flash = new float[T];
    private final float[][] ripples = new float[24][3]; // age, track, strength
    private int next;
    private float spin;
    private int accent, bg;
    private float u;

    Visuals(android.graphics.Typeface font) {
        label.setTypeface(font);
        label.setTextAlign(Paint.Align.CENTER);
        line.setStyle(Paint.Style.STROKE);
        for (float[] r : ripples) r[0] = 9;
    }

    private int shade(float f) {
        f = Math.max(0, Math.min(1, f));
        return Color.rgb((int) (Color.red(bg) + (Color.red(accent) - Color.red(bg)) * f),
                (int) (Color.green(bg) + (Color.green(accent) - Color.green(bg)) * f),
                (int) (Color.blue(bg) + (Color.blue(accent) - Color.blue(bg)) * f));
    }

    /** Brighter than the accent, for the instant of a hit. */
    private int hot(float f) {
        f = Math.max(0, Math.min(1, f)) * 0.75f;
        return Color.rgb((int) (Color.red(accent) + (255 - Color.red(accent)) * f),
                (int) (Color.green(accent) + (255 - Color.green(accent)) * f),
                (int) (Color.blue(accent) + (255 - Color.blue(accent)) * f));
    }

    /** Returns true while something is still moving. */
    boolean update(float dt, float[] level) {
        boolean moving = false;
        for (int t = 0; t < T; t++) {
            if (level[t] > before[t] + 0.03f) {
                flash[t] = 1;
                float[] r = ripples[next = (next + 1) % ripples.length];
                r[0] = 0;
                r[1] = t;
                r[2] = Math.min(1, 0.35f + level[t]);
            }
            before[t] = level[t];
            flash[t] = Math.max(0, flash[t] - dt * 3.5f);
            moving |= flash[t] > 0;
        }
        for (float[] r : ripples) { r[0] += dt; moving |= r[0] < 1.6f; }
        spin += dt * 0.12f;
        return moving;
    }

    /** @param at position in the pattern in steps, with its fraction, or -1 when stopped. */
    void draw(Canvas c, int style, float l, float t, float r, float b, float unit, int accent, int bg,
              Project p, Project.Pattern pt, float at, int room, float[] scope, int scopePos) {
        this.accent = accent;
        this.bg = bg;
        u = unit;
        switch (style) {
            case 0: shapes(c, l, t, r, b, p, pt, at); break;
            case 1: dungeon(c, l, t, r, b, p, pt, at, room); break;
            case 2: orbit(c, l, t, r, b, p, pt, at); break;
            case 3:
                c.save();
                c.clipRect(l, t, r, b);
                highway(c, l, t, r, b, p, pt, at);
                c.restore();
                break;
            case 4: ripple(c, l, t, r, b); break;
            default: scope(c, l, t, r, b, scope, scopePos);
        }
    }

    /**
     * The bar as a clock. Each sound joins its hits into a glowing shape: even rhythms make even shapes, and
     * lopsided ones show where the groove is. The same 16 steps sit below as a grid.
     */
    private void shapes(Canvas c, float l, float t, float r, float b, Project p, Project.Pattern pt, float at) {
        boolean wide = r - l > (b - t) * 1.15f;
        int bar = at < 0 ? 0 : (int) at / 16 * 16;
        float pos = at < 0 ? -1 : at - bar;
        float gridW = wide ? (r - l) * 0.46f : r - l, room = wide ? b - t : (b - t) * 0.66f;
        rowH = Math.min(wide ? (b - t) / (T + 1) : ((b - t) * 0.32f) / T, 34 * u);
        rowsL = wide ? r - gridW : l;
        rowsR = r;
        rowsT = wide ? (t + b - rowH * T) / 2 : b - rowH * T;
        float cx = wide ? l + (r - l - gridW) / 2 : (l + r) / 2, cy = t + room / 2;
        float rad = Math.min(wide ? (r - l - gridW) / 2 : (r - l) / 2, room / 2) - 24 * u;
        if (focus >= 0 && !p.audible(focus)) focus = -1;

        // Dial: a ring, sixteen ticks and their step numbers.
        line.setStrokeWidth(u);
        line.setColor(shade(0.22f));
        c.drawCircle(cx, cy, rad, line);
        for (int i = 0; i < 16; i++) {
            double a = Math.PI * i / 8;
            float sx = (float) Math.sin(a), sy = -(float) Math.cos(a);
            boolean beat = i % 4 == 0;
            fill.setColor(shade(beat ? 0.8f : 0.35f));
            c.drawCircle(cx + sx * rad, cy + sy * rad, (beat ? 2.2f : 1.5f) * u, fill);
            label.setTextSize(Math.max(11, Math.round(11 * u / 11) * 11));
            label.setColor(pos >= 0 && (int) pos == i ? 0xFFFFFFFF : beat ? shade(0.95f) : shade(0.4f));
            c.drawText(String.valueOf(i + 1), cx + sx * (rad + 17 * u), cy + sy * (rad + 17 * u) + label.getTextSize() * 0.32f, label);
        }

        for (int pass = 0; pass < 2; pass++) { // faded shapes first, so a chosen one lies on top
            for (int k = T - 1; k >= 0; k--) {
                boolean dim = focus >= 0 && focus != k;
                if (dim != (pass == 0) || !p.audible(k)) continue;
                shape(c, pt.vel[k], bar, cx, cy, rad, INKS[k], dim ? 0.12f : 0.6f + 0.4f * flash[k], flash[k]);
            }
        }
        for (int i = 0; i < 16; i++) { // hits, nested when sounds share a step
            double a = Math.PI * i / 8;
            float x = cx + (float) Math.sin(a) * rad, y = cy - (float) Math.cos(a) * rad;
            int n = 0;
            for (int k = 0; k < T; k++) if (shown(p, pt, k, bar + i)) n++;
            for (int k = 0; k < T; k++) {
                if (!shown(p, pt, k, bar + i)) continue;
                float near = pos < 0 ? 0 : Math.max(0, 1 - ((pos - i) % 16 + 16) % 16 / 1.6f);
                float size = (3.4f + 2.2f * Math.min(n, 4)) * u * (1 + 0.45f * near);
                if (near > 0) {
                    fill.setColor(INKS[k]);
                    fill.setAlpha((int) (60 * near));
                    c.drawCircle(x, y, size * 2.3f, fill);
                }
                fill.setColor(near > 0.4f ? lighten(INKS[k], near * 0.6f) : INKS[k]);
                c.drawCircle(x, y, size, fill);
                n--;
            }
        }
        if (pos >= 0) {
            double a = Math.PI * pos / 8;
            float x = cx + (float) Math.sin(a) * rad * 0.94f, y = cy - (float) Math.cos(a) * rad * 0.94f;
            line.setColor(0x40FFFFFF);
            line.setStrokeWidth(5 * u);
            c.drawLine(cx, cy, x, y, line);
            line.setColor(0xFFFFFFFF);
            line.setStrokeWidth(1.6f * u);
            c.drawLine(cx, cy, x, y, line);
        }
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(cx, cy, 3 * u, fill);

        // Grid.
        float head = 34 * u, cw = (rowsR - rowsL - head) / 16;
        for (int k = 0; k < T; k++) {
            float y = rowsT + k * rowH;
            boolean on = p.audible(k), dim = !on || focus >= 0 && focus != k;
            int ink = fade(INKS[k], dim ? 0.3f : 1);
            Icons.draw(c, fill, p.kit, k, rowsL + 14 * u, y + rowH / 2, 28 * u, rowH - 3 * u, ink, fade(INKS[k], dim ? 0.15f : 0.45f));
            for (int i = 0; i < 16; i++) {
                float x = rowsL + head + i * cw;
                boolean hit = pt.vel[k][bar + i] > 0, here = pos >= 0 && (int) pos == i;
                fill.setColor(hit ? here && !dim ? lighten(ink, 0.6f) : ink : shade(here ? 0.3f : i % 4 == 0 ? 0.14f : 0.08f));
                c.drawRect(x + u, y + 1.5f * u, x + cw - u, y + rowH - 1.5f * u, fill);
            }
        }
    }

    private boolean shown(Project p, Project.Pattern pt, int k, int step) {
        return pt.vel[k][step] > 0 && p.audible(k) && (focus < 0 || focus == k);
    }

    /** Joins the hits of one bar in order. Two hits make a line, three or more a filled shape. */
    private void shape(Canvas c, byte[] vel, int bar, float cx, float cy, float rad, int ink, float power, float glow) {
        path.rewind();
        int n = 0;
        for (int i = 0; i < 16; i++) {
            if (vel[bar + i] == 0) continue;
            double a = Math.PI * i / 8;
            float x = cx + (float) Math.sin(a) * rad, y = cy - (float) Math.cos(a) * rad;
            if (n++ == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        if (n < 2) return;
        if (n > 2) {
            path.close();
            fill.setColor(ink);
            fill.setAlpha((int) ((14 + 26 * glow) * power));
            c.drawPath(path, fill);
        }
        line.setStrokeJoin(Paint.Join.ROUND);
        for (int w = 3; w >= 0; w--) { // soft light around a thin bright line
            line.setColor(w == 0 ? lighten(ink, glow * 0.5f) : ink);
            line.setAlpha((int) ((w == 0 ? 255 : 34 + 30 * glow) * power));
            line.setStrokeWidth((1.6f + w * 2.8f) * u);
            c.drawPath(path, line);
        }
        line.setAlpha(255);
    }

    private static int lighten(int c, float f) {
        return Color.rgb((int) (Color.red(c) + (255 - Color.red(c)) * f), (int) (Color.green(c) + (255 - Color.green(c)) * f),
                (int) (Color.blue(c) + (255 - Color.blue(c)) * f));
    }

    private int fade(int c, float f) {
        return Color.rgb((int) (Color.red(bg) + (Color.red(c) - Color.red(bg)) * f),
                (int) (Color.green(bg) + (Color.green(c) - Color.green(bg)) * f),
                (int) (Color.blue(bg) + (Color.blue(c) - Color.blue(bg)) * f));
    }

    /**
     * A room built from the pattern: one floor tile per step around the edge, one monster per sound in the middle.
     * Tick walks the loop, and monsters jump when their sound plays.
     */
    private void dungeon(Canvas c, float l, float t, float r, float b, Project p, Project.Pattern pt, float at, int room) {
        int n = pt.length, cols = n == 16 ? 4 : n == 32 ? 7 : n == 48 ? 10 : 13, rows = n / 2 + 2 - cols;
        if (r - l > b - t) { int k = cols; cols = rows; rows = k; }
        float s = Math.min((r - l) / (cols + 2), (b - t) / (rows + 2.6f));
        float x0 = (l + r) / 2 - cols * s / 2, y0 = (t + b) / 2 - rows * s / 2 + s * 0.3f, x1 = x0 + cols * s, y1 = y0 + rows * s;
        int seed = room * 7919 + p.kit * 104729;
        // Walls: brick courses all round, taller at the back.
        fill.setColor(shade(0.16f));
        c.drawRect(x0 - s * 0.7f, y0 - s * 1.3f, x1 + s * 0.7f, y1 + s * 0.6f, fill);
        float course = s * 0.32f, brick = s * 0.62f;
        fill.setColor(shade(0.3f));
        for (int k = 0; k * course < y1 - y0 + s * 1.8f; k++) {
            float y = y0 - s * 1.3f + k * course;
            for (float x = x0 - s * 0.7f - (k % 2) * brick / 2; x < x1 + s * 0.7f; x += brick) {
                boolean floor = y + course > y0 && y < y1 && x + brick > x0 && x < x1;
                if (floor || noise(seed + k * 31 + (int) (x / brick) * 17) > 0.8f) continue;
                c.drawRect(Math.max(x, x0 - s * 0.7f) + u * 0.7f, y + u * 0.7f,
                        Math.min(x + brick, x1 + s * 0.7f) - u * 0.7f, Math.min(y + course, y1 + s * 0.6f) - u * 0.7f, fill);
            }
        }
        // Floor.
        fill.setColor(bg);
        c.drawRect(x0, y0, x1, y1, fill);
        for (int y = 0; y < rows; y++) for (int x = 0; x < cols; x++) {
            float v = noise(seed + x * 131 + y * 757);
            fill.setColor(shade(0.05f + 0.05f * v));
            c.drawRect(x0 + x * s + u, y0 + y * s + u, x0 + (x + 1) * s - u, y0 + (y + 1) * s - u, fill);
            if (v > 0.75f) { // cracks
                fill.setColor(shade(0.2f));
                float q = s * 0.08f, cx = x0 + (x + 0.2f + 0.5f * noise(seed + x * 7 + y * 13)) * s, cy = y0 + (y + 0.3f) * s;
                c.drawRect(cx, cy, cx + q, cy + q * 3, fill);
                c.drawRect(cx + q, cy + q * 2, cx + q * 3, cy + q * 3, fill);
            }
        }
        // Step tiles, with a gem for each sound waiting there.
        int now = at < 0 ? -1 : (int) at % n;
        for (int i = 0; i < n; i++) {
            float x = x0 + tileX(i, cols, rows) * s, y = y0 + tileY(i, cols, rows) * s;
            boolean here = i == now;
            fill.setColor(here ? hot(0.4f) : shade(i % 4 == 0 ? 0.34f : 0.2f));
            c.drawRect(x + u, y + u, x + s - u, y + s - u, fill);
            fill.setColor(here ? bg : shade(0.95f));
            for (int k = 0; k < T; k++) {
                if (pt.vel[k][i] == 0 || !p.audible(k)) continue;
                float gx = x + s * (0.2f + 0.2f * (k % 4)), gy = y + s * (k < 4 ? 0.36f : 0.64f), q = s * 0.065f;
                c.drawRect(gx - q, gy - q, gx + q, gy + q, fill);
            }
        }
        // Torches and the door of this room.
        for (int k = 0; k < 2; k++) {
            float x = x0 + (k == 0 ? 0.5f : cols - 0.5f) * s, y = y0 - s * 0.35f;
            float f = 0.75f + 0.25f * (float) Math.sin(spin * 90 + k * 2) + 0.5f * Math.max(flash[2], Math.max(flash[3], flash[4]));
            for (int g = 3; g > 0; g--) {
                fill.setColor(accent);
                fill.setAlpha((int) Math.min(255, 26 * f));
                c.drawCircle(x, y - s * 0.3f, s * 0.28f * g * f, fill);
            }
            fill.setColor(shade(0.55f));
            c.drawRect(x - s * 0.05f, y - s * 0.15f, x + s * 0.05f, y + s * 0.2f, fill);
            fill.setColor(hot(0.9f));
            c.drawRect(x - s * 0.1f, y - s * (0.2f + 0.25f * f), x + s * 0.1f, y - s * 0.13f, fill);
        }
        float dx = (x0 + x1) / 2;
        fill.setColor(shade(0.7f));
        c.drawRect(dx - s * 0.5f, y0 - s * 1.12f, dx + s * 0.5f, y0, fill);
        fill.setColor(bg);
        c.drawRect(dx - s * 0.38f, y0 - s, dx + s * 0.38f, y0, fill);
        // Monsters. They stand still until their sound plays.
        int across = r - l > b - t ? 4 : 2, down = T / across;
        float iw = (cols - 2) * s / across, ih = (rows - 2) * s / down, size = Math.min(iw, ih) * 0.7f;
        for (int k = 0; k < T; k++) {
            float cx = x0 + s + (k % across + 0.5f) * iw, base = y0 + s + (k / across + 0.5f) * ih + size * 0.45f;
            float f = flash[k];
            boolean on = p.audible(k);
            fill.setColor(shade(0.02f));
            c.drawOval(cx - size * 0.4f, base - size * 0.07f, cx + size * 0.4f, base + size * 0.07f, fill);
            float jump = (float) Math.sin(f * Math.PI) * size * 0.28f;
            int body = !on ? shade(0.22f) : f > 0 ? hot(f * 0.8f) : shade(0.55f);
            Sprites.draw(c, fill, Sprites.MONSTERS[k], cx, base - jump, size, f > 0.8f ? 0.5f : -f * 0.4f,
                    body, shade(on ? 0.4f : 0.18f), bg, on ? 0xFFFFFFFF : shade(0.3f));
        }
        // Tick, gliding between tiles and hopping once per step.
        float pos = Math.max(0, at), frac = pos - (int) pos;
        int i = (int) pos % n, j = (i + 1) % n;
        float go = Math.min(1, Math.max(0, (frac - 0.55f) / 0.45f));
        float hx = tileX(i, cols, rows) + (tileX(j, cols, rows) - tileX(i, cols, rows)) * go;
        float hy = tileY(i, cols, rows) + (tileY(j, cols, rows) - tileY(i, cols, rows)) * go;
        float hop = (float) Math.sin(go * Math.PI) * s * 0.3f;
        Sprites.tick(c, fill, x0 + (hx + 0.5f) * s, y0 + (hy + 0.85f) * s - hop, s * 1.15f,
                at >= 0 && frac < 0.2f ? 0.35f : 0, at < 0 ? 0 : i, false, accent, shade(0.6f), 0xFF050506, 0xFFFFFFFF);
    }

    private static float noise(int n) {
        n = (n ^ n >>> 13) * 1274126177;
        n ^= n >>> 16;
        return (n & 1023) / 1023f;
    }

    /** Tiles run clockwise from the top left. */
    private static int tileX(int i, int cols, int rows) {
        if (i < cols) return i;
        if (i < cols + rows - 1) return cols - 1;
        if (i < cols * 2 + rows - 2) return cols * 2 + rows - 3 - i;
        return 0;
    }

    private static int tileY(int i, int cols, int rows) {
        if (i < cols) return 0;
        if (i < cols + rows - 1) return i - cols + 1;
        if (i < cols * 2 + rows - 2) return rows - 1;
        return cols * 2 + rows * 2 - 4 - i;
    }

    /** One ring per sound. Hits sit on the ring where they fall in the bar, and the hand sweeps past them. */
    private void orbit(Canvas c, float l, float t, float r, float b, Project p, Project.Pattern pt, float at) {
        float cx = (l + r) / 2, cy = (t + b) / 2, max = Math.min(r - l, b - t) / 2 - 14 * u;
        float inner = max * 0.2f, gap = (max - inner) / (T - 0.5f);
        int n = pt.length;
        double turn = Math.PI * 2 / n;
        fill.setColor(shade(0.25f));
        for (int k = 0; k < T; k++) {
            float rad = max - k * gap;
            int dots = Math.max(16, (int) (rad * 6.28f / (6 * u)));
            fill.setColor(shade(0.2f + 0.7f * flash[k]));
            for (int i = 0; i < dots; i++) {
                double a = Math.PI * 2 * i / dots;
                c.drawCircle(cx + (float) Math.sin(a) * rad, cy - (float) Math.cos(a) * rad, 0.8f * u, fill);
            }
        }
        if (at >= 0) {
            for (int i = 0; i < 14; i++) { // hand with a fading trail
                double a = (at - i * n / 220.0) * turn;
                line.setColor(shade(0.75f * (1 - i / 14f)));
                line.setStrokeWidth((i == 0 ? 1.6f : 2.4f) * u);
                c.drawLine(cx + (float) Math.sin(a) * inner, cy - (float) Math.cos(a) * inner,
                        cx + (float) Math.sin(a) * max, cy - (float) Math.cos(a) * max, line);
            }
        }
        for (int k = 0; k < T; k++) {
            float rad = max - k * gap;
            boolean on = p.audible(k);
            for (int i = 0; i < n; i++) {
                int v = pt.vel[k][i];
                if (v == 0) continue;
                double a = i * turn;
                float x = cx + (float) Math.sin(a) * rad, y = cy - (float) Math.cos(a) * rad;
                float since = at < 0 ? 99 : ((at - i) % n + n) % n;
                float pop = since < 3 ? 1 - since / 3 : 0;
                float size = Math.min(gap * 0.42f, (1.8f + 2.6f * v / 100f) * u) * (1 + pop * 0.9f);
                if (pop > 0 && on) {
                    line.setStrokeWidth(1.2f * u);
                    line.setColor(shade(pop));
                    c.drawCircle(x, y, size + (1 - pop) * 16 * u, line);
                }
                fill.setColor(!on ? shade(0.25f) : pop > 0 ? hot(pop) : shade(0.85f));
                c.drawCircle(x, y, size, fill);
            }
        }
        fill.setColor(flash[0] > 0 ? hot(flash[0]) : shade(0.9f));
        c.drawCircle(cx, cy, inner * (0.42f + 0.4f * flash[0]), fill);
    }

    /** Eight lanes to the horizon. The pattern rolls towards you and each hit lands as you hear it. */
    private void highway(Canvas c, float l, float t, float r, float b, Project p, Project.Pattern pt, float at) {
        float cx = (l + r) / 2, horizon = t + (b - t) * 0.3f, land = b - (b - t) * 0.1f;
        float half = Math.min((r - l) / 2, (b - t) * 0.7f) - 6 * u;
        float pos = Math.max(0, at);
        int n = pt.length;
        // Sun that breathes with the kick.
        float sun = Math.min(r - l, b - t) * (0.14f + 0.025f * flash[0]);
        c.save();
        c.clipRect(l, t, r, horizon);
        fill.setColor(shade(0.65f + 0.35f * flash[0]));
        c.drawCircle(cx, horizon - sun * 0.35f, sun, fill);
        fill.setColor(bg);
        for (int i = 0; i < 6; i++) {
            float y = horizon - sun * 0.05f - i * sun * 0.2f;
            c.drawRect(l, y - (6 - i) * 0.7f * u, r, y, fill);
        }
        c.restore();
        line.setStrokeWidth(u);
        for (int k = 0; k <= T; k++) {
            float side = (k - T / 2f) / (T / 2f);
            line.setColor(shade(0.35f));
            c.drawLine(cx + side * half * 0.06f, horizon, cx + side * half * depth(-1.2f), y(horizon, land, -1.2f), line);
        }
        int seen = 20;
        for (int i = (int) Math.ceil(pos - 1); i < pos + seen; i++) {
            if (i % 4 != 0) continue;
            float d = i - pos, w = half * depth(d);
            line.setColor(shade(0.45f * (1 - d / seen)));
            c.drawLine(cx - w, y(horizon, land, d), cx + w, y(horizon, land, d), line);
        }
        line.setColor(shade(0.9f));
        line.setStrokeWidth(1.6f * u);
        c.drawLine(cx - half, land, cx + half, land, line);
        for (int i = (int) pos + seen; i >= pos - 0.4f && i >= 0; i--) {
            float d = i - pos;
            int s = i % n;
            for (int k = 0; k < T; k++) {
                int v = pt.vel[k][s];
                if (v == 0 || !p.audible(k)) continue;
                float near = depth(d - 0.32f), far = depth(d + 0.32f);
                float a = (k - T / 2f + 0.1f) / (T / 2f) * half, z = (k - T / 2f + 0.9f) / (T / 2f) * half;
                path.rewind();
                path.moveTo(cx + a * far, y(horizon, land, d + 0.32f));
                path.lineTo(cx + z * far, y(horizon, land, d + 0.32f));
                path.lineTo(cx + z * near, y(horizon, land, d - 0.32f));
                path.lineTo(cx + a * near, y(horizon, land, d - 0.32f));
                path.close();
                fill.setColor(d < 0.3f ? hot(1) : shade((0.35f + 0.6f * v / 100f) * (1 - 0.8f * d / seen)));
                c.drawPath(path, fill);
            }
        }
        for (int k = 0; k < T; k++) { // light beam where a hit landed
            if (flash[k] <= 0) continue;
            float a = cx + (k - T / 2f + 0.1f) / (T / 2f) * half, z = cx + (k - T / 2f + 0.9f) / (T / 2f) * half;
            float h = (b - t) * 0.3f * flash[k];
            for (int i = 0; i < 8; i++) {
                fill.setColor(hot(flash[k]));
                fill.setAlpha((int) (70 * flash[k] * (1 - i / 8f)));
                c.drawRect(a, land - h * (i + 1) / 8, z, land - h * i / 8, fill);
            }
        }
    }

    private static float depth(float d) { return 1 / (1 + Math.max(-2.4f, d) * 0.3f); }

    private static float y(float horizon, float land, float d) { return horizon + (land - horizon) * depth(d); }

    /** A field of pixels. Every hit drops a stone in it, each sound in its own place. */
    private void ripple(Canvas c, float l, float t, float r, float b) {
        float cell = Math.max(9 * u, Math.max(r - l, b - t) / 64);
        int cols = Math.max(1, (int) ((r - l) / cell)), rows = Math.max(1, (int) ((b - t) / cell));
        float cx = (l + r) / 2, cy = (t + b) / 2, reach = Math.min(r - l, b - t);
        for (int y = 0; y < rows; y++) {
            for (int x = 0; x < cols; x++) {
                float px = l + (r - l - cols * cell) / 2 + (x + 0.5f) * cell;
                float py = t + (b - t - rows * cell) / 2 + (y + 0.5f) * cell, v = 0.07f;
                for (float[] w : ripples) {
                    if (w[0] > 1.6f) continue;
                    double a = w[1] * Math.PI / 4 + spin;
                    float far = w[1] == 0 ? 0 : reach * 0.3f; // the kick is always the centre
                    float dx = px - cx - (float) Math.sin(a) * far, dy = py - cy + (float) Math.cos(a) * far;
                    float d = (float) Math.sqrt(dx * dx + dy * dy) - w[0] * reach * 0.75f;
                    float width = (w[1] == 0 ? 3.2f : 1.7f) * cell;
                    if (Math.abs(d) < width) v += (1 - Math.abs(d) / width) * w[2] * (1 - w[0] / 1.6f);
                }
                float s = cell * (0.1f + 0.34f * Math.min(1, v));
                fill.setColor(v > 0.9f ? hot(v - 0.9f) : shade(0.12f + v));
                c.drawRect(px - s, py - s, px + s, py + s, fill);
            }
        }
    }

    /** The live waveform wrapped into a ring, over level bars for each sound. */
    private void scope(Canvas c, float l, float t, float r, float b, float[] wave, int pos) {
        float cx = (l + r) / 2, cy = (t + b) / 2, rad = Math.min(r - l, b - t) * 0.3f;
        for (int e = 2; e >= 0; e--) {
            path.rewind();
            int n = 256;
            for (int i = 0; i <= n; i++) {
                int k = i % n;
                float v = wave[(pos - 1 - k * 3 - e * 90 + 6144) & 2047];
                float join = Math.min(1, Math.min(k, n - k) / 24f); // meet cleanly where the ring closes
                double a = Math.PI * 2 * i / n;
                float q = rad * (1 + e * 0.16f + flash[0] * 0.08f + v * join * 0.75f);
                float x = cx + (float) Math.sin(a) * q, y = cy - (float) Math.cos(a) * q;
                if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            line.setStrokeWidth((e == 0 ? 2.4f : 1.2f) * u);
            line.setColor(shade(e == 0 ? 1 : 0.5f - e * 0.13f));
            c.drawPath(path, line);
        }
        float w = rad * 1.1f / T;
        for (int k = 0; k < T; k++) {
            float x = cx + (k - T / 2f) * w, h = rad * (0.03f + 0.5f * Math.min(1, before[k] * 1.4f));
            fill.setColor(flash[k] > 0 ? hot(flash[k]) : shade(0.6f));
            c.drawRect(x + w * 0.18f, cy - h, x + w * 0.82f, cy + h, fill);
        }
    }
}
