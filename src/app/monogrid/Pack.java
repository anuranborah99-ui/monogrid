package app.monogrid;

import android.content.Context;
import android.net.Uri;
import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Files the person brought along: one or several, or a whole ZIP pack. Sounds for the synth, wavetables and sound files are sorted out by name.
 * A copy waits in the app's own cache while the list is open. Names inside a ZIP are only shown, never used as places on the phone.
 */
final class Pack {
    static final int PATCH = 0, WAVE = 1, AUDIO = 2;
    /** Limits: the pack, one file inside, and how many are listed. */
    private static final long ALL = 512L << 20;
    private static final int ONE = 64 << 20, MANY = 5000;

    static final class Entry {
        String name, folder;
        int kind, role;
        /** The app that gave the file did not say what it is called. */
        private boolean unnamed;
        private ZipEntry zip;
        private File file;
    }

    String name = "Your files";
    final List<Entry> entries = new ArrayList<>();
    private ZipFile zip;

    private static File dir(Context c) { return new File(c.getCacheDir(), "import"); }

    /** Removes the copies of earlier visits. */
    static void clean(Context c) {
        File[] old = dir(c).listFiles();
        if (old != null) for (File f : old) f.delete();
    }

    /** The first file fetched by the last visit. */
    static File first(Context c) { return new File(dir(c), "file0"); }

    /** Copies a file into the cache. */
    static File copy(Context c, InputStream in, int number) throws IOException {
        dir(c).mkdirs();
        File f = new File(dir(c), "file" + number);
        try (OutputStream o = new FileOutputStream(f)) {
            byte[] b = new byte[1 << 16];
            long n = 0;
            for (int k; (k = in.read(b)) > 0; ) {
                if ((n += k) > ALL) throw new IOException("too large");
                o.write(b, 0, k);
            }
        } catch (IOException e) { f.delete(); throw e; }
        return f;
    }

    static File copy(Context c, Uri uri, int number) throws IOException {
        try (InputStream in = c.getContentResolver().openInputStream(uri)) {
            if (in == null) throw new IOException("no stream");
            return copy(c, in, number);
        }
    }

    /** First bytes of a file, as text. */
    static String head(File f) throws IOException {
        byte[] b = new byte[16];
        try (InputStream in = new FileInputStream(f)) { return new String(b, 0, Math.max(0, in.read(b)), StandardCharsets.ISO_8859_1); }
    }

    /** Opens a ZIP. Returns false when it is a song of ours. */
    boolean open(File f, String title) throws IOException {
        zip = new ZipFile(f);
        if (zip.getEntry("song.json") != null) { close(); return false; }
        name = title;
        for (Enumeration<? extends ZipEntry> e = zip.entries(); e.hasMoreElements() && entries.size() < MANY; ) {
            ZipEntry z = e.nextElement();
            String path = z.getName().replace('\\', '/');
            int cut = path.lastIndexOf('/');
            if (z.isDirectory() || path.contains("__MACOSX") || path.startsWith("._", cut + 1)) continue;
            Entry x = entry(path.substring(cut + 1), cut < 0 ? "" : path.substring(path.lastIndexOf('/', cut - 1) + 1, cut));
            if (x == null) continue;
            x.zip = z;
            entries.add(x);
        }
        sort();
        return true;
    }

    /** Adds one file. kind: what it is known to be, or -1 to go by its name. */
    void add(File f, String file, int kind) {
        Entry x = entry(file, "");
        if (x == null && kind >= 0) { x = entry(file + ".wav", ""); x.unnamed = file.isEmpty(); }
        if (x == null) return;
        if (kind >= 0) x.kind = kind;
        x.file = f;
        entries.add(x);
        sort();
    }

    private void sort() {
        Collections.sort(entries, new Comparator<Entry>() {
            @Override public int compare(Entry a, Entry b) {
                if (a.kind != b.kind) return a.kind - b.kind;
                int c = a.folder.compareToIgnoreCase(b.folder);
                return c != 0 ? c : a.name.compareToIgnoreCase(b.name);
            }
        });
    }

    private static Entry entry(String file, String folder) {
        String s = file.toLowerCase(Locale.ROOT), path = (folder + "/" + s).toLowerCase(Locale.ROOT);
        Entry x = new Entry();
        if (s.endsWith(".vital")) x.kind = PATCH;
        else if (s.endsWith(".vitaltable")) x.kind = WAVE;
        else if (s.endsWith(".wav") || s.endsWith(".mp3") || s.endsWith(".flac") || s.endsWith(".ogg") || s.endsWith(".m4a"))
            x.kind = s.endsWith(".wav") && (path.contains("wavetable") || path.contains("akwf") || path.contains("single cycle")) ? WAVE : AUDIO;
        else return null;
        x.name = file.equals(".wav") ? "Your file" : Imports.title(file, "Your file");
        x.folder = folder.replaceAll("\\p{Cntrl}", " ").trim();
        int named = role(x.name);
        x.role = named >= 0 ? named : Math.max(-1, role(x.folder));
        return x;
    }

    /** What a sound does in a beat, going by its name, or -1. */
    static int role(String name) {
        String s = " " + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z]+", " ") + " ";
        if (s.contains("open h") || s.contains("openh") || s.contains(" oh ") || s.contains(" ohh ") || s.contains("hat open") || s.contains(" ophat")) return Drums.OPEN;
        if (s.contains("kick") || s.contains(" bd ") || s.contains("bass drum") || s.contains("bassdrum") || s.contains(" kik ")) return Drums.KICK;
        if (s.contains("snare") || s.contains(" sd ") || s.contains(" snr ") || s.contains(" sn ")) return Drums.SNARE;
        if (s.contains("clap") || s.contains(" clp ") || s.contains(" cp ") || s.contains("finger")) return Drums.CLAP;
        if (s.contains("hat") || s.contains(" hh ") || s.contains(" ch ") || s.contains(" chh ") || s.contains(" hh")) return Drums.HAT;
        for (String p : new String[]{"perc", "tom", "conga", "bongo", "shaker", "ride", "crash", "cymbal", "rim", "cowbell", "tamb", "clave", "wood", "block", "snap", "fx"}) if (s.contains(p)) return Drums.PERC;
        for (String p : new String[]{" bass ", " sub ", "chord", "stab", "synth", "lead", " pad ", "piano", "vocal", " vox "}) if (s.contains(p)) return Drums.TONAL;
        return s.trim().isEmpty() || !name.contains("808") ? -1 : Drums.TONAL;
    }

    private InputStream stream(Entry x) throws IOException { return x.zip != null ? zip.getInputStream(x.zip) : new FileInputStream(x.file); }

    private byte[] bytes(Entry x) throws IOException { try (InputStream in = stream(x)) { return Library.all(in, ONE); } }

    /** A sound for the synth. */
    Vital.Sound patch(Entry x) throws IOException {
        Vital.Sound s = Vital.sound(new String(bytes(x), StandardCharsets.UTF_8));
        if (!x.unnamed) s.name = s.track.patch = Library.name(x.name); // people know a sound by its file
        return s;
    }

    /** A wavetable, from Vital or as a sound file with one cycle after another. */
    Samples.Take wave(Entry x) throws IOException {
        byte[] b = bytes(x);
        Samples.Take t = b.length > 0 && b[0] == '{' ? Vital.table(new String(b, StandardCharsets.UTF_8)) : Vital.cycles(b, x.name);
        if (!x.unnamed) t.name = Library.name(x.name);
        return t;
    }

    /** A sound file. */
    Samples.Take audio(Context c, Entry x) throws IOException {
        byte[] b = bytes(x);
        Samples.Take t = null;
        if (b.length > 12 && b[0] == 'R' && b[1] == 'I' && b[2] == 'F') try { t = Wav.read(new BufferedInputStream(new ByteArrayInputStream(b))); } catch (IOException e) { /* A rare kind: the phone may know it. */ }
        if (t == null) t = AudioFile.decode(copy(c, new ByteArrayInputStream(b), 9999));
        t.name = Library.name(x.name);
        t.role = x.role >= 0 ? x.role : t.l.length < Samples.SR ? Drums.PERC : Drums.TONAL;
        return t;
    }

    void close() { if (zip != null) try { zip.close(); } catch (IOException e) { /* Only read from. */ } zip = null; }
}
