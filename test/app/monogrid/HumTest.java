package app.monogrid;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

/** Humming: slides and timing of the voice reach the notes, the sound and the file. */
@RunWith(RobolectricTestRunner.class) @Config(sdk = 36)
public class HumTest {
  /** Notes that slide into each other, with free timing: seconds and keys. */
  static float[] voice(double[] at, double[] key, double end) {
    int n = (int) ((end + 0.5) * 48000); float[] x = new float[n]; double ph = 0; Random r = new Random(3);
    for (int i = 0; i < n; i++) { double t = i / 48000.0; int k = 0; while (k + 1 < at.length && at[k + 1] <= t) k++;
      double p = key[k]; if (k > 0) p = key[k - 1] + (key[k] - key[k - 1]) * Math.min(1, (t - at[k]) / 0.08); double since = Math.min(t - at[k], k + 1 < at.length ? at[k + 1] - t : 1);
      double a = t < at[0] || t > end ? 0 : Math.min(1, 0.25 + Math.abs(since) / 0.05) * Math.min(1, (end - t) / 0.05 + 0.01); ph += 440 * Math.pow(2, (p - 69) / 12) / 48000;
      x[i] = (float) (a * 0.2 * (Math.sin(2 * Math.PI * ph) + 0.5 * Math.sin(4 * Math.PI * ph) + 0.25 * Math.sin(6 * Math.PI * ph)) + 0.0004 * r.nextGaussian()); }
    return x;
  }
  static final double[] AT = {0.5, 0.97, 1.55, 1.98, 2.53, 3.41, 3.99, 4.52}, KEY = {60, 64, 67, 65, 64, 62, 64, 60};
  static Hum.Tune tune() { float[] x = voice(AT, KEY, 5.4); return Hum.listen(x, x.length, 0); }

  @Test public void sungTiming() {
    Hum.Tune t = tune(); assertEquals(8, t.notes.length); assertEquals(8, t.tidy.length); double tick = 60.0 / t.bpm / 96;
    for (int i = 0; i < 8; i++) { assertEquals((int) KEY[i], t.notes[i].key); assertNotNull(t.notes[i].curve); assertNull(t.tidy[i].curve); assertEquals("" + i, AT[i] - AT[0], (t.notes[i].at - t.notes[0].at) * tick, 0.06); assertEquals(0, t.tidy[i].at % 8 * (t.tidy[i].at % 6)); }
    assertTrue("" + t.match, t.match > 0.9f); assertTrue("slides up into the second note", t.notes[1].curve[0] < -20);
  }
  @Test public void savedAndLoaded() throws Exception {
    Hum.Tune t = tune(); Project p = Hum.build(t, 3, 5, true); Project q = Project.load(p.save()); assertEquals(p.save(), q.save()); int n = 0;
    for (int i = 0; i < p.tracks.length; i++) for (int s = 0; s < 4; s++) if (p.tracks[i].clips[s] != null) for (int k = 0; k < p.tracks[i].clips[s].notes.length; k++) { byte[] c = p.tracks[i].clips[s].notes[k].curve; assertArrayEquals(c, q.tracks[i].clips[s].notes[k].curve); if (c != null) n++; }
    assertTrue("" + n, n > 30);
    String bad = p.save().replaceFirst("\"notes\":\\[\\[0,", "\"notes\":[[0,24,60,80,100,1,0,1,1,0,999,-999,5],[0,"); Project.load(bad);
  }
  /** Every scene has the whole tune, and in most of them two instruments play it. */
  @Test public void band() {
    Hum.Tune t = tune();
    for (int style = 0; style < Styles.NAMES.length; style++) for (int many = 0; many < 2; many++) {
      Project p = Hum.build(t, style, style, many == 1); int lead = -1, other = -1; for (int i = 0; i < p.tracks.length; i++) if (p.tracks[i].role == Project.MELODY) { if (lead < 0) lead = i; else if (other < 0) other = i; }
      if (lead < 0) continue; if (many == 1) assertTrue(Styles.NAMES[style], other > 0);
      for (int s = 0; s < 4; s++) { Set<Integer> at = new HashSet<>(); for (int i : new int[]{lead, other}) if (i >= 0 && p.tracks[i].clips[s] != null) for (Project.Note n : p.tracks[i].clips[s].notes) at.add(n.at); assertEquals(Styles.NAMES[style] + s + many, 8, at.size()); }
      if (many == 1) assertTrue(p.tracks[other].song.length > 0 && p.tracks[lead].song.length > 0);
    }
  }
  /** A path of the pitch is heard: half-way up an octave the note is a tritone higher. */
  @Test public void slideIsHeard() {
    double[] hz = new double[2];
    for (int go = 0; go < 2; go++) { Project p = new Project(); p.bpm = 60; Project.Track k = p.addTrack(Project.MELODY); Patches.load(k, Patches.find("Sine Whistle")); Project.Clip c = new Project.Clip(16); Project.Note n = new Project.Note(0, 16 * 24, 60, 90); if (go == 1) { n.curve = new byte[50]; Arrays.fill(n.curve, (byte) 100); } c.add(n); k.clips[0] = c;
      Engine e = new Engine(p, 1); e.launchScene(0); e.start(); float[] f = new float[96000 * 2]; e.render(f, 96000); int up = 0; for (int i = 48001; i < 96000; i++) if (f[i * 2 - 2] < 0 && f[i * 2] >= 0) up++; hz[go] = up; }
    assertEquals(3, 12 * Math.log(hz[1] / hz[0]) / Math.log(2), 0.35);
  }
}
