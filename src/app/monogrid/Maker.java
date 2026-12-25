package app.monogrid;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

/**
 * Writes clips. Every style brings its own hand-written grooves, bass figures, chord rhythms and melody rhythms as short text
 * grids; the code picks, joins, thins out, thickens and bends them so they follow the scene's chords.
 */
final class Maker {
    /** All 0..1. */
    static final class Feel {
        float energy = .5f, density = .5f, adventure = .3f;
        Feel() {}
        Feel(float energy, float density, float adventure) { this.energy = energy; this.density = density; this.adventure = adventure; }
    }

    static final int TECHNO = 0, DUBSTEP = 1, INDUSTRIAL = 2, SYNTHWAVE = 3, TRAP = 4, ACID = 5, HOUSE = 6, DEEP = 7, TRANCE = 8, DNB = 9, JUNGLE = 10,
            BRAINDANCE = 11, AMBIENT = 12, HARDCORE = 13, GARAGE = 14, ELECTRO = 15, LOFI = 16, CHIP = 17, CINEMATIC = 18, PHONK = 19, AMAPIANO = 20,
            PSYTRANCE = 21, STYLES = 22;
    static final int T = Project.TICKS;

    private Maker() {}

    // ---- drum grooves ----

    /**
     * Per style several beats, per beat its rows. A row: which sound (K kick, S snare, C clap, H hat, O open hat, P Q R percussion,
     * L second kick, U tonal pad), the energy from which it joins (a digit, tenths), then >n late or <n early in ticks, then the grid:
     * X accent, x normal, m medium, o soft, g ghost, ? sometimes, a every second pass, digits rolls.
     */
    private static final String[][][] BEATS = {
        { // Techno
            {"K X...X...X...X...", "C3 ....x.......x...", "O2 ..x...x...x...x.", "H1 x.o.x.o.x.o.x.oo", "P6 x.o.x.o.x.o.x.o.", "Q5 ...o..o....o..?.", "U7 ..m..m.........."},
            {"K X...X...X...X...X...X...X...X.?m", "C4 ....x.......x..g", "H1 o.moo.moo.moo.mo", "O3 ..x...x...x...x.", "P5 m..o..m.o..m..o.", "Q6 ...o...oo..o...o"},
            {"K X..m..X...x..X..X..m..X...X..m..", "S2 ....X..g....X...", "H1 xoxoxoxoxoxoxoxo", "O5 ......x.......x.", "P5 ..m..m...m..m...", "U7 ......m.....m..."},
            {"K X...X...X...X...", "H1 ..m...m...m...mo", "P3 ...m..m..m...m...m..m..m..m..m..", "Q5 .o..o..o..o..o.o", "C5 ....x.......x...", "O6 ..x...x...x...x."}},
        { // Dubstep
            {"K X.....x...x.....X..x......x.....", "S ........X...............X......g", "H1 x.o.x.o.x.o.x.3.x.o.x.oox.o.2.oo", "O4 ..............x.", "P5 ......o.....?...........o..o...."},
            {"K X..x......x.....X.....x...x..m..", "S ........X.......", "H1 x..o..x.x..o..x.x..o..x.x..o.3..", "C6 ........x.......", "O5 ......x.........", "P6 ..o..o....o..o.."},
            {"K X.........m..x..X...x.....x.....", "S ........X......g........X..g....", "H1 o.x.o.x.o.x.o.x2o.x.o.x.o.4.o.x.", "O4 ..........x.....", "P5 ...m......o...m."}},
        { // Industrial
            {"K X..xX...X..xX...", "S ....X.......X..g", "H2 x.oxx.oxx.oxx.ox", "O5 ..............x.", "P4 ..x.......x.....", "Q6 ......x..x......"},
            {"K X.x.X..xX.x.X.xm", "S ....X..g....X.2.", "H2 xoxoxoxoxoxoxoxo", "P4 ......x.......x.", "Q5 ..m..m....m..m..", "O6 x.......x......."},
            {"K X...X...X...X...", "S2 ....X.......X...", "H1 x.xox.xox.xox.xo", "P4 ...x..x....x..x.", "Q6 m.....m...m....."}},
        { // Synthwave
            {"K X...X...X...X...", "S1 ....X.......X...", "H1 x.o.x.o.x.o.x.oo", "O4 ..............x.", "P5 ............................x.mm"},
            {"K X.....x.X.......X.....x.X.x.....", "S ....X.......X...", "H1 xoxoxoxoxoxoxoxo", "C5 ....x.......x...", "P5 ..........................m.x.x."},
            {"K X...X...X...X.x.", "S1 ....X.......X...", "H2 x.oox.oox.oox.oo", "O4 ..x...x...x...x.", "C6 ....x.......x..."}},
        { // Trap
            {"K X......x..x.....X..x......x..x..", "C ........X.......", "H x.x.x.x.x.3.x.x.x.x.x.4.x.xx3.2.", "O4 ......x.........", "P5 ...o......o.......o..o.......o..", "S6 ........x......."},
            {"K X.....x...x..x..X......x..x.....", "C ........X......................g", "S3 ........x...............x.......", "H x.xxx.x.x.x.3.x.x.x.2.x.xxx.6.4.", "O5 ..............x.", "P6 ..o..o..o..o..o."},
            {"K X.........x..x..X..x..x...x.....", "C ........X.......", "H xxxxxxxxxxxx3.3.x.x.x.x.4.x.xxxx", "O4 ..........x.....", "P5 ......m.......m."}},
        { // Acid
            {"K X...X...X...X...", "C4 ....x.......x...", "O2 ..x...x...x...x.", "H1 x.xox.xox.xox.xo"},
            {"K X...X...X...X...X...X...X...X.x.", "S4 ....x..g....x..g", "H1 xxoxxxoxxxoxxxox", "O3 ..x...x...x...x.", "P5 ..o..o....o..o.."},
            {"K X...X...X...X...", "S3 ....x.......x...", "C6 ....x.......x..o", "H1 ooxoooxoooxoooxo", "O5 ..x...x...x...x.", "P6 x..x..x...x..x.."}},
        { // House
            {"K X...X...X...X...", "C2 ....X.......X...", "O1 ..x...x...x...x.", "H3 x..ox..ox..ox.oo", "P5 ooxoooxoooxoooxo", "Q5 ..m..m....m..o.."},
            {"K X...X...X...X...X...X...X...X..m", "C2 ....X.......X...", "S5 .......g.g.....g", "H1 x.mox.mox.mox.mo", "O4 ..x...x...x...x.", "P5 ...m..o...m..m.."},
            {"K X...X...X...X...", "C3 ....X.......X..?", "O1 ..x...x...x..x..", "H3 xooxoxxoxooxoxxo", "P6 x.o.x.o.x.o.x.o.", "Q5 ......m...m....."}},
        { // Deep house
            {"K X...x...X...x...", "C3 ....x.......x...", "O2 ..m...m...m...m.", "H1 o.moo.moo.moo.mo", "P4 ...m..o....m..o.", "Q5 ..o....o..o....."},
            {"K X...x...X...x..o", "S3 ....m..g.g..m...", "O3 ..m...m...m...m.", "H1 omooomooomooomoo", "P4 ..m..m....m..m..", "R5 .......o......o."},
            {"K X...x...X...x...", "C4 ....m.......m..g", "H1 ..mo..mo..mo..mo", "O5 ......m.......m.", "P3 m..o..m...o.m...", "Q5 ....o..o..o....o"}},
        { // Trance
            {"K X...X...X...X...", "C2 ....x.......x...", "O1 ..X...X...X...X.", "H3 x.oox.oox.oox.oo", "P6 x.o.x.o.x.o.x.o."},
            {"K X...X...X...X...", "C2 ....X.......X...", "S6 ....x..g....x.gg", "O1 ..X...X...X...X.", "H2 ooxoooxoooxoooxo", "P6 ..x...x...x...x."}},
        { // Drum and bass
            {"K X.........x.....", "S ....X.......X...", "H1 x.o.x.o.x.o.x.o.", "O4 ..............?.", "P5 ..o..o.o..o..o.o", "Q6 x.......x......."},
            {"K X..x......x.....X.....x...x.....", "S ....X..g.g..X..g", "H1 x.x.x.x.x.x.x.xo", "O5 ..........x.....", "P6 oomooomooomooomo"},
            {"K X.........x..x..X.x.......x.....", "S ....X..g....X..g....X..g.g..X.g.", "H1 xoxoxoxoxoxoxoxo", "P5 ...o..m....o..m.", "O6 x..............."},
            {"K X.....x...x.....X..x..x...x.....", "S ........X..g.g..........X......g", "H1 xoxoxoxoxoxoxoxo", "P4 ....m.......m...", "O5 ......x........."}},
        { // Jungle
            {"K X.x.......xx....X.x.......xx....X.x.......x.......xx......x.....", "S ....X..g.g..X..g....X..g.g..X..g....X..g.g....X..g..X..g.g....X.",
             "H1 x.x.x.x.x.x.x.x.", "O4 ..........................................................x.....", "P6 x.......x......."},
            {"K X.....x...x..x..X.x...x...x.....", "S .g.gX..g.g.gX..g.g.gX..g.gg.X.gg", "H1 xoxoxoxoxoxoxoxo", "O5 ..............x.", "P5 ..m..m....m..m.."},
            {"K X.x...x...x.....X.x....x..x..x..", "S ....X..g.g..X.......X..g.x..X.2.", "H1 x.xox.xox.xox.x2", "O5 .......................x........", "P6 ooxoooxoooxoooxo"}},
        { // Braindance
            {"K X.x.......xx....X.x.......xx....X.x.......x.......xx......x.....", "S ....X..g.g..X..g....X..g.g..X..g....X..g.g....X..g..X..g.g....X.",
             "H1 xoxxoxxoxoxxox3o", "O4 ......................x...................................x.....", "P5 ...m..o....m..o..o..m..o..m..2.."},
            {"K X..x..x...x..x..X.x....x..x..x..", "S ....X..g...gX.......X.g....x.X.2", "H1 xoxxoxxoxoxxox3oxxoxoxxoxx4oxoxx", "O5 ..............x.", "P4 .m..o..m.o..m...", "Q5 ......2.......o."},
            {"K X...x..xX.x...x.X..x..x.X...x.xx", "S ....X.......X..g....X..g.2..X.g3", "H1 x.o2x.o.x.o4x.oox.o.x2o.x.o.3.oo", "C6 ....x.......x...", "P5 ..o..m....o..m..", "O5 ..x.......x....."}},
        { // Ambient
            {"K1 x.........o.....................", "P ....o.....o...........o....o....", "H2 ..o...o...o...o.", "Q4 ..............o........o........"},
            {"K1 x..o............x..o......o.....", "H1 ....o...?...o...", "P2 ......o.......?.....o.....o.....", "S5 ........o......."},
            {"K2 x...............o.......x.......", "P o..o..o...o..o..", "Q3 ........o...........o......?....", "H4 o.g.o.g.o.g.o.gg"}},
        { // Hardcore
            {"K X...X...X...X...X...X...X...X.xX", "O1 ..x...x...x...x.", "C3 ....X.......X...", "H3 x.xxx.xxx.xxx.xx", "S6 ..x..x..x...x.xx"},
            {"K X...X...X...X...X...X...X.X.xxxx", "S2 ....X..g.g..X..g", "O2 ..X...X...X...X.", "H4 xoxoxoxoxoxoxoxo", "P5 x..x..x..x..x.x."},
            {"K X..X..X.X..X..X.X...X...X...X...", "C2 ....X.......X...", "O3 ..x...x...x...x.", "H1 x.x.x.x.x.x.x.x.", "S5 ..............2."}},
        { // Garage
            {"K X.........x.....X......x..x.....", "S <1 ....X.......X...", "H1 >1 ..xo.xx.o.xo.xxo", "O4 ......m.......m.", "P3 >2 ...m..o.m....o.m", "R5 .......g.g.....g"},
            {"K X......x..x.....X..x......x..o..", "S ....X.......X..g", "H1 >1 x.xox.xxx.xox.x2", "P4 >1 ..o..m...o.m..m.", "C5 ....x.......x...", "O5 ..............m."},
            {"K X...X...X...X...", "S2 ....X.......X..g", "H1 >1 o.mxo.mxo.mxo.mx", "O3 ..x...x...x...x.", "P4 >2 ...m..m....m..mo"}},
        { // Electro
            {"K X.....x...x.....X.....x...x..x..", "S ....X.......X...", "H1 xoxoxoxoxoxoxoxo", "P4 x..x..x.x..x..x.", "C5 ....x.......x...", "O4 ..............x."},
            {"K X..X..X...X.....X..X..X...x.x...", "S ....X.......X..g", "H1 x.xxx.xxx.xxx.x2", "P5 ..m..m....m.m...", "O5 ......x.........", "Q6 ...o...o...o...o"},
            {"K X......x..X...x.X......x.xX.....", "S ....X.......X...", "H1 xxoxxxoxxxoxxxox", "C4 ....x..o....x..o", "P5 m.m..m.m.m..m.m."}},
        { // Lo-fi
            {"K X......ox.x.....X......x..x..o..", "S >3 ....X.......X...", "H1 >1 x.m.x.m.x.m.x.mo", "P4 >2 ...........o...o", "O6 ..............m."},
            {"K X..o...x..x.....X.......x.xo....", "S >4 ....X..g.g..X...", "H1 >2 m.x.m.xom.x.m.x.", "P5 ......o.......o.", "O5 ..........................m....."},
            {"K X.......x.x.....X..x....x......o", "S >3 ....x.......x..g", "H2 >2 x.o.x.o.x.oox.o.", "P3 >3 ..o...o...o...o."}},
        { // Chiptune
            {"K X...X...X...X...", "S ....X.......X...", "H1 ..x...x...x...x.", "P5 ............................mmxx"},
            {"K X..X..X...X.....X..X..X.X.X.....", "S ....X.......X..x", "H1 x.x.x.x.x.x.x.x.", "O5 ..............x."},
            {"K X.x...x.X.x...x.", "S ....X.......X...............X.xx", "H1 xoxoxoxoxoxoxoxo", "P5 ..m..m....m..m.."}},
        { // Cinematic
            {"K X..x..x.X..x..x.X..x..x.X.x.x.xx", "S3 ........X.......", "P3 o.ooo.ooo.ooo.oo", "Q5 x..o..x.o..x..o.", "H5 ..o...o...o...o.", "C6 ........x......."},
            {"K X...............X.........x.x...", "S4 ........X.......", "P2 x..o..x.....o...x..o..x...x.o.o.", "Q5 ooxooxooxooxoxox", "O6 X..............................."},
            {"K X.....X.....X...X.....X...X.X...", "S3 ............X...", "P2 xooxooxooxooxoxo", "Q4 ......m.....m...", "H6 xoxoxoxoxoxoxoxo"}},
        { // Phonk
            {"K X.....x...x.....X..x..x...x..x..", "C ....X.......X...", "H1 x.x.x.x.x.x.x.x.x.x.x.x.x.3.x.4.", "O4 ..............x.", "S5 ....x.......x..g"},
            {"K X...X...X...X...X...X...X...X.x.", "C1 ....X.......X...", "O2 ..x...x...x...x.", "H3 xoxoxoxoxoxoxo3o", "S6 ....x.......x..."},
            {"K X..x..x...x.X...X..x..x...x...x.", "C ....X.......X..g", "H1 x.xxx.x.x.xxx.x.x.xxx.x.x.3.x.xx", "O5 ......x.......x."}},
        { // Amapiano
            {"K X...x...x...x...", "H1 ooxoooxoooxoooxo", "C4 ....m.......m...", "P2 ...x..x....x..x.", "Q4 x..o..o.x..o.o..", "O5 ..............m.", "R5 .......o..o....."},
            {"K X.......x.......X.......x...x...", "H1 oxooxoxooxooxoxo", "P2 ..x..x....x..x.x", "S3 ............m..o", "Q4 ...m...m.m.....m", "O5 ..m...m...m...m."},
            {"K X...x...x...x...", "H1 xooxxooxxooxxoox", "P3 ......x..x....x.", "C3 ....m..o....m...", "Q5 ..o.o...o.o..o.o"}},
        { // Psytrance
            {"K X...X...X...X...", "C3 ....x.......x...", "O2 ..x...x...x...x.", "H3 xooxxooxxooxxoox", "P6 ..o..o..o..o..o."},
            {"K X...X...X...X...", "S3 ....x.......x...", "H1 ooxoooxoooxoooxo", "O4 ..x...x...x...x.", "P5 ...........m...m...m..m.m..m.mmm"}}};

    /** Styles whose groove lives on ghost snares when it gets denser. */
    private static boolean broken(int style) {
        return style == DNB || style == JUNGLE || style == BRAINDANCE || style == GARAGE || style == LOFI || style == DEEP || style == ELECTRO;
    }

    static boolean fourFloor(int style) {
        return style == TECHNO || style == ACID || style == HOUSE || style == DEEP || style == TRANCE || style == HARDCORE || style == PSYTRANCE
                || style == SYNTHWAVE || style == AMAPIANO;
    }

    /** Pad for each row letter, -1 where the kit has nothing that fits. Order: K S C H O P Q R L U (U is a tuned pad). */
    static final String ROWS = "KSCHOPQRLU";

    static int[] pads(Project.Track t) {
        List<List<Integer>> by = new ArrayList<>();
        for (int i = 0; i <= Drums.TONAL; i++) by.add(new ArrayList<Integer>());
        for (int d = 0; d < Params.PADS; d++) by.get(Math.max(0, Math.min(Drums.TONAL, Drums.role(Math.round(t.p[Params.pad(d, Params.P_SOUND)]))))).add(d);
        int[] m = new int[ROWS.length()];
        Arrays.fill(m, -1);
        List<Integer> perc = by.get(Drums.PERC);
        m[0] = first(by.get(Drums.KICK), 0);
        m[1] = first(by.get(Drums.SNARE), 0);
        m[2] = first(by.get(Drums.CLAP), 0);
        m[3] = first(by.get(Drums.HAT), 0);
        m[4] = first(by.get(Drums.OPEN), 0);
        for (int i = 0; i < 3; i++) m[5 + i] = first(perc, i);
        m[8] = first(by.get(Drums.KICK), 1);
        for (int d : by.get(Drums.TONAL)) if (m[9] < 0 && tuned(t, d) >= 45) m[9] = d; // a high one: the deep ones belong to the bass
        // The backbone always finds something to play on.
        int spare = perc.isEmpty() ? -1 : perc.get(perc.size() - 1);
        if (m[0] < 0) m[0] = perc.size() > 1 ? perc.get(0) : 0;
        if (m[1] < 0) m[1] = m[2] >= 0 ? m[2] : spare >= 0 ? spare : 1;
        if (m[2] < 0) m[2] = m[1];
        if (m[3] < 0) m[3] = m[4] >= 0 ? m[4] : spare >= 0 ? spare : 3;
        return m;
    }

    /** MIDI note of a tuned pad, -1 for noises. */
    private static int tuned(Project.Track t, int pad) { return Drums.note(Math.round(t.p[Params.pad(pad, Params.P_SOUND)])); }

    /**
     * The eight pads of the Break slices kit are one played bar in eighth notes. These are four-bar edits of it: a digit plays that
     * piece, a letter from a plays it twice as sixteenths. Pieces 3 and 7 carry the snare, 1 and 6 the kick.
     */
    private static final String[] SLICES = {"12345678" + "12345678" + "12345678" + "1234c6g8", "12341278" + "12345678" + "12341234" + "163416g7",
        "11345678" + "12335678" + "11341678" + "12375677", "12315678" + "41345a78" + "12315678" + "43756g78", "12346678" + "12347a78" + "12346678" + "13731g78"};

    private static Project.Clip slices(Random r, Feel f) {
        String g = SLICES[r.nextInt(SLICES.length)];
        Random q = new Random(r.nextLong());
        List<Project.Note> out = new ArrayList<>();
        for (int i = 0; i < 32; i++) {
            char c = g.charAt(i);
            boolean twice = c >= 'a';
            int k = twice ? c - 'a' : c - '1';
            boolean core = k == 0 || k == 2 || k == 6;
            float luck = q.nextFloat(), jitter = q.nextFloat();
            if (f.density < (i % 8 == 0 ? 0 : core ? .06f : k == 5 ? .16f : .26f) + jitter * .14f) continue;
            if (!twice && f.density > .6f && luck < (f.density - .5f) * .3f && i % 4 != 0) twice = true;
            int vel = Math.round((core ? 90 : 74) * (.78f + .28f * f.energy) + jitter * 6);
            Project.Note n = new Project.Note(i * 2 * T, 2 * T, k, vel);
            if (twice) n.len = T;
            if (f.adventure > .4f && luck > .94f) n.bend = jitter < .5f ? -3 : 3;
            out.add(n);
            if (twice) out.add(new Project.Note((i * 2 + 1) * T, T, k, vel - 16));
        }
        Project.Clip c = new Project.Clip(64);
        c.set(out);
        return tidy(c, true);
    }

    private static int first(List<Integer> l, int i) { return i < l.size() ? l.get(i) : -1; }

    private static Project.Clip drums(Random r, Project p, Project.Track t, Project.Chord[] chords, int style, Feel f) {
        if (t.patch.equals("Break slices")) return slices(r, f);
        String[] beat = BEATS[style][r.nextInt(BEATS[style].length)];
        long seed = r.nextLong();
        int[] pad = pads(t);
        int longest = 16;
        String[] grid = new String[beat.length], head = new String[beat.length];
        for (int i = 0; i < beat.length; i++) {
            int cut = beat[i].lastIndexOf(' ');
            head[i] = beat[i].substring(0, cut);
            grid[i] = beat[i].substring(cut + 1);
            longest = Math.max(longest, grid[i].length());
        }
        int steps = Math.max(longest, f.energy < .2f && f.density < .3f ? 32 : 64);
        List<Project.Note> out = new ArrayList<>();
        for (int i = 0; i < beat.length; i++) {
            Random q = new Random(seed + i * 7919L);
            char row = head[i].charAt(0);
            float from = head[i].length() > 1 && Character.isDigit(head[i].charAt(1)) ? (head[i].charAt(1) - '0') / 10f : 0;
            int late = 0, arrow = Math.max(head[i].indexOf('>'), head[i].indexOf('<'));
            if (arrow > 0) late = (head[i].charAt(arrow + 1) - '0') * (head[i].charAt(arrow) == '>' ? 1 : -1);
            int key = pad[ROWS.indexOf(row)];
            if (key < 0 || from > f.energy + .001f) continue;
            boolean hats = row == 'H', perc = row == 'P' || row == 'Q' || row == 'R';
            for (int s = 0; s < steps; s++) {
                char c = grid[i].charAt(s % grid[i].length());
                float luck = q.nextFloat(), jitter = q.nextFloat(), extra = q.nextFloat(), odd = q.nextFloat();
                boolean last = s >= steps - 16;
                if (c == '.') {
                    float more = f.density - .52f;
                    int at = s % 16;
                    if (more > 0 && hats && extra < more * (style == TRAP || style == PHONK ? .5f : 1.3f)) c = 'o';
                    else if (more > 0 && row == 'S' && broken(style) && (at == 7 || at == 9 || at == 15 || at == 1) && extra < more * 1.1f) c = 'g';
                    else if (more > 0 && perc && extra < more * .45f) c = 'o';
                    else if (more > 0 && row == 'K' && broken(style) && (at == 10 || at == 13 || at == 6) && extra < more * .3f) c = 'm';
                    else continue;
                } else {
                    float need = c == 'X' ? -1 : c == 'x' ? .06f : c == 'm' ? .22f : c == 'o' ? .32f : c == 'g' ? .4f : c == '?' ? .34f : c == 'a' ? .3f : .3f;
                    if (hats && s % 2 == 1) need += .06f;
                    if (hats && s % 4 != 0 && c == 'x') need += .04f;
                    if (row == 'K') need -= .1f;
                    if (f.density < need + jitter * .1f) {
                        if (Character.isDigit(c) && f.density > .1f) c = 'x'; else continue;
                    }
                }
                int vel, roll = 1, ramp = 0, chance = 100, turn = 1, of = 1;
                switch (c) {
                    case 'X': vel = 97; break;
                    case 'x': vel = 80; break;
                    case 'm': vel = 66; break;
                    case 'o': vel = 46; break;
                    case 'g': vel = 32; break;
                    case '?': vel = 58; chance = 45; break;
                    case 'a': vel = 72; turn = of = 2; break;
                    default: vel = 70; roll = c - '0'; ramp = roll > 2 ? (luck < .55f ? 60 : luck < .8f ? -55 : 0) : 0;
                }
                if (hats) vel += s % 4 == 2 ? 7 : s % 2 == 1 ? -5 : 0;
                vel += Math.round((jitter - .5f) * (c == 'X' ? 4 : 9));
                if (hats && roll == 1 && f.adventure > .25f && luck < (f.adventure - .2f) * (style == TRAP || style == BRAINDANCE || style == PHONK ? .22f : .07f)) {
                    roll = style == TRAP || style == PHONK ? (odd < .5f ? 3 : 4) : 2;
                    ramp = odd < .3f ? 50 : 0;
                }
                if (perc && f.adventure > .3f && odd < f.adventure * .18f) chance = 65;
                // The last bar breathes: a detail on every second pass only.
                if (last && of == 1 && c != 'X' && s % 4 != 0 && odd > .86f) { of = 2; turn = 1 + (int) (luck * 2); }
                Project.Note n = new Project.Note(Math.max(0, s * T + late), roll > 1 ? T : T / 2, key, Math.round(vel * (.76f + .3f * f.energy)));
                n.roll = roll; n.ramp = ramp; n.chance = chance; n.turn = turn; n.of = of;
                if (row == 'U') {
                    Project.Chord now = Theory.at(chords, s);
                    int up = now.root + (s % 32 >= 24 ? Theory.tone(now.type, 2) : 0) - tuned(t, key);
                    n.bend = Theory.mod(up + 5, 12) - 5;
                }
                if (perc && f.adventure > .35f && luck > 1 - f.adventure * .3f) n.bend = odd < .5f ? -3 : 4;
                out.add(n);
            }
        }
        turnaround(new Random(seed + 5), out, pad, steps, style, f);
        Project.Clip clip = new Project.Clip(steps);
        clip.set(out);
        tidy(clip, true);
        return clip;
    }

    /** A small lead-back at the end of the last bar, on every second pass, so a loop keeps breathing. */
    private static void turnaround(Random r, List<Project.Note> out, int[] pad, int steps, int style, Feel f) {
        if (f.energy < .25f || f.density < .3f || style == AMBIENT) return;
        int kind = r.nextInt(4), s = steps - 4;
        int[] at;
        int key;
        if (broken(style) || style == TRAP || style == PHONK || style == DUBSTEP) { at = kind == 0 ? new int[]{13, 15} : kind == 1 ? new int[]{14, 15} : new int[]{11, 14}; key = pad[1]; }
        else if (kind == 0) { at = new int[]{13, 14, 15}; key = pad[2]; }
        else if (kind == 1 && pad[5] >= 0) { at = new int[]{10, 12, 13, 15}; key = pad[5]; }
        else { at = new int[]{14, 15}; key = pad[2]; }
        for (int i = 0; i < at.length; i++) {
            Project.Note n = new Project.Note((steps - 16 + at[i]) * T, T / 2, key, Math.round((48 + 14 * i) * (.8f + .25f * f.energy)));
            n.turn = n.of = 2;
            boolean taken = false;
            for (Project.Note o : out) taken |= o.key == key && Math.abs(o.at - n.at) < 8;
            if (!taken) out.add(n);
        }
        // Four-on-the-floor styles lose the last kick now and then: the gap pulls the one in.
        if (fourFloor(style) && kind == 2) {
            for (Project.Note n : out) if (n.key == pad[0] && n.at == s * T && n.of == 1) { n.turn = 1; n.of = 2; }
        }
    }

    // ---- bass ----

    /**
     * Bass figures. r root, o octave, 5 fifth, l fifth below, 3 third, 7 seventh, 4 fourth, 2 second, a leads into the next root;
     * '-' holds, '.' rests, R and O are accents.
     */
    private static final String[][] BASS = {
        {"..r...r...r...r.", ".rrr.rrr.rrr.rrr", "r..r..r..r..r.r.", "..rr..r7..rr..o.", "R.rr.r.rR.rr.ror"},
        {"R-----------r---R---r---r-5-a---", "R---..r-R-------", "r-------r--r--..r-----5-7---o---", "R-..r-r-..R---3-R-..r-r-..5---a-"},
        {"r.rrr.rrr.rrr.rr", "rroorroorroorroo", "R.r5r.r7R.r5r.r3", "R.rrR.r.R.rr3.5."},
        {"rrrrrrrrrrrrrrrr", "r.rrr.rrr.rrr.ro", "r.o.r.o.r.o.r.o.", "rrorrrorrrorrror", "R.ror.roR.ror.5o"},
        {"R------r--r-----R--r------r--r--", "R---------r--r--R-------..r-----"},
        {"R.rrr.r.R.rrr.r."},
        {"..r...r...r...r.", "R..r..r...r..r..", "R..o..r.5..7..r.", "R-.r..o.r-.r..7a", "..ro..r...ro..5a"},
        {"R-..r-.r..r-..7.", "R--.....o.r-..5.", "..r-.r-...r-.r5a", "R-.r....r-.o..7a"},
        {"..r...r...r...r.", "..rr..rr..rr..rr", ".rrr.rrr.rrr.rrr", "..r...r...r..oro"},
        {"r---------------", "R-----r---5-----", "R-----------r-7-", "R--..r--..r-r-..", "R-....r--.r---a-"},
        {"R-----..r---..5-", "R---....o-....r-", "R--r--....r---7-", "R-....r--..r--..R-....r--..5-7a-"},
        {"R..o.r.57..r.o3.", "R-o.r5-.7-r.3.o.", "R..r.o..r5.r..7a", "R-..o-r.3-..5-7.", "r.or.3r.5.o7.r.a"},
        {"r---------------", "r-----------5---", "r-------........"},
        {"..r...r...r...r.", "R..r..r...r..r..", ".rr..rr..rr..rro"},
        {"R--.....r-.o..7.", "R-...r..o-..5.r.", "..r-.r....r-.o.a", "R-.r..5-...r..7a"},
        {"R..r..r.r..r..o.", "R.r..o.r.r..5.7.", "R..R..r...r.o.r.", "R.ro..r.R.r3..57"},
        {"R-----5-r---3-a-", "R---..r-5---..a-", "R--.....r-5-7-a-", "R-----..r--r5-a-"},
        {"R.o.r.o.r.o.r.o.", "R.r.5.5.o.o.5.5.", "R..r..o.r..r..5.", "R.r.o.r.5.r.o.5."},
        {"r---------------", "R.rrr.rrr.rrr.rr", "R-----R-----R---", "r-------r-----5-"},
        {"R-----r---r-----R--r--r---r--r--", "R..r..r...r.R..."},
        {"...R..r..r.O..r.", "R..r...o..r..5r.", "....R-or....r-7.", "R--r..o-..r..r5.", "...r-.O...r.r-5."},
        {".rrr.rrr.rrr.rrr", ".rrr.rrr.rrr.rro", ".rrr.rrr.rrr.r3r"}};
    /** Percent of the written length a short note sounds, and percent chance that a figure slides. */
    private static final int[] BASS_GATE = {60, 92, 62, 70, 98, 60, 70, 88, 66, 96, 96, 78, 100, 70, 84, 58, 92, 74, 96, 96, 86, 58};
    private static final int[] BASS_SLIDE = {4, 20, 2, 0, 25, 40, 5, 10, 0, 14, 12, 30, 5, 4, 22, 10, 10, 0, 0, 28, 30, 0};

    private static int root(Project.Chord c) { int m = 24 + c.root; return m < 28 ? m + 12 : m; }

    private static int bassNote(char c, Project.Chord now, Project.Chord next, int key, int scale, Random r) {
        int root = root(now), n;
        switch (Character.toLowerCase(c)) {
            case 'o': return root + 12;
            case '5': n = root + Theory.tone(now.type, 2); return n == root ? root + 7 : n;
            case 'l': n = root + Theory.tone(now.type, 2) - 12; return n < 28 ? n + 12 : n;
            case '3': n = Theory.tone(now.type, 1); return root + n;
            case '7': {
                n = Theory.tone(now.type, 3);
                if (n >= 9) return root + n;
                n = Theory.fits(root + 10, key, Theory.parent(scale)) ? 10 : Theory.fits(root + 11, key, Theory.parent(scale)) ? 11 : 12;
                return root + n;
            }
            case '4': return Theory.snap(root + 5, key, Theory.parent(scale));
            case '2': return Theory.snap(root + 2, key, Theory.parent(scale));
            case 'a': {
                int to = root(next);
                if (to == root) return root + (Theory.tone(now.type, 2) == 0 ? 7 : Theory.tone(now.type, 2));
                for (int d = 1; d < 4; d++) {
                    int below = to - d, above = to + d;
                    boolean up = root <= to;
                    if (up && below >= 28 && Theory.fits(below, key, Theory.parent(scale))) return below;
                    if (Theory.fits(above, key, Theory.parent(scale))) return above;
                }
                return to;
            }
            default: return root;
        }
    }

    private static Project.Clip bass(Random r, Project p, Project.Track t, int scene, int style, Feel f) {
        Project.Chord[] ch = chords(p, scene);
        if (style == ACID || t.patch.startsWith("Acid")) {
            boolean one = distinct(ch) < 2;
            Project.Clip c = acid(r, p, scene, .3f + f.density * .6f, .15f + f.adventure * .5f, .2f + f.energy * .35f, .1f + f.adventure * .35f + f.energy * .15f,
                    one ? (f.adventure > .6f && r.nextInt(3) == 0 ? 24 : 32) : length(ch, 32));
            sweep(c, t, r, f);
            return c;
        }
        if (style == TRAP || style == PHONK) return eight(r, p, scene, style, f, ch);
        String[] pool = BASS[style];
        String a = pool[r.nextInt(pool.length)], b = pool[r.nextInt(pool.length)];
        long seed = r.nextLong();
        int steps = length(ch, 64), slide = Math.round(BASS_SLIDE[style] * (.4f + 1.4f * f.adventure));
        Random q = new Random(seed);
        boolean answer = q.nextInt(3) > 0;
        List<Project.Note> out = new ArrayList<>();
        Project.Note held = null;
        int heldFrom = 0;
        Project.Chord heldChord = null;
        for (int s = 0; s < steps; s++) {
            boolean lastBar = steps >= 64 && s >= steps - 16;
            String g = lastBar && answer && !"r---------------".equals(a) ? b : a;
            char c = g.charAt(s % g.length());
            Project.Chord now = Theory.at(ch, s), next = nextChord(ch, s);
            float luck = q.nextFloat(), jitter = q.nextFloat(), extra = q.nextFloat(), odd = q.nextFloat();
            boolean change = held != null && heldChord != now;
            if (c == '-' && !change) { if (held != null) held.len = (s + 1) * T - held.at; continue; }
            if (c == '-') c = 'r';
            // A held bass always restates the root when the harmony moves; short figures already spell it.
            if (s > 0 && Theory.at(ch, s - 1) != now && c != '.' && c != 'o' && c != 'O') c = c == 'R' ? 'R' : 'r';
            boolean weak = s % 2 == 1, core = Character.isUpperCase(c) || c == 'r' && !weak;
            if (c == '.') {
                float more = f.density - .6f;
                if (more <= 0 || extra > more * (style == AMBIENT || style == CINEMATIC || s % 4 == 0 && (style == TRANCE || style == PSYTRANCE) ? 0 : .75f) || held == null) { held = null; continue; }
                c = odd < .25f ? 'o' : odd < .4f ? '5' : 'r';
                jitter -= .5f;
            } else if (style == PSYTRANCE || style == TRANCE) {
                if (weak && f.density < .12f + jitter * .22f) { held = null; continue; }
            } else {
                float need = core ? s % 4 == 0 || !weak && s % 16 == 2 ? -1 : .1f : weak ? .36f : .26f;
                if (f.density < need + jitter * .14f) {
                    if (held != null && BASS_GATE[style] > 85) held.len = Math.max(held.len, Math.min((s + 1) * T - held.at, 6 * T));
                    continue;
                }
            }
            if (f.adventure > .3f && !core && c == 'r' && luck < (f.adventure - .2f) * .25f) c = "o573".charAt((int) (odd * 4));
            int note = bassNote(c, now, next, p.key, p.scale, q);
            int vel = Character.isUpperCase(c) ? 94 : s % 4 == 0 ? 84 : weak ? 72 : 78;
            Project.Note n = new Project.Note(s * T, T, note, Math.round((vel + (jitter - .5f) * 6) * (.82f + .2f * f.energy)));
            if (held != null && held.at + held.len >= n.at - T && held.key != note && luck * 100 > 100 - slide) { n.bend = 1; held.len = n.at - held.at + 3; }
            out.add(n);
            held = n;
            heldChord = now;
        }
        for (Project.Note n : out) if (n.len <= 2 * T) n.len = Math.max(5, n.len * BASS_GATE[style] / 100); else if (BASS_GATE[style] < 100) n.len -= 4;
        legato(out);
        Project.Clip clip = new Project.Clip(steps);
        clip.set(out);
        if (style == DUBSTEP) wobble(clip, t, r);
        return tidy(clip, false);
    }

    /** Slides need the note before to reach them. */
    private static void legato(List<Project.Note> l) {
        for (int i = 1; i < l.size(); i++) {
            Project.Note a = l.get(i - 1), b = l.get(i);
            if (b.bend == 1) a.len = Math.max(a.len, b.at - a.at + 3); else if (a.at + a.len > b.at) a.len = Math.max(1, b.at - a.at);
        }
    }

    /** Long booming bass that lands with the kick and glides between notes. */
    private static Project.Clip eight(Random r, Project p, int scene, int style, Feel f, Project.Chord[] ch) {
        int steps = length(ch, 64);
        boolean[] on = new boolean[steps];
        boolean any = false;
        long seed = r.nextLong();
        String g = BASS[style][r.nextInt(BASS[style].length)];
        for (Project.Track d : p.tracks) {
            if (!d.drums() || d.clips[scene] == null || any) continue;
            int kick = pads(d)[0];
            Project.Clip c = d.clips[scene];
            for (Project.Note n : c.notes) if (n.key == kick && n.vel > 45 && n.of == 1) for (int s = n.at / T; s < steps; s += c.steps) { on[s] = true; any = true; }
        }
        for (int s = 0; s < steps && !any; s++) on[s] = "rR".indexOf(g.charAt(s % g.length())) >= 0;
        Random q = new Random(seed);
        List<Project.Note> out = new ArrayList<>();
        Project.Note last = null;
        for (int s = 0; s < steps; s++) {
            Project.Chord now = Theory.at(ch, s);
            boolean change = s == 0 || Theory.at(ch, s - 1) != now;
            float luck = q.nextFloat(), odd = q.nextFloat(), more = q.nextFloat();
            boolean run = s % 32 >= 28 && s % 2 == 0 && f.density > .55f && more < f.density * .7f;
            if (!on[s] && !change && !run) continue;
            if (!change && s % 4 != 0 && luck > .55f + f.density * .6f) continue;
            char c = change || s % 16 == 0 ? 'R' : run ? "o75a".charAt((s % 32 - 28) / 2 + (odd < .3f ? 1 : 0)) : odd < .62f ? 'r' : odd < .74f ? 'o' : odd < .86f ? '5' : '3';
            Project.Note n = new Project.Note(s * T, T, bassNote(c, now, nextChord(ch, s), p.key, p.scale, q), Math.round((c == 'R' ? 95 : 84) * (.85f + .16f * f.energy)));
            if (last != null && last.key != n.key && !change && luck < .16f + f.adventure * .5f) n.bend = 1;
            if (last != null) last.len = Math.min(n.at - last.at, 12 * T);
            out.add(n);
            last = n;
        }
        if (last != null) last.len = Math.min(steps * T - last.at, 10 * T);
        // Now and then a late glide up an octave inside a long note.
        for (int i = 0; i < out.size(); i++) {
            Project.Note n = out.get(i);
            if (n.len < 6 * T || q.nextFloat() > f.adventure * .7f) continue;
            Project.Note g2 = new Project.Note(n.at + n.len - 2 * T, 2 * T, n.key + (n.key + 12 <= 52 ? 12 : -5 + (n.key - 5 < 28 ? 12 : 0)), n.vel - 8);
            g2.key = Math.min(52, g2.key);
            g2.bend = 1;
            n.len -= 2 * T;
            out.add(i + 1, g2);
            i++;
        }
        legato(out);
        Project.Clip clip = new Project.Clip(steps);
        clip.set(out);
        return tidy(clip, false);
    }

    /** Changes the speed of a synced wobble from beat to beat, when the sound has one. */
    private static void wobble(Project.Clip c, Project.Track t, Random r) {
        int rate = Params.LFO + Params.L_RATE;
        if (t.p[Params.LFO + Params.L_SYNC] < .5f) return;
        boolean wired = false;
        for (Project.Mod m : t.mods) wired |= m.source == Project.Mod.LFO1;
        if (!wired) return;
        double[][] plans = {{4, 4, 2, 8 / 3.0}, {8, 4, 4 / 3.0, 2}, {4, 2, 4, 1}, {8 / 3.0, 8 / 3.0, 4, 2}};
        double[] plan = plans[r.nextInt(plans.length)], end = plans[r.nextInt(plans.length)];
        Project.Lane l = c.need(rate);
        for (int s = 0; s < c.steps; s++) l.v[s] = Params.fromCycle((s % 64 >= 48 ? end : plan)[s / 4 % 4]);
    }

    /** Slow opening and closing of the filter over the clip. */
    private static void sweep(Project.Clip c, Project.Track t, Random r, Feel f) {
        int cut = Params.FILTER + Params.F_CUTOFF;
        float base = t.p[cut], low = Math.max(.12f, base - .12f), high = Math.min(.85f, base + .1f + .22f * f.energy);
        Project.Lane l = c.need(cut);
        l.smooth = true;
        int shape = r.nextInt(3);
        for (int s = 0; s < c.steps; s++) {
            double x = s / (double) c.steps, y = shape == 0 ? .5 - .5 * Math.cos(x * 2 * Math.PI) : shape == 1 ? x * x : .5 + .5 * Math.sin(x * 4 * Math.PI) * (.4 + .6 * x);
            l.v[s] = (float) (low + (high - low) * y);
        }
    }

    // ---- chords ----

    /** Chord rhythms: x strike, X accent, o soft, t top notes only, b lowest note only, '-' holds. */
    private static final String[][] COMP = {
        {"...x..x.........", "x..x..x.........", "..x.....x..o....", "......x.......o.", "x..x..x..x..x..."},
        {"x---------------", "..x.....x.......", "x-------x-----t-"},
        {"x---------------", "X..x..x...x.....", "x-------x-------"},
        {"x---------------", "x-----x-x-------", "x--x--x---x-x---"},
        {"x---------------", "x-------------t-", "x-----x---------"},
        {"...x..x....x....", "x..x............", "..x..x....x..x.."},
        {"X..x..x...x..x..", "..x..x....x..x.x", "X-.x-.x-..x-..x.", "b.x..x.xb.x..x..", "x..x.x..x..x.x.."},
        {"X--...x-..x-....", "..x-....x-.x-...", "X-----..x-.x-...", "...x-.x.....x-t."},
        {"x---------------", "x.xx.xx.x.xx.xx.", "x.xxx.x.xx.xx.x."},
        {"x---------------", "x-----------t---", "..x...........x."},
        {"x---------------", "X..x..x.........", "x-----x---------"},
        {"x---------------", "x-----t---t-----", "x-------o--t--t-"},
        {"x---------------"},
        {"X..x..x...x..x..", "X.x..x.xX..x..x.", "X..X..X.X..X..X."},
        {"X..x.....x..x...", "..x..x....x...x.", "x-...x-...x..x.."},
        {"X.....x...x.....", "x---------------", "x..x..x.x......."},
        {"X-----..x-------", "X---..t-x-----..", "X--------x-..t..", "b-x---..b-x-t-.."},
        {"x.x.x.x.x.x.x.x.", "x-------x-------", "x..x..x.x..x..x."},
        {"x---------------", "x.oxo.xox.oxo.xo", "X-------x-------"},
        {"x---------------", "x-----x---------"},
        {"...x..x....x..x.", "X-..x-.x-..x-...", "..x..x-...x..x-.", "X--...x-.x-...t."},
        {"x---------------", "..x...x...x...x.", "x..x..x........."}};
    private static final int[] COMP_GATE = {45, 95, 90, 92, 98, 45, 62, 80, 60, 95, 80, 92, 100, 55, 55, 60, 94, 60, 96, 96, 70, 60};

    private static Project.Clip comp(Random r, Project p, Project.Track t, int scene, int style, Feel f) {
        Project.Chord[] ch = chords(p, scene);
        String[] pool = COMP[style];
        String a = pool[r.nextInt(pool.length)];
        // Stab sounds want short hits.
        for (int k = 0; k < 8 && (t.patch.endsWith("Stab") || t.patch.endsWith("Hit")) && a.indexOf("-----") >= 0; k++) a = pool[r.nextInt(pool.length)];
        long seed = r.nextLong();
        // Slow sounds hold their chords whatever the style says.
        if (slow(t) || f.density < .16f) a = "x---------------";
        String b = r.nextInt(3) == 0 ? pool[r.nextInt(pool.length)] : a;
        // Long chords and short stabs do not mix within one part.
        if (slow(t) || (a.indexOf("-----") >= 0) != (b.indexOf("-----") >= 0)) b = a;
        boolean held = a.indexOf("-------") >= 0;
        int steps = length(ch, held ? 32 : 64);
        boolean low = false;
        for (int i = 0; i < p.tracks.length; i++) low |= p.tracks[i].role == Project.BASS;
        int voices = f.energy < .3f ? 3 : f.energy < .8f ? 4 : 5, centre = style == HOUSE || style == TRANCE || style == HARDCORE || style == AMAPIANO ? 65 : held ? 60 : 62;
        Random q = new Random(seed);
        int[] v = null;
        Project.Chord was = null;
        List<Project.Note> out = new ArrayList<>(), now = new ArrayList<>();
        for (int s = 0; s < steps; s++) {
            Project.Chord c = Theory.at(ch, s);
            boolean change = c != was;
            if (change) {
                if (v != null && ch.length > 1 && s % Theory.total(ch) == 0) v = null; // each round starts from the same place
                v = Theory.voice(c, v, centre, Math.max(voices, Theory.CHORDS[c.type].length > 4 ? low ? 4 : 5 : Theory.CHORDS[c.type].length));
            }
            String g = s % 64 >= 48 ? b : a;
            char k = g.charAt(s % g.length());
            float luck = q.nextFloat(), jitter = q.nextFloat();
            if (k == '-' && !change) { for (Project.Note n : now) n.len = (s + 1) * T - n.at; continue; }
            if (k == '-' || held && change && k == '.') k = 'x';
            boolean again = held && !change && s % 16 == 0 && k == 'x' && (f.density < .6f || slow(t)); // same chord: let it ring over the bar
            if (again) { for (Project.Note n : now) n.len = (s + 1) * T - n.at; was = c; continue; }
            was = c;
            if (k == '.') {
                if (held || f.density < .62f || luck > (f.density - .55f) * .5f || s % 2 == 0 && s % 4 != 2) { now = held ? now : new ArrayList<Project.Note>(); continue; }
                k = 't';
            } else if (!change && s % 16 != 0 && f.density < (k == 'X' ? 0 : s % 4 == 0 ? .14f : k == 'x' ? .18f : .34f) + jitter * .16f) continue;
            now = new ArrayList<>();
            int strum = style == LOFI || style == DEEP && a.indexOf('-') > 0 || style == AMAPIANO ? 1 + (int) (luck * 2) : 0;
            int vel = k == 'X' ? 90 : k == 'o' ? 52 : k == 't' ? 62 : s % 4 == 0 ? 80 : 74;
            for (int i = 0; i < v.length; i++) {
                if (k == 't' && i < v.length - 2 || k == 'b' && i > 0) continue;
                int shape = i == v.length - 1 ? 4 : i == 0 ? 0 : -5;
                Project.Note n = new Project.Note(s * T + i * strum, T, v[i], Math.round((vel + shape + (jitter - .5f) * 6) * (.8f + .24f * f.energy)));
                now.add(n);
                out.add(n);
            }
        }
        for (Project.Note n : out) n.len = n.len <= 2 * T ? Math.max(6, n.len * COMP_GATE[style] / 100) : Math.max(6, n.len - 3);
        Project.Clip clip = new Project.Clip(steps);
        clip.set(out);
        return tidy(clip, false);
    }

    private static boolean slow(Project.Track t) {
        String n = t.patch;
        return n.indexOf("Pad") >= 0 && !n.equals("SID Pad") || n.equals("Ambient Works") || n.equals("Deep Drone") || n.equals("Dark Cloud") || n.equals("Aurora")
                || n.equals("Choir") || n.equals("String Machine") || n.equals("Tape Strings") || n.equals("Tape Flutes") || n.equals("Vangelis Brass")
                || n.equals("Eight-Voice Strings") || n.equals("Fantasia") || n.equals("Wave Glass");
    }

    // ---- melody ----

    /** Rhythms melodies are built from, one or two bars each. */
    private static final String[][] TUNE = {
        {"x..x..x.........", "..x..x....x..x..", "x.....x...x.....", "x..x..x..x..x..."},
        {"x--.x--.x---....", "x-----x-x-------", "x..x..x-..x.x---", "x-x---x-....x-x-"},
        {"x.x..x.x..x.x...", "x--x--x-....x-x-", "x...x.x.x-------"},
        {"x-----x-x---x---x-------x-x-----", "x---x-x-----x-x-x-----------x---", "x--x--x-x-------..x-x---x---x-x-", "x-x-x---x-----x-", "....x-x-x---x---"},
        {"x...x.x...x.x...", "x..x..x.x.......", "x.x.x...x..x....", "x..x..x...x...x.", "x.x...x.x...x..."},
        {"x..x..x...x.x...", "..x..x.x....x...", "x.x..x..x-......"},
        {"x..x..x-..x.x---", "..x-x.x-..x-x.x-", "x-.x..x-x---....", "x.x.x-.x..x-...."},
        {"x---..x-..x-....", "..x-..x---......", "x-.x-...x-----..", "....x-x-..x---.."},
        {"x--x--x-x--x--x-", "x---x-x-x---x---", "x--x--x---x-x-x-", "x-x---x-x-x---x-", "x-----x-x-x-x---", "x-----x-x---x---x---x-x-x-------", "x--x--x-x-------x--x--x-x-x-x-x-"},
        {"x-----x---......", "x---..x-x-------", "..x---x-..x-x---", "x--x--x-----....", "x-----x-----x---x-------..x-x---"},
        {"x..x..x---......", "x---x-..x-----..", "....x-x-x..x----", "x.x...x-..x-...."},
        {"x-x-.x-x--x-x---", "x--x-x--x-x---..", "x-----x-x-..x-x-", "x-.x-.x-x---x-.x", "..x-x---x-x-x---"},
        {"x-----------x---x-------x-------", "....x-------x-------x---x-------", "x---x---x-----------x-----------", "x-------x---x---x---------------", "..x-x---------..x-x---x---------"},
        {"x..x..x.x..x..x.", "x.x..x.xx.x.x...", "x---x---x-x-x-x-", "x..x..x...x.x.x."},
        {"x-.x..x-........", "..x.x-..x..x-...", "x..x-...x.x-....", "....x.x-..x-..x."},
        {"x..x..x...x.....", "x.x..x..x.x.....", "x.xx.x..x...x..."},
        {"x---x-x-----....", "..x-x---x-x-----", "x-----x-x-..x---", "....x-x-x---x-x-", "x--x----x-x-....", "x---x-x-x-----..x-x-x---x-------", "..x-x-x-----x---x-----..x-x-x---"},
        {"x-x-x-x-x---x---", "x--x--x-x-x-x-x-", "x.x.x-x.x.x.x---", "x-..x-x-x---x-x-", "x--xx-x-x---...."},
        {"x---------x-x---x---------------", "x-----x-----x---x---x---x-------", "x-------x---x---x-----x-x-------", "x---x---x-------x---x---x-----x-"},
        {"x.xx.x.x..x.x...", "x..x..x.x..x..x.", "x.x..x.xx.x..x..", "x.xx..x.x.xx..x."},
        {"x-..x-..x---....", "..x..x-...x.x---", "x..x-...x..x----", "......x-x..x-..."},
        {"x.xx..x.x.x...x.", "x..x..x..x..x.x.", "..x.xx..x.x.xx.."}};
    /** Middle of the range, percent of the length that sounds, chance of a slide, and whether the tune stays on few notes. */
    static final int[][] VOICE = {{67, 60, 5, 1}, {67, 88, 20, 0}, {64, 75, 5, 1}, {74, 92, 12, 0}, {76, 90, 6, 0}, {67, 55, 15, 1}, {72, 80, 4, 0},
        {70, 88, 6, 0}, {76, 82, 4, 0}, {71, 90, 10, 0}, {70, 88, 8, 0}, {74, 88, 22, 0}, {72, 100, 6, 0}, {74, 78, 5, 0}, {70, 78, 14, 0}, {69, 66, 10, 1},
        {72, 90, 8, 0}, {76, 78, 3, 0}, {70, 98, 8, 0}, {72, 80, 4, 0}, {71, 84, 8, 0}, {69, 55, 10, 1}};

    /** Shape of a phrase: which bars repeat the idea (a), change its end (b), answer it (c) or rest (r). */
    private static final String[] PLANS = {"abac", "aabc", "abad", "aaac", "abcc", "abdc"};

    private static final class Idea { int[] at, len, step; }

    private static Idea rhythm(String s) {
        Idea m = new Idea();
        int n = 0;
        for (int i = 0; i < s.length(); i++) if (s.charAt(i) == 'x') n++;
        m.at = new int[n];
        m.len = new int[n];
        m.step = new int[n];
        int k = -1;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == 'x') { m.at[++k] = i; m.len[k] = 1; } else if (c == '-' && k >= 0) m.len[k]++;
        }
        return m;
    }

    /** Tries many shapes over one rhythm, listens to them on the chord they start on and keeps the one that is easiest to hum. */
    private static void shape(Idea m, Random r, boolean few, float adventure, int from, Project.Chord c, int key, int scale) {
        int n = m.at.length;
        int[] best = new int[n], p = new int[n];
        double top = -1e9;
        for (int tries = 0; tries < 48; tries++) {
            int[] d = new int[n];
            int bias = r.nextInt(3) - 1, turn = 1 + r.nextInt(Math.max(1, n)), repeat = r.nextInt(3); // a repeated note is a hook
            for (int i = 1; i < n; i++) {
                int x = r.nextInt(100), way = r.nextInt(100) < 50 + (i < turn ? bias : -bias) * 26 ? 1 : -1;
                int size = x < 18 + repeat * 8 ? 0 : x < 70 ? 1 : x < 88 - (few ? 8 : 0) ? 2 : 3 + r.nextInt(2 + Math.round(adventure * 2));
                if (i > 1 && Math.abs(d[i - 1] - d[i - 2]) > 2) { way = d[i - 1] > d[i - 2] ? -1 : 1; size = 1; } // step back after a leap
                d[i] = d[i - 1] + way * size;
            }
            int low = 999, high = 0, leaps = 0, same = 0, swing = 0, distinct = 0;
            for (int i = 0; i < n; i++) {
                p[i] = walk(from, d[i], c, key, scale);
                if (strong(m, i)) p[i] = nearest(p[i], c, key, scale, true);
                low = Math.min(low, p[i]);
                high = Math.max(high, p[i]);
                boolean fresh = true;
                for (int k = 0; k < i; k++) fresh &= p[k] != p[i];
                if (fresh) distinct++;
                if (i > 0) { int j = Math.abs(p[i] - p[i - 1]); if (j > 5) leaps++; if (j == 0) same++; }
                if (i > 1 && p[i] == p[i - 2] && p[i] != p[i - 1]) swing++;
            }
            int range = high - low, want = few ? 3 : Math.min(9, 3 + n);
            double score = r.nextDouble() * 2 - Math.abs(range - want) * (range > want ? .45 : .35);
            score -= Math.abs(leaps - (n > 3 && !few && range > 6 ? 1 : 0)) * 1.1;
            score -= Math.abs(distinct - (few ? 2 : n < 4 ? n : Math.min(5, n - 1))) * 1.1;
            score -= few ? 0 : Math.max(0, swing - 1) * 1.6; // seesawing gets old quickly
            if (same > 0 && same <= 2 && n > 3) score += .8;
            if (same > (n < 4 ? 0 : 2) && !few) score -= (same - 2) * 1.2 + 1.5;
            if (score > top) { top = score; best = d; }
        }
        m.step = best;
    }

    /** Notes people hear as important: on the half bar, long, or last. */
    private static boolean strong(Idea m, int i) { return m.at[i] % 8 == 0 || m.len[i] >= 4 || i == m.at.length - 1; }

    /** Notes that sound right over a chord: the scale, corrected where the chord borrows from outside. */
    static boolean sits(int note, Project.Chord c, int key, int scale) {
        int home = Theory.parent(scale);
        boolean foreign = false;
        for (int i : Theory.CHORDS[c.type]) {
            int n = c.root + i;
            if (Theory.fits(n, key, home)) continue;
            foreign = true;
            int d = Theory.mod(note - n, 12);
            if (d == 0) return true;
            if (d == 1 || d == 11) return false;
        }
        return Theory.fits(note, key, scale == 0 ? home : scale) || foreign && Theory.in(c, note) && Theory.fits(note, key, home);
    }

    private static int nearest(int note, Project.Chord c, int key, int scale, boolean chordOnly) {
        for (int pass = chordOnly ? 0 : 1; pass < 2; pass++) for (int d = 0; d < 9; d++) {
            for (int way = -1; way < 2; way += 2) {
                int n = note + d * way;
                if (sits(n, c, key, scale) && (pass == 1 || Theory.in(c, n))) return n;
            }
        }
        return note;
    }

    /** Moves a number of scale steps away from a note. */
    private static int walk(int note, int steps, Project.Chord c, int key, int scale) {
        int way = steps < 0 ? -1 : 1;
        for (int k = 0, guard = 0; k < Math.abs(steps) && guard < 40; guard++) { note += way; if (sits(note, c, key, scale)) k++; }
        return note;
    }

    private static Project.Clip melody(Random r, Project p, Project.Track t, int scene, int style, Feel f) {
        Project.Chord[] ch = chords(p, scene);
        int[] v = VOICE[style];
        String[] pool = TUNE[style];
        String a = pool[r.nextInt(pool.length)], b = pool[r.nextInt(pool.length)];
        String plan = PLANS[r.nextInt(PLANS.length)];
        boolean few = v[3] == 1, planted = r.nextInt(100) < 60;
        if (a.length() < b.length()) a += a; else if (b.length() < a.length()) b += b;
        Idea one = rhythm(a), two = rhythm(b);
        int size = a.length(), centre = v[0], anchor = nearest(centre + r.nextInt(6) - 4, Theory.at(ch, 0), p.key, p.scale, true);
        Project.Chord later = Theory.at(ch, size * 2);
        shape(one, r, few, f.adventure, anchor, Theory.at(ch, 0), p.key, p.scale);
        shape(two, r, few, f.adventure, nearest(anchor, later, p.key, p.scale, true), later, p.key, p.scale);
        long seed = r.nextLong();
        int odd = r.nextInt(3);
        boolean still = distinct(ch) < 2;
        // Over a chord that never moves, an odd-length riff keeps turning against the beat.
        if (few && still && f.adventure > .35f && odd == 0) return riff(new Random(seed), p, ch[0], one, v, f);
        int steps = length(ch, 64);
        if (style == AMBIENT || style == CINEMATIC) steps = length(ch, Math.min(128, steps));
        Random q = new Random(seed);
        Project.Chord first = Theory.at(ch, 0);
        List<Project.Note> out = new ArrayList<>();
        // The idea is one or two bars long; everything below counts in ideas.
        int bars = (steps + size - 1) / size;
        Project.Note last = null;
        for (int bar = 0; bar < bars; bar++) {
            char k = plan.charAt(bar % 4);
            if (bars == 2) k = bar == 0 ? 'a' : 'c';
            boolean end = bar % 4 == 3 || bar == bars - 1, half = bar % 2 == 1;
            Idea m = k == 'c' || k == 'd' ? two : one;
            if (few) m = k == 'd' ? two : one;
            // Little said well: thin clips leave whole bars open for the answer.
            float space = q.nextFloat();
            if (f.density < .34f && half && !end && space < .75f || k == 'd' && !few && f.density < .7f && space < .5f) continue;
            Project.Chord bc = Theory.at(ch, bar * size);
            int from = anchor;
            if (!planted || !sits(anchor, bc, p.key, p.scale) || !Theory.in(bc, anchor)) from = nearest(anchor, bc, p.key, p.scale, true);
            if (bar >= 4 && f.energy > .6f && bar % 8 >= 4 && q.nextInt(2) == 0) from = walk(from, 2, bc, p.key, p.scale);
            for (int i = 0; i < m.at.length; i++) {
                int s = bar * size + m.at[i];
                float luck = q.nextFloat(), jitter = q.nextFloat(), extra = q.nextFloat();
                if (s >= steps) break;
                boolean strong = strong(m, i), weak = m.at[i] % 2 == 1;
                if (f.density < (i == 0 ? -1 : strong ? 0 : weak ? .34f : .22f) + jitter * .15f) continue;
                Project.Chord c = Theory.at(ch, s);
                int d = m.step[i];
                // The last notes of a phrase lead somewhere new: up for a question, home for an answer.
                boolean tail = i >= m.at.length - 2 && m.at.length > 2;
                if (k == 'b' && tail) d += i == m.at.length - 1 ? 2 : 1;
                int n = walk(from, d, c, p.key, p.scale);
                if (strong) n = nearest(n, c, p.key, p.scale, true);
                if (end && i == m.at.length - 1) n = close(n, c, p.key, p.scale, bar == bars - 1 ? 0 : 1);
                while (n > centre + 10) n -= 12;
                while (n < centre - 11) n += 12;
                if (last != null && !few) {
                    // A tune may leap, but never wildly.
                    if (n - last.key > 9) n -= 12; else if (last.key - n > 9) n += 12;
                }
                int len = m.len[i] * T;
                if (end && i == m.at.length - 1) len = Math.max(len, Math.min(4 * T, (bars * size - s) * T));
                int vel = strong && m.at[i] % 8 == 0 ? 88 : strong ? 82 : weak ? 68 : 75;
                Project.Note note = new Project.Note(s * T, len, n, Math.round((vel + (jitter - .5f) * 8) * (.8f + .23f * f.energy)));
                // Dense clips fill long gaps with a passing note that walks on to the next one.
                out.add(note);
                if (last != null && last.at + last.len >= note.at - 2 && last.key != n && Math.abs(last.key - n) <= 7 && luck * 100 < v[2] * (.5f + f.adventure * 1.6f)) note.bend = 1;
                last = note;
                if (f.density > .58f && m.len[i] >= 3 && i + 1 < m.at.length && extra < (f.density - .5f) * 1.3f) {
                    int to = walk(from, m.step[i + 1], c, p.key, p.scale), gap = m.at[i + 1] - m.at[i];
                    int half2 = gap / 2 * T;
                    note.len = Math.min(note.len, half2);
                    Project.Note pass = new Project.Note(note.at + half2, Math.min(half2, 2 * T), walk(n, to > n ? 1 : -1, c, p.key, p.scale), note.vel - 14);
                    if (pass.key >= centre - 12 && pass.key <= centre + 12) { out.add(pass); last = pass; }
                }
            }
            if (end && f.density > .45f && bar == bars - 1 && last != null && last.at + last.len < (steps - 3) * T) {
                // Pick-up into the repeat, every second time.
                int target = nearest(anchor, first, p.key, p.scale, true);
                Project.Chord c = Theory.at(ch, steps - 1);
                Project.Note up = new Project.Note((steps - 2) * T, 2 * T, walk(target, q.nextBoolean() ? -1 : 1, c, p.key, p.scale), 62);
                up.turn = up.of = 2;
                out.add(up);
            }
        }
        for (Project.Note n : out) n.len = Math.max(6, n.len * v[1] / 100);
        java.util.Collections.sort(out);
        legato(out);
        Project.Clip clip = new Project.Clip(steps);
        clip.set(out);
        return tidy(clip, false);
    }

    /** Lands on the most settled note nearby: home wins, then root, third, fifth. An open ending avoids the root. */
    private static int close(int n, Project.Chord c, int key, int scale, int open) {
        int best = n;
        double top = -99;
        for (int k = n - 6; k <= n + 6; k++) {
            if (!Theory.in(c, k) || !sits(k, c, key, scale)) continue;
            int f = Theory.function(c.type, k - c.root);
            double score = -Math.abs(k - n) * .4 + (f == 0 ? 2 - 4 * open : f == 1 ? 1.6 : f == 2 ? 1 + open : 0) + (Theory.mod(k - key, 12) == 0 ? 1 - open : 0);
            if (score > top) { top = score; best = k; }
        }
        return best;
    }

    /** A short figure of an odd length over one chord. */
    private static Project.Clip riff(Random r, Project p, Project.Chord c, Idea m, int[] v, Feel f) {
        int[] lengths = {12, 12, 24, 20, 28};
        int steps = lengths[r.nextInt(lengths.length)];
        int from = nearest(v[0], c, p.key, p.scale, true);
        List<Project.Note> out = new ArrayList<>();
        int beat = r.nextInt(2) == 0 ? 3 : 5;
        for (int s = 0, k = 0; s < steps; s += k % 3 == 2 ? beat - 1 : beat, k++) {
            if (k > 0 && f.density < .2f + r.nextFloat() * .2f) continue;
            int n = walk(from, m.step[k % m.step.length], c, p.key, p.scale);
            if (k % 2 == 0) n = nearest(n, c, p.key, p.scale, true);
            Project.Note note = new Project.Note(s * T, T * v[1] / 100 + 4, n, Math.round((k == 0 ? 90 : 62 + r.nextInt(20)) * (.8f + .23f * f.energy)));
            if (k % 4 == 3) note.chance = 75;
            out.add(note);
            if (f.density > .6f && r.nextFloat() < f.density - .3f && s + 1 < steps) out.add(new Project.Note((s + 1) * T, T / 2, n, 46));
        }
        Project.Clip clip = new Project.Clip(steps);
        clip.set(out);
        return tidy(clip, false);
    }

    // ---- arpeggios ----

    private static final String[][] ARP = {
        {"x..x..x..x..x.x.", "x.xx.x.xx.xx.x.x", "..xx..xx..xx..xx"}, {"x.x.x.x.x.x.x.x.", "x..x..x.x..x..x."}, {"xxxxxxxxxxxxxxxx", "x.xxx.xxx.xxx.xx"},
        {"xxxxxxxxxxxxxxxx", "x.x.x.x.x.x.x.x.", "xx.xxx.xxx.xxx.x"}, {"x..x..x.x..x..x.", "x.x.x.x.x.x.x.x."}, {"x.xx.xx.x.xx.xx.", "xxxxxxxxxxxxxxxx"},
        {"x.x.x.x.x.x.x.x.", "x..x..x...x..x.."}, {"x..x..x...x..x..", "x.x..x.x..x.x..."}, {"xxxxxxxxxxxxxxxx", "x.xxx.xxx.xxx.xx", ".xxx.xxx.xxx.xxx"},
        {"x.x.x.x.x.x.x.x.", "x..x..x..x..x..."}, {"x.xx.xx.x.xx.xx.", "x..x..x..x..x.x."}, {"xx.xx.xxx.x.xx.x", "x.xxx.x.xx.xx.xx", "xxxxxxxxxxxxxxxx"},
        {"x...x...x...x...", "x.....x...x.....", "x..x..x..x..x..."}, {"xxxxxxxxxxxxxxxx", "x.xxx.xxx.xxx.xx"}, {"x..x..x...x..x..", "..x..xx...x..xx."},
        {"xxxxxxxxxxxxxxxx", "x.xx.x.xx.xx.x.x"}, {"x.x.x.x.x.x.x.x.", "x...x.x...x.x..."}, {"xxxxxxxxxxxxxxxx", "x.x.x.x.x.x.x.x."},
        {"xxxxxxxxxxxxxxxx", "x.xxx.xxx.xxx.xx", "x.x.x.x.x.x.x.x."}, {"x..x..x.x..x..x.", "x.x.x.x.x.x.x.x."}, {"x..x..x...x..x..", "..x.x..x..x.x..."},
        {"xxxxxxxxxxxxxxxx", ".xxx.xxx.xxx.xxx", "x.xxx.xxx.xxx.xx"}};
    /** Orders in which chord notes are played, as places in the ladder of chord notes. */
    private static final int[][] ORDERS = {{0, 1, 2, 3, 4, 5, 4, 3, 2, 1}, {0, 1, 2, 3}, {0, 1, 2, 3, 4, 5}, {5, 4, 3, 2, 1, 0}, {0, 2, 1, 3, 2, 4, 3, 5}, {0, 3, 1, 3, 2, 3, 1, 3},
        {0, 2, 4}, {0, 4, 2, 5, 3}, {0, 3, 2, 4, 3, 5, 3, 2}};

    private static Project.Clip arp(Random r, Project p, int scene, int style, Feel f) {
        Project.Chord[] ch = chords(p, scene);
        String g = ARP[style][r.nextInt(ARP[style].length)];
        int[] order = ORDERS[r.nextInt(ORDERS.length)];
        boolean reset = r.nextInt(3) > 0;
        int steps = length(ch, 64), centre = style == CHIP || style == AMBIENT ? 72 : 67, gate = style == AMBIENT ? 220 : style == TRANCE || style == PSYTRANCE ? 60 : style == LOFI ? 170 : 78;
        Random q = new Random(r.nextLong());
        List<Project.Note> out = new ArrayList<>();
        int[] ladder = null, was = null;
        Project.Chord last = null;
        int k = 0;
        for (int s = 0; s < steps; s++) {
            Project.Chord c = Theory.at(ch, s);
            if (c != last) {
                was = Theory.voice(c, was, centre, 3);
                ladder = new int[6];
                for (int i = 0; i < 6; i++) ladder[i] = was[i % 3] + 12 * (i / 3);
                last = c;
                if (reset) k = 0;
            }
            if (s % 64 == 0) k = 0;
            char x = g.charAt(s % g.length());
            float luck = q.nextFloat(), odd = q.nextFloat(), jitter = q.nextFloat();
            if (x == '.' && (f.density < .6f || luck > (f.density - .5f) * 1.2f)) continue;
            int here = order[k++ % order.length];
            float need = s % 16 == 0 ? -1 : s % 4 == 0 ? .02f : s % 2 == 0 ? .16f : .3f;
            if (f.density < need + jitter * .15f) continue;
            if (f.adventure > .4f && luck < (f.adventure - .3f) * .25f) here = (here + 2) % 6;
            Project.Note n = new Project.Note(s * T, Math.max(6, T * gate / 100), ladder[here], Math.round((s % 4 == 0 ? 82 : k % 3 == 0 ? 76 : 62) * (.78f + .25f * f.energy)));
            if (style == CHIP && f.energy > .5f && s % 2 == 0 && odd < .5f) {
                // Very fast chord flicker, the old one-voice trick.
                n.len = T / 2;
                Project.Note m = n.copy();
                m.at += T / 2;
                m.key = ladder[(here + 1) % 6];
                m.vel -= 8;
                out.add(m);
            }
            if (f.adventure > .55f && odd > .95f) { n.roll = 2 + (int) (luck * 3); n.len = T; n.ramp = -40; }
            if (style == AMBIENT && s % 4 != 0) n.chance = 70;
            out.add(n);
        }
        Project.Clip clip = new Project.Clip(steps);
        clip.set(out);
        return tidy(clip, false);
    }

    // ---- textures ----

    private static Project.Clip texture(Random r, Project p, Project.Track t, int scene, int style, Feel f) {
        Project.Chord[] ch = chords(p, scene);
        int steps = length(ch, 64);
        String n = t.patch;
        Project.Clip clip = new Project.Clip(steps);
        List<Project.Note> out = new ArrayList<>();
        int home = 60 + p.key - (p.key > 6 ? 12 : 0), vel = Math.round(56 + 26 * f.energy);
        if (n.equals("Riser") || n.equals("Swarm") || n.equals("Siren")) {
            int from = steps > 64 ? steps - 64 : f.density < .4f ? steps / 2 : 0;
            out.add(new Project.Note(from * T, (steps - from) * T, home, vel));
        } else if (n.equals("Downer") || n.equals("Impact") || n.equals("Gong")) {
            out.add(new Project.Note(0, Math.min(32, steps) * T, home - 12, vel + 8));
            if (f.density > .6f && steps >= 64) { Project.Note m = new Project.Note(steps / 2 * T, 16 * T, home - 12, vel - 12); m.turn = m.of = 2; out.add(m); }
        } else if (n.equals("Laser") || n.equals("Radio")) {
            int hits = 1 + Math.round(f.density * 4);
            for (int i = 0; i < hits; i++) {
                int s = (new int[]{6, 14, 22, 30, 44, 54, 60})[(i * 2 + r.nextInt(2)) % 7];
                Project.Note m = new Project.Note(Math.min(s, steps - 2) * T, 2 * T, nearest(home + 12 + r.nextInt(12), Theory.at(ch, s), p.key, p.scale, true), vel);
                m.chance = 60;
                out.add(m);
            }
        } else if (n.equals("Wind") || n.equals("Vinyl Dust") || n.equals("Rain") || n.equals("Machine Room") || n.equals("Tape Hiss")) {
            out.add(new Project.Note(0, steps * T, home, vel));
        } else {
            // A sounding texture: two or three far-apart notes of each chord that swell and overlap.
            int[] v = null;
            Project.Chord was = null;
            int open = f.density < .35f ? 2 : 3;
            for (int s = 0; s < steps; s++) {
                Project.Chord c = Theory.at(ch, s);
                if (c == was) continue;
                was = c;
                int hold = c.steps;
                v = Theory.voice(c, v, 72, open);
                for (int i = 0; i < v.length; i++) {
                    int late = i == 0 ? 0 : Math.min(hold / 2, 4 * i + (r.nextInt(2) * 2));
                    out.add(new Project.Note((s + late) * T, Math.min((hold - late) * T + T, (steps - s - late) * T), v[i] - (i == 0 ? 12 : 0), vel - i * 7));
                }
            }
        }
        clip.set(out);
        return tidy(clip, false);
    }

    // ---- progressions ----

    /**
     * Chord lines that are known to work. A step is scale degree and size (3 plain, 4 seventh, 5 ninth), /n its length in steps where
     * it is not a bar, ^semitones,type a chord from outside the scale (only when the feel is adventurous).
     */
    private static final String[][] DARK = {
        {"13/64", "13/48 73/16", "13/32 63/32", "14/32 44/32", "^0,11/32 ^3,11/32", "^0,8/48 ^10,8/16", "13/32 ^1,0/32"},
        {"13/32 63/32", "13 13 63 73", "13/32 43 53", "13/32 73 63", "13/32 63 ^1,0", "13 ^8,7 ^5,1 ^7,0"},
        {"13/64", "13/32 63/32", "13/48 73/16", "13/48 ^1,0/16", "13/32 ^6,4/32"},
        {"13 63 33 73", "63 73 13 13", "13 73 63 73", "13 43 63 53", "63 33 73 13", "13 63 43 ^7,0", "13 ^5,0 63 73", "13/32 33/32 73/32 43/32"},
        {"13/32 63/32", "13 63 33 73", "13/32 43 53", "14/32 64 54", "13 43 13 ^7,0", "13/32 ^8,7 ^7,24"},
        {"13/64", "13/48 73/16", "13/32 33/32", "13/32 ^10,8/32"},
        {"14 44 14 54", "14 64 74 54", "14 74 64 74", "44 54 14 14", "14/32 44/32", "15 45 ^8,7 ^7,24", "^0,11 ^10,11 ^8,7 ^7,24"},
        {"15/32 45/32", "15 64 45 54", "45 15 64 54", "15/32 64 74", "^0,11/32 ^5,19/32", "15 ^10,11 ^8,10 ^7,24", "^0,11/32 ^3,11/32"},
        {"13 63 33 73", "63 73 13 13", "13 73 63 73", "63 73 53 13", "13 33 73 43", "43 63 13 73", "13 63 ^5,0 73", "13/32 63/32 33/32 73/32"},
        {"14/32 64/32", "14 64 34 74", "15/32 44/32", "64/32 74 14", "14 54 64 44", "15/32 ^8,22/32", "^0,11/32 ^8,10 ^10,14"},
        {"14/32 64/32", "15/32 45/32", "14/32 34 74", "64/32 54/32", "^0,11/32 ^3,11/32", "^0,16/32 ^10,16/32"},
        {"14 64 34 74", "64 34 74 14", "15 54 64 44", "13 73 43 64", "13 ^3,7 ^8,22 ^5,15", "64 ^10,14 14 ^5,0", "14 ^2,17 ^7,26 13", "15/32 64/32 34/32 ^5,19/32"},
        {"15/64 64/64", "15/32 34/32", "64/32 34/32 14/32 54/32", "15/32 45/32", "^0,11/32 ^8,22/32", "14/32 ^10,10/32"},
        {"13 63 33 73", "13 73 63 53", "13/32 63 73", "63 73 13 13", "13 63 43 ^7,0"},
        {"14 64 44 54", "15/32 64 74", "14 74 64 54", "44/32 14/32", "15 ^8,10 45 ^7,24", "15/32 ^5,19/32"},
        {"13/64", "13/32 63 73", "13/32 73/32", "13/48 63/16", "13/32 ^10,0 ^8,0", "13/32 ^5,0/32"},
        {"15 45 74 34", "64 54 14 14", "15 64 44 54", "45 74 34 64", "44 54 14/32", "^2,17 ^7,26 ^0,11/32", "15 ^10,11/8 ^3,25/8 ^8,10 ^7,24", "45 ^10,19 ^3,10 ^0,9"},
        {"13 63 33 73", "13 73 63 53", "63 73 13 13", "13 43 73 33", "13 63 43 ^7,0", "13/8 73/8 63 73 13"},
        {"13/32 63/32 33/32 73/32", "13 63 43 53", "13/32 43/32 63/32 53/32", "13 53 63 33", "13/32 ^8,0 ^3,0/16", "13/32 ^6,1/32", "13 63 ^5,0 ^7,0"},
        {"13/32 63/32", "13/32 63 53", "13 73 63 53", "13/64", "13/32 ^1,0/32", "13 63 43 ^7,0"},
        {"15/32 45/32", "15 45 74 34", "64 74 14 14", "15/32 64 54", "45 54 15/32", "^0,11 ^5,19 ^10,10 ^3,10", "15 ^3,25 ^8,10 ^7,24"},
        {"13/64", "13/48 73/16", "13/32 63/32", "13/48 ^1,0/16", "13/32 23/32"}};
    /** For bright scales: 0 pop and dance, 1 soul and jazz, 2 dreamy. */
    private static final String[][] BRIGHT = {
        {"13 53 63 43", "63 43 13 53", "43 53 63 13", "13 63 43 53", "13 33 43 53", "43 13 53 63", "13 53 43 ^5,1", "13 ^8,0 ^10,0 13"},
        {"24 54 14 64", "14 64 24 54", "45 34 24 14", "44 54 34 64", "15/32 45/32", "15 ^10,19 45 ^5,15", "45 ^5,15 34 ^9,9", "24 ^1,9 15/32"},
        {"15/32 44/32", "44/32 14/32", "14 34 44 44", "44 53 63 34", "13/32 ^10,7/32", "44/32 ^5,15/16 14/16", "14/32 ^3,7/16 ^8,7/16"}};
    private static final int[] MOOD = {0, 0, 0, 0, 1, 0, 1, 1, 0, 2, 1, 2, 2, 0, 1, 0, 1, 0, 0, 0, 1, 0};

    static Project.Chord[] progression(Random r, int style, int key, int scale, float adventure) {
        String[] pool = Theory.dark(scale) ? DARK[style] : BRIGHT[MOOD[style]];
        boolean outside = r.nextFloat() < adventure * 1.1f && adventure > .12f;
        List<String> fit = new ArrayList<>();
        for (String s : pool) if (s.indexOf('^') >= 0 == outside) fit.add(s);
        return read(fit.get(r.nextInt(fit.size())), key, scale, adventure);
    }

    private static Project.Chord[] read(String line, int key, int scale, float adventure) {
        String[] parts = line.split(" ");
        Project.Chord[] out = new Project.Chord[parts.length];
        for (int i = 0; i < parts.length; i++) {
            String s = parts[i];
            int cut = s.indexOf('/'), steps = cut < 0 ? 16 : Integer.parseInt(s.substring(cut + 1));
            if (cut >= 0) s = s.substring(0, cut);
            if (s.charAt(0) == '^') {
                int comma = s.indexOf(',');
                out[i] = new Project.Chord(Theory.mod(key + Integer.parseInt(s.substring(1, comma)), 12), Integer.parseInt(s.substring(comma + 1)), steps);
                continue;
            }
            int degree = s.charAt(0) - '1', size = s.charAt(1) - '0';
            Project.Chord c = Theory.diatonic(degree, size, key, scale, steps);
            // Plain diminished chords sound like a mistake to most ears: use a neighbour a third away, which shares two notes.
            for (int k = 0; k < 4 && sour(c.type); k++) c = Theory.diatonic(degree + (new int[]{-2, 2, -4, 4})[k], size, key, scale, steps);
            if (sour(c.type)) c = new Project.Chord(key, Theory.POWER, steps);
            out[i] = c;
        }
        return out;
    }

    private static boolean sour(int type) { return type == Theory.DIM || type == Theory.AUG || type == Theory.DIM7 || type == Theory.HALF_DIM
                || type == Theory.FLAT5 || type == Theory.SUS2_FLAT5; }

    // ---- shared helpers ----

    static Project.Chord[] chords(Project p, int scene) {
        Project.Chord[] c = p.scenes[scene].chords;
        return Theory.total(c) > 0 ? c : new Project.Chord[]{Theory.diatonic(0, 3, p.key, p.scale, 64)};
    }

    private static int distinct(Project.Chord[] c) {
        int n = 1;
        for (int i = 1; i < c.length; i++) if (c[i].root != c[0].root || c[i].type != c[0].type) n++;
        return n;
    }

    /** Clip length that covers the chords a whole number of times and at least so many steps. */
    private static int length(Project.Chord[] c, int least) {
        int total = Theory.total(c), n = total;
        while (n < least && n + total <= Project.MAX_STEPS) n += total;
        return Math.min(Project.MAX_STEPS, n);
    }

    private static Project.Chord nextChord(Project.Chord[] c, int step) {
        Project.Chord now = Theory.at(c, step);
        for (int s = step + 1; s < step + 129; s++) if (Theory.at(c, s) != now) return Theory.at(c, s);
        return now;
    }

    /** Keeps every number legal, drops doubles, and closes a hat that would sit on an open one. */
    static Project.Clip tidy(Project.Clip c, boolean drums) {
        List<Project.Note> l = new ArrayList<>();
        Project.Note[] a = c.notes.clone();
        Arrays.sort(a);
        for (Project.Note n : a) {
            if (n.at < 0 || n.at >= c.steps * T) continue;
            n.vel = Project.range(n.vel, 1, 100);
            n.key = Project.range(n.key, 0, drums ? 7 : 127);
            n.len = Project.range(n.len, 1, c.steps * T - n.at);
            Project.Note same = null;
            for (int k = l.size() - 1; k >= 0 && n.at - l.get(k).at < (drums ? 5 : 1); k--) if (l.get(k).key == n.key && l.get(k).turn == n.turn && l.get(k).of == n.of) same = l.get(k);
            if (same == null) l.add(n);
            else if (n.vel > same.vel) { l.remove(same); l.add(n); }
        }
        c.set(l);
        return c;
    }

    static Project.Clip make(Random r, Project p, int track, int scene, int style, Feel f) {
        Project.Clip c = once(r, p, track, scene, style, f);
        // Very low settings can thin a part down to nothing: then it plays the least it can.
        for (int k = 1; k < 6 && c.notes.length == 0; k++) c = once(r, p, track, scene, style, new Feel(Math.min(1, f.energy + .1f * k), Math.min(1, f.density + .12f * k), f.adventure));
        return c;
    }

    private static Project.Clip once(Random r, Project p, int track, int scene, int style, Feel f) {
        Project.Track t = p.tracks[track];
        style = Project.range(style, 0, STYLES - 1);
        switch (t.role) {
            case Project.DRUMS: {
                Project.Clip c = drums(r, p, t, chords(p, scene), style, f);
                // Chopped-up styles get their edits here, gently unless asked for more.
                if (style == BRAINDANCE && f.energy > .3f) c = mangle(new Random(r.nextLong()), c, .12f + .55f * f.adventure * (.5f + .5f * f.density));
                else if (style == JUNGLE && f.adventure > .3f && f.energy > .4f) c = mangle(new Random(r.nextLong()), c, .1f + .25f * f.adventure);
                return c;
            }
            case Project.BASS: return bass(r, p, t, scene, style, f);
            case Project.CHORDS: return comp(r, p, t, scene, style, f);
            case Project.ARP: return arp(r, p, scene, style, f);
            case Project.TEXTURE: return texture(r, p, t, scene, style, f);
            default: return melody(r, p, t, scene, style, f);
        }
    }

    // ---- acid ----

    /** A line for a 303: mostly the root, octave jumps, accents off the beat and slides into the note that follows. */
    static Project.Clip acid(Random r, Project p, int scene, float density, float slides, float accents, float octaves, int steps) {
        steps = Project.range(steps, 1, Project.MAX_STEPS);
        Project.Chord[] ch = chords(p, scene);
        int unit = Math.min(16, steps);
        int[] pitch = null;
        boolean[] on = null, slide = null, hard = null;
        double top = -1e9;
        for (int tries = 0; tries < 30; tries++) {
            int[] q = new int[unit];
            boolean[] a = new boolean[unit], s = new boolean[unit], h = new boolean[unit];
            int hits = 0, kinds = 0, seen = 0, off = 0, runs = 0;
            for (int i = 0; i < unit; i++) {
                a[i] = i == 0 || r.nextFloat() < density * (i % 4 == 0 ? .85f : i % 4 == 2 ? 1.08f : 1f) + .06f;
                int x = r.nextInt(100);
                q[i] = i == 0 || x < 46 ? 0 : x < 60 ? 1 : x < 72 ? 2 : x < 84 ? 3 : x < 92 ? 4 : 5; // root, third, fifth, seventh, second, fourth
                if (i > 0 && a[i - 1] && r.nextInt(4) == 0) q[i] = q[i - 1];
                if (i > 0 && r.nextFloat() < octaves) q[i] += 10;
                if (!a[i]) continue;
                hits++;
                if ((seen & 1 << q[i]) == 0) { seen |= 1 << q[i]; kinds++; }
                h[i] = r.nextFloat() < accents * (i % 4 == 0 ? .7f : 1.15f);
                if (h[i] && i % 4 != 0) off++;
                s[i] = i > 0 && a[i - 1] && q[i] != q[i - 1] && r.nextFloat() < slides * 1.3f;
                if (s[i] && s[i - 1 < 0 ? 0 : i - 1]) runs++;
            }
            double score = r.nextDouble() - Math.abs(hits - unit * density) * .5 - Math.abs(kinds - (3 + octaves * 3)) * .7 + Math.min(3, off) * .5 - Math.max(0, runs - 1);
            if (score > top) { top = score; pitch = q; on = a; slide = s; hard = h; }
        }
        List<Project.Note> out = new ArrayList<>();
        Project.Note last = null;
        for (int s = 0; s < steps; s++) {
            int i = s % unit, bar = s / unit;
            boolean play = on[i];
            int q = pitch[i];
            // The second bar answers: its end moves.
            if (bar % 2 == 1 && i >= unit - 4) { play = on[(i + 5) % unit] || i == unit - 1; q = pitch[(i + 3) % unit]; }
            if (!play) { last = null; continue; }
            Project.Chord c = Theory.at(ch, s);
            char f = "r357245".charAt(new int[]{0, 1, 2, 3, 4, 5}[q % 10]);
            int note = bassNote(f, c, c, p.key, p.scale, r) + (q >= 10 ? 12 : 0);
            while (note > 52) note -= 12;
            Project.Note n = new Project.Note(s * T, T * 58 / 100, note, hard[i] ? 100 : 66 + r.nextInt(10));
            if (last != null && slide[i] && last.at == n.at - T && last.key != n.key) { n.bend = 1; last.len = T + 3; }
            out.add(n);
            last = n;
        }
        Project.Clip clip = new Project.Clip(steps);
        clip.set(out);
        return tidy(clip, false);
    }

    // ---- changing clips ----

    static boolean isDrums(Project.Clip c) {
        for (Project.Note n : c.notes) if (n.key > 7) return false;
        return c.notes.length > 0;
    }

    /** Spreads hits as evenly as possible over a number of steps, on one pad (or one note), through the whole clip. */
    static Project.Clip euclid(Project.Clip from, int pad, int hits, int steps, int shift) {
        Project.Clip c = from.copy();
        steps = Project.range(steps, 1, Project.MAX_STEPS);
        hits = Project.range(hits, 0, steps);
        List<Project.Note> l = new ArrayList<>();
        int sum = 0, count = 0;
        for (Project.Note n : c.notes) if (n.key == pad) { sum += n.vel; count++; } else l.add(n);
        int vel = count > 0 ? sum / count : 76;
        for (int s = 0; s < c.steps; s++) {
            int k = Theory.mod(s - shift, steps);
            if (k * hits % steps >= hits) continue;
            l.add(new Project.Note(s * T, T / 2, pad, Project.range(vel + (k == 0 ? 14 : k % 4 == 0 ? 4 : -6), 1, 100)));
        }
        c.set(l);
        return c;
    }

    /** A changed copy that is still the same idea. The original stays as it is. */
    static Project.Clip vary(Random r, Project p, int track, int scene, float amount) {
        Project.Clip from = p.tracks[track].clips[scene];
        if (from == null) return null;
        Project.Clip c = from.copy();
        amount = Math.max(0, Math.min(1, amount));
        if (c.notes.length == 0) return c;
        boolean drums = p.tracks[track].drums();
        if (c.steps <= 16) c.resize(c.steps * 2);
        if (drums) varyDrums(r, c, pads(p.tracks[track]), amount); else varyTune(r, p, scene, c, amount);
        tidy(c, drums);
        if (sound(c, from)) {
            // Nothing audible happened: the last note takes a step.
            Project.Note n = c.notes[c.notes.length - 1];
            int to = drums ? n.key : walk(n.key, 1, Theory.at(chords(p, scene), n.at / T), p.key, p.scale);
            if (!drums && (n.key > 52 || to <= 52)) n.key = to; else n.vel = n.vel > 55 ? n.vel - 20 : n.vel + 20;
            tidy(c, drums);
        }
        return c;
    }

    /** Would two clips sound alike? */
    private static boolean sound(Project.Clip a, Project.Clip b) {
        for (int i = 0; i < a.notes.length; i++) {
            if (b.notes.length == 0) return false;
            Project.Note x = a.notes[i], y = b.notes[i % b.notes.length];
            if (x.at % (b.steps * T) != y.at || x.key != y.key || x.vel != y.vel || x.roll != y.roll || x.of != y.of || x.turn != y.turn || x.len != y.len) return false;
        }
        return b.notes.length > 0 && a.notes.length % b.notes.length == 0;
    }

    private static void varyDrums(Random r, Project.Clip c, int[] pad, float amount) {
        List<Project.Note> l = new ArrayList<>(Arrays.asList(c.notes));
        int changes = 2 + Math.round(amount * c.steps / 4f);
        for (int k = 0, guard = 0; k < changes && guard < changes * 6; guard++) {
            Project.Note n = l.get(r.nextInt(l.size()));
            int s = n.at / T;
            boolean backbone = (n.key == pad[0] || n.key == pad[1] || n.key == pad[2]) && n.vel > 72 && s % 4 == 0;
            if (backbone && !(amount > .7f && r.nextInt(6) == 0 && s % 16 != 0)) continue;
            k++;
            switch (r.nextInt(6)) {
                case 0: if (l.size() > 4) l.remove(n); break;
                case 1: case 2: { // a quiet echo of the hit a little later
                    Project.Note m = n.copy();
                    m.at += (n.key == pad[3] ? 1 : 2 + r.nextInt(2)) * T;
                    m.vel = Math.max(24, n.vel * 6 / 10);
                    if (m.at < c.steps * T && !taken(l, m)) l.add(m);
                    break;
                }
                case 3: { // moves by a sixteenth
                    Project.Note m = n.copy();
                    m.at += r.nextBoolean() ? T : -T;
                    if (m.at >= 0 && m.at < c.steps * T && !taken(l, m)) { l.remove(n); l.add(m); }
                    break;
                }
                case 4: if (n.key != pad[0]) { n.roll = r.nextInt(3) == 0 ? 3 : 2; n.ramp = r.nextBoolean() ? 40 : -40; n.len = T; } break;
                default: n.of = 2; n.turn = 1 + r.nextInt(2);
            }
        }
        // The end of the clip always says something new.
        int s = c.steps - 1 - r.nextInt(3);
        Project.Note m = new Project.Note(s * T, T / 2, pad[r.nextInt(3) == 0 ? 3 : 1], 58);
        if (!taken(l, m)) l.add(m); else l.get(l.size() - 1).vel = Math.max(20, l.get(l.size() - 1).vel - 12);
        c.set(l);
    }

    private static boolean taken(List<Project.Note> l, Project.Note m) {
        for (Project.Note n : l) if (n.key == m.key && Math.abs(n.at - m.at) < T / 2) return true;
        return false;
    }

    private static void varyTune(Random r, Project p, int scene, Project.Clip c, float amount) {
        Project.Chord[] ch = chords(p, scene);
        List<Project.Note> l = new ArrayList<>(Arrays.asList(c.notes));
        float speed = Project.SPEEDS[c.speed];
        double sum = 0;
        for (Project.Note n : l) sum += n.key;
        double mean = sum / l.size();
        boolean low = mean < 51;
        int half = c.steps * T / 2, changed = 0;
        for (Project.Note n : new ArrayList<>(l)) {
            boolean late = n.at >= half, strong = n.at % (4 * T) < 3;
            float odds = amount * (late ? .55f : .22f) * (strong ? .5f : 1);
            if (r.nextFloat() > odds) continue;
            Project.Chord h = Theory.at(ch, (int) (n.at / (float) T / speed));
            int stack = 0;
            for (Project.Note o : l) if (Math.abs(o.at - n.at) < 8) stack++;
            changed++;
            int x = r.nextInt(5);
            if (stack > 1) { if (x < 3) n.vel = Project.range(n.vel + r.nextInt(25) - 12, 20, 100); else n.len = Math.max(8, n.len / 2); continue; }
            if (x == 0 && l.size() > 5 && !strong) l.remove(n);
            else if (x < 3) {
                int to = strong ? nearest(n.key + (r.nextBoolean() ? 3 : -3), h, p.key, p.scale, true) : walk(n.key, r.nextBoolean() ? 1 : -1, h, p.key, p.scale);
                if (!low || to >= 28 && to <= 52) n.key = to;
            } else if (x == 3 && n.len >= 2 * T) { // splits a long note
                Project.Note m = n.copy();
                m.at += n.len / 2;
                m.len = n.len / 2;
                n.len -= m.len;
                m.vel = Math.max(20, n.vel - 14);
                m.bend = 0;
                l.add(m);
            } else if (low ? n.key + 12 <= 52 : n.key < mean) n.key += 12;
            else n.vel = Math.min(100, n.vel + 12);
        }
        if (changed == 0) {
            Project.Note n = l.get(l.size() - 1);
            Project.Chord h = Theory.at(ch, (int) (n.at / (float) T / speed));
            int to = walk(n.key, n.key > mean ? -1 : 1, h, p.key, p.scale);
            if (!low || to >= 28 && to <= 52) n.key = to; else n.vel = Math.max(20, n.vel - 15);
        }
        c.set(l);
    }

    /** The same clip with a fill at its end. The kind of fill comes from the project's style. */
    static Project.Clip fill(Random r, Project p, int track, int scene) {
        Project.Track t = p.tracks[track];
        Project.Clip from = t.clips[scene];
        if (from == null) return null;
        Project.Clip c = from.copy();
        int style = Project.range(p.style, 0, STYLES - 1);
        if (!t.drums()) {
            // Tunes run up or down the chord into the repeat.
            if (c.notes.length == 0 || c.steps < 8) return c;
            Project.Chord h = Theory.at(chords(p, scene), c.steps - 1);
            boolean low = t.role == Project.BASS;
            List<Project.Note> l = new ArrayList<>();
            int from4 = (c.steps - 4) * T, key = 0;
            for (Project.Note n : c.notes) { if (n.at < from4) { if (n.at + n.len > from4) n.len = from4 - n.at; l.add(n); } key = n.key; }
            if (t.role == Project.CHORDS || t.role == Project.TEXTURE) return c;
            boolean up = r.nextBoolean();
            for (int i = 0; i < 4; i++) {
                int k = walk(key, (up ? i : -i) * (low ? 1 : 2), h, p.key, p.scale);
                if (i % 2 == 0) k = nearest(k, h, p.key, p.scale, true);
                while (k > (low ? 52 : 98)) k -= 12;
                while (k < 28) k += 12;
                l.add(new Project.Note(from4 + i * T, T * 3 / 4, k, 66 + i * 8));
            }
            c.set(l);
            return tidy(c, false);
        }
        int[] pad = pads(t);
        int size = c.steps >= 32 && r.nextInt(3) == 0 ? 8 : Math.min(4, c.steps), s0 = c.steps - size;
        List<Project.Note> l = new ArrayList<>();
        boolean four = fourFloor(style);
        for (Project.Note n : c.notes) if (n.at < s0 * T - 4 || n.key == pad[3] && r.nextInt(3) > 0) l.add(n);
        switch (style) {
            case TRANCE: case HARDCORE: case PSYTRANCE: case HOUSE: { // snare roll that doubles
                for (int i = 0; i < size; i++) {
                    Project.Note n = new Project.Note((s0 + i) * T, T, i % 2 == 0 && pad[2] >= 0 ? pad[2] : pad[1], 46 + i * 50 / size);
                    if (i >= size / 2) { n.roll = 2; n.ramp = 30; }
                    if (i == size - 1 && style != HOUSE) { n.roll = 4; n.ramp = 40; }
                    l.add(n);
                }
                if (style != HOUSE) l.add(new Project.Note(s0 * T, T / 2, pad[0], 92));
                break;
            }
            case SYNTHWAVE: case ELECTRO: case CINEMATIC: case CHIP: case INDUSTRIAL: { // toms falling
                int tom = pad[5] >= 0 ? pad[5] : pad[1];
                int[] drop = {4, 2, 0, -2, -3, -5, -7, -9};
                for (int i = 0; i < size; i++) {
                    if (size == 8 && (i == 1 || i == 4)) continue;
                    Project.Note n = new Project.Note((s0 + i) * T, T, tom, 74 + i * 22 / size);
                    n.bend = drop[i * 8 / size];
                    if (i == size - 2 && r.nextBoolean()) n.roll = 2;
                    l.add(n);
                }
                l.add(new Project.Note(s0 * T, T / 2, pad[0], 92));
                l.add(new Project.Note((c.steps - 1) * T, T / 2, pad[1], 92));
                break;
            }
            case TRAP: case PHONK: case DUBSTEP: { // hats run, snare answers
                int[] rolls = {2, 3, 4, 6};
                for (int i = 0; i < size; i++) {
                    Project.Note n = new Project.Note((s0 + i) * T, T, pad[3], 60 + i * 30 / size);
                    n.roll = rolls[Math.min(3, i * 4 / size)];
                    n.ramp = 40;
                    n.bend = i * 3 / Math.max(1, size / 2);
                    l.add(n);
                }
                l.add(new Project.Note(s0 * T, T / 2, pad[0], 95));
                l.add(new Project.Note((c.steps - 2) * T, T / 2, pad[2], 84));
                l.add(new Project.Note((c.steps - 1) * T, T, pad[1], 96));
                l.get(l.size() - 1).roll = style == DUBSTEP ? 3 : 2;
                break;
            }
            case DNB: case JUNGLE: case BRAINDANCE: { // the break trips over itself
                int[][] cuts = {{0, 0, 1, 1}, {1, 0, 1, 1}, {0, 1, 0, 1}, {1, 1, 0, 1}};
                int[] cut = cuts[r.nextInt(cuts.length)];
                for (int i = 0; i < size; i++) {
                    Project.Note n = new Project.Note((s0 + i) * T, T, pad[cut[i % 4]], 72 + i * 26 / size);
                    if (i == size - 2) { n.roll = 4; n.ramp = -40; }
                    if (style == BRAINDANCE && i == size - 1) { n.roll = 8; n.ramp = 70; n.bend = 5; }
                    l.add(n);
                }
                break;
            }
            case LOFI: case DEEP: case AMAPIANO: case GARAGE: case AMBIENT: { // a light hand
                int hand = pad[5] >= 0 ? pad[5] : pad[1];
                int[] at = {0, 2, 3, 5, 6, 7};
                for (int i : at) if (i < size) l.add(new Project.Note((s0 + i) * T + (i % 2) * 3, T / 2, i % 3 == 2 ? pad[1] : hand, 40 + i * 28 / size));
                if (style != AMBIENT) l.add(new Project.Note((c.steps - 1) * T, T / 2, pad[1], 70));
                l.add(new Project.Note(s0 * T, T / 2, pad[0], style == AMBIENT ? 60 : 88));
                break;
            }
            default: { // techno and acid: the kick steps out, the clap and open hat call it back
                for (int i = size == 8 ? 2 : 0; i < size; i++) {
                    if (i % 4 == 1) continue;
                    l.add(new Project.Note((s0 + i) * T, T / 2, i % 2 == 0 && pad[4] >= 0 ? pad[4] : pad[2], 62 + i * 30 / size));
                }
                Project.Note n = new Project.Note((c.steps - 1) * T, T, pad[2], 92);
                n.roll = 3;
                n.ramp = 40;
                l.add(n);
                if (size == 8) l.add(new Project.Note(s0 * T, T / 2, pad[0], 95));
            }
        }
        c.set(l);
        return tidy(c, true);
    }

    // ---- the drill button ----

    /**
     * Cuts a clip into slices and puts it back together: moved slices, ratchets, retriggers with falling or rising pitch, holes, odd
     * lengths. The first beat of a bar and most backbeats stay, so it still moves the body.
     */
    static Project.Clip mangle(Random r, Project.Clip from, float amount) {
        amount = Math.max(0, Math.min(1, amount));
        Project.Clip c = from.copy();
        if (amount < .01f || c.notes.length == 0) return c;
        boolean drums = isDrums(c);
        if (c.steps < 32 && amount > .25f) c.resize(c.steps * 2);
        if (c.steps <= 32 && amount > .6f) c.resize(c.steps * 2);
        int steps = c.steps, beats = (steps + 3) / 4;
        // 1: reorder. Slices of half a beat to a beat come from elsewhere in the clip; anchors keep their place.
        List<Project.Note> l = new ArrayList<>();
        for (int b = 0; b < beats; b++) {
            boolean one = b % 4 == 0, back = b % 2 == 1;
            float odds = amount * (one ? .12f : back ? .28f : .62f);
            boolean whole = r.nextInt(3) > 0;
            for (int h = 0; h < 2; h++) {
                int to = b * 4 + h * 2, src = to;
                if (r.nextFloat() < odds || h == 1 && !one && r.nextFloat() < amount * .3f) src = whole ? r.nextInt(beats) * 4 + h * 2 : r.nextInt(beats * 2) * 2;
                if (!drums && src != to) src = to / 16 * 16 + src % 16; // tunes stay inside their bar, and so on their chord
                if (src >= steps) src = to;
                for (Project.Note n : c.notes) {
                    if (n.at < src * T - 2 || n.at >= (src + 2) * T - 2) continue;
                    Project.Note m = n.copy();
                    m.at = Math.max(0, n.at + (to - src) * T);
                    if (src != to) { m.of = m.turn = 1; if (m.len > 2 * T) m.len = 2 * T; }
                    l.add(m);
                }
            }
        }
        // Runs of quiet sixteenths fill the gaps, so the cuts have something to cut.
        if (drums && amount > .35f) {
            int[] count = new int[8];
            int busy = 0;
            for (Project.Note n : l) { count[n.key]++; if (count[n.key] > count[busy]) busy = n.key; }
            boolean[] full = new boolean[steps];
            for (Project.Note n : l) if (n.key == busy && n.at / T < steps) full[n.at / T] = true;
            for (int s = 0; s < steps && count[busy] > steps / 4; s++) if (!full[s] && r.nextFloat() < (amount - .3f) * .8f) l.add(new Project.Note(s * T, T / 2, busy, 34 + r.nextInt(24)));
        }
        // 2: holes and retriggers, on whole beats or halves.
        int kinds = drums ? 5 : 4;
        for (int h = 0; h < beats * 2; h++) {
            int s = h * 2, place = s % 16;
            if (s + 2 > steps || place == 0) continue;
            boolean snare = place == 4 || place == 12, bar4 = s % 64 >= 56;
            float odds = amount * amount * (snare ? .2f : bar4 ? .85f : place >= 12 ? .66f : .42f);
            if (r.nextFloat() > odds) continue;
            int size = amount > .5f && s + 4 <= steps && !snare && r.nextInt(3) == 0 ? 4 : 2;
            Project.Note seed = null;
            for (Project.Note n : l) if (n.at >= s * T - 2 && n.at < (s + size) * T && (seed == null || n.vel > seed.vel)) seed = n;
            if (seed == null) for (Project.Note n : l) if (n.at < s * T && (seed == null || n.at > seed.at)) seed = n;
            if (seed == null) continue;
            int kind = r.nextInt(kinds);
            for (int i = l.size() - 1; i >= 0; i--) {
                Project.Note n = l.get(i);
                if (n.at >= s * T - 2 && n.at < (s + size) * T - 2) l.remove(i);
                else if (!drums && n.at < s * T && n.at + n.len > s * T) n.len = Math.max(1, s * T - n.at);
            }
            int ticks = size * T;
            if (kind == 0) { // hole, with a slam on its last sixteenth
                Project.Note n = seed.copy();
                n.at = s * T + ticks - T;
                n.len = T;
                n.vel = 96;
                n.roll = 1;
                l.add(n);
            } else if (kind == 1) { // one hit torn into a buzz
                int[] rolls = {4, 6, 8, 12, 16};
                for (int k = 0; k < size; k++) {
                    Project.Note n = seed.copy();
                    n.at = (s + k) * T;
                    n.len = T;
                    n.roll = rolls[Math.min(4, (k * 2 / size) + r.nextInt(1 + Math.round(amount * 3)))];
                    n.ramp = k % 2 == 0 ? -70 : 80;
                    n.vel = 70 + k * 20 / size;
                    if (drums) n.bend = Project.range(seed.bend + (k - size / 2) * 3, -24, 24);
                    l.add(n);
                }
            } else { // machine gun with a pitch that falls, rises or steps
                int[] gaps = {12, 8, 6, 16, 9};
                int gap = gaps[r.nextInt(amount > .6f ? 5 : 3)], count = ticks / gap, way = r.nextBoolean() ? -1 : 1, by = 1 + r.nextInt(3);
                boolean faster = kind == 3 && gap >= 8;
                int at = s * T;
                for (int k = 0; at < s * T + ticks && k < 24; k++) {
                    Project.Note n = seed.copy();
                    n.at = at;
                    int g = faster ? Math.max(3, gap - k) : gap;
                    n.len = Math.max(2, Math.min(g, s * T + ticks - at));
                    n.roll = 1;
                    n.chance = 100;
                    n.of = n.turn = 1;
                    n.vel = Project.range(way < 0 ? 98 - k * 50 / Math.max(1, count) : 52 + k * 46 / Math.max(1, count), 20, 100);
                    if (drums) n.bend = Project.range(way * by * k, -24, 24);
                    else { n.bend = 0; if (k % 4 == 3) n.key += n.key + 12 <= 52 || n.key > 52 && n.key < 84 ? 12 : 0; }
                    l.add(n);
                    at += g;
                }
            }
        }
        // 3: small ratchets, ghosts and pitch flicks on what is left.
        for (Project.Note n : l) {
            float x = r.nextFloat();
            if (n.roll > 1 || n.len < T / 3) continue;
            boolean strong = n.at % (8 * T) == 0;
            if (!strong && x < amount * (.06f + .2f * amount)) {
                int[] rolls = {2, 2, 3, 4, 3, 6, 8};
                n.roll = rolls[r.nextInt(2 + Math.round(amount * 5))];
                n.ramp = r.nextInt(3) * 50 - 50;
                n.len = Math.max(n.len, T);
            } else if (x > 1 - amount * .1f && drums) n.bend = Project.range(n.bend + (r.nextInt(5) - 2) * 3, -24, 24);
            else if (!strong && x > .5f && x < .5f + amount * .1f) n.chance = 60;
        }
        // Every bar keeps its one.
        for (int s = 0; s < steps; s += 16) {
            boolean there = false;
            for (Project.Note n : l) there |= n.at >= s * T - 2 && n.at < s * T + 6;
            Project.Note first = null;
            for (Project.Note n : from.notes) if (first == null || n.at % (16 * T) < first.at % (16 * T)) first = n;
            if (!there && first != null) { Project.Note n = first.copy(); n.at = s * T; n.vel = 95; n.chance = 100; n.of = n.turn = 1; l.add(n); }
        }
        // 4: odd lengths, only when really asked for: the loop loses an eighth or a beat and trips forward.
        if (amount > .82f && steps >= 32 && r.nextInt(5) < 2) steps -= r.nextInt(3) == 0 ? 4 : 2;
        c.steps = steps;
        c.set(l);
        return tidy(c, drums);
    }
}
