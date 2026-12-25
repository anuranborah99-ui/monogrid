package app.monogrid;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.TreeMap;

/** Turns a standard MIDI file into a song: a track for every instrument, clips for its bars, and a timeline that plays them in order. */
final class MidiFile {
    static final String TITLE = "From MIDI";
    private static final int EVENTS = 400000;

    /** Notes of one channel of one track in the file. Times in our ticks. */
    private static final class Voice {
        String name = "";
        int channel, program = -1;
        final List<int[]> notes = new ArrayList<>(); // start, length, key, velocity
    }

    private final byte[] b;
    private int at, end, events;
    private double unit;
    private long tempo, tempoAt = Long.MAX_VALUE;
    private final List<Voice> voices = new ArrayList<>();

    private MidiFile(byte[] b) { this.b = b; }

    static Project read(byte[] b) throws IOException {
        MidiFile f = new MidiFile(b);
        try { f.parse(); } catch (ArrayIndexOutOfBoundsException e) { /* The file ends in the middle. What was read so far is kept. */ }
        return f.song();
    }

    // ---- taking the file apart ----

    private int next() { return b[at++] & 255; }

    private int number(int n) { int v = 0; while (n-- > 0) v = v << 8 | next(); return v; }

    private int variable() { int v = 0, x, n = 0; do { x = next(); v = v << 7 | x & 127; } while (x >= 128 && ++n < 4); return v; }

    private void parse() throws IOException {
        if (b.length < 14 || number(4) != 0x4D546864) throw new IOException("not a MIDI file");
        int size = number(4);
        if (size < 6 || size > 1024) throw new IOException("broken MIDI file");
        number(2);
        int tracks = number(2), division = number(2);
        if (division >= 0x8000) { // frames of film instead of beats: 120 a minute is as good a guess as any
            int fps = 256 - (division >> 8), per = division & 255;
            unit = Project.TICKS * 4.0 * 2 / Math.max(1, fps * per);
        } else unit = Project.TICKS * 4.0 / Math.max(1, division);
        at = 8 + size;
        for (int t = 0; t < tracks && at + 8 <= b.length; t++) {
            int id = number(4), n = number(4);
            if (n < 0) throw new IOException("broken MIDI file");
            int from = at;
            end = (int) Math.min(b.length, (long) at + n);
            if (id == 0x4D54726B) track();
            at = (int) Math.min(b.length, (long) from + n);
        }
    }

    private void track() {
        TreeMap<Integer, Voice> mine = new TreeMap<>();
        long[] on = new long[16 * 128];
        int[] vel = new int[16 * 128], program = new int[16];
        Arrays.fill(program, -1);
        long time = 0;
        int status = 0;
        String name = "";
        try { while (at < end && events++ < EVENTS) {
            time += variable();
            int x = next();
            if (x == 0xFF) {
                int kind = next(), n = variable();
                if (kind == 0x51 && n == 3 && at + 3 <= end) { if (time < tempoAt) { tempoAt = time; tempo = (b[at] & 255) << 16 | (b[at + 1] & 255) << 8 | b[at + 2] & 255; } }
                else if (kind == 3 && name.isEmpty()) name = new String(b, at, Math.max(0, Math.min(n, Math.min(60, end - at))), java.nio.charset.StandardCharsets.ISO_8859_1);
                else if (kind == 0x2F) break;
                at += n;
                continue;
            }
            if (x == 0xF0 || x == 0xF7) { at += variable(); continue; }
            int a;
            if (x >= 0x80) { status = x; a = next(); } else a = x;
            if (status < 0x80 || status >= 0xF0) continue;
            int kind = status >> 4, c = status & 15, v = kind == 0xC || kind == 0xD ? 0 : next();
            a &= 127;
            if (kind == 0xC) program[c] = a;
            if (kind != 8 && kind != 9) continue;
            int i = c * 128 + a;
            if (vel[i] > 0) { // a note ends here, or begins again
                Voice w = mine.get(c);
                if (w == null) { w = new Voice(); w.channel = c; mine.put(c, w); }
                if (w.program < 0) w.program = program[c];
                double from = on[i] * unit, to = Math.min(time * unit, Project.MAX_BARS * 2.0 * Project.BAR);
                if (from < Project.MAX_BARS * (double) Project.BAR) w.notes.add(new int[]{(int) Math.round(from), (int) Math.max(1, Math.round(to - from)), a, vel[i]});
                vel[i] = 0;
            }
            if (kind == 9 && v > 0) { on[i] = time; vel[i] = Math.max(1, Math.min(100, Math.round((v & 127) / 1.27f))); }
        }
        } finally { for (Voice w : mine.values()) { w.name = name; if (!w.notes.isEmpty()) voices.add(w); } }
    }

    // ---- building the song ----

    private Project song() throws IOException {
        if (voices.isEmpty()) throw new IOException("no notes inside");
        // Drums first, then the tracks with the most notes, in the order of the file.
        List<Voice> l = new ArrayList<>(voices);
        Collections.sort(l, new Comparator<Voice>() { @Override public int compare(Voice x, Voice y) { return rank(y) - rank(x); } });
        if (l.size() > Project.MAX_TRACKS) l = new ArrayList<>(l.subList(0, Project.MAX_TRACKS));
        Project p = new Project();
        p.title = TITLE;
        if (tempo > 0) p.bpm = Project.range((int) Math.round(6e7 / tempo), Project.MIN_BPM, Project.MAX_BPM);
        int[] heard = new int[12];
        for (Voice w : l) if (w.channel != 9) for (int[] n : w.notes) heard[n[2] % 12] += Math.min(n[1], Project.BAR);
        key(p, heard);
        for (Voice w : voices) if (l.contains(w)) {
            Project.Track t = p.addTrack(role(w));
            String n = Library.name(w.name);
            t.name = w.name.trim().isEmpty() ? w.channel == 9 ? "Drums" : t.name : n.length() > 20 ? n.substring(0, 20).trim() : n;
            sound(t, w);
            clips(p, t, w);
        }
        return p;
    }

    private static int rank(Voice w) { return (w.channel == 9 ? 1 << 20 : 0) + Math.min(w.notes.size(), 1 << 19); }

    private static void key(Project p, int[] heard) {
        long best = -1;
        for (int k = 0; k < 12; k++) for (int s = 1; s < 3; s++) {
            long fit = heard[k] / 2;
            for (int n : Theory.SCALES[s]) fit += heard[(k + n) % 12];
            if (fit > best) { best = fit; p.key = k; p.scale = s; }
        }
    }

    private static int role(Voice w) {
        if (w.channel == 9) return Project.DRUMS;
        long sum = 0;
        int together = 0;
        for (int i = 0; i < w.notes.size(); i++) {
            sum += w.notes.get(i)[2];
            for (int j = Math.max(0, i - 6); j < i; j++) if (Math.abs(w.notes.get(i)[0] - w.notes.get(j)[0]) < 6) { together++; break; }
        }
        double mean = sum / (double) w.notes.size();
        return together * 2 > w.notes.size() ? Project.CHORDS : mean < 50 ? Project.BASS : Project.MELODY;
    }

    private static void sound(Project.Track t, Voice w) {
        if (t.drums()) { Drums.load(t, 1); return; }
        int c = Patches.forRole(t.role)[0];
        for (int i = 0; i < Patches.NAMES.length; i++) if (Patches.CATEGORY[i].equals(Patches.CATEGORIES[c])) { Patches.load(t, i); return; }
    }

    /** Cuts the notes into clips. Bars that repeat share one clip. When there are more than a track holds, clips get longer, up to eight bars. */
    private static void clips(Project p, Project.Track t, Voice w) {
        int last = 0;
        for (int[] n : w.notes) last = Math.max(last, n[0]);
        int all = Math.min(Project.MAX_BARS, last / Project.BAR + 1), most = Project.MAX_STEPS / 16;
        for (int bars = fitting(w, most); ; bars *= 2) {
            List<Project.Clip> made = new ArrayList<>();
            List<String> known = new ArrayList<>();
            List<int[]> places = new ArrayList<>();
            boolean whole = true;
            for (int bar = 0; bar < all; bar += bars) {
                Project.Clip c = cut(t, w, bar * Project.BAR, bars * Project.BAR);
                if (c.notes.length == 0) continue;
                String key;
                try { key = Project.clip(c).toString(); } catch (org.json.JSONException e) { throw new IllegalStateException(e); }
                int i = known.indexOf(key);
                if (i < 0) {
                    if (made.size() == Project.SCENES) { whole = false; if (bars < most) break; continue; }
                    i = made.size();
                    made.add(c);
                    known.add(key);
                }
                places.add(new int[]{bar, i});
            }
            if (!whole && bars < most) continue;
            for (int i = 0; i < made.size(); i++) t.clips[i] = made.get(i);
            for (int[] q : places) t.put(q[0], Math.min(bars, Project.MAX_BARS - q[0]), q[1]);
            return;
        }
    }

    /** Shortest clips, in bars, whose ends cut off next to no notes. */
    private static int fitting(Voice w, int most) {
        int best = 1, least = Integer.MAX_VALUE;
        for (int bars = 1; bars <= most; bars *= 2) {
            int length = bars * Project.BAR, cut = 0;
            for (int[] n : w.notes) if (n[0] % length + n[1] > length + Project.TICKS) cut++;
            if (cut <= w.notes.size() / 50) return bars;
            if (cut < least) { least = cut; best = bars; }
        }
        return best;
    }

    private static Project.Clip cut(Project.Track t, Voice w, int from, int length) {
        Project.Clip c = new Project.Clip(length / Project.TICKS);
        List<Project.Note> l = new ArrayList<>();
        for (int[] n : w.notes) {
            if (n[0] < from || n[0] >= from + length || l.size() >= 4000) continue;
            l.add(new Project.Note(n[0] - from, Math.min(n[1], length), t.drums() ? MidiLink.pad(t, n[2]) : n[2], n[3]));
        }
        c.set(l);
        c.follow = false;
        return c;
    }
}
