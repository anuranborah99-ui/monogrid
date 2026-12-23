package app.monogrid;

/** Kit names, colours, starting mixes and demo beats. */
final class Kits {
    static final int TECHNO = 0, DUBSTEP = 1, INDUSTRIAL = 2, SYNTHWAVE = 3, TRAP = 4, COUNT = 5;

    static final String[] NAMES = {"TECHNO", "DUBSTEP", "INDUSTRIAL", "SYNTHWAVE", "TRAP"};
    static final int[] COLORS = {0xFF63CCFF, 0xFF9BFF70, 0xFFFF9430, 0xFFFF7ADB, 0xFFF3EFE2};
    static final int[] BPM = {132, 140, 122, 104, 146};

    static final String[][] CODES = {
        {"BD", "RM", "CP", "CH", "OH", "RD", "ST", "BL"},
        {"BD", "SN", "CH", "OH", "SB", "WB", "GR", "ZP"},
        {"BD", "SN", "HS", "SM", "AN", "PI", "GD", "SL"},
        {"BD", "SN", "CP", "CH", "OH", "TM", "BS", "ST"},
        {"BD", "88", "SN", "CP", "CH", "OH", "RS", "BE"}};

    static final String[][] SOUNDS = {
        {"KICK", "RUMBLE", "CLAP", "HAT", "OPEN HAT", "RIDE", "STAB", "BLIP"},
        {"KICK", "SNARE", "HAT", "OPEN HAT", "SUB", "WOBBLE", "GROWL", "ZAP"},
        {"KICK", "SNARE", "HISS", "STEAM", "ANVIL", "PIPE", "GRIND", "SLAM"},
        {"KICK", "SNARE", "CLAP", "HAT", "OPEN HAT", "TOM", "BASS", "STAB"},
        {"KICK", "808", "SNARE", "CLAP", "HAT", "OPEN HAT", "RIM", "BELL"}};

    /** Closed hat track per kit; it cuts off the open hat on the next track. */
    static final int[] CLOSED_HAT = {3, 2, 2, 3, 4};

    /** Per track: volume, pan, delay send, reverb send. */
    private static final float[][][] MIX = {
        {{.78f, .5f, 0, 0}, {.52f, .5f, 0, .06f}, {.72f, .5f, .08f, .22f}, {.66f, .56f, 0, .04f},
         {.66f, .42f, 0, .06f}, {.50f, .64f, 0, .08f}, {.64f, .42f, .42f, .30f}, {.52f, .66f, .35f, .2f}},
        {{.78f, .5f, 0, 0}, {.82f, .5f, 0, .20f}, {.60f, .59f, 0, .03f}, {.54f, .40f, 0, .08f},
         {.58f, .5f, 0, 0}, {.56f, .5f, 0, .05f}, {.52f, .5f, .10f, .10f}, {.48f, .36f, .40f, .30f}},
        {{.74f, .5f, 0, .03f}, {.74f, .5f, .05f, .18f}, {.66f, .60f, 0, .04f}, {.54f, .36f, .1f, .15f},
         {.52f, .68f, .25f, .35f}, {.52f, .32f, .2f, .28f}, {.44f, .5f, 0, .04f}, {.58f, .5f, .1f, .45f}},
        {{.78f, .5f, 0, .02f}, {.80f, .5f, 0, .28f}, {.62f, .5f, .06f, .3f}, {.62f, .58f, 0, .04f},
         {.56f, .42f, 0, .08f}, {.62f, .36f, .05f, .3f}, {.60f, .5f, 0, 0}, {.54f, .5f, .35f, .4f}},
        {{.70f, .5f, 0, 0}, {.72f, .5f, 0, 0}, {.76f, .5f, 0, .14f}, {.70f, .5f, 0, .2f},
         {.64f, .57f, 0, .02f}, {.56f, .42f, 0, .06f}, {.58f, .68f, .25f, .15f}, {.52f, .38f, .38f, .35f}}};

    /** Master: volume, swing, filter, drive, duck, delay time, feedback, reverb size. */
    private static final float[][] MASTER = {
        {.8f, 0, .5f, .08f, .55f, .6f, .45f, .55f}, {.8f, 0, .5f, .08f, .45f, .6f, .35f, .45f},
        {.8f, 0, .5f, .12f, .45f, .4f, .4f, .65f}, {.8f, 0, .5f, .06f, .40f, .6f, .4f, .6f},
        {.8f, .1f, .5f, .10f, .20f, .4f, .4f, .5f}};

    /**
     * Demo beats, patterns A and B. Per line one track: '.' rest, 'o' soft, 'x' normal, 'X' accent,
     * '2'-'4' a roll. A line shorter than the pattern repeats.
     */
    private static final String[][][] BEATS = {
        {{"X...X...X...X...", "..x...x...x...x.", "....x.......x...", "x.o.x.o.x.o.x.oo", "..x...x...x...x.",
          "................", "...x..x....x....", "................"},
         {"X...X...X...X...X...X...X...X.x.", "..xx..xx..xx..xx", "....x.......x..o", "x.o.x.o.x.2.x.oo",
          "..x...x...x...x.", "x.x.x.x.x.x.x.x.", "...x..x....x....x..x..x...x...x.", "......o..o....o......o..o..o.o.."}},
        {{"X.....x...x.....X..x......x.....", "........X.......", "x.x.x.x.x.x.x.3.", "..............x.",
          "x.....x.........x..x............", "x...........x...", "......x.............x.....x.....", "................"},
         {"X..X..x...x..x..", "........X......o", "x.xxx.x.x.xxx.4.", "......x.........", "x..x......x.....",
          "x.......x.......", "......x.....x.x.", "..............................x."}},
        {{"X..xX...X..xX...", "....X.......X..o", "x.xxx.xxx.xxx.xx", "..............x.", "..x.......x.....",
          "......x..x......", "x.xx.x.xx.xx.x.x", "................"},
         {"X.x.X..xX.x.X.xx", "....X..o....X.2.", "xxxxxxxxxxxxxxxx", "......x.......x.", "..x..x....x..x..",
          "x..x..x..x..x...", "xx.x.xxxx.x.xx.x", "X..............................."}},
        {{"X...X...X...X...", "....X.......X...", "................", "x.xox.xox.xox.xo", "..............x.",
          "................", "x.xxx.xxx.xxx.xx", "x.....x.....x...x.....x........."},
         {"X...X...X...X.x.", "....X.......X...", "............x...", "x.xox.xox.xox.xo", "..x...x...x...x.",
          "..........................x.x.xx", "x.xxx.xxx.xxx.xx", "x..x..x...x.x...x..x..x...x....."}},
        {{"X......x..x.....X.........x..x..", "X......x..x.....X.........x.....", "................",
          "........X.......", "x.x.x.x.x.3.x.x.x.x.x.4.x.xx3.2.", "..............x.................",
          "...o......o.....", "x.....x.....x...x.....x........."},
         {"X..x...x..x...x.", "X..x......x...x.", "........x......2", "........X.......",
          "x.xxx.3.x.xxx.4.x.xxx.2.4.x.3.4.", "......x.........", "..o..o....o..o..", "x..x..x...x.x...x..x..x...x....."}}};

    /** Demo note offsets: {kit, pattern, track, then one semitone offset per step from step 1, repeating}. */
    private static final int[][] TUNES = {
        {0, 0, 6, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -2, 0, 0, 0, 0},
        {0, 1, 6, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -2, 0, 0, 0, 0, 3, 3, 3, 3, 3, 3, 3, 3, 5, 5, 5, 5, 3, 3, 3, 3},
        {0, 1, 7, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 0, 0, 0, 0, 7, 0, 0, 0, 0, 0, 0, 10, 0, 0, 7, 0, 0, 3, 0, 0, 0, 0},
        {1, 0, 5, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 3, 3, 3},
        {1, 0, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        {1, 1, 5, 0, 0, 0, 0, 0, 0, 0, 0, -2, -2, -2, -2, -2, -2, -2, -2},
        {2, 0, 6, 0, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 0, 0, 3, 0, 1},
        {2, 1, 6, 0, 0, 0, 1, 0, 0, 3, 0, 0, 0, 1, 0, 0, 5, 0, 3},
        {3, 0, 6, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -4, -4, -4, -4, -4, -4, -4, -4, -2, -2, -2, -2, -2, -2, -2, -2},
        {3, 0, 7, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 3, 3, 3, -4, -4, -4, -4, -4, -4, -4, -4, -2, -2, -2, -2, -2, -2, -2, -2},
        {3, 1, 6, 0, 0, 0, 0, 0, 0, 0, 0, 3, 3, 3, 3, 3, 3, 3, 3, -4, -4, -4, -4, -4, -4, -4, -4, -2, -2, -2, -2, -2, -2, -2, -2},
        {3, 1, 7, 0, 0, 0, 3, 0, 0, 7, 0, 3, 3, 3, 3, 7, 7, 7, 7, -4, -4, -4, 3, 0, 0, 0, 0, -2, -2, -2, -2, -2, -2, -2, -2},
        {4, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 0, 0, 0, 0, 0, -4, -4, -4, -4, -4, -4, -4, -4, -4, -4, -2, -2, -2, -2, -2, -2},
        {4, 0, 7, 0, 0, 0, 0, 0, 0, 3, 0, 0, 0, 0, 0, 7, 0, 0, 0, 8, 0, 0, 0, 0, 0, 7, 0, 0, 0, 0, 0, 0, 0, 0, 0},
        {4, 1, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 0, 0, 0, 5, 0},
        {4, 1, 7, 0, 0, 0, 3, 0, 0, 7, 0, 0, 0, 8, 0, 7, 0, 0, 0, 12, 0, 0, 10, 0, 0, 8, 0, 0, 0, 7, 0, 3, 0, 0, 0}};

    private Kits() {}

    static void applyMix(Project p, int kit) {
        p.kit = kit;
        for (int t = 0; t < Project.TRACKS; t++) {
            float[] m = MIX[kit][t];
            p.track[t] = new float[]{m[0], .5f, 1f, m[1], .5f, 0f, m[2], m[3]};
            p.mute[t] = p.solo[t] = false;
        }
        p.master = MASTER[kit].clone();
    }

    static float trackDefault(int kit, int t, int param) {
        float[] m = MIX[kit][t];
        return new float[]{m[0], .5f, 1f, m[1], .5f, 0f, m[2], m[3]}[param];
    }

    static float masterDefault(int kit, int param) { return MASTER[kit][param]; }

    static Project blank(int kit) {
        Project p = new Project();
        applyMix(p, kit);
        p.bpm = BPM[kit];
        return p;
    }

    static Project demo(int kit) {
        Project p = blank(kit);
        for (int b = 0; b < BEATS[kit].length; b++) {
            Project.Pattern pt = p.patterns[b];
            pt.length = 16;
            for (String s : BEATS[kit][b]) pt.length = Math.max(pt.length, s.length());
            for (int[] tune : TUNES) if (tune[0] == kit && tune[1] == b) pt.length = Math.max(pt.length, tune.length - 3);
            for (int t = 0; t < Project.TRACKS; t++) {
                String s = BEATS[kit][b][t];
                for (int i = 0; i < pt.length; i++) {
                    char c = s.charAt(i % s.length());
                    if (c == '.') continue;
                    pt.vel[t][i] = (byte) (c == 'X' ? 100 : c == 'o' ? 40 : 75);
                    pt.roll[t][i] = (byte) (c >= '2' && c <= '4' ? c - '0' : 1);
                }
            }
        }
        for (int[] tune : TUNES) {
            if (tune[0] != kit) continue;
            Project.Pattern pt = p.patterns[tune[1]];
            for (int i = 0; i < pt.length; i++) pt.note[tune[2]][i] = (byte) tune[3 + i % (tune.length - 3)];
        }
        p.chain.add(new int[]{0, 2});
        p.chain.add(new int[]{1, 2});
        return p;
    }
}
