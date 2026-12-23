package app.monogrid;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Standard MIDI file of a pattern or song, one track per sound, for carrying on in a studio program. */
final class Midi {
    private static final int STEP = 120; // ticks per 16th at 480 per quarter

    /** General MIDI drum note, or minus the root note for sounds that play tunes. */
    private static final int[][] NOTES = {
        {36, 41, 39, 42, 46, 51, -57, -81}, {36, 38, 42, 46, -29, -41, -41, 55},
        {36, 38, 42, 46, 56, 76, -33, 49}, {36, 38, 39, 42, 46, 45, -33, -57},
        {36, -29, 38, 39, 42, 46, 37, -77}};

    private Midi() {}

    /** @param repeats loops of the pattern, or 0 for the song chain. */
    static byte[] write(Project p, int pattern, int repeats) {
        List<Integer> order = new ArrayList<>();
        if (repeats == 0) {
            int[] e;
            for (int i = 0; (e = p.chainAt(i)) != null; i++) for (int k = 0; k < e[1]; k++) order.add(e[0]);
        } else for (int k = 0; k < repeats; k++) order.add(pattern);

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        text(out, "MThd");
        num(out, 6, 4);
        num(out, 1, 2);
        num(out, Project.TRACKS + 1, 2);
        num(out, STEP * 4, 2);
        ByteArrayOutputStream tempo = new ByteArrayOutputStream();
        tempo.write(0);
        num(tempo, 0xFF5103, 3);
        num(tempo, 60000000 / p.bpm, 3);
        chunk(out, tempo);
        for (int t = 0; t < Project.TRACKS; t++) chunk(out, track(p, t, order));
        return out.toByteArray();
    }

    private static ByteArrayOutputStream track(Project p, int t, List<Integer> order) {
        int engine = p.engine[t], shift = ((p.key - Kits.KEY[p.kit]) % 12 + 18) % 12 - 6;
        int root = Tones.tonal(engine) ? -Tones.root(engine, p.key) : engine == Tones.KICK ? 36 : engine == Tones.BREAK ? 38 : NOTES[p.kit][t];
        if (root < 0 && engine == Tones.KIT && Generator.tonal(p.kit, t)) root -= shift;
        int[] chord = new int[8];
        int channel = root > 0 ? 9 : t;
        List<int[]> events = new ArrayList<>(); // {tick, on, note, velocity}
        int start = 0;
        for (int which : order) {
            Project.Pattern pt = p.patterns[which];
            for (int s = 0; s < pt.length && p.audible(t); s++) {
                int v = pt.vel[t][s];
                if (v == 0) continue;
                int rolls = Math.max(1, pt.roll[t][s]);
                double swing = (s & 1) == 1 ? p.master[Project.M_SWING] * 0.5 * STEP : 0;
                double at = start + s * STEP + swing + STEP * pt.time[t][s] / 100.0;
                for (int r = 0; r < rolls; r++) {
                    int on = Math.max(0, (int) Math.round(at + (STEP - swing) * r / rolls));
                    int notes = Tones.tonal(engine) ? Tones.chord(p.chord[t], pt.note[t][s], p.scale, chord) : 1;
                    if (!Tones.tonal(engine)) chord[0] = pt.note[t][s];
                    int len = Tones.tonal(engine) && rolls == 1 ? STEP * pt.len[t][s] - 10 : STEP / rolls - 10;
                    for (int c = 0; c < notes; c++) {
                        int n = root > 0 ? root : Math.max(0, Math.min(127, -root + chord[c]));
                        events.add(new int[]{on, 1, n, Math.max(1, v * 127 / 100)});
                        events.add(new int[]{on + Math.max(10, len), 0, n, 0});
                    }
                }
            }
            start += pt.length * STEP;
        }
        Collections.sort(events, new Comparator<int[]>() {
            @Override public int compare(int[] a, int[] b) { return a[0] != b[0] ? a[0] - b[0] : a[1] - b[1]; }
        });
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        String name = p.sound(t);
        o.write(0);
        num(o, 0xFF03, 2);
        o.write(name.length());
        text(o, name);
        int now = 0;
        for (int[] e : events) {
            var(o, e[0] - now);
            now = e[0];
            o.write((e[1] == 1 ? 0x90 : 0x80) | channel);
            o.write(e[2]);
            o.write(e[3]);
        }
        return o;
    }

    private static void chunk(ByteArrayOutputStream out, ByteArrayOutputStream body) {
        text(out, "MTrk");
        num(out, body.size() + 4, 4);
        out.write(body.toByteArray(), 0, body.size());
        num(out, 0x00FF2F00, 4);
    }

    private static void text(ByteArrayOutputStream o, String s) { for (char c : s.toCharArray()) o.write(c); }

    private static void num(ByteArrayOutputStream o, int v, int bytes) {
        for (int i = bytes - 1; i >= 0; i--) o.write(v >> 8 * i);
    }

    private static void var(ByteArrayOutputStream o, int v) {
        for (int shift = 21; shift > 0; shift -= 7) if (v >> shift != 0) o.write(v >> shift & 127 | 128);
        o.write(v & 127);
    }
}
