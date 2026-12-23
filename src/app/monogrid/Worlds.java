package app.monogrid;

import java.util.Random;

/** Ready-made pieces to start from: the five kit demos, then worlds built on the live instruments. */
final class Worlds {
    static final int COUNT = 13;
    static final String[] NAMES = {"Techno", "Dubstep", "Industrial", "Synthwave", "Trap", "Acid room", "Hardcore",
        "Jungle", "Coral chords", "Brass 1984", "Mono street", "Airport", "Deep drone"};
    static final String[] ABOUT = {"Four on the floor", "Wobble and growl", "Metal and steam", "Neon and gated snares",
        "808 and rolling hats", "Two acid lines", "Gabber and breaks", "Fast break, deep sub",
        "One-finger chords", "Wide analog poly", "Fat mono bass and lead", "Drifts by itself", "One endless room"};
    static final int[] COLORS = {Kits.COLORS[0], Kits.COLORS[1], Kits.COLORS[2], Kits.COLORS[3], Kits.COLORS[4], 0xFFE3F25A,
        0xFFFF6B5E, 0xFF5EE6A8, 0xFFFF9C8A, 0xFFFFC45E, 0xFFD3A6FF, 0xFF9CC7FF, 0xFF8BE0E0};

    private Worlds() {}

    static Project make(int w) {
        if (w < Kits.COUNT) return Kits.demo(w);
        Project p;
        switch (w) {
            case 5:
                p = start(Kits.TECHNO, 134, 9, 1);
                tone(p, 6, Tones.ACID, 1, .62f, .40f, .30f, .12f);
                tone(p, 7, Tones.ACID, 3, .50f, .66f, .42f, .25f);
                row(p, 0, 0, "X...X...X...X...");
                row(p, 0, 2, "....x.......x...");
                row(p, 0, 3, "x.xox.xox.xox.xo");
                row(p, 0, 4, "..x...x...x...x.");
                tune(p, 0, 6, "x.xXx.xx.xX.xxx.", 0, 0, 0, 12, 0, 0, 3, 0, 0, 0, 12, 0, 0, 10, 7, 0);
                slides(p, 0, 6, 3, 7, 13);
                tune(p, 1, 6, "xXx.xxX.x.xxXx.x", 0, 12, 0, 0, 3, 0, 15, 0, 0, 0, 10, 0, 12, 0, 0, -2);
                slides(p, 1, 6, 1, 6, 12);
                tune(p, 1, 7, "..x..x....x..X..", 0, 0, 12, 0, 0, 15, 0, 0, 0, 0, 10, 0, 0, 19, 0, 0);
                sweep(p, 0, 6);
                more(p, 0, 1, 0, 2, 3, 4);
                row(p, 1, 5, "x.x.x.x.x.x.x.x.");
                break;
            case 6:
                p = start(Kits.INDUSTRIAL, 178, 5, 4);
                tone(p, 0, Tones.KICK, 2, .62f, .5f, 0, .05f);
                tone(p, 1, Tones.BREAK, 4, .52f, .5f, 0, .06f);
                tone(p, 7, Tones.POLY, 3, .50f, .5f, .28f, .35f);
                p.chord[7] = 1;
                row(p, 0, 0, "X...X...X...X...");
                row(p, 0, 1, "..x.x..xx.x.x.x3");
                row(p, 0, 2, "..x...x...x...x.");
                tune(p, 0, 7, "x..x..x.........", 0, 0, 0, 0, 0, 0, 1);
                row(p, 1, 0, "X...X...X...X.xX");
                row(p, 1, 1, "x.xx.xx3x.xxx.x4");
                row(p, 1, 2, "..x...x...x...x.");
                tune(p, 1, 7, "x..x..x...x..x..", 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 8, 8, 8, 7);
                for (int s = 0; s < 16; s += 3) p.patterns[1].note[1][s] = (byte) (s % 7);
                break;
            case 7:
                p = start(Kits.TRAP, 168, 5, 1);
                tone(p, 2, Tones.BREAK, 0, .66f, .5f, 0, .10f);
                tone(p, 1, Tones.MONO, 4, .74f, .5f, 0, 0);
                tone(p, 7, Tones.POLY, 1, .50f, .5f, .15f, .5f);
                tone(p, 6, Tones.BELL, 1, .42f, .62f, .45f, .4f);
                p.chord[7] = 4;
                row(p, 0, 2, "xxxxxxxxxxxxxxxx");
                row(p, 1, 2, "xxxxxxxxxxxxxx2x");
                shuffle(p, 1, 2, 0, 0, 0, 0, 0, 0, -4, -4, 0, 0, 0, -6, 0, 0, 0, -8);
                for (int b = 0; b < 2; b++) {
                    tune(p, b, 1, "x.....x...x.....x.....x.....x...", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 3, 3, 3, 3, 3, 3, -4, -4, -4, -4, -4, -4, -4, -4, -4, -4, -4, -4, -2, -2, -2, -2);
                    tune(p, b, 7, "x...............x...............", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -4);
                }
                tune(p, 1, 6, "...x..x....x......x..x....x.....", 0, 0, 0, 7, 0, 0, 12, 0, 0, 0, 0, 10, 0, 0, 0, 0, 0, 0, 8, 0, 0, 7, 0, 0, 0, 0, 3);
                break;
            case 8:
                p = start(Kits.SYNTHWAVE, 96, 0, 2);
                tone(p, 7, Tones.POLY, 0, .52f, .5f, .15f, .35f);
                tone(p, 6, Tones.STRING, 1, .62f, .62f, .35f, .35f);
                tone(p, 5, Tones.MONO, 0, .56f, .5f, 0, 0);
                p.chord[7] = 3;
                p.chord[6] = 2;
                p.arp[6] = 3;
                p.track[1][Project.VOL] = .55f;
                p.track[0][Project.VOL] = .66f;
                row(p, 0, 0, "x.....x.x.......");
                row(p, 0, 1, "....x.......x...");
                row(p, 0, 3, "x.o.x.o.x.o.x.oo");
                tune(p, 0, 7, "x.......x.......x.......x.......", 0, 0, 0, 0, 0, 0, 0, 0, -5, -5, -5, -5, -5, -5, -5, -5, -3, -3, -3, -3, -3, -3, -3, -3, 5, 5, 5, 5, 5, 5, 5, 5);
                tune(p, 0, 5, "x.....x.x.....x.x.....x.x...x...", 0, 0, 0, 0, 0, 0, 0, 0, 7, 7, 7, 7, 7, 7, 7, 7, 9, 9, 9, 9, 9, 9, 9, 9, 5, 5, 5, 5, 5, 5, 5, 5);
                p.patterns[1].copyFrom(p.patterns[0]);
                tune(p, 1, 6, "x.......x.......x.......x.......", 0, 0, 0, 0, 0, 0, 0, 0, 7, 7, 7, 7, 7, 7, 7, 7, 9, 9, 9, 9, 9, 9, 9, 9, 5, 5, 5, 5, 5, 5, 5, 5);
                p.dream[Project.D_MOTION] = .25f;
                break;
            case 9:
                p = start(Kits.SYNTHWAVE, 112, 2, 3);
                tone(p, 7, Tones.POLY, 0, .60f, .5f, .22f, .4f);
                tone(p, 6, Tones.MONO, 0, .62f, .5f, 0, 0);
                tone(p, 2, Tones.FM, 0, .46f, .64f, .4f, .3f);
                p.chord[7] = 2;
                for (int b = 0; b < 2; b++) {
                    row(p, b, 0, "X...X...X...X...");
                    row(p, b, 1, "....X.......X...");
                    row(p, b, 3, "x.xox.xox.xox.xo");
                    row(p, b, 4, "..x...x...x...x.");
                    tune(p, b, 6, "x.xx.xx.x.xx.xx.x.xx.xx.x.xx.xx.", 0, 0, 0, 12, 0, 0, 0, 0, 0, 0, 0, 12, 0, 0, 0, 0, -4, -4, -4, 8, -4, -4, -4, -4, -2, -2, -2, 10, -2, -2, -2, -2);
                    tune(p, b, 7, "x.....x.........x.......x.......", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, -4, -4, -4, -4, -4, -4, -4, -4, -2);
                }
                row(p, 1, 5, "............x.xx");
                tune(p, 1, 2, "..x..x..x..x....x..x..x...x.x...", 0, 0, 12, 0, 0, 10, 0, 0, 7, 0, 0, 3, 0, 0, 0, 0, 8, 0, 0, 7, 0, 0, 3, 0, 0, 0, 5, 0, 7);
                break;
            case 10:
                p = start(Kits.TECHNO, 102, 4, 1);
                tone(p, 6, Tones.MONO, 2, .64f, .5f, .04f, .05f);
                tone(p, 7, Tones.MONO, 1, .44f, .58f, .4f, .25f);
                tone(p, 5, Tones.ORGAN, 1, .44f, .4f, .1f, .25f);
                p.chord[5] = 3;
                for (int b = 0; b < 2; b++) {
                    row(p, b, 0, "X..x..X...x.....");
                    row(p, b, 2, "....X.......X..o");
                    row(p, b, 3, "xoxxxoxxxoxxxox2");
                    tune(p, b, 6, "X..x.x.xX.x..xx.", 0, 0, 0, 0, 0, 12, 0, 10, 0, 0, 3, 0, 0, 5, 3, 0);
                    tune(p, b, 5, "....x..x....x...", 0, 0, 0, 0, 0, 0, 0, 5, 5, 5, 5, 5, 0);
                    slides(p, b, 6, 5, 13);
                }
                for (int s = 0; s < 16; s++) for (int b = 0; b < 2; b++) if (p.patterns[b].len[5][s] > 2) p.patterns[b].len[5][s] = 2;
                tune(p, 1, 7, "x...x.xxx.......x...x.x.x.......", 12, 0, 0, 0, 15, 0, 17, 15, 12, 0, 0, 0, 0, 0, 0, 0, 10, 0, 0, 0, 12, 0, 10, 0, 7);
                slides(p, 1, 7, 6, 7, 22);
                break;
            case 11:
                p = start(Kits.SYNTHWAVE, 64, 5, 2);
                tone(p, 2, Tones.BELL, 0, .44f, .34f, .5f, .75f);
                tone(p, 5, Tones.STRING, 1, .40f, .68f, .45f, .7f);
                tone(p, 6, Tones.DRONE, 0, .46f, .5f, 0, .5f);
                tone(p, 7, Tones.VOICE, 4, .46f, .5f, .2f, .85f);
                p.chord[7] = 1;
                for (int b = 0; b < 2; b++) {
                    Project.Pattern pt = p.patterns[b];
                    pt.length = 64;
                    tune(p, b, 6, "x...............................x...............................", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, b == 0 ? 5 : -3);
                    tune(p, b, 7, "......x...............x...........x................x............", 0, 0, 0, 0, 0, 0, 7, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 4, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
                    int[] five = {0, 4, 7, 9, 12, 14, 16};
                    Random r = new Random(b + 3);
                    for (int s = 1; s < 64; s += 2 + r.nextInt(4)) set(pt, 2, s, 45 + r.nextInt(30), five[r.nextInt(7)], 60);
                    for (int s = 4; s < 64; s += 3 + r.nextInt(7)) set(pt, 5, s, 45 + r.nextInt(30), five[r.nextInt(6)] - (r.nextInt(3) == 0 ? 12 : 0), 50);
                }
                p.master[Project.M_SIZE] = .95f;
                p.master[Project.M_FEEDBACK] = .62f;
                set(p, .5f, .55f, .45f, .5f);
                break;
            default:
                p = start(Kits.INDUSTRIAL, 60, 2, 4);
                tone(p, 5, Tones.DRONE, 3, .55f, .5f, .1f, .6f);
                tone(p, 6, Tones.DRONE, 1, .44f, .4f, 0, .4f);
                tone(p, 7, Tones.VOICE, 1, .40f, .6f, .2f, .8f);
                tone(p, 4, Tones.BELL, 3, .36f, .35f, .4f, .8f);
                p.chord[5] = 1;
                for (int b = 0; b < 2; b++) {
                    p.patterns[b].length = 64;
                    tune(p, b, 5, "x...............................x...............................", 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, b == 0 ? -2 : 1);
                    tune(p, b, 6, "................x...............................x...............", 0);
                    tune(p, b, 7, "........x.......................................x...............", 0, 0, 0, 0, 0, 0, 0, 0, b == 0 ? 0 : 7);
                    set(p.patterns[b], 4, 0, 70, 0, 100);
                    set(p.patterns[b], 4, 40, 45, 7, 60);
                }
                p.patterns[1].euclid(0, 1, 0);
                p.track[0][Project.REVERB] = .4f;
                p.master[Project.M_SIZE] = 1;
                set(p, .5f, .8f, .4f, .4f);
        }
        p.world = w;
        p.chain.add(new int[]{0, 2});
        p.chain.add(new int[]{1, 2});
        return p;
    }

    /** A new piece nobody has heard before: random kit, tempo, key, instruments, beat and tunes. */
    static Project surprise(Random r) {
        int kit = r.nextInt(Kits.COUNT);
        Project p = start(kit, 0, r.nextInt(12), 1 + r.nextInt(5));
        boolean calm = r.nextInt(4) == 0;
        p.bpm = calm ? 58 + r.nextInt(30) : Math.max(70, Kits.BPM[kit] - 14 + r.nextInt(30));
        int[] bass = {Tones.ACID, Tones.MONO, Tones.FM}, high = {Tones.POLY, Tones.FM, Tones.STRING, Tones.BELL, Tones.VOICE, Tones.ORGAN, Tones.CHIP};
        p.world = r.nextInt(COUNT);
        int a = 6, b = 7;
        int e = bass[r.nextInt(3)];
        tone(p, a, e, e == Tones.FM ? 2 : r.nextInt(5), .58f, .5f, .05f, .05f);
        if (e == Tones.FM) p.track[a][Project.PITCH] = 0;
        e = high[r.nextInt(high.length)];
        tone(p, b, e, r.nextInt(5), .5f, .4f + r.nextFloat() * .2f, .3f, .4f);
        if (r.nextInt(2) == 0) p.chord[b] = 1 + r.nextInt(4);
        if (p.chord[b] > 1 && r.nextInt(3) == 0) p.arp[b] = 1 + r.nextInt(4);
        if (r.nextInt(3) == 0) {
            e = high[r.nextInt(high.length)];
            tone(p, 5, e, r.nextInt(5), .42f, .7f, .4f, .4f);
        }
        if (calm) set(p, .35f, .5f, .45f, .5f); else set(p, .5f, r.nextFloat() * .4f, .5f, r.nextFloat() * .25f);
        for (int k = 0; k < 2; k++) {
            p.patterns[k].length = 32;
            Generator.beat(p, k, r);
        }
        if (calm) for (int k = 0; k < 2; k++) for (int t = 0; t < 5; t++) if (r.nextBoolean()) p.patterns[k].euclid(t, 1 + r.nextInt(3), r.nextInt(8));
        p.chain.add(new int[]{0, 2});
        p.chain.add(new int[]{1, 2});
        return p;
    }

    private static Project start(int kit, int bpm, int key, int scale) {
        Project p = Kits.blank(kit);
        if (bpm > 0) p.bpm = bpm;
        p.key = key;
        p.scale = scale;
        return p;
    }

    private static void tone(Project p, int t, int engine, int preset, float vol, float pan, float delay, float reverb) {
        p.track[t] = new float[]{vol, .5f, 1, pan, .5f, 0, delay, reverb};
        Tones.preset(p, t, engine, preset);
    }

    private static void set(Project p, float a, float b, float c, float d) { p.dream[0] = a; p.dream[1] = b; p.dream[2] = c; p.dream[3] = d; }

    private static void set(Project.Pattern pt, int t, int s, int vel, int note, int chance) {
        pt.vel[t][s] = (byte) vel;
        pt.note[t][s] = (byte) note;
        pt.chance[t][s] = (byte) chance;
    }

    private static void row(Project p, int b, int t, String s) {
        Project.Pattern pt = p.patterns[b];
        pt.length = Math.max(pt.length, s.length());
        for (int i = 0; i < Project.STEPS; i++) {
            char c = s.charAt(i % s.length());
            if (c == '.') { pt.clearStep(t, i); continue; }
            pt.vel[t][i] = (byte) (c == 'X' ? 100 : c == 'o' ? 40 : 76);
            pt.roll[t][i] = (byte) (c >= '2' && c <= '4' ? c - '0' : 1);
        }
    }

    /** A row with one note per step, repeating. */
    private static void tune(Project p, int b, int t, String s, int... notes) {
        row(p, b, t, s);
        Project.Pattern pt = p.patterns[b];
        for (int i = 0; i < Project.STEPS; i++) {
            int k = i % s.length();
            pt.note[t][i] = (byte) (k < notes.length ? notes[k] : notes[notes.length - 1]);
        }
        Generator.stretch(p, pt, t, STILL);
    }

    /** Never rolls a slide. */
    private static final Random STILL = new Random() { @Override public int nextInt(int n) { return n - 1; } };

    private static void slides(Project p, int b, int t, int... steps) { for (int s : steps) p.patterns[b].len[t][s] = 2; }

    private static void shuffle(Project p, int b, int t, int... notes) {
        for (int i = 0; i < Project.STEPS; i++) p.patterns[b].note[t][i] = (byte) notes[i % notes.length];
    }

    /** Opens the tone over the pattern with step locks. */
    private static void sweep(Project p, int b, int t) {
        Project.Pattern pt = p.patterns[b];
        pt.setLength(32);
        for (int i = 0; i < 32; i++) pt.lock[t][i] = (byte) (1 + 12 + i * 1.3);
    }

    private static void more(Project p, int from, int to, int... tracks) {
        for (int t : tracks) for (int i = 0; i < Project.STEPS; i++) {
            for (int k = 0; k < Project.LANES; k++) p.patterns[to].data[k][t][i] = p.patterns[from].data[k][t][i];
        }
    }
}
