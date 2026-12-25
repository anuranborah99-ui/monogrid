package app.monogrid;

import static org.junit.Assert.*;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.nio.file.Files;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Recordings: made from sounds and clips, kept as files, played on pads and keys. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 36)
public final class TapeTest {
    private static Library library() throws Exception {
        File d = Files.createTempDirectory("lib").toFile();
        Library l = new Library(d);
        Samples.source = l;
        return l;
    }

    private static Project song() {
        Wavetables.prepare();
        Project p = Styles.make(0, 3);
        Samples.need(p);
        return p;
    }

    private static int synth(Project p) { for (int i = 0; i < p.tracks.length; i++) if (!p.tracks[i].drums()) return i; return -1; }

    private static float[] sine(double hz, double seconds) {
        float[] f = new float[(int) (seconds * Samples.SR)];
        for (int i = 0; i < f.length; i++) f[i] = (float) (0.8 * Math.sin(2 * Math.PI * hz * i / Samples.SR));
        return f;
    }

    /** Plays one key on a project's first track and returns the left side. */
    private static float[] play(Project p, int key, double seconds, boolean lift) {
        Engine e = new Engine(p, 1);
        Tape t = new Tape(0, (int) (seconds * Samples.SR));
        e.tape = t;
        e.press(0, key, 1, 0);
        float[] f = new float[512];
        while (!t.full()) { if (lift && t.length > t.l.length / 2) e.lift(0, key); e.render(f, 256); }
        return t.l;
    }

    private static double pitch(float[] x) { return Samples.pitch(new Samples.Take("", x, null)); }

    private static double rms(float[] x, int a, int b) { double s = 0; for (int i = a; i < b; i++) s += x[i] * x[i]; return Math.sqrt(s / (b - a)); }

    @Test public void filesKeepTheSound() throws Exception {
        Library l = library();
        Samples.Take t = new Samples.Take("My  note\n", sine(440, 1), sine(330, 1));
        t.root = 69.25; t.loop = true; t.loopFrom = 9000; t.loopTo = 40000; t.start = 100; t.role = Drums.SNARE;
        int id = l.add(t), two = l.add(new Samples.Take("b", sine(100, .5), null));
        assertEquals(500, id); assertEquals(501, two);
        Samples.Take q = new Library(new File(l.toString().isEmpty() ? "" : dir(l))).read(id);
        assertEquals(48000, q.l.length); assertEquals(69.25, q.root, 0); assertTrue(q.loop); assertEquals(9000, q.loopFrom); assertEquals("My  note", q.name);
        for (int i = 0; i < 48000; i += 77) { assertEquals(t.l[i], q.l[i], 1e-6); assertEquals(t.r[i], q.r[i], 1e-6); }
        assertEquals(Drums.SNARE, Drums.role(id)); assertEquals("b", Drums.name(two));
        l.remove(two); assertEquals(1, l.list().size()); l.restore(two); assertEquals(2, l.list().size()); l.remove(two);
        l.tidy(); assertNull(l.read(two)); assertEquals(502, l.add(new Samples.Take("c", sine(100, .5), null)));
    }

    private static String dir(Library l) throws Exception { java.lang.reflect.Field f = Library.class.getDeclaredField("dir"); f.setAccessible(true); return f.get(l).toString(); }

    @Test public void playsInTune() throws Exception {
        Library l = library();
        Samples.Take t = new Samples.Take("a", sine(440, 1.5), sine(440, 1.5));
        t.root = 69;
        Samples.findLoop(t, 20000, 60000);
        int id = l.add(t);
        Project p = new Project();
        p.addTrack(Project.MELODY);
        Samples.instrument(p.tracks[0], id, "a");
        Samples.need(p);
        for (int key : new int[]{33, 45, 57, 69, 76, 81, 93, 100}) {
            float[] x = play(p, key, 4, false);
            assertEquals("key " + key, key, pitch(java.util.Arrays.copyOfRange(x, 96000, 190000)), 0.05); // well past the end: the loop holds
            double a = rms(x, 30000, 40000), b = rms(x, 150000, 160000);
            assertEquals(1, b / a, 0.12);
            float jump = 0; // no seam: neighbours never differ more than the wave allows
            for (int i = 6000; i < x.length; i++) jump = Math.max(jump, Math.abs(x[i] - x[i - 1]));
            assertTrue("seam " + key + " " + jump, jump < 1.3 * a * 1.414 * 2 * Math.PI * 440 * Math.pow(2, (key - 69) / 12.0) / 48000);
        }
        float[] x = play(p, 69, 3, true);
        assertTrue(rms(x, 130000, 140000) < 1e-3);
        Project q = Project.load(p.save());
        assertEquals(id, Samples.of(q.tracks[0]));
        Patches.load(q.tracks[0], 3);
        assertEquals(0, Samples.of(q.tracks[0]));
        Project.sound(Project.sound(new Project.Track(Project.MELODY)), p.tracks[0]);
        assertEquals(0, Samples.of(p.tracks[0]));
    }

    @Test public void highNotesStayClean() throws Exception {
        Library l = library();
        Samples.Take t = new Samples.Take("hi", sine(9000, 1.5), null); // three octaves up it would fold back
        t.root = 60;
        int id = l.add(t);
        Project p = new Project();
        p.addTrack(Project.MELODY);
        Samples.instrument(p.tracks[0], id, "hi");
        Samples.need(p);
        double low = rms(play(p, 60, .5, false), 5000, 20000);
        assertTrue(rms(play(p, 96, .1, false), 1000, 4000) < 0.02 * low);
    }

    @Test public void padPlaysIt() throws Exception {
        Library l = library();
        int id = l.add(new Samples.Take("a", sine(440, .5), sine(440, .5)));
        Project p = new Project();
        p.addTrack(Project.DRUMS);
        Drums.load(p.tracks[0], 1);
        p.tracks[0].p[Params.pad(2, Params.P_SOUND)] = id;
        Project q = Project.load(p.save());
        assertEquals(id, Drums.on(q.tracks[0], 2));
        Samples.need(q);
        float[] x = play(q, 2, 1, false);
        assertEquals(69, pitch(java.util.Arrays.copyOfRange(x, 0, 20000)), 0.05);
        assertTrue(rms(x, 26000, 40000) < 1e-3);
        Samples.keep(new Project());
        assertNull(Drums.get(id));
        assertEquals("a", Drums.name(id));
    }

    @Test public void recordsNotesOfFactorySounds() throws Exception {
        Library l = library();
        Wavetables.prepare();
        int loops = 0, n = 0;
        for (int i = 0; i < Patches.NAMES.length; i += 13) {
            Project p = new Project();
            p.addTrack(Project.MELODY);
            Patches.load(p.tracks[0], i);
            Samples.Take t = Tape.note(p, 0, 60, 2);
            assertNotNull(Patches.NAMES[i], t);
            assertTrue(t.end - t.start > 1000);
            n++;
            if (t.loop) loops++;
            int id = l.add(t);
            Project q = new Project();
            q.addTrack(Project.MELODY);
            Samples.instrument(q.tracks[0], id, "x");
            Samples.need(q);
            double a = rms(play(p, 60, 1, false), 2000, 40000), b = rms(play(q, 60, 1, false), 2000, 40000);
            System.out.printf("%s loop %b len %.2f loud %.3f -> %.3f pitch %.2f%n", Patches.NAMES[i], t.loop, (t.end - t.start) / 48000.0, a, b, Samples.pitch(t));
        }
        assertTrue(loops > 2 && loops < n);
    }

    @Test public void clipLoopsWithoutSeam() throws Exception {
        Project p = song();
        int t = synth(p), s = 0;
        while (p.tracks[t].clips[s] == null) s++;
        for (int k : new int[]{0, t}) {
            Samples.Take x = Tape.clip(p, k, s);
            assertEquals(Tape.seconds(p, p.tracks[k].clips[s]) * 48000, x.l.length, 1);
            // The seam is no rougher than the roughest place inside.
            float in = 0, seam = Math.abs(x.l[0] - x.l[x.l.length - 1]);
            for (int i = 1; i < x.l.length; i++) in = Math.max(in, Math.abs(x.l[i] - x.l[i - 1]));
            assertTrue(seam <= in);
        }
    }

    @Test public void readsOtherWavFiles() throws Exception {
        for (int rate : new int[]{44100, 96000, 22050}) for (int bits : new int[]{8, 16, 24, 32, -32, -64}) for (int ch = 1; ch < 4; ch++) {
            byte[] w = wav(rate, bits, ch, 440, rate);
            Samples.Take t = Wav.read(new ByteArrayInputStream(w));
            assertEquals(48000, t.l.length, 2);
            assertEquals(69, Samples.pitch(t), 0.02);
            assertEquals(ch > 1, t.r != null);
        }
        byte[] w = wav(44100, 16, 1, 440, 4000);
        for (int cut = 0; cut < w.length; cut += cut < 80 ? 1 : 997) try { Wav.read(new ByteArrayInputStream(w, 0, cut)); } catch (java.io.IOException fine) { }
        java.util.Random r = new java.util.Random(1);
        for (int k = 0; k < 4000; k++) { byte[] b = w.clone(); for (int i = 0; i < 3; i++) b[r.nextInt(60)] = (byte) r.nextInt(); try { Wav.read(new ByteArrayInputStream(b)); } catch (java.io.IOException fine) { } }
    }

    static byte[] wav(int rate, int bits, int ch, double hz, int n) {
        boolean f = bits < 0; bits = Math.abs(bits);
        int fr = bits / 8 * ch;
        java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + 14 + n * fr).order(java.nio.ByteOrder.LITTLE_ENDIAN);
        b.put("RIFF".getBytes()).putInt(50 + n * fr).put("WAVEjunk".getBytes()).putInt(5).put(new byte[6]).put("fmt ".getBytes()).putInt(16).putShort((short) (f ? 3 : 1)).putShort((short) ch).putInt(rate).putInt(rate * fr).putShort((short) fr).putShort((short) bits).put("data".getBytes()).putInt(n * fr);
        for (int i = 0; i < n; i++) for (int c = 0; c < ch; c++) {
            double x = .7 * Math.sin(2 * Math.PI * hz * i / rate);
            if (f && bits == 32) b.putFloat((float) x); else if (f) b.putDouble(x); else if (bits == 8) b.put((byte) (128 + 127 * x)); else if (bits == 16) b.putShort((short) (32767 * x));
            else if (bits == 24) { int v = (int) (8388607 * x); b.put((byte) v).put((byte) (v >> 8)).put((byte) (v >> 16)); } else b.putInt((int) (2147483647 * x));
        }
        return b.array();
    }
}
