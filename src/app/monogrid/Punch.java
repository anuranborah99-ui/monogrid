package app.monogrid;

/**
 * Sixteen effects for the finished mix, held down while playing. All of them follow the song's clock and fade in and out within milliseconds.
 * The first eight and Rush play a tape that always records the mix; the others follow it in a row, so any combination works.
 */
final class Punch {
    static final String[] NAMES = {"Repeat 1/4", "Repeat 1/8", "Repeat 1/16", "Repeat 1/32", "Reverse", "Tape stop", "Half speed", "Scratch",
        "Filter down", "Filter up", "Echo out", "Reverb wash", "Gate", "Wobble", "Crush", "Rush"};
    static final int COUNT = 16;
    static final int REVERSE = 4, STOP = 5, HALF = 6, SCRATCH = 7, DOWN = 8, UP = 9, ECHO = 10, WASH = 11, GATE = 12, WOBBLE = 13, CRUSH = 14, RUSH = 15;

    /** One bit per effect: 1 << index. */
    volatile int live;
    /**
     * Position on the touch pad, 0 to 1. Filters: how far, resonance. Scratch: where on the record, how wide. Echo out: repeats, brightness.
     * Reverb wash: amount, size. Gate and Wobble: speed, length or resonance. Crush: rate, bits. Rush: speed, pitch (middle is normal).
     */
    volatile float x = 0.5f, y = 0.5f;

    private static final int SR = Synth.SR, SIZE = 1 << 18, MASK = SIZE - 1, JOIN = 160;
    private final float[] tapeL = new float[SIZE], tapeR = new float[SIZE];
    private long write = SIZE; // counts on for ever; the place on the tape is the lowest bits
    private long keep = -1;    // oldest place still needed; the recorder waits rather than wipe it
    private boolean waiting;

    // Two playing heads: the one heard now and the one fading out. A head without tape hears the mix itself.
    private boolean nowTape, wasTape;
    private double nowPos, wasPos, nowRate = 1, wasRate = 1;
    private float nowGain = 1, wasGain = 1, cross, crossStep;

    private int mode, lastRepeat;
    private double start, age, turn, inside, span, stopRate = 1, hand;
    private boolean seenReverse, due;

    private double clock, lastBeat = Double.NaN;
    private float sx = 0.5f, sy = 0.5f;

    private float crushWet, crushL, crushR, crushTurn = 1, gate = 1, gateFirst = 1, wobWet, downWet, upWet;
    private double downAt, upAt;
    private final Synth.Svf wobL = new Synth.Svf(), wobR = new Synth.Svf(), downL = new Synth.Svf(), downR = new Synth.Svf(),
            down2L = new Synth.Svf(), down2R = new Synth.Svf(), upL = new Synth.Svf(), upR = new Synth.Svf();

    private static final int ECHO_MASK = 65535;
    private final float[] lineL = new float[ECHO_MASK + 1], lineR = new float[ECHO_MASK + 1];
    private final float[] pastL = new float[ECHO_MASK + 1], pastR = new float[ECHO_MASK + 1];
    private int lineAt, lineLen = 1, feed, pastAt, quiet;
    private boolean echoHeld, echoRings;
    private float dry = 1, feedGain, back = 0.7f, loL, loR;

    private final MasterBus.Room room = new MasterBus.Room();
    private final float[] send = new float[256];
    private float washSend, washDry = 1;
    private int washTail;

    void run(float[] l, float[] r, int n, double bpm, double beat, boolean playing) {
        int on = live;
        double perBeat = SR * 60.0 / Math.max(20, Math.min(400, bpm));
        if (beat != lastBeat && beat - beat == 0) clock = beat; // the song moves: follow it
        lastBeat = beat;
        sx += (MasterBus.unit(x) - sx) * 0.12f;
        sy += (MasterBus.unit(y) - sy) * 0.12f;
        tape(on, l, r, n, perBeat);
        crush((on >> CRUSH & 1) != 0, l, r, n);
        gate((on >> GATE & 1) != 0, l, r, n, perBeat);
        wobble((on >> WOBBLE & 1) != 0, l, r, n, perBeat);
        filters(on, l, r, n, perBeat);
        echoOut((on >> ECHO & 1) != 0, l, r, n, perBeat);
        wash((on >> WASH & 1) != 0, l, r, n);
        for (int i = 0; i < n; i++) {
            l[i] = MasterBus.clip(l[i], MasterBus.CEILING, 0.985f);
            r[i] = MasterBus.clip(r[i], MasterBus.CEILING, 0.985f);
        }
        clock += n / perBeat;
    }

    // ---- tape ----

    private static final int NONE = 0, LOOP = 1, ONLY_STOP = 2, ONLY_HALF = 3, ONLY_REVERSE = 4, HAND = 5;

    /** Moves the playing head somewhere else and lets the old place fade out. */
    private void jump(boolean tape, double pos, double length) {
        wasTape = nowTape;
        wasPos = nowPos;
        wasRate = nowRate;
        wasGain = nowGain;
        nowTape = tape;
        nowPos = pos;
        nowGain = 1;
        cross = 1;
        crossStep = (float) (1 / Math.max(8, Math.min(JOIN, length / 3)));
    }

    private float read(float[] t, double pos) {
        long a = (long) Math.floor(pos);
        float f = (float) (pos - a);
        if (f == 0) return t[(int) a & MASK];
        float p = t[(int) (a - 1) & MASK], q = t[(int) a & MASK], u = a + 1 < write ? t[(int) (a + 1) & MASK] : q;
        float v = a + 2 < write ? t[(int) (a + 2) & MASK] : 2 * u - q; // the very end of the tape
        return (((v - p) * 0.5f + 1.5f * (q - u)) * f + p - 2.5f * q + 2 * u - 0.5f * v) * f * f + (u - p) * 0.5f * f + q;
    }

    private void tape(int on, float[] l, float[] r, int n, double perBeat) {
        int repeats = on & 15, rush = on >> RUSH & 1;
        boolean reverse = (on >> REVERSE & 1) != 0, stop = (on >> STOP & 1) != 0, half = (on >> HALF & 1) != 0;
        int want = (on >> SCRATCH & 1) != 0 ? HAND : repeats != 0 || rush != 0 ? LOOP : stop ? ONLY_STOP : half ? ONLY_HALF : reverse ? ONLY_REVERSE : NONE;
        double grid = rush != 0 ? 0.25 : (repeats & 8) != 0 ? 0.125 : (repeats & 4) != 0 ? 0.25 : (repeats & 2) != 0 ? 0.5 : 1; // the shortest one held
        int which = rush != 0 ? 16 : Integer.highestOneBit(repeats);
        double loop = rush == 0 ? grid * perBeat : 0.25 * perBeat * Math.pow(110 / (0.25 * perBeat), sx * sx * (1.6 - 0.6 * sx));
        double rate = rush != 0 ? Math.pow(2, Math.abs(sy - 0.5f) < 0.03f ? 0 : (sy - 0.5) * 4) : 1;
        if (half) rate *= 0.5;
        if (!stop) stopRate = 1;
        if (want != mode && cross <= 0) {
            switch (want) {
                case LOOP: {
                    // Loop from the last line of the grid. Until its end is reached that is simply the mix, so nothing jumps.
                    double into = Math.rint((clock - Math.floor(clock / grid + 1e-9) * grid) * perBeat);
                    start = write - into;
                    age = into;
                    turn = into;
                    if (rush != 0 || reverse) start -= Math.ceil(grid * perBeat);
                    span = Math.ceil(grid * perBeat);
                    inside = into * rate;
                    jump(true, reverse ? start + loop - inside : start + inside, JOIN * 3);
                    break;
                }
                case ONLY_STOP: jump(true, write, JOIN * 3); break;
                case ONLY_HALF: jump(true, write, JOIN * 3); break;
                case ONLY_REVERSE: jump(true, write - 1, JOIN * 3); break;
                case HAND:
                    start = write - perBeat * 1.2;
                    hand = start + perBeat * (0.25 + 0.5 * sx + Math.sin(Math.PI * 4 * clock) * (0.03 + 0.17 * sy));
                    jump(true, hand, JOIN * 3);
                    nowGain = 0;
                    break;
                default: jump(false, 0, JOIN * 3); nowRate = 1;
            }
            mode = want;
            due = false;
            lastRepeat = which;
            seenReverse = reverse;
        } else if (mode == LOOP && want == LOOP && cross <= 0 && (which != lastRepeat || reverse != seenReverse)) { // another length while held: stay on the grid
            span = Math.ceil(perBeat * 0.25);
            turn = age % loop;
            if (start + (reverse ? loop : rush != 0 ? span : 0) > write) start -= Math.ceil(Math.max(loop, span));
            inside = turn * rate;
            jump(true, reverse ? start + loop - inside : start + inside, loop);
            lastRepeat = which;
            seenReverse = reverse;
        }
        keep = mode == LOOP || mode == HAND ? (long) start - 8 : -1;
        if (mode == NONE && cross <= 0) { // nothing held: only record
            for (int i = 0; i < n; i++) record(l[i], r[i]);
            return;
        }
        double stopStep = 1 / (perBeat * 2), beats = 1 / perBeat, now = clock;
        double every = mode == ONLY_HALF ? 2 : 1;
        for (int i = 0; i < n; i++) {
            float inL = l[i], inR = r[i];
            record(inL, inR);
            long at = write - 1;
            if (stop && stopRate > 0) stopRate = Math.max(0, stopRate - stopStep);
            double before = now;
            now += beats;
            switch (mode) {
                case LOOP: {
                    double go = rate * stopRate;
                    if (turn >= loop && cross <= 0) {
                        turn = turn - loop < loop ? turn - loop : 0;
                        inside = 0;
                        jump(true, reverse ? start + loop : start, loop);
                    } else if (rush != 0 && inside >= span && cross <= 0) {
                        inside -= span;
                        jump(true, reverse ? start + loop : start, Math.min(loop, span / rate));
                    }
                    nowRate = reverse ? -go : go;
                    nowGain = stop ? (float) Math.min(1, stopRate * 6) : 1;
                    turn++;
                    age++;
                    inside += go;
                    break;
                }
                case ONLY_STOP:
                    nowRate = stopRate * (half ? 0.5 : 1);
                    nowGain = (float) Math.min(1, stopRate * 6);
                    break;
                case ONLY_HALF:
                case ONLY_REVERSE:
                    nowRate = mode == ONLY_HALF ? reverse ? -0.5 : 0.5 : -1;
                    if (Math.floor(now / every) != Math.floor(before / every)) due = true;
                    if (due && cross <= 0) { jump(true, at, JOIN * 3); due = false; }
                    break;
                case HAND: {
                    double wave = Math.sin(Math.PI * 4 * now) * (0.03 + 0.17 * sy), to = start + perBeat * (0.25 + 0.5 * sx + wave);
                    double step = (to - hand) * 0.004;
                    hand += step;
                    nowRate = step;
                    nowGain += (Math.min(1, (float) Math.abs(step) * 4) - nowGain) * 0.02f;
                    break;
                }
                default:
            }
            float a = inL, b = inR;
            if (nowTape) {
                double p = Math.min(nowPos, at);
                a = read(tapeL, p) * nowGain;
                b = read(tapeR, p) * nowGain;
                nowPos += nowRate;
            }
            if (cross > 0) {
                float c = inL, d = inR;
                if (wasTape) {
                    double p = Math.min(wasPos, at);
                    c = read(tapeL, p) * wasGain;
                    d = read(tapeR, p) * wasGain;
                    wasPos += wasRate;
                }
                float w = cross * cross * (3 - 2 * cross);
                a += (c - a) * w;
                b += (d - b) * w;
                cross -= crossStep;
            }
            l[i] = a;
            r[i] = b;
        }
    }

    private void record(float a, float b) {
        if (keep >= 0 && write - keep >= SIZE - 8) { waiting = true; return; }
        if (waiting) { // carrying on after a gap: round off its edge
            waiting = false;
            for (int k = 1; k <= 64; k++) {
                tapeL[(int) (write - k) & MASK] *= (k - 1) / 64f;
                tapeR[(int) (write - k) & MASK] *= (k - 1) / 64f;
            }
        }
        tapeL[(int) write & MASK] = a;
        tapeR[(int) write & MASK] = b;
        write++;
    }

    // ---- the row of effects after the tape ----

    private static float toward(float v, boolean on, float step) { return on ? Math.min(1, v + step) : Math.max(0, v - step); }

    /** Fewer samples a second and fewer bits. */
    private void crush(boolean on, float[] l, float[] r, int n) {
        if (!on && crushWet <= 0) { crushTurn = 1; return; }
        float step = 1 / (1.5f + 34 * sx * sx), levels = (float) Math.pow(2, 1.6 + 6.5 * (1 - sy));
        for (int i = 0; i < n; i++) {
            crushTurn += step;
            if (crushTurn >= 1) {
                crushTurn -= (int) crushTurn;
                crushL = Math.round(l[i] * levels) / levels;
                crushR = Math.round(r[i] * levels) / levels;
            }
            crushWet = toward(crushWet, on, 1 / 240f);
            l[i] += (crushL - l[i]) * crushWet;
            r[i] += (crushR - r[i]) * crushWet;
        }
    }

    private static final double[] GATES = {0.5, 1 / 3.0, 0.25, 1 / 6.0, 0.125}, WOBBLES = {1, 0.75, 0.5, 1 / 3.0, 0.25};

    private static double pick(double[] list, float v) { return list[Math.min(list.length - 1, (int) (v * list.length))]; }

    private void gate(boolean on, float[] l, float[] r, int n, double perBeat) {
        if (!on && gate > 0.9999f) { gate = gateFirst = 1; return; }
        double every = pick(GATES, sx), open = 0.15 + 0.7 * sy;
        for (int i = 0; i < n; i++) {
            double p = (clock + i / perBeat) / every;
            float to = !on || p - Math.floor(p) < open ? 1 : 0;
            gateFirst += (to - gateFirst) * 0.02f;
            gate += (gateFirst - gate) * 0.02f;
            l[i] *= gate;
            r[i] *= gate;
        }
    }

    private void wobble(boolean on, float[] l, float[] r, int n, double perBeat) {
        if (!on && wobWet <= 0) return;
        if (wobWet <= 0) { wobL.reset(); wobR.reset(); }
        double every = pick(WOBBLES, sx), q = 0.9 + 4.6 * sy;
        for (int i = 0; i < n; i++) {
            if ((i & 15) == 0) {
                double p = (clock + i / perBeat) / every;
                wobL.set(150 * Math.pow(46, 0.5 + 0.5 * Math.cos(2 * Math.PI * p)), q);
                wobR.copyFrom(wobL);
            }
            wobWet = toward(wobWet, on, 1 / 400f);
            l[i] += (wobL.run(l[i], 0) - l[i]) * wobWet;
            r[i] += (wobR.run(r[i], 0) - r[i]) * wobWet;
        }
    }

    /** Both glide from open to the finger's place in about half a beat. */
    private void filters(int on, float[] l, float[] r, int n, double perBeat) {
        boolean down = (on >> DOWN & 1) != 0, up = (on >> UP & 1) != 0;
        double glide = 1 - Math.exp(-8 / (perBeat * 0.18)), q = 0.1 + 3.2 * sy;
        if (down || downWet > 0) {
            if (downWet <= 0) { downAt = 0; downL.reset(); downR.reset(); down2L.reset(); down2R.reset(); }
            for (int i = 0; i < n; i++) {
                if ((i & 7) == 0) {
                    if (down) downAt += (sx - downAt) * glide;
                    double hz = 19000 * Math.pow(1 / 420.0, downAt);
                    downL.set(hz, 0.6);
                    downR.copyFrom(downL);
                    down2L.set(hz, 0.707 + q * Math.min(1, downAt * 4));
                    down2R.copyFrom(down2L);
                }
                downWet = toward(downWet, down, 1 / 400f);
                l[i] += (down2L.run(downL.run(l[i], 0), 0) - l[i]) * downWet;
                r[i] += (down2R.run(downR.run(r[i], 0), 0) - r[i]) * downWet;
            }
        }
        if (up || upWet > 0) {
            if (upWet <= 0) { upAt = 0; upL.reset(); upR.reset(); }
            for (int i = 0; i < n; i++) {
                if ((i & 7) == 0) {
                    if (up) upAt += (sx - upAt) * glide;
                    upL.set(22 * Math.pow(330, upAt), 0.707 + q * Math.min(1, upAt * 4));
                    upR.copyFrom(upL);
                }
                upWet = toward(upWet, up, 1 / 400f);
                l[i] += (upL.run(l[i], 2) - l[i]) * upWet;
                r[i] += (upR.run(r[i], 2) - r[i]) * upWet;
            }
        }
    }

    /** The mix drops away and only its last three sixteenths keep coming back. */
    private void echoOut(boolean on, float[] l, float[] r, int n, double perBeat) {
        if (on && !echoHeld) {
            if (!echoRings) { lineLen = Math.min(ECHO_MASK - 1, (int) (perBeat * 0.75)); java.util.Arrays.fill(lineL, 0); java.util.Arrays.fill(lineR, 0); loL = loR = 0; }
            feed = lineLen;
            echoRings = true;
        }
        echoHeld = on;
        for (int i = 0; i < n; i++) { // always remember the mix, so the first repeat is there at once
            pastL[pastAt + i & ECHO_MASK] = l[i];
            pastR[pastAt + i & ECHO_MASK] = r[i];
        }
        int past = pastAt - lineLen;
        pastAt += n;
        if (!echoRings) return;
        float goal = on ? 0.5f + 0.45f * sx : 0.45f, lp = 0.12f + 0.6f * sy, top = 0;
        for (int i = 0; i < n; i++) {
            float a = lineL[lineAt - lineLen & ECHO_MASK], b = lineR[lineAt - lineLen & ECHO_MASK];
            // The first repeat comes straight from the mix as it was before the press.
            back += (goal - back) * 0.005f;
            boolean open = feed > 0 && on;
            if (feed > 0) feed--;
            feedGain = toward(feedGain, open && feed > 200, 1 / 200f);
            float freshL = 0, freshR = 0;
            if (feedGain > 0) {
                freshL = pastL[past + i & ECHO_MASK] * feedGain;
                freshR = pastR[past + i & ECHO_MASK] * feedGain;
            }
            float outL = a + freshL, outR = b + freshR;
            loL += (outL - loL) * lp;
            loR += (outR - loR) * lp;
            lineL[lineAt & ECHO_MASK] = 1.4f * MasterBus.soft(loR * back / 1.4f) + 1e-18f;
            lineR[lineAt & ECHO_MASK] = 1.4f * MasterBus.soft(loL * back / 1.4f) + 1e-18f;
            lineAt++;
            dry += ((on ? 0 : 1) - dry) * 0.006f;
            l[i] = l[i] * dry + outL;
            r[i] = r[i] * dry + outR;
            top = Math.max(top, Math.abs(outL) + Math.abs(outR));
        }
        quiet = top < 1e-4f ? quiet + n : 0;
        if (!on && quiet > lineLen + SR / 10 && dry > 0.9999f) { echoRings = false; quiet = 0; dry = 1; }
    }

    private void wash(boolean on, float[] l, float[] r, int n) {
        if (on) washTail = SR * 9;
        else if (washTail <= 0) { washDry = 1; return; }
        else washTail -= n;
        float size = 0.55f + 0.4f * sy;
        for (int i = 0; i < n; i++) {
            washSend += ((on ? 0.5f + 0.5f * sx : 0) - washSend) * 0.002f;
            washDry += ((on ? 1 - 0.9f * sx : 1) - washDry) * 0.0015f;
            send[i] = (l[i] + r[i]) * 0.5f * washSend;
            l[i] *= washDry;
            r[i] *= washDry;
        }
        room.run(send, l, r, n, size, 0.55f, 1.3f);
        if (washTail <= 0) room.clear();
    }
}
