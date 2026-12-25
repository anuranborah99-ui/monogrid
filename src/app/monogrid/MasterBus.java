package app.monogrid;

/**
 * The end of the mixer: shared echo and reverb, tone, filter, glue, warmth, width, volume and loudness.
 * Every stage does exactly nothing at its neutral setting.
 */
final class MasterBus {
    private static final int SR = Synth.SR, BLOCK = 256;
    /** -0.5 dB below full scale. Nothing leaves louder. */
    static final float CEILING = 0.944f;
    private static final float KNEE = 0.8f;

    // ---- small shared maths ----

    /** 0 to 1, and 0 for anything that is not a number. */
    static float unit(float v) { return v > 0 ? v < 1 ? v : 1 : 0; }

    /** Cheap curve close to tanh. */
    static float soft(float x) {
        if (x > 3) return 1;
        if (x < -3) return -1;
        float q = x * x;
        return x * (27 + q) / (27 + 9 * q);
    }

    /** Untouched up to knee, then rounded so that nothing passes top. */
    static float clip(float x, float knee, float top) {
        float a = Math.abs(x);
        if (a <= knee) return x;
        float w = top - knee, y = knee + w * soft((a - knee) / w);
        return x < 0 ? -y : y;
    }

    private static float pole(double hz) { return (float) (1 - Math.exp(-2 * Math.PI * hz / SR)); }

    /** One knob, two filters: left of the middle closes a low-pass, right of it opens a high-pass, and the middle is the plain signal. */
    static final class Sweep {
        private final Synth.Svf l = new Synth.Svf(), r = new Synth.Svf();
        private float at = 0.5f, wet, want;
        private boolean high;

        void reset(float v) { at = unit(v); wet = 0; }

        void run(float[] a, float[] b, int n, float v, double q) {
            v = unit(v);
            if (Math.abs(v - at) < 1e-5f) at = v;
            if (at == v && Math.abs(v - 0.5f) <= 0.004f && wet <= 0) return;
            for (int from = 0; from < n; from += 8) {
                int to = Math.min(n, from + 8);
                if (at != v || wet != want || from == 0) {
                    at += (v - at) * 0.025f;
                    float off = at - 0.5f;
                    if (wet <= 0) { high = off > 0; l.reset(); r.reset(); }
                    // Crossing the middle: leave the old filter before the other one starts.
                    want = off > 0 != high ? 0 : Math.max(0, Math.min(1, (Math.abs(off) - 0.004f) * 40));
                    double x = off > 0 != high ? 0 : Math.abs(off) * 2;
                    l.set(high ? 22 * Math.pow(400, x) : 19000 * Math.pow(1 / 260.0, x), 0.707 + (q - 0.707) * Math.min(1, x * 5));
                    r.copyFrom(l);
                }
                int mode = high ? 2 : 0;
                float step = Math.max(-0.006f, Math.min(0.006f, (want - wet) / 8));
                for (int i = from; i < to; i++) {
                    wet += step;
                    a[i] += (l.run(a[i], mode) - a[i]) * wet;
                    if (b != null) b[i] += (r.run(b[i], mode) - b[i]) * wet;
                }
                if (Math.abs(wet - want) < 1e-4f) wet = want;
            }
        }
    }

    /**
     * A big, smooth room: the input is smeared by all-pass filters, then circulates in eight delay lines that feed each other.
     * Each line holds one more all-pass and drifts slowly, so echoes pile up densely and no pitch rings out.
     */
    static final class Room {
        private static final int[] LINE = {1433, 1601, 1867, 2053, 2251, 2399, 2617, 2903}, INNER = {211, 263, 337, 389, 443, 521, 587, 641};
        private static final int[] FRONT = {229, 173, 613, 447, 331, 523, 293, 571};
        private static final int MASK = 4095, PASS = 1023;
        private final float[][] line = new float[8][MASK + 1], inner = new float[8][PASS + 1], front = new float[8][PASS + 1];
        private final float[] pre = new float[1024], damp = new float[8], y = new float[8], gain = new float[8], far = new float[8], farStep = new float[8];
        private final double[] turn = {0, 0.13, 0.29, 0.41, 0.53, 0.67, 0.79, 0.91};
        private int at;
        private float cut, bright, scale = -1, was = -1;

        void clear() {
            for (int i = 0; i < 8; i++) {
                java.util.Arrays.fill(line[i], 0);
                java.util.Arrays.fill(inner[i], 0);
                java.util.Arrays.fill(front[i], 0);
                damp[i] = 0;
            }
            java.util.Arrays.fill(pre, 0);
            cut = bright = 0;
        }

        /** Seconds until the sound has fallen by 60 dB. */
        static double seconds(float size) { return 0.35 * Math.pow(25, size); }

        /** Adds the room's answer to in to l and r. */
        void run(float[] in, float[] l, float[] r, int n, float size, float tone, float level) {
            float goal = 0.5f + 0.5f * size;
            if (scale < 0) { scale = goal; for (int j = 0; j < 8; j++) far[j] = LINE[j] * scale; }
            scale += (goal - scale) * 0.004f;
            double fade = -6.9078 / (SR * seconds(size));
            float sum = 0;
            for (int j = 0; j < 8; j++) {
                turn[j] += n * (0.23 + 0.107 * j) / SR;
                turn[j] -= (int) turn[j];
                double x = turn[j] * 4 - 2, wave = x * (2 - Math.abs(x)); // near enough a sine
                farStep[j] = (float) ((LINE[j] * scale + 9 * wave - far[j]) / n);
                gain[j] = (float) Math.exp(fade * (LINE[j] * scale + INNER[j]));
                sum += 1 - gain[j] * gain[j];
            }
            // Long rooms gather energy, so they are turned down to stay as loud as short ones.
            float out = level * 0.62f * (float) Math.sqrt(sum / 8 + 0.02);
            if (was < 0) was = out;
            float loud = was, step = (out - was) / n;
            was = out;
            float lp = pole(2100 * Math.pow(9, tone)), hp = pole(150), open = pole(5200 + 9000 * tone);
            float[] y = this.y, damp = this.damp, gain = this.gain, far = this.far;
            for (int i = 0; i < n; i++) {
                int at = this.at;
                pre[at & 1023] = in[i] + 1e-18f;
                float x = pre[at - 480 & 1023];
                cut += (x - cut) * hp;
                x -= cut;
                bright += (x - bright) * open;
                x = bright;
                for (int j = 0; j < 4; j++) x = pass(front[j], at, FRONT[j], x, j < 2 ? 0.72f : 0.6f);
                float a = pass(front[5], at, FRONT[5], pass(front[4], at, FRONT[4], x, 0.6f), 0.6f);
                float b = pass(front[7], at, FRONT[7], pass(front[6], at, FRONT[6], x, 0.6f), 0.6f);
                for (int j = 0; j < 8; j++) {
                    far[j] += farStep[j];
                    int k = (int) far[j];
                    float f = far[j] - k;
                    float[] d = line[j];
                    float p = d[at - k & MASK], q = d[at - k - 1 & MASK];
                    damp[j] += (p + (q - p) * f - damp[j]) * lp;
                    y[j] = pass(inner[j], at, INNER[j], damp[j] * gain[j], 0.5f);
                }
                loud += step;
                float o0 = y[0] + y[1], o1 = y[0] - y[1], o2 = y[2] + y[3], o3 = y[2] - y[3], o4 = y[4] + y[5], o5 = y[4] - y[5], o6 = y[6] + y[7], o7 = y[6] - y[7];
                float p0 = o0 + o2, p1 = o1 + o3, p2 = o0 - o2, p3 = o1 - o3, p4 = o4 + o6, p5 = o5 + o7, p6 = o4 - o6, p7 = o5 - o7;
                float g = 0.35355339f;
                line[0][at & MASK] = a + (p0 + p4) * g;
                line[1][at & MASK] = b + (p1 + p5) * g;
                line[2][at & MASK] = b - (p2 + p6) * g;
                line[3][at & MASK] = a - (p3 + p7) * g;
                line[4][at & MASK] = a + (p0 - p4) * g;
                line[5][at & MASK] = b + (p1 - p5) * g;
                line[6][at & MASK] = -b + (p2 - p6) * g;
                line[7][at & MASK] = -a + (p3 - p7) * g;
                l[i] += (y[0] + y[2] - y[5] + y[6] + 0.5f * (y[3] - y[4]) + a * 0.25f) * loud;
                r[i] += (y[1] - y[3] + y[4] + y[7] + 0.5f * (y[2] - y[5]) + b * 0.25f) * loud;
                this.at = at + 1;
            }
        }

        private static float pass(float[] b, int at, int late, float x, float g) {
            float d = b[at - late & PASS], v = x - d * g;
            b[at & PASS] = v;
            return d + v * g;
        }
    }

    // ---- state ----

    private final float[] echoL = new float[SR * 6 + 64], echoR = new float[SR * 6 + 64];
    private int echoAt;
    private double echoFar = -1, echoOld;
    private int echoSwap;
    private float lowL, lowR, highL, highR, repeat, echoTone = -1;
    private static final int SWAP = SR / 12;

    private final Room reverb = new Room();
    private final Sweep filter = new Sweep();
    private final float[] send = new float[BLOCK];
    private float size = -1, roomTone;

    private float bassL, bassR, airL, airR, bassGain, airGain;
    private double keyLow, keyLow2, squeezeFast, squeezeSlow;
    private float glueGain = 1, glue;
    private float warmth, dcL, dcR, wide = 1, narrow, side1, side2, volume = -1, loud;
    private double fast, slow;
    private int hold;
    private float limit = 1;

    private void reset() {
        java.util.Arrays.fill(echoL, 0);
        java.util.Arrays.fill(echoR, 0);
        reverb.clear();
        filter.reset(0.5f);
        lowL = lowR = highL = highR = bassL = bassR = airL = airR = dcL = dcR = side1 = side2 = 0;
        keyLow = keyLow2 = squeezeFast = squeezeSlow = fast = slow = 0;
        glueGain = limit = 1;
        hold = 0;
    }

    /** echo and room are the mono send busses. Everything ends up in l and r. */
    void run(float[] m, float[] l, float[] r, float[] echo, float[] room, double bpm, int n) {
        echo(m, l, r, echo, room, bpm, n);
        if (size < 0) { size = unit(m[Params.M_ROOM_SIZE]); roomTone = unit(m[Params.M_ROOM_TONE]); }
        size += (unit(m[Params.M_ROOM_SIZE]) - size) * 0.03f;
        roomTone += (unit(m[Params.M_ROOM_TONE]) - roomTone) * 0.1f;
        reverb.run(send, l, r, n, size, roomTone, 1);
        tone(m, l, r, n);
        filter.run(l, r, n, m[Params.M_FILTER], 1.3);
        glue(m, l, r, n);
        shape(m, l, r, n);
        loudness(m, l, r, n);
        float sum = 0;
        for (int i = 0; i < n; i++) sum += l[i] + r[i];
        if (sum - sum != 0) { // something broke upstream: start clean rather than stay silent
            reset();
            for (int i = 0; i < n; i++) l[i] = r[i] = 0;
        }
    }

    /** Ping-pong echo in time with the song. Small changes of time glide like tape, big ones cross over. */
    private void echo(float[] m, float[] l, float[] r, float[] in, float[] room, double bpm, int n) {
        int size = echoL.length, pick = Math.max(0, Math.min(Params.DIVISION.length - 1, Math.round(m[Params.M_ECHO_TIME])));
        double want = Params.DIVISION[pick] * SR * 15.0 / Math.max(20, Math.min(400, bpm));
        while (want > size - 8) want /= 2;
        if (echoFar < 0) echoFar = want;
        if (Math.abs(want - echoFar) > SR * 0.3 && echoSwap == 0) {
            echoOld = echoFar;
            echoFar = want;
            echoSwap = SWAP;
        }
        if (echoTone < 0) echoTone = unit(m[Params.M_ECHO_TONE]);
        echoTone += (unit(m[Params.M_ECHO_TONE]) - echoTone) * 0.05f;
        float tone = echoTone, fb = unit(m[Params.M_ECHO_REPEAT]) * 0.93f, df = (fb - repeat) / n;
        float lp = pole(tone < 0.5f ? 900 * Math.pow(12, tone * 2) : 10800 * Math.pow(1.5, tone * 2 - 1)), hp = pole(tone < 0.5f ? 90 : 90 * Math.pow(9, tone * 2 - 1));
        for (int i = 0; i < n; i++) {
            repeat += df;
            double move = (want - echoFar) * 0.00025;
            echoFar += Math.max(-0.9, Math.min(0.5, move));
            float a = read(echoL, echoFar), b = read(echoR, echoFar);
            if (echoSwap > 0) {
                float x = echoSwap-- / (float) SWAP;
                a += (read(echoL, echoOld) - a) * x;
                b += (read(echoR, echoOld) - b) * x;
            }
            lowL += (a - lowL) * lp;
            lowR += (b - lowR) * lp;
            highL += (lowL - highL) * hp;
            highR += (lowR - highR) * hp;
            a = lowL - highL;
            b = lowR - highR;
            // The rounding keeps long repeats from ever running away.
            echoL[echoAt] = in[i] + 1.6f * soft(b * repeat / 1.6f) + 1e-18f;
            echoR[echoAt] = 1.6f * soft(a * (0.4f + 0.6f * repeat) / 1.6f) + 1e-18f;
            if (++echoAt == size) echoAt = 0;
            l[i] += a;
            r[i] += b;
            send[i] = room[i] + (a + b) * 0.09f;
        }
    }

    private float read(float[] b, double far) {
        double p = echoAt - far;
        if (p < 0) p += b.length;
        int a = (int) p;
        if (a >= b.length) a = b.length - 1;
        float f = (float) (p - a);
        return b[a] + (b[a + 1 == b.length ? 0 : a + 1] - b[a]) * f;
    }

    /** Gentle shelves around 150 Hz and 5 kHz, up to 9 dB either way. */
    private void tone(float[] m, float[] l, float[] r, int n) {
        float lo = (float) Math.pow(10, (unit(m[Params.M_LOW]) - 0.5) * 0.9) - 1, hi = (float) Math.pow(10, (unit(m[Params.M_HIGH]) - 0.5) * 0.9) - 1;
        if (Math.abs(lo) < 1e-5f) lo = 0;
        if (Math.abs(hi) < 1e-5f) hi = 0;
        float dl = (lo - bassGain) / n, dh = (hi - airGain) / n, kl = LOW, kh = AIR;
        for (int i = 0; i < n; i++) {
            bassGain += dl;
            airGain += dh;
            bassL += (l[i] - bassL) * kl;
            bassR += (r[i] - bassR) * kl;
            airL += (l[i] - airL) * kh;
            airR += (r[i] - airR) * kh;
            l[i] += bassL * bassGain + (l[i] - airL) * airGain;
            r[i] += bassR * bassGain + (r[i] - airR) * airGain;
        }
        bassGain = lo;
        airGain = hi;
    }

    private static final float LOW = pole(150), AIR = pole(5000), KEY = pole(90), MONO = pole(150);

    /** Bus compressor: slow enough to let drums through, and a release that adapts to the music. */
    private void glue(float[] m, float[] l, float[] r, int n) {
        float amount = unit(m[Params.M_GLUE]);
        if (amount < 0.001f) amount = 0;
        if (amount == 0 && glue == 0) { glueGain = 1; squeezeFast = squeezeSlow = 0; return; }
        glue += (amount - glue) * 0.1f;
        if (amount == 0 && glue < 0.0005f) glue = 0;
        double line = -9 - 13 * glue, ratio = 0.35 + 0.3 * glue; // threshold in dB, share taken off above it
        for (int from = 0; from < n; from += 16) {
            int to = Math.min(n, from + 16);
            double e = 0;
            for (int i = from; i < to; i++) {
                double x = l[i], y = r[i];
                keyLow += (x - keyLow) * KEY;
                keyLow2 += (y - keyLow2) * KEY;
                x -= keyLow * 0.8;
                y -= keyLow2 * 0.8;
                e = Math.max(e, Math.max(Math.abs(x), Math.abs(y)));
            }
            double over = 20 * Math.log10(e + 1e-9) - line, want = over < -4 ? 0 : over < 4 ? (over + 4) * (over + 4) / 16 * ratio : over * ratio;
            want = Math.min(18, want);
            double k = (to - from) / (double) SR;
            squeezeFast += (want - squeezeFast) * k / (want > squeezeFast ? 0.022 : 0.09);
            squeezeSlow += (want - squeezeSlow) * k / (want > squeezeSlow ? 0.25 : 0.8);
            double down = Math.max(squeezeFast, squeezeSlow * 0.8), up = 5.2 * glue; // steady make-up gain
            float g = (float) Math.pow(10, (Math.min(1, glue * 20) * -down + up) / 20), step = (g - glueGain) / (to - from);
            for (int i = from; i < to; i++) {
                glueGain += step;
                l[i] *= glueGain;
                r[i] *= glueGain;
            }
        }
    }

    /** Warmth and width. */
    private void shape(float[] m, float[] l, float[] r, int n) {
        float w = unit(m[Params.M_DRIVE]);
        if (w < 0.001f) w = 0;
        if (w > 0 || warmth > 0) {
            float d = (w - warmth) / n;
            for (int i = 0; i < n; i++) {
                warmth += d;
                float pre = 0.35f + 1.9f * warmth * warmth, up = 1 + 0.25f * warmth, wet = Math.min(1, warmth * 5);
                l[i] = warm(l[i], pre, up, wet, true);
                r[i] = warm(r[i], pre, up, wet, false);
            }
            warmth = w;
        }
        float want = unit(m[Params.M_WIDTH]) * 2, tight = Math.min(1, Math.abs(want - 1) * 4), dw = (want - wide) / n, dt = (tight - narrow) / n;
        for (int i = 0; i < n; i++) {
            float s = (l[i] - r[i]) * 0.5f;
            side1 += (s - side1) * MONO;
            side2 += (side1 - side2) * MONO;
            wide += dw;
            narrow += dt;
            float add = (wide - 1) * (s - side2) - narrow * side2;
            l[i] += add;
            r[i] -= add;
        }
        wide = want;
        narrow = tight;
    }

    /** Soft saturation with a little second harmonic, whose DC is taken out again. */
    private float warm(float x, float pre, float up, float wet, boolean left) {
        float y = soft(x * pre) / pre, sq = soft(x * 0.6f);
        sq *= sq;
        float dc = left ? dcL : dcR;
        dc += (sq - dc) * 0.0008f;
        if (left) dcL = dc;
        else dcR = dc;
        return x + (y * up + (sq - dc) * 0.16f * warmth - x) * wet;
    }

    /**
     * Volume, then gain into a limiter without look-ahead: it catches the loudest moment, holds it, lets go quickly after a single hit
     * and slowly after a long loud passage. What slips past in the first half millisecond is rounded off.
     */
    private void loudness(float[] m, float[] l, float[] r, int n) {
        float v = unit(m[Params.M_VOLUME]) / 0.8f;
        v *= v;
        if (Math.abs(v - 1) < 1e-4f) v = 1;
        float push = (float) Math.pow(10, Math.pow(unit(m[Params.M_LOUD]), 1.5) * 12 / 20);
        if (volume < 0) { volume = v; loud = push; }
        // The louder it is set, the more the peaks lean on the rounding and the sooner the limiter lets go.
        float share = unit(m[Params.M_LOUD]), line = KNEE * (1 + 0.3f * share * share);
        double let = Math.exp(-1 / (SR * (0.09 - 0.04 * share)));
        float dv = (v - volume) / n, dp = (push - loud) / n;
        for (int i = 0; i < n; i++) {
            volume += dv;
            loud += dp;
            float g = volume * loud, a = l[i] * g, b = r[i] * g, top = Math.max(Math.abs(a), Math.abs(b));
            if (top >= fast) { fast = Math.min(top, 1e6f); hold = 520; }
            else if (hold > 0) hold--;
            else fast *= let;
            slow += (fast - slow) * (fast > slow ? 0.00012 : 0.00003);
            float need = (float) (line / Math.max(line, Math.max(fast, slow * 0.92)));
            limit += (need - limit) * (need < limit ? 0.05f : 0.004f);
            if (limit > 0.999999f) limit = 1;
            l[i] = clip(a * limit, KNEE, CEILING);
            r[i] = clip(b * limit, KNEE, CEILING);
        }
        volume = v;
        loud = push;
    }
}
