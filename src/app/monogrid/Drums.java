package app.monogrid;

import static app.monogrid.Synth.*;

import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReferenceArray;

/**
 * Library of drum sounds, all calculated. A sound is rendered once, off the audio thread, by {@link #need} and read by {@link #get}.
 * Sound number = kit * 8 + pad for the kits; single extra sounds follow. Append only: projects store the numbers.
 */
final class Drums {
    /** What a sound does in a beat, so the music maker finds the kick, snare and hats of any kit: see {@link #role}. */
    static final int KICK = 0, SNARE = 1, CLAP = 2, HAT = 3, OPEN = 4, PERC = 5, TONAL = 6;

    static final String[] KITS = {"808", "909", "606", "707", "Linn", "Simmons", "CR-78", "Techno", "Dubstep", "Industrial", "Synthwave", "Trap",
        "Hardcore", "Lo-fi", "Glitch", "Break slices", "Chip", "World", "Garage", "Ambient"};
    static final String[] KIT_ABOUT = {"Long boom, ticking hats and the cowbell", "Punchy kick, bright hats: house and techno", "Small, thin and tight: acid's best friend",
        "Crisp mid-eighties pop", "Real drums in early digital: funk and pop", "Falling electronic toms and zaps", "Soft preset rhythms from the seventies",
        "Heavy kick with rolling rumble", "Huge snare, wobble and growl", "Metal, steam and distortion", "Gated snare and neon stabs", "Sliding 808 bass and crisp hats",
        "Distorted kicks for very fast music", "Dusty, warm and worn", "Clicks, zips and broken machines", "A drum break in eight pieces: play them in order", "Old game consoles",
        "Hand drums, shaker and bells", "Snappy, woody and bouncy", "Soft thuds, glass and water"};

    private static final int KIT_SOUNDS = 160, BREAKS = 15 * 8;

    /** Sounds per kit: name, picture, role. */
    private static final String[] LIST = {
        "Kick,KICK,0|Snare,SNARE,1|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Cowbell,BELL,5|Tom,TOM,5|Rim shot,RIM,5",
        "Kick,KICK,0|Snare,SNARE,1|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Ride,RIDE,5|Tom,TOM,5|Rim shot,RIM,5",
        "Kick,KICK,0|Snare,SNARE,1|Hat,HAT,3|Open hat,OPEN HAT,4|Low tom,TOM,5|High tom,TOM,5|Cymbal,RIDE,5|Sizzle snare,SNARE,1",
        "Kick,KICK,0|Snare,SNARE,1|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Tom,TOM,5|Tambourine,HISS,5|Cowbell,BELL,5",
        "Kick,KICK,0|Snare,SNARE,1|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Side stick,RIM,5|Tom,TOM,5|Cabasa,HISS,5",
        "Kick,KICK,0|Snare,SNARE,1|Hat,HAT,3|Cymbal,OPEN HAT,4|High tom,TOM,5|Middle tom,TOM,5|Low tom,TOM,5|Zap,ZAP,5",
        "Kick,KICK,0|Snare,SNARE,1|Hat,HAT,3|Cymbal,OPEN HAT,4|Rim shot,RIM,5|Bongo,TOM,5|Tambourine,HISS,5|Guiro,GRIND,5",
        "Kick,KICK,0|Rumble,RUMBLE,6|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Ride,RIDE,5|Stab,STAB,6|Blip,BLIP,6",
        "Kick,KICK,0|Snare,SNARE,1|Hat,HAT,3|Open hat,OPEN HAT,4|Sub,SUB,6|Wobble,WOBBLE,6|Growl,GROWL,6|Zap,ZAP,5",
        "Kick,KICK,0|Snare,SNARE,1|Hiss,HISS,3|Steam,STEAM,4|Anvil,ANVIL,5|Pipe,PIPE,5|Grind,GRIND,6|Slam,SLAM,5",
        "Kick,KICK,0|Snare,SNARE,1|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Tom,TOM,5|Bass,BASS,6|Stab,STAB,6",
        "Kick,KICK,0|808,808,6|Snare,SNARE,1|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Rim,RIM,5|Bell,BELL,6",
        "Kick,HARD KICK,0|Snare,SNARE,1|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Kick tail,BASS,6|Stab,STAB,6|Screech,GROWL,6",
        "Kick,KICK,0|Snare,SNARE,1|Hat,HAT,3|Open hat,OPEN HAT,4|Rim,RIM,5|Shaker,HISS,5|Crackle,STEAM,5|Keys,KEYS,6",
        "Kick,KICK,0|Snare,SNARE,1|Click,HAT,3|Static,HISS,4|Zip,ZAP,5|Blip,BLIP,6|Crushed hit,GRIND,5|Stutter,BREAK,5",
        "1,BREAK,0|2,BREAK,3|3,BREAK,1|4,BREAK,5|5,BREAK,5|6,BREAK,0|7,BREAK,1|8,BREAK,4",
        "Kick,KICK,0|Snare,SNARE,1|Hat,HAT,3|Open hat,OPEN HAT,4|Tom,TOM,5|Coin,BLIP,6|Arp,CHIP,6|Laser,ZAP,5",
        "Big drum,KICK,0|Slap,SNARE,1|Shaker,HISS,3|Triangle,BELL,4|Conga,TOM,5|Bongo,TOM,5|Tabla,TOM,6|Agogo,BELL,5",
        "Kick,KICK,0|Snare,SNARE,1|Clap,CLAP,2|Hat,HAT,3|Open hat,OPEN HAT,4|Shaker,HISS,5|Wood block,RIM,5|Organ,ORGAN,6",
        "Soft kick,KICK,0|Brush,SNARE,1|Tick,HAT,3|Breath,OPEN HAT,4|Water drop,BLIP,5|Glass,BELL,6|Wood,RIM,5|Bowl,BELL,6"};
    /** Single sounds outside the kits. */
    private static final String[] EXTRA = {"808 conga,TOM,5", "808 clave,RIM,5", "808 maracas,HISS,5", "808 cymbal,RIDE,5", "909 crash,RIDE,5", "707 crash,RIDE,5",
        "Linn conga,TOM,5", "CR-78 cowbell,BELL,5", "CR-78 maracas,HISS,5", "Finger snap,CLAP,2", "Reverse cymbal,OPEN HAT,5", "Big impact,SLAM,5", "Sub drop,SUB,5",
        "Long 808,808,6", "Distorted 808,808,6", "Gated tom,TOM,5"};

    static final String[] NAMES = new String[KIT_SOUNDS + EXTRA.length], PICTURES = new String[NAMES.length];
    /** Role of every sound: KICK, SNARE, CLAP, HAT, OPEN, PERC or TONAL. */
    static final int[] ROLE = new int[NAMES.length];
    static final int[][] KIT = new int[KITS.length][8];
    static {
        for (int k = 0; k < KITS.length; k++) {
            String[] s = LIST[k].split("\\|");
            for (int i = 0; i < 8; i++) describe(KIT[k][i] = k * 8 + i, s[i], k == 15 ? "Break slice " : KITS[k] + " ");
        }
        for (int i = 0; i < EXTRA.length; i++) describe(KIT_SOUNDS + i, EXTRA[i], "");
    }

    private static void describe(int id, String s, String kit) {
        String[] f = s.split(",");
        String n = f[0], c = n.length() > 1 && Character.isLowerCase(n.charAt(1)) ? Character.toLowerCase(n.charAt(0)) + n.substring(1) : n;
        NAMES[id] = kit.isEmpty() ? n : kit + c;
        PICTURES[id] = f[1];
        ROLE[id] = Integer.parseInt(f[2]);
    }

    /**
     * Starting mix, five numbers per pad in percent: level, pan, filter, drive, reverb.
     * Every sound is stored at the same peak, so these levels are the balance of the kit.
     */
    private static final int[][] MIX = {
        {73,50,50,0,0, 66,50,50,0,8, 62,50,50,0,18, 42,56,50,0,0, 42,44,50,0,4, 42,64,50,0,10, 58,36,50,0,8, 48,60,50,0,10},
        {76,50,50,10,0, 66,50,50,8,8, 58,50,50,0,16, 44,56,50,0,0, 42,44,50,0,4, 40,62,50,0,4, 58,36,50,0,10, 48,62,50,0,8},
        {82,50,50,12,0, 68,50,50,0,8, 50,56,50,0,0, 44,44,50,0,4, 58,38,50,0,8, 54,62,50,0,8, 40,64,50,0,6, 52,48,50,0,14},
        {75,50,50,0,2, 66,50,50,0,14, 58,50,50,0,18, 44,57,50,0,2, 44,43,50,0,4, 60,36,50,0,14, 42,64,50,0,10, 40,64,50,0,8},
        {75,50,50,0,2, 66,50,50,0,14, 60,50,50,0,20, 46,56,50,0,3, 44,44,50,0,6, 52,60,50,0,16, 60,37,50,0,14, 42,64,50,0,8},
        {75,50,50,0,2, 66,50,50,0,16, 44,57,50,0,0, 42,42,50,0,8, 58,66,50,0,14, 60,50,50,0,14, 62,34,50,0,14, 50,60,50,0,22},
        {80,50,50,0,4, 64,50,50,0,14, 48,57,50,0,4, 40,43,50,0,8, 46,62,50,0,14, 54,37,50,0,12, 42,64,50,0,12, 40,40,50,0,12},
        {77,50,50,8,0, 52,50,50,0,4, 58,50,50,0,20, 44,55,52,0,2, 44,44,50,0,5, 38,62,50,0,6, 52,43,50,0,34, 42,64,50,0,30},
        {73,50,50,0,0, 70,50,50,8,18, 42,58,50,0,2, 40,42,50,0,8, 60,50,50,0,0, 54,50,50,0,4, 52,50,50,0,8, 44,38,50,0,28},
        {74,50,50,15,3, 66,50,50,10,20, 46,60,50,0,6, 40,38,50,0,20, 46,66,50,0,34, 52,34,50,0,28, 48,50,50,0,6, 58,50,50,0,42},
        {75,50,50,0,2, 69,50,50,0,26, 54,50,50,0,28, 42,57,50,0,3, 40,43,50,0,8, 58,37,50,0,28, 54,50,50,0,0, 48,50,50,0,38},
        {68,50,50,0,0, 68,50,50,10,0, 64,50,50,0,12, 56,50,50,0,18, 42,56,50,0,2, 40,43,50,0,6, 48,66,50,0,14, 42,38,50,0,34},
        {72,50,50,10,0, 60,50,50,10,14, 56,50,50,0,16, 42,57,52,0,0, 44,44,50,0,4, 58,50,50,0,0, 48,50,50,0,20, 42,60,50,0,26},
        {73,50,48,0,4, 62,50,47,0,14, 42,57,46,0,5, 38,43,46,0,8, 46,62,50,0,16, 40,64,50,0,8, 30,50,50,0,0, 48,46,50,0,26},
        {72,50,50,0,2, 60,50,50,0,14, 48,62,50,0,8, 40,36,50,0,16, 46,34,50,0,24, 44,66,50,0,28, 52,46,50,0,14, 46,56,50,0,20},
        {80,50,50,0,2, 80,50,50,0,2, 80,50,50,0,4, 80,50,50,0,2, 80,50,50,0,2, 80,50,50,0,2, 80,50,50,0,4, 80,50,50,0,2},
        {70,50,50,0,0, 56,50,50,0,3, 40,56,50,0,0, 38,44,50,0,0, 58,40,50,0,4, 38,62,50,0,16, 40,42,50,0,16, 42,60,50,0,14},
        {74,50,50,0,14, 58,54,50,0,16, 44,60,50,0,8, 34,38,50,0,24, 58,40,50,0,14, 52,62,50,0,14, 54,45,50,0,18, 40,66,50,0,18},
        {76,50,50,0,0, 64,50,50,0,10, 57,50,50,0,16, 44,56,50,0,2, 44,45,50,0,4, 40,62,50,0,6, 48,38,50,0,18, 52,50,50,0,14},
        {70,50,48,0,18, 50,50,50,0,30, 40,58,50,0,22, 38,42,50,0,38, 46,64,50,0,48, 42,36,50,0,50, 48,60,50,0,36, 46,46,50,0,44}};

    private static final AtomicReferenceArray<float[]> READY = new AtomicReferenceArray<float[]>(NAMES.length);

    private Drums() {}

    /** Finished mono sound, or null if it is not rendered yet. Safe on the audio thread. */
    static float[] get(int sound) {
        return builtIn(sound) ? READY.get(sound) : Samples.pad(sound);
    }

    private static boolean builtIn(int sound) { return sound >= 0 && sound < NAMES.length; }

    /** Full name, with the kit. */
    static String name(int sound) {
        if (builtIn(sound)) return NAMES[sound];
        Samples.Info i = Samples.info(sound);
        return i != null ? i.name : Samples.is(sound) ? "Missing recording" : "Sound";
    }

    /** Name without its kit: "Open hat". */
    static String label(int sound) {
        String n = name(sound);
        if (builtIn(sound) && sound < KIT_SOUNDS) n = sound / 8 == BREAKS / 8 ? "Slice " + (sound % 8 + 1) : n.substring(KITS[sound / 8].length() + 1);
        return n.isEmpty() ? n : Character.toUpperCase(n.charAt(0)) + n.substring(1);
    }

    /** Sound number of a pad. */
    static int on(Project.Track t, int pad) { return Math.round(t.p[Params.pad(pad, Params.P_SOUND)]); }

    /** Picture for {@link Icons}. */
    static String picture(int sound) { return builtIn(sound) ? PICTURES[sound] : "wave"; }

    /** Renders a sound if it is missing. Not on the audio thread. */
    static void need(int sound) {
        if (Samples.is(sound)) { Samples.need(sound, false); return; }
        if (!builtIn(sound) || READY.get(sound) != null) return;
        if (sound / 8 == BREAKS / 8) {
            float[][] s = slices();
            for (int i = 0; i < 8; i++) READY.compareAndSet(BREAKS + i, null, s[i]);
        } else READY.compareAndSet(sound, null, make(sound));
    }

    /** Sets every pad control of a track: sounds, levels, places, filters, drive and sends. */
    static void load(Project.Track t, int kit) {
        kit = Math.max(0, Math.min(KITS.length - 1, kit));
        int[] m = MIX[kit];
        for (int d = 0; d < 8; d++) {
            float[] p = t.p;
            p[Params.pad(d, Params.P_SOUND)] = KIT[kit][d];
            p[Params.pad(d, Params.P_LEVEL)] = m[d * 5] / 100f;
            p[Params.pad(d, Params.P_TUNE)] = 0.5f;
            p[Params.pad(d, Params.P_DECAY)] = 1;
            p[Params.pad(d, Params.P_PAN)] = m[d * 5 + 1] / 100f;
            p[Params.pad(d, Params.P_FILTER)] = m[d * 5 + 2] / 100f;
            p[Params.pad(d, Params.P_DRIVE)] = m[d * 5 + 3] / 100f;
            p[Params.pad(d, Params.P_SEND)] = m[d * 5 + 4] / 100f;
        }
        t.patch = KITS[kit];
    }

    static int role(int sound) {
        if (builtIn(sound)) return ROLE[sound];
        Samples.Info i = Samples.info(sound);
        return i != null ? i.role : PERC;
    }

    /** MIDI note a tonal sound is tuned to, or -1. Lets melodies on pads stay in key. */
    static int note(int sound) {
        switch (sound) {
            case 57: return 33; // techno rumble, stab, blip
            case 62: return 57;
            case 63: return 81;
            case 68: return 29; // dubstep sub, wobble, growl
            case 69: case 70: return 41;
            case 78: case 86: return 33; // industrial grind, synthwave bass
            case 87: return 57;
            case 89: case 173: case 174: return 29; // the 808s
            case 95: return 77;
            case 101: return 33;
            case 102: return 57;
            case 103: return 81;
            case 111: return 57;
            case 117: return 81;
            case 133: return 88;
            case 134: return 69;
            case 142: return 64;
            case 151: return 45;
            case 157: return 81;
            case 159: return 57;
            default: return -1;
        }
    }

    /** A closed hat silences the open hat of its kit, and slices of one recording silence each other. */
    static boolean cuts(int struck, int ringing) {
        if (struck < 0 || ringing < 0 || struck == ringing) return false;
        if (struck / 8 == BREAKS / 8 && ringing / 8 == BREAKS / 8) return true;
        if (Samples.is(struck) && Samples.is(ringing)) {
            Samples.Info a = Samples.info(struck), b = Samples.info(ringing);
            if (a != null && b != null && a.set != 0 && a.set == b.set) return true;
        }
        return role(struck) == HAT && role(ringing) == OPEN;
    }

    // ---- building blocks ----

    private static float[] hiss(double len, long seed) {
        float[] b = buf(len);
        long s = seed * 0x9E3779B97F4A7C15L ^ 0x5DEECE66DL;
        for (int i = 0; i < b.length; i++) {
            s ^= s << 13; s ^= s >>> 7; s ^= s << 17;
            b[i] = (int) (s >> 32) / 2147483648f;
        }
        return b;
    }

    /** Drum shell: a sine whose pitch falls in two stages, held for a moment and then dying away. shape above 0 rounds it towards a square. */
    private static float[] body(double len, double end, double a1, double t1, double a2, double t2, double hold, double tau, double shape) {
        float[] b = buf(len);
        double ph = 0, k1 = Math.exp(-1 / (t1 * SR)), k2 = Math.exp(-1 / (t2 * SR)), k = Math.exp(-1 / (tau * SR)), amp = 1;
        int h = (int) (hold * SR);
        double norm = shape > 0 ? 1 / Math.tanh(shape) : 1;
        for (int i = 0; i < b.length; i++) {
            ph += (end + a1 + a2) / SR;
            a1 *= k1;
            a2 *= k2;
            if (i > h) amp *= k;
            double v = Math.sin(2 * Math.PI * ph);
            if (shape > 0) v = Math.tanh(v * shape) * norm;
            b[i] = (float) (v * amp * Math.min(1, i / 24.0));
        }
        return b;
    }

    /** Ringing modes. m: frequency, level, seconds to fall to a third, repeated. */
    private static float[] modes(double len, double... m) {
        float[] b = buf(len);
        for (int j = 0; j + 2 < m.length; j += 3) ring(b, m[j], m[j + 1], m[j + 2], 0);
        return b;
    }

    private static void ring(float[] b, double f, double amp, double tau, double phase) {
        if (f > SR * 0.45) return;
        double w = 2 * Math.PI * f / SR, r = Math.exp(-1 / (tau * SR)), c = 2 * r * Math.cos(w), d = r * r;
        double y1 = Math.sin(phase - w) / r, y2 = Math.sin(phase - 2 * w) / d;
        for (int i = 0; i < b.length; i++) {
            double y = c * y1 - d * y2;
            y2 = y1;
            y1 = y;
            b[i] += (float) (y * amp);
        }
    }

    /** Struck metal plate: many unrelated modes, the high ones dying first. */
    private static float[] plate(double len, int count, double lo, double hi, double tauLo, double tauHi, long seed) {
        java.util.Random r = new java.util.Random(seed);
        float[] b = buf(len);
        for (int j = 0; j < count; j++) {
            double u = (j + r.nextDouble()) / count, f = lo * Math.pow(hi / lo, u);
            ring(b, f, (0.35 + 0.65 * r.nextDouble()) * 1.6 / Math.sqrt(count), tauLo * Math.pow(tauHi / tauLo, u) * (0.6 + 0.8 * r.nextDouble()), r.nextDouble() * 6.28);
        }
        return b;
    }

    private static final double[] SIX = {205.3, 304.4, 369.6, 522.7, 540, 800};

    /** The six clashing square waves inside the old analogue hats. */
    private static float[] squares(double len, double tune) {
        float[] b = buf(len);
        for (double f : SIX) pulse(b, f * tune, 0.5, 0.17);
        return b;
    }

    private static float[] low(float[] b, double hz) { return filter(b, 0, hz, 0.707); }

    private static float[] band(float[] b, double hz, double q) { return filter(b, 1, hz, q); }

    private static float[] high(float[] b, double hz) { return filter(b, 2, hz, 0.707); }

    /** Boosts or cuts around a frequency; gain is a factor. */
    private static float[] bell(float[] b, double hz, double q, double gain) {
        Svf f = new Svf();
        f.set(hz, q);
        for (int i = 0; i < b.length; i++) b[i] += (float) (f.run(b[i], 1) * (gain - 1));
        return b;
    }

    private static float[] scale(float[] b, double g) {
        for (int i = 0; i < b.length; i++) b[i] *= (float) g;
        return b;
    }

    private static float[] fall(float[] b, double attack, double hold, double tau) {
        double k = Math.exp(-1 / (tau * SR)), a = 1;
        int up = Math.max(1, (int) (attack * SR)), h = up + (int) (hold * SR);
        for (int i = 0; i < b.length; i++) {
            if (i > h) a *= k;
            b[i] *= (float) (i < up ? i / (double) up : a);
        }
        return b;
    }

    /** Two-speed fade: mix of it falls fast, the rest slowly. */
    private static float[] fall2(float[] b, double fast, double slow, double mix) {
        double a = mix, c = 1 - mix, ka = Math.exp(-1 / (fast * SR)), kc = Math.exp(-1 / (slow * SR));
        for (int i = 0; i < b.length; i++) {
            b[i] *= (float) ((a + c) * Math.min(1, i / 12.0));
            a *= ka;
            c *= kc;
        }
        return b;
    }

    /** Adds a short burst of noise around a frequency: the beater, stick or finger. */
    private static float[] tick(float[] b, double hz, double q, double tau, double gain, long seed) {
        float[] n = fall(filter(hiss(Math.min(b.length / (double) SR, tau * 9 + 0.002), seed), 1, hz, q), 0.0001, 0.0004, tau);
        return add(b, n, gain * Math.min(3, Math.sqrt(q * 8000 / hz)));
    }

    /** Small natural room: thousands of quiet reflections, darker than the source. */
    private static float[] room(float[] b, double gain, double tau, double lp, long seed) {
        java.util.Random r = new java.util.Random(seed);
        float[] s = low(high(b.clone(), 180), lp), wet = new float[b.length];
        int src = 0;
        for (int i = 0; i < s.length; i++) if (Math.abs(s[i]) > 3e-3f) src = i + 1;
        int end = (int) (Math.min(0.42, tau * 4) * SR);
        double k = 0.05 * Math.sqrt(0.08 / tau);
        for (int d = 190; d < end; d += 12 + r.nextInt(42) + d / 160) {
            float g = (float) ((r.nextBoolean() ? 1 : -1) * k * Math.exp(-d / (tau * SR)) * gain * 3 * Math.sqrt(1 + d / 5000.0));
            for (int i = 0, m = Math.min(src, b.length - d); i < m; i++) wet[i + d] += s[i] * g;
        }
        return add(b, wet, 1);
    }

    static final int SOFT = 0, HARD = 1, FOLD = 2;
    private static final float[] SINC = new float[64];
    static {
        for (int i = 0; i < 64; i++) {
            double x = (i - 31.5) / 4.6, w = 0.5 - 0.5 * Math.cos(2 * Math.PI * (i + 0.5) / 64);
            SINC[i] = (float) (Math.sin(Math.PI * x) / (Math.PI * x) * w / 4.6);
        }
    }

    /** Distortion at four times the sample rate, so heavy settings stay clean of false tones. */
    private static float[] push(float[] b, double gain, int kind) {
        float[] up = new float[b.length * 4 + 64];
        for (int i = 0; i < b.length; i++) {
            float x = (float) (b[i] * gain * 4);
            if (x != 0) for (int j = 0; j < 64; j++) up[i * 4 + j] += x * SINC[j];
        }
        for (int i = 0; i < up.length; i++) {
            float x = up[i];
            up[i] = kind == SOFT ? tanh(x) : kind == HARD ? x / (float) Math.sqrt(Math.sqrt(1 + (double) x * x * x * x)) : (float) Math.sin(x * 1.3);
        }
        for (int i = 0; i < b.length; i++) {
            float s = 0;
            int at = i * 4;
            for (int j = 0; j < 32; j++) s += (up[at + j] + up[at + 63 - j]) * SINC[j]; // mirrors the first filter, so nothing is late
            b[i] = s;
        }
        return b;
    }

    private static float tanh(float x) {
        if (x > 4.9f) return 1;
        if (x < -4.9f) return -1;
        float q = x * x;
        return x * (135135 + q * (17325 + q * (378 + q))) / (135135 + q * (62370 + q * (3150 + q * 28)));
    }

    /** Early sampler: fewer samples per second and fewer bits. */
    private static float[] sampler(float[] b, int hold, double levels, double lp) {
        float top = 1e-6f;
        for (float v : b) top = Math.max(top, Math.abs(v));
        scale(b, 1 / top);
        return low(crush(low(b, SR * 0.42 / hold), hold, levels), lp);
    }

    /** Removes DC, trims the silent end, fades the tail and sets the peak. */
    private static float[] done(float[] b) {
        filter(b, 2, 20, 0.707);
        float top = 1e-6f;
        for (float v : b) top = Math.max(top, Math.abs(v));
        int n = b.length;
        while (n > 1000 && Math.abs(b[n - 1]) < top * 1.5e-4f) n--;
        b = Arrays.copyOf(b, Math.min(b.length, n + 200));
        int f = Math.min(b.length / 5, SR / 16);
        for (int i = 0; i < f; i++) {
            float x = i / (float) f;
            b[b.length - 1 - i] *= x * x * (3 - 2 * x);
        }
        scale(b, 0.95 / top);
        b[0] *= 0.25f;
        return b;
    }

    // ---- drums used by several kits ----

    private static float[] clap(double len, double hz, double q, double gap, double burst, double tail, double tailLevel, long seed) {
        float[] b = buf(len);
        for (int k = 0; k < 4; k++) {
            float[] n = band(hiss(k == 3 ? len : 0.05, seed + k), hz * (1 + 0.05 * (k % 2)), q);
            fall(n, 0.0003, 0, k == 3 ? tail : burst);
            delayAdd(b, n, gap * k * (1 + 0.06 * (k & 1)), k == 3 ? tailLevel : 1 - 0.12 * k);
        }
        return high(b, hz * 0.45);
    }

    /** Snare with a real skin, a crack and wires underneath. */
    private static float[] skin(double len, double f, double bodyTau, double bodyLevel, double wireHz, double wireTau, double wires, double crack, long seed) {
        double wire = wires * 1.8;
        float[] b = scale(body(len, f, f * 0.9, 0.006, f * 0.06, 0.05, 0, bodyTau, 0), bodyLevel);
        add(b, modes(len, f * 1.59, 0.42, bodyTau * 0.6, f * 2.14, 0.3, bodyTau * 0.45, f * 2.65, 0.2, bodyTau * 0.35, f * 3.5, 0.14, bodyTau * 0.25), bodyLevel);
        float[] n = hiss(len, seed), t = n.clone();
        band(n, wireHz, 0.55);
        fall2(n, wireTau * 0.3, wireTau, 0.45);
        fall(high(t, wireHz * 1.9), 0.001, 0, wireTau * 0.7);
        add(b, n, wire);
        add(b, t, wire * 0.4);
        return tick(b, 3200, 0.7, 0.0022, crack, seed + 5);
    }

    private static float[] tomTom(double len, double f, double drop, double tau, double stick, long seed) {
        float[] b = body(len, f, f * drop, 0.02, f * 0.18, 0.09, 0.004, tau, 0);
        add(b, modes(len, f * 1.55, 0.3, tau * 0.4, f * 2.12, 0.18, tau * 0.25, f * 2.9, 0.1, tau * 0.16), 1);
        add(b, fall(low(hiss(len, seed), f * 6), 0.001, 0, tau * 0.35), 0.3);
        return tick(b, 2600, 0.7, 0.003, stick, seed + 1);
    }

    private static float[] shaker(double len, double hz, double rise, double tau, long seed) {
        return fall(add(band(hiss(len, seed), hz, 1.3), plate(len, 20, hz * 0.8, hz * 1.9, 0.2, 0.2, seed), 0.15), rise, 0.004, tau);
    }

    private static float[] cymbal(double len, double lo, double hi, double tau, double ping, long seed) {
        float[] b = plate(len, 90, lo, hi, tau, tau * 0.45, seed);
        add(b, fall2(high(hiss(len, seed + 1), hi * 0.42), tau * 0.08, tau * 0.7, 0.6), 0.45);
        if (ping > 0) add(b, modes(len, lo * 2.03, 1, tau * 0.9, lo * 2.91, 0.8, tau * 0.7, lo * 4.17, 0.5, tau * 0.5), ping);
        return high(b, lo * 0.8);
    }

    private static float[] chip(double len, double from, double to, double tau, double width) {
        float[] b = buf(len);
        double ph = 0;
        for (int i = 0; i < b.length; i++) {
            ph += (to + (from - to) * Math.exp(-(i / 400 * 400) / (tau * SR))) / SR;
            b[i] = ph % 1 < width ? 1 : -1;
        }
        return b;
    }

    /** The noise generator of an old game console, clocked at a given rate. Short mode buzzes. */
    private static float[] shift(double len, double rate, boolean brief) {
        float[] b = buf(len);
        int s = 1;
        double c = 0;
        for (int i = 0; i < b.length; i++) {
            c += rate / SR;
            while (c >= 1) { c -= 1; s = s >> 1 | ((s ^ s >> (brief ? 6 : 1)) & 1) << 14; }
            b[i] = (s & 1) == 0 ? 1 : -1;
        }
        return b;
    }

    /** Volume in sixteen steps, as those consoles had. */
    private static float[] steps(float[] b, double hold, double tau) {
        for (int i = 0; i < b.length; i++) {
            double t = (i / 800 * 800) / (double) SR;
            b[i] *= (float) (Math.round(15 * (t < hold ? 1 : Math.exp(-(t - hold) / tau))) / 15.0);
        }
        return b;
    }

    private static float[] acid808(double len, double hold, double tau, double drive) {
        float[] b = body(len, 43.654, 150, 0.006, 26, 0.03, hold, tau, 0);
        tick(b, 2400, 0.7, 0.002, 0.25, 90);
        return drive > 3 ? low(push(b, drive, HARD), 5200) : push(b, drive, SOFT);
    }

    // ---- the sounds ----

    private static float[] make(int id) {
        float[] a, b, c;
        switch (id) {
            // 808
            case 0: b = body(2.3, 48.5, 110, 0.0042, 7, 0.09, 0.03, 0.46, 0); return done(push(tick(b, 1500, 0.6, 0.0018, 0.3, 1), 0.9, SOFT));
            case 1: b = modes(0.4, 184, 0.9, 0.05, 336, 0.6, 0.03);
                return done(tick(add(b, fall(high(hiss(0.4, 2), 1500), 0.0004, 0, 0.062), 0.6), 4000, 0.6, 0.002, 0.3, 3));
            case 2: b = clap(0.6, 1050, 1.5, 0.0102, 0.0042, 0.075, 0.62, 10); return done(add(b, high(clap(0.6, 3000, 0.6, 0.0102, 0.004, 0.04, 0.4, 14), 2000), 0.2));
            case 3: return done(hat808(0.16, 0.021, 0));
            case 4: return done(hat808(0.95, 0.24, 0.12));
            case 5: b = buf(0.8); pulse(b, 540, 0.5, 0.5); pulse(b, 800, 0.5, 0.5);
                return done(fall2(low(bell(high(b, 520), 900, 1.2, 2), 5200), 0.011, 0.16, 0.55));
            case 6: b = body(0.9, 92, 70, 0.007, 16, 0.07, 0.004, 0.17, 0); add(b, fall(low(hiss(0.9, 4), 420), 0.004, 0, 0.09), 0.35); return done(tick(b, 1800, 0.6, 0.0015, 0.15, 5));
            case 7: b = modes(0.12, 455, 0.8, 0.009, 1667, 1, 0.007, 2490, 0.25, 0.004); return done(high(push(b, 2.5, SOFT), 380));
            // 909
            case 8: b = body(0.8, 49, 210, 0.0075, 62, 0.032, 0.035, 0.145, 0.9); tick(b, 4200, 0.5, 0.0025, 0.75, 6); tick(b, 1400, 0.6, 0.004, 0.3, 7); return done(push(b, 1.7, SOFT));
            case 9: b = body(0.45, 186, 240, 0.006, 20, 0.03, 0.002, 0.052, 0.6); add(b, body(0.45, 332, 260, 0.005, 0, 1, 0, 0.034, 0), 0.55);
                add(b, fall(band(hiss(0.45, 8), 2600, 0.5), 0.0003, 0, 0.045), 0.6); add(b, fall(high(hiss(0.45, 9), 4200), 0.0005, 0, 0.095), 0.7); return done(push(b, 1.3, SOFT));
            case 10: b = clap(0.6, 1250, 1.1, 0.0108, 0.0052, 0.085, 0.6, 20); add(b, high(clap(0.6, 3600, 0.5, 0.0108, 0.005, 0.05, 0.5, 24), 2500), 0.4); return done(push(b, 1.2, SOFT));
            case 11: return done(hat909(0.2, 0.034, 0));
            case 12: return done(hat909(0.75, 0.2, 0.16));
            case 13: b = cymbal(2.0, 2350, 14500, 0.55, 0.32, 31); return done(sampler(b, 2, 40, 13500));
            case 14: b = body(0.8, 104, 130, 0.012, 42, 0.06, 0.02, 0.15, 0.6); add(b, body(0.8, 156, 160, 0.012, 50, 0.05, 0, 0.09, 0), 0.35);
                return done(push(tick(b, 1800, 0.5, 0.012, 0.35, 11), 1.3, SOFT));
            case 15: b = modes(0.12, 222, 0.7, 0.012, 502, 0.9, 0.009, 1010, 0.9, 0.006); return done(high(push(tick(b, 5200, 0.6, 0.0018, 0.6, 12), 3, SOFT), 250));
            // 606
            case 16: b = body(0.35, 63, 85, 0.004, 9, 0.03, 0, 0.066, 0); add(b, body(0.35, 126, 40, 0.004, 0, 1, 0, 0.028, 0), 0.4); return done(high(tick(b, 2300, 0.6, 0.0016, 0.4, 13), 44));
            case 17: b = modes(0.25, 214, 0.75, 0.028, 402, 0.2, 0.016); return done(add(b, fall(band(high(hiss(0.25, 14), 2400), 5200, 0.6), 0.0004, 0, 0.042), 0.95));
            case 18: b = squares(0.1, 1.38); add(b, hiss(0.1, 15), 0.08); return done(fall(high(high(bell(b, 9400, 2.2, 3.2), 8200), 7000), 0.0003, 0, 0.0145));
            case 19: b = squares(0.7, 1.38); add(b, hiss(0.7, 16), 0.06); return done(fall(high(high(bell(b, 9400, 2.2, 3.2), 7800), 6500), 0.0008, 0, 0.13));
            case 20: b = body(0.6, 118, 55, 0.006, 12, 0.05, 0, 0.115, 0); return done(tick(add(b, fall(low(hiss(0.6, 17), 700), 0.002, 0, 0.05), 0.25), 2400, 0.6, 0.0015, 0.25, 18));
            case 21: b = body(0.5, 184, 80, 0.006, 16, 0.04, 0, 0.09, 0); return done(tick(add(b, fall(low(hiss(0.5, 19), 1000), 0.002, 0, 0.04), 0.25), 2800, 0.6, 0.0015, 0.25, 18));
            case 22: b = squares(1.6, 1.26); a = b.clone(); high(b, 7600); band(a, 3700, 1.6); fall2(b, 0.03, 0.42, 0.4); fall(a, 0.0004, 0, 0.12); return done(add(b, a, 0.45));
            case 23: b = modes(0.5, 214, 0.6, 0.024, 402, 0.25, 0.014); add(b, fall2(high(hiss(0.5, 20), 3200), 0.02, 0.12, 0.35), 0.8); return done(add(b, fall(high(squares(0.5, 1.7), 6000), 0.0004, 0, 0.06), 0.4));
            // 707
            case 24: b = body(0.4, 62, 150, 0.006, 40, 0.022, 0.028, 0.045, 0.4); add(b, modes(0.4, 410, 0.18, 0.012, 1150, 0.12, 0.005), 1); tick(b, 3600, 0.6, 0.0022, 0.55, 21);
                return done(push(sampler(b, 2, 1200, 9000), 1.4, SOFT));
            case 25: b = skin(0.35, 212, 0.045, 0.75, 2300, 0.07, 0.75, 0.9, 22); return done(sampler(push(b, 1.3, SOFT), 2, 1200, 10500));
            case 26: b = clap(0.4, 1500, 0.9, 0.0085, 0.0045, 0.05, 0.75, 30); return done(sampler(push(b, 1.3, SOFT), 2, 1200, 10000));
            case 27: b = plate(0.14, 60, 3800, 13000, 0.03, 0.02, 40); add(b, high(hiss(0.14, 41), 6000), 0.45); return done(sampler(fall(high(b, 4500), 0.0003, 0.004, 0.018), 2, 300, 11500));
            case 28: b = plate(0.6, 80, 3600, 13000, 0.32, 0.2, 40); add(b, high(hiss(0.6, 41), 6000), 0.4); return done(sampler(fall(high(b, 4200), 0.0003, 0.1, 0.11), 2, 300, 11500));
            case 29: return done(sampler(push(tomTom(0.7, 98, 0.7, 0.14, 0.7, 42), 1.2, SOFT), 2, 1200, 9000));
            case 30: b = jingle(0.4, 5600, 0.055, 43); return done(sampler(b, 2, 600, 11500));
            case 31: b = buf(0.35); pulse(b, 562, 0.5, 0.5); pulse(b, 845, 0.5, 0.45); add(b, modes(0.35, 1690, 0.4, 0.05, 2560, 0.3, 0.03), 1); return done(sampler(fall2(band(b, 1400, 0.5), 0.008, 0.075, 0.4), 2, 900, 9000));
            // Linn
            case 32: b = body(0.4, 68, 90, 0.007, 14, 0.04, 0.012, 0.058, 0.3); add(b, modes(0.4, 176, 0.3, 0.03, 318, 0.18, 0.016), 1); tick(b, 2700, 0.8, 0.0035, 0.8, 50);
                return done(sampler(push(room(b, 0.35, 0.03, 4000, 1), 1.2, SOFT), 2, 180, 8500));
            case 33: b = skin(0.5, 178, 0.075, 0.95, 1900, 0.10, 0.7, 0.8, 51); add(b, modes(0.5, 432, 0.22, 0.08), 1); return done(sampler(push(room(b, 0.5, 0.06, 6000, 2), 1.35, SOFT), 2, 180, 9500));
            case 34: b = clap(0.5, 1180, 0.8, 0.0125, 0.007, 0.045, 0.8, 52); add(b, clap(0.5, 2300, 0.8, 0.0092, 0.005, 0.03, 0.6, 58), 0.5); return done(sampler(room(b, 0.6, 0.05, 6000, 3), 2, 160, 9500));
            case 35: b = plate(0.18, 70, 2900, 12000, 0.05, 0.03, 53); add(b, high(hiss(0.18, 54), 5000), 0.3); return done(sampler(fall(high(b, 3600), 0.0004, 0.006, 0.024), 2, 120, 10500));
            case 36: b = plate(0.75, 90, 2700, 12000, 0.4, 0.25, 53); add(b, high(hiss(0.75, 54), 5000), 0.25); return done(sampler(fall(high(b, 3300), 0.0004, 0.13, 0.12), 2, 120, 10500));
            case 37: b = modes(0.22, 392, 0.8, 0.02, 1070, 0.8, 0.012, 1730, 0.7, 0.009, 2620, 0.4, 0.005); tick(b, 3000, 0.7, 0.002, 0.9, 55); return done(sampler(room(b, 0.6, 0.04, 6000, 4), 2, 180, 9500));
            case 38: return done(sampler(push(room(tomTom(0.9, 88, 0.55, 0.2, 0.8, 56), 0.3, 0.05, 4500, 5), 1.15, SOFT), 2, 180, 8000));
            case 39: b = shaker(0.16, 6800, 0.008, 0.016, 57); return done(sampler(delayAdd(b, shaker(0.1, 7600, 0.003, 0.012, 59), 0.02, 0.6), 2, 140, 12000));
            // Simmons
            case 40: b = body(0.7, 54, 190, 0.011, 80, 0.045, 0.02, 0.14, 0.7); add(b, fall(low(hiss(0.7, 60), 1800), 0.0003, 0, 0.018), 0.5); return done(push(tick(b, 3000, 0.5, 0.0015, 0.8, 61), 1.5, SOFT));
            case 41: b = body(0.7, 172, 300, 0.012, 120, 0.05, 0.01, 0.085, 0.8); add(b, fall(band(hiss(0.7, 62), 1700, 0.45), 0.0003, 0.02, 0.105), 1.15); return done(push(tick(b, 3000, 0.5, 0.0015, 0.8, 63), 1.7, SOFT));
            case 42: b = squares(0.14, 2.35); add(b, hiss(0.14, 64), 0.4); return done(fall(high(bell(b, 7000, 1.5, 2), 5600), 0.0003, 0, 0.022));
            case 43: b = squares(1.3, 2.35); add(b, hiss(1.3, 65), 0.5); return done(fall2(high(bell(b, 6000, 1.2, 2), 4200), 0.05, 0.3, 0.4));
            case 44: return done(hexTom(190, 66));
            case 45: return done(hexTom(122, 67));
            case 46: return done(hexTom(74, 68));
            case 47: b = body(0.6, 58, 4200, 0.016, 900, 0.06, 0.02, 0.13, 1.2); return done(push(tick(b, 4000, 0.5, 0.004, 0.5, 69), 1.3, SOFT));
            // CR-78
            case 48: b = body(0.45, 71, 22, 0.012, 5, 0.05, 0, 0.088, 0); add(b, modes(0.45, 143, 0.12, 0.04), 1); return done(tick(b, 900, 0.6, 0.002, 0.12, 70));
            case 49: b = modes(0.25, 244, 0.5, 0.02, 470, 0.25, 0.012); return done(add(b, fall(band(hiss(0.25, 71), 3100, 0.9), 0.0006, 0, 0.045), 0.9));
            case 50: b = hiss(0.09, 72); add(b, squares(0.09, 2.9), 0.8); return done(fall(high(band(b, 9000, 1.4), 6500), 0.0005, 0, 0.011));
            case 51: b = hiss(0.7, 73); add(b, squares(0.7, 2.9), 1.2); return done(fall(high(band(b, 7600, 1.1), 5200), 0.002, 0, 0.14));
            case 52: b = modes(0.09, 1790, 1, 0.0075, 895, 0.25, 0.006); return done(b);
            case 53: b = body(0.3, 392, 60, 0.004, 0, 1, 0, 0.042, 0); return done(add(b, modes(0.3, 800, 0.15, 0.015), 1));
            case 54: b = jingle(0.35, 7200, 0.06, 74); return done(b);
            case 55: return done(guiro());
            // Techno
            case 56: b = body(0.7, 47, 260, 0.0055, 70, 0.028, 0.05, 0.12, 0.5); tick(b, 5000, 0.5, 0.0016, 0.7, 75); tick(b, 1100, 0.7, 0.006, 0.35, 76); push(b, 2.4, SOFT); return done(push(bell(b, 95, 0.8, 1.25), 1.6, HARD));
            case 57: b = body(1.3, 55, 120, 0.01, 0, 1, 0.01, 0.12, 0); a = b.clone();
                rumble(b, a);
                return done(b);
            case 58: b = clap(0.7, 1350, 0.9, 0.011, 0.005, 0.07, 0.7, 77); add(b, high(clap(0.7, 4200, 0.5, 0.011, 0.004, 0.05, 0.5, 80), 3000), 0.35); return done(push(room(b, 0.8, 0.11, 7000, 6), 1.6, SOFT));
            case 59: b = plate(0.16, 40, 6500, 16500, 0.05, 0.03, 82); add(b, high(squares(0.16, 1.62), 7600), 0.9); add(b, high(hiss(0.16, 83), 8000), 0.5); return done(push(fall(high(b, 7000), 0.0002, 0.003, 0.021), 1.5, SOFT));
            case 60: b = plate(0.6, 60, 5600, 16000, 0.4, 0.3, 82); add(b, high(squares(0.6, 1.62), 7000), 0.9); add(b, high(hiss(0.6, 83), 7500), 0.5); return done(push(fall(high(b, 6200), 0.0008, 0.05, 0.10), 1.8, SOFT));
            case 61: b = cymbal(1.9, 2900, 15500, 0.5, 0.2, 84); return done(push(b, 1.3, SOFT));
            case 62: return done(add(room(chord(57, new int[]{0, 3, 7, 10}, 300, 5600, 0.055, 0.13, 1.0), 0.9, 0.12, 3500, 7), tick(buf(1.0), 2500, 0.6, 0.002, 0.3, 85), 1));
            case 63: b = strike(880, 1.5, 3.2, 0.018, 0.055, 0.6); return done(room(b, 0.8, 0.1, 6000, 8));
            // Dubstep
            case 64: b = body(0.55, 50, 300, 0.005, 95, 0.02, 0.05, 0.085, 0.5); tick(b, 4500, 0.5, 0.002, 0.8, 86); tick(b, 180, 0.8, 0.02, 0.4, 87); return done(push(push(b, 2.2, SOFT), 1.5, HARD));
            case 65: b = body(0.8, 196, 330, 0.005, 40, 0.03, 0.012, 0.075, 0.8); add(b, skin(0.8, 246, 0.05, 0.4, 2400, 0.14, 1, 1.1, 88), 0.8); add(b, clap(0.8, 1900, 0.7, 0.009, 0.005, 0.1, 0.8, 89), 0.45);
                return done(push(room(push(b, 1.4, SOFT), 0.9, 0.13, 8000, 9), 1.7, HARD));
            case 66: b = plate(0.12, 40, 7000, 17000, 0.04, 0.03, 93); add(b, high(hiss(0.12, 94), 8500), 0.7); return done(push(fall(high(b, 7600), 0.0002, 0.002, 0.017), 1.4, SOFT));
            case 67: b = plate(0.85, 80, 4800, 16500, 0.5, 0.35, 95); add(b, high(hiss(0.85, 96), 7000), 0.6); return done(push(fall(high(b, 5200), 0.001, 0.09, 0.14), 1.6, SOFT));
            case 68: b = body(1.4, 43.654, 0, 1, 0, 1, 0.55, 0.28, 0); fall(b, 0.004, 1.4, 1); return done(add(push(b, 1.5, SOFT), low(push(b.clone(), 4, HARD), 260), 0.25));
            case 69: return done(wobble());
            case 70: return done(growl());
            case 71: b = body(0.8, 70, 5600, 0.03, 700, 0.1, 0.02, 0.17, 0.8); add(b, fall(band(hiss(0.8, 97), 2600, 0.8), 0.001, 0, 0.1), 0.35); return done(room(push(b, 1.5, SOFT), 0.8, 0.12, 7000, 10));
            // Industrial
            case 72: b = body(0.75, 46, 300, 0.006, 110, 0.03, 0.05, 0.15, 0.8); tick(b, 1000, 0.5, 0.02, 0.6, 98); push(b, 4, HARD); add(b, strike(311, 2.31, 4, 0.02, 0.03, 0.75), 0.25); return done(push(room(b, 0.6, 0.08, 4000, 11), 1.8, HARD));
            case 73: b = skin(0.7, 164, 0.07, 0.9, 1500, 0.12, 1, 1, 99); add(b, strike(431, 2.76, 5, 0.05, 0.09, 0.7), 0.55); push(b, 2.5, HARD); return done(room(crush(b, 2, 20), 0.9, 0.12, 6000, 12));
            case 74: b = band(hiss(0.14, 100), 6400, 1.3); return done(push(fall(add(b, high(hiss(0.14, 101), 9000), 0.4), 0.0002, 0.003, 0.019), 3, SOFT));
            case 75: b = hiss(1.1, 102); filter(b, 1, 5200, 0.7); add(b, band(hiss(1.1, 103), 2100, 5), 0.6); return done(high(fall(b, 0.014, 0.05, 0.19), 1500));
            case 76: b = strike(1130, 1.4142, 3.2, 0.12, 0.3, 1.8); add(b, modes(1.8, 742, 0.5, 0.2, 1973, 0.6, 0.35, 2675, 0.6, 0.22, 3389, 0.4, 0.3, 4821, 0.35, 0.16, 6130, 0.2, 0.1), 0.7); return done(tick(b, 5000, 0.6, 0.003, 0.9, 104));
            case 77: b = strike(233, 2.83, 4.5, 0.05, 0.16, 1.2); add(b, modes(1.2, 466, 0.5, 0.25, 1287, 0.5, 0.18, 2521, 0.3, 0.1), 0.6); tick(b, 2200, 0.8, 0.008, 0.9, 105); return done(room(push(b, 1.8, SOFT), 0.8, 0.12, 5000, 13));
            case 78: b = sawBass(33, 0.011, 0.5, 150, 2600, 0.14, 0, 2.2, 5, 0.3, 0.8); return done(low(push(crush(b, 2, 36), 1.6, HARD), 9000));
            case 79: b = body(1.7, 38, 150, 0.02, 60, 0.09, 0.03, 0.3, 0.6); add(b, fall(low(hiss(1.7, 106), 1500), 0.0005, 0.02, 0.17), 1.2); add(b, strike(97, 3.37, 6, 0.2, 0.35, 1.7), 0.4); push(b, 2.4, HARD); return done(room(b, 1.3, 0.14, 4000, 14));
            // Synthwave
            case 80: b = body(0.55, 53, 170, 0.007, 45, 0.03, 0.04, 0.09, 0.4); tick(b, 3400, 0.6, 0.003, 0.95, 107); return done(push(room(b, 0.4, 0.06, 4500, 15), 1.7, SOFT));
            case 81: b = skin(0.75, 183, 0.09, 1, 1900, 0.09, 0.8, 1, 108); c = add(band(hiss(0.75, 109), 1500, 0.4), high(hiss(0.75, 110), 5000), 0.35); gate(fall(c, 0.004, 0.02, 0.32), 0.24, 0.035); return done(push(add(b, c, 0.55), 1.7, SOFT));
            case 82: b = clap(0.8, 1150, 0.9, 0.012, 0.006, 0.09, 0.7, 111); add(b, high(clap(0.8, 3500, 0.5, 0.012, 0.005, 0.07, 0.6, 115), 2500), 0.35); c = room(b, 1.5, 0.2, 7000, 16); return done(gate(push(c, 1.3, SOFT), 0.34, 0.06));
            case 83: b = squares(0.16, 1.18); add(b, hiss(0.16, 119), 0.7); return done(sampler(fall(high(high(b, 7600), 5000), 0.0003, 0, 0.026), 2, 200, 14000));
            case 84: b = squares(0.9, 1.18); add(b, hiss(0.9, 120), 0.6); return done(fall(high(high(b, 7000), 5000), 0.0008, 0.06, 0.17));
            case 85: b = body(1.0, 98, 210, 0.03, 40, 0.12, 0.02, 0.2, 0.6); tick(b, 2400, 0.5, 0.005, 0.7, 121); c = fall(band(hiss(1.0, 122), 900, 0.5), 0.003, 0.02, 0.3); add(b, c, 0.45); return done(gate(push(b, 1.6, SOFT), 0.42, 0.12));
            case 86: b = sawBass(33, 0.004, 0.4, 240, 3000, 0.07, 0, 1.4, 1.5, 0.28, 0.65); return done(tick(b, 1800, 0.6, 0.002, 0.15, 123));
            case 87: return done(room(chord(57, new int[]{0, 7, 12, 15}, 500, 7000, 0.16, 0.42, 1.8), 0.7, 0.16, 5000, 17));
            // Trap
            case 88: b = body(0.4, 55, 280, 0.005, 80, 0.018, 0.03, 0.06, 0.5); tick(b, 3800, 0.6, 0.0025, 0.9, 124); return done(push(push(b, 2, SOFT), 1.4, HARD));
            case 89: return done(acid808(2.2, 0.25, 0.42, 2));
            case 90: b = skin(0.4, 208, 0.036, 0.8, 3000, 0.075, 0.9, 1.1, 125); add(b, clap(0.4, 2400, 0.8, 0.004, 0.004, 0.06, 0.8, 126), 0.4); return done(push(b, 1.8, HARD));
            case 91: b = clap(0.6, 1500, 0.8, 0.0095, 0.0045, 0.055, 0.9, 130); add(b, high(clap(0.6, 5000, 0.5, 0.0095, 0.004, 0.06, 0.7, 134), 3000), 0.4); return done(push(room(b, 0.8, 0.09, 8000, 18), 1.6, HARD));
            case 92: b = plate(0.1, 30, 7500, 17500, 0.04, 0.03, 138); add(b, high(squares(0.1, 2.1), 9000), 1); add(b, high(hiss(0.1, 139), 9500), 0.4); return done(fall(high(b, 8200), 0.0002, 0.001, 0.0135));
            case 93: b = plate(0.7, 60, 6000, 17000, 0.4, 0.3, 140); add(b, high(squares(0.7, 2.1), 8000), 0.8); add(b, high(hiss(0.7, 141), 8000), 0.4); return done(fall(high(b, 7000), 0.0006, 0.05, 0.12));
            case 94: b = strike(1720, 0.53, 1.2, 0.01, 0.018, 0.2); tick(b, 3600, 0.8, 0.003, 0.8, 142); return done(push(room(b, 0.6, 0.05, 7000, 19), 1.6, SOFT));
            case 95: b = strike(698.46, 3.5, 1.7, 0.22, 0.5, 2.0); add(b, strike(1396.9, 1, 0.4, 0.2, 0.3, 2.0), 0.3); add(b, modes(2.0, 700.3, 0.4, 0.7), 1); return done(room(b, 0.7, 0.16, 6500, 20));
            // Hardcore
            case 96: return done(gabber(0.62, 0.09, 0.14, 12));
            case 97: b = body(0.45, 230, 380, 0.007, 60, 0.03, 0.005, 0.05, 0.6); add(b, fall(high(hiss(0.45, 143), 1800), 0.0003, 0.015, 0.075), 0.95); return done(push(b, 3, HARD));
            case 98: b = clap(0.5, 900, 0.6, 0.007, 0.006, 0.1, 1.1, 144); add(b, high(clap(0.5, 4500, 0.5, 0.0085, 0.004, 0.05, 0.6, 148), 3000), 0.4); return done(push(b, 7, HARD));
            case 99: b = squares(0.12, 1.75); add(b, hiss(0.12, 152), 0.6); return done(push(fall(high(high(b, 7000), 6000), 0.0002, 0.003, 0.018), 3, HARD));
            case 100: b = plate(0.5, 60, 4500, 16000, 0.4, 0.3, 153); add(b, high(hiss(0.5, 154), 6000), 0.8); return done(push(fall(high(b, 5500), 0.0005, 0.07, 0.07), 2.4, HARD));
            case 101: b = body(0.5, 55, 0, 1, 0, 1, 0.24, 0.05, 0); fall(b, 0.012, 0.5, 1); push(b, 9, HARD); a = band(b.clone(), 700, 0.8); return done(add(low(b, 3800), a, 0.6));
            case 102: return done(hoover());
            case 103: return done(screech());
            // Lo-fi
            case 104: b = body(0.5, 56, 95, 0.008, 22, 0.04, 0.02, 0.085, 0.4); add(b, modes(0.5, 172, 0.2, 0.03), 1); return done(dust(push(tick(b, 1500, 0.6, 0.004, 0.4, 155), 1.6, SOFT), 4800, 1));
            case 105: b = skin(0.45, 188, 0.06, 0.9, 1700, 0.075, 0.75, 0.6, 156); return done(dust(push(room(b, 0.8, 0.07, 4500, 21), 1.8, SOFT), 6200, 2));
            case 106: b = plate(0.16, 60, 3200, 11000, 0.05, 0.03, 157); add(b, high(hiss(0.16, 158), 5000), 0.5); return done(dust(fall(high(b, 3800), 0.0008, 0.002, 0.022), 7800, 3));
            case 107: b = plate(0.6, 70, 2900, 11000, 0.35, 0.2, 159); add(b, high(hiss(0.6, 160), 4500), 0.4); return done(dust(fall(high(b, 3300), 0.002, 0.05, 0.1), 7200, 4));
            case 108: b = modes(0.25, 430, 0.8, 0.02, 1180, 0.8, 0.011, 1890, 0.5, 0.007); tick(b, 2500, 0.7, 0.002, 0.6, 161); return done(dust(room(b, 0.8, 0.06, 4500, 22), 6500, 5));
            case 109: return done(dust(delayAdd(shaker(0.22, 5200, 0.018, 0.02, 162), shaker(0.12, 5800, 0.004, 0.012, 163), 0.045, 0.45), 8000, 6));
            case 110: return done(crackle());
            case 111: return done(dust(tine(), 5200, 7));
            // Glitch
            case 112: b = body(0.32, 52, 700, 0.003, 60, 0.02, 0.05, 0.03, 1.5); push(b, 3, HARD); return done(gate(tick(b, 7000, 0.5, 0.001, 1, 164), 0.17, 0.004));
            case 113: b = shift(0.3, 21000, false); for (int i = 0; i < b.length; i++) b[i] *= (i / 700 * 37 % 11 < 7) ? 1 : 0.15f; fall(b, 0.0001, 0.02, 0.035); add(b, body(0.3, 240, 900, 0.004, 0, 1, 0.01, 0.03, 1), 1); return done(high(push(b, 1.2, HARD), 150));
            case 114: b = new float[1100]; for (int i = 0; i < 9; i++) b[i + 1] = i < 3 ? 1 : i < 6 ? -0.8f : 0.3f; ring(b, 6200, 0.5, 0.0011, 0); ring(b, 11300, 0.4, 0.0006, 0); return done(b);
            case 115: b = hiss(0.32, 165); for (int i = 0; i < b.length; i++) b[i] *= (i / 331 * 7919 >> 3 & 3) == 0 ? 1 : (i / 97 & 1) * 0.35f; return done(gate(high(crush(b, 3, 5), 2600), 0.26, 0.006));
            case 116: b = buf(0.12); double ph = 0; for (int i = 0; i < b.length; i++) { double t = i / (double) b.length; ph += 160 * Math.pow(70, t * t * 0.3 + t * 0.7) / SR; b[i] = (float) (Math.sin(6.2832 * ph + 1.5 * Math.sin(6.2832 * ph * 0.5)) * Math.min(1, i / 60.0) * Math.min(1, (1 - t) * 12)); } return done(b);
            case 117: b = strike(880, 3, 2.4, 0.004, 0.028, 0.25); return done(crush(b, 2, 60));
            case 118: b = strike(147, 3.71, 9, 0.05, 0.07, 0.45); add(b, body(0.45, 60, 300, 0.006, 0, 1, 0.02, 0.05, 0), 0.8); b = crush(push(b, 2.5, FOLD), 9, 7); return done(gate(tick(b, 6000, 0.5, 0.002, 0.6, 166), 0.28, 0.02));
            case 119: return done(stutter());
            // Chip
            case 128: b = chip(0.32, 330, 48, 0.022, 0.5); tri4(b, 330, 48, 0.022); return done(steps(b, 0.05, 0.06));
            case 129: b = shift(0.28, 14000, false); add(b, chip(0.28, 420, 150, 0.014, 0.5), 0.35); return done(steps(b, 0.015, 0.05));
            case 130: return done(steps(high(shift(0.09, 44700, false), 2500), 0.001, 0.018));
            case 131: return done(steps(high(shift(0.4, 44700, false), 2500), 0.02, 0.1));
            case 132: b = buf(0.4); tri4(b, 420, 95, 0.06); return done(steps(b, 0.06, 0.09));
            case 133: b = buf(0.55); a = pulse(buf(0.075), 987.77, 0.5, 1); c = pulse(buf(0.47), 1318.51, 0.5, 1); add(b, a, 1); delayAdd(b, steps(c, 0.02, 0.13), 0.075, 1); return done(low(b, 14000));
            case 134: b = buf(0.5); for (int k = 0; k < 30; k++) delayAdd(b, pulse(new float[800], new double[]{440, 523.25, 659.26, 880}[k % 4], 0.25, 1), k * 800 / (double) SR, 1); return done(low(steps(b, 0.05, 0.14), 13000));
            case 135: b = buf(0.35); ph = 0; for (int i = 0; i < b.length; i++) { ph += (110 + 3200 * Math.exp(-(i / 200 * 200) / (0.05 * SR))) / SR; b[i] = ph % 1 < 0.25 ? 1 : -1; } return done(low(steps(b, 0.04, 0.09), 12000));
            // World
            case 136: b = tomTom(1.5, 62, 0.45, 0.32, 0.6, 167); add(b, fall(low(hiss(1.5, 168), 900), 0.0005, 0, 0.03), 0.7); return done(push(room(b, 1, 0.14, 3500, 23), 1.4, SOFT));
            case 137: b = modes(0.4, 412, 0.8, 0.035, 655, 0.6, 0.028, 930, 0.6, 0.022, 1420, 0.5, 0.015, 2230, 0.4, 0.01); tick(b, 2700, 0.6, 0.005, 1.5, 169); return done(room(push(b, 1.5, SOFT), 0.7, 0.07, 6000, 24));
            case 138: return done(delayAdd(shaker(0.25, 7200, 0.02, 0.022, 170), shaker(0.12, 8000, 0.004, 0.01, 171), 0.05, 0.35));
            case 139: b = modes(2.0, 1562, 0.3, 0.7, 3017, 0.7, 0.6, 4680, 0.8, 0.5, 6390, 0.7, 0.4, 8120, 0.6, 0.35, 10240, 0.4, 0.25, 12730, 0.3, 0.2, 4695, 0.4, 0.5); return done(tick(b, 9000, 0.7, 0.002, 0.5, 172));
            case 140: b = body(0.6, 196, 60, 0.005, 6, 0.05, 0.003, 0.115, 0); add(b, modes(0.6, 312, 0.22, 0.05, 498, 0.25, 0.035, 742, 0.12, 0.02), 1); return done(room(tick(b, 1300, 0.7, 0.005, 0.7, 173), 0.5, 0.06, 5000, 25));
            case 141: b = body(0.35, 418, 90, 0.004, 0, 1, 0, 0.05, 0); add(b, modes(0.35, 690, 0.3, 0.025, 1080, 0.2, 0.014), 1); return done(room(tick(b, 2400, 0.7, 0.003, 0.8, 174), 0.4, 0.05, 6000, 26));
            case 142: b = body(0.9, 329.63, 40, 0.005, -6, 0.1, 0, 0.17, 0); add(b, modes(0.9, 659.8, 0.6, 0.16, 990, 0.4, 0.1, 1322, 0.22, 0.07, 1655, 0.12, 0.05), 1); add(b, body(0.9, 88, 50, 0.05, 0, 1, 0, 0.1, 0), 0.35); return done(tick(b, 3000, 0.7, 0.003, 0.8, 175));
            case 143: b = modes(0.8, 741, 1, 0.13, 1486, 0.4, 0.08, 2239, 0.6, 0.1, 3180, 0.35, 0.05, 4370, 0.25, 0.04, 744, 0.4, 0.15); return done(tick(b, 3800, 0.7, 0.002, 0.5, 176));
            // Garage
            case 144: b = body(0.45, 54, 230, 0.0055, 60, 0.022, 0.035, 0.07, 0.4); add(b, modes(0.45, 260, 0.2, 0.01), 1); tick(b, 3000, 0.6, 0.003, 0.85, 177); return done(push(b, 1.8, SOFT));
            case 145: b = skin(0.28, 236, 0.03, 0.9, 2700, 0.042, 0.75, 1.2, 178); add(b, modes(0.28, 850, 0.4, 0.012), 1); return done(push(room(b, 0.6, 0.04, 7000, 27), 1.6, SOFT));
            case 146: b = clap(0.4, 1700, 0.8, 0.0075, 0.0042, 0.035, 0.9, 179); add(b, high(clap(0.4, 5000, 0.5, 0.0075, 0.004, 0.035, 0.6, 183), 3000), 0.35); return done(push(room(b, 0.6, 0.06, 8000, 28), 1.4, SOFT));
            case 147: b = plate(0.12, 50, 5200, 15500, 0.04, 0.03, 187); add(b, high(hiss(0.12, 188), 7500), 0.55); return done(fall(high(b, 6000), 0.0002, 0.001, 0.0165));
            case 148: b = plate(0.45, 70, 4600, 15500, 0.35, 0.25, 189); add(b, high(hiss(0.45, 190), 6500), 0.5); return done(push(fall(high(b, 5000), 0.0006, 0.05, 0.06), 1.4, SOFT));
            case 149: return done(delayAdd(shaker(0.2, 4600, 0.022, 0.02, 191), shaker(0.1, 8000, 0.003, 0.01, 192), 0.05, 0.5));
            case 150: b = modes(0.2, 832, 1, 0.024, 1294, 0.5, 0.014, 2150, 0.35, 0.008); return done(room(tick(b, 2600, 0.8, 0.0015, 0.5, 193), 0.6, 0.05, 6000, 29));
            case 151: return done(organ());
            // Ambient
            case 152: b = fall(body(1.0, 50, 26, 0.02, 6, 0.09, 0.02, 0.19, 0), 0.006, 1, 1); return done(room(low(b, 900), 1.4, 0.18, 1200, 30));
            case 153: b = band(hiss(0.8, 194), 2100, 0.45); fall(b, 0.028, 0.01, 0.075); add(b, body(0.8, 190, 20, 0.02, 0, 1, 0, 0.05, 0), 0.12); return done(room(b, 1, 0.16, 5000, 31));
            case 154: b = modes(0.3, 5230, 0.8, 0.012, 7810, 0.6, 0.009, 10400, 0.3, 0.007); add(b, fall(high(hiss(0.3, 195), 7000), 0.002, 0, 0.012), 0.25); return done(room(b, 1, 0.09, 9000, 32));
            case 155: b = hiss(1.6, 196); a = b.clone(); band(b, 1300, 1.4); band(a, 5200, 0.8); add(b, a, 0.5); return done(swell(b, 0.35, 0.28));
            case 156: b = drop(); return done(room(b, 1.6, 0.18, 6000, 33));
            case 157: b = modes(2.2, 880, 1, 0.55, 882.2, 0.4, 0.5, 2428, 0.45, 0.3, 4752, 0.25, 0.16, 7830, 0.12, 0.08); return done(room(tick(b, 6000, 0.8, 0.0015, 0.2, 197), 0.9, 0.18, 7000, 34));
            case 158: b = modes(0.5, 311, 1, 0.05, 795, 0.45, 0.028, 1480, 0.2, 0.014); return done(room(tick(b, 1500, 0.8, 0.003, 0.3, 198), 1.2, 0.15, 3500, 35));
            case 159: b = modes(3.6, 220, 1, 1.0, 221.1, 0.6, 1.1, 598, 0.6, 0.8, 600.3, 0.35, 0.8, 1131, 0.3, 0.5, 1796, 0.15, 0.3); return done(fall(b, 0.008, 9, 1));
            // Single sounds
            case 160: b = body(0.6, 252, 50, 0.005, 6, 0.04, 0, 0.09, 0); return done(b);
            case 161: return done(modes(0.15, 2500, 1, 0.017, 1900, 0.15, 0.006));
            case 162: return done(fall(high(high(hiss(0.09, 199), 5400), 5400), 0.012, 0, 0.012));
            case 163: b = squares(2.4, 1); a = b.clone(); high(high(b, 7400), 6000); band(a, 3500, 2); fall2(b, 0.04, 0.6, 0.35); fall(a, 0.0004, 0, 0.25); return done(add(b, a, 0.5));
            case 164: return done(sampler(cymbal(2.6, 1900, 15000, 0.75, 0, 200), 2, 40, 13500));
            case 165: return done(sampler(cymbal(2.0, 2400, 12500, 0.5, 0, 201), 2, 300, 11500));
            case 166: b = body(0.5, 178, 70, 0.005, 6, 0.05, 0.002, 0.085, 0); add(b, modes(0.5, 290, 0.25, 0.04, 455, 0.2, 0.025), 1); return done(sampler(tick(b, 1500, 0.7, 0.004, 0.8, 202), 2, 160, 8500));
            case 167: b = buf(0.4); pulse(b, 587, 0.5, 0.5); pulse(b, 872, 0.5, 0.4); return done(fall2(band(b, 1900, 1.3), 0.01, 0.06, 0.5));
            case 168: return done(fall(high(hiss(0.07, 203), 7500), 0.004, 0, 0.011));
            case 169: b = tick(tick(buf(0.35), 2300, 2.2, 0.006, 1, 204), 1500, 1.5, 0.004, 0.5, 205); return done(room(delayAdd(b, tick(buf(0.05), 2500, 2, 0.004, 0.5, 206), 0.009, 1), 1.2, 0.07, 7000, 36));
            case 170: b = cymbal(1.8, 2300, 15000, 0.5, 0, 207); for (int i = 0, j = b.length - 1; i < j; i++, j--) { float v = b[i]; b[i] = b[j]; b[j] = v; } for (int i = 0; i < 300; i++) b[b.length - 1 - i] *= i / 300f; return done(b);
            case 171: b = body(2.8, 34, 130, 0.03, 50, 0.2, 0.05, 0.6, 0.5); add(b, fall(low(hiss(2.8, 208), 700), 0.001, 0.02, 0.35), 1.5); tick(b, 3000, 0.4, 0.01, 1, 209); push(b, 1.6, SOFT); return done(room(b, 1.4, 0.2, 3500, 37));
            case 172: return done(push(body(2.2, 28, 60, 0.7, 45, 0.25, 0.8, 0.4, 0), 1.3, SOFT));
            case 173: return done(acid808(3.6, 0.9, 0.8, 1.2));
            case 174: return done(acid808(2.4, 0.4, 0.5, 7));
            default: b = body(0.8, 110, 200, 0.02, 40, 0.1, 0.02, 0.2, 0.4); c = fall(band(hiss(0.8, 210), 1100, 0.4), 0.002, 0.3, 1); add(b, c, 0.5); return done(gate(push(tick(b, 2500, 0.5, 0.004, 0.8, 211), 1.7, SOFT), 0.33, 0.04));
        }
    }

    // ---- sounds that need more than a line ----

    private static float[] hat808(double len, double tau, double hold) {
        float[] b = squares(len, 1), a = b.clone();
        band(a, 7100, 1.6);
        band(b, 3440, 1.6);
        add(a, b, 0.12);
        return fall(high(high(a, 6800), 6400), 0.0005, hold * 0.25, tau);
    }

    /** Sampled cymbals in six bits, at the tight and bright end. */
    private static float[] hat909(double len, double tau, double hold) {
        float[] b = plate(len, 80, 3300, 15500, 0.6, 0.4, 25);
        add(b, high(hiss(len, 26), 7000), 0.55);
        high(bell(b, 9500, 0.8, 1.5), 5600);
        crush(scale(b, 0.7), 1, 28);
        return high(fall(b, 0.0002, hold, tau), 4500);
    }

    private static float[] jingle(double len, double hz, double tau, long seed) {
        float[] b = plate(len, 26, hz * 0.75, hz * 2, tau * 1.6, tau, seed), n = fall(high(hiss(len, seed + 1), hz), 0.002, 0, tau * 0.35);
        float[] second = plate(len, 26, hz * 0.8, hz * 2.1, tau, tau * 0.7, seed + 2);
        add(b, n, 0.5);
        return high(delayAdd(b, second, 0.021, 0.7), hz * 0.7);
    }

    private static float[] hexTom(double f, long seed) {
        float[] b = body(1.2, f * 0.8, f * 2.3, 0.022, f * 1.15, 0.13, 0.02, 0.2, 0.75);
        add(b, fall(low(hiss(1.2, seed), f * 9), 0.0003, 0, 0.035), 0.55);
        return push(tick(b, 3200, 0.5, 0.0015, 0.7, seed + 9), 1.3, SOFT);
    }

    private static float[] guiro() {
        float[] b = buf(0.4);
        double t = 0;
        for (int k = 0; t < 0.3; k++) {
            float[] n = fall(band(hiss(0.012, 220 + k), 3600 + 60 * k, 2.2), 0.0002, 0, 0.0018);
            delayAdd(b, n, t, (0.35 + 0.65 * Math.min(1, t / 0.12)) * (t > 0.26 ? 0.5 : 1));
            t += k < 5 ? 0.016 : 0.0098;
        }
        return high(b, 1500);
    }

    /** The kick heard through a huge room, filtered to its bottom octave and swelling between the beats. */
    private static void rumble(float[] b, float[] kick) {
        Arrays.fill(b, 0);
        java.util.Random r = new java.util.Random(9);
        for (int k = 0; k < 26; k++) {
            double d = 0.03 + k * 0.026 + r.nextDouble() * 0.012;
            delayAdd(b, kick, d, 0.42 * Math.exp(-d / 0.38));
        }
        add(b, fall(low(hiss(b.length / (double) SR, 230), 160), 0.06, 0.02, 0.3), 1.4);
        push(low(b, 170), 2.4, SOFT);
        filter(b, 0, 210, 0.9);
        fall(b, 0.045, 0.12, 0.3);
    }

    private static float[] wobble() {
        float[] b = sawBass(41, 0.008, 0, 120, 3400, 1, 4.667, 2.6, 2.4, 30, 0.95), sub = body(0.95, 43.654 * 2, 0, 1, 0, 1, 0.75, 0.08, 0);
        push(high(b, 90), 1.8, SOFT);
        add(b, sub, 0.7);
        return gate(b, 0.8, 0.1);
    }

    /** A rough voice: FM and saws through three moving vowels, distorted twice. */
    private static float[] growl() {
        float[] src = strike(87.31, 1, 7, 0.9, 5, 0.85), b = buf(0.85);
        saw(src, 87.31 * 1.006, 0.2, 0.6);
        pulse(src, 43.654, 0.3, 0.5);
        push(src, 1.8, SOFT);
        Svf a = new Svf(), c = new Svf(), d = new Svf();
        for (int i = 0; i < b.length; i++) {
            if ((i & 15) == 0) {
                double t = i / (double) SR, m = 0.5 - 0.5 * Math.cos(2 * Math.PI * t * 4.667);
                a.set(280 + 620 * m, 4);
                c.set(850 + 1500 * m, 6);
                d.set(2500 + 900 * m, 7);
            }
            b[i] = a.run(src[i], 1) * 1.2f + c.run(src[i], 1) * 1.1f + d.run(src[i], 1) * 0.8f + src[i] * 0.1f;
        }
        push(b, 3.4, HARD);
        add(b, body(0.85, 43.654, 0, 1, 0, 1, 0.7, 0.05, 0), 0.5);
        return gate(b, 0.68, 0.12);
    }

    private static float[] gabber(double len, double hold, double tau, double g) {
        float[] b = body(len, 52, 420, 0.007, 130, 0.045, hold, tau, 0);
        tick(b, 4000, 0.5, 0.002, 0.6, 231);
        push(b, g, HARD);
        bell(b, 190, 0.8, 1.5);
        bell(low(b, 8500), 2400, 0.7, 1.7);
        return push(b, 1.5, HARD);
    }

    /** Rave chord of sweeping, detuned saws: an old reed organ from hell. */
    private static float[] hoover() {
        float[] b = buf(0.75);
        double[] at = {0.5, 1, 1.0118, 0.9885, 1.4983, 1.5095}, ph = {0, 0.3, 0.7, 0.1, 0.5, 0.9};
        for (int i = 0; i < b.length; i++) {
            double t = i / (double) SR, f = 220 * Math.pow(2, 0.42 * Math.exp(-t / 0.024) * Math.sin(Math.min(1, t / 0.03) * Math.PI / 2) - 0.35 * Math.exp(-t / 0.012));
            double w = 0.5 + 0.35 * Math.sin(2 * Math.PI * 5.5 * t);
            float s = 0;
            for (int j = 0; j < 6; j++) {
                double d = f * at[j] / SR, p = ph[j];
                s += (float) (2 * p - 1 - blep(p, d));
                double q = p + w;
                if (q >= 1) q -= 1;
                if (j < 3) s -= (float) (2 * q - 1 - blep(q, d));
                ph[j] = p + d >= 1 ? p + d - 1 : p + d;
            }
            b[i] = s * 0.2f;
        }
        return gate(fall(push(high(low(b, 7800), 110), 1.6, SOFT), 0.002, 0.12, 0.22), 0.6, 0.12);
    }

    private static float[] screech() {
        float[] b = saw(saw(buf(0.8), 440, 0, 0.5), 443, 0.4, 0.5);
        Svf a = new Svf(), c = new Svf();
        for (int i = 0; i < b.length; i++) {
            if ((i & 15) == 0) {
                double t = i / (double) SR, m = Math.exp(-t / 0.16) + 0.25 * Math.sin(2 * Math.PI * 7 * t) * Math.min(1, t * 6);
                a.set(500 * Math.pow(9, Math.max(0, Math.min(1.1, m))), 9);
                c.copyFrom(a);
            }
            b[i] = (float) Math.tanh(a.run(b[i], 1) * 5);
            b[i] = c.run(b[i], 0) + b[i] * 0.3f;
        }
        return fall(push(b, 3, HARD), 0.004, 0.15, 0.17);
    }

    /** Worn tape and an old sampler: dull top, grit, a breath of noise under the sound. */
    private static float[] dust(float[] b, double lp, long seed) {
        sampler(b, 2, 90, lp);
        float follow = 0;
        float[] n = low(hiss(b.length / (double) SR, 240 + seed), 5000);
        for (int i = 0; i < b.length; i++) {
            follow += (Math.abs(b[i]) - follow) * 0.004f;
            b[i] = (float) Math.tanh(b[i] * 1.2) + n[i] * follow * 0.12f;
        }
        return b;
    }

    private static float[] crackle() {
        java.util.Random r = new java.util.Random(250);
        float[] b = scale(band(hiss(1.6, 251), 1800, 0.4), 0.05);
        for (int k = 0; k < 70; k++) {
            int at = r.nextInt(b.length - 400);
            float g = (float) Math.pow(r.nextFloat(), 4) * (r.nextBoolean() ? 1 : -1);
            double f = 1500 + 5000 * r.nextDouble();
            for (int i = 0; i < 160; i++) b[at + i] += (float) (g * Math.exp(-i / 14.0) * Math.cos(i * f * 6.2832 / SR));
        }
        return high(fall(b, 0.003, 1.2, 0.12), 300);
    }

    /** Electric piano chord with a slow wobble in its pitch. */
    private static float[] tine() {
        float[] b = buf(1.5);
        int[] notes = {45, 57, 60, 64, 67};
        for (int k = 0; k < notes.length; k++) {
            double f = hz(notes[k]), p = 0, m = 0;
            for (int i = 0; i < b.length; i++) {
                double t = i / (double) SR, w = f * (1 + 0.004 * Math.sin(2 * Math.PI * 1.3 * t + 1)) / SR;
                p += w;
                double x = Math.sin(6.283185 * p + 1.3 * Math.exp(-t / 0.18) * Math.sin(6.283185 * p) + 0.35 * Math.exp(-t / 0.03) * Math.sin(6.283185 * p * 14));
                b[i] += (float) (x * Math.exp(-t / 0.45) * Math.min(1, t / 0.003) * 0.25);
            }
        }
        return push(b, 1.2, SOFT);
    }

    /** One tiny kick caught in a loop that speeds up and rises. */
    private static float[] stutter() {
        float[] b = buf(0.55);
        double t = 0, gap = 0.062;
        for (int k = 0; k < 22 && t < 0.47; k++) {
            float[] s = body(0.05, 110 + 55 * k, 900, 0.002, 0, 1, 0.004, Math.max(0.003, gap * 0.22), 1);
            tick(s, 6500, 0.6, 0.001, 0.7, 260 + k);
            delayAdd(b, s, t, 0.95 - 0.02 * k);
            t += gap;
            gap = Math.max(0.0095, gap * 0.86);
        }
        return crush(push(b, 1.6, HARD), 2, 24);
    }

    /** Triangle wave in sixteen steps with a falling pitch. */
    private static void tri4(float[] b, double from, double to, double tau) {
        double ph = 0;
        for (int i = 0; i < b.length; i++) {
            ph += (to + (from - to) * Math.exp(-(i / 200 * 200) / (tau * SR))) / SR;
            double x = (ph + 0.25) % 1;
            b[i] = (float) (Math.floor((x < 0.5 ? x * 2 : 2 - x * 2) * 15.999) / 7.5 - 1);
        }
    }

    private static float[] organ() {
        float[] b = buf(0.6);
        double f = 110;
        for (int k = 0; k < 7; k++) {
            double[] h = {0.5, 1, 1.5, 2, 3, 4, 6}, g = {0.6, 1, 0.45, 0.6, 0.35, 0.3, 0.15};
            float[] s = buf(0.6);
            ring(s, f * h[k], g[k], 30, 0);
            add(b, fall(s, 0.001, 0.05, 0.12 / (1 + k * 0.12)), 0.5);
        }
        return push(tick(b, 2800, 0.7, 0.002, 0.5, 270), 1.5, SOFT);
    }

    private static float[] swell(float[] b, double up, double tau) {
        for (int i = 0; i < b.length; i++) {
            double t = i / (double) SR, x = Math.min(1, t / up);
            b[i] *= (float) (x * x * (3 - 2 * x) * (t > up ? Math.exp(-(t - up) / tau) : 1));
        }
        return b;
    }

    private static float[] drop() {
        float[] b = buf(0.9);
        double ph = 0;
        for (int i = 0; i < b.length; i++) {
            double t = i / (double) SR;
            ph += (520 + 1150 * (1 - Math.exp(-t / 0.035))) / SR;
            b[i] = (float) (Math.sin(6.283185 * ph) * Math.min(1, t / 0.002) * Math.exp(-t / 0.032));
        }
        float[] s = b.clone();
        return delayAdd(b, scale(s, 0.4), 0.093, 1);
    }

    // ---- the break ----

    static final int BREAK_BPM = 165;
    /** Two bars' worth of feel in one bar: levels per sixteenth for kick, snare and ride. */
    private static final int[][] BEAT = {
        {100, 0, 92, 0, 0, 0, 0, 0, 0, 0, 96, 74, 0, 0, 0, 0},
        {0, 0, 0, 0, 100, 0, 0, 34, 0, 40, 0, 0, 96, 0, 0, 46},
        {88, 0, 62, 0, 84, 0, 60, 0, 90, 0, 64, 0, 82, 0, 100, 0}};

    /** Eight eighth notes of a played drum loop. Each slice fades into the next, so in order at 165 BPM they are the whole loop. */
    private static float[][] slices() {
        int step = SR * 15 / BREAK_BPM, bar = step * 16, edge = 96;
        float[] b = new float[bar * 2];
        for (int d = 0; d < 3; d++) {
            for (int s = 0; s < 32; s++) {
                int v = BEAT[d][s % 16];
                if (v == 0) continue;
                boolean open = d == 2 && s % 16 == 14;
                long seed = 300 + d * 40 + s % 16;
                double g = Math.pow(v / 100.0, 1.4), late = (s % 2 == 1 ? 0.13 : 0) * step + (seed * 7919 % 13 - 6) * 5;
                float[] x;
                if (d == 0) {
                    x = body(0.35, 57 + s % 3, 100, 0.006, 26, 0.03, 0.012, 0.062, 0.3);
                    add(x, modes(0.35, 168, 0.22, 0.03, 290, 0.12, 0.015), 1);
                    tick(x, 2400, 0.7, 0.004, 0.55 * g, seed);
                } else if (d == 1) {
                    x = v > 60 ? skin(0.4, 208, 0.055, 0.9, 2300, 0.085, 0.55, 0.9, seed) : skin(0.25, 222, 0.035, 0.7, 2900, 0.04, 0.4, 0.35, seed);
                } else {
                    x = plate(open ? 0.5 : 0.3, 60, 3100, 14000, open ? 0.3 : 0.09, open ? 0.2 : 0.05, 299);
                    add(x, fall2(high(hiss(x.length / (double) SR, seed), 6500), 0.008, open ? 0.12 : 0.035, 0.6), 0.6);
                    high(x, 3600);
                    g *= 0.42;
                }
                int at = Math.max(0, s * step + edge / 2 + (int) late);
                for (int i = 0; i < x.length && at + i < b.length; i++) b[at + i] += (float) (x[i] * g);
            }
        }
        room(b, 1.0, 0.085, 6500, 40);
        bell(b, 320, 0.7, 0.8);
        push(b, 1.7, SOFT);
        sampler(b, 1, 700, 13500);
        filter(b, 2, 28, 0.707);
        int half = step * 2;
        float top = 1e-6f;
        for (int i = bar; i < b.length; i++) top = Math.max(top, Math.abs(b[i]));
        float[][] out = new float[8][half + edge];
        for (int k = 0; k < 8; k++) {
            for (int i = 0; i < half + edge; i++) {
                float w = i < edge ? (float) (0.5 - 0.5 * Math.cos(Math.PI * i / edge)) : i >= half ? (float) (0.5 + 0.5 * Math.cos(Math.PI * (i - half) / edge)) : 1;
                out[k][i] = b[bar + (k * half + i) % bar] * w * 0.95f / top;
            }
        }
        return out;
    }
}
