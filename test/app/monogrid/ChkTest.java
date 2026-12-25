package app.monogrid;
import static org.junit.Assert.*;
import java.io.*; import java.nio.file.Files; import java.util.*;
import org.junit.Test; import org.junit.runner.RunWith; import org.robolectric.RobolectricTestRunner; import org.robolectric.annotation.*;
@RunWith(RobolectricTestRunner.class) @Config(sdk = 36)
public class ChkTest {
  static Library lib() throws Exception { Library l = new Library(Files.createTempDirectory("lib").toFile()); Samples.source = l; for (int i = 500; i < 520; i++) Samples.info(i, null); Samples.keep(new Project()); return l; }
  static float[] sine(double hz, double sec, double g) { float[] f = new float[(int) (sec * 48000)]; for (int i = 0; i < f.length; i++) f[i] = (float) (g * Math.sin(2 * Math.PI * hz * i / 48000)); return f; }
  static double rms(Engine e, double sec) { float[] f = new float[512]; double x = 0; int n = (int) (sec * 48000 / 256); for (int i = 0; i < n; i++) { e.render(f, 256); for (float v : f) x += v * v; } return Math.sqrt(x / (n * 512.0)); }
  static Project inst(int id) { Project p = new Project(); p.addTrack(Project.MELODY); Samples.instrument(p.tracks[0], id, "a"); Samples.need(p); return p; }

  @Test public void monoAfterEnd() throws Exception {
    int id = lib().add(new Samples.Take("a", sine(440, .4, .8), null));
    StringBuilder o = new StringBuilder();
    for (int mode = 0; mode < 3; mode++) { Project p = inst(id); p.tracks[0].p[Params.V_MODE] = mode; Engine e = new Engine(p, 1);
      e.press(0, 60, 1, 0); double a = rms(e, .3); rms(e, .5); e.press(0, 64, 1, 0); double b = rms(e, .3); e.lift(0, 60); e.lift(0, 64); rms(e, .02); e.press(0, 67, 1, 0); double c = rms(e, .3); o.append(String.format("mode %d first %.4f second-overlap %.4f third-quick %.4f\n", mode, a, b, c)); }
    // repeated notes with a short gap, recording 0.4 s, in mono
    Project p = inst(id); p.tracks[0].p[Params.V_MODE] = 1; p.tracks[0].clips[0] = new Project.Clip(16); for (int i = 0; i < 16; i++) p.tracks[0].clips[0].add(new Project.Note(i * 24, 22, 60, 100)); Engine e = new Engine(p, 1); e.launchScene(0); e.start(); for (int i = 0; i < 8; i++) o.append(String.format("%.4f ", rms(e, .25))); System.out.println(o); }

  @Test public void deletedTrackBuzz() throws Exception {
    int id = lib().add(new Samples.Take("a", sine(100, 3, .8), null)); Project p = inst(id); Project.Track t = p.tracks[0]; Project q = new Project(); q.addTrack(Project.MELODY); q.tracks = new Project.Track[]{q.tracks[0], t};
    Engine e = new Engine(q, 1); Tape tp = new Tape(1, 96000); e.tape = tp; e.press(1, 60, 1, 0); rms(e, .5); int at = tp.length; q.tracks = new Project.Track[]{q.tracks[0]}; rms(e, .5); double s = 0; for (int i = at + 1000; i < at + 20000; i++) s += tp.l[i] * tp.l[i]; System.out.println("rms on tape after track is gone " + Math.sqrt(s / 19000) + " repeats " + (tp.l[at + 1000] == tp.l[at + 1256]) + " " + tp.l[at+1000]); }

  @Test public void keepDuringExport() throws Exception {
    int id = lib().add(new Samples.Take("a", sine(440, .2, .8), null)); final Project p = inst(id); p.tracks[0].clips[0] = new Project.Clip(16); for (int i = 0; i < 4; i++) p.tracks[0].clips[0].add(new Project.Note(i * 96, 90, 60, 100));
    final double[] half = new double[2]; final int[] n = {0, 0}; final boolean[] done = {false};
    Wav.render(p, 0, 4, -1, new Wav.Sink() { public void write(float[] x, int c) { int h = done[0] ? 1 : 0; for (int i = 0; i < c * 2; i++) half[h] += x[i] * x[i]; n[h] += c * 2; } }, new Wav.Progress() { public boolean update(float f) { if (f > .3 && !done[0]) { done[0] = true; Samples.keep(new Project()); } return f < .7; } });
    System.out.println("export before other song opened " + Math.sqrt(half[0] / n[0]) + " after " + Math.sqrt(half[1] / n[1])); }

  @Test public void deleteUndo() throws Exception {
    Library l = lib(); Samples.Take t = new Samples.Take("boom", sine(60, .5, .8), null); t.role = Drums.KICK; t.root = 40; t.start = 5000; t.end = 9000; int id = l.add(t); Samples.need(id, false); System.out.println(Drums.name(id) + " role " + Drums.role(id)); l.remove(id); l.restore(id); Samples.need(id, false); System.out.println("after delete+undo: " + Drums.name(id) + " role " + Drums.role(id));
    l.remove(id); Samples.keep(new Project()); Samples.need(id, false); Samples.need(id, true); System.out.println("deleted, song reopened: " + Drums.name(id) + " frames " + Drums.get(id).length + " (was 4000) root " + Samples.keys(id).root); }

  @Test public void hotFile() throws Exception {
    ByteArrayOutputStream o = new ByteArrayOutputStream(); byte[] w = TapeWav.wav(48000, 440, 48000, 1.8); Samples.Take t = Wav.read(new ByteArrayInputStream(w)); float top = 0; for (float x : t.l) top = Math.max(top, x); Library l = lib(); int id = l.add(t); Samples.Take q = l.read(id); int flat = 0; for (float x : q.l) if (Math.abs(x) > .99999) flat++; System.out.println("float wav peak " + top + " samples stuck at full scale after keeping " + flat * 100 / q.l.length + "%"); }

  @Test public void fuzz() throws Exception {
    Library l = lib(); Random r = new Random(5); float worst = 0; int bad = 0;
    for (int k = 0; k < 1500; k++) { int n = r.nextInt(3) == 0 ? 1 + r.nextInt(80) : 64 + r.nextInt(20000); float[] a = new float[n], b = r.nextBoolean() ? new float[n] : null; int kind = r.nextInt(4);
      for (int i = 0; i < n; i++) { a[i] = kind == 0 ? 0 : kind == 1 ? 1 : kind == 2 ? r.nextFloat() * 2 - 1 : (i & 1) * 2 - 1; if (b != null) b[i] = -a[i]; }
      Samples.Take t = new Samples.Take("x", a, b); t.start = r.nextInt(40000) - 10000; t.end = r.nextInt(40000) - 10000; t.loop = r.nextBoolean(); t.loopFrom = r.nextInt(40000) - 10000; t.loopTo = r.nextInt(40000) - 10000; t.root = r.nextInt(5) == 0 ? Double.NaN : r.nextDouble() * 127; int id = 500 + k % 10;
      try { t.check(); Samples.Ready y = new Samples.Ready(t); java.lang.reflect.Field f = Samples.class.getDeclaredField("KEYS"); f.setAccessible(true); ((java.util.concurrent.atomic.AtomicReferenceArray<Samples.Ready>) f.get(null)).set(id - 500, y);
        Project p = new Project(); p.addTrack(Project.MELODY); Samples.instrument(p.tracks[0], id, "a"); float[] q = p.tracks[0].p; for (int i = 0; i < Params.COUNT; i++) if (r.nextInt(6) == 0 && i != Params.REC && i < Params.PATCH_END || i > Params.REC) q[i] = Params.clamp(i, Params.LOW[i] + r.nextFloat() * (Params.HIGH[i] - Params.LOW[i])); 
        Engine e = new Engine(p, k); e.press(0, r.nextInt(128), 1, 0); e.bend(0, r.nextFloat() * 48 - 24); float[] o = new float[512]; for (int i = 0; i < 12; i++) { if (i == 5) e.press(0, r.nextInt(128), 1, 0); float z = e.render(o, 256); for (float x : o) if (!(Math.abs(x) <= 1)) { bad++; break; } worst = Math.max(worst, z); }
      } catch (RuntimeException ex) { bad++; if (bad < 4) { System.out.println("n " + n + " " + ex); System.out.println(ex.getStackTrace()[0] + " " + ex.getStackTrace()[1]+ " " + ex.getStackTrace()[2]); } } }
    System.out.println("fuzz bad " + bad + " worst " + worst); }

  @Test public void slowLoopFind() throws Exception { Samples.Take t = new Samples.Take("x", sine(440.3, 60, .8), null); for (int i = 0; i < t.l.length; i++) t.l[i] *= .5 + .5 * Math.sin(i * 1e-5); int n = t.end; for (int k = 0; k < 2; k++) { long t0 = System.nanoTime(); Samples.findLoop(t, n / 3, n - n / 10); System.out.println("findLoop 60 s on screen thread ms " + (System.nanoTime() - t0) / 1000000); }
    Samples.Take s = new Samples.Take("y", sine(100, 60, .5), sine(101, 60, .5)); Runtime rt = Runtime.getRuntime(); System.gc(); long a = rt.totalMemory() - rt.freeMemory(); Samples.Ready y = new Samples.Ready(s); System.gc(); long b = rt.totalMemory() - rt.freeMemory(); System.out.println("Ready MB for 60 s stereo " + (b - a) / 1e6 + (y.loop ? "" : " ")); }

  @Test public void trimResets() throws Exception { float[] x = sine(300, 2, .8); Samples.Take t = new Samples.Take("x", x, null); t.loop = true; t.start = 30000; t.end = 80000; t.loopFrom = 50000; t.loopTo = 70000; Samples.trim(t); System.out.println("cut silence after hand trim 30000..80000 loop 50000..70000 -> " + t.start + ".." + t.end + " loop " + t.loopFrom + ".." + t.loopTo); }

  @Test public void auditionClick() throws Exception { Samples.Take t = new Samples.Take("x", sine(50, 2, .9), null); Engine e = new Engine(new Project(), 1); float[] o = new float[512]; e.render(o, 256); e.audition = new Engine.Audition(t, 240, 90000); e.render(o, 256); System.out.println("audition from mid-wave: first samples " + o[0] + " " + o[2]); for (int i = 0; i < 10; i++) e.render(o, 256); float last = o[510]; e.audition = new Engine.Audition(t, 720, 90000); e.render(o, 256); System.out.println("replaced: " + last + " -> " + o[0]); }

  @Test public void turnsInClip() throws Exception { int id = lib().add(new Samples.Take("a", sine(440, .2, .8), null)); Project p = inst(id); p.tracks[0].clips[0] = new Project.Clip(16); Project.Note n = new Project.Note(0, 90, 60, 100); n.of = 2; n.turn = 1; p.tracks[0].clips[0].add(n); System.out.println("clip with a first-of-two note records: " + Tape.clip(p, 0, 0)); }
}
final class TapeWav { static byte[] wav(int rate, double hz, int n, double g) { java.nio.ByteBuffer b = java.nio.ByteBuffer.allocate(44 + n * 4).order(java.nio.ByteOrder.LITTLE_ENDIAN); b.put("RIFF".getBytes()).putInt(36 + n * 4).put("WAVEfmt ".getBytes()).putInt(16).putShort((short) 3).putShort((short) 1).putInt(rate).putInt(rate * 4).putShort((short) 4).putShort((short) 32).put("data".getBytes()).putInt(n * 4); for (int i = 0; i < n; i++) b.putFloat((float) (g * Math.sin(2 * Math.PI * hz * i / rate))); return b.array(); } }
