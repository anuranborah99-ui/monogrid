package app.monogrid;

import java.util.ArrayList;
import java.util.List;

/** Scales, chords and how they connect. Everything here is plain arithmetic on MIDI notes. */
final class Theory {
    static final int[][] SCALES = {
        {0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11}, {0, 2, 3, 5, 7, 8, 10}, {0, 1, 3, 5, 7, 8, 10}, {0, 2, 3, 5, 7, 9, 10}, {0, 2, 4, 5, 7, 9, 11},
        {0, 3, 5, 7, 10}, {0, 2, 3, 5, 7, 8, 11}, {0, 2, 4, 5, 7, 9, 10}, {0, 2, 4, 6, 7, 9, 11}, {0, 2, 4, 7, 9}, {0, 3, 5, 6, 7, 10},
        {0, 1, 3, 5, 6, 8, 10}, {0, 2, 3, 6, 7, 8, 11}, {0, 2, 4, 6, 8, 10}, {0, 2, 3, 5, 7, 9, 11}, {0, 1, 4, 5, 7, 8, 10}, {0, 2, 3, 7, 8},
        {0, 1, 5, 7, 10}, {0, 1, 4, 5, 7, 8, 11}, {0, 2, 3, 5, 6, 8, 9, 11}, {0, 2, 3, 4, 7, 9}};
    static final String[] SCALE_NAMES = {"All notes", "Minor", "Phrygian", "Dorian", "Major", "Minor pentatonic", "Harmonic minor", "Mixolydian",
        "Lydian", "Major pentatonic", "Blues", "Locrian", "Hungarian minor", "Whole tone", "Melodic minor", "Phrygian dominant", "Hirajoshi",
        "In sen", "Double harmonic", "Diminished", "Major blues"};
    static final String[] SCALE_MOODS = {"Free", "Dark", "Tense", "Soulful", "Happy", "Easy and moody", "Dramatic", "Sunny and loose",
        "Dreamy", "Easy and bright", "Gritty", "Uneasy", "Haunted", "Floating", "Mysterious", "Desert night", "Quiet and sad",
        "Still water", "Exotic", "Suspense", "Warm and playful"};
    /** The seven-note scale chords are taken from when the scale itself is too thin or too crowded. */
    private static final int[] PARENT = {1, 1, 2, 3, 4, 1, 6, 7, 8, 4, 1, 11, 12, 8, 14, 15, 1, 2, 18, 6, 7};

    static final int MAJOR = 0, MINOR = 1, SUS2 = 2, SUS4 = 3, POWER = 4, DIM = 5, AUG = 6, MAJ7 = 7, MIN7 = 8, DOM7 = 9, MAJ9 = 10, MIN9 = 11,
            ADD9 = 12, MIN_ADD9 = 13, SIX = 14, MIN6 = 15, MIN11 = 16, HALF_DIM = 17, DIM7 = 18, DOM9 = 19, SEVEN_SUS4 = 20, MIN_MAJ7 = 21,
            LYDIAN7 = 22, SIX_NINE = 23, DOM7_SHARP9 = 24, DOM13 = 25, DOM7_FLAT9 = 26, NINE_SUS4 = 27, FLAT5 = 28,
            SUS2_FLAT5 = 29;
    static final int[][] CHORDS = {
        {0, 4, 7}, {0, 3, 7}, {0, 2, 7}, {0, 5, 7}, {0, 7}, {0, 3, 6}, {0, 4, 8}, {0, 4, 7, 11}, {0, 3, 7, 10}, {0, 4, 7, 10}, {0, 4, 7, 11, 14},
        {0, 3, 7, 10, 14}, {0, 4, 7, 14}, {0, 3, 7, 14}, {0, 4, 7, 9}, {0, 3, 7, 9}, {0, 3, 7, 10, 14, 17}, {0, 3, 6, 10}, {0, 3, 6, 9},
        {0, 4, 7, 10, 14}, {0, 5, 7, 10}, {0, 3, 7, 11}, {0, 4, 7, 11, 18}, {0, 4, 7, 9, 14}, {0, 4, 7, 10, 15}, {0, 4, 7, 10, 14, 21},
        {0, 4, 7, 10, 13}, {0, 5, 7, 10, 14}, {0, 4, 6}, {0, 2, 6}};
    static final String[] CHORD_NAMES = {"Major", "Minor", "Open two", "Open four", "Power", "Diminished", "Augmented", "Major seventh",
        "Minor seventh", "Seventh", "Major ninth", "Minor ninth", "Major with ninth", "Minor with ninth", "Sixth", "Minor sixth", "Minor eleventh",
        "Half diminished", "Full diminished", "Ninth", "Open seventh", "Minor with major seventh", "Dreamy seventh", "Sixth and ninth",
        "Sharp ninth", "Thirteenth", "Flat ninth", "Open ninth", "Flat fifth", "Open flat fifth"};
    private static final String[] SUFFIX = {"", "m", "sus2", "sus4", "5", "dim", "aug", "maj7", "m7", "7", "maj9", "m9", "add9", "madd9", "6", "m6",
        "m11", "m7b5", "dim7", "9", "7sus4", "m(maj7)", "maj7#11", "6/9", "7#9", "13", "7b9", "9sus4", "b5", "sus2b5"};
    static final String[] KEYS = {"C", "C#", "D", "Eb", "E", "F", "F#", "G", "Ab", "A", "Bb", "B"};

    private Theory() {}

    static int mod(int a, int n) { return (a % n + n) % n; }

    /** Seven-note scale behind a scale: the scale itself where it already has seven notes. */
    static int parent(int scale) { return PARENT[scale]; }

    static boolean fits(int midi, int key, int scale) {
        int pc = mod(midi - key, 12);
        for (int s : SCALES[scale]) if (s == pc) return true;
        return false;
    }

    /** Whether a note belongs to a chord. */
    static boolean in(Project.Chord c, int midi) {
        int pc = mod(midi - c.root, 12);
        for (int i : CHORDS[c.type]) if (i % 12 == pc) return true;
        return false;
    }

    /** Does the scale sound minor? */
    static boolean dark(int scale) { return SCALES[PARENT[scale]][2] == 3; }

    /** Chord built on a scale step; degree 0 is the home note and may run past the octave either way. */
    static Project.Chord diatonic(int degree, int size, int key, int scale, int steps) {
        int[] s = SCALES[PARENT[scale]];
        int d = mod(degree, 7), root = s[d];
        int third = mod(s[(d + 2) % 7] - root, 12), fifth = mod(s[(d + 4) % 7] - root, 12);
        int seventh = mod(s[(d + 6) % 7] - root, 12), ninth = mod(s[(d + 1) % 7] - root, 12);
        int[] want = {0, third, fifth, seventh, ninth};
        int best = POWER;
        double top = -1e9;
        for (int t = 0; t < CHORDS.length; t++) {
            int[] c = CHORDS[t];
            if (c.length > size) continue;
            double score = 0;
            for (int i : c) {
                boolean hit = false;
                for (int k = 0; k < Math.min(size, 5); k++) if (want[k] == i % 12) { hit = true; score += k == 1 ? 3 : k == 0 ? 2 : 2; }
                if (!hit) score -= fits(root + i, 0, PARENT[scale]) ? 2.5 : 100;
            }
            if (score > top) { top = score; best = t; }
        }
        return new Project.Chord(mod(key + root, 12), best, steps);
    }

    static String name(Project.Chord c) { return KEYS[c.root] + SUFFIX[c.type]; }

    /** Nearest note of the scale; ties go down. */
    static int snap(int midi, int key, int scale) {
        for (int d = 0; d < 12; d++) {
            if (fits(midi - d, key, scale)) return midi - d;
            if (fits(midi + d, key, scale)) return midi + d;
        }
        return midi;
    }

    /** MIDI note of a scale step. Octave 4 holds middle C; degrees run past the octave both ways. */
    static int degreeNote(int degree, int key, int scale, int octave) {
        int[] s = SCALES[scale];
        return 12 * (octave + 1) + key + 12 * Math.floorDiv(degree, s.length) + s[mod(degree, s.length)];
    }

    /** What a chord interval does: 0 root, 1 third (or what stands in for it), 2 fifth, 3 seventh or sixth, 4 ninth, 5 eleventh and beyond. */
    static int function(int type, int interval) {
        int i = mod(interval, 12);
        int[] c = CHORDS[type];
        boolean third = false, seventh = false;
        for (int x : c) { third |= x == 3 || x == 4; seventh |= x == 10 || x == 11; }
        switch (i) {
            case 0: return 0;
            case 1: return 4;
            case 2: return third ? 4 : type == NINE_SUS4 ? 4 : 1;
            case 3: return type == DOM7_SHARP9 ? 4 : 1;
            case 4: return 1;
            case 5: return third ? 5 : 1;
            case 6: return type == LYDIAN7 ? 5 : 2;
            case 7: case 8: return 2;
            case 9: return seventh ? 5 : 3;
            default: return 3;
        }
    }

    /** Interval above the root that does the wanted job in a chord, or the closest stand-in that is in the chord. */
    static int tone(int type, int function) {
        int[] c = CHORDS[type];
        for (int i : c) if (function(type, i) == function) return i % 12;
        int[] instead = {0, 2, 0, 0, 1, 2}; // ninths fall on the third, sevenths on the root, elevenths on the fifth
        int f = instead[function];
        for (int i : c) if (function(type, i) == f) return i % 12;
        return 0;
    }

    /** Voices a chord close to the one before, so single voices move little. Without one it sits around the centre. */
    static int[] voice(Project.Chord c, int[] previous, int centre, int voices) {
        voices = Math.max(1, Math.min(8, voices));
        int[] type = CHORDS[c.type];
        // Order of importance: colour first. Big chords leave the root to the bass, smaller ones leave out the fifth.
        int[] order = type.length > 4 ? new int[]{1, 3, 4, 2, 0, 5} : type.length > 3 ? new int[]{1, 3, 4, 0, 5, 2} : new int[]{0, 1, 2, 3, 4, 5};
        if (voices == 1) order = new int[]{0, 1, 2, 3, 4, 5};
        if (voices == 2 && type.length <= 3) order = new int[]{0, 1, 2, 3, 4, 5};
        List<Integer> pcs = new ArrayList<>();
        for (int f : order) {
            for (int i : type) if (function(c.type, i) == f && pcs.size() < voices && !pcs.contains(mod(c.root + i, 12))) pcs.add(mod(c.root + i, 12));
        }
        // More voices than notes: double the root, then the fifth, then the rest.
        int[] doubles = {0, tone(c.type, 2), tone(c.type, 1), 0, tone(c.type, 2)};
        for (int k = 0; pcs.size() < voices; k++) pcs.add(mod(c.root + doubles[k % doubles.length], 12));
        int[] best = null;
        double least = 1e9;
        int[] notes = new int[voices];
        // Walk up from every possible lowest note, always taking the next unused note, optionally opening the voicing.
        for (int low = centre - 14; low <= centre + 6; low++) {
            for (int open = 0; open < 3; open++) {
                boolean[] used = new boolean[voices];
                int at = low;
                boolean good = false;
                for (int v = 0; v < voices; v++) {
                    int pick = -1, dist = 99;
                    for (int k = 0; k < voices; k++) {
                        int d = mod(pcs.get(k) - at, 12);
                        if (!used[k] && d < dist) { dist = d; pick = k; }
                    }
                    if (v == 0 && dist != 0) break;
                    good = true;
                    used[pick] = true;
                    notes[v] = at + dist;
                    at = notes[v] + 1;
                }
                if (!good) continue;
                int[] n = notes.clone();
                if (open > 0 && voices > 2) { n[voices - open < 1 ? 1 : voices - 1 - open] -= 12; java.util.Arrays.sort(n); }
                else if (open > 0) continue;
                double cost = 0, mean = 0;
                for (int x : n) mean += x;
                mean /= voices;
                cost += Math.abs(mean - centre) * (previous == null ? 1 : 0.45);
                for (int v = 1; v < voices; v++) {
                    int gap = n[v] - n[v - 1];
                    if (gap == 0) cost += 30;
                    if (gap == 2) cost += v > 1 && n[v - 1] - n[v - 2] <= 2 ? 4 : 0.8;
                    if (gap == 1) cost += v == voices - 1 ? 7 : 5;
                    if (gap <= 3 && n[v - 1] < 52) cost += 3;
                    if (gap > 9) cost += gap - 9 + (v > 1 ? 2 : 0);
                }
                if (n[0] < 45) cost += (45 - n[0]) * 2;
                if (open > 0) cost += 0.8;
                if (previous != null && previous.length > 0) {
                    double move = 0;
                    for (int v = 0; v < voices; v++) {
                        int p = previous[Math.min(previous.length - 1, v * previous.length / voices)], d = Math.abs(n[v] - p);
                        move += d + (d > 4 ? (d - 4) : 0);
                    }
                    cost += move / voices * 2 + Math.abs(n[voices - 1] - previous[previous.length - 1]) * 0.5;
                }
                if (cost < least) { least = cost; best = n; }
            }
        }
        return best;
    }

    /** Chord sounding at a step of a looping list, or null when there is none. */
    static Project.Chord at(Project.Chord[] c, int step) {
        int total = total(c);
        if (total == 0) return null;
        step = mod(step, total);
        for (Project.Chord x : c) { if (step < x.steps) return x; step -= x.steps; }
        return null;
    }

    static int total(Project.Chord[] c) {
        int n = 0;
        if (c != null) for (Project.Chord x : c) n += x.steps;
        return n;
    }

    private static boolean same(Project.Chord a, Project.Chord b) { return a.root == b.root && a.type == b.type; }

    /**
     * Moves the notes of a clip from one set of chords to another. Chord notes keep their job (a third stays a third), the rest go
     * to the nearest note of the scale. Rhythm stays. Whole stretches move by one distance, so the line keeps its shape.
     */
    static void refit(Project.Clip clip, Project.Chord[] was, Project.Chord[] now, int key, int scale) {
        if (!clip.follow || clip.notes.length == 0 || total(now) == 0) return;
        boolean pads = true;
        for (Project.Note n : clip.notes) pads &= n.key < 8;
        if (pads) return; // drum pads
        if (total(was) == 0) was = new Project.Chord[]{diatonic(0, 3, key, scale, 16)};
        float speed = Project.SPEEDS[clip.speed];
        // A clip shorter than the new chords is repeated first, so every chord is heard.
        int need = Math.min(Project.MAX_STEPS, Math.round(total(now) * speed));
        boolean moves = false;
        for (Project.Chord c : now) moves |= !same(c, now[0]);
        if (moves && clip.steps < need && need % clip.steps == 0) clip.resize(need);
        Project.Note[] old = clip.notes, made = new Project.Note[old.length];
        double sum = 0;
        for (Project.Note n : old) sum += n.key;
        double mean = sum / old.length;
        // The register the line should stay in, however often the chords change.
        double home = mean < 51 ? 40 : Math.max(58, Math.min(76, mean));
        int low = mean < 51 ? 28 : 36, high = mean < 51 ? 52 : 100;
        Project.Chord wasLast = null, nowLast = null;
        int shift = 0;
        for (int i = 0; i < old.length; i++) {
            Project.Note n = made[i] = old[i].copy();
            int step = (int) (n.at / (double) Project.TICKS / speed + 0.25);
            Project.Chord a = at(was, step), b = at(now, step);
            if (same(a, b)) continue;
            if (wasLast == null || !same(a, wasLast) || !same(b, nowLast)) {
                int d = mod(b.root - a.root, 12), up = d, down = d - 12;
                shift = Math.abs(up) + 0.6 * Math.abs(mean + up - home) <= Math.abs(down) + 0.6 * Math.abs(mean + down - home) ? up : down;
                wasLast = a;
                nowLast = b;
            }
            int rel = mod(n.key - a.root, 12);
            boolean chordNote = in(a, n.key);
            int target;
            if (chordNote) {
                int want = tone(b.type, function(a.type, rel));
                int pc = mod(b.root + want, 12), around = n.key + shift;
                target = around + mod(pc - around + 6, 12) - 6;
            } else {
                target = snap(n.key + shift, key, in(b, n.key + shift) ? 0 : scale);
            }
            while (target < low && target + 12 <= high) target += 12;
            while (target > high) target -= 12;
            n.key = Math.max(0, Math.min(127, target));
        }
        java.util.Arrays.sort(made);
        // Two notes may land on the same key: keep one.
        List<Project.Note> kept = new ArrayList<>();
        for (Project.Note n : made) {
            boolean twice = false;
            for (int k = kept.size() - 1; k >= 0 && kept.get(k).at == n.at; k--) twice |= kept.get(k).key == n.key;
            if (!twice) kept.add(n);
        }
        clip.set(kept);
    }
}
