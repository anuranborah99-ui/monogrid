package app.monogrid;

import java.util.Locale;

/** The mixer: a strip for every track, the settings of the finished mix, and a map to place sounds on. */
final class MixScreen extends Screen {
    private static final int TRACKS = 0, MASTER = 1, BALANCE = 2;
    private static final int H_MODE = 1, H_PAIR = 2, H_NAME = 3, H_MUTE = 4, H_SOLO = 5, H_DOT = 6, H_EVEN = 7, H_SPACE = 8, H_DESK = 9;

    /** Two controls that share the switchable row of a strip. */
    private static final int[][] PAIRS = {{Params.SEND_DELAY, Params.SEND_REVERB}, {Params.DUCK, Params.SWEEP}, {Params.WIDTH, Params.SWEEP}};
    private static final String[] PAIR_NAMES = {"Echo, reverb", "Pump, filter", "Width, filter"};

    int mode;
    private int pair;

    @Override void draw(Ui u, float l, float t, float r, float b) {
        float chips = 24;
        for (String s : PAIR_NAMES) chips += u.chipWidth(s, null) + 8;
        // Tablets show the strips and the master side by side.
        boolean desk = r - l >= 860 && b - t >= 430;
        if (desk && mode == MASTER) mode = TRACKS;
        boolean wide = r - l > 560, short1 = v.low() && mode == TRACKS;
        float bar = r - l - 32 - 8 - chips, end = short1 ? r - 24 - u.chipWidth(PAIR_NAMES[pair], "down") : wide ? l + 16 + Math.max(190, Math.min(300, bar)) : r - 16;
        u.spot("modes", l + 12, t + 2, end + 4, t + 46);
        if (desk) u.segments(H_DESK, l + 16, t + 6, end, new String[]{"Mixer", "Balance"}, mode == BALANCE ? 1 : 0);
        else u.segments(H_MODE, l + 16, t + 6, end, new String[]{"Tracks", "Master", "Balance"}, mode);
        if (desk && mode == TRACKS) {
            float x = r - 352;
            master(u, x, t + 50, r, b);
            r = x + 8;
        }
        if (short1) { // one button that goes through the pairs
            u.chip(H_PAIR, (pair + 1) % PAIRS.length, end + 8, t + 8, PAIR_NAMES[pair], "down", false);
            u.spot("pairs", end + 4, t + 4, r - 12, t + 44);
            u.spot("strips", l + 4, t + 46, r - 4, b - 2);
            strips(u, l, t + 48, r, b - 4);
        } else if (mode == TRACKS) {
            float x = wide ? end + 16 : l + 16, y = wide ? t + 8 : t + 50;
            for (int i = 0; i < PAIRS.length; i++) x = u.chip(H_PAIR, i, x, y, PAIR_NAMES[i], null, i == pair);
            u.spot("pairs", wide ? end + 12 : l + 12, y - 3, Math.min(r - 4, x), y + 35);
            u.spot("strips", l + 4, wide ? t + 48 : t + 88, r - 4, b - 6);
            strips(u, l, wide ? t + 50 : t + 90, r, b - 8);
        } else if (mode == MASTER) master(u, l, t + 50, r, b);
        else balance(u, l, t, r, b, wide ? end : -1);
    }

    // ---- tracks ----

    private void strips(Ui u, float l, float t, float r, float b) {
        Project.Track[] ts = v.project().tracks;
        int n = ts.length;
        boolean low = b - t < 350; // little height: knobs stand beside the fader
        float gap = 4, w = Math.max(low ? 104 : 58, Math.min(low ? 170 : 190, (r - l - 32 - gap * (n - 1)) / n)), all = n * (w + gap) - gap + 32;
        Ui.Scroll s = u.scroll("mix", l, t, r, b, all, b - t, -1);
        float x = l + 16 - s.x;
        for (int i = 0; i < n; i++, x += w + gap) if (x < r && x + w > l) if (low) flat(u, i, ts[i], x, t, x + w, b); else tall(u, i, ts[i], x, t, x + w, b);
        u.endScroll();
    }

    private int ink(int t) { return v.project().audible(t) ? v.look.track(t) : Look.mix(v.look.surface, v.look.track(t), 0.4f); }

    private void card(Ui u, int i, float l, float t, float r, float b) { u.round(l, t, r, b, 12, v.project().audible(i) ? u.k.tint(u.k.surface, i, i == v.track ? 0.5f : 0.22f) : u.k.low); }

    private void tall(Ui u, int i, Project.Track k, float l, float t, float r, float b) {
        float cx = (l + r) / 2;
        card(u, i, l, t, r, b);
        boolean heard = v.project().audible(i);
        u.round(cx - 15, t + 7, cx + 15, t + 33, 13, heard ? u.k.trackBox(i) : u.k.highest);
        u.icon(Icons.track(k), cx, t + 20, 18, heard ? u.k.onTrackBox(i) : u.k.faint);
        u.text(k.name, cx, t + 43, Ui.TINY, heard ? u.k.on : u.k.faint, Ui.CENTRE, r - l - 4);
        u.hit(H_NAME, i, 0, l, t, r, t + 52);
        float y = t + 74;
        float size = r - l > 100 ? 18 : 15;
        for (int q = 0; q < 2; q++, y += 58) v.knob(i, PAIRS[pair][q], cx, y, size, v.name(i, PAIRS[pair][q]), ink(i));
        v.knob(i, Params.PAN, cx, y, size, v.name(i, Params.PAN), ink(i));
        y += 40;
        fader(u, i, cx, y, b - 92);
        u.text(v.text(i, Params.VOLUME, v.shown(i, Params.VOLUME)), cx, b - 78, Ui.TINY, v.moving(i, Params.VOLUME) ? u.k.on : u.k.faint, Ui.CENTRE);
        state(u, H_MUTE, i, l + 5, b - 65, r - 5, b - 37, "Mute", k.mute, u.k.error, u.k.onError);
        state(u, H_SOLO, i, l + 5, b - 33, r - 5, b - 5, "Solo", k.solo, u.k.primary, u.k.onPrimary);
    }

    private void flat(Ui u, int i, Project.Track k, float l, float t, float r, float b) {
        card(u, i, l, t, r, b);
        boolean heard = v.project().audible(i);
        u.round(l + 5, t + 5, l + 31, t + 31, 13, heard ? u.k.trackBox(i) : u.k.highest);
        u.icon(Icons.track(k), l + 18, t + 18, 16, heard ? u.k.onTrackBox(i) : u.k.faint);
        u.text(k.name, l + 36, t + 18, Ui.TINY, heard ? u.k.on : u.k.faint, Ui.LEFT, r - l - 42);
        u.hit(H_NAME, i, 0, l, t, r, t + 34);
        float x = l + (r - l) * 0.3f, step = Math.min(64, (b - 36 - t - 36) / 3), y = t + 36 + step / 2 - 7, size = Math.min(15, (step - 20) / 2);
        for (int q = 0; q < 2; q++, y += step) v.knob(i, PAIRS[pair][q], x, y, size, v.name(i, PAIRS[pair][q]), ink(i));
        v.knob(i, Params.PAN, x, y, size, v.name(i, Params.PAN), ink(i));
        fader(u, i, l + (r - l) * 0.74f, t + 46, b - 56);
        u.text(v.text(i, Params.VOLUME, v.shown(i, Params.VOLUME)), l + (r - l) * 0.74f, b - 43, Ui.TINY, v.moving(i, Params.VOLUME) ? u.k.on : u.k.faint, Ui.CENTRE);
        float cx = (l + r) / 2;
        state(u, H_MUTE, i, l + 5, b - 33, cx - 2, b - 5, "Mute", k.mute, u.k.error, u.k.onError);
        state(u, H_SOLO, i, cx + 2, b - 33, r - 5, b - 5, "Solo", k.solo, u.k.primary, u.k.onPrimary);
    }

    /** Volume, with the level of both ears beside it. */
    private void fader(Ui u, int i, float cx, float t, float b) {
        v.fader(i, Params.VOLUME, cx - 6, t, b);
        for (int k = 0; k < 2; k++) {
            float p = StudioView.level(k == 0 ? v.s.engine.peakL[i] : v.s.engine.peakR[i]), x = cx + 10 + k * 5;
            u.round(x, t, x + 3, b, 1.5f, u.k.highest);
            u.round(x, b - (b - t) * p, x + 3, b, 1.5f, p > 0.985f ? u.k.error : ink(i));
        }
    }

    private void state(Ui u, int id, int t, float l, float top, float r, float b, String s, boolean on, int back, int ink) {
        u.round(l, top, r, b, on ? 14 : 8, on ? back : v.project().audible(t) ? u.k.tint(u.k.high, t, u.hot(id, t, 0) ? 0.8f : 0.45f) : u.k.high);
        u.text(s, (l + r) / 2, (top + b) / 2, Ui.TINY, on ? ink : u.k.soft, Ui.CENTRE);
        u.hit(id, t, 0, l - 2, top - 2, r + 2, b + 2);
    }

    // ---- master ----

    private void master(Ui u, float l, float t, float r, float b) {
        boolean two = r - l > 560;
        float need = two ? 326 : 548;
        Ui.Scroll s = u.scroll("master", l, t, r, b, r - l, need, -1);
        float y = t - s.y, x0 = l + 16, x3 = r - 16;
        if (two) {
            float x1 = (l + r) / 2 - 4, x2 = x1 + 8;
            meter(u, x0, y, x1, y + 78);
            group(u, "Loudness", x0, y + 86, x1, new int[]{Params.M_VOLUME, Params.M_LOUD, Params.M_GLUE, Params.M_DRIVE}, null);
            group(u, "Tone", x0, y + 200, x1, new int[]{Params.M_LOW, Params.M_HIGH, Params.M_WIDTH, Params.M_FILTER}, null);
            echo(u, x2, y, x3);
            movement(u, x2, y + 114, x3);
        } else {
            meter(u, x0, y, x3, y + 78);
            group(u, "Loudness", x0, y + 86, x3, new int[]{Params.M_VOLUME, Params.M_LOUD, Params.M_GLUE, Params.M_DRIVE}, null);
            group(u, "Tone", x0, y + 200, x3, new int[]{Params.M_LOW, Params.M_HIGH, Params.M_WIDTH, Params.M_FILTER}, null);
            echo(u, x0, y + 314, x3);
            movement(u, x0, y + 428, x3);
        }
        u.endScroll();
    }

    private void echo(Ui u, float l, float t, float r) {
        float mid = l + (r - l - 8) * 0.59f;
        group(u, "Shared echo", l, t, mid, new int[]{Params.M_ECHO_TIME, Params.M_ECHO_REPEAT, Params.M_ECHO_TONE}, new String[]{"Time", "Repeats", "Tone"});
        group(u, "Shared reverb", mid + 8, t, r, new int[]{Params.M_ROOM_SIZE, Params.M_ROOM_TONE}, new String[]{"Size", "Tone"});
    }

    private void movement(Ui u, float l, float t, float r) {
        float mid = l + (r - l - 8) * 0.66f;
        group(u, "Pump", l, t, mid, new int[]{Params.M_PUMP, Params.M_PUMP_TIME}, new String[]{"Depth", "Length"});
        group(u, "Rhythm", mid + 8, t, r, new int[]{Params.M_SWING}, null);
    }

    private void group(Ui u, String title, float l, float t, float r, int[] ids, String[] names) {
        u.round(l, t, r, t + 106, 12, u.k.low);
        u.text(title, l + 12, t + 16, Ui.SMALL, u.k.soft, Ui.LEFT, r - l - 20);
        float w = (r - l - 8) / ids.length;
        for (int i = 0; i < ids.length; i++) v.knob(-1, ids[i], l + 4 + w * (i + 0.5f), t + 54, 20, names == null ? v.name(-1, ids[i]) : names[i], u.k.primary);
    }

    /** Average level of the last half second, in dB. */
    private float loudness() {
        float[] w = v.s.engine.scope;
        double e = 0;
        for (float x : w) e += x * x;
        return (float) (10 * Math.log10(e / w.length + 1e-9));
    }

    private float heard = -60;

    private void meter(Ui u, float l, float t, float r, float b) {
        boolean on = v.playing();
        float now = on ? loudness() : -60;
        heard += (now - heard) * (on && heard > -50 ? 0.12f : 1);
        u.round(l, t, r, b, 12, u.k.low);
        String word = !on ? "Press play to measure" : heard < -40 ? "Silent" : heard < -20 ? "Quiet" : heard < -13 ? "Comfortable" : heard < -8 ? "Loud" : "Very loud";
        u.text(word, l + 12, t + 18, Ui.SMALL, u.k.on, Ui.LEFT);
        if (on && heard > -40) u.text(String.format(Locale.US, "%.0f dB on average", heard), r - 12, t + 18, Ui.NOTE, u.k.soft, Ui.RIGHT);
        float x0 = l + 12, x1 = r - 12;
        for (int k = 0; k < 2; k++) {
            float p = on ? StudioView.level(k == 0 ? v.s.engine.outL : v.s.engine.outR) : 0, y = t + 34 + k * 9;
            u.round(x0, y, x1, y + 6, 3, u.k.highest);
            u.round(x0, y, x0 + (x1 - x0) * p, y + 6, 3, p > 0.995f ? u.k.error : u.k.primary);
        }
        for (int d = -36; d <= 0; d += 12) u.text(d == 0 ? "0 dB" : "" + d, x0 + (x1 - x0) * (1 + d / 48f), b - 13, Ui.TINY, u.k.faint, d == 0 ? Ui.RIGHT : Ui.CENTRE);
    }

    // ---- balance ----

    private float fl, ft, fr, fb;

    /** Small shifts from the middle matter most, so the middle gets the most room. */
    private float toX(float pan) {
        float q = pan * 2 - 1;
        return (fl + fr) / 2 + Math.signum(q) * (float) Math.pow(Math.abs(q), 0.65) * (fr - fl) / 2;
    }

    private float toPan(float x) {
        float q = Math.max(-1, Math.min(1, (x - (fl + fr) / 2) / ((fr - fl) / 2)));
        return Math.signum(q) * (float) Math.pow(Math.abs(q), 1 / 0.65) / 2 + 0.5f;
    }

    private void balance(Ui u, float l, float t, float r, float b, float beside) {
        float top;
        if (beside > 0) {
            u.button(H_EVEN, 0, r - 288, t + 8, r - 156, t + 40, "Even out", "mixer", Ui.TONAL, true);
            u.button(H_SPACE, 0, r - 148, t + 8, r - 16, t + 40, "Give it space", "image", Ui.TONAL, true);
            top = t + 50;
        } else {
            float m = (l + r) / 2;
            u.button(H_EVEN, 0, l + 16, t + 50, m - 4, t + 84, "Even out", "mixer", Ui.TONAL, true);
            u.button(H_SPACE, 0, m + 4, t + 50, r - 16, t + 84, "Give it space", "image", Ui.TONAL, true);
            top = t + 94;
        }
        float x0 = l + 16, x1 = r - 16, y1 = b - 10, cx = (l + r) / 2;
        u.round(x0, top, x1, y1, 16, u.k.low);
        // Rings around the listener, who sits at the front.
        u.clip(x0, top, x1, y1);
        float reach = Math.max(y1 - top, (x1 - x0) / 2);
        for (int i = 1; i <= 4; i++) {
            u.stroke.setColor(Look.mix(u.k.low, u.k.line, 0.55f));
            u.stroke.setStrokeWidth(1);
            u.c.drawCircle(cx, y1 + 6, reach * i / 3.6f, u.stroke);
        }
        u.unclip();
        u.text("Far and quiet", cx, top + 14, Ui.TINY, u.k.faint, Ui.CENTRE);
        u.text("Close and loud", cx, y1 - 12, Ui.TINY, u.k.faint, Ui.CENTRE);
        u.text("Left", x0 + 12, y1 - 12, Ui.TINY, u.k.faint, Ui.LEFT);
        u.text("Right", x1 - 12, y1 - 12, Ui.TINY, u.k.faint, Ui.RIGHT);
        fl = x0 + 30; fr = x1 - 30; ft = top + 42; fb = y1 - 44;
        Project.Track[] ts = v.project().tracks;
        int n = ts.length;
        float[] x = new float[n], y = new float[n], w = new float[n];
        for (int i = 0; i < n; i++) {
            x[i] = toX(v.shown(i, Params.PAN));
            y[i] = ft + (fb - ft) * v.shown(i, Params.VOLUME);
            w[i] = 14 + 9 * StudioView.level(Math.max(v.s.engine.peakL[i], v.s.engine.peakR[i]));
        }
        apart(x, y);
        float[][] names = new float[n][];
        for (int i = 0; i < n; i++) names[i] = place(u, ts[i].name, i, x, y, names, x0, x1);
        for (int q = 0; q <= n; q++) { // the selected one on top
            int i = q == n ? v.track : q;
            if (q < n && i == v.track) continue;
            boolean on = v.project().audible(i), sel = i == v.track;
            if (w[i] > 14.5f && on) u.dot(x[i], y[i], w[i] + 3, Look.fade(u.k.track(i), 0.22f));
            if (sel) u.dot(x[i], y[i], w[i] + 2.5f, u.k.on);
            u.dot(x[i], y[i], w[i], on ? u.k.track(i) : u.k.highest);
            u.icon(Icons.track(ts[i]), x[i], y[i], 16, on ? u.k.onTrack(i) : u.k.faint);
            u.text(ts[i].name, names[i][0], names[i][1], Ui.TINY, !on ? u.k.faint : sel ? u.k.on : u.k.soft, Ui.CENTRE);
            u.dragArea(H_DOT, i, 0, x[i] - 23, y[i] - 23, x[i] + 23, y[i] + 23);
        }
    }

    /** Dots in the same spot make room for each other, so every one can be seen and touched. The one being moved stays exact. */
    private void apart(float[] x, float[] y) {
        for (int turn = 0; turn < 12; turn++) for (int i = 0; i < x.length; i++) for (int k = i + 1; k < x.length; k++) {
            float dx = x[k] - x[i], dy = y[k] - y[i], want = 38;
            if (dx * dx + dy * dy >= want * want) continue;
            float push = (float) Math.sqrt(want * want - dy * dy) - Math.abs(dx) + 0.5f, way = dx == 0 ? i % 2 == 0 ? 1 : -1 : Math.signum(dx);
            float a = held == i ? 0 : held == k ? 1 : 0.5f;
            x[i] = Math.max(fl, Math.min(fr, x[i] - way * push * a));
            x[k] = Math.max(fl, Math.min(fr, x[k] + way * push * (1 - a)));
        }
    }

    /** Dot under the finger, or -1. */
    private int held = -1;

    /** Finds a spot for a name where it covers no dot and no other name: below, above, right, left. */
    private float[] place(Ui u, String s, int i, float[] x, float[] y, float[][] taken, float l, float r) {
        float w = u.width(s, Ui.TINY);
        float[][] at = {{x[i], y[i] + 29}, {x[i], y[i] - 29}, {x[i] + 26 + w / 2, y[i]}, {x[i] - 26 - w / 2, y[i]}};
        float best = 1e9f;
        float[] pick = at[0];
        for (float[] q : at) {
            q[0] = Math.max(l + w / 2 + 6, Math.min(r - w / 2 - 6, q[0]));
            float bad = q == at[0] ? 0 : 1;
            for (int k = 0; k < x.length; k++) {
                if (k != i && Math.abs(x[k] - q[0]) < w / 2 + 16 && Math.abs(y[k] - q[1]) < 21) bad += 10;
                if (taken[k] != null && Math.abs(taken[k][0] - q[0]) < (w + taken[k][2]) / 2 + 4 && Math.abs(taken[k][1] - q[1]) < 13) bad += 20;
            }
            if (bad < best) { best = bad; pick = q; }
        }
        return new float[]{pick[0], pick[1], w};
    }

    private float pan0, volume0, x0, y0;
    private boolean moved;

    @Override void drag(int phase, int id, int a, int b, float x, float y, float dx, float dy, int finger) {
        if (id != H_DOT || a >= v.project().tracks.length) return;
        if (phase == UP) held = -1;
        if (phase == DOWN) {
            moved = false;
            pan0 = v.shown(a, Params.PAN);
            volume0 = v.shown(a, Params.VOLUME);
            v.track = a;
        } else if (phase == MOVE) {
            if (!moved) {
                if (dx * dx + dy * dy < 36) return;
                moved = true;
                held = a;
                x0 = toX(pan0);
                y0 = dy;
                v.s.snapshot();
            }
            float pan = toPan(x0 + dx);
            if (Math.abs(toX(pan) - toX(0.5f)) < 7) pan = 0.5f;
            v.setParam(a, Params.PAN, pan);
            v.setParam(a, Params.VOLUME, volume0 + (dy - y0) / (fb - ft));
        } else if (moved) v.say(v.project().tracks[a].name + ": volume " + v.text(a, Params.VOLUME, v.project().tracks[a].p[Params.VOLUME]) + ", " + side(v.project().tracks[a].p[Params.PAN]));
    }

    private static String side(float pan) {
        int k = Math.round(Math.abs(pan * 200 - 100));
        return k < 3 ? "centre" : k + (pan < 0.5f ? " left" : " right");
    }

    /** Volume, distance from the middle, reverb and echo that usually suit each role. */
    private static final float[][] USUAL = {{0.80f, 0, 0.10f, 0}, {0.70f, 0, 0.04f, 0}, {0.54f, 0.07f, 0.40f, 0.14f}, {0.58f, 0.05f, 0.34f, 0.32f},
        {0.44f, 0.16f, 0.30f, 0.30f}, {0.34f, 0.12f, 0.46f, 0.10f}};

    private void even() {
        v.s.snapshot();
        int[] seen = new int[Project.ROLES];
        for (int t = 0; t < v.project().tracks.length; t++) {
            Project.Track k = v.project().tracks[t];
            // A second part with the same job stands a little behind the first.
            k.p[Params.VOLUME] = USUAL[k.role][0] - 0.07f * Math.min(3, seen[k.role]++);
        }
        v.s.touched();
        v.sayUndo("Volumes evened out");
    }

    private void space() {
        v.s.snapshot();
        int side = -1;
        int[] seen = new int[Project.ROLES];
        for (int t = 0; t < v.project().tracks.length; t++) {
            Project.Track k = v.project().tracks[t];
            float[] q = USUAL[k.role];
            float off = q[1];
            if (off == 0 && k.role == Project.DRUMS && seen[k.role] > 0) off = 0.08f;
            if (off > 0) { off = Math.min(0.3f, off + 0.08f * seen[k.role]) * side; side = -side; }
            seen[k.role]++;
            k.p[Params.PAN] = 0.5f + off;
            k.p[Params.SEND_REVERB] = q[2];
            k.p[Params.SEND_DELAY] = q[3];
        }
        v.s.touched();
        v.sayUndo("Spread out, with room around it");
    }

    @Override void tap(int id, int a, int b, float x, float y) {
        Project.Track[] ts = v.project().tracks;
        switch (id) {
            case H_MODE: mode = a; break;
            case H_PAIR: pair = a; break;
            case H_DESK: mode = a == 1 ? BALANCE : TRACKS; break;
            case H_NAME: if (a == v.track) v.go(StudioView.TRACK); else v.select(a, -1); break; // again: open it
            case H_DOT: v.select(a, -1); break;
            case H_MUTE: v.s.snapshot(); ts[a].mute = !ts[a].mute; v.s.touched(); break;
            case H_SOLO: v.s.snapshot(); ts[a].solo = !ts[a].solo; v.s.touched(); break;
            case H_EVEN: even(); break;
            case H_SPACE: space(); break;
            default:
        }
    }

    @Override boolean hold(int id, int a, int b, float x, float y) {
        if (id != H_NAME) return false;
        final Project.Track k = v.project().tracks[a];
        v.select(a, -1);
        v.host.ask("Track name", k.name, new StudioView.Answer() {
            @Override public void text(String s) { v.s.snapshot(); k.name = s; v.s.touched(); }
        });
        return true;
    }

    @Override String help() { return "mix"; }
}
