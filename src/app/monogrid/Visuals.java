package app.monogrid;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;

/** Full-screen visuals. All of them are drawn from the actual pattern and sound, in the kit's colour. */
final class Visuals {
    static final String[] NAMES = {"Shapes", "Creatures", "Bloom", "Towers", "Orbit", "Highway", "Ripple", "Ring"};
    private static final int T = Project.TRACKS;

    /** One colour per sound, so overlapping shapes stay readable. */
    private static final int[] INKS = Look.INKS;

    /** Sound shown alone in SHAPES, or -1 for all of them. */
    int focus = -1;
    /** Where SHAPES drew its grid, so rows can be tapped. */
    float rowsL, rowsT, rowsR, rowH;

    private final android.graphics.RectF oval = new android.graphics.RectF();
    private Look k;
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final float[] before = new float[T], flash = new float[T];
    private final float[][] ripples = new float[24][3]; // age, track, strength
    private int next;
    private float spin;
    private int accent, bg;
    private float u;

    Visuals() {
        line.setStrokeCap(Paint.Cap.ROUND);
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
    void draw(Canvas c, Look look, int style, float l, float t, float r, float b, Project p, Project.Pattern pt,
              float at, float[] scope, int scopePos) {
        k = look;
        accent = look.primary;
        bg = look.surface;
        u = look.u;
        c.save();
        c.clipRect(l - 12 * u, t, r + 12 * u, b);
        switch (style) {
            case 0: shapes(c, l, t, r, b, p, pt, at); break;
            case 1: creatures(c, l, t, r, b, p, pt, at); break;
            case 2: bloom(c, l, t, r, b, p, pt, at); break;
            case 3: towers(c, l, t, r, b, p, pt, at); break;
            case 4: orbit(c, l, t, r, b, p, pt, at); break;
            case 5: highway(c, l, t, r, b, p, pt, at); break;
            case 6: ripple(c, l, t, r, b); break;
            default: scope(c, l, t, r, b, scope, scopePos);
        }
        c.restore();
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
            boolean now = pos >= 0 && (int) pos == i;
            this.k.print(c, String.valueOf(i + 1), cx + sx * (rad + 16 * u), cy + sy * (rad + 16 * u), beat ? 13 : 11,
                    beat || now ? Look.BOLD : Look.REGULAR, now ? 0xFFFFFFFF : beat ? this.k.on : this.k.faint, Look.CENTRE);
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
            Icons.sound(c, p, k, rowsL + 14 * u, y + rowH / 2, Math.min(22 * u, rowH * 0.8f), ink);
            for (int i = 0; i < 16; i++) {
                float x = rowsL + head + i * cw;
                boolean hit = pt.vel[k][bar + i] > 0, here = pos >= 0 && (int) pos == i;
                this.k.box(c, x + 1.2f * u, y + 1.6f * u, x + cw - 1.2f * u, y + rowH - 1.6f * u, 5,
                        hit ? here && !dim ? lighten(ink, 0.6f) : ink : here ? this.k.outline : i % 4 == 0 ? this.k.highest : this.k.high);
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
     * Every sound is a living thing drawn in contour lines, like heat on a thermal camera. Its form comes from its
     * steps, its size from its level, and it swells when it plays.
     */
    private void creatures(Canvas c, float l, float t, float r, float b, Project p, Project.Pattern pt, float at) {
        boolean wide = r - l > b - t;
        int cols = wide ? 4 : 2, rows = T / cols;
        float w = (r - l) / cols, h = (b - t) / rows, base = Math.min(w, h) * 0.30f;
        for (int k = 0; k < T; k++) {
            int hits = 0, late = 0;
            for (int i = 0; i < 16; i++) if (pt.vel[k][i] > 0) { hits++; late += i % 4 == 0 ? 0 : i % 2 == 0 ? 1 : 2; }
            boolean awake = hits > 0 && p.audible(k);
            float cx = l + (k % cols + 0.5f) * w + (float) Math.sin(spin * 5 + k * 2.1f) * w * 0.05f;
            float cy = t + (k / cols + 0.5f) * h + (float) Math.cos(spin * 4 + k * 1.3f) * h * 0.04f;
            int arms = 3 + (hits + k) % 5, frill = 5 + late % 6;
            float bright = p.engine[k] == Tones.KIT ? 0.3f : p.tone[k][0], live = awake ? before[k] : 0;
            float grow = base * (awake ? 0.72f + 0.5f * flash[k] + 0.25f * live : 0.42f);
            for (int ring = 6; ring >= 0; ring--) {
                float f = ring / 6f, size = grow * (0.28f + 0.95f * f), wild = (0.10f + 0.16f * bright + 0.30f * live) * f;
                path.rewind();
                for (int i = 0; i <= 96; i++) {
                    double a = Math.PI * 2 * i / 96;
                    float q = size * (1 + wild * (float) Math.sin(arms * a + spin * 9 + k) + wild * 0.55f * (float) Math.sin(frill * a - spin * 13 + ring * 0.35f));
                    float x = cx + (float) Math.sin(a) * q, y = cy - (float) Math.cos(a) * q;
                    if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
                }
                path.close();
                int ink = awake ? Look.mix(INKS[(k + 1) % 8], INKS[k], 1 - f * 0.7f) : shade(0.35f);
                if (ring == 6) { fill.setColor(ink); fill.setAlpha(awake ? 26 + (int) (60 * flash[k]) : 10); c.drawPath(path, fill); }
                line.setStrokeWidth((1.1f + 1.1f * flash[k]) * u);
                line.setColor(Look.mix(ink, 0xFFFFFFFF, 0.5f * flash[k] * (1 - f)));
                line.setAlpha(awake ? 255 - ring * 24 : 110);
                c.drawPath(path, line);
            }
            line.setAlpha(255);
            float e = grow * 0.10f, blink = awake && Math.sin(spin * 11 + k * 1.7f) > 0.985f || !awake ? 0.15f : 1;
            fill.setColor(awake ? 0xFFFFFFFF : shade(0.5f));
            for (int side = -1; side <= 1; side += 2) {
                oval.set(cx + side * grow * 0.13f - e * 0.5f, cy - e * blink, cx + side * grow * 0.13f + e * 0.5f, cy + e * blink);
                c.drawOval(oval, fill);
            }
        }
    }

    /** A flower. Each ring of petals is a sound, each petal a hit, and the ones being played open up. */
    private void bloom(Canvas c, float l, float t, float r, float b, Project p, Project.Pattern pt, float at) {
        float max = Math.min(r - l, (b - t) * 0.86f) / 2 - 6 * u, cx = (l + r) / 2, cy = t + max + 8 * u;
        float sway = (float) Math.sin(spin * 6) * 10 * u, foot = Math.min(b, cy + max * 1.9f);
        line.setStrokeWidth(5 * u);
        line.setColor(0xFF4FA878);
        path.rewind();
        path.moveTo(cx, cy);
        path.quadTo(cx + sway, (cy + foot) / 2, cx - sway * 0.4f, foot);
        c.drawPath(path, line);
        int bar = at < 0 ? 0 : (int) at / 16 * 16;
        for (int k = T - 1; k >= 0; k--) {
            int ring = T - 1 - k; // high sounds outside, kick at the heart
            float inner = max * (0.10f + 0.055f * k), outer = max * (0.36f + 0.09f * k);
            for (int i = 0; i < 16; i++) {
                int v = pt.vel[k][bar + i];
                if (v == 0 || !p.audible(k)) continue;
                float since = at < 0 ? 99 : ((at - bar - i) % 16 + 16) % 16, open = since < 4 ? 1 - since / 4 : 0;
                double a = Math.PI * i / 8 + ring * 0.06 + Math.sin(spin * 3) * 0.05, side = 0.15 + 0.05 * open;
                float len = inner + (outer - inner) * (0.62f + 0.38f * v / 100f) * (1 + 0.13f * open), mid = len * 0.66f;
                float sx = (float) Math.sin(a), sy = -(float) Math.cos(a);
                path.rewind();
                path.moveTo(cx + sx * inner * 0.4f, cy + sy * inner * 0.4f);
                path.quadTo(cx + (float) Math.sin(a - side * 1.5) * mid, cy - (float) Math.cos(a - side * 1.5) * mid, cx + sx * len, cy + sy * len);
                path.quadTo(cx + (float) Math.sin(a + side * 1.5) * mid, cy - (float) Math.cos(a + side * 1.5) * mid, cx + sx * inner * 0.4f, cy + sy * inner * 0.4f);
                path.close();
                fill.setColor(Look.mix(INKS[k], 0xFFFFFFFF, open * 0.6f));
                fill.setAlpha((int) (120 + 135 * open));
                c.drawPath(path, fill);
            }
        }
        fill.setColor(Look.mix(0xFFFFD166, 0xFFFFFFFF, flash[0] * 0.7f));
        c.drawCircle(cx, cy, max * (0.09f + 0.035f * flash[0]), fill);
    }

    /** The loop as a ring of towers seen from above: one stack per step, one storey per sound. */
    private void towers(Canvas c, float l, float t, float r, float b, Project p, Project.Pattern pt, float at) {
        float cx = (l + r) / 2, rx = Math.min((r - l) / 2 - 22 * u, (b - t) * 0.62f), ry = rx * 0.46f, cy = (t + b) / 2 + rx * 0.22f;
        int bar = at < 0 ? 0 : (int) at / 16 * 16;
        double turn = at < 0 ? spin : -at * Math.PI / 32;
        float floor = rx * 0.075f;
        fill.setColor(shade(0.10f));
        oval.set(cx - rx * 1.12f, cy - ry * 1.12f, cx + rx * 1.12f, cy + ry * 1.12f);
        c.drawOval(oval, fill);
        int[] order = new int[16];
        final float[] deep = new float[16];
        for (int i = 0; i < 16; i++) { order[i] = i; deep[i] = -(float) Math.cos(Math.PI * i / 8 + turn); }
        for (int i = 1; i < 16; i++) for (int j = i; j > 0 && deep[order[j]] < deep[order[j - 1]]; j--) { int q = order[j]; order[j] = order[j - 1]; order[j - 1] = q; }
        for (int i : order) { // far ones first
            double a = Math.PI * i / 8 + turn;
            float x = cx + (float) Math.sin(a) * rx, y = cy + deep[i] * ry, near = 0.72f + 0.28f * (deep[i] + 1) / 2;
            float w = rx * 0.135f * near, flat = w * 0.46f;
            boolean now = at >= 0 && (int) at % 16 == i;
            fill.setColor(now ? 0xFFFFFFFF : shade(i % 4 == 0 ? 0.42f : 0.24f));
            oval.set(x - w * 1.12f, y - flat * 1.12f, x + w * 1.12f, y + flat * 1.12f);
            c.drawOval(oval, fill);
            for (int k = 0; k < T; k++) {
                int v = pt.vel[k][bar + i];
                if (v == 0 || !p.audible(k)) continue;
                float h = floor * near * (0.7f + 1.5f * v / 100f) * (now ? 1.35f : 1);
                int ink = Look.mix(shade(0.1f), INKS[k], 0.55f + 0.45f * near);
                if (now) ink = Look.mix(ink, 0xFFFFFFFF, 0.45f);
                fill.setColor(Look.mix(ink, 0xFF000000, 0.28f));
                c.drawRect(x - w, y - h, x + w, y, fill);
                oval.set(x - w, y - flat, x + w, y + flat);
                c.drawOval(oval, fill);
                y -= h;
                fill.setColor(ink);
                oval.set(x - w, y - flat, x + w, y + flat);
                c.drawOval(oval, fill);
            }
        }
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
            fill.setColor(Look.mix(shade(0.12f), INKS[k], 0.25f + 0.7f * flash[k]));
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
                    line.setColor(Look.mix(bg, INKS[k], pop));
                    c.drawCircle(x, y, size + (1 - pop) * 16 * u, line);
                }
                fill.setColor(!on ? shade(0.25f) : Look.mix(INKS[k], 0xFFFFFFFF, pop * 0.7f));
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
                fill.setColor(d < 0.3f ? Look.mix(INKS[k], 0xFFFFFFFF, 0.7f) : Look.mix(bg, INKS[k], (0.4f + 0.6f * v / 100f) * (1 - 0.8f * d / seen)));
                c.drawPath(path, fill);
            }
        }
        for (int k = 0; k < T; k++) { // light beam where a hit landed
            if (flash[k] <= 0) continue;
            float a = cx + (k - T / 2f + 0.1f) / (T / 2f) * half, z = cx + (k - T / 2f + 0.9f) / (T / 2f) * half;
            float h = (b - t) * 0.3f * flash[k];
            for (int i = 0; i < 8; i++) {
                fill.setColor(INKS[k]);
                fill.setAlpha((int) (70 * flash[k] * (1 - i / 8f)));
                c.drawRect(a, land - h * (i + 1) / 8, z, land - h * i / 8, fill);
            }
        }
    }

    private static float depth(float d) { return 1 / (1 + Math.max(-2.4f, d) * 0.3f); }

    private static float y(float horizon, float land, float d) { return horizon + (land - horizon) * depth(d); }

    /** A field of dots. Every hit drops a stone in it, each sound in its own place. */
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
                c.drawCircle(px, py, s * 1.1f, fill);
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
            this.k.box(c, x + w * 0.18f, cy - h, x + w * 0.82f, cy + h, 6, Look.mix(INKS[k], 0xFFFFFFFF, 0.6f * flash[k]));
        }
    }
}
