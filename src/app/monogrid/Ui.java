package app.monogrid;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Drawing kit with Material 3 proportions. All sizes are in dp: the canvas is scaled once per frame. Every widget
 * draws itself and remembers its touch box for the frame; {@link StudioView} sends fingers to the last box drawn on top.
 */
final class Ui {
    // ---- type: size, weight ----

    /** Screen titles 22, section titles 17 and 15, body 14.5 and 13, labels 14.5, 13 and 12. Nothing is smaller than 12. */
    static final int TITLE = 0, HEAD = 1, SUBHEAD = 2, BODY = 3, NOTE = 4, LABEL = 5, SMALL = 6, TINY = 7, NUMBER = 8;
    private static final float[] SIZE = {22, 17, 15, 14.5f, 13, 14.5f, 13, 12, 20};
    private static final int[] WEIGHT = {0, 1, 1, 0, 0, 1, 1, 1, 0};
    static final int LEFT = 0, CENTRE = 1, RIGHT = 2;
    /** Button looks. At most one FILLED per screen. */
    static final int FILLED = 0, TONAL = 1, OUTLINED = 2, PLAIN = 3;

    static final float MARGIN = 16, GAP = 8;

    Canvas c;
    final Look k;
    /** What the finger rests on, for pressed looks. */
    int hotId = -1, hotA, hotB;
    Screen hotScreen;
    long now;

    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG | Paint.LINEAR_TEXT_FLAG);
    private final Typeface[] faces = {Typeface.create("sans-serif", Typeface.NORMAL), Typeface.create("sans-serif-medium", Typeface.NORMAL)};
    final Path path = new Path();
    final RectF box = new RectF();

    /** Something that can be touched this frame. */
    static final class Hit {
        Screen screen;
        int id, a, b;
        float l, t, r, bottom;
        boolean drag;
        /** Set for scroll areas. */
        Scroll scroll;
        int zoom = -1;
        /** Set for boxes that control a track setting (or a master one, with track -1). */
        int param = -1, track;
        boolean upright;
        float range;
    }

    /** Position of a scrolling area, kept between frames. */
    static final class Scroll {
        float x, y, maxX, maxY, vx, vy;
        void to(float x, float y) { this.x = Math.max(0, Math.min(maxX, x)); this.y = Math.max(0, Math.min(maxY, y)); }
    }

    final List<Hit> hits = new ArrayList<>();
    private final Map<String, Scroll> scrolls = new HashMap<>();
    private Screen owner;
    // Current clip, so rows scrolled out of sight cannot be touched.
    private float cl = -1e6f, ct = -1e6f, cr = 1e6f, cb = 1e6f;
    private final ArrayList<float[]> clips = new ArrayList<>();

    Ui(Look look) {
        k = look;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
        stroke.setStrokeJoin(Paint.Join.ROUND);
        text.setFontFeatureSettings("tnum");
    }

    void begin(Canvas canvas, long time) { c = canvas; now = time; hits.clear(); spots.clear(); clips.clear(); cl = ct = -1e6f; cr = cb = 1e6f; }

    /** Whose touches the next widgets report. */
    void owner(Screen s) { owner = s; }

    // ---- touch boxes ----

    Hit hit(int id, int a, int b, float l, float t, float r, float bottom) {
        Hit h = new Hit();
        h.screen = owner;
        h.id = id; h.a = a; h.b = b;
        h.l = Math.max(l, cl); h.t = Math.max(t, ct); h.r = Math.min(r, cr); h.bottom = Math.min(bottom, cb);
        if (h.l < h.r && h.t < h.bottom) hits.add(h);
        return h;
    }

    /** A box that follows the finger instead of waiting for a tap. */
    Hit dragArea(int id, int a, int b, float l, float t, float r, float bottom) {
        Hit h = hit(id, a, b, l, t, r, bottom);
        h.drag = true;
        return h;
    }

    boolean hot(int id, int a, int b) { return hotId == id && hotA == a && hotB == b && hotScreen == owner; }

    // ---- scrolling ----

    /**
     * Starts an area that scrolls. Draw the content shifted by minus the returned x and y, then call {@link #endScroll}.
     * name: unique within the app. w, h: size of the content. id for zooming with two fingers, or -1.
     */
    Scroll scroll(String name, float l, float t, float r, float b, float w, float h, int zoomId) {
        Scroll s = scroll(name);
        s.maxX = Math.max(0, w - (r - l));
        s.maxY = Math.max(0, h - (b - t));
        s.to(s.x, s.y);
        Hit k = hit(-1, 0, 0, l, t, r, b);
        k.scroll = s;
        k.zoom = zoomId;
        clip(l, t, r, b);
        return s;
    }

    /** The remembered position, to jump somewhere from code. */
    Scroll scroll(String name) {
        Scroll s = scrolls.get(name);
        if (s == null) { s = new Scroll(); scrolls.put(name, s); }
        return s;
    }

    void endScroll() { unclip(); }

    void clip(float l, float t, float r, float b) {
        clips.add(new float[]{cl, ct, cr, cb});
        cl = Math.max(cl, l); ct = Math.max(ct, t); cr = Math.min(cr, r); cb = Math.min(cb, b);
        c.save();
        c.clipRect(l, t, r, b);
    }

    void unclip() {
        float[] o = clips.remove(clips.size() - 1);
        cl = o[0]; ct = o[1]; cr = o[2]; cb = o[3];
        c.restore();
    }

    // ---- shapes ----

    void round(float l, float t, float r, float b, float radius, int color) {
        if (r <= l || b <= t) return;
        fill.setColor(color);
        box.set(l, t, r, b);
        float q = Math.min(radius, Math.min(r - l, b - t) / 2);
        c.drawRoundRect(box, q, q, fill);
    }

    void outline(float l, float t, float r, float b, float radius, int color, float width) {
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        float h = width / 2;
        box.set(l + h, t + h, r - h, b - h);
        float q = Math.max(0, Math.min(radius, Math.min(r - l, b - t) / 2) - h);
        c.drawRoundRect(box, q, q, stroke);
    }

    void rule(float x0, float y0, float x1, float y1, int color, float width) {
        stroke.setColor(color);
        stroke.setStrokeWidth(width);
        c.drawLine(x0, y0, x1, y1, stroke);
    }

    void dot(float x, float y, float radius, int color) { fill.setColor(color); c.drawCircle(x, y, radius, fill); }

    void icon(String name, float cx, float cy, float size, int color) { Icons.draw(c, name, cx, cy, size, color); }

    // ---- text ----

    float width(String s, int style) {
        text.setTypeface(faces[WEIGHT[style]]);
        text.setTextSize(SIZE[style]);
        return text.measureText(s);
    }

    /** One line, vertically centred on y. */
    void text(String s, float x, float y, int style, int color, int align) {
        float w = align == LEFT ? 0 : width(s, style);
        text.setTypeface(faces[WEIGHT[style]]);
        text.setTextSize(SIZE[style]);
        text.setColor(color);
        c.drawText(s, align == LEFT ? x : align == CENTRE ? x - w / 2 : x - w, y + SIZE[style] * 0.355f, text);
    }

    /** One line that is shortened with an ellipsis when it does not fit. */
    void text(String s, float x, float y, int style, int color, int align, float room) {
        float full = width(s, style);
        if (full > room && full * 0.88f <= room) { // a little too long: narrower letters keep the word whole
            text.setTextScaleX(room / full);
            text(s, x, y, style, color, align);
            text.setTextScaleX(1);
            return;
        }
        if (width(s, style) > room) {
            int n = s.length();
            while (n > 1 && width(s.substring(0, n) + "\u2026", style) > room) n--;
            s = s.substring(0, n).trim() + "\u2026";
        }
        text(s, x, y, style, color, align);
    }

    List<String> wrap(String body, float room, int style) {
        List<String> out = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : body.split(" ")) {
            if (row.length() > 0 && width(row + " " + word, style) > room) { out.add(row.toString()); row.setLength(0); }
            if (row.length() > 0) row.append(' ');
            row.append(word);
        }
        out.add(row.toString());
        return out;
    }

    static float lineHeight(int style) { return Math.round(SIZE[style] * 1.43f); }

    /** Wrapped text from the top edge y. Returns the y below it. */
    float paragraph(String body, float x, float y, float room, int style, int color) {
        float h = lineHeight(style);
        for (String s : wrap(body, room, style)) { text(s, x, y + h / 2, style, color, LEFT); y += h; }
        return y;
    }

    // ---- buttons ----

    /** Usual heights: 40, or 32 where space is short. The touch box is always at least 44 high. */
    void button(int id, int a, float l, float t, float r, float b, String label, String icon, int kind, boolean enabled) {
        button(id, a, 0, l, t, r, b, label, icon, kind, enabled);
    }

    void button(int id, int a, int b2, float l, float t, float r, float b, String label, String icon, int kind, boolean enabled) {
        boolean down = enabled && hot(id, a, b2);
        int back = kind == FILLED ? k.primary : kind == TONAL ? k.second : 0, ink = kind == FILLED ? k.onPrimary : kind == TONAL ? k.onSecond : k.primary;
        if (!enabled) { back = kind < OUTLINED ? Look.mix(k.surface, k.on, 0.12f) : 0; ink = Look.mix(k.surface, k.on, 0.38f); }
        if (down) back = back == 0 ? Look.mix(k.surface, ink, 0.12f) : Look.mix(back, ink, 0.12f);
        float radius = down ? 8 : 100;
        if (back != 0) round(l, t, r, b, radius, back);
        if (kind == OUTLINED) outline(l, t, r, b, radius, k.line, 1);
        label(l, t, r, b, label, icon, ink, b - t >= 38 ? LABEL : SMALL);
        if (enabled) grown(id, a, b2, l, t, r, b);
    }

    private void label(float l, float t, float r, float b, String label, String icon, int ink, int style) {
        float cy = (t + b) / 2, size = b - t >= 38 ? 20 : 18;
        if (label == null) { icon(icon, (l + r) / 2, cy, size, ink); return; }
        float pad = 10, room = r - l - pad * 2 - (icon == null ? 0 : size + 6), w = Math.min(width(label, style), room);
        float x = (l + r) / 2 - (w + (icon == null ? 0 : size + 6)) / 2;
        if (icon != null) { icon(icon, x + size / 2, cy, size, ink); x += size + 6; }
        text(label, x, cy, style, ink, LEFT, room + 1);
    }

    /** Registers a tap box grown to a comfortable 44 dp height. */
    private Hit grown(int id, int a, int b2, float l, float t, float r, float b) {
        float y = Math.max(0, (44 - (b - t)) / 2), x = Math.max(0, (44 - (r - l)) / 2);
        return hit(id, a, b2, l - x, t - y, r + x, b + y);
    }

    /** Places on the page that {@link Tour} can point at, by name. */
    final java.util.Map<String, float[]> spots = new java.util.HashMap<>();

    void spot(String name, float l, float t, float r, float b) { spots.put(name, new float[]{l, t, r, b}); }

    /** Round icon button, 40 across. on: selected look. */
    void iconButton(int id, int a, float cx, float cy, String icon, boolean on, boolean enabled) {
        boolean down = hot(id, a, 0);
        if (on || down) round(cx - 20, cy - 20, cx + 20, cy + 20, down ? 10 : 20, on ? k.second : k.high);
        icon(icon, cx, cy, 22, !enabled ? Look.mix(k.surface, k.on, 0.3f) : on ? k.onSecond : k.soft);
        if (enabled) hit(id, a, 0, cx - 22, cy - 22, cx + 22, cy + 22);
    }

    /** Chip, 32 high, as wide as its text. Returns the x where the next one starts. */
    float chip(int id, int a, float x, float t, String label, String icon, boolean on) {
        float w = width(label, SMALL) + 24 + (icon == null ? 0 : 22);
        boolean down = hot(id, a, 0);
        if (on || down) round(x, t, x + w, t + 32, 8, on ? k.second : k.high);
        if (!on) outline(x, t, x + w, t + 32, 8, k.line, 1);
        if (icon != null) icon(icon, x + 19, t + 16, 17, on ? k.onSecond : k.soft);
        text(label, x + (icon == null ? 12 : 32), t + 16, SMALL, on ? k.onSecond : k.soft, LEFT);
        hit(id, a, 0, x - 2, t - 6, x + w + 2, t + 38);
        return x + w + 8;
    }

    float chipWidth(String label, String icon) { return width(label, SMALL) + 24 + (icon == null ? 0 : 22); }

    /** Connected buttons: one of several is chosen. a is the index. 36 high. */
    void segments(int id, float l, float t, float r, String[] labels, int chosen) {
        float w = (r - l - 2 * (labels.length - 1)) / labels.length;
        for (int i = 0; i < labels.length; i++) {
            float x = l + i * (w + 2);
            boolean on = i == chosen;
            piece(x, t, x + w, t + 36, i == 0 || on ? 18 : 6, i == labels.length - 1 || on ? 18 : 6, on ? k.second : hot(id, i, 0) ? k.highest : k.container);
            text(labels[i], x + w / 2, t + 18, SMALL, on ? k.onSecond : k.soft, CENTRE, w - 8);
            hit(id, i, 0, x, t - 4, x + w, t + 40);
        }
    }

    /** Box with different corners left and right. */
    void piece(float l, float t, float r, float b, float left, float right, int color) {
        path.rewind();
        box.set(l, t, r, b);
        path.addRoundRect(box, new float[]{left, left, right, right, right, right, left, left}, Path.Direction.CW);
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    /** Box with rounded top corners, for sheets. */
    void sheet(float l, float t, float r, float b, float radius, int color) {
        path.rewind();
        box.set(l, t, r, b);
        path.addRoundRect(box, new float[]{radius, radius, radius, radius, 0, 0, 0, 0}, Path.Direction.CW);
        fill.setColor(color);
        c.drawPath(path, fill);
    }

    /** List row, 56 high (or 48 without a second line). Returns the y below it. */
    float row(int id, int a, float l, float t, float r, String icon, String title, String more, String end, boolean on) {
        float h = more == null ? 48 : 58, x = l + 16;
        if (on) round(l + 4, t + 2, r - 4, t + h - 2, 16, k.second);
        else if (hot(id, a, 0)) round(l + 4, t + 2, r - 4, t + h - 2, 16, k.high);
        if (icon != null) { icon(icon, x + 12, t + h / 2, 22, on ? k.onSecond : k.soft); x += 40; }
        float room = r - 16 - x - (end == null ? 0 : width(end, SMALL) + 12);
        text(title, x, more == null ? t + h / 2 : t + 20, BODY, on ? k.onSecond : k.on, LEFT, room);
        if (more != null) text(more, x, t + 39, NOTE, on ? k.onSecond : k.faint, LEFT, room);
        if (end != null) text(end, r - 16, t + h / 2, SMALL, on ? k.onSecond : k.soft, RIGHT);
        hit(id, a, 0, l, t, r, t + h);
        return t + h;
    }

    void toggle(int id, int a, float r, float cy, boolean on) {
        float l = r - 44;
        round(l, cy - 13, r, cy + 13, 13, on ? k.primary : k.highest);
        if (!on) outline(l, cy - 13, r, cy + 13, 13, k.faint, 1.5f);
        dot(on ? r - 13 : l + 13, cy, on ? 9 : 6.5f, on ? k.onPrimary : k.faint);
        hit(id, a, 0, l - 8, cy - 22, r + 8, cy + 22);
    }

    // ---- values: drawing only. Use StudioView.knob, slider and fader for track controls ----

    /** Sideways slider. v and rest 0 to 1; the coloured part runs from rest to v. */
    void track(float l, float cy, float r, float v, float rest, int color, boolean hot) {
        float x = l + 2 + (r - l - 4) * v, z = l + 2 + (r - l - 4) * rest, h = 3;
        round(l, cy - h, Math.max(l, x - 5), cy + h, 3, k.highest);
        round(Math.min(r, x + 5), cy - h, r, cy + h, 3, k.highest);
        if (z < x - 5) round(z, cy - h, x - 5, cy + h, 3, color);
        else if (z > x + 5) round(x + 5, cy - h, z, cy + h, 3, color);
        round(x - (hot ? 1 : 2), cy - 10, x + (hot ? 1 : 2), cy + 10, 2, color);
    }

    /** Upright fader. */
    void column(float cx, float t, float b, float v, float rest, int color, boolean hot) {
        float y = b - 2 - (b - t - 4) * v, z = b - 2 - (b - t - 4) * rest, h = 3;
        round(cx - h, t, cx + h, Math.max(t, y - 5), 3, k.highest);
        round(cx - h, Math.min(b, y + 5), cx + h, b, 3, k.highest);
        if (z > y + 5) round(cx - h, y + 5, cx + h, z, 3, color);
        else if (z < y - 5) round(cx - h, z, cx + h, y - 5, 3, color);
        round(cx - 10, y - (hot ? 1 : 2), cx + 10, y + (hot ? 1 : 2), 2, color);
    }

    /** Round control with an open bottom. low, up: how far modulation reaches, or equal for none. */
    void dial(float cx, float cy, float radius, float v, float rest, float low, float up, int color, boolean hot) {
        float w = Math.max(2.5f, radius * 0.17f);
        stroke.setStrokeCap(Paint.Cap.BUTT);
        stroke.setStrokeWidth(w);
        box.set(cx - radius + w / 2, cy - radius + w / 2, cx + radius - w / 2, cy + radius - w / 2);
        stroke.setColor(k.highest);
        c.drawArc(box, 135, 270, false, stroke);
        stroke.setColor(color);
        float a = Math.min(v, rest), z = Math.max(v, rest);
        if (z - a > 0.004f) c.drawArc(box, 135 + 270 * a, 270 * (z - a), false, stroke);
        if (up - low > 0.004f) {
            float o = w / 2 + 2.2f;
            box.set(cx - radius - o + w / 2, cy - radius - o + w / 2, cx + radius + o - w / 2, cy + radius + o - w / 2);
            stroke.setStrokeWidth(1.6f);
            stroke.setColor(Look.fade(color, 0.7f));
            c.drawArc(box, 135 + 270 * Math.max(0, low), 270 * (Math.min(1, up) - Math.max(0, low)), false, stroke);
        }
        stroke.setStrokeCap(Paint.Cap.ROUND);
        double q = Math.toRadians(135 + 270 * v);
        float x = (float) Math.cos(q), y = (float) Math.sin(q);
        rule(cx + x * radius * 0.30f, cy + y * radius * 0.30f, cx + x * (radius - w - 1.5f), cy + y * (radius - w - 1.5f), hot ? k.on : k.soft, 2);
    }

    /** Section heading, 14 dp medium. Returns the y below it. */
    float heading(String s, float l, float t) { text(s, l, t + 12, SUBHEAD, k.soft, LEFT); return t + 28; }
}
