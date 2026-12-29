package app.monogrid;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/** Standard MIDI file of a scene or the song, one track per track, for carrying on in a studio program. */
final class Midi {
    /** General MIDI drum notes by {@link Drums#role}. */
    private static final int[] GM = {36, 38, 39, 42, 46, 56, 45};

    private Midi() {}

    /** Drum note that other devices know for a pad. */
    static int drum(Project.Track k, int pad) { return GM[Drums.role(Drums.on(k, Math.min(Params.PADS - 1, pad)))]; }

    /** @param scene scene to write once round, or -1 for the song. */
    static byte[] write(Project p, int scene) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        text(out, "MThd");
        num(out, 6, 4);
        num(out, 1, 2);
        num(out, p.tracks.length + 1, 2);
        num(out, Project.TICKS * 4, 2);
        ByteArrayOutputStream tempo = new ByteArrayOutputStream();
        tempo.write(0);
        num(tempo, 0xFF5103, 3);
        num(tempo, 60000000 / p.bpm, 3);
        chunk(out, tempo);
        for (int t = 0; t < p.tracks.length; t++) chunk(out, track(p, t, scene));
        return out.toByteArray();
    }

    private static ByteArrayOutputStream track(Project p, int t, int scene) {
        Project.Track k = p.tracks[t];
        List<int[]> events = new ArrayList<>(); // {tick, on, note, velocity}
        if (scene >= 0) clip(p, k, k.clips[scene], 0, 0, p.sceneSteps(scene) * Project.TICKS, events);
        else for (Project.Block b : k.song) {
            clip(p, k, k.clips[b.scene], (b.bar - b.shift) * Project.BAR, b.bar * Project.BAR, (b.bar + b.bars) * Project.BAR, events);
        }
        Collections.sort(events, new Comparator<int[]>() {
            @Override public int compare(int[] a, int[] b) { return a[0] != b[0] ? Integer.compare(a[0], b[0]) : a[1] - b[1]; }
        });
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        StringBuilder name = new StringBuilder();
        for (char c : k.name.toCharArray()) if (c >= 32 && c < 127 && name.length() < 100) name.append(c);
        o.write(0);
        num(o, 0xFF03, 2);
        o.write(name.length());
        text(o, name.toString());
        int now = 0, channel = k.drums() ? 9 : t < 9 ? t : t + 1;
        for (int[] e : events) {
            var(o, e[0] - now);
            now = e[0];
            o.write((e[1] == 1 ? 0x90 : 0x80) | channel);
            o.write(e[2]);
            o.write(e[3]);
        }
        return o;
    }

    private static void clip(Project p, Project.Track k, Project.Clip c, int start, int from, int to, List<int[]> events) {
        if (c == null) return;
        double speed = Project.SPEEDS[c.speed], len = c.steps * Project.TICKS;
        for (int pass = 0; start + pass * len / speed < to; pass++) {
            for (Project.Note n : c.notes) {
                if (n.at >= len) break;
                if (k.drums() && (k.off >> n.key & 1) != 0) continue;
                if (n.of > 1 && pass % n.of != n.turn - 1) continue;
                double swing = (n.at / Project.TICKS & 1) == 1 && !n.free() ? p.master[Params.M_SWING] * 0.5 * Project.TICKS : 0;
                double at = start + (pass * len + n.at + swing) / speed, each = n.len / speed / n.roll;
                if (at < from || at >= to) continue;
                int note = n.key;
                if (k.drums()) note = drum(k, n.key);
                for (int r = 0; r < n.roll; r++) {
                    double v = n.vel;
                    if (n.roll > 1) { double f = r / (n.roll - 1.0), q = n.ramp / 100.0; v *= q > 0 ? 1 - q * (1 - f) : 1 + q * f; }
                    int a = (int) Math.round(at + r * each);
                    events.add(new int[]{a, 1, note, Project.range((int) (v * 1.27), 1, 127)});
                    events.add(new int[]{Math.max(a + 1, (int) Math.round(at + (r + 0.95) * each)), 0, note, 0});
                }
            }
        }
    }

    private static void chunk(ByteArrayOutputStream out, ByteArrayOutputStream body) {
        text(out, "MTrk");
        num(out, body.size() + 4, 4);
        out.write(body.toByteArray(), 0, body.size());
        num(out, 0x00FF2F00, 4);
    }

    private static void text(ByteArrayOutputStream o, String s) { for (char c : s.toCharArray()) o.write(c); }

    private static void num(ByteArrayOutputStream o, int v, int bytes) { for (int i = bytes - 1; i >= 0; i--) o.write(v >> 8 * i); }

    private static void var(ByteArrayOutputStream o, int v) {
        for (int shift = 21; shift > 0; shift -= 7) if (v >> shift != 0) o.write(v >> shift & 127 | 128);
        o.write(v & 127);
    }
}
