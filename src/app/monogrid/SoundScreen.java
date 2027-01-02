package app.monogrid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import org.json.JSONException;

/** The sound of the selected track: a first page for everybody, and the whole synth one tap further. */
final class SoundScreen extends Screen {
    static final int SIMPLE = 0, OSC = 1, FILTER = 2, ENV = 3, LFO = 4, MATRIX = 5, EFFECTS = 6, PADS = 7;
    private static final String[] NAMES = {"Simple", "Oscillators", "Filter", "Envelopes", "LFOs", "Matrix", "Effects", "Pads"};
    private static final int[] SYNTH = {SIMPLE, OSC, FILTER, ENV, LFO, MATRIX, EFFECTS}, DRUM = {PADS, EFFECTS, LFO, MATRIX};

    // Touch ids.
    static final int T_NAME = 2, T_STEP_SOUND = 3, T_SAVE = 4, T_DICE = 5, T_TAB = 6, T_KEY = 7, T_STEP = 8, T_GO = 9, T_PICK = 10, T_WAVES = 11,
            G_TABLE = 12, G_FILTER = 13, G_ENV = 14, G_LFO = 15, T_SHAPE = 16, T_GRID = 17, T_PRESET = 18, T_DRAW = 19, T_RECORD = 60, W_ADD = 20, W_SOURCE = 21, W_TARGET = 22,
            W_AMOUNT = 23, W_REMOVE = 24, X_OPEN = 25, X_GRIP = 26, X_MOVE = 27, P_PAD = 28, P_CHOOSE = 29, P_STEP = 30, W_TRY = 31, T_OCTAVE = 32;

    private int tab = SIMPLE, drumTab = PADS;
    int osc, filter, env, lfo, pad, open = -1;
    /** Points per cycle that the finger sets together when drawing an LFO: one of GRIDS. */
    private int grid = 3;
    private static final int[] GRIDS = {4, 8, 16, 32};
    private static final String[] PRESETS = {"Ramp", "Triangle", "Steps", "Pump", "Gallop", "Random"};

    private Ui u;
    private Project.Track k;
    private float[] p;
    private int t, color;
    private boolean split;
    /** The keys of the synth: how many octaves away from the usual place. */
    private int octave;
    /** Content height of each tab in the frame before. */
    private final float[] tall = new float[NAMES.length];
    private Ui.Scroll page;
    private final float[] table = new float[4], curve = new float[4], shape = new float[4], strip = new float[4];
    private boolean rolling;
    /** Switches of the effects in the frame before, to open the one just switched on. */
    private int wasOn = -1, wasTrack = -1;

    private int tabSeen = -1;

    /** The open tab. Fingers on two places can leave a tab open that the other kind of track has. */
    private int tab() {
        for (int i : k.drums() ? DRUM : SYNTH) if (i == (k.drums() ? drumTab : tab)) return i;
        return k.drums() ? PADS : SIMPLE;
    }

    private void ready() { u = v.u; t = v.track; k = v.track(); p = k.p; }

    /** The factory sound before or after this one. */
    void step(int by) { ready(); tap(T_STEP_SOUND, by, 0, 0, 0); }

    void show(int which) {
        if (v.track().drums()) drumTab = which; else tab = which;
        v.invalidate();
    }

    // ---- frame ----

    @Override void draw(Ui ui, float l, float top, float r, float b) {
        u = ui;
        t = v.track;
        k = v.track();
        p = k.p;
        color = u.k.track(t);
        effectsSwitched();
        split = r - l >= 560 && r - l > (b - top) * 1.2f && (r - l >= 640 || b - top < 330);
        int now = tab();
        boolean grown = now == OSC && (split ? r - l >= 860 && b - top > 420 : r - l >= 620);
        if (split) {
            header(l + 16, top, l + 16 + Math.min(330, (r - l) * 0.46f));
            tabs(l + 24 + Math.min(330, (r - l) * 0.46f), top, r);
            top += 48;
        } else {
            header(l + 16, top, r - 16);
            tabs(l, top + 50, r);
            top += 92;
        }
        float w = r - l;
        if (split && !grown) {
            float mid = l + Math.max(262, Math.min(560, w * 0.44f)), foot = now == PADS ? b - 8 : b - 48;
            if (now != PADS) keys(l + 16, b - 44, mid - 8, 38);
            side(now, l + 16, top + 4, mid - 8, foot);
            l = mid - 8;
        } else if (now != PADS) {
            float e = Math.min(r - 16, l + 16 + 900);
            if (b - top > 340) { // room for real keys
                bigKeys(l + 16, b - 70, e);
                b -= 76;
            } else {
                keys(l + 16, b - 42, e, 38);
                b -= 48;
            }
        }
        String name = "sound " + now + (split ? "w" : "") + (now == EFFECTS && split ? open : "");
        page = u.scroll(name, l, top, r, b, r - l, tall[now], -1);
        float cl = l + 16, cr = r - 16, y = top + 4 - page.y;
        if (!grown && cr - cl > 720) { cl = (cl + cr) / 2 - 360; cr = cl + 720; }
        float end = grown ? grown(cl, y, cr) : content(now, cl, y, cr);
        u.endScroll();
        end = end - y + 12;
        if (Math.abs(end - tall[now]) > 0.5f) { tall[now] = end; v.postInvalidateOnAnimation(); }
        if (rolling) v.postInvalidateOnAnimation();
    }

    private void header(float l, float top, float r) {
        float cy = top + 24;
        // Sound, with one step back and on.
        u.spot("name", l - 6, top, r + 6, top + 48);
        float x = l, e = r - 76;
        u.round(x, cy - 20, e, cy + 20, 12, u.hot(T_NAME, 0, 0) ? u.k.highest : u.k.high);
        String name = k.patch.isEmpty() ? "Choose a sound" : k.patch;
        int i = factory();
        String more = k.drums() ? i >= 0 ? "Drum kit" : "Own kit" : i >= 0 ? Patches.CATEGORY[i] : "Own sound";
        float mid = (x + e) / 2, room = e - x - 60;
        u.text(name, mid, cy - 7, Ui.SUBHEAD, u.k.on, Ui.CENTRE, room);
        u.text(more, mid, cy + 10, Ui.TINY, u.k.faint, Ui.CENTRE, room);
        u.hit(T_NAME, 0, 0, x + 30, top, e - 30, top + 48);
        u.icon("left", x + 15, cy, 18, u.k.soft);
        u.icon("right", e - 15, cy, 18, u.k.soft);
        u.hit(T_STEP_SOUND, -1, 0, x - 4, top, x + 30, top + 48);
        u.hit(T_STEP_SOUND, 1, 0, e - 30, top, e, top + 48);
        small("dice", T_DICE, 0, r - 54, cy, !rolling);
        small("save", T_SAVE, 0, r - 16, cy, true);
    }

    private void small(String icon, int id, int a, float cx, float cy, boolean on) {
        if (u.hot(id, a, 0)) u.round(cx - 18, cy - 18, cx + 18, cy + 18, 10, u.k.high);
        u.icon(icon, cx, cy, 21, on ? u.k.soft : Look.mix(u.k.surface, u.k.on, 0.3f));
        if (on) u.hit(id, a, 0, cx - 19, cy - 24, cx + 19, cy + 24);
    }

    private int factory() {
        String[] n = k.drums() ? Drums.KITS : Patches.NAMES;
        for (int i = 0; i < n.length; i++) if (n[i].equals(k.patch)) return i;
        return -1;
    }

    private void tabs(float l, float top, float r) {
        int[] all = k.drums() ? DRUM : SYNTH;
        float w = 24;
        for (int i : all) w += u.width(NAMES[i], Ui.SMALL) + 22;
        u.spot("tabs", l + 4, top, r - 4, top + 44);
        Ui.Scroll s = u.scroll(k.drums() ? "drum tabs" : "sound tabs", l, top, r, top + 46, w, 46, -1);
        float at = l + (split ? 4 : 12), cy = top + (split ? 24 : 21);
        if (tabSeen != tab()) { // bring the chosen one into sight
            tabSeen = tab();
            float q = 0;
            for (int i : all) { if (i == tabSeen) s.to(Math.max(Math.min(s.x, q - 24), q + u.width(NAMES[i], Ui.SMALL) + 80 - (r - l)), 0); q += u.width(NAMES[i], Ui.SMALL) + 22; }
        }
        float x = at - s.x;
        for (int i : all) {
            float n = u.width(NAMES[i], Ui.SMALL) + 20;
            boolean on = i == tab();
            if (on || u.hot(T_TAB, i, 0)) u.round(x, cy - 16, x + n, cy + 16, 16, on ? u.k.second : u.k.high);
            u.text(NAMES[i], x + n / 2, cy, Ui.SMALL, on ? u.k.onSecond : u.k.soft, Ui.CENTRE);
            u.hit(T_TAB, i, 0, x, top, x + n + 2, top + 46);
            x += n + 2;
        }
        u.endScroll();
    }

    /** Eight notes of the song's scale, or the eight pads, to hear the sound at any time. */
    private void keys(float l, float top, float r, float h) {
        strip[0] = l; strip[1] = top; strip[2] = r; strip[3] = top + h;
        float w = (r - l - 7 * 4) / 8;
        for (int i = 0; i < 8; i++) {
            float x = l + i * (w + 4);
            boolean down = false;
            for (int f : held) down |= f == i;
            int back = down ? color : u.k.high;
            if (k.drums()) {
                back = Look.mix(u.k.high, color, Math.min(1, v.s.engine.padPeaks(t)[i] * 1.6f));
                u.round(x, top, x + w, top + 38, 10, back);
                u.icon(Drums.picture(sound(i)), x + w / 2, top + 19, 20, down ? u.k.onTrack(t) : u.k.soft);
                continue;
            }
            int note = key(v, i);
            if (!down) back = u.k.tint(u.k.surface, t, note % 12 == v.project().key ? 1 : 0.5f);
            u.round(x, top, x + w, top + h, 10, back);
            u.text(Theory.KEYS[note % 12], x + w / 2, top + h / 2, Ui.SMALL, down ? u.k.onTrack(t) : note % 12 == v.project().key ? u.k.onTrackBox(t) : u.k.soft, Ui.CENTRE);
        }
        u.dragArea(T_KEY, 0, 0, l, top - 4, r, top + h + 4);
        u.spot("play", l, top - 2, r, top + h + 2);
    }

    /** The keys with two buttons for lower and higher. */
    private void bigKeys(float l, float top, float r) {
        if (k.drums()) { keys(l, top, r, 38); return; }
        keys(l + 40, top, r - 40, 64);
        for (int d = -1; d <= 1; d += 2) {
            float x = d < 0 ? l : r - 34;
            boolean can = Math.abs(octave + d) <= 2;
            u.round(x, top, x + 34, top + 64, 10, u.hot(T_OCTAVE, d, 0) ? u.k.highest : u.k.high);
            u.icon(d < 0 ? "minus" : "plus", x + 17, top + 22, 16, can ? u.k.on : u.k.faint);
            u.text("Octave", x + 17, top + 46, Ui.TINY, can ? u.k.soft : u.k.faint, Ui.CENTRE, 34);
            if (can) u.hit(T_OCTAVE, d, 0, x - 6, top - 3, x + 37, top + 67);
        }
    }

    /** What stands still on the left in a wide window. */
    private void side(int now, float l, float top, float r, float b) {
        float h = b - top;
        switch (now) {
            case SIMPLE: { float s = Math.min(h, 214); signal(l, top, r, top + s); if (h > 330) wiresShort(l, top + s + 12, r); break; }
            case OSC: tableView(osc, l, top, r, Math.min(b - 44, top + 330), true); v.slider(t, at(osc, Params.O_FRAME), l + 4, Math.min(b - 44, top + 330) + 2, r - 4); break;
            case FILTER: filterView(l, top, r, Math.min(b, top + 360)); break;
            case ENV: envView(l, top, r, Math.min(b, top + 360)); break;
            case LFO: lfoView(l, top, r, Math.min(b, top + 360)); break;
            case MATRIX: matrixIntro(l, top, r); break;
            case EFFECTS: {
                Ui.Scroll s = u.scroll("effect rack", l, top, r, b, r - l, 8 * 52, -1);
                if (open < 0) open = k.order[0];
                for (int i = 0; i < 8; i++) effectRow(k.order[i], l, top + i * 52 - s.y, r, true);
                u.endScroll();
                break;
            }
            default: {
                float e = Math.min(b - 26, top + 174);
                pads(l, top, r, e);
                int i = factory();
                u.text(i >= 0 ? Drums.KIT_ABOUT[i] : "Tap a pad to hear and change it", l + 4, e + 15, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 8);
            }
        }
    }

    private float content(int now, float l, float y, float r) {
        switch (now) {
            case SIMPLE: return simple(l, y, r);
            case OSC: return oscillator(l, y, r);
            case FILTER: return filters(l, y, r);
            case ENV: return envelopes(l, y, r);
            case LFO: return lfos(l, y, r);
            case MATRIX: return matrix(l, y, r);
            case EFFECTS: return effects(l, y, r);
            default: return drums(l, y, r);
        }
    }

    // ---- pieces ----

    private void card(float l, float top, float r, float b) { u.round(l, top, r, b, 12, u.k.tint(u.k.surface, v.track, 0.2f)); }

    static int at(int osc, int slot) { return Params.OSC + osc * Params.OSC_SIZE + slot; }

    /** Dials in a row that wraps, 64 high each. labels null: their own names. Returns the y below. */
    private float knobs(float l, float top, float r, int[] list, String[] labels, int columns, float radius) {
        float w = (r - l) / columns;
        for (int i = 0; i < list.length; i++) {
            float cx = l + w * (i % columns + 0.5f), cy = top + i / columns * 66 + radius + 4;
            // The name may use the whole column. While moving, the dial shows its value there.
            v.knob(t, list[i], cx, cy, radius, "", color);
            if (!v.moving(t, list[i])) u.text(labels == null ? v.name(t, list[i]) : labels[i], cx, cy + radius + 10, Ui.TINY, u.k.soft, Ui.CENTRE, w - 2);
        }
        return top + (list.length + columns - 1) / columns * 66;
    }

    /** Whole number with minus and plus. The middle opens the list. 48 high. */
    private void stepper(int param, float l, float top, float r) {
        u.round(l, top, r, top + 48, 12, u.hot(-3, param, t) ? u.k.highest : u.k.high);
        float mid = (l + r) / 2;
        String s = v.text(t, param, p[param]);
        if (Params.LOW[param] < 0 && p[param] > 0) s = "+" + s;
        u.text(Params.NAME[param], mid, top + 14, Ui.TINY, u.k.faint, Ui.CENTRE, r - l - 12);
        u.text(s, mid, top + 32, Ui.LABEL, u.k.on, Ui.CENTRE);
        u.hit(-3, param, t, l, top, r, top + 48);
        for (int d = -1; d < 2; d += 2) {
            float x = d < 0 ? l + 18 : r - 18;
            boolean can = d < 0 ? p[param] > Params.LOW[param] : p[param] < Params.HIGH[param];
            u.icon(d < 0 ? "minus" : "plus", x, top + 32, 15, can ? u.k.soft : Look.mix(u.k.high, u.k.on, 0.25f));
            u.hit(T_STEP, param, d, x - 20, top, x + 20, top + 48);
        }
    }

    /** Value of a control now, with what macros and LFOs do to it. */
    private float live(int param) { return live(param, v.playing() || sounding()); }

    private float live(int param, boolean lfos) {
        float x = v.shown(t, param);
        for (Project.Mod m : k.mods) {
            if (m.target != param) continue;
            if (m.source >= Project.Mod.MACRO1 && m.source <= Project.Mod.MACRO4) x += m.amount * v.shown(t, Params.MACRO + m.source - Project.Mod.MACRO1);
            else if (m.source >= Project.Mod.LFO1 && m.source <= Project.Mod.LFO4) {
                int i = m.source - Project.Mod.LFO1;
                float a = v.s.engine.lfo(t, i);
                if (lfos) x += m.amount * (Math.round(p[Params.LFO + i * Params.LFO_SIZE]) == Params.DRAWN ? a : 2 * a - 1);
            }
        }
        return Math.max(0, Math.min(1, x));
    }

    private boolean sounding() { for (int f : held) if (f >= 0) return true; return false; }

    // ---- simple ----

    private float simple(float l, float y, float r) {
        int i = factory();
        String about = i >= 0 ? Patches.ABOUT[i] + "." : "Your own sound. Save it to find it again in every song.";
        y = u.paragraph(about.replace("..", "."), l + 4, y, r - l - 8, Ui.BODY, u.k.soft) + 8;
        card(l, y, r, y + 88);
        knobs(l + 8, y + 10, r - 8, new int[]{Params.MACRO, Params.MACRO + 1, Params.MACRO + 2, Params.MACRO + 3}, null, 4, 22);
        if (v.tips()) u.text("Start with these four", (l + r) / 2, y + 101, Ui.TINY, u.k.faint, Ui.CENTRE, r - l);
        y += 118;
        if (!split) {
            u.text("What this sound is made of", l + 4, y + 8, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
            y += 24;
            signal(l, y, r, y + 190);
            y += 198;
        }
        int e = Params.ENV, f = Params.FILTER;
        u.text("Everyday controls", l + 4, y + 8, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        y += 24;
        card(l, y, r, y + 204);
        knobs(l + 8, y + 10, r - 8, new int[]{f + Params.F_CUTOFF, f + Params.F_RESONANCE, e + Params.E_ATTACK, e + Params.E_RELEASE, Params.V_LEVEL, Params.V_GLIDE, Params.V_VELOCITY, Params.V_DRIFT},
                new String[]{"Cutoff", "Resonance", "Attack", "Release", "Level", "Glide", "Velocity", "Drift"}, 4, 19);
        float w = (r - l - 24 - 16) / 3, x = l + 12, z = y + 146;
        v.field(t, Params.V_MODE, x, z, x + w);
        stepper(Params.V_VOICES, x + w + 8, z, x + 2 * w + 8);
        stepper(Params.V_PITCH, x + 2 * w + 16, z, x + 3 * w + 16);
        y += 212;
        y = recording(l, y, r);
        if (!split) y = wiresShort(l, y, r);
        return y;
    }

    /** The road of the sound from left to right. Every box leads to its page. */
    private void signal(float l, float top, float r, float b) {
        card(l, top, r, b);
        float gap = 14, w = (r - l - 24 - 3 * gap) / 4, y = top + 24, h = b - 10 - y, mid = y + h / 2, x = l + 12;
        String[] heads = {"Oscillators", "Filter", "Loudness", "Effects"};
        int[] goes = {OSC, FILTER, ENV, EFFECTS};
        for (int i = 0; i < 4; i++) u.text(heads[i], x + i * (w + gap) + w / 2, top + 13, Ui.TINY, u.k.faint, Ui.CENTRE, w + gap - 4);
        int wire = Look.fade(color, 0.45f);
        float s = (h - 4 * 4) / 5, f = (h - 6) / 2;
        int on = 0;
        for (int i = 0; i < 5; i++) {
            float q = y + i * (s + 4), c = q + s / 2;
            boolean lit = i < 3 ? p[at(i, 0)] > 0.5f : p[i == 3 ? Params.SUB_LEVEL : Params.NOISE_LEVEL] > 0.005f;
            u.round(x, q, x + w, q + s, 8, lit ? u.k.highest : u.k.container);
            if (lit) {
                on++;
                elbow(x + w, c, x + w + gap, mid, wire);
                String n = i < 3 ? "" + "ABC".charAt(i) : i == 3 ? "Sub" : "Noise";
                u.text(n, x + 7, c, Ui.TINY, u.k.soft, Ui.LEFT);
                float from = x + 9 + u.width(n, Ui.TINY) + 4, to = x + w - 7;
                if (i < 3) SynthViews.small(u, warped(i, v.shown(t, at(i, Params.O_FRAME))), from, c - s * 0.32f, to, c + s * 0.32f, color, 1.5f);
                else SynthViews.small(u, i == 3 ? sub() : NOISE, from, c - s * 0.28f, to, c + s * 0.28f, color, 1.5f);
            } else u.text(i < 3 ? "ABC".charAt(i) + " off" : i == 3 ? "Sub off" : "Noise off", x + 7, c, Ui.TINY, Look.fade(u.k.faint, 0.7f), Ui.LEFT, w - 8);
            u.hit(T_GO, OSC, i, x, q - 2, x + w, q + s + 2);
        }
        x += w + gap;
        boolean two = p[Params.FILTER + Params.FILTER_SIZE] > 0.5f, side = two && p[Params.F_ROUTE] > 0.5f && p[Params.FILTER] > 0.5f;
        for (int i = 0; i < 2; i++) {
            float q = y + i * (f + 6);
            int a = Params.FILTER + i * Params.FILTER_SIZE;
            boolean lit = p[a] > 0.5f;
            u.round(x, q, x + w, q + f, 8, lit ? u.k.highest : u.k.container);
            if (lit) {
                float[] c = SynthViews.response(p, i, v.shown(t, a + 1), v.shown(t, a + 2), 30);
                u.clip(x, q, x + w, q + f);
                SynthViews.curve(u, c, x + 5, q + 15, x + w - 5, q + f + 5, color, 1.5f, 0.14f);
                u.unclip();
                u.text(Params.FILTERS[Math.round(p[a])], x + w / 2, q + 10, Ui.TINY, u.k.soft, Ui.CENTRE, w - 6);
            } else u.text((i + 1) + " off", x + w / 2, q + f / 2, Ui.TINY, Look.fade(u.k.faint, 0.7f), Ui.CENTRE);
            u.hit(T_GO, FILTER, i, x, q, x + w, q + f);
        }
        u.rule(x + w, mid, x + w + gap, mid, wire, 1.5f);
        x += w + gap;
        u.round(x, y, x + w, y + h, 8, u.k.highest);
        // Stretched so that even a short envelope fills the box.
        float full = (w - 12) * (w - 12) / Math.max(1, SynthViews.corners(p, 0, 0, 0, w - 12, 1)[4]);
        SynthViews.envelope(u, p, 0, x + 6, mid - h * 0.2f, x + 6 + full, mid + h * 0.2f, color, 1.5f, 0.14f);
        u.hit(T_GO, ENV, 0, x, y, x + w, y + h);
        u.rule(x + w, mid, x + w + gap, mid, wire, 1.5f);
        x += w + gap;
        List<Integer> fx = new ArrayList<>();
        for (int i : k.order) if (p[Params.fx(i, 0)] > 0.5f) fx.add(i);
        u.round(x, y, x + w, y + h, 8, fx.isEmpty() ? u.k.container : u.k.highest);
        int n = Math.min(fx.size(), (int) (h / 17));
        for (int i = 0; i < n; i++) {
            String name = i == n - 1 && fx.size() > n ? fx.size() - n + 1 + " more" : Params.FX_NAMES[fx.get(i)];
            u.text(name, x + w / 2, mid + (i - (n - 1) / 2f) * 18, Ui.TINY, u.k.soft, Ui.CENTRE, w - 6);
        }
        if (n == 0) u.text("None", x + w / 2, mid, Ui.TINY, u.k.faint, Ui.CENTRE);
        u.hit(T_GO, EFFECTS, 0, x, y, x + w, y + h);
    }

    private void elbow(float x0, float y0, float x1, float y1, int c) {
        u.path.rewind();
        u.path.moveTo(x0, y0);
        float m = (x0 + x1) / 2;
        u.path.cubicTo(m, y0, m, y1, x1, y1);
        u.stroke.setColor(c);
        u.stroke.setStrokeWidth(1.5f);
        u.c.drawPath(u.path, u.stroke);
    }

    private static final float[] NOISE = new float[40];
    static { Random r = new Random(5); for (int i = 0; i < NOISE.length; i++) NOISE[i] = r.nextFloat() * 2 - 1; }

    private float[] sub() {
        float[] y = new float[48];
        for (int i = 0; i < 48; i++) {
            float x = i / 47f;
            switch (Math.round(p[Params.SUB_SHAPE])) {
                case 1: y[i] = 2 * SynthViews.shape(1, x, null) - 1; break;
                case 2: y[i] = x < 0.5f ? 0.8f : -0.8f; break;
                case 3: y[i] = 1 - 2 * x; break;
                default: y[i] = (float) Math.sin(2 * Math.PI * x);
            }
        }
        return y;
    }

    /** The first few wires in words. */
    private float wiresShort(float l, float y, float r) {
        u.text("What keeps it moving", l + 4, y + 8, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        y += 24;
        int n = Math.min(4, k.mods.length);
        card(l, y, r, y + Math.max(1, n) * 30 + 14);
        if (n == 0) u.text("Nothing yet. Tap to connect an LFO or envelope", l + 12, y + 22, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 24);
        for (int i = 0; i < n; i++) {
            Project.Mod m = k.mods[i];
            float cy = y + 22 + i * 30;
            String from = source(m.source);
            u.text(from, l + 12, cy, Ui.NOTE, u.k.on, Ui.LEFT, (r - l) * 0.45f);
            float x = l + 12 + Math.min((r - l) * 0.45f, u.width(from, Ui.NOTE)) + 12;
            u.icon("right", x, cy, 13, u.k.faint);
            u.text(TargetSheet.name(m.target), x + 12, cy, Ui.NOTE, u.k.soft, Ui.LEFT, r - x - 80);
            u.text(amount(m), r - 12, cy, Ui.TINY, u.k.faint, Ui.RIGHT);
        }
        float b = y + Math.max(1, n) * 30 + 14;
        u.hit(T_GO, MATRIX, 0, l, y, r, b);
        if (k.mods.length > n) { u.text("and " + (k.mods.length - n) + " more in the matrix", l + 12, b + 10, Ui.TINY, u.k.faint, Ui.LEFT); b += 18; }
        return b + 4;
    }

    // ---- oscillators ----

    /** The wave an oscillator plays at a position, warp included. */
    private float[] warped(int o, float pos) {
        float[][] s = SynthViews.stack(Math.round(p[at(o, Params.O_TABLE)]));
        if (s == null) return null;
        int n = (o + 1) % Params.OSCS, w = Math.round(p[at(o, Params.O_WARP)]);
        boolean cross = w >= Params.W_FM && w <= Params.W_RING;
        float a = live(at(o, Params.O_AMOUNT));
        float[] y = between(s, pos);
        if (w == 0 || cross && p[at(n, 0)] < 0.5f) return y;
        float[][] q = cross ? SynthViews.stack(Math.round(p[at(n, Params.O_TABLE)])) : s;
        return SynthViews.warped(y, w, a, between(q, cross ? live(at(n, Params.O_FRAME)) : pos));
    }

    private static float[] between(float[][] s, float pos) {
        float x = Math.max(0, Math.min(1, pos)) * (s.length - 1);
        int a = Math.min(s.length - 2, (int) x);
        float[] y = new float[s[0].length];
        for (int i = 0; i < y.length; i++) y[i] = s[a][i] + (s[a + 1][i] - s[a][i]) * (x - a);
        return y;
    }

    private void tableView(int o, float l, float top, float r, float b, boolean hint) {
        if (o == osc || !hint) { table[0] = l; table[2] = r; }
        boolean on = p[at(o, 0)] > 0.5f;
        card(l, top, r, b);
        float pos = live(at(o, Params.O_FRAME));
        SynthViews.table(u, l + 12, top + 30, r - 12, b - 8, Math.round(p[at(o, Params.O_TABLE)]), pos, warped(o, pos), color, on);
        u.dragArea(G_TABLE, o, 0, l, top, r, b);
        String name = Wavetables.name(Math.round(p[at(o, Params.O_TABLE)]));
        float w = Math.min(u.width(name, Ui.SMALL), r - l - 150);
        u.round(l + 8, top + 7, l + 44 + w, top + 33, 8, u.hot(T_WAVES, o, 0) ? u.k.highest : u.k.high);
        u.text(name, l + 18, top + 20, Ui.SMALL, u.k.on, Ui.LEFT, w + 1);
        u.icon("down", l + 30 + w, top + 20, 14, u.k.soft);
        u.hit(T_WAVES, o, 0, l, top, l + 50 + w, top + 40);
        int warp = Math.round(p[at(o, Params.O_WARP)]);
        u.text(on ? warp > 0 ? Params.WARPS[warp] + " " + Math.round(p[at(o, Params.O_AMOUNT)] * 100) + "%" : hint && v.tips() ? "Drag sideways" : "" : "Off", r - 12, top + 20, Ui.TINY, u.k.faint, Ui.RIGHT);
    }

    private void letters(float l, float y, float r) {
        for (int i = 0; i < 3; i++) {
            float w = (r - 58 - l - 4) / 3, x = l + i * (w + 2);
            boolean on = i == osc, lit = p[at(i, 0)] > 0.5f;
            u.piece(x, y, x + w, y + 36, i == 0 || on ? 18 : 6, i == 2 || on ? 18 : 6, on ? u.k.second : u.k.container);
            u.text("" + "ABC".charAt(i), x + w / 2 + 6, y + 18, Ui.LABEL, on ? u.k.onSecond : lit ? u.k.soft : u.k.faint, Ui.CENTRE);
            if (lit) u.dot(x + w / 2 - 8, y + 18, 3, color); else { u.outline(x + w / 2 - 11, y + 15, x + w / 2 - 5, y + 21, 3, u.k.faint, 1.2f); }
            u.hit(T_PICK, i, 0, x, y - 4, x + w, y + 40);
        }
        v.toggle(t, at(osc, 0), r, y + 18);
    }

    private float oscillator(float l, float y, float r) {
        letters(l, y, r);
        y += 44;
        if (!split) {
            tableView(osc, l, y, r, y + 158, true);
            v.slider(t, at(osc, Params.O_FRAME), l + 4, y + 164, r - 4);
            y += 214;
        }
        y = voice(osc, l, y, r);
        return recording(l, below(l, y + 8, r, 0), r);
    }

    /** Everything about one oscillator except its picture and position. 252 high. */
    private float voice(int o, float l, float y, float r) {
        card(l, y, r, y + 252);
        float x = l + 10, e = r - 10, w = (e - x - 12) / 3, h = (e - x - 8) / 2;
        stepper(at(o, Params.O_OCTAVE), x, y + 10, x + w);
        stepper(at(o, Params.O_SEMI), x + w + 6, y + 10, x + 2 * w + 6);
        stepper(at(o, Params.O_UNISON), x + 2 * w + 12, y + 10, e);
        v.field(t, at(o, Params.O_WARP), x, y + 66, x + h);
        v.slider(t, at(o, Params.O_AMOUNT), x + h + 14, y + 68, e - 4);
        knobs(x - 4, y + 120, e + 4, new int[]{at(o, Params.O_LEVEL), at(o, Params.O_PAN), at(o, Params.O_FINE), at(o, Params.O_PHASE), at(o, Params.O_DETUNE), at(o, Params.O_BLEND), at(o, Params.O_WIDTH)},
                new String[]{"Level", "Pan", "Fine", "Phase", "Detune", "Blend", "Width"}, 4, 18);
        return y + 252;
    }

    /** Sub and noise: one under the other, or side by side. */
    private float below(float l, float y, float r, int which) {
        if (which != 2) {
            card(l, y, r, y + 78);
            u.text("Sub", l + 14, y + 20, Ui.SUBHEAD, p[Params.SUB_LEVEL] > 0.005f ? u.k.on : u.k.faint, Ui.LEFT);
            SynthViews.small(u, sub(), l + 14, y + 36, l + 48, y + 60, p[Params.SUB_LEVEL] > 0.005f ? color : u.k.faint, 1.6f);
            float w = (r - 10 - l - 128) / 2;
            knobs(l + 60, y + 8, l + 118, new int[]{Params.SUB_LEVEL}, new String[]{"Level"}, 1, 18);
            v.field(t, Params.SUB_SHAPE, l + 122, y + 15, l + 122 + w);
            stepper(Params.SUB_OCTAVE, l + 128 + w, y + 15, r - 10);
            y += 86;
            if (which == 1) return y;
        }
        card(l, y, r, y + 78);
        u.text("Noise", l + 14, y + 20, Ui.SUBHEAD, p[Params.NOISE_LEVEL] > 0.005f ? u.k.on : u.k.faint, Ui.LEFT);
        SynthViews.small(u, NOISE, l + 14, y + 38, l + 48, y + 58, p[Params.NOISE_LEVEL] > 0.005f ? color : u.k.faint, 1.3f);
        knobs(l + 60, y + 8, r - 10, new int[]{Params.NOISE_LEVEL, Params.NOISE_COLOUR, Params.NOISE_DECAY}, new String[]{"Level", "Colour", "Length"}, 3, 18);
        return y + 86;
    }

    /** All three oscillators at once, for tablets. */
    private float grown(float l, float y, float r) {
        int n = r - l >= 900 ? 3 : 2;
        float w = (r - l - (n - 1) * 12) / n;
        for (int o = 0; o < 3; o++) {
            float x = l + o % n * (w + 12), z = y + o / n * 528;
            u.text("Oscillator " + "ABC".charAt(o), x + 4, z + 18, Ui.SUBHEAD, p[at(o, 0)] > 0.5f ? u.k.on : u.k.faint, Ui.LEFT);
            v.toggle(t, at(o, 0), x + w, z + 18);
            tableView(o, x, z + 40, x + w, z + 208, false);
            v.slider(t, at(o, Params.O_FRAME), x + 4, z + 214, x + w - 4);
            voice(o, x, z + 264, x + w);
        }
        if (n == 2) { recording(l + w + 12, below(l + w + 12, y + 528 + 40, r, 0), r); return y + 1056; }
        float h = (r - l - 12) / 2;
        below(l, y + 528, l + h, 1);
        return recording(l, below(l + h + 12, y + 528, r, 2), r);
    }

    /** The recording this sound plays, or the two ways to one. */
    private float recording(float l, float y, float r) {
        int id = Samples.of(k);
        u.spot("recording", l, y, r, y + 78);
        card(l, y, r, y + (id > 0 ? 128 : 78));
        if (id == 0) {
            u.text("Recording", l + 14, y + 19, Ui.SUBHEAD, u.k.on, Ui.LEFT);
            String[] n = {"Record this sound", "Use a recording"};
            float x = l + 10;
            for (int i = 0; i < 2; i++) x = u.chip(T_RECORD, i, x, y + 37, n[i], i == 0 ? "mic" : "wave", false);
            return y + 86;
        }
        Library.Item it = v.s.library.find(id);
        u.text(it == null ? "Missing recording" : it.name, l + 14, y + 21, Ui.SUBHEAD, u.k.on, Ui.LEFT, r - l - 190);
        float x = r - 12 - u.chipWidth("Remove", null);
        u.chip(T_RECORD, 2, x, y + 6, "Remove", null, false);
        if (it != null) u.chip(T_RECORD, 3, x - 8 - u.chipWidth("Edit", null), y + 6, "Edit", null, false);
        float w = (r - l - 20) / 3;
        knobs(l + 10, y + 52, l + 10 + 2 * w, new int[]{Params.REC + Params.R_LEVEL, Params.REC + Params.R_START}, new String[]{"Level", "Start"}, 2, 18);
        stepper(Params.REC + Params.R_OCTAVE, l + 14 + 2 * w, y + 58, r - 10);
        return y + 136;
    }

    private void recording(int what) {
        int id = Samples.of(k);
        if (what == 0) { v.open(new RecordSheet(-1)); return; }
        if (what == 1) { choose(); return; }
        if (what == 2) {
            v.s.snapshot();
            v.setParam(t, Params.REC + Params.R_SOUND, 0);
            v.sayUndo("Recording removed");
        } else RecordSheet.edit(v, id);
    }

    /** Puts one of the recordings beside the oscillators. */
    private void choose() {
        final List<Library.Item> own = v.s.library.sounds();
        if (own.isEmpty()) { v.open(new RecordSheet(-1)); return; }
        String[] names = new String[own.size()], more = new String[names.length];
        for (int i = 0; i < names.length; i++) { names[i] = own.get(i).name; more[i] = RecordSheet.time(own.get(i).seconds); }
        final int track = t;
        v.choose("Which recording?", names, more, null, -1, new StudioView.Pick() {
            @Override public void picked(int i) {
                v.s.snapshot();
                v.setParam(track, Params.REC + Params.R_SOUND, own.get(i).id);
                v.s.prepare(v.project());
                v.s.work.execute(new Runnable() { @Override public void run() { v.post(new Runnable() { @Override public void run() { hear(v); } }); } });
                v.sayUndo("Added " + own.get(i).name);
            }
        });
    }

    // ---- filters ----

    private void filterView(float l, float top, float r, float b) {
        card(l, top, r, b);
        float x0 = curve[0] = l + 10, y0 = curve[1] = top + 12, x1 = curve[2] = r - 10, y1 = curve[3] = b - 20;
        int line = Look.fade(u.k.faint, 0.18f), n = Math.max(60, (int) ((x1 - x0) / 2.5f));
        for (double f = 100; f <= 10000; f *= 10) {
            float x = x0 + (x1 - x0) * Params.fromHz(f);
            u.rule(x, y0, x, y1, line, 1);
            u.text(f < 1000 ? "100 Hz" : f < 5000 ? "1 kHz" : "10 kHz", x, b - 9, Ui.TINY, u.k.faint, Ui.CENTRE);
        }
        float zero = y1 - (y1 - y0) * -SynthViews.LOW_DB / (SynthViews.HIGH_DB - SynthViews.LOW_DB);
        u.rule(x0, zero, x1, zero, line, 1);
        u.dragArea(G_FILTER, 0, 0, l, top, r, b);
        u.clip(l, top, r, b - 18);
        int o = 1 - filter, a = Params.FILTER + filter * Params.FILTER_SIZE, z = Params.FILTER + o * Params.FILTER_SIZE;
        boolean both = p[a] > 0.5f && p[z] > 0.5f;
        if (p[z] > 0.5f) SynthViews.curve(u, SynthViews.response(p, o, live(z + 1), live(z + 2), n), x0, y0, x1, y1, u.k.faint, 1.3f, 0);
        if (both) SynthViews.curve(u, SynthViews.response(p, 2, 0, 0, n), x0, y0, x1, y1, Look.fade(color, 0), 1, 0.12f);
        float[] y = SynthViews.response(p, filter, live(a + 1), live(a + 2), n);
        if (p[a] > 0.5f) SynthViews.curve(u, y, x0, y0, x1, y1, color, 2.2f, both ? 0 : 0.14f);
        u.unclip();
        for (int f = 0; f < 2; f++) {
            int q = Params.FILTER + f * Params.FILTER_SIZE;
            if (p[q] < 0.5f) continue;
            float x = x0 + (x1 - x0) * live(q + 1, false), h = handle(f);
            if (f == filter) {
                // How far the filter envelope opens it.
                float reach = Math.max(x0, Math.min(x1, x + (x1 - x0) * (p[q + Params.F_ENV] - 0.5f) * 16 / 9.966f));
                if (Math.abs(reach - x) > 12) {
                    u.rule(x, h, reach, h, Look.fade(color, 0.5f), 1.5f);
                    u.icon(reach > x ? "right" : "left", reach - (reach > x ? 3 : -3), h, 12, color);
                }
                u.dot(x, h, 9, Look.fade(color, 0.25f));
            }
            u.dot(x, h, 5.5f, f == filter ? color : u.k.faint);
            if (p[z] > 0.5f) u.text("" + (f + 1), x, h - 14, Ui.TINY, f == filter ? u.k.on : u.k.faint, Ui.CENTRE);
        }
        if (p[a] < 0.5f) u.text("Filter " + (filter + 1) + " is off. Choose a type to switch it on", (l + r) / 2, top + 24, Ui.NOTE, u.k.faint, Ui.CENTRE, r - l - 20);
        else u.text(Params.text(Params.HZ, live(a + 1, false), (String[]) null) + ", resonance " + Math.round(live(a + 2, false) * 100) + "%", r - 12, top + 14, Ui.TINY, u.k.soft, Ui.RIGHT);
    }

    /** Height of the dot of a filter: on its curve, at the cutoff. */
    private float handle(int f) {
        int at = Params.FILTER + f * Params.FILTER_SIZE;
        float cut = live(at + 1, false), y = SynthViews.point(p, f, cut, live(at + 2, false));
        return curve[3] - (curve[3] - curve[1]) * Math.max(0.12f, Math.min(0.94f, y));
    }

    private float filters(float l, float y, float r) {
        if (!split) { filterView(l, y, r, y + 180); y += 190; }
        u.segments(T_PICK, l, y, r, new String[]{"Filter 1" + (p[Params.FILTER] < 0.5f ? ", off" : ""), "Filter 2" + (p[Params.FILTER + Params.FILTER_SIZE] < 0.5f ? ", off" : "")}, filter);
        y += 46;
        int a = Params.FILTER + filter * Params.FILTER_SIZE;
        card(l, y, r, y + 208);
        v.field(t, a, l + 10, y + 10, r - 10);
        y = knobs(l + 8, y + 68, r - 8, new int[]{a + 1, a + 2, a + 3, a + 4, a + 5, a + 6}, new String[]{"Cutoff", "Resonance", "Drive", "Envelope", "Key follow", "Mix"}, 3, 20) + 16;
        v.field(t, Params.F_ROUTE, l, y, r);
        if (v.tips()) u.text("Drag the dot: sideways for cutoff, up for resonance", l + 4, y + 62, Ui.TINY, u.k.faint, Ui.LEFT, r - l - 8);
        return y + 72;
    }

    // ---- envelopes ----

    private void envView(float l, float top, float r, float b) {
        card(l, top, r, b);
        curve[0] = l + 12; curve[1] = top + 20; curve[2] = r - 12; curve[3] = b - 26;
        u.dragArea(G_ENV, 0, 0, l, top, r, b);
        int line = Look.fade(u.k.faint, 0.18f), a = Params.ENV + env * Params.ENV_SIZE;
        for (int i = 0; i < 3; i++) u.rule(curve[0], curve[1] + (curve[3] - curve[1]) * i / 2, curve[2], curve[1] + (curve[3] - curve[1]) * i / 2, line, 1);
        SynthViews.envelope(u, p, env, curve[0], curve[1], curve[2], curve[3], color, 2.2f, 0.16f);
        float[] c = SynthViews.corners(p, env, curve[0], curve[1], curve[2], curve[3]);
        float[] px = {c[0], c[1], c[2], c[4]}, py = {curve[1], curve[1], c[5], curve[3]};
        for (int i = 0; i < 4; i++) {
            if (i == grab) u.dot(px[i], py[i], 11, Look.fade(color, 0.3f));
            u.dot(px[i], py[i], 5.5f, u.k.low);
            u.dot(px[i], py[i], 4.2f, color);
        }
        String[] n = {"Attack", "Hold", "Decay", "Sustain", "Release"};
        float w = (r - l - 16) / 5;
        for (int i = 0; i < 5; i++) u.text(v.text(t, a + i, p[a + i]), l + 8 + w * (i + 0.5f), b - 11, Ui.TINY, grab >= 0 && (i == grab || i == 3 && grab == 2 || i == 4 && grab == 3) && !(i == 3 && grab == 3) ? u.k.on : u.k.faint, Ui.CENTRE);
        u.text(grab >= 0 ? n[grab == 3 ? 4 : grab] + (grab == 2 ? " and sustain" : "") : v.tips() ? "Drag the points" : "", r - 12, top + 10, Ui.TINY, u.k.faint, Ui.RIGHT);
    }

    private float envelopes(float l, float y, float r) {
        u.segments(T_PICK, l, y, r, new String[]{"Amp", "Filter", "Extra"}, env);
        y += 44;
        if (!split) { envView(l, y, r, y + 168); y += 176; }
        int a = Params.ENV + env * Params.ENV_SIZE;
        card(l, y, r, y + 78);
        knobs(l + 6, y + 8, r - 6, new int[]{a, a + 1, a + 2, a + 3, a + 4}, null, 5, 19);
        y += 90;
        if (env == 1) {
            card(l, y, r, y + 56);
            v.slider(t, Params.FILTER + Params.F_ENV, l + 14, y + 6, r - 14, "Opens filter 1");
            y += 64;
        }
        return targets(env == 0 ? Project.Mod.ENV1 : Project.Mod.ENV2 + env - 1, env == 0 ? "Sets the loudness. Also moves" : env == 1 ? "Also moves" : "Moves", l, y, r);
    }

    // ---- LFOs ----

    private void lfoView(float l, float top, float r, float b) {
        card(l, top, r, b);
        shape[0] = l + 12; shape[1] = top + 14; shape[2] = r - 12; shape[3] = b - 14;
        float x0 = shape[0], y0 = shape[1], x1 = shape[2], y1 = shape[3];
        int a = Params.LFO + lfo * Params.LFO_SIZE, s = Math.round(p[a]), line = Look.fade(u.k.faint, 0.16f);
        u.dragArea(G_LFO, 0, 0, l, top, r, b);
        int cells = s == Params.DRAWN ? Math.min(16, GRIDS[grid]) : 4;
        for (int i = 0; i <= cells; i++) u.rule(x0 + (x1 - x0) * i / cells, y0, x0 + (x1 - x0) * i / cells, y1, i % (cells / 4) == 0 ? Look.fade(u.k.faint, 0.28f) : line, 1);
        u.rule(x0, (y0 + y1) / 2, x1, (y0 + y1) / 2, line, 1);
        float[] y = SynthViews.shape(s, k.drawn[lfo], 129);
        SynthViews.curve(u, y, x0, y0, x1, y1, color, 2.2f, 0.16f);
        if (s == Params.DRAWN) for (int i = 0; i < Project.DRAW; i++) u.dot(x0 + (x1 - x0) * i / (Project.DRAW - 1f), y1 - (y1 - y0) * k.drawn[lfo][i], 2, color);
        // The engine only tells the height, so the place on the curve is followed along with the speed.
        boolean alive = v.playing() || sounding();
        float h = v.s.engine.lfo(t, lfo), dt = Math.min(0.1f, (u.now - dotAt) / 1000f);
        dotAt = u.now;
        double hz = p[a + 2] > 0.5f ? v.project().bpm / 15.0 / Params.cycleSteps(p[a + 1]) : Params.rate(p[a + 1]);
        if (dotLfo != lfo) dot = 0;
        dotLfo = lfo;
        if (alive) dot += dt * hz;
        dot -= Math.floor(dot);
        if (s != 5 && s != 6) {
            double best = 9, find = dot;
            for (int i = 0; i < 128; i++) {
                double far = Math.abs(i / 128.0 - dot);
                far = Math.min(far, 1 - far) * 0.6 + Math.abs(y[i] - h) * 3;
                if (far < best) { best = far; find = i / 128.0; }
            }
            dot = find;
        }
        float dx = x0 + (x1 - x0) * (float) dot, dy = y1 - (y1 - y0) * (s == 5 || s == 6 ? SynthViews.shape(s, (float) dot, null) : h);
        if (alive) { u.rule(dx, y0, dx, y1, Look.fade(color, 0.3f), 1); u.dot(dx, dy, 8, Look.fade(color, 0.3f)); u.dot(dx, dy, 4.5f, u.k.on); }
    }

    private double dot;
    private int dotLfo;
    private long dotAt;

    private float lfos(float l, float y, float r) {
        u.segments(T_PICK, l, y, r, new String[]{"1", "2", "3", "4"}, lfo);
        y += 44;
        int a = Params.LFO + lfo * Params.LFO_SIZE, s = Math.round(p[a]);
        if (!split) { lfoView(l, y, r, y + 150); y += 158; }
        float w = (r - l - 7 * 4) / 8;
        for (int i = 0; i < 8; i++) {
            float x = l + i * (w + 4);
            boolean on = i == s;
            u.round(x, y, x + w, y + 34, on ? 12 : 8, on ? u.k.second : u.hot(T_SHAPE, i, 0) ? u.k.highest : u.k.container);
            int ink = on ? u.k.onSecond : u.k.soft;
            if (i == Params.DRAWN) u.icon("edit", x + w / 2, y + 17, 17, ink);
            else SynthViews.curve(u, SynthViews.shape(i, null, 33), x + w / 2 - 11, y + 10, x + w / 2 + 11, y + 24, ink, 1.6f, 0);
            u.hit(T_SHAPE, i, 0, x, y - 4, x + w + 4, y + 38);
        }
        y += 40;
        u.text(s == Params.DRAWN ? "Draw on the graph with your finger" : Params.SHAPES[s], l + 4, y + (s == Params.DRAWN ? 8 : 16), Ui.NOTE, u.k.soft, Ui.LEFT);
        if (s == Params.DRAWN) {
            y += 22;
            float n = (r - l - 5 * 4) / 6;
            for (int i = 0; i < PRESETS.length; i++) {
                float x = l + i * (n + 4);
                u.round(x, y, x + n, y + 32, 8, u.hot(T_PRESET, i, 0) ? u.k.highest : u.k.container);
                u.text(PRESETS[i], x + n / 2, y + 16, Ui.TINY, u.k.soft, Ui.CENTRE, n - 4);
                u.hit(T_PRESET, i, 0, x, y - 4, x + n + 4, y + 36);
            }
            y += 40;
            u.text("Snap to", l + 4, y + 18, Ui.NOTE, u.k.soft, Ui.LEFT);
            u.segments(T_GRID, l + 66, y, r, new String[]{"4", "8", "16", "32"}, grid);
            y += 46;
        } else {
            u.button(T_DRAW, 0, r - 152, y, r, y + 32, "Edit this shape", "edit", Ui.TONAL, true);
            y += 40;
        }
        card(l, y, r, y + 118);
        v.slider(t, a + Params.L_RATE, l + 14, y + 8, r - 100, p[a + 2] > 0.5f ? "One round takes" : "Rate");
        u.text("Sync", r - 34, y + 18, Ui.NOTE, u.k.soft, Ui.CENTRE);
        v.toggle(t, a + Params.L_SYNC, r - 12, y + 39);
        float mid = (l + r) / 2;
        v.field(t, a + Params.L_MODE, l + 10, y + 60, mid - 4);
        v.slider(t, a + Params.L_FADE, mid + 10, y + 62, r - 14);
        return targets(Project.Mod.LFO1 + lfo, k.mods.length == 0 ? "An LFO is a slow wave that moves other controls" : "Moves", l, y + 130, r);
    }

    private void draw(float x, float y) {
        int cell = Project.DRAW / GRIDS[grid];
        float[] d = k.drawn[lfo];
        int i = Math.max(0, Math.min(Project.DRAW - 1, (int) ((x - shape[0]) / (shape[2] - shape[0]) * Project.DRAW)));
        float z = Math.max(0, Math.min(1, (shape[3] - y) / (shape[3] - shape[1])));
        if (z > 0.97f) z = 1;
        if (z < 0.03f) z = 0;
        if (cell > 1) for (int j = i / cell * cell, e = j + cell; j < e; j++) d[j] = z;
        else if (last < 0) d[i] = z;
        else for (int j = Math.min(last, i); j <= Math.max(last, i); j++) d[j] = i == last ? z : lastY + (z - lastY) * (j - last) / (i - last);
        last = i;
        lastY = z;
    }

    private int last = -1;
    private float lastY;

    private void preset(int which) {
        float[] d = k.drawn[lfo];
        int n = GRIDS[grid], cell = Project.DRAW / n;
        for (int i = 0; i < Project.DRAW; i++) {
            float x = i / (Project.DRAW - 1f), y;
            switch (which) {
                case 0: y = x; break;
                case 1: y = 1 - Math.abs(2 * x - 1); break;
                case 2: y = 1 - (i / cell) / (float) Math.max(1, n - 1); break;
                case 3: y = (float) Math.pow(Math.min(1, x * 1.6), 1.8); break;
                case 4: { int s = i % 16; y = s < 8 ? 1 - s / 8f : s < 12 ? 0 : 0.8f * (1 - (s - 12) / 4f); break; }
                default: y = i % cell == 0 ? v.random.nextFloat() : d[i - 1];
            }
            d[i] = y;
        }
    }

    // ---- wires ----

    String source(int s) { return s >= Project.Mod.MACRO1 && s <= Project.Mod.MACRO4 ? k.macros[s - Project.Mod.MACRO1] : Project.Mod.SOURCES[s]; }

    static String amount(Project.Mod m) {
        if (m.target != Project.Mod.PITCH) { int a = Math.round(m.amount * 100); return (a > 0 ? "+" : "") + a + "%"; }
        float s = m.amount * 48;
        String n = Math.abs(s - Math.round(s)) < 0.02f ? "" + Math.round(s) : String.format(java.util.Locale.US, "%.2f", s);
        return (s > 0 ? "+" : "") + n + " semitones";
    }

    /** Pitch wires use most of the slider for small amounts, so vibrato is easy to set. */
    private static float place(Project.Mod m) { return m.target != Project.Mod.PITCH ? m.amount : Math.signum(m.amount) * (float) Math.sqrt(Math.abs(m.amount)); }

    private void slide(int i, float l, float cy, float r) {
        Project.Mod m = k.mods[i];
        u.track(l, cy, r, place(m) / 2 + 0.5f, 0.5f, color, u.hot(W_AMOUNT, i, 0));
        u.dragArea(W_AMOUNT, i, 0, l - 4, cy - 20, r + 4, cy + 18);
    }

    /** Where one source goes: a slider for each target. */
    private float targets(int source, String title, float l, float y, float r) {
        int n = 0;
        for (Project.Mod m : k.mods) if (m.source == source) n++;
        u.text(title, l + 4, y + 18, Ui.NOTE, u.k.soft, Ui.LEFT, r - l - 130);
        u.button(W_ADD, source, r - 116, y + 2, r, y + 34, "Add target", "plus", Ui.TONAL, k.mods.length < Project.MAX_MODS);
        y += 42;
        if (n == 0) return y;
        card(l, y, r, y + n * 50 + 6);
        for (int i = 0; i < k.mods.length; i++) {
            Project.Mod m = k.mods[i];
            if (m.source != source) continue;
            String a = amount(m);
            u.text(TargetSheet.name(m.target), l + 14, y + 15, Ui.NOTE, u.k.on, Ui.LEFT, r - 48 - l - 24 - u.width(a, Ui.SMALL));
            u.text(a, r - 48, y + 15, Ui.SMALL, u.k.soft, Ui.RIGHT);
            slide(i, l + 14, y + 36, r - 48);
            u.icon("close", r - 22, y + 28, 16, u.k.soft);
            u.hit(W_REMOVE, i, 0, r - 42, y + 4, r, y + 52);
            y += 50;
        }
        return y + 10;
    }

    private float matrixIntro(float l, float y, float r) {
        u.text(k.mods.length + " of " + Project.MAX_MODS + " wires", l + 4, y + 16, Ui.SUBHEAD, u.k.soft, Ui.LEFT);
        u.button(W_ADD, 0, r - 104, y, r, y + 32, "Add wire", "plus", Ui.TONAL, k.mods.length < Project.MAX_MODS);
        y += 40;
        if (split || k.mods.length == 0) y = u.paragraph("A wire lets one thing move another. An LFO on Cutoff makes a wobble, Velocity on Cutoff makes hard notes brighter, a little LFO on Pitch gives vibrato.",
                l + 4, y, r - l - 8, Ui.NOTE, u.k.faint) + 8;
        return y;
    }

    private float matrix(float l, float y, float r) {
        if (!split) y = matrixIntro(l, y, r);
        int n = r - l >= 560 ? 2 : 1;
        float w = (r - l - (n - 1) * 8) / n;
        for (int i = 0; i < k.mods.length; i++) {
            Project.Mod m = k.mods[i];
            float x = l + i % n * (w + 8), q = y + i / n * 90, e = x + w, half = (w - 10 - 38 - 22) / 2;
            card(x, q, e, q + 82);
            pill(W_SOURCE, i, x + 10, q + 9, x + 10 + half, source(m.source), "From");
            u.icon("right", x + 10 + half + 11, q + 27, 15, u.k.faint);
            pill(W_TARGET, i, x + 32 + half, q + 9, e - 38, TargetSheet.name(m.target), "Moves");
            u.icon("close", e - 20, q + 27, 16, u.k.soft);
            u.hit(W_REMOVE, i, 0, e - 38, q, e, q + 48);
            String a = amount(m);
            float room = m.target == Project.Mod.PITCH ? 100 : 48;
            slide(i, x + 14, q + 64, e - room - 10);
            u.text(a, e - 12, q + 64, Ui.SMALL, u.k.soft, Ui.RIGHT);
        }
        y += (k.mods.length + n - 1) / n * 90;
        if (k.drums() || k.mods.length >= Project.MAX_MODS) return y;
        boolean any = false;
        for (int i = 0; i < TRY.length; i++) {
            if (wired((int) TRY[i][0], (int) TRY[i][1])) continue;
            if (!any) { u.text("Quick wires", l + 4, y + 14, Ui.SUBHEAD, u.k.soft, Ui.LEFT); y += 30; any = true; }
            u.round(l, y, r, y + 48, 12, u.hot(W_TRY, i, 0) ? u.k.high : u.k.low);
            u.text(TRY_NAMES[i], l + 14, y + 16, Ui.BODY, u.k.on, Ui.LEFT, r - l - 60);
            u.text(source((int) TRY[i][0]) + " moves " + TargetSheet.name((int) TRY[i][1]), l + 14, y + 34, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 60);
            u.icon("plus", r - 24, y + 24, 18, u.k.soft);
            u.hit(W_TRY, i, 0, l, y, r, y + 51);
            y += 54;
        }
        return y;
    }

    /** Wires that nearly always sound good: source, target, amount. */
    private static final float[][] TRY = {{Project.Mod.LFO1, Params.FILTER + Params.F_CUTOFF, 0.25f}, {Project.Mod.LFO2, Project.Mod.PITCH, 0.3f / 48},
        {Project.Mod.VELOCITY, Params.FILTER + Params.F_CUTOFF, 0.2f}, {Project.Mod.LFO3, Params.O_FRAME, 0.3f}, {Project.Mod.SLIDE, Params.FILTER + Params.F_CUTOFF, 0.35f}};
    private static final String[] TRY_NAMES = {"Wobble", "Vibrato", "Hard notes shine", "Living wave", "Slide a finger to open"};

    private boolean wired(int source, int target) { for (Project.Mod m : k.mods) if (m.source == source && m.target == target) return true; return false; }

    private void pill(int id, int a, float l, float y, float r, String s, String head) {
        u.round(l, y, r, y + 37, 8, u.hot(id, a, 0) ? u.k.highest : u.k.high);
        u.text(head, l + 9, y + 11, Ui.TINY, u.k.faint, Ui.LEFT);
        u.text(s, l + 9, y + 26, Ui.SMALL, u.k.on, Ui.LEFT, r - l - 14);
        u.hit(id, a, 0, l, y - 4, r, y + 41);
    }

    private void wire(final int source) {
        if (source == 0) {
            final List<Integer> ids = new ArrayList<>();
            List<String> names = new ArrayList<>(), more = new ArrayList<>();
            boolean drums = v.track().drums();
            int[] order = {3, 4, 5, 6, 1, 2, 11, 12, 13, 14, 7, 8, 9, 10, 15};
            String[] about = {"Opens with each note, then falls", "A second free shape per note", "A repeating wave", "A repeating wave", "A repeating wave", "A repeating wave", "How hard a note is played",
                "High notes more, low notes less", "Another value for every note", "Finger sliding on a key", "Macro 1", "Macro 2", "Macro 3", "Macro 4", "Follows the loudness of the note"};
            for (int s : order) {
                if (drums && (s < Project.Mod.LFO1 || s > Project.Mod.LFO4 && s < Project.Mod.MACRO1 || s > Project.Mod.MACRO4)) continue;
                ids.add(s);
                names.add(source(s));
                more.add(about[s - 1]);
            }
            v.choose("What moves it?", names.toArray(new String[0]), more.toArray(new String[0]), null, -1, new StudioView.Pick() { @Override public void picked(int i) { wire(ids.get(i)); } });
            return;
        }
        v.open(new TargetSheet(-1, new StudioView.Pick() { @Override public void picked(int i) { connect(source, i); } }));
    }

    private void connect(int source, int target) {
        // A quarter of the way is easy to hear. Pitch starts as an octave for envelopes and as vibrato for the rest.
        connect(source, target, target != Project.Mod.PITCH || source == Project.Mod.ENV2 || source == Project.Mod.ENV3 || source == Project.Mod.ENV1 ? 0.25f : 0.3f / 48);
    }

    private void connect(int source, int target, float a) {
        Project.Track x = v.track();
        for (Project.Mod m : x.mods) if (m.source == source && m.target == target) { v.say("Already connected"); return; }
        if (x.mods.length >= Project.MAX_MODS) { v.say("All sixteen wires are in use"); return; }
        v.s.snapshot();
        Project.Mod[] m = Arrays.copyOf(x.mods, x.mods.length + 1);
        m[m.length - 1] = new Project.Mod(source, target, a);
        x.mods = m;
        v.s.touched();
    }

    // ---- effects ----

    private void effectsSwitched() {
        int on = 0;
        for (int i = 0; i < 8; i++) if (p[Params.fx(i, 0)] > 0.5f) on |= 1 << i;
        if (wasTrack == t && wasOn >= 0 && Integer.bitCount(on & ~wasOn) == 1 && tab() == EFFECTS) open = Integer.numberOfTrailingZeros(on & ~wasOn);
        wasOn = on;
        wasTrack = t;
    }

    private final float[] rackTop = new float[8], rackBottom = new float[8];

    /** The line of an effect that is always there: handle, name, mix and switch. 48 high. */
    private void effectRow(int fx, float l, float y, float r, boolean alone) {
        int a = Params.fx(fx, 0);
        boolean on = p[a] > 0.5f, lit = alone ? fx == open : lift == fx;
        if (alone) { u.round(l, y, r, y + 48, 12, lit ? u.k.second : u.k.low); rackTop[fx] = y; rackBottom[fx] = y + 48; }
        int ink = alone && lit ? u.k.onSecond : on ? u.k.on : u.k.faint;
        for (int i = 0; i < 6; i++) u.dot(l + 13 + i % 2 * 6, y + 18 + i / 2 * 6, 1.4f, u.k.faint);
        u.text(Params.FX_NAMES[fx], l + 32, y + 24, Ui.LABEL, ink, Ui.LEFT);
        u.hit(X_OPEN, fx, 0, l + 28, y, r - 60, y + 48);
        u.dragArea(X_GRIP, fx, 0, l, y, l + 30, y + 48);
        v.toggle(t, a, r - 12, y + 24);
        if (!alone) u.icon(open == fx ? "up" : "down", l + 32 + u.width(Params.FX_NAMES[fx], Ui.LABEL) + 11, y + 25, 13, u.k.faint);
        if (fx == Params.X_EQ) return;
        float ml = l + 136, mr = r - 72;
        float m = v.shown(t, a + 5);
        boolean hot = v.moving(t, a + 5);
        if (mr - ml > 64) u.text("Mix", ml, y + 14, Ui.TINY, u.k.faint, Ui.LEFT);
        u.text(Math.round(m * 100) + "%", mr, y + 14, Ui.TINY, on ? u.k.soft : u.k.faint, Ui.RIGHT);
        u.track(ml, y + 31, mr, m, 0, on ? color : u.k.faint, hot);
        Ui.Hit h = u.dragArea(-2, a + 5, t, ml - 6, y, mr + 6, y + 48);
        h.param = a + 5;
        h.track = t;
        h.range = mr - ml;
    }

    /** Picture and controls of one effect. Returns the y below. */
    private float effectPanel(int fx, float l, float y, float r, boolean mix) {
        int a = Params.fx(fx, 0), n = 0, fields = 0;
        boolean on = p[a] > 0.5f;
        u.round(l, y, r, y + 72, 10, u.k.surface);
        SynthViews.effect(u, fx, p, l + 12, y + 8, r - 12, y + 64, on ? color : u.k.faint);
        y += 80;
        int[] ks = new int[6];
        for (int i = 1; i < 6; i++) {
            if (Params.KIND[a + i] == Params.CHOICE) fields++;
            else if (i < 5 || fx == Params.X_EQ || mix) ks[n++] = a + i;
        }
        if (fields > 0) {
            float w = (r - l - (fields - 1) * 8) / fields;
            for (int i = 1, f = 0; i < 6; i++) if (Params.KIND[a + i] == Params.CHOICE) { v.field(t, a + i, l + f * (w + 8), y, l + f * (w + 8) + w); f++; }
            y += 56;
        }
        y = knobs(l, y, r, Arrays.copyOf(ks, n), null, Math.max(3, n), 19);
        int place = 0;
        for (int i = 0; i < 8; i++) if (k.order[i] == fx) place = i;
        float w = (r - l - 8) / 2;
        u.button(X_MOVE, fx, -1, l, y, l + w, y + 32, "Earlier", "up", Ui.PLAIN, place > 0);
        u.button(X_MOVE, fx, 1, l + w + 8, y, r, y + 32, "Later", "down", Ui.PLAIN, place < 7);
        return y + 36;
    }

    private float effects(float l, float y, float r) {
        if (split) {
            int fx = Math.max(0, open);
            u.text(Params.FX_NAMES[fx], l + 4, y + 10, Ui.HEAD, u.k.on, Ui.LEFT);
            return effectPanel(fx, l, y + 28, r, true);
        }
        u.text("The sound runs from top to bottom", l + 4, y + 8, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 8);
        y += 24;
        for (int fx : k.order) {
            boolean big = fx == open && lift < 0;
            float h = 48;
            if (big) h += 80 + (fields(fx) > 0 ? 56 : 0) + 66 + 36 + 6;
            u.round(l, y, r, y + h, 12, lift == fx ? u.k.highest : p[Params.fx(fx, 0)] > 0.5f ? u.k.container : u.k.low);
            rackTop[fx] = y;
            rackBottom[fx] = y + h;
            effectRow(fx, l, y, r, false);
            if (big) effectPanel(fx, l + 10, y + 50, r - 10, false);
            y += h + 6;
        }
        return y;
    }

    private static int fields(int fx) { int n = 0; for (int i = 1; i < 6; i++) if (Params.KIND[Params.fx(fx, i)] == Params.CHOICE) n++; return n; }

    /** Swaps an effect with its neighbour. */
    private boolean move(int fx, int by) {
        int[] o = k.order.clone();
        for (int i = 0; i < 8; i++) if (o[i] == fx) {
            if (i + by < 0 || i + by > 7) return false;
            // Several finger steps can come before the next frame, so the places swap here too.
            int other = o[i + by];
            float x = rackTop[fx], y = rackBottom[fx];
            rackTop[fx] = rackTop[other]; rackBottom[fx] = rackBottom[other];
            rackTop[other] = x; rackBottom[other] = y;
            o[i] = other;
            o[i + by] = fx;
            k.order = o;
            v.s.touched();
            return true;
        }
        return false;
    }

    // ---- drums ----

    /** Sound number of a pad. */
    private int sound(int d) { return Math.round(p[Params.pad(d, Params.P_SOUND)]); }

    private void pads(float l, float top, float r, float b) {
        float w = (r - l - 3 * 6) / 4, h = (b - top - 6) / 2;
        for (int i = 0; i < 8; i++) {
            float x = l + i % 4 * (w + 6), y = top + i / 4 * (h + 6), c = y + h / 2;
            boolean on = i == pad;
            float hit = Math.min(1, v.s.engine.padPeaks(t)[i] * 1.6f);
            u.round(x, y, x + w, y + h, 12, Look.mix(on ? u.k.trackBox(t) : u.k.tint(u.k.surface, t, 0.35f), color, hit * 0.8f));
            int ink = hit > 0.55f ? u.k.onTrack(t) : on ? u.k.onTrackBox(t) : u.k.soft;
            u.icon(Drums.picture(sound(i)), x + w / 2, c - 9, 22, ink);
            u.text(Drums.label(sound(i)), x + w / 2, c + 14, Ui.TINY, ink, Ui.CENTRE, w - 8);
            u.dragArea(P_PAD, i, 0, x - 3, y - 3, x + w + 3, y + h + 3);
        }
    }

    private float drums(float l, float y, float r) {
        if (!split) {
            int i = factory();
            if (i >= 0) { u.text(Drums.KIT_ABOUT[i], l + 4, y + 8, Ui.NOTE, u.k.faint, Ui.LEFT, r - l - 8); y += 24; }
            pads(l, y, r, y + 126);
            y += 136;
        }
        int s = sound(pad), a = Params.pad(pad, 0);
        card(l, y, r, y + 288);
        u.round(l + 10, y + 10, r - 10, y + 54, 12, u.hot(P_CHOOSE, 0, 0) ? u.k.highest : u.k.high);
        u.icon("left", l + 26, y + 32, 18, u.k.soft);
        u.icon("right", r - 26, y + 32, 18, u.k.soft);
        String name = Drums.label(s);
        float mid = (l + r) / 2, room = r - l - 120, w = Math.min(room, u.width(name, Ui.SUBHEAD));
        u.text(name, mid + 13, y + 25, Ui.SUBHEAD, u.k.on, Ui.CENTRE, room);
        u.icon(Drums.picture(s), mid + 13 - w / 2 - 16, y + 25, 20, color);
        u.text(s / 8 < Drums.KITS.length ? "Pad " + (pad + 1) + ", from the " + Drums.KITS[s / 8] + " kit" : "Pad " + (pad + 1), mid, y + 43, Ui.TINY, u.k.faint, Ui.CENTRE, room);
        u.hit(P_CHOOSE, 0, 0, l + 48, y + 6, r - 48, y + 58);
        u.hit(P_STEP, -1, 0, l, y + 6, l + 48, y + 58);
        u.hit(P_STEP, 1, 0, r - 48, y + 6, r, y + 58);
        // Waveform: a finger sideways sets the length.
        float x0 = l + 10, x1 = r - 10, t0 = y + 62, t1 = y + 142;
        u.round(x0, t0, x1, t1, 10, u.k.surface);
        float[] d = Drums.get(s);
        boolean gone = Samples.is(s) && Samples.info(s) == null;
        if (d == null && !gone) v.postInvalidateDelayed(200);
        if (gone) u.text("This recording was deleted", (x0 + x1) / 2, (t0 + t1) / 2, Ui.NOTE, u.k.faint, Ui.CENTRE);
        else SynthViews.drum(u, d, p[a + Params.P_DECAY], x0 + 12, t0 + 14, x1 - 12, t1 - 12, color);
        float f = p[a + Params.P_FILTER] - 0.5f;
        if (Math.abs(f) > 0.004f) {
            double hz = f > 0 ? 22 * Math.pow(400, 2 * f) : 19000 * Math.pow(1 / 260.0, -2 * f);
            u.text((f > 0 ? "Cut below " : "Cut above ") + (hz < 1000 ? Math.round(hz) + " Hz" : String.format(java.util.Locale.US, "%.1f kHz", hz / 1000)), x0 + 10, t0 + 11, Ui.TINY, u.k.soft, Ui.LEFT);
        }
        u.text(v.moving(t, a + Params.P_DECAY) ? "Length " + Math.round(p[a + Params.P_DECAY] * 100) + "%" : v.tips() ? "Drag for length" : "", x1 - 10, t0 + 11, Ui.TINY, u.k.faint, Ui.RIGHT);
        Ui.Hit h = u.dragArea(-2, a + Params.P_DECAY, t, x0, t0, x1, t1);
        h.param = a + Params.P_DECAY;
        h.track = t;
        h.range = x1 - x0;
        knobs(l + 8, y + 152, r - 8, new int[]{a + Params.P_LEVEL, a + Params.P_TUNE, a + Params.P_DECAY, a + Params.P_PAN, a + Params.P_FILTER, a + Params.P_DRIVE, a + Params.P_SEND}, null, 4, 19);
        return y + 296;
    }

    // ---- hearing ----

    /** Note i of the strip: the song's scale, from its root up. */
    static int key(StudioView v, int i) {
        int[] s = Theory.SCALES[v.project().scale == 0 ? 1 : v.project().scale];
        int root = v.project().key + (v.track().role == Project.BASS ? 36 : 60) - (v.project().key > 6 ? 12 : 0);
        return Project.range(root + ((SoundScreen) v.pages[StudioView.SOUND]).octave * 12 + i / s.length * 12 + s[i % s.length], 0, 127);
    }

    /** Plays the selected sound for a moment, unless the song already does. */
    static void hear(final StudioView v) {
        final int t = v.track;
        final Project.Track k = v.track();
        int sc = v.s.engine.sceneOf(t);
        if (v.playing() && !v.s.engine.song && sc >= 0 && k.clips[sc] != null && v.project().audible(t)) return;
        if (k.drums()) {
            final int[] beat = {0, 3, 1, 3, 0, 4, 1};
            for (int i = 0; i < beat.length; i++) {
                final int d = beat[i];
                v.postDelayed(new Runnable() { @Override public void run() { v.preview(t, d, 0.8f); } }, i * 170);
            }
            return;
        }
        int[] all = k.role == Project.CHORDS && k.p[Params.V_MODE] < 0.5f ? new int[]{0, 2, 4} : new int[]{0};
        long ms = (long) Math.min(1500, 380 + 1300 * Params.seconds(k.p[Params.ENV]));
        for (int i : all) {
            final int note = key(v, i);
            v.s.engine.press(t, note, 0.8f, 0);
            v.postDelayed(new Runnable() { @Override public void run() { v.s.engine.lift(t, note); } }, ms);
        }
        v.host.wake();
        v.invalidate();
    }

    /** Strip place held by each finger, or -1, and the track and note it plays. */
    private final int[] held = new int[12], heldTrack = new int[12], heldNote = new int[12];
    { Arrays.fill(held, -1); }

    private void hold(int finger, int place) {
        if (held[finger] == place) return;
        if (held[finger] >= 0) v.lift(heldTrack[finger], heldNote[finger]);
        held[finger] = place;
        if (place < 0) return;
        heldTrack[finger] = v.track;
        heldNote[finger] = v.track().drums() ? place : key(v, place);
        v.press(v.track, heldNote[finger], 0.8f, 0);
    }

    @Override void hidden() { for (int i = 0; i < held.length; i++) hold(i, -1); }

    // ---- touch ----

    /** 0 undecided, 1 moves the control, 2 scrolls the page. */
    private int axis, grab = -1, lift = -1;
    private float startY, from, from2;
    private boolean kept;

    /** Takes the undo step when a gesture really changes something. */
    private void keep() { if (!kept) v.s.snapshot(); kept = true; }

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (id == T_KEY || id == P_PAD) {
            if (id == P_PAD) {
                if (phase == DOWN) { pad = a; hold(finger, -1); hold(finger, a); startY = page.y; }
                else if (phase == UP) hold(finger, -1);
                else if (Math.abs(dy) > 12 && !split) page.to(0, startY - dy);
                return;
            }
            int i = (int) ((x - strip[0]) / (strip[2] - strip[0]) * 8);
            hold(finger, phase == UP ? -1 : Math.max(0, Math.min(7, i)));
            return;
        }
        k = v.track();
        p = k.p;
        t = v.track;
        int f = Params.FILTER + filter * Params.FILTER_SIZE, e = Params.ENV + env * Params.ENV_SIZE;
        if (phase == DOWN) {
            axis = 0;
            kept = false;
            startY = page.y;
            grab = -1;
            last = -1;
            if (id == G_TABLE) from = p[at(a, Params.O_FRAME)];
            else if (id == G_FILTER) {
                float best = 44 * 44;
                for (int i = 0; i < 2; i++) {
                    int q = Params.FILTER + i * Params.FILTER_SIZE;
                    if (p[q] < 0.5f) continue;
                    float hx = curve[0] + (curve[2] - curve[0]) * live(q + 1, false) - x, hy = handle(i) - y, d = hx * hx + hy * hy;
                    if (d < best) { best = d; grab = i; }
                }
                if (grab >= 0) filter = grab;
                f = Params.FILTER + filter * Params.FILTER_SIZE;
                from = p[f + 1];
                from2 = p[f + 2];
            } else if (id == G_ENV) {
                float[] c = SynthViews.corners(p, env, curve[0], curve[1], curve[2], curve[3]);
                float[] px = {c[0], c[1], c[2], c[4]}, py = {curve[1], curve[1], c[5], curve[3]};
                float best = 40 * 40;
                for (int i = 0; i < 4; i++) {
                    float d = (px[i] - x) * (px[i] - x) + (py[i] - y) * (py[i] - y);
                    if (d < best) { best = d; grab = i; }
                }
                if (grab >= 0) { from = p[e + (grab == 3 ? 4 : grab)]; from2 = p[e + 3]; }
            } else if (id == W_AMOUNT && a < k.mods.length) from = place(k.mods[a]);
            else if (id == X_GRIP) { lift = a; keep(); }
            return;
        }
        if (phase == UP) {
            if (id == G_LFO && axis == 0 && Math.abs(dx) + Math.abs(dy) < 8 && Math.round(p[Params.LFO + lfo * Params.LFO_SIZE]) == Params.DRAWN) { keep(); draw(x, y); v.s.touched(); }
            grab = lift = -1;
            v.invalidate();
            return;
        }
        if (axis == 0) {
            if (dx * dx + dy * dy < 36) return;
            boolean free = id == X_GRIP || grab >= 0 || id == G_LFO && Math.round(p[Params.LFO + lfo * Params.LFO_SIZE]) == Params.DRAWN || split && id != W_AMOUNT;
            axis = free || Math.abs(dx) > Math.abs(dy) ? 1 : 2;
        }
        if (axis == 2) { page.to(page.x, startY - dy); return; }
        switch (id) {
            case G_TABLE: {
                keep();
                v.setParam(t, at(a, Params.O_FRAME), from + dx / (table[2] - table[0]) * 1.15f);
                break;
            }
            case G_FILTER:
                if (p[f] < 0.5f) return;
                keep();
                v.setParam(t, f + 1, from + dx / (curve[2] - curve[0]));
                v.setParam(t, f + 2, from2 - dy / (curve[3] - curve[1]) / 0.6f);
                break;
            case G_ENV: {
                if (grab < 0) return;
                keep();
                float w = curve[2] - curve[0];
                float[] size = {SynthViews.ATTACK, SynthViews.HOLD, SynthViews.DECAY, SynthViews.RELEASE};
                v.setParam(t, e + (grab == 3 ? 4 : grab), from + dx / (w * size[grab]));
                if (grab == 2) v.setParam(t, e + 3, from2 - dy / (curve[3] - curve[1]));
                break;
            }
            case G_LFO:
                if (Math.round(p[Params.LFO + lfo * Params.LFO_SIZE]) != Params.DRAWN) return;
                keep();
                if (last < 0) draw(x - dx, y - dy);
                draw(x, y);
                v.s.touched();
                break;
            case W_AMOUNT: {
                if (a >= k.mods.length) return;
                keep();
                Project.Mod m = k.mods[a];
                float z = Math.max(-1, Math.min(1, from + dx / 130));
                if (Math.abs(z) < 0.02f) z = 0;
                if (m.target == Project.Mod.PITCH) {
                    float s = Math.signum(z) * z * z * 48;
                    z = (Math.abs(s) > 1 ? Math.round(s) : Math.round(s * 20) / 20f) / 48;
                }
                m.amount = z;
                v.s.touched();
                break;
            }
            case X_GRIP: {
                int place = 0;
                for (int i = 0; i < 8; i++) if (k.order[i] == a) place = i;
                if (place < 7 && y > rackBottom[k.order[place + 1]] - 34) move(a, 1);
                else if (place > 0 && y < rackTop[k.order[place - 1]] + 34) move(a, -1);
                if (!split && y > strip[1] - 40) page.to(0, page.y + 6);
                else if (!split && y < strip[1] - (v.getHeight() / v.scale()) * 0.5f && page.y > 0) page.to(0, page.y - 6);
                break;
            }
            default:
        }
    }

    @Override boolean hold(int id, int a, int b, float x, float y) {
        int show = -1;
        if (id == -3) show = a;
        else if (id == -4) show = a / 100;
        else if (id == T_STEP) show = a;
        else if (id == T_SHAPE) show = Params.LFO + lfo * Params.LFO_SIZE;
        else if (id == G_TABLE) show = at(a, Params.O_FRAME);
        if (show < 0) return false;
        v.open(new ControlSheet(v.track, show));
        return true;
    }

    @Override void doubleTap(int id, int a, int b, float x, float y) { if (id != W_AMOUNT) tap(id, a, b, x, y); }

    @Override void tap(int id, int a, int b, float x, float y) {
        t = v.track;
        k = v.track();
        p = k.p;
        switch (id) {
            case T_NAME: v.open(new SoundSheet()); break;
            case T_OCTAVE: octave = Project.range(octave + a, -2, 2); break;
            case T_STEP_SOUND: {
                int n = k.drums() ? Drums.KITS.length : Patches.NAMES.length, i = factory();
                if (i < 0) i = k.drums() ? 0 : first(k.role); else i = (i + a + n) % n;
                v.s.snapshot();
                if (k.drums()) { Drums.load(k, i); v.s.prepare(v.project()); } else Patches.load(k, i);
                v.s.touched();
                hear(v);
                break;
            }
            case T_SAVE: {
                final Project.Track mine = k;
                v.host.ask("Name this sound", k.patch, new StudioView.Answer() {
                    @Override public void text(String s) {
                        if (s == null || s.trim().isEmpty()) return;
                        v.s.keepSound(mine, s.trim());
                        v.s.touched();
                        v.say("Saved to " + (mine.drums() ? "My kits" : "My sounds"));
                    }
                });
                break;
            }
            case T_DICE: dice(); break;
            case T_TAB: show(a); break;
            case T_STEP: v.s.snapshot(); v.setParam(t, a, p[a] + b); break;
            case T_GO:
                if (a == OSC && b < 3) osc = b;
                if (a == OSC && b > 2) v.u.scroll("sound " + OSC).to(0, 1e6f);
                if (a == FILTER) filter = b;
                if (a == ENV) env = 0;
                show(a);
                break;
            case T_PICK: if (tab() == OSC) osc = a; else if (tab() == FILTER) filter = a; else if (tab() == ENV) env = a; else lfo = a; break;
            case T_WAVES: case G_TABLE: osc = a; v.open(new WaveSheet(a)); break;
            case T_SHAPE: v.s.snapshot(); v.setParam(t, Params.LFO + lfo * Params.LFO_SIZE, a); break;
            case T_DRAW: {
                v.s.snapshot();
                int s = Math.round(p[Params.LFO + lfo * Params.LFO_SIZE]);
                float[] d = SynthViews.shape(s, null, Project.DRAW);
                System.arraycopy(d, 0, k.drawn[lfo], 0, d.length);
                v.setParam(t, Params.LFO + lfo * Params.LFO_SIZE, Params.DRAWN);
                break;
            }
            case T_GRID: grid = a; break;
            case T_PRESET: v.s.snapshot(); preset(a); v.s.touched(); break;
            case W_ADD: wire(a); break;
            case W_TRY: connect((int) TRY[a][0], (int) TRY[a][1], TRY[a][2]); break;
            case W_SOURCE: {
                final Project.Mod m = k.mods[a];
                String[] names = new String[Project.Mod.SOURCES.length - 1];
                for (int i = 0; i < names.length; i++) names[i] = source(i + 1);
                final int place = a;
                v.choose("What moves it?", names, null, null, m.source - 1, new StudioView.Pick() { @Override public void picked(int i) { rewire(place, i + 1, m.target); } });
                break;
            }
            case W_TARGET: {
                final Project.Mod m = k.mods[a];
                final int place = a;
                v.open(new TargetSheet(m.target, new StudioView.Pick() { @Override public void picked(int i) { rewire(place, m.source, i); } }));
                break;
            }
            case W_REMOVE: {
                v.s.snapshot();
                Project.Mod[] m = new Project.Mod[k.mods.length - 1];
                for (int i = 0, n = 0; i < k.mods.length; i++) if (i != a) m[n++] = k.mods[i];
                k.mods = m;
                v.s.touched();
                v.sayUndo("Wire removed");
                break;
            }
            case X_OPEN: open = open == a && !split ? -1 : a; break;
            case X_MOVE: v.s.snapshot(); move(a, b); break;
            case T_RECORD: recording(a); break;
            case P_CHOOSE: v.open(new PadSheet(pad)); break;
            case P_STEP: {
                int s = sound(pad), n = Drums.NAMES.length, role = Drums.role(s);
                if (s >= n) s = a > 0 ? n - 1 : 0; // from a recording back to the drums
                do s = (s + a + n) % n; while (Drums.role(s) != role);
                v.s.snapshot();
                v.setParam(t, Params.pad(pad, Params.P_SOUND), s);
                final int d = pad, track = t;
                v.s.work.execute(new Runnable() { @Override public void run() { v.post(new Runnable() { @Override public void run() { v.preview(track, d, 0.85f); } }); } });
                break;
            }
            default:
        }
        v.invalidate();
    }

    /** First factory sound that suits a role. */
    private static int first(int role) {
        String c = Patches.CATEGORIES[Patches.forRole(role)[0]];
        for (int i = 0; i < Patches.NAMES.length; i++) if (Patches.CATEGORY[i].equals(c)) return i;
        return 0;
    }

    private void rewire(int place, int source, int target) {
        Project.Track x = v.track();
        if (place >= x.mods.length) return;
        v.s.snapshot();
        Project.Mod was = x.mods[place];
        Project.Mod[] m = x.mods.clone();
        float a = was.amount;
        if (target == Project.Mod.PITCH && was.target != target) a = source <= Project.Mod.ENV3 ? 0.25f : 0.3f / 48;
        else if (target != Project.Mod.PITCH && was.target == Project.Mod.PITCH) a = 0.25f;
        m[place] = new Project.Mod(source, target, a);
        x.mods = m;
        v.s.touched();
    }

    /** A new sound nobody has heard before, or a kit mixed from all kits. */
    void dice() {
        if (rolling) return;
        ready();
        if (k.drums()) {
            v.s.snapshot();
            for (int d = 0; d < Params.PADS; d++) {
                int role = Drums.role(sound(d)), s;
                do s = v.random.nextInt(Drums.NAMES.length); while (Drums.role(s) != role);
                k.p[Params.pad(d, Params.P_SOUND)] = s;
            }
            k.patch = "Mixed kit";
            v.s.prepare(v.project());
            v.s.touched();
            v.s.work.execute(new Runnable() { @Override public void run() { v.post(new Runnable() { @Override public void run() { hear(v); } }); } });
            v.sayUndo("New mixed kit");
            return;
        }
        rolling = true;
        final Project project = v.project();
        final int track = t;
        final Project.Track x = new Project.Track(k.role);
        final long seed = v.random.nextLong();
        v.s.work.execute(new Runnable() {
            @Override public void run() {
                boolean fine = false;
                try { Patches.surprise(x, new Random(seed)); fine = true; } catch (RuntimeException e) { android.util.Log.e("Monogrid", "surprise", e); }
                final boolean ok = fine;
                v.post(new Runnable() { @Override public void run() {
                    rolling = false;
                    v.invalidate();
                    if (!ok || v.project() != project || track >= project.tracks.length) return;
                    v.s.snapshot();
                    try { Project.sound(Project.sound(x), project.tracks[track]); } catch (JSONException e) { return; }
                    v.s.touched();
                    if (v.track == track) hear(v);
                    v.sayUndo("New sound: " + x.patch);
                } });
            }
        });
    }
}
