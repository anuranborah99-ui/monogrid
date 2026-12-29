package app.monogrid;

import java.util.Locale;

/**
 * Every control on a track, in one flat list, so automation, step locks, macros, undo and saving treat them alike.
 * Continuous controls are stored 0 to 1. Choices and whole numbers are stored as they are.
 */
final class Params {
    /** How a stored value reads: see {@link #text}. */
    static final int PERCENT = 0, BIPOLAR = 1, CHOICE = 2, WHOLE = 3, HZ = 4, TIME = 5, RATE = 6, TOGGLE = 7, GLIDE = 8, CENTS = 9;

    private static final int MAX = 320;
    static final String[] NAME = new String[MAX];
    static final int[] KIND = new int[MAX], LOW = new int[MAX], HIGH = new int[MAX];
    static final float[] START = new float[MAX];
    static final String[][] LIST = new String[MAX][];
    private static int n;

    private static int add(String name, int kind, float start) {
        NAME[n] = name;
        KIND[n] = kind;
        START[n] = start;
        HIGH[n] = 1;
        return n++;
    }

    private static int whole(String name, int low, int high, int start) {
        int i = add(name, WHOLE, start);
        LOW[i] = low;
        HIGH[i] = high;
        return i;
    }

    private static int choice(String name, int start, String... list) {
        int i = add(name, CHOICE, start);
        LIST[i] = list;
        HIGH[i] = list.length - 1;
        return i;
    }

    // ---- three wavetable oscillators, OSC_SIZE apart ----

    static final int OSC = 0, OSCS = 3;
    /** Offsets inside one oscillator. */
    static final int O_ON = 0, O_TABLE = 1, O_FRAME = 2, O_OCTAVE = 3, O_SEMI = 4, O_FINE = 5, O_WARP = 6, O_AMOUNT = 7,
            O_UNISON = 8, O_DETUNE = 9, O_BLEND = 10, O_WIDTH = 11, O_LEVEL = 12, O_PAN = 13, O_PHASE = 14, OSC_SIZE = 15;

    static final int W_NONE = 0, W_SYNC = 1, W_SOFT_SYNC = 2, W_BEND = 3, W_PWM = 4, W_ASYM = 5, W_MIRROR = 6, W_FLIP = 7,
            W_QUANTIZE = 8, W_FORMANT = 9, W_FM = 10, W_AM = 11, W_RING = 12, W_FEEDBACK = 13;
    static final String[] WARPS = {"None", "Hard sync", "Soft sync", "Bend", "Pulse width", "Skew", "Mirror", "Flip", "Stairs",
        "Formant", "FM from next", "AM from next", "Ring from next", "Self FM"};

    static {
        for (int o = 0; o < OSCS; o++) {
            add("On", TOGGLE, o == 0 ? 1 : 0);
            whole("Wave", 0, Samples.LAST, 0); // index into Wavetables.NAMES, or an imported wavetable of Samples
            add("Position", PERCENT, 0);
            whole("Octave", -4, 4, 0);
            whole("Semitone", -12, 12, 0);
            add("Fine", CENTS, 0.5f);
            choice("Warp", 0, WARPS);
            add("Warp amount", PERCENT, 0);
            whole("Unison", 1, 9, 1);
            add("Detune", PERCENT, 0.25f);
            add("Blend", PERCENT, 0.75f);
            add("Width", PERCENT, 0.8f);
            add("Level", PERCENT, 0.75f);
            add("Pan", BIPOLAR, 0.5f);
            add("Random phase", PERCENT, 1);
        }
    }

    // ---- sub, noise, filters ----

    static final int SUB_LEVEL = add("Sub level", PERCENT, 0), SUB_SHAPE = choice("Sub shape", 0, "Sine", "Triangle", "Square", "Saw"),
            SUB_OCTAVE = whole("Sub octave", -3, 0, -1);
    static final int NOISE_LEVEL = add("Noise level", PERCENT, 0), NOISE_COLOUR = add("Noise colour", BIPOLAR, 0.5f),
            NOISE_DECAY = add("Noise length", TIME, 1); // 1 follows the amp envelope

    static final int FILTER = n, F_TYPE = 0, F_CUTOFF = 1, F_RESONANCE = 2, F_DRIVE = 3, F_ENV = 4, F_KEY = 5, F_MIX = 6, FILTER_SIZE = 7;
    static final int FT_OFF = 0, FT_LADDER24 = 1, FT_LADDER12 = 2, FT_LOW12 = 3, FT_LOW24 = 4, FT_HIGH12 = 5, FT_HIGH24 = 6, FT_BAND = 7,
            FT_NOTCH = 8, FT_ACID = 9, FT_SCREAM = 10, FT_COMB = 11, FT_COMB_NEG = 12, FT_FORMANT = 13, FT_PHASER = 14, FT_CRUSH = 15;
    static final String[] FILTERS = {"Off", "Ladder 24", "Ladder 12", "Low-pass 12", "Low-pass 24", "High-pass 12", "High-pass 24", "Band-pass",
        "Notch", "Acid", "Scream", "Comb", "Hollow comb", "Vowel", "Phaser", "Digital"};

    static {
        for (int f = 0; f < 2; f++) {
            choice("Type", f == 0 ? FT_LADDER24 : FT_OFF, FILTERS);
            add("Cutoff", HZ, 0.8f);
            add("Resonance", PERCENT, 0.1f);
            add("Drive", PERCENT, 0);
            add("Envelope", BIPOLAR, 0.5f);
            add("Key follow", PERCENT, 0.3f);
            add("Mix", PERCENT, 1);
        }
    }
    static final int F_ROUTE = choice("Routing", 0, "One into two", "Side by side");

    // ---- envelopes and LFOs ----

    static final int ENV = n, E_ATTACK = 0, E_HOLD = 1, E_DECAY = 2, E_SUSTAIN = 3, E_RELEASE = 4, ENV_SIZE = 5;
    static {
        for (int e = 0; e < 3; e++) {
            add("Attack", TIME, 0.1f);
            add("Hold", TIME, 0);
            add("Decay", TIME, 0.45f);
            add("Sustain", PERCENT, e == 0 ? 0.8f : 0.3f);
            add("Release", TIME, 0.35f);
        }
    }

    static final int LFO = n, LFOS = 4, L_SHAPE = 0, L_RATE = 1, L_SYNC = 2, L_MODE = 3, L_FADE = 4, LFO_SIZE = 5;
    static final int DRAWN = 7;
    static final String[] SHAPES = {"Sine", "Triangle", "Saw up", "Saw down", "Square", "Steps", "Drift", "Drawn"};
    static {
        for (int l = 0; l < LFOS; l++) {
            choice("Shape", 0, SHAPES);
            add("Rate", RATE, 0.5f);
            add("Tempo sync", TOGGLE, 0);
            choice("Start", 0, "Free", "Each note", "Once");
            add("Fade in", TIME, 0);
        }
    }

    // ---- voicing and macros ----

    static final int V_MODE = choice("Voices", 0, "Poly", "Mono", "Legato"), V_GLIDE = add("Glide", GLIDE, 0),
            V_VOICES = whole("Voice limit", 1, 16, 8), V_DRIFT = add("Analog drift", PERCENT, 0.1f),
            V_VELOCITY = add("Velocity", PERCENT, 0.5f), V_LEVEL = add("Patch level", PERCENT, 0.7f),
            V_PITCH = whole("Transpose", -24, 24, 0);
    static final int MACRO = n, MACROS = 4;
    static { for (int m = 0; m < MACROS; m++) add("Macro " + (m + 1), PERCENT, 0); }

    /** Synth patches own everything below this. */
    static final int PATCH_END_VOICE = n;

    // ---- effects rack: FX_COUNT modules, FX_SIZE slots each. Slot 0 is the on switch. ----

    static final int FX = n, FX_COUNT = 8, FX_SIZE = 6;
    static final int X_DRIVE = 0, X_CHORUS = 1, X_PHASER = 2, X_EQ = 3, X_COMP = 4, X_GATE = 5, X_DELAY = 6, X_REVERB = 7;
    static final String[] FX_NAMES = {"Drive", "Chorus", "Phaser", "Equaliser", "Compressor", "Gate", "Echo", "Reverb"};
    /** Echo and gate times in steps (sixteenth notes). */
    static final float[] DIVISION = {0.5f, 2 / 3f, 1, 4 / 3f, 1.5f, 2, 8 / 3f, 3, 4, 6, 8, 16};
    static final String[] DIVISIONS = {"1/32", "1/16 triplet", "1/16", "1/8 triplet", "1/16 dotted", "1/8", "1/4 triplet", "1/8 dotted", "1/4",
        "1/4 dotted", "1/2", "1 bar"};
    static {
        add("On", TOGGLE, 0); choice("Type", 0, "Warm", "Hard", "Tube", "Fold", "Bits", "Rate"); add("Amount", PERCENT, 0.4f);
        add("Tone", BIPOLAR, 0.5f); add("Output", PERCENT, 0.5f); add("Mix", PERCENT, 1);
        add("On", TOGGLE, 0); choice("Type", 0, "Chorus one", "Chorus two", "Ensemble", "Flanger", "Wide"); add("Rate", RATE, 0.42f);
        add("Depth", PERCENT, 0.5f); add("Feedback", PERCENT, 0); add("Mix", PERCENT, 0.5f);
        add("On", TOGGLE, 0); add("Rate", RATE, 0.38f); add("Depth", PERCENT, 0.7f); add("Feedback", PERCENT, 0.4f);
        add("Centre", HZ, 0.55f); add("Mix", PERCENT, 0.5f);
        add("On", TOGGLE, 0); add("Low", BIPOLAR, 0.5f); add("Middle", BIPOLAR, 0.5f); add("Middle at", HZ, 0.57f);
        add("High", BIPOLAR, 0.5f); add("Low cut", HZ, 0);
        add("On", TOGGLE, 0); choice("Type", 0, "Smooth", "Punch", "Multiband"); add("Amount", PERCENT, 0.4f); add("Speed", PERCENT, 0.5f);
        add("Gain", BIPOLAR, 0.5f); add("Mix", PERCENT, 1);
        add("On", TOGGLE, 0); choice("Rate", 2, DIVISIONS); choice("Pattern", 0, "Even", "Offbeat", "Gallop", "Trance", "Broken", "Swell");
        add("Length", PERCENT, 0.5f); add("Smooth", PERCENT, 0.2f); add("Mix", PERCENT, 1);
        add("On", TOGGLE, 0); choice("Time", 7, DIVISIONS); add("Feedback", PERCENT, 0.4f); add("Tone", BIPOLAR, 0.45f);
        choice("Type", 0, "Ping-pong", "Tape", "Clean"); add("Mix", PERCENT, 0.25f);
        add("On", TOGGLE, 0); choice("Type", 0, "Room", "Hall", "Plate", "Shimmer", "Gated"); add("Size", PERCENT, 0.5f);
        add("Tone", BIPOLAR, 0.5f); add("Pre-delay", TIME, 0.15f); add("Mix", PERCENT, 0.25f);
    }

    static int fx(int module, int slot) { return FX + module * FX_SIZE + slot; }

    /** Everything a saved sound holds, apart from its recording. What follows belongs to the mixer, the drum pads and the recording. */
    static final int PATCH_END = n;

    // ---- mixer ----

    static final int VOLUME = add("Volume", PERCENT, 0.75f), PAN = add("Pan", BIPOLAR, 0.5f), SEND_DELAY = add("To echo", PERCENT, 0),
            SEND_REVERB = add("To reverb", PERCENT, 0), DUCK = add("Pump", PERCENT, 0), SWEEP = add("Filter", BIPOLAR, 0.5f),
            WIDTH = add("Width", PERCENT, 0.5f);

    // ---- drum pads ----

    static final int PAD = n, PADS = 8, PAD_SIZE = 8;
    static final int P_SOUND = 0, P_LEVEL = 1, P_TUNE = 2, P_DECAY = 3, P_PAN = 4, P_FILTER = 5, P_DRIVE = 6, P_SEND = 7;
    static {
        for (int d = 0; d < PADS; d++) {
            whole("Sound", 0, Samples.LAST, d); // a drum of Drums, or a recording of Samples
            add("Level", PERCENT, 0.75f);
            add("Tune", BIPOLAR, 0.5f); // -12 to +12 semitones
            add("Length", PERCENT, 1);
            add("Pan", BIPOLAR, 0.5f);
            add("Filter", BIPOLAR, 0.5f);
            add("Drive", PERCENT, 0);
            add("Reverb", PERCENT, 0);
        }
    }

    static int pad(int d, int slot) { return PAD + d * PAD_SIZE + slot; }

    static final int PAD_END = n;

    // ---- a recording played over the keys, beside the oscillators ----

    static final int REC = n, R_SOUND = 0, R_LEVEL = 1, R_OCTAVE = 2, R_START = 3, REC_SIZE = 4;
    static {
        whole("Recording", 0, Samples.LAST, 0); // 0 is none
        add("Level", PERCENT, 0.75f);
        whole("Octave", -4, 4, 0);
        add("Start", PERCENT, 0);
    }

    static final int COUNT = n;

    // ---- master, its own short list ----

    static final int M_VOLUME = 0, M_SWING = 1, M_GLUE = 2, M_DRIVE = 3, M_LOW = 4, M_HIGH = 5, M_WIDTH = 6, M_ECHO_TIME = 7, M_ECHO_REPEAT = 8,
            M_ECHO_TONE = 9, M_ROOM_SIZE = 10, M_ROOM_TONE = 11, M_PUMP = 12, M_PUMP_TIME = 13, M_FILTER = 14, M_LOUD = 15, MASTER_COUNT = 16;
    static final String[] MASTER_NAME = {"Volume", "Swing", "Glue", "Warmth", "Low", "High", "Width", "Echo time", "Echo repeats", "Echo tone",
        "Reverb size", "Reverb tone", "Pump", "Pump length", "Filter", "Loudness"};
    static final int[] MASTER_KIND = {PERCENT, PERCENT, PERCENT, PERCENT, BIPOLAR, BIPOLAR, PERCENT, CHOICE, PERCENT, BIPOLAR, PERCENT, BIPOLAR, PERCENT,
        PERCENT, BIPOLAR, PERCENT};
    static final float[] MASTER_START = {0.8f, 0, 0.3f, 0.1f, 0.5f, 0.5f, 0.5f, 7, 0.4f, 0.45f, 0.55f, 0.5f, 0.6f, 0.45f, 0.5f, 0.4f};

    private Params() {}

    // ---- what the numbers mean ----

    static boolean stepped(int id) { return KIND[id] == CHOICE || KIND[id] == WHOLE || KIND[id] == TOGGLE; }

    /** 20 Hz to 20 kHz. */
    static double hz(double v) { return 20 * Math.pow(1000, v); }

    static float fromHz(double hz) { return (float) (Math.log(hz / 20) / Math.log(1000)); }

    /** Envelope times in seconds: 0.5 ms to 12 s, finer at the short end. */
    static double seconds(double v) { return 0.0005 + 12 * v * v * v * v; }

    static float fromMs(double ms) { return (float) Math.min(1, Math.pow(Math.max(0, ms / 1000 - 0.0005) / 12, 0.25)); }

    /** LFO speed, 0.02 to 40 Hz. */
    static double rate(double v) { return 0.02 * Math.pow(2000, v); }

    static float fromRate(double hz) { return (float) (Math.log(hz / 0.02) / Math.log(2000)); }

    /** Length in steps of a synced LFO cycle, from four bars down to a thirty-second. */
    private static final float[] CYCLES = {64, 48, 32, 24, 16, 12, 8, 6, 16 / 3f, 4, 3, 8 / 3f, 2, 1.5f, 4 / 3f, 1, 2 / 3f, 0.5f};
    private static final String[] CYCLE_NAMES = {"4 bars", "3 bars", "2 bars", "1.5 bars", "1 bar", "1/2 dotted", "1/2", "1/4 dotted", "1/2 triplet", "1/4",
        "1/8 dotted", "1/4 triplet", "1/8", "1/16 dotted", "1/8 triplet", "1/16", "1/16 triplet", "1/32"};

    private static int cycle(double v) { return Math.max(0, Math.min(CYCLES.length - 1, (int) Math.round(v * (CYCLES.length - 1)))); }

    static double cycleSteps(double v) { return CYCLES[cycle(v)]; }

    /** The rate setting whose synced cycle is this many steps long. */
    static float fromCycle(double steps) {
        int best = 0;
        for (int i = 0; i < CYCLES.length; i++) if (Math.abs(CYCLES[i] - steps) < Math.abs(CYCLES[best] - steps)) best = i;
        return best / (CYCLES.length - 1f);
    }

    /** Portamento time in seconds, 0 to 2. */
    static double glide(double v) { return 2 * v * v * v; }

    static float fromGlide(double ms) { return (float) Math.cbrt(ms / 2000); }

    static float clamp(int id, float v) { return v != v ? START[id] : Math.max(LOW[id], Math.min(HIGH[id], v)); }

    static String text(int id, float v, float[] p) {
        if (id >= LFO && id < V_MODE && (id - LFO) % LFO_SIZE == L_RATE && p != null && p[id + 1] > 0.5f) return CYCLE_NAMES[cycle(v)];
        return text(KIND[id], v, LIST[id]);
    }

    static String masterText(int id, float v) { return text(MASTER_KIND[id], v, id == M_ECHO_TIME ? DIVISIONS : null); }

    static String text(int kind, float v, String[] list) {
        switch (kind) {
            case BIPOLAR: { int k = Math.round(v * 200 - 100); return k > 0 ? "+" + k : "" + k; }
            case CENTS: { int k = Math.round(v * 200 - 100); return (k > 0 ? "+" + k : "" + k) + " ct"; }
            case CHOICE: return list[Math.max(0, Math.min(list.length - 1, Math.round(v)))];
            case WHOLE: { int k = Math.round(v); return "" + k; }
            case TOGGLE: return v > 0.5f ? "On" : "Off";
            case HZ: { double h = hz(v); return h < 1000 ? Math.round(h) + " Hz" : String.format(Locale.US, "%.1f kHz", h / 1000); }
            case TIME: return time(seconds(v));
            case GLIDE: return time(glide(v));
            case RATE: { double h = rate(v); return String.format(Locale.US, h < 1 ? "%.2f Hz" : "%.1f Hz", h); }
            default: return Math.round(v * 100) + "%";
        }
    }

    private static String time(double s) {
        if (s < 0.0006) return "0 ms";
        return s < 0.0995 ? String.format(Locale.US, "%.1f ms", s * 1000) : s < 1 ? Math.round(s * 1000) + " ms" : String.format(Locale.US, "%.1f s", s);
    }

    static float[] fresh() { return java.util.Arrays.copyOf(START, COUNT); }
}
