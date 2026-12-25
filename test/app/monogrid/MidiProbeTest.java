package app.monogrid;
import static org.junit.Assert.*;
import java.util.*;
import android.media.midi.MidiReceiver;
import org.junit.Test; import org.junit.runner.RunWith;
import org.robolectric.*; import org.robolectric.annotation.*;
@RunWith(RobolectricTestRunner.class) @GraphicsMode(GraphicsMode.Mode.NATIVE) @Config(sdk = 36, qualifiers = "w360dp-h780dp-port-xxhdpi")
public class MidiProbeTest extends Phone {
  static byte[] b(int... x) { return bytes(x); }
  static byte[] bytes(int[] x) { byte[] r = new byte[x.length]; for (int i = 0; i < r.length; i++) r[i] = (byte) x[i]; return r; }
  static class Ev { long at; int st, a, b; public String toString() { return Integer.toHexString(st) + "," + a + "," + b + "@" + at / 1000000; } }
  static class Rec extends MidiReceiver { final List<Ev> l = Collections.synchronizedList(new ArrayList<Ev>());
    public void onSend(byte[] m, int o, int c, long at) { Ev e = new Ev(); e.at = at; e.st = m[o] & 255; if (c > 1) { e.a = m[o + 1]; e.b = m[o + 2]; } l.add(e); }
    /** Notes left on once everything was delivered at its time, as MidiEventScheduler does. */
    Set<String> open() { List<Ev> x = new ArrayList<>(l); Collections.sort(x, new Comparator<Ev>() { public int compare(Ev p, Ev q) { return Long.compare(p.at, q.at); } }); Set<String> r = new TreeSet<>(); for (Ev e : x) { int k = e.st & 0xF0, c = e.st & 15; if (k == 0x90 && c != 9) r.add(c + ":" + e.a); if (k == 0x80) r.remove(c + ":" + e.a); } return r; }
    int count(int st) { int n = 0; for (Ev e : new ArrayList<>(l)) if (e.st == st) n++; return n; } }
  float level(int t, double sec) { run(sec); s.engine.peakL[t] = 0; run(.3); return s.engine.peakL[t]; }
  int[] synths() { int[] r = new int[2]; int n = 0; for (int i = 0; i < s.project.tracks.length && n < 2; i++) if (!s.project.tracks[i].drums()) r[n++] = i; return r; }
  void organ(int t) { float[] p = s.project.tracks[t].p; Patches.load(s.project.tracks[t], Patches.find("House Organ")); }

  @Test public void pedalTrackChange() throws Exception { launch(); int[] t = synths(); organ(t[0]); organ(t[1]); MidiLink.In in = v.midi.new In();
    v.select(t[0], -1); in.onSend(b(0xB0, 64, 127, 0x90, 60, 100, 0x80, 60, 0), 0, 9, 1); run(.2);
    v.select(t[1], -1); in.onSend(b(0x90, 60, 100, 0x80, 60, 0, 0xB0, 64, 0), 0, 9, 1);
    float a = level(t[0], 8), c = level(t[1], 1); System.out.println("pedal: old track " + a + " new " + c); assertTrue("old track hangs", a < .001f); }

  @Test public void bendTrackChange() throws Exception { launch(); int[] t = synths(); MidiLink.In in = v.midi.new In(); v.select(t[0], -1); in.onSend(b(0xE0, 127, 127), 0, 3, 1); v.select(t[1], -1); in.onSend(b(0xE0, 0, 64), 0, 3, 1); run(.1);
    java.lang.reflect.Field f = Engine.class.getDeclaredField("bend"); f.setAccessible(true); float[] x = (float[]) f.get(s.engine); System.out.println("bend left " + x[t[0]]); assertEquals(0, x[t[0]], .01); }

  @Test public void reorderHeld() throws Exception { launch(); int[] t = synths(); organ(t[0]); v.select(t[0], -1); MidiLink.In in = v.midi.new In(); in.onSend(b(0x90, 60, 100), 0, 3, 1); run(.2);
    int n = s.project.tracks.length; int[] o = new int[n]; for (int i = 0; i < n; i++) o[i] = i; o[t[0]] = t[1]; o[t[1]] = t[0]; SongEdit.tracks(v, o); run(.1); in.onSend(b(0x80, 60, 0), 0, 3, 1); float a = level(t[1], 8); System.out.println("reorder " + a); assertTrue(a < .001f); }

  @Test public void doorCloses() throws Exception { launch(); int[] t = synths(); organ(t[0]); v.select(t[0], -1); Rec r = new Rec(); v.midi.door(r); wait(20); MidiLink.In in = v.midi.new In(); in.onSend(b(0x90, 60, 100), 0, 3, 1); run(.2); v.midi.door(null); wait(50); float a = level(t[0], 8); System.out.println("door " + a); assertTrue(a < .001f); }

  @Test public void doorBeforeApp() throws Exception { launch(); MidiDoor.open = new Rec(); v.midi.door(MidiDoor.open); wait(20); assertEquals(1, v.midi.names().size()); ctl.pause().stop().destroy(); launch(); assertEquals("way to the other app is lost", 1, v.midi.names().size()); }

  @Test public void continuePlace() throws Exception { launch(); s.setFlag(MidiLink.CLOCK_IN, true); v.midi.settings(); MidiLink.In in = v.midi.new In(); in.onSend(b(0xF2, 32, 0), 0, 3, 1); long n = System.nanoTime(); for (int i = 0; i < 96; i++) in.onSend(b(0xF8), 0, 1, n + i * 20833333L); in.onSend(b(0xFB), 0, 1, n + 2000000000L); wait(30); s.engine.render(new float[128], 64); double at = s.engine.tickAt(s.engine.framesRendered()); System.out.println("continue at step " + at / 24 + ", should be 32"); assertEquals(32, at / 24, .5); }

  @Test public void twoClocks() throws Exception { launch(); s.setFlag(MidiLink.CLOCK_IN, true); v.midi.settings(); MidiLink.In a = v.midi.new In(), c = v.midi.new In(); long n = System.nanoTime() - 3000000000L; for (int i = 0; i < 144; i++) { a.onSend(b(0xF8), 0, 1, n + i * 20833333L); c.onSend(b(0xF8), 0, 1, n + i * 20833333L + 300000); } System.out.println("two clocks of 120: " + v.midi.following()); assertEquals(120, v.midi.following(), 1); }

  @Test public void drumsRound() { Project p = Styles.make(3, 5); int bad = 0; for (Project.Track k : p.tracks) if (k.drums()) for (int i = 0; i < 8; i++) { int o = Midi.drum(k, i), back = MidiLink.pad(k, o); if (Drums.role(Drums.on(k, i)) != Drums.role(Drums.on(k, back))) { bad++; System.out.println("pad " + i + " role " + Drums.role(Drums.on(k, i)) + " goes out as " + o + ", comes back as pad " + back + " role " + Drums.role(Drums.on(k, back))); } }
    for (Project.Track k : p.tracks) if (k.drums()) for (int g : new int[]{36, 41, 43, 45, 47, 48, 49, 50, 51, 54, 56, 57}) System.out.println("GM " + g + " plays role " + Drums.role(Drums.on(k, MidiLink.pad(k, g)))); assertEquals(0, bad); }

  static float[] rms(Engine e, double sec) { float[] f = new float[512]; double q = 0; float top = 0; int n = (int) (sec * 48000 / 256); for (int i = 0; i < n; i++) { top = Math.max(top, e.render(f, 256)); for (float x : f) q += x * x; } return new float[]{(float) Math.sqrt(q / n / 512), top}; }
  static int booked(Engine e) throws Exception { java.lang.reflect.Field f = Engine.class.getDeclaredField("players"); f.setAccessible(true); int n = 0; for (Object x : (Object[]) f.get(e)) { java.lang.reflect.Field w = x.getClass().getDeclaredField("waiting"); w.setAccessible(true); n += w.getInt(x); } return n; }
  static int[] burst(Engine e, Engine.Outbox o) { long[] m = new long[5]; int n = 0; float[] f = new float[512]; e.render(f, 256); while (o.next(m)) if (m[1] == 0 && m[4] > 0) n++; return new int[]{n}; }
  @Test public void loopBehind() throws Exception { Wavetables.prepare(); Project p = Styles.make(3, 5); Samples.need(p); System.out.println("song " + p.songBars() + " bars"); Engine e = new Engine(p, 1); e.song = true; Engine.Outbox o = e.outbox = new Engine.Outbox(); e.startBar = 24; e.start(); int most = 0; for (int i = 0; i < 300; i++) most = Math.max(most, burst(e, o)[0]); System.out.println("most notes at once before " + most); e.loopFrom = 0; e.loopTo = 4; int then = 0; for (int i = 0; i < 6; i++) { int n = burst(e, o)[0]; System.out.println("burst " + i + " notes " + n); then = Math.max(then, n); } assertTrue(then <= most * 2);
  }
  @Test public void continueBehindLoop() throws Exception { Wavetables.prepare(); Project p = Styles.make(3, 5); Samples.need(p); Engine e = new Engine(p, 1); e.song = true; Engine.Outbox o = e.outbox = new Engine.Outbox(); e.loopTo = 4; e.startTick = 24 * 384; e.start(); int n = burst(e, o)[0]; System.out.println("continue past loop: notes at once " + n); assertTrue(n < 30); }

  static List<Double> pulses(Engine e, double sec) { List<Double> l = new ArrayList<>(); float[] f = new float[128]; float was = 0; for (int i = 0; i < sec * 750; i++) { long f0 = e.framesRendered(); e.render(f, 64); for (int k = 0; k < 64; k++) { if (f[2 * k] > .5f && was <= .5f) l.add(e.tickAt(f0 + k)); was = f[2 * k]; } } return l; }
  @Test public void pulsePhase() throws Exception { Wavetables.prepare(); Project p = new Project(); p.bpm = 120; p.addTrack(1); Engine e = new Engine(p, 1); e.live = true; e.start(); float[] f = new float[128]; for (int i = 0; i < 517; i++) e.render(f, 64); e.pulse = 1; List<Double> l = pulses(e, 3); System.out.println("pulse switched on while playing, place in beat (0..96):"); double worst = 0; for (double d : l) { double x = d % 96; System.out.print(" " + x); worst = Math.max(worst, Math.min(x, 96 - x)); } System.out.println(); assertTrue(worst < 1); }

  void out(boolean clock) { s.setFlag(MidiLink.NOTES_OUT, true); s.setFlag(MidiLink.CLOCK_OUT, clock); v.midi.settings(); }
  /** One held note on the first synth track, eight bars long. */
  int hold() { for (Project.Track k : s.project.tracks) for (int i = 0; i < 16; i++) k.clips[i] = null; int t = synths()[0]; Project.Clip c = new Project.Clip(128); c.add(new Project.Note(0, 126 * 24, 60, 90)); s.project.tracks[t].clips[0] = c; s.engine.song = false; v.select(t, 0); s.engine.launchScene(0); return t; }
  void real(double sec) throws Exception { long t0 = System.nanoTime(); float[] f = new float[512]; for (int i = 0; i < sec * 48000 / 256; i++) { s.engine.render(f, 256); long w = t0 + (i + 1) * 5333333L - System.nanoTime(); if (w > 0) Thread.sleep(w / 1000000, (int) (w % 1000000)); } }

  @Test public void switchOffNotes() throws Exception { launch(); hold(); Rec r = new Rec(); v.midi.door(r); wait(20); out(true); Thread.sleep(50); v.setPlaying(true); real(.5); s.setFlag(MidiLink.NOTES_OUT, false); v.midi.settings(); real(.5); System.out.println("notes switched off, clock on: open " + r.open()); assertTrue(r.open().isEmpty()); }
  @Test public void lateJoin() throws Exception { launch(); hold(); Rec r = new Rec(); v.midi.door(r); wait(20); v.setPlaying(true); real(.77); s.setFlag(MidiLink.CLOCK_OUT, true); v.midi.settings(); double at = s.engine.tickAt(s.engine.framesRendered()); Thread.sleep(50); real(.5); Thread.sleep(30); System.out.println("joined at step " + at / 24 + ": " + r.l.subList(0, 5)); int sp = r.l.get(0).a | r.l.get(0).b << 7; assertEquals(Math.ceil(at / 24), sp, 0); assertEquals((sp * 24 - at) / 96 * 60000.0 / s.project.bpm, 0, 200); }
  @Test public void clockSecond() throws Exception { launch(); hold(); Rec r = new Rec(); v.midi.door(r); wait(20); out(false); Thread.sleep(50); v.setPlaying(true); real(.3); s.setFlag(MidiLink.CLOCK_OUT, true); v.midi.settings(); real(.5); System.out.println("clock switched on while notes go out: clocks " + r.count(0xF8) + " starts " + r.count(0xFA) + " continues " + r.count(0xFB)); assertTrue(r.count(0xFA) + r.count(0xFB) > 0); }
  @Test public void roleChange() throws Exception { launch(); int t = hold(); Rec r = new Rec(); v.midi.door(r); wait(20); out(false); Thread.sleep(50); v.setPlaying(true); real(.3); Project q = s.copy(); Project.Track d = null; for (Project.Track k : q.tracks) if (k.drums()) d = k; q.tracks[t] = d; s.project = q; s.engine.adopt(q, 1); real(.3); System.out.println("other song, drums where a synth was: open " + r.open()); assertTrue(r.open().isEmpty()); }
  @Test public void reorderOut() throws Exception { launch(); int t = hold(); Rec r = new Rec(); v.midi.door(r); wait(20); out(false); Thread.sleep(50); v.setPlaying(true); real(.3); int n = s.project.tracks.length, u = synths()[1]; int[] o = new int[n]; for (int i = 0; i < n; i++) o[i] = i; o[t] = u; o[u] = t; SongEdit.tracks(v, o); real(9 - .3 > 0 ? 17 : 1); System.out.println("tracks swapped, a whole round later: " + r.l); assertTrue(r.open().isEmpty()); }

  /** The real audio thread, and leaving the app while a note sounds on other gear. */
  @Test public void leaveApp() throws Exception { Wavetables.prepare(); launch2(); hold(); final Rec r = new Rec(); v.midi.door(r); wait(20); out(true); Thread.sleep(100); v.setPlaying(true); Thread.sleep(400); System.out.println("playing, open " + r.open() + " clocks " + r.count(0xF8)); ctl.pause().stop(); wait(20); Thread.sleep(700); System.out.println("left the app: stops sent " + r.count(0xFC) + ", still on " + r.open()); assertEquals(1, r.count(0xFC)); }
  void launch2() throws Exception { RuntimeEnvironment.getApplication().getSharedPreferences("monogrid", 0).edit().putBoolean("welcomed3", true).putBoolean("toured", true).commit(); ctl = Robolectric.buildActivity(MainActivity.class).setup(); v = (StudioView) ((android.view.ViewGroup) ctl.get().findViewById(android.R.id.content)).getChildAt(0); s = v.s; }

  @Test public void follow() throws Exception { Wavetables.prepare();
    for (double lat : new double[]{.04}) for (double jit : new double[]{1}) for (int mode = 3; mode < 4; mode++) sim(jit, lat, mode); }
  /** mode 0: Start, steady 127.3. 1: tempo steps 120 to 140 at 60 s. 2: ramp 100 to 150. 3: clock ran before, no Start, person presses play in the middle. */
  void sim(double jit, double lat, int mode) { Project p = new Project(); p.bpm = 120; p.addTrack(1); Engine e = new Engine(p, 1); Random r = new Random(3); MidiClock c = new MidiClock(); double len = 240, t = 1, true_ = 0; long started = -1; float[] f = new float[128]; int lf = (int) (lat * 48000);
    double beat = 0; double worst = 0, sum = 0, tmin = 999, tmax = 0, settle = 0; int n = 0; boolean first = true; if (mode != 3) { c.place(0); }
    double startSec = mode == 3 ? 5.13 : 1.012; double tick0 = 0;
    for (int k = 0; t < len; k++) { double bpm = mode == 0 || mode == 3 ? 127.3 : mode == 1 ? t < 60 ? 120 : 140 : 100 + 50 * Math.min(1, t / 200);
      double seen = t + Math.abs(r.nextGaussian()) * jit / 1000; while (e.framesRendered() < (seen) * 48000 + lf) { if (started < 0 && e.framesRendered() >= startSec * 48000) { e.start(); started = e.framesRendered(); } e.render(f, 64); }
      c.tick((long) (seen * 1e9), mode != 3); double b2 = c.tempo(); if (b2 > 0) { double here = e.isPlaying() ? e.tickAt((long) (seen * 48000)) : -1; double behind = here < 0 || mode == 3 ? 0 : c.position() - here; behind -= Math.rint(behind / Project.BAR) * Project.BAR; e.follow = MidiClock.pull(b2, behind);
        if (here >= 0) { double err = behind / 96 * 60 / bpm * 1000; if (mode == 3 ? t < 40 : t > 10) { worst = Math.max(worst, Math.abs(err)); sum += err; n++; tmin = Math.min(tmin, e.follow / bpm); tmax = Math.max(tmax, e.follow / bpm); } if (Math.abs(err) > 5) settle = t; } }
      t += 60 / bpm / 24; }
    System.out.printf(Locale.US, "jitter %.0f ms mode %d: worst %.2f ms, mean %.2f ms, tempo %.4f..%.4f of true, last over 5 ms at %.1f s%n", jit, mode, worst, sum / Math.max(1, n), tmin, tmax, settle); }
  @Test public void armed() throws Exception { launch(); s.setFlag(MidiLink.CLOCK_IN, true); v.midi.settings(); v.setRecording(true); run(.2); assertTrue(v.recorder.on); v.midi.new In().onSend(b(0xFA), 0, 1, System.nanoTime()); wait(50); assertTrue(v.playing()); assertTrue("record was switched off", v.recorder.on); }
  @Test public void replug() throws Exception { launch(); hold(); Rec r = new Rec(); s.setFlag(MidiLink.CLOCK_OUT, true); v.midi.settings(); v.midi.door(r); wait(20); v.setPlaying(true); real(.5); Thread.sleep(50); assertEquals(1, r.count(0xFA)); v.midi.door(null); wait(50); real(.5); Rec q = new Rec(); v.midi.door(q); wait(50); real(.7); Thread.sleep(50); System.out.println("replug clocks " + q.count(0xF8) + " start " + q.count(0xFA) + " continue " + q.count(0xFB)); assertTrue(q.count(0xFA) + q.count(0xFB) > 0); }
}
