package app.monogrid;

/** Plays the eight pads of one drum track. Hits are sample-accurate and never click, however fast they repeat. */
final class DrumTrack {
    private static final int PADS = Params.PADS, VOICES = 6, QUEUE = 64, SR = Synth.SR;
    /** Pads as loud as this setting play at the level their sound was stored at. */
    private static final float UNITY = 0.75f;

    /** Loudest sample per pad since the screen last looked. The screen lowers it. */
    final float[] peak = new float[PADS];

    private static final class Voice {
        float[] data;
        double pos;
        float gain, env, fade, fadeStep;
        int sound, wait, bend, fadeWait;
        boolean on;
    }

    private final Voice[][] voices = new Voice[PADS][VOICES];
    private final MasterBus.Sweep[] filter = new MasterBus.Sweep[PADS];
    private final float[] mono = new float[256];
    private final float[] gainL = new float[PADS], gainR = new float[PADS], send = new float[PADS], drive = new float[PADS], tune = new float[PADS];
    private final int[] tail = new int[PADS];

    private final int[] qAt = new int[QUEUE], qPad = new int[QUEUE], qBend = new int[QUEUE];
    private final float[] qVel = new float[QUEUE];
    private int queued;

    DrumTrack() {
        for (int d = 0; d < PADS; d++) {
            for (int i = 0; i < VOICES; i++) voices[d][i] = new Voice();
            filter[d] = new MasterBus.Sweep();
            tune[d] = Float.NaN;
        }
    }

    /** Strikes a pad, offset frames into the next block. bend is in semitones. */
    void on(int offset, int pad, float vel, int bend) {
        if (queued == QUEUE || pad < 0 || pad >= PADS || !(vel > 0)) return;
        qAt[queued] = Math.max(0, offset);
        qPad[queued] = pad;
        qBend[queued] = bend;
        qVel[queued++] = Math.min(1, vel);
    }

    /** Silences everything within a few milliseconds. */
    void kill() {
        queued = 0;
        for (Voice[] pad : voices) for (Voice v : pad) if (v.on) { if (v.wait > 0) v.on = false; else fade(v, 0, 0.003f); }
    }

    /** Fades a voice from a moment in this block on. A faster fade replaces a slower one. */
    private static void fade(Voice v, int at, float seconds) {
        float s = 1 / (seconds * SR);
        if (v.fadeStep == 0) v.fadeWait = Math.max(0, at);
        if (s > v.fadeStep) v.fadeStep = s;
    }

    private void start(int at, int pad, float vel, int bend, float[] p) {
        int sound = Math.round(p[Params.pad(pad, Params.P_SOUND)]);
        float[] data = Drums.get(sound);
        if (data == null) return;
        // The same pad again: the old hit makes way. Low sounds go fast, so two booms never fight.
        int role = Drums.role(sound);
        float seconds = role == Drums.KICK || role == Drums.TONAL ? 0.005f : 0.014f;
        Voice use = null;
        for (Voice v : voices[pad]) {
            if (!v.on) use = v;
            else fade(v, at, seconds);
        }
        if (use == null) { // every voice is still fading: take the quietest
            use = voices[pad][0];
            for (Voice v : voices[pad]) if (v.fade * v.gain * v.env < use.fade * use.gain * use.env) use = v;
        }
        for (int d = 0; d < PADS; d++) {
            if (d == pad) continue;
            for (Voice v : voices[d]) if (v.on && Drums.cuts(sound, v.sound)) fade(v, at, 0.004f);
        }
        use.data = data;
        use.sound = sound;
        use.pos = 0;
        use.wait = at;
        use.bend = bend;
        use.gain = (float) Math.pow(vel, 1.4);
        use.env = use.fade = 1;
        use.fadeStep = 0;
        use.on = true;
    }

    /** Fills l and r and adds the pads' reverb sends to room. Returns false when nothing sounds. */
    boolean render(float[] p, float[] l, float[] r, float[] room) {
        int n = Math.min(Math.min(l.length, r.length), 64);
        for (int i = 0; i < n; i++) l[i] = r[i] = 0;
        for (int i = 0; i < queued; i++) start(Math.min(n - 1, qAt[i]), qPad[i], qVel[i], qBend[i], p);
        queued = 0;
        boolean any = false;
        for (int d = 0; d < PADS; d++) any |= pad(d, p, l, r, room, n);
        return any;
    }

    private boolean pad(int d, float[] p, float[] l, float[] r, float[] room, int n) {
        boolean live = false;
        for (Voice v : voices[d]) live |= v.on;
        int at = Params.PAD + d * Params.PAD_SIZE;
        float level = MasterBus.unit(p[at + Params.P_LEVEL]), dr = MasterBus.unit(p[at + Params.P_DRIVE]);
        level = level * level / UNITY;
        double pan = MasterBus.unit(p[at + Params.P_PAN]) * Math.PI / 2;
        float toL = (float) (Math.cos(pan) * 1.41421356 * level), toR = (float) (Math.sin(pan) * 1.41421356 * level);
        float toRoom = MasterBus.unit(p[at + Params.P_SEND]) * level;
        float semis = MasterBus.unit(p[at + Params.P_TUNE]) * 24 - 12;
        if (!live && tail[d] <= 0) { // nothing sounding: controls may jump
            gainL[d] = toL;
            gainR[d] = toR;
            send[d] = toRoom;
            drive[d] = dr;
            tune[d] = Float.NaN;
            filter[d].reset(p[at + Params.P_FILTER]);
            return false;
        }
        for (int i = 0; i < n; i++) mono[i] = 0;
        if (live) {
            if (tune[d] != tune[d]) tune[d] = semis;
            tune[d] += (semis - tune[d]) * 0.3f;
            float x = 1 - MasterBus.unit(p[at + Params.P_DECAY]);
            float mul = x <= 0.001f ? 1 : (float) Math.exp(-85 * Math.pow(x, 3.2) / SR);
            for (Voice v : voices[d]) if (v.on) play(v, tune[d], mul, n);
            tail[d] = 8;
        }
        float a = drive[d], da = (dr - a) / n;
        if (a > 0.0001f || dr > 0.0001f) {
            float pre = 1 + a * a * 22, post = (float) Math.sqrt(1 / pre), goal = 1 + dr * dr * 22;
            float up = (goal - pre) / n, down = ((float) Math.sqrt(1 / goal) - post) / n;
            for (int i = 0; i < n; i++) {
                a += da;
                pre += up;
                post += down;
                float x = mono[i], wet = Math.min(1, a * 6);
                mono[i] = x + (MasterBus.soft(x * pre) * post - x) * wet;
            }
        }
        drive[d] = dr;
        filter[d].run(mono, null, n, p[at + Params.P_FILTER], 1.15);
        float gl = gainL[d], gr = gainR[d], gs = send[d], k = 1f / n, dl = (toL - gl) * k, dR = (toR - gr) * k, ds = (toRoom - gs) * k, top = 0;
        for (int i = 0; i < n; i++) {
            float x = mono[i];
            gl += dl;
            gr += dR;
            gs += ds;
            l[i] += x * gl;
            r[i] += x * gr;
            if (room != null) room[i] += x * gs;
            top = Math.max(top, Math.abs(x));
        }
        gainL[d] = toL;
        gainR[d] = toR;
        send[d] = toRoom;
        if (!live) tail[d] = top > 1e-5f ? 8 : tail[d] - 1; // let the filter ring out
        if (top * level > peak[d]) peak[d] = top * level;
        return true;
    }

    private void play(Voice v, float semis, float mul, int n) {
        float[] s = v.data;
        int last = s.length - 1, i = 0;
        if (v.wait > 0) { i = Math.min(n, v.wait); v.wait -= i; }
        double inc = Math.pow(2, (semis + v.bend) / 12.0), pos = v.pos;
        float env = v.env, gain = v.gain, fade = v.fade, step = v.fadeStep;
        int hold = v.fadeWait;
        boolean straight = Math.abs(inc - 1) < 1e-9 && pos == (int) pos;
        for (; i < n; i++) {
            int a = (int) pos;
            if (a >= last) { v.on = false; break; }
            float x;
            if (straight) x = s[a];
            else {
                float f = (float) (pos - a), y0 = a > 0 ? s[a - 1] : 0, y1 = s[a], y2 = s[a + 1], y3 = a + 2 <= last ? s[a + 2] : 0;
                float c1 = (y2 - y0) * 0.5f, c2 = y0 - 2.5f * y1 + 2 * y2 - 0.5f * y3, c3 = (y3 - y0) * 0.5f + 1.5f * (y1 - y2);
                x = ((c3 * f + c2) * f + c1) * f + y1;
            }
            mono[i] += x * env * gain * fade;
            pos += inc;
            env *= mul;
            if (step > 0) {
                if (hold > 0) hold--;
                else if ((fade -= step) <= 0) { v.on = false; break; }
            }
        }
        v.pos = pos;
        v.env = env;
        v.fade = fade;
        v.fadeWait = hold;
        if (env < 2e-5f) v.on = false;
    }
}
