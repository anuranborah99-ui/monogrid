package app.monogrid;

import java.io.ByteArrayInputStream;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * A whole song in one file, for another phone or for safe keeping: a zip with the song as text and the recordings it plays.
 * What comes in may have been made by anyone, so names inside are only compared, never used as paths, and every size has a limit.
 */
final class SongFile {
    static final String ENDING = ".monogrid";
    private static final String SONG = "song.json";
    /** Limits: text of a song, one recording (a minute in stereo), and the number of recordings a song can use. */
    private static final long ALL = 512L << 20;
    private static final int TEXT = 24 << 20, SOUND = 24 << 20, ENTRIES = 2 * (Project.MAX_TRACKS * Params.PADS + 1);

    private SongFile() {}

    static void write(Project p, Library lib, OutputStream out) throws IOException {
        TreeSet<Integer> used = new TreeSet<>();
        for (Project.Track t : p.tracks) {
            if (t.drums()) for (int d = 0; d < Params.PADS; d++) used.add(Drums.on(t, d)); else {
                used.add(Samples.of(t));
                for (int o = 0; o < Params.OSCS; o++) used.add(Samples.table(t, o));
            }
        }
        ZipOutputStream z = new ZipOutputStream(out);
        z.putNextEntry(new ZipEntry(SONG));
        z.write(p.save().getBytes(StandardCharsets.UTF_8));
        for (int id : used) {
            Samples.Take t = Samples.is(id) ? lib.read(id) : null;
            if (t == null) continue;
            z.putNextEntry(new ZipEntry(id + ".json"));
            try { z.write(Library.json(t).toString().getBytes(StandardCharsets.UTF_8)); } catch (JSONException e) { throw new IOException(e); }
            z.putNextEntry(new ZipEntry(id + ".wav"));
            lib.copy(id, z);
        }
        z.finish();
    }

    /** Reads a song and adds its recordings to the library. Recordings that are here already are not added twice. */
    static Project read(InputStream in, Library lib) throws IOException {
        ZipInputStream z = new ZipInputStream(in);
        String song = null;
        Map<Integer, String> about = new HashMap<>();
        Map<Integer, Integer> now = new HashMap<>();
        List<Integer> added = new ArrayList<>();
        int count = 0;
        long size = 0;
        boolean fine = false;
        try {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                if (++count > ENTRIES) throw new IOException("too many entries");
                String n = e.getName();
                if (n.equals(SONG)) { song = new String(Library.all(z, TEXT), StandardCharsets.UTF_8); continue; }
                if (!n.matches("[0-9]{3,4}\\.(json|wav)")) continue;
                int id = Integer.parseInt(n.substring(0, n.indexOf('.')));
                if (!Samples.is(id) || now.containsKey(id)) continue;
                if (n.endsWith(".json")) { about.put(id, new String(Library.all(z, 1 << 16), StandardCharsets.UTF_8)); continue; }
                Samples.Take t = Wav.read(new Limit(z, SOUND));
                if (about.containsKey(id)) Library.settings(new JSONObject(about.get(id)), t);
                if ((size += t.l.length * (t.r == null ? 4L : 8L)) > ALL) throw new IOException("too much sound");
                int here = lib.find(t.uid);
                Samples.Take kept = here == 0 ? null : lib.read(here);
                if (kept == null || !kept.same(t)) { // changed here since the file was made: both are kept
                    if (kept != null) t.uid = "";
                    here = lib.add(t);
                    if (here > 0) added.add(here);
                }
                now.put(id, here);
            }
            if (song == null) throw new IOException("no song inside");
            Project p = Project.load(song);
            renumber(p, now);
            for (int id : added) if (!Samples.uses(p, id)) lib.drop(id);
            fine = true;
            return p;
        } catch (JSONException | RuntimeException | StackOverflowError e) { throw new IOException("broken song", e);
        } finally { if (!fine) for (int id : added) lib.drop(id); }
    }

    /** Gives the recordings the numbers they have on this phone. Those that did not come along fall silent. */
    private static void renumber(Project p, Map<Integer, Integer> now) {
        for (Project.Track t : p.tracks) for (int d = 0; d < (t.drums() ? Params.PADS : 1 + Params.OSCS); d++) {
            int at = t.drums() ? Params.pad(d, Params.P_SOUND) : d == 0 ? Params.REC + Params.R_SOUND : Params.OSC + (d - 1) * Params.OSC_SIZE + Params.O_TABLE;
            int id = Math.round(t.p[at]);
            if (!Samples.is(id)) continue;
            Integer to = now.get(id);
            t.p[at] = to == null || to == 0 ? t.drums() ? d : 0 : to;
        }
    }

    /** Reads whatever a song may come as: our own file, plain song text, or a MIDI file. */
    static Project any(InputStream in, Library lib) throws IOException {
        byte[] head = new byte[4];
        int n = 0;
        while (n < 4) { int k = in.read(head, n, 4 - n); if (k < 0) throw new IOException("empty"); n += k; }
        InputStream whole = new java.io.SequenceInputStream(new ByteArrayInputStream(head), in);
        if (head[0] == 'P' && head[1] == 'K') return read(whole, lib);
        if (head[0] == 'M' && head[1] == 'T' && head[2] == 'h' && head[3] == 'd') return MidiFile.read(Library.all(whole, 8 << 20));
        String s = new String(Library.all(whole, TEXT), StandardCharsets.UTF_8);
        try {
            Project p = Project.load(s);
            renumber(p, new HashMap<Integer, Integer>());
            return p;
        } catch (JSONException | RuntimeException | StackOverflowError e) { throw new IOException("not a song", e); }
    }

    /** Lets only so many bytes through, whatever the file claims. */
    private static final class Limit extends FilterInputStream {
        private long left;
        Limit(InputStream in, long most) { super(in); left = most; }
        @Override public int read() throws IOException { if (left <= 0) return -1; int b = super.read(); if (b >= 0) left--; return b; }
        @Override public int read(byte[] b, int off, int n) throws IOException { if (left <= 0) return -1; int k = super.read(b, off, (int) Math.min(n, left)); if (k > 0) left -= k; return k; }
        @Override public long skip(long n) throws IOException { long k = super.skip(Math.min(n, left)); left -= k; return k; }
        @Override public void close() {}
    }
}
