package app.monogrid;

import java.util.Arrays;
import java.util.Random;

/**
 * The clock: plays clips and the song, hands notes to the instruments and mixes the tracks. Plain Java without
 * Android calls or allocation while rendering, so the same code plays live, exports files and runs in tests.
 */
final class Engine implements Pool.Job {
    static final int SR = Synth.SR, BLOCK = 64;
    /** Most blocks worked out in one go. */
    private static final int BURST = 4, SPAN = BLOCK * BURST, TRACKS = Project.MAX_TRACKS, NONE = -2;

    volatile Project project;
    /** Follow the timeline rather than the clip grid. */
    volatile boolean song;
    /** Go round at the end of the song, or between loopFrom and loopTo (in bars) when loopTo is larger. */
    volatile boolean loop = true, ended;
    volatile int loopFrom, loopTo;
    /** Where the song starts from when play is pressed, in bars. */
    volatile int startBar;
    /** Position to start from instead, in ticks, when another device says so. Used once. */
    volatile double startTick = -1;
    /** Tempo given by another device, or 0 for the song's own. */
    volatile double follow;
    /** Collects notes and clock for other devices while it is set. */
    volatile Outbox outbox;
    /** Pulses a beat on the left side for gear without MIDI, with the music on the right. 0 is off. */
    volatile int pulse;
    private double clockPos, pulsePos;
    private boolean told;
    private int pulseLeft;
    /** Clips change on multiples of this many steps. */
    volatile int launchSteps = 16;
    volatile boolean click;
    /** Catches sound while it is set. */
    volatile Tape tape;
    /** A recording to listen to on its own, or null. */
    volatile Audition audition;

    static final class Audition {
        final float[] l, r;
        final int to;
        /** Next frame. At the end it equals {@link #to}. */
        volatile int at;
        volatile boolean stop;
        Audition(Samples.Take t, int from, int to) { l = t.l; r = t.r == null ? t.l : t.r; at = from; this.to = Math.min(to, l.length); have = l.length; }

        /** Frames that are ready so far, for a sound that is still being made while it plays. */
        volatile int have;
        Audition(float[] l, float[] r) { this.l = l; this.r = r; to = l.length; }

        /** Frames to play next, none while the maker is behind. */
        int next() {
            int n = Math.min(BLOCK, to - at);
            return have < to && have - at < (at == 0 ? SR / 3 : n) ? 0 : n;
        }
    }
    final Punch punch = new Punch();
    /** Renders one track alone, with its share of echo and reverb. -1 for the mix. */
    int stem = -1;
    Pool pool;
    /** Lighten sounds when the phone falls behind. Off for exports. */
    boolean live;
    /** Share of the available time that rendering takes, 0 to 1. */
    volatile float load;

    final float[] scope = new float[2048];
    volatile int scopePos;
    final float[] peakL = new float[TRACKS], peakR = new float[TRACKS];
    volatile float outL, outR;

    private final Player[] players = new Player[TRACKS];
    private final MasterBus bus = new MasterBus();
    private final float[] sumL = new float[BLOCK], sumR = new float[BLOCK], sumEcho = new float[BLOCK], sumRoom = new float[BLOCK];
    private final float[] masterNow = new float[Params.MASTER_COUNT];
    private final float[] duck = new float[SPAN];
    private float duckEnv, duckSmooth, scopeSum;
    private final float[] fifo = new float[SPAN * 2];
    private int fifoAt, fifoEnd;
    private int blocks;
    private Project now;
    private final double[] blockTick = new double[BURST + 1];
    private boolean moving;
    private final Random random;
    private int noteId;
    private float clickEnv;
    private double clickPhase, clickHz;

    private volatile boolean playing;
    private volatile int startAsk, stopAsk;
    private int startSeen, stopSeen;
    private double tick, freeBeat;
    private volatile long frames;

    // Where the song was at recent frames, so the screen shows what is heard rather than what is being worked out.
    private static final int HIST = 512;
    private final long[] histFrame = new long[HIST];
    private final double[] histTick = new double[HIST];
    private volatile int histCount;

    /** Messages for other devices, each with the frame it belongs to. The audio thread writes, one other thread reads. */
    static final class Outbox {
        static final int NOTE = 0, CLOCK = 1, START = 2, STOP = 3, RESUME = 4, POSITION = 5;
        private static final int SIZE = 2048;
        private final long[] frame = new long[SIZE];
        private final int[] kind = new int[SIZE], track = new int[SIZE], key = new int[SIZE], value = new int[SIZE];
        private volatile int write, read;
        /** Told when something is waiting. */
        volatile Thread reader;

        void add(long frame, int kind, int track, int key, int value) {
            if (write - read >= SIZE) return;
            int i = write & SIZE - 1;
            this.frame[i] = frame; this.kind[i] = kind; this.track[i] = track; this.key[i] = key; this.value[i] = value;
            write++;
        }

        /** Moves the oldest message into {frame, kind, track, key, value}. False when there is none. */
        boolean next(long[] into) {
            if (read == write) return false;
            int i = read & SIZE - 1;
            into[0] = frame[i]; into[1] = kind[i]; into[2] = track[i]; into[3] = key[i]; into[4] = value[i];
            read++;
            return true;
        }
    }

    // Fingers on keys and pads, waiting for the audio thread.
    private static final int RING = 256;
    private final int[] inTrack = new int[RING], inKey = new int[RING], inKind = new int[RING];
    private final boolean[] inOwn = new boolean[RING];
    private final float[] inA = new float[RING], inB = new float[RING];
    private volatile int inWrite;
    private int inRead;
    private static final int PRESS = 0, LIFT = 1, MOVE = 2;

    /** One track's instruments and its place in its clip. */
    private static final class Player {
        final SynthTrack synth;
        final FxRack rack = new FxRack();
        final DrumTrack drums = new DrumTrack();
        Project.Track track;
        final float[] p = new float[Params.COUNT];
        final float[] l = new float[BLOCK], r = new float[BLOCK], in = new float[BLOCK];
        final float[] outL = new float[SPAN], outR = new float[SPAN], echo = new float[SPAN], room = new float[SPAN];
        final boolean[] sounding = new boolean[BURST];
        final double[] clipStep = new double[BURST];
        final Project.Clip[] clipNow = new Project.Clip[BURST];
        volatile int scene = -1, queued = NONE;
        volatile double start;
        float gl, gr, ge, gm, duckNow;
        final Synth.Svf sl = new Synth.Svf(), sr = new Synth.Svf();
        int sweepMode;
        double sweep = 0.5;
        boolean mixed;

        // Hits and note ends waiting for their moment.
        static final int MAX = 512;
        final double[] when = new double[MAX];
        final int[] id = new int[MAX], key = new int[MAX], bend = new int[MAX];
        final float[] vel = new float[MAX]; // 0 marks the end of a note
        /** Path of the pitch and the frames it takes, or null. */
        final byte[][] curve = new byte[MAX][];
        final float[] span = new float[MAX];
        int waiting;

        // Notes of this burst for other devices: frame, key, velocity.
        static final int SENT = 128;
        final long[] sentAt = new long[SENT];
        final int[] sentKey = new int[SENT], sentVel = new int[SENT];
        int sent;

        void send(long at, int key, int vel) {
            if (sent == SENT) return;
            sentAt[sent] = at;
            sentKey[sent] = key;
            sentVel[sent++] = vel;
        }

        Player(long seed) { synth = new SynthTrack(seed); }

        void add(double at, int id, int key, float vel, int bend) {
            if (waiting == MAX) return;
            when[waiting] = at;
            this.id[waiting] = id;
            this.key[waiting] = key;
            this.vel[waiting] = vel;
            curve[waiting] = null;
            this.bend[waiting++] = bend;
        }

        /** Gives the note added last a path for its pitch. */
        void path(byte[] c, double frames) { if (waiting > 0) { curve[waiting - 1] = c; span[waiting - 1] = (float) frames; } }

        void drop(int i) {
            int j = --waiting;
            when[i] = when[j]; id[i] = id[j]; key[i] = key[j]; vel[i] = vel[j]; bend[i] = bend[j]; curve[i] = curve[j]; span[i] = span[j];
        }

        /** Forgets what has not started and ends what has. */
        void hush() {
            for (int i = waiting - 1; i >= 0; i--) {
                if (vel[i] > 0) drop(i);
            }
            for (int i = 0; i < waiting; i++) when[i] = 0;
        }
    }

    Engine(Project p, long seed) {
        project = p;
        random = new Random(seed);
        for (int i = 0; i < TRACKS; i++) players[i] = new Player(seed * 31 + i);
    }

    // ---- control, from the screen ----

    void start() { ended = false; startAsk++; playing = true; }

    void stop() { playing = false; stopAsk++; }

    boolean isPlaying() { return playing; }

    /** Clip a track plays (a scene number) or -1. */
    int sceneOf(int t) { return players[t].scene; }

    /** Clip waiting for the next bar, -1 when the track is about to stop, -2 for nothing. */
    int queuedOf(int t) { return players[t].queued; }

    /** Queues one clip, or -1 to stop the track. Takes effect at once while nothing plays. */
    void launch(int t, int scene) {
        if (playing && !song) { players[t].queued = scene; return; }
        players[t].scene = scene;
        players[t].queued = NONE;
    }

    /** Starts a clip in the middle of the bar, in step with it, for recording into an empty track. */
    void launchNow(int t, int scene, double tick) {
        players[t].start = Math.floor(Math.max(0, tick) / Project.BAR) * Project.BAR;
        players[t].queued = NONE;
        players[t].scene = scene;
    }

    void launchScene(int s) {
        Project.Track[] ts = project.tracks;
        for (int t = 0; t < ts.length; t++) launch(t, ts[t].clips[s] == null ? -1 : s);
    }

    /** Fits the players to another project. */
    void adopt(Project p, int scene) {
        for (int t = 0; t < TRACKS; t++) {
            players[t].queued = NONE;
            players[t].scene = t < p.tracks.length && scene >= 0 && p.tracks[t].clips[scene] != null ? scene : -1;
        }
        project = p;
    }

    /** y: how far a finger has slid. On drums it is the pitch in semitones. */
    void press(int t, int key, float vel, float y) { input(PRESS, t, key, vel, y, true); }

    void lift(int t, int key) { input(LIFT, t, key, 0, 0, true); }

    void move(int t, int key, float y) { input(MOVE, t, key, y, 0, true); }

    /** Notes from another device. They are not sent on to other devices, or two of them could play each other forever. */
    void pressFrom(int t, int key, float vel) { input(PRESS, t, key, vel, 0, false); }

    void liftFrom(int t, int key) { input(LIFT, t, key, 0, 0, false); }

    /** Bends a whole track, in semitones. */
    void bend(int t, float semitones) { if (t >= 0 && t < TRACKS) bend[t] = Math.max(-24, Math.min(24, semitones)); }

    private final float[] bend = new float[TRACKS];

    /** Tempo in use now. */
    double tempo() { double f = follow; return f > 0 ? f : project.bpm; }

    /** From any thread but the audio thread. */
    private synchronized void input(int kind, int t, int key, float a, float b, boolean own) {
        int i = inWrite & RING - 1;
        inKind[i] = kind;
        inTrack[i] = t;
        inKey[i] = key;
        inA[i] = a;
        inB[i] = b;
        inOwn[i] = own;
        inWrite++;
    }

    boolean hasWork() { return playing || inRead != inWrite || audition != null; }

    long framesRendered() { return frames - (fifoEnd - fifoAt) / 2; }

    /** Song or clock position, in ticks, at an output frame. -1 when unknown. */
    double tickAt(long frame) {
        int n = histCount;
        for (int i = n - 1; i >= 0 && i > n - HIST + 8; i--) {
            long at = histFrame[i & HIST - 1];
            if (at <= frame) return histTick[i & HIST - 1] + Math.min(SPAN * 40, frame - at) * perFrame(tempo());
        }
        return -1;
    }

    /** Position inside the clip a track plays, in ticks of that clip, or -1. */
    double clipTick(int t, double tick) {
        Project.Track[] ts = project.tracks;
        if (t >= ts.length || tick < 0 || !playing) return -1;
        double start = players[t].start;
        Project.Clip c;
        if (song) {
            int bar = (int) (tick / Project.BAR);
            Project.Block b = ts[t].at(bar);
            if (b == null) return -1;
            c = ts[t].clips[b.scene];
            start = (b.bar - b.shift) * (double) Project.BAR;
        } else {
            int s = players[t].scene;
            c = s < 0 ? null : ts[t].clips[s];
        }
        if (c == null) return -1;
        double x = (tick - start) * Project.SPEEDS[c.speed], len = c.steps * Project.TICKS;
        return x - Math.floor(x / len) * len;
    }

    static double perFrame(double bpm) { return bpm * 4 * Project.TICKS / (60.0 * SR); }

    float lfo(int t, int i) { return players[t].synth.lfo(i); }

    float[] padPeaks(int t) { return players[t].drums.peak; }

    // ---- audio ----

    /** Fills interleaved stereo and returns the peak level. */
    float render(float[] out, int count) {
        float top = 0;
        for (int i = 0; i < count; ) {
            if (fifoAt >= fifoEnd) {
                long t0 = live ? System.nanoTime() : 0;
                int n = Math.min(BURST, (count - i + BLOCK - 1) / BLOCK);
                burst(n);
                if (live) {
                    float x = (System.nanoTime() - t0) * SR / (1e9f * n * BLOCK);
                    load += (x - load) * (x > load ? 0.1f : 0.01f);
                }
            }
            int n = Math.min(count - i, (fifoEnd - fifoAt) / 2);
            for (int k = 0; k < n * 2; k++) {
                float x = fifo[fifoAt++];
                out[i * 2 + k] = x;
                if (x > top) top = x; else if (-x > top) top = -x;
            }
            i += n;
        }
        return top;
    }

    private void burst(int n) {
        Project p = now = project;
        blocks = n;
        if (startSeen != startAsk) { startSeen = startAsk; begin(p); }
        if (stopSeen != stopAsk) {
            stopSeen = stopAsk;
            for (Player x : players) x.hush();
        }
        for (int t = 0; t < TRACKS; t++) {
            Project.Track want = t < p.tracks.length ? p.tracks[t] : null;
            Player x = players[t];
            for (int j = t + 1; want != null && x.track != want && j < TRACKS; j++) { // a moved track keeps its instrument and place
                if (players[j].track == want) { players[t] = players[j]; players[j] = x; x = players[t]; changed = true; break; }
            }
            if (x.track != want) {
                if (x.track == null || want == null || x.track.role != want.role) { x.synth.kill(); x.drums.kill(); }
                changed = true;
                x.waiting = 0;
                x.synth.release();
                x.track = want;
            }
        }
        double step = perFrame(tempo());
        Outbox out = outbox;
        if (changed && out != null) out.add(frames, Outbox.NOTE, 0, -1, 0); // whatever still sounds on another device ends too
        changed = false;
        moving = playing;
        if (out != null) transport(out);
        for (int b = 0; b < n; b++) {
            blockTick[b] = playing ? tick : freeBeat * 4 * Project.TICKS;
            long f0 = frames + b * BLOCK;
            if (playing) {
                int h = histCount & HIST - 1;
                histFrame[h] = f0;
                histTick[h] = tick;
                histCount++;
                advance(p, f0, step, b);
                if (out != null) clock(out, f0, step);
            }
            for (Player x : players) if (!playing) x.clipNow[b] = null;
            freeBeat += BLOCK * step / (4 * Project.TICKS);
        }
        readInput(p, frames);
        pump(p, n);
        int cap = load > 0.85f ? 2 : load > 0.7f ? 4 : load > 0.55f ? 6 : 9;
        for (int t = 0; t < p.tracks.length; t++) players[t].synth.cap = live ? cap : 9;
        if (pool != null) pool.run(p.tracks.length, this);
        else for (int t = 0; t < p.tracks.length; t++) run(t);
        for (int t = 0; t < TRACKS; t++) {
            Player x = players[t];
            if (out != null) for (int i = 0; i < x.sent; i++) out.add(x.sentAt[i], Outbox.NOTE, t, x.sentKey[i], x.sentVel[i]);
            x.sent = 0;
        }
        if (out != null && out.reader != null) java.util.concurrent.locks.LockSupport.unpark(out.reader);
        Tape catches = tape;
        for (int b = 0; b < n; b++) {
            if (catches != null && catches.track >= 0 && catches.track < p.tracks.length) catches.take(players[catches.track].outL, players[catches.track].outR, b * BLOCK, BLOCK);
            mix(p, b);
            if (catches != null && catches.track < 0) catches.take(sumL, sumR, 0, BLOCK);
        }
        frames += n * BLOCK;
        fifoAt = 0;
        fifoEnd = n * BLOCK * 2;
    }

    private void begin(Project p) {
        tick = song ? (loopTo > loopFrom && (startBar < loopFrom || startBar >= loopTo) ? loopFrom : startBar) * (double) Project.BAR : 0;
        if (startTick >= 0) tick = startTick;
        startTick = -1;
        if (song && tick >= p.songBars() * (double) Project.BAR) tick = 0;
        clockPos = 0;
        pulsePos = 0;
        begun = true;
        freeBeat = tick / (4 * Project.TICKS);
        histCount = 0;
        for (Player x : players) {
            x.hush();
            x.start = 0;
            if (x.queued != NONE) { x.scene = x.queued; x.queued = NONE; }
        }
    }

    private boolean begun, changed;
    volatile boolean join;
    boolean stopping() { return stopSeen != stopAsk; }

    /** Tells other devices that the song began or ended. */
    private void transport(Outbox out) {
        if (join) { join = false; begun = true; }
        if (begun && playing) {
            double place = Math.ceil(tick / Project.TICKS - 1e-9) * Project.TICKS;
            long when = frames + (long) ((place - tick) / perFrame(tempo()));
            clockPos = tick - place;
            if (told) out.add(frames, Outbox.STOP, 0, 0, 0);
            if (place > 0) {
                out.add(when, Outbox.POSITION, 0, 0, (int) (place / Project.TICKS));
                out.add(when, Outbox.RESUME, 0, 0, 0);
            } else out.add(frames, Outbox.START, 0, 0, 0);
            told = true;
        } else if (told && !playing) { out.add(frames, Outbox.STOP, 0, 0, 0); told = false; }
        begun = false;
    }

    /** Clock for other devices: 24 ticks a beat, counted on its own so that a looping song does not disturb it. */
    private void clock(Outbox out, long f0, double step) {
        double to = clockPos + BLOCK * step;
        for (double k = Math.max(0, Math.ceil(clockPos / MidiClock.STEP - 1e-9)) * MidiClock.STEP; k < to - 1e-9; k += MidiClock.STEP) {
            out.add(f0 + (long) ((k - clockPos) / step), Outbox.CLOCK, 0, 0, 0);
        }
        clockPos = to;
    }

    /** Moves the clock over one block and books every note that starts inside it. */
    private void advance(Project p, long f0, double step, int b) {
        double from = tick, to = tick + BLOCK * step;
        if (click && Math.floor(from / 96) != Math.floor((to - 1e-9) / 96) || click && from % 96 < 1e-9) {
            clickEnv = 1;
            clickHz = Math.round(to / 96 - 0.4) % 4 == 0 ? 1600 : 1000;
        }
        if (song) {
            int end = loopTo > loopFrom ? loopTo : p.songBars();
            double stop = end * (double) Project.BAR;
            if (end == 0) { finish(); return; }
            if (from >= stop) { // the end or the loop was moved to before this place
                if (!loop) { finish(); return; }
                from = tick = (loopTo > loopFrom ? loopFrom * (double) Project.BAR : 0) + from % Project.BAR;
                to = from + BLOCK * step;
            }
            boolean over = to >= stop;
            if (over) to = stop;
            for (int t = 0; t < p.tracks.length; t++) scanSong(p, t, from, to, f0, from, step, b);
            if (over) {
                if (!loop) { finish(); return; }
                double rest = tick + BLOCK * step - stop, back = loopTo > loopFrom ? loopFrom * (double) Project.BAR : 0;
                for (int t = 0; t < p.tracks.length; t++) {
                    scanSong(p, t, back, back + rest, f0, back - (stop - from), step, b);
                }
                tick = back + rest;
                return;
            }
            tick = to;
            return;
        }
        double q = Math.max(1, launchSteps) * Project.TICKS, edge = Math.ceil(from / q - 1e-9) * q;
        for (int t = 0; t < p.tracks.length; t++) {
            Player x = players[t];
            if (x.queued != NONE && edge < to) {
                clipScan(p, t, x.scene, x.start, from, Math.max(from, edge), f0, from, step);
                for (int i = x.waiting - 1; i >= 0; i--) if (x.vel[i] > 0 && x.when[i] >= f0 + (edge - from) / step) x.drop(i);
                x.scene = x.queued;
                x.queued = NONE;
                x.start = edge;
                clipScan(p, t, x.scene, x.start, edge, to, f0, from, step);
            } else {
                clipScan(p, t, x.scene, x.start, from, to, f0, from, step);
            }
            place(x, x.scene < 0 ? null : p.tracks[t].clips[x.scene], from - x.start, b);
        }
        tick = to;
    }

    private void finish() {
        playing = false;
        ended = true;
        for (Player x : players) x.hush();
    }

    /** Notes where a clip is at the start of a block, for its moving controls. */
    private static void place(Player x, Project.Clip c, double ticks, int b) {
        x.clipNow[b] = c;
        if (c == null) return;
        double at = Math.max(0, ticks) * Project.SPEEDS[c.speed] / Project.TICKS;
        x.clipStep[b] = at % c.steps;
    }

    private void scanSong(Project p, int t, double from, double to, long f0, double origin, double step, int b) {
        Player x = players[t];
        double at = from;
        boolean placed = false;
        while (at < to - 1e-9) {
            int bar = (int) Math.floor(at / Project.BAR + 1e-9);
            double end = Math.min(to, (bar + 1.0) * Project.BAR);
            Project.Block k = p.tracks[t].at(bar);
            int scene = k == null ? -1 : k.scene;
            double start = k == null ? 0 : (k.bar - k.shift) * (double) Project.BAR;
            x.scene = scene;
            if (!placed) { place(x, scene < 0 ? null : p.tracks[t].clips[scene], at - start, b); placed = true; }
            clipScan(p, t, scene, start, at, end, f0, origin, step);
            at = end;
        }
    }

    /** Books notes of a clip whose moment falls between two ticks. origin is the tick at frame f0. */
    private void clipScan(Project p, int t, int scene, double start, double from, double to, long f0, double origin, double step) {
        if (scene < 0 || to <= from) return;
        Project.Clip c = p.tracks[t].clips[scene];
        if (c == null || !p.audible(t)) return;
        double speed = Project.SPEEDS[c.speed], len = c.steps * Project.TICKS;
        double a = (from - start) * speed, z = (to - start) * speed;
        if (z <= 0) return;
        a = Math.max(0, a);
        double swing = p.master[Params.M_SWING] * 0.5 * Project.TICKS;
        Project.Note[] notes = c.notes;
        long pass = (long) Math.floor(a / len);
        for (double base = pass * len; base < z; base += len, pass++) {
            for (Project.Note n : notes) {
                double at = n.at;
                if (at >= len) break;
                if ((n.at / Project.TICKS & 1) == 1 && !n.free()) at = Math.min(len - 0.01, at + swing);
                at += base;
                if (at < a || at >= z) continue;
                strike(p, t, n, pass, f0 + (at / speed + start - origin) / step, step * speed);
            }
        }
    }

    /** One note of a clip: chance, turns, repeats. rate: clip ticks per frame. */
    private void strike(Project p, int t, Project.Note n, long pass, double at, double rate) {
        if (n.of > 1 && pass % n.of != n.turn - 1) return;
        if (n.chance < 100 && random.nextInt(100) >= n.chance) return;
        Player x = players[t];
        boolean drums = p.tracks[t].drums();
        if (drums && (p.tracks[t].off >> n.key & 1) != 0) return;
        double len = n.len / rate / n.roll;
        for (int i = 0; i < n.roll; i++) {
            float v = n.vel / 100f;
            if (n.roll > 1 && n.ramp != 0) {
                float f = i / (n.roll - 1f), k = n.ramp / 100f;
                v *= k > 0 ? 1 - k * (1 - f) : 1 + k * f;
            }
            int id = noteId = noteId + 1 & 0x3FFFFFFF;
            v = Math.max(0.02f, v);
            x.add(at + i * len, id, n.key, v, n.bend);
            if (n.curve != null && n.roll == 1 && !drums && x.waiting < Player.MAX) x.path(n.curve, len);
            if (!drums) x.add(at + (i + (n.roll > 1 ? 0.85 : 1)) * len, id, n.key, 0, 0);
        }
    }

    private void readInput(Project p, long f0) {
        while (inRead != inWrite) {
            int i = inRead++ & RING - 1, t = inTrack[i], key = inKey[i], id = 0x40000000 | key;
            if (t < 0 || t >= TRACKS) continue;
            Player x = players[t];
            if (inKind[i] == LIFT) x.synth.off(0, id); // also when the track is gone or changed: undo can bring it back
            if (t >= p.tracks.length) continue;
            if (p.tracks[t].drums()) {
                if (inKind[i] == PRESS) x.add(f0, inOwn[i] ? id : FOREIGN, key, Math.max(0.02f, inA[i]), Math.round(inB[i]));
                continue;
            }
            if (inKind[i] == PRESS) x.synth.on(0, key + p.tuning[key % 12] / 100.0, inA[i], id, false, inB[i]);
            else if (inKind[i] != LIFT) { x.synth.slide(id, inA[i]); continue; }
            if (inOwn[i] && outbox != null) x.send(f0, key, inKind[i] == PRESS ? velocity(inA[i]) : 0);
        }
    }

    /** Id of a drum hit that came from another device. */
    private static final int FOREIGN = -2;

    private static int velocity(float v) { return Math.max(1, Math.min(127, Math.round(v * 127))); }

    /** Works out the pump: a dip in level after every kick. */
    private void pump(Project p, int n) {
        float fall = (float) Math.exp(-1 / ((0.05 + 0.5 * p.master[Params.M_PUMP_TIME]) * SR));
        for (int b = 0; b < n; b++) {
            long f0 = frames + b * BLOCK;
            int hit = -1;
            for (int t = 0; t < p.tracks.length; t++) {
                if (!p.tracks[t].drums()) continue;
                Player x = players[t];
                for (int i = 0; i < x.waiting; i++) {
                    if (x.vel[i] > 0 && x.when[i] >= f0 && x.when[i] < f0 + BLOCK && x.key[i] < Params.PADS
                            && Drums.role((int) p.tracks[t].p[Params.pad(x.key[i], Params.P_SOUND)]) == Drums.KICK) hit = (int) (x.when[i] - f0);
                }
            }
            for (int i = 0; i < BLOCK; i++) {
                if (i == hit) duckEnv = 1;
                duckEnv *= fall;
                duckSmooth += (duckEnv - duckSmooth) * 0.012f;
                duck[b * BLOCK + i] = Math.min(1, duckSmooth * 1.15f);
            }
        }
    }

    /** Renders one track for the whole burst. Called from the audio thread or a helper. */
    @Override public void run(int t) {
        Player x = players[t];
        for (int b = 0; b < blocks; b++) one(now, t, x, b);
    }

    private void one(Project p, int t, Player x, int b) {
        Project.Track k = p.tracks[t];
        float[] v = x.p;
        System.arraycopy(k.p, 0, v, 0, Params.COUNT);
        double beat = blockTick[b] / (4.0 * Project.TICKS);
        if (song && moving) for (Project.Curve c : p.curves) if (c.track == t) curve(c, beat, v);
        Project.Clip c = x.clipNow[b];
        if (c != null) {
            int s = (int) x.clipStep[b];
            float f = (float) (x.clipStep[b] - s);
            for (Project.Lane l : c.lanes) {
                float a = l.v[s];
                if (a != a) continue;
                if (l.smooth) { float z = l.v[(s + 1) % c.steps]; if (z == z) a += (z - a) * f; }
                v[l.param] = a;
            }
        }
        long f0 = frames + b * BLOCK;
        boolean drums = k.drums();
        // Earliest first. When a note ends as the next begins, a slide starts first so the two join.
        while (true) {
            int best = -1;
            double at = f0 + BLOCK;
            for (int i = 0; i < x.waiting; i++) {
                double w = x.when[i] + (x.vel[i] > 0 && x.bend[i] == 1 && !drums ? -0.75 : 0);
                if (w < at) { at = w; best = i; }
            }
            if (best < 0) break;
            int off = (int) Math.max(0, Math.min(BLOCK - 1, x.when[best] - f0));
            if (outbox != null && x.id[best] != FOREIGN) x.send(f0 + off, x.key[best], x.vel[best] > 0 ? velocity(x.vel[best]) : 0);
            if (x.vel[best] > 0) {
                if (drums) x.drums.on(off, x.key[best], x.vel[best], x.bend[best]);
                else x.synth.on(off, x.key[best] + p.tuning[x.key[best] % 12] / 100.0, x.vel[best], x.id[best], x.bend[best] == 1, 0, x.curve[best], x.span[best]);
            } else x.synth.off(off, x.id[best]);
            x.drop(best);
        }
        double bpm = tempo();
        float push = k.push;
        if (push == push) v[Params.MACRO] = push;
        x.synth.bend = bend[t];
        float[] l = x.l, r = x.r;
        Arrays.fill(x.in, 0);
        x.synth.effectMods(k, v, bpm, beat);
        boolean on = drums ? x.drums.render(v, l, r, x.in) : x.synth.render(k, v, l, r, bpm, beat);
        boolean tail = x.rack.run(k.order, v, l, r, bpm, beat, on);
        x.sounding[b] = on || tail;
        int o = b * BLOCK;
        boolean heard = p.audible(t) && (stem < 0 || stem == t);
        float vol = heard ? v[Params.VOLUME] * v[Params.VOLUME] * (drums ? 0.8f : 1.5f) : 0; // full drums peak far above one voice
        double pan = v[Params.PAN] * Math.PI / 2;
        float gl = (float) (Math.cos(pan) * 1.4142) * vol, gr = (float) (Math.sin(pan) * 1.4142) * vol;
        float ge = v[Params.SEND_DELAY] * v[Params.SEND_DELAY] * vol, gm = v[Params.SEND_REVERB] * v[Params.SEND_REVERB] * vol, dk = v[Params.DUCK];
        if (!x.sounding[b]) {
            x.gl = gl; x.gr = gr; x.ge = ge; x.gm = gm; x.duckNow = dk;
            for (int i = 0; i < BLOCK; i++) x.outL[o + i] = x.outR[o + i] = x.echo[o + i] = x.room[o + i] = 0;
            return;
        }
        // Filter sweep: left of the middle closes from the top, right of it from the bottom.
        x.sweep += (v[Params.SWEEP] - x.sweep) * 0.12;
        int mode = x.sweep < 0.49 ? 1 : x.sweep > 0.51 ? 2 : 0;
        if (mode != x.sweepMode) { x.sl.reset(); x.sr.reset(); x.sweepMode = mode; }
        if (mode > 0) {
            x.sl.set(mode == 1 ? 60 * Math.pow(300, x.sweep / 0.49) : 20 * Math.pow(400, (x.sweep - 0.51) / 0.49), 1.1);
            x.sr.copyFrom(x.sl);
            for (int i = 0; i < BLOCK; i++) { l[i] = x.sl.run(l[i], mode == 1 ? 0 : 2); r[i] = x.sr.run(r[i], mode == 1 ? 0 : 2); }
        }
        float side = v[Params.WIDTH] * 2, q = 1f / BLOCK;
        float dl = (gl - x.gl) * q, dr = (gr - x.gr) * q, de = (ge - x.ge) * q, dm = (gm - x.gm) * q, dd = (dk - x.duckNow) * q;
        float topL = 0, topR = 0, depth = p.master[Params.M_PUMP];
        for (int i = 0; i < BLOCK; i++) {
            x.gl += dl; x.gr += dr; x.ge += de; x.gm += dm; x.duckNow += dd;
            float mid = (l[i] + r[i]) * 0.5f, s = (l[i] - r[i]) * 0.5f * side, g = 1 - duck[o + i] * x.duckNow * depth;
            float a = (mid + s) * x.gl * g, z = (mid - s) * x.gr * g;
            x.outL[o + i] = a;
            x.outR[o + i] = z;
            x.echo[o + i] = mid * x.ge;
            x.room[o + i] = mid * x.gm + x.in[i] * (x.gl + x.gr) * 0.5f;
            a = Math.abs(a); z = Math.abs(z);
            if (a > topL) topL = a;
            if (z > topR) topR = z;
        }
        if (topL > peakL[t]) peakL[t] = topL;
        if (topR > peakR[t]) peakR[t] = topR;
    }

    /** Next sample of the sync signal: a square pulse of 5 ms, as small groove machines expect it. */
    private float pulse(double at) {
        if (!moving) { pulseLeft = 0; return 0; }
        double each = 96.0 / pulse;
        if (at - Math.floor(at / each + 1e-9) * each < perFrame(tempo()) * 1.5) pulseLeft = SR / 200;
        return pulseLeft-- > 0 ? 0.95f : 0;
    }

    /** Reads a song curve, sliding from beat to beat. Beats without a value leave the control alone. */
    private static void curve(Project.Curve c, double beat, float[] into) {
        float[] v = c.v;
        if (c.param >= into.length || beat < 0 || beat >= v.length) return;
        int i = (int) beat;
        float x = v[i];
        if (x != x) return;
        if (i + 1 < v.length && v[i + 1] == v[i + 1]) x += (v[i + 1] - x) * (float) (beat - i);
        into[c.param] = x;
    }

    private void mix(Project p, int b) {
        int o = b * BLOCK;
        Arrays.fill(sumL, 0);
        Arrays.fill(sumR, 0);
        Arrays.fill(sumEcho, 0);
        Arrays.fill(sumRoom, 0);
        for (int t = 0; t < p.tracks.length; t++) {
            Player x = players[t];
            if (!x.sounding[b]) continue;
            for (int i = 0; i < BLOCK; i++) {
                sumL[i] += x.outL[o + i];
                sumR[i] += x.outR[o + i];
                sumEcho[i] += x.echo[o + i];
                sumRoom[i] += x.room[o + i];
            }
        }
        System.arraycopy(p.master, 0, masterNow, 0, masterNow.length);
        double beat = blockTick[b] / (4.0 * Project.TICKS);
        if (song && moving) for (Project.Curve c : p.curves) if (c.track < 0) curve(c, beat, masterNow);
        bus.run(masterNow, sumL, sumR, sumEcho, sumRoom, (float) tempo(), BLOCK);
        punch.run(sumL, sumR, BLOCK, (float) tempo(), beat, moving);
        Audition own = audition;
        if (own != null) {
            int at = own.at, n = own.next();
            for (int i = 0; i < n; i++) {
                float k = 0.8f * (own.stop ? 1 - i / (float) BLOCK : Math.min(1, (own.to - at - i) / 256f));
                sumL[i] += own.l[at + i] * k;
                sumR[i] += own.r[at + i] * k;
            }
            own.at = at + Math.max(0, n);
            if (own.at >= own.to || own.stop) audition = null;
        }
        float topL = 0, topR = 0;
        for (int i = 0; i < BLOCK; i++) {
            float l = Math.max(-1, Math.min(1, sumL[i])), r = Math.max(-1, Math.min(1, sumR[i]));
            sumL[i] = l;
            sumR[i] = r;
            if (clickEnv > 0.001f) {
                clickPhase += clickHz / SR;
                float k = (float) Math.sin(clickPhase * Math.PI * 2) * clickEnv * 0.35f;
                l += k;
                r += k;
                clickEnv *= 0.9975f;
            }
            l = Math.max(-1, Math.min(1, l));
            r = Math.max(-1, Math.min(1, r));
            if (pulse > 0 && live) {
                r = (l + r) * 0.5f;
                l = pulse(blockTick[b] + i * perFrame(tempo()));
            }
            fifo[(o + i) * 2] = l;
            fifo[(o + i) * 2 + 1] = r;
            topL = Math.max(topL, Math.abs(l));
            topR = Math.max(topR, Math.abs(r));
            scopeSum += l + r; // averaged, so high sounds do not show up as low ones
            if ((i & 15) == 15) { scope[scopePos] = scopeSum / 32; scopePos = scopePos + 1 & 2047; scopeSum = 0; }
        }
        outL = Math.max(topL, outL * 0.99f);
        outR = Math.max(topR, outR * 0.99f);
    }
}
