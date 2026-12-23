package app.monogrid;

/**
 * Instruments that are calculated live rather than played from a rendered kit sound. Any track can use any of
 * them. Each has four macros, a handful of presets and follows the track's own pitch, decay, filter and sends.
 */
final class Tones {
    static final int KIT = 0, KICK = 1, BREAK = 2, ACID = 3, MONO = 4, POLY = 5, FM = 6, ORGAN = 7, STRING = 8,
            BELL = 9, VOICE = 10, DRONE = 11, CHIP = 12, COUNT = 13;

    static final String[] NAMES = {"Kit sound", "Hard kick", "Break", "Acid", "Mono", "Poly", "FM", "Organ", "String",
        "Bell", "Voice", "Drone", "Chip"};
    static final String[] ABOUT = {"The original sound", "From round to gabber",
        "A drum loop in 16 slices", "Squelchy bass lines", "Fat bass and leads",
        "Warm chords and brass", "Glassy keys and metal", "With spinning speaker",
        "Plucked and ringing", "Struck glass or wood", "A choir singing vowels",
        "Slow, moving textures", "Old game consoles"};

    /** Macro names. The first one is always the tone colour: step locks, Motion and Colour act on it. */
    static final String[][] MACROS = {{},
        {"Punch", "Snap", "Tail", "Grit"}, {"Loop", "Slice", "Chop", "Grit"}, {"Cutoff", "Reso", "Sweep", "Shape"},
        {"Cutoff", "Reso", "Sweep", "Detune"}, {"Cutoff", "Reso", "Width", "Swell"}, {"Depth", "Ratio", "Bite", "Feedback"},
        {"Bars", "Click", "Spin", "Growl"}, {"Bright", "Ring", "Pluck", "Body"}, {"Bright", "Matter", "Ring", "Shimmer"},
        {"Vowel", "Drift", "Breath", "Width"}, {"Colour", "Drift", "Air", "Swell"}, {"Duty", "Vibe", "Crush", "Bend"}};

    /** Preset names, then their macros and the track's decay setting, in percent. */
    static final String[][] PRESETS = {{"Original"},
        {"Round", "Warehouse", "Gabber", "Deep", "Knock"}, {"Roller", "Funky", "Two-step", "Stepper", "Crushed"},
        {"Silver", "Squelch", "Rubber", "Square", "Scream"}, {"Model bass", "Lead", "Growler", "Pluck", "Sub"},
        {"Brass 84", "Soft pad", "Strings", "Stab", "Sync keys"}, {"E-piano", "Glass", "Solid bass", "Metal", "Wood"},
        {"Jazz", "Gospel", "Dub", "Reed", "Rock"}, {"Nylon", "Harp", "Steel", "Kalimba", "Koto"},
        {"Vibes", "Glass bowl", "Marimba", "Gong", "Music box"}, {"Ahh", "Monks", "Robot", "Whisper", "Angels"},
        {"Tide", "Engine", "Aurora", "Cavern", "Swarm"}, {"Pulse", "Hero", "Bubble", "Ghost", "Laser"}};
    private static final int[][][] SET = {{{0, 0, 0, 0, 100}},
        {{45, 30, 35, 10, 100}, {60, 45, 45, 45, 100}, {85, 55, 70, 95, 100}, {35, 20, 75, 15, 100}, {70, 85, 15, 30, 100}},
        {{0, 0, 100, 15, 100}, {30, 0, 100, 20, 100}, {60, 0, 100, 10, 100}, {90, 0, 100, 25, 100}, {0, 0, 60, 85, 100}},
        {{30, 60, 55, 0, 40}, {22, 88, 75, 5, 45}, {38, 35, 40, 20, 30}, {28, 70, 60, 100, 42}, {48, 96, 80, 0, 60}},
        {{26, 25, 45, 30, 45}, {62, 30, 25, 45, 60}, {30, 70, 60, 65, 55}, {18, 35, 80, 15, 25}, {14, 5, 10, 5, 60}},
        {{38, 20, 45, 12, 50}, {34, 10, 60, 62, 78}, {55, 8, 85, 45, 70}, {48, 30, 40, 0, 26}, {66, 45, 20, 4, 45}},
        {{32, 14, 45, 8, 62}, {40, 60, 70, 0, 75}, {48, 0, 30, 45, 40}, {70, 85, 60, 40, 70}, {38, 40, 8, 0, 20}},
        {{25, 45, 25, 10, 40}, {80, 30, 80, 25, 45}, {15, 10, 15, 30, 25}, {55, 0, 40, 5, 60}, {90, 60, 55, 80, 40}},
        {{40, 55, 45, 60, 80}, {65, 80, 25, 35, 95}, {85, 75, 70, 30, 90}, {30, 25, 15, 80, 55}, {75, 45, 85, 45, 70}},
        {{40, 25, 60, 45, 90}, {30, 50, 95, 65, 100}, {35, 5, 20, 5, 60}, {60, 95, 90, 40, 100}, {75, 40, 45, 10, 80}},
        {{10, 15, 15, 55, 60}, {75, 10, 5, 25, 70}, {40, 85, 0, 0, 25}, {30, 40, 90, 60, 65}, {55, 30, 35, 90, 85}},
        {{35, 35, 25, 45, 85}, {20, 60, 10, 20, 70}, {70, 45, 45, 65, 95}, {25, 25, 70, 70, 95}, {55, 95, 15, 35, 80}},
        {{50, 15, 10, 0, 45}, {25, 45, 0, 0, 65}, {80, 20, 20, 60, 22}, {5, 70, 45, 5, 80}, {40, 0, 30, 100, 30}}};

    /** Loudness match between instruments. */
    private static final float[] GAIN = {1, .85f, 1, .62f, .55f, .5f, .5f, .32f, .7f, .42f, .85f, .36f, .3f};
    private static final int[] BASE = {0, 24, 0, 24, 24, 48, 48, 48, 48, 60, 48, 36, 48};

    static final String[] CHORDS = {"Single", "Fifth", "Triad", "Seventh", "Ninth", "Bass + triad"};
    private static final int[][] DEGREES = {{0}, {0, 4}, {0, 2, 4}, {0, 2, 4, 6}, {0, 2, 6, 8}, {-7, 0, 2, 4}};
    static final String[] ARPS = {"Off", "Up", "Down", "Bounce", "Random"};
    static final String[] KEYS = {"C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B"};

    private Tones() {}

    static boolean tonal(int engine) { return engine >= ACID; }

    /** One note at a time. A note that is still held when the next one starts slides into it. */
    static boolean mono(int engine) { return engine == KICK || engine == BREAK || engine == ACID || engine == MONO; }

    static int root(int engine, int key) { return BASE[engine] + key; }

    static void preset(Project p, int t, int engine, int k) {
        int[] v = SET[engine][k];
        p.engine[t] = engine;
        p.preset[t] = k;
        for (int i = 0; i < 4; i++) p.tone[t][i] = v[i] / 100f;
        p.track[t][Project.DECAY] = v[4] / 100f;
    }

    static float macroDefault(int engine, int preset, int i) { return SET[engine][preset][i] / 100f; }

    /** Fills into with the notes of a chord on a scale note, and returns how many there are. */
    static int chord(int type, int note, int scale, int[] into) {
        if (type == 0) { into[0] = note; return 1; }
        int[] s = Generator.SCALES[scale == 0 ? 1 : scale], d = DEGREES[type];
        int octave = (int) Math.floor(note / 12.0), rest = note - octave * 12, at = 0;
        while (at + 1 < s.length && s[at + 1] <= rest) at++;
        int bend = rest - s[at];
        boolean penta = s.length == 5; // build penta chords on the full minor scale, or they turn to clusters
        if (penta) { s = Generator.SCALES[1]; at = 0; while (at + 1 < 7 && s[at + 1] <= rest) at++; }
        for (int i = 0; i < d.length; i++) into[i] = octave * 12 + bend + Generator.pitch(s, at + d[i]);
        return d.length;
    }

    // ---- maths shared by the voices ----

    private static final float[] SINE = new float[4097];
    static { for (int i = 0; i <= 4096; i++) SINE[i] = (float) Math.sin(Math.PI * 2 * i / 4096); }

    /** Sine of a phase in turns. */
    static float sin(double turns) {
        double x = (turns - Math.floor(turns)) * 4096;
        int i = (int) x;
        return SINE[i] + (SINE[i + 1] - SINE[i]) * (float) (x - i);
    }

    /** Cheap soft clip, close to tanh. */
    static float soft(float x) {
        if (x > 3) return 1;
        if (x < -3) return -1;
        float q = x * x;
        return x * (27 + q) / (27 + 9 * q);
    }

    static float coef(double seconds) { return (float) (1 - Math.exp(-1 / (Math.max(0.0002, seconds) * Synth.SR))); }

    // ---- breakbeats ----

    static final int BREAK_BPM = 165;
    private static volatile float[][] breaks;

    /** Two layers of a played drum loop per line: kick, snare, hat. Capitals are accents. */
    private static final String[][] LOOPS = {
        {"X.x.......x.x...", "....X..o.o..X..o", "x.x.x.x.x.x.x.x."}, {"X..x..x...X..x..", "....X..o.o.oX...", "xoxoxoxoxoxoxoxo"},
        {"X.........x.....", "....X.......X..o", "x.xox.xox.xox.xo"}, {"X.x...X...x...x.", "....X..oo...X.oo", "x...x...x...x..."}};

    /** Slow, so it runs once in the background. Tracks using it stay silent until it is ready. */
    static void prepare() {
        if (breaks != null) return;
        int step = Synth.SR * 15 / BREAK_BPM;
        float[] bd = Synth.kick(150, 58, 0.02, 0.09, 0.8, 1.9, 0.3), sn = Synth.snare(212, 0.75, 1300, 0.10, 0.06, 2.1, 0.4);
        float[] ht = Synth.metal(0.92, 5200, 0.05, 0.7, 0.3), room = Synth.filter(Synth.noise(0.5, 77), 1, 900, 0.5);
        Synth.env(room, 0.002, 0.06);
        float[][] out = new float[LOOPS.length][];
        for (int k = 0; k < out.length; k++) {
            float[] b = new float[step * 16];
            for (int d = 0; d < 3; d++) {
                float[] s = d == 0 ? bd : d == 1 ? sn : ht;
                for (int i = 0; i < 16; i++) {
                    char c = LOOPS[k][d].charAt(i);
                    if (c == '.') continue;
                    float g = (c == 'X' ? 1 : c == 'x' ? 0.72f : 0.28f) * (d == 2 ? 1.1f : 1);
                    int at = i * step + (i % 2 == 1 ? step / 12 : 0);
                    for (int j = 0; j < s.length; j++) b[(at + j) % b.length] += s[j] * g;
                    for (int j = 0; d < 2 && j < room.length; j++) b[(at + 300 + j) % b.length] += room[j] * g * 0.5f;
                }
            }
            out[k] = Synth.drive(b, 1.5);
        }
        breaks = out;
    }

    /** One sounding note. */
    static final class Note {
        boolean on;
        int engine, note;
        private float vel, env, fenv, menv, out4, y1, y2, y3, y4, hold, fb, noise;
        private double hz, goal, age, lfo;
        private int gate, seed = 1, hurry;
        private boolean rising;
        private final double[] ph = new double[8];
        private final float[] line = new float[2400];
        private int lineAt, lineLen;
        private float lineLp, lineFrac;
        private final Synth.Svf f1 = new Synth.Svf(), f2 = new Synth.Svf(), f3 = new Synth.Svf();
        private float[] loop;
        private double read, readEnd;

        /** @param frames how long the note is held; a very large number holds until {@link #release}. */
        void start(int engine, double midi, int note, float vel, int frames, boolean slide, float[] m, int slice, double rate) {
            boolean legato = slide && on && gate > 0 && this.engine == engine;
            this.engine = engine;
            this.note = note;
            this.vel = vel;
            goal = Synth.hz(midi);
            gate = frames;
            hurry = 0;
            if (legato) return;
            hz = goal;
            on = true;
            rising = true;
            fenv = menv = 1;
            age = 0;
            if (engine == KICK || engine == BREAK || engine == STRING || engine == BELL) env = 0;
            y1 = y2 = y3 = y4 = fb = 0;
            f1.reset(); f2.reset(); f3.reset();
            seed = (int) (goal * 1000) * 7919 + note * 31 + 17;
            for (int i = 0; i < ph.length; i++) ph[i] = engine == POLY || engine == DRONE || engine == VOICE ? random() * 0.5 + 0.5 : 0;
            lfo = random() * 0.5 + 0.5;
            if (engine == STRING) pluck(m);
            if (engine == BREAK) {
                float[][] all = breaks;
                loop = all == null ? null : all[Math.min(all.length - 1, (int) (m[0] * all.length))];
                if (loop == null) { on = false; return; }
                int one = loop.length / 16, at = ((slice + Math.round(m[1] * 15)) % 16 + 16) % 16;
                read = at * one;
                readEnd = read + Math.max(frames * rate, one) * (0.12 + 0.88 * m[2]);
            }
        }

        void release() {
            gate = 0;
            if (engine == BREAK) readEnd = Math.min(readEnd, read + 240);
        }

        /** Fades out within a few milliseconds, for stolen notes. */
        void cut() { if (hurry == 0) hurry = 240; }

        private float random() { // -1 to 1
            seed = seed * 1103515245 + 12345;
            return (seed >> 8 & 0xFFFF) / 32768f - 1;
        }

        private void pluck(float[] m) {
            double period = Synth.SR / Math.max(25, hz);
            lineLen = Math.min(line.length - 2, Math.max(8, (int) (period - 0.5)));
            lineFrac = (float) Math.max(0, Math.min(1, period - 0.5 - lineLen));
            float lp = 0, k = 0.12f + 0.85f * m[2], mean = 0;
            int comb = Math.max(1, (int) (lineLen * (0.12f + 0.3f * (1 - m[2]))));
            for (int i = 0; i < lineLen; i++) { lp += (random() - lp) * k; line[i] = lp; }
            for (int i = lineLen - 1; i >= comb; i--) line[i] -= line[i - comb] * 0.8f;
            for (int i = 0; i < lineLen; i++) mean += line[i] / lineLen;
            float top = 0.001f;
            for (int i = 0; i < lineLen; i++) { line[i] -= mean; top = Math.max(top, Math.abs(line[i])); }
            for (int i = 0; i < lineLen; i++) line[i] /= top;
            lineAt = 0;
            lineLp = 0;
        }

        private float saw(int i, double f) {
            double dt = f / Synth.SR, p = ph[i];
            float v = (float) (2 * p - 1 - Synth.blep(p, dt));
            p += dt;
            ph[i] = p >= 1 ? p - 1 : p;
            return v;
        }

        private float pulse(int i, double f, double w) {
            double dt = f / Synth.SR, p = ph[i], q = p + 1 - w;
            if (q >= 1) q -= 1;
            float v = (float) ((p < w ? 1 : -1) + Synth.blep(p, dt) - Synth.blep(q, dt));
            p += dt;
            ph[i] = p >= 1 ? p - 1 : p;
            return v;
        }

        private float sine(int i, double f) {
            float v = sin(ph[i]);
            ph[i] += f / Synth.SR;
            if (ph[i] >= 1) ph[i] -= 1;
            return v;
        }

        /** Four-stage ladder low-pass with saturation at the input. */
        private float ladder(float x, float g, float k) {
            x = soft((x * (1 + k * 0.45f) - k * out4) * 0.9f);
            y1 += g * (x - y1);
            y2 += g * (y1 - y2);
            y3 += g * (y2 - y3);
            y4 += g * (y3 - y4);
            out4 = (y3 + y4) * 0.5f;
            return y4;
        }

        private static float ladderG(double hz) {
            return (float) (1 - Math.exp(-2 * Math.PI * Math.max(20, Math.min(15000, hz)) / Synth.SR));
        }

        /** Adds n samples to out. m: the four macros; ring: the track's decay setting. */
        void render(float[] out, int n, float[] m, float ring, double bend) {
            double t = 0.03 * Math.pow(200, ring), dt = 1.0 / Synth.SR;
            float a = 0.002f, sus = 1, vol = GAIN[engine] * vel;
            double dec = t, rel = 0.05;
            switch (engine) {
                case KICK: dec = 0.06 + 0.75 * m[2] * m[2]; sus = 0; break;
                case BREAK: break;
                case ACID: sus = 0.55f; rel = 0.012; break;
                case MONO: sus = 0.75f; rel = 0.03 + t * 0.2; break;
                case POLY: a = 0.003f + 1.6f * m[3] * m[3]; sus = 0.7f; rel = 0.04 + t * 0.45; break;
                case FM: sus = 0.15f; rel = 0.04 + t * 0.4; break;
                case ORGAN: a = 0.004f; rel = 0.03 + 0.15 * ring; break;
                case VOICE: a = 0.03f; rel = 0.05 + t * 0.35; break;
                case DRONE: a = 0.05f + 3.5f * m[3] * m[3]; rel = 0.3 + t; break;
                case CHIP: a = 0.0008f; sus = 0.35f; rel = 0.02 + t * 0.1; break;
                default:
            }
            float up = coef(a), down = coef(dec), off = coef(rel);
            boolean struck = engine == KICK || engine == STRING || engine == BELL || engine == BREAK;
            double glide = coef(0.022), f0 = hz * bend;
            // Values that only need to move once per block.
            float g = 0, k = 0;
            float slow = sin(lfo), slower = sin(lfo * 0.37 + 0.2);
            switch (engine) {
                case ACID: k = 3.85f * m[1]; break;
                case MONO: k = 3.5f * m[1]; break;
                case POLY: k = 3.0f * m[1]; break;
                case VOICE: {
                    float v = Math.max(0, Math.min(3.999f, (m[0] + slow * m[1] * 0.4f) * 4)), x = v - (int) v;
                    int i = (int) v, j = Math.min(4, i + 1);
                    f1.set(FORMANT[i][0] + (FORMANT[j][0] - FORMANT[i][0]) * x, 9);
                    f2.set(FORMANT[i][1] + (FORMANT[j][1] - FORMANT[i][1]) * x, 11);
                    f3.set(FORMANT[i][2] + (FORMANT[j][2] - FORMANT[i][2]) * x, 12);
                    break;
                }
                case DRONE: f1.set(120 * Math.pow(45, Math.max(0, Math.min(1, m[0] + slow * m[1] * 0.3))), 0.9 + 2 * m[1]); break;
                case BREAK: break;
                default:
            }
            lfo += n * dt * (engine == DRONE ? 0.05 + 0.25 * m[1] : engine == VOICE ? 0.2 + 1.5 * m[1] : 0.3);
            for (int i = 0; i < n; i++) {
                if (gate > 0) gate--;
                boolean held = gate > 0 || struck;
                if (!held) { env -= env * off; rising = false; }
                else if (rising) { env += (1.03f - env) * up; if (env >= 1) { env = 1; rising = false; } }
                else env += (sus - env) * down;
                if (hz != goal) { hz += (goal - hz) * glide; f0 = hz * bend; }
                float x;
                switch (engine) {
                    case KICK: {
                        menv -= menv * PITCH_DOWN[Math.min(9, (int) (m[1] * 10))];
                        x = sine(0, f0 * (1 + menv * (1 + 9 * m[0])));
                        if (age < 0.004) x += random() * 0.5f * m[1] * (float) (1 - age / 0.004);
                        float push = 1 + 14 * m[3] * m[3];
                        x = soft(x * env * push);
                        if (m[3] > 0.6f) x = soft(x * (1 + (m[3] - 0.6f) * 6) + 0.25f * (m[3] - 0.6f));
                        break;
                    }
                    case BREAK: {
                        if (read >= readEnd) { on = false; return; }
                        int p = (int) read;
                        float fr = (float) (read - p), v0 = loop[p % loop.length], v1 = loop[(p + 1) % loop.length];
                        x = v0 + (v1 - v0) * fr;
                        x *= (float) Math.min(1, Math.min((readEnd - read) / 120, age * 1500));
                        if (m[3] > 0.02f) { // grit: drive, then fewer and fewer bits
                            x = soft(x * (1 + 5 * m[3]));
                            float q = 6 + 60 * (1 - m[3]) * (1 - m[3]);
                            if (m[3] > 0.4f) x = Math.round(x * q) / q;
                        }
                        read += speed * bend;
                        env = 1;
                        break;
                    }
                    case ACID: {
                        if ((i & 7) == 0) {
                            float acc = vel > 0.85f ? 1.35f : 1;
                            g = ladderG(70 * Math.pow(70, m[0]) * Math.pow(2, 5 * m[2] * fenv * acc));
                        }
                        fenv -= fenv * fall;
                        float s = saw(0, f0), q = pulse(1, f0, 0.5) * 0.7f;
                        x = ladder(s + (q - s) * m[3], g, k) * (1 + k * 0.28f);
                        x = soft(x * 1.6f);
                        break;
                    }
                    case MONO: {
                        if ((i & 7) == 0) g = ladderG(55 * Math.pow(160, m[0]) * Math.pow(2, 4.5 * m[2] * fenv));
                        fenv -= fenv * fall;
                        double d = 1 + 0.016 * m[3];
                        x = saw(0, f0) + saw(1, f0 * d) + pulse(2, f0 * 0.5 / d, 0.46) * 0.8f;
                        x = soft(ladder(x * 0.5f, g, k) * (1.3f + k * 0.3f));
                        break;
                    }
                    case POLY: {
                        if ((i & 7) == 0) g = ladderG(180 * Math.pow(50, m[0]) * Math.pow(2, 1.6 * env + 0.4 * vel - 1));
                        double d = 1 + 0.011 * m[2] * (1 + 0.25 * slow);
                        x = saw(0, f0) + saw(1, f0 * d) + saw(2, f0 / d) * m[2] + pulse(3, f0, 0.5 + 0.2 * slower) * 0.5f;
                        x = ladder(x * 0.45f, g, k) * (1.2f + k * 0.3f);
                        break;
                    }
                    case FM: {
                        fenv -= fenv * fall;
                        double r = RATIO[Math.min(RATIO.length - 1, (int) (m[1] * RATIO.length))];
                        float mod = sin(ph[1] + fb * m[3] * 0.5);
                        fb = mod;
                        ph[1] += f0 * r * dt;
                        float mod2 = sine(2, f0 * 14.02) * fenv * fenv * fenv * 0.15f * m[0];
                        x = sin(ph[0] + mod * m[0] * m[0] * (0.25f + 0.75f * fenv) * 1.1f * (0.4f + vel * 0.6f) + mod2);
                        ph[0] += f0 * dt;
                        break;
                    }
                    case ORGAN: {
                        double vib = 1 + 0.0035 * m[2] * sin(lfo * 22);
                        double f = f0 * vib;
                        x = sine(0, f * 0.5) * 0.8f + sine(1, f) + sine(2, f * 1.5) * 0.7f
                                + (sine(3, f * 2) * 0.9f + sine(4, f * 3) * 0.6f + sine(5, f * 4) * 0.7f) * m[0]
                                + (sine(6, f * 6) * 0.4f + sine(7, f * 8) * 0.5f) * m[0] * m[0];
                        if (age < 0.006) x += random() * 1.6f * m[1] * (float) (1 - age / 0.006);
                        x *= 1 - 0.3f * m[2] * (0.5f + 0.5f * sin(lfo * 22 + 0.25));
                        if (m[3] > 0.02f) x = soft(x * (1 + 2.5f * m[3])) * (1 + m[3]);
                        lfo += dt * (m[2] > 0.5f ? 0.0 : -0.24);
                        break;
                    }
                    case STRING: {
                        int nx = lineAt + 1 >= lineLen ? 0 : lineAt + 1;
                        float v = line[lineAt], w = line[nx], y = v + (w - v) * lineFrac;
                        lineLp += (y - lineLp) * (0.25f + 0.74f * m[0]);
                        line[lineAt] = lineLp * keep;
                        lineAt = nx;
                        x = v + sine(0, f0) * m[3] * 0.35f * env;
                        env += (0 - env) * down;
                        if (age < 0.001) env = 1;
                        break;
                    }
                    case BELL: {
                        x = 0;
                        for (int j = 0; j < 5; j++) {
                            double r = WOOD[j] + (GLASS[j] - WOOD[j]) * m[1];
                            if (f0 * r > 16000) break;
                            x += sine(j, f0 * r * (j == 0 ? 1 : 1 + 0.0015 * m[3])) * amp[j];
                            amp[j] *= amul[j];
                        }
                        if (m[3] > 0.02f) x += sine(5, f0 * (1 + 0.004 * m[3])) * amp[0] * m[3] * 0.8f;
                        x *= (float) Math.min(1, age * 1200);
                        break;
                    }
                    case VOICE: {
                        double vib = f0 * (1 + 0.006 * Math.min(1, age * 2) * sin(age * 5.3)), d = 1 + 0.01 * m[3];
                        float src = saw(0, vib) + saw(1, vib * d) * m[3] + saw(2, vib / d) * m[3];
                        src = src * (1 - m[2] * 0.7f) * 0.7f + random() * m[2] * 0.9f;
                        x = f1.run(src, 1) * 1.6f + f2.run(src, 1) * 1.1f + f3.run(src, 1) * 0.7f;
                        break;
                    }
                    case DRONE: {
                        double d = 1 + 0.006 * m[1];
                        x = saw(0, f0) * (0.6f + 0.4f * slow) + saw(1, f0 * d) * (0.6f - 0.4f * slow) + saw(2, f0 * 1.5 / d) * 0.4f * (0.5f + 0.5f * slower)
                                + sine(3, f0 * 0.5) * 1.2f + sine(4, f0 * 2 * d) * 0.6f * (0.5f - 0.5f * slower);
                        noise += (random() - noise) * 0.2f;
                        x = f1.run(x + noise * 3 * m[2], 0) + noise * m[2] * 0.4f;
                        break;
                    }
                    default: { // CHIP
                        double f = f0 * (1 + 0.012 * m[1] * sin(age * 6)) * (1 + 2.5 * m[3] * fenv);
                        fenv -= fenv * 0.0012f;
                        x = pulse(0, f, 0.12 + 0.38 * m[0]);
                        if (m[2] > 0.02f) {
                            if (age * Synth.SR % (1 + (int) (m[2] * 14)) < 1) hold = Math.round(x * 4) / 4f;
                            x = hold;
                        }
                    }
                }
                age += dt;
                float v = x * vol * (struck ? 1 : env);
                if (hurry > 0) { v *= hurry / 240f; if (--hurry == 0) { on = false; return; } }
                out[i] += v;
            }
            if (!struck && gate <= 0 && env < 0.0004f) on = false;
            if (engine == KICK && env < 0.002f) on = false;
            if (engine == BELL && amp[0] < 0.0005f) on = false;
            if (engine == STRING && age > 9) on = false;
        }

        private float fall = 0.001f, keep = 0.99f;
        private double speed = 1;
        private final float[] amp = new float[5], amul = new float[5];

        /** Numbers fixed for the whole note. Called right after {@link #start}. */
        void tune(float[] m, float ring, double rate) {
            speed = rate;
            double t = 0.03 * Math.pow(200, ring);
            fall = coef(engine == FM ? 0.02 + 1.4 * m[2] * m[2] : engine == ACID ? 0.04 + t * 0.35 : 0.03 + t * 0.4);
            double sec = (0.12 + 7 * m[1] * m[1]) * (0.25 + 0.75 * ring);
            keep = (float) Math.pow(0.001, 1 / (Math.max(20, hz) * sec)); // -60 dB after sec
            double len = (0.12 + 6 * m[2] * m[2]) * (0.2 + 0.8 * ring);
            for (int j = 0; j < 5 && age == 0; j++) {
                amp[j] = j == 0 ? 1 : (float) Math.pow(0.15 + 0.8 * m[0], j * 0.8);
                amul[j] = (float) Math.exp(-6.9 / (len / (1 + j * 0.9) * Synth.SR));
            }
        }

        private static final double[] RATIO = {1, 1, 2, 3, 0.5, 4, 5.07, 7, 1.41, 3.53, 9.1};
        private static final double[] WOOD = {1, 3.98, 9.2, 13.1, 17}, GLASS = {1, 2.71, 5.15, 8.43, 11.6};
        private static final double[][] FORMANT = {{730, 1090, 2440}, {530, 1840, 2480}, {300, 2250, 3000}, {500, 850, 2400}, {320, 800, 2250}};
        private static final float[] PITCH_DOWN = new float[10];
        static { for (int i = 0; i < 10; i++) PITCH_DOWN[i] = coef(0.075 - 0.0065 * i); }
    }
}
