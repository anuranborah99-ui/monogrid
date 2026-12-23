package app.monogrid;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Material 3 look: colours grown from one seed, text styles, buttons, sliders and the guide's face. */
final class Look {
    static final int REGULAR = 0, MEDIUM = 1, BOLD = 2;
    static final int FILLED = 0, TONAL = 1, OUTLINED = 2, PLAIN = 3;
    static final int LEFT = 0, CENTRE = 1, RIGHT = 2;

    /** One colour per track, used wherever that sound appears. */
    static final int[] INKS = {0xFF8AB4F8, 0xFFC9A0FF, 0xFFFF8FC8, 0xFFFFD166, 0xFFFFA36B, 0xFF7FE0A3, 0xFF5FD9E3, 0xFFFF8F87};

    /** One design unit in pixels, about one dp on a phone. */
    float u;
    int seed, surface, card, high, highest, outline, on, soft, faint, primary, onPrimary, container;

    final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
    private final Typeface[] faces = {Typeface.create("sans-serif", Typeface.NORMAL),
        Typeface.create("sans-serif-medium", Typeface.NORMAL), Typeface.create(Typeface.SANS_SERIF, 700, false)};
    final Path path = new Path();
    private final RectF box = new RectF();

    Look() {
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeCap(Paint.Cap.ROUND);
        line.setStrokeJoin(Paint.Join.ROUND);
    }

    void colours(int seed) {
        this.seed = seed;
        int base = 0xFF101116;
        surface = mix(base, seed, 0.035f);
        card = mix(base, seed, 0.085f);
        high = mix(base, seed, 0.145f);
        highest = mix(base, seed, 0.21f);
        outline = mix(base, seed, 0.36f);
        container = mix(base, seed, 0.32f);
        on = mix(0xFFF3F3F8, seed, 0.06f);
        soft = mix(on, surface, 0.30f);
        faint = mix(on, surface, 0.58f);
        primary = seed;
        onPrimary = mix(0xFF0C0D12, seed, 0.08f);
    }

    static int mix(int a, int b, float f) {
        f = Math.max(0, Math.min(1, f));
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * f),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * f),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * f));
    }

    /** "OPEN HAT" to "Open hat". Names with a digit stay as they are. */
    static String nice(String s) {
        return s.length() < 3 ? s : s.charAt(0) + s.substring(1).toLowerCase(Locale.US);
    }

    void box(Canvas c, float l, float t, float r, float b, float radius, int color) {
        fill.setColor(color);
        box.set(l, t, r, b);
        float q = Math.min(radius * u, Math.min(r - l, b - t) / 2);
        c.drawRoundRect(box, q, q, fill);
    }

    void frame(Canvas c, float l, float t, float r, float b, float radius, int color, float width) {
        line.setColor(color);
        line.setStrokeWidth(width * u);
        float h = width * u / 2;
        box.set(l + h, t + h, r - h, b - h);
        float q = Math.max(0, Math.min(radius * u, Math.min(r - l, b - t) / 2) - h);
        c.drawRoundRect(box, q, q, line);
    }

    float width(String s, float size, int weight) {
        text.setTypeface(faces[weight]);
        text.setTextSize(size * u);
        return text.measureText(s);
    }

    /** One line, vertically centred on y. */
    void print(Canvas c, String s, float x, float y, float size, int weight, int color, int align) {
        float w = width(s, size, weight);
        text.setColor(color);
        c.drawText(s, align == LEFT ? x : align == CENTRE ? x - w / 2 : x - w, y + size * u * 0.355f, text);
    }

    /** Like print, but shrinks and then shortens text that does not fit. */
    void fit(Canvas c, String s, float x, float y, float size, int weight, int color, int align, float room) {
        float w = width(s, size, weight);
        if (w > room) size = Math.max(size * 0.8f, size * room / w);
        while (s.length() > 2 && width(s, size, weight) > room) s = s.substring(0, s.length() - 2).trim() + "\u2026";
        print(c, s, x, y, size, weight, color, align);
    }

    List<String> wrap(String body, float room, float size) {
        List<String> out = new ArrayList<>();
        StringBuilder row = new StringBuilder();
        for (String word : body.split(" ")) {
            if (row.length() > 0 && width(row + " " + word, size, REGULAR) > room) { out.add(row.toString()); row.setLength(0); }
            if (row.length() > 0) row.append(' ');
            row.append(word);
        }
        out.add(row.toString());
        return out;
    }

    /** A button. The corners tighten while it is pressed or selected. */
    void button(Canvas c, float l, float t, float r, float b, String label, String icon, int style, boolean down, boolean enabled) {
        int back = style == FILLED ? primary : style == TONAL ? container : high, ink = style == FILLED ? onPrimary : on;
        if (!enabled) { back = card; ink = mix(on, surface, 0.68f); }
        else if (down) back = mix(back, 0xFFFFFFFF, 0.16f);
        float radius = down ? 10 : style == FILLED ? 14 : 100;
        if (style == OUTLINED) {
            if (down) box(c, l, t, r, b, radius, highest);
            frame(c, l, t, r, b, radius, enabled ? outline : highest, 1);
        } else if (style != PLAIN || down) box(c, l, t, r, b, radius, back);
        float cy = (t + b) / 2, room = r - l - 14 * u;
        if (icon == null) { fit(c, label, (l + r) / 2, cy, 13, MEDIUM, ink, CENTRE, room); return; }
        float is = Math.min(19 * u, (b - t) * 0.62f);
        if (label == null) { Icons.draw(c, icon, (l + r) / 2, cy, Math.min(22 * u, (b - t) * 0.6f), ink); return; }
        float w = Math.min(width(label, 13, MEDIUM), room - is - 6 * u), x = (l + r) / 2 - (w + is + 6 * u) / 2;
        Icons.draw(c, icon, x + is / 2, cy, is, ink);
        fit(c, label, x + is + 6 * u, cy, 13, MEDIUM, ink, LEFT, room - is - 6 * u);
    }

    /** Upright slider: a thick track, a gap and a handle. from: where the filled part starts, 0 to 1. */
    void fader(Canvas c, float cx, float t, float b, float w, float v, float from, int color, boolean hot) {
        float y = b - (b - t) * v, y0 = b - (b - t) * from, gap = 4.5f * u, wide = w * (hot ? 0.62f : 0.5f);
        box(c, cx - w / 2, t, cx + w / 2, Math.max(t, y - gap), 6, highest);
        box(c, cx - w / 2, Math.min(b, y + gap), cx + w / 2, b, 6, highest);
        float top = Math.min(y, y0), low = Math.max(y, y0);
        if (y0 > y) top += gap; else low -= gap;
        if (low - top > u) box(c, cx - w / 2, top, cx + w / 2, low, 6, color);
        box(c, cx - wide - 2 * u, y - (hot ? 1.5f : 2) * u, cx + wide + 2 * u, y + (hot ? 1.5f : 2) * u, 3, mix(color, 0xFFFFFFFF, 0.35f));
    }

    /** The same slider on its side. */
    void slider(Canvas c, float l, float cy, float r, float h, float v, float from, int color, boolean hot) {
        float x = l + (r - l) * v, x0 = l + (r - l) * from, gap = 4.5f * u, tall = h * 0.5f + 5 * u;
        box(c, l, cy - h / 2, Math.max(l, x - gap), cy + h / 2, 7, highest);
        box(c, Math.min(r, x + gap), cy - h / 2, r, cy + h / 2, 7, highest);
        float a = Math.min(x, x0), z = Math.max(x, x0);
        if (x0 < x) z -= gap; else a += gap;
        if (z - a > u) box(c, a, cy - h / 2, z, cy + h / 2, 7, color);
        box(c, x - (hot ? 1.5f : 2) * u, cy - tall, x + (hot ? 1.5f : 2) * u, cy + tall, 3, mix(color, 0xFFFFFFFF, 0.35f));
    }

    /** Round control with an open bottom. */
    void knob(Canvas c, float cx, float cy, float radius, float v, int color, boolean hot) {
        float w = (hot ? 9 : 7) * u;
        box.set(cx - radius + w / 2, cy - radius + w / 2, cx + radius - w / 2, cy + radius - w / 2);
        line.setStrokeWidth(w);
        line.setColor(highest);
        c.drawArc(box, 135, 270, false, line);
        line.setColor(color);
        c.drawArc(box, 135, Math.max(0.5f, 270 * v), false, line);
        double a = Math.toRadians(135 + 270 * v);
        fill.setColor(0xFFFFFFFF);
        c.drawCircle(cx + (float) Math.cos(a) * (radius - w / 2), cy + (float) Math.sin(a) * (radius - w / 2), w * 0.3f, fill);
    }

    /** A closed soft shape: a circle with n waves of the given depth. */
    void cookie(float cx, float cy, float radius, int n, float depth, float turn) {
        path.rewind();
        for (int i = 0; i <= 90; i++) {
            double a = Math.PI * 2 * i / 90;
            float q = radius * (1 + depth * (float) Math.cos(n * a + turn * n));
            float x = cx + (float) Math.sin(a) * q, y = cy - (float) Math.cos(a) * q;
            if (i == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        path.close();
    }

    /** Tick, the guide: a soft shape with two eyes that squashes on the beat. */
    void tick(Canvas c, float cx, float cy, float size, float squash, float turn, boolean blink, boolean happy) {
        c.save();
        c.translate(cx, cy + size / 2);
        c.scale(1 + squash * 0.6f, 1 - squash);
        c.translate(0, -size / 2);
        cookie(0, 0, size * 0.44f, 9, 0.075f, turn);
        fill.setColor(primary);
        c.drawPath(path, fill);
        fill.setColor(onPrimary);
        line.setColor(onPrimary);
        line.setStrokeWidth(size * 0.055f);
        for (int k = -1; k <= 1; k += 2) {
            float x = k * size * 0.14f, y = -size * 0.05f;
            if (blink) c.drawLine(x - size * 0.05f, y, x + size * 0.05f, y, line);
            else {
                box.set(x - size * 0.05f, y - size * 0.085f, x + size * 0.05f, y + size * 0.085f);
                c.drawOval(box, fill);
            }
        }
        float w = size * (happy ? 0.12f : 0.07f);
        box.set(-w, size * 0.02f, w, size * (happy ? 0.2f : 0.14f));
        c.drawArc(box, 20, 140, false, line);
        c.restore();
    }
}
