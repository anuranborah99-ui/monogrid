package app.monogrid;

import java.util.Random;

/** Writes beats and tunes. Each style is a map of how likely every sound is on every step. */
final class Generator {
    static final String[] SCALE_NAMES = {"FREE", "MINOR", "MAJOR", "DORIAN", "PHRYG", "PENTA"};
    static final int[][] SCALES = {
        {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11}, {0, 2, 3, 5, 7, 8, 10}, {0, 2, 4, 5, 7, 9, 11},
        {0, 2, 3, 5, 7, 9, 10}, {0, 1, 3, 5, 7, 8, 10}, {0, 3, 5, 7, 10}};

    /** Which tracks play notes, per kit. */
    private static final int[][] TONAL = {{6, 7}, {4, 5, 6}, {6}, {6, 7}, {1, 7}};
    /** Track that plays fills, per kit. */
    static final int[] FILL = {2, 1, 1, 1, 2};

    /** Chance of a hit per step in tenths, '.' for never and '9' for always. Two bars a style may pick from. */
    private static final String[][][] STYLE = {
        {{"9...9...9...9...", "9...9...9...9.2."}, {"..8...8...8...8.", ".36..36..36..36."},
         {"....9.......9...", "....9.....2.9..2"}, {"8.6.8.6.8.6.8.64", "5555555555555555"},
         {"..9...9...9...9.", "..9...9...9..29."}, {"................", "8.8.8.8.8.8.8.8."},
         {"4..6..5....5..3.", "..4..6..4..5..4."}, {"......3..3....3.", "....2....4..3..."}},
        {{"9.....5...3.....", "9..4..2...6..3.."}, {"........9.......", "........9......3"},
         {"8.8.8.8.8.8.8.8.", "9.669.6.9.669.4."}, {"......3.......7.", "..............5."},
         {"9.....6.....3...", "9..5.....5......"}, {"9.......4..5....", "9...3...7...3..."},
         {"......6.....4...", "...4......6..4.."}, {"..............3.", "2..............."}},
        {{"9..57...9..57...", "9.4.5..49.4.5.46"}, {"....9.......9..4", "....9..3....9.4."},
         {"9.879.879.879.87", "8888888888888888"}, {"......3.......6.", "..............4."},
         {"..6..3....6.....", "....3.....5...4."}, {"......6..5......", "5..4..5..4..4..."},
         {"9.78.6.87.78.6.7", "8.6.8.788.6.8.67"}, {"3...............", "6..............."}},
        {{"9...9...9...9...", "9.....4.9.4....."}, {"....9.......9...", "....9.......9..."},
         {"............5...", "....3.......6..."}, {"8.648.648.648.64", "8.8.8.8.8.8.8.8."},
         {"..............6.", "..6...6...6...6."}, {"............2.44", "..............55"},
         {"9.889.889.889.88", "9.9.9.9.9.9.9.99"}, {"7.....5.....4...", "7..5..6...4.4..."}},
        {{"9......5..5.....", "9..4...5..6...3."}, {"9......5..6.....", "9..4......6...4."},
         {"..............2.", "........4......3"}, {"........9.......", "........9......."},
         {"9.8.9.8.9.8.9.8.", "9.879.8.9.879.88"}, {"......3.......5.", "..............4."},
         {"...3......3..2..", "..3..3....3..3.."}, {"6.....5.....4...", "5..4..5...4.4..."}}};

    private Generator() {}

    static boolean tonal(int kit, int t) {
        for (int k : TONAL[kit]) if (k == t) return true;
        return false;
    }

    /** Nearest note offset that is in the scale. */
    static int snap(int note, int scale) {
        for (int d = 0; d < 12; d++) {
            if (fits(note - d, scale)) return Math.max(-24, note - d);
            if (fits(note + d, scale)) return Math.min(24, note + d);
        }
        return note;
    }

    static boolean fits(int note, int scale) {
        int n = (note % 12 + 12) % 12;
        for (int s : SCALES[scale]) if (s == n) return true;
        return false;
    }

    /** Fills a pattern with a fresh beat in the kit's style. Keeps the pattern length. */
    static void beat(Project p, int pattern, Random r) {
        Project.Pattern pt = p.patterns[pattern];
        int length = pt.length;
        pt.clear();
        for (int t = 0; t < Project.TRACKS; t++) {
            String map = STYLE[p.kit][t][r.nextInt(3) == 0 ? 1 : 0];
            boolean hats = t == Kits.CLOSED_HAT[p.kit];
            for (int s = 0; s < 16; s++) {
                char c = map.charAt(s);
                if (c == '.' || c != '9' && r.nextInt(10) >= c - '0') continue;
                pt.vel[t][s] = (byte) ((s % 4 == 0 ? 85 : s % 2 == 0 ? 72 : 52) + r.nextInt(14));
                if (hats && p.kit == Kits.TRAP && s % 2 == 0 && r.nextInt(5) == 0) pt.roll[t][s] = (byte) (2 + r.nextInt(3));
            }
            // Later bars answer the first one instead of repeating it exactly.
            for (int bar = 16; bar < length; bar += 16) {
                for (int s = 0; s < 16; s++) pt.copyStep(t, s, bar + s);
                for (int k = 0; k < 2; k++) {
                    int s = r.nextInt(16);
                    char c = map.charAt(s);
                    if (c == '.' || c == '9') continue;
                    if (pt.vel[t][bar + s] > 0) pt.clearStep(t, bar + s);
                    else pt.vel[t][bar + s] = (byte) (50 + r.nextInt(30));
                }
            }
        }
        if (length > 16 || r.nextBoolean()) fill(p, pt, r);
        for (int t = 0; t < Project.TRACKS; t++) if (p.tonal(t)) tune(p, pt, t, r);
        for (int t = 0; t < Project.TRACKS; t++) stretch(p, pt, t, r);
    }

    /** A short build-up on the last beat. */
    static void fill(Project p, Project.Pattern pt, Random r) {
        int t = FILL[p.kit], end = pt.length;
        for (int s = end - 4; s < end; s++) {
            if (r.nextInt(3) == 0 && s != end - 1) continue;
            pt.clearStep(t, s);
            pt.vel[t][s] = (byte) (48 + (s - end + 4) * 13 + r.nextInt(8));
            if (s == end - 1 && r.nextBoolean()) pt.roll[t][s] = 2;
        }
    }

    /** New notes for every melodic track, keeping the rhythm. Tracks with no hits get a rhythm first. */
    static void tunes(Project p, int pattern, Random r) {
        Project.Pattern pt = p.patterns[pattern];
        for (int t = 0; t < Project.TRACKS; t++) {
            if (!p.tonal(t)) continue;
            boolean any = false;
            for (int s = 0; s < pt.length; s++) any |= pt.vel[t][s] > 0;
            for (int s = 0; !any && s < pt.length; s++) {
                char c = STYLE[p.kit][t][0].charAt(s % 16);
                if (c != '.' && r.nextInt(10) <= c - '0') pt.vel[t][s] = (byte) (60 + r.nextInt(30));
            }
            tune(p, pt, t, r);
            stretch(p, pt, t, r);
        }
    }

    /**
     * A one-bar phrase of small steps through the scale that keeps coming home to the root. Bars 1 and 3
     * match, bar 2 moves somewhere else and bar 4 leads back.
     */
    private static void tune(Project p, Project.Pattern pt, int t, Random r) {
        int[] scale = SCALES[p.scale == 0 ? 1 : p.scale];
        boolean bass = t != 7;
        int[] phrase = new int[16];
        int degree = 0;
        for (int s = 0; s < 16; s++) {
            if (s % 8 == 0 || bass && r.nextInt(3) > 0) degree = 0;
            else degree += r.nextInt(5) - 2;
            degree = Math.max(bass ? -2 : -1, Math.min(bass ? 4 : scale.length, degree));
            phrase[s] = degree;
        }
        int[] moves = {-2, 2, 3, -1, 4};
        int away = moves[r.nextInt(moves.length)], back = moves[r.nextInt(moves.length)];
        for (int s = 0; s < pt.length; s++) {
            int bar = s / 16, d = phrase[s % 16] + (bar == 1 ? away : bar == 3 ? back : 0);
            pt.note[t][s] = (byte) Math.max(-12, Math.min(12, pitch(scale, d)));
        }
    }

    /** Steps a new note lasts on an instrument. */
    static int length(int engine) {
        switch (engine) {
            case Tones.POLY: case Tones.ORGAN: case Tones.VOICE: return 4;
            case Tones.DRONE: return 8;
            default: return 1;
        }
    }

    /** Sustained instruments hold each note until the next. Acid gets an occasional slide. */
    static void stretch(Project p, Project.Pattern pt, int t, Random r) {
        int e = p.engine[t];
        for (int s = 0; s < pt.length; s++) {
            if (pt.vel[t][s] == 0) continue;
            int gap = 1;
            while (gap < 16 && pt.vel[t][(s + gap) % pt.length] == 0) gap++;
            if (length(e) > 1) pt.len[t][s] = (byte) gap;
            else if (e == Tones.ACID || e == Tones.MONO) pt.len[t][s] = (byte) (gap < 3 && r.nextInt(3) == 0 ? gap + 1 : 1);
            else pt.len[t][s] = 1;
        }
    }

    /** Scale degree to semitones; degrees run past the octave in both directions. */
    static int pitch(int[] scale, int degree) {
        int octave = (int) Math.floor(degree / (double) scale.length);
        return octave * 12 + scale[degree - octave * scale.length];
    }

    /**
     * One pass of an evolving beat: the original with a few fresh changes, so it moves without wandering off.
     * Every fourth pass ends in a fill and every eighth is the original again.
     */
    static void evolve(Project p, Project.Pattern original, Project.Pattern into, int pass, Random r) {
        Project.Pattern next = new Project.Pattern();
        next.copyFrom(original);
        if (pass % 8 != 0) {
            for (int k = 0; k < 2; k++) {
                int t = 1 + r.nextInt(Project.TRACKS - 1);
                boolean used = false;
                for (int s = 0; s < next.length; s++) used |= next.vel[t][s] > 0;
                if (!used) continue;
                next.vary(t, r);
                if (p.tonal(t)) {
                    for (int s = 0; s < next.length; s++) next.note[t][s] = (byte) snap(next.note[t][s], p.scale);
                }
            }
            if (pass % 4 == 3) fill(p, next, r);
        }
        into.copyFrom(next);
    }
}
